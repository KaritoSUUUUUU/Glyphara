#!/usr/bin/env bash
# Telecharge le jar de MC GUI dont la compilation a besoin (il n'est pas dans git), a la version et a la somme livrees au Lot 0b.
set -euo pipefail
cd "$(dirname "$0")/../livraisons/lot0b-mcgui"
J=volume/plugins/MCGUI-0.9.1.jar
[ -f "$J" ] || curl -fsSL --retry 3 -o "$J" https://github.com/resourcepack-ai/mcgui/releases/download/v0.9.1/MCGUI-0.9.1.jar
grep "  $J\$" SHA256SUMS | sha256sum -c -
