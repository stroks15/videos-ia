import json
import sys
import wave
from array import array
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "producer"))
import stickman_audio

duration = float(sys.argv[1])
output_dir = Path(sys.argv[2]).resolve()
music_mode = sys.argv[3]
sound_effects = sys.argv[4].lower() == "true"
output_dir.mkdir(parents=True, exist_ok=True)
music = output_dir / "music.wav"
if music_mode == "stickman_marimba":
    stickman_audio.generate_marimba(music, duration)
else:
    with wave.open(str(music), "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(stickman_audio.SAMPLE_RATE)
        wav.writeframes(array("h", [0]) * int(stickman_audio.SAMPLE_RATE * duration))

events = stickman_audio.sound_events(duration, duration / 6) if sound_effects else []
audio_filter = stickman_audio.build_audio_filter(duration, 1, 2, events)
print(json.dumps({
    "music": str(music),
    "events": [{"path": str(path), "at": at, "gain": gain} for at, path, gain in events],
    "filter": audio_filter
}, ensure_ascii=False))
