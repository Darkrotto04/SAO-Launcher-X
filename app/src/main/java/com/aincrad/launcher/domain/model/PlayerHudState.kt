package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

/**
 * Snapshot status perangkat yang dipetakan ke HUD pemain.
 * HP = baterai, MP = RAM, ST (Stamina) = sinyal jaringan.
 */
@Immutable
data class PlayerHudState(
    val playerName: String = "Player",
    val level: Int = 1,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    /** 0f..1f, porsi RAM yang sedang terpakai. */
    val ramUsageFraction: Float = 0f,
    /** 0..4 bar sinyal (Wi-Fi atau seluler). */
    val signalLevel: Int = 0,
    val isWifiConnected: Boolean = false,
    /** Label singkat jaringan, mis. "WI-FI", "4G", "OFFLINE". */
    val networkLabel: String = "OFFLINE",
    val avatar: AvatarLook = AvatarLook(),
)
