-- Generation limits of the AI builder. No request text and no page structure is stored: only time,
-- tokens, cost, status and anonymous hashes.

create table public.builder_devices (
    device_hash text primary key,
    used integer not null default 0,
    -- Bought generations; filled by the payments stage.
    paid integer not null default 0,
    created_at timestamptz not null default now()
);

create table public.builder_requests (
    request_id text primary key,
    device_hash text not null references public.builder_devices (device_hash) on delete cascade,
    mode text not null check (mode in ('create', 'refine', 'repair')),
    -- Of the input, so a request id cannot be reused for another request.
    input_hash text not null,
    status text not null default 'pending' check (status in ('pending', 'ok', 'failed', 'released')),
    charged boolean not null default false,
    calls integer not null default 0,
    tokens integer not null default 0,
    cost numeric not null default 0,
    created_at timestamptz not null default now()
);

create index builder_requests_device_time on public.builder_requests (device_hash, created_at);
create index builder_requests_time on public.builder_requests (created_at);

-- A first request that has been answered: only such a script can be repaired for free.
create table public.builder_scripts (
    device_hash text not null references public.builder_devices (device_hash) on delete cascade,
    script_hash text not null,
    primary key (device_hash, script_hash)
);

-- Only the Edge Function, with the secret key, reads or writes these.
alter table public.builder_devices enable row level security;
alter table public.builder_requests enable row level security;
alter table public.builder_scripts enable row level security;
revoke all on public.builder_devices, public.builder_requests, public.builder_scripts from anon, authenticated;
grant select, insert, update, delete on public.builder_devices, public.builder_requests, public.builder_scripts to service_role;

create function public.builder_remaining(p_device text, p_free integer)
returns integer language sql stable set search_path = '' as $$
    select greatest(0, p_free + coalesce((select paid - used from public.builder_devices where device_hash = p_device), 0));
$$;

-- Admits one call to the model, or says why not.
create function public.builder_begin(
    p_request_id text,
    p_device text,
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
    -- One at a time per device, so parallel requests cannot spend the same generation.
    perform pg_advisory_xact_lock(hashtext(p_device));
    insert into public.builder_devices (device_hash) values (p_device) on conflict do nothing;

    if (select count(*) from public.builder_requests
        where device_hash = p_device and created_at > now() - interval '1 hour') >= p_hourly then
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
        if request.device_hash <> p_device or request.calls >= 2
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
        where device_hash = p_device and status = 'pending' and mode <> 'repair' and created_at > now() - interval '5 minutes';
        if public.builder_remaining(p_device, p_free) - pending <= 0 then
            return jsonb_build_object('status', 'limit');
        end if;
    end if;

    insert into public.builder_requests (request_id, device_hash, mode, input_hash, calls)
    values (p_request_id, p_device, p_mode, p_input_hash, 1);
    return jsonb_build_object('status', 'ok');
end;
$$;

-- Records what the call cost and charges one generation for the first usable answer.
create function public.builder_finish(
    p_request_id text,
    p_device text,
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
    select * into request from public.builder_requests where request_id = p_request_id and device_hash = p_device;
    if not found then
        return public.builder_remaining(p_device, p_free);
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
    end if;
    if p_ok and request.mode = 'create' then
        insert into public.builder_scripts (device_hash, script_hash) values (p_device, p_script_hash) on conflict do nothing;
    end if;
    return public.builder_remaining(p_device, p_free);
end;
$$;

-- The app could not use an answer even after its correction: the generation is given back.
-- The app's word cannot be checked, so only p_daily times a day.
create function public.builder_release(p_request_id text, p_device text, p_daily integer, p_free integer)
returns integer language plpgsql set search_path = '' as $$
begin
    perform pg_advisory_xact_lock(hashtext(p_device));
    if (select count(*) from public.builder_requests
        where device_hash = p_device and status = 'released' and created_at >= date_trunc('day', now())) < p_daily then
        update public.builder_requests set status = 'released', charged = false, calls = 2
        where request_id = p_request_id and device_hash = p_device and charged and calls >= 2;
        if found then
            update public.builder_devices set used = used - 1 where device_hash = p_device;
        end if;
    end if;
    return public.builder_remaining(p_device, p_free);
end;
$$;

revoke execute on function public.builder_remaining, public.builder_begin, public.builder_finish, public.builder_release
    from public, anon, authenticated;
grant execute on function public.builder_remaining, public.builder_begin, public.builder_finish, public.builder_release
    to service_role;
