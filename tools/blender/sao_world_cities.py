"""
SAO World - 4 kota Floor 1 dalam satu script (pilih lewat CITY):
  DAWNHOLD  Kota Awal: Menara Kristal, katedral, distrik kanal, Monumen Kehidupan
  MARISA    Pelabuhan: laut di timur, dermaga, mercusuar
  SYLVARIA  Desa elf: Pohon Dunia raksasa, hutan di dalam desa
  IRONCREST Benteng: tembok tinggi, Api Abadi, Sarang Naga
Semua kota memakai pulau, padang & reruntuhan yang sama dari Kota Awal.
Blockout environment, procedural rocks & ruin pillars, PBR materials, lighting.

Target  : Blender 4.0 - 4.5 (Cycles / Eevee / Eevee Next). Most parts also work in 3.6 and 5.x.
Run     : Blender > tab Scripting > Open > pilih file ini > Run Script (Alt+P).
Satuan  : 1 unit = 1 meter. Plaza Menara Kristal di (0, 0). +Y = utara.

Collections yang dibuat:
  SAO_Terrain   terrain pulau melayang + tebing bawah
  SAO_Town      tembok, gerbang, rumah, menara kristal, katedral, pasar, kanal
  SAO_Ruins     reruntuhan kuno, pilar, akuaduk, patung patah
  SAO_Nature    pohon, pohon kristal, semak, bunga, batu, danau
  SAO_Props     lentera, kemah, gerobak, dermaga
  SAO_Lighting  matahari, fill, kabut volumetrik, kamera

Ubah bagian CONFIG di bawah sesuai kebutuhan.
"""

import bpy
import bmesh
import math
import random
from mathutils import Vector, Matrix, Euler, noise

# =====================================================================
# CONFIG
# =====================================================================
SEED = 7
CITY = "DAWNHOLD"              # "DAWNHOLD" | "MARISA" | "SYLVARIA" | "IRONCREST"
RENDER_ENGINE = "EEVEE"        # "EEVEE" atau "CYCLES"
TIME_OF_DAY = "morning"        # "morning" | "noon" | "sunset" | "night"
RESOLUTION = (1920, 1080)      # (3840, 2160) untuk UHD
CYCLES_SAMPLES = 256
EEVEE_SAMPLES = 64
TERRAIN_SIZE = 600.0           # sisi terrain (m)
TERRAIN_RES = 240              # segmen per sisi (240 -> 2.5 m per kotak)
USE_FOG = True                 # kabut volumetrik (lebih lambat di Cycles)
DENSITY = 1.0                  # pengali jumlah pohon/semak/bunga/batu (0.3 untuk PC lemah)
CLEAR_SCENE = True             # hapus isi scene sebelum membangun
EXPORT_GLB = False             # True -> ekspor .glb untuk game engine / SAO Launcher
EXPORT_PATH = "//sao_city.glb"

random.seed(SEED)

TOWN_HALF_X, TOWN_HALF_Y = 120.0, 90.0
TOWN_Z = 1.0
LAKE_C = Vector((170.0, -200.0, 0.0))
LAKE_R = (60.0, 40.0)
LAKE_Z = -1.6
RUINS_C = Vector((-190.0, -230.0, 0.0))
RUINS_Z = 1.5
ISLAND_R = 296.0

# Jalan tanah di luar tembok (polyline x, y)
ROADS = [
    [(0, -92), (0, -150), (-60, -190), (-150, -225), (-185, -230)],   # ke Reruntuhan
    [(0, -150), (60, -172), (112, -188)],                            # ke Danau
    [(-122, 0), (-170, 12), (-250, 30)],                             # Gerbang Barat ke hutan
    [(98, 92), (110, 150), (130, 240)],                              # Gerbang Colosseum ke utara
]

TOD = {
    "morning": dict(elev=28, azim=115, sun=4.5, kelvin=5200, sky=0.35, fog=0.004, lamp=0.5, fill=0.45),
    "noon":    dict(elev=60, azim=160, sun=6.0, kelvin=6000, sky=0.45, fog=0.002, lamp=0.0, fill=0.35),
    "sunset":  dict(elev=6,  azim=250, sun=3.0, kelvin=3200, sky=0.30, fog=0.008, lamp=1.0, fill=0.30),
    "night":   dict(elev=35, azim=200, sun=0.15, kelvin=9000, sky=0.02, fog=0.006, lamp=1.8, fill=0.05),
}[TIME_OF_DAY]


# =====================================================================
# UTIL
# =====================================================================
def srgb(h, mul=1.0):
    h = h.lstrip('#')
    c = [int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]
    lin = [x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return (min(lin[0] * mul, 1.0), min(lin[1] * mul, 1.0), min(lin[2] * mul, 1.0), 1.0)


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / (b - a)))
    return t * t * (3.0 - 2.0 * t)


def lerp(a, b, t):
    return a + (b - a) * t


def safe_set(obj, attr, val):
    try:
        setattr(obj, attr, val)
        return True
    except Exception:
        return False


def kelvin(k):
    t = k / 100.0
    if t <= 66:
        r = 255.0
        g = 99.4708025861 * math.log(t) - 161.1195681661
    else:
        r = 329.698727446 * ((t - 60) ** -0.1332047592)
        g = 288.1221695283 * ((t - 60) ** -0.0755148492)
    if t >= 66:
        b = 255.0
    elif t <= 19:
        b = 0.0
    else:
        b = 138.5177312231 * math.log(t - 10) - 305.0447927307
    return tuple(max(0.0, min(255.0, v)) / 255.0 for v in (r, g, b))


def M(loc=(0, 0, 0), rot=(0, 0, 0), scale=(1, 1, 1)):
    return Matrix.LocRotScale(Vector(loc), Euler(rot), Vector(scale))


def chance(p):
    return random.random() < p


def count(n):
    return max(1, int(n * DENSITY))


# =====================================================================
# SCENE & COLLECTIONS
# =====================================================================
scene = bpy.context.scene

if CLEAR_SCENE:
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    for c in list(bpy.data.collections):
        bpy.data.collections.remove(c)
    for blocks in (bpy.data.meshes, bpy.data.materials, bpy.data.lights,
                   bpy.data.cameras, bpy.data.curves, bpy.data.worlds):
        for b in list(blocks):
            if b.users == 0:
                blocks.remove(b)


def coll(name):
    c = bpy.data.collections.get(name)
    if c is None:
        c = bpy.data.collections.new(name)
        scene.collection.children.link(c)
    return c


C_TERRAIN = coll("SAO_Terrain")
C_TOWN = coll("SAO_Town")
C_RUINS = coll("SAO_Ruins")
C_NATURE = coll("SAO_Nature")
C_PROPS = coll("SAO_Props")
C_LIGHT = coll("SAO_Lighting")


# =====================================================================
# MATERIALS (Principled BSDF, compatible 3.6 / 4.x / 5.x socket names)
# =====================================================================
def sock(node, *names):
    for n in names:
        s = node.inputs.get(n)
        if s is not None:
            return s
    return None


def setv(node, val, *names):
    s = sock(node, *names)
    if s is not None:
        try:
            s.default_value = val
        except Exception:
            pass
    return s


def feed(nt, socket, v):
    if socket is None:
        return
    if isinstance(v, bpy.types.NodeSocket):
        nt.links.new(v, socket)
    else:
        try:
            socket.default_value = v
        except Exception:
            pass


def mix_rgb(nt, fac, a, b):
    n = nt.nodes.new("ShaderNodeMix")
    n.data_type = 'RGBA'
    f = [s for s in n.inputs if s.name == "Factor" and s.type == 'VALUE'][0]
    A = [s for s in n.inputs if s.name == "A" and s.type == 'RGBA'][0]
    B = [s for s in n.inputs if s.name == "B" and s.type == 'RGBA'][0]
    feed(nt, f, fac)
    feed(nt, A, a)
    feed(nt, B, b)
    return [s for s in n.outputs if s.type == 'RGBA'][0]


def map_range(nt, value, fmin, fmax, tmin=0.0, tmax=1.0):
    n = nt.nodes.new("ShaderNodeMapRange")
    feed(nt, n.inputs[0], value)
    n.inputs[1].default_value = fmin
    n.inputs[2].default_value = fmax
    n.inputs[3].default_value = tmin
    n.inputs[4].default_value = tmax
    return n.outputs[0]


def noise_fac(nt, scale, detail=4.0, coord="Object"):
    tc = nt.nodes.new("ShaderNodeTexCoord")
    nz = nt.nodes.new("ShaderNodeTexNoise")
    nt.links.new(tc.outputs[coord], nz.inputs["Vector"])
    setv(nz, scale, "Scale")
    setv(nz, detail, "Detail")
    return nz.outputs["Fac"]


def normal_z(nt):
    g = nt.nodes.new("ShaderNodeNewGeometry")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    nt.links.new(g.outputs["Normal"], sep.inputs[0])
    return sep.outputs[2]


def new_mat(name):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    bsdf = nt.nodes.get("Principled BSDF")
    out = nt.nodes.get("Material Output")
    return m, nt, bsdf, out


def pbr(name, hexcol, rough=0.6, metal=0.0, var=0.08, var_scale=0.35,
        bump=0.0, bump_scale=2.0, moss=False, moss_hex="#5E8C3A",
        sss=0.0, sss_radius=(1.0, 0.6, 0.3), emit=None, emit_strength=0.0,
        transmission=0.0, ior=1.45, translucent=0.0):
    m, nt, bsdf, out = new_mat(name)
    base = srgb(hexcol)
    color = base
    if var > 0:
        color = mix_rgb(nt, noise_fac(nt, var_scale), srgb(hexcol, 1.0 - var), srgb(hexcol, 1.0 + var))
    if moss:
        mz = map_range(nt, normal_z(nt), 0.55, 0.9)
        color = mix_rgb(nt, mz, color, srgb(moss_hex))
    feed(nt, sock(bsdf, "Base Color"), color)
    setv(bsdf, rough, "Roughness")
    setv(bsdf, metal, "Metallic")
    if bump > 0:
        b = nt.nodes.new("ShaderNodeBump")
        setv(b, bump, "Strength")
        setv(b, 0.1, "Distance")
        nt.links.new(noise_fac(nt, bump_scale, 8.0), b.inputs["Height"])
        nt.links.new(b.outputs["Normal"], bsdf.inputs["Normal"])
    if sss > 0:
        setv(bsdf, sss, "Subsurface Weight", "Subsurface")
        setv(bsdf, sss_radius, "Subsurface Radius")
        setv(bsdf, 0.1, "Subsurface Scale")
        setv(bsdf, base, "Subsurface Color")
    if emit is not None:
        setv(bsdf, srgb(emit), "Emission Color", "Emission")
        setv(bsdf, emit_strength, "Emission Strength")
    if transmission > 0:
        setv(bsdf, transmission, "Transmission Weight", "Transmission")
        setv(bsdf, ior, "IOR")
        safe_set(m, "use_screen_refraction", True)
    if translucent > 0:
        tr = nt.nodes.new("ShaderNodeBsdfTranslucent")
        setv(tr, base, "Color")
        mx = nt.nodes.new("ShaderNodeMixShader")
        mx.inputs[0].default_value = translucent
        nt.links.new(bsdf.outputs[0], mx.inputs[1])
        nt.links.new(tr.outputs[0], mx.inputs[2])
        nt.links.new(mx.outputs[0], out.inputs["Surface"])
    m.diffuse_color = base  # warna viewport solid
    return m


