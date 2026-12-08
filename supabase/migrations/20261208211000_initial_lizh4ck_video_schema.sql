-- Initial server-side schema for Lizh4ck Videos / FrutiToons Auto.
-- No public client access: all job and budget operations go through the backend service role.

create table if not exists public.generation_jobs (
  id uuid primary key default gen_random_uuid(),
  queue_job_id text not null,
  job_type text not null default 'episode',
  status text not null default 'queued'
    check (status in ('queued', 'processing', 'completed', 'failed', 'cancelled')),
  topic text,
  input_json jsonb,
  progress integer not null default 0 check (progress between 0 and 100),
  output_url text,
  last_error text,
  estimated_cost_usd numeric(12,4) not null default 0 check (estimated_cost_usd >= 0),
  actual_cost_usd numeric(12,4) check (actual_cost_usd is null or actual_cost_usd >= 0),
  attempts integer not null default 0 check (attempts >= 0),
  created_at timestamptz not null default now(),
  started_at timestamptz,
  completed_at timestamptz,
  lease_owner text,
  lease_expires_at timestamptz,
  last_heartbeat_at timestamptz,
  updated_at timestamptz not null default now()
);

create unique index if not exists generation_jobs_queue_job_id_unique
  on public.generation_jobs(queue_job_id);
create index if not exists generation_jobs_type_status_created
  on public.generation_jobs(job_type, status, created_at desc);
create index if not exists generation_jobs_motion3d_claimable
  on public.generation_jobs(status, lease_expires_at, created_at)
  where job_type = 'motion3d';

create table if not exists public.studio_settings (
  id uuid primary key default gen_random_uuid(),
  daily_budget_usd numeric(12,4) not null default 5 check (daily_budget_usd >= 0),
  monthly_budget_usd numeric(12,4) not null default 50 check (monthly_budget_usd >= 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

insert into public.studio_settings (daily_budget_usd, monthly_budget_usd)
select 5, 50
where not exists (select 1 from public.studio_settings);

alter table public.generation_jobs enable row level security;
alter table public.studio_settings enable row level security;

revoke all on table public.generation_jobs from anon, authenticated;
revoke all on table public.studio_settings from anon, authenticated;
grant all on table public.generation_jobs to service_role;
grant all on table public.studio_settings to service_role;

comment on table public.generation_jobs is
  'Server-managed queue and render history for Lizh4ck Videos.';
comment on table public.studio_settings is
  'Server-only generation budget settings for Lizh4ck Videos.';
