#!/usr/bin/env bash
# Lance par GitHub : pousse le paquet assemble par outils/paquet.py sur la branche « livraison », que le serveur surveille.
#   outils/publier.sh <dossier du paquet> <commit d'origine>
set -euo pipefail
cd "$(dirname "$0")/.."
PAQUET=$(readlink -f "$1")
[ -f "$PAQUET/manifeste.json" ] || { echo "ARRET : $PAQUET n'est pas un paquet"; exit 1; }
PARENT=()
if [ -n "$(git ls-remote origin refs/heads/livraison)" ]; then
    git fetch -q --depth=1 origin refs/heads/livraison
    PARENT=(-p "$(git rev-parse FETCH_HEAD)")
fi
INDEX=$(mktemp -u)
ARBRE=$(export GIT_INDEX_FILE="$INDEX"; git --work-tree="$PAQUET" add -Af "$PAQUET" && git write-tree)
rm -f "$INDEX"
COMMIT=$(git commit-tree "$ARBRE" ${PARENT[@]+"${PARENT[@]}"} -m "Livraison de ${2:0:7}")
git push -q origin "$COMMIT:refs/heads/livraison"
echo "Publie : livraison ${COMMIT:0:7}, faite de ${2:0:7}"
