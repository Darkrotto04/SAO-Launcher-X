#!/usr/bin/env python3
"""Full-body costumes for the player, made from static character sculptures (sources in godot/costumes/CREDITS.txt).

  make_costumes.py <folder with <name>_d.glb> <out folder> [names]

<name>_d.glb is the sculpture after costume_decimate.py: about 40,000 faces, height 1, feet at y = 0, facing +Z, left = +X.
The sculptures have no skeleton, so the joints are given by hand (JOINTS). Each mesh is
  - split into the costume, its own head (face, hair, hat, helmet) and props held in the hands (removed),
  - given skin weights for the VRoid bones: every vertex follows the bone that is nearest along the surface, smoothed,
  - written in its own pose. The bind pose is that pose, so nothing is distorted while the character stands.
The joint positions go into <name>.json; vroid.gd moves the bones of the VRoid skeleton there while the costume is worn.

Vertex colour: r = loose cloth or hair (sways), g = skin (takes the player's skin colour), b = 1 - ambient weight (unused).
"""
import io, json, math, os, subprocess, sys
import numpy as np

B = "J_Bip_"
AXIS = {"UpperArm": (1, 0, 0), "LowerArm": (1, 0, 0), "Hand": (1, 0, 0), "UpperLeg": (0, -1, 0), "LowerLeg": (0, -1, 0), "Foot": None}


def sym(c, **k):
    """Joints of a symmetric figure: x measured from the centre c; only the left side is given."""
    return {"C": c, **k}


