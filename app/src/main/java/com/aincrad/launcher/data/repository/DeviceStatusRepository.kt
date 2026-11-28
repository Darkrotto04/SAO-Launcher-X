package com.aincrad.launcher.data.repository

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.aincrad.launcher.domain.model.BatteryStatus
import com.aincrad.launcher.domain.model.DeviceInfo
import com.aincrad.launcher.domain.model.NetworkStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.util.Calendar

/**
 * Status perangkat real-time untuk HUD:
 * baterai (BroadcastReceiver), RAM & jaringan (polling ringan), waktu layar (UsageStats).
 */
class DeviceStatusRepository(context: Context) {

    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(ActivityManager::class.java)
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)
    private val wifiManager: WifiManager? = appContext.getSystemService(WifiManager::class.java)
    private val telephonyManager: TelephonyManager? = appContext.getSystemService(TelephonyManager::class.java)

    /** HP bar: ACTION_BATTERY_CHANGED (sticky) langsung memberi nilai awal. */
    val battery: Flow<BatteryStatus> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(parseBattery(intent))
            }
        }
        val sticky = ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (sticky != null) trySend(parseBattery(sticky))
        awaitClose { runCatching { appContext.unregisterReceiver(receiver) } }
    }.distinctUntilChanged()

    /** MP bar: porsi RAM terpakai, diperbarui tiap 3 detik. */
    val ramUsage: Flow<Float> = flow {
        while (true) {
            emit(readRamUsage())
            delay(RAM_POLL_MS)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    /** ST bar: level sinyal jaringan aktif, diperbarui tiap 4 detik. */
    val network: Flow<NetworkStatus> = flow {
        while (true) {
            emit(readNetwork())
            delay(NETWORK_POLL_MS)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun deviceInfo(): DeviceInfo {
        val stat = StatFs(Environment.getDataDirectory().path)
        val memInfo = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
        return DeviceInfo(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            storageFreeBytes = stat.availableBytes,
            storageTotalBytes = stat.totalBytes,
            ramTotalBytes = memInfo.totalMem,
        )
    }

    fun hasUsageAccess(): Boolean {
        val appOps = appContext.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Total waktu layar hari ini (ms), atau null bila izin Usage Access belum diberikan. */
    fun screenTimeTodayMillis(): Long? {
        if (!hasUsageAccess()) return null
        val usm = appContext.getSystemService(UsageStatsManager::class.java) ?: return null
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = System.currentTimeMillis()
        return runCatching {
            usm.queryAndAggregateUsageStats(start, end)
                .values
                .filter { it.packageName != appContext.packageName }
                .sumOf { it.totalTimeInForeground }
        }.getOrNull()
    }

    /** Paket aplikasi yang terakhir dipakai (terbaru dulu), dari UsageStats 3 hari terakhir. */
    fun recentPackages(limit: Int = 20): List<String> {
        if (!hasUsageAccess()) return emptyList()
        val usm = appContext.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val end = System.currentTimeMillis()
        val start = end - 3L * 24 * 60 * 60 * 1000
        return runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, start, end)
                .filter { it.lastTimeUsed > 0 && it.packageName != appContext.packageName }
                .groupBy { it.packageName }
                .map { (pkg, stats) -> pkg to stats.maxOf { it.lastTimeUsed } }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(limit)
        }.getOrDefault(emptyList())
    }

    // ---------------------------------------------------------------------

    private fun parseBattery(intent: Intent): BatteryStatus {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val percent = if (level >= 0 && scale > 0) (level * 100f / scale).toInt() else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            (status == BatteryManager.BATTERY_STATUS_FULL && plugged != 0)
        val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "GOOD"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "OVERHEAT"
            BatteryManager.BATTERY_HEALTH_DEAD -> "DEAD"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "OVER VOLTAGE"
            BatteryManager.BATTERY_HEALTH_COLD -> "COLD"
            else -> "UNKNOWN"
        }
        return BatteryStatus(
            percent = percent.coerceIn(0, 100),
            isCharging = charging,
            temperatureC = if (temp == Int.MIN_VALUE) null else temp / 10f,
            voltageMv = voltage.takeIf { it > 0 },
            healthLabel = health,
        )
    }

    private fun readRamUsage(): Float {
        val am = activityManager ?: return 0f
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        if (info.totalMem <= 0L) return 0f
        val used = 1f - info.availMem.toFloat() / info.totalMem.toFloat()
        // Dibulatkan 1 % agar distinctUntilChanged tidak memicu recomposition terus-menerus.
        return (used * 100f).toInt() / 100f
    }

    private fun readNetwork(): NetworkStatus {
        val cm = connectivityManager ?: return NetworkStatus()
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetworkStatus()
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                NetworkStatus(signalLevel = wifiLevel(caps), isWifi = true, label = "WI-FI")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                NetworkStatus(signalLevel = cellularLevel(), isWifi = false, label = "MOBILE")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                NetworkStatus(signalLevel = 4, isWifi = false, label = "LAN")
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ->
                NetworkStatus(signalLevel = 3, isWifi = false, label = "VPN")
            else -> NetworkStatus(signalLevel = 2, isWifi = false, label = "ONLINE")
        }
    }

    private fun wifiLevel(caps: NetworkCapabilities): Int {
        val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps.signalStrength
        } else {
            @Suppress("DEPRECATION")
            runCatching { wifiManager?.connectionInfo?.rssi }.getOrNull() ?: NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED
        }
        if (rssi == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) return 3
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiManager != null) {
            val max = wifiManager.maxSignalLevel.coerceAtLeast(1)
            (wifiManager.calculateSignalLevel(rssi) * 4f / max).toInt().coerceIn(0, 4)
        } else {
            @Suppress("DEPRECATION")
            WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
        }
    }

    private fun cellularLevel(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return 2
        return runCatching { telephonyManager?.signalStrength?.level }.getOrNull()?.coerceIn(0, 4) ?: 2
    }

    private companion object {
        const val RAM_POLL_MS = 3_000L
        const val NETWORK_POLL_MS = 4_000L
    }
}
