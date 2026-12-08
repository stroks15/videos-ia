import { z } from "zod";

const ratios = ["9:16", "16:9", "1:1"];
const styles = [
  "01-estudio-en-corte",
  "02-plano-a-food-truck",
  "03-boceto-a-objeto",
  "04-vista-explotada",
  "05-datos-en-rascacielos",
  "06-producto-y-su-mundo",
  "07-maqueta-nocturna",
  "08-circuito-nocturno",
  "09-viaje-en-miniatura",
  "10-lata-con-etiqueta"
];

export const motion3dJobSchema = z.object({
  schema: z.literal("lizh4ck.motion3d.job.v1"),
  engine: z.literal("threejs-playwright-ffmpeg"),
  template_id: z.enum(styles),
  template_name: z.string().min(2).max(80),
  prompt: z.string().trim().min(8).max(1200),
  duration_seconds: z.union([z.literal(8), z.literal(12), z.literal(16)]),
  aspect_ratio: z.enum(ratios),
  fps: z.literal(30),
  resolution: z.enum(["1080x1920", "1920x1080", "1080x1080"]),
  render_mode: z.literal("draft_then_final"),
  scene_code_policy: z.literal("generated_code_must_run_in_isolated_worker"),
  audio: z.object({
    voiceover: z.enum(["optional", "espeak_ng"]).default("espeak_ng"),
    music: z.enum(["optional", "stickman_marimba", "off"]).default("stickman_marimba"),
    sound_effects: z.boolean().default(true),
    loudness_target_lufs: z.literal(-16).default(-16)
  }).strict(),
  created_at: z.string().datetime({ offset: true })
}).strict().superRefine((job, ctx) => {
  const expected = job.aspect_ratio === "9:16" ? "1080x1920"
    : job.aspect_ratio === "16:9" ? "1920x1080" : "1080x1080";
  if (job.resolution !== expected) {
    ctx.addIssue({ code: z.ZodIssueCode.custom, path: ["resolution"], message: "La resolución no coincide con la relación de aspecto." });
  }
});

export const MOTION3D_STYLES = styles;
