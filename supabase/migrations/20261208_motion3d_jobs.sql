-- Motion3D job metadata; safe to apply repeatedly.
alter table public.generation_jobs
  add column if not exists job_type text not null default 'episode',
  add column if not exists input_json jsonb,
  add column if not exists progress integer not null default 0,
  add column if not exists output_url text;

do $motion3d$
begin
  if not exists (
    select 1 from pg_constraint
    where conname = 'generation_jobs_progress_range'
      and conrelid = 'public.generation_jobs'::regclass
  ) then
    alter table public.generation_jobs
      add constraint generation_jobs_progress_range
      check (progress between 0 and 100);
  end if;
end;
$motion3d$;

create unique index if not exists generation_jobs_queue_job_id_unique
  on public.generation_jobs(queue_job_id);

create index if not exists generation_jobs_type_status_created
  on public.generation_jobs(job_type, status, created_at desc);
