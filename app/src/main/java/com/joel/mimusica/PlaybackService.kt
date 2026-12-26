package com.joel.mimusica

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Servicio que mantiene la música sonando con la pantalla apagada o fuera de la app,
 * y muestra los controles en la notificación y la pantalla de bloqueo.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    // ---------- Cuenta lo que escuchas, también con la pantalla apagada ----------
    private val handler = Handler(Looper.getMainLooper())
    private var lastTick = 0L
    private var heardMs = 0L
    private var counted = false
    private var countingId: Long? = null
    private var ticks = 0
    private val counter = object : Runnable {
        override fun run() {
            val player = session?.player ?: return
            val now = SystemClock.elapsedRealtime()
            val id = player.currentMediaItem?.mediaId?.toLongOrNull()
            if (id != countingId) { countingId = id; heardMs = 0; counted = false }
            if (player.isPlaying && id != null) {
                val d = if (lastTick == 0L) 0L else (now - lastTick).coerceIn(0L, 60_000L)
                lastTick = now
                heardMs += d
                val dur = player.duration.takeIf { it > 0 } ?: 60_000L
                val play = !counted && heardMs >= minOf(30_000L, dur / 2)
                if (play) counted = true
                Stats.add(this@PlaybackService, id, if (play) 1 else 0, d)
                if (++ticks % 15 == 0) Stats.save(this@PlaybackService)
                handler.postDelayed(this, 1000)
            } else {
                lastTick = 0L
                Stats.save(this@PlaybackService)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pausa al desconectar audífonos
            .build()

        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                handler.removeCallbacks(counter)
                handler.post(counter)
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                // La misma canción repetida cuenta otra vez.
                if (reason == androidx.media3.common.Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) { heardMs = 0; counted = false }
            }
        })

        // Ecualizador: se conecta al sonido del reproductor.
        val savedPreset = Store(this).eqPreset
        AudioFx.attach(player.audioSessionId, savedPreset)
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioFx.attach(audioSessionId, Store(this@PlaybackService).eqPreset)
            }
        })

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(counter)
        Stats.save(this)
        AudioFx.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
