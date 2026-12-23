#!/usr/bin/env python3
"""Motor modular Fruti Novelas (vertical 9:16).

Adaptación honesta del prompt original: en Muse no existe una API pública
`muse-image-2.0` / `muse-video-2.0` ni una `MODEL_API_KEY`; los modelos son
Muse Image y Muse Video y se invocan con las herramientas de medios del
agente. Este motor prepara casting, prompts de escena encadenados y el
manifiesto del episodio, y une las tomas generadas con FFmpeg.
"""
from __future__ import annotations

import json
import subprocess
from dataclasses import asdict, dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

FISICA_Y_ACTUACION = (
    "locomoción con gravedad y peso real, paso firme con contacto en el piso "
    "sin flotar, balanceo de brazos, ligero rebote orgánico según tamaño y "
    "peso, ropa y hojas reaccionando al viento, sombras dinámicas, "
    "iluminación cinematográfica dramática, microexpresiones fluidas: cejas "
    "fruncidas, ojos llorosos con brillo húmedo, parpadeo natural, labios "
    "sincronizados con el diálogo, manos temblando de coraje"
)
AUDIO = (
    "voces expresivas en español latino con tono dramático de telenovela, "
    "efectos Foley reales (tacones y pasos en el pavimento, suspiros), "
    "música de tensión de fondo"
)


@dataclass
class Personaje:
    nombre: str
    descripcion: str
    keyframe: str = ""  # hoja de diseño generada con Muse Image (@ImageN)

    def prompt_keyframe(self, escenario: str) -> str:
        return (
            "Hoja de diseño de personaje 3D estilo película animada, vertical "
            f"9:16, cuerpo completo: {self.nombre}, {self.descripcion}, "
            f"de pie en {escenario}, {FISICA_Y_ACTUACION}, sin texto."
        )


@dataclass
class Toma:
    accion: str
    dialogo: str
    camara: str
    segundos: int = 10
    archivo: str = ""
    snapshot_id: str = ""  # continuidad: la siguiente toma reanuda de aquí


@dataclass
class Escena:
    titulo: str
    escenario: str
    personajes: list[Personaje]
    tomas: list[Toma] = field(default_factory=list)

    def prompt_toma(self, indice: int) -> str:
        toma = self.tomas[indice]
        refs = ", ".join(
            f"@Image{i + 1} es {p.nombre} (mantener diseño, textura y "
            f"vestuario exactos)"
            for i, p in enumerate(self.personajes)
        )
        continuidad = (
            "Continuación directa de la toma anterior, mismo escenario, "
            "personajes, vestuario e iluminación. "
            if indice > 0
            else ""
        )
        return (
            f"{continuidad}Video vertical 9:16, {toma.segundos} segundos, "
            f"estilo frutinovela 3D cinematográfica. {refs}. Escenario: "
            f"{self.escenario}. Acción: {toma.accion}. {FISICA_Y_ACTUACION}. "
            f"Diálogo en español latino, labios sincronizados: "
            f"«{toma.dialogo}». Cámara: {toma.camara}. Audio: {AUDIO}."
        )


def generar_escena_frutinovela(escena: Escena) -> dict:
    """Devuelve el plan ejecutable: keyframes a generar y prompts de tomas
    encadenadas. La generación la hace el agente con Muse Image/Video;
    cada toma reanuda el snapshot de la anterior para continuidad física."""
    return {
        "titulo": escena.titulo,
        "casting": [
            {"personaje": p.nombre, "prompt_keyframe": p.prompt_keyframe(escena.escenario),
             "keyframe": p.keyframe}
            for p in escena.personajes
        ],
        "tomas": [
            {"indice": i, "prompt": escena.prompt_toma(i), "archivo": t.archivo,
             "snapshot_id": t.snapshot_id, "reanuda_de": escena.tomas[i - 1].snapshot_id if i else ""}
            for i, t in enumerate(escena.tomas)
        ],
    }


def unir_tomas(archivos: list[Path], salida: Path) -> Path:
    lista = salida.with_suffix(".txt")
    lista.write_text("".join(f"file '{a.resolve()}'\n" for a in archivos))
    subprocess.run(
        ["ffmpeg", "-y", "-f", "concat", "-safe", "0", "-i", str(lista),
         "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "19",
         "-c:a", "aac", str(salida)],
        check=True, capture_output=True,
    )
    return salida


PILOTO = Escena(
    titulo="Enfrentamiento al atardecer",
    escenario="banqueta de calle urbana moderna al atardecer, luces cálidas, "
              "cafetería desenfocada al fondo, peatones lejanos",
    personajes=[
        Personaje("Valentina Fresa",
                  "fresa antropomórfica estilizada de textura roja brillante "
                  "con pequeñas semillas reales, hojas verdes como peinado "
                  "elegante, vestido negro sofisticado, expresión de dolor y "
                  "furia contenida"),
        Personaje("Don Mauricio Aguacate",
                  "aguacate alto con piel rugosa oscura, traje elegante gris, "
                  "expresión de culpa y nerviosismo"),
    ],
    tomas=[
        Toma("Valentina camina con paso rápido y decidido hacia Mauricio, se "
             "detiene frente a él y lo señala con dedo tembloroso, ojos llorosos",
             "¡No te atrevas a mentirme en la cara, Mauricio!",
             "plano medio en movimiento, tracking shot que se cierra hacia su rostro"),
        Toma("Contraplano: Mauricio retrocede medio paso, se pasa la mano por "
             "la frente con nerviosismo y respira agitado",
             "¡Valentina, por favor, déjame explicarte lo que viste!",
             "plano medio que se acerca lentamente a su rostro"),
    ],
)

if __name__ == "__main__":
    plan = generar_escena_frutinovela(PILOTO)
    (ROOT / "plan_piloto.json").write_text(
        json.dumps(plan, ensure_ascii=False, indent=2))
    print(json.dumps(plan, ensure_ascii=False, indent=2))


# --- Guion local opcional (idea del video de Gemma/Ollama en Termux) ---
# Si Edgar corre Ollama en su teléfono o PC, el guion puede generarse local
# y gratis; si no está disponible, se usan las plantillas de producer/viral.py.
# Nunca es requisito: sin servidor local, el productor sigue funcionando.

def guion_con_ollama(tema: str, modelo: str = "gemma3", host: str = "http://localhost:11434",
                     timeout: int = 20) -> str | None:
    """Pide un guion corto a un Ollama local. Devuelve None si no responde."""
    import urllib.error
    import urllib.request

    prompt = (
        "Escribe un guion de frutinovela en español latino, 6 escenas cortas, "
        "gancho en la primera línea, una revelación por escena y final en "
        f"suspenso con «Continuará…». Tema: {tema}"
    )
    data = json.dumps({"model": modelo, "prompt": prompt, "stream": False}).encode()
    req = urllib.request.Request(f"{host}/api/generate", data=data,
                                 headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return json.loads(resp.read()).get("response") or None
    except (urllib.error.URLError, TimeoutError, json.JSONDecodeError):
        return None
