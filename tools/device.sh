#!/usr/bin/env bash
# One-word device commands for checking Prosto on a phone over adb. Output is short text, so a
# check costs a few lines instead of a screenshot.
#
#   tools/device.sh wake            wake the screen, keep it on over USB, fail if the phone is locked; prints
#                                   the animator duration scale (1 (unset) when never set); warns when the
#                                   timeout is already 1800000 with nothing saved (the original is unknown).
#                                   Ends with "orientation=portrait|landscape rotation=<n>" (PRO-394).
#                                   During a hold it only checks the phone and changes no setting
#   tools/device.sh sleep           restore the normal screen timeout (undoes "wake"); warns, and leaves the
#                                   setting alone, when the saved (or current, when nothing is saved) value is 1800000.
#                                   Does not end a hold
#   tools/device.sh hold [hours]    keep the unlocked phone awake with its display off (scrcpy; needs a
#                                   charger) for up to [hours] (default 3), across wake/sleep and sessions
#   tools/device.sh release         end the hold and put the phone to sleep
#   tools/device.sh fps [seconds]   frame rate of the debug app over a window (default 10 s): UI frames/s
#                                   (judge by this one) and the gfxinfo total, which also counts WebView
#                                   render-thread frames. Check battery saver first (wake warns about it).
#                                   Not a sleep: use "wait <seconds>" for that (PRO-394)
#   tools/device.sh wait <seconds>  sleep 1-60 s and print nothing: the plain wait for a timed read
#   tools/device.sh orient          "orientation=portrait|landscape rotation=<n>" from the input service
#                                   (rotation 0 and 2 are portrait, 1 and 3 landscape); for the phone as it is
#   tools/device.sh install [--force]  build and install the debug app (retries once); records the
#                                   build in build/device/installed-<device>.txt, which later commands
#                                   check. Skipped when that stamp matches the tree and the install time
#                                   on the device (one stamp per device, a phone's is the same over USB
#                                   and Wi-Fi; APP-589);
#                                   --force builds anyway
#   tools/device.sh start | stop    launch from the launcher | force-stop
#   tools/device.sh kill            kill the process in the background (simulates process death); with the
#                                   app in front it presses Home first and says so on stderr (PRO-365)
#   tools/device.sh reset           wipe the app's data (tabs, settings) and pre-grant notifications
#   tools/device.sh perms reset [perm...]  revoke runtime permissions and clear their "don't ask again"
#                                   flags (default CAMERA RECORD_AUDIO; names without android.permission.)
#   tools/device.sh open <url>      open a link the way another app does (ACTION_VIEW). The app reuses a tab that
#                                   already shows the same URL (it does not open a second one; PRO-407)
#   tools/device.sh caller          open Settings on its main page: a stand-in for "the app the link came from"
#   tools/device.sh back | home     press Back | Home
#   tools/device.sh enter           press Enter (KEYCODE_ENTER). A loaded page may receive it (PRO-397: it
#                                   focused the page's first link, while the keyboard's own Go key submitted),
#                                   so checks that read page focus submit with "open" or the keyboard's own key
#   tools/device.sh tap <x> <y>     tap at device pixels
#   tools/device.sh tap <url-prefix> <css-selector>
#                                   scroll the first match into view, then tap its centre with a real
#                                   touch (the page sees a user gesture); matches whose centre is covered
#                                   by another element are skipped; fails when nothing matches or the
#                                   centre is still off screen. The WebView's bounds come from
#                                   `dumpsys activity` (uiautomator is the fallback). A native overlay over
#                                   the centre (the dock, the "Group N tabs" pill) is scrolled clear of, or
#                                   the tap fails naming it (PRO-166)
#   tools/device.sh taps x1,y1 x2,y2 ...   rapid taps at device pixels, sent in ONE adb shell call
#                                   (no round trip between taps; every pair is validated first)
#   tools/device.sh ui [--compressed] [--native]  labelled UI nodes on screen: text | content-desc | bounds;
#                                   checkable nodes (switches) add " | checked=true|false"; a native node with a
#                                   Compose test tag adds " | id=<tag>" (PRO-253) and is listed even without a
#                                   label. Only the dock's tags are available (the dock is the only view that
#                                   sets them, e.g. dock_add_tab_button). Plain = full view
#                                   tree; --compressed = what TalkBack-style services see (accessibility checks);
#                                   --native drops the nodes inside a WebView (page content), so only the dock,
#                                   pills and prompts remain (PRO-186). When the debug app is in the dump but
#                                   no node is labelled, it retries 3 times 0.5 s apart, then exits 1 with
#                                   "no labelled nodes" instead of printing nothing (PRO-371). With --native an
#                                   empty list means the dock is hidden (it auto-hides on a scrolled page): exit 1
#                                   at once with that message, no retry (PRO-407). Nodes with zero
#                                   area or outside the screen are not listed (PRO-394). uiautomator gets 45 s
#                                   (PROSTO_UIA_LIMIT); past that it is stopped (and the phone's uiautomator
#                                   killed) and the command exits 1 naming it
#   tools/device.sh dock            one line: "strip=[l,t][r,b] pill=tab_<id> [l,t][r,b] offset=<n>px
#                                   usable=[l,t][r,b]" (the dock's tab strip, the active pill, pill centre x
#                                   minus strip centre x, and the usable strip area: strip left to the "+"
#                                   button's left, or the whole strip when the "+" button is not in the dump);
#                                   exit 1 with a message when either is not on screen
#   tools/device.sh tapui [--compressed] [--desc] <label>  tap the node whose text or content-desc is exactly
#                                   <label>; exit 1 with a message when it is not on screen (dock tabs scroll
#                                   out of view). When more than one node matches (e.g. a button text "Clear"
#                                   and the omnibox content-desc "Clear") nothing is tapped: exit 1 lists the
#                                   candidates. --desc matches content-desc only (PRO-407): tapui --desc "Clear".
#                                   --compressed reads the same dump as "ui --compressed"
#   tools/device.sh type <text>     type into the focused field (adb input text): printable ASCII only;
#                                   "%" and non-ASCII are refused, nothing is sent. Waits up to 1.5 s for the
#                                   keyboard to show (mInputShown in dumpsys input_method, PRO-367); on timeout
#                                   it types anyway and warns on stderr. The keys pass through the keyboard,
#                                   which in a multiline field may reorder lines and capitalise at random
#                                   (PRO-476): there, type on the on-screen keys instead
#   tools/device.sh swipe <x1> <y1> <x2> <y2> [ms]   swipe at device pixels (default 400 ms)
#   tools/device.sh top             package of the resumed activity
#   tools/device.sh pages           WebView pages over CDP: "visible <url>" or "hidden <url>" (targets with
#                                   an empty URL, stale after Close All, are skipped: PRO-394)
#   tools/device.sh visible         URL of the page that is on screen
#   tools/device.sh tabs            one line per tab: "<tab id> <active|-> <visible|hidden|no-page|ambiguous> <url>"
#                                   (the app's tab table, read with run-as, joined to pages by URL). Two tabs
#                                   or two pages with the same URL print "ambiguous" (PRO-394)
#   tools/device.sh js <url> <js>   run JS in the page whose URL starts with <url>; prints JSON
#                                   (CDP_GESTURE=1: run it as a user gesture). Use js: the worktree
#                                   guard refuses the word eval. eval <url> <js> is the same command.
#                                   Several pages can match: the visible one is used, and stderr says how many
#                                   matched (PRO-394; a warning names a hidden one when only hidden ones match). Waits up to 5 s for the page to
#                                   finish loading first (CDP_WAIT=0 skips the wait; PRO-171)
#   tools/device.sh bounds [n] [interval_ms] [class]  n samples (default 10, 100 ms apart) of the bounds of
#                                   the visible view of <class> (default NestedWebView): "<ms> <l,t,r,b>" or
#                                   "none". <class> is the simple name (NestedWebView) or the fully qualified
#                                   one (com.jestk.browser.engine.NestedWebView). One adb shell call runs them
#                                   all (PRO-169)
#   DEVICE_TIMING=1 (any tap/js/bounds command) prints each adb or CDP step's time to stderr (PRO-170)
#   tools/device.sh serve [stop]    serve tools/fixtures/adblock/ to the phone at http://127.0.0.1:8765/
#                                   (adb reverse; loopback needs no HTTP warning); "stop" ends it
#   tools/device.sh pill-timeout <ms>|reset   hold undo pills for <ms> (Android's interactive and
#                                   non-interactive accessibility timeouts, both saved once); reset,
#                                   or sleep, puts the saved values back
#   tools/device.sh secure off|on   debug build: off lets shot capture incognito tabs (FLAG_SECURE is on
#                                   by default and persists across restarts); turn it back on with "on"
#   tools/device.sh log [-i] <regex> [n]  last n (default 20) logcat lines matching regex (-i: ignore case)
#   tools/device.sh clearlog        clear logcat
#   tools/device.sh shot [name]     screenshot, downscaled to 540px wide; prints the PNG path. name: letters,
#                                   digits, . _ - only, not starting with - or . (PRO-298); default "shot"
#   tools/device.sh record <ms> -- <subcommand> [args]
#                                   screen recording (screenrecord, 540px wide) while the subcommand runs, for
#                                   animations of 200-300 ms that shot is too slow for. Frames are taken around
#                                   the END of the subcommand (where tap/taps deliver the touch): from 400 ms
#                                   before it ends to <ms> after, every ~33 ms, 360px wide, in
#                                   build/device/record-<stamp>/ (needs ffmpeg: brew install ffmpeg). Keeps
#                                   build/device/record-<stamp>.mp4. The recording is kept when the
#                                   subcommand fails (exit status = its status). Only non-empty frames are listed
#                                   and counted (PRO-278). screenrecord writes a frame only when the screen
#                                   changes, so a planned frame after the last video frame (and within the cap)
#                                   repeats that last frame (PRO-299); the summary says how many. When the user's
#                                   own install is in front after the action, the recording is stopped and
#                                   deleted: no mp4, no frames, exit 5. No frame at all (no ffmpeg, or no
#                                   decodable frame): the mp4 is kept and it exits 6
#
# Exit codes: 2 = PROSTO_PKG is the user's own install, 3 = phone locked (wake, hold), 4 = BLOCKED, adb sees
# no device at all (reconnect or re-pair), 5 = BLOCKED: the user's own install (com.jestk.browser) is in
# the foreground, so the commands that read or touch the screen (tap, taps, tapui, type, enter, swipe,
# back, ui, dock, shot, record) send nothing and read nothing: run device.sh home, then report BLOCKED.
# 6 = record produced no frames (no ffmpeg, no decodable frame, or an ffmpeg/ffprobe error whose last lines
# are printed; the mp4 is kept); a failing
# recorded subcommand exits with its own status instead.
# PROSTO_PKG picks the package (default com.jestk.browser.debug), ANDROID_SERIAL the device.
# Every adb call is bounded (tools/lib/device_adb.sh): 20 s by default, ADB_LIMIT=<s> overrides one call; an
# adb that gives no answer in time prints "adb: no answer in N s" (or BLOCKED: no device for get-state, 10 s).
# PROSTO_ALLOW_MAIN_APP=1 turns the foreground guard (exit 5) off. PROSTO_STATE_DIR and PROSTO_SHOT_DIR
# move the saved state and the screenshot folder (the tests use temporary folders). Saved values and the
# hold are kept in one folder per device under it (PRO-481).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PKG="${PROSTO_PKG:-com.jestk.browser.debug}"
MAIN_APP="com.jestk.browser"
ACTIVITY="com.jestk.browser.ui.MainActivity"
# Not 9222: a desktop Chrome started with --remote-debugging-port holds it, and the page
# checks would then read the desktop browser (or nothing) instead of the phone.
CDP_PORT="${PROSTO_CDP_PORT:-9333}"
SHOT_DIR="${PROSTO_SHOT_DIR:-$ROOT/build/device}"
# Saved user settings (screen timeout, undo-pill timeout) live in the git common dir, so every worktree
# sees the same saved value and a wake in one checkout cannot save another checkout's wake value (PRO-186).
# A command that reads or writes them narrows the folder to its device (device_state_select).
STATE_DIR="${PROSTO_STATE_DIR:-$(cd "$ROOT" && cd "$(git rev-parse --git-common-dir)" && pwd)/device-state}" || STATE_DIR="$SHOT_DIR/state"

