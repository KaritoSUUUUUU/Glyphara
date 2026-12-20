"""Outils communs aux trois styles proposes : runes et lettres en traits, textures, lumiere, moteur de MC GUI.

Tout est dessine ici. Les runes viennent de l'alphabet de charte.py, dont les pixels deviennent des traits.
Vue de 1024 x 576, dessinee en double : les images font 2048 x 1152.
"""
import html
import math
import random
import subprocess
import sys
import zipfile
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ICI = Path(__file__).resolve().parent
DESIGN = ICI.parent.parent
RACINE = DESIGN.parent
sys.path[:0] = [str(ICI.parent)]
from charte import GLYPHES  # noqa: E402

MCGUI = RACINE / "livraisons/lot0b-mcgui/volume/plugins/MCGUI-0.9.1.jar"
APERCUS = RACINE / "apercus/styles"
W, H = 2048, 1152


def rgb(h, a=255):
    return int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), a


# ------------------------------------------------------------------ runes et lettres : des traits, pas des pixels
@lru_cache(None)
def rune(nom):
    """(traits, points) d'un glyphe de la charte, dans un carre de 8 x 8 : deux pixels voisins deviennent un trait."""
    c = {(x, y) for y, l in enumerate(GLYPHES[nom].split("|")) for x, k in enumerate(l) if k == "#"}
    traits, lies = [], set()
    for x, y in sorted(c):
        for dx, dy in ((1, 0), (0, 1), (1, 1), (-1, 1)):
            v = (x + dx, y + dy)
            if v in c and not (dx and dy and ((x + dx, y) in c or (x, y + dy) in c)):
                traits.append(((x, y), v))
                lies |= {(x, y), v}
    return traits, sorted(c - lies)


# Lettrage « Glyphara » : capitales taillees au burin, sans courbe. Grille de 6 de haut, (largeur, traits).
LETTRES = {
    "A": (4, "0,6 2,0 4,6|.9,4.3 2,3.5 3.1,4.3"), "B": (3.4, "0,0 3,1.3 0,3 3.4,4.6 0,6 0,0"), "C": (3.6, "3.6,1.2 2,0 0,2 0,4 2,6 3.6,4.8"),
    "D": (3.7, "0,0 3.7,2 3.7,4 0,6 0,0"), "E": (3, "3,0 0,0 0,6 3,6|0,3 2.3,3"), "F": (3, "3,0 0,0 0,6|0,3 2.3,3"),
    "G": (3.7, "3.6,1.2 2,0 0,2 0,4 2,6 3.7,4.7 3.7,3.2 2.2,3.2"), "H": (3.6, "0,0 0,6|3.6,0 3.6,6|0,3.5 3.6,2.5"), "I": (0, "0,0 0,6"),
    "J": (2.4, "2.4,0 2.4,4.6 1.2,6 0,4.8"), "K": (3.2, "0,0 0,6|3.2,0 0,3.2 3.2,6"), "L": (2.9, "0,0 0,6 2.9,6"), "M": (4.4, "0,6 0,0 2.2,3 4.4,0 4.4,6"),
    "N": (3.6, "0,6 0,0 3.6,6 3.6,0"), "O": (4, "2,0 0,2 0,4 2,6 4,4 4,2 2,0"), "P": (3.2, "0,6 0,0 3.2,1.7 0,3.6"), "Q": (4, "2,0 0,2 0,4 2,6 4,4 4,2 2,0|2.4,4 4,6"),
    "R": (3.2, "0,6 0,0 3.2,1.7 0,3.4 3.2,6"), "S": (3.2, "3.2,.9 1.6,0 0,1.6 3.2,4.4 1.6,6 0,5.1"), "T": (4, "0,0 4,0|2,0 2,6"),
    "U": (3.6, "0,0 0,4.4 1.8,6 3.6,4.4 3.6,0"), "V": (4, "0,0 2,6 4,0"), "W": (5.4, "0,0 1.3,6 2.7,2 4.1,6 5.4,0"), "X": (3.6, "0,0 3.6,6|3.6,0 0,6"),
    "Y": (4, "0,0 2,3 4,0|2,3 2,6"), "Z": (3.4, "0,0 3.4,0 0,6 3.4,6"), "0": (3.2, "1.6,0 0,1.6 0,4.4 1.6,6 3.2,4.4 3.2,1.6 1.6,0"), "1": (1.4, "0,1.4 1.4,0 1.4,6"),
    "2": (3.2, "0,1.4 1.6,0 3.2,1.6 0,6 3.2,6"), "3": (3.2, "0,0 3.2,0 1.4,2.5 3.2,4.3 1.6,6 0,5"), "4": (3.6, "2.6,6 2.6,0 0,4.2 3.6,4.2"),
    "5": (3.2, "3.2,0 .3,0 0,2.7 1.8,2.3 3.2,4.1 1.6,6 0,5.2"), "6": (3.2, "2.6,0 0,3.4 0,4.6 1.6,6 3.2,4.5 1.6,3 .2,3.9"), "7": (3.2, "0,0 3.2,0 1,6"),
    "8": (3.2, "1.6,0 .2,1.4 3.2,4.5 1.6,6 0,4.5 3,1.4 1.6,0"), "9": (3.2, "3,2.1 1.6,3 0,1.5 1.6,0 3.2,1.4 3.2,2.6 .6,6"), "'": (.4, "0,0 0,1.4"), ",": (.6, "0,6 -.4,7"),
    "→": (4, "0,3 4,3|2.6,1.6 4,3 2.6,4.4"),
}
ACCENTS = {"É": ("E", "1,-1 2.2,-2.2"), "È": ("E", "2.2,-1 1,-2.2"), "Ê": ("E", ".4,-1 1.5,-2.2 2.6,-1"), "À": ("A", "2.4,-1 1.2,-2.2"), "Î": ("I", "-1.1,-1 0,-2.2 1.1,-1"), "Ô": ("O", ".9,-1 2,-2.2 3.1,-1"),
           "Ç": ("C", "2,6 1.4,7.4")}


