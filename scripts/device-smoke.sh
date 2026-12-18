#!/usr/bin/env bash
# adb-driven smoke test for todo.md on a real device:
#   deploy (optional) -> clear logcat -> launch MainActivity -> check it is resumed ->
#   check for a fatal crash in logcat -> save screenshot + logs under build/device-qa/.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APPLICATION_ID="com.renderinguser.todomd"
MAIN_ACTIVITY="com.renderinguser.todomd/.MainActivity"

usage() {
  cat <<'EOF'
Usage: scripts/device-smoke.sh [options]

Deploy and smoke-test the todo.md debug build on a connected Android device via adb.
Exits 0 only when MainActivity is the resumed activity and no fatal crash is logged.

Options:
  -s, --serial <SERIAL>   Use this adb device serial (default: $ANDROID_SERIAL, or the
                          only connected device)
      --no-build          Reuse the existing debug APK (skips Gradle)
      --no-deploy         Do not build/install; only launch + check the installed app
      --no-launch         Install without launching; inspect the current device state
  -h, --help              Show this help

Artifacts are written to build/device-qa/<timestamp>/ (screenshot, logcat, activity dump,
launch output). Environment: SMOKE_WAIT_SECONDS (default 2) controls the settle delay.
EOF
}

SERIAL="${ANDROID_SERIAL:-}"
DO_DEPLOY=1
DO_BUILD=1
DO_LAUNCH=1
while [ $# -gt 0 ]; do
  case "$1" in
    -s|--serial)
      [ $# -ge 2 ] || { echo "error: $1 needs a serial" >&2; exit 2; }
      SERIAL="$2"
      shift 2
      ;;
    --no-build) DO_BUILD=0; shift ;;
    --no-deploy) DO_DEPLOY=0; shift ;;
    --no-launch) DO_LAUNCH=0; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "error: unknown option '$1' (try --help)" >&2; exit 2 ;;
  esac
done

# Re-exec inside the pinned Nix devShell if adb/java are not on PATH.
if ! command -v adb >/dev/null 2>&1 || { [ "$DO_DEPLOY" -eq 1 ] && [ "$DO_BUILD" -eq 1 ] && ! command -v java >/dev/null 2>&1; }; then
  if [ "${TODO_MD_IN_DEVSHELL:-0}" != "1" ] && command -v nix >/dev/null 2>&1; then
    export TODO_MD_IN_DEVSHELL=1
    exec nix develop "$ROOT" -c bash "$0" "$@"
  fi
  echo "error: adb (and the Java/Android toolchain when deploying) is required; run inside 'nix develop'." >&2
  exit 127
fi

# Pick the device: explicit serial, ANDROID_SERIAL, or the only connected device.
if [ -z "$SERIAL" ]; then
  mapfile -t devices < <(adb devices | awk 'NR > 1 && NF >= 1 && $2 == "device" { print $1 }')
  if [ "${#devices[@]}" -eq 0 ]; then
    echo "error: no authorized Android device found." >&2
    adb devices -l >&2 || true
    echo "Connect a phone with USB debugging enabled and authorize this computer," >&2
    echo "or run 'adb connect <phone-ip>:<port>' for wireless debugging, then retry." >&2
    exit 2
  fi
  if [ "${#devices[@]}" -gt 1 ]; then
    echo "error: multiple devices connected; choose one with -s <serial> or ANDROID_SERIAL." >&2
    adb devices -l >&2
    exit 2
  fi
  SERIAL="${devices[0]}"
fi

state="$(adb -s "$SERIAL" get-state 2>/dev/null || true)"
if [ "$state" != "device" ]; then
  echo "error: device '$SERIAL' is not ready (state: ${state:-unknown})." >&2
  adb devices -l >&2 || true
  exit 2
fi

STAMP="$(date +%Y%m%d-%H%M%S)"
OUT="$ROOT/build/device-qa/$STAMP"
mkdir -p "$OUT"

echo "==> Device: $SERIAL"
echo "==> Artifacts: $OUT"

# 1. Build + install (without launching yet, so logcat can be cleared first).
if [ "$DO_DEPLOY" -eq 1 ]; then
  deploy_args=(-s "$SERIAL" --no-launch)
  if [ "$DO_BUILD" -eq 0 ]; then deploy_args+=(--no-build); fi
  "$ROOT/scripts/dev-deploy.sh" "${deploy_args[@]}"
else
  echo "==> Skipping deploy (--no-deploy)"
fi

# 2. Launch unless told not to. Clear logs first so only this launch is inspected.
if [ "$DO_LAUNCH" -eq 1 ]; then
  adb -s "$SERIAL" logcat -c 2>/dev/null || true
  echo "==> Launching $MAIN_ACTIVITY"
  if ! adb -s "$SERIAL" shell am start -W -n "$MAIN_ACTIVITY" > "$OUT/launch.txt" 2>&1; then
    cat "$OUT/launch.txt" >&2
    echo "FAIL: could not launch $MAIN_ACTIVITY" >&2
    exit 1
  fi
  cat "$OUT/launch.txt"
  sleep "${SMOKE_WAIT_SECONDS:-2}"
else
  echo "==> Skipping launch (--no-launch); inspecting current device state"
fi

failures=0
fail() {
  echo "FAIL: $*" >&2
  failures=$((failures + 1))
}

# 4. MainActivity must be the resumed activity.
adb -s "$SERIAL" shell dumpsys activity activities > "$OUT/activity.txt" 2>&1 || true
if grep -E 'ResumedActivity' "$OUT/activity.txt" | grep -Eq 'com\.renderinguser\.todomd/(\.MainActivity|com\.renderinguser\.todomd\.MainActivity)'; then
  echo "PASS: MainActivity is resumed"
else
  fail "com.renderinguser.todomd/.MainActivity is not the resumed activity (see activity.txt)"
fi

# 5. No fatal crash / our process dying in the fresh logcat window.
adb -s "$SERIAL" logcat -d -v threadtime > "$OUT/logcat.txt" 2>&1 || true
if grep -nE 'FATAL EXCEPTION|AndroidRuntime: Process: com\.renderinguser\.todomd' "$OUT/logcat.txt" >/dev/null 2>&1; then
  fail "fatal crash found in logcat (see logcat.txt)"
else
  echo "PASS: no fatal crash in logcat"
fi
if adb -s "$SERIAL" shell pidof "$APPLICATION_ID" > "$OUT/pid.txt" 2>/dev/null && [ -s "$OUT/pid.txt" ]; then
  echo "PASS: process running (pid $(tr -d '[:space:]' < "$OUT/pid.txt"))"
else
  fail "com.renderinguser.todomd process is not running (see pid.txt)"
fi

# 6. Screenshot for visual inspection.
if adb -s "$SERIAL" exec-out screencap -p > "$OUT/screen.png" 2>/dev/null && [ -s "$OUT/screen.png" ]; then
  echo "PASS: screenshot saved ($OUT/screen.png)"
else
  fail "could not capture screenshot"
fi

if [ "$failures" -ne 0 ]; then
  echo "SMOKE FAILED ($failures check(s)); artifacts: $OUT" >&2
  exit 1
fi
echo "SMOKE PASSED; artifacts: $OUT"