if [[ "$PKG" == "$MAIN_APP" && "${PROSTO_ALLOW_MAIN_APP:-0}" != "1" ]]; then
    echo "Refusing to drive com.jestk.browser (the user's own install). Use the debug build." >&2
    exit 2
fi

die() { echo "$*" >&2; exit 1; }

# Records the installed build and warns when the working tree is newer (see the helper).
# shellcheck source=lib/install_stamp.sh
source "$ROOT/tools/lib/install_stamp.sh"
# Defines adb with a time limit (PRO-407): every adb call below is bounded (ADB_LIMIT, default 20 s).
# shellcheck source=lib/device_adb.sh
source "$ROOT/tools/lib/device_adb.sh"

# Captured first: under pipefail a "grep -q" that exits early makes adb fail (SIGPIPE) and reads as unlocked.
is_locked() {
    local window
    window="$(adb shell dumpsys window 2>/dev/null || true)"
    [[ "$window" == *"isKeyguardShowing=true"* ]]
}

# Prints off (mWakefulness is not Awake), locked (the keyguard shows) or on (PRO-302).
screen_state() {
    local power
    power="$(adb shell dumpsys power 2>/dev/null || true)"
    if [[ "$power" != *"mWakefulness=Awake"* ]]; then
        echo off
    elif is_locked; then
        echo locked
    else
        echo on
    fi
}

# The reason a recording could not start or finish: the screen is blamed only when it is off or locked.
screen_hint() {
    case "$(screen_state)" in
        off) echo "the screen must be on and unlocked: the screen is off, run device.sh wake" ;;
        locked) echo "the screen must be on and unlocked: the screen is locked, run device.sh wake" ;;
        *) echo "the screen was on and unlocked: rerun the record" ;;
    esac
}

# Waits up to 3 s for a previous screenrecord to end (PRO-302); then starts anyway and says so.
record_wait_for_recorder() {
    local deadline busy
    deadline=$(( $(python3 "$ROOT/tools/device_record.py" now) + 3000 ))
    while true; do
        busy="$(adb shell pidof screenrecord 2>/dev/null || true)"
        [[ -n "${busy//[[:space:]]/}" ]] || return 0
        if [[ $(python3 "$ROOT/tools/device_record.py" now) -ge $deadline ]]; then
            echo "record: a previous screenrecord (pid $busy) is still running after 3 s; starting anyway" >&2
            return 0
        fi
        sleep 0.2
    done
}

# Starts screenrecord into the local log; true when it is still alive 0.3 s later. Sets record_start and record_pid.
record_start_screenrecord() {
    record_start="$(python3 "$ROOT/tools/device_record.py" now)"
    ADB_LIMIT=$((record_limit + 30)) adb shell screenrecord --time-limit "$record_limit" --size "$record_size" "$record_remote" >"$record_srlog" 2>&1 &
    record_pid=$!
    sleep 0.3
    kill -0 "$record_pid" 2>/dev/null
}

# Exits 4 with one BLOCKED line when adb sees no device at all (unplugged, or wireless debugging
# dropped), so "gone" is not mistaken for "locked" (exit 3). Other adb errors (more than one device,
# offline, unauthorized) are left to the command, which reports them itself. An adb that gives no answer
# within 10 s (the adb server or the phone hangs) is the same BLOCKED line, not a silent pass (PRO-407).
require_device() {
    local err status=0
    err="$(ADB_LIMIT=10 adb get-state 2>&1 >/dev/null)" || status=$?
    if [[ "$err" == *"more than one device"* ]]; then
        adb_pick_transport
        if [[ -n "${ANDROID_SERIAL:-}" ]]; then return 0; fi
    fi
    if [[ $status -eq 0 ]]; then
        return 0
    fi
    if [[ "$err" == *"no devices/emulators found"* || $status -eq 124 ]]; then
        echo "BLOCKED: no device (adb devices is empty: reconnect USB or re-pair wireless debugging)" >&2
        exit 4
    fi
    return 0
}

# Package of the resumed activity (prints nothing when the dump names none).
foreground_package() {
    adb shell dumpsys activity activities | grep -m1 -E "ResumedActivity[=:] *ActivityRecord" | sed -E 's/.* ([a-zA-Z0-9_.]+)\/.*/\1/'
}

# Exits 5 with one BLOCKED line when the user's own install is in the foreground (PRO-267): a check
# must not read or drive it. Only the whole name counts: com.jestk.browser.debug passes, and so does
# any other app or an empty read (Settings and other apps are part of the checks).
refuse_main_app() {
    main_app_in_front && {
        echo "BLOCKED: the user's own app ($MAIN_APP) is in the foreground: run tools/device.sh home first, then report BLOCKED" >&2
        exit 5
    }
    return 0
}

# True when the user's own install is the resumed activity (the read failing counts as not in front).
# PROSTO_ALLOW_MAIN_APP=1 turns the check off without reading the phone.
main_app_in_front() {
    [[ "${PROSTO_ALLOW_MAIN_APP:-0}" != "1" ]] || return 1
    local fg
    fg="$(foreground_package 2>/dev/null)" || fg=""
    [[ "$fg" == "$MAIN_APP" ]]
}

# Quotes a value for the device shell, which re-parses the command line: "(", "&", "?" and
# spaces in URLs would break it otherwise.
# The replacement is held in a variable: written inline, bash 3.2 (macOS) keeps its backslashes.
device_quote() { local q="'\\''"; printf "'%s'" "${1//\'/$q}"; }

