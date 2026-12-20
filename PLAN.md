# todo.md — Development Plan

**App name:** `todo.md`
**Package / application ID:** `com.renderinguser.todomd`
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
- **Offline only** — no network code, no accounts, no telemetry. **Storage permission
  exception (owner decision 2026-12-19):** `MANAGE_EXTERNAL_STORAGE` ("All files access") may
  be requested on Android 11+ so file-manager "Open with" intents can operate on the real
  filesystem path after Samsung/file-manager URIs lose their temporary grant; SAF remains
  the fallback and `INTERNET`/network permissions stay forbidden.
- **Lossless round-trip** — bytes that are not part of an edit are never rewritten,
  reformatted, reordered, or normalized.
- **markview parity** — all 22 checkbox states from markview's config, its icon semantics
  and highlight-group color roles, plus heading/list styling.
- **External sync safety** — the file can change underneath the app (Syncthing); we detect
  it, re-read it, and never clobber concurrent edits.
- **Home-screen widget** — auto-refreshes every 30 minutes and allows minimal interaction
  (toggle a task, refresh, open app).
- **Full Markdown reading with smart chunks** — two app view modes: **Todo view** shows only
  todo-relevant content (headings and task items); **All view** shows the whole Markdown
  document grouped into smart **todo chunks** and **non-todo content chunks** rendered as
  cards. All-view cards are reorderable as whole chunks, and todo items/headings inside
  cards are reorderable; ordinary Markdown content lines are never individually reordered
  or edited.

Non-goals for v1: cloud sync, accounts, collaboration, folder browser, reminders/notifications,
recurring tasks, tags database, iOS/desktop, AndroidX/Compose, Play Store distribution
(sideloaded; no `MANAGE_EXTERNAL_STORAGE` anyway).

