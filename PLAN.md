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
- **Full Markdown mode with continuous rendering and raw editing** — two independent ribbon
  controls: a content toggle (**Todo mode** shows only headings/tasks; **Full Markdown mode**
  shows the whole document continuously) and an interaction toggle (**View** rendered vs
  **Edit**). Full Markdown View is a continuous document with no chunk/card containers and
  proper table layout (text wraps inside table cells); Full Markdown Edit is a raw Markdown
  source editor for the whole file with debounced auto-save and a session-level Undo pill.

Non-goals for v1: cloud sync, accounts, collaboration, folder browser, reminders/notifications,
recurring tasks, tags database, iOS/desktop, AndroidX/Compose, Play Store distribution
(sideloaded; no `MANAGE_EXTERNAL_STORAGE` anyway).

Reference UI (from the user's earlier Flutter app screenshots, to be reproduced in spirit):

- Top bar: clickable file-switcher title on the left (open file's name, or `select file` when
  nothing is open); **content toggle** (Todo mode ↔ Full Markdown mode), **view/edit toggle**
  (View ↔ Edit), and **settings** (gear) icons on the right (three icons; no folder icon). No
  clock/history icon.
- View mode: clean list (or continuous Full Markdown document), no handles/FABs; completed
  items dimmed and struck through; headings big and colored (H1 red, H2 peach, …); checkbox
  icons in their state colors.
- Edit mode: drag-handle (`≡`) on the right of every row, swipe-left to delete a row,
  bottom-right floating **H+** (add heading) and **+** (add task) buttons.
- Tapping the title with no history opens the system picker; once files have been opened it
  opens a quick-switch popup expanding from the top-left listing recent files (file name +
  full path in small text; tap to switch, long-press to forget), ending with one final
  two-column button row `+ select file` | `+ create file`; select opens the system picker at
  internal-storage root, create opens the system create-document picker for a new `.md`
  file. Gear button opens Settings.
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
`close`, `delete`, `drag_handle`, `visibility`, `history`, `edit`, `refresh`, `settings`,
`undo`). Alternate launcher variants use their state glyph: `check` →
`check_box_baseline`, `star` → `star_baseline`, `question` → `help_outline_baseline`,
`in-progress` → `timelapse_baseline`, `important` → `priority_high_baseline`.

**Owner-approved top-bar icon exception (2026-12-21):** the Full Markdown content-mode icon
is a custom folded-corner page glyph (rounded page with a clipped top-right fold seam and
two text lines, the second shorter), and the View-mode interaction icon is a custom filled
open-book glyph (two solid pages split at the spine, no page lines). The Edit-mode pencil
stays the existing pencil glyph. These two custom 24×24 vectors are not Material font glyph
outlines.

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

### 4.6 Content/interaction modes, continuous Full Markdown view, and raw editor (v0.2.0)

The app reads full Markdown files, not only task lists. **Card view and chunk/card
projections are removed in v0.2.0**: there are no todo/content chunks, no chunk IDs, no
card containers, no content-card collapse, and no chunk reordering. The lossless `:core`
parser still recognizes the full + extended Markdown constructs in source order so Full
Markdown View can render them and the raw editor can edit any line.

**Two independent ribbon controls** replace the old 3-state mode cycle/dropdown:

1. **Content mode** (`content_mode` pref: `todo` default, `markdown`):
   - **Todo mode** — only todo-relevant content (ATX headings and task items, with task
     continuation lines attached); all non-todo Markdown (prose, plain lists, code, tables,
     quotes/callouts, rules, comments) is hidden with no placeholders.
   - **Full Markdown mode** — the complete document rendered/edited in exact source order,
     headings/tasks and all content blocks together.
2. **Interaction mode** (`edit_mode` pref: `false` default View, `true` Edit):
   - **View** — rendered, no drag handles/FABs/swipe/inline editing (Full Markdown View is
     the continuous rendered document).
   - **Edit** — Todo edit chrome in Todo mode; **raw Markdown source editor** for the whole
     file in Full Markdown mode.

The four combinations are independent:

| | View | Edit |
|---|---|---|
| **Todo mode** | Clean checklist view: square tap → variant picker; task text tap → check/uncheck; task text hold → multi-select; heading tap → collapse/expand; heading hold → H1–H6 picker | Same square/text-hold rules; task text tap → inline edit; heading title tap → inline edit; chevron tap → collapse/expand; heading hold → H1–H6 picker; handles/swipe/FABs |
| **Full Markdown mode** | Continuous rendered document, no cards: task text tap → check/uncheck; square tap → variant picker; task long-press → variant picker (no multi-select); heading tap → collapse/expand; heading long-press → H1–H6 picker; no handles/FABs/swipe/inline edit | Raw Markdown source editor for the whole file (monospace) with debounced auto-save, session undo on exit, and conflict-safe writes |

Legacy `view_mode=all` / old 3-state semantics are not migrated: see the preferences schema
reset in §6.4. Card view and its chunk-reorder logic are deleted from app and core.

**Heading collapse and section visibility (both content modes):** a heading collapsed with
`# >` hides its entire cascading section (nested subheadings, tasks, prose, lists, code,
tables, quotes/callouts, rules until the next heading of level ≤ its level); the heading row
remains and tapping its chevron/title in View toggles the flag with the existing collapse
animation. Toggling collapse writes only the heading line (`setCollapsed`). The widget
remains Todo-only and ignores Full Markdown rendering entirely.

**Full Markdown View — continuous rendering, no cards:** all visible parsed blocks are
flattened in source order into continuous rows (headings, tasks, task continuations, nested
unordered/ordered lists, prose/paragraphs, fenced/indented code, blockquotes and callout
boxes, GFM tables, thematic breaks; HTML comment rows hidden by default). Blocks flow on the
normal page background without `MANTLE` card boxes, card headers or chunk gaps. Callout
blocks keep their themed accent bar/box styling (not chunk cards). Content links and
callout `+`/`-` fold markers remain interactive in Full Markdown View; ordinary content rows
are not individually editable in View (use Full Markdown Edit for raw source edits or Todo
Edit for todo edits). Unknown/unsupported Markdown falls back to visible raw prose rather
than being dropped.

**Full Markdown + extended Markdown rendering scope:**
- **Lists:** unordered (`-`/`*`/`+`), ordered (`1.`/`1)`), indented/nested lists at
  arbitrary depth with mixed markers, loose/tight lists, continuation lines and nested
  child blocks; indent guides/numbering remain readable.
- **Inline:** bold, italic, bold+italic, strikethrough, inline code snippets, links and
  autolinks (tap opens http/https/mailto externally through the framework; no in-app
  network), hard/soft line breaks, backslash escapes; unsupported inline markers stay
  literal. Inline formatting also applies inside table cells and callout bodies.
- **Blocks:** paragraphs, GFM pipe tables, blockquotes (nested), thematic breaks, fenced
  code blocks with info strings, indented code blocks, HTML comments/blocks.
- **Proper GFM tables (`TableBlockRow`):** tables are laid out as real multi-column grids,
  not as one wrapping line per row. Parse header + delimiter alignment (left/center/right)
  + body cells; measure each column against available content width (respecting min column
  width, padding and cell gaps) and distribute widths so the table fits; build each cell as
  its own `StaticLayout` within its column width so **text wraps inside each cell** (inline
  spans/links/code included); row height is the maximum wrapped cell height across that
  row; cells are vertically padded; header row is visually distinct (bold/accent) and
  separators/grid lines use theme roles; column alignment follows GFM `:---:` markers; empty
  cells keep row height; rows/columns with inline Markdown render styled content. Very wide
  tables compress columns to the minimum and wrap cell text further instead of overflowing
  the page. No hardcoded hex; table backgrounds/lines resolve through theme roles and follow
  corner roundness where applicable.
- **GitHub alerts and Obsidian callouts:** blockquote callouts render as themed callout
  boxes with icon/accent color, title, body and optional `+`/`-` fold markers (view-only
  collapse, default state honored); all GitHub alert kinds (`[!NOTE]`, `[!TIP]`,
  `[!IMPORTANT]`, `[!WARNING]`, `[!CAUTION]`) and the Obsidian callout family/aliases
  (`note`, `abstract`/`summary`/`tldr`, `info`/`todo`, `tip`/`hint`/`important`,
  `success`/`check`/`done`, `question`/`help`/`faq`, `warning`/`caution`/`attention`,
  `failure`/`fail`/`missing`, `danger`/`error`, `bug`, `example`, `quote`/`cite`, plus
  custom fallback) render with nested callouts/blockquotes inside the body.
