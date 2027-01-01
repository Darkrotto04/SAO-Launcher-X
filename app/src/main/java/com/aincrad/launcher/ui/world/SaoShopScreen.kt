package com.aincrad.launcher.ui.world

import com.aincrad.launcher.domain.model.sellPriceOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalMall
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateFloat
import com.aincrad.launcher.domain.model.scoreFor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.BagItems
import com.aincrad.launcher.domain.model.CharacterState
import com.aincrad.launcher.domain.model.EquipSlot
import com.aincrad.launcher.domain.model.GoodKind
import com.aincrad.launcher.domain.model.ItemCatalog
import com.aincrad.launcher.domain.model.GearTiers
import com.aincrad.launcher.domain.model.Rarity
import com.aincrad.launcher.domain.model.ItemDef
import com.aincrad.launcher.domain.model.RedeemKind
import com.aincrad.launcher.domain.model.TopUpPack
import com.aincrad.launcher.domain.model.TopUpPacks
import com.aincrad.launcher.domain.model.formatAmount
import com.aincrad.launcher.ui.components.SaoTextInput
import com.aincrad.launcher.ui.components.color
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

enum class ShopTab(val label: String, val icon: ImageVector) {
    EQUIPMENT("Equipment", Icons.Filled.Shield),
    ITEMS("Items", Icons.Filled.LocalMall),
    PREMIUM("Premium", Icons.Filled.Star),
    SELL("Jual", Icons.Filled.Sell),
    TOPUP("Top Up", Icons.Filled.Diamond),
}

private val CardShape = RoundedCornerShape(6.dp)
private val GoldColor = Color(0xFFFFD54F)
private val DiamondColor = Color(0xFF80DEEA)

/** Jenis toko menentukan pemilik, interior, dan tab yang tersedia. */
enum class ShopKind(val role: NpcRole, val tabs: List<ShopTab>, val title: String) {
    SMITH(NpcRole.SMITH, listOf(ShopTab.EQUIPMENT, ShopTab.SELL), "Bengkel Pandai Besi"),
    ALCHEMIST(NpcRole.ALCHEMIST, listOf(ShopTab.ITEMS, ShopTab.SELL), "Toko Ramuan"),
    MERCHANT(NpcRole.MERCHANT, listOf(ShopTab.SELL, ShopTab.PREMIUM, ShopTab.ITEMS, ShopTab.TOPUP), "Pasar & Bank"),
    ;

    companion object {
        fun of(tab: ShopTab) = when (tab) {
            ShopTab.EQUIPMENT -> SMITH
            ShopTab.ITEMS -> ALCHEMIST
            else -> MERCHANT
        }
    }
}

/**
 * Toko berjendela: interior toko di latar, jendela barang (grid ala inventori) di kiri,
 * jendela pemilik toko di kanan. Item yang diketuk menampilkan perbandingan stat dengan equipment terpasang.
 */
