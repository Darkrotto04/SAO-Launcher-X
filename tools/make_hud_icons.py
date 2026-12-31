#!/usr/bin/env python3
"""Generate the illustrated round HUD icons for the 3D world (Godot).

Each icon is drawn at 512 px (supersampled) and saved as a 128 px PNG with alpha in
godot/assets/icons/<name>.png. Three groups:
  - skill glyphs (names match Kotlin SkillGlyph, lower case),
  - attack weapons per class (atk_<class>),
  - menu / utility icons (menu_*, potion_*, dodge, plus).
Run: python3 tools/make_hud_icons.py
"""
import math
import os

from PIL import Image, ImageDraw, ImageFilter

from equip_art import ART

S = 512
C = S / 2
OUT = os.path.join(os.path.dirname(__file__), "..", "godot", "assets", "icons")


def rgba(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def rot(points, deg, cx=C, cy=C):
    r = math.radians(deg)
    cs, sn = math.cos(r), math.sin(r)
    return [(cx + (x - cx) * cs - (y - cy) * sn, cy + (x - cx) * sn + (y - cy) * cs) for x, y in points]


def badge(base, rim="#e8d9a8", round_bg=True):
    """Round badge: radial gradient + inner shadow + metallic rim."""
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    if not round_bg:
        return img
    d = ImageDraw.Draw(img)
    b = rgba(base)
    dark = mix(b, (0, 0, 0, 255), 0.65)
    light = mix(b, (255, 255, 255, 255), 0.25)
    for i in range(120, 0, -1):
        t = i / 120
        r = 226 * t
        col = mix(light, dark, t ** 1.4)
        d.ellipse([C - r, C - r - 18 * (1 - t), C + r, C + r - 18 * (1 - t)], fill=col)
    ring = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ring)
    rd.ellipse([C - 246, C - 246, C + 246, C + 246], outline=rgba(rim), width=18)
    rd.ellipse([C - 228, C - 228, C + 228, C + 228], outline=rgba("#000000", 150), width=6)
    img.alpha_composite(ring)
    # mask to circle
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).ellipse([C - 254, C - 254, C + 254, C + 254], fill=255)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out


def glow_layer(draw_fn, color, radius=14):
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(lay), rgba(color, 230))
    return lay.filter(ImageFilter.GaussianBlur(radius))


def compose(base, glyph_fn, glow="#ffffff", rim="#e8d9a8", round_bg=True):
    img = badge(base, rim, round_bg)
    img.alpha_composite(glow_layer(lambda d, c: glyph_fn(d, c, True), glow, 16))
    sh = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glyph_fn(ImageDraw.Draw(sh), (0, 0, 0, 150), True)
    sh = sh.transform(sh.size, Image.AFFINE, (1, 0, -8, 0, 1, -10)).filter(ImageFilter.GaussianBlur(5))
    img.alpha_composite(sh)
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glyph_fn(ImageDraw.Draw(lay), None, False)
    img.alpha_composite(lay)
    return img


def P(d, pts, col, fill):
    d.polygon(pts, fill=col if col else fill)


# --------------------------------------------------------------------------- shapes

def sword(d, c, sil, ang=-45, scale=1.0, cx=C, cy=C, blade="#e8eef5", gold="#e0b84a"):
    L = 300 * scale
    w = 26 * scale
    pts_blade = [(cx - w, cy + 40 * scale), (cx - w, cy - L * 0.62), (cx, cy - L * 0.62 - 46 * scale), (cx + w, cy - L * 0.62), (cx + w, cy + 40 * scale)]
    guard = [(cx - 86 * scale, cy + 40 * scale), (cx + 86 * scale, cy + 40 * scale), (cx + 86 * scale, cy + 66 * scale), (cx - 86 * scale, cy + 66 * scale)]
    grip = [(cx - 14 * scale, cy + 66 * scale), (cx + 14 * scale, cy + 66 * scale), (cx + 14 * scale, cy + 150 * scale), (cx - 14 * scale, cy + 150 * scale)]
    P(d, rot(pts_blade, ang, cx, cy), c, rgba(blade))
    if not sil:
        ridge = [(cx - 4 * scale, cy + 30 * scale), (cx - 4 * scale, cy - L * 0.6), (cx, cy - L * 0.62 - 30 * scale), (cx + 4 * scale, cy - L * 0.6), (cx + 4 * scale, cy + 30 * scale)]
        P(d, rot(ridge, ang, cx, cy), None, rgba("#9fb3c8"))
    P(d, rot(guard, ang, cx, cy), c, rgba(gold))
    P(d, rot(grip, ang, cx, cy), c, rgba("#6b4426"))
    px, py = rot([(cx, cy + 162 * scale)], ang, cx, cy)[0]
    d.ellipse([px - 20 * scale, py - 20 * scale, px + 20 * scale, py + 20 * scale], fill=c if c else rgba(gold))


def shield(d, c, sil, cx=C, cy=C, s=1.0, face="#3f6fb5", trim="#e0b84a"):
    pts = [(cx - 120 * s, cy - 130 * s), (cx + 120 * s, cy - 130 * s), (cx + 120 * s, cy + 10 * s), (cx, cy + 150 * s), (cx - 120 * s, cy + 10 * s)]
    P(d, pts, c, rgba(trim))
    inner = [(cx - 96 * s, cy - 108 * s), (cx + 96 * s, cy - 108 * s), (cx + 96 * s, cy + 2 * s), (cx, cy + 120 * s), (cx - 96 * s, cy + 2 * s)]
    if not sil:
        P(d, inner, None, rgba(face))
        d.rectangle([cx - 14 * s, cy - 90 * s, cx + 14 * s, cy + 90 * s], fill=rgba(trim))
        d.rectangle([cx - 72 * s, cy - 30 * s, cx + 72 * s, cy - 4 * s], fill=rgba(trim))


def bow(d, c, sil):
    col = c if c else rgba("#c08a4a")
    d.arc([C - 210, C - 190, C + 70, C + 190], start=-70, end=70, fill=col, width=30)
    if not sil:
        d.arc([C - 210, C - 190, C + 70, C + 190], start=-70, end=70, fill=rgba("#e0b84a"), width=8)
    top = (C - 70 + 140 * math.cos(math.radians(-70)) * 1.0, C - 180)
    d.line([(C + 18, C - 178), (C + 18, C + 178)], fill=c if c else rgba("#f0f0f0"), width=6)
    arrow(d, c, sil, ang=90, cx=C + 30, cy=C, length=360)


def arrow(d, c, sil, ang=45, cx=C, cy=C, length=340, col="#f2e6c8"):
    shaft = [(cx - 8, cy - length * 0.42), (cx + 8, cy - length * 0.42), (cx + 8, cy + length * 0.42), (cx - 8, cy + length * 0.42)]
    head = [(cx - 32, cy - length * 0.40), (cx, cy - length * 0.55), (cx + 32, cy - length * 0.40)]
    fl1 = [(cx - 8, cy + length * 0.30), (cx - 40, cy + length * 0.46), (cx - 8, cy + length * 0.44)]
    fl2 = [(cx + 8, cy + length * 0.30), (cx + 40, cy + length * 0.46), (cx + 8, cy + length * 0.44)]
    P(d, rot(shaft, ang, cx, cy), c, rgba("#8a5a30"))
    P(d, rot(head, ang, cx, cy), c, rgba("#dfe6ee"))
    P(d, rot(fl1, ang, cx, cy), c, rgba("#d84a4a"))
    P(d, rot(fl2, ang, cx, cy), c, rgba("#d84a4a"))


