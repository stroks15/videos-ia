package com.frutitoons.auto

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class PersonajeV23(val nombre: String, val rol: String, val vestimenta: String, val voz: String, val prompt: String)
data class ElencoV23(val id: String, val nombre: String, val estilo: String, val imagen: String, val personajes: List<PersonajeV23>)

fun cargarElencosV23(activity: MainActivity): List<ElencoV23> {
    val texto = activity.assets.open("elencos_v23.json").bufferedReader().use { it.readText() }
    val raiz = JSONObject(texto)
    val arr = raiz.getJSONArray("elencos")
    return List(arr.length()) { i ->
        val e = arr.getJSONObject(i)
        val ps = e.getJSONArray("personajes")
        ElencoV23(
            e.getString("id"), e.getString("nombre"), e.getString("estilo"), e.getString("imagen"),
            List(ps.length()) { j ->
                val p = ps.getJSONObject(j)
                PersonajeV23(p.getString("nombre"), p.getString("rol"), p.getString("vestimenta"), p.optString("voz", "f"), p.optString("prompt", ""))
            }
        )
    }
}

/** Diálogo en formato "Nombre: línea" por renglón; sin nombre alterna personajes. */
fun parsearDialogo(dialogo: String, elenco: ElencoV23): List<Pair<PersonajeV23, String>> {
    val lineas = dialogo.lines().map { it.trim() }.filter { it.isNotBlank() }
    require(lineas.isNotEmpty()) { "Escribe el diálogo, una línea por personaje." }
    return lineas.mapIndexed { index, linea ->
        val corte = linea.indexOf(':')
        val posible = if (corte > 0) linea.substring(0, corte).trim() else ""
        val personaje = elenco.personajes.firstOrNull { it.nombre.equals(posible, true) }
        if (personaje != null) personaje to linea.substring(corte + 1).trim()
        else elenco.personajes[index % elenco.personajes.size] to linea
    }.filter { it.second.isNotBlank() }
}

