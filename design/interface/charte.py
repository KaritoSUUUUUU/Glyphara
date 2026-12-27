#!/usr/bin/env python3
"""Charte graphique de Glyphara : palette, glyphes, pierre, scenes du tutoriel. Tout est dessine ici, rien n'est repris de SAO.

    python3 design/interface/charte.py     ecrit les images des pages (plugin/src/main/resources/pages), les fonds et les icones Nexo des menus
"""
import json
import random
import sys
import zipfile
from pathlib import Path

import yaml
from PIL import Image, ImageDraw, ImageFont

ICI = Path(__file__).resolve().parent
DESIGN = ICI.parent
sys.path[:0] = [str(DESIGN / "commun"), str(DESIGN / "iles")]
from rendu_blocs import NOMS, Vue, texture  # noqa: E402

SORTIE = DESIGN.parent / "plugin/src/main/resources/pages"
TEXTES = DESIGN.parent / "plugin/src/main/resources/textes"
NEXO = DESIGN / "nexo"
APERCUS = DESIGN.parent / "apercus/lot1"

PALETTE = {
    "calcaire-clair": "#DDD6C4", "calcaire": "#C6BEA9", "calcaire-ombre": "#A39A85", "taille": "#7C7462",   # pierre des panneaux
    "encre": "#2B2822", "encre-douce": "#5A5346",                                                          # textes
    "basalte": "#37332B", "basalte-clair": "#4C473C", "craie": "#F3EEDF",                                  # cases, boutons
    "jade": "#1C8A66", "jade-vif": "#5FE3B0", "mousse": "#66803F", "laiton": "#C98F2E", "rouille": "#A5432F",
    "gres": "#C27B3A", "braise": "#D8502B", "givre": "#4A9CC2", "orage": "#7D62BE",                         # les 4 elements
}

# 24 glyphes, 9 x 9. Regle de l'alphabet : un trait porteur, jamais ferme d'un seul tenant, et un point ou une coupure.
GLYPHES = {
    "glyphara": "....#....|...#.#...|..#......|.#..#..#.|#..###..#|.#..#..#.|......#..|...#.#...|....#....",
    "terre":    "#########|.........|.#######.|.#.....#.|..#...#..|..#.#.#..|...#.#...|...#.#...|....#....",
    "feu":      "....#....|...##....|...#.#...|..#..#...|..#.#.#..|.#..#..#.|.#.....#.|..#...#..|...#.#...",
    "eau":      "....#....|....#....|.##...##.|#..#.#..#|....#....|.##...##.|#..#.#..#|.........|..#####..",
    "air":      "..#####..|.#.....#.|.....#..#|...##.#.#|..#....#.|..#...#..|...###...|.........|#######..",
    "prairie":  "......###|....##..#|...#...#.|..#..#.#.|..#.#..#.|..##..#..|..#.##...|.#.......|#........",
    "desert":   "....#....|.#.....#.|...###...|..#...#..|#.#.#.#.#|..#...#..|...###...|.#.....#.|....#....",
    "champignons": "..#####..|.#.....#.|#..#....#|#.....#.#|####.####|...#.#...|...#.#...|...#.#...|..#...#..",
    "coffre":   ".#######.|#.......#|#.......#|####.####|#...#...#|#.......#|#.......#|#.......#|.###.###.",
    "lave":     ".#.....#.|.#..#..#.|.#.###.#.|.#..#..#.|.#.....#.|..#...#..|...#.#...|.........|..#####..",
    "pioche":   "..#####..|.......#.|.....#..#|....#...#|...#....#|..#......|.#.......|#........|.........",
    "pousse":   ".##...##.|#..#.#..#|#...#...#|.##.#.##.|....#....|....#....|.........|..#####..|.#.....#.",
    "agrandir": "##.....##|#.......#|....#....|....#....|..##.##..|....#....|....#....|#.......#|##.....##",
    "ami":      "..#...#..|.#.#.#.#.|..#...#..|.........|.###.###.|#...#...#|#...#...#|....#....|#...#...#",
    "regle":    ".#######.|.#.......|.#.####..|.#.......|.#.###...|.#.......|.#.####..|........#|.#######.",
    "valide":   "........#|.......#.|......#..|.....#...|#...#....|.#.#.....|..#......|.........|.#######.",
    "generateur": "#.......#|.#.....#.|..#...#..|.........|...###...|...#.#...|...##....|.........|####.####",
    "minerai":    "######.##|#.......#|#..#....#|#......#.|#....#..#|#.#.....#|#....#..#|#........|###.#####",
    "commande":   ".#.......|..#......|...#.....|....#....|...#.....|..#......|.#.......|.........|....#####",
    "wiki":       ".........|###...###|#..#.#..#|#...#...#|#.......#|#...#...#|###.#.###|...#.#...|....#....",
    "palier":     ".......##|.......#.|.....###.|.....#...|...###...|...#.....|.###.....|.#.......|##......#",
    "classement": "....#....|.........|...###...|...#.#...|####.#...|#....#...|#....####|#.......#|##.###.##",
    "valeur":     "..#####..|.#.....#.|#..###..#|.#..#..#.|..#...#..|...#.#...|....#....|.........|..#####..",
    "boutique":   "....#....|.#######.|.#..#..#.|#.#...#.#|###.#.###|....#....|....#....|.........|..#####..",
    "butin":      ".......##|......#.#|.....#.#.|....#.#..|.#.#.#...|..#.#....|...#.....|.#..#....|#........",
    "arbre":      "...###...|..#...#..|.#..#..#.|.#.....#.|..##.##..|....#....|....#....|.........|..#####..",
    "animal":     "...#.#...|.#.#.#.#.|.#.....#.|...###...|..#...#..|.#..#..#.|.#.....#.|..##.##..|.........",
    "lanterne":   "...###...|...#.#...|.#######.|.#.....#.|.#..#..#.|.#.###.#.|.#.....#.|.........|.#######.",
    "chercher":   "..###....|.#...#...|#.....#..|#..#..#..|#........|.#...#...|..###.#..|.......#.|........#",
}


