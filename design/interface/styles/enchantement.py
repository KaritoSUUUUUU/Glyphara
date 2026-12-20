"""Style D, Table d'enchantement : obsidienne, diamants, nappe rouge et bibliotheques. Les entrees du menu sont des emplacements d'enchantement."""
import random

from pixel import *  # noqa: F401,F403
from charte import bloc, objet
from commun import page, rgb
from donnees import ENTREES, MINERAIS, NIVEAU, SOUS_TITRE, TITRE
from livre import RUNES, classe_entree
from rendu_blocs import Vue

NUIT, VIOLET, LILAS, XP, BRUN = "#150D22", "#6B4FA0", "#D9CCFF", "#80FF20", "#3A2814"
G, D = (36, 32, 229, 257), (239, 32, 475, 257)               # les deux panneaux, dans le cadre d'obsidienne
NAPPE = ("#6E1414", "#7E1919", "#8F1F1C", "#9C2620")
PARCHEMIN = ("#C9AE78", "#D6BD88", "#DFC996", "#E8D5A6")


def diamant(im, x, y):
    """Le coin de la table : un diamant serti, 12 x 12."""
    for i, (p, c) in enumerate(((0, "#0B0714"), (1, "#1E6F74"), (2, "#3FC7C0"), (4, "#A6FBEF"))):
        rect(im, x + p, y + p, x + 11 - p, y + 11 - p, c)
    rect(im, x + 2, y + 2, x + 5, y + 3, "#D9FFF8")
    rect(im, x + 8, y + 8, x + 9, y + 9, "#2A9A98")


def chassis(gauche, droite):
    im = toile()
    rect(im, 22, 18, 489, 271, "#08040F")
    carreler(im, 24, 20, 487, 269, [("obsidian", 9), ("crying_obsidian", 1)], 4)
    biseau(im, 24, 20, 487, 269, None, "#6C4E9E", "#1A0F2B", 2)
    for (x0, y0, x1, y1), m in ((G, gauche), (D, droite)):
        biseau(im, x0 - 2, y0 - 2, x1 + 2, y1 + 2, "#05030A", "#0A0612", "#5A4188", 2)
        im.alpha_composite(m, (x0, y0))
    for x in (20, 480):
        for y in (16, 262):
            diamant(im, x, y)
    return im


def livre_ouvert():
    """Le livre qui flotte sur la table, 34 x 20."""
    im = toile(34, 20)
    creux = (4, 3, 2, 1, 1, 1, 1, 1, 2, 2, 3, 4, 5, 6)
    for cote in (0, 1):
        for i, h in enumerate(creux):
            x = 2 + i if not cote else 31 - i
            rect(im, x, h, x, h + 12, "#F1E4C2" if i < 11 else "#D8C69C")
            rect(im, x, h + 12, x, h + 13, "#B59F72")
            rect(im, x, h + 14, x, h + 15, "#7A1D1D")
            if 2 <= i <= 10:
                for k in (3, 6, 9):
                    if (i * 5 + k) % 7:
                        rect(im, x, h + k, x, h + k, "#6A5FA8")
    rect(im, 16, 7, 17, 19, "#5A1313")
    return im


def scene(l, h):
    """Le coin enchantement d'une base, en vraies textures, avec les runes qui volent des livres vers la table."""
    m = {}
    for x in range(-2, 4):
        for z in range(-2, 4):
            m[x, -1, z] = "polished_deepslate" if (x + z) % 2 else "deepslate_tiles"
    for i in range(-2, 4):
        for y in (0, 1):
            m[i, y, -2] = m[-2, y, i] = "bookshelf"
    m[1, 0, 1] = "enchanting_table"
    m[3, 0, -1], m[-1, 0, 3] = "candle[candles=3,lit=true]", "candle[candles=2,lit=true]"
    v = Vue(m, lambda n: (145, 189, 89), lacet=45, tangage=30, px=150).image(marge=0)
    v = v.crop(v.getbbox())
    k = min(l * Z / v.width, h * Z / v.height)
    return v.resize((round(v.width * k), round(v.height * k)))


