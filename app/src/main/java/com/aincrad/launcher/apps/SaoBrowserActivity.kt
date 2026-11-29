package com.aincrad.launcher.apps

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private data class SpeedDial(val label: String, val url: String)

private val SPEED_DIALS = listOf(
    SpeedDial("Google", "https://www.google.com"),
    SpeedDial("YouTube", "https://m.youtube.com"),
    SpeedDial("Wikipedia", "https://id.wikipedia.org"),
    SpeedDial("Instagram", "https://www.instagram.com"),
    SpeedDial("X", "https://x.com"),
    SpeedDial("Facebook", "https://m.facebook.com"),
    SpeedDial("Tokopedia", "https://www.tokopedia.com"),
    SpeedDial("Shopee", "https://shopee.co.id"),
)

/** Ubah teks bilah alamat menjadi URL atau pencarian Google. */
private fun toUrl(input: String): String {
    val t = input.trim()
    if (t.isEmpty()) return ""
    if (t.startsWith("http://") || t.startsWith("https://")) return t
    if (!t.contains(' ') && t.contains('.')) return "https://$t"
    return "https://www.google.com/search?q=" + Uri.encode(t)
}

/** Browser bergaya SAO berbasis WebView. Bisa dipilih sebagai browser default. */
class SaoBrowserActivity : SaoAppActivity() {

    private var pendingUrl by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { pendingUrl = it }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    override fun AppContent() {
        val accent = SaoTheme.colors.accent
        val start = remember { intent?.dataString }
        var webView by remember { mutableStateOf<WebView?>(null) }
        var url by remember { mutableStateOf(start.orEmpty()) }
        var address by remember { mutableStateOf(start.orEmpty()) }
        var title by remember { mutableStateOf("") }
        var progress by remember { mutableIntStateOf(100) }
        var canBack by remember { mutableStateOf(false) }
        var canForward by remember { mutableStateOf(false) }
        var home by remember { mutableStateOf(start.isNullOrBlank()) }
        var editing by remember { mutableStateOf(false) }

        fun open(target: String) {
            val u = toUrl(target)
            if (u.isBlank()) return
            home = false
            editing = false
            address = u
            webView?.loadUrl(u)
        }
        LaunchedEffect(pendingUrl) { pendingUrl?.let { p -> pendingUrl = null; open(p) } }

        BackHandler {
            val w = webView
            when {
                editing -> editing = false
                !home && w != null && w.canGoBack() -> w.goBack()
                !home -> home = true
                else -> finish()
            }
        }

        Column(Modifier.fillMaxSize().imePadding()) {
            // Bilah atas
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HexBadge(Icons.Filled.Language, accent, 34.dp)
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (editing) accent else SaoAppColors.Line, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!editing && url.startsWith("https://")) {
                        Icon(Icons.Filled.Lock, contentDescription = "Aman", tint = SaoAppColors.Green, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    BasicTextField(
                        value = if (editing || home) address else (title.ifBlank { url }),
                        onValueChange = { address = it; editing = true },
                        singleLine = true,
                        textStyle = SaoTypography.field.copy(color = SaoAppColors.Text),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { open(address) }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (address.isEmpty() && (editing || home)) Text("Cari atau ketik alamat", style = SaoTypography.field, color = SaoAppColors.Muted)
                                inner()
                            }
                        },
                    )
                    if (address.isNotEmpty() && (editing || home)) {
                        Icon(
                            Icons.Filled.Close, contentDescription = "Hapus", tint = SaoAppColors.Muted,
                            modifier = Modifier.size(18.dp).clickable { address = "" },
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                SaoRoundButton(Icons.Filled.Close, "Tutup", size = 38.dp) { finish() }
            }
            // Progres memuat
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.05f))) {
                if (progress in 1..99) Box(Modifier.fillMaxWidth(progress / 100f).height(2.dp).background(accent))
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.mediaPlaybackRequiresUserGesture = false
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val u = request.url
                                    if (u.scheme == "http" || u.scheme == "https") return false
                                    // tel:, mailto:, intent://, market:// dibuka aplikasi lain
                                    runCatching {
                                        val i = if (u.scheme == "intent") Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, u)
                                        startActivity(i)
                                    }
                                    return true
                                }

                                override fun onPageStarted(view: WebView, u: String, favicon: Bitmap?) {
                                    url = u
                                    if (!editing) address = u
                                }

                                override fun onPageFinished(view: WebView, u: String) {
                                    url = u
                                    canBack = view.canGoBack()
                                    canForward = view.canGoForward()
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                                override fun onReceivedTitle(view: WebView, t: String?) { title = t.orEmpty() }
                            }
                            setDownloadListener { dUrl, ua, disposition, mime, _ ->
                                runCatching {
                                    val name = URLUtil.guessFileName(dUrl, disposition, mime)
                                    val req = DownloadManager.Request(Uri.parse(dUrl))
                                        .setMimeType(mime)
                                        .addRequestHeader("User-Agent", ua)
                                        .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(dUrl) ?: "")
                                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                                    getSystemService(DownloadManager::class.java).enqueue(req)
                                    Toast.makeText(ctx, "Mengunduh $name", Toast.LENGTH_SHORT).show()
                                }
                            }
                            if (!start.isNullOrBlank()) loadUrl(start)
                            webView = this
                        }
                    },
                )
                if (home) SpeedDialHome(accent) { open(it) }
            }

            // Bilah bawah
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(SaoAppColors.Bg1.copy(alpha = 0.95f))
                    .saoBottom()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Mundur", tint = if (canBack) Color.White else SaoAppColors.Muted) {
                    webView?.let { if (it.canGoBack()) { home = false; it.goBack() } }
                }
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowForward, "Maju", tint = if (canForward) Color.White else SaoAppColors.Muted) {
                    webView?.let { if (it.canGoForward()) { home = false; it.goForward() } }
                }
                SaoRoundButton(Icons.Filled.Home, "Beranda", active = home) { home = true; address = "" }
                SaoRoundButton(Icons.Filled.Refresh, "Muat ulang") { if (!home) webView?.reload() }
                SaoRoundButton(Icons.Filled.Share, "Bagikan") {
                    if (url.isNotBlank()) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url), "Bagikan"))
                }
            }
        }
    }
}

@Composable
private fun SpeedDialHome(accent: Color, onOpen: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(SaoAppColors.Bg2)
            .padding(16.dp),
    ) {
        Text("SAO BROWSER", style = SaoTypography.hudClock, color = accent)
        Text("LINK START · jelajahi dunia nyata", style = SaoTypography.hudDate, color = SaoAppColors.Muted)
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(SPEED_DIALS) { d ->
                Column(
                    Modifier
                        .clip(SaoCard)
                        .background(SaoAppColors.Panel)
                        .border(1.dp, SaoAppColors.Line, SaoCard)
                        .clickable { onOpen(d.url) }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) { Text(d.label.take(1), style = SaoTypography.panelTitle, color = Color.White) }
                    Spacer(Modifier.height(6.dp))
                    Text(d.label, style = SaoTypography.itemCaption, color = SaoAppColors.Text, maxLines = 1)
                }
            }
        }
    }
}
