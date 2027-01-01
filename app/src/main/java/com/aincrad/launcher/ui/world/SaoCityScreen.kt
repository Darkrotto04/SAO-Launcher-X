package com.aincrad.launcher.ui.world

import com.aincrad.launcher.ui.components.drawMountedAt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.HairStyle
import com.aincrad.launcher.domain.model.MountDef
import com.aincrad.launcher.domain.model.Mounts
import com.aincrad.launcher.domain.model.QuestType
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.AVATAR_ASPECT
import com.aincrad.launcher.ui.components.AvatarPose
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.components.drawAvatar
import com.aincrad.launcher.ui.components.drawAvatarAt
import com.aincrad.launcher.ui.theme.Rajdhani
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.world.field.drawMount
import com.aincrad.launcher.ui.world.field.saddleHeight
import com.aincrad.launcher.ui.world.field.seat2D
import com.aincrad.launcher.ui.world.field.sizeMul
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/** Peran NPC di kota. */
enum class NpcRole(val title: String) {
    QUEST("Quest & Hadiah"),
    SMITH("Senjata & Armor"),
    ALCHEMIST("Potion & Item"),
    MERCHANT("Pasar & Premium"),
    STABLE("Tunggangan"),
    GUARD("Gerbang & Colosseum"),
    GUIDE("Pemandu Dunia"),
    CLASS("Guru Kelas"),
    SIDE("Quest Sampingan"),
    TELEPORT("Teleport Antar Kota"),
    TAVERN("Kedai Petualang · Rekrut Party"),
    MAIL("Kotak Surat & Kurir"),
    BANK("Gudang Kota & Simpanan Gold"),
    TEMPLE("Kuil Cahaya · Berkat"),
    PET("Pet & Roh Pendamping"),
    AIRSHIP("Kapal Udara & Pelayaran"),
    GUILD("Guild & Perang Wilayah"),
    AUCTION("Balai Lelang"),
}

internal data class CityNpc(val role: NpcRole, val name: String, val look: AvatarLook, val x: Float, val y: Float, val key: String = "", val title: String? = null) {
    /** Judul yang tampil di papan nama & dialog (bisa khusus per kota). */
    val titleText: String get() = title ?: role.title
}

/** NPC layanan Wilwatikta: 16 NPC di Alun-alun Agung dan 4 distrik. */
private fun archosNpcs(): List<CityNpc> = listOf(
    CityNpc(NpcRole.QUEST, "Kanselir Agung Aldric", AvatarLook(Race.HUMAN, CharClass.CLERIC, Gender.MALE, hairColor = 7, outfitColor = 4, skinTone = 0, hairStyle = HairStyle.LONG), 0f, 0f, title = "Quest Utama & Reputasi"),
    CityNpc(NpcRole.SMITH, "Master Torin", AvatarLook(Race.DWARF, CharClass.KNIGHT, Gender.MALE, hairColor = 2, outfitColor = 0, skinTone = 1, hairStyle = HairStyle.SHORT), 0f, 0f, title = "Pandai Besi Agung"),
    CityNpc(NpcRole.ALCHEMIST, "Herbalis Sera", AvatarLook(Race.ELF, CharClass.MAGE, Gender.FEMALE, hairColor = 3, outfitColor = 3, skinTone = 0, hairStyle = HairStyle.PONYTAIL), 0f, 0f, title = "Alkemis & Ramuan"),
    CityNpc(NpcRole.MERCHANT, "Broker Midas", AvatarLook(Race.HUMAN, CharClass.ARCHER, Gender.MALE, hairColor = 6, outfitColor = 6, skinTone = 2, hairStyle = HairStyle.SHORT), 0f, 0f, title = "Rumah Lelang & Pasar"),
    CityNpc(NpcRole.STABLE, "Quartermaster Elara", AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.FEMALE, hairColor = 1, outfitColor = 1, skinTone = 0, hairStyle = HairStyle.PONYTAIL), 0f, 0f, title = "Toko Faksi · Tunggangan Kerajaan"),
    CityNpc(NpcRole.GUARD, "Instruktur Rex", AvatarLook(Race.BEASTKIN, CharClass.SWORDSMAN, Gender.MALE, hairColor = 0, outfitColor = 2, skinTone = 2, hairStyle = HairStyle.SPIKY), 0f, 0f, title = "Arena Latihan · PvP · Floor Boss"),
    CityNpc(NpcRole.GUIDE, "Nelayan Tua Barnaby", AvatarLook(Race.HUMAN, CharClass.ARCHER, Gender.MALE, hairColor = 7, outfitColor = 5, skinTone = 3, hairStyle = HairStyle.SHORT), 0f, 0f, title = "Pemandu Dunia · Dermaga"),
    CityNpc(NpcRole.CLASS, "Archmage Solis", AvatarLook(Race.ELF, CharClass.MAGE, Gender.MALE, hairColor = 4, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), 0f, 0f, title = "Guru Kelas · Job & Cabang"),
    CityNpc(NpcRole.TELEPORT, "Arsiparis Lyra", AvatarLook(Race.ELF, CharClass.MAGE, Gender.FEMALE, hairColor = 7, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), 0f, 0f, title = "Penjaga Menara Teleport"),
    CityNpc(NpcRole.TAVERN, "Kapten Vane", AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.MALE, hairColor = 0, outfitColor = 1, skinTone = 1, hairStyle = HairStyle.SHORT), 0f, 0f, title = "Party & Raid"),
    CityNpc(NpcRole.MAIL, "Kurir Pip", AvatarLook(Race.BEASTKIN, CharClass.ARCHER, Gender.MALE, hairColor = 2, outfitColor = 6, skinTone = 1, hairStyle = HairStyle.SPIKY), 0f, 0f),
    CityNpc(NpcRole.BANK, "Matron Clara", AvatarLook(Race.HUMAN, CharClass.CLERIC, Gender.FEMALE, hairColor = 5, outfitColor = 4, skinTone = 0, hairStyle = HairStyle.SHOULDER), 0f, 0f),
    CityNpc(NpcRole.TEMPLE, "Pendeta Agung Aurelia", AvatarLook(Race.ANGEL, CharClass.CLERIC, Gender.FEMALE, hairColor = 0, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), 0f, 0f),
    CityNpc(NpcRole.PET, "Pawang Luna", AvatarLook(Race.BEASTKIN, CharClass.ARCHER, Gender.FEMALE, hairColor = 6, outfitColor = 3, skinTone = 0, hairStyle = HairStyle.TWIN_TAILS), 0f, 0f),
    CityNpc(NpcRole.AIRSHIP, "Kapten Sterling", AvatarLook(Race.HUMAN, CharClass.SWORDSMAN, Gender.MALE, hairColor = 3, outfitColor = 0, skinTone = 2, hairStyle = HairStyle.MEDIUM), 0f, 0f),
    CityNpc(NpcRole.GUILD, "Komandan Gareth", AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.MALE, hairColor = 1, outfitColor = 0, skinTone = 0, hairStyle = HairStyle.SHORT), 0f, 0f),
)

