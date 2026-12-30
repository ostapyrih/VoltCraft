"""Builds the player guide for GitHub Pages: python site/build.py -> build/site.

Pages are site/pages/*.md in a small dialect of Markdown. Names, pictures and recipes come from the mod itself.
  [[id]] or [[id|text]]   picture, name and link of a block or item
  @recipe id ...          recipes on the spot
  @device id ...          top view of a device with its terminals
  ```flow                 circuit, one device per line: id ; in=+ - @back ; out=L N @side ; note=text
Needs only the standard library.
"""
import base64
import html
import json
import re
import shutil
import sys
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
    return f'<img class="px" src="icons/{check(name)}.svg" width="{size}" height="{size}" alt="">'


def short(name):
    """Name without the figures in brackets."""
    return re.sub(r"\s*\(.*\)$", "", NAMES.get(name, name))


def link(name, text=None):
    return f'<a class="it" href="recipes.html#{name}">{picture(name)}{esc(text or short(name))}</a>'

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
    title = {"coals": "Coal or charcoal"}.get(name, name.replace("_", " ").capitalize())
    return f'<span class="slot mc" title="{esc(title)}">{esc(title)}{amount}</span>'


def recipe_html(name, kind, recipe):
    result = slot(recipe["result"], recipe["result"].get("count", 1))
    if kind == "smelting":
        return f'<div class="recipe"><div class="g1">{slot(recipe["ingredient"])}</div><i>furnace</i>{result}</div>'
    if kind == "crafting_shapeless":
        cells = "".join(slot(i) for i in recipe["ingredients"])
        return f'<div class="recipe"><div class="grid">{cells}</div><i>any order</i>{result}</div>'
    rows = [r.ljust(3) for r in recipe["pattern"]]
    cells = "".join('<span class="slot"></span>' if c == " " else slot(recipe["key"][c]) for r in rows for c in r)
    return f'<div class="recipe"><div class="grid">{cells}</div><i>&rarr;</i>{result}</div>'


def card(name, anchor=False):
    made = RECIPES.get(name)
    body = "".join(recipe_html(name, k, r) for k, r in made) if made else '<p class="dim">No recipe: found in the world or in creative mode.</p>'
    tag = f' id="{name}"' if anchor else ""
    return f'<section class="card"{tag} data-name="{esc(NAMES[check(name)].lower())}"><h4>{picture(name, 28)}{esc(NAMES[name])}</h4>{body}</section>'


def all_recipes():
    groups = [("Power and grid", [n for n in NAMES if f"block.voltcraft.{n}" in LANG and "ore_" not in n and n in RECIPES]),
              ("Wires, cells, parts and tools", [n for n in NAMES if f"item.voltcraft.{n}" in LANG and n in RECIPES]),
              ("Found in the world", [n for n in NAMES if n not in RECIPES and n != "wiring" and "creative" not in n])]
    out = ['<p><input id="filter" type="search" placeholder="Filter: inverter, wire, battery…" aria-label="Filter recipes"></p>']
    for title, names in groups:
        out.append(f'<h2 id="{slug(title)}">{title}</h2><div class="cards">' + "".join(card(n, True) for n in sorted(names, key=NAMES.get)) + "</div>")
    return "".join(out)

# --- terminals ------------------------------------------------------------------------------------------------------


COLORS = {"+": "#d63a2f", "-": "#30343b", "L": "#94562c", "N": "#2f74d0", "L1": "#94562c", "L2": "#30343b", "L3": "#8b929c",
          "E": "#5fa52a", "C": "#c98a2b", "FE": "#8a4fd0", "plug": "#c9ced6", "cable": "#c9ced6"}
