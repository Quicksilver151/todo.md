-- Widget-only Markdown parser (isolated Lua port of the Android widget snapshot rules).
-- Reads the raw bytes of a todo.md file, never normalizes text, and returns the rows the
-- widget draws plus the positions needed for stale-safe single-line edits.

local M = {}

local STATE_CHARS = " xX/><-?!*\"lbiSIpcfkwud"
M.STATE_CHARS = STATE_CHARS

local function is_state_byte(b)
  return b ~= nil and string.find(STATE_CHARS, string.char(b), 1, true) ~= nil
end

-- 0-based byte access (Lua strings split UTF-8 bytes; all syntax markers are ASCII).
local function byte_at(s, i)
  return string.byte(s, i + 1)
end

local function sub0(s, a, b)
  if b <= a then return "" end
  return s:sub(a + 1, b)
end

local function find0(s, needle, start)
  local p = s:find(needle, start + 1, true)
  return p and (p - 1) or nil
end

local function trim_ws(s)
  s = s:gsub("^[ \t\r\n\v\f]+", "")
  return (s:gsub("[ \t\r\n\v\f]+$", ""))
end

local function trim_one(s, ch)
  local a, b = 0, #s
  if byte_at(s, 0) == string.byte(ch) then a = 1 end
  if b > a and byte_at(s, b - 1) == string.byte(ch) then b = b - 1 end
  return sub0(s, a, b)
end

local function is_blank(text)
  for i = 0, #text - 1 do
    local b = byte_at(text, i)
    if b ~= 32 and b ~= 9 then return false end
  end
  return true
end

local function is_space_tab(b)
  return b == 32 or b == 9
end

local function leading_whitespace_columns(text)
  local col, i, n = 0, 0, #text
  while i < n do
    local b = byte_at(text, i)
    if b == 32 then col = col + 1
    elseif b == 9 then col = col + 4
    else break end
    i = i + 1
  end
  return col
end

local function column_at(text, index)
  local col = 0
  for i = 0, index - 1 do
    if byte_at(text, i) == 9 then col = col + 4 else col = col + 1 end
  end
  return col
end

-- ----- ATX headings -----------------------------------------------------------------

local function parse_heading(text, line)
  local n = #text
  local p = 0
  while p < n and p < 4 and byte_at(text, p) == 32 do p = p + 1 end
  if p > 3 then return nil end
  local hash_start = p
  while p < n and byte_at(text, p) == 35 do p = p + 1 end
  local level = p - hash_start
  if level < 1 or level > 6 then return nil end
  if p < n then
    local b = byte_at(text, p)
    if b ~= 32 and b ~= 9 then return nil end
  end
  while p < n and is_space_tab(byte_at(text, p)) do p = p + 1 end
  local collapsed = false
  if p < n and byte_at(text, p) == 62 then
    local nb = p + 1
    if nb == n or byte_at(text, nb) == 32 or byte_at(text, nb) == 9 then
      collapsed = true
      p = p + 1
      while p < n and is_space_tab(byte_at(text, p)) do p = p + 1 end
    end
  end
  local raw_start = p
  local e = n
  while e > raw_start and is_space_tab(byte_at(text, e - 1)) do e = e - 1 end
  local h = e
  while h > raw_start and byte_at(text, h - 1) == 35 do h = h - 1 end
  local title_end
  if h < e and (h == raw_start or is_space_tab(byte_at(text, h - 1))) then
    local t = h
    while t > raw_start and is_space_tab(byte_at(text, t - 1)) do t = t - 1 end
    title_end = t
  else
    title_end = e
  end
  if title_end < raw_start then title_end = raw_start end
  return {
    line = line,
    level = level,
    collapsed = collapsed,
    title = sub0(text, raw_start, title_end),
    hash_start = hash_start,
    hash_end = hash_start + level,
    raw_start = raw_start,
    title_end = title_end,
    raw_end = n,
  }
end

M.parse_heading = parse_heading

-- ----- fences and comments ----------------------------------------------------------

local function parse_fence_open(text)
  local n = #text
  local p = 0
  while p < n and p < 3 and byte_at(text, p) == 32 do p = p + 1 end
  if p >= n then return nil end
  local ch = byte_at(text, p)
  if ch ~= 96 and ch ~= 126 then return nil end
  local q = p
  while q < n and byte_at(text, q) == ch do q = q + 1 end
  local length = q - p
  if length < 3 then return nil end
  local rest = sub0(text, q, n)
  if ch == 96 and rest:find("`", 1, true) then return nil end
  return { char = ch, length = length, info = trim_ws(rest) }
end

