#!/usr/bin/env bash
# Deploiement d'un lot Glyphara sur le serveur Minecraft. Lance par l'utilisateur, en root.
#
#   sudo bash /home/karito/skyblock/deploy.sh <lot>                   1. apercu : controles et liste, lecture seule
#   sudo bash /home/karito/skyblock/deploy.sh <lot> --executer        2. deploiement (serveur ARRETE)
#   sudo bash /home/karito/skyblock/deploy.sh --retour <sauvegarde>   retour arriere (serveur ARRETE)
#
# Garde-fous :
# - un seul serveur possible (volume 43d22eb5...), refuse s'il tourne ou si Aincrad n'est pas encore archive ;
# - lot verifie par SHA256SUMS ; tous les controles passent avant la premiere ecriture ;
# - un fichier deja present et different n'est JAMAIS ecrase : il est garde et signale (sauf un fichier d'origine jamais
#   retouche, dont lot.sh donne la somme : REMPLACE et RETIRE) ;
# - un reglage n'est change que s'il a la valeur attendue, sinon il est garde et signale (sauf server.properties) ;
# - rien n'est supprime : l'ancien va dans la sauvegarde, et le retour arriere y met de cote ce que le lot a pose ;
# - journal dans livraisons/journaux/, lisible sans root. Seule la ligne RESULTAT ... TERMINE prouve le deploiement.
#
# Un lot = livraisons/<lot>/ : SHA256SUMS, A-FAIRE.txt, volume/ (arborescence posee telle quelle dans le volume),
# www/ (facultatif, zips pour packs.karito.fr) et lot.sh, qui definit LIBELLE, au besoin EXIGE=(Plugin ...),
# REMPLACE et RETIRE=("sha256  chemin" ...) pour les fichiers d'origine a remplacer ou a ranger dans la sauvegarde,
# et une fonction reglages (appels a propriete et valeur).
set -euo pipefail

