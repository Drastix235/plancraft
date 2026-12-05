"""
Génère la bibliothèque intégrée de PlanCraft (fichiers .plan dans src/main/resources/assets/plancraft/library).

Convention : X = ouest -> est, Y = bas -> haut, Z = nord -> sud. La FAÇADE (porte) est côté sud (Z max) :
au placement, le mod tourne le plan pour que la façade regarde le joueur.

Lancer :  python tools/gen_library.py
"""
import json
import math
import os
import re
import shutil
import unicodedata

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "plancraft", "library")
KEYS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789#$%&*+-=?@^~!:;<>/|_"


class Plan:
    def __init__(self, name, category, description, ground=0):
        self.name, self.category, self.description, self.ground = name, category, description, ground
        self.blocks = {}

    def set(self, x, y, z, state):
        if state is None:
            self.blocks.pop((x, y, z), None)
        else:
            self.blocks[(x, y, z)] = state if ":" in state else "minecraft:" + state

    def fill(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, state)

    def walls(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    for y in range(y0, y1 + 1):
                        self.set(x, y, z, state)

    def get(self, x, y, z):
        return self.blocks.get((x, y, z))

    def save(self):
        if not self.blocks:
            raise ValueError(self.name)
        xs = [p[0] for p in self.blocks]; ys = [p[1] for p in self.blocks]; zs = [p[2] for p in self.blocks]
        mx, my, mz = min(xs), min(ys), min(zs)
        sx, sy, sz = max(xs) - mx + 1, max(ys) - my + 1, max(zs) - mz + 1
        states = sorted(set(self.blocks.values()))
        if len(states) > len(KEYS):
            raise ValueError("palette trop grande pour " + self.name)
        key = {s: KEYS[i] for i, s in enumerate(states)}
        layers = []
        for y in range(sy):
            rows = []
            for z in range(sz):
                row = "".join(key[self.blocks[(x + mx, y + my, z + mz)]] if (x + mx, y + my, z + mz) in self.blocks else "."
                              for x in range(sx))
                rows.append(row.rstrip("."))
            while rows and rows[-1] == "":
                rows.pop()
            layers.append(rows)
        data = {
            "name": self.name,
            "category": self.category,
            "description": self.description,
            "author": "PlanCraft",
            "groundLevel": self.ground - my,
            "palette": {key[s]: s for s in states},
            "layers": layers,
        }
        slug = unicodedata.normalize("NFKD", self.name).encode("ascii", "ignore").decode().lower()
        slug = re.sub(r"[^a-z0-9]+", "_", slug).strip("_")
        cat = unicodedata.normalize("NFKD", self.category).encode("ascii", "ignore").decode().lower().replace(" ", "_")
        folder = os.path.join(OUT, cat)
        os.makedirs(folder, exist_ok=True)
        with open(os.path.join(folder, slug + ".plan"), "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
        return len(self.blocks)


PLANS = []


def plan(fn):
    PLANS.append(fn)
    return fn


def stairs(mat, facing, half="bottom"):
    return f"{mat}_stairs[facing={facing},half={half}]"


# =====================================================================================================  MAISONS

def gable_house(p, w, d, wall_h, floor, wall, corner, roof, window, door, interior=True, ox=0, oz=0):
    """Maison à pignons : murs de x=0..w-1, z=1..d (z=0 et z=d+1 = débord de toit). Toit le long de X."""
    zs, zn = oz + d, oz + 1  # mur sud / nord
    p.fill(ox, 0, zn, ox + w - 1, 0, zs, floor)
    for y in range(1, wall_h + 1):
        for x in range(ox, ox + w):
            for z in range(zn, zs + 1):
                edge_x = x in (ox, ox + w - 1)
                edge_z = z in (zn, zs)
                if edge_x and edge_z:
                    p.set(x, y, z, f"{corner}[axis=y]")
                elif edge_x or edge_z:
                    p.set(x, y, z, wall)
    # fenêtres
    for x in range(ox + 2, ox + w - 2, 3):
        for z in (zn, zs):
            for y in range(2, min(wall_h, 3) + 1):
                p.set(x, y, z, window)
    for z in range(zn + 2, zs - 1, 3):
        for x in (ox, ox + w - 1):
            for y in range(2, min(wall_h, 3) + 1):
                p.set(x, y, z, window)
    # porte (façade sud)
    dx = ox + w // 2
    p.set(dx, 1, zs, f"{door}_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(dx, 2, zs, f"{door}_door[facing=north,half=upper,hinge=left,open=false]")
    for y in range(3, wall_h + 1):
        p.set(dx, y, zs, wall)
    p.set(dx, 3 if wall_h >= 4 else wall_h, zs + 1, None)
    # toit à deux pans
    y = wall_h + 1
    k = 0
    while True:
        zn_k, zs_k = oz + k, oz + d + 1 - k
        if zn_k > zs_k:
            break
        if zn_k == zs_k:
            for x in range(ox - 1, ox + w + 1):
                p.set(x, y, zn_k, f"{roof}_slab[type=bottom]")
            break
        for x in range(ox - 1, ox + w + 1):
            p.set(x, y, zs_k, stairs(roof, "north"))
            p.set(x, y, zn_k, stairs(roof, "south"))
        for z in range(zn_k + 1, zs_k):
            if zn <= z <= zs:
                p.set(ox, y, z, wall)
                p.set(ox + w - 1, y, z, wall)
        y += 1
        k += 1
    if interior:
        p.set(ox + 1, 1, zn + 1, "red_bed[facing=north,part=head]")
        p.set(ox + 1, 1, zn + 2, "red_bed[facing=north,part=foot]")
        p.set(ox + w - 2, 1, zn + 1, "crafting_table")
        p.set(ox + w - 3, 1, zn + 1, "furnace[facing=south]")
        p.set(ox + w - 2, 1, zn + 2, "barrel[facing=up]")
        p.set(dx, wall_h, zn + 1, "wall_torch[facing=south]" if wall_h >= 3 else None)
        p.set(ox + 1, 1, zs - 1, "potted_poppy")
    p.set(dx - 1, 2, zs + 1, "wall_torch[facing=south]")
    p.set(dx + 1, 2, zs + 1, "wall_torch[facing=south]")


@plan
def cabane():
    p = Plan("Cabane du survivant", "Maisons", "Petite cabane en bois pour la première nuit : lit, établi, four et tonneau.", ground=1)
    gable_house(p, 7, 5, 3, "cobblestone", "oak_planks", "oak_log", "oak", "glass_pane", "oak")
    return p


@plan
def maison_village():
    p = Plan("Maison de village", "Maisons", "Maison à colombages en chêne avec toit en épicéa, fenêtres et intérieur meublé.", ground=1)
    gable_house(p, 9, 7, 4, "spruce_planks", "oak_planks", "spruce_log", "spruce", "glass_pane", "spruce")
    return p


@plan
def chalet_pierre():
    p = Plan("Chalet en pierre", "Maisons", "Chalet robuste en briques de pierre et chêne noir, idéal en montagne.", ground=1)
    gable_house(p, 11, 7, 4, "polished_andesite", "stone_bricks", "dark_oak_log", "dark_oak", "glass_pane", "dark_oak")
    return p


@plan
def maison_bouleau():
    p = Plan("Maison en bouleau", "Maisons", "Maison claire en bouleau, toit en briques et vitres blanches.", ground=1)
    gable_house(p, 9, 7, 4, "birch_planks", "birch_planks", "stripped_birch_log", "brick", "white_stained_glass_pane", "birch")
    return p


@plan
def longere():
    p = Plan("Grande longère", "Maisons", "Longue maison de campagne en pierre et épicéa, avec beaucoup de place à l'intérieur.", ground=1)
    gable_house(p, 17, 7, 4, "spruce_planks", "cobblestone", "spruce_log", "deepslate_tile", "glass_pane", "spruce")
    return p


@plan
def maison_moderne():
    p = Plan("Maison moderne", "Maisons", "Villa à deux étages en quartz et béton blanc avec de grandes baies vitrées et un toit-terrasse.", ground=1)
    w, d = 13, 9
    p.fill(0, 0, 0, w - 1, 0, d - 1, "smooth_stone")
    for floor in (0, 1):
        base = floor * 4
        p.walls(0, base + 1, 0, w - 1, base + 3, d - 1, "white_concrete")
        p.fill(0, base + 4, 0, w - 1, base + 4, d - 1, "smooth_quartz")
        # baies vitrées
        p.fill(2, base + 1, d - 1, w - 3, base + 3, d - 1, "glass")
        p.fill(2, base + 2, 0, w - 3, base + 3, 0, "glass")
        p.fill(0, base + 2, 2, 0, base + 3, d - 3, "glass")
        p.fill(w - 1, base + 2, 2, w - 1, base + 3, d - 3, "glass")
    p.fill(1, 1, d - 1, 1, 2, d - 1, "white_concrete")
    p.set(1, 1, d - 1, "iron_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(1, 2, d - 1, "iron_door[facing=north,half=upper,hinge=left,open=false]")
    p.set(1, 1, d, "stone_pressure_plate")
    p.set(2, 2, d, None)
    # escalier intérieur
    for i in range(4):
        p.set(w - 2, 1 + i, 1 + i, "quartz_stairs[facing=south,half=bottom]")
    p.fill(w - 2, 4, 1, w - 2, 4, 4, None)
    # garde-corps du toit
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z in (0, d - 1):
                p.set(x, 9, z, "white_stained_glass_pane")
    p.set(3, 4, 3, "sea_lantern"); p.set(w - 4, 4, 5, "sea_lantern")
    p.set(3, 8, 3, "sea_lantern"); p.set(w - 4, 8, 5, "sea_lantern")
    return p


@plan
def maison_desert():
    p = Plan("Maison du désert", "Maisons", "Maison en grès à toit plat avec terrasse, parfaite dans les biomes chauds.", ground=1)
    w, d, h = 9, 9, 4
    p.fill(0, 0, 0, w - 1, 0, d - 1, "smooth_sandstone")
    p.walls(0, 1, 0, w - 1, h, d - 1, "sandstone")
    for x in (0, w - 1):
        for z in (0, d - 1):
            p.fill(x, 1, z, x, h, z, "cut_sandstone")
    p.fill(0, h + 1, 0, w - 1, h + 1, d - 1, "smooth_sandstone")
    for x in range(w):
        for z in range(d):
            if (x in (0, w - 1) or z in (0, d - 1)) and (x + z) % 2 == 0:
                p.set(x, h + 2, z, "sandstone_wall")
    for x in (2, w - 3):
        p.set(x, 2, 0, "glass_pane"); p.set(x, 2, d - 1, "glass_pane")
    for z in (2, d - 3):
        p.set(0, 2, z, "glass_pane"); p.set(w - 1, 2, z, "glass_pane")
    p.set(w // 2, 1, d - 1, "acacia_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(w // 2, 2, d - 1, "acacia_door[facing=north,half=upper,hinge=left,open=false]")
    p.set(w // 2, 3, d - 1, "chiseled_sandstone")
    p.set(1, 1, 1, "orange_bed[facing=north,part=head]"); p.set(1, 1, 2, "orange_bed[facing=north,part=foot]")
    p.set(w - 2, 1, 1, "crafting_table"); p.set(w - 2, 1, 2, "barrel[facing=up]")
    p.set(w // 2, h, d // 2, "lantern[hanging=true]")
    p.set(w // 2 - 1, 2, d, "wall_torch[facing=south]"); p.set(w // 2 + 1, 2, d, "wall_torch[facing=south]")
    return p


@plan
def igloo():
    p = Plan("Igloo", "Maisons", "Dôme de neige avec entrée, lit et poêle. Pour les biomes enneigés.", ground=1)
    r = 4.6
    c = 5
    p.fill(1, 0, 1, 9, 0, 9, "snow_block")
    for x in range(11):
        for z in range(11):
            for y in range(0, 6):
                d2 = (x - c) ** 2 + (z - c) ** 2 + (y * 1.15) ** 2
                if (r - 1) ** 2 < d2 <= r ** 2 and y >= 1:
                    p.set(x, y, z, "snow_block")
                elif d2 <= (r - 1) ** 2 and y >= 1:
                    p.set(x, y, z, None)
    for y in (1, 2):
        p.set(c, y, 9, None); p.set(c, y, 10, None)
    p.set(c - 1, 1, 10, "snow_block"); p.set(c + 1, 1, 10, "snow_block"); p.set(c - 1, 2, 10, "snow_block"); p.set(c + 1, 2, 10, "snow_block")
    p.set(c - 1, 3, 10, "snow_block"); p.set(c, 3, 10, "snow_block"); p.set(c + 1, 3, 10, "snow_block")
    p.set(c, 0, 10, "snow_block")
    p.set(3, 1, 3, "white_bed[facing=north,part=head]"); p.set(3, 1, 4, "white_bed[facing=north,part=foot]")
    p.set(7, 1, 3, "furnace[facing=south]"); p.set(7, 1, 4, "crafting_table")
    p.set(c, 1, 5, "white_carpet"); p.set(c, 4, 5, "lantern[hanging=true]")
    p.set(c - 1, 1, 6, "white_carpet"); p.set(c + 1, 1, 6, "white_carpet")
    return p


# =====================================================================================================  TOURS

def circle(r, cx, cz):
    for x in range(int(cx - r - 1), int(cx + r + 2)):
        for z in range(int(cz - r - 1), int(cz + r + 2)):
            yield x, z, math.hypot(x - cx, z - cz)


@plan
def tour_guet():
    p = Plan("Tour de guet", "Tours", "Tour en bois de 15 blocs avec échelle intérieure et plateforme d'observation.", ground=1)
    n = 5
    p.fill(0, 0, 0, n - 1, 0, n - 1, "cobblestone")
    for y in range(1, 13):
        for x, z in ((0, 0), (0, n - 1), (n - 1, 0), (n - 1, n - 1)):
            p.set(x, y, z, "spruce_log[axis=y]")
        if y % 4 == 0:
            for i in range(1, n - 1):
                p.set(i, y, 0, "spruce_planks"); p.set(i, y, n - 1, "spruce_planks")
                p.set(0, y, i, "spruce_planks"); p.set(n - 1, y, i, "spruce_planks")
        p.set(2, y, 1, "spruce_planks")
        p.set(2, y, 2, "ladder[facing=south]")
    p.fill(-1, 13, -1, n, 13, n, "spruce_planks")
    p.set(2, 13, 2, "spruce_trapdoor[facing=south,half=top,open=false]")
    for x in range(-1, n + 1):
        for z in range(-1, n + 1):
            if x in (-1, n) or z in (-1, n):
                p.set(x, 14, z, "spruce_fence")
    for x, z in ((-1, -1), (-1, n), (n, -1), (n, n)):
        p.fill(x, 14, z, x, 16, z, "spruce_fence")
    for k in range(4):
        for x in range(-1 + k, n + 1 - k):
            for z in range(-1 + k, n + 1 - k):
                if x in (-1 + k, n - k) or z in (-1 + k, n - k):
                    p.set(x, 17 + k, z, "spruce_planks" if k < 3 else "spruce_slab[type=bottom]")
    p.set(2, 15, 2, "lantern[hanging=false]")
    return p


@plan
def phare():
    p = Plan("Phare", "Tours", "Phare rayé rouge et blanc de 24 blocs avec salle de lumière vitrée au sommet.", ground=1)
    c, r = 4, 3.6
    for x, z, d in circle(r, c, c):
        if d <= r:
            p.set(x, 0, z, "stone_bricks")
    for y in range(1, 19):
        mat = "red_concrete" if (y // 3) % 2 else "white_concrete"
        for x, z, d in circle(r, c, c):
            if r - 1 < d <= r:
                p.set(x, y, z, mat)
        p.set(c, y, c, "ladder[facing=south]" if y < 18 else None)
        p.set(c, y, c - 1, "white_concrete")
    p.set(c, 1, int(c + r), "oak_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(c, 2, int(c + r), "oak_door[facing=north,half=upper,hinge=left,open=false]")
    for x, z, d in circle(r + 1, c, c):
        if d <= r + 1:
            p.set(x, 19, z, "stone_brick_slab[type=bottom]")
        if r < d <= r + 1:
            p.set(x, 20, z, "iron_bars")
    p.set(c, 19, c, "oak_trapdoor[facing=south,half=bottom,open=false]")
    for y in range(20, 23):
        for x, z, d in circle(2.2, c, c):
            if 1.2 < d <= 2.2:
                p.set(x, y, z, "glass")
    p.set(c, 21, c, "sea_lantern")
    p.set(c, 20, c, "glowstone")
    for x, z, d in circle(2.6, c, c):
        if d <= 2.6:
            p.set(x, 23, z, "red_concrete")
    for x, z, d in circle(1.5, c, c):
        if d <= 1.5:
            p.set(x, 24, z, "red_concrete")
    p.set(c, 25, c, "lightning_rod[facing=up]")
    return p


@plan
def tour_chateau():
    p = Plan("Tour de château", "Tours", "Tour ronde en briques de pierre avec meurtrières, escalier et créneaux.", ground=1)
    c, r = 5, 4.6
    for x, z, d in circle(r, c, c):
        if d <= r:
            p.set(x, 0, z, "stone_bricks")
    for y in range(1, 16):
        for x, z, d in circle(r, c, c):
            if r - 1.1 < d <= r:
                p.set(x, y, z, "mossy_stone_bricks" if (x * 7 + y * 3 + z * 5) % 9 == 0 else "stone_bricks")
        if y % 5 == 0:
            for x, z, d in circle(r, c, c):
                if d <= r - 1.1:
                    p.set(x, y, z, "spruce_planks")
            p.set(c + 1, y, c, None); p.set(c + 2, y, c, None)
    for y in range(1, 16):
        p.set(c, y, c, "stone_bricks")
    # escalier en colimaçon autour du pilier
    ring = [(1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1)]
    facings = ["south", "west", "west", "north", "north", "east", "east", "south"]
    for y in range(1, 16):
        i = (y - 1) % 8
        dx, dz = ring[i]
        if y % 5 == 0:
            continue
        p.set(c + dx, y, c + dz, stairs("stone_brick", facings[i]))
    for y in (4, 9, 13):
        for x, z in ((c, int(c - r)), (c, int(c + r)), (int(c - r), c), (int(c + r), c)):
            p.set(x, y, z, None)
    p.set(c, 1, int(c + r), "spruce_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(c, 2, int(c + r), "spruce_door[facing=north,half=upper,hinge=left,open=false]")
    for x, z, d in circle(r + 1, c, c):
        if d <= r + 1:
            p.set(x, 16, z, "stone_bricks")
        if r < d <= r + 1 and (x + z) % 2 == 0:
            p.set(x, 17, z, "stone_bricks")
            p.set(x, 18, z, "stone_brick_slab[type=bottom]")
    p.set(c, 16, c, "spruce_trapdoor[facing=south,half=top,open=false]")
    return p


@plan
def tour_mage():
    p = Plan("Tour de mage", "Tours", "Tour élancée en ardoise des abîmes coiffée d'un toit pointu violet.", ground=1)
    c, r = 4, 3.4
    for x, z, d in circle(r, c, c):
        if d <= r:
            p.set(x, 0, z, "polished_deepslate")
    for y in range(1, 17):
        for x, z, d in circle(r, c, c):
            if r - 1 < d <= r:
                p.set(x, y, z, "deepslate_bricks" if y % 6 else "polished_deepslate")
        p.set(c, y, c - 2, "ladder[facing=south]")
    for y in (5, 10, 15):
        for x, z, d in circle(r, c, c):
            if d <= r - 1:
                p.set(x, y, z, "dark_oak_planks")
        p.set(c, y, c - 2, "ladder[facing=south]")
    for y in (3, 8, 13):
        p.set(int(c + r), y, c, "purple_stained_glass_pane"); p.set(int(c - r), y, c, "purple_stained_glass_pane")
    p.set(c, 1, int(c + r), "dark_oak_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(c, 2, int(c + r), "dark_oak_door[facing=north,half=upper,hinge=left,open=false]")
    rr = r + 1.2
    y = 17
    while rr > 0.3:
        for x, z, d in circle(rr, c, c):
            if max(rr - 1.3, -1) < d <= rr:
                p.set(x, y, z, "purple_terracotta")
        rr -= 0.55
        y += 1
    p.set(c, y, c, "end_rod[facing=up]")
    p.set(c + 1, 6, c + 1, "enchanting_table"); p.set(c - 1, 6, c + 1, "bookshelf"); p.set(c + 1, 6, c, "bookshelf")
    p.set(c, 11, c, "brewing_stand"); p.set(c - 1, 11, c + 1, "cauldron")
    return p


# =====================================================================================================  FERMES

@plan
def champ_ble():
    p = Plan("Champ de blé", "Fermes", "Champ 9×9 irrigué par une source centrale, bordé de bûches. 80 graines de blé.", ground=1)
    p.walls(0, 0, 0, 10, 0, 10, "oak_log[axis=x]")
    for z in (0, 10):
        p.fill(0, 0, z, 10, 0, z, "oak_log[axis=x]")
    for x in (0, 10):
        p.fill(x, 0, 1, x, 0, 9, "oak_log[axis=z]")
    p.fill(1, 0, 1, 9, 0, 9, "farmland[moisture=7]")
    p.fill(1, 1, 1, 9, 1, 9, "wheat[age=0]")
    p.set(5, 0, 5, "water"); p.set(5, 1, 5, "oak_slab[type=bottom]")
    for x, z in ((0, 0), (0, 10), (10, 0), (10, 10)):
        p.set(x, 1, z, "oak_fence"); p.set(x, 2, z, "lantern[hanging=false]")
    return p


@plan
def ferme_cannes():
    p = Plan("Ferme à canne à sucre", "Fermes", "Rangées de sable et de canaux d'eau : la canne à sucre pousse toute seule.", ground=1)
    w = 11
    for z in range(9):
        mat = "water" if z % 3 == 1 else "sand"
        p.fill(0, 0, z, w - 1, 0, z, mat)
        if mat == "sand":
            p.fill(0, 1, z, w - 1, 1, z, "sugar_cane[age=0]")
    p.walls(-1, 0, -1, w, 0, 9, "stone_bricks")
    p.walls(-1, 1, -1, w, 1, 9, "stone_brick_wall")
    p.set(w // 2, 1, 9, None)
    return p


@plan
def ferme_citrouilles():
    p = Plan("Ferme à citrouilles et pastèques", "Fermes", "Tiges sur terre labourée, emplacements de terre pour les fruits, et eau au milieu.", ground=1)
    w = 11
    for z in range(7):
        if z == 3:
            p.fill(0, 0, z, w - 1, 0, z, "water")
        elif z in (2, 4):
            p.fill(0, 0, z, w - 1, 0, z, "farmland[moisture=7]")
            stem = "pumpkin_stem[age=0]" if z == 2 else "melon_stem[age=0]"
            p.fill(0, 1, z, w - 1, 1, z, stem)
        else:
            p.fill(0, 0, z, w - 1, 0, z, "dirt")
    p.walls(-1, 0, -1, w, 0, 7, "cobblestone")
    p.set(w // 2, 1, 3, "lantern[hanging=false]")
    p.set(w // 2, 0, 3, "cobblestone")
    return p


@plan
def potager():
    p = Plan("Potager", "Fermes", "Quatre parcelles : carottes, pommes de terre, betteraves et blé, avec chemin central.", ground=1)
    crops = ["carrots[age=0]", "potatoes[age=0]", "beetroots[age=0]", "wheat[age=0]"]
    p.fill(0, 0, 0, 12, 0, 12, "dirt_path")
    quad = [(0, 0), (7, 0), (0, 7), (7, 7)]
    for (qx, qz), crop in zip(quad, crops):
        p.walls(qx, 0, qz, qx + 5, 0, qz + 5, "spruce_log[axis=y]")
        p.fill(qx + 1, 0, qz + 1, qx + 4, 0, qz + 4, "farmland[moisture=7]")
        p.fill(qx + 1, 1, qz + 1, qx + 4, 1, qz + 4, crop)
        p.set(qx + 2, 0, qz + 2, "water"); p.set(qx + 2, 1, qz + 2, "spruce_slab[type=bottom]")
    p.set(6, 1, 6, "composter[level=0]")
    p.set(6, 1, 0, "lantern[hanging=false]")
    p.set(6, 1, 12, "lantern[hanging=false]")
    return p


@plan
def enclos():
    p = Plan("Enclos à animaux", "Fermes", "Enclos clôturé 11×9 avec portillon, abreuvoir, mangeoire de foin et abri.", ground=1)
    w, d = 11, 9
    p.fill(0, 0, 0, w - 1, 0, d - 1, "grass_block[snowy=false]")
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z in (0, d - 1):
                p.set(x, 1, z, "oak_fence")
    p.set(w // 2, 1, d - 1, "oak_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
    p.set(1, 1, 1, "hay_block[axis=y]"); p.set(2, 1, 1, "hay_block[axis=y]")
    p.set(w - 2, 1, 1, "water_cauldron[level=3]")
    for x in range(1, 5):
        for z in range(1, 3):
            p.set(x, 4, z, "oak_slab[type=bottom]")
    for x, z in ((1, 3), (4, 3)):
        p.fill(x, 1, z, x, 3, z, "oak_fence")
    for x, z in ((0, 0), (w - 1, 0), (0, d - 1), (w - 1, d - 1)):
        p.set(x, 2, z, "torch")
    return p


# =====================================================================================================  UTILITAIRES

@plan
def portail_nether():
    p = Plan("Portail du Nether", "Utilitaires", "Cadre d'obsidienne 4×5 (taille minimale). Allume-le avec un briquet.", ground=0)
    for x in range(4):
        p.set(x, 0, 0, "obsidian"); p.set(x, 4, 0, "obsidian")
    for y in range(1, 4):
        p.set(0, y, 0, "obsidian"); p.set(3, y, 0, "obsidian")
    return p


@plan
def portail_nether_deco():
    p = Plan("Portail du Nether décoré", "Utilitaires", "Portail entouré de pierre noire, de chaînes et de lanternes des âmes.", ground=1)
    p.fill(-2, 0, -1, 5, 0, 1, "polished_blackstone_bricks")
    for x in range(4):
        p.set(x, 1, 0, "obsidian"); p.set(x, 5, 0, "obsidian")
    for y in range(2, 5):
        p.set(0, y, 0, "obsidian"); p.set(3, y, 0, "obsidian")
    for x in (-1, 4):
        p.fill(x, 1, 0, x, 5, 0, "polished_blackstone")
        p.set(x, 6, 0, "polished_blackstone_slab[type=bottom]")
        p.set(x, 1, 1, "soul_lantern[hanging=false]")
    p.fill(-1, 6, 0, 4, 6, 0, "polished_blackstone_brick_slab[type=bottom]")
    p.set(0, 1, 1, "polished_blackstone_stairs[facing=north,half=bottom]")
    p.set(3, 1, 1, "polished_blackstone_stairs[facing=north,half=bottom]")
    return p


@plan
def table_enchantement():
    p = Plan("Table d'enchantement niveau 30", "Utilitaires", "Table entourée des 15 bibliothèques nécessaires au niveau maximum, avec une entrée.", ground=1)
    p.fill(0, 0, 0, 4, 0, 4, "polished_andesite")
    for x in range(5):
        for z in range(5):
            if x in (0, 4) or z in (0, 4):
                if not (x == 2 and z == 4):
                    p.set(x, 1, z, "bookshelf")
    p.set(2, 1, 2, "enchanting_table")
    for x, z in ((0, 0), (4, 0), (0, 4), (4, 4)):
        p.set(x, 2, z, "lantern[hanging=false]")
    p.set(2, 0, 2, "lapis_block")
    return p


def beacon(level):
    p = Plan(f"Balise niveau {level}", "Utilitaires",
             f"Pyramide de {sum((2 * i + 1) ** 2 for i in range(1, level + 1))} blocs de fer surmontée d'une balise (niveau {level}).", ground=1)
    n = level
    for l in range(n):
        s = n - l
        p.fill(n - s, l, n - s, n + s, l, n + s, "iron_block")
    p.set(n, n, n, "beacon")
    return p


for _lvl in (1, 2, 3, 4):
    PLANS.append(lambda lvl=_lvl: beacon(lvl))


@plan
def atelier():
    p = Plan("Atelier complet", "Utilitaires", "Tous les blocs de métier alignés sous un auvent : four, haut fourneau, enclume, tailleur...", ground=1)
    w = 11
    p.fill(0, 0, 0, w - 1, 0, 4, "spruce_planks")
    p.fill(0, 1, 0, w - 1, 3, 0, "cobblestone")
    row = ["crafting_table", "furnace[facing=south]", "blast_furnace[facing=south]", "smoker[facing=south]",
           "anvil[facing=east]", "smithing_table", "stonecutter[facing=south]", "grindstone[face=floor,facing=south]",
           "loom[facing=south]", "cartography_table", "fletching_table"]
    for x, b in enumerate(row):
        p.set(x, 1, 1, b)
    for x in (0, w - 1):
        p.fill(x, 1, 4, x, 3, 4, "spruce_log[axis=y]")
    for x in range(-1, w + 1):
        p.set(x, 4, 0, stairs("spruce", "south", "bottom"))
        for z in range(1, 4):
            p.set(x, 4, z, "spruce_slab[type=bottom]")
        p.set(x, 4, 4, stairs("spruce", "north", "bottom"))
    for x in (2, 5, 8):
        p.set(x, 3, 2, "lantern[hanging=true]")
    p.set(1, 1, 3, "barrel[facing=up]"); p.set(w - 2, 1, 3, "barrel[facing=up]")
    return p


@plan
def salle_stockage():
    p = Plan("Salle de stockage", "Utilitaires", "Pièce fermée 11×7 avec 40 tonneaux le long des murs et un éclairage complet.", ground=1)
    w, d, h = 11, 9, 4
    p.fill(0, 0, 0, w - 1, 0, d - 1, "polished_andesite")
    p.walls(0, 1, 0, w - 1, h, d - 1, "stone_bricks")
    p.fill(0, h + 1, 0, w - 1, h + 1, d - 1, "stone_brick_slab[type=bottom]")
    for y in (1, 2):
        for x in range(1, w - 1):
            p.set(x, y, 1, "barrel[facing=south]")
        for z in range(2, d - 2):
            p.set(1, y, z, "barrel[facing=east]"); p.set(w - 2, y, z, "barrel[facing=west]")
    p.set(w // 2, 1, d - 1, "spruce_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(w // 2, 2, d - 1, "spruce_door[facing=north,half=upper,hinge=left,open=false]")
    for x in (3, w - 4):
        p.set(x, h, d // 2, "lantern[hanging=true]")
    p.set(w // 2, 1, d // 2, "crafting_table")
    return p


@plan
def poste_alchimie():
    p = Plan("Poste d'alchimie", "Utilitaires", "Petit coin de brassage : alambic, chaudron, tonneau et étagère.", ground=1)
    p.fill(0, 0, 0, 4, 0, 2, "polished_deepslate")
    p.fill(0, 1, 0, 4, 1, 0, "bookshelf")
    p.set(1, 1, 1, "brewing_stand"); p.set(2, 1, 1, "water_cauldron[level=3]"); p.set(3, 1, 1, "barrel[facing=up]")
    p.set(0, 2, 0, "lantern[hanging=false]"); p.set(4, 2, 0, "lantern[hanging=false]")
    p.set(2, 2, 0, "potted_red_mushroom")
    return p


# =====================================================================================================  STRUCTURES

@plan
def puits():
    p = Plan("Puits", "Structures", "Puits de village en pierre avec toit en bois et seau d'eau infini.", ground=1)
    p.fill(0, 0, 0, 4, 0, 4, "cobblestone")
    p.fill(1, 0, 1, 3, 0, 3, "water")
    p.set(2, 0, 2, "water")
    p.walls(0, 1, 0, 4, 1, 4, "cobblestone")
    for x, z in ((0, 0), (4, 0), (0, 4), (4, 4)):
        p.fill(x, 2, z, x, 3, z, "oak_fence")
    for k, y in ((0, 4), (1, 5)):
        p.walls(k, y, k, 4 - k, y, 4 - k, "oak_slab[type=bottom]" if k == 1 else "oak_planks")
    p.set(2, 5, 2, "oak_slab[type=bottom]")
    p.set(2, 3, 2, "oak_fence")
    p.set(2, 4, 2, "oak_planks")
    return p


@plan
def fontaine():
    p = Plan("Fontaine", "Structures", "Fontaine de place de village : bassin octogonal et jet d'eau central.", ground=1)
    c = 4
    for x, z, d in circle(4.4, c, c):
        if d <= 4.4:
            p.set(x, 0, z, "stone_bricks")
        if 3.4 < d <= 4.4:
            p.set(x, 1, z, "stone_bricks")
        elif d <= 3.4:
            p.set(x, 1, z, "water")
    for y in range(1, 5):
        p.set(c, y, c, "chiseled_stone_bricks" if y == 4 else "stone_brick_wall")
    p.set(c, 4, c, "chiseled_stone_bricks")
    p.set(c, 5, c, "water")
    for x, z in ((c - 1, c), (c + 1, c), (c, c - 1), (c, c + 1)):
        p.set(x, 4, z, "stone_brick_slab[type=bottom]")
    return p


@plan
def pont():
    p = Plan("Pont en pierre", "Structures", "Pont voûté de 17 blocs avec parapets et lanternes, pour enjamber une rivière.", ground=1)
    L, W = 17, 5
    mid = L // 2
    for x in range(L):
        h = int(round(2.2 - 2.2 * ((x - mid) / mid) ** 2))
        for z in range(W):
            p.set(x, h, z, "stone_bricks")
            p.set(x, h - 1, z, "stone_bricks") if h > 0 else None
        for z in (0, W - 1):
            p.set(x, h + 1, z, "stone_brick_wall")
        # voûte
        arch_top = h - 1
        for y in range(-3, arch_top - 1):
            if abs(x - mid) > 5:
                for z in range(W):
                    p.set(x, y, z, "stone_bricks")
    for x in (2, mid, L - 3):
        h = int(round(2.2 - 2.2 * ((x - mid) / mid) ** 2))
        for z in (0, W - 1):
            p.set(x, h + 2, z, "lantern[hanging=false]")
    return p


@plan
def mur_chateau():
    p = Plan("Rempart de château", "Structures", "Section de rempart 15 blocs avec chemin de ronde, créneaux et deux tourelles.", ground=1)
    L = 15
    p.fill(0, 0, 0, L - 1, 7, 2, "stone_bricks")
    p.fill(0, 7, 1, L - 1, 7, 1, "stone_bricks")
    p.fill(0, 8, 0, L - 1, 8, 0, "stone_bricks")
    p.fill(0, 8, 2, L - 1, 8, 2, "stone_bricks")
    for x in range(L):
        if x % 2 == 0:
            p.set(x, 9, 0, "stone_bricks"); p.set(x, 9, 2, "stone_bricks")
    for x0 in (0, L - 3):
        p.fill(x0, 0, -1, x0 + 2, 10, 3, "stone_bricks")
        p.fill(x0 + 1, 1, 0, x0 + 1, 10, 2, None)
        p.fill(x0 + 1, 1, 1, x0 + 1, 10, 1, "ladder[facing=north]")
        p.set(x0 + 1, 0, 0, "stone_bricks")
        p.fill(x0 + 1, 1, 0, x0 + 1, 10, 0, "stone_bricks")
        for x in range(x0, x0 + 3):
            for z in (-1, 3):
                if (x + z) % 2 == 0:
                    p.set(x, 11, z, "stone_bricks")
    p.set(1, 1, 3, "spruce_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(1, 2, 3, "spruce_door[facing=north,half=upper,hinge=left,open=false]")
    p.set(L - 2, 1, 3, "spruce_door[facing=north,half=lower,hinge=left,open=false]")
    p.set(L - 2, 2, 3, "spruce_door[facing=north,half=upper,hinge=left,open=false]")
    for x in range(3, L - 3, 3):
        p.set(x, 5, 3, "wall_torch[facing=south]")
    return p


@plan
def pyramide():
    p = Plan("Pyramide", "Structures", "Pyramide de grès 17×17 avec entrée et chambre centrale.", ground=1)
    n = 17
    for l in range(9):
        a, b = l, n - 1 - l
        p.fill(a, l, a, b, l, b, "sandstone" if l % 3 else "cut_sandstone")
        if 1 <= l <= 3 and b - a > 4:
            p.fill(a + 1, l, a + 1, b - 1, l, b - 1, None)
    p.fill(n // 2, 1, n // 2 + 1, n // 2, 2, n - 1, None)
    p.set(n // 2, 3, n - 2, "chiseled_sandstone")
    p.set(n // 2, 1, n // 2, "chest[facing=south,type=single,waterlogged=false]")
    p.set(n // 2 - 1, 2, n // 2 - 1, "torch"); p.set(n // 2 + 1, 2, n // 2 - 1, "torch")
    p.fill(n // 2 - 1, 0, n // 2 - 1, n // 2 + 1, 0, n // 2 + 1, "orange_terracotta")
    p.set(n // 2, 0, n // 2, "blue_terracotta")
    return p


# =====================================================================================================  DÉCORATION

@plan
def lampadaire():
    p = Plan("Lampadaire", "Décoration", "Réverbère en fer forgé pour éclairer les chemins.", ground=1)
    p.set(0, 0, 0, "polished_andesite")
    p.fill(0, 1, 0, 0, 4, 0, "dark_oak_fence")
    p.set(0, 5, 0, "dark_oak_fence"); p.set(1, 5, 0, "dark_oak_fence"); p.set(-1, 5, 0, "dark_oak_fence")
    p.set(1, 4, 0, "lantern[hanging=true]"); p.set(-1, 4, 0, "lantern[hanging=true]")
    return p


@plan
def jardin():
    p = Plan("Jardin fleuri", "Décoration", "Petit jardin avec allée, haies, fleurs, banc et lanterne.", ground=1)
    w, d = 9, 7
    p.fill(0, 0, 0, w - 1, 0, d - 1, "grass_block[snowy=false]")
    p.fill(w // 2, 0, 0, w // 2, 0, d - 1, "dirt_path")
    flowers = ["poppy", "dandelion", "cornflower", "allium", "oxeye_daisy", "azure_bluet", "red_tulip", "lily_of_the_valley"]
    i = 0
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z == 0:
                p.set(x, 1, z, "oak_leaves[distance=7,persistent=true,waterlogged=false]")
            elif x != w // 2 and (x + z) % 2 == 0 and z < d - 1:
                p.set(x, 1, z, flowers[i % len(flowers)]); i += 1
    p.set(1, 1, d - 1, "oak_stairs[facing=north,half=bottom]"); p.set(2, 1, d - 1, "oak_stairs[facing=north,half=bottom]")
    p.set(w - 2, 1, d - 1, "lantern[hanging=false]")
    p.set(w // 2, 1, 2, "potted_azalea_bush")
    return p


@plan
def arbre_geant():
    p = Plan("Chêne géant", "Décoration", "Grand chêne décoratif : tronc 2×2 de 9 blocs et feuillage en dôme (feuilles persistantes).", ground=1)
    c = 6.5
    for y in range(0, 10):
        for x in (6, 7):
            for z in (6, 7):
                p.set(x, y, z, "oak_log[axis=y]")
    for x, z in ((5, 6), (8, 7), (6, 8), (7, 5)):
        p.set(x, 0, z, "oak_log[axis=y]")
    for y in range(6, 14):
        for x in range(14):
            for z in range(14):
                d = math.sqrt((x - c) ** 2 + (z - c) ** 2 + ((y - 9.5) * 1.6) ** 2)
                if d <= 6.2 and (x, y, z) not in p.blocks:
                    p.set(x, y, z, "oak_leaves[distance=7,persistent=true,waterlogged=false]")
    p.set(5, 8, 6, "oak_log[axis=x]"); p.set(4, 8, 6, "oak_log[axis=x]")
    p.set(8, 9, 7, "oak_log[axis=x]"); p.set(9, 9, 7, "oak_log[axis=x]")
    return p


@plan
def arche():
    p = Plan("Arche d'entrée", "Décoration", "Arche en pierre pour marquer l'entrée d'un village ou d'une base.", ground=1)
    for x in (0, 6):
        p.fill(x, 0, 0, x, 5, 1, "stone_bricks")
        p.set(x, 6, 0, "stone_brick_slab[type=bottom]"); p.set(x, 6, 1, "stone_brick_slab[type=bottom]")
    for x in range(1, 6):
        p.set(x, 5, 0, "stone_bricks"); p.set(x, 5, 1, "stone_bricks")
    for z in (0, 1):
        p.set(1, 4, z, stairs("stone_brick", "west", "top")); p.set(5, 4, z, stairs("stone_brick", "east", "top"))
    p.set(3, 6, 0, "chiseled_stone_bricks"); p.set(3, 6, 1, "chiseled_stone_bricks")
    p.set(0, 3, 2, "wall_torch[facing=south]"); p.set(6, 3, 2, "wall_torch[facing=south]")
    return p


# =====================================================================================================  PIXEL ART

def pixel_art(name, desc, rows, colors):
    p = Plan(name, "Pixel art", desc, ground=0)
    h = len(rows)
    for r, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colors:
                p.set(x, h - 1 - r, 0, colors[ch])
    return p


@plan
def creeper():
    return pixel_art("Tête de Creeper", "Visage de Creeper 8×8 en béton, vertical.", [
        "GgGGgGlG",
        "GGgGGlGg",
        "GBBgGBBG",
        "lBBGgBBG",
        "GgGBBGgG",
        "GGBBBBGl",
        "GgBBBBgG",
        "GGBGgBGG",
    ], {"G": "lime_concrete", "g": "green_concrete", "l": "lime_terracotta", "B": "black_concrete"})


@plan
def coeur():
    return pixel_art("Cœur", "Cœur rouge en laine 13×11, vertical.", [
        "..RRR...RRR..",
        ".RWWRR.RRRRR.",
        "RRWRRRRRRRRRR",
        "RRRRRRRRRRRRR",
        "RRRRRRRRRRRRR",
        ".RRRRRRRRRRR.",
        "..RRRRRRRRR..",
        "...RRRRRRR...",
        "....RRRRR....",
        ".....RRR.....",
        "......R......",
    ], {"R": "red_wool", "W": "white_wool"})


@plan
def epee():
    return pixel_art("Épée en diamant", "Épée en diamant géante 14×14, en béton et laine.", [
        "...........KKK",
        "..........KCWK",
        ".........KCWCK",
        "........KCWCK.",
        ".......KCWCK..",
        "......KCWCK...",
        "..KK.KCWCK....",
        "..KBKCWCK.....",
        "...KBWCK......",
        "...KBBK.......",
        "..KBKKBK......",
        "KKBK..KBK.....",
        "KMK....K......",
        "KKK...........",
    ], {"K": "black_concrete", "C": "cyan_concrete", "W": "light_blue_concrete", "B": "brown_concrete", "M": "spruce_planks"})


@plan
def champignon():
    return pixel_art("Champignon rouge", "Champignon rouge à pois blancs 12×12.", [
        "....KKKK....",
        "..KKRRWWKK..",
        ".KWWRRWWRRK.",
        ".KWRRRRRRRK.",
        "KRRRWWRRRRRK",
        "KRRWWWWRRWWK",
        "KRRWWWWRRWWK",
        "KKKKKKKKKKKK",
        "..KSSKKSSK..",
        "..KSSSSSSK..",
        "...KSSSSK...",
        "....KKKK....",
    ], {"K": "black_wool", "R": "red_wool", "W": "white_wool", "S": "white_terracotta"})


@plan
def smiley():
    return pixel_art("Smiley", "Visage souriant jaune 10×10.", [
        "..KKKKKK..",
        ".KYYYYYYK.",
        "KYYKYYKYYK",
        "KYYKYYKYYK",
        "KYYYYYYYYK",
        "KYKYYYYKYK",
        "KYYKKKKYYK",
        ".KYYYYYYK.",
        "..KKKKKK..",
    ], {"K": "black_concrete", "Y": "yellow_concrete"})


def main():
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    os.makedirs(OUT)
    total = 0
    for fn in PLANS:
        p = fn()
        n = p.save()
        total += 1
        print(f"  {p.category:12s} {p.name:40s} {n:5d} blocs")
    print(f"{total} plans générés dans {os.path.normpath(OUT)}")


if __name__ == "__main__":
    main()
