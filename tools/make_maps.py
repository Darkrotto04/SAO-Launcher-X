#!/usr/bin/env python3
"""Olah hasil potret peta (godot -- --maps) menjadi gambar peta dalam permainan.

Masukan : $SAO_MAPS/<id>.png, <id>_m.png (topeng bangunan), <id>.json
Keluaran: godot/maps/<id>.webp   gambar area dari atas dengan garis tepi bangunan
          godot/maps/f<n>.webp   pulau tiap lantai, gabungan gambar semua areanya
          godot/maps/world.webp  peta dunia: daratan Sunda Land, Sriwijaya, Tambora
          godot/maps/maps.json   ukuran, poligon bangunan bernama, dan letak area di pulau
"""
import glob
import json
import os
import sys
import re

import cv2
import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.environ.get("SAO_MAPS", "/tmp/maps")
OUT = os.path.join(ROOT, "godot", "maps")
KIND = {"hall": "leader", "guildhall": "guild", "palace": "leader", "smith": "smith", "shop": "shop", "inn": "inn", "bar": "bar", "bar_small": "bar", "church": "temple", "home": "home", "house2": "home"}
ROLE = {"TELEPORT": "teleport", "GUARD": "arena", "STABLE": "stable", "BANK": "bank", "TEMPLE": "temple", "AIRSHIP": "dock", "GUILD": "guild"}


def tone(img, sat=0.80, gain=0.98):
    hsv = cv2.cvtColor(img, cv2.COLOR_BGR2HSV).astype(np.float32)
    hsv[..., 1] *= sat
    hsv[..., 2] *= gain
    return cv2.cvtColor(np.clip(hsv, 0, 255).astype(np.uint8), cv2.COLOR_HSV2BGR)


def noise(h, w, cell, seed):
    r = np.random.default_rng(seed)
    out = np.zeros((h, w), np.float32)
    amp, tot = 1.0, 0.0
    for o in range(4):
        c = max(2.0, cell / 2 ** o)
        g = r.random((int(h / c) + 3, int(w / c) + 3)).astype(np.float32)
        out += amp * cv2.resize(g, (w, h), interpolation=cv2.INTER_CUBIC)
        tot += amp
        amp *= 0.5
    return out / tot * 2 - 1


