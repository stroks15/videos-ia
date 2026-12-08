# Lizh4ck backend

## Motion3D API

The Android studio can submit a versioned JSON manifest to:
- `POST /api/jobs/motion3d` — validates the exact schema and approved template IDs, then enqueues a job in the Redis `motion3d` queue.
- `GET /api/jobs/motion3d/:jobId` — returns the queue state and persisted progress/output fields.

Configure `MOTION3D_API_TOKEN` on the server with a long random value. Enter the HTTPS API URL and this token in the Android 3D Studio screen. The app keeps the token only in screen memory and never embeds it in the APK. Do not reuse `CRON_SECRET` as the mobile token.

Apply `supabase/migrations/20261208_motion3d_jobs.sql` before enabling the endpoints. The server uses its service-role credential only on the server. Motion3D manifests now carry the selected audio profile: eSpeak NG voice, the original Stickman marimba bed, CC0 sound effects, and a -16 LUFS target. These fields are validated as metadata; a remote renderer still needs to implement the actual audio stage.

## Important current limitation

The API intake and queue contract are implemented, but this repository does **not yet contain a Motion3D queue consumer/renderer deployment**. Jobs can be accepted and remain queued until a worker is installed and connected. Do not describe a queued job as a finished video. The renderer must run the ZIP's Python/Playwright/Three.js/FFmpeg engine in an isolated worker, using an allowlisted template mapping and strict resource limits. Never execute JavaScript generated from user prompts in the API process.

## Tests

```bash
npm install
npm test
```
