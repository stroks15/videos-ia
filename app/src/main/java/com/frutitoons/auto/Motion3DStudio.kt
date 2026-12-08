package com.frutitoons.auto

import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Motion3DStyle(val id:String,val title:String,val description:String,val bestFor:String,val symbol:String,val colors:List<Color>)
private val motion3DStyles = listOf(
 Motion3DStyle("01-estudio-en-corte","Estudio en corte","Un espacio de trabajo se construye y cobra vida paso a paso.","Estudios, oficinas, cocinas y talleres","🎬",listOf(Color(0xFF182D4B),Color(0xFF7652A8))),
 Motion3DStyle("02-plano-a-food-truck","Plano a food truck","Un plano técnico se transforma en un objeto terminado.","Negocios, locales, vehículos y stands","🚚",listOf(Color(0xFF164E63),Color(0xFF0F766E))),
 Motion3DStyle("03-boceto-a-objeto","Boceto a objeto","Del dibujo inicial al producto tridimensional.","Diseños, inventos, instrumentos y prototipos","✏️",listOf(Color(0xFF713F12),Color(0xFFB45309))),
 Motion3DStyle("04-vista-explotada","Vista explotada","Las piezas se separan para explicar cómo funciona algo por dentro.","Tecnología, productos y mecanismos","⚙️",listOf(Color(0xFF334155),Color(0xFF64748B))),
 Motion3DStyle("05-datos-en-rascacielos","Datos en rascacielos","Las cifras crecen como una ciudad de torres iluminadas.","Estadísticas, ventas, usuarios y comparativas","📊",listOf(Color(0xFF312E81),Color(0xFF0E7490))),
 Motion3DStyle("06-producto-y-su-mundo","Producto y su mundo","Un producto se abre por capas y revela su universo visual.","Anuncios y presentaciones premium","💎",listOf(Color(0xFF701A75),Color(0xFFBE185D))),
 Motion3DStyle("07-maqueta-nocturna","Maqueta nocturna","Una maqueta urbana nocturna con luces y reflejos.","Ciudades, barrios, tiendas y restaurantes","🌃",listOf(Color(0xFF172554),Color(0xFF3730A3))),
 Motion3DStyle("08-circuito-nocturno","Circuito nocturno","Una carrera o recorrido con estética de anuncio de juguetes.","Velocidad, retos, plazos y competencias","🏁",listOf(Color(0xFF7F1D1D),Color(0xFF9A3412))),
 Motion3DStyle("09-viaje-en-miniatura","Viaje en miniatura","Un vehículo recorre un paisaje construido como maqueta.","Rutas, viajes y procesos por etapas","🚙",listOf(Color(0xFF14532D),Color(0xFF0F766E))),
 Motion3DStyle("10-lata-con-etiqueta","Producto con etiqueta","Un envase se presenta con macrodetalles y acabado publicitario.","Bebidas, cosmética, gadgets y empaques","🥤",listOf(Color(0xFF7C2D12),Color(0xFF9D174D)))
)

