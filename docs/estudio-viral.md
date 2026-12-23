# Estudio Viral · investigación y diseño

Fecha: 22 de diciembre de 2026. Objetivo: convertir FrutiToons Auto de panel +
biblioteca en un creador de videos virales real, gratis en el teléfono, sin
copiar código ni diseños propietarios de ninguna app.

## Qué hace cada app investigada y qué se adaptó

| App | Su función estrella | Adaptado a FrutiToons |
|---|---|---|
| CapCut | Línea de tiempo, plantillas de tendencia, subtítulos automáticos con estilo, texto a voz, quitar fondo, efectos y música | Plantillas virales por estructura, estilos de subtítulo, asistente por pasos en móvil |
| OpusClip | De un video largo saca clips, puntuación de viralidad 0-99, reencuadre 9:16, subtítulos animados, programador | Puntuación de gancho como guía de orden (no promesa), paquete de publicación |
| Descript | Editar el video editando el texto, quitar muletillas y silencios, Studio Sound, contacto visual | Escenas editables como texto (visual/audio/cámara), aviso de ritmo de lectura |
| Captions | AI Edit con estilos, subtítulos palabra por palabra, quitar pausas, B-roll, doblaje | Subtítulo con palabra activa, zoom suave por escena, estilos de caption |
| VEED | Subtítulos y traducción, Magic Cut, Clean Audio, kit de marca, plantillas | Estilos reutilizables, revisión previa a exportar |
| inVideo | Idea/guion → escenas, voz, música, subtítulos; edición conversacional | Idea → gancho → escenas → subtítulos → publicación en 4 pasos |
| TikTok Creative Center | Tendencias, ganchos en los primeros segundos, zona segura de la interfaz | Gancho en 3 s, vista previa con zonas seguras TikTok/Reels/Shorts |

Reglas de retención aplicadas: proposición en los primeros 3 segundos, texto
legible en móvil dentro de la zona segura, cambio visual por escena, cierre
con pregunta/guardado/parte 2 o bucle que conecta con el inicio, y variantes
de gancho para probar (la puntuación ordena, no garantiza vistas).

## Qué se extrajo de kaloclip-skill (auditoría)

Repo `kalowave-hz/kaloclip-skill` (MIT): es una skill + CLI sin dependencias
que envuelve la API de pago de Kaloclip/KaloData. No es un editor: gasta
créditos por guion, video, análisis y clonación de voz, y publica en TikTok
Shop con producto. No se copió su código ni se usa su API (costaría créditos
y exige clave). Sí se adaptaron sus patrones de flujo, que son lo valioso:

1. **Vista previa antes de gastar**: todo comando de pago primero imprime el
   costo exacto (dry-run) y solo ejecuta con confirmación. Aquí: el manifiesto
   del proyecto declara `cost_preview` y cualquier proveedor de pago futuro
   exige confirmación con el costo a la vista.
2. **Idempotencia**: cada envío lleva clave; si el resultado no se confirma,
   se reintenta con la misma clave y nunca se reenvía a ciegas (evita doble
   cobro). Queda escrito en el manifiesto y en la skill del proyecto.
3. **Trabajos asíncronos**: enviar, guardar el id y consultar estado; jamás
   reenviar un trabajo en cola. Ya existía en 3D Studio; se mantiene.
4. **Guion estructurado**: por escena, lo que se ve, lo que se escucha y la
   acción/cámara con tiempos. Es el editor de escenas del Estudio Viral.
5. **Análisis por tomas y remake de referencia**: descomponer un video que
   funciona (gancho, orden de escenas, cámara, por qué funciona) y rehacerlo
   con tu tema. Las plantillas codifican esas estructuras; el análisis
   automático de un enlace queda como fase siguiente (necesita transcripción).
6. **Personaje y voz ligados**: identidad estable entre videos. Ya existía en
   el productor (perfiles de personaje); se conserva.
7. **Biblioteca de activos reutilizable** y **prechequeo antes de publicar**
   (cuenta, medio, título, descripción, hora, aviso de IA): es la revisión
   previa y el paquete de publicación del paso 4.