def staff(d, c, sil, orb="#7fd8ff"):
    P(d, rot([(C - 12, C - 120), (C + 12, C - 120), (C + 12, C + 210), (C - 12, C + 210)], 30), c, rgba("#7a4b2a"))
    ox, oy = rot([(C, C - 150)], 30)[0]
    d.ellipse([ox - 70, oy - 70, ox + 70, oy + 70], fill=c if c else rgba(orb))
    if not sil:
        d.ellipse([ox - 40, oy - 50, ox + 10, oy - 4], fill=rgba("#ffffff", 200))
        for k in range(3):
            a = math.radians(-60 + k * 60)
            d.line([(ox + 80 * math.cos(a), oy + 80 * math.sin(a)), (ox + 110 * math.cos(a), oy + 110 * math.sin(a))], fill=rgba("#e0b84a"), width=10)


def mace(d, c, sil):
    P(d, rot([(C - 14, C - 60), (C + 14, C - 60), (C + 14, C + 200), (C - 14, C + 200)], 35), c, rgba("#7a4b2a"))
    hx, hy = rot([(C, C - 110)], 35)[0]
    for k in range(8):
        a = math.radians(k * 45)
        tip = (hx + 120 * math.cos(a), hy + 120 * math.sin(a))
        b1 = (hx + 60 * math.cos(a + 0.35), hy + 60 * math.sin(a + 0.35))
        b2 = (hx + 60 * math.cos(a - 0.35), hy + 60 * math.sin(a - 0.35))
        P(d, [tip, b1, b2], c, rgba("#cfd6de"))
    d.ellipse([hx - 70, hy - 70, hx + 70, hy + 70], fill=c if c else rgba("#e0b84a"))


def dagger(d, c, sil, ang=-40, cx=C, cy=C, s=0.75):
    sword(d, c, sil, ang, s, cx, cy, blade="#d8e2ec", gold="#9a7cc0")


def flame(d, c, sil, cx=C, cy=C, s=1.0):
    outer = [(cx, cy - 190 * s), (cx + 70 * s, cy - 60 * s), (cx + 120 * s, cy + 40 * s), (cx + 90 * s, cy + 140 * s), (cx, cy + 180 * s), (cx - 90 * s, cy + 140 * s), (cx - 120 * s, cy + 40 * s), (cx - 60 * s, cy - 40 * s), (cx - 30 * s, cy - 110 * s)]
    P(d, outer, c, rgba("#ff7a1a"))
    if not sil:
        mid = [(cx, cy - 100 * s), (cx + 60 * s, cy + 30 * s), (cx + 50 * s, cy + 130 * s), (cx, cy + 160 * s), (cx - 50 * s, cy + 130 * s), (cx - 60 * s, cy + 40 * s)]
        P(d, mid, None, rgba("#ffc23a"))
        core = [(cx, cy + 20 * s), (cx + 30 * s, cy + 100 * s), (cx, cy + 150 * s), (cx - 30 * s, cy + 100 * s)]
        P(d, core, None, rgba("#fff3b0"))


def fireball(d, c, sil):
    for k in range(4):
        t = k / 4
        x = C + 60 - 170 * t
        y = C - 60 + 170 * t
        r = 50 - k * 10
        d.ellipse([x - r + 60 * t, y - r - 60 * t, x + r + 60 * t, y + r - 60 * t], fill=c if c else rgba("#ff8a2a", 220 - k * 40))
    d.ellipse([C - 20, C - 140, C + 140, C + 20], fill=c if c else rgba("#ff6a10"))
    if not sil:
        d.ellipse([C + 10, C - 110, C + 110, C - 10], fill=rgba("#ffd24a"))
        d.ellipse([C + 40, C - 90, C + 90, C - 40], fill=rgba("#fff6c8"))


def snowflake(d, c, sil):
    col = c if c else rgba("#e6f6ff")
    for k in range(6):
        a = math.radians(k * 60)
        ex, ey = C + 190 * math.cos(a), C + 190 * math.sin(a)
        d.line([(C, C), (ex, ey)], fill=col, width=26)
        for t in (0.5, 0.75):
            bx, by = C + 190 * t * math.cos(a), C + 190 * t * math.sin(a)
            for sgn in (-1, 1):
                b = a + sgn * math.radians(45)
                d.line([(bx, by), (bx + 60 * math.cos(b), by + 60 * math.sin(b))], fill=col, width=18)
    d.ellipse([C - 34, C - 34, C + 34, C + 34], fill=c if c else rgba("#9fdcff"))


def lightning(d, c, sil):
    pts = [(C + 40, C - 210), (C - 90, C + 10), (C - 10, C + 10), (C - 60, C + 210), (C + 100, C - 40), (C + 10, C - 40), (C + 80, C - 210)]
    P(d, pts, c, rgba("#ffe45a"))
    if not sil:
        inner = [(C + 40, C - 170), (C - 50, C - 5), (C + 10, C - 5), (C - 20, C + 140), (C + 70, C - 25), (C + 5, C - 25)]
        P(d, inner, None, rgba("#fffbe0"))


def wind(d, c, sil):
    col = c if c else rgba("#bff5e6")
    for k, (r, off) in enumerate([(170, 0), (120, 40), (80, 70)]):
        d.arc([C - r - 40 + off, C - r, C + r - 40 + off, C + r], start=200, end=20, fill=col, width=24 - k * 4)
    d.line([(C - 190, C + 120), (C + 140, C + 120)], fill=col, width=18)
    d.line([(C - 150, C + 170), (C + 60, C + 170)], fill=col, width=14)


def stone_spike(d, c, sil):
    for (x, h, w) in [(-110, 220, 70), (0, 300, 90), (110, 240, 70)]:
        P(d, [(C + x - w, C + 190), (C + x, C + 190 - h - 10), (C + x + w, C + 190)], c, rgba("#b08a5a"))
        if not sil:
            P(d, [(C + x, C + 190), (C + x, C + 190 - h), (C + x + w, C + 190)], None, rgba("#8a6a40"))


def holy_light(d, c, sil):
    col = c if c else rgba("#fff3a0")
    for k in range(12):
        a = math.radians(k * 30)
        r1, r2 = 90, 210 if k % 2 == 0 else 160
        d.polygon([(C + r1 * math.cos(a - 0.12), C + r1 * math.sin(a - 0.12)), (C + r2 * math.cos(a), C + r2 * math.sin(a)), (C + r1 * math.cos(a + 0.12), C + r1 * math.sin(a + 0.12))], fill=col)
    d.ellipse([C - 90, C - 90, C + 90, C + 90], fill=c if c else rgba("#ffe066"))
    if not sil:
        d.rectangle([C - 14, C - 60, C + 14, C + 60], fill=rgba("#ffffff"))
        d.rectangle([C - 44, C - 26, C + 44, C + 2], fill=rgba("#ffffff"))


def holy_lance(d, c, sil):
    pts = [(C - 10, C + 210), (C - 10, C - 110), (C - 40, C - 110), (C, C - 220), (C + 40, C - 110), (C + 10, C - 110), (C + 10, C + 210)]
    P(d, rot(pts, 35), c, rgba("#fff1a8"))
    if not sil:
        P(d, rot([(C - 50, C - 90), (C + 50, C - 90), (C + 50, C - 70), (C - 50, C - 70)], 35), None, rgba("#e0b84a"))


