package com.aincrad.launcher.apps

import android.Manifest
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Report
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsMessage(val id: Long, val thread: Long, val address: String, val body: String, val date: Long, val incoming: Boolean, val sub: Int = -1)
data class SmsThread(
    val thread: Long, val address: String, val name: String?, val snippet: String, val date: Long, val incoming: Boolean,
    /** subId SIM pesan terakhir (-1 = tidak diketahui). */
    val sub: Int = -1,
    /** Semua subId SIM yang pernah dipakai di percakapan ini. */
    val subs: Set<Int> = emptySet(),
)

/** Kontak bernomor untuk saran penerima. */
data class SmsContact(val name: String, val number: String)

private val nameCache = HashMap<String, String?>()

fun contactName(ctx: Context, address: String): String? = nameCache.getOrPut(address) {
    runCatching {
        ctx.contentResolver.query(
            Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address)),
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}

/** Kolom SIM di database SMS. Sebagian HP tidak punya kolom ini; maka query diulang tanpanya. */
private const val SUB_COL = "sub_id"

private fun querySms(ctx: Context, cols: Array<String>, sel: String?, args: Array<String>?, order: String): android.database.Cursor? =
    runCatching { ctx.contentResolver.query(Telephony.Sms.CONTENT_URI, cols + SUB_COL, sel, args, order) }.getOrNull()
        ?: runCatching { ctx.contentResolver.query(Telephony.Sms.CONTENT_URI, cols, sel, args, order) }.getOrNull()

private fun android.database.Cursor.subAt(i: Int): Int =
    if (columnCount > i && !isNull(i)) runCatching { getInt(i) }.getOrDefault(-1) else -1

fun loadThreads(ctx: Context, scan: Int = 3000): List<SmsThread> {
    val seen = LinkedHashMap<Long, SmsThread>()
    runCatching {
        querySms(
            ctx,
            arrayOf(Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            null, null, "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            var n = 0
            while (c.moveToNext() && n < scan) {
                n++
                val t = c.getLong(0)
                val sub = c.subAt(5)
                val prev = seen[t]
                if (prev != null) {
                    if (sub >= 0 && sub !in prev.subs) seen[t] = prev.copy(subs = prev.subs + sub)
                    continue
                }
                val addr = c.getString(1).orEmpty()
                seen[t] = SmsThread(
                    t, addr, contactName(ctx, addr), c.getString(2).orEmpty(), c.getLong(3), c.getInt(4) == Telephony.Sms.MESSAGE_TYPE_INBOX,
                    sub, if (sub >= 0) setOf(sub) else emptySet(),
                )
            }
        }
    }
    return seen.values.toList()
}

fun loadMessages(ctx: Context, thread: Long): List<SmsMessage> {
    val out = ArrayList<SmsMessage>()
    runCatching {
        querySms(
            ctx,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            "${Telephony.Sms.THREAD_ID} = ?", arrayOf(thread.toString()), "${Telephony.Sms.DATE} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                out += SmsMessage(c.getLong(0), c.getLong(1), c.getString(2).orEmpty(), c.getString(3).orEmpty(), c.getLong(4), c.getInt(5) == Telephony.Sms.MESSAGE_TYPE_INBOX, c.subAt(6))
            }
        }
    }
    return out
}

/** Semua kontak yang punya nomor telepon (untuk saran saat mengetik penerima). */
fun loadSmsContacts(ctx: Context): List<SmsContact> {
    val out = ArrayList<SmsContact>()
    val seen = HashSet<String>()
    runCatching {
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0).orEmpty()
                val num = c.getString(1).orEmpty()
                val key = name + "|" + num.filter { it.isDigit() }.takeLast(9)
                if (num.isNotBlank() && seen.add(key)) out += SmsContact(name.ifBlank { num }, num)
            }
        }
    }
    return out
}

/** Label "SIM 1"/"SIM 2" dari subId; null bila tidak diketahui. */
fun simLabel(sub: Int): String? {
    if (sub < 0) return null
    val s = SaoSim.sims.firstOrNull { it.subId == sub } ?: return null
    return "SIM ${s.slot + 1}"
}