Reference UI (from the user's earlier Flutter app screenshots, to be reproduced in spirit):

- Top bar: clickable file-switcher title on the left (open file's name, or `select file` when
  nothing is open); **view/edit toggle** (eye ↔ pencil), **open file** (folder), and
  **settings** (gear) icons on the right. No clock/history icon.
- View mode: clean list, no handles/FABs; completed items dimmed and struck through; headings
  big and colored (H1 red, H2 peach, …); checkbox icons in their state colors.
- Edit mode: drag-handle (`≡`) on the right of every row, swipe-left to delete a row,
  bottom-right floating **H+** (add heading) and **+** (add task) buttons.
- Tapping the title with no history opens the system picker (same as folder); once files have
  been opened it opens a quick-switch popup expanding from the top-left listing recent files
  (file name + full path in small text; tap to switch, long-press to forget). Folder button
  opens a Markdown file via the system picker; gear button opens Settings.
- Settings: switch between popular themes (Catppuccin family, Nord, Gruvbox, …) and pick one
  main accent color. Default: **Catppuccin Mocha with lavender accent**.
- App icon: the app ships multiple switchable launcher icon variants, changeable from
  Settings. The default is the old app's `todo.md` M-and-check mark, saved as vector source
  at `art/icons/todo-md-default.svg`.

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
| Icons | Vector drawables (`VectorDrawable`) extracted 1:1 from the reference app's bundled Material Icons font glyph outlines (`MaterialIcons-Regular.otf`) | Exact reference artwork, no Nerd Font on Android; vectors are tiny and tint cleanly |
| Inline rendering | Tiny custom span parser in `:core` → Android `Spannable` built in `:app` | Full control of markview-style output; raw text stays untouched |
| Build | Gradle Kotlin DSL + wrapper, AGP 8.x, Kotlin 2.x, R8 full mode, resource shrinking | Standard, reproducible |
| Dev environment | **Nix flake devShell** (nixpkgs `androidenv` SDK, JDK 21, Gradle) | Fully pinned Android SDK/Java toolchain, no Android Studio required |
| Theming | Built-in palette tables + `ThemeManager` (framework-free data, applied at draw time); default Catppuccin Mocha with lavender accent; settings button + screen | Live theme/accent switching with zero resource overhead; every surface (app, dialogs, widget) reads the same roles |
| Launcher icons | One exported `<activity-alias>` per built-in icon variant (own adaptive vector icon + label, targeting `MainActivity`) + `AppIconManager` (PackageManager alias switching + `app_icon_id` pref) | Multiple switchable launcher icons with near-zero size cost; no extra activities, no data/widget impact, default is the old app's todo.md mark |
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
├── LICENSE                     # Apache License 2.0
├── CHANGELOG.md                # user-facing release notes / version history
├── PLAN.md                     # full app specification (source of truth for WHAT)
├── ROADMAP.md                  # phased, checkbox-driven integration process (see §11)
├── AGENTS.md                   # agent workflow, testing rules, commit format
├── README.md                   # user-facing overview, features, build instructions
├── art/
│   ├── icons/                  # launcher icon SVG sources: todo-md-default.svg + Material-glyph alternates
│   ├── demo/                   # polished README fixture Markdown files
│   └── readme/                 # selected/untracked README screenshots/GIFs
├── scripts/
│   ├── dev-deploy.sh           # quick debug build → adb install -r → launch MainActivity
│   ├── device-smoke.sh         # adb smoke: launch/resumed/crash/pid/screenshot + logs
│   ├── dev-stop.sh             # stop lingering host Gradle/Kotlin compile daemons
│   ├── release-build.sh        # signed universal + ABI APKs + checksums in dist/
│   └── demo-capture.sh         # README media capture helper (prefs backup/shot/gif)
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
        ├── kotlin/com/renderinguser/todomd/…
        └── res/
            ├── drawable/       # 22 state icons + toolbar/action/lifecycle vectors (Material glyphs)
            ├── mipmap-anydpi-v26/ # adaptive launcher icon XML per icon variant (Phase 6)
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
- `adb` (36.0.2) comes from the shared `androidenv` platform-tools set already in the
  package list (`android.platform-tools` + the SDK's `platform-tools` directory on `PATH`);
  no duplicate adb package is added. `adb version` works inside `nix develop`.

Usage:

```sh
nix develop                 # or `direnv allow` with .envrc
./gradlew test              # JVM tests for :core / :app
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # unsigned/minified release build
scripts/dev-deploy.sh       # build debug APK, adb install -r, launch on connected phone
scripts/device-smoke.sh     # deploy + adb smoke checks; logs/screenshot in build/device-qa/
scripts/dev-stop.sh         # stop lingering Gradle/Kotlin compile daemons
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
  `[label](url)`/`![alt](url)`/autolinks → styled label (links link-colored; tapping
  http/https/mailto links opens the system handler via a framework Intent, no in-app
  network; image loading is not performed offline in v1 and shows alt/placeholder),
  backslash escapes. Unmatched markers stay literal. Raw text is what gets edited.

### 4.4 Checkbox states (markview parity)

Order/names follow `markview.nvim`'s `markdown_inline.checkboxes` config and
`extras/checkboxes.lua` state table. Colors are Catppuccin Mocha.

**Icon artwork source:** all state icons, toolbar/action icons, and alternate launcher
glyphs are converted 1:1 from the glyph outlines in the reference app's bundled Material
Icons font (`assets/flutter_assets/fonts/MaterialIcons-Regular.otf` in the old todo.md
APK), never hand-drawn approximations. Font outlines use a 512-unit em and are mapped to the
24×24 Android vector viewport with `x' = x × 24/512`, `y' = 24 − y × 24/512`. Alternate
launcher SVGs/vectors reuse the same 108×108 Mocha mantle tile with
`translate(34.5 34.5) scale(1.625)` (65% glyph placement); the `default` M-and-check mark
stays as its original source artwork at `art/icons/todo-md-default.svg`.

Glyph mapping (Flutter `Icons.*` names from the old app where present): ` ` →
`check_box_outline_blank_baseline`, `x`/`X` → `check_box_baseline`, `/` →
`timelapse_baseline`, `-` → `remove_circle_outline_baseline`, `!` →
`priority_high_baseline`, `?` → `help_outline_baseline`, `>` → `send_outlined`, `<` →
`business_center_outlined`, `b` → `bookmark_border_baseline` (`bookmark_outline`), `f` →
`local_fire_department_outlined`, `*` → `star_outline_baseline`, `i` →
`info_outline_baseline`, `l` → `explore_outlined`, `p` → `thumb_up_outlined`, `c` →
`thumb_down_outlined`, `k` → `vpn_key_outlined`, `u` → `trending_up_baseline`, `d` →
`trending_down_baseline`, `w` → `cake_outlined`, `"` → `format_quote_outlined`, `S` →
`bookmark_added_outlined`, `I` → `lightbulb_outlined`. Toolbar/action icons use the
matching baseline Material glyphs (`add`, `arrow_back`, `expand_more`, `chevron_right`,
`close`, `delete`, `drag_handle`, `visibility`, `folder_open`, `history`, `edit`, `refresh`,
`settings`, `undo`). Alternate launcher variants use their state glyph: `check` →
`check_box_baseline`, `star` → `star_baseline`, `question` → `help_outline_baseline`,
`in-progress` → `timelapse_baseline`, `important` → `priority_high_baseline`.

| Char | State name | Meaning | markview glyph | Android vector (reference app icon list) | Mocha role |
|---|---|---|---|---|---|
| ` ` | Todo | unchecked | 󰄰 | check_box_outline_blank (rounded-square outline) | overlay2 `#9399b2` |
| `x` / `X` | Done | checked / done | 󰗠 | check_box (filled rounded square + check cutout) | green `#a6e3a1` |
| `/` | In progress | in progress / partial | 󱎖 | timer / pie ring | teal `#94e2d5` |
| `>` | Paper Plane | forwarded |  | paper plane (send) | blue `#89b4fa` |
| `<` | Business | scheduled | 󰃖 | briefcase | blue `#89b4fa` |
| `-` | Cancelled | cancelled (struck) | 󰍶 | circle with minus | overlay2 `#9399b2`, text dimmed + struck |
| `?` | Question | question | 󰋗 | circled question mark | peach `#fab387` |
| `!` | Important | important | 󰀦 | exclamation mark | orange/peach (`PEACH`) `#fab387` |
| `*` | Star | star / favorite | 󰓎 | star | yellow `#f9e2af` |
| `"` | Quote | quote | 󰸥 | format_quote | mauve `#cba6f7` |
| `l` | Location | location | 󰆋 | compass (explore) | green `#a6e3a1` |
| `b` | Bookmark | bookmark | 󰃀 | bookmark | mauve `#cba6f7` |
| `i` | Info | info | 󰰄 | circled info | blue `#89b4fa` |
| `S` | Saved | saved / signed |  | bookmark_added | green `#a6e3a1` |
| `I` | Idea | idea | 󰛨 | lightbulb | yellow `#f9e2af` |
| `p` | Pro | thumbs up |  | thumbs up | green `#a6e3a1` |
| `c` | Con | thumbs down |  | thumbs down | red `#f38ba8` |
| `f` | Fire / Urgent | flag replacement | 󱠇 | flame / fire | peach `#fab387` |
| `k` | Key | key |  | key | yellow `#f9e2af` |
| `w` | Birthday cake | celebrate |  | birthday cake with candle | pink `#f5c2e7` |
| `u` | Up stocks | up | 󰔵 | zigzag trending-up line | green `#a6e3a1` |
| `d` | Down stocks | down | 󰔳 | zigzag trending-down line | red `#f38ba8` |

**Icon set follows the reference app list:** rounded-square Todo / green Done checkboxes,
teal timer for In progress, gray circle-minus for Cancelled, orange/peach `!` Important, circled
question, paper-plane, **briefcase for Business (`<`)**, bookmark, **flame for Fire / Urgent
(`f`)**, star, info, **compass for Location (`l`)**, thumbs up/down, key, **zigzag up/down
stock lines for `u`/`d`** (not circled arrows), and a **birthday cake for `w`** (not a party
cone). State names above are used for accessibility descriptions only; the picker tiles show
only the single symbol/letter. **Only two state icons are filled: the Done checkbox and the
In progress timer/pie**; every other state icon uses its **outline/line (stroke-based)
version**, never a filled silhouette. UNCHECKED and CHECKED use **rounded-edge rectangle
checkboxes**, not circles: unchecked is an `OVERLAY2` rounded-square outline; checked is a
`GREEN` rounded-square tile with a transparent (dark) check cutout.

Checked letter casing: reading accepts both `x` and `X`. Writing preserves the casing of a
task that was already checked; checking a previously unchecked task uses the document's
dominant checked casing (most frequent of `x`/`X` in the file), defaulting to `x`.
States `>`/`<` on a heading line are **not** collapse flags; collapse applies to headings only.

### 4.5 Other markview styling (Catppuccin Mocha defaults, resolved through theme roles)

All colors below are **semantic roles**, not hard-coded hex. The active theme (default
Catppuccin Mocha) supplies the role values; the Mocha hex values are listed as the defaults.
See 7.6 for themes and the main accent setting.

- Base `#1e1e2e`; mantle `#181825` (top bar/widget background); crust `#11111b`;
  surface0/1/2 `#313244`/`#45475a`/`#585b70`; overlay0/1/2 `#6c7086`/`#7f849c`/`#9399b2`;
  subtext0/1 `#a6adc8`/`#bac2de`; text `#cdd6f4`.
- Accent roles (each theme defines all 14): rosewater `#f5e0dc`, flamingo `#f2cdcd`,
  pink `#f5c2e7`, mauve `#cba6f7`, red `#f38ba8`, maroon `#eba0ac`, peach `#fab387`,
  yellow `#f9e2af`, green `#a6e3a1`, teal `#94e2d5`, sky `#89dceb`, sapphire `#74c7ec`,
  blue `#89b4fa`, lavender `#b4befe`.
- Headings H1–H6: **chevron + colored bold title only — no H1–H6 badge/icon or level text
  before the title**. Accent roles: **H1 red `#f38ba8`**, H2 peach, H3 yellow, H4 green,
  H5 sapphire, H6 mauve. Text size scales down with level (H1 ~24sp … H6 ~16sp).
- Collapse chevron: `expand_more` when expanded, `chevron_right` when collapsed, tinted with
  the heading color; tapping the heading toggles.
- List markers (markview colors): minus bullet `●`/vector dot in yellow/peach, plus `◈` in
  green, star `◇` in sky, ordered numbers in blue; task lists replace the marker with the
  checkbox icon, matching markview's `conceal_on_checkboxes`.
- Completed styling (reference app): checked `x`/`X` tasks show the green check icon and
  dimmed `overlay2` struck-through text; `-` cancelled shows the red block icon and
  struck-through dimmed text; all other custom states keep bright `text`-colored text.
- Inline: bold = bold + text, italic = italic, strikethrough = line, code = monospace text on
  surface0 with peach text, links = blue underline-ish.
- Checkbox state colors in 4.4 map to accent roles (green, yellow, sapphire, red, overlay2,
  blue, mauve, peach), so they recolor with the theme while keeping the same hierarchy.

### 4.6 Full Markdown chunks, cards, and view modes (Phase 15)

The app reads full Markdown files, not only task lists. A **chunk** is a pure, view-only
projection over the parsed blocks (never a file format change and never rewritten to disk).
Chunks are computed from the parsed document in document order; blank separator lines do
not split chunks and their bytes remain preserved for spacing and edits. **The purpose of
chunking is isolation:** each chunk can be modified/reordered according to the kind of
content inside it without rewriting, reformatting, or disturbing the majority of the rest
of the Markdown file. Edits and moves operate only on that chunk's exact source line range;
content chunks stay byte-for-byte intact when todo chunks/items elsewhere are edited or
moved, and moving/reordering a chunk never reflows surrounding Markdown content.

- **Todo chunk (`{}`)** — a maximal contiguous run of todo-relevant blocks: ATX headings and
  task items (all 22 states, checked and unchecked). Consecutive headings/tasks separated
  only by blank lines coalesce into one todo chunk. Heading lines are **always** todo-relevant
  and never belong to a non-todo chunk.
- **Content chunk (`()`)** — a maximal contiguous run of non-todo blocks: prose/paragraphs,
  plain bullet/ordered list items (including their continuations/children), fenced and
  indented code blocks, HTML comments/blocks, thematic breaks, blockquotes and GFM pipe
  tables. Consecutive non-todo blocks coalesce into one content chunk even when they are
  different block types.
- **Smart heading handling (special case):** a heading always starts/joins a todo chunk. If
  the heading is followed (ignoring blank lines) by a task before any non-todo block, the
  heading and those tasks are one todo chunk (e.g. `## nice` + blank line + `- [x] done`).
  If non-todo content comes between a heading and the next task, the heading forms its own
  todo chunk before that content chunk and the later task starts a new todo chunk (matches
  the owner example below). Empty/heading-only sections still produce a todo chunk.
- **Mixed/nested list trees:** tasks are todo items. Plain list items whose subtree contains
  no task belong to content chunks. A plain parent list item that is structural context for
  nested task(s) stays with those task(s) inside the todo chunk as non-reorderable context;
  indent/depth and original line ranges are preserved. Task continuation lines stay
  attached to their task (and move with it); they are not individual reorderable items.
- **Heading collapse:** the file `# >` flag still controls visibility in both view modes: a
  collapsed heading hides its cascading markdown section (nested subheadings, tasks, and
  content chunks until the next heading of level ≤) while the heading row/card remains.
  Collapse state is written only via the existing surgical heading-line edit.
- **Stable identity:** each chunk gets a stable view anchor derived from its source line
  range plus boundary line hashes/occurrence so UI-only state can survive reparse where
  practical; chunk IDs are never persisted into the Markdown file.

Example projection:

```md
# heading
- stuff
content
etc
- [ ] this todo

## nice

- [x] done

more lroem ipsum

- [p] ok
```

```text
{ # heading }
( - stuff / content / etc — content chunk )
{ - [ ] this todo }
{ ## nice + - [x] done }
( more lroem ipsum )
{ - [p] ok }
```

**View modes:**

1. **Todo view** (default) — flatten only todo chunks as the existing clean heading/task
   list; content chunks are hidden entirely (no cards, no placeholders). This state has
   **Todo view** (tap/hold interactions, no edit chrome) and **Todo edit** (existing edit
   chrome: handles/FABs/swipe/inline/menus); all todo controls turn on only here, with
   Todo view/edit chosen via the combined ribbon mode button.
2. **Card mode (All view)** — flatten every chunk in document order; **all chunks appear as cards**
   (todo chunks and content chunks alike). Content cards show a compact card header/summary
   and are collapsible/expandable as view-only state (default expanded; not written to the
   file). Todo cards show their headings/tasks with the existing styling and controls.
   Content cards render non-todo Markdown readably (prose, lists, quotes, thematic breaks,
   monospace code, pipe tables) using theme roles; unknown/unsupported Markdown stays
   visible as raw prose rather than being dropped.

**All-view (card mode) reorganising and read-only todo interactions:**

- **Card reorder by press-and-hold:** in All view/card mode, pressing and holding any card
  (todo or content chunk) starts moving the whole card chunk (no card drag handle icon).
  Moving a card moves its exact contiguous source line range byte-for-byte (trailing blank
  separator lines owned by the chunk; existing final-newline preservation), preserving line
  endings and content; drop indicators target before/after card boundaries; self/no-op
  drops write nothing and produce no Undo pill. **Chunk isolation:** moving/editing one chunk
  never reparses/re-renders or rewrites any other chunk's Markdown bytes; content chunks
  remain verbatim when todo chunks are moved, and ordinary Markdown content inside content
  cards is never altered by card moves.
- **Card mode does not allow interactions with todo items:** in All view/card mode todo
  items/headings are display-only — no checkbox toggle/state picker, no heading collapse
  toggle, no inline text edit, no menus, no swipe delete, no per-item drag handles/reorder,
  no FAB add-task/add-heading. Todo items are interactive/edited/toggled/collapsed/
  reordered/deleted/added only in **Todo view** (existing controls). Content-card headers
  still collapse/expand view-only, content links and callout fold markers still work, and
  cards can be moved with press-and-hold.
- **Content cards are read-only for Markdown content in v1:** individual prose/list/
  continuations/code/table/blockquote lines get no inline editor, no item drag handle, and
  no swipe delete; only the whole card can be moved/collapsed (ordinary Markdown content
  lines are never individually reordered). Undo pill semantics apply to card moves.
- **Todo view is the only view showing non-todo Markdown:** Todo view hides every content
  chunk (including plain context/list bullets in mixed list trees; nested task items still
  show as tasks, and task continuation lines stay attached to their tasks).
- **Widget remains Todo view:** the home-screen widget ignores all content chunks and
  continues showing headings/tasks only.

**Full Markdown + extended Markdown reading (content chunks):** All view supports full
Markdown plus common extended syntax, readably rendered with theme roles and never written
back or reformatted:
- **Lists:** unordered (`-`/`*`/`+`), ordered (`1.`/`1)`), indented/nested lists at
  arbitrary depth with mixed markers, loose/tight lists, continuation lines and nested
  child blocks; nested ordered numbering/indent guides remain readable.
- **Inline:** bold, italic, bold+italic, strikethrough, inline code snippets, links and
  autolinks (tap opens http/https/mailto externally through the framework; no in-app
  network), hard/soft line breaks, backslash escapes; unsupported inline markers stay
  literal. Raw inline Markdown remains editable only for headings/tasks (content-card
  lines are read-only in v1).
- **Blocks:** paragraphs, GFM pipe tables (header/alignment/cells rendered in a grid),
  blockquotes (nested), thematic breaks, fenced code blocks with info strings, indented
  code blocks, HTML comments/blocks and headings/prose. Unknown/unsupported syntax falls
  back to visible raw prose rather than being dropped.
- **GitHub alerts and Obsidian callouts:** blockquote callouts are recognized and rendered
  as themed callout cards with an icon/accent color, title, and body; all GitHub alert
  kinds (`[!NOTE]`, `[!TIP]`, `[!IMPORTANT]`, `[!WARNING]`, `[!CAUTION]`) and the full
  Obsidian callout family/aliases (`note`, `abstract`/`summary`/`tldr`, `info`/`todo`,
  `tip`/`hint`/`important`, `success`/`check`/`done`, `question`/`help`/`faq`,
  `warning`/`caution`/`attention`, `failure`/`fail`/`missing`, `danger`/`error`, `bug`,
  `example`, `quote`/`cite`, plus custom type fallback) with optional `+`/`-` fold markers
  (view-only collapse, default expand/collapse honored). Nested callout content and
  blockquotes render inside the callout body.
- **Fenced code syntax highlighting (aim, budget-dependent):** a lightweight built-in
  pure-Kotlin tokenizer/highlighter (no third-party library) colorizes keywords, strings,
  comments, numbers, literals and operators for common info-string languages (e.g. Kotlin,
  Java, Python, JavaScript/TypeScript, JSON, Shell, C/C++, CSS/HTML, Markdown, SQL, Rust,
  Go); unknown or absent languages render plain monospace. Highlighting must stay within
  the existing APK/performance budgets; if it threatens the ≤ 500 KB release budget it is
  kept lightweight and falls back to plain monospace rather than adding a heavy dependency.
- **Widget scope:** the widget is complete as shipped; it remains todo-only and never
  renders full Markdown, content chunks, cards, callouts, tables or code highlighting.

Extended reading constructs added to the `:core` parser for content chunks: GFM pipe tables,
blockquotes (including GitHub/Obsidian callouts and fold markers), thematic breaks,
indented code blocks, nested/ordered/bullet lists with mixed markers/continuations,
inline/code-span/link/autolink spans and fenced-code language info (existing fenced
code/comments/prose/task/heading parsing stays lossless). Unsupported syntax falls back to
visible prose/raw lines; no third-party parser is added.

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
| `deleteBlock(blockId)` | Remove the block's whole line range (children included; heading deletion cascades through nested subheadings/content until the next heading of same or higher level); no-op on protected constructs |
| `moveUp/moveDown(taskId)` | Swap the task's whole line range with the previous/next sibling subtree; bytes inside both subtrees unchanged (blank-line separators kept attached to the right blocks) |
| `moveChunk(chunkId, position)` | Move a whole todo/content chunk (exact contiguous raw line range, including all child blocks) before/after another chunk card; bytes inside the chunk unchanged, blank-line separator convention applied only at the boundary; no-op when position unchanged |
| `indent(taskId)` / `outdent(taskId)` | Shift every line of the subtree by one indent step (2 spaces; or matching sibling's unit); outdent stops at column 0 and respects list validity rules |
| `setCollapsed(headingId, bool)` | Insert or remove only the `>` + one space directly after `#{n} ` in the heading line |
| `editHeading(headingId, level?, title?)` | Rewrite hashes/title on that line only, preserving collapse flag and closing hashes style |
| `insertTextUnderTask` | Not in v1 (bound to growth); see Non-goals |

Content-chunk lines (prose/ordinary lists/code/tables/quotes/comments) are protected from
individual edits, per-line moves and deletion; only whole-card moves/collapse are allowed.
`deleteBlock` remains refused for protected blocks. All edits still reference parsed source
ranges and preserve untouched bytes.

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
  name in `SharedPreferences` (`com.renderinguser.todomd.prefs`). Display name via
  `OpenableColumns.DISPLAY_NAME`. No storage permissions in the manifest.
- **Recent files (history):** every opened file is pushed onto a most-recent-first history
  list (max 10 entries), with one entry marked as current. Each entry stores:
  - the persistable SAF URI string;
  - the display name (`OpenableColumns.DISPLAY_NAME`);
  - a human-readable **full file path** for display in the quick-switch popup, resolved from
    the SAF document id: external-storage `primary:<rel>` → `/storage/emulated/0/<rel>`,
    `<volume>:<rel>` → `/storage/<volume>/<rel>`, `raw:<path>` → `<path>`; any other provider
    falls back to the percent-decoded document URI (or decoded document id if it starts with
    `/`). The resolver is pure Kotlin and unit-tested.
  History persistence is versioned: v2 encodes URI, display name and path; old v1 entries
  (URI + name only, already on devices) still decode, deriving the path from the URI.
  The **top-left title text** is the switcher: selecting an entry makes it current and loads
  it. Persisted URI permissions are kept per entry, so switching back works without
  re-picking. Forgetting a non-current entry (long-press in the popup) removes it and
  releases its permission; the current file cannot be forgotten (and its permission is never
  released there). The current URI and history state are stored in `SharedPreferences`.
  Tapping the title with an empty history opens the picker; there is no separate history
  icon/button.
- The folder icon re-opens the picker and adds the chosen URI to history as the new current
  file (an already-present URI is moved to the top instead of duplicated, updating its name
  and path).
- **Open with Markdown files:** `MainActivity` is also registered as an `ACTION_VIEW` /
  `CATEGORY_DEFAULT` handler via **split intent filters**: one MIME-only filter for
  `text/markdown`, `text/x-markdown`, `application/x-markdown` with `content`/`file`
  schemes (so providers whose URIs omit the `.md` filename still match), plus a generic
  filter for `text/plain`, `application/octet-stream` (and `*/*`) constrained by
  `.md`/`.markdown` path patterns for file managers that mislabel MIME types. On cold start or `onNewIntent` (singleTop), a
  VIEW intent with a supported URI takes the offered persistable read/write permission
  (read-only fallback; no new manifest permissions), adds/moves the URI to recent files as
  current, resolves its display name/path, and loads it through the normal document pipeline
  in the current mode; malformed/non-file VIEW intents are ignored. Persistable permission
  is only taken when the intent actually carries `FLAG_GRANT_PERSISTABLE_URI_PERMISSION`
  (calling `takePersistableUriPermission` on a transient-only grant can drop the activity's
  temporary access). The real filesystem path is resolved for display/recent entries from
  MediaStore (`_data`/`relative_path` + display name), externalstorage document ids, or
  `file://` URIs, so file managers' `content://` identifiers are not shown as paths. If the
  content URI is not readable (e.g. Samsung Resolver drops the temporary grant for My Files)
  and the resolved path cannot be read because All files access is not granted, the app
  prompts for the system `MANAGE_EXTERNAL_STORAGE` Special App Access permission and opens
  the resolved file path on return; once granted it prefers direct file-path read/write
  (survives restarts). If declined, the existing "tap to pick again" SAF fallback applies;
  legacy API < 30 uses SAF.
  Candidate URIs from `intent.data`, `ClipData` and `EXTRA_STREAM` are tried in order
  (including a derived MediaDocuments URI for MediaStore fluid URIs), preferring the first
  readable one to cope with file managers that attach the grant to a different URI than
  `data`. The widget and
  existing file/open behavior are unchanged.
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
Mocha window/status/navigation colors and dialog themes (surface0 background, text color,
blue/mauve buttons). Layout mirrors the reference screenshots: file-switcher title + three
icon buttons on top (combined 3-state mode button, folder, settings), document list in the
middle (flat in Todo view/edit; cards in Card mode), floating **H+** / **+** buttons in Todo
edit mode.

### 7.1 Top bar (programmatic horizontal `LinearLayout`, height ~56dp + top inset, mantle background)

- Left: a clickable **file-switcher title**, bold, ~22sp, active main-accent color (lavender
  `#b4befe` by default), ellipsized, filling the ribbon's full remaining width up to the
  four icon buttons with inner start padding (16dp + left inset) so the text aligns at the
  left page padding. **Tap feedback is a bounded rounded-rectangle ripple spanning the full
  title clickable bounds all the way from the left content edge (start inset) to the icon
  buttons — never a borderless/partial circle stopping after the first character — and is
  clipped to the title bounds so it never extends up into the status/notification-bar
  area.** Its text is the open document's display name; when no file is open it reads
  **`select file`** (not `todo.md`).
  - No recent files yet → tapping performs the same action as the folder icon (opens the SAF
    document picker).
  - Recent history non-empty → tapping opens the quick-switch popup anchored at the top-left
    (below), not a centered dialog.
  - The title updates on picker selection, history switch, and external restart restore.
- Right, three icon buttons (~48dp touch targets, tinted with the active theme's main accent,
  lavender `#b4befe` by default):
  1. **Combined 3-state mode button** — one ribbon button for the three mutually exclusive
     app states (icons: checklist for **Todo view**, pencil for **Todo edit**, cards/document
     for **Card view**; accessible content description names the current state and hints tap
     cycles / long-press chooses):
     - **Todo view** (default): only headings/tasks (non-todo Markdown hidden); tap task
       toggles, heading tap/chevron collapses, hold pickers work; no drag handles/FABs.
     - **Todo edit**: Todo view + edit chrome (row drag handles, swipe delete, inline edits,
       task/heading menus, H+/+ FABs). Existing edit mode.
     - **Card view**: full Markdown chunks as cards; todo items/headings read-only; content
       cards collapse/expand, links/callout folds work; press-and-hold any card moves the
       whole chunk. Card view and edit mode are mutually exclusive (no edit chrome/FABs).
     - **Single tap** cycles Todo view → Todo edit → Card view → Todo view.
     - **Long press** opens a small themed **icon-only dropdown popup** anchored directly
       below the mode button (opens downward, no dialog/title/text), containing a vertical
       stack of the three state icons (checklist, pencil, cards); the popup **has no outer
       background or outer border** — only each button has its own square outlined
       `MANTLE` surface (subtle `SURFACE0` outline; current state uses accent icon/accent
       outline without a lighter fill), with small gaps between buttons; accessible content
       descriptions name the states; tapping an icon applies that state immediately and
       dismisses, outside tap/Back dismisses.
       Persisted in prefs as normalized
       `view_mode` (`todo`/`all`) + `edit_mode` (`card` implies `view_mode=all`,
       `edit_mode=false`; `todo edit` implies `view_mode=todo`, `edit_mode=true`; `todo
       view` implies both false/todo). Legacy prefs normalize deterministically (Card takes
       precedence if `view_mode=all`).
  2. **Folder**: opens the SAF document picker and switches to the chosen file.
  3. **Settings** (gear): opens Settings (see 7.6).
- There is **no clock/history icon** on the ribbon; switching files from history lives on the
  top-left title text.
- **Window insets / edge-to-edge:** the activity draws edge-to-edge (enforced on Android 15+
  with targetSdk 36, enabled explicitly on API 26–34). The top bar's mantle background extends
  behind the status bar and its content is padded down by the status-bar/cutout top inset
  (height = 56dp + top inset) so status-bar icons never overlap the title or ribbon icons.
  The mantle ribbon background spans the full screen width including landscape left/right
  system-bar/cutout side insets; horizontal insets are applied only to top-bar inner padding
  and content-area horizontal padding, never to the root container, so the ribbon reaches
  both screen edges. Content clears the navigation bar via bottom padding and landscape
  cutouts via content horizontal padding.
- **Ribbon shadow:** the top bar/ribbon has elevation (`dp(6)`) so it casts a soft shadow
  onto the main content below it.
- No other chrome in the top bar. Empty state: centered title, one-line explanation, and an
  "Open a Markdown file" button.
- **Button/popup styling (owner directive 2026-12-18):** button/popup/card rectangle
  corner radii are controlled by the global **Corner roundness** setting (§7.6; default
  0dp = square). Popups and action buttons that previously used `SURFACE0`/`CRUST` use the
  ribbon color `MANTLE` with a subtle `SURFACE0` border (file quick-switch popup, 3-state
  mode dropdown, Settings reset-accent and Widget background buttons, WidgetConfigActivity
  file/theme/action buttons, background editor "Use theme color" button, FABs/Undo pill/
  title ripple); selected items use accent stroke/icon without a lighter fill.

**Quick-switch file selector (ribbon dropdown, not centered):** opened by tapping the
top-left title when history is non-empty. It is a framework `PopupWindow` that expands as a
**full-width square (0dp corners) horizontal rectangle directly below the ribbon** (x=0,
y=topBar.bottom, width=screen/ribbon width, no gap) using the **same `MANTLE` color as the
ribbon**, with no rounded corners or border, and **casts an elevation shadow onto the content
below it** — visually an extension of the ribbon. It is not a centered `AlertDialog`. It
lists up to 10 opened files most-recent-first; each row shows:

- the **file name** (15–16sp; current entry accent-colored, bold, with a `current` marker;
  other entries in normal `TEXT` color);
- directly beneath it the **full file path** (from the history entry's resolved path,
  e.g. `/storage/emulated/0/Documents/todo.md`) in small 11sp `SUBTEXT0` text, wrapped so the
  whole path is readable, not just the basename.

Tap a row to make it current, load it, and dismiss the popup. Long-press a non-current row to
confirm forgetting it (removes it and releases its persisted URI permission; the current row
shows a toast and is kept). Popup state lives in `SharedPreferences` together with the current
URI; the popup is dismissed on pause and follows the active theme/accent.

### 7.2 Document view (`DocumentView : View` inside a `ScrollView`)

- Measures to total content height; `ScrollView` provides fling/scroll logic.
- Flattening produces visible rows only (collapsed headings, hidden content chunks in Todo
  view, and collapsed content cards skipped/represented by a header stub).
- Row kinds: `HeadingRow`, `TaskRow`, `ContinuationRow`, plus for All-view cards
  `CardHeaderRow`/`ContentCardChunkRow`, `BulletRow`, `ProseRow`, `CodeRow`,
  `BlockQuoteRow`, `TableRow`, `RuleRow` (comment rows hidden/read-only). Todo view emits
  only heading/task/continuation rows from todo chunks.
- **Todo view / All view (PLAN §4.6, Phase 15):**
  - **View-mode scroll anchoring:** switching between Todo view/Todo edit/Card view keeps
    the reader roughly at the same place — before rebuilding rows the view captures the
    top visible row's source line + pixel offset, and after layout (even when content cards
    expand above/below) scrolls so the same source line remains at that offset (falling
    back to the next visible line if the old row is hidden in the new mode).
  - **Todo view** is the clean filtered todo list: only headings and tasks (including
    headings with no tasks), no content chunks/placeholders. Tapping a task toggles, heading
    tap/chevron collapses with the existing animation, task/heading menus/FABs/drag/swipe
    edits work as specified. A plain context bullet kept inside a todo chunk (ancestor of a
    task) is non-reorderable context, not a regular editable bullet.
  - **All view** renders every todo chunk and content chunk in document order as
    **cards**: rounded `MANTLE` cards (same color as the ribbon) with a subtle `SURFACE0`
    stroke, 16dp page margins and 12dp vertical gaps between cards; todo cards contain their headings/tasks/continuations; content cards
    have a compact header row (summary/first line + chevron) and render prose, nested/ordered
    bullets, fenced/indented code, blockquotes, thematic breaks and pipe tables readably,
    with theme colors and no hardcoded hex. Content cards are expanded by default and can
    be collapsed to the header stub via tap/chevron (view-only state, never written to the
    file; resets on file switch/reopen); content-card lines are read-only in v1 (no inline
    edit, per-line drag handle, swipe delete or context menu). All-view content-card taps
    on links follow the existing "no-op in v1" link rule; scrolling/touch cancellation
    behavior matches the document rows.
  - In card mode todo items/headings are read-only (no checkbox toggle/state picker/
    heading collapse/edit/menu/swipe/item drag/FABs); press-and-hold a card moves the whole
    card chunk. Todo-view is where todo items remain fully interactive (toggle, state
    picker, heading collapse, inline edit, swipe delete, menus, item/heading reorder, FABs).
    Theme/accent styling resolves through the active theme.
- Each row layout is a `StaticLayout` (built with spans) + icons/indent metadata; cached per
  document change and view width. Heights are computed at measure time; drawing only touches
  rows intersecting `canvas.clipBounds` (fast for thousands of rows).
- Vertical rhythm: headings have top padding scaled by level; tasks ~40–44dp min touch height;
  indentation = 18dp per depth (capped at 10 levels with guide lines in surface1); checkbox
  icons ~24dp with a 40dp hit target; 16dp horizontal page padding; generous spacing between
  top-level sections like the reference.
- **Checkbox icons:** rounded-edge rectangles, not circles — unchecked is a rounded-square
  `OVERLAY2` outline; checked is a filled `GREEN` rounded square with a transparent check
  cutout.
- **View mode** (eye):
  - Tap **anywhere on a task row** (checkbox icon, text, or blank row area) → toggle between
    empty (` `) and checked (`x`/`X`); checked → empty; any other custom state → checked.
    Optimistic repaint, then conflict-safe write. There is no separate text-tap action and
    the 24dp checkbox icon is purely visual (the whole row is the hit target).
  - **Hold** (long-press) anywhere on a task row → the bottom-sheet Set state picker for the
    other variants (below). Holding alone does not modify the file until a variant is chosen.
  - Tap a heading (or its chevron) → toggle its collapsed flag on disk. **Heading collapse
    and expansion animate in both directions (R9.19/R9.20):** a quick (~180ms) framework
    `ValueAnimator` runs for a real expanded→collapsed or collapsed→expanded document
    update. Collapse slides the heading's visible descendant rows upward toward the heading
    (clipped below the heading's bottom edge, fading as they enter it) while every row after
    that cascading section slides up by the same collapsed height to its new layout position.
    Expansion is the exact reverse: the expanded rows after the heading start shifted up as
    the collapsed layout and slide down together, with the descendant rows emerging from
    under the heading's bottom edge while following rows slide down to their expanded
    positions. **The view height animates with the content** — shrinking each frame during
    collapse and growing each frame during expansion to match the moving content's bottom
    edge — so the clipping region below the heading never collapses to zero height
    (expansion still animates even when the collapsed heading is the last row and no rows
    follow its section). **The temporary collapse/restore used while dragging a heading
    animates too:** grabbing a heading slide-collapses its descendants into the
    heading the same way, and releasing/cancelling the drag animates their expansion back
    out (reverse animation) instead of snapping. Animations are purely visual over the
    already-updated/laid-out rows (file bytes unchanged by animation); a **new touch
    `ACTION_DOWN`** (not the subsequent MOVE/UP/CANCEL events of the same gesture — the
    heading-grab collapse animation must survive the drag's own move events), theme/mode
    change or newer document update finishes/cancels immediately to the final layout, and
    system animation scale is respected.
  - Hold a heading or bullet row → context-menu hook (Phase 9); continuation/prose taps are
    no-ops.
  - **Scrolling/touch cancellation cancels any pending long-press:** holding a finger down
    while a scroll starts must never open the state picker or a context menu.
  - No drag handles, no FABs, no inline text editing.
- **Edit mode** (pencil):
  - **Todo view edit mode:** adds `≡` drag handle at the right edge of every task and
    heading row (subtext0 color); swipe-left on a heading/task row deletes it; tap checkbox
    toggles; **tap task text or a heading title edits it in place with an inline styled
    `EditText` overlay (no popup dialog)**; tapping a heading chevron toggles collapse;
    holding a task row opens the state picker; **holding a heading opens the heading-level
    bottom sheet**; holding a task/heading drag handle opens its context menu (heading
    handle menu: rename inline, change level, add below/after, move section, expand/
    collapse, delete); collapsing via the menu or heading chevron/tap uses the same
    slide-into-heading collapse animation. **Card mode edit mode:** no todo item handles/
    menus/inline editors; press-and-hold any card (todo or content) starts whole-card move
    (§7.3); content-card lines stay read-only.
  - Inline text editing: the overlay sits exactly over the row's text area (same color/
    size/bold styling and wrapping where practical), commits on IME Done or focus loss via
    the conflict-safe edit engine, cancels on Back, and keeps the checkbox/chevron and
    handle visible/operable. The window uses `SOFT_INPUT_ADJUST_RESIZE` and applies live
    **IME insets to the content bottom padding** so the list (and FABs/undo pill) resizes
    above the on-screen keyboard and bottom rows are never covered by it.
  - Bottom-right FABs (56dp rounded squares, 16dp radius, 12dp gap, hidden in view mode)
    sit in a **horizontal row: H+ to the LEFT of +**, both bottom-aligned at the content
    bottom-right (`+` at the corner, `H+` immediately left): **+** (theme blue role
    `#89b4fa`, or lavender when blue is the chosen accent; crust-colored glyph) immediately
    appends an **empty task (`- [ ]`) at the very bottom of the list/document**,
    scrolls/navigates to it if needed and opens the inline editor with the keyboard; **H+**
    (main accent; Mocha default lavender `#b4befe`, crust-colored glyph) immediately appends
    an **empty heading at default level H1 (the highest level) at the bottom of the
    document** with blank-line separation, navigates to it and opens the inline editor with
    the keyboard. **Holding H+ opens the bottom-sheet H1–H6 level picker first; choosing a
    level appends the new empty heading at that level from the start** (then scrolls/opens
    inline keyboard). No add-task/add-heading popup dialogs. **Edit-mode scroll list bottom
    clearance:** because the FAB row overlays the list at bottom-right, edit-mode scroll
    content gets bottom padding (FAB height + bottom margin + breathing room, ~88dp) so the
    last rows and their `≡` handles can scroll fully above the FABs; view mode has no extra
    padding, and auto-scroll/inline-edit `scrollBlockIntoView` accounts for this padding so
    newly added/edited bottom rows stay visible above the FABs (and above IME).
- Accessibility baseline: row content descriptions, checkbox click action names; deeper
  TalkBack virtual-node support is a stretch goal (not required for v1).

### 7.3 Edit-mode gestures

**Drag to reorder** (edit mode only): touching the `≡` handle starts a block drag (parent
`ScrollView` interception is disabled for the gesture). **All-view cards (Phase 15):** pressing and holding any card (todo or content chunk, in
view or edit mode) starts a whole-card drag, floats the card rows with the finger, shows a
2dp accent gap at valid before/after card boundaries (never inside a card), auto-scrolls
with the same edge-ramp rules, and on drop moves the entire contiguous chunk line range
byte-for-byte with `moveChunk` (Undo pill "Moved · Undo"; no-op releasing at original slot).
Card mode does not allow todo-item interaction: no item drag handles, swipe delete, inline
editing, toggle/state picker, heading collapse, or menus on todo rows. Item/heading
reordering via row handles exists only in Todo view (heading/task rows; content chunks are
hidden there). The detailed row-drag rules below apply only to Todo-view reorderable
heading/task rows and their valid drop targets. The dragged row floats with the
finger; other rows stay put while a 2dp accent gap line marks the drop position (before or
after a row of the same heading section, or inside a parent when horizontal position/indent
target indicates nesting). Auto-scroll when the drag pointer is within ~48dp of the
top/bottom viewport edge, continuously each animation frame while held near the edge; the
scroll is resolved through the ancestor `ScrollView` chain (the document view is wrapped
in `documentContainer`, so never assume the direct parent is the `ScrollView`), keeps the
floating row under the stationary finger by advancing the drag offset/pointer content
coordinate by the actual scrolled amount, and re-resolves the drop target against the full
document rows so both items and headings can be dragged beyond what was initially visible.
**Scroll speed ramps linearly with how far the drag is into the edge zone**: zero at the
inner edge-zone boundary, increasing to a capped max speed (~24dp/frame, ~1440dp/s) at the
viewport edge and beyond (dragging past the edge holds max speed); fractional pixel
remainders are accumulated between frames so slow speeds still scroll smoothly. On release
the whole
subtree (children + continuation lines) is moved as one block to the drop position; indent is
adopted from the new siblings (or nests under the preceding task), and the edit is written.
**Reordering todo items has full placement freedom within the document/cards:** a dragged
task (or heading) can drop before/after headings or tasks (including across different
heading sections) in the active view, or as a child of eligible list items where nesting
applies, adopting destination indentation/structure; in All view, card-level drops target
card boundaries so a task/card can be placed between any two chunk cards without modifying
content-card internals. Plain Markdown lines/blocks inside content cards are never
individually reordered. **Returning a dragged block to
its original slot is always a valid no-op drop:** while the floating row is back over its
own original position a 2dp accent indicator marks that original slot, and releasing there
leaves the document byte-for-byte unchanged (no write, no "Moved · Undo" pill); releasing on
the equivalent adjacent boundary also performs no change instead of rewriting blank lines or
re-indenting. Own-subtree/self drops are refused and invalid drops cancel with a snap-back.
**Grabbing a heading's drag handle keeps the normal document rows visible and in place**
(all items/tasks/bullets/prose/code and other headings stay laid out normally, respecting
their own collapse state — no headings-only compaction that makes the list jump) while
**temporarily collapsing only the dragged heading's own cascading descendant section
(its child headings, nested items/content)**. During the drag only the single grabbed
heading row floats (never multiple headings/children dragged together), and the collapsed
subtree is hidden from the drag layout; the entire cascading child subtree still moves with
the heading on drop. Heading drops target the remaining visible/other headings —
before/after any heading or onto any higher-level heading (including an **ancestor** of
the dragged heading, at any level gap such as H3 onto H1) to append the moved cascading
section at the end of that heading's section as its child subsection. **Heading drop
targeting snaps to the nearest valid heading drop gap** rather than selecting a heading
row by its center, so moving slowly up/down steps monotonically and never jumps between
distant positions: valid gaps are the line immediately above each visible heading row
(`Before` that heading) and the end of each heading's cascading section (bottom of its
last visible non-dragged content row, `After`/`ChildOf`), plus the dragged heading's
original slot as a no-op gap. The dragged heading's own subtree is excluded from gap
calculations; coincident gaps (e.g. after one section = before the next heading = child
of a containing heading) are deduplicated deterministically (prefer original no-op, then
`Before` next heading, then section-end `ChildOf`/`After`) so the target/position and
indicator never flicker between equivalent spots. Dragging H3 to the gap right above H2a
places it before H2a — right under its H1 parent — while other gaps place it at other
valid heading boundaries. Dropping into the dragged heading's own subtree or onto a
same/deeper-level heading as a child is refused and normal document rows/collapse state
restore on drop/cancel. **Heading drop indicators only appear at valid heading
boundaries:** above a heading row (before it) or after a heading's entire cascading section
at the bottom of its last visible content row (for after/onto a heading) — never between a
heading line and its own items/content, and never at a spot where releasing would not
place the heading there. Dropping "after" a heading or onto a parent targets the end of
that heading's section, so the 2dp line matches the actual insertion point. Moving/deleting a heading section cascades through nested
subheadings/content until the next heading of the same or higher level.

**Swipe to delete** (edit mode only): dragging a row left past ~35% of the view width (or
96dp) with a quick release deletes that block. A live translation/alpha fade follows the
finger while a **`RED` row backing with a `CRUST` trash/delete icon on the right** is
revealed behind the moving row (the row content carries an opaque `BASE` backing so only
the uncovered right strip shows red + trash); releasing short snaps back. Task delete
removes the subtree; a heading swipe asks for confirmation when the section contains tasks.
Content cards / ordinary Markdown lines are protected from swipe delete in v1 (whole-card
move only). After deletion a small "Deleted · Undo" pill appears bottom-left for ~5 s (or until
the next edit) and restores the exact original bytes.

### 7.4 Menus & dialogs

**Edit-mode task menu (hold `≡` handle):** `AlertDialog` with items (title = task text
preview): Set state… · Edit text (starts inline editing) · Add task below · Add heading
below · Move up · Move down · Indent · Outdent · Delete. (View-mode hold on a task opens
the state bottom sheet. In card mode todo items/headings have no menus (read-only); regular
Markdown lines have no item handle/menu in v1. Whole-card move is press-and-hold; content
cards collapse/expand by tapping their header.)

**Heading level picker (hold a heading row/title/chevron):** a framework bottom-sheet
`Dialog` matching the variant sheet (transparent window, `Gravity.BOTTOM`, slide
animations, dark compact `MANTLE` sheet with 16dp top radius, 40×4dp `SURFACE2` handle,
≤50% screen height, bottom nav-inset padding) containing just a **vertical list of H1–H6
headings**: each row shows `#` repeated by level (`OVERLAY0`) and a `"H<level> Heading"`
preview in that level's heading accent color/bold type scale, with the current level
highlighted (`SURFACE1` + accent stroke or accent text). Tapping a row applies
`editHeading(level)` and dismisses; outside/Back cancels.

**Heading handle menu (hold `≡` on a heading):** Rename heading (starts inline editing) ·
Change level… (opens the heading level picker) · Add task below heading · Add heading after
· Move section up/down · Expand/Collapse · Delete section (confirm when it contains tasks).

**Set state picker (bottom sheet, not centered dialog):** opened by holding a task row.
Implemented as a framework `Dialog` with a transparent window, `Gravity.BOTTOM`, full width,
and slide-up/slide-down window animations. It uses the reference app's **dark compact**
sheet palette: sheet background `MANTLE` (`#181825`) with 16dp rounded top corners, side
padding 10dp, top padding 8dp, and bottom padding 12dp + navigation-bar inset; centered
40×4dp `SURFACE2` drag handle (2dp radius, 8dp below). The sheet is **at most half the
screen height (≤ 50%; the 4-row compact content is ~36% on the reference device)** and its
grid scrolls if it would exceed that cap. Inside is a **perfect 5-column × 4-row grid (20
cells)** of the 20 variant states with compact 3dp horizontal / 2dp vertical cell margins.
The regular UNCHECKED (` `) and CHECKED (`x`/`X`) states are **omitted from the picker**
(row taps toggle empty ↔ checked) so the grid stays complete.

States are organized into contiguous regions in row-major order:

- **Row 1 — circular badges:** `/` In progress, `-` Cancelled, `i` Info, `?` Question,
  `l` Location.
- **Rows 2–3, right 2×2 block (cols 4–5) — positive/negative pairs:** row 2 `c` Con /
  `p` Pro; row 3 `d` Down stocks / `u` Up stocks (negatives in column 4, positives in
  column 5 — the positive item is to the right in each pair).
- **Remaining 11 cells — miscellaneous:** row 2 cols 1–3 `>` Forwarded, `<` Scheduled,
  `f` Fire / Urgent; row 3 cols 1–3 `I` Idea, `*` Star, `k` Key; row 4
  `w` Birthday cake, `"` Quote, `!` Important, then `b` Bookmark and `S` Saved in cols
  4–5 — the regular bookmark sits immediately left of the check-bookmark (`S` Saved) in
  the bottom-right corner.

Each cell shows a **44dp rounded-square tile** (12dp radius, 9dp inner padding, `SURFACE0`;
the selected state uses `SURFACE1` + 2dp accent stroke; unselected tiles have no stroke)
containing the state's icon tinted in its state color and, directly beneath it, **only the
single representative symbol/letter** (`/`, `-`, `!`, `?`, `>`, `<`, `b`, `f`, `*`, `i`,
`l`, `p`, `c`, `k`, `u`, `d`, `w`, `"`, `S`, `I`) in 11sp bold `SUBTEXT0` (selected symbol
uses the accent). **No full state names or descriptions are rendered on the tiles** (they
remain in accessibility content descriptions). If the task currently holds UNCHECKED or
CHECKED, no tile is marked selected. Tapping a tile applies that state and dismisses the
sheet; tapping outside or Back cancels; external reload/pause dismisses it. Holding does not
write until a variant is chosen.

**In-place text editing:** no text-edit popup dialogs. Tapping task text or a heading
title in edit mode (content-card lines are read-only) mounts a styled `EditText` exactly
over that row's text (same
color/size/bold, transparent background, no border, text cursor accent), hides the row's
painted text while editing, and opens the keyboard with the cursor at the end. IME Done or
losing focus commits the raw inline Markdown (line breaks sanitized to spaces) through
`setItemText`/`editHeading` with conflict safety; Back cancels without writing. **When the
on-screen keyboard is closed while inline editing, the editor commits/finishes and its
cursor disappears** (no lingering focused cursor after IME hides). **Any other interaction
— touching elsewhere/another row (the first outside touch only finishes the editor and is
consumed), scrolling, dragging/reordering, swiping, collapsing/expanding headings, opening
menus/dialogs/pickers, FABs, or top-bar/file/settings controls — finishes the inline editor,
removes its cursor and hides the keyboard before the interaction proceeds**, preventing
cursor/keyboard overlap with other gestures. Empty new items open straight into this inline
editor.

**Add task (`+` FAB):** immediately appends an **empty task (`- [ ]`) at the very bottom of
the list/document**, scrolls to the new row if needed, and opens its inline editor with the
keyboard. Bottom-row scrolling uses the **absolute scroll target** (`row.bottom + margin −
viewportHeight`) and **re-runs whenever IME insets arrive/resize the list** so a newly
added bottom item ends up fully visible above the keyboard instead of being scrolled before
the keyboard opens and then hidden. "Add task below" inserts an empty sibling directly after
that item's subtree and opens its inline editor the same way.

**Add heading (`H+` FAB):** tap immediately appends an **empty heading at H1 (highest
level) at the bottom of the document** with blank-line separation, scrolls to it if needed,
and opens its inline editor with the keyboard. **Hold H+ to choose a level from the
bottom-sheet H1–H6 vertical picker and create the new empty heading at that level directly
at the bottom.** "Add heading after / below" add with H1 default next to the chosen
section/task; level can be changed afterward from the heading handle menu or by holding the
heading to open the level picker.

**Delete:** from menu removes the whole subtree (confirmation states how many tasks are
included; **heading deletion confirmation counts every task in the cascading section,
including nested subheadings, and must show the confirm dialog whenever that count is > 0**);
swipe-delete uses the Undo pill instead (heading swipe also confirms when any cascaded task
exists).

### 7.5 Edit feedback

- Optimistic local apply, then write; on failure (precondition mismatch, I/O) reload and show
  a short `Toast`.
- Undo: swipe/delete, drag-reorder, and menu move operations push the pre-edit snapshot to
  the Undo pill; the pill label reflects the action — **"Deleted · Undo"** for deletions and
  **"Moved · Undo"** for reorder/move operations — and writes the previous content back
  (subject to the same file-changed precondition check). At most one-level pill undo; deeper
  undo is not needed in v1.

### 7.6 Settings: themes & main accent

**Entry point:** the gear icon in the top bar opens `SettingsActivity` (a second framework
`Activity`, active theme applied, system back / up arrow returns to the document without
losing state). All settings live in `SharedPreferences` and apply immediately and live to the
main screen, dialogs, and widgets (`AppWidgetManager.updateAppWidget` on every widget after a
change). No app restart is needed; if a system-bar color needs refreshing the activity is
recreated only when returning to it.

**Theme model:** a `Theme` is a compact Kotlin table of semantic roles (the tables live in
`:core` as pure data so completeness is unit-tested; `:app` only resolves them into drawing):

- Base roles: `base`, `mantle`, `crust`, `surface0/1/2`, `overlay0/1/2`, `subtext0/1`, `text`
- 14 accent roles: `rosewater`, `flamingo`, `pink`, `mauve`, `red`, `maroon`, `peach`,
  `yellow`, `green`, `teal`, `sky`, `sapphire`, `blue`, `lavender`
- Metadata: display name, dark/light flag, default accent role.

Rendering resolves every color through the active theme at draw time (no XML color
resources are used for dynamic surfaces), so themes are just data and cost no APK size to
speak of. Switching themes recolors backgrounds, top bar, icons, headings, all 22 checkbox
states, inline code/links, dialogs, FABs, status/navigation bars, and the widget.

**Built-in themes (v1):**

| Family | Variants |
|---|---|
| Catppuccin | **Mocha (default)**, Macchiato, Frappé, Latte |
| Nord | Nord, Nord Light |
| Gruvbox | Gruvbox Dark, Gruvbox Light |
| Material | Material Dark, Material Light |
| GitHub | GitHub Dark, GitHub Light |
| Tokyo Night | Tokyo Night, Tokyo Night Day |
| One | One Dark, One Light |
| Rosé Pine | Rosé Pine, Rosé Pine Dawn |
| Ayu | Ayu Dark |
| Solarized | Solarized Dark, Solarized Light |
| Extras | Dracula |

Light themes include Catppuccin Latte, Nord Light, Gruvbox Light, Material Light, GitHub
Light, Tokyo Night Day, One Light, Rosé Pine Dawn and Solarized Light; dark themes include
Catppuccin Mocha/Macchiato/Frappé, Nord, Gruvbox Dark, Material Dark, GitHub Dark, Tokyo
Night, One Dark, Rosé Pine, Ayu Dark, Dracula and Solarized Dark. All palettes define every
base and accent role with valid lowercase hex; text/base contrast must pass the same
readability test in every theme.

Each palette defines values for all roles above (for palettes with fewer accents, related
roles reuse the nearest hue while keeping the same role keys).

**Main accent color:** one accent role is chosen as the app's primary accent. Settings shows
a grid of the active theme's 14 accent swatches (colored circles; selected one has a ring and
check; content description = role name) plus a "Reset to theme default" action. The accent
role key is stored (`accent_role`, default `lavender`), so the choice carries across themes
that define the same role. It drives: title, top-bar icons, H+ FAB, dialog confirm buttons,
selection highlights, settings controls, widget refresh icon, and focus/ripple colors. The
`+` FAB and links use the theme's `blue` role (falls back to `lavender` when blue is the
chosen accent). Defaults: **Catppuccin Mocha + lavender accent**. Each theme has its own
default accent role used when the user has never picked one.