- **Fenced code syntax highlighting (budget-dependent):** the existing lightweight
  pure-Kotlin highlighter colorizes keywords, strings, comments, numbers, literals and
  operators for common info-string languages; unknown/absent languages render plain
  monospace; only visible code rows are highlighted/cached; no third-party parser.
- **Parser constructs:** GFM pipe tables, blockquotes/alerts/callouts+folds, thematic
  breaks, indented/fenced code with language info, nested/ordered/bullet lists with mixed
  markers/continuations, inline/code-span/link/autolink spans remain lossless in `:core`
  and support Full Markdown rendering; no third-party parser is added.

**Full Markdown Edit — raw source editor:** in Full Markdown mode + Edit, the document
area is replaced by a full-file monospace framework text editor showing the exact Markdown
source (headings, `- [ ]`, tables, fences, prose — all editable characters). The top bar
stays; handles/FABs/swipe/structured row gestures do not. Native text selection/cut/copy/
paste and the keyboard work; the editor resizes above IME insets. Unmodified bytes display
and save identically (BOM and each untouched line's EOL preserved; inserted newlines use
the document's dominant terminator; trailing-newline preservation intact). See §6.3/§7.2
for the debounced auto-save, conflict handling and session-level Undo snapshot on exit.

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
| `moveTaskGroup(taskIds, position)` | Multi-select move: remove the selected task blocks (each with its subtree; source order) and insert them together as one contiguous block before/after an unselected target row, preserving each block's exact raw lines/indentation and relative order; no-op if the resulting order is unchanged (e.g. `a,b,c,d` selecting `b,d` and moving up one gives `b,d,a,c`) |
| `indent(taskId)` / `outdent(taskId)` | Shift every line of the subtree by one indent step (2 spaces; or matching sibling's unit); outdent stops at column 0 and respects list validity rules; multi-select indent/outdent applies each valid selected subtree in one atomic edit group |
| `setCollapsed(headingId, bool)` | Insert or remove only the `>` + one space directly after `#{n} ` in the heading line |
| `editHeading(headingId, level?, title?)` | Rewrite hashes/title on that line only, preserving collapse flag and closing hashes style |
| `insertTextUnderTask` | Not in v1 (bound to growth); see Non-goals |

Structured Todo/Todo Edit operations (toggle/state/text/add/delete/move/indent/outdent/
collapse/heading-level/multi-select group operations) still refuse ordinary non-task content
lines (prose/ordinary lists/code/tables/quotes/comments): arbitrary edits to those lines are
performed only by Full Markdown Edit's raw source editor, which writes through the same
precondition/snapshot pipeline. Multi-select check/uncheck/state/delete/indent/outdent compose
existing edits atomically against one precondition check. All structured edits reference
parsed source ranges and preserve untouched bytes.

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
  `.md` as `application/octet-stream`), initial URI hint to internal-storage root
  (`com.android.externalstorage.documents` document `primary:`), not `Documents`/`Download`.
- **Create a new Markdown file:** the `+ create file` button in the file-list footer launches
  `ACTION_CREATE_DOCUMENT` with `CATEGORY_OPENABLE`, MIME `text/markdown`, suggested title
  `untitled.md`, and the same internal-storage-root initial URI hint. On result the returned
  URI is persisted with read/write permission, added to recent history as the new current
  file, and opened like any picked file (initially empty; editing/writing uses the normal
  lossless document path). Cancel leaves the current document/history unchanged.
- On open/create result: `takePersistableUriPermission(uri, READ | WRITE)`; store URI string
  and display name in `SharedPreferences` (`com.renderinguser.todomd.prefs`). Display name via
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
- The final two-column footer row of the quick-switch file list has `+ select file` |
  `+ create file`: select opens the picker (at internal storage root) and adds the chosen URI
  to history as the new current file (an already-present URI is moved to the top instead of
  duplicated, updating its name and path); create opens the system create-document picker
  for a new `.md` file and opens it in the same way.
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
- **Raw Markdown editor auto-save:** keep a dirty draft while typing; schedule a write
  **1.5 s after the last edit** (idle debounce). If typing continues without a 1.5 s pause,
  also flush at most every **5 s**; always flush/finalize immediately when leaving Edit
  mode, switching content mode, opening/switching files, opening Settings, or pausing/
  stopping the Activity. Each write re-reads the full file and compares full bytes with the
  expected snapshot before writing; if the file changed externally, abort the write (never
  clobber), keep the draft visible, stop auto-save and show a conflict banner. Saving an
  unchanged session performs no write.
- **Raw editor session Undo:** snapshot the exact `SourceFile` bytes before the first
  change in a Full Markdown Edit session; after any auto-save the session's "after" snapshot
  is the last saved bytes. When exiting Edit mode with changes, show a short-lived
  **`Edited · Undo`** pill (~5 s, same pill styling as existing Undo); tapping it restores
  the pre-session bytes through the same precondition check (refuses if the file changed
  externally since the last save). No changes → no pill/write.
- Syncthing picks up the new file; its own conflict handling remains the safety net for
  simultaneous edits on other devices.

### 6.4 Preferences schema (v0.2.0 reset)

- Add a `prefs_schema` integer preference (current value `2` for v0.2.0). On any app
  preferences initialization (MainActivity/Settings/WidgetConfig/provider), if the key is
  missing or differs from the current schema, **clear all app `SharedPreferences`** (theme,
  accent, corner roundness, recent files/current file, widget file/theme/background/
  opacity overrides, icon choice, old `view_mode`/`edit_mode`, etc.) and write the current
  schema + defaults. No migration from v0.1.0; user accepted a clean prefs reset. Markdown
  files and storage permissions are untouched. Widgets refresh to default/fallback state
  through the normal refresh path.
- New mode prefs: `content_mode` = `todo` (default) | `markdown`; `edit_mode` = false
  (View) | true (Edit). The old `view_mode` (`todo`/`all`) key and 3-state logic are removed.

---

## 7. UI specification

Single Activity (`MainActivity`), no fragments, no navigation library, no XML row layouts.
Always Catppuccin Mocha (dark). Framework theme `Theme.Material.NoActionBar` overridden with
Mocha window/status/navigation colors and dialog themes (surface0 background, text color,
blue/mauve buttons). Layout mirrors the reference screenshots with a decluttered ribbon:
file-switcher title + three icon buttons on top (content mode toggle, View/Edit toggle,
settings), document area in the middle (rendered list/document, or raw Markdown editor in
Full Markdown Edit), and floating **H+** / **+** buttons only in Todo Edit. The open/create
file actions live as the final two-column `+ select file` | `+ create file` row in the
quick-switch file list instead of a ribbon icon.

### 7.1 Top bar (programmatic horizontal `LinearLayout`, height ~56dp + top inset, mantle background)

- Left: a clickable **file-switcher title**, bold, ~22sp, active main-accent color (lavender
  `#b4befe` by default), ellipsized, filling the ribbon's full remaining width up to the
  three icon buttons with inner start padding (16dp + left inset) so the text aligns at the
  left page padding. **Tap feedback is a bounded rounded-rectangle ripple spanning the full
  title clickable bounds all the way from the left content edge (start inset) to the icon
  buttons — never a borderless/partial circle stopping after the first character — and is
  clipped to the title bounds so it never extends up into the status/notification-bar
  area.** Its text is the open document's display name; when no file is open it reads
  **`select file`** (not `todo.md`).
  - No recent files yet → tapping opens the SAF document picker directly (initial location
    root).
  - Recent history non-empty → tapping opens the quick-switch popup anchored at the top-left
    (below), not a centered dialog; its final row is a two-column `+ select file` |
    `+ create file` footer: select opens the SAF document picker at internal-storage root,
    create opens the SAF create-document picker at root with suggested name `untitled.md`.
  - The title updates on picker selection, history switch, and external restart restore.
- Right, three icon buttons (~48dp touch targets, tinted with the active theme's main accent,
  lavender `#b4befe` by default):
  1. **Content mode toggle** — switches **Todo mode** ↔ **Full Markdown mode** on single tap
     (no long-press action/dropdown). Icon indicates the current mode: checklist/list for
     Todo mode, folded-corner page icon (two text lines, the second shorter) for Full
     Markdown mode; accessible content description names the current mode and hints tapping
     switches to the other. Persisted as `content_mode` (`todo`/`markdown`).
  2. **View/Edit toggle** — switches **View** ↔ **Edit** on single tap, independently of
     content mode (no long-press action/dropdown). Filled open-book icon for View, pencil
     icon for Edit (unchanged); accessible content description names the current mode and
     hints tapping switches.
     Persisted as `edit_mode` (`false`/`true`).
     - **Todo mode:** View = clean checklist (square opens variant picker, task text toggles
       check/uncheck, text hold enters multi-select, heading tap collapse/expand, heading
       hold H1–H6 picker); Edit = Todo edit chrome (handles/swipe/inline/FABs/menus) with
       task text tap inline-edit, square tap variant picker, text hold multi-select, heading
       title tap inline-edit, heading hold H1–H6 picker.
     - **Full Markdown mode:** View = continuous rendered document (no cards); task text tap
       toggles, square tap/long-press opens variant picker, no multi-select, heading tap
       collapse/expand, heading hold H1–H6 picker; Edit = raw Markdown source editor.
     - Tile/toggle styling follows the global ribbon/MANTLE/accent button rules; no 3-state
       cycle or dropdown popup remains. Old `view_mode=all` / legacy mode prefs are reset by
       the §6.4 preferences schema reset.
  3. **Settings** (gear): opens Settings (see 7.6).
- **Multi-select ribbon:** while one or more tasks are selected (Todo mode View or Edit), the
  entire ribbon is replaced by the selection ribbon until selection ends: close (`✕`) button
  · `N selected` label · **Check/Uncheck** action (uses a square-checkbox icon rather than
  a bare check so it reads as a state toggle, not a confirm action: checked-square when
  pressing will check all, empty-square when pressing will uncheck all; if all selected
  tasks are checked → uncheck all to space; else check all using the document's dominant
  checked casing) ·
  **Delete** action (**Todo Edit only** — hidden in Todo View; removes selected task
  subtrees with a `Deleted · Undo` pill, then exits selection) · **Indent** action · 
  **Outdent** action (bold right/left arrow on the left plus a clean three-line indent glyph
  — top/middle/bottom lines with the middle line shortened right of the arrow; applied to
  selected tasks as one
  atomic group where valid; outdent stops at column 0). No Set-variant ribbon action —
  variant selection is via tapping the square/state icon of any selected task. Back and the
  close button exit selection; changing content mode, opening/switching files, external
  reload or leaving the screen clears selection.- There is **no clock/history icon** on the ribbon; switching files from history lives on the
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
  8dp rounded). Popups, menus, dialogs and action buttons use the ribbon color `MANTLE`
  as their background with a subtle `SURFACE0` border where a border is used, and resolve
  all text/icon/button/check colors from the **active theme/accent at open time** (no
  static Mocha XML colors for runtime dialogs/popups): file quick-switch popup, file-forget
  confirmation, grabber context menus, delete/conflict confirmations, WidgetConfigActivity
  theme dialog and action buttons, background editor controls, Settings reset-accent
  button, FABs/Undo pill/title ripple; selected items use accent stroke/icon without a
  lighter fill. Static XML color resources remain only as launch/fallback defaults and for
  fixed launcher-icon/picker preview artwork.