@Composable
fun SaoShopScreen(
    character: CharacterState,
    onBuyEquipment: (String, Boolean) -> Unit,
    onSellEquipment: (String) -> Unit,
    onBuyGood: (String, Int) -> Unit,
    onSellGood: (String, Int) -> Unit,
    onExchange: (Long) -> Unit,
    onRedeem: (String, RedeemKind) -> Unit,
    onTopUp: (TopUpPack) -> Unit,
    onClose: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    initialTab: ShopTab = ShopTab.EQUIPMENT,
    tiers: IntRange = 1..3,
    title: String = "MARKET",
    city: WorldArea = WorldArea.TOWN,
    playerName: String = "",
) {
    val kind = remember(initialTab) { ShopKind.of(initialTab) }
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var line by remember(initialTab) { mutableStateOf<String?>(null) }
    val keeper = remember(city, kind) { npcsFor(city).first { it.role == kind.role } }
    // Toko bisa dijelajahi: hampiri penjual di balik meja untuk berdagang
    var trading by remember(initialTab) { mutableStateOf(false) }
    val room = when (kind) { ShopKind.SMITH -> RoomKind.SMITH; ShopKind.ALCHEMIST -> RoomKind.ALCHEMIST; ShopKind.MERCHANT -> RoomKind.MERCHANT }
    val residents = remember(city, kind) {
        val helper = when (kind) {
            ShopKind.SMITH -> Resident("Murid Tempa", "Murid", com.aincrad.launcher.domain.model.AvatarLook(com.aincrad.launcher.domain.model.Race.HUMAN, com.aincrad.launcher.domain.model.CharClass.SWORDSMAN, com.aincrad.launcher.domain.model.Gender.MALE, hairColor = 2, outfitColor = 0, skinTone = 1), 1020f, 600f,
                listOf("Guru sedang menempa pedang pesanan kapten.", "Senjata di dinding itu semua buatan kami!", "Pilih senjata sesuai kelasmu ya."))
            ShopKind.ALCHEMIST -> Resident("Pelanggan Tua", "Warga", com.aincrad.launcher.domain.model.AvatarLook(com.aincrad.launcher.domain.model.Race.ELF, com.aincrad.launcher.domain.model.CharClass.CLERIC, com.aincrad.launcher.domain.model.Gender.FEMALE, hairColor = 0, outfitColor = 4, skinTone = 0), 420f, 640f,
                listOf("Ramuan hijau itu bikin mual, tapi manjur.", "Selalu bawa potion MP sebelum ke dungeon.", "Kuali itu tak pernah berhenti bergelembung…"))
            ShopKind.MERCHANT -> Resident("Penjaga Brankas", "Bank", com.aincrad.launcher.domain.model.AvatarLook(com.aincrad.launcher.domain.model.Race.DWARF, com.aincrad.launcher.domain.model.CharClass.KNIGHT, com.aincrad.launcher.domain.model.Gender.MALE, hairColor = 1, outfitColor = 1, skinTone = 1), 1160f, 470f,
                listOf("Brankas ini aman dari pencuri Kobold.", "Tukar Diamond? Bicara dengan bos di meja.", "Jangan sentuh peti itu!"))
        }
        listOf(Resident(keeper.name, keeper.role.title, keeper.look, 700f, 392f, keeper = true), helper)
    }
    Box(Modifier.fillMaxSize()) {
        InteriorScene(
            kind = room,
            title = "${kind.title} · ${city.label}",
            residents = residents,
            look = character.displayLook,
            accent = com.aincrad.launcher.ui.theme.SaoTheme.colors.accent,
            playerName = playerName,
            seed = city.ordinal * 10 + kind.ordinal,
            onTalk = { r -> if (r.keeper) { onPlaySound(SaoSfx.MENU_OPEN); trading = true; line = null } },
            onExit = { onPlaySound(SaoSfx.CLICK); onClose() },
            paused = trading,
        )
        if (trading) Box(Modifier.fillMaxSize().background(Color(0x88000000)))
        if (trading) Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Jendela barang
            ShopWindow("${kind.title} · ${city.label}", Modifier.weight(1f).fillMaxHeight()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    kind.tabs.forEach { t ->
                        Text(
                            t.label,
                            style = SaoTypography.chip,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (tab == t) Color(0xFF2B6CA6) else Color(0x55203A55))
                                .clickable { onPlaySound(SaoSfx.CLICK); tab = t; line = null }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(1.dp, WinLine.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(6.dp),
                ) {
                    when (tab) {
                        ShopTab.EQUIPMENT -> EquipGridTab(character, tiers, onBuy = { id, dia -> onPlaySound(SaoSfx.CLICK); onBuyEquipment(id, dia); line = "Terima kasih! Semoga cocok di tanganmu." }) { line = it }
                        ShopTab.ITEMS -> ItemsTab(character, onBuy = { id, q -> onPlaySound(SaoSfx.CLICK); onBuyGood(id, q); line = "Ini ramuanmu. Hati-hati di luar sana!" })
                        ShopTab.PREMIUM -> PremiumTab(character, onBuy = { onPlaySound(SaoSfx.CLICK); onBuyEquipment(it, true) }, onExchange = { onPlaySound(SaoSfx.CLICK); onExchange(it) })
                        ShopTab.SELL -> SellGridTab(character, onSellEquipment = { onPlaySound(SaoSfx.CLICK); onSellEquipment(it); line = "Transaksi beres. Ini Gold-mu." }, onSellGood = { id, q -> onPlaySound(SaoSfx.CLICK); onSellGood(id, q) }) { line = it }
                        ShopTab.TOPUP -> TopUpTab(onTopUp = { onPlaySound(SaoSfx.CLICK); onTopUp(it) }, onRedeem = { c, k -> onPlaySound(SaoSfx.CLICK); onRedeem(c, k) })
                    }
                }
            }
            // Jendela pemilik toko
            ShopWindow(keeper.name, Modifier.width(250.dp).fillMaxHeight(), onClose = { onPlaySound(SaoSfx.CLICK); trading = false }) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF2F5F8F), Color(0xFF16324F)))),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    com.aincrad.launcher.ui.components.SaoAvatar(
                        keeper.look,
                        Modifier.fillMaxHeight(0.95f).aspectRatio(com.aincrad.launcher.ui.components.AVATAR_ASPECT, matchHeightConstraintsFirst = true),
                        yaw = 0.25f,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(keeper.role.title.uppercase(), style = SaoTypography.itemCaption, color = Color(0xFF9FC6E8))
                Text(
                    line ?: shopGreeting(kind, playerName),
                    style = SaoTypography.dialogBody.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x66000000))
                        .padding(8.dp),
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Currency(Icons.Filled.MonetizationOn, GoldColor, formatAmount(character.col))
                    Currency(Icons.Filled.Diamond, DiamondColor, formatAmount(character.diamond))
                }
            }
        }
    }
}

