package com.aincrad.launcher.ui.world

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import kotlin.random.Random
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Lokasi di World Map Floor 1. Posisi dalam fraksi peta (x, y). */
enum class WorldArea(
    val label: String,
    val description: String,
    val levels: String,
    val icon: ImageVector,
    val mapX: Float,
    val mapY: Float,
    /** Titik muncul di field (unit dunia) atau null bila bukan field. */
    val spawn: Pair<Float, Float>? = null,
    /** Kota utama: berisi NPC quest, pandai besi, alkemis, pasar, kandang. */
    val city: Boolean = false,
    /** Tier equipment yang dijual pandai besi kota ini. */
    val tiers: IntRange = 1..1,
    /** Grade tunggangan yang dijual kandang kota ini. */
    val mountGrades: IntRange = 1..1,
    /** Lantai Aincrad tempat lokasi ini berada. */
    val floor: Int = 1,
    /** Desa kecil: hanya ada di dunia 3D, tidak punya kota atau field 2D. */
    val village: Boolean = false,
) {
    TOWN("Kota Sunda Land", "Kota awal. Di dalamnya: Tetua (quest & hadiah), pandai besi, alkemis, pasar, kandang tunggangan, gerbang Colosseum.", "Kota · Safe Zone", Icons.Filled.Castle, 0.50f, 0.84f, city = true, tiers = 1..3, mountGrades = 1..2),
    PORT("Pelabuhan Hujung Galuh", "Kota pelabuhan. Equipment tier 2-4 sampai kualitas Myth. Kandang menjual Serigala Bayangan & Griffin.", "Kota · disarankan LV 10+", Icons.Filled.Anchor, 0.86f, 0.42f, city = true, tiers = 2..4, mountGrades = 1..4),
    FORTRESS("Benteng Tumapel", "Kota benteng di barat. Equipment tier 4-6 termasuk kualitas God. Kandang menjual Naga.", "Kota · disarankan LV 25+", Icons.Filled.Castle, 0.14f, 0.50f, city = true, tiers = 4..6, mountGrades = 1..5),
    SYLVARIA("Desa Tarik", "Desa elf di dalam hutan raksasa, dijaga Pohon Dunia. Equipment tier 3-5 sampai Myth. Kandang menjual Griffin.", "Kota · disarankan LV 18+", Icons.Filled.Park, 0.54f, 0.26f, city = true, tiers = 3..5, mountGrades = 1..4),
    PLAINS("Verdant Plains", "Padang hijau berangin: babi hutan, slime, serigala padang. 3 mini boss.", "LV 1-6", Icons.Filled.Grass, 0.48f, 0.62f),
    MINES("Copper Hills", "Bukit tembaga: kobold penambang & serigala. Boss utama: Bronzefang.", "LV 8-16", Icons.Filled.Whatshot, 0.80f, 0.70f),
    RUINS("Reruntuhan Kuno", "Pilar runtuh & kristal liar. Boss utama: Eldroot, Treant Purba.", "LV 10-18", Icons.Filled.AccountBalance, 0.30f, 0.64f),
    LAKE("Danau Cermin", "Danau luas, dermaga & rawa bakau. Slime dan tawon tebing.", "LV 5-12", Icons.Filled.Water, 0.66f, 0.54f),
    HIVE("Sarang Tawon", "Tebing sarang tawon raksasa. Mini boss: Ratu Tawon.", "LV 16-26", Icons.Filled.Whatshot, 0.78f, 0.50f),
    WOODS("Whisper Woods", "Hutan lebat dengan Pohon Tua raksasa. Serigala, treant, babi besi.", "LV 12-22", Icons.Filled.Forest, 0.40f, 0.42f),
    DUNGEON("Labirin Kobold", "Dungeon berdinding batu. Boss utama: Kobold Overlord di ruang utara.", "LV 26-36", Icons.Filled.AccountBalance, 0.14f, 0.14f),
    LAIR("Kobold Lair", "Dataran kobold: kemah, kandang serigala & tebing salju.", "LV 20-30", Icons.Filled.Whatshot, 0.26f, 0.20f),
    ARENA("Colosseum", "Arena real-time: lawan boss, NPC petarung; PvP & party segera.", "All LV", Icons.Filled.SportsKabaddi, 0.30f, 0.80f),
    // ---------------- Floor 2: Medang ----------------
    URBUS("Kota Medang", "Kota Floor 2 yang dipahat di dalam meja batu raksasa. Equipment tier 4-6, kandang menjual semua tunggangan.", "Kota · Floor 2 · LV 30+", Icons.Filled.Castle, 0.52f, 0.84f, city = true, tiers = 4..6, mountGrades = 1..5, floor = 2),
    PASTURE("Padang Banteng", "Padang ilalang emas tempat Tangga Aincrad tiba: banteng, katak kolam. 3 mini boss.", "LV 30-35", Icons.Filled.Grass, 0.50f, 0.60f, floor = 2),
    MESA("Dataran Meja Batu", "Bukit-bukit meja merah: kadal batu & kalajengking. Boss utama: Gargantua.", "LV 32-38", Icons.Filled.Terrain, 0.22f, 0.62f, floor = 2),
    CANYON("Ngarai Angin", "Ngarai berangin dengan lengkung batu dan jembatan tali. Kalajengking & prajurit taurus.", "LV 35-41", Icons.Filled.Landscape, 0.80f, 0.66f, floor = 2),
    MARSH("Rawa Kabut", "Rawa berkabut, pohon mati dan titian kayu. Katak racun & kadal lumpur.", "LV 37-43", Icons.Filled.Water, 0.80f, 0.34f, floor = 2),
    VALLEY("Lembah Taran", "Ladang dan kincir desa Taran yang diduduki pasukan taurus.", "LV 39-45", Icons.Filled.Forest, 0.48f, 0.38f, floor = 2),
    GORGE("Jurang Kristal", "Jurang penuh kristal raksasa dan benteng tanduk. Boss utama: Nerakhan.", "LV 42-48", Icons.Filled.Diamond, 0.20f, 0.30f, floor = 2),
    LABYRINTH2("Labirin Taurus", "Labirin batu merah. Boss lantai: Asterion, Raja Taurus.", "LV 46-52", Icons.Filled.AccountBalance, 0.40f, 0.12f, floor = 2),
    // ---------------- Floor 3: Wilwatikta ----------------
    ARCHOS("Wilwatikta", "Kota besar pertama Aincrad: Alun-alun Agung, Distrik Kerajaan (utara), Niaga (barat), Arcane & Iman (timur), Gerbang & Pelabuhan (selatan). Semua tier equipment & tunggangan.", "Kota Besar · Floor 3 · LV 50+", Icons.Filled.Castle, 0.50f, 0.52f, city = true, tiers = 1..6, mountGrades = 1..5, floor = 3),
    GLADE("Rimba Menara", "Hutan pohon setinggi menara tempat Tangga Aincrad tiba: nepenthes & roh hutan. 3 mini boss.", "LV 50-55", Icons.Filled.Forest, 0.50f, 0.88f, floor = 3),
    FALLS("Tebing Air Terjun", "Tebing bertingkat dan air terjun raksasa: gargoyle & laba-laba tebing.", "LV 52-58", Icons.Filled.Water, 0.84f, 0.70f, floor = 3),
    MOOR("Padang Bulan", "Padang berkabut dengan lingkaran batu bulan: roh & peri gelap. Boss utama: Selenaria.", "LV 55-61", Icons.Filled.Grass, 0.16f, 0.70f, floor = 3),
    FROST("Puncak Beku", "Puncak salju berangin dan reruntuhan menara es: gargoyle es & golem kristal.", "LV 57-63", Icons.Filled.Landscape, 0.84f, 0.30f, floor = 3),
    HOLLOW("Lembah Laba-laba", "Lembah gelap penuh jaring raksasa dan jamur bercahaya.", "LV 59-65", Icons.Filled.Whatshot, 0.18f, 0.32f, floor = 3),
    ELFWOOD("Hutan Peri Gelap", "Benteng peri gelap di hutan ungu abadi. Boss utama: Komandan Kalvorn.", "LV 61-67", Icons.Filled.Park, 0.58f, 0.18f, floor = 3),
    LABYRINTH3("Labirin Akar", "Labirin batu berlumut yang dililit akar raksasa. Boss lantai: Nerius, Raja Treant.", "LV 66-72", Icons.Filled.AccountBalance, 0.30f, 0.10f, floor = 3),
    // ---------------- Floor 4: Sriwijaya ----------------
    TIDEWATER("Kota Sriwijaya", "Kota kanal di atas laguna: istana pasang, pasar terapung, dan gondola antar dermaga. Equipment tier 4-7 dan semua tunggangan.", "Kota · Floor 4 · LV 70+", Icons.Filled.Castle, 0.50f, 0.52f, city = true, tiers = 4..7, mountGrades = 1..5, floor = 4),
    REEF("Karang Dangkal", "Pantai karang tempat Tangga Aincrad tiba: kepiting & ubur-ubur. 3 mini boss.", "LV 70-76", Icons.Filled.Water, 0.50f, 0.88f, floor = 4),
    LAGOON("Laguna Teratai", "Laguna teratai dan kuil air: ubur-ubur, kura-kura & sahagin.", "LV 73-80", Icons.Filled.Water, 0.16f, 0.70f, floor = 4),
    MANGROVE("Hutan Bakau", "Hutan bakau gelap: sahagin, kepiting lumpur & ular laut.", "LV 77-84", Icons.Filled.Forest, 0.18f, 0.32f, floor = 4),
    WRECK("Teluk Kapal Karam", "Teluk penuh kapal karam. Boss utama: Kapten Dagan.", "LV 81-88", Icons.Filled.Landscape, 0.84f, 0.70f, floor = 4),
    PEARL("Lembah Mutiara", "Dasar laut kering dengan kerang raksasa: kura-kura & kepiting mutiara.", "LV 85-92", Icons.Filled.Diamond, 0.84f, 0.30f, floor = 4),
    STORM("Tebing Badai", "Tebing hitam penuh petir. Boss utama: Raijura, Naga Badai.", "LV 89-96", Icons.Filled.Terrain, 0.58f, 0.18f, floor = 4),
    LABYRINTH4("Labirin Pasang", "Labirin karang biru. Boss lantai: Thalassa, Ratu Pasang.", "LV 94-102", Icons.Filled.AccountBalance, 0.30f, 0.10f, floor = 4),
    // ---------------- Floor 5: Tambora ----------------
    TAMBORA("Kota Tambora", "Kerajaan yang bangkit dari abu: candi agung, pendopo, keris raksasa, dan kampung yang sedang digali. Equipment tier 6-9 dan semua tunggangan.", "Kota · Floor 6 · LV 120+", Icons.Filled.Castle, 0.50f, 0.52f, city = true, tiers = 6..9, mountGrades = 1..5, floor = 6),
    ASHLAND("Padang Abu", "Dataran abu tempat Tangga Aincrad tiba: komodo bara & arwah abu. 3 mini boss.", "LV 120-127", Icons.Filled.Landscape, 0.50f, 0.88f, floor = 6),
    SULFUR("Kawah Belerang", "Danau asam dan tambang belerang: banaspati & komodo.", "LV 125-132", Icons.Filled.Water, 0.16f, 0.70f, floor = 6),
    BURIED("Desa Terkubur", "Desa yang tertimbun letusan: arwah abu & dwarapala.", "LV 130-138", Icons.Filled.Landscape, 0.18f, 0.32f, floor = 6),
    LAVA("Sungai Lahar", "Aliran lahar dan tiang basal. Boss utama: Agnirana, Raksasa Lahar.", "LV 136-144", Icons.Filled.Terrain, 0.84f, 0.70f, floor = 6),
    TEMPLES("Candi Seribu Arca", "Ratusan candi dan arca penjaga yang hidup: dwarapala & arwah.", "LV 142-150", Icons.Filled.AccountBalance, 0.84f, 0.30f, floor = 6),
    CALDERA("Kaldera Tambora", "Kaldera yang masih menyala. Boss utama: Rangga Wesi, Senapati Kaldera.", "LV 148-156", Icons.Filled.Terrain, 0.58f, 0.18f, floor = 6),
    LABYRINTH5("Labirin Kenangan", "Labirin candi penyimpan ingatan. Boss lantai: Malvegar, Raja Abu.", "LV 154-162", Icons.Filled.AccountBalance, 0.30f, 0.10f, floor = 6),
    // ---------------- Floor 6: Daha ----------------
    DAHA("Kota Daha", "Ibu kota Kediri di zaman Raja Jayabaya: keraton ramalan, menara jam besar, dan kanal berkincir. Equipment tier 5-8 dan semua tunggangan.", "Kota · Floor 5 · LV 75+", Icons.Filled.Castle, 0.50f, 0.52f, city = true, tiers = 5..8, mountGrades = 1..5, floor = 5),
    SUNDIAL("Padang Bayang", "Padang jam matahari tempat jalan dari Floor 3 tiba: prajurit wayang & garuda tembaga. 3 mini boss.", "LV 75-82", Icons.Filled.Grass, 0.50f, 0.88f, floor = 5),
    GEARWOOD("Hutan Roda Gigi", "Hutan jati yang menyatu dengan mesin tua: garuda tembaga & buto roda.", "LV 80-88", Icons.Filled.Forest, 0.16f, 0.70f, floor = 5),
    KAMANDANU("Telaga Kamandanu", "Telaga suci Raja Jayabaya: kitab lontar & garuda tembaga.", "LV 86-95", Icons.Filled.Water, 0.18f, 0.32f, floor = 5),
    SANDS("Gurun Waktu", "Gurun pasir jam. Boss utama: Candrakala, Patih Pasir Waktu.", "LV 93-102", Icons.Filled.Landscape, 0.84f, 0.70f, floor = 5),
    LIBRARY("Pustaka Ramalan", "Perpustakaan ramalan yang runtuh: kitab lontar & prajurit wayang.", "LV 100-109", Icons.Filled.AccountBalance, 0.84f, 0.30f, floor = 5),
    CLOCKS("Menara Candrasengkala", "Dataran tinggi menara jam. Boss utama: Kalamakara, Mahapatih Jam.", "LV 107-116", Icons.Filled.Terrain, 0.58f, 0.18f, floor = 5),
    LABYRINTH6("Labirin Roda Waktu", "Labirin di dalam jam semesta. Boss lantai: Batara Kala, Penelan Waktu.", "LV 114-122", Icons.Filled.AccountBalance, 0.30f, 0.10f, floor = 5),
    /** Kota rahasia: terbuka setelah quest utama Floor 6 selesai. */
    SARANJANA("Saranjana", "Kota gaib berlapis emas yang hanya tampak bagi mereka yang menamatkan Tambora. Equipment tier 6-9 dan semua tunggangan.", "Kota Rahasia · Floor 6 · LV 155+", Icons.Filled.Diamond, 0.56f, 0.05f, city = true, tiers = 6..9, mountGrades = 1..5, floor = 6),
    // ---------------- Desa Floor 2-5 (hanya di dunia 3D) ----------------
    POHPITU("Desa Poh Pitu", "Desa candi dan ladang jagung di kaki meja batu, bekas letak keraton Medang.", "Desa · Floor 2 · LV 30+", Icons.Filled.Park, 0.16f, 0.84f, city = true, tiers = 4..5, mountGrades = 1..3, floor = 2, village = true),
    WATUGALUH("Desa Watugaluh", "Desa sawah di tepi sungai dengan batu permata besar di alun-alunnya.", "Desa · Floor 2 · LV 33+", Icons.Filled.Park, 0.80f, 0.88f, city = true, tiers = 4..5, mountGrades = 1..3, floor = 2, village = true),
    TAMWLANG("Desa Tamwlang", "Desa sawah berteras dan rumpun bambu di pinggir rawa kabut.", "Desa · Floor 2 · LV 35+", Icons.Filled.Park, 0.78f, 0.13f, city = true, tiers = 4..6, mountGrades = 1..3, floor = 2, village = true),
    CANGGU("Desa Canggu", "Pelabuhan sungai Majapahit: pasar ramai, perahu, dan sawah berteras.", "Desa · Floor 3 · LV 50+", Icons.Filled.Park, 0.78f, 0.90f, city = true, tiers = 4..6, mountGrades = 1..3, floor = 3, village = true),
    SIMPING("Desa Simping", "Desa penjaga candi pendharmaan Raden Wijaya, teduh oleh bambu.", "Desa · Floor 3 · LV 53+", Icons.Filled.Park, 0.18f, 0.90f, city = true, tiers = 4..6, mountGrades = 1..3, floor = 3, village = true),
    KUDADU("Desa Kudadu", "Desa berpagar kayu di kaki gunung es, tempat Raden Wijaya pernah bersembunyi.", "Desa · Floor 3 · LV 57+", Icons.Filled.Park, 0.80f, 0.13f, city = true, tiers = 5..6, mountGrades = 1..3, floor = 3, village = true),
    MINANGA("Kampung Minanga", "Kampung nelayan berumah panggung, tempat armada Sriwijaya pertama kali berangkat.", "Desa · Floor 4 · LV 73+", Icons.Filled.Park, 0.18f, 0.90f, city = true, tiers = 5..7, mountGrades = 1..3, floor = 4, village = true),
    KOTAKAPUR("Kampung Kota Kapur", "Kampung pantai dengan prasasti kutukan Sriwijaya di alun-alunnya.", "Desa · Floor 4 · LV 81+", Icons.Filled.Park, 0.78f, 0.90f, city = true, tiers = 5..7, mountGrades = 1..3, floor = 4, village = true),
    MUARAJAMBI("Kampung Muara Jambi", "Kampung candi bata di tepi sungai, pusat belajar para biksu.", "Desa · Floor 4 · LV 85+", Icons.Filled.Park, 0.80f, 0.13f, city = true, tiers = 5..7, mountGrades = 1..3, floor = 4, village = true),
    PEKAT("Desa Pekat", "Desa kebun kopi di lereng Tambora. Separuh rumahnya masih tertimbun abu.", "Desa · Floor 6 · LV 125+", Icons.Filled.Landscape, 0.18f, 0.90f, city = true, tiers = 7..8, mountGrades = 1..3, floor = 6, village = true),
    SANGGAR("Desa Sanggar", "Desa uma lengge di tepi sungai lahar, saksi letusan Tambora.", "Desa · Floor 6 · LV 136+", Icons.Filled.Landscape, 0.78f, 0.90f, city = true, tiers = 7..9, mountGrades = 1..3, floor = 6, village = true),
    DOMPU("Desa Dompu", "Desa padang kuda dan ladang jagung, tempat pengungsi Tambora berlindung.", "Desa · Floor 6 · LV 142+", Icons.Filled.Landscape, 0.80f, 0.13f, city = true, tiers = 7..9, mountGrades = 1..3, floor = 6, village = true),
    MAMENANG("Desa Mamenang", "Desa kediaman Raja Jayabaya di tepi hutan roda gigi.", "Desa · Floor 5 · LV 80+", Icons.Filled.Park, 0.18f, 0.90f, city = true, tiers = 6..7, mountGrades = 1..3, floor = 5, village = true),
    HANTANG("Desa Hantang", "Desa sawah di tepi gurun waktu, setia kepada Raja Jayabaya.", "Desa · Floor 5 · LV 93+", Icons.Filled.Park, 0.78f, 0.90f, city = true, tiers = 6..8, mountGrades = 1..3, floor = 5, village = true),
    JARING("Desa Jaring", "Desa tepi hutan bambu tempat para pejabat bernama hewan.", "Desa · Floor 5 · LV 100+", Icons.Filled.Park, 0.80f, 0.13f, city = true, tiers = 6..8, mountGrades = 1..3, floor = 5, village = true),
}