/** Tetua, pandai besi, tabib, saudagar, dan pawang tiap desa. */
private val VILLAGE_NPCS: Map<WorldArea, List<String>> = mapOf(
    WorldArea.POHPITU to listOf("Tetua Wukir", "Empu Lempung", "Tabib Sarwi", "Saudagar Prana", "Pawang Jati"),
    WorldArea.WATUGALUH to listOf("Tetua Wulung", "Empu Galuh", "Tabib Ratri", "Saudagar Kanaka", "Pawang Seta"),
    WorldArea.TAMWLANG to listOf("Tetua Rakryan", "Empu Kerta", "Tabib Lastri", "Saudagar Bondan", "Pawang Damar"),
    WorldArea.CANGGU to listOf("Tetua Naladipa", "Empu Supa", "Tabib Kinasih", "Saudagar Wangsa", "Pawang Kuda Raras"),
    WorldArea.SIMPING to listOf("Tetua Harihara", "Empu Wesi", "Tabib Sekarwangi", "Saudagar Manik", "Pawang Lembu Arga"),
    WorldArea.KUDADU to listOf("Tetua Pandakan", "Empu Baja", "Tabib Winarti", "Saudagar Sela", "Pawang Gunung Wira"),
    WorldArea.MINANGA to listOf("Tetua Hyang Tirta", "Empu Jangkar", "Tabib Mayang", "Saudagar Sagara", "Pawang Laut Ombak"),
    WorldArea.KOTAKAPUR to listOf("Tetua Kedatuan", "Empu Timah", "Tabib Rembulan", "Saudagar Bangka", "Pawang Pantai Karang"),
    WorldArea.MUARAJAMBI to listOf("Tetua Dharmakirti", "Empu Tembaga", "Tabib Melur", "Saudagar Batang Hari", "Pawang Gajah Sena"),
    WorldArea.PEKAT to listOf("Tetua Abdul Kasim", "Empu Bara", "Tabib Arum", "Saudagar Kawa", "Pawang Kuda Lere"),
    WorldArea.SANGGAR to listOf("Tetua Ismail", "Empu Lahar", "Tabib Dahlia", "Saudagar Moyo", "Pawang Kerbau Loka"),
    WorldArea.MAMENANG to listOf("Tetua Sedah", "Empu Panuluh", "Tabib Sekartaji", "Saudagar Galuh", "Pawang Kuda Panji"),
    WorldArea.HANTANG to listOf("Tetua Ngantang", "Empu Sela", "Tabib Kili Suci", "Saudagar Wara", "Pawang Sapi Tunggul"),
    WorldArea.JARING to listOf("Tetua Gandra", "Empu Lembu", "Tabib Kirana", "Saudagar Kebo", "Pawang Macan Kumbang"),
    WorldArea.DOMPU to listOf("Tetua Sirajuddin", "Empu Parang", "Tabib Cempaka", "Saudagar Sape", "Pawang Kuda Sumba"),
)

internal fun npcsFor(city: WorldArea): List<CityNpc> {
    if (city == WorldArea.ARCHOS) return archosNpcs().mapIndexed { i, n -> n.copy(x = 0.06f + (i % 8) * 0.12f, y = if (i < 8) 0.55f else 0.7f) } + sideGivers(city)
    val suffix = VILLAGE_NPCS[city]?.let { it + listOf("Penjaga Gerbang", "Pemandu Yui", "Guru Kelas Heath") } ?: when (city) {
        WorldArea.PORT -> listOf("Tetua Maren", "Pandai Besi Odo", "Alkemis Sela", "Saudagar Rafi", "Pawang Liora", "Kapten Garda", "Navigator Ilsa", "Laksamana Bren")
        WorldArea.FORTRESS -> listOf("Tetua Valen", "Empu Grom", "Alkemis Nyx", "Saudagar Kael", "Penjinak Drakon", "Komandan Hale", "Juru Kisah Orin", "Grandmaster Varr")
        WorldArea.URBUS -> listOf("Tetua Bram", "Empu Tauron", "Alkemis Selka", "Saudagar Haddo", "Pawang Banteng Rina", "Penjaga Tangga Orvo", "Pemandu Mesa Lin", "Guru Kelas Darius")
        WorldArea.DAHA -> listOf("Tetua Amiluhur", "Empu Tan Akung", "Tabib Candra", "Saudagar Kameswara", "Pawang Dirgantara", "Senapati Sarwajala", "Juru Ramal Dewayani", "Resi Kanwa")
        WorldArea.SARANJANA -> listOf("Tetua Sampuraga", "Empu Halimun", "Tabib Kencana", "Saudagar Intan", "Pawang Enggang", "Panglima Wening", "Juru Kunci Halus", "Resi Purnama")
        WorldArea.TAMBORA -> listOf("Tetua Wiraguna", "Empu Sengkala", "Tabib Melati", "Saudagar Rangga", "Pawang Turangga", "Senapati Braja", "Juru Gali Sekar", "Resi Wanabaya")
        WorldArea.TIDEWATER -> listOf("Tetua Marisol", "Empu Corvo", "Alkemis Naia", "Saudagar Luca", "Pawang Laut Sirio", "Kapten Dermaga Vito", "Pemandu Gondola Lira", "Guru Kelas Dorian")
        WorldArea.SYLVARIA -> listOf("Tetua Elowen", "Penempa Thalor", "Peracik Lyra", "Saudagar Fae", "Penunggang Griffin Sena", "Penjaga Akar", "Penjaga Pohon Aeris", "Arch-Druid Miren")
        else -> listOf("Tetua Aldric", "Pandai Besi Brom", "Alkemis Mira", "Saudagar Fenn", "Penjaga Kandang Tara", "Penjaga Gerbang", "Pemandu Yui", "Guru Kelas Heath")
    }
    return listOf(
        CityNpc(NpcRole.QUEST, suffix[0], AvatarLook(Race.HUMAN, CharClass.CLERIC, Gender.MALE, hairColor = 3, outfitColor = 4, skinTone = 0, hairStyle = HairStyle.LONG), 0.14f, 0.60f),
        CityNpc(NpcRole.SMITH, suffix[1], AvatarLook(Race.DWARF, CharClass.KNIGHT, Gender.MALE, hairColor = 1, outfitColor = 0, skinTone = 1, hairStyle = HairStyle.SHORT), 0.30f, 0.52f),
        CityNpc(NpcRole.ALCHEMIST, suffix[2], AvatarLook(Race.ELF, CharClass.MAGE, Gender.FEMALE, hairColor = 6, outfitColor = 5, skinTone = 0, hairStyle = HairStyle.TWIN_TAILS), 0.46f, 0.50f),
        CityNpc(NpcRole.MERCHANT, suffix[3], AvatarLook(Race.HUMAN, CharClass.ARCHER, Gender.MALE, hairColor = 0, outfitColor = 6, skinTone = 2, hairStyle = HairStyle.SPIKY), 0.62f, 0.52f),
        CityNpc(NpcRole.STABLE, suffix[4], AvatarLook(Race.BEASTKIN, CharClass.ARCHER, Gender.FEMALE, hairColor = 1, outfitColor = 3, skinTone = 1, hairStyle = HairStyle.PONYTAIL), 0.78f, 0.56f),
        CityNpc(NpcRole.GUARD, suffix[5], AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.MALE, hairColor = 0, outfitColor = 1, skinTone = 0, hairStyle = HairStyle.SHORT), 0.92f, 0.64f),
        CityNpc(NpcRole.GUIDE, suffix[6], AvatarLook(Race.ANGEL, CharClass.CLERIC, Gender.FEMALE, hairColor = 0, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), 0.06f, 0.72f),
        CityNpc(NpcRole.CLASS, suffix[7], AvatarLook(Race.HUMAN, CharClass.KNIGHT, Gender.MALE, hairColor = 5, outfitColor = 2, skinTone = 0, hairStyle = HairStyle.SHORT), 0.86f, 0.46f),
        CityNpc(NpcRole.TELEPORT, "Penjaga Kristal Teleport", AvatarLook(Race.ELF, CharClass.MAGE, Gender.FEMALE, hairColor = 7, outfitColor = 7, skinTone = 0, hairStyle = HairStyle.LONG), 0.5f, 0.3f),
    ) + (if (city == WorldArea.URBUS) listOf(
        CityNpc(NpcRole.TAVERN, "Nyonya Kedai Greta", AvatarLook(Race.HUMAN, CharClass.CLERIC, Gender.FEMALE, hairColor = 1, outfitColor = 6, skinTone = 1, hairStyle = HairStyle.PONYTAIL), 0.30f, 0.70f),
    ) else emptyList()) + sideGivers(city)
}

