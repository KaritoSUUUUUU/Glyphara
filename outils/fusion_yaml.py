#!/usr/bin/env python3
"""
Ajoute du contenu a un YAML du serveur sans le reecrire : tes valeurs et tes commentaires restent intacts.

    fusion_yaml.py --cible mobs.yml --source neuf.yml --section mobs --ids sanglier loup [--a-blanc]
    fusion_yaml.py --cible sao_materiaux.yml --source neuf.yml --racine --ids sao_mat_croc_loup [--a-blanc]
    fusion_yaml.py --cible mobs.yml --liste mobs.goblin_pillard.recompenses.drops --ligne '- { stuff: surin, chance: 0.1 }' [--a-blanc]
    fusion_yaml.py --cible defis.yml --source neuf.yml --section defis --remplacer boss_2=loup_alpha boss_3=sorciere [--a-blanc]
    fusion_yaml.py --cible recettes.yml --section recettes --quantites "gilded_sword GOLD_BLOCK 128 16" ... [--a-blanc]
    fusion_yaml.py --cible zones.yml --valeur reglages.plafond_global 60 75 [--a-blanc]
    fusion_yaml.py --cible items.yml --source neuf.yml --ancien defaut.yml --section items --mettre-a-jour gilded_hoe ... [--a-blanc]

Le bloc de chaque id est copie du fichier source, avec ses commentaires de tete, a la fin de la section de la cible.
Un id deja present n'est jamais touche. --liste ajoute une ligne en fin de liste YAML, sauf si un element de la liste
porte deja sa premiere paire cle: valeur (le meme drop, quelle que soit la chance reglee sur le serveur).
--remplacer met un bloc neuf a la place d'un bloc ancien, seulement si l'ancien contient "disponible: false" : un defi
que tu as personnalise n'est jamais touche. --quantites change la quantite d'un ingredient d'une recette, seulement si
elle vaut encore l'ancienne valeur : une quantite reglee a la main est signalee et gardee. --mettre-a-jour remplace le
bloc d'un id par celui de --source, seulement s'il est encore identique a celui de --ancien (l'ancien defaut livre) :
un bloc que tu as modifie est signale et garde (commentaires et lignes vides ne comptent pas). Codes retour : 0 fait (ou rien a faire), 2 structure non reconnue : rien n'est ecrit.
Sans dependance : ce script tourne en root, hors de l'environnement de l'utilisateur.
"""

import argparse
import re
import sys
import tempfile
from pathlib import Path


class Structure(Exception):
    pass


def indent(ligne):
    return len(ligne) - len(ligne.lstrip(" "))


def vide(ligne):
    return not ligne.strip()


def commentaire(ligne):
    return ligne.lstrip().startswith("#")


def bornes_section(lignes, section):
    """Indices [debut, fin[ du contenu de la section, et l'indentation de ses cles."""
    if section is None:
        return 0, len(lignes), 0
    motif = re.compile(rf"^{re.escape(section)}:\s*(#.*)?$")
    trouves = [i for i, l in enumerate(lignes) if motif.match(l)]
    if len(trouves) != 1:
        raise Structure(f"section '{section}:' trouvee {len(trouves)} fois (attendu : 1, en bloc)")
    debut = trouves[0] + 1
    fin = len(lignes)
    for i in range(debut, len(lignes)):
        if not vide(lignes[i]) and not commentaire(lignes[i]) and indent(lignes[i]) == 0:
            fin = i
            break
    # les commentaires de la section suivante ne font pas partie de celle-ci
    while fin > debut and fin < len(lignes) and (vide(lignes[fin - 1]) or (commentaire(lignes[fin - 1]) and indent(lignes[fin - 1]) == 0)):
        fin -= 1
    cles = [indent(l) for l in lignes[debut:fin] if not vide(l) and not commentaire(l)]
    if not cles:
        raise Structure(f"section '{section}:' vide")
    return debut, fin, min(cles)


def cles(lignes, debut, fin, retrait):
    trouvees = {}
    for i in range(debut, fin):
        l = lignes[i]
        if vide(l) or commentaire(l) or indent(l) != retrait:
            continue
        m = re.match(r'^\s*"?([^":#\s]+)"?\s*:', l)
        if not m:
            raise Structure(f"ligne {i + 1} illisible : {l.strip()}")
        trouvees[m.group(1)] = i
    return trouvees


