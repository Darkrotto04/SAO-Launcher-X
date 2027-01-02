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
  1. builds the world packs and `assembleDebug` (JDK 17, Gradle 8.9), fonts from `tools/fetch_fonts.py`, SFX from `tools/generate_sao_sfx.py`;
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

- Floors: F1 (4 cities), F2 (Urbus), F3 (Archos Citadel, the first great city), F4 (Tidewater, canal city, 3D only), F5 (Tambora, 3D only). F3 opens after q14 (Asterion); stairs GORGE → GLADE.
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

## 3D character models (released in v1.0.166, owner request 2026-12-29)

- Player, party and NPCs use anime models built from the VRoid sample models (CC0, VRoid Project / pixiv; the licence is checked
  from the VRM metadata). Normal monsters keep the old models. The owner will review monsters later.
- Assets: `tools/fetch_vroid.sh` (pinned commit of `madjin/vrm-samples`) runs `tools/make_vroid.py`, which writes light GLBs to `godot/assets/vroid/`
  (git-ignored): `body_<m|f>[_robe]`, `hair_<style>`, `ears_cat`. The tool also makes the own shapes: morphs `SAO_EyeTilt/EyeBig/FaceSlim/FaceRound`,
  the spiky hair (medium hair + generated strands) and the ponytail. When the fetch fails the game falls back to KayKit.
- `godot/scripts/vroid.gd`: `Vroid.build(cdata, cls, look)` replaces `Chars.load_model`. The hidden KayKit rig still plays every animation; `_retarget`
  copies its pose to the VRoid skeleton each frame (both rest in T-pose), plants the feet, and moves weapons into the hands under the same node names,
  so trails, rarity glow and hide toggles keep working. Hair/cape sway in shaders, blinking, mood faces (attack, hit, cheer, down). `npc = true` lowers the
  update rate with distance.
- `godot/scripts/people.gd`: looks of named NPCs (`NAMED`), random but stable looks from the name. Bosses are monsters again since v1.0.171 (`boss_rig.gd`, see "Last released").
- Look session keys added: `eyeStyle`, `expression`, `face` (also in the 3D editor, tab WAJAH). Party members send their own `look`.
- Armour (`godot/scripts/armor.gd`): chest plate, gloves and boots are shells taken from the body mesh itself (cut by rest-pose position, pushed out along
  smoothed normals, skin weights kept), so they always fit; helmets per class (`HELM`), pauldrons, tassets and knee caps are generated and attached to bones.
  `Vroid.set_gear(look, hidden, style)`; colours by rarity (`METAL`). Hair under a helmet is pulled in by the hair shader (`helm`).
  Hide toggles per part (HEAD, ARMOR, PAULDRON, GLOVES, BOOTS, CAPE, SHIELD) in the character window; extra names live in `CharacterState.hiddenParts` (same pref `hide_gear`).
- Weapons: `_slim_handle` thins the KayKit handles and lengthens the greatsword grip; `_two_hands` puts the left hand on it by IK during 2H animations.
  Poses `tuck` (roll / somersault) and `astride` (riding) are blended over the animation.
- Creatures (`godot/creatures/`, committed; `beast.gd`): rigged by `tools/make_creatures.py` from CC0 meshes (sources in `CREDITS.txt`) and animated in code
  (trot, wing flap, flight); wolf, fox and horse use Quaternius clips; fairy, slime and owl are built in the script. `fetch_animals.sh` is gone.
- Movement: second dodge tap = real 360° roll (`player._spin`), double jump with somersault, flight on griffin/dragon/pegasus/wyvern (`toggle_fly`, stamina ring on the
  TERBANG button, up/down buttons held, forced landing picks a free spot). No combat, gates or interactions while flying.
- Pets (`godot/scripts/pet.gd`): fight in 3D and use 2 equipped skills automatically (`PetSkills` in `Pets.kt`, 4 per kind, unlocked at pet LV 1/5/12/25; pref `pet_skills`).
  Panel TUNGGANGAN & PET: status, 3 gear slots, skill slots. Events `petGear`, `petSkill`. Pet skills are not used in the 2D field.

## 3D conversations, quests and items (since v1.0.171)

- All NPC conversations and services run inside the 3D world; the old hand-off to the 2D city (`openService`, `EXTRA_SERVICE`) is removed.
  - Kotlin: `world3d/NpcScripts.kt` is a stateless dialog engine (`run(repo, npc, pick, input, area)`, `marks`, `questJson`, `npcs3d`). NPC ids: `elder`, side-giver keys, `ROLE:<NpcRole>`.
  - Bridge: `World3dProvider.kt` (ContentProvider, not exported, main process) answers `SaoBridgePlugin.service(json)` / `serviceReply()` from `:world3d`; `World3dSync.kt` applies events in order under a mutex.
  - Godot: `npcs.gd` places NPCs, marks ("!" = quest available, "?" = quest running, nothing = done), gather nodes and find pillars; `main.talk_npc/ask_npc/_poll_service/_run_cmd`; `hud.gd` draws the dialog (close with the cross at the top right, options stacked vertically).
  - Quest panel in 3D holds the whole 2D quest log.
- Items: `GoodKind` {POTION, ETHER, ELIXIR, TONIC, MATERIAL} with hp/mp/atk/def/min level in `GoodDef`.
- GM account: the character named "Darkrotto" gets all stats x3 (`CharacterState.isGm` / `gmMul`).
- Skill slots: 6 groups of 4 (`SKILL_GROUPS`, `SKILL_SLOTS` = 24, repo `setScrollSlot` 0..23); a skill can sit in one slot only. The 2D field still uses the first 4.
- Mounts are first summoned (`mount_out.gd`), then ridden with NAIK; pets are summoned or returned to the bag.
- Weapons: `weapons.gd` maps item ids to the meshes in `godot/weapons` (Quaternius, CC0); metal colour by rarity. HUD art: `tools/make_skill_art.py`.

## Environment look (since v1.0.172)

- `godot/scripts/surf.gd` (`Surf`): textured materials without UVs (world-space mapping, rows always level) for boxes, prisms, cones and cylinders;
  `guess()` picks stone/wood/plaster/roof from shape and palette colour, `town.skin` forces one ("plain" = none, "glass"). `Surf.apply_kit` adds
  brick/wood/slate detail to the remaining KayKit buildings from their palette colour; `Surf.rock` = triplanar boulders with moss.
- Textures: `godot/textures` (Poly Haven, CC0), made by `tools/make_env_textures.py` (colours normalised so palette colours can multiply them).
  The `.import` files there and in `godot/nature` are committed on purpose (mipmaps + VRAM compression); `stage_godot.py` drops the desktop format.
- Nature: `tools/make_nature.py` generates `godot/nature/nature.glb` and the leaf textures (trees with a light `_far` version, palm, cypress, World Tree, bushes, boulders).
  `trees.gd` draws them in 32 m cells with visibility ranges.
- `world.gd`: textured terrain shader, mountain ring outside the map (`_build_backdrop`), cloud dome, open sea at Port Marisa, grass in two detail levels built one chunk per frame.
- `town.big_house`: variants 0-3 (two floors) and 4-5 (cottages) replace the KayKit homes; fields use them through `world._cottages`.
- Box rotation: use `Basis(UP, rot) * Basis().scaled(size)`; `Basis(...).scaled()` scales in the parent space and skews rotated boxes.
- The camera stops in front of houses (`cam._wall_t`).

## Collisions, AUTO mode, skill effects, body shapes (since v1.0.173)

- Collisions: solids are circles `[c, r]` or oriented boxes `[c, r, half, rot]` in `world.gd`; `auto_solid`/`_scan_solids` (fields) and `town._auto_solids`
  derive them from the placed meshes. `push_out` = objects, `push_dynamic(p, radius, me)` = living bodies (`bodies`, refilled each frame by
  `main._collect_bodies`: player, NPCs, monsters, party, mount, pet). Player, monsters, party, mount and pet all use both. Bushes stay passable.
- Navigation: `world._nav` (AStarGrid2D, 2 m cells, filled a few rows per frame) and `world.find_path(from, to)`; used by auto-walk, chase and `main.plan_path`.
  Interact points must stay reachable (all doors, NPCs and gates).
- Ponds: water collision equals the drawn water surface and the terrain never hides it, so map and field agree.
- AUTO (`main.set_auto`, `_auto_step`): hunts the target of a running KILL quest (travels to its area), otherwise monsters within `AUTO_R`; uses the active
  skill group, basic skill and potions, dodges boss circles, pauses 1.2 s when the joystick is touched. Bosses are only fought when they attack or are the target.
- Monsters: 9/13/15 per zone, 5-10 minions around each boss, camps (`_boss_camps`). Distant monsters update less often and are hidden beyond 70 m.
- `skillfx.gd`: `play(id, ctx)` holds one choreography per scroll skill, job skill and basic skill; `support(id, eff, col)` for buffs.
  A new skill needs an entry there. Damage is dealt in parts through `player._deal(..., parts)`.
- HUD: `_fs()` scales text (setting "Ukuran tulisan"); hub icons in two rows left of the minimap, QUEST/MAP/BAG/AUTO under it; area and floor maps are
  transparent (`_map_a`), the World Map is not.
- `bodyshape.gd`: body types SLIM/IDEAL/MUSCULAR/CHUBBY/FAT move the vertices of the `Body` mesh with one position-based field, so skin, clothes and the
  armour shells (cut from the result) stay aligned; `tallness` SHORT/MEDIUM/TALL; beards (`beard` MUSTACHE/GOATEE/STUBBLE/FULL/LONG) are cut from the face mesh and use the head
  hair texture with thinning strand edges (shader kind `beard`). Owner rule: beards are for men only; TWIN_TAILS and the hair clip (`HairClip`) for women only.
  Kotlin: `BodyType`, `BodyHeight`, `Beard` in `AvatarLook` (keys `body_type`, `body_height`, `beard`); editor tab BADAN in `creator.gd`; random for NPCs in `people.gd`.

## Login, bag, Floors 2-3 in 3D (since v1.0.174)

- Login: `LauncherViewModel.worldLinked` starts the 3D world at the save point (or Dawnhold); LOGIN waits behind it. New characters also go straight to 3D. The 2D city is no longer opened after login.
- Bag: `BagRules` (`Character.kt`): 60 slots, +20 per upgrade, fixed price list `COSTS` (15 steps, up to 360). `CharacterState.bagUp/bagCapacity/bagUsed/roomFor`, repo `upgradeBag`, `discardEquipment`, `grant(id, force)` → ADDED/OWNED/FULL.
  HUD bag: capacity bar with +, multi-select with quality chips, SELL only in cities, DISCARD anywhere, both with confirmation. Events `bagUp`, `trash` [ids], `sellGear` [ids], `take` id.
- Bag full (owner rule: never sell automatically): anything that does not fit waits in `Bridge.state["loot"]` {id: {k: GEAR/BAG, n}} (saved in `w3d_state`) and the HUD card (`_draw_loot`) asks AMBIL / ABAIKAN / ABAIKAN SEMUA; AMBIL with a full bag opens the bag in swap mode (`bag_swap`: discard, then the item goes in).
  Every item source must use `Bridge.bag_add` or `Bridge.bag_fits` + `loot_add`. Monster materials are rolled in Godot (session `mats`); drop names come from session `drops`. Quest and mail rewards refuse to be claimed while there is no room (`rewardFull`).
  Gear the player already owns cannot be kept twice (owned gear is a set of ids), so duplicates are still sold, with a message.
- Data: `areas.gd` holds all areas of floors 1-3 (`MOBS` with `f` = floor, `HARD`, `make_elite`, `STAIRS` for gates between floors, `CITIES`); `floors.gd` `READY_3D`. Same numbers as the Kotlin `Bestiary` / `FieldRegions`.
- Biomes: `biomes.gd` = palette, cliffs (`RELIEF`, kept away from roads, zones, gates, boss camps), tree kinds, landmarks per area, stair monument (`stair_gate`), weather particles that follow the camera. `world.gd` calls it; Floor 1 biomes stay in `world.gd`.
- Cities: `town2.gd` extends `town.gd` (`_custom`, `_layout_custom`, `_build_custom`, `_shape`, `_data`): Urbus and Archos Citadel. No villa hill there. NPCs come from `NpcScripts.npcs3d` (missing services are filled from Dawnhold / other cities).
- Monsters: `tools/make_mobs.py` generates the skinned meshes; `mob_rig.gd` builds and animates them, with boss variants by boss name (`BOSS`). Dark elves are VRoid models (`monster._build_elf`).
- Floor bosses (`stats.final` phases: Asterion 3, Nerius 4) summon guards through `main.summon` (queued, added after the monster loop; never add inside the loop). Summoned monsters do not respawn.
- AUTO without a quest walks to the nearest pack when none is within `AUTO_R`, and keeps its target (`_auto_prev`). Spawn points are moved out of walls by `world.standable`.
- Smoke test for some areas only: `-- --smoke --areas=URBUS,LABYRINTH2`.
- `town.gd` unit cylinder/cone height must stay 1.0 (Godot default 2.0 made every tower and post twice as tall until v1.0.173).

## Floor 4 and Fragments (since v1.0.176)

- Floor 4 = city `TIDEWATER` + fields REEF, LAGOON, MANGROVE, WRECK, PEARL, STORM + LABYRINTH4 (LV 70-92, final boss Thalassa, 4 phases). Opens after q20 (`floor4Open`), main quests q21-q26.
  3D only: the 2D world map and `FieldRegions` stop at Floor 3. Stairs ELFWOOD ↔ REEF. Planned levels: F5 90-115, F6 115-145, F7 145-200.
- `COAST` biomes (`world.gd`: reef, wreck) have sea instead of mountains at the map edge (`sea_level`). STORM has rain and lightning (`Biomes.storm_tick`).
- Tidewater (`town2.gd`): island `ISLE`, sea level `SEA`, `canals`, arched bridges `[rect, y, rise, axis]` (computed for every street × canal crossing; `world.height_at` follows the arch), quay walls `_quay`.
- Gondola: `DOCKS`, `gondola_path` (AStar over the canal lines), ambient `gondolas`; ride in `main.gd` (`_gondola_start/_step/_end`, 50 Gold, action button skips). While riding, `player.update` is not called and `player.seated` blocks attack, dodge and jump.
- Fragments (`domain/model/Fragment.kt`): one per floor, derived from `questIndex` (all main quests of the floor done), so they are not items and can never be sold, dropped or traded (owner rule).
  All 7 are required for the final Floor 7 mission and God Tier (`CharacterState.godTierUnlocked`). `quests = 0` = floor not built yet; set it when a floor is added. 3D: session `fragments`, tile FRAGMENT, `hud._draw_fragments`, gems on the World Map.
