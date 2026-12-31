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
            EquipSlot.WEAPON -> ((4f + lv * 0.9f) * p * (if ("greatsword" in id || "claymore" in id || "Pedang Besar" in name) 1.5f else 1f)).toInt()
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
        // ======================= FLOOR 2 =======================
        // ---------------- Padang Banteng ----------------
        u("u_thunder_horn", "Jimat Tanduk Guntur", EquipSlot.ACCESSORY, Rarity.EPIC, 31, mapOf(StatType.STR to 7, StatType.VIT to 4), "Tanduk Banteng Gemuruh yang masih bergetar."),
        u("u_toad_crown", "Mahkota Katak Raja", EquipSlot.HEAD, Rarity.EPIC, 32, mapOf(StatType.VIT to 6, StatType.LUK to 4), "Mahkota lumut emas dari kolam ternak."),
        u("u_steelhorn_axe", "Kapak Tanduk Baja", EquipSlot.WEAPON, Rarity.EPIC, 34, mapOf(StatType.STR to 9), "Kapak dari tanduk sekeras baja."),
        // ---------------- Dataran Meja Batu ----------------
        u("u_stonescale_mail", "Zirah Sisik Batu", EquipSlot.ARMOR, Rarity.LEGENDARY, 33, mapOf(StatType.VIT to 9), "Sisik kadal purba yang sekeras tebing."),
        u("u_red_stinger", "Belati Sengat Merah", EquipSlot.WEAPON, Rarity.LEGENDARY, 35, mapOf(StatType.AGI to 7, StatType.DEX to 4), "Belati dari sengat Kalajengking Merah."),
        u("u_summit_boots", "Sepatu Puncak Meja", EquipSlot.BOOTS, Rarity.LEGENDARY, 36, mapOf(StatType.AGI to 6, StatType.VIT to 3), "Tak pernah tergelincir di tebing."),
        u("u_mesa_crown", "Mahkota Gargantua", EquipSlot.HEAD, Rarity.MYTH, 40, mapOf(StatType.STR to 9, StatType.VIT to 8), "Mahkota sisik Gargantua. Boss utama Dataran Meja Batu."),
        // ---------------- Ngarai Angin ----------------
        u("u_sand_quiver", "Tabung Panah Pasir", EquipSlot.SHIELD, Rarity.LEGENDARY, 36, mapOf(StatType.DEX to 8), "Panah melesat secepat badai pasir."),
        u("u_taurus_hammer", "Palu Komandan Taurus", EquipSlot.WEAPON, Rarity.LEGENDARY, 38, mapOf(StatType.STR to 8, StatType.VIT to 4), "Palu perang komandan taurus."),
        u("u_scorpion_whip", "Cambuk Ekor Ratu", EquipSlot.WEAPON, Rarity.LEGENDARY, 40, mapOf(StatType.DEX to 7, StatType.AGI to 5), "Ruas ekor Ratu Kalajengking."),
        // ---------------- Rawa Kabut ----------------
        u("u_venom_orb", "Orb Racun Rawa", EquipSlot.SHIELD, Rarity.LEGENDARY, 38, mapOf(StatType.INT to 9), "Orb hijau berisi kabut beracun."),
        u("u_mudscale_vest", "Rompi Sisik Lumpur", EquipSlot.ARMOR, Rarity.LEGENDARY, 40, mapOf(StatType.AGI to 6, StatType.DEX to 5), "Ringan dan licin seperti lumpur rawa."),
        u("u_mist_robe", "Jubah Kabut", EquipSlot.ARMOR, Rarity.LEGENDARY, 42, mapOf(StatType.INT to 10, StatType.VIT to 3), "Jubah yang menyatu dengan kabut."),
        // ---------------- Lembah Taran ----------------
        u("u_blackhide_boots", "Sepatu Kulit Hitam", EquipSlot.BOOTS, Rarity.LEGENDARY, 40, mapOf(StatType.VIT to 5, StatType.AGI to 5), "Dari kulit Banteng Hitam."),
        u("u_taran_amulet", "Kalung Desa Taran", EquipSlot.ACCESSORY, Rarity.LEGENDARY, 42, mapOf(StatType.LUK to 8, StatType.INT to 4), "Pusaka desa yang dirampas taurus."),
        u("u_general_cleaver", "Golok Jenderal Taurus", EquipSlot.WEAPON, Rarity.LEGENDARY, 44, mapOf(StatType.STR to 11), "Golok lebar Jenderal Taurus."),
        // ---------------- Jurang Kristal ----------------
        u("u_crystal_earring", "Anting Kristal", EquipSlot.ACCESSORY, Rarity.LEGENDARY, 43, mapOf(StatType.DEX to 7, StatType.LUK to 5), "Berdenyut seirama jurang."),
        u("u_horn_shield", "Perisai Tanduk", EquipSlot.SHIELD, Rarity.LEGENDARY, 45, mapOf(StatType.VIT to 10), "Perisai benteng tanduk taurus."),
        u("u_gem_staff", "Tongkat Permata", EquipSlot.WEAPON, Rarity.LEGENDARY, 46, mapOf(StatType.INT to 12), "Permata basilisk di ujung tongkat."),
        u("u_nerakhan_bow", "Busur Basilisk Kristal", EquipSlot.WEAPON, Rarity.MYTH, 48, mapOf(StatType.DEX to 13, StatType.AGI to 5), "Busur dari tulang Nerakhan. Boss utama Jurang Kristal."),
        // ---------------- Labirin Taurus ----------------
        u("u_gatekeeper_helm", "Helm Penjaga Gerbang", EquipSlot.HEAD, Rarity.MYTH, 47, mapOf(StatType.VIT to 9, StatType.STR to 5), "Helm bertanduk penjaga labirin."),
        u("u_bull_plate", "Zirah Banteng", EquipSlot.ARMOR, Rarity.MYTH, 49, mapOf(StatType.VIT to 12), "Pelat tebal taurus berzirah."),
        u("u_taurus_tome", "Buku Rune Taurus", EquipSlot.SHIELD, Rarity.MYTH, 50, mapOf(StatType.INT to 12), "Rune perang dukun taurus."),
        u("u_asterion_axe", "Kapak Asterion", EquipSlot.WEAPON, Rarity.GOD, 52, mapOf(StatType.STR to 16, StatType.VIT to 8), "Kapak kembar Raja Taurus. Boss lantai Floor 2."),
        // ================= Floor 3: Wilwatikta =================
        // ---------------- Rimba Menara ----------------
        u("u_nectar_charm", "Jimat Nektar Nepenthes", EquipSlot.ACCESSORY, Rarity.MYTH, 51, mapOf(StatType.VIT to 8, StatType.INT to 5), "Nektar manis yang membekukan waktu sesaat."),
        u("u_wisp_lantern", "Inti Lentera Roh", EquipSlot.SHIELD, Rarity.MYTH, 53, mapOf(StatType.INT to 13), "Roh hutan yang terkurung di kaca."),
        u("u_towerbark_mail", "Zirah Kulit Pohon Menara", EquipSlot.ARMOR, Rarity.MYTH, 54, mapOf(StatType.VIT to 13), "Kulit kayu sekeras besi."),
        // ---------------- Tebing Air Terjun ----------------
        u("u_spray_boots", "Sepatu Percik Air Terjun", EquipSlot.BOOTS, Rarity.MYTH, 54, mapOf(StatType.AGI to 10, StatType.DEX to 4), "Licin seperti batu di bawah air terjun."),
        u("u_cliffweb_bow", "Busur Jaring Tebing", EquipSlot.WEAPON, Rarity.MYTH, 56, mapOf(StatType.DEX to 14, StatType.AGI to 5), "Tali busur dari sutra laba-laba tebing."),
        u("u_gargoyle_helm", "Helm Gargoyle", EquipSlot.HEAD, Rarity.MYTH, 57, mapOf(StatType.VIT to 10, StatType.STR to 5), "Bertanduk batu, berat namun kokoh."),
        // ---------------- Padang Bulan ----------------
        u("u_moonstone_ring", "Cincin Batu Bulan", EquipSlot.ACCESSORY, Rarity.MYTH, 57, mapOf(StatType.INT to 9, StatType.DEX to 6), "Bersinar terang saat bulan purnama."),
        u("u_moor_robe", "Jubah Kabut Padang", EquipSlot.ARMOR, Rarity.MYTH, 58, mapOf(StatType.INT to 14), "Ditenun dari kabut padang bulan."),
        u("u_lunar_dagger", "Belati Sabit Bulan", EquipSlot.WEAPON, Rarity.MYTH, 59, mapOf(StatType.AGI to 14, StatType.DEX to 5), "Melengkung seperti bulan sabit."),
        u("u_selenaria_staff", "Tongkat Selenaria", EquipSlot.WEAPON, Rarity.MYTH, 62, mapOf(StatType.INT to 17, StatType.VIT to 5), "Tongkat roh bulan. Boss utama Padang Bulan."),
        // ---------------- Puncak Beku ----------------
        u("u_frost_mace", "Gada Es Abadi", EquipSlot.WEAPON, Rarity.MYTH, 59, mapOf(StatType.STR to 13, StatType.VIT to 6), "Tidak pernah mencair."),
        u("u_glacier_shield", "Perisai Gletser", EquipSlot.SHIELD, Rarity.MYTH, 60, mapOf(StatType.VIT to 14), "Bongkah gletser berlapis rune."),
        u("u_crystal_core", "Inti Golem Kristal", EquipSlot.SHIELD, Rarity.MYTH, 61, mapOf(StatType.INT to 12, StatType.VIT to 4), "Berdenyut seperti jantung."),
        // ---------------- Lembah Laba-laba ----------------
        u("u_silk_cloak", "Mantel Sutra Laba-laba", EquipSlot.ARMOR, Rarity.MYTH, 61, mapOf(StatType.AGI to 12, StatType.DEX to 4), "Ringan dan nyaris tak terlihat."),
        u("u_venom_whip", "Cambuk Taring Racun", EquipSlot.WEAPON, Rarity.MYTH, 62, mapOf(StatType.DEX to 12, StatType.AGI to 6), "Ujungnya meneteskan bisa."),
        u("u_broodmother_eye", "Mata Ratu Sarang", EquipSlot.ACCESSORY, Rarity.MYTH, 63, mapOf(StatType.DEX to 9, StatType.INT to 7), "Delapan mata yang melihat segalanya."),
        // ---------------- Hutan Peri Gelap ----------------
        u("u_darkelf_sword", "Pedang Peri Gelap", EquipSlot.WEAPON, Rarity.MYTH, 63, mapOf(StatType.STR to 13, StatType.AGI to 7), "Bilah hitam berkilau ungu."),
        u("u_shadow_quiver", "Tabung Panah Bayangan", EquipSlot.SHIELD, Rarity.MYTH, 64, mapOf(StatType.DEX to 13), "Anak panah muncul dari bayangan."),
        u("u_elfwood_boots", "Sepatu Hutan Abadi", EquipSlot.BOOTS, Rarity.MYTH, 64, mapOf(StatType.AGI to 11, StatType.VIT to 5), "Langkah tanpa suara."),
        u("u_kalvorn_plate", "Zirah Komandan Kalvorn", EquipSlot.ARMOR, Rarity.GOD, 67, mapOf(StatType.VIT to 16, StatType.STR to 6), "Zirah komandan peri gelap. Boss utama Hutan Peri Gelap."),
        // ---------------- Labirin Akar ----------------
        u("u_root_helm", "Helm Akar Membatu", EquipSlot.HEAD, Rarity.MYTH, 67, mapOf(StatType.VIT to 12, StatType.STR to 5), "Akar yang mengeras jadi batu."),
        u("u_moss_mail", "Zirah Rantai Lumut", EquipSlot.ARMOR, Rarity.MYTH, 69, mapOf(StatType.VIT to 15), "Rantai berlumut yang memulihkan diri."),
        u("u_druid_tome", "Buku Druid Terlarang", EquipSlot.SHIELD, Rarity.MYTH, 70, mapOf(StatType.INT to 15), "Mantra yang membangunkan pohon."),
        u("u_nerius_staff", "Tongkat Nerius", EquipSlot.WEAPON, Rarity.GOD, 72, mapOf(StatType.INT to 19, StatType.VIT to 9), "Ranting jantung Raja Treant. Boss lantai Floor 3."),
        u("u_nerius_greatsword", "Pedang Akar Nerius", EquipSlot.WEAPON, Rarity.GOD, 72, mapOf(StatType.STR to 19, StatType.VIT to 9), "Pedang dari akar jantung Raja Treant. Boss lantai Floor 3."),
        // ================= Floor 4: Sriwijaya =================
        // ---------------- Karang Dangkal ----------------
        u("u_coral_shield", "Perisai Koral Raja", EquipSlot.SHIELD, Rarity.MYTH, 71, mapOf(StatType.VIT to 17), "Tumbuh sendiri bila retak."),
        u("u_jelly_orb", "Orb Ubur-ubur", EquipSlot.SHIELD, Rarity.MYTH, 74, mapOf(StatType.INT to 17), "Berdenyut mengikuti arus."),
        u("u_ironshell_mail", "Zirah Rantai Cangkang Besi", EquipSlot.ARMOR, Rarity.MYTH, 77, mapOf(StatType.VIT to 17, StatType.STR to 3), "Cangkang kepiting ditempa jadi rantai."),
        // ---------------- Laguna Teratai ----------------
        u("u_lagoon_ring", "Cincin Penari Laguna", EquipSlot.ACCESSORY, Rarity.MYTH, 76, mapOf(StatType.AGI to 9, StatType.LUK to 7), "Beriak seperti permukaan air."),
        u("u_lotus_plate", "Zirah Teratai", EquipSlot.ARMOR, Rarity.MYTH, 79, mapOf(StatType.VIT to 18), "Kelopak teratai sekeras baja."),
        u("u_tide_staff", "Tongkat Pendeta Pasang", EquipSlot.WEAPON, Rarity.MYTH, 82, mapOf(StatType.INT to 20, StatType.VIT to 5), "Memanggil air dari udara."),
        // ---------------- Hutan Bakau ----------------
        u("u_mangrove_sword", "Pedang Bakau", EquipSlot.WEAPON, Rarity.MYTH, 80, mapOf(StatType.STR to 19, StatType.DEX to 5), "Akar bakau yang lurus sempurna."),
        u("u_mudclaw_mace", "Gada Capit Lumpur", EquipSlot.WEAPON, Rarity.MYTH, 83, mapOf(StatType.STR to 17, StatType.VIT to 8), "Capit kepiting di ujung gagang."),
        u("u_mangrove_whip", "Cambuk Ular Bakau", EquipSlot.WEAPON, Rarity.MYTH, 86, mapOf(StatType.AGI to 19, StatType.DEX to 6), "Lentur dan berbisa."),
        // ---------------- Teluk Kapal Karam ----------------
        u("u_corsair_dagger", "Belati Perompak", EquipSlot.WEAPON, Rarity.MYTH, 82, mapOf(StatType.AGI to 19, StatType.LUK to 6), "Pernah milik kapten yang tenggelam."),
        u("u_hold_core", "Inti Lentera Palka", EquipSlot.SHIELD, Rarity.MYTH, 85, mapOf(StatType.INT to 18, StatType.DEX to 3), "Menyala di dasar laut."),
        u("u_cannoneer_helm", "Helm Juru Meriam", EquipSlot.HEAD, Rarity.MYTH, 87, mapOf(StatType.VIT to 15, StatType.STR to 6), "Berbau mesiu dan garam."),
        u("u_dagan_claymore", "Pedang Kapten Dagan", EquipSlot.WEAPON, Rarity.GOD, 90, mapOf(StatType.STR to 22, StatType.VIT to 8), "Pedang komando kapal hantu. Boss utama Teluk Kapal Karam."),
        // ---------------- Lembah Mutiara ----------------
        u("u_pearl_amulet", "Jimat Mutiara", EquipSlot.ACCESSORY, Rarity.MYTH, 86, mapOf(StatType.INT to 10, StatType.VIT to 8), "Mutiara sebesar kepalan tangan."),
        u("u_pearl_bow", "Busur Mutiara", EquipSlot.WEAPON, Rarity.MYTH, 89, mapOf(StatType.DEX to 20, StatType.AGI to 6), "Busur dari tulang ikan raksasa."),
        u("u_ancient_shell", "Perisai Tempurung Purba", EquipSlot.SHIELD, Rarity.MYTH, 92, mapOf(StatType.VIT to 20), "Tempurung kura-kura berusia seribu tahun."),
        // ---------------- Tebing Badai ----------------
        u("u_thunder_dagger", "Belati Guntur", EquipSlot.WEAPON, Rarity.MYTH, 90, mapOf(StatType.AGI to 21, StatType.DEX to 6), "Meninggalkan jejak kilat."),
        u("u_storm_robe", "Jubah Badai", EquipSlot.ARMOR, Rarity.MYTH, 93, mapOf(StatType.INT to 21), "Ditenun dari awan hujan."),
        u("u_blackreef_boots", "Sepatu Karang Hitam", EquipSlot.BOOTS, Rarity.MYTH, 96, mapOf(StatType.AGI to 16, StatType.VIT to 6), "Tidak tergelincir di batu basah."),
        u("u_raijura_staff", "Tongkat Raijura", EquipSlot.WEAPON, Rarity.GOD, 98, mapOf(StatType.INT to 24, StatType.VIT to 8), "Tanduk naga badai. Boss utama Tebing Badai."),
        // ---------------- Labirin Pasang ----------------
        u("u_tideguard_shield", "Perisai Penjaga Pasang", EquipSlot.SHIELD, Rarity.MYTH, 96, mapOf(StatType.VIT to 21), "Menahan gelombang."),
        u("u_tidemage_orb", "Orb Penyihir Pasang", EquipSlot.SHIELD, Rarity.MYTH, 99, mapOf(StatType.INT to 21), "Berisi laut mini."),
        u("u_abyss_mail", "Zirah Rantai Palung", EquipSlot.ARMOR, Rarity.MYTH, 101, mapOf(StatType.VIT to 20, StatType.DEX to 4), "Ditempa di dasar palung."),
        u("u_thalassa_greatsword", "Pedang Besar Ratu Pasang", EquipSlot.WEAPON, Rarity.GOD, 102, mapOf(StatType.STR to 25, StatType.VIT to 13), "Senjata Ratu Pasang. Boss lantai Floor 4."),
        // ================= Floor 6: Tambora =================
        // ---------------- Padang Abu ----------------
        u("u_ash_ring", "Cincin Abu", EquipSlot.ACCESSORY, Rarity.MYTH, 125, mapOf(StatType.VIT to 14, StatType.LUK to 12), "Hangat seperti bara yang tertimbun."),
        u("u_ghost_sword", "Pedang Arwah Prajurit", EquipSlot.WEAPON, Rarity.MYTH, 128, mapOf(StatType.STR to 28, StatType.AGI to 7), "Dingin di tangan, berat oleh sumpah."),
        u("u_charhide_vest", "Rompi Kulit Arang", EquipSlot.ARMOR, Rarity.MYTH, 130, mapOf(StatType.AGI to 27, StatType.VIT to 5), "Sisik komodo yang tidak bisa terbakar."),
        // ---------------- Kawah Belerang ----------------
        u("u_sulfur_orb", "Orb Belerang", EquipSlot.SHIELD, Rarity.MYTH, 130, mapOf(StatType.INT to 28), "Kristal kuning yang berasap."),
        u("u_acid_dagger", "Belati Asam", EquipSlot.WEAPON, Rarity.MYTH, 133, mapOf(StatType.AGI to 30, StatType.DEX to 8), "Meneteskan air danau kawah."),
        u("u_brimstone_mace", "Gada Belerang", EquipSlot.WEAPON, Rarity.MYTH, 136, mapOf(StatType.STR to 27, StatType.VIT to 12), "Meledakkan percikan kuning tiap pukulan."),
        // ---------------- Desa Terkubur ----------------
        u("u_gravekeeper_staff", "Tongkat Juru Kunci", EquipSlot.WEAPON, Rarity.MYTH, 135, mapOf(StatType.INT to 31, StatType.VIT to 8), "Membuka pintu yang lama terkubur."),
        u("u_buried_shield", "Perisai Arca Terkubur", EquipSlot.SHIELD, Rarity.MYTH, 138, mapOf(StatType.VIT to 31), "Serpihan arca berusia ratusan tahun."),
        u("u_well_amulet", "Jimat Sumur Tua", EquipSlot.ACCESSORY, Rarity.MYTH, 141, mapOf(StatType.INT to 15, StatType.LUK to 12), "Api biru menyala di dalamnya."),
        // ---------------- Sungai Lahar ----------------
        u("u_crater_plate", "Zirah Mulut Kawah", EquipSlot.ARMOR, Rarity.MYTH, 141, mapOf(StatType.VIT to 31), "Pelat basal yang masih panas."),
        u("u_flame_bow", "Busur Lidah Api", EquipSlot.WEAPON, Rarity.MYTH, 144, mapOf(StatType.DEX to 31, StatType.AGI to 9), "Anak panahnya menyala sendiri."),
        u("u_obsidian_boots", "Sepatu Obsidian", EquipSlot.BOOTS, Rarity.MYTH, 146, mapOf(StatType.AGI to 24, StatType.VIT to 9), "Bisa menginjak lahar yang membeku."),
        u("u_agnirana_mace", "Gada Agnirana", EquipSlot.WEAPON, Rarity.GOD, 148, mapOf(StatType.STR to 35, StatType.VIT to 15), "Jantung raksasa lahar. Boss utama Sungai Lahar."),
        // ---------------- Candi Seribu Arca ----------------
        u("u_left_guard_helm", "Helm Dwarapala Kiri", EquipSlot.HEAD, Rarity.MYTH, 146, mapOf(StatType.VIT to 24, StatType.STR to 9), "Penjaga sisi matahari terbenam."),
        u("u_ashpriest_robe", "Jubah Pendeta Abu", EquipSlot.ARMOR, Rarity.MYTH, 149, mapOf(StatType.INT to 32), "Ditenun dari doa dan abu."),
        u("u_right_guard_mail", "Zirah Rantai Dwarapala Kanan", EquipSlot.ARMOR, Rarity.MYTH, 152, mapOf(StatType.VIT to 28, StatType.DEX to 7), "Penjaga sisi matahari terbit."),
        // ---------------- Kaldera Tambora ----------------
        u("u_kawah_whip", "Cambuk Naga Kawah", EquipSlot.WEAPON, Rarity.MYTH, 152, mapOf(StatType.AGI to 32, StatType.DEX to 9), "Ekor naga kawah yang tidak pernah padam."),
        u("u_eruption_axe", "Kapak Letusan", EquipSlot.WEAPON, Rarity.MYTH, 156, mapOf(StatType.STR to 34, StatType.VIT to 9), "Bergemuruh sebelum menghantam."),
        u("u_warlord_ring", "Cincin Arwah Panglima", EquipSlot.ACCESSORY, Rarity.MYTH, 157, mapOf(StatType.STR to 16, StatType.VIT to 12), "Seribu prajurit berbisik di dalamnya."),
        u("u_ranggawesi_greatsword", "Pedang Besar Rangga Wesi", EquipSlot.WEAPON, Rarity.GOD, 159, mapOf(StatType.STR to 38, StatType.VIT to 16), "Pedang senapati terakhir Tambora. Boss utama Kaldera Tambora."),
        // ---------------- Labirin Kenangan ----------------
        u("u_memory_shield", "Perisai Kenangan", EquipSlot.SHIELD, Rarity.MYTH, 157, mapOf(StatType.VIT to 35), "Permukaannya memantulkan masa lalu."),
        u("u_weeping_orb", "Orb Tangis Tambora", EquipSlot.SHIELD, Rarity.MYTH, 159, mapOf(StatType.INT to 35), "Terdengar tangis bila didekatkan ke telinga."),
        u("u_primal_mail", "Zirah Rantai Purba", EquipSlot.ARMOR, Rarity.MYTH, 160, mapOf(StatType.VIT to 31, StatType.STR to 8), "Sisik komodo pertama."),
        u("u_malvegar_staff", "Tongkat Raja Abu", EquipSlot.WEAPON, Rarity.GOD, 162, mapOf(StatType.INT to 40, StatType.VIT to 18), "Tongkat kekuasaan Malvegar. Boss lantai Floor 6."),
        // ================= Floor 5: Daha =================
        // ---------------- Padang Bayang ----------------
        u("u_shadow_ring", "Cincin Bayang Mundur", EquipSlot.ACCESSORY, Rarity.MYTH, 80, mapOf(StatType.AGI to 10, StatType.LUK to 9), "Bayangannya selalu satu langkah di belakang."),
        u("u_noon_sword", "Pedang Tengah Hari", EquipSlot.WEAPON, Rarity.MYTH, 83, mapOf(StatType.STR to 21, StatType.AGI to 6), "Tidak punya bayangan saat matahari tegak."),
        u("u_dalang_vest", "Rompi Dalang", EquipSlot.ARMOR, Rarity.MYTH, 84, mapOf(StatType.AGI to 20, StatType.VIT to 4), "Tali-tali halus menarik gerak pemakainya."),
        // ---------------- Hutan Roda Gigi ----------------
        u("u_feller_axe", "Kapak Penebang Jati", EquipSlot.WEAPON, Rarity.MYTH, 86, mapOf(StatType.STR to 22, StatType.VIT to 6), "Mata kapaknya bergerigi seperti roda."),
        u("u_rust_bow", "Busur Tembaga Karat", EquipSlot.WEAPON, Rarity.MYTH, 89, mapOf(StatType.DEX to 22, StatType.AGI to 6), "Ditekuk dari tulang sayap garuda."),
        u("u_kelir_helm", "Helm Senapati Kelir", EquipSlot.HEAD, Rarity.MYTH, 92, mapOf(StatType.VIT to 18, StatType.STR to 6), "Gelung perang seorang senapati wayang."),
        // ---------------- Telaga Kamandanu ----------------
        u("u_holy_orb", "Orb Air Suci", EquipSlot.SHIELD, Rarity.MYTH, 92, mapOf(StatType.INT to 22), "Air telaga yang tidak pernah tumpah."),
        u("u_lake_dagger", "Belati Telaga", EquipSlot.WEAPON, Rarity.MYTH, 95, mapOf(StatType.AGI to 22, StatType.DEX to 6), "Bilahnya memantulkan wajah esok hari."),
        u("u_tirta_shield", "Perisai Penjaga Tirta", EquipSlot.SHIELD, Rarity.MYTH, 98, mapOf(StatType.VIT to 24), "Dipahat dari batu pancuran."),
        // ---------------- Gurun Waktu ----------------
        u("u_sandking_plate", "Zirah Raja Pasir", EquipSlot.ARMOR, Rarity.MYTH, 98, mapOf(StatType.VIT to 24), "Pasir emas mengalir di sela pelatnya."),
        u("u_dune_whip", "Cambuk Garuda Gurun", EquipSlot.WEAPON, Rarity.MYTH, 101, mapOf(StatType.AGI to 23, StatType.DEX to 7), "Berdesis seperti pasir jatuh."),
        u("u_dune_mace", "Gada Buto Gurun", EquipSlot.WEAPON, Rarity.MYTH, 102, mapOf(StatType.STR to 22, StatType.VIT to 9), "Berat seperti seribu tahun."),
        u("u_candrakala_mace", "Gada Candrakala", EquipSlot.WEAPON, Rarity.GOD, 104, mapOf(StatType.STR to 27, StatType.VIT to 12), "Menghentikan detak jantung lawan sekejap. Boss utama Gurun Waktu."),
        // ---------------- Pustaka Ramalan ----------------
        u("u_forbidden_staff", "Tongkat Jilid Terlarang", EquipSlot.WEAPON, Rarity.MYTH, 104, mapOf(StatType.INT to 25, StatType.VIT to 6), "Halamannya terbuka sendiri saat merapal."),
        u("u_scribe_robe", "Jubah Juru Tulis", EquipSlot.ARMOR, Rarity.MYTH, 107, mapOf(StatType.INT to 25), "Tintanya belum pernah kering."),
        u("u_prophecy_amulet", "Jimat Ramalan Ketujuh", EquipSlot.ACCESSORY, Rarity.MYTH, 110, mapOf(StatType.INT to 12, StatType.LUK to 10), "Tertulis nama pemakainya sejak seribu tahun lalu."),
        // ---------------- Menara Candrasengkala ----------------
        u("u_bell_shield", "Perisai Lonceng", EquipSlot.SHIELD, Rarity.MYTH, 110, mapOf(StatType.VIT to 26), "Berdentang tiap menahan pukulan."),
        u("u_lever_greatsword", "Pedang Besar Pengungkit", EquipSlot.WEAPON, Rarity.MYTH, 113, mapOf(StatType.STR to 26, StatType.VIT to 7), "Dulu tuas penggerak menara jam."),
        u("u_tower_boots", "Sepatu Penjaga Menara", EquipSlot.BOOTS, Rarity.MYTH, 114, mapOf(StatType.AGI to 20, StatType.VIT to 7), "Langkahnya tepat satu detik."),
        u("u_mahapatih_axe", "Kapak Mahapatih Jam", EquipSlot.WEAPON, Rarity.GOD, 116, mapOf(StatType.STR to 29, StatType.VIT to 13), "Bilah bandul menara jam besar. Boss utama Menara Candrasengkala."),
        // ---------------- Labirin Roda Waktu ----------------
        u("u_second_dagger", "Belati Detik", EquipSlot.WEAPON, Rarity.MYTH, 114, mapOf(StatType.AGI to 26, StatType.DEX to 8), "Menusuk sebelum ditarik."),
        u("u_minute_mail", "Zirah Rantai Menit", EquipSlot.ARMOR, Rarity.MYTH, 118, mapOf(StatType.VIT to 25, StatType.DEX to 6), "Enam puluh mata rantai, satu untuk tiap detik."),
        u("u_century_ring", "Cincin Abad", EquipSlot.ACCESSORY, Rarity.MYTH, 120, mapOf(StatType.STR to 13, StatType.VIT to 10), "Seratus tahun dalam satu lingkaran."),
        u("u_kala_greatsword", "Pedang Besar Batara Kala", EquipSlot.WEAPON, Rarity.GOD, 122, mapOf(StatType.STR to 30, StatType.VIT to 14), "Bilah yang pernah menelan matahari. Boss lantai Floor 5."),
        // ---------------- Colosseum ----------------
        u("u_champion_belt", "Sabuk Juara Colosseum", EquipSlot.ACCESSORY, Rarity.LEGENDARY, -73, mapOf(StatType.STR to 3, StatType.AGI to 3, StatType.VIT to 3), "Hadiah juara arena."),
    )
}
