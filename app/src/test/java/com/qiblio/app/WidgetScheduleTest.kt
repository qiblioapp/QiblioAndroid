package com.qiblio.app

import com.qiblio.app.domain.widget.WidgetSchedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class WidgetScheduleTest {

    private fun next(at: String, zone: String): ZonedDateTime {
        val now = Instant.parse(at).toEpochMilli()
        val offset = ZoneId.of(zone).rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds * 1000
        return Instant.ofEpochMilli(WidgetSchedule.nextLocalHour(now, offset)).atZone(ZoneId.of(zone))
    }

    @Test
    fun nextUpdateIsTheNextLocalTopOfTheHour() {
        // Istanbul (UTC+3): 14:10 local -> 15:00:05 local
        val ist = next("2026-11-24T11:10:00Z", "Europe/Istanbul")
        assertEquals(15, ist.hour); assertEquals(0, ist.minute); assertEquals(5, ist.second)
        // Kolkata (UTC+5:30): 14:10 local -> 15:00 local, not 14:30 (the UTC hour boundary)
        val kol = next("2026-11-24T08:40:00Z", "Asia/Kolkata")
        assertEquals(15, kol.hour); assertEquals(0, kol.minute)
        // Kathmandu (UTC+5:45)
        val ktm = next("2026-11-24T08:20:00Z", "Asia/Kathmandu")
        assertEquals(15, ktm.hour); assertEquals(0, ktm.minute)
        // exactly on the boundary -> the following hour
        val on = next("2026-11-24T12:00:00Z", "Europe/Istanbul")
        assertEquals(16, on.hour)
    }

    @Test
    fun contentAlternatesWithTheLocalHour() {
        val offset = 19_800_000 // UTC+5:30
        val at1410 = Instant.parse("2026-11-24T08:40:00Z").toEpochMilli()
        val at1500 = Instant.parse("2026-11-24T09:30:00Z").toEpochMilli()
        val a = WidgetSchedule.localHourIndex(at1410, offset)
        val b = WidgetSchedule.localHourIndex(at1500, offset)
        assertEquals(1L, b - a)
        assertEquals(14L, Math.floorMod(a, 24L))
    }
}
