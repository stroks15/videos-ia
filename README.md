# FrutiToons Auto

Aplicación Android nativa de control para un estudio de frutinovelas. El APK es el panel; la generación, cola, almacenamiento y publicación se ejecutan en un backend seguro.

## Estado inicial
- Panel Android Jetpack Compose: resumen semanal, rendimiento, biblioteca, conexiones y presupuesto.
- GitHub Actions compila APK debug y lo entrega como artifact.
- La automatización real requiere desplegar el backend, configurar proveedores, OAuth y permisos de publicación.

## Arquitectura prevista
- Android: panel y notificaciones; no guarda claves de proveedores.
- Backend Node.js: API, scheduler, cola durable, control de presupuesto, generación y publicación.
- Supabase: Postgres y Storage para guiones, personajes, episodios, trabajos, publicaciones y costes.
- Remotion + FFmpeg: composición, subtítulos y exportación 1080x1920.
- Proveedores intercambiables: Runway, Kling, Veo u otro proveedor autorizado; ElevenLabs o TTS alternativo; Postiz para publicación.
- Tendencias: YouTube Data API, Google Trends, TikTok Creative Center y Reddit, respetando términos y límites.

## Compilar APK
Abre Actions, ejecuta Build FrutiToons Auto APK y descarga el artifact FrutiToons-Auto-debug. El archivo es app-debug.apk.

## Variables del backend (no subir al repositorio)
SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, POSTIZ_BASE_URL, POSTIZ_API_KEY, ELEVENLABS_API_KEY, VIDEO_PROVIDER y sus credenciales, YOUTUBE_CLIENT_ID, YOUTUBE_CLIENT_SECRET, META_APP_ID, META_APP_SECRET, TIKTOK_CLIENT_KEY, TIKTOK_CLIENT_SECRET, APP_ENCRYPTION_KEY y CRON_SECRET. Configúralas como secretos en el hosting.

## Configurar plataformas
1. Google Cloud: crea proyecto, habilita YouTube Data API v3, configura OAuth y scopes de subida.
2. Meta for Developers: crea app, configura permisos y flujo de revisión para publicar en la página de Facebook.
3. TikTok for Developers: registra Content Posting API, configura OAuth, solicita scopes y completa la auditoría requerida.
4. Despliega Postiz, conecta cada red y autoriza sus cuentas.
5. Registra las URLs de callback exactas del backend. Cifra tokens en servidor y refresca solo cuando la plataforma lo permita.
6. Haz pruebas privadas antes de activar publicaciones públicas y aplica los avisos de contenido generado por IA exigidos.

## Pipeline objetivo
Dos ejecuciones diarias: tendencias con deduplicación de 14 días → biblia de personajes → guion con gancho y cliffhanger → storyboard → arte consistente y animación económica → voces/música licenciada → subtítulos → Remotion/FFmpeg → validación → publicación → métricas y costes. Cada trabajo registra modelo, prompts, costes, intentos, errores y URLs por plataforma.

## Modo económico y seguridad
Prioriza arte estático con parallax, zoom, expresiones y mouth-flaps; reserva video generativo para 2–3 escenas clave. Estima costes antes de encolar y detén trabajos al alcanzar topes diario o mensual. No publiques si faltan permisos, OAuth válido, presupuesto, archivo válido o disclosure requerido. TikTok, Meta y YouTube aplican revisiones, permisos y restricciones por cuenta: no se puede garantizar publicación automática hasta que aprueben la aplicación y las cuentas. Nunca guardes secretos en Git ni en el APK.

## Fases siguientes
1. API Node, cola durable y esquema Supabase.
2. Worker Remotion/FFmpeg y proveedores de guion, arte y voz.
3. Postiz y OAuth real.
4. Métricas por plataforma y controles remotos en Android.


## Biblioteca local de videos (Android 0.2.0)
La pestaña **Videos** permite importar MP4 desde el selector de archivos de Android. La app copia cada archivo a su almacenamiento privado (`files/videos`), muestra tamaño y fecha, permite reproducirlo con el reproductor del teléfono y eliminarlo. No se necesita permiso de almacenamiento amplio: el usuario elige explícitamente cada video.

### Flujo nube → teléfono
1. GitHub Actions produce el episodio y publica el MP4 como artifact temporal.
2. Entra a [GitHub Actions](https://github.com/stroks15/videos-ia/actions), abre una ejecución correcta y descarga el artifact del episodio.
3. Extrae el MP4 en el teléfono Android.
4. Abre FrutiToons Auto → **Videos** → **Importar video desde el teléfono**.
5. La app guarda una copia privada local. El archivo importado permanece aunque el artifact de GitHub caduque; al desinstalar la app, Android elimina su almacenamiento privado.

La descarga del artifact desde GitHub puede requerir iniciar sesión con la cuenta que tiene acceso al repositorio. El APK no contiene un token de GitHub ni credenciales privadas.
