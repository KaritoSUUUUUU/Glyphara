#!/usr/bin/env python3
"""Apercus du Lot 3, avant d'ecrire le plugin : paliers d'ile, valeur des blocs, classements.

    python3 design/interface/apercus_lot3.py [dossier]      avec un dossier absolu : y dessine aussi les cas limites

Chiffres et noms : design/interface/lot3.yml. Les pages sont dessinees par le moteur de MC GUI, avec la feuille de style du plugin.
MC GUI ne remplace les valeurs d'un joueur que dans le texte, pas dans les styles : la barre avance donc par crans, une page par cran.
"""
import html
import re
import subprocess
import sys
import tempfile
from pathlib import Path

import yaml
from PIL import Image, ImageDraw, ImageEnhance

from apercus_lot2 import MCGUI, NIVEAUX, bulle, fond, milliers
from charte import DESIGN, GLYPHES, PALETTE, cadre, glyphe, objet, pierre, rgb, texte, tuile_niveau
from rendu_blocs import Vue

RACINE = DESIGN.parent
APERCUS = RACINE / "apercus/lot3"
RESSOURCES = RACINE / "plugin/src/main/resources"
R = yaml.safe_load((DESIGN / "interface/lot3.yml").read_text())
P = R["paliers"]
NEUFS = {
    "palier":     ".......##|.......#.|.....###.|.....#...|...###...|...#.....|.###.....|.#.......|##......#",
    "classement": "....#....|.........|...###...|...#.#...|####.#...|#....#...|#....####|#.......#|##.###.##",
    "valeur":     "..#####..|.#.....#.|#..###..#|.#..#..#.|..#...#..|...#.#...|....#....|.........|..#####..",
}
assert all(len(g) == 89 and g not in GLYPHES.values() for g in NEUFS.values())
GLYPHES.update(NEUFS)

# Ile montree : palier 5, niveau 63 ; puis la meme prete a passer.
ICI, NIVEAU, PRET = 5, 63, 82
EXEMPLES = [("Brindille", 9, 347), ("Tessère", 8, 291), ("Vieux_Galet", 8, 264), ("Lanterne", 8, 218), ("Moussu", 7, 187), ("Obsidia", 7, 152), ("Cairn", 7, 139),
            ("Silex_", 6, 118), ("Fougère", 6, 96), ("Argile", 6, 84)]
SEMAINE = [("Cairn", 7, 41), ("Argile", 6, 33), ("Karito", 5, 27), ("Brindille", 9, 24), ("Lichen", 3, 19), ("Tessère", 8, 16), ("Roseau", 4, 15), ("Moussu", 7, 11),
           ("Pollen", 2, 8), ("Obsidia", 7, 6)]


def e(t):
    return re.sub(r"(?<=\d) (?=\d{3})", "\u00a0", re.sub(r" ([:!?%])", "\u00a0\\1", html.escape(str(t))))


def cote(n):
    c = 2 * P[n - 1]["rayon"] + 1
    return f"{c} × {c}"


def img(f, classe=""):
    return f'<img class="{classe}" src="{f}.png" alt="">'


def niche(f, classe=""):
    return f'<span class="niche {classe}">{img(f)}</span>'


def page(titre, style, corps):
    return f'<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>{e(titre)}</title><meta name="ui:overlay" content="rgba(20, 22, 18, 0.45)"><link rel="stylesheet" href="style.css"><style>{style}</style></head><body>{corps}</body></html>'


ENTETE = ("header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }"
          "header div { flex: 1; }")
CARTE = "background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre);"


# ------------------------------------------------------------------ page du palier
def gains(n):
    """Ce que le palier n ajoute au precedent : [(glyphe, titre, detail)]."""
    a, b = P[n - 2], P[n - 1]
    r = [("agrandir", f"Île de {cote(n)}", f"{cote(n - 1)} aujourd'hui")]
    if b["membres"] > a["membres"]:
        r.append(("ami", f"{b['membres']} membres", f"{a['membres']} aujourd'hui"))
    if n < 8:
        r.append(("generateur", f"Générateur {n + 1}", "Son achat devient possible"))
    return r