8. **Errores accionables**: cada fallo dice qué cambiar. Los avisos de ritmo
   y de gancho siguen ese patrón.

## Lo implementado en esta ronda (0.6.0)

- Android, pestaña **Crear → Estudio Viral**, asistente de 4 pasos en móvil:
  1. Idea, 8 plantillas virales y generador de ganchos con puntuación y
     correcciones concretas.
  2. Guion por escenas editable (visual/audio/cámara/duración), reordenar,
     añadir, borrar y aviso de ritmo de lectura por escena.
  3. Cinco estilos de subtítulo, vista previa 9:16 con zonas seguras de
     TikTok/Reels/Shorts y revisión previa a exportar.
  4. Render local MP4 por escenas (gancho, subtítulo con palabra activa,
     cierre), compartir, exportar proyecto JSON y paquete de publicación
     (título, portada, descripción, hashtags, comentarios, hora y aviso IA).
  Borrador guardado en el teléfono. Cuentas se movió dentro de Ajustes.
- Productor Python `producer/viral.py`: ganchos, escenas, subtítulos ASS con
  karaoke por palabra en zona segura, paquete de publicación y prechequeo.
  El episodio diario ahora quema subtítulos ASS karaoke y su `episode.json`
  incluye gancho, puntuación, paquete y prechequeo.
- Producción diaria: el episodio, la miniatura, los metadatos y el historial
  de temas se guardan **antes** de subir a Supabase. Si Supabase falla (por
  ejemplo, proyecto pausado), el episodio ya no se pierde: queda como
  artifact 7-30 días y el tema no se repite.

## Límites honestos y fases siguientes

- El render local es 480×854 sin voz; el productor de escritorio/Actions sí
  genera 1080×1920 con voz, música y karaoke. La voz en el teléfono
  (TextToSpeech de Android + mezcla AAC) es la fase siguiente.
- No hay transcripción automática de un video subido (CapCut/Descript) ni
  análisis de un enlace (Kaloclip/OpusClip): requiere Whisper en el worker.
  El esquema de escenas ya está listo para recibir esa transcripción.
- No se publica automáticamente: TikTok/YouTube/Meta exigen OAuth y revisión
  de la app. El paquete de publicación deja todo listo para compartir.
- Proveedores de pago (Kaloclip, Kling, Veo…) solo como adaptador opcional
  con vista previa de costo, confirmación e idempotencia; nunca por defecto.
- Siguientes pasos sugeridos: voz TTS local y mezcla, importar un MP4 y
  cortarlo en escenas con subtítulos, variantes A/B de gancho con métricas
  de retención, y análisis de referencia en el worker.

## Formatos añadidos el 2026-12-22 (versión 0.7.0)

A petición de Edgar, tras analizar sus referencias, el Estudio Viral y
`producer/viral.py` ganaron cinco plantillas de otros contenidos virales:

- **Dato curioso y truco casero** (`dato-ciencia`): ciencia y DIY tipo
  "las cáscaras de huevo son casi lo mismo que la tiza" — dato imposible,
  explicación en una frase, truco paso a paso y pregunta final.
  Ref: https://youtube.com/shorts/Xcj7fQEiR_Q
- **Historia stickman** (`historia-stickman`): personaje de palitos con
  problema claro, todo sale mal, giro y final que pide parte 2, estilo
  Ricks Clips. Ref: https://youtu.be/_bu-cqTTJq4
- **Cuento animado** (`cuento-animado`): había una vez con giro moderno,
  obstáculo, lección y final sorpresa.
- **Planta u objeto que habla** (`objeto-que-habla`): estilo Zas! Animado,
  la planta o el objeto regaña al espectador, explica el error y da el truco
  correcto de hogar, jardinería o cocina.
  Ref: https://www.tiktok.com/@zasanimado
- **Novela romántica desde el celular** (`novela-romantica`): propuesta o
  confesión, rival o secreto, prueba de amor y respuesta en la parte 2.
  Ref: https://youtu.be/QBb3ED5xoX8

