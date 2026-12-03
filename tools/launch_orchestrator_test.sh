#!/usr/bin/env bash
# Tests tools/launch_orchestrator.sh in --dry-run mode: no window opens, no session starts.
# Run: tools/launch_orchestrator_test.sh. Prints one line per check; exits 1 if any check fails.
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
script="$HERE/launch_orchestrator.sh"
fails=0

pass() { echo "PASS $1"; }
fail() { echo "FAIL $1: $2"; fails=$((fails + 1)); }

out="$(CLAUDE_CODE_CHILD_SESSION=1 CLAUDE_EFFORT=high "$script" --dry-run PRO-1 PRO-22 2>&1)"
rc=$?
[[ $rc -eq 0 ]] && pass "dry run exits 0" || fail "dry run exits 0" "rc=$rc: $out"
[[ "$out" == *"-u CLAUDE_CODE_CHILD_SESSION"* ]] && pass "unsets the child-session marker" \
    || fail "unsets the child-session marker" "$out"
[[ "$out" == *"-u CLAUDE_EFFORT"* ]] && pass "unsets the inherited effort" || fail "unsets the inherited effort" "$out"
[[ "$out" == *"CLAUDE_CODE_FORCE_SESSION_PERSISTENCE=1"* ]] && pass "forces transcript saving" \
    || fail "forces transcript saving" "$out"
[[ "$out" == *"--model claude-sonnet-5-5 --effort high"* ]] && pass "Sonnet at high effort" \
    || fail "Sonnet at high effort" "$out"
landing="$(cd "$HERE/../.." && pwd)/prosto-landing"
if [[ -d "$landing" ]]; then
    [[ "$out" == *"--add-dir $landing"* ]] && pass "adds the landing repo" || fail "adds the landing repo" "$out"
fi
[[ "$out" == *' -- /orchestrate\ PRO-1\ PRO-22'* ]] && pass "passes the tickets to /orchestrate" \
    || fail "passes the tickets to /orchestrate" "$out"

out="$("$script" --dry-run --architect browser-e6 PRO-3 2>&1)"
[[ "$out" == *'/orchestrate\ PRO-3\ --architect\ browser-e6'* ]] && pass "passes the architect's session" \
    || fail "passes the architect's session" "$out"
"$script" --dry-run --architect 'x; rm' PRO-3 >/dev/null 2>&1
[[ $? -eq 2 ]] && pass "rejects a malformed session name" || fail "rejects a malformed session name" "accepted"
"$script" --dry-run >/dev/null 2>&1
[[ $? -eq 2 ]] && pass "no tickets: usage error" || fail "no tickets: usage error" "rc=$?"
"$script" --dry-run PRO-1 'PRO-2; rm -rf x' >/dev/null 2>&1
[[ $? -eq 2 ]] && pass "rejects a malformed id" || fail "rejects a malformed id" "accepted"

exit $((fails > 0))
