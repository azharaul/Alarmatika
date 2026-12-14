package com.alarmatika.app.data.backup

import com.alarmatika.app.domain.backup.AlarmBackupItem
import com.alarmatika.app.domain.backup.AlarmBackupPayload
import com.alarmatika.app.domain.backup.BackupImportResult
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mengelola Export & Import backup lokal JSON (100% offline via SAF).
 * Validasi ketat dilakukan sebelum menyentuh database sehingga file korup,
 * melebihi batas ukuran, atau berfield tidak valid ditolak secara atomik.
 */
@Singleton
class LocalBackupManager @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val alarmScheduler: AlarmScheduler,
    private val activeSessionRepository: ActiveSessionRepository
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = false
        isLenient = false
    }

    suspend fun exportToJson(
        nowEpochMs: Long = System.currentTimeMillis(),
        appVersion: String = DEFAULT_APP_VERSION
    ): Pair<String, Int> {
        val alarms = alarmRepository.getAllAlarms()
        val payload = AlarmBackupPayload(
            schemaVersion = AlarmBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = nowEpochMs,
            appVersion = appVersion,
            alarms = alarms.map { it.toBackupItem() }
        )
        return json.encodeToString(payload) to alarms.size
    }

    suspend fun exportToOutputStream(
        outputStream: OutputStream,
        nowEpochMs: Long = System.currentTimeMillis(),
        appVersion: String = DEFAULT_APP_VERSION
    ): Result<Int> = runCatching {
        val (encoded, count) = exportToJson(nowEpochMs = nowEpochMs, appVersion = appVersion)
        outputStream.write(encoded.toByteArray(StandardCharsets.UTF_8))
        outputStream.flush()
        count
    }

    suspend fun importFromInputStream(inputStream: InputStream): BackupImportResult {
        val rawBytes = readBoundedBytes(inputStream, MAX_BACKUP_BYTES)
            ?: return BackupImportResult.Failure(
                "Ukuran file backup melebihi batas maksimum 1 MB. Data alarm lama tidak diubah."
            )
        val rawJson = String(rawBytes, StandardCharsets.UTF_8)
        return importFromJson(rawJson)
    }

    suspend fun importFromJson(rawJson: String): BackupImportResult {
        val byteSize = rawJson.toByteArray(StandardCharsets.UTF_8).size
        if (byteSize > MAX_BACKUP_BYTES) {
            return BackupImportResult.Failure(
                "Ukuran file backup melebihi batas maksimum 1 MB. Data alarm lama tidak diubah."
            )
        }
        if (rawJson.isBlank()) {
            return BackupImportResult.Failure(
                "File backup kosong. Data alarm lama tidak diubah."
            )
        }

        val payload = try {
            json.decodeFromString<AlarmBackupPayload>(rawJson)
        } catch (e: Exception) {
            return BackupImportResult.Failure(
                "Format JSON tidak valid atau korup. Data alarm lama tidak diubah."
            )
        }

        if (payload.schemaVersion != AlarmBackupPayload.CURRENT_SCHEMA_VERSION) {
            return BackupImportResult.Failure(
                "Versi skema backup (${payload.schemaVersion}) tidak didukung. Hanya schemaVersion ${AlarmBackupPayload.CURRENT_SCHEMA_VERSION} yang diterima."
            )
        }

        if (payload.alarms.size > MAX_ALARM_COUNT) {
            return BackupImportResult.Failure(
                "Jumlah alarm dalam backup (${payload.alarms.size}) melebihi batas maksimum $MAX_ALARM_COUNT."
            )
        }

        val validatedAlarms = mutableListOf<Alarm>()
        payload.alarms.forEachIndexed { index, item ->
            val validated = validateItem(index, item)
            if (validated.isFailure) {
                return BackupImportResult.Failure(
                    validated.exceptionOrNull()?.message
                        ?: "Data alarm pada entri #${index + 1} tidak valid. Data alarm lama tidak diubah."
                )
            }
            validatedAlarms.add(validated.getOrThrow())
        }

        // Validasi 100% lolos -> lakukan penggantian atomik di Room dan sinkronkan AlarmManager
        val previousAlarms = alarmRepository.getAllAlarms()
        val restoredAlarms = try {
            alarmRepository.replaceAllAlarms(validatedAlarms)
        } catch (e: Exception) {
            return BackupImportResult.Failure(
                "Gagal menyimpan data backup ke database lokal. Data alarm lama dipertahankan."
            )
        }

        previousAlarms.forEach { oldAlarm ->
            alarmScheduler.cancel(oldAlarm.id)
        }
        activeSessionRepository.clearAll()

        var scheduledCount = 0
        restoredAlarms.forEach { restored ->
            if (restored.isEnabled && alarmScheduler.schedule(restored) != null) {
                scheduledCount++
            }
        }

        return BackupImportResult.Success(
            restoredCount = restoredAlarms.size,
            scheduledCount = scheduledCount
        )
    }

    private fun validateItem(index: Int, item: AlarmBackupItem): Result<Alarm> {
        val pos = index + 1
        if (item.hour !in 0..23) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki jam tidak valid (${item.hour})."))
        }
        if (item.minute !in 0..59) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki menit tidak valid (${item.minute})."))
        }
        if (item.repeatDaysMask !in 0..Alarm.ALL_DAYS_MASK) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki jadwal hari tidak valid (${item.repeatDaysMask})."))
        }
        if (item.label.length > MAX_LABEL_LENGTH) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki label terlalu panjang (maksimum $MAX_LABEL_LENGTH karakter)."))
        }
        val difficulty = DifficultyLevel.entries.firstOrNull { it.name == item.difficulty }
            ?: return Result.failure(IllegalArgumentException("Entri #$pos memiliki tingkat kesulitan tidak dikenal (${item.difficulty})."))

        if (item.questionCount !in Alarm.MIN_QUESTION_COUNT..Alarm.MAX_QUESTION_COUNT) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki jumlah soal di luar rentang 1 sampai 10 (${item.questionCount})."))
        }
        if (item.maxSnoozeCount !in 0..Alarm.MAX_SNOOZE_LIMIT) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki batas snooze tidak valid (${item.maxSnoozeCount})."))
        }
        if (item.snoozeDurationMinutes !in 1..MAX_SNOOZE_DURATION_MINUTES) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki durasi snooze tidak valid (${item.snoozeDurationMinutes} menit)."))
        }
        if (item.volumeFloorPercent !in Alarm.MIN_VOLUME_FLOOR_PERCENT..100) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki volume floor di luar rentang 30 sampai 100 (${item.volumeFloorPercent})."))
        }
        if (item.fadeInDurationSeconds !in 0..Alarm.MAX_FADE_IN_SECONDS) {
            return Result.failure(IllegalArgumentException("Entri #$pos memiliki durasi fade-in tidak valid (${item.fadeInDurationSeconds} detik)."))
        }

        val sanitizedUri = item.ringtoneUri?.takeIf { it.isNotBlank() }
        return Result.success(
            Alarm(
                id = 0L,
                hour = item.hour,
                minute = item.minute,
                label = item.label.trim(),
                repeatDaysMask = item.repeatDaysMask,
                isEnabled = item.isEnabled,
                difficulty = difficulty,
                questionCount = item.questionCount,
                maxSnoozeCount = item.maxSnoozeCount,
                snoozeDurationMinutes = item.snoozeDurationMinutes,
                ringtoneUri = sanitizedUri,
                vibrateEnabled = item.vibrateEnabled,
                volumeFloorPercent = item.volumeFloorPercent,
                fadeInDurationSeconds = item.fadeInDurationSeconds
            )
        )
    }

    private fun readBoundedBytes(inputStream: InputStream, maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun Alarm.toBackupItem(): AlarmBackupItem = AlarmBackupItem(
        hour = hour,
        minute = minute,
        label = label,
        repeatDaysMask = repeatDaysMask,
        isEnabled = isEnabled,
        difficulty = difficulty.name,
        questionCount = questionCount,
        maxSnoozeCount = maxSnoozeCount,
        snoozeDurationMinutes = snoozeDurationMinutes,
        ringtoneUri = ringtoneUri,
        vibrateEnabled = vibrateEnabled,
        volumeFloorPercent = volumeFloorPercent,
        fadeInDurationSeconds = fadeInDurationSeconds
    )

    companion object {
        const val MAX_BACKUP_BYTES = 1_048_576 // 1 MB
        const val MAX_ALARM_COUNT = 200
        const val MAX_LABEL_LENGTH = 120
        const val MAX_SNOOZE_DURATION_MINUTES = 60
        const val DEFAULT_APP_VERSION = "1.1.0-personal"
    }
}
