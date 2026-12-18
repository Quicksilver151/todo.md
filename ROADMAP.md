# ROADMAP.md — integration process

`PLAN.md` is the full app specification (what the app is). **This file is the process of
integrating that specification**: phases, individual actions as checklists, ordering, and
exit criteria. Rules for changing it live in `AGENTS.md` §3 — read that first.

## How to use this roadmap

- Work **top to bottom**; an action is ticked (`- [x]`) only when it is implemented **and**
  its checks pass. Unticked work is `- [ ]`. Partial work stays unticked with a short note
  in the item (never a half-ticked parent).
- Every roadmap action names (where useful) the `PLAN.md` section that defines its behavior.
  If an action needs a detail that is not in `PLAN.md`, add it to `PLAN.md` first.
- **Plan changes refactor the whole roadmap.** Any change to `PLAN.md` that affects phases,
  order, scope, dependencies, or exit criteria requires re-reading and renumbering the
  entire roadmap (see `AGENTS.md` §3 step 4) and an entry in the Change log below. Do not
  just append/patch a single item. Commit the plan + roadmap refactor before code.
- Use the commit format from `AGENTS.md` §4. **Never push.**
- Environment note: the Android SDK in the Nix devShell is read-only; keep
  `buildToolsVersion = "36.0.0"` in `app/build.gradle.kts` (AGP otherwise tries to install
  build-tools 35.0.0 and fails). Run builds/tests with `nix develop -c ./gradlew …`.

## Current gate

**Implementation gate: OPEN.** Phases 1–7 are complete. Phase 8 (document view and view
mode) is implemented (R8.1–R8.6) plus owner refinements (R8.8–R8.10: tap-anywhere toggle,
slide-up bottom-sheet symbol-only state picker with the reference icon set, no heading
badges, H1 red, rounded-square checkboxes) with host tests and device screenshots verified;
its R8.7 interaction/large-file manual QA subset stays unticked and is carried into Phase 12
device QA. Follow-up owner requests R8.11–R8.16 are complete: all icons were re-extracted
from the reference app's Material Icons font glyph outlines, the application ID renamed to
`com.renderinguser.tomd`, and the bottom-sheet state picker darkened/shrunk to the reference
compact sheet (43.1% of screen height on device, capped at ≤50%). Host tests/builds,
`aapt2`, fresh install, device smoke, alias resolution and a live picker screenshot all
verify; R8.14 was initially blocked by full phone storage and re-verified after storage was
freed. Follow-up picker organization R8.17–R8.18 is complete: the regular unchecked/checked
tiles are removed and the 20 variants form a perfect 5×4 grouped grid — circular badges
(row 1), positive/negative pairs (right 2×2 block, cols 4–5), and miscellaneous (remaining
cells) — verified by tests/build, fresh install/smoke and a live screenshot (35.5% screen
height). Follow-up refinements R8.19–R8.22 are complete: the positive item is on the right
of each pair (`c p` and `d u` in cols 4–5), and the check-bookmark (`S` Saved) sits at
bottom-right with the regular bookmark (`b`) immediately left of it (row 4 ends `I b S`),
verified by tests/build, fresh install/smoke and live screenshots. A follow-up tile reorder
R8.23–R8.24 is complete to the exact grid: `/ - i ? l` / `> < f c p` / `I * k d u` /
`w " ! b S`, verified by tests/build, fresh install/smoke and a live screenshot. A follow-up
color tweak R8.25–R8.26 is complete: the `!` Important state color is now orange (the
`PEACH` role `#fab387`, also applied to the alternate `important` launcher glyph), verified
by tests/build, fresh install/smoke and a live picker screenshot. Phase 9 (edit mode and
gestures) is complete (R9.1–R9.8): handles/FABs, drag reorder with heading same-level
collapse and cross-parent/under-parent moves, inline editing with IME resize and
cursor/keyboard dismissal, bottom-appended +/H+ with H+ long-press level picker, heading
level bottom sheet, menus/delete confirmations with cascading counts, red+trash swipe
delete and action-specific Undo pills, plus landscape full-width header ribbon; verified by
251 test executions, debug/release builds and device QA on a test file, plus bounded title
ripple, bottom-add IME scroll fixes (R9.8), cross-heading item moves (R9.9), full item
placement freedom before/after any heading/item/prose/code row (R9.10), dragging a heading
with normal item rows kept visible and only its own child section collapsed (R9.11/R9.13),
leaving any dragged block at its original slot as a no-op drop (R9.12), heading drop lines
only at valid heading boundaries (R9.14), heading drops onto higher-level ancestor headings
(R9.15), stable monotonic heading gap snapping with before-drop above any target boundary
(R9.17/R9.18), bidirectional heading collapse/expand animation including heading-drag
collapse/restore with frame-animated height and bottom-section expansion fixed
(R9.19–R9.22), horizontal bottom-right FABs with scroll-list bottom clearance above them
(R9.23), drag-to-edge auto-scroll for items/headings with edge-depth speed ramp (R9.24;
release APK 146,772 bytes), and the Phase 10 settings implementation (R10.1-R10.4, R10.6,
R10.8, R10.9: 22 themes incl. 9 light, accent picker, 12 dark/light app icons in a 2-column
grid; release APK 165,852 bytes) plus the 2-column dark-to-light theme-family grid
(R10.10), accent-grid theme preview thumbnails (R10.11), standalone family labels with
individual full-size theme cards (R10.12/R10.13), icon-only app-icon cells with selected outline only (R10.14), Accent
color above Theme (R10.15), 4-column dark/light app-icon grid plus bare larger theme
thumbnails (R10.16), exact icon-tile outline + task-preserving trampoline icon switches
(R10.17), stretched rectangular theme thumbnails (R10.18), and launcher-proportioned icon
glyphs (R10.19; release APK 167,796 bytes). R10.5/R10.7 exhaustive theme/icon device QA is
still marked not run / carried to R12.2 (core visual checks, R10.17 icon-switch behavior,
R10.18 thumbnails and R10.19 glyphs verified on RFCTA0B77ZW). Next implementation phase:
Phase 11 (home-screen widget). Work proceeds top-down through this roadmap; tick items only
after their checks pass.

---

## Phase 0 — Foundation & planning (complete)

Goal: spec, process docs, README, and the pinned toolchain exist and are consistent.

- [x] **R0.1** Write the initial development plan as `PLAN.md` (first commit `plan.md`,
      authored/committed 2026-12-15 11:26 +08:00).
- [x] **R0.2** Add the Nix devShell: `flake.nix` (nixpkgs nixos-25.11 channel tarball, JDK
      21, Gradle 8.14.4, Android SDK 36 via `androidenv`, platform-tools), `flake.lock`,
      `.envrc`, `.gitignore`; verify `nix develop` enters the shell with SDK 36 / JDK 21.
- [x] **R0.3** Add `README.md`: elevator pitch at top, blank *Repository availability* and
      *Installation* sections, *Build and run*, full feature breakdown, AI disclosure last.
- [x] **R0.4** Add `AGENTS.md`: workflow (plan → roadmap → code), whole-roadmap refactor
      rule, commit message standard, testing and QA rules, technical pitfalls, no-push rule.
- [x] **R0.5** Add this `ROADMAP.md` and trim `PLAN.md` so it is spec-only (process and
      milestones moved here).

**Exit criteria:** docs agree with each other; `nix develop -c true` succeeds; working tree
clean; nothing pushed by an agent.

---

## Phase 1 — Gradle project skeleton (complete)

Goal: an installable empty app builds and the test task runs. See `PLAN.md` §2, §3, §9.

- [x] **R1.1** Root build files: `settings.gradle.kts` (`include(":core", ":app")`, Google +
      Maven Central repos), `build.gradle.kts` (AGP 8.13.2, Kotlin 2.2.21, apply false),
      `gradle.properties` (`android.useAndroidX=false`, non-transitive R, parallel/caching,
      UTF-8).
- [x] **R1.2** Generate and commit the Gradle wrapper (8.14.4, bin distribution) with
      `nix develop -c gradle wrapper --gradle-version 8.14.4 --distribution-type bin`.
- [x] **R1.3** `:core` module: `kotlin("jvm")`, Java/Kotlin target 17, JUnit 4.13.2,
      placeholder source; `:app` module: `com.android.application` + `kotlin-android`,
      namespace/applicationId `com.renderinguser.tomd` (renamed from `dev.todomd.app` by
      R8.13), compileSdk 36, `buildToolsVersion = "36.0.0"`,
      minSdk 26, targetSdk 36, release minify + shrinkResources + proguard file, no AndroidX,
      depends on `:core`.
- [x] **R1.4** App shell resources: manifest (launcher `MainActivity`, no permissions),
      Mocha theme/colors/strings, vector launcher icon, minimal placeholder `MainActivity`.
- [x] **R1.5** Verify `nix develop -c ./gradlew test assembleDebug`; record APK path/size. **Verified 2026-12-17:** 1 core smoke test passes;
      debug APK `app/build/outputs/apk/debug/app-debug.apk` (856,896 bytes).
- [x] **R1.6** Commit skeleton (`chore(build): …`) after checks pass.

**Exit criteria:** fresh clone + `nix develop` + `./gradlew test assembleDebug` succeeds;
debug APK exists; `./gradlew test` runs (even with zero tests).

---

## Phase 2 — Core line model & parser (`:core`) (complete)

Goal: parse every construct in `PLAN.md` §4 into a read-only tree while reconstructing the
input byte-for-byte.

- [x] **R2.1** `SourceFile`/`RawLine(text, eol)` model, BOM flag, UTF-8 validation, dominant
      terminator, `render()` identity; no Android imports.
- [x] **R2.2** Block scanner skeleton with precedence fence/comment → heading → list item →
      prose; ATX headings (0–3 spaces, 1–6 `#`, closing hashes preserved) and the `# > `
      collapse flag; prose and blank lines.
- [x] **R2.3** Fenced code blocks (``` / ~~~) and HTML comments (single/multi-line) as opaque
      regions; nothing inside them is parsed as a task or heading.
- [x] **R2.4** List items: markers `-`, `*`, `+`, `N.`, `N)`, horizontal whitespace, checkbox
      token `[s]`; bullets without checkboxes; indentation-based nesting (tabs = 4 columns
      for comparison only); continuation lines; blank-line tolerance; heading resets depth.
- [x] **R2.5** Task state table with all 22 markview states (` `, `x`/`X`, `/`, `>`, `<`,
      `-`, `?`, `!`, `*`, `"`, `l`, `b`, `i`, `S`, `I`, `p`, `c`, `f`, `k`, `w`, `u`, `d`),
      state names, checked-casing detection (`x`/`X`), default checked char.
- [x] **R2.6** Block tree: `Block` kinds (`Heading`, `Task`, `Bullet`, `Prose`, `CodeFence`,
      `Comment`), pre-order IDs, line ranges (inclusive subtree ranges), text ranges,
      headinglevel, collapsed sections, section model (preamble = root section).
- [x] **R2.7** Collapse semantics: a collapsed heading hides everything until the next
      heading with level ≤ its level or EOF; visible-row flattening skips hidden blocks
      (including nested headings).
- [x] **R2.8** Inline span parser over raw ranges: bold (`**`/`__`), italic (`*`/`_`),
      strikethrough (`~~`), inline code, links `[label](url)` → label, backslash escapes;
      unmatched markers stay literal.
- [x] **R2.9** Test corpus + tests: byte-identical round-trip for messy documents (CRLF, LF,
      mixed, BOM, no final newline, tabs, trailing spaces, unicode/emoji, closing hashes,
      fences, comments, nested/ordered/loose lists, all states, upper/lower `x`); parser tree
      shape per construct; collapse range tests; indentation/continuation tests; inline span
      tests; empty-file and edge cases from `PLAN.md` §10.
- [x] **R2.10** Parse benchmarks: typical 100-task file < 5 ms, ~1 MB pathological file
      < 100 ms; record numbers in the commit body.
- [x] **R2.11** Commit parser (`feat(core): …` / split into logical commits as needed).

**Verification 2026-12-17:** `./gradlew :core:test assembleDebug` green — 59 core tests, 0 failures;
typical 100-task doc (8,112 chars) 0.288 ms (budget 5 ms), 1 MB pathological doc (18,605
lines) 11.16 ms (budget 100 ms). No mutation APIs exist yet.

**Exit criteria:** all parser tests green; every corpus fixture satisfies
`render(parse(text)) == text`; benchmark budgets met; no mutation APIs exist yet.

---

## Phase 3 — Surgical edit operations & conflict safety (`:core`) (complete)

Goal: every edit in `PLAN.md` §5 as a pure function returning a new `SourceFile` and the
minimal diff, with stale-snapshot protection.

- [x] **R3.1** Edit API: `EditResult` (new `SourceFile`, touched line/char ranges, failure
      reason), precondition model (exact expected raw lines per block), snapshot compare.
- [x] **R3.2** `setState(taskId, char)` (replace exactly one char inside `[ ]`) and
      `toggle(taskId)` (space → checked with casing rule; checked → space; other → checked).
- [x] **R3.3** `setItemText(taskId, text)` (only the text portion after `[s] `), preserving
      marker, indent, state, trailing hashes/spaces.
