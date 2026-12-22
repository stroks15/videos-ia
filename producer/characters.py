#!/usr/bin/env python3
"""Personajes FrutiToons detallados por especie, renderizados con Pillow.

Objetivo: lo más realista posible sin salir del pipeline gratuito y offline.
Cada personaje se dibuja a 3x y se reduce con Lanczos: forma propia de la
fruta/verdura, degradado de volumen, luz y sombra, textura de la piel
(semillas, poros, vetas, granos, escamas), hojas/tallo, brazos, pies y un
rostro completo (ojos con iris y brillo, cejas, mejillas, boca con dientes
y lengua según la emoción). La identidad es estable: la textura usa una
semilla fija por personaje, así Fresa siempre es la misma Fresa.

Un fotorrealismo total exigiría assets generados por un modelo de imagen y
perdería consistencia entre episodios; este motor procedural es el máximo
realismo reproducible gratis en cada render.
"""
import math
import random
from functools import lru_cache

from PIL import Image, ImageDraw, ImageFilter

SS = 3                 # supersampling
SIZE = 300             # tamaño final del sprite
S = SIZE * SS          # lienzo de trabajo
CX = CY = S // 2


def _shade(color, factor):
    return tuple(max(0, min(255, int(c * factor))) for c in color[:3])


def _mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _gradient(size, top, bottom, diagonal=True):
    """Degradado suave rápido: tira de 256 pasos reescalada con bicúbico."""
    strip = Image.new("RGB", (1, 256))
    for y in range(256):
        strip.putpixel((0, y), _mix(top, bottom, y / 255))
    img = strip.resize((size, size), Image.BICUBIC)
    if diagonal:
        # Luz desde la esquina superior izquierda, sombra hacia la inferior derecha.
        light_strip = Image.new("L", (256, 1))
        for x in range(256):
            light_strip.putpixel((x, 0), int(255 * (1 - x / 255)))
        light_mask = light_strip.resize((size, size), Image.BICUBIC)
        white = Image.new("RGB", (size, size), (255, 255, 255))
        img = Image.composite(white, img, light_mask.point(lambda v: int(v * 0.20)))
    return img


def _bezier(p0, p1, p2, p3, steps=40):
    points = []
    for i in range(steps + 1):
        t = i / steps
        mt = 1 - t
        x = mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1]
        points.append((x, y))
    return points


def _body_mask(name):
    """Silueta propia de cada especie sobre el lienzo de trabajo."""
    mask = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(mask)
    u = SS  # unidad: 1 px final
    if name == "Fresa":
        pts = []
        pts += _bezier((CX, CY - 105*u), (CX - 105*u, CY - 115*u), (CX - 118*u, CY - 10*u), (CX - 55*u, CY + 80*u))
        pts += _bezier((CX - 55*u, CY + 80*u), (CX - 25*u, CY + 118*u), (CX + 25*u, CY + 118*u), (CX + 55*u, CY + 80*u))
        pts += _bezier((CX + 55*u, CY + 80*u), (CX + 118*u, CY - 10*u), (CX + 105*u, CY - 115*u), (CX, CY - 105*u))
        d.polygon(pts, fill=255)
    elif name == "Aguacate":
        d.ellipse((CX - 72*u, CY - 118*u, CX + 72*u, CY + 10*u), fill=255)
        d.ellipse((CX - 102*u, CY - 45*u, CX + 102*u, CY + 122*u), fill=255)
    elif name == "Mango":
        d.ellipse((CX - 92*u, CY - 118*u, CX + 98*u, CY + 118*u), fill=255)
    elif name == "Zanahoria":
        pts = []
        pts += _bezier((CX - 82*u, CY - 95*u), (CX - 88*u, CY - 20*u), (CX - 35*u, CY + 80*u), (CX, CY + 132*u))
        pts += _bezier((CX, CY + 132*u), (CX + 35*u, CY + 80*u), (CX + 88*u, CY - 20*u), (CX + 82*u, CY - 95*u))
        pts += _bezier((CX + 82*u, CY - 95*u), (CX + 40*u, CY - 118*u), (CX - 40*u, CY - 118*u), (CX - 82*u, CY - 95*u))
        d.polygon(pts, fill=255)
    elif name == "Pepino":
        d.rounded_rectangle((CX - 68*u, CY - 128*u, CX + 68*u, CY + 128*u), radius=66*u, fill=255)
    elif name == "Pitaya":
        d.ellipse((CX - 88*u, CY - 122*u, CX + 88*u, CY + 122*u), fill=255)
    elif name == "Tomate":
        for dx in (-58, 0, 58):
            d.ellipse((CX + (dx-72)*u, CY - 100*u, CX + (dx+72)*u, CY + 112*u), fill=255)
    elif name == "Manzana":
        d.ellipse((CX - 106*u, CY - 96*u, CX + 10*u, CY + 118*u), fill=255)
        d.ellipse((CX - 10*u, CY - 96*u, CX + 106*u, CY + 118*u), fill=255)
        d.ellipse((CX - 92*u, CY - 62*u, CX + 92*u, CY + 122*u), fill=255)
    elif name == "Elote":
        d.rounded_rectangle((CX - 66*u, CY - 130*u, CX + 66*u, CY + 118*u), radius=60*u, fill=255)
    elif name == "Limón":
        pts = []
        pts += _bezier((CX, CY - 132*u), (CX - 95*u, CY - 95*u), (CX - 105*u, CY + 60*u), (CX, CY + 132*u))
        pts += _bezier((CX, CY + 132*u), (CX + 105*u, CY + 60*u), (CX + 95*u, CY - 95*u), (CX, CY - 132*u))
        d.polygon(pts, fill=255)
    elif name == "Calabaza":
        for dx, w in ((-78, 62), (-42, 78), (0, 86), (42, 78), (78, 62)):
            d.ellipse((CX + (dx-w)*u, CY - 102*u, CX + (dx+w)*u, CY + 112*u), fill=255)
    else:  # Naranja y genéricos
        d.ellipse((CX - 108*u, CY - 108*u, CX + 108*u, CY + 112*u), fill=255)
    return mask


