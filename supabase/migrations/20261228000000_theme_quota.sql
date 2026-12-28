-- Themes have generations of their own, next to the scripts' and never mixed with them. The table of
-- requests, the hourly limit, the limit per address and the daily cap are shared. The builder_*
-- functions, which count scripts, are not touched.
alter table public.builder_devices add column theme_used integer not null default 0;
alter table public.builder_devices add column theme_limit integer check (theme_limit >= 0);
alter table public.builder_accounts add column theme_used integer not null default 0;

create function public.theme_remaining(p_device text, p_user uuid, p_free integer)
returns integer language sql stable set search_path = '' as $$
    select greatest(0,
        coalesce((select theme_limit from public.builder_devices where device_hash = p_device), p_free) - greatest(
            coalesce((select theme_used from public.builder_devices where device_hash = p_device), 0),
            coalesce((select theme_used from public.builder_accounts where user_id = p_user), 0)));
$$;

-- Admits one call to the model, or says why not.
create function public.theme_begin(
    p_request_id text,
    p_device text,
    p_user uuid,
    p_mode text,
    p_input_hash text,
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
    -- The same locks as the scripts take, in the same order.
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
        if request.kind <> 'theme' or request.device_hash <> p_device or request.user_id is distinct from p_user
            or request.calls >= 2 or (not p_is_retry and request.input_hash <> p_input_hash) then
            return jsonb_build_object('status', 'duplicate');
        end if;
        update public.builder_requests set calls = calls + 1, status = 'pending' where request_id = p_request_id;
        return jsonb_build_object('status', 'ok');
    end if;
    if p_is_retry then
        return jsonb_build_object('status', 'duplicate');
    end if;

    select count(*) into pending from public.builder_requests
    where (device_hash = p_device or user_id = p_user)
        and kind = 'theme' and status = 'pending' and created_at > now() - interval '5 minutes';
    if public.theme_remaining(p_device, p_user, p_free) - pending <= 0 then
        return jsonb_build_object('status', 'limit');
    end if;

    insert into public.builder_requests (request_id, device_hash, user_id, mode, input_hash, calls, kind)
    values (p_request_id, p_device, p_user, p_mode, p_input_hash, 1, 'theme');
    return jsonb_build_object('status', 'ok');
end;
$$;

-- Records what the call cost and charges one generation for the first usable answer.
create function public.theme_finish(
    p_request_id text,
    p_device text,
    p_user uuid,
    p_ok boolean,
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
    where request_id = p_request_id and device_hash = p_device and user_id = p_user and kind = 'theme';
    if not found then
        return public.theme_remaining(p_device, p_user, p_free);
    end if;
    charge := p_ok and not request.charged;
    update public.builder_requests set
        status = case when p_ok or request.charged then 'ok' else 'failed' end,
        charged = request.charged or charge,
        tokens = tokens + p_tokens,
        cost = cost + p_cost
    where request_id = p_request_id;
    if charge then
        update public.builder_devices set theme_used = theme_used + 1 where device_hash = p_device;
        update public.builder_accounts set theme_used = theme_used + 1 where user_id = p_user;
    end if;
    return public.theme_remaining(p_device, p_user, p_free);
end;
$$;

-- The app could not use an answer even after its correction: the generation is given back.
-- The app's word cannot be checked, so only p_daily times a day.
create function public.theme_release(p_request_id text, p_device text, p_user uuid, p_daily integer, p_free integer)
returns integer language plpgsql set search_path = '' as $$
begin
    perform pg_advisory_xact_lock(hashtext(p_device));
    perform pg_advisory_xact_lock(hashtext(p_user::text));
    if (select count(*) from public.builder_requests
        where device_hash = p_device and kind = 'theme' and status = 'released' and created_at >= date_trunc('day', now())) < p_daily then
        update public.builder_requests set status = 'released', charged = false, calls = 2
        where request_id = p_request_id and device_hash = p_device and user_id = p_user and kind = 'theme' and charged and calls >= 2;
        if found then
            update public.builder_devices set theme_used = theme_used - 1 where device_hash = p_device;
            update public.builder_accounts set theme_used = theme_used - 1 where user_id = p_user;
        end if;
    end if;
    return public.theme_remaining(p_device, p_user, p_free);
end;
$$;

-- For the SQL editor, as builder_set_limit: select theme_set_limit('1a2b3c4d', 100).
create function public.theme_set_limit(p_code text, p_limit integer)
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
    update public.builder_devices set theme_limit = p_limit where device_hash like code || '%';
    return 'theme limit ' || coalesce(p_limit::text, 'default') || ', used ' ||
        (select theme_used from public.builder_devices where device_hash like code || '%');
end;
$$;

revoke execute on function public.theme_remaining, public.theme_begin, public.theme_finish, public.theme_release
    from public, anon, authenticated;
grant execute on function public.theme_remaining, public.theme_begin, public.theme_finish, public.theme_release
    to service_role;
revoke execute on function public.theme_set_limit from public, anon, authenticated, service_role;
