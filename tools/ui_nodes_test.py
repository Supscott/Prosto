#!/usr/bin/env python3
"""Tests for tools/ui_nodes.py tap-point: the CDP result shapes that tools/device.sh tap sends.

Run: python3 -m unittest discover -s tools -p 'ui_nodes_test.py'
"""

import json
import subprocess
import sys
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "ui_nodes.py"
sys.path.insert(0, str(SCRIPT.parent))

import ui_nodes  # noqa: E402

WEBVIEW = (0, 100, 1080, 2000)


def cdp(value):
    """The string cdp_eval.mjs prints for a page expression that returned `value`."""
    return json.dumps(json.dumps(value))


class TapPointTest(unittest.TestCase):
    def test_five_values_tap_the_centre_and_skip_nothing(self):
        x, y, skipped = ui_nodes.tap_point(WEBVIEW, cdp([100, 200, 400, 800, 2]))
        self.assertEqual((x, y, skipped), (200, 500, 0))

    def test_sixth_value_reports_the_skipped_matches(self):
        x, y, skipped = ui_nodes.tap_point(WEBVIEW, cdp([100, 200, 400, 800, 2, 3]))
        self.assertEqual((x, y, skipped), (200, 500, 3))

    def test_no_match_says_so(self):
        with self.assertRaisesRegex(ValueError, "no element matches"):
            ui_nodes.tap_point(WEBVIEW, cdp(None))

    def test_matches_but_none_visible_names_the_count_and_selector(self):
        result = cdp({"total": 2, "selector": ".buy"})
        with self.assertRaisesRegex(ValueError, r"^tap: 2 match\(es\) for \.buy, none visible$"):
            ui_nodes.tap_point(WEBVIEW, result)

    def test_centre_outside_the_webview_is_refused(self):
        with self.assertRaisesRegex(ValueError, "outside the WebView"):
            ui_nodes.tap_point(WEBVIEW, cdp([100, 2000, 400, 2200, 2, 0]))


class TapPointCliTest(unittest.TestCase):
    def run_tap_point(self, value):
        return subprocess.run(
            [sys.executable, str(SCRIPT), "tap-point", "0 100 1080 2000", cdp(value)],
            capture_output=True,
            text=True,
        )

    def test_prints_the_device_point_and_the_skip_message(self):
        done = self.run_tap_point([100, 200, 400, 800, 2, 1])
        self.assertEqual(done.returncode, 0)
        self.assertEqual(done.stdout.strip(), "200 500")
        self.assertEqual(done.stderr.strip(), "tap: skipped 1 hidden match(es)")

    def test_prints_nothing_extra_when_nothing_was_skipped(self):
        done = self.run_tap_point([100, 200, 400, 800, 2])
        self.assertEqual(done.returncode, 0)
        self.assertEqual(done.stderr, "")

    def test_none_visible_exits_1_with_the_message(self):
        done = self.run_tap_point({"total": 1, "selector": "#x"})
        self.assertEqual(done.returncode, 1)
        self.assertEqual(done.stderr.strip(), "tap: 1 match(es) for #x, none visible")


NATIVE_DUMP = (
    '<hierarchy rotation="0">'
    '<node class="android.widget.FrameLayout" text="" content-desc="" clickable="false" bounds="[0,0][1080,2400]">'
    '<node class="android.webkit.WebView" text="" content-desc="" clickable="false" bounds="[0,100][1080,2000]">'
    '<node class="android.view.View" text="Page link" content-desc="" clickable="true" bounds="[0,300][500,400]" />'
    '</node>'
    '<node class="android.view.View" text="Home" content-desc="" clickable="true" bounds="[0,2100][300,2300]" />'
    '<node class="android.view.View" text="" content-desc="" clickable="true" checkable="true" checked="true" bounds="[0,0][50,50]" />'
    '</node>'
    '</hierarchy>'
)


class NativeNodesTest(unittest.TestCase):
    def test_full_list_keeps_the_page_content(self):
        texts = [text for text, _desc, _bounds, _checked in ui_nodes.nodes(ET.fromstring(NATIVE_DUMP))]
        self.assertEqual(texts, ["Page link", "Home", ""])

    def test_native_list_drops_the_nodes_inside_the_webview(self):
        listed = list(ui_nodes.listed_nodes(ET.fromstring(NATIVE_DUMP), native=True))
        self.assertEqual([text for text, *_ in listed], ["Home", ""])
        self.assertEqual(listed[1][3], "true")

    def test_cli_list_native_flag(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "list", "--native"], input=NATIVE_DUMP, capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 0)
        self.assertEqual(
            done.stdout.splitlines(),
            ["Home |  | [0,2100][300,2300]", " |  | [0,0][50,50] | checked=true"],
        )