CFG = {
    "knight": {
        "sex": "m", "j": {
            "Hips": (.012, .575, .085), "Spine": (.012, .63, .085), "Chest": (.012, .69, .08), "UpperChest": (.012, .755, .075), "Neck": (.01, .855, .08), "Head": (.01, .885, .085),
            "L_Shoulder": (.035, .825, .075), "L_UpperArm": (.125, .81, .075), "L_LowerArm": (.175, .665, .075), "L_Hand": (.205, .535, .105), "L_Tip": (.212, .47, .13),
            "R_Shoulder": (-.015, .825, .075), "R_UpperArm": (-.11, .81, .075), "R_LowerArm": (-.165, .665, .075), "R_Hand": (-.205, .535, .105), "R_Tip": (-.212, .47, .13),
            "L_UpperLeg": (.065, .545, .09), "L_LowerLeg": (.108, .31, .09), "L_Foot": (.125, .075, .045), "L_ToeBase": (.13, .03, .12),
            "R_UpperLeg": (-.045, .545, .09), "R_LowerLeg": (-.085, .31, .09), "R_Foot": (-.115, .075, .045), "R_ToeBase": (-.12, .03, .12)},
        "head": [(.01, .93, .09, .055)], "body": [(.01, .81, .12, .04), (-.06, .86, .05, .03), (.08, .86, .05, .03), (.01, .83, 0, .05), (.01, .72, .12, .06)], "prop": [],
        "cloth": (.56, .085), "hair_loose": 0.0, "torso": 1.75, "tabard": (.012, .034, .12)},
    "assassin": {
        "sex": "f", "j": {
            "Hips": (-.04, .585, .045), "Spine": (-.04, .625, .045), "Chest": (-.038, .675, .04), "UpperChest": (-.036, .73, .035), "Neck": (-.035, .80, .025), "Head": (-.035, .845, .035),
            "L_Shoulder": (-.015, .785, .025), "L_UpperArm": (.04, .775, .025), "L_LowerArm": (.095, .645, .03), "L_Hand": (.14, .535, .035), "L_Tip": (.165, .49, .045),
            "R_Shoulder": (-.055, .785, .025), "R_UpperArm": (-.113, .775, .025), "R_LowerArm": (-.155, .645, .03), "R_Hand": (-.205, .535, .035), "R_Tip": (-.235, .49, .045),
            "L_UpperLeg": (.01, .545, .05), "L_LowerLeg": (.062, .31, .05), "L_Foot": (.105, .085, .02), "L_ToeBase": (.11, .025, .075),
            "R_UpperLeg": (-.09, .545, .05), "R_LowerLeg": (-.125, .31, .05), "R_Foot": (-.163, .085, .02), "R_ToeBase": (-.17, .025, .075)},
        "head": [(-.035, .91, .03, .055), (-.11, .9, -.02, .05), (-.25, .66, -.06, .07), (-.16, .80, -.06, .05), (-.24, .57, -.06, .035)],
        "body": [(-.035, .785, .075, .035), (-.035, .79, -.02, .03), (.2, .7, .0, .1), (.28, .6, 0, .1), (-.04, .7, .05, .06), (-.14, .7, .03, .025), (-.19, .57, .035, .03)],
        "prop": [], "cut": lambda p, c: (p[:, 1] < .478) & (p[:, 1] > .36) & ((p[:, 0] > .168) | (p[:, 0] < -.238)) & (p[:, 2] > .0),
        "ribbon": lambda p: (p[:, 0] - .05) / .22 * ((p[:, 0] > .05) & (p[:, 1] > .45)),      # loose end of the scarf
        "cloth": (.56, .06), "hair_loose": 1.0},
    "archer": {
        "sex": "f", "j": {
            "Hips": (0, .585, .085), "Spine": (0, .635, .088), "Chest": (0, .69, .085), "UpperChest": (0, .75, .075), "Neck": (0, .825, .06), "Head": (0, .87, .075),
            "L_Shoulder": (.02, .81, .06), "L_UpperArm": (.085, .80, .06), "L_LowerArm": (.175, .69, .065), "L_Hand": (.235, .60, .085), "L_Tip": (.285, .535, .10),
            "R_Shoulder": (-.02, .81, .06), "R_UpperArm": (-.085, .80, .06), "R_LowerArm": (-.175, .69, .065), "R_Hand": (-.235, .60, .085), "R_Tip": (-.285, .535, .10),
            "L_UpperLeg": (.055, .555, .09), "L_LowerLeg": (.07, .345, .105), "L_Foot": (.075, .075, .065), "L_ToeBase": (.075, .03, .125),
            "R_UpperLeg": (-.055, .555, .09), "R_LowerLeg": (-.07, .345, .105), "R_Foot": (-.075, .075, .065), "R_ToeBase": (-.075, .03, .125)},
        "head": [(0, .93, .08, .05), (-.07, .75, -.015, .018), (-.08, .68, -.03, .018), (-.095, .60, -.035, .018), (-.06, .82, .0, .015), (-.115, .52, -.035, .02)],
        "body": [(0, .83, .09, .02), (0, .84, .035, .02), (0, .75, .1, .06), (0, .75, .04, .05), (-.07, .8, .07, .03), (-.05, .62, .06, .04), (-.1, .45, .02, .03)], "prop": [],
        "cloth": (.57, .052), "hair_loose": 1.0, "fingers": True, "tabard": (0., .03, .11)},
    "mage": {
        "sex": "f", "j": {
            "Hips": (-.005, .53, .035), "Spine": (-.005, .575, .045), "Chest": (-.005, .635, .05), "UpperChest": (-.005, .70, .04), "Neck": (-.005, .765, .035), "Head": (-.005, .80, .045),
            "L_Shoulder": (.015, .745, .03), "L_UpperArm": (.08, .73, .03), "L_LowerArm": (.14, .605, .045), "L_Hand": (.205, .53, .095), "L_Tip": (.275, .485, .135),
            "R_Shoulder": (-.025, .745, .03), "R_UpperArm": (-.09, .73, .03), "R_LowerArm": (-.13, .645, .05), "R_Hand": (-.158, .715, .15), "R_Tip": (-.185, .765, .195),
            "L_UpperLeg": (.045, .49, .035), "L_LowerLeg": (.04, .27, .055), "L_Foot": (.02, .06, -.03), "L_ToeBase": (.02, .025, .02),
            "R_UpperLeg": (-.055, .49, .035), "R_LowerLeg": (-.05, .27, .055), "R_Foot": (-.02, .06, -.05), "R_ToeBase": (-.02, .025, 0.)},
        "head": [(0, .88, .04, .08), (0, .96, -.02, .05), (0, .74, -.075, .06), (.05, .70, -.07, .05), (-.05, .70, -.07, .05), (.06, .78, .045, .02), (-.065, .78, .045, .02), (-.115, .74, -.045, .02), (-.11, .70, -.045, .02), (-.095, .655, -.045, .015)],
        "body": [(0, .7, .1, .06), (.1, .68, .0, .04), (-.12, .66, .02, .02), (0, .62, .0, .05), (-.005, .765, .07, .015), (-.155, .70, .135, .02), (-.168, .738, .165, .016)],
        "prop": [(-.2, .8, .2, .035), (-.25, .82, .2, .05), (-.1, .79, .15, .04), (-.16, .81, .2, .05)], "colour": 2.5, "cut": lambda p, c: (p[:, 2] > .095) & ((p[:, 0] < -.10) | (p[:, 0] < -.055) & (p[:, 1] > .745)) & (p[:, 1] > .69) & ~((c[:, 0] > 58) & (seg_dist(p, np.array((-.158, .70, .14)), np.array((-.20, .755, .20)))[0] < .036)),
        "cloth": (.50, .0), "hair_loose": .7, "fingers": True},
}
PARENT = {"Spine": "Hips", "Chest": "Spine", "UpperChest": "Chest", "Neck": "UpperChest", "Head": "Neck"}
for s in "LR":
    PARENT.update({s + "_Shoulder": "UpperChest", s + "_UpperArm": s + "_Shoulder", s + "_LowerArm": s + "_UpperArm", s + "_Hand": s + "_LowerArm",
                   s + "_UpperLeg": "Hips", s + "_LowerLeg": s + "_UpperLeg", s + "_Foot": s + "_LowerLeg", s + "_ToeBase": s + "_Foot"})
