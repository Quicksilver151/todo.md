# todo.md desktop widget (Conky)

A self-contained Linux desktop companion for todo.md. It mirrors the Android
home-screen widget as a sticky, transparent **text-only** overlay (no background card):
the same header/progress/refresh row, every task in document order, collapsible color-coded
categories, all 22 state icons, and stale-safe click edits to the same Markdown file.
Right-clicking anywhere on the widget opens the file in Neovide by default.

Everything lives in this folder. It does not use the Android app, `:core`, a JVM, themes,
a settings screen, helper processes, or the network.

```
todo.conf          variables to edit + Conky window setup
widget.lua         Cairo renderer, native mouse hook, scrolling, hit-testing, state/actions
parser.lua         widget-only Markdown snapshot parser (pure Lua)
edits.lua          stale-safe single-line toggle / collapse edits
icons.lua          Cairo paths copied from the Android state/chevron/refresh drawables
tests/             headless parser/edit checks run through Conky's embedded Lua
```

## Requirements

- **Conky ≥ 1.23.0** with Lua + Cairo and X11 **XInput2 (`libXi`)** support (tested with
  Conky 1.25.5). Native `lua_mouse_hook` button/motion/scroll events require the XInput2
  path introduced in 1.23.0; older builds (including 1.22.x) do not reliably deliver mouse
  buttons to Lua on owned windows.
- An X11 compositor for real transparency (e.g. picom, already running on the reference
  desktop).

Check your build with `conky -v` (`Xinput` + `Mouse events`) and
`ldd "$(readlink -f "$(which conky)")" | grep -i libXi`.

## Run

Set `todo_file` at the top of `todo.conf` (default `~/todo.md`), then:

```sh
conky -c /path/to/conky-widget/todo.conf &
```

The widget uses the same desktop-window setup as the other Conky configs: an override
window with `undecorated,below,sticky,skip_taskbar,skip_pager`, no border, and
`own_window_color = "#0000"` (fully transparent window background; Conky ≥ 1.23 enables ARGB
automatically), so only the Cairo-drawn text/icons show on the desktop across workspaces.
No background/card is painted. It defaults to the primary screen's top-right corner. Only
one widget instance is supported.

## Variables (top of `todo.conf`)