**Corner roundness setting:** Settings includes a **Corner roundness** control immediately
below the **Accent color** section (above Theme): a horizontal framework `SeekBar` 0–24dp (continuous integer dp,
value readout such as `0 dp`/`8 dp`, accent progress/thumb) bound to pref `corner_radius_dp`
(default 0dp = square; range clamped 0–24). Changing it applies live to the Settings screen
and immediately persists; returning to the main screen/opening dialogs/popups/editors uses
the new radius everywhere. It drives **all rounded-edge rectangle radii in app UI**:
cards in card mode, code/table/quote containers, top-bar popup/dropdown/file-selector
backgrounds, FABs/Undo pill/title ripple mask, buttons/options/rows in Settings,
WidgetConfigActivity, WidgetBackgroundEditor, bottom-sheet surfaces/rows/tiles, theme
preview tiles/icon tiles and editor preview/channel tracks (ellipses/circles, state/action
vector icon artwork, and the home-screen widget card drawable remain unchanged). At 0dp all
these rectangles are square; increasing the value rounds them uniformly.

**Settings screen layout:** top bar with back arrow + "Settings". **Section "Accent
color" comes first, above the theme list** (swatch grid of the active theme's 14 accent
roles + "Reset to theme default"). Below it, section "Theme" lists each theme family with a
**standalone family-name label placed in the empty vertical space
between the card rows above and below it** (no large outer container card holding the
variants; Catppuccin, Nord, Gruvbox, Material, GitHub, Tokyo Night, One, Rosé Pine, Ayu,
Dracula, Solarized). Under each label is a horizontal row of **individual full-size theme
cards, one card per variant**, each taking an equal column slot across the full row and
ordered darkest → lightest left to right (e.g. Catppuccin row has 4 full cards across —
Mocha → Macchiato → Frappé → Latte; two-variant family row has 2 full cards across — Dark
on the left, Light/Day/Dawn on the right; single variants are one full card). **No card containers, backgrounds or borders wrap the theme variants:** each variant is a
bare, larger **rectangular preview thumbnail stretched across to fill its full column slot
width** (match-parent width; fixed height by variant count: 64dp four-across Catppuccin,
80dp three, 104dp two, 128dp single), with its short variant label staying underneath. The
thumbnail artwork adapts to the wide aspect ratio with height-driven sizing: `Aa` text
top-left, unchecked checkbox top-right, 3x2 accent color grid bottom-left (centered in the
left area), checked checkbox bottom-right; the selected variant is marked by an accent
outline matching the full rectangular thumbnail bounds/path plus accent label and selected
content description; family label highlights in the accent when one of its variants is
active. **Theme preview
thumbnail layout:** rounded `base` tile; top row has the text sample `Aa` on the left and
an **empty/unchecked rounded-square checkbox** on the right; bottom-left has a **3-column ×
2-row grid of six rounded accent-color squares** (the six major accent roles: red, peach,
yellow, green, blue, mauve); bottom-right has a **checked rounded-square checkbox** (green
fill with check mark cutout). No single pink heading rectangle or lone checkmark; all
sizes/positions scale proportionally with the thumbnail size (including the 4-variant
Catppuccin row). Tapping a variant applies it immediately and persists the
theme id. Below Theme comes section "App icon" (icon-only 4-column preview grid of launcher
icon variants, see 7.7); then section "Widget" with the widget background summary/preview
button opening the shared background editor (theme/custom arbitrary color via theme color
swatches, colored gradient RGB/transparency channel controls, or `#RRGGBB` hex, with a
sample-widget preview and continuous 0–100% transparency; see §8); then section "App icon"; **section "Corner roundness"** (slider 0–24dp, default 0) sits
directly below Accent color and above Theme, and section "Widget" follows App icon; then
section "About" (app name `todo.md`, version, note that files sync externally). Changes are
saved on tap.

