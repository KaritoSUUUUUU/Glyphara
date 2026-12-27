#!/usr/bin/env bash
# Installe la mise a jour automatique. Lance par toi, en root. Le guide : maj/INSTALLER.md
#
#   sudo bash maj/installer.sh                                        1. apercu, rien n'est modifie
#   sudo bash maj/installer.sh --executer https://<adresse du panel>  2. installe, sans rien activer
#   sudo glyphara-maj verifier                                        3. lecture seule : ce qui changerait
#   sudo bash maj/installer.sh --activer                              4. un passage par minute
#   sudo bash maj/installer.sh --desactiver                           arrete les passages, ne supprime rien
#
# Le programme est copie hors du depot, en root : une modification du depot ne peut pas le changer. Pour le mettre a jour
# lui-meme, relance --executer. Il tourne sous un utilisateur a part, sans root et sans acces a /home.
set -euo pipefail
SERVEUR=43d22eb5-c658-4d08-929d-9d77eb0b0f25
DEPOT=git@github.com:KaritoSUUUUUU/Glyphara.git
ICI=$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")
R=${RACINE_ESSAI:-}                     # vide sur le vrai serveur
U=glyphara-maj
PROG=$R/usr/local/lib/glyphara-maj; CMD=$R/usr/local/bin/glyphara-maj; CONF=$R/etc/glyphara-maj; UNITES=$R/etc/systemd/system

stop() { echo "ARRET : $*"; exit 1; }
[ "$(id -u)" -eq 0 ] || stop "a lancer en root (sudo)."

controler() {
    local c
    for c in python3 git ssh ssh-keygen runuser systemctl; do command -v "$c" >/dev/null || stop "$c introuvable."; done
    /usr/bin/python3 -I -c 'import yaml, zoneinfo; zoneinfo.ZoneInfo("Europe/Paris")' || stop "il manque python3-yaml ou tzdata : apt install python3-yaml tzdata"
}

apercu() {
    controler
    cat <<FIN
Ce que --executer ferait :
  utilisateur systeme  $U, sans mot de passe ni connexion$(id "$U" >/dev/null 2>&1 && echo " (existe deja)")
  programme            $PROG/glyphara_maj.py et la commande $CMD
  reglages et cles     $CONF/ (lisible par root et $U seulement)
  passages             $UNITES/glyphara-maj.service et .timer, NON actives
Il ne touche ni au serveur Minecraft, ni a Pelican, ni a deploy.sh. Pour continuer :
  sudo bash $ICI/installer.sh --executer https://<adresse du panel>
FIN
}

executer() {
    local panel=${1%/} cle
    [[ "$panel" =~ ^https://[A-Za-z0-9.-]+(:[0-9]+)?$ ]] || stop "donne l'adresse du panel, par exemple https://panel.exemple.fr"
    controler
    id "$U" >/dev/null 2>&1 || useradd --system --home-dir /var/lib/glyphara-maj --no-create-home --shell /usr/sbin/nologin "$U"
    install -d -m 755 "$PROG" "$(dirname "$CMD")" "$UNITES"
    install -d -m 750 -g "$U" "$CONF"
    install -d -m 755 -o "$U" -g "$U" "$R/var/lib/glyphara-maj"
    install -m 644 "$ICI/glyphara_maj.py" "$PROG/glyphara_maj.py"
    printf '#!/bin/sh\n[ "$(id -u)" -eq 0 ] || { echo "Lance : sudo glyphara-maj $*"; exit 1; }\ncd / && exec runuser -u %s -- /usr/bin/python3 -I %s/glyphara_maj.py "$@"\n' "$U" "$PROG" > "$CMD"
    chmod 755 "$CMD"
    if [ -f "$CONF/config.json" ]; then
        echo "Reglages deja presents, gardes : $CONF/config.json (adresse du panel : $panel)"
        /usr/bin/python3 -I -c 'import json, sys; f, p = sys.argv[1:]; c = json.load(open(f)); c["panel"] = p; json.dump(c, open(f, "w"), indent=2)' "$CONF/config.json" "$panel"
    else
        cat > "$CONF/config.json" <<FIN
{
  "panel": "$panel",
  "serveur": "$SERVEUR",
  "depot": "$DEPOT",
  "branche": "livraison",
  "fuseau": "Europe/Paris",
  "heure": "05:00",
  "fenetre-minutes": 60,
  "annonce-secondes": 60,
  "arret-max": 180,
  "demarrage-max": 300
}
FIN
    fi
    # cle d'hote de GitHub, relevee sur https://api.github.com/meta
    echo "github.com ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIOMqqnkVzrm0SdG6UOoqKLsabgH5C9okWi0dh2l9GKJl" > "$CONF/known_hosts"
    [ -f "$CONF/cle-github" ] || ssh-keygen -q -t ed25519 -N '' -C glyphara-maj-lecture -f "$CONF/cle-github"
    if [ ! -s "$CONF/cle-pelican" ]; then
        read -rsp "Colle la cle API Pelican (rien ne s'affiche), puis Entree : " cle; echo
        [[ "$cle" =~ ^pacc_[A-Za-z0-9]+$ ]] || stop "ce n'est pas une cle de compte Pelican (elle commence par pacc_). Relance la meme commande."
        (umask 077; printf '%s\n' "$cle" > "$CONF/cle-pelican")
    fi
    chown "$U:$U" "$CONF/cle-github" "$CONF/cle-pelican"; chmod 400 "$CONF/cle-github" "$CONF/cle-pelican"
    cat > "$UNITES/glyphara-maj.service" <<FIN
[Unit]
Description=Mise a jour de Glyphara depuis GitHub
Wants=network-online.target
After=network-online.target

[Service]
Type=oneshot
User=$U
ExecStart=/usr/bin/python3 -I $PROG/glyphara_maj.py passer
TimeoutStartSec=2h
StateDirectory=glyphara-maj
NoNewPrivileges=yes
CapabilityBoundingSet=
ProtectSystem=strict
ProtectHome=yes
PrivateTmp=yes
PrivateDevices=yes
ProtectKernelTunables=yes
ProtectControlGroups=yes
RestrictSUIDSGID=yes
FIN
    cat > "$UNITES/glyphara-maj.timer" <<FIN
[Unit]
Description=Mise a jour de Glyphara, un passage par minute

[Timer]
OnBootSec=2min
OnUnitInactiveSec=1min

[Install]
WantedBy=timers.target
FIN
    systemctl daemon-reload
    if systemctl is-active --quiet glyphara-maj.timer; then
        echo "Programme a jour. Les passages automatiques continuent. Controle : sudo glyphara-maj verifier"
        return
    fi
    echo; echo "Installe, pas encore active. Sur GitHub : Glyphara > Settings > Deploy keys > Add deploy key,"
    echo "titre « serveur lecture », SANS cocher Allow write access, avec cette cle :"; echo
    cat "$CONF/cle-github.pub"
    echo; echo "Puis :  sudo glyphara-maj verifier"
}

case "${1:-}" in
    "") apercu ;;
    --executer) [ $# -eq 2 ] || stop "donne l'adresse du panel."; executer "$2" ;;
    --activer)
        [ -x "$CMD" ] || stop "lance d'abord --executer."
        "$CMD" verifier || stop "verifier ne passe pas : rien n'est active."
        systemctl enable --now glyphara-maj.timer
        echo "Active. Suivre : sudo glyphara-maj etat" ;;
    --desactiver) systemctl disable --now glyphara-maj.timer; echo "Passages arretes. Rien n'a ete supprime. Reprendre : --activer" ;;
    *) stop "commande inconnue : $1" ;;
esac