def bloc(lignes, debut, fin, retrait, id_):
    positions = cles(lignes, debut, fin, retrait)
    if id_ not in positions:
        raise Structure(f"'{id_}' absent du fichier source")
    i = positions[id_]
    j = i + 1
    while j < fin and (vide(lignes[j]) or indent(lignes[j]) > retrait):
        j += 1
    while vide(lignes[j - 1]):
        j -= 1
    k = i
    while k > debut and commentaire(lignes[k - 1]) and indent(lignes[k - 1]) == retrait:
        k -= 1
    return lignes[k:j]


def remplacer(texte_cible, texte_source, section, paires):
    """paires : [(ancien, nouveau)]. @return (nouveau texte, faits, gardes)"""
    fin_ligne = "\r\n" if "\r\n" in texte_cible else "\n"
    cible = texte_cible.replace("\r\n", "\n").split("\n")
    source = texte_source.replace("\r\n", "\n").split("\n")
    sd, sf, sr = bornes_section(source, section)
    faits, gardes = [], []
    for ancien, nouveau in paires:
        d, f, r = bornes_section(cible, section)
        presents = cles(cible, d, f, r)
        if nouveau in presents:
            gardes.append(nouveau)
            continue
        if ancien not in presents:
            raise Structure(f"ni '{ancien}' ni '{nouveau}' dans la section {section}")
        bloc_ancien = bloc(cible, d, f, r, ancien)
        if not any(re.match(r"^\s*disponible:\s*false\b", l) for l in bloc_ancien):
            gardes.append(ancien)
            continue
        i = cible.index(bloc_ancien[0], d)
        morceau = bloc(source, sd, sf, sr, nouveau)
        ecart = r - sr
        if ecart != 0:
            morceau = [(" " * ecart + l if ecart > 0 else l[-ecart:]) if l.strip() else l for l in morceau]
        cible[i:i + len(bloc_ancien)] = morceau
        faits.append(f"{ancien} -> {nouveau}")
    return fin_ligne.join(cible), faits, gardes


def _sens(lignes):
    """Lignes significatives d'un bloc : sans commentaires, sans lignes vides, sans espaces de fin."""
    return [l.rstrip() for l in lignes if not vide(l) and not commentaire(l)]


def mettre_a_jour(texte_cible, texte_source, texte_ancien, section, ids):
    """@return (nouveau texte, faits, deja, gardes, absents)"""
    fin_ligne = "\r\n" if "\r\n" in texte_cible else "\n"
    cible = texte_cible.replace("\r\n", "\n").split("\n")
    source = texte_source.replace("\r\n", "\n").split("\n")
    ancien = texte_ancien.replace("\r\n", "\n").split("\n")
    sd, sf, sr = bornes_section(source, section)
    ad, af, ar = bornes_section(ancien, section)
    faits, deja, gardes, absents = [], [], [], []
    for id_ in ids:
        d, f, r = bornes_section(cible, section)
        if id_ not in cles(cible, d, f, r):
            absents.append(id_)
            continue
        actuel = bloc(cible, d, f, r, id_)
        neuf = bloc(source, sd, sf, sr, id_)
        vieux = bloc(ancien, ad, af, ar, id_)
        ecart = r - sr
        if ecart != 0:
            neuf = [(" " * ecart + l if ecart > 0 else l[-ecart:]) if l.strip() else l for l in neuf]
        def normal(lignes, retrait):
            return [l[retrait:] if l[:retrait].strip() == "" else l for l in _sens(lignes)]
        if normal(actuel, r) == normal(neuf, r):
            deja.append(id_)
            continue
        if normal(actuel, r) != normal(vieux, ar):
            gardes.append(id_)
            continue
        positions = cles(cible, d, f, r)
        i = positions[id_]
        j = i + 1
        while j < f and (vide(cible[j]) or indent(cible[j]) > r):
            j += 1
        while vide(cible[j - 1]):
            j -= 1
        # le bloc neuf sans ses commentaires de tete : ceux de la cible, au-dessus de l'id, restent en place
        k = 0
        while k < len(neuf) and commentaire(neuf[k]):
            k += 1
        cible[i:j] = neuf[k:]
        faits.append(id_)
    return fin_ligne.join(cible), faits, deja, gardes, absents


