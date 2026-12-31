extends RefCounted
## Bioma Floor 2-6: warna langit & tanah, bentuk tebing, pohon, dan bangunan khas tiap area.
## Dipakai world.gd; semua fungsi menerima dunia (w) yang sedang dibangun.

const TownScript = preload("res://scripts/town.gd")
const Trees = preload("res://scripts/trees.gd")
const Surf = preload("res://scripts/surf.gd")
const Nusa = preload("res://scripts/nusa.gd")
const MobRig = preload("res://scripts/mob_rig.gd")

const B := "res://assets/props/buildings/"
const PR := "res://assets/props/props/"
const KS := 7.5

## top/hor = langit, sune = kuat matahari, exp = eksposur, amb = cahaya sekitar, ground = tekstur tanah
static func palette(b: String) -> Dictionary:
	match b:
		"steppe":
			return {"top": Color(0.30, 0.52, 0.86), "hor": Color(0.96, 0.86, 0.66), "sun": Color(1.0, 0.90, 0.70), "fog": Color(0.92, 0.84, 0.66), "fogd": 0.0035,
				"ga": Color(0.62, 0.52, 0.18), "gb": Color(0.86, 0.72, 0.30), "dirt": Color(0.62, 0.46, 0.30), "rock": Color(0.62, 0.52, 0.42), "sand": Color(0.82, 0.70, 0.46), "gh": 1.35}
		"mesa":
			return {"top": Color(0.28, 0.50, 0.86), "hor": Color(1.0, 0.82, 0.62), "sun": Color(1.0, 0.86, 0.68), "fog": Color(0.95, 0.76, 0.58), "fogd": 0.004,
				"ga": Color(0.80, 0.46, 0.27), "gb": Color(0.92, 0.60, 0.36), "dirt": Color(0.78, 0.50, 0.32), "rock": Color(0.80, 0.40, 0.24), "sand": Color(0.90, 0.68, 0.44), "ground": "sand",
				"ta": Color(0.50, 0.50, 0.20), "tb": Color(0.72, 0.62, 0.28)}
		"marsh":
			return {"top": Color(0.26, 0.36, 0.38), "hor": Color(0.52, 0.62, 0.54), "sun": Color(0.86, 0.92, 0.76), "fog": Color(0.44, 0.54, 0.46), "fogd": 0.017, "sat": 0.75,
				"ga": Color(0.24, 0.34, 0.16), "gb": Color(0.36, 0.42, 0.18), "dirt": Color(0.30, 0.25, 0.18), "rock": Color(0.36, 0.38, 0.32), "sand": Color(0.34, 0.30, 0.20), "ground": "forest", "sune": 0.9,
				"deep": Color(0.05, 0.10, 0.06), "shallow": Color(0.16, 0.24, 0.12)}
		"crystal":
			return {"top": Color(0.24, 0.24, 0.56), "hor": Color(0.74, 0.62, 0.86), "sun": Color(0.96, 0.86, 1.0), "fog": Color(0.58, 0.50, 0.74), "fogd": 0.007, "sat": 0.72,
				"ga": Color(0.32, 0.38, 0.32), "gb": Color(0.46, 0.44, 0.50), "dirt": Color(0.46, 0.38, 0.46), "rock": Color(0.46, 0.40, 0.56), "sand": Color(0.60, 0.54, 0.64), "ground": "forest", "sune": 1.2}
		"giantwood":
			return {"top": Color(0.32, 0.56, 0.66), "hor": Color(0.70, 0.84, 0.62), "sun": Color(1.0, 0.96, 0.74), "fog": Color(0.56, 0.72, 0.50), "fogd": 0.009,
				"ga": Color(0.20, 0.44, 0.16), "gb": Color(0.34, 0.56, 0.20), "dirt": Color(0.42, 0.32, 0.20), "rock": Color(0.44, 0.46, 0.40), "sand": Color(0.62, 0.56, 0.40), "ground": "forest"}
		"falls":
			return {"top": Color(0.22, 0.52, 0.86), "hor": Color(0.72, 0.88, 0.96), "sun": Color(1.0, 0.97, 0.88), "fog": Color(0.70, 0.85, 0.92), "fogd": 0.006,
				"ga": Color(0.24, 0.50, 0.22), "gb": Color(0.40, 0.62, 0.28), "dirt": Color(0.48, 0.40, 0.32), "rock": Color(0.50, 0.52, 0.54), "sand": Color(0.72, 0.68, 0.56)}
		"moon":
			return {"top": Color(0.05, 0.07, 0.20), "hor": Color(0.24, 0.30, 0.52), "sun": Color(0.62, 0.74, 1.0), "fog": Color(0.20, 0.26, 0.44), "fogd": 0.008, "sat": 0.78,
				"ga": Color(0.34, 0.44, 0.50), "gb": Color(0.52, 0.62, 0.70), "dirt": Color(0.42, 0.42, 0.50), "rock": Color(0.46, 0.48, 0.58), "sand": Color(0.6, 0.6, 0.66), "sune": 1.1, "exp": 0.95, "amb": 1.5, "night": true,
				"petals": [Color(0.7, 0.85, 1.6), Color(1.3, 1.3, 1.8), Color(0.9, 0.7, 1.7), Color(0.6, 1.3, 1.6)]}
		"snow":
			return {"top": Color(0.40, 0.58, 0.82), "hor": Color(0.88, 0.93, 0.98), "sun": Color(1.0, 0.95, 0.90), "fog": Color(0.86, 0.91, 0.97), "fogd": 0.008,
				"ga": Color(0.62, 0.68, 0.70), "gb": Color(0.78, 0.84, 0.88), "dirt": Color(0.56, 0.56, 0.60), "rock": Color(0.52, 0.57, 0.66), "sand": Color(0.78, 0.84, 0.90), "snow": true, "sune": 1.3}
		"web":
			return {"top": Color(0.12, 0.18, 0.20), "hor": Color(0.30, 0.42, 0.40), "sun": Color(0.66, 0.84, 0.80), "fog": Color(0.20, 0.30, 0.29), "fogd": 0.014, "sat": 0.80,
				"ga": Color(0.18, 0.28, 0.20), "gb": Color(0.28, 0.36, 0.26), "dirt": Color(0.28, 0.26, 0.24), "rock": Color(0.32, 0.35, 0.36), "sand": Color(0.40, 0.38, 0.34), "ground": "forest", "sune": 0.85, "exp": 0.85, "amb": 1.3, "night": true}
		"elfwood":
			return {"top": Color(0.16, 0.10, 0.30), "hor": Color(0.52, 0.34, 0.60), "sun": Color(0.90, 0.76, 1.0), "fog": Color(0.36, 0.24, 0.46), "fogd": 0.011, "sat": 0.75,
				"ga": Color(0.16, 0.30, 0.32), "gb": Color(0.30, 0.42, 0.46), "dirt": Color(0.36, 0.28, 0.38), "rock": Color(0.36, 0.32, 0.44), "sand": Color(0.5, 0.42, 0.52), "ground": "forest", "sune": 1.0, "exp": 0.85, "amb": 1.35, "night": true,
				"petals": [Color(1.2, 0.5, 1.6), Color(0.7, 0.5, 1.6), Color(1.5, 0.8, 1.5), Color(0.5, 1.0, 1.5)]}
		"reef":
			return {"top": Color(0.16, 0.50, 0.92), "hor": Color(0.74, 0.94, 0.96), "sun": Color(1.0, 0.95, 0.82), "fog": Color(0.74, 0.92, 0.94), "fogd": 0.0035,
				"ga": Color(0.88, 0.78, 0.56), "gb": Color(0.96, 0.88, 0.68), "dirt": Color(0.84, 0.70, 0.50), "rock": Color(0.66, 0.60, 0.54), "sand": Color(0.98, 0.90, 0.72), "ground": "sand",
				"ta": Color(0.30, 0.54, 0.22), "tb": Color(0.58, 0.74, 0.34), "deep": Color(0.02, 0.36, 0.52), "shallow": Color(0.22, 0.82, 0.80)}
		"lagoon":
			return {"top": Color(0.24, 0.56, 0.82), "hor": Color(0.88, 0.90, 0.84), "sun": Color(1.0, 0.92, 0.76), "fog": Color(0.76, 0.86, 0.80), "fogd": 0.006,
				"ga": Color(0.22, 0.48, 0.24), "gb": Color(0.40, 0.64, 0.32), "dirt": Color(0.56, 0.48, 0.36), "rock": Color(0.48, 0.50, 0.46), "sand": Color(0.74, 0.70, 0.54),
				"deep": Color(0.03, 0.24, 0.26), "shallow": Color(0.18, 0.56, 0.50), "petals": [Color(1.0, 0.62, 0.78), Color(1.0, 0.92, 0.96), Color(0.85, 0.65, 1.0), Color(1.0, 0.86, 0.5)]}
		"mangrove":
			return {"top": Color(0.24, 0.40, 0.42), "hor": Color(0.62, 0.70, 0.56), "sun": Color(0.95, 0.94, 0.74), "fog": Color(0.42, 0.54, 0.46), "fogd": 0.014, "sat": 0.85,
				"ga": Color(0.24, 0.32, 0.18), "gb": Color(0.36, 0.44, 0.22), "dirt": Color(0.34, 0.27, 0.20), "rock": Color(0.36, 0.36, 0.32), "sand": Color(0.44, 0.38, 0.28), "ground": "forest", "sune": 1.0,
				"deep": Color(0.06, 0.12, 0.08), "shallow": Color(0.22, 0.32, 0.20)}
		"wreck":
			return {"top": Color(0.34, 0.46, 0.56), "hor": Color(0.78, 0.82, 0.80), "sun": Color(1.0, 0.90, 0.74), "fog": Color(0.66, 0.73, 0.74), "fogd": 0.010, "sat": 0.88,
				"ga": Color(0.66, 0.60, 0.48), "gb": Color(0.76, 0.70, 0.56), "dirt": Color(0.54, 0.46, 0.36), "rock": Color(0.42, 0.44, 0.46), "sand": Color(0.78, 0.72, 0.58), "ground": "sand", "sune": 1.2,
				"ta": Color(0.42, 0.46, 0.28), "tb": Color(0.62, 0.62, 0.40), "deep": Color(0.05, 0.18, 0.24), "shallow": Color(0.24, 0.48, 0.50)}
		"pearl":
			return {"top": Color(0.40, 0.46, 0.80), "hor": Color(0.98, 0.82, 0.86), "sun": Color(1.0, 0.92, 0.88), "fog": Color(0.88, 0.80, 0.90), "fogd": 0.006,
				"ga": Color(0.86, 0.78, 0.76), "gb": Color(0.95, 0.88, 0.86), "dirt": Color(0.76, 0.66, 0.66), "rock": Color(0.66, 0.54, 0.62), "sand": Color(0.96, 0.90, 0.88), "ground": "sand",
				"ta": Color(0.20, 0.50, 0.46), "tb": Color(0.44, 0.74, 0.62), "petals": [Color(1.0, 0.6, 0.7), Color(0.7, 0.8, 1.0), Color(1.0, 0.95, 0.9), Color(0.9, 0.6, 1.0)]}
		"storm":
			return {"top": Color(0.10, 0.13, 0.20), "hor": Color(0.32, 0.38, 0.46), "sun": Color(0.72, 0.82, 1.0), "fog": Color(0.26, 0.32, 0.40), "fogd": 0.012, "sat": 0.82,
				"ga": Color(0.22, 0.28, 0.26), "gb": Color(0.32, 0.38, 0.34), "dirt": Color(0.30, 0.28, 0.30), "rock": Color(0.26, 0.28, 0.34), "sand": Color(0.40, 0.40, 0.42), "ground": "forest", "sune": 0.8, "exp": 0.85, "amb": 1.4, "night": true}
		"ash":
			return {"top": Color(0.42, 0.46, 0.54), "hor": Color(0.86, 0.72, 0.60), "sun": Color(1.0, 0.82, 0.62), "fog": Color(0.68, 0.61, 0.56), "fogd": 0.006, "sat": 0.86,
				"ga": Color(0.42, 0.40, 0.39), "gb": Color(0.55, 0.52, 0.50), "dirt": Color(0.36, 0.32, 0.30), "rock": Color(0.34, 0.31, 0.31), "sand": Color(0.62, 0.58, 0.55), "ground": "sand", "sune": 1.15,
				"ta": Color(0.36, 0.33, 0.24), "tb": Color(0.52, 0.47, 0.34)}
		"sulfur":
			return {"top": Color(0.46, 0.56, 0.68), "hor": Color(0.96, 0.88, 0.72), "sun": Color(1.0, 0.94, 0.72), "fog": Color(0.82, 0.82, 0.62), "fogd": 0.008,
				"ga": Color(0.66, 0.58, 0.44), "gb": Color(0.82, 0.72, 0.48), "dirt": Color(0.56, 0.48, 0.32), "rock": Color(0.58, 0.52, 0.42), "sand": Color(0.90, 0.84, 0.44), "ground": "sand",
				"ta": Color(0.44, 0.46, 0.20), "tb": Color(0.62, 0.62, 0.28), "deep": Color(0.08, 0.56, 0.58), "shallow": Color(0.55, 0.95, 0.86)}
		"buried":
			return {"top": Color(0.36, 0.40, 0.50), "hor": Color(0.82, 0.68, 0.58), "sun": Color(1.0, 0.80, 0.58), "fog": Color(0.58, 0.52, 0.50), "fogd": 0.010, "sat": 0.86,
				"ga": Color(0.46, 0.42, 0.38), "gb": Color(0.58, 0.52, 0.46), "dirt": Color(0.42, 0.34, 0.27), "rock": Color(0.38, 0.35, 0.33), "sand": Color(0.60, 0.54, 0.48), "ground": "sand", "sune": 1.05,
				"ta": Color(0.34, 0.33, 0.22), "tb": Color(0.50, 0.46, 0.30)}
		"lava":
			return {"top": Color(0.30, 0.27, 0.33), "hor": Color(0.90, 0.56, 0.38), "sun": Color(1.0, 0.84, 0.68), "fog": Color(0.52, 0.36, 0.30), "fogd": 0.006,
				"ga": Color(0.33, 0.31, 0.32), "gb": Color(0.44, 0.41, 0.41), "dirt": Color(0.42, 0.33, 0.29), "rock": Color(0.32, 0.29, 0.31), "sand": Color(0.52, 0.44, 0.40), "ground": "sand", "sune": 1.7, "amb": 1.6}
		"temples":
			return {"top": Color(0.34, 0.42, 0.62), "hor": Color(1.0, 0.76, 0.54), "sun": Color(1.0, 0.80, 0.54), "fog": Color(0.80, 0.66, 0.56), "fogd": 0.006,
				"ga": Color(0.40, 0.40, 0.30), "gb": Color(0.54, 0.52, 0.38), "dirt": Color(0.50, 0.44, 0.38), "rock": Color(0.42, 0.40, 0.40), "sand": Color(0.64, 0.58, 0.50), "ground": "sand",
				"ta": Color(0.34, 0.38, 0.18), "tb": Color(0.54, 0.54, 0.26)}
		"caldera":
			return {"top": Color(0.22, 0.18, 0.24), "hor": Color(0.80, 0.40, 0.26), "sun": Color(1.0, 0.76, 0.58), "fog": Color(0.42, 0.25, 0.22), "fogd": 0.007,
				"ga": Color(0.31, 0.28, 0.30), "gb": Color(0.42, 0.37, 0.37), "dirt": Color(0.40, 0.31, 0.28), "rock": Color(0.29, 0.26, 0.28), "sand": Color(0.48, 0.40, 0.37), "ground": "sand", "sune": 1.6, "amb": 1.7}
		"sundial":
			return {"top": Color(0.26, 0.46, 0.88), "hor": Color(1.0, 0.86, 0.66), "sun": Color(1.0, 0.90, 0.68), "fog": Color(0.92, 0.84, 0.72), "fogd": 0.0035,
				"ga": Color(0.40, 0.56, 0.20), "gb": Color(0.62, 0.68, 0.28), "dirt": Color(0.64, 0.50, 0.34), "rock": Color(0.60, 0.55, 0.48), "sand": Color(0.82, 0.72, 0.52), "gh": 1.15}
		"gearwood":
			return {"top": Color(0.24, 0.42, 0.56), "hor": Color(0.84, 0.80, 0.60), "sun": Color(1.0, 0.88, 0.62), "fog": Color(0.60, 0.64, 0.48), "fogd": 0.009,
				"ga": Color(0.24, 0.40, 0.16), "gb": Color(0.40, 0.50, 0.20), "dirt": Color(0.44, 0.31, 0.20), "rock": Color(0.44, 0.38, 0.32), "sand": Color(0.56, 0.44, 0.30), "ground": "forest", "sune": 1.1}
		"kamandanu":
			return {"top": Color(0.34, 0.44, 0.78), "hor": Color(1.0, 0.78, 0.80), "sun": Color(1.0, 0.86, 0.80), "fog": Color(0.80, 0.78, 0.90), "fogd": 0.007,
				"ga": Color(0.28, 0.52, 0.30), "gb": Color(0.46, 0.66, 0.40), "dirt": Color(0.56, 0.48, 0.42), "rock": Color(0.56, 0.56, 0.60), "sand": Color(0.80, 0.76, 0.72),
				"deep": Color(0.05, 0.20, 0.44), "shallow": Color(0.36, 0.78, 0.88)}
		"sands":
			return {"top": Color(0.30, 0.54, 0.88), "hor": Color(1.0, 0.86, 0.60), "sun": Color(1.0, 0.92, 0.70), "fog": Color(0.98, 0.84, 0.58), "fogd": 0.0050,
				"ga": Color(0.88, 0.68, 0.38), "gb": Color(0.98, 0.82, 0.52), "dirt": Color(0.76, 0.56, 0.34), "rock": Color(0.76, 0.56, 0.38), "sand": Color(0.98, 0.84, 0.54), "ground": "sand",
				"ta": Color(0.48, 0.52, 0.22), "tb": Color(0.70, 0.66, 0.32)}
		"library":
			return {"top": Color(0.26, 0.24, 0.50), "hor": Color(1.0, 0.66, 0.48), "sun": Color(1.0, 0.78, 0.56), "fog": Color(0.66, 0.52, 0.58), "fogd": 0.007,
				"ga": Color(0.34, 0.38, 0.24), "gb": Color(0.52, 0.48, 0.30), "dirt": Color(0.52, 0.42, 0.34), "rock": Color(0.50, 0.46, 0.48), "sand": Color(0.74, 0.64, 0.52), "sune": 1.1, "amb": 1.15,
				"ta": Color(0.50, 0.30, 0.14), "tb": Color(0.76, 0.50, 0.20)}
		"clocks":
			return {"top": Color(0.10, 0.18, 0.38), "hor": Color(0.70, 0.52, 0.60), "sun": Color(1.0, 0.90, 0.84), "fog": Color(0.38, 0.37, 0.48), "fogd": 0.005, "sat": 0.78,
				"ga": Color(0.28, 0.36, 0.28), "gb": Color(0.42, 0.48, 0.36), "dirt": Color(0.44, 0.37, 0.32), "rock": Color(0.46, 0.43, 0.42), "sand": Color(0.56, 0.52, 0.48), "sune": 1.1, "amb": 1.4, "night": true,
				"ta": Color(0.16, 0.30, 0.34), "tb": Color(0.28, 0.44, 0.50)}
	return {}

