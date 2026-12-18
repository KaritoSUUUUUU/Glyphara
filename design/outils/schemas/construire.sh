#!/usr/bin/env bash
# construire.sh <dossier de sortie> : compile l'outil Schemas (Paper jetable seulement) et exporte les blocs des iles
set -euo pipefail
ICI=$(dirname "$(readlink -f "$0")"); D=$(readlink -f "$1"); B="$ICI/../../.."
CP=$(find ~/.m2 -name 'paper-api-1.21.11*.jar' | head -1):$B/livraisons/lot0-socle/volume/plugins/SuperiorSkyblock2-2026.3.jar:$(find ~/.m2 -name 'adventure-*.jar' -o -name 'guava-33*.jar' -o -name 'bungeecord-chat*.jar' -o -name 'annotations-*.jar' -o -name 'examination-*.jar' | tr '\n' ':')
mkdir -p "$D/classes" "$D/blocs"; javac --release 21 -nowarn -d "$D/classes" -cp "$CP" "$ICI/Schemas.java"
cp "$ICI/plugin.yml" "$D/classes/"; jar cf "$D/GlypharaSchemas.jar" -C "$D/classes" .
python3 "$ICI/exporter.py" "$D/blocs"
