package com.aincrad.launcher.update

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.PowerManager
import com.aincrad.launcher.ui.i18n.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

/**
 * Data dunia 3D. APK hanya berisi launcher dan mesinnya; isi dunia diunduh terpisah dalam beberapa paket.
 *
 * - Daftar paket milik versi ini ada di assets/world.json (dibuat tools/make_world_packs.py).
 * - Nama paket memuat hash isinya, jadi setelah aplikasi diperbarui hanya paket yang berubah yang diunduh.
 * - Unduhan bisa dilanjutkan, dan tiap paket dicek SHA-256 sebelum dipakai.
 */
object WorldPack {
    private const val BASE = "https://github.com/Darkrotto04/SAO-Launcher-X/releases/download/world-data/"
    private const val DONE = "lengkap"
    private const val SPARE = 150L * 1_048_576

    data class Pack(val name: String, val file: String, val sha: String, val size: Long, val gz: Long)

    sealed interface State {
        data object Idle : State
        data class Working(val done: Long, val total: Long, val note: String = "") : State
        data class Failed(val message: String) : State
        data object Ready : State
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    private var job: Job? = null
    @Volatile private var packs: List<Pack>? = null
    @Volatile private var ready = false
    @Volatile private var pictures: ZipFile? = null

    // File mesin 3D harus di dalam filesDir: Godot menolak folder lain.
    private fun dir(ctx: Context) = File(ctx.filesDir, "world").apply { mkdirs() }

    fun parse(j: JSONObject): List<Pack> {
        val a = j.optJSONArray("packs") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { Pack(it.getString("n"), it.getString("f"), it.getString("sha"), it.getLong("size"), it.getLong("gz")) }
    }

    private fun own(ctx: Context): List<Pack> = packs ?: runCatching {
        parse(JSONObject(ctx.assets.open("world.json").bufferedReader().use { it.readText() }))
    }.getOrDefault(emptyList()).also { packs = it }

    private fun has(ctx: Context, p: Pack) = File(dir(ctx), p.file).length() == p.size

    fun missing(ctx: Context, list: List<Pack> = own(ctx)): List<Pack> = list.filter { !has(ctx, it) }

    fun missingBytes(ctx: Context, list: List<Pack> = own(ctx)): Long = missing(ctx, list).sumOf { it.gz }

    fun ready(ctx: Context): Boolean {
        if (!ready) ready = own(ctx).isNotEmpty() && missing(ctx).isEmpty()
        return ready
    }

    /** Pernah diunduh sebelumnya (berarti tinggal pembaruan kecil). */
    fun known(ctx: Context): Boolean = File(dir(ctx), DONE).exists()

    fun metered(ctx: Context): Boolean = runCatching { ctx.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered }.getOrDefault(true)

