# Publicación y mantenimiento

El repositorio del proyecto es [saravia-d/retomar](https://github.com/saravia-d/retomar).

Desde la raíz del repositorio, verifica los cambios antes de preparar una publicación:

```powershell
git status --short
.\gradlew.bat clean build
```

En Linux: `sh gradlew clean build`.

Revisa las pruebas generadas en `build/evidencia-retomar/` y ejecuta `runClient` para comprobar la interfaz con la versión de Minecraft indicada en el README.

Para publicar una versión instalable, revisa las etiquetas existentes, el número de versión en Gradle y los metadatos del proyecto. Crea la etiqueta correspondiente en Releases y adjunta el JAR compilado de `build/libs/` (no el JAR de fuentes). Describe los cambios y las pruebas realmente realizadas.

La elección de licencia para el código de Retomar corresponde a su mantenedor. Los avisos de las dependencias se conservan en [NOTICE.md](../NOTICE.md).
