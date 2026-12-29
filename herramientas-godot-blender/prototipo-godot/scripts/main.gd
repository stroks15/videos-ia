extends Node3D
## Prototipo Godot 4: un nivel de «Pou de regreso a casa con Liam».
## Todo procedural: modelos, texturas pintadas por código, luz cálida y sombras.
## Controles: flechas/AD moverse, Espacio/W saltar, Z inflarse; botones táctiles.

const GRAV := 22.0
var plats: Array = [] # Rect2 en plano XY (x,y = esquina inferior izquierda, w,h)
var pou: Node3D
var pou_body: Node3D
var eye_l: MeshInstance3D
var eye_r: MeshInstance3D
var vel := Vector2.ZERO
var pos := Vector2(-9.0, 1.2) # centro de Pou
var radio := Vector2(0.42, 0.5)
var inflado := false
var en_suelo := false
var puntos := 2920
var estrellas := 0
var cam: Camera3D
var gate: Node3D
var gate_abierta := 0.0
var caja_pos := Vector2(2.6, 0.45)
var caja: Node3D
var estrella_nodo: Node3D
var estrella_tomada := false
var ventilador_x := -3.4
var resorte_x := 6.2
var meta_x := 10.6
var ganado := false
var blink_t := 0.0
var head_squash := 0.0
var run_t := 0.0
var touch_dir := 0.0
var hud_puntos: Label
var hud_msg: Label
var tiempo := 0.0
var captura := ""
var captura_frames := 0
var rng := RandomNumberGenerator.new()

func _ready() -> void:
	rng.seed = 12345
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--captura="):
			captura = a.trim_prefix("--captura=")
	_luz_y_cielo()
	_fondo()
	_modelos_cc0()
	_nivel()
	_crear_pou()
	_hud()
	if captura != "":
		# Pose para captura: Pou inflado bajo la plataforma flotante.
		pos = Vector2(-0.6, 1.55)
		inflado = true
		if "--pose=casa" in OS.get_cmdline_user_args():
			pos = Vector2(9.7, 0.95)
			inflado = false

func _tex(base: Color, mota: Color, n: int, rayas := false) -> ImageTexture:
	var img := Image.create(256, 256, false, Image.FORMAT_RGB8)
	img.fill(base)
	for i in n:
		var x := rng.randi_range(0, 252)
		var y := rng.randi_range(0, 252)
		var s := rng.randi_range(2, 7)
		for dy in s:
			for dx in s:
				img.set_pixel(mini(x + dx, 255), mini(y + dy, 255), mota.lerp(base, rng.randf() * 0.6))
	if rayas:
		for y in range(0, 256, 42):
			for x in 256:
				for dy in 4:
					img.set_pixel(x, mini(y + dy, 255), mota.darkened(0.25))
	return ImageTexture.create_from_image(img)

func _mat(c: Color, tex: Texture2D = null, rough := 0.85) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	if tex:
		m.albedo_texture = tex
		m.uv1_scale = Vector3(2, 2, 2)
	m.roughness = rough
	return m

