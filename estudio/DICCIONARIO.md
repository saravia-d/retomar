# Diccionario de Retomar 2.1

Guardar CSV UTF-8 con coma y punto decimal. Conservar campos vacíos como ausencia de medición. Los códigos R de tres dígitos se vinculan a información de contacto solo en la custodia aprobada. Una fila ausente de periodos cuenta como pendiente.

| Archivo | Columnas principales | Regla |
|---|---|---|
| asignacion | codigo, bloque, secuencia, variante_e | Bloques 1–3; secuencias 1–4; E1 se combina con T2 y E2 con T1 |
| periodos | codigo, periodo, escenario, modo, variante, estado | Identidad exacta de la asignación. Estados `valida`, `tecnica`, `retiro`, `pendiente` |
| periodos | control_s, panel_s, pausa_s | Segundos a una décima. Control y panel desde inicio del reingreso. Pausa independiente. Se exige desfase ≤2.0 s y pausa 87–93 s |
| periodos | inicio_receta, latencia_receta_s | `correcta`, `sin_accion`, `ayuda_previa`. Latencia real del acierto entre 0 y 120 s desde control |
| periodos | inicio_ruta, latencia_ruta_s | Las mismas categorías más `bloqueo`. El evento viable conserva ruta y ocurre antes de bloqueo o ayuda sobre solución. Para `correcta` se registra latencia entre 0 y 120 s |
| periodos | bloqueo_s | Desde control, entre 0 y 180 s si se observó el primer bloqueo. Puede anteceder a la primera receta pertinente. Ausente si no se observó |
| periodos | autonoma_180 | 1 si ambas metas se completan hasta 180 s, con recursos del kit, sin asistencia humana que resuelva y sin bloqueo; 0 si el fracaso fue observable; vacío si falta observación |
| periodos | fabricaciones_erradas, solicitudes | Conteos enteros no negativos. Escribir 0 si se observó el periodo y no ocurrió |
| eventos | observador, tiempo_s, tipo, receta, tandas, viabilidad, motivo, fuente | Un evento por fila. Tiempo relativo al origen de control; panel y control se consignan también desde reingreso en periodos. Observador `principal` o `duplicado`; fuente `en_vivo`, `video_consentido`, `cliente` |
| duplicacion | inicio_principal, latencia_principal_s, inicio_duplicado, latencia_duplicado_s, resolucion | Calendario de duplicación previo al análisis. Latencias directas solo cuando categoría `correcta`. Conservar los dos registros antes de resolver |
| incidencias | tiempo_s, base_tiempo, motivo, efecto, resolucion | Usar `retorno`, `control` o `pausa` como base, según corresponda. No incluir conversaciones ni nombres. |
| formativa | codigo, situacion, accion, informacion_faltante, apoyo, barrera, adaptacion, comprension | Un episodio por persona o más si se declara. Separar relato de observación, sin diagnósticos. Se guarda de forma independiente al piloto |

En una fila fallida no llenar las medidas oficiales. Describir lo observable en eventos e incidencias según el consentimiento. El analizador asigna 120 segundos por regla de ventana a `sin_accion`, `ayuda_previa` y `bloqueo`; una fila con acierto al segundo 120 mantiene su categoría de acierto y la marca directa. Un error de montaje o de lectura del desenlace se queda sin latencia. Si sólo se pierde la porción posterior, conserva el inicio y deja autonomía vacía. Para eventos simultáneos preserva los hechos verificables y la adjudicación.

Tipos de evento de tarea: `recogida`, `bloqueo`, `consulta`, `solicitud`, `pista_humana`, `apoyo_acceso`, `equipo_completo`, `retiro`. Viabilidad `conserva`, `pierde`, `completa` o vacía cuando no aplica. Para ayudas y solicitudes consignar motivos estables como `receta`, `orientacion`, `controles`, `lectura`, `otro`. Para una receta usar el identificador del producto, p. ej. `iron_ingot`. Para discrepancias anotar sólo códigos y reglas, sin reconstruir una observación ausente.
