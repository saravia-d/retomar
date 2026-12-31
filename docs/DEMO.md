# Demo de exploración

La demo E1 empieza con tablones, un lingote, troncos y carbón. Fabrica el escudo, guarda y vuelve al mundo. La guía recupera el hito y te indica cómo preparar las ocho antorchas restantes.

## Preparar una partida

Instala el mod en el perfil descrito en el [README](../README.md). Crea y cierra un mundo plano de un jugador con comandos habilitados. Desde la carpeta del repositorio, pasa al preparador la ruta del mundo y una ruta nueva en la carpeta de partidas del perfil.

En Windows, con la carpeta predeterminada del juego, puedes usar PowerShell.

```powershell
$saves = Join-Path $env:APPDATA '.minecraft\saves'
python estudio/preparar_mundo.py crear-copia (Join-Path $saves 'MundoBase') (Join-Path $saves 'RetomarDemo')
python estudio/preparar_mundo.py preparar (Join-Path $saves 'RetomarDemo') exploracion dinamica 1 --finalidad demo
```

En Linux o macOS, cambia las rutas por las de tu perfil.

```sh
python3 estudio/preparar_mundo.py crear-copia "/ruta/saves/MundoBase" "/ruta/saves/RetomarDemo"
python3 estudio/preparar_mundo.py preparar "/ruta/saves/RetomarDemo" exploracion dinamica 1 --finalidad demo
```

## Reanudar en el juego

1. Abre la copia. En `/datapack list` verifica que esté habilitado `file/retomar-laboratorio-21.zip`. Si aparece deshabilitado, usa `/datapack enable "file/retomar-laboratorio-21.zip"`.
2. Ejecuta `/reload`, espera a que termine y ejecuta `/function retomarlab:preparar`.
3. Fabrica un escudo en la mesa. La preparación está lista cuando el panel te pide guardar y salir.
4. Guarda, sal al menú y reabre el mismo mundo. El HUD debería mostrar el hito del escudo y la pista para fabricar tablones.
5. Fabrica los tablones, los palos y las ocho antorchas. Usa **K** para consultar la ficha o **F8** para alternar el panel. El indicador breve también se puede alternar dentro de la mesa o el inventario.

Puedes preparar otra copia con `exploracion fija 1` para comparar la presentación, con `exploracion dinamica 2` para el kit de escudo pendiente o con `taller dinamica 1` o `2` para fabricar barril y letreros.

Si la demo queda bloqueada, el operador puede restaurar el inventario del punto de pausa con `/function retomarlab:recuperar_demo`. Para empezar de nuevo con otro kit, cierra la partida y usa `restaurar-copia` con una ruta nueva. La copia conserva su respaldo local.
