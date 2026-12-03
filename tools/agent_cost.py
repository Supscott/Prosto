#!/usr/bin/env python3
"""Token cost of subagent runs, read from their JSONL transcripts.

Usage: python3 tools/agent_cost.py <transcript.jsonl> [...]

A background agent's transcript is the `output_file` its launch result names. For each file
this prints the model, the API turns, the raw token counts, one weighted figure in
"input-token units" and, for the models in PRICES, the cost in US dollars at API prices.

units = input + read x cache reads + 1.25 x 5-minute cache writes + 2 x 1-hour cache writes
+ 5 x output, where read is the model's cache-read price over its input price. Compare units
within one model; compare dollars across models. Units logged before 2026-12-03 counted every
cache read at 0.1 and every write at 1.25.

Every turn re-reads the whole context from the cache, so fewer turns and a smaller context
(a fresh agent instead of continuing one with a long history) are what lower the cost.
"""
import json
import sys
from collections import Counter


# model id prefix -> (input $ per MTok, cache-read price / input price). Output is 5 x input.
PRICES = {
    "claude-opus-5-5": (4.0, 0.05),
    "claude-sonnet-5-5": (2.0, 0.05),
    "claude-haiku-5-5": (0.10, 0.1),
}
# Haiku 5.5 costs 5 x as much for a request whose prompt is longer than this.
HAIKU_LONG_PROMPT = 100_000


def message_cost(model, usage):
    """(units, dollars or None) of one API message."""
    price = next((v for k, v in PRICES.items() if model.startswith(k)), None)
    fresh = usage.get("input_tokens", 0)
    read = usage.get("cache_read_input_tokens", 0)
    written = usage.get("cache_creation_input_tokens", 0)
    hour = (usage.get("cache_creation") or {}).get("ephemeral_1h_input_tokens", 0)
    units = (fresh + (price[1] if price else 0.1) * read + 1.25 * (written - hour) + 2 * hour
             + 5 * usage.get("output_tokens", 0))
    if not price:
        return units, None
    long = model.startswith("claude-haiku-5-5") and fresh + read + written > HAIKU_LONG_PROMPT
    return units, units * price[0] * (5 if long else 1) / 1e6


def summarize(path):
    seen, tools, models = set(), Counter(), Counter()
    tok = Counter()
    units, usd, unpriced = 0, 0, False
    with open(path) as f:
        for line in f:
            try:
                msg = json.loads(line).get("message") or {}
            except ValueError:
                continue
            usage, mid = msg.get("usage"), msg.get("id")
            if usage and mid not in seen:
                seen.add(mid)
                model = msg.get("model", "?")
                models[model] += 1
                tok["in"] += usage.get("input_tokens", 0)
                tok["out"] += usage.get("output_tokens", 0)
                tok["cache_read"] += usage.get("cache_read_input_tokens", 0)
                tok["cache_write"] += usage.get("cache_creation_input_tokens", 0)
                u, d = message_cost(model, usage)
                units += u
                usd += d or 0
                # "<synthetic>" records carry no tokens and must not hide the total.
                unpriced = unpriced or (d is None and u > 0)
            content = msg.get("content")
            if isinstance(content, list):
                for c in content:
                    if isinstance(c, dict) and c.get("type") == "tool_use":
                        tools[c["name"]] += 1
    model = models.most_common(1)[0][0] if models else "?"
    top = ", ".join(f"{n}:{c}" for n, c in tools.most_common(5))
    print(f"{path.rsplit('/', 1)[-1][:16]:16} {model:24} turns={len(seen):3} "
          f"out={tok['out']:>7} cache_read={tok['cache_read']:>9} cache_write={tok['cache_write']:>7} "
          f"units={units / 1000:7.0f}k usd={'?' if unpriced else format(usd, '.2f')}  tools[{top}]")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for p in sys.argv[1:]:
        summarize(p)
