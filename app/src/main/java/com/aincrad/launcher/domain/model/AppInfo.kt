package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/** Kategori "Inventory" untuk aplikasi terpasang. */
enum class AppCategory(val label: String) {
    ALL("All"),
    GAMES("Games"),
    TOOLS("Tools"),
    SOCIAL("Social"),
    OTHER("Other");

    companion object {
        /** Tab yang tampil di panel Inventory. */
        val inventoryTabs: List<AppCategory> = listOf(ALL, GAMES, TOOLS, SOCIAL)
    }
}

/**
 * Satu "item" di Inventory = satu activity launcher.
 * [icon] sudah dikonversi ke ImageBitmap & di-cache oleh AppRepository (Fase 3)
 * agar scroll tetap mulus.
 */
@Immutable
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: ImageBitmap,
    val category: AppCategory,
    val isSystemApp: Boolean = false,
) {
    val key: String get() = "$packageName/$activityName"
}
