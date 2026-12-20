# Changelog

All notable changes to todo.md are documented here. Releases follow
[Semantic Versioning](https://semver.org/) with tags `vMAJOR.MINOR.PATCH`.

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
