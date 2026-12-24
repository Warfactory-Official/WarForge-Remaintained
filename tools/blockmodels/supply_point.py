#!/usr/bin/env python3
"""Claim block models: JSON elements + one painted atlas per model.

usage: supply_point.py <vanilla textures dir>
"""
import json
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

VANILLA = Path(sys.argv[1])
OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/warforge"
ATLAS = 256


def ramp_from(name):
    """5 shades, dark -> light, sampled from a vanilla texture"""
    px = np.array(Image.open(VANILLA / f"block/{name}.png").convert("RGB"), float)[:16].reshape(-1, 3)
    px = px[np.argsort(px @ (.3, .6, .1))]
    return [px[int(q * (len(px) - 1))] for q in (.03, .2, .5, .8, .97)]


def ramp(*hexes):
    return [np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float) for h in hexes]


R = dict(
    wood=ramp_from("spruce_planks"), dwood=ramp_from("dark_oak_planks"),
    olive=ramp("2b3320", "3b4528", "4b5732", "5d6a3d", "73804c"),
    canvas=ramp("343a25", "454d30", "545d3a", "646d45", "778052"),
    sack=ramp("6e5c3c", "8d7a52", "a8946a", "bca87c", "cfbd92"),
    steel=ramp("1c1d21", "2b2d33", "3a3d45", "4d515b", "6b707c"),
    red=ramp("5c1c1a", "7d2723", "a0322b", "b9433a", "d2604f"),
    yellow=ramp("8a5f1c", "b5832a", "daa53c", "efc455", "fbe083"),
    brass=ramp("6b4a22", "95692f", "bd8a40", "dbab58", "f3d07e"),
    paper=ramp("8c7a58", "b5a47c", "d3c39a", "e3d6b0", "f0e6c8"),
    white=ramp("8f8c86", "b4b0a8", "d5d1c8", "e8e5de", "f8f6f0"),
)


def clumps(img, col, rng, share=.16):
    """short horizontal runs one shade off the base, never isolated speckle"""
    h, w = img.shape[:2]
    for _ in range(int(w * h * share / 2.5)):
        x, y, n = rng.integers(w), rng.integers(h), rng.integers(2, 4)
        img[y, x:x + n] = col[1] if rng.random() < .5 else col[3]


def bevel(img, col):
    if min(img.shape[:2]) < 3:
        return
    img[0] = col[3]
    img[1:, 0] = col[3]
    img[-1] = col[0]
    img[1:, -1] = col[1]


def base(col, w, h, rng, share=.16):
    img = np.empty((h, w, 3))
    img[:] = col[2]
    clumps(img, col, rng, share)
    return img


def stencil(img, x, y, col, rows=(("111.11.1", 0), ("1.11.111", 2))):
    """illegible crate lettering"""
    h, w = img.shape[:2]
    for bits, dy in rows:
        for i, bit in enumerate(bits):
            if bit == "1" and 0 <= x + i < w - 1 and 0 <= y + dy < h - 1:
                img[y + dy, x + i] = col


def planks(col, w, h, rng, step, nails=False):
    img = base(col, w, h, rng, .22)
    for y in range(step - 1, h, step):
        img[y] = col[0]
        if y + 1 < h:
            img[y + 1] = col[3]
    for band in range(0, h, step):
        x = int(rng.integers(3, max(4, w - 3)))
        img[band:band + step - 1, x:x + 1] = col[0]
        if nails and w > 6:
            for nx in (1, w - 2):
                img[min(h - 1, band + 1), nx] = R["steel"][3]
    return img


