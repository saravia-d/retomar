"""Resume la reanudación viable en el piloto cruzado de Retomar 2.1."""
import argparse
from collections import Counter
import csv
from dataclasses import dataclass
from decimal import Decimal, InvalidOperation
import json
from pathlib import Path
from random import Random
import re
from statistics import mean, median, quantiles

from asignar import CAMPOS as CAMPOS_ASIGNACION, SECUENCIAS

LIMITE = 120
MIN_PARES = 16
PAUSA_MIN, PAUSA_MAX = 87, 93
DESFASE_MAX = 2
CAMPOS = (
    "codigo", "periodo", "escenario", "modo", "variante", "estado",
    "control_s", "panel_s", "pausa_s", "inicio_receta", "latencia_receta_s",
    "inicio_ruta", "latencia_ruta_s", "bloqueo_s", "autonoma_180",
    "fabricaciones_erradas", "solicitudes",
)
VALIDOS = ("valida", "tecnica", "retiro", "pendiente")
INICIOS = ("correcta", "sin_accion", "ayuda_previa", "bloqueo")


@dataclass(frozen=True)
class Asignacion:
    bloque: int
    secuencia: int
    variante_e: int

    def episodio(self, periodo):
        escenario, modo = SECUENCIAS[self.secuencia][periodo - 1]
        variante = self.variante_e if escenario == "E" else 3 - self.variante_e
        return escenario, modo, variante


@dataclass(frozen=True)
class Episodio:
    estado: str
    inicio_receta: str = ""
    tiempo_receta: float | None = None
    inicio_ruta: str = ""
    tiempo_ruta: float | None = None
    bloqueo_s: float | None = None
    autonoma: int | None = None
    errores: int | None = None
    solicitudes: int | None = None


def filas(path, header):
    with path.open(newline="", encoding="utf-8-sig") as stream:
        lector = csv.DictReader(stream)
        if tuple(lector.fieldnames or ()) != header:
            raise ValueError(f"Columnas inesperadas en {path.name}. Usa las plantillas 2.1.")
        for i, fila in enumerate(lector, 2):
            if None in fila or None in fila.values():
                raise ValueError(f"Fila incompleta en {path.name}:{i}")
            yield fila


def opciones(valor, conjunto):
    if valor not in conjunto:
        raise ValueError(f"Valor inesperado: {valor!r}")
    return valor


def cargar_asignacion(path):
    asignacion = {}
    usados = set()
    for f in filas(path, CAMPOS_ASIGNACION):
        clave = f["codigo"]
        if not re.fullmatch(r"R[0-9]{3}", clave) or clave in asignacion:
            raise ValueError(f"Código inválido o duplicado: {clave}")
        bloque = int(opciones(f["bloque"], ("1", "2", "3")))
        secuencia = int(opciones(f["secuencia"], ("1", "2", "3", "4")))
        variante = int(opciones(f["variante_e"], ("1", "2")))
        valor = Asignacion(bloque, secuencia, variante)
        if valor in usados:
            raise ValueError(f"Secuencia y variante repetidas dentro del bloque: {clave}")
        usados.add(valor)
        asignacion[clave] = valor
    return asignacion


def entero(valor):
    if not valor:
        return None
    if not re.fullmatch(r"[0-9]+", valor):
        raise ValueError(f"Se esperaba un entero no negativo: {valor}")
    return int(valor)


def segundos(valor, tope):
    try:
        cifra = Decimal(valor)
    except InvalidOperation as e:
        raise ValueError(f"Tiempo inválido: {valor}") from e
    if not cifra.is_finite() or cifra.as_tuple().exponent < -1 or not 0 <= cifra <= tope:
        raise ValueError(f"Tiempo fuera de rango o precisión: {valor}")
    return cifra


def indicador(inicio, latencia, permitir_bloqueo=False):
    categorias = INICIOS if permitir_bloqueo else INICIOS[:3]
    opciones(inicio, categorias)
    if inicio == "correcta":
        return float(segundos(latencia, LIMITE))
    if latencia:
        raise ValueError(f"Latencia directa impropia para {inicio}")
    return float(LIMITE)


