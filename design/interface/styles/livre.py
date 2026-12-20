"""Ce que les quatre grimoires ont en commun : le livre ouvert, le metal, les feuillages, les miniatures et le golem des marges.

Polices libres (licence SIL OFL, textes dans polices/) : MC GUI les lit par @font-face, les joueurs n'ont rien a installer.
"""
import math
import random
import re

from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter, ImageFont, ImageOps

from commun import DESIGN, H, ICI, W, Traits, assombrir, bruit, degrade, ombre, polygone, rgb, teindre
from charte import GLYPHES

POLICES = ICI / "polices"
RUNES = list(GLYPHES)
ROMAIN = ("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")
INITIALES = {"ile": "Î", "ameliorations": "A", "tutoriel": "P", "wiki": "W", "regles": "R", "affichage-coffre": "M", "affichage-page": "M"}    # six lettres differentes
ENCRE = "#2A1A10"


def fonte(nom, taille):
    return ImageFont.truetype(str(POLICES / f"{nom}.ttf"), taille)


def faces(**noms):
    return "".join(f'@font-face {{ font-family: "{n}"; src: url("{f}.ttf"); }}\n' for n, f in noms.items())


def pol(x, y, r, a):
    return x + r * math.cos(a), y + r * math.sin(a)


# ------------------------------------------------------------------ matieres
def metal(l, h, graine=3, bas="#8A5A14", haut="#F0CC6A"):
    return degrade(bruit(l, h, (60, 8), graine), bas, haut).convert("RGBA")


def relief(im, m, clair, sombre, dx=3, fc=.8, fs=.8):
    """Arete claire en haut a gauche, sombre en bas a droite."""
    im.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, dx, dx)), clair, fc))
    im.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, -dx, -dx)), sombre, fs))


def decoupe(matiere, m, clair="#FFF1B8", sombre="#4A2E08", dx=3):
    """Une plaque de matiere dans un masque, avec ses aretes."""
    p = matiere.copy()
    p.putalpha(m)
    relief(p, m, clair, sombre, dx)
    p.putalpha(m)
    return p


def coin(cote, bas="#8A5A14", haut="#F0CC6A", clair="#FFF1B8", sombre="#4A2E08"):
    """Coin de couverture, angle en haut a gauche : deux pointes, un creux, un clou."""
    u = cote / 160
    arc = [pol(176 * u, 176 * u, 150 * u, math.radians(a)) for a in range(262, 187, -5)]
    m = polygone(cote, cote, [(0, 0), (158 * u, 0), (158 * u, 14 * u), *arc, (14 * u, 158 * u), (0, 158 * u)], 4)
    im = decoupe(metal(cote, cote, 5, bas, haut), m, clair, sombre, max(1, round(3 * u)))
    t = Traits(cote, cote, 4)
    t.ligne([(10 * u, 146 * u), (10 * u, 10 * u), (146 * u, 10 * u)], 2 * u)
    t.ligne([pol(176 * u, 176 * u, 163 * u, math.radians(a)) for a in range(256, 193, -4)], 2 * u)
    im.alpha_composite(teindre(ImageChops.multiply(t.masque(), m), sombre, .75))
    for x, r in ((34, 13), (120, 5), (None, 5)):
        x, y = (x, 34 if x == 34 else 24) if x else (24, 120)
        for dr, c in ((2.5, sombre), (0, haut), (-.45 * r, clair)):
            d = Traits(cote, cote, 4)
            o = 0 if dr >= 0 else -.28 * r
            d.disque((x + o) * u, (y + o) * u, (r + dr) * u)
            im.alpha_composite(teindre(d.masque(), c, 1 if dr >= 0 else .85))
    return im


def coins(im, c, x0, y0, x1, y1):
    n = c.width
    for x, y, k in ((x0, y0, c), (x1 - n, y0, ImageOps.mirror(c)), (x0, y1 - n, ImageOps.flip(c)), (x1 - n, y1 - n, ImageOps.flip(ImageOps.mirror(c)))):
        im.alpha_composite(k, (x, y))


