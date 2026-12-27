#!/usr/bin/env python3
"""Brumebourg provisoire : un village de 64 x 64, bati par script pour les chapitres 1 a 5.

    python3 design/hubs/brumebourg.py <dossier>     ecrit brumebourg.txt (x y z etat, texte du panneau) et plugin/src/main/resources/hubs.yml (les reperes)

Repere : (0, 0, 0) est le sol au centre de la place, le nord est -z. La vraie carte remplacera ce fichier au Lot 19 :
seuls le monde et hubs.yml changeront, jamais les chapitres.
"""
import math
import random
import re
import sys
from pathlib import Path

ICI = Path(__file__).resolve().parent
sys.path[:0] = [str(ICI.parent / "iles"), str(ICI.parent / "commun")]
from iles import Bruit  # noqa: E402
from rendu_blocs import decouper, plein  # noqa: E402

R = random.Random("brumebourg")
B = Bruit("brumebourg")
M = {}
COTES = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
CONTRE = {"north": "south", "south": "north", "west": "east", "east": "west"}

PAVE = ["cobblestone"] * 5 + ["andesite"] * 4 + ["gravel"] * 3 + ["mossy_cobblestone"] * 2 + ["stone_bricks"] * 2
CHEMIN = ["dirt_path"] * 8 + ["gravel"] * 2 + ["coarse_dirt"]
SOCLE = ["cobblestone"] * 5 + ["mossy_cobblestone"] * 2 + ["stone_bricks"] * 3 + ["andesite"]
CHAUME = ["birch_stairs"] * 5 + ["bamboo_mosaic_stairs"]
TALUS = ["mossy_cobblestone"] * 2 + ["coarse_dirt"] * 2 + ["cobblestone", "stone", "dirt"]
BRIQUE = ["stone_bricks"] * 6 + ["cracked_stone_bricks"] * 2 + ["mossy_stone_bricks"] * 2


def p(x, y, z, e):
    e = R.choice(e) if isinstance(e, list) else e
    if e is None:
        M.pop((x, y, z), None)
    else:
        M[x, y, z] = e


def boite(x0, y0, z0, x1, y1, z1, e):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                p(x, y, z, e)


def murs(x0, y0, z0, x1, y1, z1, e):
    boite(x0, y0, z0, x1, y1, z0, e)
    boite(x0, y0, z1, x1, y1, z1, e)
    boite(x0, y0, z0, x0, y1, z1, e)
    boite(x1, y0, z0, x1, y1, z1, e)


def porte(x, y, z, face, bois="spruce", charniere="left"):
    for i, h in enumerate(("lower", "upper")):
        p(x, y + i, z, f"{bois}_door[facing={face},half={h},hinge={charniere},open=false]")


def lanterne(x, y, z, pend=False):
    p(x, y, z, f"lantern[hanging={str(pend).lower()}]")


def lampadaire(x, z, y=0):
    p(x, y + 1, z, "cobblestone_wall")
    p(x, y + 2, z, "spruce_fence")
    p(x, y + 3, z, "spruce_fence")
    lanterne(x, y + 4, z)


def toit(x0, z0, x1, z1, y, axe, marche, bloc, dalle, pignon=None, debord=1):
    """Toit a deux pentes. axe = direction du faitage ; x0..z1 = l'emprise des murs ; pignon ferme les deux bouts."""
    a0, a1, b0, b1 = (x0, x1, z0, z1) if axe == "x" else (z0, z1, x0, x1)
    bas, haut = ("south", "north") if axe == "x" else ("east", "west")
    pose = (lambda a, h, b, e: p(a, h, b, e)) if axe == "x" else (lambda a, h, b, e: p(b, h, a, e))
    g, d, h = b0 - 1, b1 + 1, y
    while g <= d:
        for a in range(a0 - debord, a1 + debord + 1):
            if g == d:
                pose(a, h, g, bloc)
                pose(a, h + 1, g, f"{dalle}[type=bottom]")
            else:
                pose(a, h, g, f"{R.choice(marche)}[facing={bas},half=bottom]")
                pose(a, h, d, f"{R.choice(marche)}[facing={haut},half=bottom]")
                if a in (a0 - debord, a1 + debord):          # rive du toit, vue de face
                    pose(a, h - 1, g + 1, f"{R.choice(marche)}[facing={haut},half=top]") if g + 1 < d else None
                    pose(a, h - 1, d - 1, f"{R.choice(marche)}[facing={bas},half=top]") if g + 1 < d - 1 else None
        if pignon:
            for a in (a0, a1):
                for b in range(max(g + 1, b0), min(d - 1, b1) + 1):
                    pose(a, h, b, pignon)
        g, d, h = g + 1, d - 1, h + 1
    return h


def colombage(x0, y0, z0, x1, y1, z1, bois, platre, pas=3):
    """Murs de platre entre des poteaux et des sablieres de bois."""
    murs(x0, y0, z0, x1, y1, z1, platre)
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            if (x - x0) % pas == 0 or x == x1:
                boite(x, y0, z, x, y1, z, f"{bois}[axis=y]")
            else:
                p(x, y1, z, f"{bois}[axis=x]")
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            if (z - z0) % pas == 0 or z == z1:
                boite(x, y0, z, x, y1, z, f"{bois}[axis=y]")
            else:
                p(x, y1, z, f"{bois}[axis=z]")


def arbre(x, z, y, h, bois="oak", r=2.6):
    boite(x, y + 1, z, x, y + h, z, f"{bois}_log[axis=y]")
    for dx in range(-3, 4):
        for dy in range(-2, 4):
            for dz in range(-3, 4):
                d = math.sqrt(dx * dx + (dy * 1.15) ** 2 + dz * dz) + .9 * B.v(x + dx, dy, z + dz)
                if d < r + .35 and (x + dx, y + h + dy, z + dz) not in M:
                    M[x + dx, y + h + dy, z + dz] = f"{bois}_leaves[persistent=true,distance=1]"


def sapin(x, z, y, h):
    boite(x, y + 1, z, x, y + h, z, "spruce_log[axis=y]")
    for i in range(h - 1):
        r = 0 if i == 0 else 1 + (i % 2) + (1 if i > 4 else 0)
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                c = (x + dx, y + h + 1 - i, z + dz)
                if abs(dx) + abs(dz) <= r + (r > 1) and c not in M:
                    M[c] = "spruce_leaves[persistent=true,distance=1]"


