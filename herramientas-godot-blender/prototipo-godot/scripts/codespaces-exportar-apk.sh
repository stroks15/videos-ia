#!/usr/bin/env bash
# Exporta la APK Android del prototipo Pou desde Codespaces (gratis).
# Honesto: descarga plantillas de Godot (~1 GB) y el SDK de Android la
# primera vez; eso consume tiempo de tu cuota gratuita (60 h/mes en
# 2 núcleos). Hazlo solo cuando quieras la APK, no en cada sesión.
set -euo pipefail
cd "$(dirname "$0")/.."

GODOT_VERSION="4.3-stable"
PLANTILLAS_URL="https://github.com/godotengine/godot/releases/download/4.3-stable/Godot_v4.3-stable_export_templates.tpz"
DIR_PLANTILLAS="$HOME/.local/share/godot/export_templates/4.3.stable"
SDK_DIR="$HOME/android-sdk"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

echo "== 1/5 Plantillas de exportación Godot 4.3 =="
if [ ! -f "$DIR_PLANTILLAS/android_debug.apk" ]; then
  mkdir -p "$DIR_PLANTILLAS" /tmp/plantillas
  curl -fsSL "$PLANTILLAS_URL" -o /tmp/plantillas.tpz
  unzip -q -o /tmp/plantillas.tpz -d /tmp/plantillas
  cp -r /tmp/plantillas/templates/* "$DIR_PLANTILLAS/"
fi
ls "$DIR_PLANTILLAS" | head

echo "== 2/5 SDK de Android (herramientas de línea de comandos) =="
if [ ! -d "$SDK_DIR/cmdline-tools" ]; then
  mkdir -p "$SDK_DIR/cmdline-tools"
  curl -fsSL "$CMDLINE_URL" -o /tmp/cmdline.zip
  unzip -q -o /tmp/cmdline.zip -d "$SDK_DIR/cmdline-tools"
  mv "$SDK_DIR/cmdline-tools/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
fi
export ANDROID_HOME="$SDK_DIR"
export PATH="$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$PATH"
yes | sdkmanager --licenses >/dev/null || true
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"

echo "== 3/5 Llave de depuración (gratis, solo para tu teléfono) =="
if [ ! -f "$HOME/.android/debug.keystore" ]; then
  mkdir -p "$HOME/.android"
  keytool -keyalg RSA -genkeypair -alias androiddebugkey -keypass android \
    -keystore "$HOME/.android/debug.keystore" -storepass android \
    -dname "CN=Android Debug" -validity 9999
fi

echo "== 4/5 Configuración de exportación =="
if [ ! -f export_presets.cfg ]; then
  cat > export_presets.cfg <<'CFG'
[preset.0]
name="Android"
platform="Android"
runnable=true
dedicated_server=false
custom_features=""
export_filter="all_resources"
include_filter=""
exclude_filter=""
export_path="Pou-Godot.apk"
encryption_include_filters=""
encryption_exclude_filters=""
encrypt_pck=false
encrypt_directory=false

[preset.0.options]
custom_template/debug=""
custom_template/release=""
gradle_build/use_gradle_build=false
gradle_build/gradle_build_directory=""
gradle_build/android_source_template=""
gradle_build/compress_native_libraries=false
gradle_build/export_format=0
gradle_build/min_sdk=""
gradle_build/target_sdk=""
architectures/armeabi-v7a=false
architectures/arm64-v8a=true
architectures/x86=false
architectures/x86_64=false
version/code=1
version/name="1.0"
package/unique_name="com.edgar.pougodot"
package/name="Pou de regreso a casa con Liam"
package/signed=true
package/app_category=2
package/retain_data_on_uninstall=false
package/exclude_from_recents=false
package/show_in_android_tv=false
package/show_in_launcher=true
package/show_as_launcher_app=false
launcher_icons/main_192x192=""
launcher_icons/adaptive_foreground_432x432=""
launcher_icons/adaptive_background_432x432=""
graphics/opengl_debug=false
xr_features/xr_mode=0
screen/immersive_mode=true
screen/support_small=true
screen/support_normal=true
screen/support_large=true
screen/support_xlarge=true
user_data_backup/allow=false
command_line/extra_args=""
apk_expansion/enable=false
apk_expansion/SALT=""
apk_expansion/public_key=""
permissions/custom_permissions=PackedStringArray()
CFG
  echo "export_presets.cfg creado."
fi

# Godot lee la ruta del SDK y la llave desde la configuración del editor.
DIR_EDITOR="$HOME/.config/godot"
mkdir -p "$DIR_EDITOR"
cat > "$DIR_EDITOR/editor_settings-4.3.tres" <<EOF
[gd_resource type="EditorSettings" format=3]

[resource]
export/android/android_sdk_path = "$SDK_DIR"
export/android/debug_keystore = "$HOME/.android/debug.keystore"
export/android/debug_keystore_user = "androiddebugkey"
export/android/debug_keystore_pass = "android"
EOF

echo "== 5/5 Exportando Pou-Godot.apk =="
godot --headless --path . --export-debug "Android" Pou-Godot.apk
ls -lh Pou-Godot.apk
echo "APK_OK: descarga Pou-Godot.apk desde el explorador de archivos (clic derecho > Descargar)"
echo "y detén el codespace para no gastar cuota."
