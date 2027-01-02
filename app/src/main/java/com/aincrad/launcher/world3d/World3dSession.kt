package com.aincrad.launcher.world3d

import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.ClassRanks
import com.aincrad.launcher.domain.model.ScrollSkill
import com.aincrad.launcher.domain.model.SkillNode
import com.aincrad.launcher.domain.model.SkillTree
import com.aincrad.launcher.domain.model.SpaceRings
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.gearClasses
import com.aincrad.launcher.domain.model.canUse
import com.aincrad.launcher.domain.model.iconFor
import com.aincrad.launcher.domain.model.iconKey
import com.aincrad.launcher.domain.model.jobLabel
import com.aincrad.launcher.domain.model.nameFor
import com.aincrad.launcher.domain.model.plus
import com.aincrad.launcher.domain.model.offhandSword
import com.aincrad.launcher.domain.model.scoreFor
import com.aincrad.launcher.domain.model.twoHanded
import com.aincrad.launcher.ui.world.WorldArea
import com.aincrad.launcher.ui.world.field.glyphName
import kotlin.math.roundToInt

/**
 * Data karakter untuk dunia 3D (Godot) sebagai JSON. Dipakai saat dunia 3D dibuka dan setiap kali
 * layanan NPC selesai ([World3dProvider]), jadi dunia 3D selalu melihat keadaan terbaru.
 */
object World3dSession {
    /** Tampilan Change Look untuk model 3D (warna sudah dalam hex RRGGBB). */
    fun look3d(l: AvatarLook): org.json.JSONObject {
        fun hex(v: Long) = String.format("%06X", (v and 0xFFFFFF))
        fun pick(list: List<Long>, i: Int) = hex(list[i.coerceIn(0, list.size - 1)])
        return org.json.JSONObject()
            .put("hair", pick(com.aincrad.launcher.domain.model.AvatarPalette.hair, l.hairColor))
            .put("skin", pick(com.aincrad.launcher.domain.model.AvatarPalette.skin, l.skinTone))
            .put("eye", pick(com.aincrad.launcher.domain.model.AvatarPalette.eyes, l.eyeColor))
            .put("outfit", pick(com.aincrad.launcher.domain.model.AvatarPalette.outfit, l.outfitColor))
            .put("style", l.hairStyle.name).put("gender", l.gender.name).put("race", l.race.name).put("hood", l.mageHood)
            .put("eyeStyle", l.eyeStyle.name).put("expression", l.expression.name).put("face", l.faceShape.name)
            .put("body", l.body.name).put("tallness", l.bodyHeight.name).put("beard", l.beard.name)
            .put("real", l.real)
            .put("top", l.top.name).put("bottom", l.bottom.name)
            .put("bottomCol", com.aincrad.launcher.domain.model.AvatarPalette.outfit.getOrNull(l.bottomColor)?.let { String.format("%06X", it and 0xFFFFFF) } ?: "")
    }

    private fun basicLevel(c: CharacterState) = SkillTree.levelOf(c, SkillTree.of(c.charClass).first { it.basic })

    /** Satu skill aktif dengan angka pada level yang sudah dicapai. */
    private fun skill(c: CharacterState, sk: ScrollSkill): org.json.JSONObject {
        val lv = SkillTree.levelOf(c, sk)
        val p = SkillTree.power(sk, lv)
        return org.json.JSONObject()
            .put("id", sk.name).put("name", sk.label).put("rank", sk.rank).put("job", sk.isJob).put("lvl", lv).put("fx", sk.fx).put("hc", sk.hidden?.name ?: "").put("tier", sk.tier?.let { it.ordinal + 1 } ?: 0)
            .put("col", String.format("%08X", sk.element.color.toInt()))
            .put("mul", p.mul.toDouble()).put("r", p.radius.toDouble()).put("cd", p.cooldown.toDouble()).put("mp", p.mp)
            .put("n", p.targets).put("self", sk.selfCentered).put("eff", sk.effect.name).put("ev", p.effect.toDouble())
            .put("desc", com.aincrad.launcher.ui.i18n.tr(sk.description)).put("icon", sk.glyphName())
    }