# ------------------------------------------------------------------ terrain
def rayon(x, z):
    return (abs(x) ** 3 + abs(z) ** 3) ** (1 / 3) + 3.4 * (B(x + 80, z + 80, 6) - .5)


def hauteur(x, z):
    """Terrasse du chef au nord (3 blocs), en pente douce ailleurs."""
    v = (-12.6 - z) / 1.25 + 1.2 * (B(x + 40, z + 40, 5) - .5)
    u = (x + 14) / 1.4 + 1.2 * (B(x + 11, z + 7, 4) - .5)
    return max(0, min(3, math.floor(min(v, u))))


SOL = {}


def terrain():
    for x in range(-34, 34):
        for z in range(-34, 34):
            n = rayon(x, z)
            if n > 31.2:
                continue
            h = hauteur(x, z)
            SOL[x, z] = h
            f = max(0., 1 - n / 31.2)
            prof = 2 + round(17 * f ** .62 * (.55 + .75 * B(x, z, 5)) + 2.5 * B.v(x, z) * (f < .5))
            for y in range(h, h - prof - 1, -1):
                if y == h:
                    e = "grass_block"
                elif y > h - 3:
                    e = "dirt"
                else:
                    e = "andesite" if B(x + y, z - y, 4) > .72 else "tuff" if y < h - 9 and B(x, z + y, 3) > .5 else "stone"
                p(x, y, z, e)
            if prof > 5 and B.v(x, z, 9) > .93:
                p(x, h - prof - 1, z, "pointed_dripstone[vertical_direction=down,thickness=tip]")


def talus():
    """Les flancs de la terrasse : un muret qui s'eboule, pas de la terre nue."""
    for (x, z), h in SOL.items():
        for dx, dz in COTES.values():
            for y in range(SOL.get((x + dx, z + dz), h) + 1, h):
                if M.get((x, y, z)) == "dirt":
                    p(x, y, z, TALUS)
            if SOL.get((x + dx, z + dz), h) < h and M.get((x, h, z)) == "dirt":
                p(x, h, z, TALUS)


def libre(x, z, h=1):
    return (x, z) in SOL and all((x, SOL[x, z] + i, z) not in M for i in range(1, h + 1)) and M.get((x, SOL[x, z], z)) == "grass_block"


def chemin(points, large, e=CHEMIN):
    for (x0, z0), (x1, z1) in zip(points, points[1:]):
        n = int(max(abs(x1 - x0), abs(z1 - z0)) * 2) or 1
        for i in range(n + 1):
            cx, cz = x0 + (x1 - x0) * i / n, z0 + (z1 - z0) * i / n
            for x in range(math.floor(cx - large), math.ceil(cx + large) + 1):
                for z in range(math.floor(cz - large), math.ceil(cz + large) + 1):
                    if (x, z) in SOL and math.hypot(x - cx, z - cz) <= large - .5 * B.v(x, z, 3) and M.get((x, SOL[x, z], z)) == "grass_block":
                        p(x, SOL[x, z], z, e)


# ------------------------------------------------------------------ place et puits
def place():
    for x in range(-10, 11):
        for z in range(-10, 11):
            if math.hypot(x, z) < 9.4 - 1.2 * B.v(x, z, 1):
                p(x, 0, z, PAVE)
    for x in range(-2, 3):
        for z in range(-2, 3):
            c = max(abs(x), abs(z))
            if c == 2 and abs(x) + abs(z) < 4:
                p(x, 1, z, BRIQUE)
            elif c < 2:
                boite(x, -3, z, x, 0, z, "water")
                p(x, -4, z, "stone_bricks")
    for x, z in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        p(x, 1, z, BRIQUE)
        p(x, 2, z, "spruce_fence")
    for x in range(-2, 3):                                    # petit toit bas : la maison du chef reste visible derriere
        for z in range(-2, 3):
            c = max(abs(x), abs(z))
            if c == 2:
                f = "south" if z == -2 else "north" if z == 2 else "east" if x == -2 else "west"
                p(x, 3, z, f"spruce_stairs[facing={f},half=bottom]")
            else:
                p(x, 4, z, "spruce_slab[type=bottom]" if c else "spruce_planks")
    p(0, 3, 0, "iron_chain[axis=y]")
    lanterne(0, 2, 0, True)
    for x, z in ((-8, -4), (8, -4), (-6, 7), (6, 7)):
        lampadaire(x, z)