/** Jumlah quest utama Floor 1; selesai semua = Kobold Overlord kalah dan Floor 2 terbuka. */
const val FLOOR1_MAIN_QUESTS = 8

/** Jumlah quest utama Floor 1 + 2; selesai semua = Asterion kalah dan Floor 3 terbuka. */
const val FLOOR2_MAIN_QUESTS = 14

/** Jumlah quest utama Floor 1-3; selesai semua = Nerius kalah dan Floor 4 terbuka. */
const val FLOOR3_MAIN_QUESTS = 20

/** Floor 2 terbuka setelah seluruh quest utama Floor 1 selesai (Kobold Overlord kalah). */
fun floor2Open(c: CharacterState): Boolean = c.floorDone(1)

/** Floor 3 terbuka setelah seluruh quest utama Floor 2 selesai (Asterion kalah). */
fun floor3Open(c: CharacterState): Boolean = c.floorDone(2)

/** Kota gaib Saranjana terbuka setelah quest utama Floor 6 selesai. */
fun saranjanaOpen(c: CharacterState): Boolean = c.floorDone(6)

/**
 * Lantai yang sudah terbuka untuk karakter ini. Floor 4 dan 5 terbuka bersamaan setelah Floor 3; Floor 6 setelah
 * keduanya selesai; Floor 7 setelah enam Kunci Lantai terkumpul.
 */
fun floorOpen(c: CharacterState, floor: Int): Boolean = when (floor) {
    2 -> c.floorDone(1)
    3 -> c.floorDone(2)
    4, 5 -> c.floorDone(3)
    6 -> c.floor6Open
    7 -> c.floorKeys.size >= CharacterState.KEYS_NEEDED
    else -> floor <= 1
}

/** Lantai tertinggi yang sudah terbuka. */
fun openFloors(c: CharacterState): Int = (7 downTo 2).firstOrNull { floorOpen(c, it) } ?: 1

