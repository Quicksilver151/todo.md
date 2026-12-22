-- Headless checks for conky-widget/parser.lua and edits.lua. Run via tests/run-tests.sh;
-- results go to the file in TODO_WIDGET_TEST_OUT and the process exits non-zero on failure.

local source = debug.getinfo(1, "S").source
local path = source:sub(1, 1) == "@" and source:sub(2) or source
local dir = path:match("^(.*)/[^/]*$") or "."
local root = dir .. "/.."

local Parser = dofile(root .. "/parser.lua")
package.loaded["parser"] = Parser
local Edits = dofile(root .. "/edits.lua")

local failures, checks = 0, 0
local lines = {}
local function check(cond, name)
  checks = checks + 1
  if not cond then
    failures = failures + 1
    lines[#lines + 1] = "FAIL " .. name
  end
end
local function eq(actual, expected, name)
  check(actual == expected, name .. " (expected " .. tostring(expected) .. ", got " .. tostring(actual) .. ")")
end

local function snapshot_rows(data)
  local snap = Parser.parse_snapshot(data)
  if not snap then return nil end
  local out = { "progress=" .. snap.progress_text .. " has=" .. tostring(snap.has_tasks) .. " dom=" .. snap.dominant }
  for _, row in ipairs(snap.rows) do
    if row.kind == "task" then
      out[#out + 1] = string.format("task line=%d state=%s next=%s text=%s",
        row.line - 1, row.state, row.next_state, row.text)
    else
      out[#out + 1] = string.format("cat line=%d level=%d collapsed=%s title=%s",
        row.line - 1, row.level, tostring(row.collapsed), row.title)
    end
  end
  return table.concat(out, "\n"), snap
end

-- 1. Collapse, nesting, hidden categories and wording parity with the Android snapshot.
local fixture = table.concat({
  "- [ ] root task",
  "# One",
  "- [X] upper",
  "  - [/] child",
  "  - [ ] nested",
  "## > Hidden",
  "- [ ] hidden a",
  "### Skipped heading",
  "- [?] skipped task",
  "# > Locked",
  "- [ ] locked task",
  "## Still hidden",
  "- [!] hidden b",
  "# Back",
  "- [x] back task",
  "",
}, "\n")
local expected = table.concat({
  "progress=2/9 has=true dom=x",
  "task line=0 state=  next=x text=root task",
  "cat line=1 level=1 collapsed=false title=One",
  "task line=2 state=X next=  text=upper",
  "task line=3 state=/ next=x text=child",
  "task line=4 state=  next=x text=nested",
  "cat line=5 level=2 collapsed=true title=Hidden",
  "cat line=9 level=1 collapsed=true title=Locked",
  "cat line=13 level=1 collapsed=false title=Back",
  "task line=14 state=x next=  text=back task",
}, "\n")
local fixture_rows, fixture_snap = snapshot_rows(fixture)
eq(fixture_rows, expected, "fixture snapshot")

-- 2. Opaque blocks (fences, comments, quotes, tables, indented code) do not yield tasks.
local opaque = table.concat({
  "```",
  "- [ ] fence",
  "# nope",
  "```",
  "<!--",
  "- [ ] comment",
  "-->",
  "> - [ ] quote",
  "| a | b |",
  "|---|---|",
  "| - [ ] table | x |",
  "",
  "    - [ ] indented code",
  "- [ ] real",
  "",
}, "\n")
local opaque_rows, opaque_snap = snapshot_rows(opaque)
eq(opaque_snap.total, 1, "opaque task total")
eq(opaque_snap.root_tasks[1].text, "real", "opaque task text")
check(not opaque_rows:find("fence", 1, true), "fence ignored")
check(not opaque_rows:find("comment", 1, true), "comment ignored")
check(not opaque_rows:find("quote", 1, true), "quote ignored")
check(not opaque_rows:find("table", 1, true), "table ignored")

-- 3. All 22 states and checked casing dominance.
local states_text = "## S\n"
for _, ch in ipairs({ " ", "x", "X", "/", ">", "<", "-", "?", "!", "*", '"', "l", "b", "i", "S", "I", "p", "c", "f", "k", "w", "u", "d" }) do
  states_text = states_text .. "- [" .. ch .. "] s" .. string.byte(ch) .. "\n"
end
local states_rows, states_snap = snapshot_rows(states_text)
eq(states_snap.total, 23, "all states total")
check(states_snap.has_tasks, "all states has tasks")
eq(states_snap.dominant, "x", "dominant default tie")
check(states_rows:find("task line=1 state=  next=x", 1, true) ~= nil, "unchecked next state")
check(states_rows:find("task line=2 state=x next= ", 1, true) ~= nil, "checked next state")
check(states_rows:find("task line=4 state=/ next=x", 1, true) ~= nil, "custom next state")
local upper_dom = "# D\n- [X] a\n- [X] b\n- [x] c\n- [ ] d\n"
local _, ud = snapshot_rows(upper_dom)
eq(ud.dominant, "X", "dominant upper")
eq(ud.rows[5].next_state, "X", "dominant upper next")
eq(ud.rows[2].next_state, " ", "checked upper toggles off")
eq(ud.rows[4].next_state, " ", "checked lower toggles off")

-- 4. Map iteration list should keep all 23 tasks in document order.
local order_ok = true
for i = 1, 23 do
  if states_snap.rows[i + 1].line - 1 ~= i then order_ok = false end
end
check(order_ok, "state rows order")

-- 5. Toggle/collapse round trips and stale guards over every target.
local function find_category(snap, line1)
  for _, row in ipairs(snap.rows) do
    if row.kind == "category" and row.line == line1 then return row end
  end
  return nil
end
for _, row in ipairs(fixture_snap.rows) do
  if row.kind == "task" then
    local once = Edits.apply_toggle(fixture, row)
    check(once ~= nil, "toggle applies line " .. row.line)
    if once then
      local snap2 = Parser.parse_snapshot(once)
      local target2 = nil
      for _, r in ipairs(snap2.rows) do
        if r.kind == "task" and r.line == row.line then target2 = r end
      end
      if target2 then
        eq(target2.state, row.next_state, "toggle new state line " .. row.line)
        local twice = Edits.apply_toggle(once, target2)
        check(twice ~= nil and twice ~= once, "toggle applies twice line " .. row.line)
      else
        check(false, "toggle target still visible line " .. row.line)
      end
    end
    local changed = fixture:gsub(row.raw_line:gsub("(%W)", "%%%1"), row.raw_line .. " x", 1)
    check(Edits.apply_toggle(changed, row) == nil, "toggle stale raw line " .. row.line)
  elseif row.kind == "category" and row.line <= 14 then
    local once = Edits.apply_collapse(fixture, row)
    check(once ~= nil, "collapse applies line " .. row.line)
    if once then
      local snap2 = Parser.parse_snapshot(once)
      local cat2 = find_category(snap2, row.line)
      check(cat2 ~= nil, "collapse target exists line " .. row.line)
      if cat2 then
        eq(Edits.apply_collapse(once, cat2), fixture, "collapse round trip line " .. row.line)
      end
    end
    local wrong = {
      line = row.line, raw_line = row.raw_line, collapsed = not row.collapsed, level = row.level,
    }
    check(Edits.apply_collapse(fixture, wrong) == nil, "collapse stale old state line " .. row.line)
  end
end

-- 5b. Unchecked <-> dominant checked round-trips exactly when casing is stable.
local lower_doc = "## S\n- [ ] a\n- [x] b\n- [ ] c\n"
local _, lower_snap = snapshot_rows(lower_doc)
local arow = lower_snap.rows[2]
local a_once = Edits.apply_toggle(lower_doc, arow)
local _, a_snap = snapshot_rows(a_once)
local a_target = nil
for _, r in ipairs(a_snap.rows) do if r.kind == "task" and r.line == arow.line then a_target = r end end
eq(Edits.apply_toggle(a_once, a_target), lower_doc, "lowercase toggle round trip")
local upper_doc = "## S\n- [X] a\n- [ ] b\n"
local _, upper_snap = snapshot_rows(upper_doc)
local brow = upper_snap.rows[3]
local b_once = Edits.apply_toggle(upper_doc, brow)
local _, b_snap = snapshot_rows(b_once)
local b_target = nil
for _, r in ipairs(b_snap.rows) do if r.kind == "task" and r.line == brow.line then b_target = r end end
eq(Edits.apply_toggle(b_once, b_target), upper_doc, "uppercase toggle round trip")

-- 5c. Variant-picker set-state edit: exact byte replace, same-state no-op, stale guard.
local set_doc = "## S\n- [ ] a\n- [x] b\n- [ ] c\n"
local _, set_snap = snapshot_rows(set_doc)
local set_row = set_snap.rows[2]
eq(Edits.apply_set_state(set_doc, set_row, "/"),
  "## S\n- [/] a\n- [x] b\n- [ ] c\n", "set state exact")
eq(Edits.apply_set_state(set_doc, set_row, " "), set_doc, "set same state no-op")
check(Edits.apply_set_state(set_doc, set_row, "Z") == nil, "set invalid state rejected")
check(Edits.apply_set_state(set_doc, set_row, "//") == nil, "set multichar rejected")
local stale_set = set_doc:gsub("%- %[ %] a", "- [x] a", 1)
check(Edits.apply_set_state(stale_set, set_row, "/") == nil, "set stale raw line rejected")

-- 6. BOM + CRLF + no final newline preserved byte-for-byte except the single state char.
local crlf = "\239\187\191# H\r\n\r\n- [ ] a\r\n- [x] b"
local crlf_rows, crlf_snap = snapshot_rows(crlf)
check(crlf_snap ~= nil and crlf_snap.total == 2, "crlf parses")
local crlf_row = crlf_snap.rows[2]
local edited = Edits.apply_toggle(crlf, crlf_row)
eq(edited, "\239\187\191# H\r\n\r\n- [x] a\r\n- [x] b", "crlf bom no-final-newline edit")
check(Edits.apply_collapse(crlf, {
  line = 1, raw_line = "# H", collapsed = false, level = 1,
}) == "\239\187\191# > H\r\n\r\n- [ ] a\r\n- [x] b", "crlf bom collapse edit")

-- 7. Empty task text, closing hashes, duplicate titles, no tasks, invalid UTF-8.
local misc = "# Title ##\n- [ ]\n# Title\n- [x] b\n"
local misc_rows, misc_snap = snapshot_rows(misc)
eq(misc_snap.total, 2, "misc total")
check(misc_rows:find("cat line=0 level=1 collapsed=false title=Title", 1, true) ~= nil, "closing hashes stripped")
eq(misc_snap.rows[2].text, "", "empty task text")
local empty_rows, empty_snap = snapshot_rows("")
check(empty_snap ~= nil and not empty_snap.has_tasks and empty_snap.progress_text == "0/0", "empty source")
local invalid_rows = snapshot_rows("\255\254bad")
eq(invalid_rows, nil, "invalid utf8 rejected")

local f = io.open(os.getenv("TODO_WIDGET_TEST_OUT") or "/dev/stdout", "w")
if f then
  f:write(string.format("%s: %d checks, %d failures\n", failures == 0 and "PASS" or "FAIL", checks, failures))
  if #lines > 0 then f:write(table.concat(lines, "\n") .. "\n") end
  f:close()
end
os.exit(failures == 0 and 0 or 1)