# ------------------------------------------------------------------ auberge de Mere Hilda
def auberge():
    x0, x1, z0, z1 = -27, -14, -6, 6
    boite(x0, 0, z0, x1, 0, z1, "spruce_planks")
    murs(x0, 0, z0, x1, 1, z1, SOCLE)
    colombage(x0, 2, z0, x1, 4, z1, "stripped_dark_oak_log", "calcite", 13)
    for x in (x0, -23, -18, x1):
        for z in (z0, z1):
            boite(x, 1, z, x, 4, z, "stripped_dark_oak_log[axis=y]")
    boite(x0, 5, z0, x1, 5, z1, "spruce_planks")
    murs(x0, 5, z0, x1, 5, z1, "stripped_dark_oak_log[axis=x]")
    for z in range(z0 + 1, z1):
        for x in (x0, x1):
            p(x, 5, z, "stripped_dark_oak_log[axis=z]")
    colombage(x0, 6, z0, x1, 8, z1, "stripped_dark_oak_log", "calcite", 3)
    toit(x0, z0, x1, z1, 8, "x", CHAUME, "hay_block[axis=x]", "birch_slab", "calcite", 1)
    for x in (x0, x1):                                       # croix de bois dans les pignons
        boite(x, 9, 0, x, 13, 0, "stripped_dark_oak_log[axis=y]")
        boite(x, 10, -4, x, 10, 4, "stripped_dark_oak_log[axis=z]")
    # facade sur la place : porte, vitrines, enseigne
    porte(x1, 1, 0, "west")
    p(x1 + 1, 0, 0, "stone_brick_slab[type=double]")
    for z in (-4, -3, 3, 4):
        boite(x1, 2, z, x1, 3, z, "glass_pane")
    for z in (-3, -2, 2, 3):
        boite(x1, 7, z, x1, 7, z, "glass_pane")
        p(x1 + 1, 6, z, "spruce_trapdoor[facing=east,half=top,open=true]")
    p(x1, 11, -1, "glass_pane")
    p(x1, 11, 1, "glass_pane")
    for z in (-4, -3, 3, 4):                                 # jardinieres
        p(x1 + 1, 1, z, R.choice(["flowering_azalea_leaves[persistent=true,distance=1]", "azalea_leaves[persistent=true,distance=1]"]))
    p(x1 + 1, 4, 2, "spruce_fence")
    p(x1 + 2, 4, 2, "spruce_fence")
    p(x1 + 2, 3, 2, "spruce_hanging_sign[rotation=4,attached=false]")
    lanterne(x1 + 1, 3, -1, True)
    p(x1 + 1, 4, -1, "spruce_slab[type=top]")
    p(x1 + 1, 4, 0, "spruce_slab[type=top]")
    p(x1 + 1, 4, 1, "spruce_slab[type=top]")
    for z in (z0, z1):
        for x in (-25, -21, -20, -16):
            boite(x, 2, z, x, 3, z, "glass_pane")
            p(x, 7, z, "glass_pane")
    # cheminee, au nord
    boite(-22, 1, z0 - 1, -20, 15, z0 - 1, ["bricks"] * 5 + ["cobblestone"])
    boite(-22, 1, z0, -20, 15, z0, ["bricks"] * 5 + ["cobblestone"])
    p(-21, 15, z0, "campfire[lit=true,signal_fire=false,facing=north]")
    p(-21, 15, z0 - 1, "brick_slab[type=bottom]")
    p(-21, 1, z0, "campfire[lit=true,signal_fire=false,facing=south]")
    p(-21, 2, z0, None)
    p(-22, 2, z0 + 1, "brick_wall")
    p(-22, 1, z0 + 1, "bricks")
    p(-20, 1, z0 + 1, "bricks")
    p(-20, 2, z0 + 1, "brick_wall")
    boite(-22, 3, z0 + 1, -20, 3, z0 + 1, "brick_slab[type=top]")
    # salle commune : comptoir, tables
    for z in range(1, 5):
        p(-23, 1, z, "barrel[facing=east]" if z in (1, 4) else "spruce_planks")
    p(-23, 2, 4, "cake")
    p(-23, 2, 1, "candle[candles=3,lit=true]")
    boite(-26, 1, 1, -26, 1, 4, "barrel[facing=up]")
    p(-26, 1, 5, "smoker[facing=east,lit=true]")
    p(-26, 2, 1, "potted_dandelion")
    p(-26, 2, 3, "lantern[hanging=false]")
    for x, z in ((-17, -3), (-17, 3)):
        p(x, 1, z, "spruce_fence")
        p(x, 2, z, "brown_carpet")
        p(x - 1, 1, z, "spruce_stairs[facing=west,half=bottom]")
        p(x + 1, 1, z, "spruce_stairs[facing=east,half=bottom]")
    lanterne(-20, 4, 0, True)
    lanterne(-16, 4, 0, True)
    boite(-20, 1, -4, -21, 1, -4, "red_carpet")
    # escalier le long du mur ouest, vers l'etage
    for i in range(5):
        z = -1 - i
        p(-26, 1 + i, z, "spruce_stairs[facing=north,half=bottom]")
        if i:
            boite(-26, 1, z, -26, i, z, "spruce_planks")
    boite(-26, 5, -4, -26, 5, -1, None)
    for z in range(-4, 0):
        p(-25, 6, z, "spruce_fence")
    # etage : couloir, chambre du joueur cote place
    boite(-20, 6, -5, -20, 8, 1, "spruce_planks")
    boite(-20, 6, 1, -15, 8, 1, "spruce_planks")
    boite(x0 + 1, 9, z0 + 1, x1 - 1, 9, z1 - 1, "spruce_slab[type=top]")
    porte(-20, 6, -1, "west")
    p(-16, 6, -5, "red_bed[facing=north,part=head]")
    p(-16, 6, -4, "red_bed[facing=north,part=foot]")
    p(-15, 6, -5, "barrel[facing=up]")
    p(-15, 7, -5, "candle[candles=2,lit=true]")
    p(-17, 6, -5, "bookshelf")
    p(-17, 7, -5, "potted_azure_bluet")
    p(-19, 6, -5, "chest[facing=south]")
    for x in range(-18, -15):
        for z in (-2, -1):
            p(x, 6, z, "green_carpet")
    p(-19, 6, 0, "spruce_stairs[facing=west,half=bottom]")
    lanterne(-19, 8, -3, True)
    # les autres chambres, simples
    for x in (-24, -21):
        p(x, 6, 4, "white_bed[facing=south,part=foot]")
        p(x, 6, 5, "white_bed[facing=south,part=head]")
        p(x + 1, 6, 5, "barrel[facing=up]")
    lanterne(-22, 8, 2, True)
    lanterne(-17, 8, 4, True)
    p(-16, 6, 5, "bookshelf")
    p(-15, 6, 5, "bookshelf")


