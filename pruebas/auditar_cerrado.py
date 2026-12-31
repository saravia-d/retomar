"""Recuento reproducible de estados con una tanda por paso en los cuatro kits de Retomar."""
import argparse
from collections import defaultdict, deque
import json
from pathlib import Path
import subprocess
import sys
import tempfile

from herramientas import java

base = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(base / 'estudio'))
from preparar_mundo import CASOS

mapa = dict(zip(
    'oak_log oak_planks stick iron_nugget iron_ingot coal oak_slab shield torch barrel oak_sign'.split(),
    'TRONCO TABLON PALO PEPITA HIERRO CARBON LOSA ESCUDO ANTORCHA BARRIL LETRERO'.split()))
materiales = tuple(mapa.values())
indices = {m: i for i, m in enumerate(materiales)}
recetas = {
    'TABLON': (4, {'TRONCO': 1}), 'PALO': (4, {'TABLON': 2}),
    'HIERRO': (1, {'PEPITA': 9}), 'LOSA': (6, {'TABLON': 3}),
    'ESCUDO': (1, {'TABLON': 6, 'HIERRO': 1}), 'ANTORCHA': (4, {'CARBON': 1, 'PALO': 1}),
    'BARRIL': (1, {'TABLON': 6, 'LOSA': 2}), 'LETRERO': (3, {'TABLON': 6, 'PALO': 1}),
}
conjuntos = {
    'exploracion': (('TABLON', 'PALO', 'HIERRO', 'ESCUDO', 'ANTORCHA'), {'ESCUDO': 1, 'ANTORCHA': 8}),
    'taller': (('TABLON', 'PALO', 'LOSA', 'BARRIL', 'LETRERO'), {'BARRIL': 1, 'LETRERO': 3}),
}

JAVA = r'''
import java.io.*;
import pe.pucp.retomar.estudio.PlanCerrado;
import pe.pucp.retomar.estudio.Escenario;
import pe.pucp.retomar.estudio.Escenario.Material;
public class Consulta {
    public static void main(String[] args) throws Exception {
        try (var lector = new BufferedReader(new InputStreamReader(System.in))) {
            for (String linea; (linea=lector.readLine()) != null;) {
                var partes=linea.split(" ");
                var e=Escenario.valueOf(partes[0]);
                var conteo=new int[Material.values().length];
                for (int i=0; i<conteo.length; i++) conteo[i]=Integer.parseInt(partes[i+1]);
                var resultado=PlanCerrado.evaluar(e, m -> conteo[m.ordinal()]);
                System.out.println(resultado.estado()+"|"+resultado.pista()
                    .map(p -> p.material()+"|"+p.unidades()+"|"+p.accion()).orElse("-"));
            }
        }
    }
}
'''

def convertir(estado, salida):
    rinde, insumos = recetas[salida]
    if any(estado[indices[m]] < n for m, n in insumos.items()):
        return None
    nuevo = list(estado)
    for m, n in insumos.items():
        nuevo[indices[m]] -= n
    nuevo[indices[salida]] += rinde
    return tuple(nuevo)