# Paleta por especie: (luz, base, sombra)
PALETTES = {
    "Fresa": ((255, 120, 130), (232, 38, 72), (150, 12, 42)),
    "Aguacate": ((70, 130, 62), (38, 92, 44), (18, 52, 26)),
    "Mango": ((255, 214, 110), (250, 166, 52), (214, 92, 34)),
    "Zanahoria": ((255, 168, 92), (240, 112, 42), (176, 66, 22)),
    "Naranja": ((255, 190, 96), (247, 133, 32), (196, 88, 16)),
    "Pepino": ((128, 196, 116), (70, 152, 78), (34, 96, 48)),
    "Pitaya": ((244, 114, 182), (219, 39, 119), (150, 16, 82)),
    "Tomate": ((255, 122, 96), (228, 48, 42), (156, 22, 28)),
    "Manzana": ((255, 128, 118), (216, 32, 52), (142, 14, 36)),
    "Elote": ((255, 226, 128), (248, 196, 64), (206, 150, 32)),
    "Limón": ((255, 244, 150), (244, 214, 62), (196, 164, 28)),
    "Calabaza": ((255, 172, 92), (236, 116, 36), (172, 70, 20)),
}
DEFAULT_PALETTE = ((240, 240, 240), (200, 210, 220), (140, 155, 170))


def _leaf(draw, x, y, length, angle, color=(52, 140, 62), width_scale=0.34):
    """Hoja con vena central, apuntando según el ángulo (grados, 0 = arriba)."""
    rad = math.radians(angle)
    tip = (x + math.sin(rad) * length, y - math.cos(rad) * length)
    side = length * width_scale
    perp = (math.cos(rad), math.sin(rad))
    mid = ((x + tip[0]) / 2, (y + tip[1]) / 2)
    left = (mid[0] - perp[0] * side, mid[1] - perp[1] * side)
    right = (mid[0] + perp[0] * side, mid[1] + perp[1] * side)
    pts = _bezier((x, y), left, left, tip, 24) + _bezier(tip, right, right, (x, y), 24)
    draw.polygon(pts, fill=color + (255,))
    draw.line((x, y, tip[0], tip[1]), fill=_shade(color, 0.62) + (255,), width=3 * SS)


