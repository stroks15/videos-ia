#!/usr/bin/env python3
"""Motor viral gratuito de FrutiToons.

Patrones adaptados (sin copiar código) de CapCut, OpusClip, Descript,
Captions, VEED, inVideo y del flujo seguro de Kaloclip:
gancho en 3 s, guion por escenas VISUAL/AUDIO/CÁMARA, subtítulos por
palabra, revisión previa a publicar, vista previa de costo e idempotencia.
Todo es determinista y offline: no gasta créditos ni llama APIs de pago.
"""
import re
import unicodedata

CURIOSITY = ("secreto", "nadie", "error", "verdad", "nunca", "antes de",
             "descubrí", "oculto", "prohibido", "equivocado")
EMOTION = ("increíble", "impactante", "traición", "miedo", "amor", "odio",
           "vergüenza", "sorpresa", "¡")

TEMPLATES = {
    "gancho-revelacion": ["Gancho imposible de ignorar", "Contexto en una frase",
                          "La pista que nadie vio", "Tensión creciente",
                          "Revelación", "Cierre que conecta con el inicio"],
    "frutinovela": ["Frase de impacto", "Presentación del conflicto", "Acusación",
                    "Prueba inesperada", "Confrontación", "Cliffhanger para la parte 2"],
    "antes-despues": ["Resultado final en pantalla", "Así estaba antes",
                      "El cambio clave", "Prueba en primer plano",
                      "Resultado otra vez", "Llamado a guardar o compartir"],
    "top-3": ["Promesa del top 3", "Número 3", "Número 2",
              "Error que debes evitar", "Número 1", "Pregunta para comentarios"],
    "producto-ugc": ["Problema en primer plano", "Lo probé así",
                     "Demostración real", "Detalle que convence",
                     "Resultado", "Dónde conseguirlo"],
    "tutorial-rapido": ["Esto vas a lograr", "Paso 1", "Paso 2", "Paso 3",
                        "Error frecuente", "Resultado y reto"],
    "historia-loop": ["Frase incompleta", "Cómo empezó todo", "El problema crece",
                      "Decisión difícil", "Giro inesperado", "Frase que cierra el bucle"],
    "dato-ciencia": ["Dato que parece mentira", "La ciencia en una frase",
                     "Ingredientes o materiales", "El truco paso a paso",
                     "Resultado en primer plano", "¿Qué color o versión harías tú?"],
    "historia-stickman": ["Frase que engancha", "El personaje y su problema",
                          "Todo sale mal", "Idea inesperada",
                          "Giro cómico o emotivo", "Final que pide la parte 2"],
    "cuento-animado": ["Había una vez… pero con giro", "El personaje quiere algo",
                       "Aparece el obstáculo", "Intento que falla",
                       "La lección llega", "Final feliz o sorpresa"],
    "objeto-que-habla": ["¡No hagas esto conmigo!", "Soy tu planta u objeto y te explico",
                         "El error que todos cometen", "El truco correcto paso a paso",
                         "Resultado en pocos días", "Guárdalo y sígueme para más secretos"],
    "novela-romantica": ["Propuesta o confesión de impacto", "Ella o él duda",
                         "Aparece el rival o el secreto", "Prueba de amor",
                         "Respuesta inesperada", "¿Aceptará? Parte 2"],
    "reaccion": ["Postura fuerte", "Lo que todos creen", "Lo que en realidad pasa",
                 "Ejemplo concreto", "Mi conclusión", "¿Tú de qué lado estás?"],
    "senorita-ladra": ["Ladrido de impacto mirando a cámara", "La diva juzga la situación", "Ladra la verdad incómoda", "Todos reaccionan", "Segunda verdad más fuerte", "¿A quién le ladro mañana?"],
    "mascota-que-habla": ["La mascota mira a cámara y habla", "Lo que piensa de su humano", "La travesura de hoy", "El humano no entiende nada", "La mascota gana", "Etiqueta a tu mascota"],
    "terror-3am": ["Son las 3 a. m. y algo se mueve", "La regla que no debes romper", "Primer ruido extraño", "La sombra se acerca", "El susto", "¿Te atreves a la parte 2?"],
    "reto-viral": ["El reto en una frase", "Primer intento fallido", "El truco que nadie conoce", "Lo logra por poco", "Reacción final", "Inténtalo y etiquétame"],
    "chisme-de-barrio": ["¿Ya supiste lo de la vecina?", "Lo que pasó en la esquina", "La versión de cada quien", "La prueba: el video del celular", "La verdad completa", "¿Tú a quién le crees?"],
    "glow-up": ["Así amaneció", "El problema en una frase", "El cambio paso a paso", "La reacción de todos", "El resultado final", "¿Quieres el tutorial?"],
}


