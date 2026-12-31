-- What each generation was for. Themes will share the accounting and the daily cap, through their own
-- function; how they are paid for is not decided.
alter table public.builder_requests
    add column kind text not null default 'script' check (kind in ('script', 'theme'));
