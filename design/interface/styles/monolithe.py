"""Style C, Monolithe : une stele d'obsidienne gravee, fendue par la lumiere. Cyan en haut, violet en bas."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from commun import H, W, Calque, Traits, bruit, degrade, e, page, polygone, rgb, svg_rune, svg_titre, teindre
from charte import GLYPHES, police as police_mc
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux

CYAN, VIOLET, BLANC, TEXTE, DOUX, NOIR = "#4DEBFF", "#A45CFF", "#EFFCFF", "#F1EEFA", "#B3A9CC", "#0A0712"
RUNES = list(GLYPHES)


# ------------------------------------------------------------------ pierre et lumiere
def teintes(l, h, haut=CYAN, bas=VIOLET):
    """Du cyan au violet, de haut en bas, avec des remous."""
    g = Image.linear_gradient("L").resize((l, h))
    g = Image.blend(g, bruit(l, h, (max(8, l // 5), max(4, l // 14)), 23), .35)
    return degrade(g, haut, bas).convert("RGBA")


def lueur(masque, rayons=((36, .7), (12, 1.0), (4, 1.2)), coeur=BLANC, force=1.0, haut=CYAN, bas=VIOLET):
    """Lumiere des fissures et des runes : coeur presque blanc, halo qui passe du cyan au violet."""
    t, im = teintes(*masque.size, haut, bas), Image.new("RGBA", masque.size, rgb(VIOLET, 0))
    for r, f in rayons:
        c = t.copy()
        c.putalpha(masque.filter(ImageFilter.GaussianBlur(r)).point(lambda v, f=f: min(255, int(v * f * force))))
        im.alpha_composite(c)
    im.alpha_composite(teindre(masque, coeur, min(1, force)))
    return im


def facettes(l, h, pas, graine, sombre="#0C0816", clair="#3A2C5A"):
    """Verre volcanique : des eclats plats, chacun prend la lumiere a sa facon."""
    r, k = random.Random(graine), 2
    a, b = l // pas + 3, h // pas + 3
    pts = [[((i - .5 + r.uniform(-.42, .42)) * pas * k, (j - .5 + r.uniform(-.42, .42)) * pas * k) for i in range(a)] for j in range(b)]
    m, arete = Image.new("L", (l * k, h * k)), Image.new("L", (l * k, h * k))
    d, da = ImageDraw.Draw(m), ImageDraw.Draw(arete)
    for j in range(b - 1):
        for i in range(a - 1):
            p = pts[j][i], pts[j][i + 1], pts[j + 1][i + 1], pts[j + 1][i]
            for tri in ((p[0], p[1], p[2]), (p[0], p[2], p[3])) if r.random() < .5 else ((p[0], p[1], p[3]), (p[1], p[2], p[3])):
                d.polygon(tri, fill=min(255, int(r.triangular(8, 190, 46))))
                da.line([*tri, tri[0]], fill=255, width=k)
    m, arete = (x.resize((l, h), Image.LANCZOS) for x in (m, arete))
    m = Image.blend(m, bruit(l, h, (pas * 2, pas // 2, 5), graine + 1), .3)
    im = degrade(m, sombre, clair).convert("RGBA")
    im.alpha_composite(teindre(arete, "#9C86D6", .1))
    return im


def polie(l, h, graine):
    """La face gravee : presque lisse, des ondes de verre et un reflet en biais."""
    b = bruit(l, h, (l // 3, l // 9, 4), graine + 3)
    im = degrade(b, "#0B0714", "#231A3A").convert("RGBA")
    t = Image.new("L", (l // 8, h // 8))
    d = ImageDraw.Draw(t)
    for x, e_, v in ((.16, .10, 150), (.31, .025, 120), (.70, .06, 90)):
        x, e_ = x * l / 8, e_ * l / 8
        d.polygon(((x + h / 20, 0), (x + h / 20 + e_, 0), (x - h / 20 + e_, h / 8), (x - h / 20, h / 8)), fill=v)
    im.alpha_composite(teindre(t.filter(ImageFilter.GaussianBlur(5)).resize((l, h), Image.BICUBIC), "#8E7BD0", .22))
    return im


def stele(im, pts, graine, pas=110, epais=(30, -12), force=1.0, halo=.55, lisse=True):
    """Un bloc d'obsidienne : tranche sombre, face a facettes, aretes vives, lueur derriere. Rend le masque de la face."""
    m = polygone(W, H, pts, 2)
    im.alpha_composite(teindre(m.filter(ImageFilter.GaussianBlur(60)), VIOLET, halo))
    cote = Image.new("L", (W, H))
    n = max(abs(epais[0]), abs(epais[1]), 1)
    for i in range(n, 0, -2):
        cote = ImageChops.lighter(cote, ImageChops.offset(m, epais[0] * i // n, epais[1] * i // n))
    t = facettes(W, H, 46, graine + 5, "#050309", "#221838")
    t.putalpha(cote)
    im.alpha_composite(t)
    f = facettes(W, H, pas, graine, clair="#4A3A72" if lisse else "#3A2C5A")
    if lisse:                                               # eclats au bord, face polie au milieu
        f = Image.composite(polie(W, H, graine), f, m.filter(ImageFilter.GaussianBlur(44)).point(lambda v: max(0, min(255, (v - 196) * 6))))
    f.putalpha(m)
    for dx, c, v in ((3, "#C9B8FF", .75 * force), (-3, "#020104", .8)):
        f.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, dx, dx)), c, v))
    f.putalpha(m)
    im.alpha_composite(f)
    return m


