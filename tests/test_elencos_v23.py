import base64
import json
import sys
import unittest
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(RAIZ / "producer"))
import elencos_v23  # noqa: E402


class TestElencosV23(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.catalogo = elencos_v23.cargar_catalogo()

    def test_doce_elencos_con_personajes_e_imagen(self):
        self.assertEqual(len(self.catalogo["elencos"]), 15)
        for elenco in self.catalogo["elencos"]:
            self.assertGreaterEqual(len(elenco["personajes"]), 3, elenco["id"])
            b64 = RAIZ / "app/src/main/assets" / (elenco["imagen"] + ".b64")
            self.assertTrue(b64.exists(), b64)
            datos = base64.b64decode(b64.read_text().strip())
            self.assertTrue(datos.startswith(b"\xff\xd8"), elenco["id"])  # JPEG real

    def test_elencos_nuevos_presentes(self):
        ids = {e["id"] for e in self.catalogo["elencos"]}
        for esperado in ["fruti-kpop", "fruti-bellakath", "bellakath-animado",
                         "bellakath-escuela-ampliado", "babynovelas-sicarias",
                         "babynovelas-chakas", "sin-semillas"]:
            self.assertIn(esperado, ids)

    def test_parsear_dialogo_con_nombres(self):
        elenco = elencos_v23.buscar_elenco(self.catalogo, "fruti-kpop")
        turnos = elencos_v23.parsear_dialogo("Fresa K-pop: ¡A bailar!|Uva K-pop: ¡Vamos!", elenco)
        self.assertEqual([t["personaje"] for t in turnos], ["Fresa K-pop", "Uva K-pop"])
        self.assertEqual(turnos[0]["linea"], "¡A bailar!")

    def test_catalogo_app_igual_al_de_datos(self):
        app = json.loads((RAIZ / "app/src/main/assets/elencos_v23.json").read_text(encoding="utf-8"))
        self.assertEqual(app, self.catalogo)


if __name__ == "__main__":
    unittest.main()
