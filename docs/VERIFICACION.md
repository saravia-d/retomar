# Verificación técnica

La tarea `check` de Gradle ejecuta los bancos del proyecto. `build` incluye esa tarea y genera un JAR remapeado para instalar el mod. El cliente de desarrollo se prueba aparte.

| Comprobación | Resultado de Retomar 2.1 |
| --- | --- |
| Regresión de rutas en mundos locales | 1 049 comprobaciones |
| Estado, reingreso y kits de laboratorio | 236 comprobaciones |
| Oráculo independiente de kits cerrados | 108 estados, 15 terminales, 44 factibles y 49 bloqueados |
| Preparación, copia y restauración de mundos | Dos pruebas de Python, con los ocho montajes en el banco |
| Análisis y revisión de observaciones | Seis pruebas de Python con datos sintéticos |
| Interfaz del cliente de desarrollo | Ocho combinaciones de kit y modo recorridas en la versión base |

## Qué comprueba el oráculo

`auditar_cerrado.py` enumera los estados alcanzables desde el punto de pausa de cada kit. Una arista representa una tanda legal de una receta del catálogo. El script propaga hacia atrás la distancia desde los estados terminales y compara cada clase con `PlanCerrado.java`. Si el mod propone fabricar algo, el script aplica la pista y verifica que, tras cada tanda, todavía quede ruta a las dos metas.

El resultado cubre equipos cerrados con insumos definidos. La navegación y las recetas elegidas por jugadores se estudiarían con [el protocolo del piloto](../estudio/PROTOCOLO.md). [Resultados del banco independiente](evidencia/kits_2_1.json)

## Probar la interfaz

`pruebas/preparar_matriz_cliente.py` crea copias descartables en un perfil de prueba.

```sh
python3 pruebas/preparar_matriz_cliente.py "/ruta/MundoBase" "/ruta/saves"
```

En cada copia habilita los paquetes de datos de Retomar y ejecuta `/reload`. Prepara la mochila con `/function retomarlab:preparar` y pasa al punto de pausa con `/function retomarqa:checkpoint`. Guarda y vuelve al mundo. Las funciones `retomarqa:cambio`, `retomarqa:fin` y `retomarqa:desvio` permiten revisar el cambio de la pista, la meta completa y el bloqueo. Repite en la guía fija y la dinámica para cada kit. [Matriz de verificación del cliente](evidencia/matriz_cliente.csv)
