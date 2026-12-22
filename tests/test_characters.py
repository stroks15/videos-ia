import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'producer'))
import characters
import frutitoons


class CharacterTests(unittest.TestCase):
    def test_sprite_is_rgba_with_visible_character(self):
        sprite = characters.character_sprite("Fresa", "happy")
        self.assertEqual(sprite.size, (300, 300))
        self.assertEqual(sprite.mode, "RGBA")
        alpha = sprite.split()[3]
        self.assertGreater(alpha.getextrema()[1], 200)
        # Hay cuerpo visible en el centro, no un sprite vacío.
        self.assertGreater(sprite.getpixel((150, 170))[3], 200)

    def test_species_are_visually_distinct_and_deterministic(self):
        fresa = characters.character_sprite("Fresa", "happy")
        aguacate = characters.character_sprite("Aguacate", "happy")
        self.assertNotEqual(fresa.tobytes(), aguacate.tobytes())
        self.assertIs(fresa, characters.character_sprite("Fresa", "happy"))

    def test_moods_change_the_face(self):
        happy = characters.character_sprite("Mango", "happy")
        angry = characters.character_sprite("Mango", "angry")
        self.assertNotEqual(happy.tobytes(), angry.tobytes())

    def test_scene_renders_at_episode_size(self):
        scene = frutitoons.make_scene(frutitoons.STORIES[0], 0, "Hola, Fresa.", "sad")
        self.assertEqual(scene.size, (720, 1280))


if __name__ == '__main__':
    unittest.main()