def brisee(a, b, graine, pas=26, ampleur=11):
    """Ligne cassee de a vers b."""
    r, n = random.Random(graine), max(2, round(math.dist(a, b) / pas))
    nx, ny = (b[1] - a[1]) / math.dist(a, b), (a[0] - b[0]) / math.dist(a, b)
    q = [a]
    for i in range(1, n):
        u, d = i / n + r.uniform(-.25, .25) / n, r.uniform(-ampleur, ampleur)
        q.append((a[0] + (b[0] - a[0]) * u + nx * d, a[1] + (b[1] - a[1]) * u + ny * d))
    return q + [b]


def fissure(t, etapes, large, graine, branches=4, pas=26, ampleur=11, v=255):
    """Fissure qui s'affine jusqu'au bout, avec ses petites branches."""
    r, pts = random.Random(graine), []
    for i in range(len(etapes) - 1):
        pts += brisee(etapes[i], etapes[i + 1], graine * 31 + i, pas, ampleur)[:-1]
    pts.append(etapes[-1])
    n = len(pts) - 1
    for i in range(n):
        t.ligne((pts[i], pts[i + 1]), max(1.2, large * (1 - i / n) ** .7), v)
    for _ in range(branches):
        i = r.randrange(1, max(2, n * 3 // 4))
        a = math.atan2(pts[i + 1][1] - pts[i][1], pts[i + 1][0] - pts[i][0]) + r.choice((-1, 1)) * r.uniform(.5, 1.1)
        long = r.uniform(34, 90) * (1 - i / n / 2)
        b = brisee(pts[i], (pts[i][0] + long * math.cos(a), pts[i][1] + long * math.sin(a)), r.randrange(9999), 16, 5)
        for j in range(len(b) - 1):
            t.ligne((b[j], b[j + 1]), max(1, large * .5 * (1 - j / len(b))), v * 4 // 5)


def eclats(im, graine, zones):
    """Morceaux de pierre en suspension, bords eclaires."""
    r = random.Random(graine)
    for x, y, c in zones:
        n, a0 = r.choice((4, 5, 5)), r.uniform(0, 6)
        pts = [(x + c * r.uniform(.55, 1) * math.cos(a0 + i / n * 6.283), y + c * 1.35 * r.uniform(.55, 1) * math.sin(a0 + i / n * 6.283)) for i in range(n)]
        m = polygone(W, H, pts, 2)
        im.alpha_composite(teindre(m.filter(ImageFilter.GaussianBlur(16)), CYAN if y < H / 2 else VIOLET, .5))
        f = facettes(W, H, max(16, int(c * .8)), r.randrange(99), clair="#5A4786")
        f.putalpha(m)
        f.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 2, 2)), "#D8CCFF", .85))
        f.putalpha(m)
        im.alpha_composite(f)


