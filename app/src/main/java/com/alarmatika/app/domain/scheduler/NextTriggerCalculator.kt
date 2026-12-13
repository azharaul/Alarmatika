package com.alarmatika.app.domain.scheduler

import com.alarmatika.app.domain.model.Alarm
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menghitung timestamp epoch milidetik berikutnya untuk alarm one-shot maupun berulang harian.
 * Konvensi bitmask hari: bit 0 = Senin (MONDAY) .. bit 6 = Minggu (SUNDAY); 0 = One-Shot.
 */
@Singleton
class NextTriggerCalculator @Inject constructor() {

    fun calculateNextTriggerEpochMs(
        alarm: Alarm,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long = calculateNextTriggerEpochMs(
        hour = alarm.hour,
        minute = alarm.minute,
        repeatDaysMask = alarm.repeatDaysMask,
        nowEpochMs = nowEpochMs,
        zoneId = zoneId
    )

    fun calculateNextTriggerEpochMs(
        hour: Int,
        minute: Int,
        repeatDaysMask: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        require(hour in 0..23) { "hour harus di rentang 0..23, ditemukan: $hour" }
        require(minute in 0..59) { "minute harus di rentang 0..59, ditemukan: $minute" }
        require(repeatDaysMask in 0..Alarm.ALL_DAYS_MASK) {
            "repeatDaysMask tidak valid: $repeatDaysMask"
        }

        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowEpochMs), zoneId)
        val todayBase = now.toLocalDate().atTime(hour, minute).atZone(zoneId)

        if (repeatDaysMask == 0) {
            val trigger = if (todayBase.toInstant().toEpochMilli() > nowEpochMs) {
                todayBase
            } else {
                now.toLocalDate().plusDays(1).atTime(hour, minute).atZone(zoneId)
            }
            return trigger.toInstant().toEpochMilli()
        }

        for (dayOffset in 0L..7L) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset)
            if (isDaySelected(repeatDaysMask, candidateDate.dayOfWeek)) {
                val candidate = candidateDate.atTime(hour, minute).atZone(zoneId)
                val candidateMs = candidate.toInstant().toEpochMilli()
                if (candidateMs > nowEpochMs) {
                    return candidateMs
                }
            }
        }

        // Tidak mungkin tercapai untuk repeatDaysMask valid != 0, namun aman sebagai guard
        return now.toLocalDate().plusDays(7).atTime(hour, minute).atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun formatCountdown(
        targetEpochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): String {
        val diffMs = (targetEpochMs - nowEpochMs).coerceAtLeast(0L)
        val totalMinutes = diffMs / 60_000L
        if (totalMinutes < 1L) return "Kurang dari 1 menit"

        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L

        return when {
            days > 0L && hours > 0L -> "$days hari $hours jam lagi"
            days > 0L -> "$days hari lagi"
            hours > 0L && minutes > 0L -> "$hours jam $minutes menit lagi"
            hours > 0L -> "$hours jam lagi"
            else -> "$minutes menit lagi"
        }
    }

    companion object {
        const val MASK_MONDAY = 1 shl 0
        const val MASK_TUESDAY = 1 shl 1
        const val MASK_WEDNESDAY = 1 shl 2
        const val MASK_THURSDAY = 1 shl 3
        const val MASK_FRIDAY = 1 shl 4
        const val MASK_SATURDAY = 1 shl 5
        const val MASK_SUNDAY = 1 shl 6

        const val MASK_WEEKDAYS =
            MASK_MONDAY or MASK_TUESDAY or MASK_WEDNESDAY or MASK_THURSDAY or MASK_FRIDAY
        const val MASK_WEEKEND = MASK_SATURDAY or MASK_SUNDAY
        const val MASK_EVERY_DAY = Alarm.ALL_DAYS_MASK

        fun dayOfWeekToMask(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

        fun isDaySelected(repeatDaysMask: Int, dayOfWeek: DayOfWeek): Boolean =
            (repeatDaysMask and dayOfWeekToMask(dayOfWeek)) != 0

        fun toggleDay(repeatDaysMask: Int, dayOfWeek: DayOfWeek): Int =
            repeatDaysMask xor dayOfWeekToMask(dayOfWeek)

        fun selectedDays(repeatDaysMask: Int): Set<DayOfWeek> =
            DayOfWeek.entries.filterTo(linkedSetOf()) { isDaySelected(repeatDaysMask, it) }

        fun shortDayLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
            DayOfWeek.MONDAY -> "Sen"
            DayOfWeek.TUESDAY -> "Sel"
            DayOfWeek.WEDNESDAY -> "Rab"
            DayOfWeek.THURSDAY -> "Kam"
            DayOfWeek.FRIDAY -> "Jum"
            DayOfWeek.SATURDAY -> "Sab"
            DayOfWeek.SUNDAY -> "Min"
        }

        fun formatRepeatDaysSummary(repeatDaysMask: Int): String = when (repeatDaysMask) {
            0 -> "Sekali"
            MASK_EVERY_DAY -> "Setiap hari"
            MASK_WEEKDAYS -> "Hari kerja"
            MASK_WEEKEND -> "Akhir pekan"
            else -> DayOfWeek.entries
                .filter { isDaySelected(repeatDaysMask, it) }
                .joinToString(", ") { shortDayLabel(it) }
        }
    }
}
