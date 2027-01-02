"""Renders maps to PNG layers plus collision data for Godot.
usage: python3 convert.py <kuray game dir> <hoenn game dir> <godot project dir>"""
import json, pathlib, shutil, subprocess, sys
from PIL import Image

Image.MAX_IMAGE_PIXELS = None
T = 32
# RPG Maker XP autotile layout: four 16px pieces (1-based, 6 per row) per pattern
AUTO = """27 28 33 34,5 28 33 34,27 6 33 34,5 6 33 34,27 28 33 12,5 28 33 12,27 6 33 12,5 6 33 12,
27 28 11 34,5 28 11 34,27 6 11 34,5 6 11 34,27 28 11 12,5 28 11 12,27 6 11 12,5 6 11 12,
25 26 31 32,25 6 31 32,25 26 31 12,25 6 31 12,15 16 21 22,15 16 21 12,15 16 11 22,15 16 11 12,
29 30 35 36,29 30 11 36,5 30 35 36,5 30 11 36,39 40 45 46,5 40 45 46,39 6 45 46,5 6 45 46,
25 30 31 36,15 16 45 46,13 14 19 20,13 14 19 12,17 18 23 24,17 18 11 24,41 42 47 48,5 42 47 48,
37 38 43 44,37 6 43 44,13 18 19 24,13 14 43 44,37 42 43 48,17 18 47 48,13 18 43 48,1 2 7 8"""
AUTO = [[int(n) for n in p.split()] for p in AUTO.split(",")]
MAPS = {"pallet": ("kuray", 42), "littleroot": ("hoenn", 9)}


def find(folder, name):
    """File lookup that ignores case, like Windows does."""
    if not name:
        return None
    for f in folder.iterdir():
        if f.stem.lower() == name.lower() and f.suffix.lower() == ".png":
            return f
    return None


def image(folder, name):
    f = find(folder, name)
    return Image.open(f).convert("RGBA") if f else None


def convert(game, map_id, key, out, here):
    m = json.loads(subprocess.check_output(
        ["ruby", str(here / "dump_map.rb"), str(game), str(map_id)]))
    w, h, data = m["width"], m["height"], m["data"]
    sheet = image(game / "Graphics/Tilesets", m["tileset"])
    autos = [image(game / "Graphics/Autotiles", n) for n in m["autotiles"]]
    cache = {}

    def tile(i):
        if i in cache:
            return cache[i]
        t = Image.new("RGBA", (T, T))
        if i >= 384:
            x, y = (i - 384) % 8 * T, (i - 384) // 8 * T
            t = sheet.crop((x, y, x + T, y + T))
        elif i >= 48:
            src = autos[i // 48 - 1]
            if src is not None:
                if src.height == T:
                    t = src.crop((0, 0, T, T))
                else:
                    for k, n in enumerate(AUTO[i % 48]):
                        x, y = (n - 1) % 6 * 16, (n - 1) // 6 * 16
                        t.alpha_composite(src.crop((x, y, x + 16, y + 16)), (k % 2 * 16, k // 2 * 16))
        cache[i] = t
        return t

    ground = Image.new("RGBA", (w * T, h * T), (0, 0, 0, 255))
    over = {}          # draw row -> image of tiles that can cover the player
    blocked = []
    for y in range(h):
        for x in range(w):
            stack = [data[x + y * w + z * w * h] for z in range(3)]
            for i in stack:
                if i < 48:
                    continue
                p = m["priorities"][i]
                if p == 0:
                    ground.alpha_composite(tile(i), (x * T, y * T))
                else:
                    row = over.setdefault(y + p, Image.new("RGBA", (w * T, h * T)))
                    row.alpha_composite(tile(i), (x * T, y * T))
            # Same walking rule as the original game: top layer decides first
            mask = 0
            for bit in (1, 2, 4, 8):        # down, left, right, up
                for i in reversed(stack):
                    flags = m["passages"][i]
                    if flags & bit or flags & 15 == 15:
                        mask |= bit
                        break
                    if m["priorities"][i] == 0:
                        break
            blocked.append(mask)

    ground.save(out / f"{key}_ground.png")
    strips = []
    for row, img in sorted(over.items()):
        box = img.getbbox()
        if box:
            img.crop(box).save(out / f"{key}_over{row}.png")
            strips.append({"row": row, "x": box[0], "y": box[1]})
    (out / f"{key}.json").write_text(json.dumps(
        {"width": w, "height": h, "blocked": blocked, "over": strips}))
    print(key, f"{w}x{h}", len(strips), "cover rows")


def main():
    kuray, hoenn, project = (pathlib.Path(a) for a in sys.argv[1:4])
    here = pathlib.Path(__file__).resolve().parent
    out = project / "assets"
    out.mkdir(parents=True, exist_ok=True)
    games = {"kuray": kuray, "hoenn": hoenn}
    for key, (g, map_id) in MAPS.items():
        convert(games[g], map_id, key, out, here)
    for src, name in ((kuray, "trchar000"), (hoenn, "truck")):
        shutil.copy(find(src / "Graphics/Characters", name), out / f"{name}.png")


main()
