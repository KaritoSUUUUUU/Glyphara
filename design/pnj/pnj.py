#!/usr/bin/env python3
"""Les personnages de Brumebourg : 6 peaux de 64 x 64, dessinees au pixel par ce script.

    python3 design/pnj/pnj.py     ecrit les peaux dans le pack du serveur (assets/glyphara/textures/entity/pnj/,
                                  portees par des mannequins du jeu), les portraits p-*.png des dialogues et les
                                  visages t-*.png du journal et du wiki
"""
import random
from pathlib import Path

from PIL import Image

RACINE = Path(__file__).resolve().parents[2]
PACK = RACINE / "serveur/plugins/Nexo/pack/assets/glyphara/textures/entity/pnj"
PAGES = RACINE / "plugin/src/main/resources/pages"

# faces d'un pave de peau : origine (u, v) du deplie, largeur l, hauteur h, profondeur p
PAVES = {"tete": (0, 0, 8, 8, 8), "chapeau": (32, 0, 8, 8, 8), "corps": (16, 16, 8, 12, 4), "veste": (16, 32, 8, 12, 4),
         "bras_d": (40, 16, 4, 12, 4), "manche_d": (40, 32, 4, 12, 4), "bras_g": (32, 48, 4, 12, 4), "manche_g": (48, 48, 4, 12, 4),
         "jambe_d": (0, 16, 4, 12, 4), "botte_d": (0, 32, 4, 12, 4), "jambe_g": (16, 48, 4, 12, 4), "botte_g": (0, 48, 4, 12, 4)}


def rgb(c):
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


def nuance(c, k):
    """k < 0 assombrit vers un brun froid, k > 0 eclaire vers un creme chaud."""
    vers = (28, 22, 34) if k < 0 else (255, 244, 214)
    k = min(1, abs(k))
    return tuple(round(a + (b - a) * k) for a, b in zip(c, vers))


class Peau:
    def __init__(self, nom, fin=False):
        self.nom, self.fin, self.im = nom, fin, Image.new("RGBA", (64, 64))
        self.r = random.Random(nom)

    def faces(self, pave):
        u, v, l, h, p = PAVES[pave]
        if self.fin and "bras" in pave or self.fin and "manche" in pave:
            l = 3
        return {"dessus": (u + p, v, l, p), "dessous": (u + p + l, v, l, p), "droite": (u, v + p, p, h), "face": (u + p, v + p, l, h),
                "gauche": (u + p + l, v + p, p, h), "dos": (u + 2 * p + l, v + p, l, h)}

    def px(self, pave, face, x, y, c, k=0.):
        u, v, l, h = self.faces(pave)[face]
        if 0 <= x < l and 0 <= y < h:
            self.im.putpixel((u + x, v + y), (*nuance(rgb(c), k), 255) if c else (0, 0, 0, 0))

    def plat(self, pave, c, y0=0, y1=99, faces=None, grain=.07, pli=.1):
        """Remplit un pave : grain leger, bas plus sombre, aretes et cotes ombres."""
        for f, (_, _, l, h) in self.faces(pave).items():
            if faces and f not in faces or f in ("dessus", "dessous") and faces is None and (y0 > 0 if f == "dessus" else y1 < 11):
                continue
            for y in range(h):
                if f in ("droite", "face", "gauche", "dos") and not y0 <= y <= y1:
                    continue
                for x in range(l):
                    k = self.r.uniform(-grain, grain) - pli * y / h - (.08 if f in ("droite", "gauche", "dos") else 0) - (.07 if x in (0, l - 1) else 0)
                    self.px(pave, f, x, y, c, k + (.08 if f == "dessus" else -.15 if f == "dessous" else 0))

    def carte(self, pave, face, x0, y0, lignes, pal, grain=.03):
        for y, l in enumerate(lignes):
            for x, s in enumerate(l):
                if s != ".":
                    self.px(pave, face, x0 + x, y0 + y, pal[s], self.r.uniform(-grain, grain))

    def cheveux(self, c, cotes=5, dos=7, pave="tete"):
        self.plat(pave, c, faces=("dessus",), grain=.14)
        for f in ("droite", "gauche"):
            for x in range(8):
                recul = x if f == "droite" else 7 - x                 # 7 = pres du visage
                for y in range(0, max(2, cotes - max(0, recul - 4))):
                    self.px(pave, f, x, y, c, self.r.uniform(-.16, .1) - .1)
        for x in range(8):
            for y in range(0, dos + (x % 3 == 0)):
                self.px(pave, "dos", x, y, c, self.r.uniform(-.18, .08) - .1)

    def mains(self, c, n=2):
        for b in ("bras_d", "bras_g"):
            self.plat(b, c, 12 - n, 11)
            self.plat(b, c, faces=("dessous",))

    def ceinture(self, c, boucle, y=9, pave="corps"):
        self.plat(pave, c, y, y, pli=0)
        for x in (3, 4):
            self.px(pave, "face", x, y, boucle, .1)


