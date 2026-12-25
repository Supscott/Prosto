-- Generations are counted per account (anonymous until the payments stage adds sign-in). The device
-- hash still counts the free ones, so that a reinstall, which makes a new account, gives none back.

create table public.builder_accounts (
    user_id uuid primary key references auth.users (id) on delete cascade,
    used integer not null default 0,
    created_at timestamptz not null default now()
);
alter table public.builder_accounts enable row level security;
revoke all on public.builder_accounts from anon, authenticated;
grant select, insert, update, delete on public.builder_accounts to service_role;

-- What is bought belongs to an account and comes with the payments stage.
alter table public.builder_devices drop column paid;
-- Kept when an account is deleted: the daily cap counts these rows.
alter table public.builder_requests add column user_id uuid references public.builder_accounts (user_id) on delete set null;
create index builder_requests_user_time on public.builder_requests (user_id, created_at);

drop function public.builder_remaining(text, integer);
drop function public.builder_begin(text, text, text, text, text, boolean, integer, integer, numeric, numeric);
drop function public.builder_finish(text, text, boolean, text, integer, numeric, integer);
drop function public.builder_release(text, text, integer, integer);

create function public.builder_remaining(p_device text, p_user uuid, p_free integer)
returns integer language sql stable set search_path = '' as $$
    select greatest(0, p_free - greatest(
        coalesce((select used from public.builder_devices where device_hash = p_device), 0),
        coalesce((select used from public.builder_accounts where user_id = p_user), 0)));
$$;

-- Admits one call to the model, or says why not.
create function public.builder_begin(
    p_request_id text,
    p_device text,
    p_user uuid,
    p_mode text,
    p_input_hash text,
    p_script_hash text,
    p_is_retry boolean,
    p_free integer,
    p_hourly integer,
    p_daily_cap numeric,
    p_call_estimate numeric
) returns jsonb language plpgsql set search_path = '' as $$
declare
    request public.builder_requests%rowtype;
    pending integer;
    spent numeric;
begin
    -- One at a time per device and account, so parallel requests cannot spend the same generation.
    perform pg_advisory_xact_lock(hashtext(p_device));
    perform pg_advisory_xact_lock(hashtext(p_user::text));
    insert into public.builder_devices (device_hash) values (p_device) on conflict do nothing;
    insert into public.builder_accounts (user_id) values (p_user) on conflict do nothing;

    if (select count(*) from public.builder_requests
        where (device_hash = p_device or user_id = p_user) and created_at > now() - interval '1 hour') >= p_hourly then
        return jsonb_build_object('status', 'rate');
    end if;

    select coalesce(sum(case when status = 'pending' then p_call_estimate else cost end), 0) into spent
    from public.builder_requests where created_at >= date_trunc('day', now());
    if spent >= p_daily_cap then
        return jsonb_build_object('status', 'cap');
    end if;

    select * into request from public.builder_requests where request_id = p_request_id;
    if found then
        -- The same request again (a lost answer), or its one correction: never charged twice.
        if request.device_hash <> p_device or request.user_id is distinct from p_user or request.calls >= 2
            or (not p_is_retry and request.input_hash <> p_input_hash) then
            return jsonb_build_object('status', 'duplicate');
        end if;
        update public.builder_requests set calls = calls + 1, status = 'pending' where request_id = p_request_id;
        return jsonb_build_object('status', 'ok');
    end if;
    if p_is_retry then
        return jsonb_build_object('status', 'duplicate');
    end if;

    if p_mode = 'repair' then
        if not exists (select 1 from public.builder_scripts where device_hash = p_device and script_hash = p_script_hash) then
            return jsonb_build_object('status', 'unknown_script');
        end if;
    else
        select count(*) into pending from public.builder_requests
        where (device_hash = p_device or user_id = p_user)
            and status = 'pending' and mode <> 'repair' and created_at > now() - interval '5 minutes';
        if public.builder_remaining(p_device, p_user, p_free) - pending <= 0 then
            return jsonb_build_object('status', 'limit');
        end if;
    end if;

    insert into public.builder_requests (request_id, device_hash, user_id, mode, input_hash, calls)
    values (p_request_id, p_device, p_user, p_mode, p_input_hash, 1);
    return jsonb_build_object('status', 'ok');
end;
$$;

-- Records what the call cost and charges one generation for the first usable answer.
create function public.builder_finish(
    p_request_id text,
    p_device text,
    p_user uuid,
    p_ok boolean,
    p_script_hash text,
    p_tokens integer,
    p_cost numeric,
    p_free integer
) returns integer language plpgsql set search_path = '' as $$
declare
    request public.builder_requests%rowtype;
    charge boolean;
begin
    perform pg_advisory_xact_lock(hashtext(p_device));
    perform pg_advisory_xact_lock(hashtext(p_user::text));
    select * into request from public.builder_requests
    where request_id = p_request_id and device_hash = p_device and user_id = p_user;
    if not found then
        return public.builder_remaining(p_device, p_user, p_free);
    end if;
    charge := p_ok and not request.charged and request.mode <> 'repair';
    update public.builder_requests set
        status = case when p_ok or request.charged then 'ok' else 'failed' end,
        charged = request.charged or charge,
        tokens = tokens + p_tokens,
        cost = cost + p_cost
    where request_id = p_request_id;
    if charge then
        update public.builder_devices set used = used + 1 where device_hash = p_device;
        update public.builder_accounts set used = used + 1 where user_id = p_user;
    end if;
    if p_ok and request.mode = 'create' then
        insert into public.builder_scripts (device_hash, script_hash) values (p_device, p_script_hash) on conflict do nothing;
    end if;
    return public.builder_remaining(p_device, p_user, p_free);
end;
$$;

-- The app could not use an answer even after its correction: the generation is given back.
-- The app's word cannot be checked, so only p_daily times a day.
create function public.builder_release(p_request_id text, p_device text, p_user uuid, p_daily integer, p_free integer)
returns integer language plpgsql set search_path = '' as $$
begin
    perform pg_advisory_xact_lock(hashtext(p_device));
    perform pg_advisory_xact_lock(hashtext(p_user::text));
    if (select count(*) from public.builder_requests
        where device_hash = p_device and status = 'released' and created_at >= date_trunc('day', now())) < p_daily then
        update public.builder_requests set status = 'released', charged = false, calls = 2
        where request_id = p_request_id and device_hash = p_device and user_id = p_user and charged and calls >= 2;
        if found then
            update public.builder_devices set used = used - 1 where device_hash = p_device;
            update public.builder_accounts set used = used - 1 where user_id = p_user;
        end if;
    end if;
    return public.builder_remaining(p_device, p_user, p_free);
end;
$$;

revoke execute on function public.builder_remaining, public.builder_begin, public.builder_finish, public.builder_release
    from public, anon, authenticated;
grant execute on function public.builder_remaining, public.builder_begin, public.builder_finish, public.builder_release
    to service_role;
