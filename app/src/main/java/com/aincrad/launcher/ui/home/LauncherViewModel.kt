package com.aincrad.launcher.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aincrad.launcher.SaoLauncherApp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.core.audio.SoundManager
import com.aincrad.launcher.core.system.HomeApp
import com.aincrad.launcher.core.system.SystemActions
import com.aincrad.launcher.data.repository.AppRepository
import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.data.repository.ContactsRepository
import com.aincrad.launcher.data.repository.DeviceStatusRepository
import com.aincrad.launcher.data.repository.ExpResult
import com.aincrad.launcher.data.settings.FAVORITE_SLOTS
import com.aincrad.launcher.data.settings.LauncherSettings
import com.aincrad.launcher.data.settings.SettingsSnapshot
import com.aincrad.launcher.domain.model.AppCategoryDef
import com.aincrad.launcher.domain.model.AppInfo
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.QuestType
import com.aincrad.launcher.data.repository.QuestUpdate
import com.aincrad.launcher.domain.model.BattleAction
import com.aincrad.launcher.domain.model.BattleEngine
import com.aincrad.launcher.domain.model.BattleResult
import com.aincrad.launcher.domain.model.BatteryStatus
import com.aincrad.launcher.domain.model.Bestiary
import com.aincrad.launcher.domain.model.BuiltInCategories
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.DeviceInfo
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.GestureAction
import com.aincrad.launcher.domain.model.HomeGesture
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.MonsterDef
import com.aincrad.launcher.domain.model.NetworkStatus
import com.aincrad.launcher.domain.model.PartyMember
import com.aincrad.launcher.domain.model.PlayerHudState
import com.aincrad.launcher.domain.model.QuickSkill
import com.aincrad.launcher.domain.model.QuickSkillState
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.ui.components.SaoDialogType
import com.aincrad.launcher.ui.components.SaoMenuCategory
import com.aincrad.launcher.ui.theme.SaoThemeId
import com.aincrad.launcher.ui.world.BOSS_MIN_LEVEL
import com.aincrad.launcher.ui.world.WorldStage
import com.aincrad.launcher.ui.world.WorldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aksi yang dijalankan saat tombol O pada dialog ditekan. */
sealed interface DialogAction {
    data class RemoveFromSlot(val slot: Int) : DialogAction
    data class Uninstall(val packageName: String) : DialogAction
    data object ExitLauncher : DialogAction
    data object Dismiss : DialogAction
}

data class SaoDialogState(
    val type: SaoDialogType,
    val title: String,
    val message: String,
    val showCancel: Boolean,
    val action: DialogAction,
)

/** Action sheet yang sedang terbuka. */
sealed interface SheetState {
    data class AppActions(val app: AppInfo) : SheetState
    data class PickCategory(val app: AppInfo) : SheetState
    data class PickGestureAction(val gesture: HomeGesture) : SheetState
}

data class LauncherUiState(
    val hud: PlayerHudState = PlayerHudState(),
    val battery: BatteryStatus = BatteryStatus(),
    val isMenuOpen: Boolean = false,
    val selectedCategory: SaoMenuCategory? = null,
    val query: String = "",
    val inventoryTabs: List<AppCategoryDef> = emptyList(),
    val inventoryTab: String = BuiltInCategories.ALL,
    val inventoryApps: List<AppInfo> = emptyList(),
    val categoryNames: Map<String, String> = emptyMap(),
    /** Kategori yang bisa diisi aplikasi (tanpa All/Recent). */
    val assignableCategories: List<AppCategoryDef> = emptyList(),
    val categoryAppCounts: Map<String, Int> = emptyMap(),
    val recentNeedsPermission: Boolean = false,
    val isLoadingApps: Boolean = true,
    val skills: List<QuickSkillState> = emptyList(),
    val favorites: List<AppInfo?> = List(FAVORITE_SLOTS) { null },
    val pendingSlot: Int? = null,
    val party: List<PartyMember> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val themeId: SaoThemeId = SaoThemeId.AINCRAD_CLASSIC,
    val playerName: String = "Player",
    val sfxVolume: Float = 0.8f,
    val sfxMuted: Boolean = false,
    val deviceInfo: DeviceInfo? = null,
    val screenTimeTodayMillis: Long? = null,
    val hasUsageAccess: Boolean = false,
    val dialog: SaoDialogState? = null,
    val sheet: SheetState? = null,
    val isCategoryManagerOpen: Boolean = false,
    /** Bertambah setiap kali kolom search harus difokuskan. */
    val searchFocusToken: Int = 0,
    val character: CharacterState = CharacterState(),
    val isCharacterOpen: Boolean = false,
    val contacts: List<PartyMember> = emptyList(),
    val contactsTotal: Int = 0,
    val contactsQuery: String = "",
    val otherLaunchers: List<HomeApp> = emptyList(),
    val gestures: Map<HomeGesture, GestureAction> = emptyMap(),
    val hideNavBar: Boolean = false,
    val hideStatusBar: Boolean = false,
    val world: WorldState? = null,
)

