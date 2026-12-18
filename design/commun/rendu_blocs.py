"""Vue 3D d'un ensemble de blocs, dessinee avec les vrais modeles et textures du client Minecraft 1.21.11.

Le client est lu dans ~/.cache/sao-assets/client-1.21.11.jar ; aucun de ses fichiers n'est copie dans le depot.
Monde : {(x, y, z): "nom[cle=valeur,...]"}. x vers l'est, y vers le haut, z vers le sud.
"""
import json
import math
import re
import zipfile
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

JAR = zipfile.ZipFile(Path.home() / ".cache/sao-assets/client-1.21.11.jar")
NOMS = set(JAR.namelist())
FACES = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
OMBRE = {"down": .5, "up": 1., "north": .8, "south": .8, "west": .62, "east": .62}
NON_PLEINS = re.compile(r"^water$|^lava$|^ice$|stairs|slab|wall|fence|chest|lantern|candle|flower|grass$|bush|fern|roots|vine|lichen|torch|petals|carpet|"
                        r"pointed_dripstone|poppy|dandelion|daisy|cornflower|tulip|bluet|orchid|allium|sapling|^(red|brown)_mushroom$|cactus|"
                        r"campfire|lectern|litter|wildflowers|cluster|bud|head|sign|button|lever|eyeblossom|wheat|farmland|path")


def decouper(etat):
    m = re.match(r"([a-z_]+)(?:\[(.*)\])?$", etat)
    return m[1], dict(p.split("=") for p in m[2].split(",")) if m[2] else {}


def plein(etat):
    return bool(etat) and not NON_PLEINS.search(decouper(etat)[0])


def lire(chemin):
    return json.loads(JAR.read(f"assets/minecraft/{chemin}.json"))


@lru_cache(None)
def modele(nom):
    d = lire("models/" + nom.split(":")[-1])
    if "parent" in d and not d["parent"].endswith(("builtin/generated", "builtin/entity")):
        p = modele(d["parent"])
        return {"textures": {**p["textures"], **d.get("textures", {})}, "elements": d.get("elements", p["elements"])}
    return {"textures": d.get("textures", {}), "elements": d.get("elements", [])}


@lru_cache(None)
def texture(nom):
    im = Image.open(JAR.open(f"assets/minecraft/textures/{nom.split(':')[-1]}.png")).convert("RGBA")
    return im if "entity/" in nom else im.crop((0, 0, im.width, im.width))


def convient(cond, props):
    if "OR" in cond:
        return any(convient(c, props) for c in cond["OR"])
    if "AND" in cond:
        return all(convient(c, props) for c in cond["AND"])
    return all(props.get(k, "false") in str(v).lower().split("|") for k, v in cond.items())


def coffre():
    """Le coffre n'a pas de modele de bloc : ses deux boites, avec la texture de l'entite (64 x 64)."""
    def boite(u, v, l, h, p, de, vers):
        k = 16 / 64
        f = {"up": (u + p + l, v, l, p), "south": (u + p, v + p, l, h), "east": (u, v + p, p, h), "west": (u + p + l, v + p, p, h),
             "north": (u + 2 * p + l, v + p, l, h)}
        return {"from": de, "to": vers, "faces": {n: {"uv": [a * k, (b + (d if n != "up" else 0)) * k, (a + c) * k, (b + (0 if n != "up" else d)) * k],
                                                       "texture": "#c"} for n, (a, b, c, d) in f.items()}}
    return {"textures": {"c": "entity/chest/normal"},
            "elements": [boite(0, 19, 14, 10, 14, [1, 0, 1], [15, 10, 15]), boite(0, 0, 14, 5, 14, [1, 9, 1], [15, 14, 15]),
                         boite(0, 0, 2, 4, 1, [7, 7, 15], [9, 11, 16])]}


