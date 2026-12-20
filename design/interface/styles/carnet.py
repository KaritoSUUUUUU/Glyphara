"""Style A4, Carnet du runiste : un carnet de terrain. Croquis au crayon, etiquettes collees, runes au tampon, ecriture a la main."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageOps

from charte import police as police_mc
from commun import H, W, Traits, bruit, degrade, e, ombre, page, polygone, rgb, teindre
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux
from livre import classe_entree, faces, fonte, golem, ile, livre, pages, pol

MINE, BLEU, ROUGE, JAUNE, PAPIER, DOUX = "#3E3A36", "#27406E", "#C2321F", "#FFD84A", "#F7F0DC", "#6E6656"
GL, GT, DL, DT = 106, 72, 544, 72                          # coins des deux pages, en pixels de page


# ------------------------------------------------------------------ la main
def main_levee(pts, amp, graine, pas=14):
    """Le meme chemin, trace par une main : il flotte un peu, sans trembler."""
    r, out = random.Random(graine), []
    ph = [r.uniform(0, 6.28) for _ in range(4)]
    s = 0
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        d = math.hypot(x1 - x0, y1 - y0)
        n = max(1, round(d / pas))
        for i in range(n):
            u = s + d * i / n
            out.append((x0 + (x1 - x0) * i / n + amp * (math.sin(u / 41 + ph[0]) + .5 * math.sin(u / 17 + ph[1])),
                        y0 + (y1 - y0) * i / n + amp * (math.sin(u / 37 + ph[2]) + .5 * math.sin(u / 19 + ph[3]))))
        s += d
    out.append((pts[-1][0] + amp * math.sin(s / 41 + ph[0]), pts[-1][1] + amp * math.sin(s / 37 + ph[2])))
    return out


def grain(m, force=1.0, graine=31):
    """Crayon ou tampon : le papier garde des manques."""
    b = bruit(*m.size, (5, 3, 2), graine)
    return ImageChops.multiply(m, b.point(lambda v: 255 if v > 118 else max(0, int(255 - (118 - v) * 4.2 * force))))


def rond(x, y, rx, ry, graine, tours=1.12):
    """Un cercle fait a la main : il se croise au lieu de se fermer."""
    r, a0 = random.Random(graine), -2.2
    n = 46
    return [(x + (rx + 5 * i / n) * math.cos(a0 + tours * 2 * math.pi * i / n) + r.uniform(-.5, .5), y + (ry - 4 * i / n) * math.sin(a0 + tours * 2 * math.pi * i / n) + r.uniform(-.5, .5)) for i in range(n + 1)]


def courbe(a, b, creux):
    """Arc de a vers b. creux : fleche de l'arc, en pixels."""
    mx, my, dx, dy = (a[0] + b[0]) / 2, (a[1] + b[1]) / 2, b[0] - a[0], b[1] - a[1]
    d = math.hypot(dx, dy)
    c = (mx - dy / d * creux * 2, my + dx / d * creux * 2)
    return [((1 - t) ** 2 * a[0] + 2 * t * (1 - t) * c[0] + t * t * b[0], (1 - t) ** 2 * a[1] + 2 * t * (1 - t) * c[1] + t * t * b[1]) for t in (i / 16 for i in range(17))]


def fleche(t, pts, ep, s=16):
    t.ligne(pts, ep)
    (x0, y0), (x1, y1) = pts[-3], pts[-1]
    a = math.atan2(y1 - y0, x1 - x0)
    t.ligne((pol(x1, y1, s, a + 2.6), (x1, y1), pol(x1, y1, s, a - 2.5)), ep)


def bout_de_scotch(long, graine, large=52):
    """Ruban de papier : dents de scie aux deux bouts, presque transparent."""
    r = random.Random(graine)
    h = large + 12
    g = [(6 + (4 if i % 2 else 0) + r.uniform(-1, 1), 6 + large * i / 8) for i in range(9)]
    d = [(long + 6 - (4 if i % 2 else 0) + r.uniform(-1, 1), 6 + large * i / 8) for i in range(9)]
    m = polygone(long + 12, h, g + d[::-1], 3)
    im = degrade(bruit(long + 12, h, (40, 12, 3), graine), "#D9C27E", "#F2E3B0").convert("RGBA")
    im.putalpha(m.point(lambda v: v * 205 // 255))
    im.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 2, 2)), "#FFFFFF", .5))
    im.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, -2, -2)), "#7A6230", .4))
    return im


