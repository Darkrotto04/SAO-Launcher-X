package com.aincrad.launcher.apps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import org.json.JSONArray
import org.json.JSONObject

/** Hasil pindai yang sudah dirapikan untuk ditampilkan. */
data class ScanResult(
    val raw: String,
    val kind: String,
    val title: String,
    val lines: List<Pair<String, String>>,
    val format: String,
    val time: Long = System.currentTimeMillis(),
    /** Data tambahan per jenis (url, nomor, ssid/sandi, dll.). */
    val extra: Map<String, String> = emptyMap(),
)

private fun fmtName(f: Int) = when (f) {
    Barcode.FORMAT_QR_CODE -> "QR"; Barcode.FORMAT_AZTEC -> "Aztec"; Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"; Barcode.FORMAT_PDF417 -> "PDF417"
    Barcode.FORMAT_EAN_13 -> "EAN-13"; Barcode.FORMAT_EAN_8 -> "EAN-8"; Barcode.FORMAT_UPC_A -> "UPC-A"; Barcode.FORMAT_UPC_E -> "UPC-E"
    Barcode.FORMAT_CODE_128 -> "Code 128"; Barcode.FORMAT_CODE_39 -> "Code 39"; Barcode.FORMAT_CODE_93 -> "Code 93"; Barcode.FORMAT_CODABAR -> "Codabar"
    Barcode.FORMAT_ITF -> "ITF"; else -> "Barcode"
}

/** Ubah hasil ML Kit menjadi ScanResult. */
fun describeBarcode(b: Barcode): ScanResult {
    val raw = b.rawValue ?: b.displayValue ?: ""
    val f = fmtName(b.format)
    return when (b.valueType) {
        Barcode.TYPE_URL -> {
            val url = b.url?.url ?: raw
            ScanResult(raw, "url", "Tautan", listOf("Alamat" to url), f, extra = mapOf("url" to url))
        }
        Barcode.TYPE_WIFI -> {
            val w = b.wifi
            val enc = when (w?.encryptionType) { Barcode.WiFi.TYPE_WPA -> "WPA/WPA2"; Barcode.WiFi.TYPE_WEP -> "WEP"; else -> "Terbuka" }
            ScanResult(raw, "wifi", "Wi-Fi", listOf("Nama (SSID)" to (w?.ssid ?: "-"), "Sandi" to (w?.password ?: "-"), "Keamanan" to enc), f,
                extra = mapOf("ssid" to (w?.ssid ?: ""), "pass" to (w?.password ?: ""), "enc" to (w?.encryptionType ?: 0).toString()))
        }
        Barcode.TYPE_PHONE -> ScanResult(raw, "phone", "Nomor telepon", listOf("Nomor" to (b.phone?.number ?: raw)), f, extra = mapOf("tel" to (b.phone?.number ?: raw)))
        Barcode.TYPE_SMS -> ScanResult(raw, "sms", "SMS", listOf("Ke" to (b.sms?.phoneNumber ?: "-"), "Pesan" to (b.sms?.message ?: "")), f,
            extra = mapOf("tel" to (b.sms?.phoneNumber ?: ""), "body" to (b.sms?.message ?: "")))
        Barcode.TYPE_EMAIL -> ScanResult(raw, "email", "Email", listOf("Ke" to (b.email?.address ?: "-"), "Subjek" to (b.email?.subject ?: ""), "Isi" to (b.email?.body ?: "")), f,
            extra = mapOf("to" to (b.email?.address ?: ""), "sub" to (b.email?.subject ?: ""), "body" to (b.email?.body ?: "")))
        Barcode.TYPE_GEO -> {
            val g = b.geoPoint
            ScanResult(raw, "geo", "Lokasi", listOf("Koordinat" to "${g?.lat}, ${g?.lng}"), f, extra = mapOf("geo" to "${g?.lat},${g?.lng}"))
        }
        Barcode.TYPE_CONTACT_INFO -> {
            val c = b.contactInfo
            val name = c?.name?.formattedName ?: ""
            val tel = c?.phones?.firstOrNull()?.number ?: ""
            val mail = c?.emails?.firstOrNull()?.address ?: ""
            ScanResult(raw, "contact", "Kontak", listOf("Nama" to name, "Telepon" to tel, "Email" to mail, "Organisasi" to (c?.organization ?: "")).filter { it.second.isNotBlank() }, f,
                extra = mapOf("name" to name, "tel" to tel, "mail" to mail, "org" to (c?.organization ?: "")))
        }
        Barcode.TYPE_CALENDAR_EVENT -> {
            val e = b.calendarEvent
            ScanResult(raw, "event", "Acara", listOf("Judul" to (e?.summary ?: ""), "Tempat" to (e?.location ?: ""), "Mulai" to (e?.start?.rawValue ?: "")).filter { it.second.isNotBlank() }, f,
                extra = mapOf("title" to (e?.summary ?: ""), "loc" to (e?.location ?: ""), "desc" to (e?.description ?: "")))
        }
        Barcode.TYPE_ISBN -> ScanResult(raw, "product", "Buku (ISBN)", listOf("ISBN" to raw), f)
        Barcode.TYPE_PRODUCT -> ScanResult(raw, "product", "Produk", listOf("Kode" to raw), f)
        else -> when {
            raw.startsWith("000201") -> ScanResult(raw, "qris", "QRIS (pembayaran)", listOf("Merchant" to qrisMerchant(raw)), f)
            b.format in listOf(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E) ->
                ScanResult(raw, "product", "Produk", listOf("Kode" to raw), f)
            else -> ScanResult(raw, "text", "Teks", listOf("Isi" to raw), f)
        }
    }
}

