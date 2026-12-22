#!/usr/bin/env python3
"""Offline FrutiToons episode renderer. Uses only Pillow, eSpeak and FFmpeg."""
import argparse
import json
import random
import subprocess
import textwrap
from datetime import datetime, timedelta, timezone
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from stickman_audio import build_audio_filter, generate_marimba, sound_events
from viral import build_ass, prepublish_check, publish_pack, score_hook
from characters import draw_character
from scene_assets import make_asset_scene

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "output"
DATA = ROOT / "data"
HISTORY = DATA / "topic-history.json"
W, H = 720, 1280
PALETTE = {"night": (19, 25, 43), "cream": (255, 242, 211), "red": (238, 82, 94),
           "green": (90, 190, 126), "yellow": (255, 199, 82), "purple": (157, 119, 206)}

# Stable visual and vocal identity: the same character keeps its look and voice
# whenever it returns in a story. Pitch/speed are eSpeak performance settings,
# not separate neural voices.
CHARACTER_PROFILES = {
    "Fresa": {"color": (238, 82, 112), "pitch": 68, "speed": 154},
    "Aguacate": {"color": (90, 160, 104), "pitch": 43, "speed": 132},
    "Mango": {"color": (255, 184, 66), "pitch": 73, "speed": 160},
    "Zanahoria": {"color": (237, 119, 65), "pitch": 56, "speed": 146},
    "Naranja": {"color": (247, 145, 49), "pitch": 62, "speed": 150},
    "Pepino": {"color": (102, 178, 112), "pitch": 39, "speed": 128},
    "Pitaya": {"color": (190, 105, 190), "pitch": 76, "speed": 158},
    "Tomate": {"color": (218, 75, 72), "pitch": 48, "speed": 138},
    "Manzana": {"color": (220, 75, 86), "pitch": 64, "speed": 150},
    "Elote": {"color": (245, 197, 75), "pitch": 42, "speed": 130},
    "Limón": {"color": (190, 204, 73), "pitch": 70, "speed": 156},
    "Calabaza": {"color": (225, 137, 62), "pitch": 46, "speed": 136},
    "Narrador": {"color": (220, 230, 240), "pitch": 52, "speed": 148},
}

def character_profile(name):
    """Return a stable character profile, including a safe fallback."""
    return CHARACTER_PROFILES.get(name, {"color": (130, 170, 150), "pitch": 52, "speed": 145})
STORIES = [
    {"topic": "El secreto del invernadero", "fruit": "Fresa", "other": "Aguacate",
     "conflict": "una carta escondida revela una traición",
     "cliff": "¡La firma de la carta es de alguien que sigue viviendo aquí!"},
    {"topic": "La boda que nadie quería", "fruit": "Mango", "other": "Zanahoria",
     "conflict": "un compromiso arreglado sale a la luz",
     "cliff": "Cuando abrió la puerta, vio al verdadero amor de su vida."},
    {"topic": "Herencia de medianoche", "fruit": "Naranja", "other": "Pepino",
     "conflict": "dos hermanos descubren que la herencia desapareció",
     "cliff": "El testamento tiene una página arrancada… y alguien la está leyendo."},
    {"topic": "Amor entre espinas", "fruit": "Pitaya", "other": "Tomate",
     "conflict": "un amor imposible divide a sus familias",
     "cliff": "La prueba de ADN llegó… pero tiene tres nombres."},
    {"topic": "La doble vida de la reina", "fruit": "Manzana", "other": "Elote",
     "conflict": "la protagonista descubre una identidad secreta",
     "cliff": "La persona detrás de la máscara es quien menos imaginaba."},
    {"topic": "El chef impostor", "fruit": "Limón", "other": "Calabaza",
     "conflict": "un concurso culinario esconde un sabotaje",
     "cliff": "La cámara de seguridad acaba de revelar al culpable."},
]

def run(args):
    subprocess.run(args, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.PIPE)

def font(size, bold=False):
    name = "DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf"
    path = Path("/usr/share/fonts/truetype/dejavu") / name
    return ImageFont.truetype(str(path), size) if path.exists() else ImageFont.load_default()

