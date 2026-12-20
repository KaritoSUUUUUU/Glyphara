"""Style A, Grimoire : un livre ancien ouvert. Parchemin, encre, or, lettrines enluminees."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFilter, ImageOps

from charte import police as police_mc
from commun import DESIGN, H, W, Calque, Traits, assombrir, bruit, degrade, e, ombre, page, police, polygone, rgb, rune, svg_rune, teindre
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux

ENCRE, SEPIA, ROUGE, OR, VERT, BLEU, VIOLET, CREME = "#2A1A10", "#6B4A2B", "#9E2B1C", "#C8962E", "#2F6B52", "#25467A", "#5A3570", "#F7EBC8"
CHAMPS = {"ile": VERT, "ameliorations": ROUGE, "tutoriel": BLEU, "wiki": VIOLET, "regles": "#7A4A16", "affichage-coffre": "#3C4A4E", "affichage-page": "#3C4A4E"}
ROMAIN = ("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")


# ------------------------------------------------------------------ le livre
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


def or_(l, h, graine=3):
    """Plaque de metal dore."""
    b = bruit(l, h, (60, 8), graine)
    im = degrade(b, "#8A5A14", "#F0CC6A").convert("RGBA")
    return im


def rinceau(im, x, y0, y1, sens, graine):
    """Bordure vegetale de marge : une tige qui ondule, une volute a chaque ventre, des points d'or."""
    r = random.Random(graine)
    tige, volute, feuille, point = (Traits(W, H, 2) for _ in range(4))
    n = max(2, round((y1 - y0) / 92))
    pas, amp = (y1 - y0) / n, 11
    f = lambda y: x + amp * math.sin((y - y0) / pas * math.pi)
    tige.ligne([(f(y), y) for y in range(int(y0), int(y1) + 1, 6)], 3.2)
    for i in range(n):
        s = 1 if i % 2 == 0 else -1
        cx, cy = x + s * 3, y0 + pas * (i + .5)
        pts = []
        for k in range(46):
            a, ray = k / 45 * 3.4 * math.pi, 25 * (1 - k / 52)
            pts.append((cx - s * ray * math.cos(a) * .9, cy + ray * math.sin(a)))
        volute.ligne(pts, 2.6)
        volute.disque(*pts[-1], 4.6)
        for da in (.6, 1.9, 3.1):
            px, py = cx - s * 25 * math.cos(da) * .9, cy + 25 * math.sin(da)
            feuille.ligne([(px, py), (px - s * 9 * math.cos(da), py + 9 * math.sin(da))], 6.5)
        for _ in range(2):
            point.disque(x + r.uniform(-30, 30), cy + r.uniform(-pas / 2, pas / 2), r.uniform(2.2, 3.8))
    for t, c, v in ((tige, VERT, .8), (feuille, VERT, .72), (volute, ROUGE, .8), (point, OR, 1)):
        im.alpha_composite(teindre(t.masque(), c, v))


