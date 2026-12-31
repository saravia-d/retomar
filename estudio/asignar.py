"""Genera bloques aleatorizados de ocho para la evaluación cruzada."""
import argparse
import csv
from pathlib import Path
from random import Random

SECUENCIAS = {
    1: (("E", "F"), ("T", "D")),
    2: (("E", "D"), ("T", "F")),
    3: (("T", "F"), ("E", "D")),
    4: (("T", "D"), ("E", "F")),
}
CAMPOS = ("codigo", "bloque", "secuencia", "variante_e")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destino", type=Path)
    parser.add_argument("--semilla", type=int, required=True)
    parser.add_argument("--bloques", type=int, choices=(1, 2, 3), default=3)
    args = parser.parse_args()
    azar = Random(args.semilla)
    with args.destino.open("x", newline="", encoding="utf-8") as salida:
        escribir = csv.writer(salida)
        escribir.writerow(CAMPOS)
        codigo = 1
        for bloque in range(1, args.bloques + 1):
            celdas = [(s, variante) for s in SECUENCIAS for variante in (1, 2)]
            azar.shuffle(celdas)
            for s, variante in celdas:
                escribir.writerow((f"R{codigo:03}", bloque, s, variante))
                codigo += 1


if __name__ == "__main__":
    main()
