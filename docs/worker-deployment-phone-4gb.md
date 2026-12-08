# Lizh4ck Videos — worker gratuito para teléfono Android de 4 GB

## Decisión

El teléfono Android (4 GB RAM, disponibilidad intermitente) será solo el panel de control. No ejecutará Chromium, Remotion, Three.js, FFmpeg, Redis ni procesos de worker persistentes.

**No se usará Oracle Cloud.** Tampoco se confundirá Renderworks.jp con Render.com:
- **Renderworks.jp** es el conector de gestión de proyectos, agenda y pagos del usuario. Los conectores disponibles no aprovisionan servidores, contenedores ni workers; por tanto no sirve como hosting de Lizh4ck.
- **Render.com** sí es una plataforma de hosting, pero su nivel gratuito no es adecuado para renderizado de video: los servicios gratuitos tienen 512 MB RAM, se suspenden tras 15 minutos sin tráfico, carecen de disco persistente y no admiten Background Workers gratuitos. Su Key Value gratuito tiene 25 MB y no persiste datos al reiniciar.

La ruta gratuita más adecuada para renders bajo demanda es **GitHub Actions con runners hospedados**, usando la cuota gratuita disponible para repositorios públicos, como worker efímero por trabajo. Render.com puede alojar una API ligera de pruebas, pero no el worker de video.

## Arquitectura objetivo sin servidor permanente

1. APK Android: crea trabajos, consulta estado, descarga y comparte. Nunca contiene tokens de GitHub, Supabase service-role o Redis.
2. API ligera: valida manifiestos, autentica y registra solicitudes. Puede permanecer en el hosting API actual; Render.com Free es una alternativa para pruebas, sujeto a suspensión.
3. Supabase PostgreSQL: fuente duradera de verdad para trabajos y estados. Los trabajos no pueden depender únicamente de una cola en memoria.
4. GitHub Actions: el backend solicita una ejecución workflow_dispatch con el ID del trabajo. El token de GitHub vive solo como secreto del backend; nunca en el APK ni en el repositorio.
5. Runner hospedado Ubuntu: obtiene el trabajo desde Supabase, ejecuta un único render, valida el MP4 con ffprobe, sube el resultado a Supabase Storage y actualiza estado/progreso.
6. APK: consulta el estado en API y descarga el archivo mediante URL firmada de corta duración.

GitHub Actions no es un consumidor permanente de BullMQ: cada ejecución es efímera. La cola durable se conserva en Supabase y las ejecuciones se despachan bajo demanda. Debe existir recuperación para trabajos que queden en queued si una ejecución no arranca.

## Perfil de render inicial

- Un trabajo por ejecución; concurrencia global limitada.
- Empezar con 720p, 24 FPS y 8–16 segundos.
- Cachear dependencias de Node/Python cuando sea seguro.
- Chromium/Playwright y FFmpeg se instalan en cada runner o se usan versiones fijadas/caché controlada.
- Primer hito: render determinista de humo, sin IA ni código generado.
- Después habilitar plantillas Three.js allowlisted; Stickman/Remotion se activa solo tras validar su instalación y memoria.
- Los runners hospedados estándar para repositorios públicos tienen una cuota distinta de las instancias gratuitas de Render; revisar límites actuales y evitar asumir disponibilidad ilimitada de GPU o almacenamiento.

## Qué hacer con Redis/BullMQ existente

El backend actual encola Motion3D en Redis/BullMQ. Esto no se puede trasladar sin cambios a un runner efímero:
- Render Key Value Free puede ser útil como caché/señal temporal, pero no como única cola durable: es de 25 MB y pierde estado al reiniciar.
- No abrir Redis a Internet.
- Antes de activar Actions como worker, implementar un patrón de despacho idempotente: registrar el trabajo en Supabase, disparar el workflow y reconciliar estados si el despacho falla.
- Mantener BullMQ solo si posteriormente se instala un Redis persistente y accesible de forma privada; no es requisito para el primer worker efímero.

## Render.com: uso limitado recomendado

Render Free puede servir para alojar una API ligera de pruebas si se acepta el arranque en frío y la pérdida del filesystem local. No debe ejecutar el renderer ni guardar el único estado de los trabajos. La API debe depender de Supabase para persistencia.

No se debe seleccionar un plan de pago, añadir disco persistente o activar servicios facturables sin autorización expresa del propietario.

## Instalación gratuita — flujo operativo

1. Mantener el repositorio público stroks15/videos-ia y la rama protegida de desarrollo; no usar secretos en el APK.
2. Revisar permisos de GitHub Actions y configurar un secreto de backend para despachar workflows. No exponerlo a builds de PR ni a forks.
3. Añadir un workflow dedicado workflow_dispatch que acepte solo un job_id validado, use checkout de una rama de confianza y ejecute un renderer de humo.
4. Implementar la reserva idempotente del trabajo en Supabase y la actualización de estados queued → processing → completed/failed.
5. Configurar los secretos Supabase únicamente en GitHub Actions Secrets y/o backend, con permisos mínimos.
6. Subir artefactos finales a Supabase Storage; los artifacts de Actions serán solo diagnóstico temporal, no biblioteca permanente.
7. Añadir timeout, cancelación, reintentos limitados, límite de tamaño, limpieza y validación ffprobe.
8. Conectar APK a la consulta de estado y descarga firmada.
9. Probar pérdida de red del teléfono: el trabajo debe continuar en GitHub aunque el móvil esté desconectado.
10. Probar fallo o ausencia de ejecución: el trabajo debe poder recuperarse sin duplicar el render.

## Seguridad para repositorio público

- No usar runners self-hosted conectados a PRs de forks.
- No ejecutar scripts aportados por usuarios ni código JavaScript generado por IA.
- No interpolar prompts en shell; pasar datos como JSON validado.
- El workflow solo ejecuta código de rama de confianza y plantillas allowlisted.
- Permisos mínimos contents: read; habilitar actions: write solo en el backend/token que despacha ejecuciones si es estrictamente necesario.
- Secretos de Supabase/GitHub nunca se imprimen en logs.
- Usar URL firmada de Storage con caducidad y comprobar autorización del usuario.

## Estado real y próximos hitos

1. Diseño de worker efímero: documentado.
2. Cambiar persistencia de cola a patrón durable Supabase + despacho Actions: pendiente.
3. Workflow de render de humo: pendiente.
4. Worker Three.js genérico y Stickman/Remotion: pendientes.
5. Subida Storage y descarga APK: pendientes.
6. Producción: no habilitar hasta completar Android → API → Supabase job → GitHub runner → Storage → Android.

## Fuentes

- Render Free: https://render.com/docs/free
- Render pricing: https://render.com/pricing
- GitHub-hosted runners: https://docs.github.com/en/actions/hosting-your-own-runners
- GitHub self-hosted runner security: https://docs.github.com/en/actions/security-for-github-actions/security-guides/security-hardening-for-github-actions
