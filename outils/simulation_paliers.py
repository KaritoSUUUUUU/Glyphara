#!/usr/bin/env python3
"""Temps pour atteindre chaque palier d'ile, pour un joueur qui mine seul.

    python3 outils/simulation_paliers.py

Lit paliers.yml et valeurs.yml du plugin, et les generateurs livres dans serveur/. Hypotheses, a regler en beta :
2 000 blocs mines par heure ; prix de vente supposes du plan, section 3.2 ; chaque point d'ile pose est un revenu perdu ;
un bloc pose par seconde ; jusqu'au palier 3 des blocs a 1 point, ensuite la moitie des points vient de blocs de metal.
"""
from pathlib import Path

import yaml

RACINE = Path(__file__).resolve().parent.parent
VENTE = {"COBBLESTONE": .5, "COAL_ORE": 2, "COPPER_ORE": 2, "REDSTONE_ORE": 3, "LAPIS_ORE": 3, "IRON_ORE": 5, "GOLD_ORE": 8, "DIAMOND_ORE": 25, "EMERALD_ORE": 40}
MINERAI = {"COAL_BLOCK": "COAL_ORE", "COPPER_BLOCK": "COPPER_ORE", "REDSTONE_BLOCK": "REDSTONE_ORE", "LAPIS_BLOCK": "LAPIS_ORE", "IRON_BLOCK": "IRON_ORE",
           "GOLD_BLOCK": "GOLD_ORE", "DIAMOND_BLOCK": "DIAMOND_ORE", "EMERALD_BLOCK": "EMERALD_ORE"}
# objets donnes en moyenne par un minerai, sans Fortune : neuf objets font un bloc
BUTIN = {"COPPER_ORE": 3.5, "REDSTONE_ORE": 4.5, "LAPIS_ORE": 6.5}
PAR_HEURE, DEPART = 2000, 500


def lire():
    ressources = RACINE / "plugin/src/main/resources"
    reglages = yaml.safe_load((ressources / "paliers.yml").read_text()) | yaml.safe_load((ressources / "valeurs.yml").read_text())
    g = yaml.safe_load((RACINE / "serveur/plugins/SuperiorSkyblock2/modules/upgrades/config.yml").read_text())
    niveaux = list(g["upgrades"]["generator-rates"].values())
    revenu = [PAR_HEURE * sum(VENTE[m] * t for m, t in n["generator-rates"]["normal"].items()) / sum(n["generator-rates"]["normal"].values()) for n in niveaux]
    return reglages, revenu, [int(float(n["price"])) for n in niveaux]


def controler(r):
    p = r["paliers"]
    assert len(p) == 10 and p[0]["niveau"] == 0
    for a, b in zip(p, p[1:]):
        assert a["niveau"] < b["niveau"] and a["rayon"] < b["rayon"] and a["membres"] <= b["membres"] and a["generateur"] <= b["generateur"], b["nom"]
        assert (b["generateur"] > a["generateur"]) == (b["prix"] == 0), b["nom"]      # paye une fois : par le generateur, ou par le palier
    assert p[-1]["rayon"] <= 100 and p[-1]["membres"] == 8
    vus = [b for f in r["familles"].values() for b in f["blocs"]]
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
        points = (ici["niveau"] - avant["niveau"]) * r["points-par-niveau"]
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
        print(f"{n:2} {p['nom']:12} {p['niveau']:5} {p['generateur']:4} {p['prix']:10,}   {c:3} x {c:3}  {p['membres']:4}  {t:9.1f} h  {nu:9.1f} h".replace(",", " "))
    print("\nPoints pour $1 de minerai vendu (doit rester voisin) :")
    v = r["familles"]["metaux"]["blocs"]
    for b, m in MINERAI.items():
        print(f"  {b:15} {v[b] * BUTIN.get(m, 1) / (9 * VENTE[m]):.2f}")
    print(f"  {'COBBLESTONE':15} {r['familles']['pierre']['blocs']['COBBLESTONE'] / VENTE['COBBLESTONE']:.2f}")
