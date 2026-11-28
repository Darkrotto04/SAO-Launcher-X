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
import com.aincrad.launcher.core.system.SystemActions
import com.aincrad.launcher.data.repository.AppRepository
import com.aincrad.launcher.data.repository.ContactsRepository
import com.aincrad.launcher.data.repository.DeviceStatusRepository
import com.aincrad.launcher.data.settings.FAVORITE_SLOTS
import com.aincrad.launcher.data.settings.LauncherSettings
import com.aincrad.launcher.data.settings.SettingsSnapshot
import com.aincrad.launcher.domain.model.AppCategory
import com.aincrad.launcher.domain.model.AppInfo
import com.aincrad.launcher.domain.model.BatteryStatus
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
) : ViewModel() {

    private val local = MutableStateFlow(LocalState())

    private val device = combine(
        deviceStatus.battery.onStart { emit(BatteryStatus()) },
        deviceStatus.ramUsage.onStart { emit(0f) },
        deviceStatus.network.onStart { emit(NetworkStatus()) },
        systemActions.torchOn,
    ) { battery, ram, network, torch -> DeviceSnapshot(battery, ram, network, torch) }

    val uiState: StateFlow<LauncherUiState> = combine(
        local,
        appRepository.apps,
        appRepository.isLoaded,
        settings.settings,
        device,
    ) { l, apps, loaded, s, d -> buildState(l, apps, loaded, s, d) }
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
        local.update { it.copy(isMenuOpen = false, selectedCategory = null, query = "", pendingSlot = null) }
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
            else -> Unit
        }
    }

    /** @return true bila event Back dikonsumsi (launcher tidak pernah keluar). */
    fun onBack(): Boolean {
        val s = local.value
        when {
            s.dialog != null -> local.update { it.copy(dialog = null) }
            s.pendingSlot != null -> local.update { it.copy(pendingSlot = null, selectedCategory = SaoMenuCategory.SKILLS) }
            s.selectedCategory != null -> local.update { it.copy(selectedCategory = null, query = "") }
            s.isMenuOpen -> closeMenu()
        }
        return true
    }

    /** Tombol Home ditekan saat launcher sudah di depan. */
    fun onHomePressed() {
        local.update { it.copy(dialog = null) }
        closeMenu()
    }

    fun onResume() {
        refreshSystemState()
        if (local.value.selectedCategory == SaoMenuCategory.PROFILE) refreshProfileData()
        if (local.value.selectedCategory == SaoMenuCategory.PARTY) refreshParty()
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
        if (granted) refreshParty() else showInfo("Tanpa izin kontak, Party tidak bisa menampilkan anggota.")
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

    fun openNotifications() {
        if (systemActions.expandNotifications()) closeMenu()
        else showInfo("Perangkat ini tidak mengizinkan membuka panel notifikasi dari launcher.")
    }

    fun requestExitLauncher() {
        showDialog(
            type = SaoDialogType.ALERT,
            title = "Logout",
            message = "Keluar dari Aincrad dan kembali ke launcher bawaan?",
            action = DialogAction.ExitLauncher,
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
                requireAvailable(systemActions.exitToDefaultLauncher())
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
            )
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
        val userApps = apps.count { !it.isSystemApp }
        val level = (userApps / 3 + 1).coerceIn(1, 99)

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
                )
            }
        }
    }
}
