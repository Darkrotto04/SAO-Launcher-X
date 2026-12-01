package com.aincrad.launcher.keyboard

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aincrad.launcher.SaoLauncherApp
import com.aincrad.launcher.data.settings.SettingsSnapshot
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Page { LETTERS, SYMBOLS, SYMBOLS2, EMOJI, CLIPBOARD, EDIT }

private val ROW1 = "qwertyuiop"
private val ROW2 = "asdfghjkl"
private val ROW3 = "zxcvbnm"
/** Tahan huruf → karakter ini. */
private val HOLD = mapOf(
    'q' to "1", 'w' to "2", 'e' to "3", 'r' to "4", 't' to "5", 'y' to "6", 'u' to "7", 'i' to "8", 'o' to "9", 'p' to "0",
    'a' to "@", 's' to "#", 'd' to "$", 'f' to "_", 'g' to "&", 'h' to "-", 'j' to "+", 'k' to "(", 'l' to ")",
    'z' to "*", 'x' to "\"", 'c' to "'", 'v' to ":", 'b' to ";", 'n' to "!", 'm' to "?",
)
private val SYM1 = listOf("1234567890", "@#\$_&-+()/", "*\"':;!?")
private val SYM2 = listOf("~`|•√π÷×¶∆", "£€¥^°={}\\", "%©®™✓[]")

@Composable
fun SaoKeyboardView(svc: SaoKeyboardService) {
    val settings = remember { (svc.application as SaoLauncherApp).container.settings.settings }
    val s by settings.collectAsState(initial = SettingsSnapshot())
    SaoTheme(themeId = s.themeId) {
        val tick by svc.styleTick
        val sao = SaoTheme.colors
        val kb = remember(tick, sao) { kbStyle(svc.prefs.theme, svc.prefs.font, svc.prefs.fontScale, sao) }
        androidx.compose.runtime.CompositionLocalProvider(LocalKb provides kb) { KeyboardBody(svc) }
    }
}

