"""Generate res/drawable/ic_launcher_foreground.xml: gradient ring + Damascus & Excalibur crossed swords.

Run: python3 tools/make_launcher_icon.py
"""
import math, pathlib

OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/drawable/ic_launcher_foreground.xml"
CX, CY = 54.0, 54.0


def f(v):
    return f"{v:.2f}"


class Sword:
    def __init__(self, guard, ang_deg):
        a = math.radians(ang_deg)
        self.g = guard
        self.d = (math.cos(a), math.sin(a))      # along blade toward the tip
        self.n = (-self.d[1], self.d[0])          # across the blade

    def p(self, u, v):
        return (self.g[0] + self.d[0] * u + self.n[0] * v, self.g[1] + self.d[1] * u + self.n[1] * v)

    def poly(self, pts):
        q = [self.p(u, v) for u, v in pts]
        return "M" + " L".join(f"{f(x)},{f(y)}" for x, y in q) + " Z"

    def line(self, pts):
        q = [self.p(u, v) for u, v in pts]
        return "M" + " L".join(f"{f(x)},{f(y)}" for x, y in q)

    def circle(self, u, v, r):
        x, y = self.p(u, v)
        return f"M{f(x - r)},{f(y)} a{f(r)},{f(r)} 0 1,0 {f(2*r)},0 a{f(r)},{f(r)} 0 1,0 {f(-2*r)},0 Z"


def fill(path, color):
    return f'    <path android:fillColor="{color}" android:pathData="{path}" />'


def stroke(path, color, w):
    return (f'    <path android:strokeColor="{color}" android:strokeWidth="{w}" android:strokeLineCap="round" '
            f'android:strokeLineJoin="round" android:pathData="{path}" />')


def grad_fill(path, x1, y1, x2, y2, stops):
    items = "\n".join(f'                <item android:offset="{o}" android:color="{c}" />' for o, c in stops)
    return f'''    <path android:pathData="{path}">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="{f(x1)}" android:startY="{f(y1)}" android:endX="{f(x2)}" android:endY="{f(y2)}">
{items}
            </gradient>
        </aapt:attr>
    </path>'''


def grad_stroke(path, w, x1, y1, x2, y2, stops):
    items = "\n".join(f'                <item android:offset="{o}" android:color="{c}" />' for o, c in stops)
    return f'''    <path android:pathData="{path}" android:strokeWidth="{w}">
        <aapt:attr name="android:strokeColor">
            <gradient android:type="linear" android:startX="{f(x1)}" android:startY="{f(y1)}" android:endX="{f(x2)}" android:endY="{f(y2)}">
{items}
            </gradient>
        </aapt:attr>
    </path>'''


def ring(r, dy=0.0):
    y = CY + dy
    return f"M{f(CX - r)},{f(y)} a{f(r)},{f(r)} 0 1,0 {f(2*r)},0 a{f(r)},{f(r)} 0 1,0 {f(-2*r)},0"


out = []
# --- Ring: thin soft shadow, then white-to-grey gradient ring with an inner hairline ---
out.append(stroke(ring(30.2, 1.3), "#38000000", 5.2))
out.append(grad_stroke(ring(30.0), 3.8, 32, 28, 76, 82,
                       [(0, "#FFFFFFFF"), (0.45, "#FFE9EDF1"), (0.75, "#FFB9C0C8"), (1, "#FF8B939C")]))
out.append(stroke(ring(27.9), "#33FFFFFF", 0.5))

L = 48.0

# --- Excalibur (guard lower right, tip toward upper left) ---
ex = Sword((67.0, 71.0), -135)
blade = [(0, -3.0), (L - 7, -2.6), (L, 0), (L - 7, 2.6), (0, 3.0)]
tl, br = ex.p(L / 2, -3), ex.p(L / 2, 3)
out.append(grad_fill(ex.poly(blade), tl[0], tl[1], br[0], br[1],
                     [(0, "#FFFFFFFF"), (0.5, "#FFE3ECF5"), (0.52, "#FFB7C6D6"), (1, "#FF94A6BA")]))
out.append(stroke(ex.line([(2.5, 0), (L - 11, 0)]), "#FF7D93AD", 0.9))          # fuller
out.append(stroke(ex.line([(1, -2.9), (L - 7, -2.5), (L, 0)]), "#FF5E6E80", 0.3))
out.append(stroke(ex.line([(1, 2.9), (L - 7, 2.5), (L, 0)]), "#FF5E6E80", 0.3))
# grip: blue leather with gold wrap
out.append(fill(ex.poly([(-1, -1.7), (-10.5, -1.5), (-10.5, 1.5), (-1, 1.7)]), "#FF1F3F8F"))
for k in range(4):
    u = -2.6 - k * 2.2
    out.append(stroke(ex.line([(u, -1.6), (u - 1.2, 1.6)]), "#FFE9B949", 0.55))
