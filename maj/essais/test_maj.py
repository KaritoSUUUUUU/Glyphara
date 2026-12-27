"""Essais de glyphara_maj.py contre le faux panel :  python3 -m unittest discover -s maj/essais"""
import contextlib
import datetime
import hashlib
import io
import json
import os
import subprocess
import sys
import tempfile
import time
import unittest
import zipfile
from pathlib import Path

sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parent.parent)]
import glyphara_maj as maj  # noqa: E402
from faux_pelican import CLE, Panel, Simule  # noqa: E402

NUIT, JOUR = datetime.datetime(2026, 12, 20, 5, 10), datetime.datetime(2026, 12, 19, 15, 0)
CONFIG, TEXTE, IMAGE = "plugins/Glyphara/config.yml", "plugins/Glyphara/textes/menus.yml", "plugins/Nexo/pack/assets/glyphara/a.png"


def jar(code=b"v1", defauts=b"a: 1"):
    b = io.BytesIO()
    with zipfile.ZipFile(b, "w") as z:
        for nom, octets in (("plugin.yml", b"name: Glyphara"), ("Code.class", code), ("config.yml", defauts)):
            z.writestr(zipfile.ZipInfo(nom, (2026, 1, 1, 0, 0, 0)), octets)
    return b.getvalue()


def base(version="1.1.0", code=b"v1", **plus):
    return {f"plugins/Glyphara-{version}.jar": jar(code), CONFIG: b"a: 1\n", TEXTE: b"titre: Menu\n", IMAGE: b"\x89PNG\0\xff1"} | plus