def livre():
    im = Image.new("RGBA", (W, H))
    # couverture de cuir
    c = Image.new("L", (W, H))
    ImageDraw.Draw(c).rounded_rectangle((76, 72, 1972, 1084), 26, fill=255)
    cuir = degrade(bruit(W, H, (90, 14, 4), 5), "#2A140C", "#5C3220").convert("RGBA")
    cuir.putalpha(c)
    b = ImageChops.subtract(c, ImageChops.offset(c, 4, 5))
    cuir.alpha_composite(teindre(b, "#A8694A", .55))
    im.alpha_composite(ombre(cuir, 26, 0, 16, .75))
    # coins dores, ciseles d'une rune
    for cx, cy in ((76, 72), (1972, 72), (76, 1084), (1972, 1084)):
        sx, sy = (1 if cx < 1000 else -1), (1 if cy < 500 else -1)
        m = polygone(W, H, [(cx, cy), (cx + sx * 150, cy), (cx + sx * 118, cy + sy * 30), (cx + sx * 30, cy + sy * 118), (cx, cy + sy * 150)], 1)
        m = ImageChops.multiply(m.filter(ImageFilter.GaussianBlur(.8)), c)
        p = or_(W, H)
        p.putalpha(m)
        p.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, 3, 3)), "#FFF1B8", .8))
        p.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, -3, -3)), "#4A2E08", .8))
        im.alpha_composite(p)
    # tranche : les feuilles du dessous
    for i in range(7, 0, -1):
        for cote in (-1, 1):
            f = Image.new("RGBA", (W, H), rgb("#B79A66" if i % 2 else "#E2CFA0"))
            f.putalpha(polygone(W, H, contour(cote, i * 3), 1))
            im.alpha_composite(f)
    # les deux pages
    m = ImageChops.lighter(polygone(W, H, contour(-1), 2), polygone(W, H, contour(1), 2))
    p = degrade(bruit(W, H, (420, 120, 30, 5, 2), 11), "#D6BE8A", "#F4E9CB").convert("RGBA")
    p.putalpha(m)
    bord = ImageChops.invert(m.filter(ImageFilter.GaussianBlur(46)))
    p = assombrir(p, ImageChops.multiply(bord, bruit(W, H, (160, 40, 9), 21)), "#7A4A1E", 1.5)
    taches = bruit(W, H, (300, 70), 34).point(lambda v: max(0, v - 178) * 2)
    p = assombrir(p, taches, "#A67A42", .55)
    g = Image.new("L", (W, 1))
    for x in range(W):
        d = abs(x - 1024)
        g.putpixel((x, 0), int(min(235, 225 * math.exp(-d / 26) + 95 * math.exp(-d / 110))))
    p = assombrir(p, g.resize((W, H)), "#3B2312", .95)
    for x in range(W):                                      # le papier bombe prend la lumiere
        g.putpixel((x, 0), int(70 * math.exp(-((abs(x - 1024) - 300) / 170) ** 2)))
    p = assombrir(p, g.resize((W, H)), "#FFFBEC", .9)
    im.alpha_composite(p)
    rinceau(im, 154, 190, 966, 1, 4)
    rinceau(im, 1894, 190, 966, -1, 9)
    return im


def ruban(im, x, y0, y1, couleur="#8E2418"):
    """Signet de soie qui depasse du livre."""
    pts = [(x - 17, y0), (x + 17, y0), (x + 19, y1), (x, y1 - 20), (x - 19, y1)]
    r = Image.new("RGBA", (W, H), rgb(couleur))
    r.putalpha(polygone(W, H, pts, 2))
    for dx, c in ((-11, "#C2503F"), (12, "#5E130C")):
        t = Traits(W, H, 1)
        t.ligne([(x + dx, y0), (x + dx * 1.15, y1 - 14)], 4)
        r.alpha_composite(teindre(ImageChops.multiply(t.masque(), r.getchannel("A")), c, .6))
    im.alpha_composite(ombre(r, 5, 3, 3, .5))


def fondu(nom="fond-a"):
    im = livre()
    ruban(im, 1250, 1046, 1122)
    return {nom: im}


