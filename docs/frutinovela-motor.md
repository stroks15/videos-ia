# Motor Frutinovela: análisis de referencias e integración

Fecha: 2026-12-22. Todo el contenido visible y hablado va en español.

## Videos analizados

1. **IA local en Android con Gemma y Ollama en Termux** (Comarca IA)
   https://youtu.be/dyMOfMeoRlI
   Idea aprovechable: generar guiones con un modelo local y gratuito en el
   teléfono o la PC, sin claves ni créditos. Integrado como adaptador
   opcional `guion_con_ollama()` en `producer/frutinovela_motor.py`: si
   Ollama no responde, el productor sigue con sus plantillas. No se integra
   nada "sin censura": el guion sigue las reglas del proyecto.

2. **Cómo ganar dinero con Muse** (Marciano Tech)
   https://youtu.be/BvASBynFXik
   Es contenido de monetización con enlaces de afiliado, VPN y "truco" de
   suscripción. No se integra ningún truco ni VPN. Lo único aprovechable es
   el enfoque comercial: cada episodio sale con paquete de publicación
   (título, portada, descripción, hashtags, primer comentario) que ya genera
   `producer/viral.py`, y la publicación sigue siendo manual con la cuenta
   del dueño.

3. **Frutinovelas con IA en 3 pasos** (Sam Forta, tutorial con Edimakor)
   https://youtu.be/xxab6PDPfg0
   Flujo del nicho: crear personajes fruta, generar imagen por escena,
   convertir imagen a video, añadir diálogo en español y publicar capítulos
   para Shorts/TikTok. Es el mismo flujo que ya ejecuta este proyecto, con
   una diferencia: aquí no se paga Edimakor ni créditos; los personajes son
   el elenco 3D propio, las escenas las compone el productor y las tomas
   hero se generan con Muse Image/Video cuando Edgar las pide.

4. **Monetiza Muse AI gratis en 25 días** (Nova Studio)
   https://youtu.be/Pq85Ff4NBCs
   Tutorial de flujo de trabajo con Muse: crear videos promocionales,
   mantener consistencia, automatizar producción y monetizar. Lo
   aprovechable ya está aplicado: consistencia de personajes por keyframes,
   producción automatizada diaria y paquete de publicación por episodio.
   Las promesas de ingresos y códigos del video no se toman como garantía.

## Resultado integrado

- `producer/frutinovela_motor.py`: motor modular con `Personaje`, `Toma`,
  `Escena` y `generar_escena_frutinovela(guion_escena)`. Genera primero los
  keyframes de casting para consistencia (@Image1, @Image2), encadena tomas
  de 5-10 s en 9:16 reanudando el contexto de la toma anterior, e incluye en
  cada prompt locomoción con peso y gravedad, microexpresiones de telenovela,
  interacción con el entorno y audio/diálogo en español latino con Foley.
- Piloto ejecutado el 2026-12-22: Valentina Fresa contra Don Mauricio
  Aguacate en calle urbana al atardecer, 2 tomas encadenadas de 10 s,
  episodio unido de 20 s en 720×1280 con audio.
- Aclaración de nombres: en Muse no existen `muse-image-2.0`,
  `muse-video-2.0`, endpoints `/v1/...` ni `MODEL_API_KEY`; los modelos son
  Muse Image y Muse Video y se invocan con las herramientas de medios del
  agente, sin clave. Por eso el motor prepara el plan y une tomas, y la
  generación la hace el agente (máximo 6 clips por mensaje).
- La producción diaria gratuita no cambia: sigue saliendo con el elenco 3D
  en la mansión, subtítulos karaoke y paquete de publicación. El motor
  frutinovela es la ruta hero para capítulos especiales.
