"""Equipment pictures by item type for make_hud_icons.py.

One picture per weapon, off-hand, armour, helmet, boots and accessory type. The names match
Kotlin ItemDef.iconKey ("eq_staff", "eq_orb", "eq_robe", "eq_plate", "eq_ring", ...).
Coordinates are relative to the icon centre on a 512 px canvas.
"""
import math

from PIL import Image, ImageDraw

S = 512
C = S / 2
GOLD, STEEL, SHINE, WOOD, LEATHER = "#e0b84a", "#a9b6c4", "#eef3f8", "#7a4b2a", "#5a3520"


def rgba(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


class Pen:
    """Draws the silhouette in one colour (c) or the full picture; `det` marks details left out of the silhouette."""

    def __init__(self, d, c, sil, deg=0):
        self.d, self.c, self.sil, self.deg = d, c, sil, deg

    def _t(self, pts):
        r = math.radians(self.deg)
        cs, sn = math.cos(r), math.sin(r)
        return [(C + x * cs - y * sn, C + x * sn + y * cs) for x, y in pts]

    def poly(self, pts, fill, det=False, mirror=False):
        if det and self.sil:
            return
        col = self.c or rgba(fill)
        self.d.polygon(self._t(pts), fill=col)
        if mirror:
            self.d.polygon(self._t([(-x, y) for x, y in pts]), fill=col)

    def rect(self, x0, y0, x1, y1, fill, det=False):
        self.poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], fill, det)

    def ball(self, x, y, r, fill, det=False, ry=None):
        if det and self.sil:
            return
        ry = ry or r
        (px, py), = self._t([(x, y)])
        self.d.ellipse([px - r, py - ry, px + r, py + ry], fill=self.c or rgba(fill))

    def ring(self, x, y, r, w, fill, a0=0, a1=360, det=False, ry=None):
        if det and self.sil:
            return
        ry = ry or r
        (px, py), = self._t([(x, y)])
        self.d.arc([px - r, py - ry, px + r, py + ry], a0, a1, fill=self.c or rgba(fill), width=w)

    def line(self, pts, w, fill, det=False):
        if det and self.sil:
            return
        self.d.line(self._t(pts), fill=self.c or rgba(fill), width=w, joint="curve")

    def star(self, x, y, r, fill, det=False):
        self.poly([(x + (r if k % 2 == 0 else r * 0.42) * math.cos(math.radians(k * 36 - 90)),
                    y + (r if k % 2 == 0 else r * 0.42) * math.sin(math.radians(k * 36 - 90))) for k in range(10)], fill, det)


def pic(deg=0):
    def wrap(fn):
        return lambda d, c, sil: fn(Pen(d, c, sil, deg))
    return wrap


# --------------------------------------------------------------------------- weapons
@pic(42)
def sword(p):
    p.poly([(-30, 62), (-30, -170), (0, -232), (30, -170), (30, 62)], "#dfe6ee")
    p.poly([(0, -232), (30, -170), (30, 62), (0, 62)], "#9fb3c8", True)
    p.poly([(-104, 50), (-84, 86), (84, 86), (104, 50), (70, 62), (-70, 62)], GOLD)
    p.rect(-15, 86, 15, 186, LEATHER)
    p.ball(0, 206, 28, GOLD)


@pic(42)
def greatsword(p):
    p.poly([(-54, 60), (-54, -170), (0, -240), (54, -170), (54, 60)], "#cfd8e2")
    p.poly([(-54, 60), (-54, -170), (0, -240), (-32, -160), (-32, 60)], "#ffffff", True)
    p.poly([(-12, 50), (-12, -150), (0, -184), (12, -150), (12, 50)], "#6f86a0", True)
    p.poly([(-128, 34), (-100, 96), (100, 96), (128, 34), (70, 60), (-70, 60)], "#d8a63c")
    p.rect(-18, 96, 18, 216, LEATHER)
    p.poly([(-34, 210), (34, 210), (0, 252)], "#d8a63c")
    p.ball(0, 76, 20, "#d04848", True)


