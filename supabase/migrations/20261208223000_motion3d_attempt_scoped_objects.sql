-- Prevent stale workers from overwriting a newer successful render.
-- Every GitHub Actions attempt writes to a unique private object key.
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
  if p_output_url is null
     or p_output_url !~ '^motion3d/[a-f0-9]{32}/gh-[A-Za-z0-9_-]{1,100}\.mp4$' then
    raise exception 'invalid_motion3d_storage_key';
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

revoke all on function public.complete_motion3d_job(text, text, text) from public, anon, authenticated;
grant execute on function public.complete_motion3d_job(text, text, text) to service_role;
