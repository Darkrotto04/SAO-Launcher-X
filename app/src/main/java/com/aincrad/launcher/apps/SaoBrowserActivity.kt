package com.aincrad.launcher.apps

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import org.json.JSONArray
import org.json.JSONObject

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

/** Mesin pencari yang bisa dipilih di Setelan. */
private val SEARCH_ENGINES = listOf(
    "Google" to "https://www.google.com/search?q=",
    "Bing" to "https://www.bing.com/search?q=",
    "DuckDuckGo" to "https://duckduckgo.com/?q=",
    "Yahoo" to "https://search.yahoo.com/search?p=",
    "Ecosia" to "https://www.ecosia.org/search?q=",
)

private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/** Halaman tersimpan (bookmark / riwayat). */
data class WebEntry(val title: String, val url: String, val time: Long = System.currentTimeMillis())

/** Setelan & data browser (SharedPreferences). */
class BrowserStore(ctx: Context) {
    private val p = ctx.getSharedPreferences("sao_browser", Context.MODE_PRIVATE)
    // Default Google; pilihan lama (mis. Ecosia) direset sekali ke Google lewat kunci baru "engine_v2"
    var engine by mutableIntStateOf(p.getInt("engine_v2", 0))
    var javascript by mutableStateOf(p.getBoolean("js", true))
    var blockPopups by mutableStateOf(p.getBoolean("popups", true))
    var textZoom by mutableIntStateOf(p.getInt("zoom", 100))
    var darkPages by mutableStateOf(p.getBoolean("dark", false))
    var saveHistory by mutableStateOf(p.getBoolean("history_on", true))
    var thirdPartyCookies by mutableStateOf(p.getBoolean("3pc", true))
    val bookmarks = mutableStateListOf<WebEntry>().apply { addAll(load("bookmarks")) }
    val history = mutableStateListOf<WebEntry>().apply { addAll(load("history")) }

    fun saveSettings() {
        p.edit().putInt("engine_v2", engine).putBoolean("js", javascript).putBoolean("popups", blockPopups)
            .putInt("zoom", textZoom).putBoolean("dark", darkPages).putBoolean("history_on", saveHistory)
            .putBoolean("3pc", thirdPartyCookies).apply()
    }

    private fun load(key: String): List<WebEntry> = runCatching {
        val a = JSONArray(p.getString(key, "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> WebEntry(o.optString("t"), o.optString("u"), o.optLong("d")) } }
    }.getOrDefault(emptyList())

    private fun store(key: String, list: List<WebEntry>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.title).put("u", it.url).put("d", it.time)) }
        p.edit().putString(key, a.toString()).apply()
    }

    fun toggleBookmark(title: String, url: String) {
        val i = bookmarks.indexOfFirst { it.url == url }
        if (i >= 0) bookmarks.removeAt(i) else bookmarks.add(0, WebEntry(title.ifBlank { url }, url))
        store("bookmarks", bookmarks)
    }

    fun removeBookmark(e: WebEntry) { bookmarks.remove(e); store("bookmarks", bookmarks) }

    fun addHistory(title: String, url: String) {
        if (!saveHistory || url.isBlank() || url == "about:blank") return
        history.removeAll { it.url == url }
        history.add(0, WebEntry(title.ifBlank { url }, url))
        while (history.size > 500) history.removeAt(history.lastIndex)
        store("history", history)
    }

    fun clearHistory() { history.clear(); store("history", history) }

    fun toUrl(input: String): String {
        val t = input.trim()
        if (t.isEmpty()) return ""
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("about:")) return t
        if (!t.contains(' ') && t.contains('.')) return "https://$t"
        return SEARCH_ENGINES[engine.coerceIn(0, SEARCH_ENGINES.lastIndex)].second + Uri.encode(t)
    }
}

/** Satu tab browser. */
class BrowserTab(val id: Long, val incognito: Boolean) {
    var webView: WebView? = null
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var progress by mutableIntStateOf(100)
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var home by mutableStateOf(true)
    var desktop by mutableStateOf(false)
    /** Nama grup tab (null = tidak di grup) dan warnanya. */
    var group by mutableStateOf<String?>(null)
    var groupColor by mutableStateOf(TAB_GROUP_COLORS[0])
    /** Terakhir dibuka (untuk menyembunyikan tab yang jarang dipakai). */
    var lastUsed by mutableStateOf(System.currentTimeMillis())
    /** Riwayat maju/mundur tersimpan dari sesi sebelumnya (dipakai sekali saat WebView dibuat). */
    var restore: android.os.Bundle? = null
}

/** Browser bergaya SAO: multi-tab, penyamaran, bookmark, riwayat, cari di halaman, situs desktop, setelan ala Chrome. */
class SaoBrowserActivity : SaoAppActivity() {

    private var pendingUrl by mutableStateOf<String?>(null)

