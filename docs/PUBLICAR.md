# Publicar Retomar en GitHub

El nombre preparado es `saravia-d/retomar`. La descripción sugerida para GitHub es «Mod de Fabric que recupera el siguiente paso de fabricación al volver a una partida local de Minecraft Java».

## Primer commit con tu cuenta

Desde PowerShell, abre la carpeta `retomar-fabric` que contiene el README. Copia el correo `noreply` de tu cuenta desde Settings → Emails. GitHub usa el correo del commit para asociarlo a tu perfil. [Configuración de correos en GitHub](https://github.com/settings/emails)

```powershell
git init -b main
git config user.name "Darien Valentino Saravia Torres"
$correo = Read-Host "Tu correo noreply de GitHub"
git config user.email "$correo"
git add .
git status --short
git commit -m "Publicar Retomar 2.1"
```

Comprueba que GitHub CLI esté autenticado con `gh auth status`. Para crear el repositorio visible en tu portafolio y subir el commit, ejecuta lo siguiente. Puedes usar `--private` si prefieres revisarlo primero en privado.

```powershell
gh repo create saravia-d/retomar --source=. --remote=origin --push --public
```

Si ya creaste un repositorio vacío desde la web, usa `git remote add origin https://github.com/saravia-d/retomar.git` y `git push -u origin main`. [Guía oficial de importar código local](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github)

## Primera versión instalable

En Releases crea una versión con la etiqueta `v2.1.0` y adjunta `retomar-2.1.0.jar` desde la carpeta `release/` del paquete. También puedes compilar el JAR localmente o usar el artefacto de GitHub Actions. Si ya tienes publicaciones, revisa el número de versión antes de asignar la etiqueta.

Contenido sugerido para la descripción de la versión.

> Retomar 2.1.0 para Minecraft Java 1.21.1 con Fabric. Conserva hitos al volver a una partida local y muestra próximos pasos en los kits de exploración y taller. Clasifica los casos en equipo completo, fabricación posible o bloqueo por falta de recursos. Incluye instrucciones para probar las guías fija y dinámica.

La elección de una licencia para el código de Retomar queda con su mantenedor. Si eliges una, incorpórala en un archivo `LICENSE` y declárala en `fabric.mod.json` antes de publicar la versión que corresponda. [Licencias de repositorios en GitHub](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/licensing-a-repository)
