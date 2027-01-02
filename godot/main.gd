extends Node2D
## Walking test: Pallet Town and Littleroot, a truck between them, then Fly.

const T := 32
const SPEED := 5.0          # tiles per second
const SAVE := "user://save.json"
const DIRS := {"down": Vector2i(0, 1), "left": Vector2i(-1, 0), "right": Vector2i(1, 0), "up": Vector2i(0, -1)}
const ROW := {"down": 0, "left": 1, "right": 2, "up": 3}
const BIT := {"down": 1, "left": 2, "right": 4, "up": 8}
const OPPOSITE := {"down": "up", "left": "right", "right": "left", "up": "down"}
const TOWNS := {
	"pallet": {"name": "Pallet Town", "region": "Kanto / Johto", "spawn": Vector2i(12, 11), "truck": Vector2i(19, 14)},
	"littleroot": {"name": "Littleroot Town", "region": "Hoenn", "spawn": Vector2i(15, 15), "truck": Vector2i(-99, -99)},
}

var map_id := ""
var map := {}
var cell := Vector2i.ZERO
var facing := "down"
var visited: Array = ["pallet"]
var world: Node2D
var player: Sprite2D
var camera: Camera2D
var ui: CanvasLayer
var held := {}              # direction -> true while its button is down
var moving := false
var busy := false           # a dialog, menu or cutscene is open
var overlay: Control
var step_count := 0


func _ready() -> void:
	world = Node2D.new()
	add_child(world)
	camera = Camera2D.new()
	camera.zoom = Vector2(1.0, 1.0)
	add_child(camera)
	camera.make_current()
	ui = CanvasLayer.new()
	add_child(ui)
	_build_controls()
	var start := "pallet"
	var at: Vector2i = TOWNS[start].spawn
	var data = JSON.parse_string(FileAccess.get_file_as_string(SAVE)) if FileAccess.file_exists(SAVE) else null
	if data is Dictionary and TOWNS.has(data.get("map", "")):
		start = data.map
		at = Vector2i(int(data.x), int(data.y))
		visited = data.visited
	load_map(start, at)


func save_game() -> void:
	var f := FileAccess.open(SAVE, FileAccess.WRITE)
	if f:
		f.store_string(JSON.stringify({"map": map_id, "x": cell.x, "y": cell.y, "visited": visited}))


func load_map(id: String, at: Vector2i) -> void:
	for child in world.get_children():
		world.remove_child(child)
		child.queue_free()
	map_id = id
	map = JSON.parse_string(FileAccess.get_file_as_string("res://assets/%s.json" % id))
	_add_sprite("res://assets/%s_ground.png" % id, Vector2.ZERO, -10)
	for strip in map.over:
		_add_sprite("res://assets/%s_over%d.png" % [id, int(strip.row)], Vector2(strip.x, strip.y), int(strip.row) * 2)
	var truck: Vector2i = TOWNS[id].truck
	if truck.x >= 0:
		var s := _add_sprite("res://assets/truck.png", Vector2(truck.x * T, (truck.y + 1) * T - 160), truck.y * 2 + 1)
		s.region_enabled = true
		s.region_rect = Rect2(0, 0, 160, 160)
	player = Sprite2D.new()
	player.texture = load("res://assets/trchar000.png")
	player.hframes = 4
	player.vframes = 4
	player.centered = false
	world.add_child(player)
	cell = _nearest_free(at)
	_place(Vector2(cell))
	camera.limit_left = 0
	camera.limit_top = 0
	camera.limit_right = int(map.width) * T
	camera.limit_bottom = int(map.height) * T
	camera.reset_smoothing()
	if not visited.has(id):
		visited.append(id)
	save_game()


func _add_sprite(path: String, at: Vector2, z: int) -> Sprite2D:
	var s := Sprite2D.new()
	s.texture = load(path)
	s.centered = false
	s.position = at
	s.z_index = z
	world.add_child(s)
	return s


func _place(at: Vector2) -> void:
	var w := player.texture.get_width() / 4
	var h := player.texture.get_height() / 4
	player.position = Vector2(at.x * T + (T - w) / 2.0, (at.y + 1) * T - h)
	player.z_index = cell.y * 2 + 1
	player.frame = ROW[facing] * 4 + (step_count % 4 if moving else 0)
	camera.position = at * T + Vector2(T, T) / 2.0


func truck_cells() -> Rect2i:
	var truck: Vector2i = TOWNS[map_id].truck
	return Rect2i(truck.x, truck.y - 1, 5, 2)


func blocked(c: Vector2i) -> bool:
	if c.x < 0 or c.y < 0 or c.x >= int(map.width) or c.y >= int(map.height):
		return true
	return truck_cells().has_point(c)


func can_step(from: Vector2i, dir: String) -> bool:
	var to: Vector2i = from + DIRS[dir]
	if blocked(to):
		return false
	var w := int(map.width)
	return (int(map.blocked[from.x + from.y * w]) & BIT[dir]) == 0 \
		and (int(map.blocked[to.x + to.y * w]) & BIT[OPPOSITE[dir]]) == 0