BACK = {"back": ["+", "-"]}
IN_OUT = {"back": ["+", "-"], "front": ["+", "-"]}
AC_IN = {"back": ["L", "N"], "front": ["+", "-"]}
ACROSS = {"back": ["+"], "front": ["-"]}
INVERTER = {"back": ["+", "-"], "left": ["L", "N"]}
LINE = {"back": ["C"], "front": ["C"]}
# Sides as seen by the player who has just placed the block: its front looks at them. Screws from the left of whoever looks at that side.
DEVICES = {
    **{n: ACROSS for n in NAMES if n.startswith(("solar_panel", "battery_block", "battery_rack")) or n == "capacitor_bank"},
    **{n: IN_OUT for n in NAMES if n.startswith(("converter_dc", "charge_controller", "regulator"))},
    **{n: INVERTER for n in NAMES if n.startswith("inverter_")},
    "rectifier_bridge": AC_IN, "rectifier_active_synchronous": AC_IN,
    "rectifier_three_phase": {"back": ["L1", "L2", "L3", "N"], "front": ["+", "-"]},
    "transformer_ac_step_down": {"back": ["L", "N"], "front": ["L", "N"]}, "transformer_ac_step_up": {"back": ["L", "N"], "front": ["L", "N"]},
    "generator_hand_crank": BACK, "battery_charger": BACK, "battery_charger_mains": {"front": ["+", "-"]}, "generator_portable_inverter": {"back": ["L", "N"]},
    "generator_three_phase": {"back": ["L1", "L2", "L3", "N"]},
    "converter_eu": {"back": ["L", "N"], "front": ["FE"], "left": ["FE"]},
    "converter_fe": {"back": ["L", "N"], "left": ["FE"], "right": ["FE"]},
    "circuit_breaker": LINE, "residual_current_breaker": LINE, "fuse_box": LINE,
}
SOCKETS = {"generator_portable_inverter": 2, "generator_three_phase": 3, "inverter_square_wave": 1, "inverter_modified_sine": 2,
           "inverter_pure_sine": 2, "inverter_hybrid_ess": 3, "converter_fe": 2}


def screw(x, y, port):
    label = {"-": "−", "C": "", "FE": "FE"}.get(port, port)
    return (f'<circle cx="{x}" cy="{y}" r="13" fill="{COLORS[port]}" stroke="var(--line)" stroke-width="1.5"/>'
            f'<text x="{x}" y="{y + 5}" class="sc"{" fill=\"#111\"" if port in ("L3",) else ""}>{label}</text>')


def device_html(name):
    sides = DEVICES[check(name)]
    both = "back" in sides and ("front" in sides or "left" in sides) and sides not in (ACROSS, LINE)
    parts = ['<rect x="70" y="50" width="160" height="110" rx="6" class="bx"/>', f'<image x="120" y="75" width="60" height="60" href="icons/{name}.svg"/>']
    for side, ports in sides.items():
        n = len(ports)
        for k, port in enumerate(ports):
            offset = (k - (n - 1) / 2) * 34
            # Whoever looks at the back stands opposite the player, so left and right change places there.
            x, y = {"back": (150 - offset, 50), "front": (150 + offset, 160), "left": (70, 105 + offset), "right": (230, 105 + offset)}[side]
            parts.append(screw(x, y, port))
    into_grid = name == "converter_fe"
    word = lambda side: {"back": "output" if into_grid else "input", "front": "output", "left": "input" if into_grid else "output"}[side] if both else ""
    say = lambda side, text: text + (f": {word(side)}" if side in sides and word(side) else "")
    parts.append(f'<text x="150" y="24" class="lb">{say("back", "back")}</text>')
    socket = SOCKETS.get(name)
    front = f"{socket} socket{'s' if socket > 1 else ''} for plugs" if socket else say("front", "front")
    parts.append(f'<text x="150" y="194" class="lb">{front}</text><text x="150" y="215" class="you">▲ you stand here</text>')
    if "left" in sides:
        parts.append('<text x="26" y="100" class="lb">left</text><text x="26" y="118" class="lb">' + word("left") + '</text>')
    if "right" in sides:
        parts.append('<text x="272" y="100" class="lb">right</text><text x="272" y="118" class="lb">input</text>')
    return f'<figure class="dev"><svg viewBox="0 0 300 222" role="img" aria-label="Terminals of {esc(short(name))}">{"".join(parts)}</svg><figcaption>{link(name)}</figcaption></figure>'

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
            parts.append(f'<image x="54" y="{y + 14}" width="46" height="46" href="icons/{stage["id"]}.svg"/>')
        note = stage.get("note", "")
        parts.append(f'<text x="{x}" y="{y + (34 if note else 43)}" class="nm">{esc(name)}</text>')
        if note:
            parts.append(f'<text x="{x}" y="{y + 55}" class="nt">{esc(note)}</text>')
        for key, edge, dy in (("in", y, -18), ("out", y + height, 26)):
            names, side = ports(stage, key)
            for k, port in enumerate(names):
                if port in ("cable", "plug"):
                    parts.append(f'<rect x="{at(names, k) - 26}" y="{edge - 9}" width="52" height="18" rx="4" fill="{COLORS[port]}" stroke="var(--line)"/>'
                                 f'<text x="{at(names, k)}" y="{edge + 5}" class="pl">{port}</text>')
                else:
                    parts.append(screw(at(names, k), edge, port))
            if side:
                parts.append(f'<text x="316" y="{edge + dy}" class="sd">{"to" if key == "in" else "from"} {esc(side)}</text>')
    return f'<div class="flow"><svg viewBox="0 0 480 {len(stages) * step - step + height + 34}">{"".join(parts)}</svg></div>'

