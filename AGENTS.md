# AGENTS.md — working rules for todo.md

This file tells AI agents (and humans) how to plan, build, test, and commit work in this
repository. Read it together with `PLAN.md` and `ROADMAP.md` before touching anything.

## 1. Documents and their authority

| File | Owns | Answers |
|---|---|---|
| `PLAN.md` | The **full app specification** | *What* the app is and does: grammar, data model, edit operations, UI, theming, widget, budgets, test requirements, risks. |
| `ROADMAP.md` | The **process of integrating the plan** | *In what order* and *how far along*: phases, individual actions as checklists, exit criteria, change log. |
| `AGENTS.md` | How agents work in this repo | Rules, workflow, commit format, testing, pitfalls. |
| `README.md` | User-facing presentation | Pitch, availability, installation, build/run commands, feature list, AI disclosure. |

Precedence when they disagree: the owner's latest explicit instruction wins, then
`AGENTS.md` (process), then `PLAN.md` (spec), then `ROADMAP.md`, then `README.md`. If two
documents disagree, fix the documents in the same piece of work — never silently pick one.

`PLAN.md` must stay a **spec**, not a task tracker. `ROADMAP.md` must stay a **checklist**,
not a place to define behavior. Behavior details belong in `PLAN.md`; roadmap items link back
to plan sections when useful.

## 2. Non-negotiable rules

- **Never push.** Do not run `git push`, `gh repo create/edit`, or any remote-modifying
  command unless the owner explicitly asks for that push in the current message. Local
  commits only. Do not add remotes or change remote URLs.
- **Never rewrite history.** No force-push, rebase of existing commits, or amending commits
  that already exist, unless the owner explicitly asks.
- **Never squash unless the owner asks.** Do not proactively squash, reword, or rewrite
  existing commits. **Only when the owner explicitly asks to squash in the current
  message**, squash the current task's **local/unpushed** commits into **2–5 relevantly
  categorized commits** (for example `theme`, `icon`/launcher, `settings`/UI, and `docs`).
  Squash only commits not yet pushed and belonging to the current unpushed work; never
  rewrite pushed or shared history or touch unrelated earlier commits. Verify the final tree
  hash matches before/after the squash exactly, leave the working tree clean, and never push
  as part of squashing.
- **Planning gate:** implementation does not start until the owner explicitly says so. While
  the gate is closed, only docs, planning, and devShell/tooling work is allowed — do not
  scaffold Gradle/Android app code. When the gate opens, follow `ROADMAP.md` top to bottom.
- **No unapproved dependencies.** No AndroidX, Compose, Material Components, Room, Hilt,
  WorkManager, JSON libraries, coroutines library, analytics, crash reporters, or any other
  third-party runtime dependency. Only the Android framework, Kotlin stdlib, and JUnit 4 for
  tests. Adding anything requires an explicit owner decision recorded in `PLAN.md`.
- **No network; storage access allowed by owner decision (2026-12-19).** The app remains
  offline-only: never add `INTERNET` or network code. SAF-picked files still use persisted
  URI permissions, and for file-manager "Open with" on real filesystem paths the app may
  request `MANAGE_EXTERNAL_STORAGE` ("All files access") on Android 11+ (prompting through
  the system Special App Access screen, with SAF fallback when denied). Keep storage
  permission use scoped to opening/reading/writing the user's Markdown files; add no other
  storage/unrelated permissions and record any change here and in `PLAN.md`.
- **Never commit generated or local files** (`build/`, `.gradle/`, `local.properties`,
  `*.apk`, `dist/`, keystores, signing properties, IDE files); `.gitignore` covers them. Do
  not commit APKs/binaries or release secrets.
- **Release signing/publishing:** release keystore + credentials live outside the repo
  (`~/.config/todo-md/`); Gradle reads `TODO_MD_KEYSTORE_*` env vars via
  `scripts/release-build.sh`. Verify signed APKs with `apksigner`, check permissions/size,
  generate SHA-256 checksums in `dist/`, and publish only from explicit owner instruction
  (never push/tag or run `gh release create` without that explicit ask in the current
  message). Release artifacts use `todo.md-v<version>-<abi|universal>.apk` naming.
- **Do not edit the Markdown document format out of the spec.** Byte-preservation is the
  product; see section 6.

## 3. Feature and change workflow — plan first, roadmap second, code last

Every new feature, behavior change, UI tweak, constraint, or dropped feature follows this
order. No exceptions, including "small" changes.

**Owner suggestions are always recorded first.** Whenever the owner suggests or requests a
change — even a casual style tweak, a "maybe", or an "if possible" idea — update `PLAN.md`
to include it, update `ROADMAP.md` (and refactor the whole roadmap per step 4 when needed),
and update every other relevant doc (`README.md`, `AGENTS.md`, etc.) **before** writing
code. Never implement a change that is only in code; all relevant docs must be kept in sync
for every change.