# ------------------------------------------------------------------ forge de Bram
def forge():
    x0, x1, z0, z1 = 14, 25, -8, 3
    boite(x0, 0, z0, x1, 0, z1, BRIQUE)
    murs(20, 1, z0, x1, 2, z1, SOCLE)
    colombage(20, 3, z0, x1, 5, z1, "stripped_spruce_log", "stone_bricks", 4)
    for z in (z0, -4, -1, z1):
        boite(x0, 1, z, x0, 5, z, "stripped_spruce_log[axis=y]")
    for z in range(z0, z1 + 1):
        p(x0, 5, z, "stripped_spruce_log[axis=z]")
    for z in (z0, z1):
        for x in range(x0 + 1, 20):
            p(x, 5, z, "stripped_spruce_log[axis=x]")
        boite(17, 1, z, 17, 4, z, "stripped_spruce_log[axis=y]")
        boite(x0 + 1, 1, z, 19, 1, z, "cobblestone_wall")
        p(17, 1, z, "stripped_spruce_log[axis=y]")
    toit(x0, z0, x1, z1, 5, "z", ["deepslate_tile_stairs"] * 5 + ["cobbled_deepslate_stairs"], "deepslate_tiles", "deepslate_tile_slab", "spruce_planks", 1)
    porte(20, 1, 1, "east")
    boite(20, 1, -5, 20, 3, -4, None)
    # foyer et cheminee
    boite(21, 1, -7, 24, 4, -5, BRIQUE)
    boite(21, 1, -7, 21, 1, -5, BRIQUE)
    p(21, 1, -6, "lava")
    p(21, 2, -6, None)
    p(21, 0, -6, "stone_bricks")
    p(22, 2, -6, "netherrack")
    p(20, 1, -6, "stone_brick_stairs[facing=west,half=top]")
    boite(22, 5, -7, 24, 15, -5, SOCLE)
    boite(23, 6, -6, 23, 15, -6, None)
    p(23, 5, -6, "hay_block[axis=y]")
    p(23, 14, -6, "hay_block[axis=y]")
    p(23, 15, -6, "campfire[lit=true,signal_fire=true,facing=north]")
    p(20, 1, -7, "blast_furnace[facing=west,lit=true]")
    p(20, 2, -7, "furnace[facing=west,lit=true]")
    p(20, 3, -7, "stripped_spruce_log[axis=y]")
    # atelier ouvert
    p(16, 1, -5, "spruce_log[axis=y]")
    p(16, 2, -5, "anvil[facing=north]")
    p(18, 1, -1, "smithing_table")
    p(18, 1, 0, "grindstone[face=floor,facing=west]")
    p(15, 1, 2, "water_cauldron[level=3]")
    p(16, 1, 2, "barrel[facing=up]")
    p(19, 1, 2, "stonecutter[facing=north]")
    p(15, 1, -7, "raw_iron_block")
    p(16, 1, -7, "barrel[facing=up]")
    p(18, 1, -7, "coal_block")
    p(19, 1, -7, "coal_block")
    lanterne(17, 5, -2, True)
    p(17, 6, -2, "stripped_spruce_log[axis=x]")
    boite(15, 6, -2, 19, 6, -2, "stripped_spruce_log[axis=x]")
    lanterne(23, 4, -1, True)
    p(23, 5, -1, "stripped_spruce_log[axis=x]")
    # enseigne
    p(13, 5, -2, "spruce_fence")
    p(12, 5, -2, "spruce_fence")
    p(12, 4, -2, "spruce_hanging_sign[rotation=12,attached=false]")
    for z in (-1, 0):
        p(x1, 4, z, "iron_bars")


# ------------------------------------------------------------------ marche
def etal(x, z, laine, denrees):
    """Etal de 5 x 3, ouvert vers le nord."""
    for dx, dz, h in ((0, 0, 3), (4, 0, 3), (0, 3, 4), (4, 3, 4)):
        boite(x + dx, 1, z + dz, x + dx, h - 1, z + dz, "spruce_fence")
    for dx in range(-1, 6):
        c = laine if dx % 2 else "white"
        p(x + dx, 3, z, f"{c}_wool")
        p(x + dx, 3, z + 1, f"{c}_wool")
        p(x + dx, 4, z + 2, f"{c}_wool")
        p(x + dx, 4, z + 3, f"{c}_wool")
    for dx in range(1, 4):
        p(x + dx, 1, z, "spruce_slab[type=top]" if dx % 2 else "barrel[facing=up]")
        p(x + dx, 1, z + 3, "barrel[facing=north]")
    for dx, e in enumerate(denrees):
        p(x + 1 + dx, 2, z, f"{laine}_carpet") if dx != 1 else None      # le devant reste bas : on voit le marchand
        p(x + 1 + dx, 2, z + 3, e)
    lanterne(x + 2, 3, z + 2, True)
    p(x + 2, 4, z + 2, "white_wool")


def marche():
    for x in range(-14, 15):
        for z in range(8, 15):
            if abs(x) > 1 and B(x, z, 3) > .38 and M.get((x, 0, z)) == "grass_block":
                p(x, 0, z, CHEMIN + PAVE[:4])
    etal(-12, 10, "red", ["melon", "hay_block[axis=y]", "pumpkin"])
    etal(5, 10, "green", ["potted_red_tulip", "honeycomb_block", "potted_cornflower"])
    # la charrette de Tobin, toujours prete a partir
    x, z = 13, 10
    boite(x, 1, z, x + 3, 1, z + 2, "spruce_slab[type=top]")
    for dx in (0, 3):
        for dz in (-1, 3):
            p(x + dx, 1, z + dz, f"dark_oak_trapdoor[facing={'north' if dz < 0 else 'south'},half=bottom,open=true]")
    boite(x, 2, z, x + 1, 2, z + 2, "barrel[facing=up]")
    p(x + 2, 2, z, "chest[facing=north]")
    p(x + 2, 2, z + 2, "yellow_wool")
    p(x, 3, z + 1, "orange_wool")
    p(x + 1, 3, z + 2, "potted_fern")
    for dz in (0, 2):
        p(x - 1, 1, z + dz, "spruce_fence")
        p(x - 2, 1, z + dz, "spruce_fence")
    lanterne(x + 3, 2, z + 1)


