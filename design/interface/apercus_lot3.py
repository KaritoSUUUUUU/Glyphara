#!/usr/bin/env python3
"""Apercus du Lot 3, d'apres ce que le lot livre : palier, classement, valeurs, murs du spawn.

    (cd plugin && mvn package)  puis  python3 design/interface/apercus_lot3.py [dossier]

Les pages sont celles du plugin (plugin/target/pages, ecrites par les tests), dessinees par le moteur de MC GUI.
Le menu du palier en coffre est une image simulee : fond et icones du lot, places comme le jeu les place.
Avec un dossier, toutes les pages du palier et du wiki y sont aussi dessinees.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import yaml
from PIL import Image, ImageDraw, ImageEnhance

from apercus_lot2 import MCGUI, PAGES, bulle, fond
from charte import DESIGN, PALETTE, fond_palier, glyphe, objet, texte, tuile_niveau
from rendu_blocs import Vue

RACINE = DESIGN.parent
APERCUS = RACINE / "apercus/lot3"
P = yaml.safe_load((RACINE / "plugin/src/main/resources/paliers.yml").read_text())["paliers"]
MOTS = yaml.safe_load((RACINE / "plugin/src/main/resources/textes/palier.yml").read_text())
ICI = 5     # palier montre, comme dans MenusTest


def pages(tout):
    voulues = {"page-palier": "palier-5_menus", "page-palier-pret": "apercu-palier-pret", "page-palier-dernier": "palier-10", "page-classement": "apercu-classement", "page-menus": "menus", "wiki-accueil": "wiki",
               "wiki-paliers": "wiki-paliers", "wiki-palier": "wiki-autel", "wiki-valeurs": "wiki-valeurs", "wiki-valeur": "wiki-valeur-metaux"}
    a_faire = [(p, APERCUS / f"{nom}.png") for nom, p in voulues.items()]
    if tout:
        a_faire += [(f.stem, Path(tout) / f"{f.stem}.png") for m in ("palier-*", "classement*", "wiki*") for f in sorted(PAGES.glob(f"{m}.html")) if "_" not in f.stem]
    with tempfile.TemporaryDirectory() as t:
        fond(2048, 1152).save(f"{t}/fond.png")
        args = [str(x) for p, ou in a_faire for x in (PAGES / f"{p}.html", ou, 1024, 576, f"{t}/fond.png", "-")]
        murs = [Path(t) / f"{n}.png" for n in ("apercu-mur-niveau", "apercu-mur-semaine")]
        args += [str(x) for m in murs for x in (PAGES / f"{m.stem}.html", m, 512, 512, "-", "-")]
        subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *args], check=True)
        return [Image.open(m).convert("RGBA") for m in murs]


# ------------------------------------------------------------------ menu coffre, 9 x 4 : voir MenuPalier
def coffre(etat, ici):
    im = fond_palier(etat)
    im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    d = ImageDraw.Draw(im)
    texte(d, 32, 22, f"Palier {ici}, {P[ici - 1]['nom']}", 32, PALETTE["encre"])
    texte(d, 32, (4 * 18 + 20) * 4 - 2, "Inventaire", 32, "#404040")

    def poser(c, lg, icone, n=1):
        x, y = (8 + 18 * c) * 4, (18 + 18 * lg) * 4
        im.alpha_composite(icone, (x, y))
        if n > 1:
            texte(d, x + 68, y + 64, str(n), 32, "#FFFFFF", "rs", "#3F3F3F")

    for i in range(2, 11):
        poser(i - 2, 0, tuile_niveau(i, "passe" if i < ici else "actuel" if i == ici else "futur").resize((64, 64), Image.NEAREST))
    if ici < 10:
        suite = P[ici]
        poser(0, 2, objet("lava_bucket", 64), suite["generateur"])
        poser(1, 2, objet("stone_bricks", 64), suite["niveau"])
        poser(3, 2, objet("grass_block", 64))
        poser(4, 2, objet("lava_bucket", 64), ici + 2)
    else:
        poser(0, 2, objet("beacon", 64))
    for c, g in ((7, "valeur"), (8, "classement")):
        t = Image.new("RGBA", (64, 64))
        t.alpha_composite(glyphe(g, PALETTE["craie"], 4), (14, 14))
        poser(c, 2, t)
    return im


def coffres():
    suite, avant = P[ICI], P[ICI - 1]
    mot = lambda cle, **v: MOTS[cle].format(**v)
    minuscule = lambda s: s[0].lower() + s[1:]
    titre = (mot("passer", palier=ICI + 1, nom=suite["nom"]), PALETTE["jade-vif"])
    clair, laiton = PALETTE["calcaire-clair"], PALETTE["laiton"]
    cote = lambda p: 2 * p["rayon"] + 1
    cas = [(coffre("attente", ICI), bulle([titre, (mot("condition-generateur", niveau=suite["generateur"]) + " :", clair), (minuscule(mot("manque-generateur", niveau=5)), laiton),
                                           (f"{mot('condition-niveau', niveau=suite['niveau'])} : {minuscule(mot('manque-niveau', reste=suite['niveau'] - 63))}", laiton)])),
           (coffre("pret", ICI), bulle([titre, (mot("gain-taille", cote=cote(suite)), clair), (mot("gain-generateur", niveau=ICI + 2), clair), (MOTS["clique"], laiton)]))]
    assert suite["membres"] == avant["membres"]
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
    spawn(pages(sys.argv[1] if len(sys.argv) > 1 else None))
    print("apercus ecrits dans", APERCUS)
