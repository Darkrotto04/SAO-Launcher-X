package com.aincrad.launcher.ui.world

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Maksimal game di layar Other Worlds. */
const val OTHER_WORLDS_MAX = 15

/** Satu game/aplikasi di Other Worlds. */
class WorldGame(val pkg: String, val label: String, val icon: ImageBitmap?, val isGame: Boolean)

/** Daftar paket yang dipilih (urut), di SharedPreferences `sao_other_worlds`. */
object OtherWorldsStore {
    private const val PREFS = "sao_other_worlds"
    private const val KEY = "pkgs"

    /** null = belum pernah diatur (isi otomatis dari game yang terpasang). */
    fun load(ctx: Context): List<String>? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.contains(KEY)) return null
        return p.getString(KEY, "").orEmpty().split(',').filter { it.isNotBlank() }
    }

    fun save(ctx: Context, pkgs: List<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, pkgs.distinct().take(OTHER_WORLDS_MAX).joinToString(",")).apply()
    }

    private fun isGame(ai: ApplicationInfo): Boolean {
        @Suppress("DEPRECATION")
        if ((ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && ai.category == ApplicationInfo.CATEGORY_GAME
    }

    /** Semua aplikasi yang bisa dibuka (game di atas), tanpa SAO Launcher sendiri. */
    fun launchable(ctx: Context): List<WorldGame> {
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val infos = runCatching { pm.queryIntentActivities(main, 0) }.getOrDefault(emptyList())
        return infos.asSequence()
            .map { it.activityInfo.applicationInfo }
            .filter { it.packageName != ctx.packageName }
            .distinctBy { it.packageName }
            .map { ai ->
                val icon = runCatching { pm.getApplicationIcon(ai).toBitmap(144, 144).asImageBitmap() }.getOrNull()
                WorldGame(ai.packageName, pm.getApplicationLabel(ai).toString(), icon, isGame(ai))
            }
            .sortedWith(compareBy<WorldGame>({ !it.isGame }, { it.label.lowercase() }))
            .toList()
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }
}

/**
 * Layar login dengan dua halaman vertikal: SAO WORLD (atas) dan OTHER WORLDS (bawah).
 * Geser ke bawah untuk pindah satu layar penuh.
 */
@Composable
fun LoginPager(onPlaySound: (SaoSfx) -> Unit, onClose: () -> Unit, saoPage: @Composable () -> Unit) {
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = pager.currentPage == 1) { scope.launch { pager.animateScrollToPage(0) } }
    VerticalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
        Box(Modifier.fillMaxSize()) {
            if (page == 0) {
                saoPage()
                PageHint("OTHER WORLDS", down = true, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) {
                    onPlaySound(SaoSfx.CLICK); scope.launch { pager.animateScrollToPage(1) }
                }
            } else {
                OtherWorldsStage(onClose = onClose, onPlaySound = onPlaySound)
                PageHint("SAO WORLD", down = false, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()) {
                    onPlaySound(SaoSfx.CLICK); scope.launch { pager.animateScrollToPage(0) }
                }
            }
        }
    }
}

@Composable
private fun PageHint(label: String, down: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!down) Icon(Icons.Filled.KeyboardArrowUp, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
        Text(label, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
        if (down) Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
    }
}