def terrain_material():
    m, nt, bsdf, out = new_mat("M_Terrain")
    grass = mix_rgb(nt, noise_fac(nt, 0.04, 3.0), srgb("#5E9E43"), srgb("#A6D36A"))
    grass = mix_rgb(nt, map_range(nt, noise_fac(nt, 0.6, 2.0), 0.55, 0.75), grass, srgb("#7DBE55"))
    rockf = map_range(nt, normal_z(nt), 0.9, 0.74)                 # lereng curam -> batu
    col = mix_rgb(nt, rockf, grass, srgb("#8F887C"))
    attr = nt.nodes.new("ShaderNodeAttribute")
    attr.attribute_name = "road"
    col = mix_rgb(nt, attr.outputs["Fac"], col, srgb("#A88A62"))  # jalan tanah
    feed(nt, sock(bsdf, "Base Color"), col)
    setv(bsdf, 0.88, "Roughness")
    b = nt.nodes.new("ShaderNodeBump")
    setv(b, 0.25, "Strength")
    nt.links.new(noise_fac(nt, 3.0, 8.0), b.inputs["Height"])
    nt.links.new(b.outputs["Normal"], bsdf.inputs["Normal"])
    m.diffuse_color = srgb("#7DBE55")
    return m


def fog_material(density):
    m = bpy.data.materials.new("M_Fog")
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        if n.type == 'BSDF_PRINCIPLED':
            nt.nodes.remove(n)
    out = nt.nodes.get("Material Output")
    vol = nt.nodes.new("ShaderNodeVolumePrincipled")
    setv(vol, srgb("#FFE9CF"), "Color")
    setv(vol, density, "Density")
    setv(vol, 0.6, "Anisotropy")
    nt.links.new(vol.outputs[0], out.inputs["Volume"])
    return m


MAT = dict(
    stone=pbr("M_Limestone", "#6E6A66" if CITY == "IRONCREST" else "#B9AE9A", 0.82, bump=0.6, bump_scale=3.0),
    ruin=pbr("M_RuinStone", "#A39A8A", 0.9, var=0.12, bump=0.9, bump_scale=2.5, moss=True),
    paving=pbr("M_Paving", "#9C9488", 0.78, var=0.1, var_scale=1.2, bump=0.5, bump_scale=6.0),
    plaster=pbr("M_Plaster", "#EADBC3", 0.85, var=0.03),
    roof_red=pbr("M_Roof_A", {"MARISA": "#1565C0", "SYLVARIA": "#4E7D3A", "IRONCREST": "#4E342E"}.get(CITY, "#C8553D"), 0.6, var=0.08, bump=0.3, bump_scale=8.0),
    roof_blue=pbr("M_Roof_B", {"MARISA": "#EF6C00", "SYLVARIA": "#2E7D6B", "IRONCREST": "#8E1B1B"}.get(CITY, "#2F5D8C"), 0.6, var=0.08, bump=0.3, bump_scale=8.0),
    wood=pbr("M_Wood", "#7A5233", 0.7, var=0.1, var_scale=2.0, bump=0.3, bump_scale=12.0),
    iron=pbr("M_Iron", "#4A4A50", 0.45, metal=1.0, var=0.0),
    bronze=pbr("M_Bronze", "#9C6B3A", 0.38, metal=1.0, var=0.05),
    marble=pbr("M_Marble", "#E8E4DC", 0.3, var=0.05, var_scale=1.5),
    darkstone=pbr("M_MonumentStone", "#1D1F24", 0.25, var=0.0),
    glass_warm=pbr("M_WindowWarm", "#FFD9A0", 0.2, var=0.0, emit="#FFC37A", emit_strength=0.6 + TOD["lamp"]),
    lamp=pbr("M_LanternGlass", "#FFE2B0", 0.1, var=0.0, emit="#FFB862", emit_strength=2.5 + TOD["lamp"] * 2),
    fire=pbr("M_Fire", "#FF7A2A", 0.5, var=0.0, emit="#FF7A2A", emit_strength=6.0),
    crystal=pbr("M_Crystal", "#7FE7FF", 0.05, var=0.0, transmission=0.9, ior=1.55,
                emit="#7FE7FF", emit_strength=6.0),
    crystal_wild=pbr("M_CrystalWild", "#B58CFF", 0.08, var=0.0, transmission=0.8, ior=1.55,
                     emit="#9C6BFF", emit_strength=4.0),
    stained=pbr("M_StainedGlass", "#6A5ACD", 0.2, var=0.0, emit="#8F7BFF", emit_strength=1.5),
    names_red=pbr("M_NameStrike", "#FF3B3B", 0.4, var=0.0, emit="#FF3B3B", emit_strength=1.2),
    water=pbr("M_Water", "#2B8FA3", 0.03, var=0.0, bump=0.08, bump_scale=0.6,
              transmission=1.0, ior=1.33),
    bark=pbr("M_Bark", "#5B4030", 0.9, var=0.12, var_scale=3.0, bump=0.8, bump_scale=10.0),
    leaf=pbr("M_Leaf", "#5FA640", 0.55, var=0.15, var_scale=0.8, sss=0.3, translucent=0.25),
    leaf_dark=pbr("M_LeafDark", "#3F7F35", 0.6, var=0.12, var_scale=0.8, sss=0.3, translucent=0.2),
    leaf_crystal=pbr("M_LeafCrystal", "#56D6C2", 0.4, var=0.1, sss=0.4, translucent=0.3,
                     emit="#56D6C2", emit_strength=0.4),
    cliff=pbr("M_Cliff", "#7B7266", 0.92, var=0.15, var_scale=0.08, bump=1.0, bump_scale=0.5),
    cloth_red=pbr("M_Cloth_Red", "#B8333A", 0.8, var=0.04, sss=0.1, translucent=0.15),
    cloth_blue=pbr("M_Cloth_Blue", "#2E5FA8", 0.8, var=0.04, sss=0.1, translucent=0.15),
    cloth_yellow=pbr("M_Cloth_Yellow", "#E0B23A", 0.8, var=0.04, sss=0.1, translucent=0.15),
    cloth_green=pbr("M_Cloth_Green", "#3E8E5A", 0.8, var=0.04, sss=0.1, translucent=0.15),
    cloth_white=pbr("M_Cloth_White", "#EFE8DA", 0.8, var=0.04, sss=0.1, translucent=0.2),
    hay=pbr("M_Hay", "#D9B65C", 0.9, var=0.15, var_scale=4.0),
    flower_pink=pbr("M_Flower_Pink", "#FF8FB8", 0.5, var=0.0, sss=0.3),
    flower_yellow=pbr("M_Flower_Yellow", "#FFD84A", 0.5, var=0.0, sss=0.3),
    flower_white=pbr("M_Flower_White", "#F7F4FF", 0.5, var=0.0, sss=0.3),
    ash=pbr("M_Ash", "#3A3632", 0.95, var=0.1),
    terrain=terrain_material(),
)
CLOTHS = [MAT["cloth_red"], MAT["cloth_blue"], MAT["cloth_yellow"], MAT["cloth_green"], MAT["cloth_white"]]


# =====================================================================
# MESH BUILDERS (bmesh, tanpa bpy.ops -> cepat & tidak tergantung context)
# =====================================================================
def faces_of(verts):
    return {f for v in verts for f in v.link_faces}


def set_mi(verts, mi):
    for f in faces_of(verts):
        f.material_index = mi


def add_cube(bm, loc, size, rot=(0, 0, 0), mi=0):
    r = bmesh.ops.create_cube(bm, size=1.0, matrix=M(loc, rot, size))
    set_mi(r["verts"], mi)
    return r["verts"]


def add_cyl(bm, loc, r1, r2, depth, segs=16, rot=(0, 0, 0), mi=0, cap=True):
    r = bmesh.ops.create_cone(bm, cap_ends=cap, cap_tris=False, segments=segs,
                              radius1=r1, radius2=r2, depth=depth, matrix=M(loc, rot))
    set_mi(r["verts"], mi)
    return r["verts"]


def add_ico(bm, loc, r, sub=2, scale=(1, 1, 1), mi=0, rot=(0, 0, 0)):
    res = bmesh.ops.create_icosphere(bm, subdivisions=sub, radius=r, matrix=M(loc, rot, scale))
    set_mi(res["verts"], mi)
    return res["verts"]


def add_bipyramid(bm, loc, r, h_up, h_down, segs=6, rot=(0, 0, 0), mi=0):
    """Kristal: dua kerucut bertemu di sabuk."""
    mat = M(loc, rot)
    ring = [bm.verts.new(mat @ Vector((math.cos(a) * r, math.sin(a) * r, 0.0)))
            for a in (i * 2 * math.pi / segs for i in range(segs))]
    top = bm.verts.new(mat @ Vector((0, 0, h_up)))
    bot = bm.verts.new(mat @ Vector((0, 0, -h_down)))
    for i in range(segs):
        a, b = ring[i], ring[(i + 1) % segs]
        bm.faces.new((a, b, top)).material_index = mi
        bm.faces.new((b, a, bot)).material_index = mi
    return ring + [top, bot]


def add_gable(bm, loc, w, d, rise, rz=0.0, over=0.6, mi=0):
    """Atap pelana, bubungan sepanjang sumbu Y lokal."""
    hw, hd = w / 2 + over, d / 2 + over
    z0 = loc[2]
    pts = [(-hw, -hd, 0), (hw, -hd, 0), (hw, hd, 0), (-hw, hd, 0), (0, -hd, rise), (0, hd, rise)]
    R = Matrix.Rotation(rz, 3, 'Z')
    o = Vector((loc[0], loc[1], z0))
    vs = [bm.verts.new(o + R @ Vector(p)) for p in pts]
    for f in ((0, 1, 4), (3, 5, 2), (1, 2, 5, 4), (3, 0, 4, 5), (0, 3, 2, 1)):
        bm.faces.new([vs[i] for i in f]).material_index = mi
    return vs


def add_torus(bm, loc, R, r, seg_u=24, seg_v=8, rot=(0, 0, 0), mi=0):
    mat = M(loc, rot)
    grid = []
    for i in range(seg_u):
        u = i * 2 * math.pi / seg_u
        row = []
        for j in range(seg_v):
            v = j * 2 * math.pi / seg_v
            p = Vector(((R + r * math.cos(v)) * math.cos(u),
                        (R + r * math.cos(v)) * math.sin(u),
                        r * math.sin(v)))
            row.append(bm.verts.new(mat @ p))
        grid.append(row)
    for i in range(seg_u):
        for j in range(seg_v):
            a = grid[i][j]
            b = grid[(i + 1) % seg_u][j]
            c = grid[(i + 1) % seg_u][(j + 1) % seg_v]
            d = grid[i][(j + 1) % seg_v]
            bm.faces.new((a, b, c, d)).material_index = mi


