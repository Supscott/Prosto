# AI builder server

`functions/scripts-generate` answers the app's builder: it holds the OpenRouter key, writes the prompt,
checks generated code and counts generations (3 free; repair is free; a daily spending cap).
Request texts and page structure are not stored.

Test without Supabase: `tools/supabase_test.sh` (needs `deno` and a local Postgres).

## Before it can be deployed
- Choose the Supabase project, apply `migrations/`, deploy the function.
- Secrets: `OPENROUTER_API_KEY`; optional `DAILY_CAP_USD` (2), `HOURLY_LIMIT` (20), `FREE_GENERATIONS` (3), `BUILDER_MODEL`.
- `ALLOW_UNVERIFIED_APPS=true` is needed for the functions to answer; without it they return 503.
- App: put `builder.serverUrl=https://<ref>.supabase.co/functions/v1/scripts-generate` in `local.properties`.