def _texture(layer, name, mask, rng):
    """Textura de piel recortada a la silueta."""
    tex = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(tex)
    u = SS
    light, base, dark = PALETTES.get(name, DEFAULT_PALETTE)

    def inside(x, y):
        return 0 <= x < S and 0 <= y < S and mask.getpixel((int(x), int(y))) > 128

    if name == "Fresa":
        for row in range(-4, 6):
            for col in range(-4, 5):
                x = CX + col * 26*u + (13*u if row % 2 else 0) + rng.randint(-3, 3)*u
                y = CY + row * 24*u + rng.randint(-3, 3)*u
                if inside(x, y) and abs(x - CX) + abs(y - (CY - 6*u)) > 58*u:
                    d.ellipse((x - 4*u, y - 6*u, x + 4*u, y + 7*u), fill=(255, 226, 170, 235))
                    d.ellipse((x - 2*u, y - 3*u, x + 2*u, y + 4*u), fill=(255, 244, 205, 255))
    elif name == "Aguacate":
        for _ in range(900):
            x, y = rng.uniform(CX - 105*u, CX + 105*u), rng.uniform(CY - 122*u, CY + 125*u)
            in_flesh = ((x - CX) / (86*u))**2 + ((y - (CY - 6*u)) / (112*u))**2 < 1
            if inside(x, y) and not in_flesh:
                r = rng.uniform(2, 5) * u
                tone = _shade(base, rng.uniform(0.72, 1.28))
                d.ellipse((x - r, y - r, x + r, y + r), fill=tone + (110,))
        # Pulpa interior y hueso: es medio aguacate, como en la vida real.
        flesh = Image.new("L", (S, S), 0)
        fd = ImageDraw.Draw(flesh)
        fd.ellipse((CX - 58*u, CY - 102*u, CX + 58*u, CY - 2*u), fill=255)
        fd.ellipse((CX - 86*u, CY - 32*u, CX + 86*u, CY + 106*u), fill=255)
        flesh_img = _gradient(S, (236, 246, 178), (168, 204, 110)).convert("RGBA")
        layer.paste(flesh_img, (0, 0), flesh)
        pit = _gradient(S, (168, 106, 62), (96, 54, 30)).convert("RGBA")
        pit_mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(pit_mask).ellipse((CX - 38*u, CY + 46*u, CX + 38*u, CY + 118*u), fill=255)
        layer.paste(pit, (0, 0), pit_mask)
        d.ellipse((CX - 24*u, CY + 58*u, CX - 4*u, CY + 78*u), fill=(255, 235, 210, 120))
    elif name == "Mango":
        for _ in range(500):
            x, y = rng.uniform(CX - 95*u, CX + 100*u), rng.uniform(CY - 118*u, CY + 120*u)
            if inside(x, y):
                r = rng.uniform(1.5, 3.5) * u
                d.ellipse((x - r, y - r, x + r, y + r), fill=_shade(base, rng.uniform(0.85, 1.15)) + (90,))
        blush = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(blush).ellipse((CX + 5*u, CY - 120*u, CX + 125*u, CY + 10*u), fill=(232, 84, 72, 120))
        tex.alpha_composite(blush.filter(ImageFilter.GaussianBlur(18 * u)))
    elif name == "Zanahoria":
        for i, y in enumerate(range(CY - 78*u, CY + 105*u, 26*u)):
            width = 84*u - abs(y - (CY - 60*u)) * 0.34
            d.arc((CX - width, y - 12*u, CX + width, y + 16*u), 15, 165,
                  fill=_shade(dark, 1.05) + (150,), width=4*u)
            d.arc((CX - width, y - 9*u, CX + width, y + 19*u), 15, 165,
                  fill=_shade(light, 1.0) + (90,), width=2*u)
    elif name in ("Naranja", "Limón"):
        for _ in range(1400):
            x, y = rng.uniform(CX - 110*u, CX + 110*u), rng.uniform(CY - 125*u, CY + 125*u)
            if inside(x, y):
                r = rng.uniform(1.2, 2.6) * u
                tone = _shade(dark, rng.uniform(0.9, 1.15)) if rng.random() < 0.6 else _shade(light, 1.02)
                d.ellipse((x - r, y - r, x + r, y + r), fill=tone + (72,))
    elif name == "Pepino":
        for dx in (-46, -23, 0, 23, 46):
            d.line((CX + dx*u, CY - 118*u, CX + dx*u, CY + 118*u),
                   fill=(196, 232, 172, 120), width=7*u)
        for _ in range(260):
            x, y = rng.uniform(CX - 66*u, CX + 66*u), rng.uniform(CY - 124*u, CY + 124*u)
            if inside(x, y):
                r = rng.uniform(1.5, 3) * u
                d.ellipse((x - r, y - r, x + r, y + r), fill=(220, 246, 205, 130))
    elif name == "Pitaya":
        for angle in range(0, 360, 24):
            rad = math.radians(angle)
            for dist in (62, 88):
                x = CX + math.sin(rad) * dist * u * 0.92
                y = CY - math.cos(rad) * dist * u * 1.12
                if inside(x, y):
                    _leaf(d, x, y, 22*u, angle, color=(116, 196, 104))
    elif name == "Tomate":
        for _ in range(240):
            x, y = rng.uniform(CX - 118*u, CX + 118*u), rng.uniform(CY - 100*u, CY + 112*u)
            if inside(x, y):
                r = rng.uniform(1.2, 2.4) * u
                d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 190, 170, 52))
    elif name == "Manzana":
        d.ellipse((CX - 106*u, CY - 96*u, CX + 10*u, CY + 118*u), fill=255)
        d.ellipse((CX - 10*u, CY - 96*u, CX + 106*u, CY + 118*u), fill=255)
        d.ellipse((CX - 92*u, CY - 62*u, CX + 92*u, CY + 122*u), fill=255)
    elif name == "Elote":
        d.rounded_rectangle((CX - 66*u, CY - 130*u, CX + 66*u, CY + 118*u), radius=60*u, fill=255)
    elif name == "Limón":
        pts = []
        pts += _bezier((CX, CY - 132*u), (CX - 95*u, CY - 95*u), (CX - 105*u, CY + 60*u), (CX, CY + 132*u))
        pts += _bezier((CX, CY + 132*u), (CX + 105*u, CY + 60*u), (CX + 95*u, CY - 95*u), (CX, CY - 132*u))
        d.polygon(pts, fill=255)
    elif name == "Calabaza":
        for dx, w in ((-78, 62), (-42, 78), (0, 86), (42, 78), (78, 62)):
            d.ellipse((CX + (dx-w)*u, CY - 102*u, CX + (dx+w)*u, CY + 112*u), fill=255)
    else:  # Naranja y genéricos
        d.ellipse((CX - 108*u, CY - 108*u, CX + 108*u, CY + 112*u), fill=255)
    return mask


