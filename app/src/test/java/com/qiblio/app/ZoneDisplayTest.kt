package com.qiblio.app

import com.qiblio.app.domain.time.ZoneDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class ZoneDisplayTest {
    private val winter = Instant.parse("2026-01-15T12:00:00Z")
    private val summer = Instant.parse("2026-07-15T12:00:00Z")

    @Test
    fun offsetsAreTakenFromTheRealZoneNotAFixedValue() {
        assertEquals("GMT+3 (UTC+3)", ZoneDisplay.offsetLabel(ZoneId.of("Europe/Istanbul"), winter))
        assertEquals("GMT+3 (UTC+3)", ZoneDisplay.offsetLabel(ZoneId.of("Europe/Istanbul"), summer))
        // Berlin changes with daylight saving time
        assertEquals("GMT+1 (UTC+1)", ZoneDisplay.offsetLabel(ZoneId.of("Europe/Berlin"), winter))
        assertEquals("GMT+2 (UTC+2)", ZoneDisplay.offsetLabel(ZoneId.of("Europe/Berlin"), summer))
        assertEquals("GMT+5:30 (UTC+5:30)", ZoneDisplay.offsetLabel(ZoneId.of("Asia/Kolkata"), winter))
        assertEquals("GMT+5:45 (UTC+5:45)", ZoneDisplay.offsetLabel(ZoneId.of("Asia/Kathmandu"), winter))
        assertEquals("GMT-3:30 (UTC-3:30)", ZoneDisplay.offsetLabel(ZoneId.of("America/St_Johns"), winter))
        assertEquals("GMT+0 (UTC+0)", ZoneDisplay.offsetLabel(ZoneOffset.UTC))
        assertEquals("GMT-5 (UTC-5)", ZoneDisplay.offsetLabel(ZoneId.of("America/New_York"), winter))
    }

    @Test
    fun daylightSavingAndTransitions() {
        assertTrue(ZoneDisplay.isDaylightSaving(ZoneId.of("Europe/London"), summer))
        assertFalse(ZoneDisplay.isDaylightSaving(ZoneId.of("Europe/London"), winter))
        assertFalse(ZoneDisplay.isDaylightSaving(ZoneId.of("Asia/Riyadh"), summer))
        val next = ZoneDisplay.nextTransition(ZoneId.of("Europe/Berlin"), winter)!!
        assertEquals(3, next.monthValue) // last Sunday of March 2026
        assertEquals(29, next.dayOfMonth)
    }

    @Test
    fun deviceMismatchAndDifferences() {
        // Edirne (TR, +3) and Svilengrad (BG) differ in winter, agree in summer: never decided by distance alone
        assertTrue(ZoneDisplay.differsFromDevice(ZoneId.of("Europe/Istanbul"), ZoneId.of("Europe/Sofia"), winter))
        assertFalse(ZoneDisplay.differsFromDevice(ZoneId.of("Europe/Istanbul"), ZoneId.of("Europe/Sofia"), summer))
        assertEquals("+0", ZoneDisplay.differenceLabel(ZoneId.of("Europe/Istanbul"), ZoneId.of("Asia/Riyadh"), winter))
        assertEquals("+2:30", ZoneDisplay.differenceLabel(ZoneId.of("Europe/Istanbul"), ZoneId.of("Asia/Kolkata"), winter))
        assertEquals("-8", ZoneDisplay.differenceLabel(ZoneId.of("Europe/Istanbul"), ZoneId.of("America/New_York"), winter))
    }
}