def heal(d, c, sil):
    col = c if c else rgba("#8dff9a")
    d.rounded_rectangle([C - 46, C - 160, C + 46, C + 160], 26, fill=col)
    d.rounded_rectangle([C - 160, C - 46, C + 160, C + 46], 26, fill=col)
    if not sil:
        d.rounded_rectangle([C - 22, C - 136, C + 22, C + 136], 14, fill=rgba("#e8ffe8"))
        d.rounded_rectangle([C - 136, C - 22, C + 136, C + 22], 14, fill=rgba("#e8ffe8"))
        for (x, y, r) in [(140, -140, 22), (-150, 130, 16), (160, 120, 12)]:
            d.ellipse([C + x - r, C + y - r, C + x + r, C + y + r], fill=rgba("#ffffff"))


def rage(d, c, sil):
    col = c if c else rgba("#ff5a4a")
    for k, x in enumerate([-100, 0, 100]):
        y0 = C + 150 - (40 if k == 1 else 0)
        d.polygon([(C + x - 60, y0 - 80), (C + x, y0 - 190), (C + x + 60, y0 - 80), (C + x + 26, y0 - 80), (C + x + 26, y0), (C + x - 26, y0), (C + x - 26, y0 - 80)], fill=col)


def aegis(d, c, sil):
    shield(d, c, sil, face="#3a8fd0", trim="#f4e3a0")
    if not sil:
        d.arc([C - 200, C - 200, C + 200, C + 200], 200, 340, fill=rgba("#bfefff"), width=14)


def taunt(d, c, sil):
    col = c if c else rgba("#ffb03a")
    d.ellipse([C - 90, C - 120, C + 90, C + 60], fill=col)
    if not sil:
        d.ellipse([C - 50, C - 30, C + 50, C + 40], fill=rgba("#5a1a10"))
        d.ellipse([C - 55, C - 90, C - 20, C - 55], fill=rgba("#ffffff"))
        d.ellipse([C + 20, C - 90, C + 55, C - 55], fill=rgba("#ffffff"))
    for k in range(3):
        r = 140 + k * 40
        d.arc([C - r, C - r - 30, C + r, C + r - 30], 300, 360, fill=col, width=14)
        d.arc([C - r, C - r - 30, C + r, C + r - 30], 180, 240, fill=col, width=14)


def vanish(d, c, sil):
    col = c if c else rgba("#c9b6ff", 220)
    d.ellipse([C - 90, C - 190, C + 90, C - 20], fill=col)
    d.polygon([(C - 90, C - 100), (C + 90, C - 100), (C + 120, C + 180), (C + 60, C + 140), (C, C + 190), (C - 60, C + 140), (C - 120, C + 180)], fill=col)
    if not sil:
        d.ellipse([C - 50, C - 130, C - 15, C - 85], fill=rgba("#2a1a40"))
        d.ellipse([C + 15, C - 130, C + 50, C - 85], fill=rgba("#2a1a40"))


def poison(d, c, sil):
    col = c if c else rgba("#8ee05a")
    d.ellipse([C - 120, C - 40, C + 120, C + 200], fill=col)
    d.polygon([(C - 104, C + 30), (C, C - 210), (C + 104, C + 30)], fill=col)
    if not sil:
        d.ellipse([C - 70, C + 30, C - 20, C + 80], fill=rgba("#2a4a1a"))
        d.ellipse([C + 20, C + 30, C + 70, C + 80], fill=rgba("#2a4a1a"))
        d.rectangle([C - 40, C + 110, C + 40, C + 130], fill=rgba("#2a4a1a"))
        d.ellipse([C - 70, C - 40, C - 30, C], fill=rgba("#e8ffd0", 200))


def meteor(d, c, sil):
    col = c if c else rgba("#ff9a3a", 200)
    for k in range(5):
        off = (k - 2) * 26
        d.line([(C - 200 + off, C - 200 - off), (C + 20 + off, C + 20 - off)], fill=col, width=18 - abs(k - 2) * 4)
    d.ellipse([C - 10, C - 10, C + 190, C + 190], fill=c if c else rgba("#8a4a2a"))
    if not sil:
        d.ellipse([C + 20, C + 20, C + 170, C + 170], fill=rgba("#ff7a20"))
        d.ellipse([C + 60, C + 50, C + 120, C + 110], fill=rgba("#ffd26a"))


def summon(d, c, sil):
    col = c if c else rgba("#c48aff")
    d.ellipse([C - 200, C - 200, C + 200, C + 200], outline=col, width=16)
    d.ellipse([C - 150, C - 150, C + 150, C + 150], outline=col, width=8)
    pts = [(C + 180 * math.cos(math.radians(-90 + k * 144)), C + 180 * math.sin(math.radians(-90 + k * 144))) for k in range(6)]
    d.line(pts, fill=col, width=12)


def deadeye(d, c, sil):
    col = c if c else rgba("#ff6a6a")
    d.ellipse([C - 170, C - 170, C + 170, C + 170], outline=col, width=18)
    d.ellipse([C - 90, C - 90, C + 90, C + 90], outline=col, width=12)
    for (a, b) in [((C, C - 220), (C, C - 110)), ((C, C + 110), (C, C + 220)), ((C - 220, C), (C - 110, C)), ((C + 110, C), (C + 220, C))]:
        d.line([a, b], fill=col, width=16)
    d.ellipse([C - 24, C - 24, C + 24, C + 24], fill=col)


def arrow_rain(d, c, sil):
    for (x, y) in [(-120, -60), (0, -110), (120, -50), (-60, 60), (70, 70)]:
        arrow(d, c, sil, ang=180, cx=C + x, cy=C + y, length=200)


def sanctuary(d, c, sil):
    col = c if c else rgba("#ffe9a0")
    d.chord([C - 200, C - 160, C + 200, C + 240], 180, 360, fill=col)
    if not sil:
        d.chord([C - 170, C - 130, C + 170, C + 210], 180, 360, fill=rgba("#fff8dc"))
        d.rectangle([C - 14, C - 100, C + 14, C + 30], fill=rgba("#e0b84a"))
        d.rectangle([C - 50, C - 60, C + 50, C - 34], fill=rgba("#e0b84a"))
    d.rectangle([C - 220, C + 40, C + 220, C + 70], fill=c if c else rgba("#e0b84a"))


def palms(d, c, sil):
    col = c if c else rgba("#ffd2a0")
    d.rounded_rectangle([C - 100, C - 40, C + 100, C + 170], 50, fill=col)
    for k, x in enumerate([-75, -25, 25, 75]):
        h = [150, 190, 180, 140][k]
        d.rounded_rectangle([C + x - 24, C - h, C + x + 24, C + 10], 24, fill=col)
    d.rounded_rectangle([C - 170, C - 10, C - 80, C + 50], 28, fill=col)
    if not sil:
        for r in (210, 240):
            d.arc([C - r, C - r, C + r, C + r], 200, 340, fill=rgba("#fff0c0"), width=8)


def shield_bash(d, c, sil):
    shield(d, c, sil, cx=C - 30, cy=C + 10, s=0.85)
    col = c if c else rgba("#ffd24a")
    for k in range(4):
        a = math.radians(-60 + k * 40)
        d.line([(C + 120 + 30 * math.cos(a), C + 30 * math.sin(a)), (C + 120 + 110 * math.cos(a), C + 110 * math.sin(a))], fill=col, width=16)


def dash(d, c, sil):
    col = c if c else rgba("#bfefff")
    for k in range(3):
        x = C - 140 + k * 100
        d.polygon([(x, C - 140), (x + 110, C), (x, C + 140), (x + 40, C + 140), (x + 150, C), (x + 40, C - 140)], fill=col)