/** NPC quest sampingan di kota [city] (termasuk walikota & papan quest). */
private fun sideGivers(city: WorldArea): List<CityNpc> =
    com.aincrad.launcher.domain.model.SideQuests.givers.filter { it.city == city.name }.mapIndexed { i, g ->
        CityNpc(
            NpcRole.SIDE, g.name,
            com.aincrad.launcher.domain.model.HiddenClass.byNpc(g.key)?.let { h ->
                // penjaga Hidden Class berpakaian seperti warga biasa
                AvatarLook(Race.HUMAN, if (h.pair.first() == CharClass.MAGE) CharClass.MAGE else CharClass.ARCHER, if (h.ordinal in listOf(1, 3, 5)) Gender.FEMALE else Gender.MALE,
                    hairColor = h.ordinal, outfitColor = 7 - h.ordinal, skinTone = h.ordinal % 3, hairStyle = HairStyle.LONG)
            } ?: com.aincrad.launcher.domain.model.JobTrials.masterByKey(g.key)?.let { m ->
                AvatarLook(
                    if (m.city == "SYLVARIA") Race.ELF else Race.HUMAN, m.cls,
                    if (m.cls == CharClass.CLERIC || m.cls == CharClass.ASSASSIN) Gender.FEMALE else Gender.MALE,
                    hairColor = (m.level + 3) % 8, outfitColor = (m.level / 3) % 8, skinTone = m.level % 3, hairStyle = HairStyle.LONG,
                )
            } ?: AvatarLook(
                if (i % 2 == 0) Race.HUMAN else Race.BEASTKIN, if (i % 2 == 0) CharClass.ARCHER else CharClass.SWORDSMAN,
                if (g.name.length % 2 == 0) Gender.FEMALE else Gender.MALE,
                hairColor = (g.name.length + i) % 8, outfitColor = (g.name.length * 3) % 8, skinTone = i % 4,
                hairStyle = if (i % 2 == 0) HairStyle.PONYTAIL else HairStyle.SPIKY,
            ),
            0.2f + i * 0.5f, 0.66f, key = g.key,
        )
    }

/** Area field tempat target quest berada. */
fun questArea(targetId: String, type: QuestType): WorldArea = when {
    type == QuestType.GATHER && targetId == "ore" -> WorldArea.MINES
    targetId == "wolf" -> WorldArea.WOODS
    targetId == "hornet" -> WorldArea.HIVE
    targetId == "kobold" -> WorldArea.MINES
    targetId == "treant" -> WorldArea.RUINS
    targetId == "chief" -> WorldArea.DUNGEON
    targetId == "slime" -> WorldArea.LAKE
    targetId == "bull" -> WorldArea.PASTURE
    targetId == "toad" -> WorldArea.PASTURE
    targetId == "lizard" -> WorldArea.MESA
    targetId == "scorpion" -> WorldArea.CANYON
    targetId == "taurus" -> WorldArea.VALLEY
    targetId == "taurus_king" -> WorldArea.LABYRINTH2
    targetId == "nepenthes" -> WorldArea.GLADE
    targetId == "wisp" -> WorldArea.MOOR
    targetId == "spider" -> WorldArea.FALLS
    targetId == "gargoyle" -> WorldArea.FROST
    targetId == "dark_elf" -> WorldArea.ELFWOOD
    targetId == "golem" -> WorldArea.FROST
    targetId == "nerius" -> WorldArea.LABYRINTH3
    targetId == "crab" -> WorldArea.REEF
    targetId == "jelly" -> WorldArea.LAGOON
    targetId == "turtle" -> WorldArea.PEARL
    targetId == "sahagin" -> WorldArea.WRECK
    targetId == "serpent" -> WorldArea.STORM
    targetId == "thalassa" -> WorldArea.LABYRINTH4
    targetId == "komodo" -> WorldArea.ASHLAND
    targetId == "arwah" -> WorldArea.BURIED
    targetId == "banaspati" -> WorldArea.SULFUR
    targetId == "magma" -> WorldArea.LAVA
    targetId == "dwarapala" -> WorldArea.TEMPLES
    targetId == "malvegar" -> WorldArea.LABYRINTH5
    targetId == "wayang" -> WorldArea.SUNDIAL
    targetId == "garuda" -> WorldArea.GEARWOOD
    targetId == "lontar" -> WorldArea.KAMANDANU
    targetId == "pasir" -> WorldArea.SANDS
    targetId == "buto" -> WorldArea.CLOCKS
    targetId == "kala" -> WorldArea.LABYRINTH6
    else -> WorldArea.PLAINS
}

private data class CityTheme(val sky: List<Color>, val roofs: List<Color>, val wall: Color, val ground: Color)

private fun themeOf(city: WorldArea) = when (city) {
    WorldArea.PORT -> CityTheme(listOf(Color(0xFF5EB6E8), Color(0xFFBDE6F7)), listOf(Color(0xFF1565C0), Color(0xFF00838F), Color(0xFFEF6C00)), Color(0xFFF5EBDD), Color(0xFFD8C9A8))
    WorldArea.URBUS -> CityTheme(listOf(Color(0xFFF0A868), Color(0xFFFFE3B8)), listOf(Color(0xFFB4532A), Color(0xFF8D5A3B), Color(0xFF5E7D4A)), Color(0xFFEBD3B0), Color(0xFFD7B48A))
    WorldArea.ARCHOS -> CityTheme(listOf(Color(0xFF7EC8F0), Color(0xFFF5F0E0)), listOf(Color(0xFFC0502E), Color(0xFF2F5D9C), Color(0xFFB8860B)), Color(0xFFF2EDE2), Color(0xFFD8D2C4))
    WorldArea.FORTRESS -> CityTheme(listOf(Color(0xFF3A4A6B), Color(0xFFB59B8B)), listOf(Color(0xFF4E342E), Color(0xFF37474F), Color(0xFF8E1B1B)), Color(0xFF9E9E9E), Color(0xFF8D8478))
    else -> CityTheme(listOf(Color(0xFF7EC8F0), Color(0xFFFFF1D6)), listOf(Color(0xFFC62828), Color(0xFF6D4C41), Color(0xFF2E7D32)), Color(0xFFFFF3E0), Color(0xFFCFC2A3))
}

/**
 * Kota utama: alun-alun dengan NPC. Ketuk NPC → karakter berjalan ke NPC → dialog.
 */
