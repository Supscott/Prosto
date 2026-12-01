#!/usr/bin/env bash
# Tests the name parsing of tools/preview.sh --dry-run: no Gradle, no device.
# Run: tools/preview_args_test.sh. Prints one line per check; exits 1 if any check fails.
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PREVIEW="$HERE/preview.sh"
fails=0

# check <name> <expected-lines> <args...>: compares the --dry-run output with the expected text.
check() {
    local name="$1" want="$2" got rc
    shift 2
    got="$(bash "$PREVIEW" --dry-run "$@" 2>&1)"
    rc=$?
    if [[ "$got" == "$want" && $rc -eq 0 ]]; then
        echo "PASS $name"
    else
        echo "FAIL $name: wanted [$(echo "$want" | tr '\n' ' ')], got [$(echo "$got" | tr '\n' ' ')] (rc=$rc)"
        fails=$((fails + 1))
    fi
}

check "separate names, trailing \$ on one" $'*A*\n*B\n*C*' 'A|B$' C
check "no argument means the default" '*BottomBarPreviewTest*'
check "empty parts are dropped" $'*A*\n*B*' 'A||B'
check "trailing pipe is dropped" '*A*' 'A|'
check "leading pipe is dropped" '*A*' '|A'
check "separate arguments" $'*A*\n*B*\n*C*' A B C
check "method name with trailing \$" '*FooTest.bar' 'FooTest.bar$'
check "split and separate mixed" $'*A*\n*B*\n*C' 'A|B' 'C$'

if [[ $fails -eq 0 ]]; then
    echo "==> preview_args: all checks passed"
else
    echo "==> preview_args: $fails check(s) failed"
    exit 1
fi