# ------------------------------------------------------------------ le livre ouvert
def contour(cote, gonfle=0):
    """Bord d'une page. cote -1 : gauche, 1 : droite. Le papier plonge vers la reliure."""
    ext, pts = 912 + gonfle, []
    for bas in (0, 1):
        ligne = []
        for i in range(61):
            d = ext * i / 60                                # distance a la reliure
            y = 24 * math.exp(-d / 60) - 12 * math.sin(math.pi * min(1, d / ext))
            ligne.append((1024 + cote * d, (1046 + y + gonfle) if bas else (102 + y)))
        pts += ligne if not bas else ligne[::-1]
    return pts


def pages():
    return ImageChops.lighter(polygone(W, H, contour(-1), 3), polygone(W, H, contour(1), 3))


def livre(cuir=("#2A140C", "#5C3220"), arete="#A8694A", papier=("#D6BE8A", "#F4E9CB"), brunir="#7A4A1E", taches="#A67A42", pli="#3B2312", jour="#FFFBEC",
          tranche=("#B79A66", "#E2CFA0"), ferrure=None, graine=11, usure=1.5):
    im, c = Image.new("RGBA", (W, H)), Image.new("L", (W, H))
    ImageDraw.Draw(c).rounded_rectangle((76, 72, 1972, 1084), 26, fill=255)
    f = degrade(bruit(W, H, (90, 14, 4), 5), *cuir).convert("RGBA")
    f.putalpha(c)
    f.alpha_composite(teindre(ImageChops.subtract(c, ImageChops.offset(c, 4, 5)), arete, .55))
    f.putalpha(c)
    im.alpha_composite(ombre(f, 26, 0, 16, .75))
    if ferrure:
        coins(im, ferrure, 72, 68, 1977, 1089)
    for i in range(7, 0, -1):                               # les feuilles du dessous
        for cote in (-1, 1):
            g = Image.new("RGBA", (W, H), rgb(tranche[i % 2 == 0]))
            g.putalpha(polygone(W, H, contour(cote, i * 3), 2))
            im.alpha_composite(g)
    m = pages()
    p = degrade(bruit(W, H, (420, 120, 30, 5, 2), graine), *papier).convert("RGBA")
    p.putalpha(m)
    bord = ImageChops.invert(m.filter(ImageFilter.GaussianBlur(46)))
    p = assombrir(p, ImageChops.multiply(bord, bruit(W, H, (160, 40, 9), graine + 10)), brunir, usure)
    p = assombrir(p, bruit(W, H, (300, 70), graine + 23).point(lambda v: max(0, v - 178) * 2), taches, .55)
    g = Image.new("L", (W, 1))
    for x in range(W):
        d = abs(x - 1024)
        g.putpixel((x, 0), int(min(235, 225 * math.exp(-d / 26) + 95 * math.exp(-d / 110))))
    p = assombrir(p, g.resize((W, H)), pli, .95)
    for x in range(W):                                      # le papier bombe prend la lumiere
        g.putpixel((x, 0), int(70 * math.exp(-((abs(x - 1024) - 300) / 170) ** 2)))
    im.alpha_composite(assombrir(p, g.resize((W, H)), jour, .9))
    return im


def ruban(im, x, y0, y1, couleur="#8E2418", clair="#C2503F", sombre="#5E130C"):
    """Signet de soie qui depasse du livre."""
    r = Image.new("RGBA", (W, H), rgb(couleur))
    r.putalpha(polygone(W, H, [(x - 17, y0), (x + 17, y0), (x + 19, y1), (x, y1 - 20), (x - 19, y1)], 2))
    for dx, c in ((-11, clair), (12, sombre)):
        t = Traits(W, H, 1)
        t.ligne([(x + dx, y0), (x + dx * 1.15, y1 - 14)], 4)
        r.alpha_composite(teindre(ImageChops.multiply(t.masque(), r.getchannel("A")), c, .6))
    im.alpha_composite(ombre(r, 5, 3, 3, .5))