1. **Read** `AGENTS.md`, `PLAN.md`, `ROADMAP.md`, and the relevant source files.
2. **Write to the spec first (`PLAN.md`).** Before any code:
   - add or update the feature in every affected section (vision, grammar/model, edit
     operations, UI, theming, widget, performance budgets, testing, risks, open questions);
   - remove or rewrite anything now stale or contradictory;
   - record chosen defaults for open decisions (or ask the owner if truly blocking).
   A requirement that exists only in a code commit is a process bug.
3. **Update the other plan docs (all of them).**
   - `README.md` when the change is user-visible (features list, build commands, etc.).
   - `ROADMAP.md` per the refactor rule below.
4. **Refactor the roadmap (`ROADMAP.md`) before implementing.**
   - Turn the plan delta into individual, concrete, verifiable actions grouped into phases,
     in dependency order, each with a checklist item (`- [ ]`) and (usually) an intended
     commit title.
   - **If a plan change affects the roadmap in any way — new phase, removed phase, ordering,
     scope, dependencies, exit criteria — refactor the WHOLE roadmap**, not just the touched
     line. That means: re-read it top to bottom, renumber phases/tasks, re-group, re-order
     by dependency, delete obsolete items, integrate new items, update exit criteria,
     progress marks, and the change log. A plan change must never leave a roadmap that is
     half-old, half-new. Commit the plan + roadmap refactor before code lands.
   - Record the refactor in the roadmap's **Change log** (date + one-line reason + which
     phases were reworked).
5. **Implement** in small, self-contained increments. Keep the code consistent with the
   surrounding style and with `PLAN.md`; do not add features that are not in the plan. If
   implementation reveals the plan is wrong, go back to step 2.
6. **Test** as you go (section 5). A roadmap item is ticked only after its behavior is
   implemented and its checks pass.
7. **Update the roadmap checkboxes**, tick only verified items, and note anything left
   untested (for example "device QA not possible" stays a note on the item, not a tick).
8. **Commit** using the format in section 4. Never push.
9. **Report** to the owner: what changed, checks run, open questions or risks.

## 4. Commit message format (standardised)

All new commits use **Conventional Commits**:

```
<type>(<scope>): <summary>

[optional body: what changed and why, wrapped at ~72 columns]

[optional footer: Refs: R4.2, Plan: §7.6]
```

Rules:

