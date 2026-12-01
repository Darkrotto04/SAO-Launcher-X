package com.aincrad.launcher.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.aincrad.launcher.apps.SaoMusicActivity
import com.aincrad.launcher.ui.i18n.Text
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class MusicChoice(val label: String, val icon: ImageBitmap?, val intent: Intent)

private fun loadMusicChoices(ctx: Context): List<MusicChoice> {
    val pm = ctx.packageManager
    fun icon(d: android.graphics.drawable.Drawable?) = runCatching { d?.toBitmap(144, 144)?.asImageBitmap() }.getOrNull()
    val out = ArrayList<MusicChoice>()
    // SAO Music selalu pertama, dengan ikon ungunya sendiri.
    val sao = ComponentName(ctx, SaoMusicActivity::class.java)
    out += MusicChoice(
        "SAO Music",
        icon(runCatching { pm.getActivityIcon(sao) }.getOrNull()),
        Intent().setComponent(sao),
    )
    val seen = HashSet<String>()
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
    runCatching { pm.queryIntentActivities(query, 0) }.getOrDefault(emptyList()).forEach { ri ->
        val ai = ri.activityInfo ?: return@forEach
        if (ai.packageName == ctx.packageName || !seen.add(ai.packageName)) return@forEach
        val launch = pm.getLaunchIntentForPackage(ai.packageName) ?: Intent(Intent.ACTION_MAIN).setClassName(ai.packageName, ai.name)
        out += MusicChoice(ri.loadLabel(pm).toString(), icon(runCatching { pm.getApplicationIcon(ai.packageName) }.getOrNull()), launch)
    }
    return out
}

/** Pemilih aplikasi musik bergaya SAO: 3 kolom, SAO Music di depan. */
@Composable
fun MusicPickerDialog(onDismiss: () -> Unit, onLaunched: () -> Unit) {
    val ctx = LocalContext.current
    val colors = SaoTheme.colors
    var choices by remember { mutableStateOf<List<MusicChoice>?>(null) }
    LaunchedEffect(Unit) { choices = withContext(Dispatchers.IO) { loadMusicChoices(ctx) } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            SaoPanelFrame(
                title = "Pilih aplikasi musik",
                icon = Icons.Filled.MusicNote,
                modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(0.9f)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            ) {
                val list = choices
                if (list == null) {
                    Text("Memuat…", style = SaoTypography.itemCaption, color = colors.textSecondary, modifier = Modifier.padding(16.dp))
                } else {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        list.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { c ->
                                    Column(
                                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp))
                                            .background(colors.fieldBackground)
                                            .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                            .clickable {
                                                val ok = runCatching { ctx.startActivity(c.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
                                                if (ok) onLaunched() else onDismiss()
                                            }
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        val ic = c.icon
                                        if (ic != null) Image(bitmap = ic, contentDescription = c.label, modifier = Modifier.size(36.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            c.label, style = SaoTypography.itemCaption, color = colors.textPrimary,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}