def load_history(path=HISTORY, now=None):
    if not path.exists():
        return []
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        return data if isinstance(data, list) else []
    except (json.JSONDecodeError, OSError):
        return []

def choose_story(history, now=None, rng=None):
    now = now or datetime.now(timezone.utc)
    rng = rng or random
    cutoff = now - timedelta(days=14)
    recent = set()
    for item in history:
        try:
            date = datetime.fromisoformat(item["date"].replace("Z", "+00:00"))
            if date.tzinfo is None:
                date = date.replace(tzinfo=timezone.utc)
            if date >= cutoff:
                recent.add(item["topic"])
        except (KeyError, TypeError, ValueError):
            continue
    options = [s for s in STORIES if s["topic"] not in recent] or STORIES
    return rng.choice(options)

def save_history(story, path=HISTORY, now=None):
    now = now or datetime.now(timezone.utc)
    history = load_history(path)
    cutoff = now - timedelta(days=30)
    kept = []
    for item in history:
        try:
            date = datetime.fromisoformat(item["date"].replace("Z", "+00:00"))
            if date.tzinfo is None:
                date = date.replace(tzinfo=timezone.utc)
            if date >= cutoff:
                kept.append(item)
        except (KeyError, TypeError, ValueError):
            continue
    kept.append({"topic": story["topic"], "date": now.isoformat()})
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(kept, ensure_ascii=False, indent=2), encoding="utf-8")

