#!/usr/bin/env python3
"""Met a jour le serveur Minecraft a partir de la branche « livraison » du depot GitHub, par l'API de Pelican. Sans root.

    glyphara-maj verifier        lecture seule : acces a GitHub et a Pelican, et ce que la prochaine mise a jour changerait
    glyphara-maj passer          lance chaque minute par systemd : textes et reglages de Glyphara en direct, le reste la nuit
    glyphara-maj maintenant      comme passer, sans attendre la nuit ; reessaie aussi une version refusee
    glyphara-maj etat            version en place, version en attente, fichiers gardes
    glyphara-maj ecraser <f>     un fichier modifie a la main dans Pelican : la prochaine mise a jour le remplacera
    glyphara-maj retour          annule la derniere mise a jour

Garde-fous :
- rien de ce que contient le depot n'est execute ici : on ne copie que des fichiers, dans quelques dossiers de plugins/ ;
- un seul jar possible, celui de Glyphara ; jamais un monde, une base, server.properties ni un autre plugin ;
- les fichiers sont deposes et relus dans glyphara-maj/<date>/pose/ pendant que le serveur tourne, puis echanges d'un coup ;
- un fichier modifie a la main est garde et signale ; rien n'est supprime, l'ancien va dans glyphara-maj/<date>/avant/ ;
- un redemarrage est precede d'une sauvegarde Pelican ; si Glyphara n'affiche pas « Pret » ensuite, l'ancienne version revient ;
- limite de sauvegardes atteinte : la plus ancienne de celles faites ici laisse sa place, jamais une autre. Pas de place : pas d'arret ;
- une version refusee n'est pas reessayee toute seule ; une coupure en plein milieu est annulee au passage suivant.
"""
import datetime
import fcntl
import hashlib
import io
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile
import zoneinfo
from pathlib import Path

import yaml

JAR = re.compile(r"plugins/Glyphara-[0-9A-Za-z.-]+\.jar")
JAR_PRESENT = re.compile(r"Glyphara([-_ ].*)?\.jar", re.I)
PERMIS = re.compile(r"plugins/(Glyphara|Nexo|SuperiorSkyblock2|MCGUI|LuckPerms)/(?:[A-Za-z0-9_.-]+/)*[A-Za-z0-9_.-]+"
                    r"\.(yml|json|json\.gz|png|mcmeta|ogg|ttf|html|css|schematic)")
A_CHAUD = re.compile(r"plugins/Glyphara/.*\.yml")
GLYPHES = re.compile(r"plugins/Nexo/glyphs/.*\.yml")
LECTURE_MAX = 4 * 1024 * 1024 - 1           # au-dela, le panel refuse files/contents : on passe par files/download


class Echec(Exception):
    """La mise a jour est refusee ou annulee."""


class ErreurPelican(Exception):
    def __init__(self, code, quoi):
        super().__init__(f"Pelican a repondu {code} : {quoi}")
        self.code = code


def somme(octets):
    return hashlib.sha256(octets).hexdigest()


def sens(chemin, octets, livre=b""):
    """Un YAML reecrit par son plugin (commentaires, ordre) garde le meme sens. None pour tout autre fichier.

    Nexo enregistre un « char » dans chaque glyphe qui n'en a pas : il ne compte pas, sauf si notre version (livre) en fixe un."""
    if not chemin.endswith(".yml"):
        return None
    try:
        v = yaml.safe_load(octets)
        if GLYPHES.fullmatch(chemin) and isinstance(v, dict):
            fixes = yaml.safe_load(livre)
            fixes = {n for n, g in fixes.items() if isinstance(g, dict) and "char" in g} if isinstance(fixes, dict) else ()
            v = {n: {k: x for k, x in g.items() if k != "char"} if isinstance(g, dict) and n not in fixes else g for n, g in v.items()}
        return somme(json.dumps(v, sort_keys=True, default=str).encode())
    except yaml.YAMLError:
        return None


def cle_du_jar(octets):
    """Le code d'un jar, sans ses reglages d'origine : ceux-la sont livres a part, et ne demandent pas de redemarrage."""
    h = hashlib.sha256()
    with zipfile.ZipFile(io.BytesIO(octets)) as z:
        for i in sorted(z.infolist(), key=lambda i: i.filename):
            n = i.filename
            if not (i.is_dir() or n.startswith("META-INF/") or (n.endswith(".yml") and n != "plugin.yml")):
                h.update(f"{n}\0{somme(z.read(i))}\0".encode())
    return h.hexdigest()


def controler_chemins(chemins):
    for c in chemins:
        if ".." in c.split("/") or not (JAR.fullmatch(c) or PERMIS.fullmatch(c)):
            raise Echec(f"fichier interdit dans le paquet : {c}")
    if sum(1 for c in chemins if JAR.fullmatch(c)) != 1:
        raise Echec("le paquet doit contenir exactement un jar de Glyphara")


