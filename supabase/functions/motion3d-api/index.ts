import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const corsHeaders = {
  "access-control-allow-origin": "*",
  "access-control-allow-headers": "authorization, apikey, content-type",
  "access-control-allow-methods": "GET, POST, OPTIONS",
  "content-type": "application/json; charset=utf-8",
  "cache-control": "private, no-store",
};

const TEMPLATE_IDS = [
  "01-estudio-en-corte", "02-plano-a-food-truck", "03-boceto-a-objeto",
  "04-vista-explotada", "05-datos-en-rascacielos", "06-producto-y-su-mundo",
  "07-maqueta-nocturna", "08-circuito-nocturno", "09-viaje-en-miniatura",
  "10-lata-con-etiqueta",
];

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

async function jobIdFor(manifest: Record<string, unknown>): Promise<string> {
  const { created_at: _createdAt, ...semantic } = manifest;
  const bytes = new TextEncoder().encode(JSON.stringify(semantic));
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  const hex = Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
  return `m3d-${hex.slice(0, 32)}`;
}

function validateManifest(raw: unknown): { manifest?: Record<string, unknown>; issues?: string[] } {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return { issues: ["El manifiesto debe ser un objeto JSON."] };
  const x = raw as Record<string, unknown>;
  const issues: string[] = [];
  const allowed = ["schema","engine","template_id","template_name","prompt","duration_seconds","aspect_ratio","fps","resolution","render_mode","scene_code_policy","audio","created_at"];
  for (const key of Object.keys(x)) if (!allowed.includes(key)) issues.push(`Propiedad no permitida: ${key}`);
  if (x.schema !== "lizh4ck.motion3d.job.v1") issues.push("schema inválido");
  if (x.engine !== "threejs-playwright-ffmpeg") issues.push("engine inválido");
  if (typeof x.template_id !== "string" || !TEMPLATE_IDS.includes(x.template_id)) issues.push("template_id no permitido");
  if (typeof x.template_name !== "string" || x.template_name.length < 2 || x.template_name.length > 80) issues.push("template_name inválido");
  if (typeof x.prompt !== "string" || x.prompt.trim().length < 8 || x.prompt.trim().length > 1200) issues.push("prompt debe tener entre 8 y 1200 caracteres");
  if (typeof x.duration_seconds !== "number" || ![8,12,16].includes(x.duration_seconds)) issues.push("duration_seconds no permitido");
  if (!["9:16","16:9","1:1"].includes(String(x.aspect_ratio))) issues.push("aspect_ratio inválido");
  if (x.fps !== 30) issues.push("fps debe ser 30");
  const expected = x.aspect_ratio === "9:16" ? "1080x1920" : x.aspect_ratio === "16:9" ? "1920x1080" : "1080x1080";
  if (x.resolution !== expected) issues.push("resolution no coincide con aspect_ratio");
  if (x.render_mode !== "draft_then_final") issues.push("render_mode inválido");
  if (x.scene_code_policy !== "generated_code_must_run_in_isolated_worker") issues.push("scene_code_policy inválido");
  if (typeof x.created_at !== "string" || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$/.test(x.created_at) || !Number.isFinite(Date.parse(x.created_at))) issues.push("created_at debe ser ISO 8601 con zona horaria");

  const audioRaw = x.audio && typeof x.audio === "object" && !Array.isArray(x.audio) ? x.audio as Record<string, unknown> : {};
  const audioAllowed = ["voiceover","music","sound_effects","loudness_target_lufs"];
  for (const key of Object.keys(audioRaw)) if (!audioAllowed.includes(key)) issues.push(`Propiedad de audio no permitida: ${key}`);
  const audio = {
    voiceover: audioRaw.voiceover ?? "espeak_ng",
    music: audioRaw.music ?? "stickman_marimba",
    sound_effects: audioRaw.sound_effects ?? true,
    loudness_target_lufs: audioRaw.loudness_target_lufs ?? -16,
  };
  if (!["optional","espeak_ng"].includes(String(audio.voiceover))) issues.push("voiceover inválido");
  if (!["optional","stickman_marimba","off"].includes(String(audio.music))) issues.push("music inválido");
  if (typeof audio.sound_effects !== "boolean") issues.push("sound_effects debe ser boolean");
  if (audio.loudness_target_lufs !== -16) issues.push("loudness_target_lufs debe ser -16");
  if (!x.audio || typeof x.audio !== "object" || Array.isArray(x.audio)) issues.push("audio es obligatorio");

  if (issues.length) return { issues };
  const manifest = {
    schema: x.schema, engine: x.engine, template_id: x.template_id,
    template_name: String(x.template_name), prompt: String(x.prompt).trim(),
    duration_seconds: x.duration_seconds, aspect_ratio: x.aspect_ratio, fps: x.fps,
    resolution: x.resolution, render_mode: x.render_mode,
    scene_code_policy: x.scene_code_policy, audio, created_at: x.created_at,
  };
  return { manifest };
}

