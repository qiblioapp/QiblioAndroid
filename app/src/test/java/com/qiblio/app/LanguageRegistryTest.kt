package com.qiblio.app

import com.qiblio.app.domain.i18n.LanguageRegistry
import com.qiblio.app.domain.i18n.UiReview
import com.qiblio.app.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageRegistryTest {

    @Test
    fun everyAppLanguageIsRegisteredWithIsoCodes() {
        assertEquals(AppLanguage.entries.toSet(), LanguageRegistry.entries.map { it.language }.toSet())
        for (e in LanguageRegistry.entries) {
            assertEquals(e.language.tag, e.iso6391)
            assertTrue(e.iso6392.length == 3 && e.iso6393.length == 3)
            assertTrue(e.script.length == 4)
            assertTrue(e.regions.isNotEmpty() && e.regions.all { it.length == 2 && it == it.uppercase() })
            // RTL scripts match the RTL flag of the language
            assertEquals(e.language.isRtl, e.script == "Arab")
        }
        // only the source languages are presented as reviewed
        assertEquals(setOf(AppLanguage.TURKISH, AppLanguage.ENGLISH), LanguageRegistry.entries.filter { it.uiReview == UiReview.SOURCE }.map { it.language }.toSet())
    }

    @Test
    fun regionalVariantsBuildValidTags() {
        assertEquals("fr-MA", LanguageRegistry.tag(AppLanguage.FRENCH, "ma"))
        assertEquals("ar-EG", LanguageRegistry.tag(AppLanguage.ARABIC, "EG"))
        assertEquals("de", LanguageRegistry.tag(AppLanguage.GERMAN, "MA"))   // unknown region for German
        assertEquals("tr", LanguageRegistry.tag(AppLanguage.TURKISH, null))
        assertEquals("CY", LanguageRegistry.regionOf(AppLanguage.TURKISH, "tr-CY"))
        assertEquals(null, LanguageRegistry.regionOf(AppLanguage.TURKISH, "tr"))
        assertEquals("GB", LanguageRegistry.regionOf(AppLanguage.ENGLISH, "en_GB"))
    }

    @Test
    fun flagsComeFromRegionCodes() {
        assertEquals("🇹🇷", LanguageRegistry.flag("TR"))
        assertEquals("🇸🇦", LanguageRegistry.flag("sa"))
        assertEquals("🌐", LanguageRegistry.flag(null))
        assertEquals("🌐", LanguageRegistry.flag("1A"))
    }

    @Test
    fun searchIsCaseAccentAndDotlessIInsensitive() {
        fun langs(q: String, names: (com.qiblio.app.domain.i18n.LanguageEntry) -> List<String> = { emptyList() }) =
            LanguageRegistry.search(q, names).map { it.language }
        assertEquals(AppLanguage.entries.size, langs("").size)
        assertEquals(listOf(AppLanguage.TURKISH), langs("TÜRKÇE"))
        assertEquals(listOf(AppLanguage.TURKISH), langs("turkce"))
        assertTrue(AppLanguage.FRENCH in langs("franc"))
        assertTrue(AppLanguage.ARABIC in langs("العربية"))
        assertTrue(AppLanguage.PERSIAN in langs("fas"))
        // name in the UI language supplied by the caller ("Almanca" in Turkish)
        assertEquals(listOf(AppLanguage.GERMAN), langs("ALMANCA") { if (it.language == AppLanguage.GERMAN) listOf("Almanca") else emptyList() })
        assertEquals(listOf(AppLanguage.INDONESIAN), langs("indonesia"))
        assertTrue(langs("xyz123").isEmpty())
    }
}
