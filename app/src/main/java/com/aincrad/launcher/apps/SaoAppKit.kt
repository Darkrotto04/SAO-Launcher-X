package com.aincrad.launcher.apps

import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.aincrad.launcher.SaoLauncherApp
import com.aincrad.launcher.data.settings.SettingsSnapshot
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Warna dasar semua aplikasi SAO (gelap, aksen dari tema launcher). */
object SaoAppColors {
    val Bg1 = Color(0xFF050A12)
    val Bg2 = Color(0xFF0B1626)
    val Panel = Color(0xCC101C2E)
    val PanelHi = Color(0xFF16263D)
    val Line = Color(0x5581D4FA)
    val Text = Color(0xFFEAF2FF)
    val Muted = Color(0xFF8FA3BF)
    val Green = Color(0xFF3DCB6C)
    val Red = Color(0xFFE53935)
}

val SaoCard = RoundedCornerShape(10.dp)

/** Activity dasar: tema SAO mengikuti tema yang dipilih di launcher. */
abstract class SaoAppActivity : ComponentActivity() {
    @Composable
    abstract fun AppContent()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
        )
        val settings = (application as SaoLauncherApp).container.settings.settings
        setContent {
            val s by settings.collectAsState(initial = SettingsSnapshot())
            SaoTheme(themeId = s.themeId) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(SaoAppColors.Bg1, SaoAppColors.Bg2, SaoAppColors.Bg1))),
                ) {
                    SaoGridBackdrop()
                    AppContent()
                }
            }
        }
    }
}

/** Garis grid tipis + lingkaran HUD di latar. */
@Composable
fun SaoGridBackdrop() {
    val accent = SaoTheme.colors.accent
    Canvas(Modifier.fillMaxSize()) {
        val step = 48.dp.toPx()
        var x = 0f
        while (x < size.width) { drawLine(Color(0x0D81D4FA), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
        var y = 0f
        while (y < size.height) { drawLine(Color(0x0D81D4FA), Offset(0f, y), Offset(size.width, y), 1f); y += step }
        drawCircle(accent.copy(alpha = 0.05f), radius = size.minDimension * 0.6f, center = Offset(size.width, 0f))
    }
}

/** Header SAO: ikon heksagon, judul berspasi, tombol kembali, aksi di kanan. */
@Composable
fun SaoAppHeader(
    title: String,
    icon: ImageVector,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val accent = SaoTheme.colors.accent
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onClick = onBack)
            Spacer(Modifier.width(8.dp))
            HexBadge(icon, accent, 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(), style = SaoTypography.panelTitle, color = SaoAppColors.Text, maxLines = 1)
                if (subtitle != null) Text(subtitle, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
            }
            actions()
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.1f), Color.Transparent))))
    }
}

/** Ikon dalam heksagon (ciri khas menu SAO). */
@Composable
fun HexBadge(icon: ImageVector, color: Color, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val c = center
            val p = Path().apply {
                for (i in 0 until 6) {
                    val a = Math.toRadians((60.0 * i) - 90.0)
                    val px = c.x + r * kotlin.math.cos(a).toFloat()
                    val py = c.y + r * kotlin.math.sin(a).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(p, color.copy(alpha = 0.25f))
            drawPath(p, color, style = Stroke(width = 2.dp.toPx()))
        }
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun SaoRoundButton(icon: ImageVector, description: String?, size: Dp = 40.dp, tint: Color = Color.White, active: Boolean = false, onClick: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) accent else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (active) accent else SaoAppColors.Line, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (active) SaoTheme.colors.textOnAccent else tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun SaoPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(SaoCard)
            .background(SaoAppColors.Panel)
            .border(1.dp, SaoAppColors.Line, SaoCard)
            .padding(10.dp),
        content = content,
    )
}

@Composable
fun SaoTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val accent = SaoTheme.colors.accent
    Row(modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tabs.forEachIndexed { i, t ->
            val sel = i == selected
            Text(
                t.uppercase(),
                style = SaoTypography.chip,
                color = if (sel) SaoTheme.colors.textOnAccent else SaoAppColors.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) accent else Color.White.copy(alpha = 0.07f))
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
fun SaoButton(text: String, modifier: Modifier = Modifier, color: Color = SaoTheme.colors.accent, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .height(42.dp)
            .clip(SaoCard)
            .background(if (enabled) color else Color.Gray.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = SaoTypography.chip, color = Color.White)
    }
}

/** Status izin + tombol minta izin. */
@Composable
fun rememberPermissions(vararg perms: String, anyOf: Boolean = false): Pair<Boolean, () -> Unit> {
    val ctx = LocalContext.current
    fun ok(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    fun check() = if (anyOf) perms.any(::ok) else perms.all(::ok)
    var granted by remember { mutableStateOf(check()) }
    var asked by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = check() }
    // Cek ulang saat kembali dari Setelan (mis. izin diberikan manual)
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) granted = check() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) { if (!granted) { asked++; launcher.launch(arrayOf(*perms)) } }
    return granted to {
        val act = ctx as? android.app.Activity
        val blocked = asked > 0 && act != null && perms.none { androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(act, it) }
        if (blocked) {
            // Ditolak permanen (umum di HyperOS): buka halaman izin aplikasi
            runCatching {
                ctx.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        } else {
            asked++
            launcher.launch(arrayOf(*perms))
        }
    }
}

@Composable
fun PermissionGate(granted: Boolean, message: String, onRequest: () -> Unit, content: @Composable () -> Unit) {
    if (granted) {
        content()
    } else {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            SaoPanel(Modifier.fillMaxWidth()) {
                Text("IZIN DIBUTUHKAN", style = SaoTypography.dialogTitle, color = SaoTheme.colors.accent)
                Spacer(Modifier.height(8.dp))
                Text(message, style = SaoTypography.dialogBody, color = SaoAppColors.Text)
                Spacer(Modifier.height(6.dp))
                Text("Jika jendela izin tidak muncul: Setelan › Aplikasi › SAO Launcher X › Izin aplikasi, lalu izinkan.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                Spacer(Modifier.height(12.dp))
                SaoButton("Beri izin", Modifier.fillMaxWidth(), onClick = onRequest)
            }
        }
    }
}

@Composable
fun BoxScope.SaoEmpty(text: String) {
    Text(text, style = SaoTypography.itemTitle, color = SaoAppColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(24.dp))
}

/** Format durasi mm:ss. */
fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** Padding bawah aman untuk navigation bar. */
fun Modifier.saoBottom(): Modifier = this.navigationBarsPadding()
