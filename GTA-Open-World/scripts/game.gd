extends Node3D

const PLAYER_SPEED := 8.0
const CAR_SPEED := 24.0
var player: CharacterBody3D
var car: CharacterBody3D
var camera: Camera3D
var driving := false
var mission_index := 0
var mission_targets := [Vector3(55, 0, 45), Vector3(-65, 0, -40), Vector3(0, 0, 95)]
var mission_names := ["Deliver the package", "Reach the market", "Visit the garage"]
var mission_label: Label
var status_label: Label
var pressed := {}
var yaw := 0.0

func _ready():
	_build_world()
	_build_player()
	_build_car()
	_build_camera()
	_build_ui()

func _mat(color: Color, roughness := 0.9) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = color
	m.roughness = roughness
	return m

func _box(parent: Node3D, size: Vector3, pos: Vector3, material: Material, collision := true):
	var mesh := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = size
	mesh.mesh = box
	mesh.position = pos
	mesh.material_override = material
	parent.add_child(mesh)
	if collision:
		var body := StaticBody3D.new()
		body.position = pos
		var shape := CollisionShape3D.new()
		var s := BoxShape3D.new()
		s.size = size
		shape.shape = s
		body.add_child(shape)
		parent.add_child(body)

func _build_world():
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_SKY
	e.sky = Sky.new()
	e.sky.sky_material = ProceduralSkyMaterial.new()
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color(0.72, 0.78, 0.86)
	e.ambient_light_energy = 0.7
	env.environment = e
	add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-52, -28, 0)
	sun.light_energy = 1.25
	add_child(sun)
	var ground := MeshInstance3D.new()
	var plane := PlaneMesh.new()
	plane.size = Vector2(340, 340)
	ground.mesh = plane
	ground.position.y = -0.15
	ground.material_override = _mat(Color(0.20, 0.43, 0.23))
	add_child(ground)
	var road_mat := _mat(Color(0.105, 0.12, 0.14))
	var line_mat := _mat(Color(0.95, 0.82, 0.28))
	for i in range(-3, 4):
		var z := float(i) * 42.0
		_box(self, Vector3(340, 0.08, 12), Vector3(0, -0.04, z), road_mat, false)
		_box(self, Vector3(340, 0.025, 0.22), Vector3(0, 0.015, z), line_mat, false)
		var x := float(i) * 42.0
		_box(self, Vector3(12, 0.08, 340), Vector3(x, -0.035, 0), road_mat, false)
		_box(self, Vector3(0.22, 0.025, 340), Vector3(x, 0.018, 0), line_mat, false)
	var colors := [Color(0.72,0.48,0.34), Color(0.55,0.63,0.72), Color(0.78,0.72,0.52), Color(0.48,0.58,0.52), Color(0.68,0.58,0.70)]
	for x in range(-5, 6):
		for z in range(-5, 6):
			if abs(x) < 1 or abs(z) < 1:
				continue
			var px := float(x) * 28.0 + 9.0
			var pz := float(z) * 28.0 + 9.0
			var h := 8.0 + float(abs(x * 7 + z * 3) % 5) * 3.0
			var w := 10.0 + float(abs(x + z) % 4) * 1.4
			var c: Color = colors[abs(x * 3 + z * 5) % colors.size()]
			_box(self, Vector3(w, h, w), Vector3(px, h / 2.0, pz), _mat(c))
			_box(self, Vector3(w + 0.5, 0.6, w + 0.5), Vector3(px, h + 0.3, pz), _mat(c.darkened(0.3)), false)
			for floor_i in range(1, int(h / 3.0)):
				for side in [-1, 1]:
					var win := MeshInstance3D.new()
					var wm := BoxMesh.new()
					wm.size = Vector3(1.2, 1.0, 0.12)
					win.mesh = wm
					win.position = Vector3(px + float(side) * w * 0.25, float(floor_i) * 2.8, pz - w * 0.505)
					win.material_override = _mat(Color(0.35, 0.72, 0.88), 0.35)
					add_child(win)
	for i in range(35):
		var tree := Node3D.new()
		tree.position = Vector3(randf_range(-145,145), 0, randf_range(-145,145))
		add_child(tree)
		_box(tree, Vector3(0.8,3,0.8), Vector3(0,1.5,0), _mat(Color(0.28,0.17,0.09)), false)
		var crown := MeshInstance3D.new()
		var sphere := SphereMesh.new()
		sphere.radius = 2.1
		sphere.height = 4.0
		crown.mesh = sphere
		crown.position.y = 4.0
		crown.material_override = _mat(Color(0.12,0.36,0.16))
		tree.add_child(crown)
	_add_mission_marker()

