#!/usr/bin/env python3
"""Apercus du Lot 4 : les vraies pages de la boutique, dessinees par le moteur de MC GUI pour le joueur d'exemple de MenusTest.

    (cd plugin && mvn package)  puis  python3 design/interface/apercus_lot4.py

apercus/lot4/coffres.png est la maquette validee avant le code ; en-jeu-pages.png et en-jeu-coffres.png viennent d'un vrai client.
"""
import subprocess
import tempfile
from pathlib import Path

from apercus_lot2 import MCGUI, fond
from charte import DESIGN

RACINE = DESIGN.parent
APERCUS = RACINE / "apercus/lot4"
PAGES = RACINE / "plugin/target/pages"
PLAN = {"page-menus": "menus", "page-accueil": "boutique", "page-vente-rayon": "boutique-minerais", "page-vente-article": "boutique-minerais-coal", "page-vente-faite": "boutique-minerais-iron_ingot",
        "page-achat-article": "boutique-terrain-dirt", "page-achat-manque": "boutique-animaux-horse_spawn_egg", "page-achat-decoration": "boutique-decoration-lantern", "page-recoltes": "boutique-recoltes-wheat"}

if __name__ == "__main__":
    APERCUS.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as t:
        fond(2048, 1152).save(Path(t) / "fond.png")
        args = [str(x) for nom, page in PLAN.items() for x in (PAGES / f"{page}.html", APERCUS / f"{nom}.png", 1024, 576, Path(t) / "fond.png", "-")]
        subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *args], check=True)
