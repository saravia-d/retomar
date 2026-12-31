"""Compila los núcleos con Java 21 y genera sus dos bancos de comprobación."""
import argparse
from pathlib import Path
import subprocess
import tempfile

from herramientas import java


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("salida", type=Path, help="Carpeta de los dos CSV")
    args = parser.parse_args()
    args.salida.mkdir(parents=True, exist_ok=True)
    raiz = Path(__file__).resolve().parent.parent
    codigo = raiz / "src/main/java/pe/pucp/retomar"
    fuente = sorted((codigo / "core").glob("*.java")) + sorted((codigo / "estudio").glob("*.java"))
    pruebas = sorted((raiz / "pruebas").glob("*.java"))
    with tempfile.TemporaryDirectory() as compilado:
        subprocess.run([java("javac"), "-encoding", "UTF-8", "-d", compilado,
                        *map(str, fuente + pruebas)], check=True)
        for clase, salida in (("Verificacion", "version_inicial.csv"), ("VerificarEstudio", "modo_estudio.csv")):
            subprocess.run([java("java"), "-cp", compilado, clase, str((args.salida / salida).resolve())], check=True)


if __name__ == "__main__":
    main()
