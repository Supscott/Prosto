#!/usr/bin/env python3
"""Tests for tools/device_record.py, the numbers behind `tools/device.sh record` (PRO-218).

No phone needed. Run: python3 tools/device_record_test.py
"""
import contextlib
import io
import unittest

from device_record import (
    FALLBACK_SIZE,
    LAST,
    LEAD_MS,
    MAX_FRAMES,
    RECORD_LIMIT_S,
    SEEK,
    frame_kind,
    frame_plan,
    frame_times,
    frame_window,
    main,
    screenrecord_size,
)


class SizeTest(unittest.TestCase):
    def test_keeps_aspect_ratio_at_540_wide(self):
        self.assertEqual(screenrecord_size("Physical size: 1080x2400\n"), "540x1200")
        self.assertEqual(screenrecord_size("Physical size: 1440x3120"), "540x1170")

    def test_height_is_even(self):
        # 540 * 1001 / 1000 = 540.5: rounds to 540 or 541, and the even value is used.
        self.assertEqual(screenrecord_size("Physical size: 1000x1001"), "540x540")

    def test_override_line_does_not_win_over_physical(self):
        text = "Physical size: 1080x2400\nOverride size: 720x1600\n"
        self.assertEqual(screenrecord_size(text), "540x1200")

    def test_unparseable_output_falls_back(self):
        self.assertEqual(screenrecord_size(""), FALLBACK_SIZE)
        self.assertEqual(screenrecord_size("error: device offline"), FALLBACK_SIZE)


class FrameWindowTest(unittest.TestCase):
    def test_window_runs_from_lead_before_the_end_to_ms_after_it(self):
        self.assertEqual(frame_window(200, 1000), (1000 - LEAD_MS, 1200))

    def test_slow_action_is_not_planned_from_the_settle_time(self):
        # The action ends at 2.5 s (uiautomator read): frames must start near 2.1 s, not at 300 ms.
        start, end = frame_window(900, 2500)
        self.assertEqual(start, 2500 - LEAD_MS)
        self.assertEqual(end, 3400)

    def test_very_fast_action_clamps_the_start_to_zero(self):
        # The action ended 50 ms into the recording: the window starts at 0, not at -350 ms.
        self.assertEqual(frame_window(200, 50), (0, 250))

    def test_action_ending_at_zero_still_has_a_window(self):
        self.assertEqual(frame_window(100, 0), (0, 100))

    def test_rejects_non_positive_ms_and_negative_end(self):
        with self.assertRaises(ValueError):
            frame_window(0, 100)
        with self.assertRaises(ValueError):
            frame_window(100, -1)


class FrameTimesTest(unittest.TestCase):
    def test_short_window_uses_33_ms_steps_around_the_end(self):
        times = frame_times(200, 1000)  # window 600..1200 ms: 600 ms of frames, 33 ms apart
        self.assertEqual(times[0], 1000 - LEAD_MS)
        self.assertEqual(times[1] - times[0], 33)
        self.assertEqual(len(times), 19)
        self.assertLessEqual(times[-1], 1200)

    def test_long_window_is_capped_and_still_covers_it(self):
        times = frame_times(800, 2000)  # 1200 ms cannot fit 30 frames at 33 ms: the step grows
        self.assertEqual(len(times), MAX_FRAMES)
        self.assertEqual(times[0], 2000 - LEAD_MS)
        self.assertGreater(times[-1], 2000 + 800 - 100)
        self.assertLessEqual(times[-1], 2800)

    def test_times_increase(self):
        for ms in (50, 250, 900, 3000):
            times = frame_times(ms, 1500)
            self.assertEqual(times, sorted(set(times)))


class FramePlanTest(unittest.TestCase):
    def test_names_and_seconds_are_relative_to_recording_start(self):
        plan = frame_plan(200, 1000, "/out/record-x")
        self.assertEqual(plan[0], (0.6, "/out/record-x/frame-001.png", SEEK))
        self.assertEqual(plan[1][1], "/out/record-x/frame-002.png")
        self.assertAlmostEqual(plan[1][0], 0.633)
        self.assertEqual(len(plan), 19)

    def test_clamped_start_gives_a_frame_at_zero(self):
        plan = frame_plan(200, 50, "/out/record-y")
        self.assertEqual(plan[0][0], 0.0)

    def test_still_screen_every_frame_is_last(self):
        # The video has one frame at 0.000 s: every planned time (0.6 s on) is after it.
        plan = frame_plan(200, 1000, "/out/record-x", last_frame=0.0)
        self.assertEqual({kind for _, _, kind in plan}, {LAST})

    def test_moving_screen_seeks_up_to_the_last_frame_then_repeats_it(self):
        plan = frame_plan(200, 1000, "/out/record-x", last_frame=0.7)
        kinds = [kind for seconds, _, kind in plan if seconds <= 0.7]
        self.assertTrue(kinds and set(kinds) == {SEEK})
        after = [kind for seconds, _, kind in plan if seconds > 0.7]
        self.assertTrue(after and set(after) == {LAST})

    def test_no_last_frame_means_every_frame_seeks(self):
        plan = frame_plan(200, 1000, "/out/record-x")
        self.assertEqual({kind for _, _, kind in plan}, {SEEK})


class FrameKindTest(unittest.TestCase):
    def test_after_the_last_frame_and_within_the_cap_is_last(self):
        self.assertEqual(frame_kind(1.0, last_frame=0.5), LAST)

    def test_at_or_before_the_last_frame_seeks(self):
        self.assertEqual(frame_kind(0.5, last_frame=0.5), SEEK)
        self.assertEqual(frame_kind(0.2, last_frame=0.5), SEEK)

    def test_past_the_recording_cap_seeks(self):
        # screenrecord stops at RECORD_LIMIT_S: planned frames past it are not filled.
        self.assertEqual(frame_kind(RECORD_LIMIT_S + 0.5, last_frame=1.0), SEEK)
        self.assertEqual(frame_kind(RECORD_LIMIT_S, last_frame=1.0), LAST)

    def test_no_last_frame_seeks(self):
        self.assertEqual(frame_kind(1.0), SEEK)


class LimitCommandTest(unittest.TestCase):
    # device.sh reads the cap from here instead of its own copy (PRO-301).
    def test_limit_prints_the_record_limit(self):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            self.assertEqual(main(["limit"]), 0)
        self.assertEqual(out.getvalue(), f"{RECORD_LIMIT_S}\n")


if __name__ == "__main__":
    unittest.main()
