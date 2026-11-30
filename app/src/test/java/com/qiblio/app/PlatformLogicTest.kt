package com.qiblio.app

import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.catalog.DuaCategories
import com.qiblio.app.data.platform.BackupData
import com.qiblio.app.data.platform.BackupMerger
import com.qiblio.app.data.platform.GoalLogRow
import com.qiblio.app.data.platform.GoalRow
import com.qiblio.app.data.platform.HatimRow
import com.qiblio.app.data.platform.KazaRow
import com.qiblio.app.data.platform.TasbihRow
import com.qiblio.app.data.platform.WorshipRow
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.HijriMonthStart
import com.qiblio.app.domain.hijri.JavaTimeHijriEngine
import com.qiblio.app.domain.hijri.OfficialHijriCalendars
import com.qiblio.app.domain.hijri.OverrideHijriEngine
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.NotificationPrefs
import com.qiblio.app.domain.model.QuranPrefs
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.model.ThemeMode
import com.qiblio.app.domain.platform.NisabBasis
import com.qiblio.app.domain.platform.ZakatCalculator
import com.qiblio.app.domain.platform.ZakatInput
import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.PrayerParams
import com.qiblio.app.domain.prayer.PrayerRule
import com.qiblio.app.domain.prayer.PrayerRules
import com.qiblio.app.domain.quran.RevelationOrder
import com.qiblio.app.domain.quran.VerseRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PlatformLogicTest {
    private val base = JavaTimeHijriEngine()
    private val diyanet = OverrideHijriEngine(base, OfficialHijriCalendars.forRegion("TR", emptyList()))

    @Test
    fun diyanet_ramadan_1447_starts_one_day_after_umm_al_qura() {
        assertEquals(HijriDate(1447, 9, 1), base.toHijri(LocalDate.of(2026, 2, 18)))
        assertEquals(HijriDate(1447, 8, 30), diyanet.toHijri(LocalDate.of(2026, 2, 18)))
        assertEquals(HijriDate(1447, 9, 1), diyanet.toHijri(LocalDate.of(2026, 2, 19)))
        assertEquals(HijriDate(1447, 9, 29), diyanet.toHijri(LocalDate.of(2026, 3, 19)))
        assertEquals(HijriDate(1447, 10, 1), diyanet.toHijri(LocalDate.of(2026, 3, 20)))
    }

    @Test
    fun diyanet_1448_special_days_match_the_official_calendar() {
        assertEquals(HijriDate(1448, 7, 1), diyanet.toHijri(LocalDate.of(2026, 12, 10)))
        assertEquals(HijriDate(1448, 7, 27), diyanet.toHijri(LocalDate.of(2027, 1, 5)))   // Miraç kandili: 4 Jan evening
        assertEquals(HijriDate(1448, 8, 15), diyanet.toHijri(LocalDate.of(2027, 1, 23)))  // Berat kandili: 22 Jan evening
        assertEquals(HijriDate(1448, 9, 1), diyanet.toHijri(LocalDate.of(2027, 2, 8)))
        assertEquals(HijriDate(1448, 9, 27), diyanet.toHijri(LocalDate.of(2027, 3, 6)))   // Kadir gecesi: 5 Mar evening
        assertEquals(HijriDate(1448, 10, 1), diyanet.toHijri(LocalDate.of(2027, 3, 9)))   // Ramazan Bayramı
        assertEquals(HijriDate(1448, 12, 10), diyanet.toHijri(LocalDate.of(2027, 5, 16))) // Kurban Bayramı
        assertEquals(HijriDate(1449, 1, 1), diyanet.toHijri(LocalDate.of(2027, 6, 6)))
        assertEquals(HijriDate(1449, 1, 10), diyanet.toHijri(LocalDate.of(2027, 6, 15)))  // Aşure
    }

    @Test
    fun override_engine_is_continuous_and_never_skips_days() {
        var d = LocalDate.of(2025, 6, 1)
        var previous = diyanet.toHijri(d.minusDays(1))
        while (d.isBefore(LocalDate.of(2027, 9, 1))) {
            val h = diyanet.toHijri(d)
            val sameMonth = h.year == previous.year && h.month == previous.month
            if (sameMonth) assertEquals("$d", previous.day + 1, h.day) else assertEquals("$d", 1, h.day)
            assertTrue("$d", h.day in 1..30)
            previous = h
            d = d.plusDays(1)
        }
    }

    @Test
    fun regions_and_server_corrections() {
        assertTrue(OfficialHijriCalendars.forRegion("DE", emptyList()).isEmpty())
        val server = listOf(HijriMonthStart("TR", 1447, 9, LocalDate.of(2026, 2, 18), "test"), HijriMonthStart("GLOBAL", 1450, 9, LocalDate.of(2029, 1, 16), "g"))
        val tr = OfficialHijriCalendars.forRegion("TR", server)
        assertEquals(LocalDate.of(2026, 2, 18), tr.first { it.year == 1447 && it.month == 9 }.start)
        assertTrue(tr.any { it.year == 1450 })
        assertEquals(1, OfficialHijriCalendars.forRegion("DE", server).size)
        assertEquals(base.toHijri(LocalDate.of(2026, 2, 18)), OverrideHijriEngine(base, emptyList()).toHijri(LocalDate.of(2026, 2, 18)))
    }

    private fun settings(manual: Boolean, city: String = "İstanbul") = AppSettings(
        language = AppLanguage.TURKISH, languageChosen = true, themeMode = ThemeMode.SYSTEM, onboardingDone = true,
        location = SavedLocation(city, "TR", 41.0, 29.0, "Europe/Istanbul", false),
        prayerParams = PrayerParams(method = CalculationMethod.DIYANET), methodChosenManually = manual, hijriOffset = 0,
        notifications = NotificationPrefs(), quran = QuranPrefs(translationEdition = "tr.diyanet", secondaryEdition = null,
            transliterationEdition = null, reciterId = "ar.alafasy"),
    )

    @Test
    fun prayer_rules_respect_manual_choice_and_add_city_offsets() {
        val rules = listOf(
            PrayerRule("TR", "", "MUSLIM_WORLD_LEAGUE", "HANAFI", emptyMap(), null),
            PrayerRule("TR", "İstanbul", null, null, mapOf("fajr" to 2, "isha" to -1), "test"),
        )
        val auto = PrayerRules.effectiveParams(settings(manual = false), rules)
        assertEquals(CalculationMethod.MUSLIM_WORLD_LEAGUE, auto.method)
        assertEquals(2, auto.userAdjustments.fajr)
        assertEquals(-1, auto.userAdjustments.isha)
        val manual = PrayerRules.effectiveParams(settings(manual = true), rules)
        assertEquals(CalculationMethod.DIYANET, manual.method)
        assertEquals(2, manual.userAdjustments.fajr)
        val otherCity = PrayerRules.effectiveParams(settings(manual = false, city = "Ankara"), rules)
        assertEquals(0, otherCity.userAdjustments.fajr)
    }

    @Test
    fun zakat_calculation() {
        val price = BigDecimal("3000")
        val below = ZakatCalculator.calculate(ZakatInput(cash = BigDecimal("100000"), goldPricePerGram = price), NisabBasis.GOLD, 80.18, 561.0)!!
        assertEquals(BigDecimal("240540.00"), below.nisab)
        assertFalse(below.obligatory)
        val above = ZakatCalculator.calculate(ZakatInput(cash = BigDecimal("300000"), goldGrams = BigDecimal("10"), debts = BigDecimal("30000"), goldPricePerGram = price), NisabBasis.GOLD, 80.18, 561.0)!!
        assertEquals(BigDecimal("300000.00"), above.netWealth)
        assertTrue(above.obligatory)
        assertEquals(BigDecimal("7500.00"), above.zakat)
        assertNull(ZakatCalculator.calculate(ZakatInput(cash = BigDecimal.TEN), NisabBasis.GOLD, 80.18, 561.0))
        assertEquals(BigDecimal("1250.50"), ZakatCalculator.parseAmount("1.250,50"))
        assertEquals(BigDecimal("1250.5"), ZakatCalculator.parseAmount("1250.5"))
        assertNull(ZakatCalculator.parseAmount("abc"))
        assertEquals(BigDecimal("720.00"), ZakatCalculator.fitre(BigDecimal("240"), 3))
    }

    @Test
    fun verse_references_and_revelation_order() {
        assertEquals(VerseRef(2, 255), VerseRef.parse("2:255"))
        assertEquals(VerseRef(2, 255), VerseRef.parse(" 2 255 "))
        assertEquals(VerseRef(36, null), VerseRef.parse("36"))
        assertNull(VerseRef.parse("114:7"))
        assertNull(VerseRef.parse("0:1"))
        assertNull(VerseRef.parse("bakara"))
        assertTrue(RevelationOrder.isPermutation())
        assertEquals(1, RevelationOrder.of(96))
        assertEquals(5, RevelationOrder.of(1))
        assertEquals(113, RevelationOrder.of(9))
        assertEquals(114, RevelationOrder.of(110))
    }

    @Test
    fun dua_categories_only_reference_existing_catalogue_entries() {
        DuaCategories.map.forEach { (category, ids) ->
            assertTrue(category, ids.isNotEmpty())
            ids.forEach { assertNotNull("$category → $it", DuaCatalog.byId(it)) }
        }
        assertEquals(14, DuaCategories.map.size) // 12 required topics + "prophets" + "daily_life"
        assertTrue(DuaCatalog.tasbihPresets.any { it.id == "p_salawat" } && DuaCatalog.tasbihPresets.last().id == "p_free")
    }

    @Test
    fun backup_merge_never_loses_records() {
        val a = BackupData(
            createdAt = 1,
            tasbih = listOf(TasbihRow("2026-11-01", "p_subhanallah", "Sübhânallâh", 33)),
            kaza = listOf(KazaRow("FAJR", 100, 10, 5)),
            hatims = listOf(HatimRow("Hatim", "2026-10-01", null, 20, 120)),
            goals = listOf(GoalRow("DHIKR", "Zikir", 100, true, 1, listOf(GoalLogRow("2026-11-01", 40)))),
            worship = listOf(WorshipRow("2026-11-01", "FAJR", 1)),
        )
        val b = BackupData(
            createdAt = 2,
            tasbih = listOf(TasbihRow("2026-11-01", "p_subhanallah", "Sübhânallâh", 99), TasbihRow("2026-11-02", "p_free", "", 5)),
            kaza = listOf(KazaRow("FAJR", 100, 12, 9)),
            hatims = listOf(HatimRow("Hatim", "2026-10-01", null, 20, 90, completedDate = null)),
            goals = listOf(GoalRow("DHIKR", "Zikir", 100, false, 1, listOf(GoalLogRow("2026-11-01", 100)))),
            worship = listOf(WorshipRow("2026-11-01", "FAJR", 1), WorshipRow("2026-11-01", "ISHA", 1)),
        )
        val m = BackupMerger.merge(a, b)
        assertEquals(99, m.tasbih.first { it.presetId == "p_subhanallah" }.count)
        assertEquals(2, m.tasbih.size)
        assertEquals(12, m.kaza.single().done)
        assertEquals(120, m.hatims.single().currentPage)
        assertEquals(100, m.goals.single().logs.single().value)
        assertTrue(m.goals.single().active)
        assertEquals(2, m.worship.size)
        assertEquals(m, BackupMerger.merge(m, m).copy(createdAt = m.createdAt))
    }
}
