package com.qiblio.app

import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.catalog.DuaCategories
import com.qiblio.app.data.catalog.EsmaCatalog
import com.qiblio.app.data.catalog.IftarDuaRotation
import com.qiblio.app.data.catalog.QuoteCatalog
import com.qiblio.app.domain.learning.QuizCategory
import com.qiblio.app.domain.learning.QuizGenerator
import com.qiblio.app.domain.learning.QuizOrigin
import com.qiblio.app.domain.learning.QuizQuestion
import com.qiblio.app.domain.learning.QuizSelector
import com.qiblio.app.domain.quran.QuranMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LearningContentTest {

    private val monthsTr = listOf("Muharrem", "Safer", "Rebîülevvel", "Rebîülâhir", "Cemâziyelevvel", "Cemâziyelâhir",
        "Recep", "Şâban", "Ramazan", "Şevval", "Zilkade", "Zilhicce")
    private val monthsEn = listOf("Muharram", "Safar", "Rabi' al-awwal", "Rabi' al-thani", "Jumada al-ula", "Jumada al-akhirah",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah")

    @Test
    fun generatedQuestionsAreWellFormed() {
        for ((lang, months, names) in listOf(
            Triple("tr", monthsTr, QuranMeta.turkishNames),
            Triple("en", monthsEn, QuizGenerator.ENGLISH_SURAH_NAMES),
        )) {
            val pool = QuizGenerator.generate(lang, names, months, EsmaCatalog.names)
            assertTrue("$lang pool size ${pool.size}", pool.size >= 1000)
            assertEquals("$lang unique ids", pool.size, pool.map { it.id }.toSet().size)
            pool.forEach { q -> assertTrue("$lang invalid ${q.id}: ${q.options}", q.isValid) }
            println("generated $lang: ${pool.size} questions ${pool.groupingBy { it.category.key }.eachCount()}")
        }
    }

    @Test
    fun generatedFactsMatchTheMetadata() {
        val pool = QuizGenerator.generate("tr", QuranMeta.turkishNames, monthsTr, EsmaCatalog.names).associateBy { it.id }
        val baqarah = pool.getValue("gen_tr_count_2")
        assertEquals("286", baqarah.options[baqarah.correctIndex])
        val juz30 = pool.getValue("gen_tr_juz_start_30")
        assertEquals(QuranMeta.turkishNames[77], juz30.options[juz30.correctIndex]) // Nebe'
        val ramadan = pool.getValue("gen_tr_month_rev_9")
        assertEquals("9", ramadan.options[ramadan.correctIndex])
        assertEquals(1, QuizGenerator.juzOf(2, 141))
        assertEquals(2, QuizGenerator.juzOf(2, 142))
        assertEquals(30, QuizGenerator.juzOf(114, 6))
        assertEquals(30, QuizGenerator.JUZ_STARTS.size)
    }

    @Test
    fun bundledQuestionsAreValidAndBalanced() {
        val file = listOf("src/main/assets/learning/quiz_tr.json", "app/src/main/assets/learning/quiz_tr.json").map(::File).first { it.exists() }
        val text = file.readText()
        val ids = Regex("\"id\": *\"([a-z]{2}_\\d+)\"").findAll(text).map { it.groupValues[1] }.toList()
        assertTrue("bundled questions ${ids.size}", ids.size >= 150)
        assertEquals(ids.size, ids.toSet().size)
        val categories = Regex("\"c\": *\"([a-z]+)\"").findAll(text).map { it.groupValues[1] }.toSet()
        assertEquals(QuizCategory.entries.map { it.key }.toSet(), categories)
        assertEquals("every question has a source", ids.size, Regex("\"s\": *\"[^\"]+").findAll(text).count())
    }

    @Test
    fun testsHaveTwentyBalancedQuestionsWithoutRepeats() {
        val generated = QuizGenerator.generate("tr", QuranMeta.turkishNames, monthsTr, EsmaCatalog.names)
        val authored = QuizCategory.entries.flatMap { c ->
            (1..25).map { i -> QuizQuestion("${c.key}_$i", c, "${c.key} soru $i?", listOf("a$i", "b$i", "c$i", "d$i"), 0, "", "kaynak", "tr", QuizOrigin.BUNDLED) }
        }
        val pool = generated + authored
        val random = Random(42)
        val first = QuizSelector.buildTest(pool, emptyList(), random)
        assertEquals(20, first.size)
        assertEquals(first.size, first.map { it.id }.toSet().size)
        assertEquals(first.size, first.map { it.prompt }.toSet().size)
        // 8 sections, 20 questions: every section gets 2 or 3.
        val perCategory = first.groupingBy { it.category }.eachCount()
        assertEquals(QuizCategory.entries.size, perCategory.size)
        assertTrue(perCategory.toString(), perCategory.values.all { it in 2..3 })
        first.forEach { assertTrue(it.isValid) }
        // The next test avoids everything that was just asked.
        val second = QuizSelector.buildTest(pool, first.map { it.id }, random)
        assertTrue(second.none { q -> first.any { it.id == q.id } })
        assertEquals(85, QuizSelector.score(17, 20))
        assertEquals(85, QuizSelector.percent(17, 20))
    }

    @Test
    fun shuffledOptionsKeepTheCorrectAnswer() {
        val q = QuizQuestion("x", QuizCategory.BASICS, "?", listOf("doğru", "y1", "y2", "y3"), 0, "", "k", "tr", QuizOrigin.BUNDLED)
        repeat(20) { seed ->
            val s = QuizSelector.shuffleOptions(q, Random(seed))
            assertEquals("doğru", s.options[s.correctIndex])
        }
    }

    @Test
    fun ramadanRotationCoversThirtyDistinctVerifiedDuas() {
        assertEquals(30, IftarDuaRotation.days.size)
        assertEquals(30, IftarDuaRotation.days.map { it.duaId }.toSet().size)
        IftarDuaRotation.days.forEach { assertNotNull(it.duaId, DuaCatalog.byId(it.duaId)) }
        assertTrue(IftarDuaRotation.forDay(1).isIftarSpecific)
        assertEquals(IftarDuaRotation.forDay(1), IftarDuaRotation.forDay(31))
    }

    @Test
    fun twelveRequiredDuaTopicsAreFilled() {
        val required = listOf("morning", "evening", "meals", "travel", "illness", "protection", "peace_patience",
            "parents", "family", "abundance", "sleep", "after_prayer")
        for (key in required) {
            val ids = DuaCategories.map[key]
            assertNotNull(key, ids)
            assertTrue("$key needs at least 2 duas", ids!!.size >= 2)
            ids.forEach { id ->
                val dua = DuaCatalog.byId(id)
                assertNotNull("$key -> $id", dua)
                // Sunnah duas carry Arabic, transliteration, Turkish meaning and a graded source.
                if (dua!!.quran.isEmpty()) {
                    assertNotNull(id, dua.arabic)
                    assertNotNull(id, dua.transliterationTr)
                    assertNotNull(id, dua.meanings["tr"])
                    assertNotNull(id, dua.hadith)
                }
            }
        }
    }

    @Test
    fun quotesRotateDaily() {
        val today = QuoteCatalog.forDay(20_000)
        val tomorrow = QuoteCatalog.forDay(20_001)
        assertEquals(5, today.size)
        assertTrue(today != tomorrow)
        assertEquals(QuoteCatalog.quotes.size, QuoteCatalog.quotes.map { it.ref }.toSet().size)
    }
}