**Quick-switch file selector (ribbon dropdown, not centered):** opened by tapping the
top-left title when history is non-empty. It is a framework `PopupWindow` that expands as a
**full-width square (0dp corners) horizontal rectangle directly below the ribbon** (x=0,
y=topBar.bottom, width=screen/ribbon width, no gap) using the **same `MANTLE` color as the
ribbon**, with no rounded corners or border; it **casts the same soft shadow below its
lower edge as the ribbon elevation shadow** (a calibrated ~10dp bottom-only gradient inside
the popup bounds, no shadow around the upper/side borders) — visually an extension of the
ribbon. It is not a centered
`AlertDialog`. It lists up to 10 opened files most-recent-first; each row shows:

- the **file name** (15–16sp; current entry accent-colored, bold, with a `current` marker;
  other entries in normal `TEXT` color);
- directly beneath it the **full file path** (from the history entry's resolved path,
  e.g. `/storage/emulated/0/Documents/todo.md`) in small 11sp `SUBTEXT0` text, wrapped so the
  whole path is readable, not just the basename.

After the file rows, the last list entry is a single footer row tiled into two equal
columns/buttons: `+ select file` on the left and `+ create file` on the right, in accent text
with accent ripple touch feedback and ≥48dp touch targets (no vertical divider line). `+ select file` dismisses the popup
and opens the SAF document picker at internal-storage root; `+ create file` dismisses the
popup and launches `ACTION_CREATE_DOCUMENT` at internal-storage root with MIME
`text/markdown` and suggested name `untitled.md` (saving creates/persists/opens the new empty
Markdown file as current; cancelling changes nothing); long-press on the footer does nothing.
Tap a file row to make it current, load it, and dismiss the popup. Long-press a non-current
file row to confirm forgetting it (removes it and releases its persisted URI permission; the
current row shows a toast and is kept). Popup state lives in `SharedPreferences` together
with the current URI; the popup is dismissed on pause and follows the active theme/accent.

### 7.2 Document view (`DocumentView : View` inside a `DocumentScrollView : ScrollView`)

- Measures to total content height; the custom `DocumentScrollView` provides fling/scroll
  logic plus the themed vertical scrollbar described below.
- Flattening produces visible rows only (collapsed headings hide their cascading section;
  Todo mode emits only heading/task/continuation rows and omits all non-todo content; Full
  Markdown View emits all visible rendered content blocks in exact source order). Raw
  Markdown Edit uses a separate editor view instead of flattened rows.
- Row kinds: `HeadingRow`, `TaskRow`, `ContinuationRow`; Full Markdown View additionally
  `BulletRow`, `ProseRow`, `CodeRow`, `BlockQuoteRow`, `CalloutRow`, `TableBlockRow` (a
  table block owning per-cell `StaticLayout`s), `RuleRow` (HTML comment rows hidden by
  default/read-only). No `CardHeaderRow`, content-card or chunk row kinds exist in v0.2.0.
- Each row layout is a `StaticLayout` (built with spans) + icons/indent metadata; cached per
  document change and view width. Heights are computed at measure time; drawing only touches
  rows intersecting `canvas.clipBounds` (fast for thousands of rows). Tables measure each
  cell layout within its column width and a row's height is the maximum cell height
  (PLAN §4.6).
- Vertical rhythm: headings have top padding scaled by level; tasks ~40–44dp min touch height;
  indentation = 18dp per depth (capped at 10 levels with guide lines in surface1); checkbox
  icons ~24dp with a ~40dp checkbox hit target; 16dp horizontal page padding; generous
  spacing between top-level sections like the reference. Full Markdown content flows on the
  normal page background without card containers; callouts/tables/code keep their own
  themed block styling with no hardcoded hex.
- **Checkbox icons:** rounded-edge rectangles, not circles — unchecked is a rounded-square
  `OVERLAY2` outline; checked is a filled `GREEN` rounded square with a transparent check
  cutout.
- **Auto-dimming scrollbar (rendered document + raw editor):** both `DocumentScrollView` and
  the raw Markdown `RawMarkdownEditText` draw the same slim framework-only vertical
  scrollbar from their own scroll metrics (native platform scrollbars disabled): a rounded
  accent-role thumb over a faint track (`SURFACE2`/`OVERLAY0`-family role, theme roles only).
  It is **invisible at rest** and when content fits; it appears **dim** (~35% opacity) while
  the document/code is scrolling (touch drag/fling/programmatic scroll), and becomes **fully
  visible** (full accent opacity) only while the scrollbar lane itself is pressed or held
  (thumb drag or track press). After scrolling/scrollbar release it fades smoothly (~220 ms)
  to dim and then auto-hides (~500 ms idle) back to invisible; layout/content changes alone
  do not flash it at rest. Thumb height is proportional to the viewport with a
  ~48dp minimum and its travel maps linearly to the full scroll range. The right-edge
  scrollbar lane (~24dp) is reserved: pressing/tapping/dragging the lane jumps the thumb to
  the finger and scrubs the scroll position continuously (clamped), with a short press
  activation delay and touch-slop direction check so a horizontal swipe starting at the
  right edge (Android system Back gesture) aborts the scrollbar interaction without
  showing, jumping or scrubbing it; touches in the lane are consumed and never
  toggle/collapse/edit content. The lane is reserved in all rendered
  modes (page content/table/code/prose right padding clears it), and in Todo Edit the `≡`
  drag handle and its hit target sit immediately to the **left** of the lane, with text
  padding clearing both handle and lane; touching the lane never starts a row drag,
  selection, swipe or edit. FABs remain above the scrollbar and the Todo Edit track bottom
  is inset above the FAB area so the full track stays reachable. The raw editor uses the
  same lane/auto-dim/invisible-at-rest behavior with its right padding adjusted; its scrollbar follows IME
  resizes, cursor auto-scroll and programmatic line-anchor jumps. Pure scrollbar geometry
  (thumb size/top, no-overflow null, track/thumb offset mapping and clamping) lives in a
  testable helper.
