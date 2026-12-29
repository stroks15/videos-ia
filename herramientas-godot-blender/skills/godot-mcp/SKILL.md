---
name: godot-mcp
description: MCP gratuitos y locales para Godot 4 (Coding-Solo/godot-mcp y hi-godot/godot-ai): configuración local acotada, sin claves ni pagos, para que un agente cree escenas, edite scripts y pruebe el juego en el editor. Usar al conectar un MCP a un proyecto Godot como Pou Godot.
---

> **Nota local (Edgar):** gratis siempre; MCP solo local (loopback/stdio), nunca expuesto a red pública; sin claves guardadas; contenido visible en español. Fuente en `FUENTE.md`.

# MCP para Godot 4 (gratuito, local)

## Opción A — Coding-Solo/godot-mcp (★7,408, MIT, simple)
Servidor MCP por stdio vía npx; lanza Godot headless/editor según la herramienta.
```json
{ "mcpServers": { "godot": { "command": "npx", "args": ["@coding-solo/godot-mcp"],
  "env": { "GODOT_PATH": "/ruta/a/godot" } } } }
```
Sin cuenta ni clave. Último push abr-2026: estable pero menos activo.

## Opción B — hi-godot/godot-ai (★4,409, MIT, activo dic-2026)
Plugin de editor + servidor local; WebSocket loopback y HTTP localhost con token bearer propio del plugin. Requiere Godot 4.7+ en v4 (el prototipo Pou usa 4.3: usar Coding-Solo o actualizar Godot antes).
- Desactivar telemetría: `GODOT_AI_DISABLE_TELEMETRY=true` en el entorno del servidor.
- No abrir puertos a la red; no compartir el token; no guardar claves en el repo.

## Reglas de uso en Pou Godot
1. Trabajar sobre copia/rama, nunca sobre la única versión buena; guardar antes de que el MCP edite escenas.
2. Verificar con captura real y pruebas headless después de cada cambio del MCP.
3. Si una herramienta pide pago/clave (versiones Pro de otros MCP), omitirla: la regla es gratis.
