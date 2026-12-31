#!/usr/bin/env bash
# Tests of the AI builder's server: the function with deno, the limits on a throwaway local Postgres.
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C
PG="${PG_BIN:-/opt/homebrew/opt/postgresql@16/bin}"
(cd supabase/functions && deno test --allow-read)
data="$(mktemp -d)"
trap '"$PG/pg_ctl" -D "$data" -m immediate stop >/dev/null 2>&1 || true; rm -rf "$data"' EXIT
"$PG/initdb" -D "$data" -U postgres >/dev/null
"$PG/pg_ctl" -D "$data" -o "-k $data -h ''" -l "$data/log" -w start >/dev/null
run() { "$PG/psql" -h "$data" -U postgres -q -v ON_ERROR_STOP=1 "$@"; }
# The roles and the accounts table Supabase has and the migrations name.
run -c "create role anon; create role authenticated; create role service_role;"
run -c "create schema auth; create table auth.users (id uuid primary key);"
for migration in supabase/migrations/*.sql; do run -f "$migration"; done
run -At -f supabase/tests/quota_test.sql | grep "passed"
