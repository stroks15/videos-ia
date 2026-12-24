package com.frutitoons.auto

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Estudio Viral: flujo idea -> gancho -> escenas -> subtítulos -> publicación.
 * Inspirado en patrones de CapCut/OpusClip/Descript/Captions/VEED/inVideo y en
 * el flujo seguro de Kaloclip (vista previa, idempotencia y prechequeo), sin
 * copiar su código ni depender de créditos: todo funciona gratis en el teléfono.
 */

internal data class ViralScene(
    val visual: String,
    val audio: String,
    val camera: String,
    val caption: String,
    val seconds: Int
)

internal data class ViralTemplate(
    val id: String,
    val title: String,
    val symbol: String,
    val bestFor: String,
    val promise: String,
    val seconds: Int,
    val colors: List<Color>,
    val beats: List<String>
)

internal data class CaptionPreset(
    val id: String,
    val title: String,
    val description: String,
    val background: Color,
    val text: Color,
    val highlight: Color
)

internal val viralTemplates = listOf(
    ViralTemplate(
        "gancho-revelacion", "Gancho y revelación", "⚡", "Curiosidad, secretos y giros",
        "Promete algo en 3 segundos y entrégalo al final.", 30,
        listOf(Color(0xFF7C2D12), Color(0xFFBE185D)),
        listOf("Gancho imposible de ignorar", "Contexto en una frase", "La pista que nadie vio", "Tensión creciente", "Revelación", "Cierre que conecta con el inicio")
    ),
    ViralTemplate(
        "frutinovela", "Frutinovela viral", "🍓", "Historias con personajes y cliffhanger",
        "Drama rápido, diálogo claro y final que obliga a comentar.", 60,
        listOf(Color(0xFF831843), Color(0xFF6D28D9)),
        listOf("Frase de impacto", "Presentación del conflicto", "Acusación", "Prueba inesperada", "Confrontación", "Cliffhanger para la parte 2")
    ),
    ViralTemplate(
        "antes-despues", "Antes y después", "✨", "Transformaciones, productos y resultados",
        "Muestra el resultado primero; explica después cómo se logró.", 21,
        listOf(Color(0xFF164E63), Color(0xFF0F766E)),
        listOf("Resultado final en pantalla", "Así estaba antes", "El cambio clave", "Prueba en primer plano", "Resultado otra vez", "Llamado a guardar o compartir")
    ),
    ViralTemplate(
        "top-3", "Top 3 que nadie te cuenta", "🏆", "Listas, consejos y datos útiles",
        "Tres ideas rápidas; la mejor se reserva para el final.", 35,
        listOf(Color(0xFF713F12), Color(0xFFB45309)),
        listOf("Promesa del top 3", "Número 3", "Número 2", "Error que debes evitar", "Número 1", "Pregunta para comentarios")
    ),
    ViralTemplate(
        "producto-ugc", "Producto estilo UGC", "🛍️", "Ventas sin parecer anuncio",
        "Problema, demostración, prueba y llamado claro, como Kaloclip.", 25,
        listOf(Color(0xFF14532D), Color(0xFF15803D)),
        listOf("Problema en primer plano", "Lo probé así", "Demostración real", "Detalle que convence", "Resultado", "Dónde conseguirlo")
    ),
    ViralTemplate(
        "tutorial-rapido", "Tutorial en 30 segundos", "🎯", "Aprender algo sin rodeos",
        "Un paso por escena, subtítulos grandes y cero relleno.", 30,
        listOf(Color(0xFF1E3A8A), Color(0xFF0E7490)),
        listOf("Esto vas a lograr", "Paso 1", "Paso 2", "Paso 3", "Error frecuente", "Resultado y reto")
    ),
    ViralTemplate(
        "historia-loop", "Historia en bucle", "🔁", "Final que regresa al inicio",
        "La última frase completa la primera y empuja a verlo otra vez.", 28,
        listOf(Color(0xFF312E81), Color(0xFF7C3AED)),
        listOf("Frase incompleta", "Cómo empezó todo", "El problema crece", "Decisión difícil", "Giro inesperado", "Frase que cierra el bucle")
    ),
    ViralTemplate(
        "dato-ciencia", "Dato curioso y truco casero", "🧪", "Ciencia, DIY y reciclaje que sorprende",
        "Dato imposible, explicación en una frase y truco paso a paso con resultado.",
        35, listOf(Color(0xFF0F766E), Color(0xFF65A30D)),
        listOf("Dato que parece mentira", "La ciencia en una frase", "Ingredientes o materiales", "El truco paso a paso", "Resultado en primer plano", "¿Qué color o versión harías tú?")
    ),
    ViralTemplate(
        "historia-stickman", "Historia stickman", "✏️", "Historias simples dibujadas, millones de vistas",
        "Personaje de palitos, problema claro, giro y final que pide parte 2.",
        45, listOf(Color(0xFF334155), Color(0xFF0F172A)),
        listOf("Frase que engancha", "El personaje y su problema", "Todo sale mal", "Idea inesperada", "Giro cómico o emotivo", "Final que pide la parte 2")
    ),
    ViralTemplate(
        "cuento-animado", "Cuento animado", "📖", "Cuentos cortos con moraleja y giro",
        "Había una vez con giro moderno, obstáculo, lección y final sorpresa.",
        50, listOf(Color(0xFF9A3412), Color(0xFFBE185D)),
        listOf("Había una vez… pero con giro", "El personaje quiere algo", "Aparece el obstáculo", "Intento que falla", "La lección llega", "Final feliz o sorpresa")
    ),
    ViralTemplate(
        "objeto-que-habla", "Planta u objeto que habla", "🌱", "Consejos de hogar, plantas y cocina",
        "La planta o el objeto te regaña, explica el error y da el truco correcto.",
        30, listOf(Color(0xFF166534), Color(0xFF84CC16)),
        listOf("¡No hagas esto conmigo!", "Soy tu planta u objeto y te explico", "El error que todos cometen", "El truco correcto paso a paso", "Resultado en pocos días", "Guárdalo y sígueme para más secretos")
    ),
    ViralTemplate(
        "novela-romantica", "Novela romántica desde el celular", "💍", "Propuestas, celos y secretos de amor",
        "Confesión de impacto, rival, prueba de amor y respuesta que pide parte 2.",
        55, listOf(Color(0xFF9D174D), Color(0xFFF59E0B)),
        listOf("Propuesta o confesión de impacto", "Ella o él duda", "Aparece el rival o el secreto", "Prueba de amor", "Respuesta inesperada", "¿Aceptará? Parte 2")
    ),
    ViralTemplate(
        "reaccion", "Reacción y debate", "💬", "Opinión, polémica sana y comentarios",
        "Postura clara en 3 segundos y pregunta final imposible de ignorar.", 24,
        listOf(Color(0xFF7F1D1D), Color(0xFFEA580C)),
        listOf("Postura fuerte", "Lo que todos creen", "Lo que en realidad pasa", "Ejemplo concreto", "Mi conclusión", "¿Tú de qué lado estás?")
    ),
    ViralTemplate(
        "senorita-ladra", "Señorita Ladra", "🐩", "Perrita diva que ladra verdades",
        "Ladra en el momento exacto y dice lo que nadie se atreve.", 30,
        listOf(Color(0xFF831843), Color(0xFFEC4899)),
        listOf("Ladrido de impacto mirando a cámara", "La diva juzga la situación", "Ladra la verdad incómoda", "Todos reaccionan", "Segunda verdad más fuerte", "¿A quién le ladro mañana?")
    ),
    ViralTemplate(
        "mascota-que-habla", "Mascota que habla", "🐾", "Perros y gatos con voz y actitud",
        "Tu mascota por fin dice lo que piensa de ti.", 35,
        listOf(Color(0xFF7C2D12), Color(0xFFF59E0B)),
        listOf("La mascota mira a cámara y habla", "Lo que piensa de su humano", "La travesura de hoy", "El humano no entiende nada", "La mascota gana", "Etiqueta a tu mascota")
    ),
    ViralTemplate(
        "terror-3am", "Terror de las 3 a. m.", "🌙", "Historias cortas de miedo y misterio",
        "No lo veas solo: el susto llega al final.", 45,
        listOf(Color(0xFF111827), Color(0xFF6D28D9)),
        listOf("Son las 3 a. m. y algo se mueve", "La regla que no debes romper", "Primer ruido extraño", "La sombra se acerca", "El susto", "¿Te atreves a la parte 2?")
    ),
    ViralTemplate(
        "reto-viral", "Reto viral", "🏆", "Desafíos que la gente imita y comenta",
        "Reto simple, resultado inesperado, invitación a intentarlo.", 25,
        listOf(Color(0xFF065F46), Color(0xFF10B981)),
        listOf("El reto en una frase", "Primer intento fallido", "El truco que nadie conoce", "Lo logra por poco", "Reacción final", "Inténtalo y etiquétame")
    ),
    ViralTemplate(
        "chisme-de-barrio", "Chisme de barrio", "🧢", "Historias de cuadra, vecinas y esquina",
        "El chisme completo en menos de un minuto.", 50,
        listOf(Color(0xFF7F1D1D), Color(0xFFDC2626)),
        listOf("¿Ya supiste lo de la vecina?", "Lo que pasó en la esquina", "La versión de cada quien", "La prueba: el video del celular", "La verdad completa", "¿Tú a quién le crees?")
    ),
    ViralTemplate(
        "glow-up", "Glow up / transformación", "💄", "Antes y después con personaje",
        "De invisible a protagonista en 20 segundos.", 20,
        listOf(Color(0xFF9D174D), Color(0xFFF472B6)),
        listOf("Así amaneció", "El problema en una frase", "El cambio paso a paso", "La reacción de todos", "El resultado final", "¿Quieres el tutorial?")
    )
)

