#!/usr/bin/env bash
# Tests tools/device.sh with a fake adb and a fake ffmpeg first on PATH: no phone, no Gradle, and the
# saved state and screenshots go to temporary folders. Covers the user's-install guard (exit 5), the
# record frames and the post-action guard, and the wake/sleep animator and timeout messages (PRO-267,
# PRO-277, PRO-278, PRO-279), and hold/release with a fake scrcpy.
# Run: tools/device_guard_test.sh. Prints one line per check; exits 1 if any check fails.
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEVICE="$HERE/device.sh"
T="$(mktemp -d)"
trap 'stop_fake_scrcpy; rm -rf "$T"' EXIT
stop_fake_scrcpy() { if [[ -s "$T/state/hold.pid" ]]; then kill "$(cat "$T/state/hold.pid")" 2>/dev/null || true; fi; }
BIN="$T/bin"
FAKE="$T/fake"
MAIN="com.jestk.browser"
fails=0
RC=0
OUT=""
ERR=""
ALLOW_MAIN=0
VIDEO_S=3.79
FFMPEG_EMPTY=""
FFMPEG_ERR=""
LAST_PTS=""
mkdir -p "$BIN"

# The fake adb answers from $FAKE_DIR: "fg" (resumed package), "settings/" (values), "sdcard/" (files).
# Every call is logged to "log" (its arguments, one line per call).
cat >"$BIN/adb" <<'FAKE_ADB'
#!/usr/bin/env bash
F="$FAKE_DIR"
echo "$*" >>"$F/log"
cat_or_null() { if [[ -f "$1" ]]; then cat "$1"; else echo null; fi; }
case "$1" in
    # devices: two transports of one phone when $F/devices lists them; get-state then needs a chosen one.
    devices) cat "$F/devices" 2>/dev/null; exit 0 ;;
    -s) cat "$F/serialno_$2" 2>/dev/null; exit 0 ;;
    get-serialno) echo "${ANDROID_SERIAL:-}"; exit 0 ;;
    get-state)
        if [[ -f "$F/devices" && -z "${ANDROID_SERIAL:-}" ]]; then echo "error: more than one device/emulator" >&2; exit 1; fi
        echo "${ANDROID_SERIAL:-}" >"$F/serial"
        echo device; exit 0 ;;
    exec-out)
        case "$2" in
            screencap*) printf 'PNG' ;;
            # uidump: the XML the next uiautomator dump returns (no file = an empty hierarchy).
            # uia_hang: the dump runs for 30 s, so the script's limit has to stop it (PRO-394).
            uiautomator*) if [[ -f "$F/uia_hang" ]]; then sleep 30; fi
                if [[ -f "$F/uidump" ]]; then cat "$F/uidump"; else echo '<hierarchy rotation="0"></hierarchy>'; fi ;;
            *) if [[ -f "$F/uidump" ]]; then cat "$F/uidump"; else echo '<hierarchy rotation="0"></hierarchy>'; fi ;;
        esac
        exit 0 ;;
    pull) cp "$F/sdcard/$(basename "$2")" "$3"; exit $? ;;
    shell) shift ;;
    *) exit 0 ;;
