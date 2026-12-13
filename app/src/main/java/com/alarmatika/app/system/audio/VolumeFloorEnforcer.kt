package com.alarmatika.app.system.audio

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.ceil

/**
 * Mengunci batas minimum volume [AudioManager.STREAM_ALARM] selama alarm berbunyi
 * dan memulihkan volume asli pengguna segera setelah alarm berhenti.
 */
class VolumeFloorEnforcer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val audioManager: AudioManager
        get() = context.getSystemService(AudioManager::class.java)

    private var savedOriginalVolume: Int? = null
    private var activeFloorIndex: Int = 1
    private var volumeObserver: ContentObserver? = null
    private var guardJob: Job? = null

    /**
     * Mengaktifkan penguncian volume floor dan mengembalikan volume awal yang tersimpan
     * agar dapat dipersistenkan pada sesi Room.
     */
    fun start(
        scope: CoroutineScope,
        floorPercent: Int,
        previouslySavedOriginalVolume: Int? = null
    ): Int {
        stopObserverOnly()

        val manager = audioManager
        val maxVol = manager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
        val currentVol = manager.getStreamVolume(AudioManager.STREAM_ALARM)

        val original = previouslySavedOriginalVolume
            ?.coerceIn(0, maxVol)
            ?: savedOriginalVolume
            ?: currentVol
        savedOriginalVolume = original

        val floorIndex = computeFloorIndex(maxVol, floorPercent)
        activeFloorIndex = floorIndex

        enforceNow()

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enforceNow()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                observer
            )
            volumeObserver = observer
        }

        guardJob = scope.launch {
            while (isActive) {
                enforceNow()
                delay(GUARD_POLL_MS)
            }
        }

        return original
    }

    fun enforceNow() {
        val manager = audioManager
        val current = manager.getStreamVolume(AudioManager.STREAM_ALARM)
        if (current < activeFloorIndex) {
            runCatching {
                manager.setStreamVolume(AudioManager.STREAM_ALARM, activeFloorIndex, 0)
            }
        }
    }

    fun stopAndRestore() {
        stopObserverOnly()
        val original = savedOriginalVolume
        savedOriginalVolume = null
        if (original != null) {
            runCatching {
                val manager = audioManager
                val maxVol = manager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
                manager.setStreamVolume(
                    AudioManager.STREAM_ALARM,
                    original.coerceIn(0, maxVol),
                    0
                )
            }
        }
    }

    private fun stopObserverOnly() {
        guardJob?.cancel()
        guardJob = null
        volumeObserver?.let { obs ->
            runCatching { context.contentResolver.unregisterContentObserver(obs) }
        }
        volumeObserver = null
    }

    companion object {
        private const val GUARD_POLL_MS = 400L

        fun computeFloorIndex(maxVolume: Int, floorPercent: Int): Int {
            val safeMax = maxVolume.coerceAtLeast(1)
            val safePercent = floorPercent.coerceIn(1, 100)
            return ceil(safeMax * (safePercent / 100.0)).toInt().coerceIn(1, safeMax)
        }
    }
}