def spin(d, c, sil):
    col = c if c else rgba("#e8f6ff")
    for k in range(3):
        a0 = k * 120
        d.arc([C - 200, C - 200, C + 200, C + 200], a0 + 10, a0 + 100, fill=col, width=30)
        ax = C + 200 * math.cos(math.radians(a0 + 100))
        ay = C + 200 * math.sin(math.radians(a0 + 100))
        b = math.radians(a0 + 100 + 90)
        d.polygon([(ax + 40 * math.cos(b), ay + 40 * math.sin(b)), (ax - 36 * math.cos(b - 1.5), ay - 36 * math.sin(b - 1.5)), (ax + 36 * math.cos(b - 1.5), ay + 36 * math.sin(b - 1.5))], fill=col)
    sword(d, c, sil, ang=-45, scale=0.55)


def flurry(d, c, sil):
    col = c if c else rgba("#e6f0ff")
    for k in range(5):
        y = C - 160 + k * 80
        d.line([(C - 180, y + 60), (C + 180, y - 60)], fill=col, width=20 - abs(k - 2) * 3)


def crossed_swords(d, c, sil):
    sword(d, c, sil, ang=-40, scale=0.85, cx=C - 30)
    sword(d, c, sil, ang=40, scale=0.85, cx=C + 30)


def daggers(d, c, sil):
    dagger(d, c, sil, ang=-30, cx=C - 50)
    dagger(d, c, sil, ang=30, cx=C + 50)


def dark_rose(d, c, sil):
    col = c if c else rgba("#b0203a")
    for k in range(6):
        a = math.radians(k * 60)
        x, y = C + 80 * math.cos(a), C - 30 + 80 * math.sin(a)
        d.ellipse([x - 80, y - 80, x + 80, y + 80], fill=col)
    if not sil:
        d.ellipse([C - 60, C - 90, C + 60, C + 30], fill=rgba("#7a0e22"))
        d.ellipse([C - 26, C - 56, C + 26, C - 4], fill=rgba("#40060f"))
    d.line([(C, C + 70), (C - 20, C + 220)], fill=c if c else rgba("#2f6a2a"), width=18)


def holy(d, c, sil):
    holy_light(d, c, sil)


def fire(d, c, sil):
    flame(d, c, sil)


# ---- menu / util

def person(d, c, sil):
    col = c if c else rgba("#e8f2ff")
    d.ellipse([C - 70, C - 190, C + 70, C - 50], fill=col)
    d.chord([C - 160, C - 30, C + 160, C + 290], 180, 360, fill=col)


def bag(d, c, sil):
    col = c if c else rgba("#c8894a")
    d.rounded_rectangle([C - 160, C - 90, C + 160, C + 190], 60, fill=col)
    d.arc([C - 80, C - 200, C + 80, C - 40], 180, 360, fill=c if c else rgba("#8a5a30"), width=26)
    if not sil:
        d.rounded_rectangle([C - 110, C - 20, C + 110, C + 70], 24, fill=rgba("#a86e38"))
        d.rectangle([C - 24, C - 10, C + 24, C + 40], fill=rgba("#e0b84a"))


def book(d, c, sil):
    col = c if c else rgba("#5a7fd0")
    d.polygon([(C - 190, C - 140), (C - 10, C - 110), (C - 10, C + 170), (C - 190, C + 140)], fill=col)
    d.polygon([(C + 190, C - 140), (C + 10, C - 110), (C + 10, C + 170), (C + 190, C + 140)], fill=col)
    if not sil:
        for k in range(4):
            y = C - 70 + k * 50
            d.line([(C - 160, y - 10), (C - 40, y + 8)], fill=rgba("#e8eeff"), width=8)
            d.line([(C + 160, y - 10), (C + 40, y + 8)], fill=rgba("#e8eeff"), width=8)


def scroll(d, c, sil):
    col = c if c else rgba("#f0dcae")
    d.rectangle([C - 130, C - 150, C + 130, C + 150], fill=col)
    d.rounded_rectangle([C - 160, C - 190, C + 160, C - 130], 30, fill=c if c else rgba("#c8a060"))
    d.rounded_rectangle([C - 160, C + 130, C + 160, C + 190], 30, fill=c if c else rgba("#c8a060"))
    if not sil:
        for k in range(5):
            y = C - 90 + k * 45
            d.line([(C - 90, y), (C + 90 - (k % 2) * 40, y)], fill=rgba("#7a5a30"), width=10)
        d.text((C + 60, C - 110), "!", fill=rgba("#d04040"))


def mapi(d, c, sil):
    col = c if c else rgba("#e8d8a8")
    pts = [(C - 200, C - 140), (C - 70, C - 180), (C + 70, C - 140), (C + 200, C - 180), (C + 200, C + 140), (C + 70, C + 180), (C - 70, C + 140), (C - 200, C + 180)]
    d.polygon(pts, fill=col)
    if not sil:
        d.line([(C - 70, C - 180), (C - 70, C + 140)], fill=rgba("#b09a68"), width=8)
        d.line([(C + 70, C - 140), (C + 70, C + 180)], fill=rgba("#b09a68"), width=8)
        d.line([(C - 160, C + 80), (C - 40, C - 20), (C + 40, C + 40), (C + 150, C - 80)], fill=rgba("#d04040"), width=10)
        d.ellipse([C + 130, C - 100, C + 170, C - 60], fill=rgba("#d04040"))


def gear(d, c, sil):
    col = c if c else rgba("#cfd8e2")
    for k in range(8):
        a = math.radians(k * 45)
        d.polygon(rot([(C - 34, C - 200), (C + 34, C - 200), (C + 44, C - 130), (C - 44, C - 130)], k * 45), fill=col)
    d.ellipse([C - 150, C - 150, C + 150, C + 150], fill=col)
    d.ellipse([C - 60, C - 60, C + 60, C + 60], fill=(0, 0, 0, 0) if not sil else col)
    if not sil:
        d.ellipse([C - 60, C - 60, C + 60, C + 60], fill=rgba("#3a4a5a"))


def door(d, c, sil):
    col = c if c else rgba("#a8703a")
    d.rounded_rectangle([C - 120, C - 190, C + 120, C + 200], 40, fill=col)
    if not sil:
        d.rounded_rectangle([C - 90, C - 160, C + 90, C + 200], 30, fill=rgba("#6a4020"))
        d.ellipse([C + 40, C + 10, C + 70, C + 40], fill=rgba("#e0b84a"))
    d.polygon([(C + 150, C - 40), (C + 230, C + 10), (C + 150, C + 60)], fill=c if c else rgba("#ff8080"))


def group(d, c, sil):
    for (x, s, k) in [(-110, 0.7, "#bcd4f0"), (110, 0.7, "#bcd4f0"), (0, 0.9, "#e8f2ff")]:
        col = c if c else rgba(k)
        d.ellipse([C + x - 60 * s, C - 150 * s - 20, C + x + 60 * s, C - 30 * s - 20], fill=col)
        d.chord([C + x - 130 * s, C - 10, C + x + 130 * s, C + 260 * s], 180, 360, fill=col)


def chat(d, c, sil):
    col = c if c else rgba("#e8f2ff")
    d.rounded_rectangle([C - 190, C - 150, C + 190, C + 100], 60, fill=col)
    d.polygon([(C - 80, C + 90), (C - 140, C + 190), (C - 10, C + 100)], fill=col)
    if not sil:
        for k in range(3):
            d.ellipse([C - 110 + k * 90, C - 50, C - 70 + k * 90, C - 10], fill=rgba("#4a6a90"))