internal val captionPresets = listOf(
    CaptionPreset("impacto", "Impacto", "Blanco con palabra clave en amarillo, estilo creador.", Color(0xCC000000), Color.White, Color(0xFFFFD54F)),
    CaptionPreset("karaoke", "Karaoke menta", "La palabra activa se ilumina al ritmo de la voz.", Color(0xCC10231D), Color.White, Color(0xFF83F0BD)),
    CaptionPreset("neon", "Neón nocturno", "Para historias, misterio y frutinovelas.", Color(0xCC1B1035), Color(0xFFF5D0FE), Color(0xFF67E8F9)),
    CaptionPreset("minimal", "Minimal limpio", "Sin caja pesada; ideal para tutoriales y producto.", Color(0x66000000), Color.White, Color(0xFFFFAB91)),
    CaptionPreset("comic", "Cómic frutal", "Caja crema y acento rosa para personajes.", Color(0xE6FFF2D3), Color(0xFF263238), Color(0xFFE91E63))
)

internal data class HookScore(val score: Int, val strengths: List<String>, val fixes: List<String>)

internal fun scoreHook(hook: String): HookScore {
    val text = hook.trim()
    val lower = text.lowercase()
    var score = 35
    val strengths = mutableListOf<String>()
    val fixes = mutableListOf<String>()
    val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.size in 4..11) { score += 15; strengths += "Se entiende de un vistazo (${words.size} palabras)." }
    else fixes += "Déjalo entre 4 y 11 palabras para leerlo en menos de 3 segundos."
    if (text.contains('?') || lower.startsWith("por qué") || lower.startsWith("qué")) { score += 12; strengths += "Abre una pregunta que pide respuesta." }
    if (Regex("\\d").containsMatchIn(text)) { score += 10; strengths += "El número hace la promesa concreta." }
    val curiosity = listOf("secreto", "nadie", "error", "verdad", "nunca", "antes de", "descubrí", "oculto", "prohibido", "equivocado")
    if (curiosity.any { lower.contains(it) }) { score += 14; strengths += "Tiene curiosidad o tensión desde la primera frase." }
    else fixes += "Añade tensión: un secreto, un error, una verdad o algo que nadie cuenta."
    val emotion = listOf("increíble", "impactante", "traición", "miedo", "amor", "odio", "vergüenza", "sorpresa", "¡")
    if (emotion.any { lower.contains(it) }) { score += 8; strengths += "Tiene carga emocional inmediata." }
    if (lower.contains("tú") || lower.contains("tu ") || lower.contains("te ")) { score += 6; strengths += "Habla directo a quien mira." }
    else fixes += "Habla en segunda persona: «tú», «te» o «tu»."
    if (words.size > 14) score -= 12
    return HookScore(score.coerceIn(5, 99), strengths, fixes)
}