@pic(42)
def rapier(p):
    p.poly([(-14, 60), (-7, -230), (0, -250), (7, -230), (14, 60)], SHINE)
    p.ring(0, 100, 78, 18, GOLD)
    p.rect(-92, 50, 92, 72, GOLD)
    p.rect(-14, 72, 14, 180, "#4a2c44")
    p.ball(0, 192, 24, GOLD)


@pic(40)
def axe(p):
    p.rect(-15, -210, 15, 224, WOOD)
    p.poly([(10, -184), (80, -200), (160, -228), (180, -120), (152, -18), (80, -66), (10, -80)], "#c3cdd8")
    p.poly([(150, -228), (160, -228), (180, -120), (152, -18), (146, -22), (170, -120)], "#ffffff", True)
    p.poly([(-10, -166), (-100, -196), (-74, -134), (-100, -72), (-10, -98)], "#94a5b7")
    p.rect(-25, -194, 25, -70, GOLD)


@pic(40)
def hammer(p):
    p.rect(-17, -70, 17, 226, WOOD)
    p.rect(-144, -210, 144, -66, "#a4b1bf")
    p.rect(-144, -210, 144, -178, SHINE, True)
    p.rect(-116, -210, -90, -66, GOLD, True)
    p.rect(90, -210, 116, -66, GOLD, True)
    p.poly([(-28, -66), (28, -66), (20, -16), (-20, -16)], GOLD)


@pic(42)
def dagger(p):
    p.poly([(-36, 26), (-42, -90), (0, -216), (42, -90), (36, 26)], "#dde6ef")
    p.poly([(0, -216), (42, -90), (36, 26), (0, 26)], "#93a8be", True)
    p.poly([(-90, 6), (-62, 52), (62, 52), (90, 6), (60, 24), (-60, 24)], "#9a78d0")
    p.rect(-17, 52, 17, 164, "#3a2a3e")
    p.ball(0, 182, 27, "#9a78d0")


@pic()
def whip(p):
    p.ring(20, -50, 168, 28, "#8a5530", 140, 480)
    p.ring(20, -50, 112, 22, "#a86a3c", 100, 430)
    p.ring(20, -50, 62, 16, "#8a5530", 60, 380)
    p.line([(148, 58), (200, 120), (150, 170), (214, 214)], 13, "#a86a3c")
    p.poly([(-126, 36), (-84, 66), (-166, 226), (-214, 196)], "#4a2c1c")
    p.poly([(-134, 30), (-76, 70), (-88, 94), (-148, 54)], GOLD)


@pic(32)
def staff(p):
    p.rect(-14, -80, 14, 240, WOOD)
    p.ring(0, -142, 98, 26, GOLD, 60, 366)
    p.poly([(0, -212), (42, -146), (0, -76), (-42, -146)], "#58c8ff")
    p.poly([(0, -212), (0, -76), (-42, -146)], "#c6f2ff", True)
    p.poly([(-28, -56), (28, -56), (18, -16), (-18, -16)], GOLD)
    p.rect(-18, 100, 18, 124, GOLD, True)


@pic(42)
def wand(p):
    p.poly([(-11, -70), (11, -70), (18, 200), (-18, 200)], "#6a426e")
    p.rect(-28, 110, 28, 138, GOLD)
    p.star(0, -124, 100, "#ffe08a")
    p.ball(0, -124, 26, "#ff8fd0", True)


@pic(-38)
def bow(p):
    p.ring(-76, 0, 170, 36, "#9a6534", 278, 82, ry=226)
    p.line([(-52, -216), (-52, 216)], 8, "#f0f0f0")
    p.rect(66, -46, 102, 46, "#4a2c1c")
    p.poly([(-70, -196), (-34, -236), (-22, -204)], GOLD)
    p.poly([(-70, 196), (-34, 236), (-22, 204)], GOLD)
    p.rect(-160, -8, 176, 8, "#d8b684")
    p.poly([(168, -34), (236, 0), (168, 34)], SHINE)
    p.poly([(-160, 0), (-204, -36), (-142, -36), (-100, 0), (-142, 36), (-204, 36)], "#d04848")


