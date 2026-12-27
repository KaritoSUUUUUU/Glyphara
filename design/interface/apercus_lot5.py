#!/usr/bin/env python3
"""Maquettes du Lot 5 : le bandeau de dialogue et le journal, a partir des vrais textes du chapitre 1.

    python3 design/interface/apercus_lot5.py <dossier>     ecrit les pages HTML et les portraits, a cote de style.css

Les captures de apercus/lot5/ sont prises dans un vrai client Minecraft, sur un serveur d'essai.
"""
import html
import sys
from pathlib import Path

import yaml
from PIL import Image

DESIGN = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(DESIGN / "pnj"))
import pnj  # noqa: E402

HISTOIRE = DESIGN.parent / "plugin/src/main/resources/histoire"
CHAPITRE = yaml.safe_load((HISTOIRE / "chapitre-01.yml").read_text())
PERSOS = yaml.safe_load((HISTOIRE / "personnages.yml").read_text())
e = lambda t: html.escape(t, quote=False).replace(" !", "&nbsp;!").replace(" ?", "&nbsp;?").replace(" :", "&nbsp;:")

TETE = """<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<title>{titre}</title>
<meta name="ui:overlay" content="{voile}">
<meta name="ui:open-sound" content="{son}">
<link rel="stylesheet" href="style.css">
<style>
{css}
</style>
</head>
<body>
"""

BANDEAU = """.bandeau { left: 52px; top: 404px; width: 920px; height: 138px; }
.portrait { position: absolute; left: 76px; top: 372px; width: 128px; height: 146px; border: 4px solid var(--encre); overflow: hidden;
  background: var(--basalte) url("basalte.png"); box-shadow: inset 4px 4px 0 #1F1C17, inset -2px -2px 0 var(--basalte-clair); }
.portrait img { position: absolute; left: 4px; bottom: 0; width: 112px; height: 120px; }
.plaque { position: absolute; left: 220px; top: 384px; display: flex; align-items: center; gap: 12px; height: 36px; padding: 0 16px; color: var(--craie);
  background: var(--basalte) url("basalte.png"); border: 4px solid var(--encre); box-shadow: inset 2px 2px 0 #6A6353, inset -2px -2px 0 #1F1C17; }
.plaque .role { color: #B8AF9B; }
.bulle { position: absolute; left: 224px; top: 432px; width: 724px; height: 96px; }
.bulle p { line-height: 24px; }
.pas { position: absolute; left: 0; bottom: 6px; display: flex; gap: 6px; }
.pas i { width: 10px; height: 10px; background: var(--calcaire-ombre); box-shadow: inset 2px 2px 0 var(--taille); }
.pas i.lu { background: var(--jade); box-shadow: inset -2px -2px 0 #0E5A41; }
.suite { position: absolute; right: 0; bottom: 0; display: flex; gap: 10px; }
.suite .bouton { height: 34px; padding: 0 14px; white-space: nowrap; }
.suite .touche { color: var(--encre); }
.plus-tard { right: 52px; top: 370px; }"""


def portrait(nom):
    """Buste vu de face, tire de la peau : tete, epaules, et le relief du deuxieme calque."""
    s = next(f for f in pnj.PERSONNAGES if f.__name__ == nom)()
    b = Image.new("RGBA", (14, 15))
    bras = 3 if s.fin else 4
    morceaux = [("bras_d", "face", 3 - bras, 8), ("corps", "face", 3, 8), ("bras_g", "face", 11, 8), ("manche_d", "face", 3 - bras, 8), ("veste", "face", 3, 8), ("manche_g", "face", 11, 8),
                ("tete", "face", 3, 0), ("chapeau", "face", 3, 0)]
    for pave, face, x, y in morceaux:
        u, v, l, h = s.faces(pave)[face]
        m = s.im.crop((u, v, u + l, v + h))
        coupe = max(0, -x)
        b.alpha_composite(m.crop((coupe, 0, l, min(h, 15 - y))), (max(0, x), y))
    return b.resize((112, 120), Image.NEAREST)


def tete(nom):
    """Le visage seul, pour le journal et le wiki."""
    s = next(f for f in pnj.PERSONNAGES if f.__name__ == nom)()
    b = s.im.crop((8, 8, 16, 16))
    b.alpha_composite(s.im.crop((40, 8, 48, 16)))
    return b.resize((32, 32), Image.NEAREST)


def bandeau(etape, qui, bulles, i, bouton="Continuer"):
    """Une page par bulle, reliees par des liens : l'enchainement ne clignote pas, alors qu'une page ouverte par le plugin clignote.
    MC GUI ignore le tout premier appui sur une touche : le plugin le lira lui-meme, comme il le fait deja pour Q."""
    p, n = PERSOS[qui], len(bulles)
    pas = "".join(f'<i class="{"lu" if k <= i else ""}"></i>' for k in range(n))
    mot = e(bouton) if i == n - 1 else "Continuer"
    suite = 'data-event="glyphara" data-faire="histoire:suite"' if i == n - 1 else f'href="dialogue-{etape}-{qui}-{i + 2}.html"'
    return TETE.format(titre=e(p["nom"]), voile="none", son="block.stone_button.click_on 0.4 1.4", css=BANDEAU) + f"""  <div class="stele bandeau"></div>
  <div class="portrait"><img src="p-{qui}.png" alt=""></div>
  <div class="plaque">{e(p["nom"])}<span class="role">{e(p["role"])}</span></div>
  <div class="bulle"><p>{e(bulles[i])}</p><div class="pas">{pas}</div>
    <div class="suite"><a class="bouton principal" {suite} data-key="space">{mot}<span class="touche">Espace</span></a></div></div>
  <a class="quitter plus-tard" data-event="glyphara" data-faire="fermer" data-key="q">Plus tard<span class="touche">Q</span></a>
</body>
</html>
"""