/** Nama merchant QRIS (tag 59) bila ada. */
private fun qrisMerchant(s: String): String {
    var i = 0
    while (i + 4 <= s.length) {
        val tag = s.substring(i, i + 2)
        val len = s.substring(i + 2, i + 4).toIntOrNull() ?: return "-"
        val v = s.substring(i + 4, (i + 4 + len).coerceAtMost(s.length))
        if (tag == "59") return v
        i += 4 + len
    }
    return "-"
}

/** Analyzer CameraX: memindai tiap ~250 ms, hasil dikirim ke main thread. */
class BarcodeAnalyzer(private val onFound: (List<Barcode>) -> Unit) : ImageAnalysis.Analyzer {
    private val scanner = BarcodeScanning.getClient()
    @Volatile var paused = false
    private var last = 0L
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val now = System.currentTimeMillis()
        val img = proxy.image
        if (paused || img == null || now - last < 250) { proxy.close(); return }
        last = now
        scanner.process(InputImage.fromMediaImage(img, proxy.imageInfo.rotationDegrees))
            .addOnSuccessListener { list -> if (list.isNotEmpty()) main.post { onFound(list) } }
            .addOnCompleteListener { proxy.close() }
    }
}

/** Pindai barcode dari gambar galeri (diperkecil ke maks 2400 px supaya hemat memori; foto 50 MP tetap aman). */
fun scanImageUri(ctx: Context, uri: Uri, onDone: (List<Barcode>) -> Unit) {
    Thread {
        val bmp = runCatching {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (maxOf(o.outWidth, o.outHeight) / s > 2400) s *= 2
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = s }) }
        }.getOrNull()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        if (bmp == null) { main.post { onDone(emptyList()) }; return@Thread }
        BarcodeScanning.getClient().process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { main.post { onDone(it) } }
            .addOnFailureListener { main.post { onDone(emptyList()) } }
    }.start()
}

/** Riwayat pindai (30 terakhir) di SharedPreferences `sao_scan_history`. */
object ScanHistory {
    private const val P = "sao_scan_history"
    fun load(ctx: Context): List<Pair<Long, String>> = runCatching {
        val a = JSONArray(ctx.getSharedPreferences(P, Context.MODE_PRIVATE).getString("items", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getLong("t") to o.getString("v") } }
    }.getOrDefault(emptyList())

    fun add(ctx: Context, raw: String) {
        val list = (listOf(System.currentTimeMillis() to raw) + load(ctx).filter { it.second != raw }).take(30)
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("t", it.first).put("v", it.second)) }
        ctx.getSharedPreferences(P, Context.MODE_PRIVATE).edit().putString("items", a.toString()).apply()
    }

    fun clear(ctx: Context) = ctx.getSharedPreferences(P, Context.MODE_PRIVATE).edit().clear().apply()
}

private fun start(ctx: Context, i: Intent) {
    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(ctx, tr("Tidak ada aplikasi untuk membuka ini"), Toast.LENGTH_SHORT).show() }
}

private fun copy(ctx: Context, s: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("SAO Scan", s))
    Toast.makeText(ctx, tr("Disalin"), Toast.LENGTH_SHORT).show()
}