const baseUrl = (Deno.env.get("SUPABASE_URL") ?? "").replace(/\/$/, "");
const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const apiToken = Deno.env.get("MOTION3D_API_TOKEN") ?? "";
const githubToken = Deno.env.get("MOTION3D_GITHUB_TOKEN") ?? "";
const repository = Deno.env.get("MOTION3D_GITHUB_REPOSITORY") ?? "stroks15/videos-ia";
const workflow = Deno.env.get("MOTION3D_GITHUB_WORKFLOW") ?? "motion3d-render.yml";
const ref = Deno.env.get("MOTION3D_GITHUB_REF") ?? "main";

function serviceHeaders(extra: Record<string,string> = {}) {
  return { apikey: serviceKey, authorization: `Bearer ${serviceKey}`, ...extra };
}

async function dbRequest(path: string, init: RequestInit = {}) {
  const response = await fetch(`${baseUrl}/rest/v1/${path}`, {
    ...init,
    headers: serviceHeaders({ "content-type": "application/json", ...(init.headers as Record<string,string> ?? {}) }),
  });
  const body = await response.text();
  if (!response.ok) throw new Error(`database_http_${response.status}`);
  return body ? JSON.parse(body) : null;
}

async function signObject(objectKey: string): Promise<string> {
  const encoded = objectKey.split("/").map(encodeURIComponent).join("/");
  const response = await fetch(`${baseUrl}/storage/v1/object/sign/lizh4ck-renders/${encoded}`, {
    method: "POST",
    headers: serviceHeaders({ "content-type": "application/json" }),
    body: JSON.stringify({ expiresIn: 900 }),
  });
  if (!response.ok) throw new Error("signed_url_creation_failed");
  const result = await response.json();
  const signed = String(result.signedURL ?? "");
  if (!signed) throw new Error("signed_url_missing");
  return signed.startsWith("https://") ? signed : `${baseUrl}/storage/v1${signed.startsWith("/") ? signed : `/${signed}`}`;
}


async function signEpisodeObject(objectKey: string): Promise<string> {
  const encoded = objectKey.split("/").map(encodeURIComponent).join("/");
  const response = await fetch(`${baseUrl}/storage/v1/object/sign/lizh4ck-renders/${encoded}`, {
    method: "POST",
    headers: serviceHeaders({ "content-type": "application/json" }),
    body: JSON.stringify({ expiresIn: 3600 }),
  });
  if (!response.ok) throw new Error("episode_signed_url_failed");
  const result = await response.json();
  const signed = String(result.signedURL ?? "");
  if (!signed) throw new Error("episode_signed_url_missing");
  return signed.startsWith("https://") ? signed : `${baseUrl}/storage/v1${signed.startsWith("/") ? signed : `/${signed}`}`;
}

