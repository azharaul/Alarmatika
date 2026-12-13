package com.alarmatika.app.system.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Mengawasi batas waktu maksimum 15 menit tanpa interaksi.
 * Jika terlewati, alarm dihentikan otomatis dan dicatat sebagai Missed Alarm.
 */
class AutoTimeoutWatcher @Inject constructor() {

    private var timeoutJob: Job? = null

    fun start(
        scope: CoroutineScope,
        startedAtEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeoutDurationMs: Long = DEFAULT_TIMEOUT_MS,
        onTimeout: suspend () -> Unit
    ): Job {
        cancel()
        val remainingMs = computeRemainingMs(
            startedAtEpochMs = startedAtEpochMs,
            nowEpochMs = nowEpochMs,
            timeoutDurationMs = timeoutDurationMs
        )
        val job = scope.launch {
            if (remainingMs > 0L) {
                delay(remainingMs)
            }
            onTimeout()
        }
        timeoutJob = job
        return job
    }

    fun cancel() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 15L * 60_000L

        fun computeRemainingMs(
            startedAtEpochMs: Long,
            nowEpochMs: Long,
            timeoutDurationMs: Long = DEFAULT_TIMEOUT_MS
        ): Long {
            val elapsed = (nowEpochMs - startedAtEpochMs).coerceAtLeast(0L)
            return (timeoutDurationMs - elapsed).coerceAtLeast(0L)
        }
    }
}