    // ---------------- Penyamaran: profil WebView terpisah (cookie, login, cache, storage) yang dibuang tiap sesi
    private val multiProfile by lazy { runCatching { androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MULTI_PROFILE) }.getOrDefault(false) }
    private var incogProfile: String? = null
    private var warnedNoProfile = false

    /** Profil sesi penyamaran saat ini (dibuat baru bila belum ada). */
    private fun incogProfileName(): String? {
        if (!multiProfile) return null
        incogProfile?.let { return it }
        val n = "incog_" + System.currentTimeMillis()
        runCatching { androidx.webkit.ProfileStore.getInstance().getOrCreateProfile(n) }
        incogProfile = n
        return n
    }

    /** Hapus profil penyamaran setelah semua tab penyamaran ditutup (sesi berikutnya mulai bersih). */
    private fun endIncognitoSession() {
        val n = incogProfile ?: return
        incogProfile = null
        android.os.Handler(mainLooper).postDelayed({
            runCatching { androidx.webkit.ProfileStore.getInstance().deleteProfile(n) }
        }, 600)
    }

    /** Profil penyamaran sisa sesi lama (aplikasi ditutup paksa) dibuang saat start. */
    private fun purgeOldIncognito() {
        if (!multiProfile) return
        runCatching {
            val ps = androidx.webkit.ProfileStore.getInstance()
            ps.allProfileNames.filter { it.startsWith("incog_") }.forEach { runCatching { ps.deleteProfile(it) } }
        }
    }

    private fun cookieManagerFor(tab: BrowserTab): CookieManager {
        if (tab.incognito && multiProfile) incogProfile?.let { n ->
            runCatching { androidx.webkit.ProfileStore.getInstance().getProfile(n)?.cookieManager }.getOrNull()?.let { return it }
        }
        return CookieManager.getInstance()
    }

    // ---------------- Pengelola sandi (seperti Chrome: tawarkan simpan saat login, isi saat ada formulir login)
    private class PwOffer(val host: String, val user: String, val pass: String, val isNew: Boolean)
    private val vault by lazy { PasswordVault(this) }
    private var pwOffer by mutableStateOf<PwOffer?>(null)
    private var pwLoginHost by mutableStateOf<String?>(null)

    inner class PwBridge(private val tab: BrowserTab) {
        @android.webkit.JavascriptInterface
        fun onSubmit(u: String?, p: String?) {
            val pass = p ?: return
            if (pass.isEmpty() || pass.length > 200) return
            runOnUiThread {
                val host = Uri.parse(tab.webView?.url ?: tab.url).host ?: return@runOnUiThread
                if (!vault.offerSave || tab.incognito || host in vault.never) return@runOnUiThread
                val isNew = vault.kindOf(host, u.orEmpty(), pass) ?: return@runOnUiThread
                val cur = pwOffer
                if (cur != null && cur.host == host && cur.pass == pass) return@runOnUiThread
                pwOffer = PwOffer(host, u.orEmpty().take(200), pass, isNew)
            }
        }

        @android.webkit.JavascriptInterface
        fun hasLogin(b: Boolean) {
            runOnUiThread {
                val host = Uri.parse(tab.webView?.url ?: tab.url).host
                if (b && host != null && tab === currentRef) pwLoginHost = host
            }
        }
    }
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { pendingUrl = it }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettings(w: WebView, store: BrowserStore, tab: BrowserTab) {
        w.settings.apply {
            javaScriptEnabled = store.javascript
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = !store.blockPopups
            // Pop-up / target=_blank ditangani onCreateWindow → dibuka di tab baru di belakang, halaman asli tetap jalan
            setSupportMultipleWindows(true)
            textZoom = store.textZoom
            cacheMode = if (tab.incognito) android.webkit.WebSettings.LOAD_NO_CACHE else android.webkit.WebSettings.LOAD_DEFAULT
            userAgentString = if (tab.desktop) DESKTOP_UA else null
            if (Build.VERSION.SDK_INT >= 33) isAlgorithmicDarkeningAllowed = store.darkPages
        }
        cookieManagerFor(tab).setAcceptThirdPartyCookies(w, store.thirdPartyCookies && !tab.incognito)
    }

    private fun createWebView(ctx: Context, tab: BrowserTab, store: BrowserStore, onFullscreen: (View?) -> Unit): WebView =
        WebView(ctx).apply {
            // Tab penyamaran memakai profil sendiri: tidak berbagi cookie/akun/cache dengan tab biasa
            if (tab.incognito) {
                val prof = incogProfileName()
                if (prof != null) runCatching { androidx.webkit.WebViewCompat.setProfile(this, prof) }
                else if (!warnedNoProfile) {
                    warnedNoProfile = true
                    Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("WebView HP ini belum mendukung profil terpisah. Perbarui «Android System WebView» di Play Store agar penyamaran benar-benar terpisah."), Toast.LENGTH_LONG).show()
                }
                settings.saveFormData = false
            }
            applySettings(this, store, tab)
            addJavascriptInterface(PwBridge(tab), "SaoPw")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val u = request.url
                    if (u.scheme == "http" || u.scheme == "https" || u.scheme == "about") return false
                    // tel:, mailto:, intent://, market:// dibuka aplikasi lain
                    runCatching {
                        val i = if (u.scheme == "intent") Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, u)
                        startActivity(i)
                    }
                    return true
                }

                override fun onPageStarted(view: WebView, u: String, favicon: Bitmap?) {
                    tab.url = u
                    if (tab === currentRef) pwLoginHost = null
                }

                override fun onPageFinished(view: WebView, u: String) {
                    tab.url = u
                    tab.canBack = view.canGoBack()
                    tab.canForward = view.canGoForward()
                    if (!tab.incognito) store.addHistory(view.title.orEmpty(), u)
                    if (store.javascript) view.evaluateJavascript(PW_CAPTURE_JS, null)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean {
                    if (!isUserGesture && store.blockPopups) return false
                    return popupHandler?.invoke(tab, resultMsg) ?: false
                }
                override fun onProgressChanged(view: WebView, newProgress: Int) { tab.progress = newProgress }
                override fun onReceivedTitle(view: WebView, t: String?) { tab.title = t.orEmpty() }
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) { onFullscreen(view) }
                override fun onHideCustomView() { onFullscreen(null) }
                override fun onShowFileChooser(webView: WebView?, cb: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = cb
                    pickFiles?.invoke()
                    return true
                }
            }
            setDownloadListener { dUrl, ua, disposition, mime, _ ->
                runCatching {
                    val name = URLUtil.guessFileName(dUrl, disposition, mime)
                    val req = DownloadManager.Request(Uri.parse(dUrl))
                        .setMimeType(mime)
                        .addRequestHeader("User-Agent", ua)
                        .addRequestHeader("Cookie", cookieManagerFor(tab).getCookie(dUrl) ?: "")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                    getSystemService(DownloadManager::class.java).enqueue(req)
                    Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Mengunduh $name"), Toast.LENGTH_SHORT).show()
                }
            }
        }

    private var pickFiles: (() -> Unit)? = null
    /** Membuat tab latar untuk jendela pop-up; diisi di AppContent. */
    private var popupHandler: ((BrowserTab, android.os.Message) -> Boolean)? = null
    private var tabsRef: List<BrowserTab> = emptyList()
    private var currentRef: BrowserTab? = null
    private val tabStore by lazy { BrowserTabStore(this) }

    /** Aplikasi ditutup / ke latar: simpan tab + riwayat tiap tab. */
    override fun onStop() {
        runCatching { tabStore.saveMeta(tabsRef, currentRef); tabStore.saveStates(tabsRef) }
        super.onStop()
    }

    @Composable
    override fun AppContent() {
        val accent = SaoTheme.colors.accent
        val ctx = this
        val store = remember { BrowserStore(ctx).also { BrowserProxy.apply(ctx); purgeOldIncognito() } }
        // Tab dari sesi sebelumnya tetap terbuka (kecuali penyamaran); tautan dari luar dibuka di tab baru
        val restored = remember { tabStore.load() }
        val tabs = remember {
            mutableStateListOf<BrowserTab>().apply {
                addAll(restored.first)
                val link = intent?.dataString?.takeIf { it.isNotBlank() }
                if (isEmpty() || link != null) add(BrowserTab(System.nanoTime(), false).apply { link?.let { home = false; url = it } })
            }
        }
        var current by remember {
            val link = intent?.dataString?.takeIf { it.isNotBlank() }
            mutableIntStateOf(if (link != null) tabs.lastIndex else tabs.indexOfFirst { it.id == restored.second }.coerceAtLeast(0))
        }
        var address by remember { mutableStateOf("") }
        var editing by remember { mutableStateOf(false) }
        var panel by remember { mutableStateOf<String?>(null) } // tabs, bookmarks, history, settings
        var menu by remember { mutableStateOf(false) }
        var finding by remember { mutableStateOf(false) }
        var findQuery by remember { mutableStateOf("") }
        var findInfo by remember { mutableStateOf("") }
        var fullscreen by remember { mutableStateOf<View?>(null) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            fileCallback?.onReceiveValue(uris.toTypedArray())
            fileCallback = null
        }
        pickFiles = { picker.launch("*/*") }

        fun newTab(incognito: Boolean, url: String? = null, group: String? = null, groupColor: Long = TAB_GROUP_COLORS[0]) {
            val t = BrowserTab(System.nanoTime(), incognito)
            if (group != null && !incognito) { t.group = group; t.groupColor = groupColor }
            // Tab grup diletakkan setelah anggota grup terakhir
            val at = if (group != null) (tabs.indexOfLast { it.group == group } + 1).takeIf { it > 0 } ?: tabs.size else tabs.size
            tabs.add(at, t)
            current = at
            if (!url.isNullOrBlank()) { t.home = false; t.url = url }
            panel = null
        }
        val tab = tabs[current.coerceIn(0, tabs.lastIndex)]
        tabsRef = tabs
        currentRef = tab
        var popupTab by remember { mutableStateOf<BrowserTab?>(null) }
        popupHandler = { opener, msg ->
            val t = BrowserTab(System.nanoTime(), opener.incognito)
            if (!opener.incognito && opener.group != null) { t.group = opener.group; t.groupColor = opener.groupColor }
            t.home = false
            val w = createWebView(ctx, t, store) { v -> fullscreen = v }
            t.webView = w
            val at = (tabs.indexOf(opener) + 1).coerceIn(0, tabs.size)
            tabs.add(at, t)
            if (at <= current) current++
            (msg.obj as WebView.WebViewTransport).webView = w
            msg.sendToTarget()
            popupTab = t
            true
        }
        LaunchedEffect(popupTab) { if (popupTab != null) { kotlinx.coroutines.delay(4000); popupTab = null } }
        LaunchedEffect(tab) { tab.lastUsed = System.currentTimeMillis() }
        // Simpan daftar tab setiap kali berubah (jumlah, alamat, grup, tab aktif)
        LaunchedEffect(Unit) {
            androidx.compose.runtime.snapshotFlow { tabs.map { Triple(it.url, it.group, it.home) } to current }
                .collect { tabStore.saveMeta(tabs, tabs.getOrNull(current)) }
        }
        var linkMenu by remember { mutableStateOf<String?>(null) }

        fun open(target: String) {
            val u = store.toUrl(target)
            if (u.isBlank()) return
            tab.home = false
            editing = false
            panel = null
            tab.url = u
            tab.webView?.loadUrl(u)
        }
        fun closeTab(t: BrowserTab) {
            t.webView?.let { w -> (w.parent as? ViewGroup)?.removeView(w); w.destroy() }
            t.webView = null
            val i = tabs.indexOf(t)
            tabs.remove(t)
            if (t.incognito && tabs.none { it.incognito }) endIncognitoSession()
            if (tabs.isEmpty()) newTab(false) else current = (if (i <= current) current - 1 else current).coerceIn(0, tabs.lastIndex)
        }
        LaunchedEffect(pendingUrl) { pendingUrl?.let { p -> pendingUrl = null; newTab(false, p) } }

        BackHandler {
            val w = tab.webView
            when {
                fullscreen != null -> fullscreen = null
                finding -> { finding = false; w?.clearMatches() }
                panel != null -> panel = null
                editing -> editing = false
                !tab.home && w != null && w.canGoBack() -> w.goBack()
                !tab.home -> tab.home = true
                tabs.size > 1 -> closeTab(tab)
                else -> finish()
            }
        }

        val bar = if (tab.incognito) Color(0xFF2A2140) else Color.Transparent
        var navOpen by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxSize()) {
            // Bilah atas
            Row(
                Modifier.fillMaxWidth().background(bar).statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (tab.incognito) Icon(Icons.Filled.VisibilityOff, contentDescription = "Penyamaran", tint = Color(0xFFB39DDB), modifier = Modifier.size(26.dp))
                else HexBadge(Icons.Filled.Language, accent, 34.dp)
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
                    if (!editing && tab.url.startsWith("https://") && !tab.home) {
                        Icon(Icons.Filled.Lock, contentDescription = "Aman", tint = SaoAppColors.Green, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    BasicTextField(
                        value = if (editing) address else if (tab.home) "" else tab.title.ifBlank { tab.url },
                        onValueChange = { address = it; editing = true },
                        singleLine = true,
                        textStyle = SaoTypography.field.copy(color = SaoAppColors.Text),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { open(address) }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if ((editing && address.isEmpty()) || (!editing && tab.home)) {
                                    Text(if (tab.incognito) "Cari secara pribadi" else "Cari ${SEARCH_ENGINES[store.engine].first} atau ketik alamat", style = SaoTypography.field, color = SaoAppColors.Muted)
                                }
                                inner()
                            }
                        },
                    )
                    if (editing && address.isNotEmpty()) {
                        Icon(Icons.Filled.Close, contentDescription = "Hapus", tint = SaoAppColors.Muted, modifier = Modifier.size(18.dp).clickable { address = "" })
                    } else if (!tab.home) {
                        val marked = store.bookmarks.any { it.url == tab.url }
                        // Muat ulang / hentikan (seperti Chrome)
                        val loading = tab.progress in 0..99
                        Icon(
                            if (loading) Icons.Filled.Close else Icons.Filled.Refresh, contentDescription = if (loading) "Hentikan" else "Muat ulang",
                            tint = SaoAppColors.Muted,
                            modifier = Modifier.size(20.dp).clickable { tab.webView?.let { if (loading) it.stopLoading() else it.reload() } },
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            if (marked) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = "Bookmark",
                            tint = if (marked) Color(0xFFFFD54F) else SaoAppColors.Muted,
                            modifier = Modifier.size(20.dp).clickable { store.toggleBookmark(tab.title, tab.url) },
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                // Penghitung tab ala Chrome
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).border(2.dp, Color.White, RoundedCornerShape(8.dp)).clickable { panel = if (panel == "tabs") null else "tabs" },
                    contentAlignment = Alignment.Center,
                ) { Text("${tabs.count { it.incognito == tab.incognito }}", style = SaoTypography.chip, color = Color.White) }
                Box {
                    SaoRoundButton(Icons.Filled.MoreVert, "Menu", size = 38.dp) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuItem("Tab baru", { menu = false }) { newTab(false) }
                        MenuItem("Tab penyamaran baru", { menu = false }) { newTab(true) }
                        if (tab.group != null) MenuItem("Tab baru di grup ini", { menu = false }) { newTab(false, group = tab.group, groupColor = tab.groupColor) }
                        MenuItem("Bookmark", { menu = false }) { panel = "bookmarks" }
                        MenuItem("Riwayat", { menu = false }) { panel = "history" }
                        MenuItem("Pengelola sandi", { menu = false }) { pwAuthenticate(this@SaoBrowserActivity, "Buka pengelola sandi") { panel = "passwords" } }
                        MenuItem("Download", { menu = false }) { runCatching { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) } }
                        MenuItem("Cari di halaman", { menu = false }) { finding = true; findQuery = "" }
                        MenuItem(if (tab.desktop) "✓ Situs desktop" else "Situs desktop", { menu = false }) {
                            tab.desktop = !tab.desktop
                            tab.webView?.let { applySettings(it, store, tab); it.reload() }
                        }
                        MenuItem("Bagikan", { menu = false }) {
                            if (tab.url.isNotBlank()) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tab.url), "Bagikan"))
                        }
                        MenuItem("Salin tautan", { menu = false }) {
                            val cm = getSystemService(android.content.ClipboardManager::class.java)
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("url", tab.url))
                            Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Tautan disalin"), Toast.LENGTH_SHORT).show()
                        }
                        MenuItem("Buka di aplikasi lain", { menu = false }) { runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(tab.url)), "Buka dengan")) } }
                        MenuItem("🛡 VPN & Privasi", { menu = false }) { panel = "vpn" }
                        MenuItem("Setelan", { menu = false }) { panel = "settings" }
                    }
                }
            }
            if (finding) {
                Row(Modifier.fillMaxWidth().background(SaoAppColors.Bg1).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        findQuery, { q -> findQuery = q; tab.webView?.findAllAsync(q) },
                        singleLine = true, textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 12.dp, vertical = 8.dp),
                        decorationBox = { inner -> Box { if (findQuery.isEmpty()) Text("Cari di halaman", style = SaoTypography.field, color = SaoAppColors.Muted); inner() } },
                    )
                    Text(findInfo, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(horizontal = 6.dp))
                    Text("▲", color = Color.White, modifier = Modifier.clickable { tab.webView?.findNext(false) }.padding(8.dp))
                    Text("▼", color = Color.White, modifier = Modifier.clickable { tab.webView?.findNext(true) }.padding(8.dp))
                    Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.clickable { finding = false; tab.webView?.clearMatches() }.padding(6.dp))
                }
            }
            // Progres memuat
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.05f))) {
                if (tab.progress in 1..99 && !tab.home) Box(Modifier.fillMaxWidth(tab.progress / 100f).height(2.dp).background(accent))
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                key(tab.id) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { c ->
                            val w = tab.webView ?: createWebView(c, tab, store) { v -> fullscreen = v }.also { nw ->
                                tab.webView = nw
                                // Pulihkan riwayat maju/mundur dari sesi sebelumnya, atau muat alamat terakhir
                                val st = tab.restore
                                tab.restore = null
                                if (st == null || runCatching { nw.restoreState(st) }.getOrNull() == null) {
                                    if (tab.url.isNotBlank()) nw.loadUrl(tab.url)
                                }
                                // Tahan tautan: buka di tab baru / di grup
                                nw.setOnLongClickListener { v ->
                                    val r = (v as WebView).hitTestResult
                                    if (r.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || r.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                                        r.extra?.let { linkMenu = it }; r.extra != null
                                    } else false
                                }
                            }
                            w.setFindListener { active, count, _ -> findInfo = if (count == 0) "0/0" else "${active + 1}/$count" }
                            (w.parent as? ViewGroup)?.removeView(w)
                            // Tarik ke bawah di atas halaman = muat ulang
                            androidx.swiperefreshlayout.widget.SwipeRefreshLayout(c).apply {
                                addView(w, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                                setColorSchemeColors(android.graphics.Color.rgb(100, 200, 255))
                                setProgressBackgroundColorSchemeColor(android.graphics.Color.rgb(16, 26, 42))
                                setOnChildScrollUpCallback { _, _ -> w.scrollY > 0 }
                                setOnRefreshListener { w.reload() }
                            }
                        },
                        update = { srl -> if (tab.progress >= 100) srl.isRefreshing = false },
                        onRelease = { fl -> fl.removeAllViews() },
                    )
                }
                if (tab.home) SpeedDialHome(accent, tab.incognito, store.bookmarks.take(8)) { open(it) }
                when (panel) {
                    "tabs" -> TabsOverview(
                        tabs, tab,
                        onSelect = { t -> current = tabs.indexOf(t).coerceAtLeast(0); panel = null },
                        onClose = { closeTab(it) },
                        onNew = { newTab(it) },
                        onNewInGroup = { g, c -> newTab(false, group = g, groupColor = c) },
                        onGroupChanged = { tabStore.saveMeta(tabs, tab) },
                    )
                    "bookmarks" -> EntryPanel("BOOKMARK", store.bookmarks, "Belum ada bookmark. Ketuk ☆ di bilah alamat.", { open(it.url) }, { store.removeBookmark(it) }, null)
                    "history" -> EntryPanel("RIWAYAT", store.history, "Riwayat kosong.", { open(it.url) }, null) { store.clearHistory() }
                    "vpn" -> BrowserVpnPanel()
                    "passwords" -> PasswordPanel(vault, this@SaoBrowserActivity)
                    "settings" -> SettingsPanel(store) {
                        tabs.forEach { t -> t.webView?.let { applySettings(it, store, t) } }
                    }
                }
            }

            // Grup tab: pindah cepat antar tab dalam grup yang sama
            if (tab.group != null && panel == null) GroupStrip(tabs, tab, { t -> current = tabs.indexOf(t).coerceAtLeast(0) }) {
                newTab(false, group = tab.group, groupColor = tab.groupColor)
            }
        }
            // Navigasi bawah terlipat jadi satu tombol bulat di kanan bawah (layar jelajah tidak terpotong)
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .saoBottom()
                    .padding(end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navOpen) {
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowBack, "Mundur", tint = if (tab.canBack) Color.White else SaoAppColors.Muted) {
                    tab.webView?.let { if (it.canGoBack()) { tab.home = false; it.goBack() } }
                }
                SaoRoundButton(Icons.AutoMirrored.Filled.ArrowForward, "Maju", tint = if (tab.canForward) Color.White else SaoAppColors.Muted) {
                    tab.webView?.let { if (it.canGoForward()) { tab.home = false; it.goForward() } }
                }
                SaoRoundButton(Icons.Filled.Home, "Beranda", active = tab.home) { tab.home = true; panel = null; editing = false }
                SaoRoundButton(Icons.Filled.Refresh, "Muat ulang") { if (!tab.home) tab.webView?.reload() }
                SaoRoundButton(if (store.bookmarks.any { it.url == tab.url }) Icons.Filled.Star else Icons.Filled.StarBorder, "Bookmark") { panel = "bookmarks" }
                }
                // Isi sandi tersimpan untuk formulir login di halaman ini
                val loginHost = pwLoginHost
                val matches = if (panel == null && !tab.incognito && vault.autoFill && loginHost != null && Uri.parse(tab.url).host == loginHost) vault.forSite(loginHost) else emptyList()
                if (matches.isNotEmpty() && !navOpen) Box {
                    var pick by remember { mutableStateOf(false) }
                    Text(
                        "🔑 " + com.aincrad.launcher.ui.i18n.tr("Isi sandi"), style = SaoTypography.chip, color = Color(0xFF0B1424),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(accent).clickable {
                            if (matches.size == 1) tab.webView?.evaluateJavascript(pwFillJs(matches[0].user, matches[0].pass), null) else pick = true
                        }.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                    DropdownMenu(expanded = pick, onDismissRequest = { pick = false }) {
                        matches.forEach { m ->
                            DropdownMenuItem(text = { Text(m.user.ifBlank { m.host }) }, onClick = { pick = false; tab.webView?.evaluateJavascript(pwFillJs(m.user, m.pass), null) })
                        }
                    }
                }
                SaoRoundButton(if (navOpen) Icons.Filled.Close else Icons.Filled.MoreHoriz, if (navOpen) "Lipat navigasi" else "Navigasi", active = navOpen, size = 46.dp) { navOpen = !navOpen }
            }
        }

        popupTab?.let { pt ->
            Box(Modifier.fillMaxSize().padding(bottom = 90.dp), contentAlignment = Alignment.BottomCenter) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0xE6101A2A)).border(1.dp, SaoTheme.colors.accent, RoundedCornerShape(50)).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pop-up dibuka di tab baru", style = SaoTypography.itemCaption, color = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text("LIHAT", style = SaoTypography.chip, color = SaoTheme.colors.accent,
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { current = tabs.indexOf(pt).coerceAtLeast(0); popupTab = null; panel = null }.padding(horizontal = 10.dp, vertical = 6.dp))
                    Text("TUTUP TAB", style = SaoTypography.chip, color = Color(0xFFEF9A9A),
                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { popupTab = null; if (pt in tabs) closeTab(pt) }.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }

        pwOffer?.let { o ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pwOffer = null },
                title = { Text(if (o.isNew) "Simpan sandi?" else "Perbarui sandi?") },
                text = {
                    Column {
                        Text(o.host, style = SaoTypography.chip)
                        Text(o.user.ifBlank { "(tanpa nama pengguna)" }, style = SaoTypography.itemCaption)
                        Text("•".repeat(o.pass.length.coerceAtMost(12)), style = SaoTypography.itemCaption)
                        Text("Disimpan terenkripsi di HP ini. Dibuka dengan kunci layar.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { vault.put(PwEntry(o.host, o.user, o.pass)); pwOffer = null }) { Text(if (o.isNew) "SIMPAN" else "PERBARUI") } },
                dismissButton = {
                    Row {
                        androidx.compose.material3.TextButton(onClick = { vault.never.add(o.host); vault.saveSettings(); pwOffer = null }) { Text("JANGAN UNTUK SITUS INI") }
                        androidx.compose.material3.TextButton(onClick = { pwOffer = null }) { Text("NANTI") }
                    }
                },
            )
        }

        linkMenu?.let { link ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { linkMenu = null },
                title = { Text(link, maxLines = 2) },
                text = {
                    Column {
                        Text("Buka di tab baru", modifier = Modifier.fillMaxWidth().clickable { linkMenu = null; newTab(tab.incognito, link) }.padding(10.dp))
                        Text(
                            if (tab.group != null) "Buka di tab baru dalam grup \"${tab.group}\"" else "Buka di grup baru bersama tab ini",
                            modifier = Modifier.fillMaxWidth().clickable {
                                linkMenu = null
                                if (tab.group == null && !tab.incognito) {
                                    tab.group = (Uri.parse(tab.url).host ?: "Grup").removePrefix("www.")
                                    tab.groupColor = TAB_GROUP_COLORS[tabs.mapNotNull { it.group }.distinct().size % TAB_GROUP_COLORS.size]
                                }
                                newTab(tab.incognito, link, group = tab.group, groupColor = tab.groupColor)
                            }.padding(10.dp),
                        )
                        Text("Salin tautan", modifier = Modifier.fillMaxWidth().clickable {
                            linkMenu = null
                            getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("url", link))
                        }.padding(10.dp))
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { linkMenu = null }) { Text("BATAL") } },
            )
        }
        // Video layar penuh
        fullscreen?.let { v ->
            AndroidView(
                factory = { c -> (v.parent as? ViewGroup)?.removeView(v); FrameLayout(c).apply { setBackgroundColor(android.graphics.Color.BLACK); addView(v) } },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        super.onDestroy()
    }
}

