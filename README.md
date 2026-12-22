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


## Lizh4ck Videos · motor 3D integrado en Android (0.3.0)

La aplicación incorpora la pestaña **3D Studio**, adaptada del paquete `taller-3d.zip`:
- Catálogo de sus diez estilos: estudio en corte, plano a food truck, boceto a objeto, vista explotada, datos en rascacielos, producto y su mundo, maqueta nocturna, circuito nocturno, viaje en miniatura y producto con etiqueta.
- Formulario Android para describir la escena, seleccionar plantilla, duración (8/12/16 s) y formato (9:16, 16:9 o 1:1).
- Exportación y uso compartido de una solicitud JSON versionada con el prompt, plantilla, resolución, FPS y política de ejecución aislada.
- El manifiesto de solicitud se genera localmente; no incluye credenciales.

### Qué puede y qué no puede hacer todavía el APK
El ZIP crea escenas con Three.js y las renderiza mediante Python + Playwright en Chrome/Edge headless; FFmpeg convierte los fotogramas en MP4. Ese motor de escritorio no se puede copiar directamente al APK ni se ejecuta dentro de esta pestaña. Android prepara y comparte el trabajo, pero **el render MP4 requiere un worker 3D conectado**. La pestaña lo informa explícitamente para no simular una generación que aún no existe.

### Integración segura pendiente
1. API autenticada recibe el manifiesto y valida esquema, longitud, duración y relación de aspecto.
2. Cola durable asigna el trabajo a un worker aislado.
3. El worker convierte el encargo a una escena declarativa permitida; no debe ejecutar JavaScript arbitrario generado por un modelo dentro del proceso API.
4. Playwright/Three.js renderiza una previa; FFmpeg codifica H.264 y valida el MP4.
5. El backend entrega el video y Android lo descarga a la biblioteca local.

El motor original y sus escenas JavaScript no se han copiado al APK: el APK no debe incluir un intérprete de escenas generadas ni dependencias de navegador de escritorio. El catálogo móvil conserva las diez fichas de uso y el formato de trabajo para conectar ese worker posteriormente.


### Conexión API para trabajos 3D (0.3.0)
La pestaña 3D Studio ya permite enviar el manifiesto a `POST /api/jobs/motion3d` y consultar su estado con `GET /api/jobs/motion3d/:jobId`. La API valida los diez IDs permitidos, duración, FPS, relación de aspecto, resolución y tamaño del prompt; guarda metadatos en Supabase y encola el trabajo en Redis. La migración requerida es `supabase/migrations/20261208_motion3d_jobs.sql`.

Configura `MOTION3D_API_TOKEN` como secreto del backend y escribe la URL HTTPS y el token en 3D Studio. El token no está embebido en la APK y no se guarda de forma persistente en el teléfono.

**Estado honesto:** el intake y la consulta de trabajos están implementados; el consumidor de Redis y el worker que ejecuta el motor del ZIP todavía no están desplegados. Hasta conectar ese worker, las solicitudes quedan en cola y no producen un MP4. Consulta `backend/README.md` para los requisitos y límites.

## Render local en Android · Lizh4ck Videos 0.5.0

La pantalla **3D Studio** incorpora **Generar en mi teléfono** y envía el perfil de audio Stickman en los manifiestos remotos. Este modo no necesita URL de backend, Redis, Internet ni token:
- Dibuja fotogramas 2D con Android Canvas y genera un MP4 H.264 mediante MediaCodec/MediaMuxer en el propio dispositivo.
- Guarda el resultado directamente en el almacenamiento privado `files/videos`, visible en la biblioteca **Videos**.
- Resolución inicial 480 × 854, 15 FPS y duración seleccionable de 8, 12 o 16 segundos.
- Muestra progreso y permite reproducir el MP4 al terminar.

**Límites importantes:** este render local es un motor ligero de clips gráficos/tipográficos animados; utiliza el prompt y el estilo seleccionado como contenido visual, pero no crea por sí solo personajes complejos, voz, música, subtítulos sincronizados ni escenas 3D. La codificación H.264 depende de que el dispositivo Android ofrezca un codificador compatible; si no lo ofrece, la app informa del error. La salida inicial es un borrador de baja resolución para priorizar compatibilidad y consumo moderado.

La opción **Enviar trabajo a la nube** permanece separada y sigue dependiendo de la API y de un worker remoto. Los motores Three.js/Remotion/Stickman de escritorio no se ejecutan dentro del APK. El render local no requiere ni utiliza credenciales del servidor.

## Audio y narración adaptados de Estudio Stickman

El productor FrutiToons incorpora ahora el diseño sonoro útil de `kit-estudio-stickman.zip` sin convertir la voz de demostración en una voz universal:

