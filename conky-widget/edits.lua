-- Stale-safe surgical edits for the desktop widget. Every operation re-reads the whole
-- file from disk, verifies the cached raw line and state/collapse value, changes only the
-- intended character(s), and writes back the original bytes with BOM/EOLs preserved.

local Parser = require("parser")
local M = {}

local function sub0(s, a, b)
  if b <= a then return "" end
  return s:sub(a + 1, b)
end

local function byte_at(s, i) return string.byte(s, i + 1) end

local function load_lines(data)
  if not Parser.valid_utf8(data) then return nil end
  return Parser.split_source(data)
end

-- Toggle the task's state char exactly as the Android widget does:
-- unchecked -> dominant checked, checked -> unchecked, any other state -> checked.
function M.apply_toggle(data, task)
  local src = load_lines(data)
  if not src then return nil end
  local line = src.lines[task.line]
  if not line or line.text ~= task.raw_line then return nil end
  local pos = task.state_pos
  if not pos or byte_at(line.text, pos) ~= string.byte(task.state) then return nil end
  local old, new = task.state, task.next_state
  if old == " " then
    if new ~= "x" and new ~= "X" then return nil end
  elseif old == "x" or old == "X" then
    if new ~= " " then return nil end
  else
    if new ~= "x" and new ~= "X" then return nil end
  end
  local text = line.text
  src.lines[task.line] = {
    text = sub0(text, 0, pos) .. new .. sub0(text, pos + 1, #text),
    eol = line.eol,
  }
  return Parser.render_source(src)
end

-- Set a task's state character directly (variant picker) with the same stale-safe
-- verification as toggle: cached raw line and old state must still match.
function M.apply_set_state(data, task, new_state)
  if type(new_state) ~= "string" or #new_state ~= 1 then return nil end
  if not Parser.STATE_CHARS:find(new_state, 1, true) then return nil end
  local src = load_lines(data)
  if not src then return nil end
  local line = src.lines[task.line]
  if not line or line.text ~= task.raw_line then return nil end
  local pos = task.state_pos
  if not pos or byte_at(line.text, pos) ~= string.byte(task.state) then return nil end
  if new_state ~= task.state then
    local text = line.text
    src.lines[task.line] = {
      text = sub0(text, 0, pos) .. new_state .. sub0(text, pos + 1, #text),
      eol = line.eol,
    }
  end
  return Parser.render_source(src)
end

-- Toggle a heading's `# >` collapse flag. Mirrors core EditEngine.setCollapsed:
-- collapsing inserts ">" (+ space) just before the title; expanding removes the ">" and
-- its adjacent space; when the heading has no title, collapsing inserts " >" for exact
-- round-trip. Only that heading line is touched.
function M.apply_collapse(data, category)
  local src = load_lines(data)
  if not src then return nil end
  local line = src.lines[category.line]
  if not line or line.text ~= category.raw_line then return nil end
  local parsed = Parser.parse_heading(line.text, category.line)
  if not parsed then return nil end
  if parsed.collapsed ~= category.collapsed or parsed.level ~= category.level then return nil end

  local text = line.text
  local n = #text
  local hash_end = parsed.hash_end
  local new_text
  if not parsed.collapsed then
    local insert_pos = parsed.raw_start
    local prefix
    if insert_pos == hash_end then prefix = " >" else prefix = "> " end
    new_text = sub0(text, 0, insert_pos) .. prefix .. sub0(text, insert_pos, n)
  else
    local gt = -1
    for i = hash_end, parsed.raw_start - 1 do
      if byte_at(text, i) == 62 then gt = i; break end
    end
    if gt < 0 then return nil end
    local remove_start = gt
    local remove_end = gt + 1
    if remove_end < n and (byte_at(text, remove_end) == 32 or byte_at(text, remove_end) == 9) then
      remove_end = remove_end + 1
    elseif gt > hash_end and (byte_at(text, gt - 1) == 32 or byte_at(text, gt - 1) == 9) then
      remove_start = gt - 1
    end
    new_text = sub0(text, 0, remove_start) .. sub0(text, remove_end, n)
  end
  src.lines[category.line] = { text = new_text, eol = line.eol }
  return Parser.render_source(src)
end

function M.read_file(path)
  local f, err = io.open(path, "rb")
  if not f then return nil, err end
  local data = f:read("a")
  f:close()
  if data == nil then return nil, "read failed" end
  return data
end

function M.write_file(path, data)
  local f, err = io.open(path, "wb")
  if not f then return nil, err end
  local ok, werr = f:write(data)
  f:close()
  if not ok then return nil, werr end
  return true
end

return M