- **Row press-hold ripple feedback:** pressing a task or heading row in any rendered view
  (and a foldable callout row in Full Markdown View) works like the recent-files list
  press feedback: a translucent 20% light overlay (white on dark themes, black on light
  themes) spreads as a radial circle from the exact touch point clipped to that row's
  bounds, reaches the full row within ~220ms, and **stays fully spread while the finger is
  held** (including long-press), with no vibration and no separate static fill. On release
  it fades out (~180ms); if released before expansion completes it finishes expanding then
  fades. It is cancelled/cleared immediately on touch cancel, window-focus loss, or when a
  scroll/swipe/drag begins; it is never shown for scrollbar-lane touches, edit-handle drag
  touches, or while an inline editor consumes the touch; tap and long-press outcomes are
  unchanged.
- **Todo task hit regions and gestures (both Todo View and Todo Edit):**
  - **Checkbox/state icon hit region** (same ~40dp touch target around the icon): tap opens
    the bottom-sheet Set state picker (20 variants) for that task. Tapping the square never
    toggles check and never edits text. Choosing the same state is a no-op; choosing a
    variant applies it (single task, or all selected tasks when multi-select is active and
    the tapped row is selected, see multi-select below).
  - **Task row hit region** (the whole task row across the content width, including the
    painted text, wrapped/continuation lines and the empty space to the right of the text;
    only the checkbox/state icon region, the Edit-mode `≡` handle and the reserved
    right-edge scrollbar lane are excluded):
    - Todo View: tap toggles unchecked ↔ checked (checked → space, any custom state →
      dominant checked char, empty → dominant checked char preserving existing `x`/`X`
      casing). Optimistic repaint + conflict-safe write.
    - Todo Edit: tap starts inline text editing for that task.
    - Todo View **and** Todo Edit: long-press anywhere on the task row (text or empty row
      space) enters multi-select and selects that task (see below). Long-press does not
      open the variant picker in Todo mode.
    - Truly blank space outside any task row (gaps, below the last row) does nothing.
  - **Multi-select (Todo View and Todo Edit):** long-press a task row selects that task and
    enters selection mode; headings can never be selected. While active:
    - Tapping a task row (its text or empty row space, excluding the square/state icon)
      toggles that task's selection (adds/removes); this is the only gesture that changes
      the selection set.
    - Tapping a square/state icon opens the variant picker: if that task is selected, the
      chosen variant applies to all selected tasks; if it is unselected, the chosen variant
      applies only to that task and the existing selection is unchanged.
    - The ribbon switches to the selection ribbon (PLAN §7.1): close/exit, `N selected`,
      Check/Uncheck all (smart toggle described there with square-checkbox checked/empty
      icon), Indent, Outdent, and—**only in Todo
      Edit**—Delete (hidden in Todo View; selected task subtrees, `Deleted · Undo`, then
      exits selection). Multi-select Indent/Outdent/Check/State work in both View and Edit;
      Delete is Edit-mode only; drag handles exist only in Edit mode.
    - Selected rows get a clear theme-role highlight (e.g. accent/SURFACE1 tint/indicator)
      and remain laid out/measure normally.
    - In Todo Edit, dragging the `≡` handle of **any selected task** moves all selected items
      together as one contiguous block in original document order (§7.3); handles remain on
      rows for single-item drag too. After a successful group drop the **same moved tasks
      stay selected** (selection ids remapped to their new positions, highlight/ribbon count
      preserved) so the group can be moved or acted on again; a no-op snap-back keeps the
      selection unchanged. Swipe-left delete is disabled while selection is active (use
      Delete action); Back or close exits selection; any mode/file/content switch, external
      reload, Undo restore or screen leave clears it.
- **Todo View:** the clean filtered checklist: only headings (including heading-only
  sections) and tasks/continuations, no non-todo content or placeholders. Task square tap =
  state picker, row tap = toggle, row hold = multi-select; heading tap (title or chevron) =
  collapse/expand with the collapse animation below; heading long-press = bottom-sheet H1–H6
  level picker. No drag handles, swipe delete, inline text editing or FABs.
- **Todo Edit:** Todo View plus `≡` drag handle immediately left of the scrollbar lane on
  every task/heading row (subtext0 color; its touch target ends at the lane boundary);
  swipe-left on heading/task deletes (red backing + trash, `Deleted · Undo`;
  heading swipe confirms when cascading tasks > 0); **task text tap edits it in place with an
  inline styled `EditText` overlay**; **heading title tap edits the title inline**; chevron
  tap collapses/expands; heading long-press opens the H1–H6 level picker; hold a drag handle
  opens its context menu (task: set state, edit text, add task/heading below, move up/down,
  indent/outdent, delete; heading: rename, change level, add below/after, move section up/
  down, expand/collapse, delete section). Square/state icon tap opens the variant picker.
  Task text hold enters multi-select. Inline editing and FABs:
  - Inline text editing: the overlay sits exactly over the row's text area (same color/
    size/bold styling and wrapping where practical), commits on IME Done or focus loss via
    the conflict-safe edit engine, cancels on Back, and keeps the checkbox/chevron and
    handle visible/operable. The window uses `SOFT_INPUT_ADJUST_RESIZE` and applies live
    **IME insets to the content bottom padding** so the list (and FABs/undo pill) resizes
    above the on-screen keyboard and bottom rows are never covered by it. When the keyboard
    closes, the editor commits/finishes and its cursor disappears. Any other interaction —
    touching elsewhere (first outside touch finishes the editor and is consumed), scrolling,
    dragging, swiping, collapsing/expanding, opening menus/dialogs/pickers, FABs, or top-bar
    controls — finishes the inline editor and removes cursor/keyboard before proceeding.
    Empty new items open straight into this inline editor.
  - Bottom-right FABs (56dp rounded squares, 16dp radius, 12dp gap, hidden outside Todo
    Edit) sit in a horizontal row: **H+ to the LEFT of +**, bottom-aligned at the content
    bottom-right: **+** appends an empty task (`- [ ]`) at the very bottom of the
    list/document, scrolls to it if needed and opens the inline editor with the keyboard
    (absolute scroll target `row.bottom + margin − viewportHeight`, rerun on IME resize);
    **H+** appends an empty H1 heading at the bottom with blank-line separation, scrolls and
    opens inline editor; **hold H+** opens the H1–H6 level picker first and appends that
    level at the bottom from the start. Edit-mode content gets bottom padding (FAB height +
    margin + breathing room, ~88dp) so the last rows/handles scroll above the FABs; view
    mode has no extra padding; auto-scroll and `scrollBlockIntoView` account for this and IME
    so newly added/edited bottom rows stay visible.
- **Full Markdown View (continuous rendered document):**
  - Flattens all visible blocks in source order with no cards/chunks/chunk gaps; renders
    headings/tasks with the same typography/icons as Todo mode, plus nested/ordered lists,
    prose, fenced/indented code with optional syntax highlighting, blockquotes/callouts,
    thematic breaks and **proper GFM tables** where text wraps inside each table cell
    (PLAN §4.6).
  - Task row tap (text or empty row space) toggles check/uncheck; square/state icon tap
    opens the variant picker; **long-press anywhere on a task row also opens the variant
    picker** (no multi-select in Full Markdown mode); heading tap (title/chevron)
    collapses/expands its cascading section;
    heading long-press opens the H1–H6 level picker. Collapse animation/hit cancellation
    rules below apply. No drag handles, swipe delete, inline editing, FABs or menus.
  - Links (http/https/mailto) open externally via framework intent; callout `+`/`-` fold
    markers toggle view-only; ordinary content rows are read-only here (edit them in Full
    Markdown Edit raw editor). Unknown syntax falls back to visible raw prose.