def potion(d, c, sil, liquid="#e04040"):
    col = c if c else rgba("#e8f4ff", 230)
    d.ellipse([C - 150, C - 70, C + 150, C + 220], fill=col)
    d.rectangle([C - 50, C - 190, C + 50, C - 40], fill=col)
    if not sil:
        d.chord([C - 130, C - 50, C + 130, C + 200], 10, 170, fill=rgba(liquid))
        d.rectangle([C - 60, C - 220, C + 60, C - 180], fill=rgba("#8a5a30"))
        d.ellipse([C - 100, C - 30, C - 50, C + 30], fill=rgba("#ffffff", 200))
    else:
        d.rectangle([C - 60, C - 220, C + 60, C - 180], fill=col)


def plus(d, c, sil):
    col = c if c else rgba("#cfd8e2", 200)
    d.rounded_rectangle([C - 26, C - 120, C + 26, C + 120], 20, fill=col)
    d.rounded_rectangle([C - 120, C - 26, C + 120, C + 26], 20, fill=col)


def runner(d, c, sil):
    col = c if c else rgba("#e8f6ff")
    d.ellipse([C + 20, C - 200, C + 100, C - 120], fill=col)
    d.line([(C + 50, C - 110), (C - 10, C + 40)], fill=col, width=40)
    d.line([(C - 10, C + 40), (C + 80, C + 110), (C + 60, C + 200)], fill=col, width=34)
    d.line([(C - 10, C + 40), (C - 90, C + 120), (C - 170, C + 110)], fill=col, width=34)
    d.line([(C + 40, C - 80), (C + 130, C - 20)], fill=col, width=28)
    d.line([(C + 40, C - 80), (C - 50, C - 40)], fill=col, width=28)
    for k in range(3):
        d.line([(C - 220, C - 120 + k * 60), (C - 120, C - 120 + k * 60)], fill=col, width=12)


def gift(d, c, sil):
    col = c if c else rgba("#e04a6a")
    d.rectangle([C - 170, C - 40, C + 170, C + 190], fill=col)
    d.rectangle([C - 190, C - 110, C + 190, C - 30], fill=c if c else rgba("#f0607e"))
    if not sil:
        d.rectangle([C - 26, C - 110, C + 26, C + 190], fill=rgba("#ffd24a"))
        d.rectangle([C - 190, C - 82, C + 190, C - 58], fill=rgba("#ffd24a"))
    lc = c if c else rgba("#ffd24a")
    d.ellipse([C - 130, C - 210, C - 10, C - 110], outline=lc, width=24)
    d.ellipse([C + 10, C - 210, C + 130, C - 110], outline=lc, width=24)


def coins(d, c, sil):
    for k, (x, y) in enumerate([(-80, 80), (60, 110), (-10, 0), (90, -40), (-90, -60)]):
        col = c if c else rgba("#f2c443")
        d.ellipse([C + x - 80, C + y - 50, C + x + 80, C + y + 50], fill=col)
        if not sil:
            d.ellipse([C + x - 60, C + y - 36, C + x + 60, C + y + 30], fill=rgba("#ffdf6a"))
            d.text((C + x - 8, C + y - 14), "G", fill=rgba("#a8781a"))


def scales(d, c, sil):
    col = c if c else rgba("#e8d08a")
    d.rectangle([C - 12, C - 170, C + 12, C + 160], fill=col)
    d.rectangle([C - 110, C + 150, C + 110, C + 190], fill=col)
    d.rectangle([C - 190, C - 140, C + 190, C - 112], fill=col)
    for sx in (-150, 150):
        d.line([(C + sx, C - 120), (C + sx - 60, C + 30)], fill=col, width=8)
        d.line([(C + sx, C - 120), (C + sx + 60, C + 30)], fill=col, width=8)
        d.chord([C + sx - 80, C - 20, C + sx + 80, C + 90], 0, 180, fill=col)
    d.ellipse([C - 30, C - 200, C + 30, C - 140], fill=col)


def bubbles(d, c, sil):
    col1 = c if c else rgba("#a8d0ff")
    col2 = c if c else rgba("#e8f2ff")
    d.rounded_rectangle([C - 200, C - 170, C + 60, C + 20], 50, fill=col1)
    d.polygon([(C - 150, C + 10), (C - 180, C + 90), (C - 90, C + 15)], fill=col1)
    d.rounded_rectangle([C - 60, C - 50, C + 200, C + 140], 50, fill=col2)
    d.polygon([(C + 120, C + 130), (C + 170, C + 210), (C + 60, C + 135)], fill=col2)
    if not sil:
        for k in range(3):
            d.ellipse([C - 10 + k * 60, C + 30, C + 22 + k * 60, C + 62], fill=rgba("#4a6a90"))


def helm(d, c, sil):
    col = c if c else rgba("#b8c4d0")
    d.chord([C - 150, C - 190, C + 150, C + 110], 180, 360, fill=col)
    d.rectangle([C - 150, C - 40, C + 150, C + 120], fill=col)
    if not sil:
        d.rectangle([C - 110, C + 10, C + 110, C + 40], fill=rgba("#2a3440"))
        d.rectangle([C - 14, C + 10, C + 14, C + 120], fill=rgba("#2a3440"))
        d.rectangle([C - 10, C - 200, C + 10, C - 40], fill=rgba("#e0b84a"))
    d.polygon([(C - 20, C - 190), (C, C - 240), (C + 20, C - 190)], fill=c if c else rgba("#d84a4a"))


def chest(d, c, sil):
    col = c if c else rgba("#9aa8b8")
    pts = [(C - 190, C - 150), (C - 70, C - 190), (C, C - 150), (C + 70, C - 190), (C + 190, C - 150), (C + 150, C - 20), (C + 120, C + 190), (C - 120, C + 190), (C - 150, C - 20)]
    d.polygon(pts, fill=col)
    if not sil:
        d.line([(C, C - 150), (C, C + 190)], fill=rgba("#6a7888"), width=10)
        d.arc([C - 120, C - 120, C + 120, C + 60], 20, 160, fill=rgba("#e0b84a"), width=10)


def boots(d, c, sil):
    col = c if c else rgba("#8a5a30")
    for x in (-70, 80):
        d.polygon([(C + x - 60, C - 170), (C + x + 20, C - 170), (C + x + 20, C + 90), (C + x + 100, C + 120), (C + x + 100, C + 180), (C + x - 60, C + 180)], fill=col)
        if not sil:
            d.rectangle([C + x - 60, C - 170, C + x + 20, C - 130], fill=rgba("#c08a4a"))


def ring(d, c, sil):
    col = c if c else rgba("#f2c443")
    d.ellipse([C - 150, C - 80, C + 150, C + 200], outline=col, width=40)
    d.polygon([(C - 60, C - 110), (C, C - 210), (C + 60, C - 110), (C, C - 50)], fill=c if c else rgba("#7fd8ff"))


def jumper(d, c, sil):
    col = c if c else rgba("#e8f6ff")
    d.ellipse([C - 40, C - 220, C + 40, C - 140], fill=col)
    d.line([(C, C - 130), (C, C + 10)], fill=col, width=40)
    d.line([(C, C - 100), (C - 110, C - 170)], fill=col, width=28)
    d.line([(C, C - 100), (C + 110, C - 170)], fill=col, width=28)
    d.line([(C, C + 10), (C - 80, C + 70), (C - 40, C + 120)], fill=col, width=32)
    d.line([(C, C + 10), (C + 80, C + 70), (C + 40, C + 120)], fill=col, width=32)
    d.arc([C - 170, C + 120, C + 170, C + 230], 200, 340, fill=col, width=14)
    d.polygon([(C - 30, C + 200), (C, C + 160), (C + 30, C + 200)], fill=col)


