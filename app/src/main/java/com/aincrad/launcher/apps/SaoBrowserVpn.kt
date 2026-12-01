package com.aincrad.launcher.apps

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Aplikasi VPN gratis yang disarankan (dipasang dari Play Store). */
private val RECOMMENDED_VPN = listOf(
    Triple("1.1.1.1 + WARP (Cloudflare)", "com.cloudflare.onedotonedotonedotone", "Gratis tanpa batas kuota, cepat, privasi DNS"),
    Triple("Proton VPN", "ch.protonvpn.android", "Gratis tanpa batas kuota, tanpa iklan, tanpa log"),
    Triple("Windscribe", "com.windscribe.vpn", "Gratis 10 GB/bulan, banyak negara"),
    Triple("hide.me VPN", "hideme.android.vpn.noPlayStore", "Gratis 10 GB/bulan"),
)

private data class VpnApp(val label: String, val pkg: String, val icon: Drawable?)

/** Aplikasi terpasang yang menyediakan layanan VPN. */
private fun installedVpns(ctx: Context): List<VpnApp> = runCatching {
    val pm = ctx.packageManager
    pm.queryIntentServices(Intent("android.net.VpnService"), 0)
        .map { it.serviceInfo.packageName }.distinct()
        .filter { it != ctx.packageName }
        .map { p -> val ai = pm.getApplicationInfo(p, 0); VpnApp(pm.getApplicationLabel(ai).toString(), p, runCatching { pm.getApplicationIcon(p) }.getOrNull()) }
        .sortedBy { it.label.lowercase() }
}.getOrDefault(emptyList())

fun isVpnActive(ctx: Context): Boolean = runCatching {
    val cm = ctx.getSystemService(ConnectivityManager::class.java)
    cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
}.getOrDefault(false)

/** Proxy khusus SAO Browser (HTTP/SOCKS5) via WebView ProxyController. */
object BrowserProxy {
    fun supported() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    fun apply(ctx: Context) {
        if (!supported()) return
        val p = ctx.getSharedPreferences("sao_browser", Context.MODE_PRIVATE)
        val on = p.getBoolean("proxy_on", false)
        val host = p.getString("proxy_host", "").orEmpty()
        val port = p.getInt("proxy_port", 0)
        val socks = p.getBoolean("proxy_socks", false)
        val exec = java.util.concurrent.Executor { it.run() }
        if (on && host.isNotBlank() && port > 0) {
            val rule = (if (socks) "socks://" else "") + "$host:$port"
            ProxyController.getInstance().setProxyOverride(ProxyConfig.Builder().addProxyRule(rule).addDirect().build(), exec) {}
        } else {
            ProxyController.getInstance().clearProxyOverride(exec) {}
        }
    }
}

