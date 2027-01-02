package com.aincrad.launcher.core.system

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import com.aincrad.launcher.update.SaoUpdater
import com.aincrad.launcher.update.WorldPack
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Laporan masalah untuk pengembang: jenis HP, versi, error terakhir, alasan proses berhenti, dan catatan mesin 3D.
 * Tidak memuat kontak, pesan, atau isi aplikasi lain. Pemakai memilih sendiri ke mana laporannya dikirim.
 */
object ProblemReport {
    private val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun text(ctx: Context): String = buildString {
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        appendLine("SAO Launcher X ${SaoUpdater.currentVersion(ctx)} · ${time.format(Date())}")
        appendLine("HP: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · ${Build.HARDWARE} · ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("RAM ${mem.totalMem / 1_048_576} MB, bebas ${mem.availMem / 1_048_576} MB · penyimpanan bebas ${ctx.filesDir.usableSpace / 1_048_576} MB")
        val dm = ctx.resources.displayMetrics
        appendLine("Layar ${dm.widthPixels}x${dm.heightPixels} @${dm.densityDpi}")
        appendLine("Dunia 3D: " + if (WorldPack.ready(ctx)) "lengkap" else "kurang ${WorldPack.missing(ctx).size} paket (${WorldPack.missingBytes(ctx) / 1_048_576} MB)")
        if (Build.VERSION.SDK_INT >= 30) {
            appendLine("\n== Proses yang berhenti ==")
            runCatching {
                am.getHistoricalProcessExitReasons(ctx.packageName, 0, 8).forEach { e ->
                    appendLine("${time.format(Date(e.timestamp))} ${e.processName.substringAfter(ctx.packageName)} ${reason(e.reason)} status=${e.status} rss=${e.rss / 1024}MB ${e.description.orEmpty().take(160)}")
                }
            }
        }
        File(ctx.filesDir, "report_crash.txt").takeIf { it.exists() }?.let {
            appendLine("\n== Error terakhir (${time.format(Date(it.lastModified()))}) ==")
            appendLine(it.readText().take(4000))
        }
        File(ctx.filesDir, "logs/godot.log").takeIf { it.exists() }?.let { f ->
            appendLine("\n== Catatan mesin 3D ==")
            appendLine(runCatching { f.readLines().let { l -> (l.take(12) + "…" + l.drop(12).takeLast(90)).joinToString("\n") } }.getOrDefault("").take(9000))
        }
    }

    private fun reason(r: Int) = when (r) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH-MESIN"
        ApplicationExitInfo.REASON_ANR -> "MACET"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "MEMORI-HABIS"
        ApplicationExitInfo.REASON_SIGNALED -> "DIHENTIKAN-SISTEM"
        ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED -> "DITUTUP-PEMAKAI"
        ApplicationExitInfo.REASON_EXIT_SELF -> "KELUAR-SENDIRI"
        else -> "ALASAN-$r"
    }

    fun share(ctx: Context) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Laporan SAO Launcher X")
            .putExtra(Intent.EXTRA_TEXT, text(ctx))
        runCatching { ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
