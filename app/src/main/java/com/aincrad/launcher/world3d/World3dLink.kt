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
    /** Ke launcher: buka layanan NPC kota tanpa menutup dunia 3D ({"city","role"}). */
    const val EXTRA_SERVICE = "sao3d_service"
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

    /** Dari proses 3D: tampilkan launcher dengan dialog NPC (dunia 3D tetap hidup di belakang). */
    fun openService(context: Context, json: String) {
        val intent = Intent(context, com.aincrad.launcher.MainActivity::class.java)
            .putExtra(EXTRA_SERVICE, json)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        context.startActivity(intent)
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

    /** Hasil dari dunia 3D yang belum diproses launcher. */
    data class Result(val kills: List<JSONObject>, val goto: String?)

    /** Ambil (dan hapus) hasil dari dunia 3D. Null bila tidak ada apa-apa. */
    fun consume(context: Context): Result? {
        val dir = context.filesDir
        val pending = File(dir, PENDING)
        val kills = mutableListOf<JSONObject>()
        if (pending.exists()) {
            val work = File(dir, "$PENDING.work")
            if (pending.renameTo(work)) {
                runCatching {
                    work.readLines().forEach { line ->
                        if (line.isNotBlank()) runCatching { kills += JSONObject(line) }
                    }
                }
                work.delete()
            }
        }
        var goto: String? = null
        val exit = File(dir, EXIT)
        if (exit.exists()) {
            goto = runCatching { JSONObject(exit.readText()).optString("goto", "") }.getOrNull()
            exit.delete()
        }
        if (kills.isEmpty() && goto == null) return null
        return Result(kills, goto)
    }
}
