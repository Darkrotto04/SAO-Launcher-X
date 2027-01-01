extends RefCounted
## Gaya bertarung menurut senjata yang dipakai (bukan menurut kelas): simpul senjata di tiap tangan, kombo animasi,
## jangkauan, jeda, dan proyektil. Kelas tetap menentukan badan, warna, skill dasar, dan peluang kritikal.

const Weapons = preload("res://scripts/weapons.gd")
## gaya: tangan kanan, tangan kiri, jarak, jeda, kekuatan tiap pukulan, kombo, animasi skill, ikon tombol serang
const STYLE := {
	"SWORD": {"r": "1H_Sword", "l": "", "range": 2.7, "period": 0.55, "pow": 1.0, "combo": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Slice_Horizontal"], "skill": "1H_Melee_Attack_Slice_Horizontal", "art": "atk_knight_s"},
	"RAPIER": {"r": "1H_Sword", "l": "", "range": 2.9, "period": 0.48, "pow": 0.9, "combo": ["1H_Melee_Attack_Stab", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Stab"], "skill": "1H_Melee_Attack_Stab", "art": "atkw_rapier_s"},
	"DUAL": {"r": "1H_Sword", "l": "1H_Sword_Offhand", "range": 2.7, "period": 0.44, "pow": 0.9, "combo": ["Dualwield_Melee_Attack_Slice", "Dualwield_Melee_Attack_Chop", "Dualwield_Melee_Attack_Stab"], "skill": "Dualwield_Melee_Attack_Slice", "art": "atkw_dual_s"},
	"GREAT": {"r": "2H_Sword", "l": "", "range": 3.2, "period": 0.70, "pow": 1.35, "combo": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice", "2H_Melee_Attack_Stab"], "skill": "2H_Melee_Attack_Spinning", "art": "atkw_greatsword_s"},
	"AXE": {"r": "1H_Axe", "l": "", "range": 2.6, "period": 0.60, "pow": 1.1, "combo": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Chop"], "skill": "1H_Melee_Attack_Slice_Horizontal", "art": "atkw_axe_s"},
	"AXE2": {"r": "2H_Axe", "l": "", "range": 3.0, "period": 0.72, "pow": 1.35, "combo": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice", "2H_Melee_Attack_Chop"], "skill": "2H_Melee_Attack_Spinning", "art": "atkw_axe_s"},
	"MACE": {"r": "Mace", "l": "", "range": 2.6, "period": 0.58, "pow": 1.05, "combo": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Chop"], "skill": "1H_Melee_Attack_Slice_Horizontal", "art": "atkw_mace_s"},
	"HAMMER": {"r": "1H_Hammer", "l": "", "range": 2.6, "period": 0.62, "pow": 1.1, "combo": ["1H_Melee_Attack_Chop", "1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Chop"], "skill": "1H_Melee_Attack_Slice_Horizontal", "art": "atkw_hammer_s"},
	"HAMMER2": {"r": "2H_Hammer", "l": "", "range": 3.0, "period": 0.74, "pow": 1.35, "combo": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice", "2H_Melee_Attack_Chop"], "skill": "2H_Melee_Attack_Spinning", "art": "atkw_hammer_s"},
	"DAGGER": {"r": "Knife", "l": "Knife_Offhand", "range": 2.3, "period": 0.36, "pow": 1.0, "combo": ["Dualwield_Melee_Attack_Chop", "Dualwield_Melee_Attack_Slice", "Dualwield_Melee_Attack_Stab"], "skill": "Dualwield_Melee_Attack_Stab", "art": "atk_assassin_s"},
	"WHIP": {"r": "Whip", "l": "", "range": 4.2, "period": 0.56, "pow": 0.95, "combo": ["1H_Melee_Attack_Slice_Diagonal", "1H_Melee_Attack_Slice_Horizontal", "1H_Melee_Attack_Chop"], "skill": "1H_Melee_Attack_Slice_Horizontal", "art": "atkw_whip_s"},
	"STAFF": {"r": "2H_Staff", "l": "", "range": 20.0, "period": 0.82, "pow": 1.0, "combo": ["Spellcast_Shoot", "Spellcast_Shoot", "Spellcast_Long"], "skill": "Spellcast_Long", "shot": "orb", "art": "atk_mage_s"},
	"WAND": {"r": "1H_Wand", "l": "", "range": 19.0, "period": 0.78, "pow": 0.95, "combo": ["Spellcast_Shoot", "Spellcast_Shoot", "Spellcast_Shoot"], "skill": "Spellcast_Raise", "shot": "orb", "art": "atk_mage_s"},
	"BOW": {"r": "", "l": "2H_Crossbow", "range": 22.0, "period": 0.72, "pow": 1.0, "combo": ["2H_Ranged_Shoot", "2H_Ranged_Shoot", "2H_Ranged_Shoot"], "skill": "2H_Ranged_Shoot", "shot": "arrow", "art": "atk_archer_s"},
	# senjata khas Hidden Class
	"SIG_ABYSSAL": {"r": "2H_Sword", "l": "", "range": 3.4, "period": 0.68, "pow": 1.40, "combo": ["2H_Melee_Attack_Chop", "2H_Melee_Attack_Slice", "2H_Melee_Attack_Spin"], "skill": "2H_Melee_Attack_Spinning", "art": "atkw_greatsword_s"},
	"SIG_AEGIS": {"r": "2H_Axe", "l": "", "range": 3.8, "period": 0.66, "pow": 1.25, "combo": ["2H_Melee_Attack_Stab", "2H_Melee_Attack_Slice", "2H_Melee_Attack_Chop"], "skill": "2H_Melee_Attack_Spinning", "art": "atkw_axe_s"},
	"SIG_VALKYRIE": {"r": "2H_Axe", "l": "", "range": 3.2, "period": 0.48, "pow": 1.02, "combo": ["2H_Melee_Attack_Slice", "2H_Melee_Attack_Spin", "2H_Melee_Attack_Chop"], "skill": "2H_Melee_Attack_Spinning", "art": "atkw_dual_s"},
	"SIG_NIGHTFALL": {"r": "Knife", "l": "Knife_Offhand", "range": 3.0, "period": 0.36, "pow": 1.05, "combo": ["Dualwield_Melee_Attack_Slice", "Dualwield_Melee_Attack_Chop", "Dualwield_Melee_Attack_Slice"], "skill": "Dualwield_Melee_Attack_Slice", "art": "atk_assassin_s"},
	"SIG_CHRONO": {"r": "", "l": "2H_Crossbow", "range": 24.0, "period": 0.66, "pow": 1.05, "combo": ["2H_Ranged_Shoot", "2H_Ranged_Shoot", "2H_Ranged_Shoot"], "skill": "2H_Ranged_Shoot", "shot": "arrow", "art": "atk_archer_s"},
	"SIG_WEAVER": {"r": "", "l": "Tome_book", "range": 20.0, "period": 0.74, "pow": 1.05, "combo": ["Spellcast_Shoot", "Spellcast_Shoot", "Spellcast_Long"], "skill": "Spellcast_Long", "shot": "orb", "art": "atk_mage_s"},
	"FIST": {"r": "", "l": "", "range": 2.0, "period": 0.42, "pow": 0.8, "combo": ["Unarmed_Melee_Attack_Punch_A", "Unarmed_Melee_Attack_Punch_B", "Unarmed_Melee_Attack_Kick"], "skill": "Unarmed_Melee_Attack_Kick", "art": "atkw_fist_s"},
}
const TWO := ["GREAT", "AXE2", "HAMMER2", "STAFF", "SIG_ABYSSAL", "SIG_AEGIS", "SIG_VALKYRIE"]
const OF_ICON := {"eq_sword": "SWORD", "eq_rapier": "RAPIER", "eq_greatsword": "GREAT", "eq_axe": "AXE", "eq_mace": "MACE", "eq_hammer": "HAMMER", "eq_dagger": "DAGGER",
	"eq_whip": "WHIP", "eq_staff": "STAFF", "eq_wand": "WAND", "eq_bow": "BOW",
	"eq_sig_abyssal": "SIG_ABYSSAL", "eq_sig_aegis": "SIG_AEGIS", "eq_sig_valkyrie": "SIG_VALKYRIE", "eq_sig_nightfall": "SIG_NIGHTFALL", "eq_sig_chrono": "SIG_CHRONO", "eq_sig_weaver": "SIG_WEAVER"}
const BLADES := ["eq_sword", "eq_rapier"]

## Gaya dari tampilan perlengkapan (CharView.gear_look). "" = tidak diketahui: pakai senjata bawaan kelas.
static func style_of(look: Dictionary) -> String:
	if not look.has("hands"):
		return ""
	if not look.has("WEAPON"):
		return "FIST"
	var st := str(OF_ICON.get(str(look.get("icon:WEAPON", "")), ""))
	var off := str(look.get("icon:SHIELD", "")) if look.has("SHIELD") else ""
	if st in ["SWORD", "RAPIER"] and off in BLADES:
		return "DUAL"
	if off == "" and st in ["AXE", "HAMMER"]:
		return st + "2"
	return st

## Data kelas digabung dengan gaya senjatanya.
static func merge(base: Dictionary, cls: String, look: Dictionary) -> Dictionary:
	var out := base.duplicate()
	var st := style_of(look)
	out["style"] = st
	out["pow"] = 1.0
	out["art"] = "atk_" + cls.to_lower() + "_s"
	if st == "":
		return out
	var caster := cls in ["MAGE", "CLERIC"]
	var s: Dictionary = STYLE[st]
	out["art"] = s["art"]
	if st == "FIST" and caster:
		out["art"] = "atk_" + cls.to_lower() + "_s"
		return out         # sihir tangan kosong
	for k in ["range", "period", "pow", "combo"]:
		out[k] = s[k]
	out["shot"] = str(s.get("shot", ""))
	if out["shot"] == "orb" and cls == "CLERIC":
		out["shot"] = "holy"
		out["art"] = "atk_cleric_s"
	if st.begins_with("SIG_") and out["shot"] == "":
		# senjata khas jarak dekat di tangan kelas penyihir atau pemanah: pukulan, bukan proyektil
		out["skill"] = s["skill"]
	if not caster:
		out["skill"] = s["skill"]
	return out

## Isi tangan kiri selain senjata: perisai, orb, kitab. Tabung panah digantung di punggung.
static func off_node(icon: String) -> String:
	match icon:
		"eq_shield", "eq_buckler": return "Round_Shield"
		"eq_orb": return "Orb"
		"eq_tome": return "Tome_book"
	return ""