/** Syarat membuka lantai [floor] (untuk pesan terkunci). */
fun floorLockText(floor: Int): String = when (floor) {
    2 -> "Kalahkan Kobold Overlord di Labirin Kobold dan selesaikan quest utama Floor 1, lalu naik Tangga Aincrad di utara Kobold Lair."
    4 -> "Kalahkan Nerius di Labirin Akar dan selesaikan quest utama Floor 3, lalu berlayar dari Hutan Peri Gelap."
    5 -> "Kalahkan Nerius di Labirin Akar dan selesaikan quest utama Floor 3, lalu ikuti jalan darat di Lembah Laba-laba."
    6 -> "Selesaikan quest utama Floor 4 (Thalassa) dan Floor 5 (Batara Kala), lalu berlayar dari Tebing Badai."
    7 -> "Selesaikan Floor 6, lalu kumpulkan enam Kunci Lantai dari pemimpin kerajaan Floor 1-6."
    else -> "Kalahkan Asterion di Labirin Taurus dan selesaikan quest utama Floor 2, lalu naik Tangga Aincrad di Jurang Kristal."
}

/** Jalur antar lokasi. Perjalanan harus melewati tiap lokasi di antaranya. */
val WORLD_LINKS: List<Pair<WorldArea, WorldArea>> = listOf(
    WorldArea.TOWN to WorldArea.PLAINS, WorldArea.TOWN to WorldArea.ARENA,
    WorldArea.PLAINS to WorldArea.MINES, WorldArea.MINES to WorldArea.PORT, WorldArea.PLAINS to WorldArea.WOODS,
    WorldArea.WOODS to WorldArea.LAIR, WorldArea.WOODS to WorldArea.FORTRESS,
    WorldArea.PLAINS to WorldArea.RUINS, WorldArea.PLAINS to WorldArea.LAKE, WorldArea.LAKE to WorldArea.PORT,
    WorldArea.WOODS to WorldArea.SYLVARIA, WorldArea.SYLVARIA to WorldArea.LAIR,
    WorldArea.LAKE to WorldArea.HIVE, WorldArea.LAIR to WorldArea.DUNGEON,
    // Tangga Aincrad: Kobold Lair (F1) ↔ Padang Banteng (F2)
    WorldArea.LAIR to WorldArea.PASTURE,
    // Floor 2
    WorldArea.URBUS to WorldArea.PASTURE, WorldArea.URBUS to WorldArea.CANYON,
    WorldArea.PASTURE to WorldArea.MESA, WorldArea.PASTURE to WorldArea.CANYON, WorldArea.PASTURE to WorldArea.VALLEY,
    WorldArea.CANYON to WorldArea.MARSH, WorldArea.VALLEY to WorldArea.MARSH, WorldArea.VALLEY to WorldArea.GORGE,
    WorldArea.MESA to WorldArea.GORGE, WorldArea.GORGE to WorldArea.LABYRINTH2,
    // Tangga Aincrad: Jurang Kristal (F2) ↔ Rimba Menara (F3)
    WorldArea.GORGE to WorldArea.GLADE,
    // Floor 3
    WorldArea.ARCHOS to WorldArea.GLADE, WorldArea.ARCHOS to WorldArea.FALLS, WorldArea.ARCHOS to WorldArea.MOOR,
    WorldArea.GLADE to WorldArea.FALLS, WorldArea.GLADE to WorldArea.MOOR,
    WorldArea.FALLS to WorldArea.FROST, WorldArea.MOOR to WorldArea.HOLLOW,
    WorldArea.FROST to WorldArea.ELFWOOD, WorldArea.HOLLOW to WorldArea.ELFWOOD, WorldArea.ELFWOOD to WorldArea.LABYRINTH3,
    // Tangga Aincrad: Hutan Peri Gelap (F3) ↔ Karang Dangkal (F4)
    WorldArea.ELFWOOD to WorldArea.REEF,
    // Floor 4
    WorldArea.TIDEWATER to WorldArea.REEF, WorldArea.TIDEWATER to WorldArea.LAGOON, WorldArea.TIDEWATER to WorldArea.WRECK, WorldArea.REEF to WorldArea.LAGOON, WorldArea.REEF to WorldArea.WRECK, WorldArea.LAGOON to WorldArea.MANGROVE, WorldArea.WRECK to WorldArea.PEARL, WorldArea.MANGROVE to WorldArea.STORM, WorldArea.PEARL to WorldArea.STORM, WorldArea.STORM to WorldArea.LABYRINTH4,
    // Tangga Aincrad: Tebing Badai (F4) ↔ Padang Abu (F5)
    WorldArea.STORM to WorldArea.ASHLAND,
    // Floor 5
    WorldArea.TAMBORA to WorldArea.ASHLAND, WorldArea.TAMBORA to WorldArea.SULFUR, WorldArea.TAMBORA to WorldArea.LAVA, WorldArea.ASHLAND to WorldArea.SULFUR, WorldArea.ASHLAND to WorldArea.LAVA, WorldArea.SULFUR to WorldArea.BURIED, WorldArea.LAVA to WorldArea.TEMPLES, WorldArea.BURIED to WorldArea.CALDERA, WorldArea.TEMPLES to WorldArea.CALDERA, WorldArea.CALDERA to WorldArea.LABYRINTH5,
    // Jalan darat: Lembah Laba-laba (F3) ↔ Padang Bayang (F5); gerbang gaib: Kaldera ↔ Saranjana
    WorldArea.HOLLOW to WorldArea.SUNDIAL, WorldArea.CALDERA to WorldArea.SARANJANA,
    // Floor 6
    WorldArea.DAHA to WorldArea.SUNDIAL, WorldArea.DAHA to WorldArea.GEARWOOD, WorldArea.DAHA to WorldArea.SANDS, WorldArea.SUNDIAL to WorldArea.GEARWOOD, WorldArea.SUNDIAL to WorldArea.SANDS, WorldArea.GEARWOOD to WorldArea.KAMANDANU, WorldArea.SANDS to WorldArea.LIBRARY, WorldArea.KAMANDANU to WorldArea.CLOCKS, WorldArea.LIBRARY to WorldArea.CLOCKS, WorldArea.CLOCKS to WorldArea.LABYRINTH6,
)

/** Jalur lintas lantai (tangga). */
fun isStairLink(a: WorldArea, b: WorldArea) = a.floor != b.floor

/** Rute terpendek (BFS) dari [from] ke [to], termasuk kedua ujung. */
fun worldPath(from: WorldArea, to: WorldArea): List<WorldArea> {
    if (from == to) return listOf(from)
    val prev = HashMap<WorldArea, WorldArea>()
    val queue = ArrayDeque(listOf(from))
    val seen = hashSetOf(from)
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        if (cur == to) break
        WORLD_LINKS.forEach { (a, b) ->
            val next = when (cur) { a -> b; b -> a; else -> null }
            if (next != null && next !in seen) {
                seen += next
                prev[next] = cur
                queue.addLast(next)
            }
        }
    }
    if (to !in prev) return listOf(from)
    val path = ArrayList<WorldArea>()
    var c: WorldArea? = to
    while (c != null) { path.add(0, c); c = prev[c] }
    return path
}

/** Lantai Aincrad untuk tab peta besar (F1 aktif, F2-F7 menyusul). */
private data class FloorInfo(val n: Int, val name: String, val theme: String, val levels: String, val land: Color)

private val AINCRAD_FLOORS = listOf(
    FloorInfo(1, "Padang Awal", "4 kota, 8 area open world, 24 mini boss, 3 boss utama & Labirin Kobold.", "LV 1-36", Color(0xFF8BC34A)),
    FloorInfo(2, "Medang", "Kota Medang, 3 desa, 6 area open world (padang banteng, bukit meja, ngarai, rawa kabut, lembah Taran, jurang kristal), 18 mini boss, 2 boss utama & Labirin Taurus.", "LV 30-52", Color(0xFFE0A070)),
    FloorInfo(3, "Wilwatikta", "Wilwatikta (kota besar 5 distrik), 3 desa, 6 area open world (rimba menara, tebing air terjun, padang bulan, puncak beku, lembah laba-laba, hutan peri gelap), 18 mini boss, 2 boss utama & Labirin Akar.", "LV 50-72", Color(0xFF2E7D32)),
    FloorInfo(4, "Sriwijaya", "Kota kanal bergondola, 3 kampung, 6 area open world, 18 mini boss, 2 boss utama & Labirin Pasang.", "LV 70-102", Color(0xFF4FC3F7)),
    FloorInfo(5, "Daha", "Kota waktu Raja Jayabaya, 3 desa, 6 area open world, 18 mini boss, 2 boss utama & Labirin Roda Waktu.", "LV 75-122", Color(0xFFB0BEC5)),
    FloorInfo(6, "Tambora", "Kota yang hilang: kerajaan yang terkubur abu, 3 desa, 6 area open world, 18 mini boss, 2 boss utama & Labirin Kenangan.", "LV 120-162", Color(0xFFBCAAA4)),
    FloorInfo(7, "Kahyangan Dihyang", "Pulau melayang di atas awan: kuil emas, taman surga dan Gerbang Dihyang. Lantai terakhir Aincrad.", "LV 160-200", Color(0xFFFFF3C4)),
)

