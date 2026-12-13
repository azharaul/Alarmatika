package com.alarmatika.app.system.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Mengatur kenaikan volume bertahap (fade-in) selama 30 detik agar bangun lebih nyaman
 * namun tetap memuncak ke volume penuh.
 */
class AudioFadeController @Inject constructor() {

    private var fadeJob: Job? = null

    fun startFadeIn(
        scope: CoroutineScope,
        durationMs: Long = DEFAULT_FADE_DURATION_MS,
        stepIntervalMs: Long = DEFAULT_STEP_INTERVAL_MS,
        onGainUpdated: (Float) -> Unit
    ): Job {
        stop()
        val job = scope.launch {
            var elapsed = 0L
            onGainUpdated(computeGain(0L, durationMs))
            while (isActive && elapsed < durationMs) {
                delay(stepIntervalMs)
                elapsed = (elapsed + stepIntervalMs).coerceAtMost(durationMs)
                onGainUpdated(computeGain(elapsed, durationMs))
            }
        }
        fadeJob = job
        return job
    }

    fun stop() {
        fadeJob?.cancel()
        fadeJob = null
    }

    companion object {
        const val DEFAULT_FADE_DURATION_MS = 30_000L
        const val DEFAULT_STEP_INTERVAL_MS = 500L
        const val MIN_GAIN = 0.08f
        const val MAX_GAIN = 1.0f

        fun computeGain(
            elapsedMs: Long,
            durationMs: Long = DEFAULT_FADE_DURATION_MS
        ): Float {
            if (durationMs <= 0L) return MAX_GAIN
            val fraction = (elapsedMs.coerceIn(0L, durationMs).toFloat() / durationMs.toFloat())
            // Kurva kuadratik lembut agar transisi awal halus lalu naik mantap
            val curved = fraction * fraction * 0.35f + fraction * 0.65f
            return (MIN_GAIN + (MAX_GAIN - MIN_GAIN) * curved).coerceIn(MIN_GAIN, MAX_GAIN)
        }
    }
}