# Paleta por especie: (luz, base, sombra)
PALETTES = {
    "Fresa": ((255, 120, 130), (232, 38, 72), (150, 12, 42)),
    "Aguacate": ((70, 130, 62), (38, 92, 44), (18, 52, 26)),
    "Mango": ((255, 214, 110), (250, 166, 52), (214, 92, 34)),
    "Zanahoria": ((255, 168, 92), (240, 112, 42), (176, 66, 22)),
    "Naranja": ((255, 190, 96), (247, 133, 32), (196, 88, 16)),
    "Pepino": ((128, 196, 116), (70, 152, 78), (34, 96, 48)),
    "Pitaya": ((244, 114, 182), (219, 39, 119), (150, 16, 82)),
    "Tomate": ((255, 122, 96), (228, 48, 42), (156, 22, 28)),
    "Manzana": ((255, 128, 118), (216, 32, 52), (142, 14, 36)),
    "Elote": ((255, 226, 128), (248, 196, 64), (206, 150, 32)),
    "Limón": ((255, 244, 150), (244, 214, 62), (196, 164, 28)),
    "Calabaza": ((255, 172, 92), (236, 116, 36), (172, 70, 20)),
}
DEFAULT_PALETTE = ((240, 240, 240), (200, 210, 220), (140, 155, 170))


def _leaf(draw, x, y, length, angle, color=(52, 140, 62), width_scale=0.34):
    """Hoja con vena central, apuntando según el ángulo (grados, 0 = arriba)."""
    rad = math.radians(angle)
    tip = (x + math.sin(rad) * length, y - math.cos(rad) * length)
    side = length * width_scale
    perp = (math.cos(rad), math.sin(rad))
    mid = ((x + tip[0]) / 2, (y + tip[1]) / 2)
    left = (mid[0] - perp[0] * side, mid[1] - perp[1] * side)
    right = (mid[0] + perp[0] * side, mid[1] + perp[1] * side)
    pts = _bezier((x, y), left, left, tip, 24) + _bezier(tip, right, right, (x, y), 24)
    draw.polygon(pts, fill=color + (255,))
    draw.line((x, y, tip[0], tip[1]), fill=_shade(color, 0.62) + (255,), width=3 * SS)