# ------------------------------------------------------------------ maison du chef
def maison_chef():
    x0, x1, z0, z1, y = -8, 8, -29, -20, 3
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0, z1 + 5):
            if (x, z) in SOL:
                for h in range(SOL[x, z] + 1, y + 1):
                    p(x, h, z, "dirt")
                SOL[x, z] = y
    boite(x0, y, z0, x1, y, z1, "dark_oak_planks")
    murs(x0, y, z0, x1, y + 2, z1, SOCLE)
    murs(x0, y + 3, z0, x1, y + 8, z1, "spruce_planks")
    for x in (x0, -4, 4, x1):
        for z in (z0, z1):
            boite(x, y + 1, z, x, y + 8, z, "spruce_log[axis=y]")
    for z in range(z0 + 1, z1):
        for x in (x0, x1):
            p(x, y + 4, z, "spruce_log[axis=z]")
    for x in range(x0 + 1, x1):
        for z in (z0, z1):
            if x not in (-4, 4):
                p(x, y + 4, z, "spruce_log[axis=x]")
    toit(x0, z0, x1, z1, y + 8, "x", ["dark_oak_stairs"] * 6 + ["spruce_stairs"], "dark_oak_planks", "dark_oak_slab", "spruce_planks", 1)
    # avant-corps : porche, balcon et pignon sur la place
    boite(-4, y, z1 + 1, 4, y, z1 + 3, BRIQUE)
    for x in (-4, 4):
        boite(x, y + 1, z1 + 3, x, y + 8, z1 + 3, "spruce_log[axis=y]")
    for x in range(-4, 5):
        for z in (z1 + 1, z1 + 2, z1 + 3):
            p(x, y + 5, z, "spruce_slab[type=top]")
        if abs(x) < 4:
            p(x, y + 5, z1 + 3, "spruce_log[axis=x]")
            p(x, y + 6, z1 + 3, "spruce_fence")
    for z in (z1 + 1, z1 + 2):
        for x in (-4, 4):
            p(x, y + 5, z, "spruce_log[axis=z]")
            p(x, y + 6, z, "spruce_fence")
    # pignon central, faitage nord-sud
    for i in range(6):
        g, d, h = -5 + i, 5 - i, y + 9 + i
        for z in range(z1 - 4 + min(i, 3), z1 + 5):
            if g == d:
                p(0, h, z, "dark_oak_planks")
                p(0, h + 1, z, "dark_oak_slab[type=bottom]")
            else:
                p(g, h, z, "dark_oak_stairs[facing=east,half=bottom]")
                p(d, h, z, "dark_oak_stairs[facing=west,half=bottom]")
                if g + 1 <= d - 1 and z <= z1 + 3:
                    boite(g + 1, h, z, d - 1, h, z, "spruce_planks" if z == z1 + 3 else None)
    boite(-3, y + 9, z1 + 3, 3, y + 9, z1 + 3, "spruce_log[axis=x]")
    p(0, y + 11, z1 + 3, "glass_pane")
    # porte double, fenetres, bannieres de jade
    porte(-1, y + 1, z1, "north", "dark_oak", "left")
    porte(0, y + 1, z1, "north", "dark_oak", "right")
    porte(1, y + 6, z1, "north", "spruce")
    p(1, y + 5, z1, "spruce_log[axis=x]")
    for x in (-6, 6):
        boite(x, y + 3, z1, x, y + 3, z1, "glass_pane")
        boite(x, y + 6, z1, x, y + 7, z1, "glass_pane")
        boite(x, y + 6, z0, x, y + 7, z0, "glass_pane")
    for x in (-2, 3):
        boite(x, y + 6, z1, x, y + 7, z1, "glass_pane")
    for x in (x0, x1):
        for z in (-26, -23):
            p(x, y + 3, z, "glass_pane")
            boite(x, y + 6, z, x, y + 7, z, "glass_pane")
    for x in (-4, 4):
        p(x, y + 4, z1 + 4, "green_wall_banner[facing=south]")
    lanterne(-2, y + 4, z1 + 2, True)
    lanterne(2, y + 4, z1 + 2, True)
    # salle : table des cartes, foyer, etendards
    boite(-2, y + 1, -26, 2, y + 1, -25, "dark_oak_slab[type=top]")
    p(0, y + 2, -26, "lantern[hanging=false]")
    p(-2, y + 2, -25, "candle[candles=3,lit=true]")
    p(-5, y + 1, -28, "cartography_table")
    p(-6, y + 1, -28, "lectern[facing=south]")
    p(5, y + 1, -28, "bookshelf")
    p(6, y + 1, -28, "bookshelf")
    p(5, y + 2, -28, "bookshelf")
    p(0, y + 1, -28, "campfire[lit=true,facing=south]")
    for x in (-1, 1):
        boite(x, y + 1, -28, x, y + 3, -28, "stone_bricks")
    p(0, y + 3, -28, "stone_brick_slab[type=top]")
    boite(x0 + 1, y + 5, z0 + 1, x1 - 1, y + 5, z1 - 1, "spruce_slab[type=top]")
    lanterne(-5, y + 4, -23, True)
    lanterne(5, y + 4, -23, True)
    # grand escalier depuis la place
    for i in range(3):
        z = -13 - i
        for x in range(-2, 3):
            boite(x, 0, z, x, i, z, BRIQUE)
            p(x, i + 1, z, "stone_brick_stairs[facing=north,half=bottom]")
            for h in range(i + 2, 6):
                p(x, h, z, None)
        for x in (-3, 3):
            boite(x, 0, z, x, i + 1, z, BRIQUE)
            p(x, i + 2, z, "stone_brick_wall")
        SOL.update({(x, z): i + 1 for x in range(-3, 4)})
    for x in (-3, 3):
        p(x, 5, -15, "stone_brick_wall")
        lanterne(x, 6, -15)
    for x in range(-2, 3):
        for z in range(-17, -15):
            p(x, y, z, PAVE)
            boite(x, y + 1, z, x, y + 3, z, None)


# ------------------------------------------------------------------ moulin
def moulin():
    cx, cz = 20, -22
    y = 3
    for x in range(cx - 5, cx + 6):
        for z in range(cz - 5, cz + 6):
            if (x, z) in SOL and math.hypot(x - cx, z - cz) < 5.2:
                for h in range(SOL[x, z], y + 1):
                    p(x, h, z, "grass_block" if h == y else "dirt")
                SOL[x, z] = y
    for h in range(0, 13):
        r = 4.4 - h * .11
        for x in range(cx - 5, cx + 6):
            for z in range(cz - 5, cz + 6):
                d = math.hypot(x - cx, z - cz)
                if d <= r:
                    if h == 0:
                        p(x, y, z, "spruce_planks")
                    elif d > r - 1.05:
                        p(x, y + h, z, SOCLE if h < 4 else "stripped_dark_oak_log[axis=y]" if h in (4, 8) else "calcite")
                    elif h in (5, 9):
                        p(x, y + h, z, "spruce_planks")
    for i in range(6):                                        # bonnet conique
        r = 4.7 - i * .92
        for x in range(cx - 5, cx + 6):
            for z in range(cz - 5, cz + 6):
                d = math.hypot(x - cx, z - cz)
                if d <= r and (d > r - 1.6 or i == 5):
                    p(x, y + 13 + i, z, ["dark_oak_planks"] * 3 + ["spruce_planks"])
    p(cx, y + 19, cz, "spruce_fence")
    porte(cx, y + 1, cz + 4, "north")
    p(cx, y + 3, cz + 4, "cobblestone")
    for h in (6, 7):
        p(cx - 3, y + h, cz, "glass_pane") if (cx - 3, y + h, cz) in M else p(cx - 4, y + h, cz, "glass_pane")
    # ailes, tournees vers la place (sud)
    ay, az = y + 12, cz + 5
    boite(cx, ay, cz + 2, cx, ay, az, "dark_oak_log[axis=z]")
    for sx, sy in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
        for i in range(1, 8):
            p(cx + sx * i, ay + sy * i, az, "spruce_fence" if i > 1 else "dark_oak_log[axis=z]")
            if i > 2:
                p(cx + sx * i, ay + sy * (i - 1), az, "white_wool")
                p(cx + sx * i, ay + sy * (i - 2), az, "white_wool" if i > 3 else "spruce_fence")
    p(cx + 3, y + 1, cz + 5, "hay_block[axis=x]")
    p(cx + 4, y + 1, cz + 4, "hay_block[axis=z]")
    p(cx + 3, y + 1, cz + 4, "barrel[facing=up]")