### 7.7 App icon variants & switching

The app ships multiple built-in launcher icon variants and lets the user switch between
them from Settings. The **default** variant is the old app's `todo.md` mark: a rounded
Catppuccin Mocha mantle tile containing lavender M stems/wedge and a green check. Its vector
source is saved at `art/icons/todo-md-default.svg` (108×108 viewBox: mantle `#181825`, lavender
`#b4befe`, green `#a6e3a1`).

**Starter built-in set** (data-driven catalog; ids are stable and persisted):

| Id | Name | Artwork |
|---|---|---|
| `default` | **todo.md** (default) | Old app mark: lavender M stems + green check on the mantle tile (`art/icons/todo-md-default.svg`) |
| `check` | Check | Mocha tile with the green Material `check_box` glyph (markview `x`, `#a6e3a1`) |
| `star` | Star | Mocha tile with the yellow Material `star` glyph (markview `*`, `#f9e2af`) |
| `question` | Question | Mocha tile with the peach Material `help_outline` glyph (markview `?`, `#fab387`) |
| `in-progress` | In progress | Mocha tile with the teal Material `timelapse` glyph (markview `/`, `#94e2d5`) |
| `important` | Important | Mocha tile with the orange/peach (`PEACH`) Material `priority_high` glyph (markview `!`, `#fab387`) |
| `default-light` | todo.md Light | Light Catppuccin Latte mantle/base tile with Latte lavender `#7287fd` M stems + green `#40a02b` check |
| `check-light` | Check Light | Light Latte tile with Latte green `#40a02b` Material `check_box` glyph |
| `star-light` | Star Light | Light Latte tile with Latte yellow `#df8e1d` Material `star` glyph |
| `question-light` | Question Light | Light Latte tile with Latte peach `#fe640b` Material `help_outline` glyph |
| `in-progress-light` | In progress Light | Light Latte tile with Latte teal `#179299` Material `timelapse` glyph |
| `important-light` | Important Light | Light Latte tile with Latte peach `#fe640b` Material `priority_high` glyph |

