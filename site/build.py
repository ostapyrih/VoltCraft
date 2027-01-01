"""Builds the player guide for GitHub Pages: python site/build.py -> build/site.

Pages are site/pages/*.md in a small dialect of Markdown. Names, pictures and recipes come from the mod itself.
site/pages/uk/*.md are the same pages in Ukrainian, with the same headings, tables, links and blocks in the same order;
site/uk.json holds the Ukrainian names and the words of this script. A page changed in one language only is an error.
  [[id]] or [[id|text]]   picture, name and link of a block or item
  @recipe id ...          recipes on the spot
  @device id ...          top view of a device with its terminals
  ```flow                 circuit, one device per line: id ; in=+ - @back ; out=L N @side ; note=text
Needs only the standard library.
"""
import base64
import html
import json
import math
import re
import shutil
import struct
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "site"
GEN = ROOT / "src/main/generated"
RES = ROOT / "src/main/resources/assets/voltcraft"
PAGES = [("index", "Start here"), ("wires", "Laying wires"), ("circuits", "Ready circuits"), ("terminals", "Where the terminals are"),
         ("house", "Wiring a house"), ("power", "Generators and solar"), ("batteries", "Batteries"),
         ("converters", "Inverters and converters"), ("safety", "Earth and protection"), ("tools", "Instruments and tools"),
         ("problems", "It does not work"), ("materials", "Ores and materials"), ("recipes", "All recipes")]
LANG = json.loads((GEN / "assets/voltcraft/lang/en_us.json").read_text("utf8"))
VERSION = re.search(r"^mod_version\s*=\s*(\S+)", (ROOT / "gradle.properties").read_text("utf8"), re.M).group(1)
NAMES = {k.split(".")[2]: v for k, v in LANG.items() if re.fullmatch(r"(block|item)\.voltcraft\.\w+", k)}
esc = html.escape
errors = []

# --- languages ------------------------------------------------------------------------------------------------------

UK = json.loads((ROOT / "site/uk.json").read_text("utf8"))
UK_ALPHABET = {c: i for i, c in enumerate("абвгґдеєжзиіїйклмнопрстуфхцчшщьюя")}
lang = "en"


def up():
    """Way from a page to the icons, images and scripts."""
    return "" if lang == "en" else "../"


def word(text, group="ui"):
    """The text in the language of the page being built."""
    if lang == "en":
        return text
    if text not in UK[group]:
        errors.append(f"uk.json: no {group} entry for {text!r}")
    return UK[group].get(text, text)


def in_order(name):
    return [UK_ALPHABET.get(c, -1 if c < "а" else 99) for c in short(name).lower()] if lang == "uk" else NAMES[name]


def recipes():
    found = {}
    for file in sorted((GEN / "data/voltcraft/recipe").glob("*.json")):
        recipe = json.loads(file.read_text("utf8"))
        kind = recipe["type"].split(":")[1]
        if kind != "blasting":
            found.setdefault(recipe["result"]["id"].split(":")[1], []).append((kind, recipe))
    return found


RECIPES = recipes()

# --- pictures -------------------------------------------------------------------------------------------------------


def texture(ref):
    data = (RES / "textures" / (ref.split(":")[1] + ".png")).read_bytes()
    return "data:image/png;base64," + base64.b64encode(data).decode()


def model(path):
    for base in (GEN / "assets/voltcraft/models", RES / "models"):
        file = base / (path + ".json")
        if file.exists():
            return json.loads(file.read_text("utf8"))
    return None


def merged(path):
    """Textures of a block model and its parents, and the nearest elements."""
    data = model(path) or {}
    parent = data.get("parent", "")
    textures, elements = merged(parent.split(":")[1]) if parent.startswith("voltcraft:") else ({}, None)
    return {**textures, **data.get("textures", {})}, data.get("elements", elements)


GAME_COLORS = {"minecraft:block/iron_block": (220, 220, 220, 255)}


