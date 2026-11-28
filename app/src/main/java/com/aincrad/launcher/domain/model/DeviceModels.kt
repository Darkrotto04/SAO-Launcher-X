package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class BatteryStatus(
    val percent: Int = 100,
    val isCharging: Boolean = false,
    val temperatureC: Float? = null,
    val voltageMv: Int? = null,
    val healthLabel: String = "UNKNOWN",
)

@Immutable
data class NetworkStatus(
    val signalLevel: Int = 0,
    val isWifi: Boolean = false,
    val label: String = "OFFLINE",
)

@Immutable
data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val storageFreeBytes: Long,
    val storageTotalBytes: Long,
    val ramTotalBytes: Long,
)

/** Anggota "Party" = kontak favorit (berbintang). */
@Immutable
data class PartyMember(
    val id: Long,
    val name: String,
    val phone: String?,
    val photoUri: String?,
)
