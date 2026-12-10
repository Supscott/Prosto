#!/usr/bin/env bash
# tools/gradle_lock.sh runs the build under `caffeinate -i` when caffeinate exists (PRO-443), and the
# exit status and timeout still come through. A stub caffeinate on PATH records its arguments and
# runs the rest of them. GRADLE_LOCK=0 keeps this test off the repo-wide Gradle lock.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LOCK="$ROOT/tools/gradle_lock.sh"
STUB="$(mktemp -d)"
trap 'rm -rf "$STUB"' EXIT
mkdir "$STUB/bin"
cat > "$STUB/bin/caffeinate" <<'EOF'
#!/usr/bin/env bash
echo "$*" >> "$CAFF_LOG"
shift
exec "$@"
EOF
chmod +x "$STUB/bin/caffeinate"
export CAFF_LOG="$STUB/log"
fails=0

PATH="$STUB/bin:$PATH" GRADLE_LOCK=0 bash "$LOCK" bash -c 'exit 3'
rc=$?
if (( rc != 3 )); then echo "FAIL: exit status through caffeinate: $rc, expected 3"; fails=$((fails + 1)); fi
if ! grep -q -- '^-i bash -c exit 3$' "$CAFF_LOG" 2>/dev/null; then
    echo "FAIL: build not run under caffeinate -i: $(cat "$CAFF_LOG" 2>/dev/null)"; fails=$((fails + 1))
fi

rm -f "$CAFF_LOG"
PATH="$STUB/bin:$PATH" GRADLE_LOCK=0 GRADLE_TIMEOUT=2 bash "$LOCK" sleep 30
rc=$?
if (( rc != 124 )); then echo "FAIL: timeout through caffeinate: $rc, expected 124"; fails=$((fails + 1)); fi
if ! grep -q -- '^-i timeout 2 sleep 30$' "$CAFF_LOG" 2>/dev/null; then
    echo "FAIL: timeout run not under caffeinate -i: $(cat "$CAFF_LOG" 2>/dev/null)"; fails=$((fails + 1))
fi

if (( fails > 0 )); then exit 1; fi
