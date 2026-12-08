# FrutiToons Auto — reconstrucción del productor de Frutinovelas

## Objetivo de producto

La APK debe poder iniciar una producción completa con una sola acción. El usuario no debe editar escenas, abrir GitHub Actions ni descargar artifacts manualmente. El sistema genera el guion, planifica escenas, anima personajes, sintetiza/mezcla audio, renderiza MP4, publica en el bucket privado y actualiza la biblioteca.

## Estado comprobado en main (auditoría 2026-12-08)

- `producer/frutitoons.py` crea seis imágenes Pillow por episodio y las convierte en clips con zoompan. Los personajes son círculos con ojos y boca; no tienen rig ni acciones corporales.
- El guion se compone de seis frases fijas derivadas de una plantilla. No existe un storyboard con acciones temporizadas.
- La voz predeterminada es eSpeak NG. Los perfiles cambian pitch/speed, pero no son voces neuronales distintas.
- `.github/workflows/daily-free-production.yml` tiene cron y workflow_dispatch, pero no recibe una solicitud autenticada originada desde la APK.
- La APK presenta la biblioteca cloud y Motion3D Studio. No tiene una pantalla/acción de «Generar frutinovela».
- La biblioteca Supabase Auth y el catálogo privado son una ruta independiente; no deben confundirse con el productor.
- Motion3D es un motor separado para trabajos Three.js. No convierte automáticamente los guiones de frutinovelas en episodios animados.

## Arquitectura objetivo

1. **APK / cliente autenticado**
   - Botón «Generar episodio».
   - Envía parámetros limitados (tema opcional, duración, formato) junto con el access token Supabase.
   - Consulta estado y descarga el MP4 final automáticamente.
   - Nunca contiene service-role key, PAT de GitHub ni token maestro.

2. **API de producción**
   - Verifica el access token con Supabase Auth.
   - Valida y limita solicitudes por usuario.
   - Crea un registro de trabajo con identificador único e idempotente.
   - Dispara un workflow dedicado de Frutinovelas usando credenciales solo del servidor.
   - Expone estado/progreso y metadatos del resultado.

3. **Motor narrativo**
   - Genera un guion estructurado, no una lista de frases.
   - Cada escena declara ubicación, personajes, diálogo, intención emocional, acciones, props, duración y plano.
   - Mantiene fichas de personajes y continuidad entre episodios.
   - Valida duración, coherencia y ausencia de escenas repetidas.

4. **Motor visual**
   - Primera etapa: animación 2D procedural con rigs reutilizables, poses, ciclos de caminar/correr, gestos, lip-sync aproximado y fondos multicapa con cámara.
   - Segunda etapa: integración del flujo 3D de Three.js para episodios/escenas que requieran profundidad y cámara 3D.
   - Los ZIP `kit-estudio-stickman.zip` y `taller-3d.zip` se usan como referencias y componentes auditados; no se presupone que sus recursos sean directamente compatibles sin revisar licencias, dependencias y estructura.
   - La generación de imágenes/video mediante modelos generativos se considera un backend opcional separado. No se presenta como gratuito o ilimitado si depende de APIs/modelos con coste o hardware específico.

5. **Audio**
   - Diálogo por personaje, voces configurables, mezcla de música y efectos, ducking, normalización y subtítulos.
   - eSpeak NG puede mantenerse como fallback offline, no como resultado premium por defecto.
   - No usar audio demo como voz final.

6. **Render y publicación**
   - Render de borrador para validar guion/escenas y render final.
   - FFmpeg produce MP4 H.264/AAC vertical 1080x1920, 30 fps objetivo (o perfil de salida explícito).
   - Validar duración, resolución, fps, audio, subtítulos, tamaño mínimo y decodificación completa.
   - Subir MP4 y thumbnail al bucket privado `lizh4ck-renders/frutinovelas/`.
   - Publicar metadata individual por episodio (no sobrescribir un único `episode.json` global).

## Secuencia de implementación

### Fase 0 — seguridad y contrato
- Mantener Auth y biblioteca existentes.
- Crear API autenticada de jobs de frutinovela, separada de las rutas Motion3D.
- Usar service-role y GitHub token solo en Edge Function secrets.
- Aplicar rate limit, cuota por usuario, límites de duración y protección idempotente.

### Fase 1 — producción bajo demanda
- Añadir workflow dedicado con input `job_id` y parámetros validados.
- Persistir estado: queued → rendering → uploading → completed / failed.
- La APK inicia y observa el trabajo, y descarga el resultado cuando está listo.
- Mantener el cron diario como productor programado independiente.

### Fase 2 — motor visual animado 2D
- Definir rigs y atlas de personajes con identidad persistente.
- Construir storyboard de escenas con acciones temporizadas.
- Renderizar movimiento real por frame; eliminar el patrón de una imagen fija por escena con zoompan.
- Agregar pruebas visuales y un episodio de referencia.

### Fase 3 — calidad narrativa y sonora
- Guion con diálogos y turnos naturales, no seis frases.
- Audio por personaje, sincronización de boca y efectos por acción.
- Control de calidad audiovisual y continuidad.

### Fase 4 — integración 3D y modelos generativos opcionales
- Reutilizar el worker Three.js donde aporte valor.
- Incorporar generación de assets/video con proveedor/modelo configurable y límites transparentes.
- Mantener un modo offline/procedural para evitar que la app dependa obligatoriamente de APIs de pago.

## Criterios de aceptación (no negociables)

- Desde la APK autenticada se puede pulsar «Generar episodio» y el trabajo comienza sin abrir GitHub.
- La API rechaza solicitudes sin sesión válida.
- El usuario ve estados reales del job; no se simula progreso.
- El episodio contiene varias escenas visualmente distintas y acciones corporales animadas, no imágenes fijas con zoom.
- Diálogos y voces están sincronizados razonablemente; subtítulos legibles.
- El MP4 se valida con ffprobe y se decodifica de principio a fin.
- El archivo se guarda en Storage privado, aparece en el catálogo y se reproduce desde la APK.
- Se conserva la biblioteca/Auth actual y no se publican secretos en cliente, logs ni artifacts.

## Riesgos y dependencias pendientes

- Confirmar secrets de GitHub Actions para Supabase Storage (solo comprobar existencia; nunca leer ni mostrar valores).
- Confirmar disponibilidad de los dos ZIP originales en el entorno de trabajo y revisar su contenido/licencias antes de copiar recursos.
- Definir si el modo de máxima calidad puede usar modelos generativos remotos; si no, la primera entrega será animación procedural 2D/3D, no video generativo neural.
- Medir duración real de render en runners disponibles y ajustar límites de timeout/concurrencia.