@Composable
internal fun SimBadge(sub: Int) {
    val label = simLabel(sub) ?: return
    val slot = SaoSim.sims.firstOrNull { it.subId == sub }?.slot ?: 0
    val color = if (slot == 0) Color(0xFF4FC3F7) else Color(0xFFFFB74D)
    Text(
        label,
        style = SaoTypography.itemCaption,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

private fun sendSms(ctx: Context, to: String, text: String): Boolean = runCatching {
    SaoSmsDefault.send(ctx, SaoSim.smsManager(ctx), to, text, SaoSim.selected ?: -1)
    true
}.getOrDefault(false)

/**
 * Pesan bergaya SAO: daftar percakapan, chat, kirim SMS.
 * Bisa dijadikan aplikasi SMS default ([SaoSmsDefault]) agar SMS OTP langsung terlihat:
 * Android 16 menyembunyikan SMS OTP ±3 jam dari aplikasi yang bukan default.
 */
class SaoMessagesActivity : SaoAppActivity() {

    @Composable
    override fun AppContent() {
        val ctx = LocalContext.current
        val accent = SaoTheme.colors.accent
        val (granted, request) = rememberPermissions(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.READ_CONTACTS, Manifest.permission.READ_PHONE_STATE, anyOf = true)
        val startAddress = remember {
            intent?.data?.takeIf { it.scheme == "sms" || it.scheme == "smsto" }?.schemeSpecificPart?.substringBefore('?')?.let { Uri.decode(it) }
        }
        var threads by remember { mutableStateOf<List<SmsThread>?>(null) }
        var open by remember { mutableStateOf<SmsThread?>(null) }
        var compose by remember { mutableStateOf(false) }
        var refresh by remember { mutableIntStateOf(0) }

        // Muat ulang otomatis saat ada SMS baru / terkirim
        DisposableEffect(granted) {
            val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { refresh++ }
            }
            if (granted) runCatching { ctx.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, obs) }
            onDispose { runCatching { ctx.contentResolver.unregisterContentObserver(obs) } }
        }
        var simFilter by remember { mutableIntStateOf(-1) }
        var query by remember { mutableStateOf("") }
        var view by remember { mutableStateOf(SmsView.THREADS) }
        var spamCount by remember { mutableIntStateOf(0) }
        // Status aplikasi SMS default (diperbarui setelah dialog sistem ditutup)
        var isDefault by remember { mutableStateOf(SaoSmsDefault.isDefault(ctx)) }
        val roleLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
        ) {
            isDefault = SaoSmsDefault.isDefault(ctx)
            refresh++
            if (isDefault) request()
        }
        val notifPerm = if (Build.VERSION.SDK_INT >= 33) rememberPermissions(Manifest.permission.POST_NOTIFICATIONS) else null
        LaunchedEffect(isDefault) { if (isDefault && notifPerm?.first == false) notifPerm.second() }
        // Cek ulang saat kembali dari Setelan (mis. setelah mengubah aplikasi SMS default)
        @Suppress("DEPRECATION")
        val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) isDefault = SaoSmsDefault.isDefault(ctx)
            }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        LaunchedEffect(granted, refresh) {
            SaoSim.refresh(ctx)
            if (granted) {
                val list = withContext(Dispatchers.IO) { loadThreads(ctx) }
                threads = list
                if (startAddress != null && open == null && !compose) {
                    val digits = startAddress.filter { it.isDigit() }.takeLast(9)
                    open = list.firstOrNull { digits.isNotEmpty() && it.address.filter { c -> c.isDigit() }.endsWith(digits) }
                        ?: SmsThread(-1, startAddress, withContext(Dispatchers.IO) { contactName(ctx, startAddress) }, "", 0, false)
                }
            }
        }
        BackHandler {
            when {
                open != null -> { open = null; if (startAddress != null) finish() }
                compose -> compose = false
                else -> finish()
            }
        }

        val o = open
        if (o != null) {
            ChatScreen(o, refresh, onBack = { open = null; if (startAddress != null) finish() })
            return
        }
        Column(Modifier.fillMaxSize()) {
            SaoAppHeader("Pesan", Icons.Filled.Forum, onBack = { finish() }, subtitle = "Message · SMS") {
                SaoRoundButton(Icons.Filled.Edit, "Pesan baru", active = true) { compose = true }
            }
            PermissionGate(granted, "Pesan butuh izin membaca & mengirim SMS dan membaca kontak.", request) {
                Column(Modifier.fillMaxSize()) {
                    SmsSearchBar(query) { query = it }
                    if (query.isBlank()) SmsViewChips(view, spamCount) { view = it }
                    if (query.isBlank() && view == SmsView.THREADS) Row(
                        Modifier.padding(10.dp).fillMaxWidth().clip(SaoCard).background(accent.copy(alpha = 0.1f)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isDefault) "SAO Pesan adalah aplikasi SMS default. SMS & kode OTP masuk langsung ke sini, lengkap dengan tombol SALIN KODE di notifikasi."
                                else "Kode OTP baru muncul di sini setelah ±3 jam (aturan keamanan Android 16). Jadikan SAO Pesan aplikasi SMS default agar OTP langsung muncul.",
                                style = SaoTypography.itemCaption, color = SaoAppColors.Text,
                            )
                            Text(
                                if (isDefault) "Kembalikan ke Pesan bawaan ›" else "JADIKAN DEFAULT ›",
                                style = SaoTypography.chip, color = accent,
                                modifier = Modifier.padding(top = 4.dp).clickable {
                                    if (isDefault) runCatching { ctx.startActivity(SaoSmsDefault.defaultAppsSettings()) }
                                    else runCatching { roleLauncher.launch(SaoSmsDefault.requestIntent(ctx)) }
                                },
                            )
                        }
                    }
                    if (compose) {
                        NewMessage { addr ->
                            compose = false
                            val digits = addr.filter { it.isDigit() }.takeLast(9)
                            open = threads.orEmpty().firstOrNull { digits.isNotEmpty() && it.address.filter { c -> c.isDigit() }.endsWith(digits) }
                                ?: SmsThread(-1, addr, contactName(ctx, addr), "", 0, false)
                        }
                    }
                    if (SaoSim.sims.size >= 2) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (listOf(-1 to "Semua") + SaoSim.sims.map { it.subId to "SIM ${it.slot + 1} · ${it.carrier}" }).forEach { (id, label) ->
                                val sel = simFilter == id
                                Text(
                                    label,
                                    style = SaoTypography.chip,
                                    color = if (sel) Color(0xFF0B1424) else SaoAppColors.Text,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (sel) accent else Color.White.copy(alpha = 0.08f))
                                        .border(1.dp, if (sel) accent else SaoAppColors.Line, RoundedCornerShape(50))
                                        .clickable { simFilter = id }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        val all = threads
                        if (all == null) SaoEmpty("Memuat…")
                        else SmsListBody(
                            threads = all, refresh = refresh, query = query, view = view, simFilter = simFilter,
                            onSpamCount = { spamCount = it },
                            onOpenThread = { open = it },
                        ) { th ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(SaoCard).clickable { open = th }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(th.name ?: th.address)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Row {
                                        Text(th.name ?: th.address, style = SaoTypography.itemTitle, color = SaoAppColors.Text, maxLines = 1, modifier = Modifier.weight(1f))
                                        th.subs.sorted().forEach { sb -> SimBadge(sb); Spacer(Modifier.width(4.dp)) }
                                        Text(DateUtils.getRelativeTimeSpanString(th.date).toString(), style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                                    }
                                    Text((if (th.incoming) "" else "Kamu: ") + th.snippet, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewMessage(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    var to by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf<List<SmsContact>>(emptyList()) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) { loadSmsContacts(ctx) }
        runCatching { focus.requestFocus() }
    }
    val q = to.trim()
    val qDigits = q.filter { it.isDigit() }
    val matches = remember(q, contacts) {
        if (q.isEmpty()) emptyList()
        else contacts.filter { c ->
            c.name.contains(q, ignoreCase = true) ||
                c.name.split(' ').any { it.startsWith(q, ignoreCase = true) } ||
                (qDigits.length >= 2 && c.number.filter { it.isDigit() }.contains(qDigits.trimStart('0')))
        }.sortedBy { if (it.name.startsWith(q, ignoreCase = true)) 0 else 1 }.take(30)
    }
    Column(Modifier.padding(horizontal = 10.dp).fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                to, { to = it }, singleLine = true,
                textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
                modifier = Modifier.weight(1f).height(42.dp).focusRequester(focus).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).border(1.dp, accent, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 11.dp),
                decorationBox = { inner -> Box { if (to.isEmpty()) Text("Nama atau nomor tujuan", style = SaoTypography.field, color = SaoAppColors.Muted); inner() } },
            )
            Spacer(Modifier.width(8.dp))
            SaoButton("Tulis", enabled = q.isNotBlank()) {
                // Bila yang diketik nama dan cocok, pakai nomor kontak teratas.
                val target = if (qDigits.length >= 3 && q.none { it.isLetter() }) q else matches.firstOrNull()?.number ?: q
                onOpen(target)
            }
        }
        if (matches.isNotEmpty()) {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 280.dp).padding(top = 6.dp).clip(SaoCard).background(SaoAppColors.PanelHi)
                    .border(1.dp, SaoAppColors.Line, SaoCard),
            ) {
                items(matches, key = { it.name + it.number }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(c.number) }.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.name)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = SaoTypography.itemTitle, color = SaoAppColors.Text, maxLines = 1)
                            Text(c.number, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
                        }
                    }
                }
            }
        } else if (q.isNotEmpty() && q.any { it.isLetter() }) {
            Text("Kontak \"$q\" tidak ditemukan.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(6.dp))
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ChatScreen(thread: SmsThread, refresh: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    var messages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var tid by remember { mutableStateOf(thread.thread) }
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val (phoneOk, askPhone) = rememberPermissions(Manifest.permission.READ_PHONE_STATE)
    // Balas otomatis lewat SIM yang terakhir dipakai percakapan ini.
    LaunchedEffect(phoneOk) {
        SaoSim.refresh(ctx)
        if (thread.sub >= 0 && SaoSim.sims.any { it.subId == thread.sub }) SaoSim.selected = thread.sub
    }
    LaunchedEffect(tid, refresh) {
        if (tid < 0) {
            // Percakapan baru: cari thread setelah pesan pertama terkirim
            val digits = thread.address.filter { it.isDigit() }.takeLast(9)
            withContext(Dispatchers.IO) { loadThreads(ctx, 300) }.firstOrNull { digits.isNotEmpty() && it.address.filter { c -> c.isDigit() }.endsWith(digits) }?.let { tid = it.thread }
        }
        if (tid >= 0) {
            messages = withContext(Dispatchers.IO) { loadMessages(ctx, tid) }
            withContext(Dispatchers.IO) { SaoSmsDefault.markThreadRead(ctx, tid) }
        }
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        SaoAppHeader(thread.name ?: thread.address, Icons.Filled.Forum, onBack = onBack, subtitle = if (thread.name != null) thread.address else null) {
            var spam by remember { mutableStateOf(false) }
            LaunchedEffect(thread.address) { spam = withContext(Dispatchers.IO) { SmsSpam.isSpam(ctx, thread.address, thread.snippet) } }
            SaoRoundButton(Icons.Filled.Report, if (spam) "Bukan spam" else "Tandai spam", tint = if (spam) Color(0xFFFF5252) else SaoAppColors.Muted, active = spam) {
                SmsSpam.markSpam(ctx, thread.address, !spam)
                spam = !spam
                Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr(if (spam) "Ditandai spam" else "Ditandai bukan spam"), Toast.LENGTH_SHORT).show()
            }
            SaoRoundButton(Icons.Filled.Block, "Blokir", tint = SaoAppColors.Muted) {
                if (SmsSpam.block(ctx, thread.address)) {
                    SmsSpam.markSpam(ctx, thread.address, true)
                    spam = true
                    Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Nomor diblokir (daftar blokir HP)"), Toast.LENGTH_SHORT).show()
                } else {
                    // Bukan default: buka daftar blokir bawaan sistem
                    runCatching { ctx.startActivity(ctx.getSystemService(android.telecom.TelecomManager::class.java).createManageBlockedNumbersIntent()) }
                }
            }
            SaoRoundButton(Icons.Filled.Call, "Panggil", tint = SaoAppColors.Green) { placeCall(ctx, thread.address) }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(messages.size, key = { messages[it].id }) { i ->
                val m = messages[i]
                // Pemisah tanggal
                if (i == 0 || !sameDay(m.date, messages[i - 1].date)) {
                    Text(
                        when {
                            DateUtils.isToday(m.date) -> "Hari ini"
                            DateUtils.isToday(m.date + DateUtils.DAY_IN_MILLIS) -> "Kemarin"
                            else -> DateUtils.formatDateTime(ctx, m.date, DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH)
                        },
                        style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.incoming) Alignment.CenterStart else Alignment.CenterEnd) {
                    Column(
                        Modifier
                            .widthIn(max = 300.dp)
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = if (m.incoming) 2.dp else 14.dp, bottomEnd = if (m.incoming) 14.dp else 2.dp))
                            .background(if (m.incoming) SaoAppColors.PanelHi else accent.copy(alpha = 0.85f))
                            .border(1.dp, if (m.incoming) SaoAppColors.Line else accent, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = if (m.incoming) 2.dp else 14.dp, bottomEnd = if (m.incoming) 14.dp else 2.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(m.body, style = SaoTypography.field, color = Color.White)
                        simLabel(m.sub)?.let { Text(it, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.8f)) }
                        Text(DateUtils.formatDateTime(ctx, m.date, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(SaoAppColors.Bg1), verticalAlignment = Alignment.CenterVertically) {
            if (!phoneOk) {
                Text(
                    "Pilih SIM 1/2: izinkan akses status telepon ›",
                    style = SaoTypography.itemCaption, color = accent,
                    modifier = Modifier.weight(1f).clickable { askPhone() }.padding(10.dp),
                )
            } else {
                Text("KIRIM VIA", style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(start = 10.dp))
                SimSelector(Modifier.weight(1f))
            }
            if (text.isNotEmpty()) {
                val parts = (text.length + 152) / 153
                Text("${text.length} · ${if (text.length <= 160) 1 else parts} SMS", style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = Modifier.padding(end = 10.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().background(SaoAppColors.Bg1).saoBottom().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                text, { text = it },
                textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
                modifier = Modifier.weight(1f).heightIn(min = 44.dp, max = 140.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, SaoAppColors.Line, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                decorationBox = { inner -> Box { if (text.isEmpty()) Text("Tulis pesan…", style = SaoTypography.field, color = SaoAppColors.Muted); inner() } },
            )
            Spacer(Modifier.width(8.dp))
            SaoRoundButton(Icons.AutoMirrored.Filled.Send, "Kirim", size = 46.dp, active = text.isNotBlank()) {
                if (text.isBlank()) return@SaoRoundButton
                if (sendSms(ctx, thread.address, text.trim())) {
                    text = ""
                } else {
                    Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Gagal mengirim. Cek pulsa/izin SMS."), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

private fun sameDay(a: Long, b: Long): Boolean {
    val ca = java.util.Calendar.getInstance().apply { timeInMillis = a }
    val cb = java.util.Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(java.util.Calendar.YEAR) == cb.get(java.util.Calendar.YEAR) && ca.get(java.util.Calendar.DAY_OF_YEAR) == cb.get(java.util.Calendar.DAY_OF_YEAR)
}
