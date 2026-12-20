"""Style F, Temple de blocs : un mur du jeu, bloc par bloc. Pancartes suspendues, cadres, lanternes ; la porte est la bouche d'un golem."""
import random

from PIL import Image, ImageChops

from pixel import *  # noqa: F401,F403
from charte import objet
from commun import e, page, rgb
from donnees import ENTREES, MINERAIS, NIVEAU, SOUS_TITRE, TITRE
from livre import RUNES, classe_entree, ile

PIERRE = [("stone_bricks", 11), ("cracked_stone_bricks", 2), ("mossy_stone_bricks", 2)]
B, Y = 16, 26                                               # un bloc, et le haut du mur
OR = ("#FFF6B8", "#FFD84A", "#F2BE34", "#B47A14")


def teinter(nom, c):
    """Texture grise du jeu (feuillage), teintee."""
    t = tex(nom)
    r = ImageChops.multiply(t.convert("RGB"), Image.new("RGB", t.size, rgb(c)[:3])).convert("RGBA")
    r.putalpha(t.getchannel("A"))
    return r


def bloc_mur(im, c, l, nom, force=0.0, vers="#000000"):
    im.alpha_composite(tex(nom, force, vers), (c * B, Y + l * B))


def ombre_portee(im, x0, y0, x1, y1, e_=3, a_=110):
    rect(im, x0 + e_, y0 + e_, x1 + e_, y1 + e_, "#000000", a_)


def creux(im, x0, y0, x1, y1):
    """Ombre d'un renfoncement : en haut et a gauche, par paliers."""
    for k, v in enumerate((150, 110, 76, 48, 26, 12)):
        rect(im, x0, y0 + k * 2, x1, y0 + k * 2 + 1, "#000000", v)
        rect(im, x0 + k * 2, y0 + 12, x0 + k * 2 + 1, y1, "#000000", v)


def chaine(im, x, y0, y1):
    """Chaine de 3 pixels de large : un maillon de face, un maillon de profil."""
    rect(im, x - 1, y0, x + 3, y1, "#0E1014", 190)
    for y in range(y0, y1 + 1):
        k = (y - y0) % 6
        if k < 4:
            for dx in (0, 2):
                rect(im, x + dx, y, x + dx, y, "#8790A6" if dx else "#B4BDD2")
            if k in (0, 3):
                rect(im, x + 1, y, x + 1, y, "#9CA5BB")
        else:
            rect(im, x + 1, y, x + 1, y, "#D3DAEA")


def lanterne(im, x, y):
    lueur(im, x + 8, y + 9, 44, "#FFB347", .42, 5)
    im.alpha_composite(tex("item/lantern"), (x, y))


def planche(im, x0, y0, x1, y1, bois="dark_oak_planks", force=0.0, vers="#000000", clair="#7A5530", sombre="#22140A"):
    """Un panneau de planches, clous aux coins."""
    ombre_portee(im, x0, y0, x1, y1)
    carreler(im, x0, y0, x1, y1, bois, 1, force, vers)
    cadre(im, x0, y0, x1, y1, "#140B05")
    biseau(im, x0 + 1, y0 + 1, x1 - 1, y1 - 1, None, clair, sombre, 1)
    for x in (x0 + 3, x1 - 4):
        for y in (y0 + 3, y1 - 4):
            rect(im, x, y, x + 1, y + 1, "#1B1B22")
            rect(im, x, y, x, y, "#A9B1C4")


def cadre_objet(im, x, y, n, vise=False):
    """Cadre du jeu : bouleau autour, cuir dedans. Vise : cadre lumineux."""
    carreler(im, x, y, x + n - 1, y + n - 1, "birch_planks", 1, .1 if not vise else .25, "#000000" if not vise else "#FFF2A8")
    cadre(im, x, y, x + n - 1, y + n - 1, "#4A3A1E" if not vise else "#FFE97A")
    im.alpha_composite(matiere(n - 6, n - 6, ("#FFD98A", "#FFE5A6") if vise else ("#7A4A2E", "#84522F", "#8E5A36"), 3, (6, 3), .2), (x + 3, y + 3))
    cadre(im, x + 3, y + 3, x + n - 4, y + n - 4, "#B9812E" if vise else "#4E2E1A")