def png(ref, cache={}):
    """Pixels of a texture: width, height, rows of RGBA."""
    if ref in GAME_COLORS:  # textures of Minecraft itself are not in this repository
        return 16, 16, [[GAME_COLORS[ref]] * 16 for _ in range(16)]
    if ref not in cache:
        raw = (RES / "textures" / (ref.split(":")[1] + ".png")).read_bytes()
        at, packed, palette, alpha = 8, b"", b"", b""
        while at < len(raw):
            size, kind = struct.unpack(">I4s", raw[at:at + 8])
            chunk = raw[at + 8:at + 8 + size]
            if kind == b"IHDR":
                width, height, _, colour = struct.unpack(">IIBB", chunk[:10])
            packed += chunk if kind == b"IDAT" else b""
            palette = chunk if kind == b"PLTE" else palette
            alpha = chunk if kind == b"tRNS" else alpha
            at += size + 12
        step = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[colour]
        data, rows, last, at = zlib.decompress(packed), [], bytearray(width * step), 0
        for _ in range(height):
            way, line = data[at], bytearray(data[at + 1:at + 1 + width * step])
            at += 1 + width * step
            for i in range(len(line)):
                a, b, c = line[i - step] if i >= step else 0, last[i], last[i - step] if i >= step else 0
                p = a + b - c
                near = min((abs(p - a), 0, a), (abs(p - b), 1, b), (abs(p - c), 2, c))[2]
                line[i] = (line[i] + (0, a, b, (a + b) // 2, near)[way]) & 255
            last = line
            pixels = [tuple(line[i:i + step]) for i in range(0, len(line), step)]
            if colour == 3:
                pixels = [tuple(palette[3 * p[0]:3 * p[0] + 3]) + (alpha[p[0]] if p[0] < len(alpha) else 255,) for p in pixels]
            rows.append([p if step == 4 or colour == 3 else p + (255,) if step == 3 else (p[0],) * 3 + (p[1] if step == 2 else 255,) for p in pixels])
        cache[ref] = width, height, rows
    return cache[ref]


def shape_svg(textures, elements, size=48):
    """A picture of a block that is no cube, from its front and right, like the one in the inventory."""
    faces = {"up": (1.0, lambda f, t: ((f[0], t[1], f[2]), (1, 0, 0), (0, 0, 1))),
             "north": (.82, lambda f, t: ((t[0], t[1], f[2]), (-1, 0, 0), (0, -1, 0))),
             "west": (.6, lambda f, t: ((f[0], t[1], f[2]), (0, 0, 1), (0, -1, 0)))}
    # Seen from the north-west and above: x runs to the lower left, z to the upper right.
    flat = lambda p: ((p[2] - p[0]) * .7071, p[1] * .866 + (p[0] + p[2]) * .3536, (p[0] + p[2]) * .6124 - p[1] * .5)
    spots = []
    extent = max(max(e["to"][i] for e in elements) - min(e["from"][i] for e in elements) for i in range(3))
    dense = 1.5 * size / extent
    for e in elements:
        f, t = e["from"], e["to"]
        # A picture on a case lies so close to it that rounding would let the case through.
        lift = .8 if min(b - a for a, b in zip(f, t)) < .1 else 0
        turn = e.get("rotation")
        def place(p, turn=turn, lift=lift):
            if turn and turn["axis"] == "x":
                a, (_, oy, oz) = math.radians(turn["angle"]), turn["origin"]
                y, z = p[1] - oy, p[2] - oz
                p = (p[0], oy + y * math.cos(a) - z * math.sin(a), oz + y * math.sin(a) + z * math.cos(a))
            elif turn and turn["axis"] == "z":
                a, (ox, oy, _) = math.radians(turn["angle"]), turn["origin"]
                x, y = p[0] - ox, p[1] - oy
                p = (ox + x * math.cos(a) - y * math.sin(a), oy + x * math.sin(a) + y * math.cos(a), p[2])
            x, y, depth = flat(p)
            return x, y, depth - lift
        for side, (light, corner) in faces.items():
            face = e["faces"].get(side)
            if not face:
                continue
            ref = face["texture"]
            while ref.startswith("#"):
                ref = textures[ref[1:]]
            start, across, down = corner(f, t)
            spans = [abs(sum(d * (b - a) for d, a, b in zip(way, f, t))) for way in (across, down)]
            u1, v1, u2, v2 = face.get("uv") or {"up": (f[0], f[2], t[0], t[2]), "north": (16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]),
                                                "west": (f[2], 16 - t[1], t[2], 16 - f[1])}[side]
            width, height, rows = png(ref)
            n, m = (max(1, math.ceil(s * dense)) for s in spans)
            for i in range(n):
                for j in range(m):
                    a, b = (i + .5) / n, (j + .5) / m
                    pixel = rows[min(height - 1, int((v1 + (v2 - v1) * b) * height / 16))][min(width - 1, int((u1 + (u2 - u1) * a) * width / 16))]
                    if pixel[3] > 127:
                        spots.append((*place([s + p * a * spans[0] + q * b * spans[1] for s, p, q in zip(start, across, down)]),
                                      tuple(int(c * light) for c in pixel[:3])))
    left, right = min(s[0] for s in spots), max(s[0] for s in spots)
    low, high = min(s[1] for s in spots), max(s[1] for s in spots)
    scale = (size - 2) / max(right - left, high - low, 6)
    dx, dy = (size - (right - left) * scale) / 2, (size - (high - low) * scale) / 2
    image = {}
    for x, y, depth, colour in spots:
        at = int(dx + (x - left) * scale), int(dy + (high - y) * scale)
        if at not in image or depth < image[at][0]:
            image[at] = depth, colour
    # Holes between the samples of enlarged faces.
    for x in range(1, size - 1):
        for y in range(1, size - 1):
            around = [image[q] for q in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if q in image]
            if (x, y) not in image and len(around) >= 3:
                image[x, y] = around[0]
    rows = b"".join(b"\0" + b"".join(bytes(image[x, y][1]) + b"\xff" if (x, y) in image else bytes(4) for x in range(size)) for y in range(size))
    chunk = lambda kind, body: struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))
    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b"")
    return f'<image width="{size}" height="{size}" href="data:image/png;base64,{base64.b64encode(data).decode()}"/>', size


