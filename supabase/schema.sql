create extension if not exists pgcrypto;
create table if not exists public.studio_settings (
 id uuid primary key default gen_random_uuid(),
 daily_budget_usd numeric(10,2) not null default 5,
 monthly_budget_usd numeric(10,2) not null default 50,
 videos_per_day int not null default 2 check (videos_per_day between 1 and 4),
 publish_times time[] not null default array['10:00'::time,'18:00'::time],
 language text not null default 'es-MX',
 style text not null default 'frutinovela',
 video_provider text not null default 'static-parallax',
 created_at timestamptz not null default now()
);
create table if not exists public.characters (
 id uuid primary key default gen_random_uuid(),
 name text not null unique,
 character_bible jsonb not null default '{}'::jsonb,
 reference_assets jsonb not null default '[]'::jsonb,
 seed bigint,
 created_at timestamptz not null default now()
);
create table if not exists public.episodes (
 id uuid primary key default gen_random_uuid(),
 season int not null default 1,
 episode_number int not null,
 topic text not null,
 selection_reason text,
 script jsonb not null default '{}'::jsonb,
 status text not null default 'draft',
 created_at timestamptz not null default now(),
 unique(season,episode_number)
);
create table if not exists public.generation_jobs (
 id uuid primary key default gen_random_uuid(),
 queue_job_id text,
 episode_id uuid references public.episodes(id) on delete set null,
 topic text,
 status text not null default 'queued',
 estimated_cost_usd numeric(10,4) not null default 0,
 actual_cost_usd numeric(10,4),
 attempts int not null default 0,
 last_error text,
 created_at timestamptz not null default now(),
 completed_at timestamptz
);
create table if not exists public.publications (
 id uuid primary key default gen_random_uuid(),
 episode_id uuid references public.episodes(id) on delete cascade,
 platform text not null,
 external_id text,
 url text,
 status text not null default 'pending',
 metrics jsonb not null default '{}'::jsonb,
 error text,
 published_at timestamptz,
 created_at timestamptz not null default now()
);
alter table public.studio_settings enable row level security;
alter table public.characters enable row level security;
alter table public.episodes enable row level security;
alter table public.generation_jobs enable row level security;
alter table public.publications enable row level security;
