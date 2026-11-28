# SAO Launcher — Aincrad Cardinal System UI

Custom Android Launcher bergaya menu in-game VRMMORPG (fan concept, ikon & desain orisinal).
Kotlin + Jetpack Compose, MVVM + Clean Architecture.

## Status

| Fase | Isi | Status |
|---|---|---|
| 1 | Generator SFX Python, struktur proyek, Gradle, Manifest, Color/Type/Theme | ✅ |
| 2 | PlayerStatusHud, SaoCircularMenu, SaoSubMenuPanel (Inventory + Skills), SaoDialogAlert | ✅ |
| 3 | SoundManager, SystemActions, AppRepository, DeviceStatus/Contacts repository, LauncherSettings, LauncherViewModel | ✅ |
| 4 | MainActivity, SaoHomeScreen, gesture controller, BackHandler, panel Player/Party/System | ✅ |

## Setup cepat

1. **Font Rajdhani** (wajib, dipakai `Type.kt`):
   ```bash
   python3 tools/fetch_fonts.py
   ```
   Tanpa internet: unduh Rajdhani dari Google Fonts (SIL OFL), taruh di `app/src/main/res/font/`
   dengan nama `rajdhani_light.ttf`, `rajdhani_regular.ttf`, `rajdhani_medium.ttf`,
   `rajdhani_semibold.ttf`, `rajdhani_bold.ttf`.
2. **SFX** sudah ada di `app/src/main/res/raw/`. Untuk membuat ulang / mengubah:
   ```bash
   python3 tools/generate_sao_sfx.py          # stereo 44.1 kHz 16-bit
   python3 tools/generate_sao_sfx.py --mono   # versi mono
   ```
3. Buka folder ini di Android Studio (Ladybug atau lebih baru). Studio akan membuat Gradle wrapper
   jar otomatis saat sync (`gradle-wrapper.properties` sudah disertakan, Gradle 8.9).
4. Run ke HP (USB debugging) atau Build → Build APK(s).

## Build APK hanya dengan HP (GitHub Actions)

1. Buat repository baru di github.com, lalu upload isi folder ini (struktur folder harus sama).
2. Workflow `.github/workflows/build-apk.yml` otomatis jalan: unduh font, buat SFX, build APK.
3. Buka tab **Actions** → run terbaru → bagian **Artifacts** → unduh `sao-launcher-debug-apk` (ZIP berisi `app-debug.apk`).
4. Ekstrak, buka `app-debug.apk`, izinkan "Install unknown apps" untuk browser/file manager.
5. Tekan tombol Home → pilih **SAO Launcher** → **Always**. Untuk kembali: menu System → Logout.

## Kontrol

| Gesture | Aksi |
|---|---|
| Swipe down | Buka menu utama (chime kristal) |
| Swipe up | Buka Inventory + keyboard search |
| Tap area kosong | Tutup menu |
| Tap HUD | Buka panel Player |
| Back | Tutup dialog → panel → menu (tidak keluar launcher) |
| Tekan lama item Inventory | Pasang ke slot Sword Skill |
| Tekan slot kosong | Pilih aplikasi dari Inventory |
| Tekan lama slot terisi | Lepas dari slot |

## Struktur folder (lengkap, termasuk file Fase 3–4)

```
SAOLauncher/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
├── tools/
│   ├── generate_sao_sfx.py          # F1: synth SFX (wave, math, struct)
│   └── fetch_fonts.py               # F1: unduh font Rajdhani
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── raw/                 # sao_menu_open / sao_click / sao_panel_slide / sao_alert .wav
        │   ├── font/                # rajdhani_*.ttf
        │   ├── drawable/ic_launcher_foreground.xml
        │   ├── mipmap-anydpi-v26/ic_launcher.xml
        │   └── values/ (themes.xml, strings.xml, colors.xml)
        └── java/com/aincrad/launcher/
            ├── MainActivity.kt                      # F4
            ├── SaoLauncherApp.kt                    # F3 (Application + AppContainer)
            ├── core/
            │   ├── audio/SaoSfx.kt                  # F1
            │   ├── audio/SoundManager.kt            # F3
            │   └── system/SystemActions.kt          # F3 (toggle Wi-Fi/BT/senter, buka status bar)
            ├── data/
            │   ├── repository/AppRepository.kt      # F3
            │   ├── repository/DeviceStatusRepository.kt  # F3 (baterai, RAM, sinyal, screen time)
            │   ├── repository/ContactsRepository.kt # F3 (Party)
            │   └── settings/LauncherSettings.kt     # F3 (DataStore)
            ├── domain/model/
            │   ├── AppInfo.kt                       # F2
            │   ├── QuickSkill.kt                    # F2
            │   ├── PlayerHudState.kt                # F2
            │   └── DeviceModels.kt                  # F3
            └── ui/
                ├── theme/ (Color.kt, Type.kt, Theme.kt)   # F1
                ├── components/
                │   ├── SaoShapes.kt                 # F2
                │   ├── PlayerStatusHud.kt           # F2
                │   ├── SaoCircularMenu.kt           # F2
                │   ├── SaoSubMenuPanel.kt           # F2
                │   ├── SaoDialogAlert.kt            # F2
                │   └── SaoExtraPanels.kt            # F4 (Player, Party, System)
                ├── home/
                │   ├── LauncherViewModel.kt         # F3
                │   └── SaoHomeScreen.kt             # F4
                └── preview/SaoComponentPreviews.kt  # F2
```

## Pemetaan fungsi HP → fitur game

| HUD / Menu | Fungsi Android |
|---|---|
| HP bar | Persentase baterai (hijau > 50 %, kuning 20–50 %, merah berkedip < 20 %) |
| MP bar | Pemakaian RAM |
| ST bar | Level sinyal Wi-Fi / seluler |
| Player | Info perangkat, baterai, Digital Wellbeing, ganti tema |
| Items | App drawer + kategori + search |
| Skills | Quick toggle + 6 slot favorit ("Sword Skills") |
| Party | Kontak favorit, panggil cepat, WhatsApp/Telegram/SMS |
| System | Pengaturan launcher, wallpaper, volume SFX, keluar ke launcher default |

## Kontrak komponen

Komponen UI tidak memegang `SoundPool`. Semuanya menerima `onPlaySound: (SaoSfx) -> Unit`,
dan `SoundManager` (Fase 3) yang memutarnya. Panel `SaoInventoryPanel` / `SaoSkillsPanel`
memakai `weight(1f, fill = false)` di dalam: beri pemanggil batas tinggi, mis.
`Modifier.width(300.dp).heightIn(max = 520.dp)`.
