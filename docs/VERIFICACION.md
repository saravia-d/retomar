# Verificación técnica

La tarea `check` de Gradle ejecuta los bancos del proyecto. `build` incluye esa tarea y genera un JAR remapeado para instalar el mod. El cliente de desarrollo se prueba aparte.

| Comprobación | Resultado de la versión base 2.1 |
| --- | --- |
| Regresión de rutas en mundos locales | 1 049 comprobaciones |
| Estado, reingreso y kits de laboratorio | 236 comprobaciones |
| Oráculo independiente de kits cerrados | 108 estados, 15 terminales, 44 factibles y 49 bloqueados |
| Preparación, copia y restauración de mundos | Dos pruebas de Python, con los ocho montajes en el banco |
| Análisis y revisión de observaciones | Seis pruebas de Python con datos sintéticos |
| Interfaz del cliente de desarrollo | Ocho combinaciones de kit y modo recorridas en la versión base |

Los bancos técnicos verifican el comportamiento del software, no su impacto en personas con discapacidad. Los propósitos, límites y evaluación prevista de la accesibilidad se documentan en [Accesibilidad e inclusión](ACCESIBILIDAD.md).

## Qué comprueba el oráculo

`auditar_cerrado.py` enumera los estados alcanzables desde el punto de pausa de cada kit. Una arista representa una tanda legal de una receta del catálogo. El script propaga hacia atrás la distancia desde los estados terminales y compara cada clase con `PlanCerrado.java`. Si el mod propone fabricar algo, el script aplica la pista y verifica que, tras cada tanda, todavía quede ruta a las dos metas.

El resultado cubre equipos cerrados con insumos definidos. La navegación y las recetas elegidas por jugadores se estudiarían con [el protocolo del piloto](../estudio/PROTOCOLO.md). [Resultados del banco independiente](evidencia/kits_2_1.json)

## Probar la interfaz

`pruebas/preparar_matriz_cliente.py` crea copias descartables en un perfil de prueba.

```sh
python3 pruebas/preparar_matriz_cliente.py "/ruta/MundoBase" "/ruta/saves"
```

En cada copia habilita los paquetes de datos de Retomar y ejecuta `/reload`. Prepara la mochila con `/function retomarlab:preparar` y pasa al punto de pausa con `/function retomarqa:checkpoint`. Guarda y vuelve al mundo. Las funciones `retomarqa:cambio`, `retomarqa:fin` y `retomarqa:desvio` permiten revisar el cambio de la pista, la meta completa y el bloqueo. Repite en la guía fija y la dinámica para cada kit. [Matriz de verificación del cliente](evidencia/matriz_cliente.csv)

## Rendimiento

En el seguimiento normal, solo se cuenta el recurso del próximo paso; el recorrido termina tan pronto como alcanza la cantidad necesaria. Para N ranuras, el peor caso es O(N) en tiempo y O(1) en memoria auxiliar. Ya no se crea un mapa de todos los recursos por tick.

En los escenarios cerrados, el inventario se cuenta en un arreglo reutilizable de M materiales. La sesión compara las cantidades con la última observación y evita ejecutar el planificador cuando no han cambiado. El caso estable requiere O(N + M) en tiempo y O(M) en espacio persistente, sin nuevas estructuras de conteo por tick. Los cambios hacen que se recalcule el plan. Los reintentos de guardado no dependen de la caché.

La comprobación de viabilidad agrega las necesidades mediante un recorrido topológico de recetas, O(M + E) en tiempo y O(M) en memoria, donde E es el total de dependencias entre materiales. La selección de una pista puede ejecutar comprobaciones adicionales de viabilidad; no se atribuye esa complejidad a toda la selección. El identificador SHA-256 del archivo de progreso se recalcula al cambiar de mundo o jugador, no una vez por tick.

Tras la revisión de rendimiento, los bancos del núcleo y modo de estudio incluyen 1 049 y 244 comprobaciones respectivamente; se mantienen los 108 estados del oráculo. Las ocho combinaciones de interfaz corresponden a la versión base, no a una nueva ejecución del cliente.

Las mejoras reducen operaciones y asignaciones de memoria; no representan una medición de FPS ni un benchmark de CPU. Las pruebas de regresión del caché verifican que se reutiliza un plan sin cambios y se recalcula al recuperar recursos o completar el equipo.