# The one place that runs uiautomator dump. ui_dump_try <full|compressed> sets UI_DUMP to the XML and
# returns 0 when it holds a <hierarchy>. Otherwise it returns 1 with UI_DUMP_PROBLEM saying why, with
# uiautomator's exit status and its stderr (trimmed; a tall page makes it return nothing, PRO-148).
# --compressed keeps only the views that accessibility services see.
# uiautomator gets UIA_LIMIT seconds (PRO-394): a long WebView page can keep it running for minutes, past the
# caller's Bash timeout. uia_run <out> <err> <cmd...> runs it in the background and kills it at the limit
# (macOS has no timeout(1); dumpsys_job runs the same way). Returns 124 when it had to kill it.
UIA_LIMIT="${PROSTO_UIA_LIMIT:-45}"
uia_run() {
    local out="$1" err="$2" job i=0
    shift 2
    "$@" >"$out" 2>"$err" &
    job=$!
    while kill -0 "$job" 2>/dev/null; do
        if (( i >= UIA_LIMIT * 2 )); then
            kill "$job" 2>/dev/null || true
            wait "$job" 2>/dev/null || true
            # Killing the client leaves uiautomator running on the phone (PRO-407); its error is not a result.
            adb shell pkill -f uiautomator >/dev/null 2>&1 || true
            return 124
        fi
        sleep 0.5
        i=$((i + 1))
    done
    wait "$job"
}

# Not run inside $(...): the globals must reach the caller.
ui_dump_try() {
    local mode="$1" errfile outfile raw status=0 err
    local -a args=(uiautomator dump /dev/tty)
    [[ "$mode" == compressed ]] && args=(uiautomator dump --compressed /dev/tty)
    errfile="$(mktemp)"
    outfile="$(mktemp)"
    ADB_LIMIT=$((UIA_LIMIT + 5)) uia_run "$outfile" "$errfile" adb exec-out "${args[@]}" || status=$?
    raw="$(cat "$outfile")"
    err="$(tr '\r\n' '  ' < "$errfile" | sed -E 's/ +/ /g; s/^ //; s/ $//')"
    rm -f "$errfile" "$outfile"
    UI_DUMP="$(printf '%s\n' "$raw" | sed 's/UI hierchary dumped to.*//')"
    UI_DUMP_PROBLEM=""
    if [[ $status -eq 124 ]]; then
        UI_DUMP=""
        UI_DUMP_PROBLEM="uiautomator dump ($mode) did not finish in ${UIA_LIMIT} s and was stopped (a very long page)"
        return 1
    fi
    [[ "$UI_DUMP" == *"<hierarchy"* ]] && return 0
    local detail="exit $status, stderr was empty"
    [[ -n "$err" ]] && detail="exit $status, stderr: $err"
    if [[ -z "${UI_DUMP//[[:space:]]/}" ]]; then
        UI_DUMP_PROBLEM="uiautomator dump returned nothing ($detail)"
    else
        # Show what uiautomator printed instead (first 150 chars, newlines flattened).
        local said
        said="$(printf '%s' "$UI_DUMP" | tr '\r\n' '  ' | sed -E 's/ +/ /g; s/^ //; s/ $//' | cut -c1-150)"
        UI_DUMP_PROBLEM="uiautomator dump did not return a UI hierarchy ($detail; stdout: $said)"
    fi
    return 1
}

# Prints the UI dump for command $1 (mode: full, the default, or compressed), or dies with
# "<command>: <reason>" (see ui_dump_try). Capturing first keeps these failures apart from "label not on screen".
# Right after a start the window may not be ready: uiautomator says "null root node", so that one is retried (PRO-315).
ui_dump_or_die() {
    local tries=1
    while ! ui_dump_try "${2:-full}"; do
        [[ "$UI_DUMP_PROBLEM" == *"null root node"* && $tries -lt 3 ]] || die "$1: $UI_DUMP_PROBLEM"
        tries=$((tries + 1))
        sleep 0.5
    done
    # With the screen off the dump holds only SystemUI and "ui" printed nothing (PRO-319). System dialogs
    # on a screen that is on stay readable.
    if [[ "$UI_DUMP" != *"package=\"$PKG\""* ]]; then
        case "$(screen_state)" in
            off) die "$1: the screen is off; run device.sh wake" ;;
            locked) die "$1: the phone is locked; ask the user to unlock it" ;;
        esac
    fi
    printf '%s\n' "$UI_DUMP"
}

pid() { adb shell pidof "$PKG" | tr -d '\r'; }

# kill_app: am kill, then waits up to 5 s for the pid to go (PRO-345). Android kills only a cached process,
# which takes a moment after home, so a surviving pid is retried; one that never dies fails the command.
# With no app running it runs am kill once, as before.
kill_app() {
    local before p i
    before="$(pid || true)"
    if [[ -z "$before" ]]; then
        adb shell am kill "$PKG"
        return
    fi
    for i in 1 2 3 4 5 6 7 8 9 10; do
        adb shell am kill "$PKG" >/dev/null 2>&1 || true
        sleep 0.5
        p="$(pid || true)"
        if ! grep -qw "$before" <<<"$p"; then
            echo "killed $before"
            return 0
        fi
    done
    die "kill: pid $before of $PKG is still running after 5 s; run device.sh kill again"
}

# now_ms prints the wall clock in milliseconds (macOS date has no %N).
now_ms() { python3 -c 'import time; print(int(time.time() * 1000))'; }

# ime_shown: true when the system reports the keyboard on screen. mInputShown is in the system input method
# service's visibility state (read on this phone, PRO-367: false while no keyboard is up). The grep runs on the
# phone, so only one line crosses adb.
ime_shown() {
    local state
    state="$(adb shell "dumpsys input_method | grep -m1 mInputShown=" 2>/dev/null || true)"
    [[ "$state" == *"mInputShown=true"* ]]
}

# wait_ime_ready: polls ime_shown for up to 1.5 s (PRO-367); returns 1 when the keyboard never shows.
wait_ime_ready() {
    local deadline=$(( $(now_ms) + 1500 ))
    while :; do
        ime_shown && return 0
        (( $(now_ms) >= deadline )) && return 1
        sleep 0.25
    done
}

# orientation_line prints "orientation=portrait|landscape rotation=<n>" from the input service (PRO-394): its
# SurfaceOrientation line, or the "Viewport INTERNAL ... orientation=<n>" line (the phone the check ran on has no
# SurfaceOrientation). The grep runs on the phone. Rotations 0 and 2 are portrait, 1 and 3 landscape. It returns 1
# and prints "orientation=unknown" when the phone reports no rotation.
orientation_line() {
    local rot
    rot="$(adb shell "dumpsys input | grep -m1 -E 'SurfaceOrientation|Viewport INTERNAL'" 2>/dev/null | tr -d '\r' \
        | sed -n -E 's/.*(SurfaceOrientation: |orientation=)([0-3]).*/\2/p' || true)"
    case "$rot" in
        0|2) echo "orientation=portrait rotation=$rot" ;;
        1|3) echo "orientation=landscape rotation=$rot" ;;
        *) echo "orientation=unknown"; return 1 ;;
    esac
}

# timed <label> <command...> runs the command and returns its status. With DEVICE_TIMING=1 it also prints
# "timing: <label> <ms>" to stderr (PRO-170). Stdout passes through, so $(...) and redirections still work.
timed() {
    local label="$1" started status=0
    shift
    if [[ "${DEVICE_TIMING:-0}" != 1 ]]; then
        "$@" || status=$?
        return "$status"
    fi
    started="$(now_ms)"
    "$@" || status=$?
    echo "timing: $label $(( $(now_ms) - started )) ms" >&2
    return "$status"
}

forward_cdp() {
    local p
    # pidof exits 1 when the app is not running; under set -e that would end the script silently (PRO-151).
    p="$(pid || true)"
    [[ -n "$p" ]] || die "App $PKG is not running"
    adb forward "tcp:$CDP_PORT" "localabstract:webview_devtools_remote_$p" >/dev/null 2>&1 \
        || die "cannot forward CDP to port $CDP_PORT (in use: lsof -nP -iTCP:$CDP_PORT); set PROSTO_CDP_PORT"
}

# Lists the WebView pages over CDP. Dies with one line when CDP gives no JSON (app not running,
# phone locked): the python step exits 1 without a traceback when the body is not a JSON list.
pages() {
    local body
    forward_cdp
    body="$(curl -s --max-time 5 "http://127.0.0.1:$CDP_PORT/json/list" || true)"
    printf '%s' "$body" | python3 -c '
import json, sys
try:
    targets = json.load(sys.stdin)
except ValueError:
    sys.exit(1)
if not isinstance(targets, list):
    sys.exit(1)
printed = 0
for target in targets:
    # An empty URL is a stale target (seen after Close All, PRO-394): it is not a page the user can see.
    if target.get("type") != "page" or not target.get("url"):
        continue
    try:
        info = json.loads(target.get("description") or "{}")
    except ValueError:
        info = {}
    shown = info.get("visible") and info.get("attached")
    print(("visible " if shown else "hidden  ") + target.get("url", ""))
    printed += 1
# A list with no page target is a failure too: callers must not see an empty result with exit 0.
sys.exit(0 if printed else 1)
' || die "no WebView page found (is the app running and the phone unlocked?)"
}