def icon_svg(name):
    item = model("item/" + name)
    textures = item.get("textures", {})
    if "layer0" not in textures:
        block = model(item["parent"].split(":")[1])
        textures, parent = block.get("textures", {}), block.get("parent", "")
        pick = lambda *keys: next((textures[k] for k in keys if k in textures), None)
        if "cube" in parent or "slab" in parent or "orientable" in parent:
            half = "slab" in parent
            top, left, right = pick("up", "top", "end", "all"), pick("north", "front", "side", "all"), pick("west", "side", "all")
            image = lambda ref, matrix: (f'<image width="16" height="16" preserveAspectRatio="xMidYMin slice" '
                                         f'transform="matrix({matrix})" href="{texture(ref)}"/>')
            y, h = (8, .5) if half else (0, 1)
            return (image(top, f"1 .5 -1 .5 16 {y}") + image(left, f"1 .5 0 {h} 0 {8 + y}") + image(right, f"1 -.5 0 {h} 16 {16 + y}")
                    + f'<path d="M0 {8 + y}l16 8v{16 * h}l-16-8z" opacity=".18"/><path d="M16 {16 + y}l16-8v{16 * h}l-16 8z" opacity=".38"/>', 32)
        shaped, elements = merged(item["parent"].split(":")[1])
        if elements:
            return shape_svg(shaped, elements)
        textures = {"layer0": pick("front", "all", "side", "particle") or next(iter(textures.values()))}
    return "".join(f'<image width="16" height="16" preserveAspectRatio="xMidYMin slice" href="{texture(v)}"/>'
                   for k, v in sorted(textures.items()) if k.startswith("layer")), 16


