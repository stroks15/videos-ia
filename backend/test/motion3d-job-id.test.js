import test from "node:test";
import assert from "node:assert/strict";
import { makeMotion3DJobId } from "../src/motion3d-job-id.js";

const manifest = {
  schema: "lizh4ck.motion3d.job.v1",
  template_id: "04-vista-explotada",
  prompt: "Mostrar cómo se desmonta un reloj mecánico.",
  duration_seconds: 12,
  aspect_ratio: "9:16",
  audio: { voiceover: "espeak_ng", music: "stickman_marimba" },
  created_at: "2026-12-08T20:00:00Z"
};

test("same semantic request keeps the same job id across client retries", () => {
  const first = makeMotion3DJobId(manifest);
  const retried = makeMotion3DJobId({
    ...manifest,
    created_at: "2026-12-08T20:05:00Z"
  });
  assert.equal(first, retried);
  assert.match(first, /^m3d-[a-f0-9]{32}$/);
});

test("a meaningful request change creates a different job id", () => {
  assert.notEqual(
    makeMotion3DJobId(manifest),
    makeMotion3DJobId({ ...manifest, prompt: "Mostrar un motor eléctrico por dentro." })
  );
});

test("rejects non-object manifests", () => {
  assert.throws(() => makeMotion3DJobId(null), TypeError);
  assert.throws(() => makeMotion3DJobId([]), TypeError);
});