NEXT = {"Hips": "Spine", "Spine": "Chest", "Chest": "UpperChest", "UpperChest": "Neck", "Neck": "Head"}
for s in "LR":
    NEXT.update({s + "_Shoulder": s + "_UpperArm", s + "_UpperArm": s + "_LowerArm", s + "_LowerArm": s + "_Hand", s + "_Hand": s + "_Tip",
                 s + "_UpperLeg": s + "_LowerLeg", s + "_LowerLeg": s + "_Foot", s + "_Foot": s + "_ToeBase"})
# girth of the seeds around each bone (share of the height)
GIRTH = {"Hips": .075, "Spine": .07, "Chest": .075, "UpperChest": .08, "Neck": .03, "Shoulder": .035, "UpperArm": .045, "LowerArm": .038, "Hand": .035, "UpperLeg": .05, "LowerLeg": .045, "Foot": .04, "ToeBase": .04}


def lab(rgb):
    c = np.where(rgb > .04045, ((rgb + .055) / 1.055) ** 2.4, rgb / 12.92)
    x = c @ np.array([[.4124, .2126, .0193], [.3576, .7152, .1192], [.1805, .0722, .9505]]) / np.array([.9505, 1, 1.089])
    f = np.where(x > .008856, np.cbrt(x), 7.787 * x + 16 / 116)
    return np.stack([116 * f[:, 1] - 16, 500 * (f[:, 0] - f[:, 1]), 200 * (f[:, 1] - f[:, 2])], 1)


def seg_dist(p, a, b):
    d = b - a
    t = np.clip((p - a) @ d / max(d @ d, 1e-9), 0, 1)
    return np.linalg.norm(p - a - t[:, None] * d, axis=1), t


def spread(n, e, cost, seeds):
    """Label every vertex with the seed group that is nearest along the surface. seeds = list of index arrays."""
    from scipy.sparse import coo_matrix
    from scipy.sparse.csgraph import dijkstra
    i, j, c = [e[:, 0], e[:, 1]], [e[:, 1], e[:, 0]], [cost, cost]
    for k, s in enumerate(seeds):
        i += [np.full(len(s), n + k)]; j += [s]; c += [np.full(len(s), 1e-6)]
    m = coo_matrix((np.concatenate(c), (np.concatenate(i), np.concatenate(j))), shape=(n + len(seeds),) * 2).tocsr()
    d = dijkstra(m, directed=True, indices=[n + k for k in range(len(seeds))])[:, :n]
    return np.where(np.isfinite(d.min(0)), d.argmin(0), -1), d


def align(a, b):
    """Smallest rotation from direction a to b."""
    a, b = np.array(a, float), np.array(b, float) / np.linalg.norm(b)
    v, c = np.cross(a, b), a @ b
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + k + k @ k / (1 + c)