def finish(name, bm, mats, c, loc=(0, 0, 0), rz=0.0, smooth=False):
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    for m in mats:
        me.materials.append(m)
    if smooth:
        for p in me.polygons:
            p.use_smooth = True
    ob = bpy.data.objects.new(name, me)
    ob.location = Vector(loc)
    ob.rotation_euler = (0, 0, rz)
    c.objects.link(ob)
    return ob


def instance(name, me, c, loc, rot=(0, 0, 0), scale=1.0):
    ob = bpy.data.objects.new(name, me)
    ob.location = Vector(loc)
    ob.rotation_euler = Euler(rot)
    ob.scale = (scale, scale, scale) if isinstance(scale, (int, float)) else scale
    c.objects.link(ob)
    return ob


def point_light(name, loc, energy, color, radius=0.2, c=None):
    ld = bpy.data.lights.new(name, 'POINT')
    ld.energy = energy
    ld.color = color
    safe_set(ld, "shadow_soft_size", radius)
    ob = bpy.data.objects.new(name, ld)
    ob.location = Vector(loc)
    (c or C_LIGHT).objects.link(ob)
    return ob


# =====================================================================
# TERRAIN (pulau melayang)
# =====================================================================
def seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    L = dx * dx + dy * dy
    t = 0.0 if L == 0 else max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / L))
    return math.hypot(px - (ax + t * dx), py - (ay + t * dy))


def road_dist(x, y):
    best = 1e9
    for line in ROADS:
        for (ax, ay), (bx, by) in zip(line, line[1:]):
            best = min(best, seg_dist(x, y, ax, ay, bx, by))
    return best


def town_dist(x, y):
    tx = max(0.0, abs(x) - TOWN_HALF_X)
    ty = max(0.0, abs(y) - TOWN_HALF_Y)
    return math.hypot(tx, ty)


def lake_dist(x, y):
    lx = (x - LAKE_C.x) / LAKE_R[0]
    ly = (y - LAKE_C.y) / LAKE_R[1]
    return math.sqrt(lx * lx + ly * ly)


def height(x, y):
    p = Vector((x * 0.0045, y * 0.0045, 0.0))
    h = noise.fractal(p, 1.0, 2.0, 5) * 7.0
    h += noise.noise(Vector((x * 0.03, y * 0.03, 3.1))) * 0.7
    d = math.hypot(x, y)
    rim = 0.6 + 0.4 * noise.noise(Vector((x * 0.01, y * 0.01, 9.0)))
    h += smoothstep(200.0, 285.0, d) * 24.0 * rim                      # bukit di tepi pulau
    rd = road_dist(x, y)
    h = lerp(h * 0.55 - 0.15, h, smoothstep(3.0, 12.0, rd))             # jalan lebih rata
    h = lerp(RUINS_Z, h, smoothstep(28.0, 60.0, (Vector((x, y, 0)) - RUINS_C).length))
    h = lerp(-4.5, h, smoothstep(0.75, 1.4, lake_dist(x, y)))            # cekungan danau
    h = lerp(TOWN_Z - 0.05, h, smoothstep(0.0, 35.0, town_dist(x, y)))   # dataran kota
    h = lerp(h, -6.0, smoothstep(ISLAND_R - 14.0, ISLAND_R, d))         # bibir tebing turun ke dasar pulau
    return h


def build_terrain():
    N = TERRAIN_RES
    half = TERRAIN_SIZE / 2
    step = TERRAIN_SIZE / N
    verts, road = [], []
    for j in range(N + 1):
        for i in range(N + 1):
            x = -half + i * step
            y = -half + j * step
            verts.append((x, y, height(x, y)))
            road.append(1.0 - smoothstep(2.5, 5.0, road_dist(x, y)))
    faces = []
    for j in range(N):
        for i in range(N):
            cx = -half + (i + 0.5) * step
            cy = -half + (j + 0.5) * step
            if math.hypot(cx, cy) > ISLAND_R:
                continue
            a = j * (N + 1) + i
            faces.append((a, a + 1, a + N + 2, a + N + 1))
    me = bpy.data.meshes.new("Terrain")
    me.from_pydata(verts, [], faces)
    me.update()
    try:
        attr = me.color_attributes.new(name="road", type='FLOAT_COLOR', domain='POINT')
        for k, v in enumerate(road):
            attr.data[k].color = (v, v, v, 1.0)
    except Exception as e:
        print("road attribute skipped:", e)
    for p in me.polygons:
        p.use_smooth = True
    me.materials.append(MAT["terrain"])
    ob = bpy.data.objects.new("Terrain_Island", me)
    C_TERRAIN.objects.link(ob)
    # Hapus vertex tak terpakai (sudut persegi di luar pulau)
    bm = bmesh.new()
    bm.from_mesh(me)
    bmesh.ops.delete(bm, geom=[v for v in bm.verts if not v.link_faces], context='VERTS')
    bm.to_mesh(me)
    bm.free()

    # Tebing bawah pulau melayang
    bm = bmesh.new()
    verts = add_cyl(bm, (0, 0, -70.0), 6.0, ISLAND_R + 1.0, 128.0, segs=96, cap=True)
    for v in verts:
        n = noise.noise(v.co * 0.03) * 0.5 + noise.noise(v.co * 0.12) * 0.15
        rr = math.hypot(v.co.x, v.co.y)
        if rr > 1.0:
            k = 1.0 + n * 0.25 * (1.0 - (v.co.z + 134.0) / 128.0 * 0.3)
            v.co.x *= k
            v.co.y *= k
        v.co.z += n * 6.0
    bmesh.ops.subdivide_edges(bm, edges=[e for e in bm.edges if abs(e.verts[0].co.z - e.verts[1].co.z) > 20],
                              cuts=4, use_grid_fill=True)
    for v in bm.verts:
        v.co += v.co.normalized() * noise.noise(v.co * 0.05) * 4.0
    finish("Island_Underside", bm, [MAT["cliff"]], C_TERRAIN, smooth=True)
    return ob


# =====================================================================
# PROCEDURAL ROCKS & RUIN PILLARS
# =====================================================================
def rock_mesh(name, seed, sub=3):
    bm = bmesh.new()
    verts = add_ico(bm, (0, 0, 0), 1.0, sub)
    off = Vector((seed * 13.1, seed * 7.7, seed * 3.3))
    for v in verts:
        n = v.co.normalized()
        d = noise.fractal(v.co * 1.4 + off, 0.8, 2.0, 4) * 0.35
        d += noise.noise(v.co * 4.0 + off) * 0.06
        v.co = n * (1.0 + d)
        if v.co.z < -0.35:
            v.co.z = -0.35 + (v.co.z + 0.35) * 0.2          # dasar rata
    sx, sy, sz = random.uniform(0.8, 1.4), random.uniform(0.7, 1.2), random.uniform(0.45, 0.9)
    bmesh.ops.scale(bm, vec=Vector((sx, sy, sz)), verts=bm.verts[:])
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    me.materials.append(MAT["ruin"])
    return me


def pillar_mesh(name, height_m=9.0, radius=0.85, broken=0.0, seed=0):
    """Pilar beralur (fluted) dengan plinth & capital. broken>0 memotong miring."""
    bm = bmesh.new()
    add_cube(bm, (0, 0, 0.35), (2.4, 2.4, 0.7))                          # plinth
    shaft_h = height_m - 1.6
    verts = add_cyl(bm, (0, 0, 0.7 + shaft_h / 2), radius, radius * 0.88, shaft_h, segs=24)
    for v in verts:
        r = math.hypot(v.co.x, v.co.y)
        if r > 0.2:
            a = math.atan2(v.co.y, v.co.x)
            k = 1.0 - 0.06 * abs(math.sin(a * 6.0))                      # 12 alur
            v.co.x *= k
            v.co.y *= k
    if broken <= 0:
        add_cyl(bm, (0, 0, height_m - 0.7), radius * 1.15, radius * 1.45, 0.5, segs=24)
        add_cube(bm, (0, 0, height_m - 0.2), (2.6, 2.6, 0.45))             # abacus
    else:
        cut_z = 0.7 + shaft_h * broken
        rnd = random.Random(seed)
        nrm = Vector((rnd.uniform(-0.5, 0.5), rnd.uniform(-0.5, 0.5), 1.0)).normalized()
        geom = bm.verts[:] + bm.edges[:] + bm.faces[:]
        bmesh.ops.bisect_plane(bm, geom=geom, plane_co=Vector((0, 0, cut_z)), plane_no=nrm,
                               clear_outer=True)
        edges = [e for e in bm.edges if e.is_boundary]
        if edges:
            bmesh.ops.holes_fill(bm, edges=edges, sides=0)
    # pelapukan
    off = Vector((seed * 5.3, seed * 1.7, 0))
    for v in bm.verts:
        v.co += Vector((noise.noise(v.co * 2.0 + off), noise.noise(v.co * 2.0 + off + Vector((9, 0, 0))), 0)) * 0.05
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    me.materials.append(MAT["ruin"])
    return me


ROCKS = [rock_mesh("Rock_%02d" % i, i + SEED) for i in range(8)]


def scatter_rock(x, y, s, c=C_NATURE, sink=0.25):
    me = random.choice(ROCKS)
    z = height(x, y) - sink * s
    return instance("Rock", me, c, (x, y, z), (0, 0, random.uniform(0, 6.28)), s)


# =====================================================================
# KOTA: tembok, gerbang, plaza, menara kristal
# =====================================================================
def wall_segment(name, p1, p2, h=10.0, t=3.0):
    p1, p2 = Vector((p1[0], p1[1], 0)), Vector((p2[0], p2[1], 0))
    L = (p2 - p1).length
    mid = (p1 + p2) / 2
    rz = math.atan2(p2.y - p1.y, p2.x - p1.x)
    bm = bmesh.new()
    add_cube(bm, (0, 0, TOWN_Z + (h - 3.0) / 2), (L, t, h + 3.0))       # fondasi 3 m masuk tanah
    n = int(L / 3.0)
    for i in range(n):
        x = -L / 2 + 1.5 + i * (L - 3.0) / max(1, n - 1)
        add_cube(bm, (x, 0, TOWN_Z + h + 0.6), (1.5, t + 0.2, 1.2))         # merlon
    return finish(name, bm, [MAT["stone"]], C_TOWN, loc=mid, rz=rz)


def tower(name, x, y, r=5.0, h=16.0, roof=None):
    bm = bmesh.new()
    add_cyl(bm, (0, 0, TOWN_Z + h / 2 - 2.0), r, r * 0.92, h + 4.0, segs=16)
    add_cyl(bm, (0, 0, TOWN_Z + h + 0.5), r * 1.12, r * 1.12, 1.0, segs=16)
    add_cyl(bm, (0, 0, TOWN_Z + h + 1.0 + r * 0.9), r * 1.2, 0.0, r * 1.8, segs=16, mi=1)
    return finish(name, bm, [MAT["stone"], roof or MAT["roof_blue"]], C_TOWN, loc=(x, y, 0))


