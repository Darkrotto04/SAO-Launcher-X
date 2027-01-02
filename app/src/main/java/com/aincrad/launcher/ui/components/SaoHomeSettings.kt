package com.aincrad.launcher.ui.components

import com.aincrad.launcher.update.SaoUpdater
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.ui.theme.Rajdhani
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Nama & font pilihan label ikon layar utama. */
val HomeFonts: List<Pair<String, FontFamily>> = listOf(
    "SAO" to Rajdhani, "Sans" to FontFamily.SansSerif, "Serif" to FontFamily.Serif,
    "Mono" to FontFamily.Monospace, "Kursif" to FontFamily.Cursive,
)

/** Menu System › Layar Utama & Gesture. */
@Composable
internal fun HomeScreenSettings(d: DisplayActions, onPlaySound: (SaoSfx) -> Unit) {
    val colors = SaoTheme.colors
    val ctx = LocalContext.current
    val st = d.style
    val g = d.gesture
    fun style(f: (com.aincrad.launcher.data.settings.HomeStyle) -> com.aincrad.launcher.data.settings.HomeStyle) { onPlaySound(SaoSfx.CLICK); d.onStyle(f(st)) }
    fun gest(f: (com.aincrad.launcher.data.settings.GestureCfg) -> com.aincrad.launcher.data.settings.GestureCfg) { onPlaySound(SaoSfx.CLICK); d.onGesture(f(g)) }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            d.onStyle(st.copy(customBg = uri.toString()))
        }
    }

    FoldSection("Bahasa / Language") {
        val langs = com.aincrad.launcher.ui.i18n.AppLang.entries
        val cur = com.aincrad.launcher.ui.i18n.L.lang
        ChipRow("Bahasa aplikasi", langs.map { it.label }, langs.indexOf(cur)) { i ->
            onPlaySound(SaoSfx.CLICK)
            com.aincrad.launcher.ui.i18n.L.set(ctx, langs[i])
        }
        Text("Bahasa lain akan ditambahkan menyusul.", style = SaoTypography.chip, color = SaoTheme.colors.textSecondary)
    }
    FoldSection("Tema SAO") {
        Spacer(Modifier.height(6.dp))
        com.aincrad.launcher.ui.theme.SaoThemeId.entries.forEach { id ->
            ThemeOption(themeId = id, selected = id == d.theme, onClick = { onPlaySound(SaoSfx.CLICK); d.onTheme(id) })
            Spacer(Modifier.height(6.dp))
        }
        Text("Tema berlaku untuk launcher, menu, dialog & aplikasi SAO.", style = SaoTypography.itemCaption, color = colors.textSecondary)
        var op by remember(d.organizer.menuOpacity) { mutableStateOf(d.organizer.menuOpacity) }
        SliderRow(com.aincrad.launcher.ui.i18n.tr("Kepekatan menu") + " ${(op * 100).toInt()}%", op, 0.3f..1f, { op = it }) {
            d.onOrganizer { it.copy(menuOpacity = op) }
        }
        Text("Makin kecil makin transparan. Berlaku untuk menu utama dan menu SAO melayang.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    }
    FoldSection("Layar Utama (Home Screen)") {
        Spacer(Modifier.height(6.dp))
        SaoSwitchRow("Mode sarang lebah", "1 tombol Home; ketuk untuk memunculkan ikon. Mati = dock biasa.", d.honeycomb) { onPlaySound(SaoSfx.CLICK); d.onHoneycomb(it) }
        SaoSwitchRow("Menu samping di kanan", "Pindahkan menu bulat SAO ke sisi kanan.", d.sidebarRight) { onPlaySound(SaoSfx.CLICK); d.onSidebarRight(it) }
        SaoSwitchRow("Petunjuk gesture", "Teks petunjuk di bawah layar.", d.showHint) { onPlaySound(SaoSfx.CLICK); d.onShowHint(it) }

        ChipRow("Rotasi layar utama", listOf("Otomatis", "Ikuti sistem", "Potret"), st.rotation) { i -> style { it.copy(rotation = i) } }
        Text("Login SAO World selalu landscape.", style = SaoTypography.itemCaption, color = colors.textSecondary)
        ChipRow("Bentuk ikon", listOf("Bulat", "Heksagon", "Squircle", "Kotak"), st.iconShape) { i -> style { it.copy(iconShape = i) } }
        SaoSwitchRow("Cincin ikon", "Bingkai SAO di sekeliling ikon.", st.iconRing) { on -> style { it.copy(iconRing = on) } }
        ChipRow("Ikon per baris", listOf("3", "4", "5", "6"), st.columns - 3) { i -> style { it.copy(columns = i + 3) } }
        var scale by remember(d.iconScale) { mutableFloatStateOf(d.iconScale) }
        SliderRow("Ukuran ikon ${(scale * 100).toInt()}%", scale, 0.8f..1.3f, { scale = it }) { d.onIconScale(scale) }

        SaoSwitchRow("Tampilkan nama aplikasi", null, st.showLabels) { on -> style { it.copy(showLabels = on) } }
        ChipRow("Font nama", HomeFonts.map { it.first }, st.labelFont) { i -> style { it.copy(labelFont = i) } }
        var ls by remember(st.labelSize) { mutableFloatStateOf(st.labelSize) }
        SliderRow("Ukuran font ${ls.toInt()}", ls, 8f..16f, { ls = it }) { d.onStyle(st.copy(labelSize = ls)) }
    }
    FoldSection("Widget") {
        Text("Tahan widget di layar utama → geser, ⤡ ukuran, ⚙ pengaturan lengkap tiap widget.", style = SaoTypography.itemCaption, color = colors.textSecondary)
        SaoSwitchRow("Widget kontrol cepat", "Senter, Wi-Fi, data, Bluetooth, dering, volume, baterai, dll.", st.controlOn) { on -> style { it.copy(controlOn = on) } }
        SaoSwitchRow("Widget kalender", "Kalender bulan ini.", st.calendarOn) { on -> style { it.copy(calendarOn = on) } }
        Spacer(Modifier.height(4.dp))
        SaoSwitchRow("Tampilkan jam", "Tahan jam di layar utama lalu geser ke posisi mana pun.", st.clockOn) { on -> style { it.copy(clockOn = on) } }
        ChipRow("Gaya jam", ClockStyleNames, st.clockStyle) { i -> style { it.copy(clockStyle = i) } }
        SaoSwitchRow("Format 12 jam", null, st.clock12h) { on -> style { it.copy(clock12h = on) } }
        var cz by remember(st.clockScale) { mutableFloatStateOf(st.clockScale) }
        SliderRow("Ukuran jam ${(cz * 100).toInt()}%", cz, 0.6f..2f, { cz = it }) { d.onStyle(st.copy(clockScale = cz)) }
        ChipRow("Font jam", listOf("Bawaan") + HomeFonts.map { it.first }, st.clockFont + 1) { i -> style { it.copy(clockFont = i - 1) } }
        ChipRow("Warna jam", WidgetColors, st.clockColor) { i -> style { it.copy(clockColor = i) } }
        SaoSwitchRow("Detik", null, st.clockSec) { on -> style { it.copy(clockSec = on) } }
        SaoSwitchRow("Tanggal", null, st.clockDate) { on -> style { it.copy(clockDate = on) } }
        ActionChip("KEMBALIKAN POSISI JAM", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { style { it.copy(clockX = -1f, clockY = -1f, clockW = 0f, clockScale = 1f) } }
        Text("Jam & cuaca adalah widget terpisah. Tahan widget di layar utama untuk menggeser, ubah ukuran (⤡), atau ratakan kiri/tengah/kanan.", style = SaoTypography.itemCaption, color = colors.textSecondary)
        SaoSwitchRow("Kartu cuaca online", "Di sebelah kanan jam. Data Open-Meteo, diperbarui tiap 30 menit.", st.weatherOn) { on -> style { it.copy(weatherOn = on) } }
        if (st.weatherOn) {
            WeatherPlacePicker(st.weatherPlace) { p -> onPlaySound(SaoSfx.CLICK); d.onStyle(st.copy(weatherPlace = p)) }
            ChipRow("Gaya cuaca", WeatherStyleNames, st.weatherStyle) { i -> style { it.copy(weatherStyle = i) } }
            ChipRow("Ikon cuaca", listOf("SAO", "Berwarna", "Garis", "Emoji"), st.weatherIcon) { i -> style { it.copy(weatherIcon = i) } }
            ChipRow("Font cuaca", listOf("Bawaan") + HomeFonts.map { it.first }, st.weatherFont + 1) { i -> style { it.copy(weatherFont = i - 1) } }
            ChipRow("Warna cuaca", WidgetColors, st.weatherColor) { i -> style { it.copy(weatherColor = i) } }
            SaoSwitchRow("Kartu cuaca berbingkai", "Latar panel + garis tepi. Mati = gaya SAO transparan.", st.weatherFrame) { on -> style { it.copy(weatherFrame = on) } }
            ActionChip("KEMBALIKAN POSISI CUACA", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { style { it.copy(weatherX = -1f, weatherY = -1f, weatherScale = 1f) } }
        }
        var pa by remember(st.panelAlpha) { mutableFloatStateOf(st.panelAlpha) }
        SliderRow("Gelap panel ikon ${(pa * 100).toInt()}%", pa, 0f..0.9f, { pa = it }) { d.onStyle(st.copy(panelAlpha = pa)) }
        var dim by remember(st.bgDim) { mutableFloatStateOf(st.bgDim) }
        SliderRow("Gelapkan latar ${(dim * 100).toInt()}%", dim, 0f..0.8f, { dim = it }) { d.onStyle(st.copy(bgDim = dim)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActionChip("PILIH GAMBAR LATAR", Modifier.weight(1f)) { onPlaySound(SaoSfx.CLICK); pickBg.launch(arrayOf("image/*")) }
            if (st.customBg.isNotBlank()) ActionChip("PAKAI WALLPAPER", Modifier.weight(1f)) { style { it.copy(customBg = "") } }
        }

    }
    FoldSection("Keyboard SAO") {
        Spacer(Modifier.height(6.dp))
        ActionChip("BUKA SETELAN KEYBOARD SAO", Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            onPlaySound(SaoSfx.CLICK)
            runCatching { ctx.startActivity(Intent().setClassName(ctx, "com.aincrad.launcher.keyboard.SaoKeyboardSettingsActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    FoldSection("Gesture & Bola Melayang (semua aplikasi)") {
        Spacer(Modifier.height(6.dp))
        Text(
            if (d.gestureOn) "● Layanan SAO Gesture AKTIF" else "○ Layanan SAO Gesture belum aktif",
            style = SaoTypography.chip,
            color = if (d.gestureOn) Color(0xFF66BB6A) else Color(0xFFFFA726),
        )
        ActionChip(if (d.gestureOn) "BUKA SETELAN AKSESIBILITAS" else "AKTIFKAN SAO GESTURE", Modifier.fillMaxWidth().padding(vertical = 4.dp)) { onPlaySound(SaoSfx.CLICK); d.onOpenGesture() }
        SaoSwitchRow("Bola menu melayang", "Ketuk = menu (Home, Kembali, Multitasking…). Geser untuk memindah.", g.ball) { on -> gest { it.copy(ball = on) } }
        var ba by remember(g.ballAlpha) { mutableFloatStateOf(g.ballAlpha) }
        SliderRow("Transparansi bola ${(100 - ba * 100).toInt()}%", ba, 0.15f..1f, { ba = it }) { d.onGesture(g.copy(ballAlpha = ba)) }
        var bs by remember(g.ballSize) { mutableFloatStateOf(g.ballSize.toFloat()) }
        SliderRow("Ukuran bola ${bs.toInt()}dp", bs, 36f..80f, { bs = it }) { d.onGesture(g.copy(ballSize = bs.toInt())) }
        SaoSwitchRow("Swipe tepi = Kembali", "Geser dari tepi layar ke dalam.", g.edgeBack) { on -> gest { it.copy(edgeBack = on) } }
        ChipRow("Tepi untuk Kembali", listOf("Kanan", "Kiri", "Keduanya"), g.backSide) { i -> gest { it.copy(backSide = i) } }
        SaoSwitchRow("Pulau musik (seperti iPhone)", "Saat musik diputar, pil kecil muncul di atas layar di semua aplikasi. Ketuk = kontrol, tahan = buka Musik.", g.island) { on -> gest { it.copy(island = on) } }
        SaoSwitchRow("Swipe bawah = Multitasking", "Geser pendek dari tepi bawah = jendela terbuka; geser panjang = Home.", g.bottomRecents) { on -> gest { it.copy(bottomRecents = on) } }
    }
    OrganizerSections(d, onPlaySound)
    FoldSection("Pembaruan Aplikasi") {
        UpdateSection(onPlaySound)
    }
    FoldSection("Laporan Masalah") {
        ReportSection(onPlaySound)
    }
}

@Composable
internal fun ChipRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = SaoTheme.colors
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = SaoTypography.chip, color = colors.textPrimary)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { i, o ->
                val sel = i == selected
                Text(
                    o,
                    style = SaoTypography.chip,
                    color = if (sel) colors.textOnAccent else colors.textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) colors.accent else colors.fieldBackground)
                        .border(1.dp, if (sel) colors.accent else colors.separator, RoundedCornerShape(50))
                        .clickable { onSelect(i) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
internal fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val colors = SaoTheme.colors
    Text(label, style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.padding(top = 4.dp))
    Slider(
        value = value, onValueChange = onChange, valueRange = range, onValueChangeFinished = onDone,
        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent, inactiveTrackColor = colors.separator),
    )
}

@Composable
internal fun ActionChip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Text(
        text,
        style = SaoTypography.chip,
        color = colors.accent,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.fieldBackground)
            .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
    )
}


/** Judul bagian yang bisa dilipat/dibuka (default tertutup agar menu tidak terlalu panjang). */
@Composable
internal fun FoldSection(title: String, content: @Composable () -> Unit) {
    val colors = SaoTheme.colors
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(false) }
    val rot by androidx.compose.animation.core.animateFloatAsState(if (open) 90f else 0f, label = "fold")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (open) colors.accent.copy(alpha = 0.10f) else Color.Transparent)
            .clickable { open = !open }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { PanelSectionLabel(title) }
        Text("▶", style = SaoTypography.chip, color = colors.accent, modifier = Modifier.graphicsLayer { rotationZ = rot })
    }
    androidx.compose.animation.AnimatedVisibility(open) {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) { content() }
    }
}


