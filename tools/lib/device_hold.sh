# shellcheck shell=bash
# "device.sh hold|release": scrcpy keeps the phone awake and unlocked with its display panel off, so an
# OLED screen does not wear while it waits for checks. Sourced by device.sh (uses STATE_DIR, die,
# screen_state, screen_timeout_restore).
#
# The hold does not raise the screen timeout: scrcpy's --stay-awake keeps the phone up while it charges,
# and when scrcpy ends for any reason (time limit, dropped Wi-Fi) the phone sleeps after its usual timeout.

HOLD_PID_FILE="$STATE_DIR/hold.pid"
HOLD_LOG="$STATE_DIR/hold.log"

# True while the scrcpy that "hold" started is running. The name check covers a reused pid.
hold_active() {
    local pid
    [[ -s "$HOLD_PID_FILE" ]] || return 1
    pid="$(cat "$HOLD_PID_FILE")"
    [[ "$(ps -p "$pid" -o command= 2>/dev/null)" == *scrcpy* ]]
}

hold_stop() {
    local pid i
    if hold_active; then
        pid="$(cat "$HOLD_PID_FILE")"
        kill "$pid" 2>/dev/null || true
        for ((i = 0; i < 50; i++)); do
            hold_active || break
            sleep 0.1
        done
        if hold_active; then kill -9 "$pid" 2>/dev/null || true; fi
    fi
    rm -f "$HOLD_PID_FILE"
}

hold_locked() {
    echo "LOCKED: the phone is locked or its screen is off; ask the user to unlock it, then run device.sh hold." >&2
    exit 3
}

# hold [hours]: default 3.
device_hold() {
    local hours="${1:-3}" i
    [[ "$hours" =~ ^[1-9][0-9]?$ ]] || die "usage: device.sh hold [hours]"
    if hold_active; then
        if [[ "$(screen_state)" == on ]]; then
            echo "already held (release, then hold, to restart the time limit or blank a lit panel)"
            return 0
        fi
        hold_stop
        hold_locked
    fi
    command -v scrcpy >/dev/null 2>&1 || die "hold needs scrcpy: brew install scrcpy"
    local battery
    # An adb that fails says why (two phones, unauthorized): that is not a missing charger.
    battery="$(adb shell dumpsys battery 2>&1)" || die "hold: $battery"
    [[ "$battery" =~ (AC|USB|Wireless|Dock)\ powered:\ true ]] \
        || die "hold needs the phone on a charger (without power it would sleep after its timeout)"
    if [[ "$(screen_state)" != on ]]; then
        adb shell input keyevent KEYCODE_WAKEUP
        adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
        sleep 1
        [[ "$(screen_state)" == on ]] || hold_locked
    fi
    mkdir -p "$STATE_DIR"
    # After a "wake": clear its stay-on first, or scrcpy would record it and put it back on exit. The
    # timeout is still the long wake value here, so the phone cannot sleep in between.
    if [[ -s "$STATE_DIR/screen_timeout" ]]; then adb shell svc power stayon false; fi
    nohup scrcpy --no-video --no-audio --no-window --turn-screen-off --stay-awake \
        --time-limit=$((hours * 3600)) >"$HOLD_LOG" 2>&1 </dev/null &
    echo $! >"$HOLD_PID_FILE"
    for ((i = 0; i < 100; i++)); do
        if grep -q "Device display turned off" "$HOLD_LOG" 2>/dev/null; then break; fi
        hold_active || break
        sleep 0.1
    done
    if ! hold_active || ! grep -q "Device display turned off" "$HOLD_LOG"; then
        hold_stop
        die "hold: scrcpy did not turn the display off: $(tail -n 3 "$HOLD_LOG" 2>/dev/null)"
    fi
    if [[ -s "$STATE_DIR/screen_timeout" ]]; then screen_timeout_restore; fi
    if [[ "$(screen_state)" != on ]]; then
        hold_stop
        hold_locked
    fi
    echo "held: display off, phone unlocked, for up to $hours h; end with device.sh release"
}

# release: end the hold and put the phone to sleep. A dropped phone still ends the local scrcpy.
device_release() {
    if ! hold_active; then
        rm -f "$HOLD_PID_FILE"
        echo "no hold to release"
        return 0
    fi
    hold_stop
    adb shell svc power stayon false
    if [[ -s "$STATE_DIR/screen_timeout" ]]; then screen_timeout_restore; fi
    adb shell input keyevent KEYCODE_SLEEP
    echo "released: the phone is asleep"
}