def write_icons():
    (OUT / "icons").mkdir(parents=True)
    for name in NAMES:
        if name == "wiring":
            continue
        body, size = icon_svg(name)
        (OUT / "icons" / (name + ".svg")).write_text(
            f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" style="image-rendering:pixelated">{body}</svg>', "utf8")


def check(name):
    if name not in NAMES:
        errors.append(f"unknown block or item: {name}")
    return name


def picture(name, size=20):
    return f'<img class="px" src="{up()}icons/{check(name)}.svg" width="{size}" height="{size}" alt="">'


def short(name):
    """Name without the figures in brackets."""
    return re.sub(r"\s*\(.*\)$", "", NAMES[name]) if lang == "en" else word(name, "names")


def title(name):
    """Hint with the name the game shows, where the page uses another."""
    return "" if lang == "en" else f' title="{esc(NAMES[name])}"'


def link(name, text=None):
    return f'<a class="it" href="recipes.html#{check(name)}"{title(name)}>{picture(name)}{esc(text or short(name))}</a>'

# --- recipes --------------------------------------------------------------------------------------------------------


def slot(ingredient, count=1):
    if isinstance(ingredient, list):
        ingredient = ingredient[0]
    ref = ingredient.get("item") or ingredient.get("id") or ingredient["tag"]
    if ref.startswith("c:"):  # c:ingots/lead is our lead_ingot, or that of another mod
        kind, metal = ref[2:].split("/")
        ref = f"voltcraft:{metal}_{kind[:-1]}"
    space, name = ref.split(":")
    amount = f"<b>{count}</b>" if count > 1 else ""
    if space == "voltcraft":
        return f'<a class="slot" href="#{name}" title="{esc(NAMES[name])}">{picture(name, 32)}{amount}</a>'
    plain = word({"coals": "Coal or charcoal"}.get(name, name.replace("_", " ").capitalize()), "minecraft")
    return f'<span class="slot mc" title="{esc(plain)}">{esc(plain)}{amount}</span>'


def recipe_html(name, kind, recipe):
    result = slot(recipe["result"], recipe["result"].get("count", 1))
    if kind == "smelting":
        return f'<div class="recipe"><div class="g1">{slot(recipe["ingredient"])}</div><i>{word("furnace")}</i>{result}</div>'
    if kind == "crafting_shapeless":
        cells = "".join(slot(i) for i in recipe["ingredients"])
        return f'<div class="recipe"><div class="grid">{cells}</div><i>{word("any order")}</i>{result}</div>'
    rows = [r.ljust(3) for r in recipe["pattern"]]
    cells = "".join('<span class="slot"></span>' if c == " " else slot(recipe["key"][c]) for r in rows for c in r)
    return f'<div class="recipe"><div class="grid">{cells}</div><i>&rarr;</i>{result}</div>'


def card(name, anchor=False):
    made = RECIPES.get(name)
    body = "".join(recipe_html(name, k, r) for k, r in made) if made else f'<p class="dim">{word("No recipe: found in the world or in creative mode.")}</p>'
    tag = f' id="{name}"' if anchor else ""
    english = NAMES[check(name)]
    names = english if lang == "en" else f"{short(name)} {english}"
    shown = esc(english) if lang == "en" else f"<span>{esc(short(name))}<small>{esc(english)}</small></span>"
    return f'<section class="card"{tag} data-name="{esc(names.lower())}"><h4>{picture(name, 28)}{shown}</h4>{body}</section>'


def all_recipes():
    groups = [("Power and grid", [n for n in NAMES if f"block.voltcraft.{n}" in LANG and "ore_" not in n and n in RECIPES]),
              ("Wires, cells, parts and tools", [n for n in NAMES if f"item.voltcraft.{n}" in LANG and n in RECIPES]),
              ("Found in the world", [n for n in NAMES if n not in RECIPES and n != "wiring" and "creative" not in n])]
    out = [f'<p><input id="filter" type="search" placeholder="{word("Filter: inverter, wire, battery…")}" aria-label="{word("Filter recipes")}"></p>']
    for heading, names in groups:
        out.append(f'<h2 id="{slug(heading)}">{word(heading)}</h2><div class="cards">' + "".join(card(n, True) for n in sorted(names, key=in_order)) + "</div>")
    return "".join(out)

# --- terminals ------------------------------------------------------------------------------------------------------


COLORS = {"+": "#d63a2f", "-": "#30343b", "L": "#94562c", "N": "#2f74d0", "L1": "#94562c", "L2": "#30343b", "L3": "#8b929c",
          "E": "#5fa52a", "C": "#c98a2b", "FE": "#8a4fd0", "plug": "#c9ced6", "cable": "#c9ced6"}
BACK = {"back": ["+", "-"]}
IN_OUT = {"back": ["+", "-"], "front": ["+", "-"]}
AC_IN = {"back": ["L", "N"], "front": ["+", "-"]}
ACROSS = {"back": ["+"], "front": ["-"]}
PANEL = {"front": ["+"], "back": ["-"]}
BATTERY = {"left": ["+"], "right": ["-"]}
INVERTER = {"back": ["+", "-"], "left": ["L", "N"]}
LINE = {"back": ["C"], "front": ["C"]}
# Sides as seen by the player who has just placed the block: its front looks at them. Screws from the left of whoever looks at that side.
DEVICES = {
    "capacitor_bank": ACROSS,
    **{n: PANEL for n in NAMES if n.startswith("solar_panel") and "folding" not in n},
    **{n: BATTERY for n in NAMES if n.startswith(("battery_block", "battery_rack"))},
    **{n: IN_OUT for n in NAMES if n.startswith(("converter_dc", "charge_controller"))},
    **{n: INVERTER for n in NAMES if n.startswith("inverter_")},
    "rectifier_bridge": AC_IN, "rectifier_active_synchronous": AC_IN,
    "rectifier_three_phase": {"back": ["L1", "L2", "L3", "N"], "front": ["+", "-"]},
    "transformer_ac": {"back": ["L", "N"], "front": ["L", "N"]},
    "generator_hand_crank": BACK, "battery_charger_mains": {"front": ["+", "-"]}, "generator_portable_inverter": {"back": ["L", "N"]},
    "generator_three_phase": {"back": ["L1", "L2", "L3", "N"]},
    "converter_eu": {"back": ["L", "N"], "front": ["FE"], "left": ["FE"]},
    "converter_fe": {"back": ["L", "N"], "left": ["FE"], "right": ["FE"]},
    "circuit_breaker": LINE, "residual_current_breaker": LINE, "fuse_box": LINE,
}
SOCKETS = {"generator_portable_inverter": 2, "generator_three_phase": 3, "inverter_modified_sine": 1,
           "inverter_pure_sine": 2, "inverter_hybrid_ess": 3, "converter_fe": 2}


def screw(x, y, port):
    label = {"-": "−", "C": "", "FE": "FE"}.get(port, port)
    return (f'<circle cx="{x}" cy="{y}" r="13" fill="{COLORS[port]}" stroke="var(--line)" stroke-width="1.5"/>'
            f'<text x="{x}" y="{y + 5}" class="sc"{" fill=\"#111\"" if port in ("L3",) else ""}>{label}</text>')


def device_html(name):
    sides = DEVICES[check(name)]
    both = "back" in sides and ("front" in sides or "left" in sides) and sides not in (ACROSS, PANEL, LINE)
    parts = ['<rect x="70" y="50" width="160" height="110" rx="6" class="bx"/>', f'<image x="120" y="75" width="60" height="60" href="{up()}icons/{name}.svg"/>']
    for side, ports in sides.items():
        n = len(ports)
        for k, port in enumerate(ports):
            offset = (k - (n - 1) / 2) * 34
            # Whoever looks at the back stands opposite the player, so left and right change places there.
            x, y = {"back": (150 - offset, 50), "front": (150 + offset, 160), "left": (70, 105 + offset), "right": (230, 105 + offset)}[side]
            parts.append(screw(x, y, port))
    into_grid = name == "converter_fe"
    use = lambda side: word({"back": "output" if into_grid else "input", "front": "output", "left": "input" if into_grid else "output"}[side]) if both else ""
    say = lambda side: word(side) + (f": {use(side)}" if side in sides and both else "")
    parts.append(f'<text x="150" y="24" class="lb">{say("back")}</text>')
    socket = SOCKETS.get(name)
    front = word(f"{socket} socket{'s' if socket > 1 else ''} for plugs") if socket else say("front")
    parts.append(f'<text x="150" y="194" class="lb">{front}</text><text x="150" y="215" class="you">▲ {word("you stand here")}</text>')
    if "left" in sides:
        parts.append(f'<text x="30" y="100" class="lb">{word("left")}</text><text x="30" y="118" class="lb">{use("left")}</text>')
    if "right" in sides:
        parts.append(f'<text x="270" y="100" class="lb">{word("right")}</text><text x="270" y="118" class="lb">{word("input") if both else ""}</text>')
    return f'<figure class="dev"><svg viewBox="0 0 300 222" role="img" aria-label="{word("Terminals")}: {esc(short(name))}">{"".join(parts)}</svg><figcaption>{link(name)}</figcaption></figure>'

# --- circuits -------------------------------------------------------------------------------------------------------


def flow_html(lines):
    stages = []
    for line in lines:
        fields = [f.strip() for f in line.split(";")]
        stage = {"id": check(fields[0]) if not fields[0].startswith("!") else fields[0]}
        for field in fields[1:]:
            key, value = field.split("=", 1)
            stage[key] = value
        stages.append(stage)
    step, height, parts = 142, 74, []

    def ports(stage, key):
        names, _, side = stage.get(key, "").partition("@")
        return names.split(), side.strip()

    def at(names, k):
        return 240 + (k - (len(names) - 1) / 2) * 44
    for i, stage in enumerate(stages):
        y = 10 + i * step
        names, side = ports(stage, "out")
        if i + 1 < len(stages):
            below, _ = ports(stages[i + 1], "in")
            for k, port in enumerate(names):
                if port not in below:
                    errors.append(f"flow: {port} of {stage['id']} leads nowhere")
                    continue
                x1, x2, y1, y2 = at(names, k), at(below, below.index(port)), y + height, y + step
                wide = 9 if port in ("cable", "plug") else 5
                path = f'M{x1} {y1}C{x1} {y1 + 34} {x2} {y2 - 34} {x2} {y2}'
                parts.append(f'<path d="{path}" class="halo" stroke-width="{wide + 3}"/><path d="{path}" fill="none" stroke="{COLORS[port]}" stroke-width="{wide}"/>')
    for i, stage in enumerate(stages):
        y = 10 + i * step
        plain = stage["id"].startswith("!")
        name = stage["id"][1:] if plain else short(stage["id"])
        parts.append(f'<rect x="40" y="{y}" width="400" height="{height}" rx="6" class="bx"/>')
        x = 60 if plain else 112
        if not plain:
            parts.append(f'<image x="54" y="{y + 14}" width="46" height="46" href="{up()}icons/{stage["id"]}.svg"/>')
        note = stage.get("note", "")
        parts.append(f'<text x="{x}" y="{y + (34 if note else 43)}" class="nm">{esc(name)}</text>')
        if note:
            parts.append(f'<text x="{x}" y="{y + 55}" class="nt">{esc(note)}</text>')
        for key, edge, dy in (("in", y, -18), ("out", y + height, 26)):
            names, side = ports(stage, key)
            for k, port in enumerate(names):
                if port in ("cable", "plug"):
                    parts.append(f'<rect x="{at(names, k) - 26}" y="{edge - 9}" width="52" height="18" rx="4" fill="{COLORS[port]}" stroke="var(--line)"/>'
                                 f'<text x="{at(names, k)}" y="{edge + 5}" class="pl">{word(port)}</text>')
                else:
                    parts.append(screw(at(names, k), edge, port))
            if side:
                parts.append(f'<text x="316" y="{edge + dy}" class="sd">{(word("to" if key == "in" else "from") + " " + esc(side)).strip()}</text>')
    return f'<div class="flow"><svg viewBox="0 0 480 {len(stages) * step - step + height + (42 if "out" in stages[-1] else 34)}">{"".join(parts)}</svg></div>'

# --- Markdown -------------------------------------------------------------------------------------------------------


def slug(text):
    return re.sub(r"[^a-z0-9]+", "-", re.sub(r"<[^>]+>|\[\[|\]\]", "", text).lower()).strip("-")


def inline(text):
    text = esc(text, quote=False)
    text = re.sub(r"\[\[(\w+)(?:\|([^\]]+))?\]\]", lambda m: link(m[1], html.unescape(m[2]) if m[2] else None), text)
    text = re.sub(r"!\[([^\]]*)\]\(([^)]+)\)", lambda m: f'<figure class="shot"><img src="{up()}{m[2]}" alt="{m[1]}" loading="lazy"><figcaption>{m[1]}</figcaption></figure>', text)
    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', text)
    return re.sub(r"`([^`]+)`", r"<code>\1</code>", re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text))


