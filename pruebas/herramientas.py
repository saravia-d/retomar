"""Herramientas compartidas por las comprobaciones ejecutadas también con Gradle."""
import os
from pathlib import Path


def java(programa):
    directorio = os.getenv("RETOMAR_JAVA_BIN")
    if not directorio:
        return programa
    ejecutable = programa + ".exe" if os.name == "nt" else programa
    return str(Path(directorio) / ejecutable)