def page_palier(n, niveau, generateur, argent=0):
    suite = P[n]
    pret = niveau >= suite["ile"] and generateur >= suite["generateur"] and argent >= suite["prix"]
    style = ENTETE + """
        .stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 24px 28px; }
        .frise { display: flex; justify-content: space-between; position: relative; margin: 16px 0 14px; }
        .frise::before { content: ""; position: absolute; left: 20px; right: 20px; top: 20px; height: 4px; background: var(--taille); }
        .pas { position: relative; width: 48px; height: 44px; display: grid; place-items: center; background: var(--basalte); color: var(--calcaire-ombre); box-shadow: inset 4px 4px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); }
        .fait { color: var(--jade-vif); }
        .la { background: var(--jade); color: var(--craie); box-shadow: inset 2px 2px 0 var(--jade-vif), inset -2px -2px 0 #0E5A41; }
        .deux { display: flex; gap: 12px; }
        .bloc { width: 422px; height: 232px; padding: 14px 16px; """ + CARTE + """ }
        .bloc h3 { font-size: 16px; font-weight: 400; color: var(--encre-douce); margin-bottom: 12px; }
        .ligne { display: flex; align-items: center; gap: 14px; height: 48px; margin-bottom: 10px; }
        .ligne div { flex: 1; }
        .ligne .doux { display: block; }
        .ligne .manque { color: var(--rouille); }
        .crans { display: flex; gap: 4px; margin-top: 2px; }
        .crans i { width: 34px; height: 16px; background: var(--calcaire-ombre); box-shadow: inset 2px 2px 0 var(--taille); }
        .crans .plein { background: var(--jade); box-shadow: inset 2px 2px 0 #45B68D, inset -2px -2px 0 #0E5A41; }
        .bas { position: absolute; left: 28px; right: 28px; bottom: 24px; display: flex; gap: 12px; }
        .bas .fin { margin-left: auto; width: 300px; }"""
    frise = "".join(f'<span class="pas {"la" if i == n else "fait" if i < n else ""}">{i}</span>' for i in range(1, 11))
    ile_ok = niveau >= suite["ile"]
    crans = min(10, 10 * niveau // suite["ile"])
    barre = '<div class="crans">' + "".join(f'<i class="{"plein" if i < crans else ""}"></i>' for i in range(10)) + "</div>"
    reste = suite["ile"] - niveau

    def condition(ok, g, titre, detail):
        return (f'<div class="ligne">{niche("g-valide-jade" if ok else f"g-{g}-craie")}<div>{e(titre)}<span class="doux{"" if ok else " manque"}">{e(detail)}</span></div></div>')

    if suite["prix"]:
        payer = condition(argent >= suite["prix"], "regle", f"${milliers(suite['prix'])}", f"Tu as ${milliers(argent)}")
    else:
        ok = generateur >= suite["generateur"]
        payer = condition(ok, "generateur", f"Générateur niveau {suite['generateur']}", "C'est fait" if ok else f"Le tien est au niveau {generateur}")
    cond = payer + condition(ile_ok, "valeur", f"Île niveau {suite['ile']}", f"La tienne est au niveau {niveau}" if ile_ok else f"Encore {reste} niveaux") + barre
    gain = "".join(f'<div class="ligne">{niche(f"g-{g}-jade")}<div>{e(t)}<span class="doux">{e(d)}</span></div></div>' for g, t, d in gains(n + 1))
    bouton = '<a class="bouton principal fin">Passer le palier</a>' if pret else '<span class="bouton eteint fin">Passer le palier</span>'
    return page("Palier", style, f"""<div class="stele"><header>{niche("g-palier-jade")}<div><h1>Palier {n}, {P[n - 1]["nom"]}</h1>
        <p class="doux">Ton île : niveau {niveau}, {cote(n)} blocs, 4 membres sur {P[n - 1]["membres"]}.</p></div></header>
        <div class="frise">{frise}</div>
        <div class="deux"><div class="bloc"><h3>{e(f"Pour le palier {n + 1}, {suite['nom']}")}</h3>{cond}</div><div class="bloc"><h3>Tu gagnes</h3>{gain}</div></div>
        <div class="bas"><a class="bouton">Retour</a><a class="bouton">Valeur des blocs</a><a class="bouton">Classement</a>{bouton}</div></div>""")


# ------------------------------------------------------------------ classements
LIGNE = """
        .rang { display: flex; align-items: center; gap: 12px; }
        .rang b { font-weight: 400; width: 34px; height: 26px; line-height: 26px; text-align: center; color: var(--calcaire-clair); background: var(--basalte); }
        .rang .haut { color: var(--encre); background: var(--laiton); }
        .rang span { flex: 1; }
        .rang .doux { flex: none; width: 92px; }
        .rang em { font-style: normal; width: 64px; text-align: right; }
        .moi { color: #0F6A4B; } .moi .doux { color: #0F6A4B; }"""


def rangs(liste, plus="", moi=None):
    return "".join(f'<div class="rang{" moi" if nom == moi else ""}"><b class="{"haut" if i < 3 else ""}">{i + 1}</b><span>{e(nom)}</span><span class="doux">palier {p}</span>'
                   f'<em>{plus}{v}</em></div>' for i, (nom, p, v) in enumerate(liste))


def page_mur(glyphe_, titre, sous, liste, plus=""):
    return page(titre, ENTETE + LIGNE + """
        .stele { left: 0; top: 0; width: 512px; height: 512px; padding: 22px 26px; clip-path: none; }
        .rang { height: 37px; }
        .rangs { margin-top: 12px; }""",
                f'<div class="stele"><header>{niche(f"g-{glyphe_}-jade")}<div><h1>{e(titre)}</h1><p class="doux">{e(sous)}</p></div></header>'
                f'<div class="rangs">{rangs(liste, plus)}</div></div>')


def page_classement():
    return page("Classement", ENTETE + LIGNE + """
        .stele { left: 52px; top: 16px; width: 920px; height: 544px; padding: 22px 28px; }
        .deux { display: flex; gap: 32px; margin-top: 10px; }
        .deux > div { width: 412px; }
        h3 { font-size: 16px; font-weight: 400; color: var(--encre-douce); margin-bottom: 4px; }
        .rang { height: 31px; }
        .bas { position: absolute; left: 28px; right: 28px; bottom: 22px; display: flex; align-items: center; gap: 20px; }""",
                f'<div class="stele"><header>{niche("g-classement-jade")}<div><h1>Classement</h1><p class="doux">Mis à jour toutes les cinq minutes.</p></div></header>'
                f'<div class="deux"><div><h3>Niveau d\'île</h3>{rangs(EXEMPLES)}</div><div><h3>Niveaux gagnés cette semaine</h3>{rangs(SEMAINE, "+", "Karito")}</div></div>'
                f'<div class="bas"><a class="bouton">Retour</a><p>Ton île : 14e, niveau {NIVEAU}. Troisième cette semaine.</p></div></div>')


# ------------------------------------------------------------------ /menus et wiki
def page_menus():
    entrees = [("prairie", "Mon île", "Y retourner, ou la créer."), ("palier", "Palier d'île", "Agrandir l'île et l'équipe."),
               ("generateur", "Améliorations", "Ton générateur, niveau 1 à 8."), ("classement", "Classement", "Les îles les plus hautes."),
               ("pioche", "Premiers pas", "Le tutoriel, en 8 étapes."), ("wiki", "Le wiki", "Paliers, minerais, valeurs."),
               ("regle", "Les règles", "Six règles, une minute."), ("coffre", "Menus en coffre", "Pour jouer avec un shader.")]
    assert all(len(t) <= 34 for _, _, t in entrees)
    return page("Glyphara", ENTETE + ".stele { left: 52px; top: 56px; width: 920px; height: 464px; padding: 24px 28px; } .grille { display: flex; flex-wrap: wrap; gap: 12px; margin-top: 14px; }"
                ".choix { display: flex; align-items: center; gap: 16px; width: 422px; height: 68px; padding: 0 12px; " + CARTE + " } .choix .doux { display: block; }",
                f'<div class="stele"><header>{niche("g-glyphara-jade")}<div><h1>Glyphara</h1><p class="doux">{e("Que veux-tu faire ?")}</p></div></header><div class="grille">' +
                "".join(f'<a class="choix">{niche(f"g-{g}-jade")}<div>{e(t)}<span class="doux">{e(d)}</span></div></a>' for g, t, d in entrees) + f'</div>{img("mousse-bas", "mousse-b")}</div>')


RUBRIQUES = [("prairie", "Îles"), ("palier", "Paliers"), ("generateur", "Générateur"), ("minerai", "Minerais"), ("valeur", "Valeurs"), ("pioche", "Premiers pas"), ("commande", "Commandes")]
TEXTES = {"Îles": ("3 fiches", "Les trois ruines de départ."), "Paliers": ("10 fiches", "Conditions et gains."), "Générateur": ("8 fiches", "Ses niveaux, leurs taux."),
          "Minerais": ("9 fiches", "Où les trouver, et quand."), "Valeurs": ("5 fiches", "Ce que rapporte chaque bloc."), "Premiers pas": ("8 fiches", "Le tutoriel, à relire."),
          "Commandes": ("12 fiches", "Celles qui te serviront.")}


def wiki(ici, contenu, plus=""):
    volet = re.search(r"<style>(.*?)</style>", (RACINE / "plugin/target/pages/wiki-niveau-6.html").read_text(), re.S)[1]
    nav = "".join(f'<a class="rub{" actif" if n == ici else ""}">{niche(f"g-{g}-" + ("jade" if n == ici else "craie"))}<span>{n}</span></a>' for g, n in RUBRIQUES)
    return page(ici, volet + plus, f'<div class="stele"><nav><h1>Wiki</h1>{nav}<a class="bouton">Accueil</a></nav><section class="volet">{contenu}</section>{img("mousse-bas", "mousse-b")}</div>')


def wiki_accueil():
    cartes = "".join(f'<a class="carte">{niche(f"g-{g}-jade")}<div class="nom">{n}<span class="doux">{TEXTES[n][0]}</span></div><p>{e(TEXTES[n][1])}</p></a>' for g, n in RUBRIQUES)
    return page("Wiki", ENTETE + ".stele { left: 52px; top: 54px; width: 920px; height: 468px; padding: 24px 28px; } .grille { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 18px; }"
                ".carte { position: relative; width: 206px; height: 148px; padding: 14px 10px; " + CARTE + " } .nom { position: absolute; left: 62px; top: 12px; } .nom .doux { display: block; }"
                ".carte p { margin-top: 16px; } .cherche { background: none; border-color: var(--calcaire-ombre); box-shadow: none; }",
                f'<div class="stele"><header>{niche("g-wiki-jade")}<div><h1>Wiki</h1><p class="doux">55 fiches, tirées des réglages du serveur.</p></div></header><div class="grille">{cartes}'
                f'<div class="carte cherche">{niche("g-chercher-craie")}<div class="nom">Chercher</div><p><code>/wiki fer</code> dans le chat.</p></div></div>{img("mousse-bas", "mousse-b")}</div>')


def wiki_paliers():
    def court(n, p):
        return "Le départ" if n == 1 else f"Île niv. {p['ile']}, " + (f"${p['prix'] // 1000} 000" if p["prix"] else f"gén. {p['generateur']}")
    cartes = "".join(f'<a class="carte">{niche(f"n-{n}")}<div>{p["nom"]}<span class="doux">{court(n, p)}</span></div></a>' for n, p in enumerate(P, 1))
    return wiki("Paliers", '<h2>Paliers</h2><p class="doux">Dix étapes pour ton île. Chacune l\'agrandit.</p><div class="grille" style="margin-top: 18px">' + cartes + "</div>",
                ".volet .carte { width: 310px; height: 62px; }")


def wiki_valeurs():
    f = R["valeurs"]["metaux"]
    cartes = "".join(f'<div class="carte fixe">{img("o-" + b)}<div>{R["noms"][b]}<span class="doux">{milliers(v)} points</span></div></div>' for b, v in f["blocs"].items())
    a, b = map(milliers, R["seuils"])
    return wiki("Valeurs", f'<div class="titre"><span class="niche">{img("o-iron_block", "objet")}</span><div><h2>{f["nom"]}</h2><p>En blocs, posés sur ton île.</p></div></div>'
                f'<p class="detail">{e(f"{R["points-par-niveau"]} points font un niveau d\'île")}</p><div class="grille objets">{cartes}</div>'
                f'<p class="fait">{e(f"Un même bloc compte plein jusqu'à {a}, à moitié jusqu'à {b}, puis plus du tout.")}</p>'
                '<div class="bas"><a class="bouton">Toutes les valeurs</a><a class="bouton fin">← Décoration</a><a class="bouton">Machines →</a></div>')


def pages():
    with tempfile.TemporaryDirectory() as t:
        t = Path(t)
        for f in (RESSOURCES / "pages").iterdir():
            (t / f.name).write_bytes(f.read_bytes())
        for nom in NEUFS:
            for s, c in (("jade", "jade-vif"), ("craie", "craie")):
                glyphe(nom, PALETTE[c], 4).save(t / f"g-{nom}-{s}.png")
        for n in range(1, 11):
            tuile_niveau(n, "passe").save(t / f"n-{n}.png")
        for b in R["valeurs"]["metaux"]["blocs"]:
            objet(b, 112).save(t / f"o-{b}.png")
        fond(2048, 1152).save(t / "fond.png")
        a_faire = {"page-palier": page_palier(ICI, NIVEAU, 5), "page-palier-pret": page_palier(ICI, PRET, 6), "page-classement": page_classement(), "page-menus": page_menus(),
                   "wiki-accueil": wiki_accueil(), "wiki-paliers": wiki_paliers(), "wiki-valeurs": wiki_valeurs()}
        if len(sys.argv) > 1:       # trois gains, puis un palier qui se paie
            a_faire |= {f"{sys.argv[1]}/palier-6-vers-7": page_palier(6, 97, 6), f"{sys.argv[1]}/palier-8-vers-9": page_palier(8, 214, 8, 23400), f"{sys.argv[1]}/palier-1": page_palier(1, 0, 1)}
        murs = {"mur-niveau": page_mur("classement", "Meilleures îles", "Niveau d'île", EXEMPLES), "mur-semaine": page_mur("palier", "Cette semaine", "Niveaux gagnés depuis lundi", SEMAINE, "+")}
        args = []
        for nom, h in {**a_faire, **murs}.items():
            (t / f"{Path(nom).name}.html").write_text(h)
            l, ht, f = (512, 512, "-") if nom in murs else (1024, 576, t / "fond.png")
            args += [t / f"{Path(nom).name}.html", (t if nom in murs else APERCUS) / f"{nom}.png", l, ht, f, "-"]
        subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *map(str, args)], check=True)
        return [Image.open(t / f"{n}.png").convert("RGBA") for n in murs]


