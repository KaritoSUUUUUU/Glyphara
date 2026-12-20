"""Style E, Arbre de progres : la fenetre des progres du jeu. Le menu est un arbre de cadres relies, avec les vrais objets."""
from PIL import Image, ImageChops, ImageDraw, ImageFilter

from pixel import *  # noqa: F401,F403
from charte import objet
from commun import e, page
from donnees import CATEGORIES, ENTREES, MINERAIS, NIVEAU, SOUS_TITRE, TITRE
from livre import RUNES, classe_entree

GRIS, OR, BLEU = ("#8B8B8B", "#E2E2E2", "#4A4A4A", "#6E6E6E"), ("#D99A1C", "#FFE58A", "#7E4C08", "#B57A12"), "#0B6FA4"
X0, Y0, X1, Y1 = 22, 22, 489, 271                            # la fenetre
I0, J0, I1, J1 = 32, 42, 479, 261                            # son interieur


def forme(nom, n):
    """Silhouette d'un cadre de n pixels : tache (carre), but (rond), defi (carre a pointes)."""
    m = Image.new("L", (n, n))
    d = ImageDraw.Draw(m)
    if nom == "tache":
        d.rectangle((1, 0, n - 2, n - 1), fill=255)
        d.rectangle((0, 1, n - 1, n - 2), fill=255)
    elif nom == "but":
        c = (n - 1) / 2
        for y in range(n):
            for x in range(n):
                if (abs(x - c) ** 2.6 + abs(y - c) ** 2.6) ** (1 / 2.6) <= c + .3:
                    m.putpixel((x, y), 255)
    else:                                                   # etoile a huit pointes
        c, s = (n - 1) / 2, n * .385
        for y in range(n):
            for x in range(n):
                u, v = abs(x - c), abs(y - c)
                if (u <= s and v <= s) or u + v <= c + .6 + n * .06:
                    m.putpixel((x, y), 255)
    return m


def reduire(m, k):
    g = Image.new("L", (m.width + 2, m.height + 2))
    g.paste(m, (1, 1))
    for _ in range(k):
        g = g.filter(ImageFilter.MinFilter(3))
    return g.crop((1, 1, m.width + 1, m.height + 1))


def cadre_progres(nom, n, tons=GRIS):
    fond, clair, sombre, creux = tons
    im, m = toile(n, n), forme(nom, n)
    tampon(im, m, 0, 0, "#000000")
    m = reduire(m, 1)
    tampon(im, m, 0, 0, fond)
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, 1, 1)), 0, 0, clair)
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, -1, -1)), 0, 0, sombre)
    m = reduire(m, 3 if n > 24 else 2)
    tampon(im, m, 0, 0, creux)
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, 1, 1)), 0, 0, sombre)
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, -1, -1)), 0, 0, clair)
    return im


def relier(im, traits, c="#FFFFFF"):
    """Les liens de l'arbre : un trait blanc borde de noir, les croisements restent ouverts."""
    for e_, k in ((1, "#000000"), (0, c)):
        for x0, y0, x1, y1 in traits:
            rect(im, min(x0, x1) - e_, min(y0, y1) - e_, max(x0, x1) + e_, max(y0, y1) + e_, k)


def halo(im, x, y, r, c, force, paliers):
    """Lueur qui reste dans l'interieur de la fenetre."""
    t = toile()
    lueur(t, x, y, r, c, force, paliers)
    im.alpha_composite(t.crop((I0, J0, I1 + 1, J1 + 1)), (I0, J0))


