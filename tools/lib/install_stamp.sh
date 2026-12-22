# shellcheck shell=bash
# Sourced by tools/device.sh. Records which build is on the device and warns when the working tree
# has moved on since. Plain git, adb and shell only (no Gradle). Nothing here may fail the caller: the
# warning goes to stderr and stdout is never touched.
#
# One stamp per device, build/device/installed-<device>.txt (APP-589), with three lines:
# "commit=<short sha>", "dirty=<fingerprint>" (empty when no source file differs from HEAD) and
# "installed=<time>", the install time Android itself keeps. A build that another checkout or a plain
# "adb install" put there since has another time, so the stamp no longer speaks for it.

# The adb-independent name of a device: $1 is its adb serial, $2 its ro.serialno. A phone is named by
# ro.serialno, the same over USB and Wi-Fi; an emulator by its adb serial (every AVD has one serialno).
device_key() {
    local key="$2"
    if [[ "$1" == emulator-* ]]; then key="$1"; fi
    printf '%s' "${key//[^A-Za-z0-9._-]/_}"
}

# Asks the connected device about package $1 and sets INSTALL_DEVICE (its key, empty when no device
# answers) and INSTALL_TIME (empty when the package is not installed).
install_stamp_ask_device() {
    local answer
    INSTALL_DEVICE=""
    INSTALL_TIME=""
    answer="$(adb shell "getprop ro.serialno; dumpsys package $1 | grep -m1 lastUpdateTime=" </dev/null 2>/dev/null | tr -d '\r' || true)"
    INSTALL_DEVICE="$(device_key "$(adb get-serialno </dev/null 2>/dev/null || true)" "$(sed -n 1p <<<"$answer")")"
    INSTALL_TIME="$(sed -n 's/^ *lastUpdateTime=//p' <<<"$answer" | sed -n 1p)"
}

# Prints the state of the repo at $1 as the two stamp lines. Prints nothing when it is not a repo.
# The fingerprint covers `git diff HEAD` for app/, gradle/ and *.kts, plus untracked files under app/
# (names and contents), so editing an uncommitted file changes it.
install_stamp_state() {
    local root="$1" commit diff untracked fp f
    commit="$(git -C "$root" rev-parse --short HEAD 2>/dev/null)" || return 1
    diff="$(git -C "$root" diff HEAD -- app gradle '*.kts' 2>/dev/null)" || return 1
    untracked="$(git -C "$root" ls-files --others --exclude-standard -- app 2>/dev/null)" || return 1
    fp=""
    if [[ -n "$diff" || -n "$untracked" ]]; then
        fp="$(
            printf '%s\n' "$diff"
            while IFS= read -r f; do
                [[ -n "$f" ]] || continue
                printf 'untracked %s\n' "$f"
                cat "$root/$f"
            done <<< "$untracked"
        )"
        fp="$(printf '%s' "$fp" | shasum -a 256 | cut -c1-12)"
    fi
    printf 'commit=%s\ndirty=%s\n' "$commit" "$fp"
}

# Writes the stamp of the asked device into folder $1 from the state text $2 (captured before the
# build). Empty state, no device or no installed app: no-op.
install_stamp_write() {
    local dir="$1" state="$2"
    [[ -n "$state" && -n "$INSTALL_DEVICE" && -n "$INSTALL_TIME" ]] || return 0
    mkdir -p "$dir" 2>/dev/null || return 0
    printf '%s\ninstalled=%s\n' "$state" "$INSTALL_TIME" >"$dir/installed-$INSTALL_DEVICE.txt" 2>/dev/null || true
    return 0
}

# Returns 0 when the build on the asked device is the one of the state text $2, by the stamp in
# folder $1. An empty state (not a repo), no stamp for this device, an app that is not installed or
# one installed by something else since is no match.
install_stamp_matches() {
    local dir="$1" state="$2" recorded
    [[ -n "$state" && -n "$INSTALL_DEVICE" && -n "$INSTALL_TIME" ]] || return 1
    recorded="$(cat "$dir/installed-$INSTALL_DEVICE.txt" 2>/dev/null || true)"
    [[ "$recorded" == "$state"$'\n'"installed=$INSTALL_TIME" ]]
}

# "abc123" or "abc123+dirty" for a state text $1.
install_stamp_label() {
    local commit dirty
    commit="$(sed -n 's/^commit=//p' <<< "$1")"
    dirty="$(sed -n 's/^dirty=//p' <<< "$1")"
    printf '%s%s' "$commit" "${dirty:+ +dirty}"
}

# Warns on stderr when the build of package $3 on the device differs from the working tree of repo $1,
# by the stamp in folder $2, or notes that none exists. A warning is printed at most once per 10
# minutes for the same recorded build: the last one is kept in <folder>/stale_warned-<device> (line 1:
# the recorded stamp on one line, line 2: epoch seconds; PRO-186). Always returns 0.
install_stamp_check() {
    local root="$1" dir="$2" now recorded key marker warned_key warned_at now_s text
    now="$(install_stamp_state "$root" 2>/dev/null)" || return 0
    [[ -n "$now" ]] || return 0
    install_stamp_ask_device "$3"
    [[ -n "$INSTALL_DEVICE" ]] || return 0
    if install_stamp_matches "$dir" "$now"; then return 0; fi
    recorded="$(cat "$dir/installed-$INSTALL_DEVICE.txt" 2>/dev/null || true)"
    if [[ -z "$recorded" ]]; then
        echo "NOTE: no install recorded for $INSTALL_DEVICE; run tools/device.sh install if the app is stale" >&2
        return 0
    fi
    if [[ "$recorded" == *$'\n'"installed=$INSTALL_TIME" ]]; then
        text="installed build is older than the working tree (installed $(install_stamp_label "$recorded"), now $(install_stamp_label "$now"))"
    else
        text="the app on $INSTALL_DEVICE is not the build this checkout installed (another checkout or adb replaced it)"
    fi
    key="$(printf '%s %s' "$recorded" "$INSTALL_TIME" | tr '\n' ' ')"
    marker="$dir/stale_warned-$INSTALL_DEVICE"
    warned_key="$(sed -n 1p "$marker" 2>/dev/null || true)"
    warned_at="$(sed -n 2p "$marker" 2>/dev/null || true)"
    now_s="$(date +%s)"
    if [[ "$warned_key" == "$key" && "$warned_at" =~ ^[0-9]+$ ]] && (( now_s - warned_at < 600 )); then
        return 0
    fi
    printf '%s\n%s\n' "$key" "$now_s" > "$marker" 2>/dev/null || true
    echo "WARN: $text — run tools/device.sh install" >&2
    return 0
}
