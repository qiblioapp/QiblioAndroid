package com.qiblio.app

import com.qiblio.app.data.catalog.CityCatalog
import com.qiblio.app.data.catalog.DailyAyahPool
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.catalog.EsmaCatalog
import com.qiblio.app.data.catalog.ReciterCatalog
import com.qiblio.app.domain.daily.DailySelector
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.DuaGroup
import com.qiblio.app.domain.model.TranslationCatalog
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.text.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ContentCatalogTest {

    @Test
    fun quranStructure() {
        assertEquals(114, QuranMeta.ayahCounts.size)
        assertEquals(6236, QuranMeta.ayahCounts.sum())
        assertEquals(262, QuranMeta.globalNumber(2, 255)) // Ayat al-Kursi
        assertEquals(2 to 255, QuranMeta.fromGlobal(262))
        assertEquals(6236, QuranMeta.globalNumber(114, 6))
        assertEquals(1, QuranMeta.globalNumber(1, 1))
        assertEquals(114, QuranMeta.turkishNames.size)
        assertFalse(QuranMeta.hasSeparateBasmala(9))
        assertTrue(QuranMeta.hasSeparateBasmala(2))
    }

    @Test
    fun allQuranReferencesAreValid() {
        val refs = DuaCatalog.all.flatMap { it.quran } + DailyAyahPool.refs +
            com.qiblio.app.data.catalog.QuoteCatalog.quotes.map { it.ref } +
            com.qiblio.app.data.catalog.IftarDuaRotation.days.mapNotNull { it.quran }
        for (r in refs) {
            assertTrue("bad ref $r", QuranMeta.isValid(r.surah, r.fromAyah) && QuranMeta.isValid(r.surah, r.toAyah))
            assertTrue("bad range $r", r.toAyah >= r.fromAyah)
        }
    }

    @Test
    fun duaCatalogIsConsistent() {
        val ids = DuaCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (dua in DuaCatalog.all) {
            if (dua.arabic != null) {
                assertNotNull("${dua.id} needs a hadith source", dua.hadith)
                assertTrue("${dua.id} needs a Turkish meaning", dua.meanings["tr"]?.isNotBlank() == true)
                assertTrue("${dua.id} needs an English meaning", dua.meanings["en"]?.isNotBlank() == true)
                assertNotNull(dua.transliterationTr)
                assertNotNull(dua.transliterationEn)
            } else {
                assertTrue("${dua.id} must reference the Quran", dua.quran.isNotEmpty())
            }
        }
        assertTrue(DuaCatalog.dailyPool.all { it.group == DuaGroup.QURAN })
        for (preset in DuaCatalog.tasbihPresets) {
            preset.sourceDuaId?.let { assertNotNull("preset ${preset.id}", DuaCatalog.byId(it)) }
        }
    }

    @Test
    fun esmaUlHusnaHasNinetyNineNames() {
        val names = EsmaCatalog.names
        assertEquals(99, names.size)
        assertEquals((1..99).toList(), names.map { it.number })
        assertEquals(99, names.map { it.arabic }.toSet().size)
    }

    @Test
    fun citiesHaveValidZonesAndCoordinates() {
        val ids = CityCatalog.cities.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (city in CityCatalog.cities) {
            ZoneId.of(city.zoneId) // throws if invalid
            assertTrue(city.latitude in -90.0..90.0 && city.longitude in -180.0..180.0)
            assertEquals(2, city.countryCode.length)
        }
        assertEquals("tr_istanbul", CityCatalog.nearest(41.02, 28.95)?.id)
    }

    @Test
    fun recitersAreUnique() {
        val ids = ReciterCatalog.reciters.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(ReciterCatalog.DEFAULT_ID, ReciterCatalog.byId("unknown").id)
    }

    @Test
    fun everyLanguageHasACataloguedTranslation() {
        for (lang in AppLanguage.entries) {
            val edition = lang.quranTranslation
            assertNotNull(edition)
            assertNotNull("$lang edition missing from catalog", TranslationCatalog.find(edition))
            lang.transliteration?.let { assertNotNull(TranslationCatalog.find(it)) }
        }
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("in"))
        assertEquals(AppLanguage.TURKISH, AppLanguage.fromTag("tr-TR"))
        assertEquals(null, AppLanguage.fromTag("xx"))
    }

    @Test
    fun dailySelectionIsStableAndCyclesWithoutRepeats() {
        val date = LocalDate.of(2026, 11, 17)
        assertEquals(DailySelector.indexFor(date, 42, 1), DailySelector.indexFor(date, 42, 1))
        for (size in listOf(1, 2, 7, 41, 42, 56, 299)) {
            val seen = (0 until size).map { DailySelector.indexFor(date.plusDays(it.toLong()), size, 3) }.toSet()
            assertEquals("pool $size", size, seen.size)
        }
    }

    @Test
    fun basmalaIsStrippedOnlyWhenPresent() {
        val basmala = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
        val firstAyah = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ الٓمٓ"
        assertEquals("الٓمٓ", TextNormalizer.stripLeadingBasmala(firstAyah, basmala))
        val variant = "بِّسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ وَٱلتِّينِ وَٱلزَّيْتُونِ"
        assertEquals("وَٱلتِّينِ وَٱلزَّيْتُونِ", TextNormalizer.stripLeadingBasmala(variant, basmala))
        val other = "ذَٰلِكَ ٱلْكِتَٰبُ لَا رَيْبَ"
        assertEquals(other, TextNormalizer.stripLeadingBasmala(other, basmala))
    }

    @Test
    fun searchNormalization() {
        assertEquals("ihlas", TextNormalizer.normalizeLatin("İhlâs"))
        assertEquals("al-i imran", TextNormalizer.normalizeLatin("Âl-i İmrân"))
        assertEquals("بسم الله", TextNormalizer.normalizeArabic("بِسْمِ ٱللَّهِ"))
        assertTrue(TextNormalizer.containsArabic("رحمة"))
        assertFalse(TextNormalizer.containsArabic("rahmet"))
    }
}