# ------------------------------------------------------------------------------------------------- GitHub
class Depot:
    def __init__(self, config, dossier):
        self.url, self.branche, self.git_dir = config["depot"], config["branche"], dossier / "depot.git"
        ici = Path(config["dossier"])
        self.env = {"PATH": "/usr/bin:/bin", "HOME": str(dossier), "GIT_CONFIG_NOSYSTEM": "1", "GIT_TERMINAL_PROMPT": "0",
                    "GIT_SSH_COMMAND": f"ssh -i '{ici}/cle-github' -o IdentitiesOnly=yes -o BatchMode=yes -o StrictHostKeyChecking=yes"
                                       f" -o UserKnownHostsFile='{ici}/known_hosts' -o ConnectTimeout=15"}

    def git(self, *args):
        r = subprocess.run(["git", *args], env=self.env, capture_output=True, timeout=300)
        if r.returncode:
            raise ConnectionError(f"git {args[0]} : {r.stderr.decode(errors='replace').strip()[-300:]}")
        return r.stdout

    def derniere(self):
        r = self.git("ls-remote", self.url, f"refs/heads/{self.branche}").split()
        return r[0].decode() if r else None

    def paquet(self, version):
        if not self.git_dir.exists():
            self.git("init", "-q", "--bare", str(self.git_dir))
        g = f"--git-dir={self.git_dir}"
        self.git(g, "fetch", "-q", "--depth=1", "--no-tags", self.url, version)
        fichiers = {}
        for ligne in self.git(g, "ls-tree", "-r", "-l", "-z", version).split(b"\0")[:-1]:
            infos, nom = ligne.split(b"\t", 1)
            mode, genre, objet, taille = infos.split()
            if genre != b"blob" or mode not in (b"100644", b"100755"):
                raise Echec(f"lien ou sous-module dans le paquet : {nom.decode(errors='replace')}")
            fichiers[nom.decode()] = (objet.decode(), int(taille))
        if len(fichiers) > 3000 or sum(t for _, t in fichiers.values()) > 200 * 1024 * 1024:
            raise Echec("paquet trop gros")
        lire = lambda nom: self.git(g, "cat-file", "blob", fichiers[nom][0])
        if "manifeste.json" not in fichiers:
            raise Echec("manifeste.json absent de la branche")
        m = json.loads(lire("manifeste.json"))
        controler_chemins(m["fichiers"])
        if {f"fichiers/{c}" for c in m["fichiers"]} != set(fichiers) - {"manifeste.json"}:
            raise Echec("le manifeste ne correspond pas aux fichiers du paquet")
        contenus = {c: lire(f"fichiers/{c}") for c in m["fichiers"]}
        for c, o in contenus.items():
            if somme(o) != m["fichiers"][c]:
                raise Echec(f"somme differente du manifeste : {c}")
        return Paquet(version, m, contenus)


class Paquet:
    def __init__(self, livraison, manifeste, contenus):
        self.livraison, self.contenus, self.sommes = livraison, contenus, manifeste["fichiers"]
        self.jar = next(c for c in contenus if JAR.fullmatch(c))
        self.nom = f"Glyphara {str(manifeste['version'])[:40]} ({str(manifeste['source'])[:7]})"


# ------------------------------------------------------------------------------------------------- Pelican
class SansRedirection(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a):         # la cle ne doit jamais suivre une redirection vers un autre site
        return None


