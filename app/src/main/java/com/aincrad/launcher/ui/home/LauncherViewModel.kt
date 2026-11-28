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
import com.aincrad.launcher.data.repository.CharacterRepository
import com.aincrad.launcher.data.repository.ExpResult
import com.aincrad.launcher.data.repository.AppRepository
import com.aincrad.launcher.data.repository.ContactsRepository
import com.aincrad.launcher.data.repository.DeviceStatusRepository
import com.aincrad.launcher.data.settings.FAVORITE_SLOTS
import com.aincrad.launcher.data.settings.LauncherSettings
import com.aincrad.launcher.data.settings.SettingsSnapshot
import com.aincrad.launcher.domain.model.AppCategory
import com.aincrad.launcher.domain.model.AppInfo
import com.aincrad.launcher.domain.model.BatteryStatus
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.StatType
import com.aincrad.launcher.domain.model.DeviceInfo
import com.aincrad.launcher.domain.model.NetworkStatus
import com.aincrad.launcher.domain.model.PartyMember
import com.aincrad.launcher.domain.model.PlayerHudState
import com.aincrad.launcher.domain.model.QuickSkill
import com.aincrad.launcher.domain.model.QuickSkillState
import com.aincrad.launcher.ui.components.SaoDialogType
import com.aincrad.launcher.ui.components.SaoMenuCategory
import com.aincrad.launcher.ui.theme.SaoThemeId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aksi yang dijalankan saat tombol O pada dialog ditekan. */
sealed interface DialogAction {
    data class AddToSlot(val appKey: String) : DialogAction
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

data class LauncherUiState(
    val hud: PlayerHudState = PlayerHudState(),
    val battery: BatteryStatus = BatteryStatus(),
    val isMenuOpen: Boolean = false,
    val selectedCategory: SaoMenuCategory? = null,
    val query: String = "",
    val inventoryTab: AppCategory = AppCategory.ALL,
    val inventoryApps: List<AppInfo> = emptyList(),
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
    /** Bertambah setiap kali kolom search harus difokuskan (Swipe Up). */
    val searchFocusToken: Int = 0,
    val character: CharacterState = CharacterState(),
    val isCharacterOpen: Boolean = false,
    val contacts: List<PartyMember> = emptyList(),
    val contactsTotal: Int = 0,
    val contactsQuery: String = "",
    val accessibilityEnabled: Boolean = false,
    val otherLaunchers: List<HomeApp> = emptyList(),
)

/** State lokal UI yang tidak berasal dari repository. */
private data class LocalState(
    val isMenuOpen: Boolean = false,
    val selectedCategory: SaoMenuCategory? = null,
    val query: String = "",
    val inventoryTab: AppCategory = AppCategory.ALL,
    val pendingSlot: Int? = null,
    val dialog: SaoDialogState? = null,
    val searchFocusToken: Int = 0,
    val wifiEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val party: List<PartyMember> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val deviceInfo: DeviceInfo? = null,
    val screenTimeTodayMillis: Long? = null,
    val hasUsageAccess: Boolean = false,
    val isCharacterOpen: Boolean = false,
    val allContacts: List<PartyMember> = emptyList(),
    val contactsQuery: String = "",
    val accessibilityEnabled: Boolean = false,
    val otherLaunchers: List<HomeApp> = emptyList(),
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

    // ------------------------------------------------------------------ menu & gesture

    fun openMenu(category: SaoMenuCategory? = null) {
        local.update { it.copy(isMenuOpen = true, selectedCategory = category ?: it.selectedCategory) }
        if (category == SaoMenuCategory.PROFILE) refreshProfileData()
        if (category == SaoMenuCategory.PARTY) refreshParty()
        if (category == SaoMenuCategory.CONTACTS) refreshContacts()
    }

    /** Swipe Up: buka Inventory dan fokuskan search. */
    fun openSearch() {
        local.update {
            it.copy(
                isMenuOpen = true,
                selectedCategory = SaoMenuCategory.INVENTORY,
                searchFocusToken = it.searchFocusToken + 1,
            )
        }
    }

    fun closeMenu() {
        local.update { it.copy(isMenuOpen = false, selectedCategory = null, query = "", pendingSlot = null, contactsQuery = "") }
    }

    fun onSelectCategory(category: SaoMenuCategory) {
        local.update {
            val next = if (it.selectedCategory == category) null else category
            it.copy(selectedCategory = next, pendingSlot = if (next == SaoMenuCategory.INVENTORY) it.pendingSlot else null)
        }
        when (category) {
            SaoMenuCategory.PROFILE -> refreshProfileData()
            SaoMenuCategory.PARTY -> refreshParty()
            SaoMenuCategory.SKILLS -> refreshSystemState()
            SaoMenuCategory.CONTACTS -> refreshContacts()
            SaoMenuCategory.SYSTEM -> refreshSystemState()
            else -> Unit
        }
    }

    /** @return true bila event Back dikonsumsi (launcher tidak pernah keluar). */
    fun onBack(): Boolean {
        val s = local.value
        when {
            s.dialog != null -> local.update { it.copy(dialog = null) }
            s.isCharacterOpen -> local.update { it.copy(isCharacterOpen = false) }
            s.pendingSlot != null -> local.update { it.copy(pendingSlot = null, selectedCategory = SaoMenuCategory.SKILLS) }
            s.selectedCategory != null -> local.update { it.copy(selectedCategory = null, query = "") }
            s.isMenuOpen -> closeMenu()
        }
        return true
    }

    /** Tombol Home ditekan saat launcher sudah di depan. */
    fun onHomePressed() {
        local.update { it.copy(dialog = null, isCharacterOpen = false) }
        closeMenu()
    }

    fun onResume() {
        refreshSystemState()
        if (local.value.selectedCategory == SaoMenuCategory.PROFILE) refreshProfileData()
        if (local.value.selectedCategory == SaoMenuCategory.PARTY) refreshParty()
        if (local.value.selectedCategory == SaoMenuCategory.CONTACTS) refreshContacts()
    }

    // ------------------------------------------------------------------ inventory

    fun onQueryChange(query: String) = local.update { it.copy(query = query) }

    fun onTabSelect(tab: AppCategory) = local.update { it.copy(inventoryTab = tab) }

    fun onAppClick(app: AppInfo) {
        val slot = local.value.pendingSlot
        if (slot != null) {
            viewModelScope.launch { settings.setFavorite(slot, app.key) }
            local.update { it.copy(pendingSlot = null, selectedCategory = SaoMenuCategory.SKILLS, query = "") }
            return
        }
        launchApp(app)
    }

    fun onAppLongClick(app: AppInfo) {
        showDialog(
            type = SaoDialogType.MESSAGE,
            title = "Item",
            message = "${app.label}\n\nPasang ke slot Sword Skill?",
            action = DialogAction.AddToSlot(app.key),
        )
    }

    fun requestUninstall(app: AppInfo) {
        showDialog(
            type = SaoDialogType.ALERT,
            title = "Alert",
            message = "Buang item \"${app.label}\" dari Inventory?\n(uninstall aplikasi)",
            action = DialogAction.Uninstall(app.packageName),
        )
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
            QuickSkill.NOTIFICATIONS -> return openNotifications()
            QuickSkill.QUICK_SETTINGS -> return runGlobal { systemActions.openQuickSettings() }
            QuickSkill.LOCK_SCREEN -> return runGlobal { systemActions.lockScreen() }
        }
        if (!ok) {
            showInfo("Skill \"${skill.label}\" belum bisa digunakan di perangkat ini.")
        }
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
        local.update { it.copy(pendingSlot = slot, selectedCategory = SaoMenuCategory.INVENTORY, query = "") }
    }

