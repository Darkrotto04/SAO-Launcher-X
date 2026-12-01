package com.aincrad.launcher.ui.home

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.apps.MusicState
import com.aincrad.launcher.apps.SaoMusic
import com.aincrad.launcher.apps.SaoMusicActivity
import com.aincrad.launcher.apps.TrackArt
import com.aincrad.launcher.apps.formatDuration
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private fun MusicState.isRadio() = current?.let { it.duration <= 0 && it.artist.startsWith("Radio") } == true

/** Piringan hitam berputar saat diputar, dengan sampul di tengah. */
@Composable
fun SpinningDisc(music: MusicState, size: Dp) {
    val accent = SaoTheme.colors.accent
    val t = rememberInfiniteTransition(label = "disc")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "ang")
    val track = music.current ?: return
    Box(Modifier.size(size).rotate(if (music.playing) angle else 0f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF2A2A2E), Color(0xFF060608)), center, r), r)
            for (i in 1..5) drawCircle(Color.White.copy(alpha = 0.06f), r * (0.45f + i * 0.1f), style = Stroke(1f))
            drawCircle(accent, r, style = Stroke(2.dp.toPx()))
            // Kilap
            drawArc(Color.White.copy(alpha = 0.12f), 200f, 50f, false, topLeft = Offset(r * 0.15f, r * 0.15f), size = androidx.compose.ui.geometry.Size(r * 1.7f, r * 1.7f), style = Stroke(r * 0.12f))
        }
        Box(Modifier.size(size * 0.46f).clip(CircleShape)) { TrackArt(track, size * 0.46f, round = true) }
        Box(Modifier.size(size * 0.07f).clip(CircleShape).background(Color.Black))
    }
}

/** Bar equalizer animasi (indikator sedang diputar). */
@Composable
private fun EqBars(playing: Boolean, color: Color) {
    val t = rememberInfiniteTransition(label = "eq")
    val hs = (0 until 4).map { i -> t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(300 + i * 90), RepeatMode.Reverse), label = "eq$i") }
    Row(Modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        hs.forEach { h -> Box(Modifier.width(3.dp).height(14.dp * (if (playing) h.value else 0.25f)).clip(RoundedCornerShape(1.dp)).background(color)) }
    }
}

@Composable
private fun CtrlButton(icon: ImageVector, desc: String, big: Boolean = false, onClick: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Box(
        Modifier.size(if (big) 42.dp else 34.dp).clip(CircleShape).background(if (big) accent else Color.White.copy(alpha = 0.1f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = desc, tint = if (big) Color(0xFF0B1424) else Color.White, modifier = Modifier.size(if (big) 26.dp else 20.dp)) }
}

/** Kartu "Sedang diputar" di layar utama: mode MUSIK (progres, prev/next) atau RADIO (LIVE). */
@Composable
fun NowPlayingCard(music: MusicState, onMinimize: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val track = music.current ?: return
    val radio = music.isRadio()
    Column(
        Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xE60B1424), Color(0xD91A2238))))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            .clickable { ctx.startActivity(Intent(ctx, SaoMusicActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            // Geser kartu ke atas = perkecil ke pulau di atas layar
            .pointerInput(Unit) {
                var dy = 0f
                detectVerticalDragGestures(
                    onDragStart = { dy = 0f },
                    onVerticalDrag = { ch, d -> ch.consume(); dy += d },
                    onDragEnd = { if (dy < -60f) onMinimize() },
                )
            }
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SpinningDisc(music, 58.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (radio) "● RADIO LIVE" else "♪ MUSIK",
                        style = SaoTypography.itemCaption,
                        color = if (radio) Color(0xFFFF5252) else accent,
                    )
                    Spacer(Modifier.width(6.dp))
                    EqBars(music.playing, accent)
                    if (music.buffering) Text("  memuat…", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                }
                Text(track.title, style = SaoTypography.chip, color = Color.White, maxLines = 1)
                Text(track.artist, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.65f), maxLines = 1)
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onMinimize),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.ExpandLess, contentDescription = "Perkecil ke atas", tint = Color.White, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        if (!radio && track.duration > 0) {
            val frac = (music.position.toFloat() / track.duration).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxWidth(frac).height(3.dp).background(accent))
            }
            Row(Modifier.fillMaxWidth()) {
                Text(formatDuration(music.position), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                Spacer(Modifier.weight(1f))
                Text(formatDuration(track.duration), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (radio) {
                CtrlButton(Icons.Filled.SkipPrevious, "Stasiun sebelumnya") { SaoMusic.prev(ctx) }
                CtrlButton(if (music.playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, "Putar/Stop", big = true) { SaoMusic.toggle(ctx) }
                CtrlButton(Icons.Filled.SkipNext, "Stasiun berikutnya") { SaoMusic.next(ctx) }
            } else {
                CtrlButton(Icons.Filled.SkipPrevious, "Sebelumnya") { SaoMusic.prev(ctx) }
                CtrlButton(if (music.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Putar/Jeda", big = true) { SaoMusic.toggle(ctx) }
                CtrlButton(Icons.Filled.SkipNext, "Berikutnya") { SaoMusic.next(ctx) }
            }
        }
    }
}

/** Pulau mini di atas (gaya Dynamic Island / Now Bar). Ketuk = buka lagi kartunya, tahan = aplikasi Musik. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingIsland(music: MusicState, onExpand: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val track = music.current ?: return
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(50))
            .combinedClickable(
                onClick = onExpand,
                onLongClick = { ctx.startActivity(Intent(ctx, SaoMusicActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpinningDisc(music, 26.dp)
        Spacer(Modifier.width(8.dp))
        Text(track.title, style = SaoTypography.itemCaption, color = Color.White, maxLines = 1, modifier = Modifier.widthIn(max = 140.dp))
        Spacer(Modifier.width(8.dp))
        EqBars(music.playing, if (music.isRadio()) Color(0xFFFF5252) else accent)
        Spacer(Modifier.width(6.dp))
        Icon(
            if (music.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Putar/Jeda", tint = Color.White,
            modifier = Modifier.size(24.dp).clip(CircleShape).clickable { SaoMusic.toggle(ctx) },
        )
    }
}