@Composable
fun SaoCityScreen(
    city: WorldArea,
    character: CharacterState,
    playerName: String,
    onOpenShop: (ShopTab) -> Unit,
    onClaimQuest: () -> Unit,
    onGoArea: (WorldArea) -> Unit,
    onArena: () -> Unit,
    onBoss: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenStatus: () -> Unit,
    onBuyMount: (String) -> Unit,
    onSetMount: (String?) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    val npcs = remember(city) { npcsFor(city) }
    val theme = remember(city) { themeOf(city) }
    val textMeasurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val time by rememberInfiniteTransition(label = "city").animateFloat(
        0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing), RepeatMode.Restart), label = "cityTime",
    )
    val playerX = remember { Animatable(0.5f) }
    val playerY = remember { Animatable(0.82f) }
    var walking by remember { mutableStateOf(false) }
    var facingRight by remember { mutableStateOf(true) }
    var active by remember { mutableStateOf<CityNpc?>(null) }

    fun walkTo(npc: CityNpc) {
        if (walking) return
        onPlaySound(SaoSfx.CLICK)
        active = null
        scope.launch {
            walking = true
            val tx = npc.x + if (npc.x > 0.5f) -0.07f else 0.07f
            val ty = npc.y + 0.08f
            facingRight = tx > playerX.value
            val dist = abs(tx - playerX.value) + abs(ty - playerY.value)
            val ms = (dist * 2200).toInt().coerceIn(250, 1600)
            launch { playerY.animateTo(ty, tween(ms, easing = LinearEasing)) }
            playerX.animateTo(tx, tween(ms, easing = LinearEasing))
            walking = false
            facingRight = npc.x > playerX.value
            onPlaySound(SaoSfx.MENU_OPEN)
            active = npc
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(npcs) {
                    detectTapGestures { p ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val hit = npcs.minByOrNull { n -> abs(n.x * w - p.x) + abs((n.y * h - npcHeight(h) * 0.45f) - p.y) }
                        if (hit != null && abs(hit.x * w - p.x) < npcHeight(h) * 0.45f && abs(hit.y * h - npcHeight(h) * 0.45f - p.y) < npcHeight(h) * 0.6f) {
                            walkTo(hit)
                        } else {
                            active = null
                        }
                    }
                },
        ) {
            drawCityBackdrop(theme, time, city)
            val nh = npcHeight(size.height)
            // Urutkan berdasarkan y supaya yang di depan menutupi yang di belakang
            val ordered = (npcs.map { it.y to it } + listOf(playerY.value to null)).sortedBy { it.first }
            ordered.forEach { (_, npc) ->
                if (npc != null) {
                    val foot = Offset(npc.x * size.width, npc.y * size.height)
                    val k = 0.85f + npc.y * 0.25f
                    drawAvatarAt(
                        npc.look, colors.accent, foot, nh * k,
                        AvatarPose(bob = sin(time * 2.4f + npc.x * 9f) * 1.2f, blink = (time + npc.x * 3f) % 4f > 3.85f, turn = if (npc.x > playerX.value) -0.4f else 0.4f),
                        facing = if (npc.x > playerX.value) -1f else 1f,
                    )
                    // Tanda di atas kepala
                    val markY = foot.y - nh * k * 1.02f
                    val mark = when {
                        npc.role == NpcRole.QUEST && character.questReady -> "?"
                        npc.role == NpcRole.QUEST && character.currentQuest != null -> "!"
                        else -> null
                    }
                    val bounce = sin(time * 4f) * 4f
                    if (mark != null) {
                        drawCircle(Color(0xFFFFD54F), radius = 13.dp.toPx(), center = Offset(foot.x, markY - 12.dp.toPx() + bounce))
                        val l = textMeasurer.measure(com.aincrad.launcher.ui.i18n.tr(mark), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF3E2723)))
                        drawText(l, topLeft = Offset(foot.x - l.size.width / 2f, markY - 12.dp.toPx() + bounce - l.size.height / 2f))
                    }
                    val name = textMeasurer.measure(com.aincrad.launcher.ui.i18n.tr(npc.name), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFFFFF59D)))
                    val role = textMeasurer.measure(com.aincrad.launcher.ui.i18n.tr(npc.titleText), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 9.sp, color = Color.White))
                    val tagW = maxOf(name.size.width, role.size.width) + 14.dp.toPx()
                    val tagTop = foot.y + 4.dp.toPx()
                    drawRoundRect(Color(0xB3000000), topLeft = Offset(foot.x - tagW / 2f, tagTop), size = Size(tagW, (name.size.height + role.size.height).toFloat() + 4.dp.toPx()), cornerRadius = CornerRadius(8.dp.toPx()))
                    drawText(name, topLeft = Offset(foot.x - name.size.width / 2f, tagTop + 1.dp.toPx()))
                    drawText(role, topLeft = Offset(foot.x - role.size.width / 2f, tagTop + name.size.height))
                } else {
                    // Pemain
                    val foot = Offset(playerX.value * size.width, playerY.value * size.height)
                    val ph = time * 9f
                    val mount = character.mountDef
                    val dir = if (facingRight) 1f else -1f
                    if (mount != null) {
                        val mk = nh / 150f
                        withTransform({ scale(mk, mk, pivot = foot) }) {
                            drawMount(mount.kind, foot.x, foot.y, dir, ph, walking, time, colors.accent)
                        }
                        val (seatFwd, seatH) = mount.kind.seat2D()
                        val saddle = foot.y - seatH * mk
                        drawAvatarAt(character.displayLook, colors.accent, Offset(foot.x + dir * seatFwd * mk, saddle + nh * 0.53f), nh,
                            AvatarPose(walkPhase = ph, mounted = true, turn = 0.5f, bob = sin(time * 2.6f) * 1.1f), facing = dir)
                    } else {
                        drawOval(Color.Black.copy(alpha = 0.25f), topLeft = Offset(foot.x - nh * 0.22f, foot.y - nh * 0.06f), size = Size(nh * 0.44f, nh * 0.12f))
                        drawAvatarAt(character.displayLook, colors.accent, foot, nh,
                            AvatarPose(walkPhase = ph, isWalking = walking, turn = 0.55f, bob = if (walking) 0f else sin(time * 2.6f) * 1.1f, blink = time % 3.6f > 3.45f), facing = dir)
                    }
                    val pn = textMeasurer.measure(com.aincrad.launcher.ui.i18n.tr(playerName), TextStyle(fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White))
                    val top = foot.y - nh * (if (mount != null) 1.5f else 1.08f)
                    drawRoundRect(Color(0x99000000), topLeft = Offset(foot.x - pn.size.width / 2f - 6.dp.toPx(), top), size = Size(pn.size.width + 12.dp.toPx(), pn.size.height.toFloat()), cornerRadius = CornerRadius(8.dp.toPx()))
                    drawText(pn, topLeft = Offset(foot.x - pn.size.width / 2f, top))
                }
            }
        }

        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB3000000))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(city.label.uppercase(), style = SaoTypography.panelTitle, color = Color.White)
                Text("Ketuk NPC untuk berbicara", style = SaoTypography.itemCaption, color = Color(0xFFFFE082))
            }
            Spacer(Modifier.weight(1f))
            Pill(Icons.Filled.MonetizationOn, Color(0xFFFFD54F), formatAmount(character.col))
            Spacer(Modifier.width(6.dp))
            Pill(Icons.Filled.Diamond, Color(0xFF80DEEA), formatAmount(character.diamond))
            Spacer(Modifier.width(8.dp))
            TopIcon(Icons.Filled.Person) { onPlaySound(SaoSfx.CLICK); onOpenStatus() }
            Spacer(Modifier.width(6.dp))
            TopIcon(Icons.Filled.Map) { onPlaySound(SaoSfx.CLICK); onOpenMap() }
        }

        // Dialog NPC
        AnimatedVisibility(
            visible = active != null,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(10.dp),
        ) {
            val npc = active
            if (npc != null) {
                NpcDialog(
                    npc = npc,
                    city = city,
                    character = character,
                    onClose = { onPlaySound(SaoSfx.CLICK); active = null },
                    onOpenShop = { tab -> onPlaySound(SaoSfx.CLICK); active = null; onOpenShop(tab) },
                    onClaimQuest = { onPlaySound(SaoSfx.CLICK); onClaimQuest() },
                    onGoArea = { a -> onPlaySound(SaoSfx.MENU_OPEN); onGoArea(a) },
                    onArena = { onPlaySound(SaoSfx.MENU_OPEN); onArena() },
                    onBoss = { onPlaySound(SaoSfx.MENU_OPEN); onBoss() },
                    onOpenMap = { onPlaySound(SaoSfx.CLICK); onOpenMap() },
                    onBuyMount = { id -> onPlaySound(SaoSfx.CLICK); onBuyMount(id) },
                    onSetMount = { id -> onPlaySound(SaoSfx.CLICK); onSetMount(id) },
                )
            }
        }
    }
}

private fun npcHeight(h: Float) = h * 0.40f

