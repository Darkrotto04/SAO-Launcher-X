package com.aincrad.launcher.ui.world

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.BattleAction
import com.aincrad.launcher.domain.model.BattleResult
import com.aincrad.launcher.domain.model.BattleState
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.RedeemKind
import com.aincrad.launcher.domain.model.TopUpPack
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.world.field.FieldEngine
import com.aincrad.launcher.ui.world.field.SaoFieldScreen
import com.aincrad.launcher.ui.components.SaoAvatarPortrait
import com.aincrad.launcher.ui.components.hudBarPath
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.theme.hpColorFor
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.data.repository.SlotSummary
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class WorldStage { LOGIN, LINKING, CREATE, MAP, HUB, CITY, BATTLE, FIELD, SHOP, COLOSSEUM }

@Immutable
data class WorldState(
    val stage: WorldStage = WorldStage.LOGIN,
    val battle: BattleState? = null,
    /** Pesan sekali tampil di hub (bonus login, hasil battle). */
    val banner: String? = null,
    /** true = dibuka dari Character Status hanya untuk ubah avatar (tutup setelah simpan). */
    val createOnly: Boolean = false,
    /** Notifikasi singkat di field (quest, drop, level up). */
    val notice: String? = null,
    val noticeId: Int = 0,
    /** Stage tujuan saat Shop ditutup. */
    val shopReturn: WorldStage = WorldStage.MAP,
    /** Jendela status ringkas (Character Information + Inventory) terbuka. */
    val statusOpen: Boolean = false,
    /** Halaman jendela status: 0 status+inventori, 1 tas, 2 pet, 3 tunggangan. */
    val statusPage: Int = 0,
    /** Kota yang sedang/terakhir dikunjungi. */
    val city: WorldArea = WorldArea.TOWN,
    /** Tab awal Shop saat dibuka dari NPC. */
    val shopTab: ShopTab = ShopTab.EQUIPMENT,
    /** Area field aktif (label HUD). */
    val fieldArea: WorldArea = WorldArea.PLAINS,
    /** Posisi pemain di World Map. */
    val location: WorldArea = WorldArea.TOWN,
    /** Stage tujuan saat World Map ditutup (KEMBALI). LOGIN = dibuka langsung setelah login. */
    val mapReturn: WorldStage = WorldStage.LOGIN,
    /** Pengaturan Colosseum terakhir. */
    val arena: ArenaConfig = ArenaConfig(),
    /** Slot karakter (null = kosong) untuk layar login. */
    val slots: List<SlotSummary?> = emptyList(),
    val activeSlot: Int = 0,
    /** Navigasi otomatis quest yang sedang berjalan. */
    val nav: QuestNav? = null,
    /** Layanan NPC yang diminta dari dunia 3D (NpcRole atau "KEY:<kunci>"), dibuka sekali. */
    val service3d: String? = null,
    /** Kota tempat pemain berada di dunia 3D saat membuka layanan (tombol kembali). */
    val from3d: WorldArea? = null,
    /** Change Look dibuka dari layar akun (kembali ke login setelah simpan/batal). */
    val fromLogin: Boolean = false,
    /** Tampilan yang sedang diedit (bertahan saat pratinjau 3D dibuka). */
    val draftLook: AvatarLook? = null,
    val draftName: String? = null,
)

/** Level minimum untuk menantang Floor Boss. */
const val BOSS_MIN_LEVEL = 5

private val CardShape = RoundedCornerShape(6.dp)