# --------------------------------------------------------------------------- off-hand
@pic()
def buckler(p):
    p.ball(0, 0, 196, "#c8d2dc")
    p.ball(0, 0, 166, "#8a5a34", True)
    for x in (-60, 60):
        p.line([(x, -152), (x, 152)], 8, "#6a4226", True)
    for k in range(8):
        a = math.radians(k * 45 + 22)
        p.ball(180 * math.cos(a), 180 * math.sin(a), 11, "#8a6420", True)
    p.ball(0, 0, 68, STEEL, True)
    p.ball(-14, -16, 34, "#ffffff", True)


@pic()
def orb(p):
    p.poly([(-116, 220), (116, 220), (72, 120), (-72, 120)], "#d8a63c")
    p.ball(0, -36, 166, "#3a78e0")
    p.ball(0, -44, 138, "#6fb4ff", True)
    p.ring(0, -40, 104, 16, "#d0f2ff", 20, 220, True)
    p.ring(6, -34, 60, 13, "#ffffff", 200, 400, True)
    p.ball(-66, -118, 32, "#ffffff", True)
    for x in (-92, 0, 92):
        p.poly([(x - 20, 152), (x, 76), (x + 20, 152)], "#f2cc6a", True)


@pic(-8)
def tome(p):
    p.rect(-150, -196, 160, 196, "#5a2a6a")
    p.rect(132, -176, 160, 176, "#f2e6c8", True)
    p.rect(-150, -196, -106, 196, "#3e1a4c", True)
    for x, y in ((-102, -192), (92, -192), (-102, 152), (92, 152)):
        p.rect(x, y, x + 38, y + 40, GOLD, True)
    p.ball(14, 0, 72, GOLD, True)
    p.star(14, 0, 56, "#7fd8ff", True)


@pic(18)
def quiver(p):
    for x, col in ((-54, "#d04848"), (0, "#e8e2d0"), (54, "#d04848")):
        p.rect(x - 8, -190, x + 8, -110, "#caa26c")
        p.poly([(x - 28, -236), (x, -254), (x + 28, -236), (x + 28, -164), (x, -182), (x - 28, -164)], col)
    p.poly([(-94, -122), (94, -122), (68, 216), (-68, 216)], "#8a5530")
    p.poly([(-94, -122), (94, -122), (92, -82), (-92, -82)], GOLD, True)
    p.poly([(-74, 130), (74, 130), (70, 178), (-70, 178)], LEATHER, True)
    p.poly([(-62, -68), (-34, -68), (-26, 116), (-50, 116)], "#b87c48", True)
    p.line([(-94, -90), (-168, 40), (-72, 170)], 17, LEATHER)


# --------------------------------------------------------------------------- armour
@pic()
def robe(p):
    p.poly([(-70, -210), (70, -210), (176, -110), (236, 80), (150, 108), (110, 0), (176, 226), (-176, 226), (-110, 0), (-150, 108), (-236, 80), (-176, -110)], "#4a4fa8")
    p.poly([(-36, -210), (36, -210), (48, 226), (-48, 226)], "#e8e4f4", True)
    p.poly([(70, -210), (34, -210), (48, 226), (70, 226), (56, -80)], GOLD, True, True)
    p.poly([(236, 80), (150, 108), (142, 82), (228, 54)], GOLD, True, True)
    p.poly([(176, 226), (70, 226), (70, 198), (168, 198)], GOLD, True, True)
    p.rect(-112, 6, 112, 42, "#7a3a6a", True)


