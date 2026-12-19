#!/usr/bin/env python3
"""Temps pour atteindre chaque palier d'ile, pour un joueur qui mine seul.

    python3 outils/simulation_paliers.py

Lit les paliers et les valeurs (design/interface/lot3.yml) et les generateurs livres (Lot 2). Hypotheses, a regler en beta :
2 000 blocs mines par heure ; prix de vente supposes du plan, section 3.2 ; chaque point d'ile pose est un revenu perdu ;
un bloc pose par seconde ; jusqu'au palier 3 des blocs a 1 point, ensuite la moitie des points vient de blocs de metal.
"""
from pathlib import Path

import yaml

RACINE = Path(__file__).resolve().parent.parent
VENTE = {"COBBLESTONE": .5, "COAL_ORE": 2, "COPPER_ORE": 2, "REDSTONE_ORE": 3, "LAPIS_ORE": 3, "IRON_ORE": 5, "GOLD_ORE": 8, "DIAMOND_ORE": 25, "EMERALD_ORE": 40}
MINERAI = {"coal_block": "COAL_ORE", "copper_block": "COPPER_ORE", "redstone_block": "REDSTONE_ORE", "lapis_block": "LAPIS_ORE", "iron_block": "IRON_ORE",
           "gold_block": "GOLD_ORE", "diamond_block": "DIAMOND_ORE", "emerald_block": "EMERALD_ORE"}
PAR_HEURE, DEPART = 2000, 500


def lire():
    reglages = yaml.safe_load((RACINE / "design/interface/lot3.yml").read_text())
    g = yaml.safe_load((RACINE / "livraisons/lot2-generateur-wiki/volume/plugins/SuperiorSkyblock2/modules/upgrades/config.yml").read_text())
    niveaux = list(g["upgrades"]["generator-rates"].values())
    revenu = [PAR_HEURE * sum(VENTE[m] * t for m, t in n["generator-rates"]["normal"].items()) / sum(n["generator-rates"]["normal"].values()) for n in niveaux]
    return reglages, revenu, [int(float(n["price"])) for n in niveaux]


def controler(r):
    p = r["paliers"]
    assert len(p) == 10 and p[0]["ile"] == 0
    for a, b in zip(p, p[1:]):
        assert a["ile"] < b["ile"] and a["rayon"] < b["rayon"] and a["membres"] <= b["membres"] and a["generateur"] <= b["generateur"], b["nom"]
        assert (b["generateur"] > a["generateur"]) == (b["prix"] == 0), b["nom"]      # paye une fois : par le generateur, ou par le palier
    assert p[-1]["rayon"] <= 100 and p[-1]["membres"] == 8
    vus = [b for f in r["valeurs"].values() for b in f["blocs"]]
    assert len(vus) == len(set(vus))


def simuler(r, revenu, prix):
    """[(palier, heures totales, heures sans construire)]"""
    p, t, nu, caisse, lignes = r["paliers"], 0., 0., DEPART, []
    lignes.append((1, 0., 0.))
    for n in range(2, 11):
        avant, ici = p[n - 2], p[n - 1]
        gain = revenu[avant["generateur"] - 1]
        cout = ici["prix"] or prix[avant["generateur"] - 1]
        mine = max(0, cout - caisse) / gain
        caisse = max(0, caisse - cout)
        points = (ici["ile"] - avant["ile"]) * r["points-par-niveau"]
        # les blocs se posent avec le nouveau generateur, deja achete
        secondes = points if n <= 3 else points * (.5 / 1.5 + .5 / 60)
        bati = points * .5 / revenu[ici["generateur"] - 1] + secondes / 3600
        t, nu = t + mine + bati, nu + mine
        lignes.append((n, t, nu))
    return lignes


if __name__ == "__main__":
    r, revenu, prix = lire()
    controler(r)
    print("Palier            Ile  Gen.      Prix   Taille     Equipe  Arrive vers  (sans construire)")
    for (n, t, nu), p in zip(simuler(r, revenu, prix), r["paliers"]):
        c = 2 * p["rayon"] + 1
        print(f"{n:2} {p['nom']:12} {p['ile']:5} {p['generateur']:4} {p['prix']:10,}   {c:3} x {c:3}  {p['membres']:4}  {t:9.1f} h  {nu:9.1f} h".replace(",", " "))
    print("\nPoints pour $1 de minerai vendu (doit rester voisin) :")
    v = r["valeurs"]["metaux"]["blocs"]
    for b, m in MINERAI.items():
        print(f"  {b:15} {v[b] / (9 * VENTE[m]):.2f}")
    print(f"  {'cobblestone':15} {r['valeurs']['pierre']['blocs']['cobblestone'] / VENTE['COBBLESTONE']:.2f}")