- **Full Markdown Edit (raw source editor):**
  - A full-file monospace framework editor (`RawMarkdownEditText : EditText`) replaces the
    flattened view in the content area below the ribbon (theme base/text/accent colors, no
    XML row layouts; scrolls vertically with the same tied/auto-dimming custom scrollbar lane
    as the rendered document, resizes above IME with live inset padding). Shows the exact
    Markdown source so all
    headings, tasks, prose, tables, code fences and comment lines are directly editable with
    native selection/cut/copy/paste and the on-screen keyboard; no handles/FABs/swipe/
    structured gestures in this state. Unmodified text preserves exact bytes; BOM and every
    untouched line's ending are preserved through edits, inserted newlines use the dominant
    terminator, and trailing-newline behavior stays lossless (via `SourceFile`/`RawLine`).
  - **Auto-save:** while typing, save 1.5 s after the last edit; if typing continues without
    a 1.5 s pause, flush at most every 5 s. Always finalize/flush when leaving Edit mode
    (tapping View or Content toggle, switching to Todo mode), opening/switching files,
    opening Settings, pausing/stopping the Activity, or pressing Back in the raw editor
    (Back finalizes the save and switches to Full Markdown View rather than leaving the
    app). Each save goes through the single serialized write executor with full re-read/
    full-byte precondition check; if changed externally, abort, keep draft, stop auto-save
    and show a conflict banner (never clobber). Unchanged content performs no write.
  - **Session Undo pill:** capture the exact pre-session `SourceFile` bytes before the first
    edit; after autosaves, the last saved bytes are the session's "after" snapshot. On
    exiting Edit with changes, show a bottom-left `Edited · Undo` pill (~5 s, same styling as
    existing Undo); tapping restores pre-session bytes through the same precondition check
    (refuses if the file changed externally since last save). No changes → no write/pill.
    This is one snapshot for the whole raw-editor session; Todo Edit keeps its existing
    per-action `Moved/Deleted · Undo` pill behavior.
- **Collapse animation:** heading collapse/expansion animate in both directions (~180ms
  framework `ValueAnimator`) for expanded↔collapsed document updates: collapse slides visible
  descendant rows toward the heading (clipped below heading bottom, fading as they enter)
  while following rows slide up to new layout; expansion reverses it with rows emerging from
  under the heading while following rows slide down; view height animates each frame so the
  clipping region never collapses to zero (expansion still animates when last). Temporary
  collapse/restore while dragging a heading animates the same way. Animations are visual over
  already-updated rows (file bytes unchanged); a new touch `ACTION_DOWN` (not the drag's own
  MOVE/UP/CANCEL), theme/mode change or newer update finishes/cancels immediately; system
  animation scale respected. **Scrolling/touch cancellation cancels any pending long-press**
  so holding while a scroll starts never opens pickers/menus or enters multi-select.
- **Per-file saved scroll position:** the app persists each file's last scroll anchor
  (top visible source line + within-row pixel offset for rendered views; top source line for
  the raw editor) keyed by the recent-file URI whenever switching files, opening another
  file, or pausing/leaving the activity. Reopening that file (file switcher, Open with,
  recents after app restart/rotation) restores that anchor after the document loads/lays
  out (same source line fallback if mode/layout changed or file shrank); no stored anchor
  starts at top; forgetting a file removes its stored scroll position.
- **Scroll anchoring across all mode switches:** switching any of the four combinations
  (Todo/Full Markdown content mode or View/Edit interaction) or between Full Markdown View
  and raw editor captures the top visible source line + pixel offset before rebuilding and
  restores that line at the same offset after layout (falling back to the next visible row
  at/after that source line when the old line is hidden in the new mode, e.g. content lines
  switching to Todo View); raw editor line/scroll maps to the same source-line anchor;
  heading collapse/expand, edit-mode handle/chrome changes and theme switches preserve the
  anchor where practical. Applying a successful edit re-parses and scrolls to keep the
  edited/anchored block visible.
- Accessibility baseline: row content descriptions, checkbox/state picker action names;
  deeper TalkBack virtual-node support is a stretch goal (not required for v1).

### 7.3 Edit-mode gestures

