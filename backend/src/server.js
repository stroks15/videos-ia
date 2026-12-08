import "dotenv/config";
import express from "express";
import { createClient } from "@supabase/supabase-js";
import { Queue } from "bullmq";
import IORedis from "ioredis";
import { motion3dJobSchema } from "./motion3d-schema.js";
import { makeMotion3DJobId } from "./motion3d-job-id.js";
import { createMotion3DDispatcherFromEnv } from "./motion3d-github-dispatch.js";

const required = ["SUPABASE_URL","SUPABASE_SERVICE_ROLE_KEY","REDIS_URL","CRON_SECRET"];
const missing = required.filter((key) => !process.env[key]);
const app = express();
app.use(express.json({limit:"1mb"}));
app.get("/health", (_req,res) => res.json({ok:true,service:"lizh4ck-api",configured:missing.length===0,missing}));
if (missing.length) {
  app.listen(process.env.PORT || 8080, () => console.warn("Backend en modo diagnóstico; faltan variables:", missing.join(", ")));
} else {
  const supabase = createClient(process.env.SUPABASE_URL, process.env.SUPABASE_SERVICE_ROLE_KEY, {
    auth: {persistSession:false,autoRefreshToken:false}
  });
  const connection = new IORedis(process.env.REDIS_URL, {maxRetriesPerRequest:null});
  const queue = new Queue("episodes", {connection});
  const auth = (req,res,next) => {
    if (req.header("authorization") !== `Bearer ${process.env.CRON_SECRET}`) return res.status(401).json({error:"unauthorized"});
    next();
  };
  app.post("/api/jobs/episode", auth, async (req,res) => {
    const {data:settings,error} = await supabase.from("studio_settings").select("*").limit(1).maybeSingle();
    if (error) return res.status(500).json({error:"settings_unavailable"});
    const estimate = Number(req.body.estimated_cost_usd ?? 0);
    const dailyLimit = Number(settings?.daily_budget_usd ?? 5);
    const monthlyLimit = Number(settings?.monthly_budget_usd ?? 50);
    const today = new Date().toISOString().slice(0,10);
    const {data:spentRows} = await supabase.from("generation_jobs").select("actual_cost_usd,estimated_cost_usd,created_at").gte("created_at",today);
    const spent = (spentRows ?? []).reduce((sum,row)=>sum+Number(row.actual_cost_usd ?? row.estimated_cost_usd ?? 0),0);
    if (spent + estimate > dailyLimit || spent + estimate > monthlyLimit) return res.status(429).json({error:"budget_limit_reached",spent,estimate,dailyLimit,monthlyLimit});
    const job = await queue.add("episode", {request:req.body,estimate},{attempts:3,backoff:{type:"exponential",delay:30000},removeOnComplete:100,removeOnFail:500});
    await supabase.from("generation_jobs").insert({queue_job_id:String(job.id),status:"queued",estimated_cost_usd:estimate,topic:req.body.topic ?? null});
    res.status(202).json({jobId:job.id,status:"queued",estimatedCostUsd:estimate});
  });

  const motion3dAuth = (req,res,next) => {
    const token = process.env.MOTION3D_API_TOKEN;
    if (!token) return res.status(503).json({error:"motion3d_api_not_configured"});
    if (req.header("authorization") !== `Bearer ${token}`) return res.status(401).json({error:"unauthorized"});
    next();
  };

  let dispatchMotion3D;
  try {
    dispatchMotion3D = createMotion3DDispatcherFromEnv();
  } catch {
    // The feature remains unavailable until a real worker workflow is installed
    // on the repository default branch and its server-side token is configured.
  }

  app.post("/api/jobs/motion3d", motion3dAuth, async (req,res) => {
    if (!dispatchMotion3D) return res.status(503).json({error:"motion3d_worker_not_configured"});
    const parsed = motion3dJobSchema.safeParse(req.body);
    if (!parsed.success) return res.status(400).json({error:"invalid_motion3d_manifest",issues:parsed.error.issues});
    const manifest = parsed.data;
    const jobId = makeMotion3DJobId(manifest);
    try {
      const {data:existing,error:lookupError} = await supabase.from("generation_jobs")
        .select("queue_job_id,status,progress,output_url,last_error,attempts,created_at,completed_at")
        .eq("queue_job_id",jobId).eq("job_type","motion3d").maybeSingle();
      if (lookupError) return res.status(500).json({error:"job_lookup_failed"});
      if (existing) {
        if (existing.status === "failed" && Number(existing.attempts ?? 0) < 3) {
          const {data:retryJob,error:retryError} = await supabase.from("generation_jobs")
            .update({status:"queued",last_error:null,updated_at:new Date().toISOString()})
            .eq("queue_job_id",jobId).eq("job_type","motion3d").eq("status","failed").lt("attempts",3)
            .select("queue_job_id").maybeSingle();
          if (retryError) return res.status(500).json({error:"job_retry_persistence_failed"});
          if (retryJob) {
            try {
              await dispatchMotion3D({jobId,profile:"render"});
              return res.status(202).json({jobId,status:"queued",progress:Number(existing.progress ?? 0),engine:"motion3d",retry:true});
            } catch {
              await supabase.from("generation_jobs").update({
                status:"failed",last_error:"No se pudo reiniciar el worker de GitHub Actions.",updated_at:new Date().toISOString()
              }).eq("queue_job_id",jobId).eq("job_type","motion3d").eq("status","queued");
              return res.status(503).json({jobId,status:"failed",error:"worker_dispatch_failed"});
            }
          }
        }
        let videoUrl = null;
        if (existing.status === "completed" && existing.output_url) {
          const signed = await supabase.storage.from("lizh4ck-renders").createSignedUrl(existing.output_url,900);
          if (!signed.error) videoUrl = signed.data.signedUrl;
        }
        return res.status(200).json({jobId,status:existing.status,progress:Number(existing.progress ?? 0),videoUrl,error:existing.last_error ?? null,reused:true});
      }

      const {error:insertError} = await supabase.from("generation_jobs").insert({
        queue_job_id:jobId,job_type:"motion3d",status:"queued",topic:manifest.prompt,
        input_json:manifest,progress:0,estimated_cost_usd:0
      });
      if (insertError) {
        // A concurrent identical request may have inserted the same deterministic ID.
        const {data:raceJob,error:raceError} = await supabase.from("generation_jobs")
          .select("queue_job_id,status,progress,output_url,last_error")
          .eq("queue_job_id",jobId).eq("job_type","motion3d").maybeSingle();
        if (raceError || !raceJob) return res.status(500).json({error:"job_persistence_failed"});
        return res.status(200).json({jobId,status:raceJob.status,progress:Number(raceJob.progress ?? 0),videoUrl:null,error:raceJob.last_error ?? null,reused:true});
      }

      try {
        await dispatchMotion3D({jobId,profile:"render"});
      } catch {
        await supabase.from("generation_jobs").update({
          status:"failed",last_error:"No se pudo iniciar el worker de GitHub Actions.",updated_at:new Date().toISOString()
        }).eq("queue_job_id",jobId).eq("job_type","motion3d").eq("status","queued");
        return res.status(503).json({jobId,status:"failed",error:"worker_dispatch_failed"});
      }
      return res.status(202).json({jobId,status:"queued",progress:0,engine:"motion3d"});
    } catch {
      return res.status(503).json({error:"motion3d_submission_unavailable"});
    }
  });

  app.get("/api/jobs/motion3d/:jobId", motion3dAuth, async (req,res) => {
    if (!/^m3d-[a-f0-9]{32}$/.test(req.params.jobId)) return res.status(400).json({error:"invalid_job_id"});
    const {data,error} = await supabase.from("generation_jobs")
      .select("queue_job_id,status,progress,output_url,last_error,created_at,completed_at")
      .eq("queue_job_id",req.params.jobId).eq("job_type","motion3d").maybeSingle();
    if (error) return res.status(500).json({error:"job_status_unavailable"});
    if (!data) return res.status(404).json({error:"job_not_found"});
    let videoUrl = null;
    if (data.status === "completed" && data.output_url) {
      const signed = await supabase.storage.from("lizh4ck-renders").createSignedUrl(data.output_url,900);
      if (signed.error) return res.status(502).json({error:"video_link_unavailable"});
      videoUrl = signed.data.signedUrl;
    }
    return res.json({
      jobId:data.queue_job_id,status:data.status,progress:Number(data.progress ?? 0),
      videoUrl,error:data.last_error ?? null,createdAt:data.created_at,completedAt:data.completed_at
    });
  });

  app.listen(process.env.PORT || 8080, () => console.log("Lizh4ck API listening"));
}