def hilda():
    s, peau, robe, tab, chv = Peau("hilda"), "e8b48f", "7a4632", "e9dfc6", "b9a88c"
    s.plat("tete", peau)
    s.cheveux(chv, 6, 8)
    s.carte("tete", "face", 0, 0, ["hhhhhhhh", "hhhsshhh", "hssssssh", "sbbssbbs", "swmssmws", "srssssrs", "srsoosrs", "ssssssss"],
            {"h": chv, "s": peau, "b": "94856c", "w": "f5efe4", "m": "5a3b22", "r": "e08f78", "o": "b5594a"})
    # foulard noue et chignon
    for f in ("dessus", "droite", "gauche", "dos", "face"):
        h = 8 if f == "dessus" else 2
        for x in range(8):
            for y in range(h):
                s.px("chapeau", f, x, y, "3f7d5c", s.r.uniform(-.1, .06) - (.1 if f == "dos" else 0))
    for x in range(1, 8, 3):
        s.px("chapeau", "face", x, 1, "cfe3c4")
        s.px("chapeau", "droite", x, 1, "cfe3c4")
        s.px("chapeau", "gauche", x, 1, "cfe3c4")
    for x in range(2, 6):
        for y in range(2, 6):
            s.px("chapeau", "dos", x, y, chv, s.r.uniform(-.2, .05) - .1)
    s.plat("corps", robe)
    s.plat("jambe_d", robe, pli=.2)
    s.plat("jambe_g", robe, pli=.2)
    for j in ("jambe_d", "jambe_g"):
        s.plat(j, "3d2a20", 10, 11)
        s.plat(j, robe, 0, 9)
    for b in ("bras_d", "bras_g"):
        s.plat(b, peau)
        s.plat(b, "efe6d2", 0, 5)
        s.plat(b, "d8ccb0", 5, 5)
    s.carte("corps", "face", 0, 0, ["..peep..", ".eeeeee."], {"p": peau, "e": "efe6d2"})
    for y in range(3, 12):
        for x in range(1, 7):
            s.px("veste", "face", x, y, tab, s.r.uniform(-.06, .04) - .01 * y)
    for x in (1, 6):
        for y in range(3):
            s.px("veste", "face", x, y, tab, -.08)
    for f in ("droite", "gauche", "dos"):
        for x in range(8 if f == "dos" else 4):
            s.px("veste", f, x, 7, tab, -.12)
    for j, xs in (("botte_d", range(1, 4)), ("botte_g", range(0, 3))):
        for y in range(0, 6):
            for x in xs:
                s.px(j, "face", x, y, tab, s.r.uniform(-.07, .03) - .1 - .015 * y)
    s.carte("veste", "face", 2, 8, ["pppp", "p..p"], {"p": "c4b595"})
    return s