/** Latar alun-alun kota: langit, kastel jauh, deretan rumah, lantai batu, air mancur. */
private fun DrawScope.drawCityBackdrop(theme: CityTheme, time: Float, city: WorldArea) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.42f
    drawRect(Brush.verticalGradient(theme.sky, endY = horizon))
    // Awan
    for (i in 0 until 4) {
        val cx = ((i * 0.31f + time * 0.004f) % 1.2f - 0.1f) * w
        val cy = h * (0.08f + (i % 2) * 0.07f)
        drawOval(Color.White.copy(alpha = 0.8f), topLeft = Offset(cx - 60f, cy - 14f), size = Size(120f, 34f))
        drawOval(Color.White.copy(alpha = 0.8f), topLeft = Offset(cx - 30f, cy - 30f), size = Size(70f, 40f))
    }
    // Kastel / mercusuar jauh
    val castleC = lerp(theme.sky[0], Color(0xFF263238), 0.45f)
    if (city == WorldArea.PORT) {
        drawRect(Color(0xFF4FC3F7), topLeft = Offset(0f, horizon - h * 0.05f), size = Size(w, h * 0.05f))
        drawRect(castleC, topLeft = Offset(w * 0.82f, horizon - h * 0.30f), size = Size(w * 0.03f, h * 0.25f))
        drawCircle(Color(0xFFFFF59D).copy(alpha = 0.6f + 0.4f * sin(time * 2f)), radius = h * 0.02f, center = Offset(w * 0.835f, horizon - h * 0.31f))
    } else {
        listOf(0.20f to 0.22f, 0.27f to 0.30f, 0.34f to 0.22f).forEach { (x, th) ->
            drawRect(castleC, topLeft = Offset(w * x, horizon - h * th), size = Size(w * 0.05f, h * th))
            drawPath(Path().apply { moveTo(w * x - w * 0.006f, horizon - h * th); lineTo(w * (x + 0.025f), horizon - h * (th + 0.08f)); lineTo(w * (x + 0.056f), horizon - h * th); close() }, lerp(castleC, theme.roofs[0], 0.4f))
        }
        drawRect(castleC, topLeft = Offset(w * 0.20f, horizon - h * 0.14f), size = Size(w * 0.19f, h * 0.14f))
    }
    // Deretan rumah
    var x = -w * 0.02f
    var i = 0
    while (x < w) {
        val bw = w * (0.10f + (i % 3) * 0.02f)
        val bh = h * (0.20f + (i % 2) * 0.05f)
        val top = horizon + h * 0.02f - bh
        drawRect(Brush.verticalGradient(listOf(theme.wall, lerp(theme.wall, Color.Black, 0.18f)), startY = top, endY = horizon + h * 0.02f), topLeft = Offset(x, top), size = Size(bw, bh))
        // Rangka kayu
        drawLine(Color(0xFF6D4C41), Offset(x, top + bh * 0.45f), Offset(x + bw, top + bh * 0.45f), strokeWidth = 4f)
        drawLine(Color(0xFF6D4C41), Offset(x + bw * 0.5f, top), Offset(x + bw * 0.5f, top + bh), strokeWidth = 3f)
        val roof = theme.roofs[i % theme.roofs.size]
        drawPath(Path().apply { moveTo(x - bw * 0.06f, top); lineTo(x + bw * 0.5f, top - bh * 0.45f); lineTo(x + bw * 1.06f, top); close() }, Brush.verticalGradient(listOf(lerp(roof, Color.White, 0.2f), roof), startY = top - bh * 0.45f, endY = top))
        // Jendela bercahaya
        listOf(0.22f, 0.66f).forEach { wx ->
            drawRoundRect(Color(0xFFFFE082), topLeft = Offset(x + bw * wx, top + bh * 0.15f), size = Size(bw * 0.14f, bh * 0.18f), cornerRadius = CornerRadius(4f))
            drawRoundRect(Color(0xFF5D4037), topLeft = Offset(x + bw * wx, top + bh * 0.15f), size = Size(bw * 0.14f, bh * 0.18f), cornerRadius = CornerRadius(4f), style = Stroke(3f))
        }
        drawRoundRect(Color(0xFF6D4C41), topLeft = Offset(x + bw * 0.40f, top + bh * 0.58f), size = Size(bw * 0.2f, bh * 0.42f), cornerRadius = CornerRadius(8f))
        x += bw + w * 0.01f
        i++
    }
    // Lantai batu alun-alun (perspektif)
    val floorTop = horizon + h * 0.02f
    drawRect(Brush.verticalGradient(listOf(lerp(theme.ground, Color.Black, 0.12f), theme.ground, lerp(theme.ground, Color.White, 0.1f)), startY = floorTop, endY = h), topLeft = Offset(0f, floorTop), size = Size(w, h - floorTop))
    var row = 0
    var yy = floorTop
    while (yy < h) {
        val rh = (h - floorTop) * (0.05f + row * 0.012f)
        drawLine(Color(0x33000000), Offset(0f, yy), Offset(w, yy), strokeWidth = 2f)
        val tileW = w * (0.05f + row * 0.008f)
        var tx = if (row % 2 == 0) 0f else -tileW / 2f
        while (tx < w) {
            drawLine(Color(0x22000000), Offset(tx, yy), Offset(tx, yy + rh), strokeWidth = 2f)
            tx += tileW
        }
        yy += rh
        row++
    }
    // Air mancur di tengah
    val fc = Offset(w * 0.5f, h * 0.60f)
    drawOval(Color(0xFF9E9E9E), topLeft = Offset(fc.x - w * 0.09f, fc.y - h * 0.05f), size = Size(w * 0.18f, h * 0.10f))
    drawOval(Brush.radialGradient(listOf(Color(0xFF81D4FA), Color(0xFF0288D1)), center = fc, radius = w * 0.08f), topLeft = Offset(fc.x - w * 0.08f, fc.y - h * 0.04f), size = Size(w * 0.16f, h * 0.08f))
    drawRect(Color(0xFFBDBDBD), topLeft = Offset(fc.x - w * 0.008f, fc.y - h * 0.13f), size = Size(w * 0.016f, h * 0.12f))
    for (j in 0 until 6) {
        val p = ((time * 0.8f + j / 6f) % 1f)
        val dx = (j - 2.5f) * w * 0.012f * p
        drawCircle(Color(0xCCE1F5FE), radius = 4f * (1f - p) + 2f, center = Offset(fc.x + dx, fc.y - h * 0.14f + p * h * 0.12f - sin(p * 3.14f) * h * 0.03f))
    }
    // Lampu jalan
    listOf(0.06f, 0.38f, 0.62f, 0.96f).forEach { lx ->
        val bx = w * lx
        val by = h * 0.72f
        drawLine(Color(0xFF37474F), Offset(bx, by), Offset(bx, by - h * 0.22f), strokeWidth = 6f)
        drawCircle(Color(0x55FFE082), radius = h * 0.04f, center = Offset(bx, by - h * 0.23f))
        drawCircle(Color(0xFFFFE082), radius = h * 0.012f, center = Offset(bx, by - h * 0.23f))
    }
}

