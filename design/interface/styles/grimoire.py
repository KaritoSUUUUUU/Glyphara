"""Style A, Grimoire enlumine : un manuscrit ouvert. Onciale, or, miniature peinte, bordures a feuilles et un golem dans la marge."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from charte import police as police_mc
from commun import H, W, Calque, Traits, assombrir, bruit, degrade, e, ombre, page, police, polygone, rgb, svg_rune, teindre
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux
from livre import ENCRE, INITIALES, ROMAIN, RUNES, Plume, chiffres, classe_entree, coin, faces, fonte, golem, livre, metal, pages, peinte, pol, ruban

SEPIA, ROUGE, OR, VERT, BLEU, VIOLET, CREME = "#6B4A2B", "#9E2B1C", "#C8962E", "#2F6B52", "#25467A", "#5A3570", "#F7EBC8"
CHAMPS = {"ile": VERT, "ameliorations": ROUGE, "tutoriel": BLEU, "wiki": VIOLET, "regles": "#8A4F14", "affichage-coffre": "#37504F", "affichage-page": "#37504F"}


def plume(l, h, k=3):
    return Plume(l, h, {"or": metal(l, h, 4, "#B07C22", "#F6D77C"), "vert": VERT, "rouge": "#B23A28", "bleu": "#2F5592"}, k)


# ------------------------------------------------------------------ bordures
def barre(p, a, b, graine=0):
    """Baguette d'or, de bleu et de rouge, perlee de blanc."""
    long, (dx, dy) = math.dist(a, b), ((b[0] - a[0]) / math.dist(a, b), (b[1] - a[1]) / math.dist(a, b))
    q = lambda d: (a[0] + dx * d, a[1] + dy * d)
    p.ligne((a, b), 13, "or")
    n = max(2, round(long / 78))
    for i in range(n):
        d0, d1 = (i + .16) * long / n, (i + .84) * long / n
        c = ("bleu", "rouge")[(i + graine) % 2]
        p.ligne((q(d0), q(d1)), 6, c)
    for i in range(n + 1):
        p.disque(*q(i * long / n), 8, "or")


def perles(im, a, b):
    long = math.dist(a, b)
    t, n = Traits(W, H, 2), round(long / 78)
    for i in range(n):
        for j in range(1, 6):
            u = (i + .16 + .68 * j / 6) / n
            t.disque(a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, 1.5)
    im.alpha_composite(teindre(t.masque(), "#FFFFFF", .85))


def bordure(im, gauche):
    """Page de gauche : baguette en L, le golem assis au bout. Page de droite : la baguette seule, au bord."""
    p = plume(W, H, 2)
    x, s = (190, -1) if gauche else (1866, 1)
    y0, y1 = 150, 1004
    barres = [((x, y0), (x, y1))] + ([((x, y1), (880, y1))] if gauche else [])
    n = 7
    for i in range(n):
        y = y0 + 40 + i * (y1 - y0 - 80) / (n - 1)
        a, sens = (1.12, -1) if i % 2 else (-1.12, 1)
        p.vrille(x, y, a if s > 0 else math.pi - a, 132 if i % 3 else 118, sens * s, "vert", ("or", "rouge", "or", "bleu"), 5.6, 24, .032)
    for i, b in enumerate(barres):
        barre(p, *b, i)
    r = random.Random(3 if gauche else 8)
    for _ in range(26):                                     # bezants d'or dans les vides
        px, py = x + s * r.uniform(16, 70), r.uniform(y0, y1 - 20)
        p.disque(px, py, r.uniform(1.8, 3), "or")
    c = Image.new("RGBA", (W, H))
    p.poser(c)
    c.putalpha(ImageChops.multiply(c.getchannel("A"), pages().filter(ImageFilter.MinFilter(9))))      # rien ne deborde du papier
    im.alpha_composite(c)
    for b in barres:
        perles(im, *b)


def fond():
    im = livre(ferrure=coin(168))
    bordure(im, True)
    bordure(im, False)
    g = golem(104)
    im.alpha_composite(g, (782, 1012 - round(g.height * .86)))
    ruban(im, 1250, 1046, 1122)
    return im


# ------------------------------------------------------------------ enluminures
def lettrine(lettre, glyphe, champ, cote):
    """Initiale d'or sur champ de couleur, semee de la rune du chapitre et de filigranes blancs."""
    c = cote * 6
    im = metal(c, c, 7, "#A8741E", "#F8DC86")
    d = ImageDraw.Draw(im)
    u = c / 56
    d.rectangle((0, 0, c - 1, c - 1), outline=rgb(ENCRE), width=round(1.3 * u))
    a, b = round(4.4 * u), round(51.6 * u)
    n = b - a
    f = Image.blend(Image.new("RGBA", (n, n), rgb(champ)), degrade(bruit(n, n, (c // 3, c // 12), 5), "#000000", "#FFFFFF").convert("RGBA"), .13)
    t = Traits(n, n, 1)
    pas = 12.4 * u
    for j in range(-1, 5):
        for i in range(-1, 5):
            t.rune(glyphe, (i + (j % 2) / 2 + .35) * pas, (j + .35) * pas * .92, 7 * u, u)
    f.alpha_composite(teindre(t.masque(), "#F0C860", .42))
    t = Traits(n, n, 1)
    for sx, sy in ((0, 0), (1, 0), (0, 1), (1, 1)):         # une volute blanche par angle
        cx, cy, r0 = (9 * u if not sx else n - 9 * u), (9 * u if not sy else n - 9 * u), 7 * u
        t.ligne([(cx + (1 - 2 * sx) * -r0 * (1 - k / 34) * math.cos(k / 30 * 9), cy + (1 - 2 * sy) * -r0 * (1 - k / 34) * math.sin(k / 30 * 9)) for k in range(31)], .9 * u)
    f.alpha_composite(teindre(t.masque(), "#FFFFFF", .5))
    im.paste(f, (a, a))
    d.rectangle((a, a, b, b), outline=rgb(ENCRE), width=round(1.1 * u))
    for x in (a, b):
        for y in (a, b):
            d.ellipse((x - 3.4 * u, y - 3.4 * u, x + 3.4 * u, y + 3.4 * u), fill=rgb(ENCRE))
            d.ellipse((x - 2.3 * u, y - 2.3 * u, x + 2.3 * u, y + 2.3 * u), fill=rgb("#FFE49A"))
    p = fonte("UncialAntiqua-Regular", round(47 * u))
    x0, y0, x1, y1 = d.textbbox((0, 0), lettre, font=p)
    k = min(1, 39 * u / (x1 - x0), 39 * u / (y1 - y0))
    p = fonte("UncialAntiqua-Regular", round(47 * u * k))
    x0, y0, x1, y1 = d.textbbox((0, 0), lettre, font=p)
    ou = ((c - x1 - x0) / 2, (c - y1 - y0) / 2)
    m, cerne = Image.new("L", (c, c)), Image.new("L", (c, c))
    ImageDraw.Draw(cerne).text(ou, lettre, font=p, fill=255, stroke_width=round(2.3 * u))
    ImageDraw.Draw(m).text(ou, lettre, font=p, fill=255, stroke_width=round(.7 * u))
    im.alpha_composite(teindre(ImageChops.offset(cerne, round(.9 * u), round(1.1 * u)), "#120A06"))
    im.alpha_composite(teindre(cerne, "#1C100A"))
    o = metal(c, c, 9, "#D9A63C", "#FFF0B4")
    o.putalpha(m)
    im.alpha_composite(o)
    im.alpha_composite(teindre(ImageChops.subtract(m, ImageChops.offset(m, round(.7 * u), round(.7 * u))), "#FFFBE0", .9))
    return im.resize((cote * 2, cote * 2), Image.LANCZOS)


def miniature(nom, l, h):
    """Peinture en pleine page : ciel en losanges d'or, nuees, ile a la gouache, cadre d'or."""
    im = Image.new("RGBA", (l, h), rgb("#1E3A70"))
    d, pas = ImageDraw.Draw(im), 58
    for j in range(-1, h // pas * 2 + 3):
        for i in range(-1, l // pas + 2):
            x, y = i * pas + (j % 2) * pas / 2, j * pas / 2
            d.polygon(((x, y - pas / 2), (x + pas / 2, y), (x, y + pas / 2), (x - pas / 2, y)), fill=rgb("#23457F" if j % 2 else "#7E2419"))
    p = plume(l, h, 3)
    for j in range(-1, h // pas * 2 + 3):
        for i in range(-1, l // pas + 2):
            x, y = i * pas + (j % 2) * pas / 2, j * pas / 2
            p.t["or"].ligne(((x, y - pas / 2), (x + pas / 2, y)), 2.6)
            p.t["or"].ligne(((x, y - pas / 2), (x - pas / 2, y)), 2.6)
            p.t["or"].disque(x, y - pas / 2, 4.2)
            p.t["or"].rune(RUNES[(i * 3 + j * 5) % 21], x, y, 19, 2.1)
    p.poser(im, .92)
    v = Image.radial_gradient("L").resize((l, h))           # le ciel s'eclaire derriere l'ile
    im.alpha_composite(teindre(v.point(lambda x: max(0, 150 - x)), "#FFE9A8", .55))
    s = peinte(nom, l - 120, h - 74)
    x, y = (l - s.width) // 2, 24
    im.alpha_composite(teindre(s.getchannel("A").filter(ImageFilter.GaussianBlur(9)), "#0E1A36", .55), (x + 5, y + 9))
    for rang, (yy, r) in enumerate(((h - 58, 40), (h - 28, 46))):      # nuees en ecailles, l'ile flotte entre les deux
        if rang == 1:
            im.alpha_composite(s, (x, y))
        for i in range(-1, l // 52 + 2):
            cx = i * 52 + rang * 26
            for k, c in enumerate((ENCRE, "#F4F0E2", "#8FB4D8", "#F4F0E2", "#5C8CC4")):
                q = r + 2.6 if not k else r - (k - 1) * 9
                d.ellipse((cx - q, yy - q + k * 5, cx + q, yy + q + k * 5), fill=rgb(c))
    cadre = metal(l, h, 6, "#A8741E", "#F8DC86")
    m = Image.new("L", (l, h), 255)
    ImageDraw.Draw(m).rectangle((16, 16, l - 17, h - 17), fill=0)
    cadre.putalpha(m)
    im.alpha_composite(cadre)
    for k, w in ((0, 3), (14, 3)):
        d.rectangle((k, k, l - 1 - k, h - 1 - k), outline=rgb(ENCRE), width=w)
    q = plume(l, h, 3)
    for x in (15, l / 2, l - 15):
        for y in (15, h / 2, h - 15):
            if (x, y) != (l / 2, h / 2):
                for a in range(4):
                    q.disque(*pol(x, y, 6.5, a * math.pi / 2), 6.5, "rouge" if x != l / 2 and y != h / 2 else "bleu")
                q.disque(x, y, 4.5, "or")
    q.poser(im)
    return im


def manicule(l):
    """La main qui montre, comme dans les marges des manuscrits. Doigt vers la gauche."""
    p = Plume(200, 100, {"peau": "#F3D9AE", "manche": "#B23A28", "or": "#F0C860"}, 4, 3)
    p.ligne(((150, 52), (190, 52)), 44, "manche")
    p.ligne(((142, 52), (144, 52)), 40, "or")
    p.ligne(((112, 54), (122, 54)), 38, "peau")
    p.ligne(((20, 38), (104, 42)), 13, "peau")
    for y, x in ((54, 78), (66, 82), (77, 90)):
        p.ligne(((x, y), (112, y)), 11, "peau")
    p.ligne(((122, 30), (98, 24)), 11, "peau")
    im = Image.new("RGBA", (200, 100))
    p.poser(im)
    return im.resize((l * 2, l), Image.LANCZOS)


def colonne(h_, i):
    """Une barre du wiki : colonne peinte, chapiteau d'or."""
    l = 78
    im = Image.new("RGBA", (l, h_), rgb(ENCRE))
    c = ("#9E2B1C", "#25467A")[i % 2]
    f = Image.blend(Image.new("RGBA", (l - 6, h_ - 3), rgb(c)), degrade(bruit(l - 6, h_ - 3, (30, 8), 4), "#000000", "#FFFFFF").convert("RGBA"), .12)
    t = Traits(l - 6, h_ - 3, 3)
    for k in range(h_ // 26 + 1):
        t.ligne(((0, k * 26 + 46), ((l - 6) / 2, k * 26 + 33), (l - 6, k * 26 + 46)), 2.2, 200)
        t.disque((l - 6) / 2, k * 26 + 47, 2.6)
    f.alpha_composite(teindre(t.masque(), "#F6D77C", .9))
    im.paste(f, (3, 3))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, 22), fill=rgb(ENCRE))
    im.paste(metal(l - 6, 16, 5, "#B07C22", "#FBE39A"), (3, 3))
    return im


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
        base = metal(c, c, 5) if etat == "actuel" else degrade(bruit(c, c, (c // 3, c // 9), 6), "#7A1710", "#B4321F").convert("RGBA")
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
    r = {"fond-a": fond(), "miniature": miniature("prairie", 720, 560), "main": manicule(30), "filet": filet(384)}
    for x in ENTREES:
        r["l-" + x["action"]] = lettrine(INITIALES[x["action"]], x["glyphe"], CHAMPS[x["action"]], 54)
    for c, champ in zip(CATEGORIES, (VERT, ROUGE, "#8A4F14", BLEU, "#37504F")):
        r["c-" + c["glyphe"]] = lettrine(c["nom"][0], c["glyphe"], champ, 38)
    r["g-titre"] = lettrine("G", "glyphara", ROUGE, 84)
    r["f-titre"] = lettrine("F", "minerai", "#8A4F14", 76)
    r["a-titre"] = lettrine("G", "generateur", ROUGE, 64)
    for n in range(1, 9):
        r[f"s-{n}"] = cachet(ROMAIN[n], "passe" if n < NIVEAU else "actuel" if n == NIVEAU else "futur", 44)
        v = NIVEAUX[n - 1][1].get("IRON_ORE", 0)
        if v:
            r[f"col-{n}"] = colonne(round(116 * v / 22) * 2, n)
    m = Image.new("L", (800, 128))                          # feuille d'or posee sous l'entree visee
    ImageDraw.Draw(m).rounded_rectangle((20, 12, 780, 116), 30, fill=255)
    m = ImageChops.multiply(m.filter(ImageFilter.GaussianBlur(5)), bruit(800, 128, (60, 12, 4), 3).point(lambda v: max(0, min(255, v * 2))))
    f = metal(800, 128, 2, "#D9A63C", "#FFE9A0")
    f.putalpha(m.point(lambda v: v * 200 // 255))
    r["survol"] = f
    return r


# ------------------------------------------------------------------ pages
CSS = faces(Onciale="UncialAntiqua-Regular", Ronde="Fondamento-Regular", Penchee="Fondamento-Italic") + f"""body {{ font-family: Ronde, serif; font-size: 18px; line-height: 23px; color: {ENCRE}; }}
.g, .d {{ position: absolute; top: 72px; height: 424px; }}
.g {{ left: 110px; width: 380px; }}
.d {{ left: 536px; width: 384px; height: 434px; }}
h1 {{ font-family: Onciale; font-size: 50px; line-height: 56px; font-weight: 400; }}
h2 {{ font-family: Onciale; font-size: 30px; line-height: 36px; font-weight: 400; }}
h3 {{ font-size: 19px; line-height: 24px; font-weight: 400; color: {ROUGE}; }}
.n {{ font-family: "Source Serif 4", serif; font-weight: 600; }}
i, .doux {{ font-family: Penchee; font-style: normal; color: {SEPIA}; }}
.tete {{ display: flex; align-items: center; gap: 12px; }}
.filet {{ width: 384px; height: 12px; }}
.centre {{ text-align: center; }}
.onglet {{ position: absolute; top: 5px; height: 31px; display: flex; align-items: center; gap: 9px; padding: 0 12px; color: {CREME};
  background: linear-gradient(#A63626, #7E1C12); border: 1px solid #4A0A06; border-bottom: none; border-radius: 7px 7px 0 0; box-shadow: inset 0 1px 0 #D77560; }}
.quitter {{ right: 96px; }}
.revenir {{ left: 96px; }}
.touche {{ font-family: "Source Serif 4", serif; text-shadow: none; font-size: 14px; line-height: 19px; padding: 0 6px; color: {ENCRE}; background: {CREME}; border-radius: 3px; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 5px; text-align: center; color: {CREME}; text-shadow: 0 1px 2px #000, 0 0 6px #000; }}
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir"><span class="n">←</span>Menus</a>\n'


def menu():
    css = CSS + f""".ch {{ position: relative; display: flex; align-items: center; gap: 14px; height: 63px; padding: 0 6px 0 4px; }}
.ch .lettrine {{ position: relative; width: 54px; height: 54px; }}
.ch .survol {{ position: absolute; left: -6px; top: 0; width: 396px; height: 63px; opacity: 0; }}
.ch div {{ position: relative; flex: 1; }}
.ch b {{ display: block; font-family: Onciale; font-weight: 400; font-size: 22px; line-height: 26px; }}
.ch u {{ position: relative; text-decoration: none; font-size: 18px; color: {ROUGE}; }}
.ch .main {{ position: absolute; right: 2px; top: 17px; width: 60px; height: 30px; opacity: 0; }}
.vu .survol, .ch:hover .survol, .vu .main, .ch:hover .main {{ opacity: 1; }}
.vu u, .ch:hover u {{ opacity: 0; }}
.vu b, .ch:hover b {{ color: {ROUGE}; }}
.vu .doux, .ch:hover .doux {{ color: {ENCRE}; }}
"""
    ch = "".join(f'<a class="ch{classe_entree(i)}"><img class="survol" src="survol.png"><img class="lettrine" src="l-{x["action"]}.png"><div><b>{e(x["titre"])}</b>'
                 f'<span class="doux">{chiffres(e(x["texte"]))}</span></div><u class="n">{ROMAIN[i + 1]}</u><img class="main" src="main.png"></a>\n' for i, x in enumerate(ENTREES))
    return page(TITRE, css, f"""<img class="fond" src="fond-a.png">
<div class="g"><div class="tete"><img src="g-titre.png" style="width: 84px; height: 84px"><div><h1 style="margin-left: -6px">lyphara</h1><i>{e(SOUS_TITRE)}</i></div></div>
<img src="miniature.png" style="width: 360px; height: 280px; margin: 14px 0 0 6px"></div>
<div class="d"><h2 class="centre" style="font-size: 24px; line-height: 28px">Les chapitres</h2><img class="filet" src="filet.png" style="margin: 4px 0 6px">
{ch}</div>
{SORTIE}""")


def sommaire(actif, courant):
    """Page de gauche du wiki : les categories, puis les fiches de celle qui est ouverte."""
    cat = "".join(f'<a class="cat{" ici" if c["glyphe"] == actif else ""}"><img src="c-{c["glyphe"]}.png"><span>{e(c["nom"])}</span></a>' for c in CATEGORIES)
    noms = "".join(f'<a class="nom{" ici" if m == courant else ""}"><img src="o-{m.lower()}.png">{e(v["nom"])}</a>' for m, v in MINERAIS.items())
    return f'<div class="g"><h2>Wiki</h2><div class="cats">{cat}</div><h3 style="margin-top: 14px">Les minerais</h3><div class="noms">{noms}</div></div>'


CSS_WIKI = f""".cats {{ display: flex; flex-wrap: wrap; gap: 8px 10px; margin-top: 8px; }}
.cat {{ display: flex; align-items: center; gap: 11px; width: 185px; height: 42px; font-size: 20px; }}
.cat img {{ width: 38px; height: 38px; }}
.noms {{ display: flex; flex-wrap: wrap; margin-top: 4px; }}
.nom {{ display: flex; align-items: center; gap: 9px; width: 126px; height: 34px; }}
.nom img {{ width: 24px; height: 24px; }}
.ici {{ color: {ROUGE}; text-decoration: underline; }}
.barres {{ display: flex; align-items: flex-end; gap: 10px; height: 142px; margin-top: 6px; border-bottom: 2px solid {ENCRE}; }}
.col {{ width: 39px; text-align: center; font-size: 15px; line-height: 20px; }}
.pieds {{ display: flex; gap: 10px; margin-top: 3px; }}
.pieds span {{ width: 39px; text-align: center; font-size: 15px; color: {SEPIA}; }}
.pied {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; justify-content: space-between; }}
.pied a {{ color: {ROUGE}; border-bottom: 1px solid {ROUGE}; line-height: 22px; }}
"""


def wiki():
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    barres = "".join(f'<div class="col n">{x}&nbsp;%<img src="col-{n}.png" style="width: 39px; height: {round(116 * x / max(v))}px"></div>' if x else '<div class="col n" style="opacity: .6">0&nbsp;%</div>' for n, x in enumerate(v, 1))
    return page("Fer", CSS + CSS_WIKI, f"""<img class="fond" src="fond-a.png">
{sommaire("minerai", "IRON_ORE")}
<div class="d"><div class="tete"><img src="f-titre.png" style="width: 76px; height: 76px"><h1 style="margin-left: -6px">er</h1><img src="o-iron_ore.png" style="width: 56px; height: 56px; margin-left: auto"></div>
<p style="margin-top: 8px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 10px">Chance par bloc, selon le niveau du générateur</h3>
<div class="barres">{barres}</div><div class="pieds n">{"".join(f"<span>{ROMAIN[n]}</span>" for n in range(1, 9))}</div>
<p style="margin-top: 10px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a><span class="n">←</span> Cuivre</a><a>Tous les minerais</a><a>Redstone <span class="n">→</span></a></div></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + f""".sceaux {{ display: flex; gap: 4px; margin-top: 10px; }}
.sceaux img {{ width: 44px; height: 44px; }}
.l {{ display: flex; align-items: center; gap: 12px; height: 30px; border-bottom: 1px solid rgba(107, 74, 43, .45); }}
.l img {{ width: 24px; height: 24px; }}
.l span {{ flex: 1; }}
.l b {{ font-size: 18px; width: 28px; text-align: right; }}
.gain {{ height: 37px; }}
.gain img {{ width: 28px; height: 28px; }}
.gain b {{ color: {VERT}; font-size: 20px; }}
.prix {{ display: flex; justify-content: space-between; margin-top: 12px; }}
.acheter {{ position: absolute; left: 60px; bottom: 2px; display: flex; align-items: center; justify-content: center; width: 264px; height: 50px; font-family: Onciale; font-size: 22px; color: #FFF0C4; background: linear-gradient(#37785D, #1F4F3B);
  border: 2px solid {ENCRE}; border-radius: 4px; box-shadow: inset 0 0 0 2px {OR}, 0 2px 4px rgba(42, 26, 16, .5); }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}</span><b class="n">{t}</b></div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l gain"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else " <i>(nouveau)</i>"}</span>{f"<u class=n style=text-decoration:none>{a} →</u>" if a else ""}<b class="n">{b}</b></div>' for m, a, b in gains(NIVEAU))
    return page("Améliorations", css, f"""<img class="fond" src="fond-a.png">
<div class="g"><div class="tete"><img src="a-titre.png" style="width: 64px; height: 64px"><div><h2 style="margin-left: -4px; font-size: 34px; line-height: 38px">énérateur</h2><i>Ton générateur est au niveau <span class="n">{NIVEAU}</span>.</i></div></div>
<div class="sceaux">{"".join(f'<img src="s-{n}.png">' for n in range(1, 9))}</div>
<h3 style="margin: 8px 0 0">Maintenant, sur <span class="n">100</span> blocs</h3>{ici}</div>
<div class="d"><h2 class="centre">Niveau {NIVEAU + 1}</h2><img class="filet" src="filet.png" style="margin: 5px 0 6px"><h3>Ce qui augmente, sur <span class="n">100</span> blocs</h3>{g}
<div class="prix"><span>Prix</span><b class="n" style="color: {ROUGE}">${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix" style="margin-top: 2px"><span class="doux">Ton argent</span><span class="n" style="color: {SEPIA}">${milliers(ARGENT)}</span></div>
<a class="acheter">Améliorer</a></div>
{REVENIR}{SORTIE}""")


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
    im = metal(cote, cote, 7)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 31, 31), outline=rgb(ENCRE))
    d.rectangle((4, 4, 27, 27), fill=rgb(champ), outline=rgb(ENCRE))
    t = Image.new("RGBA", (160, 160))
    dt, p = ImageDraw.Draw(t), fonte("UncialAntiqua-Regular", 108)
    if lettre == "×":
        dt.line((48, 48, 112, 112), fill=rgb(CREME), width=17)
        dt.line((112, 48, 48, 112), fill=rgb(CREME), width=17)
    else:
        a, b, c, e_ = dt.textbbox((0, 0), lettre, font=p)
        dt.text(((160 - a - c) / 2, (160 - b - e_) / 2), lettre, font=p, fill=rgb("#FFE7A6"), stroke_width=8, stroke_fill=rgb(ENCRE))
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
                   "icone": lambda x: petite(INITIALES[x["action"]], CHAMPS[x["action"]]) if x else petite("×", "#7E1C12"),
                   "niveau": lambda n, etat: cachet(ROMAIN[n], etat, 16), "titre": ENCRE, "texte": ROUGE, "inventaire": SEPIA, "bulle": "#F0C35A"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#120B06", .62)
