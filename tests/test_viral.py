import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'producer'))
import viral


class ViralTests(unittest.TestCase):
    def test_hooks_are_ranked_and_scored(self):
        hooks = viral.generate_hooks("la carta escondida de Fresa")
        self.assertGreaterEqual(len(hooks), 5)
        scores = [viral.score_hook(h)["score"] for h in hooks]
        self.assertEqual(scores, sorted(scores, reverse=True))
        self.assertGreaterEqual(scores[0], 65)

    def test_weak_hook_gets_fixes(self):
        result = viral.score_hook("hola")
        self.assertLess(result["score"], 65)
        self.assertTrue(result["fixes"])

    def test_scenes_have_visual_audio_camera_and_timing(self):
        scenes = viral.build_scenes("el secreto del invernadero", "frutinovela", total_seconds=60)
        self.assertEqual(len(scenes), 6)
        self.assertTrue(all(s["visual"] and s["audio"] and s["camera"] for s in scenes))
        self.assertEqual(scenes[0]["start_seconds"], 0)
        self.assertLessEqual(scenes[0]["duration_seconds"], 4)
        starts = [s["start_seconds"] for s in scenes]
        self.assertEqual(starts, sorted(starts))

    def test_caption_chunks_are_short(self):
        chunks = viral.caption_chunks("uno dos tres cuatro cinco seis siete", max_words=5)
        self.assertEqual(chunks, ["uno dos tres cuatro cinco", "seis siete"])

    def test_ass_has_karaoke_and_safe_zone(self):
        scenes = viral.build_scenes("la boda que nadie quería", "frutinovela", total_seconds=60)
        ass = viral.build_ass(scenes, style="comic")
        self.assertIn(r"{\kf", ass)
        self.assertIn("PlayResX: 1080", ass)
        self.assertIn(",340,1", ass)  # MarginV: zona segura inferior
        self.assertIn("Dialogue: 0,0:00:00.00", ass)

    def test_publish_pack_and_precheck(self):
        project = viral.viral_project("la carta escondida de Fresa", "frutinovela", 60)
        pack = project["publish_pack"]
        self.assertIn("#frutitoons", pack["descripcion"])
        self.assertTrue(pack["portada"])
        self.assertIn("aviso_ia", pack)
        self.assertEqual(project["cost_preview"]["local_render_credits"], 0)
        self.assertTrue(project["prepublish"]["checks"]["subtitulos_en_zona_segura"])

    def test_reading_warning_for_rushed_scene(self):
        scenes = [{"visual": "x", "audio": " ".join(["palabra"] * 30),
                   "caption": "x", "start_seconds": 0, "duration_seconds": 3}]
        self.assertTrue(viral.reading_warnings(scenes))


if __name__ == '__main__':
    unittest.main()


class TestCrearDesdeIdea(unittest.TestCase):
    def test_sugiere_formato_por_idea(self):
        from viral import suggest_template
        self.assertEqual(suggest_template("Truco con cáscaras de huevo"), "dato-ciencia")
        self.assertEqual(suggest_template("Mi planta me regaña"), "objeto-que-habla")
        self.assertEqual(suggest_template("Fresa y el secreto de Aguacate"), "frutinovela")
        self.assertEqual(suggest_template("Propuesta de matrimonio"), "novela-romantica")
        self.assertEqual(suggest_template("algo raro"), "gancho-revelacion")

    def test_crear_desde_idea(self):
        from viral import crear_desde_idea
        proyecto = viral.crear_desde_idea("Mi planta me regaña por cortarle las raíces")
        self.assertEqual(proyecto["formato_sugerido"], "objeto-que-habla")
        self.assertEqual(len(proyecto["scenes"]), 6)


class TestVestimenta(unittest.TestCase):
    def test_sugerencia_segun_tema(self):
        self.assertEqual(viral.sugerir_vestimenta("Boda en la playa"), "Boda")
        self.assertEqual(viral.sugerir_vestimenta("Vacaciones en la playa"), "Playa")
        self.assertEqual(viral.sugerir_vestimenta("Juicio en la oficina"), "Oficina")
        self.assertEqual(viral.sugerir_vestimenta("Truco con cáscaras de huevo"), "Científico")
        self.assertEqual(viral.sugerir_vestimenta("Fresa hereda la mansión"), "Gala")
        self.assertEqual(viral.sugerir_vestimenta("algo raro"), "Casual actual")
        self.assertEqual(viral.sugerir_vestimenta("Avatar de Roblox en la ciudad de bloques"), "Bloque")
        self.assertEqual(viral.sugerir_vestimenta("El sicario del barrio"), "Patrón")
        self.assertEqual(viral.sugerir_vestimenta("Pleito de esquina con el chaka"), "Barrio")
        self.assertEqual(viral.sugerir_vestimenta("Cuento infantil para niños"), "Infantil")
        proyecto = viral.crear_desde_idea("Propuesta de matrimonio sorpresa")
        self.assertEqual(proyecto["vestimenta_sugerida"], "Boda")


class TestMejorarGuion(unittest.TestCase):
    def test_ia_local_agrega_escenario_emocion_camara(self):
        proyecto = viral.crear_desde_idea("Fresa descubre el secreto de Aguacate")
        mejoradas = viral.mejorar_guion(proyecto["scenes"])
        self.assertEqual(len(mejoradas), len(proyecto["scenes"]))
        for escena in mejoradas:
            self.assertTrue(escena["escenario"])
            self.assertTrue(escena["emocion"])
            self.assertTrue(escena["camara"])