def patch(v, uv, col, W, inv, q, f, fp):
    """Close the holes that the removed head and props leave in the costume: rings from the rim to its middle, in one
    plain colour of the rim. Label 3, shown only with the player's own head (holes in the hands are always closed)."""
    from collections import defaultdict
    b = q[fp == 0]; cnt = defaultdict(int); src = {}
    for t, o in zip(b, f[fp == 0]):
        for a, c in ((0, 1), (1, 2), (2, 0)):
            cnt[(min(t[a], t[c]), max(t[a], t[c]))] += 1; src[(t[a], t[c])] = (o[a], o[c])
    nxt = defaultdict(list)
    for (a, c), o in src.items():
        if cnt[(min(a, c), max(a, c))] == 1: nxt[c].append((a, o[1]))       # reversed: the patch faces the same way
    cut = set(q[fp != 0].ravel())
    nv, nn, nu, nw, nf, nl, ns = [], [], [], [], [], [], []
    headv = set(q[fp == 1].ravel())
    while nxt:
        s0 = next(iter(nxt)); loop = []; cur = s0
        while nxt.get(cur):
            a, o = nxt[cur].pop()
            if not nxt[cur]: del nxt[cur]
            loop.append((cur, o)); cur = a
            if cur == s0: break
        if len(loop) < 5 or sum(x[0] in cut for x in loop) < len(loop) * .6: continue
        ids = np.array([x[1] for x in loop]); P = v[ids]
        lab_ = 3 if sum(x[0] in headv for x in loop) > len(loop) * .5 else 0
        C = np.median(col[ids], 0); best = ids[np.linalg.norm(col[ids] - C, axis=1).argmin()]
        base = len(v) + sum(len(x) for x in nv); m = len(ids); rings = 6
        R, Wt = [P], [W[ids]]
        for _ in range(1, rings):
            x, w = R[-1], Wt[-1]
            for _ in range(5): x = .5 * x + .25 * (np.roll(x, 1, 0) + np.roll(x, -1, 0)); w = .5 * w + .25 * (np.roll(w, 1, 0) + np.roll(w, -1, 0))
            k = 1. / (rings - len(R) + 1)
            mid = x.mean(0); R.append(x + (mid - x) * k); Wt.append(w + (w.mean(0) - w) * k)
        R.append(R[-1].mean(0, keepdims=True)); Wt.append(Wt[-1].mean(0, keepdims=True))
        X = np.vstack(R); nv.append(X); nw.append(np.vstack(Wt)); nu.append(np.repeat(uv[best][None], len(X), 0)); ns.append(np.zeros(len(X)))
        T = []
        for r_ in range(rings - 1):
            for i in range(m):
                a, c = r_ * m + i, r_ * m + (i + 1) % m
                T += [(a, c, c + m), (a, c + m, a + m)]
        e0 = (rings - 1) * m; T += [(e0 + i, e0 + (i + 1) % m, e0 + m) for i in range(m)]
        T = np.array(T)
        g = np.cross(X[T[:, 1]] - X[T[:, 0]], X[T[:, 2]] - X[T[:, 0]]); N = np.zeros_like(X)
        for j in range(3): np.add.at(N, T[:, j], g)
        nn.append(N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-12)); nf.append(T + base); nl.append(np.full(len(T), lab_))
    if not nv: return f, fp, None
    return np.vstack([f] + nf), np.concatenate([fp] + nl), {"v": np.vstack(nv), "n": np.vstack(nn), "uv": np.vstack(nu), "w": np.vstack(nw), "skin": np.concatenate(ns)}


