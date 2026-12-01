package com.aincrad.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aincrad.launcher.core.audio.SaoSfx
import com.aincrad.launcher.domain.model.AppCategoryDef
import com.aincrad.launcher.ui.theme.SaoPalette
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

private val SheetShape = RoundedCornerShape(6.dp)
private val OptionShape = RoundedCornerShape(4.dp)

@Immutable
data class SheetOption(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val danger: Boolean = false,
    val selected: Boolean = false,
)

/** Bingkai dialog SAO generik dengan header + tombol tutup. */
@Composable
private fun SaoSheetFrame(
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = SaoTheme.colors
    val config = LocalConfiguration.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 420f)) }
    Column(
        modifier = Modifier
            .width((config.screenWidthDp * 0.86f).dp)
            .heightIn(max = (config.screenHeightDp * 0.8f).dp)
            .graphicsLayer {
                val p = appear.value
                alpha = p.coerceIn(0f, 1f)
                scaleX = 0.9f + 0.1f * p
                scaleY = 0.85f + 0.15f * p
            }
            .clip(SheetShape)
            .background(if (colors.isDark) Color(0xFF0B0F14) else Color(0xFFEEF0F3))
            .background(Brush.verticalGradient(listOf(colors.panelBackground, colors.panelBackgroundAlt)))
            .border(1.dp, colors.panelBorder, SheetShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(colors.alertHeaderStart, colors.alertHeaderEnd)))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title.uppercase(),
                style = SaoTypography.dialogTitle,
                color = colors.alertHeaderText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Filled.Close,
                contentDescription = "Tutup",
                tint = colors.alertHeaderText,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(3.dp),
            )
        }
        content()
    }
}

/** Daftar pilihan bergaya SAO (pengganti context menu). */
@Composable
fun SaoActionSheet(
    visible: Boolean,
    title: String,
    options: List<SheetOption>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
    subtitle: String? = null,
) {
    if (!visible) return
    val colors = SaoTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SaoSheetFrame(title = title, onClose = {
            onPlaySound(SaoSfx.CLICK)
            onDismiss()
        }) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                if (subtitle != null) {
                    Text(subtitle, style = SaoTypography.itemCaption, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                }
                options.forEach { option ->
                    val tint = if (option.danger) SaoPalette.CancelRed else colors.accent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(OptionShape)
                            .background(if (option.selected) colors.itemPressed else colors.fieldBackground)
                            .border(1.dp, if (option.selected) colors.accent else Color.Transparent, OptionShape)
                            .clickable {
                                onPlaySound(SaoSfx.CLICK)
                                onSelect(option.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (option.icon != null) {
                            Icon(option.icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            option.label.uppercase(),
                            style = SaoTypography.chip,
                            color = if (option.danger) SaoPalette.CancelRed else colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (option.selected) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Kelola kategori Inventory: ganti nama, hapus (kategori buatan), tambah baru. */
@Composable
fun SaoCategoryManagerDialog(
    visible: Boolean,
    categories: List<AppCategoryDef>,
    appCounts: Map<String, Int>,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
    onPlaySound: (SaoSfx) -> Unit,
) {
    if (!visible) return
    val colors = SaoTheme.colors
    var editingId by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SaoSheetFrame(title = "Kategori", onClose = {
            onPlaySound(SaoSfx.CLICK)
            onDismiss()
        }) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                Text(
                    "Kategori otomatis bisa diganti namanya. Kategori buatan sendiri bisa dihapus. " +
                        "Pindahkan aplikasi lewat tekan lama di Inventory.",
                    style = SaoTypography.itemCaption,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))

                // Tambah kategori baru
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SaoTextInput(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = "Nama kategori baru",
                        modifier = Modifier.weight(1f),
                        onDone = {
                            if (newName.isNotBlank()) {
                                onPlaySound(SaoSfx.CLICK)
                                onAdd(newName)
                                newName = ""
                            }
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    RoundIconButton(Icons.Filled.Add, "Tambah", colors.accent) {
                        if (newName.isNotBlank()) {
                            onPlaySound(SaoSfx.CLICK)
                            onAdd(newName)
                            newName = ""
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                categories.forEach { cat ->
                    val editing = editingId == cat.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(OptionShape)
                            .background(colors.fieldBackground)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (editing) {
                            SaoTextInput(
                                value = editText,
                                onValueChange = { editText = it },
                                placeholder = cat.name,
                                modifier = Modifier.weight(1f),
                                onDone = {
                                    onRename(cat.id, editText)
                                    editingId = null
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            RoundIconButton(Icons.Filled.Check, "Simpan", SaoPalette.ConfirmGreen) {
                                onPlaySound(SaoSfx.CLICK)
                                onRename(cat.id, editText)
                                editingId = null
                            }
                        } else {
                            Column(Modifier.weight(1f)) {
                                Text(cat.name.uppercase(), style = SaoTypography.chip, color = colors.textPrimary)
                                Text(
                                    (if (cat.isCustom) "Buatan sendiri" else "Otomatis") + " · ${appCounts[cat.id] ?: 0} app",
                                    style = SaoTypography.itemCaption,
                                    color = colors.textSecondary,
                                )
                            }
                            RoundIconButton(Icons.Filled.Edit, "Ganti nama", colors.accent) {
                                onPlaySound(SaoSfx.CLICK)
                                editText = cat.name
                                editingId = cat.id
                            }
                            if (cat.isCustom) {
                                Spacer(Modifier.width(6.dp))
                                RoundIconButton(Icons.Filled.Delete, "Hapus", SaoPalette.CancelRed) {
                                    onPlaySound(SaoSfx.CLICK)
                                    onDelete(cat.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SaoTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val colors = SaoTheme.colors
    BasicTextField(
        value = value,
        onValueChange = { if (it.length <= 20) onValueChange(it) },
        singleLine = true,
        textStyle = SaoTypography.field.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .clip(OptionShape)
                    .background(colors.fieldBackground)
                    .border(1.dp, colors.accent.copy(alpha = 0.45f), OptionShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = SaoTypography.field, color = colors.textSecondary)
                inner()
            }
        },
    )
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    val colors = SaoTheme.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(colors.buttonIdle)
            .border(1.dp, tint.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}
