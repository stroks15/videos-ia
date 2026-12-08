import "dotenv/config";
import express from "express";
import { createClient } from "@supabase/supabase-js";
import { Queue } from "bullmq";
import IORedis from "ioredis";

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
  app.listen(process.env.PORT || 8080, () => console.log("FrutiToons API listening"));
}