@Composable
private fun KeyboardBody(svc: SaoKeyboardService) {
    val colors = LocalKb.current
    var page by remember { mutableStateOf(Page.LETTERS) }
    val shift by svc.shift
    val sugg by svc.suggestions
    val editor by svc.editor
    val listening by svc.listening
    val enterLabel by svc.enterLabel
    val keyH = (46f * svc.prefs.heightScale).dp
    val bg = Brush.verticalGradient(listOf(colors.panelBackground.copy(alpha = 1f), colors.panelBackgroundAlt.copy(alpha = 1f)))

    Column(
        Modifier
            .fillMaxWidth()
            .background(bg)
            .border(1.dp, colors.separator)
            .navigationBarsPadding()
            .padding(horizontal = 3.dp, vertical = 4.dp),
    ) {
        // Bilah atas: saran kata atau toolbar
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            if (sugg.isNotEmpty() && page == Page.LETTERS) {
                sugg.forEachIndexed { i, w ->
                    Text(
                        w,
                        style = SaoTypography.chip.copy(fontSize = 15.sp, letterSpacing = 0.5.sp),
                        color = if (i == 0) colors.accent else colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(colors.radius)).clickable { svc.pickSuggestion(w) }.padding(vertical = 8.dp),
                    )
                    if (i < sugg.lastIndex) Box(Modifier.width(1.dp).height(20.dp).background(colors.separator))
                }
            } else {
                ToolIcon(Icons.Filled.EmojiEmotions, page == Page.EMOJI) { page = if (page == Page.EMOJI) Page.LETTERS else Page.EMOJI }
                ToolIcon(Icons.Filled.ContentPaste, page == Page.CLIPBOARD) { page = if (page == Page.CLIPBOARD) Page.LETTERS else Page.CLIPBOARD }
                ToolIcon(Icons.Filled.TextFields, page == Page.EDIT) { page = if (page == Page.EDIT) Page.LETTERS else Page.EDIT }
                Spacer(Modifier.weight(1f))
                if (listening) Text("Mendengarkan…", style = SaoTypography.itemCaption, color = colors.accent, modifier = Modifier.padding(end = 4.dp))
                ToolIcon(Icons.Filled.Mic, listening) { svc.toggleVoice() }
                ToolIcon(Icons.Filled.Language, false) { svc.switchKeyboard() }
                ToolIcon(Icons.Filled.Settings, false) { svc.openSettings() }
            }
        }
        when {
            editor == EditorKind.NUMBER -> NumPad(svc, keyH, enterLabel)
            page == Page.EMOJI -> EmojiPage(svc, keyH) { page = Page.LETTERS }
            page == Page.CLIPBOARD -> ClipPage(svc, keyH) { page = Page.LETTERS }
            page == Page.EDIT -> EditPage(svc, keyH) { page = Page.LETTERS }
            else -> {
                val letters = page == Page.LETTERS
                val rows = when (page) {
                    Page.SYMBOLS -> SYM1
                    Page.SYMBOLS2 -> SYM2
                    else -> listOf(ROW1, ROW2, ROW3)
                }
                if (letters && svc.prefs.numberRow) KeyRow { "1234567890".forEach { c -> CharKey(svc, c.toString(), null, keyH * 0.82f) } }
                KeyRow { rows[0].forEach { c -> CharKey(svc, c.toString(), if (letters) HOLD[c] else null, keyH, upper = letters && shift != ShiftState.OFF) } }
                KeyRow(pad = if (letters) 0.5f else 0f) { rows[1].forEach { c -> CharKey(svc, c.toString(), if (letters) HOLD[c] else null, keyH, upper = letters && shift != ShiftState.OFF) } }
                KeyRow {
                    if (letters) {
                        FuncKey(
                            if (shift == ShiftState.LOCK) "⇪" else "⇧", keyH, 1.5f,
                            active = shift != ShiftState.OFF,
                            onDouble = { svc.shift.value = ShiftState.LOCK },
                        ) { svc.shift.value = if (shift == ShiftState.OFF) ShiftState.ONCE else ShiftState.OFF }
                    } else {
                        FuncKey(if (page == Page.SYMBOLS) "=\\<" else "?123", keyH, 1.5f) { page = if (page == Page.SYMBOLS) Page.SYMBOLS2 else Page.SYMBOLS }
                    }
                    rows[2].forEach { c -> CharKey(svc, c.toString(), if (letters) HOLD[c] else null, keyH, upper = letters && shift != ShiftState.OFF) }
                    BackspaceKey(svc, keyH, 1.5f)
                }
                KeyRow {
                    FuncKey(if (letters) "?123" else "ABC", keyH, 1.4f) { page = if (letters) Page.SYMBOLS else Page.LETTERS }
                    CharKey(svc, ",", null, keyH)
                    SpaceKey(svc, keyH, 4.6f)
                    CharKey(svc, ".", "?", keyH)
                    FuncKey(enterLabel, keyH, 1.6f, accent = true) { svc.enter() }
                }
            }
        }
    }
}

@Composable
private fun KeyRow(pad: Float = 0f, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.Center) {
        if (pad > 0f) Spacer(Modifier.weight(pad))
        content()
        if (pad > 0f) Spacer(Modifier.weight(pad))
    }
}

/** Tombol huruf: ketuk = ketik, tahan = karakter alternatif (ditampilkan kecil di pojok). */
@Composable
private fun RowScope.CharKey(svc: SaoKeyboardService, ch: String, hold: String?, h: androidx.compose.ui.unit.Dp, upper: Boolean = false) {
    val colors = LocalKb.current
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .weight(1f)
            .height(h)
            .padding(horizontal = 2.dp)
            .graphicsLayer { val k = if (pressed) 1.12f else 1f; scaleX = k; scaleY = k }
            .drawBehind { if (colors.keyShadow) drawRoundRect(androidx.compose.ui.graphics.Color(0x59000000), topLeft = androidx.compose.ui.geometry.Offset(0f, 1.5.dp.toPx()), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(colors.radius.toPx())) }
            .clip(RoundedCornerShape(colors.radius))
            .background(if (pressed) colors.accent.copy(alpha = 0.55f) else colors.fieldBackground.copy(alpha = 0.95f))
            .border(1.dp, if (pressed && svc.prefs.glow) colors.accent else colors.separator, RoundedCornerShape(colors.radius))
            .pointerInput(ch, hold) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    svc.feedback(view)
                    var held = false
                    val up = withTimeoutOrNull(380) { waitForUpOrCancellation() }
                    if (up == null && hold != null) {
                        held = true
                        svc.feedback(view)
                        svc.commitRaw(hold)
                        waitForUpOrCancellation()
                    }
                    pressed = false
                    if (!held) svc.typeChar(ch)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(if (upper) ch.uppercase() else ch, style = SaoTypography.itemTitle.copy(fontSize = 20.sp * colors.fontScale, fontFamily = colors.font), color = colors.textPrimary)
        if (hold != null) Text(hold, style = SaoTypography.itemCaption.copy(fontSize = 9.sp), color = colors.textSecondary, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp))
    }
}


