# Lizh4ck backend

## Motion3D API — implementación actual

El estudio Android envía un manifiesto versionado:
- `POST /api/jobs/motion3d`: valida el esquema y las plantillas aprobadas y, en la implementación actual, encola en Redis/BullMQ (`motion3d`). El identificador `m3d-…` se calcula con el contenido semántico del manifiesto; `created_at` se excluye para que reintentar la misma solicitud no cree otro trabajo.
- `GET /api/jobs/motion3d/:jobId`: consulta estado y campos persistidos.

Configura `MOTION3D_API_TOKEN` en el servidor con un valor aleatorio largo. Introduce la URL HTTPS y el token en la pantalla Android 3D Studio. La app conserva el token solo en memoria de pantalla y nunca lo incrusta en el APK. No reutilices `CRON_SECRET` como token móvil.

Aplica `supabase/migrations/20261208_motion3d_jobs.sql` antes de habilitar los endpoints. La service-role de Supabase solo debe existir en servidor. Los manifiestos incluyen perfil de audio (eSpeak NG, marimba original Stickman, efectos CC0 y objetivo -16 LUFS), pero esos campos son metadata validada: todavía no demuestran que el render remoto mezcle audio.

## Arquitectura híbrida objetivo

El teléfono de 4 GB es únicamente cliente. La arquitectura gratuita propuesta usa:
- Supabase PostgreSQL como registro duradero de trabajos.
- GitHub Actions hosted runners como worker efímero bajo demanda, una ejecución por trabajo.
- Supabase Storage para MP4 y derivados.
- Render.com Free solo como posible API ligera de pruebas; no como worker de video.
- Renderworks.jp es un conector de gestión de proyectos/agenda, no hosting.

Documentos:
- `docs/hybrid-render-architecture.md`
- `docs/worker-deployment-phone-4gb.md`

## Despachador GitHub Actions — preparado, aún no conectado a la ruta pública

Se añadió `src/motion3d-github-dispatch.js` con validación estricta de ID, perfil, repositorio, workflow y ref. Usa la API oficial de GitHub y acepta únicamente respuestas HTTP 204. No devuelve cuerpos de error remotos para evitar filtrar diagnósticos sensibles.

Configuración prevista exclusivamente en el servidor:
- `MOTION3D_GITHUB_DISPATCH_ENABLED=true`
- `MOTION3D_GITHUB_TOKEN`: token de GitHub App o fine-grained token con permiso Actions: write limitado al repositorio.
- `MOTION3D_GITHUB_REPOSITORY=owner/repository`
- `MOTION3D_GITHUB_WORKFLOW=motion3d-render.yml`
- `MOTION3D_GITHUB_REF`: rama de worker permitida.

El despachador está aislado y cuenta con pruebas unitarias basadas en mocks (aún pendientes de ejecución), pero **todavía no está conectado a la API ni debe activarse**: el workflow de render aún no existe en la rama por defecto y el worker no está construido. No uses un token personal amplio ni guardes el token en Android.

## Migración pendiente — no activar aún

La API actual todavía usa Redis/BullMQ para Motion3D. GitHub Actions no puede actuar como consumidor permanente de esa cola. Antes de cambiar el flujo:
1. Inspeccionar esquema, políticas y migraciones reales de Supabase.
2. Revisar y probar la propuesta `supabase/migrations/20261208_motion3d_worker_leases.sql` para reserva atómica, heartbeat, finalización y recuperación de leases; todavía no se ha aplicado.
3. Conectar el despachador aislado a una ruta interna del backend, protegida y con idempotencia, cuando exista el workflow de render.
4. Crear el workflow de render de humo y validar la subida a Storage.
5. Conectar la descarga Android.
6. Retirar BullMQ solo del flujo Motion3D después de pruebas; no tocar otros flujos que dependan de Redis.

No se ha aplicado ninguna migración nueva ni se ha cambiado el proyecto Supabase remoto. No se ha desplegado infraestructura.

## Limitación actual

Este repositorio todavía no contiene un consumer/renderer remoto Motion3D completo. Un trabajo aceptado o encolado no equivale a un video terminado. El renderer deberá usar plantillas allowlisted y storyboard JSON declarativo; nunca ejecutar JavaScript arbitrario generado a partir de prompts.

## Tests

```bash
npm install
npm test
```
