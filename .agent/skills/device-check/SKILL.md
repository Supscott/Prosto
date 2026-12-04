---
name: device-check
description: Drive the connected Android phone yourself to check Prosto (install, smoke test, page and UI probes, logs, short recordings). Normally device checks go to the prosto-device agent; use this skill only when the main session must touch the phone directly.
---

# Device checks from the main session

Usually write a checklist and hand it to the `prosto-device` agent (one at a time, main checkout).
Drive the phone yourself only for a quick probe or when debugging needs a tight loop.

The rules are in [`.claude/agents/prosto-device.md`](../../../.claude/agents/prosto-device.md)
(Setup and Rules sections): read them first. They hold in the main session too, except that you
may edit code. `tools/device.sh help` lists the commands.

Additions for the main session:
- `rtk tools/device.sh hold` before a series of checks: the display goes off and the phone stays
  unlocked (on a charger, up to 3 h). `release` when done. Pressing the power button ends it:
  unlock and `hold` again.
- `rtk tools/smoke.sh` after changes to WebView attachment, tab switching, intents or the Activity.
- Short animations (200–300 ms): `tools/device.sh record <ms> -- <cmd>` instead of `shot`. Motion
  and look are judged by the user; you check numbers and static layout.
- `tools/device.sh fps [s]`: judge by the UI frames/s; `wake` warns about battery saver.
- Fullscreen needs a real gesture: inject a button whose handler calls `requestFullscreen()` and
  press it with `tap <url-prefix> <selector>` (`CDP_GESTURE=1` is not enough).
- `secure off` lets `shot` capture incognito (debug build); `secure on` afterwards.
- CDP tracing, cookies, storage: the `adb-webview-testing` skill.
