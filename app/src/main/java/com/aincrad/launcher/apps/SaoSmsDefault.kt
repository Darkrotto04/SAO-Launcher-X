package com.aincrad.launcher.apps

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Telephony
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.aincrad.launcher.R

/**
 * Dukungan "aplikasi SMS default" untuk SAO Pesan.
 *
 * Kenapa perlu: sejak Android 16 (juga HyperOS 3), SMS berisi kode OTP disembunyikan ±3 jam dari
 * aplikasi yang hanya punya izin READ_SMS. Pengecualiannya: aplikasi SMS default. Jadi agar OTP
 * langsung muncul di SAO Pesan, SAO Pesan harus menjadi aplikasi SMS default — dan aplikasi SMS
 * default wajib menerima (SMS_DELIVER), menyimpan, dan memberi notifikasi sendiri.
 */
object SaoSmsDefault {
    const val CHANNEL = "sao_sms_incoming"
    private const val SUB_COL = "sub_id"

    fun isDefault(ctx: Context): Boolean =
        runCatching { Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName }.getOrDefault(false)

    /** Intent permintaan menjadi aplikasi SMS default (dialog sistem). */
    fun requestIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 29) {
            ctx.getSystemService(android.app.role.RoleManager::class.java).createRequestRoleIntent(android.app.role.RoleManager.ROLE_SMS)
        } else {
            @Suppress("DEPRECATION")
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, ctx.packageName)
        }

    /** Layar Setelan aplikasi default (untuk kembali ke Pesan bawaan). */
    fun defaultAppsSettings(): Intent = Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)

    /**
     * Ambil kode OTP (4-8 digit) dari isi SMS. Utamakan angka di dekat kata kunci kode/OTP/verifikasi.
     */
    fun extractOtp(body: String): String? {
        val key = Regex("(?i)(otp|kode|code|verif|token|pin|sandi|password|passcode|一次)")
        val nums = Regex("(?<![\\d])(\\d{4,8})(?![\\d])").findAll(body).map { it.groupValues[1] to it.range.first }.toList()
        if (nums.isEmpty()) return null
        val k = key.find(body) ?: return if (nums.size == 1) nums[0].first else null
        return nums.minByOrNull { kotlin.math.abs(it.second - k.range.first) }?.first
    }

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "SAO Pesan · SMS masuk", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "SMS masuk & kode OTP"
                    enableVibration(true)
                },
            )
        }
    }

    /** Simpan SMS masuk ke kotak masuk sistem. Hanya aplikasi default yang boleh menulis. */
    fun storeIncoming(ctx: Context, address: String, body: String, sentAt: Long, sub: Int, serviceCenter: String?): Uri? {
        val v = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.DATE_SENT, sentAt)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            if (serviceCenter != null) put(Telephony.Sms.SERVICE_CENTER, serviceCenter)
        }
        val withSub = ContentValues(v).apply { if (sub >= 0) put(SUB_COL, sub) }
        return runCatching { ctx.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, withSub) }.getOrNull()
            ?: runCatching { ctx.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, v) }.getOrNull()
    }

    /** Simpan SMS terkirim (aplikasi default wajib mencatat sendiri). */
    fun storeSent(ctx: Context, address: String, body: String, sub: Int): Uri? {
        val v = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
        }
        val withSub = ContentValues(v).apply { if (sub >= 0) put(SUB_COL, sub) }
        return runCatching { ctx.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, withSub) }.getOrNull()
            ?: runCatching { ctx.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, v) }.getOrNull()
    }

    /** Tandai semua pesan di percakapan sudah dibaca (hanya saat default). */
    fun markThreadRead(ctx: Context, thread: Long) {
        if (thread < 0 || !isDefault(ctx)) return
        runCatching {
            val v = ContentValues().apply { put(Telephony.Sms.READ, 1); put(Telephony.Sms.SEEN, 1) }
            ctx.contentResolver.update(Telephony.Sms.CONTENT_URI, v, "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0", arrayOf(thread.toString()))
        }
        runCatching { NotificationManagerCompat.from(ctx).cancel(thread.toInt()) }
    }

    /** Kirim SMS; bila SAO Pesan default, catat ke kotak Terkirim lalu tandai gagal bila error. */
    fun send(ctx: Context, sm: SmsManager, to: String, text: String, sub: Int) {
        val record = if (isDefault(ctx)) storeSent(ctx, to, text, sub) else null
        val sentPi = record?.let {
            PendingIntent.getBroadcast(
                ctx, (System.nanoTime() and 0xffffff).toInt(),
                Intent(ctx, SmsStatusReceiver::class.java).setData(it),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val parts = sm.divideMessage(text)
        if (parts.size > 1) {
            sm.sendMultipartTextMessage(to, null, parts, sentPi?.let { p -> ArrayList(parts.map { p }) }, null)
        } else {
            sm.sendTextMessage(to, null, text, sentPi, null)
        }
    }

    /** Notifikasi SMS masuk; OTP ditonjolkan dengan tombol SALIN KODE. */
    fun notifyIncoming(ctx: Context, address: String, body: String, thread: Long) {
        ensureChannel(ctx)
        val name = contactName(ctx, address) ?: address
        val otp = extractOtp(body)
        val open = PendingIntent.getActivity(
            ctx, thread.toInt(),
            Intent(ctx, SaoMessagesActivity::class.java).setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("smsto:" + Uri.encode(address))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (otp != null) "Kode $otp · $name" else name)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
        if (otp != null) {
            val copy = PendingIntent.getBroadcast(
                ctx, thread.toInt() + 1,
                Intent(ctx, OtpCopyReceiver::class.java).putExtra(OtpCopyReceiver.EXTRA_CODE, otp).putExtra(OtpCopyReceiver.EXTRA_ID, thread.toInt()),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            b.addAction(0, "SALIN KODE $otp", copy)
        }
        runCatching { NotificationManagerCompat.from(ctx).notify(thread.toInt(), b.build()) }
    }

    fun threadOf(ctx: Context, uri: Uri?): Long = uri?.let {
        runCatching {
            ctx.contentResolver.query(it, arrayOf(Telephony.Sms.THREAD_ID), null, null, null)?.use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
        }.getOrNull()
    } ?: -1L
}

/** SMS masuk (hanya dikirim sistem ke aplikasi SMS default). Simpan + notifikasi. */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }.getOrNull()?.filterNotNull().orEmpty()
        if (parts.isEmpty()) return
        val sub = intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX", intent.getIntExtra("subscription", -1))
        val pending = goAsync()
        Thread {
            try {
                // Gabungkan SMS panjang (multipart) per pengirim
                parts.groupBy { it.displayOriginatingAddress ?: it.originatingAddress ?: "" }.forEach { (addr, msgs) ->
                    val body = msgs.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
                    // Nomor yang diblokir di daftar blokir HP: tidak disimpan & tanpa notifikasi (sama seperti Pesan Xiaomi)
                    if (SmsSpam.isBlocked(ctx, addr)) return@forEach
                    val uri = SaoSmsDefault.storeIncoming(ctx, addr, body, msgs.first().timestampMillis, sub, msgs.first().serviceCenterAddress)
                    // Spam tetap disimpan (masuk folder Spam) tapi tanpa notifikasi
                    if (SmsSpam.isSpam(ctx, addr, body)) return@forEach
                    val thread = SaoSmsDefault.threadOf(ctx, uri)
                    SaoSmsDefault.notifyIncoming(ctx, addr, body, if (thread >= 0) thread else addr.hashCode().toLong() and 0xffffL)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/**
 * MMS masuk (WAP push). SAO Pesan belum bisa mengunduh MMS: beri tahu pengguna agar
 * membukanya dengan aplikasi Pesan bawaan (atau kembalikan default sementara).
 */
class MmsWapPushReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(SaoSmsDefault.CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(SaoSmsDefault.CHANNEL, "SAO Pesan · SMS masuk", NotificationManager.IMPORTANCE_HIGH))
            }
            val n = NotificationCompat.Builder(ctx, SaoSmsDefault.CHANNEL)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("MMS masuk")
                .setContentText("SAO Pesan belum mendukung MMS. Buka dengan aplikasi Pesan bawaan.")
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(ctx, 7001, SaoSmsDefault.defaultAppsSettings(), PendingIntent.FLAG_IMMUTABLE))
                .build()
            NotificationManagerCompat.from(ctx).notify(7001, n)
        }
    }
}

