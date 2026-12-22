---
name: frutitoons-viral
description: >
  Crear o mejorar videos cortos virales de FrutiToons/Lizh4ck (TikTok, Reels,
  Shorts): idea, gancho en 3 segundos, guion por escenas visual/audio/cámara,
  subtítulos por palabra en zona segura, paquete de publicación y prechequeo.
  Gratis y local primero; cualquier proveedor de pago exige vista previa de
  costo, confirmación e idempotencia.
---

# FrutiToons Viral

Flujo: idea → plantilla → gancho → escenas → subtítulos → revisión →
exportar → paquete de publicación. Todo en español.

## Reglas

1. **Gancho primero**: proposición en los primeros 3 segundos, 4-11 palabras,
   curiosidad o tensión y segunda persona. Genera varias opciones, ordénalas
   con `producer/viral.py: score_hook` y di que la puntuación es una guía,
   nunca una garantía de vistas.
2. **Escenas estructuradas**: cada escena lleva lo que se ve, lo que se dice,
   cámara/acción y duración. La primera escena dura máximo 4 segundos.
   Revisa el ritmo de lectura (avisos de `reading_warnings`).
3. **Subtítulos por palabra** en grupos cortos, grandes y dentro de la zona
   segura (ASS karaoke de `build_ass`, MarginV 340 en 1080×1920). Nada
   importante abajo ni a la derecha: ahí van descripción y botones.
4. **Cierre con acción**: pregunta, guardado, parte 2 o bucle que conecta con
   la primera frase.
5. **Prechequeo antes de publicar**: gancho, duración 15-90 s, ritmo, cierre,
   subtítulos, título, portada de 3-5 palabras, descripción, hashtags, primer
   comentario y aviso de contenido generado por IA si la plataforma lo pide.
   Publicar siempre lo decide la persona; nunca a ciegas.
6. **Gratis primero**: render local y productor offline antes que cualquier
   API de pago. Si se propone un proveedor de pago (Kaloclip, Kling, Veo):
   primero vista previa con el costo exacto, confirmación explícita y clave
   de idempotencia; si un envío no confirma su resultado, se reintenta con la
   misma clave y jamás se reenvía a ciegas. Un trabajo en cola se consulta,
   no se reenvía.
7. **Personajes estables**: mismo aspecto y voz entre episodios; no mezclar
   identidades ni reutilizar voces de demostración ajenas.
8. **Honestidad de estado**: distinguir borrador local, render terminado,
   subido a la biblioteca y publicado. Un fallo de subida no debe perder el
   episodio: guarda primero el archivo y los metadatos.
