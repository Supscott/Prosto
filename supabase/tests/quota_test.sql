-- Run by tools/supabase_test.sh on a throwaway Postgres.
\set ON_ERROR_STOP on
create function expect(label text, actual text, wanted text) returns void language plpgsql as $$
begin
    if actual is distinct from wanted then raise exception '%: got %, wanted %', label, actual, wanted; end if;
end $$;

create function begin_(id text, mode text default 'create', retry boolean default false, input text default 'i', script text default 's', cap numeric default 5, hourly int default 100)
returns text language sql as $$
    select public.builder_begin(id, 'dev', mode, input, script, retry, 3, hourly, cap, 0.01)->>'status';
$$;
create function finish_(id text, ok boolean default true, script text default 's', cost numeric default 0.003)
returns text language sql as $$ select public.builder_finish(id, 'dev', ok, script, 100, cost, 3)::text; $$;

select expect('repair of an unknown script', begin_('r0', 'repair'), 'unknown_script');
select expect('first', begin_('a'), 'ok');
select expect('first charged', finish_('a'), '2');
select expect('same request again', begin_('a'), 'ok');
select expect('not charged twice', finish_('a'), '2');
select expect('a third call is refused', begin_('a'), 'duplicate');
select expect('second', begin_('b'), 'ok');
select expect('another input under one id', begin_('b', input => 'other'), 'duplicate');
select expect('a failed answer is free', finish_('b', false), '2');
select expect('its correction', begin_('b', retry => true), 'ok');
select expect('charged once corrected', finish_('b'), '1');
select expect('a correction of nothing', begin_('z', retry => true), 'duplicate');
select expect('third', begin_('c'), 'ok');
select expect('pending counts against the limit', begin_('d'), 'limit');
select expect('third charged', finish_('c'), '0');
select expect('limit', begin_('e'), 'limit');
select expect('refine also costs', begin_('e', 'refine'), 'limit');
select expect('repair stays free', begin_('f', 'repair'), 'ok');
select expect('repair charges nothing', finish_('f'), '0');
select expect('release needs a failed correction', public.builder_release('a', 'other', 3, 3)::text, '3');
select expect('release', public.builder_release('b', 'dev', 3, 3)::text, '1');
select expect('released once', public.builder_release('b', 'dev', 3, 3)::text, '1');
select expect('rate', begin_('g', hourly => 3), 'rate');
select expect('daily cap', begin_('g', cap => 0.001), 'cap');
select 'quota tests passed';