/** Semua aksi SAO World; diimplementasikan oleh LauncherViewModel. */
interface WorldActions {
    fun worldSlotStatus(slot: Int) {}
    fun worldSlotEditLook(slot: Int) {}
    fun worldSlotEditLook3d(slot: Int) {}
    fun worldPreview3D(look: AvatarLook, name: String) {}
    fun worldLinkStart()
    fun worldLinked()
    fun worldHunt()
    fun worldBoss()
    fun worldBattleAction(action: BattleAction)
    fun worldBattleFinish(huntAgain: Boolean)
    fun worldOpenStatus()
    fun worldOpenStatusPage(page: Int)
    fun worldComingSoon(feature: String)
    fun closeWorld()
    fun saveAvatar(look: AvatarLook, name: String)
    fun cancelCreate()
    fun worldGo(area: WorldArea)
    fun worldOpenMap()
    fun worldOpenShop()
    fun shopBuyEquipment(itemId: String, withDiamond: Boolean)
    fun shopSellEquipment(itemId: String)
    fun shopBuyGood(goodId: String, qty: Int)
    fun shopSellGood(goodId: String, qty: Int)
    fun shopExchange(diamonds: Long)
    fun shopRedeem(code: String, kind: RedeemKind)
    fun shopTopUp(pack: TopUpPack)
    fun shopClose()
    fun fieldEngine(): FieldEngine
    fun playSound(sfx: SaoSfx)
    fun worldCloseStatus()
    fun worldAllocateStat(stat: StatType)
    fun worldEquip(itemId: String)
    fun worldUnequip(slot: EquipSlot)
    fun worldEditAvatar()
    fun worldClaimQuest()
    fun worldBuyMount(mountId: String)
    fun worldSetMount(mountId: String?)
    fun worldToggleMount()
    fun worldOpenShopTab(tab: ShopTab)
    fun worldSelectSlot(slot: Int)
    fun worldDeleteSlot(slot: Int)
    fun worldRenameSlot(slot: Int, name: String)
    fun worldMapBack()
    fun worldSavePoint(area: WorldArea)
    fun worldOpenColosseum()
    fun worldArenaStart(config: ArenaConfig)
    fun worldArenaAgain()
    fun worldArenaExit()
    fun worldOptimize()
    fun worldAdvanceClass()
    fun worldChooseBranch(branch: String)
    fun worldLeaveCity()
    fun worldQuestGo(questId: String)
    fun worldQuestReport(questId: String)
    fun worldQuestAbandon(questId: String)
    fun worldQuestAccept(questId: String)
    fun worldQuestClaimSide(questId: String)
    fun worldNavDone()
    fun worldServiceShown() {}
    fun worldBack3d() {}
    fun worldTeleport(city: WorldArea)
    fun worldBuyPet(id: String)
    fun worldBuyPetGear(id: String)
    fun worldSetScrollSlot(slot: Int, id: String?)
    fun worldEquipPetGear(petId: String, gearId: String, equip: Boolean)
    fun worldSetPet(id: String?)
    fun worldEvolvePet(id: String)
    fun worldBuyScroll(id: String)
    fun worldSetSecondSkill(id: String)
    fun worldSecretCode(code: String)
    fun worldPlay3D(area: WorldArea)
    fun worldSecretQuizPassed()
    fun worldSecretAwaken(classes: List<com.aincrad.launcher.domain.model.CharClass>)
}

/**
 * Jendela SAO World: layar penuh (landscape) di atas launcher.
 * Login → Link Start → (Character Creation) → World Map → Town / Field / Market / Arena.
 */