# ------------------------------------------------------------------ maisonnette, champ
def maisonnette():
    x0, x1, z0, z1 = -23, -16, 13, 19
    boite(x0, 0, z0, x1, 0, z1, "spruce_planks")
    murs(x0, 0, z0, x1, 1, z1, SOCLE)
    colombage(x0, 2, z0, x1, 4, z1, "stripped_spruce_log", "calcite", 7)
    for x in (x0, x1):
        for z in (z0, z1):
            p(x, 1, z, "stripped_spruce_log[axis=y]")
    toit(x0, z0, x1, z1, 4, "x", CHAUME, "hay_block[axis=x]", "birch_slab", "calcite", 1)
    porte(x1, 1, 16, "west")
    for z in (14, 18):
        boite(x1, 2, z, x1, 3, z, "glass_pane")
    for z in (z0, z1):
        for x in (-21, -18):
            p(x, 3, z, "glass_pane")
            p(x, 2, z, "glass_pane")
    p(-20, 1, 15, "red_bed[facing=west,part=foot]")
    p(-21, 1, 15, "red_bed[facing=west,part=head]")
    p(-22, 1, 18, "crafting_table")
    p(-22, 1, 17, "furnace[facing=east,lit=false]")
    lanterne(-19, 4, 16, True)
    p(-19, 5, 16, "spruce_planks")
    boite(-22, 1, z0 - 1, -20, 1, z0 - 1, "composter")
    p(-15, 1, 14, "azalea_leaves[persistent=true,distance=1]")
    p(-15, 1, 18, "flowering_azalea_leaves[persistent=true,distance=1]")


def champ():
    x0, x1, z0, z1 = 13, 24, 15, 21
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x, z) not in SOL:
                continue
            if x in (x0, x1) or z in (z0, z1):
                if (x, z) != (x0, 18):
                    p(x, 1, z, "spruce_fence")
                else:
                    p(x, 1, z, "spruce_fence_gate[facing=west,open=true]")
            elif x == 18:
                p(x, 0, z, "water")
            else:
                p(x, 0, z, "farmland[moisture=7]")
                p(x, 1, z, f"wheat[age={R.choice([5, 6, 7, 7, 7])}]" if x < 18 else f"carrots[age={R.choice([4, 7, 7])}]")
    p(20, 1, 18, "spruce_fence")
    p(20, 0, 18, "coarse_dirt")
    p(20, 2, 18, "hay_block[axis=y]")
    p(20, 3, 18, "carved_pumpkin[facing=west]")


def entrainement():
    """La cible de Lysa, contre la palissade."""
    for x in (8, 10):
        p(x, 1, 22, "hay_block[axis=y]")
        p(x, 2, 22, "target" if x == 8 else "hay_block[axis=y]")
    p(9, 1, 22, "spruce_fence")
    p(9, 2, 22, "target")
    p(11, 1, 19, "barrel[facing=up]")


# ------------------------------------------------------------------ palissade et porte
def enceinte():
    for x in range(-34, 34):
        if (x, 24) in SOL and abs(x) > 6:
            h = 4 + (x % 3 == 0)
            boite(x, 1, 24, x, h, 24, "spruce_log[axis=y]" if x % 5 else "stripped_spruce_log[axis=y]")
            p(x, h + 1, 24, "spruce_fence")
            if x % 7 == 0:
                boite(x, 1, 23, x, 3, 23, "spruce_fence")
    for s in (-1, 1):
        a, b = sorted((3 * s, 6 * s))
        boite(a, 0, 22, b, 2, 26, SOCLE)
        murs(a, 1, 22, b, 9, 26, ["spruce_planks"])
        murs(a, 1, 22, b, 3, 26, SOCLE)
        for x in (a, b):
            for z in (22, 26):
                boite(x, 1, z, x, 11, z, "spruce_log[axis=y]")
        boite(a, 8, 22, b, 8, 26, "spruce_planks")
        boite(a + 1, 9, 23, b - 1, 9, 25, None)
        murs(a, 9, 22, b, 9, 26, "spruce_fence")
        for x in (a, b):
            for z in (22, 26):
                boite(x, 9, z, x, 11, z, "spruce_log[axis=y]")
        for i in range(3):
            for x in range(a - 1 + i, b + 2 - i):
                for z in range(21 + i, 28 - i):
                    if x in (a - 1 + i, b + 1 - i) or z in (21 + i, 27 - i):
                        f = "east" if x == a - 1 + i else "west" if x == b + 1 - i else "south" if z == 21 + i else "north"
                        p(x, 12 + i, z, f"dark_oak_stairs[facing={f},half=bottom]")
        p(a + 1, 14, 24, "dark_oak_slab[type=bottom]")
        p(a + 2, 14, 24, "dark_oak_slab[type=bottom]")
        for z in (22, 26):
            p(a + 1, 6, z, "glass_pane")
        lanterne(a + 1, 9, 24)
        p(3 * s, 5, 21, "green_wall_banner[facing=north]")
        p(4 * s, 5, 21, "green_wall_banner[facing=north]")
        p(2 * s, 4, 22, "spruce_stairs[facing=%s,half=top]" % ("west" if s < 0 else "east"))
    for x in range(-2, 3):                                    # linteau, chemin de ronde, herse levee
        for z in range(22, 27):
            p(x, 6, z, "spruce_planks")
        p(x, 7, 22, "spruce_fence")
        p(x, 7, 26, "spruce_fence")
        p(x, 5, 24, "iron_bars")
        p(x, 5, 22, "spruce_log[axis=x]")
        p(x, 5, 26, "spruce_log[axis=x]")
    lanterne(0, 4, 22, True)
    lanterne(0, 4, 26, True)
    # le pont casse vers la foret, au-dela de la porte
    for z in range(29, 37):
        for x in range(-1, 2):
            if z < 34 or B.v(x, z, 4) > .3 + .2 * (z - 34):
                p(x, 0, z, "spruce_slab[type=top]" if z > 30 else "spruce_planks")
        if z % 3 == 0 and z < 36:
            for x in (-2, 2):
                p(x, 0, z, "spruce_log[axis=y]")
                p(x, 1, z, "spruce_fence")
                boite(x, -4, z, x, -1, z, "spruce_fence")
        elif z < 35:
            for x in (-2, 2):
                p(x, 0, z, "spruce_slab[type=top]")
                p(x, 1, z, "spruce_fence")