# tabs_listing: one line per tab of the debug app joined to its WebView page by URL (PRO-394, device_tabs.py).
# The Room database is copied off the phone with run-as (debug build only), with its -wal and -shm, into a
# temp folder, so sqlite3 on the host reads the committed tabs. Dies when the database cannot be read.
tabs_listing() {
    local dir pages_out status=0 db="jestk_browser.db" suffix
    pages_out="$(pages)" || exit 1
    dir="$(mktemp -d)"
    for suffix in "" -wal -shm; do
        adb exec-out run-as "$PKG" cat "databases/$db$suffix" > "$dir/$db$suffix" 2>/dev/null || true
    done
    if [[ -s "$dir/$db" ]]; then
        printf '%s\n' "$pages_out" | python3 "$ROOT/tools/device_tabs.py" "$dir/$db" || status=$?
    else
        status=1
        echo "tabs: cannot read $db of $PKG (run-as needs the debug build, and the app must be installed)" >&2
    fi
    rm -rf "$dir"
    return "$status"
}

# Writes the activity's view hierarchy to $TAP_TMP/dumpsys; tap_selector runs it in the background (PRO-170).
# A failure leaves an empty file, and the WebView lookup then falls back to uiautomator.
dumpsys_job() {
    timed dumpsys adb shell "dumpsys activity $PKG/$ACTIVITY" 2>/dev/null > "$TAP_TMP/dumpsys.raw" || true
    tr -d '\r' < "$TAP_TMP/dumpsys.raw" > "$TAP_TMP/dumpsys"
}

# Reads the compressed uiautomator dump (the dock and the pills, PRO-166) only when device row $1 is in the
# WebView's bottom band (tap_overlays.py band, PRO-170). Uses the caller's locals wv, uia_xml, uia_checked.
read_uia_if_band() {
    [[ "$uia_checked" == 0 ]] || return 0
    python3 "$ROOT/tools/tap_overlays.py" band "$wv" "$1" || return 0
    uia_checked=1
    if timed uiautomator ui_dump_try compressed; then
        uia_xml="$UI_DUMP"
    else
        echo "tap: no UI dump, so native overlays are not checked ($UI_DUMP_PROBLEM)" >&2
    fi
}

# Taps the centre of the first visible element matching <selector> in the page whose URL starts with
# <url>. The page reports the element's CSS rect; the WebView's bounds on screen map CSS pixels to
# device pixels (x = left + cssX * dpr). adb sends a real touch, so the page sees a user gesture.
tap_selector() {
    local url="$1" selector="$2" sel_json js page before wv xy first tap_x tap_y verdict_line scroll_dy label index moved_verdict
    local dumpsys_pid uia_xml="" uia_checked=0
    sel_json="$(python3 -c 'import json, sys; print(json.dumps(sys.argv[1]))' "$selector")"
    # Walks every match and takes the first one that is shown (not display:none or visibility:hidden,
    # non-empty box). It is scrolled into view, then waits one frame, capped at 300 ms so a hidden page
    # cannot hang the tap; its centre must then be inside the viewport. A rejected candidate scrolls the
    # window back to where it was first (nested scrollers are not restored). Returns [cssX, cssY, innerWidth,
    # innerHeight, dpr, skipped], "null" when nothing matches, or {total, selector} when none is shown.
    # Awaited by cdp_eval.mjs (awaitPromise).
    js="(async()=>{const S=$sel_json;const all=[...document.querySelectorAll(S)];if(!all.length)return JSON.stringify(null);const sx=scrollX,sy=scrollY;const frame=()=>Promise.race([new Promise(r=>requestAnimationFrame(()=>r())),new Promise(r=>setTimeout(r,300))]);let skipped=0;for(const e of all){const cs=getComputedStyle(e);if(cs.display==='none'||cs.visibility==='hidden'){skipped++;continue;}const r0=e.getBoundingClientRect();if(!r0.width||!r0.height){skipped++;continue;}e.scrollIntoView({block:'center',inline:'center'});await frame();const b=e.getBoundingClientRect();const cx=b.left+b.width/2,cy=b.top+b.height/2;if(cx<0||cy<0||cx>innerWidth||cy>innerHeight){scrollTo(sx,sy);await frame();skipped++;continue;}const hit=document.elementFromPoint(cx,cy);if(!hit||!(e===hit||e.contains(hit))){scrollTo(sx,sy);await frame();skipped++;continue;}return JSON.stringify([cx,cy,innerWidth,innerHeight,devicePixelRatio,skipped]);}return JSON.stringify({total:all.length,selector:S});})()"
    forward_cdp
    # The temp files outlive this function only until the tap (or a die): the EXIT trap removes them.
    TAP_TMP="$(mktemp -d)"
    trap 'rm -rf "$TAP_TMP"' EXIT
    # dumpsys and the page scan are independent adb and CDP calls, so they run side by side (PRO-170).
    dumpsys_job &
    dumpsys_pid=$!
    page="$(timed cdp node "$ROOT/tools/cdp_eval.mjs" "$url" "$js" "$CDP_PORT")" || die "could not read the page at $url"
    wait "$dumpsys_pid" || true
    # Only the WebView's bounds are needed. The activity's view hierarchy gives them without uiautomator,
    # which returns nothing on a very tall page (PRO-148); uiautomator is the fallback, retried once
    # with --compressed (that drops the page's subtree but keeps the WebView).
    if ! wv="$(python3 "$ROOT/tools/ui_nodes.py" webview-from-dumpsys < "$TAP_TMP/dumpsys" 2>/dev/null)"; then
        if ! timed uiautomator ui_dump_try full; then
            first="$UI_DUMP_PROBLEM"
            timed uiautomator ui_dump_try compressed || die "tap: $UI_DUMP_PROBLEM (full dump: $first; dumpsys found no WebView)"
        fi
        uia_xml="$UI_DUMP"
        uia_checked=1
        wv="$(printf '%s\n' "$uia_xml" | python3 "$ROOT/tools/ui_nodes.py" webview)" || die "no WebView on screen (is the page visible?)"
    fi
    # Compose draws the dock and the pills inside one view, so dumpsys cannot show them: the compressed
    # uiautomator dump is read for them too (PRO-166), but only for a tap in the WebView's bottom band
    # (PRO-170). Without it only the view hierarchy is checked.
    xy="$(python3 "$ROOT/tools/ui_nodes.py" tap-point "$wv" "$page")" || exit 1
    read -r tap_x tap_y <<< "$xy"
    read_uia_if_band "$tap_y"
    verdict_line="$(overlay_verdict "$wv" "$tap_x" "$tap_y")"
    if [[ "$verdict_line" != clear ]]; then
        # Scroll the element so its centre moves into the part of the WebView the overlay leaves clear,
        # then measure it again. Scrolling is one step: a point still covered after it is refused.
        IFS=$'\t' read -r _ scroll_dy label <<< "$verdict_line"
        [[ "$scroll_dy" != "-" ]] || die "tap: $label covers the element, and the WebView has no part clear of it to scroll into"
        index="$(python3 "$ROOT/tools/tap_overlays.py" index "$page")" || die "tap: could not read the chosen match"
        before="$page"
        page="$(timed cdp node "$ROOT/tools/cdp_eval.mjs" "$url" "$(scroll_js "$sel_json" "$index" "$scroll_dy")" "$CDP_PORT")" \
            || die "could not read the page at $url"
        # A scroll that leaves the centre where it was means the page is at its end in that direction.
        # "moved" prints "element no longer in the page" (exit 3) when the element is gone (PRO-186).
        moved_verdict="$(python3 "$ROOT/tools/tap_overlays.py" moved "$before" "$page")" || die "tap: $moved_verdict"
        [[ "$moved_verdict" == moved ]] \
            || die "tap: $label still covers the element and the page cannot scroll further, so it cannot be tapped"
        xy="$(python3 "$ROOT/tools/ui_nodes.py" tap-point "$wv" "$page")" || exit 1
        read -r tap_x tap_y <<< "$xy"
        read_uia_if_band "$tap_y"
        verdict_line="$(overlay_verdict "$wv" "$tap_x" "$tap_y")"
        if [[ "$verdict_line" != clear ]]; then
            IFS=$'\t' read -r _ _ label <<< "$verdict_line"
            die "tap: $label still covers the element after scrolling it into the WebView; it cannot be tapped"
        fi
    fi
    timed input adb shell input tap "$tap_x" "$tap_y"
    echo "tapped $selector at $tap_x,$tap_y"
}

