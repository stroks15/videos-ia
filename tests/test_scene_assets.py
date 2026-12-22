import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'producer'))
from PIL import Image
import scene_assets


class SceneAssetsTests(unittest.TestCase):
    def test_slug_quita_acentos(self):
        self.assertEqual(scene_assets.slug("Limón"), "limon")
        self.assertEqual(scene_assets.slug("Piña"), "pina")

    def test_sin_assets_devuelve_none(self):
        story = {"fruit": "Fresa", "other": "Aguacate", "topic": "La heredera"}
        with tempfile.TemporaryDirectory() as tmp:
            self.assertIsNone(scene_assets.make_asset_scene(
                story, 0, "Hola", "sad", assets_dir=tmp))
            self.assertFalse(scene_assets.assets_available("Fresa", "Aguacate", tmp))

    def test_con_assets_compone_escena(self):
        story = {"fruit": "Fresa", "other": "Limón", "topic": "La heredera"}
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "personajes").mkdir()
            (root / "escenarios").mkdir()
            Image.new("RGB", (1080, 1920), (90, 60, 40)).save(root / "escenarios" / "mansion.jpg")
            for slug in ("fresa", "limon"):
                Image.new("RGBA", (200, 600), (200, 40, 60, 255)).save(
                    root / "personajes" / f"{slug}.png")
            scene = scene_assets.make_asset_scene(story, 0, "¡La heredera soy yo!", "sad",
                                                  assets_dir=tmp)
            self.assertIsNotNone(scene)
            self.assertEqual(scene.size, (720, 1280))


if __name__ == '__main__':
    unittest.main()
