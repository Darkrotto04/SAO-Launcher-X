package com.aincrad.launcher.apps

import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.i18n.tr
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Satu sandi tersimpan. `host` = nama situs (mis. accounts.google.com). */
data class PwEntry(val host: String, val user: String, val pass: String, val note: String = "", val time: Long = System.currentTimeMillis())

/** Enkripsi AES-GCM dengan kunci di Android Keystore (kunci tidak bisa dibaca aplikasi lain atau disalin keluar HP). */
private object PwCrypto {
    private const val ALIAS = "sao_pw_key"
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
        )
        return g.generateKey()
    }
    fun enc(b: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return c.iv + c.doFinal(b)
    }
    fun dec(b: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
        return c.doFinal(b, 12, b.size - 12)
    }
}

/** Domain dasar untuk mencocokkan subdomain (login.bank.co.id ~ www.bank.co.id). */
fun baseDomain(host: String): String {
    val p = host.lowercase().removePrefix("www.").split('.')
    if (p.size <= 2) return p.joinToString(".")
    val second = p[p.size - 2]
    val n = if (p.last().length == 2 && second in setOf("co", "ac", "or", "go", "com", "net", "web", "sch", "my", "org", "gov")) 3 else 2
    return p.takeLast(n).joinToString(".")
}

/** Brankas sandi SAO Browser: file terenkripsi `filesDir/pw.vault` + pengaturan di prefs `sao_pw`. */
class PasswordVault(private val ctx: Context) {
    private val file = File(ctx.filesDir, "pw.vault")
    private val prefs = ctx.getSharedPreferences("sao_pw", Context.MODE_PRIVATE)
    val entries = mutableStateListOf<PwEntry>().apply { addAll(load()) }
    var offerSave by mutableStateOf(prefs.getBoolean("offer", true))
    var autoFill by mutableStateOf(prefs.getBoolean("fill", true))
    val never = mutableStateListOf<String>().apply { addAll(prefs.getStringSet("never", emptySet()).orEmpty()) }

    private fun load(): List<PwEntry> = runCatching {
        if (!file.exists()) return emptyList()
        val a = JSONArray(String(PwCrypto.dec(file.readBytes())))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> PwEntry(o.getString("h"), o.optString("u"), o.optString("p"), o.optString("n"), o.optLong("t")) } }
    }.getOrDefault(emptyList())

    private fun persist() {
        val a = JSONArray()
        entries.forEach { a.put(JSONObject().put("h", it.host).put("u", it.user).put("p", it.pass).put("n", it.note).put("t", it.time)) }
        runCatching { file.writeBytes(PwCrypto.enc(a.toString().toByteArray())) }
    }

    fun saveSettings() {
        prefs.edit().putBoolean("offer", offerSave).putBoolean("fill", autoFill).putStringSet("never", never.toSet()).apply()
    }

    fun forSite(host: String): List<PwEntry> {
        val h = host.lowercase().removePrefix("www.")
        val b = baseDomain(h)
        return entries.filter { it.host.removePrefix("www.") == h } + entries.filter { it.host.removePrefix("www.") != h && baseDomain(it.host) == b }
    }

    /** null = sudah sama persis; true = sandi baru; false = memperbarui sandi akun yang ada. */
    fun kindOf(host: String, user: String, pass: String): Boolean? {
        val old = entries.firstOrNull { it.host.equals(host, true) && it.user == user } ?: return true
        return if (old.pass == pass) null else false
    }

    fun put(e: PwEntry) {
        val i = entries.indexOfFirst { it.host.equals(e.host, true) && it.user == e.user }
        if (i >= 0) entries[i] = e else entries.add(0, e)
        persist()
    }

    fun remove(e: PwEntry) { entries.remove(e); persist() }

    /** Impor CSV ekspor Chrome / Google Password Manager: name,url,username,password,note. Hasil = jumlah baru. */
    fun importCsv(text: String): Int {
        val rows = parseCsv(text)
        if (rows.isEmpty()) return 0
        val head = rows.first().map { it.trim().lowercase() }
        val iu = head.indexOf("url"); val iuser = head.indexOf("username"); val ip = head.indexOf("password"); val inote = head.indexOf("note")
        if (iu < 0 || ip < 0) return -1
        var n = 0
        rows.drop(1).forEach { r ->
            val url = r.getOrNull(iu).orEmpty()
            val host = Uri.parse(url).host ?: url.substringAfter("://").substringBefore('/')
            val pass = r.getOrNull(ip).orEmpty()
            if (host.isBlank() || pass.isEmpty()) return@forEach
            val e = PwEntry(host, r.getOrNull(iuser).orEmpty(), pass, r.getOrNull(inote).orEmpty())
            if (kindOf(e.host, e.user, e.pass) != null) n++
            val i = entries.indexOfFirst { it.host.equals(e.host, true) && it.user == e.user }
            if (i >= 0) entries[i] = e else entries.add(e)
        }
        persist()
        return n
    }

    fun exportCsv(): String {
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        return "name,url,username,password,note\n" + entries.joinToString("\n") { e ->
            listOf(e.host, "https://${e.host}/", e.user, e.pass, e.note).joinToString(",") { q(it) }
        }
    }
}