@Composable
internal fun NpcDialog(
    npc: CityNpc,
    city: WorldArea,
    character: CharacterState,
    onClose: () -> Unit,
    onOpenShop: (ShopTab) -> Unit,
    onClaimQuest: () -> Unit,
    onGoArea: (WorldArea) -> Unit,
    onArena: () -> Unit,
    onBoss: () -> Unit,
    onOpenMap: () -> Unit,
    onBuyMount: (String) -> Unit,
    onSetMount: (String?) -> Unit,
    onAdvanceClass: () -> Unit = {},
    onLeaveCity: (() -> Unit)? = null,
    secret: SecretActions = SecretActions(),
    playerName: String = "",
    quests: QuestActions = QuestActions(),
    pets: PetActions = PetActions(),
    onTeleport: (WorldArea) -> Unit = {},
) {
    val colors = SaoTheme.colors
    // Berbicara dengan NPC memajukan quest TEMUI / ANTAR yang menargetkan NPC ini
    androidx.compose.runtime.LaunchedEffect(npc.key, npc.role) {
        val key = if (npc.role == NpcRole.QUEST) "elder" else npc.key
        if (key.isNotEmpty()) QuestHooks.talk?.invoke(key)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xF21A2A44), Color(0xF20B1424))))
            .border(1.dp, Color(0xFF81D4FA), RoundedCornerShape(10.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SaoAvatarPortrait(npc.look, 44.dp, accent = colors.accent)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(npc.name.uppercase(), style = SaoTypography.chip, color = Color(0xFFFFF59D))
                Text(npc.titleText, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
            }
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(18.dp)) }
        }
        Spacer(Modifier.height(8.dp))
        val who = playerName.ifBlank { "Petualang" }
        val greet = when (npc.role) {
            NpcRole.QUEST -> "Ah, $who! Senang melihatmu kembali di ${city.label}."
            NpcRole.SMITH -> "Hei $who! Butuh pedang yang lebih tajam?"
            NpcRole.ALCHEMIST -> "Selamat datang, $who. Jaga kesehatanmu di luar sana."
            NpcRole.MERCHANT -> "Wah, $who! Pelanggan favoritku datang."
            NpcRole.STABLE -> "Halo $who! Hewan-hewanku sedang semangat hari ini."
            NpcRole.GUARD -> "Salam, $who. Gerbang siap dibuka kapan pun."
            NpcRole.GUIDE -> "Halo $who! Ada yang ingin kau ketahui tentang Aincrad?"
            NpcRole.CLASS -> "$who, kekuatanmu terus tumbuh. Mari kita lihat."
            NpcRole.TELEPORT -> "Selamat datang di Aula Utama, $who. Kristal ini menghubungkan semua kota. Perjalanan antar kota hanya lewat sini."
            NpcRole.SIDE -> "Oh, $who! Kebetulan sekali, aku butuh bantuan."
            NpcRole.TAVERN -> if (city == WorldArea.ARCHOS) "$who! Kapten Vane, koordinator party & raid. Nerius di Labirin Akar tidak bisa dikalahkan sendirian. Bentuk party di sini."
                else "Selamat datang di Kedai Petualang, $who! Boss Floor 2 terlalu berat dilawan sendirian. Sewa teman seperjalanan di sini."
            NpcRole.MAIL -> "Pip di sini! Ada surat untukmu, $who. Setiap hari aku membawa kiriman dari dewan kota."
            NpcRole.BANK -> "Selamat datang di Brankas Wilwatikta, $who. Gold di brankas bisa diambil oleh semua karaktermu."
            NpcRole.TEMPLE -> "Cahaya menyertaimu, $who. Terimalah berkat sebelum menghadapi kegelapan lantai ini."
            NpcRole.PET -> "Halo $who! Telur roh dan pet kecil di taman ini menunggu tuan baru."
            NpcRole.AIRSHIP -> "Ahoy, $who! Kapal udaraku terbang ke kota mana pun yang sudah kau temukan, termasuk lantai bawah."
            NpcRole.GUILD -> "Salam, $who. Benteng Guild ini pusat aliansi dan perang wilayah Wilwatikta."
            NpcRole.AUCTION -> "Selamat datang di Balai Lelang, $who."
        }
        Text(greet, style = SaoTypography.itemCaption, color = Color(0xFFFFF59D))
        Spacer(Modifier.height(4.dp))
        when (npc.role) {
            NpcRole.SIDE -> {
                SideQuestContent(npc.key, character, quests)
                com.aincrad.launcher.domain.model.JobTrials.masterByKey(npc.key)?.let { m ->
                    Spacer(Modifier.height(6.dp))
                    if (m.cls == character.charClass) ClassMasterContent(character, onAdvanceClass, secret.onChooseBranch)
                    else DialogText("${m.name}: \"Aku hanya melatih ${m.cls.label}. Carilah master ${character.charClass.label}: ${com.aincrad.launcher.domain.model.JobTrials.master(character.charClass).name}.\"")
                }
            }
            NpcRole.QUEST -> {
                val q = character.currentQuest
                val text = when {
                    q == null -> "Kau telah menyelesaikan semua tugas di lantai ini. Aincrad bangga padamu!"
                    character.questReady -> "Luar biasa! \"${q.title}\" selesai. Terimalah hadiahmu: ${q.rewardExp} EXP, ${formatAmount(q.rewardCol)} Gold."
                    else -> "Tugasmu: ${q.title}. ${q.description} (${character.questProgress}/${q.count})\nHadiah: ${q.rewardExp} EXP, ${formatAmount(q.rewardCol)} Gold."
                }
                DialogText(text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (q != null && character.questReady) DialogButton("KLAIM HADIAH", Color(0xFF66BB6A), Modifier.weight(1f), onClaimQuest)
                    if (q != null && !character.questReady) DialogButton("BERANGKAT", colors.accent, Modifier.weight(1f)) { onGoArea(questArea(q.targetId, q.type)) }
                    DialogButton("NANTI", Color.Gray, Modifier.weight(1f), onClose)
                }
            }
            NpcRole.SMITH -> {
                DialogText("Senjata dan zirah terbaik di ${city.label}! Tier ${city.tiers.first}-${city.tiers.last}, kualitas Common sampai ${if (city.tiers.last >= 5) "God" else if (city.tiers.last >= 4) "Myth" else "Legendary"}.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogButton("LIHAT EQUIPMENT", colors.accent, Modifier.weight(1f)) { onOpenShop(ShopTab.EQUIPMENT) }
                    DialogButton("JUAL", Color(0xFFFFB74D), Modifier.weight(1f)) { onOpenShop(ShopTab.SELL) }
                }
            }
            NpcRole.ALCHEMIST -> {
                DialogText("Potion segar! HP dan MP Potion siap menemani perburuanmu.")
                DialogButton("BELI POTION", Color(0xFFBA68C8), Modifier.fillMaxWidth()) { onOpenShop(ShopTab.ITEMS) }
            }
            NpcRole.MERCHANT -> {
                DialogText("Jual hasil buruanmu di sini. Ada juga barang premium dan penukaran kode kupon.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogButton("JUAL", Color(0xFFFFB74D), Modifier.weight(1f)) { onOpenShop(ShopTab.SELL) }
                    DialogButton("PREMIUM", Color(0xFF80DEEA), Modifier.weight(1f)) { onOpenShop(ShopTab.PREMIUM) }
                    DialogButton("TOP UP / KODE", Color(0xFFFFD54F), Modifier.weight(1f)) { onOpenShop(ShopTab.TOPUP) }
                }
            }
            NpcRole.STABLE -> {
                StableTabs(
                    mounts = {
                        DialogText(if (character.mount != null) "Tungganganmu terlihat sehat! Mau ganti atau turun?" else "Pilih tunggangan. Semakin tinggi grade, semakin cepat. Puncaknya: Naga!")
                        StableList(city, character, onBuyMount, onSetMount)
                    },
                    pets = { PetShop(character, pets) },
                )
            }
            NpcRole.GUARD -> {
                DialogText("Gerbang kota. Mau bertarung di Colosseum, menantang penguasa lantai, atau keluar kota?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogButton("COLOSSEUM", Color(0xFFE57373), Modifier.weight(1f), onArena)
                    DialogButton(if (character.level >= BOSS_MIN_LEVEL) "FLOOR BOSS" else "BOSS (LV $BOSS_MIN_LEVEL)", Color(0xFFFF7043), Modifier.weight(1f), onBoss)
                    DialogButton("KE FIELD", Color(0xFF9CCC65), Modifier.weight(1f)) { onLeaveCity?.invoke() ?: onGoArea(WorldArea.PLAINS) }
                    DialogButton("WORLD MAP", colors.accent, Modifier.weight(1f), onOpenMap)
                }
            }
            NpcRole.GUIDE -> GuideContent(character, city)
            NpcRole.CLASS -> ClassMasterTabs(character, onAdvanceClass, secret)
            NpcRole.TELEPORT -> TeleportContent(city, character, onTeleport)
            NpcRole.TAVERN -> {
                TavernContent(character)
                if (city == WorldArea.ARCHOS) {
                    Spacer(Modifier.height(6.dp))
                    DialogButton("BERANGKAT RAID · LABIRIN AKAR", Color(0xFFFF7043), Modifier.fillMaxWidth()) { onGoArea(WorldArea.LABYRINTH3) }
                }
            }
            NpcRole.MAIL -> MailContent(character)
            NpcRole.BANK -> BankContent(character)
            NpcRole.TEMPLE -> TempleContent(character)
            NpcRole.PET -> PetShop(character, pets)
            NpcRole.AIRSHIP -> {
                DialogText("Rute kapal udara ke kota yang sudah ditemukan (biaya & syarat level sama dengan kristal teleport).")
                TeleportContent(city, character, onTeleport)
            }
            NpcRole.GUILD -> GuildContent(character, onArena)
            NpcRole.AUCTION -> DialogText("Lelang dibuka di dunia 3D.")
        }
    }
}

/** Kurir Pip: surat harian berisi Gold & potion (sekali per hari). */
@Composable
private fun MailContent(character: CharacterState) {
    val today = java.time.LocalDate.now().toEpochDay()
    val claimed = character.mailDay == today
    DialogText(
        if (claimed) "Surat hari ini sudah kau buka. Kiriman berikutnya datang besok pagi."
        else "Surat hari ini: ${formatAmount(2_000L + character.level * 60L)} Gold, 5 HP Potion dan 3 MP Potion dari dewan kota Wilwatikta."
    )
    DialogButton(if (claimed) "SUDAH DIAMBIL" else "BUKA SURAT HARIAN", if (claimed) Color.DarkGray else Color(0xFFFFD54F), Modifier.fillMaxWidth()) {
        if (!claimed) CityHooks.claimMail?.invoke()
    }
    Spacer(Modifier.height(6.dp))
    Text("Kiriman antar pemain & lelang lintas server butuh mode online (belum ada).", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f))
}

/** Matron Clara: Brankas Akun, Gold dipakai bersama oleh 3 slot karakter. */
@Composable
private fun BankContent(character: CharacterState) {
    val bank = CityHooks.bankGold
    DialogText("Brankas Akun: ${formatAmount(bank)} Gold\nGold di tas: ${formatAmount(character.col)} Gold\nSetor di satu karakter, tarik dengan karakter lain.")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1_000L, 10_000L, 100_000L).forEach { a ->
            DialogButton("SETOR ${formatAmount(a)}", Color(0xFF66BB6A), Modifier.weight(1f)) { CityHooks.deposit?.invoke(a) }
        }
        DialogButton("SETOR SEMUA", Color(0xFF66BB6A), Modifier.weight(1f)) { if (character.col > 0) CityHooks.deposit?.invoke(character.col) }
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1_000L, 10_000L, 100_000L).forEach { a ->
            DialogButton("TARIK ${formatAmount(a)}", Color(0xFF4FC3F7), Modifier.weight(1f)) { CityHooks.withdraw?.invoke(a) }
        }
        DialogButton("TARIK SEMUA", Color(0xFF4FC3F7), Modifier.weight(1f)) { if (bank > 0) CityHooks.withdraw?.invoke(bank) }
    }
}