JOURNAL = """.stele { left: 52px; top: 34px; width: 920px; height: 508px; padding: 20px 26px; }
header { display: flex; align-items: center; gap: 16px; padding-bottom: 14px; border-bottom: 4px solid var(--taille); box-shadow: 0 2px 0 var(--calcaire-clair); }
.deux { display: flex; gap: 26px; margin-top: 14px; }
.gauche { width: 342px; }
.droite { width: 492px; }
.partie { display: flex; align-items: center; gap: 12px; height: 56px; margin-bottom: 8px; padding: 0 10px; background: var(--calcaire-clair); border: 2px solid var(--taille);
  box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
.partie .niche { width: 36px; height: 36px; }
.partie .niche img { width: 18px; height: 18px; }
.partie .doux { display: block; line-height: 18px; }
.partie.ici { border-color: var(--jade); background: #EDE7D8; }
.partie.apres { background: transparent; box-shadow: none; color: var(--encre-douce); }
.but { padding: 10px 18px 12px; background: var(--calcaire-clair); border: 2px solid var(--taille); box-shadow: inset -2px -2px 0 var(--calcaire-ombre); }
.but h2 { font-size: 16px; line-height: 24px; color: #0F6A4B; }
.but p { margin-top: 4px; }
.compte { display: flex; justify-content: space-between; margin-top: 10px; }
.jauge { height: 14px; margin-top: 4px; background: var(--basalte); border: 2px solid var(--encre); }
.jauge i { display: block; height: 10px; background: var(--jade); box-shadow: inset 0 2px 0 #45B68D; }
.gains { display: flex; align-items: center; gap: 10px; margin-top: 10px; }
.actions { display: flex; gap: 12px; margin-top: 12px; }
.actions .bouton { width: 238px; }
.croises { position: absolute; left: 26px; bottom: 20px; width: 860px; padding-top: 12px; border-top: 4px solid var(--taille); box-shadow: 0 -2px 0 var(--calcaire-ombre);
  display: flex; align-items: center; gap: 12px; }
.croises .niche { width: 48px; height: 48px; }
.croises .niche img { width: 32px; height: 32px; }
.croises .mot { margin-right: 6px; }"""


def journal():
    parties = [("Le réveil", "Terminé", "fait"), ("Le village", "Terminé", "fait"), ("L'île", "4 étapes sur 5", "ici"), ("À suivre", "La nuit tombe tôt, ce soir", "apres")]
    etape = CHAPITRE["etapes"][-1]
    tenu = {"Bûches": 9, "Pierre taillée": 64}
    s = [TETE.format(titre="Journal", voile="rgba(20, 22, 18, 0.45)", son="item.book.page_turn", css=JOURNAL), '  <div class="stele">']
    s.append(f'    <header><span class="niche"><img src="g-wiki-jade.png" alt=""></span><div><h1>{e(CHAPITRE["titre"])}</h1><p class="doux">Chapitre {CHAPITRE["numero"]}, Brumebourg</p></div></header>')
    s.append('    <div class="deux"><div class="gauche">')
    for nom, etat, k in parties:
        g = {"fait": "g-valide-jade", "ici": "g-prairie-jade", "apres": "g-wiki-craie"}[k]
        s.append(f'      <div class="partie {k}"><span class="niche"><img src="{g}.png" alt=""></span><div>{e(nom)}<span class="doux">{e(etat)}</span></div></div>')
    s.append('    </div><div class="droite"><div class="but">')
    s.append(f'      <h2>{e(etape["but"])}</h2><p>{e(etape["aide"])}</p>')
    for o in etape["livrer"]:
        a, b = min(tenu[o["nom"]], o["nombre"]), o["nombre"]
        s.append(f'      <div class="compte"><span>{e(o["nom"])}</span><span>{a} / {b}</span></div><div class="jauge"><i style="width: {round(100 * a / b)}%"></i></div>')
    s.append(f'      <p class="gains doux">Récompense : {etape["recompense"]["argent"]} pièces</p></div>')
    s.append('      <div class="actions"><a class="bouton principal" data-event="glyphara" data-faire="hub" data-key="1">Aller au village<span class="touche">1</span></a>'
             '<a class="bouton" data-event="glyphara" data-faire="ile" data-key="2">Mon île<span class="touche">2</span></a></div>')
    s.append('    </div></div>')
    s.append('    <div class="croises"><span class="mot">Rencontrés</span>' + "".join(f'<a class="niche" data-event="glyphara" data-faire="wiki:personnage-{q}"><img src="t-{q}.png" alt=""></a>' for q in ("lysa", "hilda", "tobin", "bram", "garreth", "aldric"))
             + '<span class="doux">Clique sur un visage : sa fiche.</span></div>\n  </div>')
    s.append('  <a class="quitter ferme" data-event="glyphara" data-faire="fermer" data-key="q">Fermer<span class="touche">Q</span></a>')
    s.append('  <p class="rappel"><span class="touche">Shift</span> pour quitter</p>')
    return "\n".join(s) + "\n</body>\n</html>\n"


if __name__ == "__main__":
    d = Path(sys.argv[1])
    for f in pnj.PERSONNAGES:
        portrait(f.__name__).save(d / f"p-{f.__name__}.png")
        tete(f.__name__).save(d / f"t-{f.__name__}.png")
    for et in CHAPITRE["etapes"]:
        for r in et.get("rencontres", [et] if "avec" in et else []):
            for i in range(len(r["dialogue"])):
                (d / f"dialogue-{et['id']}-{r['avec']}-{i + 1}.html").write_text(bandeau(et["id"], r["avec"], r["dialogue"], i, et.get("bouton", "Continuer")))
    (d / "journal.html").write_text(journal())
