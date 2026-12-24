# Frutinovela: producción de video sin errores

Aprendizajes de la preproducción Sin Semillas Cap. 1 (Antigravity):
- Antigravity no renderiza video: sirve para preproducción (guion, keyframes, prompts), no para MP4 final.
- Método keyframe limpio: una imagen 9:16 por escena, sin globos ni texto, como fotograma inicial del clip.
- Un clip por bloque de 10 s (1A-6B); 13 bloques con recorte a 120.0 s exactos vía ffmpeg.
- Diálogo entre comillas en el prompt; sin subtítulos generados por el motor (se agregan en postproducción).
- Bloqueo de boca cerrada en oyentes: solo habla el personaje indicado.
- Correcciones de identidad explícitas en negativo: Duraznata pelo castaño oscuro y flor rosa, nunca pelo rojo, flor blanca ni aretes de fresa (eso es Fresica).
- Vestuario fijo por escena verificado contra storyboard antes de generar.
- Cierre sin diálogo con espacio limpio abajo para título en postproducción.
- Elenco oficial Sin Semillas nombres fusionados: Duraznata, Fresica, Perilda, Mangobeiro, Limayron, Pititi, Cocodona, Higorón, Platanessa, Pitahorena.

## Sistema general para todo tipo de videos
Aplica a Frutinovela, Babynovelas, Bellakath, K-pop, novela, barrio, terror, escuela, música, objetos y dato curioso:
1. Preproducción antes de generar: elenco oficial confirmado, storyboard por escenas, guion con tiempos por escena y duración total objetivo.
2. Keyframe limpio 9:16 por escena (sin globos/texto) como fotograma inicial; verificar identidad, vestuario y personajes exactos antes de animar.
3. Clips cortos por bloque (8-10 s) con continuación desde el fotograma anterior; nunca pedir el video completo de una vez.
4. Prompt por clip: personajes exactos, cero extras/duplicados, diálogo entre comillas, boca cerrada en oyentes, negativos de identidad (qué NO debe tener cada personaje).
5. Subtítulos SRT en postproducción con tiempos por línea y nombre de quien habla; nunca subtítulos generados por el motor de video.
6. Ensamblado con ffmpeg: recortar bloques sobrantes, clavar duración exacta, validar resolución 1080x1920, audio y duración final.
7. Auditoría de errores corregidos por proyecto: registrar qué salió mal (personaje equivocado, habló otro, ropa cambiada) y la corrección aplicada, para no repetirlo.
8. Cuotas: registrar qué motor se agotó y cuándo se renueva; dejar prompts listos para regenerar sin rehacer el proyecto.
9. Cierre con espacio limpio para título/Continuará en postproducción.
10. project.json por video: elenco, escenas, clips, tiempos, estado de cada clip (pendiente/generado/verificado).