def buildings(aid, info, img):
    if not os.path.exists(f"{SRC}/{aid}_m.png"):
        return [], [], []
    m = cv2.imread(f"{SRC}/{aid}_m.png", 0)
    k = m.shape[1] / info["w"]
    m = (m > 100).astype(np.uint8) * 255
    m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
    m = cv2.morphologyEx(m, cv2.MORPH_OPEN, np.ones((int(1.6 * k) | 1,) * 2, np.uint8))
    # tembok kota menyatu dengan istana yang menempel padanya: kikis bagian tipisnya saja
    n, lab, st, _ = cv2.connectedComponentsWithStats(m)
    thick = cv2.morphologyEx(m, cv2.MORPH_OPEN, np.ones((int(6.0 * k) | 1,) * 2, np.uint8))
    for i in range(1, n):
        w, h, a = st[i, 2] / k, st[i, 3] / k, st[i, 4] / k / k
        if max(w, h) > 60 and a / (w * h) < 0.3:
            m = np.where(lab == i, thick, m)
    # rumah di dalam tembok kota berada di dalam "lubang" kontur tembok, jadi ambil kontur luar di semua tingkat
    cs, hier = cv2.findContours(m, cv2.RETR_CCOMP, cv2.CHAIN_APPROX_NONE)
    polys = []
    for c, hr in zip(cs, hier[0]):
        if hr[3] >= 0:
            continue
        a = cv2.contourArea(c) / k / k
        x, y, w, h = cv2.boundingRect(c)
        ch = hr[2]
        while ch >= 0:
            if max(w, h) / k > 80:
                a -= cv2.contourArea(cs[ch]) / k / k
            ch = hier[0][ch][0]
        if a < 14 or (max(w, h) / k > 48 and a / (w * h / k / k) < 0.5) or min(w, h) / k < 2.6:
            continue
        p = cv2.approxPolyDP(c, 0.7 * k, True)[:, 0, :].astype(np.float32)
        if len(p) < 3:
            continue
        # petak sawah dan kolam bukan bangunan
        box = np.zeros(m.shape, np.uint8)
        cv2.drawContours(box, [c], -1, 255, -1)
        bb, gg, rr = cv2.mean(img, box)[:3]
        if aid not in ("TOWN", "FORTRESS", "PORT", "SYLVARIA", "ARCHOS", "TIDEWATER", "SARANJANA") and a > 60 and (bb > rr + 12 and gg > rr + 4 and gg > 150):
            continue
        polys.append([((p + 0.5) / k - np.array([info["w"], info["h"]]) / 2).astype(np.float32), a, "", ""])
    pts = []
    for x, z, label, action, kind, nid in info["pts"]:
        if kind == "hall" and any(q[4] == "palace" for q in info["pts"]):
            kind = "guildhall"      # kota beristana: balai kota bukan kediaman raja
        kd = KIND.get(kind, "") if action == "enter" else ROLE.get(nid.replace("ROLE:", ""), "")
        if action in ("villa", "villa_desk"):
            kd = "villa"
        elif action == "dock":
            kd = "dock"
        elif action == "lore":
            kd = "lore"
        elif nid == "elder":
            kd = "leader"
        elif action == "rumor":
            kd = "lore"
        if label.startswith("Dermaga"):
            kd = "dock"
        best, bd = None, 11.0
        for q in polys:
            d = -cv2.pointPolygonTest(q[0].reshape(-1, 1, 2), (float(x), float(z)), True)
            d -= min(q[1], 400) * (0.05 if kd == "leader" else 0.006)
            if d < bd and (q[2] in ("", "home") or kd == "home"):
                best, bd = q, d
        if kd in ("teleport", "lore", "dock") or best is None or (kd == "home" and best[2]):
            if kd != "home":
                pts.append([label, kd or "lore", round(x, 1), round(z, 1)])
            continue
        best[2], best[3] = kd or "lore", label
    out = [{"n": q[3], "k": q[2], "p": [round(float(v), 1) for v in q[0].flatten()]} for q in polys]
    return out, pts, [q[0] for q in polys]


def area_images():
    db = {}
    for j in sorted(glob.glob(f"{SRC}/*.json")):
        aid = os.path.basename(j)[:-5]
        info = json.load(open(j))
        img = tone(cv2.imread(f"{SRC}/{aid}.png"))
        b, pts, polys = buildings(aid, info, img)
        k = img.shape[1] / info["w"]
        for p in polys:
            q = ((p + np.array([info["w"], info["h"]]) / 2) * k).round().astype(np.int32).reshape(-1, 1, 2)
            cv2.polylines(img, [q], True, (16, 18, 24), 1, cv2.LINE_AA)
        cv2.imwrite(f"{OUT}/{aid}.webp", img, [cv2.IMWRITE_WEBP_QUALITY, 70])
        db[aid] = {"w": info["w"], "h": info["h"], "b": b, "s": pts, "img": img, "gates": {g[0]: (g[1], g[2]) for g in info["gates"]}}
    return db


def nodes():
    src = open(os.path.join(ROOT, "godot/scripts/floors.gd"), encoding="utf-8").read()
    fl = {}
    body = src[src.index("const NODES"):src.index("const LINKS")]
    for m in re.finditer(r"\n\t(\d): \{(.*?)\n\t\}", body, re.S):
        fl[int(m.group(1))] = {i: (float(x), float(y)) for i, x, y in re.findall(r'"(\w+)": \["[^"]*", "[^"]*", Vector2\(([\d.]+), ([\d.]+)\)', m.group(2))}
    links = re.findall(r'\["(\w+)", "(\w+)"\]', src[src.index("const LINKS"):])
    return fl, links


def dist_field(cx, cy, hw, hh, X, Y):
    dx, dy = np.abs(X - cx) / hw, np.abs(Y - cy) / hh
    return (dx ** 3.2 + dy ** 3.2) ** (1 / 3.2)


