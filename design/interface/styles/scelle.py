"""Style A3, Grimoire scelle : le menu est la couverture fermee, cuir vert et laiton. Le wiki et les ameliorations sont les pages du dedans."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from charte import police as police_mc
from commun import H, W, Calque, Traits, bruit, degrade, e, lumiere, ombre, page, polygone, rgb, teindre
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux
from livre import RUNES, chiffres, classe_entree, coin, coins, contour, decoupe, faces, livre, metal, pol, ruban

CUIR, OR, CREME, JADE, VIF, ENCRE, DOUX, VERT = ("#0C2A24", "#1F5A4B"), "#E7BE62", "#F3E9CC", "#1C8A66", "#7FF5CB", "#1D1A14", "#6A5D45", "#17604A"
CLAIR, SOMBRE = "#FFF1B8", "#4A2E08"


# ------------------------------------------------------------------ matieres
def cuir(l, h, graine=5, bas=CUIR[0], haut=CUIR[1]):
    """Cuir graine : des bosses fines, eclairees en biais."""
    im = degrade(bruit(l, h, (260, 70, 18), graine), bas, haut).convert("RGBA")
    g = bruit(l, h, (9, 5, 3), graine + 2)
    r = ImageChops.subtract(g, ImageChops.offset(g, 2, 2), 1, 128)
    im.alpha_composite(teindre(r.point(lambda v: max(0, v - 128) * 2), "#CDEBD8", .35))
    im.alpha_composite(teindre(r.point(lambda v: max(0, 128 - v) * 2), "#000000", .6))
    return im


def fer_a_dorer(im, m, force=1.0):
    """Or frappe dans le cuir : le creux d'abord, la feuille d'or ensuite, un peu usee."""
    im.alpha_composite(teindre(ImageChops.offset(m, -2, -2), "#000000", .55))
    im.alpha_composite(teindre(ImageChops.offset(m, 2, 2), "#9FD3BD", .22))
    use = bruit(*im.size, (40, 9, 3), 19).point(lambda v: 255 if v > 92 else 120 + v)
    o = metal(*im.size, 7, "#B88A34", "#FFE7A0")
    o.putalpha(ImageChops.multiply(m, use).point(lambda v: int(v * force)))
    im.alpha_composite(o)


def cabochon(r, sombre="#06382A", clair="#58E0B0", rune=None, eteint=False):
    """Pierre polie, bombee, avec son reflet. r en pixels d'image."""
    c = int(r * 2 + 8)
    g = Image.radial_gradient("L").resize((c * 2, c * 2), Image.BICUBIC)
    g = g.crop((round(c * .62), round(c * .5), round(c * .62) + c, round(c * .5) + c)).point(lambda v: max(0, 255 - int(v * 1.35)))
    if eteint:
        sombre, clair = "#0A1412", "#2C443D"
    im = degrade(Image.blend(g, bruit(c, c, (max(4, c // 4), max(2, c // 12)), 6), .18), sombre, clair).convert("RGBA")
    m = Traits(c, c, 4)
    m.disque(c / 2, c / 2, r)
    if rune:
        t = Traits(c, c, 4)
        t.rune(rune, c / 2, c / 2, r * 1.02, r * .1)
        im.alpha_composite(lumiere(t.masque(), "#F2FFF9", "#5FE3B0", ((r * .05, 1.2), (r * .2, .9))))
    t = Traits(c, c, 4)
    t.d.ellipse((4 * (c / 2 - r * .62), 4 * (c / 2 - r * .82), 4 * (c / 2 + r * .2), 4 * (c / 2 - r * .34)), fill=255)
    im.alpha_composite(teindre(t.masque().filter(ImageFilter.GaussianBlur(r * .07)), "#FFFFFF", .16 if eteint else .42))
    t = Traits(c, c, 4)
    t.cercle(c / 2, c / 2, r - r * .05, r * .1)
    im.alpha_composite(teindre(t.masque(), "#020B08", .55))
    im.putalpha(m.masque())
    return im


def anneau(c, r1, r0):
    t = Traits(c, c, 4)
    t.cercle(c / 2, c / 2, (r1 + r0) / 2, r1 - r0)
    return t.masque()


def email(nom, cote, allume):
    """Medaillon de laiton, email sombre, rune. Allume : la rune brille."""
    c = cote * 2
    im = Image.new("RGBA", (c, c))
    d = Traits(c, c, 4)
    d.disque(c / 2, c / 2, c * .43)
    if allume:
        im.alpha_composite(teindre(d.masque().filter(ImageFilter.GaussianBlur(c * .05)), "#3BE0A4", .9))
    im.alpha_composite(teindre(d.masque(), "#0F6B4F" if allume else "#0A1F1B"))
    t = Traits(c, c, 4)
    t.rune(nom, c / 2, c / 2, c * .42, c * .045)
    im.alpha_composite(lumiere(t.masque(), "#FFFFFF", "#7FF5CB", ((c * .02, 1.2), (c * .07, 1))) if allume else decoupe(metal(c, c, 4, "#C9983C", "#FFE7A0"), t.masque(), CLAIR, SOMBRE, 1))
    im.alpha_composite(decoupe(metal(c, c, 8), anneau(c, c * .47, c * .38), CLAIR, SOMBRE, 2))
    return im


# ------------------------------------------------------------------ couverture
X0, Y0, X1, Y1, DOS = 60, 82, 1984, 1076, 206                # couverture, et fin du dos
CX, CY = 1099, 640


def rentrant(x0, y0, x1, y1, n):
    return [(x0 + n, y0), (x1 - n, y0), (x1 - n, y0 + n), (x1, y0 + n), (x1, y1 - n), (x1 - n, y1 - n), (x1 - n, y1), (x0 + n, y1), (x0 + n, y1 - n), (x0, y1 - n), (x0, y0 + n), (x0 + n, y0 + n), (x0 + n, y0)]


def couverture():
    im = Image.new("RGBA", (W, H))
    m = Image.new("L", (W, H))
    ImageDraw.Draw(m).rounded_rectangle((X0, Y0, X1, Y1), 22, fill=255)
    c = cuir(W, H)
    v = ImageChops.invert(m.filter(ImageFilter.GaussianBlur(60)))
    c.alpha_composite(teindre(v, "#000000", .9))
    g = Image.new("L", (W, 1))                              # dos arrondi, puis la charniere
    for x in range(W):
        u = (x - X0) / (DOS - X0)
        g.putpixel((x, 0), int(190 * abs(u - .42) ** 1.4 * 1.8) if 0 <= u < 1 else int(max(0, 210 - abs(x - DOS - 12) * 11)) if x >= DOS else 0)
    c.alpha_composite(teindre(g.resize((W, H)), "#000000", .8))
    c.putalpha(m)
    f = Image.new("L", (W, H))
    ImageDraw.Draw(f).rounded_rectangle((X0 + 10, Y0 + 10, X1 + 12, Y1 + 12), 22, fill=255)
    papier = teindre(f, "#C9B78C")                          # tranche des pages, qui depasse dessous
    im.alpha_composite(ombre(papier, 26, 0, 14, .8))
    im.alpha_composite(c)
    im.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 4, 4)), "#8FCBB2", .5))
    for y in (214, 396, 578, 760, 942):                     # nerfs du dos
        n = Image.new("L", (W, H))
        ImageDraw.Draw(n).rounded_rectangle((X0 + 2, y - 17, DOS - 8, y + 17), 12, fill=255)
        im.alpha_composite(teindre(ImageChops.offset(n, 0, 10).filter(ImageFilter.GaussianBlur(7)), "#000000", .6))
        k = cuir(W, H, 9, "#15463A", "#2E7A66")
        im.alpha_composite(decoupe(k, n, "#B9E8D2", "#020A08", 4))
    o = Traits(W, H, 2)
    for y in (214, 396, 578, 760, 942):
        for d in (-28, 28):
            o.ligne(((X0 + 12, y + d), (DOS - 14, y + d)), 2.4)
    for i, y in enumerate((140, 305, 487, 669, 851, 1016)):
        o.rune(RUNES[(i * 4 + 1) % 21], (X0 + DOS) / 2 - 2, y, 50, 4)
    x0, y0, x1, y1 = DOS + 48, Y0 + 40, X1 - 40, Y1 - 40
    o.ligne(rentrant(x0, y0, x1, y1, 0), 4)
    o.ligne(rentrant(x0 + 10, y0 + 10, x1 - 10, y1 - 10, 0), 1.6)
    o.ligne(rentrant(x0 + 44, y0 + 44, x1 - 44, y1 - 44, 0), 3)
    for a, b, fixe, horizontal in ((x0 + 190, x1 - 180, y0 + 27, 1), (x0 + 190, x1 - 180, y1 - 27, 1), (y0 + 190, y1 - 180, x0 + 27, 0), (y0 + 190, y1 - 180, x1 - 27, 0)):
        n = round((b - a) / 44)                             # roulette : losange, point, losange
        for i in range(n + 1):
            p = a + (b - a) * i / n
            x, y = (p, fixe) if horizontal else (fixe, p)
            if i % 2:
                o.disque(x, y, 3.4)
            else:
                o.ligne(((x - 9, y), (x, y - 9), (x + 9, y), (x, y + 9), (x - 9, y)), 2.4)
                o.disque(x, y, 2)
    for i in range(12):                                     # rayons frappes autour du medaillon
        a = i * math.pi / 6
        if i % 6:
            o.ligne((pol(CX, CY, 202, a), pol(CX, CY, 216, a)), 3)
        o.disque(*pol(CX, CY, 209, a + math.pi / 12), 3.2)
    fer_a_dorer(im, o.masque())
    k = coin(176)
    coins(im, k, DOS + 22, Y0 - 8, X1 + 8, Y1 + 8)
    for y in (330, 770):                                    # fermoirs, du cote de la tranche
        p = polygone(W, H, [(1886, y), (1960, y - 26), (2006, y - 26), (2012, y - 14), (2012, y + 74), (2006, y + 86), (1960, y + 86), (1886, y + 60)], 2)
        im.alpha_composite(teindre(ImageChops.offset(p, 3, 8).filter(ImageFilter.GaussianBlur(7)), "#000000", .65))
        im.alpha_composite(decoupe(metal(W, H, 5), p, CLAIR, SOMBRE, 4))
        t = Traits(W, H, 2)
        t.rune("glyphara", 1956, y + 30, 38, 3.4)
        t.cercle(1956, y + 30, 32, 2)
        im.alpha_composite(teindre(t.masque(), SOMBRE, .85))
    s = Traits(W, H, 2)                                     # medaillon central
    s.disque(CX, CY + 8, 196)
    im.alpha_composite(teindre(s.masque().filter(ImageFilter.GaussianBlur(14)), "#000000", .8))
    n = 400
    a = decoupe(metal(n, n, 8, "#8A5A14", "#F3D07A"), anneau(n, 192, 128), CLAIR, SOMBRE, 4)
    t = Traits(n, n, 4)
    for i in range(21):
        an = i * 2 * math.pi / 21
        t.rune(RUNES[i], *pol(n / 2, n / 2, 160, an), 34, 3.4, 255, math.degrees(an) + 90)
    t.cercle(n / 2, n / 2, 184, 2)
    t.cercle(n / 2, n / 2, 137, 2)
    a.alpha_composite(teindre(ImageChops.offset(t.masque(), 1, 1), CLAIR, .7))
    a.alpha_composite(teindre(t.masque(), "#3A2205", .95))
    g = cabochon(130, rune="glyphara")
    im.alpha_composite(g, (CX - g.width // 2, CY - g.height // 2))
    im.alpha_composite(a, (CX - n // 2, CY - n // 2))
    return im


PL, PH = 290, 99                                            # une plaque du menu, en pixels de page


def plaque(nom, allume):
    """Panneau creuse dans le cuir, filet d'or, medaillon d'email."""
    l, h = PL * 2, PH * 2
    m = polygone(l, h, rentrant(6, 6, l - 6, h - 6, 18)[:-1], 4)
    f = cuir(l, h, 12, *(("#17604A", "#2C9A78") if allume else ("#081D19", "#153F35")))
    creux = ImageChops.subtract(m, ImageChops.offset(m.filter(ImageFilter.GaussianBlur(8)), 8, 10))
    f.alpha_composite(teindre(creux, "#000000", .35 if allume else .9))
    f.putalpha(m)
    im = Image.new("RGBA", (l, h))
    if allume:
        im.alpha_composite(teindre(m.filter(ImageFilter.GaussianBlur(5)), "#5FE3B0", .9))
    im.alpha_composite(f)
    t = Traits(l, h, 4)
    t.ligne(rentrant(7, 7, l - 7, h - 7, 18), 4)
    t.ligne(rentrant(16, 16, l - 16, h - 16, 18), 1.6)
    for x in (16, l - 16):
        for y in (16, h - 16):
            t.disque(x, y, 4)
    fer_a_dorer(im, t.masque())
    k = email(nom, 72, allume)
    im.alpha_composite(teindre(ImageChops.offset(k.getchannel("A"), 0, 0).filter(ImageFilter.GaussianBlur(6)), "#000000", .6), (30, (h - 144) // 2 + 6))
    im.alpha_composite(k, (30, (h - 144) // 2))
    return im


# ------------------------------------------------------------------ dedans
def marbre(l, h, graine=3):
    """Papier marbre au peigne, comme les gardes des vieux livres."""
    n1, n2 = (bruit(l, h, (220, 68), graine + i).load() for i in (0, 1))
    couleurs = [rgb(c)[:3] for c in ("#0F3A30", "#1F6B57", "#E9DEBC", "#0C2434", "#C99A3A", "#14493C", "#2D8A6E", "#0C2434", "#E9DEBC", "#17604A")]
    im = Image.new("RGB", (l, h))
    px = im.load()
    for y in range(h):
        for x in range(l):
            q = ((x + (n1[x, y] - 128) * .32) / 26) % 2
            v = (y + (n2[x, y] - 128) * .84 + 30 * (abs(q - 1) + .004) ** .7) / 9.2
            i, f = int(v // 1), v % 1
            a, b, f = couleurs[i % 10], couleurs[(i + 1) % 10], max(0, (f - .8) * 5)
            px[x, y] = tuple(round(u + (w - u) * f) for u, w in zip(a, b))
    return im


ETIQ = (172, 148, 972, 1004)                                # etiquette collee sur la garde


def dedans():
    im = livre(("#0A211C", "#1C4F42"), "#7FBFA6", ("#E2D3AE", "#F8F0DA"), "#8A6A3A", "#B99A62", "#2A2415", "#FFFDF2", ("#B9A67A", "#EADCB4"), coin(150), 17, .9)
    g = polygone(W, H, contour(-1), 3)
    m = marbre(914, 968)
    f = Image.new("RGBA", (W, H))
    f.paste(m, (110, 88))
    o = Image.new("L", (W, 1))
    for x in range(W):
        o.putpixel((x, 0), int(min(230, 215 * math.exp(-max(0, 1024 - x) / 40))))
    f.alpha_composite(teindre(o.resize((W, H)), "#04100D"))
    f.alpha_composite(teindre(ImageChops.invert(g.filter(ImageFilter.GaussianBlur(36))), "#04100D", .8))
    f.putalpha(ImageChops.multiply(f.getchannel("A"), g))
    im.alpha_composite(f)
    x0, y0, x1, y1 = ETIQ
    r, pts = random.Random(4), []
    for a, b in (((x0, y0), (x1, y0)), ((x1, y0), (x1, y1)), ((x1, y1), (x0, y1)), ((x0, y1), (x0, y0))):
        pts += [(a[0] + (b[0] - a[0]) * i / 24 + r.uniform(-1.6, 1.6), a[1] + (b[1] - a[1]) * i / 24 + r.uniform(-1.6, 1.6)) for i in range(24)]
    e_ = degrade(bruit(W, H, (300, 80, 20, 4), 22), "#EADBB4", "#FBF4DF").convert("RGBA")
    e_.putalpha(polygone(W, H, pts, 2))
    im.alpha_composite(ombre(e_, 12, 3, 7, .7))
    t = Traits(W, H, 2)
    for k, w in ((16, 4), (25, 1.4)):
        t.ligne(rentrant(x0 + k, y0 + k, x1 - k, y1 - k, 16), w)
    im.alpha_composite(teindre(t.masque(), VERT, .9))
    ruban(im, 1250, 1046, 1122, "#17604A", "#4DB894", "#08261D")
    return im


def bandeau(l):
    """Vignette d'imprimeur : losanges et points, en ligne."""
    t, n = Traits(l * 2, 28, 3), l * 2 // 68 * 2
    for i in range(n + 1):
        x = 14 + (l * 2 - 28) * i / n
        if i % 2:
            t.disque(x, 14, 3)
        else:
            t.ligne(((x - 12, 14), (x, 3), (x + 12, 14), (x, 25), (x - 12, 14)), 2.4)
            t.disque(x, 14, 3.4)
    return teindre(t.masque(), VERT)


def taille(h_):
    """Barre du wiki gravee sur bois : des tailles serrees a droite, larges a gauche."""
    l = 78
    t = Traits(l, h_, 3)
    t.ligne(((3, h_), (3, 3), (l - 3, 3), (l - 3, h_)), 4)
    for k in range(12, h_ + 40, 9):
        t.ligne(((6, k), (l * .55, k - 14)), 2.2)
        t.ligne(((l * .55, k - 14), (l - 6, k - 28)), 4.4)
    m = t.masque()
    ImageDraw.Draw(m).rectangle((0, 0, l, 0), fill=0)
    im = teindre(Image.new("L", (l, h_), 255), "#CFE3D0", .8)
    im.alpha_composite(teindre(m, VERT))
    return im


def barrette():
    """Huit pierres serties dans une barre de laiton : les niveaux."""
    l, h = 704, 104
    m = Image.new("L", (l, h))
    ImageDraw.Draw(m).rounded_rectangle((4, 22, l - 5, h - 23), 26, fill=255)
    for i in range(8):
        ImageDraw.Draw(m).ellipse((44 + i * 88 - 42, h / 2 - 42, 44 + i * 88 + 42, h / 2 + 42), fill=255)
    im = ombre(decoupe(metal(l, h, 5), m, CLAIR, SOMBRE, 3), 4, 1, 3, .5)
    for i in range(1, 9):
        x = 44 + (i - 1) * 88
        k = cabochon(31, *(("#8A4A06", "#FFD56A") if i == NIVEAU else ("#06382A", "#58E0B0")), eteint=i > NIVEAU)
        if i == NIVEAU:
            t = Traits(l, h, 2)
            t.disque(x, h / 2, 38)
            im.alpha_composite(teindre(t.masque().filter(ImageFilter.GaussianBlur(8)), "#FFCB4A", .9))
        im.alpha_composite(k, (x - k.width // 2, h // 2 - k.height // 2))
    return im


def images():
    r = {"couverture": couverture(), "dedans": dedans(), "bandeau": bandeau(370), "barrette": barrette()}
    for x in ENTREES:
        for a in (0, 1):
            r[f"p{a}-{x['glyphe']}"] = plaque(x["glyphe"], a)
    for c in CATEGORIES:
        r[f"e-{c['glyphe']}"] = email(c["glyphe"], 42, c["glyphe"] == "minerai")
    for n in range(1, 9):
        v = NIVEAUX[n - 1][1].get("IRON_ORE", 0)
        if v:
            r[f"taille-{n}"] = taille(round(112 * v / 22) * 2)
    return r


# ------------------------------------------------------------------ pages
CSS = faces(Frappe="Almendra-Bold", Plomb="IMFeENrm28P", Couche="IMFeENit28P") + f"""body {{ font-family: Plomb, serif; font-size: 19px; line-height: 23px; color: {ENCRE}; }}
h1 {{ font-family: Frappe; font-size: 34px; line-height: 38px; font-weight: 400; }}
h3 {{ font-size: 19px; line-height: 23px; font-weight: 400; color: {VERT}; }}
.g {{ position: absolute; left: 110px; top: 92px; width: 352px; height: 396px; }}
.d {{ position: absolute; left: 544px; top: 72px; width: 370px; height: 432px; }}
.n {{ font-family: "Source Serif 4", serif; font-weight: 600; font-size: 16px; }}
i, .doux {{ font-family: Couche; font-style: normal; color: {DOUX}; }}
.centre {{ text-align: center; }}
.onglet {{ position: absolute; top: 6px; height: 31px; display: flex; align-items: center; gap: 9px; padding: 0 12px; color: #2A1905;
  background: linear-gradient(#FBE2A0, #B98532); border: 1px solid #4A2E08; border-bottom: none; border-radius: 7px 7px 0 0; box-shadow: inset 0 1px 0 #FFF6D6; }}
.quitter {{ right: 106px; }}
.revenir {{ left: 106px; }}
.touche {{ font-family: "Source Serif 4", serif; font-weight: 600; text-shadow: none; font-size: 14px; line-height: 19px; padding: 0 6px; color: {CREME}; background: #17604A; border-radius: 3px; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 4px; text-align: center; color: {CREME}; text-shadow: 0 1px 2px #000, 0 0 6px #000; }}
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir"><span class="n">←</span>Menus</a>\n'


def menu():
    css = CSS + f""".ch {{ position: absolute; width: {PL}px; height: {PH}px; display: flex; align-items: center; padding: 0 12px 0 98px; }}
.ch img {{ position: absolute; left: 0; top: 0; width: {PL}px; height: {PH}px; }}
.ch .b {{ opacity: 0; }}
.vu .b, .ch:hover .b {{ opacity: 1; }}
.ch div {{ position: relative; }}
.ch b {{ display: block; font-family: Frappe; font-weight: 400; font-size: 22px; line-height: 25px; color: {OR}; text-shadow: 0 -1px 0 #020A08; white-space: nowrap; }}
.ch .t {{ display: block; line-height: 20px; color: #C9D8C6; }}
.vu b, .ch:hover b {{ color: #FFF6D6; }}
.vu .t, .ch:hover .t {{ color: #FFFFFF; }}
"""
    ch = ""
    for i, x in enumerate(ENTREES):
        gx, gy = (155, 157 + i * 109) if i < 3 else (654, 157 + (i - 3) * 109)
        ch += (f'<a class="ch{classe_entree(i)}" style="left: {gx}px; top: {gy}px"><img src="p0-{x["glyphe"]}.png"><img class="b" src="p1-{x["glyphe"]}.png">'
               f'<div><b>{e(x["titre"])}</b><span class="t">{chiffres(e(x["texte"]))}</span></div></a>\n')
    return page(TITRE, css, f"""<img class="fond" src="couverture.png">
<h1 class="centre" style="position: absolute; left: {CX // 2 - 250}px; width: 500px; top: 91px; font-size: 56px; line-height: 58px; color: {OR}; text-shadow: 0 -2px 0 #020A08, 0 1px 0 #3F8570">{TITRE}</h1>
<p class="centre" style="position: absolute; left: {CX // 2 - 130}px; width: 260px; top: 454px; font-size: 21px; color: {CREME}">{e(SOUS_TITRE)}</p>
{ch}{SORTIE}""")


def wiki():
    css = CSS + f""".cats {{ display: flex; flex-wrap: wrap; gap: 6px 6px; margin-top: 6px; }}
.cat {{ display: flex; align-items: center; gap: 10px; width: 173px; height: 44px; font-size: 20px; }}
.cat img {{ width: 42px; height: 42px; }}
.noms {{ display: flex; flex-wrap: wrap; margin-top: 4px; }}
.nom {{ display: flex; align-items: center; gap: 8px; width: 117px; height: 36px; }}
.nom img {{ width: 25px; height: 25px; }}
.ici {{ color: {VERT}; text-decoration: underline; }}
.barres {{ display: flex; align-items: flex-end; gap: 8px; height: 138px; margin-top: 4px; border-bottom: 2px solid {ENCRE}; }}
.col {{ width: 39px; text-align: center; }}
.pieds {{ display: flex; gap: 8px; margin-top: 3px; }}
.pieds span {{ width: 39px; text-align: center; }}
.pied {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; justify-content: space-between; }}
.pied a {{ color: {VERT}; border-bottom: 1px solid {VERT}; line-height: 22px; }}
"""
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    barres = "".join(f'<div class="col n">{x}&nbsp;%<img src="taille-{n}.png" style="width: 39px; height: {round(112 * x / max(v))}px"></div>' if x else '<div class="col n" style="opacity: .6">0&nbsp;%</div>' for n, x in enumerate(v, 1))
    cat = "".join(f'<a class="cat{" ici" if c["glyphe"] == "minerai" else ""}"><img src="e-{c["glyphe"]}.png"><span>{e(c["nom"])}</span></a>' for c in CATEGORIES)
    noms = "".join(f'<a class="nom{" ici" if m == "IRON_ORE" else ""}"><img src="o-{m.lower()}.png">{e(x["nom"])}</a>' for m, x in MINERAIS.items())
    return page("Fer", css, f"""<img class="fond" src="dedans.png">
<div class="g"><h1 class="centre">Wiki</h1><div class="cats">{cat}</div><h3 style="margin-top: 16px">Les minerais</h3><div class="noms">{noms}</div></div>
<div class="d"><div style="display: flex; align-items: center; gap: 16px"><img src="o-iron_ore.png" style="width: 60px; height: 60px"><h1 style="font-size: 50px; line-height: 50px">Fer</h1></div>
<img src="bandeau.png" style="width: 370px; height: 14px; margin: 8px 0"><p>{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 8px">Chance par bloc, selon le niveau du générateur</h3>
<div class="barres">{barres}</div><div class="pieds n" style="color: {DOUX}">{"".join(f"<span>{n}</span>" for n in range(1, 9))}</div>
<p style="margin-top: 8px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a><span class="n">←</span> Cuivre</a><a>Tous les minerais</a><a>Redstone <span class="n">→</span></a></div></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + f""".niv {{ display: flex; }}
.niv span {{ width: 44px; text-align: center; }}
.l {{ display: flex; align-items: center; gap: 12px; height: 29px; border-bottom: 1px solid rgba(23, 96, 74, .35); }}
.l img {{ width: 23px; height: 23px; }}
.l span {{ flex: 1; }}
.l b {{ width: 28px; text-align: right; }}
.gain {{ height: 36px; }}
.gain img {{ width: 28px; height: 28px; }}
.gain b {{ color: {VERT}; font-size: 20px; }}
.prix {{ display: flex; justify-content: space-between; margin-top: 10px; }}
.acheter {{ position: absolute; left: 45px; bottom: 0; display: flex; align-items: center; justify-content: center; width: 280px; height: 50px; font-family: Frappe; font-size: 25px; color: #2A1905;
  background: linear-gradient(#FFEBB0, #C6923A 60%, #A87526); border: 2px solid #4A2E08; border-radius: 5px; box-shadow: inset 0 1px 0 #FFF9E2, 0 3px 6px rgba(30, 20, 5, .45); }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}</span><b class="n">{t}</b></div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l gain"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else " <i>(nouveau)</i>"}</span>{f"<u class=n style=text-decoration:none>{a} →</u>" if a else ""}<b class="n">{b}</b></div>' for m, a, b in gains(NIVEAU))
    niv = "".join(f'<span style="color: {"#8A4A06" if n == NIVEAU else ENCRE if n < NIVEAU else "#A0926F"}">{n}</span>' for n in range(1, 9))
    return page("Améliorations", css, f"""<img class="fond" src="dedans.png">
<div class="g"><h1 class="centre">Générateur</h1><img src="barrette.png" style="width: 352px; height: 52px; margin-top: 8px"><div class="niv n">{niv}</div>
<h3 style="margin: 12px 0 2px">Maintenant, sur <span class="n">100</span> blocs</h3>{ici}</div>
<div class="d"><h1 class="centre">Niveau {NIVEAU + 1}</h1><img src="bandeau.png" style="width: 370px; height: 14px; margin: 8px 0"><h3>Ce qui augmente, sur <span class="n">100</span> blocs</h3>{g}
<div class="prix"><span>Prix</span><b class="n" style="color: #8A4A06; font-size: 18px">${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix" style="margin-top: 1px"><span class="doux">Ton argent</span><span class="n" style="color: {DOUX}">${milliers(ARGENT)}</span></div>
<a class="acheter">Améliorer</a></div>
{REVENIR}{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
PLACES = ((2, 0), (2, 2), (2, 4), (6, 0), (6, 2), (6, 4))


def coffre_fond(l, h, lignes, quoi):
    im = cuir(l, h, 5)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb("#020A08"), width=2)
    d.rectangle((2, 2, l - 3, h - 3), outline=rgb("#5FA58A"))
    y, t = (lignes * 18 + 17) * 2 + 3, Traits(l, h, 4)
    t.ligne([(6, 6), (l - 6, 6), (l - 6, h - 6), (6, h - 6), (6, 6)], 1.6)
    t.ligne(((8, y), (l - 8, y)), 1.4)
    if quoi == "menus":
        cx, cy = l / 2, (17 + 45) * 2
        for i in range(12):
            t.disque(*pol(cx, cy, 52, i * math.pi / 6), 1.5)
        for c, lg in PLACES:
            px, py = (7 + 18 * c + 9) * 2, (17 + 18 * lg + 9) * 2
            t.cercle(px, py, 21, 1)
            s = 1 if px < cx else -1
            t.ligne(((px + s * 24, py), (cx - s * (56 if lg == 2 else 40), cy if lg == 2 else py)), 1)
    fer_a_dorer(im, t.masque())
    if quoi == "menus":
        n = 92
        g = cabochon(30, rune="glyphara")
        im.alpha_composite(g, (round(cx - g.width / 2), round(cy - g.height / 2)))
        im.alpha_composite(decoupe(metal(n, n, 8), anneau(n, 43, 30), CLAIR, SOMBRE, 2), (round(cx - n / 2), round(cy - n / 2)))
        r = Traits(l, h, 4)
        for i in range(12):
            r.rune(RUNES[(i * 5) % 21], *pol(cx, cy, 36.5, i * math.pi / 6), 8, 1.2, 255, i * 30 + 90)
        im.alpha_composite(teindre(r.masque(), "#3A2205"))
    for x, y in ((0, 0), (l - 1, 0), (0, h - 1), (l - 1, h - 1)):
        sx, sy = (1 if not x else -1), (1 if not y else -1)
        d.polygon(((x, y), (x + sx * 23, y), (x, y + sy * 23)), fill=rgb("#4A2E08"))
        d.polygon(((x + sx, y + sy), (x + sx * 20, y + sy), (x + sx, y + sy * 20)), fill=rgb("#E7BE62"))
        d.polygon(((x + sx * 4, y + sy * 4), (x + sx * 12, y + sy * 4), (x + sx * 4, y + sy * 12)), fill=rgb("#A87526"))
    return im


def coffre_case(im, x, y, genre):
    with Calque(im) as d:
        d.rectangle((x + 1, y + 1, x + 34, y + 34), fill=rgb("#020A08", 135), outline=rgb("#D2A44C", 80 if genre == "sac" else 165))
        d.line((x + 2, y + 33, x + 2, y + 2, x + 33, y + 2), fill=rgb("#000000", 120))


def coffre_icone(x):
    if x:
        return email(x["glyphe"], 16, False)
    im = email("valide", 16, False)
    d = ImageDraw.Draw(im)
    d.ellipse((6, 6, 25, 25), fill=rgb("#7E1C12"))
    d.line((11, 11, 20, 20), fill=rgb("#FFE9D8"), width=3)
    d.line((20, 11, 11, 20), fill=rgb("#FFE9D8"), width=3)
    return im


def coffre_niveau(n, etat):
    im = Image.new("RGBA", (32, 32))
    g = cabochon(13, *(("#8A4A06", "#FFD56A") if etat == "actuel" else ("#06382A", "#3FB98F")), eteint=etat == "futur")
    im.alpha_composite(g, (16 - g.width // 2, 16 - g.height // 2))
    im.alpha_composite(decoupe(metal(32, 32, 8), anneau(32, 15, 12), CLAIR, SOMBRE, 1))
    t = Traits(32, 32, 8)
    t.texte(str(n), 16, 10.5, 11, 2)
    im.alpha_composite(teindre(t.masque(), {"passe": "#F2FFF9", "actuel": "#2A1404", "futur": "#8FA89E"}[etat]))
    return im


def coffre_bouton(im, x, y, l, h, t, principal):
    m = Image.new("L", im.size)
    ImageDraw.Draw(m).rounded_rectangle((x + 1, y + 2, x + l - 2, y + h - 3), 6, fill=255)
    im.alpha_composite(decoupe(metal(*im.size, 4, "#B98532", "#FFE7A0") if principal else cuir(*im.size, 8, "#0F3A30", "#17604A"), m, "#FFFBE0" if principal else "#8FCBB2", SOMBRE if principal else "#020A08", 2))
    ImageDraw.Draw(im).text((x + l / 2, y + h / 2 + 1), t, font=police_mc(16), fill=rgb("#2A1905" if principal else OR), anchor="mm")


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 4), "icone": coffre_icone,
                   "niveau": coffre_niveau, "titre": OR, "texte": OR, "inventaire": "#A9C9B8", "bulle": "#FFE08A"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#060D0B", .6)