def changer_quantites(texte_cible, section, specs):
    """specs : [(recette, materiau, ancien, nouveau)]. @return (nouveau texte, faits, deja, gardes)"""
    fin_ligne = "\r\n" if "\r\n" in texte_cible else "\n"
    lignes = texte_cible.replace("\r\n", "\n").split("\n")
    d, f, r = bornes_section(lignes, section)
    faits, deja, gardes = [], [], []
    for recette, mat, ancien, nouveau in specs:
        positions = cles(lignes, d, f, r)
        if recette not in positions:
            gardes.append(f"{recette} absente")
            continue
        i = positions[recette]
        j = i + 1
        while j < f and (vide(lignes[j]) or indent(lignes[j]) > r):
            j += 1
        trouve = False
        for k in range(i + 1, j):
            l = lignes[k]
            if not re.search(rf"\bmateriau:\s*{re.escape(mat)}\b", l):
                continue
            ligne_q = k
            if not re.search(r"\bquantite:", l) and k + 1 < j and re.search(r"\bquantite:", lignes[k + 1]):
                ligne_q = k + 1                    # liste en bloc : quantite sur la ligne suivante
            m = re.search(r"\bquantite:\s*(\d+)", lignes[ligne_q])
            if not m:
                continue
            trouve = True
            valeur = int(m.group(1))
            if valeur == nouveau:
                deja.append(f"{recette} {mat}")
            elif valeur == ancien:
                lignes[ligne_q] = lignes[ligne_q][:m.start(1)] + str(nouveau) + lignes[ligne_q][m.end(1):]
                faits.append(f"{recette} {mat} {ancien}->{nouveau}")
            else:
                gardes.append(f"{recette} {mat} = {valeur} (reglee a la main)")
            break
        if not trouve:
            gardes.append(f"{recette} {mat} absent")
    return fin_ligne.join(lignes), faits, deja, gardes


def fusionner(texte_cible, texte_source, section, ids):
    """@return (nouveau texte, ids ajoutes, ids deja presents)"""
    fin_ligne = "\r\n" if "\r\n" in texte_cible else "\n"
    cible = texte_cible.replace("\r\n", "\n").split("\n")
    source = texte_source.replace("\r\n", "\n").split("\n")
    d, f, r = bornes_section(cible, section)
    sd, sf, sr = bornes_section(source, section)
    presents = cles(cible, d, f, r)
    ajoutes, garde = [], []
    insertion = []
    for id_ in ids:
        if id_ in presents:
            garde.append(id_)
            continue
        morceau = bloc(source, sd, sf, sr, id_)
        ecart = r - sr
        if ecart != 0:
            morceau = [(" " * ecart + l if ecart > 0 else l[-ecart:]) if l.strip() else l for l in morceau]
        insertion += [""] + morceau
        ajoutes.append(id_)
    if not ajoutes:
        return texte_cible, [], garde
    while f > d and vide(cible[f - 1]):
        f -= 1
    nouveau = cible[:f] + insertion + cible[f:]
    if section is None or f == len(cible):
        if nouveau[-1] != "":
            nouveau.append("")
    return fin_ligne.join(nouveau), ajoutes, garde


def trouver_chemin(lignes, chemin):
    """Indice de la ligne de la derniere cle de chemin (a.b.c), en descendant par indentation."""
    debut, fin, retrait = 0, len(lignes), None
    for morceau in chemin.split("."):
        motif = re.compile(rf'^(\s*)"?{re.escape(morceau)}"?\s*:\s*(#.*)?$')
        trouve = None
        for i in range(debut, fin):
            m = motif.match(lignes[i])
            if m and (retrait is None or len(m.group(1)) == retrait):
                trouve = i
                break
        if trouve is None:
            raise Structure(f"cle '{morceau}' de '{chemin}' introuvable en bloc")
        ind = indent(lignes[trouve])
        debut = trouve + 1
        fin = len(lignes)
        for j in range(debut, len(lignes)):
            if not vide(lignes[j]) and not commentaire(lignes[j]) and indent(lignes[j]) <= ind \
                    and not (lignes[j].lstrip().startswith("- ") and indent(lignes[j]) == ind):
                fin = j
                break
        suivants = [indent(l) for l in lignes[debut:fin] if not vide(l) and not commentaire(l)]
        retrait = min(suivants) if suivants else None
    return trouve, fin