def rgb(h, a=255):
    return int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a


def glyphe(nom, couleur, zoom=1):
    im = Image.new("RGBA", (9, 9))
    for y, l in enumerate(GLYPHES[nom].split("|")):
        for x, c in enumerate(l):
            if c == "#":
                im.putpixel((x, y), rgb(couleur))
    return im.resize((9 * zoom, 9 * zoom), Image.NEAREST)


def pierre(cote, tons, graine, taches=26, contraste=.5):
    """Tuile de pierre qui se raccorde : grandes plages calmes, quelques grains."""
    r = random.Random(graine)
    im = Image.new("RGBA", (cote, cote), rgb(tons[0]))
    for _ in range(taches):
        x, y, l, c = r.randrange(cote), r.randrange(cote), r.randint(3, 12), rgb(tons[1 + (r.random() < contraste)])
        for dy in range(r.randint(1, 3)):
            for dx in range(dy, l - dy * r.randint(0, 2)):
                im.putpixel(((x + dx) % cote, (y + dy) % cote), c)
    return im


def mousse(l, h, graine, sens):
    """Touffe de mousse pour un angle de panneau, en pixels."""
    r = random.Random(graine)
    im = Image.new("RGBA", (l, h))
    tons = [rgb("#4F6630"), rgb(PALETTE["mousse"]), rgb("#86A052")]
    for x in range(l):
        prof = int((1 - x / l) ** 1.5 * h * (.6 + .5 * r.random()))
        for y in range(prof):
            im.putpixel((x, y), tons[min(2, max(0, int((1 - y / h) * 2.2 + r.random() - .3)))])
    return im if sens > 0 else im.transpose(Image.ROTATE_180)


# ------------------------------------------------------------------ scenes du tutoriel
def sol(m, x0, x1, z0, z1, dessus="grass_block[snowy=false]"):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            m[x, 0, z], m[x, -1, z] = dessus, "dirt"
            if (x + z) % 2 or x0 < x < x1:
                m[x, -2, z] = "stone"


