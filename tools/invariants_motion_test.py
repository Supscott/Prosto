#!/usr/bin/env python3
"""Tests of the motion invariant."""

import unittest

from invariants_motion import EXCEPTIONS, UI_DIR, own_motion_specs


class OwnMotionSpecs(unittest.TestCase):
    def test_material_2_curves_are_found(self):
        self.assertEqual(own_motion_specs("a\nval x = FastOutSlowInEasing.transform(p)"), [(2, "FastOutSlowInEasing")])
        self.assertEqual(own_motion_specs("tween(90, easing = LinearOutSlowInEasing)"), [(1, "LinearOutSlowInEasing")])

    def test_a_tween_without_an_easing_is_found(self):
        self.assertEqual(own_motion_specs("fadeIn(tween(220))"), [(1, "tween()")])
        self.assertEqual(own_motion_specs("val s = tween<Float>(\n    durationMillis = if (a) f(1) else 2,\n)"), [(1, "tween()")])
        self.assertEqual(own_motion_specs("tween(90, easing = CubicBezierEasing(0f, 0f, 1f, 1f))"), [(1, "tween()")])

    def test_tokens_linear_tweens_and_comments_pass(self):
        self.assertEqual(own_motion_specs("fadeIn(Motion.standard(Motion.SHORT4))"), [])
        self.assertEqual(own_motion_specs("tween(remaining, easing = LinearEasing)"), [])
        self.assertEqual(own_motion_specs("// tween(220)\n/* FastOutSlowInEasing */"), [])

    def test_every_exception_exists_and_is_needed(self):
        for kept in EXCEPTIONS:
            path = UI_DIR / kept
            self.assertTrue(path.exists(), kept)
            files = path.rglob("*.kt") if path.is_dir() else [path]
            self.assertTrue(any(own_motion_specs(file.read_text(encoding="utf-8")) for file in files), kept)


if __name__ == "__main__":
    unittest.main()