/** Pendeta Agung Aurelia: Berkat Cahaya 1 jam (EXP +10%, DEF +10%) + pulih penuh. */
@Composable
private fun TempleContent(character: CharacterState) {
    val now = System.currentTimeMillis()
    val left = ((character.templeUntil - now) / 60_000L).coerceAtLeast(0L)
    DialogText(
        "Berkat Cahaya: EXP +10% dan DEF +10% selama 1 jam, HP & MP dipulihkan penuh. Persembahan ${formatAmount(CityHooks.TEMPLE_COST)} Gold. " +
            "Bisa ditumpuk sampai 3 jam." + (if (left > 0) "\nBerkat aktif: sisa $left menit." else "")
    )
    DialogButton("TERIMA BERKAT CAHAYA", Color(0xFFFFF59D), Modifier.fillMaxWidth()) { CityHooks.templeBlessing?.invoke() }
}

/** Komandan Gareth: Berkat Kerajaan harian & latihan perang (PvP Arena). Guild online menyusul. */
@Composable
private fun GuildContent(character: CharacterState, onArena: () -> Unit) {
    val today = java.time.LocalDate.now().toEpochDay()
    val now = System.currentTimeMillis()
    val claimed = character.royalDay == today
    val left = ((character.royalUntil - now) / 60_000L).coerceAtLeast(0L)
    DialogText(
        "Berkat Kerajaan: gratis sekali per hari, EXP +5%, ATK +5%, DEF +5% selama 2 jam." + (if (left > 0) "\nBerkat aktif: sisa $left menit." else "") +
            "\nPembuatan guild, Siege War & pajak wilayah butuh mode online (belum ada). Sementara, asah taktik perang di PvP Arena."
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DialogButton(if (claimed) "BERKAT SUDAH DIAMBIL" else "AMBIL BERKAT KERAJAAN", if (claimed) Color.DarkGray else Color(0xFFFFD54F), Modifier.weight(1f)) {
            if (!claimed) CityHooks.royalBlessing?.invoke()
        }
        DialogButton("PvP ARENA", Color(0xFFE57373), Modifier.weight(1f), onArena)
    }
}

/** Sisa waktu kontrak sewa dalam teks singkat. */
internal fun contractLeft(until: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((until - now) / 60_000L).coerceAtLeast(0L)
    return if (m >= 60) "${m / 60} jam ${m % 60} mnt" else "$m mnt"
}

/** Kedai Petualang: tab REKRUT (sewa 1/24 jam atau beli pengawal tetap) dan STATUS PARTY (lengkapi perlengkapan). */
@Composable
private fun TavernContent(character: CharacterState) {
    val C = com.aincrad.launcher.domain.model.Companions
    var tab by remember { mutableIntStateOf(if (character.activeCompanions().isNotEmpty()) 1 else 0) }
    // Detak per menit agar sisa kontrak ikut berkurang
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = System.currentTimeMillis() } }
    val active = character.activeCompanions(now)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DialogButton("REKRUT", if (tab == 0) Color(0xFF4FC3F7) else Color.DarkGray, Modifier.weight(1f)) { tab = 0 }
        DialogButton("STATUS PARTY ${active.size}/${C.MAX}", if (tab == 1) Color(0xFF66BB6A) else Color.DarkGray, Modifier.weight(1f)) { tab = 1 }
    }
    Spacer(Modifier.height(6.dp))
    if (tab == 0) {
        DialogText(
            "Sewa: ${formatAmount(C.rentFee(character.level, 1))} Gold / 1 jam, ${formatAmount(C.rentFee(character.level, 24))} Gold / 24 jam (waktu nyata, bisa diperpanjang). " +
                "Beli: ${formatAmount(C.buyPrice(character.level))} Gold, jadi pengawal tetap yang bersumpah setia seumur hidup. Tarif naik sesuai level."
        )
        if (character.level < C.MIN_LEVEL) {
            Text("Butuh LV ${C.MIN_LEVEL} untuk merekrut.", style = SaoTypography.itemCaption, color = Color(0xFFFF8A80))
            Spacer(Modifier.height(6.dp))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(C.all, key = { it.id }) { c ->
                val owned = c.id in character.ownedCompanions
                val inParty = c.id in active
                val full = active.size >= C.MAX
                Column(
                    modifier = Modifier
                        .width(160.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, if (owned) Color(0xFFFFD54F) else if (inParty) Color(0xFF66BB6A) else Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SaoAvatarPortrait(c.look, 52.dp, accent = Color(0xFF4FC3F7))
                    Text(c.name.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
                    Text(c.role.label, style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
                    Text(c.title, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                    Text(c.role.desc, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f), maxLines = 3, minLines = 3)
                    Text(
                        when {
                            owned -> if (inParty) "PENGAWAL TETAP · DI PARTY" else "PENGAWAL TETAP · ISTIRAHAT"
                            inParty -> "SEWA · sisa ${contractLeft(character.companionUntil[c.id] ?: now, now)}"
                            else -> "TERSEDIA"
                        },
                        style = SaoTypography.itemCaption, color = if (owned) Color(0xFFFFD54F) else if (inParty) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.6f), maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    when {
                        owned && inParty -> DialogButton("ISTIRAHATKAN", Color(0xFFE57373), Modifier.fillMaxWidth()) { PartyHooks.dismiss?.invoke(c.id) }
                        owned -> DialogButton(if (full) "PARTY PENUH" else "PANGGIL", if (full) Color.DarkGray else Color(0xFF66BB6A), Modifier.fillMaxWidth()) { if (!full) PartyHooks.recall?.invoke(c.id) }
                        else -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val can = inParty || !full
                                DialogButton(if (inParty) "+1 JAM" else "1 JAM", if (can) Color(0xFF4FC3F7) else Color.DarkGray, Modifier.weight(1f)) { if (can) PartyHooks.hire?.invoke(c.id, 1) }
                                DialogButton(if (inParty) "+24 JAM" else "24 JAM", if (can) Color(0xFF4FC3F7) else Color.DarkGray, Modifier.weight(1f)) { if (can) PartyHooks.hire?.invoke(c.id, 24) }
                            }
                            Spacer(Modifier.height(4.dp))
                            DialogButton("BELI · ${formatAmount(C.buyPrice(character.level))}", Color(0xFFFFD54F), Modifier.fillMaxWidth()) { PartyHooks.buy?.invoke(c.id) }
                            if (inParty) {
                                Spacer(Modifier.height(4.dp))
                                DialogButton("BERHENTIKAN", Color(0xFFE57373), Modifier.fillMaxWidth()) { PartyHooks.dismiss?.invoke(c.id) }
                            }
                        }
                    }
                }
            }
        }
    } else {
        PartyStatus(character, now, manage = true)
    }
}