func _box(parent: Node, p: Vector3, s: Vector3, mat: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var bm := BoxMesh.new()
	bm.size = s
	bm.material = mat
	mi.mesh = bm
	mi.position = p
	parent.add_child(mi)
	return mi

func _sph(parent: Node, p: Vector3, r: float, mat: Material, esc := Vector3.ONE) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var sm := SphereMesh.new()
	sm.radius = r
	sm.height = r * 2.0
	sm.radial_segments = 24
	sm.rings = 16
	sm.material = mat
	mi.mesh = sm
	mi.position = p
	mi.scale = esc
	parent.add_child(mi)
	return mi

func _cyl(parent: Node, p: Vector3, r: float, h: float, mat: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = r
	cm.bottom_radius = r
	cm.height = h
	cm.radial_segments = 20
	cm.material = mat
	mi.mesh = cm
	mi.position = p
	parent.add_child(mi)
	return mi

func _cono(parent: Node, p: Vector3, r: float, h: float, mat: Material) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var cm := CylinderMesh.new()
	cm.top_radius = 0.02
	cm.bottom_radius = r
	cm.height = h
	cm.radial_segments = 20
	cm.material = mat
	mi.mesh = cm
	mi.position = p
	parent.add_child(mi)
	return mi

func _luz_y_cielo() -> void:
	var we := WorldEnvironment.new()
	var env := Environment.new()
	env.background_mode = Environment.BG_COLOR
	env.background_color = Color(0.32, 0.74, 0.98)
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color = Color(0.75, 0.85, 1.0)
	env.ambient_light_energy = 0.42
	env.tonemap_mode = Environment.TONE_MAPPER_ACES
	env.fog_enabled = true
	env.fog_light_color = Color(0.65, 0.85, 0.98)
	env.fog_density = 0.008
	we.environment = env
	add_child(we)
	var sol := DirectionalLight3D.new()
	sol.rotation_degrees = Vector3(-48, -32, 0)
	sol.light_color = Color(1.0, 0.93, 0.8)
	sol.light_energy = 1.25
	sol.shadow_enabled = true
	sol.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_4_SPLITS
	sol.directional_shadow_max_distance = 60.0
	add_child(sol)
	cam = Camera3D.new()
	cam.fov = 42.0
	cam.position = Vector3(pos.x, 2.6, 9.2)
	add_child(cam)

## Modelos CC0 de Kenney (ver LICENCIAS.md). Se cargan una vez y se reutilizan.
func _modelo(nombre: String, p: Vector3, esc := 1.0, rot_y := 0.0) -> Node3D:
	var escena: PackedScene = load("res://modelos/kenney/%s.glb" % nombre)
	if escena == null:
		return null
	var n: Node3D = escena.instantiate()
	n.position = p
	n.scale = Vector3.ONE * esc
	n.rotation_degrees.y = rot_y
	add_child(n)
	return n

func _modelos_cc0() -> void:
	# Árboles Kenney en dos profundidades (sustituyen parte del fondo procedural)
	for i in 9:
		var x := -19.0 + i * 4.6
		_modelo("tree_pineTallA", Vector3(x, 0, -6.5), 2.6, i * 37.0)
		_modelo("tree_oak", Vector3(x + 2.3, 0, -8.5), 2.2, i * 53.0)
	# Nubes Kenney
	for i in 5:
		_modelo("plat-cloud", Vector3(-15.0 + i * 7.5, 8.8 + (i % 2) * 0.7, -13), 1.15, 0)
	# Decoración del suelo: rocas, hierba, flores, arbustos, hongos y tronco
	_modelo("rock_largeA", Vector3(-11.6, 0, -1.4), 1.6, 20)
	_modelo("rock_smallA", Vector3(-5.6, 0, 1.15), 1.2, 70)
	_modelo("rock_smallA", Vector3(5.2, 0, -1.3), 1.0, 140)
	_modelo("log", Vector3(-7.4, 0.12, -1.5), 1.1, 90)
	_modelo("mushroom_redGroup", Vector3(-10.4, 0, 1.1), 1.0, 0)
	_modelo("plant_bush", Vector3(9.9, 0, -1.5), 1.3, 30)
	_modelo("plant_bush", Vector3(-12.2, 0, -1.2), 1.1, 110)
	for i in 10:
		var x := -12.0 + i * 2.55
		if absf(x - 0.9) < 1.2 or absf(x - 8.6) < 1.0:
			continue # no tapar pinchos ni compuerta
		_modelo("grass_large", Vector3(x, 0, 1.15), 1.7, i * 41.0)
		_modelo(["flower_redA", "flower_yellowA", "flower_purpleA"][i % 3], Vector3(x + 0.7, 0, 1.0), 1.8, i * 29.0)
	# Cerca y bandera junto a la casita; moneda dorada cerca de la estrella
	for i in 3:
		_modelo("fence_simple", Vector3(9.2 + i * 1.05, 0, 1.35), 2.1, 0)
	_modelo("plat-flag", Vector3(8.95, 0, 0.9), 1.9, -15)
	_modelo("plat-coin", Vector3(1.9, 3.35, 0), 1.4, 0)
	_modelo("plat-brick", Vector3(-6.2, 0, -1.45), 0.9, 12)

func _fondo() -> void:
	var verde := _mat(Color(0.1, 0.55, 0.2))
	var verde2 := _mat(Color(0.06, 0.42, 0.16))
	var tronco := _mat(Color(0.45, 0.3, 0.16))
	var blanco := _mat(Color(1, 1, 1), null, 1.0)
	# Montañas lejanas
	for i in 7:
		var x := -22.0 + i * 7.0
		_cono(self, Vector3(x, 2.2, -16), 5.5, 7.0, _mat(Color(0.55, 0.85, 0.55)))
	# Pinos en dos profundidades
	for capa in 2:
		var z := -7.0 - capa * 3.5
		var esc := 1.0 + capa * 0.5
		for i in 8:
			var x := -20.0 + i * 5.4 + capa * 1.3
			_cyl(self, Vector3(x, 0.5 * esc, z), 0.14 * esc, 1.0 * esc, tronco)
			_cono(self, Vector3(x, 2.0 * esc, z), 0.95 * esc, 2.6 * esc, verde if i % 2 == 0 else verde2)
			_cono(self, Vector3(x, 3.1 * esc, z), 0.65 * esc, 1.8 * esc, verde2 if i % 2 == 0 else verde)
	# Nubes volumétricas
	for i in 4:
		var cx := -18.0 + i * 5.2
		var cy := 7.5 + (i % 3) * 0.9
		for j in 4:
			_sph(self, Vector3(cx + j * 0.85 - 1.2, cy + sin(j * 1.7) * 0.18, -12), 0.75, blanco, Vector3(1.5, 0.62, 0.8))

func _plataforma(x: float, y: float, w: float, h: float, tex_tierra: Texture2D, tex_hierba: Texture2D) -> void:
	plats.append(Rect2(x, y, w, h))
	_box(self, Vector3(x + w / 2, y + h / 2, 0), Vector3(w, h, 1.6), _mat(Color(0.62, 0.4, 0.22), tex_tierra))
	_box(self, Vector3(x + w / 2, y + h + 0.09, 0), Vector3(w + 0.12, 0.2, 1.85), _mat(Color(0.35, 0.85, 0.3), tex_hierba))

func _nivel() -> void:
	var tex_tierra := _tex(Color(0.6, 0.38, 0.2), Color(0.78, 0.55, 0.32), 900, true)
	var tex_hierba := _tex(Color(0.32, 0.82, 0.28), Color(0.55, 0.95, 0.4), 1400)
	var tex_piedra := _tex(Color(0.62, 0.66, 0.7), Color(0.45, 0.5, 0.56), 500, true)
	var tex_madera := _tex(Color(0.72, 0.5, 0.28), Color(0.55, 0.36, 0.18), 350, true)
	# Suelo y plataformas (muro a muro)
	_plataforma(-13, -1.2, 26, 1.2, tex_tierra, tex_hierba) # suelo y=0
	_plataforma(-3.2, 2.3, 5.2, 0.55, tex_tierra, tex_hierba) # flotante sobre Pou
	_plataforma(3.4, 3.6, 3.6, 0.55, tex_tierra, tex_hierba)
	_plataforma(-8.6, 3.1, 3.0, 0.55, tex_tierra, tex_hierba)
	# Muros de piedra
	plats.append(Rect2(-13.6, 0, 0.8, 9))
	plats.append(Rect2(12.8, 0, 0.8, 9))
	_box(self, Vector3(-13.2, 4.5, 0), Vector3(0.8, 9, 1.9), _mat(Color(0.66, 0.7, 0.74), tex_piedra))
	_box(self, Vector3(13.2, 4.5, 0), Vector3(0.8, 9, 1.9), _mat(Color(0.66, 0.7, 0.74), tex_piedra))
	# Caja sobre botón azul + compuerta de barras
	caja = Node3D.new()
	add_child(caja)
	_box(caja, Vector3.ZERO, Vector3(0.9, 0.9, 0.9), _mat(Color(0.78, 0.56, 0.32), tex_madera))
	_cyl(self, Vector3(2.6, 0.1, 0), 0.55, 0.2, _mat(Color(0.15, 0.55, 1.0), null, 0.4))
	gate = Node3D.new()
	gate.position = Vector3(8.6, 0, 0)
	add_child(gate)
	for i in 5:
		_cyl(gate, Vector3(-0.44 + i * 0.22, 1.5, 0), 0.055, 3.0, _mat(Color(0.55, 0.62, 0.7), null, 0.35))
	_box(gate, Vector3(0, 3.05, 0), Vector3(1.25, 0.18, 0.3), _mat(Color(0.4, 0.46, 0.55), null, 0.35))
	# Pinchos
	for i in 4:
		_cono(self, Vector3(0.4 + i * 0.34, 0.28, 0), 0.17, 0.56, _mat(Color(0.85, 0.87, 0.9), null, 0.3))
	_box(self, Vector3(0.91, 0.05, 0), Vector3(1.5, 0.1, 0.8), _mat(Color(0.25, 0.25, 0.28)))
	# Ventilador
	var vent := Node3D.new()
	vent.position = Vector3(ventilador_x, 0.45, 0)
	add_child(vent)
	var aro := _cyl(vent, Vector3.ZERO, 0.62, 0.35, _mat(Color(0.15, 0.5, 0.95), null, 0.4))
	aro.rotation_degrees.x = 90
	for i in 3:
		var aspa := _box(vent, Vector3(0, 0, 0.2), Vector3(0.22, 0.95, 0.06), _mat(Color(0.5, 0.8, 1.0)))
		aspa.rotation_degrees.z = i * 120.0
	# Resorte
	for i in 4:
		var anillo := _cyl(self, Vector3(resorte_x, 0.12 + i * 0.16, 0), 0.34, 0.09, _mat(Color(0.95, 0.25, 0.2), null, 0.4))
		anillo.scale.x = 1.0
	_cyl(self, Vector3(resorte_x, 0.78, 0), 0.42, 0.1, _mat(Color(1.0, 0.85, 0.2), null, 0.4))
	# Estrella dorada
	estrella_nodo = Node3D.new()
	estrella_nodo.position = Vector3(-0.6, 4.1, 0)
	add_child(estrella_nodo)
	var oro := _mat(Color(1.0, 0.8, 0.15), null, 0.25)
	oro.emission_enabled = true
	oro.emission = Color(1.0, 0.72, 0.1)
	oro.emission_energy_multiplier = 0.55
	_sph(estrella_nodo, Vector3.ZERO, 0.34, oro, Vector3(1, 1, 0.35))
	for i in 5:
		var ang := i * TAU / 5.0 - PI / 2
		var punta := _cono(estrella_nodo, Vector3(cos(ang) * 0.42, sin(ang) * 0.42, 0), 0.16, 0.42, oro)
		punta.rotation_degrees.z = rad_to_deg(ang) - 90.0
	# Casita crema, tejado rojo, ventanita redonda, puerta azul
	var casa := Node3D.new()
	casa.position = Vector3(meta_x + 0.9, 0, -0.2)
	add_child(casa)
	var tex_estuco := _tex(Color(0.97, 0.92, 0.8), Color(0.9, 0.83, 0.68), 250)
	_box(casa, Vector3(0, 1.5, 0), Vector3(3.2, 3.0, 2.2), _mat(Color(0.98, 0.93, 0.82), tex_estuco))
	var tex_teja := _tex(Color(0.85, 0.32, 0.16), Color(0.68, 0.22, 0.1), 500, true)
	var techo_l := _box(casa, Vector3(-0.95, 3.55, 0), Vector3(2.5, 0.22, 2.7), _mat(Color(0.88, 0.34, 0.17), tex_teja))
	techo_l.rotation_degrees.z = 32
	var techo_r := _box(casa, Vector3(0.95, 3.55, 0), Vector3(2.5, 0.22, 2.7), _mat(Color(0.88, 0.34, 0.17), tex_teja))
	techo_r.rotation_degrees.z = -32
	_box(casa, Vector3(1.05, 4.15, 0), Vector3(0.45, 0.9, 0.45), _mat(Color(0.7, 0.72, 0.75), tex_piedra))
	var puerta := _box(casa, Vector3(-0.35, 1.05, 1.12), Vector3(1.0, 2.1, 0.1), _mat(Color(0.18, 0.55, 0.95), null, 0.5))
	puerta.name = "Puerta"
	_sph(casa, Vector3(0.02, 1.05, 1.22), 0.09, oro)
	var ventana := _cyl(casa, Vector3(-0.35, 2.65, 1.12), 0.42, 0.12, _mat(Color(0.2, 0.6, 1.0), null, 0.3))
	ventana.rotation_degrees.x = 90
	_cyl(casa, Vector3(1.05, 0.35, 1.25), 0.3, 0.5, _mat(Color(0.8, 0.42, 0.22)))
	_sph(casa, Vector3(1.05, 0.85, 1.25), 0.42, _mat(Color(0.3, 0.8, 0.32)))

func _crear_pou() -> void:
	pou = Node3D.new()
	add_child(pou)
	pou_body = Node3D.new()
	pou.add_child(pou_body)
	var piel := _mat(Color(0.88, 0.62, 0.36), null, 0.55)
	var panza := _mat(Color(0.98, 0.85, 0.64), null, 0.6)
	_sph(pou_body, Vector3(0, 0, 0), 0.52, piel, Vector3(0.92, 1.05, 0.88))
	_sph(pou_body, Vector3(0, -0.18, 0.3), 0.34, panza, Vector3(0.85, 0.9, 0.55))
	var blanco := _mat(Color(1, 1, 1), null, 0.25)
	var negro := _mat(Color(0.05, 0.05, 0.08), null, 0.2)
	eye_l = _sph(pou_body, Vector3(-0.19, 0.22, 0.42), 0.17, blanco, Vector3(1, 1.15, 0.55))
	eye_r = _sph(pou_body, Vector3(0.19, 0.22, 0.42), 0.17, blanco, Vector3(1, 1.15, 0.55))
	_sph(pou_body, Vector3(-0.19, 0.2, 0.55), 0.095, negro, Vector3(1, 1.15, 0.5))
	_sph(pou_body, Vector3(0.19, 0.2, 0.55), 0.095, negro, Vector3(1, 1.15, 0.5))
	_sph(pou_body, Vector3(-0.15, 0.27, 0.62), 0.035, blanco)
	_sph(pou_body, Vector3(0.23, 0.27, 0.62), 0.035, blanco)
	# Boca pequeña y mejillas
	_sph(pou_body, Vector3(0, -0.08, 0.47), 0.11, _mat(Color(0.45, 0.16, 0.14), null, 0.4), Vector3(1.15, 0.62, 0.4))
	_sph(pou_body, Vector3(-0.36, -0.02, 0.38), 0.1, _mat(Color(0.98, 0.62, 0.55), null, 0.7), Vector3(1, 0.7, 0.4))
	_sph(pou_body, Vector3(0.36, -0.02, 0.38), 0.1, _mat(Color(0.98, 0.62, 0.55), null, 0.7), Vector3(1, 0.7, 0.4))
	# Manitas y piecitos pequeños, redondos, pegados al cuerpo. SIN orejas.
	_sph(pou_body, Vector3(-0.5, -0.12, 0.08), 0.14, piel, Vector3(0.75, 1, 0.75))
	_sph(pou_body, Vector3(0.5, -0.12, 0.08), 0.14, piel, Vector3(0.75, 1, 0.75))
	_sph(pou_body, Vector3(-0.24, -0.55, 0.12), 0.16, piel, Vector3(1, 0.62, 1.25))
	_sph(pou_body, Vector3(0.24, -0.55, 0.12), 0.16, piel, Vector3(1, 0.62, 1.25))

func _hud() -> void:
	var capa := CanvasLayer.new()
	add_child(capa)
	var titulo := Label.new()
	titulo.text = "POU · REGRESO A CASA con Liam"
	titulo.add_theme_font_size_override("font_size", 26)
	titulo.add_theme_color_override("font_color", Color(1, 0.9, 0.4))
	titulo.position = Vector2(330, 12)
	capa.add_child(titulo)
	hud_puntos = Label.new()
	hud_puntos.add_theme_font_size_override("font_size", 24)
	hud_puntos.position = Vector2(860, 12)
	capa.add_child(hud_puntos)
	hud_msg = Label.new()
	hud_msg.add_theme_font_size_override("font_size", 30)
	hud_msg.add_theme_color_override("font_color", Color(1, 1, 1))
	hud_msg.position = Vector2(560, 56)
	capa.add_child(hud_msg)
	_boton(capa, "◀", Vector2(30, 590), func(v: bool) -> void: touch_dir = -1.0 if v else 0.0)
	_boton(capa, "▶", Vector2(170, 590), func(v: bool) -> void: touch_dir = 1.0 if v else 0.0)
	_boton(capa, "SALTAR", Vector2(920, 590), func(v: bool) -> void:
		if v and en_suelo and not inflado:
			vel.y = 10.5)
	_boton(capa, "INFLARSE", Vector2(1080, 590), func(v: bool) -> void:
		if v:
			inflado = not inflado)

func _boton(capa: CanvasLayer, texto: String, p: Vector2, accion: Callable) -> void:
	var b := Button.new()
	b.text = texto
	b.position = p
	b.size = Vector2(150, 100) if texto.length() > 1 else Vector2(120, 100)
	b.add_theme_font_size_override("font_size", 26)
	b.modulate = Color(1, 1, 1, 0.88)
	b.button_down.connect(func() -> void: accion.call(true))
	b.button_up.connect(func() -> void: accion.call(false))
	capa.add_child(b)

func _physics_process(delta: float) -> void:
	tiempo += delta
	if ganado:
		pou_body.position.y = abs(sin(tiempo * 6.0)) * 0.35
		pou_body.rotation.z = sin(tiempo * 6.0) * 0.18
		return
	var dir := touch_dir
	if Input.is_key_pressed(KEY_LEFT) or Input.is_key_pressed(KEY_A):
		dir -= 1.0
	if Input.is_key_pressed(KEY_RIGHT) or Input.is_key_pressed(KEY_D):
		dir += 1.0
	dir = clampf(dir, -1.0, 1.0)
	if Input.is_key_pressed(KEY_Z):
		if not get_meta("z_prev", false):
			inflado = not inflado
		set_meta("z_prev", true)
	else:
		set_meta("z_prev", false)
	if (Input.is_key_pressed(KEY_SPACE) or Input.is_key_pressed(KEY_W) or Input.is_key_pressed(KEY_UP)) and en_suelo and not inflado:
		vel.y = 10.5
		en_suelo = false
	var vel_max := 5.2 if not inflado else 3.6
	vel.x = move_toward(vel.x, dir * vel_max, 40.0 * delta)
	if inflado:
		vel.y = move_toward(vel.y, 3.4, 14.0 * delta) # flota subiendo
	else:
		vel.y -= GRAV * delta
	# Ventilador eleva
	if absf(pos.x - ventilador_x) < 0.75 and pos.y < 4.6:
		vel.y = maxf(vel.y, 6.5)
	# Resorte
	if absf(pos.x - resorte_x) < 0.55 and pos.y < 1.3 and vel.y <= 0.5:
		vel.y = 13.0
		inflado = false
	pos += vel * delta
	en_suelo = false
	# Colisiones AABB: bases sólidas por todos lados (no atraviesa desde abajo)
	for r: Rect2 in plats:
		var caja_pou := Rect2(pos - radio, radio * 2.0)
		if caja_pou.intersects(r):
			var izq := (pos.x + radio.x) - r.position.x
			var der := (r.position.x + r.size.x) - (pos.x - radio.x)
			var aba := (pos.y + radio.y) - r.position.y
			var arr := (r.position.y + r.size.y) - (pos.y - radio.y)
			var m := minf(minf(izq, der), minf(aba, arr))
			if m == arr and vel.y <= 0.5:
				pos.y = r.position.y + r.size.y + radio.y
				vel.y = 0.0
				en_suelo = true
			elif m == aba and vel.y > 0.0:
				pos.y = r.position.y - radio.y
				vel.y = 0.0
				head_squash = 1.0 # cabeza aplastada de arriba
			elif m == izq:
				pos.x = r.position.x - radio.x
				vel.x = minf(vel.x, 0.0)
			else:
				pos.x = r.position.x + r.size.x + radio.x
				vel.x = maxf(vel.x, 0.0)
	# Compuerta cerrada bloquea; caja sobre botón la abre
	var sobre_boton := absf(caja_pos.x - 2.6) < 0.8
	gate_abierta = move_toward(gate_abierta, 1.0 if sobre_boton else 0.0, delta * 1.6)
	gate.position.y = gate_abierta * 3.1
	if gate_abierta < 0.75 and absf(pos.x - 8.6) < 0.75 and pos.y < 3.0:
		pos.x = 8.6 - 0.75 if vel.x > 0 else 8.6 + 0.75
	# Pinchos: reaparece al inicio
	if pos.x > 0.2 and pos.x < 1.65 and pos.y < 1.05:
		pos = Vector2(-9.0, 1.2)
		vel = Vector2.ZERO
		inflado = false
		puntos = maxi(puntos - 100, 0)
		hud_msg.text = "¡Auch! Otra vez"
	# Estrella
	if not estrella_tomada and pos.distance_to(Vector2(-0.6, 4.1)) < 0.85:
		estrella_tomada = true
		estrellas += 1
		puntos += 150
		estrella_nodo.visible = false
	# Meta: puerta de la casita
	if pos.x > meta_x and pos.y < 2.4:
		ganado = true
		hud_msg.text = "¡NIVEL COMPLETADO!"
	pos.x = clampf(pos.x, -12.4, 12.4)
	pos.y = clampf(pos.y, 0.5, 8.6)

func _process(delta: float) -> void:
	blink_t += delta
	head_squash = move_toward(head_squash, 0.0, delta * 5.0)
	if absf(vel.x) > 0.4 and en_suelo:
		run_t += delta * 11.0
	var esc := Vector3.ONE
	if inflado:
		esc = Vector3(1.22, 1.28, 1.22)
	esc.y *= 1.0 - head_squash * 0.28 # aplastón superior
	esc.x *= 1.0 + head_squash * 0.16
	if en_suelo and absf(vel.x) > 0.4:
		esc.y *= 1.0 + sin(run_t * 2.0) * 0.05
	pou.position = Vector3(pos.x, pos.y + (abs(sin(run_t)) * 0.09 if en_suelo and absf(vel.x) > 0.4 else 0.0), 0)
	pou_body.scale = esc * 1.28
	pou_body.rotation.z = clampf(-vel.x * 0.035, -0.2, 0.2)
	if vel.x != 0.0:
		pou_body.rotation.y = clampf(vel.x * 0.06, -0.35, 0.35)
	var parpadeo := fmod(blink_t, 3.4) > 3.26
	eye_l.scale.y = 0.12 if parpadeo else 1.15
	eye_r.scale.y = 0.12 if parpadeo else 1.15
	caja.position = Vector3(caja_pos.x, caja_pos.y, 0)
	if estrella_nodo.visible:
		estrella_nodo.rotation.y += delta * 2.4
		estrella_nodo.position.y = 4.1 + sin(tiempo * 2.6) * 0.14
	# Cámara cercana que sigue (estilo Red Ball 4), con anticipación
	var objetivo := Vector3(clampf(pos.x + vel.x * 0.35, -8.5, 9.0), clampf(pos.y + 1.15, 2.4, 5.2), 9.2)
	cam.position = cam.position.lerp(objetivo, 1.0 - exp(-5.0 * delta))
	cam.look_at(Vector3(cam.position.x, cam.position.y - 0.35, 0), Vector3.UP)
	hud_puntos.text = "NIVEL 7  PUNTOS %d  ★ %d/3" % [puntos, estrellas]
	if inflado and not ganado:
		hud_msg.text = "MODO GLOBO"
	elif not ganado and hud_msg.text == "MODO GLOBO":
		hud_msg.text = ""
	if captura != "":
		captura_frames += 1
		if captura_frames == 90:
			var img := get_viewport().get_texture().get_image()
			img.save_png(captura)
			print("CAPTURA_OK ", captura, " ", img.get_size())
			get_tree().quit()
