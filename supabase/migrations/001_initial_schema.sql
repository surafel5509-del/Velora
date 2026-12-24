-- ===========================================================================
-- Velora — initial schema
--
-- Run this in the Supabase SQL editor (Dashboard → SQL → New query → paste →
-- Run), or with `supabase db push` after `supabase link`.
--
-- Safe to re-run: every statement is idempotent.
--
-- EVERY object here is prefixed `velora_` — tables, indexes, triggers,
-- functions, Storage buckets and policies. That is deliberate. This project
-- may already host other applications, and indeed the project this was deployed
-- to already had a `profiles` table, `handle_new_user` and `touch_updated_at`
-- routines, and a `delete-account` Edge Function. The prefix guarantees Velora
-- only ever creates and touches its own objects.
--
-- It matches the Android app's data layer exactly — see
-- core/network/src/main/java/com/velora/core/network/supabase/rest/dto/RestDtos.kt
-- ===========================================================================

create extension if not exists "pgcrypto";

-- ---------------------------------------------------------------------------
-- Helper: keep updated_at fresh
-- ---------------------------------------------------------------------------
create or replace function public.velora_set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- ---------------------------------------------------------------------------
-- Profiles — several viewing profiles per account (owner + kids profiles).
-- user_id is the Supabase Auth user who owns them.
--
-- pin_hash is a salted SHA-256 of the 4-digit parental PIN. The PIN itself is
-- never stored anywhere.
-- ---------------------------------------------------------------------------
create table if not exists public.velora_profiles (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  name text not null,
  avatar_url text,
  is_kids boolean not null default false,
  is_owner boolean not null default false,
  pin_hash text,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists velora_profiles_user_id_idx on public.velora_profiles(user_id);

-- ---------------------------------------------------------------------------
-- Catalog — curated by the admin panel (Phase 6). The app also reads TMDB
-- through the tmdb-proxy function, so these tables may start out empty.
-- ---------------------------------------------------------------------------
create table if not exists public.velora_categories (
  id bigint generated always as identity primary key,
  name text not null,
  slug text not null unique,
  sort_order integer not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.velora_movies (
  id uuid primary key default gen_random_uuid(),
  tmdb_id integer not null unique,
  title text not null,
  overview text,
  poster_url text,
  backdrop_url text,
  release_date date,
  rating numeric(3,1) not null default 0,
  vote_count integer not null default 0,
  duration_minutes integer,
  genres text[] not null default '{}',
  language text,
  stream_path text,
  is_published boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists velora_movies_tmdb_id_idx on public.velora_movies(tmdb_id);
create index if not exists velora_movies_published_idx on public.velora_movies(is_published);

create table if not exists public.velora_series (
  id uuid primary key default gen_random_uuid(),
  tmdb_id integer not null unique,
  title text not null,
  overview text,
  poster_url text,
  backdrop_url text,
  first_air_date date,
  rating numeric(3,1) not null default 0,
  vote_count integer not null default 0,
  genres text[] not null default '{}',
  language text,
  number_of_seasons integer,
  is_published boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists velora_series_tmdb_id_idx on public.velora_series(tmdb_id);
create index if not exists velora_series_published_idx on public.velora_series(is_published);

create table if not exists public.velora_episodes (
  id uuid primary key default gen_random_uuid(),
  series_id uuid not null references public.velora_series(id) on delete cascade,
  season_number integer not null,
  episode_number integer not null,
  title text,
  overview text,
  still_url text,
  duration_minutes integer,
  aired_at date,
  stream_path text,
  created_at timestamptz not null default now(),
  unique (series_id, season_number, episode_number)
);
create index if not exists velora_episodes_series_idx on public.velora_episodes(series_id);

-- ---------------------------------------------------------------------------
-- User data — every row belongs to exactly one auth user (enforced by RLS).
--
-- media_type is 'movie' or 'tv', matching TMDB and the app's wire format.
-- ---------------------------------------------------------------------------
create table if not exists public.velora_my_list (
  user_id uuid not null references auth.users(id) on delete cascade,
  tmdb_id integer not null,
  media_type text not null check (media_type in ('movie', 'tv', 'series')),
  title text not null,
  poster_path text,
  backdrop_path text,
  rating numeric(4,2),
  release_date text,
  overview text,
  duration_minutes integer,
  language text,
  number_of_seasons integer,
  added_at timestamptz not null default now(),
  primary key (user_id, tmdb_id, media_type)
);
create index if not exists velora_my_list_user_idx on public.velora_my_list(user_id, added_at desc);

create table if not exists public.velora_watch_history (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  tmdb_id integer not null,
  media_type text not null check (media_type in ('movie', 'tv', 'series')),
  title text,
  poster_path text,
  watched_at timestamptz not null default now(),
  duration_watched_seconds integer not null default 0,
  completed boolean not null default false
);
create index if not exists velora_watch_history_user_idx
  on public.velora_watch_history(user_id, watched_at desc);

-- Resume position, synced across devices via Realtime.
-- Movies use season_number = 0 / episode_number = 0.
create table if not exists public.velora_watch_progress (
  user_id uuid not null references auth.users(id) on delete cascade,
  tmdb_id integer not null,
  media_type text not null check (media_type in ('movie', 'tv', 'series')),
  season_number integer not null default 0,
  episode_number integer not null default 0,
  position_seconds bigint not null default 0,
  duration_seconds bigint not null default 0,
  updated_at timestamptz not null default now(),
  primary key (user_id, tmdb_id, media_type, season_number, episode_number)
);

create table if not exists public.velora_user_preferences (
  user_id uuid primary key references auth.users(id) on delete cascade,
  language text not null default 'en',
  dark_theme boolean not null default true,
  preferred_quality text not null default 'auto',
  data_saver boolean not null default false,
  wifi_only_downloads boolean not null default true,
  autoplay_next_episode boolean not null default true,
  subtitles_enabled boolean not null default false,
  updated_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- Banners + notifications
-- ---------------------------------------------------------------------------
create table if not exists public.velora_banners (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  subtitle text,
  image_url text not null,
  tmdb_id integer,
  media_type text check (media_type in ('movie', 'tv', 'series')),
  sort_order integer not null default 0,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

-- user_id NULL means a broadcast notification.
create table if not exists public.velora_notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid references auth.users(id) on delete cascade,
  title text not null,
  body text,
  image_url text,
  data jsonb not null default '{}',
  is_read boolean not null default false,
  created_at timestamptz not null default now()
);
create index if not exists velora_notifications_user_idx
  on public.velora_notifications(user_id, created_at desc);

-- Public web deletion requests (web/delete-account.html). Anyone may submit;
-- only the service role (admin) can read or change them.
create table if not exists public.velora_deletion_requests (
  id uuid primary key default gen_random_uuid(),
  email text not null,
  reason text,
  status text not null default 'pending'
    check (status in ('pending', 'completed', 'rejected')),
  created_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- updated_at triggers
-- ---------------------------------------------------------------------------
drop trigger if exists trg_velora_profiles_updated_at on public.velora_profiles;
create trigger trg_velora_profiles_updated_at
  before update on public.velora_profiles
  for each row execute function public.velora_set_updated_at();

drop trigger if exists trg_velora_movies_updated_at on public.velora_movies;
create trigger trg_velora_movies_updated_at
  before update on public.velora_movies
  for each row execute function public.velora_set_updated_at();

drop trigger if exists trg_velora_series_updated_at on public.velora_series;
create trigger trg_velora_series_updated_at
  before update on public.velora_series
  for each row execute function public.velora_set_updated_at();

drop trigger if exists trg_velora_watch_progress_updated_at on public.velora_watch_progress;
create trigger trg_velora_watch_progress_updated_at
  before update on public.velora_watch_progress
  for each row execute function public.velora_set_updated_at();

drop trigger if exists trg_velora_user_preferences_updated_at on public.velora_user_preferences;
create trigger trg_velora_user_preferences_updated_at
  before update on public.velora_user_preferences
  for each row execute function public.velora_set_updated_at();

-- ---------------------------------------------------------------------------
-- A new account automatically gets its owner profile and preferences row.
-- ---------------------------------------------------------------------------
create or replace function public.velora_handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.velora_profiles (user_id, name, is_owner)
  values (
    new.id,
    coalesce(
      nullif(new.raw_user_meta_data->>'display_name', ''),
      nullif(split_part(coalesce(new.email, ''), '@', 1), ''),
      'Me'
    ),
    true
  );
  insert into public.velora_user_preferences (user_id)
  values (new.id)
  on conflict (user_id) do nothing;
  return new;
end;
$$;

drop trigger if exists velora_on_auth_user_created on auth.users;
create trigger velora_on_auth_user_created
  after insert on auth.users
  for each row execute function public.velora_handle_new_user();

-- ---------------------------------------------------------------------------
-- Row Level Security — users only ever see and change their own rows.
-- The anon key is publishable, so these policies ARE the security boundary.
-- ---------------------------------------------------------------------------
alter table public.velora_profiles enable row level security;
alter table public.velora_categories enable row level security;
alter table public.velora_movies enable row level security;
alter table public.velora_series enable row level security;
alter table public.velora_episodes enable row level security;
alter table public.velora_my_list enable row level security;
alter table public.velora_watch_history enable row level security;
alter table public.velora_watch_progress enable row level security;
alter table public.velora_user_preferences enable row level security;
alter table public.velora_banners enable row level security;
alter table public.velora_notifications enable row level security;
alter table public.velora_deletion_requests enable row level security;

-- Catalog: publicly readable, writable only via the service role (admin).
drop policy if exists "Catalog is publicly readable" on public.velora_movies;
create policy "Catalog is publicly readable" on public.velora_movies
  for select using (true);

drop policy if exists "Catalog is publicly readable" on public.velora_series;
create policy "Catalog is publicly readable" on public.velora_series
  for select using (true);

drop policy if exists "Catalog is publicly readable" on public.velora_episodes;
create policy "Catalog is publicly readable" on public.velora_episodes
  for select using (true);

drop policy if exists "Catalog is publicly readable" on public.velora_categories;
create policy "Catalog is publicly readable" on public.velora_categories
  for select using (true);

drop policy if exists "Active banners are publicly readable" on public.velora_banners;
create policy "Active banners are publicly readable" on public.velora_banners
  for select using (is_active = true);

-- Profiles: a user manages only their own account's profiles.
drop policy if exists "Users manage their own profiles" on public.velora_profiles;
create policy "Users manage their own profiles" on public.velora_profiles
  for all
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- User data: own rows only.
drop policy if exists "Users manage their own list" on public.velora_my_list;
create policy "Users manage their own list" on public.velora_my_list
  for all
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

drop policy if exists "Users manage their own history" on public.velora_watch_history;
create policy "Users manage their own history" on public.velora_watch_history
  for all
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

drop policy if exists "Users manage their own progress" on public.velora_watch_progress;
create policy "Users manage their own progress" on public.velora_watch_progress
  for all
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

drop policy if exists "Users manage their own preferences" on public.velora_user_preferences;
create policy "Users manage their own preferences" on public.velora_user_preferences
  for all
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- Notifications: users read their own + broadcasts and mark their own read.
-- Inserts happen via the service role (notifications function / admin panel).
drop policy if exists "Users read their notifications" on public.velora_notifications;
create policy "Users read their notifications" on public.velora_notifications
  for select
  using (user_id = auth.uid() or user_id is null);

drop policy if exists "Users update their notifications" on public.velora_notifications;
create policy "Users update their notifications" on public.velora_notifications
  for update
  using (user_id = auth.uid())
  with check (user_id = auth.uid());

-- Deletion requests: anyone may submit from the public web form;
-- only the service role (admin) can read or change them.
drop policy if exists "Anyone can submit a deletion request" on public.velora_deletion_requests;
create policy "Anyone can submit a deletion request" on public.velora_deletion_requests
  for insert with check (true);

-- ---------------------------------------------------------------------------
-- Storage buckets
--
-- avatars / posters / backdrops / subtitles are publicly readable artwork;
-- downloads holds paid/licensed offline files, so it is private and reached
-- only through short-lived signed URLs.
-- ---------------------------------------------------------------------------
insert into storage.buckets (id, name, public) values
  ('velora_avatars', 'velora_avatars', true),
  ('velora_posters', 'velora_posters', true),
  ('velora_backdrops', 'velora_backdrops', true),
  ('velora_subtitles', 'velora_subtitles', true),
  ('velora_downloads', 'velora_downloads', false)
on conflict (id) do nothing;

drop policy if exists "Velora: Public read for avatars" on storage.objects;
create policy "Velora: Public read for avatars" on storage.objects
  for select using (bucket_id = 'velora_avatars');

drop policy if exists "Velora: Users upload their own avatar" on storage.objects;
create policy "Velora: Users upload their own avatar" on storage.objects
  for insert with check (
    bucket_id = 'velora_avatars'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

drop policy if exists "Velora: Users update their own avatar" on storage.objects;
create policy "Velora: Users update their own avatar" on storage.objects
  for update using (
    bucket_id = 'velora_avatars'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

drop policy if exists "Velora: Users delete their own avatar" on storage.objects;
create policy "Velora: Users delete their own avatar" on storage.objects
  for delete using (
    bucket_id = 'velora_avatars'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

drop policy if exists "Velora: Public read for posters" on storage.objects;
create policy "Velora: Public read for posters" on storage.objects
  for select using (bucket_id = 'velora_posters');

drop policy if exists "Velora: Public read for backdrops" on storage.objects;
create policy "Velora: Public read for backdrops" on storage.objects
  for select using (bucket_id = 'velora_backdrops');

drop policy if exists "Velora: Public read for subtitles" on storage.objects;
create policy "Velora: Public read for subtitles" on storage.objects
  for select using (bucket_id = 'velora_subtitles');

drop policy if exists "Velora: Users manage their own downloads" on storage.objects;
create policy "Velora: Users manage their own downloads" on storage.objects
  for all using (
    bucket_id = 'velora_downloads'
    and (storage.foldername(name))[1] = auth.uid()::text
  ) with check (
    bucket_id = 'velora_downloads'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

-- ---------------------------------------------------------------------------
-- Realtime: notifications + watch-progress sync across devices
-- ---------------------------------------------------------------------------
do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'velora_notifications'
  ) then
    alter publication supabase_realtime add table public.velora_notifications;
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'velora_watch_progress'
  ) then
    alter publication supabase_realtime add table public.velora_watch_progress;
  end if;
end;
$$;

-- ---------------------------------------------------------------------------
-- Seed: category names only.
--
-- Velora ships no demo or sample titles. Add your own licensed content
-- through the admin panel (Phase 6) — the catalog tables start empty on
-- purpose, and the app shows an honest empty state until you publish titles.
-- ---------------------------------------------------------------------------
insert into public.velora_categories (name, slug, sort_order) values
  ('Action', 'action', 1),
  ('Animation', 'animation', 2),
  ('Comedy', 'comedy', 3),
  ('Documentary', 'documentary', 4),
  ('Drama', 'drama', 5),
  ('Family', 'family', 6),
  ('Sci-Fi', 'sci-fi', 7)
on conflict (slug) do nothing;