    // ------------------------------------------------------------------ party

    fun onContactsPermissionResult(granted: Boolean) {
        local.update { it.copy(hasContactsPermission = granted) }
        if (granted) {
            refreshParty()
            refreshContacts()
        } else showInfo("Tanpa izin kontak, Party tidak bisa menampilkan anggota.")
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

    fun openUsageAccess() = requireAvailable(systemActions.openUsageAccessSettings())
    fun openBatterySettings() = requireAvailable(systemActions.openBatterySettings())
    fun openWallpaperPicker() = requireAvailable(systemActions.openWallpaperPicker())
    fun openAndroidSettings() = requireAvailable(systemActions.openAndroidSettings())

    fun openNotifications() = runGlobal { systemActions.expandNotifications() }

    /** Aksi global butuh Accessibility Service; bila belum aktif, tampilkan panduan. */
    private fun runGlobal(action: () -> Boolean) {
        if (action()) {
            closeMenu()
            return
        }
        refreshSystemState()
        showDialog(
            type = SaoDialogType.ALERT,
            title = "System Commands",
            message = "Android hanya mengizinkan launcher membuka notifikasi lewat Aksesibilitas.\n\n" +
                "Tekan O, lalu buka \"Aplikasi terinstal\" → \"SAO Launcher X: System Commands\" → aktifkan.\n\n" +
                "Jika tombolnya abu-abu (Android 13+): Info aplikasi SAO Launcher X → menu ⋮ → \"Izinkan setelan terbatas\", lalu ulangi.",
            action = DialogAction.OpenAccessibility,
        )
    }

    fun openAccessibilitySettings() = requireAvailable(systemActions.openAccessibilitySettings())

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

    // ------------------------------------------------------------------ contacts

    fun onContactsQueryChange(query: String) = local.update { it.copy(contactsQuery = query) }

    fun openContactsApp() = requireAvailable(systemActions.openContactsApp())

    fun addNewContact() = requireAvailable(systemActions.addNewContact())

    // ------------------------------------------------------------------ character (RPG)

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
        showDialog(
            type = SaoDialogType.MESSAGE,
            title = "Level Up",
            message = "Selamat! Kamu naik ke LV ${result.newLevel}.\n+${result.levelsGained * CharacterState.POINTS_PER_LEVEL} stat points.\n\nTap HUD untuk membagi poin.",
            action = DialogAction.Dismiss,
            showCancel = false,
        )
    }