def changer_valeur(texte_cible, chemin, ancien, nouveau):
    """Valeur scalaire chemin (a.b.cle) : remplacee seulement si elle vaut encore ancien. @return (texte, etat)"""
    fin_ligne = "\r\n" if "\r\n" in texte_cible else "\n"
    lignes = texte_cible.replace("\r\n", "\n").split("\n")
    parent, cle = chemin.rsplit(".", 1) if "." in chemin else (None, chemin)
    debut, fin = (0, len(lignes)) if parent is None else trouver_chemin(lignes, parent)
    if parent is not None:
        debut += 1
    motif = re.compile(rf'^(\s*"?{re.escape(cle)}"?\s*:\s*)([^#\s][^#]*?)(\s*(#.*)?)$')
    for i in range(debut, fin):
        m = motif.match(lignes[i])
        if not m:
            continue
        valeur = m.group(2).strip().strip('"')
        if valeur == str(nouveau).strip('"'):
            return fin_ligne.join(lignes), "deja a jour"
        if valeur != str(ancien):
            return fin_ligne.join(lignes), f"conservee ({valeur}, reglee a la main)"
        lignes[i] = m.group(1) + str(nouveau) + m.group(3)
        return fin_ligne.join(lignes), "changee"
    raise Structure(f"cle '{chemin}' introuvable")


def premiere_paire(ligne):
    m = re.match(r'^-\s*\{?\s*([A-Za-z_]+)\s*:\s*("[^"]*"|[^,}\s]+)', ligne.strip())
    if not m:
        raise Structure(f"element de liste illisible : {ligne.strip()}")
    return m.group(1), m.group(2).strip('"')


def ajouter_liste(texte, chemin, ligne):
    """@return (nouveau texte, True si la ligne a ete ajoutee)"""
    fin_ligne = "\r\n" if "\r\n" in texte else "\n"
    lignes = texte.replace("\r\n", "\n").split("\n")
    i, fin = trouver_chemin(lignes, chemin)
    elements = [k for k in range(i + 1, fin) if lignes[k].lstrip().startswith("- ")]
    if not elements:
        raise Structure(f"'{chemin}' n'est pas une liste en bloc non vide")
    retrait = indent(lignes[elements[0]])
    voulu = premiere_paire(ligne)
    for k in elements:
        if indent(lignes[k]) == retrait and premiere_paire(lignes[k]) == voulu:
            return texte, False
    k = elements[-1] + 1
    while k < fin and not vide(lignes[k]) and not commentaire(lignes[k]):
        k += 1                      # suite d'un element sur plusieurs lignes
    lignes.insert(k, " " * retrait + ligne.strip())
    return fin_ligne.join(lignes), True


def ecrire(cible, texte):
    with tempfile.NamedTemporaryFile("w", encoding="utf-8", dir=cible.parent, delete=False, newline="") as t:
        t.write(texte)
    temporaire = Path(t.name)
    temporaire.chmod(cible.stat().st_mode)
    temporaire.replace(cible)


