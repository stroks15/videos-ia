# Motor gratuito de episodios

Este motor crea episodios con ilustraciones rasterizadas, expresiones, movimiento de cámara, narración offline y montaje FFmpeg. Se adaptó el diseño sonoro de `kit-estudio-stickman.zip`: música original de marimba generada durante cada render, más grabaciones reales CC0 para transiciones (`whoosh`), apariciones (`pop`) y remate (`logro`). La música queda al 16% bajo la voz, los efectos entre 16–18% y la mezcla final se normaliza a -16 LUFS.

La voz predeterminada sigue siendo eSpeak NG en español con perfiles estables de tono/velocidad por personaje. También se puede usar una narración completa propia con `--voice-file`. El ZIP trae `voz.wav` de 43.28 segundos para el ejemplo «La fregona»; no se usa como voz predeterminada porque cuenta esa historia concreta. La opción de voz propia y sus límites están documentados en `producer/assets/voice/README.md`.

## Ejecutar localmente
Requisitos: Python 3.11+, FFmpeg, espeak-ng y Pillow.
```bash
pip install -r producer/requirements.txt
python producer/frutitoons.py --duration 60
# Opcional: sustituir eSpeak NG por una narración propia completa
python producer/frutitoons.py --duration 60 --voice-file /ruta/a/narracion.wav
```
Salida: `output/*.mp4`, `output/*.srt` y `output/episode.json`. El MP4 incorpora una pista de subtítulos en español (`mov_text`) sincronizada por escena; el archivo SRT también se conserva por separado.

## Automatización
GitHub Actions ejecuta dos renders al día (09:00 y 17:00 hora del centro de México en horario UTC-6; revisar el horario estacional de la región). Los MP4 se guardan como artifacts temporales. El historial de temas se conserva en `data/topic-history.json` y evita repetir temas usados en los 14 días anteriores siempre que haya alternativas. El flujo serializa las producciones para evitar escrituras simultáneas del historial, ejecuta pruebas unitarias y valida con `ffprobe` que el MP4 exista, mida 1080×1920, dure entre 58 y 92 segundos e incluya audio AAC y la pista de subtítulos.

## Límites honestos
- El render es gratuito dentro de los límites de uso de GitHub Actions y almacenamiento de artifacts; GitHub puede aplicar cuotas y límites.
- Las ilustraciones y voces de este motor son plantillas/offline, no tienen la calidad de un modelo generativo comercial ni lip-sync avanzado.
- No se publica automáticamente: TikTok, Meta y YouTube exigen credenciales, autorizaciones y en algunos casos auditoría. No existe una vía universal gratuita que garantice publicación automática.
- Para una operación 24/7 sin costes de nube, se puede ejecutar el mismo motor en una PC propia encendida. El modo 100% nube puede superar cuotas gratuitas.


## Subtítulos listos para redes sociales

Los episodios nuevos llevan subtítulos de alto contraste incrustados en la imagen (legibles aunque el reproductor no admita pistas externas) y conservan además una pista seleccionable mov_text en español. El archivo SRT se guarda junto al MP4. El estilo usa texto blanco, contorno oscuro, centrado y margen inferior seguro para interfaces verticales.
