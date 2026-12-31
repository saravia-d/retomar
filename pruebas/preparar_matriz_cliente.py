"""Prepara partidas descartables de prueba e inyección de estados del cliente."""
import argparse
import gzip
import json
from pathlib import Path
import struct
import sys
from zipfile import ZIP_DEFLATED, ZipFile

BASE = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(BASE / "estudio"))
from preparar_mundo import crear_copia, preparar, CASOS

CAMBIOS = {
    "E1": {"shield": 1, "coal": 2, "oak_log": 1, "oak_planks": 4},
    "E2": {"torch": 8, "iron_ingot": 1, "oak_planks": 6},
    "T1": {"barrel": 1, "stick": 1, "oak_log": 1, "oak_planks": 4},
    "T2": {"oak_sign": 3, "oak_log": 2, "oak_planks": 3, "oak_slab": 6},
}
TERMINAL = {
    "E1": {"shield": 1, "torch": 8}, "E2": {"shield": 1, "torch": 8},
    "T1": {"barrel": 1, "oak_sign": 3}, "T2": {"barrel": 1, "oak_sign": 3},
}
BLOQUEOS = {
    "E1": {"shield": 1, "coal": 2}, "E2": {"torch": 8, "oak_planks": 4, "iron_ingot": 1},
    "T1": {"barrel": 1}, "T2": {"oak_sign": 3, "oak_log": 1, "oak_slab": 6},
}


def renombrar(p, nombre):
    datos = gzip.decompress(p.read_bytes())
    marca = b"\x08\x00\x09LevelName"
    if marca not in datos:
        raise ValueError("La partida base debe contener un nombre de nivel.")
    i = datos.index(marca) + len(marca)
    n = struct.unpack(">H", datos[i:i+2])[0]
    valor = nombre.encode("ascii")
    p.write_bytes(gzip.compress(datos[:i] + struct.pack(">H", len(valor)) + valor + datos[i+2+n:]))


def pack(world, estados):
    with ZipFile(world / "datapacks/retomar-qa.zip", "w", ZIP_DEFLATED) as z:
        z.writestr("pack.mcmeta", '{"pack":{"pack_format":48,"description":"Prueba interna de inventarios"}}')
        for fase, inventario in estados.items():
            texto = "clear @s\n" + "".join(f"give @s minecraft:{m} {n}\n" for m,n in inventario.items())
            z.writestr(f"data/retomarqa/function/{fase}.mcfunction", texto)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("partida_base", type=Path, help="Mundo plano local cerrado con comandos")
    parser.add_argument("saves", type=Path, help="Carpeta de partidas del perfil de pruebas")
    args = parser.parse_args()
    tareas = [(caso, modo, f"QA-{caso[0][0].upper()}{caso[1]}-{modo[0].upper()}")
              for caso in CASOS for modo in ("fija", "dinamica")]
    if any((args.saves / nombre).exists() for _, _, nombre in tareas):
        parser.error("Usa una carpeta sin copias QA del mismo nombre.")
    creados = []
    try:
        for (escenario, variante), modo, nombre in tareas:
            kit = escenario[0].upper() + str(variante)
            world = crear_copia(args.partida_base, args.saves / nombre)
            renombrar(world / "level.dat", nombre)
            preparar(world, escenario, modo, variante, "demo")
            pack(world, {"checkpoint": CASOS[(escenario, variante)], "cambio": CAMBIOS[kit],
                         "fin": TERMINAL[kit], "desvio": BLOQUEOS[kit]})
            creados.append(nombre)
    except (OSError, ValueError) as exc:
        parser.error(str(exc))
    print(json.dumps(creados, ensure_ascii=False))


if __name__ == "__main__":
    main()
