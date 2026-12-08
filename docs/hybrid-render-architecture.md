# Lizh4ck Videos — arquitectura híbrida de render (v2)

## Decisión adoptada

- **Android**: cliente de creación, seguimiento, descarga y biblioteca. El teléfono de 4 GB y disponibilidad intermitente no renderiza en segundo plano.
- **API**: valida manifiestos, autentica y registra trabajos. No ejecuta Chromium ni FFmpeg.
- **Supabase PostgreSQL**: fuente duradera de verdad para trabajos, estados, intentos y metadatos.
- **GitHub Actions**: worker efímero bajo demanda, una ejecución por trabajo. El runner hospedado procesa el trabajo y termina; no es un consumidor permanente de Redis.
- **Supabase Storage**: MP4, miniaturas, subtítulos y audio final.
- **Render.com**: opción para alojar una API ligera de prueba, no para el renderer gratuito.
- **Renderworks.jp**: conector de gestión de proyectos/agenda del usuario, no proveedor de infraestructura de hosting.
- **Motores**: productor 2D actual, Three.js del ZIP taller-3d y Stickman/Remotion del ZIP kit-estudio-stickman. Selección por ID permitido; nunca ejecutar código arbitrario generado por el prompt.

## Por qué no Render Free como worker

Render Free ofrece 512 MB RAM para servicios web, suspensión tras 15 minutos sin tráfico, filesystem efímero y no admite Background Workers en el nivel gratuito. Su Key Value gratuito es de 25 MB y no persiste datos al reiniciar. Es inadecuado para Chromium/Three.js/Remotion/FFmpeg y no debe ser la única cola durable.

Render Free puede alojar una API de prueba si se acepta el arranque en frío. La persistencia real debe permanecer en Supabase.

## Arquitectura gratuita bajo demanda

1. APK envía el manifiesto a la API.
2. API valida esquema, autenticación, cuotas e idempotencia.
3. API registra el trabajo en Supabase como queued.
4. Backend despacha un workflow de GitHub Actions con solo el identificador del trabajo.
5. Runner Ubuntu hospedado obtiene y reserva el trabajo mediante operación atómica/RPC en Supabase.
6. Runner valida el manifiesto y renderiza con motor allowlisted.
7. FFmpeg codifica MP4; ffprobe verifica integridad, duración, resolución y audio.
8. Runner sube MP4 y derivados a Supabase Storage y actualiza el trabajo a completed.
9. APK consulta estado y obtiene una URL firmada de corta duración.
10. Si el workflow no arranca o falla, un reconciliador devuelve el trabajo a cola/reintento sin duplicar un render completado.

La ejecución de GitHub Actions es efímera. Supabase es el registro durable; no se dependerá de memoria del runner ni de Redis gratuito no persistente.

## Migración desde BullMQ actual

La implementación actual de Motion3D en backend/src/server.js usa BullMQ/Redis. No es compatible directamente con un runner efímero que arranca por workflow_dispatch. Antes de activar este modelo hay que:
- inspeccionar la migración y esquema real de generation_jobs;
- definir estados, lease/lock, intentos, timestamps y clave idempotente;
- implementar reserva atómica (RPC o transacción segura) y recuperación de leases expirados;
- implementar despacho de workflow con token guardado solo en backend;
- impedir doble render cuando la API reintenta el despacho;
- retirar BullMQ del flujo Motion3D solo después de validar el reemplazo. No borrar Redis ni alterar otros flujos de episodios que aún dependan de él.

Render Key Value Free no sustituye una cola durable. No abrir Redis a Internet.

## Perfil de render inicial

- Un trabajo por ejecución y concurrencia global limitada.
- Empezar con 720p, 24 FPS y 8–16 segundos.
- Render de humo determinista antes de conectar IA.
- Instalar/usar versiones fijadas de Node, Python, Playwright/Chromium y FFmpeg.
- Activar primero Three.js con plantillas allowlisted; habilitar Stickman/Remotion solo después de validar dependencias y memoria.
- No asumir GPU ni capacidad ilimitada. Medir tiempo, uso de RAM y artefactos por plantilla.
- Mantener los MP4 finales en Supabase Storage; artifacts de Actions solo para diagnóstico temporal.

## Contrato del trabajo

El manifiesto lizh4ck.motion3d.job.v1 es la única entrada del renderer. La API y el worker validan:
- motor y plantilla en allowlist;
- duración, FPS, resolución y relación de aspecto;
- prompt con límites;
- perfil de voz, música y efectos;
- storyboard JSON declarativo estricto;
- prohibición de evaluar JavaScript/código generado por IA.

El contrato interno del worker contiene job_id, manifest, attempt y trace_id. La salida solo se acepta tras ffprobe y validaciones de tamaño y contenido.

## Seguridad

- El token de GitHub que despacha workflows solo existe en backend como secreto; nunca en APK ni logs.
- Supabase service-role solo en backend/runner como secret, con permisos mínimos y nunca en el cliente Android.
- El workflow solo procesa código de una rama de confianza; no exponer secretos a PRs de forks.
- No usar runners self-hosted para repositorio público con PRs no confiables.
- No ejecutar scripts enviados por usuario ni JavaScript generado por modelo.
- No interpolar prompts en shell; transportar JSON validado.
- Limitar salida de red, tamaño de artefactos, duración y reintentos.
- Bucket privado y URL firmada con caducidad; verificar propiedad del trabajo.
- Logs sin tokens, prompts privados ni URLs firmadas.

## Configuración por entorno

API:
- SUPABASE_URL
- SUPABASE_SERVICE_ROLE_KEY
- MOTION3D_API_TOKEN
- GITHUB_ACTIONS_DISPATCH_TOKEN (solo si el backend despacha el workflow)
- GITHUB_WORKFLOW_ID / rama de confianza

Runner GitHub Actions:
- SUPABASE_URL
- SUPABASE_SERVICE_ROLE_KEY (secret de Actions; nunca APK)
- MOTION3D_STORAGE_BUCKET=motion3d-renders
- MOTION3D_JOB_TIMEOUT_MS

No crear ni aplicar migraciones/buckets automáticamente. Primero revisar la estructura y políticas reales de Supabase y preparar una migración revisable.

## Criterios de aceptación

- Android → API → Supabase job → workflow → runner → Storage → Android.
- Dos despachos del mismo trabajo no generan dos renders.
- Pérdida de conexión del teléfono no cancela el render.
- Runner cancelado o fallido deja estado recuperable y error saneado.
- MP4 supera ffprobe y se reproduce en Android.
- Audio/subtítulos se verifican en el archivo final.
- Un usuario no puede descargar archivos de otro usuario.
- CI prueba esquema, reserva idempotente, despacho y render de humo determinista.

## Estado real

La API y el manifiesto Motion3D existen, y el flujo actual usa BullMQ/Redis. El cambio a Supabase como cola durable y GitHub Actions como worker efímero está diseñado pero aún no implementado. El renderer genérico, Storage upload y descarga remota Android siguen pendientes. No se declara render remoto operativo.