@lru_cache(None)
def pieces(etat):
    """[(modele, rotation x, rotation y)] d'un etat de bloc."""
    nom, props = decouper(etat)
    if nom in ("water", "lava"):        # pas de modele de bloc non plus ; niveau = hauteur en seiziemes
        h = int(props.get("niveau", 14))
        return [({"textures": {"f": f"block/{nom}_still"}, "elements": [{"from": [0, 0, 0], "to": [16, h, 16], "shade": False, "faces": {
            f: {"texture": "#f", "uv": [0, 0, 16, 16 if f == "up" else h], "tintindex": 0} for f in ("up", "south", "east", "north", "west")}}]}, 0, 0)]
    if nom == "chest":
        return [(coffre(), 0, {"south": 0, "west": 90, "north": 180, "east": 270}[props.get("facing", "south")])]
    d = lire("blockstates/" + nom)
    if "multipart" in d:
        if nom.endswith(("mushroom_block", "mushroom_stem")):
            props = {**dict.fromkeys(FACES, "true"), **props}
        v = [p["apply"] for p in d["multipart"] if "when" not in p or convient(p["when"], props)]
    else:
        possibles = [(c, a) for c, a in d["variants"].items()
                     if all(props.get(*kv.split("=")[:1], kv.split("=")[1]) == kv.split("=")[1] for kv in c.split(",") if kv)]
        # une propriete absente de l'etat demande prend la premiere valeur, sauf les valeurs par defaut courantes
        defaut = {"half": "bottom", "shape": "straight", "type": "bottom", "lit": "false", "snowy": "false", "axis": "y", "waterlogged": "false",
                  "hanging": "false", "thickness": "tip", "vertical_direction": "down", "facing": "north", "candles": "1", "flower_amount": "4",
                  "segment_amount": "4", "tip": "false", "berries": "false", "age": "0", "moisture": "0", "has_book": "false", "signal_fire": "false"}
        possibles.sort(key=lambda ca: -sum(defaut.get(kv.split("=")[0]) == kv.split("=")[1] for kv in ca[0].split(",") if kv))
        v = [possibles[0][1]]
    v = [a[0] if isinstance(a, list) else a for a in v]
    return [(modele(a["model"]), a.get("x", 0), a.get("y", 0)) for a in v]


def tourner(p, axe, deg, o=(8, 8, 8)):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = (p[i] - o[i] for i in range(3))
    if axe == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axe == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return x + o[0], y + o[1], z + o[2]


def coins(de, vers, face):
    """Coins haut gauche, haut droit, bas gauche de la face, vus de l'exterieur."""
    x0, y0, z0 = de
    x1, y1, z1 = vers
    return {"up": ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)), "down": ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0)),
            "south": ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)), "north": ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)),
            "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)), "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0))}[face]


