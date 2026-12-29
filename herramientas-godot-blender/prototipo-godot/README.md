# Pou de regreso a casa con Liam — Prototipo Godot 4

Un nivel jugable en **Godot 4.3** (gratis), como las imágenes de propuesta:
Pou grande sin orejas, cámara cercana que sigue estilo Red Ball 4,
plataformas de hierba/tierra con textura, muros de piedra, caja sobre botón
que abre la compuerta, pinchos, estrella, ventilador, resorte y casita crema
de tejado rojo como meta. HUD en español: NIVEL / PUNTOS / SALTAR / INFLARSE.

## Controles

- **Teclado:** flechas o A/D para moverse, Espacio/W/↑ para saltar, Z para inflarse y flotar.
- **Táctil:** botones ◀ ▶, SALTAR e INFLARSE en pantalla.
- Flotando, Pou **no atraviesa las bases desde abajo**: se aprieta y la cabeza
  se aplasta un poco de la parte superior. Parpadea y corre con balanceo.

## Abrirlo en tu computadora

1. Descarga Godot 4.3 (gratis) de https://godotengine.org/download
2. Abre Godot → **Importar** → elige `project.godot` de esta carpeta.
3. Pulsa **F5** (ejecutar proyecto). Todo el nivel se genera por código en
   `scripts/main.gd`; no necesitas descargar nada más.

## Compilar APK Android (pasos exactos)

1. En Godot: **Editor → Administrar plantillas de exportación → Descargar e instalar**.
2. Instala **Android Studio** (gratis) y desde su SDK Manager: Android SDK
   Platform 34, Build-Tools 34 y NDK si Godot lo pide.
3. En Godot: **Editor → Configuración del editor → Exportar → Android**:
   pon la ruta del SDK (`.../Android/Sdk`) y la ruta de `debug.keystore`
   (Android Studio lo crea en `~/.android/debug.keystore`; si no existe:
   `keytool -keyalg RSA -genkeypair -alias androiddebugkey -keypass android
   -keystore debug.keystore -storepass android -dname "CN=Android Debug"
   -validity 9999`).
4. **Proyecto → Exportar → Añadir → Android**: deja los valores por defecto,
   marca **Exportar con depuración** para la primera prueba.
5. **Exportar proyecto** → guarda `Pou-Godot.apk` y pásalo a tu teléfono.
   Al instalar, acepta «Permitir desde esta fuente» si Android lo pide.

## Modelos gratuitos CC0 integrados

El nivel ahora usa modelos reales de **Kenney** con licencia **CC0**
(gratis, uso comercial, sin crédito obligatorio; inventario completo en
`LICENCIAS.md`): pinos y robles, nubes, rocas, hierba, flores, arbustos,
hongos, tronco, cerca, bandera, moneda y ladrillo, en
`modelos/kenney/` (~230 KB en total, reutilizados por instancias).
Pou sigue procedural sin orejas: no existe un modelo de Pou CC0.
Capturas: `capturas/02-godot-modelos-cc0-globo.png` y
`capturas/03-godot-modelos-cc0-casita.png`.

> Honesto: este prototipo se verificó importando y corriendo en Linux con
> capturas reales; la APK se compila en tu computadora con los pasos de arriba
> (aquí no hay SDK de Android). El acabado es 3D procedural con texturas
> pintadas por código: se acerca a las imágenes en composición, colores, luz
> y cámara, pero no es el render fotorrealista de la propuesta. El siguiente
> salto sería modelar personajes/cuartos en Blender con rig de huesos.