# ------------------------------------------------------------------ le mur
def mur(hauts):
    """hauts : premiere rangee de chaque colonne, de 1 a 30. Le mur pose sur un sol d'herbe, bord d'ile dessous."""
    im, r = toile(), random.Random(21)
    noms, poids = zip(*PIERRE)
    for c in range(1, 31):
        for l in range(hauts[c], 14):
            coin = l == hauts[c]
            bloc_mur(im, c, l, "mossy_stone_bricks" if coin and r.random() < .5 else r.choices(noms, poids)[0], .16)
            if coin:
                rect(im, c * B, Y + l * B, c * B + 15, Y + l * B, "#C9CDC6")
    for c in (1, 30):                                       # piliers
        for l in range(hauts[c], 14):
            bloc_mur(im, c, l, "chiseled_stone_bricks" if l in (hauts[c], 13) else "stone_bricks")
        x = c * B + (16 if c == 1 else -3)
        rect(im, x, Y + hauts[c] * B, x + 2, Y + 14 * B - 1, "#000000", 90)
    for c in range(32):
        bloc_mur(im, c, 14, "grass_block_side")
        n = 0 if 9 < c < 22 else r.choice((0, 1, 1, 1)) if 1 < c < 30 else 0
        if n:
            bloc_mur(im, c, 15, r.choice(("dirt", "dirt", "stone", "coarse_dirt")), .12)
    return im


def jardin(im, plantes, objets=()):
    for c, nom in objets:
        bloc_mur(im, c, 13, nom)
    for x, nom, t in plantes:
        im.alpha_composite(teinter(nom, t) if t else tex(nom), (x, Y + 13 * B))


def lianes(im, cols):
    v = teinter("vine", "#5F8F3A")
    for c, l0, n in cols:
        for k in range(n):
            im.alpha_composite(v, (c * B, Y + (l0 + k) * B))


PW, PH = 144, 46
PLACES_P = [(28 if i < 3 else 340, 64 + i % 3 * 58) for i in range(6)]
VERT = "#7FB24A"