const episodeRate = new Map<string, { count: number; resetAt: number }>();
function allowEpisodeRequest(request: Request): boolean {
  const ip = request.headers.get("x-forwarded-for")?.split(",")[0]?.trim() ?? "unknown";
  const now = Date.now();
  const current = episodeRate.get(ip);
  if (!current || current.resetAt <= now) {
    episodeRate.set(ip, { count: 1, resetAt: now + 60_000 });
    return true;
  }
  if (current.count >= 30) return false;
  current.count += 1;
  return true;
}

async function handleEpisodes(request: Request) {
  if (!allowEpisodeRequest(request)) return json({ error: "rate_limit_exceeded", retryAfterSeconds: 60 }, 429);
  const response = await fetch(`${baseUrl}/storage/v1/object/list/lizh4ck-renders`, {
    method: "POST",
    headers: serviceHeaders({ "content-type": "application/json" }),
    body: JSON.stringify({ prefix: "frutinovelas", limit: 30, offset: 0, sortBy: { column: "name", order: "desc" } }),
  });
  if (!response.ok) throw new Error("episode_list_failed");
  const objects = await response.json();
  const videos = Array.isArray(objects) ? objects.filter((item: Record<string, unknown>) =>
    typeof item.name === "string" && String(item.name).toLowerCase().endsWith(".mp4")
  ) : [];
  const episodes = await Promise.all(videos.map(async (item: Record<string, unknown>) => ({
    name: String(item.name),
    topic: String(item.name).replace(/^frutitoons-/, "").replace(/\.mp4$/i, ""),
    createdAt: item.created_at ?? item.updated_at ?? null,
    size: Number(item.metadata && (item.metadata as Record<string, unknown>).size || 0),
    videoUrl: await signEpisodeObject(`frutinovelas/${String(item.name)}`),
  })));
  return json({ episodes });
}

async function dispatch(jobId: string) {
  if (!githubToken || !/^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/.test(repository) ||
      !/^[A-Za-z0-9._-]+\.ya?ml$/.test(workflow) ||
      !/^[A-Za-z0-9._/-]{1,200}$/.test(ref) || ref.includes("..")) {
    throw new Error("github_dispatch_not_configured");
  }
  const response = await fetch(`https://api.github.com/repos/${repository}/actions/workflows/${encodeURIComponent(workflow)}/dispatches`, {
    method: "POST",
    headers: {
      accept: "application/vnd.github+json",
      authorization: `Bearer ${githubToken}`,
      "x-github-api-version": "2022-11-28",
      "content-type": "application/json",
    },
    body: JSON.stringify({ ref, inputs: { job_id: jobId } }),
  });
  if (response.status !== 204) throw new Error(`github_dispatch_http_${response.status}`);
}

async function loadJob(jobId: string) {
  const rows = await dbRequest(`generation_jobs?queue_job_id=eq.${jobId}&job_type=eq.motion3d&select=queue_job_id,status,progress,output_url,last_error,attempts,created_at,completed_at`);
  return Array.isArray(rows) ? rows[0] ?? null : null;
}

async function responseForJob(job: Record<string, unknown>, reused = false) {
  let videoUrl: string | null = null;
  if (job.status === "completed" && typeof job.output_url === "string") videoUrl = await signObject(job.output_url);
  return {
    jobId: job.queue_job_id, status: job.status, progress: Number(job.progress ?? 0),
    videoUrl, error: job.last_error ?? null, createdAt: job.created_at ?? null,
    completedAt: job.completed_at ?? null, ...(reused ? { reused: true } : {}),
  };
}

async function markDispatchFailed(jobId: string, message: string) {
  await dbRequest(`generation_jobs?queue_job_id=eq.${jobId}&job_type=eq.motion3d&status=eq.queued`, {
    method: "PATCH", headers: { prefer: "return=minimal" },
    body: JSON.stringify({ status: "failed", last_error: message, updated_at: new Date().toISOString() }),
  });
}

