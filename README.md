# todo.md

todo.md is an ultra-lightweight Android todo app that reads plain Markdown files. It is fully local: no account, no network, no cloud. Open a `.md` file and your headings and checklists become a fast, themed todo list. Edits write back only the characters that changed, so the rest of your file stays untouched. Keep your files wherever you like and sync them with your own setup, such as Syncthing.

## Showcase

![todo.md Todo view and the 5×4 state picker](art/readme/app/overview.png)

*Todo view with mixed task states, alongside the 5×4 state picker for all 20 variant states.*

### Todo & Card workflows

![Todo and Card workflows](art/readme/app/todo-and-card-workflows.gif)

*Left to right: Card view Markdown content · check all tasks and delete a section · change heading level and move a section · swipe-delete with Undo.*

### Editing, files & widget setup

![Editing, files and widget workflows](art/readme/app/editing-and-widget-workflows.gif)

*Left to right: quick file switcher · inline text editing · drag reorder · widget editor with light theme, color and transparency changes.*

### Home-screen widget

<p align="center"><img src="art/readme/widget/toggle.gif" alt="Home-screen widget toggling tasks in place" width="58%"></p>

*Toggle tasks directly on the widget; progress updates in place without resetting scroll.*

### Themes

![Dark theme families](art/readme/themes/dark-sheet.png)

![Light theme families](art/readme/themes/light-sheet.png)

<p align="center"><img src="art/readme/themes/picker.png" alt="Settings theme picker" width="42%"></p>

*22 built-in dark and light themes with accent swatches and live previews. The demo documents used for these captures live in [`art/demo/`](art/demo/).*

## Repository availability

Source and releases live at **https://github.com/Quicksilver151/todo.md**.

## Installation

Download the latest APK from the
[Releases page](https://github.com/Quicksilver151/todo.md/releases/latest):

| File | Notes |
|---|---|
| `todo.md-v0.1.0-universal.apk` | **Recommended** — works on all Android architectures (arm64-v8a, armeabi-v7a, x86, x86_64) |
| `todo.md-v0.1.0-android-arm64-v8a.apk` | Architecture-tagged build (64-bit ARM) |
| `todo.md-v0.1.0-android-armeabi-v7a.apk` | Architecture-tagged build (32-bit ARM) |
| `todo.md-v0.1.0-android-x86_64.apk` | Architecture-tagged build (x86_64) |
| `todo.md-v0.1.0-android-x86.apk` | Architecture-tagged build (x86) |

- Requires **Android 8.0 or newer** (API 26+).
- Sideload by opening the downloaded APK and allowing installation from your browser/file
  manager, or install over USB:
  ```sh
  adb install -r todo.md-v0.1.0-universal.apk
  ```
- Releases are signed with the project release key; install updates over an existing release
  build normally. Keep the existing app installed when updating.
- **Permissions / privacy:** no internet or network permission; files opened through the
  system picker use persisted SAF permissions. `MANAGE_EXTERNAL_STORAGE` ("All files access")
  is optional and only requested when opening Markdown files from a file manager whose
  temporary URI permission cannot be used; you can decline and pick files via SAF instead.
  `RECEIVE_BOOT_COMPLETED` refreshes the home-screen widget after reboot.
- Verify downloads with `todo.md-v0.1.0-SHA256SUMS.txt` on the release page.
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
  MANTLE color) listing up to 10 recent files with their names and full paths in small text.
  Tap to switch, long-press a non-current entry to forget it. There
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

### Full Markdown & view modes

- One combined 3-state top-bar mode button (persisted): **Todo view** (default; only
  headings/tasks), **Todo edit** (Todo view plus edit handles/FABs/inline editing), and
  **Card view** (all Markdown content grouped by smart chunk detection into todo/content
  chunk cards, rendering full + extended Markdown including nested lists, links, inline
  code, tables, blockquotes, GitHub/Obsidian callouts and code blocks with optional syntax
  highlighting). Tap the button to cycle states; long-press opens a small icon-only dropdown
  anchored below the button to pick one of the three icons directly. Card view and edit mode
  are mutually exclusive.