@Composable
fun OtherWorldsStage(onClose: () -> Unit, onPlaySound: (SaoSfx) -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    val cardShape = RoundedCornerShape(14.dp)
    var all by remember { mutableStateOf<List<WorldGame>?>(null) }
    val chosen = remember { mutableStateListOf<String>() }
    var selected by remember { mutableStateOf(0) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { OtherWorldsStore.launchable(ctx) }
        val saved = OtherWorldsStore.load(ctx)
        val installed = list.map { it.pkg }.toSet()
        val start = saved?.filter { it in installed }
            ?: list.filter { it.isGame }.map { it.pkg }.take(OTHER_WORLDS_MAX).also { OtherWorldsStore.save(ctx, it) }
        chosen.clear(); chosen.addAll(start)
        all = list
    }
    val byPkg = remember(all) { all.orEmpty().associateBy { it.pkg } }
    val games = chosen.mapNotNull { byPkg[it] }
    if (selected > games.lastIndex) selected = maxOf(0, games.lastIndex)
    val current = games.getOrNull(selected)

    fun persist() = OtherWorldsStore.save(ctx, chosen.toList())
    fun start(g: WorldGame) {
        onPlaySound(SaoSfx.MENU_OPEN)
        if (!OtherWorldsStore.launch(ctx, g.pkg)) Toast.makeText(ctx, tr("Game tidak bisa dibuka"), Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
    ) {
        // Judul tetap di tempat; hanya kartu yang bergulir.
        Text("OTHER WORLDS", style = SaoTypography.hudClock, color = colors.accent)
        Text("PILIH GAME · maks 15 game", style = SaoTypography.hudDate, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (all == null) {
                    Text("Memuat game…", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.Center))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(games, key = { _, g -> g.pkg }) { i, g ->
                            val sel = i == selected
                            Box {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(cardShape)
                                        .background(if (sel) colors.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                        .border(if (sel) 2.dp else 1.dp, if (sel) colors.accent else Color.White.copy(alpha = 0.25f), cardShape)
                                        .clickable { onPlaySound(SaoSfx.CLICK); selected = i }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("GAME ${i + 1}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                                    Spacer(Modifier.height(6.dp))
                                    Box(
                                        Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                                            .border(2.dp, if (sel) colors.accent else Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (g.icon != null) Image(g.icon, contentDescription = null, modifier = Modifier.fillMaxSize())
                                        else Icon(Icons.Filled.SportsEsports, null, tint = Color.White, modifier = Modifier.size(36.dp))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(g.label.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (g.isGame) "Game" else "Aplikasi", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        if (sel) "MULAI ›" else "PILIH",
                                        style = SaoTypography.chip,
                                        color = if (sel) colors.textOnAccent else Color.White,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(50))
                                            .background(if (sel) colors.accent else Color.White.copy(alpha = 0.12f))
                                            .clickable { if (sel) start(g) else { onPlaySound(SaoSfx.CLICK); selected = i } }
                                            .padding(vertical = 6.dp),
                                    )
                                }
                                Box(Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                                    Icon(
                                        Icons.Filled.MoreVert, contentDescription = "Pengaturan game", tint = Color.White,
                                        modifier = Modifier.size(30.dp).clip(CircleShape).clickable { onPlaySound(SaoSfx.CLICK); menuFor = g.pkg }.padding(4.dp),
                                    )
                                    DropdownMenu(expanded = menuFor == g.pkg, onDismissRequest = { menuFor = null }) {
                                        if (i > 0) DropdownMenuItem(text = { Text("Geser ke kiri") }, onClick = {
                                            menuFor = null; chosen.removeAt(i); chosen.add(i - 1, g.pkg); persist(); if (sel) selected = i - 1
                                        })
                                        if (i < games.lastIndex) DropdownMenuItem(text = { Text("Geser ke kanan") }, onClick = {
                                            menuFor = null; chosen.removeAt(i); chosen.add(i + 1, g.pkg); persist(); if (sel) selected = i + 1
                                        })
                                        DropdownMenuItem(text = { Text("Info aplikasi") }, onClick = {
                                            menuFor = null
                                            runCatching {
                                                ctx.startActivity(
                                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + g.pkg))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            }
                                        })
                                        DropdownMenuItem(text = { Text("Hapus dari daftar", color = Color(0xFFE53935)) }, onClick = {
                                            menuFor = null; chosen.remove(g.pkg); persist()
                                        })
                                    }
                                }
                            }
                        }
                        if (games.size < OTHER_WORLDS_MAX) {
                            item(key = "add") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(cardShape)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), cardShape)
                                        .clickable { onPlaySound(SaoSfx.CLICK); picker = true }
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("GAME ${games.size + 1}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                                    Spacer(Modifier.weight(1f))
                                    Box(
                                        Modifier.size(56.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.25f)).border(2.dp, colors.accent, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                                    Spacer(Modifier.height(6.dp))
                                    Text("TAMBAH GAME", style = SaoTypography.chip, color = Color.White, textAlign = TextAlign.Center)
                                    Text("Ketuk untuk memilih game", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center)
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(20.dp))
            // Tombol kanan tetap diam saat kartu digulir.
            Column(
                Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(146.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.55f), colors.accent.copy(alpha = 0.1f))))
                        .border(2.dp, colors.accent, CircleShape)
                        .clickable {
                            if (current != null) start(current) else { onPlaySound(SaoSfx.CLICK); picker = true }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (current == null) com.aincrad.launcher.ui.i18n.ln("TAMBAH\nGAME", "ADD\nGAME") else "LOGIN", style = SaoTypography.dialogTitle, color = Color.White, textAlign = TextAlign.Center)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.1f))
                        .clickable { onPlaySound(SaoSfx.CLICK); onClose() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("KEMBALI KE LAUNCHER", style = SaoTypography.chip, color = Color.White)
                }
            }
        }
    }

    if (picker) {
        val pick = remember { mutableStateListOf<String>().apply { addAll(chosen) } }
        AlertDialog(
            onDismissRequest = { picker = false },
            title = { Text("Pilih game (maks 15)", style = SaoTypography.dialogTitle) },
            text = {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(all.orEmpty(), key = { it.pkg }) { g ->
                        val on = g.pkg in pick
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (on) pick.remove(g.pkg)
                                else if (pick.size < OTHER_WORLDS_MAX) pick.add(g.pkg)
                                else Toast.makeText(ctx, tr("Maksimal 15 game"), Toast.LENGTH_SHORT).show()
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (g.icon != null) Image(g.icon, null, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                            else Icon(Icons.Filled.SportsEsports, null, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(g.label, style = SaoTypography.dialogBody, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (g.isGame) Text("Game", style = SaoTypography.itemCaption, color = colors.accent)
                            }
                            Checkbox(checked = on, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = colors.accent))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // Urutan lama dipertahankan, game baru di belakang.
                    val next = chosen.filter { it in pick } + pick.filter { it !in chosen }
                    chosen.clear(); chosen.addAll(next); persist(); picker = false
                }) { Text("SIMPAN", color = colors.accent) }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text("BATAL") } },
        )
    }
}
