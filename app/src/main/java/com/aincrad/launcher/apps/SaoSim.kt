package com.aincrad.launcher.apps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aincrad.launcher.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.aincrad.launcher.ui.theme.SaoTheme
import com.aincrad.launcher.ui.theme.SaoTypography

/** Satu kartu SIM aktif. */
data class SimSlot(val subId: Int, val slot: Int, val carrier: String, val number: String)

/** Daftar SIM aktif + SIM pilihan untuk panggilan & SMS (SIM 1 / SIM 2). */
object SaoSim {
    var sims by mutableStateOf<List<SimSlot>>(emptyList())
        private set

    /** subId terpilih; null = ikuti default sistem / tanya. */
    var selected by mutableStateOf<Int?>(null)

    private fun can(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun refresh(ctx: Context) {
        if (!can(ctx)) return
        sims = runCatching {
            val sm = ctx.getSystemService(SubscriptionManager::class.java)
            sm.activeSubscriptionInfoList.orEmpty().sortedBy { it.simSlotIndex }.map {
                SimSlot(
                    it.subscriptionId,
                    it.simSlotIndex,
                    (it.carrierName ?: it.displayName ?: "SIM").toString(),
                    @Suppress("DEPRECATION") it.number.orEmpty(),
                )
            }
        }.getOrDefault(emptyList())
        if (selected == null || sims.none { it.subId == selected }) {
            val def = runCatching { SubscriptionManager.getDefaultVoiceSubscriptionId() }.getOrDefault(-1)
            selected = sims.firstOrNull { it.subId == def }?.subId ?: sims.firstOrNull()?.subId
        }
    }

    /** Akun telepon (telecom) yang sesuai SIM terpilih, untuk ACTION_CALL. */
    @SuppressLint("MissingPermission")
    fun phoneAccount(ctx: Context): PhoneAccountHandle? {
        val sub = selected ?: return null
        if (!can(ctx)) return null
        return runCatching {
            val tm = ctx.getSystemService(TelecomManager::class.java)
            val accounts = tm.callCapablePhoneAccounts
            if (Build.VERSION.SDK_INT >= 30) {
                val tel = ctx.getSystemService(TelephonyManager::class.java)
                accounts.firstOrNull { tel.getSubscriptionId(it) == sub }
            } else {
                val idx = sims.indexOfFirst { it.subId == sub }
                accounts.getOrNull(idx)
            }
        }.getOrNull()
    }

    fun smsManager(ctx: Context): SmsManager {
        val sub = selected
        return if (Build.VERSION.SDK_INT >= 31) {
            val base = ctx.getSystemService(SmsManager::class.java)
            if (sub != null) base.createForSubscriptionId(sub) else base
        } else {
            @Suppress("DEPRECATION")
            if (sub != null) SmsManager.getSmsManagerForSubscriptionId(sub) else SmsManager.getDefault()
        }
    }
}

/** Pilihan SIM 1 / SIM 2 (hanya tampil bila ada lebih dari 1 SIM). */
@Composable
fun SimSelector(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { SaoSim.refresh(ctx) }
    val sims = SaoSim.sims
    if (sims.size < 2) {
        if (sims.size == 1) Text("SIM ${sims[0].slot + 1} · ${sims[0].carrier}", style = SaoTypography.itemCaption, color = SaoAppColors.Muted, modifier = modifier.padding(4.dp))
        return
    }
    val accent = SaoTheme.colors.accent
    Row(modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sims.forEach { s ->
            val sel = SaoSim.selected == s.subId
            Text(
                "SIM ${s.slot + 1} · ${s.carrier}",
                style = SaoTypography.chip,
                color = if (sel) Color(0xFF0B1424) else SaoAppColors.Text,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) accent else Color.White.copy(alpha = 0.08f))
                    .border(1.dp, if (sel) accent else SaoAppColors.Line, RoundedCornerShape(50))
                    .clickable { SaoSim.selected = s.subId }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