# ------------------------------------------------------------------ menu coffre, 9 x 4
def fond_palier(pret):
    k, lignes = 2, 4
    l, h = 176 * k, (114 + lignes * 18) * k
    im = Image.new("RGBA", (l, h))
    tuile = pierre(64, (PALETTE["calcaire"], "#BCB49E", "#CDC6B2"), 4, 9, .8)
    for x in range(0, l, 64):
        for y in range(0, h, 64):
            im.paste(tuile, (x, y))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb(PALETTE["encre"]), width=2)
    for r, c in (((2, 2, l - 3, 5), "calcaire-clair"), ((2, 2, 5, h - 3), "calcaire-clair"), ((2, h - 6, l - 3, h - 3), "taille"), ((l - 6, 2, l - 3, h - 3), "taille")):
        d.rectangle(r, fill=rgb(PALETTE[c]))

    def case(c, y, couleur):
        x = (7 + 18 * c) * k
        cadre(im, x, y, 18 * k, 18 * k, True)
        d.rectangle((x + 2, y + 2, x + 18 * k - 3, y + 18 * k - 3), fill=rgb(couleur))

    def bouton(c, n, t, couleur, clair, ombre, encre):
        x, y, lb, hb = (7 + 18 * c) * k + 1, (17 + 54) * k + 1, 18 * n * k - 2, 18 * k - 2
        d.rectangle((x, y, x + lb - 1, y + hb - 1), fill=rgb(PALETTE["encre"]))
        d.rectangle((x + 2, y + 2, x + lb - 3, y + hb - 3), fill=rgb(ombre))
        d.rectangle((x + 2, y + 2, x + lb - 5, y + hb - 5), fill=rgb(clair))
        d.rectangle((x + 4, y + 4, x + lb - 5, y + hb - 5), fill=rgb(couleur))
        if t:
            texte(d, x + lb / 2, y + hb / 2 + 1, t, 16, encre, "mm")

    for c in range(9):
        case(c, 17 * k, PALETTE["basalte"])
        if c != 6:
            case(c, (17 + 36) * k, "#B3AB96" if c < 6 else PALETTE["basalte"])
    texte(d, 8 * k, (17 + 27) * k + 1, "Il te faut", 16, PALETTE["encre"], "lm")
    texte(d, (8 + 54) * k, (17 + 27) * k + 1, "Tu gagnes", 16, PALETTE["encre"], "lm")
    basalte = (PALETTE["basalte"], "#6A6353", "#1F1C17", PALETTE["craie"])
    bouton(0, 3, "Retour", *basalte)
    bouton(3, 6, "Passer le palier", *((PALETTE["jade"], "#45B68D", "#0E5A41", PALETTE["craie"]) if pret else (PALETTE["calcaire-ombre"], PALETTE["taille"], PALETTE["taille"], PALETTE["encre-douce"])))
    for lg in range(4):
        for c in range(9):
            case(c, ((lignes * 18 + 30 + 18 * lg) if lg < 3 else (lignes * 18 + 88)) * k, "#B3AB96")
    return im


