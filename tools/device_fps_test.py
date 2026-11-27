#!/usr/bin/env python3
"""Tests for tools/device_fps.py, the parser behind `tools/device.sh fps` (PRO-223).

The fixture tools/testdata/gfxinfo_framestats.txt is a hand-written sample in the gfxinfo
framestats format (not a capture from a phone). Run: python3 tools/device_fps_test.py
"""
import pathlib
import unittest

from device_fps import format_report, parse_framestats

FIXTURE = pathlib.Path(__file__).resolve().parent / "testdata" / "gfxinfo_framestats.txt"


class DeviceFpsTest(unittest.TestCase):
    def setUp(self):
        self.text = FIXTURE.read_text(encoding="utf-8")

    def test_parses_summary_and_distinct_vsyncs(self):
        figures = parse_framestats(self.text)
        self.assertEqual(figures["total"], 120)
        self.assertEqual(figures["janky"], 10.0)
        self.assertEqual(figures["p50"], 6)
        self.assertEqual(figures["p90"], 11)
        # Six rows, but the first two and the last two share an IntendedVsync: four distinct frames.
        self.assertEqual(figures["ui_frames"], 4)

    def test_report_rates_use_the_window(self):
        report = format_report(parse_framestats(self.text), 10)
        self.assertIn("UI frames/s: 0.4 (4 frames in 10 s)", report)
        self.assertIn("Total frames/s: 12.0 (includes WebView render-thread frames)", report)
        self.assertIn("p50 frame time: 6 ms, p90: 11 ms", report)
        self.assertIn("Janky frames: 10.0%", report)

    def test_missing_summary_is_reported_not_crashing(self):
        report = format_report(parse_framestats("nothing useful\n"), 5)
        self.assertIn("UI frames/s: 0.0 (0 frames in 5 s)", report)
        self.assertIn("Total frames/s: n/a", report)
        self.assertNotIn("p50", report)

    def test_header_without_intended_vsync_counts_nothing(self):
        figures = parse_framestats("Flags,Vsync,FrameCompleted,\n0,5,6,\n")
        self.assertEqual(figures["ui_frames"], 0)


if __name__ == "__main__":
    unittest.main()