/** Status kirim: tandai pesan di kotak Terkirim sebagai gagal bila operator menolak. */
class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val uri = intent.data ?: return
        if (resultCode != android.app.Activity.RESULT_OK) {
            runCatching {
                ctx.contentResolver.update(uri, ContentValues().apply { put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_FAILED) }, null, null)
            }
            Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("SMS gagal terkirim."), Toast.LENGTH_SHORT).show()
        }
    }
}

/** Tombol SALIN KODE di notifikasi. */
class OtpCopyReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val code = intent.getStringExtra(EXTRA_CODE) ?: return
        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("OTP", code))
        Toast.makeText(ctx, com.aincrad.launcher.ui.i18n.tr("Kode $code disalin"), Toast.LENGTH_SHORT).show()
        val id = intent.getIntExtra(EXTRA_ID, -1)
        if (id >= 0) runCatching { NotificationManagerCompat.from(ctx).cancel(id) }
    }

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_ID = "id"
    }
}

/** Balas cepat dari layar panggilan masuk ("Respond via message") — wajib untuk aplikasi SMS default. */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching {
            val text = intent?.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
            val to = intent?.data?.schemeSpecificPart?.substringBefore('?')?.let { Uri.decode(it) }
            if (text != null && !to.isNullOrBlank()) {
                val sm = if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
                to.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { SaoSmsDefault.send(this, sm, it, text, -1) }
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