## Tebing: [tinggi teras 1, tinggi teras 2, frekuensi, ambang 1, ambang 2]
const RELIEF := {
	"mesa": [15.0, 11.0, 1.15, 0.56, 0.68], "crystal": [11.0, 12.0, 1.5, 0.57, 0.68], "falls": [12.0, 12.0, 1.2, 0.55, 0.67],
	"snow": [7.0, 9.0, 1.1, 0.60, 0.70], "web": [8.0, 6.0, 1.4, 0.60, 0.70], "pearl": [9.0, 8.0, 1.3, 0.60, 0.70], "storm": [16.0, 13.0, 1.2, 0.56, 0.68],
	"lava": [8.0, 9.0, 1.3, 0.58, 0.69], "caldera": [15.0, 14.0, 1.2, 0.56, 0.67], "sulfur": [9.0, 9.0, 1.2, 0.60, 0.70],
	"clocks": [13.0, 12.0, 1.2, 0.57, 0.68], "sundial": [6.0, 6.0, 1.1, 0.62, 0.72], "library": [6.0, 6.0, 1.2, 0.62, 0.72],
}

static func relief(b: String, noise: FastNoiseLite, x: float, z: float) -> float:
	if not RELIEF.has(b):
		return 0.0
	var r: Array = RELIEF[b]
	var n := noise.get_noise_2d(x * float(r[2]) + 511.0, z * float(r[2]) - 233.0) * 0.9 + 0.5
	return smoothstep(float(r[3]), float(r[3]) + 0.045, n) * float(r[0]) + smoothstep(float(r[4]), float(r[4]) + 0.045, n) * float(r[1])

static func tree_kind(b: String, r: float) -> String:
	match b:
		"steppe": return "acacia" if r < 0.6 else "autumn"
		"mesa": return "acacia" if r < 0.55 else "dead"
		"marsh": return "dead" if r < 0.45 else ("dark" if r < 0.85 else "willow")
		"crystal": return "pine" if r < 0.5 else "dead"
		"giantwood": return "dark" if r < 0.4 else ("oak" if r < 0.8 else "birch")
		"falls": return "pine" if r < 0.6 else "oak"
		"moon": return "silver" if r < 0.8 else "dead"
		"snow": return "snowpine"
		"web": return "dead" if r < 0.5 else "dark"
		"elfwood": return "violet" if r < 0.8 else "dead"
		"reef": return "palm"
		"lagoon": return "cherry" if r < 0.35 else ("willow" if r < 0.75 else "birch")
		"mangrove": return "willow" if r < 0.7 else "dark"
		"wreck": return "dead" if r < 0.6 else "palm"
		"storm": return "dead" if r < 0.7 else "pine"
		"ash", "lava", "caldera": return "dead"
		"sulfur": return "dead" if r < 0.7 else "acacia"
		"buried": return "dead" if r < 0.7 else "willow"
		"sundial": return "oak" if r < 0.45 else ("acacia" if r < 0.8 else "cherry")
		"gearwood": return "dark" if r < 0.35 else ("oak" if r < 0.75 else "autumn")
		"kamandanu": return "cherry" if r < 0.4 else ("willow" if r < 0.8 else "silver")
		"sands": return "palm" if r < 0.6 else "dead"
		"library": return "autumn" if r < 0.6 else ("cherry" if r < 0.75 else "willow")
		"clocks": return "silver" if r < 0.5 else "pine"
		"temples": return "acacia" if r < 0.5 else ("willow" if r < 0.75 else "dead")
	return "oak"

# ---------------------------------------------------------------------------
# Bantuan
# ---------------------------------------------------------------------------

static func _mat(c: Color, emit := 0.0, rough := 0.7) -> StandardMaterial3D:
	var m := StandardMaterial3D.new()
	m.albedo_color = c
	m.roughness = rough
	if c.a < 0.999:
		m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	if emit > 0.0:
		m.emission_enabled = true
		m.emission = Color(c.r, c.g, c.b)
		m.emission_energy_multiplier = emit
	return m

static func many(w: Node3D, mesh: Mesh, xfs: Array, shadows := true, far := 0.0) -> void:
	if xfs.is_empty():
		return
	var cells := {}
	for x in xfs:
		var o: Vector3 = (x as Transform3D).origin
		var key := Vector2i(int(floor(o.x / 64.0)), int(floor(o.z / 64.0)))
		if not cells.has(key):
			cells[key] = []
		cells[key].append(x)
	for key in cells:
		var l: Array = cells[key]
		var c := Vector3((key.x + 0.5) * 64.0, 0, (key.y + 0.5) * 64.0)
		var mm := MultiMesh.new()
		mm.transform_format = MultiMesh.TRANSFORM_3D
		mm.mesh = mesh
		mm.instance_count = l.size()
		for i in l.size():
			var t: Transform3D = l[i]
			t.origin -= c
			mm.set_instance_transform(i, t)
		var n := MultiMeshInstance3D.new()
		n.multimesh = mm
		n.position = c
		n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if shadows and int(w.get("quality")) >= 1 else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		if far > 0.0:
			n.visibility_range_end = far
		w.add_child(n)

static func gy(w: Node3D, x: float, z: float) -> float:
	return w.call("height_at", x, z)

static func _town(w: Node3D) -> RefCounted:
	var t: RefCounted = TownScript.new(w, "TOWN")
	t.call("_units")
	return t

## Selesai memakai pembantu kota: benda di tanah jadi rintangan, lalu digambar.
static func _done(w: Node3D, t: RefCounted) -> void:
	var bt: Dictionary = t.get("_batches")
	for k in bt:
		var bb: AABB = (bt[k]["mesh"] as Mesh).get_aabb()
		for xf in bt[k]["xf"]:
			w.call("auto_solid", bb, xf, str(k).begins_with("cyl"))
	t.call("_flush")

## Titik acak bebas di seluruh area.
static func spots(w: Node3D, n: int, clear: float, margin := 24.0) -> Array:
	var rng: RandomNumberGenerator = w.get("rng")
	var W: float = w.get("W")
	var H: float = w.get("H")
	var out := []
	for i in n * 6:
		if out.size() >= n:
			break
		var p := Vector2(rng.randf_range(-W * 0.5 + margin, W * 0.5 - margin), rng.randf_range(-H * 0.5 + margin, H * 0.5 - margin))
		if w.call("_free_spot", p.x, p.y, clear):
			out.append(p)
	return out

static func _light(w: Node3D, p: Vector3, c: Color, e: float, r: float) -> void:
	var l := OmniLight3D.new()
	l.light_color = c
	l.light_energy = e
	l.omni_range = r
	l.position = p
	w.add_child(l)

static func _join(parts: Array) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for p in parts:
		st.append_from(p[0], 0, p[1])
	return st.commit()

static func crystal_mesh(c: Color, emit: float) -> ArrayMesh:
	var a := CylinderMesh.new()
	a.top_radius = 0.30; a.bottom_radius = 0.36; a.height = 1.4; a.radial_segments = 6; a.rings = 1
	var b := CylinderMesh.new()
	b.top_radius = 0.0; b.bottom_radius = 0.30; b.height = 0.6; b.radial_segments = 6; b.rings = 1
	var m := _join([[a, Transform3D(Basis(), Vector3(0, 0.6, 0))], [b, Transform3D(Basis(), Vector3(0, 1.6, 0))]])
	var mt := _mat(c, emit, 0.12)
	mt.metallic_specular = 0.9
	mt.rim_enabled = true
	mt.rim = 0.8
	m.surface_set_material(0, mt)
	return m

## Gugus kristal di titik-titik tertentu.
static func crystals(w: Node3D, pts: Array, c: Color, emit: float, s0: float, s1: float, lights := 5) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var xfs := []
	var k := 0
	for p in pts:
		var s := rng.randf_range(s0, s1)
		for i in rng.randi_range(3, 6):
			var a := rng.randf() * TAU
			var d := 0.0 if i == 0 else s * rng.randf_range(0.35, 0.8)
			var q := Vector2(p.x + cos(a) * d, p.y + sin(a) * d)
			var sc := s * (1.0 if i == 0 else rng.randf_range(0.35, 0.7))
			var tilt := Basis(Vector3(sin(a), 0, -cos(a)).normalized(), -0.0 if i == 0 else rng.randf_range(0.15, 0.55))
			xfs.append(Transform3D(tilt * Basis(Vector3.UP, a) * Basis().scaled(Vector3(sc, sc * rng.randf_range(1.0, 1.5), sc)), Vector3(q.x, gy(w, q.x, q.y) - 0.15 * sc, q.y)))
		w.call("add_solid", [p, s * 0.6])
		if k < lights and int(w.get("quality")) >= 1 and emit > 0.0:
			_light(w, Vector3(p.x, gy(w, p.x, p.y) + s * 1.2, p.y), c, 1.8, 7.0 + s * 2.0)
			k += 1
	many(w, crystal_mesh(c, emit), xfs)

## Lengkung batu alam dari bongkahan besar.
static func arch(w: Node3D, x: float, z: float, rot: float, r: float, h: float, s := 3.4) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var n := 13
	var by := {"rock_a": [], "rock_b": [], "rock_c": []}
	for i in n:
		var a := PI * i / (n - 1)
		var off := Vector3(cos(a) * r, 0, 0).rotated(Vector3.UP, rot)
		var g := gy(w, x + off.x, z + off.z)
		var y := lerpf(g, gy(w, x, z), 0.5) + sin(a) * h - 0.6
		var sc := s * (1.25 if i in [0, 1, n - 2, n - 1] else rng.randf_range(0.8, 1.0))
		by[["rock_a", "rock_b", "rock_c"][i % 3]].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(sc, sc * 0.95, sc)), Vector3(x + off.x, y - sc * 0.4, z + off.z)))
		if i in [0, n - 1]:
			w.call("add_solid", [Vector2(x + off.x, z + off.z), sc * 1.05])
	w.call("_place_rocks", by)

## Pilar batu bertumpuk (hoodoo).
static func hoodoo(w: Node3D, x: float, z: float, s: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var by := {"rock_a": [], "rock_b": [], "rock_c": []}
	var y := gy(w, x, z) - 0.3 * s
	for i in 5:
		var sc: float = s * [1.0, 0.72, 0.56, 0.5, 0.86][i]
		by[["rock_a", "rock_b", "rock_c"][i % 3]].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(sc, sc * 0.9, sc)), Vector3(x + rng.randf_range(-0.12, 0.12) * s, y, z)))
		y += sc * 0.95
	w.call("add_solid", [Vector2(x, z), s * 0.95])
	w.call("_place_rocks", by)

static func _cactus() -> ArrayMesh:
	var trunk := CapsuleMesh.new()
	trunk.radius = 0.28; trunk.height = 3.0; trunk.radial_segments = 9; trunk.rings = 3
	var el := CapsuleMesh.new()
	el.radius = 0.17; el.height = 0.95; el.radial_segments = 7; el.rings = 2
	var up := CapsuleMesh.new()
	up.radius = 0.17; up.height = 1.3; up.radial_segments = 7; up.rings = 2
	var m := _join([[trunk, Transform3D(Basis(), Vector3(0, 1.4, 0))], [el, Transform3D(Basis(Vector3.FORWARD, PI * 0.5), Vector3(0.45, 1.3, 0))], [up, Transform3D(Basis(), Vector3(0.80, 1.8, 0))],
		[el, Transform3D(Basis(Vector3.FORWARD, PI * 0.5), Vector3(-0.42, 1.75, 0))], [up, Transform3D(Basis(), Vector3(-0.76, 2.2, 0))]])
	var mt := _mat(Color(0.22, 0.38, 0.17), 0.0, 0.85)
	mt.normal_enabled = Surf.detail
	mt.normal_texture = Surf.tex("bark_n")
	mt.uv1_scale = Vector3(3, 2, 1)
	m.surface_set_material(0, mt)
	return m

static func _shroom(cap: Color, emit: float) -> ArrayMesh:
	var st := CylinderMesh.new()
	st.top_radius = 0.10; st.bottom_radius = 0.16; st.height = 1.0; st.radial_segments = 8; st.rings = 1
	var c := SphereMesh.new()
	c.radius = 0.62; c.height = 0.55; c.is_hemisphere = true; c.radial_segments = 14; c.rings = 5
	var a := _join([[st, Transform3D(Basis(), Vector3(0, 0.45, 0))]])
	a.surface_set_material(0, _mat(Color(0.80, 0.84, 0.78), emit * 0.15))
	var b := _join([[c, Transform3D(Basis(), Vector3(0, 0.85, 0))]])
	var m := ArrayMesh.new()
	for q in [[a, a.surface_get_material(0)], [b, _mat(cap, emit, 0.35)]]:
		m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, (q[0] as ArrayMesh).surface_get_arrays(0))
		m.surface_set_material(m.get_surface_count() - 1, q[1])
	return m

static func shrooms(w: Node3D, n: int, cap: Color, emit: float, s0: float, s1: float, lights := 0) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var xfs := []
	var pts := spots(w, n, 0.6)
	for i in pts.size():
		var p: Vector2 = pts[i]
		var big := rng.randf_range(s0, s1)
		for k in rng.randi_range(1, 4):
			var s := big * (1.0 if k == 0 else rng.randf_range(0.3, 0.6))
			var a := rng.randf() * TAU
			var q := p + Vector2(cos(a), sin(a)) * (0.0 if k == 0 else big * 0.8)
			xfs.append(Transform3D(Basis(Vector3.UP, a) * Basis().scaled(Vector3.ONE * s), Vector3(q.x, gy(w, q.x, q.y) - 0.05, q.y)))
		if big > 1.6:
			w.call("add_solid", [p, big * 0.22])
		if i < lights and int(w.get("quality")) >= 1:
			_light(w, Vector3(p.x, gy(w, p.x, p.y) + big, p.y), cap, 1.4, 7.0)
	many(w, _shroom(cap, emit), xfs, true, 130.0)

