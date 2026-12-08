import test from "node:test";
import assert from "node:assert/strict";
import { createMotion3DWorkflowDispatcher, createMotion3DDispatcherFromEnv } from "../src/motion3d-github-dispatch.js";

const config = {
  token: "ghp_test_token_that_is_long_enough",
  repository: "stroks15/videos-ia",
  workflowFile: "motion3d-render.yml",
  ref: "audit/frutitoons-professional-upgrade"
};
const jobId = "m3d-0123456789abcdef0123456789abcdef";

test("dispatches only the configured workflow and validated job input", async () => {
  let captured;
  const dispatch = createMotion3DWorkflowDispatcher({
    ...config,
    fetchImpl: async (url, options) => {
      captured = { url, options };
      return { status: 204 };
    }
  });
  const result = await dispatch({ jobId, profile: "render" });
  assert.equal(result.dispatched, true);
  assert.equal(captured.url, "https://api.github.com/repos/stroks15/videos-ia/actions/workflows/motion3d-render.yml/dispatches");
  assert.equal(captured.options.method, "POST");
  assert.equal(captured.options.headers.authorization, `Bearer ${config.token}`);
  assert.deepEqual(JSON.parse(captured.options.body), {
    ref: config.ref,
    inputs: { job_id: jobId, profile: "render" }
  });
});

test("rejects malformed IDs and unsupported profiles before making a request", async () => {
  let called = false;
  const dispatch = createMotion3DWorkflowDispatcher({
    ...config,
    fetchImpl: async () => { called = true; return { status: 204 }; }
  });
  await assert.rejects(dispatch({ jobId: "m3d-invalid" }), TypeError);
  await assert.rejects(dispatch({ jobId, profile: "arbitrary-shell" }), TypeError);
  assert.equal(called, false);
});

test("requires a 204 response and does not expose remote response bodies", async () => {
  const dispatch = createMotion3DWorkflowDispatcher({
    ...config,
    fetchImpl: async () => ({ status: 403, text: async () => "secret response" })
  });
  await assert.rejects(dispatch({ jobId }), /HTTP 403/);
  await assert.rejects(dispatch({ jobId }), (error) => !error.message.includes("secret response"));
});

test("dispatcher remains disabled unless explicitly enabled by server config", () => {
  assert.throws(() => createMotion3DDispatcherFromEnv({}), /disabled/);
});

test("rejects untrusted repository, workflow and ref configuration", () => {
  assert.throws(() => createMotion3DWorkflowDispatcher({ ...config, repository: "evil/repo\n" }));
  assert.throws(() => createMotion3DWorkflowDispatcher({ ...config, workflowFile: "../evil.yml" }));
  assert.throws(() => createMotion3DWorkflowDispatcher({ ...config, ref: "main; echo bad" }));
});