func _nearest_free(at: Vector2i) -> Vector2i:
	for r in range(0, 20):
		for y in range(-r, r + 1):
			for x in range(-r, r + 1):
				var c := at + Vector2i(x, y)
				if not blocked(c) and int(map.blocked[c.x + c.y * int(map.width)]) == 0:
					return c
	return at


func _process(_delta: float) -> void:
	if moving or busy:
		return
	for dir in DIRS:
		if held.get(dir, false) or Input.is_action_pressed("ui_" + dir):
			walk(dir)
			return
	if Input.is_action_just_pressed("ui_accept"):
		interact()


func walk(dir: String) -> void:
	facing = dir
	if not can_step(cell, dir):
		_place(Vector2(cell))
		return
	moving = true
	var from := Vector2(cell)
	cell += DIRS[dir]
	step_count += 1
	var tween := create_tween()
	tween.tween_method(_place, from, Vector2(cell), 1.0 / SPEED)
	await tween.finished
	moving = false
	_place(Vector2(cell))
	save_game()


func interact() -> void:
	if busy:
		return
	if truck_cells().has_point(cell + DIRS[facing]):
		ask("Mover: Headed to Hoenn? Hop in the back!", "Ride the truck", ride_truck)


func ride_truck() -> void:
	var screen := _screen(Color.BLACK)
	var label := _label("...\nThe truck rumbles along.\n...", 22)
	screen.add_child(label)
	label.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	await get_tree().create_timer(2.5).timeout
	load_map("littleroot", TOWNS.littleroot.spawn)
	close()
	ask("Welcome to Littleroot Town! You can now Fly between regions.", "", Callable())


func fly_menu(region := "") -> void:
	if moving:
		return
	close()
	if region == "":
		region = TOWNS[map_id].region
	var box := _panel()
	box.add_child(_label("Fly where?", 22))
	var tabs := HBoxContainer.new()
	box.add_child(tabs)
	for r in ["Kanto / Johto", "Hoenn"]:
		var tab := _button(r, fly_menu.bind(r))
		tab.disabled = r == region
		tabs.add_child(tab)
	var any := false
	for id in TOWNS:
		if TOWNS[id].region == region and visited.has(id):
			any = true
			box.add_child(_button(TOWNS[id].name, func():
				close()
				load_map(id, TOWNS[id].spawn)))
	if not any:
		box.add_child(_label("You have not been there yet.", 18))
	box.add_child(_button("Cancel", close))


func ask(text: String, yes: String, action: Callable) -> void:
	close()
	var box := _panel()
	var label := _label(text, 18)
	label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	label.custom_minimum_size = Vector2(420, 0)
	box.add_child(label)
	if yes != "":
		box.add_child(_button(yes, func():
			close()
			action.call()))
	box.add_child(_button("Not yet" if yes != "" else "OK", close))


func close() -> void:
	if overlay:
		overlay.queue_free()
		overlay = null
	busy = false


func _screen(color: Color) -> ColorRect:
	close()
	busy = true
	held.clear()
	var rect := ColorRect.new()
	rect.color = color
	ui.add_child(rect)
	rect.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	overlay = rect
	return rect


func _panel() -> VBoxContainer:
	var screen := _screen(Color(0, 0, 0, 0.5))
	var center := CenterContainer.new()
	screen.add_child(center)
	center.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	var panel := PanelContainer.new()
	center.add_child(panel)
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", 10)
	panel.add_child(box)
	return box


func _label(text: String, size: int) -> Label:
	var l := Label.new()
	l.text = text
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	l.add_theme_font_size_override("font_size", size)
	return l


func _button(text: String, action: Callable) -> Button:
	var b := Button.new()
	b.text = text
	b.custom_minimum_size = Vector2(150, 40)
	b.pressed.connect(action)
	return b


func _build_controls() -> void:
	# TouchScreenButton handles several fingers at once, unlike Button
	var pad := Control.new()
	ui.add_child(pad)
	pad.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_LEFT)
	var spots := {"up": Vector2(70, -180), "left": Vector2(12, -122), "right": Vector2(128, -122), "down": Vector2(70, -64)}
	var glyph := {"up": "▲", "left": "◀", "right": "▶", "down": "▼"}
	for dir in spots:
		var b := _touch(glyph[dir], spots[dir])
		b.pressed.connect(func(): held[dir] = true)
		b.released.connect(func(): held[dir] = false)
		pad.add_child(b)
	var right := Control.new()
	ui.add_child(right)
	right.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_RIGHT)
	var a := _touch("A", Vector2(-80, -100))
	a.pressed.connect(interact)
	right.add_child(a)
	var top := Control.new()
	ui.add_child(top)
	top.set_anchors_and_offsets_preset(Control.PRESET_TOP_RIGHT)
	var fly := _touch("FLY", Vector2(-70, 12))
	fly.pressed.connect(func(): if not busy: fly_menu())
	top.add_child(fly)


func _touch(text: String, at: Vector2) -> TouchScreenButton:
	var image := Image.create(56, 56, false, Image.FORMAT_RGBA8)
	image.fill(Color(0, 0, 0, 0.45))
	var b := TouchScreenButton.new()
	b.texture_normal = ImageTexture.create_from_image(image)
	b.position = at
	var l := _label(text, 20)
	l.size = Vector2(56, 56)
	b.add_child(l)
	return b
