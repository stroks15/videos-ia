import test from "node:test";
import assert from "node:assert/strict";
import { motion3dJobSchema } from "../src/motion3d-schema.js";

const validJob = {
  schema: "lizh4ck.motion3d.job.v1",
  engine: "threejs-playwright-ffmpeg",
  template_id: "04-vista-explotada",
  template_name: "Vista explotada",
  prompt: "Mostrar cómo se desmonta un reloj mecánico.",
  duration_seconds: 12,
  aspect_ratio: "9:16",
  fps: 30,
  resolution: "1080x1920",
  render_mode: "draft_then_final",
  scene_code_policy: "generated_code_must_run_in_isolated_worker",
  audio: {voiceover:"espeak_ng",music:"stickman_marimba",sound_effects:true,loudness_target_lufs:-16},
  created_at: "2026-12-08T20:00:00Z"
};

test("accepts a well-formed Motion3D job manifest", () => {
  assert.equal(motion3dJobSchema.safeParse(validJob).success, true);
});

test("rejects a resolution that does not match the aspect ratio", () => {
  const result = motion3dJobSchema.safeParse({...validJob,resolution:"1920x1080"});
  assert.equal(result.success, false);
});

test("rejects unapproved template identifiers", () => {
  const result = motion3dJobSchema.safeParse({...validJob,template_id:"custom-js"});
  assert.equal(result.success, false);
});

test("rejects executable-code fields and oversized prompts", () => {
  assert.equal(motion3dJobSchema.safeParse({...validJob,scene_code:"alert(1)"}).success, false);
  assert.equal(motion3dJobSchema.safeParse({...validJob,prompt:"x".repeat(1201)}).success, false);
});

test("keeps the ten supported visual templates explicit and unique", async () => {
  const { MOTION3D_STYLES } = await import("../src/motion3d-schema.js");
  assert.equal(MOTION3D_STYLES.length, 10);
  assert.equal(new Set(MOTION3D_STYLES).size, 10);
});

test("rejects unknown manifest and audio properties", () => {
  assert.equal(motion3dJobSchema.safeParse({...validJob, arbitrary_command:"rm -rf /"}).success, false);
  assert.equal(motion3dJobSchema.safeParse({...validJob,audio:{...validJob.audio,arbitrary_command:"curl"}}).success, false);
});

test("rejects unsupported frame rates and durations", () => {
  assert.equal(motion3dJobSchema.safeParse({...validJob,fps:60}).success, false);
  assert.equal(motion3dJobSchema.safeParse({...validJob,duration_seconds:45}).success, false);
});

test("rejects malformed timestamps", () => {
  assert.equal(motion3dJobSchema.safeParse({...validJob,created_at:"yesterday"}).success, false);
});