/** State lokal UI yang tidak berasal dari repository. */
private data class LocalState(
    val isMenuOpen: Boolean = false,
    val selectedCategory: SaoMenuCategory? = null,
    val query: String = "",
    val inventoryTab: String = BuiltInCategories.ALL,
    val pendingSlot: Int? = null,
    val dialog: SaoDialogState? = null,
    val sheet: SheetState? = null,
    val isCategoryManagerOpen: Boolean = false,
    val searchFocusToken: Int = 0,
    val wifiEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val party: List<PartyMember> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val deviceInfo: DeviceInfo? = null,
    val screenTimeTodayMillis: Long? = null,
    val hasUsageAccess: Boolean = false,
    val recentPackages: List<String> = emptyList(),
    val isCharacterOpen: Boolean = false,
    val allContacts: List<PartyMember> = emptyList(),
    val contactsQuery: String = "",
    val otherLaunchers: List<HomeApp> = emptyList(),
    val world: WorldState? = null,
)

private data class DeviceSnapshot(
    val battery: BatteryStatus = BatteryStatus(),
    val ramUsage: Float = 0f,
    val network: NetworkStatus = NetworkStatus(),
    val torchOn: Boolean = false,
)

class LauncherViewModel(
    private val soundManager: SoundManager,
    private val appRepository: AppRepository,
    private val deviceStatus: DeviceStatusRepository,
    private val contacts: ContactsRepository,
    private val settings: LauncherSettings,
    private val systemActions: SystemActions,
    private val characterRepo: CharacterRepository,
) : ViewModel() {

    private val local = MutableStateFlow(LocalState())

    private val device = combine(
        deviceStatus.battery.onStart { emit(BatteryStatus()) },
        deviceStatus.ramUsage.onStart { emit(0f) },
        deviceStatus.network.onStart { emit(NetworkStatus()) },
        systemActions.torchOn,
    ) { battery, ram, network, torch -> DeviceSnapshot(battery, ram, network, torch) }

    private val profile = combine(settings.settings, characterRepo.character) { s, c -> s to c }

    val uiState: StateFlow<LauncherUiState> = combine(
        local,
        appRepository.apps,
        appRepository.isLoaded,
        profile,
        device,
    ) { l, apps, loaded, (s, c), d -> buildState(l, apps, loaded, s, c, d) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LauncherUiState())

    init {
        viewModelScope.launch {
            settings.settings.collect {
                soundManager.masterVolume = it.sfxVolume
                soundManager.isMuted = it.sfxMuted
            }
        }
        refreshSystemState()
    }

    // ------------------------------------------------------------------ audio

    fun playSound(sfx: SaoSfx) = soundManager.play(sfx)

    // ------------------------------------------------------------------ menu

    fun openMenu(category: SaoMenuCategory? = null) {
        local.update { it.copy(isMenuOpen = true, selectedCategory = category ?: it.selectedCategory) }
        category?.let { refreshFor(it) }
    }

    /** Buka Inventory dan fokuskan search. */
    fun openSearch() {
        local.update {
            it.copy(
                isMenuOpen = true,
                selectedCategory = SaoMenuCategory.INVENTORY,
                inventoryTab = BuiltInCategories.ALL,
                searchFocusToken = it.searchFocusToken + 1,
            )
        }
    }

    fun openRecentApps() {
        local.update { it.copy(isMenuOpen = true, selectedCategory = SaoMenuCategory.INVENTORY, inventoryTab = BuiltInCategories.RECENT, query = "") }
        refreshRecent()
    }

    fun closeMenu() {
        local.update { it.copy(isMenuOpen = false, selectedCategory = null, query = "", pendingSlot = null, contactsQuery = "") }
    }

    fun onSelectCategory(category: SaoMenuCategory) {
        local.update {
            val next = if (it.selectedCategory == category) null else category
            it.copy(selectedCategory = next, pendingSlot = if (next == SaoMenuCategory.INVENTORY) it.pendingSlot else null)
        }
        refreshFor(category)
    }

    private fun refreshFor(category: SaoMenuCategory) {
        when (category) {
            SaoMenuCategory.PROFILE -> refreshProfileData()
            SaoMenuCategory.INVENTORY -> refreshRecent()
            SaoMenuCategory.PARTY -> refreshParty()
            SaoMenuCategory.SKILLS, SaoMenuCategory.SYSTEM -> refreshSystemState()
            SaoMenuCategory.CONTACTS -> refreshContacts()
        }
    }

    /** Gesture di layar utama (saat menu tertutup). */
    fun onHomeGesture(gesture: HomeGesture) {
        val action = uiState.value.gestures[gesture] ?: GestureAction.NONE
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_MENU -> openMenu()
            GestureAction.OPEN_SEARCH -> openSearch()
            GestureAction.RECENT_APPS -> openRecentApps()
            GestureAction.CHARACTER -> openCharacter()
            GestureAction.SAO_WORLD -> openWorld()
            GestureAction.SKILLS -> openMenu(SaoMenuCategory.SKILLS)
            GestureAction.PARTY -> openMenu(SaoMenuCategory.PARTY)
            GestureAction.CONTACTS -> openMenu(SaoMenuCategory.CONTACTS)
            GestureAction.SYSTEM -> openMenu(SaoMenuCategory.SYSTEM)
            GestureAction.FLASHLIGHT -> if (!systemActions.toggleTorch()) showInfo("Senter tidak tersedia.")
            GestureAction.CAMERA -> if (!systemActions.openCamera()) showInfo("Kamera tidak tersedia.")
        }
    }

    /** @return true bila event Back dikonsumsi (launcher tidak pernah keluar). */
    fun onBack(): Boolean {
        val s = local.value
        when {
            s.dialog != null -> local.update { it.copy(dialog = null) }
            s.sheet != null -> local.update { it.copy(sheet = null) }
            s.isCategoryManagerOpen -> local.update { it.copy(isCategoryManagerOpen = false) }
            s.isCharacterOpen -> local.update { it.copy(isCharacterOpen = false) }
            s.world != null -> onWorldBack(s.world)
            s.pendingSlot != null -> local.update { it.copy(pendingSlot = null, selectedCategory = SaoMenuCategory.SKILLS) }
            s.selectedCategory != null -> local.update { it.copy(selectedCategory = null, query = "") }
            s.isMenuOpen -> closeMenu()
        }
        return true
    }

    /** Tombol Home ditekan saat launcher sudah di depan. */
    fun onHomePressed() {
        local.update { it.copy(dialog = null, sheet = null, isCharacterOpen = false, isCategoryManagerOpen = false) }
        closeMenu()
    }

    fun onResume() {
        refreshSystemState()
        local.value.selectedCategory?.let { refreshFor(it) }
    }

    // ------------------------------------------------------------------ inventory

    fun onQueryChange(query: String) = local.update { it.copy(query = query) }

    fun onTabSelect(tab: String) {
        local.update { it.copy(inventoryTab = tab) }
        if (tab == BuiltInCategories.RECENT) refreshRecent()
    }

    fun onAppClick(app: AppInfo) {
        val slot = local.value.pendingSlot
        if (slot != null) {
            viewModelScope.launch { settings.setFavorite(slot, app.key) }
            local.update { it.copy(pendingSlot = null, selectedCategory = SaoMenuCategory.SKILLS, query = "") }
            return
        }
        launchApp(app)
    }

    fun onAppLongClick(app: AppInfo) = local.update { it.copy(sheet = SheetState.AppActions(app)) }

    fun dismissSheet() = local.update { it.copy(sheet = null) }

    /** Pilihan dari action sheet. */
    fun onSheetSelect(optionId: String) {
        when (val sheet = local.value.sheet) {
            is SheetState.AppActions -> onAppAction(sheet.app, optionId)
            is SheetState.PickCategory -> {
                local.update { it.copy(sheet = null) }
                val target = if (optionId == OPTION_AUTO) null else optionId
                viewModelScope.launch { settings.setAppCategory(sheet.app.key, target) }
            }
            is SheetState.PickGestureAction -> {
                local.update { it.copy(sheet = null) }
                val action = GestureAction.entries.firstOrNull { it.name == optionId } ?: return
                viewModelScope.launch { settings.setGesture(sheet.gesture, action) }
            }
            null -> Unit
        }
    }

    private fun onAppAction(app: AppInfo, optionId: String) {
        when (optionId) {
            OPTION_OPEN -> {
                local.update { it.copy(sheet = null) }
                launchApp(app)
            }
            OPTION_SLOT -> {
                local.update { it.copy(sheet = null) }
                assignToFirstEmptySlot(app.key)
            }
            OPTION_CATEGORY -> local.update { it.copy(sheet = SheetState.PickCategory(app)) }
            OPTION_INFO -> {
                local.update { it.copy(sheet = null) }
                requireAvailable(systemActions.openAppInfo(app.packageName))
            }
            OPTION_UNINSTALL -> {
                local.update { it.copy(sheet = null) }
                showDialog(
                    type = SaoDialogType.ALERT,
                    title = "Alert",
                    message = "Buang item \"${app.label}\" dari Inventory?\n(uninstall aplikasi)",
                    action = DialogAction.Uninstall(app.packageName),
                )
            }
        }
    }

    fun openCategoryManager() = local.update { it.copy(isCategoryManagerOpen = true) }

    fun closeCategoryManager() = local.update { it.copy(isCategoryManagerOpen = false) }

    fun addCategory(name: String) {
        viewModelScope.launch {
            val id = settings.addCategory(name)
            local.update { it.copy(inventoryTab = id) }
        }
    }

    fun renameCategory(id: String, name: String) {
        viewModelScope.launch { settings.renameCategory(id, name) }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch { settings.deleteCategory(id) }
        local.update { if (it.inventoryTab == id) it.copy(inventoryTab = BuiltInCategories.ALL) else it }
    }

    // ------------------------------------------------------------------ skills

    fun onSkillClick(skill: QuickSkill) {
        val ok = when (skill) {
            QuickSkill.WIFI -> systemActions.toggleWifi()
            QuickSkill.BLUETOOTH -> systemActions.toggleBluetooth()
            QuickSkill.FLASHLIGHT -> systemActions.toggleTorch()
            QuickSkill.CAMERA -> systemActions.openCamera().also { if (it) closeMenu() }
            QuickSkill.CALCULATOR -> systemActions.openCalculator().also { if (it) closeMenu() }
            QuickSkill.MUSIC -> systemActions.openMusic().also { if (it) closeMenu() }
        }
        if (!ok) showInfo("Skill \"${skill.label}\" belum bisa digunakan di perangkat ini.")
        refreshSystemState()
    }

    fun onFavoriteClick(app: AppInfo) = launchApp(app)

    fun onFavoriteLongClick(slot: Int, app: AppInfo) {
        showDialog(
            type = SaoDialogType.MESSAGE,
            title = "Sword Skill",
            message = "Lepas \"${app.label}\" dari slot ${slot + 1}?",
            action = DialogAction.RemoveFromSlot(slot),
        )
    }

    /** Slot kosong ditekan: buka Inventory dalam mode pilih item. */
    fun onEmptySlotClick(slot: Int) {
        local.update { it.copy(pendingSlot = slot, selectedCategory = SaoMenuCategory.INVENTORY, inventoryTab = BuiltInCategories.ALL, query = "") }
    }

    // ------------------------------------------------------------------ party & contacts

    fun onContactsPermissionResult(granted: Boolean) {
        local.update { it.copy(hasContactsPermission = granted) }
        if (granted) {
            refreshParty()
            refreshContacts()
        } else {
            showInfo("Tanpa izin kontak, Party dan Contacts tidak bisa menampilkan daftar.")
        }
    }

    fun callMember(member: PartyMember) {
        val phone = member.phone ?: return showInfo("${member.name} tidak punya nomor telepon.")
        if (!systemActions.dial(phone)) showInfo("Tidak ada aplikasi telepon.")
    }

    fun messageMember(member: PartyMember) {
        val phone = member.phone ?: return showInfo("${member.name} tidak punya nomor telepon.")
        if (!systemActions.sendSms(phone)) showInfo("Tidak ada aplikasi pesan.")
    }

    fun whatsAppMember(member: PartyMember) {
        val phone = member.phone ?: return showInfo("${member.name} tidak punya nomor telepon.")
        if (!systemActions.openWhatsAppChat(phone)) showInfo("Gagal membuka WhatsApp.")
    }

    fun openWhatsApp() = runChannel(systemActions.openWhatsApp(), "WhatsApp")
    fun openTelegram() = runChannel(systemActions.openTelegram(), "Telegram")
    fun openMessages() = runChannel(systemActions.openMessages(), "Pesan")

    private fun runChannel(ok: Boolean, name: String) {
        if (ok) closeMenu() else showInfo("$name tidak terpasang.")
    }

    fun onContactsQueryChange(query: String) = local.update { it.copy(contactsQuery = query) }

    fun openContactsApp() = requireAvailable(systemActions.openContactsApp())

    fun addNewContact() = requireAvailable(systemActions.addNewContact())

    // ------------------------------------------------------------------ profile & system

    fun setPlayerName(name: String) {
        viewModelScope.launch { settings.setPlayerName(name) }
    }

    fun setTheme(themeId: SaoThemeId) {
        viewModelScope.launch { settings.setTheme(themeId) }
    }

    fun setSfxVolume(volume: Float) {
        soundManager.masterVolume = volume
        viewModelScope.launch { settings.setSfxVolume(volume) }
    }

    fun setSfxMuted(muted: Boolean) {
        soundManager.isMuted = muted
        viewModelScope.launch { settings.setSfxMuted(muted) }
    }

    fun setHideNavBar(hide: Boolean) {
        viewModelScope.launch { settings.setHideNavBar(hide) }
    }

    fun setHideStatusBar(hide: Boolean) {
        viewModelScope.launch { settings.setHideStatusBar(hide) }
    }

    fun onGestureSettingClick(gesture: HomeGesture) = local.update { it.copy(sheet = SheetState.PickGestureAction(gesture)) }

    fun openUsageAccess() = requireAvailable(systemActions.openUsageAccessSettings())
    fun openBatterySettings() = requireAvailable(systemActions.openBatterySettings())
    fun openWallpaperPicker() = requireAvailable(systemActions.openWallpaperPicker())
    fun openAndroidSettings() = requireAvailable(systemActions.openAndroidSettings())

    fun openNotifications() {
        showInfo(
            "Android tidak mengizinkan launcher pihak ketiga membuka panel notifikasi.\n\n" +
                "Usap dari tepi paling atas layar untuk membuka notifikasi " +
                "(jika status bar disembunyikan, usap 2x).",
        )
    }

    fun showSystemGestureGuide() {
        showInfo(
            "HyperOS mengunci gesture layar penuh ke launcher bawaan Xiaomi.\n\n" +
                "Tanpa root:\n" +
                "1. Pasang aplikasi gesture dari Play Store (mis. Edge Gestures / Ubikitouch) untuk Back dan Home di semua aplikasi.\n" +
                "2. Di SAO Launcher, aktifkan \"Sembunyikan Nav Bar\" agar layar utama penuh.\n\n" +
                "Menyembunyikan nav bar di semua aplikasi butuh perintah ADB " +
                "(settings put global force_fsg_nav_bar 1) dan Developer Options; matikan lagi setelahnya agar aplikasi bank tetap aman.",
        )
    }

    fun requestExitLauncher() {
        showDialog(
            type = SaoDialogType.ALERT,
            title = "Logout",
            message = "Keluar dari Aincrad?\n\nTekan O untuk membuka pengaturan Launcher/Aplikasi Home default, " +
                "lalu pilih launcher bawaan HP kamu.",
            action = DialogAction.ExitLauncher,
        )
    }

    fun openOtherLauncher(app: HomeApp) {
        if (systemActions.openLauncher(app)) closeMenu() else showInfo("Gagal membuka ${app.label}.")
    }

    // ------------------------------------------------------------------ character

    fun openCharacter() = local.update { it.copy(isCharacterOpen = true) }

    fun closeCharacter() = local.update { it.copy(isCharacterOpen = false) }

    fun allocateStat(stat: StatType) {
        viewModelScope.launch { characterRepo.allocateStat(stat) }
    }

    fun equipItem(itemId: String) {
        viewModelScope.launch { characterRepo.equip(itemId)?.let { showInfo(it) } }
    }

    fun unequip(slot: EquipSlot) {
        viewModelScope.launch { characterRepo.unequip(slot) }
    }

    fun claimDailyBonus() {
        viewModelScope.launch {
            val reward = characterRepo.claimDailyBonus()
            if (reward == null) {
                showInfo("Bonus harian sudah diklaim. Kembali besok!")
            } else {
                soundManager.play(SaoSfx.ALERT)
                val levelText = if (reward.levelsGained > 0) "\n\nLEVEL UP!  LV ${reward.newLevel}" else ""
                showInfo("Daily Login Bonus\n+${reward.exp} EXP  ·  +${reward.col} COL$levelText")
            }
        }
    }

    private fun announceLevelUp(result: ExpResult?) {
        if (result == null || result.levelsGained <= 0) return
        soundManager.play(SaoSfx.ALERT)
        showDialog(
            type = SaoDialogType.MESSAGE,
            title = "Level Up",
            message = "Selamat! Kamu naik ke LV ${result.newLevel}.\n+${result.levelsGained * CharacterState.POINTS_PER_LEVEL} stat points.\n\nBuka Character Status untuk membagi poin.",
            action = DialogAction.Dismiss,
            showCancel = false,
        )
    }

    // ------------------------------------------------------------------ SAO World

    fun openWorld() {
        closeMenu()
        local.update { it.copy(world = WorldState(stage = WorldStage.LOGIN)) }
    }

    fun worldLinkStart() = updateWorld { it.copy(stage = WorldStage.LINKING) }

    /** Animasi Link Start selesai: klaim bonus login harian otomatis. */
    fun worldLinked() {
        viewModelScope.launch {
            val created = characterRepo.character.first().hasCreatedCharacter
            val reward = characterRepo.claimDailyBonus()
            val banner = when {
                reward == null -> "Selamat datang kembali di Aincrad."
                reward.levelsGained > 0 -> "Daily Login Bonus: +${reward.exp} EXP, +${reward.col} COL. LEVEL UP! LV ${reward.newLevel}"
                else -> "Daily Login Bonus: +${reward.exp} EXP, +${reward.col} COL."
            }
            updateWorld { it.copy(stage = if (created) WorldStage.HUB else WorldStage.CREATE, banner = banner) }
        }
    }

    /** Dari Character Status: buka Character Creation saja. */
    fun editAvatar() {
        closeMenu()
        local.update { it.copy(isCharacterOpen = false, world = WorldState(stage = WorldStage.CREATE, createOnly = true)) }
    }

    fun saveAvatar(look: AvatarLook) {
        val createOnly = local.value.world?.createOnly == true
        viewModelScope.launch {
            characterRepo.saveAvatar(look)
            if (createOnly) {
                closeWorld()
                openCharacter()
            } else {
                updateWorld { it.copy(stage = WorldStage.HUB) }
            }
        }
    }

    fun cancelCreate() {
        if (local.value.world?.createOnly == true) {
            closeWorld()
            openCharacter()
        } else {
            updateWorld { it.copy(stage = WorldStage.HUB) }
        }
    }

    fun worldHunt() {
        viewModelScope.launch {
            val c = characterRepo.character.first()
            startBattle(c, Bestiary.randomFor(c.level))
        }
    }

    fun worldBoss() {
        viewModelScope.launch {
            val c = characterRepo.character.first()
            if (c.level < BOSS_MIN_LEVEL) {
                showInfo("Floor Boss butuh LV $BOSS_MIN_LEVEL. Hunt dulu untuk naik level.")
                return@launch
            }
            startBattle(c, Bestiary.boss)
        }
    }

    private fun startBattle(c: CharacterState, monster: MonsterDef) {
        updateWorld { it.copy(stage = WorldStage.BATTLE, battle = BattleEngine.start(c, monster), banner = null) }
    }

    fun worldBattleAction(action: BattleAction) {
        viewModelScope.launch {
            val c = characterRepo.character.first()
            val battle = local.value.world?.battle ?: return@launch
            val next = BattleEngine.act(battle, c, action)
            updateWorld { it.copy(battle = next) }
            if (battle.result == BattleResult.ONGOING && next.result == BattleResult.VICTORY) {
                soundManager.play(SaoSfx.ALERT)
                characterRepo.addCol(next.monster.col)
                next.droppedItemId?.let { characterRepo.grantItem(it) }
                announceLevelUp(characterRepo.addExp(next.monster.exp))
            }
        }
    }

    fun worldBattleFinish(huntAgain: Boolean) {
        val battle = local.value.world?.battle
        val banner = if (battle == null) null else when (battle.result) {
            BattleResult.VICTORY -> buildString {
                append("Menang melawan ${battle.monster.name}: +${battle.monster.exp} EXP, +${battle.monster.col} COL.")
                battle.droppedItemId?.let { append(" Drop: ${ItemCatalog.get(it)?.name}. Pasang di STATUS.") }
            }
            BattleResult.DEFEAT -> "Kalah... Perkuat stat & equipment sebelum mencoba lagi."
            BattleResult.FLED -> "Kamu kabur ke kota."
            else -> null
        }
        if (huntAgain) {
            worldHunt()
        } else {
            updateWorld { it.copy(stage = WorldStage.HUB, battle = null, banner = banner) }
        }
    }

    // ---------------- Field real-time ----------------

    fun worldEnterField() = updateWorld { it.copy(stage = WorldStage.FIELD, banner = null) }

    fun worldExitField() = updateWorld { it.copy(stage = WorldStage.HUB, banner = "Kembali ke Town of Beginnings.") }

    private fun fieldNotice(text: String) = updateWorld { it.copy(notice = text, noticeId = it.noticeId + 1) }

    private fun fieldLevelUp(result: ExpResult?) {
        if (result == null || result.levelsGained <= 0) return
        soundManager.play(SaoSfx.ALERT)
        fieldNotice("LEVEL UP!  LV ${result.newLevel}  ·  +${result.levelsGained * CharacterState.POINTS_PER_LEVEL} stat points")
    }

    fun fieldKill(monster: MonsterDef, dropItemId: String?) {
        viewModelScope.launch {
            characterRepo.addCol(monster.col)
            val exp = characterRepo.addExp(monster.exp)
            if (dropItemId != null && characterRepo.grantItem(dropItemId)) {
                fieldNotice("Item drop: ${ItemCatalog.get(dropItemId)?.name}! Pasang di Status.")
            }
            fieldLevelUp(exp)
            handleQuest(characterRepo.reportQuestAction(QuestType.KILL, monster.id))
        }
    }

    fun fieldGather(nodeType: String) {
        val item = if (nodeType == "herb") BagItems.HERB else BagItems.COPPER_ORE
        viewModelScope.launch {
            characterRepo.changeBag(item, 1)
            handleQuest(characterRepo.reportQuestAction(QuestType.GATHER, nodeType))
        }
    }

    fun fieldConsume(itemId: String) {
        viewModelScope.launch { characterRepo.changeBag(itemId, -1) }
    }

    fun fieldDeath() = fieldNotice("HP habis! Kamu akan bangkit di gerbang kota.")

    private fun handleQuest(update: QuestUpdate?) {
        update ?: return
        if (update.completed) {
            soundManager.play(SaoSfx.ALERT)
            val extra = buildString {
                update.quest.rewardItemId?.let { append(" + ${ItemCatalog.get(it)?.name}") }
                update.quest.rewardBag.forEach { (id, n) -> append(" + ${n}x ${BagItems.names[id]}") }
            }
            fieldNotice("QUEST SELESAI: ${update.quest.title}\n+${update.quest.rewardExp} EXP, +${update.quest.rewardCol} COL$extra")
            fieldLevelUp(update.exp)
        }
    }

    fun worldComingSoon(feature: String) = showInfo("$feature segera hadir di update berikutnya.")

    fun worldOpenStatus() = openCharacter()

    fun closeWorld() = local.update { it.copy(world = null) }

    private fun onWorldBack(world: WorldState) {
        when (world.stage) {
            WorldStage.BATTLE -> if (world.battle?.result == BattleResult.ONGOING) {
                worldBattleAction(BattleAction.FLEE)
            } else {
                worldBattleFinish(false)
            }
            WorldStage.LINKING -> Unit
            WorldStage.FIELD -> worldExitField()
            WorldStage.CREATE -> if (world.createOnly) cancelCreate() else Unit
            else -> closeWorld()
        }
    }

    private fun updateWorld(transform: (WorldState) -> WorldState) {
        local.update { s -> s.world?.let { s.copy(world = transform(it)) } ?: s }
    }

    // ------------------------------------------------------------------ dialog

    fun onDialogConfirm() {
        val dialog = local.value.dialog ?: return
        local.update { it.copy(dialog = null) }
        when (val action = dialog.action) {
            is DialogAction.RemoveFromSlot -> viewModelScope.launch { settings.setFavorite(action.slot, null) }
            is DialogAction.Uninstall -> requireAvailable(systemActions.uninstall(action.packageName))
            DialogAction.ExitLauncher -> {
                closeMenu()
                requireAvailable(systemActions.openDefaultLauncherSettings())
            }
            DialogAction.Dismiss -> Unit
        }
    }

    fun onDialogDismiss() = local.update { it.copy(dialog = null) }

    private fun assignToFirstEmptySlot(appKey: String) {
        val favorites = uiState.value.favorites
        if (favorites.any { it?.key == appKey }) return showInfo("Item ini sudah ada di slot Sword Skill.")
        val slot = favorites.indexOfFirst { it == null }
        if (slot < 0) return showInfo("Semua slot Sword Skill penuh. Tekan lama sebuah slot untuk melepasnya.")
        viewModelScope.launch { settings.setFavorite(slot, appKey) }
    }

    private fun requireAvailable(ok: Boolean) {
        if (!ok) showInfo("Pengaturan ini tidak tersedia di perangkat ini.")
    }

    private fun showInfo(message: String) {
        showDialog(SaoDialogType.MESSAGE, "Message", message, DialogAction.Dismiss, showCancel = false)
    }

    private fun showDialog(
        type: SaoDialogType,
        title: String,
        message: String,
        action: DialogAction,
        showCancel: Boolean = true,
    ) {
        local.update { it.copy(dialog = SaoDialogState(type, title, message, showCancel, action)) }
    }

    // ------------------------------------------------------------------ helper

    private fun launchApp(app: AppInfo) {
        if (appRepository.launchApp(app)) {
            closeMenu()
            viewModelScope.launch { announceLevelUp(characterRepo.onAppLaunched()) }
        } else {
            showInfo("Gagal membuka ${app.label}.")
            appRepository.refresh()
        }
    }

    private fun refreshSystemState() {
        local.update {
            it.copy(
                wifiEnabled = systemActions.isWifiEnabled(),
                bluetoothEnabled = systemActions.isBluetoothEnabled(),
                hasContactsPermission = contacts.hasPermission(),
                hasUsageAccess = deviceStatus.hasUsageAccess(),
            )
        }
        viewModelScope.launch {
            val launchers = withContext(Dispatchers.IO) { runCatching { systemActions.otherLaunchers() }.getOrDefault(emptyList()) }
            local.update { it.copy(otherLaunchers = launchers) }
        }
    }

    private fun refreshRecent() {
        viewModelScope.launch {
            val (access, recent) = withContext(Dispatchers.IO) {
                val has = deviceStatus.hasUsageAccess()
                has to if (has) deviceStatus.recentPackages() else emptyList()
            }
            local.update { it.copy(hasUsageAccess = access, recentPackages = recent) }
        }
    }

    private fun refreshContacts() {
        viewModelScope.launch {
            val granted = contacts.hasPermission()
            val all = if (granted) contacts.loadAllContacts() else emptyList()
            local.update { it.copy(hasContactsPermission = granted, allContacts = all) }
        }
    }

    private fun refreshProfileData() {
        viewModelScope.launch {
            val (info, screenTime, access) = withContext(Dispatchers.IO) {
                Triple(deviceStatus.deviceInfo(), deviceStatus.screenTimeTodayMillis(), deviceStatus.hasUsageAccess())
            }
            local.update { it.copy(deviceInfo = info, screenTimeTodayMillis = screenTime, hasUsageAccess = access) }
        }
    }

    private fun refreshParty() {
        viewModelScope.launch {
            val granted = contacts.hasPermission()
            val members = if (granted) contacts.loadParty() else emptyList()
            local.update { it.copy(hasContactsPermission = granted, party = members) }
        }
    }

    private fun buildState(
        l: LocalState,
        rawApps: List<AppInfo>,
        loaded: Boolean,
        s: SettingsSnapshot,
        c: CharacterState,
        d: DeviceSnapshot,
    ): LauncherUiState {
        // Kategori efektif per aplikasi
        val customIds = s.customCategories.map { it.id }.toSet()
        val apps = rawApps.map { app ->
            val override = s.appCategoryOverrides[app.key]
            val valid = override != null && (override in customIds || BuiltInCategories.defaults.any { it.id == override })
            if (valid) app.copy(category = override!!) else app
        }
        val counts = apps.groupingBy { it.category }.eachCount()

        val builtIns = BuiltInCategories.defaults.map { def -> def.copy(name = s.categoryRenames[def.id] ?: def.name) }
        val categoryNames = (builtIns + s.customCategories).associate { it.id to it.name }
        val assignable = builtIns.filter { it.id !in BuiltInCategories.virtual } + s.customCategories
        val tabs = builtIns.filter { it.id in BuiltInCategories.virtual || (counts[it.id] ?: 0) > 0 } + s.customCategories
        val tab = if (tabs.any { it.id == l.inventoryTab }) l.inventoryTab else BuiltInCategories.ALL

        val q = l.query.trim()
        val base = when (tab) {
            BuiltInCategories.ALL -> apps
            BuiltInCategories.RECENT -> {
                val byPkg = apps.groupBy { it.packageName }
                l.recentPackages.mapNotNull { byPkg[it]?.firstOrNull() }
            }
            else -> apps.filter { it.category == tab }
        }
        val filtered = base
            .asSequence()
            .filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
            .let { seq -> if (q.isEmpty()) seq.toList() else seq.sortedByDescending { it.label.startsWith(q, ignoreCase = true) }.toList() }

        val byKey = apps.associateBy { it.key }
        val favorites = List(FAVORITE_SLOTS) { i -> s.favoriteKeys.getOrNull(i)?.let(byKey::get) }

        val cq = l.contactsQuery.trim()
        val contactList = if (cq.isEmpty()) {
            l.allContacts
        } else {
            val digits = cq.filter { it.isDigit() }
            l.allContacts.filter { m ->
                m.name.contains(cq, ignoreCase = true) ||
                    (digits.isNotEmpty() && m.phone?.filter { it.isDigit() }?.contains(digits) == true)
            }
        }

        return LauncherUiState(
            hud = PlayerHudState(
                playerName = s.playerName,
                level = c.level,
                batteryPercent = d.battery.percent,
                isCharging = d.battery.isCharging,
                ramUsageFraction = d.ramUsage,
                signalLevel = d.network.signalLevel,
                isWifiConnected = d.network.isWifi,
                networkLabel = d.network.label,
                avatar = c.look,
            ),
            battery = d.battery,
            isMenuOpen = l.isMenuOpen,
            selectedCategory = l.selectedCategory,
            query = l.query,
            inventoryTabs = tabs,
            inventoryTab = tab,
            inventoryApps = filtered,
            categoryNames = categoryNames,
            assignableCategories = assignable,
            categoryAppCounts = counts,
            recentNeedsPermission = !l.hasUsageAccess,
            isLoadingApps = !loaded,
            skills = listOf(
                QuickSkillState(QuickSkill.WIFI, isActive = l.wifiEnabled || d.network.isWifi),
                QuickSkillState(QuickSkill.BLUETOOTH, isActive = l.bluetoothEnabled),
                QuickSkillState(QuickSkill.FLASHLIGHT, isActive = d.torchOn, isAvailable = systemActions.hasFlash),
                QuickSkillState(QuickSkill.CAMERA),
                QuickSkillState(QuickSkill.CALCULATOR),
                QuickSkillState(QuickSkill.MUSIC),
            ),
            favorites = favorites,
            pendingSlot = l.pendingSlot,
            party = l.party,
            hasContactsPermission = l.hasContactsPermission,
            themeId = s.themeId,
            playerName = s.playerName,
            sfxVolume = s.sfxVolume,
            sfxMuted = s.sfxMuted,
            deviceInfo = l.deviceInfo,
            screenTimeTodayMillis = l.screenTimeTodayMillis,
            hasUsageAccess = l.hasUsageAccess,
            dialog = l.dialog,
            sheet = l.sheet,
            isCategoryManagerOpen = l.isCategoryManagerOpen,
            searchFocusToken = l.searchFocusToken,
            character = c.copy(name = s.playerName),
            isCharacterOpen = l.isCharacterOpen,
            contacts = contactList,
            contactsTotal = l.allContacts.size,
            contactsQuery = l.contactsQuery,
            otherLaunchers = l.otherLaunchers,
            gestures = s.gestures,
            hideNavBar = s.hideNavBar,
            hideStatusBar = s.hideStatusBar,
            world = l.world,
        )
    }

    companion object {
        const val OPTION_OPEN = "open"
        const val OPTION_SLOT = "slot"
        const val OPTION_CATEGORY = "category"
        const val OPTION_INFO = "info"
        const val OPTION_UNINSTALL = "uninstall"
        const val OPTION_AUTO = "__auto__"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SaoLauncherApp
                val c = app.container
                LauncherViewModel(
                    soundManager = c.soundManager,
                    appRepository = c.appRepository,
                    deviceStatus = c.deviceStatusRepository,
                    contacts = c.contactsRepository,
                    settings = c.settings,
                    systemActions = c.systemActions,
                    characterRepo = c.characterRepository,
                )
            }
        }
    }
}