Las 13 plantillas comparten el mismo flujo: gancho en 3 segundos, guion por
escenas editable, subtítulos por palabra, render local y paquete de
publicación, gratis y sin créditos.

## Crear desde una idea (versión 0.8.0)

La pantalla principal ganó el apartado **«Crear desde una idea»**: Edgar
escribe un tema o idea, toca «Crear mi video» y la app elige el formato por
palabras clave (`suggestTemplateForIdea` en Android, `suggest_template` en
`producer/viral.py`), genera el mejor gancho, arma el guion por escenas y
abre el Estudio Viral ya en el paso del guion, listo para revisar y
exportar. Incluye ejemplos tocables para empezar sin pensar.

## Reconstrucción Liz Videos (versión 0.9.0)

La app se reconstruyó con la identidad de la propuesta visual aprobada por
Edgar: tema oscuro con rosa y dorado, marca «Liz Videos», botón grande
«Crear video viral», formatos virales en tarjetas deslizables, elenco de 14
personajes con rol y descripción tocables para crear su capítulo, bloque
«Episodio de hoy» e «Idea viral del día» que rota según la fecha.
Navegación: Inicio, Crear, Elenco, Videos y Ajustes. El Estudio Viral, el
apartado «Crear desde una idea», las escenas 3D (ahora dentro de Crear), la
biblioteca y las cuentas se conservan completos.

## Elenco ampliado y vestimenta intercambiable (versión 1.0.0)

El elenco crece de 14 a 30 personajes agrupados por tipo de contenido:
Frutinovela (14 frutas), Planta u objeto que habla (Orquídea, Cactus, Arroz,
Sartén, Refrigerador), Cuento animado (Lobo, Conejo, Tortuga, Zorro),
Historia stickman (Palito, Palita), Dato curioso (Profe Dato, Huevo) y
Novela romántica (Valentina, Mauricio, Rival), con filtro por categoría.

Cada personaje tiene vestimenta intercambiable dentro de la app: Gala,
Casual actual, Fiesta, Playa, Oficina, Deporte, Chef, Detective, Boda,
Invierno, Científico y Héroe. La elección se guarda en el teléfono, se ve en
Inicio y en Elenco, y viaja en la idea al crear el video. El bloque
«Vestimenta según el video» sugiere el atuendo según el tema escrito y puede
aplicarlo a todo el elenco de un toque; la misma regla vive en
`producer/viral.py` como `sugerir_vestimenta()` y `crear_desde_idea` incluye
`vestimenta_sugerida`.

## Elenco total y modo bloque (versión 1.1.0)

El elenco crece a 81 personajes: más frutas de frutinovela (Sandía, Plátano,
Coco, Cereza, Kiwi, Durazno, Pera, Granada, Melón, Papaya, Guayaba, Chile),
categoría **Barrio peligroso** (Plátano Chaka, Limón Sicario, Coco Patrón,
Chile Bravo, Cebolla del Barrio, Ajo Malandro, Sandía Narca, Piña de la
Plaza, Mango Pollero, Uva de la Banda), categoría **Infantil** (Osito,
Gatito, Perrito, Pollito, Unicornio, Dino Bebé, Robotito, Hadita, Cerdito,
Pingüino), categoría **Modo bloque** estilo avatar cuadrado tipo Roblox
(Noob, Pro, Reina, Constructor, Hacker, Zombie, Policía y Millonaria Bloque,
personajes genéricos propios, sin activos de la marca) y ampliación de
planta/objeto, cuento, stickman, dato curioso y novela romántica.

Vestimentas nuevas: Barrio, Patrón, Infantil, Bloque, Princesa, Pirata,
Vaquero, Astronauta, Doctor, Policía y Músico (23 en total), con la misma
sugerencia automática por tema en app y productor.

## Modo manual e IA local de guion (versión 1.2.0)