private fun shopGreeting(kind: ShopKind, name: String): String {
    val who = name.ifBlank { "Petualang" }
    return when (kind) {
        ShopKind.SMITH -> "Selamat datang di bengkelku, $who! Ketuk barang untuk membandingkan dengan perlengkapanmu."
        ShopKind.ALCHEMIST -> "Halo $who~ Potion segar baru saja selesai diracik."
        ShopKind.MERCHANT -> "Ah, $who! Mau jual hasil buruan atau lihat barang langka?"
    }
}

private val WinTop = Color(0xFF3F75B0)
private val WinBody = Color(0xE6183456)
private val WinLine = Color(0xFF8CB8E8)

@Composable
private fun ShopWindow(title: String, modifier: Modifier, onClose: (() -> Unit)? = null, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(WinBody)
            .border(1.5.dp, WinLine, RoundedCornerShape(10.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(WinTop, Color(0xFF2B5A8C)))).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = SaoTypography.panelTitle.copy(fontSize = 15.sp), color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
            if (onClose != null) {
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }
        Column(Modifier.fillMaxSize().padding(8.dp), content = content)
    }
}

/** Equipment toko sebagai grid kotak; ketuk untuk detail + perbandingan + tombol beli. */
@Composable
private fun EquipGridTab(character: CharacterState, tiers: IntRange, onBuy: (String, Boolean) -> Unit, onSay: (String) -> Unit) {
    var tier by remember(tiers) { mutableStateOf(tiers.first) }
    var slot by remember { mutableStateOf<EquipSlot?>(null) }
    var selected by remember { mutableStateOf<ItemDef?>(null) }
    Column {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tiers.toList()) { t ->
                val info = GearTiers.all.first { it.tier == t }
                FilterChip("T$t ${info.material}", tier == t) { tier = t; selected = null }
            }
            item { FilterChip("Klasik", tier == 0) { tier = 0; selected = null } }
        }
        Spacer(Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip("All", slot == null) { slot = null } }
            items(EquipSlot.entries.filter { it != EquipSlot.RING2 && it != EquipSlot.WINGS }) { s -> FilterChip(s.label, slot == s) { slot = s } }
        }
        Spacer(Modifier.height(6.dp))
        val list = (if (tier == 0) ItemCatalog.goldShop else ItemCatalog.tierItems(tier))
            .filter { slot == null || it.slot == slot }
            .sortedWith(compareBy({ it.slot.ordinal }, { it.rarity.ordinal }))
        Row(Modifier.weight(1f)) {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(54.dp),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(list.size) { i ->
                    val item = list[i]
                    val cur = character.equipped[item.slot]?.let { ItemCatalog.get(it) }
                    com.aincrad.launcher.ui.components.GearCell(
                        item, selected?.id == item.id, null, Modifier,
                        upgrade = item.id !in character.ownedItems && (cur == null || item.scoreFor(character) > cur.scoreFor(character)),
                    ) {
                        selected = item
                        onSay(
                            when {
                                cur == null -> "${item.name}? Slot ${item.slot.label}-mu masih kosong, ini pas!"
                                item.scoreFor(character) > cur.scoreFor(character) -> "Pilihan bagus! Lebih kuat dari ${cur.name}."
                                item.scoreFor(character) < cur.scoreFor(character) -> "Hmm, ${cur.name} milikmu masih lebih kuat."
                                else -> "Setara dengan ${cur.name}."
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.width(200.dp).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                val it = selected
                if (it == null) {
                    Text("Ketuk barang untuk melihat detail & perbandingan.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                } else {
                    val owned = it.id in character.ownedItems
                    val premium = it.price <= 0 && it.diamondPrice > 0
                    val price = if (premium) it.diamondPrice else it.price
                    val balance = if (premium) character.diamond else character.col
                    Text(it.name, style = SaoTypography.chip, color = it.rarity.color())
                    Text("${it.rarity.label} · ${it.slot.label} · LV ${it.requiredLevel}", style = SaoTypography.itemCaption, color = if (character.level >= it.requiredLevel) Color.White else Color(0xFFFF8A80))
                    Spacer(Modifier.height(4.dp))
                    com.aincrad.launcher.ui.components.GearCompare(character, it, character.equipped[it.slot]?.let { id -> ItemCatalog.get(id) }, Color(0xFFFFF59D), Color(0xFF9FC6E8))
                    Spacer(Modifier.height(6.dp))
                    Price(if (premium) Icons.Filled.Diamond else Icons.Filled.MonetizationOn, if (premium) DiamondColor else GoldColor, formatAmount(price))
                    Spacer(Modifier.height(4.dp))
                    SmallAction(if (owned) "DIMILIKI" else "BELI", !owned && balance >= price, Modifier.fillMaxWidth()) { onBuy(it.id, premium) }
                }
            }
        }
    }
}

/** Jual: equipment cadangan sebagai grid (dengan perbandingan) + material/potion. */
@Composable
private fun SellGridTab(character: CharacterState, onSellEquipment: (String) -> Unit, onSellGood: (String, Int) -> Unit, onSay: (String) -> Unit) {
    val equipped = character.equipped.values.toSet()
    val gear = character.ownedItems.mapNotNull { ItemCatalog.get(it) }.filter { it.id !in equipped }.sortedByDescending { it.rarity.ordinal }
    var selected by remember { mutableStateOf<ItemDef?>(null) }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Text("EQUIPMENT CADANGAN (${gear.size})", style = SaoTypography.chip, color = GoldColor)
            Spacer(Modifier.height(4.dp))
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(54.dp),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(gear.size) { i ->
                    val item = gear[i]
                    com.aincrad.launcher.ui.components.GearCell(item, selected?.id == item.id, null, Modifier) {
                        selected = item
                        onSay("${item.name}? Kuhargai ${formatAmount(character.sellPriceOf(item))} Gold.")
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.width(200.dp).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
            selected?.let { it ->
                Text(it.name, style = SaoTypography.chip, color = it.rarity.color())
                com.aincrad.launcher.ui.components.GearCompare(character, it, character.equipped[it.slot]?.let { id -> ItemCatalog.get(id) }, Color(0xFFFFF59D), Color(0xFF9FC6E8))
                Spacer(Modifier.height(4.dp))
                SmallAction("JUAL +${formatAmount(character.sellPriceOf(it))}", true, Modifier.fillMaxWidth()) { onSellEquipment(it.id); selected = null }
                Spacer(Modifier.height(8.dp))
            }
            Text("MATERIAL & POTION", style = SaoTypography.chip, color = GoldColor)
            val goods = character.bag.entries.mapNotNull { (id, n) -> BagItems.get(id)?.let { g -> g to n } }.filter { it.second > 0 }
            if (goods.isEmpty()) Text("Tas kosong.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
            goods.forEach { (good, n) ->
                Text("${good.name} x$n · ${formatAmount(good.sellPrice)}/pcs", style = SaoTypography.itemCaption, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                    SmallAction("JUAL 1", true, Modifier.weight(1f)) { onSellGood(good.id, 1) }
                    SmallAction("SEMUA", true, Modifier.weight(1f)) { onSellGood(good.id, n) }
                }
            }
        }
    }
}

/** Interior toko: dinding kayu, lantai, dan pajangan sesuai jenis toko. */
@Composable
private fun ShopInterior(kind: ShopKind) {
    val t by androidx.compose.animation.core.rememberInfiniteTransition(label = "shopFx").animateFloat(
        0f, 1000f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1_000_000, easing = androidx.compose.animation.core.LinearEasing)), label = "shopT",
    )
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val wall = when (kind) { ShopKind.SMITH -> Color(0xFF4E3B30); ShopKind.ALCHEMIST -> Color(0xFF3E4A3A); ShopKind.MERCHANT -> Color(0xFF5A4632) }
        drawRect(Brush.verticalGradient(listOf(wall, lerp(wall, Color.Black, 0.35f)), endY = h * 0.68f), size = androidx.compose.ui.geometry.Size(w, h * 0.68f))
        // Papan dinding
        var x = 0f
        while (x < w) { drawLine(Color(0x33000000), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, h * 0.68f), 3f); x += w / 14f }
        // Lantai papan
        drawRect(Brush.verticalGradient(listOf(Color(0xFF8D6E63), Color(0xFF5D4037)), startY = h * 0.68f, endY = h), topLeft = androidx.compose.ui.geometry.Offset(0f, h * 0.68f), size = androidx.compose.ui.geometry.Size(w, h * 0.32f))
        var y = h * 0.68f
        while (y < h) { drawLine(Color(0x33000000), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(w, y), 2f); y += h * 0.05f }
        // Balok langit-langit
        drawRect(Color(0xFF3E2723), size = androidx.compose.ui.geometry.Size(w, h * 0.05f))
        fun shelf(x0: Float, y0: Float, ww: Float) {
            drawRect(Color(0xFF6D4C41), topLeft = androidx.compose.ui.geometry.Offset(x0, y0), size = androidx.compose.ui.geometry.Size(ww, h * 0.018f))
        }
        when (kind) {
            ShopKind.SMITH -> {
                // Rak pedang
                for (i in 0 until 6) {
                    val sx = w * (0.06f + i * 0.045f)
                    drawLine(Color(0xFFCFD8DC), androidx.compose.ui.geometry.Offset(sx, h * 0.14f), androidx.compose.ui.geometry.Offset(sx, h * 0.42f), 6f)
                    drawLine(Color(0xFF8D6E63), androidx.compose.ui.geometry.Offset(sx - 12f, h * 0.42f), androidx.compose.ui.geometry.Offset(sx + 12f, h * 0.42f), 6f)
                    drawLine(Color(0xFF5D4037), androidx.compose.ui.geometry.Offset(sx, h * 0.42f), androidx.compose.ui.geometry.Offset(sx, h * 0.48f), 8f)
                }
                shelf(w * 0.04f, h * 0.49f, w * 0.3f)
                // Patung armor
                listOf(0.5f, 0.62f).forEach { ax ->
                    val cx = w * ax
                    drawLine(Color(0xFF5D4037), androidx.compose.ui.geometry.Offset(cx, h * 0.3f), androidx.compose.ui.geometry.Offset(cx, h * 0.66f), 8f)
                    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFB0BEC5), Color(0xFF607D8B))), topLeft = androidx.compose.ui.geometry.Offset(cx - w * 0.035f, h * 0.3f), size = androidx.compose.ui.geometry.Size(w * 0.07f, h * 0.18f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f))
                    drawCircle(Color(0xFF90A4AE), radius = w * 0.02f, center = androidx.compose.ui.geometry.Offset(cx, h * 0.26f))
                }
                // Tungku api
                val fl = 0.8f + kotlin.math.sin(t * 8f) * 0.2f
                drawRect(Color(0xFF424242), topLeft = androidx.compose.ui.geometry.Offset(w * 0.78f, h * 0.36f), size = androidx.compose.ui.geometry.Size(w * 0.16f, h * 0.32f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF176), Color(0xFFFF7043), Color.Transparent), center = androidx.compose.ui.geometry.Offset(w * 0.86f, h * 0.55f), radius = w * 0.09f * fl), radius = w * 0.09f * fl, center = androidx.compose.ui.geometry.Offset(w * 0.86f, h * 0.55f))
                drawRect(Color(0xFF37474F), topLeft = androidx.compose.ui.geometry.Offset(w * 0.7f, h * 0.62f), size = androidx.compose.ui.geometry.Size(w * 0.07f, h * 0.06f))
            }
            ShopKind.ALCHEMIST -> {
                // Rak ramuan berwarna
                for (r in 0 until 3) {
                    val sy = h * (0.18f + r * 0.14f)
                    shelf(w * 0.04f, sy, w * 0.38f)
                    for (i in 0 until 9) {
                        val bx = w * (0.06f + i * 0.04f)
                        val c = listOf(Color(0xFFE91E63), Color(0xFF2196F3), Color(0xFF8BC34A), Color(0xFFFFC107), Color(0xFF9C27B0))[(i + r) % 5]
                        drawRoundRect(c, topLeft = androidx.compose.ui.geometry.Offset(bx, sy - h * 0.07f), size = androidx.compose.ui.geometry.Size(w * 0.022f, h * 0.065f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f))
                    }
                }
                // Rak herbal gantung
                for (i in 0 until 7) {
                    val hx = w * (0.52f + i * 0.06f)
                    drawLine(Color(0xFF6D4C41), androidx.compose.ui.geometry.Offset(hx, h * 0.05f), androidx.compose.ui.geometry.Offset(hx, h * 0.16f), 2f)
                    drawOval(Color(0xFF558B2F), topLeft = androidx.compose.ui.geometry.Offset(hx - 14f, h * 0.15f), size = androidx.compose.ui.geometry.Size(28f, 40f))
                }
                // Kuali bergelembung
                drawOval(Color(0xFF263238), topLeft = androidx.compose.ui.geometry.Offset(w * 0.6f, h * 0.48f), size = androidx.compose.ui.geometry.Size(w * 0.16f, h * 0.18f))
                for (i in 0 until 4) {
                    val p = ((t * 0.7f + i * 0.25f) % 1f)
                    drawCircle(Color(0xAA76FF03), radius = 8f + i * 2f, center = androidx.compose.ui.geometry.Offset(w * (0.64f + i * 0.025f), h * (0.48f - p * 0.15f)))
                }
            }
            ShopKind.MERCHANT -> {
                // Rak gulungan & peti
                for (r in 0 until 2) {
                    val sy = h * (0.22f + r * 0.16f)
                    shelf(w * 0.04f, sy, w * 0.34f)
                    for (i in 0 until 8) {
                        val bx = w * (0.06f + i * 0.04f)
                        drawRoundRect(Color(0xFFF3E5C0), topLeft = androidx.compose.ui.geometry.Offset(bx, sy - h * 0.035f), size = androidx.compose.ui.geometry.Size(w * 0.03f, h * 0.03f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f))
                        drawLine(Color(0xFFC62828), androidx.compose.ui.geometry.Offset(bx + w * 0.015f, sy - h * 0.035f), androidx.compose.ui.geometry.Offset(bx + w * 0.015f, sy - h * 0.005f), 3f)
                    }
                }
                for (i in 0 until 3) {
                    val cx = w * (0.52f + i * 0.11f)
                    drawRect(Color(0xFF6D4C41), topLeft = androidx.compose.ui.geometry.Offset(cx, h * 0.54f), size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.12f))
                    drawRect(Color(0xFFFFD54F), topLeft = androidx.compose.ui.geometry.Offset(cx, h * 0.585f), size = androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.012f))
                }
                // Panji
                listOf(0.46f, 0.9f).forEach { bx ->
                    drawRect(Color(0xFF1E3A6B), topLeft = androidx.compose.ui.geometry.Offset(w * bx, h * 0.06f), size = androidx.compose.ui.geometry.Size(w * 0.05f, h * 0.26f))
                    drawCircle(Color(0xFFFFD54F), radius = w * 0.012f, center = androidx.compose.ui.geometry.Offset(w * (bx + 0.025f), h * 0.16f))
                }
            }
        }
        // Meja kasir
        drawRect(Brush.verticalGradient(listOf(Color(0xFF8D6E63), Color(0xFF4E342E)), startY = h * 0.7f, endY = h * 0.86f), topLeft = androidx.compose.ui.geometry.Offset(w * 0.55f, h * 0.7f), size = androidx.compose.ui.geometry.Size(w * 0.45f, h * 0.16f))
        drawRect(Color(0x55000000), size = androidx.compose.ui.geometry.Size(w, h))
    }
}