def lysa():
    s, peau, tun, cuir, chv = Peau("lysa", True), "f0c19c", "4e7a45", "6d4529", "a5522b"
    s.plat("tete", peau)
    s.cheveux(chv, 7, 8)
    s.carte("tete", "face", 0, 0, ["hhhhhhhh", "hhhhhhsh", "hhsssssh", "hbbssbbh", "hwgssgwh", "hssssssh", "ssssosss", "ssssssss"],
            {"h": chv, "s": peau, "b": "7c3a1d", "w": "fbf6ec", "g": "3c7f4c", "o": "c2685a"})
    s.px("tete", "face", 4, 6, "c2685a")
    s.px("tete", "face", 2, 5, "d99b76")
    s.px("tete", "face", 5, 5, "d99b76")
    s.plat("chapeau", chv, faces=("dessus",), grain=.14)
    for x in range(8):
        for f in ("face", "droite", "gauche", "dos"):
            s.px("chapeau", f, x, 0, chv, s.r.uniform(-.1, .14))
        s.px("chapeau", "dos", x, 1, chv, s.r.uniform(-.1, .1))
    for x in range(8):                                                # bandeau
        for f in ("droite", "gauche", "dos"):
            s.px("chapeau", f, x, 2, "2f5a35", -.05)
    s.plat("corps", tun)
    s.carte("corps", "face", 0, 0, ["..ssss..", "...ss..."], {"s": peau})
    s.ceinture(cuir, "d8b45a", 8)
    for i in range(8):                                                # bandouliere du carquois
        s.px("corps", "face", 7 - i, i, cuir, .06)
        s.px("corps", "dos", 7 - i, 7 - i, cuir, .06)
    for y in range(0, 9):                                             # tresse, puis carquois dans le dos
        for x in (3, 4):
            s.px("veste", "dos", x, y, chv, (.12 if (x + y) % 2 else -.14))
    s.px("veste", "dos", 3, 8, "2f5a35")
    s.px("veste", "dos", 4, 8, "2f5a35")
    for y in range(1, 10):
        for x in (6, 7):
            s.px("veste", "dos", x, y, cuir, s.r.uniform(-.1, .08))
    s.px("veste", "dos", 6, 0, "e9e2cf")
    s.px("veste", "dos", 7, 0, "c94f3d")
    s.plat("veste", tun, 9, 11, pli=.25)
    for b in ("bras_d", "bras_g"):
        s.plat(b, "e6dcc2")
        s.plat(b, tun, 0, 2)
        s.plat(b, cuir, 6, 9)
    s.mains(peau)
    for j in ("jambe_d", "jambe_g"):
        s.plat(j, "5a4a3a")
        s.plat(j, cuir, 6, 11)
        s.plat(j, "8a5c38", 6, 6)
        s.plat(j, "4a2f1c", faces=("dessous",))
    return s