**Drag to reorder** (Todo Edit only; card drag/chunk move removed): touching/dragging the
`≡` handle starts a block drag (parent `ScrollView` interception is disabled for the
gesture). The detailed single-row drag rules below apply to reorderable heading/task rows
and their valid drop targets. The dragged row floats with the finger; other rows stay put while a 2dp accent gap line marks the drop position (before or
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
**Reordering todo items has full placement freedom within the document:** a dragged task
(or heading) can drop before/after headings or tasks (including across different heading
sections), or as a child of eligible list items where nesting applies, adopting destination
indentation/structure. **Returning a dragged block to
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

**Multi-select group drag (Todo Edit only):** while multi-select is active, pressing/dragging
the `≡` handle of **any selected task** starts a group drag of all selected task blocks.
Selected tasks move together as **one contiguous block** in their original document order
(for `a,b,c,d` with `b,d` selected, moving up one produces `b,d,a,c`), removing them from
their original positions and inserting the block at the resolved drop position. Each selected
task block keeps its exact raw lines/subtree bytes and relative indentation; a selected
ancestor covers its subtree once (selected descendants are not duplicated). Drop targets are
before/after unselected task or heading rows (same target snapping and a 2dp accent drop
indicator; no nesting drop in group drag — use Indent/Outdent ribbon actions for
indentation). Auto-scroll uses the same edge-ramp rules; releasing at the original effective
order is a no-op with no write/pill; invalid drops snap back; successful move writes
atomically with `moveTaskGroup` and shows `Moved · Undo`. Handles remain visible on selected
rows in Edit mode; View-mode multi-select has no handles (use ribbon Indent/Outdent/Check;
Delete is available only in Todo Edit). Swipe-left delete is disabled during multi-select.

**Swipe to delete** (Todo Edit, not during multi-select): dragging a row left past ~35% of
the view width (or 96dp) with a quick release deletes that block. A live translation/alpha
fade follows the finger while a **`RED` row backing with a `CRUST` trash/delete icon on the
right** is revealed behind the moving row (the row content carries an opaque `BASE` backing
so only the uncovered right strip shows red + trash); releasing short snaps back. Task delete
removes the subtree; a heading swipe asks for confirmation when the section contains tasks.
Ordinary Markdown lines are not present in Todo Edit; content changes happen only through
Full Markdown Edit's raw editor. After deletion a small "Deleted · Undo" pill appears
bottom-left for ~5 s (or until the next edit) and restores the exact original bytes.

### 7.4 Menus & dialogs

**Edit-mode task menu (hold `≡` handle):** themed `MANTLE` context dialog (title = task text
preview) with an icon for every item: Set state… (state checkbox icon) · Edit text (pencil)
· Add task below (add) · Add heading below (heading icon) · Move up (up arrow) · Move down
(down arrow) · Indent (indent icon) · Outdent (outdent icon) · Delete (trash, red accent).
Icons and label text follow the active theme; the dialog background matches the ribbon
`MANTLE` with the global corner roundness. (In Todo View task square tap opens the state
bottom sheet; task text hold enters multi-select. In Full Markdown View no handles/menus
exist: task text toggles, square tap or task long-press opens the variant picker; heading
long-press opens the H1–H6 picker.)

**Heading level picker (long-press a heading row/title in Todo View, Todo Edit or Full
Markdown View; also in Edit-mode heading handle menu):** a framework bottom-sheet
`Dialog` matching the variant sheet (transparent window, `Gravity.BOTTOM`, slide
animations, dark compact `MANTLE` sheet with 16dp top radius, 40×4dp `SURFACE2` handle,
≤50% screen height, bottom nav-inset padding) containing just a **vertical list of H1–H6
headings**: each row shows `#` repeated by level (`OVERLAY0`) and a `"H<level> Heading"`
preview in that level's heading accent color/bold type scale, with the current level
highlighted (`SURFACE1` + accent stroke or accent text). Tapping a row applies
`editHeading(level)` and dismisses; outside/Back cancels.

**Heading handle menu (hold `≡` on a heading):** themed `MANTLE` context dialog with icons
(Rename heading pencil · Change level heading icon · Add task below heading add · Add
heading after heading icon · Move section up/down up/down arrows · Expand/Collapse chevron
· Delete section red trash). The Bullet handle menu uses the same themed icon-row dialog.
All file-forget/delete/conflict confirmations are themed dynamically (MANTLE background,
theme text/title/buttons, global corner roundness) and never fall back to static Mocha XML
colors.

**Set state picker (bottom sheet, not centered dialog):** opened by tapping a task's
square/state icon (Todo View/Edit and Full Markdown View), long-pressing a task row/text in
Full Markdown View, or via the Edit-mode task handle menu "Set state…"; while multi-select is
active, tapping the square of a selected task applies the chosen variant to all selected
tasks, and tapping the square of an unselected task applies it only to that task without
changing selection.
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

**In-place text editing:** no text-edit popup dialogs. In Todo Edit, tapping task text (or a
heading title) mounts a styled `EditText` exactly over that row's text (same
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
editor. Full Markdown Edit uses the full-file raw source editor (§7.2) instead of row
inline editors.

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

**Multi-select mode:** long-press any task row in Todo View or Todo Edit selects it and
swaps the ribbon for the selection toolbar (§7.1): close/exit, `N selected`, Check/Uncheck
(smart toggle: all selected checked → uncheck all to space, else check all using dominant
checked casing), Indent, Outdent, and Edit-only Delete (hidden in Todo View). Tapping a task
row (including its empty row space,
not the square) adds/removes selection; heading rows cannot be selected; tapping a selected
task's square opens the variant picker applying to
all selected tasks, while an unselected task's square opens it for that task alone without
changing selection. Check/State/Indent/Outdent apply atomically to the selected task blocks
(each valid subtree shifted one indent step; outdent stops at column 0; invalid boundary
items are skipped), keep selection active, and update the ribbon count as needed. Delete
removes selected task subtrees with a `Deleted · Undo` pill and exits selection. In Todo Edit,
dragging any selected item's handle group-moves all selected items (§7.3) and keeps those
moved tasks selected afterward (including selected descendants of a moved ancestor; no-op
snap-back leaves selection unchanged); Undo restore clears selection. Back/close exits
selection; mode/content/file changes or reload clear it.

**Delete:** from menu removes the whole subtree (confirmation states how many tasks are
included; **heading deletion confirmation counts every task in the cascading section,
including nested subheadings, and must show the confirm dialog whenever that count is > 0**);
swipe-delete uses the Undo pill instead (heading swipe also confirms when any cascaded task
exists). Multi-select Delete uses the same Undo pill for the atomic group deletion.

### 7.5 Edit feedback

- Optimistic local apply, then write; on failure (precondition mismatch, I/O) reload and show
  a short `Toast`.
- Undo: swipe/delete, drag-reorder, multi-select actions and menu move operations push the
  pre-edit snapshot to the Undo pill; the pill label reflects the action — **"Deleted ·
  Undo"** for deletions and **"Moved · Undo"** for reorder/move operations — and writes the
  previous content back (subject to the same file-changed precondition check). Full
  Markdown Edit auto-save keeps one session snapshot and shows **"Edited · Undo"** on exiting
  Edit when anything changed (PLAN §6.3/§7.2). At most one-level pill undo; deeper undo is
  not needed.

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
Both the **H+** and **+** FABs use the same active accent color as the main UI (no separate
blue fallback); links continue to use the theme's `blue` role. Defaults: **Catppuccin Mocha + lavender accent**. Each theme has its own
default accent role used when the user has never picked one.

**Corner roundness setting:** Settings includes a **Corner roundness** control immediately
below the **Accent color** section (above Theme): a horizontal framework `SeekBar` 0–24dp (continuous integer dp,
value readout such as `0 dp`/`8 dp`, accent progress/thumb) bound to pref `corner_radius_dp`
(default 8dp; range clamped 0–24). Changing it applies live to the Settings screen
and immediately persists; returning to the main screen/opening dialogs/popups/editors uses
the new radius everywhere. It drives **all rounded-edge rectangle radii in app UI**:
callout/table/code/quote containers, raw editor container/selection surfaces, top-bar
popup/file-selector backgrounds, FABs/Undo pill/title ripple mask, buttons/options/rows in Settings,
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
theme id. **Section "Corner roundness"** (slider 0–24dp, default 8) sits directly below
Accent color and above Theme. Below Theme comes section "App icon" (icon-only 4-column
preview grid of launcher icon variants, see 7.7), followed by a note-only **"Widget"**
section (no widget controls in app Settings: a short note tells the user widget file,
theme, background and transparency settings are per widget and are accessed from the
widget's own settings on the home screen/Android widget hook, see §8). Then section
"About" (app name `todo.md`, version, note that files sync externally). Changes are saved
on tap.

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
- **Background (per-widget via Android widget settings hook; no app Settings widget
  section):** the card background is a rounded 16dp fill with **no outline/border at all**
  (the old surface2 border is removed — no outline is drawn that could be clipped by the
  rounded corners). It is controlled by persisted color + opacity preferences and re-renders
  immediately when changed. Global prefs (`widget_background` / `widget_background_opacity`)
  remain only as an internal fallback default for widgets without a per-widget background
  override (not exposed in app Settings; app Settings only shows a note directing users to
  the widget's per-widget settings); each widget configured through the hook screen can
  store its own background override (see per-widget background below):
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
    rows/checkboxes — not just a flat swatch), **color swatches** (the widget's effective
    theme palette in a **uniform 7-column, 3-row grid** with aligned cells, selected swatch
    outlined: background/base roles Crust, Mantle, Base, Surface 0, Surface 1, Surface 2,
    Overlay 0 plus all 14 accent colors), and **actually colored 4-channel
    controls**: gradient tracks/thumb for Red 0–255, Green 0–255, Blue 0–255, and
    Transparency 0–100% (checker behind alpha gradient), each with a value readout, plus a
    hex field for any `#RRGGBB` (invalid rejected) and a "Use theme color" reset. The
    built-in hook screen uses the widget's **effective theme** (its per-widget theme
    override, or the app theme when following) **only for the sample preview's inner
    widget content** (preview header/category/task/state colors and preview fill), so
    changing the widget theme updates what the widget preview looks like immediately. All
    editor chrome outside that preview — section/status text, swatches, "Use theme color"
    button, hex field, RGB/transparency labels and values, slider thumbs/tracks — always
    follows the **app theme/accent** and never restyles when the widget theme changes; the
    transparency checkerboard (both in the preview backdrop and behind the transparency
    slider) uses fixed theme-independent neutral gray cells and stays constant across all
    app and widget themes. **Swatches are the deliberate exception:** they use the widget's
    effective theme palette (14 accents plus background/neutral roles Crust, Mantle, Base,
    Surface 0–2, Overlay 0 laid out in an aligned 7-column grid) so selecting a widget
    theme updates the available colors and dark background colors such as Catppuccin Mocha
    Mantle are directly pickable. App Settings has no widget
    controls and only shows a note
    explaining that widget settings are per-widget and accessed from the widget itself on
    the home screen.
- **Built-in Android widget settings hook screen:** `WidgetConfigActivity` (themed,
  exported) is registered with `android.appwidget.action.APPWIDGET_CONFIGURE` and referenced
  by `android:configure` above, so Android/launchers launch it when the widget is added or
  reconfigured (`widgetFeatures="reconfigurable"`; launcher support for re-opening existing
  widgets varies). It reads `EXTRA_APPWIDGET_ID`, defaults to `RESULT_CANCELED`, shows the
  background editor **and per-widget file and theme selectors**, and on Save persists the
  per-widget background override + selected file + selected theme for this widget id only,
  refreshes widgets, sets `RESULT_OK` with the widget id and finishes; Cancel/Back leaves
  prefs unchanged and returns `RESULT_CANCELED` (so adding a widget can be aborted). The
  app Settings screen does not duplicate per-widget controls; its Widget section is a note
  telling users to access widget settings from the widget on the home screen.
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
  widget theme in the background editor's sample preview content (sample
  header/category/task/state colors and theme-base fill when background color = theme);
  the surrounding editor controls keep the app theme/accent. If the widget is still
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
  changing one widget's background affects only that widget (the legacy global default is
  only a fallback for widgets without overrides and is not editable in app Settings).
  Theme-color backgrounds resolve
  against that widget's effective theme base.
- **Widget is complete for its scope — todo-only:** the widget never needs to show more
  than todo items/headings/categories and ignores full-document content and Full Markdown
  rendering (prose, ordinary bullets, code, tables, quotes, callouts). It
  reads the document in Todo mode and shows **all visible tasks in exact document order**, including checked tasks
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
| Full Markdown rendering + table layout | Linear row flattening < 5 ms typical; table cell wrap/layout only for visible tables; scrolling smooth | Continuous flattened rows in `:core` (no chunk/card projection); per-table column widths + cell `StaticLayout`s cached until width/document change; only visible rows/tables draw |
| Extended Markdown/code highlighting | Highlight only visible code rows; negligible APK growth; no heavy dependency | Tiny built-in token tables/tokenizer in `:core`; cache highlighted spans per visible row; fallback plain monospace if APK/latency budget is threatened |
| Raw Markdown auto-save | No per-keystroke disk writes; 1.5 s idle debounce, ≤5 s continuous flush | Serialized background writer with full-byte precondition; flush on exit/pause; single session snapshot |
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
reading (Todo mode and continuous Full Markdown View) is supported, QA fixtures/examples
may and should also include ordinary Markdown content — plain bullet and numbered/nested
lists, prose, tables, code blocks, blockquotes, GitHub alerts/Obsidian callouts, links,
thematic breaks, comments — to exercise full-Markdown rendering; bullets are allowed as
regular Markdown content. Include a table with long cell text to verify per-cell wrapping
and GFM alignment.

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
- **View modes / content-interaction matrix (v0.2.0):** content-mode and edit-mode prefs
  (`content_mode`, `edit_mode`) produce the four independent combinations; schema-version
  mismatch clears all prefs and writes current defaults; no Card/chunk projections remain
  (`MarkdownChunks`/`moveChunk` absent); Todo mode row projection hides every non-todo
  block while Full Markdown View includes all visible blocks in exact source order; heading
  `# >` collapse hides cascading headings/content identically across modes; widget snapshot
  ignores content.
