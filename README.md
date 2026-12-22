# todo.md

todo.md is an ultra-lightweight Android todo app that reads plain Markdown files. It is fully local: no account, no network, no cloud. Open a `.md` file and your headings and checklists become a fast, themed todo list. Edits write back only the characters that changed, so the rest of your file stays untouched. Keep your files wherever you like and sync them with your own setup, such as Syncthing.

## Showcase

### Editing, files & settings workflows

![Editing and file workflows](art/readme/app/editing-and-files-workflows.gif)

*Check items and multi-select a variant, delete items and categories with Undo, switch/forget files, and reorder headings with their content.*

### Markdown, widget editor & moves

![Markdown and widget editor workflows](art/readme/app/markdown-and-widget-workflows.gif)

*Move selected tasks and clumped multi-selections, edit headings and tasks, browse Settings, edit a Markdown table and paragraph, and configure a widget's theme, background color and transparency.*

### Home-screen widget

<p align="center"><img src="art/readme/widget/usage.gif" alt="Home-screen widget checking tasks and expanding a collapsed heading" width="58%"></p>

*Check tasks directly on the widget and tap a collapsed category heading to expand it.*

### Themes

![Dark theme families](art/readme/themes/dark-sheet.png)

![Light theme families](art/readme/themes/light-sheet.png)

*22 built-in dark and light themes with accent swatches and live previews. The demo documents used for these captures live in [`art/demo/`](art/demo/).*

## Repository availability

Source and releases live at **https://github.com/Quicksilver151/todo.md**.

## Installation

