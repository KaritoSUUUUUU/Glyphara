#!/usr/bin/env python3
"""Apercus du Lot 4 : la boutique en calcaire. Aucun code du plugin n'est encore ecrit : les pages sont composees ici, avec les prix de boutique.yml.

    (cd plugin && mvn package)  puis  python3 design/interface/apercus_lot4.py

Les pages sont dessinees par le moteur de MC GUI, avec la feuille de style livree. Les coffres sont des images simulees, faites des memes pieces que les menus en place.
"""
import re
import shutil
import subprocess
import tempfile
from html import escape
from pathlib import Path

import yaml
from PIL import Image, ImageDraw

from apercus_lot2 import MCGUI, PAGES, bulle, fond, milliers
from charte import BASALTE, DESIGN, JADE, PALETTE, PIERRE_CLAIRE, Fond, glyphe, objet, police, rgb, texte

RACINE = DESIGN.parent
APERCUS = RACINE / "apercus/lot4"
RES = RACINE / "plugin/src/main/resources"
RAYONS = yaml.safe_load((RES / "boutique.yml").read_text())["rayons"]
GLYPHE = {"minerais": "minerai", "recoltes": "prairie", "butin": "butin", "terrain": "terre", "graines": "pousse", "arbres": "arbre", "animaux": "animal", "decoration": "lanterne"}
VENTE = [r for r, x in RAYONS.items() if x["sens"] == "vente"]
ACHAT = [r for r in RAYONS if r not in VENTE]

# Un joueur au palier 2 qui rentre de sa mine : ce qu'il a sur lui, et son argent
SAC = {"COBBLESTONE": 640, "COAL": 96, "COPPER_INGOT": 74, "IRON_INGOT": 82, "WHEAT": 45, "OAK_LOG": 24, "DIRT": 12}
ARGENT = 1850


