package com.aincrad.launcher.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import java.util.Collections
import java.util.EnumMap

/**
 * Wrapper SoundPool low-latency untuk 4 SFX Cardinal System.
 * Semua sampel dimuat sekali saat aplikasi dibuat, jadi play() tanpa jeda decode.
 */
class SoundManager(context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val soundIds = EnumMap<SaoSfx, Int>(SaoSfx::class.java)
    private val loadedIds: MutableSet<Int> = Collections.synchronizedSet(HashSet())
    private val lastPlayedAt = EnumMap<SaoSfx, Long>(SaoSfx::class.java)

    /** Volume master 0f..1f, dikalikan dengan [SaoSfx.defaultVolume]. */
    @Volatile
    var masterVolume: Float = 0.8f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var isMuted: Boolean = false

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedIds += sampleId
        }
        val appContext = context.applicationContext
        SaoSfx.entries.forEach { sfx ->
            soundIds[sfx] = soundPool.load(appContext, sfx.resId, 1)
        }
    }

    fun play(sfx: SaoSfx) {
        if (isMuted || masterVolume <= 0f) return
        val id = soundIds[sfx] ?: return
        if (id !in loadedIds) return

        // Cegah suara menumpuk bila event yang sama terpicu beruntun.
        val now = SystemClock.uptimeMillis()
        synchronized(lastPlayedAt) {
            val last = lastPlayedAt[sfx] ?: 0L
            if (now - last < MIN_INTERVAL_MS) return
            lastPlayedAt[sfx] = now
        }

        val volume = (sfx.defaultVolume * masterVolume).coerceIn(0f, 1f)
        val priority = if (sfx == SaoSfx.ALERT) 2 else 1
        soundPool.play(id, volume, volume, priority, 0, 1f)
    }

    fun pauseAll() = soundPool.autoPause()

    fun resumeAll() = soundPool.autoResume()

    fun release() {
        loadedIds.clear()
        soundPool.release()
    }

    private companion object {
        const val MAX_STREAMS = 6
        const val MIN_INTERVAL_MS = 40L
    }
}