@pic()
def leather(p):
    p.poly([(-150, -180), (-60, -200), (0, -120), (60, -200), (150, -180), (180, -84), (126, -30), (146, 212), (-146, 212), (-126, -30), (-180, -84)], "#9a6236")
    p.poly([(60, -200), (150, -180), (180, -84), (148, -92), (126, -146)], "#c08850", True, True)
    p.line([(0, -118), (0, 206)], 11, LEATHER, True)
    for y in range(-88, 80, 44):
        p.line([(-28, y), (28, y + 26)], 10, "#f0d8a8", True)
        p.line([(28, y), (-28, y + 26)], 10, "#f0d8a8", True)
    p.rect(-137, 100, 137, 142, LEATHER, True)
    p.rect(-28, 92, 28, 150, GOLD, True)


@pic()
def chain(p):
    body = [(-90, -196), (90, -196), (230, -110), (198, 14), (130, -26), (146, 216), (-146, 216), (-130, -26), (-198, 14), (-230, -110)]
    p.poly(body, "#5f6f80")
    if not p.sil:
        mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(mask).polygon(p._t(body), fill=255)
        lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ld = ImageDraw.Draw(lay)
        for j, y in enumerate(range(-206, 236, 30)):
            for x in range(-240, 260, 44):
                xx = C + x + (22 if j % 2 else 0)
                ld.ellipse([xx - 24, C + y - 20, xx + 24, C + y + 20], outline=rgba("#d5dee8"), width=9)
        p.d._image.paste(lay, (0, 0), Image.composite(lay.getchannel("A"), Image.new("L", (S, S), 0), mask))
    p.poly([(-90, -196), (90, -196), (0, -96)], GOLD, True)
    p.poly([(-56, -196), (56, -196), (0, -134)], "#26303c", True)
    p.rect(-137, 74, 137, 112, "#6b4426", True)
    p.rect(-26, 64, 26, 122, GOLD, True)


@pic()
def plate(p):
    p.poly([(90, -170), (190, -212), (250, -110), (218, -20), (126, -64)], "#b4c0cc", False, True)
    p.poly([(90, -170), (190, -212), (222, -160), (104, -130)], "#ffffff", True, True)
    if not p.sil:
        for s in (-1, 1):
            p.line([(s * 126, -64), (s * 218, -20), (s * 250, -110)], 13, GOLD, True)
    p.poly([(-120, -170), (-60, -190), (0, -150), (60, -190), (120, -170), (144, -40), (100, 76), (-100, 76), (-144, -40)], "#a3b1c0")
    p.poly([(-60, -190), (-120, -170), (-144, -40), (-100, 76), (-64, 76), (-96, -40), (-56, -126)], SHINE, True)
    for k, y in enumerate((74, 118, 162)):
        w = 104 + k * 20
        p.poly([(-w, y), (w, y), (w + 14, y + 48), (0, y + 66), (-w - 14, y + 48)], ["#7e8ea0", "#9aa9b9", "#b4c0cc"][k])
    p.line([(-136, -10), (0, 30), (136, -10)], 13, GOLD, True)
    p.poly([(0, -106), (32, -56), (0, -4), (-32, -56)], "#d04848", True)


@pic()
def coat(p):
    p.poly([(-80, -206), (80, -206), (186, -116), (216, 90), (146, 98), (122, -20), (170, 230), (24, 230), (0, 60), (-24, 230), (-170, 230), (-122, -20), (-146, 98), (-216, 90), (-186, -116)], "#2f3a54")
    p.poly([(80, -206), (18, -196), (6, -40), (84, -110)], "#5a6a90", True, True)
    if not p.sil:
        for s in (-1, 1):
            p.line([(s * 8, -40), (s * 10, 60), (s * 30, 226), (s * 164, 226)], 11, GOLD, True)
            p.line([(s * 212, 64), (s * 144, 72)], 14, GOLD, True)
            for y in (-6, 42, 90):
                p.ball(s * 46, y, 12, "#f0d080", True)


