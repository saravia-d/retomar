"""Resume motivos de asistencia y coteja los episodios codificados por dos observadores."""
import argparse
from collections import Counter
import json
from pathlib import Path
from statistics import median

from analizar import INICIOS, LIMITE, cargar_asignacion, cargar_periodos, filas, indicador, opciones, segundos

EVENTOS = ("codigo", "periodo", "observador", "tiempo_s", "tipo", "receta",
           "tandas", "viabilidad", "motivo", "fuente")
DUPLICACION = ("codigo", "periodo", "inicio_principal", "latencia_principal_s",
               "inicio_duplicado", "latencia_duplicado_s", "resolucion")
TIPOS = ("recogida", "bloqueo", "consulta", "solicitud", "pista_humana",
         "apoyo_acceso", "equipo_completo", "retiro")
MOTIVOS = ("receta", "orientacion", "controles", "lectura", "otro")
CATEGORIAS = ("solicitud", "pista_humana", "apoyo_acceso")


def episodio(fila, asignacion):
    codigo = fila["codigo"]
    if codigo not in asignacion:
        raise ValueError(f"Código no asignado: {codigo}")
    periodo = int(opciones(fila["periodo"], ("1", "2")))
    return (codigo, periodo), asignacion[codigo].episodio(periodo)[1]


def motivos(asignacion, ruta_eventos):
    resumen = {modo: {k: Counter() for k in CATEGORIAS} for modo in ("F", "D")}
    for f in filas(ruta_eventos, EVENTOS):
        _, modo = episodio(f, asignacion)
        tipo = opciones(f["tipo"], TIPOS)
        rol = opciones(f["observador"], ("principal", "duplicado"))
        segundos(f["tiempo_s"], 180)
        opciones(f["fuente"], ("en_vivo", "video_consentido", "cliente"))
        if tipo in CATEGORIAS:
            motivo = opciones(f["motivo"], MOTIVOS)
            if rol == "principal":
                resumen[modo][tipo][motivo] += 1
    return resumen


def acuerdo(asignacion, periodos, ruta):
    repeticiones = set()
    coincidencias = 0
    diferencias = []
    for f in filas(ruta, DUPLICACION):
        clave, _ = episodio(f, asignacion)
        if clave in repeticiones or clave not in periodos or periodos[clave].estado != "valida":
            raise ValueError(f"Duplicación repetida o fuera de los episodios válidos en {clave}")
        repeticiones.add(clave)
        categorias = tuple(opciones(f[f"inicio_{observador}"], INICIOS)
                           for observador in ("principal", "duplicado"))
        tiempos = tuple(indicador(categoria, f[f"latencia_{observador}_s"], permitir_bloqueo=True)
                        for categoria, observador in zip(categorias, ("principal", "duplicado")))
        coincidencias += int(categorias[0] == categorias[1])
        if categorias == ("correcta", "correcta"):
            diferencias.append(abs(tiempos[0] - tiempos[1]))
    n = len(repeticiones)
    elegibles = sum(e.estado == "valida" for e in periodos.values())
    tasa = round(coincidencias / n, 3) if n else None
    mediana = round(median(diferencias), 2) if diferencias else None
    minimo = max(4, (elegibles + 3) // 4)
    return {"periodos_validos": elegibles, "duplicados": n, "minimo_duplicados": minimo,
            "coincidencias_de_categoria": coincidencias, "proporcion_acuerdo": tasa,
            "inicios_viables_cotejados": len(diferencias), "diferencia_absoluta_mediana_s": mediana,
            "criterio_observacion_cumplido": n >= minimo and tasa >= .90
            and mediana is not None and mediana <= .5}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for nombre in ("asignacion", "periodos", "eventos", "duplicacion"):
        p.add_argument(nombre, type=Path)
    args = p.parse_args()
    try:
        a = cargar_asignacion(args.asignacion)
        datos = cargar_periodos(args.periodos, a)
        resultado = {"motivos_por_modo": motivos(a, args.eventos), "acuerdo": acuerdo(a, datos, args.duplicacion)}
    except (OSError, ValueError) as exc:
        p.error(str(exc))
    print(json.dumps(resultado, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