func _make_person(parent: Node3D):
	var body := MeshInstance3D.new()
	var capsule := CapsuleMesh.new()
	capsule.radius = 0.42
	capsule.height = 1.8
	body.mesh = capsule
	body.position.y = 0.95
	body.material_override = _mat(Color(0.12,0.24,0.72))
	parent.add_child(body)
	var head := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 0.28
	head.mesh = sphere
	head.position.y = 2.0
	head.material_override = _mat(Color(0.82,0.61,0.45))
	parent.add_child(head)

func _build_player():
	player = CharacterBody3D.new()
	player.name = "Player"
	add_child(player)
	var shape := CollisionShape3D.new()
	var capsule := CapsuleShape3D.new()
	capsule.radius = 0.42
	capsule.height = 1.8
	shape.shape = capsule
	shape.position.y = 0.9
	player.add_child(shape)
	_make_person(player)

func _build_car():
	car = CharacterBody3D.new()
	car.name = "Car"
	car.position = Vector3(4, 0.1, 3)
	add_child(car)
	var chassis := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = Vector3(2.1, 0.7, 4.0)
	chassis.mesh = box
	chassis.position.y = 0.75
	chassis.material_override = _mat(Color(0.78, 0.12, 0.08), 0.35)
	car.add_child(chassis)
	var cabin := MeshInstance3D.new()
	var cb := BoxMesh.new()
	cb.size = Vector3(1.7, 0.8, 1.8)
	cabin.mesh = cb
	cabin.position = Vector3(0, 1.45, -0.25)
	cabin.material_override = _mat(Color(0.12,0.22,0.28),0.25)
	car.add_child(cabin)
	for x in [-1,1]:
		for z in [-1.25,1.25]:
			var wheel := MeshInstance3D.new()
			var cylinder := CylinderMesh.new()
			cylinder.top_radius = 0.38
			cylinder.bottom_radius = 0.38
			cylinder.height = 0.22
			wheel.mesh = cylinder
			wheel.rotation_degrees.z = 90
			wheel.position = Vector3(float(x)*1.0,0.42,float(z))
			wheel.material_override = _mat(Color(0.035,0.035,0.04))
			car.add_child(wheel)
	var cs := CollisionShape3D.new()
	var cbox := BoxShape3D.new()
	cbox.size = Vector3(2.1,1.4,4)
	cs.shape = cbox
	cs.position.y = 0.8
	car.add_child(cs)

func _build_camera():
	camera = Camera3D.new()
	camera.current = true
	camera.fov = 72
	add_child(camera)
	camera.global_position = Vector3(0,5,9)
	camera.look_at(Vector3(0,1,0))

func _build_ui():
	var layer := CanvasLayer.new()
	add_child(layer)
	var panel := ColorRect.new()
	panel.color = Color(0.02,0.04,0.07,0.72)
	panel.position = Vector2(18,16)
	panel.size = Vector2(500,92)
	layer.add_child(panel)
	mission_label = Label.new()
	mission_label.position = Vector2(32,25)
	mission_label.add_theme_font_size_override("font_size",22)
	mission_label.add_theme_color_override("font_color",Color.WHITE)
	layer.add_child(mission_label)
	status_label = Label.new()
	status_label.position = Vector2(32,60)
	status_label.add_theme_font_size_override("font_size",16)
	status_label.add_theme_color_override("font_color",Color(0.5,0.95,0.7))
	layer.add_child(status_label)
	_make_button(layer,"▲",Vector2(112,560),Vector2(76,76),"forward")
	_make_button(layer,"▼",Vector2(112,642),Vector2(76,62),"back")
	_make_button(layer,"◀",Vector2(28,642),Vector2(76,62),"left")
	_make_button(layer,"▶",Vector2(196,642),Vector2(76,62),"right")
	_make_button(layer,"ENTER / EXIT",Vector2(1030,625),Vector2(210,70),"action")
	_make_button(layer,"JUMP",Vector2(1030,540),Vector2(210,70),"jump")
	_update_mission()