# --------------------------------------------------------------------------- head and feet
@pic()
def helm(p):
    p.poly([(-20, -150), (20, -240), (150, -230), (204, -120), (110, -166), (60, -110)], "#c83c3c")
    p.poly([(-150, -20), (-136, -110), (-80, -176), (0, -198), (80, -176), (136, -110), (150, -20), (146, 116), (70, 210), (-70, 210), (-146, 116)], STEEL)
    p.poly([(-150, -20), (-136, -110), (-80, -176), (0, -198), (-60, -120), (-100, -20)], "#ffffff", True)
    p.poly([(132, -14), (20, 14), (20, 52), (120, 32)], "#161d28", True, True)
    p.poly([(-15, -196), (15, -196), (19, 206), (-19, 206)], GOLD, True)
    for s in (-1, 1):
        for y in (92, 124, 156):
            p.ball(s * 64, y, 9, "#161d28", True)


@pic()
def hood(p):
    p.poly([(0, -230), (124, -140), (166, 50), (210, 206), (0, 160), (-210, 206), (-166, 50), (-124, -140)], "#567a52")
    p.poly([(0, -160), (84, -76), (98, 50), (0, 128), (-98, 50), (-84, -76)], "#121a16", True)
    p.line([(0, -226), (-124, -140), (-166, 50)], 14, "#8fb488", True)
    p.poly([(-210, 206), (0, 160), (210, 206), (200, 176), (0, 128), (-200, 176)], GOLD, True)


@pic()
def circlet(p):
    p.ring(0, 20, 206, 28, "#d9e2ea", ry=130)
    p.poly([(-96, 126), (0, 50), (96, 126), (0, 226)], "#e8c25a")
    p.poly([(0, 76), (50, 130), (0, 202), (-50, 130)], "#58c8ff")
    p.poly([(0, 76), (0, 202), (-50, 130)], "#c6f2ff", True)
    p.ball(-146, 110, 18, "#e8c25a", True)
    p.ball(146, 110, 18, "#e8c25a", True)


@pic()
def mask(p):
    p.poly([(100, -160), (216, -240), (200, -100), (168, -50)], "#a8442c", False, True)
    p.poly([(-150, -170), (150, -170), (178, -20), (90, 184), (0, 228), (-90, 184), (-178, -20)], "#e2d5b8")
    p.poly([(28, -36), (130, -88), (118, -12), (54, 8)], "#1a1210", True, True)
    p.poly([(58, 44), (146, 20), (112, 88)], "#a8442c", True, True)
    p.poly([(-18, -10), (18, -10), (28, 72), (-28, 72)], "#a89a7c", True)
    p.poly([(-74, 110), (74, 110), (42, 160), (-42, 160)], "#1a1210", True)
    for x in (-46, -14, 18):
        p.poly([(x, 110), (x + 28, 110), (x + 14, 140)], "#fffaf0", True)


def _boot(p, ox, main, cuff, sole, metal):
    p.poly([(ox - 62, -196), (ox + 42, -196), (ox + 36, 60), (ox + 130, 110), (ox + 142, 178), (ox - 66, 178)], main)
    p.rect(ox - 72, 174, ox + 148, 206, sole)
    p.rect(ox - 74, -204, ox + 54, -148, cuff, True)
    for y in (-108, -56, -4):
        if metal:
            p.rect(ox - 62, y, ox + 38, y + 15, "#5b6a7e", True)
        else:
            p.line([(ox - 4, y), (ox + 38, y + 20)], 10, "#f0d8a8", True)
    if metal:
        p.poly([(ox - 6, 74), (ox + 36, 60), (ox + 130, 110), (ox + 134, 132), (ox + 20, 120)], "#ffffff", True)


@pic()
def boots(p):
    _boot(p, -100, "#7c4c2a", "#b87c48", "#3a2416", False)
    _boot(p, 58, "#99623a", "#c88c54", "#3a2416", False)