- Chunking exists for **isolation**: each chunk can be edited/reordered based on what is
  inside it without rewriting or touching the rest of the Markdown file — todo edits and
  card moves only change exact chunk source lines, while surrounding Markdown content stays
  byte-for-byte intact.
- Chunks are rendered as **cards** in All view. Headings are special: every heading always
  belongs to a todo chunk/card (grouping with immediately following tasks across blank
  lines, or staying its own card before intervening prose/content); consecutive non-todo
  blocks coalesce into one content card. Content cards expand/collapse as view-only UI
  state and never rewrite the file.
- In Card view, **press and hold any card** to move that whole chunk byte-safely; todo
  items/headings are read-only there (no toggle/state picker/collapse/edit/menus/swipe/
  item drag/FABs), and ordinary Markdown content lines inside content cards are read-only in
  v1. All todo interactions, heading/task reordering, edits and deletes happen in **Todo
  view/Todo edit**, which is also the only state that hides all non-todo Markdown content.
- The home-screen widget is complete and stays todo-only (it shows only todo items/
  headings/categories and ignores all full-Markdown content chunks/cards/callouts/code).

### Editing

- **View mode:** tap anywhere on a task row to toggle empty ↔ checked (rounded-square
  checkbox icons); hold a task row to slide up a compact dark bottom-sheet state picker
  (never taller than half the screen) showing the 20 variant states in a perfect 5×4 grid:
  a circular-badges row, a positive/negative pair block (Pro/Con and Up/Down) on the
  right with the positive item on the right of each pair, and a miscellaneous group with
  the regular bookmark next to the check-bookmark at the bottom-right corner.
  Unchecked/checked are omitted because tapping the task toggles
  them; tiles show only their single symbol character (`/`, `?`, `!`, …) with no
  descriptions; tap a heading to expand/collapse it; hold heading/bullet rows for their
  context menu.
- **Edit mode:** adds a `≡` drag handle on heading/task rows (and card handles in All view;
  content-card Markdown lines are read-only), swipe-left to delete headings/tasks, checkbox
  tap to toggle, in-place text editing (tap task text or a heading title — no popup dialog;
  the list resizes above the on-screen keyboard, and closing it or starting any other
  touch/gesture/move/collapse/menu action finishes editing and removes the cursor/keyboard),
  hold a heading for the vertical H1–H6
  level picker, hold a handle for its context menu,
  and floating **H+** and **+** buttons side by side bottom-right (**H+** left of **+**),
  with extra bottom scroll padding in edit mode so the last rows and drag handles scroll
  above the buttons. **+** appends an empty task at the bottom of the
  list and immediately opens the inline editor/keyboard; **H+** appends an empty H1 heading
  (the highest level) at the bottom and immediately opens the inline editor/keyboard; hold
  **H+** to pick a heading level from a bottom sheet and add that level from the start.
- Drag a handle to reorder whole subtrees with a drop-position indicator and edge
  auto-scroll whose speed ramps up the closer/past the viewport edge you drag; indentation
  follows the new siblings. Tasks/bullets have full placement
  freedom — drop them before/after any heading, task, bullet, prose, or code row (including
  between headings under any parent), or nest under another list item. Dragging a row and
  leaving it back in its original place is a valid no-op drop — the original slot is
  indicated and releasing there changes nothing. Grabbing a heading
  handle keeps all items and rows visible in place, collapsing only the dragged heading's
  own descendant child headings/content so only the grabbed heading floats without
  reshuffling the list (its child subtree still moves with it) — headings can
  move before/after any heading across parents or onto any higher-level heading
  (including ancestor headings, even several levels up like H3 onto H1) to append as its
  child subsection; heading placement snaps to the nearest valid heading boundary gap
  (above a heading or at the end of a section's last content row — e.g. the gap above H2a
  puts H3 right under H1) so dragging slowly up/down moves monotonically without jumping
  between distant spots, and lines never appear between a heading and its items — and
  heading moves/deletes cascade through nested
  subheadings, with delete confirmation counting nested tasks too.
