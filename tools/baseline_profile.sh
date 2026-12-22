#!/bin/bash
# Makes app/src/main/baseline-prof.txt: the app's own code that Android compiles at install time instead
# of interpreting it on first use. The libraries bring their own profiles; the build merges and renames all.
#
# Usage: ANDROID_SERIAL=<emulator> tools/baseline_profile.sh
#
# Needs a userdebug emulator with Android 14 or later and the debug build of this tree installed
# (`tools/device.sh install`): its names are not obfuscated. Walks the usual journeys three times, reads the
# profile Android collected and keeps one rule per class. It opens tabs in the debug app and wipes nothing.
# Run it after adding a screen, or before a release; measure with `tools/coldstart_bench.sh`.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
D="$ROOT/tools/device.sh"
PKG=com.jestk.browser.debug
OUT="$ROOT/app/src/main/baseline-prof.txt"
RAW="$(mktemp)"
trap 'rm -f "$RAW"' EXIT

step() { "$D" "$@" >/dev/null || echo "note: step failed: $*" >&2; sleep 1.5; }
# The row of entries under the raised dock, by place: reading the screen waits for Home's snow to stop.
menu() { step swipe 360 1390 360 1230 180; step tap "$1" 1430; }
readonly TABS=215 HISTORY=351 DOWNLOADS=498 SETTINGS=644

[[ "$(adb shell getprop ro.build.type | tr -d '\r')" == userdebug ]] || { echo "needs a userdebug emulator" >&2; exit 1; }
[[ "$(adb shell wm size | tail -1 | tr -d '\r')" == *720x1560 ]] || { echo "the swipes are for a 720x1560 screen" >&2; exit 1; }
adb root >/dev/null; adb wait-for-device
"$D" wake >/dev/null
page="$("$D" serve | tail -1)"
adb shell cmd package compile --reset "$PKG" >/dev/null

for round in 1 2 3; do
    "$D" stop >/dev/null
    step start
    step open "${page}cosmetic-generic.html?round=$round"
    step swipe 360 1100 360 300 200
    step swipe 360 300 360 1100 200
    # History stands at its lower end, where pulling up opens its search: scroll it down.
    menu $HISTORY; step swipe 360 500 360 900 200; step back
    menu $TABS; step swipe 360 1100 360 500 200; step back
    menu $DOWNLOADS; step back
    menu $SETTINGS; step swipe 360 1100 360 500 200; step back
    step tap 632 1392 # search
    step type "prosto"
    step back
    step back
    step open "${page}network.html?round=$round"
    step tap 552 1392 # new tab: Home
    step swipe 360 1100 360 700 250
    step swipe 360 1390 360 900 250 # workspaces
    step back
    # Android writes the collected profile on this signal.
    adb shell "kill -SIGUSR1 \$(pidof $PKG)"
    sleep 2
done
"$D" serve stop >/dev/null

adb shell pm dump-profiles --dump-classes-and-methods "$PKG" >/dev/null
adb shell cat "/data/misc/profman/$PKG-primary.prof.txt" >"$RAW"

python3 -I - "$RAW" "$OUT" <<'PY'
import re, sys

# Packages whose libraries ship no profile of their own.
OWN = ("Lcom/jestk/browser/", "Lkotlin/", "Lkotlinx/coroutines/", "Lcoil3/", "Lokio/")
# R8 numbers synthetic classes itself and adds those of the methods listed here.
SKIPPED = re.compile(r"\$\$(ExternalSynthetic|InternalSynthetic|Lambda)|/R\$")
# One class of each screen: a missing one means that its step did not work.
SCREENS = (
    "views/HomeScreenKt", "overlays/SearchOverlayKt", "overlays/TabOverviewGridKt", "overlays/WorkspaceOverviewCardKt",
    "overlays/HistoryScreenChromeKt", "screens/DownloadsScreenKt", "screens/SettingsScreenKt",
)
flags = {}
for line in open(sys.argv[1], encoding="utf8"):
    match = re.match(r"([HSP]*)(L[^;]+;)(->)?", line)
    if not match or not match[2].startswith(OWN) or SKIPPED.search(match[2]):
        continue
    flags.setdefault(match[2], set()).update(match[1])
missing = [name for name in SCREENS if f"{OWN[0]}ui/{name};" not in flags]
if missing:
    sys.exit(f"not in the collected profile: {', '.join(missing)}. A step of the journey does not reach it any more")
app = sum(name.startswith(OWN[0]) for name in flags)
with open(sys.argv[2], "w", encoding="utf8") as out:
    out.write("# Made by tools/baseline_profile.sh, do not edit.\n")
    for name in sorted(flags):
        out.write(name + "\n")
        kinds = "".join(k for k in "HSP" if k in flags[name])
        if kinds:
            out.write(f"{kinds}{name}->**(**)**\n")
print(f"{len(flags)} classes, {app} of the app")
PY
