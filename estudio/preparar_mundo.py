"""Crea, prepara y restaura copias desechables para Retomar 2.1."""
import argparse
from contextlib import contextmanager
import os
from pathlib import Path
import shutil
import stat
import tempfile
from uuid import UUID, uuid4
from zipfile import ZIP_DEFLATED, ZipFile

REVISION_KIT = 1
MARCA = ".retomar-laboratorio.properties"
CONFIG = "retomar-lab.properties"
RESPALDO = ".retomar-respaldo.zip"
PAQUETE = "retomar-laboratorio-21.zip"
CASOS = {
    ("exploracion", 1): {"shield": 1, "coal": 2, "oak_log": 2},
    ("exploracion", 2): {"torch": 8, "iron_nugget": 9, "oak_planks": 6},
    ("taller", 1): {"barrel": 1, "stick": 1, "oak_log": 2},
    ("taller", 2): {"oak_sign": 3, "oak_log": 2, "oak_planks": 6},
}
INICIO = {
    ("exploracion", 1): {"oak_planks": 6, "iron_ingot": 1, "coal": 2, "oak_log": 2},
    ("exploracion", 2): {"coal": 2, "stick": 2, "iron_nugget": 9, "oak_planks": 6},
    ("taller", 1): {"oak_planks": 6, "oak_slab": 2, "stick": 1, "oak_log": 2},
    ("taller", 2): {"stick": 1, "oak_log": 2, "oak_planks": 12},
}

SALA = """difficulty peaceful
gamerule doMobSpawning false
gamerule doDaylightCycle false
gamerule doWeatherCycle false
time set noon
weather clear
fill -6 79 -6 6 79 6 minecraft:smooth_stone
fill -6 80 -6 6 85 6 minecraft:air
fill -6 80 -6 6 83 -6 minecraft:glass
fill -6 80 6 6 83 6 minecraft:glass
fill -6 80 -5 -6 83 5 minecraft:glass
fill 6 80 -5 6 83 5 minecraft:glass
setblock 0 80 4 minecraft:crafting_table
spawnpoint @s 0 80 1
teleport @s 0.5 80 1.5 0 0
clear @s
gamemode adventure @s
"""


def mundo_local(ruta):
    mundo = ruta.resolve(strict=True)
    if not (mundo / "level.dat").is_file():
        raise ValueError("Selecciona una partida local que contenga level.dat.")
    for p in mundo.rglob("*"):
        if p.is_symlink():
            raise ValueError(f"Se encontró un enlace simbólico en el mundo: {p.relative_to(mundo)}")
    return mundo


