#!/usr/bin/env python3
"""Les 3 iles de depart de Glyphara : blocs, controle d'egalite et vues 3D.

    python3 design/iles/iles.py        ecrit apercus/lot1/ile-*.png, iles.png et iles.txt

Egalite imposee : meme surface, meme quantite de terre, meme volume, un seul arbre de meme taille, meme coffre.
Repere : le joueur arrive en (0, 1, 0) et regarde le nord (-z), face au golem endormi.
"""
import math
import random
import sys
from collections import Counter
from pathlib import Path

from PIL import Image, ImageDraw

ICI = Path(__file__).resolve().parent
sys.path.insert(0, str(ICI.parent / "commun"))
from rendu_blocs import Vue, decouper, plein  # noqa: E402

APERCUS = ICI.parent.parent / "apercus/lot1"
SURFACE, TERRE, VOLUME, TRONC = 210, 300, 1200, 5


class Bruit:
    """Bruit de valeur lisse, identique a chaque lancement pour une graine donnee."""
    def __init__(self, graine):
        self.g = graine

    def v(self, *p):
        return random.Random(f"{self.g}/{p}").random()

    def __call__(self, x, y, pas):
        x, y = x / pas, y / pas
        i, j = math.floor(x), math.floor(y)
        u, v = x - i, y - j
        u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
        a = self.v(i, j) * (1 - u) + self.v(i + 1, j) * u
        b = self.v(i, j + 1) * (1 - u) + self.v(i + 1, j + 1) * u
        return a * (1 - v) + b * v