def dollars(n):
    """Comme Textes.prix : $20, $20,50."""
    c = round(n * 100)
    return "$" + milliers(c // 100).replace(" ", " ") + (f",{c % 100:02d}" if c % 100 else "")


def article(rayon, cle):
    return RAYONS[rayon]["articles"][cle]


def vendable(rayon):
    """(objets sur soi, ce qu'ils rapportent) pour un rayon."""
    l = [(SAC[c], SAC[c] * a["prix"]) for c, a in RAYONS[rayon]["articles"].items() if c in SAC]
    return sum(n for n, _ in l), sum(p for _, p in l)


# ------------------------------------------------------------------ pages
TETE = """<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>Boutique</title><meta name="ui:overlay" content="rgba(20, 22, 18, 0.45)"><link rel="stylesheet" href="style.css"><style>
.stele { left: 52px; top: 34px; width: 920px; height: 508px; %s }
.carte { display: flex; align-items: center; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); cursor: pointer; }
.carte .doux { display: block; }
.solde { color: var(--craie); background: var(--basalte) url("basalte.png"); box-shadow: inset 2px 2px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); padding: 5px 12px 6px; white-space: nowrap; }
.solde b { font-weight: 400; color: var(--jade-vif); }
h3 { font-size: 16px; font-weight: 400; color: var(--encre-douce); }
%s</style></head><body>
"""
ACCUEIL = """
header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }
header div { flex: 1; }
.sac { display: flex; align-items: center; gap: 16px; height: 84px; margin-top: 16px; padding: 0 16px; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
.sac div { flex: 1; }
.sac .doux { display: block; }
h3 { margin: 14px 0 6px; }
.rangee { display: flex; gap: 12px; }
.vend .carte { flex: 1; height: 78px; gap: 14px; padding: 0 14px; }
.achete .carte { flex: 1; height: 84px; flex-direction: column; justify-content: center; gap: 6px; }
.achete .niche { width: 36px; height: 36px; }
.achete .niche img { width: 18px; height: 18px; }
"""
RAYON = """
nav { width: 216px; flex: none; padding: 24px 0 0 28px; }
nav h1 { margin: 0 0 8px 4px; }
nav h3 { margin: 6px 0 4px 4px; }
.rub { display: flex; align-items: center; gap: 12px; height: 41px; padding-left: 4px; white-space: nowrap; }
.rub .niche { width: 34px; height: 34px; }
.rub .niche img { width: 18px; height: 18px; }
.actif { color: #0F6A4B; }
.volet { position: absolute; left: 252px; top: 24px; width: 632px; height: 452px; }
.haut { display: flex; align-items: center; justify-content: space-between; height: 60px; }
.grille { position: absolute; left: 0; top: 74px; width: 364px; display: flex; flex-wrap: wrap; gap: 9px 12px; }
.grille .carte { width: 176px; height: 68px; gap: 10px; padding-left: 8px; white-space: nowrap; }
.grille .pris { border-color: var(--jade); background: #EDE7D8; box-shadow: inset 2px 2px 0 var(--jade), inset -2px -2px 0 var(--jade); }
.objet { position: relative; flex: none; width: 36px; height: 36px; }
.objet img { width: 36px; height: 36px; image-rendering: auto; }
.nom { flex: 1; }
.prix { display: flex; justify-content: space-between; padding-right: 8px; color: var(--encre-douce); }
.prix b { font-weight: 400; color: #0F6A4B; }
.detail { position: absolute; left: 376px; top: 74px; width: 256px; height: 376px; padding: 14px; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
.quoi { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.quoi .niche { width: 56px; height: 56px; }
.quoi .niche img { width: 40px; height: 40px; image-rendering: auto; }
.quoi .niche .g { width: 36px; height: 36px; image-rendering: pixelated; }
.quoi .doux { display: block; }
.bas { position: absolute; left: 14px; right: 14px; bottom: 14px; }
.bas p { margin-bottom: 8px; }
.quoi-faire { display: flex; justify-content: space-between; }
.bas .bouton { justify-content: space-between; height: 40px; padding: 0 14px; margin-top: 6px; }
.fait { color: #0F6A4B; }
.non { color: var(--rouille); }
"""
RAPPEL = '<p class="rappel"><span class="touche">Shift</span> pour quitter</p></body></html>'
niche = lambda g, ton="jade": f'<span class="niche"><img class="g" src="g-{g}-{ton}.png"></span>'
image = lambda cle: f'<img src="o-{cle.lower()}.png">'
solde = lambda argent: f'<span class="solde">Tu as <b>{dollars(argent)}</b></span>'
sortie = lambda mot: f'<a class="quitter">{mot}<span class="touche">Q</span></a>'


def page_accueil():
    n, total = (sum(x) for x in zip(*(vendable(r) for r in VENTE)))
    noms = [a["nom"].lower() for r in VENTE for c, a in RAYONS[r]["articles"].items() if c in SAC]
    s = TETE % ("padding: 24px 28px;", ACCUEIL) + f"""<div class="stele"><header>{niche("boutique")}<div><h1>Boutique</h1><p class="doux">Tobin achète tes récoltes et vend de quoi bâtir.</p></div>{solde(ARGENT)}</header>
<div class="sac">{niche("coffre")}<div>{n} objets à vendre sur toi<span class="doux">{escape(", ".join(noms[:4]).capitalize())} et {len(noms) - 4} autres.</span></div><a class="bouton principal">Tout vendre : {dollars(total)}</a></div>
<h3>Tu vends</h3><div class="rangee vend">"""
    for r in VENTE:
        combien = vendable(r)[1]
        s += f'<a class="carte">{niche(GLYPHE[r])}<div>{RAYONS[r]["nom"]}<span class="doux">{dollars(combien) + " sur toi" if combien else "Rien sur toi"}</span></div></a>'
    s += '</div><h3>Tu achètes</h3><div class="rangee achete">'
    for r in ACHAT:
        s += f'<a class="carte">{niche(GLYPHE[r])}<span>{RAYONS[r]["nom"]}</span></a>'
    return s + f"</div><img class='mousse-b' src='mousse-bas.png'></div>{sortie('Fermer')}{RAPPEL}"


def page_rayon(rayon, choisi=None, argent=ARGENT, fait=None, sac=SAC):
    x, vend = RAYONS[rayon], rayon in VENTE
    s = TETE % ("display: flex;", RAYON) + '<div class="stele"><nav><h1>Boutique</h1>'
    for titre, l in (("Tu vends", VENTE), ("Tu achètes", ACHAT)):
        s += f"<h3>{titre}</h3>" + "".join(f'<a class="rub{" actif" if r == rayon else ""}">{niche(GLYPHE[r], "jade" if r == rayon else "craie")}<span>{RAYONS[r]["nom"]}</span></a>' for r in l)
    s += f'</nav><section class="volet"><div class="haut"><div><h2>{x["nom"]}</h2><p class="doux">{escape(x["texte"])}</p></div>{solde(argent)}</div><div class="grille">'
    for c, a in x["articles"].items():
        assert police(16).getlength(a["nom"]) <= 116, a["nom"]
        nb = f"<b>×{sac[c]}</b>" if vend and sac.get(c) else ""
        s += f'<a class="carte{" pris" if c == choisi else ""}"><span class="objet">{image(c)}</span><div class="nom">{a["nom"]}<span class="prix">{dollars(a["prix"])}{nb}</span></div></a>'
    s += '</div><div class="detail">'
    faire = lambda n: f'<p class="quoi-faire"><span>{"Vendre" if vend else "Acheter"}</span><span class="doux">{milliers(n)} sur toi</span></p>'
    bouton = lambda quoi, prix, ton: f'<a class="bouton {ton}"><span>{quoi}</span><span>{prix}</span></a>'
    if choisi is None:
        n, total = vendable(rayon)
        s += f'<div class="quoi">{niche(GLYPHE[rayon])}<div>Tout le rayon<span class="doux">{len([c for c in x["articles"] if c in sac])} articles</span></div></div><p>Choisis un article, ou vends tout le rayon d\'un coup.</p>'
        s += f'<div class="bas">{faire(n)}{bouton("Tout", dollars(total), "principal")}</div>'
    else:
        a = article(rayon, choisi)
        s += f'<div class="quoi"><span class="niche">{image(choisi)}</span><div>{a["nom"]}<span class="doux">{dollars(a["prix"])} pièce</span></div></div><p>{escape(a["texte"])}</p><div class="bas">'
        if vend:
            n = sac.get(choisi, 0)
            s += (f'<p class="fait">{fait}</p>' if fait else "") + faire(n) + (bouton("× 64", dollars(64 * a["prix"]), "") if n >= 64 else bouton("× 64", dollars(64 * a["prix"]), "eteint"))
            s += bouton("Tout", dollars(n * a["prix"]), "principal" if n else "eteint")
        else:
            lots = [l for l in (1, 16, 64) if l <= a.get("paquet", 64)]
            trop = [l for l in lots if l * a["prix"] > argent]
            ligne = f'<p class="fait">{fait}</p>' if fait else f'<p class="non">Il te manque {dollars(trop[0] * a["prix"] - argent)} pour {trop[0]}.</p>' if trop else ""
            s += ligne + faire(sac.get(choisi, 0)) + "".join(bouton(f"× {l}", dollars(l * a["prix"]), "eteint" if l in trop else "principal" if l == lots[0] else "") for l in lots)
        s += "</div>"
    return s + f"</div></section></div>{sortie('Retour')}{RAPPEL}"


def page_menus():
    """La page /menus livree, avec « Boutique » a la place de « Menus en coffre », qui monte dans l'en-tete."""
    h = (PAGES / "menus.html").read_text()
    cartes = re.findall(r' *<a class="choix".*?</a>\n', h)
    assert len(cartes) == 8 and "Menus en coffre" in cartes[7]
    neuve = cartes[1].replace("palier", "boutique")
    neuve = re.sub(r"</span><div>.*?</div>", "</span><div>Boutique<span class=\"doux\">Vendre, acheter, tout vendre.</span></div>", neuve)
    ile, palier, amelio, classement, pas, wiki, regles, _ = cartes
    h = h.replace("".join(cartes), "".join((ile, palier, amelio, neuve, pas, classement, regles, wiki)))
    h = h.replace("</div></header>", '</div><a class="bouton affichage"><img src="g-coffre-craie.png">Menus en coffre</a></header>', 1)
    return h.replace("</style>", "header div { flex: 1; }\n.affichage img { width: 18px; height: 18px; }\n</style>", 1)


def pages():
    apres = {**SAC, "IRON_INGOT": SAC["IRON_INGOT"] - 64}
    plan = {"page-menus": page_menus(), "page-accueil": page_accueil(), "page-vente-rayon": page_rayon("minerais"), "page-vente-article": page_rayon("minerais", "IRON_INGOT"),
            "page-vente-faite": page_rayon("minerais", "IRON_INGOT", ARGENT + 320, "Vendu pour $320", apres), "page-achat-article": page_rayon("terrain", "DIRT"),
            "page-achat-manque": page_rayon("animaux", "COW_SPAWN_EGG"), "page-achat-decoration": page_rayon("decoration", "LANTERN"), "page-recoltes": page_rayon("recoltes", "WHEAT")}
    with tempfile.TemporaryDirectory() as t:
        t = Path(t)
        for f in list((RES / "pages").iterdir()):
            shutil.copy(f, t)
        for g in ("boutique", *GLYPHE.values()):
            for suffixe, c in (("jade", "jade-vif"), ("craie", "craie")):
                glyphe(g, PALETTE[c], 4).save(t / f"g-{g}-{suffixe}.png")
        for c in {c for x in RAYONS.values() for c in x["articles"]}:
            objet(c.lower(), 112).save(t / f"o-{c.lower()}.png")
        fond(2048, 1152).save(t / "fond.png")
        args = []
        for nom, h in plan.items():
            (t / f"{nom}.html").write_text(h)
            args += [str(x) for x in (t / f"{nom}.html", APERCUS / f"{nom}.png", 1024, 576, t / "fond.png", "-")]
        subprocess.run(["java", "-Djava.awt.headless=true", "-cp", MCGUI, DESIGN / "outils/RendrePage.java", *args], check=True)


# ------------------------------------------------------------------ coffres
def tuile(g, actuel=False):
    im = Image.new("RGBA", (32, 32), rgb(PALETTE["jade"] if actuel else PALETTE["basalte"]))
    if actuel:
        d = ImageDraw.Draw(im)
        for r, c in (((0, 0, 31, 1), "#5FE3B0"), ((0, 0, 1, 31), "#5FE3B0"), ((0, 30, 31, 31), "#0E5A41"), ((30, 0, 31, 31), "#0E5A41")):
            d.rectangle(r, fill=rgb(c))
    im.alpha_composite(glyphe(g, PALETTE["craie"], 2), (7, 7))
    return im.resize((64, 64), Image.NEAREST)


class Coffre:
    def __init__(self, lignes, titre):
        self.f, self.lignes, self.titre, self.objets = Fond(lignes), lignes, titre, []

    def poser(self, c, lg, icone, n=1, sombre=False):
        self.f.case(c, lg, PALETTE["basalte"] if sombre else PIERRE_CLAIRE)
        self.objets.append((c, lg, icone, n))

    def image(self):
        im = self.f.im.resize((self.f.im.width * 2, self.f.im.height * 2), Image.NEAREST)
        d = ImageDraw.Draw(im)
        texte(d, 32, 22, self.titre, 32, PALETTE["encre"])
        texte(d, 32, (self.lignes * 18 + 20) * 4 - 2, "Inventaire", 32, "#404040")
        sac = [(k, c, lg, n) for k, (c, lg, n) in {"COBBLESTONE": (0, 0, 64), "COAL": (1, 0, 64), "IRON_INGOT": (2, 0, 64), "COPPER_INGOT": (3, 0, 64), "WHEAT": (4, 0, 45), "OAK_LOG": (5, 0, 24)}.items()]
        for k, c, lg, n in sac:
            self._icone(im, d, c, (self.lignes * 18 + 31 + 18 * lg) * 4, objet(k.lower(), 64), n)
        for c, lg, icone, n in self.objets:
            self._icone(im, d, c, (18 + 18 * lg) * 4, icone, n)
        return im

    @staticmethod
    def _icone(im, d, c, y, icone, n):
        x = (8 + 18 * c) * 4
        im.alpha_composite(icone, (x, y))
        if n > 1:
            texte(d, x + 68, y + 64, str(n), 32, "#FFFFFF", "rs", "#3F3F3F")


def coffre_menus():
    c = Coffre(4, "Glyphara")
    for i, o in enumerate(("grass_block", "beacon", "lava_bucket", "emerald", "gold_block")):
        c.poser(2 * i, 1, objet(o, 64))
    for i, o in enumerate(("wooden_pickaxe", "knowledge_book", "book", "map")):
        c.poser(2 * i + 1, 2, objet(o, 64))
    c.f.bouton(3, 3, 3, "Fermer", BASALTE)
    return c.image()


def coffre_accueil():
    c = Coffre(3, "Boutique")
    c.f.libelle(0, .5, "Tu vends")
    c.f.libelle(4, .5, "Tu achètes")
    for i, r in enumerate(VENTE + ACHAT):
        c.poser(i if i < 3 else i + 1, 1, objet(RAYONS[r]["icone"].lower(), 64))
    c.f.bouton(0, 3, 2, "Retour", BASALTE)
    c.f.bouton(3, 6, 2, "Tout vendre", JADE)
    return c.image()


def coffre_rayon(rayon):
    vend = rayon in VENTE
    c = Coffre(5, f"Boutique, {RAYONS[rayon]['nom']}")
    for i, r in enumerate(RAYONS):
        c.poser(i, 0, tuile(GLYPHE[r], r == rayon), sombre=True)
    c.poser(8, 0, tuile("boutique"), sombre=True)
    c.f.libelle(0, 1.5, "Clic : 64. Maj + clic : tout." if vend else "Clic : 1. Droit : 16. Maj : 64.")
    for i, k in enumerate(RAYONS[rayon]["articles"]):
        c.poser(2 + i % 5, 2 + i // 5, objet(k.lower(), 64), min(99, SAC.get(k, 1)) if vend else 1)
    c.f.bouton(0, 3, 4, "Retour", BASALTE)
    if vend:
        c.f.bouton(3, 6, 4, "Vendre le rayon", JADE)
    return c.image()


def coffres():
    clair, laiton, jade = PALETTE["calcaire-clair"], PALETTE["laiton"], PALETTE["jade-vif"]
    n, total = (sum(x) for x in zip(*(vendable(r) for r in VENTE)))
    fer, argile = article("minerais", "IRON_INGOT"), article("terrain", "CLAY")
    cas = [(coffre_menus(), 6, 1, [("Boutique", jade), ("Vendre, acheter, tout vendre.", clair)]),
           (coffre_accueil(), 3, 2, [("Tout vendre", jade), (f"{n} objets sur toi", clair), (f"Tu en tires {dollars(total)}", laiton)]),
           (coffre_rayon("minerais"), 5, 2, [("Fer", jade), (fer["texte"], clair), (f"{dollars(fer['prix'])} pièce, {SAC['IRON_INGOT']} sur toi", clair), (f"Tout : {dollars(SAC['IRON_INGOT'] * fer['prix'])}", laiton)]),
           (coffre_rayon("terrain"), 6, 2, [("Argile", jade), (argile["texte"], clair), *((f"× {l} : {dollars(l * argile['prix'])}", laiton) for l in (1, 16, 64)), (f"Tu as {dollars(ARGENT)}", clair)])]
    pas_x, pas_y = 1400, 960
    im = fond(2 * pas_x + 100, 2 * pas_y).convert("RGBA")
    for i, (m, c, lg, t) in enumerate(cas):
        x0, y0 = 40 + pas_x * (i % 2), 40 + pas_y * (i // 2)
        im.alpha_composite(m, (x0, y0))
        voile = Image.new("RGBA", (64, 64), (255, 255, 255, 110))       # la case survolee, comme en jeu
        im.alpha_composite(voile, (x0 + (8 + 18 * c) * 4, y0 + (18 + 18 * lg) * 4))
        im.alpha_composite(bulle(t), (x0 + 176 * 4 + 16, y0 + (18 + 18 * lg) * 4 - 20))
    im.convert("RGB").resize((im.width // 2, im.height // 2), Image.LANCZOS).save(APERCUS / "coffres.png")


if __name__ == "__main__":
    APERCUS.mkdir(parents=True, exist_ok=True)
    coffres()
    pages()
    print("apercus ecrits dans", APERCUS)
