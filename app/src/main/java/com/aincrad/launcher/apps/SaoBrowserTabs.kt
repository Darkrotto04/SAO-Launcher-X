package com.aincrad.launcher.apps

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Parcel
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Warna grup tab (dipilih bergiliran). */
val TAB_GROUP_COLORS = listOf(0xFF4FC3F7, 0xFFFFB74D, 0xFF81C784, 0xFFE57373, 0xFFBA68C8, 0xFFFFD54F, 0xFF4DB6AC, 0xFFF06292)

/** Batas tab yang tampil langsung; sisanya (jarang dipakai) masuk bagian "Tab lama". */
const val TAB_ACTIVE_LIMIT = 8
private const val TAB_STALE_MS = 3L * 24 * 3600 * 1000

/**
 * Simpan & pulihkan tab biasa (bukan penyamaran) agar tetap terbuka setelah aplikasi ditutup:
 * daftar tab + grup di SharedPreferences, riwayat maju/mundur tiap tab (WebView.saveState) di berkas.
 */
class BrowserTabStore(private val ctx: Context) {
    private val p = ctx.getSharedPreferences("sao_browser_tabs", Context.MODE_PRIVATE)
    private val dir = File(ctx.filesDir, "tabstate").apply { mkdirs() }

    fun saveMeta(tabs: List<BrowserTab>, current: BrowserTab?) {
        val a = JSONArray()
        tabs.filter { !it.incognito }.forEach { t ->
            a.put(JSONObject().put("id", t.id).put("u", t.url).put("t", t.title).put("h", t.home)
                .put("d", t.desktop).put("g", t.group ?: "").put("gc", t.groupColor).put("lu", t.lastUsed))
        }
        p.edit().putString("tabs", a.toString()).putLong("cur", current?.id ?: -1L).apply()
    }