local function is_closing_fence(text, ch, min_length)
  local n = #text
  local p = 0
  while p < n and p < 3 and byte_at(text, p) == 32 do p = p + 1 end
  if p >= n or byte_at(text, p) ~= ch then return false end
  local q = p
  while q < n and byte_at(text, q) == ch do q = q + 1 end
  if q - p < min_length then return false end
  for k = q, n - 1 do
    if not is_space_tab(byte_at(text, k)) then return false end
  end
  return true
end

local function parse_quote_prefix(text)
  local n = #text
  local p = 0
  while p < n and p < 4 and byte_at(text, p) == 32 do p = p + 1 end
  if p > 3 or p >= n or byte_at(text, p) ~= 62 then return 0 end
  p = p + 1
  if p < n and is_space_tab(byte_at(text, p)) then p = p + 1 end
  return p
end

-- ----- thematic break, tables -------------------------------------------------------

local function is_thematic_break(text)
  local n = #text
  local p = 0
  while p < n and p < 4 and byte_at(text, p) == 32 do p = p + 1 end
  if p > 3 then return false end
  local rest = sub0(text, p, n)
  if #rest < 3 then return false end
  local ch
  for i = 0, #rest - 1 do
    local b = byte_at(rest, i)
    if b ~= 32 and b ~= 9 then ch = b; break end
  end
  if ch ~= 45 and ch ~= 42 and ch ~= 95 then return false end
  local count = 0
  for i = 0, #rest - 1 do
    local b = byte_at(rest, i)
    if b == ch then count = count + 1
    elseif b ~= 32 and b ~= 9 then return false end
  end
  return count >= 3
end

