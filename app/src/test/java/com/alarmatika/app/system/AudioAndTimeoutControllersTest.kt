package com.alarmatika.app.system

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.system.audio.AudioFadeController
import com.alarmatika.app.system.audio.AutoTimeoutWatcher
import com.alarmatika.app.system.audio.VolumeFloorEnforcer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AudioAndTimeoutControllersTest {

    @Test
    fun audioFadeController_risesMonotonicallyOverThirtySeconds() = runTest {
        val gains = mutableListOf<Float>()
        val controller = AudioFadeController()

        controller.startFadeIn(
            scope = this,
            durationMs = 30_000L,
            stepIntervalMs = 1_000L
        ) { gains.add(it) }

        advanceTimeBy(31_000L)
        runCurrent()

        assertTrue("Harus ada banyak langkah fade-in", gains.size >= 30)
        assertEquals(AudioFadeController.MIN_GAIN, gains.first(), 0.001f)
        assertEquals(AudioFadeController.MAX_GAIN, gains.last(), 0.001f)
        for (i in 1 until gains.size) {
            assertTrue("Gain harus naik monoton", gains[i] >= gains[i - 1])
        }
    }

    @Test
    fun volumeFloorEnforcer_enforcesMinimumAlarmVolumeAndRestoresOriginalVolume() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(AudioManager::class.java)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
        val initialVol = (maxVol / 4).coerceAtLeast(1).coerceAtMost(maxVol)
        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, initialVol, 0)

        val enforcer = VolumeFloorEnforcer(context)
        val expectedFloor = VolumeFloorEnforcer.computeFloorIndex(maxVol, 70)

        val capturedOriginal = enforcer.start(scope = this, floorPercent = 70)
        assertEquals(initialVol, capturedOriginal)
        assertTrue(
            "Volume harus naik ke minimal floor ($expectedFloor)",
            audioManager.getStreamVolume(AudioManager.STREAM_ALARM) >= expectedFloor
        )

        // Simulasikan user menekan Volume Down di bawah floor
        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 0, 0)
        enforcer.enforceNow()
        assertEquals(expectedFloor, audioManager.getStreamVolume(AudioManager.STREAM_ALARM))

        // Selesai alarm -> volume asli harus pulih
        enforcer.stopAndRestore()
        assertEquals(initialVol, audioManager.getStreamVolume(AudioManager.STREAM_ALARM))
    }

    @Test
    fun autoTimeoutWatcher_triggersExactlyAtFifteenMinutesAndHonorsElapsedTime() = runTest {
        val watcher = AutoTimeoutWatcher()
        var timedOut = false
        val startedAt = 1_700_000_000_000L

        watcher.start(
            scope = this,
            startedAtEpochMs = startedAt,
            nowEpochMs = startedAt,
            timeoutDurationMs = AutoTimeoutWatcher.DEFAULT_TIMEOUT_MS
        ) {
            timedOut = true
        }

        advanceTimeBy(14L * 60_000L + 59_000L)
        runCurrent()
        assertFalse("Belum boleh timeout sebelum 15 menit", timedOut)

        advanceTimeBy(1_000L)
        runCurrent()
        assertTrue("Harus timeout tepat pada menit ke-15", timedOut)

        // Cek perhitungan sisa waktu saat pulih setelah 10 menit berjalan
        val remaining = AutoTimeoutWatcher.computeRemainingMs(
            startedAtEpochMs = startedAt,
            nowEpochMs = startedAt + 10L * 60_000L
        )
        assertEquals(5L * 60_000L, remaining)
    }
}