SERVEUR=43d22eb5-c658-4d08-929d-9d77eb0b0f25
DEPOT=$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")
VOLUMES=${VOLUMES:-/var/lib/pelican/volumes}
SAUVEGARDES=${SAUVEGARDES:-/root/glyphara-sauvegardes}
JOURNAUX=${JOURNAUX:-$DEPOT/livraisons/journaux}
PROPRIETAIRE=${PROPRIETAIRE:-pelican:pelican}
WEB=${WEB:-/var/www/packs}
WEB_LOCAL=${WEB_LOCAL:-http://127.0.0.1}
DOMAINE=packs.karito.fr
V="$VOLUMES/$SERVEUR"
ETAPE=controles
SAUVEGARDE=""
ACTION=""

stop() { echo "ARRET : $*"; exit 1; }

# ------------------------------------------------------------------------------------------------- journal
journaliser() {
    mkdir -p "$JOURNAUX"
    JOURNAL="$JOURNAUX/$(date +%Y%m%d-%H%M%S)-$1.log"
    exec 3>&1 4>&2
    exec > >(tee -a "$JOURNAL" >&3) 2>&1
    TEE=$!
    set -E
    trap 'ERREUR="ligne $LINENO : $BASH_COMMAND"' ERR
    trap fin EXIT
    echo "Lance le $(date '+%Y-%m-%d %H:%M:%S') par ${SUDO_USER:-$(id -un)} : $ACTION"
    echo "Volume : $V"
}

fin() {
    local code=$?
    trap - ERR EXIT
    set +e
    echo
    if [ "$code" -eq 0 ]; then
        echo "=== RESULTAT : $ACTION TERMINE ==="
    else
        echo "=== RESULTAT : $ACTION ECHOUE (code $code) ==="
        [ -z "${ERREUR:-}" ] || echo "Derniere commande en erreur : $ERREUR"
        if [ "$ETAPE" = controles ]; then
            echo "Le serveur n'a pas ete modifie."
        else
            echo "ATTENTION : interrompu en cours de route. NE DEMARRE PAS le serveur. Pour tout remettre en place :"
            echo "  sudo bash $DEPOT/deploy.sh --retour $SAUVEGARDE"
        fi
    fi
    echo "Journal : $JOURNAL"
    exec 1>&3 2>&4
    wait "$TEE" 2>/dev/null
    chown --reference="$DEPOT" "$JOURNAUX" "$JOURNAL" 2>/dev/null
    exit "$code"
}

# ------------------------------------------------------------------------------------------------- controles
exiger_arret() {
    ! pgrep -f -- '-jar server\.jar' >/dev/null || stop "le serveur tourne encore. Stop dans le panel, attends Offline, puis relance."
}

champ_plugin() {        # champ_plugin <jar> <name|version> : plugin.yml, ou paper-plugin.yml
    { unzip -p "$1" plugin.yml 2>/dev/null || unzip -p "$1" paper-plugin.yml 2>/dev/null || true; } \
        | tr -d "\r\"'" | awk -v c="$2:" '$1 == c && !vu { print $2; vu = 1 }'
}

jars_du_plugin() {      # jars_du_plugin <dossier> <nom> : reconnus par le nom ecrit dedans, pas par le nom du fichier
    local j
    while IFS= read -r -d '' j; do
        [ "$(champ_plugin "$j" name)" != "$2" ] || echo "$j"
    done < <(find "$1" -maxdepth 1 -iname '*.jar' -print0 2>/dev/null | sort -z)
}

controler() {
    [ "$(id -u)" -eq 0 ] || stop "a lancer en root (sudo)."
    [ -d "$V/plugins" ] || stop "$V/plugins introuvable."
    id -u "${PROPRIETAIRE%:*}" >/dev/null 2>&1 || stop "utilisateur ${PROPRIETAIRE%:*} introuvable."
    command -v python3 >/dev/null || stop "python3 introuvable."
    command -v unzip >/dev/null || stop "unzip introuvable."
}

# ------------------------------------------------------------------------------------------------- ecriture
sauver() {              # sauver <chemin relatif> : copie l'original, ou note que le lot va creer ce fichier
    [ ! -e "$SAUVEGARDE/avant/$1" ] && ! grep -qxF -- "$1" "$SAUVEGARDE/crees.txt" || return 0
    if [ -e "$V/$1" ]; then
        mkdir -p "$SAUVEGARDE/avant/$(dirname "$1")"
        cp -a "$V/$1" "$SAUVEGARDE/avant/$1"
    else
        echo "$1" >> "$SAUVEGARDE/crees.txt"
    fi
}

poser() {               # poser <source> <chemin relatif>
    local d=$2 neufs=()
    while d=$(dirname "$d"); [ "$d" != . ] && [ ! -d "$V/$d" ]; do neufs+=("$d"); done
    sauver "$2"
    install -D -m 644 "$1" "$V/$2"
    chown "$PROPRIETAIRE" "$V/$2"
    for d in ${neufs[@]+"${neufs[@]}"}; do chown "$PROPRIETAIRE" "$V/$d"; done
    cmp -s "$1" "$V/$2" || stop "copie differente de l'original : $2"
}

propriete() {           # propriete <cle> <valeur> : server.properties, valeur imposee, ancienne valeur affichee
    local f="$V/server.properties" avant
    [ -f "$f" ] || stop "server.properties introuvable : demarre le serveur une fois."
    avant=$(awk -v c="$1=" 'index($0, c) == 1 { print substr($0, length(c) + 1); exit }' "$f")
    if [ "$avant" = "$2" ]; then echo "  server.properties  $1 : deja bon"; return 0; fi
    echo "  server.properties  $1 : '$avant' -> '$2'"
    [ "$ETAPE" = modification ] || return 0
    sauver server.properties
    # cat > fichier : garde le proprietaire et les droits
    CLE="$1" VALEUR="$2" awk 'BEGIN { c = ENVIRON["CLE"] "="; v = ENVIRON["VALEUR"] }
        index($0, c) == 1 { if (!fait) print c v; fait = 1; next } { print } END { if (!fait) print c v }' \
        "$f" > "$SAUVEGARDE/tampon"
    cat "$SAUVEGARDE/tampon" > "$f"
}

valeur() {              # valeur <fichier relatif> <chemin.yaml> <ancienne> <nouvelle>
    local blanc=()
    if [ ! -f "$V/$1" ]; then
        [ "$ETAPE" = modification ] || [ -f "$LOT/volume/$1" ] || stop "$1 introuvable : demarre le serveur une fois."
        return 0
    fi
    if [ "$ETAPE" = modification ]; then sauver "$1"; else blanc=(--a-blanc); fi
    echo "  $1"
    python3 -I "$DEPOT/outils/fusion_yaml.py" --cible "$V/$1" --valeur "$2" "$3" "$4" ${blanc[@]+"${blanc[@]}"} | sed 's/^/    /'
}

# ------------------------------------------------------------------------------------------------- un lot
d_origine() {           # d_origine <chemin relatif> <"sha256  chemin"...> : le fichier du serveur est-il l'original connu ?
    local f=$1 s l; shift
    s=$(sha256sum < "$V/$f"); s=${s%% *}
    for l in "$@"; do [ "$l" != "$s  $f" ] || return 0; done
    return 1
}

trier_fichiers() {      # remplit A_POSER, REMPLACES, A_RETIRER, GARDES, IDENTIQUES, ANCIENS a partir de volume/ et de lot.sh
    local f n j racine
    A_POSER=(); REMPLACES=(); A_RETIRER=(); GARDES=(); IDENTIQUES=0; ANCIENS=(); PLUGINS_LOT=()
    while IFS= read -r f; do
        racine=${f%%/*}
        if [[ "$f" == plugins/*.jar && "$f" != plugins/*/* ]]; then
            n=$(champ_plugin "$LOT/volume/$f" name)
            [ -n "$n" ] || stop "$f : nom du plugin illisible."
            PLUGINS_LOT+=("$n=$(champ_plugin "$LOT/volume/$f" version)")
            [ -z "$(jars_du_plugin "$V/plugins/update" "$n")" ] || stop "un jar $n attend dans plugins/update/ : il remplacerait celui du lot."
            while IFS= read -r j; do
                [ -z "$j" ] || [ "${j#"$V"/}" = "$f" ] || ANCIENS+=("${j#"$V"/}")
            done < <(jars_du_plugin "$V/plugins" "$n")
            if cmp -s "$LOT/volume/$f" "$V/$f"; then IDENTIQUES=$((IDENTIQUES + 1)); else A_POSER+=("$f"); fi
        elif [ "$racine" != plugins ] && [[ "$f" != "$racine"/datapacks/* ]] && [ -f "$V/$racine/level.dat" ]; then
            GARDES+=("$f (monde $racine deja present)")       # un monde existant ne recoit jamais de fichier, sauf un datapack
        elif [ ! -e "$V/$f" ]; then A_POSER+=("$f")
        elif cmp -s "$LOT/volume/$f" "$V/$f"; then IDENTIQUES=$((IDENTIQUES + 1))
        elif d_origine "$f" ${REMPLACE[@]+"${REMPLACE[@]}"}; then A_POSER+=("$f"); REMPLACES+=("$f")
        else GARDES+=("$f")
        fi
    done < <(cd "$LOT/volume" && find . -type f | sed 's|^\./||' | sort)
    for f in ${RETIRE[@]+"${RETIRE[@]}"}; do
        f=${f#*  }
        [ -f "$V/$f" ] || continue
        if d_origine "$f" "${RETIRE[@]}"; then A_RETIRER+=("$f"); else GARDES+=("$f (a retirer, mais modifie)"); fi
    done
}

preparer_lot() {
    [ -f "$LOT/lot.sh" ] || stop "$LOT/lot.sh introuvable."
    (cd "$LOT" && sha256sum --quiet -c SHA256SUMS) || stop "lot incomplet ou modifie."
    local liste n
    liste=$(cd "$LOT" && find volume lot.sh A-FAIRE.txt $([ ! -d www ] || echo www) -type f | sort)
    [ "$liste" = "$(cut -c67- "$LOT/SHA256SUMS" | sort)" ] || stop "un fichier du lot n'est pas dans SHA256SUMS, ou l'inverse."
    EXIGE=(); REMPLACE=(); RETIRE=()
    # shellcheck source=/dev/null
    source "$LOT/lot.sh"
    for n in SAOCore SAOStuff SAOMobs SAONPC; do
        [ -z "$(jars_du_plugin "$V/plugins" "$n")" ] || stop "$n est encore installe : lance d'abord l'archivage d'Aincrad."
    done
    for n in ${EXIGE[@]+"${EXIGE[@]}"}; do
        [ -n "$(jars_du_plugin "$V/plugins" "$n")" ] || stop "$n est absent du serveur : deploie d'abord le lot precedent."
    done
    trier_fichiers
}

montrer_lot() {
    echo; echo "--- A POSER : ${#A_POSER[@]} fichiers ($IDENTIQUES deja identiques)"
    printf '  %s\n' ${A_POSER[@]+"${A_POSER[@]}"}
    [ ${#REMPLACES[@]} -eq 0 ] || { echo "--- dont REMPLACES, l'original jamais retouche va dans la sauvegarde"; printf '  %s\n' "${REMPLACES[@]}"; }
    [ ${#A_RETIRER[@]} -eq 0 ] || { echo "--- RETIRES, ranges dans la sauvegarde"; printf '  %s\n' "${A_RETIRER[@]}"; }
    [ ${#ANCIENS[@]} -eq 0 ] || { echo "--- ANCIENS JARS ranges dans la sauvegarde"; printf '  %s\n' "${ANCIENS[@]}"; }
    [ ${#GARDES[@]} -eq 0 ] || { echo "--- DEJA PRESENTS ET DIFFERENTS : gardes, non remplaces"; printf '  %s\n' "${GARDES[@]}"; }
    [ ! -d "$LOT/www" ] || { echo "--- PACKS pour $DOMAINE"; (cd "$LOT/www" && ls | sed 's/^/  /'); }
    if declare -F reglages >/dev/null; then echo "--- REGLAGES"; reglages; fi
}

publier_web() {         # avant toute modification du serveur : un pack mal servi arrete tout
    local z n
    [ -d "$LOT/www" ] || return 0
    [ -d "$WEB" ] || stop "$WEB introuvable."
    for z in "$LOT"/www/*.zip; do
        n=$(basename "$z")
        if [ -e "$WEB/$n" ]; then cmp -s "$z" "$WEB/$n" || stop "$WEB/$n existe deja avec un autre contenu."
        else install -m 644 "$z" "$WEB/$n"; fi
        [ "$(curl -s --max-time 10 -H "Host: $DOMAINE" "$WEB_LOCAL/$n" | sha256sum)" = "$(sha256sum < "$z")" ] || stop "nginx ne sert pas correctement $n."
        echo "Pack servi par nginx : https://$DOMAINE/$n"
    done
}

deployer() {
    local f p n lu trouves
    exiger_arret
    publier_web
    SAUVEGARDE="$SAUVEGARDES/$(date +%Y%m%d-%H%M%S)-$1"
    mkdir -p "$SAUVEGARDE/avant"; : > "$SAUVEGARDE/crees.txt"
    exiger_arret
    ETAPE=modification
    echo; echo "Sauvegarde : $SAUVEGARDE"
    for f in ${ANCIENS[@]+"${ANCIENS[@]}"} ${A_RETIRER[@]+"${A_RETIRER[@]}"}; do
        mkdir -p "$SAUVEGARDE/avant/$(dirname "$f")"; mv "$V/$f" "$SAUVEGARDE/avant/$f"; echo "  range : $f"
    done
    for f in ${A_POSER[@]+"${A_POSER[@]}"}; do poser "$LOT/volume/$f" "$f"; done
    echo "  poses : ${#A_POSER[@]} fichiers, relus et identiques"
    if declare -F reglages >/dev/null; then echo "Reglages :"; reglages; fi
    echo; echo "Controle final des plugins :"
    for p in ${PLUGINS_LOT[@]+"${PLUGINS_LOT[@]}"}; do
        n=${p%%=*}; mapfile -t trouves < <(jars_du_plugin "$V/plugins" "$n")
        [ ${#trouves[@]} -eq 1 ] || stop "$n : ${#trouves[@]} jars au lieu d'un seul."
        lu=$(champ_plugin "${trouves[0]}" version)
        [ "$lu" = "${p#*=}" ] || stop "$n : version $lu au lieu de ${p#*=}."
        echo "  OK  $n $lu"
    done
    echo; cat "$LOT/A-FAIRE.txt"
    echo; echo "Retour arriere, serveur arrete :"; echo "  sudo bash $DEPOT/deploy.sh --retour $SAUVEGARDE"
}

# ------------------------------------------------------------------------------------------------- retour arriere
revenir() {
    local f cote
    [ -d "$SAUVEGARDE/avant" ] && [ -f "$SAUVEGARDE/crees.txt" ] || stop "$SAUVEGARDE n'est pas une sauvegarde de deploy.sh."
    exiger_arret
    ETAPE=modification
    cote="$SAUVEGARDE/mis-de-cote-$(date +%Y%m%d-%H%M%S)"
    mkdir -p "$cote"
    while IFS= read -r f; do            # ce que le lot avait cree part dans la sauvegarde, avec tes changements eventuels
        [ -e "$V/$f" ] || continue
        mkdir -p "$cote/$(dirname "$f")"; mv "$V/$f" "$cote/$f"; echo "  mis de cote : $f"
    done < "$SAUVEGARDE/crees.txt"
    while IFS= read -r f; do            # ce que le lot avait change revient
        if [ -e "$V/$f" ]; then
            ! cmp -s "$SAUVEGARDE/avant/$f" "$V/$f" || continue
            mkdir -p "$cote/$(dirname "$f")"; cp -a "$V/$f" "$cote/$f"
        fi
        mkdir -p "$V/$(dirname "$f")"; cp -a "$SAUVEGARDE/avant/$f" "$V/$f"; echo "  remis : $f"
    done < <(cd "$SAUVEGARDE/avant" && find . -type f | sed 's|^\./||' | sort)
    echo
    echo "Ce que les plugins ont cree eux-memes (bases, journaux, monde des iles) reste en place."
    echo "Un pack publie sur $DOMAINE y reste aussi : sans plugin pour l'envoyer, il est sans effet."
    echo "Etat mis de cote : $cote"
}

# ------------------------------------------------------------------------------------------------- entree
usage() { echo "Usage : sudo bash $0 <lot> [--executer]   ou   --retour <dossier de sauvegarde>"; echo "Lots : $(cd "$DEPOT/livraisons" && ls -d lot* 2>/dev/null | tr '\n' ' ')"; exit 1; }
case "${1:-}" in
    --retour)
        [ $# -eq 2 ] || usage
        SAUVEGARDE=$(readlink -f "$2" || true); ACTION="RETOUR ARRIERE"
        journaliser retour; controler; revenir ;;
    lot*)
        [[ "$1" =~ ^[a-z0-9-]+$ ]] || usage
        LOT="$DEPOT/livraisons/$1"
        case "${2:-}" in
            "") ACTION="APERCU $1 (RIEN N'A ETE MODIFIE)"; journaliser "$1-apercu" ;;
            --executer) ACTION="DEPLOIEMENT $1"; journaliser "$1" ;;
            *) usage ;;
        esac
        controler; preparer_lot; echo "Lot : $LIBELLE"; montrer_lot
        if [ "${2:-}" = --executer ]; then deployer "$1"; else
            echo; echo "Si la liste te convient : serveur arrete, puis"; echo "  sudo bash $DEPOT/deploy.sh $1 --executer"; fi ;;
    *) usage ;;
esac