# --- Markdown -------------------------------------------------------------------------------------------------------


def slug(text):
    return re.sub(r"[^a-z0-9]+", "-", re.sub(r"<[^>]+>|\[\[|\]\]", "", text).lower()).strip("-")


def inline(text):
    text = esc(text, quote=False)
    text = re.sub(r"\[\[(\w+)(?:\|([^\]]+))?\]\]", lambda m: link(m[1], html.unescape(m[2]) if m[2] else None), text)
    text = re.sub(r"!\[([^\]]*)\]\(([^)]+)\)", r'<figure class="shot"><img src="\2" alt="\1" loading="lazy"><figcaption>\1</figcaption></figure>', text)
    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', text)
    return re.sub(r"`([^`]+)`", r"<code>\1</code>", re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text))


def markdown(source):
    lines, out, i, heads = source.splitlines(), [], 0, []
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
            if level > 1:
                heads.append((slug(text), text))
            out.append(f'<h{level} id="{slug(text)}">{inline(text)}</h{level}>')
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


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    OUT.mkdir(parents=True)
    write_icons()
    shutil.copytree(ROOT / "docs/images", OUT / "images")
    for file in (ROOT / "site/assets").iterdir():
        shutil.copy(file, OUT)
    template = (ROOT / "site/template.html").read_text("utf8")
    built, index = [], []
    for key, title in PAGES:
        body, heads = markdown((ROOT / f"site/pages/{key}.md").read_text("utf8"))
        index += [[title, f"{key}.html", ""]] + [[text, f"{key}.html#{anchor}", title] for anchor, text in heads]
        built.append((key, title, body))
    index += [[NAMES[n], f"recipes.html#{n}", "Recipe"] for n in NAMES if n != "wiring" and "creative" not in n]
    for k, (key, title, body) in enumerate(built):
        nav = "".join(f'<a href="{p}.html"{" class=on aria-current=page" if p == key else ""}>{t}</a>' for p, t in PAGES)
        following = f'<p class="next"><a href="{PAGES[k + 1][0]}.html">Next: {PAGES[k + 1][1]}</a></p>' if k + 1 < len(PAGES) else ""
        page = template.replace("{{title}}", "VoltCraft guide" if key == "index" else f"{title} · VoltCraft guide").replace("{{nav}}", nav)
        page = page.replace("{{version}}", VERSION).replace("{{body}}", body + following)
        (OUT / f"{key}.html").write_text(page, "utf8")
    (OUT / "search.json").write_text(json.dumps(index, ensure_ascii=False), "utf8")
    # Every link and picture has to lead somewhere.
    ids = {k: set(re.findall(r' id="([^"]+)"', (OUT / f"{k}.html").read_text("utf8"))) for k, _ in PAGES}
    for key, _ in PAGES:
        for ref in re.findall(r'(?:href|src)="([^"]+)"', (OUT / f"{key}.html").read_text("utf8")):
            if re.match(r"https?:|data:", ref):
                continue
            path, _, anchor = ref.partition("#")
            if path and not (OUT / path).exists():
                errors.append(f"{key}: no file {ref}")
            elif anchor and anchor not in ids[(path or key + ".html")[:-5]]:
                errors.append(f"{key}: no anchor {ref}")
    for error in sorted(set(errors)):
        print("error:", error, file=sys.stderr)
    print(f"{len(PAGES)} pages, {len(NAMES)} names, {sum(map(len, RECIPES.values()))} recipes -> {OUT}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