@Composable
fun SaoWorldScreen(
    state: WorldState,
    character: CharacterState,
    playerName: String,
    actions: WorldActions,
) {
    val sound: (SaoSfx) -> Unit = actions::playSound
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFA050A12), Color(0xFA0B1626), Color(0xFA050A12)),
                ),
            )
            // Tangkap semua sentuhan agar tidak tembus ke layar utama.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        AnimatedContent(
            targetState = state.stage,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "worldStage",
        ) { stage ->
            when (stage) {
                WorldStage.LOGIN -> LoginPager(sound, actions::closeWorld) {
                    LoginStage(state, actions::worldSelectSlot, actions::worldDeleteSlot, actions::worldRenameSlot, actions::closeWorld, sound,
                        onStatus = actions::worldSlotStatus, onEditLook = actions::worldSlotEditLook3d, onEditLook2d = actions::worldSlotEditLook)
                }
                WorldStage.LINKING -> LinkStartStage(actions::worldLinked, sound)
                WorldStage.CREATE -> SaoCharacterCreator(
                    initial = state.draftLook ?: character.look,
                    playerName = state.draftName ?: playerName,
                    isFirstTime = !character.hasCreatedCharacter && !state.fromLogin,
                    onConfirm = actions::saveAvatar,
                    onCancel = actions::cancelCreate,
                    onPlaySound = sound,
                    onPreview3D = actions::worldPreview3D,
                    slotDir = "slot${state.activeSlot}",
                    previewReady = state.draftLook != null,
                )
                WorldStage.MAP -> SaoWorldMapScreen(
                    character = character,
                    playerName = playerName,
                    location = state.location,
                    canReturn = state.mapReturn == WorldStage.FIELD || state.mapReturn == WorldStage.CITY,
                    onGo = actions::worldGo,
                    onBack = actions::worldMapBack,
                    onOpenStatus = actions::worldOpenStatus,
                    onLogout = actions::closeWorld,
                    onPlaySound = sound,
                    onPlay3D = actions::worldPlay3D,
                )
                WorldStage.HUB -> HubStage(
                    state, character, playerName,
                    onEnterField = { actions.worldGo(WorldArea.PLAINS) },
                    onHunt = actions::worldHunt,
                    onBoss = actions::worldBoss,
                    onOpenStatus = actions::worldOpenStatus,
                    onOpenShop = actions::worldOpenShop,
                    onOpenMap = actions::worldOpenMap,
                    onComingSoon = actions::worldComingSoon,
                    onPlaySound = sound,
                )
                WorldStage.CITY -> SaoTownScreen(
                    onOpenPage = actions::worldOpenStatusPage,
                    onToggleMount = actions::worldToggleMount,
                    city = state.city,
                    character = character,
                    playerName = playerName,
                    onOpenShop = actions::worldOpenShopTab,
                    onClaimQuest = actions::worldClaimQuest,
                    onGoArea = actions::worldGo,
                    onArena = actions::worldOpenColosseum,
                    onSavePoint = { actions.worldSavePoint(state.city) },
                    onBoss = actions::worldBoss,
                    onOpenMap = actions::worldOpenMap,
                    onOpenStatus = actions::worldOpenStatus,
                    onBuyMount = actions::worldBuyMount,
                    onSetMount = actions::worldSetMount,
                    onPlaySound = sound,
                    onAdvanceClass = actions::worldAdvanceClass,
                    onLeaveCity = actions::worldLeaveCity,
                    onTeleport = actions::worldTeleport,
                    service = state.service3d,
                    onServiceShown = actions::worldServiceShown,
                    onBack3d = if (state.from3d != null) actions::worldBack3d else null,
                    nav = state.nav,
                    pets = PetActions(actions::worldBuyPet, actions::worldSetPet, actions::worldEvolvePet, actions::worldBuyPetGear),
                    onNavDone = actions::worldNavDone,
                    quests = QuestActions(
                        onGo = { actions.worldQuestGo(it.id) },
                        onReport = { actions.worldQuestReport(it.id) },
                        onAbandon = { actions.worldQuestAbandon(it.id) },
                        onAccept = actions::worldQuestAccept,
                        onClaimSide = actions::worldQuestClaimSide,
                    ),
                    secret = SecretActions(
                        onBuyScroll = actions::worldBuyScroll,
                        onSetSecond = actions::worldSetSecondSkill,
                        onCode = actions::worldSecretCode,
                        onQuizPassed = actions::worldSecretQuizPassed,
                        onAwaken = actions::worldSecretAwaken,
                        onChooseBranch = actions::worldChooseBranch,
                    ),
                )
                WorldStage.FIELD -> SaoFieldScreen(
                    engine = actions.fieldEngine(),
                    character = character,
                    playerName = playerName,
                    notice = state.notice,
                    noticeId = state.noticeId,
                    onOpenMap = actions::worldOpenMap,
                    onOpenShop = { actions.worldGo(state.city) },
                    onOpenStatus = actions::worldOpenStatus,
                    onOpenPage = actions::worldOpenStatusPage,
                    onPlaySound = sound,
                    onToggleMount = actions::worldToggleMount,
                    onQuestGo = { actions.worldQuestGo(it.id) },
                    onQuestReport = { actions.worldQuestReport(it.id) },
                    onQuestAbandon = { actions.worldQuestAbandon(it.id) },
                    areaLabel = state.fieldArea.label.uppercase() + " · F1",
                    onArenaAgain = actions::worldArenaAgain,
                    onArenaExit = actions::worldArenaExit,
                    quests = QuestActions(
                        onGo = { actions.worldQuestGo(it.id) },
                        onReport = { actions.worldQuestReport(it.id) },
                        onAbandon = { actions.worldQuestAbandon(it.id) },
                        onAccept = actions::worldQuestAccept,
                        onClaimSide = actions::worldQuestClaimSide,
                    ),
                )
                WorldStage.COLOSSEUM -> SaoColosseumScreen(
                    character = character,
                    city = state.city,
                    initial = state.arena,
                    onStart = actions::worldArenaStart,
                    onBack = { actions.worldGo(state.city) },
                    onPlaySound = sound,
                )
                WorldStage.SHOP -> SaoShopScreen(
                    initialTab = state.shopTab,
                    tiers = state.city.tiers,
                    title = "${state.city.label} · Market",
                    character = character,
                    onBuyEquipment = actions::shopBuyEquipment,
                    onSellEquipment = actions::shopSellEquipment,
                    onBuyGood = actions::shopBuyGood,
                    onSellGood = actions::shopSellGood,
                    onExchange = actions::shopExchange,
                    onRedeem = actions::shopRedeem,
                    onTopUp = actions::shopTopUp,
                    onClose = actions::shopClose,
                    onPlaySound = sound,
                    city = state.city,
                    playerName = playerName,
                )
                WorldStage.BATTLE -> state.battle?.let {
                    SaoArenaScreen(it, character, playerName, actions::worldBattleAction, actions::worldBattleFinish, sound)
                }
            }
        }
        if (state.statusOpen) {
            SaoStatusWindows(
                character = character,
                playerName = playerName,
                onClose = actions::worldCloseStatus,
                onAllocate = actions::worldAllocateStat,
                onEquip = actions::worldEquip,
                onUnequip = actions::worldUnequip,
                onDismount = { actions.worldSetMount(null) },
                onEditAvatar = actions::worldEditAvatar,
                onPlaySound = sound,
                onOptimize = actions::worldOptimize,
                onSetPet = actions::worldSetPet,
                onSetMount = actions::worldSetMount,
                onEquipPetGear = actions::worldEquipPetGear,
                page = state.statusPage,
                onSetScrollSlot = actions::worldSetScrollSlot,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Login
// ---------------------------------------------------------------------------

@Composable
private fun LoginStage(
    state: WorldState,
    onStart: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onRename: (Int, String) -> Unit,
    onClose: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onStatus: (Int) -> Unit = {},
    onEditLook: (Int) -> Unit = {},
    onEditLook2d: (Int) -> Unit = {},
) {
    val colors = SaoTheme.colors
    var selected by remember(state.activeSlot) { mutableStateOf(state.activeSlot) }
    var menuFor by remember { mutableStateOf<Int?>(null) }
    var dialog by remember { mutableStateOf<Pair<String, Int>?>(null) } // (jenis, slot)
    val chosen = state.slots.getOrNull(selected)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("SAO WORLD", style = SaoTypography.hudClock, color = colors.accent)
                Spacer(Modifier.width(12.dp))
                Text("PILIH AKUN · 1 slot = 1 karakter", style = SaoTypography.hudDate, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(8.dp))
            // Model 3D akun terpilih (kiri) + kartu akun + tombol kanan
            Row(Modifier.fillMaxWidth().weight(1f)) {
            Box(
                Modifier.width(210.dp).fillMaxHeight().clip(CardShape)
                    .background(Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.25f))))
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), CardShape),
            ) {
                if (chosen != null) {
                    Char3dModel(
                        chosen.look.charClass,
                        Modifier.fillMaxSize().padding(top = 6.dp, bottom = 90.dp),
                        autoRotate = true,
                        glow = colors.accent,
                        own = "slot$selected",
                        fallback = { SaoAvatarPortrait(chosen.look, 120.dp, accent = colors.accent) },
                    )
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.35f)).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(chosen.name.ifBlank { "Pemain ${selected + 1}" }.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
                        Text("LV ${chosen.level} · " + chosen.className.ifBlank { chosen.look.charClass.label }, style = SaoTypography.itemCaption, color = colors.accent, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("STATUS", style = SaoTypography.chip, color = Color.White, textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f))
                                    .clickable { onPlaySound(SaoSfx.MENU_OPEN); onStatus(selected) }.padding(vertical = 6.dp))
                            Text("TAMPILAN", style = SaoTypography.chip, color = colors.textOnAccent, textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(colors.accent)
                                    .clickable { onPlaySound(SaoSfx.MENU_OPEN); onEditLook(selected) }.padding(vertical = 6.dp))
                        }
                    }
                    Text("⟲ geser untuk memutar", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.5f), modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp))
                } else {
                    Text("AKUN KOSONG", style = SaoTypography.chip, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.Center))
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until 3) {
                    val slot = state.slots.getOrNull(i)
                    val sel = i == selected
                    Box(Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .clip(CardShape)
                                .background(if (sel) colors.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                .border(if (sel) 2.dp else 1.dp, if (sel) colors.accent else Color.White.copy(alpha = 0.25f), CardShape)
                                .clickable {
                                    onPlaySound(SaoSfx.CLICK)
                                    if (slot == null) {
                                        // Slot kosong: langsung buat karakter baru
                                        selected = i
                                        onStart(i)
                                    } else {
                                        selected = i
                                    }
                                }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("AKUN ${i + 1}", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                            if (slot == null) {
                                Spacer(Modifier.weight(1f))
                                Box(
                                    Modifier.size(56.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.25f)).border(2.dp, colors.accent, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                                Spacer(Modifier.height(6.dp))
                                Text("TAMBAH AKUN", style = SaoTypography.chip, color = Color.White, textAlign = TextAlign.Center)
                                Text("Ketuk untuk membuat karakter", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center)
                                Spacer(Modifier.weight(1f))
                            } else {
                                Char3dModel(
                                    slot.look.charClass,
                                    Modifier.fillMaxWidth().weight(1f),
                                    startAngle = 1,
                                    own = "slot$i",
                                    glow = if (sel) colors.accent else Color.White.copy(alpha = 0.5f),
                                    fallback = { SaoAvatarPortrait(slot.look, 64.dp, accent = colors.accent) },
                                )
                                Text(slot.name.ifBlank { "Pemain ${i + 1}" }.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
                                Text("LV ${slot.level}", style = SaoTypography.itemTitle, color = colors.accent)
                                Text(slot.className.ifBlank { slot.look.charClass.label } + " · " + slot.look.race.label, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (sel) "LINK START ›" else "PILIH",
                                    style = SaoTypography.chip,
                                    color = if (sel) colors.textOnAccent else Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(50))
                                        .background(if (sel) colors.accent else Color.White.copy(alpha = 0.12f))
                                        .clickable { onPlaySound(SaoSfx.MENU_OPEN); selected = i; if (sel) onStart(i) }
                                        .padding(vertical = 6.dp),
                                )
                            }
                        }
                        if (slot != null) {
                            // Menu titik tiga: pengaturan akun (hapus ada di sini, dengan peringatan)
                            Box(Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "Pengaturan akun",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp).clip(CircleShape).clickable { onPlaySound(SaoSfx.CLICK); menuFor = i }.padding(4.dp),
                                )
                                androidx.compose.material3.DropdownMenu(expanded = menuFor == i, onDismissRequest = { menuFor = null }) {
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Status karakter") }, onClick = { menuFor = null; onStatus(i) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Ubah tampilan 3D") }, onClick = { menuFor = null; onEditLook(i) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Ubah tampilan 2D (chibi)") }, onClick = { menuFor = null; onEditLook2d(i) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Lihat akun") }, onClick = { menuFor = null; dialog = "view" to i })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Ganti nama") }, onClick = { menuFor = null; dialog = "rename" to i })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Hapus karakter…", color = Color(0xFFE53935)) }, onClick = { menuFor = null; dialog = "delete" to i })
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(
                Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(146.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.55f), colors.accent.copy(alpha = 0.1f))))
                        .border(2.dp, colors.accent, CircleShape)
                        .clickable {
                            onPlaySound(SaoSfx.MENU_OPEN)
                            onStart(selected)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (chosen == null) "BUAT\nKARAKTER" else "LINK\nSTART", style = SaoTypography.dialogTitle, color = Color.White, textAlign = TextAlign.Center)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.1f))
                        .clickable {
                            onPlaySound(SaoSfx.CLICK)
                            onClose()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("KEMBALI KE LAUNCHER", style = SaoTypography.chip, color = Color.White)
                }
            }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (chosen == null) "Akun kosong: pilih gender, ras dan class. Ras tidak bisa diganti setelahnya."
                else "Ras & class terkunci per akun. Untuk ras lain, buat karakter di akun lain. Ketuk ⋮ untuk pengaturan akun.",
                style = SaoTypography.itemCaption,
                color = Color.White.copy(alpha = 0.6f),
                // ruang untuk tombol OTHER WORLDS di tengah bawah
                modifier = Modifier.padding(bottom = 18.dp),
            )
        }
    }
    dialog?.let { (kind, i) ->
        val slot = state.slots.getOrNull(i)
        var name by remember(i) { mutableStateOf(slot?.name.orEmpty()) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { dialog = null },
            title = {
                Text(
                    when (kind) { "delete" -> "Hapus karakter?"; "rename" -> "Ganti nama"; else -> "Akun ${i + 1}" },
                    style = SaoTypography.dialogTitle,
                )
            },
            text = {
                when (kind) {
                    "delete" -> Text(
                        "Karakter \"${slot?.name?.ifBlank { "Pemain ${i + 1}" }}\" (LV ${slot?.level}) beserta level, item, Gold, pet dan quest akan DIHAPUS PERMANEN dan tidak bisa dikembalikan.",
                        style = SaoTypography.dialogBody,
                    )
                    "rename" -> androidx.compose.material3.OutlinedTextField(value = name, onValueChange = { name = it.take(16) }, singleLine = true, label = { Text("Nama") })
                    else -> Column {
                        Text("Nama: ${slot?.name?.ifBlank { "-" }}", style = SaoTypography.dialogBody)
                        Text("Level: ${slot?.level}", style = SaoTypography.dialogBody)
                        Text("Ras: ${slot?.look?.race?.label}", style = SaoTypography.dialogBody)
                        Text("Kelas: ${slot?.className}", style = SaoTypography.dialogBody)
                        Text("Gold: ${formatAmount(slot?.gold ?: 0)}", style = SaoTypography.dialogBody)
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    when (kind) {
                        "delete" -> { onPlaySound(SaoSfx.ALERT); onDelete(i) }
                        "rename" -> if (name.isNotBlank()) onRename(i, name)
                    }
                    dialog = null
                }) {
                    Text(
                        when (kind) { "delete" -> "HAPUS PERMANEN"; "rename" -> "SIMPAN"; else -> "TUTUP" },
                        color = if (kind == "delete") Color(0xFFE53935) else colors.accent,
                    )
                }
            },
            dismissButton = {
                if (kind != "view") androidx.compose.material3.TextButton(onClick = { dialog = null }) { Text("BATAL") }
            },
        )
    }
}