def medir(fila):
    control = segundos(fila["control_s"], 600)
    panel = segundos(fila["panel_s"], 600)
    pausa = segundos(fila["pausa_s"], 600)
    if abs(panel - control) > DESFASE_MAX or not PAUSA_MIN <= pausa <= PAUSA_MAX:
        raise ValueError("Desfase o pausa fuera de tolerancia. Registra una incidencia técnica.")
    inicio_receta, inicio_ruta = fila["inicio_receta"], fila["inicio_ruta"]
    receta = indicador(inicio_receta, fila["latencia_receta_s"])
    ruta = indicador(inicio_ruta, fila["latencia_ruta_s"], permitir_bloqueo=True)
    bloqueo = float(segundos(fila["bloqueo_s"], 180)) if fila["bloqueo_s"] else None
    if inicio_ruta == "correcta" and (inicio_receta != "correcta" or receta > ruta
                                      or (bloqueo is not None and bloqueo <= ruta)):
        raise ValueError("La ruta válida debe seguir a una receta pertinente y preceder al bloqueo.")
    if inicio_ruta == "bloqueo" and (bloqueo is None or bloqueo > LIMITE):
        raise ValueError("El bloqueo del primario requiere un evento observado dentro de 120 s.")
    if inicio_ruta == "sin_accion" and bloqueo is not None and bloqueo <= LIMITE:
        raise ValueError("El bloqueo observado en la ventana requiere la categoría bloqueo.")
    autonomia = opciones(fila["autonoma_180"], ("", "0", "1"))
    if autonomia == "1" and (bloqueo is not None or "ayuda_previa" in (inicio_receta, inicio_ruta)):
        raise ValueError("Autonomía incompatible con un bloqueo o una pista previa.")
    return Episodio(
        "valida", inicio_receta, receta, inicio_ruta, ruta, bloqueo,
        int(autonomia) if autonomia else None,
        entero(fila["fabricaciones_erradas"]), entero(fila["solicitudes"]),
    )


def cargar_periodos(path, asignacion):
    periodos = {}
    for f in filas(path, CAMPOS):
        codigo = f["codigo"]
        if codigo not in asignacion:
            raise ValueError(f"Código no asignado: {codigo}")
        periodo = int(opciones(f["periodo"], ("1", "2")))
        clave = (codigo, periodo)
        if clave in periodos:
            raise ValueError(f"Periodo duplicado: {clave}")
        escenario, modo, variante = asignacion[codigo].episodio(periodo)
        if (f["escenario"], f["modo"], f["variante"]) != (escenario, modo, str(variante)):
            raise ValueError(f"Desviación de asignación en {clave}. Registra una incidencia.")
        estado = opciones(f["estado"], VALIDOS)
        if estado != "valida":
            if any(f[k] for k in CAMPOS[6:]):
                raise ValueError(f"Resultado oficial en episodio fallido: {clave}. Usa la hoja de eventos.")
            periodos[clave] = Episodio(estado)
        else:
            try:
                periodos[clave] = medir(f)
            except ValueError as exc:
                raise ValueError(f"{clave}: {exc}") from exc
    return periodos


def intervalo(pares):
    if len(pares) < 8:
        return None
    azar = Random(9183)
    replicas = [mean(azar.choices(pares, k=len(pares))) for _ in range(10000)]
    percentiles = quantiles(replicas, n=1000, method="inclusive")
    return [round(percentiles[24], 2), round(percentiles[974], 2)]


def limites_fila(fija, dinamica):
    return (
        (0 if fija is None else fija) - (LIMITE if dinamica is None else dinamica),
        (LIMITE if fija is None else fija) - (0 if dinamica is None else dinamica),
    )


def contadores():
    return {"asignados": 0, "periodos_validos": 0, "en_pares_completos": 0}