def wing(d, c, sil):
    """Sayap terbentang: empat bulu besar mengipas."""
    col = c if c else rgba("#f4f8ff")
    root = (C - 150, C + 120)
    for k, (ang, ln, w) in enumerate([(-62, 330, 54), (-40, 350, 52), (-18, 320, 48), (6, 260, 42)]):
        r = math.radians(ang)
        dx, dy = math.cos(r), math.sin(r)
        tip = (root[0] + dx * ln, root[1] + dy * ln)
        nx, ny = -dy * w, dx * w
        m = (root[0] + dx * ln * 0.55, root[1] + dy * ln * 0.55)
        fill = col if c else mix(rgba("#ffffff"), rgba("#9cc4ea"), k * 0.22)
        d.polygon([root, (m[0] + nx, m[1] + ny), tip, (m[0] - nx, m[1] - ny)], fill=fill)
    d.ellipse([root[0] - 34, root[1] - 34, root[0] + 34, root[1] + 34], fill=col)


def chevrons(d, c, sil, up=True):
    col = c if c else rgba("#eafff2" if up else "#e2f2ff")
    k = 1 if up else -1
    for oy in (-70, 70):
        y = C + oy
        d.line([(C - 130, y + 55 * k), (C, y - 65 * k), (C + 130, y + 55 * k)], fill=col, width=44, joint="curve")


def horse(d, c, sil):
    col = c if c else rgba("#c8894a")
    d.polygon([(C - 60, C + 210), (C - 90, C + 20), (C - 40, C - 120), (C + 40, C - 190), (C + 170, C - 120), (C + 190, C - 60),
               (C + 120, C - 40), (C + 60, C - 40), (C + 40, C + 40), (C + 90, C + 210)], fill=col)
    d.polygon([(C + 30, C - 180), (C + 10, C - 250), (C + 70, C - 185)], fill=col)
    if not sil:
        d.polygon([(C - 40, C - 120), (C + 40, C - 190), (C + 20, C - 150), (C - 70, C + 40), (C - 100, C + 30)], fill=rgba("#5a3a20"))
        d.ellipse([C + 80, C - 140, C + 110, C - 110], fill=rgba("#1a1a1a"))


# ---- bahan (TAS)

def herb(d, c, sil):
    col = c if c else rgba("#5cc060")
    d.line([(C, C + 200), (C, C - 60)], fill=c if c else rgba("#3a7a30"), width=20)
    for (ang, y, s) in [(-40, C - 40, 1.0), (40, C + 20, 0.9), (-35, C + 90, 0.8), (0, C - 140, 0.85)]:
        leaf = [(C, y), (C - 70 * s, y - 60 * s), (C - 150 * s, y - 40 * s), (C - 90 * s, y + 20 * s)]
        d.polygon(rot(leaf, ang, C, y), fill=col)
        d.polygon(rot([(2 * C - x, yy) for (x, yy) in leaf], -ang, C, y), fill=col)


def ore(d, c, sil):
    col = c if c else rgba("#8a6a50")
    d.polygon([(C - 190, C + 120), (C - 140, C - 60), (C - 30, C - 150), (C + 120, C - 110), (C + 200, C + 40), (C + 130, C + 170), (C - 90, C + 180)], fill=col)
    if not sil:
        for (x, y, r) in [(-60, -40, 42), (60, 20, 34), (-10, 90, 30), (110, -60, 26)]:
            d.ellipse([C + x - r, C + y - r, C + x + r, C + y + r], fill=rgba("#e08a4a"))
            d.ellipse([C + x - r / 2, C + y - r / 2, C + x, C + y], fill=rgba("#ffd0a0"))


def gem(d, c, sil):
    col = c if c else rgba("#7fd8ff")
    d.polygon([(C - 170, C - 60), (C - 90, C - 170), (C + 90, C - 170), (C + 170, C - 60), (C, C + 200)], fill=col)
    if not sil:
        d.polygon([(C - 90, C - 170), (C - 40, C - 60), (C + 40, C - 60), (C + 90, C - 170)], fill=rgba("#c8f0ff"))
        d.line([(C - 170, C - 60), (C + 170, C - 60)], fill=rgba("#4aa0d8"), width=8)
        d.polygon([(C - 40, C - 60), (C + 40, C - 60), (C, C + 200)], fill=rgba("#a8e4ff"))


def pelt(d, c, sil):
    col = c if c else rgba("#a8784a")
    d.polygon([(C - 120, C - 170), (C + 120, C - 170), (C + 200, C - 60), (C + 140, C + 40), (C + 170, C + 180), (C, C + 130), (C - 170, C + 180), (C - 140, C + 40), (C - 200, C - 60)], fill=col)
    if not sil:
        for k in range(5):
            d.line([(C - 80 + k * 40, C - 120), (C - 90 + k * 40, C + 60)], fill=rgba("#7a5030"), width=8)


def fang(d, c, sil):
    col = c if c else rgba("#f2ead8")
    d.polygon([(C - 110, C - 170), (C + 60, C - 150), (C + 40, C - 40), (C - 10, C + 210), (C - 70, C - 40)], fill=col)
    d.polygon([(C + 80, C - 120), (C + 190, C - 100), (C + 170, C - 20), (C + 130, C + 130), (C + 100, C - 20)], fill=col)
    if not sil:
        d.line([(C - 70, C - 130), (C - 20, C + 120)], fill=rgba("#c8b898"), width=8)


def blob(d, c, sil):
    col = c if c else rgba("#6ad0ff", 230)
    d.chord([C - 190, C - 160, C + 190, C + 240], 180, 360, fill=col)
    d.rectangle([C - 190, C + 40, C + 190, C + 160], fill=col)
    d.ellipse([C - 190, C + 100, C + 190, C + 200], fill=col)
    if not sil:
        d.ellipse([C - 110, C - 80, C - 40, C - 10], fill=rgba("#ffffff", 220))
        d.ellipse([C - 70, C + 20, C - 30, C + 60], fill=rgba("#1a3a5a"))
        d.ellipse([C + 30, C + 20, C + 70, C + 60], fill=rgba("#1a3a5a"))


def badge_icon(d, c, sil):
    col = c if c else rgba("#e0b84a")
    d.ellipse([C - 150, C - 150, C + 150, C + 150], fill=col)
    d.polygon([(C - 90, C + 110), (C - 140, C + 230), (C - 70, C + 200), (C - 30, C + 240), (C - 20, C + 130)], fill=c if c else rgba("#c04040"))
    d.polygon([(C + 90, C + 110), (C + 140, C + 230), (C + 70, C + 200), (C + 30, C + 240), (C + 20, C + 130)], fill=c if c else rgba("#c04040"))
    if not sil:
        d.ellipse([C - 100, C - 100, C + 100, C + 100], fill=rgba("#a8781a"))
        star = [(C + 80 * math.cos(math.radians(-90 + k * 36)) * (1 if k % 2 == 0 else 0.45), C + 80 * math.sin(math.radians(-90 + k * 36)) * (1 if k % 2 == 0 else 0.45)) for k in range(10)]
        d.polygon(star, fill=rgba("#ffe08a"))