/** Pilih lokasi cuaca: otomatis (IP) atau cari kota. */
@Composable
internal fun WeatherPlacePicker(place: String, onPick: (String) -> Unit) {
    val colors = SaoTheme.colors
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<GeoPlace>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    Text("Lokasi cuaca: " + (place.split("|").takeIf { it.size == 3 }?.get(0) ?: "Otomatis (perkiraan dari jaringan)"), style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.padding(top = 6.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.foundation.text.BasicTextField(
            q, { q = it }, singleLine = true,
            textStyle = SaoTypography.chip.copy(color = colors.textPrimary),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f)).padding(10.dp),
            decorationBox = { inner -> if (q.isEmpty()) Text("Nama kota…", style = SaoTypography.chip, color = colors.textSecondary); inner() },
        )
        ActionChip(if (busy) "…" else "CARI", Modifier) {
            if (q.isNotBlank() && !busy) scope.launch { busy = true; results = SaoWeatherApi.search(q.trim()); busy = false }
        }
        ActionChip("OTOMATIS", Modifier) { results = emptyList(); onPick("") }
    }
    results.forEach { r ->
        Text(r.name, style = SaoTypography.chip, color = colors.textPrimary,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { results = emptyList(); q = ""; onPick("${r.name.replace("|", " ")}|${r.lat}|${r.lon}") }.padding(8.dp))
    }
}

