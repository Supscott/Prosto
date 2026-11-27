#!/usr/bin/env python3
"""Numbers behind `tools/device.sh record <ms> -- <subcommand>` (PRO-218).

device.sh does the adb and ffmpeg work; this module only decides the screenrecord time limit and
size, and when each frame is taken. A plain function set so tools/device_record_test.py can check it
without a phone.

Subcommands (device.sh calls them):
  seconds <ms>            the --time-limit value: ceil(ms / 1000) + 1 (screenrecord counts whole seconds)
  size                    the --size value; reads "adb shell wm size" output on stdin
  frames <ms> <out-dir>   one line per frame: "<seconds into the video>\t<png path>"

Frame times are video times: the action starts SETTLE_MS after screenrecord starts, and frames run
from that point for <ms> + TAIL_MS, one every STEP_MS (at most MAX_FRAMES; the step grows for a long
window so the frames still cover all of it).
"""
import argparse
import math
import pathlib
import re
import sys

SETTLE_MS = 300  # screenrecord starts with a delay: device.sh waits this long before the action
TAIL_MS = 500  # frames continue this long after the action's window
STEP_MS = 33  # one frame per ~33 ms (30 fps)
MAX_FRAMES = 30
RECORD_WIDTH = 540  # screenrecord output width; the height follows the screen's aspect ratio
FALLBACK_SIZE = "540x960"  # used when "wm size" printed no WxH


def time_limit_seconds(ms):
    """screenrecord --time-limit: whole seconds, rounded up, plus one second of margin."""
    if ms <= 0:
        raise ValueError("ms must be positive")
    return math.ceil(ms / 1000) + 1


def screenrecord_size(wm_output, width=RECORD_WIDTH):
    """WxH for screenrecord --size: width px wide, height from the physical screen, both even."""
    match = re.search(r"Physical size:\s*(\d+)x(\d+)", wm_output) or re.search(r"(\d+)x(\d+)", wm_output)
    if not match:
        return FALLBACK_SIZE
    screen_w, screen_h = int(match.group(1)), int(match.group(2))
    if screen_w <= 0 or screen_h <= 0:
        return FALLBACK_SIZE
    height = max(2, round(screen_h * width / screen_w) // 2 * 2)
    return f"{width}x{height}"


def frame_times(ms, max_frames=MAX_FRAMES):
    """Video times (ms) of the frames for an action that lasts <ms>."""
    span = ms + TAIL_MS
    step = max(STEP_MS, math.ceil(span / max_frames))
    return [SETTLE_MS + i * step for i in range(max_frames) if i * step <= span]


def frame_plan(ms, out_dir):
    """(seconds, png path) for each frame, numbered frame-001.png onwards."""
    out = pathlib.Path(out_dir)
    return [
        (t / 1000, str(out / f"frame-{number:03d}.png"))
        for number, t in enumerate(frame_times(ms), start=1)
    ]


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = parser.add_subparsers(dest="command", required=True)
    seconds = sub.add_parser("seconds")
    seconds.add_argument("ms", type=int)
    sub.add_parser("size")
    frames = sub.add_parser("frames")
    frames.add_argument("ms", type=int)
    frames.add_argument("out_dir")
    args = parser.parse_args(argv)
    if args.command == "seconds":
        print(time_limit_seconds(args.ms))
    elif args.command == "size":
        print(screenrecord_size(sys.stdin.read()))
    else:
        for seconds_in, path in frame_plan(args.ms, args.out_dir):
            print(f"{seconds_in:.3f}\t{path}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