private fun parseCsv(s: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var inQ = false
    var i = 0
    while (i < s.length) {
        val c = s[i]
        when {
            inQ && c == '"' && i + 1 < s.length && s[i + 1] == '"' -> { cell.append('"'); i++ }
            c == '"' -> inQ = !inQ
            !inQ && c == ',' -> { row.add(cell.toString()); cell.clear() }
            !inQ && (c == '\n' || c == '\r') -> {
                if (c == '\r' && i + 1 < s.length && s[i + 1] == '\n') i++
                row.add(cell.toString()); cell.clear()
                if (row.any { it.isNotEmpty() }) rows.add(row)
                row = mutableListOf()
            }
            else -> cell.append(c)
        }
        i++
    }
    row.add(cell.toString())
    if (row.any { it.isNotEmpty() }) rows.add(row)
    return rows
}

/** Minta kunci layar / sidik jari sebelum menampilkan sandi (seperti Chrome). */
fun pwAuthenticate(act: Activity, title: String, onOk: () -> Unit) {
    val km = act.getSystemService(KeyguardManager::class.java)
    if (km?.isDeviceSecure != true) {
        Toast.makeText(act, tr("Pasang kunci layar (PIN, pola atau sidik jari) dulu untuk melindungi sandi."), Toast.LENGTH_LONG).show()
        return
    }
    if (Build.VERSION.SDK_INT < 29) { onOk(); return }
    val b = BiometricPrompt.Builder(act).setTitle(tr(title)).setSubtitle(tr("Konfirmasi bahwa ini kamu"))
    if (Build.VERSION.SDK_INT >= 30) {
        b.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    } else {
        @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
    }
    runCatching {
        b.build().authenticate(CancellationSignal(), act.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onOk() }
        })
    }.onFailure { Toast.makeText(act, tr("Verifikasi tidak tersedia"), Toast.LENGTH_SHORT).show() }
}

/** Skrip pengamat formulir login: kirim user+sandi ke aplikasi saat formulir dikirim. Tidak pernah membaca sandi tersimpan. */
const val PW_CAPTURE_JS = """(function(){if(window.__saoPw)return;window.__saoPw=1;
function grab(){var ps=document.querySelectorAll('input[type=password]');var p=null;for(var i=0;i<ps.length;i++){if(ps[i].value){p=ps[i];}}if(!p)return;
var ins=Array.prototype.slice.call(document.querySelectorAll('input'));var idx=ins.indexOf(p);var u='';
for(var j=idx-1;j>=0;j--){var t=(ins[j].type||'text').toLowerCase();if((t=='text'||t=='email'||t=='tel')&&ins[j].value){u=ins[j].value;break;}}
try{SaoPw.onSubmit(u,p.value);}catch(e){}}
document.addEventListener('submit',function(){grab()},true);
document.addEventListener('click',function(e){var b=e.target&&e.target.closest&&e.target.closest('button,input[type=submit],input[type=button],[role=button],a');if(b)setTimeout(grab,0)},true);
document.addEventListener('keydown',function(e){if(e.key=='Enter'&&e.target&&e.target.type=='password')grab()},true);
window.addEventListener('pagehide',grab,true);
var n=0;function chk(){try{SaoPw.hasLogin(!!document.querySelector('input[type=password]'))}catch(e){};if(++n<8)setTimeout(chk,1500)}chk();
})();"""

/** Isi user + sandi ke formulir halaman (hanya dipanggil setelah pengguna memilih akun). */
fun pwFillJs(user: String, pass: String): String = """(function(u,p){var ps=document.querySelectorAll('input[type=password]');if(!ps.length)return;var pw=ps[0];
function set(el,v){var d=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value');d.set.call(el,v);el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}));}
var ins=Array.prototype.slice.call(document.querySelectorAll('input'));var idx=ins.indexOf(pw);
for(var j=idx-1;j>=0;j--){var t=(ins[j].type||'text').toLowerCase();if(t=='text'||t=='email'||t=='tel'){if(u)set(ins[j],u);break;}}
set(pw,p);})(${JSONObject.quote(user)},${JSONObject.quote(pass)})"""

