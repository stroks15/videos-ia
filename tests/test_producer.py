import sys
import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'producer'))
import frutitoons
import stickman_audio

class ProducerTests(unittest.TestCase):
    def test_topic_rotation_avoids_recent_fourteen_days(self):
        now = datetime(2026, 12, 8, tzinfo=timezone.utc)
        history = [{'topic': s['topic'], 'date': (now - timedelta(days=2)).isoformat()} for s in frutitoons.STORIES[:-1]]
        self.assertEqual(frutitoons.choose_story(history, now=now)['topic'], frutitoons.STORIES[-1]['topic'])

    def test_old_topics_can_be_reused(self):
        now = datetime(2026, 12, 8, tzinfo=timezone.utc)
        history = [{'topic': s['topic'], 'date': (now - timedelta(days=20)).isoformat()} for s in frutitoons.STORIES]
        self.assertIn(frutitoons.choose_story(history, now=now)['topic'], {s['topic'] for s in frutitoons.STORIES})

    def test_history_is_written_and_pruned(self):
        now = datetime(2026, 12, 8, tzinfo=timezone.utc)
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / 'history.json'
            path.write_text('[{"topic":"viejo","date":"2026-10-01T00:00:00+00:00"}]')
            frutitoons.save_history(frutitoons.STORIES[0], path=path, now=now)
            rows = frutitoons.load_history(path)
            self.assertEqual(len(rows), 1)
            self.assertEqual(rows[0]['topic'], frutitoons.STORIES[0]['topic'])


    def test_original_music_mix_stays_below_narration_and_fades_out(self):
        audio_filter = frutitoons.build_music_filter(60)
        self.assertIn("weights='1 0.20'", audio_filter)
        self.assertIn("afade=t=in:st=0:d=2", audio_filter)
        self.assertIn("afade=t=out:st=57.000:d=3", audio_filter)
        self.assertIn("amix=inputs=2:duration=first", audio_filter)

    def test_character_profiles_are_stable_and_distinct(self):
        apple = frutitoons.character_profile("Manzana")
        corn = frutitoons.character_profile("Elote")
        self.assertEqual(apple, frutitoons.character_profile("Manzana"))
        self.assertNotEqual(apple["pitch"], corn["pitch"])
        self.assertNotEqual(apple["speed"], corn["speed"])
        self.assertNotEqual(apple["color"], corn["color"])
        self.assertEqual(frutitoons.character_profile("Desconocido")["pitch"], 52)

    def test_subtitle_filter_burns_high_contrast_captions(self):
        subtitle_filter = frutitoons.build_subtitle_filter(Path("/tmp/captions.srt"))
        self.assertIn("subtitles=filename=", subtitle_filter)
        self.assertIn("FontSize=24", subtitle_filter)
        self.assertIn("Outline=3", subtitle_filter)
        self.assertIn("Alignment=2", subtitle_filter)

    def test_srt_subtitles_have_sequential_timing_and_span_episode(self):
        subtitles = frutitoons.build_srt(["Hola, Fresa.", "¡No puede ser!"], 30)
        self.assertIn("00:00:00,000 --> 00:00:30,000", subtitles)
        self.assertIn("00:00:30,000 --> 00:01:00,000", subtitles)
        self.assertIn("Hola, Fresa.", subtitles)
        self.assertIn("¡No puede ser!", subtitles)
        self.assertIn("\n00:00:00,000 --> 00:00:30,000\n", subtitles)
        self.assertTrue(subtitles.endswith("\n"))


    def test_stickman_marimba_is_generated_as_valid_wav(self):
        import wave
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "music.wav"
            stickman_audio.generate_marimba(path, 1.25)
            with wave.open(str(path), "rb") as audio:
                self.assertEqual(audio.getframerate(), 44100)
                self.assertEqual(audio.getnchannels(), 1)
                self.assertEqual(audio.getsampwidth(), 2)
                self.assertGreater(audio.getnframes(), 44100)

    def test_stickman_effects_are_present_and_cc0_mixer_has_loudness_target(self):
        events = stickman_audio.sound_events(60, 10)
        self.assertGreaterEqual(len(events), 3)
        self.assertTrue(all(path.is_file() for _at, path, _gain in events))
        self.assertEqual([at for at, _path, _gain in events], sorted(at for at, _path, _gain in events))
        audio_filter = stickman_audio.build_audio_filter(60, 0, 1, events)
        self.assertIn("volume=0.160[music]", audio_filter)
        self.assertIn("loudnorm=I=-16:TP=-1.5:LRA=11", audio_filter)
        self.assertIn("adelay=", audio_filter)

if __name__ == '__main__':
    unittest.main()