    /** Pohon skill untuk jendela SKILL 3D: satu tab per job (ditambah tab Hidden Class) dan satu tab gulungan. */
    private fun tree(c: CharacterState): org.json.JSONObject {
        fun node(n: SkillNode): org.json.JSONObject {
            val lv = SkillTree.levelOf(c, n)
            val block = SkillTree.block(c, n)
            val o = org.json.JSONObject().put("id", n.id).put("name", n.name).put("c", n.col).put("w", n.row).put("lv", lv).put("max", SkillTree.MAX)
                .put("open", SkillTree.open(c, n)).put("block", block.name)
                .put("cost", SkillTree.cost(n, (lv + 1).coerceAtMost(SkillTree.MAX))).put("need", SkillTree.levelNeeded(n, (lv + 1).coerceAtMost(SkillTree.MAX)))
                .put("parent", SkillTree.parent(n)?.name ?: "")
            val steps = org.json.JSONArray()
            when {
                n.passive != null -> {
                    o.put("kind", "PASSIVE").put("stat", n.passive.name).put("pct", n.passive.stat == null)
                    for (i in 1..SkillTree.MAX) steps.put(org.json.JSONObject().put("v", (n.passive.perLevel(n.col) * i).toDouble()))
                }
                n.skill != null -> {
                    val s = n.skill
                    o.put("kind", "ACTIVE").put("eff", s.effect.name).put("col", String.format("%08X", s.element.color.toInt())).put("icon", s.glyphName())
                        .put("desc", com.aincrad.launcher.ui.i18n.tr(s.description))
                    for (i in 1..SkillTree.MAX) SkillTree.power(s, i).let {
                        steps.put(org.json.JSONObject().put("mul", it.mul.toDouble()).put("r", it.radius.toDouble()).put("cd", it.cooldown.toDouble()).put("mp", it.mp).put("n", it.targets).put("ev", it.effect.toDouble()))
                    }
                }
                else -> {
                    o.put("kind", "BASIC").put("name", com.aincrad.launcher.ui.i18n.tr(c.basicSkillName)).put("desc", com.aincrad.launcher.ui.i18n.tr(c.charClass.description))
                    val area = n.cls != CharClass.ASSASSIN
                    for (i in 1..SkillTree.MAX) steps.put(org.json.JSONObject()
                        .put("mul", (com.aincrad.launcher.domain.model.ClassRanks.basicMul(c.classRank) * SkillTree.damageMul(i)).toDouble())
                        .put("n", if (area) 0 else SkillTree.targets(i)).put("area", if (area) SkillTree.areaMul(i).toDouble() else 0.0))
                }
            }
            return o.put("steps", steps)
        }
        val tabs = org.json.JSONArray()
        c.gearClasses().sortedBy { it != c.charClass }.forEach { cl ->
            tabs.put(org.json.JSONObject().put("id", cl.name).put("name", com.aincrad.launcher.ui.i18n.tr(cl.label))
                .put("ranks", org.json.JSONArray((1..SkillTree.MAX).map { r ->
                    com.aincrad.launcher.ui.i18n.tr(if (cl == c.charClass && r >= 2) (c.chosenBranch ?: com.aincrad.launcher.domain.model.ClassBranch.of(cl).first()).names.getOrNull(r - 2) ?: ClassRanks.name(cl, r) else ClassRanks.name(cl, r))
                }))
                .put("nodes", org.json.JSONArray().also { a -> (SkillTree.of(cl).filter { !it.basic || cl == c.charClass } + (if (cl == c.charClass) (c.chosenBranch ?: c.branch)?.let { SkillTree.of(it) }.orEmpty() else emptyList())).forEach { a.put(node(it)) } })
                .put("up", if (cl == c.charClass) advance(c) else org.json.JSONObject.NULL))
        }
        c.hidden?.let { h ->
            tabs.put(org.json.JSONObject().put("id", "HIDDEN").put("name", h.weapon.substringBefore(' ')).put("hc", true)
                .put("nodes", org.json.JSONArray().also { a -> SkillTree.of(h).forEach { a.put(node(it)) } }))
        }
        val scrolls = c.learnedScrolls.mapNotNull { SkillTree.node(it, c) }.sortedByDescending { it.skill?.tier?.ordinal ?: 0 }.take(16)
        if (scrolls.isNotEmpty()) tabs.put(org.json.JSONObject().put("id", "SCROLL").put("name", com.aincrad.launcher.ui.i18n.tr("Gulungan"))
            .put("nodes", org.json.JSONArray().also { a -> scrolls.forEachIndexed { i, n -> a.put(node(n).put("c", i % 4 + 1).put("w", i / 4).put("parent", "")) } }))
        return org.json.JSONObject().put("points", SkillTree.points(c)).put("spent", SkillTree.spent(c)).put("reset", SkillTree.resetCost(c.level)).put("tabs", tabs)
    }