# ------------------------------------------------------------------ feuillages
class Plume:
    """Couleurs posees sur un cerne d'encre commun : chaque forme est dessinee deux fois, la premiere un peu plus large."""

    def __init__(self, l, h, couleurs, k=3, cerne=1.4):
        self.l, self.h, self.couleurs, self.cerne = l, h, couleurs, cerne
        self.t = {c: Traits(l, h, k) for c in ("encre", *couleurs)}

    def ligne(self, pts, e, c, cerne=True):
        if cerne:
            self.t["encre"].ligne(pts, e + 2 * self.cerne)
        self.t[c].ligne(pts, e)

    def disque(self, x, y, r, c):
        self.t["encre"].disque(x, y, r + self.cerne)
        self.t[c].disque(x, y, r)

    def feuille(self, x, y, a, s, c):
        """Feuille de lierre : trois lobes et une pointe."""
        formes = [(*pol(x, y, s * d, a + da), s * r) for da, d, r in ((0, 1.15, .6), (-1.1, .85, .55), (1.1, .85, .55), (0, .45, .5))]
        self.t["encre"].ligne((pol(x, y, s, a), pol(x, y, s * 2.3, a)), 2)
        for px, py, r in formes:
            self.t["encre"].disque(px, py, r + self.cerne)
        for px, py, r in formes:
            self.t[c].disque(px, py, r)

    def vrille(self, x, y, a, long, sens, tige, feuilles, s=7, pas=26, serre=.013):
        """Tige qui s'enroule, une feuille de chaque cote a tour de role, un fruit au bout."""
        pts, n = [(x, y)], int(long / 4)
        for i in range(n):
            a += sens * (.012 + serre * 16 * (i / n) ** 2.2)
            x, y = pol(x, y, 4, a)
            pts.append((x, y))
            if i and i % (pas // 4) == 0 and i < n * .8:
                k = i // (pas // 4)
                b = a + (1 if k % 2 else -1) * 1.15
                q = pol(x, y, 9, b)
                self.t["encre"].ligne(((x, y), q), 1.6)
                self.feuille(*q, b, s * (1 - .35 * i / n), feuilles[k % len(feuilles)])
        self.ligne(pts, 2.2, tige)
        self.disque(x, y, s * .6, feuilles[0])

    def poser(self, im, force=1.0, encre=ENCRE, ou=(0, 0)):
        im.alpha_composite(teindre(self.t["encre"].masque(), encre, force), ou)
        for c, v in self.couleurs.items():
            m = self.t[c].masque()
            if isinstance(v, str):
                im.alpha_composite(teindre(m, v, force), ou)
            else:
                p = v.copy()
                p.putalpha(m)
                im.alpha_composite(p, ou)


# ------------------------------------------------------------------ images
def ile(nom, l, h):
    s = Image.open(DESIGN / f"iles/build-{nom}.png").convert("RGBA")
    s = s.crop(s.getbbox())
    k = min(l / s.width, h / s.height)
    return s.resize((round(s.width * k), round(s.height * k)), Image.LANCZOS)


def peinte(nom, l, h):
    """L'ile a la gouache : aplats, couleurs vives, cerne a l'encre."""
    s = ile(nom, l, h)
    a = s.getchannel("A")
    fond = Image.new("RGB", s.size, rgb("#6B5A44")[:3])
    fond.paste(s, (0, 0), a)
    p = ImageEnhance.Brightness(ImageEnhance.Color(fond.filter(ImageFilter.MedianFilter(5))).enhance(1.45)).enhance(1.28)
    p = p.quantize(22, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert("RGB").filter(ImageFilter.ModeFilter(5))
    traits = ImageOps.autocontrast(p.convert("L").filter(ImageFilter.GaussianBlur(1.1)).filter(ImageFilter.FIND_EDGES)).point(lambda v: min(255, max(0, v - 46) * 3))
    bord = ImageChops.subtract(a.filter(ImageFilter.MaxFilter(5)), a.filter(ImageFilter.MinFilter(3)))
    im = p.convert("RGBA")
    im.putalpha(a.point(lambda v: 255 if v > 120 else 0).filter(ImageFilter.GaussianBlur(.7)))
    im.alpha_composite(teindre(ImageChops.multiply(traits, a), ENCRE, .62))
    im.alpha_composite(teindre(bord, ENCRE))
    return im


def golem(cote, pierre=("#7F8A86", "#C3CCC2"), mousse="#6E9A4A", oeil="#5FE3B0", encre=ENCRE, croquis=False):
    """Le golem des marges, assis. Canevas de 200 x 232. croquis : seulement le trait."""
    k = 4
    l, h = 200 * k, 232 * k
    im = Image.new("RGBA", (l, h))
    tex = degrade(bruit(l, h, (90, 20, 5), 8), *pierre).convert("RGBA")
    blocs = [(52, 166, 92, 220, 10), (108, 166, 148, 220, 10), (44, 202, 94, 228, 10), (106, 202, 156, 228, 10), (16, 96, 52, 160, 14), (148, 96, 184, 160, 14),
             (10, 146, 52, 184, 13), (148, 146, 190, 184, 13), (44, 82, 156, 184, 22), (58, 14, 142, 88, 17)]
    for b in blocs:
        x0, y0, x1, y1, r = (v * k for v in b)
        ext, m = Image.new("L", (l, h)), Image.new("L", (l, h))
        ImageDraw.Draw(ext).rounded_rectangle((x0 - 3 * k, y0 - 3 * k, x1 + 3 * k, y1 + 3 * k), r + 3 * k, fill=255)
        ImageDraw.Draw(m).rounded_rectangle((x0, y0, x1, y1), r, fill=255)
        im.alpha_composite(teindre(ext, encre))
        if croquis:
            im.paste(Image.new("RGBA", (l, h), rgb(croquis)), (0, 0), m)
            continue
        im.alpha_composite(decoupe(tex, m, "#F2F5EA", "#4B5654", 5 * k))
    t = Traits(200, 232, k)
    for pts in (((58, 60), (70, 66), (66, 78)), ((134, 100), (126, 112), (132, 124), (124, 134)), ((60, 160), (72, 154), (76, 166)), ((168, 112), (174, 122)), ((122, 14), (116, 26), (122, 34))):
        t.ligne(pts, 2)
    t.ligne(((72, 42), (93, 41)), 5)
    t.ligne(((128, 42), (107, 41)), 5)
    im.alpha_composite(teindre(t.im, encre, .85))
    e_ = Traits(200, 232, k)
    e_.disque(84, 57, 6.5)
    e_.disque(116, 57, 6.5)
    e_.rune("glyphara", 100, 134, 42, 5)
    c = Traits(200, 232, k)
    c.disque(84, 57, 9)
    c.disque(116, 57, 9)
    c.rune("glyphara", 100, 134, 42, 9)
    im.alpha_composite(teindre(c.im, encre, .9))
    im.alpha_composite(teindre(e_.im, oeil))
    if not croquis:                                         # mousse sur la tete et l'epaule
        p = Plume(200, 232, {"m": mousse}, k, 2)
        for x, y, r in ((66, 17, 8), (78, 12, 9), (92, 11, 7), (103, 14, 5), (150, 92, 7), (160, 90, 8), (172, 94, 6), (60, 24, 5)):
            p.disque(x, y, r, "m")
        im.alpha_composite(teindre(p.t["encre"].im, encre))
        im.alpha_composite(teindre(p.t["m"].im, mousse))
    return im.resize((cote, round(cote * 1.16)), Image.LANCZOS)


# ------------------------------------------------------------------ pages : morceaux communs
def chiffres(html):
    """Les chiffres dans la police a chiffres : le 1 des ecritures anciennes ressemble a un i."""
    return re.sub(r"(?<![&#\w])\d+(?!\w)", lambda m: f'<span class="n">{m[0]}</span>', html)


def classe_entree(i):
    return " vu" if i == 1 else ""                          # les apercus montrent « Ameliorations » visee
