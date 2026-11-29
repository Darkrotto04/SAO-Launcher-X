package com.aincrad.launcher.ui.world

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
import androidx.compose.material3.Text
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

/** Market: beli equipment & potion (Gold), item premium (Diamond), jual, top up & kode kupon. */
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
) {
    val colors = SaoTheme.colors
    var tab by remember(initialTab) { mutableStateOf(initialTab) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(12.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Inventory, contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text(title.uppercase(), style = SaoTypography.panelTitle, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
            Currency(Icons.Filled.MonetizationOn, GoldColor, formatAmount(character.col))
            Spacer(Modifier.width(8.dp))
            Currency(Icons.Filled.Diamond, DiamondColor, formatAmount(character.diamond))
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable {
                        onPlaySound(SaoSfx.CLICK)
                        onClose()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(Modifier.weight(1f)) {
            // Tab kiri
            Column(Modifier.width(118.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShopTab.entries.forEach { t ->
                    val sel = t == tab
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .background(if (sel) colors.accent else Color.White.copy(alpha = 0.06f))
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                tab = t
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(t.icon, contentDescription = null, tint = if (sel) colors.textOnAccent else Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(t.label.uppercase(), style = SaoTypography.chip, color = if (sel) colors.textOnAccent else Color.White, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CardShape)
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(8.dp),
            ) {
                when (tab) {
                    ShopTab.EQUIPMENT -> TieredEquipmentTab(character, tiers, onBuy = { id, dia -> onPlaySound(SaoSfx.CLICK); onBuyEquipment(id, dia) })
                    ShopTab.ITEMS -> ItemsTab(character, onBuy = { id, q -> onPlaySound(SaoSfx.CLICK); onBuyGood(id, q) })
                    ShopTab.PREMIUM -> PremiumTab(character, onBuy = { onPlaySound(SaoSfx.CLICK); onBuyEquipment(it, true) }, onExchange = { onPlaySound(SaoSfx.CLICK); onExchange(it) })
                    ShopTab.SELL -> SellTab(character, onSellEquipment = { onPlaySound(SaoSfx.CLICK); onSellEquipment(it) }, onSellGood = { id, q -> onPlaySound(SaoSfx.CLICK); onSellGood(id, q) })
                    ShopTab.TOPUP -> TopUpTab(onTopUp = { onPlaySound(SaoSfx.CLICK); onTopUp(it) }, onRedeem = { c, k -> onPlaySound(SaoSfx.CLICK); onRedeem(c, k) })
                }
            }
        }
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
            items(EquipSlot.entries) { s -> FilterChip(s.label, slot == s) { slot = s } }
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
            items(EquipSlot.entries) { s -> FilterChip(s.label, slot == s) { slot = s } }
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
                priceText = "+" + formatAmount(item.sellPrice),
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