Download the latest APK from the
[Releases page](https://github.com/Quicksilver151/todo.md/releases/latest):

| File | Notes |
|---|---|
| `todo.md-v0.2.1-universal.apk` | **Recommended** — works on all Android architectures (arm64-v8a, armeabi-v7a, x86, x86_64) |
| `todo.md-v0.2.1-android-arm64-v8a.apk` | Architecture-tagged build (64-bit ARM) |
| `todo.md-v0.2.1-android-armeabi-v7a.apk` | Architecture-tagged build (32-bit ARM) |
| `todo.md-v0.2.1-android-x86_64.apk` | Architecture-tagged build (x86_64) |
| `todo.md-v0.2.1-android-x86.apk` | Architecture-tagged build (x86) |

- Requires **Android 8.0 or newer** (API 26+).
- Sideload by opening the downloaded APK and allowing installation from your browser/file
  manager, or install over USB:
  ```sh
  adb install -r todo.md-v0.2.1-universal.apk
  ```
- Releases are signed with the project release key; install updates over an existing release
  build normally. Keep the existing app installed when updating.
- **Permissions / privacy:** no internet or network permission; files opened through the
  system picker use persisted SAF permissions. `MANAGE_EXTERNAL_STORAGE` ("All files access")
  is optional and only requested when opening Markdown files from a file manager whose
  temporary URI permission cannot be used; you can decline and pick files via SAF instead.
  `RECEIVE_BOOT_COMPLETED` refreshes the home-screen widget after reboot.
- Verify downloads with `todo.md-v0.2.1-SHA256SUMS.txt` on the release page.
- License: [Apache License 2.0](LICENSE). See [CHANGELOG.md](CHANGELOG.md).

## Build and run

The toolchain is pinned in a Nix flake devShell. With Nix (flakes enabled):

```sh
nix develop
```

This provides JDK 21, Gradle, `adb`, and Android SDK 36 (platform, build-tools,
platform-tools) — no Android Studio required. From the repository root:

```sh
./gradlew test             # JVM tests for :core and :app
./gradlew assembleDebug    # build app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease  # minified, shrunk release build (signed if release env vars set)
scripts/release-build.sh   # sign, build universal + ABI APKs, verify, checksums in dist/

# On a phone with USB debugging (or after `adb connect <ip>:<port>` for wireless):
scripts/dev-deploy.sh      # quick debug deploy: build, adb install -r, launch on the phone
scripts/device-smoke.sh    # deploy + adb smoke check; saves screenshot/logcat to build/device-qa/
scripts/dev-stop.sh        # stop lingering host Gradle/Kotlin compile daemons
```

Both scripts accept `-s <serial>` (or `ANDROID_SERIAL`), `--no-build`, and `--help`;
`device-smoke.sh` also accepts `--no-deploy` and `--no-launch`. See
[PLAN.md](PLAN.md) §10 for the device testing flow.

## Features

### Files and sync

- Opens a Markdown file through Android's system document picker (SAF) and keeps read/write
  access across launches. No storage permissions.
- **Open with:** appears in Android's “Open with” chooser for `.md`/`.markdown` files from
  file managers (MIME types plus path-pattern fallback for mislabelled providers); opening
  a file resolves its real filesystem path, adds/switches it as the current recent file,
  and loads it in the current mode (cold start or already-open `onNewIntent`). On Android
  11+ the app may ask for **All files access** (`MANAGE_EXTERNAL_STORAGE`) when a file
  manager does not pass a usable URI permission; SAF file picking remains available.
- The top-left title shows the open file's name (or `select file` before anything is open)
  and doubles as the file switcher: tap it to open the picker when there is no history, or
  to open a full-width square quick-switch rectangle expanding down from the ribbon (same
  MANTLE color) listing up to 10 recent files with their names and full paths in small text,
  ending with a two-column footer: `+ select file` opens the system picker at internal-storage
  root (not the Documents folder), and `+ create file` opens the system create-document
  picker at root with the suggested name `untitled.md`, creating and opening a new empty
  Markdown file. Tap a file to switch, long-press a non-current entry to forget it. The
  ribbon has no folder icon; it keeps the content, View/Edit and settings buttons, and there
  is no separate history/clock icon.
- Detects external changes while the app is open (on resume and by a lightweight 1-second
  metadata poll) and reloads automatically.
- Before every write, re-reads the file and verifies nothing changed underneath; if
  Syncthing (or anything else) modified the file, the app refreshes instead of clobbering it.
- Writes only the complete text rebuilt from preserved lines, so CRLF/LF, BOM, trailing
  newline, odd spacing, and untouched lines survive every edit.

### Markdown rendering

- ATX headings H1–H6 with a collapse chevron and sized, colored bold titles (red H1,
  peach H2, …) — no H1–H6 badges or level text.
- `# > heading` marks a collapsed section: everything until the next heading of the same or
  higher level is hidden. Toggling collapse changes only that heading line.
- Nested/indented unordered and ordered lists at multiple levels with indent guides,
  continuation lines, muted prose, inline bold/italic/strike/code and links, monospace code
  blocks (with lightweight built-in syntax highlighting for common languages when it fits
  the app-size budget), blockquotes, thematic breaks, GFM pipe tables, and GitHub alerts
  plus all Obsidian callout types (themed callout cards, with `+`/`-` fold markers).
- Task checkboxes in all 22 states from `markview.nvim` (` `, `x`/`X`, `/`, `>`, `<`, `-`,
  `?`, `!`, `*`, `"`, `l`, `b`, `i`, `S`, `I`, `p`, `c`, `f`, `k`, `w`, `u`, `d`) with
  vector icons converted from the reference app's Material Icons font glyphs: rounded-square
  Todo/Done checkboxes, timer, gray circle-minus Cancelled, `!`, circled `?`, paper plane,
  briefcase Business, bookmark, flame Fire/Urgent, star, info, compass Location, thumbs
  up/down, key, zigzag Up/Down stocks lines, birthday cake, and quote/saved/idea.
- Checked and cancelled tasks are dimmed and struck through; other custom states keep
  readable text and their state icon.
- Inline formatting in titles and task text: bold, italic, strikethrough, inline code, links,
  and backslash escapes. Raw Markdown is always what gets edited.
- Tasks and headings inside fenced code blocks or HTML comments are ignored and never
  modified.

### Full Markdown, raw editor & modes

- Two independent top-bar toggles (persisted): the **content toggle** switches **Todo** ↔
  **Full Markdown** (checklist ↔ folded-page document icon), and the **View/Edit toggle**
  switches **View** ↔ **Edit** (filled open-book ↔ pencil). There is no mode dropdown or
  long-press menu; all
  four combinations work, and switching mode/editor keeps the same source line anchored.
- **Todo view/edit** shows only headings and tasks/continuations (plus task continuation
  lines), hiding all other Markdown content. **Full Markdown view** renders the whole
  visible document continuously in exact source order with no cards or card containers:
  nested/ordered lists, prose, fenced/indented code with lightweight syntax highlighting,
  blockquotes and GitHub/Obsidian callouts with `+`/`-` folds, thematic breaks, links, and
  **GFM tables** with a distinct header, column alignment, grid separators, per-cell wrapped
  text and row height matching the tallest cell. `# > heading` collapsed sections hide
  their cascading content in both views; HTML comments stay hidden.
- **Full Markdown Edit** is a full-file monospace raw Markdown source editor with syntax
  colors (headings, list/task markers, task state colors, quotes, fences and code tokens,
  table pipes, rules, comments, inline code/links/bold/italic/strike), theme colors, IME
  resize, and native selection/cut/copy/paste. Edits preserve BOM and untouched line
  endings; inserted newlines use the dominant terminator and final-newline state stays
  lossless.
- Both the rendered document and the raw editor have a slim **auto-dimming themed
  scrollbar**: invisible at rest, dim while scrolling, and fully visible while the
  scrollbar itself is pressed/held/dragged; it fades back out about half a second after
  scrolling stops. Press or drag in
  the right-edge lane to scrub the whole document (a horizontal right-edge Back swipe is
  ignored by the scrollbar). Each file remembers its last scroll position (rendered view or
  raw editor) when you switch files or leave the app, and restores it when you open that
  file again. In Todo Edit the `≡` reorder grabber and
  its hit area sit immediately left of the scrollbar lane, so the scrollbar never gets in
  the way of row reordering.
- Raw-editor **auto-save** writes 1.5 s after the last edit and at most every 5 s during
  continuous typing, and flushes on leaving Edit/Content/Files/Settings/pause/Back. Every
  save re-reads the file and compares full bytes first; if the file changed externally it
  aborts, keeps the draft, stops auto-save and shows a conflict banner without ever
  clobbering the file. Back in the raw editor saves and returns to Full Markdown view.
  Leaving with changes shows a single-session **Edited · Undo** pill that restores the exact
  pre-session bytes (subject to the same stale-file check); no changes means no write/pill.
- **Touch feedback:** pressing and holding any task or heading row in Todo View, Todo Edit
  or Full Markdown View spreads a light ripple from the touch point across the full row and
  keeps it lit until release (then fades out), just like holding a recent file; scrolling,
  swiping or dragging cancels it.
- **Full Markdown View interactions:** tap a task row to toggle its state; tap the
  square/state icon (or long-press a task row) to open the 5×4 state picker (no multi-select
  here); tap a heading to collapse/expand it; long-press a heading for H1–H6. There are no
  handles, swipe-delete, inline edits or FABs in Full Markdown View; edit content in Full
  Markdown Edit.
- The home-screen widget stays todo-only (it shows only todo items/headings/categories and
  ignores full-Markdown content/callouts/code).
- **Updating from v0.2.0:** install over the existing v0.2.0 build; preferences and recent
  files are preserved (preferences schema 2 unchanged). Your Markdown files are never
  touched.
- **Updating from v0.1.0:** the preferences schema changed (schema 2), so the first v0.2.x
  launch resets app preferences once to defaults (Mocha + lavender, Todo View, empty recent
  list); your Markdown files are never touched.

### Editing & task gestures

- **State picker:** containing 20 variant states in a compact 5×4 bottom sheet (never taller
  than half the screen): a circular-badges row, a positive/negative pair block (Pro/Con and
  Up/Down) on the right with the positive item on the right of each pair, and a
  miscellaneous group with the regular bookmark next to the check-bookmark at the
  bottom-right corner. Unchecked/checked are omitted because tapping a task row toggles
  them; tiles show only their single symbol character (`/`, `?`, `!`, …) with no
  descriptions. Tapping a square/state icon always opens this picker and never toggles or
  edits.
- **Todo View:** tap a task row (text or empty row space) to toggle unchecked/checked
  (checked → space, custom state → checked; existing `x`/`X` casing is preserved and fresh
  checks follow the document's dominant casing); long-press a task row to enter multi-select;
  tap a heading to collapse/expand (title or chevron); long-press a heading for the vertical
  H1–H6 picker.
- **Todo Edit:** adds a `≡` drag handle on heading/task rows, swipe-left delete,
  in-place text editing, context menus and FABs. Tap a task row to edit its text inline
  (no popup dialog; the list resizes above the on-screen keyboard; closing it or starting
  any other touch/gesture/move/collapse/menu action finishes editing). Tap a heading title
  to edit it inline; tap the chevron to collapse/expand; long-press a heading for H1–H6.
  Hold a handle for its themed ribbon-colored context menu with an icon on every row
  (set state, edit text, add task/heading below, change heading level, move up/down,
  indent/outdent, expand/collapse, red delete icon). All popups, menus and confirmations
  (including file-forget, delete/conflict dialogs and the widget-configuration theme picker)
  follow the active theme and accent with `MANTLE` backgrounds; the file switcher casts
  the same soft shadow below its lower edge as the ribbon. Floating **H+** and
  **+** buttons sit side by side bottom-right (**H+** left of **+**) in the same active
  accent color, with extra bottom
  scroll padding so rows/handles scroll above them. **+** appends an empty task and opens
  the inline editor/keyboard; **H+** appends an empty H1 heading and opens the inline
  editor; hold **H+** to pick a level and add it from the start.
- **Multi-select (Todo View and Todo Edit):** long-press any task row to select it and swap
  the ribbon for selection controls: close/exit, `N selected`, Check/Uncheck (a square
  checkbox icon — check-in-square when it will check all, empty-square when it will uncheck;
  smart toggle: all selected checked → uncheck all, else check all with dominant casing),
  Indent and Outdent (bold arrow + three-line indent icons), plus Delete **only in Todo Edit** (hidden in Todo View). Tapping a task row
  (including its empty row space) adds/removes selection;
  headings cannot be selected. Tapping a selected task's square opens the variant picker
  and applies the chosen variant to all selected tasks; tapping an unselected task's square
  applies only to that task without changing the selection. Edit-mode Delete removes selected
  subtrees with a `Deleted · Undo` pill and exits selection; Indent/Outdent update the
  selected task blocks atomically. In Todo Edit, dragging the handle of any selected task
  moves the whole selection as one contiguous block in original document order (with
  `Moved · Undo`, no-op snapping back when unchanged) and keeps the moved tasks selected
  afterward so the group can be moved or acted on again; Undo clears the selection.
  Swipe-delete is disabled while selecting. Back/close, mode/content/file switches,
  external reloads or leaving the screen clear the selection.
- Drag a handle to reorder whole subtrees with a drop-position indicator and edge
  auto-scroll whose speed ramps up the closer/past the viewport edge you drag; indentation
  follows the new siblings. Tasks/bullets have full placement freedom — drop them
  before/after any heading, task, bullet, prose, or code row, or nest under another list
  item. Leaving a dragged row back in its original place is a no-op drop. Grabbing a
  heading handle collapses only that heading's own descendant rows while it floats (its
  subtree still moves with it); headings can move before/after any heading across parents
  or nest under a higher-level heading, snapping to the nearest valid heading boundary gap.
  Heading moves/deletes cascade through nested subheadings, with delete confirmation
  counting nested tasks too.
- Swipe-left to delete a heading/task block or subtree: a red backing with a trash icon is
  revealed behind the row as it slides, with a short-lived **Deleted · Undo** pill that
  restores the original bytes. Reorders/moves show a **Moved · Undo** pill instead. Menu
  deletes ask for confirmation when children are involved.
- Collapsing a heading animates its items sliding up into the heading (~180ms) while the
  rows below close smoothly, and uncollapsing plays the reverse animation; grabbing a
  heading to drag collapses its child section with the same animation. The file's collapse
  flag is still written immediately.
- Tapping a task row to toggle preserves whether the file used `x` or `X`; checking a fresh
  task follows the document's dominant casing (default `x`).

### Themes and settings

- Settings screen (gear icon) with live preview and instant application. Themes are shown
  as individual large rectangular thumbnails (no card containers) stretched to fill their
  column slot under standalone family-name labels between rows, each family's thumbnails
  filling one dark→light row with variant labels underneath (Catppuccin row has 4: Mocha →
  Macchiato → Frappé → Latte; two-variant families have 2 across); selected thumbnail gets
  an accent outline. Each theme thumbnail previews `Aa` + an unchecked box over a 3×2 grid
  of accent color squares + a checked box, laid out across the wider space.
- Built-in themes: Catppuccin Mocha (default), Macchiato, Frappé, Latte; Nord and Nord
  Light; Gruvbox Dark and Light; Material Dark and Light; GitHub Dark and Light; Tokyo
  Night and Tokyo Night Day; One Dark and One Light; Rosé Pine and Rosé Pine Dawn; Ayu
  Dark; Dracula; Solarized Dark and Light (9 light themes included).
- Main accent color picker sits **above the themes section**: 14 swatches from the active
  theme's accent palette, plus reset to the theme default. The accent drives the title,
  top-bar icons, H+ button, dialog buttons, highlights, and widget refresh icon.
- App icon picker: twelve built-in launcher icon variants by themselves in a 4-column grid
  (two dark columns on the left, two light columns on the right) with compact icon previews
  using the original launcher glyph proportions and the selected icon tightly outlined on
  the same bounds/shape —
  the default old-app `todo.md` mark (lavender M with green check on a dark tile) plus
  check, star, question, in-progress and important tiles built from the same reference
  Material glyphs, each with both dark Mocha and light Latte tile variants. Switch from
  Settings while the app stays open (launcher aliases go through a no-display trampoline so
  the task isn't closed); the choice persists and leaves document data untouched.
- Widget editor (per-widget, accessed from the widget on the home screen via the Android
  widget configuration hook screen): choose theme color or **any custom color** (color
  swatches, colored RGB channel controls and `#RRGGBB` hex) and continuously adjust
  **transparency from 0–100%** with a **sample widget preview** (header/category/task rows
  over the chosen background), no outline/border. Only the preview content and the swatch
  palette use the selected widget theme; the other editor chrome (text, buttons, hex and
  slider controls) always follows the app theme. Swatches include the widget theme's accent
  colors plus its background/neutral colors (Crust, Mantle, Base, Surface 0–2, Overlay 0)
  in an aligned 7-column grid. The transparency checkerboard uses fixed neutral gray cells
  independent of the app or widget theme. The built-in
  `APPWIDGET_CONFIGURE` hook (`WidgetConfigActivity`, reconfigurable)
  lets each widget independently select its own file (Follow current app file or any
  recent-file entry by name + path), its own theme (Follow app theme or any of the 22
  built-in themes), and its own background color/opacity. Picking a per-widget theme also
  adopts that theme's background color (preserving opacity) unless you have customized the
  background. Every widget refreshes immediately. App Settings has no widget controls; it
  shows a note pointing you to the widget's own settings on the home screen.
- **Corner roundness setting** in Settings (0–24dp slider, default 8dp) adjusts all
  rounded-edge rectangles in the app — cards, popups/dropdowns, buttons, sheets/tiles,
  previews and controls — live and persistently.
- Edge-to-edge themed chrome, including a full-width mantle header ribbon in landscape
  (with shadow onto content).
- Default look: **Catppuccin Mocha with a lavender accent and 8dp corner roundness**. All themes recolor the document,
  icons, dialogs, system bars, and widget consistently; settings persist across launches.

### Home-screen widget

- Resizable card (minimum **2×1 cells**) with a sample todo-list preview in the Android
  widget browser, **no outline/border**, a theme or **any custom `#RRGGBB` color**
  background, and continuous **0–100% transparency**; configure each widget from its own
  settings on the home screen (built-in Android widget settings hook screen
  `WidgetConfigActivity`). Text and state icons always resolve through the active
  theme/accent.
- Shows all **visible** tasks in exact document order — checked and unchecked (and custom
  states) — with no filtering, reordering, or item cap, and respects headings already
  collapsed (`# >`) in the app/file. Tasks are grouped under large color-coded heading
  categories (18sp bold vs 14sp task text; H1 red, H2 peach, H3 yellow, H4 green, H5
  sapphire, H6 mauve); tapping a category's heading **text** toggles that heading's `# >`
  collapse flag in the Markdown file (stale-safe single-line edit) so app and widget share
  the same collapse state, while the chevron/empty row space and other blank areas open the
  app. Each widget can independently show a different file (Follow current app file or any
  recent entry), use its own theme (Follow app theme or any built-in theme), and have its
  own background color/opacity (falling back to the app fallback default), selected in the
  widget settings hook screen; widgets do not share one background.
  The item list (header row + categories + tasks) is **scrollable** inside the widget
  (framework `ListView` collection widget; no background polling/alarms/network); checkbox,
  category, refresh and progress updates go through `notifyAppWidgetViewDataChanged` only
  so the list and scroll position don't disappear/re-inflate on One UI.
- Tap only a task checkbox to check/uncheck it directly; the change writes only that state
  character with the same stale-file safety check. Tap the refresh button to re-read; every
  other tap besides the category collapse header (task row/text, title, progress, fallback,
  card area) opens the app.
- Refresh button, plus automatic refresh every 30 minutes (the Android system minimum),
  after in-app edits/file switches/background settings, and on widget interactions. No
  alarms, services, or background polling.
- Clear fallback states when no file is chosen, the file is unavailable, or the document
  has no tasks at all.

### Desktop Conky widget (`conky-widget/`)

An optional, self-contained Conky companion for Linux desktops lives in
[`conky-widget/`](conky-widget/). It mirrors the home-screen widget as a sticky, transparent
**text-only** top-right overlay (no background fill/card), sized to your terminal font
(default **32 characters wide**, Hack Nerd Font 11 from kitty): the same
fixed header/progress/refresh row, a scrollable task list below it, collapsible
color-coded categories, the 22 state icons, and click-to-toggle / heading-collapse writes to the same
Markdown file. Left-clicking a heading's chevron or text collapses it; right-clicking a
task checkbox opens a 5×4 variant picker (20 states, optional background variable default
transparent); scrolling is wheel-only. Left-clicking the header title (or right-clicking
elsewhere) opens the file in Neovide by default (`open_command = "neovide"`, overridable). It is pure Lua/Cairo inside **Conky ≥ 1.23.0**
(X11 with XInput2/libXi for native mouse events), uses only variables at the top of
`todo.conf` — no settings screen, no themes, no helper process, no Android/Java dependency,
no network. See [`conky-widget/README.md`](conky-widget/README.md) for variables and usage.

### Lightweight by design

- Release APK target under 500 KB: no AndroidX, no Compose, no Material Components, no
  database, no third-party runtime libraries.
- Custom-drawn document view renders only visible rows; typical files parse in under a
  millisecond.
- Zero network permissions, zero telemetry, zero background services. Everything works in
  airplane mode.

## AI disclosure

This project uses the [0RWX](https://0rwx.com/) framework, extended with separate human/AI
permission groups.

| Actor | Permissions | Role |
| --- | --- | --- |
| Human (owner) | `r-x` | directs, reviews, and runs the work; no hand-written code |
| AI (group) | `rwx` | drafts code and docs, runs builds and tests under direction |
| **Label** | **`r-x:rwx`** | `AI:X` in single-axis 0RWX terms |

Bits: `r` read/inspect, `w` write/modify, `x` execute/run/build, `-` denied.
Order is `human:ai`; `rx:rwx` is accepted shorthand.

The label describes the dominant contribution mode, not every file. Changes where the split
differs should carry their own label. The human `w` bit is currently unset because no code or
docs have been hand-written; if that changes, the label becomes `rwx:rwx`.

For AI, `x` covers repository-local builds, tests, and agentic tool use. It does not cover
installing and using the app on the owner's phone, or the owner's Syncthing setup; those are
human-run.
