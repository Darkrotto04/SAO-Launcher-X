package com.aincrad.launcher.apps

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.LruCache
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.aincrad.launcher.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class Track(val uri: Uri, val title: String, val artist: String, val album: String, val duration: Long, val folder: String = "", val added: Long = 0L)

data class MusicState(
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val playing: Boolean = false,
    val position: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
    val buffering: Boolean = false,
    val error: String? = null,
) {
    val current: Track? get() = queue.getOrNull(index)
}

/** Ambil lagu dari MediaStore. */
fun loadTracks(ctx: Context): List<Track> {
    val out = ArrayList<Track>()
    val proj = arrayOf(
        MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.DATE_ADDED,
    )
    runCatching {
        ctx.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj,
            "${MediaStore.Audio.Media.DURATION} > 15000", null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                out += Track(
                    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0)),
                    c.getString(1) ?: "Tanpa judul",
                    c.getString(2)?.takeIf { it != "<unknown>" } ?: "Artis tidak dikenal",
                    c.getString(3) ?: "",
                    c.getLong(4),
                    // Nama folder induk (mis. "WhatsApp Audio", "Music", "Download")
                    c.getString(5)?.substringBeforeLast('/')?.substringAfterLast('/').orEmpty(),
                    c.getLong(6),
                )
            }
        }
    }
    return out
}

private val artCache = LruCache<String, Bitmap>(64)

/** Sampul album (null bila tidak ada). Panggil dari thread IO. */
fun loadArt(ctx: Context, uri: Uri, px: Int = 256): Bitmap? {
    artCache.get(uri.toString())?.let { return it }
    val bmp = runCatching {
        if (uri.scheme == "http" || uri.scheme == "https") {
            // Lagu/radio online: unduh sampul dari URL
            val url = onlineArt[uri.toString()] ?: return null
            java.net.URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it) }
        } else if (Build.VERSION.SDK_INT >= 29) {
            ctx.contentResolver.loadThumbnail(uri, Size(px, px), null)
        } else {
            val r = android.media.MediaMetadataRetriever()
            r.setDataSource(ctx, uri)
            val bytes = r.embeddedPicture
            r.release()
            bytes?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
        }
    }.getOrNull()
    if (bmp != null) artCache.put(uri.toString(), bmp)
    return bmp
}

/** Pengendali musik yang dipakai Activity; pemutaran ada di [SaoMusicService]. */
object SaoMusic {
    internal val mutable = MutableStateFlow(MusicState())
    val state: StateFlow<MusicState> = mutable.asStateFlow()
    internal var service: SaoMusicService? = null

    fun play(ctx: Context, queue: List<Track>, index: Int) {
        mutable.update { it.copy(queue = queue, index = index, position = 0) }
        send(ctx, SaoMusicService.ACTION_PLAY)
    }

    fun toggle(ctx: Context) = send(ctx, SaoMusicService.ACTION_TOGGLE)
    fun next(ctx: Context) = send(ctx, SaoMusicService.ACTION_NEXT)
    fun prev(ctx: Context) = send(ctx, SaoMusicService.ACTION_PREV)
    fun seek(ms: Long) { service?.seekTo(ms) }
    fun toggleShuffle() = mutable.update { it.copy(shuffle = !it.shuffle) }
    fun toggleRepeat() = mutable.update { it.copy(repeat = !it.repeat) }

    private fun send(ctx: Context, action: String) {
        if (state.value.current == null) return
        ContextCompat.startForegroundService(ctx, Intent(ctx, SaoMusicService::class.java).setAction(action))
    }
}

/** Service pemutar: MediaPlayer + notifikasi + kontrol layar kunci. */
class SaoMusicService : Service() {