def make_scene(story, index, dialogue, mood):
    # Con assets 3D en el repo, la escena sale estilo película animada;
    # sin assets, se usa el dibujo procedural como respaldo.
    asset_scene = make_asset_scene(story, index, dialogue, mood)
    if asset_scene is not None:
        return asset_scene
    img = Image.new("RGB", (W, H), PALETTE["night"])
    # Escenario: degradado, focos cálidos tras los personajes y suelo.
    strip = Image.new("RGB", (1, 256))
    for y in range(256):
        t = y / 255
        strip.putpixel((0, y), (int(16 + 26*t), int(22 + 30*t), int(40 + 34*t)))
    img = strip.resize((W, H))
    from PIL import ImageFilter
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for cx in (205, 515):
        gd.ellipse((cx - 190, 190, cx + 190, 640), fill=(255, 196, 110, 34))
    for i in range(26):
        x = (i * 137) % W
        y = 120 + (i * 89) % 430
        r = 3 + (i % 4) * 2
        gd.ellipse((x - r, y - r, x + r, y + r), fill=(255, 224, 160, 90))
    img.paste(Image.alpha_composite(img.convert("RGBA"),
              glow.filter(ImageFilter.GaussianBlur(28))).convert("RGB"), (0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse((-90, 606, W + 90, 800), fill=(30, 38, 58))
    d.ellipse((-90, 606, W + 90, 776), outline=(92, 120, 140), width=3)
    d.rectangle((25, 35, W-25, H-35), outline=(100, 160, 140), width=5)
    d.text((W//2, 90), "FRUTITOONS  •  FRUTINOVELA", anchor="mm",
           font=font(24, True), fill=PALETTE["yellow"])
    draw_character(img, 200, 438, story["fruit"], mood, scale=1.22)
    draw_character(img, 520, 438, story["other"], "angry" if mood == "sad" else "sad", scale=1.22)
    for cx, name in ((200, story["fruit"]), (520, story["other"])):
        d.text((cx, 646), name, anchor="mm", font=font(34, True), fill="white",
               stroke_width=3, stroke_fill=(25, 28, 35))
    d.rounded_rectangle((42, 760, W-42, 1125), radius=28, fill=(247, 241, 224), outline="white", width=4)
    y = 825
    for line in textwrap.wrap(dialogue, width=30)[:5]:
        d.text((W//2, y), line, anchor="mm", font=font(33, True), fill=(32, 38, 49))
        y += 58
    d.text((W//2, 1190), f"CAPÍTULO  •  ESCENA {index+1}/6", anchor="mm",
           font=font(20, True), fill=(190, 205, 210))
    return img


def srt_timestamp(seconds):
    milliseconds = round(seconds * 1000)
    hours, milliseconds = divmod(milliseconds, 3_600_000)
    minutes, milliseconds = divmod(milliseconds, 60_000)
    whole_seconds, milliseconds = divmod(milliseconds, 1000)
    return f"{hours:02d}:{minutes:02d}:{whole_seconds:02d},{milliseconds:03d}"

def build_music_filter(duration):
    """Mix an original, generated ambient synth bed quietly under narration."""
    fade_start = max(0.0, duration - 3.0)
    return (
        f"[1:a]afade=t=in:st=0:d=2,"
        f"afade=t=out:st={fade_start:.3f}:d=3,volume=0.65[music];"
        "[0:a][music]amix=inputs=2:duration=first:dropout_transition=2:"
        "weights='1 0.20'[a]"
    )

def build_subtitle_filter(subtitle_path):
    """Devuelve un filtro libass con subtítulos legibles incrustados en el video."""
    path = str(Path(subtitle_path).resolve())
    escaped = path.replace("\\", "\\\\").replace(":", "\\:").replace("'", "\\'").replace(",", "\\,")
    style = "FontName=DejaVu Sans,FontSize=24,PrimaryColour=&H00FFFFFF,OutlineColour=&H00000000,BorderStyle=1,Outline=3,Shadow=1,Alignment=2,MarginV=170,WrapStyle=2"
    return f"subtitles=filename='{escaped}':force_style='{style}'"


def build_srt(script, scene_seconds):
    entries = []
    for index, dialogue in enumerate(script):
        start = index * scene_seconds
        end = (index + 1) * scene_seconds
        entries.append(
            f"{index + 1}\n{srt_timestamp(start)} --> {srt_timestamp(end)}\n{dialogue}\n"
        )
    return "\n".join(entries) + "\n"

def render(duration=60, voice_file=None):
    duration = max(60, min(90, int(duration)))
    if voice_file is not None:
        voice_file = Path(voice_file).expanduser().resolve()
        if not voice_file.is_file():
            raise FileNotFoundError(f"No existe el archivo de voz: {voice_file}")
    DATA.mkdir(exist_ok=True)
    OUT.mkdir(exist_ok=True)
    now = datetime.now(timezone.utc)
    history = load_history()
    story = choose_story(history, now)
    save_history(story, now=now)
    script = [
        f"¡No puedo creer lo que encontré! Hoy, en {story['topic']}.",
        f"{story['fruit']} pensó que todo estaba bien, pero {story['conflict']}.",
        f"{story['other']} juró que no sabía nada. Sin embargo, sus ojos contaban otra historia.",
        "Esa noche, una llamada cambió el destino de todos. Nadie estaba preparado.",
        f"«Dime la verdad», gritó {story['fruit']}. El silencio fue la peor respuesta.",
        story["cliff"],
    ]
    moods = ["sad", "angry", "sad", "angry", "sad", "angry"]
    scene_seconds = duration / len(script)
    clips = []
    for i, dialogue in enumerate(script):
        png = OUT / f"scene_{i:02d}.png"
        wav = OUT / f"voice_{i:02d}.wav"
        clip = OUT / f"clip_{i:02d}.mp4"
        make_scene(story, i, dialogue, moods[i]).save(png)
        # Voz predeterminada: eSpeak NG con perfiles estables por personaje.
        # Si el usuario aporta una narración propia, el clip se renderiza sin voz
        # y esa pista se sincroniza en la mezcla final (no se reutiliza la voz demo del ZIP).
        if voice_file is None:
            speaker = story["fruit"] if i in (1, 4) else story["other"] if i == 2 else "Narrador"
            profile = character_profile(speaker)
            run(["espeak-ng", "-v", "es", "-p", str(profile["pitch"]),
                 "-s", str(profile["speed"]), "-w", str(wav), dialogue])
        frames = round(scene_seconds * 24)
        vf = (f"scale=1080:1920:force_original_aspect_ratio=increase,"
              f"crop=1080:1920,zoompan=z='min(zoom+0.0005,1.07)':d=1:"
              f"x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':s=1080x1920:fps=24,format=yuv420p")
        command = ["ffmpeg", "-y", "-loop", "1", "-framerate", "24", "-i", str(png)]
        if voice_file is None:
            command += ["-i", str(wav)]
        command += ["-vf", vf, "-frames:v", str(frames), "-t", f"{scene_seconds:.4f}",
                    "-r", "24", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "27"]
        if voice_file is None:
            command += ["-af", "apad", "-c:a", "aac", "-b:a", "96k", "-shortest"]
        else:
            command += ["-an"]
        command += [str(clip)]
        run(command)
        clips.append(clip)
    concat = OUT / "concat.txt"
    concat.write_text("".join(f"file '{p.name}'\n" for p in clips), encoding="utf-8")
    stamp = now.strftime("%Y%m%d-%H%M%S")
    intermediate = OUT / f"frutitoons-{stamp}-nosubs.mp4"
    final = OUT / f"frutitoons-{stamp}.mp4"
    subtitles = OUT / f"frutitoons-{stamp}.srt"
    subtitles.write_text(build_srt(script, scene_seconds), encoding="utf-8")
    # Subtítulos ASS con karaoke por palabra y zona segura para TikTok/Reels/Shorts.
    viral_scenes = [{"visual": f"Escena {i + 1}", "audio": line, "caption": line,
                     "start_seconds": i * scene_seconds, "duration_seconds": scene_seconds}
                    for i, line in enumerate(script)]
    ass_subtitles = OUT / f"frutitoons-{stamp}.ass"
    ass_subtitles.write_text(build_ass(viral_scenes, style="comic"), encoding="utf-8")
    music = OUT / "stickman-marimba.wav"
    generate_marimba(music, duration)
    events = sound_events(duration, scene_seconds)
    mix_command = ["ffmpeg", "-y", "-f", "concat", "-safe", "0", "-i", str(concat)]
    if voice_file is not None:
        mix_command += ["-i", str(voice_file)]
        voice_index, music_index = 1, 2
    else:
        voice_index, music_index = 0, 1
    mix_command += ["-i", str(music)]
    for _at, effect_path, _gain in events:
        mix_command += ["-i", str(effect_path)]
    mix_command += [
        "-filter_complex", build_audio_filter(duration, voice_index, music_index, events),
        "-map", "0:v:0", "-map", "[a]",
        "-vf", build_subtitle_filter(ass_subtitles),
        "-c:v", "libx264", "-preset", "veryfast", "-crf", "25",
        "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart",
        "-t", f"{duration:.3f}", str(intermediate)
    ]
    run(mix_command)
    run(["ffmpeg", "-y", "-i", str(intermediate), "-i", str(subtitles),
         "-map", "0", "-map", "1:0", "-c", "copy", "-c:s", "mov_text",
         "-metadata:s:s:0", "language=spa", "-movflags", "+faststart", str(final)])
    intermediate.unlink(missing_ok=True)
    metadata = {"topic": story["topic"], "duration_seconds_target": duration,
                "format": "1080x1920", "fps": 24, "script": script,
                "video": str(final.relative_to(ROOT)),
                "subtitles": str(subtitles.relative_to(ROOT)), "subtitle_format": "mov_text",
                "subtitles_burned_in": True, "subtitle_style": "ass_karaoke_comic_safe_zone",
                "ass_subtitles": str(ass_subtitles.relative_to(ROOT)),
                "hook": script[0], "hook_score": score_hook(script[0]),
                "publish_pack": publish_pack(story["topic"], script[0]),
                "prepublish": prepublish_check(viral_scenes, script[0]),
                "generated_at": now.isoformat(), "cost_usd": 0,
                "soundtrack": "stickman_original_marimba_with_cc0_sfx",
                "voice_source": "custom_file" if voice_file is not None else "espeak_ng_character_profiles",
                "audio_loudness_target_lufs": -16, "status": "rendered_not_published"}
    (OUT / "episode.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(metadata, ensure_ascii=False))
    return final

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--duration", type=int, default=60)
    parser.add_argument("--voice-file", type=Path, default=None,
                        help="Narración completa en WAV/MP3/M4A; si se omite, se usa eSpeak NG por personaje.")
    args = parser.parse_args()
    render(args.duration, args.voice_file)
