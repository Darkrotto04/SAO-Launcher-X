package com.aincrad.launcher.apps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.Telephony
import android.text.format.DateUtils
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar

// ---------------------------------------------------------------------------
// Filter spam (pengganti filter spam Xiaomi saat SAO Pesan jadi default)
// ---------------------------------------------------------------------------

/**
 * Filter spam SAO: daftar blokir sistem (sama dengan Telepon/Pesan Xiaomi), tanda manual pengguna,
 * dan deteksi otomatis (pinjol, judi online, undian palsu, tautan mencurigakan dari nomor tak dikenal).
 * Kontak tersimpan dan SMS berisi OTP tidak pernah dianggap spam.
 */
object SmsSpam {
    private const val PREFS = "sao_sms_spam"
    private const val SPAM = "spam_senders"
    private const val SAFE = "safe_senders"

    /** Kata kunci berbobot (bahasa Indonesia & Inggris). */
    private val keywords = listOf(
        "pinjol", "pinjaman online", "dana cair", "cair cepat", "tanpa jaminan", "limit pinjaman", "bunga rendah",
        "slot gacor", "gacor", "maxwin", "judi", "togel", "toto", "deposit", "depo ", "bonus new member", "jackpot", "scatter",
        "selamat anda", "anda menang", "pemenang", "undian", "hadiah", "cek pemenang", "klaim hadiah",
        "pulsa gratis", "kuota gratis", "mama minta pulsa", "transfer ke rek", "kirim pulsa",
        "investasi", "profit", "trading", "kerja online", "gaji harian", "loker", "part time",
        "you have won", "claim your", "free gift", "loan", "casino", "betting",
    )
    private val link = Regex("(?i)(https?://|bit\\.ly|s\\.id|wa\\.me|t\\.me|tinyurl|linktr|cutt\\.ly|\\b[a-z0-9-]+\\.(xyz|top|vip|site|online|club|link|icu)\\b)")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(addr: String) = addr.filter { it.isLetterOrDigit() }.lowercase().let { if (it.all(Char::isDigit)) it.takeLast(9) else it }

    fun markSpam(ctx: Context, addr: String, spam: Boolean) {
        val p = prefs(ctx)
        val k = key(addr)
        val s = p.getStringSet(SPAM, emptySet())!!.toMutableSet()
        val ok = p.getStringSet(SAFE, emptySet())!!.toMutableSet()
        if (spam) { s += k; ok -= k } else { s -= k; ok += k }
        p.edit().putStringSet(SPAM, s).putStringSet(SAFE, ok).apply()
    }

    private fun userSpam(ctx: Context, addr: String) = key(addr) in prefs(ctx).getStringSet(SPAM, emptySet())!!
    private fun userSafe(ctx: Context, addr: String) = key(addr) in prefs(ctx).getStringSet(SAFE, emptySet())!!

    /** Nomor diblokir di daftar blokir sistem (hanya bisa dibaca aplikasi SMS/Telepon default). */
    fun isBlocked(ctx: Context, addr: String): Boolean =
        runCatching { BlockedNumberContract.isBlocked(ctx, addr) }.getOrDefault(false)

    /** Blokir nomor di daftar blokir sistem; false bila tidak diizinkan (bukan default). */
    fun block(ctx: Context, addr: String): Boolean = runCatching {
        val v = android.content.ContentValues().apply { put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, addr) }
        ctx.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, v) != null
    }.getOrDefault(false)

    fun unblock(ctx: Context, addr: String): Boolean = runCatching { BlockedNumberContract.unblock(ctx, addr) > 0 }.getOrDefault(false)

    /** Skor heuristik: ≥ 2 dianggap spam. */
    private fun score(addr: String, body: String): Int {
        val b = body.lowercase()
        var s = keywords.count { it in b }
        val numeric = addr.filter { it.isLetter() }.isEmpty()
        if (link.containsMatchIn(body)) s += if (numeric) 2 else 1
        if (numeric && addr.filter { it.isDigit() }.length >= 10 && Regex("(?i)(rp\\.? ?\\d|\\d+ ?jt|juta)").containsMatchIn(body)) s += 1
        return s
    }

    fun isSpam(ctx: Context, addr: String, body: String): Boolean {
        if (userSpam(ctx, addr)) return true
        if (userSafe(ctx, addr)) return false
        if (isBlocked(ctx, addr)) return true
        if (SaoSmsDefault.extractOtp(body) != null && Regex("(?i)(otp|kode|code|verif)").containsMatchIn(body)) return false
        if (contactName(ctx, addr) != null) return false
        return score(addr, body) >= 2
    }
}