- **Full Markdown rendering + tables:** nested/ordered/indented lists and loose lists,
  links/autolinks/inline code spans, GitHub alerts and all Obsidian callout types/aliases
  plus `+`/`-` fold markers, nested blockquotes, syntax-highlighter token categories for each
  supported language with plain monospace fallback, unknown syntax falling back to visible
  prose. Pure table layout tests: header + body cell parsing, GFM alignment left/center/right,
  column width fitting/distribution at phone widths, per-cell wrapping (long cell text wraps
  inside its column, not the whole row), row height = tallest cell, empty cells, inline spans
  in cells, very wide/many-column tables stay within page bounds.
- **Raw Markdown editor / writes:** 1.5 s idle debounce, max 5 s continuous flush, final flush
  on edit/mode exit/pause; full-byte precondition rejects stale writes without clobber;
  BOM + CRLF/LF per untouched line preserved; inserted newlines use dominant terminator;
  unchanged session no write/pill; session `Edited · Undo` snapshot restores exact
  pre-session bytes and refuses when file changed externally.
- **Task gestures / multi-select / group operations:** square tap opens picker (never toggles);
  task row tap toggles in View / inline edits in Edit; row long-press enters/extends selection;
  only task row tap changes selection (empty row space included); selected square applies
  variant to all selected, unselected
  square applies only to that task; headings unselectable; heading tap collapse/expand in
  View, inline edit in Edit, long-press H1–H6 in all rendered modes; Full Markdown View
  task long-press opens picker and has no multi-select. Ribbon actions smart check/uncheck
  casing, atomic delete + Undo, group indent/outdent; group drag keeps moved tasks selected
  after drop (remapped ids, including selected descendants), no-op keeps selection, Undo
  clears selection; `moveTaskGroup` surgical-diff tests including `a,b,c,d` selecting `b,d`
  moved up one → `b,d,a,c`, subtree/selected-descendant dedupe, no-op original order, move
  back restores exact bytes; scroll-anchor capture/restore
  across all four mode switches and raw-editor line mapping with hidden-line fallback.
### Manual QA checklist (run in ROADMAP Phase 12)

SAF pick + persist across reboot; top-left title shows `select file` with no file and the
open file's name after picking; ribbon has three icon buttons (content, view/edit, settings;
no folder icon); title tap with empty history opens the picker; title tap with history opens
the quick-switch popup anchored at the top-left (not centered) showing each file's name plus
its full path in small text and a final two-column footer `+ select file` | `+ create file`;
select opens the picker at internal-storage root (not Documents/Download), create opens the
create-document picker at root with suggested `untitled.md`, saving creates an empty `.md`
file and opens it as current while cancel changes nothing; tap switches files, long-press
forgets a non-current entry, current cannot be forgotten; no clock/history icon on the
ribbon; revoked
permission handling; Syncthing edit while app open and while closed; widget toggle/edit/
conflict; widget after 30-min update; widget categories/collapse+show, all checked tasks in
exact document order, checkbox check/uncheck direct, refresh direct, every other press opens
the app; widget background theme/custom color/continuous transparency + preview/swatches/
channel controls; built-in widget config hook (Save/Cancel, per-widget file/theme);
permission revoked; file deleted; rotation; large file scrolling. Widget editor chrome
(labels, Use theme color button, hex field, RGB/transparency controls) follows the app
theme/accent even when a different per-widget theme is selected; the transparency
checkerboard keeps fixed neutral gray cells independent of all themes; the swatch palette
and sample preview content follow the selected widget theme, with swatches including both
its accents and background roles (Crust/Mantle/Base/Surface 0–2/Overlay 0) in a uniform
7-column grid.
v0.2.0 modes/UX: file-forget confirm and grabber context menus follow the active theme with
MANTLE backgrounds/theme text/buttons and global roundness; handle menus show leading icons
for every action (red delete); file switcher shows shadow only below its lower edge; all
other dialogs/popovers surveyed for dynamic theme roles; incompatible prefs reset clears
prefs once and starts at defaults
(Mocha/lavender, Todo View); content button toggles Todo ↔ Full Markdown (list ↔
folded-page icon) and View/Edit toggle toggles View ↔ Edit (open-book ↔ pencil, pencil
unchanged) with no long-press actions; pressing task/heading rows in Todo View/Edit and
Full Markdown View shows a light radial ripple expanding from the touch point to fill the
row and staying fully lit while held (fading on release, cancelling on cancel/scroll/swipe/
drag) without changing tap/long-press behavior; all four combinations work and
scroll-anchor the same source line (including hidden content fallback and raw-editor line
mapping); Todo View hides all non-todo content; Full Markdown View renders continuous
document with no card containers; tables have header + aligned columns, grid/header styling,
and long cell text wraps inside its cell with row height matching the tallest cell; task
square tap opens the 5×4 20-state sheet (selected state highlighted, no write until chosen,
outside/Back cancels), task text tap toggles only in View, task text tap inline-edits in
Todo Edit (no popup; commits Done/focus loss, Back cancels, IME resize/close behavior,
any other touch finishes editor first); heading tap collapses/expands in View, edits title
in Todo Edit, long-press opens H1–H6 picker in both Todo and Full Markdown views; Full
Markdown View task row tap toggles, square tap and task row long-press open state picker, no
multi-select; opening a previously scrolled file restores its saved scroll anchor across
file/app reopen; rendered and raw-editor scrollbars are invisible at rest, dim while scrolling,
fully visible while the scrollbar lane is pressed/held, auto-hide after idle, drag/tap-scrub
the full document, use theme roles, and their right-edge lane ignores horizontal edge
swipes (system Back) without showing/scrubbing while never triggering task taps/drag
handles and keeping Todo Edit handles easy to grab; task row
long-press in Todo View/Edit enters multi-select and swaps ribbon
(X, N selected, Check/Uncheck, Delete, Indent, Outdent — no Set variant); tapping a task row
(text or empty row space) adds/removes selection; selected square opens picker applying to all selected while
unselected square affects only that task; selected rows highlighted; headings cannot be
selected; Check/Uncheck uses a square-checkbox icon (check-in-square / empty-square) and
updates checked state/casing atomically, Delete (Todo Edit only;
hidden in Todo View ribbon) removes selected subtrees with Deleted·Undo and exits selection,
Indent/Outdent update selected groups atomically; dragging any selected handle in Todo Edit moves selection as one block and
keeps the moved tasks selected afterward (test `a,b,c,d` selecting `b,d` move up one →
`b,d,a,c`, original-order no-op keeps selection, Moved·Undo, Undo clears selection,
auto-scroll); swipe delete/red backing/trash + Deleted·Undo still works outside
multi-select; drag-handle reorder including heading collapse/animation still works; Full
Markdown Edit raw monospace source editor edits headings/tasks/prose/tables/code; typing
auto-saves ~1.5 s idle (and every ≤5 s continuous), flush on leaving Edit/mode/file/pause;
no per-keystroke writes; external change conflict shows banner and does not clobber; exit
Edit after changes shows one Edited·Undo pill restoring pre-session bytes (and refuses if
disk changed), no changes → no write/pill; Back saves and returns to Full Markdown View;
landscape header ribbon; title tap feedback; +/H+ FAB behavior and IME scroll clearance;
settings theme/accent/roundness/icon/widget editor checks; airplane mode works; system bars
themed.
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
  `versionCode = 1`); follow semantic versioning for later tags. The v0.2.0 redesign
  (Phase 18) bumps to `versionName = "0.2.0"`, `versionCode = 2` and is released after its
  roadmap completes (owner direction 2026-12-20). The v0.2.x follow-up release (Phase 19)
  bumps to `versionName = "0.2.1"`, `versionCode = 3` and is released after the v0.2.1
  showcase media refresh and owner approval (owner direction 2026-12-21). Release artifacts use the same
  `todo.md-v<version>-...` naming/checksums/signing flow and README/CHANGELOG updates.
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
  app-content only, default Mocha + lavender + corner roundness 8; GIFs 720px wide, low fps,
  <5MB each) via `scripts/demo-capture.sh` (backup/restore prefs, push/open fixtures,
  screenshot crop, screenrecord→GIF conversion; GIF crop/fps/trim overrides support widget
  and full-app clips). Themes focus uses stitched screenshots: dark/light labeled theme
  sheets on the same fixture and scroll position, the Settings theme picker, and a stitched
  page-1 widget transparency checker sheet (including 100% transparent/no fill). Grouped showcase
  GIFs stitch four tall clips 1×4 horizontally at 8fps, holding shorter clips on their last
  frame until the longest finishes; the widget-editor clip scrolls WidgetConfigActivity and
  demonstrates per-widget theme + background color swatch + transparency changes. **v0.2.1
  showcase refresh (owner storyboard 2026-12-21):** two 1×4 stitched 1440×759 workflow GIFs
  — first: multi-select variant/delete, swipe-delete+Undo → file switch/forget, check all in
  category + delete category, heading level + move with content; second: selected/multi
  clumped move, add task + rename heading → Settings scroll bottom, edit table + add
  paragraph (Full Markdown Edit → View), full widget editor usage (theme, background color,
  transparency) — plus one widget-usage GIF on page 4 (items checked + heading
  uncollapsed), a 4-theme dark stitched sheet, and a 4-theme light stitched sheet; no theme
  editor/picker page in the showcase; generated media stays untracked until owner approval. Capture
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
| Table layout cost/incorrect wrapping on narrow screens | Pure column-width algorithm + per-cell `StaticLayout` unit tests; cache measured tables; device-check long cell text, alignment, many columns |
| Raw editor auto-save clobbering Syncthing changes or writing every keystroke | 1.5 s debounce + ≤5 s periodic + exit flush; full-byte precondition before each write; conflict banner aborts save; single session Undo snapshot |
| Multi-select group drag corrupting nested lists or duplicating subtrees | Pure `moveTaskGroup` core operation with surgical-diff/property tests; drop targets only before/after unselected rows; no-op/restore verification; device gesture QA |
| Prefs schema reset deleting needed settings unexpectedly | Documented v0.2.0 reset is accepted; reset all app prefs on schema mismatch; never touch Markdown files/storage permissions; widget fallback verified |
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
8. v0.2.0 modes (owner direction 2026-12-20): Card view/chunks removed; independent content
   toggle (Todo mode default ↔ Full Markdown mode) and View/Edit toggle; Full Markdown View
   is continuous rendered Markdown with proper table-cell wrapping and no cards/chunk moves;
   Full Markdown Edit is a raw source editor with 1.5 s idle auto-save (≤5 s continuous
   flush), full-byte precondition conflict handling, and one `Edited · Undo` session snapshot
   on exit; prefs schema reset (no migration); task UX: square opens variant picker, text
   tap toggles (View) or inline-edits (Todo Edit), text hold multi-selects in Todo View/Edit
   with ribbon actions (Check/Uncheck, Delete, Indent, Outdent) and group handle drag, heading
   tap collapses in View/edits in Todo Edit/long-press H1–H6; Full Markdown View has no
   multi-select and task long-press opens the picker; widget remains todo-only. Release as
   v0.2.0 after roadmap completion.