def skeleton(source):
    """What a page and its translation have in common, block by block."""
    out, flow = [], False
    for line in filter(str.strip, source.splitlines()):
        if line.startswith("```"):
            flow = not flow
            out.append((line,))
        elif flow:
            fields = [f.strip() for f in line.split(";")]
            out.append(("flow", fields[0] if fields[0][0] != "!" else "!", *(f.split("@")[0].strip() for f in fields[1:] if f[:4] != "note")))
        elif line.startswith("@"):
            out.append((line,))
        else:
            kind = re.match(r"#+|[-|>]|\d+\.|!\[|", line)[0]
            targets = re.findall(r"\[\[(\w+)", line) + re.findall(r"\]\(([^)]+)\)", line)
            cells = re.sub(r"\[\[.*?\]\]", "", line).count("|") if kind == "|" else 0
            out.append((kind, cells, *sorted(targets)))
    return out


def compare(key, source, translated):
    theirs = skeleton(translated)
    for k, block in enumerate(skeleton(source)):
        if k >= len(theirs) or theirs[k] != block:
            errors.append(f"uk/{key}.md differs from {key}.md at block {k + 1}: {theirs[k] if k < len(theirs) else 'nothing'} instead of {block}")
            return
    if len(theirs) > len(skeleton(source)):
        errors.append(f"uk/{key}.md has more blocks than {key}.md")


