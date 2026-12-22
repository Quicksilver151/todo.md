-- todo.md desktop Conky widget: pure Lua + Cairo drawing/state, isolated from the Android
-- app. Requires Conky >= 1.23.0 on X11 with XInput2/libXi for native lua_mouse_hook
-- button/scroll events; uses the backend-agnostic conky_surface() Cairo API.

pcall(require, "cairo")

-- ============================================================================
-- Configuration (loaded from the variables at the top of todo.conf)
-- ============================================================================

local DEFAULTS = {
  todo_file = "~/todo.md",
  open_command = "neovide",
  font_family = "Hack Nerd Font",
  font_size = 11,
  width_chars = 32,
  height_chars = 16,
  popup_background = "#181825",
  popup_background_opacity = 0,
  foreground = "#cdd6f4",
  muted = "#a6adc8",
  dim = "#9399b2",
  accent = "#b4befe",
  red = "#f38ba8",
  orange = "#fab387",
  yellow = "#f9e2af",
  green = "#a6e3a1",
  teal = "#94e2d5",
  blue = "#89b4fa",
  light_blue = "#74c7ec",
  purple = "#cba6f7",
  pink = "#f5c2e7",
}

local COLOR_KEYS = {
  "popup_background", "foreground", "muted", "dim", "accent",
  "red", "orange", "yellow", "green", "teal", "blue", "light_blue", "purple", "pink",
}

local function dirname(path)
  local dir = path and path:match("^(.*)/[^/]*$")
  if dir == nil or dir == "" then return "." end
  return dir
end

local function absolute_config_path(path)
  if path == nil or path == "" then return "todo.conf" end
  if path:sub(1, 1) == "/" then return path end
  local pwd = os.getenv("PWD") or "."
  return pwd .. "/" .. path
end

local CONFIG_PATH = absolute_config_path(conky_config)
local WIDGET_DIR = dirname(CONFIG_PATH)

local function load_config_file()
  local env = setmetatable({ conky = { config = {}, text = "" } }, { __index = _G })
  local chunk = loadfile(CONFIG_PATH, "t", env)
  if chunk then pcall(chunk) end
  return env
end

local function is_hex_color(value)
  return type(value) == "string" and value:match("^#%x%x%x%x%x%x$") ~= nil
end

local function coerce_config(env)
  local cfg = {}
  cfg.todo_file = type(env.todo_file) == "string" and env.todo_file or DEFAULTS.todo_file
  cfg.open_command = type(env.open_command) == "string" and env.open_command
    or DEFAULTS.open_command
  cfg.font_family = type(env.font_family) == "string" and env.font_family ~= ""
    and env.font_family or DEFAULTS.font_family
  cfg.font_size = tonumber(env.font_size) or DEFAULTS.font_size
  if cfg.font_size < 4 then cfg.font_size = DEFAULTS.font_size end
  cfg.width_chars = math.floor(tonumber(env.width_chars) or DEFAULTS.width_chars)
  if cfg.width_chars < 8 then cfg.width_chars = DEFAULTS.width_chars end
  cfg.height_chars = math.floor(tonumber(env.height_chars) or DEFAULTS.height_chars)
  if cfg.height_chars < 3 then cfg.height_chars = DEFAULTS.height_chars end
  local popup_opacity = tonumber(env.popup_background_opacity)
    or DEFAULTS.popup_background_opacity
  if popup_opacity < 0 then popup_opacity = 0 elseif popup_opacity > 100 then popup_opacity = 100 end
  cfg.popup_background_opacity = popup_opacity
  for _, key in ipairs(COLOR_KEYS) do
    local value = env[key]
    if is_hex_color(value) then cfg[key] = value:lower() else cfg[key] = DEFAULTS[key] end
  end
  return cfg
end

local CFG = coerce_config(load_config_file())

local function parse_rgb(hex)
  return {
    r = tonumber(hex:sub(2, 3), 16) / 255,
    g = tonumber(hex:sub(4, 5), 16) / 255,
    b = tonumber(hex:sub(6, 7), 16) / 255,
  }
end

local COLORS = {}
for _, key in ipairs(COLOR_KEYS) do COLORS[key] = parse_rgb(CFG[key]) end

local function expand_home(path)
  if path == "~" then return os.getenv("HOME") or path end
  if path:sub(1, 2) == "~/" then return (os.getenv("HOME") or "~") .. path:sub(2) end
  return path
end

local function basename(path)
  if path == nil or path == "" then return "" end
  local p = path:gsub("/+$", "")
  return p:match("([^/]+)$") or ""
end

-- ============================================================================
-- Geometry / fonts (Android sp and dp proportions; task text = font_size points)
-- ============================================================================