    companion object {
        const val ACTION_PLAY = "sao.music.PLAY"
        const val ACTION_TOGGLE = "sao.music.TOGGLE"
        const val ACTION_NEXT = "sao.music.NEXT"
        const val ACTION_PREV = "sao.music.PREV"
        const val ACTION_STOP = "sao.music.STOP"
        private const val CHANNEL = "sao_music"
        private const val NOTIF_ID = 4201
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var exo: androidx.media3.exoplayer.ExoPlayer
    private var prepared = false
    private var ticker: Job? = null
    private lateinit var session: MediaSessionCompat
    private lateinit var audio: AudioManager
    private var focus: AudioFocusRequest? = null
    private var failures = 0

    override fun onBind(intent: Intent?): IBinder? = null

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        SaoMusic.service = this
        audio = getSystemService(AudioManager::class.java)
        // ExoPlayer: ikuti redirect https↔http (Audius / radio), dukung HLS, fokus audio otomatis
        val http = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("SAOLauncherX/1.0")
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        exo = androidx.media3.exoplayer.ExoPlayer.Builder(this)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK)
            .build()
        exo.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                SaoMusic.mutable.update { it.copy(buffering = state == androidx.media3.common.Player.STATE_BUFFERING) }
                if (state == androidx.media3.common.Player.STATE_READY) failures = 0
                if (state == androidx.media3.common.Player.STATE_ENDED) {
                    if (SaoMusic.state.value.repeat) { exo.seekTo(0); exo.play() } else step(1)
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                SaoMusic.mutable.update { it.copy(playing = isPlaying || (exo.playWhenReady && exo.playbackState == androidx.media3.common.Player.STATE_BUFFERING)) }
                updateSession(); goForeground()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                SaoMusic.mutable.update { it.copy(error = "Gagal memutar: ${error.errorCodeName}") }
                if (++failures < SaoMusic.state.value.queue.size.coerceAtMost(5)) step(1) else stopAll()
            }
        })
        session = MediaSessionCompat(this, "SaoMusic").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSkipToNext() = step(1)
                override fun onSkipToPrevious() = step(-1)
                override fun onSeekTo(pos: Long) = seekTo(pos)
                override fun onStop() = stopAll()
            })
            isActive = true
        }
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "SAO Musik", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Wajib segera masuk foreground setelah startForegroundService.
        goForeground()
        when (intent?.action) {
            ACTION_PLAY -> startCurrent()
            ACTION_TOGGLE -> if (exo.playWhenReady) pause() else resume()
            ACTION_NEXT -> step(1)
            ACTION_PREV -> step(-1)
            ACTION_STOP -> stopAll()
        }
        return START_NOT_STICKY
    }

    private fun startCurrent() {
        val track = SaoMusic.state.value.current ?: return
        SaoMusic.mutable.update { it.copy(position = 0, error = null, buffering = true) }
        exo.setMediaItem(androidx.media3.common.MediaItem.fromUri(track.uri))
        exo.prepare()
        prepared = true
        exo.playWhenReady = true
        startTicker()
        updateSession()
        LyricsOverlay.sync(this)
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                val pos = exo.currentPosition
                val dur = exo.duration
                SaoMusic.mutable.update { s ->
                    // Durasi asli dari stream bila metadata awal kosong
                    val fixed = if (dur > 0 && s.current != null && s.current!!.duration <= 0 && !exo.isCurrentMediaItemLive) {
                        s.copy(queue = s.queue.toMutableList().also { q -> q[s.index] = q[s.index].copy(duration = dur) })
                    } else s
                    fixed.copy(position = pos)
                }
                delay(500)
            }
        }
    }

    private fun resume() {
        if (!prepared) { startCurrent(); return }
        exo.playWhenReady = true
        SaoMusic.mutable.update { it.copy(playing = true) }
        startTicker()
        updateSession()
        goForeground()
    }

    private fun pause() {
        exo.playWhenReady = false
        ticker?.cancel()
        SaoMusic.mutable.update { it.copy(playing = false) }
        updateSession()
        goForeground()
    }

    private fun step(delta: Int) {
        val s = SaoMusic.state.value
        if (s.queue.isEmpty()) return
        val next = if (s.shuffle && s.queue.size > 1) {
            var r: Int
            do { r = s.queue.indices.random() } while (r == s.index)
            r
        } else {
            (s.index + delta).mod(s.queue.size)
        }
        SaoMusic.mutable.update { it.copy(index = next) }
        startCurrent()
    }

    fun seekTo(ms: Long) {
        exo.seekTo(ms)
        SaoMusic.mutable.update { it.copy(position = ms) }
        updateSession()
    }

    private fun stopAll() {
        ticker?.cancel()
        exo.stop()
        prepared = false
        // Musik dihentikan: kosongkan lagu aktif agar pulau musik ikut hilang.
        SaoMusic.mutable.update { it.copy(playing = false, buffering = false, index = -1, position = 0) }
        LyricsOverlay.hide(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateSession() {
        val s = SaoMusic.state.value
        val t = s.current ?: return
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, t.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, t.artist)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, t.duration)
                .build(),
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_SEEK_TO,
                )
                .setState(if (s.playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED, s.position, 1f)
                .build(),
        )
    }

    private fun pending(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, SaoMusicService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildNotification(): Notification {
        val s = SaoMusic.state.value
        val t = s.current
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, SaoMusicActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(t?.title ?: "SAO Musik")
            .setContentText(t?.artist.orEmpty())
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(s.playing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Sebelumnya", pending(ACTION_PREV, 1))
            .addAction(
                if (s.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (s.playing) "Jeda" else "Putar", pending(ACTION_TOGGLE, 2),
            )
            .addAction(android.R.drawable.ic_media_next, "Berikutnya", pending(ACTION_NEXT, 3))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", pending(ACTION_STOP, 4))
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun goForeground() {
        val n = buildNotification()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, NOTIF_ID, n, type) }
    }

    /** Aplikasi musik ditutup dari Recent Apps: hentikan musik & pulau musik. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        stopAll()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        SaoMusic.service = null
        ticker?.cancel()
        scope.cancel()
        exo.release()
        session.release()
        SaoMusic.mutable.update { it.copy(playing = false, index = -1, position = 0) }
        super.onDestroy()
    }
}
