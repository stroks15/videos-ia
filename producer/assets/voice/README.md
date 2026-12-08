# Narración de Lizh4ck Videos

El motor conserva una voz offline por defecto mediante eSpeak NG y perfiles estables de tono/velocidad para cada personaje.

Para usar una narración propia:
1. Graba o genera el audio completo del episodio (WAV, MP3 o M4A).
2. No reutilices automáticamente `kit-estudio-stickman/public/stickman/voz.wav`: ese archivo es una narración de demostración de 43.28 segundos para la historia concreta «La fregona», no una voz neutra ni una voz genérica.
3. Ejecuta el productor con `--voice-file`:
   ```bash
   python producer/frutitoons.py --duration 60 --voice-file /ruta/a/tu-narracion.wav
   ```
4. FFmpeg adapta la pista a la duración final, la mezcla con la marimba y los efectos CC0 y normaliza el audio final a -16 LUFS.

La narración personalizada sustituye las voces eSpeak por escena. Los subtítulos actuales siguen el guion y los límites de escena; para sincronía palabra por palabra con una voz arbitraria se necesita una transcripción/alineación Whisper específica de ese archivo.

No guardes voces privadas ni datos personales en Git. En GitHub Actions usa un secreto/artefacto privado o un almacenamiento autorizado; no subas grabaciones personales al repositorio público.