def aldric():
    s, peau, man, chv = Peau("aldric"), "d9a583", "3d5068", "c9c5bb"
    s.plat("tete", peau)
    s.cheveux(chv, 6, 7)
    s.carte("tete", "face", 0, 0, ["hhhhhhhh", "hsshsssh", "ssssssss", "shhsshhs", "swbssbws", "ssssssss", "dddddddd", "ddduuddd"],
            {"h": chv, "s": peau, "w": "f1ebdf", "b": "40618a", "d": chv, "u": "8d5a4a"})
    for y in range(2, 6):                                             # cicatrice sur l'oeil gauche
        s.px("tete", "face", 6, y, "b56f5c") if y != 4 else None
    for f in ("droite", "gauche"):                                    # barbe pleine
        for x in range(3, 8):
            for y in (6, 7):
                s.px("tete", f, x if f == "droite" else 7 - x, y, chv, s.r.uniform(-.15, .05))
    for x in range(1, 7):
        for y in (6, 7):
            if not (y == 6 and x in (3, 4)):
                s.px("chapeau", "face", x, y, chv, s.r.uniform(-.12, .1))
    for x in range(2, 6):
        s.px("veste", "face", x, 0, chv, -.05)
    s.px("veste", "face", 3, 1, chv, -.1)
    s.px("veste", "face", 4, 1, chv, -.1)
    s.plat("corps", "8a7a5e")
    for f in ("droite", "gauche", "dos"):
        s.plat("corps", man, faces=(f,))
    for y in range(12):
        for x in (0, 1, 6, 7):
            s.px("corps", "face", x, y, man, s.r.uniform(-.06, .06) - .008 * y)
        s.px("corps", "face", 2, y, "c79b4a", -.05)
        s.px("corps", "face", 5, y, "c79b4a", -.05)
    s.ceinture("4a3020", "d8b45a", 8)
    s.plat("veste", "8d8577", 0, 1, faces=("droite", "gauche", "dos"), grain=.16)      # col de fourrure
    for x in (0, 1, 6, 7):
        for y in (0, 1):
            s.px("veste", "face", x, y, "8d8577", s.r.uniform(-.16, .1))
    for b in ("bras_d", "bras_g"):
        s.plat(b, man)
        s.plat(b, "2c7a58", 8, 9)
    s.mains(peau)
    s.plat("manche_d", "8d8577", 0, 1, grain=.16)
    s.plat("manche_g", "8d8577", 0, 1, grain=.16)
    s.plat("jambe_g", "4b4238")
    s.plat("jambe_g", "33251b", 6, 11)
    s.plat("botte_g", "4a3626", 6, 6)
    s.plat("jambe_d", "4b4238", 0, 4)                                 # la jambe de bois
    s.plat("jambe_d", "33251b", 4, 5)
    s.plat("jambe_d", "a9783f", 6, 11, grain=.12)
    for f in ("droite", "face", "gauche", "dos"):
        for y in range(6, 12):
            s.px("jambe_d", f, 1 + (y % 2), y, "7c5328")
    s.plat("jambe_d", "6d6a66", 10, 10)
    return s


def tobin():
    s, peau, gil, chv = Peau("tobin"), "eab691", "d1892f", "5b3a22"
    s.plat("tete", peau)
    s.cheveux(chv, 5, 6)
    s.carte("tete", "face", 0, 0, ["hhhhhhhh", "hhshhshh", "ssssssss", "sbbssbbs", "swnssnws", "sfssssfs", "sswwwwss", "ssssssss"],
            {"h": chv, "s": peau, "b": "4a2d18", "w": "fbf6ec", "n": "4b3220", "f": "d98f6c"})
    for f in ("dessus", "face", "droite", "gauche", "dos"):           # boucles
        for x in range(8):
            for y in range(8 if f == "dessus" else 2 if f == "face" else 4):
                if s.r.random() < (.75 if y < 1 or f == "dessus" else .45):
                    s.px("chapeau", f, x, y, chv, s.r.uniform(-.1, .2))
    s.plat("corps", "efe3c8")
    for f in ("droite", "gauche", "dos"):
        s.plat("corps", gil, faces=(f,))
    for y in range(12):
        for x in (0, 1, 6, 7):
            s.px("corps", "face", x, y, gil, s.r.uniform(-.06, .06) - .01 * y)
    s.ceinture("5a3a24", "d8b45a", 9)
    s.px("corps", "face", 6, 9, "8c5a30", .1)
    s.px("corps", "face", 6, 10, "8c5a30", .02)
    s.px("corps", "face", 5, 10, "e3c04f", .1)
    s.plat("veste", "a83b34", 0, 1, grain=.1)                         # echarpe
    for y in range(2, 6):
        s.px("veste", "face", 5, y, "a83b34", -.03 * y)
        s.px("veste", "face", 6, y, "a83b34", -.05 - .03 * y)
    s.px("veste", "face", 5, 6, "e6c56a")
    s.px("veste", "face", 6, 6, "e6c56a")
    for x in range(1, 7):                                             # sac a dos, couverture roulee
        for y in range(2, 11):
            s.px("veste", "dos", x, y, "8b6238" if y > 3 else "3f7d5c", s.r.uniform(-.1, .06) - (.18 if x in (1, 6) or y == 10 else 0))
    for x in (2, 5):
        for y in range(4, 9):
            s.px("veste", "dos", x, y, "5a3a24")
        s.px("veste", "dos", x, 7, "d8b45a")
    for b in ("bras_d", "bras_g"):
        s.plat(b, "efe3c8")
        s.plat(b, "c9b98f", 8, 9)
    s.mains(peau)
    for j in ("jambe_d", "jambe_g"):
        s.plat(j, "57606b")
        s.plat(j, "6d4529", 8, 11)
    s.px("jambe_g", "face", 1, 4, "7f8a63")
    s.px("jambe_g", "face", 2, 4, "7f8a63")
    s.px("jambe_g", "face", 2, 5, "7f8a63")
    return s


