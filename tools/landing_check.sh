#!/usr/bin/env bash
# Checks a landing worktree the way its README asks: typecheck, unit tests, production build, then
# the Playwright smoke test against that build on a free local port. Prints one line per step and,
# for a failed step, the last 30 lines of its output.
#
#   tools/landing_check.sh <landing dir> [-- '<command>']
#   tools/landing_check.sh --prod <site url> <landing dir> [-- '<command>']
#       the live site instead of a local build: only the smoke test and the command (/push-release).
#       The smoke test is taken from origin/main (what is deployed), not from the working tree, which
#       may already test the user's undeployed work.
#
# The optional command runs after the smoke test, with $URL set to the running build (no trailing
# slash), for a ticket's own site checks. Its exit code is the check, so it must fail on a wrong
# answer, not just print it:
#   tools/landing_check.sh "$wt" -- 'test "$(curl -s -o /dev/null -w "%{http_code} %{redirect_url}" "$URL/discord")" = "302 https://discord.gg/qCvAhKrBhA"'
# Its output is printed whole. Exits non-zero when any step fails.
set -uo pipefail

prod=""
if [[ "${1:-}" == "--prod" ]]; then
    prod="${2:-}"
    [[ "$prod" =~ ^https?:// ]] || { echo "--prod needs the site's URL, like https://prostobrowser.com" >&2; exit 2; }
    prod="${prod%/}"
    shift 2
fi
dir="${1:-}"
[[ -n "$dir" && -f "$dir/package.json" ]] || { echo "usage: tools/landing_check.sh [--prod <url>] <landing dir> [-- '<command>']" >&2; exit 2; }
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

site_checks() {
    if [[ -n "$prod" ]]; then
        # Inside node_modules so that its imports (playwright) resolve; never in the user's files.
        local smoke="$dir/node_modules/.cache/prosto-smoke-deployed.mjs"
        mkdir -p "$(dirname "$smoke")"
        git -C "$dir" fetch -q origin && git -C "$dir" show origin/main:scripts/smoke.mjs > "$smoke" \
            || { echo "==> smoke: FAILED to read scripts/smoke.mjs from origin/main"; status=1; return; }
        step smoke env SMOKE_URL="$1/" node "$smoke"
    else
        step smoke env SMOKE_URL="$1/" npm --prefix "$dir" run -s smoke
    fi
    if [[ -n "$extra" ]]; then
        echo "==> site check: $extra"
        URL="$1" bash -c "$extra" || { echo "==> site check: FAILED (exit $?)"; status=1; }
    fi
}

if [[ -n "$prod" ]]; then
    site_checks "$prod"
    exit "$status"
fi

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

site_checks "$url"
exit "$status"