@Composable
fun Motion3DStudio(activity:MainActivity, modifier:Modifier=Modifier) {
 var prompt by remember { mutableStateOf("") }
 var selected by remember { mutableStateOf(motion3DStyles.first().id) }
 var duration by remember { mutableIntStateOf(12) }
 var aspect by remember { mutableStateOf("9:16") }
 var message by remember { mutableStateOf<String?>(null) }
 var apiBase by remember { mutableStateOf("https://dpaktzjyztailwbbiste.supabase.co/functions/v1/motion3d-api") }
 var apiToken by remember { mutableStateOf("") }
 var activeJobId by remember { mutableStateOf<String?>(null) }
 var remoteVideoUrl by remember { mutableStateOf<String?>(null) }
 var remoteProgress by remember { mutableIntStateOf(0) }
 var jobStatus by remember { mutableStateOf<String?>(null) }
 var busy by remember { mutableStateOf(false) }
 var localBusy by remember { mutableStateOf(false) }
 var localProgress by remember { mutableIntStateOf(0) }
 var localMessage by remember { mutableStateOf<String?>(null) }
 var localVideo by remember { mutableStateOf<File?>(null) }
 val scope = rememberCoroutineScope()
 val style = motion3DStyles.first { it.id == selected }
 Column(modifier,verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF202A40)),shape=RoundedCornerShape(20.dp)) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
     Icon(Icons.Default.AutoAwesome,null,tint=Color(0xFF9FE8FF))
     Text("MOTOR 3D · THREE.JS",color=Color(0xFF9FE8FF),fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
    }
    Text("Crea escenas tridimensionales",color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Bold)
    Text("Elige una plantilla, describe tu idea y genera el video. El estudio procesa tu proyecto y guarda el MP4 terminado en tu biblioteca.",color=Color(0xFFB8C4D8),fontSize=13.sp)
   }
  }
  Text("1. Elige un estilo visual",color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp)
  motion3DStyles.chunked(2).forEach { pair ->
   Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
    pair.forEach { item ->
     val chosen=item.id==selected
     Card(modifier=Modifier.weight(1f).clickable { selected=item.id },colors=CardDefaults.cardColors(containerColor=if(chosen) Color(0xFF263B4C) else Color(0xFF1A2030)),border=if(chosen) BorderStroke(1.5.dp,Color(0xFF83F0BD)) else null,shape=RoundedCornerShape(16.dp)) {
      Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
       Box(Modifier.fillMaxWidth().height(62.dp).background(Brush.linearGradient(item.colors),RoundedCornerShape(11.dp)),contentAlignment=Alignment.Center) {
        Text(item.symbol,fontSize=30.sp)
        if(chosen) Icon(Icons.Default.CheckCircle,null,tint=Color(0xFF83F0BD),modifier=Modifier.align(Alignment.TopEnd).padding(5.dp))
       }
       Text(item.title,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,minLines=2)
       Text(item.bestFor,color=Color(0xFF9AA5B8),fontSize=10.sp,minLines=2)
      }
     }
    }
    if(pair.size==1) Spacer(Modifier.weight(1f))
   }
  }
  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF1A2030)),shape=RoundedCornerShape(18.dp)) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) {
    Text("2. Describe tu video",color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp)
    Text(style.description,color=Color(0xFF83F0BD),fontSize=12.sp)
    OutlinedTextField(value=prompt,onValueChange={prompt=it.take(1200)},modifier=Modifier.fillMaxWidth(),minLines=3,label={Text("¿Qué quieres mostrar en 3D?")},placeholder={Text("Ej. Un reloj futurista que se desmonta y muestra sus engranajes...")},supportingText={Text("${prompt.length}/1200 caracteres")})
    Text("Perfil de audio para trabajos remotos: eSpeak NG, marimba original, efectos CC0 y -16 LUFS. El render local del teléfono todavía exporta sin audio.",color=Color(0xFF83F0BD),fontSize=12.sp)
    Text("Duración",color=Color.White,fontWeight=FontWeight.SemiBold)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf(8,12,16).forEach { seconds -> FilterChip(selected=duration==seconds,onClick={duration=seconds},label={Text("${seconds}s")}) } }
    Text("Formato",color=Color.White,fontWeight=FontWeight.SemiBold)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("9:16","16:9","1:1").forEach { ratio -> FilterChip(selected=aspect==ratio,onClick={aspect=ratio},label={Text(ratio)}) } }
    Text("El MP4 se guardará directamente en la biblioteca al finalizar el render.",color=Color(0xFF83F0BD),fontSize=12.sp)

   }
  }
  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF1A2030)),shape=RoundedCornerShape(18.dp)) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    Text("3. Generación automática en la nube",color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp)
    Text("Conecta tu acceso seguro. GitHub y el worker trabajan en segundo plano: no tendrás que descargar artifacts ni importar videos manualmente.",color=Color(0xFF9AA5B8),fontSize=12.sp)
    OutlinedTextField(value=apiBase,onValueChange={apiBase=it.trim()},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("URL HTTPS del backend")},placeholder={Text("https://dpaktzjyztailwbbiste.supabase.co/functions/v1/motion3d-api")})
    OutlinedTextField(value=apiToken,onValueChange={apiToken=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Token Motion3D")},visualTransformation=PasswordVisualTransformation())
    Button(onClick={
     scope.launch {
      busy=true
      message="Enviando solicitud al motor 3D..."
      remoteProgress=0
      try {
       val result=withContext(Dispatchers.IO) { postMotion3DJob(apiBase,apiToken,buildMotion3DManifest(style,prompt,duration,aspect)) }
       val id=result.optString("jobId")
       require(id.matches(Regex("m3d-[a-f0-9]{32}"))) { "La API devolvió un identificador de trabajo inválido." }
       activeJobId=id
       jobStatus=result.optString("status","queued")
       remoteProgress=result.optInt("progress",0).coerceIn(0,100)
       val firstUrl=result.optString("videoUrl","")
       remoteVideoUrl=firstUrl.takeIf { it.isNotBlank() && it!="null" }
       message="Trabajo aceptado. Renderizando video 3D…"
       val started=System.currentTimeMillis()
       while(jobStatus!="completed" && jobStatus!="failed" && System.currentTimeMillis()-started < 45L*60L*1000L) {
        delay(5000)
        val status=withContext(Dispatchers.IO) { getMotion3DJobStatus(apiBase,apiToken,id) }
        jobStatus=status.optString("status","unknown")
        remoteProgress=status.optInt("progress",remoteProgress).coerceIn(0,100)
        val signed=status.optString("videoUrl","")
        if(signed.isNotBlank() && signed!="null") remoteVideoUrl=signed
       }
       if(jobStatus=="completed" && remoteVideoUrl!=null) {
        val saved=withContext(Dispatchers.IO) {
         val folder=File(activity.filesDir,"videos").apply{mkdirs()}
         downloadMotion3DVideo(remoteVideoUrl!!,folder,id)
        }
        localVideo=saved
        remoteProgress=100
        message="¡Video terminado! Se descargó y guardó automáticamente en Videos: ${saved.name}"
       } else if(jobStatus=="failed") {
        message="El renderizado falló. ${result.optString("error","Revisa la configuración del worker.")}"
       } else {
        message="El render sigue en proceso. Pulsa Actualizar estado más tarde; cuando esté listo podrás guardarlo sin entrar a GitHub."
       }
      } catch(error:Exception) {
       message="No se pudo generar o guardar el video: ${error.localizedMessage ?: "error de conexión"}"
      } finally { busy=false }
     }
    },enabled=!busy && prompt.isNotBlank() && apiBase.startsWith("https://") && apiToken.isNotBlank(),modifier=Modifier.fillMaxWidth()) {
     if(busy) CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp) else Icon(Icons.Default.CloudUpload,null)
     Spacer(Modifier.width(8.dp)); Text(if(busy) "Generando y guardando..." else "Generar video automáticamente")
    }
    activeJobId?.let { id ->
     Text("Trabajo: $id",color=Color(0xFF9FE8FF),fontSize=11.sp)
     Text("Estado: ${jobStatus ?: "desconocido"} · ${remoteProgress}%",color=Color.White,fontWeight=FontWeight.SemiBold)
     LinearProgressIndicator(progress={remoteProgress/100f},modifier=Modifier.fillMaxWidth())
     OutlinedButton(onClick={
      scope.launch {
       busy=true
       try {
        val result=withContext(Dispatchers.IO){getMotion3DJobStatus(apiBase,apiToken,id)}
        jobStatus=result.optString("status","unknown")
        val video=result.optString("videoUrl","")
        remoteVideoUrl=video.takeIf { it.isNotBlank() && it!="null" }
        message="Estado actualizado: $jobStatus"
        if(jobStatus=="completed" && remoteVideoUrl!=null) {
         val saved=withContext(Dispatchers.IO) {
          val folder=File(activity.filesDir,"videos").apply{mkdirs()}
          downloadMotion3DVideo(remoteVideoUrl!!,folder,id)
         }
         localVideo=saved
         remoteProgress=100
         message="¡Video terminado! Se guardó automáticamente en Videos: ${saved.name}"
        }
       } catch(error:Exception) { message="No se pudo consultar el trabajo: ${error.message ?: "error"}" }
       finally { busy=false }
      }
     },enabled=!busy,modifier=Modifier.fillMaxWidth()) {
      Icon(Icons.Default.Refresh,null); Spacer(Modifier.width(8.dp)); Text("Actualizar estado")
     }
     remoteVideoUrl?.takeIf { localVideo==null }?.let { signedUrl ->
      Button(onClick={
       scope.launch {
        busy=true
        try {
         val saved=withContext(Dispatchers.IO) {
          val folder=File(activity.filesDir,"videos").apply{mkdirs()}
          downloadMotion3DVideo(signedUrl,folder,id)
         }
         localVideo=saved
         message="MP4 descargado y guardado en Videos: ${saved.name}"
        } catch(error:Exception) {
         message="No se pudo descargar el MP4: ${error.localizedMessage ?: "error"}"
        } finally { busy=false }
       }
      },enabled=!busy,modifier=Modifier.fillMaxWidth()) {
       Icon(Icons.Default.FileDownload,null); Spacer(Modifier.width(8.dp))
       Text(if(busy) "Descargando MP4..." else "Descargar MP4 a mi teléfono")
      }
     }
    }
    message?.let { Text(it,color=Color(0xFF83F0BD),fontSize=12.sp) }
   }
  }

  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF17342F)),shape=RoundedCornerShape(18.dp)) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
     Icon(Icons.Default.AutoAwesome,null,tint=Color(0xFF83F0BD))
     Text("4. GENERAR EN MI TELÉFONO",color=Color(0xFF83F0BD),fontWeight=FontWeight.Bold,fontSize=14.sp)
    }
    Text("Render local sin servidor ni token. El teléfono dibuja una animación 2D ligera y la codifica a MP4 con su propio hardware H.264.",color=Color(0xFFD1E4DE),fontSize=12.sp)
    Text("Salida: 480 × 854 · 15 FPS · ${duration}s · MP4. Ideal para clips tipográficos, borradores visuales y pruebas offline.",color=Color.White,fontSize=12.sp)
    Button(onClick={
     scope.launch {
      localBusy=true
      localProgress=0
      localMessage="Preparando render local..."
      try {
       val rendered=withContext(Dispatchers.IO) {
        val folder=File(activity.filesDir,"videos").apply{mkdirs()}
        val output=File(folder,"local-${System.currentTimeMillis()}.mp4")
        LocalVideoRenderer.render(output,prompt,style.title,duration) { value ->
         scope.launch { localProgress=value }
        }
       }
       localVideo=rendered.file
       localMessage="MP4 creado y guardado en Videos. ${rendered.width}×${rendered.height}, ${rendered.fps} FPS."
      } catch(error:Exception) {
       localMessage="No se pudo renderizar en este dispositivo: ${error.localizedMessage ?: "error"}"
      } finally { localBusy=false }
     }
    },enabled=!localBusy && prompt.isNotBlank(),modifier=Modifier.fillMaxWidth()) {
     if(localBusy) CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp)
     else Icon(Icons.Default.Movie,null)
     Spacer(Modifier.width(8.dp))
     Text(if(localBusy) "Renderizando en el teléfono..." else "Generar en mi teléfono")
    }
    if(localBusy) LinearProgressIndicator(progress={localProgress/100f},modifier=Modifier.fillMaxWidth())
    localMessage?.let { Text(it,color=Color.White,fontSize=12.sp) }
    localVideo?.let { file ->
     OutlinedButton(onClick={
      val uri=FileProvider.getUriForFile(activity,"${activity.packageName}.provider",file)
      activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
     },modifier=Modifier.fillMaxWidth()) {
      Icon(Icons.Default.PlayArrow,null); Spacer(Modifier.width(8.dp)); Text("Reproducir video generado")
     }
    }
   }
  }

  Text("Qué se adaptó del ZIP",color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp)
  Text("Se incorporan sus 10 conceptos de escena, dirección artística, selección de duración y formatos. Three.js, Playwright, Python y FFmpeg no se ejecutan dentro del APK; se necesita un worker aislado para convertir cada solicitud en MP4.",color=Color(0xFF9AA5B8),fontSize=12.sp)
  Text("Flujo: APK → API segura → worker Three.js/Playwright/FFmpeg → almacenamiento privado Supabase → descarga automática a Videos. GitHub Actions es infraestructura interna; no necesitas abrir GitHub.",color=Color(0xFF9FE8FF),fontSize=12.sp,fontWeight=FontWeight.Medium)
 }
}