    /** Simpan riwayat WebView tiap tab (dipanggil saat aplikasi berhenti). */
    fun saveStates(tabs: List<BrowserTab>) {
        val keep = HashSet<String>()
        tabs.filter { !it.incognito }.forEach { t ->
            val w = t.webView
            if (w == null) { keep += "${t.id}.bin"; return@forEach } // belum dibuka sesi ini: simpan berkas lama
            val b = Bundle()
            if (runCatching { w.saveState(b) }.getOrNull() == null) return@forEach
            runCatching {
                val parcel = Parcel.obtain()
                b.writeToParcel(parcel, 0)
                File(dir, "${t.id}.bin").writeBytes(parcel.marshall())
                parcel.recycle()
                keep += "${t.id}.bin"
            }
        }
        dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    fun loadState(id: Long): Bundle? = runCatching {
        val f = File(dir, "$id.bin")
        if (!f.exists()) return null
        val bytes = f.readBytes()
        val parcel = Parcel.obtain()
        parcel.unmarshall(bytes, 0, bytes.size)
        parcel.setDataPosition(0)
        val b = Bundle.CREATOR.createFromParcel(parcel)
        parcel.recycle()
        b
    }.getOrNull()

    /** Tab tersimpan + id tab aktif terakhir. */
    fun load(): Pair<List<BrowserTab>, Long> {
        val list = runCatching {
            val a = JSONArray(p.getString("tabs", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                BrowserTab(o.getLong("id"), false).apply {
                    url = o.optString("u"); title = o.optString("t"); home = o.optBoolean("h", url.isBlank())
                    desktop = o.optBoolean("d"); group = o.optString("g").ifBlank { null }
                    groupColor = o.optLong("gc", TAB_GROUP_COLORS[0]); lastUsed = o.optLong("lu", System.currentTimeMillis())
                    restore = loadState(id)
                }
            }
        }.getOrDefault(emptyList())
        return list to p.getLong("cur", -1L)
    }
}

/** Tab "lama" = di luar 8 tab terakhir dipakai, atau tidak dibuka 3 hari (hanya bila tab sudah banyak). */
fun staleTabs(tabs: List<BrowserTab>, current: BrowserTab?): Set<BrowserTab> {
    val loose = tabs.filter { it.group == null && it !== current }
    if (tabs.size <= TAB_ACTIVE_LIMIT) return emptySet()
    val recent = loose.sortedByDescending { it.lastUsed }.take(TAB_ACTIVE_LIMIT - 1).toSet()
    val now = System.currentTimeMillis()
    return loose.filter { it !in recent || now - it.lastUsed > TAB_STALE_MS }.toSet()
}

/** Bilah tab grup di bawah halaman (seperti grup tab Chrome): pindah antar tab di grup yang sama + tab baru di grup. */
@Composable
fun GroupStrip(tabs: List<BrowserTab>, current: BrowserTab, onSelect: (BrowserTab) -> Unit, onNewInGroup: () -> Unit) {
    val g = current.group ?: return
    val members = tabs.filter { it.group == g }
    val col = Color(current.groupColor)
    Row(
        Modifier.fillMaxWidth().background(SaoAppColors.Bg1).padding(horizontal = 8.dp, vertical = 4.dp).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(col))
        Text(g, style = SaoTypography.chip, color = col)
        members.forEach { t ->
            val on = t === current
            Text(
                (if (t.home) "Tab baru" else t.title.ifBlank { Uri.parse(t.url).host.orEmpty() }).take(18),
                style = SaoTypography.itemCaption, color = if (on) Color(0xFF0B1424) else Color.White, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) col else Color.White.copy(alpha = 0.08f))
                    .border(1.dp, col.copy(alpha = 0.6f), RoundedCornerShape(50)).clickable { onSelect(t) }.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Text(
            "+", style = SaoTypography.chip, color = col,
            modifier = Modifier.clip(CircleShape).border(1.dp, col, CircleShape).clickable { onNewInGroup() }.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

/** Panel tab: grup tab, tab aktif, dan "Tab lama" yang disembunyikan bila tab sudah banyak. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabsOverview(
    tabs: List<BrowserTab>,
    current: BrowserTab,
    onSelect: (BrowserTab) -> Unit,
    onClose: (BrowserTab) -> Unit,
    onNew: (Boolean) -> Unit,
    onNewInGroup: (String, Long) -> Unit,
    onGroupChanged: () -> Unit,
) {
    val accent = SaoTheme.colors.accent
    // Tab biasa dan penyamaran dipisah: hanya satu jenis yang tampil, pindah lewat tombol di atas
    var privateMode by remember { mutableStateOf(current.incognito) }
    val allTabs = tabs
    @Suppress("NAME_SHADOWING") val tabs = allTabs.filter { it.incognito == privateMode }
    var showOld by remember { mutableStateOf(false) }
    var openGroup by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<BrowserTab?>(null) }
    var groupDialog by remember { mutableStateOf<BrowserTab?>(null) }
    val groups = tabs.filter { it.group != null }.groupBy { it.group!! }
    val stale = staleTabs(tabs, current)
    val loose = tabs.filter { it.group == null && it !in stale }

    @Composable
    fun TabCard(t: BrowserTab) {
        val on = t === current
        val gc = t.group?.let { Color(t.groupColor) }
        Column(
            Modifier.aspectRatio(0.8f).clip(SaoCard)
                .background(if (t.incognito) Color(0xFF2A2140) else SaoAppColors.Panel)
                .border(if (on) 2.dp else 1.dp, if (on) accent else gc ?: SaoAppColors.Line, SaoCard)
                .combinedClickable(onClick = { onSelect(t) }, onLongClick = { menuFor = t })
                .padding(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.incognito) Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = Color(0xFFB39DDB), modifier = Modifier.size(14.dp))
                if (gc != null) Box(Modifier.size(8.dp).clip(CircleShape).background(gc))
                Text(if (t.home) "Tab baru" else t.title.ifBlank { t.url }, style = SaoTypography.chip, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 4.dp))
                Icon(Icons.Filled.Close, contentDescription = "Tutup tab", tint = Color.White, modifier = Modifier.size(20.dp).clickable { onClose(t) })
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.05f)), contentAlignment = Alignment.Center) {
                Text(if (t.home) "BERANDA" else Uri.parse(t.url).host.orEmpty(), style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(if (privateMode) Color(0xFF1B1530) else SaoAppColors.Bg2).padding(12.dp)) {
        // Ikon pindah jenis tab seperti Chrome: kotak angka = tab biasa, kacamata = penyamaran
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            val nNormal = allTabs.count { !it.incognito }
            val nPrivate = allTabs.size - nNormal
            Box(
                Modifier.size(width = 64.dp, height = 40.dp).clip(RoundedCornerShape(50))
                    .background(if (!privateMode) accent.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { privateMode = false; openGroup = null },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(24.dp).border(2.dp, Color.White, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                    Text("$nNormal", style = SaoTypography.itemCaption, color = Color.White)
                }
            }
            Spacer(Modifier.width(14.dp))
            Box(
                Modifier.size(width = 64.dp, height = 40.dp).clip(RoundedCornerShape(50))
                    .background(if (privateMode) Color(0xFF7E57C2) else Color.Transparent)
                    .clickable { privateMode = true; openGroup = null },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.VisibilityOff, contentDescription = "Penyamaran", tint = Color.White, modifier = Modifier.size(24.dp))
                if (nPrivate > 0) Text("$nPrivate", style = SaoTypography.itemCaption, color = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 10.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(openGroup ?: "${tabs.size} TAB", style = SaoTypography.panelTitle, color = accent, modifier = Modifier.weight(1f).let { m -> if (openGroup != null) m.clickable { openGroup = null } else m })
            if (openGroup != null) {
                val g = openGroup!!
                SaoButton("+ TAB DI GRUP") { onNewInGroup(g, groups[g]?.firstOrNull()?.groupColor ?: TAB_GROUP_COLORS[0]) }
                Spacer(Modifier.width(6.dp))
                SaoButton("BUBARKAN", color = Color(0xFF546E7A)) { groups[g]?.forEach { it.group = null }; openGroup = null; onGroupChanged() }
            } else {
                if (privateMode) {
                    if (tabs.isNotEmpty()) {
                        SaoButton("TUTUP SEMUA", color = Color(0xFFE53935)) { tabs.toList().forEach { onClose(it) } }
                        Spacer(Modifier.width(6.dp))
                    }
                    SaoButton("+ TAB", color = Color(0xFF7E57C2)) { onNew(true) }
                } else SaoButton("+ TAB") { onNew(false) }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val og = openGroup
            if (og != null) {
                groups[og].orEmpty().forEach { t -> item(key = t.id) { TabCard(t) } }
            } else {
                // Grup tab: satu kartu berisi beberapa tab (ketuk untuk membuka isinya)
                groups.forEach { (name, members) ->
                    item(key = "g:$name") {
                        val col = Color(members.first().groupColor)
                        Column(
                            Modifier.aspectRatio(0.8f).clip(SaoCard).background(SaoAppColors.Panel)
                                .border(2.dp, col, SaoCard).clickable { openGroup = name }.padding(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                                Text(name, style = SaoTypography.chip, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 6.dp))
                                Text("${members.size}", style = SaoTypography.chip, color = col)
                            }
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                members.take(4).forEach { m ->
                                    Text(
                                        if (m.home) "Tab baru" else m.title.ifBlank { Uri.parse(m.url).host.orEmpty() },
                                        style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1,
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.05f)).padding(4.dp),
                                    )
                                }
                                if (members.size > 4) Text("+${members.size - 4}", style = SaoTypography.itemCaption, color = col)
                            }
                        }
                    }
                }
                loose.forEach { t -> item(key = t.id) { TabCard(t) } }
                if (stale.isNotEmpty()) {
                    item(key = "old", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            (if (showOld) "▾ " else "▸ ") + "Tab lama · ${stale.size} (jarang dibuka)",
                            style = SaoTypography.chip, color = SaoAppColors.Muted,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.05f))
                                .clickable { showOld = !showOld }.padding(10.dp),
                        )
                    }
                    if (showOld) stale.sortedByDescending { it.lastUsed }.forEach { t -> item(key = t.id) { TabCard(t) } }
                }
            }
        }
    }
    menuFor?.let { t ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(if (t.home) "Tab baru" else t.title.ifBlank { t.url }) },
            text = {
                Column {
                    if (!t.incognito) Text("Tambah ke grup…", modifier = Modifier.fillMaxWidth().clickable { menuFor = null; groupDialog = t }.padding(10.dp))
                    if (t.group != null) Text("Keluarkan dari grup", modifier = Modifier.fillMaxWidth().clickable { t.group = null; menuFor = null; onGroupChanged() }.padding(10.dp))
                    Text("Tutup tab", color = Color(0xFFE57373), modifier = Modifier.fillMaxWidth().clickable { menuFor = null; onClose(t) }.padding(10.dp))
                }
            },
            confirmButton = { TextButton(onClick = { menuFor = null }) { Text("BATAL") } },
        )
    }
    groupDialog?.let { t ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { groupDialog = null },
            title = { Text("Tambah ke grup") },
            text = {
                Column {
                    groups.keys.forEach { g ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                t.group = g; t.groupColor = groups[g]!!.first().groupColor; groupDialog = null; onGroupChanged()
                            }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(groups[g]!!.first().groupColor)))
                            Spacer(Modifier.width(8.dp))
                            Text(g)
                        }
                    }
                    OutlinedTextField(name, { name = it.take(24) }, singleLine = true, label = { Text("Grup baru") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        t.group = name.trim(); t.groupColor = TAB_GROUP_COLORS[groups.size % TAB_GROUP_COLORS.size]
                        groupDialog = null; onGroupChanged()
                    }
                }) { Text("BUAT GRUP") }
            },
            dismissButton = { TextButton(onClick = { groupDialog = null }) { Text("BATAL") } },
        )
    }
}