# curved gold crossguard with wing tips swept toward the blade
top, bot = [], []
for i in range(17):
    v = -8.5 + i * (17 / 16)
    k = (abs(v) / 8.5) ** 2
    top.append((1.3 + 2.6 * k, v))
    bot.append((-1.4 + 1.9 * k, v))
gpts = top + bot[::-1]
gs, ge = ex.p(0, -8.5), ex.p(0, 8.5)
out.append(grad_fill(ex.poly(gpts), gs[0], gs[1], ge[0], ge[1],
                     [(0, "#FFFFE08A"), (0.5, "#FFE2A82E"), (1, "#FFB7801A")]))
out.append(stroke(ex.poly(gpts), "#FF7A5210", 0.35))
out.append(fill(ex.circle(0, 0, 1.75), "#FF7A5210"))
out.append(fill(ex.circle(0, 0, 1.45), "#FF2F7BFF"))
out.append(fill(ex.circle(0.45, -0.45, 0.45), "#FFDDEBFF"))
# pommel: gold disc with blue gem
out.append(fill(ex.circle(-12.6, 0, 2.5), "#FFE2A82E"))
out.append(fill(ex.circle(-12.6, 0, 1.15), "#FF2F7BFF"))
out.append(fill(ex.circle(-12.3, -0.4, 0.35), "#FFDDEBFF"))

# --- Damascus (guard lower left, tip toward upper right), drawn on top ---
dm = Sword((41.0, 71.0), -45)
blade = [(0, -2.6), (L - 6, -2.3), (L, 0.3), (L - 6, 2.3), (0, 2.6)]
tl, br = dm.p(L / 2, -2.6), dm.p(L / 2, 2.6)
out.append(grad_fill(dm.poly(blade), tl[0], tl[1], br[0], br[1],
                     [(0, "#FFD3D8DE"), (0.5, "#FFA4ADB7"), (1, "#FF6E7782")]))
# Damascus watered-steel waves
for k in range(5):
    pts = []
    base = -1.7 + k * 0.85
    u = 1.0
    while u < L - 7.5:
        pts.append((u, base + 0.42 * math.sin(u * 0.75 + k * 1.3) + 0.18 * math.sin(u * 2.1 + k)))
        u += 0.7
    out.append(stroke(dm.line(pts), "#B8434B55" if k % 2 == 0 else "#A0E8EDF2", 0.32))
out.append(stroke(dm.line([(0.6, -2.5), (L - 6, -2.25), (L, 0.3)]), "#FFF3F6F9", 0.35))   # edge shine
out.append(stroke(dm.line([(0.6, 2.5), (L - 6, 2.25), (L, 0.3)]), "#FF3C434B", 0.3))
# grip: dark wood with brass rings
out.append(fill(dm.poly([(-1, -1.6), (-10.5, -1.45), (-10.5, 1.45), (-1, 1.6)]), "#FF4A2E1E"))
for u in (-1.6, -6.0, -10.0):
    out.append(fill(dm.poly([(u, -1.75), (u - 0.8, -1.75), (u - 0.8, 1.75), (u, 1.75)]), "#FFB08D57"))
# straight brass guard with rounded ends
out.append(fill(dm.poly([(1.1, -7), (1.1, 7), (-1.1, 7), (-1.1, -7)]), "#FFB08D57"))
out.append(fill(dm.circle(0, -7, 1.35), "#FF8E6E3C"))
out.append(fill(dm.circle(0, 7, 1.35), "#FF8E6E3C"))
out.append(stroke(dm.line([(0.9, -6.6), (0.9, 6.6)]), "#FFE0C28A", 0.4))
# pommel: brass cap
out.append(fill(dm.circle(-12.3, 0, 2.2), "#FF8E6E3C"))
out.append(fill(dm.circle(-12.0, -0.5, 0.8), "#FFE0C28A"))

xml = f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/make_launcher_icon.py: gradient ring + crossed Damascus and Excalibur swords (original artwork) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
{chr(10).join(out)}
</vector>
'''
OUT.write_text(xml)
print("wrote", OUT)