def gate(name, x, y, rz=0.0, width=14.0):
    bm = bmesh.new()
    hw = width / 2 + 4.0
    for sx in (-1, 1):
        add_cyl(bm, (sx * hw, 0, TOWN_Z + 7.0), 4.5, 4.2, 18.0, segs=16)
        add_cyl(bm, (sx * hw, 0, TOWN_Z + 16.0 + 4.0), 5.0, 0.0, 8.0, segs=16, mi=1)
    add_cube(bm, (0, 0, TOWN_Z + 13.0), (width + 2.0, 5.0, 4.0))            # lintel
    add_cube(bm, (0, 0, TOWN_Z + 15.6), (width + 4.0, 5.6, 1.2))
    add_cube(bm, (0, -2.6, TOWN_Z + 9.5), (width, 0.4, 0.6), mi=2)          # portcullis bar
    for i in range(6):
        add_cube(bm, (-width / 2 + 1.2 + i * (width - 2.4) / 5, -2.6, TOWN_Z + 10.5), (0.25, 0.25, 2.4), mi=2)
    ob = finish(name, bm, [MAT["stone"], MAT["roof_red"], MAT["iron"]], C_TOWN, loc=(x, y, 0), rz=rz)
    # banner SAO di kedua sisi
    for sx in (-1, 1):
        bm = bmesh.new()
        add_cube(bm, (sx * (hw - 4.6), -2.9, TOWN_Z + 8.0), (2.2, 0.08, 7.0))
        finish(name + "_Banner", bm, [MAT["cloth_red"]], C_TOWN, loc=(x, y, 0), rz=rz).parent = None
    return ob


def build_walls():
    X, Y = TOWN_HALF_X, TOWN_HALF_Y
    wall_h = 16.0 if CITY == "IRONCREST" else 10.0
    segs = [
        ((-X, -Y), (-9, -Y)), ((9, -Y), (X, -Y)),           # selatan (gerbang utama)
        ((-X, Y), (89, Y)), ((107, Y), (X, Y)),             # utara (gerbang colosseum)
        ((-X, -Y), (-X, -9)), ((-X, 9), (-X, Y)),           # barat (gerbang barat)
        ((X, -Y), (X, Y)),                                  # timur
    ]
    for i, (a, b) in enumerate(segs):
        wall_segment("Wall_%02d" % i, a, b, h=wall_h)
    for i, (x, y) in enumerate(((-X, -Y), (X, -Y), (X, Y), (-X, Y), (-X, -45), (X, 0), (0, Y), (-60, -Y), (60, -Y))):
        tower("WallTower_%02d" % i, x, y, r=5.0 if i < 4 else 3.8, h=16.0 if i < 4 else 13.0)
    gate("Gate_South", 0, -Y, 0.0, 14.0)
    gate("Gate_West", -X, 0, math.pi / 2, 14.0)
    gate("Gate_Colosseum", 98, Y, 0.0, 14.0)
    # tambalan dinding & bekas cakaran di sisi selatan (storytelling)
    for i in range(5):
        bm = bmesh.new()
        add_cube(bm, (0, 0, 0), (random.uniform(2, 4), 0.3, random.uniform(1.5, 3)))
        finish("Wall_Patch_%d" % i, bm, [MAT["paving"]], C_TOWN,
               loc=(random.uniform(-100, -20) if i % 2 else random.uniform(20, 100), -Y - 1.6,
                    TOWN_Z + random.uniform(2, 7)), rz=0)


def build_ground():
    bm = bmesh.new()
    add_cube(bm, (0, 0, TOWN_Z - 0.2), (TOWN_HALF_X * 2, TOWN_HALF_Y * 2, 0.5))
    finish("Town_Ground", bm, [MAT["paving"]], C_TOWN)
    bm = bmesh.new()
    add_cube(bm, (0, -45, TOWN_Z + 0.08), (12, 90, 0.12))                    # jalan utama U-S (selatan)
    add_cube(bm, (0, 57, TOWN_Z + 0.08), (12, 66, 0.12))                     # U-S (utara)
    add_cube(bm, (-71, 0, TOWN_Z + 0.08), (98, 10, 0.12))                    # T-B (barat)
    add_cube(bm, (71, 0, TOWN_Z + 0.08), (98, 10, 0.12))                     # T-B (timur)
    add_cyl(bm, (0, 0, TOWN_Z + 0.08), 24.0, 24.0, 0.12, segs=64)            # plaza
    finish("Town_MainRoads", bm, [MAT["stone"]], C_TOWN)


def build_crystal_tower():
    z = TOWN_Z
    bm = bmesh.new()
    add_cyl(bm, (0, 0, z + 0.45), 13.0, 13.0, 0.9, segs=48)                  # bibir kolam
    add_cyl(bm, (0, 0, z + 1.5), 9.0, 8.4, 3.0, segs=8)                      # alas oktagon
    add_cyl(bm, (0, 0, z + 3.6), 7.2, 6.6, 1.2, segs=8)
    add_cyl(bm, (0, 0, z + 15.5), 5.0, 3.0, 22.6, segs=8)                    # batang
    add_cyl(bm, (0, 0, z + 27.2), 4.2, 4.6, 0.8, segs=8)                     # mahkota
    for i in range(8):
        a = i * math.pi / 4
        add_cube(bm, (math.cos(a) * 4.0, math.sin(a) * 4.0, z + 28.3), (0.6, 0.6, 2.2), rot=(0, 0, a))
    finish("CrystalTower_Base", bm, [MAT["marble"]], C_TOWN, smooth=False)
    bm = bmesh.new()
    add_cyl(bm, (0, 0, z + 0.62), 12.4, 12.4, 0.2, segs=48)
    finish("CrystalTower_Pool", bm, [MAT["water"]], C_TOWN)
    bm = bmesh.new()
    add_bipyramid(bm, (0, 0, z + 33.0), 3.4, 9.0, 4.2, segs=6)
    for i in range(6):
        a = i * math.pi / 3 + 0.3
        add_bipyramid(bm, (math.cos(a) * 7.5, math.sin(a) * 7.5, z + 31.0 + math.sin(i * 1.7) * 1.5),
                      0.7, 2.0, 1.2, segs=5, rot=(0.25 * math.sin(a), 0.25 * math.cos(a), a))
    finish("CrystalTower_Crystal", bm, [MAT["crystal"]], C_TOWN)
    point_light("Light_Crystal", (0, 0, z + 34.0), 6000.0 + TOD["lamp"] * 6000, (0.5, 0.9, 1.0), 3.0)
    # gerbang teleport (cincin) & papan quest
    bm = bmesh.new()
    add_torus(bm, (-15, -10, z + 3.4), 2.8, 0.35, rot=(math.pi / 2, 0, 0.5), mi=0)
    add_cyl(bm, (-15, -10, z + 0.3), 3.2, 3.2, 0.6, segs=24, mi=1)
    finish("TeleportGate", bm, [MAT["crystal"], MAT["marble"]], C_TOWN)
    bm = bmesh.new()
    add_cube(bm, (0, 0, z + 1.4), (0.25, 0.25, 2.8), mi=0)
    add_cube(bm, (3.0, 0, z + 1.4), (0.25, 0.25, 2.8), mi=0)
    add_cube(bm, (1.5, 0, z + 2.2), (3.4, 0.15, 1.6), mi=0)
    add_gable(bm, (1.5, 0, z + 3.0), 0.6, 3.4, 0.6, rz=math.pi / 2, over=0.2, mi=1)
    for i in range(5):
        add_cube(bm, (0.3 + i * 0.6, -0.1, z + 2.2 + (i % 2) * 0.3), (0.45, 0.02, 0.55), mi=2)
    finish("QuestBoard", bm, [MAT["wood"], MAT["roof_red"], MAT["cloth_white"]], C_PROPS,
           loc=(12, -14, 0), rz=-0.3)


# =====================================================================
# RUMAH & DISTRIK
# =====================================================================
def house(name, x, y, w, d, h, rz, roof_mat):
    bm = bmesh.new()
    add_cube(bm, (0, 0, TOWN_Z + h / 2), (w, d, h), mi=0)                     # dinding plester
    add_cube(bm, (0, 0, TOWN_Z + 0.4), (w + 0.3, d + 0.3, 0.8), mi=1)         # kaki batu
    for sx in (-1, 1):                                                        # tiang kayu sudut
        for sy in (-1, 1):
            add_cube(bm, (sx * w / 2, sy * d / 2, TOWN_Z + h / 2), (0.35, 0.35, h), mi=2)
    add_cube(bm, (0, 0, TOWN_Z + h * 0.52), (w + 0.1, d + 0.1, 0.25), mi=2)   # balok lantai 2
    add_cube(bm, (0, -d / 2 - 0.05, TOWN_Z + 1.1), (1.2, 0.15, 2.2), mi=2)    # pintu
    for sx in (-0.28, 0.28):
        add_cube(bm, (sx * w, -d / 2 - 0.03, TOWN_Z + h * 0.72), (0.9, 0.1, 1.1), mi=3)
    add_cube(bm, (w * 0.3, -d / 2 - 0.03, TOWN_Z + 1.4), (0.9, 0.1, 1.0), mi=3)
    rise = min(w, d) * random.uniform(0.45, 0.65)
    if w > d:
        add_gable(bm, (0, 0, TOWN_Z + h), d, w, rise, rz=math.pi / 2, mi=4)   # bubungan sepanjang X
    else:
        add_gable(bm, (0, 0, TOWN_Z + h), w, d, rise, rz=0.0, mi=4)
    if chance(0.4):                                                           # cerobong
        add_cube(bm, (w * 0.25, d * 0.2, TOWN_Z + h + rise * 0.7), (0.8, 0.8, rise * 1.2), mi=1)
    return finish(name, bm, [MAT["plaster"], MAT["stone"], MAT["wood"], MAT["glass_warm"], roof_mat],
                  C_TOWN, loc=(x, y, 0), rz=rz)


def blocked(x, y):
    if math.hypot(x, y) < 30:                                  return True   # plaza
    if abs(x) < 11 or abs(y) < 9:                              return True   # jalan utama
    if 25 < x < 100 and -20 < y < 36:                          return True   # pasar
    if -42 < x < 42 and 44 < y < 86:                           return True   # katedral
    if -118 < x < -82 and 8 < y < 42:                          return True   # istal
    if 80 < x < 116 and 52 < y < 88:                           return True   # colosseum
    if CITY == "DAWNHOLD" and x < -8 and abs(y + 40) < 8:      return True   # kanal
    if abs(x) > TOWN_HALF_X - 9 or abs(y) > TOWN_HALF_Y - 9:  return True   # dekat tembok
    if CITY == "MARISA" and x > 66 and y < 2:                 return True   # pelabuhan
    if CITY == "IRONCREST" and math.hypot(x + 80, y + 60) < 24: return True # sarang naga
    if CITY == "SYLVARIA" and chance(0.45):                   return True   # lebih banyak hutan
    return False