// ---------------------------------------------------------------------------
// Data
// ---------------------------------------------------------------------------

/** Pesan terbaru (semua percakapan) untuk tampilan per tanggal / per pengirim. */
fun loadRecent(ctx: Context, limit: Int = 1500): List<SmsMessage> {
    val out = ArrayList<SmsMessage>()
    runCatching {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            null, null, "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext() && out.size < limit) {
                out += SmsMessage(c.getLong(0), c.getLong(1), c.getString(2).orEmpty(), c.getString(3).orEmpty(), c.getLong(4), c.getInt(5) == Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
        }
    }
    return out
}

/** Cari isi pesan / nomor di seluruh database SMS. */
fun searchSms(ctx: Context, q: String, limit: Int = 300): List<SmsMessage> {
    val out = ArrayList<SmsMessage>()
    val like = "%" + q.replace("%", "").replace("_", "") + "%"
    runCatching {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            "${Telephony.Sms.BODY} LIKE ? OR ${Telephony.Sms.ADDRESS} LIKE ?", arrayOf(like, like), "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext() && out.size < limit) {
                out += SmsMessage(c.getLong(0), c.getLong(1), c.getString(2).orEmpty(), c.getString(3).orEmpty(), c.getLong(4), c.getInt(5) == Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
        }
    }
    return out
}

/** Kunci hari (yyyyDDD) & label "Hari ini" / "Kemarin" / tanggal. */
private fun dayKey(t: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = t }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

private fun dayLabel(ctx: Context, t: Long): String = when {
    DateUtils.isToday(t) -> tr("Hari ini")
    DateUtils.isToday(t + DateUtils.DAY_IN_MILLIS) -> tr("Kemarin")
    else -> DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH)
}

/** Mode daftar pesan. */
enum class SmsView(val label: String) { THREADS("Percakapan"), BY_DATE("Per Tanggal"), BY_SENDER("Per Pengirim"), SPAM("Spam") }

// ---------------------------------------------------------------------------
// UI
// ---------------------------------------------------------------------------

/** Kolom pencarian di paling atas daftar pesan. */
@Composable
fun SmsSearchBar(query: String, onChange: (String) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(
        Modifier
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (query.isNotEmpty()) accent else SaoAppColors.Line, RoundedCornerShape(50))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = SaoAppColors.Muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            query, onChange, singleLine = true,
            textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner -> Box { if (query.isEmpty()) Text("Cari pesan, nama, atau nomor…", style = SaoTypography.field, color = SaoAppColors.Muted); inner() } },
        )
        if (query.isNotEmpty()) {
            Icon(Icons.Filled.Close, contentDescription = "Hapus", tint = SaoAppColors.Muted, modifier = Modifier.size(18.dp).clickable { onChange("") })
        }
    }
}

