package com.aincrad.launcher.apps

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CallEntry(val number: String, val name: String?, val type: Int, val date: Long, val duration: Long)
data class ContactEntry(val name: String, val number: String)

fun loadCallLog(ctx: Context, limit: Int = 300): List<CallEntry> {
    val out = ArrayList<CallEntry>()
    runCatching {
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null, "${CallLog.Calls.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext() && out.size < limit) {
                out += CallEntry(c.getString(0).orEmpty(), c.getString(1)?.takeIf { it.isNotBlank() }, c.getInt(2), c.getLong(3), c.getLong(4))
            }
        }
    }
    return out
}

fun loadContacts(ctx: Context): List<ContactEntry> {
    val out = LinkedHashMap<String, ContactEntry>()
    runCatching {
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue
                val num = c.getString(1) ?: continue
                val key = name + num.filter { it.isDigit() }.takeLast(9)
                out.putIfAbsent(key, ContactEntry(name, num))
            }
        }
    }
    return out.values.toList()
}

/** Telepon: pakai ACTION_CALL bila diizinkan, selain itu buka dialer sistem. Layar panggilan tetap milik sistem. */
fun placeCall(ctx: Context, number: String) {
    if (number.isBlank()) return
    val uri = Uri.parse("tel:" + Uri.encode(number))
    val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    val i = Intent(if (granted) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // Panggil lewat SIM terpilih (SIM 1 / SIM 2)
    SaoSim.phoneAccount(ctx)?.let { i.putExtra(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
    runCatching { ctx.startActivity(i) }
}

/** Telepon bergaya SAO: tombol angka heksagon, riwayat panggilan, kontak. */
class SaoDialerActivity : SaoAppActivity() {

    @Composable
    override fun AppContent() {
        val ctx = LocalContext.current
        val initial = remember { intent?.data?.schemeSpecificPart.orEmpty() }
        var tab by remember { mutableIntStateOf(0) }
        var number by remember { mutableStateOf(initial) }
        val (granted, request) = rememberPermissions(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE, anyOf = true)
        var log by remember { mutableStateOf<List<CallEntry>?>(null) }
        var contacts by remember { mutableStateOf<List<ContactEntry>?>(null) }
        LaunchedEffect(granted) {
            if (granted) {
                log = withContext(Dispatchers.IO) { loadCallLog(ctx) }
                contacts = withContext(Dispatchers.IO) { loadContacts(ctx) }
            }
        }
        Column(Modifier.fillMaxSize()) {
            SaoAppHeader("Telepon", Icons.Filled.Call, onBack = { finish() }, subtitle = "Party · Panggilan")
            SaoTabs(listOf("Keypad", "Riwayat", "Kontak"), tab, { tab = it })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> Keypad(number, { number = it }, contacts.orEmpty())
                    1 -> PermissionGate(granted, "Riwayat panggilan butuh izin membaca log panggilan & kontak.", request) {
                        val l = log
                        Box(Modifier.fillMaxSize()) {
                            if (l == null) SaoEmpty("Memuat…") else if (l.isEmpty()) SaoEmpty("Belum ada riwayat.") else CallLogList(l)
                        }
                    }
                    else -> PermissionGate(granted, "Kontak butuh izin membaca kontak.", request) {
                        ContactList(contacts.orEmpty())
                    }
                }
            }
        }
    }
}

@Composable
private fun Keypad(number: String, onChange: (String) -> Unit, contacts: List<ContactEntry>) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 60) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    val keys = listOf("1" to "", "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL", "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ", "*" to "", "0" to "+", "#" to "")
    val digits = number.filter { it.isDigit() }
    val match = if (digits.length >= 3) contacts.firstOrNull { it.number.filter { c -> c.isDigit() }.contains(digits) } else null
    Column(Modifier.fillMaxSize().saoBottom().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(0.3f))
        Text(
            number.ifEmpty { "Masukkan nomor" },
            style = SaoTypography.hudClock.copy(fontSize = if (number.length > 12) 26.sp else 34.sp),
            color = if (number.isEmpty()) SaoAppColors.Muted else SaoAppColors.Text,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(match?.name ?: " ", style = SaoTypography.itemCaption, color = accent)
        Spacer(Modifier.height(12.dp))
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { (k, sub) ->
                    Column(
                        Modifier
                            .padding(6.dp)
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.03f))))
                            .border(1.dp, SaoAppColors.Line, CircleShape)
                            .clickable {
                                onChange(number + k)
                                tone?.startTone(
                                    when (k) { "*" -> ToneGenerator.TONE_DTMF_S; "#" -> ToneGenerator.TONE_DTMF_P; else -> ToneGenerator.TONE_DTMF_0 + k.toInt() },
                                    120,
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(k, style = SaoTypography.hudClock.copy(fontSize = 26.sp), color = SaoAppColors.Text)
                        if (sub.isNotEmpty()) Text(sub, style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = SaoAppColors.Muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        SimSelector()
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            SaoRoundButton(Icons.AutoMirrored.Filled.Message, "SMS", size = 52.dp) {
                if (number.isNotBlank()) ctx.startActivity(Intent(ctx, SaoMessagesActivity::class.java).setAction(Intent.ACTION_SENDTO).setData(Uri.parse("smsto:" + Uri.encode(number))))
            }
            Box(
                Modifier.size(76.dp).clip(CircleShape).background(SaoAppColors.Green).border(3.dp, accent, CircleShape).clickable { placeCall(ctx, number) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Call, contentDescription = "Panggil", tint = Color.White, modifier = Modifier.size(34.dp)) }
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                    .clickable { if (number.isNotEmpty()) onChange(number.dropLast(1)) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Hapus", tint = Color.White) }
        }
        Spacer(Modifier.weight(0.2f))
    }
}

@Composable
private fun CallLogList(list: List<CallEntry>) {
    val ctx = LocalContext.current
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        items(list) { e ->
            val (icon, color) = when (e.type) {
                CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> Icons.AutoMirrored.Filled.CallMissed to SaoAppColors.Red
                CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade to Color(0xFF64B5F6)
                else -> Icons.AutoMirrored.Filled.CallReceived to SaoAppColors.Green
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(SaoCard).clickable { placeCall(ctx, e.number) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(e.name ?: e.number)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.name ?: e.number, style = SaoTypography.itemTitle, color = if (color == SaoAppColors.Red) SaoAppColors.Red else SaoAppColors.Text, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            DateUtils.getRelativeTimeSpanString(e.date).toString() + if (e.duration > 0) " · " + formatDuration(e.duration * 1000) else "",
                            style = SaoTypography.itemCaption, color = SaoAppColors.Muted,
                        )
                    }
                }
                Icon(Icons.Filled.Call, contentDescription = "Panggil", tint = SaoAppColors.Green, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ContactList(list: List<ContactEntry>) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = SaoAppColors.Muted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(q, { q = it }, singleLine = true, textStyle = SaoTypography.field.copy(color = SaoAppColors.Text), cursorBrush = SolidColor(accent), modifier = Modifier.weight(1f))
        }
        val shown = list.filter { q.isBlank() || it.name.contains(q, true) || it.number.contains(q) }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            items(shown) { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(SaoCard).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.name)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = SaoTypography.itemTitle, color = SaoAppColors.Text, maxLines = 1)
                        Text(c.number, style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
                    }
                    SaoRoundButton(Icons.AutoMirrored.Filled.Message, "SMS", size = 36.dp) {
                        ctx.startActivity(Intent(ctx, SaoMessagesActivity::class.java).setAction(Intent.ACTION_SENDTO).setData(Uri.parse("smsto:" + Uri.encode(c.number))))
                    }
                    Spacer(Modifier.width(6.dp))
                    SaoRoundButton(Icons.Filled.Call, "Panggil", size = 36.dp, tint = SaoAppColors.Green) { placeCall(ctx, c.number) }
                }
            }
        }
    }
}

@Composable
fun Avatar(name: String) {
    val accent = SaoTheme.colors.accent
    Box(
        Modifier.size(40.dp).aspectRatio(1f).clip(CircleShape).background(accent.copy(alpha = 0.22f)).border(1.dp, accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?", style = SaoTypography.panelTitle, color = Color.White)
    }
}