private fun buildMotion3DManifest(style:Motion3DStyle,prompt:String,duration:Int,aspect:String)=JSONObject().apply {
 put("schema","lizh4ck.motion3d.job.v1"); put("engine","threejs-playwright-ffmpeg")
 put("template_id",style.id); put("template_name",style.title); put("prompt",prompt.trim())
 put("duration_seconds",duration); put("aspect_ratio",aspect); put("fps",30)
 put("resolution",if(aspect=="9:16") "1080x1920" else if(aspect=="1:1") "1080x1080" else "1920x1080")
 put("render_mode","draft_then_final"); put("scene_code_policy","generated_code_must_run_in_isolated_worker")
 put("audio",JSONObject().put("voiceover","espeak_ng").put("music","stickman_marimba").put("sound_effects",true).put("loudness_target_lufs",-16))
 put("created_at",SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX",Locale.US).format(Date()))
}

private fun postMotion3DJob(base:String,token:String,manifest:JSONObject):JSONObject {
 require(base.startsWith("https://")) { "La API debe usar HTTPS." }
 val connection=URL(base.trimEnd('/')+"/api/jobs/motion3d").openConnection() as HttpURLConnection
 return try {
  connection.requestMethod="POST"; connection.connectTimeout=15000; connection.readTimeout=30000
  connection.setRequestProperty("Authorization","Bearer $token")
  connection.setRequestProperty("Content-Type","application/json; charset=utf-8")
  connection.doOutput=true
  connection.outputStream.use { it.write(manifest.toString().toByteArray(Charsets.UTF_8)) }
  val code=connection.responseCode
  val stream=if(code in 200..299) connection.inputStream else connection.errorStream
  val body=stream?.bufferedReader()?.use { it.readText() }.orEmpty()
  if(code !in 200..299) throw IllegalStateException(JSONObject(body.ifBlank { "{}" }).optString("error","HTTP $code"))
  JSONObject(body)
 } finally { connection.disconnect() }
}

private fun getMotion3DJobStatus(base:String,token:String,jobId:String):JSONObject {
 require(base.startsWith("https://")) { "La API debe usar HTTPS." }
 val connection=URL(base.trimEnd('/')+"/api/jobs/motion3d/$jobId").openConnection() as HttpURLConnection
 return try {
  connection.requestMethod="GET"; connection.connectTimeout=15000; connection.readTimeout=20000
  connection.setRequestProperty("Authorization","Bearer $token")
  val code=connection.responseCode
  val stream=if(code in 200..299) connection.inputStream else connection.errorStream
  val body=stream?.bufferedReader()?.use { it.readText() }.orEmpty()
  if(code !in 200..299) throw IllegalStateException(JSONObject(body.ifBlank { "{}" }).optString("error","HTTP $code"))
  JSONObject(body)
 } finally { connection.disconnect() }
}

private fun downloadMotion3DVideo(signedUrl:String,folder:File,jobId:String):File {
 require(signedUrl.startsWith("https://")) { "El enlace de descarga debe usar HTTPS." }
 val parsed=java.net.URL(signedUrl)
 require(parsed.host=="dpaktzjyztailwbbiste.supabase.co" &&
  parsed.path.startsWith("/storage/v1/object/sign/lizh4ck-renders/")) {
  "El servidor devolvió un enlace de descarga no confiable."
 }
 val connection=parsed.openConnection() as HttpURLConnection
 val temporary=File(folder,".motion3d-$jobId.part")
 val destination=File(folder,"motion3d-${System.currentTimeMillis()}-$jobId.mp4")
 return try {
  connection.connectTimeout=20000
  connection.readTimeout=60000
  connection.instanceFollowRedirects=false
  val code=connection.responseCode
  if(code !in 200..299) throw IllegalStateException("Supabase respondió HTTP $code.")
  val length=connection.contentLengthLong
  require(length<0 || length<=524288000L) { "El video supera el límite de 500 MiB." }
  var total=0L
  connection.inputStream.use { input ->
   temporary.outputStream().buffered().use { output ->
    val buffer=ByteArray(64*1024)
    while(true) {
     val count=input.read(buffer)
     if(count<0) break
     total+=count
     require(total<=524288000L) { "El video supera el límite de 500 MiB." }
     output.write(buffer,0,count)
    }
   }
  }
  require(total>=12L) { "El archivo descargado está vacío o incompleto." }
  val valid=temporary.inputStream().use { input ->
   val header=ByteArray(12)
   input.read(header)==header.size && String(header,4,4,Charsets.US_ASCII)=="ftyp"
  }
  require(valid) { "El archivo descargado no es un MP4 válido." }
  check(temporary.renameTo(destination)) { "No se pudo guardar el video en la biblioteca." }
  destination
 } finally {
  connection.disconnect()
  if(temporary.exists()) temporary.delete()
 }
}
