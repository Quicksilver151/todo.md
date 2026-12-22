#!/usr/bin/env bash
# Run the conky-widget parser/edit checks through Conky's embedded Lua.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
out="$(mktemp)"
trap 'rm -f "$out"' EXIT
if [ -z "${DISPLAY:-}" ]; then
  echo "run-tests.sh: DISPLAY is not set (Conky needs an X display connection)" >&2
  exit 2
fi
set +e
TODO_WIDGET_TEST_OUT="$out" timeout 15 conky -c "$here/test.conf" >/dev/null 2>&1
rc=$?
set -e
cat "$out"
if [ "$rc" -ne 0 ] && [ ! -s "$out" ]; then
  echo "run-tests.sh: conky exited with $rc" >&2
fi
exit "$rc"
