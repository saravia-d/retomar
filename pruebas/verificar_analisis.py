"""Comprueba el analizador con datos sintéticos. Nunca usa datos de personas."""
import csv
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ESTUDIO = Path(__file__).resolve().parents[1] / "estudio"
sys.path.insert(0, str(ESTUDIO))
from analizar import Asignacion, Episodio, CAMPOS, cargar_asignacion, cargar_periodos, medir, resumir
from asignar import SECUENCIAS
from revisar_eventos import DUPLICACION, EVENTOS, acuerdo, motivos

RESULTADO = {}


def fila(codigo, periodo, asignacion, t=35, estado="valida", **cambios):
    escenario, modo, variante = asignacion.episodio(periodo)
    datos = dict.fromkeys(CAMPOS, "")
    datos.update(codigo=codigo, periodo=periodo, escenario=escenario, modo=modo,
                 variante=variante, estado=estado)
    if estado == "valida":
        datos.update(control_s="4.0", panel_s="4.8", pausa_s="90.0",
                     inicio_receta="correcta", latencia_receta_s=str(t),
                     inicio_ruta="correcta", latencia_ruta_s=str(t), autonoma_180="1")
    datos.update(cambios)
    return datos


def cargar(filas, asignacion):
    with tempfile.TemporaryDirectory() as temporal:
        archivo = Path(temporal) / "periodos.csv"
        with archivo.open("w", newline="", encoding="utf-8") as f:
            csv_out = csv.DictWriter(f, CAMPOS)
            csv_out.writeheader()
            csv_out.writerows(filas)
        return resumir(asignacion, cargar_periodos(archivo, asignacion))


