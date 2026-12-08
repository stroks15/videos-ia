"""Audio adaptado de Estudio Stickman para el productor FrutiToons.

La cama de marimba es música original generada localmente siguiendo el patrón del ZIP.
Los efectos son grabaciones CC0 del banco incluido en el ZIP, convertidas a Opus mono.
"""
from array import array
import math
import random
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SFX = ROOT / "producer" / "assets" / "stickman"
SAMPLE_RATE = 44100


def _add_note(buffer, start, frequency, seconds, gain, decay=0.16, partials=((1, 1.0), (3.9, 0.3), (10.0, 0.06))):
    begin = max(0, int(start * SAMPLE_RATE))
    count = min(int(seconds * SAMPLE_RATE), len(buffer) - begin)
    if count <= 0:
        return
    for i in range(count):
        t = i / SAMPLE_RATE
        env = min(1.0, t / 0.003) * math.exp(-t / decay)
        sample = 0.0
        for ratio, amp in partials:
            sample += amp * math.sin(2 * math.pi * frequency * ratio * t)
        buffer[begin + i] += sample * env * gain


def generate_marimba(output: Path, duration: float):
    """Genera la música de marimba suave del kit; no genera efectos sintéticos."""
    output.parent.mkdir(parents=True, exist_ok=True)
    total = int(SAMPLE_RATE * duration)
    mix = array("f", [0.0]) * total
    bpm = 100
    beat = 60.0 / bpm
    chords = [
        (130.81, [261.63, 329.63, 392.00]),
        (110.00, [220.00, 261.63, 329.63]),
        (87.31, [174.61, 220.00, 261.63]),
        (98.00, [196.00, 246.94, 293.66]),
    ]
    pattern = [0, 2, 1, 2, 0, 2, 1, 2]
    bar = 0
    start = 0.0
    while start < duration:
        bass, chord = chords[bar % len(chords)]
        for step, note_index in enumerate(pattern):
            at = start + step * beat / 2
            if at >= duration:
                break
            freq = chord[note_index] * (2 if step in (3, 7) else 1)
            _add_note(mix, at, freq, 0.5, 0.22 if step % 2 else 0.30, decay=0.16)
        for beat_index in (0, 2):
            at = start + beat_index * beat
            _add_note(mix, at, bass, beat * 1.6, 0.20, decay=0.40,
                      partials=((1, 1.0), (2, 0.12)))
            _add_note(mix, at, 55.0, 0.22, 0.055, decay=0.06,
                      partials=((1, 1.0), (2, 0.25)))
        bar += 1
        start += beat * 4

    # Shaker muy discreto, determinista y limitado a la cama musical.
    rng = random.Random(7)
    for step in range(int(duration / (beat / 2)) + 1):
        at = step * beat / 2
        begin = int(at * SAMPLE_RATE)
        count = min(int(0.035 * SAMPLE_RATE), total - begin)
        gain = 0.009 if step % 2 else 0.014
        for i in range(count):
            mix[begin + i] += rng.uniform(-1.0, 1.0) * math.exp(-i / 650) * gain

    fade = int(0.18 * SAMPLE_RATE)
    peak = max((abs(v) for v in mix), default=1.0) or 1.0
    scale = min(0.78 / peak, 1.0)
    pcm = array("h")
    for i, value in enumerate(mix):
        envelope = min(1.0, i / max(1, fade), (total - 1 - i) / max(1, fade))
        pcm.append(int(max(-1.0, min(1.0, value * scale * envelope)) * 32767))
    with wave.open(str(output), "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(SAMPLE_RATE)
        wav.writeframes(pcm.tobytes())
    return output


def sound_events(duration: float, scene_seconds: float):
    """Eventos narrativos discretos: transiciones, aparición y remate final."""
    events = [
        (0.0, SFX / "whoosh.ogg", 0.18),
        (min(duration - 0.5, scene_seconds), SFX / "whoosh.ogg", 0.16),
        (min(duration - 0.5, scene_seconds * 2), SFX / "whoosh.ogg", 0.16),
        (min(duration - 0.5, scene_seconds * 3), SFX / "whoosh.ogg", 0.16),
        (min(duration - 0.5, scene_seconds * 4), SFX / "whoosh.ogg", 0.16),
        (min(duration - 0.5, scene_seconds * 5), SFX / "whoosh.ogg", 0.16),
        (min(duration - 0.5, 0.65), SFX / "pop.ogg", 0.18),
        (min(duration - 0.5, scene_seconds * 4 + 0.55), SFX / "pop.ogg", 0.16),
        (max(0.0, duration - 1.35), SFX / "logro.ogg", 0.18),
    ]
    return sorted(((at, path, gain) for at, path, gain in events if path.is_file() and 0 <= at < duration), key=lambda event: event[0])


def build_audio_filter(duration: float, voice_index: int, music_index: int, events):
    fade_out = max(0.0, duration - 2.0)
    parts = [
        f"[{voice_index}:a]aresample=48000,apad,atrim=0:{duration:.3f},volume=1.0[voice]",
        f"[{music_index}:a]aresample=48000,atrim=0:{duration:.3f},afade=t=in:st=0:d=1.2,"
        f"afade=t=out:st={fade_out:.3f}:d=2,volume=0.160[music]",
        "[voice][music]amix=inputs=2:duration=first:dropout_transition=2:normalize=0[base]",
    ]
    labels = ["[base]"]
    for i, (at, _path, gain) in enumerate(events):
        input_index = music_index + 1 + i
        label = f"[fx{i}]"
        delay = round(at * 1000)
        parts.append(f"[{input_index}:a]aresample=48000,volume={gain:.3f},adelay={delay}:all=1{label}")
        labels.append(label)
    inputs = "".join(labels)
    parts.append(
        f"{inputs}amix=inputs={len(labels)}:duration=first:dropout_transition=2:normalize=0,"
        "loudnorm=I=-16:TP=-1.5:LRA=11[a]"
    )
    return ";".join(parts)
