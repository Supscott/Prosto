-- A limit of its own for one phone (the developer's, a tester's), in place of the free generations.
-- It is on the device row, so a reinstall keeps it.
alter table public.builder_devices add column free_limit integer check (free_limit >= 0);

create or replace function public.builder_remaining(p_device text, p_user uuid, p_free integer)
returns integer language sql stable set search_path = '' as $$
    select greatest(0,
        coalesce((select free_limit from public.builder_devices where device_hash = p_device), p_free) - greatest(
            coalesce((select used from public.builder_devices where device_hash = p_device), 0),
            coalesce((select used from public.builder_accounts where user_id = p_user), 0)));
$$;

-- For the SQL editor: select builder_set_limit('1a2b3c4d', 100). The code is what the app shows when
-- the generations run out; a null limit takes the phone back to the free ones.
create function public.builder_set_limit(p_code text, p_limit integer)
returns text language plpgsql set search_path = '' as $$
declare
    code text := lower(trim(p_code));
    found_devices integer;
begin
    if code !~ '^[0-9a-f]{8,64}$' then
        raise exception 'the code is at least 8 characters, 0-9 and a-f';
    end if;
    select count(*) into found_devices from public.builder_devices where device_hash like code || '%';
    if found_devices <> 1 then
        raise exception '% phones have this code', found_devices;
    end if;
    update public.builder_devices set free_limit = p_limit where device_hash like code || '%';
    return 'limit ' || coalesce(p_limit::text, 'default') || ', used ' ||
        (select used from public.builder_devices where device_hash like code || '%');
end;
$$;

revoke execute on function public.builder_set_limit from public, anon, authenticated, service_role;
