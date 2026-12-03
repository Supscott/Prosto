#!/usr/bin/env python3
"""Numbers behind `tools/device.sh record <ms> -- <subcommand>` (PRO-218).

device.sh does the adb and ffmpeg work; this module only decides the frame times. A plain function
set so tools/device_record_test.py can check it without a phone.

Subcommands (device.sh calls them):
  size                             the --size value; reads "adb shell wm size" output on stdin
  limit                            the screenrecord --time-limit in seconds (RECORD_LIMIT_S, the only copy)
  now                              wall clock in ms (device.sh takes the action's start and end with it)
  frames <ms> <action-end-ms> <out-dir> [--last-frame <seconds>]
                                   one line per frame: "<seconds into the video>\t<png path>\t<seek|last>"
                                   last: the planned time is after the last video frame (screenrecord writes
                                   a frame only when the screen changes), so the frame is a copy of that one

The action's END is what counts: tap and taps deliver the touch at the end of the subcommand (after
their uiautomator read), so frames run from LEAD_MS before the end to <ms> after it. Times are video
times, measured from the moment device.sh starts screenrecord (action-end-ms is relative to that).
One frame every STEP_MS, at most MAX_FRAMES; the step grows for a long window so the frames still
cover all of it.
"""
import argparse
import math
import pathlib
import re
import sys
import time

RECORD_LIMIT_S = 30  # screenrecord --time-limit: a generous cap; device.sh stops it with SIGINT after the action
STOP_DELAY_MS = 200  # device.sh waits <ms> + this after the action ends before it stops screenrecord
LEAD_MS = 400  # frames start this long before the action ends
STEP_MS = 33  # one frame per ~33 ms (30 fps)
MAX_FRAMES = 30
RECORD_WIDTH = 540  # screenrecord output width; the height follows the screen's aspect ratio
FALLBACK_SIZE = "540x960"  # used when "wm size" printed no WxH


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


def frame_window(ms, action_end_ms, lead_ms=LEAD_MS):
    """(start, end) of the frames in video ms: lead_ms before the action ends to ms after it.

    The start is clamped to 0 when the action ended earlier than lead_ms into the recording.
    """
    if ms <= 0:
        raise ValueError("ms must be positive")
    if action_end_ms < 0:
        raise ValueError("action_end_ms must not be negative")
    return max(0, action_end_ms - lead_ms), action_end_ms + ms


def frame_times(ms, action_end_ms, max_frames=MAX_FRAMES):
    """Video times (ms) of the frames around the end of an action that lasts <ms> (its end at action_end_ms)."""
    start, end = frame_window(ms, action_end_ms)
    span = end - start
    step = max(STEP_MS, math.ceil(span / max_frames))
    return [start + i * step for i in range(max_frames) if i * step <= span]


SEEK = "seek"  # the frame is taken from the video at its time
LAST = "last"  # the video has no frame that late: copy its last frame


def frame_kind(seconds_in, last_frame=None, limit_s=RECORD_LIMIT_S):
    """LAST when the planned time is after the last video frame but still inside the recording's cap.

    Past limit_s the recording really ended, so those frames are not filled. last_frame None (no
    ffprobe answer) means every frame is a SEEK.
    """
    if last_frame is not None and last_frame < seconds_in <= limit_s:
        return LAST
    return SEEK


def frame_plan(ms, action_end_ms, out_dir, last_frame=None):
    """(seconds, png path, SEEK|LAST) for each frame, numbered frame-001.png onwards."""
    out = pathlib.Path(out_dir)
    return [
        (t / 1000, str(out / f"frame-{number:03d}.png"), frame_kind(t / 1000, last_frame))
        for number, t in enumerate(frame_times(ms, action_end_ms), start=1)
    ]


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("size")
    sub.add_parser("limit")
    sub.add_parser("now")
    frames = sub.add_parser("frames")
    frames.add_argument("ms", type=int)
    frames.add_argument("action_end_ms", type=int)
    frames.add_argument("out_dir")
    frames.add_argument("--last-frame", type=float, default=None)
    args = parser.parse_args(argv)
    if args.command == "size":
        print(screenrecord_size(sys.stdin.read()))
    elif args.command == "limit":
        print(RECORD_LIMIT_S)
    elif args.command == "now":
        print(int(time.time() * 1000))
    else:
        plan = frame_plan(args.ms, args.action_end_ms, args.out_dir, args.last_frame)
        for seconds_in, path, kind in plan:
            print(f"{seconds_in:.3f}\t{path}\t{kind}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
