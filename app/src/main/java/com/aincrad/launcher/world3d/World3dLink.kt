package com.aincrad.launcher.world3d

import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.io.File

/**
 * Penghubung launcher (proses utama) dengan dunia 3D Godot (proses ":world3d").
 *
 * - Sesi (karakter, area, grafis, bahasa, gerbang terkunci) dikirim lewat extra Intent sebagai JSON.
 * - Hasil kembali lewat file di filesDir, karena kedua proses tidak berbagi memori:
 *   [PENDING] = satu baris JSON per monster yang dikalahkan, [EXIT] = tujuan saat keluar.
 * - Laporan dipisah per slot karakter, jadi laporan satu karakter tidak pernah masuk ke karakter lain.
 * - Proses utama mengganti nama [PENDING] dulu sebelum membaca, jadi baris yang ditulis
 *   proses 3D sesudahnya masuk ke file baru dan tidak hilang.
 */
object World3dLink {
    const val EXTRA_SESSION = "sao3d_session"
    private const val PENDING = "world3d_pending"
    private const val EXIT = "world3d_exit.json"

    fun launch(context: Context, session: JSONObject) {
        // SINGLE_TOP: bila dunia 3D masih hidup (kembali dari layanan NPC), Activity yang sama
        // menerima sesi baru lewat onNewIntent dan tidak memuat ulang dunia.
        // Selain itu (login, ganti karakter, editor tampilan) dunia lama ditutup dulu: dunia yang masih hidup
        // memegang model dan data karakter sebelumnya.
        val resume = session.has("resume")
        if (!resume) stop(context)
        val intent = Intent(context, Sao3DActivity::class.java)
            .putExtra(EXTRA_SESSION, session.toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (resume) Intent.FLAG_ACTIVITY_SINGLE_TOP else Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
    }

    /** Akhiri dunia 3D yang masih hidup di latar; progresnya sudah tercatat lewat [appendKill]. */
    fun stop(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        am.appTasks.filter { it.taskInfo?.baseIntent?.component?.className == Sao3DActivity::class.java.name }.forEach { it.finishAndRemoveTask() }
        am.runningAppProcesses.orEmpty().filter { it.processName == context.packageName + ":world3d" }
            .forEach { android.os.Process.killProcess(it.pid) }
        clearLive(context)
    }

    /** Potret ulang model akun di proses terpisah (lihat [Sao3DBakeActivity]). */
    fun launchBake(context: Context, session: JSONObject) {
        context.startActivity(
            Intent(context, Sao3DBakeActivity::class.java)
                .putExtra(EXTRA_SESSION, session.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
    }

    /** Dipanggil dari proses 3D (thread Godot): tambahkan satu laporan kill. */
    @Synchronized
    fun appendKill(context: Context, slot: Int, json: String) {
        runCatching {
            File(context.filesDir, pendingName(slot)).appendText(JSONObject(json).toString() + "\n")
        }
    }

    private fun pendingName(slot: Int) = "${PENDING}_$slot.jsonl"

    /** Dipanggil dari proses 3D saat pemain keluar. */
    fun writeExit(context: Context, json: String) {
        runCatching {
            val tmp = File(context.filesDir, "$EXIT.tmp")
            tmp.writeText(JSONObject(json).toString())
            tmp.renameTo(File(context.filesDir, EXIT))
        }
    }

    /** Ambil (dan hapus) laporan dunia 3D karakter [slot] yang belum diproses, urut sesuai kejadiannya. */
    fun consumeEvents(context: Context, slot: Int): List<JSONObject> {
        val dir = context.filesDir
        val out = mutableListOf<JSONObject>()
        // berkas bersama dari versi sampai 1.0.193
        File(dir, "$PENDING.jsonl").let { old -> if (old.exists() && !File(dir, pendingName(slot)).exists()) old.renameTo(File(dir, pendingName(slot))) }
        val work = File(dir, pendingName(slot) + ".work")
        // sisa proses yang terhenti di tengah jalan ikut dibaca lebih dulu
        if (!work.exists() && !File(dir, pendingName(slot)).renameTo(work)) return out
        runCatching {
            work.readLines().forEach { line -> if (line.isNotBlank()) runCatching { out += JSONObject(line) } }
        }
        work.delete()
        return out
    }

    /** Tujuan saat pemain keluar dari dunia 3D; null = belum keluar. */
    fun consumeExit(context: Context): String? {
        val exit = File(context.filesDir, EXIT)
        if (!exit.exists()) return null
        val g = runCatching { JSONObject(exit.readText()).optString("goto", "") }.getOrNull()
        exit.delete()
        return g
    }

    /**
     * Titik terakhir pemain di dunia 3D ({"slot", "area", "x", "y", "z", "yaw", "hp", "mp"}), ditulis berkala dan saat diminimalkan.
     * Berkas ini hanya ada selama pemain belum KELUAR, jadi membuka dunia lagi langsung melanjutkan tanpa layar login.
     */
    private fun liveFile(context: Context) = File(context.filesDir, "world3d_spot.json")
    private const val LIVE_HOURS = 24

    fun writeLive(context: Context, json: String) {
        runCatching {
            val tmp = File(context.filesDir, "world3d_live.tmp")
            tmp.writeText(JSONObject(json).toString())
            tmp.renameTo(liveFile(context))
        }
    }

    /**
     * Catatan pembukaan dunia 3D: "fails" naik saat mesin dibuka dan kembali 0 begitu dunianya tampil.
     * Dua kali berturut-turut tidak sampai tampil (driver Vulkan bermasalah) = selanjutnya memakai mode kompatibel (OpenGL).
     * Dicoba lagi dengan Vulkan setelah aplikasi diperbarui.
     */
    private fun bootFile(context: Context) = File(context.filesDir, "world3d_boot.json")

    private fun boot(context: Context): JSONObject {
        val code = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val o = runCatching { JSONObject(bootFile(context).readText()) }.getOrNull()
        return if (o != null && o.optLong("v") == code) o else JSONObject().put("v", code)
    }

    /** Dipanggil saat mesin 3D dibuka. [count] = sesi dunia (bukan editor atau potret). true = pakai mode kompatibel. */
    fun bootStart(context: Context, count: Boolean): Boolean = runCatching {
        val o = boot(context)
        if (o.optInt("fails") >= 2) o.put("gl", true)
        if (count) bootFile(context).writeText(o.put("fails", o.optInt("fails") + 1).toString())
        o.optBoolean("gl")
    }.getOrDefault(false)

    fun bootOk(context: Context) {
        runCatching { val o = boot(context); if (o.optInt("fails") > 0) bootFile(context).writeText(o.put("fails", 0).toString()) }
    }

    /** Dunia 3D terakhir mati sebelum sempat tampil. */
    fun bootFailed(context: Context): Boolean = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        boot(context).optInt("fails") > 0 && am.runningAppProcesses.orEmpty().none { it.processName == context.packageName + ":world3d" }
    }.getOrDefault(false)

    fun clearLive(context: Context) { liveFile(context).delete() }

    fun live(context: Context): JSONObject? {
        val f = liveFile(context)
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > LIVE_HOURS * 3_600_000L) return null
        return runCatching { JSONObject(f.readText()) }.getOrNull()
    }

    /** Titik terakhir untuk melanjutkan. Dua kali gagal (dunia tidak sempat tampil) = kembali lewat login. */
    fun takeLive(context: Context): JSONObject? {
        val o = live(context) ?: return null
        val tries = o.optInt("tries")
        if (tries >= 2) { clearLive(context); return null }
        val at = liveFile(context).lastModified()
        writeLive(context, JSONObject(o.toString()).put("tries", tries + 1).toString())
        liveFile(context).setLastModified(at)
        return o
    }

    /** Sesi terbaru hasil layanan NPC (ditulis proses utama, dibaca proses 3D). */
    fun sessionFile(context: Context) = File(context.filesDir, "world3d_session.json")
}
