#!/usr/bin/env python3
"""Style E, « arbre de progres », choisi par l'utilisateur le 2026-12-20 : les images des pages et des coffres.

    python3 design/interface/fenetre.py

Pages : la fenetre, les cadres et une icone par objet cite dans les reglages, dans plugin/src/main/resources/pages. Le plugin assemble les
pages avec ces pieces (Fenetre.java), un menu peut donc grandir sans nouvelle image.
Coffres : les fonds et les cases de niveau, dans design/nexo puis serveur/plugins/Nexo. Le menu principal a un fond par nombre d'entrees.
Dessin d'origine : styles/progres.py.
"""
import re
import shutil
import sys
from pathlib import Path

import yaml
from PIL import Image

ICI = Path(__file__).resolve().parent
sys.path[:0] = [str(ICI / "styles"), str(ICI)]
from pixel import biseau, carreler, ecrire, grand, icone, logo, lueur, rect, rune, toile  # noqa: E402
from progres import GRIS, OR, cadre_progres, coffre_bouton, coffre_case, coffre_fond, coffre_niveau, fenetre, relier  # noqa: E402
import charte  # noqa: E402
from charte import DESIGN, NEXO, SORTIE  # noqa: E402

RESSOURCES = SORTIE.parent
VERT = ("#1F9E5A", "#7BF0A8", "#0F5E34", "#157A44")
JADE = ("#1C8A66", "#8FF5D0", "#0B4231", "#0E3A2D")
TITRE_JADE = (("#E9FFF6", "#8FF5D0", "#74DDB6", "#2E9C76"), "#0E5A41", "#04100C", 2)


# ------------------------------------------------------------------ pages
def objets():
    """Tous les objets nommes dans les reglages. Ni les listes de comptage, jamais affichees, ni les biomes."""
    vus = set()

    def lire(x):
        if isinstance(x, dict):
            for k, v in x.items():
                if k not in ("pareils", "biome"):
                    lire(str(k))
                    lire(v)
        elif isinstance(x, list):
            for v in x:
                lire(v)
        elif isinstance(x, str) and re.fullmatch(r"[A-Z][A-Z0-9_]{2,}( \d+)?", x):
            vus.add(x.split()[0].lower())
    for f in sorted(RESSOURCES.rglob("*.yml")):
        if f.name not in ("compteurs.yml", "plugin.yml"):
            lire(yaml.safe_load(f.read_text()))
    return sorted(vus | {"knowledge_book", "gold_ingot", "player_head"})


