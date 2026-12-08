import { createClient } from "@supabase/supabase-js";
import { chromium } from "playwright";
import { createServer } from "node:http";
import { createReadStream } from "node:fs";
import { mkdir, rm, writeFile } from "node:fs/promises";
import { spawn } from "node:child_process";
import { createServer as createStaticServer } from "node:http";
import path from "node:path";
import { fileURLToPath } from "node:url";

const jobId = process.env.MOTION3D_JOB_ID ?? "";
if (!/^m3d-[a-f0-9]{32}$/.test(jobId)) throw new Error("Invalid job id.");
const supabaseUrl = process.env.SUPABASE_URL;
const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
if (!supabaseUrl || !serviceKey) throw new Error("Supabase worker credentials are missing.");
const supabase = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
const workerId = `gh-${process.env.GITHUB_RUN_ID ?? "local"}-${process.env.GITHUB_RUN_ATTEMPT ?? "1"}`;
const outputKey = `motion3d/${jobId.slice(4)}/${workerId}.mp4`;
const workDir = path.resolve("artifacts/motion3d", jobId);
let browser;
let heartbeatTimer;
let leaseLost = false;

function runCapture(command, args) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { stdio: ["ignore", "pipe", "inherit"] });
    let stdout = "";
    child.stdout.setEncoding("utf8");
    child.stdout.on("data", chunk => { stdout += chunk; });
    child.once("error", reject);
    child.once("exit", code => code === 0 ? resolve(stdout) : reject(new Error(`${command} exited with code ${code}`)));
  });
}

function run(command, args) {
  return new Promise((resolve, reject) => {
    const child = spawn(command, args, { stdio: "inherit" });
    child.once("error", reject);
    child.once("exit", code => code === 0 ? resolve() : reject(new Error(`${command} exited with code ${code}`)));
  });
}
async function rpc(name, args) {
  const { data, error } = await supabase.rpc(name, args);
  if (error) throw new Error(`${name} failed: ${error.message}`);
  return data;
}
async function updateProgress(value) {
  const { data, error } = await supabase.from("generation_jobs").update({ progress: value, updated_at: new Date().toISOString() })
    .eq("queue_job_id", jobId).eq("job_type", "motion3d").eq("lease_owner", workerId)
    .eq("status", "processing").gt("lease_expires_at", new Date().toISOString()).select("queue_job_id");
  if (error || !data?.length) throw new Error("Worker lease expired while updating progress.");
}

