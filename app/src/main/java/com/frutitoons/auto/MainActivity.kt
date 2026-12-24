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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

internal val Bg = Color(0xFF0D0A14)
internal val Surface = Color(0xFF1B1426)
internal val Mint = Color(0xFFEC4899)
internal val Gold = Color(0xFFF5C518)
internal val Muted = Color(0xFFB8AEC9)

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
    var filtroElenco by remember { mutableStateOf("Todos") }
    val prefsVestimenta = remember { activity.getSharedPreferences("vestimenta_elenco", android.content.Context.MODE_PRIVATE) }
    var vestimentaPorPersonaje by remember {
        mutableStateOf(
            elencoLiz.associate { personaje ->
                personaje.nombre to (prefsVestimenta.getString(personaje.nombre, null) ?: personaje.vestimentaBase)
            }
        )
    }
    fun cambiarVestimenta(nombre: String, vestimenta: String) {
        vestimentaPorPersonaje = vestimentaPorPersonaje + (nombre to vestimenta)
        prefsVestimenta.edit().putString(nombre, vestimenta).apply()
    }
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
                listOf("Inicio", "Crear", "Elenco", "Videos", "Ajustes").forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(listOf(Icons.Default.Home, Icons.Default.AddCircle, Icons.Default.Groups, Icons.Default.Movie, Icons.Default.Settings)[i], null) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Mint, indicatorColor = Color(0xFF3B1530), selectedTextColor = Mint)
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
                    Text("👑 Liz Videos", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(listOf("¡Hola! ¿Qué video viral creamos hoy?", "Estudio Viral", "Tu elenco", "Videos guardados en el teléfono", "Configuración y cuentas")[tab],
                        color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text(when (tab) { 1 -> "Idea, gancho, escenas y publicación en 4 pasos"; 2 -> "Toca un personaje y crea su próximo capítulo"; else -> "Crea · Edita · Haz viral" }, color = Muted, fontSize = 13.sp)
                }
                when (tab) {
                    0 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Metric("Videos locales", localVideos.size.toString(), "guardados en este teléfono", Modifier.weight(1f))
                                Metric("Motor de render", "3D", "procesamiento remoto", Modifier.weight(1f))
                            }
                        }

                        item {
                            Button(
                                onClick = { tab = 1 },
                                modifier = Modifier.fillMaxWidth().height(72.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Mint)
                            ) {
                                Icon(Icons.Default.PlayCircle, null, Modifier.size(34.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Crear video viral", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text("IA · Guion + video en minutos", fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                        item { Text("Formatos virales", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(viralTemplates) { formato ->
                                    Card(
                                        modifier = Modifier.width(118.dp).clickable {
                                            ideaParaCrear = formato.title; tab = 1
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = Surface)
                                    ) {
                                        Column(
                                            Modifier.background(Brush.verticalGradient(formato.colors)).padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(formato.symbol, fontSize = 34.sp)
                                            Text(formato.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, minLines = 2)
                                            Text("${formato.seconds} s", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        item { Text("Tu elenco 👑", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(elencoLiz) { personaje ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable {
                                            idea = "${personaje.nombre} con vestimenta de ${vestimentaPorPersonaje[personaje.nombre]?.lowercase()} descubre un secreto que cambia todo"
                                            ideaParaCrear = idea; tab = 1
                                        }
                                    ) {
                                        Box(
                                            Modifier.size(68.dp).clip(CircleShape)
                                                .background(Brush.verticalGradient(listOf(Mint, Gold))),
                                            contentAlignment = Alignment.Center
                                        ) { Text(personaje.emoji, fontSize = 34.sp) }
                                        Text(personaje.nombre, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(personaje.rol, color = Muted, fontSize = 10.sp)
                                        Text(
                                            vestimentasLiz.firstOrNull { it.nombre == vestimentaPorPersonaje[personaje.nombre] }?.let { "${it.emoji} ${it.nombre}" } ?: "",
                                            color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        item { Block("Tu próximo video 🎬") {
                            Text("Modo manual: ningún video se crea solo. Tú escribes la idea, revisas el guion y confirmas «Crear este video ahora».", color = Muted)
                            Text("Videos en este teléfono: ${localVideos.size}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Button(onClick = { tab = 3 }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Ver mis videos")
                            }
                        } }
                        item { Block("Idea viral del día 💡") {
                            val ideaHoy = ideasDelDia[(java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)) % ideasDelDia.size]
                            Text(ideaHoy, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Button(onClick = { idea = ideaHoy; ideaParaCrear = ideaHoy; tab = 1 }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Crear con esta idea")
                            }
                        } }
                        item { Block("Crear desde una idea") {
                            Text("Escribe un tema o una idea y la app elige el formato, arma el gancho y el guion por escenas, listo para exportar tu video.", color = Muted)
                            OutlinedTextField(
                                value = idea, onValueChange = { idea = it },
                                label = { Text("Tu tema o idea") },
                                placeholder = { Text("Ej. Fresa descubre el secreto de Aguacate") },
                                modifier = Modifier.fillMaxWidth(), minLines = 2
                            )
                            listOf("Truco con cáscaras de huevo", "Mi planta me regaña", "Propuesta de matrimonio sorpresa").forEach { ejemplo ->
                                OutlinedButton(onClick = { idea = ejemplo }, modifier = Modifier.fillMaxWidth()) {
                                    Text(ejemplo, fontSize = 12.sp)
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
                        item { Block("Elencos nuevos") { CrearConElencoV23(activity) } }
                        item { ViralStudio(activity, Modifier.fillMaxWidth(), ideaParaCrear) }
                        item { Block("Escenas 3D") {
                            Text("Motor Three.js con plantillas del taller 3D para escenas especiales.", color = Muted)
                        } }
                        item { Motion3DStudio(activity, Modifier.fillMaxWidth()) }
                    }
                    2 -> {
                        item { Block("Vestimenta según el video 👗") {
                            Text("Escribe el tema y te sugiero la vestimenta; o cámbiala personaje por personaje. Tu elección se guarda en el teléfono.", color = Muted)
                            OutlinedTextField(
                                value = idea, onValueChange = { idea = it },
                                label = { Text("Tema del video") },
                                placeholder = { Text("Ej. Boda en la playa, juicio en la oficina…") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            val sugerida = sugerirVestimenta(idea)
                            Text("Sugerida para ese tema: ${sugerida.emoji} ${sugerida.nombre} — ${sugerida.cuando}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Button(
                                onClick = { elencoLiz.forEach { cambiarVestimenta(it.nombre, sugerida.nombre) } },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Aplicar ${sugerida.nombre} a todo el elenco") }
                        } }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("Todos") + elencoLiz.map { it.categoria }.distinct()) { categoria ->
                                    Button(
                                        onClick = { filtroElenco = categoria },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (filtroElenco == categoria) Mint else Surface
                                        )
                                    ) { Text(categoria, color = Color.White, fontSize = 12.sp) }
                                }
                            }
                        }
                        items(elencoLiz.filter { filtroElenco == "Todos" || it.categoria == filtroElenco }) { personaje ->
                            Block("${personaje.emoji} ${personaje.nombre} · ${personaje.rol}") {
                                Text("${personaje.categoria} · ${personaje.descripcion}", color = Muted)
                                Text("Vestimenta actual: ${vestimentaPorPersonaje[personaje.nombre]}", color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(vestimentasLiz) { vestimenta ->
                                        Button(
                                            onClick = { cambiarVestimenta(personaje.nombre, vestimenta.nombre) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (vestimentaPorPersonaje[personaje.nombre] == vestimenta.nombre) Mint else Surface
                                            )
                                        ) { Text("${vestimenta.emoji} ${vestimenta.nombre}", color = Color.White, fontSize = 12.sp) }
                                    }
                                }
                                Button(onClick = {
                                    idea = "${personaje.nombre} con vestimenta de ${vestimentaPorPersonaje[personaje.nombre]?.lowercase()} protagoniza: ${idea.ifBlank { "descubre un secreto que cambia todo" }}"
                                    ideaParaCrear = idea; tab = 1
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp))
                                    Text("Crear video con ${personaje.nombre}")
                                }
                            }
                        }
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
                item { Spacer(Modifier.height(18.dp)); Text("Lizh4ck Videos · versión 2.1.0", color = Muted, fontSize = 11.sp) }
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


internal data class PersonajeLiz(
    val nombre: String, val emoji: String, val rol: String, val descripcion: String,
    val categoria: String = "Frutinovela", val vestimentaBase: String = "Gala"
)

internal data class VestimentaLiz(val nombre: String, val emoji: String, val cuando: String)

internal val vestimentasLiz = listOf(
    VestimentaLiz("Gala", "👑", "mansión, herencia, premios y drama elegante"),
    VestimentaLiz("Casual actual", "👕", "calle, casa, escuela y vida diaria"),
    VestimentaLiz("Fiesta", "🎉", "cumpleaños, antro, celebración y baile"),
    VestimentaLiz("Playa", "🏖️", "vacaciones, mar, alberca y verano"),
    VestimentaLiz("Oficina", "💼", "trabajo, negocios, juicio y abogados"),
    VestimentaLiz("Deporte", "🏃", "ejercicio, fútbol, reto y competencia"),
    VestimentaLiz("Chef", "👨‍🍳", "cocina, recetas, restaurante y trucos de comida"),
    VestimentaLiz("Detective", "🕵️", "misterio, crimen, pistas e investigación"),
    VestimentaLiz("Boda", "💍", "propuesta, matrimonio, romance y altar"),
    VestimentaLiz("Invierno", "🧣", "frío, nieve, Navidad y Año Nuevo"),
    VestimentaLiz("Científico", "🧪", "experimentos, datos curiosos y trucos caseros"),
    VestimentaLiz("Héroe", "🦸", "aventura, rescate, cuento y fantasía"),
    VestimentaLiz("Barrio", "🧢", "calle, barrio, chaka, malandro y pleito de esquina"),
    VestimentaLiz("Patrón", "🤠", "narco de novela, rancho, sicario y poder"),
    VestimentaLiz("Infantil", "🧸", "niños, pijama, escuela y cuentos dulces"),
    VestimentaLiz("Bloque", "🧱", "modo bloque tipo Roblox: avatar cuadrado y mundo de cubos"),
    VestimentaLiz("Princesa", "👸", "reino, castillo, cuento de hadas y corona"),
    VestimentaLiz("Pirata", "🏴‍☠️", "mar, tesoro, barco y aventura"),
    VestimentaLiz("Vaquero", "🐴", "rancho, oeste, caballo y pueblo"),
    VestimentaLiz("Astronauta", "🚀", "espacio, luna, cohete y planetas"),
    VestimentaLiz("Doctor", "🩺", "hospital, clínica, enfermo y urgencias"),
    VestimentaLiz("Policía", "🚓", "patrulla, arresto, persecución y ley"),
    VestimentaLiz("Músico", "🎤", "concierto, banda, reguetón y escenario")
)

internal fun sugerirVestimenta(tema: String): VestimentaLiz {
    val t = tema.lowercase()
    fun tiene(vararg palabras: String) = palabras.any { it in t }
    val nombre = when {
        tiene("boda", "casar", "matrimonio", "propuesta", "altar", "novia", "novio") -> "Boda"
        tiene("playa", "mar", "alberca", "vacaciones", "verano", "arena") -> "Playa"
        tiene("oficina", "trabajo", "juicio", "abogado", "negocio", "empresa", "jefe") -> "Oficina"
        tiene("fútbol", "futbol", "deporte", "ejercicio", "gym", "correr", "partido", "reto") -> "Deporte"
        tiene("cocina", "receta", "restaurante", "chef", "comida", "arroz", "sartén", "sarten") -> "Chef"
        tiene("misterio", "crimen", "detective", "pista", "robo", "asesino", "investiga") -> "Detective"
        tiene("navidad", "nieve", "frío", "frio", "invierno", "año nuevo") -> "Invierno"
        tiene("ciencia", "experimento", "dato", "truco", "cáscara", "cascara", "laboratorio") -> "Científico"
        tiene("fiesta", "cumpleaños", "baile", "antro", "celebración", "celebracion") -> "Fiesta"
        tiene("roblox", "bloque", "avatar", "noob", "cubos", "videojuego") -> "Bloque"
        tiene("narco", "sicario", "patrón", "patron", "cártel", "cartel", "mafia") -> "Patrón"
        tiene("barrio", "chaka", "malandro", "esquina", "callejero", "pleito") -> "Barrio"
        tiene("niño", "niña", "infantil", "pijama", "bebé", "bebe", "escuela") -> "Infantil"
        tiene("héroe", "heroe", "rescate", "aventura", "cuento", "magia", "dragón", "dragon") -> "Héroe"
        tiene("princesa", "reino", "castillo", "corona", "hada") -> "Princesa"
        tiene("pirata", "tesoro", "barco", "capitán", "capitan") -> "Pirata"
        tiene("vaquero", "rancho", "caballo", "oeste", "pueblo") -> "Vaquero"
        tiene("espacio", "luna", "cohete", "planeta", "astronauta", "estrella") -> "Astronauta"
        tiene("hospital", "doctor", "clínica", "clinica", "enfermo", "urgencias") -> "Doctor"
        tiene("policía", "policia", "patrulla", "arresto", "persecución", "persecucion") -> "Policía"
        tiene("concierto", "banda", "reguetón", "regueton", "cantante", "escenario") -> "Músico"
        tiene("mansión", "mansion", "herencia", "gala", "premio", "millonaria") -> "Gala"
        else -> "Casual actual"
    }
    return vestimentasLiz.first { it.nombre == nombre }
}

internal val elencoFrutinovelaLiz = listOf(
    PersonajeLiz("Fresa", "🍓", "Protagonista", "La heredera de la mansión: dulce, valiente y con un secreto familiar."),
    PersonajeLiz("Aguacate", "🥑", "Galán", "Elegante y culpable: siempre esconde algo detrás de su traje."),
    PersonajeLiz("Pitaya", "🐉", "Villana", "Altiva y calculadora: quiere la herencia cueste lo que cueste."),
    PersonajeLiz("Uva", "🍇", "Villana elegante", "Sofisticada y peligrosa: su sonrisa nunca dice toda la verdad."),
    PersonajeLiz("Mango", "🥭", "Coqueto", "Encantador y oportunista: aparece cuando hay dinero o amor."),
    PersonajeLiz("Piña", "🍍", "Millonaria", "Empresaria poderosa que quiere comprar la juguería."),
    PersonajeLiz("Zanahoria", "🥕", "La sensible", "Llora fácil, pero es la única que dice la verdad."),
    PersonajeLiz("Manzana", "🍎", "La dulce", "Buena amiga, mala para guardar secretos."),
    PersonajeLiz("Calabaza", "🎃", "La matriarca", "La abuela sabia que conoce todos los secretos de la mansión."),
    PersonajeLiz("Naranja", "🍊", "El enojón", "Explota rápido y se arrepiente en el siguiente capítulo."),
    PersonajeLiz("Pepino", "🥒", "El sorprendido", "Siempre llega justo cuando pasa lo peor."),
    PersonajeLiz("Tomate", "🍅", "El preocupado", "Nervioso crónico: su cara lo delata todo."),
    PersonajeLiz("Limón", "🍋", "El serio", "Abogado de la familia: trae los papeles y las malas noticias."),
    PersonajeLiz("Elote", "🌽", "El alegre", "El alivio cómico que sin querer revela la pista clave.")
)

internal val ideasDelDia = listOf(
    "Fresa encuentra una carta escondida en la mansión",
    "Mi planta me regaña por regarla de más",
    "Truco con cáscaras de huevo que parece magia",
    "Propuesta de matrimonio interrumpida por un secreto",
    "Un cuento donde el lobo pide perdón",
    "Stickman que pierde todo por un botón",
    "Pitaya finge ser la heredera verdadera",
    "El arroz me explica por qué queda pegajoso",
    "Dato curioso: tu cocina esconde un laboratorio",
    "Uva y Mango planean quedarse con la juguería",
    "Historia en bucle: el mensaje que llega dos veces",
    "Top 3 errores que arruinan tus plantas",
    "La abuela Calabaza revela quién es el verdadero heredero",
    "Novela romántica: acepta casarte conmigo… o no",
    "Señorita Ladra ladra cuando el novio miente",
    "Mi gata influencer me despide como humano",
    "Terror: la muñeca apareció en otra silla",
    "Reto: no parpadees en 30 segundos",
    "Chisme de barrio: la vecina y el video del celular",
    "Glow up de la Zapatilla para la fiesta",
    "El Espejo dice la verdad de las 6 a. m.",
    "El Taco opina de la pizza con piña"
)

internal val elencoExtraLiz = listOf(
    PersonajeLiz("Orquídea", "🌸", "La dramática", "Planta elegante que regaña a quien la riega mal.", "Planta u objeto que habla", "Gala"),
    PersonajeLiz("Cactus", "🌵", "El gruñón", "No quiere abrazos ni mucha agua: consejos secos y directos.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Arroz", "🍚", "El pegajoso", "Explica por qué queda pegajoso y cómo soltarlo.", "Planta u objeto que habla", "Chef"),
    PersonajeLiz("Sartén", "🍳", "La quejumbrosa", "Se queja del fuego alto y del aceite equivocado.", "Planta u objeto que habla", "Chef"),
    PersonajeLiz("Refrigerador", "🧊", "El chismoso", "Sabe todo lo que guardas y lo que ya caducó.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Lobo", "🐺", "El reformado", "Quiere pedir perdón, pero nadie le cree.", "Cuento animado", "Héroe"),
    PersonajeLiz("Conejo", "🐰", "El veloz", "Siempre llega primero y siempre se equivoca.", "Cuento animado", "Deporte"),
    PersonajeLiz("Tortuga", "🐢", "La sabia", "Lenta, paciente y con la lección final.", "Cuento animado", "Casual actual"),
    PersonajeLiz("Zorro", "🦊", "El astuto", "Su plan perfecto siempre tiene una trampa.", "Cuento animado", "Detective"),
    PersonajeLiz("Palito", "🚶", "El desafortunado", "Stickman al que todo le sale mal por un botón.", "Historia stickman", "Casual actual"),
    PersonajeLiz("Palita", "💃", "La decidida", "Stickwoman que resuelve lo que Palito rompe.", "Historia stickman", "Fiesta"),
    PersonajeLiz("Profe Dato", "🧪", "El científico", "Explica el truco casero con ciencia en una frase.", "Dato curioso", "Científico"),
    PersonajeLiz("Huevo", "🥚", "El frágil", "Su cáscara esconde el truco del capítulo.", "Dato curioso", "Científico"),
    PersonajeLiz("Valentina", "💃", "La enamorada", "Romántica intensa: ama, duda y confronta.", "Novela romántica", "Boda"),
    PersonajeLiz("Mauricio", "🕺", "El culpable", "Siempre llega tarde con una explicación peor.", "Novela romántica", "Oficina"),
    PersonajeLiz("Rival", "😏", "La tercera en discordia", "Aparece justo en la propuesta de matrimonio.", "Novela romántica", "Fiesta")
)


internal val elencoExtra2Liz = listOf(
    // Más frutas de frutinovela
    PersonajeLiz("Sandía", "🍉", "La generosa", "Grande, dulce y con la casa siempre llena de visitas.", "Frutinovela", "Fiesta"),
    PersonajeLiz("Plátano", "🍌", "El resbaloso", "Siempre se cae justo cuando iba a decir la verdad.", "Frutinovela", "Casual actual"),
    PersonajeLiz("Coco", "🥥", "El duro", "Por fuera piedra, por dentro agua dulce: no llora en público.", "Frutinovela", "Playa"),
    PersonajeLiz("Cereza", "🍒", "Las gemelas", "Dos hermanas inseparables que se hacen pasar una por otra.", "Frutinovela", "Fiesta"),
    PersonajeLiz("Kiwi", "🥝", "El tímido", "Peludo y callado: guarda el secreto más grande.", "Frutinovela", "Casual actual"),
    PersonajeLiz("Durazno", "🍑", "La coqueta", "Suave, dulce y peligrosa para los galanes.", "Frutinovela", "Gala"),
    PersonajeLiz("Pera", "🍐", "La elegante", "Fina y sarcástica: critica todo con una sonrisa.", "Frutinovela", "Gala"),
    PersonajeLiz("Granada", "🍎", "La explosiva", "Guarda mil secretos rojos y estalla en el peor momento.", "Frutinovela", "Gala"),
    PersonajeLiz("Melón", "🍈", "El bonachón", "Redondo, alegre y el mejor amigo de todos.", "Frutinovela", "Casual actual"),
    PersonajeLiz("Papaya", "🧡", "La tropical", "Llega del calor con noticias que queman.", "Frutinovela", "Playa"),
    PersonajeLiz("Guayaba", "🍈", "La del pueblo", "Sencilla y directa: dice lo que la mansión calla.", "Frutinovela", "Casual actual"),
    PersonajeLiz("Chile", "🌶️", "El picante", "Explota con una palabra y quema a quien se acerque.", "Frutinovela", "Barrio"),
    // Frutas de barrio peligrosas
    PersonajeLiz("Plátano Chaka", "🍌", "El de la esquina", "Gorra, cadena y respeto en la cuadra: nadie lo mueve.", "Barrio peligroso", "Barrio"),
    PersonajeLiz("Limón Sicario", "🍋", "El frío", "Ácido y silencioso: aparece, cobra y desaparece.", "Barrio peligroso", "Patrón"),
    PersonajeLiz("Coco Patrón", "🥥", "El jefe", "Manda en el barrio desde su silla de plástico.", "Barrio peligroso", "Patrón"),
    PersonajeLiz("Chile Bravo", "🌶️", "El bravo", "Busca pleito por deporte y nunca pierde en su calle.", "Barrio peligroso", "Barrio"),
    PersonajeLiz("Cebolla del Barrio", "🧅", "La que hace llorar", "Capas y capas de secretos: quien la pela, llora.", "Barrio peligroso", "Barrio"),
    PersonajeLiz("Ajo Malandro", "🧄", "El escurridizo", "Nadie lo atrapa: huele el peligro antes que todos.", "Barrio peligroso", "Barrio"),
    PersonajeLiz("Sandía Narca", "🍉", "La patrona", "Reina del mercado y de la plaza: su palabra es ley.", "Barrio peligroso", "Patrón"),
    PersonajeLiz("Piña de la Plaza", "🍍", "La comerciante dura", "Controla los puestos y cobra piso en piñas.", "Barrio peligroso", "Patrón"),
    PersonajeLiz("Mango Pollero", "🥭", "El que cruza", "Conoce todos los caminos y cobra por pasar.", "Barrio peligroso", "Vaquero"),
    PersonajeLiz("Uva de la Banda", "🍇", "La de la banda", "Nunca anda sola: su racimo la respalda siempre.", "Barrio peligroso", "Barrio"),
    // Infantiles
    PersonajeLiz("Osito", "🧸", "El tierno", "Abrazos, miel y siestas: el amigo de todos.", "Infantil", "Infantil"),
    PersonajeLiz("Gatito", "🐱", "El curioso", "Se mete en cajas, cajones y problemas chiquitos.", "Infantil", "Infantil"),
    PersonajeLiz("Perrito", "🐶", "El fiel", "Corre, ladra y siempre vuelve con su niño.", "Infantil", "Infantil"),
    PersonajeLiz("Pollito", "🐤", "El chiquito", "Pía por todo y se pierde en el patio.", "Infantil", "Infantil"),
    PersonajeLiz("Unicornio", "🦄", "El mágico", "Arcoíris, brillo y deseos para niños buenos.", "Infantil", "Princesa"),
    PersonajeLiz("Dino Bebé", "🦕", "El grandote dulce", "Enorme por fuera, bebé por dentro.", "Infantil", "Infantil"),
    PersonajeLiz("Robotito", "🤖", "El inventor", "Arma juguetes y aprende emociones.", "Infantil", "Astronauta"),
    PersonajeLiz("Hadita", "🧚", "La de los deseos", "Polvo de hadas y travesuras buenas.", "Infantil", "Princesa"),
    PersonajeLiz("Cerdito", "🐷", "El comelón", "Lodo, manzanas y risas en la granja.", "Infantil", "Vaquero"),
    PersonajeLiz("Pingüino", "🐧", "El bailarín", "Resbala, gira y baila en el hielo.", "Infantil", "Invierno"),
    // Modo bloque tipo Roblox
    PersonajeLiz("Noob Bloque", "🟨", "El nuevo", "Avatar amarillo recién llegado: todo le sale chueco.", "Modo bloque", "Bloque"),
    PersonajeLiz("Pro Bloque", "🧱", "El experto", "Construye mansiones de cubos en minutos.", "Modo bloque", "Bloque"),
    PersonajeLiz("Reina Bloque", "👑", "La reina del servidor", "Corona cuadrada y castillo de bloques rosas.", "Modo bloque", "Princesa"),
    PersonajeLiz("Constructor", "🏗️", "El arquitecto", "Levanta ciudades enteras bloque por bloque.", "Modo bloque", "Bloque"),
    PersonajeLiz("Hacker Bloque", "💻", "El misterioso", "Aparece en servidores ajenos y deja pistas.", "Modo bloque", "Detective"),
    PersonajeLiz("Zombie Bloque", "🧟", "El de la noche", "Sale cuando el servidor se apaga.", "Modo bloque", "Bloque"),
    PersonajeLiz("Policía Bloque", "🚓", "El de la ley", "Persigue ladrones de cubos por la ciudad.", "Modo bloque", "Policía"),
    PersonajeLiz("Millonaria Bloque", "💎", "La rica", "Mansión, carros y diamantes de bloque.", "Modo bloque", "Gala"),
    // Ampliar los demás mundos
    PersonajeLiz("Suculenta", "🪴", "La independiente", "Casi no pide agua y juzga a las demás plantas.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Licuadora", "🥤", "La escandalosa", "Grita cada mañana y mezcla todos los chismes.", "Planta u objeto que habla", "Chef"),
    PersonajeLiz("Televisión", "📺", "La chismosa", "Sabe las novelas, las noticias y tus secretos.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Búho", "🦉", "El sabio", "Ve de noche lo que nadie ve de día.", "Cuento animado", "Detective"),
    PersonajeLiz("Dragón", "🐲", "El gruñón bueno", "Escupe fuego cuando se enoja, pero cuida el reino.", "Cuento animado", "Héroe"),
    PersonajeLiz("Palito Jefe", "👔", "El jefe", "Stickman con corbata que manda y se equivoca.", "Historia stickman", "Oficina"),
    PersonajeLiz("Palita Doctora", "🩺", "La doctora", "Cura a Palito cada capítulo.", "Historia stickman", "Doctor"),
    PersonajeLiz("Volcán", "🌋", "El explosivo", "Dato curioso con lava de colores.", "Dato curioso", "Científico"),
    PersonajeLiz("Imán", "🧲", "El pegajoso", "Atrae metales y problemas.", "Dato curioso", "Científico"),
    PersonajeLiz("Suegra", "👵", "La suegra", "Llega sin avisar y opina de todo.", "Novela romántica", "Gala"),
    PersonajeLiz("Ex", "📱", "El ex", "Manda mensaje justo el día de la boda.", "Novela romántica", "Casual actual")
)


internal val elencoExtra3Liz = listOf(
    // Planta u objeto que habla (ampliado)
    PersonajeLiz("Menta", "🌿", "La fresca", "Consejos de frescura y de no ahogarla en agua.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Girasol", "🌻", "El optimista", "Sigue al sol y regaña a quien vive en la sombra.", "Planta u objeto que habla", "Fiesta"),
    PersonajeLiz("Lavadora", "🫧", "La quejumbrosa", "Se queja de la ropa sucia y del detergente barato.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Cafetera", "☕", "La madrugadora", "Despierta a todos y sabe quién no durmió.", "Planta u objeto que habla", "Chef"),
    PersonajeLiz("Espejo", "🪞", "El honesto", "Dice la verdad que nadie quiere oír en la mañana.", "Planta u objeto que habla", "Gala"),
    PersonajeLiz("Celular", "📱", "El adicto", "Sabe tus secretos, tus chats y tu batería en 1%.", "Planta u objeto que habla", "Casual actual"),
    PersonajeLiz("Zapatilla", "👠", "La diva", "Tacón alto, actitud alta: camina como pasarela.", "Planta u objeto que habla", "Gala"),
    PersonajeLiz("Taco", "🌮", "El sabroso", "Orgullo mexicano que opina de todo con salsa.", "Planta u objeto que habla", "Chef"),
    PersonajeLiz("Pizza", "🍕", "La popular", "Todos la quieren, nadie la comparte.", "Planta u objeto que habla", "Fiesta"),
    PersonajeLiz("Hamburguesa", "🍔", "La antojadiza", "Capas de sabor y capas de chisme.", "Planta u objeto que habla", "Casual actual"),
    // Cuento animado (ampliado)
    PersonajeLiz("Caperucita", "🧺", "La valiente", "Canasta en mano, sin miedo al bosque.", "Cuento animado", "Princesa"),
    PersonajeLiz("Bruja", "🧙‍♀️", "La hechicera", "Pociones, risas y un gato que la juzga.", "Cuento animado", "Héroe"),
    PersonajeLiz("Príncipe", "🤴", "El despistado", "Busca princesa pero se pierde en su castillo.", "Cuento animado", "Princesa"),
    PersonajeLiz("Sirena", "🧜‍♀️", "La cantante", "Canta bajo el mar y cobra en conchas.", "Cuento animado", "Playa"),
    PersonajeLiz("Pirata Capitán", "🏴‍☠️", "El capitán", "Mapa, tesoro y un loro que lo corrige.", "Cuento animado", "Pirata"),
    PersonajeLiz("Hada Madrina", "🪄", "La madrina", "Cumple deseos pero con letra chica.", "Cuento animado", "Princesa"),
    // Historia stickman (ampliado)
    PersonajeLiz("Palito Bebé", "👶", "El bebé", "Gateando hacia el peligro en cada capítulo.", "Historia stickman", "Infantil"),
    PersonajeLiz("Palito Abuelo", "👴", "El abuelo", "Bastón, consejos y siestas en el peor momento.", "Historia stickman", "Casual actual"),
    PersonajeLiz("Palita Chef", "👩‍🍳", "La chef", "Cocina desastres que saben a gloria.", "Historia stickman", "Chef"),
    PersonajeLiz("Palito Policía", "👮", "El policía", "Persigue a Palito por toda la pantalla.", "Historia stickman", "Policía"),
    PersonajeLiz("Palito Superhéroe", "🦸", "El héroe", "Capa de papel y poderes de cartón.", "Historia stickman", "Héroe"),
    // Dato curioso (ampliado)
    PersonajeLiz("Cerebro", "🧠", "El genio", "Explica tu mente con ejemplos que duelen.", "Dato curioso", "Científico"),
    PersonajeLiz("Sol", "☀️", "El estrella", "Datos del espacio con ego de estrella.", "Dato curioso", "Astronauta"),
    PersonajeLiz("Luna", "🌙", "La misteriosa", "Secretos nocturnos y mareas explicadas.", "Dato curioso", "Astronauta"),
    PersonajeLiz("Agua", "💧", "La viajera", "Ha estado en dinosaurios, nubes y en tu vaso.", "Dato curioso", "Científico"),
    PersonajeLiz("Fuego", "🔥", "El intenso", "Quema mitos y enciende datos.", "Dato curioso", "Científico"),
    PersonajeLiz("Reloj", "⏰", "El puntual", "El tiempo explicado sin perder un segundo.", "Dato curioso", "Oficina"),
    // Novela romántica (ampliado)
    PersonajeLiz("Galán Rico", "🤵", "El millonario", "Traje, helicóptero y un pasado oscuro.", "Novela romántica", "Gala"),
    PersonajeLiz("Secretaria", "💼", "La enamorada secreta", "Sabe todo del jefe, menos si la ama.", "Novela romántica", "Oficina"),
    PersonajeLiz("Mejor Amiga", "👯", "La confidente", "Consejos de amor que siempre salen mal.", "Novela romántica", "Fiesta"),
    PersonajeLiz("Vecino Guapo", "😎", "El vecino", "Se muda justo cuando ella juró no enamorarse.", "Novela romántica", "Casual actual"),
    PersonajeLiz("Novia Fugitiva", "👰", "La que huye", "Corre del altar en cada final de temporada.", "Novela romántica", "Boda"),
    // Señorita Ladra y mascotas que hablan
    PersonajeLiz("Señorita Ladra", "🐩", "La diva que ladra verdades", "Poodle elegante con moño rosa: ladra justo cuando alguien miente.", "Señorita Ladra", "Gala"),
    PersonajeLiz("Don Gruñón", "🐶", "El bulldog juez", "Juzga a todos desde su sillón, ladra poco pero fuerte.", "Señorita Ladra", "Casual actual"),
    PersonajeLiz("Gata Influencer", "🐱", "La influencer", "Millones de seguidores, cero respeto por su humano.", "Señorita Ladra", "Fiesta"),
    PersonajeLiz("Perro Callejero", "🐕", "El del barrio", "Conoce cada esquina y cada chisme de la cuadra.", "Señorita Ladra", "Barrio"),
    PersonajeLiz("Loro Chismoso", "🦜", "El que repite todo", "Repite lo que oyó en la casa, sin filtro.", "Señorita Ladra", "Fiesta"),
    PersonajeLiz("Hámster Gym", "🐹", "El fitness", "Rueda, proteína y consejos de ejercicio.", "Señorita Ladra", "Deporte"),
    // Terror y misterio
    PersonajeLiz("La Llorona Fruta", "👻", "La que llora de noche", "Se escucha en el mercado a las 3 a. m.", "Terror y misterio", "Gala"),
    PersonajeLiz("Calabaza Tenebrosa", "🎃", "La de Halloween", "Sonríe en la oscuridad y nadie la encendió.", "Terror y misterio", "Fiesta"),
    PersonajeLiz("Muñeca Antigua", "🪆", "La que parpadea", "Estaba en la caja… ahora está en la silla.", "Terror y misterio", "Infantil"),
    PersonajeLiz("Sombra", "🌑", "La que sigue", "Aparece en cada video, un paso más cerca.", "Terror y misterio", "Detective"),
    // Escuela y oficina
    PersonajeLiz("Maestra Estricta", "👩‍🏫", "La maestra", "Regla en mano y examen sorpresa los viernes.", "Escuela y oficina", "Oficina"),
    PersonajeLiz("Alumno Travieso", "🎒", "El travieso", "Siempre tiene la excusa perfecta.", "Escuela y oficina", "Infantil"),
    PersonajeLiz("Jefe Tóxico", "👔", "El jefe", "Juntas eternas y correos a las 11 p. m.", "Escuela y oficina", "Oficina"),
    PersonajeLiz("Compañera Chismosa", "☕", "La de la oficina", "Sabe quién renunció antes que Recursos Humanos.", "Escuela y oficina", "Oficina"),
    // Música y escenario
    PersonajeLiz("Reguetonero Fruta", "🎤", "El cantante", "Perreo, cadena de oro y coro pegajoso.", "Música y escenario", "Músico"),
    PersonajeLiz("Mariachi Aguacate", "🎺", "El mariachi", "Serenatas que terminan en frutinovela.", "Música y escenario", "Patrón"),
    PersonajeLiz("DJ Bloque", "🎧", "El DJ", "Mezcla cubos y ritmos en el servidor.", "Música y escenario", "Bloque"),
    PersonajeLiz("Bailarina", "💃", "La bailarina", "Coreografías que todos intentan copiar.", "Música y escenario", "Fiesta")
)

internal val elencoLiz = elencoFrutinovelaLiz + elencoExtraLiz + elencoExtra2Liz + elencoExtra3Liz
