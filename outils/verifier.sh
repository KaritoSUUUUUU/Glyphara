#!/usr/bin/env bash
# Tout ce que GitHub controle avant d'accepter une modification. A lancer chez soi aussi :  outils/verifier.sh
# Demande Java 21, Maven, Python 3 avec PyYAML et git. Arguments facultatifs, pour outils/paquet.py : <dossier vide> [commit]
set -euo pipefail
cd "$(dirname "$0")/.."
echo "--- MC GUI";              outils/jar-mcgui.sh
echo "--- plugin et ses essais"; (cd plugin && mvn -B -q package)
echo "--- mise a jour";         python3 -m unittest discover -s maj/essais
echo "--- paquet";              python3 outils/paquet.py "$@"