@Composable
fun SaoWorldMapScreen(
    character: CharacterState,
    playerName: String,
    location: WorldArea,
    /** Map dibuka dari field/kota: tampilkan tombol KEMBALI. */
    canReturn: Boolean,
    onGo: (WorldArea) -> Unit,
    onBack: () -> Unit,
    onOpenStatus: () -> Unit,
    onLogout: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    /** Buka area Floor 1 di dunia 3D (Godot). */
    onPlay3D: ((WorldArea) -> Unit)? = null,
) {
    val colors = SaoTheme.colors
    // Tab: 0 = Floor 1, 1 = Floor 2, 2 = Floor 3, 3 = Aincrad
    var tab by remember { mutableIntStateOf((location.floor - 1).coerceIn(0, 2)) }
    var selected by remember { mutableStateOf(location) }
    var floorSel by remember { mutableIntStateOf(location.floor) }
    val route = remember(location, selected) { com.aincrad.launcher.ui.world.field.FieldRegions.route(location, selected) }
    val bossCleared = floor2Open(character)
    val opened = openFloors(character)
    val mapFloor = tab + 1
    val pulse by rememberInfiniteTransition(label = "mapPulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "mapPulseV",
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        ) {
            val w = maxWidth
            val h = maxHeight
            if (tab <= 2) {
                when (mapFloor) {
                    1 -> Floor1Canvas(route, selected, pulse)
                    2 -> Floor2Canvas(route, selected, pulse)
                    else -> Floor3Canvas(route, selected, pulse)
                }
                WorldArea.entries.filter { it.floor == mapFloor && !it.village }.forEach { area ->
                    val locked = !floorOpen(character, area.floor) || (area.city && !cityWalkable(character, area))
                    val sel = area == selected
                    val reg = com.aincrad.launcher.ui.world.field.FieldRegions.of(area)
                    Box(
                        modifier = Modifier
                            .offset(x = w * area.mapX - (if (area.city) 25.dp else 20.dp), y = h * area.mapY - (if (area.city) 25.dp else 20.dp))
                            .size(if (area.city) 50.dp else 40.dp)
                            .clip(CircleShape)
                            .background(if (sel) colors.accent else if (area.city) Color(0xCC5D4037) else Color(0xCC101820))
                            .border(if (area.city) 3.dp else 2.dp, if (locked) Color.Gray else if (area.city) Color(0xFFFFD54F) else Color.White, CircleShape)
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                selected = area
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (locked) Icons.Filled.Lock else area.icon, contentDescription = area.label, tint = if (sel) colors.textOnAccent else if (locked) Color.Gray else Color.White, modifier = Modifier.size(22.dp))
                    }
                    // Lencana boss utama / jumlah mini boss
                    if (reg != null && area != WorldArea.ARENA) {
                        val main = reg.bosses.any { it.rank == 2 }
                        Text(
                            if (main) "☠" else "◆${reg.bosses.count { it.rank == 1 }}",
                            style = SaoTypography.itemCaption,
                            color = Color.White,
                            modifier = Modifier
                                .offset(x = w * area.mapX + 10.dp, y = h * area.mapY - 26.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (main) Color(0xFFD32F2F) else Color(0xFFEF6C00))
                                .padding(horizontal = 4.dp),
                        )
                    }
                    Text(
                        area.label,
                        style = SaoTypography.itemCaption,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .offset(x = w * area.mapX - 50.dp, y = h * area.mapY + 22.dp)
                            .width(100.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 4.dp),
                    )
                }
                // Tangga Aincrad ke lantai lain
                WORLD_LINKS.filter { (a, b) -> isStairLink(a, b) && (a.floor == mapFloor || b.floor == mapFloor) }.forEach { (a, b) ->
                    val here = if (a.floor == mapFloor) a else b
                    val other = if (here === a) b else a
                    val open = floorOpen(character, other.floor)
                    Text(
                        (if (other.floor > here.floor) "▲ Tangga ke Floor ${other.floor}" else "▼ Tangga ke Floor ${other.floor}") + if (open) "" else " 🔒",
                        style = SaoTypography.itemCaption,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .offset(x = w * here.mapX - 60.dp, y = h * here.mapY - 48.dp)
                            .width(120.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (open) Color(0xCC7C4DFF) else Color(0xCC5D4A36))
                            .clickable { onPlaySound(SaoSfx.CLICK); tab = other.floor - 1; selected = other }
                            .padding(horizontal = 4.dp),
                    )
                }
                // Posisi pemain
                if (location.floor == mapFloor) Column(
                    modifier = Modifier.offset(x = w * location.mapX - 22.dp, y = h * location.mapY - 74.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "KAMU",
                        style = SaoTypography.itemCaption,
                        color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFFD32F2F)).padding(horizontal = 4.dp),
                    )
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF0B1220)).border(2.dp, Color(0xFFFFD54F), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { com.aincrad.launcher.ui.world.OwnHead(40.dp, look = character.look) { SaoAvatarPortrait(character.look, 40.dp, accent = colors.accent) } }
                    Canvas(Modifier.size(12.dp, 8.dp)) {
                        drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close() }, Color(0xFFFFD54F))
                    }
                }
            } else {
                AincradCanvas(floorSel, pulse, opened, location.floor) { n -> onPlaySound(SaoSfx.CLICK); floorSel = n }
            }
            // Tab
            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("FLOOR 1", if (opened >= 2) "FLOOR 2 · URBUS" else "FLOOR 2 🔒", if (opened >= 3) "FLOOR 3 · ARCHOS" else "FLOOR 3 🔒", "AINCRAD").forEachIndexed { i, label ->
                    Text(
                        label,
                        style = SaoTypography.chip,
                        color = if (tab == i) Color.Black else Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (tab == i) Color(0xFFFFD54F) else Color.Black.copy(alpha = 0.45f))
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                tab = i
                                if (i <= 2 && selected.floor != i + 1) selected = if (location.floor == i + 1) location else WorldArea.entries.first { it.floor == i + 1 && it.city }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        // Panel info
        Column(
            modifier = Modifier
                .width(240.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xCC0B1220))
                .border(1.dp, colors.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.aincrad.launcher.ui.world.OwnHead(40.dp, look = character.look) { SaoAvatarPortrait(character.look, 40.dp, accent = colors.accent) }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(playerName.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
                    Text("LV ${character.level} · ${character.className}", style = SaoTypography.itemCaption, color = colors.accent)
                    Text("Gold ${formatAmount(character.col)} · 💎 ${formatAmount(character.diamond)}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Lokasi: ${location.label}", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
            Spacer(Modifier.height(6.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (tab <= 2) AreaInfo(selected, character, bossCleared, route) else FloorInfoPanel(AINCRAD_FLOORS[floorSel - 1], opened, location.floor)
            }
            Spacer(Modifier.height(6.dp))
            if (tab <= 2) {
                val walkable = !selected.city || cityWalkable(character, selected)
                val locked = !floorOpen(character, selected.floor) || !walkable
                val label = when {
                    selected == location -> if (canReturn) "KEMBALI" else "MASUK"
                    locked -> "TERKUNCI"
                    selected == WorldArea.ARENA -> "COLOSSEUM"
                    selected.city && cityVisited(character, selected) -> "TELEPORT"
                    else -> "JALAN KE SINI" + if (route.size > 1) " · ${route.size - 1} GATE" else ""
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (locked && selected != location) Color.White.copy(alpha = 0.12f) else colors.accent)
                        .clickable {
                            onPlaySound(if (locked) SaoSfx.CLICK else SaoSfx.MENU_OPEN)
                            if (selected == location && canReturn) onBack() else onGo(selected)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = SaoTypography.dialogTitle, color = if (locked && selected != location) Color.White.copy(alpha = 0.6f) else colors.textOnAccent)
                }
                if (onPlay3D != null && selected.floor == 1 && !locked &&
                    (com.aincrad.launcher.ui.world.field.FieldRegions.isField(selected) || selected.city)
                ) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.5.dp, Color(0xFFFFD54F), RoundedCornerShape(8.dp))
                            .background(Color(0x33FFD54F))
                            .clickable {
                                onPlaySound(SaoSfx.MENU_OPEN)
                                onPlay3D(selected)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("MAIN 3D (BETA)", style = SaoTypography.chip, color = Color(0xFFFFD54F))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (canReturn) MapSmallButton("Kembali", Icons.AutoMirrored.Filled.ArrowBack, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onBack()
                }
                MapSmallButton("Status", Icons.Filled.Person, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onOpenStatus()
                }
                MapSmallButton("Logout", Icons.AutoMirrored.Filled.Logout, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onLogout()
                }
            }
        }
    }
}

/** Rincian area terpilih: level, monster, mini boss, boss utama, gerbang, rute. */
@Composable
private fun AreaInfo(selected: WorldArea, character: CharacterState, bossCleared: Boolean, route: List<WorldArea>) {
    val colors = SaoTheme.colors
    val reg = com.aincrad.launcher.ui.world.field.FieldRegions.of(selected)?.takeIf { selected != WorldArea.ARENA }
    Text(selected.label.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
    Text(reg?.levels ?: selected.levels, style = SaoTypography.chip, color = colors.accent)
    Spacer(Modifier.height(4.dp))
    Text(
        when {
            reg != null -> reg.mood
            else -> selected.description
        },
        style = SaoTypography.itemCaption,
        color = Color.White.copy(alpha = 0.8f),
    )
    if (!floorOpen(character, selected.floor)) {
        Text("Floor ${selected.floor} terkunci. " + floorLockText(selected.floor), style = SaoTypography.itemCaption, color = Color(0xFFFF8A80))
    } else if (selected.city && !cityWalkable(character, selected)) {
        Text("Kunjungi ${cityPrev(selected)?.label} dulu untuk membuka gerbang kota ini.", style = SaoTypography.itemCaption, color = Color(0xFFFF8A80))
    }
    if (selected.floor == 2) {
        Text("FLOOR ${selected.floor}: monster lebih kuat & agresif, ada Elite (★) dan skill area.", style = SaoTypography.itemCaption, color = Color(0xFFEA80FC))
    } else if (selected.floor >= 3) {
        Text("FLOOR ${selected.floor}: monster jauh lebih kuat, Elite (★) lebih sering, skill area lebih cepat. Ajak party NPC!", style = SaoTypography.itemCaption, color = Color(0xFFEA80FC))
    }
    if (reg != null) {
        Spacer(Modifier.height(6.dp))
        val names = reg.zones.map { z -> com.aincrad.launcher.domain.model.Bestiary.find(z.monsterId)?.name ?: z.monsterId }.distinct()
        InfoLine("Monster", names.joinToString(", "))
        InfoLine("Zona", reg.zones.joinToString(", ") { it.name })
        InfoLine("Mini boss", reg.bosses.filter { it.rank == 1 }.joinToString(", ") { it.name }, Color(0xFFFFAB40))
        reg.bosses.firstOrNull { it.rank == 2 }?.let { InfoLine("Boss utama", it.name, Color(0xFFFF5252)) }
        InfoLine("Gate", reg.gates.joinToString(", ") { if (it.target.floor != selected.floor) "${it.target.label} (Floor ${it.target.floor})" else it.target.label }, Color(0xFF80DEEA))
    }
    character.currentQuest?.let { q ->
        Spacer(Modifier.height(6.dp))
        Text("QUEST: ${q.title} (${character.questProgress}/${q.count})", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
    }
    if (route.size > 1) {
        Spacer(Modifier.height(6.dp))
        Text("RUTE: " + route.joinToString(" → ") { it.label }, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.85f))
        Text("Jalan kaki lewat gate open world (tanpa ambush).", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f))
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: Color = Color.White) {
    Row(Modifier.padding(vertical = 1.dp)) {
        Text("$label: ", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f))
        Text(value, style = SaoTypography.itemCaption, color = color)
    }
}

@Composable
private fun FloorInfoPanel(f: FloorInfo, opened: Int, current: Int) {
    Text("FLOOR ${f.n}", style = SaoTypography.chip, color = SaoTheme.colors.accent)
    Text(f.name.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
    Text(f.levels, style = SaoTypography.chip, color = Color(0xFFFFD54F))
    Spacer(Modifier.height(4.dp))
    Text(f.theme, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f))
    Spacer(Modifier.height(6.dp))
    Text(
        when {
            f.n == current -> "TERBUKA · kamu di sini. Buka tab FLOOR ${f.n} untuk detail area."
            f.n == 1 -> "TERBUKA · buka tab FLOOR 1 untuk detail area."
            f.n == 2 && opened >= 2 -> "TERBUKA · naik Tangga Aincrad dari Kobold Lair. Buka tab FLOOR 2."
            f.n == 3 && opened >= 3 -> "TERBUKA · naik Tangga Aincrad dari Jurang Kristal. Buka tab FLOOR 3."
            f.n == 2 -> "Terkunci · kalahkan Kobold Overlord di Labirin Kobold."
            f.n == 3 -> "Terkunci · kalahkan Asterion di Labirin Taurus."
            else -> "Terkunci · kalahkan boss Floor ${f.n - 1}."
        },
        style = SaoTypography.itemCaption,
        color = if (f.n <= opened) Color(0xFF69F0AE) else Color(0xFFFF8A80),
    )
}

/** Peta perkamen Floor 1: pulau melayang, wilayah, sungai, jalur gate & rute. */
@Composable
private fun Floor1Canvas(route: List<WorldArea>, selected: WorldArea, pulse: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val W = size.width
        val H = size.height
        drawRect(Brush.radialGradient(listOf(Color(0xFFEDE3CC), Color(0xFFCDBF9E), Color(0xFFA89878)), center = center, radius = size.maxDimension * 0.75f))
        var gx = 0f
        while (gx < W) { drawLine(Color(0x14000000), Offset(gx, 0f), Offset(gx, H), strokeWidth = 1f); gx += W / 24f }
        var gy = 0f
        while (gy < H) { drawLine(Color(0x14000000), Offset(0f, gy), Offset(W, gy), strokeWidth = 1f); gy += W / 24f }
        listOf(0.08f to 0.82f, 0.86f to 0.86f, 0.12f to 0.14f, 0.55f to 0.95f).forEach { (cx, cy) ->
            for (i in 0 until 4) drawCircle(Color.White.copy(alpha = 0.55f), radius = W * (0.05f + i * 0.012f), center = Offset(W * (cx + i * 0.035f), H * cy - i * 4f))
        }
        fun island(dy: Float) = Path().apply {
            moveTo(W * 0.10f, H * 0.30f + dy)
            cubicTo(W * 0.16f, H * 0.06f + dy, W * 0.60f, H * 0.04f + dy, W * 0.86f, H * 0.18f + dy)
            cubicTo(W * 0.97f, H * 0.30f + dy, W * 0.95f, H * 0.66f + dy, W * 0.82f, H * 0.78f + dy)
            cubicTo(W * 0.60f, H * 0.86f + dy, W * 0.22f, H * 0.84f + dy, W * 0.09f, H * 0.66f + dy)
            cubicTo(W * 0.03f, H * 0.52f + dy, W * 0.05f, H * 0.40f + dy, W * 0.10f, H * 0.30f + dy)
            close()
        }
        val top = island(0f)
        val cliff = island(H * 0.10f)
        drawPath(cliff, Brush.verticalGradient(listOf(Color(0xFF6E6A66), Color(0xFF3E3B38)), startY = H * 0.2f, endY = H * 0.95f))
        for (i in 0 until 9) {
            val x0 = W * (0.18f + i * 0.08f)
            val y0 = H * (0.86f - kotlin.math.abs(i - 4) * 0.012f)
            drawPath(Path().apply { moveTo(x0 - W * 0.03f, y0 - H * 0.04f); lineTo(x0, y0 + H * (0.05f + (i % 3) * 0.02f)); lineTo(x0 + W * 0.03f, y0 - H * 0.04f); close() }, Color(0xFF4A4642))
        }
        drawPath(top, Color(0xFFB9D27A))
        clipPath(top) {
            fun region(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, radius = W * r, center = Offset(W * x, H * y))
            region(0.50f, 0.70f, 0.20f, Color(0xFFC9DE8A))
            region(0.42f, 0.42f, 0.16f, Color(0xFF7FAE5A))
            region(0.26f, 0.20f, 0.14f, Color(0xFFC8826A))
            region(0.80f, 0.68f, 0.12f, Color(0xFFE2B86A))
            region(0.88f, 0.40f, 0.10f, Color(0xFFEFE0B0))
            region(0.14f, 0.50f, 0.11f, Color(0xFFA9A7B8))
            region(0.50f, 0.86f, 0.08f, Color(0xFFF1E6C8))
            region(0.54f, 0.26f, 0.09f, Color(0xFF5E8F45))
            region(0.30f, 0.64f, 0.07f, Color(0xFFB8AFA0))
            region(0.78f, 0.50f, 0.05f, Color(0xFFF5D06A))
            drawOval(Color(0xFF64B5F6), topLeft = Offset(W * 0.61f, H * 0.50f), size = Size(W * 0.10f, H * 0.09f))
            drawPath(Path().apply {
                moveTo(W * 0.62f, H * 0.08f); cubicTo(W * 0.58f, H * 0.3f, W * 0.66f, H * 0.45f, W * 0.60f, H * 0.62f)
                cubicTo(W * 0.56f, H * 0.72f, W * 0.62f, H * 0.82f, W * 0.66f, H * 0.95f)
            }, Color(0xFF64B5F6), style = Stroke(width = W * 0.008f))
            listOf(0.36f to 0.38f, 0.42f to 0.33f, 0.47f to 0.41f, 0.38f to 0.47f, 0.33f to 0.44f, 0.45f to 0.49f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.012f
                drawLine(Color(0xFF4E342E), Offset(px, py), Offset(px, py + r * 1.4f), strokeWidth = r * 0.4f)
                drawCircle(Color(0xFF2E5E2E), radius = r, center = Offset(px, py))
            }
            listOf(0.76f to 0.66f, 0.83f to 0.70f, 0.22f to 0.18f, 0.30f to 0.15f, 0.18f to 0.25f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.025f
                drawPath(Path().apply { moveTo(px - r, py + r * 0.6f); lineTo(px, py - r * 0.9f); lineTo(px + r, py + r * 0.6f); close() }, Color(0xFF6D4C41))
                drawPath(Path().apply { moveTo(px - r * 0.3f, py - r * 0.4f); lineTo(px, py - r * 0.9f); lineTo(px + r * 0.3f, py - r * 0.4f); close() }, Color.White)
            }
        }
        drawPath(top, Color(0xFF3E2723).copy(alpha = 0.55f), style = Stroke(width = 4f))
        val ix = W * 0.70f
        val iy = H * 0.10f
        drawOval(Color(0xFF4A4642), topLeft = Offset(ix - W * 0.07f, iy - H * 0.01f), size = Size(W * 0.14f, H * 0.09f))
        drawOval(Color(0xFFD7DCE6), topLeft = Offset(ix - W * 0.07f, iy - H * 0.05f), size = Size(W * 0.14f, H * 0.08f))
        val cc = Offset(W * 0.93f, H * 0.12f)
        val cr = W * 0.035f
        drawCircle(Color(0x553E2723), radius = cr, center = cc, style = Stroke(width = 2f))
        drawPath(Path().apply { moveTo(cc.x, cc.y - cr * 1.3f); lineTo(cc.x + cr * 0.25f, cc.y); lineTo(cc.x, cc.y + cr * 1.3f); lineTo(cc.x - cr * 0.25f, cc.y); close() }, Color(0xAA3E2723))
        drawPath(Path().apply { moveTo(cc.x - cr * 1.3f, cc.y); lineTo(cc.x, cc.y + cr * 0.25f); lineTo(cc.x + cr * 1.3f, cc.y); lineTo(cc.x, cc.y - cr * 0.25f); close() }, Color(0x773E2723))
        // Jalur gate antar area
        WORLD_LINKS.filter { (a, b) -> a.floor == 1 && b.floor == 1 }.forEach { (a, b) ->
            drawLine(Color(0xFF5D4037).copy(alpha = 0.75f), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        for (i in 1 until route.size) {
            val a = route[i - 1]
            val b = route[i]
            if (a.floor != 1 || b.floor != 1) continue
            drawLine(Color(0xFFFFD54F), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 7f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), phase = -pulse * 28f))
        }
        if (selected.floor == 1) {
            val sx = W * selected.mapX
            val sy = H * selected.mapY
            drawCircle(Color(0xFFE53935).copy(alpha = 1f - pulse), radius = 22f + pulse * 30f, center = Offset(sx, sy), style = Stroke(width = 4f))
        }
    }
}