def coller(im, piece, x, y, angle=0, ombrage=None):
    """Pose une piece, centree en x, y, tournee de angle degres."""
    marge = 24 if ombrage else 4
    c = Image.new("RGBA", (piece.width + 2 * marge, piece.height + 2 * marge))
    c.alpha_composite(piece, (marge, marge))
    c = c.rotate(angle, Image.BICUBIC, expand=True)
    if ombrage:
        c = ombre(c, *ombrage)
    im.alpha_composite(c, (round(x - c.width / 2), round(y - c.height / 2)))


def feuille(l, h, graine, bas="#EFE5CC", haut="#FCF8EC", dechire=False):
    """Un morceau de papier coupe aux ciseaux, ou dechire en bas."""
    r = random.Random(graine)
    pts = [(2, 3), (l * .5, 2 + r.uniform(0, 2)), (l - 3, 2), (l - 2, h * .5), (l - 3, h - 4)]
    pts += [(x, h - 4 - (r.uniform(0, 9) if dechire else r.uniform(0, 1.5))) for x in range(l - 12, 8, -(9 if dechire else 120))] + [(3, h - 4)]
    im = degrade(bruit(l, h, (160, 40, 8, 2), graine), bas, haut).convert("RGBA")
    im.putalpha(polygone(l, h, pts, 3))
    return im


