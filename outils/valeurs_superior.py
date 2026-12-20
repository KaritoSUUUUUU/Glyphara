#!/usr/bin/env python3
"""Recopie la liste de valeurs.yml dans le format de SuperiorSkyblock2, qui ne compte que les blocs de son propre fichier.

    python3 outils/valeurs_superior.py

Les points de ce fichier ne servent qu'a ses propres menus : le niveau d'ile est calcule par Glyphara, avec les seuils.
Un essai du plugin refuse la compilation si les deux fichiers ne disent pas la meme chose.
"""
from pathlib import Path

import yaml

RACINE = Path(__file__).resolve().parent.parent
SORTIE = RACINE / "serveur/plugins/SuperiorSkyblock2/block-values/worth.yml"


def main():
    r = yaml.safe_load((RACINE / "plugin/src/main/resources/valeurs.yml").read_text())
    v = {b: n for f in r["familles"].values() for b, n in f["blocs"].items()}
    v |= {b: v[vers] for vers, l in r["pareils"].items() for b in l}
    SORTIE.parent.mkdir(parents=True, exist_ok=True)
    SORTIE.write_text("# Ecrit par outils/valeurs_superior.py a partir de plugin/src/main/resources/valeurs.yml : ne pas modifier a la main.\n"
                      + "".join(f"{b}: {v[b]}\n" for b in sorted(v)))
    print(f"{SORTIE.relative_to(RACINE)} : {len(v)} blocs")


if __name__ == "__main__":
    main()
