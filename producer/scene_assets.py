#!/usr/bin/env python3
"""Escenas FrutiToons con arte 3D: personajes y escenarios como assets.

Si el repo trae `assets/personajes/<slug>.png` y
`assets/escenarios/mansion.jpg`, la escena se compone con ese arte estilo
película animada (personajes de gala en la mansión). Si falta cualquier
asset, devuelve None y el productor usa el dibujo procedural de
`characters.py` como respaldo, para que la producción diaria nunca se caiga
por un archivo ausente.
"""
import textwrap
import zipfile
import unicodedata
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "assets"
W, H = 720, 1280


def slug(name):
    plain = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    return plain.lower().replace("ñ", "n").replace(" ", "-")


def _font(size, bold=True):
    names = ["DejaVuSerif-Bold.ttf" if bold else "DejaVuSerif.ttf", "DejaVuSans-Bold.ttf"]
    for name in names:
        path = Path("/usr/share/fonts/truetype/dejavu") / name
        if path.exists():
            return ImageFont.truetype(str(path), size)
    return ImageFont.load_default()


@lru_cache(maxsize=32)
def _sprite(name, assets_dir):
    path = Path(assets_dir) / "personajes" / f"{slug(name)}.png"
    if not path.exists():
        return None
    return Image.open(path).convert("RGBA")


@lru_cache(maxsize=4)
def _background(assets_dir):
    folder = Path(assets_dir) / "escenarios"
    for candidate in ("mansion.jpg", "mansion.png", "mansion.webp"):
        path = folder / candidate
        if path.exists():
            return Image.open(path).convert("RGB").resize((W, H), Image.LANCZOS)
    return None


_extracted = False


def _ensure_assets():
    """Si los assets llegaron como ZIP al repo, se descomprimen una vez."""
    global _extracted
    if _extracted:
        return
    _extracted = True
    if (ASSETS / "personajes").exists():
        return
    bundle = ROOT / "assets-frutitoons-3d.zip"
    if bundle.exists():
        with zipfile.ZipFile(bundle) as zf:
            for member in zf.namelist():
                if member.startswith("assets/") and ".." not in member:
                    zf.extract(member, ROOT)


def assets_available(fruit, other, assets_dir=None):
    if assets_dir is None:
        _ensure_assets()
    assets_dir = str(assets_dir or ASSETS)
    return (_background(assets_dir) is not None
            and _sprite(fruit, assets_dir) is not None
            and _sprite(other, assets_dir) is not None)


def make_asset_scene(story, index, dialogue, mood, assets_dir=None):
    """Compone la escena 720x1280 con arte 3D o devuelve None sin assets."""
    if assets_dir is None:
        _ensure_assets()
    assets_dir = str(assets_dir or ASSETS)
    background = _background(assets_dir)
    left = _sprite(story["fruit"], assets_dir)
    right = _sprite(story["other"], assets_dir)
    if background is None or left is None or right is None:
        return None
    canvas = background.convert("RGBA")
    # Oscurecer la parte baja para que el diálogo se lea sobre la alfombra.
    shade = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shade).rectangle((0, 900, W, H), fill=(0, 0, 0, 110))
    canvas.alpha_composite(shade.filter(ImageFilter.GaussianBlur(60)))
    # Personajes de pie sobre el suelo de la mansión, con sombra de contacto.
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    placements = [(left, 205, 1010, 640), (right, 520, 1010, 640)]
    for _, cx, base_y, _ in placements:
        sd.ellipse((cx - 130, base_y - 24, cx + 130, base_y + 20), fill=(0, 0, 0, 130))
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(16)))
    for sprite, cx, base_y, height in placements:
        scaled = sprite.resize((int(sprite.width * height / sprite.height), height),
                               Image.LANCZOS)
        canvas.alpha_composite(scaled, (cx - scaled.width // 2, base_y - height))
    d = ImageDraw.Draw(canvas)
    d.text((W // 2, 72), "FRUTINOVELA", anchor="mm", font=_font(58),
           fill=(255, 214, 120, 255), stroke_width=3, stroke_fill=(60, 30, 10, 255))
    d.text((W // 2, 122), story["topic"].upper(), anchor="mm", font=_font(25),
           fill=(255, 240, 210, 255), stroke_width=2, stroke_fill=(60, 30, 10, 255))
    for cx, name in ((205, story["fruit"]), (520, story["other"])):
        d.text((cx, 1046), name, anchor="mm", font=_font(30),
               fill=(255, 255, 255, 255), stroke_width=3, stroke_fill=(25, 28, 35, 255))
    d.rounded_rectangle((36, 1086, W - 36, 1218), radius=24,
                        fill=(20, 16, 28, 205), outline=(255, 214, 120, 255), width=3)
    y = 1118
    for line in textwrap.wrap(dialogue, width=34)[:3]:
        d.text((W // 2, y), line, anchor="mm", font=_font(29),
               fill=(255, 248, 235, 255))
        y += 40
    d.text((W // 2, 1252), f"ESCENA {index + 1}/6", anchor="mm", font=_font(19),
           fill=(230, 220, 205, 255), stroke_width=2, stroke_fill=(0, 0, 0, 255))
    return canvas.convert("RGB")
