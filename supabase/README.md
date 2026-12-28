# AI builder server

`functions/scripts-generate` answers the app's builder: it holds the OpenRouter key, writes the prompt,
checks generated code and counts generations (3 free; repair is free; a daily spending cap).
Request texts and page structure are not stored.

`functions/_shared` is what any generator uses: the call to the model, accounts, limits and spending.
Each request is stored with its `kind`; themes will be a function of their own.

Test without Supabase: `tools/supabase_test.sh` (needs `deno` and a local Postgres).

## Accounts
At its first builder request the app signs in anonymously and sends the account's token. Generations are
counted on the account, and the free ones also on a hash of ANDROID_ID, so a reinstall gives none back.
Sign-in comes with payments: the same account becomes permanent, and the app then needs account deletion.

## A limit of one's own
When the generations run out, the app shows the phone's code. In the Supabase SQL editor:
`select builder_set_limit('<code>', 100);` (`null` takes it back). The limit counts all generations of
the phone, the used ones too, and survives a reinstall. The hourly limit and the daily cap still apply.

## Deployed
Project `prosto-builder`.
- Secrets: `OPENROUTER_API_KEY`; optional `DAILY_CAP_USD` (2), `HOURLY_LIMIT` (20), `FREE_GENERATIONS` (3), `BUILDER_MODEL`, `ADDRESS_DAILY_LIMIT` (100 calls a day from one address).
- Authentication settings: anonymous sign-ins on.
- The functions answer only the app that Google Play installed (`functions/_shared/integrity.ts`): the app sends a Play
  Integrity token made for that very request, and the server has Google read it. Secrets: `GOOGLE_SERVICE_ACCOUNT`, the
  whole JSON key of a service account in the Cloud project linked to the app in Play Console; `TRUSTED_DEVICES`,
  comma-separated `device_hash` values that need no token (a developer's phone); `ALLOW_UNVERIFIED_APPS=true` lets
  every build in and only logs what Google says. With neither the key nor that switch the functions answer 503.
- The Play bundle is the `play` build type (`./gradlew bundlePlay`); it reads `builder.serverUrl`, `builder.serverKey` and
  `play.cloudProjectNumber` from `local.properties`. `release`, for F-Droid and GitHub, has no Google library and no builder.
- Themes: `functions/themes-generate` (Muse Ember; `THEMES_MODEL` overrides it) takes the words, the browser's language
  and, for a change, the theme itself; it answers with the theme's JSON or the changed part of it. Its generations are
  counted apart from the scripts' (`theme_*` functions, `FREE_THEMES`, 3 by default; more for one phone:
  `select theme_set_limit('<code>', 100)`). The hourly limit, the limit per address and the daily cap are shared.
- App (debug builds), in `local.properties`: `builder.serverUrl=https://<ref>.supabase.co/functions/v1/scripts-generate`
  and `builder.serverKey=<publishable key>`.
