package com.aincrad.launcher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aincrad.launcher.BuildConfig
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.core.system.HomeApp
import com.aincrad.launcher.domain.model.BatteryStatus
import com.aincrad.launcher.domain.model.DeviceInfo
import com.aincrad.launcher.domain.model.GestureAction
import com.aincrad.launcher.domain.model.HomeGesture
import com.aincrad.launcher.domain.model.PartyMember
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoThemeId
import com.aincrad.launcher.ui.theme.SaoTypography
import com.aincrad.launcher.ui.theme.hpColorFor
import java.util.Locale

private val RowShape = RoundedCornerShape(4.dp)

// ---------------------------------------------------------------------------
// Player / Profile
// ---------------------------------------------------------------------------

@Composable
fun SaoProfilePanel(
    playerName: String,
    level: Int,
    battery: BatteryStatus,
    deviceInfo: DeviceInfo?,
    screenTimeTodayMillis: Long?,
    hasUsageAccess: Boolean,
    themeId: SaoThemeId,
    onNameChange: (String) -> Unit,
    onThemeSelect: (SaoThemeId) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    onLoginWorld: () -> Unit,
    onOpenCharacter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    SaoPanelFrame(title = "Player", icon = SaoMenuCategory.PROFILE.icon, modifier = modifier) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RowShape)
                    .background(colors.accent)
                    .clickable {
                        onPlaySound(SaoSfx.CLICK)
                        onLoginWorld()
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = colors.textOnAccent, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("LOGIN · SAO WORLD", style = SaoTypography.chip, color = colors.textOnAccent)
                    Text("Link Start, battle, naik level", style = SaoTypography.itemCaption, color = colors.textOnAccent.copy(alpha = 0.8f))
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.textOnAccent)
            }
            Spacer(Modifier.height(6.dp))
            SaoActionRow(Icons.Filled.Person, "Character Status", "Stat, equipment, bonus harian") {
                onPlaySound(SaoSfx.CLICK)
                onOpenCharacter()
            }
            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Character")
            Spacer(Modifier.height(6.dp))
            PlayerNameField(name = playerName, onCommit = onNameChange)
            Spacer(Modifier.height(8.dp))
            StatRow("Level", "LV $level")
            StatRow(
                label = "HP",
                value = "${battery.percent}%" + if (battery.isCharging) "  ⚡" else "",
                valueColor = hpColorFor(battery.percent),
            )
            battery.temperatureC?.let { StatRow("Temp", String.format(Locale.US, "%.1f °C", it)) }
            StatRow("Condition", battery.healthLabel)

            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Equipment")
            Spacer(Modifier.height(6.dp))
            if (deviceInfo != null) {
                StatRow("Device", "${deviceInfo.manufacturer} ${deviceInfo.model}")
                StatRow("Android", "${deviceInfo.androidVersion} (API ${deviceInfo.sdkInt})")
                StatRow("Storage", "${formatGb(deviceInfo.storageFreeBytes)} / ${formatGb(deviceInfo.storageTotalBytes)} free")
                StatRow("RAM", formatGb(deviceInfo.ramTotalBytes))
            } else {
                StatRow("Device", "Memuat…")
            }

            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Digital Wellbeing")
            Spacer(Modifier.height(6.dp))
            if (hasUsageAccess && screenTimeTodayMillis != null) {
                StatRow("Screen Time", formatDuration(screenTimeTodayMillis))
            } else {
                SaoActionRow(
                    icon = Icons.Filled.Timer,
                    title = "Izinkan Usage Access",
                    subtitle = "Untuk menampilkan waktu layar hari ini",
                    onClick = {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenUsageAccess()
                    },
                )
            }
            SaoActionRow(
                icon = Icons.Filled.BatteryChargingFull,
                title = "Penggunaan Baterai",
                subtitle = "Buka pengaturan baterai Android",
                onClick = {
                    onPlaySound(SaoSfx.CLICK)
                    onOpenBatterySettings()
                },
            )

            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("UI Theme")
            Spacer(Modifier.height(6.dp))
            SaoThemeId.entries.forEach { id ->
                ThemeOption(
                    themeId = id,
                    selected = id == themeId,
                    onClick = {
                        onPlaySound(SaoSfx.CLICK)
                        onThemeSelect(id)
                    },
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PlayerNameField(name: String, onCommit: (String) -> Unit) {
    val colors = SaoTheme.colors
    val focusManager = LocalFocusManager.current
    var text by remember { mutableStateOf(name) }
    LaunchedEffect(name) { text = name }

    BasicTextField(
        value = text,
        onValueChange = { if (it.length <= 16) text = it },
        singleLine = true,
        textStyle = SaoTypography.itemTitle.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
            onDone = {
                onCommit(text)
                focusManager.clearFocus()
            },
        ),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RowShape)
                    .background(colors.fieldBackground)
                    .border(1.dp, colors.accent.copy(alpha = 0.45f), RowShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("NAME", style = SaoTypography.itemCaption, color = colors.textSecondary)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) { inner() }
                Icon(Icons.Filled.Edit, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            }
        },
    )
}