def _texture(layer, name, mask, rng):
    """Textura de piel recortada a la silueta."""
    tex = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(tex)
    u = SS
    light, base, dark = PALETTES.get(name, DEFAULT_PALETTE)

    def inside(x, y):
        return 0 <= x < S and 0 <= y < S and mask.getpixel((int(x), int(y))) > 128

    if name == "Fresa":
        for row in range(-4, 6):
            for col in range(-4, 5):
                x = CX + col * 26*u + (13*u if row % 2 else 0) + rng.randint(-3, 3)*u
                y = CY + row * 24*u + rng.randint(-3, 3)*u
                if inside(x, y) and abs(x - CX) + abs(y - (CY - 6*u)) > 58*u:
                    d.ellipse((x - 4*u, y - 6*u, x + 4*u, y + 7*u), fill=(255, 226, 170, 235))
                    d.ellipse((x - 2*u, y - 3*u, x + 2*u, y + 4*u), fill=(255, 244, 205, 255))
    elif name == "Aguacate":
        for _ in range(900):
            x, y = rng.uniform(CX - 105*u, CX + 105*u), rng.uniform(CY - 122*u, CY + 125*u)
            in_flesh = ((x - CX) / (86*u))**2 + ((y - (CY - 6*u)) / (112*u))**2 < 1
            if inside(x, y) and not in_flesh:
                r = rng.uniform(2, 5) * u
                tone = _shade(base, rng.uniform(0.72, 1.28))
                d.ellipse((x - r, y - r, x + r, y + r), fill=tone + (110,))
        # Pulpa interior y hueso: es medio aguacate, como en la vida real.
        flesh = Image.new("L", (S, S), 0)
        fd = ImageDraw.Draw(flesh)
        fd.ellipse((CX - 58*u, CY - 102*u, CX + 58*u, CY - 2*u), fill=255)
        fd.ellipse((CX - 86*u, CY - 32*u, CX + 86*u, CY + 106*u), fill=255)
        flesh_img = _gradient(S, (236, 246, 178), (168, 204, 110)).convert("RGBA")
        layer.paste(flesh_img, (0, 0), flesh)
        pit = _gradient(S, (168, 106, 62), (96, 54, 30)).convert("RGBA")
        pit_mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(pit_mask).ellipse((CX - 38*u, CY + 46*u, CX + 38*u, CY + 118*u), fill=255)
        layer.paste(pit, (0, 0), pit_mask)
        d.ellipse((CX - 24*u, CY + 58*u, CX - 4*u, CY + 78*u), fill=(255, 235, 210, 120))
    elif name == "Mango":
        for _ in range(500):
            x, y = rng.uniform(CX - 95*u, CX + 100*u), rng.uniform(CY - 118*u, CY + 120*u)
            if inside(x, y):
                r = rng.uniform(1.5, 3.5) * u
                d.ellipse((x - r, y - r, x + r, y + r), fill=_shade(base, rng.uniform(0.85, 1.15)) + (90,))
        blush = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(blush).ellipse((CX + 5*u, CY - 120*u, CX + 125*u, CY + 10*u), fill=(232, 84, 72, 120))
        tex.alpha_composite(blush.filter(ImageFilter.GaussianBlur(18 * u)))
    elif name == "Zanahoria":
        for i, y in enumerate(range(CY - 78*u, CY + 105*u, 26*u)):
            width = 84*u - abs(y - (CY - 60*u)) * 0.34
            d.arc((CX - width, y - 12*u, CX + width, y + 16*u), 15, 165,
                  fill=_shade(dark, 1.05) + (150,), width=4*u)
            d.arc((CX - width, y - 9*u, CX + width, y + 19*u), 15, 165,
                  fill=_shade(light, 1.0) + (90,), width=2*u)
    elif name in ("Naranja", "Limón"):
        for _ in range(1400):
            x, y = rng.uniform(CX - 110*u, CX + 110*u), rng.uniform(CY - 125*u, CY + 125*u)
            if inside(x, y):
                r = rng.uniform(1.2, 2.6) * u
                tone = _shade(dark, rng.uniform(0.9, 1.15)) if rng.random() < 0.6 else _shade(light, 1.02)
                d.ellipse((x - r, y - r, x + r, y + r), fill=tone + (72,))
    elif name == "Pepino":
        for dx in (-46, -23, 0, 23, 46):
            d.line((CX + dx*u, CY - 118*u, CX + dx*u, CY + 118*u),
                   fill=(196, 232, 172, 120), width=7*u)
        for _ in range(260):
            x, y = rng.uniform(CX - 66*u, CX + 66*u), rng.uniform(CY - 124*u, CY + 124*u)
            if inside(x, y):
                r = rng.uniform(1.5, 3) * u
                d.ellipse((x - r, y - r, x + r, y + r), fill=(220, 246, 205, 130))
    elif name == "Pitaya":
        for angle in range(0, 360, 24):
            rad = math.radians(angle)
            for dist in (62, 88):
                x = CX + math.sin(rad) * dist * u * 0.92
                y = CY - math.cos(rad) * dist * u * 1.12
                if inside(x, y):
                    _leaf(d, x, y, 22*u, angle, color=(116, 196, 104))
    elif name == "Tomate":
        for dx in (-58, 58):
            d.arc((CX + (dx-70)*u, CY - 98*u, CX + (dx+70)*u, CY + 110*u),
                  270 if dx < 0 else 90, 90 if dx < 0 else 270,
                  fill=_shade(dark, 1.0) + (52,), width=4*u)
    elif name == "Manzana":
        for _ in range(420):
            x, y = rng.uniform(CX - 106*u, CX + 106*u), rng.uniform(CY - 88*u, CY + 118*u)
            if inside(x, y):
                r = rng.uniform(1.2, 2.4) * u
                d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 214, 190, 58))
    elif name == "Elote":
        for row in range(11):
            for col in range(7):
                x = CX + (col - 3) * 19*u + (5*u if row % 2 else -5*u)
                y = CY - 112*u + row * 21*u
                if inside(x, y):
                    tone = _mix((255, 232, 140), (240, 178, 44), rng.random())
                    d.rounded_rectangle((x - 9*u, y - 10*u, x + 9*u, y + 10*u), radius=7*u,
                                        fill=tone + (255,), outline=_shade(dark, 0.92) + (160,), width=2*u)
                    d.ellipse((x - 5*u, y - 7*u, x + 1*u, y - 1*u), fill=(255, 250, 220, 150))
    elif name == "Calabaza":
        for dx in (-78, -42, 42, 78):
            d.arc((CX + (dx-80)*u, CY - 104*u, CX + (dx+80)*u, CY + 114*u),
                  90, 270, fill=_shade(dark, 0.95) + (130,), width=6*u)
            d.arc((CX + (dx-74)*u, CY - 104*u, CX + (dx+74)*u, CY + 114*u),
                  90, 270, fill=_shade(light, 1.0) + (80,), width=3*u)
    # Recortar la textura a la silueta y pegarla.
    alpha = tex.split()[3].point(lambda v: v)
    tex.putalpha(Image.composite(alpha, Image.new("L", (S, S), 0), mask))
    layer.alpha_composite(tex)


