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

data class Track(val uri: Uri, val title: String, val artist: String, val album: String, val duration: Long)

data class MusicState(
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val playing: Boolean = false,
    val position: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
) {
    val current: Track? get() = queue.getOrNull(index)
}

/** Ambil lagu dari MediaStore. */
fun loadTracks(ctx: Context): List<Track> {
    val out = ArrayList<Track>()
    val proj = arrayOf(
        MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION,
    )
    runCatching {
        ctx.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 20000", null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                out += Track(
                    ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0)),
                    c.getString(1) ?: "Tanpa judul",
                    c.getString(2)?.takeIf { it != "<unknown>" } ?: "Artis tidak dikenal",
                    c.getString(3) ?: "",
                    c.getLong(4),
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
    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private lateinit var session: MediaSessionCompat
    private lateinit var audio: AudioManager
    private var focus: AudioFocusRequest? = null
    private var failures = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        SaoMusic.service = this
        audio = getSystemService(AudioManager::class.java)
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
            ACTION_TOGGLE -> if (player?.isPlaying == true) pause() else resume()
            ACTION_NEXT -> step(1)
            ACTION_PREV -> step(-1)
            ACTION_STOP -> stopAll()
        }
        return START_NOT_STICKY
    }

    private fun startCurrent() {
        val track = SaoMusic.state.value.current ?: return
        player?.release()
        player = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            runCatching { setDataSource(this@SaoMusicService, track.uri) }.onFailure {
                if (++failures < SaoMusic.state.value.queue.size.coerceAtMost(5)) step(1) else stopAll()
                return
            }
            setOnPreparedListener { failures = 0; resume() }
            setOnCompletionListener {
                if (SaoMusic.state.value.repeat) { seekTo(0); start() } else step(1)
            }
            setOnErrorListener { _, _, _ -> step(1); true }
            prepareAsync()
        }
        SaoMusic.mutable.update { it.copy(position = 0) }
        updateSession()
    }

    private fun requestFocus(): Boolean {
        if (Build.VERSION.SDK_INT < 26) return true
        val req = focus ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
                }
            }.build().also { focus = it }
        return audio.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun resume() {
        val p = player ?: run { startCurrent(); return }
        if (!requestFocus()) return
        runCatching { p.start() }
        SaoMusic.mutable.update { it.copy(playing = true) }
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                runCatching { player?.currentPosition?.toLong() }.getOrNull()?.let { pos -> SaoMusic.mutable.update { it.copy(position = pos) } }
                delay(500)
            }
        }
        updateSession()
        goForeground()
    }

    private fun pause() {
        runCatching { player?.pause() }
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
        runCatching { player?.seekTo(ms.toInt()) }
        SaoMusic.mutable.update { it.copy(position = ms) }
        updateSession()
    }

    private fun stopAll() {
        ticker?.cancel()
        player?.release()
        player = null
        SaoMusic.mutable.update { it.copy(playing = false) }
        if (Build.VERSION.SDK_INT >= 26) focus?.let { audio.abandonAudioFocusRequest(it) }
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

    override fun onDestroy() {
        SaoMusic.service = null
        ticker?.cancel()
        scope.cancel()
        player?.release()
        player = null
        session.release()
        SaoMusic.mutable.update { it.copy(playing = false) }
        super.onDestroy()
    }
}
