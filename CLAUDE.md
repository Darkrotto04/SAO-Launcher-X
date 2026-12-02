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
- Moving between cities (`LauncherViewModel`: `enterCity`, `worldTeleport`, `refreshOpenCities`; helpers in `SaoCityScreen.kt`):
  - Cities unlock in order (`CITY_CHAIN`): Dawnhold → Marisa → Sylvaria → Ironcrest.
  - On foot through the field: a city gate opens only once the previous city has been visited.
  - Teleport (crystal in each Main Hall, or the World Map): only to visited cities; LV and Gold requirements apply.
  - Visited cities are stored per character in `visited_cities`.
- Field: 9 zones with mini bosses; the dungeon "Labirin Kobold" with the Kobold Overlord; timed buffs;
  3 scroll-skill slots; multi-hit attacks; pets with gear; mounts.

## Open ideas (not started)

- **Online party/team** (owner asked 2026-12-02 and chose town detail first). Plan:
  1. Firebase: the owner creates the project from a phone browser and supplies `google-services.json`.
  2. Online account, then party with code invite and chat (max 4), then shared field presence.
  - No large MMO: that needs a paid game server.
- More languages.
- Floor 2 content.

## Last released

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