    /** Petunjuk naik kelas berikutnya untuk jendela SKILL: master, kota, ujian, level, dan biaya. */
    private fun advance(c: CharacterState): Any {
        val next = c.classRank + 1
        val req = ClassRanks.requirements[next] ?: return org.json.JSONObject.NULL
        val m = com.aincrad.launcher.domain.model.JobTrials.master(c.charClass)
        val a = com.aincrad.launcher.domain.model.JobTrials.finalId(c.charClass, next).dropLast(1) + "a"
        return org.json.JSONObject().put("rank", next).put("master", com.aincrad.launcher.ui.i18n.tr(m.name)).put("city", m.city)
            .put("lv", req.first).put("gold", req.second).put("lvOk", c.level >= req.first).put("goldOk", c.col >= req.second)
            .put("branch", c.chosenBranch != null || c.classRank >= 2)
            .put("t1", a in c.sideDone).put("t2", com.aincrad.launcher.domain.model.JobTrials.passed(c, next))
            .put("npc", m.key)
    }

    fun build(c: CharacterState, area: WorldArea, gfx: Int, portraitDir: String, hall: org.json.JSONObject, slot: Int): org.json.JSONObject {
        val locked = org.json.JSONArray()
        WorldArea.entries.forEach { a ->
            val lock = !com.aincrad.launcher.ui.world.floorOpen(c, a.floor) ||
                (a.city && !com.aincrad.launcher.ui.world.cityWalkable(c, a))
            if (lock) locked.put(a.name)
        }
        val s = org.json.JSONObject()
            .put("slot", slot)
            .put("name", c.name)
            .put("gm", c.isGm)
            .put("cls", c.charClass.name)
            .put("level", c.level)
            .put("maxHp", c.maxHp)
            .put("maxMp", c.maxMp)
            .put("atk", c.attack3d)
            .put("def", c.defense)
            .put("gold", c.col)
            .put("area", area.name)
            .put("save", c.savePoint)
            .put("gfx", gfx)
            .put("lang", com.aincrad.launcher.ui.i18n.L.lang.code)
            .put("locked", locked)
            .put("openFloors", com.aincrad.launcher.ui.world.openFloors(c))
            .put("fragments", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.Fragment.entries.forEach { f ->
                    arr.put(org.json.JSONObject().put("n", f.floor).put("name", com.aincrad.launcher.ui.i18n.tr(f.label)).put("boss", com.aincrad.launcher.ui.i18n.tr(f.boss))
                        .put("have", f.ownedBy(c)).put("ready", f.quests > 0).put("col", String.format("%06X", f.color and 0xFFFFFF)))
                }
            })
            .put("floorKeys", org.json.JSONArray(c.floorKeys.sorted()))
            .put("floorsDone", org.json.JSONArray((1..6).filter { c.floorDone(it) }))
            .put("skillMul", c.skillPower.toDouble())
            .put("basicMul", com.aincrad.launcher.domain.model.ClassRanks.basicMul(c.classRank).toDouble() * SkillTree.damageMul(basicLevel(c)))
            .put("basicLv", basicLevel(c)).put("basicN", SkillTree.targets(basicLevel(c))).put("basicArea", SkillTree.areaMul(basicLevel(c)).toDouble())
            .put("basicName", com.aincrad.launcher.ui.i18n.tr(c.basicSkillName))
            .put("rank", c.classRank)
            .put("rankName", com.aincrad.launcher.ui.i18n.tr(c.jobName))
            .put("classes", if (c.hidden != null) com.aincrad.launcher.ui.i18n.tr(c.rankName) else "")
            .put("hybrid", org.json.JSONArray(c.hidden?.pair?.filter { it != c.charClass }?.map { it.name } ?: emptyList<String>()))
            .put("hc", c.hidden?.let { h ->
                org.json.JSONObject().put("id", h.name).put("name", c.hiddenLabel).put("epithet", com.aincrad.launcher.ui.i18n.tr(h.epithetFor(c.look.gender)))
                    .put("weapon", h.weapon).put("prefix", com.aincrad.launcher.domain.model.HiddenClass.PREFIX + h.name.lowercase() + "_").put("col", String.format("%06X", h.color and 0xFFFFFF))
                    .put("trait", com.aincrad.launcher.ui.i18n.tr(h.traitName)).put("traitDesc", com.aincrad.launcher.ui.i18n.tr(h.trait))
                    .put("duel", if (h == com.aincrad.launcher.domain.model.HiddenClass.ABYSSAL) com.aincrad.launcher.domain.model.HiddenClass.duel(c.level).toDouble() else 0.0)
            } ?: org.json.JSONObject.NULL)
            .put("dual", CharClass.SWORDSMAN in c.gearClasses())
            .put("god", c.godTierUnlocked)
            .put("pointMul", SkillTree.pointMul(c).toDouble())
            .put("exp", c.exp)
            .put("expNext", c.expToNext)
            .put("stats", org.json.JSONObject().also { o ->
                com.aincrad.launcher.domain.model.StatType.entries.forEach { st -> o.put(st.name, c.totalOf(st)) }
            })
            .put("skills", org.json.JSONArray().also { arr ->
                c.skillSlots.forEach { sk ->
                    arr.put(if (sk == null) org.json.JSONObject.NULL else skill(c, sk))
                }
            })
            .put("equipped", org.json.JSONObject().also { o -> c.equipped.forEach { (k, v) -> o.put(k.name, v) } })
            .put("hidden", org.json.JSONArray().also { a -> c.hiddenGear.forEach { a.put(it.name) }; c.hiddenParts.forEach { a.put(it) } })
            .also { o ->
                // Rumus status untuk dunia 3D (dasar tanpa perlengkapan; bonus item ada di gear "st");
                val bare = c.copy(equipped = emptyMap())
                // dihitung ulang di main.derive() setiap perlengkapan atau poin berubah.
                val growth = CharacterState.levelGrowth(c.level)
                o.put("bare", org.json.JSONObject().also { b -> StatType.entries.forEach { st -> b.put(st.name, bare.rawTotalOf(st)) } })
                    .put("magic", c.magicPerInt).put("hp0", 100 + growth * 20).put("mp0", 30 + growth * 5).put("statMul", c.gmMul)
                    .put("atkMul", c.atkMul.toDouble()).put("defMul", c.defMul.toDouble()).put("hpMul", c.hpMul.toDouble()).put("mpMul", c.mpMul.toDouble())
                    .put("points", c.statPoints).put("pointsUsed", c.baseStats.values.sumOf { (it - 5).coerceAtLeast(0) })
                    .put("resetCost", CharacterState.resetCost(c.level))
            }
            .put("gear", org.json.JSONArray().also { arr ->
                // Semua perlengkapan milik pemain (yang dipakai lebih dulu)
                val worn = c.equipped.values.toSet()
                c.ownedItems.distinct().mapNotNull { ItemCatalog.get(it) }.sortedWith(compareBy({ it.id !in worn }, { it.slot.ordinal }, { -it.rarity.ordinal }, { -it.requiredLevel })).take(500).forEach { base ->
                    val code = c.codeOf(base.id)
                    val lvUp = com.aincrad.launcher.domain.model.Forge.lv(code)
                    val it = base.plus(code)
                    val usable = c.canUse(it) && c.level >= it.requiredLevel
                    arr.put(org.json.JSONObject().put("id", it.id).put("name", EconomyDesk.madeText(code) + com.aincrad.launcher.ui.i18n.tr(it.nameFor(c.charClass))).put("slot", it.slot.name).put("icon", it.iconFor(c.charClass)).put("hands", if (it.twoHanded()) 2 else if (it.offhandSword()) 1 else 0)
                        .put("desc", com.aincrad.launcher.ui.i18n.tr(it.description)).put("rarity", it.rarity.name).put("lv", it.requiredLevel).put("atk", it.attack).put("def", it.defense)
                        .put("sell", com.aincrad.launcher.domain.model.Forge.sell(base, code)).put("usable", usable).put("score", base.scoreFor(c)).put("plus", lvUp).put("craft", com.aincrad.launcher.domain.model.Forge.craft(code)).put("job", if (c.canUse(it)) "" else it.jobLabel())
                        .put("st", org.json.JSONObject().also { b -> it.bonus.forEach { (st, v) -> b.put(st.name, v) } }))
                }
            })
            .put("skillPool", org.json.JSONArray().also { arr ->
                // skill job (terkunci pun ikut, untuk tampilan) + gulungan yang sudah dipelajari
                (c.jobSkills + com.aincrad.launcher.domain.model.ScrollSkill.entries.filter { !it.isJob && it.name in c.learnedScrolls }).forEach { sk ->
                    arr.put(skill(c, sk).put("open", if (sk.isJob) sk.jobUsable(c) else true))
                }
            })
            .put("goods", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.BagItems.goods.forEach { g ->
                    arr.put(org.json.JSONObject().put("id", g.id).put("name", com.aincrad.launcher.ui.i18n.tr(g.name))
                        .put("kind", g.kind.name).put("buy", g.buyPrice).put("sell", g.sellPrice).put("lv", g.minLevel)
                        .put("hp", g.hp.toDouble()).put("mp", g.mp.toDouble()).put("atk", g.atk.toDouble()).put("def", g.def.toDouble()).put("t", g.secs).put("col", String.format("%06X", g.color and 0xFFFFFF)).put("desc", com.aincrad.launcher.ui.i18n.tr(g.description)))
                }
            })
            .put("party", org.json.JSONArray().also { arr ->
                // Anggota party NPC ikut bertarung di dunia 3D (status sama seperti di field 2D)
                c.activeCompanions().mapNotNull { com.aincrad.launcher.domain.model.Companions.get(it) }.forEach { d ->
                    val kind = when (d.role) {
                        com.aincrad.launcher.domain.model.CompanionRole.TANK -> com.aincrad.launcher.ui.world.field.AllyKind.TANK
                        com.aincrad.launcher.domain.model.CompanionRole.HEALER -> com.aincrad.launcher.ui.world.field.AllyKind.HEALER
                        com.aincrad.launcher.domain.model.CompanionRole.RANGER -> com.aincrad.launcher.ui.world.field.AllyKind.RANGER
                        com.aincrad.launcher.domain.model.CompanionRole.CASTER -> com.aincrad.launcher.ui.world.field.AllyKind.CASTER
                        com.aincrad.launcher.domain.model.CompanionRole.FIGHTER -> com.aincrad.launcher.ui.world.field.AllyKind.FIGHTER
                    }
                    val (gAtk, gHp, gDef) = com.aincrad.launcher.domain.model.Companions.gearBonus(c.gearOf(d.id))
                    val power = c.attack + when (c.charClass) {
                        CharClass.MAGE -> c.totalOf(StatType.INT) * 2
                        CharClass.CLERIC -> c.totalOf(StatType.INT)
                        else -> 0
                    }
                    arr.put(org.json.JSONObject().put("id", d.id).put("name", d.name).put("role", com.aincrad.launcher.ui.i18n.tr(d.role.label))
                        .put("kind", d.role.name).put("lv", c.level).put("look", look3d(d.look))
                        .put("hp", (c.maxHp * kind.hpMul * (1f + gHp)).roundToInt().coerceAtLeast(80))
                        .put("atk", (power * kind.atkMul * 0.9f * (1f + gAtk)).roundToInt().coerceAtLeast(5))
                        .put("def", (c.defense * (if (kind == com.aincrad.launcher.ui.world.field.AllyKind.TANK) 1.3f else 0.85f) * (1f + gDef)).roundToInt()))
                }
            })
            .put("quests", org.json.JSONArray().also { arr -> c.activeQuests.forEach { arr.put(NpcScripts.questJson(it, c)) } })
            .put("questMax", com.aincrad.launcher.domain.model.SideQuests.MAX_ACTIVE)
            .put("marks", NpcScripts.marks(c))
            .put("npcs", NpcScripts.npcs3d())
            .put("hall", hall)
            .put("work", WorkDesk.skills(c))
            .put("w3d", c.w3dState.ifBlank { "{}" })
            .put("bag", org.json.JSONArray().also { arr ->
                c.bag.forEach { (id, n) ->
                    val g = BagItems.get(id) ?: return@forEach
                    if (n > 0) arr.put(org.json.JSONObject().put("id", id).put("name", com.aincrad.launcher.ui.i18n.tr(g.name)).put("n", n))
                }
            })
            .put("bagCap", com.aincrad.launcher.domain.model.BagRules.cap(c.bagUp))
            .put("bagStep", com.aincrad.launcher.domain.model.BagRules.STEP)
            .put("bagUp", c.bagUp)
            .put("ring", org.json.JSONObject().put("tier", c.ringTier).put("mult", SpaceRings.get(c.ringTier)?.mult ?: 0).put("cap", c.ringCapacity)
                .put("name", BagItems.get(SpaceRings.get(c.ringTier)?.goodId ?: "")?.name ?: "").put("ids", org.json.JSONArray(c.ringIds.toList()))
                .put("store", if (c.storeInRing) "RING" else "BAG"))
            .put("tree", tree(c))
            .put("bagCosts", org.json.JSONArray(com.aincrad.launcher.domain.model.BagRules.COSTS.toList()))
            .put("mats", org.json.JSONObject().also { o ->
                BagItems.monsterMaterial.forEach { (mob, l) -> o.put(mob, org.json.JSONArray().also { a -> l.forEach { m -> a.put(org.json.JSONObject().put("id", m.first).put("name", com.aincrad.launcher.ui.i18n.tr(BagItems.names[m.first] ?: m.first)).put("chance", m.second.toDouble())) } }) }
            })
            .put("drops", org.json.JSONObject().also { o ->
                // nama & kualitas semua kemungkinan drop, untuk kartu "tas penuh"
                val ids = com.aincrad.launcher.domain.model.Bestiary.all.mapNotNull { it.dropItemId } + com.aincrad.launcher.domain.model.UniqueItems.all.map { it.id }
                ids.distinct().mapNotNull { ItemCatalog.get(it) }.forEach { d ->
                    o.put(d.id, org.json.JSONObject().put("id", d.id).put("name", com.aincrad.launcher.ui.i18n.tr(d.name)).put("slot", d.slot.name).put("icon", d.iconKey()).put("rarity", d.rarity.name)
                        .put("lv", d.requiredLevel).put("atk", d.attack).put("def", d.defense).put("sell", d.sellPrice).put("usable", c.canUse(d) && c.level >= d.requiredLevel))
                }
            })
            .put("look", look3d(c.look))
            .put("mounts", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.Mounts.all.filter { it.id in c.ownedMounts }.forEach { m ->
                    arr.put(org.json.JSONObject().put("id", m.id).put("name", com.aincrad.launcher.ui.i18n.tr(m.name)).put("kind", m.kind.name)
                        .put("grade", m.grade).put("speed", m.speedBonus.toDouble()).put("desc", com.aincrad.launcher.ui.i18n.tr(m.description)))
                }
            })
            .put("mount", c.mount ?: "")
            .put("pets", org.json.JSONArray().also { arr ->
                c.pets.mapNotNull { (id, pr) -> com.aincrad.launcher.domain.model.Pets.get(id)?.let { it to pr } }.sortedBy { it.first.quality.ordinal }.forEach { (p, pr) ->
                    val worn = c.petSkillsOf(p, pr)
                    val quality = p.quality.label
                    arr.put(org.json.JSONObject().put("id", p.id).put("name", com.aincrad.launcher.domain.model.Pets.nameOf(p, pr)).put("kind", p.kind.name)
                        .put("desc", "$quality · ${p.buffStat.name} +${c.petBuffOf(p, pr)}")
                        .put("quality", quality).put("qcol", String.format("%06X", p.quality.color and 0xFFFFFF))
                        .put("lv", pr.level).put("exp", pr.exp).put("expNext", com.aincrad.launcher.domain.model.Pets.expToNext(pr.level))
                        .put("stage", pr.stage).put("stages", p.stages.size)
                        .put("atk0", com.aincrad.launcher.domain.model.Pets.attackOf(p, pr)).put("buff0", com.aincrad.launcher.domain.model.Pets.buffOf(p, pr))
                        .put("buffStat", p.buffStat.name)
                        .put("evoLv", com.aincrad.launcher.domain.model.Pets.evolveReq[pr.stage + 1]?.first ?: 0)
                        .put("gear", org.json.JSONArray().also { a -> c.petGearOf(p.id).forEach { a.put(it.id) } })
                        .put("slots", org.json.JSONArray().also { a -> worn.forEach { a.put(it) } })
                        .put("skills", org.json.JSONArray().also { a ->
                            com.aincrad.launcher.domain.model.PetSkills.of(p.kind).forEach { k ->
                                a.put(org.json.JSONObject().put("id", k.id).put("name", com.aincrad.launcher.ui.i18n.tr(k.name)).put("type", k.kind.name)
                                    .put("power", k.power.toDouble()).put("cd", k.cooldown).put("lv", k.level).put("icon", k.icon)
                                    .put("col", String.format("%06X", k.color and 0xFFFFFF)).put("desc", com.aincrad.launcher.ui.i18n.tr(k.description)))
                            }
                        }))
                }
            })
            .put("petGear", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.PetGears.all.filter { it.id in c.petGearOwned }.forEach { g ->
                    arr.put(org.json.JSONObject().put("id", g.id).put("name", com.aincrad.launcher.ui.i18n.tr(g.name)).put("slot", g.slot.name)
                        .put("atk", g.attack).put("buff", g.buff).put("desc", com.aincrad.launcher.ui.i18n.tr(g.description)))
                }
            })
            .put("pet", c.activePet ?: "")
            .put("guide", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.ui.world.guideTopics3d(c, if (area.city) area else WorldArea.TOWN).forEach { (t, x) ->
                    arr.put(org.json.JSONObject().put("t", t).put("x", x))
                }
            })
            .put("slot", portraitDir.substringAfterLast("slot").toIntOrNull() ?: 0)
            .put("portraitDir", portraitDir)
        return s
    }
}