def build_houses():
    k = 0
    y = -80.0
    while y <= 80.0:
        x = -108.0
        while x <= 108.0:
            jx, jy = x + random.uniform(-1.5, 1.5), y + random.uniform(-1.5, 1.5)
            if not blocked(jx, jy) and not chance(0.12):
                w, d = random.uniform(7, 10), random.uniform(6, 9)
                h = random.uniform(5, 8)
                facing = 0.0 if abs(jy) < abs(jx) * 0.6 else (math.pi if jy > 0 else 0.0)
                if abs(jx) < 30:
                    facing = math.pi / 2 if jx > 0 else -math.pi / 2
                roof = MAT["roof_red"] if chance(0.7) else MAT["roof_blue"]
                house("House_%03d" % k, jx, jy, w, d, h, facing + random.uniform(-0.05, 0.05), roof)
                k += 1
            x += 13.0
        y += 13.0
    print("houses:", k)


def build_canal():
    bm = bmesh.new()
    add_cube(bm, (-62, -36.6, TOWN_Z + 0.3), (100, 0.8, 0.6))
    add_cube(bm, (-62, -43.4, TOWN_Z + 0.3), (100, 0.8, 0.6))
    finish("Canal_Curbs", bm, [MAT["stone"]], C_TOWN)
    bm = bmesh.new()
    add_cube(bm, (-62, -40, TOWN_Z + 0.2), (100, 6.0, 0.1))
    finish("Canal_Water", bm, [MAT["water"]], C_TOWN)
    for i, bx in enumerate((-95, -62, -30)):
        bm = bmesh.new()
        for k in range(7):                                                   # dek melengkung
            t = (k - 3) / 3.0
            add_cube(bm, (0, t * 4.2, TOWN_Z + 0.9 + (1 - t * t) * 1.0), (4.6, 1.5, 0.45))
        for sx in (-1, 1):
            for k in range(7):
                t = (k - 3) / 3.0
                add_cube(bm, (sx * 2.2, t * 4.2, TOWN_Z + 1.7 + (1 - t * t) * 1.0), (0.3, 1.5, 0.9))
        finish("Bridge_%d" % i, bm, [MAT["stone"]], C_TOWN, loc=(bx, -40, 0))


def build_cathedral():
    z = TOWN_Z
    bm = bmesh.new()
    add_cube(bm, (0, 67, z + 8.0), (24, 30, 16), mi=0)                       # nave
    add_gable(bm, (0, 67, z + 16.0), 24, 30, 9.0, rz=0.0, over=0.8, mi=1)
    for sx in (-1, 1):
        add_cube(bm, (sx * 14, 54, z + 13.0), (8, 8, 26), mi=0)              # menara kembar
        add_cyl(bm, (sx * 14, 54, z + 30.5), 6.0, 0.0, 9.0, segs=4, rot=(0, 0, math.pi / 4), mi=1)
        for k in range(4):                                                    # jendela tinggi
            add_cube(bm, (sx * 12.05, 60 + k * 6, z + 9.0), (0.1, 1.6, 5.0), mi=2)
    add_cyl(bm, (0, 51.9, z + 11.0), 3.6, 3.6, 0.2, segs=32, rot=(math.pi / 2, 0, 0), mi=2)  # rose window
    add_cube(bm, (0, 51.8, z + 2.6), (4.0, 0.3, 5.2), mi=3)                  # pintu utama
    finish("Cathedral", bm, [MAT["stone"], MAT["roof_blue"], MAT["stained"], MAT["wood"]], C_TOWN)
    # Monumen Kehidupan
    bm = bmesh.new()
    add_cube(bm, (0, 0, z + 0.3), (14, 3.0, 0.6), mi=0)
    add_cube(bm, (0, 0, z + 2.4), (12, 1.2, 3.6), mi=1)
    for r in range(6):
        for col in range(10):
            if chance(0.35):
                add_cube(bm, (-5.2 + col * 1.15, -0.62, z + 1.2 + r * 0.5), (0.9, 0.02, 0.06), mi=2)
    finish("Monument_of_Life", bm, [MAT["marble"], MAT["darkstone"], MAT["names_red"]], C_TOWN, loc=(0, 44, 0))
    # taman
    for sx in (-1, 1):
        for k in range(3):
            tree_at(sx * random.uniform(24, 36), random.uniform(50, 80), 0.8, z_override=TOWN_Z)


def build_market():
    z = TOWN_Z
    k = 0
    for ix in range(4):
        for iy in range(3):
            x, y = 36 + ix * 15, -10 + iy * 15
            bm = bmesh.new()
            for sx in (-1, 1):
                for sy in (-1, 1):
                    add_cube(bm, (sx * 2.2, sy * 1.6, z + 1.4 + (0.4 if sy > 0 else 0)),
                             (0.18, 0.18, 2.8 + (0.8 if sy > 0 else 0)), mi=0)
            add_cube(bm, (0, -0.2, z + 0.9), (4.4, 2.2, 0.15), mi=0)          # meja
            add_cube(bm, (0, 0, z + 3.2), (5.2, 3.8, 0.06), rot=(0.18, 0, 0), mi=1)  # atap kain
            for c in range(3):
                add_cube(bm, (-1.4 + c * 1.4, -0.4, z + 1.25), (0.8, 0.8, 0.6), mi=0)  # peti
            finish("MarketStall_%02d" % k, bm, [MAT["wood"], random.choice(CLOTHS)], C_PROPS,
                   loc=(x, y, 0), rz=random.choice((0, math.pi)) + random.uniform(-0.1, 0.1))
            k += 1
    # bengkel smith dengan tungku
    house("Blacksmith", 90, 28, 10, 8, 6, math.pi, MAT["roof_blue"])
    bm = bmesh.new()
    add_cube(bm, (0, 0, z + 0.7), (2.4, 2.4, 1.4), mi=0)
    add_cube(bm, (0, 0, z + 1.5), (1.8, 1.8, 0.2), mi=1)
    add_cube(bm, (2.5, 0, z + 0.5), (1.6, 0.6, 1.0), mi=2)                   # landasan
    finish("Forge", bm, [MAT["stone"], MAT["fire"], MAT["iron"]], C_PROPS, loc=(90, 20, 0))
    point_light("Light_Forge", (90, 20, z + 2.2), 600.0, (1.0, 0.45, 0.15), 0.8)
    for i, (x, y) in enumerate(((30, -16), (30, 32), (96, -16), (60, 8))):
        bm = bmesh.new()
        add_cyl(bm, (0, 0, z + 0.6), 0.35, 0.2, 1.2, segs=8, mi=0)
        add_cyl(bm, (0, 0, z + 1.35), 0.6, 0.7, 0.3, segs=8, mi=0)
        add_ico(bm, (0, 0, z + 1.6), 0.45, 1, scale=(1, 1, 1.4), mi=1)
        finish("Brazier_%d" % i, bm, [MAT["iron"], MAT["fire"]], C_PROPS, loc=(x, y, 0))
        point_light("Light_Brazier_%d" % i, (x, y, z + 2.2), 250.0 + 250 * TOD["lamp"], (1.0, 0.5, 0.2), 0.4)


def build_stable():
    z = TOWN_Z
    house("Stable", -100, 26, 26, 10, 5.0, 0.0, MAT["roof_red"])
    bm = bmesh.new()
    for i in range(14):
        add_cube(bm, (-112 + i * 2.0, 12, z + 0.6), (0.2, 0.2, 1.2))
    add_cube(bm, (-99, 12, z + 1.0), (28, 0.12, 0.15))
    add_cube(bm, (-99, 12, z + 0.5), (28, 0.12, 0.15))
    finish("Stable_Fence", bm, [MAT["wood"]], C_PROPS)
    for i in range(4):
        bm = bmesh.new()
        add_cyl(bm, (0, 0, z + 0.6), 0.6, 0.6, 1.2, segs=12, rot=(math.pi / 2, 0, 0))
        finish("HayBale_%d" % i, bm, [MAT["hay"]], C_PROPS,
               loc=(-110 + i * 2.2, 16 + (i % 2) * 1.5, 0), rz=random.uniform(0, 3))


def build_colosseum_gate():
    z = TOWN_Z
    bm = bmesh.new()
    for sx in (-1, 1):
        add_cube(bm, (sx * 6.0, 0, z + 5.0), (2.2, 2.2, 10.0), mi=0)
    add_cube(bm, (0, 0, z + 10.6), (15.0, 2.6, 1.4), mi=0)
    add_cube(bm, (0, -1.4, z + 8.4), (8.0, 0.1, 2.0), mi=1)
    finish("Colosseum_Arch", bm, [MAT["marble"], MAT["cloth_red"]], C_TOWN, loc=(98, 70, 0))
    bm = bmesh.new()
    add_cube(bm, (0, 0, z + 1.5), (4.0, 0.3, 2.4), mi=0)
    add_cube(bm, (-1.6, 0, z + 0.6), (0.2, 0.2, 1.2), mi=0)
    add_cube(bm, (1.6, 0, z + 0.6), (0.2, 0.2, 1.2), mi=0)
    finish("Ranking_Board", bm, [MAT["wood"]], C_PROPS, loc=(88, 62, 0), rz=0.4)


# =====================================================================
# LENTERA
# =====================================================================
def lantern_mesh():
    bm = bmesh.new()
    add_cyl(bm, (0, 0, 0.15), 0.3, 0.25, 0.3, segs=8, mi=0)
    add_cyl(bm, (0, 0, 1.7), 0.1, 0.08, 3.1, segs=8, mi=0)
    add_cube(bm, (0.45, 0, 3.15), (0.9, 0.08, 0.08), mi=0)
    add_cube(bm, (0.85, 0, 2.8), (0.32, 0.32, 0.45), mi=1)
    add_cyl(bm, (0.85, 0, 3.12), 0.3, 0.0, 0.25, segs=4, rot=(0, 0, math.pi / 4), mi=0)
    me = bpy.data.meshes.new("Lantern")
    bm.to_mesh(me)
    bm.free()
    me.materials.append(MAT["iron"])
    me.materials.append(MAT["lamp"])
    return me


def build_lanterns():
    me = lantern_mesh()
    spots = []
    for y in range(-84, 50, 12):
        for sx in (-1, 1):
            spots.append((sx * 7.2, float(y), 0.0 if sx < 0 else math.pi))
    for x in range(-114, 116, 12):
        for sy in (-1, 1):
            spots.append((float(x), sy * 6.2, math.pi / 2 if sy < 0 else -math.pi / 2))
    # jejak lentera keluar gerbang selatan
    for k in range(6):
        y = -100 - k * 10
        spots.append((-6.0 if k % 2 else 6.0, float(y), 0.0 if k % 2 else math.pi))
    n = 0
    for (x, y, rz) in spots:
        if math.hypot(x, y) < 27:
            continue
        z = TOWN_Z if town_dist(x, y) < 1 else height(x, y)
        instance("Lantern", me, C_PROPS, (x, y, z), (0, 0, rz))
        lx = x + math.cos(rz) * 0.85
        ly = y + math.sin(rz) * 0.85
        point_light("Light_Lantern", (lx, ly, z + 2.75), 40.0 + 60.0 * TOD["lamp"], (1.0, 0.72, 0.42), 0.15)
        n += 1
    print("lanterns:", n)