local function split_table_row(text)
  local s = trim_ws(text)
  if s:sub(1, 1) == "|" then s = s:sub(2) end
  if #s > 0 and s:sub(-1) == "|" then s = s:sub(1, -2) end
  local cells, cur = {}, {}
  local i, n = 0, #s
  while i < n do
    local b = byte_at(s, i)
    if b == 92 and i + 1 < n and byte_at(s, i + 1) == 124 then
      cur[#cur + 1] = "|"
      i = i + 2
    elseif b == 124 then
      cells[#cells + 1] = trim_ws(table.concat(cur))
      cur = {}
      i = i + 1
    else
      cur[#cur + 1] = string.char(b)
      i = i + 1
    end
  end
  cells[#cells + 1] = trim_ws(table.concat(cur))
  return cells
end

local function parse_delimiter_row(text)
  local trimmed = trim_ws(text)
  while trimmed:sub(1, 1) == "|" do trimmed = trimmed:sub(2) end
  while #trimmed > 0 and trimmed:sub(-1) == "|" do trimmed = trimmed:sub(1, -2) end
  trimmed = trim_ws(trimmed)
  if trimmed == "" then return nil end
  local parts = {}
  local start = 1
  while true do
    local pos = trimmed:find("|", start, true)
    if not pos then
      parts[#parts + 1] = trimmed:sub(start)
      break
    end
    parts[#parts + 1] = trimmed:sub(start, pos - 1)
    start = pos + 1
  end
  local out = {}
  for i = 1, #parts do
    local cell = trim_ws(parts[i])
    if not cell:match("^:?%-+:?$") then return nil end
    if cell:sub(1, 1) == ":" and cell:sub(-1) == ":" then out[i] = "center"
    elseif cell:sub(-1) == ":" then out[i] = "right"
    elseif cell:sub(1, 1) == ":" then out[i] = "left"
    else out[i] = "none" end
  end
  return out
end

local function parse_table(lines, start)
  local n = #lines
  if start + 1 > n then return nil end
  local header_line = lines[start].text
  local delim_line = lines[start + 1].text
  if not header_line:find("|", 1, true) or not delim_line:find("-", 1, true) then return nil end
  local aligns = parse_delimiter_row(delim_line)
  if not aligns then return nil end
  local header = split_table_row(header_line)
  if #header == 0 or #header ~= #aligns then return nil end
  local j = start + 2
  while j <= n do
    local t = lines[j].text
    if is_blank(t) or not t:find("|", 1, true) then break end
    j = j + 1
  end
  return { end_line = j - 1 }
end

-- ----- list items -------------------------------------------------------------------

local function parse_list_item(text, line)
  local n = #text
  local p = 0
  while p < n and is_space_tab(byte_at(text, p)) do p = p + 1 end
  if p >= n then return nil end
  local marker_column = column_at(text, p)
  local marker_start = p
  local c = byte_at(text, p)

  if c == 45 or c == 43 or c == 42 then
    p = p + 1
  elseif c >= 48 and c <= 57 then
    local q = p
    while q < n and byte_at(text, q) >= 48 and byte_at(text, q) <= 57 do q = q + 1 end
    if q >= n or (byte_at(text, q) ~= 46 and byte_at(text, q) ~= 41) then return nil end
    p = q + 1
  else
    return nil
  end
  if p >= n or not is_space_tab(byte_at(text, p)) then return nil end
  while p < n and is_space_tab(byte_at(text, p)) do p = p + 1 end

  local content_start = p
  local state, state_pos = nil, nil
  local text_start = content_start
  if content_start + 3 <= n
      and byte_at(text, content_start) == 91
      and byte_at(text, content_start + 2) == 93
      and is_state_byte(byte_at(text, content_start + 1))
      and (content_start + 3 == n or is_space_tab(byte_at(text, content_start + 3))) then
    state = string.char(byte_at(text, content_start + 1))
    state_pos = content_start + 1
    local t = content_start + 3
    while t < n and is_space_tab(byte_at(text, t)) do t = t + 1 end
    text_start = t
  end
  return {
    line = line,
    marker_column = marker_column,
    state = state,
    state_pos = state_pos,
    text = sub0(text, text_start, n),
  }
end

-- ----- source bytes -----------------------------------------------------------------

function M.valid_utf8(data)
  return utf8.len(data) ~= nil
end

function M.split_source(data)
  local bom = false
  local body = data
  if #body >= 3 and body:sub(1, 3) == "\239\187\191" then
    bom = true
    body = body:sub(4)
  end
  local lines = {}
  local n = #body
  if n == 0 then return { bom = bom, lines = lines } end
  local start = 1
  local i = 1
  while i <= n do
    if string.byte(body, i) == 10 then
      local eol = "\n"
      local text_end = i - 1
      if text_end >= start and string.byte(body, text_end) == 13 then
        text_end = text_end - 1
        eol = "\r\n"
      end
      lines[#lines + 1] = { text = body:sub(start, text_end), eol = eol }
      start = i + 1
    end
    i = i + 1
  end
  if start <= n then
    lines[#lines + 1] = { text = body:sub(start, n), eol = "" }
  end
  return { bom = bom, lines = lines }
end

function M.render_source(src)
  local out = {}
  if src.bom then out[#out + 1] = "\239\187\191" end
  for i = 1, #src.lines do
    out[#out + 1] = src.lines[i].text
    out[#out + 1] = src.lines[i].eol
  end
  return table.concat(out)
end

-- ----- snapshot ---------------------------------------------------------------------

function M.parse_snapshot(data, src)
  if not src then
    if not M.valid_utf8(data) then return nil end
    src = M.split_source(data)
  end
  local lines = src.lines
  local n = #lines
  local events = {}
  local stack = {}
  local fence = nil
  local hidden_level = nil
  local total, completed = 0, 0
  local lower_checked, upper_checked = 0, 0

  local function add_heading(h, visible)
    events[#events + 1] = {
      kind = "heading", line = h.line, level = h.level, collapsed = h.collapsed,
      title = h.title, raw_line = lines[h.line].text, visible = visible,
      hash_start = h.hash_start, hash_end = h.hash_end, raw_start = h.raw_start,
      title_end = h.title_end,
    }
  end

  local function add_task(item, visible)
    total = total + 1
    if item.state == "x" or item.state == "X" then
      completed = completed + 1
      if item.state == "x" then lower_checked = lower_checked + 1 else upper_checked = upper_checked + 1 end
    end
    events[#events + 1] = {
      kind = "task", line = item.line, text = item.text, state = item.state,
      state_pos = item.state_pos, raw_line = lines[item.line].text, visible = visible,
    }
  end

  local i = 1
  while i <= n do
    local text = lines[i].text

    -- 1. inside fenced code block
    if fence ~= nil then
      if is_closing_fence(text, fence.char, fence.length) then fence = nil end
      i = i + 1

    else
      -- 2. opening fence
      local opened = parse_fence_open(text)
      if opened ~= nil then
        stack = {}
        fence = opened
        i = i + 1
      else
        -- 3. multi-line HTML comment start
        local comment_start = find0(text, "<!--", 0)
        if comment_start ~= nil and find0(text, "-->", comment_start + 4) == nil then
          stack = {}
          local j = i + 1
          while j <= n and find0(lines[j].text, "-->", 0) == nil do j = j + 1 end
          i = (j <= n) and (j + 1) or (n + 1)
        else
          -- 3b. blockquote / callout
          if parse_quote_prefix(text) > 0 then
            stack = {}
            local j = i
            while j <= n and parse_quote_prefix(lines[j].text) > 0 do j = j + 1 end
            i = j
          else
            -- 3c. GFM pipe table
            local table_end = parse_table(lines, i)
            if table_end ~= nil then
              stack = {}
              i = table_end.end_line + 1
            else
              -- 3c2. indented code block
              if #stack == 0 and leading_whitespace_columns(text) >= 4
                  and (i == 1 or is_blank(lines[i - 1].text)) then
                local j = i
                local last_non_blank = i
                while j <= n do
                  local lt = lines[j].text
                  if is_blank(lt) then
                    j = j + 1
                  elseif leading_whitespace_columns(lt) >= 4 then
                    last_non_blank = j
                    j = j + 1
                  else
                    break
                  end
                end
                i = last_non_blank + 1
              elseif is_thematic_break(text) then
                -- 3d. thematic break
                stack = {}
                i = i + 1
              elseif is_blank(text) then
                -- 4. blank line (tolerated inside lists; keeps stack)
                i = i + 1
              else
                -- 5. ATX heading
                local heading = parse_heading(text, i)
                if heading ~= nil then
                  local visible = true
                  if hidden_level ~= nil then
                    if heading.level <= hidden_level then
                      hidden_level = nil
                    else
                      visible = false
                    end
                  end
                  if visible and heading.collapsed then hidden_level = heading.level end
                  stack = {}
                  add_heading(heading, visible)
                  i = i + 1
                else
                  -- 6. list item (task or bullet)
                  local item = parse_list_item(text, i)
                  if item ~= nil then
                    while #stack > 0 and stack[#stack] >= item.marker_column do
                      table.remove(stack)
                    end
                    stack[#stack + 1] = item.marker_column
                    if item.state ~= nil then
                      add_task(item, hidden_level == nil)
                    end
                    i = i + 1
                  else
                    -- 7. continuation line of an active list item
                    local continued = false
                    if #stack > 0 then
                      local indent_cols = leading_whitespace_columns(text)
                      if indent_cols > 0 then
                        for k = #stack, 1, -1 do
                          if indent_cols > stack[k] then
                            continued = true
                            break
                          end
                        end
                      end
                    end
                    if continued then
                      i = i + 1
                    else
                      -- 8. prose: ends any active list
                      stack = {}
                      i = i + 1
                    end
                  end
                end
              end
            end
          end
        end
      end
    end
  end

  local dominant = upper_checked > lower_checked and "X" or "x"
  local root_tasks = {}
  local categories = {}
  local current = nil

  local function next_state(old, dom)
    if old == " " then return dom end
    if old == "x" or old == "X" then return " " end
    return dom
  end

  local function make_task(ev)
    return {
      kind = "task",
      line = ev.line,
      text = ev.text,
      state = ev.state,
      next_state = next_state(ev.state, dominant),
      state_pos = ev.state_pos,
      raw_line = ev.raw_line,
    }
  end

  local function flush_category()
    if current ~= nil then
      if current.visible and #current.tasks > 0 then
        local title = trim_ws(current.title)
        if title == "" then title = string.rep("#", current.level) end
        categories[#categories + 1] = {
          kind = "category",
          line = current.line,
          title = title,
          level = current.level,
          collapsed = current.collapsed,
          raw_line = current.raw_line,
          hash_start = current.hash_start,
          hash_end = current.hash_end,
          raw_start = current.raw_start,
          title_end = current.title_end,
          tasks = current.tasks,
        }
      end
      current = nil
    end
  end

  for k = 1, #events do
    local ev = events[k]
    if ev.kind == "heading" then
      flush_category()
      current = {
        visible = ev.visible, title = ev.title, level = ev.level,
        collapsed = ev.collapsed, line = ev.line, raw_line = ev.raw_line,
        hash_start = ev.hash_start, hash_end = ev.hash_end,
        raw_start = ev.raw_start, title_end = ev.title_end, tasks = {},
      }
    else
      -- Tasks under a collapsed heading are still kept in that category (rows() hides
      -- them); only a category hidden by a collapsed ancestor is omitted at flush time.
      local task = make_task(ev)
      if current == nil then
        root_tasks[#root_tasks + 1] = task
      else
        current.tasks[#current.tasks + 1] = task
      end
    end
  end
  flush_category()

  local rows = {}
  for _, task in ipairs(root_tasks) do rows[#rows + 1] = task end
  for _, category in ipairs(categories) do
    rows[#rows + 1] = category
    if not category.collapsed then
      for _, task in ipairs(category.tasks) do rows[#rows + 1] = task end
    end
  end

  return {
    completed = completed,
    total = total,
    has_tasks = total > 0,
    progress_text = tostring(completed) .. "/" .. tostring(total),
    dominant = dominant,
    rows = rows,
    categories = categories,
    root_tasks = root_tasks,
  }
end

M.trim_ws = trim_ws

return M
