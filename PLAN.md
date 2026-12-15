# todo.md — Development Plan

**App name:** `todo.md`
**Package / application ID:** `dev.todomd.app`
**Platform:** Android (minSdk 26, target/compile SDK 36)
**Repository layout:** single Gradle project, pure-Kotlin `:core` + framework-only `:app`

---

## 1. Vision

A todo app that is really a **surgical Markdown viewer/editor**. It opens one `.md` file
(kept in sync by the user's own Syncthing setup), renders its headings and checklist items
in a Catppuccin Mocha theme following `markview.nvim`'s conventions, and writes every
interaction back as the smallest possible change to the source file.

Hard constraints:

- **Ultra lightweight** — APK size, cold start, memory, and runtime work.
- **Offline only** — no network code, no accounts, no telemetry.
- **Lossless round-trip** — bytes that are not part of an edit are never rewritten,
  reformatted, reordered, or normalized.
- **markview parity** — all 22 checkbox states from markview's config, its icon semantics
  and highlight-group color roles, plus heading/list styling.
- **External sync safety** — the file can change underneath the app (Syncthing); we detect
  it, re-read it, and never clobber concurrent edits.
- **Home-screen widget** — auto-refreshes every 30 minutes and allows minimal interaction
  (toggle a task, refresh, open app).

Non-goals for v1: cloud sync, accounts, collaboration, multiple open files, folder browser,
drag-and-drop reordering, reminders/notifications, recurring tasks, tags database, iOS/desktop,
AndroidX/Compose, Play Store distribution (sideloaded; no `MANAGE_EXTERNAL_STORAGE` anyway).

---

## 2. Stack decisions

| Concern | Decision | Why |
|---|---|---|
| Language | Kotlin (JVM 17 bytecode) | Concise, null-safe, good tooling; stdlib shrinks to almost nothing under R8 |
| UI | Classic framework `View`s; one custom-drawn document view inside a `ScrollView`; programmatic top bar | No AndroidX, no Compose, no Material Components dependency. Full control of drawing, colors and row layout. Smallest APK and fastest startup. |
| Dialogs / menus | Framework `AlertDialog`, `PopupMenu`, custom `GridLayout` state picker | Zero extra dependencies |
| Parser/editor | Separate Gradle module `:core`, pure Kotlin, no Android imports | JVM-testable, shared by Activity, dialogs and widget provider |
| Persistence | The user's `.md` file via SAF with persisted URI permission; no database | The file is the single source of truth; Syncthing does the syncing |
| Widget | `AppWidgetProvider` + `RemoteViews`; `updatePeriodMillis = 1800000` (30 min) | OS minimum, no alarms/services/WorkManager needed (30 min accepted) |
| Icons | Vector drawables (`VectorDrawable`) mirroring markview's Nerd Font glyph meanings | No Nerd Font on Android; vectors are tiny and tint cleanly |
| Inline rendering | Tiny custom span parser in `:core` → Android `Spannable` built in `:app` | Full control of markview-style output; raw text stays untouched |
| Build | Gradle Kotlin DSL + wrapper, AGP 8.x, Kotlin 2.x, R8 full mode, resource shrinking | Standard, reproducible |
| Dev environment | **Nix flake devShell** (nixpkgs `androidenv` SDK, JDK 21, Gradle) | Fully pinned Android SDK/Java toolchain, no Android Studio required |
| Tests | JUnit 4 JVM tests in `:core`; manual QA checklist for app/widget/SAF | The risky logic is pure text transformation; test it exhaustively off-device |

Rejected alternatives:

- **Jetpack Compose** — adds megabytes and startup cost for a one-screen list.
- **AppCompat/Material/RecyclerView** — pulls AndroidX core and friends; the custom view is
  simpler than fighting a theme, and the widget already forces framework-only resources.
- **Flutter / React Native / KMP** — 8 MB+ runtimes, not lightweight; no cross-platform target.
- **Room/SQLite** — duplicates state that already lives in the Markdown file.
- **Third-party Markdown parser** — normalizes and loses source fidelity; our dialect is small.
- **WorkManager / foreground service / AlarmManager for the widget** — unnecessary at 30 min.

---

## 3. Repository & build layout

```
todo-md/
├── PLAN.md                     # this document
├── README.md                   # user + developer guide (added in final phase)
├── flake.nix                   # devShell: JDK 21, Gradle, Android SDK 36, platform-tools
├── flake.lock
├── .envrc                      # `use flake` (direnv, optional)
├── .gitignore                  # build/, .gradle/, local.properties, *.iml, .idea/, .direnv/
├── settings.gradle.kts         # include(":core", ":app")
├── build.gradle.kts            # plugin versions, common config
├── gradle.properties
├── gradle/wrapper/…            # Gradle wrapper (pinned)
├── core/
│   ├── build.gradle.kts        # kotlin("jvm"), junit4; nothing else
│   └── src/{main,test}/kotlin/dev/todomd/core/…
└── app/
    ├── build.gradle.kts        # com.android.application, kotlin-android; implementation(project(":core"))
    └── src/main/
        ├── AndroidManifest.xml
        ├── kotlin/dev/todomd/app/…
        └── res/
            ├── drawable/       # ~22 state icons + heading/bullet/chevron/refresh/file icons
            ├── layout/         # widget layouts, empty-state (no app row layouts needed)
            ├── values/         # colors.xml (Mocha), themes.xml, strings.xml, dimens.xml
            └── xml/            # todo_widget_info.xml (appwidget-provider)
```

### Nix devShell

`flake.nix` exposes `devShells.<system>.default` (x86_64-linux, aarch64-linux) with:

- `pkgs.jdk21` (Gradle/AGP toolchain, `JAVA_HOME` exported)
- `pkgs.gradle` (only to bootstrap/regenerate the wrapper; builds use `./gradlew`)
- Android SDK via `pkgs.androidenv.composeAndroidPackages`:
  - platforms `android-36`, build-tools `36.0.0` (add `36.1.0` if AGP asks), platform-tools,
    cmdline-tools; **no** emulator, system images, sources, or NDK
  - licenses accepted declaratively (`licenseAccepted = true`)
- `ANDROID_HOME` / `ANDROID_SDK_ROOT` exported; `shellHook` writes `local.properties`
  (`sdk.dir=…`, gitignored) and ensures `gradlew` is executable.
- Basic tools: `git`, `curl`, `unzip`, `zip`.

Usage:

```sh
nix develop                 # or `direnv allow` with .envrc
./gradlew test              # JVM tests for :core
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # unsigned/minified release build
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Gradle itself downloads AGP/Kotlin/JUnit artifacts from Google Maven and Maven Central on
first build (cached in `~/.gradle`); the Android SDK and JDK come from Nix.

---

## 4. Domain model & parsing (`:core`)

### 4.1 Lossless line model

```kotlin
data class RawLine(val text: String, val eol: String)   // eol is "\n", "\r\n", or "" (last line)
class SourceFile(val bom: Boolean, val lines: List<RawLine>) {
    fun render(): String   // exact reconstruction, byte-identical for unmodified docs
}
```

Rules:

- UTF-8 only. A leading BOM is remembered and re-emitted; invalid UTF-8 is rejected with
  an error message rather than silently rewritten. Lone `\r` is treated as part of the line
  text (not a terminator) and preserved verbatim.
- New lines use the document's dominant terminator (`\n` if none).
- Parsing produces a **read-only view** (`ParsedDocument`) that references line indices and
  character ranges into `SourceFile`. It never rewrites anything.

### 4.2 Block grammar (the "todo.md dialect")

Parsed top-down, line by line; everything not matched is `Prose`/`Raw` and preserved.

| Construct | Rule | Rendering |
|---|---|---|
| Headings | ATX only: 0–3 leading spaces, 1–6 `#`, then space/tab/EOL, optional closing hashes. Optional **collapse flag**: `>` token directly after the hashes (`# > Title`, `##  >  Title`). All other characters preserved. | Icon + title + chevron; collapsed state hides section |
| Collapsed section | A heading with the flag hides every following block until the next heading with **level ≤** its level, or EOF. Deeper headings are inside it. | Dimmed/right-pointing chevron; hidden rows not measured or drawn |
| Task item | List marker (`-`, `*`, `+`, or `1.`/`1)`) + horizontal whitespace + `[s]` + (whitespace or EOL), where `s` is one of the 22 markview state chars (space, `x`/`X`, or punctuation/letters below). Any indentation. | Checkbox vector icon tinted by state + inline-rich text |
| Plain list item | Same list marker without a checkbox token | Bullet / ordinal + inline-rich text |
| Nesting | Indentation wider than the parent marker's content column = child; tabs expand to 4 columns for comparison but original bytes never change. Blank lines inside a list are tolerated; headings reset list depth. | Indent guides by depth (capped visually) |
| Continuation lines | Following lines indented deeper than the item's marker column belong to the item; they are preserved and shown as muted continuation text (never parsed as tasks) | Muted lines under the item |
| Fenced code | Lines between ``` / ~~~ fences (up to 3 spaces indent) are opaque; no headings/tasks parsed inside | Monospace, muted, not editable as tasks |
| HTML comments | `<!--` … `-->` (multi-line) opaque for task/heading parsing | Hidden or muted single marker (hidden by default) |
| Setext headings | Not parsed as headings in v1 (left as prose) | Prose |
| Prose | Any other non-blank line | Muted plain text; blank lines collapse to vertical spacing |

Parsing precedence per line: fence/comment state → heading → list item (task/bullet) →
prose. If a line looks like a task inside a collapsed section it is still in the model,
just not visible.

### 4.3 Task tree & sections

- `ParsedDocument` exposes `blocks: List<Block>` where `Block` is one of
  `Heading(level, collapsed, titleRange, rawTextRange)`,
  `Task(depth, state, listMarker, textRange, children, continuationLines)`,
  `Bullet(…)`, `Prose(…)`, `CodeFence(…)`, `Comment(…)`.
- Each block carries `startLine..endLine` (inclusive, for whole subtree) and `id`
  (pre-order index, stable within one parse).
- A **section** is a heading plus everything until the next heading of any level;
  the preamble before the first heading is the root section.
- Inline formatting in titles/task texts is parsed into lightweight spans:
  `**bold**` / `__bold__`, `*italic*` / `_italic_`, `~~strike~~`, `` `code` ``,
  `[label](url)` → label (link-colored, tap opens nothing in v1), backslash escapes.
  Unmatched markers stay literal. Raw text is what gets edited.

### 4.4 Checkbox states (markview parity)

Order/names follow `markview.nvim`'s `markdown_inline.checkboxes` config and
`extras/checkboxes.lua` state table. Android icons are our vector equivalents (Material-style
names below are the intended glyphs; final paths tuned in Phase 4). Colors are Catppuccin Mocha.

| Char | Meaning | markview glyph | markview hl group | Android vector (intent) | Mocha color |
|---|---|---|---|---|---|
| ` ` | unchecked | 󰄰 | CheckboxUnchecked | radio_button_unchecked | overlay2 `#9399b2` |
| `x` / `X` | checked / done | 󰗠 | CheckboxChecked | check_circle | green `#a6e3a1` |
| `/` | in progress / partial | 󱎖 | CheckboxPending | pending / timelapse | yellow `#f9e2af` |
| `>` | forwarded |  | CheckboxCancelled | send | blue `#89b4fa` |
| `<` | scheduled | 󰃖 | CheckboxCancelled | event | sapphire `#74c7ec` |
| `-` | cancelled | 󰍶 | CheckboxCancelled + Striked | block / cancel | red `#f38ba8`, text struck through |
| `?` | question | 󰋗 | CheckboxPending | help | yellow `#f9e2af` |
| `!` | important | 󰀦 | CheckboxUnchecked | priority_high / error | peach `#fab387` |
| `*` | star / favorite | 󰓎 | CheckboxPending | star | yellow `#f9e2af` |
| `"` | quote | 󰸥 | CheckboxCancelled | format_quote | mauve `#cba6f7` |
| `l` | location | 󰆋 | CheckboxProgress | location_on | sapphire `#74c7ec` |
| `b` | bookmark | 󰃀 | CheckboxProgress | bookmark | sapphire `#74c7ec` |
| `i` | info | 󰰄 | CheckboxChecked | info | green `#a6e3a1` |
| `S` | saved / signed |  | CheckboxChecked | bookmark_added | green `#a6e3a1` |
| `I` | idea | 󰛨 | CheckboxPending | lightbulb | yellow `#f9e2af` |
| `p` | thumbs up |  | CheckboxChecked | thumb_up | green `#a6e3a1` |
| `c` | thumbs down |  | CheckboxUnchecked | thumb_down | overlay2 `#9399b2` |
| `f` | flag | 󱠇 | CheckboxUnchecked | flag | overlay2 `#9399b2` |
| `k` | key |  | CheckboxPending | key | yellow `#f9e2af` |
| `w` | win / celebrate |  | CheckboxProgress | celebration | sapphire `#74c7ec` |
| `u` | up | 󰔵 | CheckboxChecked | arrow_circle_up | green `#a6e3a1` |
| `d` | down | 󰔳 | CheckboxUnchecked | arrow_circle_down | overlay2 `#9399b2` |

Checked letter casing: reading accepts both `x` and `X`. Writing preserves the casing of a
task that was already checked; checking a previously unchecked task uses the document's
dominant checked casing (most frequent of `x`/`X` in the file), defaulting to `x`.
States `>`/`<` on a heading line are **not** collapse flags; collapse applies to headings only.

### 4.5 Other markview styling (Mocha)

- Base `#1e1e2e`; mantle `#181825` (top bar/widget background); crust `#11111b`;
  surface0/1/2 `#313244`/`#45475a`/`#585b70`; overlay0/1/2 `#6c7086`/`#7f849c`/`#9399b2`;
  subtext0/1 `#a6adc8`/`#bac2de`; text `#cdd6f4`.
- Accents: rosewater `#f5e0dc`, flamingo `#f2cdcd`, pink `#f5c2e7`, mauve `#cba6f7`,
  red `#f38ba8`, maroon `#eba0ac`, peach `#fab387`, yellow `#f9e2af`, green `#a6e3a1`,
  teal `#94e2d5`, sky `#89dceb`, sapphire `#74c7ec`, blue `#89b4fa`, lavender `#b4befe`.
- Headings H1–H6: level icon (H1‑style badges / format_h1…h6 vectors) + colored title:
  H1 mauve, H2 blue, H3 sapphire, H4 teal, H5 green, H6 yellow; H1/H2 bold.
- Collapse chevron: `expand_more` when expanded, `chevron_right` when collapsed; tapping the
  heading toggles.
- List markers (markview colors): minus bullet `●`/vector dot in yellow/peach, plus `◈` in
  green, star `◇` in sky, ordered numbers in blue; task lists replace the marker with the
  checkbox icon, matching markview's `conceal_on_checkboxes`.
- Inline: bold = bold + text, italic = italic, strikethrough = line, code = monospace text on
  surface0 with peach text, links = blue underline-ish. Checked tasks are rendered in muted
  `overlay2` with green checkbox (not struck); `-` uses full strikethrough (`CheckboxStriked`).

---

## 5. Edit operations (`:core`)

Every operation is a pure function `(SourceFile, precondition) -> EditResult` that returns a
new `SourceFile` plus the minimal line/char diff. The app then writes `render()` to disk.

| Operation | Effect on source |
|---|---|
| `setState(taskId, char)` | Replace exactly the one character inside `[ ]` |
| `toggle(taskId)` | space → checked (`x`, casing rule) ; checked (`x`/`X`) → space ; any other state → checked |
| `setItemText(taskId, text)` | Replace only the text portion of that line (after `[s] `), keeping marker/indent/state/trailing hashes/spaces |
| `addTask(anchor, text, state = space)` | Insert one new line after anchor's subtree (or at end of section/document), copying the anchor's indentation and marker style, or `- ` at top level |
| `addHeading(section, level, title, collapsed = false)` | Insert `#… Title` line after the section's content (or before the section it should precede) with surrounding blank-line convention |
| `deleteBlock(blockId)` | Remove the block's whole line range (children included); no-op on protected constructs |
| `moveUp/moveDown(taskId)` | Swap the task's whole line range with the previous/next sibling subtree; bytes inside both subtrees unchanged (blank-line separators kept attached to the right blocks) |
| `indent(taskId)` / `outdent(taskId)` | Shift every line of the subtree by one indent step (2 spaces; or matching sibling's unit); outdent stops at column 0 and respects list validity rules |
| `setCollapsed(headingId, bool)` | Insert or remove only the `>` + one space directly after `#{n} ` in the heading line |
| `editHeading(headingId, level?, title?)` | Rewrite hashes/title on that line only, preserving collapse flag and closing hashes style |
| `insertTextUnderTask` | Not in v1 (bound to growth); see Non-goals |

Preconditions & conflict safety:

- After parsing, each block remembers the **exact expected raw lines** of the range it may
  touch. Before writing, the app re-reads the file from the URI and compares full bytes with
  the snapshot it parsed. If different: re-parse, and for the pending edit either re-apply by
  anchor identity (same section path + same original line text + unique match) or discard and
  show "File changed on disk — refreshed". Never write based on a stale snapshot.
- All writes produce the complete rendered text and replace the document through
  `ContentResolver.openOutputStream(uri, "wt")` (truncating).
- Undo: in-memory stack of up to 20 snapshots (`SourceFile` + label) for the session; undo
  writes the previous content (subject to the same precondition check).

---

## 6. File access & change detection

### 6.1 Choosing a file (SAF)

- First launch / empty state: "Open a Markdown file" button → `ACTION_OPEN_DOCUMENT` with
  `CATEGORY_OPENABLE`, MIME `text/*` plus fallback `*/*` (Syncthing/other providers may report
  `.md` as `application/octet-stream`), initial URI hint to `Documents`/`Download`.
- On result: `takePersistableUriPermission(uri, READ | WRITE)`; store URI string and display
  name in `SharedPreferences` (`dev.todomd.app.prefs`). Display name via
  `OpenableColumns.DISPLAY_NAME`. No storage permissions in the manifest.
- "Change file" menu entry re-opens the picker and replaces the stored URI.
- If the persisted permission is lost or the file is gone, show a clear banner/dialog with a
  re-pick action; widget shows "Open todo.md to choose a file".

### 6.2 Reading updates inside the app

- Load on `onStart`/`onResume` (off the main thread, single background executor).
- While resumed, lightweight poll every 1 s: query `COLUMN_LAST_MODIFIED` + `COLUMN_SIZE` on
  the document URI (or compare a cheap digest by reading bytes if metadata is missing/unstable).
  On change → read bytes → if bytes differ → re-parse on background thread → swap UI
  preserving scroll position as far as practical and any open dialog cancels politely.
- No polling in background; zero work when the app is not visible.

### 6.3 Writes

- Serialize writes through one executor. Sequence: verify snapshot vs current bytes →
  compute new text in `:core` → write → update in-memory snapshot → notify widget refresh.
- Syncthing picks up the new file; its own conflict handling remains the safety net for
  simultaneous edits on other devices.

---

## 7. UI specification

Single Activity (`MainActivity`), no fragments, no navigation library, no XML row layouts.
Always Catppuccin Mocha (dark). Framework theme `Theme.Material.NoActionBar` overridden with
Mocha window/status/navigation colors and dialog theme (surface0 dialog background, text
color, blue/mauve buttons).

### 7.1 Top bar (programmatic horizontal `LinearLayout`, height ~56dp, mantle background)

- Title `todo.md` (bold, text color) + file name subtitle (subtext0, ellipsized).
- Actions: `+` (add task), heading/`H` action (add heading), overflow (`⋮`):
  Refresh now · Change file… · Collapse all headings · Expand all headings · Undo · About.
- Empty state: centered title, explanation, and "Open a Markdown file" button.

### 7.2 Document view (`DocumentView : View` inside a `ScrollView`)

- Measures to total content height; `ScrollView` provides fling/scroll logic.
- Flattening produces visible rows only (collapsed sections skipped entirely).
- Row kinds: `HeadingRow`, `TaskRow`, `BulletRow`, `ContinuationRow`, `ProseRow`,
  `CodeRow` (comment rows hidden).
- Each row layout is a `StaticLayout` (built with spans) + icons/indent metadata; cached per
  document change and view width. Heights are computed at measure time; drawing only touches
  rows intersecting `canvas.clipBounds` (fast for thousands of rows).
- Vertical rhythm: headings have top padding scaled by level; tasks ~40–44dp min touch height;
  indentation = 16dp per depth (capped at 10 levels with guide lines in surface1); checkboxes
  are 24dp vectors with a 40dp hit target.
- Tap handling (`GestureDetector`; `ScrollView` owns scrolling):
  - Tap on checkbox hit-area of a task → toggle immediately (optimistic repaint, then write).
  - Tap elsewhere on a task/bullet row → Edit text dialog.
  - Tap on a heading (or its chevron) → toggle its collapsed flag on disk.
  - Long-press a row → context menu (below).
  - Tap continuation/prose → nothing.
- Accessibility baseline: row content descriptions, checkbox click action names; deeper
  TalkBack virtual-node support is a stretch goal (not required for v1).

### 7.3 Menus & dialogs

**Task long-press menu** (`AlertDialog` with items, title = task text preview):
Edit text · Set state… · Add task below · Add heading below · Move up · Move down ·
Indent · Outdent · Delete (confirmation if the task has children; subtree deleted together).

**Heading long-press menu:** Rename heading · Add task below heading · Add heading after ·
Move section up/down · Change level (H1–H6) · Expand/Collapse · Delete section (confirm, with
subtree) — note: collapse is also a plain tap on the heading.

**Set state picker:** custom `AlertDialog` with a 4-column `GridLayout` (scrollable) showing
all 22 states: icon in its Mocha color + state name + `[char]` sample; selected state
highlighted with surface2 background; tapping sets the state and dismisses. This is the
canonical way to reach every markview variant; simple tap-toggle remains for done/undone.

**Edit text dialog:** single-line (multiline for long text) `EditText` prefilled with raw
inline Markdown, iced in surface0, buttons Cancel / Save.

**Add task:** "+" opens edit dialog with empty text, inserts at the end of the *current
section* (the last heading/row the user tapped, or end of document). "Add task below" always
inserts after that item's subtree as its next sibling.

**Add heading:** choose level H1–H6 (single-choice row of H1..H6 buttons) + title dialog;
inserts after the end of the current section (or at document end) with blank-line separation.

**Delete:** removes the whole subtree; confirmation dialog states how many tasks are included.

**Reorder:** Move up/down and Indent/Outdent from the long-press menu; no drag handles in v1.

### 7.4 Edit feedback

- Optimistic local apply, then write; on failure (precondition mismatch, I/O) reload and show
  a short `Toast`; Undo available from overflow after any successful write.

---

## 8. Home-screen widget (`todo.md`)

- `TodoWidgetProvider : AppWidgetProvider`, label "todo.md".
- `appwidget-provider`: `minWidth=180dp`, `minHeight=110dp`, `targetCellWidth=3`,
  `targetCellHeight=2`, `resizeMode="horizontal|vertical"`, `updatePeriodMillis=1800000`,
  `widgetCategory="home_screen"`, initial layout `widget_todo`.
- Layout: rounded Mocha card (mantle background, 1dp surface0 border, 16dp radius).
  Header row: `todo.md` title (tap → open app) + small file-name/progress text (e.g. `3/7`)
  + refresh icon button (`refresh` vector). Below: vertical `LinearLayout` container with up
  to **8 open tasks** (any state except checked) respecting collapsed headings, grouped with
  small heading labels when present. Empty/error states: "All clear", "Open todo.md to choose
  a file", "File unavailable".
- Each task row (RemoteViews child): state checkbox `ImageButton` (icon tinted by state) +
  single-line ellipsized task text (checked/cancelled styling where applicable). Tap on the
  checkbox sends an explicit broadcast to `TodoWidgetProvider` with `lineIndex`, `oldState`,
  `newState`, `expectedLineHash`:
  - Receiver reads the file, verifies the line at index still matches the expected raw text;
    if yes, replaces only the state char and writes; either way calls `refreshAllWidgets()`.
  - Toggle rule same as in-app (`space ↔ checked`; other states → checked).
- Refresh triggers: 30-minute system update; after every in-app write; widget checkbox tap;
  widget refresh button; `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` re-render (registered
  actions). No alarms, no services, no network.
- All widget rendering/writing runs in `goAsync()` or a quick worker thread with a completion
  guard; reads are small. If the URI permission is missing, render the fallback text.

---

## 9. Performance & size budgets

| Metric | Budget | How |
|---|---|---|
| Release APK (universal, no native libs, minified) | **≤ 500 KB**, stretch ≤ 350 KB | No AndroidX/Compose; R8 full mode + resource shrinking; only ~30 small vectors; Kotlin stdlib heavily shrunk |
| Cold start to first frame (mid-range device, warm) | ≤ 200 ms | No Application class logic; single Activity; theme set before inflate; parse in <1 ms typical |
| Parse + model build, typical 100-task file | < 5 ms | Single pass line parser, no regex backtracking |
| Parse, 1 MB pathological file | < 100 ms | Linear-time scanner; tested |
| Row measure/layout, 1,000 visible rows | < 100 ms; draw only visible rows | StaticLayout caching; clip-bounds draw loop |
| Continuous work while idle | Poll metadata 1×/s only while resumed; 0 in background | No services, no alarms, no observers beyond widget updates |
| Widget update work | < 50 ms, one file read | Small RemoteViews tree, capped at 8 rows |
| Memory | No bitmaps; vectors only; layouts for visible doc rows | Avoid duplicate document copies except undo stack (bounded) |

---

## 10. Testing & QA

### Automated (JVM, `:core`, run with `./gradlew test`)

- **Round-trip identity:** corpus of messy documents (CRLF, LF, mixed, BOM, no final newline,
  tabs, trailing spaces, unicode/emoji, closing heading hashes, code fences, HTML comments,
  nested/ordered/loose lists, all 22 states, upper/lower `x`) → `render(parse(text)) == text`.
- **Parser:** tree shape per construct, collapse range semantics (same/higher level boundaries),
  non-parsing inside fences/comments, indentation/depth, continuation lines, inline spans.
- **Edit surgery:** for every operation, assert the produced text differs from the original
  only in the expected line(s)/char(s). Property-style tests over generated trees (toggle →
  untoggle is identity; move down then up restores exact bytes; indent then outdent restores
  when no clamping).
- **Preconditions:** stale snapshot detection; re-apply by anchor works/discards as designed.
- **Edge cases:** empty file, heading-only, no headings, task before first heading, collapsed
  heading at EOF, deleting last task in section, adding first task, `# >` vs `# >text`
  distinction, heading title starting with literal `>` (escaped), state char `x` casing rule.

### Manual QA checklist (README)

SAF pick + persist across reboot; Syncthing edit while app open and while closed; widget
toggle/edit/conflict; widget after 30-min update; permission revoked; file deleted; rotation;
large file scrolling; revert via Syncthing; dark system bars; airplane mode (everything works).

---

## 11. Commit roadmap & dates

The repository's **first commit is dated 2026-12-15 at the current time of authorship**
(authored/committed dates set explicitly with `GIT_AUTHOR_DATE`/`GIT_COMMITTER_DATE`), even
though it is created on 2026-12-17. All subsequent commits use the actual time on 2026-12-17.

| # | Commit title | Date | Contents |
|---|---|---|---|
| 1 | `plan.md` | **2026-12-15** (current time, +08:00) | This development plan (`PLAN.md`) |
| 2 | `chore: nix devshell and gradle skeleton` | 2026-12-17 | flake.nix + flake.lock, .envrc, .gitignore, Gradle wrapper/settings/build files, empty `:app` activity + `:core` module; verified `nix develop -c ./gradlew assembleDebug` |
| 3 | `feat(core): lossless markdown parser` | 2026-12-17 | Raw line model, block grammar, collapse semantics, inline spans, markview state table; parser + round-trip tests |
| 4 | `feat(core): surgical edit operations` | 2026-12-17 | All edit ops, precondition conflict handling, undo snapshot support; exhaustive surgery/property tests |
| 5 | `feat(theme): catppuccin mocha and markview icons` | 2026-12-17 | colors/themes, 22 checkbox vectors, heading/bullet/chevron/action vectors, state→icon/color mapping in `:app` |
| 6 | `feat(ui): document view and editor` | 2026-12-17 | MainActivity, DocumentView custom view, SAF open/persist, polling reload, tap/long-press interactions, dialogs, state picker, add/reorder/delete/collapse/heading ops, undo |
| 7 | `feat(widget): 30-minute refreshing todo.md widget` | 2026-12-17 | AppWidgetProvider, RemoteViews list + toggle broadcast, refresh, boot handling |
| 8 | `docs+polish: README, tests and release build` | 2026-12-17 | README/QA checklist, edge-case fixes, R8/resource shrink verification, final `assembleRelease` size check |

If a phase reveals necessary structure changes, commits are split further but the first
commit title/date stays exactly as above.

---

## 12. Milestones (definition of done)

- **M0 — Plan (commit 1):** this file merged as the initial commit.
- **M1 — Toolchain (commit 2):** fresh clone → `nix develop` → `./gradlew assembleDebug`
  produces an installable, launchable empty app on SDK 36 SDK; `./gradlew test` passes.
- **M2 — Core (commits 3–4):** all parser and edit tests green; measurable parse budget met.
- **M3 — App (commits 5–6):** open a Syncthing-synced `.md`; render headings/tasks exactly
  per the state table; toggle/add/edit/delete/reorder/collapse writes surgical diffs; external
  changes reload live; all 22 states selectable.
- **M4 — Widget (commit 7):** widget renders open tasks, toggles write the file, refresh works,
  30-min update declared, fallback states clean.
- **M5 — Release (commit 8):** README complete; release APK ≤ 500 KB; cold-start and memory
  budgets spot-checked; QA checklist passes on device.

---

## 13. Risks & mitigations

| Risk | Mitigation |
|---|---|
| Syncthing writes mid-edit → lost update | Snapshot compare before every write; re-apply or reload+notify |
| SAF provider quirks (mtime/size missing, non-atomic writes) | Metadata poll with fallback to byte compare; whole-file `"wt"` write; error toasts + reload |
| `.md` not selectable as text in picker | `*/*` fallback MIME filter and extension hint |
| Widget process killed / no permission | Every widget action re-reads URI and renders fallback text on failure |
| Catppuccin/markview icons drifting from intent | State table lives in one place (`:core` states + `:app` drawable/color map) with tests asserting every state is mapped |
| Custom View complexity (scrolling, touch targets, large files) | `ScrollView` owns scrolling; pure flatten/measure/draw code; only visible rows drawn; thorough manual QA |
| Gradle/AGP on NixOS (aapt2 binary) | SDK/build-tools come from nixpkgs `androidenv`; if AGP fetches its own aapt2, pin `android.aapt2FromMavenOverride` or set `android.builder.sdkDownload=false` in the devShell |
| Kotlin stdlib bloating APK | R8 full mode, release minify + shrinkResources; check APK with `unzip -l` |

---

## 14. Open questions (defaults chosen, change later if desired)

1. Non-checkbox prose is shown muted (not hidden) — default: show.
2. Completed tasks stay in place — default: stay.
3. One file at a time — default: yes.
4. Widget shows capped static list (8 open tasks), not a scrollable collection — default: static list.
5. Default checked character when none exists in file: `x` — default.
