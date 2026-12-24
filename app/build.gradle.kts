import java.util.Base64
plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}
// Imágenes de elencos como texto .b64 en el repo; JPG reales dentro de la APK.
val elencosGenerados = layout.buildDirectory.dir("generated/elencosAssets")
val decodificarElencos by tasks.registering {
    val origen = layout.projectDirectory.dir("src/main/assets/elencos")
    inputs.dir(origen)
    outputs.dir(elencosGenerados)
    doLast {
        val destino = elencosGenerados.get().asFile.resolve("elencos").apply { mkdirs() }
        origen.asFile.listFiles { f -> f.name.endsWith(".jpg.b64") }?.forEach { archivo ->
            val bytes = Base64.getDecoder().decode(archivo.readText().trim())
            destino.resolve(archivo.name.removeSuffix(".b64")).writeBytes(bytes)
        }
    }
}

android {
 namespace = "com.frutitoons.auto"
 compileSdk = 35
 defaultConfig { applicationId = "com.frutitoons.auto"; minSdk = 26; targetSdk = 35; versionCode = 22; versionName = "2.2.0" }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures { compose = true }
 sourceSets { getByName("main") { assets.srcDir(elencosGenerados) } }
}
tasks.named("preBuild") { dependsOn(decodificarElencos) }
dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.core:core-ktx:1.15.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.work:work-runtime-ktx:2.10.0")
 debugImplementation("androidx.compose.ui:ui-tooling")
}