def graver(t, sillon, nom, x, y, cote, ep, v=255):
    t.rune(nom, x, y, cote, ep, v)
    sillon.rune(nom, x, y, cote, ep * 2.1, 255)


def finir(im, face, lumieres, sillon=None):
    """Pose les sillons, puis la lumiere ; le halo deborde de la pierre, comme une vraie lueur."""
    if sillon:
        im.alpha_composite(teindre(ImageChops.multiply(sillon.masque(), face), "#030106", .85))
    for t, rayons, coeur, force in lumieres:
        im.alpha_composite(lueur(t.masque(), rayons, coeur, force))
    return im


FORT, DISCRET = ((40, .9), (13, 1.2), (4, 1.4)), ((14, .45), (4, .7))


# ------------------------------------------------------------------ fonds
GX, GY, PASY = 280, 124, 65                                 # les six entrees, en pixels de page


def fond_menu():
    im = Image.new("RGBA", (W, H))
    eclats(im, 5, ((330, 250, 46), (236, 470, 26), (398, 760, 62), (300, 930, 22), (1742, 300, 34), (1660, 560, 22), (1786, 700, 58), (1690, 930, 34), (440, 130, 18), (1880, 480, 18)))
    face = stele(im, [(560, 96), (700, 34), (1010, 58), (1268, 22), (1470, 84), (1502, 420), (1486, 800), (1518, 1010), (1330, 1066), (1120, 1046), (900, 1086), (660, 1052), (528, 1004), (548, 640), (530, 330)], 3)
    t, fin, s, bande = Traits(W, H, 2), Traits(W, H, 2), Traits(W, H, 2), Traits(W, H, 2)
    for etapes, large, g, b in ((((1268, 22), (1330, 128), (1408, 190), (1452, 330), (1502, 420)), 8, 4, 5), (((1518, 1010), (1440, 940), (1410, 1000), (1330, 1066)), 7, 9, 2),
                                (((530, 330), (566, 400), (552, 500)), 6, 12, 2), (((528, 1004), (604, 960), (640, 1010), (660, 1052)), 6, 7, 2), (((700, 34), (690, 90), (640, 130)), 6, 21, 2)):
        fissure(t, etapes, large, g, b)
        fissure(s, etapes, large * 2, g, b)
    for i in range(1, 6):                                   # entre deux entrees, une fissure fine
        y = (GY + i * PASY) * 2
        for x0, x1, g in ((1030, 640, 40 + i), (1030, 1400, 60 + i)):
            fissure(fin, ((x0, y), (x1, y + (5 if i % 2 else -5))), 3, g, 1, 22, 4, 170)
    for i, x in enumerate((592, 1440)):                     # runes mortes le long des bords
        for j in range(13):
            if not (i and j < 4) and not (not i and 2 < j < 5):
                graver(bande, s, RUNES[(j * 5 + i * 8 + 3) % 21], x, 190 + j * 64, 25, 3, 255)
    return finir(im, face, ((bande, ((5, .5),), "#7A62B8", .8), (fin, DISCRET, "#BFEFFF", .8), (t, FORT, BLANC, 1)), s)