local PX_PER_PT = 96 / 72
local BASE_TASK_FONT_PX = CFG.font_size * PX_PER_PT
local SCALE = BASE_TASK_FONT_PX / 14 -- pixels per Android dp-equivalent

local function dp(value) return value * SCALE end

local M = {
  task_px = BASE_TASK_FONT_PX,
  title_px = 16 * SCALE,
  category_px = 18 * SCALE,
  progress_px = 11 * SCALE,
  fallback_px = 14 * SCALE,
  list_pad = dp(8),
  header_h = dp(34),
  category_h = dp(32),
  task_h = dp(36),
  fallback_h = dp(34),
  header_content_h = dp(32),
  refresh_hit = dp(32),
  refresh_icon = dp(20),
  category_chevron_box = dp(20),
  category_chevron_icon = dp(16),
  category_text_offset = dp(24),
  task_check_hit = dp(36),
  task_icon = dp(24),
  task_icon_inset = dp(6),
  task_text_offset = dp(40),
  wheel_step = dp(48),
}

-- ============================================================================
-- Parser / edits / icons (self-contained files in this folder)
-- ============================================================================

local Parser = dofile(WIDGET_DIR .. "/parser.lua")
package.loaded["parser"] = Parser
local Edits = dofile(WIDGET_DIR .. "/edits.lua")
local ICON_DATA = dofile(WIDGET_DIR .. "/icons.lua")

-- ============================================================================
-- Text helpers
-- ============================================================================

local function trim_ws(s)
  s = s:gsub("^[ \t\r\n\v\f]+", "")
  return (s:gsub("[ \t\r\n\v\f]+$", ""))
end

local function utf8_char_len(b)
  if b < 0x80 then return 1 end
  if b < 0xE0 then return 2 end
  if b < 0xF0 then return 3 end
  return 4
end

