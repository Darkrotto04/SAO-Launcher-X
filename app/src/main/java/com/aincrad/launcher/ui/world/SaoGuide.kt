package com.aincrad.launcher.ui.world

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.ClassRanks
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.theme.SaoTypography

private data class GuideTopic(val title: String, val body: (CharacterState, WorldArea) -> String)

private val TOPICS = listOf(
    GuideTopic("Dunia SAO") { _, city ->
        "Selamat datang di Aincrad, kastil melayang dengan 100 lantai. Kamu sekarang di ${city.label}, lantai 1.\n\n" +
            "Setiap lantai punya kota, padang, hutan dan sarang monster. Kalahkan Floor Boss di sarang terdalam untuk membuka tangga ke lantai berikutnya. " +
            "Dunia ini terus bertambah: lantai 2 Medang terbuka setelah Kobold Chieftain jatuh."
    },
    GuideTopic("Kontrol") { _, _ ->
        "• Geser joystick kiri atau ketuk tanah untuk berjalan.\n" +
            "• Ketuk NPC untuk bicara. Ketuk monster di field untuk menyerang.\n" +
            "• Tombol kanan bawah: serangan, skill kelas, skill tambahan, dan AUTO.\n" +
            "• Kaca pembesar: zoom kamera. Ikon peta: peta kota/World Map. Ikon orang: status & inventori.\n" +
            "• Tombol kuda di field: naik/turun tunggangan.\n• Dunia 3D: satu jari memutar kamera, cubit dua jari untuk zoom, geser dua jari searah untuk menggeser kamera.\n" +
            "• Dunia 3D: tahan tombol perisai untuk bertahan. Serangan di atas batas tahan membuatmu terpental."
    },
    GuideTopic("Level & Stat") { c, _ ->
        "EXP didapat dari monster, quest, bonus login harian, dan membuka aplikasi di HP (+2, maks 100/hari).\n\n" +
            "Tiap naik level kamu dapat 3 poin atribut (sekarang: ${c.statPoints} poin).\n" +
            "• STR: serangan fisik.  • AGI: kecepatan & pertahanan.\n• VIT: HP & pertahanan.  • INT: MP & sihir.\n• DEX: kritikal & serangan.  • LUK: peluang drop."
    },
    GuideTopic("Equipment") { _, _ ->
        "Equipment punya tier material (Bronze → Iron → Steel → Mithril → Adamant → Celestial) dan kualitas " +
            "Common, Rare, Epic, Legendary, Myth, God. Kualitas God hanya ada di tier 5–6 (Benteng Tumapel).\n\n" +
            "Di Inventori, ketuk kotak item untuk melihat perbandingan: ▲ hijau = lebih kuat dari yang kamu pakai, ▼ merah = lebih lemah. " +
            "Tombol OPTIMIZE memakai item terbaik secara otomatis."
    },
    GuideTopic("Kota & NPC") { _, _ ->
        "Setiap kota punya:\n• Tetua: quest & hadiah.\n• Pandai Besi: senjata & armor.\n• Alkemis: potion.\n" +
            "• Saudagar: jual barang, premium, kode kupon.\n• Kandang: tunggangan sampai Naga.\n" +
            "• Guru Kelas: naik kelas.\n• Penjaga Gerbang: Colosseum, Floor Boss, field.\n\n" +
            "Kota: Sunda Land (awal), Pelabuhan Hujung Galuh (timur), Desa Tarik (hutan utara), Benteng Tumapel (barat)."
    },
    GuideTopic("Perjalanan") { _, _ ->
        "Floor 1 terbagi menjadi 8 area open world terpisah. Tiap area punya 3 mini boss (drop item unik), " +
            "dan boss utama ada di Reruntuhan Kuno, Bukit Tembaga dan Labirin Kobold.\n\n" +
            "Pindah area lewat GATE bercahaya di tepi peta: label di atasnya menunjukkan tujuan. Berdiri di lingkaran gate sebentar untuk masuk.\n\n" +
            "Di World Map, pilih tujuan lalu JALAN KE SINI: karaktermu berjalan otomatis melewati gate. Kota yang sudah ditemukan bisa di-TELEPORT."
    },
    GuideTopic("Quest") { _, _ ->
        "Quest dibagi 3:\n" +
            "• Main Story (tanda ! emas): dari Tetua di kota mana saja.\n" +
            "• Side Story (tanda ! biru): dari warga kota, maks 20 quest aktif.\n" +
            "• Special Story: tidak ditandai di mana pun. Dengarkan cerita warga sampai habis; kadang percakapan yang tampak selesai masih menyimpan sesuatu.\n\n" +
            "Save point: sentuh altar bercahaya di kota atau area field. Saat login lagi, kamu muncul di altar terakhir. Di labirin, pintu masuk dan altar di depan ruang boss tersimpan sendiri.\n\n" +
            "Saat tumbang, kamu bisa bangkit di tempat dengan Revive Scroll (dijual Alkemis dan Saudagar) atau Gold 3x harganya."
    },
    GuideTopic("Jual Beli") { _, _ ->
        "Toko NPC: barang mereka di kiri, tasmu di kanan. Ketuk barang di tas untuk menjual. Salah jual? Tab BELI KEMBALI.\n\n" +
            "Mall: beli potion, paket hemat, dan barang Diamond dari mana saja.\n\n" +
            "Dagang: jual isi tas dari mana saja. Di luar kota ada ongkos kurir 20%, di dalam kota tidak.\n\n" +
            "Balai Lelang: harga lebih tinggi, tetapi menunggu pembeli 12 sampai 48 jam. Potongan 5% saat laku. Hasilnya diambil di tab HASIL.\n\n" +
            "Gudang Kota: simpan barang dan Gold untuk semua karakter di akunmu. Slot dan batas Gold bisa ditingkatkan."
    },
    GuideTopic("Kelas") { c, _ ->
        val en = com.aincrad.launcher.ui.i18n.L.isEn
        val br = com.aincrad.launcher.domain.model.ClassBranch.of(c.charClass)
        (if (en) "Your class: ${c.className} (rank ${c.classRank}/${ClassRanks.MAX_RANK}).\n\n" else "Kelasmu: ${c.className} (tingkat ${c.classRank}/${ClassRanks.MAX_RANK}).\n\n") +
            (if (en) "At rank 2 choose a branch:\n" else "Di rank 2 pilih cabang:\n") +
            br.joinToString("\n") { b -> "• ${b.names.joinToString(" → ")} (${b.role.label}): ${b.skillName}" } + "\n" +
            ClassRanks.requirements.entries.joinToString("\n") { (r, req) -> "• Rank $r: LV ${req.first}, ${formatAmount(req.second)} Gold" } +
            (if (en) "\n\nVisit the Class Master in town to class up. Race and base class can't be changed; to try another, create a character in a new slot."
            else "\n\nTemui Guru Kelas di kota untuk naik kelas. Ras dan kelas dasar tidak bisa diganti; untuk mencoba yang lain, buat karakter di slot baru.")
    },
    GuideTopic("Tas & Buff") { c, _ ->
        "Tas mulai 60 slot dan bisa diperluas 20 slot sekali beli dari panel TAS (sekarang ${c.bagCapacity}). Tab tas baru terbuka tiap 24 slot.\n\n" +
            "Slot buff aktif: ${c.buffSlots} (bertambah tiap 10 level). Buff datang dari ras, kelas, tunggangan dan berkah harian."
    },
)

