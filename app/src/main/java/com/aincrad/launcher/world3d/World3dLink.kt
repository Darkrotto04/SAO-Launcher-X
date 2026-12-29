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
 * - Proses utama mengganti nama [PENDING] dulu sebelum membaca, jadi baris yang ditulis
 *   proses 3D sesudahnya masuk ke file baru dan tidak hilang.
 */
object World3dLink {
    const val EXTRA_SESSION = "sao3d_session"
    private const val PENDING = "world3d_pending.jsonl"
    private const val EXIT = "world3d_exit.json"

    fun launch(context: Context, session: JSONObject) {
        // SINGLE_TOP: bila dunia 3D masih hidup (kembali dari layanan NPC), Activity yang sama
        // menerima sesi baru lewat onNewIntent dan tidak memuat ulang dunia.
        val intent = Intent(context, Sao3DActivity::class.java)
            .putExtra(EXTRA_SESSION, session.toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        context.startActivity(intent)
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
    fun appendKill(context: Context, json: String) {
        runCatching {
            File(context.filesDir, PENDING).appendText(JSONObject(json).toString() + "\n")
        }
    }

    /** Dipanggil dari proses 3D saat pemain keluar. */
    fun writeExit(context: Context, json: String) {
        runCatching {
            val tmp = File(context.filesDir, "$EXIT.tmp")
            tmp.writeText(JSONObject(json).toString())
            tmp.renameTo(File(context.filesDir, EXIT))
        }
    }

    /** Ambil (dan hapus) laporan dunia 3D yang belum diproses, urut sesuai kejadiannya. */
    fun consumeEvents(context: Context): List<JSONObject> {
        val dir = context.filesDir
        val out = mutableListOf<JSONObject>()
        val work = File(dir, "$PENDING.work")
        // sisa proses yang terhenti di tengah jalan ikut dibaca lebih dulu
        if (!work.exists() && !File(dir, PENDING).renameTo(work)) return out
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

    /** Sesi terbaru hasil layanan NPC (ditulis proses utama, dibaca proses 3D). */
    fun sessionFile(context: Context) = File(context.filesDir, "world3d_session.json")
}
