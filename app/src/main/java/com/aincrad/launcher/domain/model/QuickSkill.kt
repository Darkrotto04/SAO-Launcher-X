package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable

/**
 * Quick Actions di panel Skills.
 * [isToggle] = true punya state ON/OFF; false = aksi sekali tekan (USE).
 */
enum class QuickSkill(val label: String, val isToggle: Boolean) {
    WIFI("Wi-Fi", true),
    BLUETOOTH("Bluetooth", true),
    FLASHLIGHT("Torch", true),
    CAMERA("Camera", false),
    CALCULATOR("Calc", false),
    MUSIC("Music", false),
    NOTIFICATIONS("Notif", false),
    QUICK_SETTINGS("Quick Set", false),
    LOCK_SCREEN("Lock", false),
}

@Immutable
data class QuickSkillState(
    val skill: QuickSkill,
    val isActive: Boolean = false,
    val isAvailable: Boolean = true,
)