@pic()
def greaves(p):
    _boot(p, -100, "#8c9aaa", GOLD, "#4a5666", True)
    _boot(p, 58, "#b0bcc9", GOLD, "#4a5666", True)


@pic()
def pauldron(p):
    for s in (-1, 1):
        p.poly([(s * 14, -120), (s * 120, -168), (s * 212, -96), (s * 226, 20), (s * 196, 40), (s * 150, -20), (s * 60, -46)], "#aab8c8")
        p.poly([(s * 60, -36), (s * 150, -10), (s * 200, 50), (s * 186, 116), (s * 130, 60), (s * 66, 30)], "#8c9aaa")
        p.poly([(s * 72, 44), (s * 128, 76), (s * 166, 126), (s * 140, 176), (s * 84, 116)], "#73818f")
        p.line([(s * 14, -120), (s * 120, -168), (s * 212, -96), (s * 226, 20)], 16, GOLD, True)
    p.ball(0, -100, 34, GOLD)
    p.ball(0, -100, 17, "#d8445a", True)


@pic()
def mantle(p):
    p.poly([(-56, -170), (56, -170), (190, -70), (220, 90), (120, 60), (0, 130), (-120, 60), (-220, 90), (-190, -70)], "#4a5fae")
    p.poly([(-56, -170), (0, -96), (56, -170), (92, -142), (0, -30), (-92, -142)], "#e8ecf6", True)
    p.line([(-220, 86), (-120, 58), (0, 128), (120, 58), (220, 86)], 18, GOLD, True)
    p.ball(0, -52, 26, GOLD)
    p.ball(0, -52, 13, "#7fe0ff", True)


def _hand(p, ox, main, cuff, metal):
    p.poly([(ox - 66, 190), (ox - 54, 30), (ox + 54, 30), (ox + 66, 190)], cuff)
    p.poly([(ox - 58, 40), (ox - 62, -70), (ox + 58, -70), (ox + 58, 40)], main)
    for i, h in enumerate((148, 184, 172, 130)):
        x = ox - 60 + i * 30
        p.poly([(x, -60), (x, -h + 14), (x + 13, -h), (x + 26, -h + 14), (x + 26, -60)], main)
    p.poly([(ox + 52, 24), (ox + 98, -36), (ox + 84, -76), (ox + 52, -40)], main)
    p.rect(ox - 70, 168, ox + 70, 196, GOLD, True)
    if metal:
        for y in (-52, -20, 12):
            p.rect(ox - 60, y, ox + 56, y + 9, "#5b6a7e", True)
    else:
        p.line([(ox - 40, 60), (ox + 40, 60)], 10, GOLD, True)


@pic(-8)
def gauntlet(p):
    _hand(p, 0, "#b4c0cd", "#8c9aaa", True)


@pic(-8)
def gloves(p):
    _hand(p, 0, "#7c4c2a", "#99623a", False)


@pic()
def hat(p):
    p.ball(0, 116, 222, "#3b3f8e", ry=52)
    p.poly([(-118, 112), (-52, -110), (34, -214), (92, -150), (56, -130), (118, 112)], "#5660c4")
    p.poly([(-118, 112), (-100, 52), (102, 52), (118, 112)], GOLD, True)
    p.star(10, 78, 30, "#fff6c8", True)


@pic()
def bandana(p):
    p.poly([(-190, -40), (-120, -122), (0, -148), (120, -122), (190, -40), (176, 34), (0, -6), (-176, 34)], "#2f8a5a")
    p.poly([(150, 6), (232, 60), (206, 176), (168, 96)], "#267049")
    p.poly([(140, 16), (178, 90), (140, 190), (118, 92)], "#38a56c")
    p.line([(-184, -30), (0, -72), (184, -30)], 12, GOLD, True)
    p.ball(0, -76, 22, GOLD, True)