def dock_dump(*nodes):
    """A dump with one node per (resource-id, bounds)."""
    body = "".join(f'<node resource-id="{ident}" text="" content-desc="" bounds="{box}" />' for ident, box in nodes)
    return f'<hierarchy rotation="0">{body}</hierarchy>'


STRIP = ("dock_tab_strip", "[100,2200][900,2350]")
PILL = ("tab_abc", "[400,2215][700,2335]")
INACTIVE = ("tab_def", "[710,2215][824,2335]")


class DockTest(unittest.TestCase):
    def run_dock(self, dump):
        return subprocess.run([sys.executable, str(SCRIPT), "dock"], input=dump, capture_output=True, text=True)

    def test_prints_strip_pill_and_offset_on_one_line(self):
        done = self.run_dock(dock_dump(STRIP, INACTIVE, PILL, ("tab_card_x", "[0,0][1000,900]")))
        self.assertEqual(done.returncode, 0)
        self.assertEqual(
            done.stdout,
            "strip=[100,2200][900,2350] pill=tab_abc [400,2215][700,2335] offset=50px usable=[100,2200][900,2350]\n",
        )

    def test_usable_area_stops_at_the_add_tab_button(self):
        plus = ("dock_add_tab_button", "[815,2220][866,2330]")
        done = self.run_dock(dock_dump(STRIP, INACTIVE, PILL, plus))
        self.assertEqual(done.returncode, 0)
        self.assertEqual(
            done.stdout,
            "strip=[100,2200][900,2350] pill=tab_abc [400,2215][700,2335] offset=50px usable=[100,2200][815,2350]\n",
        )

    def test_usable_area_is_the_strip_without_the_add_tab_button(self):
        done = self.run_dock(dock_dump(STRIP, INACTIVE, PILL))
        self.assertEqual(done.returncode, 0)
        self.assertEqual(
            done.stdout,
            "strip=[100,2200][900,2350] pill=tab_abc [400,2215][700,2335] offset=50px usable=[100,2200][900,2350]\n",
        )

    def test_missing_strip_exits_1_with_the_message(self):
        done = self.run_dock(dock_dump(PILL))
        self.assertEqual((done.returncode, done.stderr.strip()), (1, "dock: the tab strip is not on screen"))

    def test_only_inactive_tabs_means_no_pill(self):
        done = self.run_dock(dock_dump(STRIP, INACTIVE))
        self.assertEqual((done.returncode, done.stderr.strip()), (1, "dock: the active pill is not on screen"))


TAG_DUMP = (
    '<hierarchy rotation="0">'
    '<node class="android.widget.FrameLayout" resource-id="" text="" content-desc="" bounds="[0,0][1080,2400]">'
    '<node class="android.webkit.WebView" resource-id="webview_tagged" text="" content-desc="" bounds="[0,100][1080,2000]">'
    '<node class="android.view.View" resource-id="page_tagged" text="" content-desc="" bounds="[0,300][500,400]" />'
    '<node class="android.view.View" resource-id="page_labelled" text="Page link" content-desc="" bounds="[0,500][500,600]" />'
    '</node>'
    '<node class="android.view.View" resource-id="dock_add_tab_button" text="" content-desc="" clickable="true"'
    ' bounds="[0,2100][300,2300]" />'
    '<node class="android.view.View" resource-id="dock_tab_1" text="Work" content-desc="" checkable="true"'
    ' checked="true" bounds="[300,2100][600,2300]" />'
    '<node class="android.view.View" resource-id="com.jestk.browser:id/menu" text="" content-desc=""'
    ' bounds="[600,2100][700,2300]" />'
    '<node class="android.view.View" resource-id="" text="Home" content-desc="" bounds="[700,2100][800,2300]" />'
    '</node>'
    '</hierarchy>'
)


