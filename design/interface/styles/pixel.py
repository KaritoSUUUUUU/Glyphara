"""Ce que les trois styles « Minecraft » ont en commun : tout est dessine sur la grille de l'interface du jeu.

Une toile fait 512 x 288 pixels d'interface. Un pixel d'interface vaut 2 pixels de page et 4 pixels d'image : meme taille partout, texte compris.
Les blocs et les objets sont dessines avec les textures du client, lues par design/commun/rendu_blocs.py.
"""
import math
import random
from functools import lru_cache

from PIL import Image, ImageChops, ImageDraw

from commun import bruit, e, rgb  # d'abord : il ouvre le chemin vers charte.py
from charte import bloc, glyphe, objet, police, texture
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, gains, milliers, taux

Z, L, H = 4, 512, 288
OBJET = {"prairie": "grass_block", "generateur": "lava_bucket", "minerai": "diamond_ore", "pioche": "wooden_pickaxe", "commande": "oak_sign"}     # categories du wiki


# ------------------------------------------------------------------ toile
def toile(l=L, h=H):
    return Image.new("RGBA", (l, h))


def grand(im, z=Z):
    return im.resize((im.width * z, im.height * z), Image.NEAREST)


def rect(im, x0, y0, x1, y1, c, a=255):
    """Bornes comprises, pose par-dessus."""
    if x1 >= x0 and y1 >= y0:
        im.alpha_composite(Image.new("RGBA", (x1 - x0 + 1, y1 - y0 + 1), rgb(c, a)), (x0, y0))


def cadre(im, x0, y0, x1, y1, c, a=255):
    rect(im, x0, y0, x1, y0, c, a)
    rect(im, x0, y1, x1, y1, c, a)
    rect(im, x0, y0 + 1, x0, y1 - 1, c, a)
    rect(im, x1, y0 + 1, x1, y1 - 1, c, a)


def biseau(im, x0, y0, x1, y1, fond, clair, sombre, e=1):
    """Relief du jeu : clair en haut a gauche, sombre en bas a droite, les deux coins restants a la couleur du fond."""
    if fond:
        rect(im, x0, y0, x1, y1, fond)
    for i in range(e):
        rect(im, x0 + i, y0 + i, x1 - 1 - i, y0 + i, clair)
        rect(im, x0 + i, y0 + i, x0 + i, y1 - 1 - i, clair)
        rect(im, x0 + 1 + i, y1 - i, x1 - i, y1 - i, sombre)
        rect(im, x1 - i, y0 + 1 + i, x1 - i, y1 - i, sombre)


def tex(nom, force=0.0, vers="#000000"):
    """Texture du jeu, 16 x 16. force : melange vers une couleur."""
    t = texture(nom if "/" in nom else f"block/{nom}")
    return voiler(t, force, vers) if force else t.copy()


def voiler(im, force, vers="#000000"):
    r = Image.blend(im.convert("RGB"), Image.new("RGB", im.size, rgb(vers)[:3]), force).convert("RGBA")
    r.putalpha(im.getchannel("A"))
    return r


def carreler(im, x0, y0, x1, y1, noms, graine=1, force=0.0, vers="#000000"):
    """Remplit une zone (bornes comprises) de blocs. noms : un nom, ou [(nom, poids)]."""
    noms = [(noms, 1)] if isinstance(noms, str) else noms
    r, t = random.Random(graine), {n: tex(n, force, vers) for n, _ in noms}
    c = toile(x1 - x0 + 1, y1 - y0 + 1)
    for y in range(0, c.height, 16):
        for x in range(0, c.width, 16):
            c.alpha_composite(t[r.choices([n for n, _ in noms], [p for _, p in noms])[0]], (x, y)) if x + 16 <= c.width and y + 16 <= c.height else \
                c.paste(t[noms[0][0]], (x, y))
    im.alpha_composite(c, (x0, y0))