private fun copyText(ctx: Context, s: String, label: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText(label, s)
    if (Build.VERSION.SDK_INT >= 33) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    cm.setPrimaryClip(clip)
    Toast.makeText(ctx, tr("Disalin"), Toast.LENGTH_SHORT).show()
}

private fun strength(p: String): Int {
    var s = 0
    if (p.length >= 8) s++; if (p.length >= 12) s++
    if (p.any { it.isDigit() } && p.any { it.isLetter() }) s++
    if (p.any { !it.isLetterOrDigit() }) s++
    if (p.any { it.isUpperCase() } && p.any { it.isLowerCase() }) s++
    return s
}

/** Panel Pengelola Sandi (dibuka setelah verifikasi kunci layar). */
@Composable
fun PasswordPanel(vault: PasswordVault, act: Activity) {
    val ctx = LocalContext.current
    val accent = SaoTheme.colors.accent
    var query by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(setOf<PwEntry>()) }
    var edit by remember { mutableStateOf<PwEntry?>(null) }
    var adding by remember { mutableStateOf(false) }
    var confirmExport by remember { mutableStateOf(false) }
    var importHelp by remember { mutableStateOf(false) }
    var checkup by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull().orEmpty()
            val n = vault.importCsv(text)
            Toast.makeText(ctx, if (n < 0) tr("File bukan ekspor sandi Chrome (butuh kolom url & password).") else tr("Sandi diimpor: ") + n + tr(". Hapus file CSV-nya sekarang, isinya tidak terenkripsi."), Toast.LENGTH_LONG).show()
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(vault.exportCsv().toByteArray()) } }
            .onSuccess { Toast.makeText(ctx, tr("Diekspor. Simpan file ini baik-baik, isinya tidak terenkripsi."), Toast.LENGTH_LONG).show() }
    }
    val list = vault.entries.filter { query.isBlank() || it.host.contains(query, true) || it.user.contains(query, true) }.sortedBy { it.host }

    Column(Modifier.fillMaxSize().background(SaoAppColors.Bg2).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PENGELOLA SANDI", style = SaoTypography.panelTitle, color = accent, modifier = Modifier.weight(1f))
            Text("${vault.entries.size}", style = SaoTypography.chip, color = SaoAppColors.Muted)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SaoButton("+ TAMBAH") { adding = true }
            SaoButton("IMPOR CHROME") { importHelp = true }
            SaoButton("EKSPOR", color = Color(0xFF546E7A)) { confirmExport = true }
            SaoButton("PERIKSA", color = Color(0xFF546E7A)) { checkup = !checkup }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tawarkan simpan", style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.weight(1f))
            Text(if (vault.offerSave) "ON" else "OFF", style = SaoTypography.chip, color = if (vault.offerSave) accent else SaoAppColors.Muted,
                modifier = Modifier.clickable { vault.offerSave = !vault.offerSave; vault.saveSettings() }.padding(8.dp))
            Text("Isi otomatis", style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Text(if (vault.autoFill) "ON" else "OFF", style = SaoTypography.chip, color = if (vault.autoFill) accent else SaoAppColors.Muted,
                modifier = Modifier.clickable { vault.autoFill = !vault.autoFill; vault.saveSettings() }.padding(8.dp))
        }
        BasicTextField(
            query, { query = it }, singleLine = true, textStyle = TextStyle(color = Color.White), cursorBrush = SolidColor(accent),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 10.dp),
            decorationBox = { inner -> if (query.isEmpty()) Text("Cari situs atau nama pengguna", style = SaoTypography.itemCaption, color = SaoAppColors.Muted); inner() },
        )
        if (checkup) {
            val reused = vault.entries.groupBy { it.pass }.filter { it.value.size > 1 }.values.flatten().toSet()
            val weak = vault.entries.filter { strength(it.pass) <= 2 }.toSet()
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.06f)).padding(10.dp)) {
                Text("PEMERIKSAAN SANDI", style = SaoTypography.chip, color = accent)
                Text(tr("Dipakai ulang: ") + reused.size + " · " + tr("Lemah: ") + weak.size, style = SaoTypography.dialogBody, color = Color.White)
                Text("Ganti sandi yang dipakai di banyak situs atau yang pendek/sederhana.", style = SaoTypography.itemCaption, color = SaoAppColors.Muted)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (vault.entries.isEmpty()) Text("Belum ada sandi. Login di situs mana pun, SAO Browser akan menawarkan untuk menyimpan. Atau impor dari Chrome.", style = SaoTypography.itemTitle, color = SaoAppColors.Muted)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list, key = { it.host + "|" + it.user }) { e ->
                val vis = e in shown
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SaoAppColors.Panel).border(1.dp, SaoAppColors.Line, RoundedCornerShape(12.dp)).clickable { edit = e }.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Key, null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.host, style = SaoTypography.chip, color = Color.White, maxLines = 1)
                            Text(e.user.ifBlank { "(tanpa nama pengguna)" }, style = SaoTypography.itemCaption, color = SaoAppColors.Muted, maxLines = 1)
                            Text(if (vis) e.pass else "••••••••", style = SaoTypography.itemCaption, color = Color.White, maxLines = 1)
                        }
                        Icon(if (vis) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Tampilkan sandi", tint = Color.White,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(50)).clickable { shown = if (vis) shown - e else shown + e }.padding(7.dp))
                        Icon(Icons.Filled.ContentCopy, "Salin sandi", tint = Color.White,
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(50)).clickable { copyText(ctx, e.pass, "password") }.padding(7.dp))
                    }
                }
            }
        }
    }

    if (importHelp) AlertDialog(
        onDismissRequest = { importHelp = false },
        title = { Text("Impor dari Chrome") },
        text = {
            Text(
                "Aplikasi lain tidak bisa membaca sandi Chrome langsung (dikunci sistem). Caranya:\n" +
                    "1. Buka Chrome → ⋮ → Setelan → Pengelola Sandi Google → ⚙ Setelan → Ekspor sandi.\n" +
                    "2. Simpan file \"Chrome Passwords.csv\".\n" +
                    "3. Ketuk PILIH FILE di sini dan pilih file itu.\n" +
                    "4. Setelah berhasil, hapus file CSV tersebut karena isinya tidak terenkripsi.",
            )
        },
        confirmButton = { TextButton(onClick = { importHelp = false; importer.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")) }) { Text("PILIH FILE") } },
        dismissButton = { TextButton(onClick = { importHelp = false }) { Text("BATAL") } },
    )
    if (confirmExport) AlertDialog(
        onDismissRequest = { confirmExport = false },
        title = { Text("Ekspor sandi?") },
        text = { Text("File CSV berisi semua sandi tanpa enkripsi. Siapa pun yang memegang file itu bisa membacanya.") },
        confirmButton = {
            TextButton(onClick = {
                confirmExport = false
                pwAuthenticate(act, "Ekspor sandi") { exporter.launch("SAO Passwords.csv") }
            }) { Text("EKSPOR") }
        },
        dismissButton = { TextButton(onClick = { confirmExport = false }) { Text("BATAL") } },
    )
    if (adding || edit != null) {
        val e0 = edit
        var host by remember(e0) { mutableStateOf(e0?.host ?: "") }
        var user by remember(e0) { mutableStateOf(e0?.user ?: "") }
        var pass by remember(e0) { mutableStateOf(e0?.pass ?: "") }
        var note by remember(e0) { mutableStateOf(e0?.note ?: "") }
        AlertDialog(
            onDismissRequest = { adding = false; edit = null },
            title = { Text(if (e0 == null) "Tambah sandi" else "Ubah sandi") },
            text = {
                Column {
                    OutlinedTextField(host, { host = it.trim() }, label = { Text("Situs (mis. accounts.google.com)") }, singleLine = true)
                    OutlinedTextField(user, { user = it }, label = { Text("Nama pengguna") }, singleLine = true)
                    OutlinedTextField(pass, { pass = it }, label = { Text("Sandi") }, singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan") })
                    if (e0 != null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { copyText(ctx, e0.user, "user") }) { Text("SALIN NAMA") }
                        TextButton(onClick = { vault.remove(e0); edit = null }) {
                            Icon(Icons.Filled.Delete, null, tint = Color(0xFFE53935)); Text("HAPUS", color = Color(0xFFE53935))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = host.isNotBlank() && pass.isNotEmpty(), onClick = {
                    if (e0 != null && (e0.host != host || e0.user != user)) vault.remove(e0)
                    vault.put(PwEntry(host.removePrefix("https://").removePrefix("http://").substringBefore('/'), user, pass, note))
                    adding = false; edit = null
                }) { Text("SIMPAN") }
            },
            dismissButton = { TextButton(onClick = { adding = false; edit = null }) { Text("BATAL") } },
        )
    }
}
