-- SHRI Phase 5B (not applied yet, not tested). Review before running in a Supabase project.
-- Row Level Security is on for every table; users can only touch their own rows.

create table if not exists public.profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  display_name text,
  preferred_language text,
  created_at timestamptz not null default now()
);

create table if not exists public.assistant_settings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  preferred_tts jsonb not null default '{}',
  ai_preferences jsonb not null default '{}',   -- never store API keys here
  privacy_settings jsonb not null default '{}',
  updated_at timestamptz not null default now()
);

create table if not exists public.task_history (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  intent text not null,
  status text not null,
  risk_level text not null,
  result_summary text,
  created_at timestamptz not null default now()
);

alter table public.profiles enable row level security;
alter table public.assistant_settings enable row level security;
alter table public.task_history enable row level security;

create policy "own profile" on public.profiles
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "own settings" on public.assistant_settings
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "own history" on public.task_history
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