@Composable
private fun LoginRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.width(110.dp))
        Text(value, style = SaoTypography.itemTitle, color = Color.White)
    }
}

// ---------------------------------------------------------------------------
// Link Start (animasi terowongan cincin)
// ---------------------------------------------------------------------------

@Composable
private fun LinkStartStage(onLinked: () -> Unit, onPlaySound: (SaoSfx) -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2200, easing = LinearEasing))
        onPlaySound(SaoSfx.ALERT)
        onLinked()
    }
    val ringColors = listOf(
        Color(0xFFFF5252), Color(0xFFFFAB40), Color(0xFFFFEB3B), Color(0xFF69F0AE),
        Color(0xFF40C4FF), Color(0xFF7C4DFF), Color(0xFFFF4081),
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            val maxR = size.maxDimension * 0.9f
            for (i in 0 until 14) {
                val phase = ((p * 3f + i / 14f) % 1f)
                val r = maxR * phase * phase
                drawCircle(
                    color = ringColors[i % ringColors.size],
                    radius = r,
                    center = center,
                    alpha = (1f - phase) * 0.9f,
                    style = Stroke(width = 3f + 18f * phase),
                )
            }
            // Kilatan putih di akhir
            if (p > 0.85f) {
                drawRect(Color.White, alpha = ((p - 0.85f) / 0.15f).coerceIn(0f, 1f))
            }
        }
        val textAlpha by animateFloatAsState(if (progress.value < 0.8f) 1f else 0f, tween(200), label = "linkText")
        Text(
            "LINK START",
            style = SaoTypography.hudClock,
            color = Color.White.copy(alpha = textAlpha),
        )
    }
}

