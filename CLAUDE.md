# SAO Launcher X: resume point

Read this first when continuing work in a new session. It holds the project state, how to
build and release, and the rules the owner has set.

## Owner and communication

- Owner: Darkrotto04 (GitHub). Writes in Indonesian; answer in short, plain Indonesian.
- Device: Xiaomi 15 Ultra, HyperOS (Android 16). **No PC**: every build happens in GitHub Actions,
  and the owner updates from inside the app.
- **Never ask the owner to root, crack, or unlock the phone.** Banking apps must keep working.
  Use only settings available inside Xiaomi Settings. Warn about banking apps whenever a feature
  needs Accessibility, Developer options or debugging.
- Do not decompile or copy the third-party "SAO Launcher v4.0.2 (Pro)" APK. The owner's screenshots
  of it are visual reference only; write original code.
- Declined earlier: ad-free YouTube/YMusic streaming (offer official app links only) and random
  free proxies (warn against them).

## Repository and release flow (the "update from the app" path)

- Repo: `Darkrotto04/SAO-Launcher-X`, branch `main`. Pushing to `main` is the release.
- `.github/workflows/build-apk.yml` on every push to `main`:
  1. builds `assembleDebug` (JDK 17, Gradle 8.9), fonts from `tools/fetch_fonts.py`, SFX from `tools/generate_sao_sfx.py`;
  2. signs with the committed debug keystore `sao-debug.keystore`, so every build installs over the last one;
  3. builds delta patches against the last 3 releases with `tools/make_patches.py` (bsdiff4, `.saop` format);
  4. publishes GitHub Release `v1.0.<run_number>` with `SAO-Launcher-X.apk`, `patch-<sha16>.saop` and `update.json`.
- `versionCode` = `GITHUB_RUN_NUMBER`.
- In-app updater: `update/SaoUpdater.kt`.
  - Reads `releases/latest/download/update.json`.
  - Picks the patch that matches the SHA-256 of the installed APK; otherwise downloads the full APK.
  - Applies bspatch and checks the SHA-256 of the result.
  - Installs with PackageInstaller.
- Owner's path: **System → Pembaruan Aplikasi → CEK PEMBARUAN → PERBARUI**.
- Useful commands:
  - `gh run list --limit 1`
  - `gh run watch <id> --exit-status`
  - `gh run view <id> --log-failed | grep "e: "`
  - `gh api repos/Darkrotto04/SAO-Launcher-X/releases/latest -q .tag_name`
- Commit messages: Conventional Commits.
- Do not change: `packaging { dex { useLegacyPackaging = false } }` (keeps patches small),
  `android:largeHeap="true"`, the debug keystore.

## Tech

- Kotlin 2.0.21, AGP 8.7.3, Compose BOM 2024.12.01, DataStore.
- minSdk 26, targetSdk 35.
- applicationId `com.aincrad.saolauncherx`, namespace `com.aincrad.launcher`.
- Source layout, under `app/src/main/java/com/aincrad/launcher/`:
  - `ui/home`: launcher home and `LauncherViewModel` (central state).
  - `ui/components`: panels, settings, widgets.
  - `ui/world`: SAO World RPG (towns, interiors, map, status windows); `ui/world/field` holds the open-world engine and renderer.
  - `apps/`: SAO apps (Browser, Camera, Gallery, Messages, Phone, Music, Photo Editor).
  - `keyboard/`: SAO Keyboard (IME).
  - `core/gesture/SaoGestureService.kt`: Accessibility service for gestures, the floating ball menu and the music Dynamic Island (`SaoDynamicIsland.kt`).
  - `data/`: repositories and DataStore settings (`HomeStyle`, `Organizer`); `CharacterRepository` has 3 character slots.
  - `domain/model`: game data (Character, Quest, Pets, Skills, Items).
- Compose pitfalls hit before:
  - per-frame loops run even in the background unless the UI is gated by lifecycle (see v1.0.114); keep new loops inside the gated tree;
  - no nested `verticalScroll`;
  - declare local functions before use;
  - no `@Composable` calls inside `remember(...)` keys;
  - values from the field engine need per-frame state (`withFrameNanos`).

## Language (i18n)

- Source text is Indonesian.
- `ui/i18n/I18n.kt` provides:
  - `L` (current language, saved in SharedPreferences `sao_lang`);
  - a `Text` wrapper that every file imports instead of `material3.Text`;
  - `tr()` for Toasts and canvas text;
  - `ln(id, en)` for text built in code.
- The dictionary is **generated**:
  1. Add lines to `tools/i18n/*.tsv` (`<Indonesian>\t<English>`; `{0}` placeholders; `^` prefix entries).
  2. Run `python3 tools/i18n/gen.py`.
  3. Commit both the TSV and `I18n.kt`.
- New UI text: write it in Indonesian, then add its English line to a TSV.
- Languages now: Indonesian and English. More are planned.

## SAO World state

- 4 cities on Floor 1, each with its own layout in `TownLayout` (`ui/world/SaoTownScreen.kt`):
  - Dawnhold (starter): canals, Crystal Tower, Monument.
  - Pelabuhan Marisa: open sea to the east, piers, ships, lighthouse, fish market.
  - Desa Sylvaria: palisade fence, World Tree, river, treehouses, fireflies.
  - Benteng Ironcrest: lava moat, Eternal Flame, mine, training yard, Dragon Nest.
- Moving between cities (`LauncherViewModel`: `enterCity`, `worldTeleport`, `refreshOpenCities` (sets `FieldEngine.gateLock`); helpers in `SaoCityScreen.kt`):
  - Cities unlock in order (`CITY_CHAIN`): Dawnhold → Marisa → Sylvaria → Ironcrest.
  - On foot through the open world: a city gate opens only once the previous city has been visited.
  - Teleport (crystal in each Main Hall, or the World Map): only to visited cities; LV and Gold requirements apply.
  - Visited cities are stored per character in `visited_cities`.
