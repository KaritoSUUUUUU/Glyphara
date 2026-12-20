#!/usr/bin/env python3
"""Essai complet contre un vrai Paper jetable, avec les delais et limites du vrai panel (cache de 20 s, 120 appels par minute).

    python3 maj/essais/vrai_paper.py <copie jetable du serveur> <dossier de travail vide>

La copie contient paper.jar et le plugin du Lot 2. Jamais le vrai serveur.
"""
import datetime
import io
import json
import re
import subprocess
import sys
import time
import zipfile
from pathlib import Path

ICI = Path(__file__).resolve().parent
sys.path[:0] = [str(ICI), str(ICI.parent)]
import glyphara_maj as maj  # noqa: E402
from faux_pelican import CLE, Panel, Paper  # noqa: E402

volume, travail = Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve()
assert "pelican" not in str(volume) and (volume / "paper.jar").exists()
assert "server-ip=127.0.0.1" in (volume / "server.properties").read_text()


def git(*a, d=travail):
    return subprocess.run(["git", "-c", "user.name=e", "-c", "user.email=e@e", *a], cwd=d, check=True, capture_output=True, text=True).stdout


def retoucher(octets, fichier, change):
    """Un jar identique, sauf un fichier."""
    b = io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(octets)) as a, zipfile.ZipFile(b, "w", zipfile.ZIP_DEFLATED) as z:
        for i in a.infolist():
            z.writestr(i, change(a.read(i)) if i.filename == fichier else a.read(i))
    return b.getvalue()


git("init", "-q", "--bare", "-b", "livraison", "depot")
subprocess.run([sys.executable, ICI.parent.parent / "outils/paquet.py", travail / "paquet"], check=True)
origine = {str(f.relative_to(travail / "paquet/fichiers")): f.read_bytes() for f in (travail / "paquet/fichiers").rglob("*") if f.is_file()}
git("clone", "-q", "depot", "clone")
(travail / "donnees").mkdir()


def livrer(fichiers, source):
    c = travail / "clone"
    git("rm", "-rqf", "--ignore-unmatch", ".", d=c)
    for n, o in fichiers.items():
        (c / "fichiers" / n).parent.mkdir(parents=True, exist_ok=True)
        (c / "fichiers" / n).write_bytes(o)
    (c / "manifeste.json").write_text(json.dumps({"version": "essai", "source": source, "fichiers": {n: maj.somme(o) for n, o in fichiers.items()}}))
    git("add", "-Af", d=c)
    git("commit", "-qm", source, d=c)
    git("push", "-q", "origin", "HEAD:livraison", d=c)


serveur = Paper(volume, ["java", "-Xms512M", "-Xmx1500M", "-jar", "paper.jar", "--nogui"])
panel = Panel(volume, serveur)
config = {"panel": panel.url, "serveur": panel.uuid, "depot": str(travail / "depot"), "branche": "livraison", "fuseau": "Europe/Paris", "heure": "05:00",
          "fenetre-minutes": 60, "annonce-secondes": 3, "arret-max": 180, "demarrage-max": 300, "dossier": str(travail)}
heure = [datetime.datetime(2026, 12, 19, 15, 0)]


def outil():
    return maj.MiseAJour(config, travail / "donnees", maj.Pelican(config, CLE), maj.Depot(config, travail / "donnees"),
                         maintenant=lambda: heure[0].replace(microsecond=0) + datetime.timedelta(seconds=int(time.monotonic()) % 3000))


def etape(titre, action, code, texte=""):
    t = time.monotonic()
    print(f"\n######## {titre}", flush=True)
    r = action()
    log = (volume / "logs/latest.log").read_text(errors="replace")
    ok = r == code and "[Glyphara] Pret" in log and serveur.etat == "running" and texte in log
    print(f"######## {'OK' if ok else 'ECHEC'} en {time.monotonic() - t:.0f} s, {len(panel.appels)} appels sur la derniere minute", flush=True)
    if not ok:
        raise SystemExit(1)


JAR = next(c for c in origine if c.endswith(".jar"))
MENUS, CONFIG = "plugins/Glyphara/textes/menus.yml", "plugins/Glyphara/config.yml"
NEUF = "plugins/Glyphara-1.1.1.jar"
try:
    serveur.start()
    fin = time.monotonic() + 300
    while serveur.etat != "running" or "[Glyphara] Pret" not in (volume / "logs/latest.log").read_text(errors="replace"):
        assert time.monotonic() < fin and serveur.etat != "offline", "Paper ne demarre pas"
        time.sleep(1)
    livrer(origine, "lot2000")
    etape("verifier, sur le serveur tel que le Lot 2 l'a laisse", lambda: outil().verifier(), 0)
    etape("premier passage", lambda: outil().passer(), 0)
    assert serveur.demarrages == 1
    etape("ecart a la main eventuel", lambda: outil().montrer_etat(), 0)
    textes = origine | {MENUS: origine[MENUS] + b"\n# essai\n", CONFIG: re.sub(rb"recompense: 500", b"recompense: 600", origine[CONFIG])}
    livrer(textes, "textes0")
    etape("textes et reglages, en plein jour", lambda: outil().passer(), 0, "Reglages recharges.")
    assert serveur.demarrages == 1 and b"600" in (volume / CONFIG).read_bytes()
    livrer(textes | {CONFIG: re.sub(rb"recompense: 600", b"recompense: beaucoup", textes[CONFIG])}, "faux000")
    etape("reglage faux", lambda: outil().passer(), 1, "Rien n'a change")
    assert serveur.demarrages == 1 and b"600" in (volume / CONFIG).read_bytes()
    code = {c: o for c, o in textes.items() if c != JAR} | {NEUF: retoucher(origine[JAR], "plugin.yml", lambda o: o.replace(b"1.1.0", b"1.1.1"))}
    livrer(code, "plugin0")
    etape("nouveau plugin, en plein jour : attend", lambda: outil().passer(), 0)
    assert serveur.demarrages == 1
    heure[0] = datetime.datetime(2026, 12, 20, 5, 5)
    etape("nouveau plugin, la nuit", lambda: outil().passer(), 0, "Enabling Glyphara v1.1.1")
    assert serveur.demarrages == 2 and not (volume / JAR).exists()
    livrer(code | {NEUF: retoucher(code[NEUF], "plugin.yml", lambda o: o.replace(b"fr.glyphara.Glyphara", b"fr.glyphara.Absent"))}, "casse00")
    etape("plugin qui ne demarre pas", lambda: outil().passer(), 1, "Enabling Glyphara v1.1.1")
    etape("retour a la version d'avant", lambda: outil().retour(), 0, "Enabling Glyphara v1.1.0")
    assert (volume / JAR).read_bytes() and not (volume / NEUF).exists()
    print(f"\nTOUT EST BON. Demarrages : {serveur.demarrages}, sauvegardes : {[b['serveur'] for b in panel.sauvegardes.values()]}")
finally:
    if serveur.etat != "offline":
        serveur.stop()
        serveur.proc.wait(120)
    panel.fermer()
