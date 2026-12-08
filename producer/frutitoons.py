#!/usr/bin/env python3
"""Free, template-driven FrutiToons episode producer. No paid AI APIs required."""
import argparse, json, math, os, random, subprocess, textwrap
from datetime import datetime, timezone
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "output"
DATA = ROOT / "data"
HISTORY = DATA / "topic-history.json"
W, H = 720, 1280
PALETTE = {"night":(19,25,43),"cream":(255,242,211),"red":(238,82,94),"green":(90,190,126),"yellow":(255,199,82),"purple":(157,119,206),"white":(255,255,255)}

STORIES = [
 {"topic":"El secreto del invernadero","fruit":"Fresa","other":"Aguacate","conflict":"una carta escondida revela una traición","cliff":"¡La firma de la carta es de alguien que sigue viviendo aquí!"},
 {"topic":"La boda que nadie quería","fruit":"Mango","other":"Zanahoria","conflict":"un compromiso arreglado sale a la luz","cliff":"Cuando abrió la puerta, vio al verdadero amor de su vida."},
 {"topic":"Herencia de medianoche","fruit":"Naranja","other":"Pepino","conflict":"dos hermanos descubren que la herencia desapareció","cliff":"El testamento tiene una página arrancada… y alguien la está leyendo."},
 {"topic":"Amor entre espinas","fruit":"Pitaya","other":"Tomate","conflict":"un amor imposible divide a sus familias","cliff":"La prueba de ADN llegó… pero tiene tres nombres."},
 {"topic":"La doble vida de la reina","fruit":"Manzana","other":"Elote","conflict":"la protagonista descubre una identidad secreta","cliff":"La persona detrás de la máscara es quien menos imaginaba."},
 {"topic":"El chef impostor","fruit":"Limón","other":"Calabaza","conflict":"un concurso culinario esconde un sabotaje","cliff":"La cámara de seguridad acaba de revelar al culpable."}
]

def font(size, bold=False):
    candidates = ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]
    for p in candidates:
        if Path(p).exists(): return ImageFont.truetype(p,size)
    return ImageFont.load_default()

def safe_run(args):
    subprocess.run(args, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.PIPE)

def pick_story():
    DATA.mkdir(exist_ok=True)
    history = json.loads(HISTORY.read_text()) if HISTORY.exists() else []
    recent = {x["topic"] for x in history[-28:]}
    candidates = [s for s in STORIES if s["topic"] not in recent]
    if not candidates: candidates = STORIES[:]
    story = random.choice(candidates)
    history.append({"topic":story["topic"],"date":datetime.now(timezone.utc).isoformat()})
    HISTORY.write_text(json.dumps(history[-60:],ensure_ascii=False,indent=2))
    return story, "Rotación editorial: tema no usado en los últimos 14 días cuando existe historial suficiente."

def fruit(draw, cx, cy, name, color, mood="sad"):
    r=150
    draw.ellipse((cx-r,cy-r,cx+r,cy+r),fill=color,outline=(35,38,48),width=9)
    draw.ellipse((cx-18,cy-r-45,cx+20,cy-r+8),fill=(78,145,75),outline=(35,38,48),width=5)
    for ex in (cx-52,cx+52):
        draw.ellipse((ex-13,cy-28,ex+13,cy+12),fill=(25,28,35))
    if mood=="sad":
        draw.arc((cx-38,cy+20,cx+38,cy+92),190,350,fill=(35,38,48),width=9)
    elif mood=="angry":
        draw.line((cx-90,cy-65,cx-25,cy-45),fill=(35,38,48),width=10)
        draw.line((cx+25,cy-45,cx+90,cy-65),fill=(35,38,48),width=10)
        draw.arc((cx-42,cy+22,cx+42,cy+90),190,350,fill=(35,38,48),width=9)
    else:
        draw.arc((cx-42,cy+5,cx+42,cy+85),10,170,fill=(35,38,48),width=9)
    draw.text((cx,cy+190),name,anchor="mm",font=font(38,True),fill=(255,255,255),stroke_width=3,stroke_fill=(25,28,35))

