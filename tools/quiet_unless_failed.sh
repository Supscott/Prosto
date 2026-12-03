#!/usr/bin/env bash
# Sourced by verify.sh and preview.sh (a function only, like gradle_lock.sh).
# Runs "$@" with stdout and stderr captured. Prints nothing when it passes; when it fails, prints the
# last 40 lines of its output. Returns the command's own exit code (PRO-288).
quiet_unless_failed() {
    local out="" rc=0
    out=$("$@" 2>&1) || rc=$?
    if (( rc != 0 )); then
        printf '%s\n' "$out" | tail -40
    fi
    return "$rc"
}