function makePageHtml(job, port) {
  const ratio = job.aspect_ratio;
  const [width, height] = job.resolution.split("x").map(Number);
  const shape = ({
    "01-estudio-en-corte": "box", "02-plano-a-food-truck": "truck",
    "03-boceto-a-objeto": "sphere", "04-vista-explotada": "exploded",
    "05-datos-en-rascacielos": "towers", "06-producto-y-su-mundo": "orbit",
    "07-maqueta-nocturna": "city", "08-circuito-nocturno": "circuit",
    "09-viaje-en-miniatura": "road", "10-lata-con-etiqueta": "can"
  })[job.template_id];
  const safeTitle = String(job.template_name).slice(0, 80);
  const safePrompt = String(job.prompt).slice(0, 180);
  const promptLiteral = JSON.stringify(safePrompt).replace(/</g, "\\u003c").replace(/>/g, "\\u003e").replace(/&/g, "\\u0026");
  return `<!doctype html><html><head><meta charset="utf-8"><style>
  *{box-sizing:border-box}html,body{margin:0;width:100%;height:100%;overflow:hidden;background:#080d18;color:#fff;font-family:Arial,sans-serif}
  #stage{position:relative;width:100vw;height:100vh;background:radial-gradient(ellipse at 50% 42%,#172b45 0%,#080d18 68%)}
  canvas{display:block;width:100%;height:100%}#top{position:absolute;top:5%;left:7%;right:7%;text-transform:uppercase;letter-spacing:.16em;font-size:clamp(12px,2vw,24px);color:#83f0bd;font-weight:700}
  #bottom{position:absolute;left:7%;right:7%;bottom:6%;font-size:clamp(18px,3vw,38px);font-weight:700;line-height:1.15;text-shadow:0 3px 14px #000}
  #sub{font-size:clamp(10px,1.5vw,18px);font-weight:400;color:#b7c8d9;margin-top:12px;letter-spacing:.04em}
  </style></head><body><div id="stage"><div id="top">LIZH4CK · MOTION 3D / ${safeTitle.replace(/[<>&"]/g,"")}</div><div id="bottom"><span id="prompt"></span><div id="sub">DISEÑO 3D · ANIMACIÓN PROCEDURAL · 30 FPS</div></div></div>
  <script type="module">
  import * as THREE from "http://127.0.0.1:${port}/three.module.js";
  const W=${width},H=${height},kind="${shape}";
  document.getElementById("prompt").textContent=${promptLiteral};
  const scene=new THREE.Scene();scene.background=new THREE.Color(0x080d18);
  const camera=new THREE.PerspectiveCamera(36,W/H,.1,100);camera.position.set(5,4.2,8);camera.lookAt(0,0,0);
  const renderer=new THREE.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});
  renderer.setPixelRatio(1);renderer.setSize(W,H);renderer.outputColorSpace=THREE.SRGBColorSpace;renderer.toneMapping=THREE.ACESFilmicToneMapping;renderer.toneMappingExposure=1.25;
  document.getElementById("stage").prepend(renderer.domElement);
  scene.add(new THREE.HemisphereLight(0xb9dcff,0x172033,2));
  const key=new THREE.DirectionalLight(0xffffff,3.2);key.position.set(4,7,5);scene.add(key);
  const rim=new THREE.PointLight(0x55e6bc,36,18);rim.position.set(-4,2,-3);scene.add(rim);
  const floor=new THREE.Mesh(new THREE.PlaneGeometry(30,30),new THREE.MeshStandardMaterial({color:0x0b1423,metalness:.25,roughness:.8}));
  floor.rotation.x=-Math.PI/2;floor.position.y=-1.65;scene.add(floor);
  const grid=new THREE.GridHelper(24,32,0x28516a,0x183047);grid.position.y=-1.63;scene.add(grid);
  const mat=(color,metalness=.55,roughness=.28)=>new THREE.MeshStandardMaterial({color,metalness,roughness});
  const group=new THREE.Group();scene.add(group);
  const teal=mat(0x35d8b0,.7,.22),blue=mat(0x2879b9,.7,.24),gold=mat(0xe8b85b,.65,.25),white=mat(0xd8e8f4,.35,.25),dark=mat(0x172c43,.5,.3);
  function add(geo,m,x,y,z,sx=1,sy=1,sz=1){const o=new THREE.Mesh(geo,m);o.position.set(x,y,z);o.scale.set(sx,sy,sz);group.add(o);return o;}
  if(kind==="sphere"){add(new THREE.IcosahedronGeometry(1.25,2),teal,0,0,0);add(new THREE.TorusGeometry(1.65,.035,12,120),gold,0,0,0).rotation.x=.8;}
  else if(kind==="truck"){add(new THREE.BoxGeometry(2.6,1.15,1.2),teal,-.2,-.45,0);add(new THREE.BoxGeometry(.9,.9,1.15),gold,1.25,-.32,0);for(const x of [-.95,.95])add(new THREE.CylinderGeometry(.28,.28,.16,32),dark,x,-1.08,.62).rotation.z=Math.PI/2;}
  else if(kind==="exploded"){add(new THREE.BoxGeometry(1.8,.28,1.5),teal,0,-.95,0);add(new THREE.BoxGeometry(1.5,.25,1.2),gold,0,-.15,0);add(new THREE.BoxGeometry(1.1,.22,.9),white,0,.65,0);add(new THREE.CylinderGeometry(.22,.22,.8,32),blue,0,1.35,0);}
  else if(kind==="towers"||kind==="city"){for(let i=0;i<7;i++){const h=.5+(i*37%11)/4;add(new THREE.BoxGeometry(.65,h,.65),i%2?blue:teal,(i%4-1.5)*.9,-1.65+h/2,Math.floor(i/4)*1.0-.5);}}
  else if(kind==="circuit"){for(let i=0;i<5;i++){const t=add(new THREE.TorusGeometry(.42+i*.22,.025,8,90),i%2?teal:gold,0,0,0);t.rotation.x=Math.PI/2;}add(new THREE.CylinderGeometry(.45,.45,.32,48),blue,0,0,0);}
  else if(kind==="road"){add(new THREE.BoxGeometry(.85,.55,.85),gold,0,-.45,0);const road=add(new THREE.BoxGeometry(4,.08,1.2),dark,0,-1.35,0);road.rotation.y=-.3;for(let i=0;i<5;i++)add(new THREE.SphereGeometry(.09,16,12),teal,-1.6+i*.8,-1.25,.2);}
  else if(kind==="can"){add(new THREE.CylinderGeometry(.78,.78,2.2,64),teal,0,0,0);add(new THREE.CylinderGeometry(.79,.79,.12,64),gold,0,1.12,0);add(new THREE.CylinderGeometry(.79,.79,.12,64),gold,0,-1.12,0);add(new THREE.TorusGeometry(.8,.035,10,64),white,0,.4,0);}
  else if(kind==="orbit"){add(new THREE.SphereGeometry(.85,48,32),teal,0,0,0);for(let i=0;i<3;i++){const ring=add(new THREE.TorusGeometry(1.5+i*.22,.035,10,100),i===1?gold:blue,0,0,0);ring.rotation.set(i*.8,0,i*.65);}}
  else {add(new THREE.BoxGeometry(1.6,1.6,1.6),teal,0,0,0);add(new THREE.CylinderGeometry(.18,.18,2.4,24),gold,0,0,0);add(new THREE.TorusGeometry(1.45,.03,8,100),blue,0,0,0).rotation.x=1;}
  const stars=new THREE.Group();scene.add(stars);for(let i=0;i<80;i++){const s=new THREE.Mesh(new THREE.SphereGeometry(.018+(i%3)*.008,8,8),i%2?white:teal);s.position.set(Math.sin(i*12.3)*7,Math.cos(i*7.1)*5,Math.cos(i*4.7)*5);stars.add(s);}
  window.renderFrame=(frame)=>{const t=frame/30;group.rotation.y=t*.42;group.rotation.x=Math.sin(t*.55)*.06;camera.position.x=5+Math.sin(t*.18)*.5;camera.position.z=8+Math.cos(t*.18)*.4;camera.lookAt(0,0,0);stars.rotation.y=t*.025;renderer.render(scene,camera);};
  window.renderFrame(0);window.__ready=true;
  </script></body></html>`;
}