esac
c="$*"
case "$c" in
    "dumpsys activity activities")
        if [[ -f "$F/dump" ]]; then cat "$F/dump"; exit 0; fi
        fg="$(cat "$F/fg" 2>/dev/null || true)"
        if [[ -n "$fg" ]]; then echo "  topResumedActivity=ActivityRecord{1a2b u0 $fg/.ui.MainActivity t5}"; fi ;;
    "input keyevent KEYCODE_HOME") echo com.android.launcher >"$F/fg" ;;
    "input keyevent KEYCODE_BACK")
        if [[ -f "$F/back_delay" ]]; then sleep "$(cat "$F/back_delay")"; fi ;;
    "input swipe"*) if [[ -f "$F/swipe_fg" ]]; then cp "$F/swipe_fg" "$F/fg"; fi ;;
    # ime: the mInputShown value the keyboard check reads (no file = the field never lists it).
    "dumpsys input_method"*) if [[ -f "$F/ime" ]]; then echo "      mInputShown=$(cat "$F/ime")"; fi ;;
    "dumpsys input | grep -m1 -E 'SurfaceOrientation|Viewport INTERNAL'") echo "SurfaceOrientation: $(cat "$F/rotation" 2>/dev/null || echo 0)" ;;
    "settings get global animator_duration_scale") cat_or_null "$F/settings/anim" ;;
    "settings get global low_power") echo 0 ;;
    "getprop ro.serialno") cat "$F/serialno_${ANDROID_SERIAL:-}" 2>/dev/null ;;
    # updated_<serial>: the install time of the debug app there (no file = not installed).
    "getprop ro.serialno; dumpsys package"*)
        cat "$F/serialno_${ANDROID_SERIAL:-}" 2>/dev/null || echo EMULATOR
        if [[ -f "$F/updated_${ANDROID_SERIAL:-}" ]]; then echo "    lastUpdateTime=$(cat "$F/updated_${ANDROID_SERIAL:-}")"; fi ;;
    "settings get system screen_off_timeout") cat_or_null "$F/settings/timeout" ;;
    "settings put system screen_off_timeout "*) echo "${c##* }" >"$F/settings/timeout" ;;
    "settings delete system screen_off_timeout") rm -f "$F/settings/timeout" ;;
    "settings get secure"*) echo null ;;
    "wm size") echo "Physical size: 1080x2400" ;;
    "dumpsys battery")
        if [[ -f "$F/unplugged" ]]; then echo "  AC powered: false"; else echo "  AC powered: true"; fi
        echo "  level: 80" ;;
    "screenrecord "*)
        # sr_die: the next N screenrecord starts die at once (exit 235, its message on stdout).
        if [[ -f "$F/sr_die" ]] && (( $(cat "$F/sr_die") > 0 )); then
            echo $(( $(cat "$F/sr_die") - 1 )) >"$F/sr_die"
            echo "ERROR: screenrecord failed (exit 235)"
            exit 235
        fi
        printf 'mp4' >"$F/sdcard/$(basename "${c##* }")"
        echo $$ >"$F/rec.pid"
        trap 'exit 0' TERM
        while :; do sleep 0.05; done ;;
    "pkill -INT screenrecord")
        if [[ -f "$F/rec.pid" ]]; then kill -TERM "$(cat "$F/rec.pid")" 2>/dev/null || true; fi ;;
    # busy: the next N "pidof screenrecord" calls find a process (pid 4321); then none runs (exit 1, no output).
    "pidof screenrecord")
        if [[ -f "$F/busy" ]] && (( $(cat "$F/busy") > 0 )); then
            echo $(( $(cat "$F/busy") - 1 )) >"$F/busy"
            echo 4321
        else
            exit 1
        fi ;;
    # app_pid: the debug app's pid (no file = not running). am kill removes it on the kill_gone_after-th call.
    "pidof "*) if [[ -f "$F/app_pid" ]]; then cat "$F/app_pid"; else exit 1; fi ;;
    "am kill "*)
        n=$(( $(cat "$F/kills" 2>/dev/null || echo 0) + 1 ))
        echo "$n" >"$F/kills"
        if [[ -f "$F/kill_gone_after" && -f "$F/app_pid" ]] && (( n >= $(cat "$F/kill_gone_after") )); then rm -f "$F/app_pid"; fi ;;
    "dumpsys power") if [[ -f "$F/power" ]]; then cat "$F/power"; else echo "  mWakefulness=Awake"; fi ;;
    "dumpsys window") if [[ -f "$F/locked" ]]; then echo "  isKeyguardShowing=true"; fi ;;
    "rm -f "*) rm -f "$F/sdcard/$(basename "${c#rm -f }")" ;;
esac
exit 0
FAKE_ADB

# The fake ffmpeg writes a PNG for a time inside the video (FAKE_VIDEO_DURATION seconds long). Past the
# end it exits 0 and writes nothing, as the real one does (PRO-278). FAKE_FFMPEG_EMPTY writes 0 bytes.
# FAKE_VIDEO_DURATION=short: the video ends 0.1 s after the first -ss it is asked for (the first frame),
# so the result does not depend on how long the action took (PRO-295).
cat >"$BIN/ffmpeg" <<'FAKE_FFMPEG'
#!/usr/bin/env bash
echo "$*" >>"$FAKE_DIR/ffmpeg.log"
if [[ -n "${FAKE_FFMPEG_ERR:-}" ]]; then echo "$FAKE_FFMPEG_ERR" >&2; fi
at=""
prev=""
out=""
for a in "$@"; do
    if [[ "$prev" == "-ss" ]]; then at="$a"; fi
    prev="$a"
    out="$a"
done
duration="${FAKE_VIDEO_DURATION:-3.79}"
if [[ "$duration" == short ]]; then
    if [[ ! -f "$FAKE_DIR/ffmpeg_first_ss" ]]; then echo "$at" >"$FAKE_DIR/ffmpeg_first_ss"; fi
    duration="$(awk -v f="$(cat "$FAKE_DIR/ffmpeg_first_ss")" 'BEGIN { print f + 0.1 }')"
fi
if awk -v a="$at" -v d="$duration" 'BEGIN { exit !(a + 0 < d + 0) }'; then
    if [[ -n "${FAKE_FFMPEG_EMPTY:-}" ]]; then : >"$out"; else printf 'PNG' >"$out"; fi
fi
exit 0
FAKE_FFMPEG
# The fake ffprobe prints FAKE_LAST_PTS (the last video frame's pts) when set, else fails as a video
# with no decodable frame would (PRO-299).
cat >"$BIN/ffprobe" <<'FAKE_FFPROBE'
#!/usr/bin/env bash
echo "$*" >>"$FAKE_DIR/ffprobe.log"
if [[ -n "${FAKE_LAST_PTS:-}" ]]; then echo "$FAKE_LAST_PTS"; exit 0; fi
exit 1
FAKE_FFPROBE
# The fake scrcpy logs its arguments, says the display is off and runs until killed.
cat >"$BIN/scrcpy" <<'FAKE_SCRCPY'
#!/usr/bin/env bash
echo "$*" >>"$FAKE_DIR/scrcpy.log"
if [[ -f "$FAKE_DIR/scrcpy_fails" ]]; then echo "ERROR: could not connect"; exit 1; fi
echo "[server] INFO: Device display turned off"
trap 'exit 0' TERM
while :; do sleep 0.05; done
FAKE_SCRCPY
chmod +x "$BIN/adb" "$BIN/ffmpeg" "$BIN/ffprobe" "$BIN/scrcpy"

ok() { echo "PASS $1"; }
bad() { echo "FAIL $1: rc=$RC out=[$OUT] err=[$ERR]"; fails=$((fails + 1)); }

# check <name> <command...>: the command's test is an expression in the variable "cond" (set by the caller).
check() {
    local name="$1"
    if eval "$2"; then ok "$name"; else bad "$name"; fi
}

# run <device.sh args...>: runs the real script on the fake phone; sets RC, OUT and ERR.
run() {
    RC=0
    OUT="$(env PATH="$BIN:$PATH" FAKE_DIR="$FAKE" PROSTO_STATE_DIR="$T/state" PROSTO_SHOT_DIR="$T/shots" \
        PROSTO_ALLOW_MAIN_APP="$ALLOW_MAIN" FAKE_VIDEO_DURATION="$VIDEO_S" FAKE_FFMPEG_EMPTY="$FFMPEG_EMPTY" FAKE_FFMPEG_ERR="$FFMPEG_ERR" FAKE_LAST_PTS="$LAST_PTS" \
        "$DEVICE" "$@" 2>"$T/err")" || RC=$?
    ERR="$(cat "$T/err")"
}

# fresh <foreground package or empty> [timeout ms]: an empty phone with no saved state and no frames.
fresh() {
    stop_fake_scrcpy
    rm -rf "$FAKE" "$T/state" "$T/shots"
    mkdir -p "$FAKE/sdcard" "$FAKE/settings" "$T/shots"
    : >"$FAKE/log"
    printf '%s\n' "$1" >"$FAKE/fg"
    if [[ -n "${2:-}" ]]; then printf '%s\n' "$2" >"$FAKE/settings/timeout"; fi
    ALLOW_MAIN=0
    VIDEO_S=3.79
    FFMPEG_EMPTY=""
    FFMPEG_ERR=""
}

# logged <regex>: some fake adb call matches the regex.
logged() { grep -q -E "$1" "$FAKE/log"; }
# no_input_sent: the blocked command sent no input, dump, screenshot or recording to the phone.
no_input_sent() { ! grep -q -E 'input |screencap|screenrecord|uiautomator|dumpsys window|dumpsys activity [^a]' "$FAKE/log"; }
no_files() { [[ -z "$(find "$T/shots" "$@" 2>/dev/null)" ]]; }

# 1. With the user's own install in front, the screen commands exit 5 and send nothing.
for blocked in "tap 1 2" "taps 1,2" "tapui Home" "type abc" "enter" "swipe 1 2 3 4" "back" "ui" "dock" "shot probe" "record 100 -- back"; do
    fresh "$MAIN"
    run $blocked
    name="blocked: $blocked"
    check "$name exits 5" '[[ $RC -eq 5 ]]'
    check "$name says BLOCKED and home" '[[ "$ERR" == BLOCKED:*"device.sh home"* && $(printf "%s\n" "$ERR" | grep -c BLOCKED:) -eq 1 ]]'
    check "$name sends no input, dump or screenshot" 'no_input_sent'
    check "$name writes no shot or recording" 'no_files -type f'
done

# 2. The other commands still run with the user's install in front.
for allowed in "home" "start" "stop" "top" "wake" "sleep" "open https://example.com/"; do
    fresh "$MAIN"
    run $allowed
    check "allowed in front: $allowed runs (exit 0, no BLOCKED)" '[[ $RC -eq 0 && "$ERR" != *BLOCKED* ]]'
done
fresh "$MAIN"
run top
check "top names the resumed package" '[[ "$OUT" == "$MAIN" ]]'

# 3. PROSTO_ALLOW_MAIN_APP=1 turns the guard off.
fresh "$MAIN"
ALLOW_MAIN=1
run back
check "ALLOW_MAIN_APP=1 lets back run" '[[ $RC -eq 0 ]] && logged "KEYCODE_BACK"'

# 4. Other or empty foreground names pass; an empty read does not end the script (pipefail).
fresh "com.jestk.browser.debug"
run back
check "debug package passes the guard" '[[ $RC -eq 0 ]] && logged "KEYCODE_BACK"'
fresh ""
run back
check "empty foreground read passes the guard" '[[ $RC -eq 0 ]] && logged "KEYCODE_BACK"'

# 5. wake prints the animator scale and never changes it.
fresh ""
run wake
check "wake prints 1 (unset) for a null scale" '[[ "$OUT" == *"animator duration scale: 1 (unset)"* ]]'
check "wake does not write the global settings" '! logged "put global"'
fresh ""
printf '0.5\n' >"$FAKE/settings/anim"
run wake
check "wake prints the saved scale value" '[[ "$OUT" == *"animator duration scale: 0.5"* ]]'
check "wake leaves the scale alone and prints no warning about it" '[[ "$(cat "$FAKE/settings/anim")" == 0.5 && "$ERR" != *scale* ]]'

# 6. wake then sleep restores the saved timeout.
fresh "" 30000
run wake
check "wake saves the 30000 ms timeout" '[[ $RC -eq 0 && "$(cat "$T/state/screen_timeout")" == 30000 ]]'
run sleep
check "sleep restores 30000 ms" '[[ "$OUT" == *"restored: 30000 ms"* && "$(cat "$FAKE/settings/timeout")" == 30000 ]]'

# 7. wake with nothing saved and the timeout already 1800000: warns, saves nothing, keeps the value.
fresh "" 1800000
run wake
check "wake warns when 1800000 is already set" '[[ $RC -eq 0 && "$ERR" == *"WARN:"*"Settings > Display"* ]]'
check "wake saves nothing in that case" '[[ ! -e "$T/state/screen_timeout" ]]'

# 8. sleep with nothing saved reads the current value: 1800000 warns, anything else keeps its message.
run sleep
check "sleep warns at 1800000 with nothing saved" '[[ $RC -eq 0 && "$ERR" == *"WARN:"*"Settings > Display"* && "$(cat "$FAKE/settings/timeout")" == 1800000 ]]'
fresh "" 30000
run sleep
check "sleep with nothing saved keeps its message at 30000" '[[ $RC -eq 0 && "$OUT" == *"nothing restored"* && -z "$ERR" ]]'

# 9. record counts only frames that exist (PRO-278): the fake video ends 0.1 s after its first frame, so
# the result does not depend on the wall clock (PRO-295). The slow case has a 1 s action (KEYCODE_BACK).
record_frame_checks() {
    frames_out="$(printf '%s\n' "$OUT" | grep -c '\.png$')"
    frames_on_disk="$(find "$T/shots" -name 'frame-*.png' -size +0c | wc -l | tr -d ' ')"
    ffmpeg_calls="$(wc -l <"$FAKE/ffmpeg.log" | tr -d ' ')"
    check "$1 lists the frames it counted" '[[ $RC -eq 0 && "$frames_out" -gt 0 && "$frames_out" -eq "$frames_on_disk" ]]'
    check "$1 reports the same count" '[[ "$ERR" == *"record: $frames_on_disk frames extracted"* ]]'
    check "$1 skipped frames past the end" '[[ "$ffmpeg_calls" -gt "$frames_on_disk" ]]'
}
fresh "com.android.launcher"
VIDEO_S=short
run record 100 -- back
record_frame_checks "record"
fresh "com.android.launcher"
VIDEO_S=short
printf '1\n' >"$FAKE/back_delay"
run record 100 -- back
record_frame_checks "record with a slow action"
fresh "com.android.launcher"
VIDEO_S=0.2
FFMPEG_EMPTY=1
run record 100 -- back
check "record counts no empty PNG" '[[ "$ERR" == *"record: 0 frames extracted"* && -z "$(printf "%s" "$OUT" | grep "\.png$")" ]] && no_files -name "frame-*.png"'
check "record with no frames exits 6 and keeps the mp4" '[[ $RC -eq 6 && "$ERR" == *"record: no frames: the video has no decodable frame"* && "$OUT" == *".mp4" ]]'
FFMPEG_EMPTY=""
# A still screen: the video has one frame at 0.000 s, so every planned frame is a copy of it (PRO-299).
fresh "com.android.launcher"
LAST_PTS=0.000000
run record 100 -- back
frames_out="$(printf '%s\n' "$OUT" | grep -c '\.png$')"
frames_on_disk="$(find "$T/shots" -name 'frame-*.png' -size +0c | wc -l | tr -d ' ')"
check "still screen lists every frame, all copies of the last one" '[[ $RC -eq 0 && "$frames_out" -gt 0 && "$frames_out" -eq "$frames_on_disk" ]]'
# The first planned frame is at 0.000 s (the window is clamped to 0): it is a real seek, the rest repeat it.
check "still screen says they repeat the last frame" '[[ "$ERR" == *"record: $frames_on_disk frames extracted ("*" repeat the last video frame at 0.000 s: screenrecord writes"* ]]'
check "still screen extracts the last frame once and deletes the helper" '[[ $(grep -c -- "-ss 0.000000" "$FAKE/ffmpeg.log") -eq 1 ]] && no_files -name "last-frame.png"'
fresh "com.android.launcher"
LAST_PTS=0.000000
FFMPEG_EMPTY=1
run record 100 -- back
check "still screen with an empty last frame exits 6" '[[ $RC -eq 6 ]]'
fresh "com.android.launcher"
FFMPEG_EMPTY=1
run record 100 -- nosuchsubcommand
check "a failing subcommand wins over exit 6" '[[ $RC -eq 1 ]]'
LAST_PTS=""
FFMPEG_EMPTY=""

# 10. The user's install comes to the front during the action: the recording is stopped and deleted.
fresh "com.android.launcher"
printf '%s\n' "$MAIN" >"$FAKE/swipe_fg"
run record 100 -- swipe 1 2 3 4 10
check "post-action block exits 5 with one BLOCKED line" '[[ $RC -eq 5 && $(printf "%s\n" "$ERR" | grep -c BLOCKED:) -eq 1 ]]'
check "post-action block saves no mp4 and no frames" 'no_files -name "*.mp4" -o -name "frame-*.png"'
check "post-action block leaves no record folder" 'no_files -type d -name "record-*"'
check "post-action block deletes the file on the phone" '[[ -z "$(ls -A "$FAKE/sdcard")" ]]'
check "post-action block stops screenrecord" 'logged "pkill -INT screenrecord" && ! kill -0 "$(cat "$FAKE/rec.pid")" 2>/dev/null'
check "post-action block runs no ffmpeg and no pull" '[[ ! -e "$FAKE/ffmpeg.log" ]] && ! logged "^pull "'

# 14. shot takes only a plain file name (PRO-298): option-like or path names exit 1, write nothing.
for bad_name in "--help" "-x" "a/b" "../x" "" ".hidden"; do
    fresh ""
    run shot "$bad_name"
    check "shot rejects '$bad_name' with exit 1 and a usage line" '[[ $RC -eq 1 && "$ERR" == *"usage: device.sh shot"* ]]'
    check "shot rejects '$bad_name' and writes no file" 'no_files -type f'
done
fresh ""
run shot probe
check "shot probe prints and writes the PNG" '[[ $RC -eq 0 && "$OUT" == *"/probe.png" && -s "$T/shots/probe.png" ]]'
fresh ""
run shot
check "shot with no name writes shot.png" '[[ $RC -eq 0 && "$OUT" == *"/shot.png" && -s "$T/shots/shot.png" ]]'

# 11. caller opens Settings on its main page: clear-task drops a left-open search screen (PRO-282).
fresh ""
run caller
check "caller starts Settings with --activity-clear-task" '[[ $RC -eq 0 ]] && logged "am start --activity-clear-task -a android.settings.SETTINGS"'

# 12. The foreground check skips a null line and reads the next one that names an activity (PRO-282).
fresh ""
printf '%s\n' "  mResumedActivity: null" "  mFocusedApp=ActivityRecord{9f u0 $MAIN/.ui.MainActivity t5}" \
    "  ResumedActivity: ActivityRecord{1a2b u0 $MAIN/.ui.MainActivity t5}" >"$FAKE/dump"
run top
check "top skips a null line and prints the user's install" '[[ $RC -eq 0 && "$OUT" == "$MAIN" ]]'
run back
check "back exits 5 when the user's install is named after a null line" '[[ $RC -eq 5 ]] && no_input_sent'

# 13. A dump that names no activity: the guard lets the command run, as before.
fresh ""
printf '%s\n' "  mResumedActivity: null" "  mFocusedApp: null" >"$FAKE/dump"
run top
check "top prints nothing and is not blocked when no line names an activity" '[[ $RC -ne 5 && "$ERR" != *BLOCKED* && -z "$OUT" ]]'
run back
check "back runs when no line names an activity" '[[ $RC -eq 0 ]] && logged "KEYCODE_BACK"'

# 15. record (PRO-301, PRO-302): one stamped file per run, one time cap from device_record.py, one retry for an
# early exit, the screen blamed only when it is off or locked, a busy screenrecord waited for.
fresh "com.android.launcher"
run record 100 -- back
rec_call="$(grep -o -E 'screenrecord --time-limit [0-9]+ --size [0-9]+x[0-9]+ /sdcard/prosto_rec-[0-9]{8}-[0-9]{6}\.mp4' "$FAKE/log" | head -n 1)"
rec_remote="${rec_call##* }"
mp4_name="$(basename "$(printf '%s\n' "$OUT" | grep '\.mp4$')")"
check "record names its file on the phone with the run's stamp" '[[ $RC -eq 0 && -n "$rec_remote" && "$(basename "$rec_remote")" == "prosto_rec-${mp4_name#record-}" ]]'
check "record pulls and removes that same remote file" 'logged "^pull $rec_remote " && logged "^shell rm -f $rec_remote$"'
check "record starts screenrecord once with the cap from device_record.py" '[[ "$(grep -c "screenrecord --time-limit" "$FAKE/log")" -eq 1 && "$rec_call" == "screenrecord --time-limit $(python3 "$HERE/device_record.py" limit) "* ]]'
check "device.sh has no literal 30 s cap" '! grep -q -- "--time-limit 30" "$DEVICE"'

fresh "com.android.launcher"
FFMPEG_EMPTY=1
FFMPEG_ERR="ffmpeg: Invalid data found when processing input"
run record 100 -- back
check "exit 6 with an ffmpeg error prints its reason and the last lines" '[[ $RC -eq 6 && "$ERR" == *"record: no frames: ffmpeg or ffprobe failed"* && "$ERR" == *"record:   ffmpeg: Invalid data found"* ]]'
check "exit 6 with an ffmpeg error prints at most 3 lines and never says no decodable frame" '[[ $(printf "%s\n" "$ERR" | grep -c "^record:   ") -eq 3 && "$ERR" != *"no decodable frame"* ]]'
fresh "com.android.launcher"
FFMPEG_EMPTY=1
run record 100 -- back
check "exit 6 with an empty ffmpeg log keeps the no decodable frame message" '[[ $RC -eq 6 && "$ERR" == *"record: no frames: the video has no decodable frame; the mp4 above is kept"* && -z "$(printf "%s\n" "$ERR" | grep "^record:   ")" ]]'

fresh "com.android.launcher"
printf '2\n' >"$FAKE/sr_die"
run record 100 -- back
check "two early exits with the screen on: exit 1, action not run, screen not blamed" '[[ $RC -eq 1 && "$ERR" == *"the screen was on and unlocked: rerun the record"* && "$ERR" != *"must be on"* && "$ERR" == *"screenrecord: ERROR: screenrecord failed (exit 235)"* ]] && ! logged "KEYCODE_BACK"'
fresh "com.android.launcher"
printf '2\n' >"$FAKE/sr_die"
printf '  mWakefulness=Dozing\n' >"$FAKE/power"
run record 100 -- back
check "screen off: the hint says it is off and to wake" '[[ $RC -eq 1 && "$ERR" == *"the screen must be on and unlocked: the screen is off, run device.sh wake"* ]]'
fresh "com.android.launcher"
printf '2\n' >"$FAKE/sr_die"
touch "$FAKE/locked"
run record 100 -- back
check "screen locked: the hint says it is locked and to wake" '[[ $RC -eq 1 && "$ERR" == *"the screen is locked, run device.sh wake"* ]]'

fresh "com.android.launcher"
VIDEO_S=short
printf '1\n' >"$FAKE/sr_die"
run record 100 -- back
record_frame_checks "record after one early exit"
check "one early exit is retried once and says so" '[[ "$ERR" == *"screenrecord exited before the action; retrying once"* && "$(grep -c "screenrecord --time-limit" "$FAKE/log")" -eq 2 ]]'

fresh "com.android.launcher"
printf '2\n' >"$FAKE/busy"
run record 100 -- back
check "a busy screenrecord is waited for, then the run starts quietly" '[[ $RC -eq 0 && "$ERR" != *"still running"* && "$(grep -c "pidof screenrecord" "$FAKE/log")" -ge 3 ]]'
fresh "com.android.launcher"
printf '1000000\n' >"$FAKE/busy"
run record 100 -- back
check "a screenrecord still running after 3 s is named and the run goes on" '[[ $RC -eq 0 && "$ERR" == *"still running after 3 s; starting anyway"* ]]'

# 16. hold keeps the phone with its display off; wake and sleep leave a held phone alone; release ends it.
holder() { cat "$T/state/hold.pid" 2>/dev/null; }
fresh "" 60000
run hold
held_pid="$(holder)"
check "hold starts scrcpy with the display off and a 3 h limit" '[[ $RC -eq 0 && "$OUT" == *"held: display off"* ]] && grep -q -- "--turn-screen-off --stay-awake --time-limit=10800" "$FAKE/scrcpy.log" && kill -0 "$held_pid"'
check "hold leaves the screen timeout and stay-on alone" '! logged "settings put" && ! logged "svc power"'
: >"$FAKE/log"
run wake
check "wake during a hold changes no setting" '[[ $RC -eq 0 && "$OUT" == *"(held: display off)"* ]] && ! logged "settings put|svc power|input (keyevent|tap|text|swipe)"'
run sleep
check "sleep during a hold keeps it" '[[ $RC -eq 0 && "$OUT" == held:* ]] && ! logged "settings put|svc power" && kill -0 "$held_pid"'
run hold
check "a second hold starts no second scrcpy" '[[ $RC -eq 0 && "$OUT" == "already held"* && "$(holder)" == "$held_pid" && $(grep -c . "$FAKE/scrcpy.log") -eq 1 ]]'
run release
check "release ends scrcpy and puts the phone to sleep" '[[ $RC -eq 0 && -z "$(holder)" ]] && ! kill -0 "$held_pid" 2>/dev/null && logged "svc power stayon false" && logged "KEYCODE_SLEEP"'
# orient and wait (PRO-394): landscape rotation 1, portrait rotation 2; wait takes 1-60 s and prints nothing.
echo 1 >"$FAKE/rotation"
run orient
check "orient prints landscape with its rotation" '[[ $RC -eq 0 && "$OUT" == "orientation=landscape rotation=1" ]]'
echo 2 >"$FAKE/rotation"
run orient
check "orient reads rotation 2 as portrait" '[[ $RC -eq 0 && "$OUT" == "orientation=portrait rotation=2" ]]'
run wake
check "wake ends with the orientation line" '[[ $RC -eq 0 && "$(tail -n 1 <<<"$OUT")" == "orientation=portrait rotation=2" ]]'
rm -f "$FAKE/rotation"
run wait 0
check "wait 0 is refused with a usage line and no sleep" '[[ $RC -eq 1 && -z "$OUT" && "$ERR" == *"usage: device.sh wait <seconds> (1-60)"* ]]'
run wait 61
check "wait 61 is refused" '[[ $RC -eq 1 && "$ERR" == *"usage: device.sh wait"* ]]'
run wait 1
check "wait 1 sleeps and prints nothing" '[[ $RC -eq 0 && -z "$OUT" && -z "$ERR" ]]'
# A uiautomator dump that never ends is stopped at PROSTO_UIA_LIMIT and the message names the command (PRO-394).
touch "$FAKE/uia_hang"
export PROSTO_UIA_LIMIT=2
uia_start=$SECONDS
run dock
uia_secs=$((SECONDS - uia_start))
unset PROSTO_UIA_LIMIT
rm -f "$FAKE/uia_hang"
check "a hung uiautomator dump is stopped at its limit and the message names dock" '[[ $RC -eq 1 && "$ERR" == *"dock: uiautomator dump (full) did not finish in 2 s"* && $uia_secs -lt 15 ]]'
: >"$FAKE/log"
run release
check "release with no hold touches nothing" '[[ $RC -eq 0 && "$OUT" == "no hold to release" && ! -s "$FAKE/log" ]]'

# A wake before the hold: its stay-on is cleared first and its timeout is put back.
fresh "" 30000
run wake
check "wake raises the timeout before it narrows stay-on" '[[ $(grep -n "put system screen_off_timeout 1800000" "$FAKE/log" | cut -d: -f1) -lt $(grep -n "svc power stayon usb" "$FAKE/log" | cut -d: -f1) ]]'
: >"$FAKE/log"
run hold 1
check "hold after wake restores the timeout and clears stay-on" '[[ $RC -eq 0 && "$(cat "$FAKE/settings/timeout")" == 30000 && ! -e "$T/state/screen_timeout" ]] && logged "svc power stayon false" && grep -q -- "--time-limit=3600" "$FAKE/scrcpy.log"'

# The phone got locked under a hold: the hold ends, exit 3.
: >"$FAKE/locked"
held_pid="$(holder)"
run wake
check "wake on a locked held phone ends the hold, exit 3" '[[ $RC -eq 3 && "$ERR" == LOCKED:*"device.sh hold"* && -z "$(holder)" ]] && ! kill -0 "$held_pid" 2>/dev/null'
run hold
check "hold on a locked phone exits 3 and starts no scrcpy" '[[ $RC -eq 3 && -z "$(holder)" && $(grep -c . "$FAKE/scrcpy.log") -eq 1 ]]'
run wake
check "wake on a locked phone exits 3" '[[ $RC -eq 3 && "$ERR" == LOCKED:* && "$OUT" != *"awake, unlocked"* ]]'

fresh ""
printf '  mWakefulness=Dozing\n' >"$FAKE/power"
run wake
check "wake never reports a screen that stayed off as awake" '[[ $RC -eq 3 && "$OUT" != *"awake, unlocked"* ]]'

fresh ""
: >"$FAKE/unplugged"
run hold
check "hold without a charger is refused" '[[ $RC -eq 1 && "$ERR" == *"charger"* && ! -e "$FAKE/scrcpy.log" ]]'
fresh ""
: >"$FAKE/scrcpy_fails"
run hold
check "hold reports why scrcpy failed" '[[ $RC -eq 1 && "$ERR" == *"could not connect"* && -z "$(holder)" ]]'

# 22. One phone on USB and Wi-Fi: the USB transport is used (PRO-469); two phones are left to the user.
two_transports() {
    fresh "com.android.launcher"
    printf 'List of devices attached\nadb-X1._adb-tls-connect._tcp\tdevice\nUSB123\tdevice\n' >"$FAKE/devices"
    echo X1 >"$FAKE/serialno_adb-X1._adb-tls-connect._tcp"
    echo "$1" >"$FAKE/serialno_USB123"
}
two_transports X1
ANDROID_SERIAL="" run top
check "one phone on two transports: the USB one is picked" '[[ $RC -eq 0 && "$OUT" == com.android.launcher ]] && logged "^-s USB123 shell getprop"'
two_transports X2
ANDROID_SERIAL="" run top
check "two phones: none is picked for the user" '! [[ -s "$FAKE/serial" ]]'

# 17. kill confirms the pid is gone (PRO-345): a pid that survives the first am kill and dies on the second.
fresh ""
printf '4242\n' >"$FAKE/app_pid"
printf '2\n' >"$FAKE/kill_gone_after"
run kill
check "kill retries am kill until the pid is gone: exit 0, killed line" '[[ $RC -eq 0 && "$OUT" == "killed 4242" && $(grep -c "am kill" "$FAKE/log") -eq 2 ]]'
# A pid that never dies: exit 1 with one error line, no killed line.
fresh ""
printf '4242\n' >"$FAKE/app_pid"
run kill
check "kill with a pid that never dies: one error line, exit 1" '[[ $RC -eq 1 && "$OUT" != *killed* && $(printf "%s\n" "$ERR" | grep -c .) -eq 1 && "$ERR" == *"still running"* ]]'
# No app running: am kill runs once, as before, and exits 0 with no killed line.
fresh ""
run kill
check "kill with no app running runs am kill once, exit 0" '[[ $RC -eq 0 && "$OUT" != killed* && $(grep -c "am kill" "$FAKE/log") -eq 1 ]]'
# 19. kill with the app in front presses Home first and says so (PRO-365); in the background it does not.
fresh "com.jestk.browser.debug"
printf '4242\n' >"$FAKE/app_pid"
printf '2\n' >"$FAKE/kill_gone_after"
run kill
check "kill in front: Home pressed, one stderr line, killed, exit 0" '[[ $RC -eq 0 && "$OUT" == "killed 4242" && "$ERR" == *"was in front; pressed Home first"* && $(printf "%s\n" "$ERR" | grep -c .) -eq 1 ]] && logged "input keyevent KEYCODE_HOME"'
fresh "com.android.launcher"
printf '4242\n' >"$FAKE/app_pid"
printf '2\n' >"$FAKE/kill_gone_after"
run kill
check "kill in background: no Home, no stderr line, exit 0" '[[ $RC -eq 0 && -z "$ERR" ]] && ! logged "KEYCODE_HOME"'

# 20. type waits for the keyboard (PRO-367): shown = no warning; never shown = types anyway with a warning.
fresh ""
printf 'true\n' >"$FAKE/ime"
run type abc
check "type with the keyboard shown: no warning, text sent" '[[ $RC -eq 0 && -z "$ERR" ]] && logged "input text .abc."'
fresh ""
run type abc
check "type with no keyboard: warns after the wait, still types, exit 0" '[[ $RC -eq 0 && "$ERR" == *"keyboard is not shown after 1.5 s; typing anyway"* ]] && logged "input text .abc."'

# 21. ui never prints nothing with exit 0 while the debug app is in the dump (PRO-371).
fresh ""
printf '%s\n' '<?xml version="1.0"?><hierarchy rotation="0"><node index="0" text="" resource-id="" class="android.widget.FrameLayout" package="com.jestk.browser.debug" content-desc="" bounds="[0,0][1080,2400]"></node></hierarchy>' >"$FAKE/uidump"
run ui
check "ui with the app in the dump and no labelled node: exit 1 with the message, 3 dumps" '[[ $RC -eq 1 && -z "$OUT" && "$ERR" == *"ui: no labelled nodes in the dump (the screen may still be animating)"* && $(grep -c "uiautomator dump" "$FAKE/log") -eq 3 ]]'
fresh ""
printf '%s\n' '<?xml version="1.0"?><hierarchy rotation="0"><node index="0" text="Search" resource-id="" class="android.widget.TextView" package="com.jestk.browser.debug" content-desc="" bounds="[0,0][100,100]"></node></hierarchy>' >"$FAKE/uidump"
run ui --compressed
check "ui --compressed with a labelled node: prints it, exit 0" '[[ $RC -eq 0 && "$OUT" == *"Search"* ]]'

# 18. js with no server on its port (PRO-345): one cdp line, exit non-zero, no Node stack, within ~4 s.
cdp_port="$(python3 -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])')"
cdp_start=$SECONDS
cdp_rc=0
node "$HERE/cdp_eval.mjs" "https://example.com/" "document.readyState" "$cdp_port" >"$T/cdp_out" 2>"$T/cdp_err" || cdp_rc=$?
cdp_secs=$(( SECONDS - cdp_start ))
CDP_ERR="$(cat "$T/cdp_err")"
check "cdp_eval with a closed port: one cdp line, non-zero exit, no stack, within 4 s" '[[ $cdp_rc -ne 0 && $(grep -c . "$T/cdp_err") -eq 1 && "$CDP_ERR" == cdp:* && "$CDP_ERR" != *"    at "* && $cdp_secs -le 4 ]]'

# 22. Saved values are per device (PRO-481): a sleep on the phone never writes what an emulator's wake saved.
fresh "" 15000
ANDROID_SERIAL=emulator-5580 run wake
printf '%s\n' 600000 >"$FAKE/settings/timeout"
printf '%s\n' HW123 >"$FAKE/serialno_USB123"
ANDROID_SERIAL=USB123 run sleep
check "sleep on another device restores nothing saved by the emulator" '[[ $RC -eq 0 && "$OUT" == "no saved screen timeout"* && "$(cat "$FAKE/settings/timeout")" == 600000 && -s "$T/state/emulator-5580/screen_timeout" ]]'
ANDROID_SERIAL=emulator-5580 run sleep
check "sleep on the emulator restores its own value" '[[ $RC -eq 0 && "$(cat "$FAKE/settings/timeout")" == 15000 && ! -e "$T/state/emulator-5580/screen_timeout" ]]'

# 23. The install stamp belongs to one device and one install (APP-589).
fresh ""
wifi="adb-X1._adb-tls-connect._tcp"
echo X1 | tee "$FAKE/serialno_USB123" >"$FAKE/serialno_$wifi"
echo "2026-12-22 10:00:00" | tee "$FAKE/updated_USB123" "$FAKE/updated_$wifi" >"$FAKE/updated_emulator-5580"
stamp="$(source "$HERE/lib/install_stamp.sh" && install_stamp_state "$HERE/..")"
printf '%s\ninstalled=2026-12-22 10:00:00\n' "$stamp" >"$T/shots/installed-emulator-5580.txt"
ANDROID_SERIAL=emulator-5580 run install
check "install skips the device that has the build" '[[ $RC -eq 0 && "$ERR" == *"is current; skipping"* ]]'
ANDROID_SERIAL=USB123 run visible
check "the emulator's stamp does not speak for the phone" '[[ "$ERR" == *"no install recorded for X1"* ]]'
mv "$T/shots/installed-emulator-5580.txt" "$T/shots/installed-X1.txt"
ANDROID_SERIAL=USB123 run install
check "install over USB finds the phone's stamp" '[[ $RC -eq 0 && "$ERR" == *"is current; skipping"* ]]'
ANDROID_SERIAL=$wifi run install
check "install over Wi-Fi finds the same stamp" '[[ $RC -eq 0 && "$ERR" == *"is current; skipping"* ]]'
echo "2026-12-22 11:00:00" >"$FAKE/updated_USB123"
ANDROID_SERIAL=USB123 run visible
check "a build installed by something else is not taken for this checkout's" '[[ "$ERR" == *"not the build this checkout installed"* ]]'

if [[ $fails -eq 0 ]]; then
    echo "==> device_guard: all checks passed"
else
    echo "==> device_guard: $fails check(s) failed"
    exit 1
fi