def rigole(eau=0, lave=False, pierre_neuve=False, glace=False):
    m = {}
    sol(m, -2, 5, -2, 2)
    for x in range(-1, 5):
        for z in (-1, 0, 1):
            m[x, 0, z] = "polished_andesite"
    for x in range(4):
        del m[x, 0, 0]
        m[x, -1, 0] = "polished_andesite"
    m[1, -2, 0] = "polished_andesite"
    del m[1, -1, 0]
    if glace:
        m[0, 0, 0] = "ice"
    if eau:
        m[0, 0, 0], m[1, 0, 0], m[1, -1, 0] = "water", "water[niveau=12]", "water"
    if lave:
        m[3, 0, 0] = "lava"
    if pierre_neuve:
        m[2, 0, 0] = "cobblestone"
    return m


def scenes():
    import iles
    s = {"1-ile": iles.prairie().m}
    m = {}
    sol(m, -2, 2, -2, 2)
    m[0, 1, 0] = "chest[facing=south]"
    m[-2, 1, -1], m[2, 1, 1], m[-1, 1, 2] = "short_grass", "poppy", "dandelion"
    s["2-coffre"] = m
    s["3-eau"] = rigole(glace=True)
    s["4-lave"] = rigole(eau=1, lave=True)
    s["5-pierre"] = rigole(eau=1, lave=True, pierre_neuve=True)
    m = {}
    sol(m, -3, 3, -2, 2)
    for x in range(-2, 2):
        for z in (-1, 1):
            m[x, 0, z] = "farmland[moisture=7]"
            m[x, 1, z] = f"wheat[age={7 if x < 0 else 4}]"
        m[x, 0, 0] = "water"
    m[3, 1, 0] = "oak_sapling[stage=0]"
    s["6-pousse"] = m
    m = {}
    sol(m, -3, 0, -2, 2)
    for x in range(1, 5):
        for z in range(-1, 2):
            if x < 4 or z == 0:
                m[x, 0, z] = "cobblestone"
    m[-2, 1, -1], m[-3, 1, 1] = "short_grass", "cornflower"
    s["7-agrandir"] = m
    m = {}
    sol(m, -4, -1, -2, 1)
    for x in range(2, 6):
        for z in range(-2, 2):
            m[x, 0, z], m[x, -1, z] = "sand", "dirt"
    for x in (0, 1):
        m[x, 0, 0] = "oak_slab[type=top]"
    m[-3, 1, -1], m[4, 1, -1] = "campfire[lit=true]", "cactus"
    m[-2, 1, 1] = "poppy"
    s["8-ami"] = m
    return s


