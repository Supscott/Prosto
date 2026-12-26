-- Calls are also counted per address. Only a salted hash is kept, for a day.
create table public.builder_ips (
    ip_hash text not null,
    day date not null default current_date,
    calls integer not null default 0,
    primary key (ip_hash, day)
);
alter table public.builder_ips enable row level security;
revoke all on public.builder_ips from anon, authenticated;
grant select, insert, update, delete on public.builder_ips to service_role;

-- Counts one call; false when the address has had its p_daily for today.
create function public.builder_ip_hit(p_ip text, p_daily integer)
returns boolean language plpgsql set search_path = '' as $$
declare
    made integer;
begin
    delete from public.builder_ips where day < current_date;
    insert into public.builder_ips (ip_hash, calls) values (p_ip, 1)
    on conflict (ip_hash, day) do update set calls = builder_ips.calls + 1
    returning calls into made;
    return made <= p_daily;
end;
$$;

revoke execute on function public.builder_ip_hit from public, anon, authenticated;
grant execute on function public.builder_ip_hit to service_role;