# =====================================================================
# ALAM: pohon, pohon kristal, semak, bunga, danau
# =====================================================================
def tree_mesh(name, seed, leaf):
    rnd = random.Random(seed)
    bm = bmesh.new()
    h = rnd.uniform(5.0, 7.5)
    add_cyl(bm, (0, 0, h / 2), 0.55, 0.28, h, segs=8, mi=0)
    for k in range(3):                                                       # akar
        a = k * 2.1 + rnd.uniform(0, 0.5)
        add_cyl(bm, (math.cos(a) * 0.5, math.sin(a) * 0.5, 0.3), 0.35, 0.1, 1.2, segs=6,
                rot=(math.sin(a) * 0.9, -math.cos(a) * 0.9, 0), mi=0)
    blobs = []
    for k in range(rnd.randint(4, 6)):
        r = rnd.uniform(1.8, 2.8)
        p = (rnd.uniform(-1.6, 1.6), rnd.uniform(-1.6, 1.6), h + rnd.uniform(-0.8, 2.0))
        blobs.extend(add_ico(bm, p, r, 2, scale=(1, 1, 0.85), mi=1))
    off = Vector((seed * 3.0, 0, 0))
    for v in blobs:
        v.co += (v.co - Vector((0, 0, h))).normalized() * noise.noise(v.co * 0.9 + off) * 0.45
    me = bpy.data.meshes.new(name)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces[:])
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    me.materials.append(MAT["bark"])
    me.materials.append(leaf)
    return me


TREES = [tree_mesh("Tree_%d" % i, SEED * 10 + i, MAT["leaf"] if i % 2 == 0 else MAT["leaf_dark"]) for i in range(5)]


def tree_at(x, y, s=1.0, z_override=None):
    z = z_override if z_override is not None else height(x, y) - 0.2
    return instance("Tree", random.choice(TREES), C_NATURE, (x, y, z),
                    (random.uniform(-0.04, 0.04), random.uniform(-0.04, 0.04), random.uniform(0, 6.28)),
                    s * random.uniform(0.8, 1.25))


def crystal_tree(name, x, y, s=1.0):
    bm = bmesh.new()
    for k in range(4):                                                       # batang terpilin
        add_cyl(bm, (math.sin(k * 1.3) * 0.4, math.cos(k * 1.3) * 0.4, 1.0 + k * 2.0), 0.7 - k * 0.12,
                0.6 - k * 0.12, 2.2, segs=8, rot=(math.sin(k) * 0.15, math.cos(k) * 0.15, k * 0.4), mi=0)
    for k in range(7):
        a = k * 0.9
        add_ico(bm, (math.cos(a) * 2.2, math.sin(a) * 2.2, 8.5 + math.sin(k * 2.0) * 1.2),
                random.uniform(1.6, 2.4), 2, scale=(1, 1, 0.7), mi=1)
    for k in range(9):
        a = k * 0.7
        add_bipyramid(bm, (math.cos(a) * 3.2, math.sin(a) * 3.2, 7.0 + (k % 3)), 0.25, 1.3, 0.5,
                      segs=5, rot=(0.4 * math.cos(a), 0.4 * math.sin(a), a), mi=2)
    for k in range(5):                                                       # kristal di akar
        a = k * 1.25
        add_bipyramid(bm, (math.cos(a) * 1.6, math.sin(a) * 1.6, 0.2), 0.35, 1.4, 0.4, segs=5,
                      rot=(0.5 * math.cos(a), 0.5 * math.sin(a), a), mi=2)
    z = height(x, y) - 0.2
    ob = finish(name, bm, [MAT["bark"], MAT["leaf_crystal"], MAT["crystal"]], C_NATURE, loc=(x, y, z), smooth=True)
    ob.scale = (s, s, s)
    point_light(name + "_Glow", (x, y, z + 8.0 * s), 400.0 + 600 * TOD["lamp"], (0.4, 0.95, 0.9), 2.0)
    return ob


def small_mesh(name, kind, mat):
    bm = bmesh.new()
    if kind == "bush":
        add_ico(bm, (0, 0, 0.45), 0.9, 2, scale=(1.2, 1.0, 0.7))
        add_ico(bm, (0.6, 0.3, 0.35), 0.6, 2, scale=(1, 1, 0.7))
    else:                                                                    # gerombol bunga
        for k in range(7):
            a = k * 0.9
            add_cyl(bm, (math.cos(a) * 0.35, math.sin(a) * 0.35, 0.22), 0.02, 0.02, 0.44, segs=4, mi=1)
            add_ico(bm, (math.cos(a) * 0.35, math.sin(a) * 0.35, 0.46), 0.09, 1, scale=(1, 1, 0.6), mi=0)
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    me.materials.append(mat)
    me.materials.append(MAT["leaf_dark"])
    return me


def free_spot(x, y, margin=4.0):
    if math.hypot(x, y) > ISLAND_R - 12:            return False
    if town_dist(x, y) < margin + 4:                return False
    if road_dist(x, y) < margin:                    return False
    if lake_dist(x, y) < 1.15:                      return False
    if (Vector((x, y, 0)) - RUINS_C).length < 26:   return False
    return True


def rand_spot(rmin, rmax, margin=4.0, tries=40, center=(0.0, 0.0)):
    for _ in range(tries):
        a = random.uniform(0, 2 * math.pi)
        r = math.sqrt(random.uniform(rmin * rmin, rmax * rmax))
        x, y = center[0] + math.cos(a) * r, center[1] + math.sin(a) * r
        if free_spot(x, y, margin):
            return x, y
    return None


def build_nature():
    for _ in range(count(190)):                                              # hutan tepi
        p = rand_spot(235, 288, 5)
        if p:
            tree_at(p[0], p[1], random.uniform(1.0, 1.5))
    for center, n in (((-120, -160), 30), ((235, -120), 22), ((-230, -120), 22), ((60, -250), 16)):
        for _ in range(count(n)):
            p = rand_spot(0, 32, 4, center=center)
            if p:
                tree_at(p[0], p[1], random.uniform(0.9, 1.3))
    crystal_tree("CrystalTree_Ruins", -160, -262, 1.2)
    crystal_tree("CrystalTree_Lake", 222, -232, 1.0)
    bush = small_mesh("Bush", "bush", MAT["leaf"])
    flowers = [small_mesh("Flowers_P", "flower", MAT["flower_pink"]),
               small_mesh("Flowers_Y", "flower", MAT["flower_yellow"]),
               small_mesh("Flowers_W", "flower", MAT["flower_white"])]
    for _ in range(count(260)):
        p = rand_spot(100, 285, 3)
        if p:
            instance("Bush", bush, C_NATURE, (p[0], p[1], height(*p) - 0.15), (0, 0, random.uniform(0, 6.28)),
                     random.uniform(0.7, 1.6))
    for _ in range(count(520)):
        p = rand_spot(95, 240, 2.5)
        if p:
            instance("Flowers", random.choice(flowers), C_NATURE, (p[0], p[1], height(*p) - 0.05),
                     (0, 0, random.uniform(0, 6.28)), random.uniform(0.8, 1.6))
    for _ in range(count(150)):
        p = rand_spot(95, 290, 3)
        if p:
            scatter_rock(p[0], p[1], random.uniform(0.5, 2.2))
    for _ in range(count(12)):                                               # boulder besar
        p = rand_spot(170, 280, 8)
        if p:
            scatter_rock(p[0], p[1], random.uniform(3.5, 6.0), sink=0.35)
    # Danau Cermin
    bm = bmesh.new()
    vs = add_cyl(bm, (0, 0, 0), 1.0, 1.0, 0.05, segs=64)
    bmesh.ops.scale(bm, vec=Vector((LAKE_R[0] * 1.25, LAKE_R[1] * 1.25, 1.0)), verts=vs)
    finish("Lake_Water", bm, [MAT["water"]], C_NATURE, loc=(LAKE_C.x, LAKE_C.y, LAKE_Z))
    # dermaga
    bm = bmesh.new()
    for k in range(12):
        add_cube(bm, (0, -k * 1.3, 0.25), (3.0, 1.15, 0.18))
    for k in range(0, 12, 3):
        for sx in (-1, 1):
            add_cyl(bm, (sx * 1.4, -k * 1.3, -1.0), 0.15, 0.15, 3.0, segs=6)
    dock_y = LAKE_C.y + LAKE_R[1] * 1.05
    finish("Lake_Dock", bm, [MAT["wood"]], C_PROPS, loc=(LAKE_C.x - 10, dock_y + 6, LAKE_Z + 0.3))