- `type` is one of: `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `style`, `chore`,
  `build`, `ci`, `revert`.
- `scope` is optional but normally one of: `core`, `parser`, `editor`, `theme`, `ui`,
  `settings`, `widget`, `nix`, `build`, `docs`, `plan`, `roadmap`, `agents`, `readme`,
  `repo`. Use the narrowest accurate scope.
- `summary`: imperative mood, lowercase first letter, no trailing period, ≤ 72 characters,
  describes the user- or developer-visible result ("add toggle operation", not "added",
  not "fix stuff").
- Body: explain *why* when it is not obvious; mention behavior changes and migration notes.
- Footers: reference roadmap task IDs (`Refs: R4.2`) and plan sections (`Plan: §7.6`) when
  applicable.
- One logical change per commit. Keep docs/plan/roadmap commits separate from code commits
  when practical. Do not mix unrelated refactors.
- **Do not squash by default.** Only if the owner explicitly asks in the current message,
  squash the task's local unpushed commits into 2–5 relevantly categorized commits per
  section 2, verify the final tree hash is unchanged, and note the squashed commit list in
  the report.
- Commits are dated the actual current time unless the owner explicitly requests another
  date.
- Commit only when the relevant checks pass (`ROADMAP.md` exit criteria + section 5).
  Never leave a broken build in a commit (`WIP` commits are not allowed on the main line).

Examples: `docs(agents): add agent workflow and commit conventions`,
`feat(core): add surgical toggle operation`, `feat(ui): add edit mode drag handles`,
`test(core): cover collapse boundary cases`.

## 5. Testing and verification

Toolchain: everything runs inside the Nix devShell. Prefer `nix develop -c <cmd>` or enter
the shell with `nix develop`; never rely on host Java/Gradle/Android tooling.

- **Core (JVM, JUnit 4):** `./gradlew test` (or `nix develop -c ./gradlew test`).
  - Parser/editor changes require tests alongside the code:
    - byte-identical round-trip (`render(parse(text)) == text`) over the messy-text corpus:
      CRLF/LF/mixed, BOM, no final newline, tabs, trailing spaces, unicode/emoji, closing
      heading hashes, fenced code, HTML comments, nested/ordered/loose lists, all 22 states,
      lower/upper `x`;
    - parser tree shape, collapse boundaries, indentation, continuation lines, inline spans;
    - **surgical diff assertions** for every edit operation: the output must differ from the
      input only in the expected line(s)/character(s);
    - property tests: toggle → untoggle is identity; move down → move up restores exact
      bytes; indent → outdent restores when not clamped;
    - stale-snapshot/precondition tests.
  - Theme tables: every theme defines every role, hex values valid, default accent valid,
    Mocha defaults match the documented hex values.
  - Edge cases listed in `PLAN.md` §10 must stay covered.
- **Android build:** `./gradlew assembleDebug` and `./gradlew assembleRelease` must succeed.
  Release also verifies R8/resource shrinking, the ≤ 500 KB APK budget, and `unzip -l`
  contents; remember the read-only Nix SDK needs `buildToolsVersion = "36.0.0"`.
- **Device testing (real phone over adb):** `adb` is already provided by the devShell's
  shared `androidenv` platform-tools set (no separate adb package). Use
  `scripts/dev-deploy.sh` for the fast debug loop (build → `adb install -r` → `am start`) and
  `scripts/device-smoke.sh` for the adb smoke gate (resumed `MainActivity`, no fatal logcat
  entry, process alive, screenshot/logcat under `build/device-qa/<timestamp>/`). Both accept
  `-s SERIAL` / `ANDROID_SERIAL`, `--no-build`, re-exec inside `nix develop`, and fail cleanly
  when no device is connected. Run the smoke script before calling UI/widget/SAF work
  verified on device and record the artifact folder. Device-only checks stay unticked as
  "not run — no device" when no phone is attached — never claim a device run you did not do.
  Do not add AndroidX instrumentation/test libraries; on-device verification is these adb
  scripts plus the `PLAN.md` §10 manual checklist (framework-only instrumentation would need
  plan-first owner approval).
- **Tests are not optional.** Never delete, skip, or weaken a test to get green; fix the code
  or, if the spec changed, update the spec and test together. Do not mark a roadmap item done
  while its checks fail.
- **Use task items for actual todo rows; full Markdown content is allowed in fixtures:**
  when writing device QA documents, manual test fixtures, or documentation examples,
  represent real checklist/todo rows with task items (`- [ ] ...`), not plain bullets.
  Since full Markdown support (continuous Full Markdown View plus raw Markdown Edit) is
  part of the app, fixtures and examples may and should also include ordinary Markdown
  content — plain bullet/numbered lists, nested/indented lists, prose, tables (including
  long cell text to exercise per-cell wrapping), code blocks, blockquotes, GitHub/Obsidian
  callouts, links, thematic breaks — to exercise full-Markdown reading. Don't use plain
  bullets in place of actual todo task rows; use them only as ordinary Markdown content.
- **Manual QA:** `PLAN.md` §10 lists the device QA checklist. Run the relevant parts when a
  UI/widget/SAF change lands; record pass/fail or "not run — no device" in the commit body
  or roadmap note. Honesty over optimism.
- **Performance budgets:** spot-check parse benchmarks and release size after relevant
  changes; flag any regression in the report.
- Keep the build free of new warnings where practical; no new lint disable comments without
  a reason in the commit body.

## 6. Things to watch out for

**Lossless source fidelity**
- Never render the document from the parsed AST and write that back. Writes are built from
  preserved raw lines; only the intended characters/lines change.
- `RawLine(text, eol)` keeps each line ending (`\n`, `\r\n`, or `""` on a last line without
  a newline). BOM is remembered and re-emitted. New lines use the dominant terminator.
- UTF-8 only: invalid UTF-8 is rejected with an error message, never silently rewritten.
- Toggling a state replaces exactly the character inside `[ ]`. Collapsing edits only the
  heading line (`# > ` ↔ `# `). Reorder moves whole line ranges byte-for-byte.

**Parsing**
- Line precedence: fence/HTML-comment state → heading → list item → prose. Code fences and
  HTML comments are opaque: no tasks or headings inside them, ever.
- ATX headings only (v1); setext is prose. `# > Title` is a collapsed heading; `>` only
  counts directly after the hashes. Escaped `\>` is literal title text.
- Collapsed heading hides everything until the next heading with level ≤ its level, or EOF.
- Indentation nesting: tabs count as 4 columns for comparison but original bytes never
  change. Continuation lines belong to the item but are never tasks.
- List markers: `-`, `*`, `+`, `N.`, `N)`; checkbox token is exactly `[s]` where `s` is one
  of the 22 markview state characters. Keep one single source of truth for the state table.
- Checked casing: read both `x` and `X`; writing preserves the existing casing, and a newly
  checked task follows the document's dominant checked casing (default `x`).