class TestTagTest(unittest.TestCase):
    def listed(self, native=False):
        return list(ui_nodes.listed_nodes(ET.fromstring(TAG_DUMP), native=native))

    def test_unlabelled_tagged_native_node_is_listed_with_its_tag(self):
        self.assertIn(("", "", "[0,2100][300,2300]", None, "dock_add_tab_button"), self.listed())

    def test_tagged_node_listed_with_and_without_native(self):
        for native in (False, True):
            self.assertIn(("", "", "[0,2100][300,2300]", None, "dock_add_tab_button"), self.listed(native))

    def test_checked_node_keeps_checked_before_the_tag(self):
        self.assertIn(("Work", "", "[300,2100][600,2300]", "true", "dock_tab_1"), self.listed())

    def test_an_untagged_labelled_node_keeps_an_empty_tag(self):
        self.assertIn(("Home", "", "[700,2100][800,2300]", None, ""), self.listed())

    def test_a_tagged_labelled_node_is_listed_once_with_its_tag(self):
        self.assertEqual(sum(1 for row in self.listed() if row[4] == "dock_tab_1"), 1)

    def test_nodes_inside_the_webview_never_show_a_tag(self):
        listed = self.listed()
        self.assertNotIn(("", "", "[0,300][500,400]", None, "page_tagged"), listed)
        self.assertIn(("Page link", "", "[0,500][500,600]", None, ""), listed)

    def test_an_unlabelled_tagged_node_inside_the_webview_is_not_listed(self):
        self.assertFalse(any(bounds == "[0,300][500,400]" for _t, _d, bounds, _c, _g in self.listed()))

    def test_the_webview_node_itself_shows_no_tag(self):
        self.assertFalse(any(tag == "webview_tagged" for *_rest, tag in self.listed()))
        self.assertFalse(any(tag == "webview_tagged" for *_rest, tag in self.listed(native=True)))

    def test_android_resource_ids_are_not_tags_and_do_not_add_a_node(self):
        self.assertFalse(any(bounds == "[600,2100][700,2300]" for _t, _d, bounds, _c, _g in self.listed()))

    def test_cli_list_prints_the_id_after_checked(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "list", "--native"], input=TAG_DUMP, capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 0)
        self.assertEqual(
            done.stdout.splitlines(),
            [
                " |  | [0,2100][300,2300] | id=dock_add_tab_button",
                "Work |  | [300,2100][600,2300] | checked=true | id=dock_tab_1",
                "Home |  | [700,2100][800,2300]",
            ],
        )

    def test_cli_plain_list_keeps_the_page_labels_without_ids(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "list"], input=TAG_DUMP, capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 0)
        self.assertIn("Page link |  | [0,500][500,600]", done.stdout.splitlines())
        self.assertNotIn("id=page_tagged", done.stdout)


DUMPSYS_SAMPLE = SCRIPT.parent / "testdata" / "dumpsys_activity_component.txt"


class WebviewFromDumpsysTest(unittest.TestCase):
    """The sample is `dumpsys activity <component>` captured on a phone, where uiautomator reported
    the same WebView as [0,128][1220,2486]."""

    def test_sums_the_parent_offsets_and_skips_the_gone_webview(self):
        self.assertEqual(
            ui_nodes.webview_from_dumpsys(DUMPSYS_SAMPLE.read_text()), (0, 128, 1220, 2486)
        )

    def test_a_webview_under_a_hidden_ancestor_does_not_count(self):
        text = (
            "    View Hierarchy:\n"
            "      a.Decor{1 V.E...... ........ 0,0-100,200}\n"
            "        a.Holder{2 I.E...... ........ 0,50-100,200}\n"
            "          a.NestedWebView{3 V.E...... ........ 0,0-100,150}\n"
        )
        self.assertIsNone(ui_nodes.webview_from_dumpsys(text))

    def test_nested_offsets_add_up_and_the_largest_visible_one_wins(self):
        text = (
            "    View Hierarchy:\n"
            "      a.Decor{1 V.E...... ........ 0,0-100,200}\n"
            "        a.Holder{2 V.E...... ........ 10,20-100,200}\n"
            "          a.Layout{3 V.E...... ........ 5,7-90,180}\n"
            "            android.webkit.WebView{4 V.E...... ........ 1,2-31,52}\n"
            "          a.Layout{5 V.E...... ........ 0,100-90,180}\n"
            "            a.NestedWebView{6 V.E...... ........ 0,0-80,60}\n"
            "    Looper (main)\n"
            "      a.NestedWebView{7 V.E...... ........ 0,0-999,999}\n"
        )
        self.assertEqual(ui_nodes.webview_from_dumpsys(text), (10, 120, 90, 180))

    def test_no_hierarchy_means_none(self):
        self.assertIsNone(ui_nodes.webview_from_dumpsys("TASK 1:x id=1\n"))

    def test_cli_prints_the_bounds_and_exits_1_without_a_webview(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "webview-from-dumpsys"],
            input=DUMPSYS_SAMPLE.read_text(), capture_output=True, text=True,
        )
        self.assertEqual((done.returncode, done.stdout.strip()), (0, "0 128 1220 2486"))
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "webview-from-dumpsys"],
            input="nothing here", capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 1)