# =====================================================================
# REREUNTUHAN KUNO + AKUADUK + PATUNG PATAH
# =====================================================================
def build_ruins():
    cx, cy, z = RUINS_C.x, RUINS_C.y, RUINS_Z
    # lantai batu pecah
    bm = bmesh.new()
    for _ in range(140):
        a = random.uniform(0, 2 * math.pi)
        r = math.sqrt(random.uniform(0, 22 * 22))
        if chance(0.25):
            continue
        add_cube(bm, (math.cos(a) * r, math.sin(a) * r, random.uniform(-0.08, 0.05)),
                 (random.uniform(1.4, 2.2), random.uniform(1.4, 2.2), 0.3),
                 rot=(random.uniform(-0.05, 0.05), random.uniform(-0.05, 0.05), random.uniform(0, 3)))
    finish("Ruins_Floor", bm, [MAT["ruin"]], C_RUINS, loc=(cx, cy, z))
    meshes = {
        "intact": pillar_mesh("Pillar_Intact", 9.0),
        "b1": pillar_mesh("Pillar_Broken_A", 9.0, broken=0.35, seed=1),
        "b2": pillar_mesh("Pillar_Broken_B", 9.0, broken=0.6, seed=2),
        "b3": pillar_mesh("Pillar_Broken_C", 9.0, broken=0.8, seed=3),
    }
    pattern = ["intact", "intact", "b3", "b1", "intact", "b2", "fallen", "intact", "b1", "b2", "fallen", "b3"]
    pos = []
    for i, kind in enumerate(pattern):
        a = i * 2 * math.pi / len(pattern)
        x, y = cx + math.cos(a) * 16.0, cy + math.sin(a) * 16.0
        if kind == "fallen":
            ob = instance("Pillar_Fallen", meshes["b3"], C_RUINS, (x, y, z + 1.0),
                          (math.pi / 2, random.uniform(-0.2, 0.2), a + math.pi / 2), 1.0)
            scatter_rock(x + 3, y + 2, 1.0, C_RUINS)
        else:
            instance("Pillar_" + kind, meshes[kind], C_RUINS, (x, y, z - 0.1),
                     (random.uniform(-0.03, 0.03), random.uniform(-0.03, 0.03), a), 1.0)
        pos.append((x, y, kind))
    # lintel di atas pasangan pilar utuh
    for i in range(len(pos)):
        a, b = pos[i], pos[(i + 1) % len(pos)]
        if a[2] == "intact" and b[2] == "intact":
            mx, my = (a[0] + b[0]) / 2, (a[1] + b[1]) / 2
            L = math.hypot(b[0] - a[0], b[1] - a[1]) + 2.6
            bm = bmesh.new()
            add_cube(bm, (0, 0, 0), (L, 2.2, 1.3))
            finish("Ruins_Lintel", bm, [MAT["ruin"]], C_RUINS, loc=(mx, my, z + 9.6),
                   rz=math.atan2(b[1] - a[1], b[0] - a[0]))
    # altar + kristal liar
    bm = bmesh.new()
    add_cube(bm, (0, 0, 0.6), (5.0, 3.0, 1.2), mi=0)
    add_cube(bm, (0, 0, 1.35), (5.6, 3.6, 0.3), mi=0)
    for k in range(9):
        a = k * 0.7
        add_bipyramid(bm, (math.cos(a) * random.uniform(0.3, 1.6), math.sin(a) * random.uniform(0.2, 1.0), 1.5),
                      random.uniform(0.25, 0.55), random.uniform(1.2, 3.2), 0.4, segs=6,
                      rot=(random.uniform(-0.5, 0.5), random.uniform(-0.5, 0.5), a), mi=1)
    finish("Ruins_Altar", bm, [MAT["ruin"], MAT["crystal_wild"]], C_RUINS, loc=(cx, cy, z))
    point_light("Light_WildCrystal", (cx, cy, z + 3.5), 900.0 + 900 * TOD["lamp"], (0.65, 0.45, 1.0), 1.5)
    for k in range(6):                                                       # kristal liar tersebar
        a = random.uniform(0, 6.28)
        r = random.uniform(8, 24)
        bm = bmesh.new()
        for j in range(random.randint(3, 6)):
            add_bipyramid(bm, (random.uniform(-0.8, 0.8), random.uniform(-0.8, 0.8), 0.0),
                          random.uniform(0.2, 0.45), random.uniform(0.8, 2.2), 0.3, segs=5,
                          rot=(random.uniform(-0.6, 0.6), random.uniform(-0.6, 0.6), random.uniform(0, 3)))
        x, y = cx + math.cos(a) * r, cy + math.sin(a) * r
        finish("WildCrystal_%d" % k, bm, [MAT["crystal_wild"]], C_RUINS, loc=(x, y, height(x, y)))
    # patung pahlawan tanpa kepala (storytelling)
    bm = bmesh.new()
    add_cube(bm, (0, 0, 1.0), (3.0, 3.0, 2.0), mi=0)
    add_cyl(bm, (-0.45, 0, 3.0), 0.35, 0.3, 2.0, segs=10, mi=1)
    add_cyl(bm, (0.45, 0, 3.0), 0.35, 0.3, 2.0, segs=10, mi=1)
    add_cube(bm, (0, 0, 5.0), (1.8, 1.0, 2.2), mi=1)
    add_cube(bm, (1.3, 0, 5.2), (0.45, 0.45, 1.8), rot=(0, 0.4, 0), mi=1)
    add_cube(bm, (-1.7, 0.2, 4.3), (0.18, 0.08, 3.2), rot=(0, -0.2, 0), mi=1)   # sisa pedang
    finish("Statue_Headless", bm, [MAT["ruin"], MAT["marble"]], C_RUINS, loc=(cx + 26, cy + 8, height(cx + 26, cy + 8)),
           rz=2.4)
    bm = bmesh.new()
    add_ico(bm, (0, 0, 0.5), 0.6, 2, mi=0)
    finish("Statue_Head_Fallen", bm, [MAT["marble"]], C_RUINS,
           loc=(cx + 28.5, cy + 5, height(cx + 28.5, cy + 5)), smooth=True)
    for _ in range(25):
        a = random.uniform(0, 6.28)
        r = random.uniform(10, 30)
        scatter_rock(cx + math.cos(a) * r, cy + math.sin(a) * r, random.uniform(0.4, 1.4), C_RUINS)
    # Akuaduk dari reruntuhan ke tembok kota
    p0, p1 = Vector((-172.0, -205.0, 0)), Vector((-124.0, -82.0, 0))
    n = 14
    top = 13.0
    broken_list = [(4 <= i <= 6) or chance(0.12) for i in range(n + 1)]
    for i in range(n + 1):
        p = p0.lerp(p1, i / n)
        g = height(p.x, p.y)
        broken = broken_list[i]
        dirv = (p1 - p0).normalized()
        rz = math.atan2(dirv.y, dirv.x)
        bm = bmesh.new()
        hh = (top - g) * (0.45 if broken else 1.0)
        add_cube(bm, (0, 0, hh / 2 - 0.5), (2.2, 2.6, hh + 1.0))
        finish("Aqueduct_Pier_%02d" % i, bm, [MAT["ruin"]], C_RUINS, loc=(p.x, p.y, g), rz=rz)
        if broken:
            for _ in range(3):
                scatter_rock(p.x + random.uniform(-4, 4), p.y + random.uniform(-4, 4), random.uniform(0.6, 1.3), C_RUINS)
        elif i < n:
            q = p0.lerp(p1, (i + 1) / n)
            if not broken_list[i + 1]:
                mid = (p + q) / 2
                L = (q - p).length
                bm = bmesh.new()
                add_cube(bm, (0, 0, 0.0), (L + 2.2, 2.8, 1.4))
                add_cube(bm, (0, 0.95, 0.95), (L + 2.2, 0.4, 0.5))
                add_cube(bm, (0, -0.95, 0.95), (L + 2.2, 0.4, 0.5))
                finish("Aqueduct_Span_%02d" % i, bm, [MAT["ruin"]], C_RUINS, loc=(mid.x, mid.y, top), rz=rz)


# =====================================================================
# PROPS LUAR KOTA: kemah ditinggal, gerobak
# =====================================================================
def build_props():
    cx, cy = 60.0, -138.0
    z = height(cx, cy)
    bm = bmesh.new()
    for k in range(9):
        a = k * 2 * math.pi / 9
        add_ico(bm, (math.cos(a) * 1.0, math.sin(a) * 1.0, 0.1), 0.25, 1, scale=(1, 1, 0.6), mi=0)
    add_cyl(bm, (0, 0, 0.03), 0.8, 0.8, 0.06, segs=16, mi=1)
    for k in range(3):
        add_cyl(bm, (0, 0, 0.25), 0.07, 0.07, 1.4, segs=6, rot=(1.3, 0, k * 2.1), mi=2)
    finish("Camp_Fire_Out", bm, [MAT["ruin"], MAT["ash"], MAT["wood"]], C_PROPS, loc=(cx, cy, z))
    bm = bmesh.new()
    add_cyl(bm, (0, 0, 1.25), 2.2, 0.05, 2.5, segs=4, mi=0)
    add_cube(bm, (2.6, 0.8, 0.2), (0.9, 0.6, 0.5), rot=(0, 0, 0.6), mi=1)
    add_cube(bm, (-2.4, -1.0, 0.25), (0.12, 0.05, 1.0), rot=(1.2, 0.3, 0), mi=2)  # pedang patah
    finish("Camp_Tent", bm, [MAT["cloth_white"], MAT["cloth_green"], MAT["iron"]], C_PROPS,
           loc=(cx + 3.5, cy + 2.5, height(cx + 3.5, cy + 2.5)), rz=0.4)
    # gerobak
    x, y = 6.0, -122.0
    bm = bmesh.new()
    add_cube(bm, (0, 0, 1.1), (2.0, 3.6, 0.2), mi=0)
    add_cube(bm, (0.95, 0, 1.45), (0.1, 3.6, 0.6), mi=0)
    add_cube(bm, (-0.95, 0, 1.45), (0.1, 3.6, 0.6), mi=0)
    add_cube(bm, (0, 2.8, 1.0), (0.12, 2.4, 0.12), mi=0)
    for sx in (-1, 1):
        add_cyl(bm, (sx * 1.1, -0.6, 0.65), 0.65, 0.65, 0.15, segs=16, rot=(0, math.pi / 2, 0), mi=1)
    for k in range(3):
        add_cube(bm, (-0.4 + (k % 2) * 0.8, -1.0 + k * 0.9, 1.6), (0.7, 0.7, 0.7), mi=0)
    finish("Merchant_Cart", bm, [MAT["wood"], MAT["iron"]], C_PROPS, loc=(x, y, height(x, y)), rz=0.15)


# =====================================================================
# LIGHTING, WORLD, FOG, KAMERA, RENDER
# =====================================================================
def build_lighting():
    elev, azim = math.radians(TOD["elev"]), math.radians(TOD["azim"])
    sun = bpy.data.lights.new("Sun", 'SUN')
    sun.energy = TOD["sun"]
    sun.color = kelvin(TOD["kelvin"])
    safe_set(sun, "angle", math.radians(0.8))
    so = bpy.data.objects.new("Sun", sun)
    so.rotation_euler = (math.pi / 2 - elev, 0.0, azim)
    C_LIGHT.objects.link(so)
    fill = bpy.data.lights.new("Fill_Sky", 'SUN')
    fill.energy = TOD["fill"]
    fill.color = (0.62, 0.76, 1.0)
    safe_set(fill, "use_shadow", False)
    fo = bpy.data.objects.new("Fill_Sky", fill)
    fo.rotation_euler = (math.pi / 2 - math.radians(45), 0.0, azim + math.pi)
    C_LIGHT.objects.link(fo)

    world = bpy.data.worlds.new("SAO_Sky")
    scene.world = world
    world.use_nodes = True
    nt = world.node_tree
    bg = nt.nodes.get("Background")
    sky = nt.nodes.new("ShaderNodeTexSky")
    ok = False
    for t in ("NISHITA", "MULTIPLE_SCATTERING", "SINGLE_SCATTERING"):
        if safe_set(sky, "sky_type", t):
            ok = True
            break
    if ok:
        safe_set(sky, "sun_elevation", max(elev, math.radians(2)) if TIME_OF_DAY != "night" else math.radians(-8))
        safe_set(sky, "sun_rotation", azim)
        safe_set(sky, "sun_disc", False)
        safe_set(sky, "air_density", 1.0)
        safe_set(sky, "dust_density", 1.5)
        safe_set(sky, "ozone_density", 1.0)
        safe_set(sky, "altitude", 300.0)
        nt.links.new(sky.outputs[0], bg.inputs["Color"])
    else:
        bg.inputs["Color"].default_value = srgb("#9EC9F0")
    bg.inputs["Strength"].default_value = TOD["sky"]

    if USE_FOG:
        bm = bmesh.new()
        add_cube(bm, (0, 0, 55.0), (680.0, 680.0, 130.0))
        fog = finish("Fog_Volume", bm, [fog_material(TOD["fog"])], C_LIGHT)
        fog.display_type = 'BOUNDS'
        safe_set(fog, "hide_select", True)

    # Kamera hero: dari padang, menatap Menara Kristal lewat Gerbang Selatan
    target = bpy.data.objects.new("CAM_Target", None)
    target.location = (0, 0, 22.0)
    C_LIGHT.objects.link(target)
    cam_d = bpy.data.cameras.new("CAM_Hero")
    cam_d.lens = 30
    cam_d.clip_end = 3000
    try:
        cam_d.dof.use_dof = True
        cam_d.dof.focus_object = target
        cam_d.dof.aperture_fstop = 4.0
    except Exception:
        pass
    cam = bpy.data.objects.new("CAM_Hero", cam_d)
    cam.location = (26.0, -215.0, 22.0)
    tc = cam.constraints.new('TRACK_TO')
    tc.target = target
    tc.track_axis = 'TRACK_NEGATIVE_Z'
    tc.up_axis = 'UP_Y'
    C_LIGHT.objects.link(cam)
    scene.camera = cam
    # Kamera peta: top-down ortografis (render untuk minimap/world map di SAO Launcher)
    md = bpy.data.cameras.new("CAM_Map_TopDown")
    md.type = 'ORTHO'
    md.ortho_scale = 620.0
    md.clip_end = 2000
    mc = bpy.data.objects.new("CAM_Map_TopDown", md)
    mc.location = (0, 0, 400.0)
    C_LIGHT.objects.link(mc)
    # Kamera close-up plaza (setinggi mata karakter)
    pd = bpy.data.cameras.new("CAM_Plaza")
    pd.lens = 24
    pc = bpy.data.objects.new("CAM_Plaza", pd)
    pc.location = (0.0, -38.0, TOWN_Z + 1.7)
    t2 = pc.constraints.new('TRACK_TO')
    t2.target = target
    t2.track_axis = 'TRACK_NEGATIVE_Z'
    t2.up_axis = 'UP_Y'
    C_LIGHT.objects.link(pc)