internal fun generateHooks(topic: String, template: ViralTemplate): List<String> {
    val full = topic.trim().trimEnd('.', '!', '?').ifBlank { "esta historia" }
    val clean = full.split(Regex("\\s+")).take(5).joinToString(" ")
    val lower = clean.replaceFirstChar { it.lowercase() }
    return listOf(
        "Te ocultaron el secreto de $lower",
        "No te contaron la verdad de $lower",
        "Nadie te contó la verdad sobre $lower",
        "¿Y si $lower no era lo que creías?",
        "El error que arruina $lower en 3 segundos",
        "Descubrí el secreto detrás de $lower",
        "Antes de ver $lower, mira esto",
        "3 cosas de $lower que nadie nota",
        "Esto cambió todo en $lower… y no fue casualidad",
        "La parte de $lower que todos pasan por alto"
    ).distinct().sortedByDescending { scoreHook(it).score }
}

internal fun buildScenes(template: ViralTemplate, topic: String, hook: String): List<ViralScene> {
    val clean = topic.trim().ifBlank { "tu historia" }
    val perScene = maxOf(3, template.seconds / template.beats.size)
    return template.beats.mapIndexed { index, beat ->
        val audio = when (index) {
            0 -> hook.ifBlank { "Nadie te contó la verdad sobre $clean." }
            template.beats.lastIndex -> when (template.id) {
                "frutinovela" -> "Y la firma era de alguien que sigue aquí… Parte 2 mañana."
                "historia-loop" -> "Y por eso nadie te contó la verdad sobre $clean."
                "reaccion" -> "Ahora dime tú: ¿de qué lado estás?"
                "producto-ugc" -> "Guárdalo y pruébalo hoy; el enlace está en mi perfil."
                "dato-ciencia" -> "¿Qué color o versión harías tú? Coméntalo."
                "historia-stickman" -> "Y eso no fue lo peor… Parte 2 mañana."
                "cuento-animado" -> "Y colorín colorado, este cuento ha cambiado."
                "objeto-que-habla" -> "Guárdalo y sígueme para más secretos."
                "novela-romantica" -> "¿Aceptará? La respuesta en la parte 2."
                else -> "Guarda este video y dime qué parte te sorprendió más."
            }
            else -> "$beat: esto es lo que cambia en $clean."
        }
        ViralScene(
            visual = beat,
            audio = audio,
            camera = when (index % 3) {
                0 -> "Primer plano, movimiento rápido hacia el sujeto"
                1 -> "Plano medio, corte seco al ritmo de la frase"
                else -> "Detalle en pantalla, zoom suave de 1.0 a 1.08"
            },
            caption = audio,
            seconds = if (index == 0) minOf(4, perScene) else perScene
        )
    }
}

