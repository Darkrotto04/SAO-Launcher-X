package com.aincrad.launcher.apps

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import org.json.JSONObject
import java.io.File

/**
 * Folder tersembunyi SAO Galeri: `/storage/emulated/0/.SaoHidden/<folder>/`.
 * Folder diawali titik + berkas `.nomedia`, jadi tidak muncul di galeri mana pun dan tampil sebagai folder
 * tersembunyi di file explorer. Berkas tetap tersembunyi sampai dipulihkan (dikembalikan ke folder asalnya).
 * Butuh izin "Akses semua file" (Setelan Xiaomi, tanpa root; aman untuk aplikasi bank).
 */
object GalleryVault {
    val root: File get() = File(Environment.getExternalStorageDirectory(), ".SaoHidden")
    private val indexFile: File get() = File(root, ".index.json")

    fun hasAccess(): Boolean = Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    fun requestAccess(ctx: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        val pkg = Uri.parse("package:" + ctx.packageName)
        runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    private fun ensureRoot() {
        root.mkdirs()
        runCatching { File(root, ".nomedia").createNewFile() }
    }

    fun folders(): List<File> {
        if (!hasAccess()) return emptyList()
        ensureRoot()
        return root.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }.orEmpty().sortedBy { it.name.lowercase() }
    }

    fun files(dir: File): List<File> =
        dir.listFiles { f -> f.isFile && !f.name.startsWith(".") }.orEmpty().sortedByDescending { it.lastModified() }

    fun createFolder(name: String): File? {
        val clean = name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").trimStart('.')
        if (clean.isEmpty()) return null
        ensureRoot()
        return File(root, clean).also { it.mkdirs(); runCatching { File(it, ".nomedia").createNewFile() } }
    }

    fun isVideo(f: File): Boolean = f.extension.lowercase() in setOf("mp4", "mkv", "3gp", "webm", "mov", "avi")

    // ---------------- indeks asal berkas (untuk pulihkan) ----------------

    private fun readIndex(): JSONObject = runCatching { JSONObject(indexFile.readText()) }.getOrDefault(JSONObject())
    private fun writeIndex(j: JSONObject) { runCatching { ensureRoot(); indexFile.writeText(j.toString()) } }
    private fun key(f: File) = f.parentFile?.name + "/" + f.name

    private fun unique(dir: File, name: String): File {
        var f = File(dir, name)
        var i = 1
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        while (f.exists()) { f = File(dir, "$base ($i)" + (if (ext.isNotEmpty()) ".$ext" else "")); i++ }
        return f
    }

    /**
     * Pindahkan media galeri ke folder tersembunyi. Mengembalikan URI asli yang tidak bisa dihapus langsung
     * (perlu konfirmasi sistem `createDeleteRequest`).
     */
    fun hide(ctx: Context, items: List<MediaEntry>, folder: File): List<Uri> {
        folder.mkdirs()
        runCatching { File(folder, ".nomedia").createNewFile() }
        val idx = readIndex()
        val failed = ArrayList<Uri>()
        items.forEach { m ->
            val dst = unique(folder, m.name.ifBlank { "media_${System.currentTimeMillis()}" })
            val ok = runCatching {
                ctx.contentResolver.openInputStream(m.uri)!!.use { input -> dst.outputStream().use { input.copyTo(it) } }
                true
            }.getOrDefault(false)
            if (!ok) { dst.delete(); return@forEach }
            idx.put(key(dst), m.relPath.ifBlank { if (m.video) "Movies/" else "Pictures/" })
            if (!deleteOriginal(ctx, m)) failed += m.uri
        }
        writeIndex(idx)
        return failed
    }

    /** Hapus media asli: lewat MediaStore, atau lewat path berkas bila punya akses semua file. */
    fun deleteOriginal(ctx: Context, m: MediaEntry): Boolean {
        if (runCatching { ctx.contentResolver.delete(m.uri, null, null) > 0 }.getOrDefault(false)) return true
        if (hasAccess() && m.path.isNotBlank()) {
            val f = File(m.path)
            if (f.exists() && f.delete()) {
                MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), null, null)
                return true
            }
        }
        return false
    }

    /** Kembalikan berkas tersembunyi ke folder asalnya (tampil lagi di galeri). */
    fun restore(ctx: Context, f: File): Boolean {
        val idx = readIndex()
        val video = isVideo(f)
        val rel = idx.optString(key(f)).ifBlank { if (video) "Movies/Restored/" else "Pictures/Restored/" }
        val ok = copyToMediaStore(ctx, f, rel, video)
        if (ok) { f.delete(); idx.remove(key(f)); writeIndex(idx) }
        return ok
    }

    fun copyToMediaStore(ctx: Context, f: File, rel: String, video: Boolean): Boolean {
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: (if (video) "video/mp4" else "image/jpeg")
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, rel.trimEnd('/') + "/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = runCatching { ctx.contentResolver.insert(collection, values) }.getOrNull() ?: return false
        val ok = runCatching {
            ctx.contentResolver.openOutputStream(uri)!!.use { out -> f.inputStream().use { it.copyTo(out) } }
            true
        }.getOrDefault(false)
        if (!ok) { runCatching { ctx.contentResolver.delete(uri, null, null) }; return false }
        if (Build.VERSION.SDK_INT >= 29) ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return true
    }

    /** Salin / pindah antar folder tersembunyi (asal berkas tetap tercatat). */
    fun transfer(files: List<File>, to: File, move: Boolean) {
        to.mkdirs()
        val idx = readIndex()
        files.forEach { f ->
            val dst = unique(to, f.name)
            val ok = if (move) f.renameTo(dst) || runCatching { f.copyTo(dst); f.delete(); true }.getOrDefault(false)
            else runCatching { f.copyTo(dst); true }.getOrDefault(false)
            if (ok) {
                val origin = idx.optString(key(f))
                if (origin.isNotBlank()) idx.put(key(dst), origin)
                if (move) idx.remove(key(f))
            }
        }
        writeIndex(idx)
    }

    fun deleteForever(files: List<File>) {
        val idx = readIndex()
        files.forEach { f -> if (f.delete()) idx.remove(key(f)) }
        writeIndex(idx)
    }
}

/** Media di Sampah sistem (Baru dihapus): terhapus permanen otomatis setelah 30 hari. */
data class TrashEntry(val uri: Uri, val name: String, val video: Boolean, val expires: Long)

fun loadTrash(ctx: Context): List<TrashEntry> {
    if (Build.VERSION.SDK_INT < 30) return emptyList()
    val out = ArrayList<TrashEntry>()
    fun q(base: Uri, video: Boolean) {
        val args = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaStore.MediaColumns.DATE_EXPIRES} ASC")
        }
        val proj = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_EXPIRES)
        runCatching {
            ctx.contentResolver.query(base, proj, args, null)?.use { c ->
                while (c.moveToNext()) out += TrashEntry(ContentUris.withAppendedId(base, c.getLong(0)), c.getString(1).orEmpty(), video, c.getLong(2))
            }
        }
    }
    q(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false)
    q(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
    return out.sortedBy { it.expires }
}