def fenetre(titre, droite=None):
    im = toile()
    f = Image.new("L", (X1 - X0 + 1, Y1 - Y0 + 1))
    d = ImageDraw.Draw(f)
    for k in range(3):
        d.rectangle((2 - k, k, f.width - 3 + k, f.height - 1 - k), fill=255)
    tampon(im, f, X0, Y0, "#000000")
    m = reduire(f, 1)
    tampon(im, m, X0, Y0, "#C6C6C6")
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, 2, 2)), X0, Y0, "#FFFFFF")
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, -2, -2)), X0, Y0, "#555555")
    tampon(im, reduire(m, 2), X0, Y0, "#C6C6C6")
    biseau(im, I0 - 2, J0 - 2, I1 + 2, J1 + 2, "#000000", "#373737", "#FFFFFF", 1)
    carreler(im, I0, J0, I1, J1, [("deepslate_tiles", 12), ("cracked_deepslate_tiles", 2), ("deepslate_bricks", 2), ("chiseled_deepslate", 1)], 9, .52, "#0A0A10")
    for k, f_ in enumerate((120, 90, 64, 40, 20)):          # la profondeur, par paliers
        cadre(im, I0 + k * 2, J0 + k * 2, I1 - k * 2, J1 - k * 2, "#000000", f_)
        cadre(im, I0 + k * 2 + 1, J0 + k * 2 + 1, I1 - k * 2 - 1, J1 - k * 2 - 1, "#000000", f_)
    ecrire(im, titre, I0, 29, "#404040")
    if droite:
        ecrire(im, droite, I1, 29, "#6A6A6A", None, 1, "d")
    return im


# ------------------------------------------------------------------ menu : deux branches de trois
F = 36                                                      # cote d'un cadre du menu
CXS, CYS, RX, RY = (212, 320, 428), (70, 178), 88, 146
GENRES = ("but", "defi", "tache", "but", "tache", "tache")


