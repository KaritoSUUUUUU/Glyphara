#!/usr/bin/env python3
"""Ecrit design/pages/*.html a partir des textes de config/textes/tutoriel.yml et regles.yml. Les pages ne se modifient pas a la main."""
import html
import sys
from pathlib import Path

import yaml

DESIGN = Path(__file__).resolve().parent.parent
TEXTES = DESIGN.parent / "config/textes"
PAGES = DESIGN / "pages"

TETE = """<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<title>{titre}</title>
<!-- Genere par design/outils/pages.py a partir de config/textes/{source} : ne pas modifier a la main. -->
<meta name="ui:overlay" content="rgba(20, 22, 18, 0.45)">
<meta name="ui:open-sound" content="block.stone.place 0.7 0.7">
<link rel="stylesheet" href="glyphara/style.css">
<style>{style}</style>
</head>
<body>
"""


def riche(t):
    """`commande` devient une plaque ; le reste est echappe."""
    m = html.escape(t).replace(" :", "\u00a0:").split("`")
    return "".join(x if i % 2 == 0 else f"<code>{x}</code>" for i, x in enumerate(m))


def tutoriel():
    d = yaml.safe_load((TEXTES / "tutoriel.yml").read_text())
    e = d["etapes"]
    n = len(e)
    style = """
  .stele { left: 52px; top: 34px; width: 920px; height: 508px; display: flex; }
  nav { width: 296px; flex: none; padding: 26px 0 0 28px; }
  nav h1 { margin-left: 4px; }
  nav p { margin: 2px 0 14px 4px; }
  .etape { position: relative; display: flex; align-items: center; gap: 12px; height: 46px; padding-left: 4px; cursor: pointer; }
  .etape .niche { width: 36px; height: 36px; }
  .etape .niche img { width: 18px; height: 18px; }
  .etape::before { content: ""; position: absolute; left: 20px; top: 41px; width: 4px; height: 10px; background: var(--taille); }
  .etape:last-child::before { display: none; }
  .etape:hover { color: var(--jade); }
  .etape .jade { display: none; }
  .volet { display: none; position: absolute; left: 332px; top: 26px; width: 556px; height: 446px; flex-direction: column; }
  .scene { position: relative; height: 270px; background: #B9CFC9; box-shadow: inset 4px 4px 0 var(--taille), inset -4px -4px 0 var(--calcaire-clair); }
  .scene img { position: absolute; left: 74px; top: 7px; width: 400px; height: 260px; image-rendering: auto; }
  .volet h2 { margin-top: 16px; }
  .volet p { margin-top: 6px; }
  .bas { margin-top: auto; display: flex; gap: 12px; justify-content: flex-end; }
  """ + "\n  ".join(f"#e{i}:checked ~ .stele .v{i} {{ display: flex; }} #e{i}:checked ~ .stele .n{i} .jade {{ display: block; }} "
                     f"#e{i}:checked ~ .stele .n{i} .eteint {{ display: none; }} #e{i}:checked ~ .stele .n{i} {{ color: #0F6A4B; }}" for i in range(1, n + 1)) + "\n"
    h = [TETE.format(titre=d["titre"], source="tutoriel.yml", style=style)]
    h += [f'  <input type="radio" name="etape" id="e{i}"{" checked" if i == 1 else ""}>\n' for i in range(1, n + 1)]
    h.append(f'  <div class="stele">\n    <nav>\n      <h1>{html.escape(d["titre"])}</h1>\n      <p class="doux">{html.escape(d["sous-titre"])}</p>\n')
    for i, x in enumerate(e, 1):
        h.append(f'      <label class="etape n{i}" for="e{i}" data-key="{i}"><span class="niche"><img class="eteint" src="glyphara/g-{x["glyphe"]}-craie.png" alt="">'
                 f'<img class="jade" src="glyphara/g-{x["glyphe"]}-jade.png" alt=""></span><span>{html.escape(x["court"])}</span></label>\n')
    h.append("    </nav>\n")
    for i, x in enumerate(e, 1):
        suite = (f'<label class="bouton" for="e{i + 1}">{html.escape(d["suivant"])}</label>' if i < n else
                 f'<a class="bouton principal" data-event="menu-fermer" data-close>{html.escape(d["fin"])}</a>')
        h.append(f'    <section class="volet v{i}">\n      <div class="scene"><img src="glyphara/scene-{x["scene"]}.png" alt=""></div>\n'
                 f'      <h2>{html.escape(x["titre"])}</h2>\n      <p>{riche(x["texte"])}</p>\n'
                 f'      <div class="bas">{"<a class=" + chr(34) + "bouton principal" + chr(34) + " data-event=" + chr(34) + "page-vue" + chr(34) + ">" + html.escape(d["page-vue"]) + "</a>" if i == 1 else ""}{suite}</div>\n    </section>\n')
    h.append('    <img class="mousse-h" src="glyphara/mousse-haut.png" alt=""><img class="mousse-b" src="glyphara/mousse-bas.png" alt="">\n  </div>\n</body>\n</html>\n')
    (PAGES / "tutoriel.html").write_text("".join(h))