// ---------------------------------------------------------------------------
// Hub: Town of Beginnings
// ---------------------------------------------------------------------------

@Composable
private fun HubStage(
    state: WorldState,
    character: CharacterState,
    playerName: String,
    onEnterField: () -> Unit,
    onHunt: () -> Unit,
    onBoss: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenMap: () -> Unit,
    onComingSoon: (String) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TOWN OF BEGINNINGS", style = SaoTypography.panelTitle, color = Color.White)
                Text("FLOOR 1 · SAFE ZONE", style = SaoTypography.itemCaption, color = colors.accent)
            }
            CloseButton {
                onPlaySound(SaoSfx.CLICK)
                onOpenMap()
            }
        }
        Spacer(Modifier.height(14.dp))

        // Kartu pemain
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, colors.accent.copy(alpha = 0.4f), CardShape)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.aincrad.launcher.ui.world.OwnHead(48.dp) { SaoAvatarPortrait(character.look, 48.dp, accent = colors.accent) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(playerName.uppercase(), style = SaoTypography.itemTitle, color = Color.White)
                    Text("${character.race.label} · ${character.className}".uppercase(), style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("LV ${character.level}", style = SaoTypography.itemTitle, color = colors.accent)
                    if (character.levelTier != com.aincrad.launcher.domain.model.LevelTier.NORMAL) {
                        Text(character.levelTier.label.uppercase(), style = SaoTypography.itemCaption, color = Color(character.levelTier.color))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            WorldBar("EXP", character.expFraction, character.expLabel, colors.accent)
            Spacer(Modifier.height(6.dp))
            Row {
                Text("HP ${character.maxHp}", style = SaoTypography.itemCaption, color = SaoPalette.HpGreen, modifier = Modifier.weight(1f))
                Text("ATK ${character.attack}", style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.weight(1f))
                Text("DEF ${character.defense}", style = SaoTypography.itemCaption, color = Color.White, modifier = Modifier.weight(1f))
                Text("GOLD ${formatAmount(character.col)}", style = SaoTypography.itemCaption, color = SaoPalette.HpYellow)
            }
            if (character.statPoints > 0) {
                Spacer(Modifier.height(6.dp))
                Text("${character.statPoints} stat points belum dibagi → buka STATUS", style = SaoTypography.itemCaption, color = colors.accent)
            }
        }

        state.banner?.let { banner ->
            Spacer(Modifier.height(10.dp))
            Text(
                banner,
                style = SaoTypography.itemCaption,
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(colors.accent.copy(alpha = 0.22f))
                    .padding(10.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        // Tombol utama: masuk field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(CardShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF558B2F), Color(0xFF33691E))))
                .border(1.dp, Color(0xFFAED581), CardShape)
                .clickable {
                    onPlaySound(SaoSfx.MENU_OPEN)
                    onEnterField()
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Flag, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("KE FIELD: VERDANT PLAINS", style = SaoTypography.chip, color = Color.White)
                Text(
                    character.currentQuest?.let { "Quest: ${it.title} (${character.questProgress}/${it.count})" } ?: "Jelajah bebas, gather, auto-hunt",
                    style = SaoTypography.itemCaption,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val bossUnlocked = character.level >= BOSS_MIN_LEVEL
        val tiles = listOf(
            HubTile("Arena", "Duel giliran cepat", Icons.Filled.Whatshot, true) { onHunt() },
            HubTile("Floor Boss", if (bossUnlocked) "Tantang penguasa lantai" else "Butuh LV $BOSS_MIN_LEVEL", Icons.Filled.LocalFireDepartment, bossUnlocked) { onBoss() },
            HubTile("Status", "Stat & equipment", Icons.Filled.Person, true) { onOpenStatus() },
            HubTile("Quest", "Segera hadir", Icons.Filled.Flag, true) { onComingSoon("Quest Board") },
            HubTile("Market", "Beli, jual, top up", Icons.Filled.Storefront, true) { onOpenShop() },
            HubTile("World Map", "Pilih tujuan", Icons.AutoMirrored.Filled.Logout, true) { onOpenMap() },
        )
        tiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    HubTileView(tile, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        tile.onClick()
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private data class HubTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun HubTileView(tile: HubTile, modifier: Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Column(
        modifier = modifier
            .aspectRatio(1.9f)
            .clip(CardShape)
            .background(if (tile.enabled) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.03f))
            .border(1.dp, colors.accent.copy(alpha = if (tile.enabled) 0.6f else 0.2f), CardShape)
            .clickable(enabled = tile.enabled, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tile.icon, contentDescription = null, tint = if (tile.enabled) colors.accent else Color.Gray, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Text(tile.title.uppercase(), style = SaoTypography.chip, color = if (tile.enabled) Color.White else Color.Gray)
        Text(tile.subtitle, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.55f), maxLines = 1)
    }
}

// ---------------------------------------------------------------------------
// Battle
// ---------------------------------------------------------------------------

@Composable
private fun BattleStage(
    battle: BattleState,
    skillName: String,
    skillCost: Int,
    onAction: (BattleAction) -> Unit,
    onFinish: (Boolean) -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    val colors = SaoTheme.colors
    val monster = battle.monster
    val shake = remember { Animatable(0f) }
    LaunchedEffect(battle.monsterHp) {
        if (battle.monsterHp < monster.maxHp) {
            shake.snapTo(1f)
            shake.animateTo(0f, tween(250, easing = FastOutSlowInEasing))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(14.dp),
    ) {
        // Kiri: monster
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CardShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, (if (monster.isBoss) SaoPalette.CancelRed else colors.accent).copy(alpha = 0.6f), CardShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(if (monster.isBoss) "FLOOR BOSS" else "ENCOUNTER", style = SaoTypography.sectionLabel, color = if (monster.isBoss) SaoPalette.CancelRed else colors.accent)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(monster.name.uppercase(), style = SaoTypography.panelTitle, color = Color.White, modifier = Modifier.weight(1f))
                Text("LV ${monster.level}", style = SaoTypography.chip, color = SaoPalette.CancelRed)
            }
            Spacer(Modifier.height(8.dp))
            MonsterSilhouette(isBoss = monster.isBoss, shake = shake.value)
            Spacer(Modifier.height(8.dp))
            WorldBar("HP", battle.monsterHp / monster.maxHp.toFloat(), "${battle.monsterHp} / ${monster.maxHp}", SaoPalette.CancelRed)
        }

        Spacer(Modifier.width(12.dp))

        // Kanan: pemain, log, aksi
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight(),
        ) {
            WorldBar("HP", battle.playerHp / battle.playerMaxHp.toFloat(), "${battle.playerHp} / ${battle.playerMaxHp}", hpColorFor((battle.playerHp * 100f / battle.playerMaxHp).toInt()))
            Spacer(Modifier.height(4.dp))
            WorldBar("MP", battle.playerMp / battle.playerMaxMp.toFloat(), "${battle.playerMp} / ${battle.playerMaxMp}", colors.mpBar)
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CardShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(8.dp),
            ) {
                battle.log.takeLast(4).forEachIndexed { i, line ->
                    Text(
                        "› $line",
                        style = SaoTypography.itemCaption,
                        color = Color.White.copy(alpha = 0.5f + 0.5f * (i + 1) / 4f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (battle.result == BattleResult.ONGOING) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionButton("Attack", Icons.Filled.Whatshot, colors.accent, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        onAction(BattleAction.ATTACK)
                    }
                    ActionButton(
                        "$skillName ${skillCost}MP",
                        Icons.Filled.AutoAwesome,
                        if (battle.playerMp >= skillCost) Color(0xFFB388FF) else Color.Gray,
                        Modifier.weight(1f),
                    ) {
                        onPlaySound(SaoSfx.CLICK)
                        onAction(BattleAction.SWORD_SKILL)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionButton("Potion x${battle.potions}", Icons.Filled.Favorite, if (battle.potions > 0) SaoPalette.HpGreen else Color.Gray, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        onAction(BattleAction.POTION)
                    }
                    ActionButton("Flee", Icons.AutoMirrored.Filled.DirectionsRun, SaoPalette.HpYellow, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        onAction(BattleAction.FLEE)
                    }
                }
            } else {
                val (title, tint) = when (battle.result) {
                    BattleResult.VICTORY -> "VICTORY" to SaoPalette.HpGreen
                    BattleResult.DEFEAT -> "DEFEATED" to SaoPalette.CancelRed
                    else -> "ESCAPED" to SaoPalette.HpYellow
                }
                Text(title, style = SaoTypography.panelTitle, color = tint, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionButton("Kembali", Icons.Filled.Flag, colors.accent, Modifier.weight(1f)) {
                        onPlaySound(SaoSfx.CLICK)
                        onFinish(false)
                    }
                    if (battle.result != BattleResult.DEFEAT && !monster.isBoss) {
                        ActionButton("Lagi", Icons.Filled.Whatshot, SaoPalette.HpGreen, Modifier.weight(1f)) {
                            onPlaySound(SaoSfx.CLICK)
                            onFinish(true)
                        }
                    }
                }
            }
        }
    }
}

/** Siluet monster orisinal sederhana. */
@Composable
private fun MonsterSilhouette(isBoss: Boolean, shake: Float) {
    val body = if (isBoss) Color(0xFF8E2424) else Color(0xFF3E5566)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(if (isBoss) 120.dp else 90.dp),
    ) {
        val dx = shake * 14f * (if ((shake * 10).toInt() % 2 == 0) 1 else -1)
        val cx = size.width / 2f + dx
        val h = size.height
        drawOval(body, topLeft = Offset(cx - h * 0.7f, h * 0.25f), size = Size(h * 1.4f, h * 0.7f))
        drawCircle(body, radius = h * 0.28f, center = Offset(cx + h * 0.55f, h * 0.42f))
        drawCircle(Color(0xFFFF5252), radius = h * 0.05f, center = Offset(cx + h * 0.62f, h * 0.36f))
        if (isBoss) {
            drawLine(Color(0xFFFFD54F), Offset(cx - h * 0.2f, h * 0.2f), Offset(cx - h * 0.45f, h * 0.02f), strokeWidth = 6f)
            drawLine(Color(0xFFFFD54F), Offset(cx + h * 0.2f, h * 0.2f), Offset(cx + h * 0.45f, h * 0.02f), strokeWidth = 6f)
        }
        if (shake > 0f) drawCircle(Color.White, radius = h * 0.6f * shake, center = Offset(cx, h * 0.55f), alpha = 0.25f * shake)
    }
}

@Composable
private fun ActionButton(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(CardShape)
            .background(tint.copy(alpha = 0.18f))
            .border(1.dp, tint, CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), style = SaoTypography.chip, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun WorldBar(label: String, fraction: Float, text: String, color: Color) {
    Column {
        Row {
            Text(label, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
            Text(text, style = SaoTypography.itemCaption, color = Color.White)
        }
        Spacer(Modifier.height(2.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(9.dp),
        ) {
            val path = hudBarPath(size, slantRatio = 1.2f)
            drawPath(path, Color.Black.copy(alpha = 0.5f))
            drawRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
            drawPath(path, Color.White.copy(alpha = 0.5f), style = Stroke(1.dp.toPx()))
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.1f))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(20.dp))
    }
}
