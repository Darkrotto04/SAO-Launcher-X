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
import com.aincrad.launcher.domain.model.BuiltInCategories as C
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

    /**
     * Aktivitas SAO pengganti untuk aplikasi Telepon/Pesan/Kamera/Galeri/Browser/Musik bawaan.
     * null = tidak ada pengganti.
     */
    fun saoActivityFor(pkg: String): String? {
        if (pkg == appContext.packageName) return null
        fun resolvePkg(i: Intent): String? = runCatching {
            pm.resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()?.takeIf { it != "android" }
        val base = "com.aincrad.launcher.apps."
        val dialer = runCatching { appContext.getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
        val sms = runCatching { android.provider.Telephony.Sms.getDefaultSmsPackage(appContext) }.getOrNull()
        return when {
            pkg == dialer || pkg in setOf("com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer") -> base + "SaoDialerActivity"
            pkg == sms || pkg in setOf("com.android.mms", "com.google.android.apps.messaging", "com.samsung.android.messaging") -> base + "SaoMessagesActivity"
            pkg in setOf("com.android.camera", "com.google.android.GoogleCamera", "com.sec.android.app.camera") ||
                pkg == resolvePkg(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) -> base + "SaoCameraActivity"
            pkg in setOf("com.miui.gallery", "com.android.gallery3d", "com.sec.android.gallery3d") ||
                pkg == resolvePkg(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)) -> base + "SaoGalleryActivity"
            pkg in setOf("com.miui.player", "com.android.music", "com.sec.android.app.music") ||
                pkg == resolvePkg(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)) -> base + "SaoMusicActivity"
            pkg in setOf("com.android.browser", "com.mi.globalbrowser", "com.android.chrome", "com.sec.android.app.sbrowser") ||
                pkg == resolvePkg(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com"))) -> base + "SaoBrowserActivity"
            else -> null
        }
    }

    fun launchApp(app: AppInfo, sao: Boolean = false): Boolean {
        val target = if (sao) saoActivityFor(app.packageName)?.let { ComponentName(appContext.packageName, it) } else null
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(target ?: ComponentName(app.packageName, app.activityName))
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
            .filter { it.activityInfo.packageName != appContext.packageName || it.activityInfo.name.contains(".apps.") }
            .map { info ->
                val activity = info.activityInfo
                val appInfo = activity.applicationInfo
                val key = "${activity.packageName}/${activity.name}"
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { activity.packageName }
                AppInfo(
                    packageName = activity.packageName,
                    activityName = activity.name,
                    label = label,
                    icon = iconCache.get(key) ?: loadIcon(info).also { iconCache.put(key, it) },
                    autoCategory = categorize(appInfo, label),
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

    private fun categorize(info: ApplicationInfo, label: String): String {
        val pkg = info.packageName.lowercase()
        val name = label.lowercase()
        fun hit(hints: List<String>) = hints.any { pkg.contains(it) || name.contains(it) }

        // Kata kunci lebih spesifik daripada kategori dari developer.
        when {
            hit(FINANCE_HINTS) -> return C.FINANCE
            hit(SOCIAL_HINTS) -> return C.SOCIAL
            hit(SHOPPING_HINTS) -> return C.SHOPPING
        }

        @Suppress("DEPRECATION")
        if ((info.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return C.GAMES

        when (info.category) {
            ApplicationInfo.CATEGORY_GAME -> return C.GAMES
            ApplicationInfo.CATEGORY_SOCIAL -> return C.SOCIAL
            ApplicationInfo.CATEGORY_AUDIO,
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_IMAGE -> return C.MEDIA
            ApplicationInfo.CATEGORY_NEWS -> return C.MEDIA
            ApplicationInfo.CATEGORY_MAPS -> return C.TRAVEL
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return C.WORK
        }

        return when {
            hit(GAME_HINTS) -> C.GAMES
            hit(MEDIA_HINTS) -> C.MEDIA
            hit(TRAVEL_HINTS) -> C.TRAVEL
            hit(WORK_HINTS) -> C.WORK
            hit(EDUCATION_HINTS) -> C.EDUCATION
            hit(HEALTH_HINTS) -> C.HEALTH
            hit(TOOL_HINTS) -> C.TOOLS
            isSystemApp(info) || pkg.startsWith("com.android.") || pkg.startsWith("com.miui.") || pkg.startsWith("com.xiaomi.") -> C.SYSTEM
            else -> C.OTHER
        }
    }

    private companion object {
        const val ICON_CACHE_SIZE = 400

        val SOCIAL_HINTS = listOf(
            "whatsapp", "telegram", "instagram", "facebook", "twitter", "tiktok", "musically",
            "ugc.trill", "discord", "jp.naver.line", "snapchat", "orca", "thoughtcrime.securesms",
            "reddit", "linkedin", "barcelona", "messaging", "mms", "wechat", "tencent.mm", "viber",
            "truecaller", "threads", "michat", "messenger",
        )
        val FINANCE_HINTS = listOf(
            "bank", "bca", "bri", "bni", "mandiri", "livin", "brimo", "jenius", "jago", "blu", "seabank",
            "cimb", "danamon", "permata", "btn", "bsi", "ovo", "dana", "gopay", "linkaja", "shopeepay",
            "flip", "wallet", "pay", "finance", "invest", "bibit", "ajaib", "stockbit", "pluang", "crypto",
            "indodax", "tokocrypto", "kredivo", "akulaku", "pajak", "bpjs", "money", "trading",
        )
        val SHOPPING_HINTS = listOf(
            "shopee", "tokopedia", "lazada", "blibli", "bukalapak", "tiktokshop", "amazon", "alibaba",
            "aliexpress", "zalora", "shop", "store.app", "mall", "market", "alfagift", "indomaret", "olx",
        )
        val GAME_HINTS = listOf(".game", "games", "mobile.legends", "moonton", "mihoyo", "hoyoverse", "supercell", "garena", "tencent.ig", "pubg", "roblox", "freefire", "dts.freefire")
        val MEDIA_HINTS = listOf(
            "youtube", "netflix", "spotify", "music", "video", "player", "gallery", "photos", "camera",
            "vidio", "disney", "hotstar", "viu", "wetv", "iqiyi", "joox", "podcast", "showhub", "radio",
            "news", "detik", "kompas", "recorder",
        )
        val TRAVEL_HINTS = listOf("maps", "gojek", "grab", "maxim", "traveloka", "tiket", "agoda", "booking", "airbnb", "kai", "krl", "transjakarta", "waze", "uber", "nusuk", "flight")
        val WORK_HINTS = listOf("office", "docs", "sheets", "slides", "drive", "gmail", "outlook", "mail", "teams", "zoom", "meet", "slack", "notion", "trello", "calendar", "keep", "notes", "word", "excel", "pdf", "scanner", "adobe", "canva", "hik-connect", "hikvision")
        val EDUCATION_HINTS = listOf("quran", "muslim", "duolingo", "ruangguru", "zenius", "edu", "learn", "classroom", "kamus", "dictionary", "translate", "brainly", "book", "kindle")
        val HEALTH_HINTS = listOf("health", "fit", "halodoc", "alodokter", "satusehat", "pedulilindungi", "sehat", "workout", "step", "sleep", "medis", "doctor")
        val TOOL_HINTS = listOf(
            "calculator", "clock", "settings", "files", "filemanager", "myfiles", "contacts", "dialer",
            "chrome", "browser", "compass", "weather", "vpn", "cleaner", "security", "remote", "home",
            "smartthings", "mi.home", "authenticator", "google",
        )
    }
}
