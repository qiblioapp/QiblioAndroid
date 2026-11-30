package com.qiblio.app

import com.qiblio.app.domain.learning.CurriculumOutline
import com.qiblio.app.domain.learning.Madhhab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurriculumOutlineTest {

    @Test
    fun outlineMatchesTheSpecification() {
        assertEquals(25, CurriculumOutline.prophets.size)
        assertEquals((1..25).toList(), CurriculumOutline.prophets.map { it.order })
        assertEquals("pro_01_adem", CurriculumOutline.prophets.first().lessonId)
        assertEquals("pro_25_muhammed", CurriculumOutline.prophets.last().lessonId)
        assertEquals(17, CurriculumOutline.prophetHeadings.size)
        assertEquals(20, CurriculumOutline.siyerMekke.size)
        assertEquals(18, CurriculumOutline.siyerMedine.size)
        assertEquals(23, CurriculumOutline.ilmihalTopics.size)
        assertEquals(4, Madhhab.entries.size)
        assertEquals(4, CurriculumOutline.caliphs.size)
        assertEquals(16, CurriculumOutline.caliphHeadings.size)
        val keys = (CurriculumOutline.siyerMekke + CurriculumOutline.siyerMedine + CurriculumOutline.ilmihalTopics).map { it.key }
        assertTrue("ASCII keys", keys.all { k -> k.all { it in 'a'..'z' || it == '_' } })
        assertEquals(keys.size, keys.toSet().size + (CurriculumOutline.siyerMekke.map { it.key }.toSet() intersect CurriculumOutline.siyerMedine.map { it.key }.toSet()).size)
        assertTrue(CurriculumOutline.commonIlmihalTopics.all { t -> CurriculumOutline.ilmihalTopics.any { it.key == t } })
        assertEquals("ilm_shafii_abdest", CurriculumOutline.ilmihalLessonId(Madhhab.SHAFII, "abdest"))
    }

    @Test
    fun missingHeadingsAreDetected() {
        val body = "Giriş\n\n## Adı ve bilinen diğer isimleri\nmetin\n\n## Kur’an'da geçtiği ayetler\n- Bakara 2:30"
        val missing = CurriculumOutline.missingHeadings(body, CurriculumOutline.prophetHeadings, alsoPresent = setOf("Güvenilir kaynakça"))
        assertEquals(14, missing.size)
        assertTrue("Yaşadığı dönem" in missing)
        assertTrue("Kur'an'da geçtiği ayetler" !in missing)
    }
}
