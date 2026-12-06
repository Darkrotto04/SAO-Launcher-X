package com.aincrad.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoColorScheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Satu tombol kontrol cepat. */
data class CtlDef(val id: String, val label: String, val icon: ImageVector)

val ControlDefs = listOf(
    CtlDef("torch", "Senter", Icons.Filled.FlashlightOn),
    CtlDef("wifi", "Wi-Fi", Icons.Filled.Wifi),
    CtlDef("data", "Data", Icons.Filled.SignalCellularAlt),
    CtlDef("bt", "Bluetooth", Icons.Filled.Bluetooth),
    CtlDef("ring", "Dering", Icons.Filled.NotificationsActive),
    CtlDef("volume", "Volume", Icons.Filled.VolumeUp),
    CtlDef("location", "Lokasi", Icons.Filled.LocationOn),
    CtlDef("battery", "Baterai", Icons.Filled.BatteryFull),
    CtlDef("airplane", "Pesawat", Icons.Filled.AirplanemodeActive),
    CtlDef("hotspot", "Hotspot", Icons.Filled.WifiTethering),
    CtlDef("nfc", "NFC", Icons.Filled.Nfc),
    CtlDef("dnd", "Jangan ganggu", Icons.Filled.DoNotDisturbOn),
    CtlDef("bright", "Layar", Icons.Filled.BrightnessMedium),
    CtlDef("alarm", "Alarm", Icons.Filled.Alarm),
    CtlDef("camera", "Kamera", Icons.Filled.PhotoCamera),
    CtlDef("settings", "Setelan", Icons.Filled.Settings),
)

private val HexShape: Shape = GenericShape { size, _ ->
    val w = size.width; val h = size.height
    moveTo(w * 0.5f, 0f); lineTo(w, h * 0.25f); lineTo(w, h * 0.75f); lineTo(w * 0.5f, h); lineTo(0f, h * 0.75f); lineTo(0f, h * 0.25f); close()
}

private class CtlState(val on: Map<String, Boolean>, val battery: Int, val charging: Boolean, val ring: Int)

private fun readState(ctx: Context, torch: Boolean): CtlState {
    val on = mutableMapOf<String, Boolean>()
    on["torch"] = torch
    runCatching { on["wifi"] = (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager).isWifiEnabled }
    runCatching {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        on["data"] = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true
    }
    runCatching {
        @Suppress("DEPRECATION")
        on["bt"] = android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
    }
    runCatching {
        on["location"] = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            (ctx.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager).isLocationEnabled else false
    }
    runCatching { on["airplane"] = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1 }
    runCatching { on["nfc"] = android.nfc.NfcAdapter.getDefaultAdapter(ctx)?.isEnabled == true }
    runCatching {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        on["dnd"] = nm.currentInterruptionFilter > android.app.NotificationManager.INTERRUPTION_FILTER_ALL
    }
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val ring = am.ringerMode
    on["ring"] = ring == AudioManager.RINGER_MODE_NORMAL
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    val charging = bm.isCharging
    on["battery"] = charging
    return CtlState(on, pct, charging, ring)
}

