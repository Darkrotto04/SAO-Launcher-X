package com.aincrad.launcher.ui.home

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.ui.i18n.AppLang
import com.aincrad.launcher.ui.i18n.L
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Sambutan untuk pemakai baru: bahasa, nama, dan cara memakai layar utama. Tampil sekali. */
object WelcomeGate {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sao_welcome", Context.MODE_PRIVATE)

    /** Hanya untuk pemasangan baru; pemakai lama yang memperbarui aplikasi tidak melihatnya. */
    fun needed(ctx: Context): Boolean {
        val p = prefs(ctx)
        if (!p.contains("show")) {
            val fresh = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { it.firstInstallTime == it.lastUpdateTime } }.getOrDefault(false)
            p.edit().putBoolean("show", fresh).apply()
        }
        return p.getBoolean("show", false)
    }

    fun done(ctx: Context) = prefs(ctx).edit().putBoolean("show", false).apply()
}

@Composable
fun SaoWelcome(onName: (String) -> Unit, onWorld: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    var name by remember { mutableStateOf("") }
    fun finish(world: Boolean) {
        if (name.isNotBlank()) onName(name.trim())
        WelcomeGate.done(ctx)
        onDone()
        if (world) onWorld()
    }
    BackHandler { finish(false) }
    val body = SaoTypography.dialogBody.copy(fontSize = 15.sp, lineHeight = 20.sp)
    Box(Modifier.fillMaxSize().background(Color(0xF20A1220)).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Text("Selamat datang di SAO Launcher X", style = SaoTypography.hudClock.copy(fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = 0.5.sp), color = Color.White)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLang.entries.forEach { l -> Choice(l.label, L.lang == l, Modifier.weight(1f)) { L.set(ctx, l) } }
            }
            Spacer(Modifier.height(16.dp))
            Text("Nama kamu", style = SaoTypography.field, color = Color(0xFFB8C7DC))
            Box(
                Modifier.padding(top = 4.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x33FFFFFF)).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (name.isEmpty()) Text("Ketik nama", style = SaoTypography.itemTitle, color = Color(0x80FFFFFF))
                BasicTextField(name, { name = it.take(16) }, singleLine = true, textStyle = SaoTypography.itemTitle.copy(color = Color.White), cursorBrush = SolidColor(colors.accent), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(18.dp))
            Text("Cara memakai layar utama", style = SaoTypography.itemTitle, color = colors.accent)
            listOf(
                "Geser ke bawah" to "buka menu: aplikasi, kontak, skill, dan System",
                "Geser ke atas" to "cari aplikasi",
                "Ketuk 2x di tempat kosong" to "masuk SAO World (game 3D)",
                "Tahan ikon atau widget" to "pindahkan dan atur",
            ).forEach { (a, b) ->
                Row(Modifier.padding(top = 8.dp)) {
                    Text(a, style = body, color = Color.White, modifier = Modifier.width(150.dp))
                    Text(b, style = body, color = Color(0xFFB8C7DC), modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Ingin tetap memakai layar utama bawaan HP? Tidak masalah, aplikasi ini bisa dibuka seperti aplikasi biasa.", style = body, color = Color(0xFFB8C7DC))
            Spacer(Modifier.height(8.dp))
            Choice("Jadikan layar utama HP (opsional)", false, Modifier.fillMaxWidth()) {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Mulai", false, Modifier.weight(1f)) { finish(false) }
                Choice("Masuk SAO World", true, Modifier.weight(1f)) { finish(true) }
            }
        }
    }
}

@Composable
private fun Choice(label: String, sel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Box(
        modifier.height(46.dp).clip(RoundedCornerShape(8.dp)).background(if (sel) colors.accent else Color(0x26FFFFFF))
            .border(1.dp, if (sel) colors.accent else Color(0x55FFFFFF), RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = SaoTypography.itemTitle.copy(fontSize = 15.sp), color = if (sel) Color(0xFF10141C) else Color.White, maxLines = 1, textAlign = TextAlign.Center) }
}
