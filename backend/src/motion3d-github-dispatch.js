const JOB_ID_PATTERN = /^m3d-[a-f0-9]{32}$/;
const WORKFLOW_PATTERN = /^[A-Za-z0-9._-]+\.ya?ml$/;
const REF_PATTERN = /^[A-Za-z0-9._/-]{1,200}$/;

/**
 * Create a narrowly scoped GitHub Actions workflow dispatcher.
 * The workflow filename, repository and ref are server configuration only;
 * callers can provide only a validated job ID and fixed profile.
 */
export function createMotion3DWorkflowDispatcher({
  token,
  repository,
  workflowFile,
  ref,
  fetchImpl = globalThis.fetch
}) {
  if (typeof token !== "string" || token.length < 20) {
    throw new Error("MOTION3D_GITHUB_TOKEN is missing or too short.");
  }
  if (typeof repository !== "string" || !/^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/.test(repository)) {
    throw new Error("MOTION3D_GITHUB_REPOSITORY must be owner/repository.");
  }
  if (typeof workflowFile !== "string" || !WORKFLOW_PATTERN.test(workflowFile)) {
    throw new Error("MOTION3D_GITHUB_WORKFLOW must be a workflow filename.");
  }
  if (typeof ref !== "string" || !REF_PATTERN.test(ref) || ref.startsWith("/") || ref.endsWith("/") || ref.includes("..")) {
    throw new Error("MOTION3D_GITHUB_REF is invalid.");
  }
  if (typeof fetchImpl !== "function") throw new Error("A fetch implementation is required.");

  return async function dispatchMotion3D({ jobId, profile = "render" }) {
    if (typeof jobId !== "string" || !JOB_ID_PATTERN.test(jobId)) {
      throw new TypeError("Invalid Motion3D job ID.");
    }
    if (profile !== "render" && profile !== "smoke") {
      throw new TypeError("Invalid Motion3D worker profile.");
    }

    const endpoint = `https://api.github.com/repos/${repository}/actions/workflows/${encodeURIComponent(workflowFile)}/dispatches`;
    const response = await fetchImpl(endpoint, {
      method: "POST",
      headers: {
        accept: "application/vnd.github+json",
        authorization: `Bearer ${token}`,
        "x-github-api-version": "2022-11-28",
        "content-type": "application/json"
      },
      body: JSON.stringify({ ref, inputs: { job_id: jobId, profile } })
    });

    if (response.status !== 204) {
      // Do not propagate GitHub response bodies, which could contain sensitive diagnostics.
      throw new Error(`GitHub Actions dispatch failed (HTTP ${response.status}).`);
    }
    return { dispatched: true, workflow: workflowFile, ref, jobId };
  };
}

export function createMotion3DDispatcherFromEnv(env = process.env, fetchImpl = globalThis.fetch) {
  if (env.MOTION3D_GITHUB_DISPATCH_ENABLED !== "true") {
    throw new Error("Motion3D GitHub dispatch is disabled.");
  }
  return createMotion3DWorkflowDispatcher({
    token: env.MOTION3D_GITHUB_TOKEN,
    repository: env.MOTION3D_GITHUB_REPOSITORY,
    workflowFile: env.MOTION3D_GITHUB_WORKFLOW,
    ref: env.MOTION3D_GITHUB_REF,
    fetchImpl
  });
}
