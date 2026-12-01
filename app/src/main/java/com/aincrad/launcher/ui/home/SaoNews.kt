package com.aincrad.launcher.ui.home

import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

data class NewsItem(val title: String, val link: String, val source: String, val time: Long)

/** Kategori berita (Google News RSS: topik resmi, atau pencarian untuk kategori tanpa topik). */
private val NEWS_CATEGORIES = listOf(
    "Utama" to "",
    "Dunia" to "WORLD",
    "Nasional" to "NATION",
    "Bisnis" to "BUSINESS",
    "Teknologi" to "TECHNOLOGY",
    "Olahraga" to "SPORTS",
    "Hiburan" to "ENTERTAINMENT",
    "Sains" to "SCIENCE",
    "Kesehatan" to "HEALTH",
    "Pendidikan" to "q:pendidikan|education",
    "Game & Anime" to "q:game anime|video games anime",
)

/** Berita nyata dari RSS publik (Google News) — Indonesia atau internasional. */
object NewsRepo {
    private fun params(intl: Boolean) = if (intl) "hl=en-US&gl=US&ceid=US:en" else "hl=id&gl=ID&ceid=ID:id"

    fun urlFor(cat: String, intl: Boolean): String = when {
        cat.isBlank() -> "https://news.google.com/rss?${params(intl)}"
        cat.startsWith("q:") -> {
            val (id, en) = cat.removePrefix("q:").split("|")
            "https://news.google.com/rss/search?q=${URLEncoder.encode(if (intl) en else id, "UTF-8")}&${params(intl)}"
        }
        else -> "https://news.google.com/rss/headlines/section/topic/$cat?${params(intl)}"
    }

    fun load(url: String): List<NewsItem> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 SAOLauncherX")
        val out = ArrayList<NewsItem>()
        val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
        c.inputStream.use { input ->
            val p = Xml.newPullParser()
            p.setInput(input, null)
            var inItem = false
            var tag = ""
            var title = ""; var link = ""; var src = ""; var date = ""
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                when (p.eventType) {
                    XmlPullParser.START_TAG -> {
                        tag = p.name
                        if (tag == "item") { inItem = true; title = ""; link = ""; src = ""; date = "" }
                    }
                    XmlPullParser.TEXT -> if (inItem) when (tag) {
                        "title" -> title += p.text
                        "link" -> link += p.text
                        "source" -> src += p.text
                        "pubDate" -> date += p.text
                    }
                    XmlPullParser.END_TAG -> {
                        if (p.name == "item") {
                            inItem = false
                            val t = runCatching { dateFmt.parse(date.trim())?.time }.getOrNull() ?: 0L
                            // Judul Google News: "Judul - Sumber"
                            val clean = if (src.isNotBlank() && title.endsWith(" - $src")) title.removeSuffix(" - $src") else title
                            if (clean.isNotBlank() && link.isNotBlank()) out += NewsItem(clean.trim(), link.trim(), src.trim(), t)
                        }
                        tag = ""
                    }
                }
            }
        }
        c.disconnect()
        return out
    }
}

/** Panel berita SAO World (swipe kiri di layar utama). */
@Composable
fun SaoNewsScreen(fromLeft: Boolean = false, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    var intl by remember { mutableStateOf(false) }
    var cat by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<NewsItem>?>(null) }
    var error by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    BackHandler(onBack = onClose)
    LaunchedEffect(intl, cat, reload) {
        items = null; error = false
        val r = withContext(Dispatchers.IO) { runCatching { NewsRepo.load(NewsRepo.urlFor(NEWS_CATEGORIES[cat].second, intl)) } }
        r.onSuccess { items = it }.onFailure { error = true }
    }
    fun open(url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setClassName(ctx, "com.aincrad.launcher.apps.SaoBrowserActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.panelBackground)
            .pointerInput(Unit) {
                // Geser ke kanan untuk menutup
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onHorizontalDrag = { ch, d -> ch.consume(); dx += d },
                    // Tutup dengan swipe berlawanan arah saat membuka
                    onDragEnd = { if ((!fromLeft && dx > 120f) || (fromLeft && dx < -120f)) onClose() },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Newspaper, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("SAO WORLD NEWS", style = SaoTypography.panelTitle, color = colors.accent)
                Text("Berita nyata · ${if (intl) "Internasional" else "Indonesia"}", style = SaoTypography.itemCaption, color = colors.textSecondary)
            }
            Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang", tint = colors.textPrimary, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(50)).clickable { reload++ }.padding(6.dp))
            Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = colors.textPrimary, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClose).padding(6.dp))
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NewsChip("🇮🇩 DALAM NEGERI", !intl) { intl = false }
            NewsChip("🌐 LUAR NEGERI", intl) { intl = true }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NEWS_CATEGORIES.forEachIndexed { i, (n, _) -> NewsChip(n.uppercase(), cat == i) { cat = i } }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val list = items
            when {
                error -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Gagal memuat berita. Cek koneksi internet.", style = SaoTypography.itemTitle, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    NewsChip("COBA LAGI", true) { reload++ }
                }
                list == null -> CircularProgressIndicator(color = colors.accent, modifier = Modifier.align(Alignment.Center))
                else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.link }) { n ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.fieldBackground)
                                .border(1.dp, colors.separator, RoundedCornerShape(12.dp))
                                .clickable { open(n.link) }
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colors.accent))
                                Spacer(Modifier.width(6.dp))
                                Text(n.source.ifBlank { "Berita" }.uppercase(), style = SaoTypography.itemCaption, color = colors.accent, maxLines = 1, modifier = Modifier.weight(1f))
                                if (n.time > 0) Text(ago(n.time), style = SaoTypography.itemCaption, color = colors.textSecondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(n.title, style = SaoTypography.itemTitle, color = colors.textPrimary, maxLines = 3)
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

private fun ago(t: Long): String {
    val m = ((System.currentTimeMillis() - t) / 60000).coerceAtLeast(0)
    return when {
        m < 60 -> "$m mnt lalu"
        m < 60 * 24 -> "${m / 60} jam lalu"
        else -> "${m / 1440} hari lalu"
    }
}

@Composable
private fun NewsChip(text: String, active: Boolean, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Text(
        text, style = SaoTypography.chip,
        color = if (active) colors.textOnAccent else colors.textPrimary,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) colors.accent else colors.fieldBackground)
            .border(1.dp, if (active) colors.accent else colors.separator, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