/** Update dalam aplikasi lewat GitHub (patch delta kecil bila tersedia). */
@Composable
private fun UpdateSection(onPlaySound: (SaoSfx) -> Unit) {
    val colors = SaoTheme.colors
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val st by SaoUpdater.state.collectAsState()
    fun mb(b: Long) = "%.1f MB".format(b / 1_048_576f)
    Text("Versi terpasang: " + SaoUpdater.currentVersion(ctx), style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.padding(top = 4.dp))
    when (val s = st) {
        SaoUpdater.State.Idle -> Text("Cek rilis terbaru di GitHub. Bila ada patch, hanya selisihnya yang diunduh.", style = SaoTypography.itemCaption, color = colors.textSecondary)
        SaoUpdater.State.Checking -> Text("Memeriksa…", style = SaoTypography.itemCaption, color = colors.textSecondary)
        is SaoUpdater.State.UpToDate -> Text("Sudah versi terbaru (${s.version}).", style = SaoTypography.itemCaption, color = Color(0xFF66BB6A))
        is SaoUpdater.State.Available -> Text(
            "Versi ${s.version} tersedia · unduh ${mb(s.downloadBytes)}" + (if (s.delta) " (patch, APK penuh ${mb(s.fullBytes)})" else " (APK penuh)") +
                (if (s.worldBytes > 0) com.aincrad.launcher.ui.i18n.ln(" · lalu data dunia 3D ${mb(s.worldBytes)}", " · then 3D world data ${mb(s.worldBytes)}") else ""),
            style = SaoTypography.itemCaption, color = colors.accent,
        )
        is SaoUpdater.State.Working -> {
            Text("${s.label}… ${(s.progress * 100).toInt()}%", style = SaoTypography.itemCaption, color = colors.textPrimary)
            androidx.compose.material3.LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), color = colors.accent)
        }
        SaoUpdater.State.Installing -> Text("Membuka pemasang… ketuk PERBARUI/PASANG pada dialog sistem.", style = SaoTypography.itemCaption, color = colors.textPrimary)
        is SaoUpdater.State.Error -> Text(s.message, style = SaoTypography.itemCaption, color = Color(0xFFFF8A80))
    }
    val busy = st is SaoUpdater.State.Checking || st is SaoUpdater.State.Working
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ActionChip("CEK PEMBARUAN", Modifier.weight(1f)) { if (!busy) { onPlaySound(SaoSfx.CLICK); scope.launch { SaoUpdater.check(ctx) } } }
        if (st is SaoUpdater.State.Available || st is SaoUpdater.State.Error || st is SaoUpdater.State.Installing) ActionChip("PERBARUI", Modifier.weight(1f)) {
            if (!busy) { onPlaySound(SaoSfx.CLICK); scope.launch { SaoUpdater.update(ctx) } }
        }
    }
}

