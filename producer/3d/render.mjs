import { chromium } from "playwright";
import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { existsSync,mkdirSync,rmSync } from "node:fs";
import path from "node:path";
import { spawn } from "node:child_process";
import { fileURLToPath } from "node:url";
const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),"../..");
const out=path.join(root,"output","frutitoons-3d-pilot"),frames=path.join(out,"frames");
const duration=Math.max(5,Math.min(12,Number(process.argv[2]||8))),fps=24;
if(existsSync(out))rmSync(out,{recursive:true,force:true});mkdirSync(frames,{recursive:true});
const types={".html":"text/html; charset=utf-8",".js":"text/javascript; charset=utf-8",".json":"application/json"};
const server=createServer(async(req,res)=>{try{const pathname=decodeURIComponent(new URL(req.url,"http://localhost").pathname),target=path.resolve(root,"."+pathname);if(!target.startsWith(root+path.sep))throw Error("invalid_path");const data=await readFile(target);res.writeHead(200,{"content-type":types[path.extname(target)]||"application/octet-stream"});res.end(data);}catch{res.writeHead(404);res.end("not found");}});
await new Promise(resolve=>server.listen(4173,"127.0.0.1",resolve));let browser;
try{browser=await chromium.launch({headless:true,args:["--no-sandbox","--use-gl=angle","--use-angle=swiftshader","--enable-unsafe-swiftshader"]});const page=await browser.newPage({viewport:{width:540,height:960},deviceScaleFactor:1});page.on("pageerror",e=>console.error("scene_error:",e.message));await page.goto("http://127.0.0.1:4173/producer/3d/scene.html",{waitUntil:"networkidle"});await page.waitForFunction(()=>window.__READY__===true,{timeout:30000});const count=Math.ceil(duration*fps);for(let i=0;i<count;i++){await page.evaluate(t=>window.renderFrame(t),i/fps);await page.screenshot({path:path.join(frames,"frame-"+String(i).padStart(5,"0")+".png")});if(i%24===0)console.log("rendered "+i+"/"+count+" frames");}}finally{if(browser)await browser.close();server.close();}
const mp4=path.join(root,"output","frutitoons-3d-pilot.mp4");
await new Promise((resolve,reject)=>{const ff=spawn("ffmpeg",["-y","-framerate",String(fps),"-i",path.join(frames,"frame-%05d.png"),"-c:v","libx264","-preset","veryfast","-crf","20","-pix_fmt","yuv420p","-movflags","+faststart",mp4],{stdio:"inherit"});ff.on("exit",code=>code===0?resolve():reject(Error("ffmpeg_exit_"+code)));});
console.log(JSON.stringify({video:mp4,duration_seconds:duration,fps,width:540,height:960,frames:Math.ceil(duration*fps)}));