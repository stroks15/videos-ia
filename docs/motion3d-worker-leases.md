# Motion3D worker lease RPCs

This document describes the Supabase lease lifecycle that is now applied to the Lizh4ck Videos project.

## RPC lifecycle

- `claim_motion3d_job`: atomically claims one named Motion3D job, increments `attempts`, and returns its stored manifest. A claim lasts 60–3600 seconds. Expired leases can be reclaimed; after three claims, an expired job becomes terminal `failed`.
- `heartbeat_motion3d_job`: extends the lease only for its current owner while the lease is still valid.
- `complete_motion3d_job`: marks the job complete, sets progress to 100, stores a private Storage object key (`motion3d/<32-hex-hash>/gh-<run-id>-<attempt>.mp4`) and clears the lease. It rejects public URLs and stale workers.
- `fail_motion3d_job`: records a bounded error and marks the job failed only while the caller owns a valid lease.

The functions use `SECURITY DEFINER`, a fixed search path, and execute grants only for Supabase `service_role`. The service-role key must remain server-side and in GitHub Actions Secrets.

## Applied database safeguards

- `FOR UPDATE SKIP LOCKED` prevents two workers from claiming the same active job.
- Lease owner and expiry are checked on heartbeat, completion and failure.
- The worker receives only a validated job ID from GitHub Actions and loads the manifest from Supabase. Each run writes to an attempt-specific object key so a stale worker cannot overwrite the newer worker's output.
- The worker executes fixed template code; it never evaluates prompt-supplied JavaScript.
- The bucket `lizh4ck-renders` is private. The API generates short-lived signed URLs after checking the job record.

## Operational limitations

The render workflow and worker code are in the feature branch. GitHub's `workflow_dispatch` API requires the workflow file to exist on the repository default branch before the backend can dispatch it. Keep `MOTION3D_GITHUB_DISPATCH_ENABLED=false` until the PR is reviewed/merged and the backend and GitHub Actions secrets are configured.

The first worker is procedural: ten allowlisted visual templates, Three.js animation, Playwright frame capture, FFmpeg MP4 encoding, eSpeak NG narration of the supplied prompt, original marimba music and CC0 effects from the supplied Stickman kit. It does not yet create multi-shot AI storyboards or detailed custom 3D models.

## Verification still required

1. Configure GitHub Actions secrets `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY`.
2. Configure the backend GitHub dispatch token with Actions: write, plus server-side Supabase and API credentials.
3. After the workflow is available on the default branch, submit a non-customer test manifest.
4. Verify the worker claims exactly one job, uploads a playable MP4, completes the lease, and that the API returns a 15-minute signed URL.
5. Test duplicate submissions, expired leases, stale-worker completion and retry behavior before enabling general users.
