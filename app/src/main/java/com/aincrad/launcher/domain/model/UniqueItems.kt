package com.aincrad.launcher.domain.model

/**
 * Item unik: hanya jatuh dari mini boss & boss utama open world (tidak dijual di toko).
 * Statistik dihitung dari slot, level dan kualitas agar seimbang dengan equipment tier.
 */
object UniqueItems {
    private fun u(
        id: String,
        name: String,
        slot: EquipSlot,
        rarity: Rarity,
        lv: Int,
        bonus: Map<StatType, Int>,
        description: String,
    ): ItemDef {
        val p = rarity.power
        val atk = when (slot) {
            EquipSlot.WEAPON -> ((4f + lv * 0.9f) * p).toInt()
            EquipSlot.ACCESSORY -> ((1f + lv * 0.2f) * p).toInt()
            else -> 0
        }
        val def = when (slot) {
            EquipSlot.ARMOR -> ((3f + lv * 0.55f) * p).toInt()
            EquipSlot.HEAD -> ((1.5f + lv * 0.35f) * p).toInt()
            EquipSlot.SHIELD -> ((2.5f + lv * 0.6f) * p).toInt()
            EquipSlot.BOOTS -> ((1f + lv * 0.25f) * p).toInt()
            else -> 0
        }
        return ItemDef(id, name, slot, rarity, lv, attack = atk, defense = def, bonus = bonus, description = "UNIK · $description")
    }

