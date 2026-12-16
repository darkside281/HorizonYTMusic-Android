package com.horizon.ytmusic.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import androidx.palette.graphics.Palette
import com.horizon.ytmusic.HorizonApp
import com.horizon.ytmusic.MainActivity
import com.horizon.ytmusic.R
import com.horizon.ytmusic.data.PlaybackInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

class HorizonPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var notificationManager: NotificationManager

    private var wakeLock: PowerManager.WakeLock? = null
    private var lastArtworkUrl: String = ""
    private var currentArtworkBitmap: Bitmap? = null
    private var isForegroundStarted = false
    private var idleStopJob: kotlinx.coroutines.Job? = null

    private val controller: PlaybackController
        get() = HorizonApp.instance.playbackController

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                controller.pause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)

        createNotificationChannel()
        initMediaSession()

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HorizonYTMusic::AudioWakeLock").apply {
            setReferenceCounted(false)
        }

        serviceScope.launch {
            controller.playbackInfo.collectLatest { info ->
                onPlaybackInfoChanged(info)
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun initMediaSession() {
        mediaSession = MediaSessionCompat(this, "HorizonYTMusicSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    this@HorizonPlaybackService.controller.play()
                }

                override fun onPause() {
                    this@HorizonPlaybackService.controller.pause()
                }

                override fun onSkipToNext() {
                    this@HorizonPlaybackService.controller.next()
                }

                override fun onSkipToPrevious() {
                    this@HorizonPlaybackService.controller.previous()
                }

                override fun onSeekTo(pos: Long) {
                    this@HorizonPlaybackService.controller.seekTo(pos / 1000.0)
                }

                override fun onStop() {
                    this@HorizonPlaybackService.controller.pause()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    isForegroundStarted = false
                }
            })
            isActive = true
        }
    }

    private fun onPlaybackInfoChanged(info: PlaybackInfo) {
        // Chromium WebView manages Android AudioFocus internally; requesting AUDIOFOCUS_GAIN
        // here would steal focus from WebView and cause immediate auto-pause.
        if (info.isPlaying) {
            idleStopJob?.cancel()
            idleStopJob = null
            acquireWakeLock()
        } else {
            releaseWakeLock()
            // If paused/idle for 60 seconds, stop foreground service so Android Doze can sleep
            if (idleStopJob == null || idleStopJob?.isActive != true) {
                idleStopJob = serviceScope.launch {
                    kotlinx.coroutines.delay(60_000L)
                    if (!controller.playbackInfo.value.isPlaying) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        isForegroundStarted = false
                        stopSelf()
                    }
                }
            }
        }

        if (info.artworkUrl.isNotBlank() && info.artworkUrl != lastArtworkUrl) {
            lastArtworkUrl = info.artworkUrl
            serviceScope.launch {
                val bmp = loadBitmap(info.artworkUrl)
                currentArtworkBitmap = bmp
                if (bmp != null) {
                    extractDominantColor(bmp)
                }
                updateMediaSessionAndNotification(controller.playbackInfo.value)
            }
        }

        updateMediaSessionAndNotification(info)
    }

    private fun extractDominantColor(bitmap: Bitmap) {
        Palette.from(bitmap).generate { palette ->
            val swatch = palette?.vibrantSwatch
                ?: palette?.lightVibrantSwatch
                ?: palette?.dominantSwatch
            if (swatch != null) {
                val rgb = swatch.rgb
                val r = (rgb shr 16) and 0xFF
                val g = (rgb shr 8) and 0xFF
                val b = rgb and 0xFF
                controller.updateAlbumColor(Triple(r, g, b))
            }
        }
    }

    private suspend fun loadBitmap(urlStr: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            URL(urlStr).openStream().use { BitmapFactory.decodeStream(it) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun updateMediaSessionAndNotification(info: PlaybackInfo) {
        val state = if (info.isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else if (info.title.isNotBlank()) {
            PlaybackStateCompat.STATE_PAUSED
        } else {
            PlaybackStateCompat.STATE_NONE
        }

        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, (info.positionSec * 1000).toLong(), if (info.isPlaying) 1.0f else 0.0f)
                .build()
        )

        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, info.title.ifBlank { "Horizon YT Music" })
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, info.cleanArtist.ifBlank { "Ready to play" })
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, info.album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, (info.durationSec * 1000).toLong())

        currentArtworkBitmap?.let { bmp ->
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, bmp)
        }
        mediaSession.setMetadata(metaBuilder.build())

        val notification = buildNotification(info)
        if (!isForegroundStarted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundStarted = true
        } else {
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(info: PlaybackInfo): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevIntent = MediaButtonReceiver.buildMediaButtonPendingIntent(
            this,
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS,
        )
        val playPauseIntent = MediaButtonReceiver.buildMediaButtonPendingIntent(
            this,
            PlaybackStateCompat.ACTION_PLAY_PAUSE,
        )
        val nextIntent = MediaButtonReceiver.buildMediaButtonPendingIntent(
            this,
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT,
        )

        val playPauseIcon = if (info.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (info.isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_horizon)
            .setContentTitle(info.title.ifBlank { "Horizon YT Music" })
            .setContentText(info.cleanArtist.ifBlank { "Tap to open player" })
            .setSubText(info.album.ifBlank { null })
            .setLargeIcon(currentArtworkBitmap)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(info.isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(playPauseIcon, playPauseLabel, playPauseIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        if (!isForegroundStarted) {
            updateMediaSessionAndNotification(controller.playbackInfo.value)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60 * 60 * 1000L) // 1 hour safety timeout, refreshed on playback updates
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        releaseWakeLock()
        try {
            unregisterReceiver(noisyReceiver)
        } catch (_: Throwable) {
        }
        mediaSession.isActive = false
        mediaSession.release()
    }

    companion object {
        private const val CHANNEL_ID = "horizon_media_playback"
        private const val NOTIFICATION_ID = 28101

        fun start(context: Context) {
            val intent = Intent(context, HorizonPlaybackService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, HorizonPlaybackService::class.java))
        }
    }
}
