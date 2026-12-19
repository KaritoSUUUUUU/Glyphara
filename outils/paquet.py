#!/usr/bin/env python3
"""Assemble ce que le serveur doit contenir : serveur/, les reglages du plugin et son jar. Lu ensuite par maj/glyphara_maj.py.

    (cd plugin && mvn package)  puis  python3 outils/paquet.py <dossier vide> [commit]

Ecrit <dossier>/manifeste.json et <dossier>/fichiers/. Sans dossier : controle seulement.
"""
import hashlib
import json
import re
import sys
from pathlib import Path

import yaml

RACINE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(RACINE / "maj"))
from glyphara_maj import Echec, controler_chemins  # noqa: E402


def rassembler():
    version = re.search(r"<artifactId>Glyphara</artifactId>\s*<version>([^<]+)", (RACINE / "plugin/pom.xml").read_text())[1]
    jar = RACINE / f"plugin/target/Glyphara-{version}.jar"
    if not jar.exists():
        raise Echec(f"{jar} absent : (cd plugin && mvn package)")
    fichiers = {f"plugins/{jar.name}": jar}
    ressources = RACINE / "plugin/src/main/resources"
    fichiers |= {f"plugins/Glyphara/{f.relative_to(ressources)}": f for f in ressources.rglob("*.yml") if f != ressources / "plugin.yml"}
    for f in (RACINE / "serveur").rglob("*"):
        if f.is_symlink() or not (f.is_file() or f.is_dir()):
            raise Echec(f"{f} : lien ou fichier special")
        c = str(f.relative_to(RACINE / "serveur"))
        if f.is_file() and c != "LISEZMOI.md":
            if c.startswith("plugins/Glyphara"):
                raise Echec(f"serveur/{c} : les reglages du plugin se changent dans plugin/src/main/resources/")
            fichiers[c] = f
    controler_chemins(fichiers)
    for c, f in fichiers.items():
        try:
            if c.endswith(".yml"):
                yaml.safe_load(f.read_text())
            elif c.endswith(".json"):
                json.loads(f.read_text())
        except (yaml.YAMLError, ValueError) as e:
            raise Echec(f"{f.relative_to(RACINE)} est invalide : {e}") from None
    return version, fichiers


def main():
    try:
        version, fichiers = rassembler()
    except Echec as e:
        sys.exit(f"ARRET : {e}")
    if len(sys.argv) > 1:
        sortie = Path(sys.argv[1])
        if sortie.exists() and any(sortie.iterdir()):
            sys.exit(f"ARRET : {sortie} n'est pas vide")
        sommes = {}
        for c, f in sorted(fichiers.items()):
            octets = f.read_bytes()
            (sortie / "fichiers" / c).parent.mkdir(parents=True, exist_ok=True)
            (sortie / "fichiers" / c).write_bytes(octets)
            sommes[c] = hashlib.sha256(octets).hexdigest()
        m = {"version": version, "source": sys.argv[2] if len(sys.argv) > 2 else "local", "fichiers": sommes}
        (sortie / "manifeste.json").write_text(json.dumps(m, indent=1, ensure_ascii=False) + "\n")
    print(f"Glyphara {version} : {len(fichiers)} fichiers")


if __name__ == "__main__":
    main()
