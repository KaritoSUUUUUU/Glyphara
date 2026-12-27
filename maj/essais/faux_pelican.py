"""Faux panel Pelican pour les essais : memes adresses, formats, limites et refus que le panel 1.0.0-beta31 (lus dans son code).

Le serveur derriere est soit simule (rapide), soit un vrai Paper jetable si on donne une commande java.
"""
import datetime
import json
import os
import shutil
import subprocess
import tarfile
import threading
import time
import urllib.parse
import uuid
import zipfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import yaml

CLE = "pacc_essai"
MAX_LECTURE = 4 * 1024 * 1024


class Simule:
    """Ecrit logs/latest.log comme Paper, et lit le jar et les reglages comme Glyphara."""

    def __init__(self, volume):
        self.v, self.etat, self.commandes, self.demarrages = volume, "offline", [], 0

    def log(self, t):
        with open(self.v / "logs/latest.log", "a") as f:
            f.write(f"[{datetime.datetime.now():%H:%M:%S.%f}] [Server thread/INFO]: {t}\n")

    def reglages(self):
        try:
            yaml.safe_load((self.v / "plugins/Glyphara/config.yml").read_text())
            return True
        except yaml.YAMLError:
            return False

    def start(self):
        self.demarrages += 1
        self.etat = "starting"
        (self.v / "logs").mkdir(exist_ok=True)
        f = self.v / "logs/latest.log"
        if f.exists():
            f.rename(self.v / f"logs/{uuid.uuid4()}.log")
        self.log("Starting minecraft server")
        jars = list((self.v / "plugins").glob("Glyphara*.jar"))
        code = zipfile.ZipFile(jars[0]).read("Code.class") if len(jars) == 1 else b"CASSE"
        if code == b"PLANTE":
            self.etat = "offline"
            return
        if code != b"CASSE" and self.reglages():
            self.log("[Glyphara] Pret : essai")
        else:
            self.log("[Glyphara] ERROR essai casse")
        self.log("Done (1.0s)! For help, type \"help\"")
        self.etat = "running"

    def stop(self):
        self.log("Stopping server")
        self.etat = "offline"

    def commande(self, c):
        self.commandes.append(c)
        if c == "glyphara recharger":
            self.log("Reglages recharges." if self.reglages() else "Rien n'a change : corrige ces erreurs puis recommence.")


class Paper:
    """Un vrai Paper, lance dans le volume."""

    def __init__(self, volume, commande):
        self.v, self.cmd, self.proc, self.commandes, self.demarrages, self.arret = volume, commande, None, [], 0, False

    @property
    def etat(self):
        if self.proc is None or self.proc.poll() is not None:
            return "offline"
        if self.arret:
            return "stopping"
        f = self.v / "logs/latest.log"
        return "running" if f.exists() and f.stat().st_mtime >= self.debut and " Done (" in f.read_text(errors="replace") else "starting"

    def start(self):
        self.demarrages, self.arret, self.debut = self.demarrages + 1, False, time.time()
        self.proc = subprocess.Popen(self.cmd, cwd=self.v, stdin=subprocess.PIPE, stdout=subprocess.DEVNULL, stderr=subprocess.STDOUT)

    def commande(self, c):
        self.commandes.append(c)
        self.proc.stdin.write((c + "\n").encode())
        self.proc.stdin.flush()

    def stop(self):
        if self.etat != "offline":
            self.commande("stop")
            self.arret = True


