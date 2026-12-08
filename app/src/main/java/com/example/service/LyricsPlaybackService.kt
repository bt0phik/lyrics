package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.LyricPulseApp
import com.example.MainActivity
import com.example.R
import com.example.widget.LyricsAppWidgetProvider

class LyricsPlaybackService : Service() {

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.service.START_OR_UPDATE"
        const val ACTION_UPDATE_NOTIFICATION = "com.example.service.UPDATE_NOTIFICATION"
        const val ACTION_STOP = "com.example.service.STOP"
        private const val CHANNEL_ID = "lyric_playback_channel"
        private const val NOTIFICATION_ID = 4041
    }

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val controller = (application as LyricPulseApp).playbackController
        mediaSession = MediaSession(this, "LyricPulseSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    controller.togglePlayPause()
                }

                override fun onPause() {
                    controller.pause()
                }

                override fun onSkipToNext() {
                    controller.stepLine(1)
                }

                override fun onSkipToPrevious() {
                    controller.stepLine(-1)
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val controller = (application as LyricPulseApp).playbackController
        val snap = controller.state.value
        val track = snap.track

        val title = track?.title ?: "LyricPulse"
        val artist = track?.artist ?: "Готов к синхронизации"
        val activeLyric = snap.lyrics?.lines?.getOrNull(snap.activeLineIndex)?.text
            ?: "Нажмите Play для запуска текста"

        mediaSession?.let { session ->
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, snap.durationMs)
                .build()
            session.setMetadata(metadata)

            val stateCode = if (snap.isPlaying) {
                PlaybackState.STATE_PLAYING
            } else {
                PlaybackState.STATE_PAUSED
            }
            val pbState = PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(stateCode, snap.positionMs, 1f)
                .build()
            session.setPlaybackState(pbState)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(this, LyricsAppWidgetProvider::class.java).apply {
                action = LyricsAppWidgetProvider.ACTION_PLAY_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = PendingIntent.getBroadcast(
            this,
            102,
            Intent(this, LyricsAppWidgetProvider::class.java).apply {
                action = LyricsAppWidgetProvider.ACTION_PREV_LINE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = PendingIntent.getBroadcast(
            this,
            103,
            Intent(this, LyricsAppWidgetProvider::class.java).apply {
                action = LyricsAppWidgetProvider.ACTION_NEXT_LINE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIcon = if (snap.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        val playPauseLabel = if (snap.isPlaying) "Пауза" else "Играть"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_music_note)
            .setContentTitle("$title — $artist")
            .setContentText(activeLyric)
            .setLargeIcon(controller.getCurrentAlbumBitmap())
            .setContentIntent(openAppIntent)
            .setOngoing(snap.isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_widget_prev, "Назад", prevIntent)
            .addAction(playPauseIcon, playPauseLabel, playPauseIntent)
            .addAction(R.drawable.ic_widget_next, "Вперёд", nextIntent)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$artist\n♪ $activeLyric")
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
