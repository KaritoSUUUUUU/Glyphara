"""Versions coffre de repli, communes aux trois styles : le menu principal et les ameliorations, places comme le jeu les place.

Le fond est une image du pack Nexo, en double resolution (2 pixels par pixel d'interface). L'apercu agrandit encore par 2.
Un style fournit COFFRE : fond, case, icone, niveau, bouton, couleurs, places.
"""
from PIL import Image, ImageDraw

from commun import monde
from donnees import ARGENT, COFFRE as ENTREES_COFFRE, MINERAIS, NIVEAU, NIVEAUX, gains, milliers, taux
from apercus_lot2 import bulle
from charte import bloc, texte

L = 352                                                     # 176 pixels d'interface, en double


def hauteur(lignes):
    return (114 + lignes * 18) * 2


def xy(c, l, lignes):
    """Coin d'une case. l < lignes : coffre ; 10 a 12 : sac ; 13 : barre."""
    y = 17 + 18 * l if l < 10 else lignes * 18 + (30 + 18 * (l - 10) if l < 13 else 88)
    return (7 + 18 * c) * 2, y * 2


def monter(s, lignes, quoi, titre, icones, boutons=(), lignes_de_texte=(), rangs=()):
    im = s["fond"](L, hauteur(lignes), lignes, quoi)
    for l in (10, 11, 12, 13):
        for c in range(9):
            s["case"](im, *xy(c, l, lignes), "sac")
    for l in rangs:
        for c in range(9):
            s["case"](im, *xy(c, l, lignes), "coffre")
    for c, l, n, t, principal in boutons:
        x, y = xy(c, l, lignes)
        s["bouton"](im, x, y, 36 * n, 36, t, principal)
    im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    d = ImageDraw.Draw(im)
    texte(d, 32, 22, titre, 32, s["titre"])
    texte(d, 32, (lignes * 18 + 20) * 4 - 2, "Inventaire", 32, s["inventaire"])
    for y, t in lignes_de_texte:
        texte(d, 32, y * 4, t, 32, s["texte"], "lm")
    for c, l, ic, n in icones:
        x, y = xy(c, l, lignes)
        x, y = x * 2 + 4, y * 2 + 4
        im.alpha_composite(ic.resize((64, 64), Image.NEAREST) if ic.width == 32 else ic, (x, y))
        if n > 1:
            texte(d, x + 68, y + 64, str(n), 32, "#FFFFFF", "rs", "#2A2A2A")
    return im


def curseur(im, x, y):
    ImageDraw.Draw(im).polygon([(x, y), (x, y + 34), (x + 8, y + 27), (x + 14, y + 40), (x + 20, y + 37), (x + 14, y + 25), (x + 25, y + 25)], fill="white", outline="black")


def coffres(s, teinte):
    im = monde(*teinte).crop((0, 76, 2048, 1076)).convert("RGBA")
    # menu principal
    n = s["lignes"]
    icones = [(c, l, s["icone"](x), 1) for (c, l), x in zip(s["places"], ENTREES_COFFRE)]
    icones.append((*s["fermer"], s["icone"](None), 1))
    a = monter(s, n, "menus", "Glyphara", icones)
    ya = (1000 - a.height) // 2
    im.alpha_composite(a, (70, ya))
    # ameliorations : meme rangement qu'aujourd'hui
    icones = [(i - 1, 0, s["niveau"](i, "passe" if i < NIVEAU else "actuel" if i == NIVEAU else "futur"), 1) for i in range(1, 9)]
    icones.append((8, 0, s["icone"](next(x for x in ENTREES_COFFRE if x["action"] == "wiki")), 1))
    for l, k in ((2, NIVEAU), (4, NIVEAU + 1)):
        icones += [(c, l, bloc(m.lower(), 64), t) for c, (m, t) in enumerate(taux(k)) if t]
    b = monter(s, 6, "ameliorations", f"Générateur, niveau {NIVEAU}", icones, ((0, 5, 3, "Retour", False), (3, 5, 6, "Améliorer", True)),
               ((17 + 27, "Maintenant, sur 100 blocs"), (17 + 63, "Ensuite, sur 100 blocs")), (0, 2, 4))
    yb = (1000 - b.height) // 2
    im.alpha_composite(b, (1274, yb))
    # infobulles du jeu
    c, l = s["places"][1]
    x, y = xy(c, l, n)
    t = bulle([(ENTREES_COFFRE[1]["titre"], s["bulle"]), (ENTREES_COFFRE[1]["texte"], "#DDD6C4")])
    x, y = 70 + x * 2 + 48, ya + y * 2 + 44
    im.alpha_composite(t, (x + 40, max(8, y - t.height + 10)))
    curseur(im, x, y)
    return im