def build(name, folder, out):
    import trimesh
    from PIL import Image
    cfg = CFG[name]
    m = list(trimesh.load(f"{folder}/{name}_d.glb", process=False).geometry.values())[0]
    v, f, uv = np.array(m.vertices), np.array(m.faces), np.array(m.visual.uv)
    nrm = np.array(m.vertex_normals)
    tex = m.visual.material.baseColorTexture.convert("RGB")
    px = np.asarray(tex, float) / 255
    h, w = px.shape[:2]
    col = lab(px[np.clip(((1 - uv[:, 1]) * h).astype(int) % h, 0, h - 1), np.clip((uv[:, 0] * w).astype(int) % w, 0, w - 1)])
    # welded copy for everything that follows the surface
    _, first, inv = np.unique(np.round(v * 20000).astype(int), axis=0, return_index=True, return_inverse=True)
    inv = inv.ravel(); p = v[first]; n = len(p); q = inv[f]
    cc = np.zeros((n, 3)); np.add.at(cc, inv, col); cc /= np.bincount(inv, minlength=n)[:, None]
    e = np.unique(np.sort(np.vstack([q[:, [0, 1]], q[:, [1, 2]], q[:, [2, 0]]]), 1), axis=0); e = e[e[:, 0] != e[:, 1]]
    ln = np.linalg.norm(p[e[:, 0]] - p[e[:, 1]], axis=1) + 1e-6
    dc = np.linalg.norm(cc[e[:, 0]] - cc[e[:, 1]], axis=1)
    J = {k: np.array(x, float) for k, x in cfg["j"].items()}

    # ---- parts: 0 costume, 1 head, 2 prop
    ball = lambda l: np.unique(np.concatenate([np.where(np.linalg.norm(p - np.array(b[:3]), axis=1) < b[3])[0] for b in l])) if l else np.array([], int)
    hs, bs, ps = ball(cfg["head"]), ball(cfg["body"]), ball(cfg["prop"])
    bs = np.union1d(bs, np.where((p[:, 1] < J["Hips"][1] - .09) & (np.abs(p[:, 0]) < .2) & (p[:, 2] > -.0))[0])
    bs = np.setdiff1d(np.setdiff1d(bs, hs), ps); hs = np.setdiff1d(hs, ps)
    part, _ = spread(n, e, ln * (1 + dc * cfg.get("colour", .6)), [bs, hs, ps])
    part[part < 0] = 0
    if "cut" in cfg: part[cfg["cut"](p, cc) & (part != 1)] = 2

    # even out the border between the parts
    from scipy.sparse import coo_matrix as _coo
    ad = _coo((np.ones(len(e) * 2), (np.r_[e[:, 0], e[:, 1]], np.r_[e[:, 1], e[:, 0]])), shape=(n, n)).tocsr()
    for _ in range(6):
        vote = np.stack([ad @ (part == k).astype(float) for k in range(3)], 1); vote[np.arange(n), part] += 1.5
        part = vote.argmax(1)

    # ---- skin weights
    names = [b for b in list(NEXT) if b != "Head"] + ["L_ToeBase", "R_ToeBase"]
    dist = []
    for b in names:
        a = J[b]; z = J[NEXT[b]] if b in NEXT else a + np.array([0, -.005, .03])
        dist.append(seg_dist(p, a, z)[0] / (GIRTH[b.split("_")[-1]] * (cfg.get("torso", 1) if b in ("Spine", "Chest", "UpperChest") else 1)))
    dist = np.array(dist)
    near = dist.argmin(0); ok = dist.min(0) < 1.0
    seeds = [np.where((near == k) & ok & (part == 0))[0] for k in range(len(names))]
    keep = part[e[:, 0]] == part[e[:, 1]]
    lb, _ = spread(n, e[keep], ln[keep], seeds)
    lb[lb < 0] = near[lb < 0]
    W = np.zeros((n, len(names) + 1)); W[np.arange(n), lb] = 1
    H = len(names)
    W[part == 1] = 0; W[part == 1, H] = 1
    # cloth below the hips: follows the hips and, more towards the hem, the legs
    yc, rl = cfg["cloth"]
    leg = np.minimum.reduce([seg_dist(p, J[s + "_" + a], J[s + "_" + b])[0] for s in "LR" for a, b in (("UpperLeg", "LowerLeg"), ("LowerLeg", "Foot"), ("Foot", "ToeBase"))])
    armb = np.array([any(x in nm for x in ("Arm", "Hand", "Shoulder")) for nm in names] + [False])
    loose = np.clip((yc - p[:, 1]) / .06, 0, 1) * (1 if rl <= 0 else np.clip((leg - rl) / .02, 0, 1)) * (part == 0) * (~armb[lb])
    if "tabard" in cfg:      # narrow cloth between the legs, in front
        tx, tw_, tz = cfg["tabard"]
        loose = np.maximum(loose, np.clip((yc - .02 - p[:, 1]) / .04, 0, 1) * (np.abs(p[:, 0] - tx) < tw_) * (p[:, 2] > tz) * (part == 0))
    if rl <= 0: loose *= np.clip((p[:, 1] - .012) / .01, 0, 1)
    drop = np.clip((yc - p[:, 1]) / yc, 0, 1)
    side = 1 / (1 + np.exp(-(p[:, 0] - J["Hips"][0]) / .035))
    C = np.zeros_like(W); I = names.index
    al = .62 * np.clip(drop * 1.9, 0, 1) if rl > 0 else .80 * np.clip(drop * 2.2, 0, 1)
    lo = np.clip((drop - .45) * 1.1, 0, .5)
    C[:, I("Hips")] = 1 - al
    for s, k in (("L", side), ("R", 1 - side)):
        C[:, I(s + "_UpperLeg")] = al * k * (1 - lo); C[:, I(s + "_LowerLeg")] = al * k * lo
    W = W * (1 - loose[:, None]) + C * loose[:, None]
    rib = np.zeros(n)
    if "ribbon" in cfg:
        arm = np.minimum.reduce([seg_dist(p, J["L_" + a], J["L_" + b])[0] for a, b in (("UpperArm", "LowerArm"), ("LowerArm", "Hand"), ("Hand", "Tip"))])
        rib = np.clip(cfg["ribbon"](p), 0, 1) * (arm > .045) * (part == 0)
        W[rib > 0] = 0; W[rib > 0, I("UpperChest")] = 1
    # smooth along the surface, but never across parts
    from scipy.sparse import coo_matrix, diags
    ek = e[keep]; lk = 1 / (ln[keep] + .002)
    A = coo_matrix((np.r_[lk, lk], (np.r_[ek[:, 0], ek[:, 1]], np.r_[ek[:, 1], ek[:, 0]])), shape=(n, n)).tocsr()
    D = diags(1 / np.maximum(np.asarray(A.sum(1)).ravel(), 1e-9)) @ A
    for _ in range(cfg.get("smooth", 22)):
        W2 = D @ W; W = np.where(W2.sum(1, keepdims=True) > 0, .35 * W + .65 * W2, W)
    W[part == 1] = 0; W[part == 1, H] = 1
    sway = np.maximum(loose * np.clip(drop * 1.3, 0, 1), rib)
    for _ in range(8): sway = .4 * sway + .6 * (D @ sway)
    hair = np.clip((J["Head"][1] - p[:, 1]) / .25, 0, 1) * (part == 1) * cfg["hair_loose"]
    sway = np.where(part == 1, hair, sway)

    # ---- skin colour mask (arms, legs, chest; the head keeps its own colours)
    L, a, b = cc.T
    skin = np.clip((L - 52) / 10, 0, 1) * np.clip((a - 1) / 4, 0, 1) * np.clip((24 - a) / 4, 0, 1) * np.clip((b - 3) / 4, 0, 1) * np.clip((34 - b) / 6, 0, 1)

    bones = names + ["Head"]
    if cfg.get("fingers"):
        for s in "LR":
            hnd, tip = J[s + "_Hand"], J[s + "_Tip"]
            d = (tip - hnd); L_ = np.linalg.norm(d); d /= L_
            k1, k2 = hnd + d * L_ * .46, hnd + d * L_ * .74
            J[s + "_Middle1"], J[s + "_Middle2"] = k1, k2
            t = (p - hnd) @ d / L_
            f1, f2 = np.clip((t - .38) / .16, 0, 1), np.clip((t - .66) / .16, 0, 1)
            wh = W[:, I(s + "_Hand")].copy()
            W[:, I(s + "_Hand")] = wh * (1 - f1)
            W = np.column_stack([W, wh * f1 * (1 - f2), wh * f1 * f2]); bones += [s + "_Middle1", s + "_Middle2"]
            PARENT[s + "_Middle1"], PARENT[s + "_Middle2"] = s + "_Hand", s + "_Middle1"

    # ---- write: four weights per vertex, parts as separate surfaces
    W = W[inv]; top = np.argsort(-W, 1)[:, :4]; tw = np.take_along_axis(W, top, 1); tw /= tw.sum(1, keepdims=True)
    fp = np.array([np.bincount(part[t], minlength=3).argmax() for t in q])
    f, fp, more = patch(v, uv, col, W, inv, q, f, fp)
    if more:
        v, nrm, uv = np.vstack([v, more["v"]]), np.vstack([nrm, more["n"]]), np.vstack([uv, more["uv"]])
        W = np.vstack([W, more["w"]]); top = np.argsort(-W, 1)[:, :4]; tw = np.take_along_axis(W, top, 1); tw /= tw.sum(1, keepdims=True)
    rot = {}
    for bn in bones:
        k = bn.split("_")[-1]; sd = -1 if bn[0] == "R" else 1
        if k in ("UpperArm", "LowerArm", "Hand"): rot[bn] = align((sd, 0, 0), J[NEXT[bn]] - J[bn])
        elif k in ("UpperLeg", "LowerLeg"): rot[bn] = align((0, -1, 0), J[NEXT[bn]] - J[bn])
        elif k.startswith("Middle"): rot[bn] = rot[bn[0] + "_Hand"]
        else: rot[bn] = np.eye(3)
    info = {"sex": cfg["sex"], "bones": [], "parts": []}
    for bn in bones:
        o = J[bn]
        par = PARENT.get(bn)
        loc = rot[par].T @ (o - J[par]) if par else o
        info["bones"].append({"n": B + (bn if "_" in bn else "C_" + bn), "at": [round(float(x), 5) for x in loc], "p": [round(float(x), 5) for x in o],
                              "r": [round(float(x), 6) for x in rot[bn].T.ravel()]})     # columns of the basis
    raw = bytearray()
    sw = sway[inv]; sk = skin[inv] * (part[inv] == 0)
    if more: sw, sk = np.r_[sw, np.zeros(len(more["v"]))], np.r_[sk, more["skin"] * 0]
    for k, nm in ((0, "body"), (1, "head"), (3, "fill")):
        fk = f[fp == k]
        if not len(fk): continue
        us, ni = np.unique(fk, return_inverse=True)
        info["parts"].append({"n": nm, "v": len(us), "i": int(ni.size), "at": len(raw)})
        raw += v[us].astype("<f4").tobytes() + nrm[us].astype("<f4").tobytes() + np.column_stack([uv[us, 0], 1 - uv[us, 1]]).astype("<f4").tobytes()
        raw += (np.column_stack([sw[us], sk[us]]) * 255).astype("u1").tobytes() + top[us].astype("u1").tobytes() + np.round(tw[us] * 255).astype("u1").tobytes()
        raw += ni.reshape(-1, 3)[:, [0, 2, 1]].astype("<u4").tobytes()        # Godot: clockwise = front
    import gzip
    os.makedirs(out, exist_ok=True)
    open(f"{out}/{name}.cos", "wb").write(gzip.compress(bytes(raw), 9, mtime=0)); info["size"] = len(raw)
    json.dump(info, open(f"{out}/{name}.json", "w"), separators=(",", ":"))
    mt = m.visual.material
    tex.resize((2048, 2048), Image.LANCZOS).save(f"{out}/{name}_a.webp", quality=88)
    nt, orm = mt.normalTexture.convert("RGB").resize((1024, 1024), Image.LANCZOS), mt.metallicRoughnessTexture.convert("RGB").resize((1024, 1024), Image.LANCZOS)
    N, O = np.asarray(nt), np.asarray(orm)
    # r, g = normal, b = roughness, a = metal
    Image.fromarray(np.dstack([N[..., 0], N[..., 1], O[..., 1], O[..., 2]])).save(f"{out}/{name}_n.webp", quality=90, exact=True)
    # preview of the split and the weights
    pal = np.random.RandomState(4).rand(W.shape[1], 3)
    pc = np.array([[.5, .5, .5], [1, .2, .2], [.1, .9, .1]])[part[inv]]
    nv = len(pc); wc = (W @ pal)[:nv]
    for nm, c in (("part", pc), ("w", wc), ("sway", np.column_stack([sw, sk, sk * 0])[:nv])):
        trimesh.Trimesh(v[:nv], f[(f < nv).all(1)], vertex_colors=(c * 255).astype("u1"), process=False).export(f"{folder}/{name}_{nm}.glb")
    print(name, "faces", [(fp == i).sum() for i in range(3)], os.path.getsize(f"{out}/{name}.cos") // 1024, "KB")


if __name__ == "__main__":
    folder, out = sys.argv[1:3]
    for nm in sys.argv[3:] or CFG:
        build(nm, folder, out)