def regles():
    d = yaml.safe_load((TEXTES / "regles.yml").read_text())
    style = """
  .stele { left: 152px; top: 22px; width: 720px; height: 532px; padding: 24px 36px 22px; }
  header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }
  .regle { display: flex; gap: 16px; align-items: center; height: 60px; }
  .regle .niche { font-size: 16px; color: var(--jade-vif); width: 36px; height: 36px; }
  .regle b { display: block; font-weight: 400; }
  .regle span { color: var(--encre-douce); }
  .liste { margin-top: 8px; }
  .accord { position: absolute; left: 36px; right: 36px; bottom: 24px; display: flex; align-items: center; justify-content: space-between; }
  .coche { display: flex; align-items: center; gap: 12px; cursor: pointer; height: 44px; }
  .coche i { width: 28px; height: 28px; display: grid; place-items: center; background: var(--basalte); box-shadow: inset 4px 4px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); }
  .coche i img { display: none; width: 18px; height: 18px; }
  .coche:hover { color: #0F6A4B; }
  .oui { display: none; }
  #lu:checked ~ .stele .coche i img, #lu:checked ~ .stele .oui { display: flex; }
  #lu:checked ~ .stele .non { display: none; }
"""
    h = [TETE.format(titre=d["titre"], source="regles.yml", style=style), '  <input type="checkbox" id="lu">\n  <div class="stele">\n',
         f'    <header><span class="niche"><img src="glyphara/g-regle-jade.png" alt=""></span><div><h1>{html.escape(d["titre"])}</h1></div></header>\n    <div class="liste">\n']
    for i, x in enumerate(d["regles"], 1):
        h.append(f'      <div class="regle"><i class="niche" style="font-style: normal">{i}</i><div><b>{html.escape(x["titre"])}</b><span>{html.escape(x["texte"])}</span></div></div>\n')
    h.append(f'    </div>\n    <div class="accord"><label class="coche" for="lu"><i><img src="glyphara/g-valide-jade.png" alt=""></i>{html.escape(d["coche"])}</label>'
             f'<span class="bouton eteint non">{html.escape(d["accepter"])}</span><a class="bouton principal oui" data-event="regles-acceptees" data-close>{html.escape(d["accepter"])}</a></div>\n'
             '    <img class="mousse-b" src="glyphara/mousse-bas.png" alt="">\n  </div>\n</body>\n</html>\n')
    (PAGES / "regles.html").write_text("".join(h))


if __name__ == "__main__":
    tutoriel()
    regles()
    print("pages ecrites :", ", ".join(sorted(p.name for p in PAGES.glob("*.html"))))
    sys.exit(0)
