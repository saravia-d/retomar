"""Comprueba el preparador con mundos descartables mínimos y sin abrir Minecraft."""
from pathlib import Path
import sys
import tempfile
import unittest
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "estudio"))
from preparar_mundo import CASOS, CONFIG, INICIO, MARCA, PAQUETE, RESPALDO, crear_copia, preparar, restaurar_copia


class Mundos(unittest.TestCase):
    def test_datos_y_respaldo(self):
        with tempfile.TemporaryDirectory() as t:
            base = Path(t)
            original = base / "original"
            original.mkdir()
            (original / "level.dat").write_bytes(b"representacion original")
            (original / "region").mkdir()
            (original / "region/r.0.0.mca").write_bytes(b"region original")
            (original / "datapacks").mkdir()
            (original / "datapacks/propio.zip").write_bytes(b"paquete de la partida original")
            anteriores = {p.relative_to(original): p.read_bytes() for p in original.rglob("*") if p.is_file()}
            with self.assertRaises(OSError):
                preparar(original, "exploracion", "fija", 1, "estudio")
            with self.assertRaises(ValueError):
                crear_copia(original, original / "copia")
            for escenario, variante in CASOS:
                kit = escenario[0].upper() + str(variante)
                for modo, finalidad in (("fija", "estudio"), ("dinamica", "demo")):
                    copia = crear_copia(original, base / f"{kit}-{modo}")
                    ensayo = preparar(copia, escenario, modo, variante, finalidad)
                    config = (copia / CONFIG).read_text()
                    self.assertIn(f"kit={kit}", config)
                    self.assertIn(f"ensayo={ensayo}", config)
                    self.assertIn(f"kit_version=1", config)
                    with ZipFile(copia / "datapacks" / PAQUETE) as z:
                        nombres = z.namelist()
                        self.assertEqual(len(nombres), 2 if finalidad == "estudio" else 3)
                        self.assertIsNone(z.testzip())
                        inicio = z.read("data/retomarlab/function/preparar.mcfunction").decode()
                        for bloque, cantidad in INICIO[escenario, variante].items():
                            self.assertIn(f"give @s minecraft:{bloque} {cantidad}\n", inicio)
                    with self.assertRaises(ValueError):
                        preparar(copia, escenario, modo, variante, finalidad)
                    (copia / "level.dat").write_bytes(b"mundo cambiado")
                    restaurado = restaurar_copia(copia, base / f"recreado-{kit}-{modo}")
                    self.assertFalse((restaurado / CONFIG).exists())
                    self.assertTrue((restaurado / RESPALDO).is_file())
                    self.assertNotEqual((copia / MARCA).read_bytes(), (restaurado / MARCA).read_bytes())
                    self.assertEqual(anteriores, {p: (restaurado / p).read_bytes() for p in anteriores})
            self.assertEqual(anteriores, {p.relative_to(original): p.read_bytes()
                                           for p in original.rglob("*") if p.is_file()})

    def test_rechaza_enlaces_en_copia(self):
        with tempfile.TemporaryDirectory() as t:
            base = Path(t)
            original = base / "original"
            original.mkdir()
            (original / "level.dat").write_bytes(b"mundo")
            try:
                (original / "enlace").symlink_to(base, target_is_directory=True)
            except OSError:
                self.skipTest("El sistema no permite crear enlaces locales")
            with self.assertRaises(ValueError):
                crear_copia(original, base / "copia")


if __name__ == "__main__":
    unittest.main()