def markdown(source, anchors):
    """@param anchors one for each heading: those of the English page, so that links work in both languages"""
    lines, out, i, heads = source.splitlines(), [], 0, []
    anchors = iter(anchors)
    while i < len(lines):
        line = lines[i]
        i += 1
        if not line.strip():
            continue
        if line.startswith("```flow"):
            end = lines.index("```", i)
            out.append(flow_html(lines[i:end]))
            i = end + 1
        elif line.startswith("#"):
            level = len(line) - len(line.lstrip("#"))
            text = line[level:].strip()
            anchor = next(anchors, "")
            if level > 1:
                heads.append((anchor, text))
            out.append(f'<h{level} id="{anchor}">{inline(text)}</h{level}>')
        elif line.startswith("@recipe"):
            out.append('<div class="cards">' + "".join(card(n) for n in line.split()[1:]).replace('href="#', 'href="recipes.html#') + "</div>")
        elif line.startswith("@device"):
            out.append('<div class="devs">' + "".join(device_html(n) for n in line.split()[1:]) + "</div>")
        elif line.startswith("@all-recipes"):
            out.append(all_recipes())
        elif line.startswith("|"):
            rows = [line]
            while i < len(lines) and lines[i].startswith("|"):
                rows.append(lines[i])
                i += 1
            cells = [[c.strip() for c in re.split(r"(?<!\\)\|(?![^\[]*\]\])", r.strip()[1:-1])] for r in rows if not re.fullmatch(r"[|\s:-]+", r)]
            head = "".join(f"<th>{inline(c)}</th>" for c in cells[0])
            body = "".join("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>" for r in cells[1:])
            out.append(f'<div class="tb"><table><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table></div>')
        elif re.match(r"- |\d+\. ", line):
            tag = "ul" if line.startswith("- ") else "ol"
            items = [line]
            while i < len(lines) and re.match(r"- |\d+\. ", lines[i]):
                items.append(lines[i])
                i += 1
            out.append(f"<{tag}>" + "".join(f"<li>{inline(re.sub(r'^(- |[0-9]+[.] )', '', t))}</li>" for t in items) + f"</{tag}>")
        elif line.startswith("> "):
            out.append(f'<p class="note">{inline(line[2:])}</p>')
        else:
            text = inline(line)
            out.append(text if text.startswith("<figure") else f"<p>{text}</p>")
    return "".join(out), heads


