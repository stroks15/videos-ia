# Lizh4ck Videos — perfil de despliegue híbrido para usuario móvil

## Decisión según el equipo disponible

El teléfono Android disponible (4 GB de RAM y disponibilidad intermitente) será únicamente el **panel de control**: crear trabajos, consultar progreso, recibir notificaciones, descargar y compartir videos. No se instalará Redis, Chromium, Remotion ni FFmpeg como servicio permanente en el teléfono.

El worker será remoto. La opción gratuita inicial recomendada es una VM OCI Ampere A1 **Always Free**, si la cuenta y la región tienen capacidad disponible. La cuota Always Free documentada actualmente equivale a un máximo conjunto de 2 OCPU y 12 GB de RAM (1.500 OCPU-horas y 9.000 GB-horas al mes). No asumir 4 OCPU/24 GB. La disponibilidad de capacidad no está garantizada y Oracle puede mostrar “out of host capacity”.

## Topología inicial

- **APK Android**: cliente ligero; no guarda credenciales de infraestructura ni procesa render remoto.
- **API Node**: valida el manifiesto, autentica al usuario, aplica cuotas y crea/consulta trabajos.
- **Redis + BullMQ**: cola persistente local a la VM; Redis escucha solo en loopback/red privada.
- **Worker Node**: consumidor separado de la API, concurrencia 1.
- **Motores**: empezar por un render de humo determinista; después integrar plantillas Three.js y Stickman/Remotion. FFmpeg finaliza el MP4.
- **Supabase**: PostgreSQL para estado/metadatos y Storage para MP4, miniaturas, SRT/VTT y audio. No abrir el acceso público al bucket por defecto.
- **HTTPS**: reverse proxy Caddy delante de la API; exponer únicamente 80/443. No exponer Redis, SSH, Chromium ni puertos de depuración a Internet.

Para mantener Redis privado sin un servicio adicional, la primera prueba puede alojar API, Redis y worker en la misma VM. Si el API debe permanecer en Vercel, no apuntar Vercel a 127.0.0.1 de la VM: se necesitará un Redis gestionado compatible con BullMQ o una red privada/túnel seguro. No abrir Redis públicamente como atajo.

## Perfil de recursos recomendado

- Forma: VM.Standard.A1.Flex, 2 OCPU y hasta 12 GB RAM totales, siempre que la consola marque el recurso como **Always Free eligible**.
- Sistema: Ubuntu ARM64 LTS (imagen elegible en la consola).
- Disco: volumen de arranque elegible y espacio temporal suficiente; verificar el almacenamiento disponible antes de descargar dependencias y renderizar.
- Worker: MOTION3D_WORKER_CONCURRENCY=1.
- Primeros renders: 720p, 24–30 FPS, 8–16 segundos, una sola composición por vez.
- Reservar memoria para SO, API, Redis y caché de Chromium; limitar el proceso de render y limpiar temporales al terminar.
- No prometer tiempos rápidos: 2 OCPU ARM son modestos para Chromium/Three.js/FFmpeg. Medir cada plantilla y reducir resolución/duración si hay OOM o timeout.

**Compatibilidad obligatoria antes de producción:** confirmar que Node, FFmpeg, Playwright/Chromium y dependencias nativas de cada motor tengan builds ARM64 compatibles. El motor Stickman/Remotion y los paquetes 3D deben pasar un render de humo en esa VM. Si una dependencia esencial solo funciona en x86_64, no forzar la instalación ni migrar el teléfono a worker; se debe evaluar otro host x86_64 o mantener ese motor desactivado.

## Instalación gratuita — secuencia manual

1. Crear/iniciar una cuenta OCI desde el sitio oficial y elegir cuidadosamente la región principal. La región principal limita dónde se pueden crear recursos Always Free.
2. En Compute, crear una instancia A1 Flex y verificar la etiqueta **Always Free eligible** antes de confirmar. Asignar como máximo 2 OCPU y 12 GB en total. No activar Pay As You Go ni crear recursos de pago para resolver falta de capacidad.
3. Si aparece el error “out of host capacity”, probar otro dominio de disponibilidad si la región ofrece más de uno o esperar; no cambiar a una forma de pago.
4. Configurar una VCN/subred y reglas de seguridad: SSH restringido a la IP administrativa cuando sea posible; HTTP/HTTPS públicos; Redis y puertos internos cerrados.
5. Instalar Docker Engine y Compose en Ubuntu ARM64; ejecutar Redis con AOF, contraseña larga, volumen persistente y bind privado/loopback.
6. Desplegar API y worker como servicios separados. La API publica HTTPS; el worker consume BullMQ por red privada. Ejecutar ambos como usuarios no privilegiados y con reinicio automático.
7. Configurar secretos directamente en el servidor (no en Git, APK, imágenes Docker ni logs): SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, REDIS_URL, MOTION3D_API_TOKEN, bucket y parámetros del worker.
8. Configurar DNS/TLS para la API. Si no se dispone de dominio, usar un túnel saliente gestionado solo después de revisar sus límites; no exponer Redis.
9. Ejecutar primero un trabajo sintético sin IA, validar cola, reintentos, subida privada a Supabase Storage, ffprobe y descarga en Android.
10. Activar un motor a la vez y observar RAM/CPU. Mantener copia de seguridad de metadatos/configuración y limpieza de archivos temporales.

La creación de la cuenta/VM, aceptar condiciones de proveedor, añadir tarjeta, activar facturación o desplegar servicios requiere intervención explícita del propietario. Esta guía no crea recursos ni activa cargos.

## Reglas de seguridad y costes

- Always Free tiene límites y disponibilidad regional; comprobar siempre la etiqueta en la consola. La documentación indica que los recursos A1 deben crearse en la región principal y que la capacidad puede agotarse temporalmente.
- Oracle puede solicitar tarjeta para verificación de identidad; no equivale a autorización para pasar a un plan de pago. No actualizar la cuenta ni crear recursos no elegibles.
- Revisar el consumo y configurar alertas/presupuestos. No asumir que cualquier IP, almacenamiento, salida de red, balanceador o servicio adicional es gratuito.
- La VM Always Free inactiva puede estar sujeta a reclamación según las reglas de Oracle; generar actividad real de forma legítima y conservar respaldos externos.
- No usar GitHub Actions como consumidor persistente de Redis. Actions sirve para CI, APK y renders de humo. No ejecutar código de PRs no confiables en runners propios.
- No poner claves Supabase service-role, Redis o token de worker dentro de la APK.

## Estado e hitos

1. **Diseño**: definido en este documento.
2. **Provisionamiento**: pendiente de que el propietario cree la cuenta/VM y confirme que la forma aparece como Always Free eligible.
3. **Prueba ARM64**: pendiente; no se declara compatibilidad de Chromium/Remotion/Three.js hasta ejecutar pruebas.
4. **Consumer BullMQ**: pendiente en el repositorio.
5. **Render genérico + Storage + descarga Android**: pendientes.
6. **Producción**: bloqueada hasta superar el recorrido completo Android → API → Redis → worker → Supabase Storage → Android.

## Fuentes oficiales

- Oracle Always Free Resources: https://docs.oracle.com/es-ww/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm
- Oracle Free Tier FAQ: https://www.oracle.com/cloud/free/faq/
