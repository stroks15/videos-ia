import {mkdir, writeFile} from "node:fs/promises";

const jobId = process.env.MOTION3D_JOB_ID ?? "";
const profile = process.env.MOTION3D_PROFILE ?? "";
const sha = process.env.GITHUB_SHA_VALUE ?? "";

if (!/^m3d-[a-f0-9]{32}$/.test(jobId)) {
  console.error("Invalid Motion3D job id.");
  process.exit(2);
}
if (profile !== "smoke") {
  console.error("Only the non-rendering smoke profile is enabled.");
  process.exit(2);
}
if (!/^[a-f0-9]{40}$/.test(sha)) {
  console.error("Missing or invalid workflow source commit.");
  process.exit(2);
}

const report = {
  schema: "lizh4ck.motion3d.worker-smoke.v1",
  job_id: jobId,
  profile,
  source_commit: sha,
  result: "validated",
  rendered: false,
  uploaded_to_supabase: false,
  note: "Contract smoke test only. No job was claimed, no scene code was executed, and no video was rendered."
};

await mkdir("artifacts/motion3d-smoke", {recursive: true});
await writeFile(
  "artifacts/motion3d-smoke/report.json",
  JSON.stringify(report, null, 2) + "\n",
  {encoding: "utf8", flag: "wx"}
);
console.log("Motion3D smoke contract validated; rendering intentionally disabled.");