def resumir(asignacion, periodos):
    pares, limites, pares_receta = [], [], []
    orden = {k: [] for k in ("F_primero", "D_primero", "E_primero", "T_primero")}
    por_modo = {m: [] for m in ("F", "D")}
    flujo = dict.fromkeys(VALIDOS, 0)
    exposicion, exposicion_bloque = {}, {}
    transiciones = dict.fromkeys(("ambos", "solo_fija", "solo_dinamica", "ninguno", "faltante"), 0)
    categorias_autonomia = ("ninguno", "solo_dinamica", "solo_fija", "ambos")

    for codigo, a in asignacion.items():
        episodios, casos = {}, {}
        for periodo in (1, 2):
            escenario, modo, variante = a.episodio(periodo)
            episodio = periodos.get((codigo, periodo), Episodio("pendiente"))
            flujo[episodio.estado] += 1
            episodios[modo] = episodio
            celda = f"{escenario}{variante}-{modo}-P{periodo}"
            casos[modo] = (celda, f"B{a.bloque}-{celda}")
            for tabla, clave in zip((exposicion, exposicion_bloque), casos[modo]):
                datos = tabla.setdefault(clave, contadores())
                datos["asignados"] += 1
                datos["periodos_validos"] += int(episodio.tiempo_ruta is not None)
            if episodio.estado == "valida":
                por_modo[modo].append(episodio)
        fija, dinamica = episodios["F"], episodios["D"]
        x, y = fija.tiempo_ruta, dinamica.tiempo_ruta
        limites.append(limites_fila(x, y))
        if x is not None and y is not None:
            diferencia = x - y
            pares.append(diferencia)
            pares_receta.append(fija.tiempo_receta - dinamica.tiempo_receta)
            e, m, _ = a.episodio(1)
            orden[f"{e}_primero"].append(diferencia)
            orden[f"{m}_primero"].append(diferencia)
            for claves in casos.values():
                for tabla, clave in zip((exposicion, exposicion_bloque), claves):
                    tabla[clave]["en_pares_completos"] += 1
        if fija.autonoma is None or dinamica.autonoma is None:
            transiciones["faltante"] += 1
        else:
            transiciones[categorias_autonomia[2 * fija.autonoma + dinamica.autonoma]] += 1

    por_variante = {f"{e}{v}-{m}": contadores() for e in "ET" for v in (1, 2) for m in "FD"}
    for clave, conteos in exposicion.items():
        agrupado = por_variante[clave.rsplit("-", 1)[0]]
        for medida, cantidad in conteos.items():
            agrupado[medida] += cantidad
    sin_cobertura = [clave for clave, r in por_variante.items() if r["en_pares_completos"] == 0]
    cotas = [round(mean(p[i] for p in limites), 2) for i in (0, 1)] if limites else None
    sin_resolver = bool(sin_cobertura) or len(pares) < MIN_PARES or (cotas and cotas[0] <= 0 <= cotas[1])
    diagnosticos = []
    if asignacion and sin_cobertura:
        diagnosticos.append("Faltan celdas de variante por modo entre los pares completos.")
    if asignacion and len(pares) < MIN_PARES:
        diagnosticos.append("La cantidad de pares está por debajo del mínimo operativo de 16.")
    if cotas and cotas[0] <= 0 <= cotas[1]:
        diagnosticos.append("Los límites en todos los asignados incluyen cero.")
    ic = intervalo(pares)
    if ic is not None and ic[0] == ic[1]:
        diagnosticos.append("El intervalo de completos es degenerado. No incorpora selección ni faltantes.")
    stats = {}
    for modo, filas_modo in por_modo.items():
        stats[modo] = {
            "validas": len(filas_modo),
            "inicio_receta": {k: sum(r.inicio_receta == k for r in filas_modo) for k in INICIOS[:3]},
            "inicio_ruta": {k: sum(r.inicio_ruta == k for r in filas_modo) for k in INICIOS},
            "acierto_receta_al_limite": sum(r.inicio_receta == "correcta" and r.tiempo_receta == LIMITE for r in filas_modo),
            "inicio_viable_al_limite": sum(r.inicio_ruta == "correcta" and r.tiempo_ruta == LIMITE for r in filas_modo),
            "bloqueos_180": sum(r.bloqueo_s is not None for r in filas_modo),
            "autonomas": sum(r.autonoma == 1 for r in filas_modo),
            "autonomia_observada": sum(r.autonoma is not None for r in filas_modo),
        }
        for nombre in ("errores", "solicitudes", "tiempo_receta", "tiempo_ruta"):
            valores = [getattr(r, nombre) for r in filas_modo if getattr(r, nombre) is not None]
            stats[modo][f"n_{nombre}"] = len(valores)
            stats[modo][f"mediana_{nombre}"] = median(valores) if valores else None
    return {
        "estado": "sin_datos_observados" if not flujo["valida"] else
                  ("contraste_global_sin_resolver" if sin_resolver else "contraste_exploratorio"),
        "personas_asignadas": len(asignacion),
        "periodos_por_estado": flujo,
        "pares_validos": len(pares),
        "primario_reanudacion_viable": {
            "descriptivo_pares_completos_s": round(mean(pares), 2) if pares else None,
            "mediana_diferencias_s": median(pares) if pares else None,
            "ic95_bootstrap_pares_completos_s": ic,
            "limites_todos_los_asignados_s": cotas,
            "contraste_global_s": round(mean(pares), 2) if pares and not sin_resolver else None,
        },
        "primer_acierto_de_receta_descriptivo_s": round(mean(pares_receta), 2) if pares_receta else None,
        "diagnosticos": diagnosticos,
        "celdas_sin_pares": sin_cobertura if asignacion else [],
        "celdas_escenario_variante_modo": por_variante,
        "celdas_escenario_variante_modo_periodo": dict(sorted(exposicion.items())),
        "celdas_bloque_escenario_variante_modo_periodo": dict(sorted(exposicion_bloque.items())),
        "sensibilidad_orden": {k: {"n": len(v), "media_s": round(mean(v), 2) if v else None}
                                for k, v in orden.items()},
        "autonomia_pareada": transiciones,
        "por_modo": stats,
        "limite_s": LIMITE,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("asignacion", type=Path)
    parser.add_argument("periodos", type=Path)
    args = parser.parse_args()
    try:
        a = cargar_asignacion(args.asignacion)
        resultado = resumir(a, cargar_periodos(args.periodos, a))
    except (ValueError, OSError) as e:
        parser.error(str(e))
    print(json.dumps(resultado, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
