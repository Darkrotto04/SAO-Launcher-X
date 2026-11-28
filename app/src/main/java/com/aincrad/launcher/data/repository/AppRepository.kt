package com.aincrad.launcher.data.repository

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.aincrad.launcher.domain.model.AppCategory
import com.aincrad.launcher.domain.model.AppInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Sumber data Inventory: membaca activity launcher dari PackageManager,
 * meng-cache ikon sebagai ImageBitmap (LRU), dan memuat ulang otomatis saat
 * aplikasi dipasang / dihapus / diperbarui.
 */
class AppRepository(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager
    private val iconSizePx = (48f * appContext.resources.displayMetrics.density).toInt().coerceAtLeast(48)
    private val iconCache = LruCache<String, ImageBitmap>(ICON_CACHE_SIZE)
    private val loadMutex = Mutex()

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pkg = intent.data?.schemeSpecificPart
            if (pkg != null) invalidateIcons(pkg)
            refresh()
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(appContext, packageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    fun refresh() {
        scope.launch(Dispatchers.IO) {
            loadMutex.withLock {
                _apps.value = runCatching { loadApps() }.getOrDefault(_apps.value)
                _isLoaded.value = true
            }
        }
    }

    fun findByKey(key: String): AppInfo? = _apps.value.firstOrNull { it.key == key }

    fun launchApp(app: AppInfo): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun close() {
        runCatching { appContext.unregisterReceiver(packageReceiver) }
    }

    // ---------------------------------------------------------------------

    private fun loadApps(): List<AppInfo> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        return resolved.asSequence()
            .filter { it.activityInfo.packageName != appContext.packageName }
            .map { info ->
                val activity = info.activityInfo
                val appInfo = activity.applicationInfo
                val key = "${activity.packageName}/${activity.name}"
                AppInfo(
                    packageName = activity.packageName,
                    activityName = activity.name,
                    label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { activity.packageName },
                    icon = iconCache.get(key) ?: loadIcon(info).also { iconCache.put(key, it) },
                    category = categorize(appInfo),
                    isSystemApp = isSystemApp(appInfo),
                )
            }
            .distinctBy { it.key }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun loadIcon(info: ResolveInfo): ImageBitmap = runCatching {
        info.loadIcon(pm).toBitmap(iconSizePx, iconSizePx).asImageBitmap()
    }.getOrElse { ImageBitmap(iconSizePx, iconSizePx) }

    private fun invalidateIcons(packageName: String) {
        iconCache.snapshot().keys
            .filter { it.startsWith("$packageName/") }
            .forEach { iconCache.remove(it) }
    }

    private fun isSystemApp(info: ApplicationInfo): Boolean =
        (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

    private fun categorize(info: ApplicationInfo): AppCategory {
        val pkg = info.packageName.lowercase()
        if (SOCIAL_HINTS.any { pkg.contains(it) }) return AppCategory.SOCIAL

        @Suppress("DEPRECATION")
        if ((info.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return AppCategory.GAMES

        return when (info.category) {
            ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            ApplicationInfo.CATEGORY_SOCIAL,
            ApplicationInfo.CATEGORY_NEWS -> AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_PRODUCTIVITY,
            ApplicationInfo.CATEGORY_MAPS,
            ApplicationInfo.CATEGORY_IMAGE -> AppCategory.TOOLS
            else -> when {
                GAME_HINTS.any { pkg.contains(it) } -> AppCategory.GAMES
                TOOL_HINTS.any { pkg.contains(it) } -> AppCategory.TOOLS
                else -> AppCategory.OTHER
            }
        }
    }

    private companion object {
        const val ICON_CACHE_SIZE = 400

        val SOCIAL_HINTS = listOf(
            "whatsapp", "telegram", "instagram", "facebook", "twitter", "tiktok", "musically",
            "ugc.trill", "discord", "jp.naver.line", "snapchat", "orca", "thoughtcrime.securesms",
            "reddit", "linkedin", "barcelona", "messaging", "mms", "wechat", "tencent.mm", "viber",
        )
        val GAME_HINTS = listOf(".game", "games", "mobile.legends", "moonton", "mihoyo", "hoyoverse", "supercell", "garena", "tencent.ig", "pubg", "roblox")
        val TOOL_HINTS = listOf(
            "calculator", "calendar", "clock", "settings", "camera", "files", "filemanager", "myfiles",
            "notes", "keep", "drive", "docs", "contacts", "dialer", "gallery", "photos", "chrome",
            "browser", "maps", "vending", "translate", "recorder", "weather", "compass", "scanner",
        )
    }
}
