# Retomar

Mod de cliente para Minecraft Java que te ayuda a recordar qué estabas fabricando cuando vuelves a una partida local.

**Autor y mantenedor** [Darien Valentino Saravia Torres · @saravia-d](https://github.com/saravia-d)

> Proyecto independiente de la comunidad de Minecraft, ajeno a Mojang y Microsoft.

## Qué hace

En un mundo local puedes elegir con **K** una ruta guiada para fabricar un pico de madera o antorchas. Retomar conserva tu progreso y muestra el próximo paso al volver. Con **F8** alternas el panel. Puedes reasignar ambas teclas en los controles del juego.

Las partidas preparadas tienen un modo de exploración y uno de taller. Allí la guía dinámica lee la mochila y recomienda una fabricación que deja posible completar el equipo. Por ejemplo, si ya tienes el escudo y quedan troncos y carbón, te puede indicar que fabriques tablones para avanzar hacia las antorchas. Si gastas un material sin reemplazo disponible en el kit, muestra un aviso de bloqueo. La guía fija conserva el objetivo, el hito y la ficha de recetas.

## Instalación

| Componente | Versión probada |
| --- | --- |
| Minecraft Java Edition | 1.21.1 |
| Java | 21 |
| Fabric Loader | 0.16.14 |
| Fabric API | 0.116.6+1.21.1 |

1. Instala Fabric para Minecraft Java 1.21.1.
2. Coloca el JAR de Retomar y el de Fabric API en la carpeta `mods` de ese perfil. Si recibiste el paquete de publicación, usa el JAR de `release/`. También puedes generarlo desde el código fuente.
3. Abre el perfil Fabric y entra a una partida local. Para probar la preparación de equipos, sigue la [demo de exploración](docs/DEMO.md).

[Instalar mods con Fabric](https://docs.fabricmc.net/players/installing-mods)

## Compilación

Necesitas JDK 21, Python 3.12 y acceso a las dependencias para la primera compilación.

```sh
sh gradlew clean build
```

En Windows, desde PowerShell, usa `.\gradlew.bat clean build`. El mod queda en `build/libs/retomar-2.1.0.jar`. Los resultados de prueba quedan en `build/evidencia-retomar/`. Usa `sh gradlew runClient` o `.\gradlew.bat runClient` para iniciar el cliente de desarrollo.

## Cómo funciona

```mermaid
flowchart LR
    A["Inventario local"] --> B["Planificador de recetas"]
    A --> C["Registro de hitos"]
    B --> D["Panel de Retomar"]
    C --> D
```

- [Código del mod](src/main/java/pe/pucp/retomar) con la interfaz Fabric, el estado por partida y el planificador de recetas.
- [Pruebas](pruebas) con los bancos Java, el oráculo independiente de kits y los verificadores de Python.
- [Instrumentos de evaluación](estudio) con preparación de copias locales, protocolo, plantillas vacías y análisis de resultados.

Las pruebas cubren **108 estados de los cuatro kits cerrados**. El planificador detectó los 49 bloqueos y sus pistas conservaron una ruta en los 44 estados factibles con trabajo pendiente. También se recorrieron las ocho combinaciones de kit y modalidad en el cliente. La evaluación con jugadores corresponde al protocolo de estudio posterior. [Método y alcance de la verificación](docs/VERIFICACION.md)

[Créditos y procedencia](NOTICE.md) · [Cómo citar el software](CITATION.cff) · [Publicar el repositorio](docs/PUBLICAR.md)