    val all: List<ItemDef> = listOf(
        // ---------------- Padang Verdant ----------------
        u("u_boar_tusk", "Taring Raja Babi", EquipSlot.ACCESSORY, Rarity.RARE, 3, mapOf(StatType.STR to 3, StatType.VIT to 2), "Jimat dari taring Raja Babi Hutan."),
        u("u_slime_core", "Inti Slime Hijau", EquipSlot.SHIELD, Rarity.RARE, 4, mapOf(StatType.VIT to 3), "Perisai kenyal yang meredam pukulan."),
        u("u_gale_fang", "Taring Angin Padang", EquipSlot.WEAPON, Rarity.RARE, 5, mapOf(StatType.AGI to 3, StatType.DEX to 1), "Belati tipis setajam angin padang."),
        // ---------------- Danau Cermin ----------------
        u("u_mirror_veil", "Kerudung Cermin", EquipSlot.HEAD, Rarity.EPIC, 8, mapOf(StatType.INT to 4), "Memantulkan cahaya danau."),
        u("u_mud_mail", "Zirah Lumpur Ratu", EquipSlot.ARMOR, Rarity.EPIC, 9, mapOf(StatType.VIT to 4), "Lumpur mengeras sekeras batu."),
        u("u_tide_bow", "Busur Pasang Danau", EquipSlot.WEAPON, Rarity.EPIC, 10, mapOf(StatType.DEX to 5), "Talinya dari rumput air abadi."),
        // ---------------- Bukit Tembaga ----------------
        u("u_foreman_pick", "Beliung Mandor", EquipSlot.WEAPON, Rarity.EPIC, 11, mapOf(StatType.STR to 5), "Beliung tembaga milik mandor kobold."),
        u("u_copper_greaves", "Sepatu Tembaga", EquipSlot.BOOTS, Rarity.EPIC, 12, mapOf(StatType.AGI to 3, StatType.VIT to 2), "Langkah berat namun kokoh."),
        u("u_lantern_charm", "Jimat Lentera Tambang", EquipSlot.ACCESSORY, Rarity.EPIC, 13, mapOf(StatType.LUK to 5), "Selalu menemukan urat bijih."),
        u("u_bronzefang_crown", "Mahkota Bronzefang", EquipSlot.HEAD, Rarity.LEGENDARY, 18, mapOf(StatType.STR to 6, StatType.VIT to 4), "Mahkota Raja Tambang Kobold. Boss utama Bukit Tembaga."),
        // ---------------- Reruntuhan Kuno ----------------
        u("u_moss_shield", "Perisai Lumut Purba", EquipSlot.SHIELD, Rarity.EPIC, 12, mapOf(StatType.VIT to 5), "Lumut yang tumbuh di atas sihir lama."),
        u("u_pillar_hammer", "Palu Pilar", EquipSlot.WEAPON, Rarity.EPIC, 14, mapOf(StatType.STR to 6), "Pecahan pilar kuil yang bisa diayun."),
        u("u_ghost_cloak", "Jubah Serigala Hantu", EquipSlot.ARMOR, Rarity.EPIC, 15, mapOf(StatType.AGI to 4, StatType.DEX to 2), "Ringan, nyaris tembus pandang."),
        u("u_eldroot_staff", "Tongkat Eldroot", EquipSlot.WEAPON, Rarity.LEGENDARY, 20, mapOf(StatType.INT to 10, StatType.VIT to 3), "Ranting jantung Treant Purba. Boss utama Reruntuhan."),
        // ---------------- Hutan Bisikan ----------------
        u("u_alpha_pelt", "Kulit Alpha", EquipSlot.ARMOR, Rarity.EPIC, 15, mapOf(StatType.AGI to 5), "Bulu perak Alpha Serigala."),
        u("u_whisper_bow", "Busur Bisikan", EquipSlot.WEAPON, Rarity.EPIC, 17, mapOf(StatType.DEX to 7), "Anak panahnya tak bersuara."),
        u("u_ironhide_boots", "Sepatu Kulit Besi", EquipSlot.BOOTS, Rarity.EPIC, 18, mapOf(StatType.VIT to 3, StatType.AGI to 3), "Dari babi bertaring besi."),
        // ---------------- Sarang Tawon ----------------
        u("u_queen_stinger", "Sengat Ratu", EquipSlot.WEAPON, Rarity.EPIC, 19, mapOf(StatType.DEX to 6, StatType.AGI to 3), "Rapier dari sengat Ratu Tawon."),
        u("u_steel_wing", "Sayap Tawon Baja", EquipSlot.ACCESSORY, Rarity.EPIC, 20, mapOf(StatType.AGI to 6), "Bergetar saat bahaya mendekat."),
        u("u_honey_helm", "Helm Madu Emas", EquipSlot.HEAD, Rarity.EPIC, 21, mapOf(StatType.VIT to 4, StatType.LUK to 3), "Lilin madu yang mengeras."),
        // ---------------- Kobold Lair ----------------
        u("u_captain_shield", "Perisai Kapten Kobold", EquipSlot.SHIELD, Rarity.EPIC, 22, mapOf(StatType.VIT to 6), "Perisai bundar bertanda taring."),
        u("u_tamer_whip", "Cambuk Pawang", EquipSlot.WEAPON, Rarity.EPIC, 24, mapOf(StatType.DEX to 5, StatType.STR to 4), "Cambuk penjinak serigala."),
        u("u_shaman_mask", "Topeng Dukun", EquipSlot.HEAD, Rarity.EPIC, 25, mapOf(StatType.INT to 7), "Topeng tulang berukir rune."),
        // ---------------- Labirin Kobold ----------------
        u("u_maze_key", "Kunci Labirin", EquipSlot.ACCESSORY, Rarity.LEGENDARY, 28, mapOf(StatType.LUK to 8, StatType.DEX to 3), "Membuka pintu yang tak terlihat."),
        u("u_sentinel_plate", "Zirah Sentinel", EquipSlot.ARMOR, Rarity.LEGENDARY, 29, mapOf(StatType.VIT to 8), "Pelat batu penjaga labirin."),
        u("u_hex_rod", "Tongkat Kutukan", EquipSlot.WEAPON, Rarity.LEGENDARY, 30, mapOf(StatType.INT to 10), "Masih berbisik mantra kobold."),
        u("u_overlord_cleaver", "Golok Overlord", EquipSlot.WEAPON, Rarity.MYTH, 34, mapOf(StatType.STR to 12, StatType.VIT to 5), "Senjata Kobold Overlord. Boss utama Labirin."),
        // ---------------- Colosseum ----------------
        u("u_champion_belt", "Sabuk Juara Colosseum", EquipSlot.ACCESSORY, Rarity.LEGENDARY, 15, mapOf(StatType.STR to 4, StatType.AGI to 4, StatType.VIT to 4), "Hadiah juara arena."),
    )
}