/** Peta perkamen Floor 2 (Medang): pulau bukit meja merah, padang emas, rawa, ngarai & jurang kristal. */
@Composable
private fun Floor2Canvas(route: List<WorldArea>, selected: WorldArea, pulse: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val W = size.width
        val H = size.height
        drawRect(Brush.radialGradient(listOf(Color(0xFFF2E2C4), Color(0xFFD9BE94), Color(0xFFB0906A)), center = center, radius = size.maxDimension * 0.75f))
        var gx = 0f
        while (gx < W) { drawLine(Color(0x14000000), Offset(gx, 0f), Offset(gx, H), strokeWidth = 1f); gx += W / 24f }
        var gy = 0f
        while (gy < H) { drawLine(Color(0x14000000), Offset(0f, gy), Offset(W, gy), strokeWidth = 1f); gy += W / 24f }
        listOf(0.06f to 0.86f, 0.9f to 0.82f, 0.92f to 0.12f, 0.6f to 0.96f).forEach { (cx, cy) ->
            for (i in 0 until 4) drawCircle(Color.White.copy(alpha = 0.55f), radius = W * (0.05f + i * 0.012f), center = Offset(W * (cx + i * 0.035f), H * cy - i * 4f))
        }
        fun island(dy: Float) = Path().apply {
            moveTo(W * 0.08f, H * 0.34f + dy)
            cubicTo(W * 0.12f, H * 0.06f + dy, W * 0.62f, H * 0.02f + dy, W * 0.88f, H * 0.16f + dy)
            cubicTo(W * 0.98f, H * 0.30f + dy, W * 0.96f, H * 0.70f + dy, W * 0.84f, H * 0.82f + dy)
            cubicTo(W * 0.62f, H * 0.92f + dy, W * 0.24f, H * 0.90f + dy, W * 0.08f, H * 0.70f + dy)
            cubicTo(W * 0.02f, H * 0.56f + dy, W * 0.03f, H * 0.44f + dy, W * 0.08f, H * 0.34f + dy)
            close()
        }
        val top = island(0f)
        drawPath(island(H * 0.10f), Brush.verticalGradient(listOf(Color(0xFF8A5A3E), Color(0xFF4A2E1E)), startY = H * 0.2f, endY = H * 0.98f))
        for (i in 0 until 9) {
            val x0 = W * (0.16f + i * 0.08f)
            val y0 = H * (0.9f - kotlin.math.abs(i - 4) * 0.012f)
            drawPath(Path().apply { moveTo(x0 - W * 0.03f, y0 - H * 0.04f); lineTo(x0, y0 + H * (0.05f + (i % 3) * 0.02f)); lineTo(x0 + W * 0.03f, y0 - H * 0.04f); close() }, Color(0xFF5A3826))
        }
        drawPath(top, Color(0xFFD9B97A))
        clipPath(top) {
            fun region(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, radius = W * r, center = Offset(W * x, H * y))
            region(0.50f, 0.62f, 0.17f, Color(0xFFE3C86E)) // padang banteng
            region(0.52f, 0.86f, 0.08f, Color(0xFFF1D9B0)) // Medang
            region(0.22f, 0.62f, 0.13f, Color(0xFFD08048)) // meja batu
            region(0.80f, 0.66f, 0.12f, Color(0xFFC86A3C)) // ngarai
            region(0.80f, 0.34f, 0.12f, Color(0xFF6E8A62)) // rawa
            region(0.48f, 0.38f, 0.12f, Color(0xFFCFC070)) // lembah Taran
            region(0.20f, 0.30f, 0.12f, Color(0xFF9C86C8)) // jurang kristal
            region(0.40f, 0.12f, 0.07f, Color(0xFFA0503A)) // labirin
            drawOval(Color(0xFF5E8A7A), topLeft = Offset(W * 0.74f, H * 0.24f), size = Size(W * 0.12f, H * 0.12f))
            // Bukit meja
            listOf(0.18f to 0.60f, 0.26f to 0.66f, 0.22f to 0.54f, 0.84f to 0.70f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.022f
                drawPath(Path().apply { moveTo(px - r * 1.3f, py + r * 0.5f); lineTo(px - r * 0.8f, py - r * 0.7f); lineTo(px + r * 0.8f, py - r * 0.7f); lineTo(px + r * 1.3f, py + r * 0.5f); close() }, Color(0xFFA04A28))
                drawRect(Color(0x55FFE0B0), topLeft = Offset(px - r * 0.8f, py - r * 0.75f), size = Size(r * 1.6f, r * 0.2f))
            }
            // Kristal
            listOf(0.16f to 0.28f, 0.22f to 0.32f, 0.25f to 0.25f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.012f
                drawPath(Path().apply { moveTo(px - r, py + r); lineTo(px, py - r * 1.8f); lineTo(px + r, py + r); close() }, Color(0xFFE1D5FF))
            }
            // Kincir Taran
            listOf(0.46f to 0.36f, 0.52f to 0.40f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.012f
                drawLine(Color(0xFF6D4C41), Offset(px, py), Offset(px, py - r * 2f), strokeWidth = 3f)
                for (k in 0 until 4) { val a = k * 1.571f + pulse * 6.283f; drawLine(Color(0xFFF5F0E1), Offset(px, py - r * 2f), Offset(px + kotlin.math.cos(a) * r * 1.4f, py - r * 2f + kotlin.math.sin(a) * r * 1.4f), strokeWidth = 2f) }
            }
            // Dasar ngarai
            drawPath(Path().apply { moveTo(W * 0.66f, H * 0.52f); cubicTo(W * 0.76f, H * 0.62f, W * 0.82f, H * 0.68f, W * 0.94f, H * 0.80f) }, Color(0xFF7A3418), style = Stroke(width = W * 0.01f))
        }
        drawPath(top, Color(0xFF3E2723).copy(alpha = 0.55f), style = Stroke(width = 4f))
        // Tangga dari Floor 1 (tepi selatan)
        val sx0 = W * WorldArea.PASTURE.mapX
        for (i in 0 until 5) drawRect(Color(0xFFE8E0D0).copy(alpha = 1f - i * 0.15f), topLeft = Offset(sx0 - W * (0.04f - i * 0.004f), H * (0.94f + i * 0.012f)), size = Size(W * (0.08f - i * 0.008f), H * 0.008f))
        // Jalur gate
        WORLD_LINKS.filter { (a, b) -> a.floor == 2 && b.floor == 2 }.forEach { (a, b) ->
            drawLine(Color(0xFF5D4037).copy(alpha = 0.75f), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        for (i in 1 until route.size) {
            val a = route[i - 1]
            val b = route[i]
            if (a.floor != 2 || b.floor != 2) continue
            drawLine(Color(0xFFFFD54F), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 7f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), phase = -pulse * 28f))
        }
        if (selected.floor == 2) {
            drawCircle(Color(0xFFE53935).copy(alpha = 1f - pulse), radius = 22f + pulse * 30f, center = Offset(W * selected.mapX, H * selected.mapY), style = Stroke(width = 4f))
        }
    }
}