local function split_chars(s)
  local chars = {}
  local i, n = 1, #s
  while i <= n do
    local len = utf8_char_len(s:byte(i))
    chars[#chars + 1] = s:sub(i, i + len - 1)
    i = i + len
  end
  return chars
end

local function cairo_ready()
  return type(cairo_create) == "function" and type(conky_surface) == "function"
end

local function set_font(cr, size_px, bold)
  cairo_select_font_face(cr, CFG.font_family, 0, bold and 1 or 0)
  cairo_set_font_size(cr, size_px)
end

local function text_width(cr, text)
  local ext = cairo_text_extents_t:create()
  cairo_text_extents(cr, text, ext)
  local w = ext.x_advance
  cairo_text_extents_t:destroy(ext)
  return w
end

local function font_extents(cr)
  local fe = cairo_font_extents_t:create()
  cairo_font_extents(cr, fe)
  local m = { ascent = fe.ascent, descent = fe.descent, height = fe.height }
  cairo_font_extents_t:destroy(fe)
  return m
end

local function ellipsize(cr, text, max_width)
  if max_width <= 0 then return "", 0 end
  local full_w = text_width(cr, text)
  if full_w <= max_width then return text, full_w end
  local ellipsis = "\226\128\166" -- U+2026 …
  local ell_w = text_width(cr, ellipsis)
  if ell_w > max_width then return "", 0 end
  local chars = split_chars(text)
  local lo, hi = 0, #chars
  while lo < hi do
    local mid = math.floor((lo + hi + 1) / 2)
    local candidate = table.concat(chars, "", 1, mid) .. ellipsis
    if text_width(cr, candidate) <= max_width then lo = mid else hi = mid - 1 end
  end
  local out = table.concat(chars, "", 1, lo) .. ellipsis
  return out, text_width(cr, out)
end

local function set_color(cr, color, alpha)
  cairo_set_source_rgba(cr, color.r, color.g, color.b, alpha or 1)
end

local function draw_line_text(cr, text, x, center_y, color, alpha)
  local fm = font_extents(cr)
  local baseline = center_y + (fm.ascent - fm.descent) / 2
  set_color(cr, color, alpha or 1)
  cairo_move_to(cr, x, baseline)
  cairo_show_text(cr, text)
  return baseline, fm
end

-- ============================================================================
-- Icons: parse the copied Android vector path data into cached Cairo operations
-- ============================================================================

local ICON_OPS = {}

local function parse_icon_ops(d)
  local i, n = 1, #d
  local ops = {}

  local function skip_sep()
    while i <= n do
      local c = d:sub(i, i)
      if c == " " or c == "," or c == "\n" or c == "\t" or c == "\r" then i = i + 1 else break end
    end
  end

  local function read_num()
    skip_sep()
    if i > n then return nil end
    local start = i
    local c = d:sub(i, i)
    if c == "+" or c == "-" then i = i + 1 end
    local has_digit = false
    while i <= n and d:sub(i, i):match("%d") do i = i + 1; has_digit = true end
    if i <= n and d:sub(i, i) == "." then
      i = i + 1
      while i <= n and d:sub(i, i):match("%d") do i = i + 1; has_digit = true end
    end
    if not has_digit then i = start; return nil end
    if i <= n and (d:sub(i, i) == "e" or d:sub(i, i) == "E") then
      local save = i
      i = i + 1
      if i <= n and (d:sub(i, i) == "+" or d:sub(i, i) == "-") then i = i + 1 end
      local exp_digit = false
      while i <= n and d:sub(i, i):match("%d") do i = i + 1; exp_digit = true end
      if not exp_digit then i = save end
    end
    return tonumber(d:sub(start, i - 1))
  end

  local cmd
  local cx, cy = 0, 0
  local sx, sy = 0, 0
  local last_cmd = nil
  local last_cx, last_cy = 0, 0 -- last cubic second control
  local last_qx, last_qy = 0, 0 -- last quadratic control

  local function is_cubic_last()
    return last_cmd == "C" or last_cmd == "c" or last_cmd == "S" or last_cmd == "s"
  end
  local function is_quad_last()
    return last_cmd == "Q" or last_cmd == "q" or last_cmd == "T" or last_cmd == "t"
  end

  while true do
    skip_sep()
    if i > n then break end
    local c = d:sub(i, i)
    if c:match("[A-Za-z]") then
      cmd = c
      i = i + 1
    elseif cmd == nil then
      break
    end

    if cmd == "Z" or cmd == "z" then
      ops[#ops + 1] = { "Z" }
      cx, cy = sx, sy
      last_cmd = cmd
      cmd = nil
    elseif cmd == "M" or cmd == "m" then
      local x, y = read_num(), read_num()
      if x == nil or y == nil then break end
      if cmd == "m" then x, y = cx + x, cy + y end
      ops[#ops + 1] = { "M", x, y }
      cx, cy = x, y
      sx, sy = x, y
      last_cmd = cmd
      cmd = (cmd == "M") and "L" or "l"
    elseif cmd == "L" or cmd == "l" then
      local x, y = read_num(), read_num()
      if x == nil or y == nil then break end
      if cmd == "l" then x, y = cx + x, cy + y end
      ops[#ops + 1] = { "L", x, y }
      cx, cy = x, y
      last_cmd = cmd
    elseif cmd == "H" or cmd == "h" then
      local x = read_num()
      if x == nil then break end
      if cmd == "h" then x = cx + x end
      ops[#ops + 1] = { "L", x, cy }
      cx = x
      last_cmd = cmd
    elseif cmd == "V" or cmd == "v" then
      local y = read_num()
      if y == nil then break end
      if cmd == "v" then y = cy + y end
      ops[#ops + 1] = { "L", cx, y }
      cy = y
      last_cmd = cmd
    elseif cmd == "C" or cmd == "c" then
      local x1, y1, x2, y2, x, y = read_num(), read_num(), read_num(), read_num(), read_num(), read_num()
      if x1 == nil or x2 == nil or x == nil then break end
      if cmd == "c" then
        x1, y1, x2, y2, x, y = cx + x1, cy + y1, cx + x2, cy + y2, cx + x, cy + y
      end
      ops[#ops + 1] = { "C", x1, y1, x2, y2, x, y }
      last_cx, last_cy = x2, y2
      cx, cy = x, y
      last_cmd = cmd
    elseif cmd == "S" or cmd == "s" then
      local x2, y2, x, y = read_num(), read_num(), read_num(), read_num()
      if x2 == nil or x == nil then break end
      local x1, y1
      if is_cubic_last() then x1, y1 = 2 * cx - last_cx, 2 * cy - last_cy else x1, y1 = cx, cy end
      if cmd == "s" then x2, y2, x, y = cx + x2, cy + y2, cx + x, cy + y end
      ops[#ops + 1] = { "C", x1, y1, x2, y2, x, y }
      last_cx, last_cy = x2, y2
      cx, cy = x, y
      last_cmd = cmd
    elseif cmd == "Q" or cmd == "q" then
      local qx, qy, x, y = read_num(), read_num(), read_num(), read_num()
      if qx == nil or x == nil then break end
      if cmd == "q" then qx, qy, x, y = cx + qx, cy + qy, cx + x, cy + y end
      local c1x, c1y = cx + (2 / 3) * (qx - cx), cy + (2 / 3) * (qy - cy)
      local c2x, c2y = x + (2 / 3) * (qx - x), y + (2 / 3) * (qy - y)
      ops[#ops + 1] = { "C", c1x, c1y, c2x, c2y, x, y }
      last_qx, last_qy = qx, qy
      cx, cy = x, y
      last_cmd = cmd
    elseif cmd == "T" or cmd == "t" then
      local x, y = read_num(), read_num()
      if x == nil or y == nil then break end
      if cmd == "t" then x, y = cx + x, cy + y end
      local qx, qy
      if is_quad_last() then qx, qy = 2 * cx - last_qx, 2 * cy - last_qy else qx, qy = cx, cy end
      local c1x, c1y = cx + (2 / 3) * (qx - cx), cy + (2 / 3) * (qy - cy)
      local c2x, c2y = x + (2 / 3) * (qx - x), y + (2 / 3) * (qy - y)
      ops[#ops + 1] = { "C", c1x, c1y, c2x, c2y, x, y }
      last_qx, last_qy = qx, qy
      cx, cy = x, y
      last_cmd = cmd
    else
      break
    end
  end
  return ops
end

local function get_icon_ops(name)
  local ops = ICON_OPS[name]
  if ops == nil then
    local data = ICON_DATA[name]
    if data == nil then return nil end
    ops = parse_icon_ops(data)
    ICON_OPS[name] = ops
  end
  return ops
end

local function draw_icon(cr, name, x, y, size, color, alpha)
  local ops = get_icon_ops(name)
  if not ops then return end
  cairo_save(cr)
  cairo_new_path(cr)
  cairo_translate(cr, x, y)
  cairo_scale(cr, size / 24, size / 24)
  set_color(cr, color, alpha or 1)
  for i = 1, #ops do
    local op = ops[i]
    local kind = op[1]
    if kind == "M" then cairo_move_to(cr, op[2], op[3])
    elseif kind == "L" then cairo_line_to(cr, op[2], op[3])
    elseif kind == "C" then cairo_curve_to(cr, op[2], op[3], op[4], op[5], op[6], op[7])
    elseif kind == "Z" then cairo_close_path(cr) end
  end
  cairo_fill(cr)
  cairo_restore(cr)
end

local function rounded_rect_path(cr, x, y, w, h, r)
  local max_r = math.min(w, h) / 2
  if r > max_r then r = max_r end
  local pi = math.pi
  cairo_new_path(cr)
  cairo_arc(cr, x + w - r, y + r, r, -pi / 2, 0)
  cairo_arc(cr, x + w - r, y + h - r, r, 0, pi / 2)
  cairo_arc(cr, x + r, y + h - r, r, pi / 2, pi)
  cairo_arc(cr, x + r, y + r, r, pi, 3 * pi / 2)
  cairo_close_path(cr)
end

-- ============================================================================
-- State styles / headings (same mapping as the Android widget)
-- ============================================================================

local STATE_STYLE = {
  [" "] = { icon = "unchecked", color = "dim", strike = false },
  ["x"] = { icon = "checked", color = "green", strike = true },
  ["X"] = { icon = "checked", color = "green", strike = true },
  ["/"] = { icon = "in_progress", color = "teal", strike = false },
  [">"] = { icon = "forwarded", color = "blue", strike = false },
  ["<"] = { icon = "scheduled", color = "blue", strike = false },
  ["-"] = { icon = "cancelled", color = "dim", strike = true },
  ["?"] = { icon = "question", color = "orange", strike = false },
  ["!"] = { icon = "important", color = "orange", strike = false },
  ["*"] = { icon = "star", color = "yellow", strike = false },
  ['"'] = { icon = "quote", color = "purple", strike = false },
  ["l"] = { icon = "location", color = "green", strike = false },
  ["b"] = { icon = "bookmark", color = "purple", strike = false },
  ["i"] = { icon = "info", color = "blue", strike = false },
  ["S"] = { icon = "saved", color = "green", strike = false },
  ["I"] = { icon = "idea", color = "yellow", strike = false },
  ["p"] = { icon = "thumbs_up", color = "green", strike = false },
  ["c"] = { icon = "thumbs_down", color = "red", strike = false },
  ["f"] = { icon = "flag", color = "orange", strike = false },
  ["k"] = { icon = "key", color = "yellow", strike = false },
  ["w"] = { icon = "win", color = "pink", strike = false },
  ["u"] = { icon = "up", color = "green", strike = false },
  ["d"] = { icon = "down", color = "red", strike = false },
}

local HEADING_COLOR = { "red", "orange", "yellow", "green", "light_blue", "purple" }

-- The Android app's 20 variant states (UNCHECKED/CHECKED are omitted; left click toggles).
local PICKER_STATES = {
  "/", "-", "i", "?", "l",
  ">", "<", "f", "c", "p",
  "I", "*", "k", "d", "u",
  "w", '"', "!", "b", "S",
}
local PICKER_COLS, PICKER_ROWS = 5, 4

local function row_height(row)
  if row.kind == "category" then return M.category_h end
  if row.kind == "fallback" then return M.fallback_h end
  return M.task_h
end

-- ============================================================================
-- Document state
-- ============================================================================

local state = {
  path = expand_home(CFG.todo_file),
  file_name = "",
  raw = nil,
  snapshot = nil,
  rows = {},
  header_subtitle = "",
  scroll = 0,
  last_scroll_time = 0,
  tick = 0,
  win_w = 0,
  win_h = 0,
  hits = { check = {}, category = {}, refresh = nil, title = nil },
  popup = nil,
}

local function reload_state()
  state.popup = nil
  state.path = expand_home(CFG.todo_file)
  state.file_name = basename(state.path)
  state.snapshot = nil
  if state.path == "" then
    state.raw = nil
    state.rows = { { kind = "fallback", message = "File unavailable" } }
    state.header_subtitle = ""
    return
  end
  local data = Edits.read_file(state.path)
  state.raw = data
  if data == nil or not Parser.valid_utf8(data) then
    state.rows = { { kind = "fallback", message = "File unavailable" } }
    state.header_subtitle = state.file_name
    return
  end
  local snap = Parser.parse_snapshot(data)
  if snap == nil then
    state.rows = { { kind = "fallback", message = "File unavailable" } }
    state.header_subtitle = state.file_name
    return
  end
  state.snapshot = snap
  if snap.has_tasks then state.rows = snap.rows
  else state.rows = { { kind = "fallback", message = "All clear" } } end
  local subtitle = snap.progress_text
  if state.file_name ~= "" then subtitle = state.file_name .. " \194\183 " .. subtitle end
  state.header_subtitle = subtitle
end

local function inner_metrics(w, h)
  local pad = M.list_pad
  local x0, y0 = pad, pad
  local x1, y1 = w - pad, h - pad
  if x1 < x0 then x1 = x0 end
  if y1 < y0 then y1 = y0 end
  return { x0 = x0, y0 = y0, x1 = x1, y1 = y1, w = x1 - x0, h = y1 - y0 }
end

local function rows_viewport(inner)
  local y0 = inner.y0 + M.header_h
  if y0 > inner.y1 then y0 = inner.y1 end
  return { x0 = inner.x0, y0 = y0, x1 = inner.x1, y1 = inner.y1, w = inner.w, h = inner.y1 - y0 }
end

local function popup_layout(win_w, win_h)
  local inner = inner_metrics(win_w, win_h)
  local view = rows_viewport(inner)
  if inner.w <= 0 or view.h <= 0 then return nil end
  local pad = dp(6)
  local gap = dp(3)
  local cell_w = math.floor((inner.w - 2 * pad - gap * (PICKER_COLS - 1)) / PICKER_COLS)
  local cell_h = math.floor((view.h - 2 * pad - gap * (PICKER_ROWS - 1)) / PICKER_ROWS)
  if cell_w > dp(54) then cell_w = math.floor(dp(54)) end
  if cell_h > dp(56) then cell_h = math.floor(dp(56)) end
  if cell_w < dp(14) or cell_h < dp(14) then return nil end
  local grid_w = cell_w * PICKER_COLS + gap * (PICKER_COLS - 1)
  local grid_h = cell_h * PICKER_ROWS + gap * (PICKER_ROWS - 1)
  local total_w = grid_w + 2 * pad
  local total_h = grid_h + 2 * pad
  local x0 = inner.x0 + (inner.w - total_w) / 2
  local y0 = view.y0 + math.max(0, (view.h - total_h) / 2)
  local cells = {}
  for i = 1, #PICKER_STATES do
    local col = (i - 1) % PICKER_COLS
    local row = math.floor((i - 1) / PICKER_COLS)
    local cx = x0 + pad + col * (cell_w + gap)
    local cy = y0 + pad + row * (cell_h + gap)
    cells[#cells + 1] = {
      char = PICKER_STATES[i],
      x1 = cx, y1 = cy, x2 = cx + cell_w, y2 = cy + cell_h,
    }
  end
  return {
    rect = { x1 = x0, y1 = y0, x2 = x0 + total_w, y2 = y0 + total_h },
    cells = cells, cell_w = cell_w, cell_h = cell_h,
  }
end

local function content_height()
  local h = 0
  for i = 1, #state.rows do h = h + row_height(state.rows[i]) end
  return h
end

local function clamp_scroll()
  if state.win_w <= 0 or state.win_h <= 0 then return end
  local inner = inner_metrics(state.win_w, state.win_h)
  local view = rows_viewport(inner)
  local max_scroll = content_height() - view.h
  if max_scroll < 0 then max_scroll = 0 end
  if state.scroll > max_scroll then state.scroll = max_scroll end
  if state.scroll < 0 then state.scroll = 0 end
end

local function check_external()
  if state.path == "" then return end
  local data = Edits.read_file(state.path)
  if data ~= state.raw then
    reload_state()
    clamp_scroll()
  end
end

-- ============================================================================
-- Actions
-- ============================================================================

local function shell_quote(s)
  return "'" .. tostring(s):gsub("'", "'\\''") .. "'"
end

local function open_file()
  if CFG.open_command == "" or state.path == "" then return end
  local cmd = CFG.open_command .. " " .. shell_quote(state.path)
    .. " </dev/null >/dev/null 2>&1 &"
  os.execute(cmd)
end

local function toggle_task(task)
  local data = Edits.read_file(state.path)
  if data then
    local new_data = Edits.apply_toggle(data, task)
    if new_data then Edits.write_file(state.path, new_data) end
  end
  reload_state()
  clamp_scroll()
end

local function toggle_category(category)
  local data = Edits.read_file(state.path)
  if data then
    local new_data = Edits.apply_collapse(data, category)
    if new_data then Edits.write_file(state.path, new_data) end
  end
  reload_state()
  clamp_scroll()
end

local function point_in(rect, x, y)
  return x >= rect.x1 and x <= rect.x2 and y >= rect.y1 and y <= rect.y2
end

local function handle_click(x, y)
  if state.win_w <= 0 or state.win_h <= 0 then return end
  local inner = inner_metrics(state.win_w, state.win_h)
  if x < inner.x0 or x > inner.x1 or y < inner.y0 or y > inner.y1 then return end
  local hits = state.hits
  if hits.refresh and point_in(hits.refresh, x, y) then
    reload_state()
    clamp_scroll()
    return
  end
  if hits.title and point_in(hits.title, x, y) then
    open_file()
    return
  end
  local view = rows_viewport(inner)
  if y >= view.y0 and y <= view.y1 then
    for i = 1, #hits.check do
      if point_in(hits.check[i], x, y) then
        toggle_task(hits.check[i].target)
        return
      end
    end
    for i = 1, #hits.category do
      if point_in(hits.category[i], x, y) then
        toggle_category(hits.category[i].target)
        return
      end
    end
  end
end

local function scroll_by(delta)
  state.scroll = state.scroll + delta
  clamp_scroll()
  state.last_scroll_time = os.time()
end

local function choose_state(task, new_state)
  if task.state ~= new_state then
    local data = Edits.read_file(state.path)
    if data then
      local new_data = Edits.apply_set_state(data, task, new_state)
      if new_data then Edits.write_file(state.path, new_data) end
    end
  end
  reload_state()
  clamp_scroll()
end

local function checkbox_at(x, y)
  if state.win_w <= 0 or state.win_h <= 0 then return nil end
  local inner = inner_metrics(state.win_w, state.win_h)
  if x < inner.x0 or x > inner.x1 or y < inner.y0 or y > inner.y1 then return nil end
  local view = rows_viewport(inner)
  if y < view.y0 or y > view.y1 then return nil end
  for i = 1, #state.hits.check do
    if point_in(state.hits.check[i], x, y) then return state.hits.check[i].target end
  end
  return nil
end

local function open_popup(task)
  if popup_layout(state.win_w, state.win_h) then
    state.popup = { task = task }
  end
end

local function handle_popup_click(x, y)
  local pop = state.popup
  if not pop then return end
  state.popup = nil
  local lay = popup_layout(state.win_w, state.win_h)
  if not lay then return end
  for i = 1, #lay.cells do
    local cell = lay.cells[i]
    if point_in(cell, x, y) then
      choose_state(pop.task, cell.char)
      return
    end
  end
end

-- ============================================================================
-- Native Conky mouse hook (X11/XInput2; Conky >= 1.23.0)
-- ============================================================================

function conky_mouse(ev)
  if type(ev) ~= "table" then return false end
  local etype = ev.type
  local x = tonumber(ev.x) or 0
  local y = tonumber(ev.y) or 0

  if etype == "button_down" then
    if ev.button == "right" then
      if state.popup then
        state.popup = nil
      else
        local task = checkbox_at(x, y)
        if task then open_popup(task) else open_file() end
      end
    end
    return true
  elseif etype == "button_up" then
    if ev.button == "left" then
      if state.popup then
        handle_popup_click(x, y)
      else
        handle_click(x, y)
      end
    end
    return true
  elseif etype == "mouse_scroll" then
    if state.popup then
      state.popup = nil
      return true
    end
    if ev.direction == "up" then
      scroll_by(-M.wheel_step)
    elseif ev.direction == "down" then
      scroll_by(M.wheel_step)
    end
    return true
  elseif etype == "mouse_move" or etype == "mouse_leave" or etype == "mouse_enter" then
    return true
  end
  return false
end

-- ============================================================================
-- Drawing
-- ============================================================================

local function draw_header(cr, row_y, row_h, inner)
  local hits = state.hits
  local content_h = M.header_content_h
  local center_y = row_y + content_h / 2
  local title = "todo.md"

  set_font(cr, M.title_px, true)
  local title_w = text_width(cr, title)
  draw_line_text(cr, title, inner.x0, center_y, COLORS.accent, 1)
  hits.title = {
    x1 = inner.x0, y1 = row_y, x2 = inner.x0 + title_w, y2 = row_y + content_h,
  }

  local btn = M.refresh_hit
  local bx = inner.x1 - btn
  local by = row_y + (content_h - btn) / 2
  hits.refresh = { x1 = bx, y1 = by, x2 = bx + btn, y2 = by + btn }

  local icon_size = M.refresh_icon
  draw_icon(cr, "refresh", bx + (btn - icon_size) / 2, by + (btn - icon_size) / 2,
    icon_size, COLORS.accent, 1)

  set_font(cr, M.progress_px, false)
  local px = inner.x0 + title_w + dp(8)
  local max_w = bx - dp(4) - px
  local subtitle, sw = ellipsize(cr, state.header_subtitle, max_w)
  if sw > 0 then draw_line_text(cr, subtitle, px, center_y, COLORS.muted, 1) end
end

local function draw_category(cr, row, row_y, row_h, inner)
  local level = math.max(1, math.min(6, row.level))
  local color = COLORS[HEADING_COLOR[level]]
  local content_top = row_y + dp(8)
  local content_h = row_h - dp(8) - dp(3)
  if content_h < 0 then content_h = 0 end
  local center_y = content_top + content_h / 2

  local box = M.category_chevron_box
  local icon_size = M.category_chevron_icon
  local box_y = content_top + (content_h - box) / 2
  local icon_x = inner.x0 + (box - icon_size) / 2
  local icon_y = box_y + (box - icon_size) / 2
  draw_icon(cr, row.collapsed and "chevron_right" or "chevron_down", icon_x, icon_y,
    icon_size, color, 1)

  set_font(cr, M.category_px, true)
  local text_x = inner.x0 + M.category_text_offset
  local shown, sw = ellipsize(cr, row.title, inner.x1 - text_x)
  draw_line_text(cr, shown, text_x, center_y, color, 1)
  state.hits.category[#state.hits.category + 1] = {
    x1 = inner.x0, y1 = content_top, x2 = text_x + sw, y2 = content_top + content_h,
    target = row,
  }
end

local function draw_task(cr, row, row_y, row_h, inner)
  local style = STATE_STYLE[row.state]
  if not style then style = STATE_STYLE[" "] end
  local color = COLORS[style.color]
  local icon_size = M.task_icon
  local icon_x = inner.x0 + M.task_icon_inset
  local icon_y = row_y + (row_h - icon_size) / 2
  draw_icon(cr, style.icon, icon_x, icon_y, icon_size, color, 1)

  state.hits.check[#state.hits.check + 1] = {
    x1 = inner.x0, y1 = row_y, x2 = inner.x0 + M.task_check_hit, y2 = row_y + row_h,
    target = row,
  }

  local text_x = inner.x0 + M.task_text_offset
  local text = row.text
  if trim_ws(text) == "" then text = "(empty task)" end
  set_font(cr, M.task_px, false)
  local shown, sw = ellipsize(cr, text, inner.x1 - text_x)
  local text_color = style.strike and COLORS.dim or COLORS.foreground
  local baseline, fm = draw_line_text(cr, shown, text_x, row_y + row_h / 2, text_color, 1)
  if style.strike and sw > 0 then
    local y = baseline - fm.ascent * 0.32
    set_color(cr, text_color, 1)
    cairo_set_line_width(cr, math.max(1, dp(1.2)))
    cairo_move_to(cr, text_x, y)
    cairo_line_to(cr, text_x + sw, y)
    cairo_stroke(cr)
  end
end

local function draw_fallback(cr, row, row_y, row_h, inner)
  set_font(cr, M.fallback_px, false)
  local shown, sw = ellipsize(cr, row.message, inner.x1 - inner.x0)
  if sw > 0 then
    draw_line_text(cr, shown, inner.x0, row_y + row_h / 2, COLORS.muted, 1)
  end
end

local function draw_popup(cr, lay, task)
  local rect = lay.rect
  if CFG.popup_background_opacity > 0 then
    local w = rect.x2 - rect.x1
    local h = rect.y2 - rect.y1
    rounded_rect_path(cr, rect.x1, rect.y1, w, h, dp(8))
    set_color(cr, COLORS.popup_background, CFG.popup_background_opacity / 100)
    cairo_fill(cr)
  end
  local label_h = M.progress_px + dp(2)
  local icon_size = math.min(dp(26), lay.cell_w - dp(4), lay.cell_h - label_h)
  if icon_size < dp(8) then icon_size = dp(8) end
  for i = 1, #lay.cells do
    local cell = lay.cells[i]
    local style = STATE_STYLE[cell.char]
    local selected = task.state == cell.char
    local center_x = (cell.x1 + cell.x2) / 2
    local top = cell.y1 + math.max(0, (lay.cell_h - icon_size - label_h) / 2)
    local icon_x = center_x - icon_size / 2
    if selected then
      local ring = icon_size + dp(4)
      rounded_rect_path(cr, center_x - ring / 2, top - dp(2), ring, ring, dp(4))
      set_color(cr, COLORS.accent, 1)
      cairo_set_line_width(cr, math.max(1, dp(1.5)))
      cairo_stroke(cr)
    end
    draw_icon(cr, style.icon, icon_x, top, icon_size, COLORS[style.color], 1)
    set_font(cr, M.progress_px, true)
    local sym = cell.char
    local sw = text_width(cr, sym)
    draw_line_text(cr, sym, center_x - sw / 2, top + icon_size + label_h / 2,
      selected and COLORS.accent or COLORS.muted, 1)
  end
end

local function draw_scrollbar(cr, inner, max_scroll)
  if max_scroll <= 0 then return end
  local view = rows_viewport(inner)
  if view.h <= 0 then return end
  local now = os.time()
  if now - state.last_scroll_time > 1 then return end
  local total = content_height()
  local track_h = view.h
  local thumb_h = math.max(dp(18), track_h * (track_h / total))
  if thumb_h > track_h then thumb_h = track_h end
  local ratio = state.scroll / max_scroll
  local thumb_y = view.y0 + ratio * (track_h - thumb_h)
  local thumb_w = math.max(2, dp(3))
  local thumb_x = inner.x1 - thumb_w
  rounded_rect_path(cr, thumb_x, thumb_y, thumb_w, thumb_h, thumb_w / 2)
  set_color(cr, COLORS.dim, 0.85)
  cairo_fill(cr)
end

local function draw_widget(win)
  local w, h = win.width, win.height
  local surface = conky_surface()
  if not surface then return end
  local cr = cairo_create(surface)

  -- fresh transparent frame
  cairo_set_operator(cr, 0) -- CAIRO_OPERATOR_CLEAR
  cairo_paint(cr)
  cairo_set_operator(cr, 2) -- CAIRO_OPERATOR_OVER

  local inner = inner_metrics(w, h)
  local scroll = state.scroll
  state.hits = { check = {}, category = {}, refresh = nil, title = nil }

  local view = rows_viewport(inner)
  if inner.w > 0 and inner.h > 0 then
    local header_h = math.min(M.header_h, inner.h)
    if header_h > 0 then
      cairo_save(cr)
      cairo_rectangle(cr, inner.x0, inner.y0, inner.w, header_h)
      cairo_clip(cr)
      draw_header(cr, inner.y0, M.header_h, inner)
      cairo_restore(cr)
    end

    local popup = state.popup and popup_layout(w, h) or nil
    if state.popup and not popup then state.popup = nil end
    if view.h > 0 then
      cairo_save(cr)
      cairo_rectangle(cr, view.x0, view.y0, view.w, view.h)
      cairo_clip(cr)
      local content_y = 0
      for i = 1, #state.rows do
        local row = state.rows[i]
        local rh = row_height(row)
        local y = view.y0 + content_y - scroll
        local hidden = popup ~= nil and y < popup.rect.y2 and y + rh > popup.rect.y1
        if not hidden and y + rh >= view.y0 and y <= view.y1 then
          if row.kind == "category" then
            draw_category(cr, row, y, rh, inner)
          elseif row.kind == "fallback" then
            draw_fallback(cr, row, y, rh, inner)
          else
            draw_task(cr, row, y, rh, inner)
          end
        end
        content_y = content_y + rh
      end
      cairo_restore(cr)
    end
  end

  local max_scroll = content_height() - view.h
  if max_scroll < 0 then max_scroll = 0 end
  local popup = state.popup and popup_layout(w, h) or nil
  if popup then
    draw_popup(cr, popup, state.popup.task)
  else
    draw_scrollbar(cr, inner, max_scroll)
  end

  cairo_destroy(cr)
end

-- ============================================================================
-- Conky hooks
-- ============================================================================

function conky_placeholder()
  local lines = {}
  local line = string.rep(" ", CFG.width_chars)
  for i = 1, CFG.height_chars do lines[i] = line end
  return table.concat(lines, "\n")
end

function conky_draw()
  if not cairo_ready() then return end
  local win = conky_window
  if not win or not win.width or not win.height or win.width <= 0 or win.height <= 0 then
    return
  end
  state.win_w, state.win_h = win.width, win.height
  state.tick = state.tick + 1
  if state.tick == 1 or state.tick % 2 == 0 then check_external() end
  clamp_scroll()
  draw_widget(win)
end

-- Initial load (the script is loaded before the window/draw hooks run).
reload_state()
clamp_scroll()