/** Panel VPN & Privasi di setelan SAO Browser. */
@Composable
fun BrowserVpnPanel() {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    var tick by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf(isVpnActive(ctx)) }
    LifecycleResumeEffect(Unit) { active = isVpnActive(ctx); tick++; onPauseOrDispose { } }
    val vpns = remember(tick) { installedVpns(ctx) }
    val prefs = remember { ctx.getSharedPreferences("sao_browser", Context.MODE_PRIVATE) }
    var proxyOn by remember { mutableStateOf(prefs.getBoolean("proxy_on", false)) }
    var host by remember { mutableStateOf(prefs.getString("proxy_host", "").orEmpty()) }
    var port by remember { mutableStateOf(prefs.getInt("proxy_port", 0).takeIf { it > 0 }?.toString().orEmpty()) }
    var socks by remember { mutableStateOf(prefs.getBoolean("proxy_socks", false)) }

    Column(Modifier.fillMaxSize().background(SaoAppColors.Bg2).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("VPN & PRIVASI", style = SaoTypography.panelTitle, color = accent)
        Row(
            Modifier.fillMaxWidth().clip(SaoCard).background(if (active) Color(0x3366BB6A) else Color(0x33FF7043)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (active) "🛡 VPN AKTIF" else "⚠ VPN TIDAK AKTIF", style = SaoTypography.chip, color = if (active) Color(0xFF66BB6A) else Color(0xFFFF8A65), modifier = Modifier.weight(1f))
            Text("SETELAN VPN HP ›", style = SaoTypography.itemCaption, color = accent, modifier = Modifier.clickable {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
            })
        }
        Text("PILIH VPN TERPASANG · ketuk untuk membuka, lalu tekan Connect", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        if (vpns.isEmpty()) Text("Belum ada aplikasi VPN. Pasang salah satu di bawah (gratis).", style = SaoTypography.itemTitle, color = SaoAppColors.Text)
        vpns.forEach { v ->
            Row(
                Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel).border(1.dp, SaoAppColors.Line, SaoCard)
                    .clickable {
                        ctx.packageManager.getLaunchIntentForPackage(v.pkg)?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            ?: Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Tidak bisa membuka ${v.label}"), Toast.LENGTH_SHORT).show()
                    }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                v.icon?.let { Image(it.toBitmap(96, 96).asImageBitmap(), contentDescription = null, modifier = Modifier.size(36.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(v.label, style = SaoTypography.chip, color = SaoAppColors.Text, modifier = Modifier.weight(1f))
                Text("AKTIFKAN ›", style = SaoTypography.itemCaption, color = accent)
            }
        }
        Text("VPN GRATIS YANG DISARANKAN", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        RECOMMENDED_VPN.filter { r -> vpns.none { it.pkg == r.second } }.forEach { (name, pkg, desc) ->
            Row(
                Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel)
                    .clickable {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = SaoTypography.chip, color = SaoAppColors.Text)
                    Text(desc, style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                }
                Text("PASANG ›", style = SaoTypography.itemCaption, color = accent)
            }
        }
        Text(
            "Android mewajibkan VPN dinyalakan dari aplikasinya sendiri (tombol Connect) demi keamanan, jadi SAO Browser membukakan aplikasinya untukmu. " +
                "Setelah tersambung, semua aplikasi termasuk SAO Browser lewat VPN.",
            style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
        )

        Text("PROXY KHUSUS SAO BROWSER (lanjutan)", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        if (!BrowserProxy.supported()) {
            Text("Perbarui Android System WebView untuk memakai proxy.", style = SaoTypography.itemTitle, color = SaoAppColors.Text)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VChip("HTTP", !socks) { socks = false }
                VChip("SOCKS5", socks) { socks = true }
            }
            VField(host, "Host proxy, mis. 10.0.0.1") { host = it.trim() }
            VField(port, "Port, mis. 1080", KeyboardType.Number) { port = it.filter(Char::isDigit).take(5) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SaoButton(if (proxyOn) "MATIKAN PROXY" else "AKTIFKAN PROXY", Modifier.weight(1f), color = if (proxyOn) Color(0xFFE53935) else accent) {
                    val p = port.toIntOrNull() ?: 0
                    if (!proxyOn && (host.isBlank() || p <= 0)) { Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Isi host & port dulu"), Toast.LENGTH_SHORT).show(); return@SaoButton }
                    proxyOn = !proxyOn
                    prefs.edit().putBoolean("proxy_on", proxyOn).putString("proxy_host", host).putInt("proxy_port", p).putBoolean("proxy_socks", socks).apply()
                    BrowserProxy.apply(ctx)
                    Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr(if (proxyOn) "Proxy aktif untuk SAO Browser" else "Proxy dimatikan"), Toast.LENGTH_SHORT).show()
                }
            }
            Text(
                "Pakai server proxy milikmu atau dari penyedia VPN yang kamu langganan (yang memberi alamat SOCKS5/HTTP tanpa sandi). " +
                    "Hindari proxy gratis acak dari internet: pemiliknya bisa melihat lalu lintasmu.",
                style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
            )
        }
    }
}

@Composable
private fun VChip(t: String, on: Boolean, onClick: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Text(t, style = SaoTypography.chip, color = if (on) Color(0xFF0B1424) else SaoAppColors.Text,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) accent else Color.White.copy(alpha = 0.08f)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp))
}

@Composable
private fun VField(v: String, hint: String, type: KeyboardType = KeyboardType.Uri, onChange: (String) -> Unit) {
    val accent = SaoTheme.colors.accent
    BasicTextField(
        v, onChange, singleLine = true,
        textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f)).padding(12.dp),
        decorationBox = { inner -> Box { if (v.isEmpty()) Text(hint, style = SaoTypography.field, color = SaoAppColors.Muted); inner() } },
    )
}