@Composable
fun CrearConElencoV23(activity: MainActivity) {
    val elencos = remember { runCatching { cargarElencosV23(activity) }.getOrElse { emptyList() } }
    if (elencos.isEmpty()) {
        Text("No se pudo cargar el catálogo de elencos.", color = Color(0xFFFFD54F))
        return
    }
    var elencoId by remember { mutableStateOf(elencos.first().id) }
    val elenco = elencos.first { it.id == elencoId }
    var motor by remember { mutableStateOf("Teléfono") }
    var dialogo by remember {
        mutableStateOf("${elenco.personajes[0].nombre}: ¡No te atrevas a mentirme en la cara!\n${elenco.personajes.getOrElse(1) { elenco.personajes[0] }.nombre}: ¡Déjame explicarte lo que viste!")
    }
    var creando by remember { mutableStateOf(false) }
    var progreso by remember { mutableIntStateOf(0) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var video by remember { mutableStateOf<File?>(null) }
    val scope = rememberCoroutineScope()
    val imagen = remember(elenco.imagen) {
        runCatching {
            activity.assets.open(elenco.imagen).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    Text("Crear video con elenco", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Text("Elige elenco o estilo, escribe el diálogo y genera el MP4 real. Teléfono: render local 480×854 con la imagen del elenco animada y subtítulos. GitHub: exporta el proyecto para el productor con voces.", color = Muted, fontSize = 12.sp)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(elencos) { item ->
            FilterChip(
                selected = item.id == elencoId,
                onClick = {
                    elencoId = item.id
                    dialogo = "${item.personajes[0].nombre}: ¡No te atrevas a mentirme en la cara!\n${item.personajes.getOrElse(1) { item.personajes[0] }.nombre}: ¡Déjame explicarte lo que viste!"
                    video = null
                },
                label = { Text(item.nombre) }
            )
        }
    }
    imagen?.let {
        Image(it.asImageBitmap(), contentDescription = elenco.nombre, modifier = Modifier.fillMaxWidth().height(220.dp), contentScale = ContentScale.Crop)
    }
    Text(elenco.estilo, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    Text(elenco.personajes.joinToString(" · ") { "${it.nombre} (${it.vestimenta})" }, color = Muted, fontSize = 11.sp)
    OutlinedTextField(
        value = dialogo, onValueChange = { dialogo = it },
        label = { Text("Diálogo, una línea por personaje") },
        modifier = Modifier.fillMaxWidth(), minLines = 3
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Teléfono", "GitHub", "IA real").forEach { opcion ->
            FilterChip(selected = motor == opcion, onClick = { motor = opcion }, label = { Text("Motor: $opcion") })
        }
    }
    Button(
        enabled = !creando,
        onClick = {
            scope.launch {
                creando = true; progreso = 0; video = null
                try {
                    val turnos = parsearDialogo(dialogo, elenco)
                    if (motor == "Teléfono") {
                        mensaje = "Generando MP4 en tu teléfono…"
                        val bitmap = imagen ?: error("Falta la imagen del elenco en la APK.")
                        val escenas = turnos.map { (personaje, linea) ->
                            LocalVideoRenderer.SceneSpec(
                                visual = "${personaje.nombre} · ${personaje.rol}",
                                caption = linea,
                                seconds = (linea.split(Regex("\\s+")).size / 2 + 3).coerceIn(3, 8),
                                imagen = bitmap
                            )
                        }
                        val archivo = withContext(Dispatchers.IO) {
                            val carpeta = File(activity.filesDir, "videos").apply { mkdirs() }
                            val salida = File(carpeta, "elenco-${elenco.id}-${System.currentTimeMillis()}.mp4")
                            LocalVideoRenderer.renderScenes(salida, elenco.nombre, escenas, elenco.estilo) { valor ->
                                scope.launch { progreso = valor }
                            }.file
                        }
                        video = archivo
                        mensaje = "Video listo y guardado en Videos: ${archivo.name}"
                    } else if (motor == "IA real") {
                        val prompt = buildString {
                            appendLine("Video vertical 9:16, movimiento real de personajes, elenco ${elenco.nombre}, estilo ${elenco.estilo}.")
                            turnos.forEach { (personaje, linea) ->
                                appendLine("${personaje.nombre} (${personaje.vestimenta}) dice cantando/actuando en español: \"$linea\"")
                            }
                            appendLine("Que canten, se muevan, gesticulen y actúen como en el piloto Frutinovela, sin texto en pantalla.")
                        }
                        activity.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, prompt),
                            "Compartir prompt para video IA real"
                        ))
                        mensaje = "Prompt IA real listo para compartir. El teléfono y GitHub animan la imagen; el movimiento real de actuación se genera con el motor IA del piloto."
                    } else {
                        val proyecto = JSONObject()
                            .put("elenco", elenco.id)
                            .put("nombre_elenco", elenco.nombre)
                            .put("estilo", elenco.estilo)
                            .put("dialogo", JSONArray(turnos.map { (p, l) ->
                                JSONObject().put("personaje", p.nombre).put("voz", p.voz).put("linea", l).put("prompt", p.prompt)
                            }))
                            .put("comando_github", "producer/elencos_v23.py --elenco ${elenco.id} --dialogo-json proyecto-elenco.json")
                        val carpeta = File(activity.cacheDir, "shared").apply { mkdirs() }
                        val archivo = File(carpeta, "proyecto-elenco-${elenco.id}.json").apply { writeText(proyecto.toString(2)) }
                        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.provider", archivo)
                        activity.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("application/json")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .putExtra(Intent.EXTRA_TEXT, "Proyecto ${elenco.nombre} para generar en GitHub Actions (workflow elenco-video).")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            "Compartir proyecto para GitHub"
                        ))
                        mensaje = "Proyecto exportado. En GitHub: Actions → Video con elenco → Run workflow con elenco ${elenco.id}."
                    }
                } catch (error: Exception) {
                    mensaje = "No se pudo crear: ${error.localizedMessage ?: "error"}"
                } finally { creando = false }
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.Movie, null); Spacer(Modifier.width(8.dp))
        Text(if (creando) "Creando… $progreso%" else "Crear este video ahora")
    }
    if (creando) LinearProgressIndicator(progress = { progreso / 100f }, modifier = Modifier.fillMaxWidth())
    mensaje?.let { Text(it, color = Mint, fontSize = 12.sp) }
    video?.let { archivo ->
        OutlinedButton(onClick = {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.provider", archivo)
            activity.startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                "Compartir video"
            ))
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text("Compartir video")
        }
    }
}