@Composable
private fun SpeedDialHome(accent: Color, incognito: Boolean, bookmarks: List<WebEntry>, onOpen: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(if (incognito) Color(0xFF1B1530) else SaoAppColors.Bg2)
            .padding(16.dp),
    ) {
        if (incognito) {
            Text("PENYAMARAN", style = SaoTypography.hudClock, color = Color(0xFFB39DDB))
            Text("Riwayat & cache tab ini tidak disimpan. Unduhan dan bookmark tetap tersimpan.", style = SaoTypography.hudDate, color = SaoAppColors.Muted)
        } else {
            Text("SAO BROWSER", style = SaoTypography.hudClock, color = accent)
            Text("LINK START · jelajahi dunia nyata", style = SaoTypography.hudDate, color = SaoAppColors.Muted)
        }
        Spacer(Modifier.height(16.dp))
        val dials = (bookmarks.map { SpeedDial(it.title, it.url) } + SPEED_DIALS).distinctBy { it.url }.take(12)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(dials) { d ->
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
                    ) { Text(d.label.take(1).uppercase(), style = SaoTypography.panelTitle, color = Color.White) }
                    Spacer(Modifier.height(6.dp))
                    Text(d.label, style = SaoTypography.itemCaption, color = SaoAppColors.Text, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EntryPanel(title: String, list: List<WebEntry>, empty: String, onOpen: (WebEntry) -> Unit, onRemove: ((WebEntry) -> Unit)?, onClear: (() -> Unit)?) {
    val accent = SaoTheme.colors.accent
    val fmt = remember { java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("id")) }
    Column(Modifier.fillMaxSize().background(SaoAppColors.Bg2).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = SaoTypography.panelTitle, color = accent, modifier = Modifier.weight(1f))
            if (onClear != null && list.isNotEmpty()) SaoButton("HAPUS SEMUA", color = Color(0xFFE53935), onClick = onClear)
        }
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty()) Text(empty, style = SaoTypography.itemTitle, color = SaoAppColors.Muted)
        LazyColumn {
            items(list, key = { it.url + it.time }) { e ->
                Row(
                    Modifier.fillMaxWidth().clip(SaoCard).clickable { onOpen(e) }.padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                        Text(e.title.take(1).uppercase(), style = SaoTypography.chip, color = Color.White)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = SaoTypography.chip, color = SaoAppColors.Text, maxLines = 1)
                        Text(Uri.parse(e.url).host.orEmpty() + " · " + fmt.format(java.util.Date(e.time)), style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
                    }
                    if (onRemove != null) Icon(Icons.Filled.Close, contentDescription = "Hapus", tint = SaoAppColors.Muted, modifier = Modifier.size(20.dp).clickable { onRemove(e) })
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(store: BrowserStore, onApply: () -> Unit) {
    val accent = SaoTheme.colors.accent
    val ctx = androidx.compose.ui.platform.LocalContext.current
    fun changed() { store.saveSettings(); onApply() }
    Column(Modifier.fillMaxSize().background(SaoAppColors.Bg2).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("SETELAN BROWSER", style = SaoTypography.panelTitle, color = accent)
        Label("Mesin pencari")
        SEARCH_ENGINES.forEachIndexed { i, (n, _) ->
            ToggleRow(n, null, store.engine == i, radio = true) { store.engine = i; changed() }
        }
        Label("Privasi & keamanan")
        ToggleRow("Simpan riwayat", "Halaman yang dibuka dicatat di Riwayat.", store.saveHistory) { store.saveHistory = it; changed() }
        ToggleRow("Blokir pop-up", "Situs tidak bisa membuka jendela otomatis.", store.blockPopups) { store.blockPopups = it; changed() }
        ToggleRow("Cookie pihak ketiga", "Matikan untuk mengurangi pelacakan iklan.", store.thirdPartyCookies) { store.thirdPartyCookies = it; changed() }
        Label("Setelan situs")
        ToggleRow("JavaScript", "Dibutuhkan kebanyakan situs modern.", store.javascript) { store.javascript = it; changed() }
        if (Build.VERSION.SDK_INT >= 33) ToggleRow("Mode gelap halaman", "Gelapkan situs yang tidak punya tema gelap.", store.darkPages) { store.darkPages = it; changed() }
        Label("Aksesibilitas")
        var zoom by remember { mutableFloatStateOf(store.textZoom.toFloat()) }
        Text("Ukuran teks: ${zoom.toInt()}%", style = SaoTypography.chip, color = SaoAppColors.Text)
        Slider(
            value = zoom, onValueChange = { zoom = it }, valueRange = 50f..200f, steps = 14,
            onValueChangeFinished = { store.textZoom = zoom.toInt(); changed() },
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = SaoAppColors.Line),
        )
        Label("Hapus data penjelajahan")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SaoButton("RIWAYAT", Modifier.weight(1f), color = Color(0xFFE53935)) { store.clearHistory(); Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Riwayat dihapus"), Toast.LENGTH_SHORT).show() }
            SaoButton("CACHE", Modifier.weight(1f), color = Color(0xFFE53935)) {
                WebView(ctx).apply { clearCache(true); destroy() }
                Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Cache dihapus"), Toast.LENGTH_SHORT).show()
            }
            SaoButton("COOKIE & DATA", Modifier.weight(1f), color = Color(0xFFE53935)) {
                CookieManager.getInstance().removeAllCookies(null)
                WebStorage.getInstance().deleteAllData()
                Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Cookie & data situs dihapus"), Toast.LENGTH_SHORT).show()
            }
        }
        Label("Default")
        SaoButton("JADIKAN BROWSER DEFAULT", Modifier.fillMaxWidth()) {
            runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
        }
        Text("SAO Browser memakai mesin Android System WebView (Chromium). Perbarui lewat Play Store untuk keamanan terbaru.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
    }
}

@Composable
private fun Label(t: String) {
    Text(t.uppercase(), style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun ToggleRow(title: String, sub: String?, on: Boolean, radio: Boolean = false, onChange: (Boolean) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(
        Modifier.fillMaxWidth().clip(SaoCard).background(SaoAppColors.Panel).clickable { onChange(!on) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = SaoTypography.chip, color = SaoAppColors.Text)
            if (sub != null) Text(sub, style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
        }
        Box(
            Modifier.size(22.dp).clip(RoundedCornerShape(if (radio) 50 else 6)).border(2.dp, if (on) accent else SaoAppColors.Line, RoundedCornerShape(if (radio) 50 else 6))
                .background(if (on) accent else Color.Transparent),
        )
    }
}

@Composable
private fun MenuItem(text: String, dismiss: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, onClick = { dismiss(); action() })
}
