package com.petitmatin.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class SunTimesCalculatorTest {

    @Test
    fun calculatesAccurateWinterAndSummerSunsetInFrance() {
        val paris = ZoneId.of("Europe/Paris")

        // Winter solstice / Christmas: sunset around 16:50 - 17:05 CET
        val winterSunset = SunTimesCalculator.sunsetLocalTime(LocalDate.of(2026, 12, 25), paris)
        assertTrue("Winter sunset should be ~17h, got $winterSunset", winterSunset.hour == 16 && winterSunset.minute >= 45 || winterSunset.hour == 17 && winterSunset.minute <= 10)

        // Summer solstice: sunset around 21:45 - 22:05 CEST
        val summerSunset = SunTimesCalculator.sunsetLocalTime(LocalDate.of(2026, 6, 21), paris)
        assertTrue("Summer sunset should be ~21h55, got $summerSunset", summerSunset.hour == 21 && summerSunset.minute >= 45 || summerSunset.hour == 22 && summerSunset.minute <= 10)
    }

    @Test
    fun moonModeActivatesAfterSunsetAndClearsInMorning() {
        val paris = ZoneId.of("Europe/Paris")
        // Dec 25 at 15:00 -> Sun
        assertFalse(SunTimesCalculator.isMoonTime(ZonedDateTime.of(2026, 12, 25, 15, 0, 0, 0, paris)))
        // Dec 25 at 18:00 (after ~16:58 sunset) -> Moon
        assertTrue(SunTimesCalculator.isMoonTime(ZonedDateTime.of(2026, 12, 25, 18, 0, 0, 0, paris)))
        // Dec 25 at 07:30 morning routine -> Sun
        assertFalse(SunTimesCalculator.isMoonTime(ZonedDateTime.of(2026, 12, 25, 7, 30, 0, 0, paris)))
        // Dec 25 at 01:30 late night -> Moon
        assertTrue(SunTimesCalculator.isMoonTime(ZonedDateTime.of(2026, 12, 25, 1, 30, 0, 0, paris)))
        // June 21 at 20:00 (before ~21:55 sunset) -> Sun
        assertFalse(SunTimesCalculator.isMoonTime(ZonedDateTime.of(2026, 6, 21, 20, 0, 0, 0, paris)))
        // June 21 at 22:15 (after sunset) -> Moon
        assertTrue(SunTimesCalculator.isMoonTime(ZonedDateTime.of(2026, 6, 21, 22, 15, 0, 0, paris)))
    }
}