async function main() {
  const claimed = await rpc("claim_motion3d_job", { p_queue_job_id: jobId, p_worker_id: workerId, p_lease_seconds: 3600 });
  if (!Array.isArray(claimed) || claimed.length !== 1) {
    console.log("Job is not claimable; it may already be completed or leased.");
    return;
  }
  const job = claimed[0].input_json;
  if (!job || job.schema !== "lizh4ck.motion3d.job.v1") throw new Error("Stored job manifest is invalid.");
  const [width,height] = job.resolution.split("x").map(Number);
  const duration = Number(job.duration_seconds);
  const expectedResolution = job.aspect_ratio === "9:16" ? "1080x1920"
    : job.aspect_ratio === "16:9" ? "1920x1080"
    : job.aspect_ratio === "1:1" ? "1080x1080" : "";
  const allowedTemplates = ["01-estudio-en-corte","02-plano-a-food-truck","03-boceto-a-objeto","04-vista-explotada","05-datos-en-rascacielos","06-producto-y-su-mundo","07-maqueta-nocturna","08-circuito-nocturno","09-viaje-en-miniatura","10-lata-con-etiqueta"];
  if (!allowedTemplates.includes(job.template_id) || typeof job.prompt !== "string" ||
      job.prompt.trim().length < 8 || job.prompt.length > 1200 ||
      ![8,12,16].includes(duration) || job.resolution !== expectedResolution ||
      width*height > 2100000 || job.fps !== 30 ||
      job.scene_code_policy !== "generated_code_must_run_in_isolated_worker") {
    throw new Error("Render limits rejected the manifest.");
  }
  heartbeatTimer = setInterval(async () => {
    try {
      const ok = await rpc("heartbeat_motion3d_job", {p_queue_job_id:jobId,p_worker_id:workerId,p_lease_seconds:3600});
      if (ok !== true) leaseLost = true;
    } catch { leaseLost = true; }
  }, 60000);
  await mkdir(workDir, {recursive:true});
  const server = createStaticServer((req,res) => {
    if (req.url !== "/three.module.js") { res.writeHead(404).end(); return; }
    res.writeHead(200, {"content-type":"text/javascript","cache-control":"no-store","access-control-allow-origin":"*"});
    createReadStream(path.resolve("node_modules/three/build/three.module.js")).pipe(res);
  });
  await new Promise(resolve => server.listen(0,"127.0.0.1",resolve));
  const port = server.address().port;
  try {
    browser = await chromium.launch({headless:true,args:["--no-sandbox","--disable-dev-shm-usage"]});
    const page = await browser.newPage({viewport:{width,height},deviceScaleFactor:1});
    await page.setContent(makePageHtml(job,port),{waitUntil:"load"});
    await page.waitForFunction(()=>window.__ready===true,null,{timeout:30000});
    const total = duration*30;
    for(let frame=0;frame<total;frame++){
      if(leaseLost) throw new Error("Worker lease was lost.");
      await page.evaluate(i=>window.renderFrame(i),frame);
      await page.screenshot({path:path.join(workDir,`frame-${String(frame).padStart(5,"0")}.png`),type:"png"});
      if(frame%30===0) await updateProgress(Math.min(90,Math.floor(frame/total*90)));
    }
    await browser.close(); browser=undefined;
  } finally {
    server.close();
  }
  if(leaseLost) throw new Error("Worker lease was lost before encoding.");
  await updateProgress(92);
  const target = job.resolution;
  const audioMetadata = JSON.parse(await runCapture("python3",["producer/motion3d/prepare_audio.py",String(duration),workDir,job.audio?.music ?? "stickman_marimba",String(job.audio?.sound_effects !== false)]));
  const voicePath = path.join(workDir,"voice.wav");
  if (job.audio?.voiceover === "espeak_ng") {
    await run("espeak-ng",["-v","es","-s","148","-p","48","-w",voicePath,String(job.prompt).slice(0,220)]);
  } else {
    await run("ffmpeg",["-y","-f","lavfi","-i","anullsrc=channel_layout=mono:sample_rate=44100","-t",String(duration),"-c:a","pcm_s16le",voicePath]);
  }
  const ffmpegArgs = ["-y","-framerate","30","-i",path.join(workDir,"frame-%05d.png"),
    "-i",voicePath,"-i",audioMetadata.music];
  for (const event of audioMetadata.events) ffmpegArgs.push("-i",event.path);
  ffmpegArgs.push("-filter_complex",audioMetadata.filter,"-map","0:v","-map","[a]",
    "-t",String(duration),"-vf",`scale=${target.replace("x",":")}:flags=lanczos,format=yuv420p`,
    "-r","30","-c:v","libx264","-preset","ultrafast","-crf","23","-c:a","aac","-b:a","128k",
    "-shortest","-movflags","+faststart",path.join(workDir,"final.mp4"));
  await run("ffmpeg",ffmpegArgs);
  await updateProgress(96);
  const file = await (await import("node:fs/promises")).readFile(path.join(workDir,"final.mp4"));
  const {error:uploadError}=await supabase.storage.from("lizh4ck-renders").upload(outputKey,file,{contentType:"video/mp4",upsert:true,cacheControl:"3600"});
  if(uploadError) throw new Error("Supabase Storage upload failed.");
  const completed=await rpc("complete_motion3d_job",{p_queue_job_id:jobId,p_worker_id:workerId,p_output_url:outputKey});
  if(completed!==true) throw new Error("Job completion rejected because the worker lease is no longer valid.");
  console.log(`Rendered and uploaded private object ${outputKey}`);
}

main().catch(async error=>{
  console.error(error.message);
  if(browser) await browser.close().catch(()=>{});
  await rpc("fail_motion3d_job",{p_queue_job_id:jobId,p_worker_id:workerId,p_error:"Motion3D render failed. Check trusted workflow logs."}).catch(()=>{});
  process.exitCode=1;
}).finally(async()=>{
  if(heartbeatTimer) clearInterval(heartbeatTimer);
  await rm(workDir,{recursive:true,force:true}).catch(()=>{});
});