def tete(cote):
    """Une tete de joueur : le jeu la dessine a part, elle n'a ni texture d'objet ni modele."""
    peau = charte.texture("entity/player/wide/steve")
    t = peau.crop((8, 8, 16, 16))
    t.alpha_composite(peau.crop((40, 8, 48, 16)))
    k = cote * 4 * 7 // 8 // 8
    r = Image.new("RGBA", (cote * 4, cote * 4))
    r.alpha_composite(t.resize((8 * k, 8 * k), Image.NEAREST), ((cote * 4 - 8 * k) // 2,) * 2)
    return r


def pages():
    fenetre("").save(SORTIE / "fenetre.png")
    for tons, nom in ((GRIS, "gris"), (OR, "or"), (VERT, "vert"), (JADE, "jade")):
        for genre in ("tache", "but", "defi"):
            for cote in (26, 36):
                cadre_progres(genre, cote, tons).save(SORTIE / f"c-{genre}-{nom}-{cote}.png")
    for nom, c in (("jade", "#1C8A66"), ("or", "#FFC83A")):
        t = toile(125, 125)
        lueur(t, 62, 62, 62, c, .6, 6)
        t.save(SORTIE / f"halo-{nom}.png")
    rune("glyphara", "#8FFFD9", 4).save(SORTIE / "rune.png")
    rune("valide", "#7BF0A8", 1).save(SORTIE / "coche.png")
    for nom, t in (("logo", "GLYPHARA"), ("logo-wiki", "WIKI")):
        logo(t, 2, *TITRE_JADE).save(SORTIE / f"{nom}.png")
    manque, noms = [], objets()
    for o in noms:
        try:
            for prefixe, cote in (("o", 16), ("grand", 24)):
                im = tete(cote) if o == "player_head" else icone(o, cote)
                assert im.getbbox(), "image vide"
                im.save(SORTIE / f"{prefixe}-{o}.png")
        except Exception as e:      # un bloc sans objet, une machine animee... : a nommer, pas a cacher
            manque.append(f"{o} ({type(e).__name__} {e})")
    inutiles = [f for f in SORTIE.glob("*.png") if re.match(r"(o|grand)-", f.name) and f.stem.split("-", 1)[1] not in noms]
    for f in inutiles:
        f.unlink()
    print(f"pages : {len(noms) - len(manque)} objets" + (f", {len(inutiles)} images inutiles retirees" if inutiles else ""))
    return manque


# ------------------------------------------------------------------ coffres, en double resolution
def coffre(lignes, rangs=()):
    """Fenetre de coffre. rangs : lignes dont les neuf cases sont dessinees."""
    h = (114 + lignes * 18) * 2
    im = coffre_fond(352, h, lignes, "")
    ys = [17 + 18 * r for r in rangs] + [lignes * 18 + 30 + 18 * r for r in range(3)] + [lignes * 18 + 88]
    for y in ys:
        for c in range(9):
            coffre_case(im, (7 + 18 * c) * 2, y * 2, "")
    return im


def mot(im, y, t):
    c = toile(176, im.height // 2)
    ecrire(c, t, 8, y, "#404040")
    im.alpha_composite(grand(c, 2))


def boutons(im, lignes, achat, possible):
    y = (17 + 18 * (lignes - 1)) * 2
    coffre_bouton(im, 14, y, 108, 36, "Retour", False)
    coffre_bouton(im, 14 + 108, y, 216, 36, achat, possible)


def arbre(n):
    """Cases du menu principal : memes places que Coffres.arbre, dans le plugin."""
    b, r = max(1, (n + 3) // 4), []
    for i in range(b):
        ici, ligne = (n - len(r) + b - i - 1) // (b - i), 2 if b == 1 else 1 + 2 * i if b == 2 else 2 * i
        r += [(2 + 2 * k, ligne) for k in range(ici)]
    return r


def coffre_menus(n):
    im, c = coffre(5), toile(176, 204)
    biseau(c, 4, 16, 171, 107, "#000000", "#373737", "#FFFFFF", 1)
    carreler(c, 5, 17, 170, 106, [("deepslate_tiles", 8), ("cracked_deepslate_tiles", 1), ("deepslate_bricks", 1)], 3, .5, "#0A0A10")
    p = [(16 + 18 * x, 26 + 18 * y) for x, y in arbre(n)]
    ys = sorted({y for _, y in p})
    relier(c, [(30, 62, 37, 62), (37, min(ys[0], 62), 37, max(ys[-1], 62))] + [(37, y, max(x for x, yy in p if yy == y), y) for y in ys])
    lueur(c, 21, 62, 13, JADE[0], .7, 4)
    c.alpha_composite(cadre_progres("defi", 26, JADE), (8, 49))
    c.alpha_composite(rune("glyphara", "#8FFFD9", 1), (17, 58))
    for x, y in p:
        c.alpha_composite(cadre_progres("tache", 20), (x - 10, y - 10))
    im.alpha_composite(grand(c, 2))
    return im


def coffre_generateur(dernier):
    im = coffre(6, (0, 2) if dernier else (0, 2, 4))
    mot(im, 39, "Maintenant, sur 100 blocs")
    mot(im, 75, "C'est le dernier niveau." if dernier else "Ensuite, sur 100 blocs")
    boutons(im, 6, "Niveau maximum" if dernier else "Améliorer", not dernier)
    return im


def coffre_palier(dernier):
    im = coffre(6, (0, 2) if dernier else (0, 2, 4))
    mot(im, 39, "Ton île" if dernier else "Pour le palier suivant")
    mot(im, 75, "C'est le dernier palier." if dernier else "Ce que tu gagnes")
    boutons(im, 6, "Palier maximum" if dernier else "Passer le palier", not dernier)
    return im


def coffre_creation():
    """Trois tableaux de 3 x 4 cases, et le nom de l'ile dessous."""
    im = coffre(5)
    for n, (cle, nom, ciel) in enumerate((("prairie", "Prairie", "#8FBBC9"), ("desert", "Désert", "#DDBE92"), ("champignons", "Mycélium", "#8A968F"))):
        x, c = 7 + 54 * n, toile(54, 90)
        biseau(c, 0, 0, 53, 71, ciel, "#373737", "#FFFFFF", 1)
        rect(c, 1, 1, 52, 1, "#000000", 60)
        im.alpha_composite(grand(c, 2), (x * 2, 34))
        ile = Image.open(DESIGN / f"iles/build-{cle}.png").convert("RGBA")
        ile = ile.crop(ile.getbbox())
        ile.thumbnail((100, 126), Image.LANCZOS)
        im.alpha_composite(ile, (x * 2 + 54 - ile.width // 2, 34 + 72 - ile.height // 2))
        coffre_bouton(im, x * 2, 34 + 144, 108, 36, nom, True)
    return im


def entrees_coffre():
    m = yaml.safe_load((RESSOURCES / "textes/menus.yml").read_text())
    return sum(x.get("affichage", "coffre") == "coffre" for x in m["entrees"])


def coffres():
    n = entrees_coffre()
    for f in NEXO.glob("pack/assets/glyphara/textures/gui/menus_*.png"):
        f.unlink()
    charte.declarer("glyphara_menus.yml", "Fond du menu principal en coffre. Le nombre est celui des entrees de textes/menus.yml.", charte.tuiles(coffre_menus(n), f"menus_{n}"))
    charte.declarer("glyphara_gui.yml", "Fond du menu de creation d'ile.", charte.tuiles(coffre_creation(), "creation"))
    charte.declarer("glyphara_generateur.yml", "Fonds du menu du generateur.", charte.tuiles(coffre_generateur(False), "generateur") + charte.tuiles(coffre_generateur(True), "generateur_max"))
    charte.declarer("glyphara_palier.yml", "Fonds du menu du palier.", charte.tuiles(coffre_palier(False), "palier") + charte.tuiles(coffre_palier(True), "palier_max"))
    charte.modeles({f"niveau_{i}_{etat}": coffre_niveau(i, etat).resize((32, 32), Image.NEAREST) for i in range(1, 11) for etat in ("passe", "actuel", "futur")})
    shutil.copytree(NEXO, DESIGN.parent / "serveur/plugins/Nexo", dirs_exist_ok=True)
    print(f"coffres : menu principal a {n} entrees, creation, generateur, palier")


if __name__ == "__main__":
    coffres()
    manque = pages()
    if manque:
        sys.exit("SANS IMAGE : " + " ; ".join(manque))
