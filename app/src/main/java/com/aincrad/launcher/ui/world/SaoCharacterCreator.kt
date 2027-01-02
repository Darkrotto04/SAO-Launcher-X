package com.aincrad.launcher.ui.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.Gender
import com.aincrad.launcher.domain.model.Race
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.allowedFor
import com.aincrad.launcher.domain.model.racesFor
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.components.displayName
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val TileShape = RoundedCornerShape(10.dp)

/** Gambaran gaya bermain 1..5: serangan, pertahanan, jangkauan, kesulitan. */
private fun CharClass.rating(): List<Pair<String, Int>> = when (this) {
    CharClass.SWORDSMAN -> listOf(4, 3, 2, 2)
    CharClass.KNIGHT -> listOf(3, 5, 1, 1)
    CharClass.ASSASSIN -> listOf(5, 2, 1, 4)
    CharClass.MAGE -> listOf(5, 1, 5, 3)
    CharClass.ARCHER -> listOf(4, 2, 5, 3)
    CharClass.CLERIC -> listOf(2, 3, 4, 2)
}.let { v -> listOf("Serangan", "Pertahanan", "Jangkauan", "Kesulitan").zip(v) }

/**
 * Buat karakter baru: class di kiri, model 3D realistisnya berdiri di tengah (geser = putar, ketuk dua kali = wajah),
 * nama, jenis kelamin, dan ras di kanan. Karakter yang sudah ada memakai editor 3D, tidak lewat layar ini.
 */
@Composable
fun SaoCharacterCreator(
    initial: AvatarLook,
    playerName: String,
    onConfirm: (AvatarLook, String) -> Unit,
    onEdit3d: (AvatarLook, String) -> Unit,
    edited: Boolean,
    onCancel: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    var look by remember(initial) { mutableStateOf(initial) }
    var name by remember { mutableStateOf(playerName) }
    fun update(f: (AvatarLook) -> AvatarLook) {
        onPlaySound(SaoSfx.CLICK)
        // ras yang tidak cocok dengan class barunya kembali ke Human
        look = f(look).let { if (it.race.allowedFor(it.charClass)) it else it.copy(race = Race.HUMAN) }
    }
    HallBackdrop {
        Char3dStage(
            look.charClass,
            Modifier.fillMaxSize(),
            own = if (edited && look == initial) "preview" else null,
            centerX = 0.47f,
            fill = 1.02f,
            glow = HallGold,
            sex = look.gender,
            race = look.race,
            fallback = { SaoAvatarPortrait(look, 160.dp, accent = HallGold) },
        )
        HallVeil()
        // ---- kiri: class
        Column(
            Modifier.align(Alignment.CenterStart).fillMaxHeight().width(226.dp).statusBarsPadding().navigationBarsPadding().padding(start = 22.dp, top = 12.dp, bottom = 10.dp),
        ) {
            Text("Pilih class", style = SaoTypography.hudClock.copy(fontSize = 24.sp, letterSpacing = 0.5.sp), color = HallText)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CharClass.entries.forEach { c -> ClassRow(c, look.gender, c == look.charClass) { update { it.copy(charClass = c) } } }
            }
        }
        HallRound(Icons.Filled.Close, "Batal", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 12.dp, end = 22.dp)) {
            onPlaySound(SaoSfx.CLICK)
            onCancel()
        }
        // ---- kanan: keterangan class, nama, jenis kelamin, ras
        Column(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(296.dp).statusBarsPadding().navigationBarsPadding().imePadding().padding(end = 22.dp, top = 12.dp, bottom = 12.dp),
        ) {
            // baris atas sejajar tombol tutup; isi yang digulung tidak pernah lewat di bawahnya
            Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.CenterStart) {
                Text(look.charClass.label, style = SaoTypography.hudClock.copy(fontSize = 30.sp, letterSpacing = 0.5.sp), color = HallGold, modifier = Modifier.padding(end = 48.dp), maxLines = 1)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(look.charClass.description, style = SaoTypography.dialogBody.copy(fontSize = 14.sp, lineHeight = 18.sp), color = HallText)
                Spacer(Modifier.height(8.dp))
                look.charClass.rating().chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { pair.forEach { (label, v) -> Rating(label, v, Modifier.weight(1f)) } }
                }
                Head("Nama")
                Box(
                    Modifier.fillMaxWidth().height(42.dp).clip(TileShape).background(Color(0x80121726)).border(1.dp, HallLine, TileShape).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = name, onValueChange = { name = it.take(16) }, singleLine = true,
                        textStyle = SaoTypography.itemTitle.copy(color = HallText), cursorBrush = SolidColor(HallGold), modifier = Modifier.fillMaxWidth(),
                    )
                }
                Head("Jenis kelamin")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gender.entries.forEach { g -> Pick(g.label, g == look.gender, Modifier.weight(1f)) { update { it.copy(gender = g) } } }
                }
                Head("Ras")
                racesFor(look.charClass).chunked(3).forEach { row ->
                    Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { r -> Pick(r.label, r == look.race, Modifier.weight(1f)) { update { it.copy(race = r) } } }
                    }
                }
                Text(
                    look.charClass.skillName + ": " + tr(look.charClass.skillDescription),
                    style = SaoTypography.dialogBody.copy(fontSize = 13.sp, lineHeight = 17.sp), color = HallDim, modifier = Modifier.padding(top = 6.dp),
                )
                Text(look.race.description, style = SaoTypography.dialogBody.copy(fontSize = 13.sp, lineHeight = 17.sp), color = HallText)
                Text(look.race.passive, style = SaoTypography.dialogBody.copy(fontSize = 13.sp, lineHeight = 17.sp), color = HallGold)
                Text(bonusText(look.race.bonus, look.charClass.bonus), style = SaoTypography.dialogBody.copy(fontSize = 13.sp, lineHeight = 17.sp), color = HallDim)
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) { HallGhost("Atur rambut, wajah, warna") { onPlaySound(SaoSfx.CLICK); onEdit3d(look, name.trim().ifBlank { playerName }) } }
            Spacer(Modifier.height(6.dp))
            HallButton("BUAT KARAKTER", Modifier.fillMaxWidth()) { onPlaySound(SaoSfx.ALERT); onConfirm(look, name.trim().ifBlank { playerName }) }
        }
    }
}

