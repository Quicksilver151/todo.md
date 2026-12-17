# todo.md

An ultra-lightweight Android todo app that is really a surgical Markdown editor. Point it at
a plain `.md` file (for example one kept in sync by Syncthing) and it renders your headings
and checklist items, while every interaction writes back only the exact character or line
that changed — the rest of the file stays byte-for-byte untouched.

- Opens one Markdown file via Android's document picker, remembers it, and keeps a history
  of recently opened files to switch between.
- Renders Markdown headings (with a `# > heading` collapsed-section marker), nested lists,
  and all 22 checkbox states from `markview.nvim`, with matching icons and a Catppuccin Mocha
  theme.
- Strict source fidelity: CRLF/LF, BOM, trailing newline, spacing, and untouched lines are
  preserved. Tasks inside code fences or HTML comments are never treated as tasks.
- Check tasks with a tap, edit text, add/delete/reorder items by drag handle or swipe, and
  change any task to any markview state. External file changes reload live without clobbering
  edits.
- Settings screen with built-in themes (Catppuccin Mocha/Macchiato/Frappé/Latte, Nord,
  Gruvbox, and more) and a selectable main accent color. Default: Catppuccin Mocha with a
  lavender accent.
- Optional home-screen widget that refreshes every 30 minutes and lets you tick off tasks
  without opening the app.
- Offline only: no accounts, no cloud, no network permissions. Sync is left entirely to
  whatever tool you already use on the file.

## Repository availability

## Installation

## Build and run

The toolchain is pinned in a Nix flake devShell. With Nix (flakes enabled):

```sh
nix develop
```

This provides JDK 21, Gradle, and Android SDK 36 (platform, build-tools, platform-tools) —
no Android Studio required. Once the Gradle project is present (see [PLAN.md](PLAN.md)):

```sh
./gradlew test             # JVM tests for the parser/editor core
./gradlew assembleDebug    # build app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## AI disclosure

This project uses the [0RWX](https://0rwx.com/) framework, extended with separate human/AI
permission groups (same method as [NixGui](https://github.com/Quicksilver151/NixGui#ai-disclosure)).

| Actor | Permissions | Role |
| --- | --- | --- |
| Human (owner) | `r-x` | directs, reviews, and runs the work; no hand-written code |
| AI (group) | `rwx` | drafts code and docs, runs builds and tests under direction |
| **Label** | **`r-x:rwx`** | `AI:X` in single-axis 0RWX terms |

Bits: `r` read/inspect, `w` write/modify, `x` execute/run/build, `-` denied.
Order is `human:ai`; `rx:rwx` is accepted shorthand.

The label describes the dominant contribution mode, not every file. Changes where the split
differs should carry their own label. The human `w` bit is currently unset because no code or
docs have been hand-written; if that changes, the label becomes `rwx:rwx`.

For AI, `x` covers repository-local builds, tests, and agentic tool use. It does not cover
installing and using the app on the owner's phone, or the owner's Syncthing setup; those are
human-run.
