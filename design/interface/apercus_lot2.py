#!/usr/bin/env python3
"""Apercus du Lot 2 : menu du generateur (coffre), /menus sur deux colonnes, accueil, categorie et fiche du wiki.

    python3 design/interface/apercus_lot2.py     ecrit apercus/lot2

Les pages passent par le vrai moteur de MC GUI (design/outils/RendrePage.java). Rien n'est ecrit dans le plugin ni dans le pack Nexo.
"""
import shutil
import subprocess
import tempfile
from html import escape
from pathlib import Path

import yaml
from PIL import Image, ImageDraw, ImageEnhance

import charte
from charte import DESIGN, PALETTE, SORTIE, cadre, glyphe, pierre, police, rgb
from rendu_blocs import Vue

RACINE = DESIGN.parent
APERCUS = RACINE / "apercus/lot2"
MCGUI = RACINE / "livraisons/lot0b-mcgui/volume/plugins/MCGUI-0.9.1.jar"
D = yaml.safe_load((charte.ICI / "lot2.yml").read_text())
GEN, MIN = D["generateur"], D["minerais"]
NIVEAUX = GEN["niveaux"]

# Nouveaux glyphes du lot, a deplacer dans charte.py une fois valides
NOUVEAUX = {
    "generateur": "#.......#|.#.....#.|..#...#..|.........|...###...|...#.#...|...##....|.........|####.####",
    "minerai":    "######.##|#.......#|#..#....#|#......#.|#....#..#|#.#.....#|#....#..#|#........|###.#####",
    "commande":   ".#.......|..#......|...#.....|....#....|...#.....|..#......|.#.......|.........|....#####",
    "wiki":       ".........|###...###|#..#.#..#|#...#...#|#.......#|#...#...#|###.#.###|...#.#...|....#....",
    "chercher":   "..###....|.#...#...|#.....#..|#..#..#..|#........|.#...#...|..###.#..|.......#.|........#",
}


def controler():
    assert len(NIVEAUX) == 8 and len(GEN["ordre"]) == 9 and list(MIN) == GEN["ordre"]
    for i, n in enumerate(NIVEAUX, 1):
        assert sum(n["taux"]) == 100, f"niveau {i} : {sum(n['taux'])} %"
        m = sum(t * v for t, v in zip(n["taux"], GEN["valeurs"])) / 100
        assert abs(m - n["moyenne"]) < .0101, f"niveau {i} : valeur moyenne {m}, {n['moyenne']} dans le plan"
    nombres = {c["cle"]: c["nombre"] for c in D["categories"]}
    assert (nombres["minerais"], nombres["generateur"], nombres["commandes"]) == (9, 8, len(D["commandes"]))
    for nom, g in NOUVEAUX.items():
        l = g.split("|")
        assert len(l) == 9 and all(len(x) == 9 for x in l) and g not in charte.GLYPHES.values(), nom
    for m in D["menus"]:
        assert police(16).getlength(m["texte"]) <= 330, "trop long pour une colonne : " + m["texte"]