- **Música:** marimba original generada en cada ejecución con el patrón musical del kit; no depende de una canción descargada.
- **Efectos:** tres grabaciones CC0 del banco original, convertidas a Opus mono ligero: whoosh para transiciones, pop para apariciones y logro para el remate.
- **Mezcla:** música discreta (16%), efectos puntuales (16–18%) y normalización final a -16 LUFS / -1.5 dBTP.
- **Voz predeterminada:** eSpeak NG en español con perfiles de tono y velocidad estables por personaje.
- **Voz personalizada:** `python producer/frutitoons.py --duration 60 --voice-file /ruta/a/narracion.wav` acepta una narración completa WAV/MP3/M4A y la mezcla con música/efectos.

### Por qué no se reutiliza `voz.wav` del ZIP

El archivo del ZIP dura 43.28 segundos y corresponde a la narración de demostración «La fregona». No es una voz genérica ni encaja con los guiones variables de FrutiToons, así que no se copia como narrador fijo. Se mantiene el sistema eSpeak existente y se habilita la voz propia. La sincronía palabra por palabra de una narración arbitraria requerirá alinear ese archivo con Whisper; los subtítulos actuales siguen siendo por escena.

### Alcance de la adaptación visual

El ZIP es un proyecto Remotion + Three.js con una composición de ejemplo de 44 segundos y un conjunto de escenas/personajes específico. Sus fuentes incluyen coordenadas, sujetos y tiempos de «La fregona», por lo que no se deben ejecutar como si fueran un generador universal de historias. Se conserva el diseño de audio y se documenta el patrón de dirección (planos por frase, cámara automática, revisión de colisiones y control de luces). La composición 3D completa todavía necesita convertirse en un worker aislado y un storyboard declarativo antes de conectarla a la cola del backend. No se copia la voz de demostración ni se mezclan dependencias Remotion/Three.js dentro del APK.


### Revisión visual de episodios
La producción diaria también genera una miniatura JPG del episodio y la publica como artifact separado para revisar el encuadre antes de descargar o compartir el MP4.

## Estudio Viral · Lizh4ck Videos 0.6.0

Nueva pestaña **Crear** con un asistente de 4 pasos en el teléfono, inspirado
en los patrones de CapCut, OpusClip, Descript, Captions, VEED, inVideo y el
flujo seguro de Kaloclip (investigación completa en `docs/estudio-viral.md`):

1. **Idea y plantilla**: 8 estructuras virales (gancho y revelación,
   frutinovela, antes/después, top 3, producto UGC, tutorial, historia en
   bucle y reacción) y generador de ganchos con puntuación y correcciones.
2. **Guion por escenas**: cada escena lleva lo que se ve, lo que se dice,
   cámara/acción y duración; editable, reordenable y con aviso de ritmo.
3. **Subtítulos y vista previa**: 5 estilos, palabra activa, vista previa
   9:16 con zonas seguras de TikTok/Reels/Shorts y revisión previa.
4. **Exportar y publicar**: render local MP4 por escenas sin marca de agua,
   proyecto JSON (`lizh4ck.viral.project.v1`) y paquete de publicación con
   título, portada, descripción, hashtags, comentarios y aviso de IA.

El productor (`producer/viral.py`) genera ganchos, escenas, subtítulos ASS
con karaoke por palabra en zona segura, paquete de publicación y prechequeo;
el episodio diario ya quema esos subtítulos e incluye todo en `episode.json`.
La producción diaria guarda episodio, miniatura, metadatos e historial antes
de subir a Supabase, para que un fallo de subida no pierda el episodio.
La skill del proyecto vive en `skills/frutitoons-viral/SKILL.md`.

### Personajes detallados por especie
`producer/characters.py` dibuja cada personaje con su forma real, textura de
piel (semillas de la fresa, pulpa y hueso del aguacate, poros de la naranja,
vetas del pepino, granos del elote, escamas de la pitaya, costillas de la
calabaza), volumen con luz y sombra, hojas o tallo, brazos, pies y rostro
completo con emociones. Se renderiza a 3x y se reduce con Lanczos; la textura
usa semilla fija por personaje para que la identidad no cambie entre episodios.

### Escenas con arte 3D
Si el repo trae `assets/personajes/<slug>.png` y `assets/escenarios/mansion.jpg`,
el productor compone cada escena estilo película animada (elenco de gala en la
mansión). Sin assets usa el dibujo procedural como respaldo. El elenco 3D son
14 personajes: Fresa, Aguacate, Mango, Zanahoria, Naranja, Pepino, Pitaya,
Tomate, Manzana, Elote, Limón, Calabaza, Uva y Piña.
