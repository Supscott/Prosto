#!/usr/bin/env python3
"""Tests for tools/device_record.py, the numbers behind `tools/device.sh record` (PRO-218).

No phone needed. Run: python3 tools/device_record_test.py
"""
import unittest

from device_record import (
    FALLBACK_SIZE,
    MAX_FRAMES,
    SETTLE_MS,
    TAIL_MS,
    frame_plan,
    frame_times,
    screenrecord_size,
    time_limit_seconds,
)


class TimeLimitTest(unittest.TestCase):
    def test_rounds_up_and_adds_one_second_of_margin(self):
        self.assertEqual(time_limit_seconds(200), 2)
        self.assertEqual(time_limit_seconds(1000), 2)
        self.assertEqual(time_limit_seconds(1001), 3)
        self.assertEqual(time_limit_seconds(2500), 4)

    def test_rejects_non_positive_window(self):
        with self.assertRaises(ValueError):
            time_limit_seconds(0)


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


class FrameTimesTest(unittest.TestCase):
    def test_short_window_uses_33_ms_steps(self):
        times = frame_times(200)  # window 200 + 500 ms: 700 ms of frames, 33 ms apart
        self.assertEqual(times[0], SETTLE_MS)
        self.assertEqual(times[1] - times[0], 33)
        self.assertEqual(len(times), 22)
        self.assertLessEqual(times[-1], SETTLE_MS + 200 + TAIL_MS)

    def test_long_window_is_capped_and_still_covers_it(self):
        times = frame_times(800)  # 1300 ms cannot fit 30 frames at 33 ms: the step grows
        self.assertEqual(len(times), MAX_FRAMES)
        self.assertEqual(times[0], SETTLE_MS)
        self.assertGreater(times[-1], SETTLE_MS + 1000)
        self.assertLessEqual(times[-1], SETTLE_MS + 800 + TAIL_MS)

    def test_times_increase(self):
        for ms in (50, 250, 900, 3000):
            times = frame_times(ms)
            self.assertEqual(times, sorted(set(times)))


class FramePlanTest(unittest.TestCase):
    def test_names_and_seconds(self):
        plan = frame_plan(200, "/out/record-x")
        self.assertEqual(plan[0], (0.3, "/out/record-x/frame-001.png"))
        self.assertEqual(plan[1][1], "/out/record-x/frame-002.png")
        self.assertAlmostEqual(plan[1][0], 0.333)
        self.assertEqual(len(plan), 22)


if __name__ == "__main__":
    unittest.main()