def _top(layer, name):
    """Hojas, tallo, cáliz u hojas de elote según la especie."""
    d = ImageDraw.Draw(layer)
    u = SS
    if name == "Fresa":
        for angle in (-62, -32, 0, 32, 62):
            _leaf(d, CX, CY - 98*u, 52*u, angle, color=(46, 138, 60))
        d.line((CX, CY - 100*u, CX + 8*u, CY - 138*u), fill=(58, 122, 52, 255), width=7*u)
    elif name == "Zanahoria":
        for angle, length in ((-42, 66), (-24, 84), (-6, 94), (14, 88), (34, 74), (50, 56)):
            rad = math.radians(angle)
            tip = (CX + math.sin(rad) * length * u, CY - 100*u - math.cos(rad) * length * u)
            base_l = (CX - 9*u, CY - 98*u)
            base_r = (CX + 9*u, CY - 98*u)
            d.polygon([base_l, tip, base_r], fill=(58, 156, 70, 255))
            d.line((CX, CY - 100*u, tip[0], tip[1]), fill=(38, 116, 50, 255), width=3*u)
    elif name == "Tomate":
        for angle in range(0, 360, 60):
            _leaf(d, CX, CY - 96*u, 44*u, angle + 180, color=(52, 142, 64))
        d.line((CX, CY - 98*u, CX + 6*u, CY - 130*u), fill=(58, 122, 52, 255), width=8*u)
    elif name == "Manzana":
        d.line((CX, CY - 82*u, CX + 12*u, CY - 132*u), fill=(104, 66, 38, 255), width=9*u)
        _leaf(d, CX + 10*u, CY - 118*u, 58*u, 58, color=(62, 158, 74))
    elif name in ("Naranja", "Limón", "Mango", "Aguacate"):
        top_y = {"Naranja": -104, "Limón": -126, "Mango": -112, "Aguacate": -112}[name]
        d.line((CX, CY + top_y*u, CX + 8*u, CY + (top_y - 26)*u), fill=(96, 70, 40, 255), width=8*u)
        _leaf(d, CX + 8*u, CY + (top_y - 20)*u, 56*u, 52, color=(58, 150, 70))
        _leaf(d, CX + 4*u, CY + (top_y - 14)*u, 44*u, -46, color=(70, 164, 80))
    elif name == "Calabaza":
        pts = _bezier((CX - 12*u, CY - 96*u), (CX - 16*u, CY - 132*u), (CX + 26*u, CY - 142*u), (CX + 34*u, CY - 118*u))
        d.line(pts, fill=(88, 116, 54, 255), width=17*u)
        d.line(pts, fill=(116, 146, 72, 255), width=8*u)
    elif name == "Elote":
        for side in (-1, 1):
            pts = _bezier((CX + side * 50*u, CY + 118*u), (CX + side * 104*u, CY + 52*u),
                          (CX + side * 100*u, CY - 36*u), (CX + side * 66*u, CY - 86*u))
            d.polygon(pts + [(CX + side * 42*u, CY + 118*u)], fill=(86, 168, 82, 255))
            d.line(pts, fill=(58, 128, 60, 255), width=4*u)
            vein = _bezier((CX + side * 48*u, CY + 112*u), (CX + side * 82*u, CY + 40*u),
                           (CX + side * 80*u, CY - 30*u), (CX + side * 62*u, CY - 78*u))
            d.line(vein, fill=(140, 214, 132, 200), width=3*u)
    elif name == "Pitaya":
        for angle in (-30, 0, 30):
            _leaf(d, CX, CY - 112*u, 42*u, angle, color=(74, 168, 84))