def sea(h, w, land, seed, tint=(0, 0, 0)):
    """Laut dengan gradasi kedalaman di sekitar daratan dan garis buih di pantai."""
    d = cv2.distanceTransform((land < 0.5).astype(np.uint8), cv2.DIST_L2, 5) / w
    n = noise(h, w, w / 14, seed)
    t = np.clip(d / 0.10 + n * 0.10, 0, 1)[..., None]
    shallow, deep = np.array([176, 178, 74], np.float32), np.array([112, 66, 20], np.float32)
    s = shallow * (1 - t) ** 1.6 + deep * (1 - (1 - t) ** 1.6)
    s += (noise(h, w, w / 90, seed + 1) * 7)[..., None]
    foam = np.exp(-((d - 0.0045) / 0.0022) ** 2) + 0.45 * np.exp(-((d - 0.013) / 0.002) ** 2)
    return s + (foam * (0.75 + 0.5 * n))[..., None] * 95


def compose_floor(n, nd, links, db):
    W, H = 1500, 1012
    mpp = 1290.0 / W        # meter per piksel
    Y, X = np.mgrid[0:H, 0:W].astype(np.float32)
    ids = [i for i in nd if i in db]
    pos = {}
    for i in ids:
        x, y = nd[i]
        s = 1.0 if db[i]["w"] < 330 else (0.92 if n != 3 else 1.0)
        if i == "SARANJANA":
            continue
        pos[i] = [(0.11 + x * 0.78) * W, (0.12 + y * 0.765) * H, db[i]["w"] / mpp / 2 * s, db[i]["h"] / mpp / 2 * s]
    # jauhkan petak yang bertumpuk supaya tiap area terlihat hampir utuh
    ks = list(pos)
    for _ in range(260):
        for a in range(len(ks)):
            for b in range(a + 1, len(ks)):
                p, q = pos[ks[a]], pos[ks[b]]
                ox = (p[2] + q[2]) * 0.90 - abs(p[0] - q[0])
                oy = (p[3] + q[3]) * 0.90 - abs(p[1] - q[1])
                if ox > 0 and oy > 0:
                    if ox / (p[2] + q[2]) < oy / (p[3] + q[3]):
                        s = 0.12 * ox * (1 if p[0] < q[0] else -1)
                        p[0] -= s
                        q[0] += s
                    else:
                        s = 0.12 * oy * (1 if p[1] < q[1] else -1)
                        p[1] -= s
                        q[1] += s
        # tarik ke tengah agar pulau tetap padat
        for i in ks:
            pos[i][0] += (W / 2 - pos[i][0]) * 0.004
            pos[i][1] += (H / 2 - pos[i][1]) * 0.004
    x0 = min(p[0] - p[2] for p in pos.values()); x1 = max(p[0] + p[2] for p in pos.values())
    y0 = min(p[1] - p[3] for p in pos.values()); y1 = max(p[1] + p[3] for p in pos.values())
    k = min(W * 0.86 / (x1 - x0), H * 0.86 / (y1 - y0))
    for p in pos.values():
        p[0] = W / 2 + (p[0] - (x0 + x1) / 2) * k
        p[1] = H / 2 + (p[1] - (y0 + y1) / 2) * k
        p[2] *= k
        p[3] *= k
    n1, n2 = noise(H, W, 130, n * 7 + 1) + 0.35 * noise(H, W, 22, n * 7 + 5), noise(H, W, 130, n * 7 + 2) + 0.35 * noise(H, W, 22, n * 7 + 6)
    wob = noise(H, W, 60, n * 7 + 3)
    D = []
    for i in ks:
        cx, cy, hw, hh = pos[i]
        D.append(dist_field(cx, cy, hw, hh, X + n1 * 34, Y + n2 * 34))
    D = np.stack(D)
    dm = D.min(0)
    wts = np.exp(-(D - dm) * 15)
    wts /= wts.sum(0)
    out = np.zeros((H, W, 3), np.float32)
    for c, i in enumerate(ks):
        cx, cy, hw, hh = pos[i]
        im = db[i]["img"]
        ih, iw = im.shape[:2]
        crop = 0.93
        small = cv2.resize(im, (max(8, int(hw * 2 / crop)), max(8, int(hh * 2 / crop))), interpolation=cv2.INTER_AREA)
        sh, sw = small.shape[:2]
        mx = (X - cx) * 1.0 + sw / 2
        my = (Y - cy) * 1.0 + sh / 2
        smp = cv2.remap(small, mx, my, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)
        out += smp.astype(np.float32) * wts[c][..., None]
        pos[i] = [cx, cy, sw / 2, sh / 2]
    lim = 1.13
    land = lim - dm + wob * 0.16
    mask = (land > 0).astype(np.uint8)
    mask = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, np.ones((25, 25), np.uint8))
    nl, lab, st, _ = cv2.connectedComponentsWithStats(mask)
    if nl > 1:
        mask = (lab == 1 + int(np.argmax(st[1:, 4]))).astype(np.uint8)
    ff = np.pad(1 - mask, 1, constant_values=1)
    nh, lh = cv2.connectedComponents(ff)
    mask = (lh[1:-1, 1:-1] != lh[0, 0]).astype(np.float32)
    # air laut milik area pantai yang bersambung ke luar pulau dijadikan laut sungguhan
    b, g, r = (cv2.GaussianBlur(out, (0, 0), 1.5)[..., i] for i in range(3))
    wet = ((b > r + 45) & (b > g + 8) & (b > 110)).astype(np.uint8)
    wet = cv2.morphologyEx(wet, cv2.MORPH_OPEN, np.ones((9, 9), np.uint8))
    outer = ((mask < 0.5) | (wet > 0)).astype(np.uint8)
    near = cv2.dilate((mask < 0.5).astype(np.uint8), np.ones((61, 61), np.uint8))
    link = np.pad(((outer > 0) | ((near > 0) & (cv2.dilate(wet, np.ones((41, 41), np.uint8)) > 0) & (r < 190) & (b > r))).astype(np.uint8), 1, constant_values=1)
    _, lo = cv2.connectedComponents(link)
    mask = np.where(lo[1:-1, 1:-1] == lo[0, 0], 0, mask).astype(np.float32)
    keep = cv2.connectedComponentsWithStats((mask > 0.5).astype(np.uint8))
    for c in range(1, keep[0]):
        if keep[2][c, 4] < 1500:
            mask[keep[1] == c] = 0
    soft = cv2.GaussianBlur(mask, (0, 0), 5 if n != 4 else 3)
    mask = np.clip((soft - 0.45) * 12, 0, 1)
    # pegunungan tipis di batas area supaya sambungan terlihat alami
    srt = np.sort(D, 0)
    edge = np.exp(-((srt[1] - srt[0]) / 0.035) ** 2) * (srt[0] > 0.86)
    rid = noise(H, W, 26, n + 90)
    gy, gx = np.gradient(cv2.GaussianBlur((edge * (0.6 + 0.6 * rid)).astype(np.float32), (0, 0), 1.6))
    out += ((-gx - gy) * 330)[..., None] * 1.0
    # jalan antar area dari gerbang ke gerbang
    road = np.zeros((H * 2, W * 2), np.uint8)
    for a, b in links:
        if a not in pos or b not in pos:
            continue
        ga, gb = db[a]["gates"].get(b), db[b]["gates"].get(a)
        if ga is None or gb is None:
            continue
        def at(i, g):
            cx, cy, hw, hh = pos[i]
            return np.array([cx + g[0] / db[i]["w"] * 2 * hw, cy + g[1] / db[i]["h"] * 2 * hh])
        p, q = at(a, ga), at(b, gb)
        ca, cb = np.array(pos[a][:2]), np.array(pos[b][:2])
        L = np.linalg.norm(q - p)
        c1 = p + (p - ca) / (np.linalg.norm(p - ca) + 1e-6) * min(L * 0.35, 22)
        c2 = q + (q - cb) / (np.linalg.norm(q - cb) + 1e-6) * min(L * 0.35, 22)
        t = np.linspace(0, 1, 40)[:, None]
        crv = (1 - t) ** 3 * p + 3 * (1 - t) ** 2 * t * c1 + 3 * (1 - t) * t ** 2 * c2 + t ** 3 * q
        cv2.polylines(road, [(crv * 2).round().astype(np.int32).reshape(-1, 1, 2)], False, 255, 13, cv2.LINE_AA)
    road = cv2.resize(road, (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    ring = np.clip(cv2.dilate(road, np.ones((3, 3), np.uint8)) - road, 0, 1)
    out = out * (1 - 0.5 * ring[..., None])
    out = out * (1 - road[..., None] * 0.9) + np.array([128, 176, 208], np.float32) * road[..., None] * 0.9
    # pantai pasir
    di = cv2.distanceTransform((mask > 0.5).astype(np.uint8), cv2.DIST_L2, 5)
    dark = n == 6
    sand = np.array([92, 98, 104] if dark else [150, 206, 232], np.float32)
    bs = np.clip(1 - (di + wob * 7) / 17, 0, 1)[..., None]
    out = out * (1 - bs) + sand * bs
    s = sea(H, W, mask, n)
    sh = cv2.GaussianBlur(np.roll(np.roll(mask, 9, 0), 5, 1), (0, 0), 7)
    s = s * (1 - 0.38 * sh[..., None])
    img = np.clip(out * mask[..., None] + s * (1 - mask[..., None]), 0, 255).astype(np.uint8)
    cv2.imwrite(f"{OUT}/f{n}.webp", img, [cv2.IMWRITE_WEBP_QUALITY, 82])
    nd2 = {i: [round(p[0] / W, 4), round(p[1] / H, 4), round(p[2] / W, 4), round(p[3] / H, 4)] for i, p in pos.items()}
    return img, mask, nd2


def compose_world(fl):
    W, H = 1900, 1150
    # pusat (0..1) dan lebar relatif tiap lantai; Floor 1, 2, 3, dan 5 menyatu di daratan selatan
    place = {1: (0.150, 0.665, 0.235), 2: (0.345, 0.70, 0.235), 3: (0.555, 0.655, 0.30), 5: (0.795, 0.69, 0.25), 4: (0.20, 0.235, 0.215), 6: (0.745, 0.245, 0.205)}
    base = np.zeros((H, W, 3), np.float32)
    mask = np.zeros((H, W), np.float32)
    core = np.zeros((H, W), np.float32)
    reg = {}
    for n in (1, 2, 5, 3, 4, 6):
        img, m, _ = fl[n]
        cx, cy, wr = place[n]
        w = int(W * wr)
        h = int(w * img.shape[0] / img.shape[1])
        im = cv2.resize(img, (w, h), interpolation=cv2.INTER_AREA).astype(np.float32)
        mm = cv2.resize(m, (w, h), interpolation=cv2.INTER_AREA)
        # buang garis pantai masing-masing lantai supaya menyatu dengan daratan
        inner = cv2.distanceTransform((mm > 0.5).astype(np.uint8), cv2.DIST_L2, 5)
        a = np.clip((inner - 7 + 9 * noise(h, w, 24, n + 50)) / 16, 0, 1) if n in (1, 2, 3, 5) else np.clip(mm * 1.2, 0, 1)
        x0, y0 = int(cx * W - w / 2), int(cy * H - h / 2)
        sl = (slice(max(y0, 0), min(y0 + h, H)), slice(max(x0, 0), min(x0 + w, W)))
        cs = (slice(sl[0].start - y0, sl[0].stop - y0), slice(sl[1].start - x0, sl[1].stop - x0))
        base[sl] = base[sl] * (1 - a[cs][..., None]) + im[cs] * a[cs][..., None]
        core[sl] = np.maximum(core[sl], a[cs])
        mask[sl] = np.maximum(mask[sl], mm[cs])
        reg[n] = [cx, round((y0 + h / 2) / H, 4), round(w / W / 2, 4), round(h / H / 2, 4)]
    # daratan penghubung: gabungan lantai selatan yang diperlebar lalu dihaluskan
    south = mask.copy()
    south[: int(H * 0.44)] = 0
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (151, 151))
    hull = cv2.erode(cv2.dilate((south > 0.5).astype(np.uint8), k), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (125, 125))).astype(np.float32)
    hull = cv2.GaussianBlur(hull, (0, 0), 9)
    wob = noise(H, W, 90, 5)
    hull = np.clip((hull + wob * 0.22 - 0.5) * 9 + 0.5, 0, 1)
    land = np.maximum(hull, mask)
    # tanah penghubung: bukit dan hutan
    e = noise(H, W, 70, 21) * 0.7 + noise(H, W, 18, 22) * 0.45
    gy, gx = np.gradient(cv2.GaussianBlur(e, (0, 0), 1.4))
    ground = np.zeros((H, W, 3), np.float32) + np.array([58, 128, 98], np.float32)
    ground += (noise(H, W, 40, 23) * 22)[..., None] * np.array([0.6, 1, 0.8])
    rock = np.clip((e - 0.12) * 5, 0, 1)[..., None]
    ground = ground * (1 - rock) + np.array([112, 126, 134], np.float32) * rock
    snow = np.clip((e - 0.40) * 9, 0, 1)[..., None]
    ground = ground * (1 - snow) + np.array([238, 240, 242], np.float32) * snow
    ground += ((-gx - gy) * 620)[..., None]
    out = ground * (1 - core[..., None]) + base * core[..., None]
    di = cv2.distanceTransform((land > 0.5).astype(np.uint8), cv2.DIST_L2, 5)
    bs = (np.clip(1 - (di + wob * 5) / 11, 0, 1) * (core < 0.6))[..., None]
    out = out * (1 - bs) + np.array([150, 206, 232], np.float32) * bs
    s = sea(H, W, land, 77)
    # Laut Selatan lebih dalam dan hijau
    Y, X = np.mgrid[0:H, 0:W].astype(np.float32)
    deep = np.clip((Y / H - 0.86) / 0.12, 0, 1)[..., None] * (1 - land[..., None])
    s = s * (1 - 0.45 * deep) + np.array([86, 84, 10], np.float32) * 0.45 * deep
    sh = cv2.GaussianBlur(np.roll(np.roll(land, 11, 0), 6, 1), (0, 0), 9)
    s = s * (1 - 0.40 * sh[..., None])
    img = np.clip(out * land[..., None] + s * (1 - land[..., None]), 0, 255).astype(np.uint8)
    cv2.imwrite(f"{OUT}/world.webp", img, [cv2.IMWRITE_WEBP_QUALITY, 84])
    return {"floors": {str(k): v for k, v in reg.items()}, "sea": [0.50, 0.945], "sky": [0.47, 0.20], "saranjana": [0.90, 0.105]}


