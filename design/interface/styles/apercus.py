#!/usr/bin/env python3
"""Apercus des trois styles de menus, dessines par le vrai moteur de MC GUI. Rien n'est integre au plugin.

    python3 design/interface/styles/apercus.py [a|b|c ...]
"""
import importlib
import shutil
import sys
import tempfile
from pathlib import Path

from PIL import Image

from commun import APERCUS, RACINE, monde, rendre

STYLES = {"a": "grimoire", "b": "cercle", "c": "monolithe"}


def main(choix):
    APERCUS.mkdir(parents=True, exist_ok=True)
    for lettre in choix:
        s = importlib.import_module(STYLES[lettre])
        with tempfile.TemporaryDirectory() as t:
            t = Path(t)
            for f in (RACINE / "plugin/src/main/resources/pages").glob("o-*.png"):
                shutil.copy(f, t)
            for nom, im in s.images().items():
                im.save(t / f"{nom}.png")
            monde(*s.MONDE).save(t / "monde.png")
            liste = []
            for nom, faire in s.PAGES.items():
                (t / f"{nom}.html").write_text(faire())
                liste.append((t / f"{nom}.html", t / f"vue-{nom}.png", t / "monde.png"))
            rendre(liste)
            vues = {nom: Image.open(v) for nom, (_, v, _) in zip(s.PAGES, liste)}
            for nom, im in {**vues, "coffre": s.coffres()}.items():         # JPEG : six fois plus leger que PNG dans le depot
                im.convert("RGB").save(APERCUS / f"{lettre}-{STYLES[lettre]}-{nom}.jpg", quality=93, subsampling=0)


if __name__ == "__main__":
    main(sys.argv[1:] or list(STYLES))