def main():
    a = argparse.ArgumentParser()
    a.add_argument("--cible", required=True, type=Path)
    a.add_argument("--source", type=Path)
    a.add_argument("--section")
    a.add_argument("--racine", action="store_true", help="les ids sont des cles de premier niveau")
    a.add_argument("--ids", nargs="+")
    a.add_argument("--liste", help="chemin d'une liste : mobs.goblin_pillard.recompenses.drops")
    a.add_argument("--ligne", help="element a ajouter a --liste")
    a.add_argument("--remplacer", nargs="+", help="ancien=nouveau : bloc verrouille remplace par celui de --source")
    a.add_argument("--valeur", nargs=3, metavar=("CHEMIN", "ANCIEN", "NOUVEAU"))
    a.add_argument("--quantites", nargs="+", help='"recette MATERIAU ancien nouveau" : avec --section')
    a.add_argument("--ancien", type=Path, help="ancien defaut, pour --mettre-a-jour")
    a.add_argument("--mettre-a-jour", nargs="+", metavar="ID")
    a.add_argument("--a-blanc", action="store_true")
    o = a.parse_args()
    if o.mettre_a_jour:
        if not (o.source and o.ancien and o.section):
            a.error("--mettre-a-jour demande --source, --ancien et --section")
        try:
            texte, faits, deja, gardes, absents = mettre_a_jour(
                o.cible.read_text(encoding="utf-8"), o.source.read_text(encoding="utf-8"),
                o.ancien.read_text(encoding="utf-8"), o.section, o.mettre_a_jour)
        except (Structure, OSError, UnicodeDecodeError) as e:
            print(f"ARRET {o.cible.name} : {e}")
            return 2
        print(f"{o.cible.name} : {len(faits)} {'a mettre a jour' if o.a_blanc else 'mis a jour'} {faits or ''}, "
              f"{len(deja)} deja a jour"
              + (f", MODIFIES A LA MAIN donc conserves : {', '.join(gardes)}" if gardes else "")
              + (f", absents : {', '.join(absents)}" if absents else ""))
        if faits and not o.a_blanc:
            ecrire(o.cible, texte)
        return 0
    if o.liste:
        if not o.ligne:
            a.error("--liste demande --ligne")
        try:
            texte, ajoute = ajouter_liste(o.cible.read_text(encoding="utf-8"), o.liste, o.ligne)
        except (Structure, OSError, UnicodeDecodeError) as e:
            print(f"ARRET {o.cible.name} : {e}")
            return 2
        etat = ("a ajouter" if o.a_blanc else "ajoute") if ajoute else "deja present, conserve"
        print(f"{o.cible.name} > {o.liste} : {etat} : {o.ligne.strip()}")
        if ajoute and not o.a_blanc:
            ecrire(o.cible, texte)
        return 0
    if o.valeur:
        chemin, ancien, nouveau = o.valeur
        try:
            texte, etat = changer_valeur(o.cible.read_text(encoding="utf-8"), chemin, ancien, nouveau)
        except (Structure, OSError, UnicodeDecodeError) as e:
            print(f"ARRET {o.cible.name} : {e}")
            return 2
        print(f"{o.cible.name} > {chemin} : {ancien} -> {nouveau} : {('a changer' if o.a_blanc else etat) if etat == 'changee' else etat}")
        if etat == "changee" and not o.a_blanc:
            ecrire(o.cible, texte)
        return 0
    if o.quantites:
        try:
            specs = [(x.split()[0], x.split()[1], int(x.split()[2]), int(x.split()[3])) for x in o.quantites]
        except (IndexError, ValueError):
            a.error('--quantites attend "recette MATERIAU ancien nouveau"')
        try:
            texte, faits, deja, gardes = changer_quantites(o.cible.read_text(encoding="utf-8"), o.section, specs)
        except (Structure, OSError, UnicodeDecodeError) as e:
            print(f"ARRET {o.cible.name} : {e}")
            return 2
        print(f"{o.cible.name} : {len(faits)} quantite(s) {'a changer' if o.a_blanc else 'changee(s)'}, {len(deja)} deja a jour"
              + (f", conservees : {', '.join(gardes)}" if gardes else ""))
        if faits and not o.a_blanc:
            ecrire(o.cible, texte)
        return 0
    if o.remplacer:
        try:
            texte, faits, gardes = remplacer(o.cible.read_text(encoding="utf-8"), o.source.read_text(encoding="utf-8"), o.section,
                                             [tuple(p.split("=", 1)) for p in o.remplacer])
        except (Structure, OSError, UnicodeDecodeError, ValueError) as e:
            print(f"ARRET {o.cible.name} : {e}")
            return 2
        print(f"{o.cible.name} : {'a remplacer' if o.a_blanc else 'remplaces'} {faits or 'rien'}" + (f", conserves {gardes}" if gardes else ""))
        if faits and not o.a_blanc:
            ecrire(o.cible, texte)
        return 0
    if bool(o.section) == o.racine or not o.source or not o.ids:
        a.error("--source, --ids et un seul de --section ou --racine")
    try:
        texte, ajoutes, garde = fusionner(o.cible.read_text(encoding="utf-8"), o.source.read_text(encoding="utf-8"), o.section, o.ids)
    except (Structure, OSError, UnicodeDecodeError) as e:
        print(f"ARRET {o.cible.name} : {e}")
        return 2
    verbe = "a ajouter" if o.a_blanc else "ajoutes"
    print(f"{o.cible.name} : {verbe} {ajoutes or 'rien'}" + (f", deja presents et conserves {garde}" if garde else ""))
    if ajoutes and not o.a_blanc:
        ecrire(o.cible, texte)
    return 0


if __name__ == "__main__":
    sys.exit(main())
