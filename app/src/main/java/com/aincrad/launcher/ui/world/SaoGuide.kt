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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
            "Dunia ini terus bertambah: lantai 2 Urbus terbuka setelah Kobold Chieftain jatuh."
    },
    GuideTopic("Kontrol") { _, _ ->
        "• Geser joystick kiri atau ketuk tanah untuk berjalan.\n" +
            "• Ketuk NPC untuk bicara. Ketuk monster di field untuk menyerang.\n" +
            "• Tombol kanan bawah: serangan, skill kelas, skill tambahan, dan AUTO.\n" +
            "• Kaca pembesar: zoom kamera. Ikon peta: peta kota/World Map. Ikon orang: status & inventori.\n" +
            "• Tombol kuda di field: naik/turun tunggangan."
    },
    GuideTopic("Level & Stat") { c, _ ->
        "EXP didapat dari monster, quest, bonus login harian, dan membuka aplikasi di HP (+2, maks 100/hari).\n\n" +
            "Tiap naik level kamu dapat 3 poin atribut (sekarang: ${c.statPoints} poin).\n" +
            "• STR: serangan fisik.  • AGI: kecepatan & pertahanan.\n• VIT: HP & pertahanan.  • INT: MP & sihir.\n• DEX: kritikal & serangan.  • LUK: peluang drop."
    },
    GuideTopic("Equipment") { _, _ ->
        "Equipment punya tier material (Bronze → Iron → Steel → Mithril → Adamant → Celestial) dan kualitas " +
            "Common, Rare, Epic, Legendary, Myth, God. Kualitas God hanya ada di tier 5–6 (Benteng Ironcrest).\n\n" +
            "Di Inventori, ketuk kotak item untuk melihat perbandingan: ▲ hijau = lebih kuat dari yang kamu pakai, ▼ merah = lebih lemah. " +
            "Tombol OPTIMIZE memakai item terbaik secara otomatis."
    },
    GuideTopic("Kota & NPC") { _, _ ->
        "Setiap kota punya:\n• Tetua: quest & hadiah.\n• Pandai Besi: senjata & armor.\n• Alkemis: potion.\n" +
            "• Saudagar: jual barang, premium, kode kupon.\n• Kandang: tunggangan sampai Naga.\n" +
            "• Guru Kelas: naik kelas.\n• Penjaga Gerbang: Colosseum, Floor Boss, field.\n\n" +
            "Kota: Dawnhold (awal), Pelabuhan Marisa (timur), Desa Sylvaria (hutan utara), Benteng Ironcrest (barat)."
    },
    GuideTopic("Perjalanan") { _, _ ->
        "Di World Map, pilih tujuan lalu PERGI. Karaktermu berjalan melewati setiap lokasi di rute.\n\n" +
            "Di setiap ruas jalan liar ada peluang ±22% dihadang monster (ambush). Menang atau kabur: lanjut dari titik itu. " +
            "Kalah: kamu bangun lagi di kota terakhir. Bawa potion dan jangan jalan terlalu jauh di atas levelmu."
    },
    GuideTopic("Kelas") { c, _ ->
        val names = ClassRanks.names(c.charClass)
        "Kelasmu: ${c.className} (tingkat ${c.classRank}/${ClassRanks.MAX_RANK}).\n\n" +
            "Jalur ${c.charClass.label}: " + names.joinToString(" → ") + ".\n" +
            ClassRanks.requirements.entries.joinToString("\n") { (r, req) -> "• ${names[r - 1]}: LV ${req.first}, ${formatAmount(req.second)} Gold" } +
            "\n\nTemui Guru Kelas di kota untuk naik kelas. Ras dan kelas dasar tidak bisa diganti; untuk mencoba yang lain, buat karakter di slot baru."
    },
    GuideTopic("Tas & Buff") { c, _ ->
        "Tas mulai 16 slot dan bertambah 4 slot tiap 5 level (sekarang ${c.bagCapacity}). Tab tas baru terbuka tiap 24 slot.\n\n" +
            "Slot buff aktif: ${c.buffSlots} (bertambah tiap 10 level). Buff datang dari ras, kelas, tunggangan dan berkah harian."
    },
)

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

/** Isi dialog NPC Guru Kelas: pohon kelas + tombol naik kelas. */
@Composable
internal fun ClassMasterContent(character: CharacterState, onAdvance: () -> Unit) {
    val names = ClassRanks.names(character.charClass)
    val next = character.classRank + 1
    val req = ClassRanks.requirements[next]
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        names.forEachIndexed { i, n ->
            val rank = i + 1
            val done = rank <= character.classRank
            Column(
                Modifier
                    .width(118.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (rank == character.classRank) Color(0x5581D4FA) else Color.White.copy(alpha = 0.06f))
                    .border(1.dp, if (done) Color(0xFF81D4FA) else Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(if (done) Color(0xFF66BB6A) else Color.White.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) { Text("$rank", style = SaoTypography.chip, color = Color.White) }
                Text(n, style = SaoTypography.chip, color = Color.White, maxLines = 1)
                val r = ClassRanks.requirements[rank]
                Text(if (r == null) "Awal" else "LV ${r.first}", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            }
            if (i < names.lastIndex) Text(" › ", style = SaoTypography.panelTitle, color = Color.White.copy(alpha = 0.6f))
        }
    }
    Spacer(Modifier.height(8.dp))
    val text = if (req == null) {
        "Kau telah mencapai puncak: ${character.className}. Legenda Aincrad menyebut namamu."
    } else {
        "Tingkat berikutnya: ${names[next - 1]}.\nSyarat: LV ${req.first} (kamu LV ${character.level}) dan ${formatAmount(req.second)} Gold (kamu ${formatAmount(character.col)}).\n" +
            "Hadiah: ${ClassRanks.perk(character.charClass, next)}."
    }
    Text(text, style = SaoTypography.dialogBody.copy(fontSize = 14.sp, lineHeight = 19.sp), color = Color.White)
    Spacer(Modifier.height(8.dp))
    if (req != null) {
        val ok = character.level >= req.first && character.col >= req.second
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (ok) Color(0xFF66BB6A).copy(alpha = 0.35f) else Color.Gray.copy(alpha = 0.25f))
                .border(1.dp, if (ok) Color(0xFF66BB6A) else Color.Gray, RoundedCornerShape(6.dp))
                .clickable(enabled = ok, onClick = onAdvance),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (ok) "NAIK KELAS → ${names[next - 1].uppercase()}" else "BELUM MEMENUHI SYARAT", style = SaoTypography.chip, color = Color.White)
        }
    }
}
