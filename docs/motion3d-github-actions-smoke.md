# Motion3D: GitHub Actions smoke workflow

This workflow is deliberately a **non-rendering safety milestone**.

## What it does

- Runs only by an explicit `workflow_dispatch` on a trusted branch.
- Accepts a strict `m3d-[a-f0-9]{32}` identifier.
- Uses read-only repository permissions and disables checkout credential persistence.
- Produces a small JSON report as a seven-day artifact.
- Uses concurrency grouping to avoid running duplicate smoke checks for the same identifier at once.

## What it does not do

- It does not claim or mutate a Supabase job.
- It does not access Redis, Supabase, Storage, or production secrets.
- It does not execute generated JavaScript or user-provided scene code.
- It does not render or publish an MP4.
- It is not the production Motion3D worker and does not imply that the Android app can yet dispatch remote renders.

## Running it

After this branch is integrated into the repository's default branch, open **Actions → Motion3D worker smoke test → Run workflow**, choose the trusted branch, and provide a valid job id. The workflow file is not available to manual dispatch from GitHub's default Actions UI until GitHub has the workflow on the default branch.

Expected artifact: `motion3d-smoke-<job-id>`, containing `report.json`.

## Next production gates

1. Inspect the complete `generation_jobs` schema, RLS policies, indexes, and existing episode worker dependencies.
2. Add a reviewed Supabase RPC for atomic claim/lease/heartbeat/complete/fail transitions. Do not claim jobs with a read-then-write sequence.
3. Add a server-only GitHub dispatch client with a narrowly scoped token and idempotency/outbox handling.
4. Build a declarative scene manifest and a template allowlist. Never execute model-generated JavaScript.
5. Add a pinned, isolated Three.js/Playwright/FFmpeg worker, resource limits, timeout and cleanup.
6. Upload outputs to a private Storage bucket and expose short-lived signed download URLs.
7. Connect Android polling/download UX and test end-to-end before enabling production dispatch.

The existing BullMQ queue remains in place for current flows until each dependency is migrated and verified.
