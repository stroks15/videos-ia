package com.frutitoons.auto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val SUPABASE_AUTH_URL = "https://dpaktzjyztailwbbiste.supabase.co"
internal const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_4eTguZI0i9TaO91PdMykWw_EXNdDBYW"

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long
)

private object SessionVault {
    private const val alias = "lizh4ck_videos_auth_v1"
    private const val prefsName = "secure_auth" // Android Keystore encrypts the persisted Supabase session
    private const val sessionKey = "session"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun save(context: Context, session: SupabaseSession) {
        val plain = JSONObject()
            .put("access", session.accessToken)
            .put("refresh", session.refreshToken)
            .put("expires", session.expiresAt)
            .toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(plain)
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit()
            .putString(sessionKey, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    fun load(context: Context): SupabaseSession? {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val encoded = prefs.getString(sessionKey, null) ?: return null
        return try {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            require(bytes.size > 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8))
            SupabaseSession(json.getString("access"), json.getString("refresh"), json.getLong("expires"))
        } catch (_: Exception) {
            prefs.edit().remove(sessionKey).apply()
            null
        }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().remove(sessionKey).apply()
    }
}

private data class AuthReply(val session: SupabaseSession?, val message: String)

private object SupabaseAuthApi {
    private fun post(path: String, payload: JSONObject): JSONObject {
        val connection = (URL("$SUPABASE_AUTH_URL/auth/v1/$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 25000
            doOutput = true
            setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (code !in 200..299) {
                val detail = json.optString("msg").ifBlank { json.optString("message") }
                    .ifBlank { json.optString("error_description") }
                    .ifBlank { "No se pudo autenticar (HTTP $code)." }
                throw IllegalStateException(detail)
            }
            return json
        } finally { connection.disconnect() }
    }

    private fun toSession(json: JSONObject): SupabaseSession? {
        val access = json.optString("access_token")
        if (access.isBlank()) return null
        val expiresIn = json.optLong("expires_in", 3600)
        val expiresAt = json.optLong("expires_at", System.currentTimeMillis() / 1000 + expiresIn)
        return SupabaseSession(access, json.optString("refresh_token"), expiresAt)
    }

    fun signIn(email: String, password: String): AuthReply {
        val json = post("token?grant_type=password", JSONObject().put("email", email).put("password", password))
        val session = toSession(json)
        return AuthReply(session, if (session == null) "No se recibió una sesión válida." else "Sesión iniciada.")
    }

    fun signUp(email: String, password: String): AuthReply {
        val json = post("signup", JSONObject().put("email", email).put("password", password))
        val session = toSession(json)
        return AuthReply(session, if (session == null) "Cuenta creada. Revisa tu correo y confirma la dirección para poder iniciar sesión." else "Cuenta creada y sesión iniciada.")
    }

    fun refresh(session: SupabaseSession): SupabaseSession {
        val json = post("token?grant_type=refresh_token", JSONObject().put("refresh_token", session.refreshToken))
        return toSession(json) ?: throw IllegalStateException("La sesión expiró. Inicia sesión de nuevo.")
    }
}

@Composable
fun SupabaseAuthPanel(
    activity: MainActivity,
    onAuthenticated: (SupabaseSession) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Inicia sesión para consultar la biblioteca protegida de frutinovelas.") }
    val scope = rememberCoroutineScope()

    Block("Acceso seguro · Supabase") {
        Text("Tu cuenta protege el catálogo y los enlaces temporales de descarga. Las claves de servicio nunca se guardan en el teléfono.", color = Muted, fontSize = 12.sp)
        OutlinedTextField(
            value = email, onValueChange = { email = it.trim() }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Correo electrónico") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        OutlinedTextField(
            value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Contraseña") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !createAccount, onClick = { createAccount = false }, label = { Text("Iniciar sesión") })
            FilterChip(selected = createAccount, onClick = { createAccount = true }, label = { Text("Crear cuenta") })
        }
        Button(
            onClick = {
                if (!email.contains("@") || password.length < 8) {
                    message = "Escribe un correo válido y una contraseña de al menos 8 caracteres."
                } else {
                    scope.launch {
                        busy = true
                        try {
                            val result = withContext(Dispatchers.IO) {
                                if (createAccount) SupabaseAuthApi.signUp(email, password)
                                else SupabaseAuthApi.signIn(email, password)
                            }
                            if (result.session != null) {
                                SessionVault.save(activity, result.session)
                                onAuthenticated(result.session)
                            }
                            message = result.message
                        } catch (error: Exception) {
                            message = error.localizedMessage ?: "No se pudo completar el acceso."
                        } finally { busy = false }
                    }
                }
            },
            enabled = !busy, modifier = Modifier.fillMaxWidth()
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.Lock, null)
            Spacer(Modifier.width(8.dp))
            Text(if (createAccount) "Crear cuenta segura" else "Entrar a mi biblioteca")
        }
        Text(message, color = Mint, fontSize = 12.sp)
    }
}

internal fun refreshSupabaseSession(activity: MainActivity, session: SupabaseSession): SupabaseSession {
    if (session.expiresAt > System.currentTimeMillis() / 1000 + 90) return session
    val refreshed = SupabaseAuthApi.refresh(session)
    SessionVault.save(activity, refreshed)
    return refreshed
}

internal fun clearSupabaseSession(activity: MainActivity) = SessionVault.clear(activity)

internal fun loadSupabaseSession(activity: MainActivity): SupabaseSession? = SessionVault.load(activity)