# ------------------------------------------------------------------ enluminures
def lettrine(lettre, glyphe, champ, cote):
    """Initiale enluminee : cadre d'or, champ de couleur seme de la rune du chapitre, lettre claire cernee d'encre."""
    c = cote * 6
    im = or_(c, c, 7)
    d = ImageDraw.Draw(im)
    u = c / 56
    d.rectangle((0, 0, c - 1, c - 1), outline=rgb(ENCRE), width=round(1.2 * u))
    a, b = round(4 * u), round(52 * u)
    f = degrade(bruit(b - a, b - a, (c // 4, c // 20), 8), champ, champ).convert("RGBA")
    f = Image.blend(f, degrade(bruit(b - a, b - a, (c // 3, c // 12), 5), "#000000", "#FFFFFF").convert("RGBA"), .12)
    t = Traits(b - a, b - a, 1)
    pas = 12.4 * u
    for j in range(-1, 5):                                  # semis de runes, en losange
        for i in range(-1, 5):
            t.rune(glyphe, (i + (j % 2) / 2 + .35) * pas, (j + .35) * pas * .92, 7 * u, 1 * u)
    f.alpha_composite(teindre(t.masque(), OR, .42))
    im.paste(f, (a, a))
    d.rectangle((a, a, b, b), outline=rgb(ENCRE), width=round(1.1 * u))
    for x in (a, b):                                        # cabochons aux angles
        for y in (a, b):
            d.ellipse((x - 3 * u, y - 3 * u, x + 3 * u, y + 3 * u), fill=rgb(ENCRE))
            d.ellipse((x - 2 * u, y - 2 * u, x + 2 * u, y + 2 * u), fill=rgb("#F3D57C"))
    p = police("SourceSerif4-Bold", round(50 * u))
    x0, y0, x1, y1 = d.textbbox((0, 0), lettre, font=p)
    k = min(1, 42 * u / (x1 - x0))
    p = police("SourceSerif4-Bold", round(50 * u * k))
    x0, y0, x1, y1 = d.textbbox((0, 0), lettre, font=p)
    ou = ((c - x1 - x0) / 2, (c - y1 - y0) / 2)
    d.text((ou[0] + 1.5 * u, ou[1] + 1.8 * u), lettre, font=p, fill=rgb("#120A06", 255), stroke_width=round(1.8 * u), stroke_fill=rgb("#120A06"))
    d.text(ou, lettre, font=p, fill=rgb(CREME), stroke_width=round(1.3 * u), stroke_fill=rgb(ENCRE))
    return im.resize((cote * 2, cote * 2), Image.LANCZOS)


def gravure(source, l, h):
    """Une image du jeu refaite a la plume : contours, hachures croisees selon l'ombre, lavis leger."""
    s = Image.open(source).convert("RGBA")
    s = s.crop(s.getbbox())
    k = min(l / s.width, h / s.height)
    s = s.resize((round(s.width * k), round(s.height * k)), Image.LANCZOS)
    a = s.getchannel("A")
    g = ImageOps.autocontrast(Image.composite(s.convert("L"), Image.new("L", s.size, 255), a), 1)
    lisse = g.filter(ImageFilter.GaussianBlur(1.4))
    bord = ImageOps.autocontrast(lisse.filter(ImageFilter.FIND_EDGES)).point(lambda v: min(255, max(0, v - 22) * 4))
    trait = bord
    for seuil, pente, pas in ((150, 1, 6), (105, -1, 6), (62, 1, 4)):
        t = Image.new("L", s.size)
        d = ImageDraw.Draw(t)
        for x in range(-s.height, s.width + s.height, pas):
            d.line((x, 0, x + pente * s.height, s.height), fill=205, width=1 if pas > 4 else 2)
        ou = lisse.point(lambda v, q=seuil: 255 if v < q else 0)
        trait = ImageChops.lighter(trait, ImageChops.multiply(t, ou))
    trait = ImageChops.multiply(trait, a)
    silhouette = ImageChops.subtract(a.filter(ImageFilter.MaxFilter(5)), a.filter(ImageFilter.MinFilter(3)))
    lavis = ImageEnhance.Color(s).enhance(.75)
    lavis.putalpha(a.point(lambda v: v * 46 // 100))
    r = Image.new("RGBA", s.size)
    r.alpha_composite(lavis)
    r.alpha_composite(teindre(ImageChops.lighter(trait, silhouette), ENCRE, .88))
    return r


def filet(l):
    """Filet horizontal : deux traits et un losange."""
    t = Traits(l * 2, 24, 3)
    m = l
    t.ligne([(8, 12), (m - 30, 12)], 2)
    t.ligne([(m + 30, 12), (l * 2 - 8, 12)], 2)
    for dx in (-18, 18):
        t.disque(m + dx, 12, 3)
    t.ligne([(m, 3), (m + 9, 12), (m, 21), (m - 9, 12), (m, 3)], 3)
    return teindre(t.masque(), ROUGE, .9)


def cachet(texte, etat, cote):
    """Sceau de cire : atteint (rouge), actuel (or), futur (cercle a l'encre)."""
    c = cote * 4
    if etat == "futur":
        t = Traits(c, c, 1)
        t.cercle(c / 2, c / 2, c * .38, c * .022)
        t.cercle(c / 2, c / 2, c * .32, c * .01)
        im = teindre(t.masque(), SEPIA, .75)
    else:
        r, pts = random.Random(len(texte) * 7 + ord(texte[0])), []
        for i in range(40):
            a = i / 40 * 2 * math.pi
            q = c * (.43 + .03 * math.sin(3 * a + r.random()) + .012 * r.random())
            pts.append((c / 2 + q * math.cos(a), c / 2 + q * math.sin(a)))
        m = polygone(c, c, pts, 2)
        base = or_(c, c, 5) if etat == "actuel" else degrade(bruit(c, c, (c // 3, c // 9), 6), "#7A1710", "#B4321F").convert("RGBA")
        base.putalpha(m)
        clair, sombre = ("#FFF3C4", "#6A4208") if etat == "actuel" else ("#E98A74", "#4A0A06")
        for dx, coul in ((c // 45, clair), (-c // 45, sombre)):
            base.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, dx, dx)), coul, .7))
        t = Traits(c, c, 1)
        t.cercle(c / 2, c / 2, c * .34, c * .025)
        base.alpha_composite(teindre(ImageChops.offset(t.masque(), c // 90, c // 90), clair, .6))
        base.alpha_composite(teindre(t.masque(), sombre, .8))
        im = ombre(base, c / 40, c // 60, c // 45, .55)
    d = ImageDraw.Draw(im)
    p = police("SourceSerif4-Bold", round(c * .36))
    p = police("SourceSerif4-Bold", round(c * .36 * min(1, c * .52 / d.textlength(texte, font=p))))
    x0, y0, x1, y1 = d.textbbox((0, 0), texte, font=p)
    ou = ((c - x1 - x0) / 2, (c - y1 - y0) / 2)
    if etat != "futur":
        d.text((ou[0] + c / 70, ou[1] + c / 70), texte, font=p, fill=rgb("#FFF0B0" if etat == "actuel" else "#E08A76"))
    d.text(ou, texte, font=p, fill=rgb({"passe": "#3A0705", "actuel": "#3E2503", "futur": SEPIA}[etat]))
    return im.resize((cote * 2, cote * 2), Image.LANCZOS)


def images():
    r = fondu()
    for x in ENTREES:
        r["l-" + x["action"]] = lettrine(x["titre"][0], x["glyphe"], CHAMPS[x["action"]], 52)
    for c, champ in zip(CATEGORIES, (VERT, ROUGE, "#7A4A16", BLEU, "#3C4A4E")):
        r["c-" + c["glyphe"]] = lettrine(c["nom"][0], c["glyphe"], champ, 38)
    r["g-titre"] = lettrine("G", "glyphara", ROUGE, 88)
    r["f-titre"] = lettrine("F", "minerai", "#7A4A16", 76)
    r["a-titre"] = lettrine("G", "generateur", ROUGE, 64)
    r["gravure"] = gravure(DESIGN / "iles/build-prairie.png", 720, 520)
    r["filet"] = filet(384)
    for n in range(1, 9):
        r[f"s-{n}"] = cachet(ROMAIN[n], "passe" if n < NIVEAU else "actuel" if n == NIVEAU else "futur", 44)
    # surlignage d'un chapitre : lavis d'or qui se perd sur les bords
    m = Image.new("L", (800, 124))
    ImageDraw.Draw(m).rounded_rectangle((22, 14, 778, 110), 40, fill=255)
    m = ImageChops.multiply(m.filter(ImageFilter.GaussianBlur(11)), bruit(800, 124, (90, 20), 3).point(lambda v: 150 + v * 105 // 255))
    r["survol"] = teindre(m, "#E0A42E", .62)
    return r


# ------------------------------------------------------------------ pages
CSS = f"""body {{ font-family: "Source Serif 4", serif; font-size: 17px; line-height: 22px; color: {ENCRE}; }}
.g, .d {{ position: absolute; top: 74px; width: 384px; height: 434px; }}
.g {{ left: 106px; }}
.d {{ left: 536px; }}
h1 {{ font-size: 50px; line-height: 50px; font-weight: 700; letter-spacing: -0.5px; }}
h2 {{ font-size: 30px; line-height: 34px; font-weight: 700; }}
h3 {{ font-size: 17px; line-height: 22px; font-weight: 700; color: {ROUGE}; }}
i, .doux {{ font-style: italic; color: {SEPIA}; }}
.tete {{ display: flex; align-items: center; gap: 14px; }}
.filet {{ width: 384px; height: 12px; }}
.centre {{ text-align: center; }}
.quitter {{ position: absolute; right: 64px; top: 5px; height: 31px; display: flex; align-items: center; gap: 9px; padding: 0 8px 0 14px; font-size: 16px; color: {CREME};
  background: linear-gradient(#A63626, #7E1C12); border: 1px solid #4A0A06; border-bottom: none; border-radius: 7px 7px 0 0; box-shadow: inset 0 1px 0 #D77560; }}
.touche {{ text-shadow: none; font-size: 14px; line-height: 19px; padding: 0 6px; color: {ENCRE}; background: {CREME}; border-radius: 3px; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 6px; text-align: center; font-size: 16px; color: {CREME}; text-shadow: 0 1px 2px #000, 0 0 6px #000; }}
"""
SORTIE = '<a class="quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'


def menu():
    css = CSS + f""".g .gravure {{ width: 360px; height: 256px; margin: 10px auto 0; object-fit: contain; }}
.ch {{ position: relative; display: flex; align-items: center; gap: 14px; height: 62px; padding: 0 12px 0 4px; }}
.ch .lettrine {{ width: 52px; height: 52px; }}
.ch .survol {{ position: absolute; left: -10px; top: 0; width: 400px; height: 62px; opacity: 0; }}
.ch.vu .survol, .ch:hover .survol {{ opacity: 1; }}
.ch div {{ position: relative; flex: 1; }}
.ch b {{ display: block; font-size: 21px; line-height: 24px; }}
.ch u {{ position: relative; text-decoration: none; font-size: 17px; color: {ROUGE}; font-weight: 700; }}
.ch.vu b, .ch:hover b {{ color: {ROUGE}; }}
"""
    ch = "".join(f'<a class="ch{" vu" if i == 1 else ""}"><img class="survol" src="survol.png"><img class="lettrine" src="l-{x["action"]}.png" style="position: relative"><div><b>{e(x["titre"])}</b>'
                 f'<span class="doux">{e(x["texte"])}</span></div><u>{ROMAIN[i + 1]}</u></a>\n' for i, x in enumerate(ENTREES))
    return page(TITRE, css, f"""<img class="fond" src="fond-a.png">
<div class="g"><div class="tete"><img src="g-titre.png" style="width: 88px; height: 88px"><div><h1 style="margin-left: -4px">lyphara</h1><i>{e(SOUS_TITRE)}</i></div></div>
<img class="gravure" src="gravure.png"><p class="centre doux" style="margin-top: 8px">Fig. 1. Île de départ, dite « Prairie ».</p></div>
<div class="d"><h3 class="centre">Table des chapitres</h3><img class="filet" src="filet.png" style="margin: 4px 0 6px">
{ch}</div>
{SORTIE}""")


def sommaire(actif, courant):
    """Page de gauche du wiki : les categories, puis les fiches de celle qui est ouverte."""
    cat = "".join(f'<a class="cat{" ici" if c["glyphe"] == actif else ""}"><img src="c-{c["glyphe"]}.png"><span>{e(c["nom"])}</span></a>' for c in CATEGORIES)
    noms = "".join(f'<a class="nom{" ici" if m == courant else ""}"><img src="o-{m.lower()}.png">{e(v["nom"])}</a>' for m, v in MINERAIS.items())
    return f'<div class="g"><h2>Wiki</h2><div class="cats">{cat}</div><img class="filet" src="filet.png" style="margin: 8px 0"><h3>Les minerais</h3><div class="noms">{noms}</div></div>'


CSS_WIKI = f""".cats {{ display: flex; flex-wrap: wrap; gap: 8px 10px; margin-top: 10px; }}
.cat {{ display: flex; align-items: center; gap: 11px; width: 185px; height: 42px; font-size: 18px; }}
.cat img {{ width: 38px; height: 38px; }}
.noms {{ display: flex; flex-wrap: wrap; margin-top: 6px; }}
.nom {{ display: flex; align-items: center; gap: 9px; width: 128px; height: 34px; }}
.nom img {{ width: 24px; height: 24px; }}
.ici {{ color: {ROUGE}; font-weight: 700; }}
.barres {{ display: flex; align-items: flex-end; gap: 10px; height: 132px; margin-top: 8px; border-bottom: 2px solid {ENCRE}; }}
.col {{ width: 39px; text-align: center; font-size: 15px; line-height: 20px; }}
.barre {{ border: 1.5px solid {ENCRE}; border-bottom: none; background: repeating-linear-gradient(135deg, rgba(158, 43, 28, .85) 0 2px, rgba(158, 43, 28, .28) 2px 5px); }}
.pieds {{ display: flex; gap: 10px; margin-top: 3px; }}
.pieds span {{ width: 39px; text-align: center; font-size: 15px; color: {SEPIA}; }}
.pied {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; justify-content: space-between; }}
.pied a {{ color: {ROUGE}; font-style: italic; border-bottom: 1px solid {ROUGE}; line-height: 20px; }}
"""


def wiki():
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    barres = "".join(f'<div class="col">{x}&nbsp;%<div class="barre" style="height: {round(104 * x / max(v))}px"></div></div>' if x else '<div class="col doux">0&nbsp;%</div>' for x in v)
    return page("Fer", CSS + CSS_WIKI, f"""<img class="fond" src="fond-a.png">
{sommaire("minerai", "IRON_ORE")}
<div class="d"><div class="tete"><img src="f-titre.png" style="width: 76px; height: 76px"><h1 style="margin-left: -6px">er</h1><img src="o-iron_ore.png" style="width: 56px; height: 56px; margin-left: auto"></div>
<p style="margin-top: 12px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 14px">Chance par bloc, selon le niveau du générateur</h3>
<div class="barres">{barres}</div><div class="pieds">{"".join(f"<span>{ROMAIN[n]}</span>" for n in range(1, 9))}</div>
<p style="margin-top: 12px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a>← Cuivre</a><a>Tous les minerais</a><a>Redstone →</a></div></div>
{SORTIE}""")


def ameliorations():
    css = CSS + f""".sceaux {{ display: flex; gap: 4px; margin-top: 12px; }}
.sceaux img {{ width: 44px; height: 44px; }}
.l {{ display: flex; align-items: center; gap: 12px; height: 31px; border-bottom: 1px dotted {SEPIA}; }}
.l img {{ width: 24px; height: 24px; }}
.l span {{ flex: 1; }}
.l b {{ font-size: 19px; }}
.gain {{ height: 37px; }}
.gain img {{ width: 28px; height: 28px; }}
.gain b {{ color: {VERT}; }}
.prix {{ display: flex; justify-content: space-between; margin-top: 13px; }}
.boutons {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; align-items: center; justify-content: space-between; }}
.acheter {{ display: flex; align-items: center; justify-content: center; width: 224px; height: 50px; font-size: 21px; font-weight: 700; color: {CREME}; background: linear-gradient(#37785D, #1F4F3B);
  border: 2px solid {ENCRE}; border-radius: 4px; box-shadow: inset 0 0 0 2px {OR}, 0 2px 4px rgba(42, 26, 16, .5); }}
.retour {{ white-space: nowrap; color: {ROUGE}; font-style: italic; border-bottom: 1px solid {ROUGE}; line-height: 20px; }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}</span><b>{t}</b></div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l gain"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else " <i>(nouveau)</i>"}</span>{f"{a} →" if a else ""}<b>{b}</b></div>' for m, a, b in gains(NIVEAU))
    return page("Améliorations", css, f"""<img class="fond" src="fond-a.png">
<div class="g"><div class="tete"><img src="a-titre.png" style="width: 64px; height: 64px"><div><h2 style="margin-left: -6px; font-size: 38px; line-height: 40px">énérateur</h2><i>Ton générateur est au niveau {NIVEAU}.</i></div></div>
<div class="sceaux">{"".join(f'<img src="s-{n}.png">' for n in range(1, 9))}</div>
<h3 style="margin: 14px 0 2px">Maintenant, sur 100 blocs</h3>{ici}</div>
<div class="d"><h2 class="centre">Niveau {NIVEAU + 1}</h2><img class="filet" src="filet.png" style="margin: 5px 0 6px"><h3>Ce qui augmente, sur 100 blocs</h3>{g}
<div class="prix"><span>Prix</span><b style="color: {ROUGE}">${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix" style="margin-top: 2px"><span class="doux">Ton argent</span><span class="doux">${milliers(ARGENT)}</span></div>
<div class="boutons"><a class="retour">← Retour</a><a class="acheter">Améliorer</a></div></div>
{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
def coffre_fond(l, h, lignes, quoi):
    """Le livre ouvert, vu de pres : cuir et or autour, deux pages en haut, une feuille pour le sac."""
    im = degrade(bruit(l, h, (30, 6, 2), 5), "#2E160D", "#64382A").convert("RGBA")
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb("#170A05"), width=2)
    d.rectangle((2, 2, l - 3, h - 3), outline=rgb("#8A5336"))
    coupe = (lignes * 18 + 17) * 2 + 3
    papier = degrade(bruit(l, h, (90, 26, 7, 2), 11), "#D9C393", "#F4E9CB").convert("RGBA")
    m = Image.new("L", (l, h))
    dm = ImageDraw.Draw(m)
    dm.rectangle((8, 8, l - 9, coupe), fill=255)
    dm.rectangle((8, coupe + 6, l - 9, h - 9), fill=255)
    for k in (3, 2, 1):                                     # tranche des pages
        o = ImageChops.offset(m, 0, k)
        im.paste(Image.new("RGBA", (l, h), rgb("#B79A66" if k % 2 else "#E6D5A8")), (0, 0), ImageChops.subtract(o, m))
    papier = assombrir(papier, ImageChops.invert(m.filter(ImageFilter.GaussianBlur(9))), "#7A4A1E", .9)
    g = Image.new("L", (l, 1))
    for x in range(l):
        v = abs(x - l / 2 + .5)
        g.putpixel((x, 0), int(min(220, 190 * math.exp(-v / 5) + 70 * math.exp(-v / 22))))
    if quoi == "menus":
        pli = g.resize((l, h))
        ImageDraw.Draw(pli).rectangle((0, coupe + 1, l, h), fill=0)
        papier = assombrir(papier, pli, "#3B2312", .9)
    im.paste(papier, (0, 0), m)
    for x, y in ((0, 0), (l - 1, 0), (0, h - 1), (l - 1, h - 1)):           # coins d'or
        sx, sy = (1 if not x else -1), (1 if not y else -1)
        d.polygon(((x, y), (x + sx * 27, y), (x, y + sy * 27)), fill=rgb("#5A3A0C"))
        d.polygon(((x + sx, y + sy), (x + sx * 24, y + sy), (x + sx, y + sy * 24)), fill=rgb("#E0B650"))
        d.polygon(((x + sx * 4, y + sy * 4), (x + sx * 15, y + sy * 4), (x + sx * 4, y + sy * 15)), fill=rgb("#B4832A"))
    if quoi == "menus":                                     # filets et volutes autour des six chapitres
        t = Traits(l, h, 4)
        for x0 in (22, l / 2 + 14):
            x1 = x0 + l / 2 - 36
            t.ligne(((x0, 36), (x1, 36)), 1)
            t.ligne(((x0, coupe - 8), (x1, coupe - 8)), 1)
            c = (x0 + x1) / 2
            t.ligne(((c, 32), (c + 4, 36), (c, 40), (c - 4, 36), (c, 32)), 1.4)
        im.alpha_composite(teindre(t.masque(), ROUGE, .75))
    return im


def coffre_case(im, x, y, genre):
    with Calque(im) as d:
        d.rectangle((x + 1, y + 1, x + 34, y + 34), fill=rgb("#8A5E2E", 58 if genre == "sac" else 84), outline=rgb(SEPIA, 190))
        d.line((x + 2, y + 33, x + 2, y + 2, x + 33, y + 2), fill=rgb("#3B2312", 110))


def petite(lettre, champ, cote=32):
    """Lettrine de 16 pixels : cadre d'or, champ uni, lettre. Le semis de runes ne se verrait pas."""
    im = or_(cote, cote, 7)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 31, 31), outline=rgb(ENCRE))
    d.rectangle((4, 4, 27, 27), fill=rgb(champ), outline=rgb(ENCRE))
    t = Image.new("RGBA", (160, 160))
    dt, p = ImageDraw.Draw(t), police("SourceSerif4-Bold", 112)
    if lettre == "×":
        dt.line((48, 48, 112, 112), fill=rgb(CREME), width=17)
        dt.line((112, 48, 48, 112), fill=rgb(CREME), width=17)
    else:
        a, b, c, e_ = dt.textbbox((0, 0), lettre, font=p)
        dt.text(((160 - a - c) / 2, (160 - b - e_) / 2), lettre, font=p, fill=rgb(CREME), stroke_width=7, stroke_fill=rgb(ENCRE))
    im.alpha_composite(t.resize((32, 32), Image.LANCZOS))
    return im


def coffre_bouton(im, x, y, l, h, t, principal):
    d = ImageDraw.Draw(im)
    a, b, c = (VERT, "#4E9A7B", "#173B2C") if principal else ("#7E1C12", "#C2503F", "#4A0A06")
    d.rectangle((x + 1, y + 1, x + l - 2, y + h - 2), fill=rgb(ENCRE))
    d.rectangle((x + 3, y + 3, x + l - 4, y + h - 4), fill=rgb(c))
    d.rectangle((x + 3, y + 3, x + l - 6, y + h - 6), fill=rgb(b))
    d.rectangle((x + 5, y + 5, x + l - 6, y + h - 6), fill=rgb(a))
    d.rectangle((x + 7, y + 7, x + l - 8, y + h - 8), outline=rgb(OR))
    d.text((x + l / 2, y + h / 2 + 1), t, font=police_mc(16), fill=rgb(CREME), anchor="mm")


def coffres():
    from coffre import coffres as monter
    # trois chapitres par page, en triangle
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 4, "places": ((1, 1), (3, 1), (2, 2), (5, 1), (7, 1), (6, 2)), "fermer": (8, 3),
                   "icone": lambda x: petite(x["titre"][0], CHAMPS[x["action"]]) if x else petite("×", "#7E1C12"),
                   "niveau": lambda n, etat: cachet(ROMAIN[n], etat, 16), "titre": ENCRE, "texte": ROUGE, "inventaire": SEPIA, "bulle": "#F0C35A"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#120B06", .62)