class Pelican:
    """API client du panel (routes/api-client.php, 1.0.0-beta31), limitee a un serveur."""

    def __init__(self, config, cle, dormir=time.sleep):
        self.panel = config["panel"].rstrip("/")
        if not (self.panel.startswith("https://") or re.match(r"http://(127\.0\.0\.1|localhost)(:|$)", self.panel)):
            raise Echec("l'adresse du panel doit commencer par https://")
        self.base = f"{self.panel}/api/client/servers/{config['serveur']}"
        self.cle, self.dormir = cle, dormir
        self.web = urllib.request.build_opener(SansRedirection)

    def appel(self, methode, chemin, params=None, corps=None, genre="application/json"):
        url = self.base + chemin + ("?" + urllib.parse.urlencode(params) if params else "")
        if corps is not None and genre == "application/json":
            corps = json.dumps(corps).encode()
        for essai in range(8):
            r = urllib.request.Request(url, data=corps, method=methode, headers={
                "Authorization": f"Bearer {self.cle}", "Accept": "application/json", "User-Agent": "glyphara-maj"})
            if corps is not None:
                r.add_header("Content-Type", genre)
            try:
                with self.web.open(r, timeout=120) as rep:
                    return rep.read()
            except urllib.error.HTTPError as e:
                if e.code == 429:           # 120 appels par minute et par compte
                    self.dormir(min(int(e.headers.get("Retry-After") or 5), 60) + 1)
                    continue
                detail = e.read()[:400].decode(errors="replace")
                try:
                    detail = json.loads(detail)["errors"][0]["detail"]
                except (ValueError, KeyError, IndexError, TypeError):
                    pass
                raise ErreurPelican(e.code, f"{methode} {chemin} {params or ''} {detail}") from None
            except (urllib.error.URLError, TimeoutError, ConnectionError) as e:
                if methode != "GET" or essai >= 3:
                    raise ErreurPelican(0, f"{methode} {chemin} : {e}") from None
                self.dormir(3)
        raise ErreurPelican(429, f"{methode} {chemin} : trop d'appels")

    def json(self, *args, **options):
        r = self.appel(*args, **options)
        try:
            return json.loads(r)
        except ValueError:
            raise ErreurPelican(0, f"{args[0]} {args[1]} : reponse illisible") from None

    def lister(self, dossier):
        return {f["attributes"]["name"]: f["attributes"]
                for f in self.json("GET", "/files/list", {"directory": "/" + dossier})["data"]}

    def presents(self, chemins):
        """{chemin: taille} de ceux qui existent. Descend de dossier en dossier : un dossier absent n'est jamais demande."""
        vus = {"": self.lister("")}

        def dossier(d):
            if d not in vus:
                haut, _, nom = d.rpartition("/")
                f = (dossier(haut) or {}).get(nom)
                if f and f["is_symlink"]:
                    raise Echec(f"{d} est un lien symbolique")
                vus[d] = self.lister(d) if f and not f["is_file"] else None
            return vus[d]

        trouves = {}
        for c in chemins:
            haut, _, nom = c.rpartition("/")
            f = (dossier(haut) or {}).get(nom)
            if f:
                if f["is_symlink"] or not f["is_file"]:
                    raise Echec(f"{c} n'est pas un fichier ordinaire")
                trouves[c] = f["size"]
        return trouves

    def lire(self, chemin, taille=0):
        if taille <= LECTURE_MAX:
            return self.appel("GET", "/files/contents", {"file": "/" + chemin})
        url = self.json("GET", "/files/download", {"file": "/" + chemin})["attributes"]["url"]
        try:
            with self.web.open(urllib.request.Request(url, headers={"User-Agent": "glyphara-maj"}), timeout=120) as r:
                return r.read()
        except OSError as e:                # URLError et HTTPError compris
            raise ErreurPelican(0, f"telechargement de {chemin} : {e}") from None

    def ecrire(self, chemin, octets):
        self.appel("POST", "/files/write", {"file": "/" + chemin}, octets, "application/octet-stream")

    def creer_dossiers(self, dossiers):
        a_faire = {"/".join(d.split("/")[:i]) for d in dossiers for i in range(1, d.count("/") + 2)}
        connus = {}
        for d in sorted(a_faire):
            haut, _, nom = d.rpartition("/")
            if haut not in connus:
                connus[haut] = self.lister(haut)
            if nom not in connus[haut]:
                self.appel("POST", "/files/create-folder", corps={"root": "/" + haut, "name": nom})

    def deplacer(self, paires):
        if paires:
            self.appel("PUT", "/files/rename", corps={"root": "/", "files": [{"from": a, "to": b} for a, b in paires]})

    def etat(self):                         # le panel garde cette reponse 20 secondes
        return self.json("GET", "/resources")["attributes"]["current_state"]

    def signal(self, s):
        self.appel("POST", "/power", corps={"signal": s})

    def commande(self, c):
        self.appel("POST", "/command", corps={"command": c})

    def console(self):
        try:
            t = self.presents(["logs/latest.log"]).get("logs/latest.log")
            return "" if t is None else self.lire("logs/latest.log", t).decode(errors="replace")
        except ErreurPelican:               # le fichier change de nom au demarrage
            return ""

    def sauvegardes(self):
        """(limite, droits de notre cle, nombre qui compte dans la limite, {numero: sauvegarde})."""
        s = self.json("GET", "")
        toutes, page, pages = {}, 1, 1
        while page <= pages:
            r = self.json("GET", "/backups", {"per_page": 50, "page": page})
            toutes |= {b["attributes"]["uuid"]: b["attributes"] for b in r["data"]}
            page, pages = page + 1, r["meta"]["pagination"]["total_pages"]
        return s["attributes"]["feature_limits"]["backups"] or 0, s["meta"]["user_permissions"], r["meta"]["backup_count"], toutes

    def creer_sauvegarde(self, nom):
        return self.json("POST", "/backups", corps={"name": nom})["attributes"]["uuid"]

    def sauvegarde(self, numero):
        return self.json("GET", f"/backups/{numero}")["attributes"]

    def supprimer_sauvegarde(self, numero):
        self.appel("DELETE", f"/backups/{numero}")