Alternate launcher glyphs come from the same reference-app Material Icons font outlines as
the state icons (see §4.4); default artwork stays unchanged. Every base variant has a
matching `-light` Catppuccin Latte tile variant (same glyph/geometry, light tile + Latte
accent), each with its own source SVG in `art/icons/`, adaptive icon mipmap, manifest alias
(`Icon<Name>Light`), and catalog entry.

Adding a variant later means one SVG in `art/icons/`, one adaptive-icon resource set, and
one catalog/alias entry; the Settings picker is generated from the catalog.

**Assets:** each variant has a source SVG at `art/icons/<id>.svg` on the same 108×108 grid
using Catppuccin Mocha roles (mantle tile + accent glyph). Android gets an adaptive icon:
vector foreground drawable + solid background color role, declared as
`res/mipmap-anydpi-v26/ic_launcher_<id>.xml` (with round icon and legacy fallback for API
26). Vectors only — no PNG mipmaps; each variant costs only ~1–2 KB of XML.

**Launcher switching (Android):** `MainActivity` has no launcher intent-filter. Instead the
manifest declares one exported `<activity-alias>` per variant, each with its own
`android:icon`, `android:roundIcon`, `android:label`, and a `MAIN`/`LAUNCHER`
intent-filter. **All aliases target a no-display trampoline `LauncherActivity`** (transparent
`Theme.NoDisplay`, its own `taskAffinity`, `excludeFromRecents`, `noHistory`) rather than
`MainActivity` directly. The trampoline forwards with
`startActivity(Intent(this, MainActivity::class.java).addFlags(FLAG_ACTIVITY_NEW_TASK))`
and immediately `finish()`es. `MainActivity` is `singleTop` with default affinity and is
never disabled, so it is always the root of the app task; switching aliases in the
foreground (enable new alias, disable old with `DONT_KILL_APP`) updates the launcher entry
without stopping/finishing the current task or auto-exiting the app (the trampoline task is
excluded from recents). A bare `MAIN`/`LAUNCHER` intent delivered to an already-running
`MainActivity` is ignored. Only the selected alias is enabled; the `default` alias is
enabled out of the box and every other alias carries `android:enabled="false"`.