class Ile:
    def __init__(self, cle, nom, graine, etirement, sol, peau, veine):
        self.cle, self.nom, self.m = cle, nom, {}
        self.b = Bruit(graine)
        self.r = random.Random(graine)
        self.socle(etirement, sol, peau, veine)

    def socle(self, etir, sol, peau, veine):
        ex, ez = etir
        note = lambda x, z: math.hypot(x / ex, z / ez) - 3.2 * (self.b(x + 50, z + 50, 4) - .5)
        cases = sorted(((note(x, z), x, z) for x in range(-13, 14) for z in range(-13, 14)))[:SURFACE]
        colonnes = {(x, z): n for n, x, z in cases}
        bord = cases[-1][0]
        # epaisseur brute puis ajustee pour que le volume soit exactement VOLUME
        brut = {c: max(.35, (bord - n) / bord) ** 1.45 * (9 + 9 * self.b(c[0], c[1], 3)) for c, n in colonnes.items()}
        bas, haut = .1, 5.
        for _ in range(60):
            k = (bas + haut) / 2
            if sum(max(2, round(b * k)) for b in brut.values()) < VOLUME:
                bas = k
            else:
                haut = k
        prof = {c: max(2, round(b * haut)) for c, b in brut.items()}
        trop = sum(prof.values()) - VOLUME
        for c in sorted(prof, key=lambda c: -prof[c]):
            if trop <= 0:
                break
            prof[c] -= 1
            trop -= 1
        self.colonnes, self.prof = colonnes, prof
        self.colonnes_y0 = {(x, 0, z) for x, z in colonnes}
        for (x, z), p in prof.items():
            for y in range(0, -p, -1):
                self.m[x, y, z] = "stone"
        # terre : d'abord la surface (ou juste dessous pour le sable), puis la couche suivante, depuis le centre
        self.sol = sol
        reste = TERRE
        couches = (0, -1, -2) if sol != "sand" else (-1, -2)
        for y in couches:
            for c in sorted(colonnes, key=lambda c: colonnes[c]):
                if reste and (c[0], y, c[1]) in self.m:
                    self.m[c[0], y, c[1]] = sol if y == 0 else "dirt"
                    reste -= 1
        if sol == "sand":
            for x, z in colonnes:
                self.m[x, 0, z] = "sand"
        for (x, y, z), e in list(self.m.items()):
            if e == "stone":
                n = self.b(x * 1.3 + y * .7 + 100, z * 1.3 - y * .9 + 100, 3)
                if n > .66:
                    self.m[x, y, z] = peau
                elif n < .24:
                    self.m[x, y, z] = veine

    def pose(self, x, y, z, e):
        self.m[x, y, z] = e

    def colonne(self, x, z, *etats, y=1):
        for i, e in enumerate(etats):
            self.pose(x, y + i, z, e)

    def libre(self, x, z):
        return (x, 0, z) in self.m and (x, 1, z) not in self.m

    def golem(self, x, z, corps, taille, mousse, escalier, dalle):
        """Golem endormi, enfoui jusqu'au torse : epaules, tete de 5 x 4 x 4 a visiere, deux yeux de jade. Regarde le sud (z = face)."""
        for dx in range(-4, 5):                                     # torse et epaules
            for dz in range(-3, 0):
                if abs(dx) == 4 and dz == -3:
                    continue
                for y in range(-1, 2 + (abs(dx) < 4)):
                    if (x + dx, 0, z + dz) in self.colonnes_y0 or y > 0 or abs(dx) < 4:
                        self.pose(x + dx, y, z + dz, corps)
        for cote, regard in ((-1, "east"), (1, "west")):            # epaules arrondies
            self.pose(x + 4 * cote, 2, z - 2, f"{escalier}[facing={regard},half=bottom]")
            self.pose(x + 4 * cote, 2, z - 1, f"{escalier}[facing={regard},half=bottom]")
        for dx in range(-2, 3):                                     # tete
            for dz in range(-3, 1):
                for y in range(3, 7):
                    if y == 6 and (abs(dx) == 2 or dz == -3):
                        continue
                    self.pose(x + dx, y, z + dz, corps)
        for dx in range(-2, 3):                                     # machoire en retrait, visiere en avant
            self.pose(x + dx, 3, z, f"{escalier}[facing=north,half=top]")
            self.pose(x + dx, 6, z + 1, f"{dalle}[type=top]")
        for dx in range(-2, 3):
            self.pose(x + dx, 6, z, corps if abs(dx) < 2 else f"{dalle}[type=bottom]")
        for dx in (-1, 1):
            self.pose(x + dx, 5, z, "verdant_froglight[axis=z]")
            self.pose(x + dx, 4, z, taille)
        self.pose(x, 4, z, taille)
        self.pose(x, 1, z - 1, taille)                              # glyphe du torse
        self.pose(x - 2, 1, z - 1, taille)
        self.pose(x + 2, 1, z - 1, taille)
        for dx, y, dz in ((-2, 5, -1), (-2, 4, -2), (1, 6, -1), (0, 6, -2), (2, 3, -1), (2, 4, -2), (-3, 2, -1), (3, 2, -2), (3, 1, -1), (-1, 0, -1), (-4, 1, -2)):
            self.pose(x + dx, y, z + dz, mousse)
        # main sortie du sol, paume ouverte
        mx, mz = x - 5, z + 2
        self.pose(mx, 1, mz, corps)
        self.pose(mx + 1, 1, mz, mousse)
        self.pose(mx, 2, mz, f"{escalier}[facing=east,half=bottom]")
        self.pose(mx + 1, 2, mz, f"{escalier}[facing=west,half=bottom]")

    def bac_generateur(self, x, z, pierre, escalier_est, escalier_ouest):
        """Rigole de 4 cases, prete a recevoir l'eau (a gauche) et la lave (a droite)."""
        for dx in range(-1, 5):
            for dz in (-1, 0, 1):
                self.pose(x + dx, 0, z + dz, pierre)
                for y in (-1, -2):
                    self.m.setdefault((x + dx, y, z + dz), "stone")
        for dx in range(4):
            self.m.pop((x + dx, 0, z))
            self.pose(x + dx, -1, z, pierre)
        self.m.pop((x + 1, -1, z))          # l'eau tombe ici et ne touche pas la lave
        self.pose(x + 1, -2, z, pierre)

    def arche(self, x, z, brique, use, escalier, dalle, hauteur=4):
        """Arche brisee, dans l'axe est-ouest."""
        self.colonne(x, z, *[use if i % 2 else brique for i in range(hauteur)])
        self.colonne(x + 4, z, *[brique if i % 3 else use for i in range(hauteur - 1)])
        self.pose(x + 1, hauteur, z, f"{escalier}[facing=west,half=top]")
        self.pose(x, hauteur + 1, z, brique)
        self.pose(x + 1, hauteur + 1, z, use)
        self.pose(x + 2, hauteur + 1, z, f"{dalle}[type=bottom]")
        self.pose(x + 4, hauteur, z, f"{dalle}[type=bottom]")
        self.pose(x + 3, 1, z + 1, f"{escalier}[facing=south,half=bottom]")

    def chene(self, x, z, tronc, feuille):
        self.colonne(x, z, *[f"{tronc}[axis=y]"] * TRONC)
        for y, r in ((4, 2), (5, 2), (6, 1), (7, 1)):
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    coin = abs(dx) == r and abs(dz) == r
                    if coin and (y == 7 or self.b.v(x + dx, y, z + dz) < .55):
                        continue
                    self.m.setdefault((x + dx, y, z + dz), feuille)

    def acacia(self, x, z):
        for i, (dx, y) in enumerate(((0, 1), (0, 2), (0, 3), (1, 4), (2, 5))):
            self.pose(x + dx, y, z, "acacia_log[axis=y]")
        for y, r in ((6, 1), (5, 3)):
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if abs(dx) + abs(dz) <= r + (1 if r > 1 else 1) and not (abs(dx) == r and abs(dz) == r):
                        self.m.setdefault((x + 2 + dx, y, z + dz), "acacia_leaves")

    def champignon_geant(self, x, z, h=5):
        self.colonne(x, z, *["mushroom_stem"] * h)
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                bord = max(abs(dx), abs(dz)) == 2
                if not bord:
                    self.pose(x + dx, h + 1, z + dz, "red_mushroom_block")
                elif not (abs(dx) == 2 and abs(dz) == 2):
                    for y in (h - 1, h):
                        self.pose(x + dx, y, z + dz, "red_mushroom_block")

    def semer(self, plantes, n):
        cases = [(x, z) for x, z in self.colonnes if self.libre(x, z) and self.m[x, 0, z] == self.sol and max(abs(x), abs(z)) > 1]
        self.r.shuffle(cases)
        for (x, z), p in zip(cases[:n], (p for _ in range(99) for p in plantes)):
            self.pose(x, 1, z, p)

    def dessous(self, pointes, n):
        for (x, z), p in sorted(self.prof.items(), key=lambda c: self.b.v(c[0], "p"))[:n]:
            y = -p
            if (x, y, z) not in self.m:
                self.pose(x, y, z, pointes[self.r.randrange(len(pointes))])

    def egaliser(self):
        """Derniere etape : exactement TERRE blocs de terre, en echangeant terre et pierre sous la surface."""
        compte = lambda: sum(decouper(e)[0] in TERREUX for e in self.m.values())
        for y in (-1, -2, -3):
            for x, z in sorted(self.colonnes, key=lambda c: self.colonnes[c], reverse=compte() > TERRE):
                ecart = TERRE - compte()
                if ecart > 0 and self.m.get((x, y, z)) in ("stone", "andesite", "granite", "tuff", "calcite", "sandstone", "mossy_cobblestone"):
                    self.m[x, y, z] = "dirt"
                elif ecart < 0 and self.m.get((x, y, z)) == "dirt":
                    self.m[x, y, z] = "stone"

    def potager(self, cases, sous):
        """Coin d'herbe labourable : ni le sable ni le mycelium ne se labourent."""
        for x, z in cases:
            self.pose(x, 0, z, "grass_block[snowy=false]")
            self.m[x, -1, z] = sous

    def commun(self, coffre):
        x, z = coffre
        self.pose(x, 1, z, "chest[facing=west]")


