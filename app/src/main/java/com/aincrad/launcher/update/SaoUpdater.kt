package com.aincrad.launcher.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.InflaterInputStream

/**
 * Update dalam aplikasi lewat GitHub Releases.
 * Bila tersedia patch delta untuk APK yang terpasang, hanya selisihnya yang diunduh lalu APK baru
 * disusun ulang di HP (bspatch) dan dicek SHA-256-nya sebelum dipasang. Tanpa patch: unduh APK penuh.
 */
object SaoUpdater {
    private const val BASE = "https://github.com/Darkrotto04/SAO-Launcher-X/releases/latest/download/"

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class UpToDate(val version: String) : State
        data class Available(val version: String, val downloadBytes: Long, val fullBytes: Long, val delta: Boolean, val worldBytes: Long = 0L) : State
        data class Working(val label: String, val progress: Float) : State
        data object Installing : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    private var info: JSONObject? = null

    fun currentVersion(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"

    private fun currentCode(ctx: Context): Long = runCatching {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    }.getOrDefault(0L)

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "SAOLauncherX-Updater")
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(f).use { ins -> val b = ByteArray(1 shl 16); while (true) { val n = ins.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun installedApk(ctx: Context) = File(ctx.applicationInfo.sourceDir)

    suspend fun check(ctx: Context) = withContext(Dispatchers.IO) {
        _state.value = State.Checking
        runCatching {
            val c = open(BASE + "update.json")
            if (c.responseCode != 200) error("update.json belum ada di rilis terbaru (HTTP ${c.responseCode}).")
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            info = j
            val ver = j.getString("version")
            if (j.getLong("versionCode") <= currentCode(ctx)) {
                _state.value = State.UpToDate(ver)
                return@runCatching
            }
            val mySha = sha256(installedApk(ctx))
            val p = j.optJSONObject("patches")?.optJSONObject(mySha)
            // paket dunia 3D yang berubah diunduh setelah aplikasi terpasang (WorldPack)
            val world = j.optJSONObject("world")?.takeIf { WorldPack.known(ctx) }?.let { WorldPack.missingBytes(ctx, WorldPack.parse(it)) } ?: 0L
            _state.value = if (p != null) State.Available(ver, p.getLong("size"), j.getLong("size"), true, world)
            else State.Available(ver, j.getLong("size"), j.getLong("size"), false, world)
        }.onFailure { _state.value = State.Error("Gagal cek: " + (it.message ?: it.javaClass.simpleName)) }
    }

    /** Unduh (patch atau APK penuh), susun, verifikasi, lalu buka dialog pasang sistem. */
    suspend fun update(ctx: Context) = withContext(Dispatchers.IO) {
        val j = info ?: return@withContext
        runCatching {
            val dir = File(ctx.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
            val out = File(dir, "new.apk")
            val mySha = sha256(installedApk(ctx))
            val p = j.optJSONObject("patches")?.optJSONObject(mySha)
            if (p != null) {
                val patch = File(dir, "p.saop")
                download(BASE + p.getString("name"), patch, p.getLong("size"), "Mengunduh patch")
                _state.value = State.Working("Menyusun APK baru", 0f)
                bspatch(installedApk(ctx), patch, out)
                patch.delete()
            } else {
                download(BASE + j.getString("apk"), out, j.getLong("size"), "Mengunduh APK")
            }
            _state.value = State.Working("Memverifikasi", 1f)
            if (sha256(out) != j.getString("sha256")) error("Verifikasi gagal (SHA-256 tidak cocok). Coba lagi.")
            install(ctx, out)
        }.onFailure { _state.value = State.Error("Update gagal: " + (it.message ?: it.javaClass.simpleName)) }
    }

    private fun download(url: String, to: File, size: Long, label: String) {
        val c = open(url)
        if (c.responseCode != 200) error("Unduhan gagal (HTTP ${c.responseCode}).")
        var done = 0L
        c.inputStream.use { ins ->
            BufferedOutputStream(to.outputStream(), 1 shl 16).use { os ->
                val b = ByteArray(1 shl 16)
                while (true) {
                    val n = ins.read(b); if (n < 0) break
                    os.write(b, 0, n); done += n
                    _state.value = State.Working(label, if (size > 0) (done.toFloat() / size).coerceIn(0f, 1f) else 0f)
                }
            }
        }
    }

    /** bspatch dengan blok ctrl/diff/extra terkompres zlib (lihat tools/make_patches.py). */
    private fun bspatch(oldFile: File, patch: File, out: File) {
        val old = oldFile.readBytes()
        val head = DataInputStream(FileInputStream(patch)).use { d ->
            val magic = ByteArray(8); d.readFully(magic)
            if (String(magic) != "SAOPATCH") error("Patch rusak.")
            longArrayOf(d.readLong(), d.readLong(), d.readLong())
        }
        val (newSize, ctrlLen, diffLen) = Triple(head[0], head[1], head[2])
        fun section(off: Long) = DataInputStream(InflaterInputStream(FileInputStream(patch).also { it.channel.position(off) }, java.util.zip.Inflater(), 1 shl 16).buffered(1 shl 16))
        val ctrl = section(32)
        val diff = section(32 + ctrlLen)
        val extra = section(32 + ctrlLen + diffLen)
        var oldPos = 0L
        var newPos = 0L
        val buf = ByteArray(1 shl 16)
        BufferedOutputStream(out.outputStream(), 1 shl 16).use { os ->
            while (newPos < newSize) {
                val x = ctrl.readLong(); val y = ctrl.readLong(); val z = ctrl.readLong()
                var left = x
                while (left > 0) {
                    val n = minOf(left, buf.size.toLong()).toInt()
                    diff.readFully(buf, 0, n)
                    for (i in 0 until n) {
                        val o = oldPos + i
                        if (o >= 0 && o < old.size) buf[i] = (buf[i] + old[o.toInt()]).toByte()
                    }
                    os.write(buf, 0, n)
                    oldPos += n; newPos += n; left -= n
                }
                left = y
                while (left > 0) {
                    val n = minOf(left, buf.size.toLong()).toInt()
                    extra.readFully(buf, 0, n)
                    os.write(buf, 0, n)
                    newPos += n; left -= n
                }
                oldPos += z
                _state.value = State.Working("Menyusun APK baru", (newPos.toFloat() / newSize).coerceIn(0f, 1f))
            }
        }
        ctrl.close(); diff.close(); extra.close()
    }

    private fun install(ctx: Context, apk: File) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            _state.value = State.Error("Izinkan \"Pasang aplikasi tak dikenal\" untuk SAO Launcher, lalu tekan PERBARUI lagi.")
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        _state.value = State.Installing
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            s.openWrite("base.apk", 0, apk.length()).use { os -> apk.inputStream().use { it.copyTo(os, 1 shl 16) }; s.fsync(os) }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val intent = PendingIntent.getBroadcast(ctx, 7001, Intent(ctx, UpdateReceiver::class.java), flags)
            s.commit(intent.intentSender)
        }
    }

    internal fun onStatus(status: Int, msg: String?) {
        if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            _state.value = State.Error("Pemasangan dibatalkan/gagal${msg?.let { ": $it" } ?: ""}.")
        }
    }
}

/** Menerima status PackageInstaller; menampilkan dialog konfirmasi sistem bila diperlukan. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) else intent.getParcelableExtra(Intent.EXTRA_INTENT))
            confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { context.startActivity(it) }
        }
        SaoUpdater.onStatus(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
    }
}
