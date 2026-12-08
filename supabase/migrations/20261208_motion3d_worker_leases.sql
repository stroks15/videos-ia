-- Durable Motion3D worker leases. This migration is intentionally not applied
-- automatically; review the live Supabase schema and policies before deployment.

alter table public.generation_jobs
  add column if not exists lease_owner text,
  add column if not exists lease_expires_at timestamptz,
  add column if not exists last_heartbeat_at timestamptz,
  add column if not exists started_at timestamptz,
  add column if not exists updated_at timestamptz not null default now();

create index if not exists generation_jobs_motion3d_claimable
  on public.generation_jobs(status, lease_expires_at, created_at)
  where job_type = 'motion3d';

create or replace function public.claim_motion3d_job(
  p_queue_job_id text,
  p_worker_id text,
  p_lease_seconds integer default 900
)
returns table (
  job_id uuid,
  queue_job_id text,
  input_json jsonb,
  attempts integer,
  lease_expires_at timestamptz
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_lease_seconds integer := greatest(60, least(coalesce(p_lease_seconds, 900), 3600));
begin
  if p_queue_job_id is null or p_queue_job_id !~ '^m3d-[a-f0-9]{32}$' then
    raise exception 'invalid_motion3d_job_id';
  end if;
  if p_worker_id is null or length(p_worker_id) < 1 or length(p_worker_id) > 120 then
    raise exception 'invalid_motion3d_worker_id';
  end if;

  -- A job whose final lease expired is terminal. Earlier expired attempts
  -- can be reclaimed, up to three total claims.
  update public.generation_jobs g
     set status = 'failed',
         last_error = coalesce(g.last_error, 'Worker lease expired after maximum attempts.'),
         lease_owner = null,
         lease_expires_at = null,
         updated_at = now()
   where g.queue_job_id = p_queue_job_id
     and g.job_type = 'motion3d'
     and g.status = 'processing'
     and g.lease_expires_at <= now()
     and g.attempts >= 3;

  return query
  with candidate as (
    select g.id
      from public.generation_jobs g
     where g.queue_job_id = p_queue_job_id
       and g.job_type = 'motion3d'
       and g.attempts < 3
       and (
         g.status = 'queued'
         or (g.status = 'processing' and g.lease_expires_at <= now())
       )
     order by g.created_at
     for update skip locked
     limit 1
  ),
  claimed as (
    update public.generation_jobs g
       set status = 'processing',
           attempts = g.attempts + 1,
           lease_owner = p_worker_id,
           lease_expires_at = now() + make_interval(secs => v_lease_seconds),
           last_heartbeat_at = now(),
           started_at = coalesce(g.started_at, now()),
           updated_at = now()
      from candidate c
     where g.id = c.id
    returning g.id, g.queue_job_id, g.input_json, g.attempts, g.lease_expires_at
  )
  select c.id, c.queue_job_id, c.input_json, c.attempts, c.lease_expires_at
    from claimed c;
end;
$$;

create or replace function public.heartbeat_motion3d_job(
  p_queue_job_id text,
  p_worker_id text,
  p_lease_seconds integer default 900
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_lease_seconds integer := greatest(60, least(coalesce(p_lease_seconds, 900), 3600));
begin
  update public.generation_jobs g
     set lease_expires_at = now() + make_interval(secs => v_lease_seconds),
         last_heartbeat_at = now(),
         updated_at = now()
   where g.queue_job_id = p_queue_job_id
     and g.job_type = 'motion3d'
     and g.status = 'processing'
     and g.lease_owner = p_worker_id
     and g.lease_expires_at > now();
  return found;
end;
$$;

create or replace function public.complete_motion3d_job(
  p_queue_job_id text,
  p_worker_id text,
  p_output_url text
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  if p_output_url is null or p_output_url !~ '^https://[^[:space:]]+$' then
    raise exception 'invalid_motion3d_output_url';
  end if;

  update public.generation_jobs g
     set status = 'completed',
         progress = 100,
         output_url = p_output_url,
         completed_at = now(),
         last_error = null,
         lease_owner = null,
         lease_expires_at = null,
         updated_at = now()
   where g.queue_job_id = p_queue_job_id
     and g.job_type = 'motion3d'
     and g.status = 'processing'
     and g.lease_owner = p_worker_id
     and g.lease_expires_at > now();
  return found;
end;
$$;

create or replace function public.fail_motion3d_job(
  p_queue_job_id text,
  p_worker_id text,
  p_error text
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  update public.generation_jobs g
     set status = 'failed',
         last_error = left(coalesce(nullif(trim(p_error), ''), 'Motion3D worker failed.'), 2000),
         lease_owner = null,
         lease_expires_at = null,
         updated_at = now()
   where g.queue_job_id = p_queue_job_id
     and g.job_type = 'motion3d'
     and g.status = 'processing'
     and g.lease_owner = p_worker_id
     and g.lease_expires_at > now();
  return found;
end;
$$;

-- The functions are callable only by the backend/worker service role.
revoke all on function public.claim_motion3d_job(text, text, integer) from public, anon, authenticated;
revoke all on function public.heartbeat_motion3d_job(text, text, integer) from public, anon, authenticated;
revoke all on function public.complete_motion3d_job(text, text, text) from public, anon, authenticated;
revoke all on function public.fail_motion3d_job(text, text, text) from public, anon, authenticated;

grant execute on function public.claim_motion3d_job(text, text, integer) to service_role;
grant execute on function public.heartbeat_motion3d_job(text, text, integer) to service_role;
grant execute on function public.complete_motion3d_job(text, text, text) to service_role;
grant execute on function public.fail_motion3d_job(text, text, text) to service_role;
