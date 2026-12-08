import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "producer"))
import stickman_audio

duration = float(sys.argv[1])
output_dir = Path(sys.argv[2]).resolve()
output_dir.mkdir(parents=True, exist_ok=True)
music = output_dir / "music.wav"
stickman_audio.generate_marimba(music, duration)
events = stickman_audio.sound_events(duration, duration / 6)
audio_filter = stickman_audio.build_audio_filter(duration, 1, 2, events)
print(json.dumps({
    "music": str(music),
    "events": [{"path": str(path), "at": at, "gain": gain} for at, path, gain in events],
    "filter": audio_filter
}, ensure_ascii=False))
