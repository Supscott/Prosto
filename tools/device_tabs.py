#!/usr/bin/env python3
"""Joins the app's tab table with the WebView pages for `tools/device.sh tabs` (PRO-394).

    device_tabs.py <db-copy>      pages (the `device.sh pages` lines) on stdin

<db-copy> is the app's Room database copied off the phone with its -wal and -shm (run-as); it is read
here with sqlite3. Prints one line per tab:

    <tab id> <active|-> <visible|hidden|no-page|ambiguous> <url>

A tab and a page belong together when their URLs are equal. When two tabs share a URL, or two pages
do, every such line says "ambiguous" instead of guessing which one a page is. "no-page" means no
WebView page has the tab's URL (the tab is not loaded, or it is a native page).

Run the tests with: python3 -m unittest discover -s tools -p 'device_tabs_test.py'
"""

import sqlite3
import sys
from collections import Counter, defaultdict


def read_tabs(db_path):
    """(id, url, active) per row of the tabs table, in the table's order."""
    con = sqlite3.connect(db_path)
    try:
        rows = con.execute("SELECT id, url, isActive FROM tabs").fetchall()
    finally:
        con.close()
    return [(tab_id, url or "", bool(active)) for tab_id, url, active in rows]


def read_pages(text):
    """(state, url) per `device.sh pages` line; other lines are ignored."""
    pages = []
    for line in text.splitlines():
        parts = line.split(None, 1)
        if len(parts) == 2 and parts[0] in ("visible", "hidden"):
            pages.append((parts[0], parts[1].strip()))
    return pages


def describe(tabs, pages):
    """The output lines, one per tab, in the order of `tabs`."""
    tab_count = Counter(url for _tab_id, url, _active in tabs)
    states_by_url = defaultdict(list)
    for state, url in pages:
        states_by_url[url].append(state)
    lines = []
    for tab_id, url, active in tabs:
        mark = "active" if active else "-"
        states = states_by_url.get(url, [])
        if tab_count[url] > 1 or len(states) > 1:
            state = "ambiguous"
        elif states:
            state = states[0]
        else:
            state = "no-page"
        lines.append(f"{tab_id} {mark} {state} {url}")
    return lines


def main(argv, stdin_text):
    if len(argv) != 2:
        print("usage: device_tabs.py <db-copy> (pages on stdin)", file=sys.stderr)
        return 2
    try:
        tabs = read_tabs(argv[1])
    except sqlite3.Error as error:
        print(f"tabs: cannot read the tab table ({error})", file=sys.stderr)
        return 1
    for line in describe(tabs, read_pages(stdin_text)):
        print(line)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv, sys.stdin.read()))
