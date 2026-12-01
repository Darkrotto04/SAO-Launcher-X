package com.aincrad.launcher.keyboard

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aincrad.launcher.apps.SaoAppActivity
import com.aincrad.launcher.apps.SaoAppColors
import com.aincrad.launcher.apps.SaoAppHeader
import com.aincrad.launcher.apps.SaoButton
import com.aincrad.launcher.apps.SaoCard
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Setelan & aktivasi Keyboard SAO. */
class SaoKeyboardSettingsActivity : SaoAppActivity() {

    private fun enabled(): Boolean = getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == packageName }
    private fun selected(): Boolean = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty().startsWith("$packageName/")

    @Composable
    override fun AppContent() {
        val accent = SaoTheme.colors.accent
        val prefs = remember { KeyboardPrefs(this) }
        var tick by remember { mutableIntStateOf(0) }
        var isOn by remember { mutableStateOf(enabled()) }
        var isSel by remember { mutableStateOf(selected()) }
        LifecycleResumeEffect(Unit) { isOn = enabled(); isSel = selected(); onPauseOrDispose { } }
        Column(Modifier.fillMaxSize()) {
            SaoAppHeader("Keyboard SAO", Icons.Filled.Keyboard, onBack = { finish() })
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AKTIFKAN", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                Step(1, "Nyalakan Keyboard SAO di Setelan", isOn) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
                Step(2, "Pilih Keyboard SAO sebagai keyboard aktif", isSel) { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
                Text(
                    "Android akan memperingatkan bahwa keyboard bisa \"mengumpulkan teks\". Keyboard SAO tidak mengirim apa pun ke internet; " +
                        "kata yang dipelajari disimpan di HP saja dan TIDAK dipelajari dari kolom sandi/PIN.",
                    style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
                )
                var test by remember { mutableStateOf("") }
                BasicTextField(
                    test, { test = it },
                    textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f)).padding(12.dp),
                    decorationBox = { inner -> if (test.isEmpty()) Text("Coba ketik di sini…", style = SaoTypography.field, color = SaoAppColors.Muted); inner() },
                )
                Text("TAMPILAN & PERILAKU", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                key(tick) {
                    Toggle("Baris angka", "Baris 1-0 di atas huruf", prefs.numberRow) { prefs.numberRow = it; tick++ }
                    Toggle("Saran kata & koreksi typo", null, prefs.suggestions) { prefs.suggestions = it; tick++ }
                    Toggle("Pelajari kata saya", "Disimpan lokal; tidak dari kolom sandi", prefs.learn) { prefs.learn = it; tick++ }
                    Toggle("Huruf besar otomatis", "Di awal kalimat", prefs.autoCap) { prefs.autoCap = it; tick++ }
                    Toggle("Spasi 2x = titik", null, prefs.doubleSpacePeriod) { prefs.doubleSpacePeriod = it; tick++ }
                    Toggle("Getar saat ketik", null, prefs.vibrate) { prefs.vibrate = it; tick++ }
                    Toggle("Suara ketik", null, prefs.sound) { prefs.sound = it; tick++ }
                    Toggle("Efek cahaya tombol", null, prefs.glow) { prefs.glow = it; tick++ }
                    Text("TEMA KEYBOARD", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                    KbChips(KbThemeNames, prefs.theme) { prefs.theme = it; tick++ }
                    Text("MODEL FONT", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                    KbChips(KbFontNames, prefs.font) { prefs.font = it; tick++ }
                    var fs by remember { mutableFloatStateOf(prefs.fontScale) }
                    Text("Ukuran huruf ${(fs * 100).toInt()}%", style = SaoTypography.chip, color = SaoAppColors.Text)
                    Slider(fs, { fs = it }, valueRange = 0.7f..1.5f, onValueChangeFinished = { prefs.fontScale = fs; tick++ },
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = SaoAppColors.Line))
                    KbPreview(prefs.theme, prefs.font, fs)
                    var hgt by remember { mutableFloatStateOf(prefs.heightScale) }
                    Text("Tinggi keyboard ${(hgt * 100).toInt()}%", style = SaoTypography.chip, color = SaoAppColors.Text)
                    Slider(hgt, { hgt = it }, valueRange = 0.8f..1.3f, onValueChangeFinished = { prefs.heightScale = hgt },
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = SaoAppColors.Line))
                }
                SaoButton("HAPUS KATA YANG DIPELAJARI", Modifier.fillMaxWidth(), color = Color(0xFFE53935)) { WordBank(this@SaoKeyboardSettingsActivity).clear() }
                Text("TIPS", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                Text(
                    "• Tahan huruf = angka/simbol di pojoknya\n• Geser spasi kiri/kanan = gerakkan kursor\n• Tahan ⌫ = hapus cepat, geser ⌫ ke kiri = hapus satu kata\n" +
                        "• Ketuk ⇧ 2x = huruf besar terus (caps lock)\n• Bilah atas: emoji, clipboard, mode edit (pilih/salin/tempel), ketik suara, ganti keyboard\n" +
                        "• Tema & font keyboard diatur di atas; tema SAO mengikuti tema launcher",
                    style = SaoTypography.itemTitle, color = SaoAppColors.Text,
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    @Composable
    private fun KbChips(names: List<String>, sel: Int, onPick: (Int) -> Unit) {
        val accent = SaoTheme.colors.accent
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { i, n ->
                Text(n, style = SaoTypography.chip, color = if (i == sel) Color(0xFF0B1424) else SaoAppColors.Text,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == sel) accent else Color.White.copy(alpha = 0.1f)).clickable { onPick(i) }.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }

    /** Pratinjau baris tombol dengan tema & font terpilih. */
    @Composable
    private fun KbPreview(theme: Int, font: Int, scale: Float) {
        val k = kbStyle(theme, font, scale, SaoTheme.colors)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(k.panelBackground, k.panelBackgroundAlt))).padding(6.dp)) {
            listOf("qwertyuiop", "asdfghjkl").forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { c ->
                        Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(k.radius)).background(k.fieldBackground), contentAlignment = Alignment.Center) {
                            Text(c.toString(), style = SaoTypography.itemTitle.copy(fontSize = 18.sp * k.fontScale, fontFamily = k.font), color = k.textPrimary)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1.5f).height(38.dp).clip(RoundedCornerShape(k.radius)).background(k.buttonIdle), contentAlignment = Alignment.Center) { Text("⇧", color = k.buttonIdleIcon) }
                Box(Modifier.weight(5f).height(38.dp).clip(RoundedCornerShape(k.radius)).background(k.fieldBackground), contentAlignment = Alignment.Center) { Text("spasi", style = SaoTypography.chip.copy(fontFamily = k.font), color = k.textSecondary) }
                Box(Modifier.weight(1.5f).height(38.dp).clip(RoundedCornerShape(k.radius)).background(k.accent), contentAlignment = Alignment.Center) { Text("OK", style = SaoTypography.chip.copy(fontFamily = k.font), color = k.textOnAccent) }
            }
        }
    }

    @Composable
    private fun Step(n: Int, title: String, done: Boolean, onClick: () -> Unit) {
        val accent = SaoTheme.colors.accent
        Row(
            Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel).clickable(onClick = onClick).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (done) "✓" else "$n", style = SaoTypography.panelTitle, color = if (done) Color(0xFF66BB6A) else accent, modifier = Modifier.size(28.dp))
            Text(title, style = SaoTypography.chip, color = SaoAppColors.Text, modifier = Modifier.weight(1f))
            Text(if (done) "SELESAI" else "BUKA ›", style = SaoTypography.itemCaption, color = if (done) Color(0xFF66BB6A) else accent)
        }
    }

    @Composable
    private fun Toggle(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
        val accent = SaoTheme.colors.accent
        Row(
            Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel).clickable { onChange(!on) }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = SaoTypography.chip, color = SaoAppColors.Text)
                if (sub != null) Text(sub, style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            }
            Text(if (on) "ON" else "OFF", style = SaoTypography.chip, color = if (on) Color(0xFF0B1424) else SaoAppColors.Muted,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) accent else Color.White.copy(alpha = 0.1f)).padding(horizontal = 12.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun key(k: Int, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }
