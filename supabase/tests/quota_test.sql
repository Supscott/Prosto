-- Run by tools/supabase_test.sh on a throwaway Postgres.
\set ON_ERROR_STOP on
create function expect(label text, actual text, wanted text) returns void language plpgsql as $$
begin
    if actual is distinct from wanted then raise exception '%: got %, wanted %', label, actual, wanted; end if;
end $$;

insert into auth.users values ('00000000-0000-0000-0000-000000000001'), ('00000000-0000-0000-0000-000000000002');

create function begin_(id text, mode text default 'create', retry boolean default false, input text default 'i', script text default 's', cap numeric default 5, hourly int default 100,
    usr uuid default '00000000-0000-0000-0000-000000000001', dev text default 'dev')
returns text language sql as $$
    select public.builder_begin(id, dev, usr, mode, input, script, retry, 3, hourly, cap, 0.01)->>'status';
$$;
create function finish_(id text, ok boolean default true, script text default 's', cost numeric default 0.003,
    usr uuid default '00000000-0000-0000-0000-000000000001', dev text default 'dev')
returns text language sql as $$ select public.builder_finish(id, dev, usr, ok, script, 100, cost, 3)::text; $$;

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
select expect('release needs a failed correction', public.builder_release('a', 'other', '00000000-0000-0000-0000-000000000001', 3, 3)::text, '0');
select expect('release', public.builder_release('b', 'dev', '00000000-0000-0000-0000-000000000001', 3, 3)::text, '1');
select expect('released once', public.builder_release('b', 'dev', '00000000-0000-0000-0000-000000000001', 3, 3)::text, '1');
select expect('rate', begin_('g', hourly => 3), 'rate');
select expect('daily cap', begin_('g', cap => 0.001), 'cap');
-- One generation was given back to this account and device: two are used.
select expect('a reinstall gives nothing back', public.builder_remaining('dev', '00000000-0000-0000-0000-000000000002', 3)::text, '1');
select expect('the account keeps its count on another phone', public.builder_remaining('new', '00000000-0000-0000-0000-000000000001', 3)::text, '1');
select expect('the last one, from a new account', begin_('h', usr => '00000000-0000-0000-0000-000000000002'), 'ok');
select expect('charged to the phone', finish_('h', usr => '00000000-0000-0000-0000-000000000002'), '0');
select expect('the old account is out too on this phone', begin_('i'), 'limit');
delete from auth.users where id = '00000000-0000-0000-0000-000000000002';
select expect('a deleted account keeps its costs', (select count(*) from public.builder_requests where request_id = 'h' and user_id is null)::text, '1');
insert into public.builder_devices (device_hash, used) values ('0123456789abcdef', 3);
select expect('out of free ones', public.builder_remaining('0123456789abcdef', null, 3)::text, '0');
select expect('a limit of its own', public.builder_set_limit('01234567', 100), 'limit 100, used 3');
select expect('counts what was used', public.builder_remaining('0123456789abcdef', null, 3)::text, '97');
select expect('admitted again', begin_('j', dev => '0123456789abcdef'), 'ok');
select expect('other phones keep the free ones', public.builder_remaining('other', null, 3)::text, '3');
select expect('taken back', public.builder_set_limit('01234567', null), 'limit default, used 3');
select expect('the app cannot set it', has_function_privilege('authenticated', 'public.builder_set_limit(text, integer)', 'execute')::text, 'false');
select expect('an address within its day', public.builder_ip_hit('ip', 2)::text, 'true');
select expect('its last call', public.builder_ip_hit('ip', 2)::text, 'true');
select expect('over the limit', public.builder_ip_hit('ip', 2)::text, 'false');
select expect('another address', public.builder_ip_hit('ip2', 2)::text, 'true');
select expect('the app cannot count', has_function_privilege('authenticated', 'public.builder_ip_hit(text, integer)', 'execute')::text, 'false');
select 'quota tests passed';
