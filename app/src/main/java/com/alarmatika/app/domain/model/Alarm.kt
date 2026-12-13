package com.alarmatika.app.domain.model

data class Alarm(
    val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    /** Bitmask hari berulang: bit 0 = Senin .. bit 6 = Minggu; 0 = One-Shot. */
    val repeatDaysMask: Int = 0,
    val isEnabled: Boolean = true,
    val difficulty: DifficultyLevel = DifficultyLevel.SEDANG,
    val questionCount: Int = DEFAULT_QUESTION_COUNT,
    val maxSnoozeCount: Int = DEFAULT_MAX_SNOOZE_COUNT,
    val snoozeDurationMinutes: Int = DEFAULT_SNOOZE_DURATION_MINUTES,
    val ringtoneUri: String? = null,
    val vibrateEnabled: Boolean = true,
    val volumeFloorPercent: Int = DEFAULT_VOLUME_FLOOR_PERCENT,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = createdAtEpochMs
) {
    init {
        require(hour in 0..23) { "hour harus di rentang 0..23, ditemukan: $hour" }
        require(minute in 0..59) { "minute harus di rentang 0..59, ditemukan: $minute" }
        require(repeatDaysMask in 0..ALL_DAYS_MASK) { "repeatDaysMask tidak valid: $repeatDaysMask" }
        require(questionCount in MIN_QUESTION_COUNT..MAX_QUESTION_COUNT) {
            "questionCount harus di rentang $MIN_QUESTION_COUNT..$MAX_QUESTION_COUNT, ditemukan: $questionCount"
        }
        require(maxSnoozeCount in 0..MAX_SNOOZE_LIMIT) {
            "maxSnoozeCount harus di rentang 0..$MAX_SNOOZE_LIMIT, ditemukan: $maxSnoozeCount"
        }
        require(snoozeDurationMinutes >= 1) {
            "snoozeDurationMinutes minimal 1 menit, ditemukan: $snoozeDurationMinutes"
        }
        require(volumeFloorPercent in MIN_VOLUME_FLOOR_PERCENT..100) {
            "volumeFloorPercent harus di rentang $MIN_VOLUME_FLOOR_PERCENT..100, ditemukan: $volumeFloorPercent"
        }
    }

    val isRepeating: Boolean
        get() = repeatDaysMask != 0

    companion object {
        const val MIN_QUESTION_COUNT = 1
        const val MAX_QUESTION_COUNT = 10
        const val DEFAULT_QUESTION_COUNT = 3
        const val MAX_SNOOZE_LIMIT = 2
        const val DEFAULT_MAX_SNOOZE_COUNT = 2
        const val DEFAULT_SNOOZE_DURATION_MINUTES = 5
        const val MIN_VOLUME_FLOOR_PERCENT = 30
        const val DEFAULT_VOLUME_FLOOR_PERCENT = 60
        const val ALL_DAYS_MASK = 0b1111111
    }
}