/** Peta perkamen Floor 3 (Wilwatikta): kota besar dikelilingi sungai, rimba menara, tebing air terjun, padang bulan, puncak beku, lembah laba-laba & hutan peri gelap. */
@Composable
private fun Floor3Canvas(route: List<WorldArea>, selected: WorldArea, pulse: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val W = size.width
        val H = size.height
        drawRect(Brush.radialGradient(listOf(Color(0xFFEAE6CF), Color(0xFFC9C3A0), Color(0xFF9C9878)), center = center, radius = size.maxDimension * 0.75f))
        var gx = 0f
        while (gx < W) { drawLine(Color(0x14000000), Offset(gx, 0f), Offset(gx, H), strokeWidth = 1f); gx += W / 24f }
        var gy = 0f
        while (gy < H) { drawLine(Color(0x14000000), Offset(0f, gy), Offset(W, gy), strokeWidth = 1f); gy += W / 24f }
        listOf(0.05f to 0.9f, 0.92f to 0.88f, 0.94f to 0.08f, 0.04f to 0.1f).forEach { (cx, cy) ->
            for (i in 0 until 4) drawCircle(Color.White.copy(alpha = 0.55f), radius = W * (0.05f + i * 0.012f), center = Offset(W * (cx + i * 0.035f), H * cy - i * 4f))
        }
        fun island(dy: Float) = Path().apply {
            moveTo(W * 0.07f, H * 0.36f + dy)
            cubicTo(W * 0.10f, H * 0.04f + dy, W * 0.64f, H * 0.00f + dy, W * 0.90f, H * 0.14f + dy)
            cubicTo(W * 0.99f, H * 0.30f + dy, W * 0.97f, H * 0.72f + dy, W * 0.86f, H * 0.84f + dy)
            cubicTo(W * 0.64f, H * 0.96f + dy, W * 0.22f, H * 0.94f + dy, W * 0.07f, H * 0.74f + dy)
            cubicTo(W * 0.01f, H * 0.58f + dy, W * 0.02f, H * 0.46f + dy, W * 0.07f, H * 0.36f + dy)
            close()
        }
        val top = island(0f)
        drawPath(island(H * 0.10f), Brush.verticalGradient(listOf(Color(0xFF5E6A5A), Color(0xFF2C342A)), startY = H * 0.2f, endY = H * 0.99f))
        for (i in 0 until 9) {
            val x0 = W * (0.16f + i * 0.08f)
            val y0 = H * (0.93f - kotlin.math.abs(i - 4) * 0.012f)
            drawPath(Path().apply { moveTo(x0 - W * 0.03f, y0 - H * 0.04f); lineTo(x0, y0 + H * (0.05f + (i % 3) * 0.02f)); lineTo(x0 + W * 0.03f, y0 - H * 0.04f); close() }, Color(0xFF3A4436))
        }
        drawPath(top, Color(0xFF9CC47A))
        clipPath(top) {
            fun region(x: Float, y: Float, r: Float, c: Color) = drawCircle(c, radius = W * r, center = Offset(W * x, H * y))
            region(0.50f, 0.86f, 0.16f, Color(0xFF3E7D3A)) // rimba menara
            region(0.84f, 0.70f, 0.13f, Color(0xFF8EA4A8)) // tebing air terjun
            region(0.16f, 0.70f, 0.13f, Color(0xFFA8B4C8)) // padang bulan
            region(0.84f, 0.30f, 0.13f, Color(0xFFF2F6FA)) // puncak beku
            region(0.18f, 0.32f, 0.13f, Color(0xFF3E5A50)) // lembah laba-laba
            region(0.58f, 0.18f, 0.13f, Color(0xFF7E5AA8)) // hutan peri gelap
            region(0.30f, 0.10f, 0.07f, Color(0xFF5E7A4E)) // labirin akar
            // Sungai cincin mengelilingi Wilwatikta + aliran ke laut timur-selatan
            val c = Offset(W * 0.50f, H * 0.52f)
            drawOval(Color(0xFF64B5F6), topLeft = Offset(c.x - W * 0.11f, c.y - H * 0.13f), size = Size(W * 0.22f, H * 0.26f), style = Stroke(W * 0.014f))
            drawPath(Path().apply { moveTo(W * 0.60f, H * 0.58f); cubicTo(W * 0.70f, H * 0.62f, W * 0.76f, H * 0.78f, W * 0.98f, H * 0.86f) }, Color(0xFF64B5F6), style = Stroke(W * 0.010f))
            drawPath(Path().apply { moveTo(W * 0.50f, H * 0.39f); cubicTo(W * 0.52f, H * 0.30f, W * 0.62f, H * 0.26f, W * 0.66f, H * 0.12f) }, Color(0xFF64B5F6), style = Stroke(W * 0.008f))
            // Tembok kota
            drawOval(Color(0xFFE8E2D0), topLeft = Offset(c.x - W * 0.085f, c.y - H * 0.10f), size = Size(W * 0.17f, H * 0.20f))
            drawOval(Color(0xFF8D8478), topLeft = Offset(c.x - W * 0.085f, c.y - H * 0.10f), size = Size(W * 0.17f, H * 0.20f), style = Stroke(3f))
            // Pohon menara
            listOf(0.42f to 0.86f, 0.48f to 0.92f, 0.56f to 0.84f, 0.60f to 0.92f, 0.38f to 0.80f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.016f
                drawLine(Color(0xFF4E342E), Offset(px, py), Offset(px, py - r * 2.2f), strokeWidth = r * 0.5f)
                drawCircle(Color(0xFF1B5E20), radius = r, center = Offset(px, py - r * 2.4f))
            }
            // Air terjun
            listOf(0.80f, 0.86f).forEach { x ->
                drawRect(Color(0xFF6E7B80), topLeft = Offset(W * (x - 0.03f), H * 0.64f), size = Size(W * 0.06f, H * 0.03f))
                drawLine(Color.White.copy(alpha = 0.6f + pulse * 0.3f), Offset(W * x, H * 0.67f), Offset(W * x, H * 0.76f), strokeWidth = 4f)
            }
            // Lingkaran batu bulan
            val mc = Offset(W * 0.16f, H * 0.70f)
            for (k in 0 until 8) { val a = k * 0.785f; drawRect(Color(0xFFE8EAF6), topLeft = Offset(mc.x + kotlin.math.cos(a) * W * 0.04f - 2f, mc.y + kotlin.math.sin(a) * H * 0.04f - 6f), size = Size(4f, 10f)) }
            // Puncak salju
            listOf(0.80f to 0.30f, 0.86f to 0.26f, 0.90f to 0.34f).forEach { (x, y) ->
                val px = W * x; val py = H * y; val r = W * 0.025f
                drawPath(Path().apply { moveTo(px - r, py + r * 0.6f); lineTo(px, py - r * 0.9f); lineTo(px + r, py + r * 0.6f); close() }, Color(0xFF90A4AE))
                drawPath(Path().apply { moveTo(px - r * 0.35f, py - r * 0.35f); lineTo(px, py - r * 0.9f); lineTo(px + r * 0.35f, py - r * 0.35f); close() }, Color.White)
            }
            // Jaring laba-laba
            val wc = Offset(W * 0.18f, H * 0.32f)
            for (k in 0 until 6) { val a = k * 1.047f; drawLine(Color(0xAAFFFFFF), wc, Offset(wc.x + kotlin.math.cos(a) * W * 0.035f, wc.y + kotlin.math.sin(a) * W * 0.035f), strokeWidth = 1.5f) }
            drawCircle(Color(0xAAFFFFFF), radius = W * 0.022f, center = wc, style = Stroke(1.5f))
            // Benteng peri gelap
            val ec = Offset(W * 0.58f, H * 0.18f)
            drawRect(Color(0xFF4A3466), topLeft = Offset(ec.x - W * 0.02f, ec.y - H * 0.06f), size = Size(W * 0.04f, H * 0.06f))
            drawPath(Path().apply { moveTo(ec.x - W * 0.028f, ec.y - H * 0.06f); lineTo(ec.x, ec.y - H * 0.11f); lineTo(ec.x + W * 0.028f, ec.y - H * 0.06f); close() }, Color(0xFFB388FF))
        }
        drawPath(top, Color(0xFF3E2723).copy(alpha = 0.55f), style = Stroke(4f))
        // Tangga dari Floor 2 (tepi selatan)
        val sx0 = W * WorldArea.GLADE.mapX
        for (i in 0 until 5) drawRect(Color(0xFFE8E0D0).copy(alpha = 1f - i * 0.15f), topLeft = Offset(sx0 - W * (0.04f - i * 0.004f), H * (0.96f + i * 0.008f)), size = Size(W * (0.08f - i * 0.008f), H * 0.006f))
        WORLD_LINKS.filter { (a, b) -> a.floor == 3 && b.floor == 3 }.forEach { (a, b) ->
            drawLine(Color(0xFF5D4037).copy(alpha = 0.75f), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        for (i in 1 until route.size) {
            val a = route[i - 1]
            val b = route[i]
            if (a.floor != 3 || b.floor != 3) continue
            drawLine(Color(0xFFFFD54F), Offset(W * a.mapX, H * a.mapY), Offset(W * b.mapX, H * b.mapY), strokeWidth = 7f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), phase = -pulse * 28f))
        }
        if (selected.floor == 3) {
            drawCircle(Color(0xFFE53935).copy(alpha = 1f - pulse), radius = 22f + pulse * 30f, center = Offset(W * selected.mapX, H * selected.mapY), style = Stroke(width = 4f))
        }
    }
}

