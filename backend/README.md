# Lizh4ck backend

## Supabase remoto creado

Proyecto independiente para Lizh4ck Videos / FrutiToons Auto:

- Project ref: `dpaktzjyztailwbbiste`
- Región: `us-east-1`
- API URL: `https://dpaktzjyztailwbbiste.supabase.co`
- Estado verificado: `ACTIVE_HEALTHY`

Se inicializó el esquema remoto:
- `public.generation_jobs`: registro de trabajos, progreso, coste, salida y leases.
- `public.studio_settings`: límites de presupuesto iniciales de USD 5/día y USD 50/mes.
- RLS habilitado en ambas tablas; acceso de tablas revocado a `anon` y `authenticated`, con permisos para `service_role`.
- Funciones RPC de claim, heartbeat, complete y fail para leases Motion3D, ejecutables solo por `service_role`. Las tres migraciones están aplicadas en el proyecto remoto y las cuatro RPC se probaron dentro de una transacción con rollback (sin dejar trabajos de prueba).
- Bucket privado `lizh4ck-renders`, límite de 500 MiB por objeto y tipos permitidos MP4, PNG, audio, VTT y JSON.

La creación del proyecto tuvo coste cotizado de USD 0. No se guardaron claves secretas en GitHub ni en el APK. Configura `SUPABASE_SERVICE_ROLE_KEY` solo como secreto del backend.

## Motion3D API — estado actual

- `POST /api/jobs/motion3d`: valida el manifiesto y actualmente encola en Redis/BullMQ.
- `GET /api/jobs/motion3d/:jobId`: consulta estado persistido y cola BullMQ.
- El identificador `m3d-…` es determinista para que reintentar el mismo contenido no cree otro trabajo.
- El manifiesto limita plantillas, duración, proporción, resolución y opciones de audio.

**Importante:** el backend todavía requiere `REDIS_URL`; las RPC de Supabase ya existen, pero el servidor aún no está migrado para usarlas como cola principal. El despachador de GitHub Actions está preparado como módulo aislado, pero aún no está conectado a la ruta pública. No activar `MOTION3D_GITHUB_DISPATCH_ENABLED` hasta que exista el workflow de render y el worker real.

## Configuración del backend

Variables:
- `SUPABASE_URL`: URL del proyecto anterior.
- `SUPABASE_SERVICE_ROLE_KEY`: secreto de servidor, nunca en cliente Android.
- `REDIS_URL`: Redis para los flujos BullMQ que siguen activos.
- `CRON_SECRET` y `MOTION3D_API_TOKEN`: tokens separados y aleatorios.
- Variables `MOTION3D_GITHUB_*`: solo cuando el workflow de render esté implementado y revisado.

El archivo `.env.example` contiene la URL pública del proyecto, pero no incluye claves privadas.

## Arquitectura objetivo

El teléfono de 4 GB será solo cliente. La ruta objetivo es:
1. Android envía un manifiesto JSON validado.
2. Backend registra el trabajo en Supabase con idempotencia.
3. GitHub Actions hosted runner reclama un lease y procesa el trabajo.
4. El worker genera MP4, miniatura, subtítulos y audio.
5. Los artefactos se suben al bucket privado.
6. Android consulta el progreso y descarga el resultado mediante URL firmada.

Documentos:
- `docs/hybrid-render-architecture.md`
- `docs/worker-deployment-phone-4gb.md`
- `docs/motion3d-github-actions-smoke.md`

## Lo que aún falta para producción

- Migrar el endpoint Motion3D de BullMQ a la cola durable Supabase + despacho GitHub.
- Crear workflow de render real (el workflow actual es solo smoke y no genera video).
- Implementar worker aislado Three.js + Playwright + FFmpeg con plantillas declarativas allowlisted.
- Generar voz, música, efectos y subtítulos de verdad; la metadata de audio validada no equivale a una mezcla terminada.
- Subir artefactos al bucket privado y emitir URLs firmadas.
- Conectar progreso, historial y descarga desde Android.
- Probar end-to-end desde APK hasta MP4 descargable.

No se debe ejecutar JavaScript arbitrario generado por IA. El worker debe aceptar storyboard JSON declarativo y plantillas aprobadas.

## Tests

```bash
npm install
npm test
```