const WEB_SHADER := """
shader_type spatial;
render_mode cull_disabled, unshaded, shadows_disabled, depth_draw_never;
void fragment() {
	vec2 p = UV * 2.0 - 1.0;
	float r = length(p);
	float a = atan(p.y, p.x);
	float seg = 6.2831 / 13.0;
	float f = abs(fract(a / seg) - 0.5) * 2.0;
	float spoke = smoothstep(1.0 - 0.05 / max(r, 0.05), 1.0, f);
	float sag = r + (1.0 - f) * -0.045 + 0.02 * sin(a * 5.0);
	float ring = smoothstep(0.86, 1.0, abs(fract(sag * 9.0) - 0.5) * 2.0);
	float k = max(spoke, ring * 0.8) * smoothstep(1.0, 0.86, r);
	ALBEDO = vec3(0.80, 0.86, 0.92);
	ALPHA = k * 0.55;
}
"""

static func webs(w: Node3D, pts: Array, s0: float, s1: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var q := QuadMesh.new()
	var sh := Shader.new()
	sh.code = WEB_SHADER
	var m := ShaderMaterial.new()
	m.shader = sh
	q.material = m
	var xfs := []
	for p in pts:
		var s := rng.randf_range(s0, s1)
		xfs.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis(Vector3.RIGHT, rng.randf_range(-0.5, 0.2)) * Basis().scaled(Vector3(s, s, 1)), Vector3(p.x, gy(w, p.x, p.y) + s * 0.42, p.y)))
	many(w, q, xfs, false, 110.0)

## Api roh / lentera ungu di atas tiang.
static func lanterns(w: Node3D, t: RefCounted, pts: Array, c: Color, wood: Color) -> void:
	var i := 0
	for p in pts:
		var y := gy(w, p.x, p.y)
		t.call("cyl", Vector3(p.x, y - 0.2, p.y), 0.09, 3.4, wood)
		t.call("box", Vector3(p.x + 0.35, y + 3.0, p.y), Vector3(0.9, 0.1, 0.1), wood)
		t.call("sph", Vector3(p.x + 0.7, y + 2.55, p.y), Vector3(0.22, 0.30, 0.22), c, 2.4)
		if i % 3 == 0 and i < 15 and int(w.get("quality")) >= 1:
			_light(w, Vector3(p.x + 0.7, y + 2.5, p.y), c, 1.3, 9.0)
		i += 1

## Titik di kiri-kanan jalan dari alun-alun ke zona & gerbang.
static func roadside(w: Node3D, step: float, off: float) -> Array:
	var hub: Vector3 = w.get("hub")
	var area: Dictionary = w.get("area")
	var W: float = w.get("W")
	var H: float = w.get("H")
	var ends := []
	for z in area["zones"]:
		ends.append(Vector2((z[1] - 0.5) * W, (z[2] - 0.5) * H))
	for g in w.get("gates"):
		ends.append(Vector2(g["pos"].x, g["pos"].z))
	var out := []
	for e in ends:
		var a := Vector2(hub.x, hub.z)
		var d: Vector2 = (e - a).normalized()
		var n := int(a.distance_to(e) / step)
		for i in range(1, n):
			var p: Vector2 = a + d * step * i + Vector2(-d.y, d.x) * off * (1.0 if i % 2 == 0 else -1.0)
			if w.call("walkable", p.x, p.y) and w.call("path_at", p.x, p.y) < 0.2 and not w.call("blocked_by_solid", p, 0.6):
				out.append(p)
	return out

# ---------------------------------------------------------------------------
# Bangunan khas per area
# ---------------------------------------------------------------------------

static func landmarks(w: Node3D) -> void:
	var id := str(w.get("area_id"))
	var rng: RandomNumberGenerator = w.get("rng")
	var h: Vector3 = w.get("hub")
	match id:
		"PASTURE": _pasture(w, rng, h)
		"MESA": _mesa(w, rng, h)
		"CANYON": _canyon(w, rng, h)
		"MARSH": _marsh(w, rng, h)
		"VALLEY": _valley(w, rng, h)
		"GORGE": _gorge(w, rng, h)
		"GLADE": _glade(w, rng, h)
		"FALLS": _falls(w, rng, h)
		"MOOR": _moor(w, rng, h)
		"FROST": _frost(w, rng, h)
		"HOLLOW": _hollow(w, rng, h)
		"ELFWOOD": _elfwood(w, rng, h)
		"REEF": _reef(w, rng, h)
		"LAGOON": _lagoon(w, rng, h)
		"MANGROVE": _mangrove(w, rng, h)
		"WRECK": _wreck(w, rng, h)
		"PEARL": _pearl(w, rng, h)
		"STORM": _storm(w, rng, h)
		"ASHLAND": _ashland(w, rng, h)
		"SULFUR": _sulfur(w, rng, h)
		"BURIED": _buried(w, rng, h)
		"LAVA": _lava(w, rng, h)
		"TEMPLES": _temples(w, rng, h)
		"CALDERA": _caldera(w, rng, h)
		"SUNDIAL", "GEARWOOD", "KAMANDANU", "SANDS", "LIBRARY", "CLOCKS": load("res://scripts/daha.gd").landmarks(w, id, rng, h)

static func _hay(w: Node3D, pts: Array) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var c := CylinderMesh.new()
	c.top_radius = 0.8; c.bottom_radius = 0.8; c.height = 1.3; c.radial_segments = 16; c.rings = 1
	var m := _mat(Color(0.80, 0.62, 0.24), 0.0, 0.95)
	m.normal_enabled = Surf.detail
	m.normal_texture = Surf.tex("bark_n")
	m.uv1_scale = Vector3(4, 2, 1)
	c.material = m
	var xfs := []
	for p in pts:
		xfs.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis(Vector3.RIGHT, PI * 0.5), Vector3(p.x, gy(w, p.x, p.y) + 0.72, p.y)))
		w.call("add_solid", [p, 0.95])
	many(w, c, xfs)

## Gandum tinggi berbaris di ladang persegi.
static func _wheat(w: Node3D, t: RefCounted, c: Vector2, half: Vector2, rot: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var bl := CylinderMesh.new()
	bl.top_radius = 0.0; bl.bottom_radius = 0.045; bl.height = 1.1; bl.radial_segments = 3; bl.rings = 1; bl.cap_bottom = false
	var ear := SphereMesh.new()
	ear.radius = 0.07; ear.height = 0.34; ear.radial_segments = 5; ear.rings = 2
	var mesh := _join([[bl, Transform3D(Basis(), Vector3(0, 0.5, 0))], [ear, Transform3D(Basis(), Vector3(0, 1.08, 0))], [bl, Transform3D(Basis(Vector3.RIGHT, 0.2), Vector3(0.1, 0.5, 0.14))], [ear, Transform3D(Basis(Vector3.RIGHT, 0.2), Vector3(0.1, 1.05, 0.26))]])
	mesh.surface_set_material(0, _mat(Color(0.86, 0.66, 0.24), 0.0, 0.95))
	var xfs := []
	var step: float = [0.95, 0.72, 0.6][int(w.get("quality"))]
	var x := -half.x
	while x < half.x:
		var z := -half.y
		while z < half.y:
			var q := c + Vector2(x + rng.randf_range(-0.2, 0.2), z + rng.randf_range(-0.2, 0.2)).rotated(rot)
			if w.call("path_at", q.x, q.y) < 0.2:
				xfs.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3.ONE * rng.randf_range(0.8, 1.15)), Vector3(q.x, gy(w, q.x, q.y) - 0.05, q.y)))
			z += step
		x += step
	many(w, mesh, xfs, false, 100.0)
	for s in [-1.0, 1.0]:
		for i in 9:
			var p := c + Vector2((i - 4) * half.x * 0.25, s * (half.y + 0.7)).rotated(rot)
			t.call("box", Vector3(p.x, gy(w, p.x, p.y) - 0.2, p.y), Vector3(0.16, 1.2, 0.16), Color(0.40, 0.28, 0.18))

static func _pasture(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	# peternakan: lumbung merah, kincir angin, kandang, jerami
	for q in [[Vector2(h.x + 40, h.z + 20), PI + 0.3], [Vector2(h.x + 58, h.z + 8), PI * 0.5 + 2.4]]:
		var p: Vector2 = q[0]
		var b := Basis(Vector3.UP, q[1])
		var y := gy(w, p.x, p.y) - 0.4
		t.set("skin", "woodv")
		t.call("box", Vector3(p.x, y, p.y), Vector3(11.0, 5.2, 8.0), Color(0.52, 0.16, 0.12), q[1])
		t.set("skin", "")
		t.call("gable", Vector3(p.x, y + 5.2, p.y), b, 11.0, 8.0, 3.6, Color(0.52, 0.16, 0.12), Color(0.36, 0.30, 0.28), Color(0.90, 0.86, 0.78))
		var f: Vector3 = Vector3(p.x, y, p.y) + b * Vector3(0, 0, 4.05)
		t.set("skin", "wood")
		t.call("box", f, Vector3(3.6, 3.9, 0.12), Color(0.90, 0.86, 0.78), q[1])
		t.call("box", f + b * Vector3(0, 0, 0.06), Vector3(3.2, 3.6, 0.12), Color(0.40, 0.13, 0.10), q[1])
		t.set("skin", "")
	w.call("place", B + "building_windmill_blue.gltf", h.x - 42.0, h.z - 26.0, KS * 1.6, 0.4, 7.0)
	w.call("place", B + "building_well_blue.gltf", h.x + 9.0, h.z + 9.0, KS * 0.8, 0.0, 1.8)
	t.call("paddock", h.x + 34.0, h.z + 42.0, 13.0, 9.0)
	t.call("paddock", h.x - 34.0, h.z + 34.0, 11.0, 8.0)
	_hay(w, [Vector2(h.x + 50, h.z + 26), Vector2(h.x + 53, h.z + 24), Vector2(h.x + 30, h.z + 8), Vector2(h.x - 48, h.z - 12)] + spots(w, 26, 1.4))
	_done(w, t)

static func _mesa(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	arch(w, h.x - 36.0, h.z + 26.0, 0.5, 11.0, 13.0, 3.6)
	arch(w, h.x + 70.0, h.z - 44.0, 1.9, 9.0, 11.0, 3.2)
	for p in spots(w, 16, 4.0):
		hoodoo(w, p.x, p.y, rng.randf_range(1.6, 3.2))
	var cx := []
	for p in spots(w, 80, 0.8):
		var s := rng.randf_range(0.6, 1.5)
		cx.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3.ONE * s), Vector3(p.x, gy(w, p.x, p.y) - 0.1, p.y)))
		w.call("add_solid", [p, 0.34 * s])
	many(w, _cactus(), cx)
	# kuil batu pasir yang runtuh di dekat alun-alun
	var t := _town(w)
	_temple(w, t, Vector2(h.x + 34.0, h.z + 24.0), Color(0.86, 0.62, 0.42), rng)
	_done(w, t)

static func _temple(w: Node3D, t: RefCounted, c: Vector2, stone: Color, rng: RandomNumberGenerator) -> void:
	var y := gy(w, c.x, c.y) - 0.5
	t.call("box", Vector3(c.x, y, c.y), Vector3(20, 0.9, 14), stone.darkened(0.1))
	for i in 5:
		for s in [-1.0, 1.0]:
			var broken := rng.randf() < 0.4
			var ph := rng.randf_range(2.0, 4.0) if broken else 6.4
			var p := Vector3(c.x + (i - 2) * 4.4, y + 0.9, c.y + s * 5.4)
			t.call("cyl", p, 0.62, ph, stone)
			t.call("box", p - Vector3(0, 0.1, 0), Vector3(1.7, 0.4, 1.7), stone.darkened(0.06))
			if not broken:
				t.call("box", p + Vector3(0, ph, 0), Vector3(1.7, 0.5, 1.7), stone.darkened(0.06))
	t.call("box", Vector3(c.x - 4.4, y + 7.8, c.y - 5.4), Vector3(10.4, 0.9, 1.6), stone)
	t.call("box", Vector3(c.x, y + 0.9, c.y), Vector3(3.0, 1.1, 2.0), stone.lightened(0.05))

static func _canyon(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	for q in [[0.30, 0.36, 0.3, 13.0, 16.0], [0.60, 0.44, 1.4, 14.0, 17.0], [0.50, 0.74, 2.3, 11.0, 13.0], [0.82, 0.40, 0.8, 10.0, 12.0]]:
		var W: float = w.get("W")
		var H: float = w.get("H")
		arch(w, (q[0] - 0.5) * W, (q[1] - 0.5) * H, q[2], q[3], q[4], 4.0)
	for p in spots(w, 22, 4.0):
		hoodoo(w, p.x, p.y, rng.randf_range(1.8, 3.8))
	var cx := []
	for p in spots(w, 45, 0.8):
		var s := rng.randf_range(0.6, 1.3)
		cx.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3.ONE * s), Vector3(p.x, gy(w, p.x, p.y) - 0.1, p.y)))
		w.call("add_solid", [p, 0.34 * s])
	many(w, _cactus(), cx)
	# jembatan tali di antara dua menara batu + pos jaga taurus
	var t := _town(w)
	var wood := Color(0.42, 0.29, 0.18)
	var a := Vector2(h.x - 26.0, h.z - 26.0)
	var b := Vector2(h.x + 26.0, h.z - 30.0)
	for p in [a, b]:
		var y := gy(w, p.x, p.y) - 0.6
		w.call("add_solid", [p, 3.6])
		var by := {"rock_a": [], "rock_b": [], "rock_c": []}
		for i in 5:
			var sc: float = [4.4, 3.9, 3.6, 3.5, 3.6][i]
			by[["rock_a", "rock_b", "rock_c"][i % 3]].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(sc, 3.0, sc)), Vector3(p.x, y - 0.6 + i * 1.75, p.y)))
		w.call("_place_rocks", by)
		for s in [-1.0, 1.0]:
			t.call("box", Vector3(p.x, y + 9.0, p.y + s * 1.3), Vector3(0.35, 2.4, 0.35), wood)
	var ya := gy(w, a.x, a.y) + 8.5
	var yb := gy(w, b.x, b.y) + 8.5
	for i in 40:
		var k := (i + 0.5) / 40.0
		var p := a.lerp(b, k)
		if absf(k - 0.5) > 0.47:
			continue
		t.call("box", Vector3(p.x, lerpf(ya, yb, k) - sin(k * PI) * 2.6, p.y), Vector3(1.05, 0.2, 2.4), wood.lightened(0.1))
		if i % 4 == 0:
			for s in [-1.2, 1.2]:
				t.call("rope", Vector3(p.x, lerpf(ya, yb, k) - sin(k * PI) * 2.6, p.y + s), Vector3(p.x, lerpf(ya, yb, k) + 1.2, p.y + s), 0.04, Color(0.62, 0.52, 0.36))
	for s in [-1.2, 1.2]:
		var pa := Vector3(a.x + 3.0, ya + 1.2, a.y + s)
		var pb := Vector3(b.x - 3.0, yb + 1.2, b.y + s)
		t.call("rope", pa, pb, 0.05, Color(0.62, 0.52, 0.36))
	_done(w, t)

