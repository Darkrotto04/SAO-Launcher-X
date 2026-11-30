package com.aincrad.launcher.domain.model

/** Gesture di layar utama launcher. */
enum class HomeGesture(val label: String) {
    SWIPE_DOWN("Swipe ke bawah"),
    SWIPE_UP("Swipe ke atas"),
    SWIPE_LEFT("Swipe ke kiri"),
    SWIPE_RIGHT("Swipe ke kanan"),
    DOUBLE_TAP("Ketuk 2x"),
    LONG_PRESS("Tekan lama"),
}

/** Aksi yang bisa dipasang ke gesture. */
enum class GestureAction(val label: String) {
    NONE("Tidak ada"),
    OPEN_MENU("Buka Main Menu"),
    OPEN_SEARCH("Cari aplikasi"),
    RECENT_APPS("Recent Apps"),
    CHARACTER("Character Status"),
    SAO_WORLD("Login SAO World"),
    SKILLS("Panel Skills"),
    PARTY("Panel Party"),
    CONTACTS("Panel Contacts"),
    SYSTEM("Panel System"),
    FLASHLIGHT("Senter"),
    CAMERA("Kamera"),
    NEWS("Berita SAO World"),
}

val DefaultGestureMap: Map<HomeGesture, GestureAction> = mapOf(
    HomeGesture.SWIPE_DOWN to GestureAction.OPEN_MENU,
    HomeGesture.SWIPE_UP to GestureAction.OPEN_SEARCH,
    HomeGesture.SWIPE_LEFT to GestureAction.NEWS,
    HomeGesture.SWIPE_RIGHT to GestureAction.CHARACTER,
    HomeGesture.DOUBLE_TAP to GestureAction.SAO_WORLD,
    HomeGesture.LONG_PRESS to GestureAction.SYSTEM,
)