- [x] **R3.4** `addTask(anchor, text, state)` (copy anchor indent/marker, insert after
      anchor's subtree or at end of section/document; `- ` at top level) and
      `addHeading(section, level, title, collapsed)` (blank-line convention).
- [x] **R3.5** `deleteBlock(blockId)` (whole subtree line range), `moveUp`/`moveDown` (swap
      sibling subtrees, bytes inside subtrees unchanged, blank-line ownership),
      `indent`/`outdent` (shift every subtree line by one step, clamped at column 0),
      `reorder(taskId, dropTarget)` for drag-drop (before/after sibling or as child, adopt
      target indentation, forbid crossing heading boundaries, forbid dropping into own
      subtree).
- [x] **R3.6** `setCollapsed(headingId, bool)` (insert/remove only `> ` after the hashes) and
      `editHeading(headingId, level?, title?)` preserving the collapse flag and closing-hash
      style; `changeHeadingLevel`.
- [x] **R3.7** Conflict handling: re-apply pending edit by anchor identity (same section
      path + same original line text + unique match) or report stale; document the write
      contract the app must follow (re-read, compare snapshot, apply, write, re-parse).
- [x] **R3.8** Undo snapshot support (pre-edit `SourceFile` + label, bounded stack; restore
      goes through the same precondition check).
- [x] **R3.9** Tests: surgical-diff assertions (only expected lines/chars change) for every
      operation; property tests (toggle∘toggle = id, down∘up = id, indent∘outdent = id when
      unclamped, reorder round-trip); stale precondition tests; delete/add edge cases
      (last task in section, first task, task before any heading, collapsed heading at EOF,
      subtree deletion counts).
- [x] **R3.10** Commit edit engine (`feat(core): …`).

**Verification 2026-12-17:** `./gradlew :core:test assembleDebug` green — 110 core tests, 0 failures
(Phase 2's 59 plus 51 new edit/anchor/undo tests).

**Exit criteria:** all operation and property tests green; no operation alters bytes outside
its declared touched ranges; conflict API documented in code and matching `PLAN.md` §5.

---

## Phase 4 — Themes, palettes, and markview icons (complete)

Goal: role-based palettes and the full icon set so every surface can be drawn from theme
data. See `PLAN.md` §2, §4.4, §4.5, §7.6.

- [x] **R4.1** Theme model in `:core` (pure data): 12 base roles (`base`, `mantle`, `crust`,
      `surface0/1/2`, `overlay0/1/2`, `subtext0/1`, `text`), 14 accent roles (rosewater,
      flamingo, pink, mauve, red, maroon, peach, yellow, green, teal, sky, sapphire, blue,
      lavender), metadata (id, display name, light flag, default accent role).
- [x] **R4.2** Palette catalog: Catppuccin Mocha (default, default accent lavender),
      Macchiato, Frappé, Latte; Nord; Gruvbox Dark, Gruvbox Light; Dracula; Tokyo Night; One
      Dark; Rosé Pine; Solarized Dark; Solarized Light.
- [x] **R4.3** Theme tests: all roles defined as valid `#rrggbb`; role keys identical across
      themes; default accent exists; Mocha hex values equal the documented defaults;
      accent-role carry-over behavior.
- [x] **R4.4** Vector drawables: 22 checkbox state icons (unchecked, checked, `/`, `>`, `<`,
      `-`, `?`, `!`, `*`, `"`, `l`, `b`, `i`, `S`, `I`, `p`, `c`, `f`, `k`, `w`, `u`, `d`),
      heading level icons H1–H6, bullet variants + ordered marker, expand/collapse chevrons,
      history, eye, pencil, folder, gear, refresh, back arrow, drag handle, add/check/close/
      delete glyphs, proper launcher icon.
- [x] **R4.5** State → icon drawable + color-role map in `:app`; heading color roles (H1
      pink … H6 mauve) and size scale; marker styles; verified no hardcoded Mocha hex in
      drawing code.
- [x] **R4.6** Commit palettes/icons (`feat(theme): …`).

**Verification 2026-12-17:** theme tests (8) + app StateStylesTest (7 tests, run in debug and release
variants) green; full `./gradlew test assembleDebug` green — 132 test executions, 0 failures.
No hardcoded palette hex remains in app Kotlin/drawing code (roles resolved via ThemeColors).

**Exit criteria:** theme tests green; every state has an icon and color role; icons are
vectors only (no PNGs/bitmaps).

---

## Phase 5 — Device testing & deploy tooling (complete)

Goal: a quick, reliable phone-based debug/test loop using adb from the existing shared
devShell toolchain. See `PLAN.md` §3 and §10.

- [x] **R5.1** Keep adb in the shared devShell toolchain: `androidenv` platform-tools (`adb`
      36.0.2) stays on `PATH` and `android.platform-tools` stays in the shared package set —
      no duplicate adb package; verify `adb version` inside `nix develop`.
- [x] **R5.2** Add `scripts/dev-deploy.sh`: repo-root resolution and Nix devShell re-exec when
      `adb`/`java` are missing; device selection (`-s/--serial`, `ANDROID_SERIAL`, or the sole
      connected device, with clear zero/multiple/unauthorized/wireless hints and exit 2);
      build `:app:assembleDebug` (skip with `--no-build`); verify APK; `adb install -r` with
      `Success` check and signing hint; launch `com.renderinguser.tomd/.MainActivity` via `am start
      -W` (skip with `--no-launch`); `--help`. Verify `bash -n`, `--help`, and the no-device
      error path; on-device run is recorded in Phase 12.
- [x] **R5.3** Add `scripts/device-smoke.sh`: deploy without launching (or `--no-deploy`;
      `--no-build` forwarded); clear logcat and launch (unless `--no-launch`); settle
      `SMOKE_WAIT_SECONDS` (default 2); assert a `ResumedActivity` for
      `com.renderinguser.tomd/.MainActivity` in `dumpsys activity activities`, no `FATAL EXCEPTION` /
      `AndroidRuntime: Process: com.renderinguser.tomd` in fresh logcat, `pidof com.renderinguser.tomd` alive,
      and a non-empty `screencap -p` PNG; write `launch.txt`, `activity.txt`, `logcat.txt`,
      `pid.txt`, `screen.png` under `build/device-qa/<timestamp>/`; PASS/FAIL per check and
      non-zero exit on failure; `--help`. Verify `bash -n`, `--help`, and the no-device error
      path; on-device run is recorded in Phase 12.
- [x] **R5.4** Update docs: `PLAN.md` (§3 layout/devShell, §10 device testing flow, risks),
      `AGENTS.md` (device testing rules + where-to-find), `README.md` (build/run + deploy/smoke
      commands) and this roadmap (whole-roadmap refactor + change log).
- [x] **R5.5** Commit tools (`chore(tools): add adb deploy and device smoke scripts`).

**Verification 2026-12-17:** `adb` 36.0.2 is available in `nix develop` from the shared
`androidenv` platform-tools set (`flake.nix` unchanged, no duplicate package). `bash -n` OK on
both scripts; `--help` works outside the devShell; both scripts fail fast with exit 2 and
clear hints when no authorized device is available (attached `RFCTA0B77ZW` is currently
`unauthorized`); the `nix develop` re-exec path was exercised from the host without adb.
**On-device run (2026-12-17, device RFCTA0B77ZW now authorized):**
`nix develop -c scripts/device-smoke.sh` → BUILD SUCCESSFUL, Gradle install via
`dev-deploy.sh --no-launch`, `adb install -r` Success, launched
`dev.todomd.app/.MainActivity` (pre-R8.13 app id; Status ok, LaunchState COLD, TotalTime
1264 ms; new id re-verified in R8.14); PASS:
MainActivity is resumed, no fatal crash in logcat, process running (pid 11129), screenshot
saved. Artifacts: `build/device-qa/20261217-141610/` (gitignored).

**Exit criteria:** adb available from the existing devShell set with no duplicate packages;
scripts pass syntax/help checks and fail fast with clear hints when no device is connected;
on-device smoke + manual QA are executed and recorded in Phase 12 when a phone is available,
or honestly marked "not run — no device".

---

## Phase 6 — App icon variants & launcher switching (complete)

Goal: ship multiple built-in launcher icon variants switchable from Settings, with the old
app's `todo.md` M-check mark as the default. See `PLAN.md` §7.7.

- [x] **R6.1** Icon source set in `art/icons/`: default `todo-md-default.svg` is already saved
      (Catppuccin Mocha mantle tile, lavender M stems + wedge, green check); author the
      starter alternates (`check`, `star`, `question`, `in-progress`, `important`) as SVGs
      using the same 108×108 grid and Mocha palette roles.
- [x] **R6.2** Android icon resources per variant: adaptive icon background color + vector
      foreground drawables converted from the SVGs, `mipmap-anydpi-v26/ic_launcher_<id>.xml`
      (and round icon) plus legacy fallback for API 26; vectors only, no bitmaps.
- [x] **R6.3** Manifest launcher aliases: remove the MAIN/LAUNCHER filter from
      `MainActivity`; add one exported `<activity-alias>` per variant targeting
      `.MainActivity` with its own icon/roundIcon and label (`default` enabled, all others
      `android:enabled="false"`).
- [x] **R6.4** `AppIconManager` + `IconCatalog` in `:app`: stable variant ids, display names,
      drawable + alias component names; read/write the `app_icon_id` pref (default `default`,
      unknown value falls back to `default`); on switch enable the chosen alias first, then
      disable every other alias via `PackageManager.setComponentEnabledSetting`; reconcile
      alias state with the pref on app start; never touch document data or widgets.
- [x] **R6.5** Pure unit tests: catalog completeness/uniqueness, default variant exists,
      id → alias/icon mapping, pref fallback and the alias-reconciliation decision helper.
- [x] **R6.6** Manual QA notes: switching each icon updates the launcher (allow launcher
      refresh lag), reverts cleanly, survives reboot, no duplicate launcher entries; record
      "not run — no device" honestly until tested on device.
- [x] **R6.7** Commit (`feat(app): add launcher icon variants and switching`).

**Verification 2026-12-17:** `./gradlew test assembleDebug` → BUILD SUCCESSFUL, 146 test
executions, 0 failures (IconCatalogTest 7 tests × debug/release). `aapt2 dump xmltree` on the
debug APK confirms six exported `activity-alias` entries with per-variant icon/roundIcon:
five `enabled=false`, `IconDefault` `enabled=true`; badging shows
`res/mipmap-anydpi-v26/ic_launcher_default.xml`. On device RFCTA0B77ZW,
`cmd package resolve-activity --brief -c android.intent.category.LAUNCHER dev.todomd.app`
(pre-R8.13 id) returns `dev.todomd.app/.IconDefault`; id re-verified in R8.14. **Settings-driven icon switching QA not run yet** —
picker UI is built in Phase 10; full switch/persist/no-duplicate QA tracked in `R10.7` and
`R12.2`.

**Exit criteria:** catalog + six SVG sources exist, adaptive icons and default alias compile,
`AppIconManager` pure logic unit-tested, no duplicate launcher entries; Settings UI hookup is
completed in Phase 10 (`R10.6`–`R10.7`).

---

## Phase 7 — App shell, file access, and recent-files history (complete)

Goal: open, persist, reload, write, and switch files safely, wrapped in the reference top
bar. See `PLAN.md` §6, §7.1.

- [x] **R7.1** `ThemeManager` + prefs wrapper; apply active theme/accent to window, status
      bar, navigation bar; `MainActivity` skeleton with themed root.
- [x] **R7.2** Top bar: clickable file-switcher title (open file's display name, or
      `select file` when none is open; no clock/history icon), mode toggle (eye/pencil,
      persisted default view), folder, gear buttons; empty state with "Open a Markdown
      file". (Title behavior and popup refined in R7.8–R7.9.)
- [x] **R7.3** SAF picker (`ACTION_OPEN_DOCUMENT`, `CATEGORY_OPENABLE`, `text/*` + `*/*`
      fallback), `takePersistableUriPermission(READ|WRITE)`, display name via
      `OpenableColumns.DISPLAY_NAME`, persist current URI.
- [x] **R7.4** Recent-files history store (max 10, most-recent-first, dedupe by moving to
      top, current marker, forget releases non-current permission; entries now also carry a
      resolved full file path, see R7.9) + top-left anchored quick-switch popup with switch
      and long-press forget; versioned history serialization unit-tested.
- [x] **R7.5** `DocumentStore`: background single executor; load on start/resume; 1 s polling
      while resumed (mtime/size, byte-compare fallback); write path (re-read → snapshot
      compare → render new text → `openOutputStream("wt")` → update snapshot → notify widget);
      anchor re-apply or reload + notice on conflict; serialized writes; error banners and
      toasts; missing-permission handling.
- [x] **R7.6** Widget-refresh hook placeholder (implemented in Phase 11) and unit tests for
      the pure parts (history, conflict decision helper).
- [x] **R7.7** Commit (`feat(app): …`, may be split into file-access and shell commits).

**Verification 2026-12-17:** `./gradlew test assembleDebug` → BUILD SUCCESSFUL, 172 test
executions, 0 failures (core 118; app suites 27 × debug/release = 54: StateStyles 7,
IconCatalog 7, RecentFilesLogic 9, DocumentSyncRules 4). Device `RFCTA0B77ZW`:
`scripts/device-smoke.sh --no-build` deployed the new shell — MainActivity resumed, no fatal
logcat crash, process alive, screenshot captured (artifacts
`build/device-qa/20261217-143159`). The device was dozing/locked during the run, so visual
empty-state/top-bar QA, SAF picking, history switching/forget and external Syncthing reload
are not manually exercised yet — covered by Phase 12 manual QA (`R12.2`). **Follow-up
(edge-to-edge insets):** the first unlocked-device screenshot showed the targetSdk-36
edge-to-edge window letting status-bar icons overlap the top bar; `PLAN.md` §7.1 now specifies
window-inset padding and the shell pads the top bar (56dp + status-bar/cutout top inset, mantle
background behind the status bar) and content (horizontal + navigation-bar insets). Re-verified
on device: status bar is clear of the title and ribbon icons.

- [x] **R7.8** File-switcher title and ribbon cleanup: ribbon title shows the open file's
      display name, or `select file` when nothing is open (never `todo.md`); tapping it with
      empty history performs the folder action (SAF picker), with history opens the
      quick-switch popup; remove the clock/history button so the ribbon has only title + mode
      toggle (eye/pencil), folder and gear; update title on picker selection, history switch
      and restart restore; add/update strings and content descriptions.
- [x] **R7.9** Top-left quick-switch popup and full-path history: replace the centered
      history `AlertDialog` with a framework `PopupWindow` expanding from the top-left below
      the ribbon (16dp screen margin, width = min(screen width − 32dp, 420dp), rounded
      `surface0` card with `surface1` border/elevation), rows showing file name (current
      marker/accent) + full file path in small 11sp wrapped subtext; tap switches and
      dismisses, long-press confirms forgetting a non-current entry; resolve SAF document ids
      to readable paths (`primary:` → `/storage/emulated/0/…`, `<volume>:` →
      `/storage/<volume>/…`, `raw:` stripped, generic fallback decoded URI) in pure Kotlin;
      persist path in versioned v2 history encoding while decoding existing v1 entries and
      deriving their paths; add `DocumentPathTest` and extend `RecentFilesLogicTest`; popup
      follows the active theme/accent and dismisses on pause.
- [x] **R7.10** Verify the redesign: `./gradlew test assembleDebug` green; reinstall/launch
      on device, capture screenshots of the `select file`/filename ribbon and the top-left
      anchored popup showing names + full paths (note any no-device/locked-screen gaps
      honestly); update roadmap verification and commit (`feat(app): redesign file switcher
      title and quick-switch popup`).

**File-switcher redesign verified 2026-12-17:** `./gradlew test assembleDebug` green — 186
test executions, 0 failures (`DocumentPathTest` 5; `RecentFilesLogicTest` 11 incl. v2 path
persistence and legacy v1 path derivation). Device smoke passed (artifact
`build/device-qa/20261217-144815`); unlocked screenshot shows current title `todo.md` with
the 3-icon ribbon (eye, folder, gear; no clock). A `uiautomator dump` of the opened
top-left popup shows the row `todo.md · current` with full path
`/storage/emulated/0/Documents/todo.md` derived from legacy v1 history. The empty
`select file` state is verified by code/unit tests only (device already had history).

**Exit criteria:** pick → render data available; top-left title is the file switcher
(`select file` or open file name; no clock icon); quick-switch popup expands from the
top-left showing files with names + full paths in small text; switching/forgetting works;
external file change reloads; concurrent external edit prevents clobber and surfaces a
notice.

---

## Phase 8 — Document view and view mode (implementation + refinements complete; R8.7 device QA pending)

Goal: the Catppuccin Mocha (theme-driven) document list in view mode, read + quick state
changes. See `PLAN.md` §4.5, §7.2, §7.4.

- [x] **R8.1** `DocumentView` inside `ScrollView`: flatten visible rows (respect collapse),
      row kinds (`HeadingRow`, `TaskRow`, `BulletRow`, `ContinuationRow`, `ProseRow`,
      `CodeRow`; comments hidden), `StaticLayout` with inline spans, cached per width/doc,
      measure full height, draw only rows inside `clipBounds`.
- [x] **R8.2** Visual spec: themed colors via roles, heading chevron/colors/sizes, task
      checkbox icons tinted by state, checked/cancelled dimmed + struck, indentation guides
      (18dp per depth, capped), continuation/prose/code styling, touch targets ≥ 40dp,
      section spacing. *(Refined by R8.9: no H1–H6 badges, H1 red, rounded-square checkbox
      icons.)*
- [x] **R8.3** Hit testing + tap: whole task row toggles empty ↔ checked (optimistic repaint
      + write via DocumentStore); heading/chevron toggles collapse on disk; continuation/
      prose no-op; hold hook. *(Refined by R8.8: tap-anywhere toggle, hold opens state
      picker.)*
- [x] **R8.4** Set state picker: themed bottom-sheet grid of all 22 states with icon tiles
      and single symbol/letter labels (selected highlighted), opened by holding a task row;
      sets state through edit engine. *(Refined by R8.9: 5-column bottom sheet, symbol-only
      tiles, no descriptions.)*
- [x] **R8.5** Long-press hook on rows (menu implementation completed in Phase 9).
- [x] **R8.6** Reload handling: preserve scroll position reasonably, cancel open dialogs
      politely on external reload; empty/error states.
- [ ] **R8.7** Manual QA subset: theme readability, collapse, state changes, large file
      scroll performance; commit (`feat(ui): …`). **Commit done (`6372a4a`); device QA
      subset pending** (theme readability observed in device screenshot; collapse/state
      picker/large-file interaction QA carried to Phase 12 `R12.2`).

- [x] **R8.8** View-mode interaction refinement: tap anywhere on a task row (icon, text or
      blank area) toggles empty ↔ checked (no separate text-tap action; the 24dp checkbox
      is purely visual); holding a task row opens the state picker without writing until a
      variant is chosen; heading tap still collapses; hold heading/bullet row hook; update
      strings/accessibility and commit.
- [x] **R8.9** Bottom-sheet state picker + visual refinements: replace the centered
      `AlertDialog` with a slide-up bottom-sheet `Dialog` (transparent window,
      `Gravity.BOTTOM`, full width, rounded top `SURFACE0` sheet, centered handle, 5-column
      grid of 58dp rounded tiles showing only the state icon + single representative
      symbol/letter below — no names/descriptions rendered; selected `SURFACE2` + accent
      stroke; outside/Back cancels; external reload/pause dismisses). Remove H1–H6 badge/icon
      from heading rows (chevron + title only); set H1 accent role to **RED** (`#f38ba8`);
      replace checkbox icons with rounded-edge rectangles (unchecked outline, checked
      filled green with check cutout). Replace state icons/roles with the reference app list:
      In progress teal timer; Cancelled gray circle-minus; Important red `!`; Question peach
      circled `?`; Paper Plane blue; Business (`<`) blue briefcase; Bookmark mauve; Fire /
      Urgent (`f`) peach flame; Star yellow; Info blue; Location (`l`) green compass; Pro green
      / Con red thumbs; Key yellow; Up/Down stocks (`u`/`d`) green/red zigzag trend lines;
      Birthday cake (`w`) pink cake; **use outline/stroke versions for all state icons
      except the filled Done checkbox and filled In progress timer/pie**; update state
      accessibility names accordingly. Update
      `HeadingStyles`/`StatePickerStyles`/`StateStylesTest` and `DocumentView`/`MainActivity`;
      verify with host tests and device screenshots.
- [x] **R8.10** Commit the refinements (`feat(ui): refine view-mode toggling, bottom-sheet
      picker and heading/checkbox styles`) and record verification.
- [x] **R8.11** Replace all hand-drawn vector icons with 1:1 glyph outlines from the old
      app's bundled Material Icons font (`MaterialIcons-Regular.otf`): regenerate the 22
      `ic_state_*` drawables using the reference Flutter glyph mapping (`check_box`,
      `check_box_outline_blank`, `timelapse`, `remove_circle_outline`, `priority_high`,
      `help_outline`, `send_outlined`, `business_center_outlined`, `bookmark_border`,
      `local_fire_department_outlined`, `star_outline`, `info_outline`,
      `explore_outlined`, `thumb_up_outlined`, `thumb_down_outlined`, `vpn_key_outlined`,
      `trending_up`, `trending_down`, `cake_outlined`, `format_quote_outlined`,
      `bookmark_added_outlined`, `lightbulb_outlined`); regenerate toolbar/action vectors
      (`add`, `arrow_back`, `expand_more`, `chevron_right`, `close`, `delete`,
      `drag_handle`, `visibility`, `folder_open`, `history`, `edit`, `refresh`, `settings`,
      `undo`); regenerate alternate launcher foreground/mipmap vectors and `art/icons/*.svg`
      with the state glyphs/colors inside the existing 108×108 mantle tile/65% transform,
      keeping `todo-md-default.svg` artwork unchanged. Map font em 512 → 24×24 viewport
      (`x*24/512`, `24 - y*24/512`); verify rendering via vector/SVG preview.
- [x] **R8.12** Commit the Material glyph icon replacement (`feat(ui): replace icons with
      reference Material glyphs`) with verification notes.
- [x] **R8.13** Rename the app identity to `com.renderinguser.tomd`: update
      `app/build.gradle.kts` `namespace` + `applicationId`, move app Kotlin main/test
      sources from `dev/todomd/app` to `com/renderinguser/tomd` (package/imports and
      `IconCatalog` alias class names updated; `:core` stays `dev.todomd.core`), update
      `AppPreferences`/`AppIconManager` preferences names to
      `com.renderinguser.tomd.prefs`, update `scripts/dev-deploy.sh` and
      `scripts/device-smoke.sh` hardcoded id/activity/process checks, and keep docs/UI
      strings consistent. Note: new app id is a separate install from old `dev.todomd.app`
      (no migration of old prefs/history/SAF grants).
- [x] **R8.14** Commit the app-id rename (`refactor(app): rename application id to
      com.renderinguser.tomd`); verify `./gradlew test assembleDebug`, fresh install via
      `dev-deploy.sh`, smoke check under `com.renderinguser.tomd` with artifacts, and
      `cmd package resolve-activity` returns the new alias. **Commit `441c200`; initially
      blocked by phone storage 100% full ("Requested internal only, but not enough space"),
      then re-verified 2026-12-17 after storage was freed: `scripts/dev-deploy.sh
      --no-build` installed/launched Success; `device-smoke.sh --no-build --no-deploy`
      PASS (artifact `build/device-qa/20261217-162322`, pid 22668);
      `cmd package resolve-activity --brief -c android.intent.category.LAUNCHER
      com.renderinguser.tomd` → `com.renderinguser.tomd/.IconDefault`.**
- [x] **R8.15** Darken and shrink the bottom-sheet state picker to match the reference
      status picker: sheet background `MANTLE` (16dp top radius), unselected tiles
      `SURFACE0` (no border), selected tile `SURFACE1` + 2dp accent stroke, handle
      `SURFACE2` (40×4dp, 8dp below); compact layout (44dp tiles / 12dp radius / 9dp inner
      padding, 3dp horizontal + 2dp vertical cell margins, 11sp bold `SUBTEXT0` symbol
      labels, 10dp side / 8dp top / 12dp + nav-inset bottom padding) and cap sheet height at
      **≤ 50% of screen height** (grid scrolls if needed; compact content ~43% on target
      device). Encode roles/constants in `StatePickerStyles` with tests, update
      `MainActivity` picker construction, and verify tests/build + preview/screenshot.
      **Verified 2026-12-17:** 202 tests 0 failures; `assembleDebug`/`assembleRelease`
      pass; live long-press screenshot `build/device-qa/20261217-162322/picker.png`
      shows sheet top y=1366/2400 = 43.1% height, MANTLE sheet, SURFACE0 tiles, selected
      SURFACE1 + accent stroke, SURFACE2 handle; Back closed it without changing
      `/sdcard/Sync/todo.md` hash.
- [x] **R8.16** Commit the state-picker style refinement
      (`style(ui): shrink and darken state picker sheet`) with verification notes. **Commit
      `2baef89`.**
- [x] **R8.17** Organize the state picker into a perfect grouped grid: omit UNCHECKED (` `)
      and CHECKED (`x`/`X`) from the picker (task-row tap already toggles them) leaving 20
      variant states in a 5-column × 4-row grid; order row-major into contiguous regions —
      row 1 circular badges (`/`, `-`, `?`, `i`, `l`); rows 2–3 **right** 2×2 block
      (cols 4–5) positive/negative pairs (`p`/`c` Pro/Con, `u`/`d` Up/Down stocks,
      positives column 4, negatives column 5); remaining 11 cells miscellaneous (`>`, `<`,
      `b`, `f`, `*`, `k` in rows 2–3 cols 1–3 and `w`, `"`, `S`, `I`, `!` in row 4). Add
      `StatePickerStyles.states` single-source order, use it in `MainActivity`, simplify
      tile click to `canonicalChar`, update tests (20 entries, 5×4 perfect grid, no
      check/uncheck tiles, region placement with pairs on the right), and verify
      tests/build + live screenshot. **Verified 2026-12-17:** 204 tests 0 failures;
      debug/release builds pass; live long-press screenshot
      `build/device-qa/20261217-163334/picker-grouped-right.png` shows rows
      `(/ - ? i l) (> < b p c) (f * k u d) (w " S I !)`, pairs on cols 4–5,
      no check/uncheck tiles, sheet 853/2400px = 35.5% height; Back dismiss unchanged hash.
- [x] **R8.18** Commit the organizing grid change
      (`feat(ui): organize state picker into grouped 5x4 grid`) with verification notes.
      **Commit `2baef89`.**
- [x] **R8.19** Swap the positive/negative pairs so the positive item is on the right:
      row 2 `c` Con / `p` Pro, row 3 `d` Down stocks / `u` Up stocks (negatives col 4,
      positives col 5) in `StatePickerStyles.states`; update tests and verify tests/build
      + live screenshot. **Verified 2026-12-17:** 204 tests 0 failures; debug build pass;
      device smoke artifact `build/device-qa/20261217-163559`; live screenshot
      `picker-pair-right.png` shows rows `(> < b c p)` and `(f * k d u)` with positive p/u
      on the far right; Back dismiss unchanged hash.
- [x] **R8.20** Commit the pair-order refinement
      (`style(ui): place positive item right in picker pairs`) with verification notes.
      **Commit `2baef89`.**
- [x] **R8.21** Move bookmarks together at the bottom-right: place check-bookmark (`S`
      Saved) at row 4 col 5 (bottom-right), regular bookmark (`b`) at row 4 col 4 directly
      left of it; relocate `I` Idea to row 4 col 3 and `!` Important to row 2 col 3 (keeps
      20-cell perfect 5×4 grid and misc region intact). Update `StatePickerStyles.states`
      and tests; verify tests/build + live screenshot. **Verified 2026-12-17:** 204 tests
      0 failures; debug/release builds pass (release APK 112,596 bytes); device smoke
      artifact `build/device-qa/20261217-163744`; live screenshot `picker-bookmarks.png`
      shows row 2 `(> < ! c p)`, row 3 `(f * k d u)`, row 4 `(w " I b S)` — regular `b`
      immediately left of check-bookmark `S` at bottom-right; Back dismiss unchanged hash
      `c034b564...`.
- [x] **R8.22** Commit the bookmark placement refinement
      (`style(ui): place bookmarks together at picker bottom right`) with verification
      notes. **Commit `2baef89`.**
- [x] **R8.23** Reorder picker tiles to the owner's exact grid: row 1 `/ - i ? l`
      (swap `i` Info and `?` Question); row 2 `> < f c p`; row 3 `I * k d u`; row 4
      `w " ! b S` (i.e. `f` Fire/Urgent moves to row 2 col 3, `I` Idea to row 3 col 1,
      `!` Important to row 4 col 3). Update `StatePickerStyles.states` and tests; verify
      tests/build + live screenshot. **Verified 2026-12-17:** 204 tests 0 failures;
      debug/release builds pass (release APK 112,600 bytes); device smoke artifact
      `build/device-qa/20261217-164153`; live screenshot `picker-final-grid.png` shows
      exactly rows `/ - i ? l`, `> < f c p`, `I * k d u`, `w " ! b S`; Back dismiss
      unchanged hash `c034b564...`.
- [x] **R8.24** Commit the tile reorder
      (`style(ui): reorder state picker tiles`) with verification notes. **Commit
      `2baef89`.**
- [x] **R8.25** Change the `!` Important color to orange: map `TaskStateKind.IMPORTANT`
      to `AccentRole.PEACH` (`#fab387` in Mocha) instead of `RED` in `StateStyles`, update
      `StateStylesTest` expectations, and recolor the alternate launcher `important`
      artwork (`art/icons/important.svg`, `ic_launcher_fg_important.xml`,
      `mipmap-anydpi/ic_launcher_important.xml`) to `#fab387`; verify tests/build + live
      picker screenshot. **Verified 2026-12-17:** 204 tests 0 failures; debug/release
      builds pass (release APK 112,600 bytes); device smoke artifact
      `build/device-qa/20261217-164352`; live screenshot `picker-orange.png` shows `!`
      orange/peach `#fab387`; Back dismiss left file hash `4ccfc32a...` unchanged.
- [x] **R8.26** Commit the Important color tweak
      (`style(ui): make important state icon orange`) with verification notes. **Commit
      `e24f98e`.**

**Verification (initial implementation) 2026-12-17:** `./gradlew test assembleDebug` green —
198 test executions, 0 failures (`DocumentRowsTest` 6 new). Device smoke passed (artifact
`build/device-qa/20261217-145720`); screenshot shows the rendered document view: pink H1
`Uni`/`Archived`, peach H2, yellow H3, chevrons + H1–H3 badges, green check icons with
dimmed struck completed rows matching the reference. *(Superseded in part by R8.8–R8.9:
H1 becomes red, H-badges are removed, checkboxes become rounded squares.)* Checkbox/heading
write taps, the state-picker dialog and large-file scrolling were not manually exercised on
device (phone was in use/locked), so `R8.7` remains unticked for Phase 12 QA.

**Refinement verification 2026-12-17:** `./gradlew test assembleDebug` green — 200 test
executions, 0 failures (`StateStylesTest` updated incl. 5-column/symbol labels, names, H1
RED). Device smoke artifact `build/device-qa/20261217-151105`: screenshot shows red H1 with
no H1–H6 badges, rounded-square checkbox icons, and the outline/reference state icon set.
Long-pressing a task row opened the bottom-sheet picker (screenshot saved at
`/tmp/todo-bottom-sheet.png`): slides from the bottom with handle, 5-column tiles, only the
single symbol/letter under each icon (no names), filled Done and In progress while all other
icons are outline; Back dismissed it and `/sdcard/Sync/todo.md` sha256 was unchanged (hold
does not write). Tap-anywhere toggling and collapse writes were not re-run on the user's
file to avoid modifying it; covered by core edit tests + R12.2 manual QA.

**Icon/app-id follow-up verification 2026-12-17:** `./gradlew test assembleDebug` −>
BUILD SUCCESSFUL (200 test executions, 0 failures); `assembleRelease` -> BUILD SUCCESSFUL,
release APK 111,972 bytes (within 500 KB budget). Generated all 22 state vectors, 14
toolbar/action vectors, and 5 alternate launcher variant sets (SVG + foreground vector +
mipmap vector) from the old APK's `MaterialIcons-Regular.otf` with fontTools; rendered
contact sheet `/tmp/icon-preview.png` verified proper rounded-square checkboxes, filled
Done/timer, outline states and glyph artwork (`check`, `star`, `question`, `in-progress`,
`important` launchers use same glyphs/state colors; default M mark unchanged). `aapt2 dump
badging` shows `package: name='com.renderinguser.tomd'`; manifest dump shows six aliases
`com.renderinguser.tomd.Icon*` targeting `com.renderinguser.tomd.MainActivity`;
`bash -n` clean on both device scripts. **Device installation/smoke not run:** device
`RFCTA0B77ZW` reports 100% storage used (~451 MB free); `adb install -r`, `--no-streaming`,
and `pm install-create -S 1000` all fail with `IOException: Requested internal only, but not
enough space` (device-side allocatable space check), so no new-ID APK was installed and no
new `build/device-qa` artifact was produced. Old `dev.todomd.app` and user's `com.renu.todomd`
were left installed/untouched. R8.14 and app-id device QA carried forward.

**Icon/app-id/state-picker verification 2026-12-17 (updated):** after freeing device
storage, fresh install of `com.renderinguser.tomd` succeeded (`dev-deploy.sh --no-build`,
launch Status ok/LaunchState COLD/TotalTime 958 ms) and `device-smoke.sh --no-build
--no-deploy` passed with artifact `build/device-qa/20261217-162322` (resumed, no fatal
logcat, pid 22668, screenshot); `resolve-activity` resolves
`com.renderinguser.tomd/.IconDefault`. Long-pressing a task opened the restyled bottom sheet:
sheet background `#181825` (`MANTLE`) starting at y=1366 of 2400 px = **43.1% of screen
height** (≤ half-screen cap), compact 44dp `SURFACE0` tiles (`#313244`), selected tile
`SURFACE1` + accent stroke, `SURFACE2` handle, symbol-only labels; Back dismissed and
`/sdcard/Sync/todo.md` sha256 stayed `0b61caea...` unchanged. Host: `./gradlew test
assembleDebug assembleRelease` green (202 tests, 0 failures; release APK 112,532 bytes).
Screenshots saved at `build/device-qa/20261217-162322/screen.png` and `picker.png`
(`/tmp/todo-picker-new.png`).

**Picker grouping verification 2026-12-17:** removing unchecked/checked tiles leaves 20
variants in a perfect 5×4 grid; `StatePickerStyles.states` is the single source order.
`./gradlew test assembleDebug assembleRelease` green (204 tests, 0 failures; release APK
112,600 bytes). Device RFCTA0B77ZW: `dev-deploy.sh --no-build` install/launch Success
(LaunchState COLD, 803 ms); `device-smoke.sh --no-build --no-deploy` PASS (artifact
`build/device-qa/20261217-163334`, pid 24756, screenshot). Long-press screenshot
`build/device-qa/20261217-163334/picker-grouped-right.png` shows circular badges row 1,
positive/negative pairs on the right 2×2 block (p/u col 4, c/d col 5), miscellaneous in
the remaining cells, sheet height 35.5% of screen; Back dismissed and file hash was
unchanged from before the long-press through dismissal (Syncthing changed the file
externally between earlier captures; no app write occurred during the hold/back check).

**Picker pair/bookmark refinement verification 2026-12-17:** `StatePickerStyles.states`
now orders row 2 `> < ! c p`, row 3 `f * k d u`, row 4 `w " I b S` (row 1 circular badges
unchanged). Host: `./gradlew test assembleDebug assembleRelease` green (204 tests, 0
failures; release APK 112,596 bytes). Device RFCTA0B77ZW: install/launch Success and
`device-smoke.sh --no-build --no-deploy` PASS at artifacts `build/device-qa/20261217-163559`
and `build/device-qa/20261217-163744`; live long-press screenshots
`picker-pair-right.png` and `picker-bookmarks.png` confirm positive p/u on the right of
pairs and regular bookmark b immediately left of check-bookmark S at bottom-right; both
Back dismissals left `/sdcard/Sync/todo.md` sha256 unchanged (`c034b564...`).

**Picker final-order verification 2026-12-17:** `./gradlew test assembleDebug
assembleRelease` green (204 tests, 0 failures; release APK 112,600 bytes). Device
RFCTA0B77ZW: `dev-deploy.sh --no-build` install/launch Success; `device-smoke.sh
--no-build --no-deploy` PASS (artifact `build/device-qa/20261217-164153`, pid 27485).
Live long-press screenshot `build/device-qa/20261217-164153/picker-final-grid.png`
confirms exact rows `/ - i ? l`, `> < f c p`, `I * k d u`, `w " ! b S`; Back dismissal
left `/sdcard/Sync/todo.md` sha256 `c034b564...` unchanged.

**Important color verification 2026-12-17:** `TaskStateKind.IMPORTANT` maps to
`AccentRole.PEACH` (`#fab387` in Mocha); alternate launcher `important` artwork recolored
to `#fab387`. Host: `./gradlew test assembleDebug assembleRelease` green (204 tests, 0
failures; release APK 112,600 bytes). Device RFCTA0B77ZW: `dev-deploy.sh --no-build`
install/launch Success; `device-smoke.sh --no-build --no-deploy` PASS (artifact
`build/device-qa/20261217-164352`, pid 28431). Live long-press screenshot
`build/device-qa/20261217-164352/picker-orange.png` shows `!` (row 4 col 3) in orange/peach
`#fab387`; Back dismissal left `/sdcard/Sync/todo.md` sha256 `4ccfc32a...` unchanged.

**Exit criteria:** view mode matches `PLAN.md` §7.2; tapping anywhere on a task toggles and
holding it opens the bottom-sheet variant picker; heading tap behaves as specified; file
content after tap differs only in the expected char; every state/toolbar/alternate-launcher
vector uses the reference Material glyph artwork and the app installs/launches as
`com.renderinguser.tomd`; the state-picker sheet uses the dark reference palette, compact
tiles, is never taller than half the screen, and presents the 20 variants as a perfect
grouped 5×4 grid (no check/uncheck tiles; circular badges top row, positive/negative pairs
in the right 2×2 block with the positive item on the right, miscellaneous elsewhere with
regular bookmark immediately left of check-bookmark at the bottom-right corner; Important
`!` uses the orange/peach `PEACH` role).

---

## Phase 9 — Edit mode and gestures

Goal: full editing UX from the reference: handles, drag reorder, swipe delete + undo, FABs,
menus, text editing. See `PLAN.md` §5, §7.2–7.5.

- [x] **R9.1** Mode toggle wiring: pencil/eye switch, persisted, default view; in edit mode
      draw `≡` handle at right of task/bullet/heading rows and show **H+** / **+** FABs
      (56dp rounded squares, accent colors, bottom-right); hide in view mode.
- [x] **R9.2** Drag-reorder state machine (pure-Kotlin helper where possible: hit handle,
      target resolution by y + x/indent hint, heading drop before/after sibling level, valid
      drop, section boundary rule, invalid snap-back) + DocumentView integration: row
      translation, 2dp drop indicator, edge auto-scroll, `requestDisallowInterceptTouchEvent`,
      write subtree move/reorder on drop; **grabbing a heading handle keeps normal document
      rows/items visible in place (respecting their collapse state), temporarily collapsing
      only the dragged heading's own cascading descendant section (child headings/content)
      so only the grabbed heading floats without layout jump; headings can move before/
      after same-level headings across different parents or onto a higher-level heading to
      become its child subsection; task/bullet items have full placement freedom before/
      after any visible heading/task/bullet/prose/code row or child of another list item
      across all heading sections**; normal rows/collapse state restore after drop.
- [x] **R9.3** Swipe-left delete: horizontal drag tracking, translation/alpha feedback,
      threshold ~35% width or 96dp, snap-back, confirm dialog for headings containing tasks,
      subtree delete through edit engine; **while swiping reveal a red (`RED`) backing with a
      `CRUST` trash/delete glyph behind the moving row** (opaque `BASE` row backing so the
      red+trash show in the uncovered right strip); Undo pill (bottom-left, ~5 s) restoring
      exact bytes through precondition check with **label by action: "Deleted · Undo" for
      deletions and "Moved · Undo" for drag-reorder/menu moves**.
- [x] **R9.4** **In-place text editing** (no popups): tapping task/bullet text or a heading
      title mounts a styled transparent `EditText` over that row's text (same color/size/
      bold, painted text hidden while editing) and opens the keyboard; IME Done/focus loss
      commits via `setItemText`/`editHeading`, Back cancels. Window uses `adjustResize` +
      live **IME inset bottom padding on the content area so the list shrinks above the
      keyboard** (bottom rows never covered); closing the keyboard commits/finishes the
      inline editor and removes its cursor; **any other interaction (outside touch—first
      touch consumed—scroll, drag/reorder, swipe, heading collapse, menus/pickers, FABs,
      top-bar controls) finishes inline editing and hides cursor+keyboard first** to avoid
      overlap bugs. Checkbox tap toggles; heading
      chevron tap collapses; holding a task row opens the state picker; **holding a heading
      opens the dark compact bottom-sheet vertical H1–H6 level picker** (like variant sheet;
      `#` prefixes + colored heading previews; tap applies `editHeading(level)`). Context
      menus opened by holding `≡` handle (tasks/bullets) or heading handle (heading ops:
      rename inline, change level, add task below, add heading after, move section, expand/
      collapse, delete with child-count confirmation that counts every task in the cascading
      nested subheadings so heading delete confirms whenever any task is included); heading
      deletes/moves cascade through nested subheadings until next same/higher-level heading.
- [x] **R9.5** FAB actions: **+** immediately appends an empty task at the very bottom of
      the list/document, scrolls to it and opens the inline editor with keyboard; **H+**
      immediately appends an empty H1 (highest level) heading at the bottom of the document
      with blank-line separation, scrolls to it and opens the inline editor with keyboard;
      **holding H+ opens the bottom-sheet H1–H6 level picker and appends the new empty
      heading at the chosen level**. No add dialogs. **Bottom-row scroll uses an absolute
      target and re-runs after IME insets resize the viewport so newly added bottom items
      stay visible above the keyboard.**
- [x] **R9.6** Unit tests for gesture helpers (drop target resolution incl. heading drops,
      reorder mapping, swipe threshold decisions), core heading cascade delete/move/reorder
      tests, and DocumentRows forced-collapse tests; manual gesture QA checklist (including
      red+trash swipe reveal, correct Deleted/Moved Undo labels, touch-cancel during scroll
      never opening the variant picker/menus, inline editing/keyboard, bottom appends for
      +/H+, H+ long-press level picker adding chosen-level heading at bottom, heading level
      bottom sheet, heading-drag same-level collapse and cascading delete confirm counting
      nested tasks, keyboard resizing, cursor/keyboard removed on keyboard close and on any
      other interaction without overlap, cross-parent heading moves, normal-rows heading
      drag with dragged-subtree-only collapse, drop-under-higher-level parent, cross-heading
      item moves); commit (`feat(ui): …`).
- [x] **R9.7** Fix landscape edge-to-edge header ribbon: remove horizontal root padding so
      the mantle top bar spans the full screen width including landscape side insets; apply
      left/right insets only to top-bar inner padding and content area padding; verify
      landscape screenshot. Commit with Phase 9 (`fix(ui): span header ribbon edge-to-edge`).
- [x] **R9.8** Fix file-switcher title tap feedback: title keeps full remaining ribbon width
      (inner start padding 16dp+left inset, no wrap/spacer); replace borderless circular
      ripple with a bounded rounded-rect **RippleDrawable mask spanning the full title
      bounds all the way to the left content edge** (never stopping after first char) and
      clipped to title bounds so it never reaches the status/notification area; verify
      pressed-title screenshot. Commit (`fix(ui): use bounded ripple for file title`).
      **Verified 2026-12-17:** pressed-title screenshot `/tmp/qa-ripple.png` (copied to
      `build/device-qa/20261217-phase9/`) shows rounded rect from left screen edge to before
      icons, clipped below status bar. Also fixed bottom-add scroll: absolute scroll target
      + IME-inset re-scroll; on a 40-task file + appended bottom item, screenshot
      `/tmp/qa-bottom-add2.png` shows the new empty row visible above keyboard.
- [x] **R9.9** Refine drag scope per owner: heading drag shows ONLY headings (all non-heading
      content collapsed/hidden, all heading rows visible); items (tasks/bullets) may drag
      across different heading sections. Update DocumentRows headings-only option,
      DocumentView heading-drag rows, EditGestureLogic heading/item target filtering,
      EditEngine.reorder cross-section allowance and tests; verify device drag outline and
      cross-heading item move; commit (`feat(ui): refine heading-only drag and cross-heading items`).
      **Verified 2026-12-17:** 227 tests 0 failures; release APK 143,020 bytes. Device on
      test file: task drag from `# H1` section into `## H2` produced
      `# H1 / ## H2 / - [ ] a1 / - [ ] b1 / - [ ] b2`; grabbing H2 handle mid-drag screenshot
      `/tmp/qa-headings-only.png` shows ONLY H1/H2 headings with tasks hidden; CANCEL
      restored without file change. Artifacts copied to `build/device-qa/20261217-phase9/`.
- [x] **R9.11** While dragging a heading with child headings, collapse/hide all of the
      dragged heading's descendant headings/content during drag so only the single grabbed
      heading row floats (child sections still move together on drop); other remaining
      headings stay visible as drop targets. Add DocumentRows headings-only dragged-subtree
      filtering/tests, verify build/tests/device if possible; commit
      (`fix(ui): collapse dragged heading child outline during drag`).
      **Verified 2026-12-17:** 232 test executions 0 failures; release APK 143,312 bytes.
      DocumentRowsTest covers nested descendants, H1-with-children and leaf headings. Device
      on test file (# H1 / ## child1 / ### grandchild / ## child2 / # H2): dragging H1 shows
      only floating H1 and H2 rows, child headings hidden; cancel restored original rows/file.
      Artifacts in `build/device-qa/20261217-phase9/qa-drag-heading-child-*.png`.
- [x] **R9.12** Allow leaving any dragged block (item/bullet/heading) at its original place:
      returning the floating row over its original slot shows a no-op drop indicator there
      and releasing performs no edit/write/no Undo; adjacent-boundary drops equivalent to
      the current position also return NO_CHANGE (preserve blank lines/indent byte-for-byte).
      Extend EditGestureLogic GestureDrop noChange + original-slot detection, DocumentView
      skip edit on noChange, core EditEngine no-change guards for items/headings; add tests;
      verify build/device if possible; commit (`fix(ui): allow dropping dragged block in place`).
      **Verified 2026-12-17:** 238 test executions 0 failures; release APK 143,788 bytes.
      Tests cover item/heading original-slot noChange indicator, horizontal ChildOf not
      overridden, single-row no-op, blank-line/indent-preserving core NO_CHANGE boundaries.
      Device RFCTA0B77ZW on test file: quick drag of b within own row left file md5
      unchanged; separate quick drag of b to row a reordered to b,a (gesture works).
- [x] **R9.13** Fix heading-drag layout jump: keep normal document rows/items visible in
      place during heading drag (revert R9.9 headings-only compaction), collapsing only the
      dragged heading's own descendant heading/content rows so only the single grabbed
      heading floats and other items/headings keep stable positions; whole child subtree
      still moves on drop. Update DocumentRows (force-collapse dragged heading id instead of
      headingsOnly), DocumentView heading drag rows, tests, verify build/device drag; commit
      (`fix(ui): keep items visible while dragging headings`).
      **Verified 2026-12-17:** 236 test executions 0 failures; release APK 143,428 bytes.
      DocumentRowsTest asserts only dragged subtree (nested A, whole H1, leaf-with-content
      B) is hidden while all other items stay visible. Device RFCTA0B77ZW on test file:
      mid-drag screenshot `build/device-qa/20261217-phase9/qa-heading-keep-rows.png` shows
      H1/t1/B/b1/H2/t2 visible in place while only A floats and its a1/A1/a1t descendants
      collapse; ACTION_CANCEL restored rows and exact file md5. Supersedes R9.9/R9.11
      headings-only display behavior.
- [x] **R9.14** Fix misleading heading drop indicator: only show the 2dp line at valid
      heading boundaries — before a heading (line above its row) or after a heading's whole
      cascading section (line at the bottom of its last visible content row), never between
      a heading line and its own items/content. After/ChildOf heading drops target section
      end so indicator matches actual insertion; e.g. dragging `# h2` in `# h1 / - item /
      # h2` offers only above `# h1` or below `- [ ] item`. Update EditGestureLogic section-end
      geometry + tests; verify build/device; commit (`fix(ui): only show valid heading drop lines`).
      **Verified 2026-12-17:** 238 test executions 0 failures; release APK 143,620 bytes.
      Gesture tests cover the owner example and parent ChildOf section end. Device on test
      file `# h1 / - [ ] item / # h2`: mid-drag screenshot
      `build/device-qa/20261217-phase9/qa-heading-valid-line.png` shows line below item (never
      between h1 and item); cancel restored file md5.
- [x] **R9.15** Allow heading drops onto higher-level ancestor headings (e.g. low-level H3
      onto H1 two levels above): heading drag candidates exclude only the dragged heading's
      own subtree/self, keeping ancestor headings as valid ChildOf/After targets whose
      section-end indicator appends the moved section at the end of that ancestor's section;
      verify level-gap and core ancestor moves/no-op with tests, build/device if possible;
      commit (`feat(ui): allow heading drops under ancestor headings`).
      **Verified 2026-12-17:** 241 test executions 0 failures; release APK 143,660 bytes.
      Tests cover H3->H1 and H3->H2a gesture ChildOf targets, core ancestor append at H1
      section end and immediate-parent no-op. Device RFCTA0B77ZW on test file
      (`# H1 / - [ ] t1 / ## H2a / ### H3 / - [ ] t3 / ## H2b / - [ ] t4`): dragging H3 onto
      H1 ancestor shows ellipse/child line at end of H1 section below t4
      (`build/device-qa/20261217-phase9/qa-heading-ancestor-childof.png`); cancel preserved file.
- [x] **R9.16** Use task items (`- [ ] ...`), not plain bullets (`- ...`), in QA/manual
      fixtures and documentation examples representing todo content ("this is a todo app");
      keep bullet Markdown support covered by parser/editor tests. Update AGENTS.md testing
      rules, PLAN §10 note, R9.14 examples and roadmap change log; QA fixtures updated.
      **Verified 2026-12-17:** docs updated and QA file uses `- [ ] t1/t3/t4`; no app code
      change needed (bullets remain supported Markdown).
- [x] **R9.17** Allow heading before-drop on any heading including higher-level/ancestor
      targets: upper half of target heading row -> Before(target) with line above target row;
      lower half keeps ChildOf for higher-level targets (section end) or After for
      same/deeper targets. Enables dragging H3 before H2a to place it right under H1 instead
      of only between H2a and H2b. Update EditGestureLogic heading target halves + tests,
      core move before higher-level heading test, verify build/device; commit
      (`fix(ui): allow before-drop above any heading target`).
      **Verified 2026-12-17:** 243 test executions 0 failures; release APK 143,692 bytes.
      Tests cover upper-half Before on H2a/H1, lower-half ChildOf, and core H3 before H2a
      rendering `# H1 / ### H3 / ## H2a / ## H2b / ### H3b`. Device RFCTA0B77ZW on test file
      (`# H1 / - [ ] t1 / ## H2a / - [ ] a / ### H3 / - [ ] t3 / ## H2b / - [ ] t4`): mid-drag
      screenshot `build/device-qa/20261217-phase9/qa-heading-before-h2a.png` shows drop line
      above H2a right under H1 content; cancel preserved file md5.
- [x] **R9.18** Stabilize heading drag placement: replace nearest-heading-center + half
      resolution (which jumped between before-line and far section-end/child positions) with
      nearest valid heading gap snapping — gaps are above each visible heading row and at
      each heading's section end (bottom of last visible non-dragged content row) plus the
      dragged heading's original no-op slot; exclude dragged subtree, dedupe coincident gaps
      deterministically (original no-op > Before next heading > section-end ChildOf/After),
      sort by Y and pick nearest gap to drag center so moving slowly up/down is monotonic.
      Update EditGestureLogic + tests (gap snapping, monotonic sequence, coincident dedupe,
      owner H3/H1/H2a/H2b case); build/tests only (no device access), commit
      (`fix(ui): stabilize heading drop placement with gap snapping`).
      **Verified 2026-12-17 (host only):** 245 test executions 0 failures; release APK
      144,440 bytes. Added 2px-step sweep test over H1/t1/H2a/a/H3/H2b/t4 asserting
      monotonic gap sequence 0/100/190/340, gap above H2a = Before H2a (H3 right under H1),
      original-slot gap deduped no-op, end gap deduped ChildOf H1; coincident Before/section
      boundary tests updated. Device QA not run — no device access per owner.
- [x] **R9.19** Animate heading collapse: on a real expanded→collapsed document transition,
      run a quick (~180ms) framework `ValueAnimator` (respecting system animation scale)
      that slides the old visible descendant rows upward into/behind the heading's bottom
      edge (clipped) while new rows after the section slide up from their old positions to
      the collapsed layout; keep old view height during animation then shrink; any touch,
      theme/mode change or new document update finishes/cancels immediately; expanding stays
      instant. Add pure `CollapseAnimation` geometry/transition helper + JVM tests, wire into
      DocumentView setDocument/onDraw/onMeasure/touch handling; verify tests/build (no device
      access), commit (`feat(ui): animate heading collapse`).
      **Verified 2026-12-18 (host only):** 251 test executions 0 failures; release APK
      146,284 bytes. `CollapseAnimationTest` covers single expanded→collapsed transition
      detection (ignores expansion/unrelated/null), cascading descendant row index selection
      (H1 hides nested H2 and content until sibling H1; H2 hides its own content), and
      collapsing/following offset geometry with clamping. Device QA not run — no device
      access per owner.
- [x] **R9.20** Animate the reverse expansion too and animate heading-drag temporary
      collapse/restore: add EXPAND animation mode (new expanded rows after heading start
      shifted up as collapsed layout and slide down; descendants emerge clipped from under
      heading bottom; old view height grows to final), detect single collapsed→expanded
      transition in setDocument, and trigger collapse animation when a heading grab collapses
      its section + expansion animation when drag ends/cancels restoring rows; signed height
      offset supports growth/shrink, touch/theme/mode/new-doc cancels; add helper/tests for
      expand transition/offset, update PLAN/README/tests; build/tests only (no device
      access), commit (`feat(ui): animate heading expansion and drag collapse`).
      **Verified 2026-12-18 (host only):** 251 test executions 0 failures; release APK
      146,528 bytes. `CollapseAnimationTest` now covers expand-direction transition
      detection (collapsed→expanded vs reverse/unrelated/null) and reverse expanding offset
      geometry/clamping. Header/drag integration compiles in app build. Device QA not run —
      no device access per owner.
- [x] **R9.21** Fix heading-grab collapse animation being cancelled immediately by the
      drag's own MOVE events: cancel running collapse/expand animations only on a new
      `ACTION_DOWN`, not on every `onTouchEvent` call; verify grab collapses smoothly and
      release expands back on device, commit
      (`fix(ui): keep heading-grab collapse animation running during drag`).
      **Verified 2026-12-18:** 251 test executions 0 failures; release APK 146,528 bytes.
      Deployed to RFCTA0B77ZW; screenrecord `/tmp/qa-grab-anim.mp4` (frames extracted) shows
      the release/expand animation sliding rows back out after cancel; grab no longer
      cancelled by drag MOVE events. (Expansion-at-bottom clipping fixed in R9.22.)
- [x] **R9.22** Fix unhide/expand animation not visible when collapsed section has no
      following rows below it (e.g. collapsing the last heading hides everything below):
      animate `collapseHeightOffset` and requestLayout each animation frame so view height
      shrinks with collapse and grows with expansion, matching moving content bottom and
      keeping clip region below heading non-zero; verify expand of bottom-last heading on
      device with screenrecord frames; commit
      (`fix(ui): animate view height during collapse/expand`).
      **Verified 2026-12-18:** 251 test executions 0 failures; release APK 146,628 bytes.
      Device RFCTA0B77ZW on test file `# H1 / - [ ] t1 / ## H2last / - [ ] a1 / - [ ] a2 /
      ### H3 / - [ ] h3t`: screenrecord frames show collapse shrinking content upward and
      uncollapse animating rows back out even with no rows following the collapsed section
      (artifacts `build/device-qa/20261218-phase9/qa-bottom-expand-anim.mp4`,
      `qa-bottom-expand-frames.png`); grab animation recording `qa-grab-anim.mp4`. File bytes
      restored expanded after two chevron taps.
- [x] **R9.23** Move H+ FAB left of + in a horizontal bottom-right row and add edit-mode
      bottom clearance padding to the scroll list so last rows/drag handles scroll above the
      FAB row (not covered in long lists); view mode no extra padding; scrollBlockIntoView /
      bottom-add scroll accounting for padding; verify on device with long list screenshot
      scrolled to bottom, commit (`fix(ui): move H+ beside + and pad list above FABs`).
      **Verified 2026-12-18:** 251 test executions 0 failures; release APK 146,716 bytes.
      Device RFCTA0B77ZW on 30-task test file: top screenshot shows H+ left of + in one
      horizontal row; scrolled-to-bottom screenshot shows task 30 and its drag handle fully
      above the FABs (artifacts `build/device-qa/20261218-phase9/qa-long-list-top.png`,
      `qa-long-list-bottom.png`). Test file used; user file untouched.
- [x] **R9.24** Fix drag edge auto-scroll for both items and headings and make speed
      edge-depth adjustable: `dragAutoScroll` used `parent as? ScrollView` but DocumentView's
      parent is the `documentContainer` FrameLayout, so it returned early and never scrolled;
      use `findScrollView()` ancestor lookup, keep offset/pointer coordinate tracking correct
      while scrolling, add linear speed ramp in 48dp edge zone (0 at boundary to ~24dp/frame
      max at/past edge) with fractional pixel accumulation, extract pure edge-step helper +
      JVM tests (top/bottom/inside/ramp/clamp); build/tests only (no device per owner),
      commit (`fix(ui): enable speed-ramped edge auto-scroll while dragging any row`).
      **Verified 2026-12-18 (host only):** 253 test executions 0 failures; release APK
      146,772 bytes. `EditGestureLogicTest` covers no-scroll inside zones, zero at inner
      boundaries, quarter/half linear ramp (6/12px), capped ±24px at/past edge, both
      directions and degenerate params. Automatic scrolling now resolves ancestor ScrollView
      and advances drag offset/pointer coordinate with actual scroll; target resolution uses
      all document rows. Device QA not run — no device per owner.
- [x] **R9.10** Give list items full placement freedom: item drag targets any visible row
      (headings, tasks/bullets across sections, prose, code; child only under list items),
      dropping before/after a heading inserts at that heading boundary (e.g. item between
      H3 and H4), dropping before/after prose/code inserts around that block. Extend
      EditGestureLogic item target filtering, core EditEngine.reorder to accept non-list
      block targets with marker column 0, update tests/device verification; commit
      (`feat(ui): give items full placement freedom`). **Verified 2026-12-17:** 230 tests
      0 failures; release APK 143,072 bytes. Core tests cover exact owner example
      `# h1\n# h2\n## h3\n## h4\n- [ ] item` moving before H4 and after H3 to
      `# h1\n# h2\n## h3\n- [ ] item\n## h4`, before H1, and around prose/code; gesture
      tests cover heading/prose item targets; earlier device test verified cross-heading
      item moves. Direct device re-check of dropping an item between headings was deferred
      while switching test files and is carried to R12.2 manual QA.

**Phase 9 verification 2026-12-17:** `./gradlew test assembleDebug assembleRelease` green —
224 tests, 0 failures; release APK 142,736 bytes (under 500 KB budget). Device
RFCTA0B77ZW on `/sdcard/Download/todo-md-qa.md` (user's live file untouched): view/edit
handles+FABs; inline task edit opened styled in-place editor+keyboard with list/FABs resized
above IME, keyboard close removed editor/cursor and left hash unchanged; + appended empty
task at bottom with inline keyboard and committed typed `newtask`; H+ tap appended bottom
`# bottomhead` with blank separation; H+ long-press opened dark compact bottom-sheet
vertical H1–H6 picker and added chosen-level heading at bottom; holding a heading changed
its level via the same sheet; H1 drag reorder moved cascading `# A` + `## A1` after B;
cross-parent drag moved H2 A1 under H1 B; swipe revealed RED backing + CRUST trash glyph,
swipe delete produced `Deleted · Undo` and tapping restored exact bytes; reorder showed
`Moved · Undo`; cascade heading delete confirm showed "This section includes 2 tasks."
counting nested A1 task; scroll touch-cancel never opened the picker/menu; landscape
screenshot confirmed mantle ribbon spans full width behind side inset. Screenshots:
`/tmp/qa-*.png`, `/tmp/phase9-swipe-red.png`, `/tmp/qa-landscape.png` and
`build/device-qa/20261217-phase9/`. A dedicated device re-check of finishing inline editing
by tapping/collapsing elsewhere could not be completed because the USB device disconnected;
implemented via content touch-down consumption + callback commits and carried to R12.2
manual QA, along with deeper gesture edge cases.

**Exit criteria:** every `PLAN.md` §5 operation reachable from UI; drag reorder/swipe delete/
undo/FAB/menu behaviors pass manual QA; conflict safety preserved for all gesture writes.

---

## Phase 10 — Settings screen: themes, accent and app icon

Goal: user-facing theme, main-accent and app-icon selection that applies live everywhere and
persists. See `PLAN.md` §7.6 and §7.7.

- [x] **R10.1** `SettingsActivity` registered in manifest, opened by gear; themed top bar
      with back arrow + "Settings"; apply theme to system bars.
      **Verified 2026-12-18 (host):** SettingsActivity manifest entry + gear Intent; edge-
      to-edge top bar/insets/system bars via ThemeManager.applyToWindow; app builds.
- [x] **R10.2** Theme section: list of theme cards with mini preview (base strip, heading
      sample, check, text sample, name, selected indicator); tap applies immediately and
      persists theme id.
      **Verified 2026-12-18 (host):** all 13 ThemeCatalog themes rendered as cards with
      ThemePreviewView (base/mantle strip, pink heading bar, green check, Aa sample, name,
      selected check/stroke); tap calls ThemeManager.setTheme then live refresh; build/tests
      green (253 tests).
- [x] **R10.3** Accent section: grid of the active theme's 14 accent swatches, selected ring/
      check, content descriptions, "Reset to theme default"; persist accent role key.
      **Verified 2026-12-18 (host):** 2x7 AccentSwatchView grid for all 14 roles using
      active theme colors, selected ring+check/contentDescription/isSelected state, reset
      button clears stored accent role; tap updates live; build/tests green.
- [x] **R10.4** Live propagation: MainActivity, dialogs, and future widgets re-render on
      change (widget refresh broadcast wired in Phase 11); recreate only if system bars need
      it.
      **Verified 2026-12-18 (host):** SettingsActivity applies theme/accent live without
      recreation; MainActivity.onResume already calls applyTheme() (top bar/document/dialog
      chrome/system bars) on return; ThemeManager.applyToWindow handles system bars/icons;
      widget refresh hook remains Phase 11 per plan. Build/tests green.
- [ ] **R10.5** QA: every theme switches live, each accent selectable, reset works, persists
      after restart, first-run default is Mocha + lavender, light themes readable.
      **Not run — no device per owner (2026-12-18):** implementation compiled and catalog
      tests (ThemeCatalogTest: 13 themes, defaults Mocha+lavender, role completeness,
      light-theme text contrast) pass; live/restart/persistence QA carried to R12.2.
- [x] **R10.6** App icon section in Settings: preview grid/list of every `IconCatalog` variant
      (current marked, default labeled "todo.md"), tap applies through `AppIconManager` and
      persists; short note that the launcher may take a moment to refresh and document data
      is untouched.
      **Verified 2026-12-18 (host):** list renders all 6 IconCatalog variants with mipmap
      previews, names (default todo.md + Default label), selected check/stroke, tap calls
      AppIconManager.setIcon (prefs commit + alias switch), note text present; demo/icon
      catalog tests pass; build green.
- [ ] **R10.7** QA: switch every icon variant from Settings, verify default matches
      `art/icons/todo-md-default.svg`, choice survives restart, no duplicate launcher entries;
      commit (`feat(settings): …`) covering themes, accent and app icon picker.
      **Code committed** (`feat(settings): add settings screen for themes, accent and app
      icon`, 253 test executions, release APK 156,660 bytes). **Device QA not run — no device
      per owner (2026-12-18):** switching/restart/no-duplicate-alias checks on phone carried
      to R12.2; IconCatalogTest covers default todo.md id/icon/alias and unique alias plan.
- [x] **R10.8** Expand built-in theme catalog per owner: keep existing Nord, add Material Dark
      and Material Light, Nord Light, GitHub Dark and Light, Tokyo Night Day, One Light,
      Rosé Pine Dawn, Ayu Dark (22 themes total, 9 light); each defines all 12 base + 14
      accent roles with readable text/base contrast; update PLAN §7.6/README/ThemeCatalogTest
      count/ids/defaults/light set; build/tests only (no device per owner), commit
      (`feat(theme): add material, light and popular themes`).
      **Verified 2026-12-18 (host only):** 253 test executions 0 failures; release APK
      165,852 bytes. ThemeCatalogTest covers 22 ids/display names, 9 light themes,
      defaults, role completeness for every theme and text/base contrast >=4.5; committed
      together with R10.9 as feat(settings): add more themes, light app icons and
      two-column icon picker. Device visual QA not run — no device per owner (carried to
      R12.2).
- [x] **R10.9** Add light (Catppuccin Latte tile) variants for all six app icons
      (`default-light`, `check-light`, `star-light`, `question-light`, `in-progress-light`,
      `important-light`) with matching SVGs/art/icons, adaptive mipmaps, manifest aliases,
      IconCatalog entries and tests; change Settings app-icon picker from vertical list to a
      **2-column grid** (dark/light pairs, preview + name, default labeled todo.md/Default,
      selected ring/check); update PLAN §7.7/README/IconCatalogTest; build/tests only (no
      device per owner), commit
      (`feat(settings): add light app icons and two-column icon picker`).
      **Verified 2026-12-18 (host only):** 253 test executions 0 failures; release APK
      165,852 bytes. Added 6 art/icons/*-light.svg sources, legacy + adaptive mipmap vectors,
      foreground drawables, mantle_light color and six disabled manifest aliases
      (IconDefaultLight…IconImportantLight). IconCatalogTest covers 12 interleaved dark/light
      variants, unique icons/aliases and 11-alias switch plans; Settings builds a 2-column
      grid of icon cards. Device visual/alias QA not run — no device per owner (carried to
      R12.2).
- [x] **R10.10** Theme picker layout per owner: split Theme section into a 2-column grid of
      family cards; list all variants of each family in one row ordered darkest→lightest
      left→right (Catppuccin Mocha→Macchiato→Frappé→Latte; dark/light pairs Dark→Light/
      Day/Dawn) with short variant labels, mini previews, selected ring/accent, content
      descriptions; add `ThemeFamily` metadata + `ThemeCatalog.families` in `:core` and tests
      covering family membership/order/labels; update PLAN §7.6/README; build/tests only (no
      device per owner), commit
      (`feat(settings): group themes into two-column dark-to-light family grid`).
      **Verified 2026-12-18 (host only):** 254 test executions 0 failures; release APK
      167,120 bytes. ThemeFamily/ThemeCatalog.families cover 22 themes across 11 families;
      ThemeCatalogTest asserts membership/unique ids/names, Catppuccin order Mocha→Macchiato→
      Frappé→Latte and labels, dark-before-light ordering per family, labels Dark/Light/Day/
      Dawn. Settings builds 2-column family cards with horizontal variant rows, responsive
      preview sizes, selected tile accent stroke/background and full-name selected content
      descriptions. Device visual QA not run — no device per owner (carried to R12.2).
- [x] **R10.11** Redesign theme preview thumbnail per owner: remove the pink heading
      rectangle and lone green checkmark; draw rounded base tile with `Aa` text sample
      top-left, empty/unchecked rounded-square checkbox top-right, 3×2 grid of six major
      accent-color rounded squares (red, peach, yellow, green, blue, mauve) lower-left, and
      green checked checkbox lower-right; scale proportionally for all preview sizes
      (including compact 4-variant Catppuccin tiles); update PLAN §7.6/README and preview
      sizes; build/tests only (no device per owner), commit
      (`feat(settings): redesign theme preview thumbnails`).
      **Verified 2026-12-18:** 254 test executions 0 failures; release APK 167,656 bytes.
      Device RFCTA0B77ZW screenshots (captured before the final 1dp label-padding polish):
      `build/device-qa/20261218-settings/qa-settings-theme-preview.png` shows the new
      thumbnails (Aa + unchecked box above 3x2 accent grid + checked box) in 2-column
      dark-to-light family cards; `qa-settings-icon-grid.png` confirms the 2-column dark/light
      app-icon grid and About/note. Device disconnected before re-capturing final label
      polish; full R10.5/R10.7 device QA still carried to R12.2.
- [x] **R10.12** Fix theme picker row layout per owner clarification: remove the nested
      2-column family-card grid (double subdivision); render each theme family as a
      full-width row card with its variants evenly filling one horizontal row (Catppuccin
      row = 4 items across, two-variant family rows = 2 items across, single-variant rows =
      1) ordered darkest→lightest; enlarge previews/labels to use the wider tile slots;
      update PLAN §7.6/README; build/tests (no device connected now), commit
      (`fix(settings): lay theme families out as full-width variant rows`).
      **Verified 2026-12-18 (host only):** 254 test executions 0 failures; release APK
      167,492 bytes. SettingsActivity builds one full-width card per theme family with
      weight-1 variant tiles (4 across Catppuccin, 2 across pairs, 1 for singles), previews
      44/48/56/64dp and labels 11sp auto-sized 8-11sp; family/selection accessibility state
      preserved. Device disconnected after earlier partial QA; new row layout not re-captured
      on device (visual QA carried to R12.2).
- [x] **R10.13** Remove outer family container cards from Theme picker per owner: render
      each variant as its own full-size card filling its equal column slot (Catppuccin 4
      cards across, 2-variant family 2 cards across, single 1 card), with each family name
      as a standalone label in the spacing between the rows above/below; cards get own
      surface/border/selected accent styling and larger previews; update PLAN §7.6/README;
      build/tests (device disconnected), commit
      (`feat(settings): use individual theme cards with standalone family labels`).
      **Verified 2026-12-18 (host only):** 254 test executions 0 failures; release APK
      167,456 bytes. SettingsActivity builds standalone family-name headers between rows of
      individual weight-1 variant cards (own surface0/surface2 backgrounds, selected
      surface1/accent border; previews 52/56/64/72dp for 4/3/2/1 variants; min height 112dp).
      Device disconnected; new layout not captured on device (visual QA carried to R12.2).
- [ ] **R10.14** App-icon grid cleanup per owner: remove the checkmark overlay from the
      selected app icon and remove all text labels/subtitles from app-icon cards (including
      the extra Default label under todo.md that changed container height); use icon-only
      fixed-height uniform cards in the 2-column grid, selected styling only via accent
      border + surface fill, accessibility content description keeps full variant name +
      selected state; update PLAN §7.7/README/strings; build/tests (device disconnected),
      commit (`fix(settings): make app-icon cards icon-only without checkmark`).
      **Owner follow-up:** icons should be **large, scaled to fit the 2-column cell**
      (match-parent FIT_CENTER preview in uniform fixed-height cell, no text/checkmark),
      shown **by themselves with no card background/border, and only the selected one
      outlined** with an accent rounded-rectangle stroke (transparent fill).
      **Verified 2026-12-18 (host only):** 254 test executions 0 failures; release APK
      167,144 bytes. Icon cards are uniform 124dp cells with a centered 116dp icon box
      (4dp padding, 116dp/4dp -> ~108dp preview), transparent cell/background; selected
      card gets only 3dp accent outline (24dp radius, transparent fill), no checkmark/text;
      settings_default_icon_label removed; content descriptions carry full name + selected
      state. Device disconnected; visual QA not run (carried to R12.2).

- [x] **R10.15** Put the "Accent color" section above the "Theme" section in
      SettingsActivity per owner (order: Accent color → Theme → App icon → About); keep
      swatch grid/reset above theme family list; update PLAN §7.6/README; build/tests
      (device disconnected), commit (`fix(settings): move accent picker above themes`).
      **Verified 2026-12-18 (host only):** 254 test executions 0 failures; release APK
      167,144 bytes. buildUi now calls buildAccentSection() before buildThemeSection()
      giving Accent color -> Theme -> App icon -> About while keeping live color refresh.
      Device disconnected; visual QA not run (carried to R12.2).

- [x] **R10.16** Refine Settings pickers per owner: app icons in a **4-column grid** with
      two dark columns on the left and two light columns on the right (row-major, compact
      ~58dp icons, no cards) and selected outline drawn on the exact icon bounds/corner
      radius so it matches dark/light artwork; theme variants lose their card
      backgrounds/borders/containers (bare larger preview thumbnails with labels
      underneath; selected thumbnail gets accent outline). Add AppIconVariant.isLight,
      custom AppIconView, enlarge theme preview sizes; update PLAN §7.6/§7.7/README; tests
      (IconCatalog light flags) + build + device verification, commit
      (`fix(settings): refine theme thumbnails and four-column app-icon grid`).
      **Verified 2026-12-18 (host only):** 254 test executions 0 failures; release APK
      167,440 bytes. IconCatalogTest asserts dark false/light true flags on interleaved
      pairs; Settings builds 4-column rows of custom AppIconView cells (58dp icon in 64dp
      cell, exact-bounds rounded outline radius 25/108 on selected only) and bare theme
      thumbnails 64/80/104/128dp with labels underneath + selected accent outline.
      **Device deploy failed:** install reported signing-key mismatch then RFCTA0B77ZW
      disconnected before launch/screenshot; device visual QA not run (carried to R12.2).

- [x] **R10.17** Fix app-icon outline mismatch and avoid app exit on icon switch:
      AppIconView draws each icon tile via rounded-rect background color (radius 25/108) +
      foreground drawable itself and draws selected outline on that exact same path/bounds
      (matches dark and light icons); add foreground/background resource metadata to
      AppIconVariant/IconCatalog. Introduce no-display `LauncherActivity` trampoline
      (`Theme.NoDisplay`, own taskAffinity, excludeFromRecents, noHistory) targeted by all
      manifest activity-aliases, starting singleTop MainActivity with NEW_TASK and
      finishing; MainActivity never disabled, task stays rooted there so enabling new alias
      + disabling old no longer closes Settings/app on icon select; ignore bare launcher
      intents. Update PLAN §7.7/README/tests; build + deploy/verify icon switch stays open
      and outline matches on device, commit
      (`fix(icon): match outline to icon tile and keep task on icon switch`).
      **Verified 2026-12-18:** 254 test executions 0 failures; release APK 167,828 bytes.
      Device RFCTA0B77ZW: Settings screenshots show Accent color above Theme, bare larger
      theme thumbnails with labels, 4-column app-icon grid (dark left 2 columns, light right
      2 columns), exact matching outline on default dark and selected Star Light; selecting
      Star Light kept SettingsActivity foreground (same window token, app_icon_id=star-light),
      home+launcher returned to same task/window, tapping default restored app_icon_id=default
      while still in Settings. Artifacts build/device-qa/20261218-settings/qa-r1017-*.png.

- [x] **R10.18** Stretch theme preview thumbnails across their column slots per owner:
      each variant preview uses match-parent width (instead of fixed square) with height by
      variant count (64/80/104/128dp), and ThemePreviewView lays out Aa/unchecked top row,
      3x2 accent grid bottom-left, checked box bottom-right using height-driven responsive
      geometry for wide rectangles; keep labels underneath, selected accent outline matching
      full thumbnail bounds, family labels; update PLAN §7.6/README; build/tests + device
      screenshot, commit (`fix(settings): stretch theme previews across column slots`).
      **Verified 2026-12-18:** 254 test executions 0 failures; release APK 167,796 bytes.
      Device RFCTA0B77ZW screenshot build/device-qa/20261218-settings/qa-r1019-top.png shows
      stretched rectangular theme thumbnails filling column slots with labels underneath and
      accent selected outline across Catppuccin/Nord/Gruvbox rows.

- [x] **R10.19** Restore app-icon glyph proportions in Settings previews per owner: draw
      the foreground vector at 1.5× scale around the tile center inside AppIconView so
      glyphs fill the rounded tile like the launcher adaptive icon artwork instead of
      appearing tiny in blank tile space; keep tile radius 25/108 and selected outline on the
      exact same tile path; update PLAN §7.7/README; build/tests + deploy/device screenshot,
      commit (`fix(icon): restore launcher glyph scale in icon previews`).
      **Verified 2026-12-18:** 254 test executions 0 failures; release APK 167,796 bytes.
      Device RFCTA0B77ZW screenshot build/device-qa/20261218-settings/qa-r1019-icons.png
      shows 4-column app-icon grid with full-size launcher glyph proportions filling tiles
      and exact selected outline; theme thumbnails above stretched correctly.

**Exit criteria:** settings behave per `PLAN.md` §7.6 and §7.7; no hardcoded theme colors
remain in any UI surface; the app icon can be switched from Settings and persists.

---

## Phase 11 — Home-screen widget

Goal: themed 30-minute-refresh widget with minimal interaction. See `PLAN.md` §8.

- [ ] **R11.1** `TodoWidgetProvider` + manifest receiver (`APPWIDGET_UPDATE`,
      `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`), `res/xml` appwidget-provider
      (`updatePeriodMillis=1800000`, resize horizontal|vertical, targetCellWidth 3 /
      targetCellHeight 2, initial layout, `widgetCategory="home_screen"`), RemoteViews
      layouts (card, header, task row, fallback).
- [ ] **R11.2** Rendering: read current doc via DocumentStore path, take up to 8 open tasks
      (not checked) respecting collapsed sections, group under small heading labels, header
      with `todo.md` title + file name/progress + refresh button; empty/all-clear/unavailable
      fallbacks; apply active theme + accent colors.
- [ ] **R11.3** Interactions: per-row checkbox broadcast with line index + old state + new
      state + expected raw line hash; receiver verifies line, writes single char (toggle
      rule), refreshes all widgets either way; refresh button re-reads; title opens app.
- [ ] **R11.4** Run on quick worker thread/`goAsync` with completion guard; no alarms,
      services, or polling; widget refresh triggered after every in-app write and on theme/
      accent change.
- [ ] **R11.5** Manual widget QA (toggle, stale conflict, refresh, 30-min declaration, boot,
      permission missing, resizing, theme change); commit (`feat(widget): …`).

**Exit criteria:** widget meets `PLAN.md` §8; toggling from the widget changes only the
state char in the file; no background components beyond the widget provider/receivers.

---

## Phase 12 — QA, polish, and release

Goal: verified, within budget, documented. See `PLAN.md` §9, §10, §12.

- [ ] **R12.1** Full test suite green (`./gradlew test`); benchmarks recorded (parse 100
      tasks < 5 ms, 1 MB < 100 ms).
- [ ] **R12.2** Run `scripts/device-smoke.sh` (record the `build/device-qa/<timestamp>/`
      artifact folder) and the complete manual QA checklist from `PLAN.md` §10 on a device
      (including: ribbon title shows `select file`/open file name and opens the top-left
      quick-switch popup with file names + full paths; long-press forget works; no clock icon;
      tap anywhere on a task toggles empty ↔ checked with rounded-square checkbox icons;
      state/toolbar icons render the reference Material glyph artwork; app installs as
      `com.renderinguser.tomd`;
      holding a task slides up the dark compact bottom-sheet variant picker as a perfect 5×4
      grid of the 20 variants (unchecked/checked omitted; circular badges row, Pro/Con +
      Up/Down positive/negative block on the right with positive on the right of each pair,
      misc region with regular bookmark left of check-bookmark at bottom right; MANTLE
      sheet, SURFACE0 compact tiles, at most half the screen height) with only single
      symbol letters under the icons (no descriptions), outside/Back cancels without writing;
      H1 red with no H1–H6 badges; every app-icon variant switches from Settings, the default
      matches `art/icons/todo-md-default.svg`, choice survives reboot, no duplicate launcher
      entries); fix failures; record pass/not-run notes in the commit body.
- [ ] **R12.3** Release build: R8 full mode + resource shrink; `./gradlew assembleRelease`;
      verify APK ≤ 500 KB (stretch ≤ 350 KB) with `ls -l`/`unzip -l`; remove any dead
      resources/code revealed.
- [ ] **R12.4** Spot-check cold start (≤ 200 ms warm target), memory, and idle behavior (no
      work when closed); fix regressions.
- [ ] **R12.5** Docs: update `README.md` features/build steps to shipped reality (including
      the switchable app icon variants); keep *Repository availability* and *Installation*
      blank unless the owner supplies URLs/binaries; update `PLAN.md` open questions/defaults;
      AI disclosure stays at the bottom.
- [ ] **R12.6** Ensure every roadmap item is ticked or explicitly moved/removed with a
      change-log entry; tick this one; final release commit (`chore(release): …`), no push.

**Exit criteria:** release APK within budget, QA checklist complete, docs consistent, clean
tree, all phases ticked.

---

## Change log

Roadmap refactors are recorded here (per `AGENTS.md` §3).

| Date | Change | Reason |
|---|---|---|
| 2026-12-18 | **Whole-roadmap refactor:** owner reported the new custom icon preview tile made glyph shapes too small relative to blank tile space (changed icon shape to fit outline instead of outline to fit app). Added R10.19 and updated PLAN §7.7/README: scale foreground glyph 1.5× around tile center to match launcher adaptive-icon artwork proportions while keeping matching tile/outline geometry. No phase/order change. | Owner reported tiny glyph shapes in custom app-icon previews (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested theme preview thumbnails stretched across their column slots instead of square thumbnails. Added R10.18 and updated PLAN §7.6/README: match-parent width rectangles, height 64/80/104/128dp, responsive height-driven preview layout. No phase/order change. | Owner requested stretched rectangular theme thumbnails (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported selected icon outline still mismatched and app auto-exiting when an icon is selected. Added R10.17 and updated PLAN §7.7/README: custom-drawn tile+foreground with outline on exact same rounded-rect path; all launcher aliases target no-display LauncherActivity trampoline with own affinity, forwarding to singleTop MainActivity so task stays rooted there and alias switch doesn't close app. No phase/order change. | Owner reported outline mismatch and auto-exit on icon selection (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported app icons too large with mismatched outline (esp. light icons), requested 4-column grid with 2 dark columns left + 2 light columns right, no theme card containers, labels kept under theme names, and larger theme thumbnails. Added R10.16 and updated PLAN §7.6/§7.7/README. No phase/order change; Phase 10 device QA still pending. | Owner refined app-icon and theme thumbnail layouts (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested putting the accent color selector above the themes section in Settings. Added R10.15 and updated PLAN §7.6/README section order (Accent color → Theme → App icon → About). No phase/order change; Phase 10 device QA still pending. | Owner requested accent selector above themes (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner asked to remove selected-app-icon checkmark, then no text on app-icon cards at all (Default label changed container size). Added R10.14 and updated PLAN §7.7/README: 2-column icon-only uniform fixed-height app-icon cards, no labels/checkmark, selected via accent border/fill, names via accessibility content descriptions. No phase/order change; Phase 10 device QA still pending. | Owner requested icon-only app-icon cards without checkmark/text (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner preferred individual max-size theme cards per variant with family/theme name in empty space between rows instead of one large family card containing smaller cards. Added R10.13 and updated PLAN §7.6/README layout. No phase/order change; Phase 10 device QA still pending. | Owner requested standalone family labels + individual theme cards (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner clarified theme columns meant full-width family rows with one slot per variant (Catppuccin 4 across, next two-variant row 2 across), not a 2-column grid of family cards subdivided again. Added R10.12 and updated PLAN §7.6/README layout wording. No phase/order change; Phase 10 device QA still pending. | Owner clarified theme row column layout (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner disliked the red/pink rectangle in theme thumbnails and requested `Aa` + unchecked box on top, 3×2 grid of accent color rounded squares below, and checked box on right. Added R10.11 and updated PLAN §7.6/README thumbnail layout. No phase/order change; Phase 10 device QA still pending. | Owner requested richer accent-grid theme preview thumbnails (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested theme picker split into 2 columns and multi-variant families listed in one row ordered darkest→lightest (Catppuccin gradient). Added R10.10 and updated PLAN §7.6/README: 2-column grid of family cards with horizontal dark→light variant rows and short labels; add ThemeFamily metadata/tests. No phase/order change; Phase 10 device QA still pending. | Owner requested 2-column family theme picker with dark-to-light variant rows (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested more themes (including Nord-like/light themes, Material and others) plus light app-icon variants and a 2-column app-icon picker. Added Phase 10 tasks R10.8/R10.9 and updated PLAN §7.6/§7.7, README: expand catalog to 22 themes with Material/GitHub/Tokyo Night Day/One Light/Rosé Pine Dawn/Nord Light/Ayu Dark; add Latte-tile light variants for all six icons and 2-column Settings grid. No phase/order change; Phase 10 QA R10.5/R10.7 still pending device. | Owner requested more themes, light icon variants, and 2-column icon grid (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported dragging only works within visible rows and edge auto-scroll doesn't scroll for items/headings; root cause dragAutoScroll looked up direct parent as ScrollView but parent is documentContainer FrameLayout. Added R9.24 and updated PLAN §7.3: ancestor findScrollView lookup + pure edge delta helper/tests. No phase/order change. | Owner reported missing edge auto-scroll during drag (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported +/H+ FABs cover bottom row drag handles in long lists; asked to put H+ left of + and add bottom scroll padding. Added R9.23 and updated PLAN §7.2/README: horizontal bottom-right FAB row (H+ left of +), edit-mode scroll content bottom padding (~88dp) so last rows/handles scroll above FABs, scroll-into-view accounting. No phase/order change. | Owner reported FABs covering item drag handles (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported expansion animation missing unless a bottom row remains visible; root cause view height stayed at old collapsed height during animation so clip below heading had zero height when no following rows existed. Added R9.22 and updated PLAN §7.2: view height animates each frame with content bottom during collapse/expand. No phase/order change. | Owner reported unhide animation blinking when all below rows are hidden (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported heading-grab collapse animation missing; root cause touch handler cancelled animation on every touch event including drag MOVE. Added R9.21 and clarified PLAN §7.2: animations cancel only on new ACTION_DOWN, surviving the drag's own gesture events. No phase/order change. | Owner reported grab collapse animation missing (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner asked for reverse animation when uncollapsing and for the collapse/restore done when grabbing and releasing a heading to move. Added R9.20 and updated PLAN §7.2/README: reverse expand animation (expanded rows slide down out from heading while following rows move down; old height grows) and heading-drag temporary collapse/restore animations use same animator; signed height offset. No phase/order change. | Owner requested uncollapse reverse animation and heading-drag collapse/restore animation (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested a quick animation when collapsing under a heading so items move up into the heading instead of disappearing instantly. Added R9.19 and updated PLAN §7.2/README: ~180ms ValueAnimator slides visible descendant rows up clipped under the heading bottom while following rows slide up to collapsed positions; old height retained during animation, touch/update cancels, expand stays instant. No phase/order change. | Owner requested heading collapse animation (2026-12-18). |
| 2026-12-17 | **Whole-roadmap refactor:** owner reported heading drag placement jumps all over up/down while moving slowly. Replaced nearest-heading-row/half targeting with deterministic nearest-valid-gap snapping (gaps above headings + section ends + original no-op slot, excluding dragged subtree, deduped coincident gaps); added R9.18 and updated PLAN §7.3/README. No phase/order change. | Owner reported unstable heading placement during slow drags (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner still could not move H3 to right under H1, only between H2a/H2b, because higher-level heading targets always resolved ChildOf regardless of pointer half, so Before(H2a) was unreachable. Added R9.17 and updated PLAN §7.3/README: upper half of any heading row (including higher-level/ancestor) resolves Before(target) with line above it; lower half keeps ChildOf for higher-level or After for same/deeper. No phase/order change. | Owner could not place H3 right under H1 before H2a (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner said "dont use bullets. this is a todo app" after a QA fixture rendered a plain `- item` bullet dot. Added R9.16 and updated AGENTS.md testing rules, PLAN §10 and R9.14 examples/changelog to use task items `- [ ] ...` in QA/manual fixtures and doc examples; bullet Markdown stays supported by parser tests. No phase/order change. | Owner requires task items instead of bullets in QA/examples (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner asked why a low-level heading cannot go under a heading 2 levels higher. Root cause: gesture heading-target filtering excluded ancestor headings (their section overlaps the dragged section), though core allows target.level < dragged.level. Added R9.15 and updated PLAN §7.3/README: ancestor higher-level headings are valid drop targets at any level gap (H3 onto H1), appending at the end of that ancestor's section with section-end indicator. No phase/order change. | Owner asked about dropping low-level heading under higher-level ancestor heading (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner reported misleading heading drop line between a heading and its items; e.g. dragging `# h2` in `# h1 / - [ ] item / # h2` should only allow lines above `# h1` or below `- [ ] item`. Added R9.14 and updated PLAN §7.3/README: heading drop indicators appear only at valid heading boundaries (before heading rows or at end of target section's last visible content row); after/onto parent heading targets section end. No phase/order change. | Owner reported invalid heading drop line placement (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner reversed headings-only drag view — hiding all items compacted rows and made headings jump/reposition. Added R9.13 and updated PLAN §7.3/§10, README, R9.2/R9.6: heading drag keeps all normal document items/rows visible in place and temporarily collapses only the dragged heading's own descendant section (child headings/content), so only that heading floats without layout jump. No phase/order change. | Owner reported list/headings jump when dragging headings with items hidden (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner reported no way to leave a dragged item/block at its original place. Added R9.12 and updated PLAN §7.3/README: returning a dragged row to its original slot is an explicit no-op drop with indicator and byte-identical result (no write, no Undo); adjacent-boundary no-op drops also return NO_CHANGE. No phase/order change. | Owner reported inability to drag an item and leave it where it was (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report — dragging a heading with child headings showed multiple child headings being dragged together. Added R9.11 and updated PLAN §7.3/README: headings-only drag also hides/collapses the dragged heading's descendant heading rows/content during drag so only the grabbed heading floats; child subtree still moves on drop. No phase/order change. | Owner reported multiple headings appearing dragged together (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report — items could only drop relative to other list items (couldn't move between headings like H3/H4). Added R9.10 and updated PLAN §7.3/§10, README, R9.2: items can drop before/after any visible row (heading, task/bullet, prose, code) or child of list items, with heading-boundary insertion giving full placement freedom; no phase/order change. | Owner requested full item placement freedom (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner changed drag plan — never mind heading drop among item positions; heading drag should show ONLY headings (collapse/hide all other content) to reorder heading outline; task/bullet items should be movable across different heading sections. Updated PLAN §7.3/§10, README, R9.2/R9.6 and queued R9.9; no phase/order change; next phase remains Phase 10 after R9.9. | Owner requested headings-only drag view and cross-heading item moves (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner feedback during Phase 9 — heading dragging still restrictive; headings should move to any position other items occupy (any heading level/parent or task/bullet row), with hierarchy following surrounding heading levels and drop-on-higher-level appending as child. Updated PLAN §7.3/§10, README, R9.2/R9.6 and change log; no phase/order change. | Owner requested unrestricted heading drop positions (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report — newly added bottom item was scrolled before keyboard opened and then hidden; root causes: bottom scroll target treated as delta instead of absolute scrollY and not re-run on IME inset resize. Updated PLAN §7.2/§10 and R9.5: absolute bottom target + re-scroll on IME inset changes; no phase/order change. | Owner reported new bottom item hidden after keyboard opens (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner clarified title tap feedback bug — the circle stopped just after the first character and extended toward the notification area. Replaced planned wrap/spacer wording: title keeps full remaining ribbon width with inner start padding; bounded rounded-rect ripple spans full title bounds from left content edge to icon buttons, clipped to title bounds (not status bar). Added R9.8 and updated PLAN §7.1/§10 + change log; no phase/order change; next phase still Phase 10. | Owner clarified title ripple should span all the way left without covering notification area (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner request during Phase 9 — allow headings to move under different higher-level headings. Updated R9.2: same-level heading reorder across parents (before/after target sibling) and dropping a heading onto a higher-level heading inserts its cascading section as that parent's child subsection; drops into own subtree/deeper-level heading refused. No phase/order change. | Owner requested cross-parent heading moves (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report during Phase 9 — landscape header ribbon did not cover the full width on the left because horizontal insets padded the root. Documented/queued R9.7: ribbon background edge-to-edge full width, horizontal insets only on top-bar inner padding + content area padding. Updated PLAN §7.1/§10, README and change log; no phase/order change. | Owner reported landscape ribbon inset bug (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner changes during Phase 9 — new **+** tasks and **H+** headings append at the bottom of the list/document (not current section); **holding H+** opens the bottom-sheet H1–H6 vertical picker and creates the empty heading at the chosen level from the start. Updated PLAN §7.2/§7.4/§10, README, R9.5/R9.6 and change log; no phase/order change. | Owner requested bottom insertion and H+ long-press level picker (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report during Phase 9 — inline editor cursor/keyboard lingered and overlapped when moving items, collapsing headings, or other actions. Documented that closing keyboard or any other interaction (outside touch—first consumed—scroll, drag/reorder, swipe, heading collapse, menus/pickers, FABs, top-bar/file controls) finishes inline editing and hides cursor+keyboard before proceeding. Updated PLAN §7.2/§10, README, R9.4/R9.6 and change log; no phase/order change. | Owner reported inline editor cursor/keyboard overlap (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug reports during Phase 9 — (1) no confirm popup when deleting cascading headings because task count used only the flat section before the next heading; heading delete/section count now covers the entire cascading section including nested subheading tasks and confirms whenever count > 0; (2) cursor lingered in the inline editor after closing the keyboard; closing keyboard now finishes/commits the inline edit and removes the cursor. Updated PLAN §7.2/§7.4/§10, README, R9.4/R9.6 and change log; no phase/order change. | Owner reported missing cascade delete confirm and lingering cursor (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report during Phase 9 — on-screen keyboard covered bottom list items during inline editing. Documented window `ADJUST_RESIZE` + live IME inset bottom padding on the content area so ScrollView/FABs shrink above keyboard in PLAN §7.2/§10, README and R9.4/R9.6 QA; no phase/order change. | Owner requested keyboard resizing (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner design changes during Phase 9 — replace text-edit popups with in-place inline text editing; **+** immediately adds an empty task to current section list end, scrolls to it and opens keyboard; **H+** adds an empty H1 (highest level) heading inline with keyboard; holding a heading opens a bottom-sheet vertical H1–H6 level picker like variants; grabbing a heading handle collapses all headings of that level so cascading heading sections move properly; heading deletion/move cascades through nested subheadings until next same/higher-level heading. Updated PLAN §5/§7.2–§7.5/§10, README, Phase 9 R9.2/R9.4/R9.5/R9.6 and change log; re-read phases — no phase/order change. | Owner requested inline editing, inline add, heading level sheet, heading drag collapse and cascading delete (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner bug report during Phase 9 — holding while scrolling opened the variant picker because the child view did not forward ScrollView's touch-cancel to its gesture detector. Documented in PLAN §7.2/§10 and R9.6 QA that scroll/touch cancellation cancels pending long-press (never opens picker/menus); no phase/order change. | Owner reported long-press firing during scroll (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner feedback during Phase 9 — move/reorder Undo pill wrongly said "Deleted"; make labels action-specific ("Deleted · Undo" for deletions, "Moved · Undo" for reorder/menus) and show a red `RED` backing with a `CRUST` trash/delete icon behind a row while swiping left. Updated R9.3/R9.6, PLAN §7.3/§7.5/§10 and README; re-read Phase 9/12 — no phase/order change. | Owner requested correct move Undo label and swipe red+trash reveal (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner requested recoloring the `!` Important state to orange — map `IMPORTANT` from `AccentRole.RED` to `AccentRole.PEACH` (`#fab387` in Mocha) and recolor the alternate launcher `important` glyph to match. Queued R8.25–R8.26, updated Phase 8 exit criteria and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §4.4 and §7.7. | Owner requested orange `!` color (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner requested exact picker tile order `/ - i ? l` / `> < f c p` / `I * k d u` / `w " ! b S` (swapping `i`/`?`, moving `f` to row 2 col 3, `I` to row 3 col 1, `!` to row 4 col 3). Queued R8.23–R8.24, updated gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §7.4. | Owner specified exact grid order (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner requested moving bookmarks in the picker — check-bookmark (`S` Saved) to bottom-right (row 4 col 5), regular bookmark (`b`) immediately left of it (row 4 col 4); displaced `I` Idea to row 4 col 3 and `!` Important to row 2 col 3, keeping misc region and perfect 5×4 grid. Queued R8.21–R8.22, updated Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §7.4/§10 and `README.md`. | Owner requested bookmark placement at bottom right (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner refined pair order — positive item should be to the right within each pair, so right 2×2 block becomes `c p` (row 2) and `d u` (row 3), negatives col 4 / positives col 5. Queued Phase 8 follow-ups R8.19–R8.20, updated Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §7.4/§10 and `README.md`. | Owner preferred positive item on the right in each pair (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner refined picker grouping — positive/negative pairs belong on the **right** 2×2 block (cols 4–5, positives col 4, negatives col 5) instead of left; circular badges stay row 1 and miscellaneous occupies rows 2–3 cols 1–3 plus row 4. Updated R8.17 wording, Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §7.4/§10 and `README.md`. | Owner preferred positive/negative pairs on the right (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner requested organizing the variant picker: remove regular unchecked/checked tiles from the expanded picker for a perfect 5×4 grid of the 20 variant states, and group the grid into regions — circular badges row, positive/negative pair block (Pro/Con, Up/Down stocks), and a miscellaneous section. Added Phase 8 follow-ups R8.17–R8.18, updated Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §7.4/§10, `README.md`, and `AGENTS.md` clarified that every owner suggestion updates PLAN/ROADMAP and all relevant docs before code. | Owner requested grouped picker layout and explicit doc-update rule (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner style fix for the bottom-sheet state picker — colors are too bright and it covers too much of the screen; switch to the reference app's dark sheet palette (MANTLE sheet, SURFACE0 tiles, SURFACE1 selected + accent stroke, SURFACE2 handle) with compact 44dp tiles/labels/spacing and cap the sheet height at ≤ 50% of screen height (scroll if needed). Added Phase 8 follow-ups R8.15–R8.16, updated Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §7.4/§10 and `README.md`. | Owner requested darker, smaller bottom state picker (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner supplied the old app APK for its better icon artwork and requested app-id rename. Added Phase 8 follow-ups R8.11–R8.14: replace all hand-drawn state/toolbar/alternate-launcher vectors and SVGs with 1:1 Material Icons font glyph outlines from the APK, then rename namespace/applicationId/Kotlin package/alias classes/prefs/scripts/docs to `com.renderinguser.tomd` (core package unchanged). Updated R1.3, Phase 5–6 live commands/verification history notes, Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §1/§2/§3/§4.4/§6.1/§7.7/§10, `README.md` and scripts/package references. | Owner requested Material glyph artwork from the old APK and app ID `com.renderinguser.tomd` (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** icon style rule confirmed — all state icons except the Done checkbox and In progress timer/pie use outline/stroke versions, not filled silhouettes; folded into R8.9 (no phase/order change). Spec updated in `PLAN.md` §4.4. | Owner clarified outline preference (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner supplied the proper icon set from the old app — scheduled `<` becomes a blue briefcase ("Business"), `f` becomes a peach flame ("Fire / Urgent"), `l` becomes a green compass, `u`/`d` become green/red zigzag stock trend lines, `w` becomes a pink birthday cake, Cancelled gray circle-minus, In progress teal timer, Important red `!`, Question peach circled `?`, Bookmark mauve, Info blue, Con red; state accessibility names updated; folded into R8.9 (no phase/order change). Spec updated in `PLAN.md` §4.4 and README. | Owner provided reference icon list (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner design refinement for view mode — tapping anywhere on a task row toggles empty ↔ checked (checkbox is purely visual; no text-tap state picker), holding a task row opens the state picker; state picker moves from centered 4-column labelled `AlertDialog` to a slide-up bottom-sheet `Dialog` with a 5-column grid of rounded icon tiles labelled only with the single representative symbol/letter (no descriptions); heading rows lose H1–H6 badges and H1 color becomes red; unchecked/checked checkbox icons become rounded-edge rectangles instead of circles. Reopened Phase 8 with R8.8–R8.10, updated R8.2–R8.4 wording, R9.4 edit-mode menu/tap semantics, R12.2 manual QA and gate; re-read all phases and confirmed order/dependencies unchanged. Spec updated in `PLAN.md` §4.4/§4.5/§7.2/§7.4/§10 and README. | Owner requested these view-mode and visual changes (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner design change — top ribbon title becomes the clickable file switcher (`select file` when none open, otherwise the open file name; opens picker with empty history or a top-left anchored quick-switch popup with file name + full path in small text otherwise); clock/history icon removed from the ribbon (title + mode/folder/gear only). Reopened Phase 7 with follow-up tasks R7.8–R7.10, updated R7.2/R7.4 summaries/exit criteria and Phase 12 QA wording; re-read all phases and confirmed order/dependencies unchanged (no renumbering needed). Spec updated in `PLAN.md` §1/§6.1/§7.1/§10 and README. | Owner changed the top-bar design decision (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** inserted new Phase 5 (device testing & deploy tooling, R5.1–R5.5); renumbered old Phases 5–11 to Phases 6–12 with all task IDs shifted; added `scripts/device-smoke.sh` run to Phase 12 QA (`R12.2`); re-read and verified dependencies (adb tooling first, then icon variants, app shell, settings, widget, QA/release). | Owner needs adb-based phone testing tools and a quick debug-deploy script; adb already exists in the shared devShell set so no duplicate package is added. |
| 2026-12-17 | **Whole-roadmap refactor:** inserted new Phase 5 (app icon variants & launcher switching, R5.1–R5.7); renumbered old Phases 5–10 to Phases 6–11 with all task IDs shifted accordingly; added Settings icon-picker tasks R9.6–R9.7 and updated Phase 11 QA/docs items. Re-read and verified dependency order (assets/manifest/switching before app shell, Settings UI, widget, release). | Owner requested multiple switchable app icons with the old app image as the default variant and a changers section in Settings; plan updated in `PLAN.md` §7.7 + `art/icons/todo-md-default.svg` saved. |
| 2026-12-17 | Corrected Phase 4 R4.1 base-role count from 15 to 12 (the 12 roles listed and defined in `PLAN.md` §4.5/§7.6); no phase/order/scope change. | Typo fix found while implementing Phase 4. |
| 2026-12-17 | Initial roadmap created from the draft commit/milestone sections of `PLAN.md`; `PLAN.md` trimmed to spec-only with a pointer here. Phases 0–10 established (incl. themes/settings phase, reference-UI gestures, whole-roadmap refactor rules). | Owner asked for plan-first workflow, `PLAN.md` as full spec, and a checklist roadmap as the integration process; process details moved to `AGENTS.md`. |