/** Status party: peran, kontrak, bonus perlengkapan; [manage] = tombol naikkan perlengkapan (di kedai). */
@Composable
internal fun PartyStatus(character: CharacterState, now: Long = System.currentTimeMillis(), manage: Boolean = false) {
    val C = com.aincrad.launcher.domain.model.Companions
    val active = character.activeCompanions(now)
    if (active.isEmpty()) {
        DialogText("Party kosong. Sewa atau beli anggota di tab REKRUT.")
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(active, key = { it }) { id ->
            val c = C.get(id) ?: return@items
            val g = character.gearOf(id)
            val (bAtk, bHp, bDef) = C.gearBonus(g)
            val owned = id in character.ownedCompanions
            Column(
                modifier = Modifier
                    .width(200.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(1.dp, if (owned) Color(0xFFFFD54F) else Color(0xFF66BB6A), RoundedCornerShape(8.dp))
                    .padding(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SaoAvatarPortrait(c.look, 44.dp, accent = Color(0xFF4FC3F7))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("${c.name.uppercase()} · LV ${character.level}", style = SaoTypography.chip, color = Color.White, maxLines = 1)
                        Text(c.role.label, style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
                        Text(if (owned) "Pengawal tetap" else "Sewa · sisa ${contractLeft(character.companionUntil[id] ?: now, now)}",
                            style = SaoTypography.itemCaption, color = if (owned) Color(0xFFFFD54F) else Color(0xFF69F0AE), maxLines = 1)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("ATK +${(bAtk * 100).toInt()}% · HP +${(bHp * 100).toInt()}% · DEF +${(bDef * 100).toInt()}%", style = SaoTypography.itemCaption, color = Color.White)
                C.GEAR_SLOTS.forEachIndexed { slot, label ->
                    val lv = g[slot]
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                        Text("$label +$lv", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(70.dp))
                        Box(Modifier.weight(1f).height(4.dp).background(Color.White.copy(alpha = 0.15f))) {
                            Box(Modifier.fillMaxWidth(lv / C.MAX_GEAR.toFloat()).height(4.dp).background(Color(0xFF4FC3F7)))
                        }
                        if (manage) {
                            Spacer(Modifier.width(4.dp))
                            if (lv >= C.MAX_GEAR) Text("MAX", style = SaoTypography.chip, color = Color(0xFFFFD54F))
                            else DialogButton(formatAmount(C.gearCost(lv)), Color(0xFF66BB6A), Modifier.width(64.dp)) { PartyHooks.upgrade?.invoke(id, slot) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StableList(city: WorldArea, character: CharacterState, onBuyMount: (String) -> Unit, onSetMount: (String?) -> Unit) {
    val list = Mounts.all.filter { it.grade in city.mountGrades }.distinctBy { it.id }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.id }) { m -> MountCard(m, character, onBuyMount, onSetMount) }
    }
}

@Composable
private fun MountCard(m: MountDef, character: CharacterState, onBuyMount: (String) -> Unit, onSetMount: (String?) -> Unit) {
    val owned = m.id in character.ownedMounts
    val riding = character.mount == m.id
    val t by rememberInfiniteTransition(label = "mountCard").animateFloat(0f, 100f, infiniteRepeatable(tween(100_000, easing = LinearEasing)), label = "mt")
    Column(
        modifier = Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, if (riding) Color(0xFF66BB6A) else Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            .padding(8.dp),
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(62.dp),
        ) {
            val k = size.height / 150f
            withTransform({ scale(k, k, pivot = Offset(size.width / 2f, size.height)) }) {
                drawMountedAt(m.kind, null, Color(0xFF4FC3F7), Offset(size.width / 2f, size.height - 4f), m.kind.saddleHeight() / m.kind.sizeMul(), 0f, t * 0.9f, t * 9f, true, t)
            }
        }
        Text(m.name.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
        Text("★".repeat(m.grade) + " · +${(m.speedBonus * 100).toInt()}% speed", style = SaoTypography.itemCaption, color = Color(0xFFFFD54F))
        Text("LV ${m.requiredLevel}  ·  " + if (m.diamondPrice > 0) "💎 ${formatAmount(m.diamondPrice)}" else "${formatAmount(m.price)} Gold", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(4.dp))
        val (label, color, action) = when {
            riding -> Triple("TURUN", Color.Gray) { onSetMount(null) }
            owned -> Triple("NAIKI", Color(0xFF66BB6A)) { onSetMount(m.id) }
            character.level < m.requiredLevel -> Triple("LV ${m.requiredLevel}", Color.DarkGray) { }
            else -> Triple("BELI", Color(0xFF4FC3F7)) { onBuyMount(m.id) }
        }
        DialogButton(label, color, Modifier.fillMaxWidth(), action)
    }
}

@Composable
private fun DialogText(text: String) {
    Text(text, style = SaoTypography.dialogBody.copy(fontSize = 14.sp, lineHeight = 19.sp), color = Color.White)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun DialogButton(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.25f))
            .border(1.dp, color, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = SaoTypography.chip, color = Color.White, maxLines = 1)
    }
}

@Composable
internal fun Pill(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xB3000000))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(value, style = SaoTypography.chip, color = Color.White)
    }
}

@Composable
internal fun TopIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xB3000000))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) }
}


/** Urutan kota di Floor 1: harus dikunjungi bertahap lewat field, tidak bisa dilompati. */
val CITY_CHAIN = listOf(WorldArea.TOWN, WorldArea.PORT, WorldArea.SYLVARIA, WorldArea.FORTRESS)

fun cityVisited(c: CharacterState, city: WorldArea): Boolean = city == WorldArea.TOWN || city.name in c.visitedCities

/** Kota sebelumnya di rantai (harus dikunjungi dulu sebelum masuk [city] lewat field). */
fun cityPrev(city: WorldArea): WorldArea? = CITY_CHAIN.indexOf(city).takeIf { it > 0 }?.let { CITY_CHAIN[it - 1] }

/** Boleh masuk lewat gerbang field: sudah pernah dikunjungi, atau kota sebelumnya sudah dikunjungi. */
fun cityWalkable(c: CharacterState, city: WorldArea): Boolean =
    if (city == WorldArea.SARANJANA) saranjanaOpen(c)
    else if (city.floor >= 2) floorOpen(c, city.floor)
    else cityVisited(c, city) || cityPrev(city)?.let { cityVisited(c, it) } == true

/** Syarat level & biaya teleport ke kota. */
fun teleportReq(city: WorldArea): Pair<Int, Long> = when (city) {
    WorldArea.PORT -> 10 to 300L
    WorldArea.SYLVARIA -> 18 to 800L
    WorldArea.FORTRESS -> 25 to 1_500L
    WorldArea.URBUS -> 30 to 3_000L
    WorldArea.ARCHOS -> 50 to 6_000L
    WorldArea.TIDEWATER -> 70 to 10_000L
    WorldArea.TAMBORA -> 120 to 22_000L
    WorldArea.DAHA -> 75 to 12_000L
    WorldArea.MAMENANG -> 80 to 8_500L
    WorldArea.HANTANG -> 93 to 9_500L
    WorldArea.JARING -> 100 to 10_500L
    WorldArea.SARANJANA -> 155 to 30_000L
    WorldArea.POHPITU -> 30 to 2_000L
    WorldArea.WATUGALUH -> 33 to 2_200L
    WorldArea.TAMWLANG -> 35 to 2_400L
    WorldArea.CANGGU -> 50 to 4_000L
    WorldArea.SIMPING -> 53 to 4_200L
    WorldArea.KUDADU -> 57 to 4_500L
    WorldArea.MINANGA -> 73 to 7_000L
    WorldArea.KOTAKAPUR -> 81 to 7_500L
    WorldArea.MUARAJAMBI -> 85 to 8_000L
    WorldArea.PEKAT -> 125 to 14_000L
    WorldArea.SANGGAR -> 136 to 15_000L
    WorldArea.DOMPU -> 142 to 16_000L
    else -> 1 to 100L
}

/** Daftar tujuan teleport di Aula Utama. */
@Composable
internal fun TeleportContent(current: WorldArea, character: CharacterState, onTeleport: (WorldArea) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WorldArea.entries.filter { it.city && !it.village && it != current }.forEach { dest ->
            val (lv, cost) = teleportReq(dest)
            val found = cityVisited(character, dest)
            val ok = found && character.level >= lv && character.col >= cost
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = if (ok) 0.1f else 0.04f))
                    .border(1.dp, if (ok) Color(0xFFB388FF) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .clickable(enabled = ok) { onTeleport(dest) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("✦ " + dest.label, style = SaoTypography.chip, color = Color.White)
                    Text(
                        if (found) "LV $lv+ · ${com.aincrad.launcher.domain.model.formatAmount(cost)} Gold"
                        else if (dest.floor >= 2) "Belum ditemukan · naik Tangga Aincrad dari Kobold Lair"
                        else "Belum ditemukan · jalan kaki dari ${cityPrev(dest)?.label ?: "-"} lewat field",
                        style = SaoTypography.itemCaption, color = if (ok) Color(0xFFFFD54F) else Color(0xFFFF8A80),
                    )
                }
                Text(if (ok) "TELEPORT ›" else if (!found) "TERKUNCI" else if (character.level < lv) "LV KURANG" else "GOLD KURANG", style = SaoTypography.chip, color = if (ok) Color(0xFFB388FF) else Color.Gray)
            }
        }
        Text("Dua cara pindah kota: teleport ke kota yang sudah pernah dikunjungi, atau jalan kaki lewat field ke gerbang kota berikutnya. Kota harus dibuka berurutan: Sunda Land → Hujung Galuh → Tarik → Tumapel. Kota Medang (Floor 2) terbuka setelah naik Tangga Aincrad.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
    }
}