| Variable | Default | Meaning |
|---|---|---|
| `todo_file` | `"~/todo.md"` | Markdown file to show; `~/` expands to `$HOME`. |
| `open_command` | `"neovide"` | Command for right-clicks anywhere on the widget; the file path is appended and run in the background. Empty means no-op. Example: `"kitty nvim"` for terminal Neovim. |
| `font_family` | `"Hack Nerd Font"` | Font for text and icon scale (the terminal's font). |
| `font_size` | `11` | Base task text size in points, matching kitty's font size. Title/category/progress use the Android 16/18/11 vs 14 ratios. |
| `width_chars` | `32` | Widget width in characters of the configured font. |
| `height_chars` | `16` | Widget height in text rows; content scrolls inside. |
| `position` | `"top_right"` | Any Conky alignment: `top_left`, `top_middle`, `top_right`, `middle_*`, `bottom_*`. |
| `gap_x`, `gap_y` | `20` | Screen-edge margins in pixels. |
| `popup_background` | `"#181825"` | Optional variant-picker panel fill (`Catppuccin Mocha Mantle`). |
| `popup_background_opacity` | `0` | Picker panel opacity `0` (default, no panel) to `100` (solid). |
| `foreground` | `"#cdd6f4"` | Task text (`Catppuccin Mocha Text`). |
| `muted` | `"#a6adc8"` | Subtitle/fallback text (`Catppuccin Mocha Subtext 0`). |
| `dim` | `"#9399b2"` | Checked/cancelled strike text and unchecked/cancelled icons (`Overlay 2`). |
| `accent` | `"#b4befe"` | Title and refresh icon (`Catppuccin Mocha Lavender`). |
| `red` | `"#f38ba8"` | H1, thumbs-down/down states (`Catppuccin Mocha Red`). |
| `orange` | `"#fab387"` | H2 and question/important/flag states (`Catppuccin Mocha Peach`). |
| `yellow` | `"#f9e2af"` | H3 and star/idea/key states (`Catppuccin Mocha Yellow`). |
| `green` | `"#a6e3a1"` | H4 and checked/saved/location/pro/thumbs-up/up states (`Catppuccin Mocha Green`). |
| `teal` | `"#94e2d5"` | In-progress state (`Catppuccin Mocha Teal`). |
| `blue` | `"#89b4fa"` | Forwarded/scheduled/info states (`Catppuccin Mocha Blue`). |
| `light_blue` | `"#74c7ec"` | H5 (`Catppuccin Mocha Sapphire`). |
| `purple` | `"#cba6f7"` | H6 and quote/bookmark states (`Catppuccin Mocha Mauve`). |
| `pink` | `"#f5c2e7"` | Birthday-cake/win state (`Catppuccin Mocha Pink`). |

Only these colors are exposed; there is no theme picker or settings UI and no background
card/fill. Change a value to recolor everything that references it.

## Behavior

- **Header:** `todo.md` in `accent` bold, `file · completed/total` in `muted` (truncated with
  `…`), refresh icon in `accent`. The header stays fixed at the top and never scrolls.
- **Rows:** all tasks in exact document order, including checked/custom states and nested
  list items, with no filtering/reordering/cap. Headings with at least one task become
  category rows; headings with no tasks are omitted. Collapsed headings (`# >`) hide their
  nested content exactly like the Android widget. Progress counts every task in the file,
  including hidden tasks. H1–H6 use the same accent colors as Android; all 22 state icons
  and colors match; checked/cancelled text is dimmed and struck through.
- **Fallbacks:** `All clear` when the document has no tasks; `File unavailable` when the
  file is empty/unreadable/invalid UTF-8; the header drops progress when unavailable.
- **Scrolling:** **only the mouse wheel** scrolls the row list below the fixed header
  (click-drag no longer scrolls); rows are clipped to their viewport and a thin scrollbar
  appears while scrolling when content overflows.
- **Clicks (native `lua_mouse_hook`):** left click on a checkbox cell toggles the task state
  (unchecked ↔ checked; a custom state becomes checked; checked casing follows the
  document's dominant `x`/`X`); left click on category **heading text or its chevron**
  toggles `# >` on that heading line; left click on the refresh icon re-reads; left click
  on the header **title (`todo.md`)** opens the file with `open_command`. Every other
  **left** click (progress, task text, row space, remaining heading row, fallback,
  blank/empty area) is a no-op.
- **Variant picker:** **right-click a task checkbox** to open a 5×4 grid of the 20 app
  variants (`/ - i ? l` / `> < f c p` / `I * k d u` / `w " ! b S`) with icons and canonical
  symbols; the current state is ringed in `accent`. Clicking a variant writes only that
  state character (choosing the current state is a no-op); underlying rows in the grid area
  are hidden. The panel has no background by default (`popup_background_opacity = 0`); set
  `popup_background`/`popup_background_opacity` for a rounded panel. Outside left-click,
  any right-click, or wheel dismisses the picker without triggering underlying controls or
  scrolling.
- **Right-click elsewhere / middle:** right-click anywhere other than a closed-picker task
  checkbox opens the file with `open_command` (default `"neovide"`); middle-click is
  ignored. Events over the widget are consumed and do not click through. There is no
  editor or settings menu.
- **Freshness:** the file is re-read periodically and immediately after edits, so external
  changes appear automatically; refresh forces a re-read.
- **Safe writes:** every toggle/collapse re-reads the file, verifies the cached raw line and
  state/collapse value (stale-safe), changes only the state character or the heading
  collapse prefix on that line, and writes back preserving BOM, CRLF/LF endings, trailing
  spaces, and every other byte.

## Tests

With a display available (the test config asks Conky only for embedded Lua):

```sh
DISPLAY=:0 tests/run-tests.sh
```

It runs parser/edit checks against fixtures and prints `PASS: N checks, 0 failures`.