@Composable
private fun Currency(icon: ImageVector, color: Color, value: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.4f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(value, style = SaoTypography.chip, color = Color.White)
    }
}

@Composable
private fun EquipmentTab(character: CharacterState, items: List<ItemDef>, premium: Boolean, onBuy: (String) -> Unit) {
    var slot by remember { mutableStateOf<EquipSlot?>(null) }
    Column {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip("All", slot == null) { slot = null } }
            items(EquipSlot.entries.filter { it != EquipSlot.RING2 && it != EquipSlot.WINGS }) { s -> FilterChip(s.label, slot == s) { slot = s } }
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items.filter { slot == null || it.slot == slot }, key = { it.id }) { item ->
                val owned = item.id in character.ownedItems
                val price = if (premium) item.diamondPrice else item.price
                val balance = if (premium) character.diamond else character.col
                ShopRow(
                    title = item.name,
                    titleColor = item.rarity.color(),
                    subtitle = "${item.slot.label} · LV ${item.requiredLevel} · ${itemStats(item)}",
                    priceText = formatAmount(price),
                    priceColor = if (premium) DiamondColor else GoldColor,
                    priceIcon = if (premium) Icons.Filled.Diamond else Icons.Filled.MonetizationOn,
                    buttonLabel = if (owned) "DIMILIKI" else "BELI",
                    enabled = !owned && balance >= price,
                    onClick = { onBuy(item.id) },
                )
            }
        }
    }
}

