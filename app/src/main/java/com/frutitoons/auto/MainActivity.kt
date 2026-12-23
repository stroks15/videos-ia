package com.frutitoons.auto

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

internal val Bg = Color(0xFF10131D)
internal val Surface = Color(0xFF1A2030)
internal val Mint = Color(0xFF83F0BD)
internal val Muted = Color(0xFF9AA5B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioApp(this) }
    }
}

@Composable
fun StudioApp(activity: MainActivity) {
    var tab by remember { mutableIntStateOf(0) }
    var range by remember { mutableStateOf("7 días") }
    var daily by remember { mutableStateOf("0.00") }
    var monthly by remember { mutableStateOf("0.00") }
    val localVideos = remember { mutableStateListOf<File>() }
    var cloudSession by remember { mutableStateOf(loadSupabaseSession(activity)) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var idea by remember { mutableStateOf("") }
    var ideaParaCrear by remember { mutableStateOf("") }

    fun refreshVideos() {
        val folder = File(activity.filesDir, "videos")
        folder.mkdirs()
        localVideos.clear()
        localVideos.addAll(folder.listFiles()?.filter { it.isFile && it.extension.equals("mp4", true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList())
    }

    LaunchedEffect(tab) { refreshVideos() }

    val importVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val folder = File(activity.filesDir, "videos").apply { mkdirs() }
                val original = activity.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: "episodio.mp4"
                require(original.endsWith(".mp4", true) || activity.contentResolver.getType(uri) == "video/mp4") {
                    "Selecciona un archivo MP4. Los demás formatos todavía no son compatibles."
                }
                val safeName = original.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .let { if (it.endsWith(".mp4", true)) it else "$it.mp4" }
                val temporary = File(folder, ".import-${System.currentTimeMillis()}.part")
                val destination = File(folder, "${System.currentTimeMillis()}-$safeName")
                try {
                    activity.contentResolver.openInputStream(uri)?.use { input ->
                        temporary.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("No se pudo leer el archivo seleccionado")
                    require(isMp4Container(temporary)) { "El archivo no parece ser un MP4 válido." }
                    val importedHash = sha256(temporary)
                    val duplicate = folder.listFiles()?.any { it.isFile && it.extension.equals("mp4", true) && sha256(it) == importedHash } == true
                    if (duplicate) {
                        importMessage = "Este video ya está guardado. No se creó un duplicado."
                    } else {
                        check(temporary.renameTo(destination)) { "No se pudo guardar el video en la biblioteca." }
                        importMessage = "Video guardado en este teléfono: ${destination.name}"
                    }
                } finally {
                    if (temporary.exists()) temporary.delete()
                }
                refreshVideos()
            } catch (error: Exception) {
                importMessage = "No se pudo importar el video: ${error.localizedMessage ?: "error"}"
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Bg, surface = Surface)) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Surface) {
                listOf("Inicio", "Crear", "3D Studio", "Videos", "Ajustes").forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(listOf(Icons.Default.Dashboard, Icons.Default.Whatshot, Icons.Default.AutoAwesome, Icons.Default.Movie, Icons.Default.Settings)[i], null) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, indicatorColor = Color(0xFF293B3B), selectedTextColor = Mint)
                    )
                }
            }
        }) { pad ->
            LazyColumn(
                Modifier.fillMaxSize().padding(pad).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(Modifier.height(14.dp))
                    Text("LIZH4CK  /  VIDEO STUDIO", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(listOf("Panel para creadores", "Estudio Viral", "Estudio de escenas 3D", "Videos guardados en el teléfono", "Configuración y cuentas")[tab],
                        color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text(when (tab) { 1 -> "Idea, gancho, escenas y publicación en 4 pasos"; 2 -> "Motor Three.js · plantillas del taller 3D"; else -> "Tu estudio automático de videos" }, color = Muted, fontSize = 13.sp)
                }
                when (tab) {
                    0 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Metric("Videos locales", localVideos.size.toString(), "guardados en este teléfono", Modifier.weight(1f))
                                Metric("Motor de render", "3D", "procesamiento remoto", Modifier.weight(1f))
                            }
                        }
                        item { Block("Crear desde una idea") {
                            Text("Escribe un tema o una idea y la app elige el formato, arma el gancho y el guion por escenas, listo para exportar tu video.", color = Muted)
                            OutlinedTextField(
                                value = idea, onValueChange = { idea = it },
                                label = { Text("Tu tema o idea") },
                                placeholder = { Text("Ej. Fresa descubre el secreto de Aguacate") },
                                modifier = Modifier.fillMaxWidth(), minLines = 2
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Truco con cáscaras de huevo", "Mi planta me regaña", "Propuesta de matrimonio sorpresa").forEach { ejemplo ->
                                    AssistChip(onClick = { idea = ejemplo }, label = { Text(ejemplo, fontSize = 11.sp) })
                                }
                            }
                            Button(
                                onClick = { ideaParaCrear = idea.trim(); tab = 1 },
                                enabled = idea.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Crear mi video")
                            }
                        } }
                        item { Block("Crear un video viral") {
                            Text("Plantillas tipo CapCut, gancho en 3 segundos, escenas editables, subtítulos por palabra y paquete de publicación, gratis en tu teléfono.", color = Muted)
                            Button(onClick = { tab = 1 }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Whatshot, null); Spacer(Modifier.width(8.dp)); Text("Abrir Estudio Viral")
                            }
                            OutlinedButton(onClick = { tab = 2 }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Crear escena 3D")
                            }
                        } }
                        item { Block("Producción automática de videos") {
                            Text("El estudio envía tus proyectos al motor de renderizado 3D y recibe el MP4 terminado.", color = Muted)
                            Text("Al terminar, FrutiToons Auto descarga el video y lo guarda automáticamente en tu biblioteca.", color = Mint)
                        } }
                        item { Block("Ritmo de producción") {
                            Text("Objetivo: 2 capítulos diarios · 14 por semana", color = Muted)
                            Text("El procesamiento ocurre en segundo plano; no necesitas abrir GitHub ni gestionar archivos de ejecución.", color = Muted, fontSize = 12.sp)
                        } }
                    }
                    1 -> {
                        item { ViralStudio(activity, Modifier.fillMaxWidth(), ideaParaCrear) }
                    }
                    2 -> {
                        item { Motion3DStudio(activity, Modifier.fillMaxWidth()) }
                    }
                    3 -> {
                        item { FrutinovelaCloudLibrary(activity, Modifier.fillMaxWidth(), cloudSession) { cloudSession = it } }
                        item { Block("Biblioteca local") {
                            Text("Tus videos generados se guardan automáticamente en el almacenamiento privado de FrutiToons Auto y permanecen disponibles en este teléfono.", color = Muted)
                            Text("Espacio utilizado: ${formatBytes(localVideos.sumOf { it.length() })} · ${localVideos.size} videos", color = Mint, fontSize = 12.sp)
                            Button(onClick = { importVideo.launch(arrayOf("video/mp4", "video/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.FileDownload, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Importar otro MP4 (opcional)")
                            }
                            Text("Los videos creados desde Estudio Viral y 3D Studio aparecen aquí automáticamente.", color = Mint, fontSize = 12.sp)
                        } }
                        if (localVideos.isEmpty()) {
                            item { Block("Todavía no hay videos guardados") {
                                Text("Cuando generes un video desde Estudio Viral o 3D Studio, aparecerá aquí automáticamente.", color = Muted)
                            } }
                        } else {
                            items(localVideos, key = { it.name }) { file ->
                                Block(file.name.substringAfter('-')) {
                                    Text("${formatBytes(file.length())} · ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(file.lastModified()))}", color = Muted, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.provider", file)
                                            activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                        }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text("Reproducir") }
                                        OutlinedButton(onClick = { file.delete(); refreshVideos() }) {
                                            Icon(Icons.Default.Delete, null); Text("Eliminar")
                                        }
                                    }
                                }
                            }
                        }
                        importMessage?.let { message -> item { Text(message, color = Mint, fontSize = 12.sp) } }
                    }
                    4 -> {
                        item { Block("Cuentas y plataformas") {
                            Text("Las conexiones sociales todavía no están activadas. Se configurarán con OAuth en el servidor; nunca guardaremos claves privadas dentro del APK.", color = Muted)
                            listOf("YouTube Shorts", "TikTok", "Facebook Reels").forEach { network ->
                                Text("$network · Pendiente de autorización de la plataforma", color = Muted, fontSize = 12.sp)
                            }
                        } }
                        item { Block("Presupuesto") {
                            OutlinedTextField(daily, { daily = it }, label = { Text("Tope diario (USD)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(monthly, { monthly = it }, label = { Text("Tope mensual (USD)") }, modifier = Modifier.fillMaxWidth())
                            Text("El renderizado remoto utiliza el worker configurado para tu cuenta y respeta los límites del servidor.", color = Muted, fontSize = 12.sp)
                        } }
                        item { Block("Formato de video") {
                            Text("Vertical 9:16 · 1080 × 1920 · 60–90 segundos", color = Muted)
                            Text("Los MP4 generados se guardan en el almacenamiento privado de la app.", color = Muted)
                        } }
                        item { Block("Privacidad") {
                            Text("Los videos locales permanecen en el almacenamiento privado de FrutiToons Auto. Al desinstalar la app, Android elimina esos archivos.", color = Mint)
                        } }
                    }
                }
                item { Spacer(Modifier.height(18.dp)); Text("Lizh4ck Videos · versión 0.8.0", color = Muted, fontSize = 11.sp) }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.getDefault(), "%.1f MB", mb)
}

