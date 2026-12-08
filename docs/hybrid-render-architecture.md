# Lizh4ck Videos — arquitectura híbrida de render (v1)

## Decisión adoptada

- **Android**: cliente de creación, seguimiento, descarga y biblioteca; nunca contiene secretos del servidor.
- **API**: recibe manifiestos validados, aplica autenticación y límites, registra el trabajo en Supabase y lo publica en Redis/BullMQ.
- **Supabase**: PostgreSQL para estado y metadatos; Storage para MP4, miniaturas, subtítulos y audio final.
- **Redis/BullMQ**: cola durable `motion3d`, reintentos y recuperación de trabajos.
- **Worker remoto**: proceso independiente del API, con Chromium/Playwright, Three.js/Remotion y FFmpeg. Puede ejecutarse en una máquina propia durante pruebas y migrarse después a un servidor dedicado sin cambiar Android.
- **Motores**: productor 2D actual, motor Three.js del ZIP taller-3d y motor Stickman/Remotion del ZIP kit-estudio-stickman. Cada motor se selecciona mediante un ID permitido; el prompt nunca se interpreta como código.

## Perfil híbrido recomendado

### Fase inicial de bajo costo
1. Mantener Android y el API actuales.
2. Usar Supabase para estado y almacenamiento de objetos.
3. Usar Redis compatible con BullMQ.
4. Ejecutar el worker en una máquina de desarrollo/servidor propio cuando haya trabajos, con concurrencia 1 y límites de duración, memoria y resolución.
5. Permitir render local Android como borrador de emergencia; no presentarlo como equivalente al render 3D.

Esta fase evita pagar por una máquina de render permanentemente encendida. El worker estará disponible solo cuando la máquina esté encendida; los trabajos esperan en Redis mientras tanto.

### Fase escalable
Mover el worker a una instancia Linux dedicada con Chromium, FFmpeg y almacenamiento temporal. Aumentar concurrencia solo después de medir RAM, CPU y duración por plantilla. API y Android no cambian.

GitHub Actions queda para CI, APK, pruebas y renders de muestra limitados; no será el consumidor permanente de Redis ni se usará como render ilimitado.

## Contrato del trabajo

El manifiesto `lizh4ck.motion3d.job.v1` es la única entrada del renderer. La API valida:
- motor y plantilla en allowlist;
- duración, FPS, resolución y relación de aspecto;
- texto de prompt con límites;
- perfil de voz, música y efectos;
- política que prohíbe ejecutar código de escena arbitrario.

El siguiente contrato interno del worker deberá ser versionado y contener: `job_id`, `manifest`, `attempt`, `trace_id`. La salida solo se acepta después de validar MP4 con ffprobe, duración, resolución, pista de audio cuando aplique y tamaño máximo.

## Pipeline de render

1. Worker reserva el trabajo y marca `processing`.
2. Convierte el manifiesto en storyboard JSON declarativo.
3. Valida storyboard contra esquema estricto: escenas, duración, cámara, personajes, objetos, acciones, luces y sonidos permitidos.
4. Renderiza con la plantilla aprobada; nunca evalúa JavaScript generado por el modelo.
5. Mezcla narración, música y efectos; alinea subtítulos y genera SRT/VTT.
6. Codifica MP4 H.264/AAC con FFmpeg y crea miniatura JPG.
7. Ejecuta ffprobe y validaciones de integridad.
8. Sube MP4 y derivados a Supabase Storage; persiste URLs, duración, resolución, tamaño y checksum.
9. Marca `completed` y Android descarga el MP4 con URL temporal/autorizada.
10. Ante error, guarda un código de error saneado y aplica reintentos limitados; nunca deja un trabajo indefinidamente como `queued`.

## Seguridad y operación

- Secretos solo en el API/worker: Supabase service role, Redis URL, token API y credenciales del bucket.
- El worker debe ejecutarse como usuario no privilegiado, con filesystem temporal, sin acceso a secretos no necesarios, sin red saliente salvo Redis/Supabase y sin montar el socket Docker.
- Límites iniciales: concurrencia 1, 16 s máximo para Motion3D actual, FPS/resolución según allowlist, timeout por trabajo y limpieza de temporales.
- No exponer puertos de Chromium ni endpoints de depuración.
- No usar URLs de salida arbitrarias: aceptar solo el bucket/proyecto configurado.
- No ejecutar comandos construidos desde prompts; no interpolar prompt en shell.
- Logs sin tokens, prompts privados ni URLs firmadas.

## Configuración por entorno

API:
- `SUPABASE_URL`
- `SUPABASE_SERVICE_ROLE_KEY`
- `REDIS_URL`
- `CRON_SECRET`
- `MOTION3D_API_TOKEN`

Worker:
- `SUPABASE_URL`
- `SUPABASE_SERVICE_ROLE_KEY` (solo si el worker actualiza filas/sube archivos)
- `REDIS_URL`
- `MOTION3D_WORKER_CONCURRENCY=1`
- `MOTION3D_JOB_TIMEOUT_MS`
- `MOTION3D_STORAGE_BUCKET=motion3d-renders`

No crear ni aplicar buckets/migraciones automáticamente desde el proceso worker. Primero revisar el proyecto Supabase real, sus políticas y su esquema.

## Criterios de aceptación antes de activar producción

- Un trabajo de prueba atraviesa Android → API → Redis → worker → Storage → Android.
- Dos trabajos idénticos no duplican render (idempotencia).
- El worker se reinicia y recupera trabajos pendientes.
- Un fallo de render termina en `failed` con error visible y reintentos limitados.
- El MP4 supera ffprobe y se reproduce en Android.
- Voz, música, efectos y subtítulos se validan en el archivo final.
- Un usuario no puede leer el archivo de otro usuario ni reutilizar una URL caducada.
- CI construye APK y ejecuta tests de esquema/worker; un render de humo usa una plantilla determinista.


## Perfil operativo seleccionado: teléfono Android de 4 GB, disponibilidad intermitente

El teléfono no es un host de render ni un worker auxiliar: por su RAM y disponibilidad, solo opera como cliente APK. El worker remoto es la ruta principal.

Para la primera instalación gratuita se propone una VM OCI Ampere A1 Always Free (hasta 2 OCPU y 12 GB RAM totales, sujeto a elegibilidad/capacidad regional), Ubuntu ARM64 y concurrencia 1. La API Node, Redis y el worker deben compartir inicialmente la VM o una red privada; el Redis actual enlazado a loopback no es accesible desde una API alojada fuera de esa máquina. Si se conserva la API en Vercel, antes habrá que elegir Redis gestionado compatible con BullMQ o conectividad privada segura; nunca abrir Redis a Internet.

El primer perfil de render se limita a 720p, 24–30 FPS y 8–16 s. La compatibilidad ARM64 de Playwright/Chromium, FFmpeg, Three.js y Remotion debe verificarse con un render de humo; no se activa un motor si no pasa. El plan de instalación paso a paso está en [worker-deployment-phone-4gb.md](worker-deployment-phone-4gb.md).

El provisionamiento de OCI, cualquier aceptación de condiciones, tarjeta, cambio de facturación o despliegue real queda a cargo del propietario y requiere su intervención. No se han creado recursos cloud ni se ha activado facturación.

## Estado real al crear este documento

La API y el manifiesto Motion3D existen; el consumidor de la cola, el renderer genérico Stickman/Three.js, la subida a Storage y la descarga remota Android todavía deben implementarse. Este documento fija el diseño y los criterios; no declara el render remoto operativo.
