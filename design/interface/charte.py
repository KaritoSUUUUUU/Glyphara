#!/usr/bin/env python3
"""Charte graphique de Glyphara : palette, glyphes, pierre, scenes du tutoriel. Tout est dessine ici, rien n'est repris de SAO.

    python3 design/interface/charte.py     ecrit les images des pages (plugin/src/main/resources/pages) et le fond Nexo du menu de creation d'ile
"""
import random
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ICI = Path(__file__).resolve().parent
DESIGN = ICI.parent
sys.path[:0] = [str(DESIGN / "commun"), str(DESIGN / "iles")]
from rendu_blocs import Vue  # noqa: E402

SORTIE = DESIGN.parent / "plugin/src/main/resources/pages"
NEXO = DESIGN / "nexo"
APERCUS = DESIGN.parent / "apercus/lot1"

PALETTE = {
    "calcaire-clair": "#DDD6C4", "calcaire": "#C6BEA9", "calcaire-ombre": "#A39A85", "taille": "#7C7462",   # pierre des panneaux
    "encre": "#2B2822", "encre-douce": "#5A5346",                                                          # textes
    "basalte": "#37332B", "basalte-clair": "#4C473C", "craie": "#F3EEDF",                                  # cases, boutons
    "jade": "#1C8A66", "jade-vif": "#5FE3B0", "mousse": "#66803F", "laiton": "#C98F2E", "rouille": "#A5432F",
    "gres": "#C27B3A", "braise": "#D8502B", "givre": "#4A9CC2", "orage": "#7D62BE",                         # les 4 elements
}

# 16 glyphes, 9 x 9. Regle de l'alphabet : un trait porteur, jamais ferme d'un seul tenant, et un point ou une coupure.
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
    tuiles(im, "creation")
    # apercu : le titre et « Inventaire » sont ecrits par le jeu, pas par le fond
    d.text((8 * e, 6 * e - 2), "Choisis ton île", font=police(16), fill=rgb(PALETTE["encre"]))
    d.text((8 * e, (lignes * 18 + 20) * e - 2), "Inventaire", font=police(16), fill=rgb("#404040"))
    im.resize((l * 2, h * 2), Image.NEAREST).convert("RGB").save(APERCUS / "coffre-creation-ile.png")


def tuiles(im, nom):
    """Fond de menu pour Nexo : quatre tuiles (un glyphe est limite a 256 pixels) et leur declaration.

    Le titre du jeu est ecrit a y=6, sa ligne de base est a 6 + 7 = 13 : ascent 13 colle la tuile au bord haut de la fenetre."""
    l, h = im.width // 2, im.height // 2
    assert im.width % 4 == 0 and im.height % 4 == 0 and max(l, h) <= 256, im.size
    textures = NEXO / "pack/assets/glyphara/textures/gui"
    textures.mkdir(parents=True, exist_ok=True)
    (NEXO / "glyphs").mkdir(exist_ok=True)
    y = ["# Genere par design/interface/charte.py. Fond du menu de creation d'ile, place dans le titre du coffre par le plugin Glyphara.\n"]
    for i in range(4):
        x0, y0 = i % 2 * l, i // 2 * h
        im.crop((x0, y0, x0 + l, y0 + h)).save(textures / f"{nom}_{i}.png")
        y.append(f"glyphara_{nom}_{i}:\n  texture: glyphara:gui/{nom}_{i}\n  font: glyphara:gui\n  ascent: {13 - y0 // 2}\n  height: {h // 2}\n")
    (NEXO / "glyphs/glyphara_gui.yml").write_text("".join(y))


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
    vus = {}
    for nom, g in GLYPHES.items():
        l = g.split("|")
        assert len(l) == 9 and all(len(x) == 9 for x in l), nom
        assert g not in vus, f"{nom} et {vus.get(g)} identiques"
        vus[g] = nom
    print(f"{len(PALETTE)} couleurs, {len(GLYPHES)} glyphes, scenes et fond de coffre ecrits")


if __name__ == "__main__":
    main()