async function handlePost(request: Request) {
  if (!apiToken || !githubToken) return json({ error: "motion3d_api_not_configured" }, 503);
  const raw = await request.json().catch(() => null);
  const validated = validateManifest(raw);
  if (!validated.manifest) return json({ error: "invalid_motion3d_manifest", issues: validated.issues }, 400);
  const manifest = validated.manifest;
  const jobId = await jobIdFor(manifest);
  let existing = await loadJob(jobId);

  if (existing?.status === "failed" && Number(existing.attempts ?? 0) < 3) {
    const rows = await dbRequest(`generation_jobs?queue_job_id=eq.${jobId}&job_type=eq.motion3d&status=eq.failed&attempts=lt.3&select=queue_job_id`, {
      method: "PATCH", headers: { prefer: "return=representation" },
      body: JSON.stringify({ status: "queued", last_error: null, updated_at: new Date().toISOString() }),
    });
    if (Array.isArray(rows) && rows.length) {
      try {
        await dispatch(jobId);
        return json({ jobId, status: "queued", progress: Number(existing.progress ?? 0), retry: true }, 202);
      } catch {
        await markDispatchFailed(jobId, "No se pudo reiniciar el worker de GitHub Actions.");
        return json({ jobId, status: "failed", error: "worker_dispatch_failed" }, 503);
      }
    }
    existing = await loadJob(jobId);
  }

  if (existing) return json(await responseForJob(existing, true));

  const inserted = await dbRequest("generation_jobs", {
    method: "POST", headers: { prefer: "return=representation" },
    body: JSON.stringify({
      queue_job_id: jobId, job_type: "motion3d", status: "queued",
      topic: manifest.prompt, input_json: manifest, progress: 0, estimated_cost_usd: 0,
    }),
  }).catch(() => null);

  if (!Array.isArray(inserted) || !inserted.length) {
    existing = await loadJob(jobId);
    if (existing) return json(await responseForJob(existing, true));
    return json({ error: "job_persistence_failed" }, 500);
  }

  try {
    await dispatch(jobId);
  } catch {
    await markDispatchFailed(jobId, "No se pudo iniciar el worker de GitHub Actions.");
    return json({ jobId, status: "failed", error: "worker_dispatch_failed" }, 503);
  }
  return json({ jobId, status: "queued", progress: 0, engine: "motion3d" }, 202);
}

async function handleGet(jobId: string) {
  if (!/^m3d-[a-f0-9]{32}$/.test(jobId)) return json({ error: "invalid_job_id" }, 400);
  const job = await loadJob(jobId);
  if (!job) return json({ error: "job_not_found" }, 404);
  return json(await responseForJob(job));
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  const url = new URL(request.url);
  if (url.pathname.endsWith("/health")) return json({ ok: true, service: "lizh4ck-motion3d-edge", configured: Boolean(baseUrl && serviceKey) });
  if (!baseUrl || !serviceKey) return json({ error: "supabase_service_not_configured" }, 503);
  // The episode catalogue is available only to users with a valid Supabase Auth session.
  if (request.method === "GET" && url.pathname.endsWith("/api/episodes")) {
    const bearer = request.headers.get("authorization") ?? "";
    const accessToken = bearer.startsWith("Bearer ") ? bearer.slice(7) : "";
    if (!accessToken) return json({ error: "unauthorized" }, 401);
    const userCheck = await fetch(`${baseUrl}/auth/v1/user`, {
      headers: serviceHeaders({ authorization: `Bearer ${accessToken}` }),
    });
    if (!userCheck.ok) return json({ error: "unauthorized" }, 401);
    try { return await handleEpisodes(request); }
    catch { return json({ error: "episode_catalogue_unavailable" }, 500); }
  }
  if (!apiToken || request.headers.get("authorization") !== `Bearer ${apiToken}`) return json({ error: "unauthorized" }, 401);

  try {
    if (request.method === "POST" && url.pathname.endsWith("/api/jobs/motion3d")) return await handlePost(request);
    const match = url.pathname.match(/\/api\/jobs\/motion3d\/(m3d-[a-f0-9]{32})$/);
    if (request.method === "GET" && match) return await handleGet(match[1]);
    return json({ error: "not_found" }, 404);
  } catch {
    return json({ error: "motion3d_request_failed" }, 500);
  }
});