def lettres(texte, ecart=1.5):
    """(largeur, traits) d'un texte en capitales, sur la grille de 6 de haut."""
    x, r = 0, []
    for c in texte.upper():
        if c == " ":
            x += 2.6
            continue
        base, plus = ACCENTS.get(c, (c, ""))
        l, t = LETTRES[base]
        for p in (t + ("|" + plus if plus else "")).split("|"):
            r.append([(x + float(a), float(b)) for a, b in (q.split(",") for q in p.split())])
        x += l + ecart
    return x - ecart, r


def svg_titre(texte, haut, couleur, epais=.62, classe="", ecart=1.5):
    """Un titre en SVG : le plugin pourra l'ecrire de la meme facon pour n'importe quel texte."""
    l, t = lettres(texte, ecart)
    k = haut / 6
    d = " ".join("M" + " L".join(f"{x:.2f} {y:.2f}" for x, y in p) for p in t)
    return (f'<svg class="{classe}" width="{(l + 2) * k:.1f}" height="{10 * k:.1f}" viewBox="-1 -2.8 {l + 2:.2f} 10" role="img" aria-label="{html.escape(texte)}">'
            f'<path d="{d}" fill="none" stroke="{couleur}" stroke-width="{epais}" stroke-linecap="square" stroke-linejoin="miter"/></svg>')


def svg_rune(nom, cote, couleur, epais=.9, classe=""):
    t, pts = rune(nom)
    d = " ".join(f"M{a[0]} {a[1]} L{b[0]} {b[1]}" for a, b in t) + "".join(f" M{x - .01} {y} L{x + .01} {y}" for x, y in pts)
    return (f'<svg class="{classe}" width="{cote}" height="{cote}" viewBox="-.8 -.8 9.6 9.6"><path d="{d}" fill="none" stroke="{couleur}" '
            f'stroke-width="{epais}" stroke-linecap="round" stroke-linejoin="round"/></svg>')