def fond_menu():
    h = [9] + [2, 1, 1, 1, 1, 2, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 2, 1, 1, 1, 1, 2]
    im = mur(h)
    lianes(im, ((2, 1, 2), (8, 1, 1), (22, 1, 1), (29, 1, 3), (28, 1, 1)))
    for c in range(10, 22):                                 # le front du golem : linteau, yeux, joues
        for l in (0, 1, 2):
            bloc_mur(im, c, l, "polished_deepslate", .12)
    biseau(im, 160, Y, 351, Y + 47, None, "#8A8A92", "#1C1C20", 1)
    for c in (11, 20):
        for l in range(3, 14):
            bloc_mur(im, c, l, "chiseled_stone_bricks" if l in (4, 8, 12) else "stone_bricks")
    for c in (10, 21):
        rect(im, c * B + (13 if c == 10 else 0), Y + 48, c * B + (15 if c == 10 else 2), Y + 14 * B - 1, "#000000", 80)
    for c in (15, 16):
        bloc_mur(im, c, 3, "chiseled_stone_bricks")
    x0, y0, x1, y1 = 192, Y + 64, 319, Y + 14 * B - 1         # la porte : le ciel et l'ile
    ciel = ("#5E93E0", "#6C9FE6", "#7BACEC", "#8BB9F1", "#9CC6F5", "#AFD3F8", "#C2DFFB")
    for k, c in enumerate(ciel):
        n = (y1 - y0 + 1) / len(ciel)
        rect(im, x0, round(y0 + k * n), x1, round(y0 + (k + 1) * n) - 1, c)
    for x, y, l in ((198, 122, 26), (204, 118, 14), (282, 112, 34), (290, 108, 18), (196, 206, 26), (286, 222, 30), (292, 218, 14)):
        rect(im, x, y, min(x1, x + l), y + 5, "#FFFFFF", 225)
        rect(im, x, y + 5, min(x1, x + l), y + 5, "#D6E6F7")
    creux(im, x0, y0, x1, y1)
    for c, l in ((12, 4), (19, 4)):                         # coins de l'arche
        bloc_mur(im, c, l, "mossy_stone_bricks", .1)
    for c in (13, 14, 17, 18):                              # yeux
        bloc_mur(im, c, 3, "sea_lantern", .1, "#8FF5D0")
    for x in (224, 288):
        cadre(im, x - 16, Y + 48, x + 15, Y + 63, "#0E3A2D")
        lueur(im, x, Y + 56, 34, "#7FF5CB", .5, 4)
    t = logo("GLYPHARA", 3, OR, "#7A4E0E", "#141014")
    im.alpha_composite(t, (256 - t.width // 2, 29))
    ecrire(im, SOUS_TITRE, 256, 60, "#F3EEDF", "#1C1C20", 1, "m")
    for x, y in PLACES_P[::3]:                              # poutres et chaines
        rect(im, x - 4, 54, x + PW + 3, 58, "#140B05")
        carreler(im, x - 3, 55, x + PW + 2, 57, "dark_oak_planks")
        rect(im, x - 3, 55, x + PW + 2, 55, "#7A5530")
        for k, (h0, h1) in enumerate(((59, 63), (110, 121), (168, 179))):
            for cx in (x + 16, x + PW - 19):
                chaine(im, cx, h0, h1)
    for x, y in PLACES_P:
        ombre_portee(im, x, y, x + PW - 1, y + PH - 1, 4, 100)
    lanterne(im, 176, 134)
    lanterne(im, 320, 134)
    jardin(im, ((84, "short_grass", VERT), (100, "poppy", None), (112, "short_grass", VERT), (132, "dandelion", None), (148, "fern", VERT), (350, "oxeye_daisy", None), (366, "short_grass", VERT), (386, "cornflower", None),
                (404, "short_grass", VERT), (34, "short_grass", VERT), (196, "short_grass", VERT), (302, "poppy", None), (288, "short_grass", VERT)),
           ((3, "crafting_table_front"), (4, "barrel_side"), (27, "bookshelf"), (28, "furnace_front_on")))
    im = grand(im)
    s = ile("prairie", 106 * Z, 138 * Z)
    im.alpha_composite(s, (256 * Z - s.width // 2, 170 * Z - s.height // 2))
    return im


def pancarte(x, vise):
    im = toile(PW + 8, PH + 8)
    if vise:
        for k, v in ((0, 40), (1, 70), (2, 110), (3, 170)):
            cadre(im, k, k, PW + 7 - k, PH + 7 - k, "#FFE97A", v)
    c = toile(PW + 8, PH + 8)
    planche(c, 4, 4, PW + 3, PH + 3, "spruce_planks" if vise else "dark_oak_planks", .18 if vise else 0, "#FFC85A", "#E0A860" if vise else "#7A5530", "#4A2C12" if vise else "#22140A")
    c = c.crop((4, 4, PW + 4, PH + 4))
    im.alpha_composite(c, (4, 4))
    cadre_objet(im, 13, 4 + (PH - 30) // 2, 30, vise)
    im = grand(im)
    poser(im, icone(x["icone"].lower(), 20), 18, 4 + (PH - 20) // 2)
    return im


NI, PA = (32, 46, 223, 249), (238, 46, 481, 257)              # la niche a gauche, la grande pancarte a droite


def fond_pages():
    im = mur([9] + [1, 1, 0, 0, 1, 1, 1, 0, 1, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 1, 0, 0, 1, 1, 1, 1, 0, 1, 1])
    lianes(im, ((1, 2, 3), (30, 1, 5), (14, 1, 2)))
    x0, y0, x1, y1 = NI
    carreler(im, x0, y0, x1, y1, [("deepslate_bricks", 10), ("cracked_deepslate_bricks", 1), ("deepslate_tiles", 2)], 5, .42, "#0A0C10")
    creux(im, x0, y0, x1, y1)
    cadre(im, x0 - 1, y0 - 1, x1 + 1, y1 + 1, "#1C1E1C")
    rect(im, x0 - 1, y1 + 1, x1 + 1, y1 + 1, "#A9ADA6")
    x0, y0, x1, y1 = PA
    for cx in (x0 + 24, x1 - 26):
        chaine(im, cx, 30, y0 - 1)
    ombre_portee(im, x0, y0, x1, y1, 5, 90)
    planche(im, x0, y0, x1, y1, "dark_oak_planks", .5, "#352010")
    jardin(im, ((18, "short_grass", VERT), (480, "fern", VERT), (224, "poppy", None)))
    return grand(im)


def tas(v):
    """Une barre du wiki : des blocs de minerai de fer empiles, trois pixels pour un pour cent."""
    h, t = v * 3, tex("iron_ore")
    im = toile(18, h)
    for y in range(h - 16, -16, -16):
        im.alpha_composite(t.crop((0, max(0, -y), 16, 16)), (1, max(0, y)))
        if y > 0:
            rect(im, 1, y, 16, y, "#000000", 70)
    rect(im, 1, 0, 16, 0, "#E9E4DC")
    rect(im, 0, 0, 0, h - 1, "#140B05")
    rect(im, 17, 0, 17, h - 1, "#140B05")
    rect(im, 1, 0, 1, h - 1, "#FFFFFF", 70)
    return im


def lampes():
    """Les niveaux : huit ampoules de cuivre, allumees jusqu'a celui du joueur."""
    im = toile(184, 40)
    for n in range(1, 9):
        x = 5 + (n - 1) * 23
        if n <= NIVEAU:
            lueur(im, x + 8, 14, 14 if n < NIVEAU else 20, "#FFB347", .5 if n < NIVEAU else .9, 4)
    for n in range(1, 9):
        x = 5 + (n - 1) * 23
        rect(im, x - 1, 5, x + 16, 22, "#0A0C10")
        im.alpha_composite(tex("copper_bulb_lit" if n <= NIVEAU else "oxidized_copper_bulb", 0 if n <= NIVEAU else .35), (x, 6))
        if n == NIVEAU:
            cadre(im, x - 1, 5, x + 16, 22, "#FFE97A")
        ecrire(im, str(n), x + 8, 27, "#FFE97A" if n == NIVEAU else "#FFFFFF" if n < NIVEAU else "#8C9096", "#0A0C10", 1, "m")
    return im


def bouton(l, h):
    im = toile(l, h)
    carreler(im, 0, 0, l - 1, h - 1, "emerald_block", 1, .42, "#0B5A2E")
    cadre(im, 0, 0, l - 1, h - 1, "#06210F")
    biseau(im, 1, 1, l - 2, h - 2, None, "#8CF5B4", "#0B4A26", 1)
    return im


def carreau(nom):
    """Un minerai encastre dans le mur, vu de face."""
    im = tex(nom)
    biseau(im, 0, 0, 15, 15, None, "#FFFFFF", "#000000", 1)
    return Image.blend(tex(nom), im, .35)


def images():
    r = {**icones(), "fond-menu": fond_menu(), "fond": fond_pages(), "lampes": grand(lampes()), "bouton": grand(bouton(180, 22)), "bloc": grand(carreau("iron_ore"), 8)}
    r.update({f"m-{m.lower()}": grand(carreau(m.lower())) for m in MINERAIS})
    for i, x in enumerate(ENTREES):
        r[f"p0-{i}"], r[f"p1-{i}"] = pancarte(x, False), pancarte(x, True)
    r.update({f"b-{n}": grand(tas(v)) for n, v in fer() if v})
    s = toile(220, 5)
    for x in range(0, 220, 16):
        s.alpha_composite(tex("grass_block_side").crop((0, 0, min(16, 220 - x), 5)), (x, 0))
    r["sol"] = grand(s)
    return r


CSS = css_commun("#F7EBCF", "#1A0F07") + """.onglet { position: absolute; top: 6px; height: 34px; display: flex; align-items: center; gap: 8px; padding: 0 12px; background: #4A2F17; border: 2px solid #140B05; box-shadow: inset 2px 2px 0 #8A6238, inset -2px -2px 0 #2A190B; }
.quitter { right: 36px; }
.revenir { left: 36px; }
.touche { padding: 0 6px; color: #2A190B; text-shadow: none; background: #FFD84A; }
.rappel { position: absolute; left: 0; right: 0; bottom: 4px; text-align: center; }
.ici, i { color: #FFE97A; font-style: normal; }
h3 { color: #8FF5D0; }
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir">← Menus</a>\n'


def menu():
    css = CSS + f""".ch {{ display: flex; align-items: center; padding: 0 6px 0 82px; }}
.ch img {{ position: absolute; left: -8px; top: -8px; width: {PW * 2 + 16}px; height: {PH * 2 + 16}px; }}
.ch .v {{ opacity: 0; }}
.vu .v, .ch:hover .v {{ opacity: 1; }}
.ch div {{ position: relative; }}
.ch b {{ display: block; line-height: 22px; white-space: nowrap; color: #FFFFFF; }}
.ch span {{ display: block; color: #E2C9A0; }}
.vu b, .ch:hover b {{ color: #FFE97A; }}
.vu span, .ch:hover span {{ color: #FFFFFF; }}
"""
    ch = "".join(f'<a class="ch{classe_entree(i)}" style="{a(x0, y0, PW, PH)}"><img src="p0-{i}.png"><img class="v" src="p1-{i}.png"><div><b>{e(x["titre"])}</b><span>{e(x["texte"])}</span></div></a>\n'
                 for i, (x, (x0, y0)) in enumerate(zip(ENTREES, PLACES_P)))
    return page(TITRE, css, f'<img class="fond" src="fond-menu.png">\n{ch}{SORTIE}')


def wiki():
    css = CSS + """.cats, .noms { display: flex; flex-wrap: wrap; }
.cat { width: 180px; height: 40px; gap: 8px; }
.nom { width: 180px; height: 37px; gap: 8px; }
.pied a { color: #8FF5D0; }
"""
    return page("Fer", css, f"""<img class="fond" src="fond.png">
<div style="{a(40, 51, 182)}"><h1>Wiki</h1><div class="cats">{categories()}</div><h3 style="margin: 2px 0">Les minerais</h3><div class="noms">{minerais()}</div></div>
<img src="bloc.png" style="{a(248, 53, 24, 24)}"><h1 style="{a(280, 56)}">Fer</h1>
<p style="{a(248, 81, 224)}">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="{a(248, 103, 224)}">Chance par bloc, selon le niveau du générateur</h3>
<div class="barres" style="{a(250, 126, 218, 78)}">{barres(26, lambda v: v * 3)}</div>
<img src="sol.png" style="{a(249, 204, 220, 5)}">
<div class="barres" style="{a(250, 211, 218)}">{"".join(f'<div style="width: 52px">{n}</div>' for n in range(1, 9))}</div>
<p style="{a(248, 221, 224)}">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied" style="{a(248, 243, 222)}"><a>← Cuivre</a><a>Tous les minerais</a><a>Redstone →</a></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + """.l { gap: 12px; height: 34px; border-bottom: 2px solid #4B525E; }
.gain { height: 42px; border-bottom: 2px solid #6B4825; }
.gain u { margin-right: 14px; color: #E2C9A0; }
.gain b { color: #8FF5A8; }
.prix { height: 22px; }
.prix b { color: #FFD84A; }
.reste, .reste b { color: #C9AE84; }
.acheter img { position: absolute; left: 0; top: 0; width: 360px; height: 44px; }
.acheter b { position: absolute; left: 0; width: 360px; top: 12px; text-align: center; color: #FFFFFF; }
"""
    return page("Améliorations", css, f"""<img class="fond" src="fond.png">
<div style="{a(40, 51, 176)}"><h1>Générateur</h1></div><img src="lampes.png" style="{a(36, 69, 184, 40)}">
<div style="{a(40, 110, 176)}"><h3>Maintenant, sur 100 blocs</h3>{maintenant()}</div>
<div style="{a(250, 54, 220)}"><h1>Niveau {NIVEAU + 1}</h1><h3 style="margin: 4px 0 0">Ce qui augmente, sur 100 blocs</h3>{ensuite()}<div style="height: 8px"></div>{prix()}</div>
<a class="acheter" style="{a(270, 228, 180, 22)}"><img src="bouton.png"><b>Améliorer</b></a>
{REVENIR}{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
PLACES = ((1, 1), (4, 1), (7, 1), (1, 3), (4, 3), (7, 3))


def coffre_fond(l, h, lignes, quoi):
    """Le mur au-dessus, le sol d'herbe, puis l'inventaire sous la terre."""
    l, h = l // 2, h // 2
    y1 = 17 + lignes * 18 + 1
    im = toile(l, h)
    carreler(im, 0, 0, l - 1, y1, PIERRE, 12, .5 if quoi != "menus" else .28)
    for x in range(0, l, 16):
        for y in range(y1, h, 16):
            im.paste(tex("grass_block_side" if y == y1 else "dirt" if (x * 7 + y) % 5 else "coarse_dirt", .28 if y == y1 else .42), (x, y))
    if quoi == "menus":
        rect(im, 4, 4, l - 5, 15, "#000000", 120)
        for c, lg in PLACES:
            x, y = 7 + 18 * c - 2, 17 + 18 * lg - 2
            ombre_portee(im, x, y, x + 21, y + 21, 2, 110)
            cadre_objet(im, x, y, 22)
        for x in (44, 98):
            lanterne(im, x + 9, 53)
        v = teinter("vine", "#5F8F3A")
        for x, y in ((0, 16), (0, 32), (160, 16), (144, 16)):
            im.alpha_composite(v, (x, y))
        g = teinter("short_grass", VERT)
        for x in (4, 34, 62, 112, 130):
            im.alpha_composite(g if x % 4 else tex("poppy"), (x, y1 - 15))
    cadre(im, 0, 0, l - 1, h - 1, "#0E0E10")
    biseau(im, 1, 1, l - 2, h - 2, None, "#B9BDB6", "#2A2A2C", 1)
    return grand(im, 2)


def coffre_case(im, x, y, genre):
    c = toile(18, 18)
    rect(c, 0, 0, 17, 17, "#000000", 120)
    biseau(c, 0, 0, 17, 17, None, "#1A1210", "#A98A68" if genre == "sac" else "#A9ADA6", 1)
    im.alpha_composite(grand(c, 2), (x, y))


def coffre_icone(x):
    return objet(x["icone"].lower() if x else "barrier", 64)


def coffre_niveau(n, etat):
    im = tex({"passe": "copper_bulb", "actuel": "copper_bulb_lit", "futur": "oxidized_copper_bulb"}[etat], .25 if etat == "passe" else .5 if etat == "futur" else 0)
    if etat == "passe":
        im = tex("copper_bulb_lit", .3)
    if etat == "actuel":
        cadre(im, 0, 0, 15, 15, "#FFE97A")
    ecrire(im, str(n), 5, 3, "#FFFFFF" if etat != "futur" else "#B9BDB6", "#140B05")
    return grand(im, 4)


def coffre_bouton(im, x, y, l, h, t, principal):
    l, h = l // 2, h // 2
    c = bouton(l, h) if principal else toile(l, h)
    if not principal:
        planche(c, 0, 0, l - 1, h - 1)
    ecrire(c, t, l / 2, 4, "#FFFFFF", "#140B05", 1, "m")
    im.alpha_composite(grand(c, 2), (x, y))


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 4), "icone": coffre_icone,
                   "niveau": coffre_niveau, "titre": "#FFFFFF", "texte": "#FFE9B8", "inventaire": "#F7EBCF", "bulle": "#FFE97A"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#0C0F14", .6)