def main():
    os.makedirs(OUT, exist_ok=True)
    open(f"{OUT}/.gdignore", "w").close()
    db = area_images()
    fl, links = nodes()
    done, meta = {}, {}
    for n, nd in fl.items():
        if len([i for i in nd if i in db]) < 6:
            continue
        done[n] = compose_floor(n, nd, links, db)
        meta[str(n)] = done[n][2]
    world = compose_world(done) if len(done) == 6 else {}
    js = {"areas": {i: {"w": a["w"], "h": a["h"], "b": a["b"], "s": a["s"]} for i, a in db.items()}, "floors": meta, "world": world}
    # Foto mentah harus lengkap: tanpa ini area yang tidak difoto ulang hilang dari peta.
    if os.path.exists(f"{OUT}/maps.json"):
        with open(f"{OUT}/maps.json", encoding="utf-8") as f:
            lost = set(json.load(f)["areas"]) - set(db)
        if lost:
            sys.exit(f"foto mentah tidak lengkap di {SRC}, area hilang: {sorted(lost)}")
    with open(f"{OUT}/maps.json", "w", encoding="utf-8") as f:
        json.dump(js, f, ensure_ascii=False, separators=(",", ":"))
    print("peta:", len(db), "area,", len(done), "lantai,", sum(os.path.getsize(p) for p in glob.glob(OUT + "/*")) // 1024, "KB")


if __name__ == "__main__":
    main()
