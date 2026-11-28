package com.aincrad.launcher.domain.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/** Kategori Inventory (bawaan atau buatan pengguna). */
@Immutable
data class AppCategoryDef(
    val id: String,
    val name: String,
    val isCustom: Boolean = false,
)

/** Kategori bawaan. Nama bisa diganti pengguna; id tetap. */
object BuiltInCategories {
    const val ALL = "all"
    const val RECENT = "recent"
    const val GAMES = "games"
    const val SOCIAL = "social"
    const val FINANCE = "finance"
    const val SHOPPING = "shopping"
    const val MEDIA = "media"
    const val TOOLS = "tools"
    const val WORK = "work"
    const val TRAVEL = "travel"
    const val EDUCATION = "education"
    const val HEALTH = "health"
    const val SYSTEM = "system"
    const val OTHER = "other"

    /** Urutan tab default. ALL & RECENT selalu ada; sisanya muncul bila berisi aplikasi. */
    val defaults: List<AppCategoryDef> = listOf(
        AppCategoryDef(ALL, "All"),
        AppCategoryDef(RECENT, "Recent"),
        AppCategoryDef(GAMES, "Games"),
        AppCategoryDef(SOCIAL, "Social"),
        AppCategoryDef(FINANCE, "Finance"),
        AppCategoryDef(SHOPPING, "Shopping"),
        AppCategoryDef(MEDIA, "Media"),
        AppCategoryDef(TOOLS, "Tools"),
        AppCategoryDef(WORK, "Work"),
        AppCategoryDef(TRAVEL, "Travel"),
        AppCategoryDef(EDUCATION, "Education"),
        AppCategoryDef(HEALTH, "Health"),
        AppCategoryDef(SYSTEM, "System"),
        AppCategoryDef(OTHER, "Other"),
    )

    /** Tab khusus yang bukan "wadah" aplikasi. */
    val virtual = setOf(ALL, RECENT)
}

/**
 * Satu "item" di Inventory = satu activity launcher.
 * [autoCategory] = id kategori hasil deteksi otomatis; pengguna bisa menimpanya.
 */
@Immutable
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: ImageBitmap,
    val autoCategory: String,
    val isSystemApp: Boolean = false,
    /** Kategori efektif (override pengguna atau [autoCategory]). Diisi ViewModel. */
    val category: String = autoCategory,
) {
    val key: String get() = "$packageName/$activityName"
}