- Open world (`ui/world/field`), since v1.0.96:
  - 8 separate areas in `FieldRegions.kt` (Verdant, Mirror Lake, Copper Hills, Ruins, Whisper Woods, Hornet Nest, Kobold Lair, Kobold Labyrinth), each 15000 × 11000 (Labyrinth 10000 × 8000).
  - `FieldEngine.loadRegion(region, from)` swaps the map; gates come from `WORLD_LINKS` and sit on the map edge in the direction of the neighbour.
  - Gates (`FieldGate`): spinning portal with a destination label (`FieldLandmarks.kt`); stand in the circle for `GATE_TIME` to travel. `gateLock` returns the lock reason.
  - Each area: 3 sub-zones, 3 mini bosses with unique drops (`domain/model/UniqueItems.kt`, 15%); main bosses (35% drop) in Ruins, Copper Hills, Labyrinth.
  - Bosses and NPC fighters cast telegraphed area skills (red circle, dodge with DASH); main bosses enrage below 50% HP.
  - Cross-area auto-walk: `navToArea` + `FieldRegions.route` (never through cities). The World Map has no ambush any more.
- World Map (`SaoWorldMapScreen.kt`): tab Floor 1 (area info, WALK HERE / TELEPORT) and tab Aincrad F1–F7 (F2+ locked), drawn as floating islands (`ISLAND_POS`); F7 = Kahyangan Nirvana.
- Mount size: `MountKind.sizeMul()` (griffin 1.5×, dragon 1.9×, pegasus 1.2×, wyvern 1.05× and slim with short clawed arms; dragon/wyvern rider sits at the neck base (`neckT` 0.06); keep `sizeMulOf` in `SaoAvatar.kt` in sync) in `MountRenderer.kt`; `riderHeight()` / `seat2D()` give the rider seat (dragon: neck).
- Colosseum (`SaoColosseumScreen.kt`, stage `COLOSSEUM`): real-time fights in an elliptical arena region (`FieldRegions.arena`, Roman Colosseum size) with the field engine. Modes: Boss (pick/random), NPC (same/random level, 1–3 foes); PvP and Party are placeholders until online play exists.
- Colosseum terrain: `FieldRegions.arenaRocks` (4 hills, 5 big rocks, 14 small rocks) block movement; monsters steer around obstacles in `stepToward`.
- Save points (since v1.0.97): an altar in every city (`FieldRegions.townAltar`, drawn by `drawSaveAltar`) and every field area (`FieldRegion.altar`).
  Touching one stores `save_point` (WorldArea name) per character; `worldLinked` restores it on login (`requestAltarSpawn` / `FieldEngine.loadAtAltar`). No save point yet = World Map as before.
- Quests have `QuestCategory` MAIN / SIDE / SPECIAL (tracker groups them; NPC marks: gold Elder, blue side, purple special).
- Secret Job **Dark Knight** (renamed from "Mawar Hitam"; stored data unchanged: `secretStage`, `hybrid`, skill id `BLACK_ROSE` shown as "Dark Requiem"):
  NPC Ksatria Hitam Zarek (key `darkknight`, Pelabuhan Marisa) gives Special Story `sp_dk1`–`sp_dk3` (LV 15/20/25, chained by `requires`),
  then the quiz, then awaken at LV 30 + 100K Gold (base class + up to 2 extra). The old hidden whisper in the Elder dialog is gone.
- Job branches (since v1.0.98, `domain/model/ClassBranches.kt`): each class has 2 branches chosen at the Class Master before rank 2
  (first pick free, later switch `ClassBranch.CHANGE_COST`; stored `class_branch`; old rank 2+ saves default to the first branch).
  Swordsman: Blademaster / Berserker · Knight: Paladin / Guardian · Assassin: Phantom / Venom · Mage: Archmage / Summoner ·
  Archer: Sniper / Tempest · Cleric: Saint / Monk. `CharacterState.branch` / `rankName`.
- Field combat per class (`FieldEngine`): `profile` (attack speed, range, damage, crit, ranged projectile), branch passives in
  `tryAttack`/`onPlayerHit`, branch skill on the 2nd button (`FieldSkill.WHIRL`, `castBranchSkill`), rank 3 = cooldown -25% & stronger,
  rank 4 = class skill ×1.3 and wider. Statuses on monsters: poison, slow, stun, taunt by ally. Allies (`Ally`, `AllyKind`):
  Summoner spirits/golem (taunts)/phoenix; Paladin/Saint/Cleric heals also heal allies. Dark Knight: Soul Drain 6% + Dark Requiem combo by hybrid classes.
- Floor Boss in town still uses the old turn-based `SaoArenaScreen`.
- Do not push to `main` while a `build-apk` run is still going: two overlapping runs can publish out of order and
  `releases/latest` (what the in-app updater reads) then points at the older one (happened with v1.0.127/128; fixed by v1.0.129).
- `.github/workflows/check.yml`: compile-only check for `dev/**` branches (no release). Use a dev branch to test risky changes before merging to main.

## SAO Messages as default SMS app (since v1.0.99)

- Android 16 hides OTP SMS for ~3 hours from apps that only hold READ_SMS; the default SMS app is exempt.
  So SAO Pesan can now be the default SMS app (`apps/SaoSmsDefault.kt`): `SmsDeliverReceiver` stores incoming SMS and
  notifies with a SALIN KODE action (`OtpCopyReceiver`), `HeadlessSmsSendService` (respond via message),
  `MmsWapPushReceiver` (MMS not supported: only a notice), sent SMS are written to the Sent box (`SmsStatusReceiver` marks failures).
- The banner in SAO Pesan has JADIKAN DEFAULT (RoleManager) / Kembalikan ke Pesan bawaan.
- List UI (`apps/SaoMessagesList.kt`, since v1.0.100): search bar on top (provider LIKE search, highlights), views
  Percakapan / Per Tanggal / Per Pengirim / Spam; date and sender groups fold, only groups with today's messages start open.