def score_hook(hook):
    """Puntuación heurística 5-99. Es una guía de orden, no una promesa viral."""
    text = (hook or "").strip()
    lower = text.lower()
    words = [w for w in re.split(r"\s+", text) if w]
    score, strengths, fixes = 35, [], []
    if 4 <= len(words) <= 11:
        score += 15
        strengths.append(f"Se entiende de un vistazo ({len(words)} palabras).")
    else:
        fixes.append("Déjalo entre 4 y 11 palabras para leerlo en menos de 3 segundos.")
    if "?" in text or lower.startswith(("por qué", "qué")):
        score += 12
        strengths.append("Abre una pregunta que pide respuesta.")
    if re.search(r"\d", text):
        score += 10
        strengths.append("El número hace la promesa concreta.")
    if any(word in lower for word in CURIOSITY):
        score += 14
        strengths.append("Tiene curiosidad o tensión desde la primera frase.")
    else:
        fixes.append("Añade tensión: un secreto, un error o una verdad que nadie cuenta.")
    if any(word in lower for word in EMOTION):
        score += 8
        strengths.append("Tiene carga emocional inmediata.")
    if "tú" in lower or " tu " in f" {lower} " or " te " in f" {lower} ":
        score += 6
        strengths.append("Habla directo a quien mira.")
    else:
        fixes.append("Habla en segunda persona: «tú», «te» o «tu».")
    if len(words) > 14:
        score -= 12
    return {"score": max(5, min(99, score)), "strengths": strengths, "fixes": fixes}


def generate_hooks(topic):
    clean = (topic or "esta historia").strip().rstrip(".!?") or "esta historia"
    # Gancho corto: con temas largos se usa una forma breve para leerlo en 3 s.
    words = clean.split()
    if len(words) > 5:
        clean = " ".join(words[:5])
    lower = clean[0].lower() + clean[1:]
    hooks = [
        f"Te ocultaron el secreto de {lower}",
        f"No te contaron la verdad de {lower}",
        f"Nadie te contó la verdad sobre {lower}",
        f"¿Y si {lower} no era lo que creías?",
        f"El error que arruina {lower} en 3 segundos",
        f"Descubrí el secreto detrás de {lower}",
        f"Antes de ver {lower}, mira esto",
        f"3 cosas de {lower} que nadie nota",
        f"Esto cambió todo en {lower}… y no fue casualidad",
        f"La parte de {lower} que todos pasan por alto",
    ]
    return sorted(dict.fromkeys(hooks), key=lambda h: score_hook(h)["score"], reverse=True)