static func _marsh(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var wood := Color(0.34, 0.27, 0.20)
	# titian kayu dan gubuk panggung di tepi rawa
	var pond: Dictionary = w.get("pond")
	var c: Vector2 = pond["c"]
	var wl: float = w.get("water_level")
	for i in 14:
		var p := Vector2(h.x - 4.0 + rng.randf_range(-0.15, 0.15), c.y + float(pond["rz"]) * 1.12 - i * 1.9)
		t.call("box", Vector3(p.x, wl + 0.45, p.y), Vector3(3.0, 0.16, 1.7), wood.lightened(rng.randf_range(0.0, 0.12)), rng.randf_range(-0.05, 0.05))
		if i % 3 == 0:
			for s in [-1.4, 1.4]:
				t.call("cyl", Vector3(p.x + s, wl - 2.0, p.y), 0.12, 3.6, wood)
	for q in [Vector2(h.x - 30.0, h.z + 6.0), Vector2(h.x + 28.0, h.z + 20.0), Vector2(h.x + 34.0, h.z - 4.0)]:
		var y := gy(w, q.x, q.y)
		var rot := rng.randf() * TAU
		var bs := Basis(Vector3.UP, rot)
		for sx in [-1.0, 1.0]:
			for sz in [-1.0, 1.0]:
				var l: Vector3 = Vector3(q.x, y - 0.5, q.y) + bs * Vector3(sx * 2.4, 0, sz * 2.0)
				t.call("cyl", l, 0.16, 2.4, wood)
		t.set("skin", "woodv")
		t.call("box", Vector3(q.x, y + 1.7, q.y), Vector3(5.4, 2.8, 4.6), wood.lightened(0.08), rot)
		t.set("skin", "")
		t.call("gable", Vector3(q.x, y + 4.5, q.y), bs, 5.4, 4.6, 2.2, wood.lightened(0.08), Color(0.30, 0.32, 0.20), wood)
		var d: Vector3 = Vector3(q.x, y + 2.9, q.y) + bs * Vector3(1.4, 0, 2.35)
		t.call("box", d, Vector3(0.8, 0.8, 0.1), Color(1.0, 0.75, 0.35), rot, 1.6)
		w.call("add_solid", [q, 3.2])
	lanterns(w, t, roadside(w, 24.0, 4.6), Color(0.75, 1.0, 0.45), wood)
	_done(w, t)
	# teratai
	var pad := CylinderMesh.new()
	pad.top_radius = 0.6; pad.bottom_radius = 0.6; pad.height = 0.04; pad.radial_segments = 12; pad.rings = 1
	pad.material = _mat(Color(0.16, 0.34, 0.12))
	var xfs := []
	for i in 130:
		var a := rng.randf() * TAU
		var k := sqrt(rng.randf())
		var p := c + Vector2(cos(a) * float(pond["rx"]) * k, sin(a) * float(pond["rz"]) * k)
		if gy(w, p.x, p.y) < wl - 0.3:
			var s := rng.randf_range(0.6, 1.6)
			xfs.append(Transform3D(Basis().scaled(Vector3(s, 1, s)), Vector3(p.x, wl + 0.09, p.y)))
	many(w, pad, xfs, false)
	shrooms(w, 26, Color(0.55, 1.0, 0.35), 1.0, 0.4, 1.0, 3)

static func _valley(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	# ladang gandum di selatan, kincir, rumah desa Taran, dan reruntuhan
	var f := Vector2((0.40 - 0.5) * W, (0.72 - 0.5) * H)
	for q in [Vector2(-44, -14), Vector2(-44, 18), Vector2(42, 22), Vector2(40, -16)]:
		_wheat(w, t, f + q, Vector2(13, 9), rng.randf_range(-0.1, 0.1))
	w.call("place", B + "building_windmill_blue.gltf", f.x - 66.0, f.y + 2.0, KS * 1.6, 0.8, 7.0)
	w.call("place", B + "building_windmill_blue.gltf", h.x + 34.0, h.z + 26.0, KS * 1.5, -0.5, 7.0)
	w.call("_cottages", "TOWN", [[h.x - 26.0, h.z + 22.0, PI, 4], [h.x - 46.0, h.z + 12.0, PI - 0.5, 0], [h.x + 22.0, h.z + 40.0, PI, 5], [h.x - 34.0, h.z - 18.0, 0.4, 5]])
	w.call("place", B + "building_well_blue.gltf", h.x + 8.0, h.z + 9.0, KS * 0.8, 0.0, 1.8)
	var v := Vector2((0.72 - 0.5) * W, (0.46 - 0.5) * H)
	for i in 6:
		var a := i * TAU / 6.0 + 0.3
		_ruin(w, t, v + Vector2(cos(a) * 34.0, sin(a) * 26.0), a, rng)
	w.call("place", B + "building_destroyed.gltf", v.x + 4.0, v.y - 34.0, KS * 1.6, 0.6, 6.5)
	# kamp taurus: tenda dan panji merah
	var k := Vector2((0.30 - 0.5) * W, (0.24 - 0.5) * H)
	for i in 7:
		var a := i * TAU / 7.0
		w.call("place", PR + "tent.gltf", k.x + cos(a) * 32.0, k.y + sin(a) * 26.0, KS * 0.95, a + PI, 2.8)
		t.call("banner", k.x + cos(a + 0.4) * 34.0, k.y + sin(a + 0.4) * 28.0, Color(0.6, 0.1, 0.08), 6.0)
	w.call("_campfire", k.x, k.y - 30.0)
	_hay(w, spots(w, 16, 1.4))
	_done(w, t)

## Dinding rumah yang tersisa.
static func _ruin(w: Node3D, t: RefCounted, p: Vector2, rot: float, rng: RandomNumberGenerator) -> void:
	var b := Basis(Vector3.UP, rot)
	var stone := Color(0.60, 0.57, 0.52)
	var y := gy(w, p.x, p.y) - 0.4
	for q in [[Vector3(0, 0, -3.4), Vector3(7.4, 3.6, 0.7), 0.0], [Vector3(-3.4, 0, -0.6), Vector3(5.6, 2.4, 0.7), PI * 0.5], [Vector3(3.4, 0, -1.8), Vector3(3.2, 4.4, 0.7), PI * 0.5]]:
		var c: Vector3 = Vector3(p.x, y, p.y) + b * (q[0] as Vector3)
		var sz: Vector3 = q[1]
		sz.y *= rng.randf_range(0.6, 1.1)
		t.call("box", c, sz, stone, rot + float(q[2]))
	for i in 5:
		var o := Vector3(p.x, y + 0.3, p.y) + b * Vector3(rng.randf_range(-4, 4), 0, rng.randf_range(-2, 5))
		t.call("box", o, Vector3.ONE * rng.randf_range(0.4, 0.9), stone.darkened(0.1), rng.randf() * TAU)

static func _gorge(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var W: float = w.get("W")
	var H: float = w.get("H")
	crystals(w, spots(w, 34, 2.4), Color(0.62, 0.38, 1.0), 0.8, 1.6, 4.6, 7)
	crystals(w, spots(w, 18, 2.0), Color(0.25, 0.82, 0.95), 0.8, 1.2, 3.2, 4)
	# benteng tanduk taurus
	var t := _town(w)
	var c := Vector2((0.30 - 0.5) * W, (0.66 - 0.5) * H)
	var dark := Color(0.38, 0.33, 0.38)
	for i in 5:
		var a := PI + (i - 2) * 0.52
		var p := c + Vector2(cos(a) * 36.0, sin(a) * 30.0)
		t.call("tower", p.x, p.y, 3.0, 11.0, dark, Color(0, 0, 0, 0), true)
		for s in [-1.0, 1.0]:
			var y := gy(w, p.x, p.y) + 12.0
			t.call("cone", Vector3(p.x + s * 2.4, y, p.y), 0.55, 4.0, Color(0.80, 0.74, 0.62))
	_done(w, t)

static func _glade(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var xfs := []
	for p in spots(w, 24, 6.0, 34.0):
		var s := rng.randf_range(2.2, 3.4)
		xfs.append(w.call("_xf", p.x, p.y, s, rng.randf() * TAU, 0.4))
		w.call("add_solid", [p, 1.05 * s])
	for q in [Vector2(h.x + 26.0, h.z - 22.0), Vector2(h.x - 32.0, h.z + 16.0)]:
		xfs.append(w.call("_xf", q.x, q.y, 4.6, rng.randf() * TAU, 0.6))
		w.call("add_solid", [q, 4.8])
	Trees.multi(w, "giant", xfs, int(w.get("quality")) >= 1)
	shrooms(w, 46, Color(0.35, 0.95, 0.85), 1.1, 0.5, 2.2, 6)
	shrooms(w, 22, Color(1.0, 0.72, 0.30), 0.9, 0.4, 1.1, 2)
	var t := _town(w)
	lanterns(w, t, roadside(w, 30.0, 4.8), Color(0.55, 1.0, 0.75), Color(0.36, 0.26, 0.16))
	_done(w, t)

static func _falls(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var pond: Dictionary = w.get("pond")
	var c: Vector2 = pond["c"]
	var wl: float = w.get("water_level")
	# tebing raksasa di utara danau dengan tiga air terjun
	var by := {"rock_a": [], "rock_b": [], "rock_c": []}
	var zc := c.y - float(pond["rz"]) * 1.05
	for i in 19:
		for lv in 3:
			var x := c.x + (i - 9) * 5.4 + rng.randf_range(-1.0, 1.0)
			var s := rng.randf_range(4.2, 5.6) * (1.0 - lv * 0.05)
			var gap: bool = i in [5, 9, 13]
			var y := wl - 2.0 + lv * 5.4 - (1.6 if gap and lv == 2 else 0.0)
			by[["rock_a", "rock_b", "rock_c"][(i + lv) % 3]].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(s, s, s)), Vector3(x, y, zc - lv * 2.6 - absf(i - 9) * 0.25)))
		w.call("add_solid", [Vector2(c.x + (i - 9) * 5.4, zc - 1.0), 4.6])
	w.call("_place_rocks", by)
	for i in [5, 9, 13]:
		var x: float = c.x + (i - 9) * 5.4
		var top := wl + 15.5
		t.call("waterfall", x, zc + 2.2, 6.5 if i == 9 else 4.2, top, wl)
	# pelangi di kabut percikan
	var rb := TorusMesh.new()
	rb.inner_radius = 21.0; rb.outer_radius = 24.0; rb.rings = 48; rb.ring_segments = 5
	var sh := Shader.new()
	sh.code = """
shader_type spatial;
render_mode unshaded, cull_disabled, blend_add, depth_draw_never, shadows_disabled, fog_disabled;
varying vec3 p;
void vertex() { p = VERTEX; }
void fragment() {
	float r = (length(p.xz) - 21.0) / 3.0;
	vec3 c = clamp(vec3(abs(r * 6.0 - 3.0) - 1.0, 2.0 - abs(r * 6.0 - 2.0), 2.0 - abs(r * 6.0 - 4.0)), 0.0, 1.0);
	ALBEDO = c * 0.20 * smoothstep(0.0, 0.25, r) * smoothstep(1.0, 0.75, r);
}
"""
	var m := ShaderMaterial.new()
	m.shader = sh
	rb.material = m
	var mi := MeshInstance3D.new()
	mi.mesh = rb
	mi.rotation.x = PI * 0.5
	mi.position = Vector3(c.x + 6.0, wl - 2.0, zc + 9.0)
	mi.set_meta("solid", true)
	w.add_child(mi)
	# reruntuhan biara di tepi danau
	_temple(w, t, Vector2(h.x + 30.0, h.z + 18.0), Color(0.72, 0.75, 0.76), rng)
	_done(w, t)

static func _moor(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var stone := Color(0.52, 0.54, 0.62)
	var rune := Color(0.55, 0.75, 1.0)
	# lingkaran batu bulan
	for q in [[Vector2((0.34 - 0.5) * W, (0.64 - 0.5) * H), 26.0, 14], [Vector2(h.x, h.z), 21.0, 8]]:
		var c: Vector2 = q[0]
		var n: int = q[2]
		for i in n:
			var a := i * TAU / n + 0.2
			var p := c + Vector2(cos(a), sin(a)) * float(q[1])
			if w.call("path_at", p.x, p.y) > 0.15:
				continue
			var y := gy(w, p.x, p.y) - 0.6
			var hh := rng.randf_range(4.2, 6.4)
			t.call("box", Vector3(p.x, y, p.y), Vector3(2.0, hh, 1.0), stone, -a + PI * 0.5)
			var inn := p - Vector2(cos(a), sin(a)) * 0.56
			t.call("box", Vector3(inn.x, y + 1.6, inn.y), Vector3(0.16, hh * 0.42, 0.06), rune, -a + PI * 0.5, 2.2)
			for k in 3:
				var e := inn + Vector2(-sin(a), cos(a)) * (0.42 if k % 2 == 0 else -0.42)
				t.call("sph", Vector3(e.x, y + 1.9 + k * hh * 0.17, e.y), Vector3(0.13, 0.20, 0.13), rune, 2.2)
	crystals(w, spots(w, 22, 1.8), Color(0.72, 0.82, 1.0), 1.0, 0.8, 2.0, 6)
	lanterns(w, t, roadside(w, 28.0, 4.8), Color(0.75, 0.85, 1.0), Color(0.30, 0.30, 0.38))
	_done(w, t)
	# bulan purnama raksasa
	var sm := SphereMesh.new()
	sm.radius = 34.0; sm.height = 68.0; sm.radial_segments = 40; sm.rings = 20
	var sh := Shader.new()
	sh.code = """
shader_type spatial;
render_mode unshaded, fog_disabled, shadows_disabled;
uniform sampler2D n : repeat_enable;
void fragment() {
	float c = texture(n, UV * vec2(2.0, 1.0)).r;
	float e = dot(NORMAL, VIEW);
	ALBEDO = mix(vec3(0.72, 0.78, 0.95), vec3(1.0, 0.99, 0.94), smoothstep(0.35, 0.65, c)) * (0.75 + 0.45 * e) * 1.25;
}
"""
	var m := ShaderMaterial.new()
	m.shader = sh
	m.set_shader_parameter("n", w.call("_noise_texture", 0.02, 5))
	sm.material = m
	var mi := MeshInstance3D.new()
	mi.mesh = sm
	mi.position = Vector3(-190.0, 215.0, -430.0)
	mi.set_meta("solid", true)
	w.add_child(mi)

static func _frost(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	crystals(w, spots(w, 40, 2.2), Color(0.62, 0.86, 1.0), 0.22, 1.4, 4.4, 0)
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var ice := Color(0.66, 0.78, 0.90)
	# menara penyihir es yang runtuh
	var c := Vector2((0.40 - 0.5) * W, (0.24 - 0.5) * H - 22.0)
	if w.call("in_water", c.x, c.y) == false:
		var y := gy(w, c.x, c.y) - 1.0
		for i in 3:
			t.call("cyl", Vector3(c.x, y + i * 6.0, c.y), 5.0 - i * 0.7, 6.0, ice.darkened(0.06 * i))
			t.call("cyl", Vector3(c.x, y + 5.6 + i * 6.0, c.y), 5.5 - i * 0.7, 0.8, ice.lightened(0.1))
		for i in 6:
			var a := i * TAU / 6.0
			t.call("box", Vector3(c.x + cos(a) * 3.3, y + 18.0, c.y + sin(a) * 3.3), Vector3(1.6, rng.randf_range(1.0, 5.0), 1.0), ice, -a)
			t.call("box", Vector3(c.x + cos(a) * 4.9, y + 3.0 + (i % 3) * 4.0, c.y + sin(a) * 4.9), Vector3(0.3, 1.6, 0.9), Color(0.5, 0.9, 1.0), -a, 1.8)
		for i in 9:
			var a := rng.randf() * TAU
			var p := c + Vector2(cos(a), sin(a)) * rng.randf_range(8.0, 15.0)
			t.call("box", Vector3(p.x, gy(w, p.x, p.y) - 0.3, p.y), Vector3(rng.randf_range(1, 2.6), rng.randf_range(0.8, 1.8), rng.randf_range(1, 2.2)), ice.darkened(0.08), rng.randf() * TAU)
	# kemah pendaki
	for i in 3:
		var a := i * 0.8 + 0.4
		w.call("place", PR + "tent.gltf", h.x + cos(a) * 17.0, h.z + sin(a) * 17.0, KS * 0.8, a + PI, 2.4)
	w.call("_campfire", h.x + 7.0, h.z + 6.0)
	lanterns(w, t, roadside(w, 30.0, 4.8), Color(0.6, 0.9, 1.0), Color(0.34, 0.30, 0.30))
	_done(w, t)

static func _hollow(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	webs(w, spots(w, 46, 1.6), 3.5, 9.0)
	shrooms(w, 60, Color(0.30, 0.62, 1.0), 1.3, 0.5, 2.8, 9)
	shrooms(w, 26, Color(0.75, 0.35, 1.0), 1.1, 0.4, 1.4, 3)
	# kepompong menggantung di pohon mati raksasa
	var tr := []
	var co := []
	for p in spots(w, 14, 4.0):
		var s := rng.randf_range(2.0, 3.0)
		tr.append(w.call("_xf", p.x, p.y, s, rng.randf() * TAU, 0.4))
		w.call("add_solid", [p, 0.9 * s])
		for i in 3:
			var a := rng.randf() * TAU
			var d := rng.randf_range(1.5, 3.4)
			var sc := rng.randf_range(0.6, 1.2)
			co.append(Transform3D(Basis().scaled(Vector3(sc, sc * 1.9, sc)), Vector3(p.x + cos(a) * d, gy(w, p.x, p.y) + rng.randf_range(4.2, 7.0), p.y + sin(a) * d)))
	Trees.multi(w, "dead", tr, int(w.get("quality")) >= 1)
	var sm := SphereMesh.new()
	sm.radius = 0.5; sm.height = 1.0; sm.radial_segments = 10; sm.rings = 6
	var m := _mat(Color(0.80, 0.82, 0.84), 0.0, 0.95)
	m.normal_enabled = Surf.detail
	m.normal_texture = Surf.tex("bark_n")
	sm.material = m
	many(w, sm, co)

static func _elfwood(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var dark := Color(0.30, 0.27, 0.36)
	var roof := Color(0.22, 0.14, 0.34)
	var glow := Color(0.75, 0.45, 1.0)
	# Benteng Bayangan
	var c := Vector2((0.36 - 0.5) * W, (0.26 - 0.5) * H - 30.0)
	c.y = maxf(c.y, -H * 0.5 + 34.0)
	var y := gy(w, c.x, c.y) - 1.0
	t.call("box", Vector3(c.x, y, c.y), Vector3(18, 13, 11), dark)
	t.call("gable", Vector3(c.x, y + 13.0, c.y), Basis(), 18.0, 11.0, 8.0, dark, roof, dark.darkened(0.2))
	for q in [[-11.0, 3.0, 3.4, 24.0], [11.0, 3.0, 3.4, 24.0], [-15.0, -6.0, 2.6, 17.0], [15.0, -6.0, 2.6, 17.0], [0.0, -7.5, 3.0, 32.0]]:
		var p := Vector2(c.x + q[0], c.y + q[1])
		var r: float = q[2]
		t.call("cyl", Vector3(p.x, y, p.y), r, float(q[3]), dark)
		t.call("cyl", Vector3(p.x, y + float(q[3]), p.y), r * 1.18, 0.9, dark.lightened(0.08))
		t.call("cone", Vector3(p.x, y + float(q[3]) + 0.9, p.y), r * 1.3, r * 4.2, roof)
		for i in 3:
			t.call("box", Vector3(p.x, y + 5.0 + i * 5.0, p.y + r), Vector3(0.8, 2.0, 0.2), glow, 0.0, 2.2)
	for i in 5:
		t.call("box", Vector3(c.x + (i - 2) * 3.4, y + 6.0, c.y + 5.55), Vector3(1.0, 3.4, 0.15), glow, 0.0, 2.0)
	t.call("box", Vector3(c.x, y + 0.8, c.y + 5.6), Vector3(3.6, 4.6, 0.4), Color(0.14, 0.10, 0.18))
	_light(w, Vector3(c.x, y + 7.0, c.y + 12.0), glow, 2.4, 22.0)
	# pos penjaga dan lentera di sepanjang jalan
	var v := Vector2((0.74 - 0.5) * W, (0.50 - 0.5) * H)
	for i in 4:
		var a := i * TAU / 4.0 + 0.78
		t.call("tower", v.x + cos(a) * 30.0, v.y + sin(a) * 24.0, 2.2, 9.0, dark, roof, false)
	lanterns(w, t, roadside(w, 18.0, 4.6), glow, Color(0.20, 0.16, 0.24))
	_done(w, t)
	crystals(w, spots(w, 14, 1.8), Color(0.72, 0.35, 1.0), 0.9, 0.8, 2.0, 3)
	shrooms(w, 30, Color(0.85, 0.40, 1.0), 1.1, 0.4, 1.5, 3)

# --- Floor 4: benda laut

static func _tube(st: SurfaceTool, a: Vector3, b: Vector3, r0: float, r1: float) -> void:
	var c := CylinderMesh.new()
	c.bottom_radius = r0; c.top_radius = r1; c.height = 1.0; c.radial_segments = 6; c.rings = 1
	var d := b - a
	st.append_from(c, 0, Transform3D(Basis(Quaternion(Vector3.UP, d.normalized())) * Basis().scaled(Vector3(1, d.length(), 1)), (a + b) * 0.5))

## Koral: 0 = bercabang, 1 = tabung, 2 = otak, 3 = kipas. Ukuran dasar ±1 m.
static func coral_mesh(kind: int, c: Color) -> ArrayMesh:
	var r := RandomNumberGenerator.new()
	r.seed = 90 + kind
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	match kind:
		0:
			for i in 7:
				var a := i * TAU / 7.0 + r.randf() * 0.5
				var p := Vector3(cos(a) * 0.12, 0, sin(a) * 0.12)
				var q := p + Vector3(cos(a) * r.randf_range(0.15, 0.4), r.randf_range(0.45, 0.7), sin(a) * r.randf_range(0.15, 0.4))
				_tube(st, p, q, 0.10, 0.07)
				for k in 2:
					var e := q + Vector3(cos(a + k * 1.6 - 0.8) * 0.22, r.randf_range(0.25, 0.45), sin(a + k * 1.6 - 0.8) * 0.22)
					_tube(st, q, e, 0.065, 0.035)
		1:
			for i in 8:
				var a := i * 2.4
				var d := 0.08 + i * 0.045
				var hh := r.randf_range(0.5, 1.1)
				_tube(st, Vector3(cos(a) * d, 0, sin(a) * d), Vector3(cos(a) * d * 1.5, hh, sin(a) * d * 1.5), 0.09, 0.13)
		2:
			var s := SphereMesh.new()
			s.radius = 0.6; s.height = 0.9; s.radial_segments = 14; s.rings = 7
			st.append_from(s, 0, Transform3D(Basis(), Vector3(0, 0.22, 0)))
			st.append_from(s, 0, Transform3D(Basis().scaled(Vector3.ONE * 0.6), Vector3(0.55, 0.12, 0.2)))
		_:
			for i in 9:
				var a := -1.1 + i * 0.275
				var q := Vector3(sin(a) * 0.55, cos(a) * 0.65 + 0.15, 0)
				_tube(st, Vector3(0, 0, 0), q, 0.05, 0.035)
				for k in 2:
					_tube(st, q, q + Vector3(sin(a + (k - 0.5) * 0.5) * 0.4, cos(a + (k - 0.5) * 0.5) * 0.42, r.randf_range(-0.05, 0.05)), 0.035, 0.018)
	var m := st.commit()
	var mt := _mat(c, 0.12, 0.7)
	mt.rim_enabled = true
	mt.rim = 0.5
	if kind == 2 and Surf.detail:
		mt.normal_enabled = true
		mt.normal_texture = Surf.tex("bark_n")
		mt.normal_scale = 1.6
	m.surface_set_material(0, mt)
	return m

const CORAL := ["ff6f7d", "ffb04a", "c78bff", "ff8fc4", "5fe0c8", "ffe27a"]

static func corals(w: Node3D, pts: Array, s0: float, s1: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var by := {}
	for p in pts:
		for i in rng.randi_range(2, 5):
			var s := rng.randf_range(s0, s1) * (1.0 if i == 0 else 0.6)
			var a := rng.randf() * TAU
			var q: Vector2 = p + Vector2(cos(a), sin(a)) * (0.0 if i == 0 else s * 1.1)
			var key := "%d|%s" % [rng.randi() % 4, CORAL[rng.randi() % CORAL.size()]]
			if not by.has(key):
				by[key] = []
			by[key].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(s, s * rng.randf_range(0.8, 1.3), s)), Vector3(q.x, gy(w, q.x, q.y) - 0.08 * s, q.y)))
			if s > 1.3:
				w.call("add_solid", [q, 0.42 * s])
	for key in by:
		var k: PackedStringArray = str(key).split("|")
		many(w, coral_mesh(int(k[0]), Color.html(k[1])), by[key], true, 150.0)

## Rumput laut tinggi yang melambai.
static func kelp(w: Node3D, n: int, h0: float, h1: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for b in 3:
		var a := b * TAU / 3.0
		var o := Vector3(cos(a), 0, sin(a)) * 0.18
		var sd := Vector3(-sin(a), 0, cos(a))
		for i in 8:
			var y0 := i / 8.0
			var y1 := (i + 1) / 8.0
			var w0 := 0.09 * (1.0 - y0 * 0.7) * (1.4 if i % 2 == 0 else 0.8)
			var w1 := 0.09 * (1.0 - y1 * 0.7) * (0.8 if i % 2 == 0 else 1.4)
			for q in [[o + sd * w0, y0], [o - sd * w0, y0], [o + sd * w1, y1], [o - sd * w0, y0], [o - sd * w1, y1], [o + sd * w1, y1]]:
				st.set_normal(Vector3(cos(a), 0.4, sin(a)).normalized())
				st.set_uv(Vector2(0.5, q[1]))
				st.add_vertex((q[0] as Vector3) + Vector3(0, float(q[1]), 0))
	var m := st.commit()
	var sh := Shader.new()
	sh.code = """
shader_type spatial;
render_mode cull_disabled;
void vertex() {
	vec3 wp = (MODEL_MATRIX * vec4(0.0, 0.0, 0.0, 1.0)).xyz;
	float k = UV.y * UV.y;
	VERTEX.x += sin(TIME * 1.1 + wp.x * 0.3 + UV.y * 3.0) * 0.55 * k;
	VERTEX.z += cos(TIME * 0.9 + wp.z * 0.3 + UV.y * 2.5) * 0.45 * k;
}
void fragment() {
	ALBEDO = mix(vec3(0.05, 0.20, 0.13), vec3(0.34, 0.62, 0.22), UV.y);
	ROUGHNESS = 0.5;
	BACKLIGHT = vec3(0.15, 0.3, 0.1);
}
"""
	var mt := ShaderMaterial.new()
	mt.shader = sh
	m.surface_set_material(0, mt)
	var xfs := []
	for p in spots(w, n, 0.8):
		for i in rng.randi_range(3, 7):
			var q: Vector2 = p + Vector2(rng.randf_range(-1.6, 1.6), rng.randf_range(-1.6, 1.6))
			xfs.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(1.6, rng.randf_range(h0, h1), 1.6)), Vector3(q.x, gy(w, q.x, q.y) - 0.1, q.y)))
	many(w, m, xfs, false, 120.0)

## Cangkang kerang beriga (setengah kipas).
static func shell_mesh(c: Color) -> ArrayMesh:
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	var na := 32
	var nr := 6
	var pt := func(i: int, j: int) -> Vector3:
		var a := lerpf(-1.45, 1.45, float(i) / na)
		var r := float(j) / nr
		var rib := 1.0 + 0.07 * cos(a * 14.0) * r
		var rr := r * rib * (1.0 - 0.10 * pow(absf(a) / 1.45, 2.0))
		return Vector3(sin(a) * rr, 0.42 * sin(r * PI * 0.62) + 0.05 * cos(a * 14.0) * r, cos(a) * rr)
	for i in na:
		for j in nr:
			var a: Vector3 = pt.call(i, j)
			var b: Vector3 = pt.call(i + 1, j)
			var d: Vector3 = pt.call(i, j + 1)
			var e: Vector3 = pt.call(i + 1, j + 1)
			for v in [a, d, b, b, d, e]:
				st.add_vertex(v)
	st.index()
	st.generate_normals()
	var m := st.commit()
	var mt := _mat(c, 0.0, 0.3)
	mt.cull_mode = BaseMaterial3D.CULL_DISABLED
	mt.rim_enabled = true
	mt.rim = 0.7
	m.surface_set_material(0, mt)
	return m

## Kerang raksasa terbuka berisi mutiara.
static func clams(w: Node3D, pts: Array, s0: float, s1: float) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var lo := []
	var hi := []
	var pe := []
	var k := 0
	for p in pts:
		var s := rng.randf_range(s0, s1)
		var b := Basis(Vector3.UP, rng.randf() * TAU)
		var o := Vector3(p.x, gy(w, p.x, p.y) + 0.36 * s, p.y)
		lo.append(Transform3D(b * Basis(Vector3.RIGHT, PI) * Basis(Vector3.UP, PI) * Basis().scaled(Vector3.ONE * s), o))
		hi.append(Transform3D(b * Basis(Vector3.RIGHT, -rng.randf_range(0.55, 0.95)) * Basis().scaled(Vector3.ONE * s), o + Vector3(0, 0.05 * s, 0)))
		pe.append(Transform3D(b * Basis().scaled(Vector3.ONE * s * 0.24), o + b * Vector3(0, 0.08 * s, 0.5 * s)))
		w.call("add_solid", [p + Vector2(b.z.x, b.z.z) * s * 0.45, s * 0.85])
		if k < 5 and int(w.get("quality")) >= 1:
			_light(w, o + b * Vector3(0, 0.6 * s, 0.6 * s), Color(1.0, 0.85, 0.95), 1.3, 5.0 + s * 2.0)
		k += 1
	many(w, shell_mesh(Color(0.86, 0.66, 0.74)), lo)
	many(w, shell_mesh(Color(0.94, 0.80, 0.84)), hi)
	var sp := SphereMesh.new()
	sp.radius = 1.0; sp.height = 2.0; sp.radial_segments = 20; sp.rings = 10
	var pm := _mat(Color(1.0, 0.95, 0.98), 0.35, 0.08)
	pm.metallic = 0.25
	pm.rim_enabled = true
	sp.material = pm
	many(w, sp, pe)

static func _wet_pads(w: Node3D, n: int, s0: float, s1: float, flowers: bool) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var pond: Dictionary = w.get("pond")
	if pond.is_empty():
		return
	var c: Vector2 = pond["c"]
	var wl: float = w.get("water_level")
	var pad := CylinderMesh.new()
	pad.top_radius = 0.62; pad.bottom_radius = 0.52; pad.height = 0.07; pad.radial_segments = 16; pad.rings = 1
	pad.material = _mat(Color(0.18, 0.44, 0.18), 0.0, 0.5)
	var pads := []
	var petals := []
	var hearts := []
	for i in n:
		var a := rng.randf() * TAU
		var k := sqrt(rng.randf())
		var p := c + Vector2(cos(a) * float(pond["rx"]) * k, sin(a) * float(pond["rz"]) * k)
		if gy(w, p.x, p.y) > wl - 0.3:
			continue
		var s := rng.randf_range(s0, s1)
		pads.append(Transform3D(Basis(Vector3.UP, a) * Basis().scaled(Vector3(s, 1, s)), Vector3(p.x, wl + 0.10, p.y)))
		if flowers and i % 4 == 0:
			var f := s * 0.55
			for q in 14:
				var ring := 0 if q < 8 else 1
				var b := Basis(Vector3.UP, q * TAU / (8.0 if ring == 0 else 6.0) + ring * 0.4) * Basis(Vector3.RIGHT, 0.95 - ring * 0.55) * Basis().scaled(Vector3(f * 0.30, f * 0.95, f * 0.12))
				petals.append(Transform3D(b, Vector3(p.x, wl + 0.18, p.y) + b.y * 0.45))
			hearts.append(Transform3D(Basis().scaled(Vector3(f * 0.22, f * 0.25, f * 0.22)), Vector3(p.x, wl + 0.30, p.y)))
	many(w, pad, pads, false)
	var pt := SphereMesh.new()
	pt.radius = 0.5; pt.height = 1.0; pt.radial_segments = 8; pt.rings = 5
	pt.material = _mat(Color(1.0, 0.66, 0.80), 0.10, 0.6)
	many(w, pt, petals, false)
	var ht := pt.duplicate() as SphereMesh
	ht.material = _mat(Color(1.0, 0.82, 0.25), 0.4)
	many(w, ht, hearts, false)

## Bangkai kapal: kapal kota yang miring dan terbenam di pasir.
static func _wreck_ship(w: Node3D, t: RefCounted, p: Vector2, rot: float, s: float, tilt: Vector2, sink: float) -> void:
	t.call("boat", p.x, p.y, rot, s, Color(0.62, 0.58, 0.50), 2)
	var n: Node3D = (t.get("boats") as Array).pop_back()
	n.set_meta("solid", true)
	n.position = Vector3(p.x, gy(w, p.x, p.y) - sink + 1.0 * s, p.y)
	n.basis = Basis(Vector3.UP, rot) * Basis(Vector3.FORWARD, tilt.x) * Basis(Vector3.RIGHT, tilt.y) * Basis().scaled(Vector3.ONE * s)
	w.call("add_solid", [p, 7.0 * s, Vector2(2.1, 6.2) * s, rot])

static func _reef(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	corals(w, spots(w, 120, 1.2), 0.9, 3.0)
	clams(w, spots(w, 9, 2.0), 1.0, 1.8)
	var t := _town(w)
	# gubuk nelayan dan menara jaga pantai di sekitar alun-alun
	var wood := Color(0.56, 0.42, 0.28)
	for q in [Vector2(h.x + 26, h.z + 18), Vector2(h.x - 28, h.z + 16), Vector2(h.x + 34, h.z - 12)]:
		var y := gy(w, q.x, q.y)
		var rot := atan2(h.x - q.x, h.z - q.y)
		var b := Basis(Vector3.UP, rot)
		t.set("skin", "woodv")
		t.call("box", Vector3(q.x, y - 0.3, q.y), Vector3(5.6, 3.2, 4.6), wood, rot)
		t.set("skin", "")
		t.call("gable", Vector3(q.x, y + 2.9, q.y), b, 5.6, 4.6, 2.4, wood, Color(0.76, 0.62, 0.34), wood.darkened(0.2))
		t.call("box", Vector3(q.x, y, q.y) + b * Vector3(0, 0, 2.32), Vector3(1.3, 2.2, 0.12), wood.darkened(0.35), rot)
	var tw := Vector2(h.x - 40, h.z - 20)
	for sx in [-1.4, 1.4]:
		for sz in [-1.4, 1.4]:
			t.call("cyl", Vector3(tw.x + sx, gy(w, tw.x, tw.y) - 0.5, tw.y + sz), 0.16, 8.0, wood)
	t.call("box", Vector3(tw.x, gy(w, tw.x, tw.y) + 7.2, tw.y), Vector3(4.0, 0.25, 4.0), wood)
	t.call("_pyramid", Vector3(tw.x, gy(w, tw.x, tw.y) + 9.6, tw.y), Basis(), Vector3(4.8, 1.8, 4.8), Color(0.76, 0.62, 0.34))
	for sx in [-1.7, 1.7]:
		for sz in [-1.7, 1.7]:
			t.call("cyl", Vector3(tw.x + sx, gy(w, tw.x, tw.y) + 7.3, tw.y + sz), 0.09, 2.4, wood)
	# lengkung koral raksasa
	_done(w, t)
	arch(w, h.x + 60.0, h.z + 40.0, 0.6, 9.0, 11.0, 3.0)
	arch(w, h.x - 80.0, h.z - 50.0, 1.8, 10.0, 12.0, 3.2)
	_wreck_ship(w, t, Vector2(h.x + 78.0, h.z - 6.0), 0.8, 1.0, Vector2(0.35, 0.10), 0.4)

static func _torii(w: Node3D, t: RefCounted, p: Vector2, rot: float) -> void:
	var red := Color(0.78, 0.20, 0.14)
	var b := Basis(Vector3.UP, rot)
	var o := Vector3(p.x, gy(w, p.x, p.y) - 0.3, p.y)
	t.set("skin", "plain")
	for s in [-1.0, 1.0]:
		var q: Vector3 = o + b * Vector3(s * 2.6, 0, 0)
		t.call("cyl", q, 0.28, 6.2, red)
		t.call("cyl", q, 0.40, 0.6, Color(0.16, 0.15, 0.16))
	t.call("box", o + Vector3(0, 4.8, 0), Vector3(6.2, 0.35, 0.4), red, rot)
	t.call("box", o + Vector3(0, 6.1, 0), Vector3(8.0, 0.45, 0.6), red, rot)
	t.call("box", o + Vector3(0, 6.55, 0), Vector3(8.6, 0.25, 0.9), Color(0.16, 0.15, 0.16), rot)
	t.set("skin", "")

static func _lagoon(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	_wet_pads(w, 150, 0.8, 3.2, true)
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	# kuil air bertingkat di utara
	var c := Vector2((0.64 - 0.5) * W, (0.20 - 0.5) * H - 26.0)
	c.y = maxf(c.y, -H * 0.5 + 30.0)
	var y := gy(w, c.x, c.y) - 0.8
	var stone := Color(0.72, 0.74, 0.70)
	var red := Color(0.74, 0.22, 0.16)
	var tile := Color(0.16, 0.34, 0.36)
	t.call("box", Vector3(c.x, y, c.y), Vector3(26, 2.2, 20), stone)
	for lv in 3:
		var s := 1.0 - lv * 0.24
		var yy := y + 2.2 + lv * 5.6
		t.set("skin", "plain")
		t.call("box", Vector3(c.x, yy, c.y), Vector3(13.0 * s, 4.4, 9.5 * s), Color(0.94, 0.90, 0.80))
		for i in 5:
			for sz in [-1.0, 1.0]:
				t.call("cyl", Vector3(c.x + (i - 2) * 4.0 * s, yy, c.y + sz * 6.6 * s), 0.30, 4.4, red)
		t.set("skin", "")
		t.call("_pyramid", Vector3(c.x, yy + 4.4, c.y), Basis(), Vector3(22.0 * s, 3.4, 17.5 * s), tile)
	t.call("cyl", Vector3(c.x, y + 21.0, c.y), 0.16, 4.2, Color(0.95, 0.78, 0.3), 0.6)
	for i in 3:
		_torii(w, t, Vector2(c.x, c.y + 17.0 + i * 7.0), 0.0)
	_torii(w, t, Vector2(h.x - 14.0, h.z - 10.0), 0.9)
	# rumpun bambu
	var bc := CylinderMesh.new()
	bc.top_radius = 0.07; bc.bottom_radius = 0.10; bc.height = 1.0; bc.radial_segments = 7; bc.rings = 1
	bc.material = _mat(Color(0.42, 0.62, 0.24), 0.0, 0.45)
	var lf := SphereMesh.new()
	lf.radius = 0.5; lf.height = 1.0; lf.radial_segments = 5; lf.rings = 3
	lf.material = _mat(Color(0.38, 0.66, 0.22), 0.0, 0.7)
	var stems := []
	var leaves := []
	for p in spots(w, 26, 2.4):
		for i in rng.randi_range(9, 16):
			var q: Vector2 = p + Vector2(rng.randf_range(-2.2, 2.2), rng.randf_range(-2.2, 2.2))
			var hh := rng.randf_range(7.0, 12.0)
			var lean := Basis(Vector3(rng.randf_range(-1, 1), 0, rng.randf_range(-1, 1)).normalized(), rng.randf_range(0.02, 0.14))
			var o := Vector3(q.x, gy(w, q.x, q.y) - 0.2, q.y)
			stems.append(Transform3D(lean * Basis().scaled(Vector3(1.2, hh, 1.2)), o + lean * Vector3(0, hh * 0.5, 0)))
			for k in 9:
				var a := rng.randf() * TAU
				leaves.append(Transform3D(Basis(Vector3.UP, a) * Basis(Vector3.RIGHT, 1.9 + rng.randf() * 0.5) * Basis().scaled(Vector3(0.14, 1.1, 0.03)), o + lean * Vector3(cos(a) * 0.5, hh * rng.randf_range(0.5, 1.0), sin(a) * 0.5)))
		w.call("add_solid", [p, 2.0])
	many(w, bc, stems)
	many(w, lf, leaves, false, 120.0)
	lanterns(w, t, roadside(w, 24.0, 4.6), Color(1.0, 0.62, 0.35), Color(0.30, 0.20, 0.16))
	_done(w, t)

static func _mangrove(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	# akar tunjang: lengkung akar mengelilingi batang
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for i in 9:
		var a := i * TAU / 9.0 + (i % 3) * 0.15
		var d := Vector3(cos(a), 0, sin(a))
		var p0 := Vector3(0, 2.1 - (i % 3) * 0.3, 0)
		var prev := p0
		for k in range(1, 6):
			var u := k / 5.0
			var q := p0.lerp(d * (1.8 + (i % 3) * 0.35), u) + Vector3(0, sin(u * PI) * 0.7 - u * 0.25, 0)
			_tube(st, prev, q, 0.17 - u * 0.07, 0.15 - u * 0.07)
			prev = q
	var rm := st.commit()
	var bark := _mat(Color(0.34, 0.26, 0.19), 0.0, 0.95)
	bark.albedo_texture = Surf.tex("bark_c")
	rm.surface_set_material(0, bark)
	var tr := []
	var rt := []
	for p in spots(w, 46, 3.0, 20.0):
		var s := rng.randf_range(1.1, 1.8)
		tr.append(w.call("_xf", p.x, p.y, s, rng.randf() * TAU, -1.3 * s))
		rt.append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3.ONE * s), Vector3(p.x, gy(w, p.x, p.y) - 0.1, p.y)))
		w.call("add_solid", [p, 1.5 * s])
	Trees.multi(w, "willow", tr, int(w.get("quality")) >= 1)
	many(w, rm, rt)
	_wet_pads(w, 90, 0.6, 1.5, false)
	kelp(w, 20, 0.8, 1.6)
	var t := _town(w)
	var wood := Color(0.36, 0.28, 0.20)
	# titian dan rumah panggung pencari kepiting
	for q in [Vector2(h.x - 26.0, h.z + 14.0), Vector2(h.x + 28.0, h.z + 12.0)]:
		var y := gy(w, q.x, q.y)
		for sx in [-2.2, 2.2]:
			for sz in [-1.8, 1.8]:
				t.call("cyl", Vector3(q.x + sx, y - 0.5, q.y + sz), 0.16, 3.0, wood)
		t.set("skin", "woodv")
		t.call("box", Vector3(q.x, y + 2.3, q.y), Vector3(5.6, 2.8, 4.8), wood.lightened(0.1))
		t.set("skin", "")
		t.call("gable", Vector3(q.x, y + 5.1, q.y), Basis(), 5.6, 4.8, 2.3, wood.lightened(0.1), Color(0.34, 0.36, 0.22), wood)
		t.call("box", Vector3(q.x + 1.4, y + 3.3, q.y + 2.45), Vector3(0.8, 0.8, 0.1), Color(1.0, 0.75, 0.35), 0.0, 1.6)
		w.call("add_solid", [q, 3.3])
	lanterns(w, t, roadside(w, 24.0, 4.6), Color(0.55, 1.0, 0.85), wood)
	_done(w, t)
	shrooms(w, 20, Color(0.35, 0.95, 0.75), 1.0, 0.4, 1.1, 3)

static func _wreck(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var at := [[0.30, 0.62, 0.5, 1.7, Vector2(0.45, 0.08), 1.2], [0.78, 0.60, 2.2, 1.5, Vector2(-0.5, 0.15), 0.8], [0.30, 0.40, 1.3, 1.4, Vector2(0.28, -0.12), 0.7], [0.46, 0.84, 2.8, 1.3, Vector2(-0.35, 0.05), 0.6],
		[0.86, 0.34, 0.2, 1.8, Vector2(0.30, 0.10), 1.0], [0.62, 0.82, 1.0, 1.1, Vector2(0.7, 0.0), 0.4]]
	for q in at:
		_wreck_ship(w, t, Vector2((q[0] - 0.5) * W, (q[1] - 0.5) * H), q[2], q[3], q[4], q[5])
	# rusuk kapal yang tersisa, peti harta, dan jangkar
	var wood := Color(0.40, 0.31, 0.23)
	for p in spots(w, 8, 5.0):
		var rot := rng.randf() * TAU
		var b := Basis(Vector3.UP, rot)
		var o := Vector3(p.x, gy(w, p.x, p.y), p.y)
		for i in 7:
			var z := (i - 3) * 1.5
			var r := 2.4 * (1.0 - pow(absf(i - 3) / 4.2, 2.0))
			for s in [-1.0, 1.0]:
				var prev: Vector3 = o + b * Vector3(0, -0.2, z)
				for k in range(1, 5):
					var a := k / 4.0 * 1.45
					var e: Vector3 = o + b * Vector3(s * sin(a) * r, (1.0 - cos(a)) * r * 1.5 - 0.2, z)
					t.call("rope", prev, e, 0.13, wood)
					prev = e
		w.call("add_solid", [p, 1.2, Vector2(0.5, 5.0), rot])
	var gold := Color(1.0, 0.80, 0.28)
	for p in spots(w, 14, 1.4):
		var rot := rng.randf() * TAU
		var y := gy(w, p.x, p.y)
		t.call("box", Vector3(p.x, y - 0.1, p.y), Vector3(1.3, 0.8, 0.8), Color(0.46, 0.28, 0.16), rot)
		t.set("skin", "plain")
		t.call("box", Vector3(p.x, y + 0.65, p.y), Vector3(1.15, 0.12, 0.66), gold, rot, 0.5)
		t.set("skin", "")
	lanterns(w, t, roadside(w, 30.0, 4.8), Color(0.55, 0.95, 1.0), wood)
	_done(w, t)
	corals(w, spots(w, 24, 1.2), 0.5, 1.3)
	kelp(w, 14, 0.8, 1.8)

static func _pearl(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	clams(w, spots(w, 26, 3.0), 1.4, 4.2)
	corals(w, spots(w, 95, 1.4), 1.0, 3.8)
	kelp(w, 60, 3.0, 8.5)
	# menara koral bertumpuk
	var by := {"rock_a": [], "rock_b": [], "rock_c": []}
	for p in spots(w, 10, 4.0):
		var s := rng.randf_range(2.0, 3.4)
		var y := gy(w, p.x, p.y) - 0.5
		for i in 5:
			var sc := s * (1.0 - i * 0.13)
			by[["rock_a", "rock_b", "rock_c"][i % 3]].append(Transform3D(Basis(Vector3.UP, rng.randf() * TAU) * Basis().scaled(Vector3(sc, sc * 1.1, sc)), Vector3(p.x + rng.randf_range(-0.3, 0.3) * s, y, p.y)))
			y += sc * 0.95
		w.call("add_solid", [p, s])
	w.call("_place_rocks", by)
	# rusuk paus raksasa dekat alun-alun
	var t := _town(w)
	var bone := Color(0.93, 0.89, 0.82)
	t.set("skin", "plain")
	var c := Vector2(h.x - 34.0, h.z + 26.0)
	for i in 9:
		var z := (i - 4) * 3.4
		var r := 6.2 * (1.0 - pow(absf(i - 4) / 6.0, 2.0))
		for s in [-1.0, 1.0]:
			var prev := Vector3(c.x + s * r * 0.75, gy(w, c.x, c.y + z) - 0.6, c.y + z)
			for k in range(1, 7):
				var a := k / 6.0
				var e := Vector3(c.x + s * r * (0.75 + sin(a * PI) * 0.35 - a * 0.75), gy(w, c.x, c.y + z) - 0.6 + a * r * 1.35, c.y + z)
				t.call("rope", prev, e, 0.32 - a * 0.12, bone)
				prev = e
	t.set("skin", "")
	_done(w, t)

static func _storm(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var dark := Color(0.26, 0.28, 0.33)
	var metal := Color(0.72, 0.56, 0.28)
	var arc := Color(0.55, 0.82, 1.0)
	var rods := []
	# menara penangkal petir
	for q in [Vector2(0.74, 0.50), Vector2(0.62, 0.76), Vector2(0.30, 0.52), Vector2(0.52, 0.22)]:
		var a := rng.randf() * TAU
		var c := Vector2((q.x - 0.5) * W, (q.y - 0.5) * H) + Vector2(cos(a), sin(a)) * 24.0
		var y := gy(w, c.x, c.y) - 1.0
		t.call("cyl", Vector3(c.x, y, c.y), 3.2, 12.0, dark)
		t.call("cyl", Vector3(c.x, y + 12.0, c.y), 3.7, 0.9, dark.lightened(0.1))
		t.call("cyl", Vector3(c.x, y + 12.9, c.y), 2.1, 6.0, dark)
		t.set("skin", "plain")
		for i in 4:
			t.call("cyl", Vector3(c.x, y + 19.0 + i * 1.3, c.y), 1.5 - i * 0.28, 0.35, metal)
		t.call("cyl", Vector3(c.x, y + 18.9, c.y), 0.14, 9.0, metal)
		t.call("sph", Vector3(c.x, y + 28.4, c.y), Vector3(0.7, 0.7, 0.7), arc, 2.6)
		for i in 3:
			t.call("box", Vector3(c.x, y + 3.0 + i * 3.2, c.y + 3.15), Vector3(0.7, 1.6, 0.2), arc, 0.0, 1.8)
		t.set("skin", "")
		rods.append(Vector3(c.x, y + 28.4, c.y))
		_light(w, Vector3(c.x, y + 26.0, c.y), arc, 2.2, 22.0)
	lanterns(w, t, roadside(w, 26.0, 4.8), arc, Color(0.24, 0.24, 0.28))
	_done(w, t)
	w.set_meta("rods", rods)
	crystals(w, spots(w, 18, 1.8), Color(0.50, 0.78, 1.0), 0.8, 0.8, 2.4, 4)

## Kilat Tebing Badai: menyambar menara penangkal petir atau tebing, langit menyala sesaat.
static func storm_tick(w: Node3D, delta: float) -> void:
	var left: float = float(w.get_meta("bolt_in", 3.0)) - delta
	var fl := maxf(0.0, float(w.get_meta("bolt_f", 0.0)) - delta * 4.0)
	w.set_meta("bolt_f", fl)
	var sun: DirectionalLight3D = w.get_meta("sun_l") if w.has_meta("sun_l") else null
	if sun:
		sun.light_energy = 0.8 + fl * 2.6
	if left > 0.0:
		w.set_meta("bolt_in", left)
		return
	w.set_meta("bolt_in", randf_range(2.5, 7.0))
	w.set_meta("bolt_f", 1.0)
	var cam := w.get_viewport().get_camera_3d()
	if cam == null:
		return
	var rods: Array = w.get_meta("rods", [])
	var at: Vector3
	if not rods.is_empty() and randf() < 0.6:
		at = rods[randi() % rods.size()]
	else:
		var a := randf() * TAU
		at = cam.global_position + Vector3(cos(a), 0, sin(a)) * randf_range(60.0, 130.0)
		at.y = gy(w, at.x, at.z)
	var im := ImmediateMesh.new()
	im.surface_begin(Mesh.PRIMITIVE_TRIANGLES)
	var side := (cam.global_transform.basis.x).normalized()
	var p := at
	for i in 14:
		var q := p + Vector3(randf_range(-3.5, 3.5), 8.0, randf_range(-3.5, 3.5))
		var th := 0.35 + i * 0.03
		for v in [p - side * th, p + side * th, q + side * th, p - side * th, q + side * th, q - side * th]:
			im.surface_add_vertex(v)
		p = q
	im.surface_end()
	var mi := MeshInstance3D.new()
	mi.mesh = im
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	m.disable_fog = true
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.albedo_color = Color(1.6, 1.9, 2.6)
	mi.material_override = m
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	w.add_child(mi)
	var tw := mi.create_tween()
	tw.tween_property(m, "albedo_color:a", 0.0, 0.35)
	tw.tween_callback(mi.queue_free)

# --- Floor 5: abu, belerang, lahar, dan candi

const VOLCANO_SHADER := """
shader_type spatial;
render_mode cull_disabled, fog_disabled;
uniform sampler2D noise_tex : repeat_enable, filter_linear_mipmap;
uniform vec3 haze : source_color = vec3(0.6);
uniform float haze_k = 0.45;
varying vec2 q;
void vertex() { q = UV; }
void fragment() {
	float n = texture(noise_tex, vec2(q.x * 7.0, q.y * 0.55)).r;
	float m = texture(noise_tex, vec2(q.x * 19.0, q.y * 1.7)).r;
	vec3 rock = mix(vec3(0.09, 0.08, 0.085), vec3(0.27, 0.24, 0.24), m) * (0.55 + 0.65 * n);
	float flow = smoothstep(0.64, 0.72, texture(noise_tex, vec2(q.x * 5.0, q.y * 0.22 - TIME * 0.006)).r) * smoothstep(0.98, 0.25, q.y);
	float rim = smoothstep(0.10, 0.0, abs(q.y - 0.02));
	float heat = clamp(flow + rim * 0.9, 0.0, 1.0);
	float hz = mix(haze_k * 0.5, 1.0, smoothstep(0.12, 0.62, q.y));
	EMISSION = mix(vec3(1.0, 0.20, 0.03), vec3(1.0, 0.62, 0.16), m) * heat * 1.5 * (1.0 - hz * 0.7);
	ALBEDO = mix(rock, vec3(0.0), hz) * (1.0 - heat);
	EMISSION += haze * hz * (1.0 - heat) * 0.9;
	ROUGHNESS = 1.0;
	SPECULAR = 0.0;
}
"""

## Gunung Tambora di kejauhan: kerucut terpancung beralur, sungai lahar menyala, dan kepulan asap.
static func volcano(w: Node3D, c: Vector2, r: float, h: float, haze: Color, haze_k := 0.45) -> void:
	var nz := FastNoiseLite.new()
	nz.seed = 1815
	nz.frequency = 0.9
	var na := 72
	var nr := 16
	var st := SurfaceTool.new()
	st.begin(Mesh.PRIMITIVE_TRIANGLES)
	for j in nr + 1:
		var u := float(j) / nr
		for i in na + 1:
			var a := TAU * i / na
			var g := nz.get_noise_2d(cos(a) * 4.0, sin(a) * 4.0) * 0.6 + nz.get_noise_2d(cos(a) * 11.0 + 9.0, sin(a) * 11.0) * 0.4
			var rr := lerpf(0.17, 1.0, pow(u, 1.25)) * r * (1.0 + g * 0.16 * smoothstep(0.0, 0.5, u))
			var y := h * (1.0 - pow(u, 0.72)) + g * h * 0.05 * (1.0 - u) - 34.0 * u
			st.set_uv(Vector2(float(i) / na, u))
			st.add_vertex(Vector3(c.x + cos(a) * rr, y, c.y + sin(a) * rr))
	for j in nr:
		for i in na:
			var k := j * (na + 1) + i
			for v in [k, k + 1, k + na + 1, k + 1, k + na + 2, k + na + 1]:
				st.add_index(v)
	st.generate_normals()
	var mi := MeshInstance3D.new()
	mi.name = "Volcano"
	mi.set_meta("solid", true)
	mi.mesh = st.commit()
	var sh := Shader.new()
	sh.code = VOLCANO_SHADER
	var m := ShaderMaterial.new()
	m.shader = sh
	m.set_shader_parameter("noise_tex", w.call("_noise_texture", 0.03, 11))
	m.set_shader_parameter("haze", haze)
	m.set_shader_parameter("haze_k", haze_k)
	mi.material_override = m
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	w.add_child(mi)
	_plume(w, Vector3(c.x, h - 4.0, c.y), r * 0.30, Color(0.20, 0.18, 0.19).lerp(haze, 0.25), 26)

## Kepulan asap lembut (papan menghadap kamera).
static func _plume(w: Node3D, at: Vector3, size: float, c: Color, n: int) -> void:
	if int(w.get("quality")) < 1:
		n = n / 2
	var p := CPUParticles3D.new()
	p.amount = maxi(n, 4)
	p.lifetime = 16.0 if size > 10.0 else 5.0
	p.preprocess = p.lifetime
	p.emission_shape = CPUParticles3D.EMISSION_SHAPE_SPHERE
	p.emission_sphere_radius = size * 0.35
	p.direction = Vector3(0.25, 1, 0)
	p.spread = 9.0
	p.initial_velocity_min = size * 0.16 if size > 10.0 else 0.9
	p.initial_velocity_max = size * 0.24 if size > 10.0 else 1.6
	p.gravity = Vector3(size * 0.012, 0, 0)
	p.scale_amount_min = 0.8
	p.scale_amount_max = 1.5
	var cu := Curve.new()
	cu.add_point(Vector2(0, 0.35))
	cu.add_point(Vector2(1, 1.0))
	p.scale_amount_curve = cu
	var g := Gradient.new()
	g.set_color(0, Color(c.r, c.g, c.b, 0.0))
	g.set_color(1, Color(c.r, c.g, c.b, 0.0))
	g.add_point(0.12, Color(c.r, c.g, c.b, 0.75))
	g.add_point(0.6, Color(c.r, c.g, c.b, 0.5))
	p.color_ramp = g
	var q := QuadMesh.new()
	q.size = Vector2(size, size) * 1.6
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.billboard_mode = BaseMaterial3D.BILLBOARD_PARTICLES
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.vertex_color_use_as_albedo = true
	m.disable_fog = true
	var gt := GradientTexture2D.new()
	gt.fill = GradientTexture2D.FILL_RADIAL
	gt.fill_from = Vector2(0.5, 0.5)
	gt.fill_to = Vector2(1.0, 0.5)
	gt.width = 64
	gt.height = 64
	var gr := Gradient.new()
	gr.set_color(0, Color(1, 1, 1, 1))
	gr.set_color(1, Color(1, 1, 1, 0))
	gt.gradient = gr
	m.albedo_texture = gt
	q.material = m
	p.mesh = q
	p.position = at
	p.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	w.add_child(p)

static func _far_volcano(w: Node3D, k := 0.45) -> void:
	var pal := palette(str(w.get("area")["biome"]))
	volcano(w, Vector2(-40.0, -float(w.get("H")) * 0.5 - 215.0), 215.0, 185.0, pal["fog"], k)

## Tiang basal bersegi enam yang berjajar rapat.
static func basalt(w: Node3D, pts: Array, s0: float, s1: float, c: Color) -> void:
	var rng: RandomNumberGenerator = w.get("rng")
	var cm := CylinderMesh.new()
	cm.top_radius = 0.56
	cm.bottom_radius = 0.58
	cm.height = 1.0
	cm.radial_segments = 6
	cm.rings = 1
	cm.material = Surf.mat("rock", c)
	var xfs := []
	for p in pts:
		var s := rng.randf_range(s0, s1)
		var rows := 2 if s < 2.5 else 3
		for i in range(-rows, rows + 1):
			for k in range(-rows, rows + 1):
				if absi(i + k) > rows:
					continue
				var o := Vector2(i + k * 0.5, k * 0.866)
				var d := o.length() / (rows + 0.6)
				var hh := s * (2.6 * (1.0 - d * d * 0.75) + rng.randf_range(-0.35, 0.35))
				var q: Vector2 = p + o
				xfs.append(Transform3D(Basis().scaled(Vector3(1, hh + 1.0, 1)), Vector3(q.x, gy(w, q.x, q.y) + (hh + 1.0) * 0.5 - 1.0, q.y)))
		w.call("add_solid", [p, rows + 0.7])
	many(w, cm, xfs)

## Arca dwarapala diam sebagai hiasan (kulit batu yang sama dengan monsternya).
static func arca(w: Node3D, x: float, z: float, rot: float, h: float) -> void:
	if not MobRig.has("dwarapala"):
		return
	var r: Node3D = MobRig.build("dwarapala", h)
	r.position = Vector3(x, gy(w, x, z) + 0.7, z)
	r.rotation.y = rot
	w.add_child(r)
	r.set_meta("solid", true)
	w.call("add_solid", [Vector2(x, z), h * 0.42])

static func _arca_base(w: Node3D, t: RefCounted, x: float, z: float, rot: float, h: float) -> void:
	t.set("skin", "ashlar")
	t.call("box", Vector3(x, gy(w, x, z) - 0.4, z), Vector3(h * 0.72, 1.12, h * 0.66), Nusa.ANDESITE.lightened(0.08), rot)
	t.set("skin", "")
	arca(w, x, z, rot, h)

static func _ashland(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var ash := Color(0.52, 0.49, 0.47)
	for p in spots(w, 42, 4.2):
		Nusa.buried(t, p.x, p.y, rng.randf() * TAU, rng.randi() % 2, ash)
	Nusa.bentar(t, h.x, h.z + 30.0, 0.0, 0.9, Nusa.BRICK.darkened(0.2), 9.0)
	for q in [Vector2(h.x + 24, h.z + 14), Vector2(h.x - 24, h.z + 12)]:
		Nusa.house(t, q.x, q.y, atan2(h.x - q.x, h.z - q.y), 2, true, rng)
	for i in 6:
		var a := i * TAU / 6.0 + 0.5
		Nusa.umbul(t, h.x + cos(a) * 17.0, h.z + sin(a) * 17.0, Color(0.70, 0.16, 0.12))
	lanterns(w, t, roadside(w, 28.0, 4.8), Color(1.0, 0.55, 0.22), Color(0.24, 0.19, 0.17))
	_done(w, t)
	crystals(w, spots(w, 12, 1.6), Color(1.0, 0.36, 0.10), 0.6, 0.4, 1.0, 3)
	_far_volcano(w)

static func _sulfur(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	crystals(w, spots(w, 46, 1.8), Color(1.0, 0.90, 0.20), 0.25, 0.5, 2.2, 3)
	var t := _town(w)
	var yel := Color(0.96, 0.86, 0.24)
	# gundukan belerang, pipa keramik, dan pikulan penambang
	t.set("skin", "plain")
	for p in spots(w, 30, 1.8):
		var y := gy(w, p.x, p.y)
		for i in 4:
			var a := rng.randf() * TAU
			var s := rng.randf_range(0.6, 1.5)
			t.call("sph", Vector3(p.x + cos(a) * 0.9, y - 0.1, p.y + sin(a) * 0.9), Vector3(s, s * 0.45, s), yel.darkened(rng.randf() * 0.2))
	var bamboo := Color(0.74, 0.62, 0.34)
	for p in spots(w, 9, 2.0):
		var y := gy(w, p.x, p.y)
		var rot := rng.randf() * TAU
		var d := Vector3(cos(rot), 0, -sin(rot))
		for s in [-1.0, 1.0]:
			var q: Vector3 = Vector3(p.x, y, p.y) + d * s * 1.0
			t.call("cyl", q, 0.42, 0.62, bamboo)
			t.call("sph", q + Vector3(0, 0.66, 0), Vector3(0.40, 0.30, 0.40), yel)
			t.call("rope", q + Vector3(0, 0.6, 0), q + Vector3(0, 1.25, 0) - d * s * 0.1, 0.03, bamboo)
		t.call("rope", Vector3(p.x, y + 1.3, p.y) - d * 1.3, Vector3(p.x, y + 1.3, p.y) + d * 1.3, 0.05, bamboo.darkened(0.15))
	t.set("skin", "")
	Nusa.pendopo(t, h.x + 24.0, h.z + 10.0, -PI * 0.5, 13.0, 10.0, Nusa.THATCH.darkened(0.1))
	Nusa.house(t, h.x - 24.0, h.z + 12.0, PI * 0.5, 2, false, rng)
	lanterns(w, t, roadside(w, 26.0, 4.8), Color(0.45, 0.75, 1.0), bamboo.darkened(0.3))
	_done(w, t)
	var k := 0
	for p in spots(w, 11, 2.0):
		_plume(w, Vector3(p.x, gy(w, p.x, p.y) + 0.2, p.y), 2.2, Color(0.98, 0.96, 0.70), 10)
		if k < 4 and int(w.get("quality")) >= 1:
			_light(w, Vector3(p.x, gy(w, p.x, p.y) + 1.0, p.y), Color(0.35, 0.6, 1.0), 1.8, 8.0)
		k += 1
	_far_volcano(w, 0.55)

static func _buried(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	var ash := Color(0.55, 0.50, 0.46)
	for p in spots(w, 38, 4.2):
		Nusa.buried(t, p.x, p.y, rng.randf() * TAU, 0 if rng.randf() < 0.6 else 1, ash)
	# rumah yang sudah tergali di sekeliling alun-alun
	for i in 5:
		var a := 0.6 + i * TAU / 5.0
		var q := Vector2(h.x + cos(a) * 30.0, h.z + sin(a) * 30.0)
		if w.call("_free_spot", q.x, q.y, 5.0):
			Nusa.house(t, q.x, q.y, atan2(h.x - q.x, h.z - q.y), i % 3, i % 2 == 0, rng)
	# balai runtuh: umpak dan tiang patah
	var b := Vector2((0.30 - 0.5) * W, (0.60 - 0.5) * H)
	for i in 5:
		for k in 4:
			var q := b + Vector2((i - 2) * 6.0, (k - 1.5) * 6.0)
			var y := gy(w, q.x, q.y)
			t.set("skin", "ashlar")
			t.call("box", Vector3(q.x, y - 0.2, q.y), Vector3(1.2, 0.8, 1.2), Nusa.ANDESITE, 0.0)
			t.set("skin", "woodv")
			if (i * 3 + k) % 4 != 0:
				t.call("box", Vector3(q.x, y + 0.6, q.y), Vector3(0.45, 1.0 + ((i * 7 + k * 5) % 5) * 0.8, 0.45), Color(0.20, 0.15, 0.12), 0.0)
			t.set("skin", "")
	# makam: nisan berukir di utara
	var m := Vector2((0.62 - 0.5) * W, (0.24 - 0.5) * H)
	for i in 6:
		for k in 4:
			var q := m + Vector2((i - 2.5) * 4.6, (k - 1.5) * 5.4) + Vector2(rng.randf_range(-0.5, 0.5), rng.randf_range(-0.5, 0.5))
			var y := gy(w, q.x, q.y)
			t.set("skin", "ashlar")
			t.call("box", Vector3(q.x, y - 0.2, q.y), Vector3(1.1, 0.5, 2.3), Nusa.ANDESITE.lightened(0.06), 0.0)
			for s in [-1.0, 1.0]:
				t.call("box", Vector3(q.x, y + 0.2, q.y + s * 0.95), Vector3(0.5, 0.9, 0.18), Nusa.ANDESITE.lightened(0.14), 0.0)
			t.set("skin", "plain")
			for s in [-1.0, 1.0]:
				t.call("sph", Vector3(q.x, y + 1.12, q.y + s * 0.95), Vector3(0.25, 0.26, 0.10), Nusa.ANDESITE.lightened(0.14))
			t.set("skin", "")
	Nusa.bentar(t, m.x, m.y + 17.0, 0.0, 0.6, Nusa.BRICK.darkened(0.15), 7.0)
	# sumur tua dan perancah bambu penggali
	var bamboo := Color(0.72, 0.60, 0.34)
	for p in spots(w, 8, 2.6):
		var y := gy(w, p.x, p.y)
		t.set("skin", "plain")
		for sx in [-1.0, 1.0]:
			for sz in [-1.0, 1.0]:
				t.call("cyl", Vector3(p.x + sx * 1.5, y - 0.2, p.y + sz * 1.1), 0.07, 4.2, bamboo)
		for k in 2:
			for s in [-1.0, 1.0]:
				t.call("box", Vector3(p.x, y + 1.8 + k * 1.9, p.y + s * 1.1), Vector3(3.6, 0.1, 0.1), bamboo)
				t.call("box", Vector3(p.x + s * 1.5, y + 1.8 + k * 1.9, p.y), Vector3(0.1, 0.1, 2.8), bamboo)
		t.call("box", Vector3(p.x, y + 1.88, p.y), Vector3(3.2, 0.08, 2.2), bamboo.darkened(0.2))
		t.set("skin", "")
	for p in spots(w, 5, 2.0):
		var y := gy(w, p.x, p.y)
		t.set("skin", "ashlar")
		t.call("cyl", Vector3(p.x, y - 0.3, p.y), 1.2, 1.2, Nusa.ANDESITE)
		t.set("skin", "plain")
		t.call("cyl", Vector3(p.x, y + 0.86, p.y), 0.92, 0.06, Color(0.20, 0.55, 0.95), 1.6)
		t.set("skin", "")
	lanterns(w, t, roadside(w, 24.0, 4.8), Color(1.0, 0.62, 0.30), Color(0.26, 0.20, 0.16))
	_done(w, t)
	_far_volcano(w, 0.55)

static func _lava(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	basalt(w, spots(w, 44, 4.2), 1.2, 4.2, Color(0.32, 0.30, 0.32))
	crystals(w, spots(w, 16, 1.8), Color(0.34, 0.26, 0.44), 0.0, 0.8, 2.6, 0)
	crystals(w, spots(w, 20, 1.6), Color(1.0, 0.34, 0.08), 0.9, 0.5, 1.4, 4)
	var pond: Dictionary = w.get("pond")
	var c: Vector2 = pond["c"]
	for i in 4:
		var a := i * TAU / 4.0 + 0.4
		_light(w, Vector3(c.x + cos(a) * float(pond["rx"]) * 0.6, float(w.get("water_level")) + 3.0, c.y + sin(a) * float(pond["rz"]) * 0.6), Color(1.0, 0.42, 0.14), 3.0, 26.0)
	var t := _town(w)
	Nusa.bentar(t, h.x, h.z + 28.0, 0.0, 0.85, Color(0.34, 0.24, 0.22), 9.0)
	for q in [Vector2(h.x - 20, h.z - 8), Vector2(h.x + 20, h.z - 8), Vector2(h.x - 20, h.z + 12), Vector2(h.x + 20, h.z + 12)]:
		Nusa.obor(t, q.x, q.y, true)
	lanterns(w, t, roadside(w, 28.0, 5.0), Color(1.0, 0.45, 0.16), Color(0.18, 0.15, 0.15))
	_done(w, t)
	for p in spots(w, 7, 2.0):
		_plume(w, Vector3(p.x, gy(w, p.x, p.y) + 0.2, p.y), 2.4, Color(0.34, 0.30, 0.30), 9)
	_far_volcano(w, 0.25)

static func _temples(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	# candi induk di ujung utara pelataran agung
	var c := Vector2((0.36 - 0.5) * W, (0.24 - 0.5) * H - 26.0)
	c.y = maxf(c.y, -H * 0.5 + 28.0)
	Nusa.candi(t, c.x, c.y, 19.0, 0.0, Nusa.ANDESITE, 6)
	for s in [-1.0, 1.0]:
		Nusa.candi(t, c.x + s * 24.0, c.y + 4.0, 11.0, 0.0, Nusa.ANDESITE.lightened(0.04), 5)
		_arca_base(w, t, c.x + s * 7.5, c.y + 21.0, 0.0, 3.4)
	# ratusan candi perwara: berbaris di lahan yang kosong
	var n := 0
	var gx := int(W / 13.0)
	var gz := int(H / 13.0)
	for i in gx:
		for k in gz:
			if n >= 120:
				break
			var p := Vector2(-W * 0.5 + 24.0 + i * 13.0, -H * 0.5 + 24.0 + k * 13.0)
			if absf(p.x) > W * 0.5 - 20.0 or absf(p.y) > H * 0.5 - 20.0 or not w.call("_free_spot", p.x, p.y, 3.4) or rng.randf() < 0.45:
				continue
			if p.distance_to(c) < 34.0:
				continue
			if (i + k) % 5 == 0:
				Nusa.stupa(t, p.x, p.y, rng.randf_range(1.5, 2.3))
			else:
				Nusa.candi(t, p.x, p.y, rng.randf_range(4.2, 6.0), PI * 0.5 * (rng.randi() % 4), Nusa.ANDESITE.lightened(rng.randf() * 0.1), 3)
			n += 1
	Nusa.bentar(t, h.x, h.z + 30.0, 0.0, 1.0, Color(0.52, 0.48, 0.46), 9.0)
	for s in [-1.0, 1.0]:
		_arca_base(w, t, h.x + s * 9.0, h.z + 34.5, 0.0, 3.0)
	lanterns(w, t, roadside(w, 22.0, 4.8), Color(1.0, 0.66, 0.30), Color(0.30, 0.26, 0.24))
	_done(w, t)
	_far_volcano(w, 0.6)

static func _caldera(w: Node3D, rng: RandomNumberGenerator, h: Vector3) -> void:
	basalt(w, spots(w, 26, 4.2), 1.6, 4.8, Color(0.26, 0.23, 0.25))
	crystals(w, spots(w, 34, 1.8), Color(1.0, 0.30, 0.07), 1.0, 0.6, 2.4, 5)
	crystals(w, spots(w, 16, 2.0), Color(0.30, 0.22, 0.36), 0.0, 1.2, 3.4, 0)
	var pond: Dictionary = w.get("pond")
	var c: Vector2 = pond["c"]
	for i in 4:
		var a := i * TAU / 4.0 + 0.4
		_light(w, Vector3(c.x + cos(a) * float(pond["rx"]) * 0.6, float(w.get("water_level")) + 3.0, c.y + sin(a) * float(pond["rz"]) * 0.6), Color(1.0, 0.38, 0.12), 3.0, 26.0)
	var t := _town(w)
	var W: float = w.get("W")
	var H: float = w.get("H")
	# perkemahan pasukan abu: gapura gelap, panji, dan takhta senapati
	Nusa.bentar(t, h.x, h.z + 28.0, 0.0, 1.1, Color(0.24, 0.17, 0.17), 9.0)
	var b := Vector2((0.80 - 0.5) * W, (0.18 - 0.5) * H)
	for i in 8:
		var a := i * TAU / 8.0
		var q := b + Vector2(cos(a), sin(a)) * 17.0
		Nusa.umbul(t, q.x, q.y, Color(0.60, 0.08, 0.06), 8.0)
	for q in [Vector2(h.x - 20, h.z - 8), Vector2(h.x + 20, h.z - 8), Vector2(h.x - 20, h.z + 12), Vector2(h.x + 20, h.z + 12)]:
		Nusa.obor(t, q.x, q.y, true)
	lanterns(w, t, roadside(w, 28.0, 5.0), Color(1.0, 0.36, 0.12), Color(0.16, 0.12, 0.12))
	_done(w, t)
	for p in spots(w, 9, 2.0):
		_plume(w, Vector3(p.x, gy(w, p.x, p.y) + 0.2, p.y), 2.8, Color(0.26, 0.22, 0.22), 9)
	volcano(w, Vector2(30.0, -H * 0.5 - 165.0), 190.0, 200.0, Color(0.42, 0.14, 0.09), 0.18)

## Tangga Aincrad di gerbang antar lantai: gapura putih-emas, anak tangga naik, dan berkas cahaya.
static func stair_gate(w: Node3D, g: Dictionary) -> void:
	var t := _town(w)
	var p: Vector3 = g["pos"]
	var hub: Vector3 = w.get("hub")
	var out := Vector2(0, -1.0 if p.z < 0.0 else 1.0)
	var stone := Color(0.88, 0.86, 0.80)
	var gold := Color(0.95, 0.76, 0.30)
	for s in [-1.0, 1.0]:
		var q := Vector2(p.x + s * 6.4, p.z)
		var y := gy(w, q.x, q.y) - 1.0
		t.call("box", Vector3(q.x, y, q.y), Vector3(3.0, 13.0, 3.0), stone)
		t.call("box", Vector3(q.x, y + 13.0, q.y), Vector3(3.6, 0.8, 3.6), gold)
		t.call("cone", Vector3(q.x, y + 13.8, q.y), 1.6, 4.4, stone.darkened(0.05))
	t.call("box", Vector3(p.x, p.y + 10.2, p.z), Vector3(12.0, 1.8, 2.4), stone)
	t.call("box", Vector3(p.x, p.y + 12.0, p.z), Vector3(12.6, 0.5, 2.8), gold)
	# anak tangga 30 : 15 dengan bordes tiap 10 langkah
	var sz := 4.6
	for i in 60:
		var deep := 0.6 if i % 10 < 9 else 2.0
		t.call("box", Vector3(p.x, p.y - 1.2 + i * 0.3, p.z + out.y * (sz + deep * 0.5)), Vector3(9.0, 1.4, deep + 0.04), stone.darkened(0.03 * (i % 2)))
		sz += deep
	_done(w, t)
	var c := CylinderMesh.new()
	c.top_radius = 3.2; c.bottom_radius = 3.2; c.height = 160.0; c.radial_segments = 20; c.rings = 1; c.cap_top = false; c.cap_bottom = false
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	m.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	m.cull_mode = BaseMaterial3D.CULL_DISABLED
	m.disable_fog = true
	m.albedo_color = Color(0.45, 0.75, 1.0, 0.10)
	c.material = m
	var mi := MeshInstance3D.new()
	mi.mesh = c
	mi.position = Vector3(p.x, p.y + 90.0, p.z + out.y * 30.0)
	mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	mi.set_meta("solid", true)
	w.add_child(mi)

# ---------------------------------------------------------------------------
# Cuaca & suasana (partikel mengikuti kamera)
# ---------------------------------------------------------------------------

static func weather(w: Node3D) -> CPUParticles3D:
	if int(w.get("quality")) < 1:
		return null
	var b := "tambora" if str(w.get("area_id")) == "TAMBORA" else str(w.get("area")["biome"])
	var p := CPUParticles3D.new()
	p.emission_shape = CPUParticles3D.EMISSION_SHAPE_BOX
	p.local_coords = false
	var c := Color(1, 1, 1, 0.9)
	var size := 0.09
	var add := false
	p.direction = Vector3(0.3, -1, 0.1)
	p.spread = 20.0
	p.lifetime = 5.0
	match b:
		"snow":
			p.amount = 220
			p.emission_box_extents = Vector3(22, 1, 22)
			p.initial_velocity_min = 1.8
			p.initial_velocity_max = 3.0
			p.gravity = Vector3(0.6, -0.4, 0)
			p.position.y = 10.0
		"storm":
			p.amount = 420
			p.lifetime = 0.9
			p.emission_box_extents = Vector3(18, 1, 18)
			p.direction = Vector3(0.25, -1, 0.05)
			p.spread = 2.0
			p.initial_velocity_min = 22.0
			p.initial_velocity_max = 28.0
			p.gravity = Vector3.ZERO
			p.position.y = 11.0
			c = Color(0.75, 0.86, 1.0, 0.45)
		"ash", "buried", "temples", "tambora":
			# serpih abu melayang turun
			p.amount = 130 if b in ["ash", "buried"] else 60
			p.lifetime = 7.0
			p.emission_box_extents = Vector3(22, 1, 22)
			p.initial_velocity_min = 0.8
			p.initial_velocity_max = 1.6
			p.gravity = Vector3(0.25, -0.12, 0)
			p.position.y = 9.0
			size = 0.08
			c = Color(0.80, 0.76, 0.72, 0.8)
		"lava", "caldera", "sulfur":
			# percik bara naik
			p.amount = 70
			add = true
			size = 0.10
			c = Color(1.0, 0.86, 0.30) if b == "sulfur" else Color(1.0, 0.45, 0.12)
			p.emission_box_extents = Vector3(20, 2, 20)
			p.direction = Vector3(0.2, 1, 0)
			p.spread = 40.0
			p.initial_velocity_min = 0.6
			p.initial_velocity_max = 2.0
			p.gravity = Vector3(0, 0.3, 0)
			p.position.y = -1.0
		"giantwood", "elfwood", "web", "marsh", "moon", "crystal", "mangrove", "lagoon", "pearl", "gearwood", "kamandanu", "library", "clocks":
			p.amount = 60
			add = true
			size = 0.13
			c = {"giantwood": Color(1.0, 0.95, 0.5), "elfwood": Color(0.85, 0.5, 1.0), "web": Color(0.4, 0.75, 1.0), "marsh": Color(0.8, 1.0, 0.4), "moon": Color(0.8, 0.9, 1.0), "crystal": Color(0.8, 0.6, 1.0),
				"mangrove": Color(0.75, 1.0, 0.45), "lagoon": Color(1.0, 0.80, 0.88), "pearl": Color(0.85, 0.95, 1.0), "gearwood": Color(1.0, 0.72, 0.32), "kamandanu": Color(0.75, 0.90, 1.0), "library": Color(1.0, 0.80, 0.42), "clocks": Color(0.40, 1.0, 0.92)}[b]
			p.emission_box_extents = Vector3(20, 4, 20)
			p.spread = 180.0
			p.initial_velocity_min = 0.2
			p.initial_velocity_max = 0.7
			p.gravity = Vector3.ZERO
			p.position.y = 1.0
			var g := Gradient.new()
			g.set_color(0, Color(1, 1, 1, 0))
			g.set_color(1, Color(1, 1, 1, 0))
			g.add_point(0.5, Color(1, 1, 1, 1))
			p.color_ramp = g
		"mesa", "steppe", "sundial", "sands":
			p.amount = 50 if b != "sands" else 120
			c = Color(1.0, 0.86, 0.6, 0.5)
			size = 0.07
			p.emission_box_extents = Vector3(22, 5, 22)
			p.direction = Vector3(1, 0.05, 0.2)
			p.initial_velocity_min = 2.0
			p.initial_velocity_max = 4.5
			p.gravity = Vector3.ZERO
		_:
			p.free()
			return null
	var q := QuadMesh.new()
	q.size = Vector2(0.03, 0.75) if b == "storm" else Vector2(size, size)
	var m := StandardMaterial3D.new()
	m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	m.billboard_mode = BaseMaterial3D.BILLBOARD_FIXED_Y if b == "storm" else BaseMaterial3D.BILLBOARD_PARTICLES
	m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	if add:
		m.blend_mode = BaseMaterial3D.BLEND_MODE_ADD
	m.vertex_color_use_as_albedo = true
	m.albedo_color = c
	m.disable_fog = true
	var gt := GradientTexture2D.new()
	gt.fill = GradientTexture2D.FILL_RADIAL
	gt.fill_from = Vector2(0.5, 0.5)
	gt.fill_to = Vector2(1.0, 0.5)
	gt.width = 32
	gt.height = 32
	var gr := Gradient.new()
	gr.set_color(0, Color(1, 1, 1, 1))
	gr.set_color(1, Color(1, 1, 1, 0))
	gt.gradient = gr
	if b != "storm":
		m.albedo_texture = gt
	q.material = m
	p.mesh = q
	p.preprocess = 4.0
	return p