def build(template):
    """All pages in the present language."""
    out = OUT if lang == "en" else OUT / lang
    out.mkdir(exist_ok=True)
    index = []
    for k, (key, name) in enumerate(PAGES):
        english = (ROOT / f"site/pages/{key}.md").read_text("utf8")
        source = english
        if lang != "en":
            source = (ROOT / f"site/pages/{lang}/{key}.md").read_text("utf8")
            compare(key, english, source)
        body, heads = markdown(source, [slug(line.lstrip("# ")) for line in english.splitlines() if line.startswith("#")])
        index += [[word(name), f"{key}.html", ""]] + [[text, f"{key}.html#{anchor}", word(name)] for anchor, text in heads]
        nav = "".join(f'<a href="{p}.html"{" class=on aria-current=page" if p == key else ""}>{word(t)}</a>' for p, t in PAGES)
        following = f'<p class="next"><a href="{PAGES[k + 1][0]}.html">{word("Next")}: {word(PAGES[k + 1][1])}</a></p>' if k + 1 < len(PAGES) else ""
        guide = word("VoltCraft guide")
        page = re.sub(r"\{\{t:(.+?)\}\}", lambda m: word(m[1]), template)
        for mark, text in {"title": guide if key == "index" else f"{word(name)} · {guide}", "nav": nav, "version": VERSION, "lang": lang, "up": up(),
                           "english": f"{up()}{key}.html", "ukrainian": f"{'uk/' if lang == 'en' else ''}{key}.html",
                           "other": f"uk/{key}.html" if lang == "en" else f"../{key}.html", "body": body + following}.items():
            page = page.replace("{{" + mark + "}}", text)
        (out / f"{key}.html").write_text(page, "utf8")
    index += [[short(n) if lang != "en" else NAMES[n], f"recipes.html#{n}", word("Recipe") + ("" if lang == "en" else f" · {NAMES[n]}")]
              for n in NAMES if n != "wiring" and "creative" not in n]
    (out / "search.json").write_text(json.dumps(index, ensure_ascii=False), "utf8")