- **Persistence:** `SharedPreferences` key `app_icon_id`, default `"default"`; unknown or
  missing ids fall back to `"default"` in UI and on reconcile.
- **`AppIconManager`:** switching enables the chosen alias first and then disables all other
  aliases with `PackageManager.setComponentEnabledSetting` (never leave zero launcher
  entrypoints). On app start it reconciles PackageManager state with the stored id, so an
  interrupted switch self-heals. Android may restart the task when components change; the
  app finishes/relaunches cleanly.
- **Expected UX:** the launcher controls when the new icon appears (may take a moment);
  Settings shows a short note. Changing the icon never touches document data, other prefs,
  or the widget.
- **Settings UI:** an "App icon" section with a **4-column icon-only preview grid**:
  the left two columns hold all dark (Mocha) icon variants and the right two columns hold
  all light (Latte) icon variants, both row-major in catalog order (so each row mixes two
  dark + two light icons, all dark on the left and all light on the right). Each cell shows
  **the icon by itself** — no visible card container/background/border — **no text
  labels/subtitles (not even a Default label) and no checkmark overlay**, at a compact
  size fitting the narrow column (~58dp icon in a uniform 64dp-high cell). **Only the
  selected icon is outlined**, with an accent rounded-rectangle stroke drawn by a custom
  icon view on the **exact same rounded-rectangle path, bounds and corner radius (25/108 of
  size) as the app-icon tile artwork** (so the outline tightly matches both dark and light
  icons; transparent fill). The custom view draws the tile background color + foreground
  glyph drawable itself (not the system adaptive-icon mask), guaranteeing the tile and
  outline geometry are identical, and draws the foreground glyph scaled up 1.5× around the
  tile center to preserve the launcher adaptive-icon foreground proportions so glyphs fill
  the tile like the original app icons rather than looking tiny inside blank color space. Accessible content
  description carries the full variant name (`todo.md`, `Check`, `Check Light`, …) plus
  selected state; the default variant's display name is `todo.md`. Tapping applies
  immediately and persists.
  Pure catalog/fallback/reconcile-decision logic is unit-tested; actual `PackageManager`
  calls and launcher refresh behavior are covered by device QA.

---

## 8. Home-screen widget (`todo.md`)

- `TodoWidgetProvider : AppWidgetProvider`, label "todo.md".
- `appwidget-provider`: **minimum/default size 2 cells across × 1 cell vertical**
  (`minWidth=110dp`, `minHeight=40dp`, `targetCellWidth=2`, `targetCellHeight=1`),
  `resizeMode="horizontal|vertical"` (resizable larger up to host limits),
  `updatePeriodMillis=1800000`, `widgetCategory="home_screen"`, initial layout
  `widget_todo`, `configure="com.renderinguser.todomd.WidgetConfigActivity"`,
  `widgetFeatures="reconfigurable"`. Compact 8dp list/card padding keeps the header row
  and at least part of the list usable at the 2×1 minimum. **Widget picker preview:**
  `previewLayout="@layout/widget_preview"` (API 31+, a real sample todo-list card layout:
  rounded themed background, `todo.md` header + progress + refresh icon, color-coded
  category heading with chevron, unchecked and checked sample task rows) plus
  `previewImage="@drawable/widget_preview_image"` fallback (vector sample todo card for
  older hosts) so the Android widget browser shows a proper sample todo list instead of
  empty squares/blank card.
- **Background (user-selectable, Settings → Widget AND Android widget settings hook):**
  the card background is a rounded 16dp fill with **no outline/border at all** (the old
  surface2 border is removed — no outline is drawn that could be clipped by the rounded
  corners). It is controlled by persisted color + opacity preferences and re-renders
  immediately when changed. Global prefs (`widget_background` / `widget_background_opacity`)
  are the Settings → Widget default used by widgets without a per-widget background
  override; each widget configured through the hook screen can store its own background
  override (see per-widget background below):
  - Color: `theme` (default/missing/unknown = active theme `BASE`; default Mocha
    `#1e1e2e`) or **any custom RGB color** `#rrggbb` (validated case-insensitively,
    normalized to lowercase).
  - Transparency: continuous **0–100% transparency** (stored as opacity 0–100%; 0%
    transparent = opaque 100% opacity, 100% transparent = fully transparent). The effective
    fill color is the chosen RGB with alpha derived from opacity; at 100% transparency the
    fill view is hidden entirely (no fill/border), while text/icons still use the active
    theme/accent. Legacy binary `widget_background="transparent"` maps to theme color with
    opacity 0; legacy custom `#rrggbb` maps to that color with full opacity.
  - Shared editor (`WidgetBackgroundEditor`, framework-only) with a **proper sample-widget
    preview** (a rounded themed demo card showing the chosen background/transparency behind
    sample `todo.md` title/progress header, a color-coded category heading, and sample task
    rows/checkboxes — not just a flat swatch), **color swatches** (the active theme's accent
    palette in a compact grid, selected swatch outlined), and **actually colored 4-channel
    controls**: gradient tracks/thumb for Red 0–255, Green 0–255, Blue 0–255, and
    Transparency 0–100% (checker behind alpha gradient), each with a value readout, plus a
    hex field for any `#RRGGBB` (invalid rejected) and a "Use theme color" reset. Settings →
    Widget shows the current summary/preview and opens this editor; the built-in hook screen
    embeds the same editor using the widget's **effective theme** (its per-widget theme
    override, or the app theme when following) for the preview header/category/task/state
    colors and swatches, so changing the widget theme updates the preview/theme-color fill
    immediately.
- **Built-in Android widget settings hook screen:** `WidgetConfigActivity` (themed,
  exported) is registered with `android.appwidget.action.APPWIDGET_CONFIGURE` and referenced
  by `android:configure` above, so Android/launchers launch it when the widget is added or
  reconfigured (`widgetFeatures="reconfigurable"`; launcher support for re-opening existing
  widgets varies). It reads `EXTRA_APPWIDGET_ID`, defaults to `RESULT_CANCELED`, shows the
  background editor **and per-widget file and theme selectors**, and on Save persists the
  per-widget background override + selected file + selected theme for this widget id only,
  refreshes widgets, sets `RESULT_OK` with the widget id and finishes; Cancel/Back leaves
  prefs unchanged and returns `RESULT_CANCELED` (so adding a widget can be aborted). The
  expanded in-app Settings → Widget section remains available for the global default
  background used by widgets without a per-widget background override.
- **Per-widget file selection:** each widget instance can independently display a
  different file. The hook screen's File section lists "Follow current app file" (default
  when no override is stored) plus the recent-files entries with name + full path; tapping
  selects one and Save stores that widget id's URI override in prefs (clearing it on Follow).
  The widget collection adapter intent carries the widget id, so each widget's
  `RemoteViewsFactory` resolves its own file (override if valid, otherwise
  `RecentFilesStore.current()`), shows its own header file name/progress and fallbacks, and
  checkbox/category edits write to that widget's file (still stale-safe single-line edits;
  no file is reordered). Forgetting a recent file releases its permission and its widget
  falls back to "File unavailable". App/file-switch writes notify all widgets, and widgets
  bound to other files keep showing their own assigned file.
- **Per-widget theme:** each widget instance can also independently choose its theme via the
  hook screen's Theme section: "Follow app theme" (default when no override is stored) or
  any built-in theme from `ThemeCatalog` (all 22 themes); selection is stored per
  `appWidgetId` in prefs (`widget_theme_<id>`) and applied on Save. A widget with a theme
  override uses that theme's base/surface/text/accent palette (and its `defaultAccent` role)
  for its card background (when background color = theme), header, color-coded headings,
  task/state icons and checkbox colors; an override widget does not change when the app's
  global theme or accent changes. Widgets following the app theme keep using the active app
  theme/accent. Selecting a theme in the hook screen immediately previews the effective
  widget theme in the background editor (swatches, sample header/category/task/state
  colors, and theme-base fill when background color = theme). If the widget is still
  following the global default background (no per-widget background override and the user
  has not edited the background in this hook-screen session) and the user picks a
  per-widget theme override, the draft background color switches to `theme` (preserving the
  current opacity) so the chosen theme visibly drives that widget's card background and
  readable palette; an explicit per-widget background or in-session background edit is
  preserved. Provider shell updates and factory rows resolve the effective per-widget
  theme/accent independently.
- **Per-widget background:** the hook screen's background editor loads this widget's
  background override when present (`widget_background_<id>` +
  `widget_background_opacity_<id>`), otherwise the global Settings default; Save stores the
  override for this widget id without changing global Settings prefs. Provider shell
  updates resolve each widget's background independently (override else global), so two
  widgets can have different theme and background colors/transparency at the same time;
  changing one widget's background affects only that widget, while Settings → Widget
  changes the global default for widgets without overrides. Theme-color backgrounds resolve
  against that widget's effective theme base.
- **Widget is complete for its scope — todo-only:** the widget never needs to show more
  than todo items/headings/categories and ignores full-document content chunks (prose,
  ordinary bullets, code, tables, quotes, callouts, cards, full-Markdown rendering). It
  reads the document in Todo view and shows **all visible tasks in exact document order**, including checked tasks
  (`x`/`X`) and every other state, with **no filtering, no reordering, and no item cap**.
  Categories are the document's headings. **The widget respects the document's collapsed
  (`# >`) headings exactly like the app:** a heading collapsed in the file/app renders as a
  collapsed category row in the widget and hides its items (hidden nested headings/items
  under it are omitted), while an expanded heading shows its items; there is no separate
  widget-only collapse state. Tasks are grouped under their nearest preceding visible
  heading in document order; tasks before the first heading render first without a category
  header. Headings owning at least one task render as category header rows with a
  chevron/indicator, and their expanded/collapsed state comes from the document's `# >`
  flag. **Category headings are color-coded by heading level using the same
  `HeadingStyles.accentRole` mapping as the document (`H1` red, `H2` peach, `H3` yellow,
  `H4` green, `H5` sapphire, `H6` mauve); both the category label and its collapse chevron
  use the heading's accent color.** Headings with no tasks are omitted; the file may
  contain arbitrary unicode/emoji/continuation lines and only task rows are shown. Progress
  (`completed/total`) still counts all tasks in the document.