@Composable
fun SmsViewChips(view: SmsView, spamCount: Int, onChange: (SmsView) -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SmsView.entries.forEach { v ->
            val sel = v == view
            val danger = v == SmsView.SPAM && spamCount > 0
            Text(
                if (v == SmsView.SPAM && spamCount > 0) "${v.label} $spamCount" else v.label,
                style = SaoTypography.chip,
                color = if (sel) Color(0xFF0B1424) else if (danger) Color(0xFFFF8A80) else SaoAppColors.Text,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) accent else Color.White.copy(alpha = 0.08f))
                    .border(1.dp, if (sel) accent else SaoAppColors.Line, RoundedCornerShape(50))
                    .clickable { onChange(v) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** Teks dengan kata pencarian disorot. */
private fun highlight(text: String, q: String, accent: Color) = buildAnnotatedString {
    if (q.isBlank()) { append(text); return@buildAnnotatedString }
    var i = 0
    val lower = text.lowercase()
    val ql = q.lowercase()
    while (i < text.length) {
        val j = lower.indexOf(ql, i)
        if (j < 0) { append(text.substring(i)); break }
        append(text.substring(i, j))
        withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(text.substring(j, j + q.length)) }
        i = j + q.length
    }
}

private fun copyCode(ctx: Context, code: String) {
    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("OTP", code))
    Toast.makeText(ctx, tr("Kode $code disalin"), Toast.LENGTH_SHORT).show()
}

/** Satu baris pesan (dipakai di pencarian, per tanggal, per pengirim). */
@Composable
private fun MessageRow(m: SmsMessage, showSender: Boolean, q: String, onOpen: (SmsMessage) -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val name = remember(m.address) { contactName(ctx, m.address) ?: m.address }
    val otp = remember(m.id) { if (m.incoming) SaoSmsDefault.extractOtp(m.body) else null }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(SaoCard).clickable { onOpen(m) }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showSender) { Avatar(name); Spacer(Modifier.width(10.dp)) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSender) Text(name, style = SaoTypography.itemTitle, color = SaoAppColors.Text, maxLines = 1, modifier = Modifier.weight(1f))
                else Text(if (m.incoming) "Masuk" else "Kamu", style = SaoTypography.itemCaption, color = if (m.incoming) accent else SaoAppColors.Muted, modifier = Modifier.weight(1f))
                Text(
                    if (DateUtils.isToday(m.date)) DateUtils.formatDateTime(ctx, m.date, DateUtils.FORMAT_SHOW_TIME)
                    else DateUtils.formatDateTime(ctx, m.date, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL),
                    style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
                )
            }
            androidx.compose.material3.Text(
                highlight((if (m.incoming) "" else tr("Kamu: ")) + m.body, q, accent),
                style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 3,
            )
        }
        if (otp != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                "SALIN $otp",
                style = SaoTypography.chip, color = Color(0xFF0B1424),
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF69F0AE)).clickable { copyCode(ctx, otp) }.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** Kepala grup yang bisa dilipat. */
@Composable
private fun GroupHeader(title: String, subtitle: String, expanded: Boolean, today: Boolean, onToggle: () -> Unit) {
    val accent = SaoTheme.colors.accent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .clip(SaoCard)
            .background(if (today) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, if (today) accent else SaoAppColors.Line, SaoCard)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = SaoTypography.itemTitle, color = if (today) accent else SaoAppColors.Text, maxLines = 1)
            Text(subtitle, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
        }
        Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = SaoAppColors.Muted)
    }
}

/**
 * Isi daftar pesan: pencarian, percakapan, per tanggal, per pengirim, spam.
 * Grup terlipat secara default, kecuali grup yang berisi pesan hari ini.
 */