@Composable
private fun Metric(title: String, value: String, hint: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = Muted, fontSize = 11.sp)
            Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(hint, color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
internal fun Block(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}

private fun isMp4Container(file: File): Boolean {
    if (file.length() < 12) return false
    return file.inputStream().use { input ->
        val header = ByteArray(12)
        if (input.read(header) != header.size) false
        else String(header, 4, 4, Charsets.US_ASCII) == "ftyp"
    }
}

private fun sha256(file: File): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}


private data class CloudEpisode(val name: String, val topic: String, val videoUrl: String, val size: Long)

@Composable
private fun FrutinovelaCloudLibrary(
    activity: MainActivity,
    modifier: Modifier = Modifier,
    session: SupabaseSession?,
    onSessionChange: (SupabaseSession?) -> Unit
) {
    if (session == null) {
        SupabaseAuthPanel(activity) { onSessionChange(it) }
        return
    }

    val apiBase = "https://dpaktzjyztailwbbiste.supabase.co/functions/v1/motion3d-api"
    var episodes by remember { mutableStateOf<List<CloudEpisode>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Tu sesión está protegida. Sincroniza para consultar los capítulos.") }
    val scope = rememberCoroutineScope()

    fun requestEpisodes(accessToken: String): List<CloudEpisode> {
        val url = URL(apiBase.trimEnd('/') + "/api/episodes")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            check(code in 200..299) {
                if (code == 401) "Tu sesión no es válida. Inicia sesión de nuevo."
                else "No se pudo consultar la biblioteca (HTTP $code)."
            }
            val array = org.json.JSONObject(body).optJSONArray("episodes") ?: JSONArray()
            return (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                CloudEpisode(item.optString("name"), item.optString("topic"), item.optString("videoUrl"), item.optLong("size"))
                    .takeIf { it.name.isNotBlank() && it.videoUrl.startsWith("https://") }
            }
        } finally { connection.disconnect() }
    }

    fun downloadEpisode(episode: CloudEpisode): File {
        val folder = File(activity.filesDir, "videos").apply { mkdirs() }
        val safe = episode.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destination = File(folder, safe)
        if (destination.exists() && destination.length() > 0) return destination
        val temporary = File(folder, ".$safe.part")
        val connection = (URL(episode.videoUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 120000
        }
        try {
            check(connection.responseCode in 200..299) { "Descarga HTTP ${connection.responseCode}" }
            connection.inputStream.use { input -> temporary.outputStream().use { output -> input.copyTo(output) } }
            check(isMp4Container(temporary)) { "El episodio descargado no es un MP4 válido." }
            if (destination.exists()) destination.delete()
            check(temporary.renameTo(destination)) { "No se pudo guardar el episodio." }
            return destination
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    Block("Frutinovelas automáticas · biblioteca segura") {
        Text("Sesión iniciada. El catálogo requiere una cuenta Supabase y los MP4 se descargan mediante enlaces firmados temporales.", color = Muted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Acceso protegido", color = Mint, modifier = Modifier.weight(1f), fontSize = 12.sp)
            TextButton(onClick = {
                clearSupabaseSession(activity)
                onSessionChange(null)
                episodes = emptyList()
                message = "Sesión cerrada."
            }) { Text("Cerrar sesión") }
        }
        Button(onClick = {
            scope.launch {
                busy = true
                message = "Consultando capítulos..."
                try {
                    val fresh = withContext(Dispatchers.IO) { refreshSupabaseSession(activity, session) }
                    onSessionChange(fresh)
                    val found = withContext(Dispatchers.IO) { requestEpisodes(fresh.accessToken) }
                    episodes = found
                    message = "Se encontraron ${found.size} frutinovelas en la nube."
                } catch (error: Exception) {
                    val detail = error.localizedMessage ?: "error"
                    if (detail.contains("sesión", true) || detail.contains("token", true) || detail.contains("401")) {
                        clearSupabaseSession(activity)
                        onSessionChange(null)
                    }
                    message = "No se pudo sincronizar: $detail"
                } finally { busy = false }
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.CloudSync, null)
            Spacer(Modifier.width(8.dp)); Text("Sincronizar frutinovelas")
        }
        Text(message, color = Mint, fontSize = 12.sp)
        episodes.forEach { episode ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(episode.topic, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(episode.name, color = Muted, fontSize = 10.sp)
                }
                OutlinedButton(onClick = {
                    scope.launch {
                        busy = true
                        message = "Descargando ${episode.topic}..."
                        try {
                            val saved = withContext(Dispatchers.IO) { downloadEpisode(episode) }
                            message = "Guardado: ${saved.name}"
                        } catch (error: Exception) {
                            message = "Error al descargar: ${error.localizedMessage ?: "error"}"
                        } finally { busy = false }
                    }
                }, enabled = !busy) { Icon(Icons.Default.Download, null); Text("Guardar") }
            }
        }
    }
}