- Spam (`SmsSpam`): system block list (`BlockedNumberContract`, readable/writable only while default), manual marks in prefs
  `sao_sms_spam`, keyword+link heuristic; contacts and OTP never spam. Blocked numbers are dropped, spam is stored silently.
- Known gaps: MMS download; RCS is impossible for third-party apps (no public API).

## Planned stages (owner request 2026-12-05, Luna Online look)

- Stage B: done in v1.0.116.
- Stage C: Luna Online style HUD (round portrait with arc HP/MP/EXP + buffs, framed minimap top-right with collapsible menu drawer, glossy quick slots).
- VRM/GLB models would need a real 3D engine (Filament + gltfio) and model files from the owner: not started.

## Planned stages (owner request 2026-12-03)

- Later: Abyss Colosseum for top players (needs online play).

## Open ideas (not started)

- **Online party/team** (owner asked 2026-12-02 and chose town detail first). Plan:
  1. Firebase: the owner creates the project from a phone browser and supplies `google-services.json`.
  2. Online account, then party with code invite and chat (max 4), then shared field presence.
  - No large MMO: that needs a paid game server.
- More languages.

## Last released

- v1.0.148 (2026-12-27): **PvP Arena** (Colosseum mode PVP, offline vs NPC; online later): `FieldMoba.kt` (`MobaMap` 12000² square, 3 lanes blue base bottom-left → red base top-right, diagonal river, mirrored jungle wall ellipses, camps, Lord Tanduk / Kadal Purba pits; `MobaMatch`: 3 turrets per lane per team (must fall outer→inner, `canHit`), crystal core exposed once a lane is cleared, minion waves every 30 s (`MAX_MINIONS` 40), NPC heroes with lane AI, retreat <25% HP, telegraphed skills, fountains heal own team / burn enemies, player respawns at base (`respawnTime`), Lord = blue +30% ATK 90 s; red units = `FieldMonster.mobaKind`, blue units = `Ally.mobaKind`; `ArenaConfig.pvpSize` 1/3/5, `engine.startMoba`). Art in `FieldMobaArt.kt` (lanes, river, bases, walls, turrets, cores, minions), HUD scoreboard + minimap diamonds. **NPC party**: `domain/model/Companions.kt` (8 mercenaries, roles TANK/HEALER/RANGER/CASTER/FIGHTER, `fee(level)`, MAX 3, LV 30+), stored per character `companions`; Kedai Petualang in Urbus (sign TAVERN, `NpcRole.TAVERN`, `TavernContent`, `PartyHooks` → `hireCompanion`/`dismissCompanion`); `FieldEngine.syncCompanions` spawns them as avatar `Ally` (follow, taunt, heal, ranged/AoE, revive after 20 s), not in Colosseum; monsters now also hit nearby allies. **Asterion titan**: final boss size `FINAL_SIZE` 3.1, 3 phases (`updateFinalBoss`: phase 2/3 enrage + summons elite guards, `finalPattern` multi-circle telegraphs via `extraCasts`), 3 stacked HP bars in the target HUD, boss hall art (`drawFinalBossHall`: carpet, rune rings, ember cracks, horned throne, braziers, banners).
- v1.0.147 (2026-12-27): **Floor 2 Urbus** + graphics upgrade. `WorldArea.floor`; FLOOR2 placeholder removed; new F2 areas URBUS (city, tiers 4-6, mounts 1-5), PASTURE, MESA, CANYON, MARSH, VALLEY, GORGE, LABYRINTH2 (`FieldRegions`, landmarks PASTURE/MESA/CANYON/MARSH/VALLEY/GORGE, `grade` = per-area screen colour grading). Stair link `LAIR ↔ PASTURE` (gate overrides: LAIR north edge, PASTURE south edge; drawn as Aincrad stairway, `isStairLink`). Unlock: `floor2Open(c)` = `questIndex >= FLOOR1_MAIN_QUESTS` (8); `floorOpen` used by `gateLock`, `worldGo`, `cityWalkable`. Main quests q9-q14 (bull, toad, lizard, scorpion, taurus, taurus_king). `Bestiary.floor2` + `Bestiary.find` (bull, toad, lizard, scorpion, taurus, taurus_king) with chibi art in `MonsterArt.kt`; F2 monsters ×1.2 HP / ×1.15 ATK / ×1.1 DEF / ×1.2 rewards (`HARD_*`, applied in `scaledTo`), faster, wider aggro, shorter attack cd, every F2 mob has a telegraphed skill (`mobSkill`), 10% Elite (`FieldMonster.elite`, ×2.2 HP, magenta aura, ★ label, 3× gear drop). 24 F2 unique drops (Asterion's Axe = GOD). Dungeon is per floor (`Dungeon.use(floor)`, `Maze` seeds; F2 red basalt palette). New biomes STEPPE/MESA/MARSH (textures in `GroundTextures`), decor BUTTE/DEAD_TREE/REED/CRYSTAL/HAYBALE/CACTUS/TALLGRASS, F2 horizon (`drawBordersFloor2`), ground features & props in `FieldFloor2Art.kt`. All fields: directional cast shadows (`castShadow`), grass sway, ambient particles per biome (`drawAmbient`, off in Hemat), marsh fog, god rays in Tinggi, atmosphere/vignette (`drawAtmosphere`). World Map tabs FLOOR 1 / FLOOR 2 / AINCRAD (`Floor2Canvas`, stair chips), Aincrad F2 opens. Urbus `TownLayout` (sandstone, sun mosaic plaza, palms; `layout.urbus`).
- v1.0.146 (2026-12-26): Skills menu icon is now two crossed swords (`CrossedSwordsIcon` in `SaoCircularMenu.kt`, the sword path plus a mirrored copy, like the launcher logo). Launching a browser app (Chrome etc.) while SAO apps redirect is on no longer always opens SAO Browser: `LauncherViewModel.browserChoice` shows a "Buka dengan" dialog (real app / SAO BROWSER, `chooseBrowser`). Other SAO redirects (dialer, SMS, camera, gallery, music) unchanged.
- v1.0.145 (2026-12-26): SAO Browser search engine defaults to Google; the stored choice moved to prefs key `engine_v2`, so an old saved choice (the owner had Ecosia) resets once to Google. Other engines stay selectable in browser settings. Reload: pull down at the top of a page (`SwipeRefreshLayout` wraps the WebView, `androidx.swiperefreshlayout:1.1.0`; child scroll check `w.scrollY > 0`) and a reload/stop icon in the address bar next to the star.
- v1.0.144 (2026-12-12): `TabsOverview` switch between normal and incognito is now two Chrome-style icons (square with the normal tab count / incognito glasses with a count badge) instead of the wide TAB BIASA / PENYAMARAN bar; incognito view has TUTUP SEMUA (closes every incognito tab, which also ends the incognito profile session).
- v1.0.143 (2026-12-12): SAO Browser tab counter in the top bar counts only tabs of the current kind (normal or incognito). Pop-ups / `window.open` / `target=_blank`: `setSupportMultipleWindows(true)` + `onCreateWindow` → `popupHandler` creates a background tab next to the opener (same kind and group) with its WebView set through `WebViewTransport`; the original page keeps loading. Snackbar "Pop-up dibuka di tab baru" (4 s) with LIHAT / TUTUP TAB. Non-gesture pop-ups are blocked while "blokir pop-up" is on.
- v1.0.142 (2026-12-12): incognito fully separate. Incognito tabs get their own throwaway WebView profile (androidx.webkit `ProfileStore` / `WebViewCompat.setProfile`, feature `MULTI_PROFILE`): name `incog_<time>`, created on the first incognito tab of a session, deleted ~600 ms after the last incognito tab closes (`endIncognitoSession`); leftover `incog_*` profiles are purged at browser start (`purgeOldIncognito`). So cookies, Google/other logins, cache and site storage of normal tabs never reach incognito and each new incognito session starts empty. `cookieManagerFor(tab)` uses the profile's CookieManager (third-party cookies, downloads). Incognito also: `saveFormData = false`, no password save offer, no password fill chip. If the device WebView lacks MULTI_PROFILE a toast asks to update Android System WebView.
- v1.0.141 (2026-12-12): SAO Browser. `TabsOverview` shows normal and incognito tabs separately (switch TAB BIASA / PENYAMARAN, starts on the current tab's kind; + button creates that kind). Bottom nav bar folded into one round button at bottom-right (`navOpen`; open = round back/forward/home/reload/star buttons, no background bar; web view now uses the full height). **Password manager** (`apps/SaoPasswords.kt`): `PasswordVault` = AES-GCM file `filesDir/pw.vault` with an Android Keystore key (`sao_pw_key`), prefs `sao_pw` (offer, fill, never list); JS `PW_CAPTURE_JS` injected in `onPageFinished` reports submits and login forms through `addJavascriptInterface(PwBridge, "SaoPw")` (host taken from the WebView URL on the main thread, never from JS; saved passwords are never exposed to page JS until the user taps "Isi sandi", which runs `pwFillJs`); offer dialog Simpan/Perbarui/Jangan untuk situs ini/Nanti (not in incognito); menu "Pengelola sandi" opens `PasswordPanel` after `pwAuthenticate` (BiometricPrompt biometric or device credential; requires a secure screen lock; `USE_BIOMETRIC`): search, reveal/copy (clipboard marked sensitive), add/edit/delete, checkup (reused/weak), import Chrome CSV (name,url,username,password,note) and export CSV after re-auth. Chrome's own password store cannot be read by other apps, so import is via Chrome's export. Gesture service: while a bank/e-wallet app is in front (`BANK_PACKAGES` incl. SeaBank `id.co.bankbkemobile.digitalbank`, or package/label hints like "bank"), all SAO overlays (edges, bottom bar, ball, Dynamic Island) are hidden (`setBankFront`).
- v1.0.140 (2026-12-09): QR/barcode scanning with ML Kit `barcode-scanning:17.3.0` (bundled). `apps/SaoBarcode.kt`: `BarcodeAnalyzer` (CameraX `ImageAnalysis`, every 250 ms, `paused` while a result is open), `describeBarcode` → `ScanResult` (url, wifi, phone, sms, email, geo, contact, event, product/ISBN, QRIS with merchant tag 59, text), `BarcodeResultSheet` with actions (open link with a fake-link warning, connect Wi-Fi via `ACTION_WIFI_ADD_NETWORKS`, call, SMS, email, map, save contact, calendar, search, copy, share), `ScanHistory` (prefs `sao_scan_history`, 30 items), `scanImageUri` (downsampled to ≤2400 px). Camera: new `CamMode.SCAN` ("PINDAI": preview + analysis only, square finder with moving line, white shutter = scan from gallery, chips DARI GALERI / RIWAYAT / DETEKSI DI FOTO) and auto-detect in PHOTO/MACRO/DOCUMENT (`qr_auto` in prefs `sao_camera`; binds preview + capture + analysis, falls back to no analysis if the device refuses 3 use cases); a chip "QR · …" appears for 2.5 s, tap opens the sheet. Gallery `Viewer`: auto-scans the current photo (cached per uri), chip at the bottom when a code is found, QR button in the top bar for a manual scan.
- v1.0.139 (2026-12-06): one tap on the clock opens its widget settings (`clockTap` 0 = settings, 1 = system clock, 2 = none; old saves with 0 now open settings). Style pickers in `WidgetSettingsDialog` show a live mini preview per style (`StylePicker`). New weather style 4 **Kartu** (card like the clock card: accent dot + city, icon, temp, condition, 3 hourly). Edit mode (`EditableWidget`): besides ⤡ scale, drag handles ↔ (middle of right edge) and ↕ (middle of bottom edge) stretch the widget box (`HomeStyle` clock/weather/control/calendar `BoxW/BoxH` in dp, keys kbw/kbh/wbw/wbh/cbw/cbh/abw/abh, 0 = auto; content gets them as min constraints via `propagateMinConstraints`), chip UKURAN ASLI resets.
- v1.0.138 (2026-12-06): clock tap and the control "Alarm" button use `openSystemClock` (`SaoClockWidgets.kt`): pick the system/known clock app among `ACTION_SHOW_ALARMS` handlers. The owner's third-party "Launcher OS" (`com.babydola.launcherios`) also handles that intent and crashed (`IncompatibleClassChangeError` in its own code). Widget settings dialog scroll area uses `weight(1f, fill = false)`.
- v1.0.137 (2026-12-06): home widgets. Bottom hint text ("▼ BUKA MAIN MENU / ▲ CARI APLIKASI") removed. Clock `HudClock` moved to `ui/components/SaoClockWidgets.kt`, 10 styles (`ClockStyleNames`: Digital SAO, Analog SAO, Minimal, Kartu, Bertumpuk, Sudut, Hari + Jam, Analog Klasik, Cincin, Teks) + 12h/AM-PM, minute/date colours, tap action (`clockTap`: alarms / settings / none). Weather (`SaoWeather.kt`): `SaoWeatherApi.loadFull` → `WeatherFull` (feels, pressure, wind dir/gusts, cloud, visibility, UV, AQI/PM2.5 from air-quality API, 24 h `HourW`, 7 day `DayW`), self-drawn `drawWeatherGlyph` icons (SAO/colour), widget styles (`WeatherStyleNames`: SAO, Ringkas, Detail + per jam, Lebar) + hi/lo, humidity, wind toggles. Tap weather → `WeatherDetailDialog` (`SaoWeatherScreen.kt`): current, summary sentences, detail tiles, 24 h chart tabs Suhu/Hujan/UV/Angin, 7-day range bars, activity scores, place picker, °C/°F. New widgets (`SaoHomeWidgets.kt`): `ControlWidget` (`ControlDefs` 16 buttons; torch + ringer act directly, others open system panels/settings) and `CalendarWidget`. Every widget: hold → ⚙ opens `WidgetSettingsDialog` (`SaoWidgetSettings.kt`, live preview). New `HomeStyle` keys k12/kap/kmc/kdc/ktp, wst/whl/whu/wwi, co/cx/cy/cz/ci/csh/ccl/clb/cfr, ca/cax/cay/caz/cam/caf/cac. Control/calendar off by default (settings fold "Widget" in `HomeScreenSettings`).
- v1.0.136 (2026-12-05): floating ball can be dragged anywhere and on release glides (220 ms) to the nearest of the 4 screen edges (`SaoGestureService.snapTarget`/`snapBall`); screen size read live (`currentWindowMetrics`), so landscape no longer leaves it mid-screen (old code used the portrait width from `addBall` and only snapped left/right); re-snaps after rotation (`onConfigurationChanged`).
- v1.0.135 (2026-12-05): **Other Worlds** (`ui/world/SaoOtherWorlds.kt`). The SAO login is now page 1 of `LoginPager` (VerticalPager, 2 full pages; hint chips "OTHER WORLDS ⌄" / "⌃ SAO WORLD", back returns to page 1). Page 2 = OTHER WORLDS: same composition as the SAO login; title and right LOGIN circle + KEMBALI stay fixed, only the 3-column game card grid (`LazyVerticalGrid`, cards 200 dp) scrolls. Max 15 games (`OTHER_WORLDS_MAX`), stored in prefs `sao_other_worlds`/`pkgs` (`OtherWorldsStore`); first run auto-fills installed games (`FLAG_IS_GAME` / `CATEGORY_GAME`). Card tap = select, MULAI › in the card or LOGIN launches; ⋮ = move left/right, app info, remove; TAMBAH GAME card/picker (games first, checkboxes).
- v1.0.134 (2026-12-05): wallpaper fix + screen saver. Cause: the SAO custom background (`HomeStyle.customBg`) is drawn over the system wallpaper, so a new system wallpaper never showed. "Ganti Wallpaper" now opens `ui/components/SaoWallpaperDialog.kt`: pick a gallery photo and set it as SAO background (copied to `filesDir/wallpaper/`), system home, lock, home+lock or all (`WallpaperManager.setStream`, clears customBg for system targets); "Wallpaper sistem / Tema" clears customBg and opens the system picker; "Hapus latar khusus". Screen saver `core/screensaver/SaoScreenSaver.kt`: `SaoDreamService` (Android Daydream, label "SAO Screen Saver", runs while charging/docked) and `SaoScreenSaverActivity` (Coba sekarang, tap to exit); `SaoScreenSaverView` = SAO clock (hex grid, rings, date, battery) or photo slideshow (camera/all, 5–60 s, crossfade + Ken Burns), anti burn-in drift; prefs `sao_screensaver`.
- v1.0.133 (2026-12-05): SAO Browser tabs persist (`apps/SaoBrowserTabs.kt`, `BrowserTabStore`): normal (non-incognito) tabs, active tab and groups in SharedPreferences `sao_browser_tabs` (saved on every change via `snapshotFlow` and in `onStop`), each tab's back/forward history via `WebView.saveState` marshalled to `filesDir/tabstate/<id>.bin` and restored lazily (`BrowserTab.restore`). Tabs panel = `TabsOverview`: group cards (tap to open, + tab in group, ungroup), loose tabs, and "Tab lama" folded section when there are more than 8 tabs (`staleTabs`: outside the 7 most recent or unused 3 days). Tab groups like Chrome (`BrowserTab.group/groupColor`): long-press a tab → add to group / remove; `GroupStrip` above the bottom bar switches between tabs of the current group; long-press a link → open in new tab / in this group (creates a group named after the host) / copy link; menu "Tab baru di grup ini".
- v1.0.132 (2026-12-05): hidden folders need a longer pull (260 dp; lock hint only after 55%) and a PIN: `VaultPinGate` (keypad, 4–8 digits, set on first use and typed twice, change via the PIN chip in `HiddenScreen`), `VaultPin` stores a salted SHA-256 in SharedPreferences `sao_vault`, 5 wrong tries = 30 s lockout (growing). No PIN recovery.
- v1.0.130 (2026-12-05): SAO Galeri. Foto/Video tabs (outside an album) show only camera media (`MediaEntry.fromCamera`: `DCIM/Camera`, `SAO Camera`); Semua and albums show everything (`MediaEntry` now has `relPath`, `path`). Selection bar: copy / move to album (`copyMediaTo` via MediaStore `RELATIVE_PATH`; new name = `Pictures/<name>`), hide (lock icon). Album tab ends with **Baru dihapus** (`TrashScreen`, system trash via `QUERY_ARG_MATCH_TRASHED`, days left from `DATE_EXPIRES`, restore = `createTrashRequest(false)`, delete now = `createDeleteRequest`). Secret: pulling down at the top of the album grid (since v1.0.131 read from raw pointer events on `PointerEventPass.Initial` with the grid at index 0, > 120 dp, lock icon grows while pulling; the v1.0.130 `nestedScroll` version never fired) opens `HiddenScreen`: folders in `/storage/emulated/0/.SaoHidden/<name>/` with `.nomedia` (`GalleryVault`, needs `MANAGE_EXTERNAL_STORAGE` "Akses semua file"), original folder kept in `.index.json`; actions restore (back to the original folder through MediaStore), copy, move, delete, new folder. Originals that cannot be deleted directly go through `createDeleteRequest`.
- v1.0.127 (2026-12-05): 4th scroll skill slot (`FieldSkill.SCROLL_4`, `scrollSlots` size 4, repo slots 0..3) filling the empty outer honeycomb spot at 225°. Floating SAO Menu: "Layar terpisah" (split screen, does not work on HyperOS) replaced by "Sembunyikan bola" (`hideBall`; the ball returns when SAO Launcher's window comes to the front or after a screen lock/unlock).
- v1.0.126 (2026-12-05): Swordsman holds a longer two-handed greatsword (right hand grips the handle below the main hand via `swordHand`/`swordU`); Blademaster (`AvatarLook.dualWield`, derived in `displayLook`) carries a second sword in the right hand. Shields (`OffhandKind.SHIELD`) are Knight-only and, once a branch exists, Guardian-only (`usableBy(classes, branch)`, repo `branchOf`); `AvatarLook.shieldOn` shows the Knight shield only when one is equipped. Starter off-hand: Knight buckler, Mage/Cleric orb, Archer quiver, Swordsman/Assassin none.
- v1.0.125 (2026-12-05): class-restricted equipment (`domain/model/ClassGear.kt`): `weaponKind` (sword/axe → Swordsman, Knight; mace → Knight, Cleric; dagger → Assassin; whip → Assassin, Archer; staff/rod → Mage, Cleric; bow → Archer), `offhandKind` (shield → Knight, Swordsman, Cleric; orb → Mage, Cleric; quiver → Archer), `armorWeight` (robe → Mage, Cleric; light → all but Mage; medium → Swordsman, Knight, Archer, Cleric; heavy → Swordsman, Knight); head/accessory/boots free; Dark Knight hybrids add their classes (`gearClasses`). Enforced in `CharacterRepository.equip`, `decodeEquipped` (wrong-job items stop counting as equipped), `bestLoadout`, gear grid (Job line, "TIDAK UNTUK JOB INI"). Per-class starter kits (`ClassStarter`; new items `wooden_mace`, `novice_robe`, `apprentice_orb`, `novice_quiver`); old saves get the job's starter weapon/off-hand/armor when they own none usable. New tiered gear bases: axe, mace, orb, quiver, robe, vest.
- v1.0.124 (2026-12-05): performance + combat feel. Town `renderTown` now culls buildings/trees/lamps/NPCs/villagers/props to the viewport before sorting (cities had thousands of objects drawn every frame). New System → **Grafik & Performa**: `Organizer.gfxQuality` (0 Hemat / 1 Seimbang / 2 Tinggi) and `fpsCap` (30/60, sets `preferredRefreshRate` in `MainActivity`), mirrored into `ui/components/Gfx.kt` (`Gfx.quality`, `avatarLod()`; `Gfx.ui` = UI previews always full, `asHero {}` = own character full in Seimbang; LOD 1 = half the crown locks, no top locks/strand edges; LOD 0 also `Gfx.flat` = flat fills without gradients/rim light; Hemat spawns 10 villagers instead of 24). Ranged attacks fire real projectiles (`Shot`/`ShotKind`: Archer arrow on an arc, Mage orb with trail, Cleric holy light, others a thrown dagger) and damage lands on arrival (`later(travel)`). Skill buttons (all but Heal) support MOBA drag-to-aim (`aimDrag` in `SaoFieldScreen`, `engine.aimAt/castAimed`, `AIM_RANGE` 420, `drawAim` shows range ring, line and area circle): aimed casts pick the monster nearest the aim point, area scrolls explode at the aim point even with no target.
- v1.0.123 (2026-12-05): mage wizard hat sits above the hair (brim at `hy+14.5`, `zBias` ~9, top short locks and the spiky crown spike hidden under it); new `AvatarLook.mageHood` (stored `mage_hood`, chosen in Change Look → Outfit for Mage): hooded robe (cloth hood shell via `hood`, trim around the face, drape to shoulders/back) instead of the hat.
- v1.0.122 (2026-12-05): all parts in the hair colour get `Part.line` = darker hair colour (outlines and strand edges no longer black); temple + behind-ear hair ellipsoids (`zBias` 3) cover the skin gap seen from the side; `HelmKind.HOOD` is drawn as a cloth bandana with a back knot (no brown dome over the hair).
- v1.0.121 (2026-12-05): menu opacity setting (System → Tema SAO slider "Kepekatan menu", `Organizer.menuOpacity`, default 0.62, range 0.3–1): `SaoTheme(panelAlpha=)` scales `panelBackground(Alt)` alpha; `LauncherSettings.updateOrganizer` mirrors it to SharedPreferences `sao_ui`/`menu_opacity`, which the floating SAO Menu in `SaoGestureService` reads. Names: the old "Nama Pemain" setting is now **Player ID** (global, `LauncherSettings.playerName`); each account slot has its own player name (`CharacterRepository` `KEY_NAME`, edit in System → Lain-lain (`slotNames`, `renameSlotName`), in the character window pencil (`renameCurrentCharacter`) or the slot ⋮ menu). Home HUD shows the active character's name (falls back to the ID).
- v1.0.120 (2026-12-05): launcher icon redrawn by `tools/make_launcher_icon.py` (white→grey gradient ring with thin shadow, crossed Damascus sword with watered-steel waves + Excalibur with gold swept guard and blue gems). Hair styles: new `SHOULDER` (Sebahu) and `MEDIUM` (Sedang, the old long), `LONG` now reaches the lower waist with locks over the front shoulders to the chest; behind-ear locks fill the gap (back shoulder for all, front shoulder for flowing styles). Saves: old "LONG" loads as MEDIUM, new long stored as "LONG_WAIST" (`CharacterRepository`). Outfit tab icon is `OutfitIcon` (tunic/dress). Equipment changes the avatar: `CharacterState.displayLook` adds `ArmorKind` (LEATHER/CHAIN/COAT/PLATE from item id/name, `ItemDef.armorKind()`), `HelmKind` (HOOD/HELM/CIRCLET/CROWN) and boots tier; colours by rarity (`rarityMetal`/`rarityTrim`). Render sites use `displayLook`; Change Look still edits the base outfit (`look`).
- v1.0.119 (2026-12-05): hair strands (`Part.strand` caps/cones) are drawn as tapered leaf shapes without the full round end ovals (those showed as black blobs when a lock pointed at the camera); side locks and back strands are strands too; pointed sideburns in front of the ears (shorter for female); spiky gets one big crown spike slanting up and to the side.
- v1.0.118 (2026-12-05): hair shell (`Ell.shell`) keeps its natural depth when the avatar faces away (only forced to the back when facing the camera), so strands draw over the black base from behind; shell has almost no lit band (no grey disc). Strands vary per index via `vr(i, salt)` (fixed hash): 12 crown locks + 8 short top locks, sizes/lengths differ; spiky = crown spikes forward, 7 back spikes backward of mixed size (old upward spike row removed); bangs have mixed lengths (`bangShape`).
- v1.0.117 (2026-12-05): hair no longer a plain ball: 12 crown locks (`strand`/`strandTip` on the shell ellipsoid via `onShell`, edge lines via `Part.strand`) from the crown to forehead, sides and nape; spiky adds 5 back spikes. Male/female differ: female slimmer limbs/shoulders/waist, chest shape, smaller chin, bigger eyes, lashes, thin arched brows, pink lips, longer side locks; male bigger jaw, narrower eyes, thick straight brows. Limbs have joints: tapered upper arm/thigh, round elbow and knee (knee guard for Knight/Swordsman), forearm and calf bulge, slight resting bend.
- v1.0.116 (2026-12-05): Stage B look. `renderParts` uses toon/cel shading (3 hard bands: warm lit, base, warm shade) on `Ell`/`Cap`/`Tube` plus a warm `RimLight` on the dark edge; hair base cap has an anime "angel ring" shine (`Ell.shine`). Hair is layered: 7 bangs, 2-segment side locks, back strands (long = 2 segments), ponytail/twin tails; strand tips follow `AvatarPose.hairX/hairZ`. `HairSpring` (damped spring) drives them in `SaoAvatarStage` (lags on rotate, swings back when walking/running, breathes); other avatars get a procedural sway when both are 0.
- v1.0.115 (2026-12-05): Change Look is portrait (`SaoHomeScreen` forces portrait for `WorldStage.CREATE`): top 55% forest stage (`ForestStage`: sky, clouds, god rays, castle, lake, canopy, tree-stump platform, light particles) with `SaoAvatarStage` (pose presets Santai/Jalan/Lari/Siaga/Serang blended via animated weights, auto-blink, breathing), drag = rotate, pinch = zoom body↔face, expression chips; bottom 45% glass panel with icon tabs Identitas/Wajah/Rambut/Pakaian/Senjata and `PreviewGrid` cards rendering mini avatars.
- v1.0.114 (2026-12-05): battery/heat fix. Compose frame loops and infinite transitions kept ticking at display rate while the launcher was in the background (Choreographer keeps firing), so `MainActivity` now drops the whole UI below STARTED (`currentStateAsState` + `rememberSaveableStateHolder`; VM state survives, plain `remember` state resets) and asks for 60 Hz (`preferredRefreshRate`). Dynamic Island compact wave redraws at ~8 fps instead of 25 fps over other apps, and its BitmapShader is cached.
- v1.0.113 (2026-12-04): dragon & wyvern rider sits at the neck base by the shoulders (`neckT` 0.06, `seatW` = W·0.9, `riderHeight` ×1.04, 2D `seat2D` 26/82); wyvern size ×1.5 (`sizeMul` 1.05). Rider body stays at player size.
- v1.0.112 (2026-12-04): wyvern half size (`sizeMul` 0.7) and slim (thin body, neck and legs) with short clawed front arms that do not touch the ground.
- v1.0.111 (2026-12-04): `Mounts.all` and the stable list are `distinctBy { it.id }` so a repeated id can never crash the LazyRow again.
- v1.0.110 (2026-12-04): fix crash when buying Unicorn/Wyvern (duplicate `griffin` MountDef key broke the shop LazyRow; mount ids must stay unique); body collisions: town walker bumps tree trunks/palms/lamps (`TownLayout.smallObstacle` spatial grid), benches/hedges/planters, NPCs and villagers; field player bumps trees, pines, rocks, monsters and the camp NPC (`bodyBlocked`, only when moving closer so it never traps); districts richer (`fillBlock`: terraced houses, signed shophouses with kiosks/carts, office towers with flagpoles, hedge parks with statues, double-row markets with billboards, courtyards with wells), sidewalks + dashed center lines + zebra crossings on district avenues (`avenues`, `crossings`, `miniPlazas`), planters along avenues.
- v1.0.109 (2026-12-03): quest panel can be minimized to a flag chip (`questMinimized` in `SaoQuestTracker.kt`, shared by town and field).
- v1.0.108 (2026-12-03): flight pose (`drawMountedAt(flying=)`: legs folded and still, only wings flap), auto zoom-out while flying (`FieldCamera.flyK`) and lower altitude (`FLY_HEIGHT` 120); zoom range 0.3–2.8 with ×1.25 steps (`FieldCamera.zoomIn/zoomOut`) and wider chunk loading when far (`chunkRadius`); dragon 1.9× (≈1.5× griffin); SIT/rest (`toggleSit`: +8% HP/MP every 2 s, standing regen slower); field skill cluster in honeycomb rings around SERANG (inner: ULTI/branch/heal, outer: scrolls + DASH), pills column left of it, potions + Duduk row under zoom buttons; town top-right menu = field menu (Status, Bag, Skill, Pet, Mount, Map, mount toggle, zoom); new mounts Unicorn (grade 3, land), Pegasus (grade 4, flies 30 s), Wyvern (grade 5, flies 45 s, no front legs). `MountKind.flies`.
- v1.0.107 (2026-12-03): open-world camp NPCs (`camp_*` QuestGivers, one per area except Labyrinth) at the area hub with a 700-unit safe zone (no aggro/chase), tent + campfire, BICARA panel in the field (`SideQuestContent`); FIND quests with golden light pillars at `FieldRegions.findSpots`; camp quest chains link to city NPCs (deliver/meet).
- v1.0.106 (2026-12-03): cities 4× bigger (Ironcrest 6×): `TOWN_W/TOWN_H` are now per-city vars (`citySize`, `cityOffset`; old 2400×1800 core is shifted to the middle, its edge roads/rivers extended, its gates moved to the outer wall); `buildDistricts` adds a south grand plaza (fountain, quest board, benches, statues), Mayor's Hall (Ironcrest: Royal Palace + Mayor's Hall west), Colosseum inside the city (prop `COLOSSEUM` + door gate), street grid with houses/inns/library/chapel, parks, markets, auto bridges, more villagers. New quest types MEET/DELIVER/FIND (`QuestHooks`, talking to an NPC opens `NpcDialog` → MEET/DELIVER progress); mayor quest chains (`m_*`, `requires`) and board courier quests (`b_*`).
- v1.0.105 (2026-12-03): Kobold Labyrinth is a seeded 10×10 maze (`Dungeon` in `FieldZones.kt`: walls, dead ends, pillars, boss room rows 0-1, entry east row 8) with a bright blue-grey floor and warm sandstone walls, torches, moss, chests, bones, crystals, runes; a rotating difficulty portal at the entrance (`DungeonDifficulty` Easy/Normal/Hard/Extreme, portal colour = difficulty, barrier until chosen, `enterDungeon`, monsters inside rebuilt by `dz()`, boss HP/ATK × `partySize`).
- v1.0.104 (2026-12-03): 4-step attack combo (`comboStep`/`comboWindow`, `COMBO_MUL`, class finisher with AoE + knockback, spin animation), skill right after combo = CHAIN +30%; stronger elemental effect layers + screen shake; griffin/dragon flight in open world (`toggleFly`, stamina 25/40 s, ×1.6 speed, ignores water/obstacles, no combat, monsters lose track; not in Labyrinth/Colosseum).
- v1.0.103 (2026-12-03): HUD: fixed joystick bottom-left in field (like town/house), HP/MP potions next to skills; custom skill icons per skill (`CustomGlyphs.kt`, `ScrollSkill.glyph()`, `ClassBranch.glyph()`); grey icon + rotating sweep + countdown on skills, attack and DASH; faster house walking; 3D forward lean when running (`AvatarPose.run`); fiercer dragon (S-neck, horns, slit eyes, teeth) and rider legs sized to the player; boss HP up (main ×16, mini ×6); town auto-walk uses A* (`TownLayout.findPath`).
- v1.0.102 (2026-12-03): griffin 1.5×, dragon 2× with short thick legs.
- v1.0.101 (2026-12-02): griffin (eagle talons + lion paws) and dragon (claws, membrane wings, rider sits on the neck) redrawn with wide wings; Aincrad tab is a parchment floating-island map, F7 = Kahyangan Nirvana; house interiors have an analog joystick besides tap-to-move.
- v1.0.100 (2026-12-02): SAO Pesan search, folding groups by date/sender, SAO spam filter + block.
- v1.0.99 (2026-12-02): SAO Pesan can be the default SMS app so OTP codes arrive instantly (notification + copy code).
- v1.0.98 (2026-12-02): job branches for all 6 classes (incl. Paladin/Guardian, Summoner), branch skills, per-class attack rhythm, summons/taunt/heal roles, Dark Knight combos.
- v1.0.97 (2026-12-02): save point altars + login at last save point, Colosseum rocks/hills, bigger minimap player marker, quests grouped Main/Side/Special, Secret Job Dark Knight via Special Story.
- v1.0.96 (2026-12-02): open world split into 8 areas with glowing gates, 24 mini bosses + 3 main bosses with unique drops, new World Map (Floor 1 + Aincrad F1–F7), real-time Colosseum (Boss / NPC). Ambush removed.
- v1.0.95 (2026-12-02): city travel by teleport or on foot, unlocked in order.
- Before that:
  - unique city layouts;
  - gallery fast multi-select with select per date;
  - floating SAO Menu grid with a fallback for HyperOS recents;
  - SAO Music picker;
  - crossed-swords launcher icon;
  - Messages SIM 1/2;
  - unlimited Sword Skill slots;
  - Items panel as a grid.