@Composable
internal fun ThemeOption(themeId: SaoThemeId, selected: Boolean, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    val sc = com.aincrad.launcher.ui.theme.saoColorSchemeOf(themeId)
    val swatch = listOf(sc.panelBackground.copy(alpha = 1f), sc.accent, sc.mpBar)
    val border by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.separator,
        animationSpec = tween(180),
        label = "themeBorder",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(colors.fieldBackground)
            .border(if (selected) 2.dp else 1.dp, border, RowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        swatch.forEach { c ->
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(c)
                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            )
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = themeId.displayName.uppercase(),
            style = SaoTypography.chip,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (selected) Text("EQUIPPED", style = SaoTypography.itemCaption, color = colors.accent)
    }
}

// ---------------------------------------------------------------------------
// Party / Friends
// ---------------------------------------------------------------------------

@Composable
fun SaoPartyPanel(
    members: List<PartyMember>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onCall: (PartyMember) -> Unit,
    onMessage: (PartyMember) -> Unit,
    onWhatsApp: (PartyMember) -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenMessages: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    val cascade = rememberSaoCascadeState(members.size, hasPermission)

    SaoPanelFrame(
        title = "Party",
        icon = SaoMenuCategory.PARTY.icon,
        modifier = modifier,
        headerTrailing = {
            Text("${members.size} MEMBER", style = SaoTypography.itemCaption, color = colors.textSecondary)
        },
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            PanelSectionLabel("Channels")
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChannelTile("WhatsApp", Icons.AutoMirrored.Filled.Chat, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onOpenWhatsApp()
                }
                ChannelTile("Telegram", Icons.AutoMirrored.Filled.Send, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onOpenTelegram()
                }
                ChannelTile("Pesan", Icons.Filled.Sms, Modifier.weight(1f)) {
                    onPlaySound(SaoSfx.CLICK)
                    onOpenMessages()
                }
            }

            Spacer(Modifier.height(12.dp))
            PanelSectionLabel("Members")
            Spacer(Modifier.height(6.dp))

            when {
                !hasPermission -> SaoActionRow(
                    icon = Icons.Filled.Contacts,
                    title = "Izinkan Akses Kontak",
                    subtitle = "Kontak berbintang (★) menjadi anggota Party",
                    onClick = {
                        onPlaySound(SaoSfx.CLICK)
                        onRequestPermission()
                    },
                )
                members.isEmpty() -> Text(
                    text = "Belum ada anggota. Tandai kontak sebagai favorit (★) di aplikasi Kontak.",
                    style = SaoTypography.itemCaption,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                else -> members.forEachIndexed { index, member ->
                    PartyMemberRow(
                        member = member,
                        modifier = Modifier.saoCascadeItem(cascade, member.id, index),
                        onCall = {
                            onPlaySound(SaoSfx.CLICK)
                            onCall(member)
                        },
                        onMessage = {
                            onPlaySound(SaoSfx.CLICK)
                            onMessage(member)
                        },
                        onWhatsApp = {
                            onPlaySound(SaoSfx.CLICK)
                            onWhatsApp(member)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Column(
        modifier = modifier
            .clip(RowShape)
            .background(colors.fieldBackground)
            .border(1.dp, colors.accent.copy(alpha = 0.35f), RowShape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = colors.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label.uppercase(), style = SaoTypography.itemCaption, color = colors.textPrimary, maxLines = 1)
    }
}

@Composable
private fun PartyMemberRow(
    member: PartyMember,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onWhatsApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RowShape)
            .clickable(onClick = onCall)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.25f))
                .border(1.5.dp, colors.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = member.name.firstOrNull()?.uppercase() ?: "?",
                style = SaoTypography.itemTitle,
                color = colors.textPrimary,
            )
            if (member.photoUri != null) {
                AsyncImage(
                    model = member.photoUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(member.name, style = SaoTypography.itemTitle, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = member.phone ?: "NO NUMBER",
                style = SaoTypography.itemCaption,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
        SmallRoundIcon(Icons.Filled.Call, "Panggil", onCall)
        Spacer(Modifier.width(6.dp))
        SmallRoundIcon(Icons.Filled.Sms, "SMS", onMessage)
        Spacer(Modifier.width(6.dp))
        SmallRoundIcon(Icons.AutoMirrored.Filled.Chat, "WhatsApp", onWhatsApp)
    }
}

@Composable
private fun SmallRoundIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(colors.buttonIdle)
            .border(1.dp, colors.buttonBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.buttonIdleIcon, modifier = Modifier.size(16.dp))
    }
}

// ---------------------------------------------------------------------------
// Contacts
// ---------------------------------------------------------------------------

@Composable
fun SaoContactsPanel(
    contacts: List<PartyMember>,
    totalCount: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onCall: (PartyMember) -> Unit,
    onMessage: (PartyMember) -> Unit,
    onWhatsApp: (PartyMember) -> Unit,
    onOpenContactsApp: () -> Unit,
    onAddContact: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    modifier: Modifier = Modifier,
    folders: List<String> = emptyList(),
    folder: String? = null,
    folderOf: Map<Long, String> = emptyMap(),
    onFolder: (String?) -> Unit = {},
    onAssignFolder: (Long, String?) -> Unit = { _, _ -> },
) {
    val colors = SaoTheme.colors
    val cascade = rememberSaoCascadeState(query, hasPermission)
    var assignFor by remember { mutableStateOf<PartyMember?>(null) }

    SaoPanelFrame(
        title = "Contacts",
        icon = SaoMenuCategory.CONTACTS.icon,
        modifier = modifier,
        headerTrailing = {
            Text("$totalCount", style = SaoTypography.itemCaption, color = colors.textSecondary)
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChannelTile("Buka Kontak", Icons.Filled.Contacts, Modifier.weight(1f)) {
                onPlaySound(SaoSfx.CLICK)
                onOpenContactsApp()
            }
            ChannelTile("Kontak Baru", Icons.Filled.PersonAdd, Modifier.weight(1f)) {
                onPlaySound(SaoSfx.CLICK)
                onAddContact()
            }
        }
        Spacer(Modifier.height(8.dp))

        if (!hasPermission) {
            SaoActionRow(
                icon = Icons.Filled.Contacts,
                title = "Izinkan Akses Kontak",
                subtitle = "Untuk menampilkan daftar kontak",
                onClick = {
                    onPlaySound(SaoSfx.CLICK)
                    onRequestPermission()
                },
            )
            return@SaoPanelFrame
        }

        ContactSearchField(query = query, onQueryChange = onQueryChange)
        Spacer(Modifier.height(6.dp))
        if (folders.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf<String?>(null) + folders).forEach { f ->
                    val on = folder == f
                    Text(f ?: "SEMUA", style = SaoTypography.chip, color = if (on) colors.panelBackground else colors.textPrimary,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) colors.accent else colors.accent.copy(alpha = 0.12f))
                            .clickable { onPlaySound(SaoSfx.CLICK); onFolder(f) }.padding(horizontal = 12.dp, vertical = 5.dp))
                }
            }
        }
        assignFor?.let { m ->
            Column(Modifier.fillMaxWidth().clip(RowShape).background(colors.accent.copy(alpha = 0.12f)).padding(8.dp)) {
                Text("Folder untuk ${m.name}", style = SaoTypography.chip, color = colors.textPrimary)
                if (folders.isEmpty()) Text("Belum ada folder. Buat di System › Kontak: Filter, Urutan & Folder.", style = SaoTypography.itemCaption, color = colors.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf<String?>(null) + folders).forEach { f ->
                        val on = folderOf[m.id] == f
                        Text(f ?: "TANPA FOLDER", style = SaoTypography.chip, color = if (on) colors.panelBackground else colors.textPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) colors.accent else colors.accent.copy(alpha = 0.15f))
                                .clickable { onPlaySound(SaoSfx.CLICK); onAssignFolder(m.id, f); assignFor = null }.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                    Text("BATAL", style = SaoTypography.chip, color = colors.textSecondary, modifier = Modifier.clickable { assignFor = null }.padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (contacts.isEmpty()) {
            Text(
                text = if (query.isBlank()) "Belum ada kontak dengan nomor telepon." else "Kontak \"$query\" tidak ditemukan.",
                style = SaoTypography.itemCaption,
                color = colors.textSecondary,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                itemsIndexed(contacts, key = { _, c -> c.id }) { index, member ->
                    PartyMemberRow(
                        member = member,
                        modifier = Modifier.saoCascadeItem(cascade, member.id, index)
                            .pointerInput(member.id) { detectTapGestures(onLongPress = { onPlaySound(SaoSfx.CLICK); assignFor = member }) },
                        onCall = {
                            onPlaySound(SaoSfx.CLICK)
                            onCall(member)
                        },
                        onMessage = {
                            onPlaySound(SaoSfx.CLICK)
                            onMessage(member)
                        },
                        onWhatsApp = {
                            onPlaySound(SaoSfx.CLICK)
                            onWhatsApp(member)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactSearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = SaoTheme.colors
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = SaoTypography.field.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RowShape)
                    .background(colors.fieldBackground)
                    .border(1.dp, colors.accent.copy(alpha = 0.45f), RowShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Cari nama atau nomor…", style = SaoTypography.field, color = colors.textSecondary)
                    inner()
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Clear",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { onQueryChange("") },
                    )
                }
            }
        },
    )
}

// ---------------------------------------------------------------------------
// System / Settings
// ---------------------------------------------------------------------------

@Composable
fun SaoSystemPanel(
    sfxVolume: Float,
    sfxMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onMutedChange: (Boolean) -> Unit,
    onChangeWallpaper: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onExitLauncher: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    otherLaunchers: List<HomeApp>,
    onOpenLauncher: (HomeApp) -> Unit,
    gestures: Map<HomeGesture, GestureAction>,
    onGestureClick: (HomeGesture) -> Unit,
    hideNavBar: Boolean,
    hideStatusBar: Boolean,
    onHideNavBarChange: (Boolean) -> Unit,
    onHideStatusBarChange: (Boolean) -> Unit,
    onSystemGestureGuide: () -> Unit,
    globalGestureNav: Boolean = false,
    onGlobalGestureNavChange: (Boolean) -> Unit = {},
    saoApps: Boolean = true,
    onSaoAppsChange: (Boolean) -> Unit = {},
    onOpenSaoApp: (String) -> Unit = {},
    onDefaultApps: () -> Unit = {},
    display: DisplayActions = DisplayActions(),
    modifier: Modifier = Modifier,
) {
    val colors = SaoTheme.colors
    var sliderValue by remember { mutableFloatStateOf(sfxVolume) }
    LaunchedEffect(sfxVolume) { sliderValue = sfxVolume }

    SaoPanelFrame(title = "System", icon = SaoMenuCategory.SYSTEM.icon, modifier = modifier) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            HomeScreenSettings(display, onPlaySound)
            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Audio SFX")
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = {
                        onVolumeChange(sliderValue)
                        onPlaySound(SaoSfx.CLICK)
                    },
                    enabled = !sfxMuted,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.separator,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${(sliderValue * 100).toInt()}%",
                    style = SaoTypography.chip,
                    color = colors.textPrimary,
                    modifier = Modifier.width(40.dp),
                )
            }
            SaoSwitchRow("Mute SFX", null, sfxMuted) {
                if (!it) onPlaySound(SaoSfx.CLICK)
                onMutedChange(it)
            }

            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Personalize")
            Spacer(Modifier.height(6.dp))
            SaoSwitchRow("Sembunyikan Nav Bar", "Di layar launcher. Swipe dari tepi bawah untuk memunculkan.", hideNavBar) {
                onPlaySound(SaoSfx.CLICK)
                onHideNavBarChange(it)
            }
            SaoSwitchRow(
                "Navigasi gesture di semua aplikasi",
                "Sembunyikan tombol bawah di seluruh HP. Butuh izin sekali lewat Wireless debugging (tanpa root).",
                globalGestureNav,
            ) {
                onPlaySound(SaoSfx.CLICK)
                onGlobalGestureNavChange(it)
            }
            Spacer(Modifier.height(10.dp))
            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Aplikasi SAO")
            Spacer(Modifier.height(6.dp))
            SaoSwitchRow(
                "Pakai aplikasi SAO",
                "Ikon Telepon, Pesan, Kamera, Galeri, Browser & Musik di launcher membuka versi SAO.",
                saoApps,
            ) {
                onPlaySound(SaoSfx.CLICK)
                onSaoAppsChange(it)
            }
            listOf(
                listOf("Telepon" to "SaoDialerActivity", "Pesan" to "SaoMessagesActivity", "Kamera" to "SaoCameraActivity"),
                listOf("Galeri" to "SaoGalleryActivity", "Browser" to "SaoBrowserActivity", "Musik" to "SaoMusicActivity"),
            ).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (label, act) ->
                        Text(
                            label.uppercase(),
                            style = SaoTypography.chip,
                            color = colors.textPrimary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RowShape)
                                .background(colors.fieldBackground)
                                .clickable { onPlaySound(SaoSfx.CLICK); onOpenSaoApp(act) }
                                .padding(vertical = 9.dp),
                        )
                    }
                }
            }
            Text(
                "ATUR SEBAGAI DEFAULT (Browser, Kamera, Galeri, Musik) ›",
                style = SaoTypography.itemCaption,
                color = colors.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RowShape)
                    .clickable { onPlaySound(SaoSfx.CLICK); onDefaultApps() }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            SaoSwitchRow("Sembunyikan Status Bar", "Mode layar penuh ala First-Person POV.", hideStatusBar) {
                onPlaySound(SaoSfx.CLICK)
                onHideStatusBarChange(it)
            }
            Spacer(Modifier.height(6.dp))
            Text("GESTURE LAYAR UTAMA", style = SaoTypography.itemCaption, color = colors.textSecondary)
            Spacer(Modifier.height(4.dp))
            HomeGesture.entries.forEach { gesture ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RowShape)
                        .background(colors.fieldBackground)
                        .clickable {
                            onPlaySound(SaoSfx.CLICK)
                            onGestureClick(gesture)
                        }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(gesture.label.uppercase(), style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.weight(1f))
                    Text(
                        (gestures[gesture] ?: GestureAction.NONE).label,
                        style = SaoTypography.chip,
                        color = colors.accent,
                        maxLines = 1,
                    )
                }
            }
            SaoActionRow(Icons.Filled.Swipe, "Gesture di aplikasi lain", "Cara aktifkan Back/Home swipe") {
                onPlaySound(SaoSfx.CLICK)
                onSystemGestureGuide()
            }

            Spacer(Modifier.height(10.dp))
            PanelSectionLabel("Launcher")
            Spacer(Modifier.height(6.dp))
            SaoActionRow(Icons.Filled.Wallpaper, "Ganti Wallpaper", "Pilih gambar latar Aincrad") {
                onPlaySound(SaoSfx.CLICK)
                onChangeWallpaper()
            }
            SaoActionRow(Icons.Filled.Notifications, "Panel Notifikasi", "Usap dari tepi atas layar") {
                onPlaySound(SaoSfx.CLICK)
                onOpenNotifications()
            }
            SaoActionRow(Icons.Filled.Settings, "Pengaturan Android", "Settings sistem") {
                onPlaySound(SaoSfx.CLICK)
                onOpenAndroidSettings()
            }
            if (otherLaunchers.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                PanelSectionLabel("Launcher Lain")
                Spacer(Modifier.height(6.dp))
                otherLaunchers.forEach { app ->
                    SaoActionRow(Icons.Filled.Home, app.label, "Buka sekali (default tidak berubah)") {
                        onPlaySound(SaoSfx.CLICK)
                        onOpenLauncher(app)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            SaoActionRow(
                icon = Icons.AutoMirrored.Filled.Logout,
                title = "Logout",
                subtitle = "Ganti launcher default",
                tint = SaoPalette.CancelRed,
                onClick = {
                    onPlaySound(SaoSfx.CLICK)
                    onExitLauncher()
                },
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "CARDINAL SYSTEM v${BuildConfig.VERSION_NAME}",
                style = SaoTypography.itemCaption,
                color = colors.textSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
internal fun SaoSwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = SaoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(), style = SaoTypography.chip, color = colors.textPrimary)
            if (subtitle != null) Text(subtitle, style = SaoTypography.itemCaption, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.textOnAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.fieldBackground,
                uncheckedBorderColor = colors.separator,
            ),
        )
    }
}

