package com.frutitoons.auto
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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

private val Bg = Color(0xFF10131D)
private val Surface = Color(0xFF1A2030)
private val Mint = Color(0xFF83F0BD)
private val Muted = Color(0xFF9AA5B8)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { StudioApp() } }
}
@Composable fun StudioApp() {
 var tab by remember { mutableIntStateOf(0) }
 var range by remember { mutableStateOf("7 días") }
 var daily by remember { mutableStateOf("5.00") }
 var monthly by remember { mutableStateOf("50.00") }
 MaterialTheme(colorScheme = darkColorScheme(primary=Mint, background=Bg, surface=Surface)) {
  Scaffold(containerColor=Bg, bottomBar={
   NavigationBar(containerColor=Surface) {
    listOf("Inicio","Videos","Cuentas","Ajustes").forEachIndexed { i,n ->
     NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Icon(listOf(Icons.Default.Dashboard,Icons.Default.Movie,Icons.Default.Link,Icons.Default.Settings)[i],null)},label={Text(n)},colors=NavigationBarItemDefaults.colors(selectedIconColor=Mint,indicatorColor=Color(0xFF293B3B),selectedTextColor=Mint))
    }
   }
  }) { pad ->
   LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
    item {
     Spacer(Modifier.height(14.dp)); Text("FRUITOONS  /  STUDIO",color=Mint,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp)
     Text(listOf("Panel para creadores","Biblioteca de videos","Conecta tus plataformas","Configuración")[tab],color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold)
     Text("Tu estudio automático de frutinovelas",color=Muted,fontSize=13.sp)
    }
    when(tab) {
     0 -> {
      item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { Metric("Esta semana","0 / 14","videos publicados",Modifier.weight(1f)); Metric("Costo estimado","$0.00","esta semana",Modifier.weight(1f)) } }
      item { Block("Ritmo de publicación") { Text("Meta: 2 capítulos diarios · 14 por semana",color=Muted); LinearProgressIndicator(progress={0f},modifier=Modifier.fillMaxWidth(),color=Mint); Text("Aún no hay publicaciones registradas.",color=Muted,fontSize=12.sp) } }
      item { Block("Rendimiento") {
       Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { listOf("28 días","7 días","Hoy").forEach { FilterChip(selected=range==it,onClick={range=it},label={Text(it)}) } }
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Metric("Visualizaciones","—","sin datos",Modifier.weight(1f)); Metric("Seguidores","—","nuevos",Modifier.weight(1f)) }
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Metric("Interacción","—","engagement",Modifier.weight(1f)); Metric("Ingresos","—","aproximados",Modifier.weight(1f)) }
      } }
      item { Block("Próximos capítulos") { Text("Todavía no hay videos programados.",color=Muted); Text("El historial aparecerá al conectar el backend.",color=Muted,fontSize=12.sp) } }
      item { Block("Automatización") { Text("El scheduler se ejecutará en el servidor, no dentro de Android.",color=Muted); Text("Conecta primero los proveedores y las cuentas sociales.",color=Mint,fontSize=12.sp) } }
     }
     1 -> { item { Block("Últimos videos") { Text("Aún no hay videos. El historial se sincronizará desde el backend.",color=Muted) } }; item { Block("Temas elegidos") { Text("Aquí se mostrarán tendencias, motivos de selección y continuidad de capítulos.",color=Muted) } } }
     2 -> { item { listOf("YouTube Shorts","TikTok","Facebook Reels","Postiz").forEach { Block(it) { Text("Sin conectar",color=Muted); OutlinedButton(onClick={},enabled=false) { Text("Configurar en servidor") } } } } }
     else -> {
      item { Block("Presupuesto de generación") { OutlinedTextField(daily,{daily=it},label={Text("Tope diario (USD)")},modifier=Modifier.fillMaxWidth()); OutlinedTextField(monthly,{monthly=it},label={Text("Tope mensual (USD)")},modifier=Modifier.fillMaxWidth()); Text("El backend bloqueará trabajos al alcanzar cualquiera de los topes.",color=Muted,fontSize=12.sp) } }
      item { Block("Formato y estilo") { Text("Vertical 9:16 · 1080 × 1920 · 60–90 segundos",color=Muted); Text("Motor de video, voces, idioma y horarios se configuran en el backend.",color=Muted) } }
      item { Block("Seguridad") { Text("Las claves API nunca se guardan en el APK. Usa secretos del servidor y OAuth.",color=Mint) } }
     }
    }
    item { Spacer(Modifier.height(16.dp)); Text("FrutiToons Auto · versión 0.1.0",color=Muted,fontSize=11.sp) }
   }
  }
 }
}
@Composable private fun Metric(title:String,value:String,hint:String,modifier:Modifier=Modifier) {
 Card(modifier,colors=CardDefaults.cardColors(containerColor=Surface),shape=RoundedCornerShape(18.dp)) { Column(Modifier.padding(14.dp)) { Text(title,color=Muted,fontSize=11.sp); Text(value,color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold); Text(hint,color=Muted,fontSize=10.sp) } }
}
@Composable private fun Block(title:String,content:@Composable ColumnScope.()->Unit) {
 Card(colors=CardDefaults.cardColors(containerColor=Surface),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) { Text(title,color=Color.White,fontWeight=FontWeight.Bold,fontSize=16.sp); content() } }
}