# Prints "clear", or "covered<TAB>scroll-dy<TAB>label" for the device point x y (tap_overlays.py plan).
overlay_verdict() {
    printf '%s\n' "$uia_xml" > "$TAP_TMP/uia.xml"
    python3 "$ROOT/tools/tap_overlays.py" plan "$1" "$2" "$3" "$TAP_TMP/dumpsys" "$TAP_TMP/uia.xml" \
        || die "tap: could not check the native overlays"
}

# The page script that scrolls the match at index $2 by $3 device pixels (down when positive) and
# measures it again, in the same shape as the first script in tap_selector.
scroll_js() {
    local sel_json="$1" index="$2" dy="$3"
    printf '%s' "(async()=>{const e=document.querySelectorAll($sel_json)[$index];if(!e)return JSON.stringify(null);scrollBy(0,$dy/devicePixelRatio);await Promise.race([new Promise(r=>requestAnimationFrame(()=>r())),new Promise(r=>setTimeout(r,300))]);const b=e.getBoundingClientRect();return JSON.stringify([b.left+b.width/2,b.top+b.height/2,innerWidth,innerHeight,devicePixelRatio,$index]);})()"
}

# Narrows STATE_DIR to the connected device, so one device's saved values are never written to another
# (PRO-481). A phone is named by ro.serialno, which is the same over USB and Wi-Fi; an emulator by its
# adb serial. With no device to ask (a dropped phone), the one folder that holds a hold is taken.
device_state_select() {
    local key dir held=()
    key="$(device_key "$(adb get-serialno </dev/null 2>/dev/null || true)" "$(adb shell getprop ro.serialno </dev/null 2>/dev/null | tr -d '\r[:space:]' || true)")"
    if [[ -n "$key" ]]; then
        STATE_DIR="$STATE_DIR/$key"
        return 0
    fi
    for dir in "$STATE_DIR"/*/; do
        if [[ -s "$dir/hold.pid" ]]; then held+=("${dir%/}"); fi
    done
    if (( ${#held[@]} == 1 )); then STATE_DIR="${held[0]}"; fi
}

# release with no hold anywhere asks the phone nothing.
case "${1:-}" in
    wake|sleep|hold|pill-timeout|fps) require_device; device_state_select ;;
    release) if compgen -G "$STATE_DIR/*/hold.pid" >/dev/null; then device_state_select; fi ;;
esac

# The accessibility timeout that holds undo pills on screen (PRO-134). "pill-timeout <ms>" saves the
# current value once, into its own file; "reset" and "sleep" restore it. Written through a temp file,
# like wake's screen timeout, so a failed adb read leaves no empty saved value.
#
# Two settings are held: the interactive one (pills with controls or a swipe) and the non-interactive
# one (PRO-201), each saved in its own file. A pill whose content counts as non-interactive would
# otherwise ignore the hold.
PILL_SAVED="$STATE_DIR/pill_timeout"
PILL_KEY=accessibility_interactive_ui_timeout_ms
PILL_SAVED_NI="$STATE_DIR/pill_timeout_non_interactive"
PILL_KEY_NI=accessibility_non_interactive_ui_timeout_ms

# pill_setting_save_once <saved-file> <key>
pill_setting_save_once() {
    local file="$1" key="$2" now
    if [[ -s "$file" ]]; then
        return 0
    fi
    now="$(adb shell settings get secure "$key" 2>/dev/null | tr -d '\r[:space:]')" || now=""
    if [[ "$now" == "null" || "$now" =~ ^[1-9][0-9]*$ ]]; then
        mkdir -p "$STATE_DIR"
        printf '%s\n' "$now" > "$file.tmp" && mv "$file.tmp" "$file"
    else
        die "could not read $key (adb answered '${now:-nothing}'): nothing changed"
    fi
}

# Saves both settings before either is written, so a failed read changes nothing.
pill_timeout_save_once() {
    pill_setting_save_once "$PILL_SAVED" "$PILL_KEY"
    pill_setting_save_once "$PILL_SAVED_NI" "$PILL_KEY_NI"
}

# pill_setting_restore <saved-file> <key>: puts the saved value back; "null" means the setting was
# unset, so it is deleted. The saved file is removed only after adb succeeds, so a dropped
# connection can retry. Nothing happens when no value was saved.
pill_setting_restore() {
    local file="$1" key="$2" saved
    [[ -s "$file" ]] || return 0
    saved="$(tr -d '[:space:]' < "$file")"
    if [[ "$saved" == "null" ]]; then
        adb shell settings delete secure "$key"
        rm -f "$file"
        echo "$key restored: the setting was unset before, so it is unset again"
    elif [[ "$saved" =~ ^[1-9][0-9]*$ ]]; then
        adb shell settings put secure "$key" "$saved"
        rm -f "$file"
        echo "$key restored: $saved ms"
    else
        rm -f "$file"
        die "saved $key '$saved' is not a number: nothing written (the file is removed)"
    fi
}

pill_timeout_saved() {
    [[ -s "$PILL_SAVED" || -s "$PILL_SAVED_NI" ]]
}

pill_timeout_restore() {
    pill_setting_restore "$PILL_SAVED" "$PILL_KEY"
    pill_setting_restore "$PILL_SAVED_NI" "$PILL_KEY_NI"
}

screen_timeout_restore() {
    local saved_ms
    saved_ms="$(tr -d '[:space:]' < "$STATE_DIR/screen_timeout")"
    # The saved value is removed only after adb succeeds, so a dropped connection can retry.
    # Android answers "null" when the setting was never set: delete it, do not write "null".
    if [[ "$saved_ms" == "null" ]]; then
        adb shell settings delete system screen_off_timeout
        rm -f "$STATE_DIR/screen_timeout"
        echo "normal screen timeout restored: the setting was unset before wake, so it is unset again"
    elif [[ "$saved_ms" == "1800000" ]]; then
        # Only a wake value can be saved this way (wake does not save 1800000): the original is lost.
        # Leave the setting as it is rather than guess a default.
        rm -f "$STATE_DIR/screen_timeout"
        echo "WARN: saved screen timeout is 1800000 ms (the wake value), so the original is unknown: left at 1800000 ms; set it in Settings > Display if needed" >&2
    elif [[ "$saved_ms" =~ ^[1-9][0-9]*$ ]]; then
        adb shell settings put system screen_off_timeout "$saved_ms"
        rm -f "$STATE_DIR/screen_timeout"
        echo "normal screen timeout restored: $saved_ms ms"
    else
        rm -f "$STATE_DIR/screen_timeout"
        echo "saved screen timeout '$saved_ms' is not a positive integer: nothing written (the file is removed)" >&2
        exit 1
    fi
}

# shellcheck source=lib/device_hold.sh
source "$ROOT/tools/lib/device_hold.sh"

cmd="${1:-}"
shift || true
case "$cmd" in
    wake|sleep|hold|install|start|stop|kill|reset|perms|open|caller|back|home|enter|tap|taps|ui|dock|tapui|type|swipe|top|pages|visible|eval|js|serve|secure|log|clearlog|shot|pill-timeout|bounds|fps|record) require_device ;;
esac
case "$cmd" in
    tap|taps|tapui|type|enter|swipe|back|ui|dock|shot|record) refuse_main_app ;;
esac
case "$cmd" in
    open|tap|tapui|eval|js|ui|log|visible|pages) install_stamp_check "$ROOT" "$SHOT_DIR" "$PKG" ;;
