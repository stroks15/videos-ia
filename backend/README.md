# Lizh4ck backend

## Supabase remoto

Proyecto independiente de Lizh4ck Videos / FrutiToons Auto:

- Project ref: `dpaktzjyztailwbbiste`
- Región: `us-east-1`
- API URL: `https://dpaktzjyztailwbbiste.supabase.co`
- Estado comprobado: `ACTIVE_HEALTHY`

Esquema y seguridad aplicados:
- `public.generation_jobs`: trabajos, estado, progreso, costes y leases.
- `public.studio_settings`: límites iniciales de USD 5/día y USD 50/mes.
- RLS habilitado; tablas inaccesibles a `anon` y `authenticated`, permisos de servicio solo para `service_role`.
- RPC de claim, heartbeat, complete y fail restringidas a `service_role`. Se probó el ciclo RPC dentro de una transacción con rollback.
- Bucket privado `lizh4ck-renders`, límite de 500 MiB por objeto.
- La RPC complete ahora guarda una clave de objeto privada (`motion3d/<hash>/gh-<run-id>-<attempt>.mp4`), no una URL pública permanente. La API crea URLs firmadas de 15 minutos cuando consulta un trabajo completado.

La clave `SUPABASE_SERVICE_ROLE_KEY` no se almacena en Git ni en Android. Debe configurarse como secreto tanto en el backend como en GitHub Actions.

## API Motion3D desplegada en Supabase Edge Functions

La función `motion3d-api` está desplegada y activa en el proyecto remoto:

- Endpoint base: `https://dpaktzjyztailwbbiste.supabase.co/functions/v1/motion3d-api`
- `POST /api/jobs/motion3d`: valida el manifiesto, persiste en Supabase y despacha GitHub Actions.
- `GET /api/jobs/motion3d/:jobId`: consulta progreso y crea una URL firmada de 15 minutos para MP4 privados.
- La verificación JWT de gateway está desactivada deliberadamente porque la función valida su propio `Authorization: Bearer` con `MOTION3D_API_TOKEN`. Sin ese secreto la función responde 401; no es un endpoint abierto.

Configurar en Supabase Dashboard → Edge Functions → Secrets:
- `MOTION3D_API_TOKEN`: token aleatorio largo para la app Android.
- `MOTION3D_GITHUB_TOKEN`: fine-grained PAT con Actions: write en `stroks15/videos-ia`.
- `MOTION3D_GITHUB_REF`: `main` después de integrar el workflow en la rama por defecto.
- Opcional: `MOTION3D_GITHUB_REPOSITORY` y `MOTION3D_GITHUB_WORKFLOW`; sus valores predeterminados ya apuntan al repo y workflow de este proyecto.

Configurar también GitHub Actions → Secrets:
- `SUPABASE_URL=https://dpaktzjyztailwbbiste.supabase.co`
- `SUPABASE_SERVICE_ROLE_KEY`: clave privada de servidor del proyecto Supabase.

La función Edge y la API Express comparten el mismo contrato de manifiesto. La app Android ya trae prellenada la URL de la función Edge y puede descargar el MP4 firmado a su biblioteca local.

## Motion3D — flujo implementado en esta rama

1. `POST /api/jobs/motion3d` valida el manifiesto con Zod y calcula un ID determinista.
2. La API consulta si el trabajo ya existe; si no, lo persiste en Supabase antes de despachar.
3. El módulo de despacho solo permite un job ID validado y toma repo, workflow y ref de variables del servidor.
4. `.github/workflows/motion3d-render.yml` reclama el trabajo con un lease de Supabase, renderiza con Three.js + Playwright, compone MP4 con FFmpeg y sube el objeto al bucket privado.
5. El worker completa el trabajo con su lease vigente. Si pierde el lease, no puede marcarlo como completado.
6. `GET /api/jobs/motion3d/:jobId` devuelve progreso y, al terminar, una URL firmada de 15 minutos.

El renderizador actual es procedural y seguro por plantilla: usa una de las diez plantillas allowlisted y no evalúa JavaScript generado por el prompt. Produce animación 3D de objetos/escenas, texto del prompt, voz eSpeak NG en español, música original de marimba y efectos CC0 adaptados de `kit-estudio-stickman.zip`. El MP4 se genera a la resolución solicitada y 30 FPS.

**Límites de esta primera versión del worker:** no genera un storyboard cinematográfico complejo a partir de lenguaje natural, no tiene modelos 3D de catálogo ni lip-sync, y la narración lee el prompt recibido (no un guion elaborado por IA). El worker no se ha ejecutado todavía contra un trabajo real desde la APK.

## Configuración requerida antes de activar el endpoint

### Backend
- `SUPABASE_URL`
- `SUPABASE_SERVICE_ROLE_KEY`
- `REDIS_URL` (sigue siendo necesario para los trabajos de episodios existentes)
- `CRON_SECRET`
- `MOTION3D_API_TOKEN`
- `MOTION3D_GITHUB_DISPATCH_ENABLED=true`
- `MOTION3D_GITHUB_TOKEN`: token fine-grained con permiso **Actions: write** para este repo.
- `MOTION3D_GITHUB_REPOSITORY=stroks15/videos-ia`
- `MOTION3D_GITHUB_WORKFLOW=motion3d-render.yml`
- `MOTION3D_GITHUB_REF=main` (o rama confiable donde exista el workflow)

### GitHub Actions secrets
Configurar en Settings → Secrets and variables → Actions:
- `SUPABASE_URL`
- `SUPABASE_SERVICE_ROLE_KEY`

No usar el token de dispatch dentro del APK. El token de Supabase service role tampoco debe aparecer en logs, artifacts, variables públicas o código cliente.

### Orden de activación
La Edge Function está desplegada, pero no procesará trabajos hasta configurar `MOTION3D_API_TOKEN` y `MOTION3D_GITHUB_TOKEN`. GitHub requiere que `motion3d-render.yml` exista en la rama por defecto antes de aceptar `workflow_dispatch`. El PR se mantiene en draft y no se fusiona automáticamente.

## Episodios existentes

Los flujos de episodios siguen usando BullMQ/Redis; esta migración solo mueve Motion3D a la cola durable de Supabase. No quitar Redis ni BullMQ hasta migrar y probar por separado los episodios.

## Arquitectura Android

El teléfono es cliente y biblioteca local; no se le asigna el render pesado. El worker usa GitHub Actions hosted runners. La integración de consulta/descarga en Android y la conexión a un backend HTTP desplegado siguen pendientes.

## Tests

```bash
cd backend
npm install
npm test
```

El workflow `.github/workflows/motion3d-worker-validation.yml` valida sintaxis JS, compilación Python y generación de audio offline. Esto no sustituye una prueba end-to-end real del worker.