def paint(kind, w, h, rng):
    W = R["wood"]
    if kind in ("crate", "crate_mark", "crate_top"):
        img = planks(W, w, h, rng, 3)
        if min(w, h) >= 6:
            d = R["dwood"]
            for s in (slice(0, 2), slice(-2, None)):
                img[s] = d[2]
                img[:, s] = d[2]
            img[0], img[:, 0] = d[3], d[3]
            img[-1], img[:, -1] = d[0], d[1]
            img[1, 2:-2], img[-2, 2:-2] = d[1], d[3]
            for y in (0, h - 1):
                for x in (0, w - 1):
                    img[y, x] = R["steel"][2]
            for y in (1, h - 2):
                for x in (1, w - 2):
                    img[y, x] = R["steel"][4]
            if kind == "crate_mark":
                img[h // 2 - 2:h // 2 + 2, 2:-2] = W[3]
                stencil(img, (w - 8) // 2 + 1, h // 2 - 1, d[0], (("11.1.11", 0), ("1.111.1", 2)))
        return img
    if kind == "deck":
        return planks(R["dwood"], w, h, rng, 4, nails=True)
    if kind.startswith("ammo"):
        o = R["olive"]
        img = base(o, w, h, rng, .08)
        bevel(img, o)
        if kind == "ammo_top":
            if w >= 5 and h >= 3:
                img[h // 2, 2:-2] = R["steel"][1]
                img[h // 2 - 1, 2:-2] = R["steel"][4]
        elif h >= 4:
            img[1] = o[0]
            img[2, 1:-1] = o[3]
            if kind == "ammo_front":
                stencil(img, 1, h - 3, R["yellow"][2], (("111.11.11.1", 0),))
                img[1:3, w // 2 - 1:w // 2 + 1] = R["steel"][4]
                img[2, w // 2 - 1:w // 2 + 1] = R["steel"][2]
            elif w >= 4:
                img[h - 2, 1:-1] = o[1]
        return img
    if kind.startswith("can"):
        o = R["red" if kind.endswith("red") else "olive"]
        img = base(o, w, h, rng, .06)
        bevel(img, o)
        if w >= 6 and h >= 8:
            span = h - 5
            for i in range(span):
                a = 1 + round(i * (w - 3) / (span - 1))
                for x in (a, w - 1 - a):
                    img[2 + i, x] = o[1]
                    img[3 + i, x] = o[3]
        elif h >= 7:
            img[2:-2, w // 2] = o[1]
            img[2:-2, w // 2 + 1:w // 2 + 2] = o[3]
        return img
    if kind.startswith("sack"):
        s = R["sack"]
        img = base(s, w, h, rng, .08)
        if kind == "sack_top":
            img[0], img[-1] = s[1], s[1]
            img[:, 0], img[:, -1] = s[1], s[1]
            if w > h:
                img[h // 2, 2:-2] = s[1]
            else:
                img[2:-2, w // 2] = s[1]
        else:
            img[0] = s[3]
            img[-1] = s[1]
            img[:, 0], img[:, -1] = s[1], s[1]
            if kind == "sack_end" and w >= 4 and h >= 3:
                img[1, w // 2 - 1:w // 2 + 1] = s[0]
        for y in (0, h - 1):
            img[y, 0], img[y, -1] = s[0], s[0]
        return img
    if kind.startswith("radio"):
        o = R["olive"]
        img = base(o, w, h, rng, .06)
        bevel(img, o)
        if kind == "radio_front" and w >= 9 and h >= 6:
            s = R["steel"]
            img[1:h - 1, 1:w // 2] = s[1]
            for y in range(2, h - 1, 2):
                img[y, 2:w // 2 - 1] = s[3]
            img[1:3, w // 2 + 1:w - 1] = R["yellow"][3]
            img[1, w // 2 + 1:w - 1] = R["yellow"][4]
            img[1:3, w - 3] = R["red"][2]
            for x in range(w // 2 + 1, w - 2, 3):
                img[h - 3:h - 1, x:x + 2] = s[2]
                img[h - 3, x] = s[4]
        elif kind == "radio_side":
            for y in range(2, h - 2, 2):
                img[y, 1:-1] = o[0]
        return img
    if kind in ("canvas", "canvas_edge"):
        c = R["canvas"]
        img = base(c, w, h, rng, .1)
        yy, xx = np.mgrid[0:h, 0:w]
        img[((xx + yy) % 2 == 0) & (rng.random((h, w)) < .25)] = c[1]
        for x in range(5, w, 9):
            img[:, x] = c[3]
            img[:, x + 1:x + 2] = c[1]
        if h >= 6 and w >= 10:
            img[1:-1:2, 1], img[1:-1:2, -2] = c[0], c[0]
            img[1, 1:-1:2], img[-2, 1:-1:2] = c[0], c[0]
            img[h // 2:h // 2 + 4, 7:12] = c[1]
            img[h // 2, 7:12:2], img[h // 2 + 3, 8:12:2] = c[4], c[4]
        bevel(img, c)
        return img
    if kind == "map":
        p = R["paper"]
        img = base(p, w, h, rng, .08)
        for _ in range(max(2, w * h // 26) if h >= 4 else 0):
            x, y = int(rng.integers(1, max(2, w - 3))), int(rng.integers(1, max(2, h - 2)))
            img[y:y + 2, x:x + 3] = R["canvas"][3]
            img[y + 1, x + 1:x + 2] = R["canvas"][2]
        for x in range(1, w - 1):
            img[min(h - 2, max(1, h // 2 + (x % 5 > 2) - (x > w // 2))), x] = R["red"][2] if x % 3 else p[1]
        bevel(img, p)
        return img
    if kind == "shell":
        o = R["olive"]
        img = base(o, w, h, rng, .04)
        bevel(img, o)
        if h >= 6:
            img[1] = R["yellow"][3]
            img[2] = R["yellow"][1]
            img[-2] = R["steel"][2]
        return img
    if kind == "rounds":
        img = base(R["steel"], w, h, rng)
        img[:] = R["steel"][0]
        img[0::2, 1::2], img[1::2, 1::2] = R["brass"][3], R["brass"][1]
        return img
    if kind.startswith("pole"):
        s = R["steel"]
        img = base(s, w, h, rng, .1)
        bevel(img, s)
        for y in range(2, h - 1, 8):
            img[y] = s[4]
            img[y + 1] = s[0]
        return img
    if kind == "tube":
        s = R["steel"]
        img = base(s, w, h, rng, .08)
        if h >= 8:
            img[:, 0], img[:, -1] = s[3], s[0]
            for y in (0, h - 4):
                img[y], img[y + 1] = s[4], s[1]
        else:
            bevel(img, s)
        return img
    if kind == "bore":
        img = base(R["steel"], w, h, rng)
        bevel(img, R["steel"])
        img[1:-1, 1:-1] = 12
        return img
    col = R[kind]
    img = base(col, w, h, rng, .1)
    bevel(img, col)
    return img


FACE_AXES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}


def display(gui):
    """block/block transforms; held scales shrink faster than the GUI icon's, or big models fill the view"""
    k = (gui / .625) ** 1.6

    def at(rotation, translation, scale):
        return {"rotation": rotation, "translation": translation, "scale": [round(scale * k, 3)] * 3}

    return {"gui": {"rotation": [30, 45, 0], "scale": [gui] * 3},
            "ground": at([0, 0, 0], [0, 3, 0], .25),
            "fixed": at([0, 0, 0], [0, 0, 0], .5),
            "thirdperson_righthand": at([75, 45, 0], [0, 2.5, 0], .375),
            "firstperson_righthand": at([0, 45, 0], [0, 0, 0], .4),
            "firstperson_lefthand": at([0, 225, 0], [0, 0, 0], .4)}


class Model:
    def __init__(self, block, name, gui_scale):
        self.block, self.gui_scale = block, gui_scale
        self.name, self.elements, self.slots = name, [], {}
        self.atlas = np.zeros((ATLAS, ATLAS, 4), np.uint8)
        self.x = self.y = self.row = 0

    def slot(self, kind, w, h, variant):
        key = (kind, w, h, variant)
        if key not in self.slots:
            if self.x + w > ATLAS:
                self.x, self.y, self.row = 0, self.y + self.row, 0
            assert self.y + h <= ATLAS, f"{self.name}: atlas full"
            img = paint(kind, w, h, np.random.default_rng(zlib.crc32(repr(key).encode())))
            self.atlas[self.y:self.y + h, self.x:self.x + w, :3] = np.clip(img, 0, 255)
            self.atlas[self.y:self.y + h, self.x:self.x + w, 3] = 255
            self.slots[key] = (self.x, self.y)
            self.x += w
            self.row = max(self.row, h)
        return self.slots[key]

    def box(self, x, y, z, w, h, d, side, top=None, front=None, ends=None, rot=None):
        """x/z centre relative to block centre, y bottom; front = +z, ends = +-x"""
        lo = [8 + x - w / 2, y, 8 + z - d / 2]
        hi = [8 + x + w / 2, y + h, 8 + z + d / 2]
        assert all(-16 <= v <= 32 for v in lo + hi), f"{self.name}: outside -16..32 {lo} {hi}"
        size = (w, h, d)
        faces = {}
        for face, (u, v) in FACE_AXES.items():
            kind = side
            if face in ("up", "down") and top:
                kind = top
            if face == "south" and front:
                kind = front
            if face in ("east", "west") and ends:
                kind = ends
            pw, ph = max(1, round(size[u])), max(1, round(size[v]))
            px, py = self.slot(kind, pw, ph, 0)
            s = 16 / ATLAS
            faces[face] = {"uv": [px * s, py * s, (px + pw) * s, (py + ph) * s], "texture": "#0"}
        e = {"from": [round(v, 3) for v in lo], "to": [round(v, 3) for v in hi], "faces": faces}
        if rot:
            axis, angle = rot
            assert angle in (-45, -22.5, 22.5, 45), f"{self.name}: illegal angle {angle}"
            e["rotation"] = {"origin": [round((a + b) / 2, 3) for a, b in zip(lo, hi)], "axis": axis, "angle": angle}
        self.elements.append(e)

    def save(self):
        (OUT / "models/block").mkdir(parents=True, exist_ok=True)
        (OUT / "textures/block").mkdir(parents=True, exist_ok=True)
        Image.fromarray(self.atlas, "RGBA").save(OUT / f"textures/block/{self.name}.png")
        tex = f"warforge:block/{self.name}"
        model = {"parent": "block/block", "render_type": "minecraft:cutout", "ambientocclusion": False,
                 "textures": {"0": tex, "particle": tex}, "elements": self.elements,
                 "display": display(self.gui_scale)}
        (OUT / f"models/block/{self.block}.json").write_text(json.dumps(model, indent=1) + "\n")


# ---- props ----
def crate(m, x, y, z, w, h, d, mark=True):
    m.box(x, y, z, w, h, d, "crate", top="crate_top", front="crate_mark" if mark else None)


def ammo(m, x, y, z, w=8):
    m.box(x, y, z, w, 4, 5, "ammo", top="ammo_top", front="ammo_front")
    m.box(x, y + 4, z, w, 1, 5, "olive")


def open_ammo(m, x, y, z, w=8):
    m.box(x, y, z, w, 4, 5, "ammo", top="rounds", front="ammo_front")
    m.box(x, y + 3, z - 3, w, 5, 1, "olive", rot=("x", -22.5))


def can(m, x, y, z, kind="can"):
    m.box(x, y, z, 4, 10, 7, kind, ends=kind)
    body = "red" if kind.endswith("red") else "olive"
    m.box(x, y + 10, z - 1.5, 1, 2, 3, body)
    m.box(x, y + 10, z + 2, 2, 1, 2, "steel")


def sack(m, x, y, z, w=9, turn=False):
    bw, bd = (5, w) if turn else (w, 5)
    m.box(x, y, z, bw, 3, bd, "sack_end" if turn else "sack", top="sack_top", ends="sack" if turn else "sack_end")


def radio(m, x, y, z, w=10, h=7):
    m.box(x, y, z, w, h, 5, "radio", front="radio_front", ends="radio_side")
    m.box(x, y + h, z, w - 4, 1, 1, "steel")
    m.box(x + w / 2 - 1, y + h, z - 1.5, 1, 7, 1, "pole_thin")


def shell(m, x, y, z):
    m.box(x, y, z, 3, 1, 3, "steel")
    m.box(x, y + 1, z, 3, 6, 3, "shell", top="olive")
    m.box(x, y + 7, z, 2, 2, 2, "olive")
    m.box(x, y + 9, z, 1, 1, 1, "brass")


def lamp(m, x, y, z):
    m.box(x, y, z, 3, 1, 3, "steel")
    m.box(x, y + 1, z, 3, 3, 3, "yellow")
    m.box(x, y + 4, z, 4, 1, 4, "steel")


def claim():
    m = Model("basicclaimblock", "supply_claim", .625)
    m.box(0, 0, 0, 16, 2, 16, "deck")
    crate(m, -2, 2, -1, 10, 8, 10)
    ammo(m, -2, 10, -1)
    can(m, 5.5, 2, 1)
    sack(m, -2, 2, 6)
    return m


def reinforced():
    m = Model("reinforcedclaimblock", "supply_reinforced", .55)
    m.box(0, 0, 0, 16, 2, 16, "deck")
    crate(m, -2.5, 2, -3, 11, 8, 9)
    crate(m, -3, 10, -3, 9, 6, 7, mark=False)
    radio(m, -3, 16, -3, 9, 6)
    ammo(m, 5, 2, -4, 6)
    ammo(m, 5, 7, -4, 6)
    can(m, 6, 2, 3)
    for x in (-5, 4):
        sack(m, x, 0, 10.5)
    sack(m, -.5, 3, 10.5)
    return m


def citadel():
    m = Model("citadelblock", "supply_citadel", .34)
    for x in (-8.5, 8.5):
        m.box(x, 0, 2, 17, 2, 22, "deck")
    crate(m, -10, 2, -4, 12, 10, 11)
    crate(m, -10, 12, -4, 10, 8, 9, mark=False)
    open_ammo(m, -10, 20, -4)
    crate(m, 10, 2, -4, 12, 10, 11)
    radio(m, 10, 12, -4, 12, 8)
    for sx in (-6, 6):
        for sz in (-3, 5):
            m.box(sx, 2, sz, 1, 8, 1, "steel")
    m.box(0, 10, 1, 14, 1, 10, "wood")
    m.box(-1, 11, 1, 10, .5, 7, "map")
    lamp(m, 5, 11, -1)
    for i in range(3):
        shell(m, -14 + i * 3.5, 2, 6)
    can(m, 10, 2, 5)
    can(m, 14.5, 2, 5, "can_red")
    for x in (-12, -2.5, 7):
        sack(m, x, 0, 15.5, 9)
    for x in (-7, 2):
        sack(m, x, 3, 15.5, 8)
    for x in (-15.5, 15.5):
        m.box(x, 2, -10, 2, 27, 2, "pole")
        m.box(x, 2, 8, 2, 25, 2, "pole")
    m.box(0, 29, -7, 33, 1, 8, "canvas_edge", top="canvas")
    m.box(0, 28, 1, 33, 1, 8, "canvas_edge", top="canvas")
    m.box(0, 27, 7, 33, 1, 4, "canvas_edge", top="canvas")
    m.box(0, 25, 9, 33, 2, 1, "canvas_edge")
    return m


def siege():
    m = Model("siegecampblock", "supply_siege", .55)
    m.box(0, .0, 0, 16, .5, 16, "canvas_edge", top="canvas")
    crate(m, -4, .5, -3, 8, 6, 8)
    m.box(-4, 6.5, -3, 6, 1, 6, "bore")
    for i in range(3):
        shell(m, -.5 + i * 3.5, .5, -5.5)
    m.box(3, .5, 4, 7, 1, 7, "steel")
    m.box(3, 1, 2.5, 3, 15, 3, "tube", top="bore", rot=("x", -22.5))
    for sx, a in ((-1, -22.5), (1, 22.5)):
        m.box(3 + sx * 3, 0, -1, 1, 11, 1, "steel", rot=("z", a))
    m.box(3, 8, -.5, 6, 1, 1, "steel")
    open_ammo(m, -4.5, .5, 5, 7)
    return m


for build in (claim, reinforced, citadel, siege):
    model = build()
    model.save()
    print(model.name, len(model.elements), "elements", len(model.slots), "atlas slots")