def uv_defaut(de, vers, face):
    x0, y0, z0 = de
    x1, y1, z1 = vers
    return {"up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0], "south": [x0, 16 - y1, x1, 16 - y0],
            "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0]}[face]


class Vue:
    def __init__(self, monde, teintes, lacet=45, tangage=32, px=64, soleil=(-.45, 1., .75)):
        self.m, self.teintes, self.px = monde, teintes, px
        a, t = math.radians(lacet), math.radians(tangage)
        self.avant = (math.sin(a) * math.cos(t), math.sin(t), math.cos(a) * math.cos(t))      # vers la camera
        self.droite = (math.cos(a), 0, -math.sin(a))
        self.haut = (-math.sin(a) * math.sin(t), math.cos(t), -math.cos(a) * math.sin(t))
        n = math.sqrt(sum(c * c for c in soleil))
        self.soleil = tuple(c / n for c in soleil)
        self.cache = {}

    def ecran(self, p):
        return sum(a * b for a, b in zip(p, self.droite)) * self.px, -sum(a * b for a, b in zip(p, self.haut)) * self.px

    def profondeur(self, p):
        return sum(a * b for a, b in zip(p, self.avant))

    def a_l_ombre(self, p):
        for i in range(1, 30):
            q = tuple(math.floor(p[k] + self.soleil[k] * i * .5) for k in range(3))
            if plein(self.m.get(q)):
                return True
        return False

    def coins_ao(self, pos, face):
        """Assombrissement des coins d'une face de bloc plein : haut gauche, haut droit, bas gauche, bas droit."""
        n = FACES[face]
        hg, hd, bg = (tuple(c / 16 for c in q) for q in coins((0, 0, 0), (16, 16, 16), face))
        u, v = (tuple(hd[i] - hg[i] for i in range(3)), tuple(bg[i] - hg[i] for i in range(3)))
        r = []
        for sv in (-1, 1):
            for su in (-1, 1):
                f = lambda a, b: plein(self.m.get(tuple(int(pos[i] + n[i] + a * u[i] + b * v[i]) for i in range(3))))
                c1, c2, d = f(su, 0), f(0, sv), f(su, sv)
                r.append(1 - .16 * (3 if c1 and c2 else c1 + c2 + d))
        return tuple(r)

    def sprite(self, etat, ombres):
        cle = etat, ombres
        if cle in self.cache:
            return self.cache[cle]
        ombres = dict(ombres)
        nom, _ = decouper(etat)
        quads = []
        for mod, rx, ry in pieces(etat):
            tex = mod["textures"]
            for e in mod["elements"]:
                for face, f in e["faces"].items():
                    q = list(coins(e["from"], e["to"], face))
                    n = FACES[face]
                    bout = tuple(8 + c for c in n)
                    if "rotation" in e and "angle" in e["rotation"]:
                        r = e["rotation"]
                        q = [tourner(p, r["axis"], r["angle"], r["origin"]) for p in q]
                        bout = tourner(bout, r["axis"], r["angle"])
                    for axe, deg in (("x", -rx), ("y", -ry)):
                        q = [tourner(p, axe, deg) for p in q]
                        bout = tourner(bout, axe, deg)
                    normale = tuple(b - 8 for b in bout)
                    if self.profondeur(normale) <= 1e-6:
                        continue
                    ref = f["texture"]
                    while ref.startswith("#"):
                        ref = tex[ref[1:]]
                    im = texture(ref)
                    k = im.width / 16
                    uv = f.get("uv") or uv_defaut(e["from"], e["to"], face)
                    u0, v0, u1, v1 = uv
                    t = im.crop([round(min(u0, u1) * k), round(min(v0, v1) * k), max(round(max(u0, u1) * k), round(min(u0, u1) * k) + 1),
                                 max(round(max(v0, v1) * k), round(min(v0, v1) * k) + 1)])
                    if u0 > u1:
                        t = t.transpose(Image.FLIP_LEFT_RIGHT)
                    if v0 > v1:
                        t = t.transpose(Image.FLIP_TOP_BOTTOM)
                    if f.get("rotation"):
                        t = t.rotate(-f["rotation"], expand=True)
                    vers = max(FACES, key=lambda g: sum(a * b for a, b in zip(FACES[g], normale)))
                    lum = OMBRE[vers] if e.get("shade", True) else .95
                    o = ombres.get(vers, ombres.get("*", (1., None)))
                    lum *= o[0]
                    teinte = self.teintes(nom) if "tintindex" in f else (255, 255, 255)
                    t = ImageChops.multiply(t, Image.new("RGBA", t.size, tuple(round(c * lum) for c in teinte) + (255,)))
                    if o[1]:
                        g = Image.new("L", (2, 2))
                        g.putdata([round(255 * c) for c in o[1]])
                        g = g.resize(t.size, Image.BILINEAR)
                        t = ImageChops.multiply(t, Image.merge("RGBA", (g, g, g, Image.new("L", t.size, 255))))
                    milieu = [(q[1][i] + q[2][i]) / 2 / 16 for i in range(3)]
                    quads.append((self.profondeur(milieu) + (.001 if "overlay" in ref else 0), [tuple(c / 16 for c in p) for p in q], t))
        quads.sort(key=lambda x: x[0])
        cote = int(self.px * 2.2)
        im = Image.new("RGBA", (cote, cote))
        ox, oy = self.ecran((.5, .5, .5))
        for _, q, t in quads:
            (ax, ay), (bx, by), (cx, cy) = ((x - ox + cote / 2, y - oy + cote / 2) for x, y in map(self.ecran, q))
            ux, uy, vx, vy = (bx - ax) / t.width, (by - ay) / t.width, (cx - ax) / t.height, (cy - ay) / t.height
            det = ux * vy - uy * vx
            if abs(det) < 1e-9:
                continue
            ia, ib, ic, id_ = vy / det, -vx / det, -uy / det, ux / det
            xs, ys = [ax, bx, cx, bx + cx - ax], [ay, by, cy, by + cy - ay]
            x0, y0 = max(0, math.floor(min(xs)) - 1), max(0, math.floor(min(ys)) - 1)
            x1, y1 = min(cote, math.ceil(max(xs)) + 1), min(cote, math.ceil(max(ys)) + 1)
            # bord etire d'un pixel : sans lui, un filet de fond apparait entre deux faces voisines
            g = Image.new("RGBA", (t.width + 2, t.height + 2))
            g.paste(t, (1, 1))
            if t.getextrema()[3][0] == 255:
                g = t.resize((t.width + 2, t.height + 2), Image.NEAREST)
                g.paste(t, (1, 1))
            tx, ty = x0 + .5 - ax, y0 + .5 - ay
            morceau = g.transform((x1 - x0, y1 - y0), Image.AFFINE,
                                  (ia, ib, ia * tx + ib * ty + 1 - ia * .5 - ib * .5, ic, id_, ic * tx + id_ * ty + 1 - ic * .5 - id_ * .5), Image.NEAREST)
            masque = Image.new("L", morceau.size, 0)
            o = 1.1
            mx, my = sum(xs) / 4, sum(ys) / 4
            poly = [(xs[i] - x0 + (o if xs[i] > mx else -o), ys[i] - y0 + (o if ys[i] > my else -o)) for i in (0, 1, 3, 2)]
            ImageDraw.Draw(masque).polygon(poly, fill=255)
            morceau.putalpha(ImageChops.multiply(morceau.getchannel("A"), masque))
            im.alpha_composite(morceau, (x0, y0))
        self.cache[cle] = im
        return im

    def image(self, marge=40):
        poses = []
        for p, etat in self.m.items():
            if all(plein(self.m.get(tuple(p[i] + d[i] for i in range(3)))) for d in FACES.values()):
                continue
            omb = []
            if plein(etat):
                for face, n in FACES.items():
                    if self.profondeur(n) <= 0 or plein(self.m.get(tuple(p[i] + n[i] for i in range(3)))):
                        continue
                    centre = tuple(p[i] + .5 + n[i] * .52 for i in range(3))
                    dos = sum(n[i] * self.soleil[i] for i in range(3)) <= 0
                    omb.append((face, (.70 if dos or self.a_l_ombre(centre) else 1., self.coins_ao(p, face))))
            else:
                omb.append(("*", (.74 if self.a_l_ombre(tuple(c + .5 for c in p)) else 1., None)))
            poses.append((self.profondeur(p), p, self.sprite(etat, tuple(omb))))
        poses.sort(key=lambda x: x[0])
        pts = [self.ecran(tuple(c + .5 for c in p)) for _, p, _ in poses]
        x0, x1 = min(x for x, _ in pts), max(x for x, _ in pts)
        y0, y1 = min(y for _, y in pts), max(y for _, y in pts)
        m = self.px + marge
        im = Image.new("RGBA", (int(x1 - x0 + 2 * m), int(y1 - y0 + 2 * m)))
        for (_, _, s), (x, y) in zip(poses, pts):
            gx, gy = round(x - x0 + m - s.width / 2), round(y - y0 + m - s.height / 2)
            im.alpha_composite(s, (max(0, gx), max(0, gy)), (max(0, -gx), max(0, -gy)))
        self.repere = lambda p: (self.ecran(p)[0] - x0 + m, self.ecran(p)[1] - y0 + m)
        return im