# --------------------------------------------------------------------------- accessories
@pic()
def ring(p):
    p.ring(0, 86, 152, 48, "#e8b83a")
    p.ring(0, 86, 140, 14, "#fff0b0", 140, 250, True)
    p.poly([(-92, -134), (-48, -204), (48, -204), (92, -134), (0, -16)], "#ff4a5e")
    p.poly([(-92, -134), (-48, -204), (0, -134)], "#ffc0c8", True)
    p.poly([(-34, -134), (34, -134), (0, -16)], "#ff93a0", True)


@pic()
def necklace(p):
    for k in range(17):
        a = math.radians(-20 + k * 13.75)
        p.ball(172 * math.cos(a), -80 + 166 * math.sin(a), 17, "#f4d060")
    p.poly([(-80, 104), (0, 56), (80, 104), (66, 184), (0, 242), (-66, 184)], "#e8b83a")
    p.poly([(0, 82), (50, 130), (0, 214), (-50, 130)], "#38d0a0")
    p.poly([(0, 82), (0, 214), (-50, 130)], "#b8ffe6", True)


@pic()
def earring(p):
    for x, y in ((-92, -20), (92, 24)):
        p.ring(x, y - 142, 48, 17, "#e8b83a", 100, 440)
        p.ball(x, y - 78, 25, "#e8b83a")
        p.poly([(x, y - 60), (x + 62, y + 60), (x, y + 166), (x - 62, y + 60)], "#9a6fff")
        p.poly([(x, y - 60), (x, y + 166), (x - 62, y + 60)], "#dcc8ff", True)


@pic()
def belt(p):
    p.rect(-240, -70, 240, 70, "#7a4a2a")
    p.rect(-240, -70, 240, -52, "#a86c40", True)
    for x in (-206, -160, 160, 206):
        p.ball(x, 4, 13, "#f0d080", True)
    p.ball(0, 0, 118, GOLD)
    p.ball(0, 0, 88, "#7a4c14", True)
    p.star(0, 4, 78, "#ffe08a", True)


@pic()
def charm(p):
    p.line([(0, -90), (-52, -170), (0, -238), (52, -170), (0, -90)], 16, "#e8b83a")
    p.poly([(-106, -76), (-60, -114), (60, -114), (106, -76), (106, 130), (-106, 130)], "#c83c4c")
    for x in (-62, 0, 62):
        p.line([(x, 130), (x, 218)], 15, "#f0c060")
    p.rect(-76, -62, 76, 104, "#f4e6c0", True)
    p.line([(0, -40), (0, 86)], 15, LEATHER, True)
    p.line([(-46, -4), (46, -4)], 13, LEATHER, True)
    p.line([(-34, 44), (34, 44)], 13, LEATHER, True)


@pic()
def claw(p):
    p.line([(-160, -204), (0, -140), (160, -204)], 17, "#a86c40")
    p.poly([(-66, -150), (66, -150), (92, 20), (20, 232), (-10, 60), (-74, -40)], "#e4d6b0")
    p.poly([(-66, -150), (-10, -150), (10, 30), (-10, 60), (-74, -40)], "#ffffff", True)
    p.rect(-76, -160, 76, -100, GOLD, True)


@pic(40)
def key(p):
    p.ring(0, -120, 100, 40, GOLD)
    p.rect(-18, -30, 18, 230, GOLD)
    p.rect(18, 118, 88, 154, GOLD)
    p.rect(18, 184, 70, 220, GOLD)
    p.ball(0, -120, 30, "#58c8ff")