- **Layout:** rounded card fill as configured above (no outline/border). **The element
  list is a single scrollable framework app-widget collection (`ListView` backed by a
  `RemoteViewsService` / `RemoteViewsFactory`, bound on demand by the host and refreshed
  in place with `notifyAppWidgetViewDataChanged`; no background polling/alarms/network)
  whose first row is the header** (PLAN §8 update fix): `todo.md` title (accent color;
  tap → open app) + small file-name/progress text (e.g. `3/7`) + refresh icon button
  (`refresh` vector, main accent color; tap refreshes only). The adapter then renders root
  tasks, then each category header and its task rows in document order; collapsed
  categories show only their header row. The header participates in scrolling (no fixed
  header outside the adapter) so progress/count/refresh-button updates happen through the
  same in-place adapter notification as item changes without ever calling a RemoteViews
  widget update on One UI. **Category headings are much larger than task text: category
  label 18sp bold (task text 14sp)**, with chevron 20dp, color-coded by heading level
  using `HeadingStyles.accentRole` (H1 red, H2 peach, H3 yellow, H4 green, H5 sapphire, H6
  mauve) on both label and chevron. Task text, checkbox icons, category labels/chevrons,
  scrollbars and header colors all resolve through the active theme/accent. Fallbacks:
  "All clear" when the document contains no tasks at all (checked tasks are normal rows,
  not an all-clear state), "Open todo.md to choose a file" when no file is assigned/current,
  "File unavailable" when the file cannot be read/permission is missing (rendered as a
  list row after the header).
- **In-place updates (no list teardown on interaction):** because launchers (verified on
  Samsung One UI) re-inflate/reset the collection on any `updateAppWidget` or
  `partiallyUpdateAppWidget` call, checkbox toggles, category collapse/expand, refresh
  button taps, in-app writes/file switches and per-widget file changes **only call
  `notifyAppWidgetViewDataChanged`** — the existing `ListView` instance, its scroll
  position, and the visible rows stay in place while the factory returns updated rows
  (including the header row with fresh progress). Full `updateAppWidget` is reserved for
  initial/system updates (`APPWIDGET_UPDATE`, `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`) and
  theme/accent/background shell changes, where a one-time card shell refresh is expected.
  Collection-row clicks use `setPendingIntentTemplate` + `setOnClickFillInIntent` (never
  direct pending intents) forwarded through the no-display `WidgetActionActivity`; the
  header row uses fill-in intents too (title/text open app, refresh triggers adapter
  reload).
- **Interactions (minimal by design):**
  - Each task row has a state checkbox `ImageButton` (icon tinted by state) + ellipsized
    task text (checked/cancelled dimmed/struck where applicable). Tapping the **checkbox
    only** directly checks/unchecks the task: sends an explicit broadcast to
    `TodoWidgetProvider` with `lineIndex`, `oldState`, `newState`, `expectedLineHash`; the
    receiver re-reads the file, verifies the line/state/hash, replaces only that state
    character (in-app toggle rule: unchecked ↔ checked, custom states → checked, preserving
    original checked casing/dominant casing), writes it, and refreshes all widgets either
    way. It never reorders, edits text, or changes other lines.
  - Tapping the **heading text only** toggles that heading's collapse flag in the Markdown
    file (surgical `#` ↔ `# >` edit on that heading line only) via the same stale-safe
    verification as checkbox toggles (line index, expected raw-line hash, old collapsed
    state, single heading-line edit), then refreshes all widgets; the app sees the same
    `# >` change through its normal file reload/poll, so app and widget share one collapse
    state and either place can collapse/show the category (no app launch). The heading row's
    chevron and empty space are **not** collapse controls.
  - Tapping the **refresh button** re-reads the current document and re-renders (no app
    launch).
  - **Every other press / empty space** — task row/text, title/progress area, heading
    chevron/empty row space, blank list/card space, fallback text, or any other card area —
    launches the app (`MainActivity`). There is no long-press state picker, text edit,
    drag, reorder, or menu in the widget.
- Refresh triggers: 30-minute system update; after every in-app write; when the current
  file is loaded or switched; widget checkbox tap; category collapse/expand toggle; widget
  refresh button; background/theme/accent setting changes; `BOOT_COMPLETED` and
  `MY_PACKAGE_REPLACED` re-render (registered actions). No alarms, no services, no network.
- All widget rendering/writing runs in `goAsync()` or a quick worker thread with a completion
  guard; the `RemoteViewsFactory` reads the small file on `onDataSetChanged` and returns
  lightweight category/task rows. Collection-row taps must use the collection
  `setPendingIntentTemplate` + per-view `setOnClickFillInIntent` mechanism (direct
  `setOnClickPendingIntent` on collection item views is ignored by launchers): a
  no-display trampoline activity receives the template activity intent, opens
  `MainActivity` for task/text/fallback taps, or forwards explicit checkbox/category
  actions to `TodoWidgetProvider`. If the URI permission is missing, render the fallback
  text. The only service is the framework-bound `RemoteViewsService` required for a
  scrollable collection; it does no background work while the widget is not being drawn.

---

## 9. Performance & size budgets

| Metric | Budget | How |
|---|---|---|
| Release APK (universal, no native libs, minified) | **≤ 500 KB**, stretch ≤ 350 KB | No AndroidX/Compose; R8 full mode + resource shrinking; only ~30 small vectors; Kotlin stdlib heavily shrunk |
| Cold start to first frame (mid-range device, warm) | ≤ 200 ms | No Application class logic; single Activity; theme set before inflate; parse in <1 ms typical |
| Parse + model build, typical 100-task file | < 5 ms | Single pass line parser, no regex backtracking |
| Parse, 1 MB pathological file | < 100 ms | Linear-time scanner; tested |
| Row measure/layout, 1,000 visible rows | < 100 ms; draw only visible rows | StaticLayout caching; clip-bounds draw loop |
| Continuous work while idle | Poll metadata 1×/s only while resumed; 0 in background | No background services, no alarms, no observers beyond system widget updates; bound RemoteViewsService runs only on host request |
| Full Markdown chunk projection | Linear O(n) over parsed blocks; < 5 ms typical, < 100 ms 1 MB | Pure single-pass classification/coalescing in `:core`; no per-line copies; content-card collapse skips hidden rows during layout/draw |
| Extended Markdown/code highlighting | Highlight only visible code rows; negligible APK growth; no heavy dependency | Tiny built-in token tables/tokenizer in `:core`; cache highlighted spans per visible row; fallback plain monospace if APK/latency budget is threatened |
| Widget update work | < 50 ms, one file read | Category-collapsible RemoteViews tree; all tasks in order including checked |
| Memory | No bitmaps; vectors only; layouts for visible doc rows | Avoid duplicate document copies except undo stack (bounded) |
| App icon variants | ~1–2 KB vector XML per variant; no PNG mipmaps | Adaptive icon XML + vector foregrounds sharing Mocha roles |

**Spot-check 2026-12-18 (RFCTA0B77ZW, Samsung SM-A336E, Android 16):** unsigned release APK
178,553 bytes; typical 100-task parse 0.200 ms; ~1 MB pathological parse 6.68 ms; release
cold start 275–416 ms (median 300 ms across 5 runs after force-stop; debug 524–715 ms),
which is above the 200 ms warm target on this One UI device. App-side work is a single small
Activity with no Application logic and parse is <1 ms; system process/launcher overhead
dominates. Owner decision on keeping vs relaxing the 200 ms warm target for system launch
overhead is pending; no background services/alarms/polling are present.

---

## 10. Testing & QA

**Todo fixtures use task items; full Markdown content is welcome:** device/manual QA
documents and documentation examples representing actual checklist/todo rows use
`- [ ] ...` tasks, never plain bullet rows in place of tasks. Now that full Markdown
reading (Todo/Card modes) is supported, QA fixtures/examples may and should also include
ordinary Markdown content — plain bullet and numbered/nested lists, prose, tables, code
blocks, blockquotes, GitHub alerts/Obsidian callouts, links, thematic breaks, comments —
to exercise full-Markdown rendering; bullets are allowed as regular Markdown content.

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
- **Theme tables:** every built-in theme defines every base role and all 14 accent roles as
  valid `#rrggbb` colors; its default accent role exists; Catppuccin Mocha defaults equal the
  documented hex values; role keys are identical across themes so accent choices carry over.
- **Full Markdown chunks/cards (Phase 15):** chunk detection over the owner example and
  messy full documents (headings before content vs immediately before tasks, heading-only
  chunks, blank-line coalescing, todo/content alternation, nested list trees with/without
  tasks, task continuations, code fences, comments, tables, blockquotes, thematic breaks,
  CRLF/BOM/unicode); Todo-view vs All-view row projections; content-card collapse is
  view-only and leaves bytes unchanged; `moveChunk` surgical diff assertions (only the moved
  chunk line range changes; move A→B then B→A restores identical bytes); item reorder inside
  todo cards only headings/tasks; content-card Markdown lines refused individual
  move/edit/delete; heading `# >` collapse hides cascading content chunks; widget snapshot
  ignores content chunks. **Extended Markdown tests:** nested/ordered/indented lists and
  loose lists, links/autolinks/inline code spans, GitHub alerts and all Obsidian callout
  types/aliases plus `+`/`-` fold markers, nested blockquotes/tables, syntax-highlighter
  token categories for each supported language and plain fallback, unknown syntax falling
  back to visible prose.

### Manual QA checklist (run in ROADMAP Phase 12)

SAF pick + persist across reboot; top-left title shows `select file` with no file and the
open file's name after picking; title tap with empty history opens the picker; title tap with
history opens the quick-switch popup anchored at the top-left (not centered) showing each
file's name plus its full path in small text; tap switches files, long-press forgets a
non-current entry, current cannot be forgotten, old v1 history entries decode with derived
paths; no clock/history icon on the ribbon; revoked permission handling; Syncthing edit while app open
and while closed; widget toggle/edit/conflict; widget after 30-min update; widget categories/collapse+show
(expand/collapse persists locally, no file write), all checked tasks shown in exact document
order with no filtering/reordering, checkbox check/uncheck direct, refresh direct, every
other press opens the app (including heading chevron/empty space and blank card/list
areas; only heading text toggles collapse), widget background theme/any custom color with
continuous transparency and sample-widget preview/swatches/colored channel controls
(invalid color rejected, persists, re-renders live, no outline/border), built-in widget
config hook screen (APPWIDGET_CONFIGURE Save/Cancel) with per-widget file selection among
recent items and per-widget theme selection (Follow app theme or any of 22 themes), larger
color-coded category headings, header row in list, and adapter-only in-place row updates
that keep the list/scroll visible on toggle/collapse; permission revoked; file deleted;
rotation; large file scrolling; tap anywhere on a task toggles empty ↔ checked
(rounded-square checkbox icons, H1 red with no H1–H6 badge before titles; scheduler `<` briefcase, `f` flame, `l` compass, `u`/`d` zigzag stock lines, `w` birthday cake, cancelled gray circle-minus); hold a task opens
the slide-up dark compact bottom-sheet variant picker as a perfect 5×4 grid of the 20
variants (unchecked/checked omitted because tap toggles them; row 1 circular badges,
rows 2–3 right block positive/negative pairs with the positive on the right, remaining cells
miscellaneous with regular bookmark left of check-bookmark at bottom right; 44dp tiles with
only the single symbol letter below, no descriptions; sheet `MANTLE`/tiles `SURFACE0`,
selected tile `SURFACE1` + accent stroke; sheet at most half the screen height; tap sets
state and dismisses, outside/Back cancels without writing); tap heading collapses; hold
heading opens the vertical H1–H6 level bottom sheet; view ↔ edit mode toggle; inline
text editing of task/bullet/heading text (no popup; commits on Done/focus loss, Back
cancels; keyboard resizes list above IME so bottom rows stay visible and closing the
keyboard removes the editor cursor; any other touch/gesture/collapse/move/menu/FAB action
finishes inline editing and hides keyboard/cursor first); landscape header ribbon spans
full width behind side insets; title tap feedback bounded rounded rect spanning full title bounds from left content edge
(not a partial circle or into notification area); bottom-appended item scrolled fully into
view above IME with absolute target + re-scroll on IME resize; + appends empty task at bottom
of list and opens inline keyboard; H+ appends empty H1 heading at bottom and opens inline
keyboard, hold H+ picks H1–H6 level to add at bottom; drag-handle reorder
(including nested subtrees and auto-scroll; "Moved · Undo" pill; items may move before/after any visible heading/task/bullet/prose/code row
across all sections; grabbing a heading keeps all normal document items/rows visible in
place and collapses only the dragged heading's own cascading descendant section (child
headings/content) so only that single heading floats without layout jump, allowing heading
sections to move among headings across parents or under higher-level parents); heading
deletion cascades through nested subheadings and counts nested tasks for its confirm
dialog; swipe-left delete with revealed red backing
+ trash icon ("Deleted · Undo" pill); holding during scroll never opens the variant
picker; H+ / + FABs;
revert via Syncthing; settings: switch every theme live (app, dialogs, widget), pick each
accent, reset to default, verify persistence after restart and that Mocha + lavender is the
first-run default; light themes (Latte, Gruvbox Light, Solarized Light) readable; app icon:
switch each variant from Settings, verify the default matches `art/icons/todo-md-default.svg`,
launcher updates after refresh, choice survives restart/reboot, no duplicate launcher entries,
document untouched; airplane mode (everything works); system bars themed.

### Device testing flow (adb, real phone)

The application ID is `com.renderinguser.todomd`; it installs as a separate app from any old
`dev.todomd.app` build (separate prefs/history/SAF permissions), so first launch on a fresh
install shows the `select file` empty state until a file is picked.