class ReglasAnalisis(unittest.TestCase):
    def test_vacio(self):
        informe = cargar([], {})
        self.assertEqual(informe["estado"], "sin_datos_observados")
        RESULTADO["sin_reclutamiento"] = informe

    def test_asignador_y_bloques(self):
        with tempfile.TemporaryDirectory() as t:
            p = Path(t) / "salida.csv"
            subprocess.run([sys.executable, str(ESTUDIO / "asignar.py"), str(p),
                            "--semilla", "82", "--bloques", "2"], check=True)
            asignacion = cargar_asignacion(p)
            self.assertEqual(len(asignacion), 16)
            for bloque in (1, 2):
                self.assertEqual({(a.secuencia, a.variante_e) for a in asignacion.values() if a.bloque == bloque},
                                 {(s, v) for s in SECUENCIAS for v in (1, 2)})
            self.assertRaises(subprocess.CalledProcessError, subprocess.run,
                               [sys.executable, str(ESTUDIO / "asignar.py"), str(p), "--semilla", "8"],
                               check=True, capture_output=True)

    def test_seleccion_por_variante(self):
        escenarios = [(b, s, v) for b in (1, 2) for s in SECUENCIAS for v in (1, 2)]
        asignacion = {f"R{i:03}": Asignacion(*a) for i, a in enumerate(escenarios, 1)}
        filas = [fila(codigo, p, a, t=20 if a.episodio(p)[2] == 1 else 80)
                 for codigo, a in asignacion.items() for p in (1, 2)]
        completo = cargar(filas, asignacion)
        self.assertEqual(completo["primario_reanudacion_viable"]["descriptivo_pares_completos_s"], 0)
        self.assertEqual(completo["pares_validos"], 16)
        faltantes = [r for r in filas if (r["modo"], r["variante"]) != ("D", 2)]
        con_seleccion = cargar(faltantes, asignacion)
        p = con_seleccion["primario_reanudacion_viable"]
        self.assertEqual(con_seleccion["periodos_por_estado"]["valida"], 24)
        self.assertEqual(con_seleccion["pares_validos"], 8)
        self.assertEqual(p["descriptivo_pares_completos_s"], 60)
        self.assertEqual(p["ic95_bootstrap_pares_completos_s"], [60, 60])
        self.assertEqual(p["limites_todos_los_asignados_s"], [-20, 40])
        self.assertIsNone(p["contraste_global_s"])
        self.assertEqual(con_seleccion["estado"], "contraste_global_sin_resolver")
        self.assertEqual(set(con_seleccion["celdas_sin_pares"]), {"E2-D", "T2-D", "E1-F", "T1-F"})
        self.assertTrue(all(r["media_s"] == 60 for r in con_seleccion["sensibilidad_orden"].values()))
        self.assertEqual(len(con_seleccion["celdas_bloque_escenario_variante_modo_periodo"]), 32)
        RESULTADO["seleccion_sintetica"] = con_seleccion

    def test_tiempos_y_clasificaciones(self):
        a = Asignacion(1, 1, 2)
        for cambio in ({"panel_s": "6.1"}, {"pausa_s": "86.9"}, {"latencia_ruta_s": "35.01"},
                       {"latencia_ruta_s": "121"}, {"latencia_ruta_s": "34.9"}, {"bloqueo_s": "35"}):
            with self.subTest(cambio=cambio), self.assertRaises(ValueError):
                medir(fila("R001", 1, a, **cambio))
        e2 = fila("R001", 1, a, inicio_receta="correcta", latencia_receta_s="27.5",
                  inicio_ruta="bloqueo", latencia_ruta_s="", bloqueo_s="13.2", autonoma_180="0")
        ev = medir(e2)
        self.assertEqual((ev.tiempo_receta, ev.tiempo_ruta, ev.bloqueo_s), (27.5, 120, 13.2))
        asignacion = {f"R{i:03}": Asignacion(1, i, 1) for i in range(1, 5)}
        filas = [fila("R001", 1, asignacion["R001"], t=120, autonoma_180="0"),
                 fila("R002", 2, asignacion["R002"], inicio_receta="sin_accion",
                      latencia_receta_s="", inicio_ruta="sin_accion", latencia_ruta_s="", autonoma_180=""),
                 fila("R003", 1, asignacion["R003"], inicio_receta="ayuda_previa",
                      latencia_receta_s="", inicio_ruta="ayuda_previa", latencia_ruta_s="", autonoma_180="0")]
        resumen = cargar(filas, asignacion)["por_modo"]["F"]
        self.assertEqual(resumen["inicio_ruta"], {"correcta": 1, "sin_accion": 1, "ayuda_previa": 1, "bloqueo": 0})
        self.assertEqual(resumen["inicio_viable_al_limite"], 1)

    def test_observacion_duplicada_y_motivos(self):
        asignacion = {f"R{i:03}": Asignacion(1, 1, 1) for i in range(1, 5)}
        periodos = {(codigo, 1): Episodio("valida", inicio_ruta="correcta", tiempo_ruta=20)
                    for codigo in asignacion}
        with tempfile.TemporaryDirectory() as carpeta:
            ruta = Path(carpeta) / "duplicacion.csv"
            with ruta.open("w", newline="") as f:
                w = csv.writer(f)
                w.writerow(DUPLICACION)
                for codigo in asignacion:
                    w.writerow((codigo, 1, "correcta", "20", "correcta", "20.4", ""))
            calidad = acuerdo(asignacion, periodos, ruta)
            self.assertEqual(calidad["diferencia_absoluta_mediana_s"], .4)
            self.assertTrue(calidad["criterio_observacion_cumplido"])
            evid = Path(carpeta) / "eventos.csv"
            with evid.open("w", newline="") as f:
                w = csv.writer(f)
                w.writerow(EVENTOS)
                for rol in ("principal", "duplicado"):
                    w.writerow(("R001", 1, rol, "9.4", "solicitud", "", "", "", "receta", "en_vivo"))
            self.assertEqual(motivos(asignacion, evid)["F"]["solicitud"]["receta"], 1)

    def test_autonomia_pareada(self):
        asignacion = {f"R{i:03}": Asignacion(1, 1, 1) for i in range(1, 6)}
        casos = (("1", "1"), ("1", "0"), ("0", "1"), ("0", "0"), ("", "1"))
        filas = [fila(codigo, periodo, a, autonoma_180=valor)
                 for (codigo, a), valores in zip(asignacion.items(), casos)
                 for periodo, valor in enumerate(valores, 1)]
        self.assertEqual(set(cargar(filas, asignacion)["autonomia_pareada"].values()), {1})


if __name__ == "__main__":
    resultado = unittest.main(argv=[sys.argv[0]], exit=False).result
    if not resultado.wasSuccessful():
        sys.exit(1)
    if len(sys.argv) == 2:
        salida = Path(sys.argv[1])
        salida.mkdir(parents=True, exist_ok=True)
        for nombre, informe in RESULTADO.items():
            (salida / f"{nombre}.json").write_text(json.dumps(informe, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
