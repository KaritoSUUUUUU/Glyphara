"""Les vrais textes et les vrais chiffres du serveur, communs aux trois styles."""
import yaml

from commun import RACINE

T = RACINE / "plugin/src/main/resources/textes"
_menus, WIKI = (yaml.safe_load((T / f).read_text()) for f in ("menus.yml", "wiki.yml"))
TITRE, SOUS_TITRE = _menus["titre"], _menus["sous-titre"]
ENTREES = [x for x in _menus["entrees"] if x.get("affichage") != "coffre"]
COFFRE = [x for x in _menus["entrees"] if x.get("affichage") != "page"]
for x in ENTREES + COFFRE:
    if x["action"] == "wiki":
        x["texte"] = "Minerais, îles, commandes."       # le texte d'essai de la mise a jour automatique n'a pas sa place ici
CATEGORIES = list(WIKI["categories"].values())
MINERAIS = WIKI["minerais"]
NIVEAUX = [(int(v["price"]), v["generator-rates"]["normal"]) for v in yaml.safe_load(
    (RACINE / "serveur/plugins/SuperiorSkyblock2/modules/upgrades/config.yml").read_text())["upgrades"]["generator-rates"].values()]
NIVEAU, ARGENT = 5, 23400                               # le joueur des apercus


def taux(n):
    """[(bloc, taux)] du niveau n, dans l'ordre du wiki."""
    return [(m, NIVEAUX[n - 1][1].get(m, 0)) for m in MINERAIS]


def milliers(n):
    return f"{n:,}".replace(",", "\u202f")


def gains(n):
    """[(bloc, avant, apres)] de ce qui augmente au niveau suivant."""
    return [(m, a, b) for (m, a), (_, b) in zip(taux(n), taux(n + 1)) if b > a]