def bram():
    s, peau, tab, chv = Peau("bram"), "c98d68", "5b3b28", "3b2417"
    s.plat("tete", peau)
    s.cheveux(chv, 4, 6)
    s.carte("tete", "face", 0, 0, ["shhhhhhs", "ssssssss", "sssssuss", "bbbssbbb", "swnssnws", "sssassss", "mmmmmmmm", "mmsoosmm"],
            {"h": chv, "s": peau, "b": chv, "w": "f1e9da", "n": "2e2118", "u": "7d5a48", "a": "b67a58", "m": chv, "o": "8c4a3c"})
    s.carte("chapeau", "face", 0, 5, ["..mmmm..", "mmmmmmmm", "mm....mm"], {"m": "4a2e1c"}, .1)          # la moustache, en relief
    s.px("chapeau", "droite", 7, 6, "4a2e1c")
    s.px("chapeau", "gauche", 0, 6, "4a2e1c")
    s.plat("corps", "8d8478")
    s.carte("corps", "face", 2, 0, ["ssss", ".ss."], {"s": peau})
    for y in range(2, 12):                                            # tablier brule
        for x in range(8):
            if y > 3 or 1 < x < 6:
                s.px("veste", "face", x, y, tab, s.r.uniform(-.12, .06))
    for x, y in ((1, 9), (2, 9), (2, 10), (5, 6), (6, 6), (6, 7), (4, 11), (0, 5)):
        s.px("veste", "face", x, y, "1e1613")
    for x, y in ((2, 8), (3, 10), (5, 7), (6, 5)):
        s.px("veste", "face", x, y, "a4542a")
    for f in ("droite", "gauche", "dos"):
        for x in range(8 if f == "dos" else 4):
            s.px("veste", f, x, 7, tab)
    for y in range(8):
        s.px("veste", "dos", min(7, y), y, tab)
        s.px("veste", "dos", 7 - min(7, y), y, tab)
    for b in ("bras_d", "bras_g"):
        s.plat(b, peau)
        s.plat(b, "8d8478", 0, 2)
        s.plat(b, "4a3020", 8, 11)
        s.plat(b, "4a3020", faces=("dessous",))
        for _ in range(9):
            f = s.r.choice(["face", "droite", "gauche", "dos"])
            s.px(b, f, s.r.randrange(4), s.r.randrange(3, 8), "7a5340")
    s.plat("manche_d", "6d4529", 8, 9)
    s.plat("manche_g", "6d4529", 8, 9)
    for j in ("jambe_d", "jambe_g"):
        s.plat(j, "4a4744")
        s.plat(j, "2c211b", 8, 11)
    for j, xs in (("botte_d", range(0, 4)), ("botte_g", range(0, 4))):
        for y in range(0, 5):
            for x in xs:
                s.px(j, "face", x, y, tab, s.r.uniform(-.14, .04) - .08)
    return s


