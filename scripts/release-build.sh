#!/usr/bin/env bash
# Build signed release APKs (universal + per-ABI), verify them, and write SHA-256 checksums
# into dist/. Loads signing env vars from ~/.config/todo-md/release.env unless already set.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VERSION="$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' "$ROOT/app/build.gradle.kts" | head -1)"
VERSION="${VERSION:-0.1.0}"
TAG="v$VERSION"
DIST="$ROOT/dist"

usage() {
  cat <<'USAGE'
Usage: scripts/release-build.sh [-h|--help]

Build signed release APKs for todo.md and verify them:
  - loads signing vars from ~/.config/todo-md/release.env (or existing env)
  - runs ./gradlew test assembleRelease
  - copies universal + armeabi-v7a/arm64-v8a/x86/x86_64 APKs into dist/ as
    todo.md-v<version>-android-<abi>.apk and todo.md-v<version>-universal.apk
  - checks signatures, size budget and permissions, writes SHA256SUMS.txt
USAGE
}
while [ $# -gt 0 ]; do
  case "$1" in
    -h|--help) usage; exit 0 ;;
    *) echo "error: unknown option '$1' (try --help)" >&2; exit 2 ;;
  esac
done

ENV_FILE="$HOME/.config/todo-md/release.env"
if [ -f "$ENV_FILE" ]; then
  # shellcheck disable=SC1090
  source "$ENV_FILE"
fi
if [ -z "${TODO_MD_KEYSTORE_PATH:-}" ] || [ -z "${TODO_MD_KEYSTORE_PASSWORD:-}" ] || \
   [ -z "${TODO_MD_KEY_ALIAS:-}" ] || [ -z "${TODO_MD_KEY_PASSWORD:-}" ]; then
  echo "error: release signing env vars missing; create $ENV_FILE (see PLAN.md §14)." >&2
  exit 2
fi
if [ ! -f "$TODO_MD_KEYSTORE_PATH" ]; then
  echo "error: keystore not found at $TODO_MD_KEYSTORE_PATH" >&2
  exit 2
fi
if ! command -v java >/dev/null 2>&1; then
  if [ "${TODO_MD_IN_DEVSHELL:-0}" != "1" ] && command -v nix >/dev/null 2>&1; then
    export TODO_MD_IN_DEVSHELL=1
    exec nix develop "$ROOT" -c bash "$0" "$@"
  fi
  echo "error: Java/Android toolchain required; run inside 'nix develop'." >&2
  exit 127
fi

echo "==> Building signed release $TAG"
(cd "$ROOT" && ./gradlew test assembleRelease --console=plain)

OUT="$ROOT/app/build/outputs/apk/release"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
APKSIGNER="$(find -L "${SDK:-/nonexistent}" -path '*/build-tools/*/apksigner' -type f 2>/dev/null | sort -V | tail -1 || true)"
AAPT2="$(find -L "${SDK:-/nonexistent}" -path '*/build-tools/*/aapt2' -type f 2>/dev/null | sort -V | tail -1 || true)"
if [ -z "$APKSIGNER" ]; then APKSIGNER="$(command -v apksigner || true)"; fi
if [ -z "$AAPT2" ]; then AAPT2="$(command -v aapt2 || true)"; fi
if [ -z "$APKSIGNER" ]; then echo "error: apksigner not found (set ANDROID_HOME)." >&2; exit 1; fi

rm -rf "$DIST"
mkdir -p "$DIST"

find_apk() {
  local label="$1"
  local f
  f="$(find "$OUT" -maxdepth 1 -type f -name "*${label}*release*.apk" | head -1 || true)"
  if [ -n "$f" ]; then printf '%s\n' "$f"; return 0; fi
  echo "error: no release APK matching '*${label}*release*.apk' in $OUT" >&2
  ls -l "$OUT" >&2 || true
  return 1
}

declare -a VARIANTS=("universal" "armeabi-v7a" "arm64-v8a" "x86" "x86_64")
for variant in "${VARIANTS[@]}"; do
  src="$(find_apk "$variant")"
  if [ "$variant" = "universal" ]; then
    name="todo.md-$TAG-universal.apk"
  else
    name="todo.md-$TAG-android-$variant.apk"
  fi
  dest="$DIST/$name"
  cp "$src" "$dest"
  echo "==> Verifying $(basename "$dest")"
  "$APKSIGNER" verify --verbose "$dest" >/dev/null
  size=$(stat -c%s "$dest")
  if [ "$size" -gt 512000 ]; then
    echo "error: $(basename "$dest") is $size bytes (> 500 KB budget)" >&2
    exit 1
  fi
  if [ -n "$AAPT2" ]; then
    perms="$("$AAPT2" dump permissions "$dest" 2>/dev/null | tr '\n' ' ' || true)"
    echo "    size=${size}B permissions=${perms}"
  else
    echo "    size=${size}B"
  fi
done

echo "==> Certificate"
"$APKSIGNER" verify --print-certs "$DIST/todo.md-$TAG-universal.apk" | grep -E 'SHA-256|Signer #' | head -6

(cd "$DIST" && sha256sum todo.md-"$TAG"-*.apk > "todo.md-$TAG-SHA256SUMS.txt")
echo "==> Artifacts in $DIST"
ls -l "$DIST"