- Swipe-left to delete a block or subtree: a red backing with a trash icon is revealed
  behind the row as it slides, with a short-lived **Deleted · Undo** pill that restores the
  original bytes. Reorders/moves show a **Moved · Undo** pill instead. Menu deletes ask for
  confirmation when children are involved.
- Collapsing a heading animates its items sliding up into the heading (~180ms) while the
  rows below close smoothly, and uncollapsing plays the reverse animation (items slide out
  from under the heading while following rows move back down). Grabbing a heading to drag
  collapses its child section with the same animation and releasing/cancelling expands it
  back smoothly. The file's collapse flag is still written immediately.
- Context menus for tasks/bullets/headings (hold the handle): set state, edit text (inline),
  add task/heading below, change heading level, move up/down, indent/outdent,
  expand/collapse, delete. Holding a heading itself opens a compact bottom-sheet vertical
  list of H1–H6 heading styles; tapping one applies that level.
- Tapping the checkbox preserves whether the file used `x` or `X`; checking a fresh task
  follows the document's dominant casing (default `x`).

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
- Widget editor (Settings → Widget and the Android widget configuration hook screen):
  choose theme color or **any custom color** (color swatches, colored RGB channel controls
  and `#RRGGBB` hex) and continuously adjust **transparency from 0–100%** with a **sample
  widget preview** (header/category/task rows over the chosen background), no outline/border.
  The hook-screen preview uses the selected widget theme. The built-in
  `APPWIDGET_CONFIGURE` hook (`WidgetConfigActivity`, reconfigurable) lets each widget
  independently select its own file (Follow current app file or any recent-file entry by
  name + path), its own theme (Follow app theme or any of the 22 built-in themes), and its
  own background color/opacity; Settings → Widget edits the global default background for
  widgets without a per-widget override. Picking a per-widget theme also adopts that
  theme's background color (preserving opacity) unless you have customized the background.
  Every widget refreshes immediately.
- **Corner roundness setting** in Settings (0–24dp slider, default 0 = square) adjusts all
  rounded-edge rectangles in the app — cards, popups/dropdowns, buttons, sheets/tiles,
  previews and controls — live and persistently.
- Edge-to-edge themed chrome, including a full-width mantle header ribbon in landscape
  (with shadow onto content).
- Default look: **Catppuccin Mocha with a lavender accent**. All themes recolor the document,
  icons, dialogs, system bars, and widget consistently; settings persist across launches.

### Home-screen widget

- Resizable card (minimum **2×1 cells**) with a sample todo-list preview in the Android
  widget browser, **no outline/border**, a theme or **any custom `#RRGGBB` color**
  background, and continuous **0–100% transparency**; configure it from Settings → Widget
  or the built-in Android widget settings hook screen (`WidgetConfigActivity`). Text and
  state icons always resolve through the active theme/accent.
- Shows all **visible** tasks in exact document order — checked and unchecked (and custom
  states) — with no filtering, reordering, or item cap, and respects headings already
  collapsed (`# >`) in the app/file. Tasks are grouped under large color-coded heading
  categories (18sp bold vs 14sp task text; H1 red, H2 peach, H3 yellow, H4 green, H5
  sapphire, H6 mauve); tapping a category's heading **text** toggles that heading's `# >`
  collapse flag in the Markdown file (stale-safe single-line edit) so app and widget share
  the same collapse state, while the chevron/empty row space and other blank areas open the
  app. Each widget can independently show a different file (Follow current app file or any
  recent entry), use its own theme (Follow app theme or any built-in theme), and have its
  own background color/opacity (falling back to the Settings default), selected in the
  widget settings hook screen; widgets no longer share one background.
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
