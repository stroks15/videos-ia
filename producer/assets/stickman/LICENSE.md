# Recursos de audio del ZIP kit-estudio-stickman

Estos tres efectos se adaptaron del banco incluido en `kit-estudio-stickman.zip`.
El archivo original `tools/banco/LICENCIAS.md` declara licencia **CC0 1.0** para las grabaciones del banco. Se conservan aquí solo los tres efectos utilizados por el productor:

| Archivo integrado | Archivo original | Fuente declarada en el ZIP | Licencia declarada |
|---|---|---|---|
| `whoosh.ogg` | `whoosh_aire_01.wav` | Freesound — qubodup, “Swosh swoosh whoosh air sound” | CC0 1.0 |
| `pop.ogg` | `pop_01.wav` | AtomCut — UI Clicks, “pop.wav” | CC0 1.0 |
| `logro.ogg` | `remate_exito_01.wav` | OpenGameArt — medicinestorm, Superpowers assets | CC0 1.0 |

Los archivos se convirtieron de WAV estéreo a Opus mono de 24 kHz / 24 kbit/s para reducir el tamaño del repositorio. La conversión no cambia la licencia declarada por el ZIP.

La música de marimba no es una grabación del banco: se genera localmente en cada render mediante `producer/stickman_audio.py`, siguiendo el patrón musical original de `tools/sonidos.py`.