/** Tombol aksi sesuai jenis hasil. */
private fun actionsFor(ctx: Context, r: ScanResult): List<Pair<String, () -> Unit>> {
    val e = r.extra
    val list = mutableListOf<Pair<String, () -> Unit>>()
    when (r.kind) {
        "url" -> list += "BUKA TAUTAN" to { start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(e["url"]))) }
        "wifi" -> {
            list += "SAMBUNG WI-FI" to {
                if (Build.VERSION.SDK_INT >= 30) {
                    val b = android.net.wifi.WifiNetworkSuggestion.Builder().setSsid(e["ssid"] ?: "")
                    val pass = e["pass"].orEmpty()
                    if (pass.isNotEmpty()) { if (e["enc"] == Barcode.WiFi.TYPE_WEP.toString()) Unit else b.setWpa2Passphrase(pass) }
                    val sug = runCatching { b.build() }.getOrNull()
                    if (sug != null) start(ctx, Intent(Settings.ACTION_WIFI_ADD_NETWORKS).putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(sug)))
                    else { copy(ctx, pass); start(ctx, Intent(Settings.ACTION_WIFI_SETTINGS)) }
                } else { copy(ctx, e["pass"].orEmpty()); start(ctx, Intent(Settings.ACTION_WIFI_SETTINGS)) }
            }
            if (!e["pass"].isNullOrEmpty()) list += "SALIN SANDI" to { copy(ctx, e["pass"].orEmpty()) }
        }
        "phone" -> list += "PANGGIL" to { start(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + e["tel"]))) }
        "sms" -> list += "KIRIM SMS" to { start(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + e["tel"])).putExtra("sms_body", e["body"])) }
        "email" -> list += "KIRIM EMAIL" to {
            start(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + e["to"])).putExtra(Intent.EXTRA_SUBJECT, e["sub"]).putExtra(Intent.EXTRA_TEXT, e["body"]))
        }
        "geo" -> list += "BUKA PETA" to { start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + e["geo"] + "?q=" + e["geo"]))) }
        "contact" -> list += "SIMPAN KONTAK" to {
            start(ctx, Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
                .putExtra(ContactsContract.Intents.Insert.NAME, e["name"]).putExtra(ContactsContract.Intents.Insert.PHONE, e["tel"])
                .putExtra(ContactsContract.Intents.Insert.EMAIL, e["mail"]).putExtra(ContactsContract.Intents.Insert.COMPANY, e["org"]))
        }
        "event" -> list += "TAMBAH KE KALENDER" to {
            start(ctx, Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, e["title"]).putExtra(CalendarContract.Events.EVENT_LOCATION, e["loc"])
                .putExtra(CalendarContract.Events.DESCRIPTION, e["desc"]))
        }
        "product" -> list += "CARI PRODUK" to { start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(r.raw)))) }
        "text" -> if (r.raw.length < 200) list += "CARI DI WEB" to { start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(r.raw)))) }
    }
    list += "SALIN" to { copy(ctx, r.raw) }
    list += "BAGIKAN" to { start(ctx, Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, r.raw), null)) }
    return list
}

/** Lembar hasil pindai di bawah layar. */
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarcodeResultSheet(r: ScanResult, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(Color(0xF2101A2A))
                .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp).heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.QrCode2, null, tint = colors.accent, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr(r.title).uppercase(), style = SaoTypography.dialogTitle, color = Color.White)
                    Text(r.format, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                }
                Text("TUTUP", style = SaoTypography.chip, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onDismiss).padding(horizontal = 12.dp, vertical = 6.dp))
            }
            Spacer(Modifier.size(10.dp))
            r.lines.forEach { (k, v) ->
                Text(k, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                Text(v.ifBlank { "-" }, style = SaoTypography.dialogBody, color = Color.White, modifier = Modifier.padding(bottom = 6.dp))
            }
            when (r.kind) {
                "url" -> Text("Periksa alamatnya dulu sebelum membuka. QR bisa berisi tautan palsu.", style = SaoTypography.itemCaption, color = Color(0xFFFFCA28))
                "qris" -> Text("Ini QR pembayaran. Untuk membayar, pindai dengan aplikasi bank atau e-wallet resmi.", style = SaoTypography.itemCaption, color = Color(0xFFFFCA28))
            }
            Spacer(Modifier.size(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actionsFor(ctx, r).forEachIndexed { i, (label, act) ->
                    Text(label, style = SaoTypography.chip, color = if (i == 0) colors.textOnAccent else Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (i == 0) colors.accent else Color.White.copy(alpha = 0.12f))
                            .clickable { act() }.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            }
        }
    }
}

/** Daftar riwayat pindai. */
@Composable
fun ScanHistorySheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    val items = ScanHistory.load(ctx)
    val fmt = java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.getDefault())
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(Color(0xF2101A2A))
                .clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp).heightIn(max = 520.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("RIWAYAT PINDAI", style = SaoTypography.dialogTitle, color = colors.accent, modifier = Modifier.weight(1f))
                if (items.isNotEmpty()) Text("HAPUS", style = SaoTypography.chip, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).clickable { ScanHistory.clear(ctx); onDismiss() }.padding(horizontal = 12.dp, vertical = 6.dp))
            }
            Spacer(Modifier.size(8.dp))
            if (items.isEmpty()) Text("Belum ada hasil pindai.", style = SaoTypography.dialogBody, color = Color.White.copy(alpha = 0.7f))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                items.forEach { (t, v) ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(v) }.padding(vertical = 8.dp, horizontal = 4.dp)) {
                        Text(v, style = SaoTypography.dialogBody, color = Color.White, maxLines = 2)
                        Text(fmt.format(java.util.Date(t)), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

/** ScanResult dari teks riwayat (tanpa data ML Kit). */
fun resultFromText(raw: String): ScanResult = when {
    raw.startsWith("http://") || raw.startsWith("https://") -> ScanResult(raw, "url", "Tautan", listOf("Alamat" to raw), "QR", extra = mapOf("url" to raw))
    raw.startsWith("000201") -> ScanResult(raw, "qris", "QRIS (pembayaran)", listOf("Merchant" to qrisMerchant(raw)), "QR")
    else -> ScanResult(raw, "text", "Teks", listOf("Isi" to raw), "QR")
}
