"""Style B, Cercle runique : une roue de lumiere au-dessus du monde. Nuit indigo, traits d'or, jade pour ce que le joueur vise."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from commun import H, W, Calque, Traits, bruit, degrade, e, lumiere, page, rgb, svg_rune, svg_titre, teindre
from charte import GLYPHES, police as police_mc
from donnees import ARGENT, CATEGORIES, ENTREES, MINERAIS, NIVEAU, NIVEAUX, SOUS_TITRE, TITRE, gains, milliers, taux

OR, AMBRE, HALO, JADE, JADE2, TEXTE, DOUX, NUIT = "#FFE9B0", "#F2B64A", "#C9781E", "#CFFFE9", "#35D6A0", "#FBF3DF", "#B9B3CC", "#0B0D22"
RUNES = list(GLYPHES)
CX, CY, R = 512, 288, 186                                   # centre et rayon de la roue, en pixels de page
ANGLES = (-120, -60, 0, 60, 120, 180)                       # sens des aiguilles, en partant d'en haut a gauche


def pol(x, y, r, a):
    return x + r * math.cos(math.radians(a)), y + r * math.sin(math.radians(a))


def nuit(cx, cy, r, sans=()):
    """Voile indigo, plus dense autour de la roue, et poussiere d'etoiles. Transparent : le jeu reste visible derriere."""
    g = Image.radial_gradient("L").resize((W * 2, W * 2), Image.BICUBIC)        # 0 au centre, 255 au bord
    g = g.crop((W - cx * 2, W - cy * 2, 2 * W - cx * 2, W - cy * 2 + H))
    voile = teindre(g.point(lambda v: int(236 - v * .36)), NUIT)
    neb = bruit(W, H, (500, 190, 60), 12)
    voile.alpha_composite(teindre(neb.point(lambda v: max(0, v - 120) * 2 // 3), "#3A2A78", .55))
    voile.alpha_composite(teindre(bruit(W, H, (420, 150, 40), 31).point(lambda v: max(0, v - 140) * 2 // 3), "#0F5A62", .55))
    r_, t = random.Random(8), Traits(W, H, 1)
    for _ in range(260):
        x, y, c, v = r_.uniform(0, W), r_.uniform(0, H), r_.choice((.9, .9, 1.3, 2)), r_.randrange(50, 190)
        if not any(a < x < b and abs(y - q) < 56 for a, b, q in sans):     # pas d'etoile sous un texte : elle passerait pour un accent
            t.disque(x, y, c, v)
    voile.alpha_composite(lumiere(t.masque(), "#E8E4FF", "#8C86E0", ((3, .8),)))
    return voile


def anneau_runes(t, x, y, r, n, cote, e_, v=255, debut=0.0, tous=1):
    for i in range(n):
        a = debut + i * 360 / n
        t.rune(RUNES[(i * tous) % len(RUNES)], *pol(x, y, r, a), cote, e_, v, a + 90)


def graduations(t, x, y, r0, r1, n, e_, v=255, sauf=1):
    for i in range(n):
        if i % sauf or sauf == 1:
            t.ligne((pol(x, y, r0, i * 360 / n), pol(x, y, r1, i * 360 / n)), e_, v)


def sceau(t, x, y, r):
    """Le sceau du centre, en pixels d'image : anneaux, runes, six petales, la rune de Glyphara."""
    t.cercle(x, y, r, 4)
    t.cercle(x, y, r * .955, 1.6, 190)
    anneau_runes(t, x, y, r * .85, 21, r * .1, 2.2, 235)
    t.cercle(x, y, r * .745, 2.4)
    graduations(t, x, y, r * .72, r * .745, 84, 1.4, 170)
    for i in range(6):                                      # petales : six arcs qui passent par le centre
        a = i * 60 - 90
        px, py = pol(x, y, r * .72, a)
        for b in (120, 208):
            t.cercle(px, py, r * .72, 1.6, 150, a + b, a + b + 32)
        t.ligne((pol(x, y, r * .6, a + 30), pol(x, y, r * .66, a + 27), pol(x, y, r * .72, a + 30), pol(x, y, r * .66, a + 33), pol(x, y, r * .6, a + 30)), 2, 220)


def medaillon(t, x, y, r, glyphe, v=255):
    t.cercle(x, y, r, 3.4, v)
    t.cercle(x, y, r * .87, 1.4, v * 3 // 4)
    graduations(t, x, y, r * 1.07, r * 1.15, 12, 2.4, v * 3 // 4)
    if glyphe:
        t.rune(glyphe, x, y, r * .88, r * .095, v)


def disque_sombre(im, x, y, r, force=.82):
    m = Traits(W, H, 2)
    m.disque(x, y, r)
    im.alpha_composite(teindre(m.masque().filter(ImageFilter.GaussianBlur(2)), "#0A0B1E", force))


def roue():
    """Le menu principal : sceau, couronne et six medaillons."""
    im, x, y, r = nuit(CX, CY, R, [(b, c, y) for y in (254, 576, 898) for b, c in ((150, 760), (1290, 1900))]), CX * 2, CY * 2, R * 2
    t = Traits(W, H, 3)
    sceau(t, x, y, 214)
    # couronne exterieure, coupee au passage des medaillons
    for a in ANGLES:
        t.cercle(x, y, r, 3, 235, a + 13.5, a + 46.5)
        t.cercle(x, y, r + 22, 1.4, 150, a + 17, a + 43)
        t.cercle(x, y, r - 22, 1.4, 150, a + 17, a + 43)
        t.ligne((pol(x, y, 222, a), pol(x, y, r - 82, a)), 2.6, 210)
        t.disque(*pol(x, y, (222 + r - 82) / 2, a), 5)
    for a in range(0, 360, 60):
        for d in (-4, 0, 4):
            px, py = pol(x, y, r + 11, a + 30 + d)
            t.disque(px, py, 3 if d else 4.5, 230)
    for a in ANGLES:
        disque_sombre(im, *pol(x, y, r, a), 72)
    for a, e_ in zip(ANGLES, ENTREES):
        medaillon(t, *pol(x, y, r, a), 66, e_["glyphe"])
    im.alpha_composite(lumiere(t.masque(), OR, AMBRE, ((3, .9), (11, .8), (34, .55)), HALO))
    return im


def vise(i):
    """Ce qui s'allume quand le joueur vise l'entree i : medaillon, rayon et arc de couronne en jade. Image posee par-dessus."""
    x, y, r, a = CX * 2, CY * 2, R * 2, ANGLES[i]
    t = Traits(W, H, 3)
    px, py = pol(x, y, r, a)
    medaillon(t, px, py, 66, ENTREES[i]["glyphe"])
    t.cercle(px, py, 78, 3)
    t.ligne((pol(x, y, 218, a), pol(x, y, r - 80, a)), 5)
    t.cercle(x, y, 214, 5, 255, a - 26, a + 26)
    t.cercle(x, y, r, 4, 255, a + 13, a + 30)
    t.cercle(x, y, r, 4, 255, a - 30, a - 13)
    d = Traits(W, H, 2)
    d.disque(px, py, 66, 120)
    im = teindre(d.masque().filter(ImageFilter.GaussianBlur(9)), JADE2, .75)
    im.alpha_composite(lumiere(t.masque(), "#F4FFFA", JADE2, ((3, 1.4), (12, 1.3), (44, 1)), "#12A074"))
    return im


def demi_roue():
    """Le wiki : la roue glisse a gauche, ses categories suivent l'arc."""
    cx, cy, r = -60, 288, 236
    im, x, y = nuit(300, 288, r), cx * 2, cy * 2
    t = Traits(W, H, 3)
    sceau(t, x, y, 330)
    t.cercle(x, y, r * 2, 3, 235)
    t.cercle(x, y, r * 2 + 24, 1.4, 150)
    graduations(t, x, y, r * 2 + 24, r * 2 + 36, 120, 1.6, 170)
    v = Traits(W, H, 3)
    for a, c in zip((-44, -22, 0, 22, 44), CATEGORIES):
        px, py = pol(x, y, r * 2, a)
        disque_sombre(im, px, py, 56, .95)
        medaillon(v if c["glyphe"] == "minerai" else t, px, py, 46, c["glyphe"])
    m = t.masque()
    trou = Traits(W, H, 2)                                  # la couronne passe derriere les medaillons
    for a in (-44, -22, 0, 22, 44):
        trou.disque(*pol(x, y, r * 2, a), 52)
    plein = Traits(W, H, 3)
    for a, c in zip((-44, -22, 0, 22, 44), CATEGORIES):
        if c["glyphe"] != "minerai":
            medaillon(plein, *pol(x, y, r * 2, a), 46, c["glyphe"])
    m = ImageChops.lighter(ImageChops.multiply(m, ImageChops.invert(trou.masque())), plein.masque())
    im.alpha_composite(lumiere(m, OR, AMBRE, ((3, .9), (11, .8), (34, .55)), HALO))
    im.alpha_composite(lumiere(v.masque(), "#F4FFFA", JADE2, ((3, 1.4), (12, 1.3), (40, 1)), "#12A074"))
    return panneau(im, 384, 46, 592, 486)


def panneau(im, x, y, l, h):
    """Plaque de nuit bordee d'un filet d'or, angles rentrants."""
    x, y, l, h, c = x * 2, y * 2, l * 2, h * 2, 26
    pts = [(x + c, y), (x + l - c, y), (x + l - c, y + c), (x + l, y + c), (x + l, y + h - c), (x + l - c, y + h - c), (x + l - c, y + h), (x + c, y + h), (x + c, y + h - c), (x, y + h - c), (x, y + c), (x + c, y + c), (x + c, y)]
    m = Image.new("L", (W, H))
    ImageDraw.Draw(m).polygon(pts, fill=255)
    fond = degrade(bruit(W, H, (300, 90, 8), 17), "#0B0C20", "#171938").convert("RGBA")
    fond.putalpha(m.point(lambda v: v * 222 // 255))
    im.alpha_composite(fond)
    t = Traits(W, H, 2)
    t.ligne(pts, 2.6, 220)
    for a, b in ((x + c / 2, y + c / 2), (x + l - c / 2, y + c / 2), (x + c / 2, y + h - c / 2), (x + l - c / 2, y + h - c / 2)):
        t.disque(a, b, 4.5)
    im.alpha_composite(lumiere(t.masque(), OR, AMBRE, ((3, .8), (12, .6))))
    return im


NX, NY, NR = 262, 288, 176                                  # roue des niveaux


def roue_niveaux():
    """Huit medaillons, du premier en haut au huitieme. L'arc parcouru est en jade, la suite en or eteint."""
    im, x, y, r = nuit(NX + 120, NY, NR), NX * 2, NY * 2, NR * 2
    fait, reste, actuel = Traits(W, H, 3), Traits(W, H, 3), Traits(W, H, 3)
    pas = 45
    for i in range(8):
        a, n = -90 + i * pas, i + 1
        px, py = pol(x, y, r, a)
        disque_sombre(im, px, py, 50, .9)
        t = fait if n < NIVEAU else actuel if n == NIVEAU else reste
        medaillon(t, px, py, 42, None, 255 if n <= NIVEAU else 150)
        t.texte(str(n), px, py - 17, 34, 4.4, 255 if n <= NIVEAU else 150)
        if n < 8:
            t = fait if n < NIVEAU else reste
            t.cercle(x, y, r, 5 if n < NIVEAU else 2.4, 255 if n < NIVEAU else 120, a + 9.5, a + pas - 9.5)
    c = Traits(W, H, 3)
    c.cercle(x, y, 232, 3)
    c.cercle(x, y, 222, 1.4, 170)
    anneau_runes(c, x, y, 198, 21, 22, 2, 215)
    c.cercle(x, y, 174, 2)
    im.alpha_composite(lumiere(c.masque(), OR, AMBRE, ((3, .9), (11, .7), (34, .5)), HALO))
    im.alpha_composite(lumiere(reste.masque(), "#C9B88A", "#8A6A2A", ((4, .6),)))
    im.alpha_composite(lumiere(fait.masque(), JADE, JADE2, ((3, 1), (11, .9), (30, .5)), "#12A074"))
    im.alpha_composite(lumiere(actuel.masque(), "#FFFFFF", JADE2, ((3, 1.5), (12, 1.5), (44, 1.2)), "#12A074"))
    return panneau(im, 512, 46, 464, 486)


def images():
    r = {"fond-b": roue(), "fond-wiki": demi_roue(), "fond-niveaux": roue_niveaux()}
    for i in range(6):
        r[f"vise-{i}"] = vise(i)
    return r


# ------------------------------------------------------------------ pages
CSS = f"""body {{ font-family: Inter, sans-serif; font-size: 15px; line-height: 21px; color: {TEXTE}; }}
.doux {{ color: {DOUX}; }}
.or {{ color: {AMBRE}; }}
.jade {{ color: #7DF0C6; }}
h3 {{ font-size: 14px; line-height: 20px; font-weight: 600; color: {AMBRE}; }}
.quitter {{ position: absolute; right: 48px; top: 8px; height: 30px; display: flex; align-items: center; gap: 9px; padding: 0 6px 0 14px; color: {OR}; background: rgba(11, 13, 34, .85); border: 1px solid {AMBRE}; border-radius: 15px; }}
.touche {{ display: inline-block; font-size: 13px; line-height: 19px; padding: 0 7px; font-weight: 600; color: {NUIT}; background: {AMBRE}; border-radius: 10px; }}
.rappel {{ position: absolute; left: 0; right: 0; bottom: 8px; text-align: center; color: {TEXTE}; }}
.bouton {{ display: flex; align-items: center; justify-content: center; height: 40px; padding: 0 18px; color: {OR}; border: 1px solid {AMBRE}; border-radius: 20px; background: rgba(242, 182, 74, .1); }}
.principal {{ color: #06281D; font-weight: 700; font-size: 17px; background: linear-gradient(#8FF5CF, #35D6A0); border-color: {JADE}; box-shadow: 0 0 18px rgba(53, 214, 160, .55); }}
"""
SORTIE = '<a class="quitter">Fermer<span class="touche">Q</span></a>\n<p class="rappel"><span class="touche">Shift</span> pour quitter</p>'


def menu():
    css = CSS + f""".choix {{ position: absolute; width: 330px; height: 84px; display: flex; align-items: center; }}
.choix div {{ position: relative; }}
.choix b {{ display: block; font-size: 20px; line-height: 26px; font-weight: 600; color: {OR}; text-shadow: 0 0 10px rgba(201, 120, 30, .9); }}
.gauche {{ flex-direction: row-reverse; text-align: right; }}
.vise {{ position: absolute; width: 1024px; height: 576px; opacity: 0; pointer-events: none; }}
.vu .vise, .choix:hover .vise {{ opacity: 1; }}
.vu b, .choix:hover b {{ color: #FFFFFF; text-shadow: 0 0 12px {JADE2}; }}
.vu .doux, .choix:hover .doux {{ color: {JADE}; }}
.titre {{ position: absolute; left: 412px; top: 236px; width: 200px; display: flex; flex-direction: column; align-items: center; }}
.question {{ position: absolute; left: 0; right: 0; top: 24px; text-align: center; font-size: 22px; line-height: 30px; font-weight: 600; color: {OR}; text-shadow: 0 0 10px rgba(201, 120, 30, .9); }}
"""
    ch = ""
    for i, (a, x) in enumerate(zip(ANGLES, ENTREES)):
        px, py = pol(CX, CY, R, a)
        gauche = px < CX
        x0, y0 = (px - 288 if gauche else px - 42), py - 42
        ch += (f'<a class="choix{" gauche" if gauche else ""}{" vu" if i == 1 else ""}" style="left: {x0:.0f}px; top: {y0:.0f}px"><img class="vise" src="vise-{i}.png" style="left: {-x0:.0f}px; top: {-y0:.0f}px">'
               f'<span style="width: 96px; flex: none"></span><div><b>{e(x["titre"])}</b><span class="doux">{e(x["texte"])}</span></div></a>\n')
    return page(TITRE, css, f"""<img class="fond" src="fond-b.png">
<div class="titre">{svg_rune("glyphara", 56, OR, .62)}<div style="height: 4px"></div>{svg_titre(TITRE, 17, "#FFFFFF", .85)}</div>
<p class="question">{e(SOUS_TITRE)}</p>
{ch}{SORTIE}""")


def wiki():
    css = CSS + f""".cat {{ position: absolute; font-size: 17px; height: 46px; display: flex; align-items: center; color: {OR}; }}
.ici {{ color: #FFFFFF; font-weight: 600; text-shadow: 0 0 12px {JADE2}; }}
.corps {{ position: absolute; left: 416px; top: 74px; width: 528px; height: 430px; }}
.tete {{ display: flex; align-items: center; gap: 20px; }}
.barres {{ display: flex; align-items: flex-end; gap: 12px; height: 150px; margin-top: 10px; border-bottom: 1px solid {AMBRE}; }}
.col {{ width: 55px; text-align: center; }}
.barre {{ margin: 4px 8px 0; background: linear-gradient(#C9FFE8, #35D6A0 30%, rgba(53, 214, 160, .18)); border-radius: 3px 3px 0 0; box-shadow: 0 0 10px rgba(53, 214, 160, .5); }}
.pieds {{ display: flex; gap: 12px; margin-top: 4px; }}
.pieds span {{ width: 55px; text-align: center; }}
.pied {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; gap: 12px; }}
"""
    v = [NIVEAUX[n][1].get("IRON_ORE", 0) for n in range(8)]
    barres = "".join(f'<div class="col">{x}&nbsp;%<div class="barre" style="height: {round(118 * x / max(v))}px"></div></div>' if x else '<div class="col doux">0&nbsp;%</div>' for x in v)
    cats = ""
    for a, c in zip((-44, -22, 0, 22, 44), CATEGORIES):
        px, py = pol(-60, 288, 236, a)
        cats += f'<a class="cat{" ici" if c["glyphe"] == "minerai" else ""}" style="left: {px + 36:.0f}px; top: {py - 23:.0f}px">{e(c["nom"])}</a>\n'
    return page("Fer", css, f"""<img class="fond" src="fond-wiki.png">
<div style="position: absolute; left: 206px; top: 40px">{svg_titre("Wiki", 30, "#FFFFFF", .8)}</div>
{cats}<div class="corps"><div class="tete"><img src="o-iron_ore.png" style="width: 72px; height: 72px"><div>{svg_titre("Fer", 30, OR, .8)}</div></div>
<p style="margin-top: 4px">{e(MINERAIS["IRON_ORE"]["texte"])}</p>
<h3 style="margin-top: 16px">Chance par bloc, selon le niveau du générateur</h3>
<div class="barres">{barres}</div><div class="pieds doux">{"".join(f"<span>{n}</span>" for n in range(1, 9))}</div>
<p style="margin-top: 12px">Se mine avec une pioche en pierre ou mieux.</p>
<div class="pied"><a class="bouton">Tous les minerais</a><a class="bouton" style="margin-left: auto">← Cuivre</a><a class="bouton">Redstone →</a></div></div>
{SORTIE}""")


def ameliorations():
    css = CSS + f""".centre {{ position: absolute; left: 182px; top: 226px; width: 160px; display: flex; flex-direction: column; align-items: center; text-align: center; }}
.corps {{ position: absolute; left: 542px; top: 70px; width: 404px; height: 438px; }}
.l {{ display: flex; align-items: center; gap: 12px; height: 33px; }}
.l img {{ width: 26px; height: 26px; }}
.l span {{ flex: 1; }}
.l b {{ font-size: 18px; color: #7DF0C6; width: 30px; text-align: right; }}
.blocs {{ display: flex; gap: 6px; margin-top: 6px; }}
.blocs div {{ width: 52px; height: 60px; text-align: center; border: 1px solid rgba(242, 182, 74, .4); border-radius: 6px; background: rgba(242, 182, 74, .07); }}
.blocs img {{ width: 28px; height: 28px; margin: 5px auto 1px; }}
.prix {{ display: flex; justify-content: space-between; }}
.bas {{ position: absolute; left: 0; right: 0; bottom: 0; display: flex; gap: 12px; }}
"""
    nom = lambda m: e(MINERAIS[m]["nom"])
    ici = "".join(f'<div><img src="o-{m.lower()}.png">{t}</div>' for m, t in taux(NIVEAU) if t)
    g = "".join(f'<div class="l"><img src="o-{m.lower()}.png"><span>{nom(m)}{"" if a else " <i class=or>nouveau</i>"}</span><i class="doux" style="font-style: normal">{f"{a} →" if a else ""}</i><b>{b}</b></div>' for m, a, b in gains(NIVEAU))
    return page("Améliorations", css, f"""<img class="fond" src="fond-niveaux.png">
<div class="centre">{svg_rune("generateur", 46, OR, .7)}<b style="font-size: 18px; margin-top: 8px">Générateur</b><span class="jade">Niveau {NIVEAU}</span></div>
<div class="corps"><h3>Maintenant, sur 100 blocs</h3><div class="blocs">{ici}</div>
<h3 style="margin: 16px 0 4px">Au niveau {NIVEAU + 1}</h3>{g}
<div class="prix" style="margin-top: 14px; font-size: 17px"><span>Prix</span><b class="or">${milliers(NIVEAUX[NIVEAU - 1][0])}</b></div><div class="prix doux"><span>Ton argent</span><span>${milliers(ARGENT)}</span></div>
<div class="bas"><a class="bouton">Retour</a><a class="bouton principal" style="flex: 1">Améliorer</a></div></div>
{SORTIE}""")


# ------------------------------------------------------------------ coffre de repli
PLACES = ((3, 0), (5, 0), (6, 2), (5, 4), (3, 4), (2, 2))   # la meme roue : six cases a egale distance du centre
DOUXC = ((1, .9), (4, .6))


def coffre_fond(l, h, lignes, quoi):
    im = degrade(bruit(l, h, (120, 40, 9), 12), "#090A1B", "#1B1C40").convert("RGBA")
    r_, t = random.Random(5), Traits(l, h, 4)
    for _ in range(70):
        t.disque(r_.uniform(8, l - 8), r_.uniform(8, h - 8), r_.choice((.5, .6, .9)), r_.randrange(60, 170))
    im.alpha_composite(teindre(t.masque(), "#DAD6FF"))
    t, c = Traits(l, h, 4), 12
    t.ligne([(c, 4), (l - c, 4), (l - c, c), (l - 4, c), (l - 4, h - c), (l - c, h - c), (l - c, h - 4), (c, h - 4), (c, h - c), (4, h - c), (4, c), (c, c), (c, 4)], 1.6, 230)
    y = (lignes * 18 + 17) * 2 + 4
    for a, b in ((14, 104), (l - 104, l - 14)) if quoi == "menus" else ((14, l - 14),):
        t.ligne(((a, y), (b, y)), 1, 130)
    if quoi == "menus":
        x, y = l / 2, (17 + 45) * 2
        t.cercle(x, y, 40, 1.6)
        t.cercle(x, y, 26, 1.1, 200)
        anneau_runes(t, x, y, 33, 12, 7, .9, 230, tous=5)
        t.rune("glyphara", x, y, 24, 2.2)
        for i, (c, lg) in enumerate(PLACES):
            px, py = (7 + 18 * c + 9) * 2, (17 + 18 * lg + 9) * 2
            a = math.degrees(math.atan2(py - y, px - x))
            t.ligne((pol(x, y, 42, a), pol(x, y, math.dist((x, y), (px, py)) - 20, a)), 1.5, 220)
            t.cercle(x, y, 76, 1.2, 190, a + 17, a + 43)
            t.cercle(x, y, 81, .7, 130, a + 20, a + 40)
            t.cercle(px, py, 19, 1.5)
            graduations(t, px, py, 20.5, 22.5, 12, 1, 200)
    im.alpha_composite(lumiere(t.masque(), OR, AMBRE, DOUXC))
    return im


def coffre_case(im, x, y, genre):
    with Calque(im) as d:
        d.rounded_rectangle((x + 1, y + 1, x + 34, y + 34), 5, fill=rgb("#05061A", 150), outline=rgb(AMBRE, 80 if genre == "sac" else 130))


def coffre_icone(x):
    t = Traits(32, 32, 8)
    if x:
        t.rune(x["glyphe"], 16, 16, 19, 2.5)
        return lumiere(t.masque(), OR, AMBRE, ((1, .9), (3, .7)))
    t.ligne(((10, 10), (22, 22)), 3)
    t.ligne(((22, 10), (10, 22)), 3)
    return lumiere(t.masque(), "#FFD9D0", "#E0563A", ((1, .9), (3, .8)))


def coffre_niveau(n, etat):
    t = Traits(32, 32, 8)
    t.cercle(16, 16, 13, 1.7)
    t.texte(str(n), 16, 10, 12, 2.1)
    if etat == "actuel":
        d = Traits(32, 32, 8)
        d.disque(16, 16, 13)
        im = teindre(d.masque(), "#178A66", .95)
        im.alpha_composite(lumiere(t.masque(), "#FFFFFF", JADE2, ((1.5, 1.2), (4, 1))))
        return im
    return lumiere(t.masque(), JADE, JADE2, ((1, .8), (3, .5))) if etat == "passe" else teindre(t.masque(), "#A58F5C", .75)


def coffre_bouton(im, x, y, l, h, t, principal):
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((x + 1, y + 2, x + l - 2, y + h - 3), 15, fill=rgb("#35D6A0" if principal else "#1C1A33"), outline=rgb(JADE if principal else AMBRE), width=2)
    if principal:
        with Calque(im) as c:
            c.rounded_rectangle((x + 10, y + 5, x + l - 11, y + 9), 2, fill=rgb("#FFFFFF", 100))
    d.text((x + l / 2, y + h / 2 + 1), t, font=police_mc(16), fill=rgb("#06281D" if principal else OR), anchor="mm")


def coffres():
    from coffre import coffres as monter
    return monter({"fond": coffre_fond, "case": coffre_case, "bouton": coffre_bouton, "lignes": 5, "places": PLACES, "fermer": (8, 4),
                   "icone": coffre_icone, "niveau": coffre_niveau, "titre": OR, "texte": AMBRE, "inventaire": DOUX, "bulle": "#7DF0C6"}, MONDE)


PAGES = {"menu": menu, "wiki": wiki, "ameliorations": ameliorations}
MONDE = ("#0A0A1C", .5)