@contextmanager
def cerrado(mundo):
    candado = mundo / "session.lock"
    if not candado.exists():
        yield
        return
    with candado.open("r+b") as f:
        try:
            if os.name == "nt":
                import msvcrt
                msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.lockf(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError as exc:
            raise ValueError("Cierra la partida antes de continuar.") from exc
        yield


def validar_marca(mundo):
    lineas = dict(r.split("=", 1) for r in (mundo / MARCA).read_text(encoding="utf-8").splitlines())
    identificador = UUID(lineas.get("mundo_id", ""))
    if lineas.get("version") != "1" or not (mundo / RESPALDO).is_file():
        raise ValueError("Se requiere una copia creada con crear-copia y su respaldo.")
    return identificador


def guardar_respaldo(mundo):
    with ZipFile(mundo / RESPALDO, "x", ZIP_DEFLATED) as z:
        for p in sorted(mundo.rglob("*")):
            if p.name in {RESPALDO, "session.lock"}:
                continue
            z.write(p, p.relative_to(mundo))


def crear_marca(mundo):
    (mundo / MARCA).write_text(f"version=1\nmundo_id={uuid4()}\n", encoding="utf-8")


def destino_libre(origen, destino):
    destino = destino.resolve()
    if destino.exists() or destino.is_relative_to(origen):
        raise ValueError("Usa una ruta nueva, fuera de la partida de origen.")
    destino.parent.mkdir(parents=True, exist_ok=True)
    return destino


def crear_copia(origen, destino):
    origen = mundo_local(origen)
    destino = destino_libre(origen, destino)
    if (origen / MARCA).exists() or (origen / CONFIG).exists() or (origen / RESPALDO).exists():
        raise ValueError("Usa restaurar-copia para obtener una copia nueva desde un laboratorio.")
    with cerrado(origen), tempfile.TemporaryDirectory(dir=destino.parent) as staging:
        temporal = Path(staging) / "mundo"
        shutil.copytree(origen, temporal, ignore=shutil.ignore_patterns("session.lock"))
        guardar_respaldo(temporal)
        crear_marca(temporal)
        temporal.rename(destino)
    return destino


def restaurar_copia(origen, destino):
    origen = mundo_local(origen)
    destino = destino_libre(origen, destino)
    validar_marca(origen)
    with ZipFile(origen / RESPALDO) as z:
        if z.testzip():
            raise ValueError("El respaldo está dañado.")
        for item in z.infolist():
            p = Path(item.filename)
            if (p.is_absolute() or ".." in p.parts or "\\" in item.filename
                    or stat.S_ISLNK(item.external_attr >> 16)):
                raise ValueError("El respaldo contiene una ruta inválida.")
        with tempfile.TemporaryDirectory(dir=destino.parent) as staging:
            temporal = Path(staging) / "mundo"
            z.extractall(temporal)
            if not (temporal / "level.dat").is_file():
                raise ValueError("El respaldo no incluye el mundo original.")
            shutil.copy2(origen / RESPALDO, temporal / RESPALDO)
            crear_marca(temporal)
            temporal.rename(destino)
    return destino


def generar_paquete(destino, caso, finalidad):
    def comandos(inventario):
        return SALA + "".join(f"give @s minecraft:{objeto} {n}\n" for objeto, n in inventario.items())

    with ZipFile(destino, "x", ZIP_DEFLATED) as z:
        z.writestr("pack.mcmeta", '{"pack":{"pack_format":48,"description":"Escenario Retomar 2.1"}}\n')
        z.writestr("data/retomarlab/function/preparar.mcfunction", comandos(INICIO[caso]))
        if finalidad == "demo":
            z.writestr("data/retomarlab/function/recuperar_demo.mcfunction", comandos(CASOS[caso]))


def preparar(mundo, escenario, modo, variante, finalidad):
    mundo = mundo_local(mundo)
    with cerrado(mundo):
        marca = validar_marca(mundo)
        if (mundo / CONFIG).exists():
            raise ValueError("La copia ya tiene ensayo. Restaura el respaldo en un mundo nuevo.")
        recetas = mundo / "datapacks"
        recetas.mkdir(exist_ok=True)
        if (recetas / PAQUETE).exists():
            raise ValueError("La copia ya contiene el paquete reservado. Restaura el respaldo en un mundo nuevo.")
        ensayo = uuid4()
        kit = escenario[0].upper() + str(variante)
        with tempfile.TemporaryDirectory(dir=mundo) as staging:
            p = Path(staging)
            generar_paquete(p / PAQUETE, (escenario, variante), finalidad)
            (p / CONFIG).write_text(
                f"version=3\nkit_version={REVISION_KIT}\nkit={kit}\n"
                f"escenario={escenario.upper()}\nmodo={modo.upper()}\nvariante={variante}\n"
                f"finalidad={finalidad.upper()}\nmundo_id={marca}\nensayo={ensayo}\n",
                encoding="utf-8")
            (p / PAQUETE).replace(recetas / PAQUETE)
            try:
                (p / CONFIG).replace(mundo / CONFIG)
            except OSError:
                (recetas / PAQUETE).unlink(missing_ok=True)
                raise
    return ensayo


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="accion", required=True)
    for nombre in ("crear-copia", "restaurar-copia"):
        op = sub.add_parser(nombre)
        op.add_argument("origen", type=Path)
        op.add_argument("destino", type=Path)
    op = sub.add_parser("preparar")
    op.add_argument("mundo", type=Path)
    op.add_argument("escenario", choices=("exploracion", "taller"))
    op.add_argument("modo", choices=("fija", "dinamica"))
    op.add_argument("variante", type=int, choices=(1, 2))
    op.add_argument("--finalidad", choices=("estudio", "demo"), default="estudio")
    a = parser.parse_args()
    try:
        if a.accion == "crear-copia":
            print(f"Copia marcada: {crear_copia(a.origen, a.destino)}")
        elif a.accion == "restaurar-copia":
            print(f"Respaldo restaurado en copia nueva: {restaurar_copia(a.origen, a.destino)}")
        else:
            ensayo = preparar(a.mundo, a.escenario, a.modo, a.variante, a.finalidad)
            print(a.mundo.resolve())
            print(f"Ensayo {ensayo} · {a.escenario} {a.variante} · {a.modo}")
            print(f'En esa copia verifica /datapack list. Si aparece deshabilitado, '
                  f'habilita "file/{PAQUETE}" con /datapack enable.')
            print("Luego ejecuta /function retomarlab:preparar.")
    except (OSError, ValueError) as e:
        parser.error(str(e))


if __name__ == "__main__":
    main()