/** Etalase pandai besi: pilih tier material, lalu kualitas (Common → God). */
@Composable
private fun TieredEquipmentTab(character: CharacterState, tiers: IntRange, onBuy: (String, Boolean) -> Unit) {
    var tier by remember(tiers) { mutableStateOf(tiers.first) }
    var slot by remember { mutableStateOf<EquipSlot?>(null) }
    Column {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tiers.toList()) { t ->
                val info = GearTiers.all.first { it.tier == t }
                FilterChip("T$t ${info.material} · LV ${info.level}+", tier == t) { tier = t }
            }
            item { FilterChip("Klasik", tier == 0) { tier = 0 } }
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip("All", slot == null) { slot = null } }
            items(EquipSlot.entries.filter { it != EquipSlot.RING2 && it != EquipSlot.WINGS }) { s -> FilterChip(s.label, slot == s) { slot = s } }
        }
        Spacer(Modifier.height(6.dp))
        if (tier > 0) {
            val q = GearTiers.all.first { it.tier == tier }.qualities
            Text(
                "Kualitas tersedia: " + q.joinToString(" · ") { it.label } + if (Rarity.GOD !in q) "   (God hanya di tier 5-6)" else "",
                style = SaoTypography.itemCaption,
                color = Color.White.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(4.dp))
        }
        val list = (if (tier == 0) ItemCatalog.goldShop else ItemCatalog.tierItems(tier))
            .filter { slot == null || it.slot == slot }
            .sortedWith(compareBy({ it.slot.ordinal }, { it.rarity.ordinal }))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list, key = { it.id }) { item ->
                val owned = item.id in character.ownedItems
                val premium = item.price <= 0 && item.diamondPrice > 0
                val price = if (premium) item.diamondPrice else item.price
                val balance = if (premium) character.diamond else character.col
                ShopRow(
                    title = item.name,
                    titleColor = item.rarity.color(),
                    subtitle = "${item.rarity.label} · ${item.slot.label} · LV ${item.requiredLevel} · ${itemStats(item)}",
                    priceText = formatAmount(price),
                    priceColor = if (premium) DiamondColor else GoldColor,
                    priceIcon = if (premium) Icons.Filled.Diamond else Icons.Filled.MonetizationOn,
                    buttonLabel = if (owned) "DIMILIKI" else "BELI",
                    enabled = !owned && balance >= price,
                    onClick = { onBuy(item.id, premium) },
                )
            }
        }
    }
}