/** Jumlah bonus ras dan class per atribut. */
private fun bonusText(a: Map<StatType, Int>, b: Map<StatType, Int>): String = StatType.entries.mapNotNull { st ->
    val v = (a[st] ?: 0) + (b[st] ?: 0)
    if (v == 0) null else "${tr(st.displayName())} ${if (v > 0) "+" else ""}$v"
}.joinToString(", ")

@Composable
private fun Head(title: String) {
    Text(title, style = SaoTypography.field.copy(fontSize = 13.sp), color = HallDim, modifier = Modifier.padding(top = 9.dp, bottom = 4.dp))
}

@Composable
private fun ClassRow(c: CharClass, sex: Gender, sel: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val face by produceState<ImageBitmap?>(null, c, sex) { value = withContext(Dispatchers.IO) { Char3dFrames.face(ctx, c, sex) } }
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(TileShape)
            .background(if (sel) Brush.horizontalGradient(listOf(Color(0x8C8A6A34), Color(0x33121726))) else Brush.horizontalGradient(listOf(Color(0x80121726), Color(0x4D121726))))
            .border(1.dp, if (sel) HallGold else Color(0x22FFFFFF), TileShape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(58.dp).fillMaxHeight().background(Color(0x66262D44))) {
            face?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) }
        }
        Spacer(Modifier.width(10.dp))
        Text(c.label, style = SaoTypography.itemTitle, color = if (sel) HallGold else HallText, maxLines = 1)
    }
}

@Composable
private fun Rating(label: String, v: Int, modifier: Modifier) {
    Row(modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SaoTypography.field.copy(fontSize = 12.sp, letterSpacing = 0.sp), color = HallDim, modifier = Modifier.width(66.dp), maxLines = 1)
        for (i in 1..5) Box(Modifier.weight(1f).padding(end = 3.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= v) HallGold else Color(0x33FFFFFF)))
    }
}

@Composable
private fun Pick(label: String, sel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(36.dp).clip(TileShape)
            .background(if (sel) HallGold else Color(0x80121726))
            .border(1.dp, if (sel) HallGold else HallLine, TileShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SaoTypography.field.copy(fontSize = 14.sp), color = if (sel) Color(0xFF2A1E0C) else HallText, maxLines = 1) }
}
