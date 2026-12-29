package com.aincrad.launcher.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import com.aincrad.launcher.data.settings.LauncherSettings
import com.aincrad.launcher.data.settings.SettingsSnapshot
import com.aincrad.launcher.domain.model.AppCategoryDef
import com.aincrad.launcher.domain.model.AppInfo
import com.aincrad.launcher.domain.model.AvatarLook
import com.aincrad.launcher.domain.model.bestLoadout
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
import kotlin.math.roundToInt
import com.aincrad.launcher.domain.model.CharClass
import com.aincrad.launcher.domain.model.canUse
import com.aincrad.launcher.ui.components.SaoDialogType
import com.aincrad.launcher.ui.components.SaoMenuCategory
import com.aincrad.launcher.ui.theme.SaoThemeId
import com.aincrad.launcher.ui.world.BOSS_MIN_LEVEL
import com.aincrad.launcher.ui.world.WorldStage
import com.aincrad.launcher.ui.world.WorldActions
import com.aincrad.launcher.ui.world.WorldArea
import com.aincrad.launcher.ui.world.QuestNav
import com.aincrad.launcher.ui.world.WorldState
import com.aincrad.launcher.ui.world.ShopTab
import com.aincrad.launcher.domain.model.Mounts
import com.aincrad.launcher.ui.world.field.FieldEngine
import com.aincrad.launcher.ui.world.field.FieldEvents
import com.aincrad.launcher.ui.world.field.startMoba
import com.aincrad.launcher.ui.world.field.glyphName
import com.aincrad.launcher.domain.model.QuestBook
import com.aincrad.launcher.domain.model.RedeemKind
import com.aincrad.launcher.domain.model.TopUpPack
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
    data object OpenAccessibility : DialogAction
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
    data class HomeShortcutActions(val app: AppInfo) : SheetState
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
    val favorites: List<AppInfo?> = emptyList(),
    val pendingSlot: Int? = null,
    val party: List<PartyMember> = emptyList(),
    /** Nama pemain per akun karakter (null = akun kosong). */
    val slotNames: List<String?> = emptyList(),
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
    val organizer: com.aincrad.launcher.data.settings.Organizer = com.aincrad.launcher.data.settings.Organizer(),
    /** Semua aplikasi (untuk daftar sembunyikan) & kontak (untuk filter/folder). */
    val allApps: List<AppInfo> = emptyList(),
    val allContacts: List<PartyMember> = emptyList(),
    val menuCategories: List<SaoMenuCategory> = SaoMenuCategory.entries,
    val contactFolder: String? = null,
    val otherLaunchers: List<HomeApp> = emptyList(),
    val gestures: Map<HomeGesture, GestureAction> = emptyMap(),
    val hideNavBar: Boolean = false,
    val hideStatusBar: Boolean = false,
    val globalGestureNav: Boolean = false,
    val saoApps: Boolean = true,
    val sidebarRight: Boolean = false,
    val honeycomb: Boolean = true,
    val iconScale: Float = 1f,
    val showHint: Boolean = true,
    val homeStyle: com.aincrad.launcher.data.settings.HomeStyle = com.aincrad.launcher.data.settings.HomeStyle(),
    val gesture: com.aincrad.launcher.data.settings.GestureCfg = com.aincrad.launcher.data.settings.GestureCfg(),
    val gestureServiceOn: Boolean = false,
    val isNewsOpen: Boolean = false,
    val newsFromLeft: Boolean = false,
    val world: WorldState? = null,
    val homeShortcuts: List<AppInfo> = emptyList(),
    val pendingHomeAdd: Boolean = false,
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
    val slotNames: List<String?> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val deviceInfo: DeviceInfo? = null,
    val screenTimeTodayMillis: Long? = null,
    val hasUsageAccess: Boolean = false,
    val recentPackages: List<String> = emptyList(),
    val isCharacterOpen: Boolean = false,
    val allContacts: List<PartyMember> = emptyList(),
    val contactsQuery: String = "",
    val contactFolder: String? = null,
    val otherLaunchers: List<HomeApp> = emptyList(),
    val world: WorldState? = null,
    val pendingHomeAdd: Boolean = false,
    val globalGestureNav: Boolean = false,
    val gestureServiceOn: Boolean = false,
    val isNewsOpen: Boolean = false,
    val newsFromLeft: Boolean = false,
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
) : ViewModel(), WorldActions, FieldEvents {

    private val local = MutableStateFlow(LocalState())
    private var engine: FieldEngine? = null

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

    private var saoAppsEnabled = true

    init {
        loadSlotNames()
        viewModelScope.launch { characterRepo.slotFlow.collect { com.aincrad.launcher.ui.world.Char3dFrames.active = "slot$it" } }
        // Quest TEMUI / ANTAR / CARI: maju saat bicara dengan NPC target atau menemukan titik pencarian
        fun compName(id: String) = com.aincrad.launcher.domain.model.Companions.get(id)?.name ?: id
        com.aincrad.launcher.ui.world.PartyHooks.hire = { id, hours ->
            viewModelScope.launch {
                val renew = id in characterRepo.character.first().activeCompanions()
                val err = characterRepo.hireCompanion(id, hours, System.currentTimeMillis())
                if (err != null) showInfo(err) else {
                    soundManager.play(SaoSfx.ALERT)
                    showInfo(if (renew) "Kontrak ${compName(id)} diperpanjang $hours jam." else "${compName(id)} disewa $hours jam dan bergabung dengan party-mu!")
                }
            }
        }
        com.aincrad.launcher.ui.world.PartyHooks.buy = { id ->
            viewModelScope.launch {
                val err = characterRepo.buyCompanion(id, System.currentTimeMillis())
                if (err != null) showInfo(err) else { soundManager.play(SaoSfx.ALERT); showInfo("${compName(id)} bersumpah setia: kini pengawal tetapmu, kontraknya tidak pernah habis.") }
            }
        }
        com.aincrad.launcher.ui.world.PartyHooks.recall = { id ->
            viewModelScope.launch {
                val err = characterRepo.recallCompanion(id, System.currentTimeMillis())
                if (err != null) showInfo(err) else { soundManager.play(SaoSfx.CLICK); showInfo("${compName(id)} kembali ke party.") }
            }
        }
        com.aincrad.launcher.ui.world.PartyHooks.dismiss = { id ->
            viewModelScope.launch { characterRepo.dismissCompanion(id) }
        }
        com.aincrad.launcher.ui.world.PartyHooks.upgrade = { id, slot ->
            viewModelScope.launch {
                val err = characterRepo.upgradeCompanionGear(id, slot, System.currentTimeMillis())
                if (err != null) showInfo(err) else { soundManager.play(SaoSfx.CLICK); showInfo("${com.aincrad.launcher.domain.model.Companions.GEAR_SLOTS[slot]} ${compName(id)} naik tingkat.") }
            }
        }
        // LV 101+ sebelum aturan kenaikan 2×: tambah stat point yang kurang (sekali per karakter)
        viewModelScope.launch {
            characterRepo.character.collect { c -> if (c.level > CharacterState.DOUBLE_GROWTH_LEVEL) characterRepo.migrateDoubleGrowth() }
        }
        // Party lama (sebelum sistem kontrak) dapat kontrak sewa 24 jam
        viewModelScope.launch {
            characterRepo.character.collect { c ->
                if (c.companions.any { it !in c.ownedCompanions && it !in c.companionUntil }) characterRepo.migrateLegacyCompanions(System.currentTimeMillis())
            }
        }
        // Layanan Archos Citadel
        viewModelScope.launch { characterRepo.bankGold.collect { com.aincrad.launcher.ui.world.CityHooks.bankGold = it } }
        com.aincrad.launcher.ui.world.CityHooks.deposit = { amt ->
            viewModelScope.launch {
                val err = characterRepo.bankDeposit(amt)
                if (err != null) showInfo(err) else { soundManager.play(SaoSfx.CLICK); showInfo("Disetor ke Brankas Akun: ${com.aincrad.launcher.domain.model.formatAmount(amt)} Gold.") }
            }
        }
        com.aincrad.launcher.ui.world.CityHooks.withdraw = { amt ->
            viewModelScope.launch {
                val err = characterRepo.bankWithdraw(amt)
                if (err != null) showInfo(err) else { soundManager.play(SaoSfx.CLICK); showInfo("Ditarik dari Brankas Akun: ${com.aincrad.launcher.domain.model.formatAmount(amt)} Gold.") }
            }
        }
        com.aincrad.launcher.ui.world.CityHooks.claimMail = {
            viewModelScope.launch {
                val day = java.time.LocalDate.now().toEpochDay()
                val g = characterRepo.claimDailyMail(day)
                if (g == null) showInfo("Surat hari ini sudah diambil. Kurir Pip datang lagi besok.")
                else { soundManager.play(SaoSfx.ALERT); showInfo("Surat harian dibuka: +${com.aincrad.launcher.domain.model.formatAmount(g)} Gold, 5 HP Potion, 3 MP Potion.") }
            }
        }
        com.aincrad.launcher.ui.world.CityHooks.royalBlessing = {
            viewModelScope.launch {
                val err = characterRepo.claimRoyalBlessing(System.currentTimeMillis(), java.time.LocalDate.now().toEpochDay())
                if (err != null) showInfo(err) else { soundManager.play(SaoSfx.ALERT); showInfo("Berkat Kerajaan aktif 2 jam: EXP +5%, ATK +5%, DEF +5%.") }
            }
        }
        com.aincrad.launcher.ui.world.CityHooks.templeBlessing = {
            viewModelScope.launch {
                val err = characterRepo.buyTempleBlessing(System.currentTimeMillis(), com.aincrad.launcher.ui.world.CityHooks.TEMPLE_COST)
                if (err != null) showInfo(err) else {
                    engine?.let { e -> e.hp = e.maxHp; e.mp = e.maxMp }
                    soundManager.play(SaoSfx.ALERT)
                    showInfo("Berkat Cahaya aktif 1 jam: EXP +10%, DEF +10%. HP & MP dipulihkan penuh.")
                }
            }
        }
        com.aincrad.launcher.ui.world.QuestHooks.talk = { key ->
            viewModelScope.launch {
                handleQuest(characterRepo.reportQuestAction(com.aincrad.launcher.domain.model.QuestType.MEET, key) +
                    characterRepo.reportQuestAction(com.aincrad.launcher.domain.model.QuestType.DELIVER, key))
            }
        }
        com.aincrad.launcher.ui.world.QuestHooks.find = { spot ->
            viewModelScope.launch { handleQuest(characterRepo.reportQuestAction(com.aincrad.launcher.domain.model.QuestType.FIND, spot)) }
        }
        viewModelScope.launch {
            characterRepo.character.collect { c -> engine?.character = c }
        }
        viewModelScope.launch {
            settings.settings.collect {
                soundManager.masterVolume = it.sfxVolume
                soundManager.isMuted = it.sfxMuted
                saoAppsEnabled = it.saoApps
            }
        }
        refreshSystemState()
        systemActions.consumeCrashLog()?.let { log ->
            showDialog(
                SaoDialogType.ALERT,
                "Laporan error",
                "Aplikasi sempat berhenti. Screenshot pesan ini lalu kirim ke pengembang:\n\n" + log.lineSequence().take(14).joinToString("\n"),
                DialogAction.Dismiss,
                showCancel = false,
            )
        }
    }

    // ------------------------------------------------------------------ audio

    override fun playSound(sfx: SaoSfx) = soundManager.play(sfx)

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
            )
        }
    }

    fun openRecentApps() {
        local.update { it.copy(isMenuOpen = true, selectedCategory = SaoMenuCategory.INVENTORY, inventoryTab = BuiltInCategories.RECENT, query = "") }
        refreshRecent()
    }

    fun closeMenu() {
        local.update { it.copy(isMenuOpen = false, selectedCategory = null, query = "", pendingSlot = null, contactsQuery = "", pendingHomeAdd = false) }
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
            // Arah transisi mengikuti arah swipe: swipe ke kanan = berita masuk dari kiri
            GestureAction.NEWS -> local.update { it.copy(isNewsOpen = true, newsFromLeft = gesture == HomeGesture.SWIPE_RIGHT) }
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
            GestureAction.CAMERA -> if (!(saoAppsEnabled && systemActions.openSaoApp("SaoCameraActivity")) && !systemActions.openCamera()) showInfo("Kamera tidak tersedia.")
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
        local.update { it.copy(dialog = null, sheet = null, isCharacterOpen = false, isCategoryManagerOpen = false, isNewsOpen = false) }
        closeMenu()
    }

    fun onResume() {
        consumeWorld3d()
        com.aincrad.launcher.ui.world.Char3dFrames.refresh()
        refreshGlobalGestureNav()
        refreshGestureService()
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
        if (local.value.pendingHomeAdd) {
            local.update { it.copy(pendingHomeAdd = false) }
            addHomeShortcut(app)
            closeMenu()
            return
        }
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
            is SheetState.HomeShortcutActions -> {
                local.update { it.copy(sheet = null) }
                when (optionId) {
                    OPTION_OPEN -> launchApp(sheet.app)
                    OPTION_REMOVE_HOME -> viewModelScope.launch { settings.removeHomeShortcut(sheet.app.key) }
                    OPTION_INFO -> requireAvailable(systemActions.openAppInfo(sheet.app.packageName))
                }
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
            OPTION_HOME -> {
                local.update { it.copy(sheet = null) }
                addHomeShortcut(app)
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

    // ------------------------------------------------------------------ shortcut layar utama

    fun onHomeShortcutClick(app: AppInfo) = launchApp(app)

    fun onHomeShortcutLongClick(app: AppInfo) = local.update { it.copy(sheet = SheetState.HomeShortcutActions(app)) }

    /** Tombol + di dock: buka Inventory untuk memilih aplikasi. */
    fun startAddHomeShortcut() {
        local.update {
            it.copy(isMenuOpen = true, selectedCategory = SaoMenuCategory.INVENTORY, inventoryTab = BuiltInCategories.ALL, query = "", pendingHomeAdd = true, pendingSlot = null)
        }
    }

    private fun addHomeShortcut(app: AppInfo) {
        viewModelScope.launch {
            if (!settings.addHomeShortcut(app.key)) {
                showInfo("Shortcut sudah ada di layar utama.")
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

    /** Pemilih aplikasi musik bergaya SAO (SAO Music + aplikasi musik terpasang). */
    val musicPickerOpen = MutableStateFlow(false)

    fun closeMusicPicker(launched: Boolean) {
        musicPickerOpen.value = false
        if (launched) closeMenu()
    }

    fun onSkillClick(skill: QuickSkill) {
        val ok = when (skill) {
            QuickSkill.WIFI -> systemActions.toggleWifi()
            QuickSkill.BLUETOOTH -> systemActions.toggleBluetooth()
            QuickSkill.FLASHLIGHT -> systemActions.toggleTorch()
            QuickSkill.CAMERA -> systemActions.openCamera().also { if (it) closeMenu() }
            QuickSkill.CALCULATOR -> systemActions.openCalculator().also { if (it) closeMenu() }
            QuickSkill.MUSIC -> true.also { musicPickerOpen.value = true }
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

    /** Navigasi gesture untuk SEMUA aplikasi (butuh izin WRITE_SECURE_SETTINGS dari ADB/Shizuku). */
    fun setGlobalGestureNav(on: Boolean) {
        if (!systemActions.canWriteSecureSettings()) {
            local.update { it.copy(globalGestureNav = false) }
            systemActions.copyText("pm grant", GRANT_COMMAND)
            showDialog(
                SaoDialogType.ALERT,
                "Izin dibutuhkan",
                GLOBAL_NAV_GUIDE,
                DialogAction.Dismiss,
                showCancel = false,
            )
            return
        }
        val ok = systemActions.setGlobalGestureNav(on)
        local.update { it.copy(globalGestureNav = ok && on) }
        showInfo(
            if (!ok) "HP menolak perubahan ini. Coba pakai pengaturan Xiaomi: Settings > Additional settings > Full screen display."
            else if (on) "Navigasi gesture aktif di semua aplikasi. Swipe dari tepi bawah = Home, dari tepi kiri/kanan = Back.\n\nJika tidak berubah, restart HP sekali."
            else "Tombol navigasi bawah dikembalikan.",
        )
    }

    fun refreshGlobalGestureNav() {
        local.update { it.copy(globalGestureNav = systemActions.isGlobalGestureNav()) }
    }

    fun setSidebarRight(on: Boolean) { viewModelScope.launch { settings.setSidebarRight(on) } }
    fun setHoneycomb(on: Boolean) { viewModelScope.launch { settings.setHoneycomb(on) } }
    fun setIconScale(v: Float) { viewModelScope.launch { settings.setIconScale(v) } }
    fun setShowHint(on: Boolean) { viewModelScope.launch { settings.setShowHint(on) } }
    fun setHomeStyle(s: com.aincrad.launcher.data.settings.HomeStyle) { viewModelScope.launch { settings.setHomeStyle(s) } }
    fun setGestureCfg(g: com.aincrad.launcher.data.settings.GestureCfg) { viewModelScope.launch { settings.setGestureCfg(g) } }
    fun updateOrganizer(f: (com.aincrad.launcher.data.settings.Organizer) -> com.aincrad.launcher.data.settings.Organizer) { viewModelScope.launch { settings.updateOrganizer(f) } }
    fun setContactFolder(name: String?) = local.update { it.copy(contactFolder = name) }
    fun assignContactFolder(id: Long, folder: String?) = updateOrganizer { o -> o.copy(contactFolderOf = if (folder == null) o.contactFolderOf - id else o.contactFolderOf + (id to folder)) }

    fun refreshGestureService() {
        local.update { it.copy(gestureServiceOn = systemActions.isGestureServiceOn()) }
    }

    /** Buka Setelan Aksesibilitas untuk menyalakan layanan SAO Gesture. */
    fun openGestureService() {
        showDialog(
            type = SaoDialogType.ALERT,
            title = "SAO Gesture",
            message = "Gesture kembali, multitasking & bola melayang memakai layanan Aksesibilitas Android (tanpa root/hack).\n\n" +
                "1. Tekan O → Setelan Aksesibilitas.\n" +
                "2. Pilih \"Aplikasi yang didownload\" › SAO Launcher X Gesture › ON.\n" +
                "3. Jika abu-abu (\"Setelan dibatasi\"): Setelan › Aplikasi › SAO Launcher X › ⋮ (kanan atas) › Izinkan setelan terbatas, lalu ulangi langkah 2.\n" +
                "4. Setelan › Aplikasi › SAO Launcher X › Mulai otomatis: ON, agar tidak dimatikan HyperOS.\n\n" +
                "PERHATIAN: beberapa aplikasi bank menolak berjalan bila ada layanan Aksesibilitas aktif. Jika bank menolak, matikan layanan ini sebentar saat memakai bank.",
            action = DialogAction.OpenAccessibility,
        )
    }
    fun removeHomeShortcut(app: AppInfo) { viewModelScope.launch { settings.removeHomeShortcut(app.key) } }
    fun reorderHomeShortcuts(apps: List<AppInfo>) { viewModelScope.launch { settings.reorderHomeShortcuts(apps.map { it.key }) } }
    fun moveHomeShortcut(app: AppInfo, delta: Int) { viewModelScope.launch { settings.moveHomeShortcut(app.key, delta) } }

    fun setSaoApps(on: Boolean) {
        viewModelScope.launch { settings.setSaoApps(on) }
    }

    /** Buka salah satu aplikasi SAO langsung. */
    fun openSaoApp(activity: String) {
        if (!systemActions.openSaoApp(activity)) showInfo("Gagal membuka aplikasi SAO.")
    }

    fun requestDefaultApps() {
        if (!systemActions.openDefaultApps()) showInfo("Buka Settings > Apps > Default apps secara manual.")
    }

    fun showSystemGestureGuide() {
        showInfo(
            "Semua lewat Setelan Xiaomi, TANPA root/hack:\n\n" +
                "1. Setelan › Layar Utama › Navigasi sistem › pilih \"Gestur\". Di HyperOS terbaru gestur tetap jalan dengan launcher pihak ketiga seperti SAO Launcher. " +
                "Jika pilihannya abu-abu, HyperOS versi HP kamu masih menguncinya untuk launcher bawaan.\n" +
                "2. Di menu yang sama: matikan \"Tampilkan indikator gestur\" agar garis bawah hilang.\n" +
                "3. Setelan › Fitur tambahan › Pintasan gerakan: screenshot 3 jari, ketuk dua kali tombol daya untuk kamera, dll. Semua tetap bekerja di SAO Launcher.\n" +
                "4. Setelan › Fitur tambahan › Ketuk bagian belakang (jika ada): ketuk 2x/3x punggung HP untuk buka aplikasi.\n" +
                "5. Di SAO Launcher: Menu › System › Gesture layar utama (swipe/ketuk 2x) bisa diatur sendiri.\n\n" +
                "Tidak perlu Developer Options. Aplikasi bank tetap aman.",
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

    fun openCharacter() {
        local.update { it.copy(isCharacterOpen = true) }
        refreshPortraits(gearToo = false)
    }

    private var portraitTries = 0

    /**
     * Potret 3D akun yang belum ada atau masih model lama dirender ulang (beberapa detik, di atas launcher).
     * [gearToo]: juga yang perlengkapannya diganti dari jendela status sejak potret terakhir.
     */
    private fun refreshPortraits(gearToo: Boolean) {
        if (portraitTries >= 3) return      // perangkat gagal merender: jangan mengulang terus
        val frames = com.aincrad.launcher.ui.world.Char3dFrames
        viewModelScope.launch {
            val list = org.json.JSONArray()
            for (i in characterRepo.slotSummaries().indices) {
                val dir = systemActions.char3dDir("slot$i")
                if (frames.isCurrent(dir) && !(gearToo && frames.isDirty(dir))) continue
                val c = characterRepo.characterIn(i) ?: continue
                list.put(portraitSession(c, dir))
            }
            if (list.length() == 0) {
                portraitTries = 0
                return@launch
            }
            portraitTries++
            systemActions.bake3D(
                org.json.JSONObject().put("portraits", list).put("gfx", 0).put("lang", com.aincrad.launcher.ui.i18n.L.lang.code),
            )
        }
    }

    /** Sesi ringkas untuk potret: kelas, tampilan, dan perlengkapan yang dipakai saja. */
    private fun portraitSession(c: CharacterState, dir: java.io.File) = org.json.JSONObject()
        .put("cls", c.charClass.name)
        .put("look", look3d(c.look))
        .put("equipped", org.json.JSONObject().also { o -> c.equipped.forEach { (k, v) -> o.put(k.name, v) } })
        .put("hidden", org.json.JSONArray().also { a -> c.hiddenGear.forEach { a.put(it.name) }; c.hiddenParts.forEach { a.put(it) } })
        .put("gear", org.json.JSONArray().also { a ->
            c.equipped.values.forEach { id ->
                com.aincrad.launcher.domain.model.ItemCatalog.get(id)?.let { a.put(org.json.JSONObject().put("id", id).put("rarity", it.rarity.name)) }
            }
        })
        .put("portraitDir", dir.absolutePath)

    private fun portraitDirty() = com.aincrad.launcher.ui.world.Char3dFrames.markDirty(systemActions.char3dDir("slot${characterRepo.currentSlot}"))
    fun closeNews() = local.update { it.copy(isNewsOpen = false) }

    fun closeCharacter() = local.update { it.copy(isCharacterOpen = false) }

    fun allocateStat(stat: StatType) {
        viewModelScope.launch { characterRepo.allocateStat(stat) }
    }

    fun equipItem(itemId: String) {
        viewModelScope.launch { characterRepo.equip(itemId)?.let { showInfo(it) }; portraitDirty() }
    }

    fun unequip(slot: EquipSlot) {
        viewModelScope.launch { characterRepo.unequip(slot); portraitDirty() }
    }

    fun claimDailyBonus() {
        viewModelScope.launch {
            val reward = characterRepo.claimDailyBonus()
            if (reward == null) {
                showInfo("Bonus harian sudah diklaim. Kembali besok!")
            } else {
                soundManager.play(SaoSfx.ALERT)
                val levelText = if (reward.levelsGained > 0) "\n\nLEVEL UP!  LV ${reward.newLevel}" else ""
                showInfo("Daily Login Bonus\n+${reward.exp} EXP  ·  +${reward.col} Gold$levelText")
            }
        }
    }

    private fun announceLevelUp(result: ExpResult?) {
        if (result == null || result.levelsGained <= 0) return
        soundManager.play(SaoSfx.ALERT)
        showDialog(
            type = SaoDialogType.MESSAGE,
            title = "Level Up",
            message = "Selamat! Kamu naik ke LV ${result.newLevel}.\n+${result.points} stat points.\n\nBuka Character Status untuk membagi poin.",
            action = DialogAction.Dismiss,
            showCancel = false,
        )
    }

    // ------------------------------------------------------------------ SAO World

    fun openWorld() {
        closeMenu()
        local.update { it.copy(world = WorldState(stage = WorldStage.LOGIN, activeSlot = characterRepo.currentSlot)) }
        refreshSlots()
        refreshPortraits(gearToo = true)
    }

    private fun refreshSlots() {
        viewModelScope.launch {
            val slots = characterRepo.slotSummaries()
            updateWorld { it.copy(slots = slots, activeSlot = characterRepo.currentSlot) }
        }
    }

    override fun worldSelectSlot(slot: Int) {
        viewModelScope.launch {
            characterRepo.selectSlot(slot)
            updateWorld { it.copy(activeSlot = slot, stage = WorldStage.LINKING, location = WorldArea.TOWN, city = WorldArea.TOWN) }
        }
    }

    /** Layar akun: buka status karakter slot ini (tanpa masuk dunia). */
    override fun worldSlotStatus(slot: Int) {
        viewModelScope.launch {
            characterRepo.selectSlot(slot)
            updateWorld { it.copy(activeSlot = slot) }
            openCharacter()
        }
    }

    /** Layar akun: ubah tampilan (rambut, kulit, mata, ...) karakter slot ini. */
    override fun worldSlotEditLook(slot: Int) {
        viewModelScope.launch {
            characterRepo.selectSlot(slot)
            closeCharacter()
            updateWorld { it.copy(activeSlot = slot, stage = WorldStage.CREATE, createOnly = false, fromLogin = true, draftLook = null, draftName = null) }
        }
    }

    override fun worldDeleteSlot(slot: Int) {
        viewModelScope.launch {
            characterRepo.deleteSlot(slot)
            systemActions.char3dDir("slot$slot").deleteRecursively()
            showInfo("Karakter di slot ${slot + 1} dihapus.")
            refreshSlots()
        }
    }

    /** Pakai item terbaik yang dimiliki di tiap slot. */
    fun optimizeEquipment() {
        viewModelScope.launch {
            val c = characterRepo.character.first()
            val changes = c.bestLoadout().filter { (slot, item) -> c.equipped[slot] != item.id }
            changes.values.forEach { characterRepo.equip(it.id) }
            if (changes.isNotEmpty()) portraitDirty()
            showInfo(
                if (changes.isEmpty()) "Perlengkapan sudah optimal."
                else "Optimize: ${changes.size} item diganti.\n" + changes.values.joinToString("\n") { "• ${it.name}" },
            )
        }
    }

    override fun worldOptimize() = optimizeEquipment()

    /** Area field terakhir (untuk memilih gerbang saat keluar kota). */
    private var lastField: WorldArea = WorldArea.PLAINS

    /** Keluar kota lewat gerbang: muncul di gerbang area tetangga yang menuju kota ini. */
    override fun worldLeaveCity() = leaveCity(null)

    /** Keluar kota ke area tetangga; [toward] = tujuan akhir (pilih gerbang yang paling dekat ke sana). */
    private fun leaveCity(toward: WorldArea?) {
        val w = local.value.world ?: return
        val city = w.city
        val e = fieldEngine()
        refreshOpenCities()
        val goal = toward ?: (w.nav as? QuestNav.Hunt)?.area ?: (w.nav as? QuestNav.Report)?.city?.takeIf { it != city }
        val neighbors = com.aincrad.launcher.ui.world.field.FieldRegions.cityNeighbors(city)
        val pick = when {
            goal != null && neighbors.isNotEmpty() -> neighbors.minBy { n ->
                if (n == goal) 0 else com.aincrad.launcher.ui.world.field.FieldRegions.route(n, goal).size.let { if (it <= 1) 99 else it }
            }
            lastField in neighbors -> lastField
            else -> neighbors.firstOrNull() ?: WorldArea.PLAINS
        }
        e.loadRegion(com.aincrad.launcher.ui.world.field.FieldRegions.of(pick)!!, city)
        lastField = pick
        // Lanjutkan navigasi quest di open world (lewat gerbang antar area)
        when (val nav = w.nav) {
            is QuestNav.Hunt -> e.navToArea(nav.area, hunt = true, monsterId = nav.monsterId)
            is QuestNav.Report -> if (nav.city != city) {
                e.navToArea(nav.city, hunt = false)
                fieldNotice("Berjalan ke ${nav.city.label} untuk melapor…")
            }
            null -> if (toward != null && toward != pick) e.navToArea(toward, hunt = false)
        }
        val keepReport = w.nav is QuestNav.Report && (w.nav as QuestNav.Report).city != city
        updateWorld { it.copy(stage = WorldStage.FIELD, banner = null, fieldArea = pick, location = pick, statusOpen = false, nav = if (keepReport) it.nav else null) }
    }

    private fun questDef(id: String) = com.aincrad.launcher.domain.model.QuestBook.main.firstOrNull { it.id == id }
        ?: com.aincrad.launcher.domain.model.SideQuests.get(id)

    /** Jalan otomatis ke area quest (bukan teleport). */
    override fun worldQuestGo(questId: String) {
        val w = local.value.world ?: return
        val def = questDef(questId) ?: return
        // TEMUI / ANTAR: jalan otomatis ke NPC target (bisa di kota lain)
        com.aincrad.launcher.ui.world.questTargetCity(def)?.let { tc ->
            val nav = QuestNav.Report(questId, tc, def.targetId)
            when (w.stage) {
                WorldStage.FIELD -> { fieldEngine().navToArea(tc, hunt = false); updateWorld { it.copy(nav = nav) }; fieldNotice("Berjalan ke ${tc.label}…") }
                WorldStage.CITY -> if (w.city == tc) updateWorld { it.copy(nav = nav, statusOpen = false) } else { updateWorld { it.copy(nav = nav) }; worldGo(tc) }
                else -> { updateWorld { it.copy(nav = nav) }; worldGo(tc) }
            }
            return
        }
        val area = com.aincrad.launcher.ui.world.questTargetArea(def)
        when (w.stage) {
            WorldStage.FIELD -> {
                fieldEngine().navToArea(area, hunt = def.type == com.aincrad.launcher.domain.model.QuestType.KILL, monsterId = def.targetId)
                fieldNotice("Berjalan ke ${area.label}…")
            }
            WorldStage.CITY -> updateWorld { it.copy(nav = QuestNav.Hunt(area, def.targetId), statusOpen = false) }
            else -> worldGo(area)
        }
    }

    /** Jalan otomatis ke NPC pemberi quest untuk melapor. */
    override fun worldQuestReport(questId: String) {
        val w = local.value.world ?: return
        val def = questDef(questId) ?: return
        val city = com.aincrad.launcher.ui.world.questGiverCity(def, w.city)
        val nav = QuestNav.Report(questId, city, def.giver)
        when (w.stage) {
            WorldStage.FIELD -> {
                fieldEngine().navToArea(city, hunt = false)
                updateWorld { it.copy(nav = nav) }
                fieldNotice("Kembali ke ${city.label} untuk melapor…")
            }
            WorldStage.CITY -> updateWorld { it.copy(nav = nav, statusOpen = false) }
            else -> updateWorld { it.copy(nav = nav) }.also { worldGo(city) }
        }
    }

    override fun worldQuestAbandon(questId: String) {
        viewModelScope.launch { characterRepo.abandonSide(questId) }
    }

    override fun worldQuestAccept(questId: String) {
        viewModelScope.launch {
            val err = characterRepo.acceptSide(questId)
            if (err != null) showInfo(err) else soundManager.play(SaoSfx.ALERT)
        }
    }

    override fun worldQuestClaimSide(questId: String) {
        viewModelScope.launch { handleQuest(characterRepo.claimSide(questId)) }
    }

    override fun worldNavDone() = updateWorld { it.copy(nav = null) }

    /** Dari dunia 3D: tampilkan kota 2D dengan dialog NPC layanan; dunia 3D tetap hidup di belakang. */
    fun openService3d(city: String, role: String) {
        val area = WorldArea.entries.firstOrNull { it.name == city } ?: return
        if (local.value.world == null) {
            local.update { it.copy(world = WorldState(stage = WorldStage.CITY, activeSlot = characterRepo.currentSlot)) }
        }
        enterCity(area)
        updateWorld { it.copy(service3d = role.ifBlank { "QUEST" }, from3d = area, statusOpen = false) }
    }

    override fun worldServiceShown() = updateWorld { it.copy(service3d = null) }

    override fun worldBack3d() {
        val area = local.value.world?.from3d ?: return
        updateWorld { it.copy(from3d = null, service3d = null) }
        worldPlay3D(area)
    }

    override fun worldBuyPet(id: String) {
        viewModelScope.launch {
            val err = characterRepo.buyPet(id)
            if (err != null) showInfo(err) else { soundManager.play(SaoSfx.ALERT); showInfo("Pet baru bergabung! Ia langsung ikut bertarung.") }
        }
    }

    override fun worldSetScrollSlot(slot: Int, id: String?) {
        viewModelScope.launch { characterRepo.setScrollSlot(slot, id) }
    }

    override fun worldBuyPetGear(id: String) {
        viewModelScope.launch {
            val err = characterRepo.buyPetGear(id)
            if (err != null) showInfo(err) else { soundManager.play(SaoSfx.ALERT); fieldNotice("Equipment pet dibeli! Pasang di menu Pet.") }
        }
    }

    override fun worldEquipPetGear(petId: String, gearId: String, equip: Boolean) {
        viewModelScope.launch { characterRepo.equipPetGear(petId, gearId, equip) }
    }

    override fun worldOpenStatusPage(page: Int) = updateWorld { it.copy(statusOpen = true, statusPage = page) }

    override fun worldSetPet(id: String?) {
        viewModelScope.launch { characterRepo.setActivePet(id) }
    }

    override fun worldEvolvePet(id: String) {
        viewModelScope.launch {
            val err = characterRepo.evolvePet(id)
            if (err != null) showInfo(err) else { soundManager.play(SaoSfx.ALERT); showInfo("EVOLUSI BERHASIL! Pet-mu kini lebih kuat.") }
        }
    }

    override fun worldBuyScroll(id: String) {
        viewModelScope.launch {
            val error = characterRepo.buyScroll(id)
            if (error != null) showInfo(error) else {
                soundManager.play(SaoSfx.ALERT)
                showInfo("Gulungan dipelajari! ${com.aincrad.launcher.domain.model.ScrollSkill.get(id)?.label} terpasang di slot skill (atur di menu Skill).")
            }
        }
    }

    override fun worldSetSecondSkill(id: String) {
        viewModelScope.launch { characterRepo.setSecondSkill(id) }
    }

    override fun worldPlay3D(area: WorldArea) {
        val s = session3D(area)
        soundManager.play(SaoSfx.ALERT)
        if (!systemActions.launch3D(s)) showInfo("Dunia 3D gagal dibuka.")
    }

    /** Tampilan Change Look untuk model 3D (warna sudah dalam hex RRGGBB). */
    private fun look3d(l: AvatarLook): org.json.JSONObject {
        fun hex(v: Long) = String.format("%06X", (v and 0xFFFFFF))
        fun pick(list: List<Long>, i: Int) = hex(list[i.coerceIn(0, list.size - 1)])
        return org.json.JSONObject()
            .put("hair", pick(com.aincrad.launcher.domain.model.AvatarPalette.hair, l.hairColor))
            .put("skin", pick(com.aincrad.launcher.domain.model.AvatarPalette.skin, l.skinTone))
            .put("eye", pick(com.aincrad.launcher.domain.model.AvatarPalette.eyes, l.eyeColor))
            .put("outfit", pick(com.aincrad.launcher.domain.model.AvatarPalette.outfit, l.outfitColor))
            .put("style", l.hairStyle.name).put("gender", l.gender.name).put("race", l.race.name).put("hood", l.mageHood)
            .put("eyeStyle", l.eyeStyle.name).put("expression", l.expression.name).put("face", l.faceShape.name)
    }

    /** Edit tampilan di 3D dari Change Look (draft ikut kembali ke layar ini). */
    override fun worldPreview3D(look: AvatarLook, name: String) {
        updateWorld { it.copy(draftLook = look, draftName = name) }
        val dir = systemActions.char3dDir("preview")
        dir.deleteRecursively()
        launchCreator3d(uiState.value.character, look, name, dir, raceFree = !uiState.value.character.hasCreatedCharacter && local.value.world?.fromLogin != true)
    }

    /** Layar akun → TAMPILAN: editor tampilan 3D langsung untuk slot ini, disimpan dari dunia 3D. */
    override fun worldSlotEditLook3d(slot: Int) {
        viewModelScope.launch {
            characterRepo.selectSlot(slot)
            closeCharacter()
            updateWorld { it.copy(activeSlot = slot, draftLook = null, draftName = null) }
            val c = characterRepo.character.first()
            look3dSlot = slot
            launchCreator3d(c, c.look, c.name, systemActions.char3dDir("slot$slot"), raceFree = false)
        }
    }

    /** Slot yang tampilannya sedang diedit di editor 3D dari layar akun (-1 = dari Change Look). */
    private var look3dSlot = -1

    private fun launchCreator3d(c: CharacterState, look: AvatarLook, name: String, dir: java.io.File, raceFree: Boolean) {
        fun hexes(list: List<Long>) = org.json.JSONArray().also { a -> list.forEach { a.put(String.format("%06X", it and 0xFFFFFF)) } }
        val P = com.aincrad.launcher.domain.model.AvatarPalette
        val opts = org.json.JSONObject()
            .put("hair", hexes(P.hair)).put("skin", hexes(P.skin)).put("eye", hexes(P.eyes)).put("outfit", hexes(P.outfit))
            .put("styles", org.json.JSONArray().also { a -> com.aincrad.launcher.domain.model.HairStyle.entries.forEach { h -> a.put(org.json.JSONObject().put("id", h.name).put("label", com.aincrad.launcher.ui.i18n.tr(h.label))) } })
            .put("genders", org.json.JSONArray().also { a -> com.aincrad.launcher.domain.model.Gender.entries.forEach { g -> a.put(org.json.JSONObject().put("id", g.name).put("label", com.aincrad.launcher.ui.i18n.tr(g.label))) } })
            .put("races", org.json.JSONArray().also { a -> com.aincrad.launcher.domain.model.Race.entries.forEach { r -> a.put(org.json.JSONObject().put("id", r.name).put("label", com.aincrad.launcher.ui.i18n.tr(r.label))) } })
            .put("eyeStyles", org.json.JSONArray().also { a -> com.aincrad.launcher.domain.model.EyeStyle.entries.forEach { e -> a.put(org.json.JSONObject().put("id", e.name).put("label", com.aincrad.launcher.ui.i18n.tr(e.label))) } })
            .put("expressions", org.json.JSONArray().also { a -> com.aincrad.launcher.domain.model.Expression.entries.forEach { e -> a.put(org.json.JSONObject().put("id", e.name).put("label", com.aincrad.launcher.ui.i18n.tr(e.label))) } })
            .put("faces", org.json.JSONArray().also { a -> com.aincrad.launcher.domain.model.FaceShape.entries.forEach { e -> a.put(org.json.JSONObject().put("id", e.name).put("label", com.aincrad.launcher.ui.i18n.tr(e.label))) } })
            .put("raceFree", raceFree)
        val idx = org.json.JSONObject()
            .put("hair", look.hairColor).put("skin", look.skinTone).put("eye", look.eyeColor).put("outfit", look.outfitColor)
            .put("style", look.hairStyle.name).put("gender", look.gender.name).put("race", look.race.name).put("hood", look.mageHood)
            .put("eyeStyle", look.eyeStyle.name).put("expression", look.expression.name).put("face", look.faceShape.name)
        val s = session3D(WorldArea.PLAINS, c)
            .put("preview", true)
            .put("creator", true)
            .put("cls", look.charClass.name)
            .put("look", look3d(look))
            .put("lookIdx", idx)
            .put("creatorOpts", opts)
            .put("portraitDir", dir.absolutePath)
        if (name.isNotBlank()) s.put("name", name)
        soundManager.play(SaoSfx.MENU_OPEN)
        if (!systemActions.launch3D(s)) showInfo("Dunia 3D gagal dibuka.")
    }

    /** Hasil editor tampilan 3D: {hair, skin, eye, outfit (indeks), style, gender, race, hood, eyeStyle, expression, face}. */
    private fun applyLook3d(o: org.json.JSONObject) {
        val world = local.value.world
        val base = world?.draftLook ?: uiState.value.character.look
        fun <E : Enum<E>> en(v: String, all: Array<E>, def: E) = all.firstOrNull { it.name == v } ?: def
        val look = base.copy(
            hairColor = o.optInt("hair", base.hairColor), skinTone = o.optInt("skin", base.skinTone),
            eyeColor = o.optInt("eye", base.eyeColor), outfitColor = o.optInt("outfit", base.outfitColor),
            hairStyle = en(o.optString("style", base.hairStyle.name), com.aincrad.launcher.domain.model.HairStyle.entries.toTypedArray(), base.hairStyle),
            gender = en(o.optString("gender", base.gender.name), com.aincrad.launcher.domain.model.Gender.entries.toTypedArray(), base.gender),
            race = en(o.optString("race", base.race.name), com.aincrad.launcher.domain.model.Race.entries.toTypedArray(), base.race),
            mageHood = o.optBoolean("hood", base.mageHood),
            eyeStyle = en(o.optString("eyeStyle", base.eyeStyle.name), com.aincrad.launcher.domain.model.EyeStyle.entries.toTypedArray(), base.eyeStyle),
            expression = en(o.optString("expression", base.expression.name), com.aincrad.launcher.domain.model.Expression.entries.toTypedArray(), base.expression),
            faceShape = en(o.optString("face", base.faceShape.name), com.aincrad.launcher.domain.model.FaceShape.entries.toTypedArray(), base.faceShape),
        )
        if (world?.stage == WorldStage.CREATE && look3dSlot < 0) {
            updateWorld { it.copy(draftLook = look) }
            return
        }
        val slot = look3dSlot
        look3dSlot = -1
        viewModelScope.launch {
            // ras hanya boleh berubah saat karakter baru dibuat
            characterRepo.saveAvatar(look.copy(race = uiState.value.character.look.race.takeIf { uiState.value.character.hasCreatedCharacter } ?: look.race))
            if (slot >= 0) refreshSlots()
            showInfo("Tampilan karakter disimpan.")
        }
    }


    private fun session3D(area: WorldArea, cOverride: CharacterState? = null): org.json.JSONObject {
        val c = cOverride ?: uiState.value.character
        val locked = org.json.JSONArray()
        WorldArea.entries.forEach { a ->
            val lock = !com.aincrad.launcher.ui.world.floorOpen(c, a.floor) ||
                (a.city && !com.aincrad.launcher.ui.world.cityWalkable(c, a))
            if (lock) locked.put(a.name)
        }
        val s = org.json.JSONObject()
            .put("name", c.name)
            .put("cls", c.charClass.name)
            .put("level", c.level)
            .put("maxHp", c.maxHp)
            .put("maxMp", c.maxMp)
            .put("atk", c.attack)
            .put("def", c.defense)
            .put("gold", c.col)
            .put("area", area.name)
            .put("gfx", uiState.value.organizer.gfxQuality)
            .put("lang", com.aincrad.launcher.ui.i18n.L.lang.code)
            .put("locked", locked)
            .put("openFloors", com.aincrad.launcher.ui.world.openFloors(c))
            .put("skillMul", c.skillPower.toDouble())
            .put("basicMul", com.aincrad.launcher.domain.model.ClassRanks.basicMul(c.classRank).toDouble())
            .put("basicName", com.aincrad.launcher.ui.i18n.tr(c.basicSkillName))
            .put("rank", c.classRank)
            .put("rankName", com.aincrad.launcher.ui.i18n.tr(c.rankName))
            .put("exp", c.exp)
            .put("expNext", CharacterState.expForLevel(c.level))
            .put("stats", org.json.JSONObject().also { o ->
                com.aincrad.launcher.domain.model.StatType.entries.forEach { st -> o.put(st.name, c.totalOf(st)) }
            })
            .put("skills", org.json.JSONArray().also { arr ->
                c.scrollSlots.forEach { sk ->
                    if (sk == null) arr.put(org.json.JSONObject.NULL) else arr.put(
                        org.json.JSONObject()
                            .put("id", sk.name).put("name", sk.label)
                            .put("col", String.format("%08X", sk.element.color.toInt()))
                            .put("mul", sk.multiplier.toDouble()).put("r", sk.radius.toDouble())
                            .put("cd", sk.cooldown.toDouble()).put("mp", sk.mpCost)
                            .put("self", sk.selfCentered).put("eff", sk.effect.name).put("ev", sk.effectValue.toDouble())
                            .put("desc", com.aincrad.launcher.ui.i18n.tr(sk.description))
                            .put("icon", sk.glyphName()),
                    )
                }
            })
            .put("equipped", org.json.JSONObject().also { o -> c.equipped.forEach { (k, v) -> o.put(k.name, v) } })
            .put("hidden", org.json.JSONArray().also { a -> c.hiddenGear.forEach { a.put(it.name) }; c.hiddenParts.forEach { a.put(it) } })
            .put("crit", ((0.05f + (if (c.charClass == CharClass.ASSASSIN) 0.10f else if (c.charClass == CharClass.ARCHER) 0.05f else 0f) + c.totalOf(StatType.DEX) * 0.01f).coerceAtMost(0.5f) * 100).toInt())
            .also { o ->
                // Rumus status untuk dunia 3D (dasar tanpa perlengkapan; kontribusi item ada di gear rA/rD/rH)
                val bare = c.copy(equipped = emptyMap())
                o.put("atk0", bare.totalOf(StatType.STR) * 2 + bare.totalOf(StatType.DEX))
                    .put("def0", bare.totalOf(StatType.VIT) + bare.totalOf(StatType.AGI) / 2.0)
                    .put("hp0", 100 + CharacterState.levelGrowth(bare.level) * 20 + bare.totalOf(StatType.VIT) * 10)
                    .put("atkMul", c.atkMul.toDouble()).put("defMul", c.defMul.toDouble()).put("hpMul", c.hpMul.toDouble())
            }
            .put("gear", org.json.JSONArray().also { arr ->
                // Semua perlengkapan milik pemain (yang dipakai lebih dulu) + pratinjau ATK/DEF/HP bila dipakai (dihitung launcher)
                val worn = c.equipped.values.toSet()
                c.ownedItems.distinct().mapNotNull { ItemCatalog.get(it) }.sortedWith(compareBy({ it.id !in worn }, { it.slot.ordinal }, { -it.rarity.ordinal }, { -it.requiredLevel })).take(140).forEach { it ->
                    val usable = c.canUse(it) && c.level >= it.requiredLevel
                    val pv = c.copy(equipped = c.equipped + (it.slot to it.id))
                    arr.put(org.json.JSONObject().put("id", it.id).put("name", com.aincrad.launcher.ui.i18n.tr(it.name)).put("slot", it.slot.name)
                        .put("rarity", it.rarity.name).put("lv", it.requiredLevel).put("atk", it.attack).put("def", it.defense)
                        .put("usable", usable).put("pAtk", pv.attack).put("pDef", pv.defense).put("pHp", pv.maxHp)
                        .put("rA", it.attack + (it.bonus[StatType.STR] ?: 0) * 2 + (it.bonus[StatType.DEX] ?: 0))
                        .put("rD", it.defense + (it.bonus[StatType.VIT] ?: 0) + (it.bonus[StatType.AGI] ?: 0) / 2.0)
                        .put("rH", (it.bonus[StatType.VIT] ?: 0) * 10))
                }
            })
            .put("skillPool", org.json.JSONArray().also { arr ->
                // skill job (terkunci pun ikut, untuk tampilan) + gulungan yang sudah dipelajari
                (c.jobSkills + com.aincrad.launcher.domain.model.ScrollSkill.entries.filter { !it.isJob && it.name in c.learnedScrolls }).forEach { sk ->
                    arr.put(org.json.JSONObject()
                        .put("id", sk.name).put("name", sk.label).put("rank", sk.rank).put("job", sk.isJob)
                        .put("open", if (sk.isJob) sk.jobUsable(c) else true)
                        .put("col", String.format("%08X", sk.element.color.toInt()))
                        .put("mul", sk.multiplier.toDouble()).put("r", sk.radius.toDouble())
                        .put("cd", sk.cooldown.toDouble()).put("mp", sk.mpCost)
                        .put("self", sk.selfCentered).put("eff", sk.effect.name).put("ev", sk.effectValue.toDouble())
                        .put("desc", com.aincrad.launcher.ui.i18n.tr(sk.description)).put("icon", sk.glyphName()))
                }
            })
            .put("goods", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.BagItems.goods.forEach { g ->
                    arr.put(org.json.JSONObject().put("id", g.id).put("name", com.aincrad.launcher.ui.i18n.tr(g.name))
                        .put("kind", g.kind.name).put("buy", g.buyPrice).put("sell", g.sellPrice).put("desc", com.aincrad.launcher.ui.i18n.tr(g.description)))
                }
            })
            .put("party", org.json.JSONArray().also { arr ->
                // Anggota party NPC ikut bertarung di dunia 3D (status sama seperti di field 2D)
                c.activeCompanions().mapNotNull { com.aincrad.launcher.domain.model.Companions.get(it) }.forEach { d ->
                    val kind = when (d.role) {
                        com.aincrad.launcher.domain.model.CompanionRole.TANK -> com.aincrad.launcher.ui.world.field.AllyKind.TANK
                        com.aincrad.launcher.domain.model.CompanionRole.HEALER -> com.aincrad.launcher.ui.world.field.AllyKind.HEALER
                        com.aincrad.launcher.domain.model.CompanionRole.RANGER -> com.aincrad.launcher.ui.world.field.AllyKind.RANGER
                        com.aincrad.launcher.domain.model.CompanionRole.CASTER -> com.aincrad.launcher.ui.world.field.AllyKind.CASTER
                        com.aincrad.launcher.domain.model.CompanionRole.FIGHTER -> com.aincrad.launcher.ui.world.field.AllyKind.FIGHTER
                    }
                    val (gAtk, gHp, gDef) = com.aincrad.launcher.domain.model.Companions.gearBonus(c.gearOf(d.id))
                    val power = c.attack + when (c.charClass) {
                        CharClass.MAGE -> c.totalOf(StatType.INT) * 2
                        CharClass.CLERIC -> c.totalOf(StatType.INT)
                        else -> 0
                    }
                    arr.put(org.json.JSONObject().put("id", d.id).put("name", d.name).put("role", com.aincrad.launcher.ui.i18n.tr(d.role.label))
                        .put("kind", d.role.name).put("lv", c.level).put("look", look3d(d.look))
                        .put("hp", (c.maxHp * kind.hpMul * (1f + gHp)).roundToInt().coerceAtLeast(80))
                        .put("atk", (power * kind.atkMul * 0.9f * (1f + gAtk)).roundToInt().coerceAtLeast(5))
                        .put("def", (c.defense * (if (kind == com.aincrad.launcher.ui.world.field.AllyKind.TANK) 1.3f else 0.85f) * (1f + gDef)).roundToInt()))
                }
            })
            .put("quests", org.json.JSONArray().also { arr ->
                c.activeQuests.take(5).forEach { q ->
                    arr.put(org.json.JSONObject().put("title", com.aincrad.launcher.ui.i18n.tr(q.def.title)).put("type", q.def.type.name)
                        .put("target", q.def.targetId).put("prog", q.progress).put("count", q.def.count).put("cat", q.category.name))
                }
            })
            .put("w3d", c.w3dState.ifBlank { "{}" })
            .put("bag", org.json.JSONArray().also { arr ->
                c.bag.forEach { (id, n) ->
                    val g = BagItems.get(id) ?: return@forEach
                    if (n > 0) arr.put(org.json.JSONObject().put("id", id).put("name", com.aincrad.launcher.ui.i18n.tr(g.name)).put("n", n))
                }
            })
            .put("look", look3d(c.look))
            .put("mounts", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.Mounts.all.filter { it.id in c.ownedMounts }.forEach { m ->
                    arr.put(org.json.JSONObject().put("id", m.id).put("name", com.aincrad.launcher.ui.i18n.tr(m.name)).put("kind", m.kind.name)
                        .put("grade", m.grade).put("speed", m.speedBonus.toDouble()).put("desc", com.aincrad.launcher.ui.i18n.tr(m.description)))
                }
            })
            .put("mount", c.mount ?: "")
            .put("pets", org.json.JSONArray().also { arr ->
                c.pets.mapNotNull { (id, pr) -> com.aincrad.launcher.domain.model.Pets.get(id)?.let { it to pr } }.sortedBy { it.first.quality.ordinal }.forEach { (p, pr) ->
                    val worn = c.petSkillsOf(p, pr)
                    val quality = p.quality.label
                    arr.put(org.json.JSONObject().put("id", p.id).put("name", com.aincrad.launcher.domain.model.Pets.nameOf(p, pr)).put("kind", p.kind.name)
                        .put("desc", "$quality · ${p.buffStat.name} +${c.petBuffOf(p, pr)}")
                        .put("quality", quality).put("qcol", String.format("%06X", p.quality.color and 0xFFFFFF))
                        .put("lv", pr.level).put("exp", pr.exp).put("expNext", com.aincrad.launcher.domain.model.Pets.expToNext(pr.level))
                        .put("stage", pr.stage).put("stages", p.stages.size)
                        .put("atk0", com.aincrad.launcher.domain.model.Pets.attackOf(p, pr)).put("buff0", com.aincrad.launcher.domain.model.Pets.buffOf(p, pr))
                        .put("buffStat", p.buffStat.name)
                        .put("evoLv", com.aincrad.launcher.domain.model.Pets.evolveReq[pr.stage + 1]?.first ?: 0)
                        .put("gear", org.json.JSONArray().also { a -> c.petGearOf(p.id).forEach { a.put(it.id) } })
                        .put("slots", org.json.JSONArray().also { a -> worn.forEach { a.put(it) } })
                        .put("skills", org.json.JSONArray().also { a ->
                            com.aincrad.launcher.domain.model.PetSkills.of(p.kind).forEach { k ->
                                a.put(org.json.JSONObject().put("id", k.id).put("name", com.aincrad.launcher.ui.i18n.tr(k.name)).put("type", k.kind.name)
                                    .put("power", k.power.toDouble()).put("cd", k.cooldown).put("lv", k.level).put("icon", k.icon)
                                    .put("col", String.format("%06X", k.color and 0xFFFFFF)).put("desc", com.aincrad.launcher.ui.i18n.tr(k.description)))
                            }
                        }))
                }
            })
            .put("petGear", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.domain.model.PetGears.all.filter { it.id in c.petGearOwned }.forEach { g ->
                    arr.put(org.json.JSONObject().put("id", g.id).put("name", com.aincrad.launcher.ui.i18n.tr(g.name)).put("slot", g.slot.name)
                        .put("atk", g.attack).put("buff", g.buff).put("desc", com.aincrad.launcher.ui.i18n.tr(g.description)))
                }
            })
            .put("pet", c.activePet ?: "")
            .put("guide", org.json.JSONArray().also { arr ->
                com.aincrad.launcher.ui.world.guideTopics3d(c, if (area.city) area else WorldArea.TOWN).forEach { (t, x) ->
                    arr.put(org.json.JSONObject().put("t", t).put("x", x))
                }
            })
            .put("portraitDir", systemActions.char3dDir("slot${characterRepo.currentSlot}").absolutePath)
        return s
    }

    /** Terapkan hasil dunia 3D: EXP/Gold/drop tiap kill, lalu tujuan saat keluar (kota). */
    private fun consumeWorld3d() {
        val r = systemActions.consume3D() ?: return
        var exp = 0L
        var col = 0L
        r.kills.forEach { k ->
            // istirahat di penginapan 3D: titik bangkit; makanan di bar: bayar Gold
            k.optString("save", "").takeIf { it.isNotBlank() }?.let { city ->
                viewModelScope.launch { characterRepo.setSavePoint(city) }
                return@forEach
            }
            if (k.has("state")) {
                val st = k.optString("state", "")
                if (st.isNotBlank()) viewModelScope.launch { characterRepo.setW3dState(st) }
                return@forEach
            }
            k.optJSONObject("look_set")?.let { o ->
                applyLook3d(o)
                return@forEach
            }
            if (k.has("mount")) {
                val id = k.optString("mount", "").ifBlank { null }
                viewModelScope.launch { characterRepo.setMount(id) }
                return@forEach
            }
            k.optJSONObject("petGear")?.let { g ->
                viewModelScope.launch { characterRepo.equipPetGear(g.optString("pet"), g.optString("gear"), g.optBoolean("on")) }
                return@forEach
            }
            k.optJSONObject("petSkill")?.let { g ->
                viewModelScope.launch { characterRepo.setPetSkill(g.optString("pet"), g.optInt("i", -1), g.optString("id")) }
                return@forEach
            }
            if (k.has("pet")) {
                val id = k.optString("pet", "").ifBlank { null }
                viewModelScope.launch { characterRepo.setActivePet(id) }
                return@forEach
            }
            k.optJSONObject("bag")?.let { b ->
                val id = b.optString("id", "")
                val n = b.optInt("n", 0)
                if (id.isNotBlank() && n != 0) viewModelScope.launch { characterRepo.adjustBag(id, n) }
                return@forEach
            }
            k.optString("equip", "").takeIf { it.isNotBlank() }?.let { id ->
                viewModelScope.launch { characterRepo.equip(id) }
                return@forEach
            }
            k.optString("unequip", "").takeIf { it.isNotBlank() }?.let { s ->
                EquipSlot.entries.firstOrNull { it.name == s }?.let { sl -> viewModelScope.launch { characterRepo.unequip(sl) } }
                return@forEach
            }
            k.optJSONObject("hide")?.let { h ->
                viewModelScope.launch { characterRepo.setPartHidden(h.optString("slot"), h.optBoolean("on")) }
                return@forEach
            }
            k.optJSONObject("slot")?.let { sl ->
                val i = sl.optInt("i", -1)
                val id = sl.optString("id", "")
                if (i in 0..3) viewModelScope.launch { characterRepo.setScrollSlot(i, id.ifBlank { null }) }
                return@forEach
            }
            if (k.has("gold")) {
                val g = k.optLong("gold", 0L)
                if (g > 0) viewModelScope.launch { characterRepo.addCol(g) }
                return@forEach
            }
            if (k.has("spend")) {
                val cost = k.optLong("spend", 0L).coerceAtLeast(0L)
                if (cost > 0) viewModelScope.launch { characterRepo.addCol(-cost) }
                return@forEach
            }
            // kota yang dikunjungi di dunia 3D
            k.optString("visit", "").takeIf { it.isNotBlank() }?.let { city ->
                if (WorldArea.entries.any { it.name == city && it.city }) {
                    viewModelScope.launch { characterRepo.markCityVisited(city) }
                }
                return@forEach
            }
            val base = Bestiary.find(k.optString("mob")) ?: return@forEach
            val def = base.copy(
                name = k.optString("name", base.name),
                level = k.optInt("level", base.level),
                exp = k.optLong("exp", base.exp),
                col = k.optLong("col", base.col),
            )
            exp += def.exp
            col += def.col
            val drop = k.optString("drop", "").takeIf { it.isNotBlank() && ItemCatalog.get(it) != null }
            fieldKill(def, drop)
        }
        val goto = r.goto?.let { g -> WorldArea.entries.firstOrNull { it.name == g } }
        if (goto != null && local.value.world != null) {
            if (goto.city) enterCity(goto) else worldGo(goto)
        }
        val killCount = r.kills.count { it.has("mob") }
        if (killCount > 0) {
            viewModelScope.launch {
                kotlinx.coroutines.delay(600)
                fieldNotice("Dunia 3D: $killCount monster dikalahkan · +$exp EXP · +$col Gold")
            }
        }
    }

    override fun worldSecretCode(code: String) {
        viewModelScope.launch {
            if (characterRepo.secretBegin(code)) {
                soundManager.play(SaoSfx.ALERT)
            } else {
                showInfo("Tetua menatapmu bingung. \"Aku tidak mengerti maksudmu, Nak.\"")
            }
        }
    }

    override fun worldSecretQuizPassed() {
        viewModelScope.launch { characterRepo.secretPassQuiz() }
    }

    override fun worldSecretAwaken(classes: List<com.aincrad.launcher.domain.model.CharClass>) {
        viewModelScope.launch {
            val error = characterRepo.secretAwaken(classes)
            if (error != null) showInfo(error) else {
                val c = characterRepo.character.first()
                soundManager.play(SaoSfx.ALERT)
                showInfo("KELAS RAHASIA BANGKIT!\nKamu sekarang ${c.className}.\nSkill rahasia Dark Requiem terpasang di SKILL 2.")
            }
        }
    }

    override fun worldChooseBranch(branch: String) {
        viewModelScope.launch {
            val error = characterRepo.chooseBranch(branch)
            if (error != null) {
                showInfo(error)
            } else {
                val b = com.aincrad.launcher.domain.model.ClassBranch.get(branch) ?: return@launch
                soundManager.play(SaoSfx.ALERT)
                showInfo("Cabang dipilih: ${b.names.joinToString(" → ")}.\nPeran: ${b.role.label}. Skill cabang: ${b.skillName}.")
            }
        }
    }

    override fun worldAdvanceClass() {
        viewModelScope.launch {
            val error = characterRepo.advanceClass()
            if (error != null) {
                showInfo(error)
            } else {
                val c = characterRepo.character.first()
                soundManager.play(SaoSfx.ALERT)
                showInfo("NAIK KELAS! Kamu sekarang ${c.className}.\n${com.aincrad.launcher.domain.model.ClassRanks.perk(c.charClass, c.classRank)}.")
            }
        }
    }

    override fun worldRenameSlot(slot: Int, name: String) {
        viewModelScope.launch {
            characterRepo.renameSlot(slot, name)
            refreshSlots()
            loadSlotNames()
        }
    }

    private fun loadSlotNames() {
        viewModelScope.launch {
            val names = characterRepo.slotSummaries().map { it?.name }
            local.update { it.copy(slotNames = names) }
        }
    }

    /** Ganti nama pemain satu akun (dari Pengaturan sistem). */
    fun renameSlotName(slot: Int, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            characterRepo.renameSlot(slot, name)
            loadSlotNames()
            if (local.value.world != null) refreshSlots()
        }
    }

    /** Ganti nama pemain karakter yang sedang aktif (dari jendela karakter). */
    fun renameCurrentCharacter(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            characterRepo.setName(name)
            loadSlotNames()
        }
    }

    override fun worldLinkStart() = updateWorld { it.copy(stage = WorldStage.LINKING) }

    /** Animasi Link Start selesai: klaim bonus login harian otomatis. */
    override fun worldLinked() {
        viewModelScope.launch {
            val created = characterRepo.character.first().hasCreatedCharacter
            val reward = characterRepo.claimDailyBonus()
            val banner = when {
                reward == null -> "Selamat datang kembali di Aincrad."
                reward.levelsGained > 0 -> "Daily Login Bonus: +${reward.exp} EXP, +${reward.col} Gold. LEVEL UP! LV ${reward.newLevel}"
                else -> "Daily Login Bonus: +${reward.exp} EXP, +${reward.col} Gold."
            }
            if (!created) {
                updateWorld { it.copy(stage = WorldStage.CREATE, banner = banner) }
                return@launch
            }
            // Login kembali: muncul di altar save point terakhir (kota atau area field)
            val sp = characterRepo.character.first().savePoint
            val area = WorldArea.entries.firstOrNull { it.name == sp }
            val region = area?.let { com.aincrad.launcher.ui.world.field.FieldRegions.of(it) }?.takeIf { area != WorldArea.ARENA }
            when {
                area != null && area.city -> {
                    com.aincrad.launcher.ui.world.requestAltarSpawn(area)
                    enterCity(area)
                    updateWorld { it.copy(banner = banner) }
                }
                area != null && region != null -> {
                    fieldEngine().loadAtAltar(region)
                    lastField = area
                    updateWorld { it.copy(stage = WorldStage.FIELD, banner = null, fieldArea = area, location = area, statusOpen = false) }
                    fieldNotice(banner + "\nKembali ke save point: ${region.name}")
                }
                else -> updateWorld { it.copy(stage = WorldStage.MAP, banner = banner) }
            }
        }
    }

    /** Altar save point disentuh (kota atau area field). */
    override fun worldSavePoint(area: WorldArea) {
        viewModelScope.launch { characterRepo.setSavePoint(area.name) }
    }

    override fun onSavePoint(area: WorldArea) {
        soundManager.play(SaoSfx.ALERT)
        worldSavePoint(area)
        fieldNotice("Titik simpan diperbarui: ${com.aincrad.launcher.ui.world.field.FieldRegions.of(area)?.name ?: area.label}")
    }

    /** Dari Character Status: buka Character Creation saja. */
    fun editAvatar() {
        if (local.value.world?.stage == WorldStage.LOGIN) {
            worldSlotEditLook(characterRepo.currentSlot)
            return
        }
        closeMenu()
        local.update { it.copy(isCharacterOpen = false, world = WorldState(stage = WorldStage.CREATE, createOnly = true)) }
    }

    override fun saveAvatar(look: AvatarLook, name: String) {
        val createOnly = local.value.world?.createOnly == true
        val fromLogin = local.value.world?.fromLogin == true
        val draft = local.value.world?.draftLook
        viewModelScope.launch {
            characterRepo.saveAvatar(look)
            if (name.isNotBlank()) characterRepo.setName(name)
            // potret 3D akun: pakai hasil pratinjau bila tampilannya sama, selain itu dibuat ulang di dunia 3D
            val slotDir = systemActions.char3dDir("slot${characterRepo.currentSlot}")
            val prev = systemActions.char3dDir("preview")
            runCatching {
                slotDir.deleteRecursively()
                if (draft == look && prev.exists()) prev.copyRecursively(slotDir, overwrite = true)
            }
            portraitTries = 0
            updateWorld { it.copy(draftLook = null, draftName = null) }
            if (fromLogin) {
                updateWorld { it.copy(stage = WorldStage.LOGIN, fromLogin = false) }
                refreshSlots()
                refreshPortraits(gearToo = false)
                return@launch
            }
            if (createOnly) {
                closeWorld()
                openCharacter()
            } else {
                updateWorld { it.copy(stage = WorldStage.MAP) }
            }
        }
    }

    override fun cancelCreate() {
        updateWorld { it.copy(draftLook = null, draftName = null) }
        if (local.value.world?.fromLogin == true || !uiState.value.character.hasCreatedCharacter) {
            updateWorld { it.copy(stage = WorldStage.LOGIN, fromLogin = false) }
            refreshSlots()
            return
        }
        if (local.value.world?.createOnly == true) {
            closeWorld()
            openCharacter()
        } else {
            updateWorld { it.copy(stage = WorldStage.MAP) }
        }
    }

    override fun worldHunt() {
        viewModelScope.launch {
            val c = characterRepo.character.first()
            startBattle(c, Bestiary.randomFor(c.level))
        }
    }

    override fun worldBoss() {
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

    override fun worldBattleAction(action: BattleAction) {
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

    override fun worldBattleFinish(huntAgain: Boolean) {
        val battle = local.value.world?.battle
        val banner = if (battle == null) null else when (battle.result) {
            BattleResult.VICTORY -> buildString {
                append("Menang melawan ${battle.monster.name}: +${battle.monster.exp} EXP, +${battle.monster.col} Gold.")
                battle.droppedItemId?.let { append(" Drop: ${ItemCatalog.get(it)?.name}. Pasang di STATUS.") }
            }
            BattleResult.DEFEAT -> "Kalah... Perkuat stat & equipment sebelum mencoba lagi."
            BattleResult.FLED -> "Kamu kabur ke kota."
            else -> null
        }
        if (huntAgain) {
            worldHunt()
        } else {
            updateWorld { it.copy(stage = WorldStage.CITY, battle = null, banner = banner) }
            banner?.let { fieldNotice(it) }
        }
    }

    // ---------------- World Map, Field, Shop ----------------

    override fun worldOpenMap() = updateWorld {
        it.copy(stage = WorldStage.MAP, battle = null, statusOpen = false, mapReturn = if (it.stage == WorldStage.MAP) it.mapReturn else it.stage)
    }

    override fun worldMapBack() = updateWorld {
        it.copy(stage = if (it.mapReturn == WorldStage.FIELD || it.mapReturn == WorldStage.CITY) it.mapReturn else WorldStage.CITY)
    }

    // ---------------- Colosseum ----------------

    override fun worldOpenColosseum() = updateWorld { it.copy(stage = WorldStage.COLOSSEUM, statusOpen = false, banner = null) }

    private val npcNames = listOf("Raven", "Selene", "Garrick", "Mira", "Tobias", "Lyra", "Darius", "Elara", "Fenn", "Ishara", "Kael", "Nadia", "Bram", "Sora", "Veyla")

    override fun worldArenaStart(config: com.aincrad.launcher.ui.world.ArenaConfig) {
        val c = uiState.value.character
        val e = fieldEngine()
        val rnd = kotlin.random.Random.Default
        when (config.mode) {
            com.aincrad.launcher.ui.world.ArenaMode.BOSS -> {
                val all = com.aincrad.launcher.ui.world.field.FieldRegions.allBosses()
                val (reg, b) = all.getOrNull(config.bossIndex) ?: all.random(rnd)
                val diff = reg.zones.firstOrNull { it.id == b.zoneId }?.difficulty ?: 1f
                val lv = if (b.rank == 2) reg.maxLv + 4 else reg.levelAt(diff) + 3
                val def = e.bossDef(b.baseId, b.name, lv, b.rank, b.uniqueDrop)
                e.startArena(b.name, "BOSS", listOf(com.aincrad.launcher.ui.world.field.ArenaFoe(def, b.rank, if (b.rank == 2) 1.9f else 1.45f)))
            }
            com.aincrad.launcher.ui.world.ArenaMode.NPC -> {
                val n = config.npcCount.coerceIn(1, 3)
                val tough = if (n == 1) 1f else 0.8f
                val names = npcNames.shuffled(rnd)
                val foes = (0 until n).map { i ->
                    val lv = if (config.npcSameLevel) c.level else (c.level + rnd.nextInt(-3, 6)).coerceAtLeast(1)
                    val cls = com.aincrad.launcher.domain.model.CharClass.entries.random(rnd)
                    val look = com.aincrad.launcher.domain.model.AvatarLook(
                        race = com.aincrad.launcher.domain.model.Race.entries.random(rnd),
                        charClass = cls,
                        gender = com.aincrad.launcher.domain.model.Gender.entries.random(rnd),
                        hairColor = rnd.nextInt(com.aincrad.launcher.domain.model.AvatarPalette.hair.size),
                        outfitColor = rnd.nextInt(com.aincrad.launcher.domain.model.AvatarPalette.outfit.size),
                        skinTone = rnd.nextInt(com.aincrad.launcher.domain.model.AvatarPalette.skin.size),
                        hairStyle = com.aincrad.launcher.domain.model.HairStyle.entries.random(rnd),
                        eyeColor = rnd.nextInt(com.aincrad.launcher.domain.model.AvatarPalette.eyes.size),
                        expression = com.aincrad.launcher.domain.model.Expression.ANGRY,
                    )
                    val ranged = cls == com.aincrad.launcher.domain.model.CharClass.ARCHER || cls == com.aincrad.launcher.domain.model.CharClass.MAGE
                    com.aincrad.launcher.ui.world.field.ArenaFoe(e.npcDef("${names[i]} · ${cls.label}", lv, tough), look = look, ranged = ranged)
                }
                e.startArena(if (n == 1) foes[0].def.name else "1 vs $n", "NPC", foes)
            }
            com.aincrad.launcher.ui.world.ArenaMode.PVP -> {
                e.startMoba(config.pvpSize)
            }
            else -> {
                showInfo("Mode ${config.mode.label} butuh akun online dan segera hadir.")
                return
            }
        }
        soundManager.play(SaoSfx.ALERT)
        updateWorld { it.copy(stage = WorldStage.FIELD, arena = config, statusOpen = false, fieldArea = WorldArea.ARENA) }
    }

    override fun worldArenaAgain() {
        val cfg = local.value.world?.arena ?: com.aincrad.launcher.ui.world.ArenaConfig()
        worldArenaStart(cfg)
    }

    override fun worldArenaExit() {
        engine?.leaveArena()
        updateWorld { it.copy(stage = WorldStage.COLOSSEUM) }
    }

    /** Bonus juara Colosseum (di luar EXP/Gold tiap lawan yang sudah didapat saat menjatuhkannya). */
    override fun onArenaEnd(win: Boolean) {
        val a = engine?.arena ?: return
        if (!win) {
            fieldNotice("Kalah di Colosseum. Tidak ada penalti, coba lagi!")
            return
        }
        val c = uiState.value.character
        val bonusCol = (80L + c.level * 25L) * a.total
        val bonusExp = (40L + c.level * 12L) * a.total
        val beltChance = if (a.modeLabel == "BOSS") 0.08f else 0.04f * a.total
        viewModelScope.launch {
            soundManager.play(SaoSfx.ALERT)
            characterRepo.addCol(bonusCol)
            val exp = characterRepo.addExp(bonusExp)
            val belt = kotlin.random.Random.nextFloat() < beltChance && characterRepo.grantItem("u_champion_belt")
            fieldNotice("JUARA! Bonus +$bonusExp EXP, +$bonusCol Gold" + if (belt) "\nDrop unik: Sabuk Juara Colosseum!" else "")
            fieldLevelUp(exp)
        }
    }

    /** Teleport antar kota dari kristal di Aula Utama (satu-satunya jalan pindah kota). */
    /** Perbarui gerbang kota yang terbuka di field sesuai kota yang sudah dikunjungi. */
    private fun refreshOpenCities() {
        val e = engine ?: return
        e.gateLock = { a ->
            val ch = uiState.value.character
            when {
                !com.aincrad.launcher.ui.world.floorOpen(ch, a.floor) -> "Floor ${a.floor} terkunci · " + com.aincrad.launcher.ui.world.floorLockText(a.floor)
                a.city && !com.aincrad.launcher.ui.world.cityWalkable(ch, a) -> "Gerbang ${a.label} terkunci · kunjungi ${com.aincrad.launcher.ui.world.cityPrev(a)?.label ?: "kota sebelumnya"} dulu"
                else -> null
            }
        }
    }

    /** Masuk kota: tandai sudah dikunjungi (membuka teleport & kota berikutnya). */
    private fun enterCity(city: WorldArea) {
        engine?.stopNav()
        val first = !com.aincrad.launcher.ui.world.cityVisited(uiState.value.character, city)
        updateWorld { it.copy(stage = WorldStage.CITY, city = city, location = city, banner = null, statusOpen = false) }
        viewModelScope.launch {
            characterRepo.markCityVisited(city.name)
            if (first && city == WorldArea.ARCHOS) {
                soundManager.play(SaoSfx.ALERT)
                fieldNotice("Kota besar ditemukan: ${city.label}! Selamat datang di Floor 3. Alun-alun Agung, 4 distrik, bank akun, kuil & dermaga kapal udara kini terbuka.")
            } else if (first && city.floor == 2) {
                soundManager.play(SaoSfx.ALERT)
                fieldNotice("Kota baru ditemukan: ${city.label}! Selamat datang di Floor 2. Teleport ke kota ini kini terbuka.")
            } else if (first && city != WorldArea.TOWN) {
                soundManager.play(SaoSfx.ALERT)
                val next = com.aincrad.launcher.ui.world.CITY_CHAIN.getOrNull(com.aincrad.launcher.ui.world.CITY_CHAIN.indexOf(city) + 1)
                fieldNotice("Kota baru ditemukan: ${city.label}! Teleport ke kota ini kini terbuka." + (next?.let { " Berikutnya: ${it.label}." } ?: ""))
            }
        }
    }

    override fun worldTeleport(city: WorldArea) {
        val c = uiState.value.character
        if (!com.aincrad.launcher.ui.world.cityVisited(c, city)) {
            showInfo("${city.label} belum ditemukan. Jalan kaki lewat field dari ${com.aincrad.launcher.ui.world.cityPrev(city)?.label ?: "kota sebelumnya"} ke gerbang ${city.label}, lalu teleport akan terbuka.")
            return
        }
        val (lv, cost) = com.aincrad.launcher.ui.world.teleportReq(city)
        if (c.level < lv) { showInfo("Butuh LV $lv untuk teleport ke ${city.label}."); return }
        if (c.col < cost) { showInfo("Gold kurang. Teleport ke ${city.label} butuh ${com.aincrad.launcher.domain.model.formatAmount(cost)} Gold."); return }
        viewModelScope.launch {
            characterRepo.addCol(-cost)
            soundManager.play(SaoSfx.ALERT)
            enterCity(city)
            fieldNotice("✦ Teleport ke ${city.label}")
        }
    }

    override fun worldGo(area: WorldArea) {
        val w = local.value.world
        val c = uiState.value.character
        if (!com.aincrad.launcher.ui.world.floorOpen(c, area.floor)) {
            showInfo("Floor ${area.floor} masih terkunci. " + com.aincrad.launcher.ui.world.floorLockText(area.floor))
            return
        }
        val from = if (w?.stage == WorldStage.MAP) w.mapReturn else w?.stage
        val inField = from == WorldStage.FIELD && engine?.arena == null
        // Kota: teleport bila sudah ditemukan, jalan kaki bila sudah terbuka
        if (area.city && w != null && (area != w.city || inField)) {
            when {
                area == w.city && inField -> walkTo(area)
                com.aincrad.launcher.ui.world.cityVisited(c, area) -> worldTeleport(area)
                com.aincrad.launcher.ui.world.cityWalkable(c, area) -> walkTo(area)
                else -> showInfo("${area.label} masih terkunci. Kota harus dibuka berurutan: Dawnhold → Pelabuhan Marisa → Desa Sylvaria → Benteng Ironcrest. Kunjungi ${com.aincrad.launcher.ui.world.cityPrev(area)?.label} dulu.")
            }
            return
        }
        // Area open world: jalan kaki lewat gerbang (tanpa ambush)
        if (com.aincrad.launcher.ui.world.field.FieldRegions.isField(area) && w != null) {
            walkTo(area)
            return
        }
        when {
            area.city -> enterCity(area)
            area == WorldArea.ARENA -> {
                if (from == WorldStage.CITY || from == WorldStage.COLOSSEUM || from == WorldStage.LOGIN || from == null) worldOpenColosseum()
                else showInfo("Colosseum ada di gerbang setiap kota. Masuk ke kota terdekat dulu, lalu pilih Colosseum di Penjaga Gerbang.")
            }
        }
    }

    /** Jalan kaki ke area/kota [target] lewat open world: keluar kota dulu bila perlu. */
    private fun walkTo(target: WorldArea) {
        val w = local.value.world ?: return
        val from = if (w.stage == WorldStage.MAP) w.mapReturn else w.stage
        val e = fieldEngine()
        if (from == WorldStage.FIELD && e.arena == null) {
            if (e.region.area == target) {
                updateWorld { it.copy(stage = WorldStage.FIELD) }
                return
            }
            e.navToArea(target, hunt = false)
            updateWorld { it.copy(stage = WorldStage.FIELD) }
        } else {
            leaveCity(target)
        }
        fieldNotice("Berjalan ke ${target.label}…")
    }

    override fun worldOpenShop() = updateWorld {
        it.copy(stage = WorldStage.SHOP, shopReturn = if (it.stage == WorldStage.SHOP) it.shopReturn else it.stage)
    }

    override fun shopClose() = updateWorld { it.copy(stage = it.shopReturn) }

    override fun worldOpenShopTab(tab: ShopTab) = updateWorld {
        it.copy(stage = WorldStage.SHOP, shopTab = tab, shopReturn = if (it.stage == WorldStage.SHOP) it.shopReturn else it.stage)
    }

    override fun worldCloseStatus() = updateWorld { it.copy(statusOpen = false) }

    override fun worldAllocateStat(stat: StatType) = allocateStat(stat)

    override fun worldEquip(itemId: String) = equipItem(itemId)

    override fun worldUnequip(slot: EquipSlot) = unequip(slot)

    override fun worldEditAvatar() = updateWorld { it.copy(stage = WorldStage.CREATE, createOnly = false, statusOpen = false) }

    override fun worldClaimQuest() {
        viewModelScope.launch {
            val update = characterRepo.claimQuest()
            if (update == null) {
                showInfo("Target quest belum tercapai.")
                return@launch
            }
            soundManager.play(SaoSfx.ALERT)
            val extra = buildString {
                update.quest.rewardItemId?.let { append("\n+ ${ItemCatalog.get(it)?.name}") }
                update.quest.rewardBag.forEach { (id, n) -> append("\n+ ${n}x ${BagItems.names[id]}") }
            }
            val lvl = update.exp?.takeIf { it.levelsGained > 0 }?.let { "\nLEVEL UP! LV ${it.newLevel}" }.orEmpty()
            showInfo("QUEST SELESAI: ${update.quest.title}\n+${update.quest.rewardExp} EXP, +${update.quest.rewardCol} Gold$extra$lvl")
        }
    }

    override fun worldBuyMount(mountId: String) {
        viewModelScope.launch {
            val error = characterRepo.buyMount(mountId)
            if (error != null) {
                showInfo(error)
            } else {
                soundManager.play(SaoSfx.ALERT)
                showInfo("Kamu mendapatkan ${Mounts.get(mountId)?.name}! Tunggangan langsung dinaiki.")
            }
        }
    }

    override fun worldSetMount(mountId: String?) {
        viewModelScope.launch { characterRepo.setMount(mountId) }
    }

    override fun worldToggleMount() {
        val c = uiState.value.character
        val next = if (c.mount != null) null else c.ownedMounts.mapNotNull { Mounts.get(it) }.maxByOrNull { it.grade }?.id
        worldSetMount(next)
    }

    override fun fieldEngine(): FieldEngine = engine ?: FieldEngine(this).also { e ->
        e.character = uiState.value.character
        e.hp = e.maxHp
        e.mp = e.maxMp
        engine = e
        refreshOpenCities()
        e.loadRegion(com.aincrad.launcher.ui.world.field.FieldRegions.all.first(), WorldArea.TOWN)
    }

    override fun shopBuyEquipment(itemId: String, withDiamond: Boolean) {
        viewModelScope.launch {
            val error = characterRepo.buyEquipment(itemId, withDiamond)
            if (error != null) showInfo(error) else soundManager.play(SaoSfx.ALERT)
        }
    }

    override fun shopSellEquipment(itemId: String) {
        viewModelScope.launch {
            if (characterRepo.sellEquipment(itemId) == null) showInfo("Item ini tidak bisa dijual (sedang dipakai?).")
        }
    }

    override fun shopBuyGood(goodId: String, qty: Int) {
        viewModelScope.launch { characterRepo.buyGood(goodId, qty)?.let { showInfo(it) } }
    }

    override fun shopSellGood(goodId: String, qty: Int) {
        viewModelScope.launch {
            if (characterRepo.sellGood(goodId, qty) == null) showInfo("Stok tidak cukup.")
        }
    }

    override fun shopExchange(diamonds: Long) {
        viewModelScope.launch {
            if (!characterRepo.exchangeDiamond(diamonds)) showInfo("Diamond tidak cukup.")
        }
    }

    override fun shopRedeem(code: String, kind: RedeemKind) {
        viewModelScope.launch {
            val message = characterRepo.redeem(code, kind)
            if (message.startsWith("Berhasil")) soundManager.play(SaoSfx.ALERT)
            showInfo(message)
        }
    }

    override fun shopTopUp(pack: TopUpPack) {
        showInfo(
            "Pembelian ${pack.diamonds} Diamond (${pack.priceLabel}) belum tersedia: " +
                "pembayaran dalam aplikasi belum dipasang di versi ini.\n\nGunakan kode kupon di bagian atas tab Top Up.",
        )
    }

    // FieldEvents ------------------------------------------------------

    override fun onKill(monster: MonsterDef, dropItemId: String?) = fieldKill(monster, dropItemId)

    override fun onGather(nodeType: String) = fieldGather(nodeType)

    override fun onUsePotion(itemId: String): Boolean {
        val e = engine ?: return false
        val count = e.character.bag[itemId] ?: 0
        if (count <= 0) return false
        // Kurangi lokal dulu agar responsif; repository menyimpan permanen.
        e.character = e.character.copy(bag = e.character.bag + (itemId to count - 1))
        fieldConsume(itemId)
        return true
    }

    override fun onDeath() = fieldDeath()

    /** Pemain melewati gerbang: masuk kota, atau pindah ke area open world tetangga. */
    override fun onExit(area: WorldArea) {
        soundManager.play(SaoSfx.MENU_OPEN)
        val e = fieldEngine()
        if (area.city) {
            enterCity(area)
            return
        }
        val r = com.aincrad.launcher.ui.world.field.FieldRegions.of(area) ?: return
        val prev = e.region.area
        e.loadRegion(r, prev)
        lastField = area
        updateWorld { it.copy(fieldArea = area, location = area) }
        val c = uiState.value.character
        if (r.floor != com.aincrad.launcher.ui.world.field.FieldRegions.of(prev)?.floor && r.floor >= 3)
            fieldNotice("✦ FLOOR ${r.floor} · ARCHOS\nMonster jauh lebih kuat, Elite lebih sering, skill area lebih cepat. Ajak party NPC. ${r.name} disarankan ${r.levels}.")
        else if (r.floor != com.aincrad.launcher.ui.world.field.FieldRegions.of(prev)?.floor && r.floor >= 2)
            fieldNotice("✦ FLOOR ${r.floor} · URBUS\nMonster lebih kuat & agresif, ada monster Elite dan skill area. ${r.name} disarankan ${r.levels}.")
        else if (c.level + 4 < r.minLv) fieldNotice("Hati-hati! ${r.name} disarankan ${r.levels}.")
    }


    private fun fieldNotice(text: String) = updateWorld { it.copy(notice = text, noticeId = it.noticeId + 1) }

    private fun fieldLevelUp(result: ExpResult?) {
        if (result == null || result.levelsGained <= 0) return
        soundManager.play(SaoSfx.ALERT)
        val before = com.aincrad.launcher.domain.model.LevelTier.of(result.newLevel - result.levelsGained)
        val after = com.aincrad.launcher.domain.model.LevelTier.of(result.newLevel)
        if (after == com.aincrad.launcher.domain.model.LevelTier.GOD && !uiState.value.character.godTierUnlocked) {
            fieldNotice("MAX LV ${result.newLevel}!  God Tier terbuka setelah semua misi utama Floor 7 selesai.")
            return
        }
        if (after != before) {
            fieldNotice(
                if (after == com.aincrad.launcher.domain.model.LevelTier.GOD)
                    "★ GOD TIER ★  LV ${result.newLevel} tercapai! Level maksimal. ATK, DEF, HP & MP ×1,25."
                else
                    "LEVEL UP!  LV ${result.newLevel}  ·  Tingkat baru: ${after.label} (ATK, DEF, HP & MP ×${after.power})"
            )
            return
        }
        fieldNotice("LEVEL UP!  LV ${result.newLevel}  ·  +${result.points} stat points")
    }

    fun fieldKill(monster: MonsterDef, dropItemId: String?) {
        viewModelScope.launch {
            characterRepo.addCol(monster.col)
            val exp = characterRepo.addExp((monster.exp * uiState.value.character.blessingExpMul()).toLong())
            if (dropItemId != null) {
                val item = ItemCatalog.get(dropItemId)
                if (characterRepo.grantItem(dropItemId)) {
                    fieldNotice("Item drop: ${item?.name}! Pasang di Status.")
                } else if (item != null) {
                    // Sudah dimiliki: otomatis dijual
                    characterRepo.addCol(item.sellPrice)
                    fieldNotice("Drop ${item.name} (duplikat) dijual: +${item.sellPrice} Gold")
                }
            }
            BagItems.monsterMaterial[monster.id]?.let { (materialId, chance) ->
                if (kotlin.random.Random.nextFloat() < chance) characterRepo.changeBag(materialId, 1)
            }
            fieldLevelUp(exp)
            handleQuest(characterRepo.reportQuestAction(QuestType.KILL, monster.id))
            characterRepo.addPetExp((monster.exp / 2).toInt().coerceAtLeast(1))?.let { lv -> fieldNotice("Pet naik ke LV $lv!") }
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

    fun fieldDeath() = fieldNotice("HP habis! Kamu akan bangkit di gerbang area.")

    private fun handleQuest(updates: List<QuestUpdate>) {
        updates.forEach { handleQuest(it) }
    }

    private fun handleQuest(update: QuestUpdate?) {
        update ?: return
        if (update.ready) {
            soundManager.play(SaoSfx.ALERT)
            val giver = com.aincrad.launcher.domain.model.SideQuests.giver(update.quest.giver)?.name ?: "Tetua"
            fieldNotice("Target \"${update.quest.title}\" tercapai!\nKetuk quest di panel kiri → LAPOR ke $giver.")
            return
        }
        if (update.completed) {
            soundManager.play(SaoSfx.ALERT)
            val extra = buildString {
                update.quest.rewardItemId?.let { append(" + ${ItemCatalog.get(it)?.name}") }
                update.quest.rewardBag.forEach { (id, n) -> append(" + ${n}x ${BagItems.names[id]}") }
            }
            fieldNotice("QUEST SELESAI: ${update.quest.title}\n+${update.quest.rewardExp} EXP, +${update.quest.rewardCol} Gold$extra")
            fieldLevelUp(update.exp)
        }
    }

    override fun worldComingSoon(feature: String) = showInfo("$feature segera hadir di update berikutnya.")

    override fun worldOpenStatus() {
        if (local.value.world != null) updateWorld { it.copy(statusOpen = true, statusPage = 0) } else openCharacter()
    }

    override fun closeWorld() {
        engine = null
        local.update { it.copy(world = null) }
    }

    private fun onWorldBack(world: WorldState) {
        if (world.statusOpen) {
            worldCloseStatus()
            return
        }
        when (world.stage) {
            WorldStage.BATTLE -> if (world.battle?.result == BattleResult.ONGOING) {
                worldBattleAction(BattleAction.FLEE)
            } else {
                worldBattleFinish(false)
            }
            WorldStage.LINKING -> Unit
            WorldStage.FIELD, WorldStage.HUB, WorldStage.CITY -> worldOpenMap()
            WorldStage.SHOP -> shopClose()
            WorldStage.MAP -> closeWorld()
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
            DialogAction.OpenAccessibility -> requireAvailable(systemActions.openAccessibilitySettings())
            DialogAction.Dismiss -> Unit
        }
    }

    fun onDialogDismiss() = local.update { it.copy(dialog = null) }

    private fun assignToFirstEmptySlot(appKey: String) {
        val favorites = uiState.value.favorites
        if (favorites.any { it?.key == appKey }) return showInfo("Item ini sudah ada di slot Sword Skill.")
        val slot = favorites.indexOfFirst { it == null }.takeIf { it >= 0 } ?: favorites.size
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

    /** Aplikasi browser yang menunggu pilihan: buka aslinya (mis. Chrome) atau SAO Browser. */
    var browserChoice by androidx.compose.runtime.mutableStateOf<AppInfo?>(null)
        private set

    fun chooseBrowser(useSao: Boolean) {
        val app = browserChoice ?: return
        browserChoice = null
        if (appRepository.launchApp(app, sao = useSao)) {
            closeMenu()
            viewModelScope.launch { announceLevelUp(characterRepo.onAppLaunched()) }
        } else showInfo("Gagal membuka ${app.label}.")
    }

    fun dismissBrowserChoice() { browserChoice = null }

    private fun launchApp(app: AppInfo) {
        // Browser (Chrome dll.): tanyakan dulu, buka aslinya atau SAO Browser
        if (saoAppsEnabled && appRepository.saoActivityFor(app.packageName)?.endsWith("SaoBrowserActivity") == true) {
            browserChoice = app
            return
        }
        // Contacts Xiaomi (com.android.contacts) berisi Telepon & Kontak: hanya ikon Telepon yang dialihkan.
        val redirect = saoAppsEnabled && !(app.packageName == "com.android.contacts" && !app.activityName.contains("Dial", ignoreCase = true) && !app.label.contains("Telepon") && !app.label.contains("Phone"))
        if (appRepository.launchApp(app, sao = redirect)) {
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
        val org = s.organizer
        val filtered = base
            .asSequence()
            // Aplikasi tersembunyi tidak tampil di daftar (tetap bisa dicari)
            .filter { q.isNotEmpty() || it.key !in org.hiddenApps }
            .filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
            .let { seq ->
                if (q.isNotEmpty()) seq.sortedByDescending { it.label.startsWith(q, ignoreCase = true) }.toList()
                else if (tab == BuiltInCategories.RECENT) seq.toList()
                else when (org.appSort) {
                    1 -> seq.sortedByDescending { it.label.lowercase() }.toList()
                    2 -> seq.sortedWith(compareBy({ categoryNames[it.category] ?: it.category }, { it.label.lowercase() })).toList()
                    3 -> { val rank = l.recentPackages.withIndex().associate { it.value to it.index }; seq.sortedWith(compareBy({ rank[it.packageName] ?: Int.MAX_VALUE }, { it.label.lowercase() })).toList() }
                    else -> seq.sortedBy { it.label.lowercase() }.toList()
                }
            }

        val byKey = apps.associateBy { it.key }
        val favorites = s.favoriteKeys.map { k -> k?.let(byKey::get) }

        val cq = l.contactsQuery.trim()
        val folder = l.contactFolder?.takeIf { it in org.contactFolders }
        val visibleContacts = l.allContacts
            .filter { it.id !in org.hiddenContacts }
            .filter { when (org.contactFilter) { 1 -> !it.phone.isNullOrBlank(); 2 -> it.photoUri != null; else -> true } }
            .filter { folder == null || org.contactFolderOf[it.id] == folder }
            .let { if (org.contactSort == 1) it.sortedByDescending { m -> m.name.lowercase() } else it.sortedBy { m -> m.name.lowercase() } }
        val contactList = if (cq.isEmpty()) {
            visibleContacts
        } else {
            val digits = cq.filter { it.isDigit() }
            visibleContacts.filter { m ->
                m.name.contains(cq, ignoreCase = true) ||
                    (digits.isNotEmpty() && m.phone?.filter { it.isDigit() }?.contains(digits) == true)
            }
        }

        return LauncherUiState(
            hud = PlayerHudState(
                // Status halaman utama: nama karakter (akun) yang sedang dipilih; ID pemain hanya cadangan
                playerName = c.name.ifBlank { s.playerName },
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
            slotNames = l.slotNames,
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
            character = c.copy(name = c.name.ifBlank { s.playerName }),
            isCharacterOpen = l.isCharacterOpen,
            contacts = contactList,
            contactsTotal = l.allContacts.size,
            organizer = org,
            allApps = apps.sortedBy { it.label.lowercase() },
            allContacts = l.allContacts,
            menuCategories = run {
                val order = org.menuOrder.mapNotNull { n -> SaoMenuCategory.entries.firstOrNull { it.name == n } }
                (order + SaoMenuCategory.entries.filter { it !in order }).filter { it == SaoMenuCategory.SYSTEM || it.name !in org.menuHidden }
            },
            contactFolder = folder,
            contactsQuery = l.contactsQuery,
            otherLaunchers = l.otherLaunchers,
            gestures = s.gestures,
            hideNavBar = s.hideNavBar,
            hideStatusBar = s.hideStatusBar,
            globalGestureNav = l.globalGestureNav,
            saoApps = s.saoApps,
            sidebarRight = s.sidebarRight,
            honeycomb = s.honeycomb,
            iconScale = s.iconScale,
            showHint = s.showHint,
            homeStyle = s.homeStyle,
            gesture = s.gesture,
            gestureServiceOn = l.gestureServiceOn,
            isNewsOpen = l.isNewsOpen,
            newsFromLeft = l.newsFromLeft,
            world = l.world,
            homeShortcuts = s.homeShortcuts.mapNotNull { byKey[it] },
            pendingHomeAdd = l.pendingHomeAdd,
        )
    }

    companion object {
        const val GRANT_COMMAND = "pm grant com.aincrad.saolauncherx android.permission.WRITE_SECURE_SETTINGS"
        const val GLOBAL_NAV_GUIDE =
            "Menyembunyikan navigasi bawah di SEMUA aplikasi butuh izin khusus yang hanya bisa diberikan sekali lewat Wireless debugging. Tidak perlu root dan tidak membuka bootloader.\n\n" +
                "1. Settings > About phone > ketuk \"OS version\" 7x sampai Developer options aktif.\n" +
                "2. Settings > Additional settings > Developer options > nyalakan Wireless debugging (harus tersambung Wi-Fi).\n" +
                "3. Pasang Shizuku dari Play Store, buka, pilih Start via Wireless debugging, lalu pair dengan kode dari notifikasi.\n" +
                "4. Pasang aShell (gratis, Play Store), izinkan Shizuku, lalu tempel perintah ini (SUDAH OTOMATIS DISALIN, tinggal tekan lama > Paste):\n" +
                "pm grant com.aincrad.saolauncherx android.permission.WRITE_SECURE_SETTINGS\n" +
                "Jika muncul SecurityException: Developer options > nyalakan \"USB debugging (Security settings)\", lalu ulangi perintah.\n" +
                "5. Kembali ke SAO Launcher dan nyalakan lagi opsi ini.\n" +
                "6. PENTING: matikan USB debugging (Security settings), Wireless debugging dan Developer options lagi. Izin tetap tersimpan sampai aplikasi di-uninstall.\n\n" +
                "PERINGATAN: sebagian aplikasi bank/e-wallet menolak dibuka selama Developer options atau debugging aktif. " +
                "Karena itu langkah 6 wajib. HP tidak di-root atau di-crack, jadi setelah dimatikan aplikasi bank berjalan normal.\n\n" +
                "Catatan: perilaku ini milik HyperOS. Di sebagian versi, pengaturan bisa diabaikan sampai HP di-restart."
        const val OPTION_OPEN = "open"
        const val OPTION_SLOT = "slot"
        const val OPTION_CATEGORY = "category"
        const val OPTION_INFO = "info"
        const val OPTION_UNINSTALL = "uninstall"
        const val OPTION_AUTO = "__auto__"
        const val OPTION_HOME = "home"
        const val OPTION_REMOVE_HOME = "remove_home"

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
