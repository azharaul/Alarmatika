package com.alarmatika.app.ui.editor

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper

/**
 * Pemutar pratinjau singkat nada dering lokal pada layar Editor Alarm.
 * Berhenti otomatis setelah [PREVIEW_DURATION_MS] atau ketika [stop] dipanggil.
 */
class RingtonePreviewPlayer(
    private val context: Context
) {
    private var mediaPlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null

    fun playPreview(uriString: String?, onStopped: () -> Unit) {
        stop()

        val resolvedUri = resolveAlarmUri(uriString) ?: run {
            onStopped()
            return
        }

        val player = MediaPlayer()
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.setDataSource(context, resolvedUri)
            player.isLooping = false
            player.setOnCompletionListener {
                stop()
                onStopped()
            }
            player.setOnErrorListener { _, _, _ ->
                stop()
                onStopped()
                true
            }
            player.prepare()
            player.start()
            mediaPlayer = player

            val runnable = Runnable {
                stop()
                onStopped()
            }
            autoStopRunnable = runnable
            mainHandler.postDelayed(runnable, PREVIEW_DURATION_MS)
        } catch (_: Exception) {
            runCatching { player.release() }
            mediaPlayer = null
            onStopped()
        }
    }

    fun stop() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }

    private fun resolveAlarmUri(uriString: String?): Uri? {
        if (!uriString.isNullOrBlank()) {
            return Uri.parse(uriString)
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    companion object {
        private const val PREVIEW_DURATION_MS = 3_500L

        fun resolveDisplayTitle(context: Context, uriString: String?): String {
            if (uriString.isNullOrBlank()) return "Nada Alarm Bawaan Sistem"
            return runCatching {
                val uri = Uri.parse(uriString)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                ringtone?.getTitle(context)?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment
                    ?: "Nada Lokal Terpilih"
            }.getOrDefault("Nada Lokal Terpilih")
        }
    }
}