def noeud(i):
    return CXS[i % 3], CYS[i // 3]


def fond_menu():
    im = fenetre(TITRE, SOUS_TITRE)
    traits = [(RX + 30, RY, 148, RY), (148, CYS[0], 148, CYS[1])] + [(148, y, CXS[2], y) for y in CYS]
    relier(im, traits)
    halo(im, RX, RY, 62, "#1C8A66", .6, 6)
    t = logo("GLYPHARA", 2, ("#E9FFF6", "#8FF5D0", "#74DDB6", "#2E9C76"), "#0E5A41", "#04100C", 2)
    im.alpha_composite(t, (RX - t.width // 2, 62))
    c = cadre_progres("defi", 34, ("#1C8A66", "#8FF5D0", "#0B4231", "#0E3A2D"))
    im.alpha_composite(grand(c, 2), (RX - 34, RY - 34))
    im.alpha_composite(rune("glyphara", "#0A2A20", 4), (RX - 17, RY - 17))
    im.alpha_composite(rune("glyphara", "#8FFFD9", 4), (RX - 18, RY - 18))
    for i in range(6):
        x, y = noeud(i)
        im.alpha_composite(cadre_progres(GENRES[i], F), (x - F // 2, y - F // 2))
    im = grand(im)
    for i, x in enumerate(ENTREES):
        cx, cy = noeud(i)
        poser(im, icone(x["icone"].lower(), 24), cx - 12, cy - 12)
    return im


VL, VH = 106, 92                                            # la bulle d'un progres vise


def survol(i, x):
    """Le progres vise s'ouvre : cadre dore, bandeau de titre, description dessous."""
    im = toile(VL, VH)
    rect(im, 1, 16, VL - 2, VH - 1, "#000000")
    rect(im, 0, 17, VL - 1, VH - 2, "#000000")
    biseau(im, 1, 17, VL - 2, VH - 2, "#262630", "#5C5C6A", "#14141A", 1)
    biseau(im, 1, 17, VL - 2, 57, BLEU, "#4FB4E6", "#063F5E", 1)
    rect(im, 1, 58, VL - 2, 58, "#000000")
    im.alpha_composite(cadre_progres(GENRES[i], F, OR), (VL // 2 - F // 2, 0))
    im = grand(im)
    poser(im, icone(x["icone"].lower(), 24), VL // 2 - 12, F // 2 - 12)
    return im


# ------------------------------------------------------------------ wiki et ameliorations
def panneau(im, x0, y0, x1, y1, titre=0, c=BLEU):
    """Bulle d'un progres ouvert. titre : hauteur du bandeau."""
    rect(im, x0 + 1, y0, x1 - 1, y1, "#000000")
    rect(im, x0, y0 + 1, x1, y1 - 1, "#000000")
    biseau(im, x0 + 1, y0 + 1, x1 - 1, y1 - 1, "#262630", "#5C5C6A", "#14141A", 1)
    if titre:
        biseau(im, x0 + 1, y0 + 1, x1 - 1, y0 + titre, c, "#4FB4E6" if c == BLEU else "#FFE58A", "#063F5E" if c == BLEU else "#7E4C08", 1)
        rect(im, x0 + 1, y0 + titre + 1, x1 - 1, y0 + titre + 1, "#000000")


CATS = [(44 + i % 2 * 92, 49 + i // 2 * 25) for i in range(5)]
ORES = [(76 + i % 3 * 60, 145 + i // 3 * 41) for i in range(9)]                                  # centres


def fond_wiki():
    im = fenetre("Wiki")
    relier(im, [(36, CATS[2][1] + 11, 36, 227), (36, CATS[2][1] + 11, 50, CATS[2][1] + 11)] + [(36, y, 194, y) for y in (145, 186, 227)])
    for (x, y), c in zip(CATS, CATEGORIES):
        im.alpha_composite(cadre_progres("tache", 22, OR if c["glyphe"] == "minerai" else GRIS), (x, y))
    for (x, y), m in zip(ORES, MINERAIS):
        im.alpha_composite(cadre_progres("tache", 24, OR if m == "IRON_ORE" else GRIS), (x - 12, y - 12))
    panneau(im, 240, 48, 473, 255, 28)
    im.alpha_composite(cadre_progres("but", F, OR), (244, 44))
    im = grand(im)
    poser(im, cube("iron_ore", 24), 250, 50)
    for (x, y), c in zip(CATS, CATEGORIES):
        poser(im, icone({"prairie": "grass_block", "generateur": "lava_bucket", "minerai": "diamond_ore", "pioche": "wooden_pickaxe", "commande": "oak_sign"}[c["glyphe"]]), x + 3, y + 3)
    for (x, y), m in zip(ORES, MINERAIS):
        poser(im, cube(m.lower()), x - 8, y - 8)
    return im


NX = [64 + i * 55 for i in range(8)]                          # la chaine des niveaux


def case_niveau(n, cote=26):
    tons = OR if n <= NIVEAU else GRIS
    im = cadre_progres("defi" if n == NIVEAU else "tache", cote, tons)
    m = masque_texte(str(n))
    tampon(im, m, cote // 2 - 2, cote // 2 - 4, "#3F2604" if n <= NIVEAU else "#3A3A3A")
    tampon(im, m, cote // 2 - 3, cote // 2 - 5, "#FFFFFF")
    return im


def fond_ameliorations():
    im = fenetre("Générateur", f"Niveau {NIVEAU} sur 8")
    relier(im, [(NX[NIVEAU - 1], 64, NX[7], 64), (NX[NIVEAU], 64, NX[NIVEAU], 92)])
    relier(im, [(NX[0], 64, NX[NIVEAU - 1], 64), (NX[NIVEAU - 1], 64, NX[NIVEAU - 1], 84), (134, 84, NX[NIVEAU - 1], 84), (134, 84, 134, 92)], "#FFD45A")
    halo(im, NX[NIVEAU - 1], 64, 34, "#FFC83A", .55, 4)
    for n in range(1, 9):
        c = 36 if n == NIVEAU else 26
        im.alpha_composite(case_niveau(n, c), (NX[n - 1] - c // 2, 64 - c // 2))
    panneau(im, 40, 92, 228, 255, 18, "#B57A12")
    panneau(im, 240, 92, 473, 255, 18)
    return grand(im)


def jauge(v):
    """Barre de boss debout : une encoche tous les cinq pour cent."""
    im = toile(16, v * 3)
    h = im.height
    rect(im, 0, 0, 15, h - 1, "#000000")
    rect(im, 1, 1, 14, h - 1, "#1F9E5A")
    rect(im, 1, 1, 4, h - 1, "#7BF0A8")
    rect(im, 12, 1, 14, h - 1, "#0F5E34")
    rect(im, 1, 1, 14, 1, "#C9FFDD")
    for k in range(15, h, 15):
        rect(im, 1, h - k, 14, h - k, "#0B3D22")
    return im


def images():
    r = {**icones(), "fond-menu": fond_menu(), "fond-wiki": fond_wiki(), "fond-am": fond_ameliorations()}
    r.update({f"v-{i}": survol(i, x) for i, x in enumerate(ENTREES)})
    r.update({f"b-{n}": grand(jauge(v)) for n, v in fer() if v})
    return r


CSS = css_commun("#FFFFFF", "#000000") + """.onglet { position: absolute; top: 4px; height: 42px; display: flex; align-items: center; gap: 8px; padding: 0 14px 2px; color: #404040; text-shadow: none; background: #C6C6C6; border: 2px solid #000000; border-bottom: none; border-radius: 4px 4px 0 0; box-shadow: inset 2px 2px 0 #FFFFFF, inset -2px 0 0 #555555; }
.quitter { right: 64px; }
.revenir { left: 64px; }
.touche { padding: 0 6px; color: #FFFFFF; text-shadow: none; background: #404040; }
.rappel { position: absolute; left: 0; right: 0; bottom: 5px; text-align: center; }
.doux, .reste { color: #A8A8A8; }
i { color: #FFD45A; font-style: normal; }
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir">← Menus</a>\n'


def menu():
    css = CSS + f""".ch img {{ position: absolute; left: 0; top: 0; width: {VL * 2}px; height: {VH * 2}px; opacity: 0; }}
.vu img, .ch:hover img {{ opacity: 1; }}
.ch b {{ position: absolute; left: 0; width: {VL * 2}px; top: 86px; text-align: center; color: #FFFFFF; white-space: nowrap; }}
.ch span {{ position: absolute; left: 8px; width: {VL * 2 - 16}px; top: 124px; text-align: center; color: #B4B4B4; }}
.vu span, .ch:hover span {{ color: #7BF0A8; }}
"""
    ch = ""
    for i, x in enumerate(ENTREES):
        cx, cy = noeud(i)
        ch += f'<a class="ch{classe_entree(i)}" style="{a(cx - VL // 2, cy - F // 2, VL, VH)}"><img src="v-{i}.png"><b>{e(x["titre"])}</b><span>{e(x["texte"])}</span></a>\n'
    return page(TITRE, css, f'<img class="fond" src="fond-menu.png">\n{ch}{SORTIE}')


def wiki():
    css = CSS + """.c { position: absolute; white-space: nowrap; }
.o { position: absolute; width: 120px; text-align: center; }
.ici { color: #FFD45A; }
.pied a { color: #6FD0FF; }
"""
    cat = "".join(f'<a class="c{" ici" if c["glyphe"] == "minerai" else ""}" style="{a(x + 26, y + 6)}">{e(c["nom"])}</a>' for (x, y), c in zip(CATS, CATEGORIES))
    ore = "".join(f'<a class="o{" ici" if m == "IRON_ORE" else ""}" style="{a(x - 30, y + 13)}">{e(v["nom"])}</a>' for (x, y), (m, v) in zip(ORES, MINERAIS.items()))
    return page("Fer", css, f"""<img class="fond" src="fond-wiki.png">
{cat}{ore}
<h1 style="{a(286, 54)}">Fer</h1>
<p style="{a(248, 82, 220)}">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<p style="{a(248, 105, 220)} color: #7BF0A8">Chance par bloc, selon le niveau du générateur</p>
<div class="barres" style="{a(248, 128, 218, 78)}">{barres(26, lambda v: v * 3)}</div>
<div style="{a(248, 206, 218, 1)} background: #FFFFFF"></div>
<div class="barres doux" style="{a(248, 208, 218)}">{"".join(f'<div style="width: 52px">{n}</div>' for n in range(1, 9))}</div>
<p style="{a(248, 219, 220)}">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied" style="{a(248, 242, 218)}"><a>← Cuivre</a><a>Tous les minerais</a><a>Redstone →</a></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + """.l { gap: 12px; height: 39px; border-bottom: 2px solid #3C3C48; }
.gain { height: 34px; }
.gain u { margin-right: 14px; color: #B4B4B4; }
.gain b { color: #7BF0A8; }
.prix { height: 22px; }
.prix b { color: #FFD45A; }
.reste, .reste b { color: #A8A8A8; }
.acheter { display: flex; align-items: center; justify-content: center; background: #1F9E5A; border: 2px solid #000000; box-shadow: inset 2px 2px 0 #7BF0A8, inset -2px -2px 0 #0F5E34; }
"""
    return page("Améliorations", css, f"""<img class="fond" src="fond-am.png">
<p style="{a(48, 97)}">Maintenant, sur 100 blocs</p><div style="{a(48, 113, 172)}">{maintenant()}</div>
<p style="{a(248, 97)}">Niveau {NIVEAU + 1} : ce qui augmente, sur 100 blocs</p><div style="{a(248, 113, 218)}">{ensuite()}<div style="height: 6px"></div>{prix()}</div>
<a class="acheter" style="{a(266, 228, 182, 22)}">Améliorer</a>
{REVENIR}{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
PLACES = ((3, 1), (5, 1), (7, 1), (3, 3), (5, 3), (7, 3))


def coffre_fond(l, h, lignes, quoi):
    l, h = l // 2, h // 2
    im = toile(l, h)
    f = Image.new("L", (l, h))
    d = ImageDraw.Draw(f)
    for k in range(3):
        d.rectangle((2 - k, k, l - 3 + k, h - 1 - k), fill=255)
    tampon(im, f, 0, 0, "#000000")
    m = reduire(f, 1)
    tampon(im, m, 0, 0, "#C6C6C6")
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, 2, 2)), 0, 0, "#FFFFFF")
    tampon(im, ImageChops.subtract(m, ImageChops.offset(m, -2, -2)), 0, 0, "#555555")
    tampon(im, reduire(m, 2), 0, 0, "#C6C6C6")
    if quoi == "menus":
        y1 = 17 + lignes * 18
        biseau(im, 6, 16, l - 7, y1, "#000000", "#373737", "#FFFFFF", 1)
        carreler(im, 7, 17, l - 8, y1 - 1, [("deepslate_tiles", 8), ("cracked_deepslate_tiles", 1), ("deepslate_bricks", 1)], 3, .5, "#0A0A10")
        p = [(7 + 18 * c + 9, 17 + 18 * lg + 9) for c, lg in PLACES]
        ry = 17 + 45
        relier(im, [(30, ry, 52, ry), (52, p[0][1], 52, p[3][1]), (52, p[0][1], p[2][0], p[0][1]), (52, p[3][1], p[5][0], p[3][1])])
        lueur(im, 28, ry, 24, "#1C8A66", .7, 4)
        im.alpha_composite(cadre_progres("defi", 34, ("#1C8A66", "#8FF5D0", "#0B4231", "#0E3A2D")), (11, ry - 17))
        im.alpha_composite(rune("glyphara", "#8FFFD9", 2), (19, ry - 9))
        for i, (x, y) in enumerate(p):
            im.alpha_composite(cadre_progres("tache", 22), (x - 11, y - 11))
    return grand(im, 2)


def coffre_case(im, x, y, genre):
    c = toile(18, 18)
    biseau(c, 0, 0, 17, 17, "#8B8B8B", "#373737", "#FFFFFF", 1)
    im.alpha_composite(grand(c, 2), (x, y))


def coffre_icone(x):
    return objet(x["icone"].lower() if x else "barrier", 64)


def coffre_niveau(n, etat):
    im = cadre_progres("tache", 16, GRIS if etat == "futur" else OR if etat == "actuel" else ("#1F9E5A", "#7BF0A8", "#0F5E34", "#157A44"))
    ecrire(im, str(n), 5, 3, "#FFFFFF", "#2A2A2A")
    return grand(im, 4)


def coffre_bouton(im, x, y, l, h, t, principal):
    l, h = l // 2, h // 2
    c = toile(l, h)
    biseau(c, 1, 1, l - 2, h - 2, *(("#1F9E5A", "#7BF0A8", "#0F5E34") if principal else ("#6E6E6E", "#AFAFAF", "#3F3F3F")), 1)
    cadre(c, 0, 0, l - 1, h - 1, "#000000")
    ecrire(c, t, l / 2, 4, "#FFFFFF", "#2A2A2A", 1, "m")
    im.alpha_composite(grand(c, 2), (x, y))


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 4), "icone": coffre_icone,
                   "niveau": coffre_niveau, "titre": "#404040", "texte": "#404040", "inventaire": "#404040", "bulle": "#6FD0FF"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#08080C", .55)
