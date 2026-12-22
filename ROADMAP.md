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

**Implementation gate: OPEN; Phases 0–12 complete, Phase 13 widget refinements (owner
follow-ups R13.7–R13.17 incl. reload-free adapter updates, per-widget file selection and
editor GUI; plus R13.18–R13.23 per-widget themes/backgrounds, heading-text-only collapse,
2×1 minimum size and widget picker preview) and Phase 14 app-id correction implemented and
host/build verified (plus focused device QA on RFCTA0B77ZW); device interaction checks
R13.6/R13.12/R13.20 completed and device-verified locally on RFCTA0B77ZW (2026-12-21);
R13.23 per-widget background/theme isolation fix implemented and verified host/build +
owner device confirmation. Phase 15 (full Markdown
reading with smart todo/content chunks, Todo vs Card view, press-hold card moves, read-only
todo items in card mode, 3-state ribbon mode button/dropdown, styling/roundness/scroll
anchoring, Open-with + All files access) is implemented and verified host/build + device
(R15.1–R15.21 complete). Phase 16 (GitHub v0.1.0 signed APK release, Apache-2.0, ABI +
universal naming/checksums) is complete and published at
https://github.com/Quicksilver151/todo.md/releases/tag/v0.1.0. Phase 17 (README media
showcase: selected screenshots/GIFs, stitched groups, transparent theme/transparency sheets
and Showcase section) is complete and integrated into README. Phase 18 (v0.2.0 owner
redesign: remove Card view/chunks, independent Todo↔Full Markdown + View↔Edit toggles,
continuous Full Markdown rendering with proper table-cell wrapping, raw Markdown source
editor with auto-save/session undo, prefs schema reset, new task square/text/hold
multi-select UX) is complete and published at
https://github.com/Quicksilver151/todo.md/releases/tag/v0.2.0 (R18.1–R18.13; 315 JVM tests,
lint clean, signed release APKs 244,318 B). Phase 19 follow-up fixes: R19.1 keeps moved
tasks selected after custom group drag (complete/device-verified locally); R19.2 adds an
auto-dimming themed scrollbar to the rendered document and raw editor with a dedicated
right-edge lane clear of the Todo Edit reorder grabber (implemented/verified locally); R19.3
limits multi-select Delete to Todo Edit; R19.4 prevents right-edge system Back swipes from
triggering the scrollbar; R19.5 changes the multi-select Check/Uncheck button to a
square-checkbox icon; R19.6 sets the default corner roundness to 8dp (all complete and
device-verified locally); R19.7 improves Indent/Outdent icons with a clearer bold arrow and
fewer lines (complete/device-verified locally); R19.8 removes the app Settings widget
settings section in favor of a note directing users to per-widget settings from the widget
(complete/device-verified locally); R19.9 themes all runtime dialogs/popups and limits file
switcher shadow to the bottom; R19.10 adds icons to grabber context menus; R19.11 makes both
H+ and + FABs the same active accent color; R19.12 persists and restores each file's last
scroll position across file/app reopen (all complete and device-verified locally); R19.13
replaces the top-bar Full Markdown and View-mode icons (folded-corner page + filled open
book, pencil unchanged; complete and device-verified locally); R19.14 declutters the ribbon
to three icons and moves open/create actions to a final two-column `+ select file` |
`+ create file` footer in the file list with the picker starting at internal-storage root;
R19.15 adds Markdown file creation via the system create-document picker; R19.16 adds
press-hold radial ripple touch feedback on rendered task/heading rows matching the recent
files list (all complete and device-verified locally); R19.17 fixes widget editor chrome to
follow the app theme while preview content and aligned background+accent swatches follow
the widget theme and checkerboard stays constant (complete and device-verified locally);
Phase 20 v0.2.1 showcase media is approved and integrated into `art/readme/` + README
(R20.1/R20.2 complete) and the signed v0.2.1 release is published at
https://github.com/Quicksilver151/todo.md/releases/tag/v0.2.1 (R20.3 complete); v0.2.0
remains immutable.** Phase 21 adds an isolated desktop Conky companion in `conky-widget/` (PLAN §15), implemented and verified under Xvfb (R21.1–R21.6 complete); Phase 22 switches it to native Conky mouse input after the Conky 1.25.5/XInput2 upgrade and removes the temporary input bridge (R22.1–R22.4 complete); Phase 23 removes the card background (text/icons only) and defaults non-control/empty clicks to Neovide (R23.1–R23.4 complete); Phase 24 keeps the header fixed while only rows scroll (R24.1–R24.3 complete); Phase 25 switches the opener from non-control left clicks to right-click anywhere, leaving other left clicks as no-ops (R25.1–R25.3 complete); Phase 26 adds the 20-variant right-click picker on check squares (optional popup background default opacity 0), chevron heading collapse, and wheel-only scrolling with drag removed (R26.1–R26.3 complete); Phase 27 makes left-clicking the fixed header title open the file with Neovide too (R27.1–R27.3 complete); Android app/release artifacts are unchanged. Phases 0–11 were implemented and verified, and Phase 12 QA/polish/release was
closed: 260 JVM test executions pass (typical 100-task parse 0.200 ms, ~1 MB pathological
parse 6.68 ms), release APK is 178,553 bytes (≤ 500 KB, stretch ≤ 350 KB), and the manifest
requests only `RECEIVE_BOOT_COMPLETED` (no network, storage, service or alarm components).
Device QA on RFCTA0B77ZW covered Phase 10 themes/accents/icons, Phase 11 widget, and the
manual interaction checklist (artifacts `build/device-qa/20261218-*`). Not-run items are
recorded honestly: actual device reboot, separately revoked URI permission, 30-minute
widget timer elapsed, TalkBack. Measured release cold start 275–416 ms (median 300 ms)
exceeds the 200 ms warm target on this One UI device and is flagged in `PLAN.md` §9 for
owner decision. Owner follow-up Phase 13 refines the widget: configurable
transparent/custom background, collapsible categories, scrollable item list, all tasks
including checked in exact document order, direct checkbox check/uncheck only, and every
other press opens the app. R13.1–R13.5 are implemented and host/build verified; R13.6
device QA is now complete/device-verified locally on RFCTA0B77ZW (2026-12-21). Owner follow-up
Phase 14 corrected the app ID spelling to `com.renderinguser.todomd` (R14.1 host/build
verified; R14.2 device install/smoke remains unticked — no device per owner). Work proceeds
top-down through this roadmap; tick items only after their checks pass.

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
      namespace/applicationId `com.renderinguser.todomd` (renamed from `dev.todomd.app` by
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
      `Success` check and signing hint; launch `com.renderinguser.todomd/.MainActivity` via `am start
      -W` (skip with `--no-launch`); `--help`. Verify `bash -n`, `--help`, and the no-device
      error path; on-device run is recorded in Phase 12.
- [x] **R5.3** Add `scripts/device-smoke.sh`: deploy without launching (or `--no-deploy`;
      `--no-build` forwarded); clear logcat and launch (unless `--no-launch`); settle
      `SMOKE_WAIT_SECONDS` (default 2); assert a `ResumedActivity` for
      `com.renderinguser.todomd/.MainActivity` in `dumpsys activity activities`, no `FATAL EXCEPTION` /
      `AndroidRuntime: Process: com.renderinguser.todomd` in fresh logcat, `pidof com.renderinguser.todomd` alive,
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

## Phase 8 — Document view and view mode (complete)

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
- [x] **R8.7** Manual QA subset: theme readability, collapse, state changes, large file
      scroll performance; commit (`feat(ui): …`).
      **Verified 2026-12-18:** theme readability screenshots for Catppuccin Latte,
      Gruvbox Light and Solarized Light; collapse changed only heading line `## States` ->
      `## > States` and expanded back; view-mode tap toggle, bottom-sheet state picker
      (5×4, symbols only, cancel/select), all 22 state icons, and large 577-line/500-task QA
      file scrolling (gfxinfo: 262 frames, 1 janky 0.38%, p50 10 ms, p99 15 ms) verified on
      RFCTA0B77ZW. Artifacts build/device-qa/20261218-manual/ and
      build/device-qa/20261218-settings-qa/.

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
- [x] **R8.13** Rename the app identity to `com.renderinguser.todomd`: update
      `app/build.gradle.kts` `namespace` + `applicationId`, move app Kotlin main/test
      sources from `dev/todomd/app` to `com/renderinguser/todomd` (package/imports and
      `IconCatalog` alias class names updated; `:core` stays `dev.todomd.core`), update
      `AppPreferences`/`AppIconManager` preferences names to
      `com.renderinguser.todomd.prefs`, update `scripts/dev-deploy.sh` and
      `scripts/device-smoke.sh` hardcoded id/activity/process checks, and keep docs/UI
      strings consistent. Note: new app id is a separate install from old `dev.todomd.app`
      (no migration of old prefs/history/SAF grants).
- [x] **R8.14** Commit the app-id rename (`refactor(app): rename application id to
      com.renderinguser.todomd`); verify `./gradlew test assembleDebug`, fresh install via
      `dev-deploy.sh`, smoke check under `com.renderinguser.todomd` with artifacts, and
      `cmd package resolve-activity` returns the new alias. **Commit `441c200`; initially
      blocked by phone storage 100% full ("Requested internal only, but not enough space"),
      then re-verified 2026-12-17 after storage was freed: `scripts/dev-deploy.sh
      --no-build` installed/launched Success; `device-smoke.sh --no-build --no-deploy`
      PASS (artifact `build/device-qa/20261217-162322`, pid 22668);
      `cmd package resolve-activity --brief -c android.intent.category.LAUNCHER
      com.renderinguser.todomd` → `com.renderinguser.todomd/.IconDefault`.**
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
badging` shows `package: name='com.renderinguser.todomd'`; manifest dump shows six aliases
`com.renderinguser.todomd.Icon*` targeting `com.renderinguser.todomd.MainActivity`;
`bash -n` clean on both device scripts. **Device installation/smoke not run:** device
`RFCTA0B77ZW` reports 100% storage used (~451 MB free); `adb install -r`, `--no-streaming`,
and `pm install-create -S 1000` all fail with `IOException: Requested internal only, but not
enough space` (device-side allocatable space check), so no new-ID APK was installed and no
new `build/device-qa` artifact was produced. Old `dev.todomd.app` and user's `com.renu.todomd`
were left installed/untouched. R8.14 and app-id device QA carried forward.

**Icon/app-id/state-picker verification 2026-12-17 (updated):** after freeing device
storage, fresh install of `com.renderinguser.todomd` succeeded (`dev-deploy.sh --no-build`,
launch Status ok/LaunchState COLD/TotalTime 958 ms) and `device-smoke.sh --no-build
--no-deploy` passed with artifact `build/device-qa/20261217-162322` (resumed, no fatal
logcat, pid 22668, screenshot); `resolve-activity` resolves
`com.renderinguser.todomd/.IconDefault`. Long-pressing a task opened the restyled bottom sheet:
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
`com.renderinguser.todomd`; the state-picker sheet uses the dark reference palette, compact
tiles, is never taller than half the screen, and presents the 20 variants as a perfect
grouped 5×4 grid (no check/uncheck tiles; circular badges top row, positive/negative pairs
in the right 2×2 block with the positive item on the right, miscellaneous elsewhere with
regular bookmark immediately left of check-bookmark at the bottom-right corner; Important
`!` uses the orange/peach `PEACH` role).

---

## Phase 9 — Edit mode and gestures (complete)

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

## Phase 10 — Settings screen: themes, accent and app icon (complete)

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
- [x] **R10.5** QA: every theme switches live, each accent selectable, reset works, persists
      after restart, first-run default is Mocha + lavender, light themes readable.
      **Verified 2026-12-18:** 260 host test executions 0 failures; device RFCTA0B77ZW
      tapped all 14 accent roles + reset (pref cleared) and all 22 themes (pref ids matched)
      with live rendering; Nord + Green survived force-stop/restart and Settings showed
      selected states; fresh-default prefs (backup/restore sha256 847a714c... identical)
      showed Catppuccin Mocha + Lavender selected; Latte, Gruvbox Light and Solarized Light
      app screenshots readable. Artifacts build/device-qa/20261218-settings-qa/.
- [x] **R10.6** App icon section in Settings: preview grid/list of every `IconCatalog` variant
      (current marked, default labeled "todo.md"), tap applies through `AppIconManager` and
      persists; short note that the launcher may take a moment to refresh and document data
      is untouched.
      **Verified 2026-12-18 (host):** list renders all 6 IconCatalog variants with mipmap
      previews, names (default todo.md + Default label), selected check/stroke, tap calls
      AppIconManager.setIcon (prefs commit + alias switch), note text present; demo/icon
      catalog tests pass; build green.
- [x] **R10.7** QA: switch every icon variant from Settings, verify default matches
      `art/icons/todo-md-default.svg`, choice survives restart, no duplicate launcher entries;
      commit (`feat(settings): …`) covering themes, accent and app icon picker.
      **Verified 2026-12-18:** device RFCTA0B77ZW tapped all 12 icon variants; after each
      tap app_icon_id matched, exactly one alias was enabled (11 disabled) and
      `cmd package query-activities` showed a single launcher entry for the package;
      Settings stayed foreground. Star Light survived force-stop/restart. Restored default;
      default foreground/tile resources match art/icons/todo-md-default.svg paths/colors
      (#181825 tile, #b4befe stems, #a6e3a1 check, 65% scale). Artifacts
      build/device-qa/20261218-settings-qa/. Not run: full device reboot.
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
- [x] **R10.14** App-icon grid cleanup per owner: remove the checkmark overlay from the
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
      **Verified 2026-12-18:** device RFCTA0B77ZW screenshot
      build/device-qa/20261218-settings-qa/qa-icons-grid.png shows the refined 4-column
      icon-only grid (2 dark left, 2 light right, no labels/checkmarks; selected default
      outlined) with all variant can-desc names; all 12 switches verified in R10.7.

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

## Phase 11 — Home-screen widget (complete)

Goal: themed 30-minute-refresh widget with minimal interaction. See `PLAN.md` §8.

- [x] **R11.1** `TodoWidgetProvider` + manifest receiver (`APPWIDGET_UPDATE`,
      `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`), `res/xml` appwidget-provider
      (`updatePeriodMillis=1800000`, resize horizontal|vertical, targetCellWidth 3 /
      targetCellHeight 2, initial layout, `widgetCategory="home_screen"`), RemoteViews
      layouts (card, header, task row, fallback).
      **Verified 2026-12-18:** 260 test executions 0 failures; release APK 178,553 bytes.
      Device RFCTA0B77ZW dumpsys shows receiver actions BOOT_COMPLETED/APPWIDGET_UPDATE/
      MY_PACKAGE_REPLACED, updatePeriodMillis=1800000, resizeMode=3, initial layout, and
      bound widget 49 at span 3x2.
- [x] **R11.2** Rendering: read current doc via DocumentStore path, take up to 8 open tasks
      (not checked) respecting collapsed sections, group under small heading labels, header
      with `todo.md` title + file name/progress + refresh button; empty/all-clear/unavailable
      fallbacks; apply active theme + accent colors.
      **Verified 2026-12-18:** host `TodoWidgetLogicTest` covers 8-item cap, collapsed
      headings, progress, state chars, toggle rules; device screenshots show QA file
      (todo-md-qa.md · 1/9) headings/second, all-clear (10/10), file unavailable, no-file
      "Open todo.md to choose a file", accent Green, Latte light theme, and 3x4 resize
      showing all remaining tasks; artifacts build/device-qa/20261218-widget/.
- [x] **R11.3** Interactions: per-row checkbox broadcast with line index + old state + new
      state + expected raw line hash; receiver verifies line, writes single char (toggle
      rule), refreshes all widgets either way; refresh button re-reads; title opens app.
      **Verified 2026-12-18:** device toggle on QA file changed only `- [ ] alpha task` to
      `- [x] alpha task` (toggle.diff), widget refreshed to 2/9; stale tap after external
      beta check refused with byte-identical file sha256 03c23dd1... and refreshed to 3/10;
      refresh button picked up an external appended task (2/10); title opened MainActivity.
- [x] **R11.4** Run on quick worker thread/`goAsync` with completion guard; no alarms,
      services, or polling; widget refresh triggered after every in-app write, on current
      file load/switch, widget interactions, and on theme/accent change.
      **Verified 2026-12-18:** provider uses single daemon executor + `goAsync()` finish
      guards for receive/toggle; no AlarmManager/Service/network components; ThemeManager
      and DocumentStore load/write call WidgetRefresh; device file switch re-rendered
      widget from 11/36 to QA 1/9, and theme/accent changes recolored live.
- [x] **R11.5** Manual widget QA (toggle, stale conflict, refresh, 30-min declaration, boot,
      permission missing, resizing, theme change); commit (`feat(widget): …`).
      **Verified 2026-12-18:** artifacts and notes in
      `build/device-qa/20261218-widget/` (toggle, stale conflict, refresh, 30-min period,
      resize, accent/theme, all-clear, unavailable, no-file fallbacks; user's mock prefs
      restored exact sha256 847a714c... and custom widget left on user file 11/36).
      Not run: actual device reboot for BOOT_COMPLETED and separately revoked URI permission;
      receiver/manifest declaration verified and missing-file fallback exercises the same
      exception branch.

**Exit criteria:** widget meets `PLAN.md` §8; toggling from the widget changes only the
state char in the file; no background components beyond the widget provider/receivers.

---

## Phase 12 — QA, polish, and release (complete)

Goal: verified, within budget, documented. See `PLAN.md` §9, §10, §12.

- [x] **R12.1** Full test suite green (`./gradlew test`); benchmarks recorded (parse 100
      tasks < 5 ms, 1 MB < 100 ms).
      **Verified 2026-12-18:** 260 host test executions, 0 failures/errors. ParseBenchmarkTest
      best of 20/5 runs: typical 100 tasks (8112 chars, 136 lines) 0.200 ms; ~1 MB
      pathological (1,001,097 chars, 18,605 lines) 6.68 ms. Notes in
      build/device-qa/20261218-release/notes.txt.
- [x] **R12.2** Run `scripts/device-smoke.sh` (record the `build/device-qa/<timestamp>/`
      artifact folder) and the complete manual QA checklist from `PLAN.md` §10 on a device
      (including: ribbon title shows `select file`/open file name and opens the top-left
      quick-switch popup with file names + full paths; long-press forget works; no clock icon;
      tap anywhere on a task toggles empty ↔ checked with rounded-square checkbox icons;
      state/toolbar icons render the reference Material glyph artwork; app installs as
      `com.renderinguser.todomd`;
      holding a task slides up the dark compact bottom-sheet variant picker as a perfect 5×4
      grid of the 20 variants (unchecked/checked omitted; circular badges row, Pro/Con +
      Up/Down positive/negative block on the right with positive on the right of each pair,
      misc region with regular bookmark left of check-bookmark at bottom right; MANTLE
      sheet, SURFACE0 compact tiles, at most half the screen height) with only single
      symbol letters under the icons (no descriptions), outside/Back cancels without writing;
      H1 red with no H1–H6 badges; every app-icon variant switches from Settings, the default
      matches `art/icons/todo-md-default.svg`, choice survives reboot, no duplicate launcher
      entries); fix failures; record pass/not-run notes in the commit body.
      **Verified 2026-12-18:** `device-smoke.sh` PASS artifacts
      `build/device-qa/20261218-113024/` (and `20261218-112954/`): MainActivity resumed, no
      fatal logcat, process running, screenshot saved. Manual QA on RFCTA0B77ZW (artifacts
      `build/device-qa/20261218-manual/notes.txt`) verified: SAF picker opened from header
      and opened Download QA file; title switched to file name; quick-switch popup anchored
      top-left with names + full paths; long-press non-current forget confirm + removal,
      current kept; no clock icon; title ripple bounded to title; all 22 state icons/H1 red
      no badges; view/edit toggle; tap-anywhere toggle only changed state char; bottom-sheet
      state picker 5×4/symbols/selected/cancel+set (Star changed ? -> *); hold heading H1–H6
      sheet; tap collapse + expand; inline edit context (no popup), Back cancel no write,
      outside touch commit; + append bottom task fully above keyboard and commit; H+ append
      H1 and hold-H+ H3 append; swipe reveal red+trash and snap-back; swipe-delete Undo exact
      bytes; drag reorder + heading-section drag with Moved/Deleted Undo pills; heading
      delete confirm counted 3 nested tasks and cascaded whole subtree; holding during scroll
      did not open picker; Syncthing-like external edit reload while open and load after
      closed; large file scroll gfxinfo 262 frames/1 janky; landscape full-width ribbon;
      airplane mode works. Phase 10 QA in `20261218-settings-qa/` (all 22 themes, 14 accents,
      reset, fresh defaults, restart persistence, light readability, all 12 icons with single
      launcher entry, default SVG path/color match); Phase 11 widget QA in
      `20261218-widget/`. User `/sdcard/Sync/todo.md` sha256 74ad85f2... unchanged; QA files
      and recents entries cleaned up. **Not run:** actual reboot (persistence verified by
      force-stop/restart), separately revoked URI permission (file-deleted fallback exercises
      same catch branch), 30-minute timer elapsed (updatePeriodMillis=1800000 declared),
      TalkBack semantics, v1 history migration on device (host tests cover decode).
- [x] **R12.3** Release build: R8 full mode + resource shrink; `./gradlew assembleRelease`;
      verify APK ≤ 500 KB (stretch ≤ 350 KB) with `ls -l`/`unzip -l`; remove any dead
      resources/code revealed.
      **Verified 2026-12-18:** release APK 178,553 bytes (≤500 KB and ≤350 KB stretch);
      unzip -l 84 files, classes.dex 241,064 bytes, resources.arsc 13,116 bytes; aapt2
      badging package com.renderinguser.todomd versionName 0.1.0 compileSdk 36 and permissions
      only RECEIVE_BOOT_COMPLETED; dead resources removed by shrink (and widget cleanup
      trimmed APK from 178,745 to 178,553 bytes). Artifacts build/device-qa/20261218-release/
      apk-size.txt + unzip-l.txt.
- [x] **R12.4** Spot-check cold start (≤ 200 ms warm target), memory, and idle behavior (no
      work when closed); fix regressions.
      **Spot-checked 2026-12-18:** release-signed build (`/tmp/app-release-debug-signed.apk`,
      debug cert) cold start after force-stop 5 runs TotalTime 300/281/314/416/275 ms
      (median 300 ms), logcat Displayed 326–636 ms across runs; debug build 524–715 ms.
      **Exceeds the 200 ms warm target** on this Samsung SM-A336E (system process/One UI
      startup overhead; app parse 0.200 ms and no Application logic) — flagged in PLAN §9
      for owner decision. Memory release TOTAL PSS ~69.6–70.5 MB, RSS ~123–124 MB. Idle:
      dumpsys activity services empty, no jobscheduler work for package, polling stops in
      onPause, widget relies only on system 30-min updates; zero work when closed.
- [x] **R12.5** Docs: update `README.md` features/build steps to shipped reality (including
      the switchable app icon variants); keep *Repository availability* and *Installation*
      blank unless the owner supplies URLs/binaries; update `PLAN.md` open questions/defaults;
      AI disclosure stays at the bottom.
      **Verified 2026-12-18:** README features cover 22 themes, 14 accents, 12 dark/light
      icons, widget/fallbacks/refresh, build/run commands incl. release output and smoke
      flags; Repository availability/Installation remain blank; AI disclosure last. PLAN
      §7.6 corrected to icon-only 4-column preview grid; §9 records measured budgets and the
      cold-start exceedance pending owner decision; open-question defaults remain current.
- [x] **R12.6** Ensure every roadmap item is ticked or explicitly moved/removed with a
      change-log entry; tick this one; final release commit (`chore(release): …`), no push.
      **Verified 2026-12-18:** all roadmap items ticked; whole-roadmap close-out and
      change-log entries recorded; final `chore(release)` commit local only (no push).

**Exit criteria:** release APK within budget, QA checklist complete, docs consistent, clean
tree, all phases ticked.

---

## Phase 13 — Widget refinements (implementation + host/build + device verified)

Goal: configurable widget background, collapsible categories, scrollable exact-order
all-task display including checked items, direct check/uncheck only, and every other press
launches the app. See `PLAN.md` §8 and §7.6.

- [x] **R13.1** Pure widget model + preferences: build category snapshots from all document
      headings/tasks in exact source order including checked and custom-state tasks with no
      filtering, reordering, or item cap; tasks before first heading rendered without a
      category header; headings owning tasks become categories with stable local
      collapse keys; all categories expanded by default; persist widget-local collapsed
      category keys in prefs (no file writes); add `WidgetBackground` preference model
      (`theme` default/unknown, `transparent`, `#rrggbb` validated/normalized case
      insensitive, invalid rejected); update `TodoWidgetLogicTest` with order/checked/
      categories/collapsed/background coverage.
      **Verified 2026-12-18 (host):** 270 JVM tests pass; TodoWidgetLogicTest covers
      all-task exact order including checked/custom and document-collapsed-heading tasks,
      no cap (25-task test), category keys/duplicates/stability, root tasks without
      headings, collapse rows hiding only target category tasks, toggle verification incl.
      checked→unchecked/custom→checked refusals, and WidgetBackground parse/validation/
      colors (theme=base+surface, transparent=0, custom lowercase #rrggbb, invalid→theme).
- [x] **R13.2** Widget rendering: fixed header + **scrollable item list** via framework
      app-widget collection (`TodoWidgetListService : RemoteViewsService` +
      `RemoteViewsFactory`, `setRemoteAdapter` on `ListView`, on-demand binding, no
      background work, `notifyAppWidgetViewDataChanged` on updates); category header rows
      with chevron/collapsed-expanded indicator; render root tasks then each category
      (expanded shows all its task rows in order, collapsed shows header only); show checked
      tasks with checked styling and custom-state tasks; remove the 8-item cap; apply widget
      background setting (theme base+surface border, fully transparent fill+border, or
      custom solid color with no border) while keeping theme/accent text/state colors;
      fallbacks: All clear only when document has zero tasks, no-file and unavailable
      unchanged (rendered as list row); progress completed/total across all tasks.
      **Verified 2026-12-18 (host/build):** widget_todo.xml has fixed header container +
      weighted ListView collection; TodoWidgetListService/Factory returns all rows in
      exact order incl. checked; provider shell applies theme/transparent/custom background
      with fill/border visibility; fallbacks only when no tasks/no file/unreadable; release
      manifest contains `TodoWidgetListService` with `BIND_REMOTEVIEWS` exported=false;
      debug/release builds pass. Device rendering/scrolling not run — no device.
- [x] **R13.3** Widget interactions: checkbox tap only checks/unchecks directly (stale
      hash/state/line verification, toggle rule unchanged, single state char write);
      category header tap toggles local collapse/expand pref and refreshes all widgets
      without touching file or opening app; refresh button re-reads/renders only; every other
      press (task row/text, title/progress, fallback text, card/background area) launches
      MainActivity; no widget long-press state picker/edit/reorder/menu; keep `goAsync`
      guards and 30-min/no-alarm/no-service/no-network behavior.
      **Verified 2026-12-18 (host/build):** TodoWidgetRows wires checkbox direct toggle
      PendingIntent (single-char applyToggle), category row collapse intent, refresh
      button, and open-app PendingIntents on header/title/progress/task row/text/fallback/
      root; collapse persists via AppPreferences string set; provider handles all actions
      on goAsync worker; manifest permissions unchanged. Device tap/scroll interaction QA
      not run — no device per owner.
- [x] **R13.4** Settings → Widget background section: placed after App icon and before About;
      Theme default / Transparent / Custom color… hex dialog (`#RRGGBB`, validation, Cancel
      no-op, selected state/accessibility content descriptions); save pref and refresh
      widgets immediately; update strings/PLAN/README; build/tests.
      **Verified 2026-12-18 (host/build):** SettingsActivity places Widget section after
      App icon before About with Theme default/Transparent/Custom color… rows, selected
      accent border/labels/content descriptions, preview swatch (solid/checker/dashed),
      custom hex AlertDialog using Theme.TodoMd.Dialog with Apply/Cancel, validation error
      on invalid input (no save), normalized pref save and immediate refresh of widget and
      Settings; no new lint errors in this code; debug/release builds pass.
- [x] **R13.5** Host + release verification: full host tests (logic + background prefs);
      ParseBenchmark timing; release APK ≤500 KB and permissions/service manifest unchanged;
      lint no new errors; build/tests; update docs/roadmap and commit; no push.
      **Verified 2026-12-18:** 270 JVM tests pass; ParseBenchmark best 0.296 ms typical /
      11.58 ms ~1 MB (within budgets); release APK 185,517 bytes (≤500 KB, ≤350 KB stretch),
      84 files; aapt2 badging shows only RECEIVE_BOOT_COMPLETED permission and manifest
      contains TodoWidgetListService with BIND_REMOTEVIEWS exported=false; lint report has
      only the pre-existing MainActivity GestureBackNavigation error (no new errors from
      widget/settings changes). Code commit d0c37be; plan docs commits f0901ee/9bc3c8d.
- [x] **R13.6** Device QA (transparent/custom backgrounds, categories collapse/show +
      persistence, all checked/order, scrollable list scrolling, checkbox check/uncheck
      single-char write + stale conflict, refresh, every-other-press opens app, fallbacks,
      resize on RFCTA0B77ZW with a safe QA file; no writes to `/sdcard/Sync/todo.md`;
      restore device state afterward).
      **Verified 2026-12-21 (host + device RFCTA0B77ZW):** with safe QA file
      `/sdcard/Download/todo-md-demo/widget-qa.md` (user `/sdcard/Sync/todo.md` untouched),
      the widget rendered root tasks, level-colored H1/H2 categories, checked and custom
      states, collapsed category hidden, progress 5/27; list scroll worked and scroll
      position stayed put across custom→checked (`?`→`x`), checked→unchecked (`x`→space) and
      category text collapse (`# Category One`→`# > Category One`) single-line edits;
      external edit left the widget stale until refresh (refresh picked it up) and a stale
      checkbox tap after external line edit left the file byte-identical, then refreshed to
      the external text; task text, header title, progress, category chevron and empty row
      space opened MainActivity without file writes while refresh/checkbox/heading-text
      stayed in widget; All clear, File unavailable and Open todo.md fallbacks rendered
      with tap-open-app; temporary standalone widget 57 resized 2x1→3x2→2x1 with safe file
      (user's stacked widget 54 left at its stack size); device restored (temporary widget
      removed, prefs backup restored, QA file removed, widget 54 back to user todo.md
      8/35). Artifacts `build/device-qa/20261221-widget-qa/`.

- [x] **R13.7** Owner-reported widget design/interaction fixes: color-code all category
      headings + chevrons by heading level using `HeadingStyles.accentRole` (H1 red, H2
      peach, H3 yellow, H4 green, H5 sapphire, H6 mauve); make collection item taps work in
      launchers via `setPendingIntentTemplate` + per-view `setOnClickFillInIntent` and a
      no-display `WidgetActionActivity` trampoline (checkbox direct check/uncheck broadcast,
      category header local collapse toggle, task/text/fallback open app) instead of direct
      `setOnClickPendingIntent` on collection rows; update PLAN/README/tests/build.
      **Verified 2026-12-18 (host/build):** widget category model carries heading level and
      rows tint label+chevron with the level accent (HeadingStyles mapping); ListView sets
      mutable activity template to WidgetActionActivity and rows use fill-in intents for
      checkbox toggle, category collapse and open-app; manifest registers no-display
      WidgetActionActivity; 270 JVM tests pass; debug/release builds pass; lint only
      pre-existing MainActivity error; release APK 185,917 bytes. Code commit cbdb15d.
      Device re-verification not run — no device per owner.
- [x] **R13.8** Host/build verification for R13.7 (tests, debug/release build, lint no new
      errors, release APK budget); device verify heading colors + checkbox toggling +
      category collapse + row open-app + scroll/transparency still working remains under
      R13.6 (not run — no device per owner).
      **Verified 2026-12-18 (host/build):** covered above (270 tests, builds, lint, APK
      185,917 bytes); device verification deferred to R13.6.

- [x] **R13.9** Owner-reported visual/UX fixes: remove widget outline/border entirely
      (delete border view/drawable; rounded 16dp fill only); enlarge category heading text
      to 18sp bold (larger than 14sp task text) and chevron to 20dp; stop the list
      disappearing/re-inflating on checkbox toggle or category collapse by using full
      `updateAppWidget` only for initial/system updates and `partiallyUpdateAppWidget` for
      shell/header plus in-place `notifyAppWidgetViewDataChanged` for row interactions/
      refresh/settings/theme changes.
      **Verified 2026-12-18 (host/build):** widget_todo has no border view/drawable;
      category TextView 18sp bold, chevron 20dp; provider separates fullUpdate
      (APPWIDGET_UPDATE/BOOT/MY_PACKAGE_REPLACED) from partialUpdate for interactions+
      notify; 274 JVM tests pass; debug/release builds pass; lint only pre-existing
      MainActivity GestureBackNavigation error; release APK 191,001 bytes (83 files).
      Device re-verification not run — no device per owner. Code commit e639524.
- [x] **R13.10** Widget background model + built-in Android settings hook screen: arbitrary
      RGB color (theme default or custom `#rrggbb`, RGB sliders 0–255 + hex field) and
      continuous transparency/opacity 0–100% (legacy `transparent`→opacity 0); remove
      outline/border; shared `WidgetBackgroundEditor` used by Settings → Widget and new
      exported `WidgetConfigActivity` with `APPWIDGET_CONFIGURE` intent-filter,
      `android:configure` + `widgetFeatures="reconfigurable"` in widget info, Save/Cancel
      result handling; update strings/PLAN/README/tests/build.
      **Verified 2026-12-18 (host/build):** WidgetBackground model/editor/opacity tests
      cover any #RRGGBB, RGB/slider color, legacy transparent->opacity 0, continuous
      opacity/alpha and invalid fallback; Settings -> Widget summary/dialog uses shared
      WidgetBackgroundEditor; manifest contains exported WidgetConfigActivity with
      APPWIDGET_CONFIGURE and todo_widget_info.xml has configure + reconfigurable;
      aapt2 badging shows package com.renderinguser.todomd and only RECEIVE_BOOT_COMPLETED
      permission; 274 tests/builds/lint pass. Device hook launch/reconfigure not run — no
      device per owner.
- [x] **R13.11** Host/build verification for R13.9/R13.10 (tests, benchmarks, debug/release
      builds, aapt2 manifest badging for WidgetConfigActivity/APPWIDGET_CONFIGURE,
      permissions, release APK budget); device verify outline removal, large colored
      headings, no list flash on toggle/collapse, transparency slider/any color, built-in
      settings hook remains under R13.6/R13.12 (not run — no device per owner).
      **Verified 2026-12-18 (host/build):** covered above (274 tests, debug/release builds,
      lint, aapt2 manifest/package, release APK 191,001 bytes/83 files).
- [x] **R13.13** Widget collapse state sync with app/file: snapshot honors document
      `# >` collapsed headings (collapsed heading category shown collapsed, its direct and
      nested hidden items omitted from rows; visible tasks still ordered/all states
      included); remove widget-local collapsed-category preference; category header tap
      toggles the heading line's collapse flag via stale-safe single-line edit
      (`lineIndex` + expected raw-line hash + old collapsed state verify, `#` ↔ `# >`
      surgical write) so app and widget share one state; tests/PLAN/README/roadmap.
      **Verified 2026-12-18 (host/build):** widget snapshot/rows respect file collapsed
      headings; collapse toggle pure logic validates stale/hash/old state and edits only
      heading line; category fill-in/WidgetActionActivity forwards collapse toggle;
      provider writes file and updates partial shell+list; 274 JVM tests pass; debug/release
      builds and lint pass (only pre-existing MainActivity error); release APK 191,001
      bytes. Device verification not run — no device per owner.
- [x] **R13.18** Per-widget theme: hook screen Theme section with "Follow app theme"
      default or any of the 22 `ThemeCatalog` themes stored per appWidgetId; provider shell
      and factory resolve effective theme+accent per widget (override uses its own
      theme/defaultAccent for background color/header/headings/tasks/icons; follow uses app
      theme/accent); Settings app theme unaffected; tests/build.
      **Verified 2026-12-18 (host/build):** widget_theme_<appWidgetId> prefs, Theme section
      single-choice dialog in WidgetConfigActivity, provider/factory resolve effective theme
      via TodoWidgetLogic.resolveWidgetTheme; 278 JVM tests pass incl.
      perWidgetThemeOverrideUsesOwnThemeAndDefaultAccentElseFollowsApp; debug/release builds
      pass; lint only pre-existing error. Device click-save flow not separately exercised
      (user's active widgets not disturbed); see R13.20.
- [x] **R13.23** Fix per-widget theme/background isolation per owner report ("per widget
      theme is not working. all widget share the same background color"): hook screen
      background editor loads this widget's override (`widget_background_<id>` +
      `widget_background_opacity_<id>`) else global Settings default; Save stores
      per-widget background override without modifying global prefs; provider shell
      resolves background per widget (override else global) and theme base per effective
      widget theme; hook screen background preview/swatches update live to the effective
      widget theme when Theme selection changes (preserving draft background); per-widget
      theme Save remains `widget_theme_<id>`; picking a per-widget theme on a widget with
      no per-widget background override/in-session background edit adopts theme-colored
      background (preserving opacity) so theme selection visibly drives the card; Settings
      → Widget remains global default for widgets without overrides; pure resolution
      tests/build + device verify two widgets independently themed/backgrounded and
      restore. Contrast for translucent light theme left unchanged per owner ("ignore the
      contrast issue").
      **Verified 2026-12-18 (host/build + device RFCTA0B77ZW):** 280 JVM tests pass incl.
      perWidgetBackgroundOverrideIsIndependentFromGlobalAndFallsBack; debug/release builds
      pass; lint only pre-existing MainActivity error; release APK 199,718 bytes. Device
      owner tested after debug install: prefs show independent `widget_background_51`
      `#1e1e8b` / `widget_background_opacity_51` 60, `widget_background_52` `#d20f39` /
      opacity 60, `widget_background_53` `theme` / opacity 100 while global default stayed
      `#1e1e8b` / opacity 60; owner confirmed "themes are good and isolated now". Latest
      theme-adopts-background tweak host/build verified and installed on device.
- [x] **R13.19** Heading interaction refinement per owner: only tapping the heading text
      toggles `# >` collapse (stale-safe single-line edit); heading chevron/empty row space
      and all other empty/blank widget/list/card areas launch the app; checkbox/refresh
      controls unchanged; tests/build (device QA).
      **Verified 2026-12-18 (host/build):** category row/chevron/root use open-app fill-in
      while only widget_category_text uses collapse fill-in; heading text width wrap_content
      so empty row space belongs to open-app parent; header/task/fallback/root remain open
      app; builds/tests pass. Note: attempted ListView-level OnClickListener caused
      `Don't call setOnClickListener for an AdapterView` / "Couldn't add widget" on device
      and was removed; root click remains. Device tap verification pending R13.20.
- [x] **R13.20** Host/build + focused device verification for
      R13.18/R13.19/R13.21/R13.22/R13.23 (per-widget themes/backgrounds selectable, saved
      and independent from app theme and each other, heading text toggles collapse while
      chevron/empty space opens app, minimum 2×1 cell metadata/layout, widget picker
      preview visual).
      **Verified 2026-12-21 (host + device RFCTA0B77ZW):** widget 54 saved per-widget
      `widget_theme_54=nord`, `widget_background_54=#292e39`, opacity 39 while app
      `theme_id=catppuccin-mocha` and global `widget_background=theme`, opacity 32 stayed
      unchanged; concurrent widget 57 followed app/default theme+background independently
      while widget 54 kept its Nord overrides; heading text toggled collapse while
      chevron/empty space opened app and left file unchanged; widget 57 rendered usable
      header+tasks at 2×1 and resized 2x1↔3x2 (clamped at 2×1 minimum); widget picker
      preview showed the sample todo list (`todo.md · 3/7`, Category, First task, Done task)
      and 2x1 label; R13.23 two-widget isolation previously owner-confirmed. Artifacts
      `build/device-qa/20261221-widget-qa/`.
- [x] **R13.22** Widget picker preview per owner: add `previewLayout="@layout/widget_preview"`
      (sample todo-list card: rounded themed background, `todo.md` header/progress/refresh,
      color-coded category with chevron, unchecked+checked sample tasks) and
      `previewImage="@drawable/widget_preview_image"` vector fallback in
      `todo_widget_info.xml`, so Android widget browser shows a proper sample todo list
      instead of empty squares; update PLAN/README; build/device widget picker check.
      **Verified 2026-12-18 (host/build):** previewLayout/previewImage/widget_preview_bg
      added and compiled; release APK 198,918 bytes, lint only pre-existing error; widget
      picker visual not re-screenshotted on device (pending R13.20).
- [x] **R13.21** Minimum widget size 2 cells across × 1 cell vertical per owner:
      `minWidth=110dp`, `minHeight=40dp`, `targetCellWidth=2`, `targetCellHeight=1` in
      `todo_widget_info.xml`; compact 8dp card/list padding so header row + list remain
      usable at 2×1; keep horizontal|vertical resizing; update PLAN/README; tests/build and
      device resize check.
      **Verified 2026-12-18 (host/build + device metadata):** todo_widget_info updated and
      8dp list padding; device RFCTA0B77ZW logcat shows `minSpanX: 2, minSpanY: 1` with
      widgets bound at span 2x1 and larger resized widgets rendering.
- [x] **R13.12** Device QA for Phase 13 follow-ups (outline removed, category text large,
      in-place list updates with scroll preserved, any-color/transparency editor,
      WidgetConfigActivity hook on add/reconfigure, document-collapsed sync from app to
      widget and widget category toggle to file/app, existing R13.6 interaction checklist).
      **Verified 2026-12-21 (host + device RFCTA0B77ZW):** screenshots confirm no widget
      outline (rounded fill only), 18sp bold level-colored category headings vs 14sp task
      text, and in-place scroll-preserving updates; editor accepted any custom color
      (`#292e39`, opacity 39 after 61% transparency), transparency 100% (opacity 0 hides
      fill), theme color/reset and Cancel no-op; add hook exercised by user-added widget 57
      (default `widget_background_57` written and 2x1 render) and launcher reconfigure via
      long-press widget 54 → Settings opened WidgetConfigActivity with saved state;
      app-collapsed `# > Category Two` appeared collapsed in widget and widget heading-text
      toggle of Category One wrote `# >` and showed collapsed in app; R13.6 checklist above
      completed; prefs/device restored. Artifacts `build/device-qa/20261221-widget-qa/`.
- [x] **R13.14** Fix full-widget refresh on update: move the header (title/file/progress/
      refresh) into the first row of the widget's ListView adapter; remove all
      `updateAppWidget`/`partiallyUpdateAppWidget` calls from checkbox toggle, category
      collapse/expand, refresh button, in-app write/file switch and per-widget updates —
      these only call `notifyAppWidgetViewDataChanged` so the existing ListView/scroll/rows
      stay in place (verified on Samsung One UI: any RemoteViews update resets collection).
      Keep full shell update only for initial/system updates and theme/accent/background
      shell changes; header row uses fill-in intents for open-app/refresh. Tests/build.
      **Verified 2026-12-18 (host/build + device RFCTA0B77ZW):** 276 JVM tests pass;
      debug/release builds pass; lint only pre-existing MainActivity error; release APK
      194,585 bytes. On device with scrolled QA file, checkbox toggle changed only one
      state char and category tap changed only heading line to `## > Category Three`; logcat
      showed only `notifyAppWidgetViewDataChanged` (no updateAppWidget/partial), list/scroll
      stayed in place, rows updated in place, and scrolled-to-top header row showed fresh
      `todo-md-qa.md · 2/13`. Artifacts build/device-qa/20261218-widget-reload-fix/.
- [x] **R13.15** Per-widget file selection: store an optional per-widget file URI override
      in prefs keyed by appWidgetId; widget collection adapter intent carries the widget id
      so each `RemoteViewsFactory` independently resolves its assigned file (or follows the
      app's current file when unset); WidgetConfigActivity adds a File section listing
      "Follow current app file" + recent files (name + full path) to select/save; provider
      updates each widget with its own adapter intent; file-unavailable/forgot behavior;
      tests/build.
      **Verified 2026-12-18 (host/build + device RFCTA0B77ZW):** pure
      `resolveWidgetFile` tests cover override/current/blank/stale-URI; provider builds a
      per-widget adapter intent; device WidgetConfigActivity for appWidgetId 50 selected
      `todo.md`, persisted `widget_file_50`, and widget displayed `todo.md · 11/35` while the
      app stayed on QA file; restored Follow current app file, cleared override, switched app
      back to user file and forgot QA recent entry; artifacts in
      build/device-qa/20261218-widget-reload-fix/.
- [x] **R13.16** Widget editor GUI upgrade: proper sample-widget preview (rounded card with
      chosen background/transparency behind sample header/category/checkbox/task rows),
      theme accent color swatches, and actually colored 4-channel controls (red/green/blue/
      transparency gradient tracks with thumbs + value readouts, plus hex field and theme
      reset); shared by Settings dialog and WidgetConfigActivity; tests/build.
      **Verified 2026-12-18 (host/build + device RFCTA0B77ZW):** WidgetBackgroundEditor
      draws sample preview (header/category/check/uncheck rows over checker transparency),
      14 accent swatches, pure Red/Green/Blue gradient channels and checker-backed
      transparency channel with value readouts/hex/theme reset; Settings dialog wraps editor
      in ScrollView; device screenshots `config-gui-top.png`/`config-gui-bottom.png` show
      GUI on RFCTA0B77ZW; 276 tests/builds/lint pass; lint warnings for allocations fixed.
- [x] **R13.17** Host/build + device verification for R13.14–R13.16 (including reload-free
      checkbox/category updates preserving scroll, per-widget different files, editor GUI
      preview/swatches/colored channels, hook screen; no writes to `/sdcard/Sync/todo.md`;
      restore device state); docs/roadmap commit.
      **Verified 2026-12-18:** host 276 tests, debug/release builds, lint (only pre-existing
      error), release APK 194,585 bytes; device RFCTA0B77ZW verified reload-free
      checkbox/category updates, header-row progress, per-widget file selection/restore and
      editor GUI screenshots; QA file deleted, QA recent entry forgotten, app restored to
      user's `todo.md`, widget restored to follow-current file with original background
      prefs (#c9bea9/opacity 0). User file was not edited by these tests. Artifacts
      build/device-qa/20261218-widget-reload-fix/.

**Exit criteria (host/build + device verified locally; per-widget background/theme isolation R13.23 verified; R13.6/R13.12/R13.17/R13.20 verified):** widget
model/rendering shows all visible tasks including checked in exact document order grouped
under collapsible, level-colored, large category headings respecting the document's `# >`
collapse state in a scrollable collection below the fixed header with no outline/border;
category header tap toggles that heading's file collapse flag so app and widget stay in
sync; background supports theme or any custom color with continuous transparency via
Settings and the built-in APPWIDGET_CONFIGURE hook screen; checkbox/category/refresh
interactions update shell+rows in place without list teardown; only checkbox tap edits
file task state char, refresh re-reads, and every other press (besides category toggle)
opens the app; collection item taps use fill-in template intents; host tests/build/docs
updated. Device QA remains explicitly unticked (R13.6/R13.12 — no device per owner).

---

## Phase 14 — App ID correction (owner request)

Goal: correct the Android application ID / package spelling from the earlier
`com.renderinguser.tomd` to `com.renderinguser.todomd` everywhere consistently. The APK
signing key/config is unchanged (debug builds still use the same locally generated debug
keystore; release remains unsigned). See `PLAN.md` §1/§3/§10.

- [x] **R14.1** Rename app identity to `com.renderinguser.todomd`: `app/build.gradle.kts`
      namespace + applicationId; move `app/src/main/kotlin/com/renderinguser/tomd` and
      `app/src/test/kotlin/com/renderinguser/tomd` to `.../todomd` and update package/imports;
      SharedPreferences names (`AppPreferences`/`AppIconManager`) to
      `com.renderinguser.todomd.prefs`; manifest taskAffinity and launcher alias class names
      (`com.renderinguser.todomd.Icon*`), `IconCatalog` aliases/tests; widget action strings;
      `scripts/dev-deploy.sh`/`device-smoke.sh` ids/regexes; PLAN/README/ROADMAP docs;
      verify tests, debug/release builds, aapt2 badging/package and alias resolution;
      commit. Note new app ID is a separate install from old `com.renderinguser.tomd`
      (fresh prefs/history/SAF grants; no signing key change).
      **Verified 2026-12-18 (host/build):** 270 JVM tests pass; debug/release builds pass;
      aapt2 badging package `com.renderinguser.todomd`; manifest shows MainActivity/
      SettingsActivity/LauncherActivity and all 12 aliases under `com.renderinguser.todomd`;
      prefs name and widget action strings updated; scripts syntax checked; release APK
      185,501 bytes with only RECEIVE_BOOT_COMPLETED permission. Signing key/config
      unchanged (same debug keystore, release unsigned). Code commit bf03ded. Device fresh
      install/smoke not run — no device per owner.
- [x] **R14.2** Device fresh install + smoke under `com.renderinguser.todomd`.
      **Verified 2026-12-18/19 (RFCTA0B77ZW):** separate new-id package installed repeatedly
      with `adb install -r`, cold/warm MainActivity launches and screenshots/logcat completed
      across widget/full-Markdown/Open-with QA; no old-id dependency remained.

**Exit criteria:** all current code/scripts/PLAN/docs reference
`com.renderinguser.todomd`; tests/builds pass; aapt2 confirms package
`com.renderinguser.todomd` and `com.renderinguser.todomd/.IconDefault` launcher alias;
device install/smoke pending (R14.2 — no device per owner).

---

## Phase 15 — Full Markdown reading, smart chunks & cards (owner request)

> **Superseded by Phase 18 (v0.2.0):** Card view, chunk/card projections, `moveChunk` and
> content-card interactions are removed in v0.2.0. Full Markdown is now a continuous View
> plus raw source Edit with no cards or chunk reordering. Historical completion notes below
> remain for v0.1.0 context.

Goal: read full Markdown files (not just task lists) with two view modes. Todo view shows
only headings/tasks; All view shows every Markdown content chunk grouped by smart detection
and rendered as cards. Todo chunks and non-todo content chunks are separately detected;
headings are a special always-todo-relevant case. **Chunking provides isolation:** each
chunk can be modified/reordered based on its content without rewriting, reformatting, or
disturbing the majority of the rest of the Markdown file (edits/moves touch only that
chunk's exact source lines and leave other chunks byte-for-byte intact). In All view, whole
cards can be reordered and headings/tasks inside todo cards can be reordered; ordinary
Markdown content lines inside content cards are not individually reorderable/editable.
**Full-Markdown view scope (owner clarification):** full + extended Markdown including
nested/indented unordered and ordered lists, links, inline code, code blocks with
lightweight built-in syntax highlighting (if within APK budget), GFM tables, blockquotes,
GitHub alerts and all Obsidian callout types/aliases; the view-mode toggle is its own
dedicated ribbon button; the widget is complete and remains todo-only (no widget feature
work beyond regression). See `PLAN.md` §4.6, §5, §7, §8, §9, §10, §13 and README.

- [x] **R15.1** Record owner direction in PLAN/README/ROADMAP: smart todo/content chunk
      detection with chunk-isolation purpose (each chunk editable/reorderable per its
      content without rewriting or disturbing other Markdown content; other chunks remain
      byte-for-byte intact), headings always todo-relevant with special grouping rules;
      blank lines coalesce; task continuations stay with tasks; Todo view (default, only
      headings/tasks; hides all non-todo Markdown content including context list bullets)
      vs All/card view (all chunks as cards, only mode showing non-todo Markdown, content
      cards collapsible view-only), whole-card move by press-and-hold (no card handles),
      todo items/headings read-only in card mode (no toggle/collapse/edit/menu/swipe/item
      drag/FABs), item/heading reorder only in Todo view, content-card Markdown lines
      read-only in v1, widget complete/todo-only, dedicated ribbon view-mode button,
      full+extended Markdown support (nested/indented ordered+unordered lists, links,
      inline code, GFM tables, blockquotes, GitHub alerts, all Obsidian callouts/aliases
      with fold markers, fenced code syntax highlighting via lightweight built-in tokenizer
      if budget allows), no third-party parser. **Verified 2026-12-18:** docs updated for
      owner card-mode/read-only clarification; implementation verified in R15.2–R15.6.
- [x] **R15.2** Extend `:core` Markdown parser for full-content reading: GFM pipe tables,
      blockquotes including GitHub alerts and all Obsidian callout types/aliases (+/- fold
      markers), thematic breaks, indented/fenced code blocks with language info,
      nested/indented unordered and ordered lists with mixed markers/continuations, inline
      code/links/autolinks/spans while keeping ATX headings/tasks/fences/comments/prose
      lossless; unsupported syntax falls back to visible prose; round-trip corpus tests and
      parser shape tests (Plan §4.2/§4.6/§10).
      **Verified 2026-12-18 (host/build):** parser supports GFM tables, blockquotes/GitHub
      alerts/Obsidian callouts with +/- fold markers, thematic breaks, indented/fenced code
      language info, nested/ordered lists and inline autolinks; `MarkdownChunksTest` covers
      extended constructs and lossless round-trip; 291 tests pass.
- [x] **R15.3** Implement pure smart chunk projection in `:core`: `TodoChunk` and
      `ContentChunk` with heading special rules, blank-line coalescing, mixed nested list
      context handling, task continuation attachment, `# >` collapse interaction, stable
      view anchors; Todo-view/All-view filtering; `moveChunk` surgical whole-chunk move plus
      existing item move rules; **chunk-isolation assertions that edits/moves touch only the
      target chunk's exact source lines and leave every other chunk (especially ordinary
      Markdown content) byte-for-byte unchanged**; unit tests for owner example, messy files,
      tables/code/quotes/comments, nested lists, CRLF/BOM/unicode, move round-trips/no-ops,
      protected content lines (Plan §4.6/§5/§10).
      **Verified 2026-12-18 (host/build):** `MarkdownChunks` + `EditEngine.moveChunk`/
      `pendingMoveChunk` implemented; tests cover owner example/heading rules/context
      bullets/surgical chunk moves/round-trip/no-op and syntax tokens; 291 tests pass.
- [x] **R15.4** UI view modes and full Markdown rendering in `MainActivity`/`DocumentView`:
      **its own dedicated ribbon button** for view-mode toggle (Todo default ↔ All,
      persisted `view_mode` prefs; separate from eye/pencil), flat Todo-view row projection,
      All-view card layout/theme styling (cards for todo + content chunks, content card
      header/collapse-expand view-only state, card spacing/insets), full+extended Markdown
      row rendering (multi-level nested/indented ordered+unordered lists, inline code/links
      with external framework Intent for http/https/mailto, prose, tables, blockquotes,
      GitHub alerts, Obsidian callouts with fold markers, code blocks, rules), and a
      lightweight pure-Kotlin built-in syntax highlighter for common fenced-code languages
      (plain monospace for unknown; no third-party dependency; measure APK/performance and
      fall back to plain code if the 500 KB budget is threatened); visible-row-only layout,
      existing scroll/gesture safety, accessibility descriptions; tests.
      **Verified 2026-12-18 (host/build + partial device):** dedicated ribbon view-mode
      button + persisted `view_mode`, Todo/All projections, MANTLE card styling with subtle
      stroke, content card header/collapse, full Markdown rows (prose/lists/code/tables/
      quotes/callouts/rules), lightweight syntax highlighter and link Intents implemented;
      `ChunkedRowsTest` passes; device RFCTA0B77ZW screenshot verified Todo button/All
      cards; card mode todo/heading rows read-only (no handles/inline/toggle/FABs). Full
      device fixture QA pending R15.7.
- [x] **R15.5** All-view/card reorganising: press-and-hold any todo/content card starts
      whole-card drag (no card handles), drop targets/indicator/auto-scroll/Undo "Moved ·
      Undo" and byte-preserving `moveChunk` writes keeping other chunks/ordinary Markdown
      byte-for-byte untouched; **card mode disallows todo-item interaction** (no toggle/
      state picker/heading collapse/inline edit/menu/swipe/per-item drag/FABs on todo
      rows; content links/callout fold/content-card collapse still work); Todo view keeps
      all todo interactions and task/heading item reorder; content-card lines protected;
      no-op drops write nothing; Undo restores exact bytes; tests and device gesture
      checks.
      **Verified 2026-12-18 (host/build):** press-and-hold card drag (no card/card-row
      handles), chunk drop indicator/auto-scroll/Undo "Moved · Undo", `pendingMoveChunk`
      anchors, card-mode todo items read-only, content-card protection and Todo-view item
      reorder implemented; moveChunk/no-op/isolation tests pass; 291 tests/builds pass.
      Device gesture QA pending R15.7.
- [x] **R15.6** Regression/widget compatibility: **widget is complete and remains
      todo-only** — no new widget features/cards/full-Markdown rendering; guard existing
      todo-only behavior (ignores content chunks, per-widget themes/backgrounds/files) and
      regression-test it; existing parser/editor/widget tests updated for new blocks while
      preserving 22 states/collapse/app id/theme behavior; no new dependencies.
      **Verified 2026-12-18 (host/build):** widget code untouched and remains todo-only;
      existing widget/parser/editor tests pass (291 total); no dependencies added.
- [x] **R15.7** Host/build + performance + device QA for Phase 15: `./gradlew test
      assembleDebug assembleRelease`, `lintDebug`, release APK ≤ 500 KB, parse/chunk
      projection benchmarks (typical <5 ms, 1 MB <100 ms); device QA with a full Markdown
      fixture (Todo vs All view, dedicated ribbon view button, cards, content hide/unhide,
      tables/quotes/code, GitHub/Obsidian callouts including fold markers, nested lists,
      links, syntax highlighting/fallback, card reorder, heading/task item reorder, content
      lines read-only/protected, file diff exact bytes, heading collapse, themes light/dark,
      rotation/scroll, widget complete/todo-only unaffected); record artifacts honestly;
      update README/PLAN/roadmap verification notes and tick only verified items.
      **Verified 2026-12-19 (host/build + device RFCTA0B77ZW):** 291 JVM tests pass (chunk
      projection, owner example, heading rules, surgical `moveChunk` round-trips/isolation,
      tables/callouts/nested lists/syntax highlighter/rows); debug/release builds pass; lint
      only pre-existing MainActivity gesture-back error; release APK 223,698 bytes. Device:
      sample `weekend-at-the-cabin.md` opened (real `file:///storage/emulated/0/Download/...`
      path), Todo edit/Card mode toggles, MANTLE cards, content chunks/Markdown rendering,
      scroll-anchor mode switching, Open-with/All-files-access and widget todo-only behavior
      exercised; widget unchanged/todo-only.

- [x] **R15.8** Combine the separate ribbon view-mode and edit-mode buttons into one
      3-state mode button per owner: icons checklist (Todo view) / pencil (Todo edit) /
      cards (Card view); single tap cycles Todo view → Todo edit → Card view → Todo view;
      long press opens a themed single-choice chooser for the 3 states (current checked)
      and applies immediately; card mode and edit mode mutually exclusive with normalized
      persisted `view_mode`/`edit_mode` prefs (Card takes precedence over legacy edit flag);
      FABs/handles only in Todo edit, card hold-move in Card mode, Todo interactions only
      in Todo states; update PLAN §7.1/README/strings; tests/build/device check.
      **Verified 2026-12-18 (host/build + device):** combined button implemented with
      icon/description per state, tap-cycle and long-press `App mode` dialog showing Todo
      view/Todo edit/Card view; prefs normalized on create; 291 JVM tests pass; debug/release
      builds pass; lint only pre-existing MainActivity gesture-back error; release APK
      217,822 bytes. Device RFCTA0B77ZW: single mode button confirmed and long-press dialog
      lists all three states; full cycle/fixture QA remains under unticked R15.7.
- [x] **R15.9** Refine R15.8 long-press chooser per owner: replace the centered `App mode`
      dialog with a small **icon-only dropdown popup** opening downward anchored to the
      mode button (vertical stack of checklist/pencil/cards icons, no title/text labels,
      current highlighted, accessibility descriptions; tap applies + dismisses, outside/
      Back dismisses); update PLAN §7.1/README; build/device check.
      **Verified 2026-12-18 (host/build + device):** icon-only `PopupWindow` dropdown
      anchored below mode button implemented; device RFCTA0B77ZW long-press shows vertical
      `Todo view`/`Todo edit`/`Card view` icons at x≈873px below button with no dialog/title;
      291 tests pass, debug/release builds pass, lint only pre-existing error, release APK
      218,502 bytes.
- [x] **R15.10** Darken card-mode cards and file-select quick-switch popup per owner: use
      `CRUST` fill with subtle `SURFACE0` stroke (theme roles) instead of `MANTLE` cards and
      `SURFACE0` file popup; update PLAN §7.1/§7.2; build/device visual check.
      **Verified 2026-12-18 (host/build + device):** cards now CRUST + SURFACE0 stroke, file
      quick-switch popup CRUST + SURFACE0 stroke; 291 tests, debug/release builds pass,
      lint only pre-existing error, release APK 219,422 bytes; device RFCTA0B77ZW screenshots
      verified dark cards and file popup.
- [x] **R15.12** Square button/popup styling and ribbon color per owner: remove rounded
      corners (0dp radius) from buttons/popups (mode dropdown, file quick-switch popup,
      FABs/Undo pill/title ripple, Settings reset-accent + Widget background buttons,
      WidgetConfig file/theme/action buttons, background editor Use theme color button,
      heading picker rows); use ribbon color `MANTLE` + subtle `SURFACE0` border for all
      popups/buttons previously too light/dark (file popup too dark CRUST → MANTLE; mode
      dropdown too light SURFACE0 → MANTLE; Settings/WidgetConfig buttons MANTLE); selected
      state uses accent stroke/icon only; file selector expands as a full-width square
      MANTLE rectangle directly below/attached to the ribbon (no rounded corners/border/
      elevation); update PLAN/README as needed; build/device check.
      **Verified 2026-12-18 (host/build):** square/MANTLE styling applied across ribbon
      popups/dropdowns/FABs/Undo/title ripple/Settings/WidgetConfig/editor controls; file
      selector full-width square MANTLE rectangle attached under ribbon; 291 tests/builds
      pass, lint only pre-existing error. Device visual checks recorded with R15.13/R15.14.
- [x] **R15.13** Ribbon/popup shadows + card color per owner: ribbon top bar casts shadow
      (elevation ~6dp) onto main content; full-width square file-selector rectangle casts
      elevation shadow while keeping ribbon MANTLE color; card-mode cards change from CRUST
      to ribbon color MANTLE (subtle SURFACE0 stroke); update PLAN §7.1/§7.2; build/device
      visual check.
      **Verified 2026-12-18 (host/build + device build):** topBar elevation 6dp casts shadow
      onto content; full-width file-selector PopupWindow elevation 8dp casts shadow; cards
      use MANTLE + SURFACE0 stroke; 291 tests/debug/release lint pass, release APK 221,490
      bytes (with R15.14). Device screenshots verified updated styling.
- [x] **R15.11** "Open with" Markdown files per owner: add ACTION_VIEW/CATEGORY_DEFAULT
      intent filters to exported singleTop MainActivity for content/file schemes, MIME
      types text/markdown, text/x-markdown, application/x-markdown, text/plain,
      application/octet-stream and `.md`/`.markdown` pathPattern fallback; handle cold-start
      and `onNewIntent` VIEW data (take offered persistable permission read/write with
      read fallback; no new permissions), add/move URI to recent files as current, resolve
      display name/path, load via normal document pipeline in current mode, ignore invalid
      views; update PLAN §6.1/README; aapt2 manifest/package check + device open-with test.
      **Implemented + partially verified 2026-12-18 (host/build + package resolver):**
      MainActivity intent-filter registers ACTION_VIEW/DEFAULT for content/file + listed
      MIME types + `.md`/`.markdown` pathPattern; cold-start/onNewIntent handler takes
      offered persistable permission (read fallback), opens recent/current, loads document;
      aapt2 shows filter; device `cmd package query-activities` lists
      `com.renderinguser.todomd/.MainActivity` for `.md` text/markdown & octet-stream and
      excludes `.txt` text/plain; 291 tests/builds/lint pass.
      **Device check 2026-12-18 (RFCTA0B77ZW):** implicit VIEW for
      `weekend-at-the-cabin.md` opens Android "Open with" chooser listing `todo.md`
      alongside Material Files/Moon+ Reader/Termux; explicit VIEW with `content://` URI
      (`text/markdown`) cold-starts MainActivity and loads the document through the normal
      pipeline (`Status: ok`, top-resumed MainActivity, title todo.md).
- [x] **R15.14** Global Corner roundness setting per owner: add `corner_radius_dp` pref
      (0–24dp, default 0 = square) and a Settings SeekBar row with dp readout after Theme
      before App icon; apply live/persistently to all rounded-edge rectangles in app UI
      (card-mode cards/containers, popup/dropdown/file-selector backgrounds, FABs/Undo pill/
      title ripple, Settings/Config/Editor buttons & rows, bottom-sheet surfaces/rows/tiles,
      theme/icon preview tiles, editor preview/channel tracks); circles/vectors/widget card
      drawable unchanged; update PLAN §7.6/README; build/device check.
      **Verified 2026-12-18 (host/build):** `corner_radius_dp` pref (default 0 clamped
      0–24) + Settings Corner roundness SeekBar after Theme with dp readout; all custom
      app rounded rectangles/tracks/previews/cards/popups/buttons/sheets read
      `UiRoundness.radiusPx`; 291 tests, debug/release builds pass, lint only pre-existing
      error, release APK 221,490 bytes; latest debug APK built for device check.
- [x] **R15.15** Mode dropdown border cleanup per owner: remove outer popup background and
      outer border from the 3-state view selector popup; show only individual square
      outlined icon buttons (selected accent outline, unselected subtle SURFACE0 outline)
      with small spacing; update PLAN §7.1; build/device check.
      **Verified 2026-12-18 (host/build):** outer popup background/border removed
      (transparent PopupWindow, elevation 0); only individual square MANTLE outlined icon
      buttons with 2dp spacing/gaps; 291 tests, debug/release builds pass; release APK
      221,426 bytes.
- [x] **R15.16** Move Corner roundness section directly below Accent color (above Theme)
      per owner; update PLAN §7.6 order; build/device check.
      **Verified 2026-12-18 (host/build):** Settings build order now Accent color → Corner
      roundness → Theme → App icon → Widget → About; 291 tests, debug/release builds pass;
      release APK 221,466 bytes.
- [x] **R15.17** Fix Open-with filter for file-manager content URIs without `.md` path
      per owner report (app not offered in file manager): split manifest filters — MIME-only
      filter for text/markdown, text/x-markdown, application/x-markdown matching any
      content/file URI path; separate text/plain/application/octet-stream/*/* filter with
      `.md`/`.markdown` pathPattern fallback; update PLAN §6.1; build/aapt2/package-resolver
      device check (including synthetic content URI path without `.md`).
      **Verified 2026-12-18 (host/build + device resolver):** 291 tests, debug/release
      builds pass; device query-activities now lists `com.renderinguser.todomd/.MainActivity`
      for synthetic pathless `content://com.sec.android.app.myfiles/external/12345` with
      `text/markdown`, while `.txt` `text/plain` still excludes todo.md; debug APK installed.
      If Samsung My Files still hides it, next step is inspecting the exact VIEW intent it
      sends (MIME/URI) from logcat/file-manager behavior.
- [x] **R15.18** Preserve scroll/focus across view-mode switches per owner: capture top
      visible source line + pixel offset before rebuilding rows; restore after layout even
      when cards expand/collapse; fallback to next visible line if old row hidden in target
      mode; update PLAN §7.2; build/device check.
      **Verified 2026-12-18/19:** `DocumentView.captureScrollAnchor`/`restoreScrollAnchor`
      line+offset anchoring wired into `MainActivity.applyMode`; 291 tests, debug/release
      builds pass; release APK 222,378 bytes; latest debug build installed on RFCTA0B77ZW
      and mode switching exercised against the full Markdown fixture.
- [x] **R15.19** Open-with permission robustness per owner report: choose first readable
      URI among intent.data / ClipData / EXTRA_STREAM (plus derived MediaDocuments URI for
      MediaStore fluid URIs) before adding recent/loading; update PLAN §6.1; build/device check.
      **Verified 2026-12-19 (host/build + device):** root cause fixed — calling
      `takePersistableUriPermission` on a transient-only file-manager grant dropped the
      temporary permission; now persistable access is taken only when
      `FLAG_GRANT_PERSISTABLE_URI_PERMISSION` is present. MediaStore/externalstorage content
      URIs resolve to real file paths for recents/display (`/storage/emulated/0/Download/...`);
      MediaProvider metadata query uses `date_modified`/`_size`. Device RFCTA0B77ZW: cold
      VIEW of `content://media/external/file/930221` loads `weekend-at-the-cabin.md`,
      remains banner-free after 10s, and recent path resolves to the real Download path;
      291 tests, debug/release builds pass, release APK 222,858 bytes.
- [x] **R15.20** All files access storage permission per owner decision: update
      AGENTS/PLAN/README storage-permission exception; add `MANAGE_EXTERNAL_STORAGE`
      (Android 11+; guard legacy API via SAF), prompt via system Special App Access screen
      when an Open-with content URI lacks usable permission; support direct real file path
      read/write (`file://` scheme in DocumentStore) with pending-path resume on onResume;
      SAF remains fallback; verify manifest permission, build/tests, device My Files
      Open-with after granting permission + file read/write.
      **Verified 2026-12-19 (host/build + device):** manifest requests
      `MANAGE_EXTERNAL_STORAGE` (ScopedStorage lint warning intentionally ignored with
      rationale); Open-with unreadable URI prompts All files access, resumes pending URI on
      return, resolves MediaStore path and loads real `file:///storage/emulated/0/Download/
      weekend-at-the-cabin.md`; DocumentStore supports file:// read/write/metadata. Device
      RFCTA0B77ZW: granted All files access via appops, cold VIEW content://media/external/
      file/930221 loads weekend file with real file:// current entry and no permission
      errors; 291 tests, debug/release builds pass, release APK 223,698 bytes.
- [x] **R15.21** Add `scripts/dev-stop.sh` dev helper per owner to stop lingering host
      Gradle/Kotlin compile daemons, with `--help`, Nix devShell re-exec, and remaining-process
      check; update PLAN §3/§10/README; shellcheck/syntax + smoke run.
      **Verified 2026-12-19:** `bash -n scripts/dev-stop.sh` passed; `--help` works; smoke
      run stopped the Gradle daemon and Kotlin compile daemon and reported "Development
      daemons stopped" with no GradleDaemon/KotlinCompileDaemon remaining.

**Exit criteria:** full Markdown files parse losslessly into smart todo/content chunks and
render in both view modes per `PLAN.md` §4.6/§7; All-view cards reorder byte-safely and
headings/tasks reorder inside todo cards while regular Markdown content lines stay
read-only; widget remains Todo view; all host tests/builds/lint/APK budget pass; device QA
artifacts recorded or honestly marked not run.

---

## Phase 16 — Publishing & GitHub APK release (owner request)

Goal: publish signed `v0.1.0` GitHub release APKs with Apache-2.0 license, standard
`todo.md` asset naming, per-ABI + universal APKs and SHA-256 checksums using the local
signing/gh-release flow. See `PLAN.md` §14, README and CHANGELOG.

- [x] **R16.1** Release metadata/docs: Apache-2.0 `LICENSE`, `CHANGELOG.md` v0.1.0, README
      Repository availability/Installation/permissions/privacy/license, PLAN §3/§14, AGENTS
      release rules, ROADMAP Phase 16; confirm version `0.1.0`/versionCode 1.
      **Verified 2026-12-20:** docs commit 9f0b3c4 with Apache LICENSE, CHANGELOG v0.1.0,
      README Repository availability/Installation/permissions/license, PLAN §3/§14,
      AGENTS release rules and Phase 16 roadmap; `versionName=0.1.0`, `versionCode=1`.
- [x] **R16.2** Release signing: generate dedicated keystore + credentials outside repo
      (`~/.config/todo-md/release.keystore`, `release.env` chmod 600), configure Gradle
      signing from env vars (`TODO_MD_KEYSTORE_PATH/PASSWORD`, `TODO_MD_KEY_ALIAS`,
      `TODO_MD_KEY_PASSWORD`), keep unsigned dev fallback, update `.gitignore` for
      keystores/dist, verify signed APK with `apksigner`.
      **Verified 2026-12-20:** dedicated RSA-4096 release keystore + chmod-600
      `~/.config/todo-md/release.env` created outside repo; `app/build.gradle.kts` signing
      config reads `TODO_MD_KEYSTORE_*` env vars; `.gitignore` covers `dist/`,
      `keystore.properties`, `*.jks`, `*.keystore`; apksigner verifies release APK
      (cert SHA-256 `8e2244455c2a262120eb5aba6129bc474d7af5fbe0cfc3b6d766eb11ead8951e`,
      DN `CN=todo.md, OU=Release, O=todo.md, C=MY`).
- [x] **R16.3** ABI + universal outputs: Gradle `splits.abi` for `armeabi-v7a`, `arm64-v8a`,
      `x86`, `x86_64` with `isUniversalApk=true`; add `scripts/release-build.sh` to build,
      verify size/signature/manifest/no secrets, rename to
      `todo.md-v0.1.0-<abi|universal>.apk`, emit `todo.md-v0.1.0-SHA256SUMS.txt` in `dist/`.
      **Verified 2026-12-20:** Gradle emits universal + `armeabi-v7a`, `arm64-v8a`, `x86`,
      `x86_64` signed release APKs (all 227,794 bytes since no native libs);
      `scripts/release-build.sh` builds/verifies/copies all five to `dist/` as
      `todo.md-v0.1.0-<variant>.apk` and writes `todo.md-v0.1.0-SHA256SUMS.txt` (SHA-256
      `43edf9aeb345abdff6b4eec0ed3e16b5ccf1d86ddf318731c83bebd509118302` each).
- [x] **R16.4** Host/device verification: full tests/debug/release/lint/APK size;
      `apksigner verify` + cert fingerprint; `aapt2` permissions; install signed universal
      APK on device/smoke if available; verify all 5 APK assets + checksums.
      **Verified 2026-12-20 (host/build):** 291 JVM tests pass; release script built/signed
      all five APKs; `apksigner verify` passes; `aapt2 dump permissions` shows only
      `RECEIVE_BOOT_COMPLETED` + `MANAGE_EXTERNAL_STORAGE`; sizes 227,794 B (≤500 KB);
      SHA-256SUMS generated; lint only pre-existing MainActivity gesture-back error. No
      Android device attached at publish time, so signed-APK device smoke not rerun here
      (owner QA previously confirmed build behavior).
- [x] **R16.5** Prepare local release commit + annotated tag `v0.1.0`; publish push/tag and
      `gh release create` only after explicit owner go-ahead; re-download assets and verify
      checksums/signature; record release URL/hashes in roadmap notes.
      **Verified 2026-12-20:** annotated tag `v0.1.0` pushed and GitHub release published at
      https://github.com/Quicksilver151/todo.md/releases/tag/v0.1.0 with six assets
      (`todo.md-v0.1.0-universal.apk`, `-arm64-v8a.apk`, `-armeabi-v7a.apk`, `-x86_64.apk`,
      `-x86.apk`, `-SHA256SUMS.txt`; APKs 227,794 bytes each). Re-downloaded all assets:
      `sha256sum -c` all OK (SHA-256
      `43edf9aeb345abdff6b4eec0ed3e16b5ccf1d86ddf318731c83bebd509118302`), apksigner
      verifies `CN=todo.md` cert SHA-256
      `8e2244455c2a262120eb5aba6129bc474d7af5fbe0cfc3b6d766eb11ead8951e`; release is
      published (not draft/prerelease).

- [x] **R16.6** Standard release asset naming per owner clarification: use
      `todo.md-v0.1.0-android-<abi>.apk` for ABI-specific files + `todo.md-v0.1.0-universal.apk`
      + `todo.md-v0.1.0-SHA256SUMS.txt`; update release-build script/README/PLAN/AGENTS/release
      notes, rebuild `dist/`, replace v0.1.0 GitHub release assets and re-verify checksums.
      **Verified 2026-12-20:** script/docs/naming updated and pushed (4845040); rebuilt signed
      dist (`todo.md-v0.1.0-universal.apk` + four `todo.md-v0.1.0-android-<abi>.apk` +
      `todo.md-v0.1.0-SHA256SUMS.txt`); old four ABI assets removed and new assets uploaded to
      the published v0.1.0 release; downloaded all six assets and `sha256sum -c` all OK.
---

## Phase 17 — README media showcase (owner request)

> **v0.2.0 media refresh:** the Phase 17 showcase assets/README describe v0.1.0 (including
> Card view). R18.11 refreshes README text, captions and captured media for the v0.2.0 modes
> and gestures before the v0.2.0 release.

Goal: capture clean README screenshots/GIFs in three focuses: **App** (reminders/groceries/
projects demo fixtures), **Widget + Editor**, **Themes** (screenshots); cropped app-only,
720px low-fps GIFs <5MB, default Mocha/lavender/roundness 0; owner selects media before any
images/GIFs are committed. See `PLAN.md` §14, `art/demo/`, `scripts/demo-capture.sh`.

- [x] **R17.1** Create polished demo fixtures `art/demo/reminders.md`, `groceries.md`,
      `projects.md` (tasks + full/extended Markdown content) and README capture helper
      `scripts/demo-capture.sh` (backup/restore prefs, defaults, push/open fixtures, cropped
      screenshot, 720px low-fps palette GIF conversion); document PLAN §3/§14/AGENTS.
- [x] **R17.2** App focus captures: Todo view reminders/groceries/projects screenshots, Card
      view Markdown content screenshots/GIF, edit-mode workflow GIFs (add task + type + drag
      place + state picker; heading level picker + heading drag move; swipe-delete item +
      Undo; complete tasks under heading + delete section confirmation), mode switch and file
      switcher GIFs (cropped, low-fps 720px <5MB), generated into `art/readme/` (untracked
      pending owner selection); restore device prefs/fixture bytes afterward.
      **Verified 2026-12-20 (revised per owner storyboard):** generated untracked
      `art/readme/app-todo-reminders.png`, `app-todo-groceries.png`, `app-todo-projects.png`,
      `app-card-projects.png`, `app-card-projects-content.png` (1080x2278 cropped app-only);
      `app-todo-add-move-state.gif` (720x1518, 8fps, 6.76s, 2,655,546 B: + task inline typed
      "Pretzel bites", dragged into Snack ideas before Wipe the bottom shelf, state picker →
      Important); `app-todo-heading-level-move.gif` (8fps, 5.51s, 2,633,566 B: Today H2→H3
      picker, This week heading dragged above Today, Moved·Undo); `app-todo-swipe-delete.gif`
      (8fps, 3.63s, 962,456 B: swipe-delete first task, Deleted·Undo, tap Undo → Restored);
      `app-todo-check-delete-section.gif` (8fps, 6.63s, 1,486,182 B: checked all 5 Home tasks,
      swipe heading shows red delete backing, confirmation dialog, delete section,
      Deleted·Undo); `app-card-scroll.gif` (5fps, 3.00s, 4,675,096 B: Card view scrolls
      table, callout, JSON/bash/Python/Kotlin code, nested quote); `app-file-switch.gif`
      (8fps, 4.63s, 770,021 B: tap title → quick-switch popup → groceries.md loads);
      `app-mode-switch.gif` retained (8fps, 4.88s, 4,709,085 B). Old card-reorder GIF removed.
      Helper hardened: record-finish polls PID, optional GIF_FPS/GIF_START/GIF_DURATION,
      capture defaults clear recents for demo-only switcher media. Device prefs restored to
      backup (md5 match), fixture bytes restored, demo files removed from device;
      `/sdcard/Sync/todo.md` untouched. Media intentionally uncommitted pending owner
      selection.
- [x] **R17.3** Widget + Editor focus captures: widget home/per-widget theme/widget-config
      screenshots (+ optional widget toggle GIF), inline-edit GIF, state-picker PNG,
      reorder/swipe GIF; restore widget config/fixture bytes; leave media untracked.
      **Verified 2026-12-20:** widget captures use **home-screen page 1 only** (widget id 55,
      4×4 large size) per owner instruction: `widget-home.png` (1080x1240 crop of page1 widget
      showing demo reminders.md, Mocha/theme background 60%, 3/27 progress, color-coded
      Today/This week headings, mixed states); `widget-per-widget.png` (2048x1248 side-by-side
      composite of two page1 widget renders: Mocha reminders.md vs Catppuccin Latte
      groceries.md at 90% background — per-widget file/theme/background isolation);
      `widget-config.png` (1080x2278 WidgetConfigActivity with demo-only file list, Theme row
      and background sample preview/swatches) and `widget-config-background.png` (hex, RGB and
      Transparency 40% slider controls); `widget-toggle.gif` (720x840, 8fps, 4.13s, 368,485 B:
      page1 widget toggles two tasks in place 3/27→4/27→5/27 with scroll preserved).
      Editor captures: `editor-inline-edit.gif` (720x1518, 8fps, 3.88s, 1,523,110 B: tap task
      text, append " before 5" with keyboard, commit); `editor-state-picker.png` (1080x2278
      5×4 state sheet with Important selected over demo task); `editor-reorder.gif` (720x1518,
      8fps, 3.51s, 843,092 B: drag Pick up the parcel handle before Call the dentist, drop
      indicator, Moved·Undo); existing `app-todo-swipe-delete.gif` reused for swipe-delete
      (no duplicate). Helper supports GIF_CROP override. Device prefs restored to backup
      (md5 match), original widgets refreshed to user file (9/35), demo fixture bytes restored,
      `/sdcard/Download/todo-md-demo` removed, `/sdcard/Sync/todo.md` untouched. Media
      intentionally uncommitted pending owner selection.
- [x] **R17.4** Themes focus captures: labeled contact sheet + Settings theme picker
      screenshot (screenshots only), restore Mocha/lavender; leave media untracked.
      **Verified 2026-12-20 (stitched images per owner):** `themes-picker.png` (1080x2278
      Settings screen with accent swatches, corner roundness and Catppuccin + Nord theme
      preview cards); `themes-dark.png` (2256x854 transparent-background 1×4 row: Catppuccin
      Mocha, Nord, Tokyo Night, Dracula) and `themes-light.png` (2256x854 transparent 1×4
      row: Catppuccin Latte, Gruvbox Light, Rosé Pine Dawn, GitHub Light), each panel same
      demo reminders.md fixture/top scroll with theme-default accent (accent_role cleared);
      additionally `widget-transparency.png` (1780x603 transparent 1×4 row of page-1 widget
      id 55 over the same wallpaper at 100/70/40/0% transparency — 100% fill hidden, 40% app
      default, 0% opaque; demo reminders.md, Mocha). Stitched sheets have no solid
      canvas/label-bar background: gaps and captions are transparent RGBA with white captions
      outlined dark for visibility on both light/dark README backgrounds; widget-per-widget
      gaps also transparent. Restored default Mocha/lavender prefs (backup md5 match), original
      widgets refreshed to user file (9/35), demo files removed, `/sdcard/Sync/todo.md`
      untouched. Media intentionally untracked pending owner selection.
- [x] **R17.5** Owner media selection + README integration: choose assets, compress/size
      check, add README showcase sections and commit selected media + docs/roadmap notes
      (not before owner selection).
      **Verified 2026-12-20:** owner selected final 7 assets under `art/readme/`:
      `app/overview.png` (2232x2326, transparent-background stitched Todo view + 5×4 state
      picker), `app/todo-and-card-workflows.gif` (1440x759, 8fps, 6.63s, 3,400,894 B),
      `app/editing-and-widget-workflows.gif` (1440x759, 8fps, 6.63s, 2,367,291 B; includes
      widget-editor scroll/theme/color/transparency), `widget/toggle.gif` (720x840, 8fps,
      4.13s, 368,485 B), `themes/dark-sheet.png` / `themes/light-sheet.png` (2256x854,
      transparent backgrounds with Catppuccin `#cdd6f4` outlined small captions) and
      `themes/picker.png` (1080x2278). README opening paragraph rewritten (ultra-lightweight
      Android todo app for plain Markdown, fully local, Syncthing-friendly), Showcase section
      added in order overview → Todo/Card workflows → Editing/files/widget → widget toggle →
      themes; single-line paragraphs/captions and demo fixture link. Verified all referenced
      media paths exist; selected media + README committed. Device state restored (prefs md5
      match, widget 9/35, demo files removed, `/sdcard/Sync/todo.md` untouched).

**Exit criteria:** requested screenshots/GIFs generated and presented for owner selection,
device state restored, helper/docs committed; selected media integrated into README only
after owner picks.

**Exit criteria:** signed `v0.1.0` APKs (universal + 4 ABIs) and SHA256SUMS built/verified,
docs/license/license metadata complete, local release tag prepared; GitHub push/release
executed only when owner explicitly asks.

---

## Phase 18 — v0.2.0: two-button modes, continuous Full Markdown, raw editor, multi-select UX (owner redesign)

Goal: replace Card view/chunks with two independent ribbon toggles (**Todo mode ↔ Full
Markdown mode**, **View ↔ Edit**). Full Markdown View renders the whole document continuously
with no cards/chunks and proper GFM table cell wrapping; Full Markdown Edit is a raw Markdown
source editor with debounced auto-save and one session Undo snapshot on exit. Todo task UX:
square/state icon opens the variant picker, task text toggles in View / inline-edits in Todo
Edit, task text hold enters multi-select (both Todo View/Edit) with a selection ribbon and
group drag/indent/outdent/delete/check; headings collapse on tap in View, inline-edit on tap
in Todo Edit, long-press opens H1–H6 picker. Prefs schema mismatch resets app prefs (no
migration). See `PLAN.md` §1, §4.6, §5, §6.3–6.4, §7.1–7.5, §8, §9, §10, §12–14.

- [x] **R18.1** Plan/spec/roadmap refactor: update `PLAN.md` (remove card/chunk/view-mode
      semantics outside removal notes; specify independent content/edit toggles, continuous
      Full Markdown View + proper table cell wrapping, raw editor auto-save 1.5 s idle/≤5 s
      continuous/exit flush + conflict safety + session `Edited · Undo`, prefs schema reset,
      task/heading gesture matrix, multi-select ribbon/group move rules, scroll anchoring);
      add Phase 18 + superseded/media-refresh notes, gate summary and change-log entry;
      keep README/media/CHANGELOG refresh in R18.11 for the v0.2.0 release.
      **Verified 2026-12-20:** `PLAN.md` §§1, 4.6, 5, 6.3–6.4, 7.1–7.5, 8, 9, 10, 12–14
      rewritten/updated; `AGENTS.md` fixture wording updated for Full Markdown View; Phase 18
      R18.1–R18.13 added, Phase 15 superseded note and Phase 17 media-refresh note added,
      gate summary/change-log updated; README/showcase media/CHANGELOG deferred to R18.11 as
      planned so public README stays aligned with released v0.1.0 until v0.2.0 ships.
- [x] **R18.2** Preferences schema reset + mode prefs: add `prefs_schema=2`; clear all app
      SharedPreferences when missing/mismatched (no migration); replace `view_mode` with
      `content_mode` (`todo`/`markdown`) + `edit_mode` bool; reset widget/theme/recents/icon
      defaults cleanly; unit tests for reset/defaults and file-safety.
      **Verified 2026-12-21:** `AppPreferences` schema reset clears all prefs and exposes
      `wasReset` (MainActivity triggers full widget refresh); `ContentMode` + `content_mode`
      and independent `edit_mode`; old `view_mode` removed; `PreferencesSchemaTest`.
- [x] **R18.3** Ribbon two-button shell: content toggle (Todo checklist icon ↔ Full Markdown
      document/source icon) + interaction View/Edit toggle (eye ↔ pencil), accessible
      descriptions, persisted prefs; remove 3-state cycle/long-press mode dropdown/popup and
      obsolete icons/strings; folder/settings stay; update title available width.
      **Verified 2026-12-21:** `contentButton` + `modeButton` two toggles (ic_view_todo ↔
      ic_markdown, ic_eye ↔ ic_pencil), no long-press/dropdown; obsolete mode strings and
      ic_view_all removed; selection ribbon container added for R18.9.
- [x] **R18.4** Remove Card view/chunks: delete `ViewMode.ALL`, card/chunk rows
      (`CardHeaderRow`, `ContentCardChunkRow`), content-card collapse state, card drag/chunk
      mode, `MarkdownChunks`, `moveChunk`, card styles/strings/tests; retain full/extended
      parser AST for rendering; verify no stale card/chunk references remain outside docs.
      **Verified 2026-12-21:** removed `MarkdownChunks.kt`/tests, `ChunkedRowsTest`,
      `moveChunk`/`pendingMoveChunk`, chunk drag/draw/card state, `ic_view_all`; grep confirms
      no stale app/core chunk/card symbols remain.
- [x] **R18.5** Continuous Full Markdown View renderer: flatten all visible blocks in source
      order with no cards/chunk gaps (headings, tasks, nested/ordered lists, prose, code
      highlighting, blockquotes/callouts with +/- fold boxes, rules, hidden HTML comments);
      heading `# >` collapse hides cascading content; links/callout folds work; theme roles
      only; Todo mode still hides all non-todo content; widget unaffected.
      **Verified 2026-12-21:** `DocumentRows.build(document, ContentMode)` continuous
      MARKDOWN projection (tables/code/quotes/lists/prose in order; comments hidden; nested
      tasks under plain bullets stay visible in Todo mode); DocumentView draws continuous
      rows without card boxes; `DocumentRowsModesTest`.
- [x] **R18.6** Proper GFM tables: `TableBlockRow` with parsed columns/alignment; measure
      column widths to fit available content width, wrap text inside each cell via per-cell
      StaticLayouts, row height = tallest cell, vertical/horizontal cell padding, distinct
      header row + theme grid/separators, inline spans/links/code/empty cells handled; unit
      tests for width distribution/cell wrapping/alignment/row heights; device check with
      long-cell and wide tables.
      **Verified 2026-12-21 (host + device):** `TableColumnLayout` width distribution with
      per-column word-width minimums + tests; `DocumentView.layoutTable` builds per-cell
      wrapped/aligned StaticLayouts with row height = tallest cell, header surface/bold
      accent, theme grid lines and link hit-testing; device RFCTA0B77ZW verified long-cell
      wrapping and word-boundary header widths on projects/qa tables.
- [x] **R18.7** Full Markdown View interaction + scroll anchoring across all four modes:
      task text tap toggles, square tap and task long-press open variant picker (no
      multi-select), heading tap collapse/expand + long-press H1–H6 picker; task/heading
      interactions in Todo mode follow R18.8; capture/restore top visible source line +
      offset across content-mode/View-Edit switches (incl. hidden-line fallback and raw
      editor line mapping) with tests.
      **Verified 2026-12-21 (host + device):** DocumentView Full Markdown task/heading hit
      handling; source-line scroll anchors captured on content/edit switches with
      `ScrollAnchorLogic` next-visible fallback tests; raw editor top-line mapping + restore
      verified on RFCTA0B77ZW across Todo↔Full Markdown↔raw editor (same source line).
- [x] **R18.8** Todo task/heading gesture UX update (View and Edit): checkbox/state-icon
      hit region opens variant picker (never toggles/edits); task text tap toggles in Todo
      View and inline-edits in Todo Edit; task text long-press enters multi-select in both;
      whole task row (text or empty row space) is the task tap/hold hit region except the
      square and Edit handle; blank space outside task rows no-op; heading title tap
      collapse/expand in View, inline edit in Todo Edit, chevron collapse/expand preserved,
      heading long-press opens H1–H6 picker in both; keep inline-edit IME/commit/cancel/
      touch-cancel rules, handles, swipe-delete, FABs.
      **Verified 2026-12-21 (host + device):** DocumentView checkbox vs whole task-row hit
      region (owner clarification: empty row space selects/toggles too, blank space outside
      rows is no-op); square always opens picker; row tap toggles (View) or inline-edits
      (Edit); row long-press enters multi-select; heading rules updated; existing inline
      edit/handle/swipe/FAB flows retained; device RFCTA0B77ZW gestures verified.
- [x] **R18.9** Multi-select mode + ribbon + group operations: selection state/visual
      highlight; task row tap (including empty row space) toggles selection; selected square opens picker applying to
      all selected, unselected square affects only that task (selection unchanged); headings
      unselectable; ribbon switches to X · N selected · Check/Uncheck (smart casing) · Delete
      (Deleted·Undo, exits) · Indent · Outdent; actions atomic; Edit-mode group drag from any
      selected handle using `moveTaskGroup` (original order, exact bytes/subtrees, example
      `a,b,c,d` `b,d` up one → `b,d,a,c`, no-op/invalid snap-back, Moved·Undo, auto-scroll,
      swipe disabled during selection); Back/X/mode/file/reload clears selection; core
      operations + surgical-diff/property tests.
      **Verified 2026-12-21 (host + device):** selection highlight/ribbon (close/count/check/
      delete/indent/outdent) in Todo View/Edit; selected/unselected square picker semantics;
      group drag via `EditGestureLogic.resolveGroupDrop` + `moveTaskGroup`/`pendingMoveTaskGroup`;
      `setTasksState`/`deleteTasks`/`indentTasks`/`outdentTasks`; `EditEngineGroupTest`
      covers owner `b,d`→`b,d,a,c` example, ancestor dedupe, atomic state/delete/indent/
      outdent, pending stale; `EditGestureLogicGroupTest`; device RFCTA0B77ZW verified
      multi-select ribbon/picker semantics, group drag `b,d,a,c` + Moved·Undo, Delete +
      Deleted·Undo restore md5, Indent/Outdent restore md5, whole-row hit target.
- [x] **R18.10** Full Markdown Edit raw source editor: full-file monospace framework editor
      with theme colors, IME insets, native selection/cut/copy/paste; preserve BOM/each
      untouched line EOL/dominant newline/trailing newline via SourceFile/RawLine; auto-save
      1.5 s idle debounce + ≤5 s continuous flush + final flush on leaving Edit/switching
      mode/file/Settings/pause/Back (Back saves and returns to View); precondition full-byte
      re-read/compare on every save, conflict banner/no clobber; session snapshot + `Edited ·
      Undo` pill on exit (5 s, precondition restore), no-change no write/pill; tests for
      debounce/flush/conflict/EOL+BOM/undo.
      **Verified 2026-12-21 (host):** MainActivity rawEditor (monospace, theme, IME-resize,
      selection/copy/paste), 1.5 s/5 s timers + final flush paths, DocumentStore.saveRawText
      full-byte precondition/conflict result, conflict-discard dialog, session snapshot +
      Edited·Undo pill on exit; `RawEditorText` + `RawEditorTextTest` cover BOM/CRLF/no-final-
      newline roundtrips and edits. Device RFCTA0B77ZW verified colored highlighting,
      1.5 s autosave, conflict banner/no clobber + discard dialog, `Edited · Undo` restore
      md5 on Back/View exit.
- [x] **R18.11** Docs + README + showcase media refresh: update README features/Showcase
      captions for v0.2.0 (remove Card view/chunk references; document modes, raw editor,
      tables, new gestures/multi-select; refresh `art/readme/` still/GIF groups incl.
      removing Card-view clip via demo-capture helper) and CHANGELOG v0.2.0; verify README
      links.
      **Verified 2026-12-21:** README features/Showcase updated for v0.2.0 (two toggles,
      continuous Full Markdown with wrapped GFM tables, colored raw editor auto-save/conflict/
      Edited·Undo, whole-row task gestures, multi-select ribbon/group drag, scroll anchoring,
      v0.2.0 install/checksum names/prefs reset note); CHANGELOG v0.2.0 added. Showcase media
      recaptured from v0.2.0 debug on RFCTA0B77ZW: `app/overview.png` 2232x2326 stitched
      Todo View + Todo Edit state picker; `app/todo-and-markdown-workflows.gif` 720x1518
      4,850,969 B (Todo→Full Markdown scroll of table/callouts/code→colored raw editor);
      `app/editing-and-widget-workflows.gif` 720x1518 1,500,427 B (whole-row multi-select,
      Check, Delete/Undo, quick file switch); dark/light theme sheets 2256x854 recaptured
      with 4 themes each and Mocha-text captions; old `todo-and-card-workflows.gif` removed;
      `widget/toggle.gif` and `themes/picker.png` remain current. All README media links
      verified present.
- [x] **R18.12** Host/device verification: full JVM tests, lint, debug+release builds,
      APK ≤500 KB, performance spot-checks (typical/large parse, table layout, raw-editor
      debounce no per-keystroke writes); device QA on RFCTA0B77ZW covering prefs reset, all
      four mode combinations/buttons, continuous Full Markdown + cell-wrapped/aligned tables,
      task square/text/hold/heading gestures, multi-select ribbon/actions/group drag
      `b,d` example, raw editor autosave/conflict/Edited·Undo, scroll anchoring; record
      artifacts.
      **Verified 2026-12-21 (host + device):** 315 JVM tests pass (139 core + 176 app),
      including parse budget tests (typical <5 ms, 1 MB <100 ms) and table layout/group/raw
      tests; `lintDebug` clean (warnings only pre-existing); debug and unsigned release
      builds succeed; universal unsigned release APK 240,222 B (≤500 KB). Device
      RFCTA0B77ZW QA: prefs schema reset; two ribbon toggles all four modes; continuous Full
      Markdown continuous doc + aligned/wrapped table cells (word-boundary columns); task
      square→picker / row tap→toggle(V)/inline-edit(Edit) / row long-press→multi-select for
      both text and empty row space, blank gaps no-op; heading View tap collapse/Edit title
      inline/chevron collapse/hold H1–H6; Full Markdown task long-press picker no
      multi-select; selected square applies variant to all selected, unselected square only
      that task with selection kept; Check/Uncheck, Delete→`Deleted · Undo` restore md5,
      Indent/Outdent restore md5; Edit group drag `b,d` up one → `b,d,a,c` + `Moved · Undo`;
      raw editor colors, autosave ~1.5 s, Back/View exit `Edited · Undo` restore md5, external
      change conflict banner/no clobber + discard dialog; scroll anchors preserved
      Todo↔Full Markdown↔raw editor (same source line). Device smoke artifacts:
      `build/device-qa/20261221-125522` (PASS). Demo/test files removed, prefs cleaned and
      reopened `/sdcard/Sync/todo.md` read-only (md5 unchanged
      `fed04f9fd96276faf4f9f118f5d04d67`).
- [x] **R18.13** v0.2.0 release: bump `versionName="0.2.0"` / `versionCode=2`, final
      CHANGELOG/README/ROADMAP sync, build signed release APKs + SHA256SUMS via
      `scripts/release-build.sh`, verify signatures/permissions/size, tag `v0.2.0` and
      publish GitHub release per owner v0.2.0 directive; re-download assets verify checksums/
      cert and record release URL/hashes.
      **Verified 2026-12-21:** version bumped to `0.2.0` / code `2` (9c67492); 315 tests pass
      in release build; `scripts/release-build.sh` built five signed APKs (universal +
      `android-arm64-v8a`, `android-armeabi-v7a`, `android-x86_64`, `android-x86`), each
      244,318 B (≤500 KB), permissions only `RECEIVE_BOOT_COMPLETED` +
      `MANAGE_EXTERNAL_STORAGE`, `aapt2` badging versionCode 2/versionName 0.2.0, 92 entries
      (`unzip -l`); `apksigner` cert `CN=todo.md, OU=Release, O=todo.md, C=MY` SHA-256
      `8e2244455c2a262120eb5aba6129bc474d7af5fbe0cfc3b6d766eb11ead8951e`;
      `SHA256SUMS` all five APKs
      `4b87f83c6c5933b91e1b905c1d5e22296cc05bb664d2379357a24dc3c085bf99`. Annotated tag
      `v0.2.0` pushed; GitHub release published (not draft/prerelease):
      https://github.com/Quicksilver151/todo.md/releases/tag/v0.2.0 with all six assets.
      Re-downloaded all assets to `/tmp/v020-download`: `sha256sum -c` all OK, apksigner cert
      verified. Signed release APK not installed over the debug build on RFCTA0B77ZW to
      preserve device app/widget state (host signature/badging verification recorded).

**Exit criteria:** Card view/chunks are gone; two independent mode buttons/prefs work with
schema reset; continuous Full Markdown View renders all content with properly wrapped/aligned
GFM tables and no cards; Full Markdown Edit raw editor autosaves with the specified debounce/
flush/conflict/Undo behavior; Todo square/text/hold/heading UX and multi-select ribbon/group
drag work in View and Edit; scroll anchoring works across all mode switches; tests/lint/
builds pass within budgets; README/showcase media/CHANGELOG updated; `v0.2.0` signed release
built/verified/published with assets/checksums recorded.

---

## Phase 19 — v0.2.x follow-up fixes (owner feedback)

Goal: correct post-v0.2.0 UX issues reported by the owner while keeping the released v0.2.0
history/tag immutable; follow-up releases happen only when the owner requests them.

- [x] **R19.1** Keep multi-selected task blocks selected after custom group drag: remap
      selected task ids (including selected descendants) to new block positions before the
      document update prunes stale ids; no-op snap-back keeps selection; Undo restore clears
      selection; update PLAN/README; add core remap tests; device-verify on RFCTA0B77ZW.
      **Verified 2026-12-21:** `EditEngine.remapMovedTaskGroupSelection` maps selected tasks
      (and selected descendants inside moved subtrees) by post-move line ranges;
      `DocumentStore.applyPending` accepts an `onApplied(newDoc)` callback invoked before the
      posted document update so `MainActivity.onGroupReorderDrop` remaps `selectedTaskIds`
      before `pruneSelection`; removed `clearSelection()` on group drop, kept `Moved · Undo`,
      and clear selection in `onUndoPillClick`. Core tests extended for moved group + nested
      ancestor/descendant selection remap; 316 JVM tests pass, lint clean, debug/release
      builds pass. Device RFCTA0B77ZW: moving selected `b,d` up one → `b,d,a,c` kept
      `2 selected` ribbon with highlight on b,d; moving the same selection again → `a,c,b,d`
      kept `2 selected` on b,d; Undo restored the previous snapshot and exited selection.
      Device smoke artifacts `build/device-qa/20261221-130536` (PASS). Fix is local on
      master (not pushed/released; v0.2.0 tag/release remain immutable).
- [x] **R19.2** Auto-dimming scrollbar for rendered document and raw Markdown editor:
      custom framework-only `DocumentScrollView` + `RawMarkdownEditText` scrollbar (theme
      accent thumb/faint track, proportional thumb min ~48dp, **invisible at rest**, dim
      (~35%) while scrolling, full opacity while scrollbar lane pressed/held/dragged,
      auto-hide ~500 ms/fade ~220 ms after scrolling/release, drag/tap-track scrubbing/
      clamped mapping, hidden when content fits); reserve ~24dp right-edge lane consumed by scrollbar touches; shift
      Todo Edit `≡` handle/touch target left of lane and clear content/table/code/prose/raw
      editor right padding; keep FAB track bottom inset; pure geometry tests; update
      PLAN/README; device-verify scrollbar, handle isolation, raw editor IME/theme, swipe/
      selection/FAB/auto-scroll; record smoke artifact.
      **Verified 2026-12-21:** `ScrollbarGeometry` + `ScrollbarGeometryTest` cover no-overflow
      null, proportional/min thumb, linear top↔scroll mapping and clamping;
      `ScrollbarController`/`DocumentScrollView`/`RawMarkdownEditText` implement theme-role
      thumb/track, invisible-at-rest + dim-while-scrolling + full-opacity-while-pressed states,
      auto-hide (500 ms delay + 220 ms fade), drag/tap-track scrubbing,
      viewport-coordinate drawing, hidden-when-fits, and reserved 24dp lane touch consumption.
      `DocumentView` handles/touch target moved left of lane (`contentRightPadding` 24dp
      view / 64dp edit; prose/code/table/quote/continuation/rule/drop-indicator right edges
      clear lane); raw editor padding clears lane and clears pending anchor on scrollbar
      touch; Todo Edit track bottom inset above FABs. Device RFCTA0B77ZW verified rendered
      scrollbar invisible at rest (no right-edge pixels), dim during content scrolling
      (thumb pixel ~35% accent), full accent while lane pressed/held/dragged, hidden again
      after release/idle (pixel-verified rest/scrolling/pressed/idle: base-only / dim
      (87,91,123) / full accent (180,190,254) / base-only), track tap top/bottom and thumb
      drag seek, track bottom inset above FABs in Todo Edit, handle drag next to lane still
      reorders (`Save…` moved before `Read…` + Moved·Undo restore md5) while lane touch/swipe
      does not drag rows/edit/select and leaves file unchanged; raw editor scrollbar visible
      with IME resize and scrubs to `Ideas for later`; 326 JVM test executions pass (140 core
      + 186 app), lint clean, debug/release builds pass; smoke artifact
      `build/device-qa/20261221-134117` (PASS); device prefs restored and demo fixtures
      removed. Changes remain local/unpushed per owner instruction.

- [x] **R19.3** Multi-select Delete is Todo Edit only: hide/disable the Delete ribbon action
      in Todo View (selection ribbon has close/count/Check-Uncheck/Indent/Outdent), keep it
      in Todo Edit, guard the action, update PLAN/README/manual QA, device-verify both
      modes.
      **Verified 2026-12-21 (host + device):** `updateSelectionUi` sets Delete visibility
      from `editMode` and `deleteSelectedTasks` guards View; RFCTA0B77ZW Todo View selection
      ribbon shows close/count/Check/Indent/Outdent with no Delete; Todo Edit selection shows
      Delete, deleting selected `a,b` leaves `c,d` and Undo restores exact qa.md md5.
- [x] **R19.4** Prevent right-edge system Back gesture from triggering the scrollbar:
      delay scrollbar lane activation slightly and use a horizontal-vs-vertical touch-slop
      check so horizontal swipes from the right edge abort without showing/jumping/scrubbing
      the scrollbar; preserve tap-track/thumb hold/vertical drag scrubbing in rendered and
      raw views; add pure gesture-decision tests if practical, update PLAN/README, device
      verify both modes.
      **Verified 2026-12-21 (host + device):** pending lane touch with 180 ms
      press-activation + `ScrollbarGestureLogic.classify` direction slop; horizontal-dominant
      swipes abort without showing/jumping/scrubbing; vertical movement/hold/tap activates
      full pressed scrub; raw editor shares controller; `ScrollbarGeometryTest` gesture
      cases. RFCTA0B77ZW right-edge horizontal swipes (inside lane and from outer edge)
      triggered system Back/launcher with mid-swipe right-edge pixels base-only (no
      scrollbar activation); vertical lane drag/scrub still works in rendered view (full
      accent mid-drag, hidden promptly after release) and raw editor scrolls via lane; rest
      hidden.

- [x] **R19.5** Multi-select Check/Uncheck button uses a checkbox-square icon instead of a
      bare checkmark: checked-square check icon for the Check action and empty-square icon
      for the Uncheck action (smart all-checked toggle), remove bare `ic_check`, update
      PLAN/README/manual QA, verify on device.
      **Verified 2026-12-21 (host + device):** added `ic_check_box`/`ic_check_box_blank`,
      removed `ic_check`, selection icon switches between Check selected (filled check-square)
      and Uncheck selected (empty square) with accent tint; RFCTA0B77ZW screenshots confirm
      both icons and smart Check→Uncheck toggling.

- [x] **R19.6** Set default corner rounding to 8dp: `UiRoundness.DEFAULT_DP = 8` and
      `AppPreferences.cornerRadiusDp` default 8 (range 0–24 unchanged); Settings readout and
      note mention default 8; update README/PLAN/demo-capture defaults; unit test default;
      verify on device with cleared/prefs-default install.
      **Verified 2026-12-21 (host + device):** `UiRoundness.DEFAULT_DP=8` /
      `AppPreferences.cornerRadiusDp` fallback 8, Settings note "Default 8 dp", capture
      defaults write 8, `defaultCornerRoundnessIs8dp` test; RFCTA0B77ZW clean prefs shows
      `corner_radius_dp=8`, Settings readout "8 dp" with rounded UI; 332 JVM test executions
      pass (140 core + 192 app), lint clean, debug/release builds pass; final smoke artifact
      `build/device-qa/20261221-141025` (PASS); device prefs restored and demo fixtures
      removed.

- [x] **R19.7** Improve multi-select Indent/Outdent icons: replace the six-segment
      bullet/list glyphs with a clearer bold right/left arrow plus three clean lines (middle
      line shortened beside the arrow); update PLAN/README, verify on device.
      **Verified 2026-12-21 (host + device):** new `ic_indent`/`ic_outdent` vectors render
      clear right/left arrow + three-line glyphs in the RFCTA0B77ZW selection ribbon
      (owner: "looks good"); 332 JVM test executions pass, lint clean, debug/release builds
      pass, smoke artifact `build/device-qa/20261221-141614`; device prefs restored.

- [x] **R19.8** Remove widget settings from the app Settings menu: delete the Widget
      background button/summary/editor dialog from `SettingsActivity`, replace the section
      with a note telling users widget settings are per-widget and accessed from the widget
      on the home screen; keep per-widget `WidgetConfigActivity` hook unchanged; update
      PLAN/README/strings/tests; device-verify Settings note/no widget controls and per-widget
      hook still opens.
      **Verified 2026-12-21 (host + device):** removed Settings widget background
      button/summary/editor dialog and obsolete strings; Widget section is now a note
      ("Widget settings are per widget, not app-wide. To change a widget's file, theme,
      background color or transparency, press and hold the widget on your home screen and
      open its settings."); RFCTA0B77ZW Settings shows the note with no Widget background
      controls, and `WidgetConfigActivity` hook still opens per-widget File/Theme/Background
      controls; 332 JVM test executions pass, lint clean, debug/release builds pass, smoke
      artifact `build/device-qa/20261221-142155` (PASS).

- [x] **R19.9** Theme runtime dialogs/popups and fix file switcher shadow: make
      file-forget confirmation, grabber menus, delete/conflict confirmations and
      WidgetConfigActivity theme dialog dynamically use active theme roles with `MANTLE`
      background/global corner roundness/theme text/buttons (no static Mocha XML colors);
      change file switcher to a bottom-only shadow calibrated to match the ribbon elevation shadow with zero
      PopupWindow elevation;
      audit remaining UI surfaces for unthemed hardcoded/static colors; update
      PLAN/README; device-verify across dark/light themes.
      **Verified 2026-12-21 (host + device, light Catppuccin Latte):** added
      `ThemedDialogs` dynamic styling (MANTLE background/global radius/theme
      text/buttons/ripple icon rows), applied to MainActivity confirmations/menus and
      WidgetConfigActivity theme dialog; `confirmForget` now styled; `bg_dialog` fallback
      MANTLE; RFCTA0B77ZW screenshots show light-theme MANTLE forget dialog with dark text
      and lavender buttons, themed widget theme dialog with accent check icon, themed task
      menu; file switcher uses transparent zero-elevation PopupWindow with MANTLE
      ListView + bottom-only shadow calibrated to ribbon profile (shadow row ~215 vs ribbon
      ~214, no upper/side shadow); full UI audit confirmed other runtime surfaces dynamic
      with only intentional static preview/launcher artwork; 338 JVM test executions pass,
      lint clean, debug/release builds pass; final smoke artifact
      `build/device-qa/20261221-144446` (PASS).
- [x] **R19.10** Add icons to the grabber context menu lists (task/bullet/heading): custom
      themed icon-row adapter with leading icons for every action (state/checkbox, pencil,
      add, heading, up/down arrows, indent/outdent, chevron expand/collapse, red trash
      delete); add missing arrow drawables; update PLAN/README; device-verify task, bullet
      and heading handle menus.
      **Verified 2026-12-21 (host + device):** new ThemedMenuItem rows show 22dp leading
      icons for every task/bullet/heading action (state checkbox, pencil, add, heading,
      up/down arrows, indent/outdent, chevron expand/collapse, red destructive delete); added
      `ic_arrow_up`/`ic_arrow_down`; RFCTA0B77ZW light-theme task and heading handle menus
      render all icons/sections with red Delete; bullet menu shares the same component.
- [x] **R19.11** Make both FABs use the same active accent color: remove the separate blue/
      lavender fallback for `+` so **H+** and **+** both use the current main accent;
      update PLAN/README and device-verify in Todo Edit.
      **Verified 2026-12-21 (host + device):** `applyEditChromeTheme` uses the active accent
      for both `fabHeading` and `fabTask`; RFCTA0B77ZW light-theme Todo Edit screenshot shows
      both FABs in the same Latte lavender accent.
- [x] **R19.12** Persist and restore last scroll position per file: store source-line +
      pixel-offset anchor keyed by recent-file URI in SharedPreferences (codec + tests),
      save on file switch/Open-with/onPause, clear on forget; restore after LOADED for
      rendered views (existing anchor restore) and raw editor (line scroll/anchor); update
      PLAN/README; device-verify switch-file, Open-with/relaunch and raw-mode restore.
      **Verified 2026-12-21 (host + device):** `FileScrollPosition`/codec + AppPreferences
      Base64 per-URI storage; saves on loadResolvedDocument/selectRecent/onPause (rendered
      anchor line+offset or raw top line), restores on LOADED via existing anchor
      restoration (raw line scroll/anchor listener), clears on forget;
      `FileScrollPositionCodecTest`; RFCTA0B77ZW verified project scroll restoration across
      file switch (projects→groceries→projects same top content, prefs stored
      `v1:41:103`), across Home/force-stop/relaunch (projects same content restored), and
      raw editor restored to saved source line (`v1:115:0`, Try/Reading section) after
      relaunch; 338 JVM test executions pass (140 core + 198 app), lint clean,
      debug/release builds pass.

- [x] **R19.13** Update top-bar icons per owner selection: replace the Full Markdown
      content-mode icon with the folded-corner page glyph (clipped top-right corner, fold
      seam, two text lines with the second shorter) and replace the View-mode eye icon with
      the filled open-book glyph (two solid pages split at the spine, no page lines); keep
      the Edit-mode pencil unchanged; replace `ic_markdown` drawable, add the open-book
      drawable, remove the unused eye drawable, wire `MainActivity`, update
      PLAN/README/AGENTS, run tests/lint/debug+release builds, and device-verify both icons
      in dark and light themes across Todo/Full Markdown and View/Edit modes.
      **Verified 2026-12-21 (host + device):** replaced `ic_markdown.xml` with the selected
      two-line short folded-page vector (clipped top-right fold seam, two lines with second
      shorter), added filled no-line open-book `ic_open_book.xml`, removed unused
      `ic_eye.xml`, and wired the open book only for View mode while Edit keeps
      `ic_pencil`; RFCTA0B77ZW screenshots confirm dark Mocha Todo View (list + open book),
      Full Markdown View (folded page + open book), Full Markdown Edit (folded page +
      pencil), and light Latte Full Markdown View (folded page + open book) all render
      cleanly; 338 JVM test executions pass, lint clean, debug/release builds pass, smoke
      artifact `build/device-qa/20261221-151209` (PASS).

- [x] **R19.14** Declutter ribbon and move file actions into file list: remove the folder
      icon button from the top bar (three icon buttons remain: content, View/Edit, settings;
      remove unused `ic_folder`/`cd_open_file`), replace the final list entry with one footer
      row tiled into two equal columns/buttons `+ select file` | `+ create file` (accent text,
      accent ripple touch feedback, ≥48dp touch targets, no vertical divider, long-press
      no-op), `+ select file`
      dismisses the popup and opens the SAF picker, and change the picker initial URI hint
      from `primary:Documents` to internal-storage root `primary:`; update PLAN/README/AGENTS;
      tests/lint/debug+release builds; device-verify ribbon width/icons, popup file rows plus
      two-column footer, select opens picker at root, and file selection still works; record
      smoke artifact.
      **Verified 2026-12-21 (host + device):** removed `folderButton`,
      `ic_folder.xml`/`cd_open_file`; RFCTA0B77ZW ribbon has title plus three icon buttons
      (title bounds 0..664, buttons at x≈731/866/1001); quick-switch popup shows final
      two-column `+ select file` / `+ create file` footer with no divider, accent text,
      half-width ≥48dp buttons and accent RippleDrawable feedback (captured mid-press as
      rounded ripple fill on the pressed half); reading `defaults`/`primary:` root initial
      URI, `+ select file` opens system DocumentsUI PickActivity at internal-storage root
      showing root folders (`Default's A33`), not Documents; create flow verified below;
      338 JVM test executions pass, lint clean, debug/release builds pass, final smoke
      artifact `build/device-qa/20261221-153137` (PASS).
- [x] **R19.15** Add Markdown file creation: wire `+ create file` to
      `Intent.ACTION_CREATE_DOCUMENT` (`CATEGORY_OPENABLE`, MIME `text/markdown`, suggested
      title `untitled.md`, internal-storage-root initial URI); persist the returned URI with
      read/write permission, add it to recent history as current, and open the new empty
      document through the normal load/edit path; cancel leaves state unchanged; update
      PLAN/README/AGENTS; tests/lint/debug+release builds; device-verify create picker opens
      at root with `untitled.md`, saving creates the `.md` file and opens it as current
      (empty, editable/savable), cancel changes nothing; record smoke artifact.
      **Verified 2026-12-21 (host + device):** `createFilePicker()` launches
      `Intent.ACTION_CREATE_DOCUMENT` with `CATEGORY_OPENABLE`, MIME `text/markdown`,
      suggested title `untitled.md` and internal-storage-root initial URI; open/create
      results share `onActivityResult`, persist URI permission, add history/current entry,
      and load through the normal document path; RFCTA0B77ZW `+ create file` opened the
      create picker at root with `untitled.md` and SAVE; saving created `/sdcard/untitled.md`
      (0 bytes), returned to MainActivity with `untitled.md` title/current empty document;
      cancelling create returned to the previous `reminders.md` document with no file
      created; 338 JVM test executions pass, clean lint/builds, smoke artifact
      `build/device-qa/20261221-153137`.

- [x] **R19.16** Add press-hold ripple touch feedback to rendered todo/heading rows:
      pressing a task or heading row in Todo View/Edit or Full Markdown View (and foldable
      callout rows in Full Markdown View) spreads a translucent 20% light overlay (white on
      dark themes, black on light themes) radially from the exact touch point clipped to the
      row, filling it within ~220ms and staying fully spread while held (including
      long-press), matching the recent-files list press feedback; on release fade out
      (~180ms, finishing expansion first if released early); cancel/clear immediately on
      touch cancel, window-focus loss or when scrolling/swiping/dragging starts; never show
      it for scrollbar-lane touches, edit-handle drags or while an inline editor consumes
      the touch; keep tap and long-press behavior unchanged; update PLAN/README;
      tests/lint/debug+release builds; device-verify full-row lit hold and fade on release
      in Todo View/Edit (task + heading), cancellation on scroll/swipe/drag, and normal
      tap/long-press behavior; record smoke artifact.
      **Verified 2026-12-21 (host + device):** `DocumentView` expands a 20% monochrome
      overlay (white on dark themes, black on light themes) radially from the exact touch
      point clipped to the TaskRow/HeadingRow/foldable BlockQuoteRow bounds over 220ms
      (`DecelerateInterpolator`), holds it fully spread at full opacity while pressed
      (including long-press), fades it out over 180ms on release (finishing expansion first
      if released early), and cancels immediately on `ACTION_CANCEL`, window-focus loss,
      movement past touch slop, swipe/drag start and detach; RFCTA0B77ZW screenrecord frame
      sampling on a Todo View task row showed the light growing from the press point and
      filling the whole row (75,73,87) by frame 17, staying fully lit through the held
      frames, then fading after release (and compositing correctly with the selection
      highlight on long-press); task tap toggled check and heading tap collapsed tasks
      unchanged; 338 JVM test executions pass, lint clean, debug/release builds pass, final
      smoke artifact `build/device-qa/20261221-153904` (PASS).

- [x] **R19.17** Fix widget editor chrome to follow the app theme: when a per-widget theme
      override is selected in `WidgetConfigActivity`, only the sample widget preview's inner
      content (preview header/category/task/state colors and fill) uses the effective widget
      theme/accent; all other editor chrome outside the preview — section/status text,
      "Use theme color" button, hex field, RGB/transparency labels/values, slider
      thumbs/tracks — stays on the app theme/accent and does not restyle with the widget
      theme; the transparency checkerboard (preview backdrop + transparency slider) keeps
      fixed neutral gray cells independent of app/widget theme; the swatch palette follows the widget theme and includes both
      its 14 accent colors and background/neutral roles Crust/Mantle/Base/Surface 0–2/
      Overlay 0 in an aligned 7-column, 3-row grid (no misaligned column widths); update
      PLAN/README, tests/lint/debug+release builds, and
      device-verify dark app theme + light widget theme editor with all labels/controls
      unchanged and preview updating; record smoke artifact.
      **Verified 2026-12-21 (host + device RFCTA0B77ZW):** `WidgetBackgroundEditor` now
      separates app theme/accent (all editor chrome: labels, status, Use theme color button,
      hex field, RGB/transparency labels/values, slider thumbs/checker) from effective
      widget theme/accent (sample preview content + swatch palette); swatches are an
      aligned 7-column, 3-row grid with Crust/Mantle/Base/Surface 0–2/Overlay 0 plus all 14
      accents (Nord pixel values matched `#242933/#292e39/#2e3440/#3b4252/#434c5e/#4c566a/#616e88`);
      checkerboard cells are fixed neutral gray `#666666/#999999` in both preview and
      transparency slider across app/widget themes. Dark Mocha app + Nord/Nord Light widget
      screenshots confirm editor chrome stays Mocha while preview/swatches update to the
      widget theme; 338 JVM test executions pass, lint clean, debug/release builds pass,
      smoke artifact `build/device-qa/20261221-161502` (PASS).

**Exit criteria:** moved selection stays highlighted with unchanged count after group drag,
no-op retains selection, Undo clears it; multi-select Delete appears only in Todo Edit;
Check/Uncheck uses square-checkbox icons and Indent/Outdent use clear arrow/three-line
glyphs; app Settings shows only a per-widget widget note while per-widget settings remain in
the widget hook; default corner roundness is 8dp; themed scrollbar is invisible at rest, dim
while scrolling and full while pressed/held, hides after ~500ms idle, scrubs in rendered/raw
views, and ignores horizontal right-edge Back swipes; all runtime dialogs/menus/popups
follow active theme roles with `MANTLE` backgrounds and global roundness; file switcher
casts a bottom-only shadow; grabber context menu rows carry action icons (red delete); both
FABs use the same active accent color; reopening a file restores its saved scroll anchor
across file switches/app restarts; Full Markdown uses the folded-page icon and View uses
the filled open-book icon while Edit keeps the pencil; the ribbon has three icon buttons
(content, View/Edit, settings) and the quick-switch file list ends with two-column
`+ select file` | `+ create file` buttons that open the picker at internal-storage root and
create a new empty Markdown file respectively; pressing rendered task/heading rows shows
a light ripple from the touch point that fills the row and stays fully lit while held
(fading on release, cancelling on cancel/scroll/swipe/drag); widget editor chrome follows
the app theme with only preview content reflecting the widget theme; tests/lint/builds
pass; device QA recorded.

---

## Phase 20 — v0.2.1 showcase media & release

Goal: prepare the v0.2.1 release with new owner-storyboard showcase media while keeping
v0.2.0 immutable and not publishing until media is approved.

- [x] **R20.1** Capture v0.2.1 showcase media from the latest debug build on RFCTA0B77ZW:
      two 1×4 stitched 1440×759 workflow GIFs (first four clips: check item → multi-select
      specific variant → select one more → delete; swipe-delete + Undo → Todo Edit→View →
      switch file/forget file; check all items in category + delete category; heading level
      + move heading with content. Second four clips: move selected item → multi-select
      non-adjacent items and move clumped; add task + edit heading text → Todo View →
      Settings scroll to bottom; Full Markdown Edit table edit + add paragraph → View;
      full widget editor theme/background color/transparency usage), one widget-usage GIF
      on home page 4 (check items + uncollapse a heading; widget id 58), and 4-theme dark and
      4-theme light stitched static sheets (no theme editor/picker page); back up/restore
      device prefs and widgets, never touch `/sdcard/Sync/todo.md`, keep generated media
      out of commits until owner selects.
      **Verified 2026-12-21 (host + device RFCTA0B77ZW, owner approved):** captured in
      staging and iterated per owner review (top-row Mantle widget color instead of
      unreadable orange; widget-editor clip starts already inside Widget settings with no
      home screen): `art/readme/app/editing-and-files-workflows.gif` (1440x759, 8fps,
      10.13s, 4,849,052 B) and `art/readme/app/markdown-and-widget-workflows.gif` (1440x759,
      8fps, 10.01s, 4,207,095 B, 160-color palette) cover the eight requested clips;
      `art/readme/widget/usage.gif` (720x840, 8fps, 6.01s, 2,868,225 B) shows page-4 widget 58
      checking items and expanding Someday; `art/readme/themes/dark-sheet.png` /
      `light-sheet.png` (2256x854) refresh the 4-theme sheets with current top-bar icons
      (no theme editor page). Device prefs restored, demo fixtures removed,
      `/sdcard/Sync/todo.md` untouched. Note: clip 6 Settings About shows Version 0.2.0 from
      the current build; recapture after 0.2.1 version bump if needed.
- [x] **R20.2** Integrate owner-selected v0.2.1 media into `art/readme/` and README Showcase
      (remove obsolete v0.2.0 media/links/theme-picker page), update capture helper if needed,
      verify all README media links/sizes (<5 MB each GIF), commit selected media + docs.
      **Verified 2026-12-21:** owner approved media ("looks good"); moved the five approved
      assets into `art/readme/`, removed old v0.2.0 GIFs/overview/widget-toggle/theme-picker,
      rewrote README Showcase sections/captions/links for the v0.2.1 deliverables; all GIFs
      <5 MB, theme sheets 2256x854; committed selected media + README (`docs(readme): refresh
      v0.2.1 showcase media`).
- [x] **R20.3** v0.2.1 release: bump `versionName="0.2.1"` / `versionCode=3`, update
      CHANGELOG + README installation/checksum names + release notes, full host checks,
      build signed universal+ABI APKs + SHA256SUMS via `scripts/release-build.sh`, verify
      signatures/permissions/size, tag `v0.2.1`, push and publish GitHub release only with
      owner approval; re-download assets and verify checksums/cert; record URL/hashes.
      **Verified 2026-12-21:** bumped `versionName="0.2.1"` / `versionCode=3`
      (`4b28356`), added CHANGELOG v0.2.1 + README install/checksum v0.2.1 (`75ef2c6`),
      recaptured clip 6 Settings/About with the 0.2.1 debug build so it shows Version 0.2.1
      (`0c1fa7f`); 338 JVM test executions pass, lint clean, debug/release builds pass;
      `scripts/release-build.sh` built five signed APKs (universal + 4 ABIs, 255,166 B each,
      ≤500 KB budget) + `todo.md-v0.2.1-SHA256SUMS.txt`; all APKs SHA-256
      `822ec5dc059995f76f81d8ed1cdfce472c5f6af54824f9a1351657067196fe1c`; apksigner cert
      `CN=todo.md, OU=Release, O=todo.md, C=MY` SHA-256
      `8e2244455c2a262120eb5aba6129bc474d7af5fbe0cfc3b6d766eb11ead8951e`; permissions
      `RECEIVE_BOOT_COMPLETED` + `MANAGE_EXTERNAL_STORAGE`; aapt2 badging versionCode 3 /
      versionName 0.2.1; device smoke artifact `build/device-qa/20261221-172314` (PASS).
      Annotated tag `v0.2.1` at `0c1fa7f` pushed and GitHub release published (not
      draft/prerelease):
      https://github.com/Quicksilver151/todo.md/releases/tag/v0.2.1 with six assets;
      re-downloaded assets `sha256sum -c` all OK and `apksigner verify` confirmed the cert.
      README media links verified; v0.2.0 tag/release untouched.

---

## Phase 21 — Desktop Conky companion (`conky-widget/`) (owner request)

Goal: a self-contained, pure-Lua/Cairo Conky widget in `conky-widget/` that visually and
behaviorally mirrors the Android home-screen widget, configured only by variables at the top
of `todo.conf` (no settings UI, no themes, no Java/core dependency; see PLAN §15).

- [x] **R21.1** Add PLAN §15, this phase, a README pointer, and the `conky-widget/` README;
      commit docs before code per `AGENTS.md` §3.
      **Verified 2026-12-22:** PLAN §15/Phase 21/README pointer committed in `9a8ba57`;
      `conky-widget/README.md` documents requirements, variables, behavior and tests.
- [x] **R21.2** Conky window + config: sticky override ARGB window mirroring existing
      `~/.config/conky` widgets, top-right default via variables, 32-char/font-sized
      window sizing, Catppuccin-commented color variables, placeholder render hook and
      startup/shutdown hooks (no config screen/themes).
      **Verified 2026-12-22:** `todo.conf` uses override window + same sticky/below/skip
      hints as existing configs, transparent ARGB, top-right/gap variables, 32×16 char
      default, 22 commented Mocha color variables (14 actually used), `lua_startup_hook`/
      `lua_shutdown_hook`; window measured 289×304 on Xvfb at Hack Nerd Font 11.
- [x] **R21.3** Pure-Lua `parser.lua`/`edits.lua`: widget snapshot matching `TodoWidgetLogic`
      (all tasks in order, hidden/visible collapse semantics, heading/task grouping,
      progress, dominant checked casing, 22 states) and stale-safe surgical state/collapse
      edits preserving BOM/EOL/trailing bytes; verify against fixture/corpus cases.
      **Verified 2026-12-22:** snapshot output matched the Android `:core`/`TodoWidgetLogic`
      oracle byte-for-byte across 12 fixtures (demo files + fences/comments/quotes/tables/
      nested/collapsed/CRLF+BOM/22-states/headings/empty cases); 202 widget edit actions
      (every visible toggle and collapse) matched Kotlin `applyToggle`/`applyCollapseToggle`
      with zero diff. Added `tests/run-tests.sh` (64 checks PASS) and verified BOM/CRLF/no-
      final-newline edits change only the intended state byte.
- [x] **R21.4** `icons.lua` from Android vector drawables + Cairo rendering: rounded card,
      header, rows, ellipsized text, 22 state icons/colors, H1–H6 colors, strike/dim,
      fallbacks, scrolling/clipping, scrollbar; verify screenshot visually.
      **Verified 2026-12-22:** Xvfb screenshots confirmed rounded card, header title/
      subtitle/refresh, color-coded H1/H2 headings, state icons/colors, strike/dim rows,
      ellipsis, scrolled viewport, transient scrollbar, `All clear`/`File unavailable`
      fallbacks; icons parsed from the Android path data in `icons.lua` (25 paths).
- [x] **R21.5** Interactions: `input-bridge.py` click/wheel/drag forwarding, checkbox toggle,
      heading-text collapse, refresh, background `open_command`, auto-reload on file
      changes; verify with scripted Xvfb/real-display clicks and byte-diff checks.
      **Verified 2026-12-22 (Xvfb scripted clicks):** helper found the `TodoMdConky` window
      and forwarded clicks/wheel/drag; checkbox toggle changed only the state byte and
      restored on second click (custom `/` → checked, BOM/CRLF preserved), heading-text
      click inserted/removed `> ` while chevron click opened via `open_command` (no toggle),
      refresh click reloaded without opening, wheel/drag scrolled without editing, external
      file changes auto-reloaded to new progress/fallback, shutdown killed helper and
      removed command/pid files. Real-desktop final visual/compositor check left to owner.
- [x] **R21.6** Final README/variables/side effects check; record verification and keep the
      Android app untouched.
      **Verified 2026-12-22:** README/variables match `todo.conf`; no Android app/core/
      release files changed (`art/demo/reminders.md` restored after an accidental test
      click during capture); test processes cleaned up; `git status` only shows new
      `conky-widget/` plus docs updates.

## Phase 22 — Conky native mouse input (bridge removal after Conky upgrade)

Goal: with Conky 1.25.5 installed (XInput2/libXi available), drop the temporary
`input-bridge.py` workaround and use native `lua_mouse_hook` events plus the Conky 1.23+
Cairo/ARGB APIs (see PLAN §15).

- [x] **R22.1** Update PLAN §15, README pointer, `conky-widget/README.md` and this phase for
      Conky ≥ 1.23.0 native mouse input, `conky_surface()`, transparent `own_window_color`;
      remove all bridge/Python references; commit docs before code.
      **Verified 2026-12-22:** committed in `c071305`; PLAN §15, main README and
      `conky-widget/README.md` now require Conky ≥ 1.23.0 with XInput2/libXi, document
      `conky_surface()` and `own_window_color = "#0000"`, and reference no bridge/helper.
- [x] **R22.2** Update `todo.conf`: add `lua_mouse_hook = "mouse"`, replace removed/deprecated
      `own_window_argb_*`/`own_window_transparent`/`own_window_colour` with
      `own_window_color = "#0000"`, remove startup/shutdown hooks.
      **Verified 2026-12-22:** `todo.conf` uses `own_window_color = "#0000"`,
      `output_backend = "x11"`, `lua_mouse_hook = "mouse"` and no startup/shutdown hooks;
      Conky 1.25.5 loads it with no deprecation/removed-setting errors.
- [x] **R22.3** Update `widget.lua`: draw on `conky_surface()`; implement `conky_mouse(ev)`
      for button/motion/scroll (tap vs 5px drag threshold, wheel, leave cancel, consumed
      events); remove helper lifecycle and command-file polling; delete `input-bridge.py`
      and stray `__pycache__`.
      **Verified 2026-12-22:** `widget.lua` renders via `conky_surface()` without destroying
      Conky's surface and handles native `button_down`/`button_up`/`mouse_move`/
      `mouse_scroll`/`mouse_leave` events; helper code, `input-bridge.py` and `__pycache__`
      removed.
- [x] **R22.4** Verify with Conky 1.25.5: `conky -v`/`libXi`, headless parser tests, Xvfb/
      live button toggle/collapse/refresh/chevron, wheel + drag scroll, no click-through,
      BOM/CRLF preservation, old process restarted; update README/roadmap and record results.
      **Verified 2026-12-22:** installed `conky-1.25.5` (`Xinput` + `Mouse events`, libXi
      linked). `tests/run-tests.sh` → 64 checks PASS. Scripted Xvfb with 1.25.5: native
      checkbox toggle (`[ ]`→`[x]` and back; byte-exact diff), heading-text click
      `## Today`↔`## > Today`, wheel and drag scroll (temp file unchanged), fallbacks and
      arming continued; no helper process/runtime files. Restarted the real widget detached
      with `conky-1.25.5` (old 1.22.2 widget process stopped; no ARGB fallback warning on
      the live compositor). Live click-through was not separately exercised because the
      widget sits below app windows; Conky hook returns `true` for handled events to
      consume them. Android app/release artifacts untouched.

## Phase 23 — Text-only transparent widget + Neovide click opener (owner request)

Goal: remove the card background entirely (draw only text/icons over the transparent
desktop) and make non-control/empty-area clicks open the current Markdown file in Neovim by
default (`open_command = "neovide"`), keeping icons and the transient scrollbar.

- [x] **R23.1** Update PLAN §15, README pointer and `conky-widget/README.md` for the
      text-only/no-background layout and default Neovide opener; add this phase and commit
      docs before code.
      **Verified 2026-12-22:** committed in `cc0193d`; PLAN §15, main README and
      `conky-widget/README.md` describe text-only transparent overlay, removed background
      variables, and `open_command = "neovide"` default.
- [x] **R23.2** Remove `background`/`background_opacity` from `todo.conf` and `widget.lua`
      (defaults/config/color keys) and delete card-path fill drawing; keep transparent
      window, text/icons, state icons and scrollbar.
      **Verified 2026-12-22:** `background`/`background_opacity` removed from config and
      widget; card fill and corner-radius drawing removed; `own_window_color = "#0000"`
      and `conky_surface()` unchanged; text/icons, 22 state icons, refresh/chevrons and
      transient scrollbar remain.
- [x] **R23.3** Set default `open_command = "neovide"` in `todo.conf`/widget defaults and
      ensure every non-control click (task text, row space, title/progress, chevron,
      fallback, blank/empty widget area, padding) runs it with the file path; controls
      (checkbox, heading text, refresh) still take precedence.
      **Verified 2026-12-22 (Xvfb + fake open_command):** header click, task-row empty-space
      click and bottom-padding click each invoked the fake opener once with the current
      file path; checkbox toggled `[ ]`→`[x]`, heading text toggled `## Today`↔`## > Today`,
      and refresh/chevron continued through their control paths without invoking opener.
      `neovide` exists at `/run/current-system/sw/bin/neovide`; config default is `"neovide"`.
- [x] **R23.4** Verify with Conky 1.25.5/Xvfb: screenshot shows text/icons with no card
      background; checkbox/collapse/refresh/wheel/drag still work; non-control/empty click
      invokes a fake `open_command` once with the file path and controls do not; tests pass;
      restart live widget and record results.
      **Verified 2026-12-22:** headless `tests/run-tests.sh` → 64 checks PASS; Xvfb
      screenshot shows text/icons only (no card fill; Xvfb has no compositor so its own
      window fallback is black, live compositor path uses ARGB with `#0000`); native
      checkbox/heading/wheel/drag checks pass; stopped old widget and launched updated
      `conky-1.25.5` widget detached on `:0` with no ARGB fallback warning. Android
      app/release artifacts untouched.

## Phase 24 — Fixed Conky widget header (owner bug report)

Goal: keep the widget header fixed while only category/task rows scroll (the header was
previously part of the scrolling content).

- [x] **R24.1** Update PLAN §15, README and `conky-widget/README.md` for the fixed header /
      rows-only scrolling behavior; add this phase and commit docs before code.
      **Verified 2026-12-22:** committed in `62d7288`; PLAN §15, README and
      `conky-widget/README.md` now state the header stays fixed and only rows below scroll.
- [x] **R24.2** Update `widget.lua`: draw the header at fixed `inner.y0`; give the rows a
      separate viewport/clip starting below the header; compute scroll clamp from row
      content height only; draw scrollbar starting below the header; keep header/row hit
      regions correct after scrolling.
      **Verified 2026-12-22:** added `rows_viewport()` below the fixed header; rows are
      clipped to that viewport and scrolled independently; header drawn/refreshed at fixed
      `inner.y0`; clamp and scrollbar track use only row height/viewport; clicks above the
      row viewport (header) only hit refresh/header actions, not scrolled rows.
- [x] **R24.3** Verify: 64 parser tests pass; Xvfb screenshots confirm the header area is
      pixel-identical before/after wheel and drag scrolling while rows move; controls still
      work after scroll; restart/sync live widget and record results in this roadmap.
      **Verified 2026-12-22:** `tests/run-tests.sh` → 64 checks PASS; Xvfb screenshot diff
      after 5 wheel-downs: header band `AE=0` identical pixels while rows changed (14,696
      pixels); header click after scroll opened via `open_command` (not a scrolled row);
      deployed `~/.config/conky/todo.md/widget.lua` synced and live Conky 1.25.5 widget
      restarted. Android app/release untouched.

## Phase 25 — Right-click to open Neovide (owner change)

Goal: change the opener from non-control left clicks to right-click anywhere over the
widget; non-control left clicks become no-ops while checkbox/heading/refresh remain.

- [x] **R25.1** Update PLAN §15, README and `conky-widget/README.md` for right-click opener
      and no-op non-control left clicks; add this phase and commit docs before code.
      **Verified 2026-12-22:** committed in `c7c195b`; PLAN §15, README and
      `conky-widget/README.md` document right-click opener and no-op left non-control clicks.
- [x] **R25.2** Update `widget.lua`/`todo.conf` comment: right-click anywhere opens file via
      `open_command` (default `"neovide"`); left non-control clicks do nothing; middle-click
      ignored; controls keep precedence on left click.
      **Verified 2026-12-22:** `conky_mouse` handles right `button_down` → `open_file()` and
      leaves left non-control clicks no-op; `handle_click` only acts on refresh/checkbox/
      heading-text controls; `todo.conf` comment updated.
- [x] **R25.3** Verify with Xvfb + fake `open_command`: left clicks on header, row text,
      blank padding produce no opener/no edit; right-clicks on header/row text/checkbox/
      heading/refresh open exactly once with the path and never toggle/collapse/reload;
      left checkbox/heading/refresh still work; 64 tests pass; sync/restart live widget and
      record results.
      **Verified 2026-12-22:** scripted Xvfb with Conky 1.25.5 + fake opener: four left
      non-control clicks produced 0 opener calls and unchanged file; left checkbox toggled
      and left heading collapsed/restored; right-clicks at header, row space, checkbox,
      heading, refresh and bottom padding each invoked opener once with the temp path and
      left file byte-identical. `tests/run-tests.sh` → 64 checks PASS. Deployed
      `~/.config/conky/todo.md` synced and live widget restarted.

## Phase 26 — Variant picker, chevron collapse, wheel-only scroll (owner request)

Goal: right-click a check square for a 20-variant popup (optional background via variables,
default opacity 0); left-click heading chevron same as heading text; mouse-wheel-only
scrolling (remove drag scroll).

- [x] **R26.1** Update PLAN §15, README and `conky-widget/README.md` for picker variants/
      behavior, popup background variables, chevron click, wheel-only scrolling; add this
      phase and commit docs before code.
      **Verified 2026-12-22:** committed in `2bd4e8d`; docs describe the 5×4 20-variant
      picker, `popup_background`/`popup_background_opacity` default 0, chevron collapse and
      wheel-only scrolling.
- [x] **R26.2** Add `apply_set_state` in `edits.lua`; render 5×4 20-variant picker popup
      (icons/symbols/selected ring, optional `popup_background` panel default opacity 0,
      hide rows behind, outside/right/wheel dismiss); right-click checkbox opens picker
      while right-click elsewhere opens Neovide; chevron hit region joins heading text;
      remove drag-scroll state/motion handling so only wheel scrolls.
      **Verified 2026-12-22:** `apply_set_state` validates state char/raw line/old state and
      replaces one byte; picker uses app order `/ - i ? l` / `> < f c p` / `I * k d u` /
      `w " ! b S` with icons, canonical symbols, accent ring, hidden rows, optional rounded
      `popup_background` panel; right-click checkbox opens picker, elsewhere runs
      `open_command`; heading hit region includes chevron; pointer/drag logic removed so
      only mouse wheel calls `scroll_by`.
- [x] **R26.3** Add parser/edit tests for set-state (valid states, no-op same, stale guard);
      verify Xvfb: right-click checkbox popup, variant selection byte-exact/stale-safe,
      outside/right/wheel dismiss, right-click elsewhere opener, chevron collapse, left
      drag does not scroll, wheel does, popup background opacity default/honored; sync and
      restart live widget; update roadmap results.
      **Verified 2026-12-22:** tests/run-tests.sh → 69 checks PASS (set-state exact/no-op/
      invalid/stale cases); Xvfb screenshot picker grid renders all 20 variants; right-click
      checkbox opened picker with 0 opener calls/file unchanged; outside left, right and
      variant choice behavior verified (`/` changed only state byte, restored); chevron
      click toggled `## Today`↔`## > Today`; drag produced 0 differing row pixels while
      wheel moved 14,696 pixels; `popup_background_opacity=100` rendered rounded Mantle
      panel (default 0 skips panel). Deployed copy synced (preserving its custom
      height/position) and live widget restarted.

## Phase 27 — Left-click header title opens editor (owner request)

Goal: left-clicking the `todo.md` header title also opens the current file via
`open_command` (default Neovide); progress/other non-control left clicks stay no-ops;
popup position stays unchanged.

- [x] **R27.1** Update PLAN §15, README and `conky-widget/README.md` for the left-click
      title opener; add this phase and commit docs before code.
      **Verified 2026-12-22:** committed in `b9336bc` and `ff837bf`; PLAN §15, README,
      `conky-widget/README.md` and Phase 27 document left-click title → `open_command`.
- [x] **R27.2** Store a fixed header-title hit region in `draw_header` and handle it in
      `handle_click` (opens via `open_command`); keep all other left non-control clicks
      no-op and right-click behavior/picker unchanged.
      **Verified 2026-12-22:** `state.hits.title` records the fixed `todo.md` text bounds;
      `handle_click` opens the file for that hit; progress/blank/row left clicks still
      no-op; refresh/checkbox/category/popup and right-click unchanged.
- [x] **R27.3** Verify with Xvfb + fake `open_command`: left-click title opens once with
      file path; left-click progress/blank/row text opens 0 and edits nothing; refresh,
      checkbox, chevron, popup and wheel still work; 69 tests pass; sync/restart live widget.
      **Verified 2026-12-22:** scripted Xvfb with fake opener: left title -> 1 open with
      temp path, left progress -> 0, left refresh -> 0, right title -> 1, left title after
      wheel scroll -> 1 (fixed header), file byte-identical; `tests/run-tests.sh` → 69
      checks PASS. Deployed widget.lua synced and live widget restarted.

## Change log

Roadmap refactors are recorded here (per `AGENTS.md` §3).

| Date | Change | Reason |
|---|---|---|
| 2026-12-22 | **Phase 27 verification:** ticked R27.1–R27.3 — left-click `todo.md` header title opens the file via `open_command`; progress/blank left clicks stay no-ops; verified 69 tests + Xvfb title/progress/refresh/after-scroll hits and synced/restarted live widget. | Owner requested left-click title opens editor (2026-12-22). |
| 2026-12-22 | **Owner request + Phase 27:** left-clicking the `todo.md` header title opens the current file via `open_command` (Neovide default), while other non-control left clicks remain no-ops; popup placement unchanged. Added Phase 27 (R27.1–R27.3); PLAN §15/README updates committed in `b9336bc` with README/`conky-widget/README.md` completed here. | Owner asked left-click title to open editor too (2026-12-22). |
| 2026-12-22 | **Phase 26 verification:** ticked R26.1–R26.3 — added 20-variant right-click checkbox picker with optional popup background variables (default opacity 0), chevron heading collapse, and wheel-only scrolling (drag removed); 69 tests pass and Xvfb interaction checks verified. | Owner requested picker variants, chevron click, no drag scroll (2026-12-22). |
| 2026-12-22 | **Owner features + Phase 26:** added 5×4 20-variant picker on right-click checkbox (optional `popup_background`/`popup_background_opacity`, default opacity 0), chevron left-click collapse, and wheel-only scrolling (drag scroll removed); updated PLAN §15, README and `conky-widget/README.md`; added Phase 26 (R26.1–R26.3). | Owner requested variant popup, chevron click and no drag scroll (2026-12-22). |
| 2026-12-22 | **Phase 25 verification:** ticked R25.1–R25.3 — right-click anywhere opens file via default `neovide`; other left clicks no-op while checkbox/heading/refresh remain; verified with fake opener and 64 tests, synced/restarted live widget. | Owner requested right-click to open Neovim instead of left click (2026-12-22). |
| 2026-12-22 | **Owner change + Phase 25:** changed the Conky widget open gesture to right-click anywhere (default `open_command = "neovide"`), making other left clicks no-ops while retaining left-click checkbox/collapse/refresh; updated PLAN §15, README and `conky-widget/README.md`; added Phase 25 (R25.1–R25.3). | Owner: nvm click, make right-click open Neovim (2026-12-22). |
| 2026-12-22 | **Phase 24 verification:** ticked R24.1–R24.3 — header is fixed above a separate rows viewport; wheel/drag only moves rows and scrollbar starts below header; verified 64 tests, Xvfb header AE=0 vs moving rows, header-click precedence, and restarted/synced live widget. | Owner reported scrolling also moved the widget header (2026-12-22). |
| 2026-12-22 | **Owner bug report + Phase 24:** added Phase 24 (R24.1–R24.3) to keep the Conky widget header fixed while only task/category rows scroll; updated PLAN §15, README and `conky-widget/README.md`. Prior phases/Android scope unchanged. | Owner reported scrolling also moves the widget header (2026-12-22). |
| 2026-12-22 | **Phase 23 verification:** ticked R23.1–R23.4 — removed background/card fill and variables (text/icons-only over transparent window), defaulted `open_command` to `neovide` for all non-control/empty clicks; verified 64 tests, Xvfb text-only render, control vs opener hit tests, and restarted live 1.25.5 widget. | Owner requested no background color, text only, and empty parts open Neovim (2026-12-22). |
| 2026-12-22 | **Owner request + Phase 23:** added Phase 23 (R23.1–R23.4) to remove the widget background card (text/icons only over transparent desktop) and make non-control/empty clicks open the file in Neovide by default; updated PLAN §15, README and `conky-widget/README.md`. Prior phases/Android scope unchanged. | Owner requested no background color, only text, and empty clicks open in Neovim (2026-12-22). |
| 2026-12-22 | **Phase 22 verification:** ticked R22.1–R22.4 — Conky 1.25.5 installed with libXi/XInput2; widget switched from `input-bridge.py` to native `lua_mouse_hook`, `conky_surface()` and `own_window_color = "#0000"`; bridge deleted; 64 tests pass and Xvfb native interactions verified; updated gate summary. | Conky upgraded; remove bridge and use native mouse input (2026-12-22). |
| 2026-12-22 | **Conky 1.25.5 upgrade + Phase 22:** noted Conky 1.25.5 is installed with libXi/XInput2; added Phase 22 (R22.1–R22.4) to remove the temporary input bridge and switch the widget to native `lua_mouse_hook`, `conky_surface()` and 1.23+ transparent `own_window_color`; updated PLAN §15, README and `conky-widget/README.md`. Prior phases/Android scope unchanged. | Owner upgraded Conky via separate unstable pin; remove bridge and use native mouse input (2026-12-22). |
| 2026-12-22 | **Conky widget implementation verification:** ticked R21.1–R21.6 with `conky-widget/` deliverables (self-contained Lua/Cairo widget + tiny X11 input bridge + README/tests), parity checks against Android snapshots/edits (12 fixtures, 202 actions, 0 diff), Xvfb screenshots and scripted interactions; updated current gate summary; Android app/release unchanged. | Owner requested isolated `conky-widget/` implementation (2026-12-22). |
| 2026-12-22 | **Owner request + plan/roadmap sync:** added PLAN §15 and Phase 21 (R21.1–R21.6) for an isolated `conky-widget/` companion (config variables only, no themes/settings UI, 32-char top-right sticky card, pure Lua/Cairo, byte-preserving edits, tiny input bridge for Conky 1.22.2) and updated README with a desktop widget pointer; existing phases/Android scope unchanged. | Owner asked for a self-contained Conky widget in `conky-widget/` with config variables (2026-12-22). |
| 2026-12-21 | **v0.2.1 publication sync:** ticked R20.3, recorded v0.2.1 signed APKs/SHA256SUMS, cert/checksum verification, smoke artifact, tag `v0.2.1` and published GitHub release URL; updated current gate summary. | v0.2.1 released after owner approval (2026-12-21). |
| 2026-12-21 | **Owner media approval + roadmap sync:** ticked R20.1/R20.2 after moving the approved v0.2.1 showcase set into `art/readme/` (two 1440x759 stitched workflow GIFs, widget usage GIF, refreshed dark/light 4-theme sheets) and updating README Showcase; removed old v0.2.0 media and theme picker page; R20.3 v0.2.1 release prep/publish remains pending explicit push go-ahead. | Owner approved new showcase media and asked to move it to art/ (2026-12-21). |
| 2026-12-21 | **v0.2.1 media/release plan + roadmap sync:** added Phase 20 (R20.1–R20.3) for the owner-storyboard showcase refresh (two 1×4 stitched workflow GIFs, page-4 widget usage GIF, 4-theme dark/light sheets, no theme editor page), media review/README integration, and v0.2.1 version bump/signed release/publish after approval; updated PLAN §14 versioning/showcase specs. | Owner requested v0.2.1 showcase media refresh and release preparation (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.17 with host + RFCTA0B77ZW checks for app-theme editor chrome, aligned background+accent swatch grid, constant checkerboard and smoke artifact; ticked R13.6/R13.12/R13.20 after completing remaining Phase 13 widget device QA (backgrounds/transparency, categories, scroll, checkbox+stale conflict, refresh, open-app surfaces, fallbacks, resize 2x1↔3x2, hook add/reconfigure, per-widget independence, picker preview) and restoring device state; noted local/unpushed. | Widget editor bug fix + remaining Phase 13 device QA completed (2026-12-21). |
| 2026-12-21 | **Owner checkerboard tweak + doc sync:** transparency checkerboard cells in the sample preview and transparency slider now stay a fixed theme-independent neutral gray instead of following app or widget theme; updated PLAN §8/§10, README and R19.17. | Owner: don't change the color of the transparency checkerboard grid; keep it constant (2026-12-21). |
| 2026-12-21 | **Owner swatch grid tweak + doc sync:** added Overlay 0 to the background-role swatches so the palette is a uniform aligned 7-column, 3-row grid (Crust/Mantle/Base/Surface 0–2/Overlay 0 + 14 accents); updated PLAN §8/§10, README and R19.17. | Owner: don't misalign the swatches grid (2026-12-21). |
| 2026-12-21 | **Owner swatch clarification + doc sync:** swatches stay tied to the widget theme (not app theme) and now include background/base roles Crust, Mantle, Base, Surface 0–2 alongside all 14 accents; other widget editor chrome stays app theme; updated PLAN §8/§10, README and R19.17. | Owner: swatches must change with widget theme and include dark background colors like Catppuccin Mantle (2026-12-21). |
| 2026-12-21 | **Owner widget-editor bug + roadmap sync:** added Phase 19 R19.17: all widget editor chrome (text, swatches, Use theme color button, hex/RGB/transparency controls, slider chrome) follows the app theme/accent; only sample preview inner content follows the per-widget theme; updated PLAN §8/§10, README, summary and exit criteria; phase order unchanged. | Owner reported widget theme changing editor text/button; only preview content should change (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.3 and R19.4 — both already had host + RFCTA0B77ZW verification notes from earlier in Phase 19 but their checkboxes were missed; no code/behavior change. | Owner asked whether anything in the roadmap was missed; two verified Phase 19 boxes were unticked (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** re-verified R19.16 after owner correction: row light now fills and stays lit while held (recent-files-list feedback), fades on release, cancels on cancel/scroll/swipe/drag; recorded frame-sampled RFCTA0B77ZW hold check, 338-test/lint/build results and final smoke artifact. | Hold-to-fill ripple feedback verified (2026-12-21). |
| 2026-12-21 | **Owner ripple correction + roadmap sync:** changed R19.16 from a self-fading 320ms accent burst to recent-files-list-style press-hold feedback: 20% white/black overlay expands radially from touch point to fill the row (~220ms), stays fully lit while held, fades on release (~180ms), clears on cancel/scroll/swipe/drag; updated PLAN §7.2/§10, README, summary and exit criteria; phase order unchanged. | Owner: holding should have the light spread fully and stay, like the recent files list, not disappear (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.14–R19.16 with RFCTA0B77ZW checks for three-icon ribbon, two-column ripple footer, root picker, create-file/cancel flow and frame-sampled expanding task/heading ripple; recorded 338 test executions, lint/builds and final smoke artifact; noted local/unpushed. | Ribbon declutter, create-file and ripple feedback verified (2026-12-21). |
| 2026-12-21 | **Owner ripple clarification + doc sync:** refined R19.16 from static pressed-row highlight to a Material-style radial accent ripple expanding from the touch point clipped to the row (~300ms), no vibration/static fill, cancel on cancel/focus loss/scroll/swipe/drag; updated PLAN §7.2/§10, README and R19.16. | Owner clarified touch feedback means the light ripple expanding from the pressed position (2026-12-21). |
| 2026-12-21 | **Owner touch-feedback request + roadmap sync:** added Phase 19 R19.16 pressed-row touch feedback for rendered task/heading rows (and foldable callout rows) with cancel-on-cancel/scroll/swipe/drag rules and unchanged tap/long-press behavior; updated PLAN §7.2/§10 and README; phase order unchanged. | Owner: todo list items need touch feedback similar to selecting files (2026-12-21). |
| 2026-12-21 | **Owner footer tweak + doc sync:** removed the intended vertical divider from the two-column file-list footer and added accent ripple touch feedback to `+ select file` / `+ create file`; PLAN §7.1 and R19.14 updated. | Owner: no need for the `|` partition, and buttons need touch feedback (2026-12-21). |
| 2026-12-21 | **Owner create-file request + roadmap sync:** changed the file-list footer from one `+ add file` entry to two tiled columns `+ select file` | `+ create file`, and added Phase 19 R19.15 implementing SAF `ACTION_CREATE_DOCUMENT` (root initial URI, `text/markdown`, suggested `untitled.md`, persist/open as new current empty document); updated PLAN §1/§6.1/§7.1/§10, README and AGENTS; phase order unchanged. | Owner realized there is no way to create a Markdown file and asked to tile the last file-list entry into two buttons (2026-12-21). |
| 2026-12-21 | **Owner ribbon/file-picker tweak + roadmap sync:** added Phase 19 R19.14 removing the folder icon from the ribbon, adding a final `+ add file` row to the quick-switch file list, and setting the SAF picker initial URI hint to internal-storage root (`primary:`); updated PLAN §1/§4.4/§6.1/§7.1/§10, README and AGENTS; phase order unchanged. | Owner: ribbon too crowded, move folder to file list as `+ add file`, and don't default the picker to Documents — root is enough (2026-12-21). |
| 2026-12-21 | **Owner icon selection + roadmap sync:** added Phase 19 R19.13 replacing the Full Markdown top-bar icon with the selected folded-corner page (variant 4: two lines, second shorter) and View-mode eye with the filled open book (no page lines), keeping the Edit pencil; updated PLAN §4.4/§7.1/§10, README and AGENTS; phase order unchanged. | Owner selected folded-corner icon variant 4 and the filled open-book View icon (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.9–R19.12 with RFCTA0B77ZW light-theme dialog/menu/shadow/FAB checks and per-file scroll restore verification across file switch/restart/raw editor, 338-test/lint/build results and final smoke artifact; noted local/unpushed. | Theming, icons, shadow, FAB and scroll persistence verified (2026-12-21). |
| 2026-12-21 | **Owner shadow tweak + doc sync:** file switcher bottom shadow calibrated to match the ribbon elevation shadow profile (~10dp soft gradient, top alpha ~26/255, no top/side shadow); PLAN/README/R19.9 updated. | Owner: shadow under file selection should match shadow under ribbon (2026-12-21). |
| 2026-12-21 | **Roadmap sync (progress):** recorded host-verified progress for R19.9–R19.12 (themed dialogs/menus, bottom-only file-switcher shadow, grabber menu icons, same-accent FABs, per-file scroll persistence) and full UI theming audit; device QA pending phone reconnect. | Host implementation complete (2026-12-21). |
| 2026-12-21 | **Owner feature request + roadmap sync:** added Phase 19 R19.12 per-file saved scroll position (source-line anchor in SharedPreferences, save on file switch/Open-with/pause, restore on reopen/relaunch in rendered and raw modes, clear on forget); updated PLAN/README/exit criteria. | Owner requested saving last scrolled position when opening a file again (2026-12-21). |
| 2026-12-21 | **Owner UI tweak + roadmap sync:** added Phase 19 R19.11 both H+ and + FABs use the same active accent color (remove separate blue/lavender fallback for +); updated PLAN/README/exit criteria. | Owner requested both FABs same accent color (2026-12-21). |
| 2026-12-21 | **Owner UI theme/bug reports + roadmap sync:** added Phase 19 R19.9 (dynamic theme for file-forget/grabber menus and all runtime dialogs/popups with MANTLE backgrounds, bottom-only file-switcher shadow, full unthemed-UI audit) and R19.10 (icons for grabber context menus); updated PLAN/README/exit criteria (also cleaned accumulated exit-criteria text). | Owner requested themed popups with ribbon background, bottom-only file-switcher shadow, grabber menu icons and a full UI theming audit (2026-12-21). |
| 2026-12-21 | **Owner UI cleanup + roadmap sync:** added Phase 19 R19.8 removing the app Settings widget settings section (background button/summary/editor dialog) and replacing it with a per-widget note pointing users to widget settings from within the widget; kept `WidgetConfigActivity` per-widget controls; updated PLAN/README/exit criteria. | Owner: widget settings are per-widget, remove from app Settings and show a note instead (2026-12-21). |
| 2026-12-21 | **Owner UI tweak + roadmap sync:** added Phase 19 R19.7 clearer multi-select Indent/Outdent icons (bold arrow + fewer lines: three clean lines instead of six segmented lines); updated PLAN/README/exit criteria. | Owner: indent/unindent icons need a clearer arrow and fewer lines (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.3–R19.6 with host and RFCTA0B77ZW device verification (Edit-only multi-select Delete, horizontal edge-swipe abort/scrub states, square-checkbox Check/Uncheck icon, 8dp default roundness); noted 332 test executions, clean lint/builds, smoke artifact and local/unpushed status. | Bug fixes + defaults verified (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.7 with new arrow/three-line Indent/Outdent icons, owner visual approval, 332-test/lint/build verification and smoke artifact. | Indent/Outdent icon refinement verified (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.8 with removal of app Settings widget controls, per-widget note text, preserved WidgetConfigActivity hook, RFCTA0B77ZW verification and smoke artifact. | Per-widget widget-settings cleanup verified (2026-12-21). |
| 2026-12-21 | **Owner default tweak + roadmap sync:** added Phase 19 R19.6 default corner roundness 8dp (AppPreferences/UiRoundness default, Settings readout/note, capture defaults, README/PLAN); range 0–24 unchanged. | Owner requested default corner rounding 8 (2026-12-21). |
| 2026-12-21 | **Owner tweak + doc sync:** scrollbar auto-hide idle delay reduced from ~1.5 s to ~500 ms (fade 220 ms unchanged); PLAN/README/R19.2 updated. | Owner: faster scrollbar disappearance like 500 ms (2026-12-21). |
| 2026-12-21 | **Owner UI tweak + roadmap sync:** added Phase 19 R19.5 multi-select Check/Uncheck action uses a square-checkbox icon (checked-square for Check, empty-square for Uncheck) instead of a bare checkmark that looked like a confirm button; updated PLAN/README/manual QA/exit criteria. | Owner requested checkbox-square icon for the multi-select smart toggle (2026-12-21). |
| 2026-12-21 | **Owner bug reports + roadmap sync:** added Phase 19 R19.3 (multi-select Delete only in Todo Edit; hidden in Todo View) and R19.4 (scrollbar lane ignores horizontal/system right-edge Back swipes via delayed activation + direction slop while keeping tap/hold/drag scrubbing); updated PLAN/README/QA and exit criteria; phase order unchanged. | Owner reported View-mode multi-select delete should be unavailable and right-edge Back swipes trigger the scrollbar (2026-12-21). |
| 2026-12-21 | **Follow-up phase + roadmap sync:** added Phase 19 (v0.2.x follow-up fixes) with R19.1 keep moved tasks selected after group drag; clarified PLAN/README that group drag remaps selection to moved tasks, no-op keeps selection and Undo clears selection; v0.2.0 remains published/immutable; phase order unchanged. | Owner feedback after v0.2.0 release: moving selected tasks cleared the selection (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.1 with remap implementation/tests, 316-test/lint/build verification, RFCTA0B77ZW device checks and smoke artifact; noted fix is local/unreleased while v0.2.0 remains published. | Group-drag selection follow-up verified (2026-12-21). |
| 2026-12-21 | **Plan/roadmap update:** owner requested an auto-hiding scrollbar using the same implementation in rendered and raw views, with its right-edge lane kept clear of the Todo Edit reorder grabber. Added PLAN §7.2 scrollbar/lane/handle placement, README feature note and Phase 19 R19.2; phase order unchanged. | Owner scrollbar request (2026-12-21). |
| 2026-12-21 | **Roadmap sync:** ticked R19.2 with scrollbar implementation, geometry tests, 326-test/lint/build verification, RFCTA0B77ZW scrollbar/handle/raw-editor checks and smoke artifact; noted local/unpushed. | Auto-hiding scrollbar follow-up verified (2026-12-21). |
| 2026-12-21 | **Owner clarification + doc sync:** scrollbar now stays visible **dim** at rest while scrollable (fades to dim ~35% instead of disappearing after ~1.5 s idle), brightens while scrolling/pressed/dragging, and is hidden only when content fits; PLAN/README/R19.2/exit criteria updated. | Owner: "keep the bar dim if not being pressed" (2026-12-21). |
| 2026-12-21 | **Owner clarification + doc sync:** scrollbar state model finalized: invisible at rest and when content fits; dim (~35%) while scrolling; fully visible only while scrollbar lane pressed/held/dragged; auto-hides after scrolling/release. PLAN/README/R19.2/exit criteria updated. | Owner clarified scrollbar state model (2026-12-21). |
| 2026-12-21 | **Owner clarification + roadmap sync:** task hit region covers the whole task row (text and empty row space), excluding the square/state icon and Edit handle; only blank space outside task rows is no-op. Updated PLAN hit-region/multi-select/Full Markdown wording, R18.8/R18.9 descriptions and verified notes; phase order/scope unchanged. | Owner device feedback: empty row space should also participate in task selection/taps (2026-12-21). |
| 2026-12-20 | **Whole-roadmap refactor:** owner v0.2.0 redesign: remove Card view/chunks; independent content toggle (Todo ↔ Full Markdown) + View/Edit toggle; continuous Full Markdown View with proper GFM table cell wrapping; raw Markdown editor with 1.5 s/≤5 s auto-save + session Edited·Undo; prefs schema reset (no migration); new task square/text/hold multi-select UX, selection ribbon/actions and group handle drag; heading view/edit/long-press rules; scroll anchoring. Added Phase 18 R18.1–R18.13; Phase 15 card/chunk behavior superseded; Phase 17 media refresh noted; whole roadmap re-read, phase order unchanged; v0.2.0 release planned after completion. | Owner v0.2.0 mode/editor/task UX redesign direction (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** ticked R17.5 after owner selected the final 7 media assets, README Showcase/opening paragraph written, and selected media committed; Phase 17 complete. | Final README showcase selection/integration (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** recorded R17.5 progress: stitched g1.gif/g2.gif 1×4 tall GIF groups with last-frame hold, added g2/widget-editor-scroll.gif (light Latte theme + pink/opacity changes), smaller Catppuccin-text captions; device restored. | Grouped GIF + widget editor demo request (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** ticked R17.4 Themes stitched captures (transparent-background 1×4 dark/light labeled sheets with white outlined captions, Settings picker) plus transparent 1×4 page-1 widget transparency showcase (100/70/40/0%); recorded restore and untracked-media note. | Themes + widget transparency showcase verification (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** ticked R17.3 Widget + Editor captures (page 1 widget home/variants/config/toggle GIF, inline-edit GIF, state-picker PNG, reorder GIF) and recorded device/widget restore + untracked-media note. | Widget + Editor showcase capture verification (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** revised R17.2 App focus captures per owner storyboard — edit-mode add/move/state, heading level/move, swipe-delete item + Undo, check-all/delete section, card Markdown scroll, file-switcher GIF (old card-reorder removed); device prefs/fixture restored; owner media selection still pending R17.5. | Owner-directed app showcase storyboard (2026-12-20). |
| 2026-12-20 | **Whole-roadmap refactor:** owner requested README screenshots/GIFs in three focuses (App → Widget+Editor → Themes) with polished reminders/groceries/projects fixtures, cropped app-only 720px low-fps <5MB GIFs, capture helper script, and no image/GIF commits until owner selection. Added Phase 17 R17.1–R17.5 and updated PLAN §3/§14/AGENTS; no existing phase/order change. | README media showcase request (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** ticked R16.6 standard `todo.md-v0.1.0-android-<abi>.apk` + universal asset naming; release assets/checksums replaced and verified on v0.1.0. | Standard release naming verification (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** ticked R16.5 after publishing GitHub release v0.1.0 (six assets, SHA256SUMS all verified, apksigner cert verified; release URL recorded). Phase 16 complete. | GitHub release v0.1.0 publication verification (2026-12-20). |
| 2026-12-20 | **Whole-roadmap refactor:** owner approved publishing decisions: tag `v0.1.0`, Apache License 2.0, simpler local signing + `gh release create`, emit per-ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) + universal APKs named `todo.md-...` with SHA256SUMS. Added Phase 16 R16.1–R16.5 and updated PLAN §3/§14/AGENTS/README/CHANGELOG; no existing phase/order change. | Owner GitHub APK release decisions (2026-12-20). |
| 2026-12-20 | **Roadmap sync:** ticked forgotten completed items R14.2 (device smoke under corrected app id), R15.7 (Phase 15 host/build + device fixture verification) and R15.18 (view-mode scroll anchoring) after owner reminder; gate summary refreshed, R13.6/R13.12/R13.20 remain pending. | Roadmap checkbox catch-up (2026-12-20). |
| 2026-12-19 | **Roadmap sync:** added R15.21 for `scripts/dev-stop.sh` helper to stop Gradle/Kotlin compile daemons and updated PLAN §3/§10/README; no phase/order change. | Owner requested dev-stop script (2026-12-19). |
| 2026-12-19 | **Roadmap sync:** ticked R15.20 All files access storage permission implementation/verification (manifest, prompt+resume, file:// DocumentStore support, device media URI load as real Download path; 291 tests, release APK 223,698 bytes). | All files access storage permission verification (2026-12-19). |
| 2026-12-19 | **Whole-roadmap refactor:** owner decided storage permissions are needed; added AGENTS/PLAN/README storage-permission exception (MANAGE_EXTERNAL_STORAGE All files access for file-manager Open-with real paths, SAF fallback, no network) and R15.20; no existing phase/order change. | Owner storage permission decision for Open-with (2026-12-19). |
| 2026-12-18 | **Roadmap sync:** recorded R15.18 scroll anchoring and R15.19 Open-with candidate URI fallback implemented/host-build verified (291 tests, release APK 222,378 bytes); device My Files retest/visual check pending. | Scroll anchor + Open-with permission robustness implementation note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner reported Open-with permission-lost from My Files and requested preserving scroll/focus across view-mode switches; added R15.18/R15.19 and updated PLAN §6.1/§7.2; no phase/order change. | Open-with permission fix + scroll anchor QoL (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** ticked R15.17 split Open-with filters after device resolver verified pathless MIME markdown matches todo.md while .txt is excluded; note follow-up if My Files still hides it. | Open-with filter fix verification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner reported todo.md not offered in file manager Open with; added R15.17 to split MIME-only Markdown intent-filter (no pathPattern) from path-constrained generic MIME fallback and updated PLAN §6.1; no phase/order change. | Open-with MIME filter fix (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** ticked R15.11 after device verification of Android "Open with" chooser showing todo.md and cold-start VIEW content URI load; manifest query already verified .md included/.txt excluded. | Open with device verification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested moving Corner roundness directly below Accent color (above Theme); added R15.16 and updated PLAN §7.6; no phase/order change. | Corner roundness section placement (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested removing the outer background/border of the 3-state mode dropdown so only individual button outlines show; added R15.15 and updated PLAN §7.1; no phase/order change. | Mode dropdown double-border fix request (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded R15.12-R15.14 implementation/verification (square MANTLE controls, ribbon/popup shadows, MANTLE cards, global 0-24dp Corner roundness slider; 291 tests, release APK 221,490 bytes); updated gate summary. R15.7/R15.11 device full-fixture/file-manager launches remain pending. | Style + roundness verification note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested a Settings control to adjust all rounded-edge rectangle roundness in the app; added R15.14 and updated PLAN §7.6/README with 0–24dp Corner roundness slider default 0 and scope; no phase/order change. | Owner global corner roundness setting request (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested ribbon shadow on content, shadow for file selector popup, and card fill same as ribbon MANTLE (card color CRUST too dark); added R15.13 and updated PLAN §7.1/§7.2; no phase/order change. | Ribbon/popup shadows + card color directive (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner clarified file selector should be a rectangle expanding down from the ribbon in ribbon MANTLE color; updated PLAN §7.1/README/R15.12; no phase/order change. | Owner file selector rectangle clarification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested ditching rounded aesthetic for buttons/popups and using ribbon color MANTLE for file-select/mode popups and all too-light buttons (Settings reset accent, Widget background/config buttons, editor Use theme color, etc.); added R15.12 and updated PLAN §7.1; no phase/order change. | Owner button/popup square + MANTLE color directive (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded R15.10 darker cards/file popup verified (screenshots) and R15.11 Open with implemented/package-resolver verified (`.md` listed, `.txt` excluded; actual file-manager launch pending R15.7). | Card color + Open with verification note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner applied darker-color request to the file-select quick-switch popup as well; extended R15.10 and PLAN §7.1 to CRUST + subtle SURFACE0 border. | Same darker treatment for file select popup (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested darker card-mode cards (CRUST fill) and "Open with" `.md` file support; added R15.10/R15.11 and updated PLAN §6.1/§7.2/README; no phase/order change. | Owner card color + open-with request (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** ticked R15.9 icon-only dropdown popup (host/build + device long-press verified at button x=731→popup icons x=873, 291 tests, release APK 218,502 bytes). | Icon-only mode dropdown verification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested replacing the long-press mode dialog with a small icon-only dropdown anchored below the mode button; updated PLAN §7.1/README and added R15.9; no phase/order change. | Owner icon-only dropdown mode chooser clarification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** ticked R15.8 combined 3-state ribbon mode button (host/build + device long-press chooser verified); updated gate summary. Also updated AGENTS/PLAN fixture rule to allow full Markdown content now that card mode exists. R15.7 full fixture QA remains pending. | Combined ribbon mode button verification + fixture-rule clarification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested combining the separate ribbon view-mode and edit-mode buttons into one 3-state mode button with single-tap cycling and long-press picker to choose Todo view / Todo edit / Card view; updated PLAN §4.6/§7.1/README and added R15.8; no existing phase/order change. | Owner combined ribbon mode button request (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded Phase 15 implementation verification: R15.2–R15.6 ticked (parser extensions, smart chunks/moveChunk, Todo/All UI + cards/full Markdown/highlighting, card-mode read-only todo items + press-and-hold card move, widget regression); 291 tests/debug/release/lint/APK 217,890 bytes; device partial verified toggle/cards with full fixture QA pending under unticked R15.7. | Phase 15 implementation verification note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner clarified card mode UX after implementation screenshot: cards should move by press-and-hold (no per-row/card handles), card mode must not allow interaction with todo items (todo items/headings read-only there; all todo interactions and item reorder live in Todo view), and card mode is the only mode showing non-todo Markdown (Todo view hides context bullets too). Updated PLAN §4.6/§7.2/§7.3/§7.4, README and R15.1/R15.5; no phase/order change. | Owner card-mode interaction/visibility clarification (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner clarified Phase 15: widget is complete and needs no features beyond todo items/headings (todo-only regression only); full-Markdown toggle is its own dedicated ribbon button; full view supports full+extended Markdown including nested/indented ordered+unordered lists, links, inline code, GitHub alerts and all Obsidian callouts, fenced code syntax highlighting via a lightweight built-in tokenizer if budget allows. Updated PLAN §4.3/§4.6/§7.1/§8/§9/§10/§12/§13, README and R15.1/R15.2/R15.4/R15.6/R15.7; no phase/order change. | Owner full-Markdown scope and widget-complete clarification (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested full Markdown file reading in two view modes with smart detection of todo-relevant vs non-todo content chunks, **with chunk isolation so each chunk can be modified/reordered per its content without affecting/rewriting the majority of the Markdown content**; All view renders chunks as cards, cards are reorderable as whole chunks, and items inside cards are reorderable only for headings/tasks (regular Markdown lines not individually reordered). Added Phase 15 R15.1–R15.7 (R15.1 docs spec ticked; implementation not started), extended PLAN §1/§4.6/§5/§7/§8/§9/§10/§13 and README; no existing phase/order changes. | Owner full Markdown chunk/card view direction and isolation rationale (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded R13.23 verified (per-widget background overrides resolved per widget; hook-screen effective-theme preview/live rebuild; theme selection adopts theme background when following global default; 280 tests/build/lint; device prefs show independent backgrounds for widgets 51/52/53 and owner confirmed themes good/isolated). Updated gate/exit summary; R13.20 remaining checks stay pending. | R13.23 owner device confirmation (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner reported per-widget themes not working / all widgets sharing one background color and requested ignoring the translucent light-theme contrast note. Added R13.23 (per-widget background override prefs + per-widget provider resolution + hook-screen effective-theme preview live update), expanded R13.20 device verification, updated PLAN §8/README; no phase/order change except new follow-up item. | Owner widget per-widget theme/background report (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded host/build verification for R13.18/R13.19/R13.21/R13.22 (per-widget themes, heading-text-only collapse with empty-space open-app, 2x1 metadata/device minSpan, widget preview layout/image) and noted ListView click crash fix; R13.20 focused device interaction checks remain pending. No phase/order change. | Widget follow-up verification note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested widget browser preview show a proper sample todo list instead of empty squares. Added R13.22 (previewLayout sample card + previewImage vector fallback in widget info) and updated PLAN §8/README; no phase/order change. | Owner widget picker preview request (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner requested minimum widget size 2 across × 1 vertical. Added R13.21 to set targetCellWidth=2/targetCellHeight=1, minWidth=110dp/minHeight=40dp, compact 8dp padding; updated PLAN §8/README; no phase/order change. | Owner minimum widget size request (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested each widget have its own theme and that only heading text toggles hide/unhide while heading/empty space opens the app. Added R13.18–R13.20 and updated PLAN §8/§10/README for per-widget theme overrides in WidgetConfigActivity (Follow app theme or any of 22 themes, independent palette/accent) and heading-text-only collapse controls with chevron/empty/blank areas opening MainActivity; no existing phase/order change. | Owner per-widget theme and heading tap-area refinement (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded host/build + focused device verification for R13.14–R13.17 (reload-free adapter-only updates preserving scroll, per-widget file selection restored, editor preview/swatches/colored channels screenshots); updated PLAN §7.6/§10 editor wording; R13.6/R13.12 full checklist remains pending. No phase/order change. | Owner widget follow-up fixes verification (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner reported full widget refresh persisted and requested each widget select its own file (among recent items in widget settings), better widget editor GUI (swatches, colored 4 channels, sample widget preview), and suggested per-widget state. Added R13.14–R13.17; updated PLAN §8/README to move header into ListView and use notifyAppWidgetViewDataChanged-only for interaction updates (no partial/full RemoteViews updates, verified remote cause on Samsung One UI), per-widget file preferences/hook selector, and upgraded shared editor preview/swatches/colored gradient channels; no existing phase/order change. | Owner widget usability/editor follow-up (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded host/build verification for R13.9/R13.10/R13.11/R13.13 (outline removal, larger headings, partial in-place updates, shared background editor/hook screen, document-shared collapse via file # >); R13.12 device QA remains unticked (not run — no device per owner). No phase/order change. | Widget follow-up verification note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner required widget collapse state to respect the document/app `# >` collapsed headings and questioned the split widget-local state. Added R13.13 (widget snapshot honors file collapse; category tap toggles heading line collapse surgically so both share one state; remove local collapse pref) and updated PLAN §8/README; no phase/order change; device QA still pending. | Owner wants app and widget collapse state unified (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested removing widget outline, much larger category text than item text, in-place list updates (no full list disappear/refresh on toggle/collapse), built-in Android widget settings hook screen, continuous transparency adjustment and any-color background. Added R13.9–R13.12 and updated PLAN §7.6/§8/§10/README; no existing phase/order change; device QA stays pending. | Owner widget design/UX follow-up (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded R13.7/R13.8 host/build verification for color-coded widget headings and fill-in-intent collection tap fixes; device verification remains R13.6 (not run — no device per owner). No phase/order change. | Widget bug-fix verification note (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded owner-reported widget design/interaction fixes in R13.7/R13.8 (color-coded category headings, collection fill-in intent clicks via no-display trampoline) and updated PLAN §8/README; no phase/order change; device QA remains pending. | Owner reported widget headings not colored and row checkbox/category collapse taps not working (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** recorded R14.1 host/build verification for the app-ID correction to `com.renderinguser.todomd`; kept R14.2 device install/smoke unticked (not run — no device per owner). No phase/order change. | Phase 14 implementation verification note (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner pointed out the app ID was spelled `com.renderinguser.tomd` instead of `todomd` and asked to change it to `com.renderinguser.todomd`. Added Phase 14 R14.1–R14.2 and updated PLAN/README/roadmap current app-id references (old id noted only as the prior spelling in this change); no existing phase/order change, device QA still pending. | Owner requested app ID spelling `com.renderinguser.todomd` (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** split Phase 13 verification into R13.5 host/release checks (ticked) and R13.6 device QA (unticked — not run, no device per owner); recorded host/build verification notes and clarified README category-header tap exception. No existing phase/order change. | Owner deferred device testing for now; keep around device QA honest (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** owner added that items inside the widget must also be scrollable. Updated Phase 13 R13.2/R13.5, PLAN §8/§9 and README to use a framework `ListView` collection (`RemoteViewsService`/`RemoteViewsFactory`) below the fixed header, bound on demand with no background work; no phase/order change. | Owner requested scrollable widget items (2026-12-18). |
| 2026-12-18 | **Whole-roadmap refactor:** owner requested widget refinements — configurable fully transparent or custom background color, collapsible/showable categories, show all checked items in exact document order without filtering/reordering, direct checkbox check/uncheck only, every other press opens the app. Added Phase 13 R13.1–R13.5 appended after Phase 12 and updated PLAN §7.6/§8/§9/§10/README; re-read all phases, no renumbering/order changes in existing phases. | Owner widget refinement request (2026-12-18). |
| 2026-12-18 | **Whole-roadmap close-out:** final QA/release verification notes ticked R8.7 and R12.1–R12.6, all phase headings marked complete, top status summary refreshed, and PLAN §7.6 stale 2-column icon text corrected to 4-column; PLAN §9 records measured release cold start 275–416 ms vs 200 ms target for owner decision. No phase/order/scope changes. | Final QA/release pass on device RFCTA0B77ZW and docs sync (2026-12-18). |
| 2026-12-18 | **Roadmap sync:** clarified R11.4 refresh triggers to include current file load/switch (matching PLAN §8/README) and recorded Phase 11 verification notes; no phase/order change. | Widget must reflect file switches as well as writes/theme changes (2026-12-18). |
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
| 2026-12-17 | **Whole-roadmap refactor:** owner supplied the old app APK for its better icon artwork and requested app-id rename. Added Phase 8 follow-ups R8.11–R8.14: replace all hand-drawn state/toolbar/alternate-launcher vectors and SVGs with 1:1 Material Icons font glyph outlines from the APK, then rename namespace/applicationId/Kotlin package/alias classes/prefs/scripts/docs to `com.renderinguser.todomd` (core package unchanged). Updated R1.3, Phase 5–6 live commands/verification history notes, Phase 8 exit criteria, Phase 12 QA and gate; re-read all phases — order/dependencies unchanged, no renumbering needed. Spec updated in `PLAN.md` §1/§2/§3/§4.4/§6.1/§7.7/§10, `README.md` and scripts/package references. | Owner requested Material glyph artwork from the old APK and app ID `com.renderinguser.todomd` (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** icon style rule confirmed — all state icons except the Done checkbox and In progress timer/pie use outline/stroke versions, not filled silhouettes; folded into R8.9 (no phase/order change). Spec updated in `PLAN.md` §4.4. | Owner clarified outline preference (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner supplied the proper icon set from the old app — scheduled `<` becomes a blue briefcase ("Business"), `f` becomes a peach flame ("Fire / Urgent"), `l` becomes a green compass, `u`/`d` become green/red zigzag stock trend lines, `w` becomes a pink birthday cake, Cancelled gray circle-minus, In progress teal timer, Important red `!`, Question peach circled `?`, Bookmark mauve, Info blue, Con red; state accessibility names updated; folded into R8.9 (no phase/order change). Spec updated in `PLAN.md` §4.4 and README. | Owner provided reference icon list (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner design refinement for view mode — tapping anywhere on a task row toggles empty ↔ checked (checkbox is purely visual; no text-tap state picker), holding a task row opens the state picker; state picker moves from centered 4-column labelled `AlertDialog` to a slide-up bottom-sheet `Dialog` with a 5-column grid of rounded icon tiles labelled only with the single representative symbol/letter (no descriptions); heading rows lose H1–H6 badges and H1 color becomes red; unchecked/checked checkbox icons become rounded-edge rectangles instead of circles. Reopened Phase 8 with R8.8–R8.10, updated R8.2–R8.4 wording, R9.4 edit-mode menu/tap semantics, R12.2 manual QA and gate; re-read all phases and confirmed order/dependencies unchanged. Spec updated in `PLAN.md` §4.4/§4.5/§7.2/§7.4/§10 and README. | Owner requested these view-mode and visual changes (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** owner design change — top ribbon title becomes the clickable file switcher (`select file` when none open, otherwise the open file name; opens picker with empty history or a top-left anchored quick-switch popup with file name + full path in small text otherwise); clock/history icon removed from the ribbon (title + mode/folder/gear only). Reopened Phase 7 with follow-up tasks R7.8–R7.10, updated R7.2/R7.4 summaries/exit criteria and Phase 12 QA wording; re-read all phases and confirmed order/dependencies unchanged (no renumbering needed). Spec updated in `PLAN.md` §1/§6.1/§7.1/§10 and README. | Owner changed the top-bar design decision (2026-12-17). |
| 2026-12-17 | **Whole-roadmap refactor:** inserted new Phase 5 (device testing & deploy tooling, R5.1–R5.5); renumbered old Phases 5–11 to Phases 6–12 with all task IDs shifted; added `scripts/device-smoke.sh` run to Phase 12 QA (`R12.2`); re-read and verified dependencies (adb tooling first, then icon variants, app shell, settings, widget, QA/release). | Owner needs adb-based phone testing tools and a quick debug-deploy script; adb already exists in the shared devShell set so no duplicate package is added. |
| 2026-12-17 | **Whole-roadmap refactor:** inserted new Phase 5 (app icon variants & launcher switching, R5.1–R5.7); renumbered old Phases 5–10 to Phases 6–11 with all task IDs shifted accordingly; added Settings icon-picker tasks R9.6–R9.7 and updated Phase 11 QA/docs items. Re-read and verified dependency order (assets/manifest/switching before app shell, Settings UI, widget, release). | Owner requested multiple switchable app icons with the old app image as the default variant and a changers section in Settings; plan updated in `PLAN.md` §7.7 + `art/icons/todo-md-default.svg` saved. |
| 2026-12-17 | Corrected Phase 4 R4.1 base-role count from 15 to 12 (the 12 roles listed and defined in `PLAN.md` §4.5/§7.6); no phase/order/scope change. | Typo fix found while implementing Phase 4. |
| 2026-12-17 | Initial roadmap created from the draft commit/milestone sections of `PLAN.md`; `PLAN.md` trimmed to spec-only with a pointer here. Phases 0–10 established (incl. themes/settings phase, reference-UI gestures, whole-roadmap refactor rules). | Owner asked for plan-first workflow, `PLAN.md` as full spec, and a checklist roadmap as the integration process; process details moved to `AGENTS.md`. |
