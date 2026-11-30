package com.qiblio.app

import com.qiblio.app.data.platform.AdhanMode
import com.qiblio.app.data.platform.AdhanPrefs
import com.qiblio.app.data.platform.HatimEntity
import com.qiblio.app.data.platform.HatimProgress
import com.qiblio.app.domain.prayer.Prayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Runs with Gradle (needs the Android/Room classes on the classpath). */
class PlatformDataTest {
    @Test
    fun quiet_hours_across_midnight() {
        val prefs = AdhanPrefs(mapOf(Prayer.FAJR to AdhanMode.ADHAN), "x", 80, true, 23 * 60, 5 * 60)
        assertTrue(prefs.isQuiet(23 * 60 + 30))
        assertTrue(prefs.isQuiet(4 * 60 + 59))
        assertFalse(prefs.isQuiet(5 * 60))
        assertFalse(prefs.isQuiet(12 * 60))
        assertFalse(prefs.copy(quietEnabled = false).isQuiet(23 * 60 + 30))
        assertEquals(AdhanMode.ADHAN, prefs.modeFor(Prayer.FAJR))
        assertEquals(AdhanMode.NOTIFICATION, prefs.modeFor(Prayer.ISHA))
    }

    @Test
    fun hatim_progress_and_estimate() {
        val h = HatimEntity(1, "Hatim", "2026-11-01", null, dailyPages = 20, currentPage = 21, completedDate = null)
        val p = HatimProgress(h, pagesToday = 20)
        assertEquals(2, p.juz)
        assertEquals(584, p.remainingPages)
        assertEquals(LocalDate.of(2026, 12, 20), p.estimatedFinish(LocalDate.of(2026, 11, 21)))
        assertNull(HatimProgress(h.copy(completedDate = "2026-12-01"), 0).estimatedFinish(LocalDate.now()))
        assertEquals(1f, HatimProgress(h.copy(currentPage = 605), 0).percent, 0.0001f)
    }
}