/** Laporan untuk pengembang: dikirim pemakai sendiri lewat aplikasi pilihannya. */
@Composable
private fun ReportSection(onPlaySound: (SaoSfx) -> Unit) {
    val colors = SaoTheme.colors
    val ctx = LocalContext.current
    Text("Ada error atau aplikasi tertutup sendiri? Kirim laporan ini ke pengembang. Isinya jenis HP, versi, dan catatan error, tanpa kontak atau pesan.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        ActionChip("KIRIM LAPORAN", Modifier.weight(1f)) { onPlaySound(SaoSfx.CLICK); com.aincrad.launcher.core.system.ProblemReport.share(ctx) }
    }
}


/** Filter, urutan, folder, urutan & visibilitas menu, dan lain-lain. */
@Composable
private fun OrganizerSections(d: DisplayActions, onPlaySound: (SaoSfx) -> Unit) {
    val colors = SaoTheme.colors
    val o = d.organizer
    fun up(f: (com.aincrad.launcher.data.settings.Organizer) -> com.aincrad.launcher.data.settings.Organizer) { onPlaySound(SaoSfx.CLICK); d.onOrganizer(f) }

    FoldSection("Grafik & Performa") {
        ChipRow("Kualitas grafik", listOf("Hemat", "Seimbang", "Tinggi"), o.gfxQuality) { i -> up { it.copy(gfxQuality = i) } }
        Text(
            when (o.gfxQuality) {
                0 -> "Hemat: warna rata tanpa bayangan, rambut sederhana, warga kota lebih sedikit. Paling ringan & dingin."
                1 -> "Seimbang: karakter kamu detail penuh, NPC & monster disederhanakan."
                else -> "Tinggi: semua karakter detail penuh. Paling berat."
            },
            style = SaoTypography.itemCaption, color = colors.textSecondary,
        )
        ChipRow("Batas FPS", listOf("30 FPS", "60 FPS"), if (o.fpsCap <= 30) 0 else 1) { i -> up { it.copy(fpsCap = if (i == 0) 30 else 60) } }
        Text("30 FPS lebih hemat baterai & tidak panas; 60 FPS lebih halus.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    }
    FoldSection("Aplikasi: Filter & Urutan") {
        ChipRow("Urutkan aplikasi", listOf("A–Z", "Z–A", "Kategori", "Terakhir dibuka"), o.appSort) { i -> up { it.copy(appSort = i) } }
        Text("SEMBUNYIKAN APLIKASI (${o.hiddenApps.size}) · tetap bisa dicari", style = SaoTypography.chip, color = colors.textSecondary, modifier = Modifier.padding(top = 6.dp))
        var q by remember { mutableStateOf("") }
        SettingsSearch(q, "Cari aplikasi…") { q = it }
        val list = d.allApps.filter { q.isBlank() || it.label.contains(q, true) }.sortedByDescending { it.key in o.hiddenApps }.take(60)
        list.forEach { app ->
            val hidden = app.key in o.hiddenApps
            CheckRow(app.label, if (hidden) "Disembunyikan" else null, hidden) { up { it.copy(hiddenApps = if (hidden) it.hiddenApps - app.key else it.hiddenApps + app.key) } }
        }
        if (d.allApps.size > list.size && q.isBlank()) Text("Ketik nama untuk mencari aplikasi lain.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    }

    FoldSection("Kontak: Filter, Urutan & Folder") {
        ChipRow("Urutkan kontak", listOf("A–Z", "Z–A"), o.contactSort) { i -> up { it.copy(contactSort = i) } }
        ChipRow("Tampilkan", listOf("Semua", "Punya nomor", "Punya foto"), o.contactFilter) { i -> up { it.copy(contactFilter = i) } }
        Text("FOLDER KONTAK · tahan kontak di menu Contacts untuk memindah", style = SaoTypography.chip, color = colors.textSecondary, modifier = Modifier.padding(top = 6.dp))
        var name by remember { mutableStateOf("") }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) { SettingsSearch(name, "Nama folder baru…") { name = it } }
            ActionChip("TAMBAH", Modifier) { val n = name.trim(); if (n.isNotEmpty() && n !in o.contactFolders) { up { it.copy(contactFolders = it.contactFolders + n) }; name = "" } }
        }
        o.contactFolders.forEach { f ->
            val count = o.contactFolderOf.count { it.value == f }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("📁 $f · $count kontak", style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.weight(1f))
                Text("HAPUS", style = SaoTypography.chip, color = Color(0xFFFF8A80),
                    modifier = Modifier.clickable { up { it.copy(contactFolders = it.contactFolders - f, contactFolderOf = it.contactFolderOf.filterValues { v -> v != f }) } }.padding(6.dp))
            }
        }
        Text("SEMBUNYIKAN KONTAK (${o.hiddenContacts.size})", style = SaoTypography.chip, color = colors.textSecondary, modifier = Modifier.padding(top = 6.dp))
        var cq by remember { mutableStateOf("") }
        SettingsSearch(cq, "Cari kontak…") { cq = it }
        d.allContacts.filter { cq.isBlank() || it.name.contains(cq, true) }.sortedByDescending { it.id in o.hiddenContacts }.take(50).forEach { c ->
            val hidden = c.id in o.hiddenContacts
            CheckRow(c.name, c.phone, hidden) { up { it.copy(hiddenContacts = if (hidden) it.hiddenContacts - c.id else it.hiddenContacts + c.id) } }
        }
    }

    FoldSection("Urutan & Visibilitas Menu") {
        val order = o.menuOrder.mapNotNull { n -> SaoMenuCategory.entries.firstOrNull { it.name == n } }.let { it + SaoMenuCategory.entries.filter { c -> c !in it } }
        order.forEachIndexed { i, cat ->
            val fixed = cat == SaoMenuCategory.SYSTEM
            val shown = fixed || cat.name !in o.menuHidden
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.05f)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("▲", style = SaoTypography.chip, color = if (i > 0) colors.accent else colors.textSecondary.copy(alpha = 0.3f),
                    modifier = Modifier.clickable(enabled = i > 0) { up { it.copy(menuOrder = order.toMutableList().apply { add(i - 1, removeAt(i)) }.map { c -> c.name }) } }.padding(6.dp))
                Text("▼", style = SaoTypography.chip, color = if (i < order.lastIndex) colors.accent else colors.textSecondary.copy(alpha = 0.3f),
                    modifier = Modifier.clickable(enabled = i < order.lastIndex) { up { it.copy(menuOrder = order.toMutableList().apply { add(i + 1, removeAt(i)) }.map { c -> c.name }) } }.padding(6.dp))
                Text(cat.label.uppercase(), style = SaoTypography.chip, color = colors.textPrimary, modifier = Modifier.weight(1f).padding(start = 6.dp))
                Text(if (shown) "☑" else "☐", style = SaoTypography.panelTitle, color = if (fixed) colors.textSecondary else colors.accent,
                    modifier = Modifier.clickable(enabled = !fixed) { up { it.copy(menuHidden = if (shown) it.menuHidden + cat.name else it.menuHidden - cat.name) } }.padding(horizontal = 8.dp))
            }
        }
        Text("System selalu tampil.", style = SaoTypography.itemCaption, color = colors.textSecondary)
    }

    FoldSection("Lain-lain") {
        var nm by remember(d.playerName) { mutableStateOf(d.playerName) }
        Text("ID PEMAIN", style = SaoTypography.chip, color = colors.textSecondary)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) { SettingsSearch(nm, "ID…") { nm = it.take(20) } }
            ActionChip("SIMPAN", Modifier) { if (nm.isNotBlank()) { onPlaySound(SaoSfx.CLICK); d.onPlayerName(nm.trim()) } }
        }
        Text("ID utama untuk semua akun. Tiap akun karakter punya nama pemain sendiri.", style = SaoTypography.itemCaption, color = colors.textSecondary)
        for (i in 0 until 3) {
            val cur = d.slotNames.getOrNull(i)
            Text(com.aincrad.launcher.ui.i18n.tr("NAMA PEMAIN") + " ${i + 1}", style = SaoTypography.chip, color = colors.textSecondary, modifier = Modifier.padding(top = 6.dp))
            if (i >= d.slotNames.size || (cur == null)) {
                Text("Akun kosong", style = SaoTypography.itemCaption, color = colors.textSecondary)
            } else {
                var sn by remember(cur) { mutableStateOf(cur) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f)) { SettingsSearch(sn, "Nama…") { sn = it.take(16) } }
                    ActionChip("SIMPAN", Modifier) { if (sn.isNotBlank()) { onPlaySound(SaoSfx.CLICK); d.onSlotName(i, sn.trim()) } }
                }
            }
        }
        ChipRow("Satuan suhu cuaca", listOf("Celsius °C", "Fahrenheit °F"), if (o.fahrenheit) 1 else 0) { i -> up { it.copy(fahrenheit = i == 1) } }
    }
}

@Composable
private fun SettingsSearch(value: String, hint: String, onChange: (String) -> Unit) {
    val colors = SaoTheme.colors
    androidx.compose.foundation.text.BasicTextField(
        value, onChange, singleLine = true,
        textStyle = SaoTypography.chip.copy(color = colors.textPrimary),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f)).padding(10.dp),
        decorationBox = { inner -> if (value.isEmpty()) Text(hint, style = SaoTypography.chip, color = colors.textSecondary); inner() },
    )
}

@Composable
private fun CheckRow(title: String, subtitle: String?, checked: Boolean, onToggle: () -> Unit) {
    val colors = SaoTheme.colors
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = SaoTypography.chip, color = colors.textPrimary, maxLines = 1)
            if (subtitle != null) Text(subtitle, style = SaoTypography.itemCaption, color = colors.textSecondary, maxLines = 1)
        }
        Text(if (checked) "☑" else "☐", style = SaoTypography.panelTitle, color = colors.accent)
    }
}


internal val WidgetColors = listOf("Tema", "Putih", "Gelap", "Aksen", "Emas")
