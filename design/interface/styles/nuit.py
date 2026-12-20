"""Style A2, Heures noires : parchemin teint en noir, or et argent. Les runes sont des constellations, les niveaux des phases de la lune."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from charte import police as police_mc
from commun import H, W, Calque, Traits, bruit, degrade, e, lumiere, page, polygone, rgb, rune, teindre
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux
from livre import RUNES, chiffres, classe_entree, coin, decoupe, faces, livre, metal, pages, pol, ruban

NUIT, OR, ARGENTE, TEXTE, DOUX = "#0C1022", "#E9BE5C", "#DDE4F2", "#F1ECDD", "#A3ADCB"
CLAIR, SOMBRE = "#FFF3C0", "#5A3A0A"


def dore(m, graine=3):
    """Feuille d'or posee dans un masque."""
    return decoupe(metal(*m.size, graine, "#B57F22", "#FCE08A"), m, CLAIR, SOMBRE, 1)


def constellation(t, nom, x, y, cote, e_=1.6, r=4.2, v=255):
    """Une rune faite d'etoiles : les bouts et les angles brillent, des fils les relient."""
    traits, pts = rune(nom)
    u = cote / 8
    f = lambda p: (x + (p[0] - 4) * u, y + (p[1] - 4) * u)
    voisins = {}
    for a, b in traits:
        voisins.setdefault(a, []).append((b[0] - a[0], b[1] - a[1]))
        voisins.setdefault(b, []).append((a[0] - b[0], a[1] - b[1]))
        t.ligne((f(a), f(b)), e_, v * 3 // 5)
    for p, d in voisins.items():                            # une etoile la ou le trait change de direction
        if len(d) != 2 or (d[0][0] + d[1][0], d[0][1] + d[1][1]) != (0, 0):
            t.disque(*f(p), r if (p[0] * 3 + p[1]) % 3 else r * .68, v)
    for p in pts:
        t.disque(*f(p), r * .7, v)


def etoile(t, x, y, r, v=255, branches=4):
    for i in range(branches):
        a = i * math.pi / branches * 2 - math.pi / 2
        g, d = a - math.pi / branches, a + math.pi / branches
        k = t.k
        t.d.polygon([(px * k, py * k) for px, py in (pol(x, y, r, a), pol(x, y, r * .24, d), (x, y), pol(x, y, r * .24, g))], fill=v)


def lune(cote, part, etat):
    """Phase de la lune : part de 0 a 1. etat : passe, actuel, futur."""
    c, k = cote * 2, 4
    n = c * k
    r, m = n * .36, Image.new("L", (n, n))
    disque = Image.new("L", (n, n))
    ImageDraw.Draw(disque).ellipse((n / 2 - r, n / 2 - r, n / 2 + r, n / 2 + r), fill=255)
    d = ImageDraw.Draw(m)
    for y in range(int(-r), int(r) + 1):
        b = math.sqrt(max(0, r * r - y * y))
        d.line((n / 2 + b * math.cos(math.pi * part), n / 2 + y, n / 2 + b, n / 2 + y), fill=255)
    if part >= 1:
        m = disque
    m, disque = (x.resize((c, c), Image.LANCZOS) for x in (m, disque))
    t = Traits(c, c, 4)
    t.cercle(c / 2, c / 2, c * .36, 1.4, 150)
    im = Image.new("RGBA", (c, c))
    teintes = {"passe": ("#8E99B8", "#F3F6FF"), "actuel": ("#D79A2E", "#FFF0B0"), "futur": ("#2A3154", "#4B5684")}[etat]
    if etat == "actuel":
        im.alpha_composite(teindre(disque.filter(ImageFilter.GaussianBlur(c * .07)), "#E9A93A", .9))
    im.alpha_composite(teindre(disque, "#0A0D1C"))
    s = degrade(bruit(c, c, (max(4, c // 5), max(2, c // 14)), 9), *teintes).convert("RGBA")
    s.putalpha(m)
    im.alpha_composite(s)
    im.alpha_composite(teindre(t.masque(), OR if etat == "actuel" else "#8E99B8"))
    return im


def feuille(gauche=None):
    """Le livre : parchemin noir, tranche doree, coins d'argent, un filet d'or et des etoiles en marge."""
    im = livre(("#08080E", "#23222E"), "#6A6A86", ("#0A0D1E", "#1D2443"), "#04050C", "#2B2352", "#020308", "#3A4680", ("#7A5518", "#F0CB6C"),
               coin(150, "#5A6072", "#E8EEF8", "#FFFFFF", "#23283A"), 14, 1.2)
    p = pages()
    r, t = random.Random(6), Traits(W, H, 2)
    for _ in range(420):
        t.disque(r.uniform(110, 1938), r.uniform(100, 1050), r.choice((.8, .8, 1.1, 1.6)), r.randrange(40, 150))
    for _ in range(14):
        etoile(t, r.choice((r.uniform(122, 176), r.uniform(1880, 1930))), r.uniform(170, 980), r.uniform(7, 13), 220)
    voie = bruit(W, H, (500, 160, 40), 41).point(lambda v: max(0, v - 130))     # voie lactee, a peine visible
    im.alpha_composite(teindre(ImageChops.multiply(voie, p), "#5C5AA8", .5))
    im.alpha_composite(teindre(ImageChops.multiply(t.masque(), p), "#F3EBD0", .9))
    f = Traits(W, H, 2)
    for x0, x1 in ((196, 968), (1056, 1852)):               # double filet a angles rentrants
        for k, e_ in ((0, 2.6), (9, 1.2)):
            a, b, c, d, n = x0 + k, 128 + k, x1 - k, 1022 - k, 22
            f.ligne([(a + n, b), (c - n, b), (c - n, b + n), (c, b + n), (c, d - n), (c - n, d - n), (c - n, d), (a + n, d), (a + n, d - n), (a, d - n), (a, b + n), (a + n, b + n), (a + n, b)], e_)
        for x in (x0 + 10, x1 - 10):
            for y in (138, 1012):
                etoile(f, x, y, 10)
    im.alpha_composite(dore(f.masque()))
    if gauche:
        gauche(im)
    ruban(im, 1250, 1046, 1122, "#24357A", "#6E86D8", "#101A44")
    return im


def carte(im):
    """Le planisphere : douze runes en constellations autour de celle de Glyphara, les huit phases de la lune sur l'anneau."""
    x, y, r = 582, 622, 340
    c = Traits(W, H, 2)
    c.disque(x, y, r)
    ciel = degrade(Image.radial_gradient("L").resize((W, W)).crop((W // 2 - x, W // 2 - y, W // 2 - x + W, W // 2 - y + H)), "#2B3C86", "#070A18").convert("RGBA")
    ciel.putalpha(c.masque().point(lambda v: v * 210 // 255))
    im.alpha_composite(ciel)
    o, a, fil = Traits(W, H, 3), Traits(W, H, 3), Traits(W, H, 3)
    for q, e_ in ((r, 4), (r - 50, 2.2), (r - 60, 1.2), (118, 2.4), (110, 1.2)):
        o.cercle(x, y, q, e_)
    for i in range(96):
        o.ligne((pol(x, y, r - 60, i * math.pi / 48), pol(x, y, r - (74 if i % 8 else 86), i * math.pi / 48)), 1.2 if i % 8 else 2)
    for i in range(12):
        fil.ligne((pol(x, y, 118, i * math.pi / 6), pol(x, y, r - 86, i * math.pi / 6)), 1.2, 60)
    fil.cercle(x + 34, y - 22, 206, 1.4, 120)               # l'ecliptique, decentree
    for i in range(12):
        an = (i + .5) * math.pi / 6
        constellation(a, RUNES[(i * 2 + 1) % 21], *pol(x, y, 195, an), 62, 1.6, 4.2)
    s = random.Random(12)
    for _ in range(150):
        a.disque(*pol(x, y, (r - 62) * math.sqrt(s.random()), s.uniform(0, 6.3)), s.choice((.9, 1.2, 1.8)), s.randrange(60, 190))
    for i in range(8):
        for d in (-1, 1):
            etoile(o, *pol(x, y, r - 25, (i + .5) * math.pi / 4 - math.pi / 2 + d * .06), 6)
    im.alpha_composite(teindre(fil.masque(), "#9FB2F0"))
    im.alpha_composite(lumiere(a.masque(), "#FFFFFF", "#7E9BFF", ((3, .9), (9, .6))))
    im.alpha_composite(dore(o.masque()))
    for i in range(8):
        l = lune(21, (i + 1) / 8, "passe")
        px, py = pol(x, y, r - 25, i * math.pi / 4 - math.pi / 2)
        im.alpha_composite(l, (round(px - l.width / 2), round(py - l.height / 2)))
    g = Traits(W, H, 3)
    g.rune("glyphara", x, y, 118, 11)
    im.alpha_composite(teindre(g.masque().filter(ImageFilter.GaussianBlur(16)), "#E9A93A", .8))
    im.alpha_composite(dore(g.masque(), 8))


def vignette(nom, cote, allumee):
    """Une constellation dans son cercle : argent au repos, or quand l'entree est visee."""
    c = cote * 2
    d, o, t = Traits(c, c, 4), Traits(c, c, 4), Traits(c, c, 4)
    d.disque(c / 2, c / 2, c * .46)
    im = teindre(d.masque(), "#1B2654" if allumee else "#0A0F22", .95)
    o.cercle(c / 2, c / 2, c * .46, c * .022)
    o.cercle(c / 2, c / 2, c * .42, c * .009)
    im.alpha_composite(dore(o.masque()))
    constellation(t, nom, c / 2, c / 2, c * .5, c * .022, c * .04)
    im.alpha_composite(lumiere(t.masque(), "#FFF6D0" if allumee else "#FFFFFF", "#FFB93A" if allumee else "#7E9BFF", ((c * .025, 1), (c * .08, .9 if allumee else .5))))
    return im


def pilier(h_):
    """Barre du wiki : colonne d'or coiffee d'une etoile."""
    l = 78
    im = Image.new("RGBA", (l, h_))
    c = metal(l - 20, h_, 4, "#8E5F16", "#F6D377")
    g = Image.linear_gradient("L").resize((l - 20, h_)).point(lambda v: 255 - v * 150 // 255)
    c.putalpha(g)
    im.paste(c, (10, 0))
    t = Traits(l, h_, 2)
    for k in range(0, h_, 24):
        t.disque(l / 2, k + 14, 2.4)
    t.ligne(((12, 0), (12, h_)), 2, 220)
    t.ligne(((l - 12, 0), (l - 12, h_)), 2, 120)
    t.ligne(((6, 2), (l - 6, 2)), 5)
    im.alpha_composite(teindre(t.masque(), CLAIR, .9))
    return im


def images():
    r = {"fond-nuit": feuille(), "fond-carte": feuille(carte)}
    for x in ENTREES:
        for etat in (0, 1):
            r[f"v{etat}-{x['glyphe']}"] = vignette(x["glyphe"], 56, etat)
    for c in CATEGORIES:
        r[f"k-{c['glyphe']}"] = vignette(c["glyphe"], 40, c["glyphe"] == "minerai")
    for n in range(1, 9):
        r[f"lune-{n}"] = lune(46, n / 8, "passe" if n < NIVEAU else "actuel" if n == NIVEAU else "futur")
        v = NIVEAUX[n - 1][1].get("IRON_ORE", 0)
        if v:
            r[f"pil-{n}"] = pilier(round(112 * v / 22) * 2)
    m = Image.new("L", (800, 124))                          # comete sous l'entree visee
    d = ImageDraw.Draw(m)
    for x in range(800):
        d.line((x, 0, x, 124), fill=int(200 * (1 - x / 800) ** 1.2 * min(1, x / 90)))
    v = Image.new("L", (800, 124))
    ImageDraw.Draw(v).rounded_rectangle((20, 16, 780, 108), 30, fill=255)
    r["comete"] = teindre(ImageChops.multiply(m, v.filter(ImageFilter.GaussianBlur(9))), "#4A63D8", .9)
    t = Traits(800, 124, 2)
    etoile(t, 756, 62, 22)
    for dy, q in ((-5, 560), (0, 470), (5, 600)):
        for i in range(12):
            t.ligne(((736 - (736 - q) * i / 12, 62 + dy * (1 - i / 14)), (736 - (736 - q) * (i + 1) / 12, 62 + dy * (1 - (i + 1) / 14))), 2, 200 - i * 16)
    r["comete"].alpha_composite(lumiere(t.masque(), CLAIR, "#F0B040", ((4, 1), (12, .8))))
    return r


# ------------------------------------------------------------------ pages
CSS = faces(Cinzel="CinzelDecorative-Bold", Marcellus="Marcellus-Regular") + f"""body {{ font-family: Marcellus, serif; font-size: 17px; line-height: 23px; color: {TEXTE}; }}
.g, .d {{ position: absolute; top: 82px; height: 410px; }}
.g {{ left: 118px; width: 346px; }}
.d {{ left: 548px; width: 358px; }}
h1 {{ font-family: Cinzel; font-size: 34px; line-height: 40px; font-weight: 400; color: {OR}; }}
h3 {{ font-size: 18px; line-height: 23px; font-weight: 400; color: {OR}; }}
.n {{ font-family: "Source Serif 4", serif; font-weight: 600; font-size: 16px; }}
.doux {{ color: {DOUX}; }}
.or {{ color: {OR}; }}
.centre {{ text-align: center; }}
.onglet {{ position: absolute; top: 5px; height: 31px; display: flex; align-items: center; gap: 9px; padding: 0 12px; color: {CLAIR};
  background: linear-gradient(#26356F, #111838); border: 1px solid {OR}; border-bottom: none; border-radius: 7px 7px 0 0; }}
.quitter {{ right: 96px; }}
.revenir {{ left: 96px; }}
.touche {{ font-family: "Source Serif 4", serif; font-weight: 600; font-size: 14px; line-height: 19px; padding: 0 6px; color: {NUIT}; background: {OR}; border-radius: 3px; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 5px; text-align: center; }}
"""
SORTIE = '<a class="onglet quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'
REVENIR = '<a class="onglet revenir"><span class="n">←</span>Menus</a>\n'


def menu():
    css = CSS + f""".ch {{ position: relative; display: flex; align-items: center; gap: 16px; height: 62px; padding-left: 4px; }}
.ch .v {{ position: relative; width: 56px; height: 56px; }}
.ch .v img {{ position: absolute; left: 0; top: 0; width: 56px; height: 56px; }}
.ch .b, .ch .comete {{ opacity: 0; }}
.ch .comete {{ position: absolute; left: -6px; top: 0; width: 400px; height: 62px; }}
.vu .b, .ch:hover .b, .vu .comete, .ch:hover .comete {{ opacity: 1; }}
.ch div {{ position: relative; }}
.ch b {{ display: block; font-weight: 400; font-size: 22px; line-height: 27px; color: {OR}; }}
.vu b, .ch:hover b {{ color: {CLAIR}; }}
.vu .doux, .ch:hover .doux {{ color: {TEXTE}; }}
"""
    ch = "".join(f'<a class="ch{classe_entree(i)}"><img class="comete" src="comete.png"><span class="v"><img src="v0-{x["glyphe"]}.png"><img class="b" src="v1-{x["glyphe"]}.png"></span>'
                 f'<div><b>{e(x["titre"])}</b><span class="doux">{chiffres(e(x["texte"]))}</span></div></a>\n' for i, x in enumerate(ENTREES))
    return page(TITRE, css, f"""<img class="fond" src="fond-carte.png">
<h1 class="centre" style="position: absolute; left: 98px; width: 386px; top: 84px; font-size: 46px; line-height: 50px">{TITRE}</h1>
<div class="d"><h3 class="centre" style="font-size: 23px; line-height: 28px; margin-bottom: 8px">{e(SOUS_TITRE)}</h3>
{ch}</div>
{SORTIE}""")


def wiki():
    css = CSS + f""".cats {{ display: flex; flex-wrap: wrap; gap: 8px 6px; margin-top: 8px; }}
.cat {{ display: flex; align-items: center; gap: 11px; width: 170px; height: 42px; font-size: 18px; }}
.cat img {{ width: 40px; height: 40px; }}
.noms {{ display: flex; flex-wrap: wrap; margin-top: 4px; }}
.nom {{ display: flex; align-items: center; gap: 9px; width: 115px; height: 34px; }}
.nom img {{ width: 24px; height: 24px; }}
.ici {{ color: {OR}; }}
.barres {{ display: flex; align-items: flex-end; gap: 6px; height: 138px; margin-top: 6px; border-bottom: 1px solid {OR}; }}
.col {{ width: 39px; text-align: center; }}
.pieds {{ display: flex; gap: 6px; margin-top: 3px; }}
.pieds span {{ width: 39px; text-align: center; }}
.pied {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; justify-content: space-between; }}
.pied a {{ color: {OR}; border-bottom: 1px solid {OR}; line-height: 22px; }}
"""
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    barres = "".join(f'<div class="col n">{x}&nbsp;%<img src="pil-{n}.png" style="width: 39px; height: {round(112 * x / max(v))}px"></div>' if x else '<div class="col n doux">0&nbsp;%</div>' for n, x in enumerate(v, 1))
    cat = "".join(f'<a class="cat{" ici" if c["glyphe"] == "minerai" else ""}"><img src="k-{c["glyphe"]}.png"><span>{e(c["nom"])}</span></a>' for c in CATEGORIES)
    noms = "".join(f'<a class="nom{" ici" if m == "IRON_ORE" else ""}"><img src="o-{m.lower()}.png">{e(x["nom"])}</a>' for m, x in MINERAIS.items())
    return page("Fer", css, f"""<img class="fond" src="fond-nuit.png">
<div class="g"><h1>Wiki</h1><div class="cats">{cat}</div><h3 style="margin-top: 18px">Les minerais</h3><div class="noms">{noms}</div></div>
<div class="d"><div style="display: flex; align-items: center; gap: 16px"><img src="o-iron_ore.png" style="width: 60px; height: 60px"><h1 style="font-size: 42px">Fer</h1></div>
<p style="margin-top: 8px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 8px">Chance par bloc, par niveau du générateur</h3>
<div class="barres">{barres}</div><div class="pieds n doux">{"".join(f"<span>{n}</span>" for n in range(1, 9))}</div>
<p style="margin-top: 8px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a><span class="n">←</span> Cuivre</a><a>Tous les minerais</a><a>Redstone <span class="n">→</span></a></div></div>
{REVENIR}{SORTIE}""")


def ameliorations():
    css = CSS + f""".lunes {{ display: flex; margin: 8px 0 0 -10px; }}
.lunes div {{ width: 46px; text-align: center; }}
.lunes img {{ width: 46px; height: 46px; }}
.l {{ display: flex; align-items: center; gap: 12px; height: 29px; border-bottom: 1px solid rgba(163, 173, 203, .25); }}
.l img {{ width: 23px; height: 23px; }}
.l span {{ flex: 1; }}
.l b {{ width: 28px; text-align: right; }}
.gain {{ height: 35px; }}
.gain img {{ width: 27px; height: 27px; }}
.gain b {{ color: {OR}; font-size: 19px; }}
.prix {{ display: flex; justify-content: space-between; margin-top: 10px; }}
.acheter {{ position: absolute; left: 44px; bottom: 0; display: flex; align-items: center; justify-content: center; width: 270px; height: 46px; font-size: 21px; color: #2A1905; background: linear-gradient(#FFE9A6, #D29A35);
  border: 1px solid {CLAIR}; border-radius: 23px; box-shadow: 0 0 18px rgba(233, 169, 58, .45); }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}</span><b class="n">{t}</b></div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l gain"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else " <i class=or>nouveau</i>"}</span>{f"<i class=\"n doux\" style=\"font-style: normal\">{a} →</i>" if a else ""}<b class="n">{b}</b></div>' for m, a, b in gains(NIVEAU))
    lunes = "".join(f'<div class="n {"or" if n == NIVEAU else "" if n < NIVEAU else "doux"}"><img src="lune-{n}.png">{n}</div>' for n in range(1, 9))
    return page("Améliorations", css, f"""<img class="fond" src="fond-nuit.png">
<div class="g"><h1>Générateur</h1><div class="lunes">{lunes}</div>
<h3 style="margin: 10px 0 2px">Maintenant, sur <span class="n">100</span> blocs</h3>{ici}</div>
<div class="d"><h1 class="centre">Niveau {NIVEAU + 1}</h1><h3 style="margin: 8px 0 2px">Ce qui augmente, sur <span class="n">100</span> blocs</h3>{g}
<div class="prix"><span>Prix</span><b class="n or" style="font-size: 18px">${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix doux" style="margin-top: 1px"><span>Ton argent</span><span class="n">${milliers(ARGENT)}</span></div>
<a class="acheter">Améliorer</a></div>
{REVENIR}{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
def coffre_fond(l, h, lignes, quoi):
    im = degrade(bruit(l, h, (30, 6, 2), 5), "#0B0B12", "#2A2936").convert("RGBA")
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb("#020207"), width=2)
    d.rectangle((2, 2, l - 3, h - 3), outline=rgb("#6A6A86"))
    coupe, m = (lignes * 18 + 17) * 2 + 3, Image.new("L", (l, h))
    dm = ImageDraw.Draw(m)
    dm.rectangle((8, 8, l - 9, coupe), fill=255)
    dm.rectangle((8, coupe + 6, l - 9, h - 9), fill=255)
    im.paste(Image.new("RGBA", (l, h), rgb("#E0B650")), (0, 0), ImageChops.subtract(ImageChops.offset(m, 0, 2), m))       # tranche doree
    p = degrade(bruit(l, h, (90, 26, 7), 14), "#0B0F22", "#1C2446").convert("RGBA")
    im.paste(p, (0, 0), m)
    r, t = random.Random(5), Traits(l, h, 4)
    for _ in range(90):
        t.disque(r.uniform(10, l - 10), r.uniform(10, h - 10), r.choice((.5, .6, .9)), r.randrange(60, 170))
    im.alpha_composite(teindre(ImageChops.multiply(t.masque(), m), "#F3EBD0"))
    for x, y in ((0, 0), (l - 1, 0), (0, h - 1), (l - 1, h - 1)):           # coins d'argent
        sx, sy = (1 if not x else -1), (1 if not y else -1)
        d.polygon(((x, y), (x + sx * 25, y), (x, y + sy * 25)), fill=rgb("#23283A"))
        d.polygon(((x + sx, y + sy), (x + sx * 22, y + sy), (x + sx, y + sy * 22)), fill=rgb("#D5DDEC"))
        d.polygon(((x + sx * 4, y + sy * 4), (x + sx * 14, y + sy * 4), (x + sx * 4, y + sy * 14)), fill=rgb("#7E879C"))
    if quoi == "menus":                                     # la carte du ciel : les six entrees sur l'anneau, relies par des fils
        t, x, y = Traits(l, h, 4), l / 2, (17 + 45) * 2
        t.cercle(x, y, 42, 1.5)
        t.cercle(x, y, 47, .8, 180)
        t.cercle(x, y, 78, 1.2, 190)
        for c, lg in PLACES:
            px, py = (7 + 18 * c + 9) * 2, (17 + 18 * lg + 9) * 2
            t.cercle(px, py, 18, 1.4)
        for a in range(6):
            etoile(t, *pol(x, y, 78, a * math.pi / 3), 6)
        trou = Traits(l, h, 4)
        for c, lg in PLACES:
            trou.disque((7 + 18 * c + 9) * 2, (17 + 18 * lg + 9) * 2, 16.5)
        im.alpha_composite(dore(ImageChops.multiply(t.masque(), ImageChops.invert(trou.masque()))))
        g = Traits(l, h, 4)
        g.rune("glyphara", x, y, 40, 3.6)
        im.alpha_composite(teindre(g.masque().filter(ImageFilter.GaussianBlur(5)), "#E9A93A", .8))
        im.alpha_composite(dore(g.masque(), 8))
    return im


PLACES = ((3, 0), (5, 0), (6, 2), (5, 4), (3, 4), (2, 2))


def coffre_case(im, x, y, genre):
    with Calque(im) as d:
        d.rectangle((x + 1, y + 1, x + 34, y + 34), fill=rgb("#04060F", 150), outline=rgb("#B98A35", 90 if genre == "sac" else 170))


def coffre_icone(x):
    t = Traits(32, 32, 8)
    if x:
        constellation(t, x["glyphe"], 16, 16, 22, 1.5, 2.1)
        return lumiere(t.masque(), "#FFFFFF", "#7E9BFF", ((1, 1), (3, .7)))
    t.ligne(((10, 10), (22, 22)), 2.4)
    t.ligne(((22, 10), (10, 22)), 2.4)
    for p in ((10, 10), (22, 22), (22, 10), (10, 22)):
        t.disque(*p, 2.6)
    return lumiere(t.masque(), "#FFE1D8", "#E0563A", ((1, 1), (3, .8)))


def coffre_bouton(im, x, y, l, h, t, principal):
    d = ImageDraw.Draw(im)
    m = Image.new("L", im.size)
    ImageDraw.Draw(m).rounded_rectangle((x + 1, y + 2, x + l - 2, y + h - 3), 15, fill=255)
    if principal:
        im.alpha_composite(decoupe(metal(*im.size, 4, "#C08A2C", "#FFE596"), m, "#FFFBE0", SOMBRE, 2))
    else:
        d.rounded_rectangle((x + 1, y + 2, x + l - 2, y + h - 3), 15, fill=rgb("#16204A"), outline=rgb("#C9973C"), width=2)
    d.text((x + l / 2, y + h / 2 + 1), t, font=police_mc(16), fill=rgb("#2A1905" if principal else CLAIR), anchor="mm")


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 4), "icone": coffre_icone,
                   "niveau": lambda n, etat: lune(16, n / 8, etat), "titre": OR, "texte": OR, "inventaire": DOUX, "bulle": "#FFE08A"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#05060E", .66)