def fond_menu():
    g = matiere(194, 226, ("#120A1E", "#170E27", "#1D1230"), 8, (40, 9), .1)
    im = chassis(g, matiere(237, 226, NAPPE, 5, (30, 6), .22))
    t = logo("GLYPHARA", 3, ("#F4ECFF", "#CDB8FF", "#BBA2F5", "#8A6BD0"), "#4A2F86", "#08040F")
    im.alpha_composite(t, (133 - t.width // 2, 40))
    ecrire(im, SOUS_TITRE, 133, 70, "#E8DFFF", "#2A1B45", 1, "m")
    for k in (3, 5):                                        # galon d'or de la nappe
        cadre(im, D[0] + k, D[1] + k, D[2] - k, D[3] - k, "#E0A93A" if k == 3 else "#7A4A12")
    lueur(im, 133, 176, 70, "#7A4BE0", .55, 6)
    im = grand(im)
    s = scene(186, 168)
    x, y = 133 * Z - s.width // 2, 254 * Z - s.height
    im.alpha_composite(s, (x, y))
    b = toile()
    lueur(b, 133, 176, 26, "#B79BFF", .5, 4)
    b.alpha_composite(livre_ouvert(), (133 - 17, 158))
    r = random.Random(14)
    for i, (px, py) in enumerate(((58, 118), (76, 104), (97, 120), (84, 138), (110, 108), (104, 142), (156, 110), (170, 126), (190, 108), (206, 122), (164, 144), (182, 142), (133, 128), (122, 146), (146, 148))):
        n, c = RUNES[(i * 4 + 1) % 21], r.choice(("#C9B3FF", "#A98BFF", "#8FE9E0"))
        b.alpha_composite(rune(n, "#1A0F2B", 1, 190), (px + 1, py + 1))
        b.alpha_composite(rune(n, c, 1, 255 if py > 124 else 190), (px, py))
    im.alpha_composite(grand(b))
    return im


def fond_pages():
    r = [matiere(x1 - x0 + 1, y1 - y0 + 1, PARCHEMIN, n, (34, 8), .18) for n, (x0, y0, x1, y1) in ((7, G), (12, D))]
    for m in r:                                             # bord bruni, un pixel sur deux
        for k, c in ((0, "#8E7140"), (1, "#A98B55"), (2, "#BFA36C")):
            cadre(m, k, k, m.width - 1 - k, m.height - 1 - k, c)
    return grand(chassis(*r))


SL, SH = 221, 33


def emplacement(x, vise, i):
    """Un emplacement d'enchantement : puits de l'objet, lignes de runes, reflet violet quand il est vise."""
    im = matiere(SL, SH, ("#6C5FB0", "#7A6DC0", "#887BD0") if vise else ("#8A7452", "#98815C", "#A48D67"), 20 + i, (50, 9), .16)
    biseau(im, 1, 1, SL - 2, SH - 2, None, "#C6BCFF" if vise else "#CDB78E", "#3B2F78" if vise else "#574526", 1)
    cadre(im, 0, 0, SL - 1, SH - 1, "#1C1109")
    biseau(im, 6, 6, 27, 27, "#2A1F5C" if vise else "#3D2E1B", "#1C1440" if vise else "#241A0E", "#B3A8F2" if vise else "#C4AC80", 1)
    for k in range(6):
        im.alpha_composite(rune(RUNES[(i * 7 + k * 5 + 2) % 21], "#E9E2FF" if vise else "#6A5536", 1, 230 if vise else 200), (SL - 72 + k * 11, 6))
    if vise:
        for d in range(0, SL + SH, 46):                     # reflet de l'objet enchante
            for y in range(2, SH - 2):
                for w in range(9):
                    px = d + w - y
                    if 2 <= px < SL - 2:
                        rect(im, px, y, px, y, "#FFFFFF", 26)
    im = grand(im)
    poser(im, icone(x["icone"].lower()), 9, 9)
    return im


def orbe(n, etat, cote=18):
    """Orbe d'experience numerotee."""
    im, c = toile(cote, cote), cote / 2 - .5
    bord, tons = {"passe": ("#1F5A0A", ("#4FB81C", "#7BE635", "#C9FF7A")), "actuel": ("#7A4A05", ("#F0A81E", "#FFD84A", "#FFF6B0")), "futur": ("#8E7140", ("#B79C68", "#C4AA76", "#CFB785")), "eteint": ("#08040F", ("#2A1D3E", "#352550", "#463366"))}[etat]
    for y in range(cote):
        for x in range(cote):
            q = ((x - c) ** 2 + (y - c) ** 2) ** .5
            if q <= c + .2:
                h = ((x - c * .7) ** 2 + (y - c * .6) ** 2) ** .5
                rect(im, x, y, x, y, bord if q > c - 1 else tons[2] if h < c * .36 else tons[1] if h < c * .95 else tons[0])
    m = masque_texte(str(n))
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        tampon(im, m, cote // 2 - 3 + dx, cote // 2 - 5 + dy, "#A98B55" if etat == "futur" else bord)
    tampon(im, m, cote // 2 - 3, cote // 2 - 5, {"futur": "#6E5730", "eteint": "#8A75B5"}.get(etat, "#FFFFFF"))
    return im


def niveaux():
    im = toile(178, 24)
    rect(im, 8, 9, 169, 14, "#1C1109")
    rect(im, 9, 10, 168, 13, "#6E5730")
    rect(im, 9, 10, 9 + 23 * (NIVEAU - 1), 11, "#A8FF4A")
    rect(im, 9, 12, 9 + 23 * (NIVEAU - 1), 13, "#4FA81C")
    for i in range(8):
        o = orbe(i + 1, "passe" if i + 1 < NIVEAU else "actuel" if i + 1 == NIVEAU else "futur")
        im.alpha_composite(o, (i * 23, 3))
    return im


def pile(v, graine):
    """Une barre du wiki : une pile de livres, un livre pour un pour cent."""
    im, r = toile(22, v * 3), random.Random(graine)
    for i in range(v):
        y = (v - 1 - i) * 3
        c, s, o = r.choice((("#A5342B", "#6E1D18", "#C9574A"), ("#2F5FA8", "#1B3A6E", "#5486CF"), ("#3F7F3A", "#255023", "#63A85C"), ("#7B4FA8", "#4B2C6E", "#A278CF"), ("#8A5A2B", "#573617", "#B07E48")))
        x0, x1 = r.randint(0, 2), 21 - r.randint(0, 2)
        rect(im, x0, y, x1, y, o)
        rect(im, x0, y + 1, x1, y + 1, c)
        rect(im, x0, y + 2, x1, y + 2, s)
        rect(im, x1 - 1, y, x1, y + 1, "#EADFBE")
        for q in (x0 + 3, x1 - 5):
            rect(im, q, y, q, y + 1, "#E7BE4A")
    return im


def images():
    r = {**icones(), "fond-menu": fond_menu(), "fond": fond_pages(), "niveaux": grand(niveaux()), "bloc": cube("iron_ore", 26)}
    for i, x in enumerate(ENTREES):
        r[f"s0-{i}"], r[f"s1-{i}"] = emplacement(x, False, i), emplacement(x, True, i)
    r.update({f"b-{n}": grand(pile(v, n)) for n, v in fer() if v})
    return r


CSS = css_commun(BRUN) + f""".onglet {{ position: absolute; top: 4px; height: 34px; display: flex; align-items: center; gap: 8px; padding: 0 12px; color: #F1EAFF; text-shadow: 2px 2px 0 #1A0F2B; background: #2E1D4A; border: 2px solid #08040F; border-bottom: none; box-shadow: inset 2px 2px 0 {VIOLET}; }}
.quitter {{ right: 76px; }}
.revenir {{ left: 76px; }}
.touche {{ padding: 0 6px; color: #08302E; text-shadow: none; background: #6FE3DA; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 5px; text-align: center; color: #F1EAFF; text-shadow: 2px 2px 0 #1A0F2B; }}
.ici {{ color: #8E1B1B; }}
h3 {{ color: #5A2E9A; }}
i {{ color: #8E1B1B; font-style: normal; }}
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir">← Menus</a>\n'


def menu():
    css = CSS + f""".ch img {{ position: absolute; left: 0; top: 0; width: {SL * 2}px; height: {SH * 2}px; }}
.ch .v {{ opacity: 0; }}
.vu .v, .ch:hover .v {{ opacity: 1; }}
.ch div {{ position: absolute; left: 66px; top: 11px; }}
.ch b {{ display: block; line-height: 22px; color: #FFFFFF; text-shadow: 2px 2px 0 #4A3A20; }}
.ch span {{ display: block; line-height: 22px; color: #1F150A; white-space: nowrap; }}
.vu b, .ch:hover b {{ color: #FFFF80; text-shadow: 2px 2px 0 #2A1F5C; }}
.vu span, .ch:hover span {{ color: #FFFFFF; }}
"""
    ch = "".join(f'<a class="ch{classe_entree(i)}" style="{a(247, 39 + i * 36, SL, SH)}"><img src="s0-{i}.png"><img class="v" src="s1-{i}.png"><div><b>{e(x["titre"])}</b><span>{e(x["texte"])}</span></div></a>\n'
                 for i, x in enumerate(ENTREES))
    return page(TITRE, css, f'<img class="fond" src="fond-menu.png">\n{ch}{SORTIE}')


def wiki():
    css = CSS + """.cats { display: flex; flex-wrap: wrap; }
.cat { width: 178px; height: 40px; gap: 8px; }
.noms { display: flex; flex-wrap: wrap; }
.nom { width: 178px; height: 37px; gap: 8px; }
.pied a { color: #5A2E9A; }
"""
    return page("Fer", css, f"""<img class="fond" src="fond.png">
<div style="{a(45, 39, 178)}"><h1>Wiki</h1><div class="cats" style="margin-top: 2px">{categories()}</div><h3 style="margin: 6px 0 2px">Les minerais</h3><div class="noms">{minerais()}</div></div>
<div style="{a(248, 39, 219)}"><img src="bloc.png" style="width: 52px; height: 52px"><h1 style="{a(34, 4)}">Fer</h1><p style="margin-top: 6px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 6px">Chance par bloc, selon le niveau du générateur</h3></div>
<div class="barres" style="{a(248, 126, 219, 81)}">{barres(26, lambda v: v * 3)}</div>
<div style="{a(248, 207, 219, 1)} background: {BRUN}"></div>
<div class="barres" style="{a(248, 209, 219)}">{"".join(f'<div style="width: 52px">{n}</div>' for n in range(1, 9))}</div>
<p style="{a(248, 220, 219)}">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied" style="{a(248, 243, 219)}"><a>← Cuivre</a><a>Tous les minerais</a><a>Redstone →</a></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + f""".l {{ gap: 12px; height: 33px; border-bottom: 2px solid #BFA36C; }}
.gain {{ height: 42px; }}
.gain u {{ margin-right: 14px; }}
.gain b, .prix b {{ color: #2C7A10; }}
.prix {{ height: 22px; }}
.prix b {{ color: #8E1B1B; }}
.reste, .reste b {{ color: #7A6138; }}
.acheter {{ display: flex; align-items: center; justify-content: center; color: #FFFF80; text-shadow: 2px 2px 0 #2A1F5C; background: #7A6DC0; border: 2px solid #1C1109; box-shadow: inset 2px 2px 0 #C6BCFF, inset -2px -2px 0 #3B2F78; }}
"""
    return page("Améliorations", css, f"""<img class="fond" src="fond.png">
<div style="{a(45, 39, 178)}"><h1>Générateur</h1><img src="niveaux.png" style="width: 356px; height: 48px; margin-top: 6px"><h3 style="margin: 8px 0 0">Maintenant, sur 100 blocs</h3>{maintenant()}</div>
<div style="{a(248, 39, 219)}"><h1>Niveau {NIVEAU + 1}</h1><h3 style="margin: 6px 0 0">Ce qui augmente, sur 100 blocs</h3>{ensuite()}<div style="height: 10px"></div>{prix()}</div>
<a class="acheter" style="{a(268, 226, 180, 24)}">Améliorer</a>
{REVENIR}{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
PLACES = ((2, 1), (4, 0), (6, 1), (2, 3), (4, 4), (6, 3))


def coffre_fond(l, h, lignes, quoi):
    """La table vue de dessus : nappe rouge, diamants aux coins, le livre au milieu."""
    l, h = l // 2, h // 2
    im = toile(l, h)
    carreler(im, 0, 0, l - 1, h - 1, [("obsidian", 1)], 2)
    cadre(im, 0, 0, l - 1, h - 1, "#08040F")
    biseau(im, 1, 1, l - 2, h - 2, None, "#6C4E9E", "#1A0F2B", 2)
    y1 = 17 + lignes * 18
    if quoi == "menus":
        im.alpha_composite(matiere(l - 50, y1 - 17, NAPPE, 5, (20, 5), .22), (25, 17))
        cadre(im, 25, 17, l - 26, y1 - 1, "#08040F")
        cadre(im, 27, 19, l - 28, y1 - 3, "#E0A93A")
        for x in (21, l - 33):
            for y in (14, y1 - 10):
                diamant(im, x, y)
        lueur(im, 88, 62, 30, "#B79BFF", .55, 4)
        im.alpha_composite(livre_ouvert(), (71, 53))
        for c, lg in PLACES:
            coffre_puits(im, 7 + 18 * c, 17 + 18 * lg)
    return grand(im, 2)


def coffre_puits(im, x, y):
    biseau(im, x, y, x + 17, y + 17, "#241836", "#08040F", "#7A5CB5", 1)


def coffre_case(im, x, y, genre):
    c = toile(18, 18)
    coffre_puits(c, 0, 0)
    im.alpha_composite(grand(c, 2), (x, y))


def coffre_icone(x):
    return objet(x["icone"].lower() if x else "barrier", 64)


def coffre_niveau(n, etat):
    return grand(orbe(n, "eteint" if etat == "futur" else etat, 16), 4)


def coffre_bouton(im, x, y, l, h, t, principal):
    l, h = l // 2, h // 2
    c = toile(l, h)
    biseau(c, 1, 1, l - 2, h - 2, "#7A6DC0" if principal else "#98815C", "#C6BCFF" if principal else "#CDB78E", "#3B2F78" if principal else "#574526", 1)
    cadre(c, 0, 0, l - 1, h - 1, "#08040F")
    ecrire(c, t, l / 2, 4, "#FFFF80" if principal else "#FFFFFF", "#2A1F5C" if principal else "#4A3A20", 1, "m")
    im.alpha_composite(grand(c, 2), (x, y))


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 2), "icone": coffre_icone,
                   "niveau": coffre_niveau, "titre": "#E8DFFF", "texte": "#C9B3FF", "inventaire": "#B9A8DC", "bulle": "#FFFF80"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#0A0614", .6)
