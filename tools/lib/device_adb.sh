# shellcheck shell=bash
# Sourced by tools/device.sh (PRO-407). Defines adb as a function: every adb call in device.sh runs the
# real client with a time limit, so a phone that drops off adb cannot hang a check.
#
# ADB_LIMIT (seconds, default 20) bounds one call. A call still running at the limit is stopped, its
# message goes to stderr ("adb: no answer in N s ..."), and the call returns 124. A caller that needs
# longer sets ADB_LIMIT for that one call: ADB_LIMIT=60 adb shell sleep 50. macOS has no timeout(1),
# so this polls the background client, as uia_run in device.sh does.
#
# The stdin of the caller reaches the client (a background job would otherwise read /dev/null).
adb() {
    local limit="${ADB_LIMIT:-20}" job i=0
    command adb "$@" <&0 &
    job=$!
    while kill -0 "$job" 2>/dev/null; do
        if (( i >= limit * 10 )); then
            kill "$job" 2>/dev/null || true
            wait "$job" 2>/dev/null || true
            echo "adb: no answer in ${limit} s (the phone may have dropped off adb): adb $*" >&2
            return 124
        fi
        sleep 0.1
        i=$((i + 1))
    done
    wait "$job"
}

# One phone on USB and Wi-Fi at once is two devices to adb, and every call then fails with "more than
# one device". Sets ANDROID_SERIAL to its USB transport; with two different phones it stays unset.
adb_pick_transport() {
    [[ -z "${ANDROID_SERIAL:-}" ]] || return 0
    local list serial id phone="" pick=""
    list="$(adb devices 2>/dev/null | awk -F'\t' '$2 == "device" {print $1}')"
    [[ "$list" == *$'\n'* ]] || return 0
    while read -r serial; do
        id="$(adb -s "$serial" shell getprop ro.serialno </dev/null 2>/dev/null)" || return 0
        [[ -n "$id" && ( -z "$phone" || "$id" == "$phone" ) ]] || return 0
        phone="$id"
        # Wi-Fi transports are "address:port" or an mDNS name; anything else is USB.
        if [[ -z "$pick" || ( "$serial" != *:* && "$serial" != *._adb-tls-connect._tcp ) ]]; then pick="$serial"; fi
    done <<<"$list"
    export ANDROID_SERIAL="$pick"
}