def coffre(niveau, generateur):
    suite = P[ICI]
    pret = niveau >= suite["ile"] and generateur >= suite["generateur"]
    im = fond_palier(pret)
    im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    d = ImageDraw.Draw(im)
    texte(d, 32, 22, f"Palier {ICI}, {P[ICI - 1]['nom']}", 32, PALETTE["encre"])
    texte(d, 32, (4 * 18 + 20) * 4 - 2, "Inventaire", 32, "#404040")

    def poser(c, lg, icone, n=1, creux=0):
        x, y = (8 + 18 * c) * 4, (18 + 18 * lg) * 4
        im.alpha_composite(icone, (x + creux, y + creux))
        if n > 1:
            texte(d, x + 68, y + 64, str(n), 32, "#FFFFFF", "rs", "#3F3F3F")

    for i in range(2, 11):
        poser(i - 2, 0, tuile_niveau(i, "passe" if i < ICI else "actuel" if i == ICI else "futur").resize((64, 64), Image.NEAREST))
    poser(0, 2, objet("lava_bucket", 64), suite["generateur"])
    poser(1, 2, objet("stone_bricks", 64), suite["ile"])
    for c, (o, n) in enumerate((("grass_block", 1), ("lava_bucket", suite["generateur"] + 1))):
        poser(3 + c, 2, objet(o, 64), n)
    for c, g in ((7, "valeur"), (8, "classement")):
        t = Image.new("RGBA", (64, 64))
        t.alpha_composite(glyphe(g, PALETTE["craie"], 4), (14, 14))
        poser(c, 2, t)
    return im


