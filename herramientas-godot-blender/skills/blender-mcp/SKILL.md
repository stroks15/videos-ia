---
name: blender-mcp
description: MCP gratuito y local para Blender (ahujasid/mcp-for-blender, GPL-3.0): configuración local acotada sin claves, telemetría apagada, para modelar/escenas por prompt y verificar con vistas. Usar al conectar un MCP a Blender para assets de Pou Godot.
---

> **Nota local (Edgar):** gratis siempre; MCP solo local; sin claves guardadas; generadores con clave/pago (Tripo/Meshy/Premium) omitidos. Contenido visible en español. Fuente en `FUENTE.md`.

# MCP para Blender (gratuito, local)

Requisitos: Blender 3.0+, Python 3.10+, uv. Add-on dentro de Blender (socket local) + servidor MCP por stdio:
```json
{ "mcpServers": { "blender": { "command": "uvx", "args": ["mcp-for-blender"] } } }
```
Instalación del add-on: `uvx mcp-for-blender install-addon` y activarlo en Blender.

## Seguridad y costo
- `execute_blender_code` corre Python arbitrario en tu Blender: guardar el .blend y trabajar en copia antes.
- Telemetría: apagarla por completo con la variable de entorno que indica el README (`disable_telemetry` / opt-out) antes del primer uso; no aceptar el opt-in de prompts/capturas.
- Gratis: modelado por código bpy, info de escena, vistas de verificación, importar assets CC0 (Poly Haven/Poly Pizza revisando licencia por modelo).
- Omitido por pago/clave: Premium (créditos), Tripo/Meshy y cualquier generador que pida API key.
- Nunca exponer el socket del add-on fuera de localhost.
