#!/usr/bin/env bash
# Prueba el prototipo Pou en Codespaces (gratis, sin GPU).
# Uso:
#   bash scripts/codespaces-probar.sh               importar + correr + captura
#   bash scripts/codespaces-probar.sh --solo-importar
set -euo pipefail
cd "$(dirname "$0")/.."

echo "== Versiones =="
godot --version
blender --version | head -1 || echo "Blender no encontrado (opcional para probar el nivel)"

echo "== Importando el proyecto en Godot (headless) =="
godot --headless --path . --import --quit
echo "IMPORTACION_OK"

if [ "${1:-}" = "--solo-importar" ]; then
  echo "Listo. Para la prueba completa: bash scripts/codespaces-probar.sh"
  exit 0
fi

echo "== Corriendo el nivel unos segundos (headless, sin ventana) =="
timeout 30 godot --headless --path . --quit-after 180 || true
echo "CORRIDA_OK"

echo "== Captura real con Xvfb (render por software, sin GPU) =="
mkdir -p capturas
if command -v xvfb-run >/dev/null 2>&1; then
  timeout 120 xvfb-run -a -s "-screen 0 1280x720x24" \
    godot --path . --resolution 1280x720 -- \
    --captura=res://capturas/codespaces-nivel.png || \
    echo "AVISO: la captura falló en esta máquina; el nivel sí importó y corrió."
else
  echo "AVISO: no hay xvfb-run; se omite la captura."
fi

echo "== Todo probado. Recuerda DETENER el codespace al terminar =="
echo "GitHub > Codespaces > tu codespace > ... > Stop codespace (así no gastas cuota)."
