-- TrackPage: Supabase の SQL Editor で実行
create table if not exists public.track_pages (
  slug          text primary key,
  data          jsonb not null,
  edit_key_hash text not null,
  is_pro        boolean not null default false,
  views         integer not null default 0,
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now()
);

-- サーバー(service_role)からのみアクセス。匿名キーでは読み書き不可。
alter table public.track_pages enable row level security;

create or replace function public.increment_track_page_views(p_slug text)
returns void language sql security definer set search_path = public as $$
  update public.track_pages set views = views + 1 where slug = p_slug;
$$;
revoke all on function public.increment_track_page_views(text) from public, anon, authenticated;