def _face(layer, name, mood):
    d = ImageDraw.Draw(layer)
    u = SS
    # Centro del rostro según la forma (el aguacate mira sobre el hueso).
    fy = CY - 36*u if name == "Aguacate" else CY - 8*u
    if name == "Zanahoria":
        fy = CY - 34*u
    eye_dx, eye_r = 40*u, 17*u
    # Mejillas
    for side in (-1, 1):
        cheek = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(cheek).ellipse(
            (CX + side * 66*u - 22*u, fy + 26*u, CX + side * 66*u + 22*u, fy + 52*u),
            fill=(255, 110, 130, 105))
        layer.alpha_composite(cheek.filter(ImageFilter.GaussianBlur(7 * u)))
    d = ImageDraw.Draw(layer)
    for side in (-1, 1):
        ex = CX + side * eye_dx
        # Blanco del ojo, iris, pupila y brillos
        d.ellipse((ex - eye_r, fy - eye_r - 4*u, ex + eye_r, fy + eye_r + 4*u),
                  fill=(255, 255, 255, 255), outline=(40, 34, 38, 255), width=3*u)
        iris = (92, 56, 34) if name not in ("Pepino", "Aguacate") else (44, 96, 52)
        d.ellipse((ex - 10*u, fy - 12*u, ex + 10*u, fy + 12*u), fill=iris + (255,))
        d.ellipse((ex - 5*u, fy - 7*u, ex + 5*u, fy + 7*u), fill=(18, 16, 20, 255))
        d.ellipse((ex - 6*u, fy - 10*u, ex + 1*u, fy - 3*u), fill=(255, 255, 255, 255))
        d.ellipse((ex + 3*u, fy + 4*u, ex + 7*u, fy + 8*u), fill=(255, 255, 255, 220))
        # Párpado superior y pestañas
        d.arc((ex - eye_r, fy - eye_r - 6*u, ex + eye_r, fy + eye_r), 185, 355,
              fill=(40, 34, 38, 255), width=5*u)
        for i, dx in enumerate((-14, -5, 5, 14)):
            d.line((ex + dx*u, fy - eye_r - 2*u, ex + (dx + (i - 1.5) * 3)*u, fy - eye_r - 11*u),
                   fill=(40, 34, 38, 255), width=3*u)
        # Ceja según emoción
        brow_y = fy - eye_r - 20*u
        if mood == "angry":
            d.line((ex - side * 20*u, brow_y + 8*u, ex + side * 18*u, brow_y - 6*u),
                   fill=(44, 36, 34, 255), width=7*u)
        elif mood == "sad":
            d.line((ex - side * 20*u, brow_y - 4*u, ex + side * 18*u, brow_y + 9*u),
                   fill=(44, 36, 34, 255), width=6*u)
        else:
            d.arc((ex - 20*u, brow_y - 8*u, ex + 20*u, brow_y + 14*u), 195, 345,
                  fill=(44, 36, 34, 255), width=6*u)
    # Nariz mínima con sombra
    d.arc((CX - 7*u, fy + 12*u, CX + 9*u, fy + 30*u), 20, 150, fill=(90, 50, 44, 170), width=3*u)
    # Boca según emoción, con dientes y lengua cuando abre
    my = fy + 44*u
    if mood == "angry":
        d.pieslice((CX - 30*u, my - 26*u, CX + 30*u, my + 34*u), 15, 165, fill=(110, 30, 38, 255))
        d.rectangle((CX - 28*u, my - 2*u, CX + 28*u, my + 9*u), fill=(255, 255, 255, 255))
        for dx in (-14, 0, 14):
            d.line((CX + dx*u, my - 2*u, CX + dx*u, my + 9*u), fill=(190, 190, 190, 255), width=2*u)
    elif mood == "sad":
        d.arc((CX - 30*u, my + 6*u, CX + 30*u, my + 58*u), 205, 335, fill=(80, 36, 40, 255), width=7*u)
        d.ellipse((CX - 8*u, my + 34*u, CX + 8*u, my + 44*u), fill=(255, 150, 160, 160))
    else:
        d.pieslice((CX - 30*u, my - 28*u, CX + 30*u, my + 38*u), 8, 172, fill=(122, 34, 44, 255))
        d.rounded_rectangle((CX - 26*u, my - 3*u, CX + 26*u, my + 8*u), radius=5*u, fill=(255, 255, 255, 255))
        d.ellipse((CX - 18*u, my + 16*u, CX + 18*u, my + 34*u), fill=(244, 114, 138, 255))


