#!/usr/bin/env python3
"""Tests of the logging invariant."""

import unittest

from invariants_logging import raw_urls_in_log_calls


class RawUrlsInLogCalls(unittest.TestCase):
    def names(self, source):
        return [name for _, name in raw_urls_in_log_calls(source)]

    def test_interpolated_values_are_found(self):
        self.assertEqual(self.names('Log.d(TAG, "open $url")'), ["url"])
        self.assertEqual(self.names('Log.w(TAG, "for ${event.url} and $blobUrl", e)'), ["event.url", "blobUrl"])
        self.assertEqual(self.names('Log.d(TAG, "search \\"${event.query}\\"")'), ["event.query"])

    def test_concatenation_bare_arguments_and_wrapped_calls_are_found(self):
        self.assertEqual(self.names('Log.d(TAG, "open " + targetUri)'), ["targetUri"])
        self.assertEqual(self.names("Log.d(TAG, pageUrl)"), ["pageUrl"])
        self.assertEqual(self.names('Log.i(\n    TAG,\n    "at $finalUrl",\n)'), ["finalUrl"])

    def test_redacted_values_and_parts_of_a_url_pass(self):
        self.assertEqual(self.names('Log.d(TAG, "open ${UrlForLog.redact(url)}")'), [])
        self.assertEqual(self.names('Log.d(TAG, "host ${url.host}, ${query.length} chars")'), [])
        self.assertEqual(self.names('load("$url")'), [])

    def test_line_of_the_call_is_reported(self):
        self.assertEqual(raw_urls_in_log_calls('a\nb\nLog.d(TAG, "$url")'), [(3, "url")])


if __name__ == "__main__":
    unittest.main()
