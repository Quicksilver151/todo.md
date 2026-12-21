#!/usr/bin/env bash
# README demo media helper: backup/restore app prefs, push demo fixtures, open fixtures,
# take cropped screenshots, record/crop/convert low-fps 720px GIFs.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PKG="com.renderinguser.todomd"
ACTIVITY="$PKG/.MainActivity"
PREFS="shared_prefs/$PKG.prefs.xml"
DEMO_DIR="/sdcard/Download/todo-md-demo"
BACKUP_DIR="$ROOT/build/demo-media-backup"
OUT_DIR="$ROOT/art/readme"
SERIAL="${ANDROID_SERIAL:-}"

usage() {
  cat <<'USAGE'
Usage: scripts/demo-capture.sh [options] <command> [args]

README media helper for todo.md.

Commands:
  backup                 Save current app prefs to build/demo-media-backup/prefs.xml
  restore                Force-stop app and restore saved prefs
  defaults               Set clean capture look (Mocha, lavender, roundness 0, Todo view)
  push                   Push art/demo/*.md fixtures to /sdcard/Download/todo-md-demo/
  open <fixture.md>      Open a pushed demo fixture via ACTION_VIEW (file URI)
  shot <name>            Capture and crop app content area to art/readme/<name>.png
  record-start <name> [seconds]  Start 720x1600 screen recording (default 8s)
  record-finish <name>   Pull recording, crop app area, convert to <5MB low-fps GIF
  gif <input.mp4> <name> Convert an existing MP4 to cropped low-fps GIF
                         (env: GIF_FPS default 8, GIF_START/GIF_DURATION seconds,
                          GIF_CROP default app-content 720:1518:0:53)

Options:
  -s, --serial <SERIAL>  adb device serial (default: $ANDROID_SERIAL or only device)
  -h, --help             Show this help
USAGE
}

while [ $# -gt 0 ]; do
  case "$1" in
    -s|--serial) [ $# -ge 2 ] || { echo "error: $1 needs serial" >&2; exit 2; }; SERIAL="$2"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) break ;;
  esac
done
CMD="${1:-}"; shift || true
[ -n "$CMD" ] || { usage >&2; exit 2; }

if ! command -v adb >/dev/null 2>&1; then
  if [ "${TODO_MD_IN_DEVSHELL:-0}" != "1" ] && command -v nix >/dev/null 2>&1; then
    export TODO_MD_IN_DEVSHELL=1
    exec nix develop "$ROOT" -c bash "$0" ${SERIAL:+-s "$SERIAL"} "$CMD" "$@"
  fi
  echo "error: adb required; run inside 'nix develop'." >&2
  exit 127
fi
if [ -z "$SERIAL" ]; then
  mapfile -t devices < <(adb devices | awk 'NR > 1 && $2 == "device" { print $1 }')
  [ "${#devices[@]}" -eq 1 ] || { echo "error: choose device with -s SERIAL" >&2; adb devices -l >&2; exit 2; }
  SERIAL="${devices[0]}"
fi
A=(adb -s "$SERIAL")
mkdir -p "$OUT_DIR" "$BACKUP_DIR"

prefs_read() { "${A[@]}" shell "run-as $PKG cat $PREFS"; }
prefs_write() {
  "${A[@]}" shell "am force-stop $PKG; run-as $PKG sh -c 'cat > $PREFS'" < "$1"
}

case "$CMD" in
  backup)
    prefs_read > "$BACKUP_DIR/prefs.xml"
    echo "backed up app prefs to $BACKUP_DIR/prefs.xml"
    ;;
  restore)
    [ -f "$BACKUP_DIR/prefs.xml" ] || { echo "error: no backup at $BACKUP_DIR/prefs.xml" >&2; exit 1; }
    prefs_write "$BACKUP_DIR/prefs.xml"
    echo "restored app prefs and force-stopped $PKG"
    ;;
  defaults)
    tmp="$(mktemp)"
    prefs_read > "$tmp"
    python3 - "$tmp" <<'PY'
import sys, re
p=sys.argv[1]; s=open(p, encoding='utf-8').read()
def set_str(xml, key, val):
    pat = re.compile(r'(<string name="%s">).*?(</string>)' % re.escape(key), re.S)
    if pat.search(xml): return pat.sub(lambda m: m.group(1)+val+m.group(2), xml, count=1)
    return xml.replace('</map>', '    <string name="%s">%s</string>\n</map>' % (key, val))
def set_int(xml, key, val):
    pat = re.compile(r'(<int name="%s" value=").*?(" ?/>)' % re.escape(key))
    if pat.search(xml): return pat.sub(lambda m: m.group(1)+str(val)+m.group(2), xml, count=1)
    return xml.replace('</map>', '    <int name="%s" value="%d" />\n</map>' % (key, val))
def set_bool(xml, key, val):
    pat = re.compile(r'(<boolean name="%s" value=").*?(" ?/>)' % re.escape(key))
    if pat.search(xml): return pat.sub(lambda m: m.group(1)+val+m.group(2), xml, count=1)
    return xml.replace('</map>', '    <boolean name="%s" value="%s" />\n</map>' % (key, val))
s=set_str(s,'theme_id','catppuccin-mocha')
s=re.sub(r'\s*<string name="accent_role">.*?</string>', '', s, flags=re.S)
s=set_int(s,'corner_radius_dp',8)
s=set_int(s,'prefs_schema',2)
s=set_str(s,'content_mode','todo')
s=set_bool(s,'edit_mode','false')
s=re.sub(r'\s*<string name="view_mode">.*?</string>', '', s, flags=re.S)
# Keep capture recents demo-only (restored from backup afterwards).
s=re.sub(r'\s*<string name="recent_files">.*?</string>', '', s, flags=re.S)
open(p,'w',encoding='utf-8').write(s)
PY
    prefs_write "$tmp"
    rm -f "$tmp"
    echo "set clean capture defaults (Mocha/lavender/roundness 8/Todo view)"
    ;;
  push)
    "${A[@]}" shell "mkdir -p $DEMO_DIR"
    for f in "$ROOT"/art/demo/*.md; do
      "${A[@]}" push "$f" "$DEMO_DIR/$(basename "$f")" >/dev/null
    done
    echo "pushed demo fixtures to $DEMO_DIR"
    ;;
  open)
    name="${1:-}"; [ -n "$name" ] || { echo "error: fixture name required" >&2; exit 2; }
    "${A[@]}" shell "am start -W -n $ACTIVITY -a android.intent.action.VIEW -d 'file://$DEMO_DIR/$name' -t text/markdown" >/dev/null
    sleep 1
    echo "opened $name"
    ;;
  shot)
    name="${1:-}"; [ -n "$name" ] || { echo "error: name required" >&2; exit 2; }
    tmp="$OUT_DIR/.tmp-$name.png"
    "${A[@]}" exec-out screencap -p > "$tmp"
    convert "$tmp" -crop 1080x2278+0+80 +repage "$OUT_DIR/$name.png"
    rm -f "$tmp"
    echo "wrote $OUT_DIR/$name.png"
    ;;
  record-start)
    name="${1:-}"; secs="${2:-8}"
    [ -n "$name" ] || { echo "error: name required" >&2; exit 2; }
    "${A[@]}" shell "rm -f /sdcard/$name.mp4; screenrecord --size 720x1600 --bit-rate 3000000 --time-limit $secs /sdcard/$name.mp4" >/dev/null 2>&1 &
    echo $! > "$BACKUP_DIR/record.pid"
    echo "$name" > "$BACKUP_DIR/record.name"
    echo "recording $name for ${secs}s..."
    ;;
  record-finish)
    name="${1:-}"; [ -n "$name" ] || name="$(cat "$BACKUP_DIR/record.name" 2>/dev/null || true)"
    [ -n "$name" ] || { echo "error: name required" >&2; exit 2; }
    pidfile="$BACKUP_DIR/record.pid"
    if [ -f "$pidfile" ]; then
      pid="$(cat "$pidfile")"
      for _ in $(seq 1 150); do
        kill -0 "$pid" 2>/dev/null || break
        sleep 0.2
      done
      rm -f "$pidfile"
    fi
    sleep 0.5
    mp4="$BACKUP_DIR/$name.mp4"
    "${A[@]}" pull "/sdcard/$name.mp4" "$mp4" >/dev/null
    "${A[@]}" shell "rm -f /sdcard/$name.mp4"
    "$0" ${SERIAL:+-s "$SERIAL"} gif "$mp4" "$name"
    ;;
  gif)
    in="${1:-}"; name="${2:-}"
    [ -n "$in" ] && [ -n "$name" ] || { echo "error: gif <input.mp4> <name>" >&2; exit 2; }
    out="$OUT_DIR/$name.gif"
    fps="${GIF_FPS:-8}"
    crop="${GIF_CROP:-720:1518:0:53}"
    seek=()
    limit=()
    [ -n "${GIF_START:-}" ] && seek+=(-ss "$GIF_START")
    [ -n "${GIF_DURATION:-}" ] && limit+=(-t "$GIF_DURATION")
    # Crop status/nav from 720x1600 recording, low fps, palette optimized.
    ffmpeg -y -hide_banner -loglevel error "${seek[@]}" -i "$in" "${limit[@]}" \
      -vf "crop=$crop,fps=$fps,scale=720:-1:flags=lanczos,split[s0][s1];[s0]palettegen=stats_mode=diff[p];[s1][p]paletteuse=dither=none:diff_mode=rectangle" \
      -loop 0 "$out"
    size=$(stat -c%s "$out")
    if [ "$size" -gt 5000000 ]; then
      echo "error: GIF $out is $size bytes (>5MB); shorten/reduce fps." >&2
      exit 1
    fi
    echo "wrote $out (${size} bytes)"
    ;;
  *) echo "error: unknown command '$CMD' (try --help)" >&2; exit 2 ;;
esac
