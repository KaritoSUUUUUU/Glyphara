#!/usr/bin/env python3
"""Apercus du Lot 2, d'apres ce que le lot livre.

    (cd plugin && mvn package)  puis  python3 design/interface/apercus_lot2.py [dossier]

Les pages sont celles du plugin (plugin/target/pages, ecrites par les tests), dessinees par le moteur de MC GUI.
Le menu du generateur est une image simulee : fond, icones et taux du lot, places comme le jeu les place.
Avec un dossier, toutes les pages du wiki y sont aussi dessinees.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import yaml
from PIL import Image, ImageDraw, ImageEnhance

from charte import DESIGN, PALETTE, bloc, fond_generateur, glyphe, police, rgb, texte, tuile_niveau

RACINE = DESIGN.parent
APERCUS = RACINE / "apercus/lot2"
PAGES = RACINE / "plugin/target/pages"
MCGUI = RACINE / "livraisons/lot0b-mcgui/volume/plugins/MCGUI-0.9.1.jar"
REGLAGES = yaml.safe_load((RACINE / "livraisons/lot2-generateur-wiki/volume/plugins/SuperiorSkyblock2/modules/upgrades/config.yml").read_text())
NIVEAUX = list(REGLAGES["upgrades"]["generator-rates"].values())
MIN = yaml.safe_load((RACINE / "plugin/src/main/resources/textes/wiki.yml").read_text())["minerais"]


def taux(n):
    """[(bloc, taux)] du niveau n, dans l'ordre du menu."""
    t = NIVEAUX[n - 1]["generator-rates"]["normal"]
    return [(m, t.get(m, 0)) for m in MIN]


def fond(l, h):
    im = Image.open(RACINE / "apercus/lot1/ile-prairie.png").convert("RGB")
    k = max(l / im.width, h / im.height)
    im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
    x, y = (im.width - l) // 2, (im.height - h) // 2
    return ImageEnhance.Brightness(im.crop((x, y, x + l, y + h))).enhance(.5)


# ------------------------------------------------------------------ menu du generateur
def milliers(n):
    return f"{n:,}".replace(",", " ")


def menu_generateur(niveau):
    dernier = niveau == len(NIVEAUX)
    im = fond_generateur(dernier)
    im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    d = ImageDraw.Draw(im)
    texte(d, 32, 22, f"Générateur, niveau {niveau}", 32, PALETTE["encre"])
    texte(d, 32, (6 * 18 + 20) * 4 - 2, "Inventaire", 32, "#404040")

    def poser(c, lg, icone, n=1):
        x, y = (8 + 18 * c) * 4, (18 + 18 * lg) * 4
        im.alpha_composite(icone, (x, y))
        if n > 1:
            texte(d, x + 68, y + 64, str(n), 32, "#FFFFFF", "rs", "#3F3F3F")

    for i in range(1, 9):
        t = tuile_niveau(i, "passe" if i < niveau else "actuel" if i == niveau else "futur")
        poser(i - 1, 0, t.resize((64, 64), Image.NEAREST))
    g = Image.new("RGBA", (64, 64))
    g.alpha_composite(glyphe("wiki", PALETTE["craie"], 4), (14, 14))
    poser(8, 0, g)
    for lg, n in ((2, niveau), (4, niveau + 1)):
        if n <= 8:
            for c, (m, t) in enumerate(taux(n)):
                if t:
                    poser(c, lg, bloc(m.lower(), 64), t)
    return im


def bulle(lignes):
    """Infobulle du jeu, agrandie 4 fois."""
    f = police(32)
    l, h = int(max(f.getlength(t) for t, _ in lignes)) + 32, 40 * len(lignes) + 32
    im = Image.new("RGBA", (l, h), rgb("#100010", 244))
    d = ImageDraw.Draw(im)
    d.rectangle((4, 4, l - 5, h - 5), outline=rgb("#2B0B66"), width=4)
    for i, (t, c) in enumerate(lignes):
        texte(d, 16, 18 + 40 * i, t, 32, c, ombre="#1A1A1A")
    return im


def coffres():
    lignes = [("Passer au niveau 6", PALETTE["jade-vif"])]
    for (m, x), (_, y) in zip(taux(5), taux(6)):
        if y > x:
            lignes.append((f"{MIN[m]['nom']} : {x} → {y}" if x else f"{MIN[m]['nom']} : {y}, nouveau", PALETTE["calcaire-clair"]))
    lignes.append((f"Prix : ${milliers(int(NIVEAUX[4]['price']))}", PALETTE["laiton"]))
    lignes.append(("Ton argent : $23 400", PALETTE["calcaire-clair"]))
    m, t = menu_generateur(5), bulle(lignes)
    im = fond(1280, 1000).convert("RGBA")
    im.alpha_composite(m, (80, 56))
    x, y = 80 + 152 * 4, 56 + (17 + 99) * 4
    im.alpha_composite(t, (x + 44, y - t.height + 40))
    d = ImageDraw.Draw(im)      # curseur
    d.polygon([(x, y), (x, y + 34), (x + 8, y + 27), (x + 14, y + 40), (x + 20, y + 37), (x + 14, y + 25), (x + 25, y + 25)], fill="white", outline="black")
    im.convert("RGB").save(APERCUS / "coffre-generateur.png")
    im = fond(1560, 1000).convert("RGBA")
    im.alpha_composite(menu_generateur(1), (50, 56))
    im.alpha_composite(menu_generateur(8), (806, 56))
    im.convert("RGB").save(APERCUS / "coffre-generateur-1-et-8.png")


# ------------------------------------------------------------------ pages
def pages(tout):
    with tempfile.TemporaryDirectory() as t:
        fond(2048, 1152).save(f"{t}/fond.png")
        voulues = {"page-menus": "menus", "wiki-accueil": "wiki", "wiki-categorie": "wiki-minerais", "wiki-fiche": "wiki-fer", "wiki-fiche-niveau": "wiki-niveau-6",
                   "wiki-fiche-ile": "wiki-prairie"}
        a_faire = [(p, APERCUS / f"{nom}.png") for nom, p in voulues.items()]
        if tout:
            a_faire += [(f.stem, Path(tout) / f"{f.stem}.png") for f in sorted(PAGES.glob("wiki*.html"))]
        args = [str(x) for p, ou in a_faire for x in (PAGES / f"{p}.html", ou, 1024, 576, f"{t}/fond.png", "-")]
        subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *args], check=True)


if __name__ == "__main__":
    APERCUS.mkdir(parents=True, exist_ok=True)
    coffres()
    pages(sys.argv[1] if len(sys.argv) > 1 else None)
    print("apercus ecrits dans", APERCUS)
