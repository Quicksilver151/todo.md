#!/usr/bin/env bash
# Stop host-side Gradle and Kotlin compile daemons left running after builds.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

usage() {
  cat <<'EOF2'
Usage: scripts/dev-stop.sh [-h|--help]

Stop the host Gradle daemon(s) and Kotlin compile daemon used by todo.md builds.
These are build-tool processes, not the Android app; they normally linger to speed up
the next ./gradlew invocation. Run this when you want to free their memory/CPU.

Re-executes inside the pinned Nix devShell when Java is not on PATH.
EOF2
}

while [ $# -gt 0 ]; do
  case "$1" in
    -h|--help) usage; exit 0 ;;
    *) echo "error: unknown option '$1' (try --help)" >&2; exit 2 ;;
  esac
done

if ! command -v java >/dev/null 2>&1; then
  if [ "${TODO_MD_IN_DEVSHELL:-0}" != "1" ] && command -v nix >/dev/null 2>&1; then
    export TODO_MD_IN_DEVSHELL=1
    exec nix develop "$ROOT" -c bash "$0" "$@"
  fi
  echo "error: Java is required to stop the Gradle daemon; run inside 'nix develop'." >&2
  exit 127
fi

if [ -x "$ROOT/gradlew" ]; then
  echo "==> Stopping Gradle daemons"
  (cd "$ROOT" && ./gradlew --stop --console=plain) || true
fi

# Gradle's --stop does not stop the separate Kotlin compile daemon.
if command -v pkill >/dev/null 2>&1; then
  echo "==> Stopping Kotlin compile daemons"
  pkill -f 'org.jetbrains.kotlin.daemon.KotlinCompileDaemon' 2>/dev/null || true
  # Also catch any other Gradle daemon version still holding on.
  pkill -f 'org.gradle.launcher.daemon.bootstrap.GradleDaemon' 2>/dev/null || true
fi

# Give processes a moment to exit, then report anything still remaining.
for _ in 1 2 3 4 5; do
  if ! pgrep -f 'GradleDaemon|KotlinCompileDaemon' >/dev/null 2>&1; then
    break
  fi
  sleep 0.2
done

if pgrep -f 'GradleDaemon|KotlinCompileDaemon' >/dev/null 2>&1; then
  echo "Still running:"
  pgrep -af 'GradleDaemon|KotlinCompileDaemon' || true
  exit 1
fi
echo "==> Development daemons stopped"
