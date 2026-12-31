# Retomar

Mod de accesibilidad para Minecraft Java sobre Fabric.

Creé Retomar con el propósito de contribuir a una experiencia de juego más inclusiva para personas con distintas discapacidades y necesidades de acceso, especialmente quienes encuentran dificultades para recordar, organizar o reanudar una tarea después de una interrupción.

Mi propuesta es conservar el contexto de fabricación y ofrecer una guía que permita al jugador decidir cómo continuar, sin tener que reconstruir mentalmente todo el progreso ni depender de otra persona para recordar la tarea.

Darien Valentino Saravia Torres · [@saravia-d](https://github.com/saravia-d)

## Inclusión y ODS 10

El proyecto se alinea con el [ODS 10, meta 10.2](https://www.un.org/sustainabledevelopment/es/inequality/), que promueve la inclusión de todas las personas, incluidas las personas con discapacidad. Retomar es mi contribución a este objetivo desde la ingeniería informática aplicada a videojuegos.

| Funcionalidad | Propósito de accesibilidad |
| --- | --- |
| Progreso persistente por mundo y jugador | Apoyar la recuperación de la memoria de la tarea tras una pausa. |
| Objetivo, último hito y siguiente paso | Reducir la carga de recordar y organizar una secuencia. |
| Guía dinámica y alerta de bloqueo en escenarios preparados | Facilitar decisiones sobre los recursos y las recetas disponibles. |
| Teclas reasignables y panel opcional | Dar flexibilidad de acceso y control de la información. |

Estas son finalidades de diseño, no beneficios clínicos ni resultados de una evaluación con personas. El alcance actual se centra en barreras de reanudación de tareas y no garantiza accesibilidad para todas las discapacidades. Para conocer los límites y la evaluación propuesta, consulta [accesibilidad e inclusión](docs/ACCESIBILIDAD.md).

## Uso

En una partida local, pulsa `K` para elegir la ruta de un pico de madera o de antorchas. El progreso se conserva por mundo y jugador. Con `F8` se muestra u oculta el panel; ambas teclas se pueden reasignar.

En los escenarios preparados de exploración y taller, la guía dinámica analiza los recursos disponibles y propone una fabricación que mantiene viable el objetivo. Si los insumos ya no permiten completar el equipo, avisa del bloqueo. La modalidad fija conserva el objetivo, el hito y las recetas sin proponer el siguiente paso.

## Instalación

| Dependencia | Versión |
| --- | --- |
| Minecraft Java Edition | 1.21.1 |
| Java | 21 |
| Fabric Loader | 0.16.14 |
| Fabric API | 0.116.6+1.21.1 |

Instala Fabric y coloca el JAR de Retomar junto con Fabric API en la carpeta `mods` del perfil. Para probar los escenarios preparados, consulta [la demo](docs/DEMO.md).

## Compilación

Requiere JDK 21 y Python 3.12.

Linux:

```sh
sh gradlew clean build
```

Windows:

```powershell
.\gradlew.bat clean build
```

El archivo instalable se genera en `build/libs/retomar-2.1.0.jar`. La evidencia de las pruebas queda en `build/evidencia-retomar/`. La tarea `runClient` inicia el cliente de desarrollo.

## Implementación

- `client/`: integración con Fabric, inventario e interfaz.
- `core/`: rutas, progreso y persistencia por partida.
- `estudio/`: planificador de recetas, kits cerrados y registro de hitos.
- `pruebas/`: regresiones, oráculo de fabricación y verificaciones automatizadas.

Dentro de `src/main/java/pe/pucp/retomar` organicé la lógica de dominio por separado de la interfaz. El planificador conserva el último resultado mientras las cantidades del inventario no cambien; el seguimiento normal solo cuenta el recurso necesario para el siguiente paso. [Detalles de rendimiento y verificación](docs/VERIFICACION.md).

## Alcance de la evaluación

El banco de kits cerrados comprende 108 estados: 15 terminales, 44 factibles con trabajo pendiente y 49 bloqueados. En la versión base se recorrieron las ocho combinaciones de kit y modalidad en el cliente. La evaluación con jugadores sigue siendo una propuesta y se detalla en el [protocolo de estudio](estudio/PROTOCOLO.md); no constituye un resultado de investigación con participantes.

[Dependencias y procedencia](NOTICE.md) · [Citación](CITATION.cff)

Proyecto independiente, sin afiliación con Mojang o Microsoft.