def prairie():
    i = Ile("prairie", "Prairie", "glyphara-prairie-3", (1.12, .95), "grass_block[snowy=false]", "andesite", "mossy_cobblestone")
    i.golem(-1, -4, "stone_bricks", "chiseled_stone_bricks", "mossy_stone_bricks", "stone_brick_stairs", "stone_brick_slab")
    i.bac_generateur(-6, 3, "polished_andesite", None, None)
    i.chene(6, -2, "oak_log", "oak_leaves")
    i.arche(1, 6, "stone_bricks", "mossy_stone_bricks", "stone_brick_stairs", "stone_brick_slab", 3)
    i.commun((4, 1))
    i.semer(["short_grass", "poppy", "short_grass", "oxeye_daisy", "short_grass", "cornflower", "dandelion", "short_grass"], 34)
    i.dessous(["hanging_roots", "pointed_dripstone[vertical_direction=down]"], 18)
    i.egaliser()
    return i


def desert():
    i = Ile("desert", "Désert", "glyphara-desert-5", (1., 1.06), "sand", "sandstone", "granite")
    i.golem(-1, -4, "cut_sandstone", "chiseled_sandstone", "smooth_sandstone", "sandstone_stairs", "sandstone_slab")
    i.bac_generateur(-6, 3, "polished_granite", None, None)
    i.acacia(5, -2)
    i.arche(1, 6, "cut_sandstone", "chiseled_sandstone", "sandstone_stairs", "sandstone_slab", 3)
    i.commun((4, 1))
    for x, z, h in ((-7, 0, 3), (-5, 0, 1), (7, 3, 2)):
        if i.libre(x, z):
            i.colonne(x, z, *["cactus"] * h)
    # potager : la terre, partout sous le sable, est visible ici
    i.potager([(x, z) for x in range(2, 6) for z in (3, 4)], "sand")
    i.semer(["dead_bush", "short_dry_grass", "tall_dry_grass"], 14)
    i.dessous(["pointed_dripstone[vertical_direction=down]"], 14)
    i.egaliser()
    return i