def coffres():
    nom = f"Passer au palier {ICI + 1}, {P[ICI]['nom']}"
    cas = [(coffre(NIVEAU, 5), bulle([(nom, PALETTE["jade-vif"]), (f"Générateur niveau {P[ICI]['generateur']} : le tien est au 5", "#E08A76"),
                                      (f"Île niveau {P[ICI]['ile']} : encore {P[ICI]['ile'] - NIVEAU} niveaux", "#E08A76")])),
           (coffre(PRET, 6), bulle([(nom, PALETTE["jade-vif"])] + [(t, PALETTE["calcaire-clair"]) for _, t, _ in gains(ICI + 1)] + [("Clique pour passer.", PALETTE["laiton"])]))]
    im = fond(50 + 160 * 4 + 80 + max(b.width for _, b in cas) + 50, 1600).convert("RGBA")
    for i, (m, b) in enumerate(cas):
        x0, y0 = 50, 40 + 780 * i
        im.alpha_composite(m, (x0, y0))
        x, y = x0 + 160 * 4, y0 + (17 + 62) * 4
        im.alpha_composite(b, (x + 80, y - b.height + 60))
        ImageDraw.Draw(im).polygon([(x, y), (x, y + 34), (x + 8, y + 27), (x + 14, y + 40), (x + 20, y + 37), (x + 14, y + 25), (x + 25, y + 25)], fill="white", outline="black")
    im.convert("RGB").save(APERCUS / "coffre-palier.png")