def main():
    global lang
    shutil.rmtree(OUT, ignore_errors=True)
    OUT.mkdir(parents=True)
    write_icons()
    shutil.copytree(ROOT / "docs/images", OUT / "images")
    for file in (ROOT / "site/assets").iterdir():
        shutil.copy(file, OUT)
    template = (ROOT / "site/template.html").read_text("utf8")
    for lang in ("en", "uk"):
        build(template)
    # Every link and picture has to lead somewhere.
    pages = {file.resolve(): file.read_text("utf8") for file in OUT.rglob("*.html")}
    ids = {file: set(re.findall(r' id="([^"]+)"', text)) for file, text in pages.items()}
    for file, text in pages.items():
        for ref in re.findall(r'(?:href|src)="([^"]+)"', text):
            if re.match(r"https?:|data:", ref):
                continue
            path, _, anchor = ref.partition("#")
            target = (file.parent / path).resolve() if path else file
            if not target.exists():
                errors.append(f"{file.relative_to(OUT)}: no file {ref}")
            elif anchor and anchor not in ids[target]:
                errors.append(f"{file.relative_to(OUT)}: no anchor {ref}")
    for error in sorted(set(errors)):
        print("error:", error, file=sys.stderr)
    print(f"{len(pages)} pages, {len(NAMES)} names, {sum(map(len, RECIPES.values()))} recipes -> {OUT}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