/** Topik Pemandu untuk dunia 3D (judul, isi), sudah diterjemahkan. */
fun guideTopics3d(c: CharacterState, city: WorldArea): List<Pair<String, String>> =
    TOPICS.map { com.aincrad.launcher.ui.i18n.tr(it.title).uppercase() to com.aincrad.launcher.ui.i18n.tr(it.body(c, city)) }

/** Isi dialog NPC Pemandu: topik tutorial & penjelasan dunia. */
@Composable
internal fun GuideContent(character: CharacterState, city: WorldArea) {
    var topic by remember { mutableIntStateOf(0) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TOPICS.forEachIndexed { i, t ->
            Text(
                t.title.uppercase(),
                style = SaoTypography.chip,
                color = if (i == topic) Color(0xFF0B1424) else Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (i == topic) Color(0xFF81D4FA) else Color.White.copy(alpha = 0.1f))
                    .clickable { topic = i }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState())) {
        Text(
            TOPICS[topic].body(character, city),
            style = SaoTypography.dialogBody.copy(fontSize = 14.sp, lineHeight = 19.sp),
            color = Color.White,
        )
    }
}

/** Isi dialog NPC Guru Kelas: kelas dasar → 2 cabang job (rank 2-4), pilih cabang, naik kelas. */
@Composable
internal fun ClassMasterContent(character: CharacterState, onAdvance: () -> Unit, onChooseBranch: (String) -> Unit = {}) {
    val branches = com.aincrad.launcher.domain.model.ClassBranch.of(character.charClass)
    val current = character.chosenBranch ?: character.branch
    var view by remember { mutableStateOf(current ?: branches.first()) }
    val next = character.classRank + 1
    val req = ClassRanks.requirements[next]
    // Pohon: kelas dasar di kiri, dua cabang bertingkat di kanan
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .width(92.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (character.classRank == 1) Color(0x5581D4FA) else Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color(0xFF81D4FA), RoundedCornerShape(8.dp))
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("RANK 1", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            Text(character.charClass.label, style = SaoTypography.chip, color = Color.White, maxLines = 1)
        }
        Text(" › ", style = SaoTypography.panelTitle, color = Color.White.copy(alpha = 0.6f))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            branches.forEach { b ->
                val mine = b == current
                val sel = b == view
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) Color(b.color).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                        .border(if (sel) 2.dp else 1.dp, if (mine) Color(b.color) else Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .clickable { view = b }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(b.role.label.uppercase(), style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = Color(b.role.color), modifier = Modifier.width(58.dp))
                    b.names.forEachIndexed { i, n ->
                        val rank = i + 2
                        val reached = mine && character.classRank >= rank
                        Text(
                            n,
                            style = SaoTypography.chip.copy(fontSize = 11.sp),
                            color = if (reached) Color(b.color) else Color.White.copy(alpha = if (mine) 0.9f else 0.6f),
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        if (i < 2) Text("›", style = SaoTypography.chip, color = Color.White.copy(alpha = 0.4f))
                    }
                    if (mine) Text(" ✓", style = SaoTypography.chip, color = Color(b.color))
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    // Rincian cabang yang dilihat
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .padding(8.dp),
    ) {
        Text("${view.names.first().uppercase()} · ${view.role.label}", style = SaoTypography.chip, color = Color(view.color))
        Text(view.summary, style = SaoTypography.itemCaption, color = Color.White)
        Text("Pasif: ${view.passive}", style = SaoTypography.itemCaption, color = Color(0xFFB2FF59))
        Text("Skill cabang: ${view.skillName} — ${view.skillDescription} (MP ${view.skillMp}, CD ${view.skillCooldown.toInt()} dtk)", style = SaoTypography.itemCaption, color = Color(0xFFFFE082))
        Text("Rank 3: skill cabang cooldown -25% & lebih kuat · Skill dasar ${character.charClass.skillName} berkembang tiap rank (×1,25 / ×1,55 / ×1,9). Tiap rank membuka 2 skill job baru.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (view != character.chosenBranch) {
            val change = character.chosenBranch != null
            val ok = !change || character.col >= com.aincrad.launcher.domain.model.ClassBranch.CHANGE_COST
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(view.color).copy(alpha = if (ok) 0.35f else 0.12f))
                    .border(1.dp, Color(view.color), RoundedCornerShape(6.dp))
                    .clickable(enabled = ok) { onChooseBranch(view.name) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (change) "GANTI KE ${view.names.first().uppercase()} · ${formatAmount(com.aincrad.launcher.domain.model.ClassBranch.CHANGE_COST)}"
                    else "PILIH CABANG ${view.names.first().uppercase()} (GRATIS)",
                    style = SaoTypography.chip, color = Color.White, maxLines = 1,
                )
            }
        }
        if (req != null) {
            val needBranch = character.classRank == 1 && character.chosenBranch == null
            val trialOk = com.aincrad.launcher.domain.model.JobTrials.passed(character, next)
            val ok = !needBranch && trialOk && character.level >= req.first && character.col >= req.second
            val nextName = (character.chosenBranch ?: character.branch)?.names?.getOrNull(next - 2) ?: ClassRanks.name(character.charClass, next)
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (ok) Color(0xFF66BB6A).copy(alpha = 0.35f) else Color.Gray.copy(alpha = 0.25f))
                    .border(1.dp, if (ok) Color(0xFF66BB6A) else Color.Gray, RoundedCornerShape(6.dp))
                    .clickable(enabled = ok, onClick = onAdvance),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        needBranch -> "PILIH CABANG DULU"
                        !trialOk -> "UJIAN RANK $next BELUM SELESAI"
                        ok -> "NAIK KELAS → ${nextName.uppercase()}"
                        else -> "LV ${req.first} · ${formatAmount(req.second)} GOLD"
                    },
                    style = SaoTypography.chip, color = Color.White, maxLines = 1,
                )
            }
        }
    }
    if (req != null && !com.aincrad.launcher.domain.model.JobTrials.passed(character, next)) {
        val m = com.aincrad.launcher.domain.model.JobTrials.master(character.charClass)
        Text(
            "Naik ke Rank $next butuh ujian dari ${m.name} (${m.title}) di ${WorldArea.entries.firstOrNull { it.name == m.city }?.label ?: m.city}. Level saja tidak cukup.",
            style = SaoTypography.itemCaption, color = Color(0xFFFFAB91),
        )
    }
    if (req == null) Text("Kau telah mencapai puncak: ${character.className}. Legenda Aincrad menyebut namamu.", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
}

