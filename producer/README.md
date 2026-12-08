# Motor gratuito de episodios

Este MVP crea episodios con ilustraciones rasterizadas, expresiones, movimiento de cámara, narración sintética offline, una cama musical ambiental original sintetizada durante el render y montaje FFmpeg. La música se mezcla a volumen bajo para no competir con la voz y tiene entrada/salida gradual. Los personajes recurrentes tienen color, tono y ritmo de voz estables; las voces se diferencian mediante perfiles de pitch/velocidad de eSpeak NG, no mediante actores o modelos de voz independientes. No llama APIs de pago y no necesita claves.

## Ejecutar localmente
Requisitos: Python 3.11+, FFmpeg, espeak-ng y Pillow.
```bash
pip install -r producer/requirements.txt
python producer/frutitoons.py --duration 60
```
Salida: `output/*.mp4`, `output/*.srt` y `output/episode.json`. El MP4 incorpora una pista de subtítulos en español (`mov_text`) sincronizada por escena; el archivo SRT también se conserva por separado.

## Automatización
GitHub Actions ejecuta dos renders al día (09:00 y 17:00 hora del centro de México en horario UTC-6; revisar el horario estacional de la región). Los MP4 se guardan como artifacts temporales. El historial de temas se conserva en `data/topic-history.json` y evita repetir temas usados en los 14 días anteriores siempre que haya alternativas. El flujo serializa las producciones para evitar escrituras simultáneas del historial, ejecuta pruebas unitarias y valida con `ffprobe` que el MP4 exista, mida 1080×1920, dure entre 58 y 92 segundos e incluya audio AAC y la pista de subtítulos.

## Límites honestos
- El render es gratuito dentro de los límites de uso de GitHub Actions y almacenamiento de artifacts; GitHub puede aplicar cuotas y límites.
- Las ilustraciones y voces de este motor son plantillas/offline, no tienen la calidad de un modelo generativo comercial ni lip-sync avanzado.
- No se publica automáticamente: TikTok, Meta y YouTube exigen credenciales, autorizaciones y en algunos casos auditoría. No existe una vía universal gratuita que garantice publicación automática.
- Para una operación 24/7 sin costes de nube, se puede ejecutar el mismo motor en una PC propia encendida. El modo 100% nube puede superar cuotas gratuitas.
