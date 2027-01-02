package com.aincrad.launcher.ui.world

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.ln
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.update.WorldPack

/** Layar unduh data dunia 3D: tampil sebelum login selama paketnya belum lengkap. */
@Composable
fun SaoWorldPackScreen(onReady: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val st by WorldPack.state.collectAsState()
    val need = remember(st is WorldPack.State.Working) { WorldPack.missingBytes(ctx) }
    val update = remember { WorldPack.known(ctx) }
    val metered = remember(st) { WorldPack.metered(ctx) }
    val low = remember { WorldPack.lowMemory(ctx) }
    fun mb(b: Long) = "%.0f MB".format(b / 1_048_576f)
    LaunchedEffect(st) { if (st is WorldPack.State.Ready && WorldPack.ready(ctx)) onReady() }
    // layar tetap menyala selama mengunduh
    DisposableEffect(st is WorldPack.State.Working) {
        view.keepScreenOn = st is WorldPack.State.Working
        onDispose { view.keepScreenOn = false }
    }
    HallBackdrop {
        HallRound(Icons.Filled.Close, "Batal", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 12.dp, end = 22.dp), onClose)
        Column(
            Modifier.align(Alignment.Center).fillMaxHeight().widthIn(max = 480.dp).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(14.dp)).background(Color(0xD90C0F1A)).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(if (update) "Perbarui dunia 3D" else "Unduh dunia 3D", style = SaoTypography.hudClock.copy(fontSize = 26.sp, letterSpacing = 0.5.sp), color = HallGold)
            Spacer(Modifier.height(8.dp))
            val body = SaoTypography.dialogBody.copy(fontSize = 15.sp, lineHeight = 20.sp)
            Text(
                if (update) ln("Ada data baru untuk versi ini, sekitar ${mb(need)}. Karaktermu tidak berubah.", "This version has new data, about ${mb(need)}. Your character is unchanged.")
                else ln("SAO World belum terpasang. Data dunianya sekitar ${mb(need)} dan cukup diunduh sekali.", "SAO World is not installed yet. Its data is about ${mb(need)} and is downloaded only once."),
                style = body, color = HallText,
            )
            if (low) Text("Memori HP ini kecil. Dunia 3D bisa berjalan lambat atau tertutup sendiri.", style = body, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(14.dp))
            when (val s = st) {
                is WorldPack.State.Working -> {
                    val f = if (s.total > 0) (s.done.toFloat() / s.total).coerceIn(0f, 1f) else 0f
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(f * 100).toInt()}%", style = SaoTypography.itemTitle, color = HallGold)
                        Text("${mb(s.done)} / ${mb(s.total)}", style = SaoTypography.itemTitle, color = HallText)
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x33FFFFFF))) {
                        Box(Modifier.fillMaxWidth(f).height(8.dp).background(HallGold))
                    }
                    Text(s.note.ifBlank { "Biarkan layar ini terbuka. Kalau terputus, unduhan dilanjutkan dari titik terakhir." }, style = body.copy(fontSize = 13.sp), color = HallDim, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth()) { HallGhost("Jeda") { WorldPack.pause() } }
                }
                else -> {
                    if (s is WorldPack.State.Failed) Text(s.message, style = body, color = Color(0xFFFF8A80), modifier = Modifier.padding(bottom = 8.dp))
                    if (metered) Text("Kamu memakai data seluler. Sebaiknya pakai Wi-Fi.", style = body, color = Color(0xFFFFB74D), modifier = Modifier.padding(bottom = 8.dp))
                    HallButton(if (s is WorldPack.State.Failed) "LANJUTKAN" else ln("UNDUH ${mb(need)}", "DOWNLOAD ${mb(need)}"), Modifier.fillMaxWidth()) { WorldPack.start(ctx) }
                }
            }
        }
    }
}
