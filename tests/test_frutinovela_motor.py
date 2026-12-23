import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "producer"))

from frutinovela_motor import PILOTO, generar_escena_frutinovela, guion_con_ollama


class TestFrutinovelaMotor(unittest.TestCase):
    def test_plan_piloto(self):
        plan = generar_escena_frutinovela(PILOTO)
        self.assertEqual(len(plan["casting"]), 2)
        self.assertEqual(len(plan["tomas"]), 2)
        self.assertIn("Valentina Fresa", plan["casting"][0]["prompt_keyframe"])
        self.assertIn("9:16", plan["tomas"][0]["prompt"])
        self.assertIn("español latino", plan["tomas"][0]["prompt"])
        self.assertIn("Continuación directa", plan["tomas"][1]["prompt"])

    def test_dialogos_en_espanol(self):
        self.assertIn("¡No te atrevas a mentirme", PILOTO.tomas[0].dialogo)
        self.assertIn("déjame explicarte", PILOTO.tomas[1].dialogo)

    def test_ollama_ausente_no_rompe(self):
        # Sin servidor local devuelve None y el productor usa plantillas.
        self.assertIsNone(guion_con_ollama("prueba", host="http://127.0.0.1:9", timeout=1))


if __name__ == "__main__":
    unittest.main()