def champignons():
    i = Ile("champignons", "Mycélium", "glyphara-champi-2", (1.02, 1.02), "mycelium[snowy=false]", "tuff", "calcite")
    i.golem(-1, -4, "tuff_bricks", "chiseled_tuff", "moss_block", "tuff_brick_stairs", "tuff_brick_slab")
    i.bac_generateur(-6, 3, "polished_tuff", None, None)
    i.chene(6, -2, "birch_log", "birch_leaves")
    i.champignon_geant(-6, 0)
    i.potager([(x, z) for x in range(2, 6) for z in (3, 4)], "dirt")
    i.arche(1, 6, "tuff_bricks", "chiseled_tuff_bricks", "tuff_brick_stairs", "tuff_brick_slab", 3)
    i.commun((4, 1))
    i.semer(["red_mushroom", "brown_mushroom", "brown_mushroom"], 16)
    i.dessous(["hanging_roots", "pointed_dripstone[vertical_direction=down]"], 18)
    i.egaliser()
    return i


TEINTES = {"prairie": ((145, 189, 89), (119, 171, 47)), "desert": ((191, 183, 85), (174, 164, 42)), "champignons": ((80, 122, 50), (89, 174, 48))}
CIEL = {"prairie": ("#9CC7D8", "#E9E3CC"), "desert": ("#D9B98C", "#F4E6C6"), "champignons": ("#8E9A93", "#D8D3C3")}
TERREUX = {"dirt", "grass_block", "mycelium"}
INTERDITS = {"iron", "gold", "diamond", "emerald", "coal", "lapis", "redstone", "netherite", "ancient"}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def degrade(taille, a, b):
    im = Image.new("RGB", (1, 64))
    im.putdata([tuple(round(x + (y - x) * i / 63) for x, y in zip(rgb(a), rgb(b))) for i in range(64)])
    return im.resize(taille, Image.BICUBIC).convert("RGBA")


def controle(iles):
    lignes, ok = ["Iles de depart : controle d'egalite", ""], True
    tous = {}
    for i in iles:
        c = Counter(decouper(e)[0] for e in i.m.values())
        # le golem, le bac et l'arche remplacent des blocs du socle : on compte le resultat final
        tous[i.cle] = {"surface": sum((x, 0, z) in i.m for x in range(-15, 16) for z in range(-15, 16)),
                       "terre": sum(n for k, n in c.items() if k in TERREUX), "troncs": sum(n for k, n in c.items() if k.endswith("_log")),
                       "coffres": c["chest"], "blocs": len(i.m),
                       "interdits": sum(n for k, n in c.items() if set(k.split("_")) & INTERDITS)}
    for mesure in next(iter(tous.values())):
        v = [t[mesure] for t in tous.values()]
        tol = {"troncs": 0, "terre": 0, "coffres": 0, "interdits": 0}.get(mesure, .08)
        bon = max(v) - min(v) <= tol * max(v) and (mesure != "interdits" or not any(v))
        ok &= bon
        lignes.append(f"[{'OK' if bon else 'ECART'}] {mesure:10s} " + "  ".join(f"{k} {t[mesure]}" for k, t in tous.items()))
    for i in iles:
        xs, ys, zs = zip(*i.m)
        arrivee = plein(i.m.get((0, 0, 0))) and not any((0, y, 0) in i.m for y in (1, 2, 3))
        rayon = max(max(map(abs, xs)), max(map(abs, zs)))
        ok &= arrivee and rayon <= 24
        lignes.append(f"[{'OK' if arrivee and rayon <= 24 else 'ECART'}] {i.cle} : {max(xs) - min(xs) + 1} x {max(zs) - min(zs) + 1} x {max(ys) - min(ys) + 1} blocs, "
                      f"arrivee degagee, rayon {rayon} (limite 24)")
    return ok, "\n".join(lignes) + "\n"


def main():
    iles = [prairie(), desert(), champignons()]
    ok, texte = controle(iles)
    APERCUS.mkdir(parents=True, exist_ok=True)
    (APERCUS / "iles.txt").write_text(texte)
    print(texte)
    for i in iles:
        herbe, feuille = TEINTES[i.cle]
        fixes = {"birch_leaves": (128, 167, 85)}
        teinte = lambda n, h=herbe, f=feuille: fixes.get(n, f) if n.endswith("leaves") else h
        for lacet, suffixe in ((38, ""), (218, "-dos")):
            im = Vue(i.m, teinte, lacet=lacet, tangage=30, px=64).image()
            im = im.resize((im.width // 2, im.height // 2), Image.LANCZOS)
            fond = degrade(im.size, *CIEL[i.cle])
            fond.alpha_composite(im)
            fond.convert("RGB").save(APERCUS / f"ile-{i.cle}{suffixe}.png")
            if not suffixe:
                im.save(ICI / f"build-{i.cle}.png")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