func _make_button(layer: CanvasLayer, caption: String, pos: Vector2, size: Vector2, key: String):
	var b := Button.new()
	b.text = caption
	b.position = pos
	b.size = size
	b.add_theme_font_size_override("font_size",20)
	b.add_theme_color_override("font_color",Color.WHITE)
	b.add_theme_stylebox_override("normal",_button_style(Color(0.04,0.12,0.20,0.82)))
	b.add_theme_stylebox_override("pressed",_button_style(Color(0.1,0.42,0.5,0.95)))
	layer.add_child(b)
	b.button_down.connect(func(): pressed[key] = true)
	b.button_up.connect(func(): pressed[key] = false)
	if key == "action":
		b.pressed.connect(_toggle_vehicle)
	if key == "jump":
		b.pressed.connect(func():
			if not driving and player.is_on_floor():
				player.velocity.y = 7.0
		)

func _button_style(color: Color) -> StyleBoxFlat:
	var s := StyleBoxFlat.new()
	s.bg_color = color
	s.corner_radius_top_left = 16
	s.corner_radius_top_right = 16
	s.corner_radius_bottom_left = 16
	s.corner_radius_bottom_right = 16
	s.border_width_left = 2
	s.border_width_right = 2
	s.border_width_top = 2
	s.border_width_bottom = 2
	s.border_color = Color(0.25,0.8,0.95,0.9)
	return s

func _update_mission():
	if mission_index >= mission_targets.size():
		mission_label.text = "ALL MISSIONS COMPLETE!"
		status_label.text = "Free roam unlocked"
		return
	mission_label.text = "MISSION %d  |  %s" % [mission_index + 1, mission_names[mission_index]]
	status_label.text = "Find the glowing yellow destination"

func _add_mission_marker():
	if mission_index >= mission_targets.size():
		return
	var marker := MeshInstance3D.new()
	var torus := TorusMesh.new()
	torus.inner_radius = 1.5
	torus.outer_radius = 2.0
	marker.mesh = torus
	marker.position = mission_targets[mission_index] + Vector3(0,0.2,0)
	marker.rotation_degrees.x = 90
	marker.material_override = _mat(Color(1.0,0.78,0.05),0.25)
	add_child(marker)

func _toggle_vehicle():
	if driving:
		driving = false
		player.global_position = car.global_position + car.global_transform.basis.x * 2.0
		player.visible = true
		status_label.text = "On foot"
	else:
		if player.global_position.distance_to(car.global_position) < 7.0:
			driving = true
			player.visible = false
			status_label.text = "Driving - reach the mission marker"
		else:
			status_label.text = "Get closer to the red car!"

func _physics_process(delta):
	var forward := Input.get_action_strength("ui_up") + (1.0 if pressed.get("forward",false) else 0.0)
	var backward := Input.get_action_strength("ui_down") + (1.0 if pressed.get("back",false) else 0.0)
	var left := Input.get_action_strength("ui_left") + (1.0 if pressed.get("left",false) else 0.0)
	var right := Input.get_action_strength("ui_right") + (1.0 if pressed.get("right",false) else 0.0)
	var move := Vector2(right-left, backward-forward)
	if driving:
		if abs(move.x) > 0.01:
			car.rotate_y(-move.x * delta * 1.7)
		car.velocity = -car.global_transform.basis.z * (move.y * CAR_SPEED)
		car.move_and_slide()
		camera.global_position = car.global_position + car.global_transform.basis.z * 9.0 + Vector3(0,5,0)
		camera.look_at(car.global_position + Vector3(0,1.2,0))
	else:
		if move.length() > 1:
			move = move.normalized()
		var direction := Vector3(move.x,0,move.y).rotated(Vector3.UP, camera.rotation.y)
		player.velocity.x = direction.x * PLAYER_SPEED
		player.velocity.z = direction.z * PLAYER_SPEED
		if not player.is_on_floor():
			player.velocity.y -= 20.0 * delta
		else:
			player.velocity.y = 0
		player.move_and_slide()
		if direction.length() > 0.1:
			player.rotation.y = lerp_angle(player.rotation.y, atan2(-direction.x,-direction.z), delta*9)
		var target := player.global_position + Vector3(0,5,9).rotated(Vector3.UP,yaw)
		camera.global_position = camera.global_position.lerp(target,delta*5)
		camera.look_at(player.global_position + Vector3(0,1.2,0))
	var actor_pos := car.global_position if driving else player.global_position
	if mission_index < mission_targets.size() and actor_pos.distance_to(mission_targets[mission_index]) < 5.0:
		mission_index += 1
		_update_mission()
		_add_mission_marker()