def vise():
    """Entree visee : la pierre s'ouvre, la lumiere passe entre deux fissures."""
    l, h = 900, PASY * 2 + 130
    m = Image.new("L", (l, h))
    ImageDraw.Draw(m).polygon([(100, 70), (l - 100, 62), (l - 80, h - 68), (80, h - 62)], fill=255)
    im = teintes(l, h)
    im.putalpha(ImageChops.multiply(m.filter(ImageFilter.GaussianBlur(16)), bruit(l, h, (160, 40), 4).point(lambda v: 70 + v // 4)))
    t = Traits(l, h, 2)
    for y, g in ((66, 3), (h - 66, 8)):
        fissure(t, ((l / 2, y), (70, y + 3)), 5, g, 1, 22, 4)
        fissure(t, ((l / 2, y), (l - 70, y - 3)), 5, g + 1, 1, 22, 4)
    im.alpha_composite(lueur(t.masque(), ((11, 1), (4, 1.2))))
    return im


CASSURE = brisee((690, 92), (668, 1060), 14, 74, 40)


def fond_wiki():
    im = Image.new("RGBA", (W, H))
    eclats(im, 8, ((60, 60, 22), (1030, 34, 18), (40, 1092, 26)))
    trou = polygone(W, H, [(x - 4, y) for x, y in CASSURE] + [(x + 64, y) for x, y in CASSURE][::-1], 2)
    jour = teintes(W, H, "#3FC9E8", "#7A3FE0")
    jour.putalpha(trou.point(lambda v: v * 190 // 255))
    im.alpha_composite(lueur(trou, ((80, 1.2), (30, .9)), NOIR, .8))
    im.alpha_composite(jour)
    coeur = Traits(W, H, 2)
    fissure(coeur, [(x + 29, y) for x, y in CASSURE[::3]] + [(CASSURE[-1][0] + 29, CASSURE[-1][1])], 9, 77, 0, 30, 7)
    im.alpha_composite(lueur(coeur.masque(), ((16, 1.2), (5, 1.4))))
    gauche = stele(im, [(96, 130), (250, 96), (470, 116), *CASSURE, (420, 1084), (200, 1052), (84, 1076), (70, 700), (88, 380)], 13, epais=(16, -8), halo=.35)
    droite = stele(im, [(x + 58, y + (4 if i % 2 else -4)) for i, (x, y) in enumerate(CASSURE)][::-1] + [(1060, 72), (1500, 94), (1960, 88), (1984, 420), (1964, 760), (1990, 1064), (1600, 1048), (1200, 1072)], 17, 130, epais=(16, -8), halo=.35)
    t, s, levre = Traits(W, H, 2), Traits(W, H, 2), Traits(W, H, 2)
    for etapes, large, g, b in ((((1984, 420), (1940, 470), (1950, 560)), 6, 5, 2), (((1060, 72), (1090, 112), (1200, 124)), 5, 8, 2), (((420, 1084), (400, 1020), (330, 990)), 7, 11, 3),
                                (((1990, 1064), (1936, 1010), (1944, 930)), 7, 15, 2), (((470, 116), (440, 170), (490, 250)), 6, 31, 2)):
        fissure(t, etapes, large, g, b)
        fissure(s, etapes, large * 2, g, b)
    for i in (0, 58):                                       # les deux levres de la cassure
        levre.ligne([(x + i, y + ((4 if k % 2 else -4) if i else 0)) for k, (x, y) in enumerate(CASSURE)], 2.4)
    return finir(im, ImageChops.lighter(gauche, droite), ((levre, ((10, .8), (3, .8)), "#CFF3FF", .85), (t, FORT, BLANC, 1)), s)


def fond_niveaux():
    """Huit steles, de plus en plus hautes. Celles que le joueur a reveillees brillent."""
    im = Image.new("RGBA", (W, H))
    eclats(im, 4, ((92, 620, 18), (150, 480, 12), (1040, 60, 20)))
    lum, act, morte, s = (Traits(W, H, 2) for _ in range(4))
    faces = Image.new("L", (W, H))
    for n in range(1, 9):
        r = random.Random(n * 7)
        x0, y1 = 84 + (n - 1) * 116, 1030 + r.randrange(-14, 14)
        x1, y0 = x0 + 92, 1030 - 236 - (n - 1) * 78
        pts = [(x0 + 4, y0 + 34), (x0 + 30 + r.randrange(20), y0), (x1 - 4, y0 + 26 + r.randrange(16)), (x1 + 2, (y0 + y1) / 2), (x1 - 6, y1 - 12), (x0 + 50, y1 + 22), (x0 + 2, y1 - 4), (x0 - 4, (y0 + y1) / 2 + 30)]
        faces = ImageChops.lighter(faces, stele(im, pts, 20 + n, 54, (12, -6), lisse=False, halo=.1 if n > NIVEAU else .5 if n < NIVEAU else 1.1))
        t = lum if n < NIVEAU else act if n == NIVEAU else morte
        cx = (x0 + x1) / 2
        t.texte(str(n), cx, y0 + 62, 44, 5.5)
        s.texte(str(n), cx, y0 + 62, 44, 11)
        for k in range((y1 - y0 - (270 if n <= NIVEAU else 190)) // 62 + 1):
            graver(t, s, RUNES[(n * 4 + k * 5) % 21], cx, y0 + 152 + k * 62, 30, 3.4)
        if n <= NIVEAU:
            etapes = ((x0 + 50, y1 + 22), (cx + r.randrange(-14, 14), y1 - 60), (x0 + 4, y1 - 110))
            fissure(t, etapes, 6, n + 50, 2, 18, 6)
            fissure(s, etapes, 12, n + 50, 2, 18, 6)
    faces = ImageChops.lighter(faces, stele(im, [(1080, 98), (1400, 76), (1700, 96), (1962, 84), (1982, 500), (1962, 820), (1986, 1058), (1600, 1074), (1300, 1050), (1066, 1072), (1084, 640), (1062, 330)], 41, 130, (16, -8), halo=.35))
    t = Traits(W, H, 2)
    for etapes, large, g, b in ((((1982, 500), (1944, 560), (1952, 650)), 6, 5, 2), (((1066, 1072), (1100, 1020), (1090, 940)), 6, 9, 2), (((1400, 76), (1430, 108), (1540, 118)), 5, 3, 2)):
        fissure(t, etapes, large, g, b)
        fissure(s, etapes, large * 2, g, b)
    return finir(im, faces, ((morte, ((5, .4),), "#6E5C9C", .9), (lum, ((14, .9), (4, 1)), "#DDF9FF", 1), (t, FORT, BLANC, 1), (act, ((50, 1.2), (16, 1.6), (5, 1.6)), "#FFFFFF", 1)), s)


def images():
    return {"fond-c": fond_menu(), "fond-wiki": fond_wiki(), "fond-niveaux": fond_niveaux(), "vise": vise()}


# ------------------------------------------------------------------ pages
CSS = f"""body {{ font-family: Inter, sans-serif; font-size: 15px; line-height: 21px; color: {TEXTE}; }}
.doux {{ color: {DOUX}; }}
.cyan {{ color: {CYAN}; }}
h3 {{ font-size: 15px; line-height: 20px; font-weight: 600; color: {CYAN}; }}
.lueur {{ filter: drop-shadow(0 0 5px {CYAN}); }}
.quitter {{ position: absolute; right: 44px; top: 7px; height: 30px; display: flex; align-items: center; gap: 9px; padding: 0 8px 0 18px; color: {BLANC};
  background: linear-gradient(90deg, #2B2046, #140E22); clip-path: polygon(10px 0, 100% 0, 100% 70%, calc(100% - 8px) 100%, 0 100%, 0 40%); }}
.touche {{ display: inline-block; font-size: 13px; line-height: 19px; padding: 0 7px; font-weight: 700; color: {NOIR}; background: linear-gradient({CYAN}, #B78BFF); }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 5px; text-align: center; text-shadow: 0 0 5px #000, 0 1px 2px #000; }}
.rappel .touche {{ text-shadow: none; }}
.bouton {{ display: flex; align-items: center; justify-content: center; height: 40px; padding: 0 18px; color: {BLANC}; background: linear-gradient(#3A2C5E, #231A3C);
  clip-path: polygon(8px 0, 100% 0, 100% calc(100% - 10px), calc(100% - 8px) 100%, 0 100%, 0 10px); }}
.principal {{ color: {NOIR}; font-weight: 700; font-size: 17px; background: linear-gradient(100deg, {CYAN}, #C29BFF); }}
"""
SORTIE = '<a class="quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'


def grave(texte, haut, coeur="#FFFFFF", halo=CYAN):
    """Titre en lettrage runique, avec sa lueur. Des traits de plus en plus larges, aucun flou : peu couteux."""
    v = svg_titre(texte, haut, coeur, .75)
    i, j = v.index("<path"), v.index("</svg>")
    trait = v[i:j]
    large = lambda w, o: trait.replace(f'stroke="{coeur}"', f'stroke="{halo}" stroke-opacity="{o}"').replace('stroke-width="0.75"', f'stroke-width="{w}"').replace('"square"', '"round"').replace('"miter"', '"round"')
    return v[:i] + "".join(large(*x) for x in ((3.2, .05), (2.7, .06), (2.2, .08), (1.8, .11), (1.45, .16), (1.1, .3))) + trait + v[j:]


def menu():
    css = CSS + f""".choix {{ position: absolute; left: {GX + 22}px; width: 420px; height: {PASY}px; display: flex; align-items: center; gap: 20px; padding-left: 20px; }}
.choix .vise {{ position: absolute; left: -15px; top: -32px; width: 450px; height: {PASY + 65}px; opacity: 0; }}
.vu .vise, .choix:hover .vise {{ opacity: 1; }}
.rune {{ position: relative; width: 42px; height: 42px; flex: none; }}
.rune .b {{ position: absolute; left: 0; top: 0; opacity: 0; filter: drop-shadow(0 0 6px {VIOLET}); }}
.vu .b, .choix:hover .b {{ opacity: 1; }}
.vu .a, .choix:hover .a {{ opacity: 0; }}
.choix div {{ position: relative; }}
.choix .doux {{ display: block; margin: 0 0 4px 2px; }}
.vu .doux, .choix:hover .doux {{ color: #FFFFFF; }}
"""
    ch = ""
    for i, x in enumerate(ENTREES):
        ch += (f'<a class="choix{" vu" if i == 1 else ""}" style="top: {GY + i * PASY}px"><img class="vise" src="vise.png"><span class="rune">{svg_rune(x["glyphe"], 42, CYAN, .8, "a")}{svg_rune(x["glyphe"], 42, "#FFFFFF", 1.1, "b")}</span>'
               f'<div>{svg_titre(x["titre"], 13, BLANC, .9)}<span class="doux">{e(x["texte"])}</span></div></a>\n')
    return page(TITRE, css, f"""<img class="fond" src="fond-c.png">
<div style="position: absolute; left: 0; right: 0; top: 32px; display: flex; flex-direction: column; align-items: center">{grave(TITRE, 32)}<span class="doux" style="margin-top: -1px">{e(SOUS_TITRE)}</span></div>
{ch}{SORTIE}""")


def wiki():
    css = CSS + f""".cat {{ position: absolute; left: 62px; display: flex; align-items: center; gap: 16px; height: 60px; font-size: 18px; }}
.ici {{ color: #FFFFFF; font-weight: 600; text-shadow: 0 0 10px {CYAN}; }}
.corps {{ position: absolute; left: 410px; top: 66px; width: 528px; height: 444px; }}
.barres {{ display: flex; align-items: flex-end; gap: 12px; height: 164px; margin-top: 8px; border-bottom: 1px solid {VIOLET}; }}
.col {{ width: 55px; text-align: center; }}
.barre {{ margin: 4px 10px 0; background: linear-gradient(#C8F9FF, {CYAN} 18%, {VIOLET} 80%, rgba(164, 92, 255, .35)); clip-path: polygon(0 9px, 45% 0, 100% 13px, 100% 100%, 0 100%); }}
.pieds {{ display: flex; gap: 12px; margin-top: 4px; }}
.pieds span {{ width: 55px; text-align: center; }}
.pied {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; gap: 12px; }}
"""
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    barres = "".join(f'<div class="col">{x}&nbsp;%<div class="barre" style="height: {round(132 * x / max(v))}px"></div></div>' if x else '<div class="col doux">0&nbsp;%</div>' for x in v)
    cats = ""
    for i, c in enumerate(CATEGORIES):
        ici = c["glyphe"] == "minerai"
        cats += f'<a class="cat{" ici" if ici else ""}" style="top: {150 + i * 68}px"><span class="{"lueur" if ici else ""}">{svg_rune(c["glyphe"], 38, "#FFFFFF" if ici else "#8E79C6", 1 if ici else .75)}</span>{e(c["nom"])}</a>\n'
    return page("Fer", css, f"""<img class="fond" src="fond-wiki.png">
<div style="position: absolute; left: 60px; top: 74px">{grave("Wiki", 32)}</div>
{cats}<div class="corps"><div style="display: flex; align-items: center; gap: 18px"><img src="o-iron_ore.png" style="width: 68px; height: 68px">{grave("Fer", 32)}</div>
<p style="margin-top: 2px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 14px">Chance par bloc, selon le niveau du générateur</h3>
<div class="barres">{barres}</div><div class="pieds doux">{"".join(f"<span>{n}</span>" for n in range(1, 9))}</div>
<p style="margin-top: 10px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a class="bouton">Tous les minerais</a><a class="bouton" style="margin-left: auto">← Cuivre</a><a class="bouton">Redstone →</a></div></div>
{SORTIE}""")


def ameliorations():
    css = CSS + f""".corps {{ position: absolute; left: 560px; top: 64px; width: 396px; height: 446px; }}
.l {{ display: flex; align-items: center; gap: 12px; height: 33px; }}
.l img {{ width: 26px; height: 26px; }}
.l span {{ flex: 1; }}
.l b {{ font-size: 18px; color: {CYAN}; width: 30px; text-align: right; }}
.blocs {{ display: flex; gap: 6px; margin-top: 6px; }}
.blocs div {{ width: 51px; height: 60px; text-align: center; background: rgba(6, 3, 12, .62); clip-path: polygon(6px 0, 100% 0, 100% 90%, 90% 100%, 0 100%, 0 10%); }}
.blocs img {{ width: 28px; height: 28px; margin: 6px auto 1px; }}
.prix {{ display: flex; justify-content: space-between; }}
.bas {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; gap: 12px; }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div><img src="o-{m.lower()}.png">{t}</div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else " <i style=color:#C9A6FF>nouveau</i>"}</span><i class="doux" style="font-style: normal">{f"{a} →" if a else ""}</i><b>{b}</b></div>' for m, a, b in gains(NIVEAU))
    return page("Améliorations", css, f"""<img class="fond" src="fond-niveaux.png">
<div style="position: absolute; left: 40px; top: 62px">{grave("Générateur", 26)}<span class="cyan" style="display: block; font-size: 18px; font-weight: 600; margin: 4px 0 0 4px; text-shadow: 0 1px 3px #000">Niveau {NIVEAU}</span></div>
<div class="corps"><h3>Maintenant, sur 100 blocs</h3><div class="blocs">{ici}</div>
<h3 style="margin: 16px 0 4px">Au niveau {NIVEAU + 1}</h3>{g}
<div class="prix" style="margin-top: 14px; font-size: 17px"><span>Prix</span><b>${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix doux"><span>Ton argent</span><span>${milliers(ARGENT)}</span></div>
<div class="bas"><a class="bouton">Retour</a><a class="bouton principal" style="flex: 1">Améliorer</a></div></div>
{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
def coffre_fond(l, h, lignes, quoi):
    im = facettes(l, h, 34, 6, clair="#33264F")
    coupe = (lignes * 18 + 17) * 2 + 4
    d = ImageDraw.Draw(im)
    if quoi != "menus":
        with Calque(im) as c:
            c.rectangle((10, 10, l - 11, coupe - 2), fill=rgb("#0A0714", 130))
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb("#030106"), width=2)
    d.rectangle((2, 2, l - 3, h - 3), outline=rgb("#7F6BB5"))
    d.rectangle((3, 3, l - 3, h - 3), outline=rgb("#1A122C"))
    t, fin = Traits(l, h, 4), Traits(l, h, 4)
    if quoi == "menus":                                     # la stele se dresse au milieu du coffre, ses six runes sur une colonne
        x = l / 2
        pts = [(x - 44, 40), (x - 28, 26), (x + 20, 30), (x + 40, 24), (x + 46, 90), (x + 42, 180), (x + 48, coupe - 12), (x + 10, coupe - 4), (x - 26, coupe - 10), (x - 46, coupe - 6), (x - 42, 140)]
        m = polygone(l, h, pts, 4)
        im.alpha_composite(lueur(m, ((24, .75), (9, .5)), NOIR, .8))
        f = Image.blend(facettes(l, h, 40, 9, "#100A1E", "#54427F"), polie(l, h, 4), .35)
        f.putalpha(m)
        f.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 2, 2)), "#D8CCFF", .8))
        f.putalpha(m)
        im.alpha_composite(f)
        for etapes, g in ((((x + 40, 24), (x + 30, 60), (x + 46, 120)), 3), (((x - 46, coupe - 6), (x - 30, coupe - 40), (x - 42, coupe - 80)), 8), (((x + 48, coupe - 12), (x + 30, coupe - 34), (x + 43, coupe - 62)), 5)):
            fissure(t, etapes, 2.6, g, 2, 11, 4)
        for i in range(1, 6):
            y = (17 + 18 * i) * 2
            fissure(fin, ((x, y), (x - 30, y + 1)), 1.2, i, 0, 9, 2, 190)
            fissure(fin, ((x, y), (x + 30, y - 1)), 1.2, i + 9, 0, 9, 2, 190)
        for i in range(6):
            for s_ in (-1, 1):
                fin.rune(RUNES[(i * 4 + s_ + 5) % 21], x + s_ * 92, 52 + i * 36, 13, 1.5, 130)
    else:
        for etapes, g in ((((l - 4, 40), (l - 14, 70), (l - 8, 110)), 3), (((4, coupe - 6), (12, coupe - 50), (6, coupe - 90)), 8)):
            fissure(t, etapes, 2.6, g, 1, 11, 3)
    fissure(t, ((6, coupe), (l / 2, coupe + 2), (l - 6, coupe)), 2.2, 31, 0, 13, 2)
    im.alpha_composite(lueur(fin.masque(), ((3, .5),), "#9C8AD8", .9))
    im.alpha_composite(lueur(t.masque(), ((9, .9), (3, 1.2), (1, 1.2))))
    return im


def coffre_case(im, x, y, genre):
    with Calque(im) as d:
        d.polygon(((x + 5, y + 1), (x + 34, y + 1), (x + 34, y + 30), (x + 30, y + 34), (x + 1, y + 34), (x + 1, y + 5)), fill=rgb("#040208", 190), outline=rgb("#6A55A0", 130 if genre == "sac" else 220))


def coffre_icone(x):
    t = Traits(32, 32, 8)
    if x:
        t.rune(x["glyphe"], 16, 16, 21, 2.7)
        return lueur(t.masque(), ((4, .9), (1.2, 1.1)), "#D9FBFF")
    t.ligne(((10, 10), (22, 22)), 3)
    t.ligne(((22, 10), (10, 22)), 3)
    return lueur(t.masque(), ((4, .9), (1.2, 1.1)), "#FFE3F2", 1, "#FF5C9A", "#FF5C9A")


def coffre_niveau(n, etat):
    """Petite stele : chiffre allume, eteint, ou pierre ouverte pour le niveau actuel."""
    m = polygone(32, 32, [(5, 8), (15, 1), (27, 7), (28, 27), (17, 31), (4, 26)], 8)
    f = teintes(32, 32) if etat == "actuel" else facettes(32, 32, 11, n, "#140D24", "#5A4786" if etat == "passe" else "#33274F")
    f.putalpha(m)
    f.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 1, 1)), "#E6DCFF", .9))
    f.putalpha(m)
    t = Traits(32, 32, 8)
    t.texte(str(n), 16, 10, 12, 2.3)
    if etat == "actuel":
        f.alpha_composite(teindre(t.masque(), NOIR))
    elif etat == "passe":
        f.alpha_composite(lueur(t.masque(), ((3, .9), (1, 1)), BLANC))
    else:
        f.alpha_composite(teindre(t.masque(), "#8E7BC0"))
    return f


def coffre_bouton(im, x, y, l, h, t, principal):
    g = Image.linear_gradient("L").rotate(90).resize((l, h))
    b = (degrade(g, CYAN, "#C29BFF") if principal else degrade(g, "#3F3064", "#2A1F45")).convert("RGBA")
    m = polygone(l, h, [(8, 2), (l - 2, 2), (l - 2, h - 9), (l - 9, h - 2), (2, h - 2), (2, 8)], 4)
    b.putalpha(m)
    b.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 2, 2)), "#FFFFFF", .7))
    b.putalpha(m)
    im.alpha_composite(b, (x, y))
    ImageDraw.Draw(im).text((x + l / 2, y + h / 2 + 1), t, font=police_mc(16), fill=rgb(NOIR if principal else BLANC), anchor="mm")


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 6, "places": tuple((4, i) for i in range(6)), "fermer": (8, 5),
                   "icone": coffre_icone, "niveau": coffre_niveau, "titre": BLANC, "texte": CYAN, "inventaire": DOUX, "bulle": CYAN}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#0B0716", .76)