**Editing and concurrency**
- Every write is preceded by a re-read + full-byte snapshot compare. If the file changed
  underneath (Syncthing!), re-apply by anchor if safely possible or reload and tell the
  user. Never write from a stale snapshot.
- Serialize writes through one executor; write the complete rendered text via SAF
  `openOutputStream(uri, "wt")`.
- After an edit, re-parse and re-resolve row/block IDs; never reuse stale line indices.
- Undo restores exact original bytes and goes through the same precondition check.

**Theming (default Catppuccin Mocha + lavender accent)**
- Dynamic colors are resolved through theme **roles** at draw time. Never hardcode Mocha
  hex in UI code. All themes define the base roles and all 14 accent roles.
- The chosen accent role drives primary chrome; default is Mocha + lavender. Widgets,
  dialogs, and system bars follow the active theme too.

**UI and gestures**
- Framework-only views: no XML row layouts, no AndroidX/RecyclerView/Compose. One main
  Activity + one Settings Activity. Only visible rows are laid out/drawn.
- Do not break the reference layout: title left; content toggle (list/folded page), mode
  toggle (open-book/pencil), settings gear right; the open/create file actions are the final
  two-column `+ select file` | `+ create file` row in the file list, not ribbon icons; view
  mode clean; edit mode has `≡` handles, swipe-delete + Undo pill, H+ and + FABs.
- Drag/swipe gestures must work with `ScrollView`: start drags only from the handle,
  `requestDisallowInterceptTouchEvent` while dragging, clear slop thresholds, snap-back on
  invalid drops, auto-scroll near edges.
- Keep touch targets ≥ 40–48dp; themes must remain readable in light variants too.

**SAF, widget, platform**
- No `MANAGE_EXTERNAL_STORAGE`; use `ACTION_OPEN_DOCUMENT`, `CATEGORY_OPENABLE`, MIME
  `text/*` plus `*/*` fallback, persist read/write permission.
- Recent history: max 10 entries, most-recent-first, no duplicates, forgetting releases
  non-current permissions.
- Widget: `updatePeriodMillis = 1800000` (30 min accepted by owner), no alarms, services,
  or background polling. Widget toggles send line index + expected raw line + new state;
  the receiver verifies before writing. Always render fallback text on missing permission
  or file.
- API 26 minimum; target/compile SDK 36.

**Launcher icon variants**
- Built-in variants live in an icon catalog; `default` is the old app's `todo.md` M-check
  mark (`art/icons/todo-md-default.svg`). Never hardcode launcher icon choices outside the
  catalog.
- Manifest uses one exported `<activity-alias>` per variant targeting `MainActivity`; only
  one alias is enabled at a time. When switching, enable the chosen alias first, then
  disable the others; reconcile aliases with the `app_icon_id` pref on app start. Changing
  icons never touches document data, other prefs, or the widget. Launcher refresh timing is
  the launcher's business — tell the user it may take a moment.

**Budgets**
- Release APK ≤ 500 KB (stretch 350 KB), cold start ≤ 200 ms, typical file parse < 5 ms,
  zero background work when the app is closed. Anything that threatens these needs a
  `PLAN.md` update and owner discussion.

## 7. Where to find things

- `PLAN.md` — full app specification (start with §1 Vision and §2 Stack decisions).
- `ROADMAP.md` — the phased checklist; work top-down and only on unticked items.
- `PLAN.md` §10 — test requirements, manual QA checklist and the adb device testing flow.
- `scripts/dev-deploy.sh`, `scripts/device-smoke.sh` — quick phone deploy and adb smoke gate.
- `scripts/dev-stop.sh`, `scripts/release-build.sh` — stop dev daemons; signed release APKs/checksums.
- `art/demo/`, `scripts/demo-capture.sh` — README fixtures and capture helper. Do not commit generated images/GIFs in `art/readme/` until the owner selects them; back up/restore device prefs/widgets around captures and never touch `/sdcard/Sync/todo.md`.
- `flake.nix` / `flake.lock` — pinned devShell (JDK 21, Gradle, Android SDK 36).
- `README.md` — user-facing docs; keep its feature list in sync with user-visible changes.

## 8. Quick checklist for every task

- [ ] Read `AGENTS.md`, `PLAN.md`, `ROADMAP.md` and relevant code.
- [ ] Spec updated first (`PLAN.md`), all affected sections, nothing stale.
- [ ] `README.md` updated if user-visible.
- [ ] `ROADMAP.md` fully refactored if phases/order/scope changed (whole-file pass + change
      log entry).
- [ ] Roadmap tasks implemented; tests added/updated; checks run (`./gradlew test`,
      `assembleDebug`, release checks when relevant).
- [ ] Roadmap checkboxes ticked only for verified work.
- [ ] Commit in `<type>(<scope>): <summary>` format; **no push**.