def garreth():
    s, peau, fer, tab = Peau("garreth"), "f0c4a2", "9aa1a6", "2c7a58"
    s.plat("tete", peau)
    s.cheveux("c08a45", 5, 7)
    s.carte("tete", "face", 0, 0, ["hhhhhhhh", "hhshhshh", "sbssssbs", "ssbssbss", "swnssnws", "sfssssfs", "sssoosss", "ssssssss"],
            {"h": "c08a45", "s": peau, "b": "9c6c33", "w": "ffffff", "n": "4a6a8a", "f": "f0a98c", "o": "a9604e"})
    s.plat("chapeau", fer, 0, 1, grain=.1)                            # casque un peu grand
    s.plat("chapeau", fer, faces=("dessus",), grain=.1)
    for f in ("droite", "gauche", "dos"):
        s.plat("chapeau", fer, 0, 4, faces=(f,), grain=.1)
        for x in range(8):
            s.px("chapeau", f, x, 2, "70777c")
    for x in range(8):
        s.px("chapeau", "face", x, 1, "70777c", .05)
        s.px("chapeau", "dessus", 3, x, "c9ced1")
        s.px("chapeau", "dessus", 4, x, "c9ced1")
    for y in (2, 3, 4, 5):
        s.px("chapeau", "face", 0, y, fer, -.1)
        s.px("chapeau", "face", 7, y, fer, -.1)
    s.px("chapeau", "face", 3, 2, fer)
    s.px("chapeau", "face", 4, 2, fer, -.1)
    s.plat("corps", "767d82")
    for f, (_, _, l, h) in s.faces("corps").items():                  # mailles
        for x in range(l):
            for y in range(h):
                if (x + y) % 2:
                    s.px("corps", f, x, y, "8f969b", -.05 if f != "face" else .03)
    for f in ("face", "dos"):                                         # tabard de jade, glyphe du village
        for y in range(12):
            for x in range(1, 7):
                s.px("veste", f, x, y, tab, s.r.uniform(-.08, .05) - .012 * y)
    s.carte("veste", "face", 2, 2, [".gg.", "g..g", "gggg", "g..g", ".gg."], {"g": "dfe8cf"})
    s.plat("veste", "5a3a24", 9, 9, pli=0)
    s.px("veste", "face", 3, 9, "d8b45a")
    s.px("veste", "face", 4, 9, "d8b45a")
    for b, m in (("bras_d", "manche_d"), ("bras_g", "manche_g")):
        s.plat(b, "767d82")
        s.plat(b, "6d4529", 7, 9)
        s.plat(m, fer, 0, 3, grain=.1)
        s.plat(m, "70777c", 3, 3)
    s.mains(peau)
    for j in ("jambe_d", "jambe_g"):
        s.plat(j, "6b5c47")
        s.plat(j, "4a3626", 7, 11)
    for j, xs in (("botte_d", range(1, 4)), ("botte_g", range(0, 3))):
        for y in range(0, 4):
            for x in xs:
                s.px(j, "face", x, y, tab, s.r.uniform(-.1, .03) - .12)
                s.px(j, "dos", x, y, tab, s.r.uniform(-.1, .03) - .16)
    return s


PERSONNAGES = (hilda, lysa, aldric, tobin, bram, garreth)


def portrait(s):
    """Buste vu de face, tire de la peau : tete, epaules, et le relief du deuxieme calque."""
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


def tete(s):
    """Le visage seul, pour le journal et le wiki."""
    b = s.im.crop((8, 8, 16, 16))
    b.alpha_composite(s.im.crop((40, 8, 48, 16)))
    return b.resize((32, 32), Image.NEAREST)


if __name__ == "__main__":
    PACK.mkdir(parents=True, exist_ok=True)
    for f in PERSONNAGES:
        s = f()
        s.im.save(PACK / f"{s.nom}.png")
        portrait(s).save(PAGES / f"p-{s.nom}.png")
        tete(s).save(PAGES / f"t-{s.nom}.png")
    print(len(PERSONNAGES), "peaux, portraits et visages")