def matiere(l, h, tons, graine=3, pas=(28, 7), grain=.16):
    """Aplat de pixels en quelques tons, comme une texture du jeu."""
    r, b = random.Random(graine), bruit(l, h, pas, graine).load()
    im, px = toile(l, h), None
    px = im.load()
    for y in range(h):
        for x in range(l):
            v = b[x, y] / 256 + r.uniform(-grain, grain)
            px[x, y] = rgb(tons[min(len(tons) - 1, max(0, int(v * len(tons))))])
    return im


def lueur(im, x, y, r, couleur, force=.5, paliers=5):
    """Lumiere en paliers, sans degrade lisse. x, y : centre."""
    c = toile(2 * r + 1, 2 * r + 1)
    px, (a, b, d, _) = c.load(), rgb(couleur)
    for j in range(2 * r + 1):
        for i in range(2 * r + 1):
            q = 1 - math.hypot(i - r, j - r) / r
            if q > 0:
                px[i, j] = a, b, d, int(255 * force * math.ceil(q * paliers) / paliers * q ** .5)
    p = toile(*im.size)
    p.paste(c, (x - r, y - r))
    im.alpha_composite(p)


# ------------------------------------------------------------------ ecriture
def masque_texte(t, zoom=1):
    f = police(8)
    m = Image.new("1", (int(f.getlength(t)) + 2, 12))
    d = ImageDraw.Draw(m)
    d.fontmode = "1"
    d.text((0, 1), t, font=f, fill=1)
    m = m.convert("L")
    m = m.crop((0, 0, (m.getbbox() or (0, 0, 1, 1))[2], 12))
    return m.resize((m.width * zoom, m.height * zoom), Image.NEAREST)


def tampon(im, m, x, y, c, a=255):
    t = Image.new("RGBA", m.size, rgb(c))
    t.putalpha(m.point(lambda v: v * a // 255))
    im.alpha_composite(t, (round(x), round(y)))


def ecrire(im, t, x, y, c, ombre=None, zoom=1, ancre="g"):
    m = masque_texte(t, zoom)
    x -= {"g": 0, "m": m.width / 2, "d": m.width}[ancre]
    if ombre:
        tampon(im, m, x + zoom, y + zoom, ombre)
    tampon(im, m, x, y, c)


def logo(t, k, tons, cote, fond="#140E1A", prof=3):
    """Titre en blocs : chaque pixel de la police devient un cube de k pixels. tons : (clair, face, face 2, sombre)."""
    m = masque_texte(t)
    m = m.crop((0, (m.getbbox() or (0, 0))[1], m.width, m.getbbox()[3]))
    l, h = m.width * k + 4, m.height * k + prof + 4
    plein = Image.new("L", (l, h))
    plein.paste(m.resize((m.width * k, m.height * k), Image.NEAREST), (2, 2))
    im, r, px = toile(l, h), random.Random(5), m.load()
    epais = plein.copy()
    for i in range(1, prof + 1):
        epais = ImageChops.lighter(epais, ImageChops.offset(plein, 0, i))
    gros = epais.copy()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1)):
        gros = ImageChops.lighter(gros, ImageChops.offset(epais, dx, dy))
    tampon(im, gros, 0, 0, fond)
    tampon(im, epais, 0, 0, cote)
    for y in range(m.height):
        for x in range(m.width):
            if px[x, y]:
                a, b = 2 + x * k, 2 + y * k
                rect(im, a, b, a + k - 1, b + k - 1, tons[1] if r.random() < .6 else tons[2])
                if not (y and px[x, y - 1]):
                    rect(im, a, b, a + k - 1, b, tons[0])
                if not (x and px[x - 1, y]):
                    rect(im, a, b, a, b + k - 1, tons[0])
                if x + 1 == m.width or not px[x + 1, y]:
                    rect(im, a + k - 1, b + 1, a + k - 1, b + k - 1, tons[3])
    return im