Decisión de Edgar: la aplicación ya no crea videos automáticamente; cada
video se genera solo cuando él lo indica y confirma «Crear este video
ahora» con el resumen de tema, formato, escenas y duración. La producción
diaria programada de GitHub debe pasar a ejecución manual
(`workflow_dispatch` sin `schedule`); ese archivo lo sube Edgar porque la
GitHub App no tiene permiso de workflows.

Sobre la IA: sí conviene para guion, escenarios, ganchos, vestimenta y
paquete de publicación, y no hace falta pagarla. La app y el productor
incluyen IA local gratuita y determinista (`mejorarGuionLocal` /
`mejorar_guion`) que propone escenario, emoción y cámara por escena; el
adaptador opcional de Ollama permite un modelo de lenguaje local real en su
red. La IA de video de pago queda solo para capítulos hero que Edgar pida
expresamente, con costo previo y confirmación.

## Elenco ampliado, Señorita Ladra y formatos nuevos (versión 1.3.0)

El elenco crece a 131 personajes. Se amplían Planta u objeto que habla
(Menta, Girasol, Lavadora, Cafetera, Espejo, Celular, Zapatilla, Taco,
Pizza, Hamburguesa), Cuento animado (Caperucita, Bruja, Príncipe, Sirena,
Pirata Capitán, Hada Madrina), Historia stickman (Palito Bebé, Abuelo,
Palita Chef, Palito Policía y Superhéroe), Dato curioso (Cerebro, Sol,
Luna, Agua, Fuego, Reloj) y Novela romántica (Galán Rico, Secretaria,
Mejor Amiga, Vecino Guapo, Novia Fugitiva).

Categorías nuevas: **Señorita Ladra** (la poodle diva que ladra verdades,
Don Gruñón, Gata Influencer, Perro Callejero, Loro Chismoso, Hámster Gym),
**Terror y misterio**, **Escuela y oficina** y **Música y escenario**.

Formatos virales nuevos (19 en total): Señorita Ladra, Mascota que habla,
Terror de las 3 a. m., Reto viral, Chisme de barrio y Glow up, con
sugerencia automática por idea en app y productor, e ideas del día nuevas.

## Catálogo v2.0.0 multi-estilo

Estructura de activos: `assets/personajes/v2/{categoria}/{estilo}/{personaje}.png`
con fondo magenta `#E91E63`, cuerpo completo 9:16. Categorías narrativas
(Novela romántica, Barrio peligroso, Terror y misterio, Escuela y oficina,
Música y escenario) en 5 estilos: reales, animado-3d, roblox, stickman y
frutinovela. Excepciones: Frutinovela solo frutas hiperrealistas; Señorita
Ladra solo animales reales; objetos/plantas/datos animación casi real del
objeto en sí. Registro en `data/catalogo_v2.json`.

Primer lote completado: Novela romántica, 10 personajes × 5 estilos = 50
activos. Los PNG binarios no suben por la GitHub App: van en ZIP por
navegador de Edgar, como los assets 3D anteriores.

## Actualización estética femenina v2.1

Primer lote regenerado con la directriz de Director de Arte: mujeres
adultas con silueta reloj de arena marcada, vestuario entallado glamoroso,
tacones y maquillaje, moda comercial sin desnudez; infantil intacto.
Lote: 14 frutinovelas, barrio/escuela/música/terror femeninas, stickwomen,
Roblox femeninas, cuento femenino, Señorita Ladra y Gata Influencer reales
con alta costura, y novela romántica real. Activos en
`assets/personajes/v2/femeninas-v21/` vía ZIP por navegador.

Segundo lote v2 completado: Barrio peligroso, 10 personajes × 5 estilos =
50 activos en `assets/personajes/v2/barrio-peligroso/`, registrados en
`data/catalogo_v2.json`, ZIP por navegador.

Tercer lote v2 completado: Terror y misterio, Escuela y oficina y Música
y escenario, 12 personajes × 5 estilos = 60 activos, registrados en
`data/catalogo_v2.json`, ZIP por navegador. Con esto las cinco categorías
narrativas quedan completas en 5 estilos.