@Composable
fun SmsListBody(
    threads: List<SmsThread>,
    refresh: Int,
    query: String,
    view: SmsView,
    simFilter: Int,
    onSpamCount: (Int) -> Unit,
    onOpenThread: (SmsThread) -> Unit,
    threadRow: @Composable (SmsThread) -> Unit,
) {
    val ctx = LocalContext.current
    var recent by remember { mutableStateOf<List<SmsMessage>?>(null) }
    var results by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var spamThreads by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val open = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(refresh) {
        recent = withContext(Dispatchers.IO) { loadRecent(ctx) }
    }
    LaunchedEffect(threads, refresh) {
        spamThreads = withContext(Dispatchers.IO) {
            threads.filter { it.incoming && SmsSpam.isSpam(ctx, it.address, it.snippet) }.map { it.thread }.toSet()
        }
        onSpamCount(spamThreads.size)
    }
    LaunchedEffect(query, refresh) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(250)
        results = withContext(Dispatchers.IO) { searchSms(ctx, query.trim()) }
    }
    fun openMsg(m: SmsMessage) {
        val th = threads.firstOrNull { it.thread == m.thread } ?: SmsThread(m.thread, m.address, contactName(ctx, m.address), m.body, m.date, m.incoming)
        onOpenThread(th)
    }
    val bySim: (SmsThread) -> Boolean = { simFilter < 0 || simFilter in it.subs }
    val okThreads = threads.filter(bySim).map { it.thread }.toSet()
    val msgs = recent.orEmpty().filter { it.thread in okThreads && it.thread !in spamThreads }

    if (query.isNotBlank()) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            item { Text("${results.size} hasil untuk \"${query.trim()}\"", style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(6.dp)) }
            items(results, key = { it.id }) { m -> MessageRow(m, true, query.trim()) { openMsg(it) } }
        }
        return
    }

    when (view) {
        SmsView.THREADS -> {
            val list = threads.filter { bySim(it) && it.thread !in spamThreads }
            if (list.isEmpty()) Box(Modifier.fillMaxSize()) { SaoEmpty("Belum ada pesan.") }
            else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) { items(list, key = { it.thread }) { threadRow(it) } }
        }
        SmsView.SPAM -> {
            val list = threads.filter { it.thread in spamThreads }
            if (list.isEmpty()) Box(Modifier.fillMaxSize()) { SaoEmpty("Tidak ada spam.") }
            else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                item {
                    Text(
                        "Spam terdeteksi otomatis (pinjol, judi online, undian palsu, tautan mencurigakan) dan nomor yang kamu blokir. Buka percakapan untuk menandai bukan spam.",
                        style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(6.dp),
                    )
                }
                items(list, key = { it.thread }) { threadRow(it) }
            }
        }
        SmsView.BY_DATE -> {
            if (recent == null) { Box(Modifier.fillMaxSize()) { SaoEmpty("Memuat…") }; return }
            val groups = msgs.groupBy { dayKey(it.date) }.toList().sortedByDescending { it.first }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                groups.forEach { (k, list) ->
                    val today = DateUtils.isToday(list.first().date)
                    val id = "d$k"
                    val expanded = open[id] ?: today
                    item(key = id) {
                        GroupHeader(
                            dayLabel(ctx, list.first().date),
                            "${list.size} pesan · ${list.map { it.thread }.distinct().size} pengirim",
                            expanded, today,
                        ) { open[id] = !expanded }
                    }
                    if (expanded) items(list, key = { "m${it.id}" }) { m -> MessageRow(m, true, "") { openMsg(it) } }
                }
            }
        }
        SmsView.BY_SENDER -> {
            if (recent == null) { Box(Modifier.fillMaxSize()) { SaoEmpty("Memuat…") }; return }
            val groups = msgs.groupBy { it.thread }.toList()
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                groups.forEach { (t, list) ->
                    val first = list.first()
                    val today = DateUtils.isToday(first.date)
                    val id = "s$t"
                    val expanded = open[id] ?: today
                    val name = contactName(ctx, first.address) ?: first.address
                    item(key = id) {
                        GroupHeader(
                            name,
                            "${list.size} pesan · terakhir ${DateUtils.getRelativeTimeSpanString(first.date)}",
                            expanded, today,
                        ) { open[id] = !expanded }
                    }
                    if (expanded) {
                        senderItems(list.take(8), t) { openMsg(it) }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.senderItems(list: List<SmsMessage>, thread: Long, onOpen: (SmsMessage) -> Unit) {
    items(list, key = { "m${it.id}" }) { m -> MessageRow(m, false, "", onOpen) }
    item(key = "open$thread") {
        Text(
            "Buka percakapan ›",
            style = SaoTypography.chip, color = SaoTheme.colors.accent,
            modifier = Modifier.fillMaxWidth().clickable { onOpen(list.first()) }.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
