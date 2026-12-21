#!/usr/bin/env bash
# Build the debug APK, install it on a connected Android device via adb, and launch
# todo.md's MainActivity. Run inside `nix develop` (or have Nix available: the script
# re-executes itself in the flake devShell when adb/java are missing).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APPLICATION_ID="com.renderinguser.todomd"
MAIN_ACTIVITY="com.renderinguser.todomd/.MainActivity"
APK="$ROOT/app/build/outputs/apk/debug/app-universal-debug.apk"
if [ ! -f "$APK" ]; then
  APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"
fi

usage() {
  cat <<'EOF'
Usage: scripts/dev-deploy.sh [options]

Build the todo.md debug APK, install it on a connected device with adb, and launch it.

Options:
  -s, --serial <SERIAL>   Use this adb device serial (default: $ANDROID_SERIAL, or the
                          only connected device)
      --no-build          Skip ./gradlew :app:assembleDebug and reuse the existing APK
      --no-launch         Install only; do not start MainActivity
  -h, --help              Show this help

Device tips:
  * Enable Developer options → USB debugging and authorize this computer.
  * Wireless debugging: run `adb connect <phone-ip>:<port>` first, then re-run.
  * Multiple devices: pass -s <serial> or export ANDROID_SERIAL=<serial>.
EOF
}

SERIAL="${ANDROID_SERIAL:-}"
BUILD=1
LAUNCH=1
while [ $# -gt 0 ]; do
  case "$1" in
    -s|--serial)
      [ $# -ge 2 ] || { echo "error: $1 needs a serial" >&2; exit 2; }
      SERIAL="$2"
      shift 2
      ;;
    --no-build) BUILD=0; shift ;;
    --no-launch) LAUNCH=0; shift ;;
    -h|--help) usage; exit 0 ;;
    *) echo "error: unknown option '$1' (try --help)" >&2; exit 2 ;;
  esac
done

# Re-exec inside the pinned Nix devShell if the toolchain/adb are not on PATH.
if ! command -v adb >/dev/null 2>&1 || ! command -v java >/dev/null 2>&1; then
  if [ "${TODO_MD_IN_DEVSHELL:-0}" != "1" ] && command -v nix >/dev/null 2>&1; then
    export TODO_MD_IN_DEVSHELL=1
    exec nix develop "$ROOT" -c bash "$0" "$@"
  fi
  echo "error: adb and the Java/Android toolchain are required; run inside 'nix develop'." >&2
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

if [ "$BUILD" -eq 1 ]; then
  echo "==> Building debug APK"
  (cd "$ROOT" && ./gradlew :app:assembleDebug --console=plain)
else
  echo "==> Skipping build (--no-build)"
fi

if [ ! -f "$APK" ]; then
  echo "error: $APK not found. Build it first with ./gradlew :app:assembleDebug." >&2
  exit 1
fi

echo "==> Installing $(basename "$APK") on $SERIAL"
if ! install_output="$(adb -s "$SERIAL" install -r "$APK" 2>&1)"; then
  echo "$install_output" >&2
  echo "Install failed. If the signing key changed, uninstall $APPLICATION_ID manually and retry." >&2
  exit 1
fi
echo "$install_output"
case "$install_output" in
  *Success*) ;;
  *)
    echo "error: adb install did not report Success." >&2
    exit 1
    ;;
esac

if [ "$LAUNCH" -eq 1 ]; then
  echo "==> Launching $MAIN_ACTIVITY"
  adb -s "$SERIAL" shell am start -W -n "$MAIN_ACTIVITY"
  echo "==> Deployed to $SERIAL"
  echo "    Smoke-check with: scripts/device-smoke.sh -s $SERIAL --no-deploy --no-build"
else
  echo "==> Installed on $SERIAL (not launched)"
fi
