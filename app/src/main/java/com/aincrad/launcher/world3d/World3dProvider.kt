package com.aincrad.launcher.world3d

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.aincrad.launcher.SaoLauncherApp
import com.aincrad.launcher.ui.world.WorldArea
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * Jembatan layanan NPC: dunia 3D (proses ":world3d") memanggil ini lewat ContentResolver.call, dan
 * proses utama menjalankannya pada karakter yang sebenarnya. Percakapan, quest, dan toko jadi selesai
 * di dalam dunia 3D tanpa berpindah layar. Tidak diekspor ke aplikasi lain.
 *
 * Permintaan: {"npc", "pick", "input", "area"}; "pick" kosong = mulai bicara.
 * Balasan: {"page", "toast", "cmd"}; sesi terbaru ditulis ke [World3dLink.sessionFile].
 */
class World3dProvider : ContentProvider() {

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val out = Bundle()
        val ctx = context ?: return out
        val reply = runCatching {
            val req = JSONObject(arg ?: "{}")
            val app = ctx.applicationContext as SaoLauncherApp
            // proses utama baru saja dihidupkan: tunggu repositori siap
            var wait = 0
            while (!app.ready && wait++ < 100) Thread.sleep(30)
            val box = app.container
            runBlocking {
                World3dSync.mutex.withLock {
                    val synced = World3dSync.drainLocked(ctx, box.characterRepository)
                    val r = NpcScripts.run(box.characterRepository, req.optString("npc"), req.optString("pick"), req.optString("input"), req.optString("area"))
                    val c = box.characterRepository.character.first()
                    val area = WorldArea.entries.firstOrNull { it.name == req.optString("area") } ?: WorldArea.TOWN
                    val gfx = box.settings.settings.first().organizer.gfxQuality
                    val dir = box.systemActions.char3dDir("slot${box.characterRepository.currentSlot}").absolutePath
                    val f = World3dLink.sessionFile(ctx)
                    val tmp = java.io.File(f.path + ".tmp")
                    tmp.writeText(World3dSession.build(c, area, gfx, dir, box.characterRepository.hall(), box.characterRepository.currentSlot).toString())
                    tmp.renameTo(f)
                    if (r.toast.isBlank()) synced.notices.lastOrNull()?.let { r.toast = com.aincrad.launcher.ui.i18n.tr(it) }
                    r.json()
                }
            }
        }.getOrElse { JSONObject().put("error", it.toString()) }
        out.putString("reply", reply.toString())
        return out
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
