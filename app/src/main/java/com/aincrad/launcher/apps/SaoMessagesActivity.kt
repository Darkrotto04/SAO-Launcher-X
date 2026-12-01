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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsMessage(val id: Long, val thread: Long, val address: String, val body: String, val date: Long, val incoming: Boolean)
data class SmsThread(val thread: Long, val address: String, val name: String?, val snippet: String, val date: Long, val incoming: Boolean)

private val nameCache = HashMap<String, String?>()

fun contactName(ctx: Context, address: String): String? = nameCache.getOrPut(address) {
    runCatching {
        ctx.contentResolver.query(
            Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address)),
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}

fun loadThreads(ctx: Context, scan: Int = 3000): List<SmsThread> {
    val seen = LinkedHashMap<Long, SmsThread>()
    runCatching {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            null, null, "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            var n = 0
            while (c.moveToNext() && n < scan) {
                n++
                val t = c.getLong(0)
                if (t in seen) continue
                val addr = c.getString(1).orEmpty()
                seen[t] = SmsThread(t, addr, contactName(ctx, addr), c.getString(2).orEmpty(), c.getLong(3), c.getInt(4) == Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
        }
    }
    return seen.values.toList()
}

fun loadMessages(ctx: Context, thread: Long): List<SmsMessage> {
    val out = ArrayList<SmsMessage>()
    runCatching {
        ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(Telephony.Sms._ID, Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
            "${Telephony.Sms.THREAD_ID} = ?", arrayOf(thread.toString()), "${Telephony.Sms.DATE} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                out += SmsMessage(c.getLong(0), c.getLong(1), c.getString(2).orEmpty(), c.getString(3).orEmpty(), c.getLong(4), c.getInt(5) == Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
        }
    }
    return out
}

private fun sendSms(ctx: Context, to: String, text: String): Boolean = runCatching {
    val sm = SaoSim.smsManager(ctx)
    val parts = sm.divideMessage(text)
    if (parts.size > 1) sm.sendMultipartTextMessage(to, null, parts, null, null) else sm.sendTextMessage(to, null, text, null, null)
    true
}.getOrDefault(false)

/**
 * Pesan bergaya SAO: daftar percakapan, chat, kirim SMS.
 * Penerimaan SMS (termasuk OTP) tetap ditangani aplikasi Pesan bawaan HP.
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
        LaunchedEffect(granted, refresh) {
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
                    Row(
                        Modifier.padding(10.dp).fillMaxWidth().clip(SaoCard).background(accent.copy(alpha = 0.1f)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "SMS masuk & OTP tetap diterima aplikasi Pesan bawaan HP. Di sini kamu bisa membaca & membalas.",
                            style = SaoTypography.itemCaption, color = SaoAppColors.Text,
                        )
                    }
                    if (compose) {
                        NewMessage { addr ->
                            compose = false
                            val digits = addr.filter { it.isDigit() }.takeLast(9)
                            open = threads.orEmpty().firstOrNull { digits.isNotEmpty() && it.address.filter { c -> c.isDigit() }.endsWith(digits) }
                                ?: SmsThread(-1, addr, contactName(ctx, addr), "", 0, false)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        val t = threads
                        when {
                            t == null -> SaoEmpty("Memuat…")
                            t.isEmpty() -> SaoEmpty("Belum ada pesan.")
                            else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                                items(t, key = { it.thread }) { th ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(SaoCard).clickable { open = th }.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Avatar(th.name ?: th.address)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Row {
                                                Text(th.name ?: th.address, style = SaoTypography.itemTitle, color = SaoAppColors.Text, maxLines = 1, modifier = Modifier.weight(1f))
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
    }
}

@Composable
private fun NewMessage(onOpen: (String) -> Unit) {
    val accent = SaoTheme.colors.accent
    var to by remember { mutableStateOf("") }
    Row(Modifier.padding(horizontal = 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            to, { to = it }, singleLine = true,
            textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).border(1.dp, accent, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 11.dp),
            decorationBox = { inner -> Box { if (to.isEmpty()) Text("Nomor tujuan", style = SaoTypography.field, color = SaoAppColors.Muted); inner() } },
        )
        Spacer(Modifier.width(8.dp))
        SaoButton("Tulis", enabled = to.isNotBlank()) { onOpen(to.trim()) }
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
    LaunchedEffect(tid, refresh) {
        if (tid < 0) {
            // Percakapan baru: cari thread setelah pesan pertama terkirim
            val digits = thread.address.filter { it.isDigit() }.takeLast(9)
            withContext(Dispatchers.IO) { loadThreads(ctx, 300) }.firstOrNull { digits.isNotEmpty() && it.address.filter { c -> c.isDigit() }.endsWith(digits) }?.let { tid = it.thread }
        }
        if (tid >= 0) messages = withContext(Dispatchers.IO) { loadMessages(ctx, tid) }
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        SaoAppHeader(thread.name ?: thread.address, Icons.Filled.Forum, onBack = onBack, subtitle = if (thread.name != null) thread.address else null) {
            SaoRoundButton(Icons.Filled.Call, "Panggil", tint = SaoAppColors.Green) { placeCall(ctx, thread.address) }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp), state = listState, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(messages, key = { it.id }) { m ->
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
                        Text(DateUtils.formatDateTime(ctx, m.date, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(SaoAppColors.Bg1), verticalAlignment = Alignment.CenterVertically) {
            SimSelector(Modifier.weight(1f))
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