@Composable
private fun RowScope.FuncKey(
    label: String,
    h: androidx.compose.ui.unit.Dp,
    weight: Float,
    active: Boolean = false,
    accent: Boolean = false,
    onDouble: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = LocalKb.current
    val view = LocalView.current
    var lastTap by remember { mutableStateOf(0L) }
    Box(
        Modifier
            .weight(weight)
            .height(h)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(colors.radius))
            .background(if (accent || active) colors.accent else colors.buttonIdle.copy(alpha = 0.9f))
            .clickable {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                val now = System.currentTimeMillis()
                if (onDouble != null && now - lastTap < 300) onDouble() else onClick()
                lastTap = now
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = SaoTypography.chip.copy(fontSize = 14.sp * colors.fontScale, fontFamily = colors.font), color = if (accent || active) colors.textOnAccent else colors.buttonIdleIcon, maxLines = 1)
    }
}

/** Hapus: ketuk = 1 huruf, tahan = berulang, geser ke kiri = hapus kata. */
@Composable
private fun RowScope.BackspaceKey(svc: SaoKeyboardService, h: androidx.compose.ui.unit.Dp, weight: Float) {
    val colors = LocalKb.current
    val view = LocalView.current
    Box(
        Modifier
            .weight(weight)
            .height(h)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(colors.radius))
            .background(colors.buttonIdle.copy(alpha = 0.9f))
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        svc.feedback(view)
                        svc.backspace()
                        val startX = down.position.x
                        var swiped = false
                        val job = launch {
                            delay(420)
                            while (true) { svc.backspace(); delay(55) }
                        }
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull() ?: break
                            if (!swiped && startX - c.position.x > 60f) { swiped = true; job.cancel(); svc.deleteWord() }
                            if (!c.pressed) break
                        }
                        job.cancel()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Hapus", tint = colors.buttonIdleIcon)
    }
}

/** Spasi: ketuk = spasi, geser kiri/kanan = gerakkan kursor. */
@Composable
private fun RowScope.SpaceKey(svc: SaoKeyboardService, h: androidx.compose.ui.unit.Dp, weight: Float) {
    val colors = LocalKb.current
    val view = LocalView.current
    Box(
        Modifier
            .weight(weight)
            .height(h)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(colors.radius))
            .background(colors.fieldBackground.copy(alpha = 0.95f))
            .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(colors.radius))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    svc.feedback(view)
                    var lastX = down.position.x
                    var moved = false
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull() ?: break
                        val dx = c.position.x - lastX
                        if (kotlin.math.abs(dx) > 22f) {
                            moved = true
                            svc.moveCursor(if (dx > 0) 1 else -1)
                            lastX = c.position.x
                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        }
                        if (!c.pressed) break
                    }
                    if (!moved) svc.space()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("SAO · LINK START", style = SaoTypography.itemCaption, color = colors.textSecondary)
    }
}

@Composable
private fun ToolIcon(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val colors = LocalKb.current
    Box(
        Modifier.padding(horizontal = 3.dp).height(34.dp).width(40.dp).clip(RoundedCornerShape(50))
            .background(if (active) colors.accent else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = if (active) colors.textOnAccent else colors.textPrimary) }
}

@Composable
private fun NumPad(svc: SaoKeyboardService, h: androidx.compose.ui.unit.Dp, enterLabel: String) {
    listOf("123", "456", "789").forEach { r -> KeyRow { r.forEach { c -> CharKey(svc, c.toString(), null, h * 1.1f) } } }
    KeyRow {
        CharKey(svc, "+", "*", h * 1.1f)
        CharKey(svc, "0", null, h * 1.1f)
        CharKey(svc, ".", ",", h * 1.1f)
    }
    KeyRow {
        FuncKey("ABC", h, 1f) { svc.editor.value = EditorKind.TEXT }
        CharKey(svc, "-", "#", h)
        BackspaceKey(svc, h, 1f)
        FuncKey(enterLabel, h, 1f, accent = true) { svc.enter() }
    }
}