private fun open(ctx: Context, i: Intent, fallback: Intent? = null) {
    val ok = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok && fallback != null) runCatching { ctx.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun runControl(ctx: Context, id: String, torch: Boolean, setTorch: (Boolean) -> Unit) {
    val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    when (id) {
        "torch" -> runCatching {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val camId = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (camId != null) { cm.setTorchMode(camId, !torch); setTorch(!torch) }
            else Toast.makeText(ctx, tr("Senter tidak tersedia"), Toast.LENGTH_SHORT).show()
        }.onFailure { Toast.makeText(ctx, tr("Senter sedang dipakai aplikasi lain"), Toast.LENGTH_SHORT).show() }
        "wifi" -> if (q) open(ctx, Intent(Settings.Panel.ACTION_WIFI)) else open(ctx, Intent(Settings.ACTION_WIFI_SETTINGS))
        "data" -> if (q) open(ctx, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS)) else open(ctx, Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "bt" -> open(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        "ring" -> runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.ringerMode = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL
        }.onFailure { open(ctx, Intent(Settings.ACTION_SOUND_SETTINGS)) }
        "volume" -> runCatching {
            (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
        }
        "location" -> open(ctx, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        "battery" -> open(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        "airplane" -> open(ctx, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        "hotspot" -> open(ctx, Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "nfc" -> if (q) open(ctx, Intent(Settings.Panel.ACTION_NFC), Intent(Settings.ACTION_NFC_SETTINGS)) else open(ctx, Intent(Settings.ACTION_NFC_SETTINGS))
        "dnd" -> open(ctx, Intent("android.settings.ZEN_MODE_SETTINGS"), Intent(Settings.ACTION_SOUND_SETTINGS))
        "bright" -> open(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS))
        "alarm" -> open(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS))
        "camera" -> open(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        "settings" -> open(ctx, Intent(Settings.ACTION_SETTINGS))
    }
}

/** Widget kontrol cepat (senter, Wi-Fi, data, Bluetooth, dering, volume, dll). */
@Composable
fun ControlWidget(
    colors: SaoColorScheme, items: String, shape: Int, cols: Int, labels: Boolean, framed: Boolean, scale: Float, tint: Color? = null,
) {
    val ctx = LocalContext.current
    var torch by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torch = enabled }
        }
        runCatching { cm.registerTorchCallback(cb, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { cm.unregisterTorchCallback(cb) } }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1500); tick++ } }
    val st = remember(tick, torch) { readState(ctx, torch) }
    val ids = items.split(',').filter { it.isNotBlank() }
    val defs = ids.mapNotNull { id -> ControlDefs.firstOrNull { it.id == id } }
    val shp: Shape = when (shape) { 1 -> HexShape; 2 -> RoundedCornerShape(12.dp * scale); else -> CircleShape }
    val main = tint ?: Color.White
    val box = 46.dp * scale
    Column(
        (if (framed) Modifier.clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(colors.panelBackground.copy(alpha = 0.72f), colors.panelBackgroundAlt.copy(alpha = 0.55f))))
            .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(10.dp * scale) else Modifier.padding(4.dp)),
        verticalArrangement = Arrangement.spacedBy(8.dp * scale),
    ) {
        if (defs.isEmpty()) Text("Tambah tombol di pengaturan widget (⚙).", style = SaoTypography.itemCaption, color = main)
        defs.chunked(cols.coerceIn(3, 6)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp * scale)) {
                row.forEach { d ->
                    val active = st.on[d.id] == true
                    val icon = when (d.id) {
                        "torch" -> if (torch) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff
                        "ring" -> if (st.ring == AudioManager.RINGER_MODE_NORMAL) Icons.Filled.NotificationsActive else Icons.Filled.Vibration
                        "battery" -> if (st.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull
                        else -> d.icon
                    }
                    val label = when (d.id) {
                        "battery" -> "${st.battery}%"
                        "ring" -> tr(if (st.ring == AudioManager.RINGER_MODE_NORMAL) "Dering" else if (st.ring == AudioManager.RINGER_MODE_VIBRATE) "Getar" else "Senyap")
                        else -> tr(d.label)
                    }
                    Column(Modifier.width(box + 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(box).clip(shp)
                                .background(if (active) colors.accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.35f))
                                .border(1.dp, if (active) colors.accent else main.copy(alpha = 0.35f), shp)
                                .clickable { runControl(ctx, d.id, torch) { torch = it }; tick++ },
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, contentDescription = label, tint = if (active) colors.textOnAccent else main, modifier = Modifier.size(22.dp * scale)) }
                        if (labels) Text(label, style = SaoTypography.itemCaption.copy(fontSize = SaoTypography.itemCaption.fontSize * scale), color = main, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Widget kalender bulan ini. */
@Composable
fun CalendarWidget(colors: SaoColorScheme, monday: Boolean, framed: Boolean, scale: Float, tint: Color? = null) {
    val ctx = LocalContext.current
    val today by produceState(LocalDate.now()) { while (true) { delay(60_000); value = LocalDate.now() } }
    var offset by remember { mutableIntStateOf(0) }
    val month = today.withDayOfMonth(1).plusMonths(offset.toLong())
    val loc = Locale.getDefault()
    val main = tint ?: Color.White
    val cell = 28.dp * scale
    val cap = SaoTypography.itemCaption.copy(fontSize = SaoTypography.itemCaption.fontSize * scale)
    val chip = SaoTypography.chip.copy(fontSize = SaoTypography.chip.fontSize * scale)
    Column(
        (if (framed) Modifier.clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(colors.panelBackground.copy(alpha = 0.72f), colors.panelBackgroundAlt.copy(alpha = 0.55f))))
            .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(10.dp * scale) else Modifier.padding(4.dp)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", style = chip, color = main, modifier = Modifier.clip(CircleShape).clickable { offset-- }.padding(horizontal = 8.dp, vertical = 2.dp))
            Text(
                month.month.getDisplayName(TextStyle.FULL, loc).uppercase(loc) + " " + month.year,
                style = chip, color = colors.accent, textAlign = TextAlign.Center,
                modifier = Modifier.width(cell * 7 - 60.dp * scale).clickable {
                    if (offset != 0) offset = 0 else {
                        val i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                        runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                },
            )
            Text("›", style = chip, color = main, modifier = Modifier.clip(CircleShape).clickable { offset++ }.padding(horizontal = 8.dp, vertical = 2.dp))
        }
        Spacer(Modifier.height(4.dp))
        val first = if (monday) java.time.DayOfWeek.MONDAY else java.time.DayOfWeek.SUNDAY
        Row {
            for (k in 0 until 7) {
                val dow = first.plus(k.toLong())
                Text(
                    dow.getDisplayName(TextStyle.NARROW, loc), style = cap, textAlign = TextAlign.Center, modifier = Modifier.width(cell),
                    color = if (dow == java.time.DayOfWeek.SUNDAY) Color(0xFFEF5350) else main.copy(alpha = 0.7f),
                )
            }
        }
        val lead = ((month.dayOfWeek.value - first.value) + 7) % 7
        val days = month.lengthOfMonth()
        val cells = ((lead + days + 6) / 7) * 7
        (0 until cells).chunked(7).forEach { week ->
            Row {
                week.forEach { idx ->
                    val dNum = idx - lead + 1
                    Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                        if (dNum in 1..days) {
                            val date = month.withDayOfMonth(dNum)
                            val isToday = date == today
                            if (isToday) Box(Modifier.size(cell - 4.dp).clip(CircleShape).background(colors.accent))
                            Text(
                                "$dNum", style = cap,
                                color = when {
                                    isToday -> colors.textOnAccent
                                    date.dayOfWeek == java.time.DayOfWeek.SUNDAY -> Color(0xFFEF5350)
                                    else -> main
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