def rune(nom, c, zoom=1, a=255):
    g = glyphe(nom, c, zoom)
    if a < 255:
        g.putalpha(g.getchannel("A").point(lambda v: v * a // 255))
    return g


@lru_cache(None)
def icone(nom, cote=16):
    """Objet comme dans une case : cote en pixels d'interface, image quatre fois plus grande."""
    return objet(nom, cote * Z)


@lru_cache(None)
def cube(nom, cote=16):
    return bloc(nom, cote * Z)


def poser(im, i, x, y):
    """Pose une icone sur une image deja agrandie. x, y en pixels d'interface."""
    im.alpha_composite(i, (round(x * Z), round(y * Z)))


# ------------------------------------------------------------------ pages : x, y, l, h en pixels d'interface
def a(x, y, l=None, h=None):
    return f"position: absolute; left: {x * 2}px; top: {y * 2}px;" + (f" width: {l * 2}px;" if l else "") + (f" height: {h * 2}px;" if h else "")


def css_commun(texte, ombre=None):
    o = f" text-shadow: 2px 2px 0 {ombre};" if ombre else ""
    return f"""body {{ font-family: Minecraft, monospace; font-size: 16px; line-height: 20px; color: {texte};{o} }}
h1 {{ font-size: 32px; line-height: 36px; font-weight: 400; }}
h3 {{ font-size: 16px; line-height: 20px; font-weight: 400; }}
b, u {{ font-weight: 400; text-decoration: none; }}
.cat, .nom, .l, .pied, .prix {{ display: flex; align-items: center; }}
.cat img, .nom img, .l img {{ width: 32px; height: 32px; }}
.l span {{ flex: 1; }}
.prix, .pied {{ justify-content: space-between; }}
.barres {{ display: flex; align-items: flex-end; justify-content: space-between; }}
.barres div {{ text-align: center; }}
.barres img {{ margin: 0 auto; }}
"""


def nom(m):
    return e(MINERAIS[m]["nom"])


def categories():
    return "".join(f'<a class="cat{" ici" if c["glyphe"] == "minerai" else ""}"><img src="c-{c["glyphe"]}.png"><span>{e(c["nom"])}</span></a>' for c in CATEGORIES)


def minerais():
    return "".join(f'<a class="nom{" ici" if m == "IRON_ORE" else ""}"><img src="m-{m.lower()}.png"><span>{nom(m)}</span></a>' for m in MINERAIS)


def fer():
    """[(niveau, taux du fer)]"""
    return [(n, NIVEAUX[n - 1][1].get("IRON_ORE", 0)) for n in range(1, 9)]


def barres(largeur, haut):
    """haut(taux) : hauteur de l'image en pixels d'interface. Le numero du niveau est sous la barre."""
    return "".join(f'<div style="width: {largeur * 2}px"><p>{v}&nbsp;%</p>' + (f'<img src="b-{n}.png" style="height: {haut(v) * 2}px">' if v else "") + "</div>" for n, v in fer())


def maintenant():
    return "".join(f'<div class="l"><img src="m-{m.lower()}.png"><span>{nom(m)}</span><b>{t}</b></div>' for m, t in taux(NIVEAU) if t)


def ensuite():
    return "".join(f'<div class="l gain"><img src="m-{m.lower()}.png"><span>{nom(m)}{"" if x else " <i>nouveau</i>"}</span>{f"<u>{x} →</u>" if x else ""}<b>{y}</b></div>' for m, x, y in gains(NIVEAU))


def prix():
    return f'<div class="prix"><span>Prix</span><b>${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix reste"><span>Ton argent</span><b>${milliers(ARGENT)}</b></div>'


def icones():
    """Images communes aux pages : objets du menu, categories, minerais."""
    r = {f"e-{x['action']}": icone(x["icone"].lower(), 16) for x in ENTREES}
    r.update({f"c-{c['glyphe']}": icone(OBJET[c["glyphe"]], 16) for c in CATEGORIES})
    r.update({f"m-{m.lower()}": cube(m.lower(), 16) for m in MINERAIS})
    return r