# ------------------------------------------------------------------ croquis
def croquis(nom, l, h):
    """L'ile au crayon : traits, hachures dans les ombres, lavis d'aquarelle un peu decale."""
    s = ile(nom, l, h)
    a, g = s.getchannel("A"), Image.new("RGB", s.size, "#FFFFFF")
    g.paste(s, (0, 0), s)
    plein = a.point(lambda v: 255 if v > 110 else 0)
    lisse = g.filter(ImageFilter.MedianFilter(3))
    gris = ImageOps.autocontrast(lisse.convert("L"), mask=plein)
    traits = ImageChops.difference(gris.filter(ImageFilter.GaussianBlur(.8)), gris.filter(ImageFilter.GaussianBlur(3.2))).point(lambda v: min(255, max(0, v - 7) * 9))
    bord = ImageChops.subtract(plein.filter(ImageFilter.MaxFilter(5)), plein.filter(ImageFilter.MinFilter(3)))
    im = Image.new("RGBA", (s.width + 12, s.height + 12))
    lavis = lisse.filter(ImageFilter.MedianFilter(7)).filter(ImageFilter.GaussianBlur(2))
    vif = Image.blend(lavis.convert("L").convert("RGB"), lavis, 1.55).point(lambda v: min(255, int(v * 1.2 + 34)))
    c = vif.convert("RGBA")
    c.putalpha(ImageChops.multiply(plein.filter(ImageFilter.GaussianBlur(1.6)), bruit(*s.size, (90, 26, 6), 12).point(lambda v: 120 + v // 3)))
    im.alpha_composite(c, (9, 8))
    for pas, seuil, sens in ((9, 112, 1), (9, 66, -1)):     # hachures : un sens, puis croisees dans le noir
        t = Traits(s.width, s.height, 2)
        for k in range(-s.height, s.width + s.height, pas):
            t.ligne(((k, 0), (k + sens * s.height * .7, s.height)), 1.5)
        zone = ImageChops.multiply(gris.filter(ImageFilter.GaussianBlur(4)).point(lambda v, q=seuil: 255 if v < q else 0), plein)
        im.alpha_composite(teindre(grain(ImageChops.multiply(t.masque(), zone)), MINE, .55), (6, 6))
    im.alpha_composite(teindre(grain(ImageChops.multiply(traits, plein), .6), MINE, .85), (6, 6))
    im.alpha_composite(teindre(grain(bord, .5), MINE), (6, 6))
    return im


def ecrire(im, t, x, y, taille, couleur, ancre="lm", police="PatrickHand-Regular"):
    ImageDraw.Draw(im).text((x, y), t, font=fonte(police, taille), fill=rgb(couleur), anchor=ancre)


def planche():
    """Le croquis de l'ile, annote au crayon rouge, sur sa feuille a part."""
    l, h = 740, 640
    im = feuille(l, h, 6, "#F4ECD8", "#FFFDF5")
    i = croquis("prairie", 520, 596)
    ox, oy = (l - i.width) // 2, 24
    im.alpha_composite(i, (ox, oy))
    p = lambda u, v: (ox + i.width * u, oy + i.height * v)
    t = Traits(l, h, 3)
    fleche(t, courbe((112, 122), p(.13, .31), -14), 3.4)
    fleche(t, courbe((596, 92), p(.815, .085), 8), 3.4)
    fleche(t, courbe((610, 476), p(.665, .455), 26), 3.4)
    fleche(t, courbe((108, 520), (122, 600), -8), 3.4)
    im.alpha_composite(teindre(grain(t.masque(), .5), ROUGE))
    ecrire(im, "le générateur", 30, 96, 38, ROUGE)
    ecrire(im, "une ruine", 722, 94, 38, ROUGE, "rm")
    ecrire(im, "ton coffre", 714, 500, 38, ROUGE, "rm")
    ecrire(im, "le vide", 60, 490, 38, ROUGE)
    return im


# ------------------------------------------------------------------ le carnet
def crayon(long=560):
    """Un crayon de bois, pointe en haut."""
    l = 40
    im = Image.new("RGBA", (l, long))
    for pts, c in (([(6, 70), (14, 70), (14, long - 58), (6, long - 58)], "#2F6E5A"), ([(14, 70), (26, 70), (26, long - 58), (14, long - 58)], "#3F8E74"), ([(26, 70), (34, 70), (34, long - 58), (26, long - 58)], "#1F4F40"),
                   ([(6, 72), (20, 8), (34, 72), (30, 78), (26, 71), (20, 78), (14, 71), (10, 78)], "#E2BE8A"), ([(15.4, 29), (20, 8), (24.6, 29)], "#2E2B28"),
                   ([(5, long - 58), (35, long - 58), (35, long - 30), (5, long - 30)], "#C9A24A"), ([(6, long - 30), (34, long - 30), (33, long - 6), (7, long - 6)], "#D0776A")):
        im.alpha_composite(teindre(polygone(l, long, pts, 4), c))
    t = Traits(l, long, 3)
    for y in (long - 51, long - 44, long - 37):
        t.ligne(((5, y), (35, y)), 2)
    im.alpha_composite(teindre(t.masque(), "#6E4F14", .8))
    t = Traits(l, long, 4)
    for i, r in enumerate(("glyphara", "minerai", ENTREES[0]["glyphe"])):
        t.rune(r, 20, long - 92 - i * 26, 14, 1.8, 255, 90)
    im.alpha_composite(teindre(t.masque(), "#F0D58A"))
    return im


def fond(menu):
    im = livre(("#4E3A26", "#8A6B48"), "#C9A77A", ("#EADFC4", "#FBF6E6"), "#9A8050", "#C4AE7C", "#4A3B26", "#FFFFFF", ("#C9BB98", "#EFE6CE"), None, 27, .6)
    m = pages()
    t = Traits(W, H, 2)                                     # papier a points
    for y in range(134, 1060, 34):
        for x in range(130, 1930, 34):
            t.disque(x, y + 24 * math.exp(-abs(x - 1024) / 60), 1.9)
    im.alpha_composite(teindre(ImageChops.multiply(t.masque(), m), "#7C93A6", .55))
    t, r = Traits(W, H, 2), random.Random(8)                # pates d'encre
    for x, y, n, s in ((664, 1018, 9, 9), (1106, 1030, 6, 5)):
        t.disque(x, y, s * 1.5)
        for _ in range(n):
            t.disque(x + r.gauss(0, s * 2.6), y + r.gauss(0, s * 1.7), r.uniform(1, s * .5))
    im.alpha_composite(teindre(t.masque(), BLEU, .85))
    if menu:
        coller(im, planche(), 570, 662, 1.3, (8, 3, 7, .4))
        coller(im, bout_de_scotch(150, 3), 250, 360, 38)
        coller(im, bout_de_scotch(150, 4), 890, 346, -36)
    else:
        coller(im, golem(128, croquis="#F3EAD2", oeil="#3C8F84", encre=MINE), 850, 936, -3)
    coller(im, crayon(), 1890, 640, -2.5, (7, 5, 8, .5))
    return im


# ------------------------------------------------------------------ etiquettes du menu
EL, EH = 366, 64
TEINTES = ("#F3E3B4", "#E4EBD6", "#F6D9C4", "#DCE7EC", "#F3E3B4", "#E4EBD6")


def tampon(nom, cote, couleur=BLEU, graine=3, cercle=False):
    """Rune au tampon encreur : un cadre, des manques."""
    t = Traits(cote, cote, 4)
    q = cote * .07
    if cercle:
        t.cercle(cote / 2, cote / 2, cote * .43, cote * .045)
    else:
        t.ligne([(q, q), (cote - q, q), (cote - q, cote - q), (q, cote - q), (q, q)], cote * .045)
    t.rune(nom, cote / 2, cote / 2, cote * .58, cote * .062)
    return teindre(grain(t.masque(), .3 if cercle else .55, graine), couleur, .95)


def etiquette(i, x):
    l, h = EL * 2, EH * 2
    angle = (-.7, .5, -.4, .8, -.6, .4)[i]
    im = Image.new("RGBA", (l, h))
    c = rgb(TEINTES[i])[:3]
    clair = "#%02X%02X%02X" % tuple(min(255, v + 12) for v in c)
    f = feuille(l - 36, h - 18, 40 + i, TEINTES[i], clair)
    coller(im, f, l / 2, h / 2, angle, (4, 1, 4, .38))
    coller(im, tampon(x["glyphe"], 84, graine=i + 3), 76, h / 2, angle * 5)
    coller(im, bout_de_scotch(64, 20 + i, 30), (l - 44, l - 150)[i % 2], (20, 14)[i % 2], (40, 3)[i % 2])
    return im


def survol(x):
    """Surligneur sous le titre, rune entouree, fleche : ce que la main ajoute."""
    l, h = EL * 2, EH * 2
    im = Image.new("RGBA", (l, h))
    n = fonte("Kalam-Bold", 44).getlength(x["titre"])
    t = Traits(l, h, 2)
    t.ligne(main_levee([(146, 46), (150 + n, 42)], 1.2, 5), 34)
    im.alpha_composite(teindre(t.masque(), JAUNE, .85))
    t = Traits(l, h, 3)
    t.ligne(rond(76, h / 2, 55, 53, 4), 4.6)
    fleche(t, courbe((l - 100, 70), (l - 44, 62), -8), 4.6, 20)
    im.alpha_composite(teindre(grain(t.masque(), .5), ROUGE))
    return im


# ------------------------------------------------------------------ wiki et ameliorations
def trait(l, graine=1, couleur=ROUGE, double=False):
    t = Traits(l * 2, 20, 3)
    t.ligne(main_levee([(6, 7), (l * 2 - 8, 6)], 1.6, graine), 4)
    if double:
        t.ligne(main_levee([(22, 14), (l * 2 - 40, 13)], 1.4, graine + 1), 3)
    return teindre(grain(t.masque(), .5), couleur)


def petite_fleche(sens, couleur):
    t = Traits(40, 28, 4)
    fleche(t, [(4, 15), (14, 13), (24, 13), (35, 14)] if sens > 0 else [(36, 15), (26, 13), (16, 13), (5, 14)], 3.4, 12)
    return teindre(t.masque(), couleur)


CB = ("#B5562B", "#D98A55")                                 # crayon de couleur, rouille


def graphique():
    """Un bout de papier millimetre scotche, les barres au crayon de couleur, les axes a la main."""
    l, h = 776, 372
    f = feuille(l, h, 14, "#F2F6F2", "#FFFFFF")
    t, g = Traits(l, h, 1), Traits(l, h, 1)
    for k in range(0, max(l, h), 14):
        c = g if k % 70 == 0 else t
        c.ligne(((k, 0), (k, h)), 1)
        c.ligne(((0, k), (l, k)), 1)
    m = f.getchannel("A")
    f.alpha_composite(teindre(ImageChops.multiply(t.masque(), m), "#7FB4C4", .35))
    f.alpha_composite(teindre(ImageChops.multiply(g.masque(), m), "#5A98AE", .55))
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    bas, axe, gomme = h - 64, Traits(l, h, 3), []
    for i, n in enumerate(v):
        x0, x1 = 34 + i * 90, 34 + i * 90 + 72
        y = bas - 224 * n / max(v)
        if n:
            r = random.Random(i)
            p, q = Traits(l, h, 2), Traits(l, h, 2)
            ligne = [(x0, bas), (x0, y), (x1, y), (x1, bas)]
            for k in range(int(y) - 60, bas + 10, 7):       # allers et retours du crayon
                p.ligne(((x0 - r.uniform(0, 5), k + 60 + r.uniform(-2, 2)), (x1 + r.uniform(0, 5), k + r.uniform(-2, 2))), 5)
            b = Image.new("L", (l, h))
            ImageDraw.Draw(b).rectangle((x0 - 4, y - 2, x1 + 4, bas), fill=255)
            f.alpha_composite(teindre(b, CB[1], .32))
            f.alpha_composite(teindre(grain(ImageChops.multiply(p.masque(), b), 1, i), CB[0], .8))
            q.ligne(main_levee(ligne, 1.3, i + 3), 3.4)
            f.alpha_composite(teindre(grain(q.masque(), .4), MINE))
        gomme.append(((x0 + x1) / 2, (y if n else bas) - 20, f"{n} %", MINE if n else DOUX))
        gomme.append(((x0 + x1) / 2, bas + 26, str(i + 1), DOUX))
    axe.ligne(main_levee([(16, bas + 2), (l - 22, bas)], 1.4, 2), 4)
    f.alpha_composite(teindre(grain(axe.masque(), .4), MINE))
    for x, y, s, c in gomme:
        ecrire(f, s, x, y, 32, c, "mm", "Kalam-Bold")
    im = Image.new("RGBA", (800, 420))
    coller(im, f, 400, 214, .5, (6, 2, 5, .35))
    coller(im, bout_de_scotch(130, 9, 40), 400, 30, -2)
    return im


def cases():
    """Huit cases cochees a la main. Le niveau du joueur est entoure en rouge."""
    l, h = 752, 124
    im, b, r, d = Image.new("RGBA", (l, h)), Traits(l, h, 3), Traits(l, h, 3), Traits(l, h, 3)
    for i in range(1, 9):
        x = 46 + (i - 1) * 94
        carre = main_levee([(x - 22, 24), (x + 22, 23), (x + 23, 67), (x - 22, 68), (x - 22, 22)], .9, i)
        (b if i <= NIVEAU else d).ligne(carre, 3.6 if i <= NIVEAU else 2.8)
        if i <= NIVEAU:
            b.ligne(main_levee([(x - 13, 44), (x - 3, 58), (x + 26, 12)], .8, i + 9), 6)
        if i == NIVEAU:
            r.ligne(rond(x, 60, 43, 55, 6), 4.6)
    for t, c in ((d, DOUX), (b, BLEU), (r, ROUGE)):
        im.alpha_composite(teindre(grain(t.masque(), .4), c))
    for i in range(1, 9):
        ecrire(im, str(i), 46 + (i - 1) * 94, 92, 34, ROUGE if i == NIVEAU else BLEU if i < NIVEAU else DOUX, "mm", "Kalam-Bold")
    return im


def bouton(l=560, h=112):
    """Etiquette verte, filet a la main."""
    im = Image.new("RGBA", (l, h))
    f = feuille(l - 28, h - 22, 61, "#3B7F62", "#4F9A79")
    t = Traits(l - 28, h - 22, 3)
    t.ligne(main_levee([(12, 13), (l - 41, 11), (l - 40, h - 36), (12, h - 35), (12, 11)], 1.2, 5), 3)
    f.alpha_composite(teindre(grain(t.masque(), .5), "#F7F0DC", .9))
    coller(im, f, l / 2, h / 2 - 1, -.5, (5, 1, 5, .45))
    return im


def images():
    r = {"menu-fond": fond(True), "fond": fond(False), "graphique": graphique(), "cases": cases(), "bouton": bouton(), "souligne": trait(230, 3, ROUGE, True),
         "petit": trait(112, 5), "fl-d": petite_fleche(1, MINE), "fl-dr": petite_fleche(1, BLEU), "fl-g": petite_fleche(-1, MINE), "fl-gb": petite_fleche(-1, BLEU)}
    for i, x in enumerate(ENTREES):
        r[f"e-{i}"], r[f"v-{i}"] = etiquette(i, x), survol(x)
    for i, c in enumerate(CATEGORIES):
        r[f"t-{c['glyphe']}"] = tampon(c["glyphe"], 84, ROUGE if c["glyphe"] == "minerai" else BLEU, i, True)
    return r


# ------------------------------------------------------------------ pages
CSS = faces(Titre="Kalam-Bold", Main="PatrickHand-Regular") + f"""body {{ font-family: Main, cursive; font-size: 20px; line-height: 23px; color: {MINE}; }}
h1 {{ font-family: Titre; font-size: 38px; line-height: 42px; font-weight: 400; color: {MINE}; }}
h3 {{ font-size: 20px; line-height: 23px; font-weight: 400; color: {BLEU}; }}
b {{ font-family: Titre; font-weight: 400; }}
.g {{ position: absolute; left: {GL}px; top: {GT}px; width: 376px; height: 432px; }}
.d {{ position: absolute; left: {DL}px; top: {DT}px; width: 376px; height: 432px; }}
.doux {{ color: {DOUX}; }}
.onglet {{ position: absolute; top: 4px; height: 33px; display: flex; align-items: center; gap: 9px; padding: 0 12px; color: {MINE}; background: linear-gradient(#FBE77E, #F0CE4E); border-radius: 2px 2px 0 0; box-shadow: 0 -1px 4px rgba(0, 0, 0, .35); }}
.quitter {{ right: 104px; }}
.revenir {{ left: 104px; }}
.onglet img {{ width: 20px; height: 14px; }}
.touche {{ font-family: Titre; font-size: 15px; line-height: 20px; padding: 0 7px; color: {PAPIER}; background: {MINE}; border-radius: 4px; text-shadow: none; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 4px; text-align: center; color: {PAPIER}; text-shadow: 0 1px 2px #000, 0 0 6px #000; }}
.rappel .touche {{ color: {MINE}; background: #F6DC66; }}
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir"><img src="fl-g.png">Menus</a>\n'


def menu():
    css = CSS + f""".ch {{ position: relative; display: flex; align-items: center; width: {EL}px; height: {EH}px; margin-bottom: 8px; padding-left: 74px; }}
.ch img {{ position: absolute; left: 0; top: 0; width: {EL}px; height: {EH}px; }}
.ch .v {{ opacity: 0; }}
.vu .v, .ch:hover .v {{ opacity: 1; }}
.ch div {{ position: relative; }}
.ch b {{ display: block; font-size: 22px; line-height: 25px; color: {MINE}; }}
.ch span {{ display: block; line-height: 20px; color: #5A5346; }}
.vu span, .ch:hover span {{ color: {MINE}; }}
"""
    ch = "".join(f'<a class="ch{classe_entree(i)}"><img src="e-{i}.png"><img class="v" src="v-{i}.png"><div><b>{e(x["titre"])}</b><span>{e(x["texte"])}</span></div></a>\n' for i, x in enumerate(ENTREES))
    return page(TITRE, css, f"""<img class="fond" src="menu-fond.png">
<h1 style="position: absolute; left: 120px; top: 62px; font-size: 50px; line-height: 56px">{TITRE}</h1>
<img src="souligne.png" style="position: absolute; left: 118px; top: 116px; width: 230px; height: 10px">
<p style="position: absolute; left: 122px; top: 128px; font-size: 23px; color: {BLEU}">{e(SOUS_TITRE)}</p>
<div class="d" style="left: 548px; top: 73px">{ch}</div>
{SORTIE}""")


def wiki():
    css = CSS + f""".cats {{ display: flex; flex-wrap: wrap; gap: 4px 6px; margin-top: 8px; }}
.cat {{ display: flex; align-items: center; gap: 10px; width: 184px; height: 46px; font-size: 22px; }}
.cat img {{ width: 42px; height: 42px; }}
.noms {{ display: flex; flex-wrap: wrap; margin-top: 4px; }}
.nom {{ display: flex; align-items: center; gap: 9px; width: 124px; height: 35px; }}
.nom img {{ width: 25px; height: 25px; }}
.ici {{ color: {ROUGE}; }}
.pied {{ position: absolute; left: 0; width: 366px; bottom: 0; display: flex; justify-content: space-between; }}
.pied a {{ display: flex; align-items: center; gap: 6px; color: {BLEU}; border-bottom: 1px solid {BLEU}; line-height: 24px; }}
.pied img {{ width: 20px; height: 14px; }}
"""
    cat = "".join(f'<a class="cat{" ici" if c["glyphe"] == "minerai" else ""}"><img src="t-{c["glyphe"]}.png"><span>{e(c["nom"])}</span></a>' for c in CATEGORIES)
    noms = "".join(f'<a class="nom{" ici" if m == "IRON_ORE" else ""}"><img src="o-{m.lower()}.png">{e(x["nom"])}</a>' for m, x in MINERAIS.items())
    return page("Fer", css, f"""<img class="fond" src="fond.png">
<div class="g"><h1>Wiki</h1><img src="petit.png" style="width: 90px; height: 8px"><div class="cats">{cat}</div><h3 style="margin-top: 12px">Les minerais</h3><div class="noms">{noms}</div></div>
<div class="d"><div style="display: flex; align-items: center; gap: 14px"><img src="o-iron_ore.png" style="width: 56px; height: 56px"><div><h1 style="font-size: 42px; line-height: 46px">Fer</h1><img src="petit.png" style="width: 90px; height: 8px"></div></div>
<p style="margin-top: 6px; width: 366px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 6px">Chance par bloc, selon le niveau du générateur</h3>
<img src="graphique.png" style="position: absolute; left: -16px; top: 142px; width: 400px; height: 210px">
<p style="position: absolute; left: 0; top: 362px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a><img src="fl-gb.png">Cuivre</a><a>Tous les minerais</a><a>Redstone<img src="fl-dr.png"></a></div></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + f""".l {{ display: flex; align-items: center; gap: 12px; height: 29px; border-bottom: 1px solid #B9AF97; }}
.l img {{ width: 23px; height: 23px; }}
.l span {{ flex: 1; }}
.l b, .l .av, .prix b {{ position: relative; top: 3px; }}
.l b {{ width: 30px; text-align: right; font-size: 19px; }}
.gain {{ height: 36px; width: 366px; }}
.gain img {{ width: 28px; height: 28px; }}
.gain .fl {{ width: 20px; height: 14px; }}
.gain .av {{ flex: none; font-family: Titre; font-size: 19px; color: {DOUX}; }}
.gain b {{ font-size: 23px; color: #2E7A5A; }}
.prix {{ display: flex; justify-content: space-between; width: 366px; margin-top: 8px; }}
.acheter {{ position: absolute; left: 43px; bottom: -4px; width: 280px; height: 56px; }}
.acheter img {{ position: absolute; left: 0; top: 0; width: 280px; height: 56px; }}
.acheter b {{ position: absolute; left: 0; top: 11px; width: 280px; text-align: center; font-size: 25px; line-height: 32px; color: #FFFDF2; }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}</span><b>{t}</b></div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l gain"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else f" <i style=font-style:normal;color:{ROUGE}>nouveau !</i>"}</span>{f"<span class=av>{a}</span><img class=fl src=fl-d.png>" if a else ""}<b>{b}</b></div>' for m, a, b in gains(NIVEAU))
    return page("Améliorations", css, f"""<img class="fond" src="fond.png">
<div class="g"><h1>Générateur</h1><img src="cases.png" style="width: 376px; height: 62px; margin-top: 6px">
<h3 style="margin: 8px 0 0">Maintenant, sur 100 blocs</h3>{ici}</div>
<div class="d"><h1>Niveau {NIVEAU + 1}</h1><img src="petit.png" style="width: 150px; height: 8px; margin-bottom: 8px"><h3>Ce qui augmente, sur 100 blocs</h3>{g}
<div class="prix"><span>Prix</span><b style="color: {ROUGE}; font-size: 21px">${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix" style="margin-top: 0"><span class="doux">Ton argent</span><b class="doux">${milliers(ARGENT)}</b></div>
<a class="acheter"><img src="bouton.png"><b>Améliorer</b></a></div>
{REVENIR}{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
PLACES = ((1, 1), (4, 1), (7, 1), (1, 3), (4, 3), (7, 3))


def coffre_fond(l, h, lignes, quoi):
    """La page du carnet, la couverture autour, une feuille scotchee pour le sac."""
    im = degrade(bruit(l, h, (30, 6, 2), 5), "#4E3A26", "#8A6B48").convert("RGBA")
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb("#2A1C0E"), width=2)
    d.rectangle((2, 2, l - 3, h - 3), outline=rgb("#B8966A"))
    papier = degrade(bruit(l, h, (90, 26, 7, 2), 11), "#EADFC4", "#FBF6E6").convert("RGBA")
    m = Image.new("L", (l, h))
    ImageDraw.Draw(m).rectangle((8, 8, l - 9, h - 9), fill=255)
    papier.putalpha(m)
    im.alpha_composite(ombre(papier, 3, 0, 1, .6))
    d = ImageDraw.Draw(im)
    for y in range(18, h - 12, 12):
        for x in range(18, l - 12, 12):
            d.point((x, y), fill=rgb("#B9C0BE"))
    t = Traits(l, h, 4)
    t.ligne(main_levee([(12, (lignes * 18 + 17) * 2 + 2), (l - 13, (lignes * 18 + 17) * 2 + 3)], .7, 4, 8), 1.6)
    if quoi == "menus":
        o = [((7 + 18 * c + 9) * 2, (17 + 18 * lg + 9) * 2) for c, lg in PLACES]
        for i, (x, y) in enumerate(o):
            t.ligne(rond(x, y, 24, 23, i, 1.08), 1.5)
        r = Traits(l, h, 4)
        for a, b in ((0, 1), (1, 2), (3, 4), (4, 5)):       # de la visite guidee : une rangee, puis l'autre
            x0, x1, y = o[a][0] + 33, o[b][0] - 33, o[a][1]
            pts = courbe((x0, y), (x1, y), -6 if a % 2 else 6)
            for p, q in list(zip(pts, pts[1:]))[:-2:2]:
                r.ligne((p, q), 1.8)
            fleche(r, pts[-3:], 1.8, 8)
        im.alpha_composite(teindre(r.masque(), ROUGE))
    im.alpha_composite(teindre(t.masque(), MINE, .85))
    for x, a in ((30, 40), (l - 30, -40)):
        s = bout_de_scotch(44, 5, 18)
        coller(im, s, x - (18 if a > 0 else -18), 12, a)
    return im


def coffre_case(im, x, y, genre):
    t = Traits(36, 36, 4)
    t.ligne(main_levee([(3, 3), (33, 3), (33, 33), (3, 33), (3, 2)], .5, x * 7 + y, 8), 1.2)
    f = Image.new("RGBA", (36, 36))
    ImageDraw.Draw(f).rectangle((3, 3, 32, 32), fill=rgb("#8A7A58", 34 if genre == "sac" else 52))
    f.alpha_composite(teindre(t.masque(), MINE, .5 if genre == "sac" else .8))
    im.alpha_composite(f, (x, y))


def coffre_icone(x):
    im = Image.new("RGBA", (32, 32))
    t = Traits(32, 32, 8)
    if x:
        t.rune(x["glyphe"], 16, 16, 25, 2.6)
        im.alpha_composite(teindre(t.masque(), BLEU))
        return im
    t.ligne(main_levee([(6, 6), (26, 26)], .5, 2, 6), 4.4)
    t.ligne(main_levee([(26, 5), (6, 26)], .5, 3, 6), 4.4)
    im.alpha_composite(teindre(t.masque(), ROUGE))
    return im


def coffre_niveau(n, etat):
    im, t = Image.new("RGBA", (32, 32)), Traits(32, 32, 8)
    t.texte(str(n), 16, 9, 13, 2.4)
    im.alpha_composite(teindre(t.masque(), {"passe": BLEU, "actuel": ROUGE, "futur": "#A79D86"}[etat]))
    t = Traits(32, 32, 8)
    if etat == "passe":
        t.ligne([(19, 25), (23, 29), (30, 18)], 2.8)
        im.alpha_composite(teindre(t.masque(), "#2E7A5A"))
    if etat == "actuel":
        t.ligne(rond(15, 16, 11, 14, 2, 1.08), 2)
        im.alpha_composite(teindre(t.masque(), ROUGE))
    return im


def coffre_bouton(im, x, y, l, h, t, principal):
    f = feuille(l - 4, h - 4, 7, *(("#3B7F62", "#4F9A79") if principal else ("#F0CE4E", "#FBE77E")))
    coller(im, f, x + l / 2, y + h / 2, 0, (2, 0, 2, .5))
    ImageDraw.Draw(im).text((x + l / 2, y + h / 2 + 1), t, font=police_mc(16), fill=rgb("#FFFDF2" if principal else MINE), anchor="mm")


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 4), "icone": coffre_icone,
                   "niveau": coffre_niveau, "titre": MINE, "texte": BLEU, "inventaire": DOUX, "bulle": "#FFE07A"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#1A1712", .5)