// ---------------------------------------------------------------------------
// Komponen bersama
// ---------------------------------------------------------------------------

@Composable
fun SaoActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val colors = SaoTheme.colors
    val iconTint = tint ?: colors.accent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RowShape)
            .background(colors.fieldBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(), style = SaoTypography.chip, color = tint ?: colors.textPrimary, maxLines = 1)
            if (subtitle != null) {
                Text(subtitle, style = SaoTypography.itemCaption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun PanelSectionLabel(text: String) {
    val colors = SaoTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 12.dp)
                .background(colors.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), style = SaoTypography.sectionLabel, color = colors.textSecondary)
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color? = null) {
    val colors = SaoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.width(92.dp))
        Text(
            text = value,
            style = SaoTypography.itemTitle,
            color = valueColor ?: colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatGb(bytes: Long): String = String.format(Locale.US, "%.1f GB", bytes / 1_000_000_000.0)

private fun formatDuration(millis: Long): String {
    val totalMinutes = millis / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}j ${minutes}m" else "${minutes}m"
}


/** Pengaturan tampilan layar utama + gesture sistem. */
data class DisplayActions(
    val sidebarRight: Boolean = false,
    val honeycomb: Boolean = true,
    val iconScale: Float = 1f,
    val showHint: Boolean = true,
    val onSidebarRight: (Boolean) -> Unit = {},
    val onHoneycomb: (Boolean) -> Unit = {},
    val onIconScale: (Float) -> Unit = {},
    val onShowHint: (Boolean) -> Unit = {},
    val style: com.aincrad.launcher.data.settings.HomeStyle = com.aincrad.launcher.data.settings.HomeStyle(),
    val onStyle: (com.aincrad.launcher.data.settings.HomeStyle) -> Unit = {},
    val gesture: com.aincrad.launcher.data.settings.GestureCfg = com.aincrad.launcher.data.settings.GestureCfg(),
    val onGesture: (com.aincrad.launcher.data.settings.GestureCfg) -> Unit = {},
    val gestureOn: Boolean = false,
    val onOpenGesture: () -> Unit = {},
    val theme: SaoThemeId = SaoThemeId.AINCRAD_CLASSIC,
    val onTheme: (SaoThemeId) -> Unit = {},
    val organizer: com.aincrad.launcher.data.settings.Organizer = com.aincrad.launcher.data.settings.Organizer(),
    val onOrganizer: ((com.aincrad.launcher.data.settings.Organizer) -> com.aincrad.launcher.data.settings.Organizer) -> Unit = {},
    val allApps: List<com.aincrad.launcher.domain.model.AppInfo> = emptyList(),
    val allContacts: List<PartyMember> = emptyList(),
    val playerName: String = "",
    val onPlayerName: (String) -> Unit = {},
    /** Nama pemain tiap akun (null = akun kosong). */
    val slotNames: List<String?> = emptyList(),
    val onSlotName: (Int, String) -> Unit = { _, _ -> },
)