def revive(d, c, sil):
    """Gulungan dengan sayap dan nyala kehidupan."""
    col = c if c else rgba("#f6e3b0")
    for m in (-1, 1):
        for k in range(3):
            d.polygon([(C + m * 90, C + 40 - k * 46), (C + m * (225 - k * 22), C - 50 - k * 52), (C + m * (200 - k * 20), C + 26 - k * 46), (C + m * 100, C + 70 - k * 40)], fill=c if c else rgba("#ffffff", 235))
    d.rounded_rectangle([C - 100, C - 150, C + 100, C + 160], 14, fill=col)
    d.rounded_rectangle([C - 130, C - 190, C + 130, C - 135], 26, fill=c if c else rgba("#d9a441"))
    d.rounded_rectangle([C - 130, C + 140, C + 130, C + 195], 26, fill=c if c else rgba("#d9a441"))
    if not sil:
        d.polygon([(C, C - 105), (C + 58, C + 10), (C + 44, C + 78), (C, C + 104), (C - 44, C + 78), (C - 58, C + 10)], fill=rgba("#ff7a3c"))
        d.polygon([(C, C - 20), (C + 28, C + 40), (C, C + 88), (C - 28, C + 40)], fill=rgba("#ffe27a"))


def crown(d, c, sil):
    col = c if c else rgba("#f2c443")
    d.polygon([(C - 190, C - 120), (C - 100, C), (C, C - 170), (C + 100, C), (C + 190, C - 120), (C + 160, C + 130), (C - 160, C + 130)], fill=col)
    if not sil:
        d.rectangle([C - 160, C + 90, C + 160, C + 130], fill=rgba("#c8941a"))
        for x in (-90, 0, 90):
            d.ellipse([C + x - 22, C + 88, C + x + 22, C + 132], fill=rgba("#d04040"))


def twig(d, c, sil):
    col = c if c else rgba("#8a6a40")
    d.line([(C - 170, C + 170), (C + 150, C - 150)], fill=col, width=40)
    d.line([(C - 20, C + 20), (C - 130, C - 110)], fill=col, width=26)
    d.line([(C + 60, C - 60), (C + 170, C - 10)], fill=col, width=22)
    if not sil:
        for (x, y) in [(-150, -130), (170, -20), (150, -170)]:
            d.ellipse([C + x - 40, C + y - 30, C + x + 40, C + y + 30], fill=rgba("#6ac060"))


# --- lambang bangunan untuk peta
def anvil(d, c, sil):
    k = c if c else rgba("#d8e2ee")
    P(d, [(C - 230, C - 70), (C - 90, C - 110), (C + 200, C - 110), (C + 200, C - 40), (C + 80, C - 10), (C + 60, C + 70), (C + 130, C + 120), (C + 130, C + 170), (C - 110, C + 170), (C - 110, C + 120), (C - 40, C + 70), (C - 60, C)], c, k)


def gavel(d, c, sil):
    k = lambda h: c if c else rgba(h)
    P(d, [(C - 40, C - 20), (C + 5, C - 65), (C + 215, C + 145), (C + 170, C + 190)], c, k("#c08a50"))
    P(d, [(C - 190, C - 60), (C - 20, C - 230), (C + 60, C - 150), (C - 110, C + 20)], c, k("#ffd9a0"))
    d.rounded_rectangle([C - 220, C + 130, C + 60, C + 190], 18, fill=k("#c08a50"))


def bed(d, c, sil):
    k = lambda h: c if c else rgba(h)
    d.rounded_rectangle([C - 220, C - 10, C + 220, C + 90], 24, fill=k("#7fa8e0"))
    d.rounded_rectangle([C - 220, C - 90, C - 60, C + 10], 24, fill=k("#f4f4f4"))
    d.rectangle([C - 240, C - 150, C - 205, C + 160], fill=k("#c08a50"))
    d.rectangle([C + 205, C - 40, C + 240, C + 160], fill=k("#c08a50"))
    d.rectangle([C - 220, C + 85, C + 220, C + 115], fill=k("#c08a50"))


def mug(d, c, sil):
    k = lambda h: c if c else rgba(h)
    d.arc([C + 60, C - 60, C + 220, C + 110], -90, 90, fill=k("#d09850"), width=40)
    d.rounded_rectangle([C - 150, C - 90, C + 110, C + 170], 30, fill=k("#d09850"))
    for i, x in enumerate((-110, -30, 50)):
        d.ellipse([C + x - 60, C - 160 - (i % 2) * 20, C + x + 60, C - 50], fill=k("#fff6e0"))


def anchor(d, c, sil):
    k = c if c else rgba("#d8f0ff")
    d.ellipse([C - 50, C - 210, C + 50, C - 110], outline=k, width=28)
    d.rectangle([C - 18, C - 115, C + 18, C + 170], fill=k)
    d.rectangle([C - 110, C - 70, C + 110, C - 36], fill=k)
    d.arc([C - 190, C - 130, C + 190, C + 190], 15, 165, fill=k, width=36)


def temple(d, c, sil):
    k = lambda h: c if c else rgba(h)
    P(d, [(C - 210, C - 40), (C, C - 200), (C + 210, C - 40)], c, k("#ffe9a8"))
    for x in (-150, -50, 50, 150):
        d.rectangle([C + x - 22, C - 30, C + x + 22, C + 120], fill=k("#fff6da"))
    d.rectangle([C - 210, C + 120, C + 210, C + 165], fill=k("#ffe9a8"))


def house_i(d, c, sil):
    k = lambda h: c if c else rgba(h)
    P(d, [(C - 220, C - 10), (C, C - 190), (C + 220, C - 10)], c, k("#e08060"))
    d.rectangle([C - 150, C - 10, C + 150, C + 165], fill=k("#f4e6cc"))
    d.rectangle([C - 40, C + 50, C + 40, C + 165], fill=k("#805030"))


GLYPHS = {
    # name: (fn, badge colour, glow)
    "crossed_swords": (crossed_swords, "#3b4f6e", "#cfe6ff"),
    "sword": (lambda d, c, s: sword(d, c, s), "#3b4f6e", "#cfe6ff"),
    "shield": (lambda d, c, s: shield(d, c, s), "#2f4f7a", "#bfe0ff"),
    "daggers": (daggers, "#3d2c58", "#d9c2ff"),
    "fire": (fire, "#6a2410", "#ffb060"),
    "arrow": (lambda d, c, s: arrow(d, c, s), "#2f5a3a", "#d0ffd8"),
    "holy": (holy, "#6a5418", "#fff0a0"),
    "spin": (spin, "#34506e", "#d8f0ff"),
    "heal": (heal, "#1e5a34", "#b0ffb8"),
    "wind_blade": (wind, "#1e5a52", "#c0fff0"),
    "fireball": (fireball, "#6a2410", "#ffb060"),
    "snowflake": (snowflake, "#1e4a78", "#d0f0ff"),
    "stone_spike": (stone_spike, "#5a4022", "#f0d0a0"),
    "lightning": (lightning, "#4a3a78", "#fff4a0"),
    "holy_lance": (holy_lance, "#6a5418", "#fff0a0"),
    "dark_rose": (dark_rose, "#3a0e1e", "#ff7090"),
    "flurry": (flurry, "#34506e", "#d8f0ff"),
    "rage": (rage, "#6a1a14", "#ffa080"),
    "aegis": (aegis, "#1e4a78", "#bfefff"),
    "taunt": (taunt, "#6a3a10", "#ffd080"),
    "vanish": (vanish, "#2e2450", "#d8c8ff"),
    "poison": (poison, "#2a4a1a", "#c8ff90"),
    "meteor": (meteor, "#5a2410", "#ffb060"),
    "summon": (summon, "#3a1e5a", "#e0b8ff"),
    "deadeye": (deadeye, "#5a1e1e", "#ffb0b0"),
    "arrow_rain": (arrow_rain, "#2f5a3a", "#d0ffd8"),
    "sanctuary": (sanctuary, "#6a5418", "#fff0a0"),
    "palms": (palms, "#6a4a22", "#ffe0b0"),
    "shield_bash": (shield_bash, "#2f4f7a", "#ffe080"),
    "holy_light": (holy_light, "#6a5418", "#fff0a0"),
    "dash": (dash, "#1e4a60", "#d0f6ff"),
}