# ------------------------------------------------------------------ murs au spawn
def spawn(murs):
    """La plateforme du Lot 0 (17 x 17 briques de pierre) et deux steles de 6 x 6 qui portent chacune un mur de 4 x 4 cartes."""
    m = {(x, 0, z): "stone_bricks" for x in range(17) for z in range(8)}
    for x0 in (1, 10):
        for x in range(6):
            for y in range(6):
                bord = x in (0, 5) or y in (0, 5)
                angle = x in (0, 5) and y in (0, 5)
                m[x0 + x, 1 + y, 1] = "chiseled_stone_bricks" if angle else ("mossy_stone_bricks" if (3 * x + 5 * y + x0) % 4 == 0 else "stone_bricks") if bord else "smooth_stone"
            m[x0 + x, 1, 2] = "stone_brick_stairs[facing=north,half=bottom,shape=straight]" if 0 < x < 5 else "polished_andesite"
        for x in (0, 5):
            m[x0 + x, 2, 2] = "lantern"
    for x, b in ((7, "moss_carpet"), (9, "moss_carpet"), (0, "moss_carpet"), (16, "moss_carpet")):
        m[x, 1, 1] = b
    m[8, 1, 1], m[8, 2, 1] = "chiseled_stone_bricks", "campfire[lit=true]"
    px = 148
    v = Vue(m, lambda n: (145, 189, 89), lacet=12, tangage=10, px=px)
    im = v.image(marge=60)
    for (x0, _), page_ in zip(((2, 0), (11, 0)), murs):
        (ax, ay), (bx, by), (cx, cy) = (v.repere(p) for p in ((x0, 6, 2.03), (x0 + 4, 6, 2.03), (x0, 2, 2.03)))
        page_ = ImageEnhance.Brightness(page_).enhance(.97)
        ux, uy, vx, vy = (bx - ax) / page_.width, (by - ay) / page_.width, (cx - ax) / page_.height, (cy - ay) / page_.height
        det = ux * vy - uy * vx
        ia, ib, ic, id_ = vy / det, -vx / det, -uy / det, ux / det
        im.alpha_composite(page_.transform(im.size, Image.AFFINE, (ia, ib, -ia * ax - ib * ay, ic, id_, -ic * ax - id_ * ay), Image.BICUBIC))
    im = im.crop(im.getbbox())
    ciel = Image.new("RGB", (im.width + 80, im.height + 80))
    d = ImageDraw.Draw(ciel)
    for y in range(ciel.height):
        k = y / ciel.height
        d.line((0, y, ciel.width, y), fill=tuple(round(a + (b - a) * k) for a, b in zip((104, 138, 160), (190, 205, 205))))
    ciel.paste(im, (40, 40), im)
    ciel.save(APERCUS / "murs-spawn.png")


if __name__ == "__main__":
    APERCUS.mkdir(parents=True, exist_ok=True)
    coffres()
    spawn(pages())
    print("apercus ecrits dans", APERCUS)
