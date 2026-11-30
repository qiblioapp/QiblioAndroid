package com.qiblio.app

import com.qiblio.app.domain.places.MosqueCandidate
import com.qiblio.app.domain.places.MosqueMerge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MosqueMergeTest {

    private fun c(key: String, name: String?, lat: Double, lon: Double, tagged: Boolean = true, address: String? = null) =
        MosqueCandidate(key, name, lat, lon, address, tagged)

    @Test
    fun pointAndOutlineOfTheSameMosqueAreMerged() {
        val merged = MosqueMerge.merge(
            listOf(
                c("way/10", "Süleymaniye Camii", 41.01610, 28.96400, tagged = false),
                c("node/77", "SÜLEYMANİYE CAMİ", 41.01620, 28.96410, tagged = true),
            ),
        )
        assertEquals(1, merged.size)
        assertEquals("node/77", merged.single().osmKey) // properly tagged element wins
    }

    @Test
    fun unnamedBuildingNextToANamedMosqueIsMerged() {
        val merged = MosqueMerge.merge(listOf(c("node/1", "Merkez Camii", 39.0, 35.0), c("way/2", null, 39.0001, 35.0001, tagged = false)))
        assertEquals(1, merged.size)
        assertEquals("Merkez Camii", merged.single().name)
    }

    @Test
    fun differentMosquesCloseToEachOtherAreKept() {
        val merged = MosqueMerge.merge(listOf(c("node/1", "Yeni Camii", 41.0, 29.0), c("node/2", "Rüstem Paşa Camii", 41.0003, 29.0)))
        assertEquals(2, merged.size)
    }

    @Test
    fun sameNumericIdOfDifferentElementTypesIsNotADuplicate() {
        val merged = MosqueMerge.merge(listOf(c("node/5", "A Camii", 41.0, 29.0), c("way/5", "B Camii", 40.0, 30.0)))
        assertEquals(2, merged.size)
    }

    @Test
    fun namesAndExclusions() {
        assertTrue(MosqueMerge.NAME_PATTERN.containsMatchIn("Kocatepe Camii"))
        assertTrue(MosqueMerge.NAME_PATTERN.containsMatchIn("Masjid Al-Noor"))
        assertTrue(MosqueMerge.NAME_PATTERN.containsMatchIn("مسجد النور"))
        assertFalse(MosqueMerge.NAME_PATTERN.containsMatchIn("Belediye Parkı"))
        assertTrue(MosqueMerge.isExcluded("Şahkulu Cemevi", null))
        assertTrue(MosqueMerge.isExcluded(null, "cemevi"))
        assertFalse(MosqueMerge.isExcluded("Eyüp Sultan Camii", null))
        assertEquals(MosqueMerge.normalizeName("Eyüp Sultan Camii"), MosqueMerge.normalizeName("EYÜP SULTAN CAMİ"))
    }
}