@Composable
private fun EmojiPage(svc: SaoKeyboardService, h: androidx.compose.ui.unit.Dp, onBack: () -> Unit) {
    val colors = LocalKb.current
    var cat by remember { mutableIntStateOf(if (svc.prefs.recentEmoji.isBlank()) 1 else 0) }
    val recent = svc.prefs.recentEmoji.split(" ").filter { it.isNotBlank() }
    val cats = listOf("🕘" to recent) + EMOJI_CATEGORIES
    Column(Modifier.fillMaxWidth().height(h * 4 + 16.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            cats.forEachIndexed { i, (k, _) ->
                Text(
                    k, fontSize = 20.sp,
                    modifier = Modifier.clip(RoundedCornerShape(colors.radius)).background(if (i == cat) colors.accent.copy(alpha = 0.4f) else Color.Transparent)
                        .clickable { cat = i }.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.weight(1f).fillMaxWidth()) {
            items(cats[cat].second) { e ->
                Text(
                    e, fontSize = 26.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(colors.radius)).clickable {
                        svc.commitRaw(e)
                        svc.prefs.recentEmoji = (listOf(e) + recent.filter { it != e }).take(32).joinToString(" ")
                    }.padding(4.dp),
                )
            }
        }
        Row {
            FuncKey("ABC", h, 1.5f, onClick = onBack)
            SpaceKey(svc, h, 4f)
            BackspaceKey(svc, h, 1.5f)
        }
    }
}

@Composable
private fun ClipPage(svc: SaoKeyboardService, h: androidx.compose.ui.unit.Dp, onBack: () -> Unit) {
    val colors = LocalKb.current
    Column(Modifier.fillMaxWidth().height(h * 4 + 16.dp)) {
        Text("RIWAYAT CLIPBOARD (hanya di memori, hilang saat keyboard ditutup)", style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(4.dp))
        if (svc.clipboard.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("Salin teks di aplikasi mana pun, lalu tempel dari sini.", style = SaoTypography.itemTitle, color = colors.textSecondary)
        } else LazyColumn(Modifier.weight(1f)) {
            items(svc.clipboard.toList()) { t ->
                Text(
                    t, maxLines = 2, style = SaoTypography.itemTitle, color = colors.textPrimary,
                    modifier = Modifier.fillMaxWidth().padding(2.dp).clip(RoundedCornerShape(colors.radius)).background(colors.fieldBackground)
                        .clickable { svc.commitRaw(t) }.padding(10.dp),
                )
            }
        }
        Row {
            FuncKey("ABC", h, 1.5f, onClick = onBack)
            FuncKey("TEMPEL", h, 2f) { svc.paste() }
            FuncKey("HAPUS RIWAYAT", h, 2.5f) { svc.clipboard.clear() }
        }
    }
}

/** Mode edit teks: kursor, pilih, salin/potong/tempel, urungkan. */
@Composable
private fun EditPage(svc: SaoKeyboardService, h: androidx.compose.ui.unit.Dp, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().height(h * 4 + 16.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        Row {
            FuncKey("◀", h, 1f) { svc.moveCursor(-1) }
            FuncKey("▲", h, 1f) { svc.sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_DPAD_UP) }
            FuncKey("▼", h, 1f) { svc.sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_DPAD_DOWN) }
            FuncKey("▶", h, 1f) { svc.moveCursor(1) }
        }
        Row {
            FuncKey("PILIH SEMUA", h, 1f) { svc.selectAll() }
            FuncKey("SALIN", h, 1f) { svc.copy() }
            FuncKey("POTONG", h, 1f) { svc.cut() }
        }
        Row {
            FuncKey("TEMPEL", h, 1f) { svc.paste() }
            FuncKey("URUNG", h, 1f) { svc.undo() }
            FuncKey("⇤ AWAL", h, 1f) { svc.sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_MOVE_HOME) }
            FuncKey("AKHIR ⇥", h, 1f) { svc.sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_MOVE_END) }
        }
        Row {
            FuncKey("ABC", h, 1f, onClick = onBack)
            BackspaceKey(svc, h, 1f)
        }
    }
}

@Suppress("unused")
private val unusedIcons = listOf(Icons.Filled.Keyboard, Icons.Filled.KeyboardArrowUp)

@Suppress("unused")
private fun Modifier.unusedFill() = this.fillMaxSize()