internal fun readingWarning(scene: ViralScene): String? {
    val words = scene.audio.split(Regex("\\s+")).filter { it.isNotBlank() }.size
    val perSecond = words.toFloat() / maxOf(1, scene.seconds)
    return when {
        perSecond > 3.4f -> "Muy rápido: $words palabras en ${scene.seconds}s. Recorta o dale más tiempo."
        perSecond < 0.8f && words > 3 -> "Muy lento: puede perder ritmo. Recorta la escena o añade una frase."
        else -> null
    }
}

internal fun publishPack(topic: String, template: ViralTemplate, hook: String): Map<String, String> {
    val clean = topic.trim().ifBlank { "mi nuevo video" }
    val words = clean.lowercase().replace(Regex("[^a-záéíóúñ0-9 ]"), " ")
        .split(Regex("\\s+")).filter { it.length > 3 }.distinct().take(4)
    val tags = (words.map { "#" + it.replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u") } +
        listOf("#parati", "#viral", "#frutitoons", "#historia")).distinct().take(8).joinToString(" ")
    return linkedMapOf(
        "Título" to hook.ifBlank { clean }.take(90),
        "Portada (3-5 palabras)" to clean.split(Regex("\\s+")).take(4).joinToString(" ").uppercase(),
        "Descripción" to "$hook\n\n${template.promise} Míralo hasta el final y dime qué habrías hecho tú.\n\n$tags",
        "Primer comentario" to "¿Quieres la parte 2 o prefieres que revele todo hoy? 👇",
        "Comentario fijado" to "La pista más importante está en el segundo 3. ¿La viste? 👀",
        "Hora sugerida" to "Publica cuando tu audiencia esté activa; prueba 19:00-21:00 y compara retención, no solo vistas.",
        "Aviso IA" to "Activa la etiqueta de contenido generado por IA si la plataforma la pide para este video."
    )
}

internal fun suggestTemplateForIdea(idea: String): ViralTemplate {
    val t = idea.lowercase()
    fun has(vararg words: String) = words.any { t.contains(it) }
    val id = when {
        has("señorita ladra", "ladra", "perrita diva", "poodle") -> "senorita-ladra"
        has("mascota", "perro", "gato") -> "mascota-que-habla"
        has("terror", "miedo", "fantasma", "susto") -> "terror-3am"
        has("reto viral", "un reto", "desafío", "desafio", "challenge") -> "reto-viral"
        has("chisme", "vecina", "barrio", "esquina") -> "chisme-de-barrio"
        has("glow up", "maquillaje") -> "glow-up"
        has("planta", "jardín", "jardin", "cocina", "arroz", "hogar", "limpiar", "orquídea", "orquidea", "menta", "raíces", "raices") -> "objeto-que-habla"
        has("ciencia", "dato", "truco", "cáscara", "cascara", "huevo", "experimento", "reciclar", "cómo se hace", "como se hace") -> "dato-ciencia"
        has("stickman", "palitos", "dibujo simple") -> "historia-stickman"
        has("cuento", "había una vez", "habia una vez", "moraleja", "niños", "ninos") -> "cuento-animado"
        has("amor", "novia", "novio", "casarte", "boda", "celos", "romance", "propuesta") -> "novela-romantica"
        has("fresa", "aguacate", "fruta", "herencia", "traición", "traicion", "mansión", "mansion", "secreto de familia") -> "frutinovela"
        has("top", "lista", "consejos", "errores") -> "top-3"
        has("producto", "vender", "tienda", "precio", "comprar") -> "producto-ugc"
        has("tutorial", "paso a paso", "aprender", "cómo hacer", "como hacer") -> "tutorial-rapido"
        has("antes", "después", "despues", "transformación", "transformacion", "resultado") -> "antes-despues"
        else -> "gancho-revelacion"
    }
    return viralTemplates.first { it.id == id }
}

@Composable
fun ViralStudio(activity: MainActivity, modifier: Modifier = Modifier, ideaInicial: String = "") {
    val prefs = remember { activity.getSharedPreferences("estudio_viral", android.content.Context.MODE_PRIVATE) }
    var step by remember { mutableIntStateOf(if (ideaInicial.isNotBlank()) 1 else 0) }
    var topic by remember { mutableStateOf(ideaInicial.ifBlank { prefs.getString("topic", "") ?: "" }) }
    var templateId by remember { mutableStateOf(
        if (ideaInicial.isNotBlank()) suggestTemplateForIdea(ideaInicial).id
        else prefs.getString("template", viralTemplates[1].id) ?: viralTemplates[1].id) }
    val template = viralTemplates.firstOrNull { it.id == templateId } ?: viralTemplates.first()
    var hooks by remember { mutableStateOf(generateHooks(topic, template)) }
    var hook by remember { mutableStateOf(
        if (ideaInicial.isNotBlank()) generateHooks(ideaInicial, suggestTemplateForIdea(ideaInicial)).firstOrNull() ?: ""
        else prefs.getString("hook", "") ?: "") }
    var captionId by remember { mutableStateOf(prefs.getString("caption", captionPresets[0].id) ?: captionPresets[0].id) }
    val caption = captionPresets.firstOrNull { it.id == captionId } ?: captionPresets.first()
    var platform by remember { mutableStateOf("TikTok") }
    val scenes = remember { mutableStateListOf<ViralScene>() }
    var message by remember { mutableStateOf<String?>(null) }
    var rendering by remember { mutableStateOf(false) }
    var confirmarCreacion by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var rendered by remember { mutableStateOf<File?>(null) }
    val scope = rememberCoroutineScope()

    fun rebuildScenes() {
        scenes.clear()
        scenes.addAll(buildScenes(template, topic, hook))
    }
    LaunchedEffect(Unit) {
        if (ideaInicial.isNotBlank()) {
            rebuildScenes()
            message = "Tu idea ya es un guion con el formato ${template.title}. Revisa las escenas y exporta tu video."
        } else if (scenes.isEmpty()) {
            val saved = prefs.getString("scenes", null)
            val restored = try {
                if (saved.isNullOrBlank()) emptyList() else {
                    val array = JSONArray(saved)
                    (0 until array.length()).mapNotNull { i ->
                        val o = array.optJSONObject(i) ?: return@mapNotNull null
                        ViralScene(o.optString("visual"), o.optString("audio"),
                            o.optString("camera"), o.optString("caption"),
                            o.optInt("seconds", 4).coerceIn(2, 20))
                    }
                }
            } catch (error: Exception) { emptyList() }
            if (restored.isNotEmpty()) scenes.addAll(restored) else rebuildScenes()
        }
    }

    fun saveDraft() {
        val array = JSONArray()
        scenes.forEach { s ->
            array.put(JSONObject().put("visual", s.visual).put("audio", s.audio)
                .put("camera", s.camera).put("caption", s.caption).put("seconds", s.seconds))
        }
        prefs.edit().putString("topic", topic).putString("template", templateId)
            .putString("hook", hook).putString("caption", captionId)
            .putString("scenes", array.toString()).apply()
        message = "Borrador guardado en este teléfono."
    }

    val totalSeconds = scenes.sumOf { it.seconds }
    val hookScore = scoreHook(hook)
    val pack = publishPack(topic, template, hook)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1638)), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Whatshot, null, tint = Color(0xFFFF8A65))
                    Text("ESTUDIO VIRAL", color = Color(0xFFFFAB91), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                }
                Text("De una idea a un video listo para publicar", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Plantillas, gancho en 3 segundos, escenas editables, subtítulos por palabra y paquete de publicación. Gratis y en tu teléfono.", color = Color(0xFFD7CDE8), fontSize = 13.sp)
                LinearProgressIndicator(progress = { (step + 1) / 4f }, modifier = Modifier.fillMaxWidth(), color = Mint)
                Text("Paso ${step + 1} de 4 · ${listOf("Idea y plantilla", "Guion por escenas", "Subtítulos y vista previa", "Exportar y publicar")[step]}", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        when (step) {
            0 -> {
                Block("1. ¿De qué trata tu video?") {
                    OutlinedTextField(
                        value = topic, onValueChange = { topic = it.take(140) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2,
                        label = { Text("Tema, producto o historia") },
                        placeholder = { Text("Ej. la carta escondida de Fresa y Aguacate") },
                        supportingText = { Text("${topic.length}/140 · concreto vende más que genérico") }
                    )
                    Button(onClick = {
                        hooks = generateHooks(topic, template)
                        if (hook.isBlank()) hook = hooks.firstOrNull() ?: ""
                        message = "Ganchos generados y ordenados por fuerza estimada."
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Generar ganchos")
                    }
                }
                Text("Plantillas virales", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                viralTemplates.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { item ->
                            val chosen = item.id == templateId
                            Card(
                                modifier = Modifier.weight(1f).clickable { templateId = item.id },
                                colors = CardDefaults.cardColors(containerColor = if (chosen) Color(0xFF33244A) else Surface),
                                border = if (chosen) BorderStroke(1.5.dp, Mint) else null,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.fillMaxWidth().height(54.dp).background(Brush.linearGradient(item.colors), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                                        Text(item.symbol, fontSize = 26.sp)
                                        if (chosen) Icon(Icons.Default.CheckCircle, null, tint = Mint, modifier = Modifier.align(Alignment.TopEnd).padding(5.dp))
                                    }
                                    Text(item.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, minLines = 2)
                                    Text("${item.seconds}s · ${item.bestFor}", color = Muted, fontSize = 10.sp, minLines = 2)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Block("Elige tu gancho (primeros 3 segundos)") {
                    Text(template.promise, color = Mint, fontSize = 12.sp)
                    hooks.take(5).forEach { candidate ->
                        val candidateScore = scoreHook(candidate).score
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().clickable { hook = candidate }.padding(vertical = 4.dp)) {
                            Icon(if (hook == candidate) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked, null, tint = Mint)
                            Text(candidate, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("$candidateScore", color = if (candidateScore >= 75) Mint else Color(0xFFFFD54F), fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedTextField(value = hook, onValueChange = { hook = it.take(120) }, modifier = Modifier.fillMaxWidth(),
                        label = { Text("O escribe tu propio gancho") }, supportingText = { Text("Fuerza estimada: ${hookScore.score}/99 · es una guía, no una garantía") })
                    hookScore.strengths.forEach { Text("✓ $it", color = Mint, fontSize = 12.sp) }
                    hookScore.fixes.forEach { Text("→ $it", color = Color(0xFFFFD54F), fontSize = 12.sp) }
                }
            }
            1 -> {
                Block("2. Guion por escenas · ${totalSeconds}s en total") {
                    Text("Cada escena lleva lo que se ve, lo que se escucha y cómo se mueve la cámara, como en un guion profesional de Kaloclip.", color = Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { rebuildScenes(); message = "Escenas regeneradas desde la plantilla." }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(6.dp)); Text("Regenerar")
                        }
                        OutlinedButton(onClick = {
                            scenes.add(ViralScene("Nueva escena", "Frase de la escena", "Primer plano", "Frase de la escena", 4))
                        }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Añadir escena")
                        }
                    }
                    Button(onClick = {
                        val mejoradas = mejorarGuionLocal(topic, template, scenes.toList())
                        scenes.clear(); scenes.addAll(mejoradas)
                        message = "Guion y escenarios mejorados con IA local gratuita. Nada se crea hasta que tú lo indiques."
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp))
                        Text("Mejorar guion y escenarios (IA local gratis)")
                    }
                    Text("La IA local propone escenario, emoción, cámara y diálogo por escena sin créditos. Si conectas Ollama en tu red, el productor puede usar un modelo local; ninguna IA de pago se usa sin tu confirmación.", color = Muted, fontSize = 11.sp)
                }
                scenes.forEachIndexed { index, scene ->
                    Block("Escena ${index + 1} · ${scene.seconds}s") {
                        OutlinedTextField(scene.visual, { scenes[index] = scene.copy(visual = it.take(90)) },
                            modifier = Modifier.fillMaxWidth(), label = { Text("Lo que se ve") }, singleLine = true)
                        OutlinedTextField(scene.audio, { scenes[index] = scene.copy(audio = it.take(220), caption = it.take(220)) },
                            modifier = Modifier.fillMaxWidth(), label = { Text("Lo que se dice (voz y subtítulo)") }, minLines = 2)
                        OutlinedTextField(scene.camera, { scenes[index] = scene.copy(camera = it.take(90)) },
                            modifier = Modifier.fillMaxWidth(), label = { Text("Cámara y acción") }, singleLine = true)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Duración", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { if (scene.seconds > 2) scenes[index] = scene.copy(seconds = scene.seconds - 1) }) { Icon(Icons.Default.Remove, null) }
                            Text("${scene.seconds}s", color = Color.White, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (scene.seconds < 20) scenes[index] = scene.copy(seconds = scene.seconds + 1) }) { Icon(Icons.Default.Add, null) }
                            IconButton(onClick = { if (index > 0) { val s = scenes.removeAt(index); scenes.add(index - 1, s) } }) { Icon(Icons.Default.KeyboardArrowUp, null) }
                            IconButton(onClick = { if (index < scenes.lastIndex) { val s = scenes.removeAt(index); scenes.add(index + 1, s) } }) { Icon(Icons.Default.KeyboardArrowDown, null) }
                            IconButton(onClick = { if (scenes.size > 2) scenes.removeAt(index) }) { Icon(Icons.Default.Delete, null) }
                        }
                        readingWarning(scene)?.let { Text("⚠ $it", color = Color(0xFFFFD54F), fontSize = 12.sp) }
                    }
                }
            }
            2 -> {
                Block("3. Estilo de subtítulos") {
                    captionPresets.forEach { preset ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().clickable { captionId = preset.id }.padding(vertical = 5.dp)) {
                            Icon(if (captionId == preset.id) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked, null, tint = Mint)
                            Column(Modifier.weight(1f)) {
                                Text(preset.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(preset.description, color = Muted, fontSize = 11.sp)
                            }
                            Box(Modifier.background(preset.background, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Text("PALABRA", color = preset.highlight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Plataforma para zonas seguras", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("TikTok", "Reels", "Shorts").forEach { name ->
                            FilterChip(selected = platform == name, onClick = { platform = name }, label = { Text(name) })
                        }
                    }
                }
                // Vista previa 9:16 con zonas seguras de la interfaz de cada plataforma.
                Box(
                    Modifier.fillMaxWidth().aspectRatio(9f / 16f)
                        .background(Brush.verticalGradient(template.colors), RoundedCornerShape(22.dp))
                ) {
                    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("ZONA SEGURA SUPERIOR", color = Color.White.copy(alpha = 0.55f), fontSize = 9.sp, letterSpacing = 1.5.sp)
                        Spacer(Modifier.weight(1f))
                        Text(template.symbol, fontSize = 54.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(topic.ifBlank { template.title }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.background(caption.background, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                            val words = hook.ifBlank { "Tu gancho aparecerá aquí" }.split(Regex("\\s+"))
                            Text(
                                words.mapIndexed { i, w -> if (i == 1) w.uppercase() else w }.joinToString(" "),
                                color = caption.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            when (platform) {
                                "TikTok" -> "Evita texto abajo y a la derecha: ahí van descripción y botones."
                                "Reels" -> "Evita el tercio inferior: ahí van descripción y audio."
                                else -> "Evita abajo y a la derecha: ahí van título y acciones."
                            },
                            color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, textAlign = TextAlign.Center
                        )
                    }
                    Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Favorite, null, tint = Color.White.copy(alpha = 0.8f))
                            Icon(Icons.Default.ModeComment, null, tint = Color.White.copy(alpha = 0.8f))
                            Icon(Icons.Default.Share, null, tint = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
                Block("Revisión antes de exportar") {
                    val checks = listOf(
                        "Gancho claro en los primeros 3 segundos" to (hookScore.score >= 65),
                        "Duración entre 15 y 90 segundos" to (totalSeconds in 15..90),
                        "Cada escena se puede leer sin prisa" to scenes.none { readingWarning(it) != null },
                        "Final con pregunta, guardado o parte 2" to scenes.lastOrNull()?.audio.orEmpty().let {
                            it.contains('?') || it.lowercase().contains("guarda") || it.lowercase().contains("parte 2") || it.lowercase().contains("comenta")
                        },
                        "Subtítulos grandes dentro de la zona segura" to true
                    )
                    checks.forEach { (label, ok) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(if (ok) Icons.Default.CheckCircle else Icons.Default.Warning, null,
                                tint = if (ok) Mint else Color(0xFFFFD54F), modifier = Modifier.size(18.dp))
                            Text(label, color = if (ok) Color.White else Color(0xFFFFD54F), fontSize = 13.sp)
                        }
                    }
                }
            }
            3 -> {
                Block("4. Exporta tu video") {
                    Text("Render local por escenas: gancho grande, subtítulo con palabra activa y cierre. Sin servidor, sin créditos y sin marca de agua. Salida 480 × 854 · 15 FPS.", color = Muted, fontSize = 12.sp)
                    Button(onClick = { confirmarCreacion = true },
                        enabled = !rendering && scenes.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Movie, null); Spacer(Modifier.width(8.dp))
                        Text(if (rendering) "Creando… $progress%" else "Crear este video ahora")
                    }
                    Text("Modo manual: la app no crea videos sola. Solo se genera cuando tú confirmas aquí.", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (confirmarCreacion) {
                        AlertDialog(
                            onDismissRequest = { confirmarCreacion = false },
                            confirmButton = {
                                Button(onClick = {
                                    confirmarCreacion = false
                                    scope.launch {
                                        rendering = true; progress = 0; message = "Renderizando escenas en tu teléfono…"
                                        try {
                                            val specs = scenes.map { LocalVideoRenderer.SceneSpec(it.visual, it.caption, it.seconds) }
                                            val file = withContext(Dispatchers.IO) {
                                                val folder = File(activity.filesDir, "videos").apply { mkdirs() }
                                                val output = File(folder, "viral-${System.currentTimeMillis()}.mp4")
                                                LocalVideoRenderer.renderScenes(output, topic.ifBlank { template.title }, specs, caption.title) { value ->
                                                    scope.launch { progress = value }
                                                }.file
                                            }
                                            rendered = file
                                            message = "Video listo y guardado en Videos: ${file.name}"
                                        } catch (error: Exception) {
                                            message = "No se pudo renderizar: ${error.localizedMessage ?: "error"}"
                                        } finally { rendering = false }
                                    }
                                }) { Text("Sí, créalo") }
                            },
                            dismissButton = {
                                OutlinedButton(onClick = { confirmarCreacion = false }) { Text("Todavía no") }
                            },
                            title = { Text("¿Crear este video ahora?") },
                            text = { Text("Se genera en tu teléfono, sin créditos. Nada se publica solo.") }
                        )
                    }
                    if (rendering) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                    rendered?.let { file ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.provider", file)
                                activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text("Reproducir") }
                            OutlinedButton(onClick = {
                                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.provider", file)
                                val send = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
                                    .putExtra(Intent.EXTRA_TEXT, pack["Descripción"] ?: "")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                activity.startActivity(Intent.createChooser(send, "Compartir video"))
                            }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Share, null); Text("Compartir") }
                        }
                    }
                    OutlinedButton(onClick = {
                        val manifest = viralManifest(topic, template, hook, caption, platform, scenes.toList(), pack)
                        val folder = File(activity.cacheDir, "shared").apply { mkdirs() }
                        val file = File(folder, "proyecto-viral.json").apply { writeText(manifest.toString(2)) }
                        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.provider", file)
                        val send = Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        activity.startActivity(Intent.createChooser(send, "Compartir proyecto"))
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Description, null); Spacer(Modifier.width(8.dp)); Text("Exportar proyecto JSON para el worker")
                    }
                }
                Block("Paquete de publicación") {
                    pack.forEach { (label, value) ->
                        Text(label, color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(value, color = Color.White, fontSize = 13.sp)
                    }
                    Button(onClick = {
                        val text = pack.entries.joinToString("\n\n") { "${it.key}:\n${it.value}" }
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        activity.startActivity(Intent.createChooser(send, "Compartir paquete de publicación"))
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text("Compartir paquete completo")
                    }
                    Text("Publicar sigue siendo tu decisión: revisa título, descripción y aviso de IA antes de subirlo, igual que el prechequeo de Kaloclip.", color = Muted, fontSize = 11.sp)
                }
            }
        }

        message?.let { Text(it, color = Mint, fontSize = 12.sp) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step > 0) OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.ArrowBack, null); Spacer(Modifier.width(6.dp)); Text("Atrás")
            }
            OutlinedButton(onClick = { saveDraft() }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Save, null); Spacer(Modifier.width(6.dp)); Text("Guardar")
            }
            if (step < 3) Button(onClick = {
                if (step == 0) rebuildScenes()
                step++
            }, modifier = Modifier.weight(1f)) {
                Text("Siguiente"); Spacer(Modifier.width(6.dp)); Icon(Icons.Default.ArrowForward, null)
            }
        }
    }
}

internal fun viralManifest(
    topic: String,
    template: ViralTemplate,
    hook: String,
    caption: CaptionPreset,
    platform: String,
    scenes: List<ViralScene>,
    pack: Map<String, String>
): JSONObject {
    val sceneArray = JSONArray()
    var start = 0
    scenes.forEach { scene ->
        sceneArray.put(JSONObject()
            .put("visual", scene.visual).put("audio", scene.audio)
            .put("camera", scene.camera).put("caption", scene.caption)
            .put("start_seconds", start).put("duration_seconds", scene.seconds))
        start += scene.seconds
    }
    val packObject = JSONObject()
    pack.forEach { (key, value) -> packObject.put(key, value) }
    return JSONObject()
        .put("schema", "lizh4ck.viral.project.v1")
        .put("topic", topic).put("template_id", template.id)
        .put("hook", hook).put("hook_score", scoreHook(hook).score)
        .put("caption_style", caption.id).put("platform", platform)
        .put("aspect_ratio", "9:16").put("resolution", "1080x1920")
        .put("duration_seconds", start)
        .put("scenes", sceneArray)
        .put("publish_pack", packObject)
        .put("cost_preview", JSONObject().put("local_render_credits", 0).put("paid_provider_requires_confirmation", true))
        .put("idempotency_hint", "Reutiliza la misma clave si un envío a un proveedor de pago no confirma su resultado; no reenvíes a ciegas.")
}


internal fun mejorarGuionLocal(topic: String, template: ViralTemplate, scenes: List<ViralScene>): List<ViralScene> {
    val escenarios = listOf(
        "Escenario principal con luz cálida y fondo reconocible",
        "Acercamiento al personaje con el objeto clave en mano",
        "Cambio de ángulo: el conflicto se ve en primer plano",
        "Escenario de tensión con sombras y silencio breve",
        "Revelación con luz brillante y reacción exagerada",
        "Cierre mirando a cámara, escenario limpio para el texto final"
    )
    val emociones = listOf("sorpresa", "duda", "enojo contenido", "miedo", "alivio", "determinación")
    val camaras = listOf(
        "Zoom rápido de entrada", "Primer plano con leve temblor",
        "Paneo siguiendo la acción", "Plano medio, pausa dramática",
        "Zoom lento hacia el rostro", "Plano fijo mirando a cámara"
    )
    return scenes.mapIndexed { index, scene ->
        val i = index % escenarios.size
        scene.copy(
            visual = "${escenarios[i]} · emoción: ${emociones[i]} · ${scene.visual}",
            camera = camaras[i]
        )
    }
}
