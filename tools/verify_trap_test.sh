#!/usr/bin/env bash
# The ERR/EXIT trap block of tools/verify.sh (PRO-443): the block is taken out of verify.sh with sed
# and run under set -euo pipefail, with a stub step that passes or fails. Prints nothing on a pass.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BLOCK="$(sed -n '/^FAIL_NOTED=0/,/^trap .rc=/p' "$ROOT/tools/verify.sh")"
[[ -n "$BLOCK" ]] || { echo "FAIL: trap block not found in tools/verify.sh"; exit 1; }
fails=0

# Runs the block, then the stub step, then a final echo; sets OUT and RC.
run_stub() {
    local script="set -euo pipefail"$'\n'"$BLOCK"$'\n'"$1"$'\n'"echo all-done"
    OUT="$(bash -c "$script" 2>&1)"
    RC=$?
}

expect() { # name, grep -E pattern that OUT must match
    if ! grep -Eq -- "$2" <<< "$OUT"; then
        echo "FAIL: $1: expected /$2/ in output: $OUT"
        fails=$((fails + 1))
    fi
}

run_stub 'false'
if (( RC == 0 )); then echo "FAIL: failing step: exit status 0"; fails=$((fails + 1)); fi
expect "set -e failure names the line and command" '^==> FAILED \(line [0-9]+: false\)$'
if [[ "$(grep -c '==> FAILED' <<< "$OUT")" != "1" ]]; then
    echo "FAIL: failing step: message printed more than once: $OUT"; fails=$((fails + 1))
fi

run_stub 'echo x | grep -q nomatch'
if (( RC == 0 )); then echo "FAIL: no-match grep: exit status 0"; fails=$((fails + 1)); fi
expect "no-match grep in a pipeline is named" '^==> FAILED \(line [0-9]+: '

run_stub 'exit 3'
if (( RC != 3 )); then echo "FAIL: explicit exit: status $RC, expected 3"; fails=$((fails + 1)); fi
expect "explicit exit is named with its status" '^==> FAILED \(exit 3\)$'

run_stub ':'
if [[ "$OUT" != "all-done" || $RC -ne 0 ]]; then
    echo "FAIL: passing run printed extra output or failed: rc=$RC out=$OUT"; fails=$((fails + 1))
fi

if (( fails > 0 )); then exit 1; fi