def bloc(nom, cote):
    """Un bloc comme dans une case d'inventaire."""
    im = Vue({(0, 0, 0): nom}, lambda n: (255, 255, 255), lacet=45, tangage=30, px=160).image(marge=0)
    im = im.crop(im.getbbox())
    k = cote / max(im.size)
    im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
    r = Image.new("RGBA", (cote, cote))
    r.alpha_composite(im, ((cote - im.width) // 2, (cote - im.height) // 2))
    return r


def fond(l, h):
    im = Image.open(RACINE / "apercus/lot1/ile-prairie.png").convert("RGB")
    k = max(l / im.width, h / im.height)
    im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
    x, y = (im.width - l) // 2, (im.height - h) // 2
    return ImageEnhance.Brightness(im.crop((x, y, x + l, y + h))).enhance(.5)


# ------------------------------------------------------------------ menu du generateur, 9 x 6
def texte(d, x, y, t, taille, couleur, ancre="la", ombre=None):
    if ombre:
        d.text((x + taille // 8, y + taille // 8), t, font=police(taille), fill=rgb(ombre), anchor=ancre)
    d.text((x, y), t, font=police(taille), fill=rgb(couleur), anchor=ancre)


def fond_generateur(dernier):
    """Fond en double resolution, comme celui du Lot 1. Deux versions : avec un niveau suivant, ou au dernier niveau."""
    e, lignes = 2, 6
    l, h = 176 * e, (114 + lignes * 18) * e
    im = Image.new("RGBA", (l, h))
    tuile = pierre(64, (PALETTE["calcaire"], "#BCB49E", "#CDC6B2"), 4, 9, .8)
    for x in range(0, l, 64):
        for y in range(0, h, 64):
            im.paste(tuile, (x, y))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, l - 1, h - 1), outline=rgb(PALETTE["encre"]), width=2)
    d.rectangle((2, 2, l - 3, 5), fill=rgb(PALETTE["calcaire-clair"]))
    d.rectangle((2, 2, 5, h - 3), fill=rgb(PALETTE["calcaire-clair"]))
    d.rectangle((2, h - 6, l - 3, h - 3), fill=rgb(PALETTE["taille"]))
    d.rectangle((l - 6, 2, l - 3, h - 3), fill=rgb(PALETTE["taille"]))

    def case(c, y, couleur):
        x = (7 + 18 * c) * e
        cadre(im, x, y, 18 * e, 18 * e, True)
        d.rectangle((x + 2, y + 2, x + 18 * e - 3, y + 18 * e - 3), fill=rgb(couleur))

    def bouton(c, n, t, couleur, clair, ombre, encre):
        x, y, lb, hb = (7 + 18 * c) * e + 1, (17 + 90) * e + 1, 18 * n * e - 2, 18 * e - 2
        d.rectangle((x, y, x + lb - 1, y + hb - 1), fill=rgb(PALETTE["encre"]))
        d.rectangle((x + 2, y + 2, x + lb - 3, y + hb - 3), fill=rgb(ombre))
        d.rectangle((x + 2, y + 2, x + lb - 5, y + hb - 5), fill=rgb(clair))
        d.rectangle((x + 4, y + 4, x + lb - 5, y + hb - 5), fill=rgb(couleur))
        texte(d, x + lb / 2, y + hb / 2 + 1, t, 16, encre, "mm")

    for c in range(9):
        case(c, 17 * e, PALETTE["basalte"])
        case(c, (17 + 36) * e, "#B3AB96")
        if not dernier:
            case(c, (17 + 72) * e, "#B3AB96")
    texte(d, 8 * e, (17 + 27) * e + 1, "Maintenant, sur 100 blocs", 16, PALETTE["encre"], "lm")
    texte(d, 8 * e, (17 + 63 + (9 if dernier else 0)) * e + 1, "C'est le dernier niveau." if dernier else "Ensuite, sur 100 blocs", 16, PALETTE["encre"], "lm")
    bouton(0, 3, "Retour", PALETTE["basalte"], "#6A6353", "#1F1C17", PALETTE["craie"])
    if dernier:
        bouton(3, 6, "Niveau maximum", PALETTE["calcaire-ombre"], PALETTE["taille"], PALETTE["taille"], PALETTE["encre-douce"])
    else:
        bouton(3, 6, "Améliorer", PALETTE["jade"], "#45B68D", "#0E5A41", PALETTE["craie"])
    for lg in range(4):
        for c in range(9):
            case(c, ((lignes * 18 + 30 + 18 * lg) if lg < 3 else (lignes * 18 + 88)) * e, "#B3AB96")
    return im


def tuile_niveau(n, etat):
    """Icone 16 x 16 en double resolution. passe : chiffre jade ; actuel : case jade ; futur : chiffre eteint."""
    im = Image.new("RGBA", (32, 32), rgb(PALETTE["jade"] if etat == "actuel" else PALETTE["basalte"]))
    d = ImageDraw.Draw(im)
    if etat == "actuel":
        d.rectangle((0, 0, 31, 1), fill=rgb(PALETTE["jade-vif"]))
        d.rectangle((0, 0, 1, 31), fill=rgb(PALETTE["jade-vif"]))
        d.rectangle((0, 30, 31, 31), fill=rgb("#0E5A41"))
        d.rectangle((30, 0, 31, 31), fill=rgb("#0E5A41"))
    c = {"passe": PALETTE["jade-vif"], "actuel": PALETTE["craie"], "futur": PALETTE["taille"]}[etat]
    b = police(16).getbbox(str(n))
    d.text(((32 - b[2] - b[0]) // 2 + 1, (32 - b[3] - b[1]) // 2), str(n), font=police(16), fill=rgb(c))
    return im


def milliers(n):
    return f"{n:,}".replace(",", " ")


def menu_generateur(niveau):
    dernier = niveau == len(NIVEAUX)
    im = fond_generateur(dernier)
    im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    d = ImageDraw.Draw(im)
    texte(d, 32, 22, f"Générateur, niveau {niveau}", 32, PALETTE["encre"])
    texte(d, 32, (6 * 18 + 20) * 4 - 2, "Inventaire", 32, "#404040")

    def poser(c, lg, icone, n=1):
        x, y = (8 + 18 * c) * 4, (18 + 18 * lg) * 4
        im.alpha_composite(icone, (x, y))
        if n > 1:
            texte(d, x + 68, y + 64, str(n), 32, "#FFFFFF", "rs", "#3F3F3F")

    for i in range(1, 9):
        t = tuile_niveau(i, "passe" if i < niveau else "actuel" if i == niveau else "futur")
        poser(i - 1, 0, t.resize((64, 64), Image.NEAREST))
    g = Image.new("RGBA", (64, 64))
    g.alpha_composite(glyphe("wiki", PALETTE["craie"], 4), (14, 14))
    poser(8, 0, g)
    for lg, n in ((2, niveau), (4, niveau + 1)):
        if n <= 8:
            for c, (cle, taux) in enumerate(zip(GEN["ordre"], NIVEAUX[n - 1]["taux"])):
                if taux:
                    poser(c, lg, bloc(MIN[cle]["bloc"], 64), taux)
    return im


def bulle(lignes):
    """Infobulle du jeu, agrandie 4 fois."""
    f = police(32)
    l, h = int(max(f.getlength(t) for t, _ in lignes)) + 32, 40 * len(lignes) + 32
    im = Image.new("RGBA", (l, h), rgb("#100010", 244))
    d = ImageDraw.Draw(im)
    d.rectangle((4, 4, l - 5, h - 5), outline=rgb("#2B0B66"), width=4)
    for i, (t, c) in enumerate(lignes):
        texte(d, 16, 18 + 40 * i, t, 32, c, ombre="#1A1A1A")
    return im


def coffres():
    a, b = NIVEAUX[4], NIVEAUX[5]
    lignes = [("Passer au niveau 6", PALETTE["jade-vif"])]
    for cle, x, y in zip(GEN["ordre"], a["taux"], b["taux"]):
        if y > x:
            lignes.append((f"{MIN[cle]['nom']} : {x} → {y}" if x else f"{MIN[cle]['nom']} : {y}, nouveau", PALETTE["calcaire-clair"]))
    lignes.append((f"Prix : ${milliers(b['prix'])}", PALETTE["laiton"]))
    m, t = menu_generateur(5), bulle(lignes)
    im = fond(1280, 1000).convert("RGBA")
    im.alpha_composite(m, (80, 56))
    x, y = 80 + 152 * 4, 56 + (17 + 99) * 4
    im.alpha_composite(t, (x + 44, y - t.height + 40))
    d = ImageDraw.Draw(im)      # curseur
    d.polygon([(x, y), (x, y + 34), (x + 8, y + 27), (x + 14, y + 40), (x + 20, y + 37), (x + 14, y + 25), (x + 25, y + 25)], fill="white", outline="black")
    im.convert("RGB").save(APERCUS / "coffre-generateur.png")
    im = fond(1560, 1000).convert("RGBA")
    im.alpha_composite(menu_generateur(1), (50, 56))
    im.alpha_composite(menu_generateur(8), (806, 56))
    im.convert("RGB").save(APERCUS / "coffre-generateur-1-et-8.png")


# ------------------------------------------------------------------ pages
def e(t):
    t = escape(t)
    for p in ":!?%":
        t = t.replace(" " + p, "\u00a0" + p)
    return t


def img(nom, classe=""):
    return f'<img class="{classe}" src="{nom}.png" alt="">'


def niche(g, c="jade"):
    return f'<span class="niche">{img(f"g-{g}-{c}")}</span>'


def page(titre, style, corps):
    return (f'<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>{e(titre)}</title><meta name="ui:overlay" content="rgba(20, 22, 18, 0.45)"><link rel="stylesheet" href="style.css">'
            f"<style>{style}</style></head><body>{corps}</body></html>")


TETE = ("header{display:flex;align-items:center;gap:16px;padding-bottom:14px;border-bottom:4px solid var(--taille);box-shadow:0 2px 0 var(--calcaire-clair)}")
CARTE = ("background:var(--calcaire-clair);border:2px solid var(--taille);box-shadow:inset -2px -2px 0 var(--calcaire-ombre);cursor:pointer;")
GRAND = ".stele{left:52px;top:34px;width:920px;height:508px;"


def page_menus():
    style = (".stele{left:52px;top:96px;width:920px;height:384px;padding:24px 28px}" + TETE +
             ".grille{display:flex;flex-wrap:wrap;gap:12px;margin-top:14px}.choix{display:flex;align-items:center;gap:16px;width:422px;height:68px;padding:0 12px;" + CARTE +
             "}.choix .doux{display:block}")
    c = "".join(f'<a class="choix">{niche(m["glyphe"])}<div>{e(m["titre"])}<span class="doux">{e(m["texte"])}</span></div></a>' for m in D["menus"])
    return page("Glyphara", style, f'<div class="stele"><header>{niche("glyphara")}<div><h1>Glyphara</h1><p class="doux">Que veux-tu faire\u00a0?</p></div></header>'
                f'<div class="grille">{c}</div>{img("mousse-bas", "mousse-b")}</div>')


def page_accueil():
    total = sum(c["nombre"] for c in D["categories"])
    style = (".stele{left:52px;top:62px;width:920px;height:452px;padding:24px 28px}" + TETE + ".grille{display:flex;flex-wrap:wrap;gap:14px;margin-top:18px}"
             ".carte{width:276px;height:136px;padding:16px;" + CARTE + "}.haut{display:flex;align-items:center;gap:14px;margin-bottom:14px}"
             ".haut .doux{display:block}.cherche{background:none;border-color:var(--calcaire-ombre);box-shadow:none;cursor:default}")
    c = "".join(f'<a class="carte"><div class="haut">{niche(x["glyphe"])}<div>{e(x["nom"])}<span class="doux">{x["nombre"]} fiches</span></div></div>'
                f'<p>{e(x["texte"])}</p></a>' for x in D["categories"])
    c += f'<div class="carte cherche"><div class="haut">{niche("chercher", "craie")}<div>Chercher</div></div><p>Tape <code>/wiki fer</code> dans le chat.</p></div>'
    return page("Wiki", style, f'<div class="stele"><header>{niche("wiki")}<div><h1>Wiki</h1><p class="doux">{total} fiches, tirées des réglages du serveur.</p></div></header>'
                f'<div class="grille">{c}</div>{img("mousse-bas", "mousse-b")}</div>')


NAV = ("nav{width:216px;flex:none;padding:26px 0 0 28px}nav h1{margin:0 0 14px 4px}.rub{display:flex;align-items:center;gap:12px;height:48px;padding-left:4px;cursor:pointer}"
       ".rub .niche{width:36px;height:36px}.rub .niche img{width:18px;height:18px}.actif{color:#0F6A4B}nav .bouton{width:172px;margin:22px 0 0 4px}"
       ".volet{position:absolute;left:252px;top:26px;width:632px;height:446px;display:flex;flex-direction:column}")


def nav(active):
    return ("<nav><h1>Wiki</h1>" + "".join(f'<a class="rub{" actif" if c["cle"] == active else ""}">{niche(c["glyphe"], "jade" if c["cle"] == active else "craie")}'
            f'<span>{e(c["nom"])}</span></a>' for c in D["categories"]) + '<a class="bouton">Accueil</a></nav>')


def des(cle):
    i = GEN["ordre"].index(cle)
    return next(n for n, x in enumerate(NIVEAUX, 1) if x["taux"][i])


def page_categorie():
    style = (GRAND + "display:flex}" + NAV + ".grille{display:flex;flex-wrap:wrap;gap:12px;margin-top:20px}"
             ".carte{display:flex;align-items:center;gap:12px;width:202px;height:104px;padding:0 12px;" + CARTE + "}.carte img{width:48px;height:48px;image-rendering:auto}"
             ".carte .doux{display:block}")
    c = "".join(f'<a class="carte">{img("b-" + k)}<div>{e(m["nom"])}<span class="doux">Niveau {des(k)}</span></div></a>' for k, m in MIN.items())
    return page("Minerais", style, f'<div class="stele">{nav("minerais")}<section class="volet"><h2>Minerais</h2>'
                f'<p class="doux">Et le niveau de générateur où chacun apparaît.</p><div class="grille">{c}</div></section>{img("mousse-bas", "mousse-b")}</div>')


def page_fiche(cle):
    i, m = GEN["ordre"].index(cle), MIN[cle]
    taux = [n["taux"][i] for n in NIVEAUX]
    haut = max(taux)
    style = (GRAND + "display:flex}" + NAV + ".titre{display:flex;align-items:center;gap:18px}.titre .niche{width:76px;height:76px}.titre .niche img{width:56px;height:56px;image-rendering:auto}"
             ".volet h3{font-weight:400;font-size:16px;margin-top:22px}.barres{display:flex;gap:8px;align-items:flex-end;height:152px;border-bottom:4px solid var(--taille)}"
             ".col{width:72px;text-align:center}.barre{background:var(--jade);box-shadow:inset 2px 2px 0 #45B68D,inset -2px 0 0 #0E5A41}"
             ".pieds{display:flex;gap:8px;margin-top:4px}.pieds span{width:72px;text-align:center;color:var(--encre-douce)}"
             ".faits{margin-top:16px}.bas{margin-top:auto;display:flex;gap:12px}.bas .fin{margin-left:auto}")
    barres = "".join(f'<div class="col">{f"{t} %" if t else "<span class=doux>0 %</span>"}<div class="barre" style="height:{round(116 * t / haut)}px"></div></div>'.replace(" %", "\u00a0%") for t in taux)
    pieds = "".join(f"<span>Niv. {n}</span>" for n in range(1, 9))
    ordre = GEN["ordre"]
    avant, apres = MIN[ordre[i - 1]]["nom"], MIN[ordre[(i + 1) % 9]]["nom"]
    return page(m["nom"], style, f'<div class="stele">{nav("minerais")}<section class="volet"><div class="titre"><span class="niche">{img("b-" + cle)}</span><div><h2>{e(m["nom"])}</h2>'
                f'<p>{e(m["texte"])}</p></div></div><h3>Chance par bloc, selon le niveau du générateur</h3><div class="barres">{barres}</div><div class="pieds">{pieds}</div>'
                f'<p class="faits">Se mine avec une {e(m["outil"])}.</p>'
                f'<div class="bas"><a class="bouton">Tous les minerais</a><a class="bouton fin">← {e(avant)}</a><a class="bouton">{e(apres)} →</a></div></section>{img("mousse-bas", "mousse-b")}</div>')


def pages():
    with tempfile.TemporaryDirectory() as t:
        t = Path(t)
        for f in SORTIE.iterdir():
            if f.suffix in (".png", ".css"):
                shutil.copy(f, t)
        for nom in NOUVEAUX:
            for suffixe, c in (("jade", "jade-vif"), ("craie", "craie")):
                glyphe(nom, PALETTE[c], 4).save(t / f"g-{nom}-{suffixe}.png")
        for cle, m in MIN.items():
            bloc(m["bloc"], 112).save(t / f"b-{cle}.png")
        fond(2048, 1152).save(t / "fond.png")
        args = []
        for nom, h in (("page-menus", page_menus()), ("wiki-accueil", page_accueil()), ("wiki-categorie", page_categorie()), ("wiki-fiche", page_fiche("fer"))):
            (t / f"{nom}.html").write_text(h)
            args += [t / f"{nom}.html", APERCUS / f"{nom}.png", "1024", "576", t / "fond.png", "-"]
        subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *map(str, args)], check=True)


if __name__ == "__main__":
    APERCUS.mkdir(parents=True, exist_ok=True)
    controler()
    charte.GLYPHES.update(NOUVEAUX)
    coffres()
    pages()
    print("apercus ecrits dans", APERCUS)