# ------------------------------------------------------------------ l'amarre des iles
def amarre():
    """Au bord nord-ouest, la brume amene des fragments de terre : on les amarre avec des chaines."""
    for i in range(0, 7):
        for d in (-1, 0, 1):
            x, z = -23 - i, -20 + d
            p(x, 0, z, BRIQUE if i < 6 else "stone_brick_slab[type=top]")
            for h in range(1, 5):
                p(x, h, z, None)
    for s in (-1, 1):                                         # arche gravee
        z = -20 + 3 * s
        boite(-25, 0, z, -24, 6, z, BRIQUE)
        p(-25, 3, z, "chiseled_stone_bricks")
        p(-24, 3, z, "waxed_oxidized_chiseled_copper")
        p(-24, 5, z, "verdant_froglight[axis=y]")
        for x in (-25, -24):
            p(x, 7, -20 + 2 * s, BRIQUE)
            p(x, 7, -20 + 3 * s, f"stone_brick_stairs[facing={'south' if s < 0 else 'north'},half=bottom]")
            p(x, 6, -20 + 2 * s, f"stone_brick_stairs[facing={'north' if s < 0 else 'south'},half=top]")
    for x in (-25, -24):
        for z in (-21, -20, -19):
            p(x, 8, z, BRIQUE if z == -20 else "stone_brick_slab[type=bottom]")
            p(x, 7, z, BRIQUE)
    p(-24, 7, -20, "waxed_oxidized_chiseled_copper")
    p(-25, 7, -20, "waxed_oxidized_chiseled_copper")
    p(-24, 8, -20, "chiseled_stone_bricks")
    lanterne(-24, 6, -20, True)
    # le fragment : une motte flottante avec un jeune arbre
    ox, oz, oy = -37, -20, -1
    for x in range(-5, 6):
        for z in range(-5, 6):
            d = math.hypot(x, z) + 1.1 * (B(x + 9, z + 5, 2) - .5)
            if d < 4.3:
                for y in range(0, -max(2, round((4.6 - d) * 1.5)) - 1, -1):
                    p(ox + x, oy + y, oz + z, "grass_block" if y == 0 else "dirt" if y > -2 else "stone")
    arbre(ox - 1, oz - 1, oy, 4, "oak", 2.1)
    p(ox + 2, oy + 1, oz + 1, "short_grass")
    p(ox + 1, oy + 1, oz + 2, "poppy")
    for z in (-22, -18):
        p(-29, 1, z, "stone_brick_wall")
        p(-29, 0, z, "stone_bricks")
        for x in range(-33, -29):
            p(x, 0, z, "iron_chain[axis=x]")


# ------------------------------------------------------------------ verdure
def verdure():
    for x, z, h, k in ((-27, 10, 6, "oak"), (-12, 20, 5, "oak"), (27, 9, 6, "oak"), (-11, -15, 5, "oak"), (28, -13, 5, "oak"),
                       (-14, -26, 7, "sapin"), (-27, -12, 7, "sapin"), (12, -27, 8, "sapin"), (27, -27, 7, "sapin"), (-26, 21, 7, "sapin"),
                       (26, 14, 8, "sapin"), (-10, 28, 7, "sapin"), (12, 28, 8, "sapin"), (28, 3, 7, "sapin")):
        if libre(x, z):
            sapin(x, z, SOL[x, z], h) if k == "sapin" else arbre(x, z, SOL[x, z], h, k)
    for x, z in ((-12, -10), (10, -11), (-4, 19), (4, 19), (-18, -18), (3, 29), (-13, 7), (12, 6)):
        if libre(x, z, 3):
            lampadaire(x, z, SOL[x, z])
    for (x, z), h in SOL.items():
        if not libre(x, z):
            continue
        v, n = B.v(x, z, 7), B(x + 200, z, 5)
        if v < .30 * (.4 + n):
            p(x, h + 1, z, "short_grass")
        elif v > .965:
            p(x, h + 1, z, R.choice(["poppy", "dandelion", "azure_bluet", "oxeye_daisy", "cornflower"]))
        elif v > .945:
            p(x, h + 1, z, f"wildflowers[flower_amount={R.randint(1, 4)},facing=north]")
        elif .5 < v < .512:
            p(x, h + 1, z, "azalea_leaves[persistent=true,distance=1]")
        elif .52 < v < .54:
            p(x, h + 1, z, "bush")
    # mousse et mottes au bord
    for x, z in list(SOL):
        if M.get((x, SOL[x, z], z)) == "grass_block" and any((x + dx, z + dz) not in SOL for dx, dz in COTES.values()) and B.v(x, z, 12) > .6:
            p(x, SOL[x, z], z, "moss_block")


# ------------------------------------------------------------------ raccords calcules comme le jeu
def soutenir():
    """Ce que le jeu casserait : un chemin sous un bloc plein, une lanterne pendue a une dalle."""
    for (x, y, z), e in list(M.items()):
        haut = M.get((x, y + 1, z))
        if e == "dirt_path" and haut and not re.match("lantern|.*carpet", haut):
            M[x, y, z] = "coarse_dirt"
        elif e == "lantern[hanging=true]" and (not haut or "slab" in haut or "stairs" in haut):
            M[x, y + 1, z] = haut.replace("type=top", "type=double") if haut and "slab" in haut else "spruce_planks"


