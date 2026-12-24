#!/usr/bin/env python3
"""Genera un MP4 vertical real con un elenco v2.3 y un diálogo dado.

Uso:
  python producer/elencos_v23.py --elenco fruti-kpop \
      --dialogo "Fresa K-pop: ¡A bailar!|Uva K-pop: ¡Vamos!" --salida output/video.mp4
  python producer/elencos_v23.py --elenco fruti-kpop --dialogo-json proyecto.json

Render: imagen real del elenco (Ken Burns) + subtítulos por turno + voz
espeak-ng en español (tono distinto por personaje) + FFmpeg 1080x1920.
Sin claves ni créditos; pensado para GitHub Actions o local.
"""
from __future__ import annotations

import argparse
import base64
import json
import subprocess
import sys
import tempfile
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
CATALOGO = RAIZ / "data" / "elencos_v23.json"
ASSETS = RAIZ / "app" / "src" / "main" / "assets"


def cargar_catalogo() -> dict:
    return json.loads(CATALOGO.read_text(encoding="utf-8"))


def buscar_elenco(catalogo: dict, elenco_id: str) -> dict:
    for elenco in catalogo["elencos"]:
        if elenco["id"] == elenco_id:
            return elenco
    ids = ", ".join(e["id"] for e in catalogo["elencos"])
    raise SystemExit(f"Elenco no encontrado: {elenco_id}. Disponibles: {ids}")


def parsear_dialogo(texto: str, elenco: dict) -> list[dict]:
    turnos = []
    personajes = elenco["personajes"]
    for indice, linea in enumerate(p for p in texto.replace("|", "\n").splitlines() if p.strip()):
        linea = linea.strip()
        personaje = None
        if ":" in linea:
            posible, resto = linea.split(":", 1)
            personaje = next((p for p in personajes if p["nombre"].lower() == posible.strip().lower()), None)
            if personaje:
                linea = resto.strip()
        if personaje is None:
            personaje = personajes[indice % len(personajes)]
        if linea:
            turnos.append({"personaje": personaje["nombre"], "voz": personaje.get("voz", "f"), "linea": linea})
    if not turnos:
        raise SystemExit("El diálogo está vacío.")
    return turnos


def imagen_elenco(elenco: dict, destino: Path) -> Path:
    b64 = ASSETS / (elenco["imagen"] + ".b64")
    if not b64.exists():
        raise SystemExit(f"Falta la imagen del elenco: {b64}")
    destino.write_bytes(base64.b64decode(b64.read_text().strip()))
    return destino


def voz_turno(turno: dict, indice: int, carpeta: Path) -> Path:
    salida = carpeta / f"voz-{indice}.wav"
    tono = "70" if turno["voz"] == "m" else "45"
    velocidad = "150" if turno["voz"] == "m" else "165"
    try:
        subprocess.run(
            ["espeak-ng", "-v", "es", "-p", tono, "-s", velocidad, "-w", str(salida), turno["linea"]],
            check=True, capture_output=True,
        )
    except (FileNotFoundError, subprocess.CalledProcessError):
        # Sin espeak-ng el video igual se genera, con tono suave de respaldo.
        segundos = max(2.0, len(turno["linea"].split()) * 0.45)
        frecuencia = "180" if turno["voz"] == "m" else "260"
        subprocess.run(
            ["ffmpeg", "-y", "-f", "lavfi", "-i", f"sine=frequency={frecuencia}:duration={segundos}",
             "-af", "volume=0.08", str(salida)],
            check=True, capture_output=True,
        )
    return salida


def duracion_audio(ruta: Path) -> float:
    salida = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(ruta)],
        check=True, capture_output=True, text=True,
    ).stdout.strip()
    return max(2.0, float(salida) + 0.4)


def escapar_drawtext(texto: str) -> str:
    return texto.replace("\\", "\\\\").replace(":", "\\:").replace("'", "\\'").replace("%", "\\%")


def generar(elenco: dict, turnos: list[dict], salida: Path) -> Path:
    salida.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        carpeta = Path(tmp)
        imagen = imagen_elenco(elenco, carpeta / "elenco.jpg")
        segmentos = []
        for indice, turno in enumerate(turnos):
            voz = voz_turno(turno, indice, carpeta)
            segundos = duracion_audio(voz)
            segmento = carpeta / f"segmento-{indice}.mp4"
            titulo = escapar_drawtext(f"{turno['personaje']} · {elenco['nombre']}")
            subtitulo = escapar_drawtext(turno["linea"])
            filtro = (
                "scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,"
                f"zoompan=z='min(zoom+0.0015,1.12)':d={int(segundos * 30)}:s=1080x1920:fps=30,"
                "drawbox=x=0:y=1500:w=1080:h=330:color=black@0.55:t=fill,"
                f"drawtext=text='{titulo}':fontcolor=#F5C518:fontsize=44:x=60:y=1540,"
                f"drawtext=text='{subtitulo}':fontcolor=white:fontsize=54:x=60:y=1620:line_spacing=12"
            )
            subprocess.run(
                ["ffmpeg", "-y", "-loop", "1", "-i", str(imagen), "-i", str(voz),
                 "-vf", filtro, "-t", f"{segundos:.2f}", "-c:v", "libx264", "-pix_fmt", "yuv420p",
                 "-c:a", "aac", "-shortest", str(segmento)],
                check=True, capture_output=True,
            )
            segmentos.append(segmento)
        lista = carpeta / "lista.txt"
        lista.write_text("\n".join(f"file '{s}'" for s in segmentos), encoding="utf-8")
        subprocess.run(
            ["ffmpeg", "-y", "-f", "concat", "-safe", "0", "-i", str(lista),
             "-c", "copy", str(salida)],
            check=True, capture_output=True,
        )
    if not salida.exists() or salida.stat().st_size < 1024:
        raise SystemExit("No se pudo generar el MP4.")
    return salida


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--elenco", required=True)
    parser.add_argument("--dialogo", default="")
    parser.add_argument("--dialogo-json", default="")
    parser.add_argument("--salida", default="output/video-elenco.mp4")
    args = parser.parse_args()
    elenco = buscar_elenco(cargar_catalogo(), args.elenco)
    if args.dialogo_json:
        proyecto = json.loads(Path(args.dialogo_json).read_text(encoding="utf-8"))
        turnos = proyecto["dialogo"]
    else:
        turnos = parsear_dialogo(args.dialogo, elenco)
    salida = generar(elenco, turnos, Path(args.salida))
    print(f"Video generado: {salida} ({salida.stat().st_size} bytes, {len(turnos)} turnos, elenco {elenco['id']})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