def dessiner_scenes():
    def teinte(n):
        return {"water": (63, 118, 228), "lava": (255, 255, 255)}.get(n, (119, 171, 47) if n.endswith("leaves") else (145, 189, 89))
    for nom, m in scenes().items():
        im = Vue(m, teinte, lacet=38, tangage=34, px=96).image(marge=0)
        im = im.crop(im.getbbox())
        k = min(760 / im.width, 480 / im.height)
        im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
        fond = Image.new("RGBA", (800, 520))
        fond.alpha_composite(im, ((800 - im.width) // 2, (520 - im.height) // 2))
        fond.save(SORTIE / f"scene-{nom}.png")


# ------------------------------------------------------------------ menu coffre, en double resolution
def police(t):
    jar = zipfile.ZipFile(DESIGN.parent / "livraisons/lot0b-mcgui/volume/plugins/MCGUI-0.9.1.jar")
    return ImageFont.truetype(jar.open("fonts/MacsMinecraft-Regular.ttf"), t)


def cadre(im, x, y, l, h, creux):
    d = ImageDraw.Draw(im)
    a, b = (PALETTE["taille"], PALETTE["calcaire-clair"]) if creux else (PALETTE["calcaire-clair"], PALETTE["taille"])
    d.rectangle((x, y, x + l - 1, y + h - 1), fill=rgb(b))
    d.rectangle((x, y, x + l - 3, y + h - 3), fill=rgb(a))


def coffre_creation():
    """Fond de menu 9 x 5 : trois tableaux de 3 x 4 cases et une ligne de choix. Inventaire du joueur dessous."""
    e, lignes = 2, 5
    l, h = 176 * e, (114 + lignes * 18) * e
    tuile = pierre(64, (PALETTE["calcaire"], "#BCB49E", "#CDC6B2"), 4, 9, .8)
    im = Image.new("RGBA", (l, h), rgb(PALETTE["encre"]))
    for x in range(0, l, 64):
        for y in range(0, h, 64):
            im.paste(tuile, (x, y))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb(PALETTE["encre"]), width=2)
    d.rectangle((2, 2, l - 3, 5), fill=rgb(PALETTE["calcaire-clair"]))
    d.rectangle((2, 2, 5, h - 3), fill=rgb(PALETTE["calcaire-clair"]))
    d.rectangle((2, h - 6, l - 3, h - 3), fill=rgb(PALETTE["taille"]))
    d.rectangle((l - 6, 2, l - 3, h - 3), fill=rgb(PALETTE["taille"]))
    for n, (cle, nom, ciel) in enumerate((("prairie", "Prairie", "#8FBBC9"), ("desert", "Désert", "#DDBE92"), ("champignons", "Mycélium", "#8A968F"))):
        x, y = (7 + 54 * n) * e, 17 * e
        cadre(im, x + 1, y + 1, 54 * e - 2, 72 * e - 2, True)
        vue = Image.new("RGBA", (54 * e - 6, 72 * e - 6), rgb(ciel))
        ile = Image.open(DESIGN / f"iles/build-{cle}.png")
        ile = ile.crop(ile.getbbox())
        ile.thumbnail((vue.width - 4, vue.height - 18), Image.LANCZOS)
        vue.alpha_composite(ile, ((vue.width - ile.width) // 2, (vue.height - ile.height) // 2 - 4))
        im.paste(vue, (x + 3, y + 3))
        by = y + 72 * e
        cadre(im, x + 1, by + 2, 54 * e - 2, 18 * e - 3, False)
        d.rectangle((x + 3, by + 4, x + 54 * e - 4, by + 18 * e - 4), fill=rgb(PALETTE["basalte"]))
        f = police(16)
        d.text((x + 54 * e / 2, by + 18 * e / 2 + 1), nom, font=f, fill=rgb(PALETTE["craie"]), anchor="mm")
    for lg in range(4):
        for c in range(9):
            x, y = (7 + 18 * c) * e, ((lignes * 18 + 30 + 18 * lg) if lg < 3 else (lignes * 18 + 88)) * e
            cadre(im, x, y, 18 * e, 18 * e, True)
            d.rectangle((x + 2, y + 2, x + 18 * e - 3, y + 18 * e - 3), fill=rgb("#B3AB96"))
    declarer("glyphara_gui.yml", "Fond du menu de creation d'ile, place dans le titre du coffre par le plugin Glyphara.", tuiles(im, "creation"))
    # apercu : le titre et « Inventaire » sont ecrits par le jeu, pas par le fond
    d.text((8 * e, 6 * e - 2), "Choisis ton île", font=police(16), fill=rgb(PALETTE["encre"]))
    d.text((8 * e, (lignes * 18 + 20) * e - 2), "Inventaire", font=police(16), fill=rgb("#404040"))
    im.resize((l * 2, h * 2), Image.NEAREST).convert("RGB").save(APERCUS / "coffre-creation-ile.png")


# ------------------------------------------------------------------ icones d'objets des pages
OBJETS = ("cobblestone coal_ore copper_ore iron_ore redstone_ore lapis_ore gold_ore diamond_ore emerald_ore "       # generateur
          "grass_block cactus red_mushroom lava_bucket ice wheat_seeds oak_sapling acacia_sapling birch_sapling sugar_cane bread").split()
OBJETS += [b.lower() for f in yaml.safe_load((DESIGN.parent / "plugin/src/main/resources/valeurs.yml").read_text())["familles"].values() for b in f["blocs"]
           if b.lower() not in OBJETS]      # les blocs qui ont une valeur : pages « Valeurs » du wiki


BOUTIQUE = yaml.safe_load((DESIGN.parent / "plugin/src/main/resources/boutique.yml").read_text())["rayons"]
OBJETS += [a.lower() for r in BOUTIQUE.values() for a in r["articles"] if a.lower() not in OBJETS]     # les articles de la boutique


def bloc(nom, cote):
    """Un bloc comme dans une case d'inventaire."""
    im = Vue({(0, 0, 0): nom}, lambda n: (145, 189, 89), lacet=45, tangage=30, px=160).image(marge=0)
    im = im.crop(im.getbbox())
    k = cote / max(im.size)
    im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
    r = Image.new("RGBA", (cote, cote))
    r.alpha_composite(im, ((cote - im.width) // 2, (cote - im.height) // 2))
    return r


def objet(nom, cote):
    """Un objet comme dans l'inventaire : sa texture plate s'il en a une, sinon son bloc."""
    for plat in (f"item/{nom}", f"block/{nom}" if nom.endswith(("sapling", "mushroom")) else ""):
        if f"assets/minecraft/textures/{plat}.png" in NOMS:
            t = texture(plat)
            t = t.crop(t.getbbox())
            k = cote // max(t.size)         # agrandi d'un nombre entier : les pixels restent carres
            r = Image.new("RGBA", (cote, cote))
            r.alpha_composite(t.resize((t.width * k, t.height * k), Image.NEAREST), ((cote - t.width * k) // 2, (cote - t.height * k) // 2))
            return r
    return bloc(nom + ("[snowy=false]" if nom == "grass_block" else ""), cote)


# ------------------------------------------------------------------ menu du generateur, 9 x 6
def texte(d, x, y, t, taille, couleur, ancre="la", ombre=None):
    if ombre:
        d.text((x + taille // 8, y + taille // 8), t, font=police(taille), fill=rgb(ombre), anchor=ancre)
    d.text((x, y), t, font=police(taille), fill=rgb(couleur), anchor=ancre)


PIERRE_CLAIRE = "#B3AB96"
JADE = (PALETTE["jade"], "#45B68D", "#0E5A41", PALETTE["craie"])
BASALTE = (PALETTE["basalte"], "#6A6353", "#1F1C17", PALETTE["craie"])
ETEINT = (PALETTE["calcaire-ombre"], PALETTE["taille"], PALETTE["taille"], PALETTE["encre-douce"])


class Fond:
    """Fenetre de coffre en calcaire, en double resolution, avec l'inventaire du joueur dessous. Les lignes se comptent a partir de 0."""
    E = 2

    def __init__(self, lignes):
        e = self.E
        l, h = 176 * e, (114 + lignes * 18) * e
        self.im = Image.new("RGBA", (l, h))
        tuile = pierre(64, (PALETTE["calcaire"], "#BCB49E", "#CDC6B2"), 4, 9, .8)
        for x in range(0, l, 64):
            for y in range(0, h, 64):
                self.im.paste(tuile, (x, y))
        self.d = d = ImageDraw.Draw(self.im)
        d.rectangle((0, 0, l - 1, h - 1), outline=rgb(PALETTE["encre"]), width=2)
        d.rectangle((2, 2, l - 3, 5), fill=rgb(PALETTE["calcaire-clair"]))
        d.rectangle((2, 2, 5, h - 3), fill=rgb(PALETTE["calcaire-clair"]))
        d.rectangle((2, h - 6, l - 3, h - 3), fill=rgb(PALETTE["taille"]))
        d.rectangle((l - 6, 2, l - 3, h - 3), fill=rgb(PALETTE["taille"]))
        for lg in range(4):
            for c in range(9):
                self._case(c, ((lignes * 18 + 30 + 18 * lg) if lg < 3 else (lignes * 18 + 88)) * e, PIERRE_CLAIRE)

    def _case(self, c, y, couleur):
        e = self.E
        x = (7 + 18 * c) * e
        cadre(self.im, x, y, 18 * e, 18 * e, True)
        self.d.rectangle((x + 2, y + 2, x + 18 * e - 3, y + 18 * e - 3), fill=rgb(couleur))

    def case(self, c, ligne, couleur):
        self._case(c, (17 + 18 * ligne) * self.E, couleur)

    def bouton(self, c, n, ligne, t, tons):
        e, (couleur, clair, ombre, encre) = self.E, tons
        x, y, lb, hb = (7 + 18 * c) * e + 1, (17 + 18 * ligne) * e + 1, 18 * n * e - 2, 18 * e - 2
        self.d.rectangle((x, y, x + lb - 1, y + hb - 1), fill=rgb(PALETTE["encre"]))
        self.d.rectangle((x + 2, y + 2, x + lb - 3, y + hb - 3), fill=rgb(ombre))
        self.d.rectangle((x + 2, y + 2, x + lb - 5, y + hb - 5), fill=rgb(clair))
        self.d.rectangle((x + 4, y + 4, x + lb - 5, y + hb - 5), fill=rgb(couleur))
        texte(self.d, x + lb / 2, y + hb / 2 + 1, t, 16, encre, "mm")

    def libelle(self, c, ligne, t):
        """ligne : 1.5 ecrit entre la ligne 1 et la ligne 2."""
        texte(self.d, (8 + 18 * c) * self.E, (17 + 18 * ligne) * self.E + 1, t, 16, PALETTE["encre"], "lm")


def fond_generateur(dernier):
    """9 x 6. Deux versions : avec un niveau suivant, ou au dernier niveau."""
    f = Fond(6)
    for c in range(9):
        f.case(c, 0, PALETTE["basalte"])
        f.case(c, 2, PIERRE_CLAIRE)
        if not dernier:
            f.case(c, 4, PIERRE_CLAIRE)
    f.libelle(0, 1.5, "Maintenant, sur 100 blocs")
    f.libelle(0, 4 if dernier else 3.5, "C'est le dernier niveau." if dernier else "Ensuite, sur 100 blocs")
    f.bouton(0, 3, 5, "Retour", BASALTE)
    f.bouton(3, 6, 5, *(("Niveau maximum", ETEINT) if dernier else ("Améliorer", JADE)))
    return f.im


def fond_palier(etat):
    """9 x 4. pret : le bouton s'allume ; attente : il manque quelque chose ; max : dernier palier. Cases : voir MenuPalier."""
    f = Fond(4)
    for c in range(9):
        f.case(c, 0, PALETTE["basalte"])
        if c != 6 and (etat != "max" or c in (0, 7, 8)):
            f.case(c, 2, PIERRE_CLAIRE if c < 6 else PALETTE["basalte"])
    if etat == "max":
        f.libelle(0, 1.5, "C'est le dernier palier.")
    else:
        f.libelle(0, 1.5, "Il te faut")
        f.libelle(3, 1.5, "Tu gagnes")
    f.bouton(0, 3, 3, "Retour", BASALTE)
    f.bouton(3, 6, 3, "Dernier palier" if etat == "max" else "Passer le palier", JADE if etat == "pret" else ETEINT)
    return f.im


def tuile_niveau(n, etat):
    """Icone 16 x 16 en double resolution. passe : chiffre jade ; actuel : case jade ; futur : chiffre eteint."""
    im = Image.new("RGBA", (32, 32), rgb(PALETTE["jade"] if etat == "actuel" else PALETTE["basalte"]))
    d = ImageDraw.Draw(im)
    if etat == "actuel":
        d.rectangle((0, 0, 31, 1), fill=rgb(PALETTE["jade-vif"]))
        d.rectangle((0, 0, 1, 31), fill=rgb(PALETTE["jade-vif"]))
        d.rectangle((0, 30, 31, 31), fill=rgb("#0E5A41"))
        d.rectangle((30, 0, 31, 31), fill=rgb("#0E5A41"))
    c = {"passe": PALETTE["jade-vif"], "actuel": PALETTE["craie"], "futur": PALETTE["taille"]}[etat]
    b = police(16).getbbox(str(n))
    d.text(((32 - b[2] - b[0]) // 2 + 1, (32 - b[3] - b[1]) // 2), str(n), font=police(16), fill=rgb(c))
    return im


def tuile_rayon(g, actuel=False):
    """Icone d'un rayon de la boutique : la case ou l'on est est en jade."""
    im = tuile_niveau("", "actuel") if actuel else Image.new("RGBA", (32, 32), rgb(PALETTE["basalte"]))
    im.alpha_composite(glyphe(g, PALETTE["craie"], 2), (7, 7))
    return im


def modeles(images):
    """Icones de menu pour Nexo : texture, modele et declaration d'objet, lues par setItemModel(glyphara:menu/<nom>)."""
    base = NEXO / "pack/assets/glyphara"
    for d in ("textures/item/menu", "models/item/menu", "items/menu"):
        (base / d).mkdir(parents=True, exist_ok=True)
    for nom, im in images.items():
        im.save(base / f"textures/item/menu/{nom}.png")
        (base / f"models/item/menu/{nom}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"glyphara:item/menu/{nom}"}}) + "\n")
        (base / f"items/menu/{nom}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"glyphara:item/menu/{nom}"}}) + "\n")


def menus_nexo():
    declarer("glyphara_generateur.yml", "Fonds du menu du generateur, places dans le titre du coffre par le plugin Glyphara.",
             tuiles(fond_generateur(False), "generateur") + tuiles(fond_generateur(True), "generateur_max"))
    declarer("glyphara_palier.yml", "Fonds du menu du palier, places dans le titre du coffre par le plugin Glyphara.",
             tuiles(fond_palier("pret"), "palier") + tuiles(fond_palier("attente"), "palier_attente") + tuiles(fond_palier("max"), "palier_max"))
    pieces()
    images = {f"niveau_{n}_{etat}": tuile_niveau(n, etat) for n in range(1, 11) for etat in ("passe", "actuel", "futur")}
    for nom in ("wiki", "valeur", "classement", "chercher"):
        images[nom] = Image.new("RGBA", (32, 32))
        images[nom].alpha_composite(glyphe(nom, PALETTE["craie"], 2), (7, 7))
    images["rayon_boutique"] = tuile_rayon("boutique")
    for r in BOUTIQUE.values():
        images[f"rayon_{r['glyphe']}"], images[f"rayon_{r['glyphe']}_actuel"] = tuile_rayon(r["glyphe"]), tuile_rayon(r["glyphe"], True)
    modeles(images)


# Boutons dessines : largeur en cases, couleurs, et le texte du plugin qu'ils portent.
BOUTONS = {"retour": (3, BASALTE, "classement.yml", "retour"), "fermer": (3, BASALTE, "menus.yml", "fermer"), "accepter": (7, JADE, "regles.yml", "accepter"),
           "partir": (5, JADE, "tutoriel.yml", "fin"), "palier": (6, JADE, "classement.yml", "mon-palier"),
           "tout_vendre": (6, JADE, "boutique.yml", "tout-vendre"), "rayon": (6, JADE, "boutique.yml", "vendre-rayon")}
# Mots graves entre deux lignes de cases : largeur en cases, ligne du coffre, et le texte du plugin. Un glyphe est limite a 256 pixels, soit 7 cases :
# les deux aides, longues, sont coupees en _a (5 cases) et _b (4 cases).
LIBELLES = {"vente": (4, 0, "tu-vends"), "achat": (5, 0, "tu-achetes"), "clic_vendre": (9, 1, "clic-vendre"), "clic_acheter": (9, 1, "clic-acheter")}


def pieces():
    """Pieces des menus dont les cases changent : fenetres de 3 a 6 lignes, une case claire, une sombre, des boutons. Assemblees par FondNexo."""
    base = NEXO / "pack/assets/glyphara/textures/gui"
    y = "".join(tuiles(Fond(n).im, f"fenetre_{n}") for n in range(3, 7))

    def piece(nom, im, lignes):
        im.save(base / f"{nom}.png")
        return "".join(f"glyphara_{nom}_{lg}:\n  texture: glyphara:gui/{nom}\n  font: glyphara:gui\n  ascent: {13 - 17 - 18 * lg}\n  height: 18\n" for lg in lignes)

    for nom, couleur in (("case", PIERRE_CLAIRE), ("case_sombre", PALETTE["basalte"])):
        f = Fond(3)
        f.case(0, 0, couleur)
        y += piece(nom, f.im.crop((14, 34, 50, 70)), range(6))
    for nom, (n, tons, fichier, cle) in BOUTONS.items():
        f, mot = Fond(3), yaml.safe_load((TEXTES / fichier).read_text())[cle]
        assert police(16).getlength(mot) <= 36 * n - 20, f"« {mot} » ne tient pas dans {n} cases"
        f.bouton(0, n, 0, mot, tons)
        y += piece(f"bouton_{nom}", f.im.crop((14, 34, 14 + 36 * n, 70)), range(2, 6))
    for nom, (n, ligne, cle) in LIBELLES.items():
        mot = yaml.safe_load((TEXTES / "boutique.yml").read_text())[cle]
        assert police(16).getlength(mot) <= 36 * n - 4, f"« {mot} » ne tient pas dans {n} cases"
        im = Image.new("RGBA", (36 * n, 36))
        texte(ImageDraw.Draw(im), 2, 19, mot, 16, PALETTE["encre"], "lm")
        for suffixe, c0, c1 in ((("", 0, n),) if n <= 7 else (("_a", 0, 5), ("_b", 5, n))):
            m = im.crop((36 * c0, 0, 36 * c1, 36))
            if m.getpixel((m.width - 1, 35))[3] == 0:
                m.putpixel((m.width - 1, 35), (0, 0, 0, 1))        # le jeu mesure un glyphe jusqu'a sa derniere colonne non vide : ce point invisible la fixe
            y += piece(f"libelle_{nom}{suffixe}", m, (ligne,))
    declarer("glyphara_pieces.yml", "Pieces des menus en coffre, assemblees dans le titre par le plugin Glyphara.", y)


def tuiles(im, nom):
    """Fond de menu pour Nexo : ecrit quatre tuiles (un glyphe est limite a 256 pixels) et rend leur declaration.

    Le titre du jeu est ecrit a y=6, sa ligne de base est a 6 + 7 = 13 : ascent 13 colle la tuile au bord haut de la fenetre."""
    l, h = im.width // 2, im.height // 2
    assert im.width % 4 == 0 and im.height % 4 == 0 and max(l, h) <= 256, im.size
    textures = NEXO / "pack/assets/glyphara/textures/gui"
    textures.mkdir(parents=True, exist_ok=True)
    y = []
    for i in range(4):
        x0, y0 = i % 2 * l, i // 2 * h
        im.crop((x0, y0, x0 + l, y0 + h)).save(textures / f"{nom}_{i}.png")
        y.append(f"glyphara_{nom}_{i}:\n  texture: glyphara:gui/{nom}_{i}\n  font: glyphara:gui\n  ascent: {13 - y0 // 2}\n  height: {h // 2}\n")
    return "".join(y)


def declarer(fichier, titre, glyphes):
    (NEXO / "glyphs").mkdir(exist_ok=True)
    (NEXO / "glyphs" / fichier).write_text(f"# Genere par design/interface/charte.py. {titre}\n{glyphes}")


def main():
    SORTIE.mkdir(parents=True, exist_ok=True)
    (SORTIE / "palette.css").write_text("/* Genere par design/interface/charte.py : ne pas modifier a la main. */\n:root {\n" +
                                        "".join(f"  --{k}: {v};\n" for k, v in PALETTE.items()) + "}\n")
    for nom in GLYPHES:
        for suffixe, c in (("jade", "jade-vif"), ("craie", "craie")):
            glyphe(nom, PALETTE[c], 4).save(SORTIE / f"g-{nom}-{suffixe}.png")
    x2 = lambda im: im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    x2(pierre(64, (PALETTE["calcaire"], "#BCB49E", "#CDC6B2"), 4, 9, .8)).save(SORTIE / "pierre.png")
    x2(pierre(64, (PALETTE["basalte"], "#2F2B24", "#3E3A31"), 9, 12)).save(SORTIE / "basalte.png")
    x2(mousse(46, 12, 3, 1)).save(SORTIE / "mousse-haut.png")
    x2(mousse(60, 10, 8, -1)).save(SORTIE / "mousse-bas.png")
    dessiner_scenes()
    coffre_creation()
    menus_nexo()
    for nom in OBJETS:
        objet(nom, 112).save(SORTIE / f"o-{nom}.png")
    for n in range(1, 11):
        tuile_niveau(n, "passe").save(SORTIE / f"n-{n}.png")
    vus = {}
    for nom, g in GLYPHES.items():
        l = g.split("|")
        assert len(l) == 9 and all(len(x) == 9 for x in l), nom
        assert g not in vus, f"{nom} et {vus.get(g)} identiques"
        vus[g] = nom
    print(f"{len(PALETTE)} couleurs, {len(GLYPHES)} glyphes, scenes et fond de coffre ecrits")


if __name__ == "__main__":
    main()
