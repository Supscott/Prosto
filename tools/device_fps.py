#!/usr/bin/env python3
"""Summarises `adb shell dumpsys gfxinfo <pkg> framestats` for `tools/device.sh fps`.

Reads the dump on stdin and the sampling window in seconds as the only argument. Prints:
- UI frames/s: distinct IntendedVsync values per second. This counts the app's UI frames only.
- Total frames/s: the summary's "Total frames rendered" per second. It also counts render-thread
  frames (a WebView draws there), so it is higher than the UI rate and not a UI measure.
- p50/p90 frame time and janky percentage from the summary.

The UI rate is the one to judge by: gfxinfo's total double-counts WebView frames.
"""

import re
import sys

SUMMARY = {
    "total": re.compile(r"Total frames rendered:\s*(\d+)"),
    "janky": re.compile(r"Janky frames:\s*\d+\s*\(([\d.]+)%\)"),
    "p50": re.compile(r"50th percentile:\s*(\d+)ms"),
    "p90": re.compile(r"90th percentile:\s*(\d+)ms"),
}


def parse_framestats(text):
    """Returns the figures from one framestats dump; a missing summary line gives None for it."""
    result = {"total": None, "janky": None, "p50": None, "p90": None, "ui_frames": 0}
    for key, pattern in SUMMARY.items():
        match = pattern.search(text)
        if match:
            result[key] = float(match.group(1)) if key == "janky" else int(match.group(1))
    vsync_column = None
    intended = set()
    for line in text.splitlines():
        fields = line.strip().split(",")
        if fields[0] == "Flags" and "IntendedVsync" in fields:
            vsync_column = fields.index("IntendedVsync")
            continue
        if vsync_column is None or len(fields) <= vsync_column or not fields[0].strip().isdigit():
            continue
        if fields[vsync_column].strip().isdigit():
            intended.add(int(fields[vsync_column]))
    result["ui_frames"] = len(intended)
    return result


def format_report(figures, seconds):
    lines = [f"UI frames/s: {figures['ui_frames'] / seconds:.1f} ({figures['ui_frames']} frames in {seconds} s)"]
    if figures["total"] is None:
        lines.append("Total frames/s: n/a (no 'Total frames rendered' line: is the app running?)")
    else:
        lines.append(f"Total frames/s: {figures['total'] / seconds:.1f} (includes WebView render-thread frames)")
    if figures["p50"] is not None and figures["p90"] is not None:
        lines.append(f"p50 frame time: {figures['p50']} ms, p90: {figures['p90']} ms")
    if figures["janky"] is not None:
        lines.append(f"Janky frames: {figures['janky']:.1f}%")
    return "\n".join(lines)


def main(argv):
    seconds = int(argv[1]) if len(argv) > 1 else 10
    if seconds <= 0:
        sys.exit("ERROR: the sampling window must be a positive number of seconds")
    print(format_report(parse_framestats(sys.stdin.read()), seconds))


if __name__ == "__main__":
    main(sys.argv)
