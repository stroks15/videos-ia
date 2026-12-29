# Pou Godot en GitHub Codespaces desde tu Android (gratis)

Máquina Linux en la nube para trabajar el prototipo sin computadora.
Tu cuenta personal gratuita de GitHub incluye **120 horas-núcleo al mes**:
en máquina de **2 núcleos son 60 horas**, en 4 núcleos 30 horas.
Regla de oro: **detén el codespace al terminar** para no gastar cuota.

> Honesto: Codespaces **no tiene GPU**. Sirve para código, importar,
> correr el nivel headless, capturas por software, Blender sin interfaz
> (modelar por scripts/exportar) y compilar la APK. Para editar viendo
> el 3D con fluidez, el editor oficial de Godot en tu Android o una
> computadora siguen siendo mejores.

## 1. Sube el proyecto a un repo tuyo (una sola vez)

Elige una vía:

- **Repo nuevo con el ZIP:** en github.com (navegador de tu Android) toca
  **+ → New repository**, nombre `pou-godot-prototipo`, privado si quieres,
  **Create repository**. Luego **uploading an existing file** y sube el ZIP
  descomprimido archivo por archivo, o mejor: crea el codespace vacío y
  arrastra la carpeta al explorador de VS Code.
- **Repo existente:** si ya subiste el prototipo a un repo, úsalo tal cual;
  solo asegúrate de que `.devcontainer/` quede en la raíz del repo.

Nada se sube solo: este paso lo haces tú con tu cuenta `stroks15`.

## 2. Crea el codespace (2 núcleos = 60 h gratis)

1. En tu repo toca el botón verde **Code → pestaña Codespaces**.
2. Toca **... → New with options** y elige máquina **2-core** (8 GB RAM).
   Con 4-core va más rápido pero gastas el doble de cuota.
3. **Create codespace**. La primera vez tarda unos minutos: instala
   Godot 4.3 oficial, Blender y prueba la importación solo
   (`postCreateCommand`). Las siguientes veces abre rápido.
4. Se abre VS Code en el navegador de tu Android. Ponlo horizontal y,
   si puedes, conecta teclado/mouse por Bluetooth.

## 3. Comandos exactos (terminal de VS Code: Terminal → New Terminal)

```bash
# Probar: importar + correr el nivel + captura real
bash scripts/codespaces-probar.sh

# Solo importar (rápido, gasta poca cuota)
bash scripts/codespaces-probar.sh --solo-importar

# Ver versiones
godot --version
blender --version

# Blender sin interfaz: exportar un .blend a glTF para Godot
blender -b modelo.blend --python-expr "import bpy; bpy.ops.export_scene.gltf(filepath='modelo.glb')"

# APK Android (primera vez descarga ~1 GB de plantillas + SDK; ten paciencia)
bash scripts/codespaces-exportar-apk.sh
```

La captura queda en `capturas/codespaces-nivel.png` y la APK en
`Pou-Godot.apk`: en el explorador de archivos, clic derecho (mantener
presionado en Android) → **Download** para bajarla a tu teléfono.

## 4. Detén el codespace SIEMPRE al terminar

- En github.com/codespaces: tu codespace → **... → Stop codespace**.
- O en VS Code: paleta de comandos → **Codespaces: Stop Current Codespace**.

Detenido no gasta cuota de cómputo (solo un poco de almacenamiento:
15 GB-mes gratis, el proyecto pesa ~1.3 MB). Borra codespaces viejos
que ya no uses: **... → Delete**.

## 5. MCP Godot y Blender (gratis, sin claves, local)

Configuración lista en `.vscode/mcp.json` de este proyecto:

- **Godot MCP** (Coding-Solo, MIT): `npx -y @coding-solo/godot-mcp`.
  Necesita el editor Godot abierto en la misma máquina; en Codespaces
  sin GPU el editor gráfico no es práctico, así que úsalo en tu
  computadora o con el editor Android. Aquí queda documentado.
- **Blender MCP** (mcp-for-blender, GPL-3.0): `uvx mcp-for-blender`,
  telemetría apagada. Igual: necesita Blender abierto con su add-on;
  en Codespaces Blender va sin interfaz, así que el MCP aplica en
  máquina con pantalla.

Ninguna clave, ningún pago, ningún puerto expuesto a internet.

## Límites honestos

- Sin GPU: render por software, capturas lentas, nada de editor 3D fluido.
- Cuota: 60 h/mes en 2 núcleos; si se acaba sin método de pago,
  Codespaces se detiene hasta el mes siguiente (no te cobra solo).
- La APK de depuración sirve para tu teléfono; publicar en Play Store
  es otro proceso (cuenta de desarrollador de pago, no incluido aquí).