def mapa_estados(kit, nombre):
    nombres, objetivos = conjuntos[nombre]
    cuenta = {mapa[n]: q for n, q in kit.items()}
    inicio = tuple(cuenta.get(m, 0) for m in materiales)
    aristas = {}
    inverso = defaultdict(list)
    abiertos = deque([inicio])
    vistos = {inicio}
    metas = set()
    while abiertos:
        estado = abiertos.popleft()
        if all(estado[indices[m]] >= n for m, n in objetivos.items()):
            metas.add(estado)
            aristas[estado] = {}
            continue
        aristas[estado] = {}
        for receta in nombres:
            destino = convertir(estado, receta)
            if destino is None:
                continue
            aristas[estado][receta] = destino
            inverso[destino].append(estado)
            if destino not in vistos:
                abiertos.append(destino)
                vistos.add(destino)
    distancia = dict.fromkeys(metas, 0)
    nodos = deque(metas)
    while nodos:
        estado = nodos.popleft()
        for previo in inverso[estado]:
            if previo not in distancia:
                distancia[previo] = distancia[estado]+1
                nodos.append(previo)
    return inicio, aristas, metas, distancia


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("salida", type=Path)
    args = parser.parse_args()
    args.salida.mkdir(parents=True, exist_ok=True)
    escenarios = {}
    filas = []
    for (nombre, variante), kit in CASOS.items():
        caso = nombre[0].upper()+str(variante)
        escenarios[caso] = mapa_estados(kit, nombre)
        filas.extend((caso, nombre.upper(), estado) for estado in escenarios[caso][1])
    with tempfile.TemporaryDirectory() as temporal:
        t = Path(temporal)
        (t / 'Consulta.java').write_text(JAVA, encoding='utf-8')
        src = base / "src/main/java/pe/pucp/retomar/estudio"
        subprocess.run([java("javac"), "-encoding", "UTF-8", "-d", str(t),
                        str(src / "Escenario.java"), str(src / "PlanCerrado.java"),
                        str(t / "Consulta.java")], check=True)
        entrada = ''.join(f'{e} ' + ' '.join(map(str, st))+'\n' for _,e,st in filas)
        salida = subprocess.run([java("java"),'-cp',str(t),'Consulta'], input=entrada,
                                 text=True, capture_output=True, check=True).stdout.splitlines()
    assert len(salida)==len(filas)
    sal = {caso: {} for caso in escenarios}
    for (caso, _, estado), pista in zip(filas,salida):
        sal[caso][estado] = pista
    resultado = {}
    detalles = []
    for caso, (init, aristas, metas, distancia) in escenarios.items():
        validos, bloqueados, minimas = 0, 0, 0
        for estado in aristas:
            clase, evidencia = sal[caso][estado].split("|", 1)
            dis = distancia.get(estado)
            esperado = "BLOQUEADO" if dis is None else ("COMPLETO" if dis == 0 else "FACTIBLE")
            assert clase == esperado, (caso, estado, clase, esperado)
            detalles.append({"kit": caso, "inventario": dict(zip(materiales, estado)),
                             "estado": clase, "tandas_minimas": dis, "pista": evidencia})
            if clase == "BLOQUEADO":
                assert evidencia == "-", (caso, estado, evidencia)
                bloqueados += 1
            elif clase == "COMPLETO":
                assert evidencia == "-"
            else:
                m, unidades, mensaje = evidencia.split("|", 2)
                pasos, sobrante = divmod(int(unidades), recetas[m][0])
                assert mensaje.startswith("Fabrica ") and pasos > 0 and sobrante == 0
                actual = estado
                for _ in range(pasos):
                    actual = convertir(actual, m)
                    assert actual in distancia, (caso, estado, evidencia)
                validos += 1
                minimas += pasos + distancia[actual] == dis
        resultado[caso] = {"estados": len(aristas), "terminales": len(metas),
                           "factibles_no_terminales": validos, "bloqueados": bloqueados,
                           "pistas_en_camino_minimo": minimas, "tandas_minimas_desde_pausa": distancia[init]}
    totales = {k: sum(fila[k] for fila in resultado.values()) for k in
               ("estados", "terminales", "factibles_no_terminales", "bloqueados", "pistas_en_camino_minimo")}
    assert (totales["estados"], totales["terminales"], totales["factibles_no_terminales"],
            totales["bloqueados"]) == (108, 15, 44, 49), totales
    def escribir(nombre, contenido):
        (args.salida / nombre).write_text(json.dumps(contenido, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    escribir("kits_2_1.json", {"por_kit": resultado, "total": totales})
    escribir("estados_kits_2_1.json", detalles)
    print(json.dumps(totales, ensure_ascii=False))


if __name__ == "__main__":
    main()
