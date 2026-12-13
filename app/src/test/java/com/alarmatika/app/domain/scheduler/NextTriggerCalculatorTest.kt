package com.alarmatika.app.domain.scheduler

import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class NextTriggerCalculatorTest {

    private val calculator = NextTriggerCalculator()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")

    @Test
    fun oneShotAlarm_inFutureToday_schedulesToday() {
        val now = ZonedDateTime.of(2026, 12, 14, 6, 30, 0, 0, jakartaZone) // Senin 06:30
        val triggerMs = calculator.calculateNextTriggerEpochMs(
            hour = 7,
            minute = 0,
            repeatDaysMask = 0,
            nowEpochMs = now.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )

        val expected = ZonedDateTime.of(2026, 12, 14, 7, 0, 0, 0, jakartaZone)
        assertEquals(expected.toInstant().toEpochMilli(), triggerMs)
    }

    @Test
    fun oneShotAlarm_alreadyPassedOrExactSameInstant_schedulesTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 14, 7, 0, 0, 0, jakartaZone) // Senin tepat 07:00
        val triggerMs = calculator.calculateNextTriggerEpochMs(
            hour = 7,
            minute = 0,
            repeatDaysMask = 0,
            nowEpochMs = now.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )

        val expected = ZonedDateTime.of(2026, 12, 15, 7, 0, 0, 0, jakartaZone)
        assertEquals(expected.toInstant().toEpochMilli(), triggerMs)
    }

    @Test
    fun repeatingAlarm_multiDay_selectsNearestUpcomingDay() {
        // Senin 08:00; alarm Mon/Wed/Fri jam 06:00 -> harus jatuh Rabu 06:00
        val now = ZonedDateTime.of(2026, 12, 14, 8, 0, 0, 0, jakartaZone)
        val mask = NextTriggerCalculator.MASK_MONDAY or
            NextTriggerCalculator.MASK_WEDNESDAY or
            NextTriggerCalculator.MASK_FRIDAY

        val alarm = Alarm(hour = 6, minute = 0, repeatDaysMask = mask)
        val triggerMs = calculator.calculateNextTriggerEpochMs(
            alarm = alarm,
            nowEpochMs = now.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )

        val expected = ZonedDateTime.of(2026, 12, 16, 6, 0, 0, 0, jakartaZone) // Rabu
        assertEquals(expected.toInstant().toEpochMilli(), triggerMs)
    }

    @Test
    fun repeatingAlarm_weekendRolloverToNextMonday() {
        // Sabtu 10:00; alarm Hari Kerja (Sen-Jum) jam 05:30 -> harus jatuh Senin berikutnya
        val now = ZonedDateTime.of(2026, 12, 19, 10, 0, 0, 0, jakartaZone) // Sabtu
        val triggerMs = calculator.calculateNextTriggerEpochMs(
            hour = 5,
            minute = 30,
            repeatDaysMask = NextTriggerCalculator.MASK_WEEKDAYS,
            nowEpochMs = now.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )

        val expected = ZonedDateTime.of(2026, 12, 21, 5, 30, 0, 0, jakartaZone) // Senin
        assertEquals(expected.toInstant().toEpochMilli(), triggerMs)
    }

    @Test
    fun repeatingAlarm_singleDayAlreadyPassed_rollsForwardSevenDays() {
        // Minggu 09:00; alarm hanya Minggu jam 08:00 -> harus Minggu depan (+7 hari)
        val now = ZonedDateTime.of(2026, 12, 20, 9, 0, 0, 0, jakartaZone)
        val triggerMs = calculator.calculateNextTriggerEpochMs(
            hour = 8,
            minute = 0,
            repeatDaysMask = NextTriggerCalculator.MASK_SUNDAY,
            nowEpochMs = now.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )

        val expected = ZonedDateTime.of(2026, 12, 27, 8, 0, 0, 0, jakartaZone)
        assertEquals(expected.toInstant().toEpochMilli(), triggerMs)
    }

    @Test
    fun oneShotAlarm_yearBoundaryAndLeapYearRollover() {
        val dec31 = ZonedDateTime.of(2026, 12, 31, 23, 50, 0, 0, jakartaZone)
        val jan1Ms = calculator.calculateNextTriggerEpochMs(
            hour = 0,
            minute = 15,
            repeatDaysMask = 0,
            nowEpochMs = dec31.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )
        val jan1 = ZonedDateTime.ofInstant(Instant.ofEpochMilli(jan1Ms), jakartaZone)
        assertEquals(2027, jan1.year)
        assertEquals(1, jan1.monthValue)
        assertEquals(1, jan1.dayOfMonth)

        val feb28Leap = ZonedDateTime.of(2024, 2, 28, 22, 0, 0, 0, jakartaZone)
        val feb29Ms = calculator.calculateNextTriggerEpochMs(
            hour = 6,
            minute = 0,
            repeatDaysMask = 0,
            nowEpochMs = feb28Leap.toInstant().toEpochMilli(),
            zoneId = jakartaZone
        )
        val feb29 = ZonedDateTime.ofInstant(Instant.ofEpochMilli(feb29Ms), jakartaZone)
        assertEquals(2024, feb29.year)
        assertEquals(2, feb29.monthValue)
        assertEquals(29, feb29.dayOfMonth)
    }

    @Test
    fun bitmaskHelpersAndFormattingWorkAccurately() {
        var mask = 0
        mask = NextTriggerCalculator.toggleDay(mask, DayOfWeek.MONDAY)
        mask = NextTriggerCalculator.toggleDay(mask, DayOfWeek.FRIDAY)
        assertTrue(NextTriggerCalculator.isDaySelected(mask, DayOfWeek.MONDAY))
        assertTrue(NextTriggerCalculator.isDaySelected(mask, DayOfWeek.FRIDAY))
        assertFalse(NextTriggerCalculator.isDaySelected(mask, DayOfWeek.TUESDAY))
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), NextTriggerCalculator.selectedDays(mask))
        assertEquals("Sen, Jum", NextTriggerCalculator.formatRepeatDaysSummary(mask))

        assertEquals("Sekali", NextTriggerCalculator.formatRepeatDaysSummary(0))
        assertEquals("Setiap hari", NextTriggerCalculator.formatRepeatDaysSummary(NextTriggerCalculator.MASK_EVERY_DAY))
        assertEquals("Hari kerja", NextTriggerCalculator.formatRepeatDaysSummary(NextTriggerCalculator.MASK_WEEKDAYS))
        assertEquals("Akhir pekan", NextTriggerCalculator.formatRepeatDaysSummary(NextTriggerCalculator.MASK_WEEKEND))
    }

    @Test
    fun formatCountdown_coversAllRanges() {
        val base = 1_700_000_000_000L
        assertEquals("Kurang dari 1 menit", calculator.formatCountdown(base + 30_000L, base))
        assertEquals("15 menit lagi", calculator.formatCountdown(base + 15 * 60_000L, base))
        assertEquals("2 jam lagi", calculator.formatCountdown(base + 120 * 60_000L, base))
        assertEquals("2 jam 30 menit lagi", calculator.formatCountdown(base + 150 * 60_000L, base))
        assertEquals("1 hari lagi", calculator.formatCountdown(base + 24 * 60 * 60_000L, base))
        assertEquals("1 hari 3 jam lagi", calculator.formatCountdown(base + 27 * 60 * 60_000L, base))
    }

    @Test
    fun domainModelValidationAndDifficultyFallback() {
        assertEquals(DifficultyLevel.MUDAH, DifficultyLevel.fromNameOrDefault("mudah"))
        assertEquals(DifficultyLevel.SEDANG, DifficultyLevel.fromNameOrDefault("UNKNOWN"))
        assertFalse(Alarm(hour = 6, minute = 0, repeatDaysMask = 0).isRepeating)
        assertTrue(Alarm(hour = 6, minute = 0, repeatDaysMask = NextTriggerCalculator.MASK_MONDAY).isRepeating)
    }
}
