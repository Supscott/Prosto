#!/usr/bin/env bash
# Checks a landing worktree the way its README asks: typecheck, unit tests, production build, then
# the Playwright smoke test against that build on a free local port. Prints one line per step and,
# for a failed step, the last 30 lines of its output.
#
#   tools/landing_check.sh <landing dir> [-- '<command>']
#
# The optional command runs after the smoke test, with $URL set to the running build (no trailing
# slash), for a ticket's own site checks: tools/landing_check.sh "$wt" -- 'curl -sI "$URL/discord"'
# Its output is printed whole. Exits non-zero when any step fails.
set -uo pipefail

dir="${1:-}"
[[ -n "$dir" && -f "$dir/package.json" ]] || { echo "usage: tools/landing_check.sh <landing dir> [-- '<command>']" >&2; exit 2; }
shift
extra=""
if [[ "${1:-}" == "--" ]]; then
    shift
    extra="$*"
fi

status=0
step() {
    local name="$1" out rc=0
    shift
    out=$("$@" 2>&1) || rc=$?
    if (( rc == 0 )); then
        echo "==> $name: ok"
    else
        echo "==> $name: FAILED (exit $rc)"
        printf '%s\n' "$out" | tail -30
        status=1
    fi
    return "$rc"
}

step typecheck npm --prefix "$dir" run -s typecheck
step tests npm --prefix "$dir" test --silent
step build npm --prefix "$dir" run -s build || exit 1

port="$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])')"
url="http://127.0.0.1:$port"
log="$(mktemp)"
(cd "$dir" && exec npx next start -H 127.0.0.1 -p "$port") >"$log" 2>&1 &
server=$!
trap 'kill "$server" 2>/dev/null; wait "$server" 2>/dev/null; rm -f "$log"' EXIT
for _ in $(seq 1 60); do
    curl -s -o /dev/null "$url/" && break
    sleep 0.5
done
if ! curl -s -o /dev/null "$url/"; then
    echo "==> server: FAILED to answer on $url"
    tail -30 "$log"
    exit 1
fi

step smoke env SMOKE_URL="$url/" npm --prefix "$dir" run -s smoke
if [[ -n "$extra" ]]; then
    echo "==> site check: $extra"
    URL="$url" bash -c "$extra" || { echo "==> site check: FAILED (exit $?)"; status=1; }
fi
exit "$status"