9. Full Markdown reading scope: full Markdown + extended Markdown including Obsidian and
   GitHub callouts/alerts, nested/indented unordered and ordered lists, links/autolinks,
   inline code, GFM tables with proper cell wrapping/alignment, and fenced code syntax
   highlighting via a lightweight built-in tokenizer (fallback to plain monospace if
   budget-threatened).

---

## 15. Desktop Conky companion (`conky-widget/`)

An optional, fully self-contained desktop companion lives in `conky-widget/`; it does not
change the Android app, release artifacts, or `:core`. Everything needed is inside that
folder (no Java/JVM, no Android prefs, no network). It requires **Conky ≥ 1.23.0 on X11
with XInput2/libXi** (`Xinput` + `Mouse events` compiled in), where native
`lua_mouse_hook` delivers button, motion and scroll events on owned windows.

- **Files:** `todo.conf` (top-of-file user variables + Conky window setup), `widget.lua`
  (Cairo drawing, scrolling, hit-testing, file state, actions, native mouse hook),
  `parser.lua` (widget-only Lua port of the Markdown snapshot rules), `edits.lua`
  (stale-safe single-line task/collapse edits preserving BOM/EOL/trailing bytes),
  `icons.lua` (Cairo drawable paths generated from the Android state/chevron/refresh vector
  drawables), `tests/` (headless Conky/Lua checks), and `README.md`. No helper process or
  input bridge is used.
- **Configuration variables (no settings UI, no theme picker):** `todo_file` (path,
  `~/` expanded), `font_family` and `font_size` (defaults match the terminal: Hack Nerd Font,
  11), `width_chars` (default 32), `height_chars` (default 16), `position` (default
  `"top_right"`), `gap_x`, `gap_y`, `foreground`, `muted`, `dim`, `accent`, and the used
  colors `red`, `orange`, `yellow`, `green`, `teal`, `blue`, `light_blue`, `purple`, `pink`
  with trailing comments naming the Catppuccin Mocha source (only colors the widget actually
  draws; defaults Mocha). There is **no background color/card**: the window is fully
  transparent and only text/icons are drawn. `popup_background` (default `"#181825"`,
  Catppuccin Mocha Mantle) and `popup_background_opacity` (default 0 = no panel) control
  the optional picker backdrop. `open_command` defaults to `"neovide"` (the file path is
  appended and launched in the background on right-click anywhere except a task
  checkbox; empty is allowed and means no-op).
- **Window/sticky behavior:** follows the existing `~/.config/conky` widgets: override
  window, `undecorated,below,sticky,skip_taskbar,skip_pager`, fully transparent ARGB window
  (Conky ≥ 1.23 enables ARGB automatically; `own_window_color = "#0000"` for a transparent
  window background), **no card/background fill** (text and icons only), no border; default
  primary display top-right. Drawing uses `conky_surface()` (backend-agnostic Cairo surface
  owned by Conky); the deprecated X11 surface/visual settings are not used.
- **Rendering parity with Android §8 (todo-only):** fixed header row at the top
  (`todo.md` title in `accent` bold, `file · completed/total` subtitle in `muted`, refresh
  icon in `accent`) that does not scroll; only the rows below scroll; all tasks in exact
  document order including checked/custom states, no
  filtering/reordering/cap; only headings that own at least one task become category rows;
  collapse state comes from the document's `# >` flag with the same hidden-descendant
  semantics; progress counts every task in the document; heading levels H1–H6 use the same
  accent colors; 22 state icons/colors, checked/cancelled strike text dimmed, 20px chevrons
  and 36dp checkbox hit cells; fallbacks `All clear` (no tasks) and `File unavailable`
  (empty/missing/unreadable/invalid UTF-8 file). Base task text = `font_size`; header title,
  category, progress use the Android 16/18/11 vs 14 ratios so the terminal font size is the
  reference; geometry scales from 14dp-equivalent.
- **Interactions (native `lua_mouse_hook`):** `conky_mouse(ev)` handles `button_down` /
  `button_up` / `mouse_move` / `mouse_scroll` directly (no bridge, command file, startup or
  shutdown hooks). Only the row list below the fixed header scrolls and **only the mouse
  wheel scrolls it** (no drag-to-scroll), clipped to the row viewport with a transient
  scrollbar when content overflows. Left click on a task checkbox toggles exactly the
  state character (unchecked ↔ checked, custom → checked, preserving existing checked
  casing / dominant casing); left click on category heading **text or its chevron**
  toggles `# >` on that heading line; left click on the refresh icon re-reads; left click
  on the header **title (`todo.md`)** opens the file with `open_command`; every other left
  click (progress, task text/row space, remaining heading row, fallback, or any
  blank/empty widget area) is a no-op. **Right-click on a task checkbox** opens a 5×4
  variant picker with the app's 20 variant states in order (`/ - i ? l` / `> < f c p` /
  `I * k d u` / `w " ! b S`), each showing its state icon and canonical symbol with an
  accent ring on the current state; choosing a variant writes only that state character
  with the same stale-safe single-line edit (choosing the current state is a no-op).
  While open, underlying rows in the picker area are hidden, the optional backdrop uses
  `popup_background`/`popup_background_opacity` (default fully transparent), and an
  outside left click, any right click, or wheel dismisses it without triggering controls
  or scrolling. Right-click anywhere else over the widget opens the file with
  `open_command` (default `"neovide"`); middle-click is ignored. Events over the widget
  are consumed so they do not click through to the desktop/window underneath. No
  long-press editing, reordering, menus, or config screen.
- **File safety and freshness:** the file is re-read periodically (~0.3 s) and reloaded on
  content change; refresh forces a reload. Every write re-reads the file, verifies the cached raw
  line and state/collapse (stale-safe), surgically replaces only that character or the
  heading collapse prefix, and writes the exact bytes back preserving BOM/CRLF/LF/trailing
  spaces. Missing paths/failures render the fallback and never touch other files.