class OnScreenListTest(unittest.TestCase):
    """`list` drops nodes with zero area or entirely outside the window (PRO-394)."""

    DUMP = (
        '<hierarchy rotation="0">'
        '<node bounds="[0,0][1080,2400]" class="android.widget.FrameLayout">'
        '<node text="Shown" bounds="[10,10][200,80]" />'
        '<node text="Zero width" bounds="[300,10][300,80]" />'
        '<node text="Zero height" bounds="[10,500][200,500]" />'
        '<node text="Scrolled above" bounds="[10,-300][200,-200]" />'
        '<node text="Below" bounds="[10,2500][200,2600]" />'
        '<node text="Partly shown" bounds="[10,2380][200,2450]" />'
        '<node text="Checked" checkable="true" checked="true" bounds="[0,0][0,0]" />'
        '</node>'
        '</hierarchy>'
    )

    def test_only_visible_nodes_with_area_are_listed(self):
        listed = [text for text, *_ in ui_nodes.listed_nodes(ET.fromstring(self.DUMP))]
        self.assertEqual(listed, ["Shown", "Partly shown"])

    def test_cli_list_prints_no_empty_bounds(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "list"], input=self.DUMP, capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 0)
        self.assertEqual(
            done.stdout.splitlines(),
            ["Shown |  | [10,10][200,80]", "Partly shown |  | [10,2380][200,2450]"],
        )


CLEAR_DUMP = (
    '<hierarchy rotation="0">'
    '<node text="" content-desc="" bounds="[0,0][1080,2400]">'
    '<node text="Clear" content-desc="" bounds="[100,300][400,380]" />'
    '<node text="Clear History" content-desc="Clear" bounds="[100,500][900,600]" />'
    '<node text="Clear" content-desc="" bounds="[100,500][900,600]" />'
    '</node></hierarchy>'
)


class FindTest(unittest.TestCase):
    """find: exact text or content-desc, one target per bounds, exit 3 for several targets (PRO-407)."""

    def root(self, dump=CLEAR_DUMP):
        return ET.fromstring(dump)

    def test_one_text_match_taps_its_centre(self):
        dump = '<hierarchy><node text="Home" bounds="[0,0][100,50]" /></hierarchy>'
        self.assertEqual(ui_nodes.find_matches(self.root(dump), "Home"), [("Home", "", "[0,0][100,50]")])

    def test_partial_text_does_not_match(self):
        self.assertEqual(ui_nodes.find_matches(self.root(), "Clea"), [])

    def test_same_bounds_is_one_target(self):
        matches = ui_nodes.find_matches(self.root(), "Clear")
        self.assertEqual(len(matches), 2)  # the node at y=300, and the 500 row once (its two nodes share bounds)
        self.assertEqual(matches[1][2], "[100,500][900,600]")

    def test_desc_only_picks_the_content_desc_node(self):
        matches = ui_nodes.find_matches(self.root(), "Clear", by_desc=True)
        self.assertEqual(matches, [("Clear History", "Clear", "[100,500][900,600]")])

    def test_cli_ambiguous_label_exits_3_and_lists_candidates(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "find", "Clear"], input=CLEAR_DUMP, capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 3)
        self.assertEqual(done.stdout, "")
        self.assertIn("Clear History | Clear | [100,500][900,600]", done.stderr)

    def test_cli_desc_exits_0_with_the_centre(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "find", "--desc", "Clear"], input=CLEAR_DUMP, capture_output=True, text=True,
        )
        self.assertEqual((done.returncode, done.stdout.strip()), (0, "500 550"))

    def test_cli_missing_label_exits_1(self):
        done = subprocess.run(
            [sys.executable, str(SCRIPT), "find", "Nope"], input=CLEAR_DUMP, capture_output=True, text=True,
        )
        self.assertEqual(done.returncode, 1)


if __name__ == "__main__":
    unittest.main()
