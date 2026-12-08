import "dotenv/config";
import express from "express";
import { createClient } from "@supabase/supabase-js";
import { Queue } from "bullmq";
import IORedis from "ioredis";
import { createHash } from "node:crypto";
import { motion3dJobSchema } from "./motion3d-schema.js";

const required = ["SUPABASE_URL","SUPABASE_SERVICE_ROLE_KEY","REDIS_URL","CRON_SECRET"];
const missing = required.filter((key) => !process.env[key]);
const app = express();
app.use(express.json({limit:"1mb"}));
app.get("/health", (_req,res) => res.json({ok:true,service:"frutitoons-api",configured:missing.length===0,missing}));
if (missing.length) {
  app.listen(process.env.PORT || 8080, () => console.warn("Backend en modo diagnóstico; faltan variables:", missing.join(", ")));
} else {
  const supabase = createClient(process.env.SUPABASE_URL, process.env.SUPABASE_SERVICE_ROLE_KEY);
  const connection = new IORedis(process.env.REDIS_URL, {maxRetriesPerRequest:null});
  const queue = new Queue("episodes", {connection});
  const motion3dQueue = new Queue("motion3d", {connection});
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

  app.post("/api/jobs/motion3d", motion3dAuth, async (req,res) => {
    const parsed = motion3dJobSchema.safeParse(req.body);
    if (!parsed.success) return res.status(400).json({error:"invalid_motion3d_manifest",issues:parsed.error.issues});
    const manifest = parsed.data;
    const fingerprint = createHash("sha256").update(JSON.stringify(manifest)).digest("hex").slice(0,32);
    const queueJobId = `m3d-${fingerprint}`;
    try {
      const job = await motion3dQueue.add("render", manifest, {
        jobId: queueJobId,
        attempts: 2,
        backoff: {type:"exponential",delay:60000},
        removeOnComplete: 100,
        removeOnFail: 500
      });
      const {error:dbError} = await supabase.from("generation_jobs").upsert({
        queue_job_id: String(job.id),
        job_type: "motion3d",
        status: "queued",
        topic: manifest.prompt,
        input_json: manifest,
        progress: 0,
        estimated_cost_usd: 0
      }, {onConflict:"queue_job_id"});
      if (dbError) {
        await job.remove();
        return res.status(500).json({error:"job_persistence_failed"});
      }
      return res.status(202).json({jobId:job.id,status:"queued",engine:"motion3d",deduplicated:job.id !== queueJobId});
    } catch (error) {
      return res.status(503).json({error:"motion3d_queue_unavailable"});
    }
  });

  app.get("/api/jobs/motion3d/:jobId", motion3dAuth, async (req,res) => {
    if (!/^m3d-[a-f0-9]{32}$/.test(req.params.jobId)) return res.status(400).json({error:"invalid_job_id"});
    const {data,error} = await supabase.from("generation_jobs")
      .select("queue_job_id,job_type,status,progress,output_url,last_error,created_at,completed_at")
      .eq("queue_job_id",req.params.jobId).eq("job_type","motion3d").maybeSingle();
    if (error) return res.status(500).json({error:"job_status_unavailable"});
    if (!data) return res.status(404).json({error:"job_not_found"});
    const queueJob = await motion3dQueue.getJob(req.params.jobId);
    const queueState = queueJob ? await queueJob.getState() : data.status;
    return res.json({
      jobId:data.queue_job_id,
      status:data.status === "completed" ? "completed" : queueState,
      progress:Number(data.progress ?? 0),
      videoUrl:data.output_url ?? null,
      error:data.last_error ?? null,
      createdAt:data.created_at,
      completedAt:data.completed_at
    });
  });

  app.listen(process.env.PORT || 8080, () => console.log("Lizh4ck API listening"));
}