def raccorder():
    for (x, y, z), e in list(M.items()):
        nom, etat = decouper(e)
        genre = "barriere" if nom.endswith("_fence") else "vitre" if nom in ("glass_pane", "iron_bars") else "muret" if nom.endswith("_wall") else None
        if not genre:
            continue
        lie = {}
        for f, (dx, dz) in COTES.items():
            v = M.get((x + dx, y, z + dz))
            n = decouper(v)[0] if v else ""
            meme = n.endswith("_fence") if genre == "barriere" else n in ("glass_pane", "iron_bars") or n.endswith("_wall")
            lie[f] = bool(v) and (meme or (plein(v) and "leaves" not in n and n not in ("melon", "pumpkin", "carved_pumpkin", "barrel")))
        if genre == "muret":
            haut = M.get((x, y + 1, z))
            droit = sorted(f for f in lie if lie[f]) in (["north", "south"], ["east", "west"])
            M[x, y, z] = f"{nom}[" + ",".join(f"{f}={'low' if v else 'none'}" for f, v in lie.items()) + f",up={str(bool(haut) or not droit).lower()}]"
        else:
            M[x, y, z] = f"{nom}[" + ",".join(f"{f}={str(v).lower()}" for f, v in lie.items()) + "]"


# reperes : x, y, z du bloc ou l'on se tient, et le regard (0 = sud, 90 = ouest, 180 = nord, -90 = est)
REPERES = {
    "chambre": (-17.5, 6.0625, -1.5, 180, "le joueur se reveille ici, devant son lit"),
    "chambre-lysa": (-17.5, 6, -3.5, 0, "Lysa, a cote du lit"),
    "chambre-lit": (-15.5, 6, -2.5, 90, "Grelot dort au pied du lit"),
    "auberge": (-23.8, 1, 2.5, -90, "Mere Hilda, derriere son comptoir"),
    "auberge-foyer": (-21.5, 1, -3.5, 180, "Grelot, devant la cheminee, apres le reveil"),
    "place": (4.5, 1, 3.5, 45, "arrivee par /hub, une fois le chapitre 1 lance"),
    "marche": (7.5, 1, 12.0, 180, "Tobin, derriere son etal"),
    "forge": (17.5, 1, -3.0, 90, "Bram, a son enclume"),
    "porte": (-2.0, 1, 20.5, 180, "Garreth, devant la porte du village"),
    "entrainement": (9.5, 1, 17.5, 0, "Lysa, a sa cible"),
    "chef": (0.5, 4, -17.5, 0, "Aldric, devant sa maison"),
    "amarre": (-22.0, 1, -19.5, 90, "l'arche ou l'on amarre les fragments de terre"),
}


def batir():
    terrain()
    chemin([(0, 9), (0, 31)], 1.9)
    chemin([(0, -8), (0, -13)], 1.9)
    chemin([(-7, -6), (-13, -11), (-18, -17), (-23, -20)], 1.7)
    chemin([(-9, 8), (-14, 12), (-15, 16)], 1.4)
    chemin([(9, 8), (12, 13), (12, 18)], 1.4)
    place()
    auberge()
    forge()
    marche()
    maisonnette()
    champ()
    maison_chef()
    chemin([(3, -17), (12, -17), (20, -17)], 1.5)
    moulin()
    entrainement()
    enceinte()
    amarre()
    talus()
    verdure()
    soutenir()
    raccorder()
    return M


# ce qu'un joueur traverse
LIBRES = "air|.*carpet|short_grass|bush|fern|poppy|dandelion|azure_bluet|oxeye_daisy|cornflower|wildflowers|.*_sign|.*torch|redstone_wire"
PANNEAUX = {(-12, 3, 2): "Auberge", (12, 4, -2): "Forge"}

# ou se tient le joueur pour parler, quand 2,3 blocs droit devant ne conviennent pas (enclume, tapis)
DEVANT = {"chambre-lysa": (-17.5, 6.0625, -1.5), "auberge": (-21.6, 1, 2.5), "marche": (7.5, 1, 9.6), "forge": (15, 1, -2.5)}

HUBS = """# Hubs : le monde de chaque village et ses reperes.
# Les chapitres et les personnages citent un repere, jamais des coordonnees : changer de carte,
# c'est remplacer le monde et les positions ci-dessous, sans toucher a l'histoire.
# Fichier ecrit par design/hubs/brumebourg.py : une position se corrige la-bas aussi.
#
# regard : 0 = sud, 90 = ouest, 180 = nord, -90 = est
# devant : ou se place le joueur pour parler a celui qui est la (sans rien : 2,3 blocs devant lui)

brumebourg:
  nom: "Brumebourg"
  monde: hub_brumebourg
  heure: 1200        # heure fixe du village, de 0 a 23999 (0 = lever du soleil, 6000 = midi)
  accueil: place     # le repere ou arrive /hub
  reperes:
"""


def devant(nom):
    if nom in DEVANT:
        return DEVANT[nom]
    x, y, z, lacet, _ = REPERES[nom]
    return x - math.sin(math.radians(lacet)) * 2.3, y, z + math.cos(math.radians(lacet)) * 2.3


def places_libres(m):
    """Un joueur coince dans un bloc verrait la camera de MC GUI changer de place."""
    for nom in REPERES:
        if nom in ("auberge-foyer", "chambre-lit"):     # Grelot ne parle pas
            continue
        for x, y, z in (devant(nom), REPERES[nom][:3]):
            for bx in {math.floor(x - .3), math.floor(x + .3)}:
                for bz in {math.floor(z - .3), math.floor(z + .3)}:
                    for by in (int(y), int(y) + 1):
                        e = m.get((bx, by, bz), "air")
                        if not re.match(LIBRES, e):
                            print("ATTENTION,", nom, "est dans", e, (bx, by, bz))


def hubs_yml(y0):
    lignes = []
    for nom, (x, y, z, lacet, note) in REPERES.items():
        d = f", devant: [{DEVANT[nom][0]}, {y0 + DEVANT[nom][1]}, {DEVANT[nom][2]}]" if nom in DEVANT else ""
        lignes += [f"    # {note}", f"    {nom}: {{x: {x}, y: {y0 + y}, z: {z}, regard: {lacet}{d}}}"]
    return HUBS + "\n".join(lignes) + "\n"


if __name__ == "__main__":
    d = Path(sys.argv[1])
    m = batir()
    places_libres(m)
    assert all("sign" in m[p] for p in PANNEAUX)
    (d / "brumebourg.txt").write_text("".join(f"{x} {y} {z} {e} {PANNEAUX.get((x, y, z), '')}".rstrip() + "\n" for (x, y, z), e in sorted(m.items())))
    (Path(__file__).resolve().parents[2] / "plugin/src/main/resources/hubs.yml").write_text(hubs_yml(80))
    xs, ys, zs = zip(*m)
    print(len(m), "blocs", (min(xs), min(ys), min(zs)), (max(xs), max(ys), max(zs)))
