package com.petitmatin.app.reminder

import com.petitmatin.app.util.TimeFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTimeCalculatorTest {

    @Test
    fun returnsSameDayWhenTimeIsInFuture() {
        val zone = ZoneId.of("Europe/Paris")
        // Monday 2026-12-28 06:45
        val now = ZonedDateTime.of(2026, 12, 28, 6, 45, 0, 0, zone)
        // Monday enabled (bit 0 = 1)
        val trigger = ReminderTimeCalculator.computeNextTriggerMillis(7, 30, daysMask = 0b0000001, now = now)
        assertNotNull(trigger)
        val expected = ZonedDateTime.of(2026, 12, 28, 7, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, trigger)
    }

    @Test
    fun jumpsToNextEnabledDayWhenTimeAlreadyPassed() {
        val zone = ZoneId.of("Europe/Paris")
        // Friday 2026-12-25 08:00
        val now = ZonedDateTime.of(2026, 12, 25, 8, 0, 0, 0, zone)
        // Mon-Fri enabled (0b0011111 = 31) -> should schedule Monday 2026-12-28 07:30
        val trigger = ReminderTimeCalculator.computeNextTriggerMillis(7, 30, daysMask = 31, now = now)
        assertNotNull(trigger)
        val actual = Instant.ofEpochMilli(trigger!!).atZone(zone)
        assertEquals(2026, actual.year)
        assertEquals(12, actual.monthValue)
        assertEquals(28, actual.dayOfMonth)
        assertEquals(7, actual.hour)
        assertEquals(30, actual.minute)
    }

    @Test
    fun returnsNullWhenNoDaysEnabled() {
        val zone = ZoneId.of("Europe/Paris")
        val now = ZonedDateTime.of(2026, 12, 25, 8, 0, 0, 0, zone)
        assertNull(ReminderTimeCalculator.computeNextTriggerMillis(7, 30, daysMask = 0, now = now))
    }

    @Test
    fun computeSnoozeTriggerAddsFifteenMinutesByDefaultAndCrossesMidnightCleanly() {
        val zone = ZoneId.of("Europe/Paris")
        val now = ZonedDateTime.of(2026, 12, 28, 23, 50, 0, 0, zone)
        val triggerMillis = ReminderTimeCalculator.computeSnoozeTriggerMillis(now)
        val actual = Instant.ofEpochMilli(triggerMillis).atZone(zone)
        assertEquals(2026, actual.year)
        assertEquals(12, actual.monthValue)
        assertEquals(29, actual.dayOfMonth)
        assertEquals(0, actual.hour)
        assertEquals(5, actual.minute)
    }

    @Test
    fun computeSnoozeTriggerCoercesNonPositiveDurationsToAtLeastOneMinute() {
        val baseMillis = 1_767_000_000_000L
        assertEquals(
            baseMillis + 60_000L,
            ReminderTimeCalculator.computeSnoozeTriggerMillis(baseMillis, snoozeMinutes = 0),
        )
        assertEquals(
            baseMillis + 60_000L,
            ReminderTimeCalculator.computeSnoozeTriggerMillis(baseMillis, snoozeMinutes = -10),
        )
        assertEquals(
            baseMillis + 15 * 60_000L,
            ReminderTimeCalculator.computeSnoozeTriggerMillis(baseMillis),
        )
    }

    @Test
    fun timeFormattersProduceCleanFrenchStrings() {
        assertEquals("05:00", TimeFormatters.formatCountdown(300))
        assertEquals("00:45", TimeFormatters.formatCountdown(45))
        assertEquals("15 min", TimeFormatters.formatDurationShort(900))
        assertEquals("2 min 30 s", TimeFormatters.formatDurationShort(150))
        assertEquals("Lun – Ven", TimeFormatters.formatDaysMask(31))
        assertEquals("Tous les jours", TimeFormatters.formatDaysMask(127))
        assertEquals("Week-end", TimeFormatters.formatDaysMask(0b1100000))
    }
}
