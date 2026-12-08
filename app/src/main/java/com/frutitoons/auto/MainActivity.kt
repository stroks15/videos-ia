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

private val Bg = Color(0xFF10131D)
private val Surface = Color(0xFF1A2030)
private val Mint = Color(0xFF83F0BD)
private val Muted = Color(0xFF9AA5B8)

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
    var importMessage by remember { mutableStateOf<String?>(null) }

    fun refreshVideos() {
        val folder = File(activity.filesDir, "videos")
        folder.mkdirs()
        localVideos.clear()
        localVideos.addAll(folder.listFiles()?.filter { it.isFile && it.extension.equals("mp4", true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList())
    }

    LaunchedEffect(Unit) { refreshVideos() }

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
                listOf("Inicio", "3D Studio", "Videos", "Cuentas", "Ajustes").forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(listOf(Icons.Default.Dashboard, Icons.Default.AutoAwesome, Icons.Default.Movie, Icons.Default.Link, Icons.Default.Settings)[i], null) },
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
                    Text(listOf("Panel para creadores", "Estudio de escenas 3D", "Videos guardados en el teléfono", "Conecta tus plataformas", "Configuración")[tab],
                        color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text(if (tab == 1) "Motor Three.js · plantillas del taller 3D" else "Tu estudio automático de videos", color = Muted, fontSize = 13.sp)
                }
                when (tab) {
                    0 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Metric("Videos locales", localVideos.size.toString(), "guardados en este teléfono", Modifier.weight(1f))
                                Metric("Costo de generación", "$0.00", "motor offline", Modifier.weight(1f))
                            }
                        }
                        item { Block("Producción en GitHub Actions") {
                            Text("GitHub compila el APK y ejecuta el motor de episodios en la nube.", color = Muted)
                            Text("Descarga el MP4 generado desde GitHub Actions y después impórtalo en la pestaña Videos para conservarlo en el teléfono.", color = Mint)
                        } }
                        item { Block("Ritmo de producción") {
                            Text("Objetivo: 2 capítulos diarios · 14 por semana", color = Muted)
                            Text("Los horarios programados están configurados en el workflow de GitHub.", color = Muted, fontSize = 12.sp)
                        } }
                    }
                    1 -> {
                        item { Motion3DStudio(activity, Modifier.fillMaxWidth()) }
                    }
                    2 -> {
                        item { Block("Biblioteca local") {
                            Text("Los MP4 importados se copian al almacenamiento privado de FrutiToons Auto. Permanecen en el teléfono y no dependen de que el artifact siga disponible en GitHub.", color = Muted)
                            Text("Espacio utilizado: ${formatBytes(localVideos.sumOf { it.length() })} · ${localVideos.size} videos", color = Mint, fontSize = 12.sp)
                            Button(onClick = { importVideo.launch(arrayOf("video/mp4", "video/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.FileDownload, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Importar video desde el teléfono")
                            }
                            Text("Flujo: GitHub Actions → descargar MP4 → Importar video.", color = Mint, fontSize = 12.sp)
                        } }
                        if (localVideos.isEmpty()) {
                            item { Block("Todavía no hay videos guardados") {
                                Text("Cuando descargues un episodio generado por GitHub, impórtalo aquí. La app guardará una copia local.", color = Muted)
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
                    3 -> {
                        item { Text("Las conexiones sociales todavía no están activadas. Se configurarán con OAuth en el servidor; nunca guardaremos claves privadas dentro del APK.", color = Muted) }
                        listOf("YouTube Shorts", "TikTok", "Facebook Reels").forEach { network ->
                            item { Block(network) { Text("Pendiente de autorización de la plataforma", color = Muted) } }
                        }
                    }
                    4 -> {
                        item { Block("Presupuesto") {
                            OutlinedTextField(daily, { daily = it }, label = { Text("Tope diario (USD)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(monthly, { monthly = it }, label = { Text("Tope mensual (USD)") }, modifier = Modifier.fillMaxWidth())
                            Text("El motor offline no usa APIs de generación de pago. GitHub Actions mantiene sus propios límites gratuitos.", color = Muted, fontSize = 12.sp)
                        } }
                        item { Block("Formato de video") {
                            Text("Vertical 9:16 · 1080 × 1920 · 60–90 segundos", color = Muted)
                            Text("Los videos importados se guardan en el almacenamiento privado de la app.", color = Muted)
                        } }
                        item { Block("Privacidad") {
                            Text("Los videos locales permanecen en el almacenamiento privado de FrutiToons Auto. Al desinstalar la app, Android elimina esos archivos.", color = Mint)
                        } }
                    }
                }
                item { Spacer(Modifier.height(18.dp)); Text("Lizh4ck Videos · versión 0.4.0", color = Muted, fontSize = 11.sp) }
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
private fun Block(title: String, content: @Composable ColumnScope.() -> Unit) {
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
