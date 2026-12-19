#!/usr/bin/env python3
"""Ecrit la planche de style (page HTML d'apercu, hors du jeu) dans le dossier donne."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "interface"))
from charte import GLYPHES, PALETTE  # noqa: E402

ROLES = [("Pierre des panneaux", ["calcaire-clair", "calcaire", "calcaire-ombre", "taille"]), ("Textes", ["encre", "encre-douce", "craie"]),
         ("Cases et boutons", ["basalte", "basalte-clair"]), ("Actif, réussi", ["jade", "jade-vif"]), ("Décor, argent, refus", ["mousse", "laiton", "rouille"]),
         ("Les 4 éléments", ["gres", "braise", "givre", "orage"])]
NOMS = {"glyphara": "Glyphara", "terre": "Terre", "feu": "Feu", "eau": "Eau", "air": "Air", "prairie": "Prairie", "desert": "Désert", "champignons": "Mycélium",
        "coffre": "Coffre", "lave": "Lave", "pioche": "Pioche", "pousse": "Pousse", "agrandir": "Agrandir", "ami": "Ami", "regle": "Règle", "valide": "Validé",
        "generateur": "Générateur", "minerai": "Minerai", "commande": "Commande", "wiki": "Wiki", "chercher": "Chercher"}
h = ['<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>Planche de style</title><link rel="stylesheet" href="style.css"><style>'
     ".stele{left:24px;top:24px;width:976px;height:800px;padding:28px 36px} h1{font-size:48px;line-height:54px}"
     "h3{font-weight:400;font-size:16px;color:var(--encre-douce);margin:20px 0 8px}"
     ".l{display:flex;gap:20px;flex-wrap:wrap}.t{display:flex}.c{width:52px;height:40px;border:2px solid var(--encre);margin-right:4px}.g{width:102px;text-align:center}"
     ".g .niche{width:60px;height:60px;margin:0 auto 4px}.g .niche img{width:36px;height:36px}"
     ".tete{display:flex;gap:20px;align-items:center}.tete .niche{width:76px;height:76px}.tete .niche img{width:54px;height:54px}"
     '</style></head><body><div class="stele"><div class="tete"><span class="niche"><img src="g-glyphara-jade.png"></span><div><h1>Glyphara</h1>'
     '<p class="doux">Calcaire gravé, mousse, et du jade pour ce qui est vivant.</p></div></div><h3>Couleurs</h3><div class="l">']
for role, cs in ROLES:
    h.append('<div><div class="t">' + "".join(f'<div class="c" style="background:{PALETTE[c]}"></div>' for c in cs) + f"</div>{role}</div>")
h.append('</div><h3>Glyphes : éteint par défaut, en jade quand il est actif</h3><div class="l" style="gap:10px 10px">')
for i, g in enumerate(GLYPHES):
    h.append(f'<div class="g"><span class="niche"><img src="g-{g}-{"jade" if i < 8 else "craie"}.png"></span>{NOMS[g]}</div>')
h.append('</div><h3>Boutons : action principale, action simple, survol, indisponible</h3><div class="l"><a class="bouton principal">Accepter et jouer</a><a class="bouton">Suivant</a>'
         '<a class="bouton" style="background:var(--jade);box-shadow:inset 2px 2px 0 var(--jade-vif),inset -2px -2px 0 #0E5A41">Suivant</a><a class="bouton eteint">Accepter et jouer</a></div>'
         '<h3>Textes : 48, 32 et 16 pixels, une seule police, celle du jeu</h3><h2>Choisis ton île</h2><p>Trois ruines, trois décors. Tape <code>/is</code> et prends celle qui te plaît.</p>'
         '<img class="mousse-h" src="mousse-haut.png"><img class="mousse-b" src="mousse-bas.png"></div></body></html>')
Path(sys.argv[1]).write_text("".join(h))