@pic()
def spacering(p):
    p.ring(0, 96, 146, 50, "#8f7bff")
    p.ring(0, 96, 136, 14, "#e6dcff", 140, 250, True)
    p.poly([(-104, -110), (-52, -204), (52, -204), (104, -110), (52, -20), (-52, -20)], "#ffe08a")
    p.poly([(-78, -110), (-40, -180), (40, -180), (78, -110), (40, -42), (-40, -42)], "#1c1050", True)
    p.ring(0, -110, 54, 13, "#58c8ff", 20, 250, True)
    p.ring(0, -110, 34, 11, "#c88cff", 190, 430, True)
    p.ball(0, -110, 13, "#ffffff", True)
    for x, y, r in ((-176, -60, 26), (180, -150, 34), (150, 10, 20)):
        p.star(x, y, r, "#ffffff")


ART = {
    "eq_pauldron": (pauldron, "#26364c", "#e0ecff"), "eq_mantle": (mantle, "#2c3a68", "#d0d8ff"), "eq_gauntlet": (gauntlet, "#26364c", "#e0ecff"), "eq_gloves": (gloves, "#3e4a2e", "#ffd8a8"),
    "eq_hat": (hat, "#2a2f66", "#d0d0ff"), "eq_bandana": (bandana, "#263f30", "#c8ffd8"),
    "eq_spacering": (spacering, "#1c2450", "#c8b8ff"),
    "eq_sword": (sword, "#33465f", "#cfe6ff"), "eq_greatsword": (greatsword, "#4a3a3a", "#ffe0c8"), "eq_rapier": (rapier, "#4e3a66", "#f0dcff"),
    "eq_sig_abyssal": (greatsword, "#3a2060", "#d8b8ff"), "eq_sig_aegis": (axe, "#6a5020", "#ffe8a8"), "eq_sig_valkyrie": (sword, "#5a5238", "#fff0c0"), "eq_sig_nightfall": (dagger, "#561a24", "#ffc0c4"),
    "eq_sig_chrono": (bow, "#174a58", "#b0f4ff"), "eq_sig_weaver": (tome, "#26326e", "#c8d4ff"),
    "eq_axe": (axe, "#5a3826", "#ffd8b0"), "eq_hammer": (hammer, "#4a4036", "#ffe6c0"), "eq_dagger": (dagger, "#3d2c58", "#d9c2ff"),
    "eq_whip": (whip, "#5a2f2a", "#ffc8a0"), "eq_staff": (staff, "#2a2f66", "#a8e8ff"), "eq_wand": (wand, "#5a2a52", "#ffd0f0"),
    "eq_bow": (bow, "#2f5a3a", "#d0ffd8"), "eq_buckler": (buckler, "#33465f", "#e0ecf8"), "eq_orb": (orb, "#22305e", "#a8d8ff"),
    "eq_tome": (tome, "#3a3046", "#e8c8ff"), "eq_quiver": (quiver, "#3c4a2c", "#e8f0c0"), "eq_robe": (robe, "#2c4a68", "#d0d0ff"),
    "eq_leather": (leather, "#3e4a2e", "#ffd8a8"), "eq_chain": (chain, "#2e4a48", "#d8e8f8"), "eq_plate": (plate, "#26364c", "#e0ecff"),
    "eq_coat": (coat, "#6a5a3a", "#d0dcff"), "eq_helm": (helm, "#26364c", "#e0ecff"), "eq_hood": (hood, "#263428", "#d0f0c8"),
    "eq_circlet": (circlet, "#26405a", "#d0f0ff"), "eq_mask": (mask, "#3a2a34", "#ffd8b8"), "eq_boots": (boots, "#3e4a2e", "#ffd8a0"),
    "eq_greaves": (greaves, "#26364c", "#e0ecff"), "eq_ring": (ring, "#3a3014", "#ffe08a"), "eq_necklace": (necklace, "#1e4038", "#b8ffe0"),
    "eq_earring": (earring, "#33265a", "#dcc8ff"), "eq_belt": (belt, "#3a3a4a", "#ffe6a0"), "eq_charm": (charm, "#2e3a4a", "#ffd0b0"),
    "eq_claw": (claw, "#4a3226", "#fff0c8"), "eq_key": (key, "#3a3014", "#ffe8a0"),
}