- Online plan (concept doc given to the owner 2026-12-30): authoritative server, Nakama recommended over Firebase. Open owner decisions: server choice, and whether offline Fragments carry over to online accounts.

## City names (owner request 2026-12-30: ancient cities of Java and Nusantara)

Older notes below use the old names. Ids in code and saves (`TOWN`, `PORT`, `URBUS`, ...) are unchanged; only the shown text changed.

| Floor | Id | Name now | Old name | Why |
| --- | --- | --- | --- | --- |
| 1 | `TOWN` | Kota Sunda Land | Dawnhold (Sundapura until v1.0.179) | the lost land mass of ancient Nusantara (owner choice) |
| 1 | `PORT` | Pelabuhan Hujung Galuh | Marisa | old trading port of East Java (Airlangga's time) |
| 1 | `SYLVARIA` | Desa Tarik | Sylvaria | forest settlement that grew into Majapahit |
| 1 | `FORTRESS` | Benteng Tumapel | Ironcrest | origin of Singhasari, home of the smith Mpu Gandring |
| 2 | `URBUS` | Kota Medang | Urbus | capital of old Mataram, stone temples with the bull Nandi |
| 3 | `ARCHOS` | Wilwatikta | Archos Citadel | Majapahit, the great capital |
| 4 | `TIDEWATER` | Kota Sriwijaya | Tidewater | maritime power, city on the water |
| 6 | `TAMBORA` | Kota Tambora | Ashenreach | kingdom buried by the 1815 eruption (ash) |
| 5 | `DAHA` | Daha | Cogspire | capital of Kediri, King Jayabaya's prophecies (time) |
| 6 | `SARANJANA` | Kota Saranjana | - | hidden golden city of Borneo legend, opens after Floor 6 |
| 7 | - | Kahyangan Dihyang | Kahyangan Nirvana | Dieng, "abode of the gods" above the clouds, last city |

New cities, city buildings and floors must follow this theme.

## Villages (since v1.0.178, owner rule 2026-12-30: every floor has at least 4 settlements, normally 1 main city + 3 villages)

- F2 `POHPITU` (MESA), `WATUGALUH` (CANYON), `TAMWLANG` (MARSH) · F3 `CANGGU` (FALLS), `SIMPING` (MOOR), `KUDADU` (FROST) · F4 `MINANGA` (LAGOON), `KOTAKAPUR` (WRECK), `MUARAJAMBI` (PEARL) · F5 `PEKAT` (SULFUR), `SANGGAR` (LAVA), `DOMPU` (TEMPLES) · F6 `MAMENANG` (GEARWOOD), `HANTANG` (SANDS), `JARING` (LIBRARY). In brackets: the field with the gate. Floor 1 already has 4 cities. Floor 7 needs the same.
- `godot/scripts/village.gd` builds them all from `VILLAGES` (gate side `f`, `look` palette, house kinds, `back`/`left`/`right` features, plaza centre, `lore` text of the stone inscription). A new village = one entry there
  + `areas.gd` (MAP, LINKS, CITIES), `floors.gd` (NODES, LINKS), `main._smoke_order`, `WorldArea` (`village = true`), `VILLAGE_NPCS` and `teleportReq` in `SaoCityScreen.kt`, giver `mayor_<id>` + quests `v_<id>1..3`, TSV and `EN`.
- Villages are 3D only (`WorldArea.village` hides them from the 2D map) and are not in the Kotlin `WORLD_LINKS`. The teleport crystal groups destinations by floor.
- Town flags in `town.gd` instead of id checks: `sea_all`, `lava`, `bare`, `inner_rect`, `rim`.

## Mount and pet shortcuts (since v1.0.178)

- HUD bar buttons `mount_q` / `pet_q` next to the potions: tap = ride / dismount, summon / put away; hold = choose another in the TUNGGANG panel. Last used ids in `Bridge.state` (`last_mount`, `last_pet`).
- Owner rule: after a dismount (button, attack, skill) the mount is put away, and a pet that was put away stays away, until called again (also after area changes and login).
- Pegasus wings: one griffin wing mirrored in `tools/make_creatures.py` (the griffin's rest pose is twisted, so its two wings are not symmetric).

## Floor 5 Tambora (since v1.0.178)

- City `TAMBORA` + fields ASHLAND, SULFUR, BURIED, LAVA, TEMPLES, CALDERA + LABYRINTH5 (LV 90-115, final boss Malvegar, 4 phases). Opens after q26 (`floor5Open`), main quests q27-q32, Fragment Ingatan. 3D only. Stairs STORM ↔ ASHLAND.
- `godot/scripts/nusa.gd` (`Nusa`): Nusantara building kit shared by cities and biomes: `candi`, `stupa`, `bentar` (split gate), `pendopo`, `house` (joglo / limasan / uma lengge), `beringin`, `umbul`, `obor`, `keris`, `buried`. Use it for Floors 6-7 too.
- `Biomes.volcano` (mountain with lava streams outside the north edge), `_plume` (smoke), `basalt`, `arca` (dwarapala statue from the monster mesh). `world._is_lava()` switches water to `LAVA_SHADER` (city canals, LAVA and CALDERA ponds).
- Monsters: komodo, banaspati, arwah, dwarapala, magma, malvegar (`tools/make_mobs.py`).

## Floor 6 Daha (since v1.0.179)

- City `DAHA` + fields SUNDIAL, GEARWOOD, KAMANDANU, SANDS, LIBRARY, CLOCKS + LABYRINTH6 (LV 115-145, final boss Batara Kala, 4 phases). Opens after q32 (`floor6Open`), main quests q33-q38, Fragment Waktu. 3D only. Stairs CALDERA ↔ SUNDIAL. Theme: time and King Jayabaya's prophecies.
- `godot/scripts/daha.gd` (`Daha`): time kit and the six field landmarks. `gear`/`dial`/`spin` collect turning parts in a dictionary, `flush` draws them (rotation in the shader, one MultiMesh per kind); also `tower` (clock tower with meru roof), `hourglass`, `gunungan`, `stage` (shadow puppet screen), `gong`, `shelf`, `sundial`, `dungeon` (tone "clock").
- `godot/scripts/kota_daha.gd`: round city laid out like a clock face (`at(degrees, radius)`), ring canal with water wheels, two ring roads painted analytically in `paved`, palace at 12 o'clock.
- Rice terraces `_sawah` live in `town2.gd` and are shared by the villages and Daha.
- Monsters: wayang, garuda, lontar (rig style "book"), pasir, buto, kala (`tools/make_mobs.py`, helper `gear`).

## Floor order, unlocks and keys (since v1.0.180)

This section overrides the floor numbers of Tambora and Daha in the older sections above.

- Order: F4 `TIDEWATER` (LV 70-102) and F5 `DAHA` (LV 75-122) open together after the F3 main quests; F6 `TAMBORA` (LV 120-162) opens after both; Saranjana (LV 155+) after F6; F7 planned LV 160-200.
  Stairs: HOLLOW ↔ SUNDIAL (F3-F5), STORM ↔ ASHLAND (F4-F6), CALDERA → SARANJANA.
- Quest ids kept their old numbers. `CharacterState.tracks` holds one index per main line (pref `quest_tracks`; `decodeTracks` migrates old saves), so F4 and F5 quests run in parallel. Use `floorDone(n)`, never `questIndex`, for unlocks.
  Fragments: TIME = F5, MEMORY = F6.
- Floor Keys (`key_1..6`, `floorKeys`, `KEYS_NEEDED` 6): missions of the six rulers after F6 is done (LV 140+, beat each floor boss again). All six open F7. They are not Fragments.
- Rulers live in a building near the plaza that can be entered: interior kinds `palace` (URBUS, ARCHOS, TIDEWATER, DAHA, TAMBORA, SARANJANA) and `hall` (mayors, tribe chief, village heads). Their quests are `r_*` (MAIN).
- `guards.gd`: two guards at every city gate and patrol squads on the street graph; they have collision.

## Illustrated maps (since v1.0.180)

- `mapview.gd` draws minimap, area, floor and world map: pinch zoom, pan, +/- buttons, building outlines, service icons, names when zoomed. NPC dots only for quest givers.
- Pipeline: `godot -- --maps` (`mapshot.gd`, env `SAO_MAPS` = output folder, `SAO_MAP_IDS` = areas) takes a top-down picture, a building mask and a JSON per area; `tools/make_maps.py` turns them into
  `godot/maps/` (committed: area pictures, `f1..f6.webp` islands, `world.webp`, `maps.json` with building polygons and points).
- **Rebuild an area's shot and rerun `make_maps.py` whenever its layout changes**, otherwise the map no longer matches the field. `make_maps.py` needs the raw shots of all areas. Point `SAO_MAPS` at the folder with the full set; the tool stops when an area would be lost.

## 3D assets from the owner (requested 2026-12-30, weapons done in v1.0.188)

- Owner's Google Drive folder "3D" (60 zips, about 3 GB, mostly Sketchfab): weapons, helmets, shields, bosses, dragons, realistic warriors, animation packs. The Drive connector only downloads files under 10 MB;
  larger ones need `drive.usercontent.google.com` in the owner's allowed domains.
- Check the licence of every model before use (Sketchfab API `api.sketchfab.com/v3/search`). CC Attribution is fine with a line in a `CREDITS.txt`. Do not use NonCommercial/NoDerivs models or models taken from other games (Lineage II, Dark Souls, Warcraft, ...).
  PolyMate (Alstra Infinite) forbids redistribution, so it must not be committed to this public repo.
- Weapons used from the folder (all CC Attribution, checked with the Sketchfab API on 2027-01-01): see `godot/weapons/CREDITS.txt`. `tools/make_weapons.py` reads FBX (package `bpy`), DAE (`pycollada`) and glTF; options per model are in `SET`.
  Not usable: Lion Dagger (NonCommercial, NoDerivs), Lineage II swords, Dark Souls claws. Not confirmed, so not used: Reforged Sword, Scrap Metal Katana, procedural sword, axe generator, soward, the two helmets;
  "Fnatasy stylized shield" is CC Attribution but says it is based on another work, so it is not used.
- Most of these models are single static meshes with 0.5-2.4 million faces and no rig: they need decimation, smaller textures and a rig before they can be used as monsters.

## Laut Selatan (owner request 2026-12-30, next after Floor 5)

- An open sea world south of the mainland, opens after the Daha (F5) main quests, already drawn (locked, "Segera hadir") on the 3D World Map (`Floors.SEA`, `hud._draw_south_sea`).
- Final boss: Nyi Roro Kidul (dignified queen, a respected figure in Javanese tradition). It gives **no Fragment**; the rewards are high-quality items or skill scrolls of rank **Mythos**
  (scroll ranks do not exist yet).

## Trading, auction, warehouse (since v1.0.181)

- `godot/scripts/desk.gd` is the only trade window (goods on the left, bag on the right, action bar at the bottom). Kotlin `world3d/EconomyDesk.kt` executes every operation
  (`buy, sell, back, put, take, gold, up, bid, buyout, post, cancel, collect`) and returns the whole new state; Godot never changes Gold or items itself there.
  Opened from an NPC dialog (reply `cmd {desk, shop}`) or from the HUD tiles; call path `main.desk_send` → `npc == "DESK"` in `NpcScripts.run`.
- Modes: SHOP (`SMITH`, `ALCHEMIST`, `MERCHANT`, `MALL`, `SELL`), STORE, AUCTION. MALL = buy from anywhere; SELL ("Dagang") = sell the bag from anywhere, 100% price in cities, 80% outside. Buy-back keeps 40 entries.
- `domain/model/AuctionHouse.kt`: a pure simulation. NPC lots come in 2-hour waves, NPC bidders outbid the player, NPC buyers visit the player's sales every 1-6 h. Tax 5%, listing fee 1/2/3% for 12/24/48 h, 10 sales at most.
  Other sellers and bidders stay NPCs until an online server exists. Diamond goods and starter gear are bound. An item must never sell for more than `value()` allows, so buying in a shop and auctioning is always a loss.
- Warehouse (`WarehouseRules`): shared by all characters of the account; 40 slots (+20 per upgrade), Gold cap 1M up to 10B. Account data: `repo.account("store")`, `repo.account("auction")`, vault Gold `bank_gold`.
- Quests: `SideQuests.MAX_ACTIVE` = 20. The quest panel shows giver, city and floor (`giverArea`, `giverCity`, `giverFloor`) and "Lapor ke" when done.

## Save points, Teleport Court, bridges, jumping (since v1.0.181)

- Login and revive use the last save point (`save_point`): the Teleport Court in settlements, the altar in fields and labyrinths. `world.spawn_at()` gives the position; standing at an altar saves and refills HP/MP.
- `monument.gd`: lathe-built `fountain`, `court`, `altar`. `town.TELE` = court position per settlement (own open space near the plaza). A new settlement needs an entry there; nothing else may stand on it (`_on_court`).
- Bridges: `[rect, y0, rise, axis, y1]`. The axis is explicit; never guess it from the aspect ratio. `fit_bridges` fits the ends to the ground. Low rise (0.9-1.2 m), only Sriwijaya uses 2.1 m for the gondolas.
- Solids carry their top height as 5th value (`[c, r, half|null, rot, top]`, `solid(x, z, r, tall)`): lower than the jump height = can be jumped over or stood on (`world.perch_at`, `player._perched`). `half` may be null (circle).

## Stairs, pier, stat points, gear comparison, bar menu (since v1.0.181)

- Outdoor stairs (owner rule): tread 30 cm, riser 15 cm, a landing of 1.2 m after at most 10 steps, flights split evenly. `town.STAIR_AT` lists the terrace stairs (point on the edge, direction down), the villa hill adds its own;
  `fit_stairs` measures them, `stair_y` gives the walking height (`world.height_at`), `_stairs` draws them. Houses keep 9 m away. Large house interior: 10 steps, landing, 10 steps.
- `world._lake_pier`: the Mirror Lake pier starts on land (shore found from the terrain) and can be walked on (`world.deck`).
- `main.derive(equipped, add)` is the one stat formula in 3D (same as `CharacterState`): session `bare` (attributes without gear), `magic`, `hp0`, `mp0`, `atkMul/defMul/hpMul/mpMul`, `statMul`, per item `atk/def/st/score/job`. It replaces `atk0`, `rA`, `pAtk`, `preview_stats`.
  INT adds magic attack for Mage (x2) and Cleric (x1), as in the 2D field (missing in 3D before). DEX = critical, AGI = dodge and run speed, LUK = drop chance now work in 3D.
- `charwin.gd`: right side of the KARAKTER window. Stat points (+, +5, SARAN, SIMPAN POIN, RESET POIN for LV x 200 Gold) and gear comparison (worn against selected, item stats and character totals), OPTIMIZE. Events `stat` {STR: n}, `statReset`.
- `ItemDef.scoreFor(character)` replaces `gearScore`: attributes are weighted by class, used by Optimize in 2D and 3D.
- Level-up inside the 3D world: when EXP is full a SYNC is requested (`_sync_t`), `_level_up` refills HP/MP.
- Bar menu `main.MENU`: 4 meals + 4 drinks (big bar), 6 items (small bar). One meal and one drink active at a time (`player.set_meal`, part of `buffs`).

## Skill tree, stance, Space Ring (since v1.0.182)

- Skill tree: `domain/model/SkillTree.kt` (rules, passives, costs) and `godot/scripts/skilltree.gd` (drawing only). Each job has 4 columns (Class 1-4) and 4 rows: two active lines (basic skill line, job skill line) and two passive lines.
  Skills go to Lv 4: damage x1 / 1.2 / 1.4 / 1.65; a single-target skill hits 1 / 1 / 3 / 5 monsters; area, effect, cooldown and MP change too. Learned scrolls can be raised as well.
- Proficiency points are derived, never stored: 1 per level to LV 100, 2 per level above, 5 per class advance (`SkillTree.earned`). Stored: `skill_tree` (levels only). Changing job clears it; RESET costs LV x 300 Gold.
  Upgrades run in the launcher (`npc = "TREE"`, pick `up` / `reset`); the session carries `tree`, and `skills[]` already hold the numbers of the current level (`n` = targets).
- Passives feed `CharacterState.passive()` into the stats, so 2D and 3D agree.
- Stance (`player.gd`): `guard` (button SIAGA), `combat_t` (8 s after attacking or being hit), `resting` (button DUDUK, faster regen). When not `armed()` the weapons go to the back: `vroid.gd` `sheath`, `_stow()`; `stowed` = riding or seated.
- Space Ring (`SpaceRings`): goods `space_ring_1..4` (kind `SPACE`, LV 100/120/145/170), capacity 2x-5x the normal bag. Items never change owner: `space_ring_items` only marks which ids are in the ring, so quests, potions and trading keep working.
  New items get their place in `CharacterRepository.settle` (every write passes through `RingStore`), mirrored by `Bridge.place_new`. Commands: `npc = "RING"` with `wear/off/in/out/store`.

## Minimize and return (since v1.0.182)

- `world3d_live.json` (slot, area, position, HP/MP) exists only while the player has not left the world; `main._save_spot` writes it every 5 s and on pause, `exitWorld` deletes it.
- `openWorld` resumes there without the login screen (`resumeWorld`); LOGIN appears only after KELUAR, for another slot, after 24 h, or after two failed resumes. The back key must be pressed twice to leave.
- Login: the hero card is `Char3dStage` (slow auto-rotation, double tap = face / full body, drag up or down while zoomed); vertical drags still reach the pager when not zoomed.

## Buildings, tents, portals, item icons, labels (since v1.0.182)

- No building may stand on a road (touching is fine): `town.off_road(p, half, rot)` moves it to the nearest free spot, `town.road_bite` measures the overlap. Every house builder must call it. Landmarks at the end of a road (palace, cathedral, colosseum) are exempt.
- `tents.gd`: `pitch` (0 ridge, 1 bell, 2 hide) and `hearth`; every vertex follows the terrain. Place them with `world.tent`. `world._seat` tilts small props to the slope and puts a stone footing under field buildings.
- `Monument.gate(root, colour, accent, ...)`: beam to the clouds (`BEAM`), wind helix, vortex. City gold/turquoise, field blue/violet, stairs violet/pink, locked red. Map shots hide nodes named Beam/Wind.
- Item pictures per type: `tools/equip_art.py` (`eq_*`), chosen by `ItemDef.iconKey()`, read in Godot with `Bridge.gear_icon(id)`. A new item type needs an entry in both.
- `player.gd` `_make_tag`: player name in white; guild name above it from session `guild` (empty until guilds exist).
- Map buildings: one thin black line and a shadow (`mapview._shade`), no double outline. Floor numbers in texts are short: "(F2)".
- Mage hat (`vroid.gd` `HAT_Y`): the brim sits on the forehead just above the ears, tilted down at the back; hair above the brim plane is tucked in by the hair shader (`helm` + `brim`). Portrait `VERSION` is 4.
- Service NPCs get map badges through `mapview.STAND` (stable, alchemist, smith, bank, auction, merchant). The TUNGGANG panel has BELI BARU, which opens the stable from anywhere.

## Service NPC posts (since v1.0.183, owner rule: the plaza must stay open for players)

- `npcs.gd` `POSTS`: every service NPC works at its own place (smith at the forge, merchant at the shop door, alchemist / bank / auction in booths near the shop, stable and pet keepers at the animal pen, guard and Class Master at the Colosseum, tavern keeper at the bar, ...).
  Only the guide and the quest boards stay on the plaza. A new role needs an entry in `POSTS`; without a matching place it falls back to the old ring around the plaza.
- `town.pads` lists the animal pens; `_ensure_paddock` builds one on a free, flat lot by a road when a settlement has none.
- After changing a town layout, check that every NPC can still be reached with `world.find_path` and that few of them stand within 28 m of the hub.

## Blocking, camera pan, sky shader (since v1.0.184)

- BERTAHAN (HUD button `block`, held, left of the jump button; the fly button takes its place on a flying mount): `player.gd` `_update_block`, `block_limit()` (share of max HP per class in `BLOCK` + 60% DEF, x DEF buffs; Knight without a shield 65%).
  Hit up to the limit = no damage. Bigger hit = guard broken: thrown back about 4.6 m, HP loss = half of (hit - limit), 2 s before blocking again. The player stands still, cannot attack, and the stick only turns him. Mage and Cleric show a magic ward.
- Camera (`cam.gd`): two fingers in the same direction = pan in the finger direction (`slide`), apart / together = zoom; the kind is decided once per gesture (`hud._two_fingers`). The pan returns when the player walks. One finger can now tilt below eye level; sitting lowers the look point.
- Sky: own shader `world.SKY_SHADER` instead of `ProceduralSkyMaterial`. Suspected cause of the black patches on the underside of rocks and trunks on the phone: `pow(0, 30)` = NaN straight down, spread by the ambient light. Not reproducible in CI, so confirm on the phone.
- Landing compares `jump_h` with 0.002, not 0: positions are 32-bit, and "airborne" could stay on for ever.

## Checkpoints, mounted combat, buffs, hidden quest, wolf and pixie (since v1.0.185)

- Labyrinths: the entrance is saved on arrival, and an altar in front of the boss room (`world.checkpoint`, `Bridge.state["cp"]` = area id) saves when the player comes within 9 m. Safe zone 6 m around it.
- Defeat outside the arena opens "Lanjutkan?" (`main._ask_revive`): rise on the spot with a `revive_scroll` (goods kind `SCROLL`, sold by the alchemist, the merchant and the Mall) or with Gold = 3x its price, or go back to the save point. No choice = save point after 30 s.
- Mounted (overrides older notes): attack, skills, block, jump and dodge work without dismounting (`player._mount_leap`: one tap = one leap, second tap = a faster second leap). `vroid._ride_act` frees the upper body while acting.
  `_end_spin` must never reset the model transform while mounted (that is the seat).
- Buffs: `player.add_buff(..., fam)`; the same family (`buff_family`: item id without its trailing digits; meals, drinks and each skill have their own) does not stack, the stronger one counts and a weaker one is refused without using the item. Different families add up.
  Tonics have levels I-III (`GoodDef.secs` = duration). The row above the potion bar folds with the arrow (`Bridge.state["buff_row"]`); tapping a buff shows its effect.
- Hidden class quest: Zarek (key `darkknight`) is shown as an ordinary wanderer without marks. `NpcScripts.wanderer` = talk about heroes and gods; only the last page carries `Reply.hint`, drawn as a faint arrow in the bottom right corner of the dialog. It opens a riddle, then quest `sp_dk1`. Do not mention him in guides or marks.
- `tools/make_wolf.py` (source `tools/models/wolf_src.glb`) builds `godot/creatures/wolf.glb`; `wolf.gd` = fur shader with shells (near only) and coats (`COATS`). Used by the monster, the mount and the pet.
- `pixie.gd`: pet FAIRY = small VRoid model with petals and dragonfly wings; `vroid.floating` is its hover pose.
- `town._apron`: stone floor behind every canal wall (the terrain grid dips up to 3 m there); part of `world.height_at`. Canal walls need it.
- Lighting: outdoor ambient light is a plain colour plus a fill light, reflections are off (`world._build_environment`). The sky radiance map gave pure black patches on rocks and trunks on the phone (Adreno). v1.0.184 did not fix that. Never go back to `AMBIENT_SOURCE_SKY`.
- Body skin covered by clothes is black in the VRoid texture; shader mode 4 discards it (it showed through the vest on SLIM women).

## Riding seat, Dark Knight name and points (since v1.0.186)

- Rider seat: `beast.gd` `RIG` / `REAL` column 4 is where the hips really are (z, + = towards the neck). The old extra offset `HIP_BACK` is gone, because the riding pose no longer moves the hips back (v1.0.185 put every rider 28 cm too far forward).
  After a change to the riding pose or a mount, render all mounts from the side: torso behind the withers, face clear of the neck, also while running.
- `CharacterState.jobName` = "Dark Knight" after awakening, otherwise the rank name. Session `rankName` carries it, `classes` the merged classes; Godot shows them through `Bridge.job_name(p, full)`.
- Proficiency points of a Dark Knight: all points x2.5 with 2 classes, x3 with 3 classes (`SkillTree.pointMul`, session `pointMul`), also for earlier levels because points are derived.

## Weapons, Black Knight, dungeons, scrolls, branch skills (since v1.0.187)

Overrides older notes on "Dark Knight" (shown name is now **Black Knight**), 3 hybrid classes, labyrinth layout and free scrolls.

- Weapon style: `godot/scripts/arms.gd` `STYLE` (from the worn weapon's icon: SWORD, RAPIER, DUAL, GREAT, AXE, MACE, HAMMER, DAGGER, WHIP, STAFF, WAND, BOW, FIST) decides hands, combo, range, period, projectile and attack icon (`atkw_*_s`);
  the class keeps body, colour, basic skill and crit. `player.cdata` is `Arms.merge(CLASSES[cls], ...)`. `vroid.hold()` creates the weapon nodes; `weapons._own` builds mace, rapier, whip, orb, tome, quiver. `vroid.show_arms` = display pose (character window, portraits). Portrait `VERSION` is 5.
- Two hands: `Hands` in `ClassGear.kt`, mirrored by `main.left_block` / `best_hands`. A greatsword (`twoHanded()`) locks the off-hand slot. Swordsmen (and hybrids with Swordsman) may hold a second one-handed sword in the SHIELD slot; it counts half. New gear base `greatsword`.
- Black Knight: 2 classes only (`SecretClass.MAX_CLASSES`), EXP to level up x2 (`CharacterState.expMul`), points x2.5, duel bonus (`SecretClass.duel`: +0.3% per level above 30, up to 51%, half as resistance) as buff "Duel" while exactly one enemy is within 14 m.
  Old saves with 3 classes use the first 2 and may choose again once for free at Zarek (`hybridRepick`). Label: `hybridLabel` "Hybrid Archmage + Knight".
- Labyrinths: `godot/scripts/labyrinth.gd`. Fixed maze per labyrinth without loops, 9 posts on the main path (level rises from the lowest of the floor to the highest), 3 side posts, 2 mini bosses (drawn per visit) at posts 5 and 9, boss hall behind a great door at the very end.
  One visit = `Bridge.state["dun"]` {a, seed, dead, keys, open, done}; entering through a gate starts a new visit, resuming keeps it. No respawn (`stats.sid`). Mini bosses give the 2 Boss Keys (party leader keeps them), the door asks before using them, the exit portal opens after the final boss.
  AUTO clears all posts, stops at the door and asks. Changing `SEED` or the layout needs a new map bake.
- Skill scrolls: `ScrollTier` EARTH, SKY, STAR, HEAVEN (Gold) and GOD (Diamonds only), `ScrollPath` = who may learn (SWORD = Swordsman and Knight, GUARD, THIEF, ARCHER, MAGE, CLERIC, DEMON = Black Knight). Already learned scrolls stay usable. `fx` = choreography in `skillfx.gd`. Shop in the Class Master dialog with filter chips (`Reply.chips`, `hud.set_chips`).
- Branch skills: 3 per `ClassBranch` (rank 2-4, `ScrollSkill.branch`), fifth row of the skill tree. Summoner: `JobEffect.SUMMON` -> `main.summon_spirit` (Fire Spirit, Stone Golem, Phoenix, 40 s, `pet.gd` with `life`).
  Locked skills show the steps to the next class and a button to the class master (`tree.tabs[].up`).
- Gather and find quests: `main._collect_step` walks from spot to spot, takes the items and then walks to the quest giver; also used by AUTO. Touching the stick cancels it.
- Equipment slots (`EquipSlot`): HEAD, PAULDRON, ARMOR, GLOVES, BOOTS, WINGS (locked until God Tier, no items yet), WEAPON, SHIELD, ACCESSORY (necklace), EARRING, RING, RING2 (a place only: its items have slot RING).
  Old accessories are split by `iconKey` in `ItemCatalog.all`; saved gear carries `SLOTS_MARK`. Names and pictures of helmets, pauldrons and gloves follow the wearer's class (`nameFor`, `iconFor`; Godot `Bridge.slot_name`, `slot_icon`).
  A `gear_look` with key `hands` = the player: pauldrons and gloves need their own item; NPCs without it get them with the armour.
- `hud._draw_doll` = character with 12 slots, used by the character window and by the left side of the bag. Visibility = eye icon on the slot (`EYES`, cape on the armour slot).
- The area map always names the player's own class master (`mapview.gd`, id `master_<class>`). Its NPC button (`npc_names`, area map only, owner rule) shows the names of all NPCs with a quest mark and hides the building names.
- `desk.gd` confirmation buttons have their own touch list `_hits["A"]` (the list "M" is cleared whenever the window redraws, so SELL did nothing before).
  Results are shown by the window itself (`desk.note`), because HUD toasts are hidden behind it. `desk.send` queues one action while the launcher is busy, ignores double taps and recovers after a timeout (`failed`).
  Warehouse multi-select works both ways (`marks` = bag, `lmarks` = warehouse; op `take` with `items`). Owned gear in a shop shows USE. Starter gear (`ClassStarter.ids`) has no sell price, because it is given again for free.

## Item names, realistic weapons, item card, clothes (since v1.0.188)

- Names: `GearNames` (`Character.kt`) gives all 520 tiered items their own name: first word by tier and quality (26 words: Watu ... Naga ... Nirwana), last word shifted per item type, e.g. "Legendary Nagapuspa Sword".
  Ids are unchanged. Kinds of tiered gear are guessed from the id only (`ItemDef.key()`), never from the name. Description = type, lore of the first word, material. Classic items have hand-made names with the same ids.
- The first word also decides the look: `weapons.gd` `NAMED` (same order as `GearNames.FIRST`; keep both in sync), `name_index(id)` 0-25. Weapon shape = `FORMS[node][index % size]`, colour = `NAMED`.
  Armour: `Armor.tone_of` = "RARITY#THEME#MOTIF" (colour and one of 7 engravings in the shader), `Armor.helm_of` = helmet model for Swordsman and Knight.
- Realistic weapons `godot/weapons/R_*` are made by `tools/make_weapons.py` (sources and licences in `CREDITS.txt`; CC BY names are also shown in the 3D settings panel): length 1 along +Y, grip at the origin, `_a` = colour + metal in alpha, `_n` = normal + roughness in blue.
  The `.import` files are committed (VRAM compression). `REAL_SHADER` tints only the metal. Keris blades are built in `_own`.
- Grip: `DEF` and `SET` hold the grip just below the guard. A greatsword slides in the hand (`vroid._retarget`): right hand below the guard when calm, low on the handle when both hands swing.
- `thumbs.gd`: item pictures are rendered from the real 3D model (weapon, shield, helmet, armour, ...), once per item; `hud.gear_tex(g)` falls back to the 2D icon, `gear_tint(g)` colours that icon.
- Bag: OPTIMIZE button; `charwin.item_card` = description, item stats, and for items that are not worn the difference to the worn item plus the change of the character. Session `gear[].desc`.
- Status window: radar chart of the six attributes (`charwin._radar`; blue = base, gold = with gear, green = with unsaved points) and a power value (`power`).
- Basic clothes: `outfit.gd`, `TopStyle` / `BottomStyle` / `bottomColor` in `AvatarLook` (pref `clothes`, look keys `top`, `bottom`, `bottomCol`), editor tab PAKAIAN. Skirts and dresses for women only. Garments are cut from the body skin mesh;
  the edge is computed per pixel from the rest position. Skirts get the leg capsules each frame (`Outfit.legs`) so legs do not poke through, and always have leggings under them.
- Portrait `VERSION` is 6.

## Tier colours, helmets, Zarek (since v1.0.189)

- Owner rule: gear is coloured by its tier (Common grey, Rare blue, Epic silver with purple only as accent (since v1.0.191; frames and names stay purple), Legendary gold, Myth red, God white with gold), the same as the bag frames. `weapons.theme_of` returns `T_<RARITY>`, `Armor.METAL`, `charview.tier_hat` (mage hat).
  The item name only decides the weapon shape and the armour engraving (overrides the v1.0.188 notes on `NAMED` colours). Only a future custom dye chosen by the player may differ: `tone_of` keeps an empty colour field for it.
- Hair is hidden while a closed helmet is worn (`vroid._show_hair`), also cat ears; the short hairline of the head mesh stays. Tiara and mage hat keep the hair. `vroid.plain(false)` respects hidden parts (the editor showed the helmet over the hair before).
- `npcs.gd` `FIXED`: NPCs with a fixed place. Zarek stands on the pier of Hujung Galuh; before that his place was random, far in the north of the city.
- Portrait `VERSION` is 8 (since v1.0.191).

## Armour by weight, relaxed stance (since v1.0.189)

- `godot/scripts/plates.gd` builds body armour, pauldrons, gloves and boots by weight (replaces the shells cut from the body in `armor.gd`, which now only makes helmets and assembles the parts):
  LIGHT (leather: laced vest, studded + bandolier, long coat, fur collar), MEDIUM (mail + disc, scale, lamellar), HEAVY (plate, gothic fluted, bands, Surya emblem; with gorget, faulds, tassets, elbow and knee cops, thigh plates, sabatons), ROBE (tabards).
  `weight_of(slot, id, icon, cls)`: body armour from its icon (`eq_leather/coat`, `eq_chain`, `eq_plate`, `eq_robe`); other parts by class, then tier (T1 light, T2 medium, T3+ heavy). `variant_of` = item name index or hash.
- Shapes come from a radius profile of the body (`Build.prof`), so they fit every body type. One part = one skinned mesh in rest space; surfaces are split by material key (meta `mk`: M plate, T trim, L leather, N brown leather, U studded, R mail, S scale, K lamellar, C cloth, F fur, G gem). NPCs use `lod` 0.6.
  The edge distance is in COLOR.r (signed for `plates.gd`, `signed_edge` false for helmets); the shader discards below 0, so cut lines are clean.
- `vroid._tuck_in`: trouser ends are pulled into the boots (`Plates.tuck`; the original mesh stays in meta `full`). The cape is pushed out by `push`.
- Flags: `godot/scripts/flags.gd` (`put(world, p, rot, colour, h, kind, emblem)`, kind 0 pole flag, 1 hanging banner, 2 umbul-umbul; `hang` = cloth only, used on ship masts). The cloth waves in the vertex shader; city emblems are SDFs (`EMBLEM` by area id).
  `town.banner`, `Nusa.umbul` and `world._hub_flags` all use it. Do not use the KayKit `flag_*` models again.
- Standing (`Idle`, `Idle_B`, `Unarmed_Idle`): `vroid._hang_goal` lets the arms hang beside the body, palms towards the thighs; `_arm_out` keeps them off thick armour.

## Sculpted monsters, living mounts, skill levels, Dark Requiem (since v1.0.190)

- Monsters: `tools/make_mobs.py` (+ `tools/mobs_f1.py` for Floor 1 and the horses, `tools/sculpt.py` for surface detail) builds SDF bodies, decimates them, unwraps with xatlas and bakes `<name>_a.webp` (colour + AO) and
  `_n.webp` (normal + roughness in blue) from the SDF. Needs `xatlas trimesh fast_simplification scikit-image scipy`. `make_mobs.py <out> [names]`; `make_mobs.py godot/creatures horse pony unicorn pegasus fox` writes `r_*`.
  The `.webp.import` files are committed (VRAM compression). Every monster goes through `mob_rig.gd` (fur shells, slime, wing shaders); only the humanoid bosses (`boss_rig.gd`), the wolf and the dark elves differ. Do not build monsters from primitive meshes again.
- Mount and pet motion is in `beast.gd` `_pose`: walk = tail straight back swinging sideways, run and flight = tail wave up and down, wings dip with the steps, neck stretched forward except when walking calmly, `_aim_tail` straightens curled tails (dragon, wyvern).
- Auto-walk: `world.find_path` keeps away from water and walls (`NAV_TIGHT`), `in_water` includes the trench behind the canal lip, `_nav_exits` leaves small isolated pockets, `player._nav_unstick` / `_rescue` free a stuck player.
  After changing a town or field layout, simulate `walk_to` to all gates and doors with `--fixed-fps 60` and count failures; only goals that are themselves on a rock or in a pond may fail.
- Gear tiers 7-9 (`GearTiers`: LV 90, 115, 145; names 26-43 in `GearNames.FIRST` and `weapons.gd` `NAMED` / `TIER_AT`, keep in sync). Prices rise x2.2 per tier above 6. Cities of Floors 4-6 sell them.
- Auction: `AuctionHouse.lots(now, level)` adds lots near the player's level (band of 10 levels), whatever floor he is on.
- Skill level (1-4) changes the choreography: `skillfx.play` runs the basic one (`_choreo`) and `skilldance.gd` adds an encore per style (BLADE, MAGIC, BOW, SHADOW), ghosts of the body (`ghost`), and larger effects (`grow`). The encore takes its share of the damage from the
  same total (`SHARE`), so all `hit(n)` parts of a skill must still add up to 1. A new skill only needs its entry in `_choreo`.
- Dark Requiem (`BLACK_ROSE`, `skilldance.requiem`): dance, sword raised straight up (`vroid.lift`) under lightning, slam with `fissure` (cracked ground shader), `slabs`, ring of bolts.

- Boss skills: `godot/scripts/mobfx.gd` (one node for all monsters, own timers). `KIT` = element and three moves per monster kind; mini bosses use the first, field and floor bosses two, the third when enraged or from phase 2, final bosses also `ULT` in the last phase.
  Moves: SLAM, LEAP, CHARGE, CLEAVE, SPIN, VOLLEY, RAIN, NOVA (safe next to the boss), ERUPT, BREATH, ULT. `zone()` draws the warning (circle, ring, cone, line) and strikes player and party; AUTO reads `danger_dir`.
  `monster.cast_id` cancels all pending parts of a skill; a stun interrupts every boss except final bosses. Body motion per move in `monster._cast_pose` (works for every rig). A new monster kind needs a `KIT` entry.
- Labyrinth difficulty (`main.DIFF`, same numbers as the 2D `DungeonDifficulty`) is asked at the portal (`_ask_difficulty`; AUTO takes the last choice), scales monsters in `_dungeon_scale`, and is kept with the running clock in `Bridge.state["dun"]` (`d`, `t`).
- Hall of Fame: file `hall_of_fame.json` of the launcher (shared by all characters), `repo.hall()` / `recordHall`, session `hall`, event `hall`; {area: {first, EASY: [runs by time], ...}}. HUD panel `hall` (world and floor tabs). First conquest and records are announced with `hud.notice_big`.
  Real results only, no invented names. Labyrinth portals: red with a wild vortex until first conquered, white afterwards, locked = grey.
- Death (`main.death_loss`): 0 below LV 10, 2% of the level's EXP at LV 10 rising to 5% at LV 200, times the difficulty factor in labyrinths, half if he died within the last 10 minutes; never loses a level. Revive Scroll 0, Gold half, save point full. Event `expLoss`.

## Workshop, private shop, sound, world events (since v1.0.191)

- Rules: `domain/model/Workshop.kt` (`Forge`, `Crafting`, `Cooking`, `Stall`, `WorkSkill`), pure and without storage. Service: `world3d/WorkDesk.kt` (`npc = "WORK"`, ops `enhance, melt, craft, stone, cook, put, take, visit, name`),
  same pattern as `EconomyDesk`: one action in, the whole new state out (`Reply.work`). Window: `godot/scripts/workshop.gd` extends `desk.gd` (panel id `work`; `hud.window()` = the open desk or workshop, `hud.open_work(mode)`), modes ENHANCE, MELT, CRAFT, COOK, STALL.
- Enhancement: pref `enhance` id -> 1..10. `ItemDef.plus(level)` raises the numbers; `gearSum`, `scoreFor` and the session `gear[]` (`plus`, already raised values, name with "+n") use it, so 2D and 3D agree.
  Enhanced gear can be sold, stored, auctioned and displayed (owner rule 2027-01-02: quality gear sells for very high prices). Outside the bag its id carries the level (`Forge.tag` "id+8"; `baseOf`, `levelOf`); `repo.takeGear` returns that id and clears the level, `repo.giveGear` restores it.
  Prices: `Forge.market` (item value + 76% of the average enhancing cost `invest`), vendors pay half (`Forge.sell`). 130% of the market price must stay below shop price + cost, otherwise buy-enhance-sell prints Gold. Myth and God gear can be auctioned only when enhanced. Quick selection by quality skips enhanced gear. Starter gear cannot be enhanced. To +7 a failure only costs the price; from +8 on 1-3 stones are needed: ruby +14% each, a failure drops one level; opal +9% each, the level stays.
  Forge Points come from melting (rank squared x quality; 70% of the spent points come back).
- Glow from +8 (owner rules 2027-01-01): `godot/scripts/aura.gd`. Swords, daggers and axes glow along the whole sharp edge (`_edges` finds it from the mesh outline, `_ribbon` draws a camera-facing strip), not at the tip. Staffs, maces and bows glow at the tip, orbs, tomes and shields in the centre.
  The holding hand always has a clearly visible glow. Colours: +8 bluish white, +9 white to orange, +10 red; each level is brighter and larger (`POWER`). A new single-edged or curved weapon form may need a case in `_edges`.
- Materials: `BagItems.monsterMaterial` lists several drops per monster (session `mats` = arrays); bosses drop more and can drop ruby/opal (`main.on_kill`). Gather nodes give a bonus by floor (`npcs.BONUS_ORE`). Ingredients are sold by the merchant. Pictures: `tools/goods_art.py` (`item_<id>`); a new good needs an entry there.
- Meals are goods of kind `FOOD` (`food_*`, `drink_*`): one food and one drink buff at a time, shared with the bar menu (`player.buff_family`). Cooking: villa kitchen, or the MASAK button while sitting in a safe zone.
- Private shop: `godot/scripts/stall.gd`. Sit down in a safe zone, button TOKOKU, put goods on display (12 places, price up to 130% of `AuctionHouse.value`), BUKA TOKO. Visitors are NPCs, one at a time; `WorkDesk.visit` decides the purchase (at most one per 8 s). Standing up closes it, the goods stay stored in the pref `stall`.
- Sound: `godot/scripts/sound.gd` (`Snd`), static functions that do nothing when the node is missing: `play`, `any`, `elem` (explosion by element), `tint` (element guessed from a colour), `voice`, `mob`. Music per area `BGM`, ambience `AMB`, boss music while an engaged boss is within 42 m.
  The effect primitives of `skillfx.gd` play their own sound (`loud`), `mobfx.gd` is silent there and uses `impact`. Settings: Musik, Efek suara, Suara karakter.
- Audio files in `godot/audio` are committed; sources and licences in `CREDITS.txt`. `tools/make_music.py` composes and renders the music (FluidSynth + FluidR3 GM), `tools/make_sfx.py` makes effects, ambience, roars (Freedoom, BSD) and voices (Kokoro TTS, Apache 2.0, reshaped with pyworld).
  A new monster kind needs an entry in `Snd.FAMILY`, a new area in `BGM`/`AMB`.
- World events: `godot/scripts/rift.gd`. Three dimension rifts per day (owner rule 2027-01-02; `Bridge.state["rifts"]`, change at local midnight, `rift.day()`), one near the player's level; portal colour by level band (`BANDS`: green, blue, violet, orange, red, gold). The portal stands in a field as gate `RIFT`.
  Inside: area id `RIFT`, built from a random field (`Areas.AREAS` is a static var for this reason, `Floors.extra`), own seed, sky and monsters; 3 seal guardians, then the world boss. One reward per rift. No save point, minimizing puts the player back outside.
  Death inside: Revive Scroll 10% EXP, Gold 30%, back to the save point = one level down (`repo.loseLevel`, never below LV 10; `peak_level` keeps stat points from being given twice).

- Every HUD menu tile needs its id in `main.on_button`; the smoke test (`_smoke_menu`) presses them all (HALL and FRAGMENT were not connected in v1.0.190).

## Realistic character models (since v1.0.192)

- Owner rules (2027-01-02): one complete model per class and sex (own head, hair and body); never a male head on a female body or the other way round; face and body have the same skin colour;
  male and female models must be equally detailed (sculptures of about 1 million faces, no simple or stiff ones).
- Looks only, no stats. `Costume.LIST` (`costume.gd`) gives name, `sex`, job and author. `Costume.pick(choice, cls, sex, hybrid)` = the player's choice (`Bridge.state["model"]` {id}, "" = anime) or the first model of the job; the realistic model is the default.
  `vroid._wear` refuses a model of the other sex. Button MODEL under the character window doll switches between them and the anime model. Look editor settings only show on the anime model. Worn armour is not visible on a realistic model; weapons and shields are.
- Files: `godot/costumes/` (licences in `CREDITS.txt`, names also in the 3D settings panel). Pipeline: `tools/costume_decimate.py` (1 M faces to 40 k, needs `bpy`; Snapshapy models need yaw -90), then `tools/make_costumes.py` with hand-set joints per sculpture
  (`CFG`, measured on front/side pictures with a 0.1 grid). It removes weapons (`prop`, `cut`, loose scraps), makes the skin weights (`pin` = stiff parts, `ribbon` = loose cloth, `not_arm` = skirt touching the sleeves), lifts very dark textures (`lift`) and matches the face colour (`match_skin`).
  The sculpture's own pose is the bind pose. `costume.gd` `put` moves the joints of the VRoid skeleton there, and the VRoid meshes are hidden with `layers = 0`.
  A new model = one `CFG` entry + one line in `Costume.LIST` + the two `.webp.import` files (copy an existing one, compress/mode 2) + credits.
- Every job has a model for both sexes. Extra choices for men: Knight 2, Swordsman 3, Assassin 2 (the first entry of a job in `LIST` is the default).
- `feet` = shoes below a closed robe (`cloth` radius 0), `sleeve` = wide sleeves hang from the upper arm, `tone` = skin colour factor, `blue` = repaints grey and blue patches on a white cape. Thin cloth gets the same weights on both sides, and the shader culls back faces, otherwise the lining shows through.
- Not usable although tagged CC Attribution, because they show characters of other games or series: anime-swordswoman and anime-dark-lady (Honkai), cyberpunk-gunslinger (Devil May Cry), scarlet-armored-knight (Fairy Tail), Blue-Haired Qilin Archer (Genshin), black-ponytail-priestess (unclear).

## Hidden Classes, crafted quality, prices (since v1.0.192)

Overrides all older notes on "Dark Knight" / "Black Knight", `SecretClass`, `hybrid`, and the older price formulas.

- Owner spec (his file "Hidden Class.md"): one Hidden Class per character for life (Floors 1-7); further branches only in the Ancient World (God Tier, `HiddenClass.transcend`, not built).
  Source of truth: `domain/model/HiddenClass.kt` (six classes: ABYSSAL, AEGIS, CHRONO, NIGHTFALL, WEAVER, VALKYRIE; Valkyrie is shown as "Einherjar Ascendant" for men). Session key `hc`; there is no separate JSON database on purpose.
- Keepers (ordinary townspeople without marks, texts in `world3d/HiddenTales.kt`): Zarek FORTRESS, Seraphina TOWN, Vaelen PORT, Kuroe SYLVARIA (LV 30), Aldric DAHA (LV 75), Freya SARANJANA (LV 150); fixed places in `npcs.gd` `FIXED`.
  Flow: small talk, faint arrow, riddle, three quests (`sp_dk/ae/ch/ni/we/va` 1-3), oath, confirmation. If the base class is not in `pair`: keep stats or "reset and align" (free, once). After the choice the other keepers only tell stories.
- The base class stays. Hidden Class adds 4 skills (`ScrollSkill.hidden`, LV 30/30/60/90), one trait, +3 to all attributes, ATK/DEF x1.1, level-up EXP x1.5, proficiency points x1.5, and limits body armour (`HiddenClass.armor`).
  Skills and trait work ONLY while the signature weapon is held: `Hidden.sig_on/locked` in `hidden.gd`, dimmed icon with a lock in the HUD; base-class weapons stay usable.
- Signature weapons: ids `sig_<class>_<tier 3..9>`, bound (`ItemDef.bound`: no sale, auction, warehouse, discard, melt), enhanceable, raised to the next tier by the keeper (`repo.evolveSignature`). Meshes are built in `sigarms.gd`; styles `SIG_*` in `arms.gd`.
  The game has no sky reflections, so `sigarms.METAL` computes its own metal shine.
- `hidden.gd`: mechanics and choreography of all skills (shield with reflection, time stasis, rewind, gravity wells, portals, Astral Guardian, armour break, piercing). A new hidden skill = entry in `Skills.kt` + `cast()` there + `HIDDEN` in `tools/make_skill_art.py`.
- Old saves (`secret_stage` 3) become Abyssal Sovereign once (`repo.migrateHidden`).
- Crafted gear (owner rule 2027-01-02): every forged item has a quality (1 Tempaan +12%, 2 Tempaan Halus +20%, 3 Mahakarya +32%), stored with the enhance level in one code (`Forge.code` = level + 20 x quality; `c.codeOf(id)`, while `c.plusOf(id)` is only the level). Ids outside the bag carry the code ("id+48").
- Prices (owner rule): plain gear sells below the shop price (a quarter); enhanced or crafted gear always sells above it, to vendors too: `Forge.market` = shop price x quality (125/160/220%) + 60% of the average enhancing cost.
  Players may ask up to `Forge.ceiling` (95% of that cost). Keep both below shop price + cost, and keep gear lots of NPC sellers in the auction near the shop price, otherwise buy-enhance-sell prints Gold.

## Colosseum duels, world map, account screens (since v1.0.193)

- Horse heads: `tools/mobs_f1.py` `_horse_head` is its own fine-grid skin; `HEAD_K` holds the proportions. Owner rule: short, realistic heads (the long ones were rejected). Rebuild with `make_mobs.py godot/creatures horse pony unicorn pegasus`.
- World map: `tools/make_world_map.py <land-10m.json>` (npm `world-atlas`, Natural Earth, public domain) draws `godot/maps/world.webp` and the key `world` in `maps.json` on the old coastline of Sundaland.
  Floors 1, 2, 3 and 5 are in Java, Floor 4 in Sumatra, the South Sea below Java, the Floor 7 tower in Borneo with Saranjana to its south-east. `make_maps.py` no longer draws the world map; it only keeps that key.
- Account and creation screens: `SaoAccountScreen.kt`, `SaoCharacterCreator.kt` (class list left, realistic 3D model centre, data right; background `login_hall.webp`). Frames from `bake.gd`: `<class>_<m|f>_<i>.webp` and `_head.webp`.
  `OwnHead` / `OwnHeadBadge` use the player's own portrait, otherwise the class face; there is no 2D chibi face any more. Portrait `VERSION` is 10 (Kotlin and `portrait.gd`).
- `colosseum.gd` = Roman Colosseum mesh in the cities. Duels (`duel.gd`, panel `duel`, opened by the Colosseum guard or the EVENT panel): solo, 4 vs 4, daily cup (32), monthly cup (64, champion title), 10 vs 10 war.
  Arena `gelanggang.gd`; war map `warland.gd` (3 lanes, towers with a faint range ring, core opens after one lane is cleared); all opponents and allies are `fighter.gd` (extends `monster.gd`). Opponents are NPCs until an online server exists. Leaving a cup match counts as a loss.
- Rock shader in `surf.gd` has no `pow()` any more (suspected remaining cause of black patches on rocks on Adreno; confirm on the phone).

## Exchangeable heads, races, 3D session per slot (since v1.0.194)

Overrides the v1.0.192 notes "Look editor settings only show on the anime model" and "one complete model ... with own head".

- `godot/scripts/heads.gd` + `godot/costumes/heads/`: faces (`face_*`), hair (`hair_*`), ear and beard cut from our own sculptures and refitted to one head shape (tools in `tools/heads/`, run order: `mkbase`, `mkhair`, `export`, `trim`; they read the decimated sources).
  Choices live in `AvatarLook.real` (pref `real_look`, look key `real`): `h=<hair>;f=<face>;e=<ELF|HUMAN>;c=<letters>` with h hair colour, s skin, e eye colour, w face shape, y eye shape, x expression. Empty = the model's own head and colours.
- A `.cos` file has the parts `body`, `head`, `collar` (stays when the head is replaced) and `locks` (strands on the body, hidden when it is replaced). Vertex colours: sway, skin, hair, ear. The body skin colour always follows the face.
- Colours go to shaders only as `source_color` uniforms: the test renderer (GL compatibility) works in sRGB, the phone (Vulkan) in linear. A shadow-casting light or glow washes models out in test pictures.
- Races (owner rule): ELF and DEMON pointed ears (mage also human ears), DEMON greyish skin, one fang and face marks, BEASTKIN tiger ears, eyes and stripes, DWARF only for Knights (`durn`, `dwarfm`, `dwarff`), ANGEL no longer selectable (`Race.allowedFor`; old saves may change once for free).
- `Costume.LIST`: `rose` is the default female Swordsman (the older `swordf` was too stiff).
- 3D editor (`creator.gd`): tabs RAMBUT, WAJAH, WARNA, RAS for realistic models; the anime tabs stay for the anime model. `SAO_TAB` opens a tab for test pictures.
- The 3D world belongs to one slot: the session carries `slot`, results are written to `world3d_pending_<slot>.jsonl`, switching the character stops a running 3D process, and a session of another slot is refused. Never read "the active slot" when 3D results arrive.
- Display pose (`vroid.show_arms`): heavy swords, hammers and axes rest on the right shoulder (`_carry`), polearms stand upright. A weapon form whose origin is at the guard needs an entry in `SIG_LOW`.
- Baked account pictures also exist per race (`<class>_<m|f>_<race>_<even angle>.webp`). `VERSION` is 11.
- Stored for the South Sea Palace (owner's Drive, both by Yuta1122, CC Attribution): Nyi Roro Kidul and a chariot.

## Small base app, downloaded world, first run (since v1.0.195)

- The APK holds only the launcher, the Godot engine, `world.json` and the class faces (about 77 MB instead of 501 MB). The 3D world (about 300 MB) is downloaded by the app (`update/WorldPack.kt`, screen `ui/world/SaoWorldPackScreen.kt`, shown before the account screen while packs are missing).
- Packs: `tools/stage_godot.py` -> `world-stage/`, then `tools/make_world_packs.py <godot> world-out <char3d>` writes `<group>-<sha16>.pck.gz` (and `char3d.zip.gz`) plus `app/godot-assets/world.json`. A pack is named after its content, so after an update only changed packs are downloaded.
  They live in the fixed release `world-data` (never "latest"); `build-apk.yml` uploads new packs before the app release. Never delete packs of versions that are still in use.
- Godot import is deterministic. New textures need their `.import` file committed (`git add -f`), otherwise they are imported without VRAM compression.
- Start: `Sao3DActivity.getCommandLine` = `--main-pack core.pck -- --packs=<list>`; `godot/scripts/packs.gd` (first autoload, no preloads) mounts the rest. Packs must be inside `filesDir` (Godot refuses other folders). CI runs the smoke test from the packs.
- `World3dLink.bootStart/bootOk`: two starts in a row that never show the world switch to OpenGL (compatibility mode) until the next app update.
- Never test an Android plugin with `plugin.has_method(...)`: it is always false for `JNISingleton`. Until v1.0.195 this silently disabled `saveSpot`, so the last position was never stored, resume without login did not work, and the failed-start counter never went back to 0.
- `emu/real` branch: emulator test with the latest released APK and the real in-app download (`SAO_REAL=1`).
- Debug build runs R8 (`app/proguard-slim.pro`) only to drop unused Compose classes; native libraries are compressed. Keep both: they make the first download small and do not change between versions.
- New installs start from zero: `allowBackup=false`, welcome screen (`ui/home/SaoWelcome.kt`: language, name, gestures), SAO apps as home icons, no gesture reminder. GM power needs `GmGate.owner`, set once on phones that had the character "Darkrotto" before v1.0.195.
- System -> Laporan Masalah (`core/system/ProblemReport.kt`): phone, version, exit reasons, last error, 3D log; shared by the user.
- Emulator test like a new user: push to `emu/test` (`emu.yml`, `tools/emu_test.py`) after a green `check.yml` run; it uses that run's artifact `base-app`. Pictures arrive in the branches `ci-emu-a30` / `ci-emu-a31`. Needs API 31 with `-gpu host` and software Mesa; Vulkan does not work there.

## Next stages (owner request 2027-01-02)

1. Mystic city Saranjana (`kota_saranjana.gd`), then the mystic South Sea Palace (Istana Laut Selatan, Nyi Roro Kidul).
2. Last of all Floor 7: a wide Borneo mainland with several cities and open world. A mountain in the centre gives access to the floating city Nirwana. From there a tower of 100 levels (mix of Aincrad, pagoda and Borobudur) is the God Tier trial: 100 boss monsters, solo or group.
   Group = normal drops; solo = very abundant drops and bonus stats for God Tier.

## Last released

- v1.0.195 (2027-01-02): **Small base app, 3D world downloaded in packs, welcome screen, problem report, OpenGL fallback, account list fixed after a crash.** See the section above.

- v1.0.194 (2027-01-02): **Hair, face and colour choices on realistic models, visible races with dwarves, new female Swordsman, heavy swords carried on the shoulder, each character opens its own 3D world.** See the section above.

- v1.0.193 (2027-01-02): **Shorter realistic horse heads, world map on the old Nusantara coastline, Roman Colosseum with duels, tournaments and a 10 vs 10 war, new account and character creation screens, realistic face on the home HUD.** See the section above.

- v1.0.192 (2027-01-02): **15 realistic character models for both sexes, six Hidden Classes with signature weapons (Black Knight becomes Abyssal Sovereign), crafted quality, enhanced and crafted gear sells above the shop price.** See the sections above.

- v1.0.191 (2027-01-02): **Enhancement to +10 with glowing blades, forging and cooking, private shop, music, effects, voices and roars, three dimension rifts per day, enhanced gear can be sold, Epic gear in silver, HALL and FRAGMENT open.** See the section above.

- v1.0.190 (2027-01-01): **Sculpted monsters, living mounts and pets, safer auto-walk, gear up to LV 155 and level-matched auctions, skill dances by level, Dark Requiem finale, boss skills, labyrinth difficulty with Hall of Fame and red portals, EXP penalty on death.** See the section above.

- v1.0.189 (2027-01-01): **Armour models by weight (14 body armours), gear coloured by tier, hair hidden under helmets, relaxed arms when standing, waving flags with city emblems, Zarek at a fixed place on the pier.** See the sections above.

- v1.0.188 (2027-01-01): **Own names and models for all tiered items, realistic weapons (also from the owner's Drive), 3D item pictures, item card with comparison, OPTIMIZE in the bag, radar chart, selectable clothes, 2x EXP text for Black Knight.** See the section above.

- v1.0.187 (2027-01-01): **Models hold the worn weapon, dual swords and greatswords, Black Knight with 2 classes, dungeon-style labyrinths with keys and a boss door, tiered class scrolls, branch skills with summons, automatic gathering, trade window fixed and reworked, twelve equipment slots with eye toggles, character beside the bag, NPC button on the area map.** See the section above.

- v1.0.186 (2027-01-01): **Rider sits behind the withers, Dark Knight shown as class, 2.5-3x proficiency points for Dark Knight.** See the section above.

- v1.0.185 (2026-12-31): **Labyrinth checkpoints and Revive Scroll, combat on mounts, buff row and stacking rules, hidden quest arrow, realistic wolf and pixie, closed canal gaps, Sunda Land, new outdoor lighting.** See the section above.

- v1.0.184 (2026-12-31): **Block button for every class, two-finger camera pan, face visible while sitting, black patches on rocks, stuck landing.** See the section above.

- v1.0.183 (2026-12-31): **Service NPCs at their own places, animal pens everywhere, mage hat sits on the head.** See the section above.

- v1.0.182 (2026-12-31): **Skill tree with proficiency points and passives, sit / ready stance with weapons on the back, Space Ring, resume after minimize, type icons, tents, portals, buildings off the roads, name label, thin map outlines.** See the sections above.

- v1.0.181 (2026-12-31): **Trade window with buy and sell, auction house, account warehouse, Teleport Courts, save-point login and revive, new fountains, level bridges, jumpable obstacles, quest limit 20, gentle stairs with landings, stat points and gear comparison in 3D, bar menu.** See the sections above.

- v1.0.180 (2026-12-30): **Illustrated zoomable maps, new floor order (F4 + F5 together), Floor Keys, Saranjana, rulers' palaces, gate guards and patrols.** See the sections above.

- v1.0.179 (2026-12-30): **Floor 6 Daha in 3D.** See the section above.

- v1.0.178 (2026-12-30): **Floor 5 Tambora in 3D, Nusantara buildings, volcano and lava, South Sea teaser on the World Map, 12 villages on Floors 2-5, mount and pet shortcuts, Pegasus fix.** See the sections above.

- v1.0.177 (2026-12-30): **Cities renamed after ancient cities of Java and Nusantara.** See the table above.

- v1.0.176 (2026-12-30): **Floor 4 Tidewater in 3D, gondolas, 7 Fragments.** See the section above.


- v1.0.175 (2026-12-30): **Bag of 60 slots with a price list for upgrades; full bag asks to take or ignore instead of selling.**

- v1.0.174 (2026-12-30): **Direct login to 3D, limited bag, Floor 2 and Floor 3 in 3D.** See the section above.

- v1.0.173 (2026-12-30): **Collisions and path finding, AUTO mode, skill choreography for every job, larger HUD, crowded camps, body shapes and beards.** See the section above.

- v1.0.172 (2026-12-30): **Realistic environment and buildings.** See the section above.

- v1.0.171 (2026-12-29): **NPC talk fully in 3D, quest marks, monster bosses, new weapons, skill groups, summon.** See the section above. Mini bosses are 3.3-4.2 m, final bosses 5.6-6.6 m, with armour, weapons and own colours (`boss_rig.gd`, meshes in `godot/monsters` + `CREDITS.txt`).

- v1.0.170 (2026-12-29): **Face zoom, flight pose, in-field skill change, face in the 3D HUD.**
  - `cam.gd`: `MIN_DIST` 0.5; below 5 m the look point moves to the player's face (`head_y` from `player.face_height()`), also while riding.
  - `beast.gd` in the air: front legs folded to the chest, hind legs back; `_cruise` stretches the neck forward when moving, hovering raises the head. `_rot_neck` applies pitch in body space so models with a turned rest pose nod correctly.
  - HUD: empty skill slot tapped or a filled one held 0.55 s opens `_slot_pick` (play continues outside the panel). `assign_slot` keeps the slot cooldown, so swapping does not reset it.
  - HUD portrait uses `head.webp` (`load_face`, `_draw_face`, reloaded after each portrait bake); class letter only until it exists.
- v1.0.169 (2026-12-29): **Status window with a full-height 3D character, new HUD face, 3D editor everywhere.**
  - `SaoCharacterDialog` is full screen: `Char3dStage` (drag = rotate, pinch = zoom up to 3x, double tap = face/body) on the left, glass panel with the data on the right; portrait and landscape layouts (`wide`).
  - Portraits (`portrait.gd` / `Char3dFrames` VERSION 3): extra `hd_<i>.webp` (1400x1600) for the stage, `head.webp` is an orthographic head + neck (`HEAD_SPAN`, `HEAD_BELOW` must match the Kotlin constants). Compression runs in WorkerThreadPool.
  - HUD face: `OwnHeadBadge` (large face, hair leaves the ring at the top and sides, neck clipped by the ring). The HUD layer uses `CompositingStrategy.ModulateAlpha` so the hair is not cut while fading.
  - Change Look always opens the 3D editor (`editLook3d`); the 2D chibi editor is gone. `SaoCharacterCreator` only creates new characters (identity, class, weapon) and sends face/hair/outfit to the 3D editor.
- v1.0.168 (2026-12-29): **Roll, pinch zoom, ledges, mount rework, three maps (3D).**
  - Fixed: `load_area` called `player.setup` on every area change (a freed world compares equal to null), stacking a second static player model that hid the roll and stood under mounts. Setup now runs only while `player.model` is null; the smoke test prints `player models=1`.
  - Pinch: `hud._try_pinch` turns two nearly simultaneous nearby touches into a zoom even inside the joystick zone; `cam.dist` is the requested distance (2.6-28), `_d` the smoothed one. Smoke test `_smoke_pinch`.
  - Ledges: `player._can_go` blocks a rise above `STEP + SLOPE * distance`; paths, stairs (`town.stair_rects`) and bridges are exempt (`world.easy_at`). `world.ground_at` = terrain or top of a terrace wall (`low_walls`, `town.block_low`), so hill terraces (3.2 m) can be climbed with a double jump or a mounted jump. Jumps use absolute height and walking off an edge falls. Auto-walk jumps by itself.
  - Mounts (`beast.gd`): dragon 2x, wyvern and griffin 1.3x; `RIG`/`REAL` column 4 is the rider's hip position (z), `HIP_BACK` the pose offset; `STRAIGHT` corrects models whose rest pose looks sideways; `_glance` gives short looks left/right when idle and straight ahead when moving. `Mounts.all` is sorted by grade, then level; pets by quality; session mounts carry `grade`.
  - Maps (`floors.gd` mirrors `WorldArea`/`WORLD_LINKS`/`AINCRAD_FLOORS`): tabs PETA AREA (`lmap`), PETA FLOOR (`fmap`, F1-F7 buttons), WORLD MAP (`wmap`, all floors as floating islands). Session `openFloors`. Floors 2-3 are still 2D only.
- v1.0.167 (2026-12-29): **Account pictures follow the current 3D model.** Portrait folders (`filesDir/char3d/slot<n>`) carry `ver.txt`; `Char3dFrames.VERSION` (Kotlin) and `VERSION` in `portrait.gd` must be raised together whenever the model or framing changes. Missing/old portraits are ignored (class model shown) and re-rendered by `Sao3DBakeActivity` (own process `:bake3d`, translucent, wait panel, session `portraits: [...]`, 45 s timeout, max 3 tries) when the account screen or the character window opens (`refreshPortraits`). Gear changed from the 2D window marks the folder `dirty`: redone when the account screen opens. New `head.webp` close-up; `OwnHead` uses it for the home HUD, world map, field HUD and player card; `Char3dModel` replaces the chibi in the character window and status window. CI checks `--portraits`.
- v1.0.166 (2026-12-29): **Anime characters, fitted armour, new mounts and pets.** See "3D character models" above for all parts. Also: 5th skill button no longer cut off at the right edge, black flowers fixed (back faces flipped the normal), "Panji yang Direbut" translated.
- v1.0.165 (2026-12-29): **Honeycomb icon drag fixed** (`HoneycombHome`). The drag gesture now sits on the panel, not on each icon: per-icon `pointerInput(app)` restarted when an icon changed slot, which cancelled the drag and reverted the order. In edit mode icons drag at once (no second long press); the list auto-scrolls near its edges. The order is saved as a whole (`reorderHomeShortcuts`), and shortcuts of unavailable apps keep their place. The "Bola melayang nonaktif" banner moved below the HUD (it covered the name and LV); the edit hint text has a dark background.
- v1.0.164 (2026-12-29): **Sword trails + real animals.** Rigmatik Sword Slash VFX (CC BY 4.0, committed in `godot/addons/rigmatik_sword_slash_vfx/` + `CREDITS.txt`; credit line in the 3D settings panel): `player.slash_trail(variant, tint, gain)` puts the effect under the visible weapon mesh (`_find_weapon`, Obje at grip, Uc at the tip of the longest AABB axis, one node per variant, `set_look` tint), played on every melee combo step (`CLASS_TRAIL`: Swordsman/Knight sword_slash, Assassin neon, Cleric arcane; finisher brighter) and on class/slot skills (`trail_for(col)`: fire/ice/neon/arcane/blood by hue); `hit_spark` (spark.tscn, max 6 alive) on every hit (gold on crit). Animals: `tools/fetch_animals.sh` (run by `godot_ci.sh`, not committed) downloads Quaternius CC0 "Farm Animals" + "Animal Pack Vol.2" FBX from opengameart.org into `godot/assets/animals/<name>.fbx` (horse, cow, llama, pig, pug, sheep, zebra?, cat, dog, eagle, piranha, wolf; Godot imports FBX). `beast.gd` `_try_real` uses them when present (`REAL`: HORSE/PONY/UNICORN/PEGASUS/GRIFFIN → horse (+horn/wings, white/gold overlay), WOLF → wolf, FOX → dog/wolf, OWL/PHOENIX → eagle), scaled to a height, turned so the head bone points +Z (`_head_dir`), animations looped and picked by name (Idle/Walk/Run/Gallop); otherwise the procedural creature.
- v1.0.163 (2026-12-28): **3D look editor.** `godot/scripts/creator.gd` (extends `preview.gd`, session `creator: true` + `lookIdx` + `creatorOpts` {hair/skin/eye/outfit hex lists, styles, genders, races, raceFree}): right panel tabs TUBUH (gender, race only for new characters) / WAJAH (skin, eye colour; camera zooms to the head) / RAMBUT (style + colour) / PAKAIAN (cape colour), live `Look.apply`; SIMPAN sends `{"look_set": idx}`, re-bakes the account portrait, exits; BATAL exits. Kotlin: `launchCreator3d`, `applyLook3d` (on CREATE stage from Change Look it only updates `draftLook`; from login (`worldSlotEditLook3d`, `look3dSlot`) it saves via `saveAvatar`, race kept once created). Login TAMPILAN and ⋮ "Ubah tampilan 3D" open it; ⋮ "Ubah tampilan 2D (chibi)" opens the Compose creator. Compose creator chip is now ◈ EDIT DI 3D; its ✕ (cancel) is always shown and `isFirstTime` is false when opened from login (cancel returns to LOGIN; a not-yet-created slot also returns to LOGIN). Female = body 0.92 wide (`Look.apply`). CI runs `--creator` too (shot `CREATOR.png`). Not in 3D: eye shape, expression, face shape (2D chibi only).
- v1.0.162 (2026-12-28): **Change Look on the 3D model, 3D preview, maps & travel, jump/roll, mounts/pets, team panel, MMO dialogs.**
  - Look (`godot/scripts/look.gd`): shader on `_Head/_Body/_Arm*/_Leg*` swaps KayKit atlas cells (8×8, top row: cell 0 skin, 1 hair, 2 eyes) for the Change Look colours (lum-preserving); hair styles as pieces on the `head` bone (`SaoLook` BoneAttachment: SPIKY cones, SHOULDER/MEDIUM/LONG capsules, TWIN_TAILS, PONYTAIL; female SHORT gets shoulder hair), race extras (ELF ears, DEMON horns, BEASTKIN ears, DWARF beard, ANGEL halo), outfit colour → cape. Crown pieces (`hair_top`) hide under a visible helm (`Look.set_helm` from `CharView.apply_gear`). Rarity tint on shader parts goes through the `tint` uniform. Session `look` {hair, skin, eye, outfit hex, style, gender, race, hood} from `LauncherViewModel.look3d`.
  - Account portraits: `portrait.gd` renders the player (look + gear) from 16 angles into session `portraitDir` (= `filesDir/char3d/slot<n>`) after the first area load and after equip changes; `Char3dModel(own = "slot<n>")` uses them (else class bake). Login hero has STATUS (`worldSlotStatus` → character dialog) and TAMPILAN (`worldSlotEditLook` → CREATE with `fromLogin`, back to LOGIN); slot ⋮ menu too. Character dialog "edit avatar" while on LOGIN uses the same flow.
  - 3D preview from Change Look: chip ◈ PRATINJAU 3D → `worldPreview3D(look, name)` (draft kept in `WorldState.draftLook/draftName` because the UI resets in the background) launches Godot with `preview: true` (`preview.gd`: model on crystal stage, helm hidden, drag/pinch, poses, KEMBALI); it bakes `char3d/preview`, shown in the creator while the look equals the draft and copied to the slot on save. CI checks preview mode (`--preview`, shot `PREVIEW.png`).
  - Maps: minimap tap → PETA AREA (`panel "lmap"`, tap = `main.walk_to`, A* over the town street graph `plan_path`, else straight; `player.walk_path`, joystick cancels); MAP icon → PETA DUNIA (`"wmap"`, Floor 1 nodes from `Areas.MAP/LINKS`, tap = `world_travel`: BFS route, walks to the gate, continues after each load via `travel_goal`). Under the minimap: area name + coordinates.
  - Movement: JUMP button (`player.jump`, `airborne/jump_v/jump_h`), dodge = leap in stick direction (side leaps keep facing), second tap within 0.45 s adds a roll (`Dodge_<Forward|Backward|Left|Right>`, faster, longer i-frames).
  - Mounts & pets (`beast.gd` procedural creatures): menu TUNGGANG (tabs Tunggangan / Pet; session `mounts/mount/pets/pet`, events `{"mount": id}` → `setMount`, `{"pet": id}` → `setActivePet`); riding = `player.set_mount` (speed × (1.3 + bonus), Sit_Chair_Idle, dismount on attack/skill/dodge/interior/death); pet follows. Menu TIM (tabs Party / Guild; guild = placeholder until online).
  - Left column: tab box PARTY / GUILD / OBROLAN with minimize (empty states shown), then quests.
  - Dialogs: bottom MMO panel with live 3D portrait (`hud._open_portrait`, model from the interact `model`) + name/title left, text and option grid right; World Guide now opens in 3D (`main.open_guide`, session `guide` from `guideTopics3d`). Interact label is a pill above the action button.
  - 3D houses: `town.big_house` has 4 variants (timber, stone with hip roof + balcony, round corner tower, brick townhouse with mansard + dormers). `Sao3DActivity.onResume` forces sensor landscape.
- v1.0.161 (2026-12-28): **Party fights in 3D, gear on the 3D model, exact stats, new bag, 3D account models, always landscape.**
  - Party (`godot/scripts/ally.gd`, `main.allies`, `_spawn_allies` on area load / party change, hidden inside interiors): session `party[]` now has `id, kind (TANK/HEALER/RANGER/CASTER/FIGHTER), hp, atk, def` (same formula as `FieldEngine.syncCompanions`). Allies follow in a fan behind the player, attack engaged monsters near the player (ranged via `fx.shot`), Tank taunts (`monster.foe`), Healer heals player/allies < 70%, down = revive after 20 s; HUD party frames show live HP / TUMBANG timer (`main.ally_of`). Monsters chase/hit `foe` (an ally) when set (`monster.gd` swaps `player` for the frame).
  - Gear look (`CharView.apply_gear`, `gear_look`): helm only when HEAD equipped (and not hidden), class shield only when SHIELD equipped, cape when ARMOR equipped; body/cape/helm tinted by rarity, weapons Rare+ glow. Used by player, character preview and bake.
  - Exact stats: session `atk0/def0/hp0` (bare stats without gear) + `atkMul/defMul/hpMul` (`CharacterState.atkMul/defMul/hpMul`) + per item `rA/rD/rH`; `main.recalc_gear_stats` on equip/unequip, `main.preview_stats` for picker deltas. Worn gear is listed first in session `gear` (140 max).
  - Bag (TAS) panel: tabs Semua/Konsumsi/Bahan/Perlengkapan, glass grid with icons (new `item_*` + `slot_weapon` icons in `make_hud_icons.py`), rarity strip, ×count, E badge, pages, detail pane with PAKAI/LEPAS/JUAL 1/JUAL SEMUA (double tap potion = use).
  - 3D portraits: `godot/scripts/bake.gd` (`--bake`, env `SAO_BAKE`) renders each class from 16 angles (420×460 WebP, transparent) in CI (`godot_ci.sh`, xvfb now also in build-apk.yml) into `app/src/main/assets/char3d/<class>_<i>.webp` (git-ignored). Kotlin `ui/world/SaoChar3d.kt` (`Char3dFrames`, `Char3dModel`: drag to rotate, auto-rotate, crystal base, falls back to 2D avatar when assets are missing). Login: big rotating model of the selected account on the left, 3D model in each account card.
  - Orientation: SAO World stays landscape on every stage (`WorldOrientation(landscape = worldOpen)`); Change Look is now a landscape layout (stage left 45 %, panel right 55 %, chip 3D/CHIBI; 3D for Identity/Weapon tabs).
- v1.0.160 (2026-12-28): **3D HUD rework, NPC services in 3D, character window.**
  - Combat: glass buttons (`_draw_glass`, radial gradient + thin ring, glyph-only icons `<name>_g.png`), layout computed per frame (`hud._layout`): attack + basic skill + damage slots on an arc (R 165, 32° apart, no overlap), support skills (multiplier 0) + HP/MP potions in a bottom horizontal quick bar (`_bar`). Skills: tap = cast with target, hold-drag = aim (`_aim`, `main.aim_update/aim_hide/cast_aimed`, ground disc + range ring; `player.cast_slot(i, aim)` explodes area skills at the aim point, single-target picks the monster nearest to it; basic skill faces the aim). Target: setting auto (nearest around) / manual (front cone), tap a monster to lock it (`main.select_at_screen`, `target_lock`).
  - Left column (transparent): party on top (bigger text), quests sorted MAIN → SIDE → SPECIAL ("Tersembunyi"), then chat/system log; ‹ folds it. Bottom chat box removed.
  - Menu: two icon rows left of the minimap: EVENT, MALL, DAGANG, SOSIAL, SETELAN, KELUAR / STATUS, SKILL, QUEST, PETA, TAS. Settings panel (`SETTING_ROWS`, stored in `Bridge.state["settings"]`): target auto/manual, graphics, camera distance (`CAM_DIST`), vibration. Mall (potions ×1/×10, Adventurer Pack; `{"spend"}` + `bag_add`), Trade (sell bag items at `GoodDef.sellPrice`, potions half buy price; new event `{"gold": n}` → `addCol`), Event (7-day login rewards, `Bridge.state["event"]`), Social (profile + party). Session `goods` (id, name, kind, buy, sell).
  - NPC services in 3D: service NPCs around each city plaza (`town.SERVICE_NPCS`: Class Master, Merchant, Guide, Stable, Guard, job masters, Zarek; interact `city` with `{"role": NpcRole or "KEY:<npc key>"}`), interior NPCs map to SMITH/ALCHEMIST/QUEST. `Bridge.open_service` → plugin `openService` → `World3dLink.openService` starts MainActivity with `EXTRA_SERVICE`; `LauncherViewModel.openService3d` enters the 2D city and `SaoTownScreen(service=…)` opens that NPC dialog/shop; button "↩ KEMBALI KE DUNIA 3D" (`worldBack3d` → `worldPlay3D` with `FLAG_ACTIVITY_SINGLE_TOP`; `Sao3DActivity.onNewIntent` → `SaoBridgePlugin.updateSession`); Godot re-reads the session on resume (`Bridge.refresh_session`, `main._apply_refreshed`, `player.refresh_from`) without reloading the world.
  - Character window (`panel "char"`, tabs KARAKTER / SKILL / PARTY): `charview.gd` = SubViewport 3D preview of the class model (drag to rotate, crystal base, lights); 6 gear slots around it with rarity colours, picker (`_draw_picker`: owned gear from session `gear` with launcher-computed previews `pAtk/pDef/pHp`, PAKAI/LEPAS, unusable greyed) → events `{"equip": id}` / `{"unequip": slot}`; eye toggles hide helmet/shield (`{"hide": {slot,on}}` → repo `setGearHidden`, key `hide_gear`, `CharacterState.hiddenGear` also hides them in the 2D `displayLook`; 3D `CharView.apply_hidden` on player + preview); stat radar + ATK/DEF/HP/MP/CRIT/Gold. Skill tab: basic + 4 slots, pool (session `skillPool`: job skills incl. locked + learned scrolls), tap skill then slot (`{"slot": {i,id}}` → `setScrollSlot`). Party tab: companion cards. Back button closes panels first.
- v1.0.159 (2026-12-28): **Illustrated 3D HUD** + God Tier rule. Icons are generated by `tools/make_hud_icons.py` (PIL, supersampled round badges, 50 PNGs into `godot/assets/icons/`, run by `godot_ci.sh` because `assets/` is git-ignored): skill glyphs named like Kotlin `SkillGlyph` (session `skills[].icon` = `ScrollSkill.glyphName()`), attack weapon per class `atk_<class>`, menu icons (`menu_status/skill/quest/map/gfx/exit/bag/party/chat`), `potion_hp/mp`, `dodge`, `plus`. HUD (`hud.gd`): `_draw_icon_button` (icon, cooldown pie + number, count badge, dim when MP is short), combat cluster without text labels, menu icon row left of the minimap (STATUS, SKILL panel, QUEST, PETA, GRAFIS, KELUAR) + TAS under the minimap, left tabbed panel Quest/Party (`left_tab`, `tab_q`/`tab_p`/`tab_x`), chat/system box bottom centre, SKILL panel with icons and descriptions, potions moved left of the skill ring. God Tier: decided by the owner to unlock only after all Floor 7 main quests (`CharacterState.godTierUnlocked` = `LevelTier.F7_MAIN_DONE in 1..questIndex`; `F7_MAIN_DONE` = 0 until Floor 7 exists, so LV 200 stays Mythic ×1.12; `expLabel` and the level-up notice say so).
- v1.0.158 (2026-12-28): **Job trials, job skills, 3D combat HUD, villa hill.**
  - Job trials (`domain/model/JobTrials.kt`): one master NPC per class (`JobMaster`, key `master_<class>`, shown as QuestGiver with title "Master X · LV n"; Garran/Maera in TOWN, Nyx in PORT, Lyrien/Selwyn in SYLVARIA, Helmar in FORTRESS). Per rank 2/3/4 two SPECIAL quests `jt_<class>_<rank>a` (hunt) and `jt_<class>_<rank>b` (guardian boss: chief / taurus_king / nerius), chained by `requires`. `CharacterRepository.advanceClass` refuses until `JobTrials.finalId(class, rank+1)` is in `sideDone` (level alone is not enough; existing ranks are kept). Masters only list trials of their own class (`SideQuestContent`) and show `ClassMasterContent` (branch + rank-up) for that class; the generic Class Master shows the trial hint and "UJIAN RANK n BELUM SELESAI".
  - Job skills: 42 extra `ScrollSkill` entries with `cls`, `rank`, `effect: JobEffect` (STUN, POISON, SLOW, HEAL, ATK_UP, DEF_UP, BLESS, GUARD, DASH, DASH_STUN, LIFESTEAL, TAUNT_DEF), `effectValue`; per class rank 1 = 1 skill, ranks 2-4 = 2 each (e.g. Swordsman Vertical Arc … Starburst Stream). Not sold (`isJob`, shop filters them), usable when `jobUsable(c)` (class or Dark Knight hybrid, rank reached); equip in the same 4 slots (`scrollSlots`, repo `setScrollSlot` accepts job ids). Field engine `castScroll` handles support skills (multiplier 0) and `jobEffect`. Basic class skill evolves: `ClassRanks.basicMul` ×1/1.25/1.55/1.9, name `basicSkillName` ("… II/III/IV"). Skill slot panel lists job skills by rank (locked ones greyed).
  - 3D HUD (`hud.gd`): portrait with EXP ring + HP/MP/EXP bars and buff icons (skill buffs, food, rested, safe zone), party frames (session `party`), collapsible quest tracker (session `quests`, KILL progress counted locally in `main.on_kill`), chat/system log (feed), minimap top-right with small menu STATUS/TAS/PETA/gfx/KELUAR, panels status (stats, skills), bag (use potions), big map; combat cluster: SERANG, basic skill, 4 skill slots (`player.cast_slot`, session `skills` with mul/r/cd/mp/self/eff/ev/col; 2D radius /28 = metres), HINDAR, HP/MP potions (`use_potion`, `hp_potion` 40% / `mp_potion` 50%, 3 s cooldown, consumed through `Bridge.bag_remove`). Player buffs (`add_buff`, `buff_sum` atk/def). Monsters get `apply_status` stun (bosses half)/slow/poison. Session also has `basicMul`, `basicName`, `rank`, `rankName`, `exp`, `expNext`, `stats`.
  - Villa hill (contoured district): city maps bigger (TOWN/FORTRESS/SYLVARIA W 520, PORT H 450). `town.HILL` per city: 3 stacked terraces (`HILL_STEP` 3.2 m) east of the walls (PORT: north), retaining walls with stair gaps (`_hill_wall`, `_hill_stairs`, end walls; blocked except stairs), street on each terrace, entry road through a new wall gap (Sylvaria palisade gap), 10 villa plots (`villa_spots`, 4+3+3, `big_house` + hedges + pool + "VILLA n" sign, door interact `villa` with `{"villa": n}`), Villa Office at the foot (`villa_desk`). `fill_streets` skips `hill_rect`; `terrace_edges` skips hill terraces. PORT MINES street and Sylvaria LAIR street extended to the moved gates.
  - Villa rental (`inn.gd`): 1 day 5000 / 3 days 12000 / 7 days 25000 Gold, NPC bookings per city per day (4-8, 15% of days all 10 booked = no rental), key check on the door, late 300 Gold/hour, lost key 1000, extend 1 day 5000; state `Bridge.state["villa"]`. Villa interior (`interior.gd` kind `villa`, 20×14): bedroom (sleep), private chest (storage, shared locker with the inn; `storage.inn` ≥ 100 = villa, custody at the Villa Office on checkout), bath (`bath` = MP full), kitchen (`cook` = HP full + ATK +10% 30 min), living room.
- v1.0.157 (2026-12-28): **Realistic inn** + growth rules. Trees are placed at the end of the town build and skipped on/near paths (`_near_path`), every model building and `big_house` gets a footpath. Each Floor 1 city has 2 inns (`{"inn": idx}` on the door interact) + a big bar and a small bar (`bar_small`, drink 120 Gold = ATK +5% 10 min + MP full). Inn interior 26×18 with rooms 1-10 on the back wall, reception desk (`desk`), stairs to `inn_upper` (rooms 11-20); `inn_room` (bed `sleep`, chest `storage`). Nested interiors via `main._stack` (each entry: world, door pos, face). `godot/scripts/inn.gd`: plans 1 night (8 h) 300 / 1 day 800 / 3 days 2000 Gold, random room key from free rooms, rooms occupied by NPC guests seeded per city/inn/day (9-17 of 20), door check by key, late checkout 60 Gold/hour, lost key 500, extend 1 day 800, checkout moves chest items to desk custody (free until the stay ends, then 100 Gold/day, forfeited after 7 days). Sleep = HP/MP full, Rested EXP +10% 30 min, save point. HUD modal dialog (`show_dialog`, `main.open_dialog/dialog_choice`) and storage panel (`show_storage`, `main.storage_move`), sleep fade. State in `Bridge.state` (JSON) saved via event `{"state": json}` → `CharacterRepository.setW3dState` (key `w3d_state`, session `w3d`); bag in session `bag` [{id,name,n}], changes via `{"bag": {"id", "n"}}` → `adjustBag`. Growth: from LV 100 every level counts 2× (`CharacterState.levelGrowth` for HP/MP, `pointsFor` 6 points above LV 100, `ExpResult.points`; one-time `migrateDoubleGrowth` key `growth_x2` for LV 101+ saves); `skillPower` LV 150 ×1.5, LV 200 ×2 (field `skillMul()`, 3D session `skillMul` → `player.skill_pow` during `_skill_t`). Planned next: villa cluster (Release B), contoured city terrain with stairs (Release C), item database tiers + HP/MP/EXP/monster rebalance (owner's `item_database.json`, floors 1-7 level ranges).
- v1.0.156 (2026-12-28): English text for rumors, bard songs and greetings in the 3D world; interior counters lowered (0.75-0.8 m) with NPCs standing on a 0.35 m step behind them.
- v1.0.155 (2026-12-28): 3D cities polish + **enterable buildings**. Minimap = painted texture per area (`world._make_minimap`: hillshaded grass, paths/cobble, water, sand, roofs and trees from `solid_circles`, walls; interiors draw a floor plan), HUD keeps the map aspect. Footpaths from streets to house doors (`town.footpaths`, part of `paved`). Villagers walk a street graph (`_build_graph`, 4 m nodes, joined at crossings, solid-checked), wait for the player/others, turn back when stuck; the player cannot walk through them (`world.push_dynamic`). Procedural low-poly trees (`trees.gd`: oak/cherry/autumn/dark/birch/pine, wind-swaying leaf shader, MultiMesh with per-instance tint) in fields and cities. Marisa piers: no grass on bridge decks (`on_bridge`), piles under the deck only, waist-high posts with two sagging ropes, gaps at pier joints, side collision. Sailing ships: lofted curved hull mesh (`_hull`), stern castle with lit windows, gun ports, railings, bowsprit, rudder, 1-2 masts with billowing sail shader, crow's nest, flags, rigging; rowboats (masts 0). Sylvaria villagers are elves (Rogue/Mage models, green tints, pointed ears on the `head` bone). Procedural 2-floor houses (`big_house`) mixed with KayKit homes. Every house door is an interact (`action "enter"`, kind home/house2) and special buildings too (inn, bar, shop, smith, church, hall). `interior.gd` = room used as `world` while inside (same API; cutaway front wall; 2nd floor gallery + stairs for house2/inn; KayKit Furniture Bits + Dungeon Remastered props copied to `godot/assets/interior` by the fetch script; NPCs with actions). Inn: rest = HP/MP full, Rested EXP +10% 30 min, save point (`{"save": city}` → `setSavePoint`). Bar: food 200 Gold (`{"spend": n}` → `addCol(-n)`, session `gold`) = ATK +10% 10 min + HP full; bard (MP full), rumor board. Shop/smith/church/hall NPC "BUKA" opens the 2D city services. HUD action button text follows the action (MASUK/KELUAR/BICARA/ISTIRAHAT/PESAN/...).
- v1.0.154 (2026-12-27): **3D Floor 1 cities** from the owner's concept art (`godot/scripts/town.gd`, used by `world.gd` when `Areas.is_city`): Dawnhold (white-gold cathedral with spires on a north terrace, palace, canals + bridges, plaza fountain, east colosseum, blacksmith + water wheel, market, stable + greenhouse, walls with gatehouse), Ironcrest (dark walls with torches, castle on cliff terrace, crystal fountain, forge with smoke/fire, rock colosseum, dragon nest + statue, flying dragons), Sylvaria (palisade, World Tree, river + waterfall, wooden bridges, amphitheater, fireflies), Marisa (terraced town, beach, sea, piers, boats, lighthouse with rotating beam, palms). Town provides height/paved/sand fields, water rects (`in_water`), bridge decks (`height_at`), wall/terrace collision rects (`dungeon_walls`), `fill_streets` houses, villagers (KayKit models walking between `walk_points`), interact points (button MASUK: "city" → `exit_world(city)` opens the 2D city services, "map" → back to map). Gates to cities load the 3D city (no monsters, whole city safe); `_visit_city` reports `{"visit": id}` through `reportKill` (Kotlin `consumeWorld3d` → `markCityVisited`) and unlocks the next city of `CITY_CHAIN` locally. World Map: PLAY 3D also for Floor 1 cities. Terrain shader `paved_on` + `cobble` draws cobblestone streets.
- v1.0.153 (2026-12-27): level cap 100 → 200 (`CharacterState.MAX_LEVEL`). `expForLevel` steeper from LV 100 (×(1 + (lv−99)/40)). `LevelTier` (Character.kt): Ascended LV 100 ×1.05, Mythic LV 150 ×1.12, God Tier LV 200 ×1.25 on ATK/DEF/HP/MP; `levelTier`, `expLabel` ("MAX · GOD TIER"), tier pill in the character dialog and status card, special notice in `fieldLevelUp` when the tier changes. 3D: monster names only within 22 m (bosses 45 m), English area names (`Bridge.t`, `Areas.display_name`).
- v1.0.152 (2026-12-27): **3D world beta (Godot 4.5.1)** for Floor 1 fields. Godot is embedded as an Android library (`org.godotengine:godot:4.5.1.stable`, `GodotFragment`) in `world3d/Sao3DActivity` (process `:world3d`, own taskAffinity, sensorLandscape; `leave()` finishes and kills the process). `SaoBridgePlugin` (singleton "SaoBridge": `getSession`, `reportKill`, `exitWorld`, `vibrate`); `World3dLink` passes the session JSON by Intent extra and results by files (`world3d_pending.jsonl` renamed before reading, `world3d_exit.json`); `LauncherViewModel.consumeWorld3d` (on resume) applies kills via `fieldKill` and `goto` (city → `enterCity`). `SaoLauncherApp` skips `AppContainer` in `:world3d`. World Map Floor 1 field → button MAIN 3D (BETA) (`worldPlay3D`). ABI filter arm64-v8a; `-Xskip-metadata-version-check` (Godot lib built with newer Kotlin). Godot project in `godot/` (scripts: `main`, `world` (heightmap terrain + shaders, chunked grass/flowers, water, KayKit props via MultiMesh, landmarks per biome, labyrinth maze, gates), `player` (KayKit model per class, 3-step combo, skill per class, dodge i-frames, projectiles), `monster` (skeleton kobolds + procedural beasts, AI, boss telegraphs/enrage), `cam`, `hud` (custom multi-touch `_draw`), `fx`, `areas` (Floor 1 data mirrors FieldRegions), `bridge`). Assets: KayKit CC0 fetched at pinned commits by `tools/fetch_3d_assets.sh` (not committed). CI `tools/godot_ci.sh`: download Godot 4.5.1, `--import`, `--smoke` run (fails on GDScript errors / no "SMOKE OK"), `tools/stage_godot.py` → `app/godot-assets` (assets srcDir, `ignoreAssetsPattern` keeps `.godot`). Dev check also renders screenshots under xvfb and force-pushes them to branch `ci-shots` (artifact downloads are blocked from the session). Cities stay 2D in this release; next: 3D cities from the owner's concept art (Dawnhold, Ironcrest, Sylvaria, Marisa).
- v1.0.151 (2026-12-27): party contracts. Rent (1 h = `Companions.fee`, 24 h = fee ×12, real time, extendable; `companion_until` id:ms) or buy (`buyPrice` = fee ×40, permanent bodyguard, `companion_owned`; dismiss = rest, PANGGIL = free recall). `CharacterState.activeCompanions(now)` drops expired rentals (engine `syncCompanions` uses it). Old hires got a one-time 24 h rental (`migrateLegacyCompanions`). Companion gear (`companion_gear` id:w.a.c, Senjata/Zirah/Jimat 0-10, `gearCost` 2000×(lv+1)², `gearBonus` ATK +8%/+5%, HP +8%/+5%, DEF +6%), upgraded in the tavern tab STATUS PARTY (`PartyStatus`). Field HUD shows party frames (live HP, gear, contract left). `PartyHooks` hire(id, hours)/buy/recall/dismiss/upgrade.
- v1.0.150 (2026-12-27): fix crash (`ConcurrentModificationException`) when a floor boss changes phase: Asterion/Nerius guards were added to `monsters` while `updateMonsters` iterated it; now queued in `spawnQueue` and added after the loop. Rule: never add to `monsters` inside the monster loop.
- v1.0.149 (2026-12-27): **Floor 3 Archos**. `WorldArea` ARCHOS (great city, tiers 1-6, mounts 1-5) + fields GLADE, FALLS, MOOR, FROST, HOLLOW, ELFWOOD and LABYRINTH3 (`FieldRegions`, landmarks GLADE…ELFWOOD, art in `FieldFloor3Art.kt`: tower tree, waterfall cliff, moonstone circle, ice tower, giant web, dark elf keep, F3 horizon `drawBordersFloor3`, root throne hall `drawRootThroneHall`; decor GIANT_TREE/GLOWSHROOM/MOONSTONE/ICE_SPIKE/WEB/FERN). Stair link `GORGE ↔ GLADE` (GORGE north edge, GLADE south edge). Unlock `floor3Open` = `questIndex >= FLOOR2_MAIN_QUESTS` (14); `openFloors`, `floorLockText`. Main quests q15-q20 (nepenthes, wisp, spider, gargoyle, dark_elf, nerius). `Bestiary.floor3` (nepenthes, wisp, spider, gargoyle, dark_elf, golem, nerius) with chibi art; F3 hardness `HARD3_*` (HP ×1.45, ATK ×1.3, DEF ×1.2, rewards ×1.45), Elite 14%, faster mob skills. Final boss **Nerius** (`isFinal`, `maxPhase` 4, `FINAL_SIZE3` 3.6, HP ×1.5 / ATK ×1.2 over a normal main boss; `neriusPattern`/`updateNerius`: 75/50/25% phases, summons dark elves then golems, phase 4 heals 4% once); HUD shows 4 stacked HP bars. F3 dungeon palette (mossy stone, roots). 25 F3 uniques. World Map tabs FLOOR 1 / 2 / 3 / AINCRAD (`Floor3Canvas`). **Archos Citadel** town (`TownLayout.buildArchos`, 7200×5600, no core shift, `ARCHOS_W/H`): Grand Plaza with ring canal (`inCanal`, `CANAL_RX/RY/W`, 4 stone bridges), Celestial Fountain, Teleport Spire, notice board; north terrace above cliffs (`cliffs`, `stairs`, `solidRects`) with Royal Castle, Guild Citadel, Hall of Champions, royal waterfalls, launchpad; west: bank, auction house (dome + clock tower), market stalls, forge, alchemist & tailor; east: Arcane Academy tower, floating crystal sanctuary, Temple of Light, pet nursery; south: grand gate, training ring (`PALISADE_BACK/FRONT`), bounty board, harbor with ships and airship dock. 16 service NPCs (`archosNpcs`, `CityNpc.title`/`titleText`, new `NpcRole` MAIL, BANK, TEMPLE, PET, AIRSHIP, GUILD). Services (`CityHooks`): account vault Gold shared by all slots (slotStore `bank_gold`), daily letter (`mail_day`), Royal Blessing free daily 2 h EXP/ATK/DEF +5% (`bless_royal_*`), Blessing of Light 3000 Gold 1 h EXP/DEF +10% + full heal (`bless_temple_until`); blessings become field buffs (`syncBlessings`) and EXP multiplier (`blessingExpMul`). City Sprint: walk ×1.25 in Archos. Side quests `board_archos`, `bounty_archos` (Gatekeeper Brom). Not done: guild/auction/mail between players (online), fishing, craftsman aura, tax-free stalls.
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