def make_scene(story, idx, text, mood):
    img=Image.new("RGB",(W,H),PALETTE["night"])
    d=ImageDraw.Draw(img)
    # stylized greenhouse background
    for y in range(0,H,8):
        shade=int(24+18*y/H)
        d.line((0,y,W,y),fill=(shade,shade+8,shade+20),width=8)
    d.rectangle((30,45,W-30,H-45),outline=(100,160,140),width=5)
    d.text((W//2,100),f"FRUTITOONS  •  CAPÍTULO",anchor="mm",font=font(24,True),fill=PALETTE["yellow"])
    fruit(d,235,480,story["fruit"],PALETTE["red"] if story["fruit"]!="Mango" else PALETTE["yellow"],mood)
    fruit(d,520,480,story["other"],PALETTE["green"],"angry" if mood=="sad" else "sad")
    d.rounded_rectangle((48,790,W-48,1125),radius=28,fill=(247,241,224),outline=(255,255,255),width=4)
    lines=textwrap.wrap(text,width=31)
    y=850
    for line in lines[:5]:
        d.text((W//2,y),line,anchor="mm",font=font(35,True),fill=(32,38,49))
        y+=58
    d.text((W//2,1190),f"EPISODIO EN PROGRESO  •  {idx+1}/6",anchor="mm",font=font(20,True),fill=(190,205,210))
    return img

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--duration",type=int,default=60)
    args=ap.parse_args()
    duration=max(60,min(90,args.duration))
    story,reason=pick_story()
    OUT.mkdir(exist_ok=True)
    DATA.mkdir(exist_ok=True)
    scenes=[
      f"¡No puedo creer lo que encontré! Hoy, en {story['topic']}.",
      f"{story['fruit']} pensó que todo estaba bien, pero {story['conflict']}.",
      f"{story['other']} juró que no sabía nada. Sin embargo, sus ojos contaban otra historia.",
      "Esa noche, una llamada cambió el destino de todos. Nadie estaba preparado.",
      f"«Dime la verdad», gritó {story['fruit']}. El silencio fue la peor respuesta.",
      story["cliff"]
    ]
    moods=["sad","angry","sad","angry","sad","angry"]
    colors=[PALETTE["red"],PALETTE["yellow"],PALETTE["green"],PALETTE["purple"],PALETTE["red"],PALETTE["yellow"]]
    clip_paths=[]
    for i,line in enumerate(scenes):
        img=make_scene(story,i,line,moods[i])
        png=OUT/f"scene_{i:02d}.png"; img.save(png)
        wav=OUT/f"voice_{i:02d}.wav"
        # Fully offline Spanish speech synthesis (espeak-ng)
        if subprocess.call(["bash","-lc","command -v espeak-ng >/dev/null 2>&1"])==0:
            safe_run(["espeak-ng","-v","es-mx","-s","150","-w",str(wav),line])
        else:
            safe_run(["espeak","-v","es","-s","150","-w",str(wav),line])
        clip=OUT/f"clip_{i:02d}.mp4"
        safe_run(["ffmpeg","-y","-loop","1","-i",str(png),"-i",str(wav),"-t",str(duration/6),"-vf",f"scale=1080:1920,zoompan=z='min(zoom+0.0007,1.08)':d=1:s=1080x1920:fps=24,format=yuv420p","-r","24","-c:v","libx264","-preset","ultrafast","-c:a","aac","-shortest",str(clip)])
        clip_paths.append(clip)
    listing=OUT/"concat.txt"
    listing.write_text("".join(f"file '{p.name}'\n" for p in clip_paths))
    stamp=datetime.now().strftime("%Y%m%d-%H%M")
    final=OUT/f"frutitoons-{stamp}.mp4"
    safe_run(["ffmpeg","-y","-f","concat","-safe","0","-i",str(listing),"-vf","scale=1080:1920,setsar=1","-c:v","libx264","-preset","veryfast","-crf","25","-c:a","aac","-b:a","128k","-movflags","+faststart",str(final)])
    meta={"topic":story["topic"],"selection_reason":reason,"duration_seconds":duration,"format":"1080x1920","fps":24,"script":scenes,"video":str(final.relative_to(ROOT)),"generated_at":datetime.now(timezone.utc).isoformat(),"cost_usd":0,"status":"rendered_not_published"}
    (OUT/"episode.json").write_text(json.dumps(meta,ensure_ascii=False,indent=2))
    print(json.dumps(meta,ensure_ascii=False))
if __name__=="__main__": main()
