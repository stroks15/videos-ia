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

4. **Motor visual — decisiones basadas en la inspección de ambos ZIP (2026-12-08)**

   **Taller 3D (motor principal recomendado para FrutiToons 3D)**
   - Incluye un motor Three.js propio en `motor/pagina/motor.js`, un renderizador Python Playwright + FFmpeg en `motor/hacer.py`, preparación del entorno en `motor/preparar.py`, medición de movimiento/planos en `motor/medir.py` y diez escenas de referencia con sus `escena.js`, fichas y MP4.
   - Contrato de escena: `export const ajustes` y `export function crear(THREE, ctx)`; la escena devuelve `pintar(t)`. La regla clave es que cada frame depende únicamente de `t`, por lo que se puede renderizar de forma determinista y en cualquier orden.
   - El motor ya contempla 16:9, 9:16, 1:1 y 4:5, cámara por claves, movimiento, profundidad de campo, bloom, tone mapping, gradación y render acelerado por GPU con fallback SwiftShader por CPU.
   - Esto es una base más directa para personajes de fruta 3D: crear modelos compuestos (cuerpo/fruta, ojos, boca, brazos, piernas), rigs/jerarquías y acciones parametrizadas dentro de escenas Three.js. Las diez escenas son referencias de iluminación, cámara, materiales y composición; no se deben reutilizar literalmente sus historias ni objetos.
   - El renderizador requiere Python, Playwright/navegador, FFmpeg y WebGL; en CPU el render puede ser lento y el motor rebaja efectos. El hecho de que exista fallback no garantiza tiempos adecuados en GitHub-hosted runners: hay que medir.

   **Kit Estudio Stickman (motor alternativo 2.5D y referencia de actuación)**
   - Es un proyecto Remotion 4 + React 19 + Three.js 0.186 + React Three Fiber 9.8, en 1080x1920 y 30 fps. Renderiza composición Remotion mediante Chromium.
   - Sus personajes no son modelos 3D: son ilustraciones 2D tipo recorte/cartulina que miran a cámara, montadas en un mundo 3D; el cuerpo invisible sirve para sombras/colisiones. Por eso no se debe vender como «fruta 3D» sin rediseñar la capa de arte.
   - Aporta una estructura de poses articuladas (brazos, piernas, manos objetivo, giro/cabeza), movimiento de caminar, respiración/parpadeo, gestos, cámara por sujeto/plano y salas con estados temporales. Es reutilizable como referencia o motor de un estilo visual 2.5D.
   - Aporta revisión automática por fotogramas para detectar colisiones, manos fuera de alcance, encuadres cortados y luces quemadas; además genera hojas de contacto para revisión visual.
   - El banco `tools/banco` declara efectos CC0 1.0 en `LICENCIAS.md`; puede reutilizarse con atribución no requerida según esa declaración, conservando el archivo de licencia. La música procedural de `tools/sonidos.py` puede regenerarse. No copiar `public/stickman/voz.wav` como voz de personaje: es un archivo de voz de muestra sin una licencia de redistribución identificada en el ZIP.
   - Su `SKILL.md` indica explícitamente que los personajes son dibujos, no deben convertirse a piezas 3D y que se debe pasar `npm run revisar` antes del render final.

   **Decisión de integración**
   - No mezclar ambos renderizadores en el mismo primer prototipo. Usar Taller 3D como motor principal del piloto de frutinovela 3D; aprovechar del Kit Stickman la planificación de planos, poses/actuación, revisión de fotogramas y banco de efectos CC0, adaptando esos conceptos a personajes fruta.
   - Mantener el estilo Stickman como un perfil artístico 2.5D opcional posterior, no como sustituto del modo 3D.
   - Las licencias verificadas en el ZIP 3D declaran Three.js y addons MIT, e Inter/Archivo Black OFL 1.1. Preservar sus avisos de licencia. Antes de copiar archivos completos, hacer una auditoría de dependencias/versiones y conservar los avisos.
   - La generación de imágenes/video mediante modelos generativos se considera un backend opcional separado. No se presenta como gratuita o ilimitada si depende de APIs/modelos con coste o hardware específico.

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

### Fase 2 — piloto visual 3D con Taller 3D
- Adaptar el contrato `ajustes/crear/pintar(t)` a un paquete de escenas de Frutinovelas.
- Crear un primer personaje fruta con jerarquía articulada y acciones reutilizables (caminar, correr, saltar, hablar, señalar, reaccionar).
- Construir al menos dos escenarios propios y una escena de diálogo con dos personajes.
- Generar boceto, medir movimiento y revisar hoja de contacto antes del MP4 final.
- Medir tiempo de render y consumo en runner real antes de elegir duración/resolución de producción.

### Fase 3 — actuación 2.5D y control de calidad
- Adaptar el modelo de poses/gestos y la cámara por planos del Kit Stickman a un contrato de actuación independiente del estilo visual.
- Incorporar revisión automática de colisiones, manos/objetos, encuadre y luces quemadas.
- Mantener el perfil 2.5D como estilo seleccionable; no imponer el look de stickman a todos los episodios.

### Fase 4 — calidad narrativa y sonora
- Guion con diálogos naturales y acciones vinculadas a cada línea, no seis frases.
- Audio por personaje, sincronización de boca y efectos por acción.
- Reutilizar solo el banco de efectos CC0 declarado y preservar sus licencias; generar/seleccionar voces por separado.
- Control de calidad audiovisual, continuidad de personajes y variación de planos.

### Fase 5 — modelos generativos opcionales
- Incorporar generación de assets/video con proveedor/modelo configurable y límites transparentes.
- Mantener un modo procedural para que la app no dependa obligatoriamente de APIs de pago.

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
- Los dos ZIP ya fueron inspeccionados. Antes de copiar módulos completos, resolver compatibilidad: Stickman usa Remotion 4 / Three 0.186 y Taller 3D trae un motor propio basado en Three 0.170 con renderer Python; no se deben mezclar versiones sin aislamiento.
- Definir si el modo de máxima calidad puede usar modelos generativos remotos; si no, la primera entrega será animación procedural 2D/3D, no video generativo neural.
- Medir duración real de render en runners disponibles y ajustar límites de timeout/concurrencia.