    private fun requireAvailable(ok: Boolean) {
        if (!ok) showInfo("Pengaturan ini tidak tersedia di perangkat ini.")
    }

    // ------------------------------------------------------------------ dialog

    fun onDialogConfirm() {
        val dialog = local.value.dialog ?: return
        local.update { it.copy(dialog = null) }
        when (val action = dialog.action) {
            is DialogAction.AddToSlot -> assignToFirstEmptySlot(action.appKey)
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
        val slot = favorites.indexOfFirst { it == null }
        if (slot < 0) return showInfo("Semua slot Sword Skill penuh. Tekan lama sebuah slot untuk melepasnya.")
        viewModelScope.launch { settings.setFavorite(slot, appKey) }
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
                accessibilityEnabled = systemActions.isAccessibilityEnabled(),
            )
        }
        viewModelScope.launch {
            val launchers = withContext(Dispatchers.IO) { runCatching { systemActions.otherLaunchers() }.getOrDefault(emptyList()) }
            local.update { it.copy(otherLaunchers = launchers) }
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
        apps: List<AppInfo>,
        loaded: Boolean,
        s: SettingsSnapshot,
        c: CharacterState,
        d: DeviceSnapshot,
    ): LauncherUiState {
        val q = l.query.trim()
        val filtered = apps
            .asSequence()
            .filter { l.inventoryTab == AppCategory.ALL || it.category == l.inventoryTab }
            .filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
            .let { seq -> if (q.isEmpty()) seq.toList() else seq.sortedByDescending { it.label.startsWith(q, ignoreCase = true) }.toList() }

        val byKey = apps.associateBy { it.key }
        val favorites = List(FAVORITE_SLOTS) { i -> s.favoriteKeys.getOrNull(i)?.let(byKey::get) }
        val level = c.level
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
                level = level,
                batteryPercent = d.battery.percent,
                isCharging = d.battery.isCharging,
                ramUsageFraction = d.ramUsage,
                signalLevel = d.network.signalLevel,
                isWifiConnected = d.network.isWifi,
                networkLabel = d.network.label,
            ),
            battery = d.battery,
            isMenuOpen = l.isMenuOpen,
            selectedCategory = l.selectedCategory,
            query = l.query,
            inventoryTab = l.inventoryTab,
            inventoryApps = filtered,
            isLoadingApps = !loaded,
            skills = listOf(
                QuickSkillState(QuickSkill.WIFI, isActive = l.wifiEnabled || d.network.isWifi),
                QuickSkillState(QuickSkill.BLUETOOTH, isActive = l.bluetoothEnabled),
                QuickSkillState(QuickSkill.FLASHLIGHT, isActive = d.torchOn, isAvailable = systemActions.hasFlash),
                QuickSkillState(QuickSkill.CAMERA),
                QuickSkillState(QuickSkill.CALCULATOR),
                QuickSkillState(QuickSkill.MUSIC),
                QuickSkillState(QuickSkill.NOTIFICATIONS),
                QuickSkillState(QuickSkill.QUICK_SETTINGS),
                QuickSkillState(QuickSkill.LOCK_SCREEN, isAvailable = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P),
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
            searchFocusToken = l.searchFocusToken,
            character = c.copy(name = s.playerName),
            isCharacterOpen = l.isCharacterOpen,
            contacts = contactList,
            contactsTotal = l.allContacts.size,
            contactsQuery = l.contactsQuery,
            accessibilityEnabled = l.accessibilityEnabled,
            otherLaunchers = l.otherLaunchers,
        )
    }

    companion object {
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
