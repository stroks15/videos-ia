# Motion3D worker lease RPCs

This migration adds a durable lease lifecycle to `generation_jobs` without changing the live Supabase project. It is a repository proposal only and must be reviewed against the actual remote schema before applying.

## RPC lifecycle

- `claim_motion3d_job`: atomically claims one named Motion3D job, increments `attempts`, and returns the stored manifest. A claim lasts 60–3600 seconds (default 900). Expired leases can be reclaimed; after three claims, an expired job becomes terminal `failed`.
- `heartbeat_motion3d_job`: extends the lease only for its current owner while the lease is still valid.
- `complete_motion3d_job`: marks the job complete, sets progress to 100, stores an HTTPS video URL and clears the lease. A worker that lost its lease cannot complete the job.
- `fail_motion3d_job`: records a bounded error and marks the job failed only while the caller still owns a valid lease.

The functions use `SECURITY DEFINER`, a fixed search path, and execute grants only for Supabase `service_role`. The API/worker must keep the service-role key server-side. Never put it in Android or workflow artifacts.

## Required review before deployment

1. Compare `supabase/schema.sql` and this migration with the actual Supabase table, constraints, grants and RLS configuration.
2. Confirm the project has the standard `anon`, `authenticated` and `service_role` roles and `auth.role()` is not needed by this RPC design; access is restricted by execute grants.
3. Run this migration in a disposable Supabase project first, then test simultaneous claims, lease expiry, stale-worker heartbeat, stale-worker completion, three-attempt exhaustion and HTTPS output validation.
4. Only then apply to production with a backup and a planned rollback.

## Not implemented by this migration

It does not dispatch GitHub Actions, upload files to Storage, validate MP4 output, or connect the Android client. The current Motion3D API still uses BullMQ until those parts are implemented and verified. Do not treat the presence of these RPCs in source control as a deployed queue.