def build_scenes(topic, template_id="frutinovela", hook=None, total_seconds=60):
    beats = TEMPLATES.get(template_id, TEMPLATES["frutinovela"])
    hook = hook or generate_hooks(topic)[0]
    per_scene = max(3, total_seconds // len(beats))
    durations = [min(4, per_scene)] + [per_scene] * (len(beats) - 1)
    remainder = total_seconds - sum(durations)
    order = list(range(len(beats) - 1, 0, -1))
    cursor = 0
    while remainder > 0:
        durations[order[cursor % len(order)]] += 1
        remainder -= 1
        cursor += 1
    scenes, start = [], 0
    for index, beat in enumerate(beats):
        if index == 0:
            audio = hook
        elif index == len(beats) - 1:
            audio = {
                "frutinovela": "Y la firma era de alguien que sigue aquí… Parte 2 mañana.",
                "historia-loop": f"Y por eso nadie te contó la verdad sobre {topic}.",
                "reaccion": "Ahora dime tú: ¿de qué lado estás?",
                "producto-ugc": "Guárdalo y pruébalo hoy; el enlace está en mi perfil.",
            }.get(template_id, "Guarda este video y dime qué parte te sorprendió más.")
        else:
            audio = f"{beat}. Nadie esperaba lo que pasó después, y eso cambió todo."
        seconds = durations[index]
        scenes.append({
            "visual": beat, "audio": audio,
            "camera": ("Primer plano, movimiento rápido hacia el sujeto" if index % 3 == 0
                       else "Plano medio, corte seco al ritmo de la frase" if index % 3 == 1
                       else "Detalle en pantalla, zoom suave de 1.0 a 1.08"),
            "caption": audio, "start_seconds": start, "duration_seconds": seconds,
        })
        start += seconds
    return scenes


def reading_warnings(scenes):
    warnings = []
    for index, scene in enumerate(scenes, 1):
        words = len([w for w in re.split(r"\s+", scene["audio"]) if w])
        per_second = words / max(1, scene["duration_seconds"])
        if per_second > 3.4:
            warnings.append(f"Escena {index}: muy rápido ({words} palabras en "
                            f"{scene['duration_seconds']}s). Recorta o dale más tiempo.")
        elif per_second < 0.8 and words > 3:
            warnings.append(f"Escena {index}: muy lento, puede perder ritmo.")
    return warnings


def caption_chunks(text, max_words=5):
    """Trocea un subtítulo en grupos cortos, como los captions por palabra."""
    words = [w for w in re.split(r"\s+", (text or "").strip()) if w]
    return [" ".join(words[i:i + max_words]) for i in range(0, len(words), max_words)]


def _ass_time(seconds):
    centis = round(seconds * 100)
    hours, centis = divmod(centis, 360_000)
    minutes, centis = divmod(centis, 6_000)
    whole, centis = divmod(centis, 100)
    return f"{hours}:{minutes:02d}:{whole:02d}.{centis:02d}"


def build_ass(scenes, style="impacto"):
    """Subtítulos ASS con karaoke por palabra (\\kf), zona segura inferior.

    MarginV=340 sobre 1080x1920 deja libre la descripción y los botones de
    TikTok/Reels/Shorts. La palabra activa se pinta en amarillo.
    """
    # En ASS con \kf, PrimaryColour es el color ya cantado y SecondaryColour
    # el que aún no suena: base siempre clara y acento brillante al cantar.
    styles = {
        "impacto": ("&H0000D7FF", "&H00FFFFFF"),
        "karaoke": ("&H00BDF083", "&H00FFFFFF"),
        "neon": ("&H00F9E867", "&H00FED0F5"),
        "minimal": ("&H0091ABFF", "&H00FFFFFF"),
        "comic": ("&H00631EE9", "&H00FFFFFF"),
    }
    primary, secondary = styles.get(style, styles["impacto"])
    lines = [
        "[Script Info]", "ScriptType: v4.00+", "PlayResX: 1080", "PlayResY: 1920",
        "WrapStyle: 2", "",
        "[V4+ Styles]",
        "Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, "
        "BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, "
        "BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding",
        f"Style: Viral,DejaVu Sans,64,{primary},{secondary},&H00000000,&H96000000,"
        "-1,0,0,0,100,100,0,0,1,5,2,2,70,180,340,1",
        "", "[Events]",
        "Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text",
    ]
    for scene in scenes:
        chunks = caption_chunks(scene["caption"])
        if not chunks:
            continue
        chunk_seconds = scene["duration_seconds"] / len(chunks)
        for offset, chunk in enumerate(chunks):
            words = chunk.split()
            per_word_cs = max(8, round(chunk_seconds * 100 / max(1, len(words))))
            karaoke = "".join(rf"{{\kf{per_word_cs}}}{word} " for word in words).strip()
            start = scene["start_seconds"] + offset * chunk_seconds
            lines.append(
                f"Dialogue: 0,{_ass_time(start)},{_ass_time(start + chunk_seconds)},"
                f"Viral,,0,0,0,,{karaoke}")
    return "\n".join(lines) + "\n"


def _hashtag(word):
    plain = unicodedata.normalize("NFKD", word.lower())
    plain = "".join(c for c in plain if not unicodedata.combining(c))
    return "#" + re.sub(r"[^a-z0-9]", "", plain)


def publish_pack(topic, hook):
    clean = (topic or "mi nuevo video").strip() or "mi nuevo video"
    words = [w for w in re.split(r"\s+", clean.lower()) if len(w) > 3]
    tags = list(dict.fromkeys([_hashtag(w) for w in words[:4]] +
                              ["#parati", "#viral", "#frutitoons", "#historia"]))[:8]
    return {
        "titulo": (hook or clean)[:90],
        "portada": " ".join(clean.split()[:4]).upper(),
        "descripcion": (f"{hook}\n\nMíralo hasta el final y dime qué habrías hecho tú.\n\n"
                        + " ".join(tags)),
        "primer_comentario": "¿Quieres la parte 2 o prefieres que revele todo hoy? 👇",
        "comentario_fijado": "La pista más importante está en el segundo 3. ¿La viste? 👀",
        "hora_sugerida": "Prueba 19:00-21:00 y compara retención, no solo vistas.",
        "aviso_ia": "Activa la etiqueta de contenido generado por IA si la plataforma la pide.",
    }


def prepublish_check(scenes, hook):
    """Prechequeo tipo Kaloclip: nada se publica sin revisar estos puntos."""
    total = sum(s["duration_seconds"] for s in scenes)
    last = scenes[-1]["audio"].lower() if scenes else ""
    checks = {
        "gancho_en_3_segundos": score_hook(hook)["score"] >= 65,
        "duracion_15_a_90": 15 <= total <= 90,
        "ritmo_legible": not reading_warnings(scenes),
        "cierre_con_accion": any(k in last for k in
                                 ("?", "guarda", "parte 2", "comenta", "dime")),
        "subtitulos_en_zona_segura": True,
    }
    return {"listo": all(checks.values()), "checks": checks,
            "avisos": reading_warnings(scenes), "duracion_segundos": total}


def viral_project(topic, template_id="frutinovela", total_seconds=60, caption_style="impacto"):
    hooks = generate_hooks(topic)
    hook = hooks[0]
    scenes = build_scenes(topic, template_id, hook, total_seconds)
    return {
        "schema": "lizh4ck.viral.project.v1",
        "topic": topic, "template_id": template_id,
        "hook": hook, "hook_score": score_hook(hook),
        "hooks_alternativos": hooks[1:5],
        "caption_style": caption_style,
        "aspect_ratio": "9:16", "resolution": "1080x1920",
        "duration_seconds": sum(s["duration_seconds"] for s in scenes),
        "scenes": scenes,
        "publish_pack": publish_pack(topic, hook),
        "prepublish": prepublish_check(scenes, hook),
        "cost_preview": {"local_render_credits": 0,
                         "paid_provider_requires_confirmation": True},
        "idempotency_hint": ("Reutiliza la misma clave si un envío a un proveedor de "
                             "pago no confirma su resultado; no reenvíes a ciegas."),
    }


_IDEA_RULES = [
    ("senorita-ladra", ("señorita ladra", "ladra", "perrita diva", "poodle")),
    ("mascota-que-habla", ("mascota", "perro", "gato")),
    ("terror-3am", ("terror", "miedo", "fantasma", "susto")),
    ("reto-viral", ("reto viral", "un reto", "desafío", "desafio", "challenge")),
    ("chisme-de-barrio", ("chisme", "vecina", "barrio", "esquina")),
    ("glow-up", ("glow up", "maquillaje", "transformación", "transformacion")),
    ("objeto-que-habla", ("planta", "jardín", "jardin", "cocina", "arroz", "hogar",
                          "limpiar", "orquídea", "orquidea", "menta", "raíces", "raices")),
    ("dato-ciencia", ("ciencia", "dato", "truco", "cáscara", "cascara", "huevo",
                      "experimento", "reciclar", "cómo se hace", "como se hace")),
    ("historia-stickman", ("stickman", "palitos", "dibujo simple")),
    ("cuento-animado", ("cuento", "había una vez", "habia una vez", "moraleja",
                        "niños", "ninos")),
    ("novela-romantica", ("amor", "novia", "novio", "casarte", "boda", "celos",
                          "romance", "propuesta")),
    ("frutinovela", ("fresa", "aguacate", "fruta", "herencia", "traición",
                     "traicion", "mansión", "mansion", "secreto de familia")),
    ("top-3", ("top", "lista", "consejos", "errores")),
    ("producto-ugc", ("producto", "vender", "tienda", "precio", "comprar")),
    ("tutorial-rapido", ("tutorial", "paso a paso", "aprender", "cómo hacer",
                         "como hacer")),
    ("antes-despues", ("antes", "después", "despues", "transformación",
                       "transformacion", "resultado")),
]


def suggest_template(idea):
    """Elige el formato viral según el tema o idea que escribió el usuario."""
    text = (idea or "").lower()
    for template_id, words in _IDEA_RULES:
        if any(word in text for word in words):
            return template_id
    return "gancho-revelacion"


def crear_desde_idea(idea, seconds=45):
    """Tema o idea -> proyecto viral completo: formato, gancho y escenas."""
    template_id = suggest_template(idea)
    proyecto = viral_project(idea, template_id, seconds)
    proyecto["idea"] = idea
    proyecto["formato_sugerido"] = template_id
    proyecto["vestimenta_sugerida"] = sugerir_vestimenta(idea)
    return proyecto


VESTIMENTAS = [
    ("Gala", "mansión, herencia, premios y drama elegante"),
    ("Casual actual", "calle, casa, escuela y vida diaria"),
    ("Fiesta", "cumpleaños, antro, celebración y baile"),
    ("Playa", "vacaciones, mar, alberca y verano"),
    ("Oficina", "trabajo, negocios, juicio y abogados"),
    ("Deporte", "ejercicio, fútbol, reto y competencia"),
    ("Chef", "cocina, recetas, restaurante y trucos de comida"),
    ("Detective", "misterio, crimen, pistas e investigación"),
    ("Boda", "propuesta, matrimonio, romance y altar"),
    ("Invierno", "frío, nieve, Navidad y Año Nuevo"),
    ("Científico", "experimentos, datos curiosos y trucos caseros"),
    ("Héroe", "aventura, rescate, cuento y fantasía"),
    ("Barrio", "calle, barrio, chaka, malandro y pleito de esquina"),
    ("Patrón", "narco de novela, rancho, sicario y poder"),
    ("Infantil", "niños, pijama, escuela y cuentos dulces"),
    ("Bloque", "modo bloque tipo Roblox: avatar cuadrado y mundo de cubos"),
    ("Princesa", "reino, castillo, cuento de hadas y corona"),
    ("Pirata", "mar, tesoro, barco y aventura"),
    ("Vaquero", "rancho, oeste, caballo y pueblo"),
    ("Astronauta", "espacio, luna, cohete y planetas"),
    ("Doctor", "hospital, clínica, enfermo y urgencias"),
    ("Policía", "patrulla, arresto, persecución y ley"),
    ("Músico", "concierto, banda, reguetón y escenario"),
]

_VESTIMENTA_RULES = [
    (("boda", "casar", "matrimonio", "propuesta", "altar", "novia", "novio"), "Boda"),
    (("playa", "mar", "alberca", "vacaciones", "verano", "arena"), "Playa"),
    (("oficina", "trabajo", "juicio", "abogado", "negocio", "empresa", "jefe"), "Oficina"),
    (("fútbol", "futbol", "deporte", "ejercicio", "gym", "correr", "partido", "reto"), "Deporte"),
    (("cocina", "receta", "restaurante", "chef", "comida", "arroz", "sartén", "sarten"), "Chef"),
    (("misterio", "crimen", "detective", "pista", "robo", "asesino", "investiga"), "Detective"),
    (("navidad", "nieve", "frío", "frio", "invierno", "año nuevo"), "Invierno"),
    (("ciencia", "experimento", "dato", "truco", "cáscara", "cascara", "laboratorio"), "Científico"),
    (("fiesta", "cumpleaños", "baile", "antro", "celebración", "celebracion"), "Fiesta"),
    (("niño", "niña", "infantil", "pijama", "bebé", "bebe", "escuela"), "Infantil"),
    (("héroe", "heroe", "rescate", "aventura", "cuento", "magia", "dragón", "dragon"), "Héroe"),
    (("roblox", "bloque", "avatar", "noob", "cubos", "videojuego"), "Bloque"),
    (("narco", "sicario", "patrón", "patron", "cártel", "cartel", "mafia"), "Patrón"),
    (("barrio", "chaka", "malandro", "esquina", "callejero", "pleito"), "Barrio"),
    (("princesa", "reino", "castillo", "corona", "hada"), "Princesa"),
    (("pirata", "tesoro", "barco", "capitán", "capitan"), "Pirata"),
    (("vaquero", "rancho", "caballo", "oeste", "pueblo"), "Vaquero"),
    (("espacio", "luna", "cohete", "planeta", "astronauta", "estrella"), "Astronauta"),
    (("hospital", "doctor", "clínica", "clinica", "enfermo", "urgencias"), "Doctor"),
    (("policía", "policia", "patrulla", "arresto", "persecución", "persecucion"), "Policía"),
    (("concierto", "banda", "reguetón", "regueton", "cantante", "escenario"), "Músico"),
    (("mansión", "mansion", "herencia", "gala", "premio", "millonaria"), "Gala"),
]


def sugerir_vestimenta(tema: str) -> str:
    """Vestimenta recomendada según el tema del video."""
    texto = (tema or "").lower()
    for palabras, vestimenta in _VESTIMENTA_RULES:
        if any(palabra in texto for palabra in palabras):
            return vestimenta
    return "Casual actual"


_ESCENARIOS_IA = [
    "Escenario principal con luz cálida y fondo reconocible",
    "Acercamiento al personaje con el objeto clave en mano",
    "Cambio de ángulo: el conflicto se ve en primer plano",
    "Escenario de tensión con sombras y silencio breve",
    "Revelación con luz brillante y reacción exagerada",
    "Cierre mirando a cámara, escenario limpio para el texto final",
]
_EMOCIONES_IA = ["sorpresa", "duda", "enojo contenido", "miedo", "alivio", "determinación"]
_CAMARAS_IA = [
    "Zoom rápido de entrada", "Primer plano con leve temblor",
    "Paneo siguiendo la acción", "Plano medio, pausa dramática",
    "Zoom lento hacia el rostro", "Plano fijo mirando a cámara",
]


def mejorar_guion(escenas):
    """IA local gratuita: escenario, emoción y cámara por escena.

    Determinista y sin créditos. Para un modelo de lenguaje real está
    `guion_con_ollama()` en frutinovela_motor (opcional, red local).
    """
    mejoradas = []
    for indice, escena in enumerate(escenas):
        i = indice % len(_ESCENARIOS_IA)
        copia = dict(escena)
        copia["escenario"] = _ESCENARIOS_IA[i]
        copia["emocion"] = _EMOCIONES_IA[i]
        copia["camara"] = _CAMARAS_IA[i]
        mejoradas.append(copia)
    return mejoradas