def setup_render():
    r = scene.render
    r.resolution_x, r.resolution_y = RESOLUTION
    r.resolution_percentage = 100
    if RENDER_ENGINE == "CYCLES":
        r.engine = 'CYCLES'
        safe_set(scene.cycles, "samples", CYCLES_SAMPLES)
        safe_set(scene.cycles, "use_denoising", True)
        safe_set(scene.cycles, "max_bounces", 8)
        safe_set(scene.cycles, "volume_step_rate", 4.0)
    else:
        for eng in ("BLENDER_EEVEE_NEXT", "BLENDER_EEVEE"):
            if safe_set(r, "engine", eng):
                break
        e = scene.eevee
        for attr, val in (("taa_render_samples", EEVEE_SAMPLES), ("use_gtao", True), ("gtao_distance", 1.2),
                          ("use_bloom", True), ("bloom_threshold", 0.9), ("bloom_radius", 6.5),
                          ("bloom_intensity", 0.08), ("use_ssr", True), ("use_ssr_refraction", True),
                          ("use_soft_shadows", True), ("use_raytracing", True), ("use_shadows", True),
                          ("volumetric_start", 5.0), ("volumetric_end", 700.0), ("volumetric_tile_size", '8'),
                          ("use_volumetric_shadows", True), ("shadow_cascade_size", '4096'),
                          ("fast_gi_distance", 8.0)):
            safe_set(e, attr, val)
    vs = scene.view_settings
    if not safe_set(vs, "view_transform", "AgX"):
        safe_set(vs, "view_transform", "Filmic")
    for look in ("AgX - Medium High Contrast", "Medium High Contrast", "Filmic - Medium High Contrast"):
        if safe_set(vs, "look", look):
            break
    vs.exposure = 0.0
    setup_compositor()


def setup_compositor():
    """Bloom lewat Glare node (Eevee Next / Cycles tidak punya bloom bawaan)."""
    try:
        scene.use_nodes = True
        tree = scene.node_tree
        if tree is None:
            raise RuntimeError("compositor node_tree tidak tersedia (Blender 5.x: atur manual)")
        rl = tree.nodes.get("Render Layers") or tree.nodes.new("CompositorNodeRLayers")
        comp = tree.nodes.get("Composite") or tree.nodes.new("CompositorNodeComposite")
        glare = tree.nodes.new("CompositorNodeGlare")
        if not safe_set(glare, "glare_type", "BLOOM"):
            safe_set(glare, "glare_type", "FOG_GLOW")
        safe_set(glare, "threshold", 1.0)
        safe_set(glare, "size", 7)
        safe_set(glare, "mix", -0.6)
        for name, val in (("Threshold", 1.0), ("Strength", 0.35), ("Size", 0.6)):
            s = glare.inputs.get(name)
            if s is not None:
                try:
                    s.default_value = val
                except Exception:
                    pass
        img_in = glare.inputs.get("Image") or glare.inputs[0]
        tree.links.new(rl.outputs["Image"], img_in)
        tree.links.new(glare.outputs[0], comp.inputs["Image"])
    except Exception as ex:
        print("compositor skipped:", ex)


# =====================================================================
# LANDMARK KOTA LAIN
# =====================================================================
def build_lighthouse_harbor():
    """Marisa: laut mengisi sisi timur kota, dua dermaga, mercusuar."""
    z = TOWN_Z
    bm = bmesh.new()
    add_cube(bm, (95, -45, z + 0.12), (50, 90, 0.1))
    finish("Harbor_Sea", bm, [MAT["water"]], C_TOWN)
    for i, y in enumerate((-20, -60)):
        bm = bmesh.new()
        for k in range(14):
            add_cube(bm, (72 + k * 2.4, y, z + 0.6), (2.2, 4.0, 0.25))
            if k % 3 == 0:
                for sy in (-1, 1):
                    add_cyl(bm, (72 + k * 2.4, y + sy * 1.8, z - 1.2), 0.2, 0.2, 3.0, segs=6)
        finish("Pier_%d" % i, bm, [MAT["wood"]], C_PROPS)
    bm = bmesh.new()
    add_ico(bm, (0, 0, z - 0.5), 6.0, 2, scale=(1, 1, 0.4), mi=0)
    add_cyl(bm, (0, 0, z + 9.0), 3.0, 2.0, 18.0, segs=16, mi=1)
    for k in range(3):
        add_cyl(bm, (0, 0, z + 2.5 + k * 6.0), 3.05 - k * 0.33, 2.9 - k * 0.33, 1.6, segs=16, mi=2)
    add_cyl(bm, (0, 0, z + 19.5), 1.9, 1.9, 3.0, segs=12, mi=3)
    add_cyl(bm, (0, 0, z + 22.0), 2.4, 0.0, 2.2, segs=12, mi=2)
    finish("Lighthouse", bm, [MAT["ruin"], MAT["plaster"], MAT["roof_blue"], MAT["lamp"]], C_TOWN, loc=(108, -78, 0))
    point_light("Light_Lighthouse", (108, -78, z + 19.5), 3000.0 + TOD["lamp"] * 4000, (1.0, 0.92, 0.6), 1.0)


def build_world_tree():
    """Sylvaria: Pohon Dunia di alun-alun + hutan di dalam kota."""
    z = TOWN_Z
    bm = bmesh.new()
    for k in range(6):
        add_cyl(bm, (math.sin(k) * 0.8, math.cos(k) * 0.8, z + 3.0 + k * 5.0), 6.0 - k * 0.6, 5.4 - k * 0.6, 5.4, segs=12,
                rot=(math.sin(k) * 0.06, math.cos(k) * 0.06, k * 0.5), mi=0)
    for k in range(8):
        a = k * math.pi / 4
        add_cyl(bm, (math.cos(a) * 6.5, math.sin(a) * 6.5, z + 0.8), 2.0, 0.6, 5.0, segs=8,
                rot=(math.sin(a) * 1.1, -math.cos(a) * 1.1, 0), mi=0)
    for k in range(16):
        a = k * 0.8
        r = 6 + (k % 4) * 4
        add_ico(bm, (math.cos(a) * r, math.sin(a) * r, z + 30 + (k % 5) * 3.5), random.uniform(6, 9), 2, scale=(1, 1, 0.7), mi=1)
    finish("World_Tree", bm, [MAT["bark"], MAT["leaf_crystal"]], C_TOWN, smooth=True)
    point_light("Light_WorldTree", (0, 0, z + 28), 4000.0 + TOD["lamp"] * 4000, (0.5, 1.0, 0.8), 6.0)
    for _ in range(count(70)):
        x, y = random.uniform(-110, 110), random.uniform(-80, 80)
        if math.hypot(x, y) > 30 and abs(x) > 8 and abs(y) > 7:
            tree_at(x, y, random.uniform(0.9, 1.3), z_override=TOWN_Z)


def build_eternal_flame():
    """Ironcrest: obelisk besi dengan Api Abadi + Sarang Naga."""
    z = TOWN_Z
    bm = bmesh.new()
    add_cube(bm, (0, 0, z + 1.0), (14, 14, 2.0), mi=0)
    add_cyl(bm, (0, 0, z + 12.0), 3.2, 1.6, 20.0, segs=4, rot=(0, 0, math.pi / 4), mi=1)
    add_cyl(bm, (0, 0, z + 22.6), 3.0, 3.6, 1.2, segs=12, mi=1)
    for k in range(7):
        a = k * 0.9
        add_cyl(bm, (math.cos(a) * 0.9, math.sin(a) * 0.9, z + 25.0), 1.4, 0.0, random.uniform(3, 6), segs=6, mi=2)
    finish("Eternal_Flame", bm, [MAT["stone"], MAT["iron"], MAT["fire"]], C_TOWN)
    point_light("Light_EternalFlame", (0, 0, z + 26), 5000.0 + TOD["lamp"] * 5000, (1.0, 0.45, 0.15), 2.0)
    bm = bmesh.new()
    add_cyl(bm, (0, 0, z + 6.0), 18.0, 16.0, 12.0, segs=24, mi=0)
    add_cyl(bm, (0, 0, z + 14.5), 19.0, 0.0, 9.0, segs=24, mi=1)
    finish("Dragon_Roost", bm, [MAT["stone"], MAT["roof_blue"]], C_TOWN, loc=(-80, -60, 0))


# =====================================================================
# BUILD
# =====================================================================
def main():
    print("== SAO Kota Awal: terrain")
    build_terrain()
    print("== town")
    build_ground()
    build_walls()
    if CITY == "DAWNHOLD":
        build_crystal_tower()
    elif CITY == "MARISA":
        build_lighthouse_harbor()
    elif CITY == "SYLVARIA":
        build_world_tree()
    elif CITY == "IRONCREST":
        build_eternal_flame()
    build_houses()
    if CITY == "DAWNHOLD":
        build_canal()
    build_cathedral()
    build_market()
    build_stable()
    build_colosseum_gate()
    build_lanterns()
    print("== nature")
    build_nature()
    print("== ruins")
    build_ruins()
    build_props()
    print("== lighting & render")
    build_lighting()
    setup_render()
    if EXPORT_GLB:
        fog = bpy.data.objects.get("Fog_Volume")
        if fog:
            fog.hide_render = True
            fog.hide_viewport = True
        bpy.ops.export_scene.gltf(filepath=bpy.path.abspath(EXPORT_PATH), export_format='GLB',
                                  use_visible=True, export_apply=True, export_lights=False)
        print("exported:", EXPORT_PATH)
    print("== selesai. objek:", len(bpy.data.objects), "| tekan F12 untuk render")


main()