# ------------------------------------------------------------------------------------------------- mise a jour
class MiseAJour:
    def __init__(self, config, dossier, pelican, depot, dormir=time.sleep, maintenant=None):
        self.c, self.dossier, self.p, self.depot, self.dormir = config, dossier, pelican, depot, dormir
        self.heure = maintenant or (lambda: datetime.datetime.now(zoneinfo.ZoneInfo(config["fuseau"])))
        self.f_etat = dossier / "etat.json"
        self.etat = {"livraison": None, "nom": None, "fichiers": {}, "sens": {}, "gardes": [], "ecraser": [], "refusee": None,
                     "attend": None, "en_cours": None, "dernier": None, "sauvegardes": []}
        if self.f_etat.exists():
            self.etat |= json.loads(self.f_etat.read_text())
        self.journal = None

    # ---- outils
    def garder_etat(self):
        t = self.f_etat.with_suffix(".tmp")
        t.write_text(json.dumps(self.etat, indent=1, ensure_ascii=False))
        os.replace(t, self.f_etat)

    def dire(self, texte):
        print(texte, flush=True)
        if self.journal:
            with open(self.journal, "a") as f:
                f.write(texte + "\n")

    def ouvrir_journal(self, titre):
        d = self.dossier / "journaux"
        d.mkdir(exist_ok=True)
        self.journal = d / f"{self.heure():%Y%m%d-%H%M%S}.log"
        self.dire(f"{titre}, le {self.heure():%Y-%m-%d a %H:%M:%S}")

    def attendre(self, condition, secondes):
        fin = time.monotonic() + secondes
        while True:
            r = condition()
            if r or time.monotonic() > fin:
                return r
            self.dormir(self.c.get("pas", 3))

    def la_nuit(self):
        h, m = map(int, self.c["heure"].split(":"))
        n = self.heure()
        return 0 <= (n.hour * 60 + n.minute - h * 60 - m) % 1440 < self.c["fenetre-minutes"]

    # ---- ce qu'il faut changer
    def planifier(self, paquet):
        base, p = self.etat["fichiers"], self.p
        plan = {"poser": [], "retirer": [], "gardes": [], "identiques": []}
        a_voir = [c for c in paquet.sommes if c != paquet.jar and (base.get(c) != paquet.sommes[c] or c in self.etat["ecraser"])]
        partis = [c for c in base if c not in paquet.sommes]
        la = p.presents(a_voir + partis)
        for c in a_voir + partis:
            if c not in la:
                if c in paquet.sommes:
                    plan["poser"].append(c)
                continue
            octets = p.lire(c, la[c])
            s, v, livre = somme(octets), sens(c, octets), paquet.contenus.get(c, b"")
            if c in paquet.sommes and (s == paquet.sommes[c] or (v and sens(c, octets, livre) == sens(c, livre, livre))):
                plan["identiques"].append(c)
            elif s == base.get(c) or (v and v == self.etat["sens"].get(c)) or c in self.etat["ecraser"]:
                plan["poser" if c in paquet.sommes else "retirer"].append(c)
            else:
                plan["gardes"].append(c)
        # Notre jar : reconnu par son nom, compare par son code. Les anciens, meme d'un autre numero, sont mis de cote.
        jars = {f"plugins/{n}": f["size"] for n, f in p.lister("plugins").items() if f["is_file"] and JAR_PRESENT.fullmatch(n)}
        if len(jars) != 1 or cle_du_jar(p.lire(*next(iter(jars.items())))) != cle_du_jar(paquet.contenus[paquet.jar]):
            plan["poser"].append(paquet.jar)
            plan["retirer"] += [j for j in jars if j != paquet.jar]
        plan["chaud"] = all(A_CHAUD.fullmatch(c) for c in plan["poser"] + plan["retirer"])
        return plan

    def montrer(self, plan):
        for cle, titre in (("poser", "A POSER"), ("retirer", "MIS DE COTE"),
                           ("gardes", "MODIFIES A LA MAIN dans Pelican : gardes, non remplaces")):
            if plan[cle]:
                self.dire(f"--- {titre} : {len(plan[cle])}")
                for c in plan[cle]:
                    self.dire(f"  {c}")
        if plan["gardes"]:
            self.dire("  Pour chacun : recopie ta modification dans GitHub, ou prends la version de GitHub avec")
            self.dire("  sudo glyphara-maj ecraser <fichier>")

    # ---- fichiers
    def deposer(self, paquet, plan):
        lot = f"glyphara-maj/{self.heure():%Y%m%d-%H%M%S}-{paquet.livraison[:7]}"
        bouge = plan["poser"] + plan["retirer"]
        haut = lambda c: c.rpartition("/")[0]
        self.p.creer_dossiers({f"{lot}/{d}/{haut(c)}" for c in bouge for d in ("pose", "avant")} | {haut(c) for c in plan["poser"]})
        for c in plan["poser"]:
            self.p.ecrire(f"{lot}/pose/{c}", paquet.contenus[c])
        tailles = self.p.presents([f"{lot}/pose/{c}" for c in plan["poser"]])
        for c in plan["poser"]:
            if somme(self.p.lire(f"{lot}/pose/{c}", tailles.get(f"{lot}/pose/{c}", 0))) != paquet.sommes[c]:
                raise Echec(f"mal recopie : {c}")
        self.dire(f"Deposes et relus : {len(plan['poser'])} fichiers, dans {lot}/pose/")
        self.etat["en_cours"] = {"livraison": paquet.livraison, "nom": paquet.nom, "lot": lot, "poser": plan["poser"],
                                 "retirer": plan["retirer"], "chaud": plan["chaud"], "bloque": False, "touche": False}
        self.garder_etat()

    def toucher(self, oui=True):            # note avant d'agir : sert a la reprise apres une coupure
        self.etat["en_cours"]["touche"] = oui
        self.garder_etat()

    def echanger(self, e):
        bouge = e["poser"] + e["retirer"]
        la = self.p.presents(bouge)
        self.p.deplacer([(c, f"{e['lot']}/avant/{c}") for c in bouge if c in la])
        self.p.deplacer([(f"{e['lot']}/pose/{c}", c) for c in e["poser"]])
        la = self.p.presents(bouge)
        if set(la) != set(e["poser"]):
            raise Echec("tous les fichiers ne sont pas a leur place")

    def remettre(self, e):
        """Retour a l'etat d'avant, ou qu'on se soit arrete : ne se fie qu'aux fichiers presents."""
        bouge, lot = e["poser"] + e["retirer"], e["lot"]
        la = self.p.presents([x for c in bouge for x in (c, f"{lot}/pose/{c}", f"{lot}/avant/{c}")])
        neufs, etrangers = [], []
        for c in bouge:
            if c in la and c in e["poser"] and f"{lot}/pose/{c}" not in la:
                neufs.append((c, f"{lot}/pose/{c}"))
            elif c in la and f"{lot}/avant/{c}" in la:          # recree entre-temps par un plugin
                etrangers.append((c, f"{lot}/cote-{self.heure():%H%M%S}/{c}"))
        self.p.creer_dossiers({b.rpartition("/")[0] for _, b in etrangers})
        self.p.deplacer(neufs + etrangers)
        self.p.deplacer([(f"{lot}/avant/{c}", c) for c in bouge if f"{lot}/avant/{c}" in la])

    # ---- serveur
    def recharger(self):
        avant = self.p.console()
        self.p.commande("glyphara recharger")

        def reponse():
            t = self.p.console()
            t = t[len(avant):] if t.startswith(avant) else t
            return t if "Reglages recharges" in t or "Rien n'a change" in t else None
        t = self.attendre(reponse, 60)
        if not t:
            raise Echec("pas de reponse a /glyphara recharger")
        if "Reglages recharges." not in t:
            raise Echec("Glyphara refuse ces reglages :\n" + "\n".join("    " + x for x in t.splitlines()[:25]))

    def arreter(self):
        if self.p.etat() == "offline":
            self.dormir(self.c.get("cache-etat", 21))           # cette reponse peut dater d'avant un demarrage
            if self.p.etat() == "offline":
                return
        self.p.signal("stop")
        if not self.attendre(lambda: self.p.etat() == "offline", self.c["arret-max"]):
            raise Echec("le serveur ne s'arrete pas")

    def demarrer(self):
        ancien = self.p.console()[:3000]
        self.p.signal("start")
        debut, suivi = time.monotonic(), {"fini": None}

        def pret():
            t = self.p.console()
            if not t or (ancien and t.startswith(ancien)):
                t = ""
            if "[Glyphara] Pret :" in t:
                return "pret"
            if " Done (" in t and suivi["fini"] is None:
                suivi["fini"] = time.monotonic()
            grave = [x for x in t.splitlines() if "Glyphara" in x and ("ERROR" in x or "SEVERE" in x)][:12]
            if suivi["fini"] and time.monotonic() - suivi["fini"] > self.c.get("grace", 20):
                return "Glyphara n'affiche pas « Pret »" + "".join("\n    " + x for x in grave)
            if time.monotonic() - debut > self.c.get("grace", 20) * 3 and self.p.etat() == "offline":
                return "le serveur s'est arrete tout seul"
            return None
        r = self.attendre(pret, self.c["demarrage-max"])
        if r != "pret":
            raise Echec(r or "le serveur ne finit pas de demarrer")

    def place(self):
        """Lecture seule. Les sauvegardes a supprimer pour pouvoir en faire une : aucune s'il reste de la place, sinon les plus anciennes des notres.

        Une sauvegarde est a nous si Pelican nous a donne son numero a sa creation. Son nom ne prouve rien : tu peux en faire une du meme nom."""
        limite, droits, compte, toutes = self.p.sauvegardes()
        if not limite:
            raise Echec("Pelican n'autorise aucune sauvegarde pour ce serveur (limite a 0). Monte la limite dans l'administration du panel")
        trop = compte - limite + 1
        if trop <= 0:
            return []
        miennes = [toutes[u] for u in self.etat["sauvegardes"] if u in toutes]
        libres = [b for b in miennes if b["is_successful"] and b["completed_at"] and not b["is_locked"]]
        if len(libres) < trop:
            raise Echec(f"{compte} sauvegardes pour une limite de {limite}, et je ne supprime que les miennes, non verrouillees : il y en a {len(libres)}. "
                        "Supprimes-en une dans Pelican, ou monte la limite")
        if "*" not in droits and "backup.delete" not in droits:
            raise Echec(f"{compte} sauvegardes pour une limite de {limite}, et ma cle n'a pas le droit d'en supprimer une. "
                        "Dans Pelican, ouvre ton serveur, Users, puis le compte de la mise a jour, et coche Backup : delete")
        return libres[:trop]

    def sauvegarder(self, nom):
        for b in self.place():
            self.p.supprimer_sauvegarde(b["uuid"])
            self.dire(f"Limite de sauvegardes atteinte : « {b['name']} », la plus ancienne des miennes, est supprimee")
        u = self.p.creer_sauvegarde(nom)
        self.etat["sauvegardes"] = self.etat["sauvegardes"] + [u]       # note tout de suite : une coupure ne doit pas nous la faire oublier
        self.garder_etat()
        a = self.attendre(lambda: (lambda a: a if a["completed_at"] else None)(self.p.sauvegarde(u)), 3600)
        if not a or not a["is_successful"]:
            raise Echec("la sauvegarde Pelican a echoue")
        self.dire(f"Sauvegarde Pelican : {a['bytes'] / 1e6:.0f} Mo")

    def redemarrer(self, pendant, sauvegarde=None):
        if sauvegarde:
            try:
                self.place()
            except (ErreurPelican, Echec) as e:
                raise Echec(f"pas de sauvegarde possible, donc pas de mise a jour ; le serveur n'a pas ete arrete. {e}\n"
                            "  Ensuite : sudo glyphara-maj maintenant")
        s = self.c["annonce-secondes"]
        if s:
            self.p.commande(f"say Mise a jour du serveur dans {s} secondes. Retour dans deux ou trois minutes.")
            self.dormir(s)
        debut = time.monotonic()
        self.toucher()
        self.arreter()
        self.dire("Serveur arrete")
        if sauvegarde:
            try:
                self.sauvegarder(sauvegarde)
            except (ErreurPelican, Echec) as e:
                self.demarrer()
                self.toucher(False)
                raise Echec(f"pas de sauvegarde, donc pas de mise a jour ; serveur redemarre tel quel. {e}\n"
                            "  Ensuite : sudo glyphara-maj maintenant")
        pendant()
        self.demarrer()
        self.dire(f"Glyphara est pret. Coupure : {time.monotonic() - debut:.0f} s")

    def annuler(self, e):
        """Remet les fichiers d'avant et relance ce qu'il faut. En cas d'echec ici, plus rien d'automatique."""
        try:
            if not e["touche"]:
                pass
            elif e["chaud"]:
                self.remettre(e)
                if self.p.etat() == "running":
                    self.recharger()
            else:
                self.arreter()
                self.remettre(e)
                self.demarrer()
        except (ErreurPelican, Echec) as x:
            e["bloque"] = True
            self.garder_etat()
            self.dire(f"RETOUR ARRIERE INCOMPLET : {x}")
            self.dire(f"  Les anciens fichiers sont dans {e['lot']}/avant/. Quand Pelican repond : sudo glyphara-maj maintenant")
            self.dire("=== RESULTAT : RETOUR ARRIERE BLOQUE, A TOI DE REGARDER ===")
            return False
        if e["touche"] and "avant" in e:    # un « retour » interrompu : il vient de se terminer
            self.etat |= e["avant"] | {"dernier": None}
        self.etat["en_cours"] = None
        self.garder_etat()
        return True

    # ---- commandes
    def refuser(self, livraison, raison):
        self.etat |= {"refusee": livraison, "attend": None}
        self.garder_etat()
        self.dire(f"ECHEC : {raison}")

    def passer(self, force=False):
        """0 : rien a faire ou reussi. 1 : echec, l'ancienne version est en place."""
        e = self.etat["en_cours"]
        if e:
            if e["bloque"] and not force:
                return 0
            self.ouvrir_journal(f"Reprise apres une coupure pendant {e['nom']}")
            self.etat["refusee"] = e["livraison"]
            if not self.annuler(e):
                return 1
            self.dire("=== RESULTAT : MISE A JOUR ANNULEE, ANCIENNE VERSION EN PLACE ===")
            if not force:
                return 1
        derniere = self.depot.derniere()
        a_revoir = derniere == self.etat["livraison"] and self.etat["ecraser"]
        if not derniere or (derniere == self.etat["livraison"] and not a_revoir) or (derniere == self.etat["refusee"] and not force):
            if force:
                print("Rien a faire : la derniere version est deja en place." if derniere else "La branche n'existe pas encore.")
            return 0
        if not force and self.etat["attend"] == derniere and not self.la_nuit():
            return 0
        if self.p.etat() != "running":
            if force:
                print("Le serveur n'est pas en marche : demarre-le d'abord, pour pouvoir verifier la mise a jour.")
            return 0
        try:
            paquet = self.depot.paquet(derniere)
            plan = self.planifier(paquet)
        except (Echec, KeyError, ValueError, TypeError, zipfile.BadZipFile) as x:
            self.ouvrir_journal(f"Version {derniere[:7]}")
            self.refuser(derniere, str(x))
            self.dire("=== RESULTAT : VERSION REFUSEE, RIEN N'A CHANGE ===")
            return 1
        change = plan["poser"] or plan["retirer"]
        if change and not plan["chaud"] and not force and not self.la_nuit():
            self.ouvrir_journal(f"{paquet.nom} demande un redemarrage")
            self.montrer(plan)
            self.etat["attend"] = derniere
            self.garder_etat()
            self.dire(f"Prevu a {self.c['heure']}. Tout de suite : sudo glyphara-maj maintenant")
            self.dire("=== RESULTAT : MISE A JOUR EN ATTENTE ===")
            return 0
        self.ouvrir_journal(f"Mise a jour vers {paquet.nom}")
        self.montrer(plan)
        avant = {k: self.etat[k] for k in ("livraison", "nom", "fichiers", "sens", "gardes")}
        if change:
            try:
                self.deposer(paquet, plan)
                e = self.etat["en_cours"]
                if plan["chaud"]:
                    self.toucher()
                    self.echanger(e)
                    self.recharger()
                    self.dire("Reglages recharges en direct, sans redemarrage")
                else:
                    self.redemarrer(lambda: self.echanger(e), f"avant {paquet.nom}")
            except (ErreurPelican, Echec) as x:
                self.refuser(derniere, str(x))
                e = self.etat["en_cours"]
                if e and not self.annuler(e):
                    return 1
                self.dire("=== RESULTAT : MISE A JOUR ANNULEE, ANCIENNE VERSION EN PLACE ===")
                return 1
        for c in plan["poser"] + plan["identiques"]:
            if c != paquet.jar:
                self.etat["fichiers"] = self.etat["fichiers"] | {c: paquet.sommes[c]}
                self.etat["sens"] = self.etat["sens"] | {c: sens(c, paquet.contenus[c])}
        self.etat["fichiers"] = {c: s for c, s in self.etat["fichiers"].items() if c in paquet.sommes or c in plan["gardes"]}
        if change:
            self.etat["dernier"] = self.etat["en_cours"] | {"avant": avant}
        self.etat |= {"livraison": derniere, "nom": paquet.nom, "gardes": plan["gardes"], "ecraser": [], "refusee": None,
                      "attend": None, "en_cours": None}
        self.garder_etat()
        self.dire(f"=== RESULTAT : MISE A JOUR {paquet.nom} TERMINEE ===")
        return 0

    def verifier(self):
        print(f"Pelican : serveur {self.p.etat()}, {len(self.p.lister('plugins'))} elements dans plugins/")
        derniere = self.depot.derniere()
        if not derniere:
            print(f"GitHub : acces bon, mais la branche {self.depot.branche} n'existe pas encore")
            return 0
        paquet = self.depot.paquet(derniere)
        print(f"GitHub : {paquet.nom}, {len(paquet.sommes)} fichiers")
        plan = self.planifier(paquet)
        self.montrer(plan)
        rien = not (plan["poser"] or plan["retirer"])
        print("Rien a changer." if rien else "Sans redemarrage." if plan["chaud"] else f"Avec un redemarrage, a {self.c['heure']}.")
        try:
            partent = self.place()
            print("Sauvegardes : " + (f"plus de place, la prochaine remplacera « {partent[0]['name']} »" if partent else "il reste de la place") + ".")
        except Echec as x:
            print(f"ATTENTION, un redemarrage serait refuse : {x}.")
        print("Lecture seule : rien n'a ete modifie.")
        return 0

    def montrer_etat(self):
        e = self.etat
        print(f"En place  : {e['nom'] or 'aucune mise a jour automatique pour le moment'}")
        if e["attend"]:
            print(f"En attente: {e['attend'][:7]}, a {self.c['heure']} (tout de suite : sudo glyphara-maj maintenant)")
        if e["refusee"]:
            print(f"Refusee   : {e['refusee'][:7]}, voir le dernier journal")
        if e["en_cours"]:
            print(f"INTERROMPUE : {e['en_cours']['nom']}" + (", retour arriere bloque" if e["en_cours"]["bloque"] else ""))
        for c in e["gardes"]:
            print(f"Garde, modifie a la main : {c}")
        print(f"Journaux  : {self.dossier / 'journaux'}")
        return 0

    def ecraser(self, chemin):
        if chemin not in self.etat["gardes"]:
            print("Ce fichier n'est pas dans la liste des fichiers gardes (sudo glyphara-maj etat).")
            return 1
        self.etat["ecraser"] = sorted({*self.etat["ecraser"], chemin})
        self.garder_etat()
        print("Note. La version de GitHub le remplacera au prochain passage, l'ancienne sera mise de cote.")
        return 0

    def retour(self):
        d = self.etat["dernier"]
        if not d or self.etat["en_cours"]:
            print("Aucune mise a jour a annuler.")
            return 1
        if self.p.etat() != "running":
            print("Le serveur n'est pas en marche : demarre-le d'abord.")
            return 1
        if not d["chaud"]:
            try:
                self.place()
            except Echec as x:              # avant de rien noter : sinon ce retour passerait pour commence
                print(f"Pas de sauvegarde possible, donc pas de retour : {x}.")
                return 1
        self.ouvrir_journal(f"Retour avant {d['nom']}")
        self.etat |= {"en_cours": dict(d, touche=d["chaud"]), "refusee": self.etat["livraison"]}
        self.garder_etat()
        try:
            if d["chaud"]:
                self.remettre(d)
                self.recharger()
            else:
                self.redemarrer(lambda: self.remettre(d), f"avant retour de {d['nom']}")
        except (ErreurPelican, Echec) as x:
            self.dire(f"ECHEC : {x}")
            self.dire("=== RESULTAT : RETOUR INCOMPLET, il reprendra au prochain passage ===")
            return 1
        self.etat |= d["avant"] | {"en_cours": None, "dernier": None}
        self.garder_etat()
        self.dire("=== RESULTAT : RETOUR A LA VERSION PRECEDENTE TERMINE ===")
        return 0


