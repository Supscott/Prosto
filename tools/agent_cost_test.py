#!/usr/bin/env python3
"""Tests the weights and prices of tools/agent_cost.py. Run: python3 tools/agent_cost_test.py"""
import unittest

from agent_cost import message_cost

MTOK = 1_000_000


class MessageCostTest(unittest.TestCase):
    def test_cache_read_and_hour_write_use_model_prices(self):
        usage = {"cache_read_input_tokens": MTOK, "cache_creation_input_tokens": 2 * MTOK,
                 "cache_creation": {"ephemeral_1h_input_tokens": MTOK}, "output_tokens": MTOK}
        # Opus 5.5 per MTok: read $0.20, 5-minute write $5, 1-hour write $8, output $20.
        self.assertAlmostEqual(message_cost("claude-opus-5-5", usage)[1], 0.20 + 5 + 8 + 20)
        self.assertAlmostEqual(message_cost("claude-sonnet-5-5", usage)[1], 0.10 + 2.5 + 4 + 10)

    def test_haiku_long_prompt_costs_five_times_as_much(self):
        short = message_cost("claude-haiku-5-5", {"input_tokens": 100_000})[1]
        long = message_cost("claude-haiku-5-5", {"input_tokens": 100_001})[1]
        self.assertAlmostEqual(short, 0.01)
        self.assertAlmostEqual(long, 0.0500005)

    def test_unknown_model_has_units_but_no_price(self):
        self.assertEqual(message_cost("other", {"cache_read_input_tokens": 100}), (10.0, None))


if __name__ == "__main__":
    unittest.main()