class Maj(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.t = Path(t.name)
        self.v = self.t / "volume"
        self.ecrire(self.v, base() | {"plugins/Autre.jar": b"autre", "spawn/level.dat": b"monde", "server.properties": b"x=1"})
        self.git("init", "-q", "--bare", "-b", "livraison", str(self.t / "depot"), d=self.t)
        self.git("clone", "-q", str(self.t / "depot"), "travail", d=self.t)
        self.s = Simule(self.v)
        self.s.start()
        self.panel = Panel(self.v, self.s, par_minute=100000, cache=0.0)
        self.addCleanup(self.panel.fermer)
        (self.t / "donnees").mkdir()
        self.heure = JOUR
        self.livrer(base())

    def ecrire(self, racine, fichiers):
        for c, o in fichiers.items():
            (racine / c).parent.mkdir(parents=True, exist_ok=True)
            (racine / c).write_bytes(o)

    def git(self, *a, d=None):
        return subprocess.run(["git", "-c", "user.name=e", "-c", "user.email=e@e", *a], cwd=d or self.t / "travail", check=True,
                              capture_output=True, text=True).stdout.strip()

    def livrer(self, fichiers, manifeste=None, version="essai"):
        w = self.t / "travail"
        for f in w.iterdir():
            if f.name != ".git":
                subprocess.run(["rm", "-r", str(f)], check=True)
        self.ecrire(w / "fichiers", fichiers)
        self.n = getattr(self, "n", 0) + 1
        m = {"version": version, "source": f"{self.n:07d}", "fichiers": manifeste or {c: hashlib.sha256(o).hexdigest() for c, o in fichiers.items()}}
        (w / "manifeste.json").write_text(json.dumps(m))
        self.git("add", "-Af")
        self.git("commit", "-qm", "x")
        self.git("push", "-q", "origin", "HEAD:livraison")
        return self.git("rev-parse", "HEAD")

    def outil(self, **plus):
        c = {"panel": self.panel.url, "serveur": self.panel.uuid, "depot": str(self.t / "depot"), "branche": "livraison", "fuseau": "Europe/Paris",
             "heure": "05:00", "fenetre-minutes": 60, "annonce-secondes": 0, "arret-max": 1, "demarrage-max": 2, "pas": 0.005, "grace": 0.05,
             "cache-etat": 0.01, "dossier": str(self.t)} | plus
        d = self.t / "donnees"
        return maj.MiseAJour(c, d, maj.Pelican(c, CLE), maj.Depot(c, d), maintenant=lambda: self.heure)

    def faire(self, ordre="passer", *a, **options):
        s = io.StringIO()
        with contextlib.redirect_stdout(s):
            code = getattr(self.outil(), ordre)(*a, **options)
        self.sortie = s.getvalue()
        return code

    def lire(self, c):
        return (self.v / c).read_bytes()

    def intact(self, fichiers):
        for c, o in fichiers.items():
            self.assertEqual(self.lire(c), o, c)

    def test_premiere_fois_rien_a_changer(self):
        self.assertEqual(self.faire(), 0)
        self.assertIn("TERMINEE", self.sortie)
        self.assertEqual((self.panel.trace, self.s.demarrages), ([], 1))
        self.assertEqual(self.faire(), 0)
        self.assertEqual(self.sortie, "")

    def test_textes_en_direct(self):
        self.faire()
        self.livrer(base(**{TEXTE: b"titre: Autre\n"}) | {next(iter(base())): jar(defauts=b"a: 2")})
        self.assertEqual(self.faire(), 0)
        self.assertEqual(self.lire(TEXTE), b"titre: Autre\n")
        self.assertEqual((self.s.commandes, self.s.demarrages, self.panel.sauvegardes), (["glyphara recharger"], 1, {}))

    def test_reglage_invalide_annule(self):
        self.faire()
        v = self.livrer(base(**{CONFIG: b"a: [1\n"}))
        self.assertEqual(self.faire(), 1)
        self.assertIn("Rien n'a change", self.sortie)
        self.assertIn("ANCIENNE VERSION EN PLACE", self.sortie)
        self.intact(base())
        self.assertEqual(self.outil().etat["refusee"], v)
        self.assertEqual((self.faire(), self.sortie), (0, ""))

    def test_jar_attend_la_nuit_puis_sauvegarde(self):
        self.faire()
        neuf = base("1.2.0", b"v2", **{"plugins/Nexo/pack/neuf/b.png": b"b"})
        self.livrer(neuf)
        self.assertEqual(self.faire(), 0)
        self.assertIn("EN ATTENTE", self.sortie)
        self.assertEqual((self.faire(), self.sortie, self.s.demarrages), (0, "", 1))
        self.heure = NUIT
        self.assertEqual(self.faire(), 0)
        self.intact(neuf)
        self.assertFalse((self.v / "plugins/Glyphara-1.1.0.jar").exists())
        self.assertEqual(self.s.demarrages, 2)
        self.assertEqual([b["serveur"] for b in self.panel.sauvegardes.values()], ["offline"])
        self.assertEqual(self.lire("spawn/level.dat"), b"monde")
        self.assertEqual(self.faire("retour"), 0)
        self.intact(base())
        self.assertFalse((self.v / "plugins/Glyphara-1.2.0.jar").exists())
        self.assertFalse((self.v / "plugins/Nexo/pack/neuf/b.png").exists())
        self.assertEqual((self.faire(), self.sortie), (0, ""))

    def test_jar_casse_ou_qui_plante(self):
        self.faire()
        for code in (b"CASSE", b"PLANTE"):
            self.livrer(base("1.2.0", code, **{IMAGE: b"autre"}))
            self.assertEqual(self.faire(force=True), 1)
            self.assertIn("ANCIENNE VERSION EN PLACE", self.sortie)
            self.intact(base())
            self.assertEqual([f.name for f in (self.v / "plugins").glob("Glyphara*.jar")], ["Glyphara-1.1.0.jar"])
            self.assertEqual(self.s.etat, "running")

    def test_modifie_a_la_main(self):
        self.faire()
        self.ecrire(self.v, {CONFIG: b"a: 99\n"})
        self.livrer(base(**{CONFIG: b"a: 2\n", TEXTE: b"titre: B\n"}))
        self.assertEqual(self.faire(), 0)
        self.assertIn("MODIFIES A LA MAIN", self.sortie)
        self.assertEqual((self.lire(CONFIG), self.lire(TEXTE)), (b"a: 99\n", b"titre: B\n"))
        self.assertEqual(self.faire("ecraser", "server.properties"), 1)
        self.assertEqual(self.faire("ecraser", CONFIG), 0)
        self.assertEqual(self.faire(), 0)
        self.assertEqual(self.lire(CONFIG), b"a: 2\n")
        self.assertEqual([f.read_bytes() for f in self.v.glob(f"glyphara-maj/*/avant/{CONFIG}")], [b"a: 99\n"])

    def test_reecrit_par_son_plugin(self):
        self.faire()
        self.ecrire(self.v, {CONFIG: b"# entete du plugin\na:   1\n"})
        self.livrer(base(**{CONFIG: b"a: 2\n"}))
        self.assertEqual(self.faire(), 0)
        self.assertEqual(self.lire(CONFIG), b"a: 2\n")

    def test_char_ajoute_par_nexo(self):
        g = "plugins/Nexo/glyphs/g.yml"
        nu, nexo = b"# note\na:\n  texture: x\n  ascent: 1\n", "a:\n  texture: x\n  ascent: 1\n  char: \ua410\n".encode()
        self.livrer(base(**{g: nu}))
        self.ecrire(self.v, {g: nexo})
        self.heure = NUIT
        self.assertEqual((self.faire(), self.lire(g), self.outil().etat["gardes"]), (0, nexo, []))      # rien a changer
        fixe = nu + "  char: \ua411\n".encode()
        for neuf in (nu.replace(b"1", b"2"), fixe):         # notre changement passe, meme s'il ne fixe que le char
            self.livrer(base(**{g: neuf}))
            self.assertEqual((self.faire(), self.lire(g)), (0, neuf))
            self.ecrire(self.v, {g: neuf if neuf == fixe else neuf + "  char: \ua410\n".encode()})
        self.ecrire(self.v, {g: nexo.replace(b"x", b"y")})  # une vraie retouche reste gardee
        self.livrer(base(**{g: nu.replace(b"1", b"3")}))
        self.assertEqual((self.faire(), self.outil().etat["gardes"]), (0, [g]))

    def test_fichier_retire(self):
        self.faire()
        sans = base()
        del sans[TEXTE]
        self.livrer(sans)
        self.assertEqual(self.faire(), 0)
        self.assertFalse((self.v / TEXTE).exists())
        self.assertEqual(len(list(self.v.glob(f"glyphara-maj/*/avant/{TEXTE}"))), 1)

    def test_paquets_interdits(self):
        self.faire()
        for c in ("server.properties", "plugins/Autre.jar", "plugins/Glyphara/donnees.db", "plugins/Essentials/config.yml", "spawn/level.dat",
                  "plugins/Glyphara/x.sh", "plugins/Glyphara-2.jar"):
            self.livrer(base(**{c: b"mal"}))
            self.assertEqual(self.faire(force=True), 1, c)
            self.assertIn("RIEN N'A CHANGE", self.sortie)
        self.livrer(base(), manifeste={c: "0" * 64 for c in base()})
        self.assertEqual(self.faire(force=True), 1)
        with self.assertRaises(maj.Echec):
            maj.controler_chemins(["plugins/Glyphara-1.jar", "plugins/Nexo/../../ops.json"])
        w = self.t / "travail/fichiers"
        os.symlink("/etc/passwd", w / "plugins/Nexo/lien.png")
        self.git("add", "-Af")
        self.git("commit", "-qm", "x")
        self.git("push", "-q", "origin", "HEAD:livraison")
        self.assertEqual(self.faire(force=True), 1)
        self.assertIn("lien ou sous-module", self.sortie)
        self.assertEqual(self.panel.trace, [])

    def test_sans_sauvegarde_pas_de_mise_a_jour(self):
        self.faire()
        self.panel.limite = 0
        self.livrer(base("1.2.0", b"v2"))
        self.assertEqual(self.faire(force=True), 1)
        self.assertIn("aucune sauvegarde pour ce serveur (limite a 0)", self.sortie)
        self.intact(base())
        self.assertEqual((self.s.etat, self.s.demarrages, self.s.commandes), ("running", 1, []))      # ni arrete, ni annonce

    def version(self, n):
        return base(f"1.{n}.0", b"v%d" % n)

    def noms(self):
        return [b["name"] for b in self.panel.sauvegardes.values()]

    def test_la_plus_ancienne_sauvegarde_laisse_sa_place(self):
        """Six mises a jour avec une limite de 3, dont une place prise par une sauvegarde faite a la main, du meme nom que les notres."""
        self.faire()
        self.panel.limite = 3
        tienne = self.panel.sauvegarde("avant Glyphara essai (0000003)", is_successful=True, completed_at="fini")
        for n in range(2, 8):
            self.livrer(self.version(n))
            self.assertEqual(self.faire(force=True), 0, self.sortie)
            self.intact(self.version(n))
            self.assertIn(tienne["uuid"], self.panel.sauvegardes)
            self.assertEqual("est supprimee" in self.sortie, n > 3)
        self.assertEqual(len(self.noms()), 3)
        self.assertEqual(list(self.panel.sauvegardes)[1:], self.outil().etat["sauvegardes"][-2:])
        self.assertEqual(self.faire("verifier"), 0)
        self.assertIn("la prochaine remplacera « " + self.noms()[1], self.sortie)
        self.assertEqual(self.faire("retour"), 0)
        self.intact(self.version(6))
        self.assertIn(tienne["uuid"], self.panel.sauvegardes)

    def test_jamais_une_autre_sauvegarde(self):
        """Pas de place, et rien a nous qu'on puisse supprimer : le serveur n'est meme pas arrete."""
        self.faire()
        self.panel.limite = 1
        self.livrer(self.version(2))
        self.assertEqual(self.faire(force=True), 0)
        n = self.s.demarrages

        def refusee(raison, sauvegardes):
            self.livrer(self.version(3))
            self.assertEqual(self.faire(force=True), 1)
            self.assertIn(raison, self.sortie)
            self.assertIn("le serveur n'a pas ete arrete", self.sortie)
            self.assertEqual((self.noms(), self.s.demarrages, self.s.etat), (sauvegardes, n, "running"))
            self.assertEqual(self.faire("verifier"), 0)
            self.assertIn("ATTENTION", self.sortie)
            self.assertEqual(self.faire("retour"), 1)
            self.assertIsNone(self.outil().etat["en_cours"])
            self.intact(self.version(2))
        notre = next(iter(self.panel.sauvegardes.values()))
        notre["is_locked"] = True
        refusee("je ne supprime que les miennes", [notre["name"]])
        notre["is_locked"] = False
        self.panel.droits.remove("backup.delete")
        refusee("coche Backup : delete", [notre["name"]])
        self.panel.droits.append("backup.delete")
        self.panel.sauvegardes.clear()
        self.panel.sauvegarde("a la main", is_successful=True, completed_at="fini")
        refusee("je ne supprime que les miennes", ["a la main"])
        self.panel.sauvegardes.clear()
        self.assertEqual(self.faire(force=True), 0)
        self.intact(self.version(3))

    def test_serveur_arrete_par_toi(self):
        self.faire()
        self.s.stop()
        self.livrer(base(**{TEXTE: b"titre: B\n"}))
        self.assertEqual(self.faire(), 0)
        self.assertEqual((self.s.etat, self.panel.trace), ("offline", []))
        self.s.start()
        self.assertEqual(self.faire(), 0)
        self.assertEqual(self.lire(TEXTE), b"titre: B\n")

    def une_seule_place(self):
        """Chaque mise a jour doit d'abord supprimer notre sauvegarde precedente. Celle en cours d'ecriture finit d'abord, comme en vrai."""
        self.panel.limite = 1
        fin = time.monotonic() + 5
        while any(not b["completed_at"] for b in self.panel.sauvegardes.values()) and time.monotonic() < fin:
            time.sleep(0.002)

    def test_panne_a_chaque_appel(self):
        """Pelican tombe en panne a chacun des appels qui modifient, l'un apres l'autre : jamais un melange de versions."""
        self.faire()
        for neuf, force in ((base("1.2.0", b"v2", **{IMAGE: b"2", TEXTE: b"titre: 2\n"}), True), (base(**{TEXTE: b"titre: 3\n", CONFIG: b"a: 3\n"}), False)):
            rang = 0
            while True:
                compte = {"n": -1}

                def panne(ordre, q, corps, compte=compte, rang=rang):
                    compte["n"] += ordre[0] != "GET"
                    return ordre[0] != "GET" and compte["n"] == rang
                self.panel.pannes = [panne]
                self.une_seule_place()
                self.livrer(neuf)
                code = self.faire(force=force)
                if self.panel.pannes:                   # plus d'appel a faire tomber : la mise a jour est passee
                    self.panel.pannes = []
                    self.assertEqual(code, 0, self.sortie)
                    self.intact(neuf)
                    self.assertGreater(rang, 4)
                    self.assertEqual(self.faire("retour"), 0)
                    self.intact(base())
                    break
                self.assertEqual(code, 1)
                if self.outil().etat["en_cours"]:       # retour arriere tombe lui aussi : repris a la main
                    self.faire(force=True)
                    self.assertIsNone(self.outil().etat["en_cours"], self.sortie)
                    if self.outil().etat["nom"] and self.lire(TEXTE) == neuf[TEXTE]:
                        self.faire("retour")
                self.intact(base())
                self.assertEqual(self.s.etat, "running", (rang, self.sortie))
                self.assertEqual(len(list((self.v / "plugins").glob("Glyphara*.jar"))), 1)
                rang += 1

    def test_coupure_a_chaque_appel(self):
        """Le programme est tue avant chacun de ses appels (courant coupe) : le passage suivant remet l'ancienne version."""
        class Coupure(BaseException):
            pass
        self.faire()
        neuf = base("1.2.0", b"v2", **{IMAGE: b"2"})
        rang = 0
        while True:
            self.une_seule_place()
            self.livrer(neuf)
            o, vu = self.outil(), {"n": 0}
            appel = o.p.appel

            def coupe(methode, *a, **k):
                if methode != "GET":
                    vu["n"] += 1
                    if vu["n"] > rang:
                        raise Coupure
                return appel(methode, *a, **k)
            o.p.appel = coupe
            try:
                with contextlib.redirect_stdout(io.StringIO()):
                    o.passer(force=True)
                break
            except Coupure:
                pass
            en_cours = self.outil().etat["en_cours"]
            code = self.faire()
            if en_cours:
                self.assertEqual(code, 1)
                self.assertIn("ANCIENNE VERSION EN PLACE", self.sortie)
                self.intact(base())
                self.assertEqual((self.s.etat, self.outil().etat["en_cours"]), ("running", None))
            rang += 1
        self.assertGreater(rang, 6)
        self.intact(neuf)

    def test_limite_d_appels_et_cle(self):
        self.faire()
        self.panel.par_minute, self.panel.appels = 3, []
        dodos = []
        p = self.outil().p
        p.dormir = lambda s: (dodos.append(s), setattr(self.panel, "appels", []))
        for _ in range(5):
            p.etat()
        self.assertTrue(dodos and dodos[0] > 1)
        p.cle = "fausse"
        with self.assertRaisesRegex(maj.ErreurPelican, "401"):
            p.etat()
        with self.assertRaises(maj.Echec):
            maj.Pelican({"panel": "http://exemple.fr", "serveur": "x"}, CLE)

    def test_gros_fichier_et_verifier(self):
        self.ecrire(self.v, {"logs/gros.log": b"x" * (5 * 1024 * 1024)})
        self.assertEqual(len(self.outil().p.lire("logs/gros.log", 5 * 1024 * 1024)), 5 * 1024 * 1024)
        self.livrer(base("1.2.0", b"v2"))
        self.assertEqual(self.faire("verifier"), 0)
        self.assertIn("Lecture seule", self.sortie)
        self.assertEqual(self.panel.trace, [])


if __name__ == "__main__":
    unittest.main()