@Composable
private fun ItemsTab(character: CharacterState, onBuy: (String, Int) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(BagItems.goods.filter { it.buyPrice > 0 }, key = { it.id }) { good ->
            val have = character.bag[good.id] ?: 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(good.name.uppercase(), style = SaoTypography.chip, color = Color.White)
                        Text("${good.description}  ·  Dimiliki: $have", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                    }
                    Price(Icons.Filled.MonetizationOn, GoldColor, formatAmount(good.buyPrice))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 10, 50).forEach { q ->
                        SmallAction("BELI x$q", character.col >= good.buyPrice * q, Modifier.weight(1f)) { onBuy(good.id, q) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumTab(character: CharacterState, onBuy: (String) -> Unit, onExchange: (Long) -> Unit) {
    Column {
        Text("TUKAR DIAMOND → GOLD  (1 Diamond = 1.000 Gold)", style = SaoTypography.chip, color = DiamondColor)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(10L, 100L, 1_000L).forEach { d ->
                SmallAction("$d → ${formatAmount(d * 1000)}", character.diamond >= d, Modifier.weight(1f)) { onExchange(d) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f)) {
            EquipmentTab(character, ItemCatalog.premiumShop, premium = true, onBuy = onBuy)
        }
    }
}

@Composable
private fun SellTab(character: CharacterState, onSellEquipment: (String) -> Unit, onSellGood: (String, Int) -> Unit) {
    val equipped = character.equipped.values.toSet()
    val sellableEquip = character.ownedItems.mapNotNull { ItemCatalog.get(it) }.filter { it.id !in equipped }
    val goods = character.bag.entries.mapNotNull { (id, n) -> BagItems.get(id)?.let { it to n } }.filter { it.second > 0 }
        .sortedBy { if (it.first.kind == GoodKind.MATERIAL) 0 else 1 }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Text("MATERIAL & POTION", style = SaoTypography.chip, color = GoldColor) }
        if (goods.isEmpty()) item { Text("Tas kosong. Kumpulkan drop di field.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f)) }
        items(goods, key = { "g_" + it.first.id }) { (good, n) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${good.name.uppercase()}  x$n", style = SaoTypography.chip, color = Color.White)
                        Text("Harga jual ${formatAmount(good.sellPrice)} / pcs", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallAction("JUAL 1", true, Modifier.weight(1f)) { onSellGood(good.id, 1) }
                    SmallAction("JUAL SEMUA (+${formatAmount(good.sellPrice * n)})", true, Modifier.weight(2f)) { onSellGood(good.id, n) }
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Text("EQUIPMENT (yang tidak dipakai)", style = SaoTypography.chip, color = GoldColor)
        }
        if (sellableEquip.isEmpty()) item { Text("Tidak ada equipment cadangan.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f)) }
        items(sellableEquip, key = { "e_" + it.id }) { item ->
            ShopRow(
                title = item.name,
                titleColor = item.rarity.color(),
                subtitle = "${item.slot.label} · ${itemStats(item)}",
                priceText = "+" + formatAmount(character.sellPriceOf(item)),
                priceColor = GoldColor,
                priceIcon = Icons.Filled.MonetizationOn,
                buttonLabel = "JUAL",
                enabled = true,
                onClick = { onSellEquipment(item.id) },
            )
        }
    }
}

@Composable
private fun TopUpTab(onTopUp: (TopUpPack) -> Unit, onRedeem: (String, RedeemKind) -> Unit) {
    var code by remember { mutableStateOf("") }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("KODE KUPON / GIFT CODE", style = SaoTypography.chip, color = GoldColor)
            Spacer(Modifier.height(6.dp))
            SaoTextInput(value = code, onValueChange = { code = it }, placeholder = "Masukkan kode", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallAction("KLAIM DIAMOND", code.isNotBlank(), Modifier.weight(1f)) { onRedeem(code, RedeemKind.DIAMOND) }
                SmallAction("KLAIM GOLD", code.isNotBlank(), Modifier.weight(1f)) { onRedeem(code, RedeemKind.GOLD) }
            }
            Spacer(Modifier.height(10.dp))
            Text("BELI DIAMOND", style = SaoTypography.chip, color = DiamondColor)
            Text("Pembayaran dalam aplikasi belum tersedia di versi ini.", style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.6f))
        }
        items(TopUpPacks) { pack ->
            ShopRow(
                title = "${"%,d".format(pack.diamonds)} Diamond",
                titleColor = DiamondColor,
                subtitle = if (pack.bonus > 0) "Bonus +${pack.bonus}" else "Paket dasar",
                priceText = pack.priceLabel,
                priceColor = Color.White,
                priceIcon = null,
                buttonLabel = "BELI",
                enabled = true,
                onClick = { onTopUp(pack) },
            )
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun ShopRow(
    title: String,
    titleColor: Color,
    subtitle: String,
    priceText: String,
    priceColor: Color,
    priceIcon: ImageVector?,
    buttonLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Brush.horizontalGradient(listOf(titleColor.copy(alpha = 0.18f), Color.White.copy(alpha = 0.04f))))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(titleColor),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = SaoTypography.itemTitle, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = SaoTypography.itemCaption, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (priceIcon != null) Price(priceIcon, priceColor, priceText) else Text(priceText, style = SaoTypography.chip, color = priceColor)
        Spacer(Modifier.width(8.dp))
        SmallAction(buttonLabel, enabled, Modifier.width(84.dp), onClick)
    }
}

@Composable
private fun Price(icon: ImageVector, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(text, style = SaoTypography.chip, color = color)
    }
}

@Composable
private fun SmallAction(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) colors.accent else Color.White.copy(alpha = 0.12f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = SaoTypography.chip, color = if (enabled) colors.textOnAccent else Color.White.copy(alpha = 0.5f), maxLines = 1)
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Text(
        label.uppercase(),
        style = SaoTypography.chip,
        color = if (selected) colors.textOnAccent else Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.accent else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

private fun itemStats(item: ItemDef): String = buildList {
    if (item.attack > 0) add("ATK+${item.attack}")
    if (item.defense > 0) add("DEF+${item.defense}")
    item.bonus.forEach { (s, v) -> add("${s.short}+$v") }
}.joinToString(" ")

@Suppress("unused")
private val keepPalette = SaoPalette.HpGreen