def principal(args):
    dossier_config = Path(os.environ.get("GLYPHARA_MAJ_CONFIG", "/etc/glyphara-maj"))
    dossier = Path(os.environ.get("GLYPHARA_MAJ_DONNEES", "/var/lib/glyphara-maj"))
    ordre = args[0] if args else ""
    if ordre not in ("verifier", "passer", "maintenant", "etat", "ecraser", "retour") or (ordre == "ecraser") != (len(args) == 2):
        print(__doc__)
        return 2
    config = json.loads((dossier_config / "config.json").read_text()) | {"dossier": str(dossier_config)}
    with open(dossier / "verrou", "w") as verrou:
        try:                                # un seul a la fois ; une commande tapee a la main attend son tour
            fcntl.flock(verrou, fcntl.LOCK_EX | (fcntl.LOCK_NB if ordre == "passer" else 0))
        except BlockingIOError:
            return 0
        try:
            p = Pelican(config, (dossier_config / "cle-pelican").read_text().strip())
            m = MiseAJour(config, dossier, p, Depot(config, dossier))
            return {"verifier": m.verifier, "passer": m.passer, "maintenant": lambda: m.passer(force=True), "etat": m.montrer_etat,
                    "ecraser": lambda: m.ecraser(args[1]), "retour": m.retour}[ordre]()
        except (ErreurPelican, Echec, ConnectionError, subprocess.TimeoutExpired) as e:
            print(f"Impossible pour le moment : {e}", file=sys.stderr)
            return 1


if __name__ == "__main__":
    sys.exit(principal(sys.argv[1:]))