def _limbs(layer, name, mood, base):
    """Brazos con manos y pies con zapatos, detrás y delante del cuerpo."""
    d = ImageDraw.Draw(layer)
    u = SS
    skin = _shade(base, 0.82)
    for side in (-1, 1):
        shoulder = (CX + side * 88*u, CY + 34*u)
        if mood == "angry":
            hand = (CX + side * 138*u, CY - 44*u)
        elif mood == "sad":
            hand = (CX + side * 126*u, CY + 96*u)
        else:
            hand = (CX + side * 136*u, CY + 6*u)
        elbow = ((shoulder[0] + hand[0]) / 2 + side * 8*u, (shoulder[1] + hand[1]) / 2 + 16*u)
        d.line([shoulder, elbow, hand], fill=skin + (255,), width=20*u, joint="curve")
        d.ellipse((hand[0] - 15*u, hand[1] - 15*u, hand[0] + 15*u, hand[1] + 15*u),
                  fill=_shade(base, 0.95) + (255,), outline=_shade(base, 0.6) + (255,), width=3*u)
        for i in range(3):
            fx = hand[0] + side * (8 + i * 5) * u
            d.line((hand[0], hand[1] - 8*u, fx, hand[1] - 22*u), fill=skin + (255,), width=6*u)
        # Pie con zapato
        foot_y = CY + 138*u
        d.ellipse((CX + side * 46*u - 34*u, foot_y - 12*u, CX + side * 46*u + 38*u, foot_y + 16*u),
                  fill=(44, 40, 58, 255))
        d.ellipse((CX + side * 46*u - 34*u, foot_y + 6*u, CX + side * 46*u + 38*u, foot_y + 17*u),
                  fill=(245, 245, 245, 255))


@lru_cache(maxsize=64)
def character_sprite(name, mood="happy"):
    """Sprite RGBA del personaje, listo para pegar en la escena."""
    rng = random.Random(f"frutitoons-{name}")
    light, base, dark = PALETTES.get(name, DEFAULT_PALETTE)
    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    # Sombra en el suelo
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).ellipse((CX - 105*SS, CY + 128*SS, CX + 105*SS, CY + 158*SS),
                                   fill=(0, 0, 0, 110))
    layer.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(9 * SS)))
    _limbs(layer, name, mood, base)
    mask = _body_mask(name)
    # Contorno suave: silueta expandida y desenfocada detrás del cuerpo.
    outline = Image.new("RGBA", (S, S), _shade(dark, 0.55) + (255,))
    outline.putalpha(mask.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(2 * SS)))
    layer.alpha_composite(outline)
    body = _gradient(S, light, dark).convert("RGBA")
    body.putalpha(mask)
    layer.alpha_composite(body)
    _texture(layer, name, mask, rng)
    # Luz principal y brillo especular, recortados a la silueta.
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((CX - 88*SS, CY - 118*SS, CX - 8*SS, CY - 18*SS), fill=(255, 255, 255, 96))
    gd.ellipse((CX - 66*SS, CY - 104*SS, CX - 30*SS, CY - 62*SS), fill=(255, 255, 255, 150))
    glow = glow.filter(ImageFilter.GaussianBlur(13 * SS))
    glow.putalpha(Image.composite(glow.split()[3], Image.new("L", (S, S), 0), mask))
    layer.alpha_composite(glow)
    # Sombra de borde inferior para dar volumen.
    rim = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(rim).ellipse((CX - 120*SS, CY + 52*SS, CX + 120*SS, CY + 150*SS),
                                fill=(0, 0, 0, 74))
    rim = rim.filter(ImageFilter.GaussianBlur(16 * SS))
    rim.putalpha(Image.composite(rim.split()[3], Image.new("L", (S, S), 0), mask))
    layer.alpha_composite(rim)
    _top(layer, name)
    _face(layer, name, mood)
    framed = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    inner = layer.resize((int(S * 0.84), int(S * 0.84)), Image.LANCZOS)
    framed.paste(inner, ((S - inner.width) // 2, int(S * 0.10)), inner)
    return framed.resize((SIZE, SIZE), Image.LANCZOS)


def draw_character(img, cx, cy, name, mood="happy", scale=1.0):
    """Pega el personaje centrado en (cx, cy) sobre la imagen de la escena."""
    sprite = character_sprite(name, mood)
    if scale != 1.0:
        size = int(SIZE * scale)
        sprite = sprite.resize((size, size), Image.LANCZOS)
    img.paste(sprite, (int(cx - sprite.width / 2), int(cy - sprite.height / 2)), sprite)
    return img