/** Posisi tengah pulau tiap lantai (0..1 dari kanvas), jalur berliku naik ke Kahyangan. */
private val ISLAND_POS = listOf(
    0.12f to 0.78f, 0.34f to 0.84f, 0.56f to 0.68f, 0.33f to 0.54f, 0.12f to 0.41f, 0.37f to 0.27f, 0.74f to 0.36f,
)

/** Aincrad: peta perkamen pulau-pulau melayang F1..F7; F7 = Kahyangan Dihyang. Ketuk pulau untuk info. */
@Composable
private fun AincradCanvas(selected: Int, pulse: Float, opened: Int, current: Int, onSelect: (Int) -> Unit) {
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val n = (1..7).minBy {
                        val (fx, fy) = ISLAND_POS[it - 1]
                        kotlin.math.hypot(size.width * fx - p.x, size.height * fy - p.y)
                    }
                    onSelect(n)
                }
            },
    ) {
        val W = size.width
        val H = size.height
        val ink = Color(0xFF4E3B26)
        // Perkamen
        drawRect(Brush.radialGradient(listOf(Color(0xFFF1E6CC), Color(0xFFDCC9A0), Color(0xFFB39B70)), center = center, radius = size.maxDimension * 0.75f))
        drawRect(ink.copy(alpha = 0.6f), topLeft = Offset(6f, 6f), size = Size(W - 12f, H - 12f), style = Stroke(3f))
        drawRect(ink.copy(alpha = 0.35f), topLeft = Offset(14f, 14f), size = Size(W - 28f, H - 28f), style = Stroke(1.2f))
        // Awan
        fun cloud(cx: Float, cy: Float, r: Float, a: Float = 0.75f) {
            listOf(-1.1f to 0.15f, -0.4f to -0.25f, 0.35f to -0.3f, 1.0f to 0.1f, 0f to 0.2f).forEach { (dx, dy) ->
                drawCircle(Color.White.copy(alpha = a), radius = r * (0.7f + (dx * dx) * -0.1f + 0.3f), center = Offset(cx + dx * r, cy + dy * r))
            }
            drawLine(ink.copy(alpha = 0.25f), Offset(cx - r * 1.6f, cy + r * 0.55f), Offset(cx + r * 1.6f, cy + r * 0.55f), strokeWidth = 1.5f)
        }
        val drift = pulse * W * 0.02f
        cloud(W * 0.80f + drift, H * 0.80f, W * 0.035f)
        cloud(W * 0.55f - drift, H * 0.90f, W * 0.028f)
        cloud(W * 0.92f, H * 0.55f, W * 0.025f)
        cloud(W * 0.22f + drift, H * 0.56f, W * 0.025f, 0.6f)
        cloud(W * 0.58f - drift, H * 0.22f, W * 0.03f, 0.6f)

        val unit = minOf(W * 0.075f, H * 0.11f)
        fun pos(n: Int): Offset {
            val (fx, fy) = ISLAND_POS[n - 1]
            val bob = kotlin.math.sin(pulse * 6.283f + n) * unit * 0.04f
            return Offset(W * fx, H * fy + bob)
        }
        fun rad(n: Int) = unit * (if (n == 7) 1.65f else 1f - (n - 1) * 0.03f)

        // Jalur putus-putus antar lantai
        val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        for (n in 1..6) {
            val a = pos(n); val b = pos(n + 1)
            val mid = Offset((a.x + b.x) / 2f + (b.y - a.y) * 0.18f, (a.y + b.y) / 2f - (b.x - a.x) * 0.18f)
            val path = Path().apply { moveTo(a.x, a.y); quadraticTo(mid.x, mid.y, b.x, b.y) }
            drawPath(path, ink.copy(alpha = if (n < opened) 0.85f else 0.45f), style = Stroke(3f, pathEffect = dash))
        }

        // Cahaya surgawi dari Kahyangan
        val heaven = pos(7)
        drawRect(
            Brush.verticalGradient(listOf(Color(0x00FFF59D), Color(0x55FFF59D), Color(0x00FFF59D)), startY = 0f, endY = heaven.y),
            topLeft = Offset(heaven.x - rad(7) * 0.35f, 0f), size = Size(rad(7) * 0.7f, heaven.y),
        )
        drawCircle(Brush.radialGradient(listOf(Color(0x88FFF8E1), Color(0x00FFF8E1)), center = heaven, radius = rad(7) * 2.2f), radius = rad(7) * 2.2f, center = heaven)

        fun island(n: Int) {
            val f = AINCRAD_FLOORS[n - 1]
            val c = pos(n); val r = rad(n); val ry = r * 0.42f
            val open = n <= opened
            // Bawah pulau: batu menggantung bergerigi
            val under = Path().apply {
                moveTo(c.x - r, c.y)
                lineTo(c.x - r * 0.75f, c.y + r * 0.45f)
                lineTo(c.x - r * 0.5f, c.y + r * 0.55f)
                lineTo(c.x - r * 0.3f, c.y + r * 0.95f)
                lineTo(c.x - r * 0.05f, c.y + r * 0.8f)
                lineTo(c.x + r * 0.08f, c.y + r * 1.25f)
                lineTo(c.x + r * 0.25f, c.y + r * 0.78f)
                lineTo(c.x + r * 0.5f, c.y + r * 0.7f)
                lineTo(c.x + r * 0.72f, c.y + r * 0.4f)
                lineTo(c.x + r, c.y)
                close()
            }
            val rock = if (n == 7) Color(0xFFE8DCC0) else Color(0xFF8C7458)
            drawPath(under, Brush.verticalGradient(listOf(rock, lerp(rock, Color(0xFF2E2216), 0.55f)), startY = c.y, endY = c.y + r * 1.2f))
            drawPath(under, ink, style = Stroke(2f))
            for (i in 0..2) drawLine(ink.copy(alpha = 0.4f), Offset(c.x - r * 0.4f + i * r * 0.35f, c.y + r * 0.15f), Offset(c.x - r * 0.3f + i * r * 0.3f, c.y + r * 0.55f), strokeWidth = 1.4f)
            if (n == 7) {
                // Air terjun cahaya dari tepi Kahyangan
                drawLine(Color(0xAAFFFFFF), Offset(c.x - r * 0.55f, c.y + r * 0.2f), Offset(c.x - r * 0.55f, c.y + r * 1.4f), strokeWidth = 4f)
                drawLine(Color(0x88FFFFFF), Offset(c.x + r * 0.6f, c.y + r * 0.15f), Offset(c.x + r * 0.6f, c.y + r * 1.1f), strokeWidth = 3f)
            }
            // Permukaan
            val top = androidx.compose.ui.geometry.Rect(c.x - r, c.y - ry, c.x + r, c.y + ry)
            drawOval(lerp(f.land, Color(0xFF3E2C1A), 0.35f), topLeft = Offset(top.left, top.top + 5f), size = top.size)
            drawOval(Brush.radialGradient(listOf(lerp(f.land, Color.White, 0.25f), f.land), center = Offset(c.x - r * 0.3f, c.y - ry * 0.4f), radius = r), topLeft = top.topLeft, size = top.size)
            drawOval(ink, topLeft = top.topLeft, size = top.size, style = Stroke(2f))
            // Ikon tema lantai
            fun tree(x: Float, y: Float, h: Float, col: Color = Color(0xFF2E7D32)) {
                drawLine(Color(0xFF5D4037), Offset(x, y), Offset(x, y - h * 0.4f), strokeWidth = h * 0.15f)
                drawCircle(col, radius = h * 0.38f, center = Offset(x, y - h * 0.6f))
                drawCircle(ink, radius = h * 0.38f, center = Offset(x, y - h * 0.6f), style = Stroke(1.2f))
            }
            fun house(x: Float, y: Float, h: Float, roof: Color) {
                drawRect(Color(0xFFF5E6C8), topLeft = Offset(x - h * 0.4f, y - h * 0.6f), size = Size(h * 0.8f, h * 0.6f))
                drawPath(Path().apply { moveTo(x - h * 0.55f, y - h * 0.6f); lineTo(x, y - h * 1.05f); lineTo(x + h * 0.55f, y - h * 0.6f); close() }, roof)
                drawRect(ink, topLeft = Offset(x - h * 0.4f, y - h * 0.6f), size = Size(h * 0.8f, h * 0.6f), style = Stroke(1.2f))
            }
            val u = r * 0.32f
            when (n) {
                1 -> { tree(c.x - r * 0.55f, c.y + ry * 0.2f, u); tree(c.x - r * 0.35f, c.y - ry * 0.3f, u * 0.8f); house(c.x + r * 0.1f, c.y + ry * 0.2f, u, Color(0xFFC62828)); house(c.x + r * 0.45f, c.y - ry * 0.1f, u * 0.8f, Color(0xFF1565C0))
                    drawLine(Color(0xFF29B6F6), Offset(c.x - r * 0.2f, c.y - ry * 0.7f), Offset(c.x + r * 0.7f, c.y + ry * 0.5f), strokeWidth = 3f) }
                2 -> listOf(-0.45f, 0.05f, 0.5f).forEach { dx ->
                    val x = c.x + r * dx; val y = c.y + ry * 0.2f
                    drawRect(Color(0xFFBCAAA4), topLeft = Offset(x - u * 0.45f, y - u * 0.9f), size = Size(u * 0.9f, u * 0.9f))
                    drawRect(Color(0xFF8D6E63), topLeft = Offset(x - u * 0.5f, y - u * 0.95f), size = Size(u, u * 0.18f))
                    drawRect(ink, topLeft = Offset(x - u * 0.45f, y - u * 0.9f), size = Size(u * 0.9f, u * 0.9f), style = Stroke(1.2f))
                }
                3 -> { listOf(-0.55f, -0.2f, 0.15f, 0.5f).forEachIndexed { i, dx -> tree(c.x + r * dx, c.y + ry * (if (i % 2 == 0) 0.2f else -0.2f), u * 1.5f, Color(0xFF1B5E20)) } }
                4 -> {
                    drawOval(Color(0xFF4FC3F7), topLeft = Offset(c.x - r * 0.6f, c.y - ry * 0.35f), size = Size(r * 1.2f, ry * 0.7f))
                    house(c.x - r * 0.55f, c.y - ry * 0.1f, u * 0.8f, Color(0xFF00838F)); house(c.x + r * 0.55f, c.y + ry * 0.1f, u * 0.8f, Color(0xFF00838F))
                    drawPath(Path().apply { moveTo(c.x - u * 0.4f, c.y); quadraticTo(c.x, c.y + u * 0.3f, c.x + u * 0.4f, c.y) }, Color(0xFF5D4037), style = Stroke(3f))
                }
                5 -> listOf(-0.5f, -0.2f, 0.15f, 0.45f).forEachIndexed { i, dx ->
                    val x = c.x + r * dx; val hh = u * (if (i % 2 == 0) 1.1f else 0.6f)
                    drawRect(Color(0xFFD7CCC8), topLeft = Offset(x - u * 0.12f, c.y + ry * 0.1f - hh), size = Size(u * 0.24f, hh))
                    drawRect(ink, topLeft = Offset(x - u * 0.12f, c.y + ry * 0.1f - hh), size = Size(u * 0.24f, hh), style = Stroke(1f))
                }
                6 -> {
                    drawRect(Color(0xFF90A4AE), topLeft = Offset(c.x - u * 0.35f, c.y - u * 1.4f), size = Size(u * 0.7f, u * 1.4f))
                    drawPath(Path().apply { moveTo(c.x - u * 0.5f, c.y - u * 1.4f); lineTo(c.x, c.y - u * 2.1f); lineTo(c.x + u * 0.5f, c.y - u * 1.4f); close() }, Color(0xFF455A64))
                    listOf(-0.55f, 0.55f).forEach { dx ->
                        val g = Offset(c.x + r * dx, c.y - ry * 0.1f)
                        drawCircle(Color(0xFFB08D57), radius = u * 0.4f, center = g)
                        for (t in 0 until 8) { val an = t * 0.785f + pulse * 6.283f * (if (dx > 0) 1f else -1f); drawLine(Color(0xFFB08D57), g, Offset(g.x + kotlin.math.cos(an) * u * 0.55f, g.y + kotlin.math.sin(an) * u * 0.55f), strokeWidth = 3f) }
                        drawCircle(ink, radius = u * 0.15f, center = g)
                    }
                }
                7 -> {
                    // Kuil emas Kahyangan + taman surga + halo
                    val tw = r * 0.5f
                    drawRect(Color(0xFFFFF8E1), topLeft = Offset(c.x - tw / 2f, c.y - u * 1.2f), size = Size(tw, u * 1.1f))
                    for (i in 0..4) drawLine(Color(0xFFE0C068), Offset(c.x - tw / 2f + tw * (0.1f + i * 0.2f), c.y - u * 1.15f), Offset(c.x - tw / 2f + tw * (0.1f + i * 0.2f), c.y - u * 0.1f), strokeWidth = 2.5f)
                    drawPath(Path().apply { moveTo(c.x - tw * 0.65f, c.y - u * 1.2f); lineTo(c.x, c.y - u * 1.9f); lineTo(c.x + tw * 0.65f, c.y - u * 1.2f); close() }, Color(0xFFFFC94A))
                    drawPath(Path().apply { moveTo(c.x - tw * 0.65f, c.y - u * 1.2f); lineTo(c.x, c.y - u * 1.9f); lineTo(c.x + tw * 0.65f, c.y - u * 1.2f); close() }, ink, style = Stroke(1.5f))
                    drawCircle(Color(0xFFFFE082).copy(alpha = 0.5f + pulse * 0.4f), radius = u * 0.45f, center = Offset(c.x, c.y - u * 2.4f), style = Stroke(3f))
                    tree(c.x - r * 0.65f, c.y + ry * 0.1f, u, Color(0xFFF48FB1)); tree(c.x + r * 0.65f, c.y + ry * 0.1f, u, Color(0xFFF48FB1))
                    tree(c.x - r * 0.4f, c.y + ry * 0.5f, u * 0.7f, Color(0xFFCE93D8)); tree(c.x + r * 0.4f, c.y + ry * 0.5f, u * 0.7f, Color(0xFFCE93D8))
                    for (i in 0 until 6) {
                        val an = i * 1.047f + pulse * 6.283f
                        drawCircle(Color(0xFFFFF59D), radius = 2.5f, center = Offset(c.x + kotlin.math.cos(an) * r * 0.9f, c.y - u + kotlin.math.sin(an) * r * 0.3f))
                    }
                }
            }
            if (!open) {
                drawOval(Color(0x553E2C1A), topLeft = top.topLeft, size = top.size)
                val l = Offset(c.x + r * 0.8f, c.y - ry)
                drawCircle(Color(0xFF3E2C1A), radius = 11f, center = l)
                drawRect(Color(0xFFFFD54F), topLeft = Offset(l.x - 5f, l.y - 2f), size = Size(10f, 8f))
                drawArc(Color(0xFFFFD54F), 180f, 180f, false, topLeft = Offset(l.x - 4f, l.y - 7f), size = Size(8f, 10f), style = Stroke(2f))
            } else if (n == current) {
                // Penanda "kamu di sini"
                drawCircle(Color(0xFFE53935).copy(alpha = 1f - pulse), radius = r * 0.3f + pulse * r * 0.5f, center = c, style = Stroke(3f))
                drawCircle(Color(0xFFE53935), radius = 6f, center = c)
            }
            if (n == selected) {
                drawOval(Color(0xFFFFD54F).copy(alpha = 0.5f + pulse * 0.5f), topLeft = Offset(top.left - 8f, top.top - 6f), size = Size(top.width + 16f, top.height + 12f), style = Stroke(4f))
            }
            // Pita nama
            val lay = tm.measure("F$n · " + tr(f.name), androidx.compose.ui.text.TextStyle(color = Color(0xFFFFF8E1), fontSize = if (n == 7) 12.sp else 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
            val bw = lay.size.width + 16f; val bh = lay.size.height + 6f
            val bx = c.x - bw / 2f; val byy = c.y + r * (if (n == 7) 1.1f else 0.95f)
            val ribbonCol = if (n == 7) Color(0xFFB8860B) else if (open) Color(0xFF8D2B1E) else Color(0xFF5D4A36)
            drawPath(Path().apply { moveTo(bx - 8f, byy + 3f); lineTo(bx, byy + bh / 2f); lineTo(bx - 8f, byy + bh - 3f); lineTo(bx + 4f, byy + bh); lineTo(bx + 4f, byy); close() }, lerp(ribbonCol, Color.Black, 0.3f))
            drawPath(Path().apply { moveTo(bx + bw + 8f, byy + 3f); lineTo(bx + bw, byy + bh / 2f); lineTo(bx + bw + 8f, byy + bh - 3f); lineTo(bx + bw - 4f, byy + bh); lineTo(bx + bw - 4f, byy); close() }, lerp(ribbonCol, Color.Black, 0.3f))
            drawRect(ribbonCol, topLeft = Offset(bx, byy), size = Size(bw, bh))
            drawRect(ink, topLeft = Offset(bx, byy), size = Size(bw, bh), style = Stroke(1.2f))
            drawText(lay, topLeft = Offset(bx + 8f, byy + 3f))
        }
        for (n in 1..7) island(n)

        // Kompas
        val cc = Offset(W * 0.88f, H * 0.82f); val cr = unit * 0.6f
        drawCircle(Color(0xFFF1E6CC), radius = cr, center = cc)
        drawCircle(ink, radius = cr, center = cc, style = Stroke(2f))
        drawCircle(ink, radius = cr * 0.8f, center = cc, style = Stroke(1f))
        listOf(0f, 90f, 180f, 270f).forEachIndexed { i, deg ->
            val an = Math.toRadians(deg.toDouble() - 90.0)
            val tip = Offset(cc.x + kotlin.math.cos(an).toFloat() * cr * 0.95f, cc.y + kotlin.math.sin(an).toFloat() * cr * 0.95f)
            val side = Offset(-(tip.y - cc.y) * 0.18f, (tip.x - cc.x) * 0.18f)
            drawPath(Path().apply { moveTo(tip.x, tip.y); lineTo(cc.x + side.x, cc.y + side.y); lineTo(cc.x - side.x, cc.y - side.y); close() }, if (i == 0) Color(0xFF8D2B1E) else ink)
        }
        val nl = tm.measure("N", androidx.compose.ui.text.TextStyle(color = ink, fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        drawText(nl, topLeft = Offset(cc.x - nl.size.width / 2f, cc.y - cr - nl.size.height))
        // Judul
        val tl = tm.measure("AINCRAD", androidx.compose.ui.text.TextStyle(color = ink, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = 4.sp))
        drawText(tl, topLeft = Offset(W - tl.size.width - 24f, 22f))
    }
}

@Composable
private fun MapSmallButton(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label.uppercase(), style = SaoTypography.chip, color = Color.White)
    }
}