class Traits:
    """Masque en niveaux de gris, dessine quatre fois plus grand puis reduit : des traits lisses a n'importe quel angle."""

    def __init__(self, l, h, k=3):
        self.l, self.h, self.k = l, h, k
        self.im = Image.new("L", (l * k, h * k))
        self.d = ImageDraw.Draw(self.im)

    def ligne(self, pts, e, v=255):
        k = self.k
        q = [(x * k, y * k) for x, y in pts]
        self.d.line(q, fill=v, width=max(1, round(e * k)), joint="curve")
        r = e * k / 2
        if r >= 1:
            for x, y in q:
                self.d.ellipse((x - r, y - r, x + r, y + r), fill=v)

    def cercle(self, x, y, r, e, v=255, a0=0, a1=360):
        k = self.k
        self.d.arc(((x - r - e / 2) * k, (y - r - e / 2) * k, (x + r + e / 2) * k, (y + r + e / 2) * k), a0, a1, fill=v, width=max(1, round(e * k)))

    def disque(self, x, y, r, v=255):
        k = self.k
        self.d.ellipse(((x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k), fill=v)

    def rune(self, nom, x, y, cote, e, v=255, angle=0):
        """Centree en x, y. angle en degres : 0, la rune est droite."""
        u, (t, pts) = cote / 8, rune(nom)
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        f = lambda p: (x + ((p[0] - 4) * c - (p[1] - 4) * s) * u, y + ((p[0] - 4) * s + (p[1] - 4) * c) * u)
        for a, b in t:
            self.ligne((f(a), f(b)), e, v)
        for p in pts:
            self.disque(*f(p), e * .62, v)

    def texte(self, t, x, y, haut, e, v=255, ancre="m"):
        l, tr = lettres(t)
        k = haut / 6
        x -= {"m": l * k / 2, "g": 0, "d": l * k}[ancre]
        for p in tr:
            self.ligne([(x + a * k, y + b * k) for a, b in p], e, v)

    def masque(self):
        return self.im.resize((self.l, self.h), Image.LANCZOS)


def teindre(masque, couleur, force=1.0):
    im = Image.new("RGBA", masque.size, rgb(couleur))
    im.putalpha(masque.point(lambda v: min(255, int(v * force))))
    return im


def lumiere(masque, coeur, halo, rayons=((4, 1.5), (14, 1.2), (40, .8)), large=None):
    """Un trait de lumiere : coeur clair, halo colore en plusieurs couches. Image transparente, sans filtre a l'affichage."""
    im = Image.new("RGBA", masque.size, rgb(halo, 0))
    for r, f in reversed(rayons):
        im.alpha_composite(teindre(masque.filter(ImageFilter.GaussianBlur(r)), large or halo if r > 20 else halo, f))
    im.alpha_composite(teindre(masque, coeur))
    return im


# ------------------------------------------------------------------ textures
def bruit(l, h, pas, graine):
    """Bruit doux en niveaux de gris : une couche par taille de grain, la plus grosse pese le plus."""
    r, im = random.Random(graine), None
    for i, p in enumerate(pas):
        a, b = max(2, l // p + 2), max(2, h // p + 2)
        c = Image.frombytes("L", (a, b), r.randbytes(a * b)).resize((l, h), Image.BICUBIC)
        im = c if im is None else Image.blend(im, c, 1 / (i + 1.6))
    lo, hi = im.getextrema()
    return im.point(lambda v: int((v - lo) * 255 / max(1, hi - lo)))


def degrade(masque, bas, haut):
    """Niveaux de gris vers un degrade de deux couleurs."""
    a, b = rgb(bas), rgb(haut)
    return Image.merge("RGB", [masque.point(lambda v, i=i: int(a[i] + (b[i] - a[i]) * v / 255)) for i in range(3)])


def assombrir(im, masque, couleur, force=1.0):
    """Pose une couleur la ou le masque est clair, sans toucher a la transparence."""
    c = Image.new("RGBA", im.size, rgb(couleur))
    r = Image.composite(c, im, masque.point(lambda v: min(255, int(v * force))))
    r.putalpha(im.getchannel("A"))
    return r


def polygone(l, h, pts, k=3):
    m = Image.new("L", (l * k, h * k))
    ImageDraw.Draw(m).polygon([(x * k, y * k) for x, y in pts], fill=255)
    return m.resize((l, h), Image.LANCZOS)


class Calque:
    """with Calque(im) as d : dessin translucide, pose sur l'image a la sortie. ImageDraw seul remplacerait les pixels."""

    def __init__(self, im):
        self.im, self.c = im, Image.new("RGBA", im.size)

    def __enter__(self):
        return ImageDraw.Draw(self.c)

    def __exit__(self, *_):
        self.im.alpha_composite(self.c)


def ombre(im, rayon, dx, dy, force=.6, couleur="#000000"):
    """L'image et son ombre portee, sur la meme toile."""
    a = ImageChops.offset(im.getchannel("A"), dx, dy).filter(ImageFilter.GaussianBlur(rayon))
    r = teindre(a, couleur, force)
    r.alpha_composite(im)
    return r


def police(nom, taille):
    with zipfile.ZipFile(MCGUI) as z:
        return ImageFont.truetype(z.open(f"fonts/{nom}.ttf"), taille)


def monde(teinte, force, nette=1.0):
    """Le jeu derriere la page, assombri comme le fera ui:overlay."""
    im = Image.open(RACINE / "apercus/lot1/ile-prairie.png").convert("RGB")
    k = max(W / im.width, H / im.height)
    im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
    x, y = (im.width - W) // 2, (im.height - H) // 2
    return Image.blend(im.crop((x, y, x + W, y + H)), Image.new("RGB", (W, H), rgb(teinte)[:3]), force)


# ------------------------------------------------------------------ pages
def e(t):
    return html.escape(t).replace(" :", "\u00a0:").replace(" ?", "\u00a0?").replace(" !", "\u00a0!").replace(" %", "\u00a0%")


BASE = """* { box-sizing: border-box; margin: 0; padding: 0; }
html, body { width: 100%; height: 100%; overflow: hidden; background: transparent; }
a { color: inherit; text-decoration: none; cursor: pointer; }
img, svg { display: block; }
.fond { position: absolute; left: 0; top: 0; width: 1024px; height: 576px; }
"""


def page(titre, css, corps):
    return (f'<!doctype html>\n<html lang="fr">\n<head>\n<meta charset="utf-8">\n<meta name="ui:overlay" content="rgba(10, 8, 14, 0.6)">\n<title>{e(titre)}</title>\n<style>\n{BASE}{css}</style>\n</head>\n<body>\n{corps}\n</body>\n</html>\n')


def rendre(liste):
    """[(page.html, sortie.png, fond.png)] dessinees par le moteur de MC GUI. Une erreur de page arrete tout."""
    args = [str(x) for p, s, f in liste for x in (p, s, 1024, 576, f, "-")]
    subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *args], check=True)