On-device verification uses `adb` from the devShell and two executable scripts. No AndroidX
instrumentation or test libraries are added: host JVM tests remain the logic gate, and device
QA is the adb scripts below plus the manual checklist above.

**Quick debug loop — `scripts/dev-deploy.sh`**

- Usage: `scripts/dev-deploy.sh [-s SERIAL] [--no-build] [--no-launch]` (`--help` prints
  usage). Works from any directory (resolves the repo root) and re-executes itself inside
  `nix develop "$ROOT" -c bash …` if `adb`/`java` are missing, unless already in the
  devShell. `--no-build` reuses the existing debug APK; `--no-launch` installs only.
- Device selection: `-s/--serial`, else `ANDROID_SERIAL`, else the only `device` entry from
  `adb devices`. Zero devices → prints `adb devices -l` plus USB-debugging and
  `adb connect <ip>:<port>` (wireless debugging) hints and exits 2. Multiple devices → lists
  them and exits 2. A specified serial not in the `device` state → exits 2.
- Steps: `./gradlew :app:assembleDebug --console=plain` (unless `--no-build`); verify
  `app/build/outputs/apk/debug/app-debug.apk`; `adb -s SERIAL install -r APK` (a failed install
  or a non-`Success` result exits 1 with a signing/uninstall hint); `adb -s SERIAL shell am
  start -W -n com.renderinguser.todomd/.MainActivity` (unless `--no-launch`).
- Use this for the fast inner loop: build → install → look at the phone.

**Automated adb smoke — `scripts/device-smoke.sh`**

- Usage: `scripts/device-smoke.sh [-s SERIAL] [--no-build] [--no-deploy] [--no-launch]`
  (`SMOKE_WAIT_SECONDS`, default `2`, controls the settle delay after launch). Same device
  selection/re-exec rules as `dev-deploy.sh`.
- Flow: deploy via `dev-deploy.sh --no-launch` (skipped with `--no-deploy`; `--no-build` is
  forwarded) → if launching: `adb logcat -c`, `adb shell am start -W -n
  com.renderinguser.todomd/.MainActivity`, sleep `SMOKE_WAIT_SECONDS` → checks:
  1. `dumpsys activity activities` contains a `ResumedActivity` for
     `com.renderinguser.todomd/.MainActivity`;
  2. fresh `logcat -d -v threadtime` contains no `FATAL EXCEPTION` and no
     `AndroidRuntime: Process: com.renderinguser.todomd`;
  3. `pidof com.renderinguser.todomd` reports a running pid;
  4. `exec-out screencap -p` writes a non-empty PNG.
- Every run writes artifacts to `build/device-qa/<YYYYmmdd-HHMMSS>/` (gitignored):
  `launch.txt`, `activity.txt`, `logcat.txt`, `pid.txt`, `screen.png`. Each check prints
  `PASS`/`FAIL`; the script exits non-zero if any check fails.
- `--no-deploy --no-build` relaunches and checks an already-installed build; `--no-launch`
  inspects the current device state without clearing logs (installing only if deploying).
- It is a launch/crash smoke gate, not a substitute for the manual QA checklist (SAF,
  Syncthing live reload, gestures, widget, theme/icon switching, etc.).

**Stopping development daemons — `scripts/dev-stop.sh`**

- `./gradlew` leaves a Gradle daemon and a Kotlin compile daemon running for fast incremental
  builds (`--daemon-autoshutdownIdleSeconds=7200` for Kotlin). `scripts/dev-stop.sh` stops the
  Gradle daemon(s), the Kotlin compile daemon and any remaining Gradle daemon process, then
  confirms none remain (`--help` prints usage; re-executes inside the Nix devShell when Java
  is missing).

**Recording results / no-device honesty**

- After a successful device run, record the timestamped artifact folder and pass/fail/skipped
  notes in the commit body and roadmap tick. Device-only QA items stay unticked with
  "not run — no device" when no physical phone is attached; never claim a device run that did
  not happen. Host tests (`./gradlew test`) still run and pass without a device.
- If instrumentation tests are ever wanted, propose a framework-only runner + test-only JUnit
  in this plan with owner approval first.

---

## 14. Publishing & GitHub releases

- **Versioning:** tag/release `v0.1.0` for the first public release (`versionName = "0.1.0"`,
  `versionCode = 1`); follow semantic versioning for later tags.
- **License:** Apache License 2.0 (`LICENSE` at repo root; README license link).
- **Release signing:** signed with a dedicated release keystore kept outside the repo
  (`$HOME/.config/todo-md/release.keystore`) and credentials/secrets in an untracked local
  env file (`$HOME/.config/todo-md/release.env`, chmod 600); Gradle reads
  `TODO_MD_KEYSTORE_PATH`, `TODO_MD_KEYSTORE_PASSWORD`, `TODO_MD_KEY_ALIAS`,
  `TODO_MD_KEY_PASSWORD`. Never commit keystores/passwords; `.gitignore` covers
  `keystore.properties`, `*.jks`, `*.keystore`, `dist/`. Release builds without env vars stay
  unsigned (dev-only). Verify signatures/cert SHA-256 with `apksigner`.
- **APK formats:** configure Gradle ABI splits for `armeabi-v7a`, `arm64-v8a`, `x86`,
  `x86_64` plus `isUniversalApk = true`. Even though the app has no native libs, publish the
  per-ABI APKs and the universal APK. Standard artifact naming (app name `todo.md` followed
  by version + standard ABI/variant):
  - `todo.md-v0.1.0-universal.apk` (recommended for most users)
  - `todo.md-v0.1.0-arm64-v8a.apk`
  - `todo.md-v0.1.0-armeabi-v7a.apk`
  - `todo.md-v0.1.0-x86_64.apk`
  - `todo.md-v0.1.0-x86.apk`
  - `todo.md-v0.1.0-SHA256SUMS.txt` (generated in `dist/`, gitignored)
- **Release build script:** `scripts/release-build.sh` runs the full host gate
  (`test`, `assembleRelease` with signing env loaded from `~/.config/todo-md/release.env`),
  checks APK signatures/cert, size ≤500 KB, manifest permissions, copies/renames outputs into
  `dist/`, and writes SHA-256 checksums. `--help` supported; re-execs inside Nix devShell
  when Java is missing.
- **GitHub release (simpler local flow):** commit release docs/version, tag `v0.1.0`, push
  branch + tag only when the owner explicitly asks, then `gh release create v0.1.0
  dist/todo.md-v0.1.0-*.apk dist/todo.md-v0.1.0-SHA256SUMS.txt --title "todo.md v0.1.0"
  --notes-file <release-notes>`. Release notes include supported Android version, permission
  disclosure (offline/no INTERNET; optional All files access), asset table, checksums and
  signing cert fingerprint. Re-download assets and verify checksums/signatures after publish.
- **Docs:** README `Repository availability` + `Installation`, permissions/privacy, license;
  CHANGELOG entries; release signing/process rules also recorded in `AGENTS.md` and
  `ROADMAP.md`.
- **README media showcase (Phase 17):** polished demo fixtures live in `art/demo/`
  (`reminders.md`, `groceries.md`, `projects.md`) covering reminders/groceries/projects with
  all Markdown/task features; generated screenshots/GIFs go to `art/readme/` (cropped
  app-content only, default Mocha + lavender + corner roundness 0; GIFs 720px wide, low fps,
  <5MB each) via `scripts/demo-capture.sh` (backup/restore prefs, push/open fixtures,
  screenshot crop, screenrecord→GIF conversion; GIF crop/fps/trim overrides support widget
  and full-app clips). Themes focus uses stitched screenshots: dark/light labeled theme
  sheets on the same fixture and scroll position, the Settings theme picker, and a stitched
  page-1 widget transparency checker sheet (including 100% transparent/no fill). Grouped showcase
  GIFs stitch four tall clips 1×4 horizontally at 8fps, holding shorter clips on their last
  frame until the longest finishes; the widget-editor clip scrolls WidgetConfigActivity and
  demonstrates per-widget light theme + color swatch + transparency changes. Capture
  defaults also clear recent files
  so file-switcher media contains demo fixtures only (the original recents are restored from
  backup afterwards). Capture work is staged by focus: app first, then widget + editor, then
  themes screenshots. Device user data/widgets are backed up and restored around captures;
  `/sdcard/Sync/todo.md` is never modified. **Generated images/GIFs are not committed until
  the owner selects them.**

---

## 11. Process: roadmap, agents, and commits

This document is the **full app specification**. How the spec gets implemented is tracked
separately:

- **`ROADMAP.md`** — the phased, checkbox-driven integration process: individual actions,
  exit criteria, and a change log. Work is executed top to bottom from there.
- **`AGENTS.md`** — the working agreement: plan-first workflow, the whole-roadmap refactor
  rule when plans change, standardised commit messages, testing/verification rules, and
  technical guardrails.

In short: every new feature or change is written into this spec first, the roadmap is
refactored to match, and only then is code written and tested. All new commit messages
follow `<type>(<scope>): <summary>` (see `AGENTS.md` §4). Agents make local commits only and
never push.

---

## 12. Risks & mitigations

| Risk | Mitigation |
|---|---|
| Syncthing writes mid-edit → lost update | Snapshot compare before every write; re-apply or reload+notify |
| SAF provider quirks (mtime/size missing, non-atomic writes) | Metadata poll with fallback to byte compare; whole-file `"wt"` write; error toasts + reload |
| `.md` not selectable as text in picker | `*/*` fallback MIME filter and extension hint |
| Widget process killed / no permission | Every widget action re-reads URI and renders fallback text on failure |
| Catppuccin/markview icons drifting from intent | State table lives in one place (`:core` states + `:app` drawable/color map) with tests asserting every state is mapped |
| Custom View complexity (scrolling, touch targets, large files) | `ScrollView` owns scrolling; pure flatten/measure/draw code; only visible rows drawn; thorough manual QA |
| Drag-reorder / swipe gestures fighting `ScrollView` | Handle-only drag start with `requestDisallowInterceptTouchEvent`; explicit slop thresholds; snap-back on invalid drop; gesture state machine in a pure-Kotlin helper unit-tested where possible |
| Light or low-contrast themes hurting readability | Role-based palettes with per-theme verified text/base pairs; manual QA on Latte / Gruvbox Light / Solarized Light; checkboxes keep accent-role colors that contrast base |
| Theme state getting out of sync between app, settings, dialogs and widget | Single `ThemeManager`/prefs source read at draw time; widget refresh broadcast after every theme/accent change |
| Launcher icon switching lag / interrupted alias switch / launcher cache | Enable new alias before disabling old ones; reconcile aliases with `app_icon_id` on startup; finish/relaunch cleanly; manual QA across launches/reboot; Settings note that launcher refresh may take a moment |
| Gradle/AGP on NixOS (aapt2 binary) | SDK/build-tools come from nixpkgs `androidenv`; if AGP fetches its own aapt2, pin `android.aapt2FromMavenOverride` or set `android.builder.sdkDownload=false` in the devShell |
| Kotlin stdlib bloating APK | R8 full mode, release minify + shrinkResources; check APK with `unzip -l` |
| Extended Markdown/callout/syntax-highlighting parser bloating APK or slowing layout | Tiny pure-Kotlin tokenizer/tables in `:core`, no third-party dependency; highlight only visible rows, cache spans; check release APK/time budgets and fallback to plain code rendering if threatened |
| No physical phone attached during automated work | `dev-deploy.sh`/`device-smoke.sh` fail fast with device-list hints before building; device-only QA items stay unticked as "not run — no device"; smoke artifacts + manual checklist are recorded whenever a device is available |

---

## 13. Open questions (defaults chosen, change later if desired)

1. Non-checkbox prose is shown muted (not hidden) — default: show.
2. Completed tasks stay in place — default: stay.
3. One file active at a time, with recent-files history to switch between previously opened
   files — default: yes.
4. Widget shows capped static list (8 open tasks), not a scrollable collection — default: static list.
5. Default checked character when none exists in file: `x` — default.
6. Default look: Catppuccin Mocha + lavender accent; each theme has its own default accent
   role when the user has not picked one — default: as stated.
7. Placeholder glyphs for `S`/`w` (and any other state whose reference glyph is ambiguous)
   use the nearest sensible Material-style vector; state names can be adjusted later without
   touching the file format.
8. Full Markdown view modes: **Todo view** is the default (headings/tasks only, content
   chunks hidden); **All view** shows all chunks as cards, content cards expanded by default
   and collapsible as view-only session state; headings always count as todo-relevant with
   the special grouping rule in §4.6; All-view cards and todo items/headings reorder in edit
   mode, ordinary Markdown content lines are read-only in v1 — defaults recorded from owner
   direction 2026-12-18, change later if desired.
9. Full Markdown reading scope: full Markdown + extended Markdown including Obsidian and
   GitHub callouts/alerts, nested/indented unordered and ordered lists, links/autolinks,
   inline code and fenced code syntax highlighting via a lightweight built-in tokenizer
   (fallback to plain monospace if budget-threatened); full-Markdown toggle is its own
   dedicated ribbon button; widget is complete and remains todo-only — recorded from owner
   direction 2026-12-18.