    fun lowMemory(ctx: Context): Boolean = runCatching {
        ActivityManager.MemoryInfo().also { ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem < 3_600_000_000L
    }.getOrDefault(false)

    /** Argumen mesin Godot: paket inti + daftar paket lainnya. */
    fun commandLine(ctx: Context): List<String> {
        val d = dir(ctx)
        val all = own(ctx).filter { it.file.endsWith(".pck") }
        val core = all.firstOrNull { it.name == "core" } ?: return emptyList()
        val list = File(d, "packs_${android.os.Process.myPid()}.txt")
        list.writeText(all.filter { it !== core }.joinToString("\n") { File(d, it.file).canonicalPath })
        return listOf("--main-pack", File(d, core.file).canonicalPath, "--", "--packs=" + list.canonicalPath)
    }

    /** Potret kelas (`<kelas>_<m|f>_<sudut>.webp`) dari paket char3d. */
    fun picture(ctx: Context, name: String): ByteArray? = runCatching {
        val z = pictures ?: synchronized(this) {
            pictures ?: own(ctx).firstOrNull { it.name == "char3d" && has(ctx, it) }?.let { ZipFile(File(dir(ctx), it.file)) }?.also { pictures = it }
        }
        z?.getEntry(name)?.let { e -> z.getInputStream(e).use { it.readBytes() } }
    }.getOrNull()

    fun pause() {
        job?.cancel()
        job = null
        if (_state.value is State.Working) _state.value = State.Idle
    }

    fun start(context: Context) {
        val ctx = context.applicationContext
        if (job?.isActive == true) return
        if (ready(ctx)) { _state.value = State.Ready; return }
        job = scope.launch {
            val lock = runCatching { ctx.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sao:world").apply { acquire(60 * 60_000L) } }.getOrNull()
            try {
                fetchAll(ctx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = State.Failed(if (e is IOException && e !is WorldError) tr("Koneksi terputus. Tekan LANJUTKAN, unduhan diteruskan dari titik terakhir.") else e.message ?: e.javaClass.simpleName)
            } finally {
                runCatching { lock?.release() }
            }
        }
    }

    private class WorldError(m: String) : IOException(m)

    private suspend fun fetchAll(ctx: Context) {
        val todo = missing(ctx)
        if (own(ctx).isEmpty()) throw WorldError(tr("Daftar data dunia 3D tidak ada di aplikasi ini."))
        val d = dir(ctx)
        val parts = d.listFiles().orEmpty().filter { it.name.endsWith(".part") }.associate { it.name to it.length() }
        val need = todo.sumOf { it.size } + (todo.maxOfOrNull { it.gz } ?: 0L) + SPARE - parts.values.sum()
        if (d.usableSpace < need) throw WorldError(tr("Ruang penyimpanan kurang. Kosongkan sekitar") + " ${(need - d.usableSpace) / 1_048_576 + 1} MB.")
        val total = todo.sumOf { it.gz }
        var before = 0L
        for (p in todo) {
            var tries = 0
            while (true) {
                try {
                    fetch(d, p) { n -> _state.value = State.Working(before + n, total) }
                    break
                } catch (e: IOException) {
                    coroutineContext.ensureActive()
                    if (e is WorldError || ++tries > 5) throw e
                    _state.value = State.Working(before + File(d, p.file + ".part").length(), total, tr("Koneksi lemah, mencoba lagi…"))
                    delay(1500L * tries)
                }
            }
            before += p.gz
        }
        File(d, DONE).createNewFile()
        val keep = own(ctx).map { it.file }.toSet() + DONE
        d.listFiles().orEmpty().filter { it.name !in keep }.forEach { it.delete() }
        ready = false
        if (!ready(ctx)) throw WorldError(tr("Data dunia 3D belum lengkap. Tekan LANJUTKAN."))
        _state.value = State.Ready
    }

    private suspend fun fetch(d: File, p: Pack, progress: (Long) -> Unit) {
        val part = File(d, p.file + ".part")
        if (part.length() > p.gz) part.delete()
        if (part.length() < p.gz) {
            val from = part.length()
            val c = (URL(BASE + p.file + ".gz").openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SAOLauncherX-Updater")
                setRequestProperty("Accept-Encoding", "identity")
                if (from > 0) setRequestProperty("Range", "bytes=$from-")
            }
            try {
                val code = c.responseCode
                if (code == 404) throw WorldError(tr("Data dunia 3D untuk versi ini tidak ditemukan. Perbarui aplikasi dulu."))
                if (code != 200 && code != 206) throw IOException("HTTP $code")
                var done = if (code == 206) from else 0L
                c.inputStream.use { ins ->
                    FileOutputStream(part, code == 206).use { os ->
                        val b = ByteArray(1 shl 16)
                        var shown = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = ins.read(b)
                            if (n < 0) break
                            os.write(b, 0, n)
                            done += n
                            if (done - shown > 200_000) { shown = done; progress(done) }
                        }
                    }
                }
            } finally {
                c.disconnect()
            }
            if (part.length() != p.gz) { if (part.length() > p.gz) part.delete(); throw IOException("unduhan terpotong") }
        }
        // buka dan periksa; berkas baru bernama akhir setelah hash-nya cocok
        val tmp = File(d, p.file + ".tmp")
        val md = MessageDigest.getInstance("SHA-256")
        try {
            GZIPInputStream(FileInputStream(part), 1 shl 16).use { ins ->
                FileOutputStream(tmp).use { os ->
                    val b = ByteArray(1 shl 16)
                    while (true) {
                        val n = ins.read(b)
                        if (n < 0) break
                        md.update(b, 0, n)
                        os.write(b, 0, n)
                    }
                    os.fd.sync()
                }
            }
        } catch (e: IOException) {
            part.delete(); tmp.delete()
            throw e
        }
        part.delete()
        if (md.digest().joinToString("") { "%02x".format(it) } != p.sha) { tmp.delete(); throw IOException("hash tidak cocok") }
        if (!tmp.renameTo(File(d, p.file))) throw IOException("rename")
        progress(p.gz)
    }
}
