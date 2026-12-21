# Changelog

All notable changes to todo.md are documented here. Releases follow
[Semantic Versioning](https://semver.org/) with tags `vMAJOR.MINOR.PATCH`.

## [v0.2.1] - 2026-12-21

### Features
- **Decluttered ribbon & file actions:** removed the folder icon (the ribbon keeps content
  toggle, View/Edit toggle and settings); the quick-switch file list now ends with a
  two-column `+ select file` / `+ create file` footer with ripple touch feedback. Both
  system pickers start at internal-storage root instead of Documents, and `+ create file`
  creates a new empty Markdown file (`untitled.md` by default) and opens it as current.
- **New top-bar icons:** Full Markdown mode uses a folded-corner document icon with two text
  lines (second shorter); View mode uses a filled open-book icon; Edit keeps the pencil.
- **Ripple touch feedback:** pressing and holding a task or heading row spreads a light
  ripple from the touch point across the row and keeps it lit until release, matching the
  recent-files list; scrolling/swiping/dragging cancels it.
- **Widget device polish:** per-widget editor chrome follows the app theme while the sample
  preview and swatch palette follow the widget theme; swatches now include background
  colors (Crust, Mantle, Base, Surface 0–2, Overlay 0) beside the 14 accents in an aligned
  7-column grid; transparency checkerboard uses fixed neutral grays.

### Fixes
- Custom group drag keeps moved tasks selected after drop (no-op retains selection; Undo
  clears it).
- Auto-dimming themed scrollbar in rendered and raw editor views: invisible at rest, dim
  while scrolling, full opacity while pressed/dragged, auto-hide after ~500 ms; reserved
  right-edge lane clear of the Todo Edit reorder handle; horizontal right-edge Back swipes
  no longer activate it.
- Multi-select Delete is available only in Todo Edit; Check/Uncheck uses a square-checkbox
  icon; Indent/Outdent use clearer bold-arrow/three-line icons.
- Runtime dialogs, grabber context menus, the file switcher and the per-widget theme picker
  follow the active theme with MANTLE backgrounds and global roundness; grabber menu rows
  carry action icons; file switcher casts the same bottom-only shadow as the ribbon.
- Both **H+** and **+** FABs use the active accent color.
- Each file remembers its last scroll position across file switches and app relaunches in
  both rendered and raw editor modes.
- Default corner roundness is now **8 dp**.
- App Settings no longer contains widget controls; its Widget section is a note pointing to
  each widget's own settings on the home screen.
- Widget category collapse, transparent/custom background, resize, fallback and per-widget
  theme/file behavior verified on device.

### Updating
- v0.2.0 → v0.2.1 needs no preference reset; install over the existing build.

## [v0.2.0] - 2026-12-21

### Features
- Two independent ribbon toggles replace the 3-state mode button: **Todo ↔ Full Markdown**
  content mode and **View ↔ Edit** interaction mode (four combinations, no dropdown/long-press).
- **Full Markdown View** renders the whole visible document continuously in source order with
  no cards/chunks: nested/ordered lists, prose, fenced/indented syntax-highlighted code,
  blockquotes/GitHub alerts/Obsidian callouts with folds, thematic breaks, links, and proper
  GFM tables with header styling, alignment, grid lines and per-cell wrapped text (columns
  respect minimum word widths so words are not split mid-character).
- **Full Markdown Edit** full-file raw Markdown source editor with theme syntax colors
  (headings, list/task markers and state colors, quotes, code fences/tokens, table pipes,
  rules, comments, inline code/links/bold/italic/strike), IME resize, native selection and
  copy/paste, 1.5 s idle / ≤5 s continuous auto-save, flush on leave/pause/Back, full-byte
  precondition conflict banner without clobbering, and a one-session `Edited · Undo` pill.
- **Task/heading gestures:** square/state icon tap opens the 5×4 variant picker; the whole
  task row (text or empty row space) toggles in View, inline-edits in Todo Edit, and
  long-presses into multi-select in Todo mode; Full Markdown View task long-press opens the
  variant picker (no multi-select); heading tap collapses/expands in View, edits title in
  Todo Edit (chevron still collapses), long-press opens H1–H6.
- **Multi-select** with selection ribbon (close, `N selected`, Check/Uncheck, Delete, Indent,
  Outdent): selected square applies a variant to all selected tasks, unselected square
  affects only that task; selected rows highlight; Delete exits with `Deleted · Undo`; group
  drag from any selected handle moves selected task blocks together in original order
  (`a,b,c,d` selecting `b,d` up one → `b,d,a,c`) with `Moved · Undo`.
- Scroll anchoring keeps the same source line visible across all four mode switches and
  between the rendered document and raw editor.
- Back on Android 13+ uses the predictive-back dispatcher so raw-editor, selection and
  inline-edit Back actions work; raw editor also gets syntax colors in all themes.

### Changes
- Removed Card view, smart chunk/card projections, chunk reordering, and the old 3-state
  mode button/long-press dropdown.
- Preferences schema bumped to 2: first launch after updating resets app preferences once
  to defaults (Mocha + lavender, Todo View, empty recents). Markdown files are untouched.

## [v0.1.0] - 2026-12-20

First public release.

### Features
- Offline, framework-only Markdown todo app with lossless surgical editing and Syncthing-friendly
  external change detection/conflict safety.
- Two presentation worlds via one 3-state ribbon mode button:
  - **Todo view / Todo edit** — headings + all 22 markview task states, nested lists, collapse,
    drag/swipe/inline editing, undo pill, FABs.
  - **Card view** — smart todo/content chunk cards for full + extended Markdown (GFM tables,
    blockquotes, GitHub alerts, Obsidian callouts with folds, nested/ordered lists, links,
    code blocks with lightweight syntax highlighting, rules, indented code); press-and-hold
    card reorder; todo items read-only in card mode.
- Catppuccin Mocha default + 22 built-in themes, 14 accent roles, app-icon variants,
  configurable global corner roundness (0–24dp), ribbon/file-selector shadows.
- Home-screen widget (todo-only): color-coded categories, all visible tasks in document order,
  checkbox/heading-text interactions, in-place updates, per-widget file/theme/background.
- Open with for `.md`/`.markdown` files via ACTION_VIEW filters, real path resolution, SAF
  persisted URI permissions and optional **All files access** on Android 11+.
- No network/telemetry; no AndroidX/third-party runtime dependencies; release APK under 500 KB.

### Notes
- Android 8.0+ (API 26+).
- All files access is optional and only needed when a file manager does not grant a usable
  URI permission for Open with.