esac
case "$cmd" in
    wake)
        if hold_active; then
            # scrcpy keeps the phone up: "stayon usb" would cancel that over Wi-Fi and let it sleep.
            if [[ "$(screen_state)" != on ]]; then
                hold_stop
                hold_locked
            fi
            echo "awake, unlocked (held: display off)"
        else
            mkdir -p "$STATE_DIR"
            # Saved only when no value is saved yet, and the current value is not the wake value already (1800000,
            # set by a wake in this or another checkout: saving it would make sleep "restore" the wake value; PRO-186).
            # Saved only when adb answered with a number or "null" (unset, which sleep deletes again), through
            # a temp file: a failed read leaves no empty file for sleep to report as a saved value.
            if [[ ! -s "$STATE_DIR/screen_timeout" ]]; then
                saved_now="$(adb shell settings get system screen_off_timeout 2>/dev/null | tr -d '\r[:space:]')" || saved_now=""
                if [[ "$saved_now" == "1800000" ]]; then
                    # Already the wake value with nothing saved: the original is unknown, so nothing is saved (PRO-279).
                    echo "WARN: the screen timeout is already 1800000 ms (a wake value) and no original is saved, so the original is unknown: set it in Settings > Display after the checks" >&2
                elif [[ "$saved_now" == "null" || "$saved_now" =~ ^[1-9][0-9]*$ ]]; then
                    printf '%s\n' "$saved_now" > "$STATE_DIR/screen_timeout.tmp" && mv "$STATE_DIR/screen_timeout.tmp" "$STATE_DIR/screen_timeout"
                else
                    echo "could not read the screen timeout (adb answered '${saved_now:-nothing}'): not saved; sleep will restore nothing" >&2
                fi
            fi
            # The long timeout goes first: narrowing stay-on first let a phone past its short timeout
            # sleep at once. "stayon usb" needs a USB cable; over wireless adb only the timeout holds.
            adb shell settings put system screen_off_timeout 1800000
            adb shell input keyevent KEYCODE_WAKEUP
            adb shell svc power stayon usb
            if [[ "$(screen_state)" != on ]]; then
                adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
                sleep 1
            fi
            if [[ "$(screen_state)" != on ]]; then
                echo "LOCKED: the phone shows its lock screen; ask the user to unlock it." >&2
                exit 3
            fi
            echo "awake, unlocked"
        fi
        # Read only (PRO-277): "null" is the unset default, which Android scales as 1.
        anim_scale="$(adb shell settings get global animator_duration_scale 2>/dev/null | tr -d '\r[:space:]')" || anim_scale=""
        [[ "$anim_scale" != "null" ]] || anim_scale="1 (unset)"
        echo "animator duration scale: ${anim_scale:-unknown}"
        # Battery saver freezes or throttles animations, so frame-rate numbers mean nothing (PRO-223).
        if [[ "$(adb shell settings get global low_power 2>/dev/null | tr -d '\r[:space:]')" == "1" ]]; then
            battery_level="$(adb shell dumpsys battery 2>/dev/null | tr -d '\r' | sed -n 's/^ *level: *//p' | head -n 1)"
            echo "WARNING: battery saver is ON (battery ${battery_level:-?}%): animations may be frozen; frame-rate checks are meaningless" >&2
        fi
        orientation_line || true
        ;;
    orient)
        orientation_line || exit 1
        ;;
    wait)
        [[ "${1:-}" =~ ^([1-9]|[1-5][0-9]|60)$ ]] || die "usage: device.sh wait <seconds> (1-60): a plain sleep that prints nothing"
        sleep "$1"
        ;;
    hold)
        device_hold "$@"
        ;;
    release)
        device_release
        ;;
    fps)
        # UI frames/s = distinct IntendedVsync per second, from framestats (device_fps.py); the total
        # includes render-thread-only frames (WebView), so it is not a UI measure.
        fps_seconds="${1:-10}"
        [[ "$fps_seconds" =~ ^[1-9][0-9]*$ ]] || die "usage: device.sh fps [seconds]"
        if hold_active; then echo "WARNING: the display is held off: frame rates are unverified this way (release, wake, rerun)" >&2; fi
        adb shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || die "could not reset gfxinfo for $PKG"
        ADB_LIMIT=$((fps_seconds + 20)) adb shell sleep "$fps_seconds"
        adb shell dumpsys gfxinfo "$PKG" framestats | python3 "$ROOT/tools/device_fps.py" "$fps_seconds"
        ;;
    sleep)
        if hold_active; then
            echo "held: the phone stays awake with its display off (device.sh release ends the hold)"
        elif [[ -s "$STATE_DIR/screen_timeout" ]]; then
            adb shell svc power stayon false
            screen_timeout_restore
        else
            adb shell svc power stayon false
            # Nothing saved: read the current value, guess nothing (PRO-279).
            current_ms="$(adb shell settings get system screen_off_timeout 2>/dev/null | tr -d '\r[:space:]')" || current_ms=""
            if [[ "$current_ms" == "1800000" ]]; then
                echo "WARN: no saved screen timeout and the current one is 1800000 ms (a wake value), so the original is unknown: left at 1800000 ms; set it in Settings > Display if needed" >&2
            else
                echo "no saved screen timeout: nothing restored (wake did not save one)"
            fi
        fi
        if pill_timeout_saved; then
            pill_timeout_restore
        fi
        ;;
    pill-timeout)
        case "${1:-}" in
            reset)
                if pill_timeout_saved; then
                    pill_timeout_restore
                else
                    echo "no saved undo-pill timeout: nothing restored"
                fi
                ;;
            *)
                [[ "${1:-}" =~ ^[1-9][0-9]*$ ]] || die "usage: device.sh pill-timeout <ms>|reset (ms: a positive integer)"
                pill_timeout_save_once
                adb shell settings put secure "$PILL_KEY" "$1"
                adb shell settings put secure "$PILL_KEY_NI" "$1"
                echo "undo-pill timeouts (interactive and non-interactive) set to $1 ms (device.sh pill-timeout reset restores them)"
                ;;
        esac
        ;;
    install)
        force=0
        case "${1:-}" in
            "") ;;
            --force) force=1 ;;
            *) die "usage: device.sh install [--force]" ;;
        esac
        state="$(install_stamp_state "$ROOT" 2>/dev/null || true)"
        # Skip Gradle only when this device's stamp matches the working tree and its installed app.
        install_stamp_ask_device "$PKG"
        if [[ "$force" == 0 ]] && install_stamp_matches "$SHOT_DIR" "$state"; then
            echo "installed build is current; skipping (use --force)" >&2
            exit 0
        fi
        # shellcheck source=tools/gradle_lock.sh
        (cd "$ROOT" && source tools/gradle_lock.sh && gradle_lock install && { ./gradlew -q :app:installDebug || { echo "install failed, retrying once" >&2; ./gradlew -q :app:installDebug; }; })
        install_stamp_ask_device "$PKG"
        install_stamp_write "$SHOT_DIR" "$state"
        echo "installed $PKG"
        ;;
    start)
        # A dropped phone fails here with adb's "no answer" line (PRO-407), not after 120 s with no message.
        adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null \
            || die "start: $PKG was not started (adb failed or got no answer; the phone may have dropped off adb)"
        ;;
    stop)
        adb shell am force-stop "$PKG"
        ;;
    kill)
        # Android kills only a cached process: with the app in front, Home first (PRO-365).
        if [[ "$(foreground_package 2>/dev/null || true)" == "$PKG" ]]; then
            adb shell input keyevent KEYCODE_HOME
            echo "kill: $PKG was in front; pressed Home first" >&2
        fi
        kill_app
        ;;
    reset)
        adb shell pm clear "$PKG" >/dev/null
        # MainActivity asks for this at launch; a dialog on top would break later steps.
        adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
        echo "cleared $PKG"
        ;;
    perms)
        [[ "${1:-}" == reset ]] || die "usage: device.sh perms reset [permission...] (default CAMERA RECORD_AUDIO)"
        shift
        perms_list=("$@")
        [[ ${#perms_list[@]} -gt 0 ]] || perms_list=(CAMERA RECORD_AUDIO)
        # Every name is checked before anything is revoked.
        for perm in "${perms_list[@]}"; do
            [[ "$perm" =~ ^[A-Z][A-Z0-9_]*$ ]] || die "perms: '$perm' is not a permission name (e.g. CAMERA; android.permission. is added)"
        done
        for perm in "${perms_list[@]}"; do
            # pm revoke fails when the permission was never granted: that is the state we want, so go on.
            adb shell pm revoke "$PKG" "android.permission.$perm" 2>/dev/null || true
            adb shell pm clear-permission-flags "$PKG" "android.permission.$perm" user-fixed user-set
            echo "reset android.permission.$perm for $PKG"
        done
        ;;
    open)
        [[ $# -ge 1 ]] || die "usage: device.sh open <url>"
        # Motorola's phishing check (com.motorola.securityhubext) stands in front of every VIEW start and
        # drops a link that comes while it is open (PRO-314): -W waits for the launch, then wait until it
        # has handed the link over and the app is on top (about 1 s).
        adb shell "am start -W -a android.intent.action.VIEW -d $(device_quote "$1") $PKG" >/dev/null
        for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do
            [[ "$(adb shell dumpsys activity activities | grep ' ResumedActivity:')" == *" $PKG/"* ]] && break
            sleep 0.25
        done
        ;;
    caller)
        # --activity-clear-task drops a left-open Settings search screen (PRO-282).
        adb shell am start --activity-clear-task -a android.settings.SETTINGS >/dev/null
        ;;
    back)
        adb shell input keyevent KEYCODE_BACK
        ;;
    home)
        adb shell input keyevent KEYCODE_HOME
        ;;
    enter)
        adb shell input keyevent KEYCODE_ENTER
        ;;
    tap)
        [[ $# -ge 2 ]] || die "usage: device.sh tap <x> <y> | device.sh tap <url-prefix> <css-selector>"
        if [[ "$1" =~ ^[0-9]+$ ]]; then
            [[ "$2" =~ ^[0-9]+$ ]] || die "tap: <x> and <y> must be device pixels; a selector needs <url-prefix> first"
            adb shell input tap "$1" "$2"
        else
            tap_selector "$1" "$2"
        fi
        ;;
    taps)
        [[ $# -ge 1 ]] || die "usage: device.sh taps x1,y1 x2,y2 ..."
        # Validate every pair before the first tap is sent.
        taps_script=""
        for pair in "$@"; do
            [[ "$pair" =~ ^([0-9]+),([0-9]+)$ ]] || die "taps: '$pair' is not x,y (two integers, device pixels)"
            taps_script+="input tap ${BASH_REMATCH[1]} ${BASH_REMATCH[2]}; "
        done
        adb shell "$taps_script"
        ;;
    ui)
        mode=full
        native=""
        for arg in "$@"; do
            case "$arg" in
                --compressed) mode=compressed ;;
                --native) native="--native" ;;
                *) die "usage: device.sh ui [--compressed] [--native]" ;;
            esac
        done
        # The debug app in the dump with no labelled node: the screen may still be animating, so retry (PRO-371).
        tries=0
        while :; do
            tries=$((tries + 1))
            dump="$(ui_dump_or_die ui "$mode")" || exit 1
            listing="$(printf '%s\n' "$dump" | python3 "$ROOT/tools/ui_nodes.py" list $native)"
            [[ -n "$listing" || "$dump" != *"package=\"$PKG\""* ]] && break
            # --native lists only the dock, pills and prompts: none in the dump means the dock auto-hid on a
            # scrolled page. That is not animation, so no retry (PRO-407).
            [[ -z "$native" ]] || die "ui --native: the dock is hidden (no native node in the dump; it auto-hides on a scrolled page)"
            (( tries < 3 )) || die "ui: no labelled nodes in the dump (the screen may still be animating)"
            sleep 0.5
        done
        [[ -z "$listing" ]] || printf '%s\n' "$listing"
        ;;
    dock)
        [[ $# -eq 0 ]] || die "usage: device.sh dock"
        dump="$(ui_dump_or_die dock full)" || exit 1
        printf '%s\n' "$dump" | python3 "$ROOT/tools/ui_nodes.py" dock
        ;;
    tapui)
        mode=full
        desc_only=""
        while [[ "${1:-}" == --compressed || "${1:-}" == --desc ]]; do
            if [[ "$1" == --compressed ]]; then mode=compressed; else desc_only=1; fi
            shift
        done
        [[ $# -ge 1 ]] || die "usage: device.sh tapui [--compressed] [--desc] <label>"
        # Exit 1 (die) when the label is missing: with 5 tabs open the dock scrolls Home out of view.
        dump="$(ui_dump_or_die tapui "$mode")" || exit 1
        status=0
        # The candidates of an ambiguous label go to stderr (exit 3) from ui_nodes.py (PRO-407).
        xy="$(printf '%s\n' "$dump" | python3 "$ROOT/tools/ui_nodes.py" find ${desc_only:+--desc} "$1")" || status=$?
        case "$status" in
            0) ;;
            1) die "tapui: '$1' is not on screen; it may be scrolled out of view (for example a dock tab)" ;;
            3) die "tapui: '$1' matches more than one node (listed above); pick one with --desc (content-desc) or a more exact label" ;;
            # Still reachable: ui_dump_try only checks for "<hierarchy", so a truncated dump gets here (ui_nodes exit 2).
            *) die "tapui: could not read the UI dump (it is not valid XML)" ;;
        esac
        # shellcheck disable=SC2086
        adb shell input tap $xy
        ;;
    type)
        [[ $# -ge 1 ]] || die "usage: device.sh type <text>"
        text="$*"
        [[ -n "$text" ]] || die "type: nothing to type; nothing was sent"
        # input text takes printable ASCII only: C locale, so every byte of a non-ASCII character
        # counts as non-printable; tabs and newlines are refused too.
        if (LC_ALL=C; [[ "$text" == *[![:print:]]* ]]); then
            die "type: input text can only type printable ASCII (no non-ASCII, tabs or newlines); nothing was sent"
        fi
        # input text reads "%s" as a space, so a "%" cannot be typed literally.
        [[ "$text" != *%* ]] || die "type: '%' cannot be typed (input text reads %s as a space); nothing was sent"
        # Right after a tap on a field the keyboard comes up late and the first characters are lost (PRO-367).
        if ! wait_ime_ready; then
            echo "type: the keyboard is not shown after 1.5 s; typing anyway (the first characters may be lost)" >&2
        fi
        # A space becomes %s, which input text turns back into a space. device_quote keeps every other
        # character literal through the device shell.
        adb shell "input text $(device_quote "${text// /%s}")"
        ;;
    swipe)
        [[ $# -ge 4 ]] || die "usage: device.sh swipe <x1> <y1> <x2> <y2> [ms]"
        adb shell input swipe "$1" "$2" "$3" "$4" "${5:-400}"
        ;;
    top)
        foreground_package
        ;;
    pages)
        pages
        ;;
    visible)
        pages | sed -n 's/^visible //p' | head -1
        ;;
    tabs)
        [[ $# -eq 0 ]] || die "usage: device.sh tabs"
        tabs_listing
        ;;
    bounds)
        n="${1:-10}"
        interval="${2:-100}"
        cls="${3:-NestedWebView}"
        [[ "$n" =~ ^[1-9][0-9]*$ ]] || die "usage: device.sh bounds [n=10] [interval_ms=100] [class=NestedWebView]"
        [[ "$interval" =~ ^[0-9]+$ ]] || die "bounds: the interval is a whole number of milliseconds"
        [[ "$cls" =~ ^[A-Za-z_][A-Za-z0-9_.]*$ ]] || die "bounds: the class is a simple or fully qualified class name, e.g. NestedWebView"
        # One adb shell call runs every sample, so no adb round trip separates two reads. Each sample starts
        # with the device uptime ("@@ <seconds>", /proc/uptime: 10 ms steps); the pause is fractional seconds.
        pause="$(printf '%d.%03d' $((interval / 1000)) $((interval % 1000)))"
        loop="i=0; while [ \$i -lt $n ]; do echo \"@@ \$(cut -d' ' -f1 /proc/uptime)\"; dumpsys activity $PKG/$ACTIVITY; i=\$((i + 1)); if [ \$i -lt $n ]; then sleep $pause; fi; done"
        adb shell "$loop" | tr -d '\r' | python3 "$ROOT/tools/view_bounds.py" "$cls"
        ;;
    eval|js)
        [[ $# -ge 2 ]] || die "usage: device.sh js <url-prefix> <expression>"
        forward_cdp
        node "$ROOT/tools/cdp_eval.mjs" "$1" "$2" "$CDP_PORT"
        ;;
    serve)
        port="${FIXTURE_PORT:-8765}"
        # A server left by an earlier run (another checkout, older fixtures) is never reused (PRO-331).
        pkill -f "fixture_server.py --port $port" || true
        if [[ "${1:-}" == "stop" ]]; then
            adb reverse --remove "tcp:$port" 2>/dev/null || true
            echo "stopped"
            exit 0
        fi
        for _ in 1 2 3 4 5 6 7 8 9 10; do curl -s -o /dev/null "http://127.0.0.1:$port/" || break; sleep 0.3; done
        if curl -s -o /dev/null "http://127.0.0.1:$port/"; then
            die "port $port still answers after stopping the fixture server: $(lsof -nP -iTCP:"$port" -sTCP:LISTEN | tail -n +2)"
        fi
        mkdir -p "$SHOT_DIR"
        nohup python3 "$ROOT/tools/fixture_server.py" --port "$port" >"$SHOT_DIR/fixture_server.log" 2>&1 &
        for _ in 1 2 3 4 5 6 7 8 9 10; do curl -s -o /dev/null "http://127.0.0.1:$port/__hits" && break; sleep 0.3; done
        curl -s -o /dev/null "http://127.0.0.1:$port/__hits" || die "fixture server did not start, see $SHOT_DIR/fixture_server.log"
        adb reverse "tcp:$port" "tcp:$port" >/dev/null
        # Debug builds load the fixture's filter list from this URL (prosto-debug://add-list, PRO-56).
        adb shell "am start -a android.intent.action.VIEW -d $(device_quote "prosto-debug://add-list?url=http%3A%2F%2F127.0.0.1%3A$port%2Ffixture-filters.txt") $PKG" >/dev/null
        echo "http://127.0.0.1:$port/"
        ;;
    secure)
        case "${1:-}" in
            off) value=0 ;;
            on) value=1 ;;
            *) die "usage: device.sh secure off|on" ;;
        esac
        # Debug builds only (PRO-82): FLAG_SECURE stays on by default; "off" lets shot capture incognito.
        adb shell "am start -a android.intent.action.VIEW -d $(device_quote "prosto-debug://secure?enabled=$value") $PKG" >/dev/null 2>&1
        # The flag changes a moment after the intent; wait for it so an immediate shot is not black.
        # Only checkable while an incognito tab is active (the flag is never set otherwise).
        for _ in 1 2 3 4 5 6 7 8 9 10; do
            secure_now="$(adb shell dumpsys window windows | grep -A12 "Window{.*$PKG/" | grep -c SECURE || true)"
            [[ "$value" == 0 && "$secure_now" == 0 ]] && break
            [[ "$value" == 1 && "$secure_now" != 0 ]] && break
            sleep 0.3
        done
        echo "FLAG_SECURE $1 (incognito)"
        ;;
    log)
        grep_flags=-E
        if [[ "${1:-}" == "-i" ]]; then
            grep_flags=-Ei
            shift
        fi
        [[ $# -ge 1 ]] || die "usage: device.sh log [-i] <regex> [lines]"
        adb logcat -d | grep "$grep_flags" -e "$1" | tail -n "${2:-20}" || true
        ;;
    clearlog)
        adb logcat -c
        ;;
    shot)
        shot_name="${1-shot}"
        # A plain file name only (PRO-298): no option-like, path or hidden names.
        if [[ ! "$shot_name" =~ ^[A-Za-z0-9_][A-Za-z0-9._-]*$ ]]; then
            die "usage: device.sh shot [name]: name is letters, digits, . _ - (not starting with - or .), got '$shot_name'"
        fi
        mkdir -p "$SHOT_DIR"
        out="$SHOT_DIR/$shot_name.png"
        adb exec-out screencap -p >"$out"
        sips --resampleWidth 540 "$out" >/dev/null 2>&1 || true
        echo "$out"
        ;;
    record)
        # Screen capture while a device.sh subcommand runs (PRO-218). screenrecord starts late, so the
        # action waits 0.3 s after the recording starts. The action's end is timed on the wall clock and
        # the frames are planned around it (device_record.py): tap/taps deliver the touch at the end.
        record_ms="${1:-}"
        record_usage="usage: device.sh record <ms> -- <device.sh subcommand and args>"
        [[ "$record_ms" =~ ^[1-9][0-9]*$ ]] || die "$record_usage"
        shift
        [[ "${1:-}" == "--" ]] || die "$record_usage"
        shift
        [[ $# -ge 1 ]] || die "$record_usage"
        [[ "$1" != record ]] || die "record cannot record itself"
        record_helper="$ROOT/tools/device_record.py"
        record_wm="$(adb shell wm size 2>/dev/null || true)"
        record_size="$(printf '%s' "$record_wm" | python3 "$record_helper" size)"
        mkdir -p "$SHOT_DIR"
        # The cap comes from device_record.py (RECORD_LIMIT_S); the recording is stopped with SIGINT (which
        # finalizes the mp4) after the action, so the cap is only a backstop.
        record_limit="$(python3 "$record_helper" limit)"
        record_stamp="$(date +%Y%m%d-%H%M%S)"
        # One file on the phone per run, so a run never reads or deletes another run's recording (PRO-302).
        record_remote="/sdcard/prosto_rec-$record_stamp.mp4"
        record_mp4="$SHOT_DIR/record-$record_stamp.mp4"
        record_frames="$SHOT_DIR/record-$record_stamp"
        record_ff_log="$record_frames/ffmpeg.log"
        # screenrecord's own output (its errors name the cause); kept local, its last line goes in the messages.
        record_srlog="$(mktemp)"
        # An early exit (screenrecord died before the action) has not run the action yet: one retry.
        record_started=0
        for record_attempt in 1 2; do
            if [[ $record_attempt -eq 2 ]]; then
                echo "record: screenrecord exited before the action; retrying once" >&2
            fi
            record_wait_for_recorder
            if record_start_screenrecord; then
                record_started=1
                break
            fi
            wait "$record_pid" || true
            adb shell rm -f "$record_remote" >/dev/null 2>&1 || true
        done
        if [[ $record_started -ne 1 ]]; then
            rec_last="$(tail -n 1 "$record_srlog" 2>/dev/null || true)"
            rm -f "$record_srlog"
            die "record: screenrecord exited before the action ($(screen_hint)${rec_last:+; screenrecord: $rec_last}); '$*' was not run"
        fi
        action_status=0
        "$0" "$@" || action_status=$?
        action_end_ms=$(( $(python3 "$record_helper" now) - record_start ))
        # The action may have brought the user's own install to the front: then stop the recording and
        # leave nothing behind, neither the file on the phone nor an mp4 or frames here (PRO-267).
        if main_app_in_front; then
            adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
            wait "$record_pid" 2>/dev/null || true
            adb shell rm -f "$record_remote" >/dev/null 2>&1 || true
            rm -f "$record_srlog"
            echo "BLOCKED: the user's own app ($MAIN_APP) came to the foreground during '$*': the recording was stopped and deleted; run tools/device.sh home first, then report BLOCKED" >&2
            exit 5
        fi
        sleep "$(awk "BEGIN { print ($record_ms + 200) / 1000 }")"
        adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
        rec_status=0
        wait "$record_pid" || rec_status=$?
        record_pulled=0
        # An empty file is a failed recording: screenrecord leaves one when the screen is off or locked.
        if ADB_LIMIT=120 adb pull "$record_remote" "$record_mp4" >/dev/null 2>&1 && [[ -s "$record_mp4" ]]; then
            record_pulled=1
            echo "$record_mp4"
        else
            rm -f "$record_mp4"
            rec_last="$(tail -n 1 "$record_srlog" 2>/dev/null || true)"
            echo "record: no recording from $record_remote (screenrecord exit $rec_status; $(screen_hint)${rec_last:+; screenrecord: $rec_last})" >&2
        fi
        adb shell rm -f "$record_remote" >/dev/null 2>&1 || true
        rm -f "$record_srlog"
        record_no_frames=""
        if [[ $record_pulled -eq 1 ]]; then
            if command -v ffmpeg >/dev/null 2>&1; then
                mkdir -p "$record_frames"
                # The pts of the last video frame (last line; empty when ffprobe fails or prints nothing).
                record_last_pts="$(ffprobe -v error -select_streams v -show_entries frame=pts_time -of csv=p=0 "$record_mp4" 2>>"$record_ff_log" | tail -n 1 || true)"
                [[ "$record_last_pts" =~ ^[0-9]+(\.[0-9]+)?$ ]] || record_last_pts=""
                # One extraction of that frame: the planned frames after it are copies of it (PRO-299).
                record_last_png="$record_frames/last-frame.png"
                if [[ -n "$record_last_pts" ]]; then
                    ffmpeg -nostdin -v error -y -ss "$record_last_pts" -i "$record_mp4" -frames:v 1 -vf "scale=360:-2" "$record_last_png" 2>>"$record_ff_log" || true
                fi
                frame_count=0
                repeat_count=0
                # -nostdin: ffmpeg must not read the loop's input (the frame plan).
                while IFS=$'\t' read -r frame_at frame_png frame_kind; do
                    if [[ "$frame_kind" == last ]]; then
                        if [[ -s "$record_last_png" ]] && cp "$record_last_png" "$frame_png" && [[ -s "$frame_png" ]]; then
                            echo "$frame_png"
                            frame_count=$((frame_count + 1))
                            repeat_count=$((repeat_count + 1))
                        else
                            rm -f "$frame_png"
                        fi
                    # ffmpeg exits 0 without writing a file past the end of the video (PRO-278): count only a non-empty PNG.
                    elif ffmpeg -nostdin -v error -y -ss "$frame_at" -i "$record_mp4" -frames:v 1 -vf "scale=360:-2" "$frame_png" 2>>"$record_ff_log" && [[ -s "$frame_png" ]]; then
                        echo "$frame_png"
                        frame_count=$((frame_count + 1))
                    else
                        rm -f "$frame_png"
                    fi
                done < <(python3 "$record_helper" frames "$record_ms" "$action_end_ms" "$record_frames" ${record_last_pts:+--last-frame "$record_last_pts"})
                rm -f "$record_last_png"
                if [[ $repeat_count -gt 0 ]]; then
                    last_label="$(printf '%.3f' "$record_last_pts")"
                    echo "record: $frame_count frames extracted ($repeat_count repeat the last video frame at $last_label s: screenrecord writes a frame only when the screen changes)" >&2
                else
                    echo "record: $frame_count frames extracted (frames past the end of the recording are skipped)" >&2
                fi
                if [[ $frame_count -eq 0 ]]; then
                    # An ffmpeg/ffprobe error line is a failure of its own, not a video without a decodable frame.
                    if [[ -s "$record_ff_log" ]]; then
                        record_no_frames="ffmpeg or ffprobe failed (their last lines follow)"
                    else
                        record_no_frames="the video has no decodable frame"
                    fi
                fi
            else
                record_no_frames="ffmpeg is not on PATH (brew install ffmpeg)"
            fi
        fi
        if [[ $action_status -ne 0 ]]; then
            echo "record: '$*' failed (exit $action_status); the recording was kept" >&2
            exit "$action_status"
        fi
        if [[ $record_pulled -ne 1 ]]; then
            exit 1
        fi
        if [[ -n "$record_no_frames" ]]; then
            echo "record: no frames: $record_no_frames; the mp4 above is kept" >&2
            if [[ -s "$record_ff_log" ]]; then
                tail -n 3 "$record_ff_log" | sed 's/^/record:   /' >&2
            fi
            exit 6
        fi
        ;;
    *)
        sed -n '2,/^[^#]/p' "${BASH_SOURCE[0]}" | grep '^#' | sed 's/^# \{0,1\}//'
        exit 1
        ;;
esac