class Panel:
    def __init__(self, volume, serveur, par_minute=120, cache=20.0, limite_sauvegardes=5):
        self.v, self.s, self.uuid = Path(volume), serveur, str(uuid.uuid4())
        self.par_minute, self.cache, self.limite = par_minute, cache, limite_sauvegardes
        self.appels, self.vu, self.sauvegardes, self.trace, self.pannes = [], (0, None), {}, [], []
        self.droits = ["backup.read", "backup.create", "backup.delete"]
        self.verrou = threading.Lock()
        outer = self

        class H(BaseHTTPRequestHandler):
            def log_message(self, *a):
                pass

            def rendre(self, code, corps=b"", entetes=()):
                if not isinstance(corps, bytes):
                    corps = json.dumps(corps).encode()
                self.send_response(code)
                for k, v in entetes:
                    self.send_header(k, v)
                self.send_header("Content-Length", str(len(corps)))
                self.end_headers()
                self.wfile.write(corps)

            def traiter(self):
                u = urllib.parse.urlsplit(self.path)
                q = dict(urllib.parse.parse_qsl(u.query))
                corps = self.rfile.read(int(self.headers.get("Content-Length") or 0))
                try:
                    self.rendre(*outer.repondre(self.command, u.path, q, corps, self.headers))
                except Refus as e:
                    self.rendre(e.code, {"errors": [{"code": "x", "status": str(e.code), "detail": e.detail}]}, e.entetes)

            do_GET = do_POST = do_PUT = do_DELETE = traiter

        self.http = ThreadingHTTPServer(("127.0.0.1", 0), H)
        self.url = f"http://127.0.0.1:{self.http.server_port}"
        threading.Thread(target=self.http.serve_forever, daemon=True).start()

    def fermer(self):
        self.http.shutdown()
        self.http.server_close()

    def chemin(self, c):
        p = (self.v / c.lstrip("/"))
        if not Path(os.path.normpath(p)).is_relative_to(self.v):
            raise Refus(404, "hors du serveur")
        return p

    def repondre(self, methode, chemin, q, corps, entetes):
        if chemin == "/telecharger" and methode == "GET":            # l'adresse signee donnee par Wings, sans cle
            assert "Authorization" not in entetes, "la cle est partie ailleurs que vers le panel"
            return 200, self.chemin(q["f"]).read_bytes()
        if entetes.get("Authorization") != f"Bearer {CLE}":
            raise Refus(401, "Unauthenticated.")
        with self.verrou:
            t = time.monotonic()
            self.appels = [x for x in self.appels if t - x < 60]
            if len(self.appels) >= self.par_minute:
                raise Refus(429, "Too Many Attempts.", [("Retry-After", str(int(60 - t + self.appels[0]) + 1))])
            self.appels.append(t)
        base = f"/api/client/servers/{self.uuid}"
        if not chemin.startswith(base):
            raise Refus(404, "serveur inconnu de cette cle")
        ordre = (methode, chemin[len(base):])
        for panne in list(self.pannes):
            if panne(ordre, q, corps):
                self.pannes.remove(panne)
                raise Refus(502, "panne voulue")
        j = json.loads(corps) if corps and entetes.get("Content-Type") == "application/json" else {}
        if methode != "GET":
            self.trace.append((*ordre, q or j))
        comptent = [b for b in self.sauvegardes.values() if b["is_successful"] or not b["completed_at"]]
        match ordre:
            case ("GET", ""):
                return 200, {"object": "server", "attributes": {"feature_limits": {"databases": 0, "allocations": 0, "backups": self.limite}},
                             "meta": {"is_server_owner": False, "user_permissions": self.droits}}
            case ("GET", "/resources"):
                if time.monotonic() - self.vu[0] > self.cache or self.vu[1] is None:
                    self.vu = (time.monotonic(), self.s.etat)
                return 200, {"object": "stats", "attributes": {"current_state": self.vu[1], "is_suspended": False, "resources": {}}}
            case ("GET", "/files/list"):
                d = self.chemin(q.get("directory", "/"))
                if not d.is_dir():
                    raise Refus(404, "The requested resource was not found.")
                return 200, {"object": "list", "data": [{"object": "file_object", "attributes": {
                    "name": f.name, "size": f.lstat().st_size, "is_file": not f.is_dir(), "is_symlink": f.is_symlink()}} for f in d.iterdir()]}
            case ("GET", "/files/contents"):
                f = self.chemin(q["file"])
                if not f.is_file():
                    raise Refus(404, "The requested resource was not found.")
                if f.stat().st_size > MAX_LECTURE:
                    raise Refus(400, "This file is too large to open in the editor.")
                return 200, f.read_bytes(), [("Content-Type", "text/plain")]
            case ("GET", "/files/download"):
                return 200, {"object": "signed_url", "attributes": {"url": f"{self.url}/telecharger?f={urllib.parse.quote(q['file'])}"}}
            case ("POST", "/files/write"):
                assert entetes["Content-Type"] != "application/x-www-form-urlencoded"
                self.chemin(q["file"]).write_bytes(corps)
            case ("POST", "/files/create-folder"):
                self.chemin(j["root"] + "/" + j["name"]).mkdir()
            case ("PUT", "/files/rename"):
                for f in j["files"]:                                 # Wings refuse d'ecraser, et s'arrete au premier refus
                    a, b = self.chemin(j["root"] + "/" + f["from"]), self.chemin(j["root"] + "/" + f["to"])
                    if b.exists() or not a.exists():
                        raise Refus(400, "Cannot move or rename file, destination already exists.")
                    a.rename(b)
            case ("POST", "/power"):
                {"start": self.s.start, "stop": self.s.stop}[j["signal"]]()
            case ("POST", "/command"):
                if self.s.etat == "offline":
                    raise Refus(502, "Server must be online in order to send commands.")
                self.s.commande(j["command"])
            case ("POST", "/backups"):
                if not self.limite or len(comptent) >= self.limite:
                    raise Refus(400, f"Cannot create a new backup, this server has reached its limit of {self.limite} backups.")
                b = self.sauvegarde(j["name"])
                threading.Thread(target=self.archiver, args=(b,), daemon=True).start()
                return 200, {"object": "backup", "attributes": b}
            case ("GET", "/backups"):
                n, page = min(int(q.get("per_page", 20)), 50), int(q.get("page", 1))
                toutes = list(self.sauvegardes.values())
                return 200, {"object": "list", "data": [{"object": "backup", "attributes": b} for b in toutes[(page - 1) * n:page * n]], "meta": {
                    "pagination": {"total": len(toutes), "per_page": n, "current_page": page, "total_pages": max(1, -(-len(toutes) // n))},
                    "backup_count": len(comptent)}}
            case ("DELETE", c) if c.startswith("/backups/"):
                b = self.sauvegardes[c.split("/")[-1]]
                if "backup.delete" not in self.droits:
                    raise Refus(403, "This action is unauthorized.")
                if b["is_locked"] and b["is_successful"]:
                    raise Refus(400, "Cannot delete a backup that is marked as locked.")
                del self.sauvegardes[b["uuid"]]
            case ("GET", c) if c.startswith("/backups/"):
                return 200, {"object": "backup", "attributes": self.sauvegardes[c.split("/")[-1]]}
            case _:
                raise Refus(404, f"adresse inconnue : {ordre}")
        return 204, b""

    def sauvegarde(self, nom, **plus):
        u = str(uuid.uuid4())
        self.sauvegardes[u] = {"uuid": u, "name": nom, "is_successful": False, "is_locked": False, "bytes": 0, "completed_at": None,
                               "serveur": self.s.etat} | plus
        return self.sauvegardes[u]

    def archiver(self, b):
        f = self.v.parent / f"sauvegarde-{b['uuid']}.tar.gz"
        with tarfile.open(f, "w:gz", compresslevel=1) as t:
            t.add(self.v / "plugins", "plugins")
        b |= {"bytes": f.stat().st_size, "is_successful": True, "completed_at": "fini"}


class Refus(Exception):
    def __init__(self, code, detail, entetes=()):
        self.code, self.detail, self.entetes = code, detail, entetes


def copier(source, cible):
    shutil.copytree(source, cible, symlinks=True)