/** Aksi untuk gulungan skill & quest rahasia (diteruskan ke dialog NPC). */
data class SecretActions(
    val onBuyScroll: (String) -> Unit = {},
    val onSetSecond: (String) -> Unit = {},
    val onCode: (String) -> Unit = {},
    val onQuizPassed: () -> Unit = {},
    val onAwaken: (List<com.aincrad.launcher.domain.model.CharClass>) -> Unit = {},
    val onChooseBranch: (String) -> Unit = {},
)

/** Daftar gulungan skill di Guru Kelas: beli/pelajari & pasang ke tombol SKILL 2. */
@Composable
internal fun ScrollShop(character: CharacterState, actions: SecretActions) {
    val list = com.aincrad.launcher.domain.model.ScrollSkill.entries.filter { !it.isJob && (it.name in character.learnedScrolls || !it.secret && it.scrollFor(character)) }.sortedBy { it.tier?.ordinal }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        list.forEach { sk ->
            val learned = sk.name in character.learnedScrolls
            val active = sk in character.scrollSlots
            val c = Color(sk.element.color)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) c.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
                    .border(1.dp, c.copy(alpha = if (active) 1f else 0.5f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(c.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    Text(sk.element.label.take(1), style = SaoTypography.chip, color = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("${sk.label} · ${com.aincrad.launcher.ui.i18n.tr(sk.tier?.label ?: sk.element.label)}", style = SaoTypography.chip, color = Color.White)
                    Text(
                        "${sk.description} MP ${sk.mpCost} · CD ${sk.cooldown.toInt()} dtk · LV ${sk.level}",
                        style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f),
                    )
                }
                Spacer(Modifier.width(6.dp))
                val (label, color, enabled) = when {
                    active -> Triple("DIPASANG", Color(0xFF66BB6A), false)
                    learned -> Triple("PASANG", Color(0xFF81D4FA), true)
                    character.level < sk.level -> Triple("LV ${sk.level}", Color.Gray, false)
                    sk.diamond > 0 -> Triple(formatAmount(sk.diamond) + " D", Color(0xFF80DEEA), character.diamond >= sk.diamond)
                    else -> Triple(formatAmount(sk.price) + " G", Color(0xFFFFD54F), character.col >= sk.price)
                }
                Text(
                    label,
                    style = SaoTypography.chip,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(color.copy(alpha = if (enabled) 0.35f else 0.15f))
                        .border(1.dp, color, RoundedCornerShape(6.dp))
                        .clickable(enabled = enabled) { if (learned) actions.onSetSecond(sk.name) else actions.onBuyScroll(sk.name) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Tab dialog Guru Kelas: naik kelas atau gulungan skill. */
@Composable
internal fun ClassMasterTabs(character: CharacterState, onAdvance: () -> Unit, actions: SecretActions) {
    var tab by remember { mutableIntStateOf(0) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("NAIK KELAS", "GULUNGAN SKILL").forEachIndexed { i, t ->
            Text(
                t, style = SaoTypography.chip,
                color = if (i == tab) Color(0xFF0B1424) else Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (i == tab) Color(0xFF81D4FA) else Color.White.copy(alpha = 0.1f))
                    .clickable { tab = i }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    if (tab == 0) ClassMasterContent(character, onAdvance, actions.onChooseBranch) else ScrollShop(character, actions)
}

/**
 * Secret Job Black Knight di dialog Ksatria Hitam Zarek (Pelabuhan Hujung Galuh):
 * selesaikan 3 Special Story → ujian ingatan (kuis) → bangkit sebagai Black Knight (hybrid 2 kelas).
 */
@Composable
internal fun DarkKnightTrial(character: CharacterState, actions: SecretActions) {
    val sc = com.aincrad.launcher.domain.model.SecretClass
    if (character.secretStage >= sc.STAGE_AWAKENED) {
        Text("⚔ Kegelapan tunduk padamu: ${character.className}.", style = SaoTypography.itemCaption, color = Color(0xFFB388FF))
        return
    }
    val chain = com.aincrad.launcher.domain.model.SideQuests.of(com.aincrad.launcher.domain.model.SideQuests.DARK_KNIGHT)
    val done = chain.count { it.id in character.sideDone }
    Spacer(Modifier.height(6.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x55311B92))
            .border(1.dp, Color(0xFFB388FF), RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Text("SECRET JOB · BLACK KNIGHT", style = SaoTypography.chip, color = Color(0xFFB388FF))
        when (character.secretStage) {
            0 -> {
                if (done < chain.size) {
                    Text(
                        "\"Selesaikan ketiga Special Story-ku ($done/${chain.size}). Setelah itu, ujian terakhir menunggumu.\"",
                        style = SaoTypography.itemCaption, color = Color.White,
                    )
                } else {
                    Text("\"Kau telah menaklukkan kegelapan Floor 1. Siap menghadapi ujian terakhir?\"", style = SaoTypography.itemCaption, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF7E57C2))
                            .clickable { actions.onCode(sc.CODE) },
                        contentAlignment = Alignment.Center,
                    ) { Text("TERIMA UJIAN TERAKHIR", style = SaoTypography.chip, color = Color.White) }
                }
            }
            1 -> SecretQuiz(actions.onQuizPassed)
            else -> SecretAwaken(character, actions.onAwaken)
        }
    }
}

@Composable
private fun SecretQuiz(onPassed: () -> Unit) {
    val quiz = com.aincrad.launcher.domain.model.SecretClass.quiz
    var index by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableStateOf(false) }
    val q = quiz[index]
    Text("\"Ujian Ingatan Aincrad. Jawab semuanya dengan benar (${index + 1}/${quiz.size}).\"", style = SaoTypography.itemCaption, color = Color(0xFFB388FF))
    Spacer(Modifier.height(4.dp))
    Text(q.text, style = SaoTypography.chip, color = Color.White)
    Spacer(Modifier.height(6.dp))
    q.options.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 2.dp)) {
            row.forEach { opt ->
                Text(
                    opt,
                    style = SaoTypography.chip,
                    color = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .clickable {
                            if (q.options.indexOf(opt) == q.answer) {
                                wrong = false
                                if (index == quiz.lastIndex) onPassed() else index++
                            } else {
                                wrong = true
                                index = 0
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
    }
    if (wrong) Text("\"Salah. Ulangi dari awal.\" (Tanya Pemandu bila ragu.)", style = SaoTypography.itemCaption, color = Color(0xFFFF8A80))
}

@Composable
private fun SecretAwaken(character: CharacterState, onAwaken: (List<com.aincrad.launcher.domain.model.CharClass>) -> Unit) {
    val sc = com.aincrad.launcher.domain.model.SecretClass
    var picked by remember { mutableStateOf(listOf<com.aincrad.launcher.domain.model.CharClass>()) }
    val base = character.charClass
    Text(
        "\"Kau lulus. Black Knight menggabungkan ${sc.MAX_CLASSES} kelas. Butuh EXP 2x lebih banyak untuk naik level, poin mahir 2,5x, kuat dalam duel. Pilih ${sc.MAX_CLASSES - 1} kelas tambahan.\"",
        style = SaoTypography.itemCaption, color = Color.White,
    )
    Text(
        "Syarat: LV ${sc.MIN_LEVEL} (kamu ${character.level}) · ${formatAmount(sc.COST)} Gold (kamu ${formatAmount(character.col)})",
        style = SaoTypography.itemCaption, color = Color(0xFFFFD54F),
    )
    Spacer(Modifier.height(6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        com.aincrad.launcher.domain.model.CharClass.entries.forEach { c ->
            val isBase = c == base
            val sel = isBase || c in picked
            Text(
                c.label + if (isBase) " (dasar)" else "",
                style = SaoTypography.chip,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) Color(0xFF7E57C2) else Color.White.copy(alpha = 0.1f))
                    .clickable(enabled = !isBase) {
                        picked = if (c in picked) picked - c else if (picked.size < sc.MAX_CLASSES - 1) picked + c else picked
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    val ready = picked.isNotEmpty() && character.level >= sc.MIN_LEVEL && character.col >= sc.COST
    Box(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (ready) Color(0xFF7E57C2) else Color.Gray.copy(alpha = 0.3f))
            .clickable(enabled = ready) { onAwaken(picked) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (ready) "BANGKIT: BLACK KNIGHT (" + (listOf(base) + picked).joinToString("/") { it.label } + ")" else "PILIH KELAS & PENUHI SYARAT",
            style = SaoTypography.chip, color = Color.White, maxLines = 1,
        )
    }
}
