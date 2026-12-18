#!/usr/bin/env python3
"""Ecrit les blocs des 3 iles en texte (x y z etat), pour l'outil Schemas.java : python3 exporter.py <dossier>"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "iles"))
from iles import champignons, desert, prairie  # noqa: E402

for nom, ile in (("prairie", prairie), ("desert", desert), ("mycelium", champignons)):
    lignes = [f"{x} {y} {z} {e}" for (x, y, z), e in sorted(ile().m.items())]
    (Path(sys.argv[1]) / f"glyphara_{nom}.txt").write_text("\n".join(lignes) + "\n")
    print(nom, len(lignes), "blocs")