WEAPONS = {
    "atk_swordsman": (lambda d, c, s: sword(d, c, s, ang=-40, scale=1.15), "#7a2a1a", "#ffd0a0"),
    "atk_knight": (lambda d, c, s: (shield(d, c, s, cx=C - 50, cy=C + 30, s=0.8), sword(d, c, s, ang=35, scale=0.9, cx=C + 40)), "#2a3a6a", "#cfe0ff"),
    "atk_assassin": (daggers, "#3d2c58", "#d9c2ff"),
    "atk_archer": (bow, "#2f5a3a", "#d0ffd8"),
    "atk_mage": (staff, "#2e2a6a", "#a8e8ff"),
    "atk_cleric": (mace, "#6a5418", "#fff0a0"),
}

MENU = {
    "menu_status": (person, "#2a3e5c", "#d8ecff"),
    "menu_bag": (bag, "#4a3420", "#ffd8a0"),
    "menu_skill": (book, "#22305a", "#c8d8ff"),
    "menu_quest": (scroll, "#4a3a20", "#ffe8b0"),
    "menu_map": (mapi, "#3a3a24", "#fff0c0"),
    "menu_gfx": (gear, "#2a3440", "#e0e8f0"),
    "menu_exit": (door, "#4a2420", "#ffb0a0"),
    "menu_party": (group, "#24384e", "#d8ecff"),
    "menu_chat": (chat, "#24384e", "#d8ecff"),
    "potion_hp": (lambda d, c, s: potion(d, c, s, "#e03a3a"), "#3a1414", "#ff9090"),
    "potion_elixir": (lambda d, c, s: potion(d, c, s, "#f0b32e"), "#3a2c0e", "#ffe08a"),
    "potion_tonic": (lambda d, c, s: potion(d, c, s, "#e0703a"), "#3a1e10", "#ffb890"),
    "potion_mp": (lambda d, c, s: potion(d, c, s, "#3a6ae0"), "#141e3a", "#90b0ff"),
    "dodge": (runner, "#1e4a60", "#d0f6ff"),
    "plus": (plus, "#1c2430", "#cfd8e2"),
    "menu_mall": (coins, "#4a3a14", "#ffe08a"),
    "menu_trade": (scales, "#3a3420", "#ffeab0"),
    "menu_social": (bubbles, "#203a58", "#d8ecff"),
    "menu_event": (gift, "#4a1a2a", "#ffb0c8"),
    "slot_head": (helm, "#2a3440", "#e0e8f0"),
    "slot_armor": (chest, "#2a3440", "#e0e8f0"),
    "slot_boots": (boots, "#3a2a1a", "#ffd8a0"),
    "slot_ring": (ring, "#3a3014", "#ffe08a"),
    "slot_shield": (lambda d, c, s: shield(d, c, s), "#2f4f7a", "#bfe0ff"),
    "slot_weapon": (lambda d, c, s: sword(d, c, s, ang=-45), "#3b4f6e", "#cfe6ff"),
    "jump": (jumper, "#1e4a3a", "#d0ffe0"),
    "fly": (wing, "#22406a", "#ffe9a8"),
    "fly_up": (lambda d, c, s: chevrons(d, c, s, True), "#1e4a3a", "#d0ffe0"),
    "fly_down": (lambda d, c, s: chevrons(d, c, s, False), "#1e3a5a", "#c8e8ff"),
    "menu_mount": (horse, "#3a2a1a", "#ffd8a0"),
    "item_revive": (revive, "#3a2408", "#ffe6a0"),
    "item_herb": (herb, "#1e3a1e", "#c0ffb0"),
    "item_ore": (ore, "#3a2a1a", "#ffd0a0"),
    "item_gem": (gem, "#1a2e48", "#c8f0ff"),
    "item_pelt": (pelt, "#3a2a18", "#ffe0b0"),
    "item_fang": (fang, "#2e2a24", "#fff4e0"),
    "item_jelly": (blob, "#14304a", "#b0e8ff"),
    "item_badge": (badge_icon, "#3a2a10", "#ffe08a"),
    "item_crown": (crown, "#3a2a10", "#ffe08a"),
    "item_twig": (twig, "#2a2a14", "#e0ffb0"),
    "item_misc": (bag, "#3a3024", "#ffe0b0"),
}

MENU.update({
    "map_leader": (crown, "#7a5a10", "#ffe08a"),
    "map_smith": (anvil, "#3a4656", "#e0e8f0"),
    "map_shop": (bag, "#5a3a18", "#ffd8a0"),
    "map_inn": (bed, "#22406a", "#c8dcff"),
    "map_bar": (mug, "#5a3410", "#ffe0b0"),
    "map_temple": (temple, "#6a5418", "#fff0a0"),
    "map_auction": (gavel, "#6a1a2a", "#ffd0c0"),
    "map_bank": (coins, "#4a4a10", "#ffe08a"),
    "map_teleport": (gem, "#1a3a78", "#c8f0ff"),
    "map_arena": (crossed_swords, "#6a1a1a", "#ffb0a0"),
    "map_stable": (horse, "#4a3018", "#ffd8a0"),
    "map_dock": (anchor, "#104a6a", "#c0f0ff"),
    "map_lore": (scroll, "#4a3a20", "#ffe8b0"),
    "map_guild": (group, "#2a3a6a", "#d8ecff"),
    "map_villa": (house_i, "#2e4a2e", "#d8ffd0"),
})

# Perlengkapan menurut tipe barang (nama = ItemDef.iconKey di Kotlin).
EQUIP = {
    **ART,
    "eq_mace": (mace, "#5a4a1c", "#fff0a0"),
    "eq_shield": (lambda d, c, s: shield(d, c, s, s=1.35), "#2f4f7a", "#bfe0ff"),
    "eq_crown": (crown, "#4a2430", "#ffe6a0"),
    "eq_wing": (wing, "#22406a", "#ffe9a8"),
}

# Ikon tanpa lencana (hanya gambar + glow) untuk tombol kaca transparan di klaster tempur.
GLYPH_ONLY = list(GLYPHS) + list(WEAPONS) + ["potion_hp", "potion_mp", "potion_elixir", "potion_tonic", "dodge", "jump", "fly", "fly_up", "fly_down", "plus", "slot_head", "slot_armor", "slot_boots", "slot_ring", "slot_shield"] + list(EQUIP)


def main():
    os.makedirs(OUT, exist_ok=True)
    allt = {**GLYPHS, **WEAPONS, **MENU, **EQUIP}
    for name, (fn, base, glow) in allt.items():
        img = compose(base, fn, glow)
        img.resize((128, 128), Image.LANCZOS).save(os.path.join(OUT, name + ".png"))
    for name in GLYPH_ONLY:
        fn, base, glow = allt[name]
        # gambar dikecilkan sedikit agar muat di dalam lingkaran kaca
        img = compose(base, fn, glow, round_bg=False)
        small = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        small.alpha_composite(img.resize((int(S * 0.82), int(S * 0.82)), Image.LANCZOS), (int(S * 0.09), int(S * 0.09)))
        small.resize((128, 128), Image.LANCZOS).save(os.path.join(OUT, name + "_g.png"))
    print("icons:", len(allt) + len(GLYPH_ONLY))


if __name__ == "__main__":
    main()
