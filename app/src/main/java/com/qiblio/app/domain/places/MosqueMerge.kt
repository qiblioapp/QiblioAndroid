package com.qiblio.app.domain.places

import java.text.Normalizer
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One OpenStreetMap element that looks like a mosque, before de-duplication. */
data class MosqueCandidate(
    /** "node/123", "way/456", "relation/7": OSM ids are only unique per element type. */
    val osmKey: String,
    val name: String?,
    val latitude: Double,
    val longitude: Double,
    val address: String?,
    /** True for amenity=place_of_worship + religion=muslim (the most reliable tagging). */
    val taggedAsMosque: Boolean,
)

/**
 * Pure helpers for the mosque finder: which OSM tags count as a mosque, and how duplicates
 * (the same mosque mapped as a point and as a building outline) are merged.
 */
object MosqueMerge {

    /** Names that identify a mosque / masjid / prayer place in the app languages. */
    val NAME_PATTERN = Regex(
        "(cami|camii|mescit|mescid|mescidi|namazgah|musalla|mosque|masjid|masjed|moschee|mosquée|mezquita|mesquita|мечеть|مسجد|جامع|مصلى)",
        RegexOption.IGNORE_CASE,
    )

    /** Places that are tagged as Muslim places of worship in OSM but are not mosques. */
    private val NOT_A_MOSQUE = Regex("(cemevi|cem evi|türbe|turbe|tekke|dergah|dergâh)", RegexOption.IGNORE_CASE)

    fun isExcluded(name: String?, placeOfWorship: String?): Boolean =
        (name != null && NOT_A_MOSQUE.containsMatchIn(name)) || placeOfWorship.equals("cemevi", ignoreCase = true)

    fun normalizeName(name: String?): String? {
        if (name.isNullOrBlank()) return null
        val lower = name.lowercase(Locale.ROOT).replace('ı', 'i').replace('İ', 'i')
        val stripped = Normalizer.normalize(lower, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return stripped.replace(Regex("\\b(camii|cami|mescidi|mescit|mosque|masjid)\\b"), "").replace(Regex("[^\\p{L}\\p{N}]+"), "").ifBlank { null }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * 6_371_000.0 * asin(sqrt(a))
    }

    /**
     * Merges candidates that describe the same place: same OSM element, or closer than [radiusMeters]
     * with the same (normalised) name or with one of them unnamed. The better described element wins
     * (proper mosque tagging first, then a name, then an address).
     */
    fun merge(candidates: List<MosqueCandidate>, radiusMeters: Double = 70.0): List<MosqueCandidate> {
        val ranked = candidates.distinctBy { it.osmKey }.sortedWith(
            compareByDescending<MosqueCandidate> { it.taggedAsMosque }
                .thenByDescending { it.name != null }
                .thenByDescending { it.address != null },
        )
        val kept = mutableListOf<MosqueCandidate>()
        for (c in ranked) {
            val n = normalizeName(c.name)
            val duplicate = kept.any { k ->
                val near = distanceMeters(k.latitude, k.longitude, c.latitude, c.longitude) <= radiusMeters
                val kn = normalizeName(k.name)
                near && (n == null || kn == null || n == kn)
            }
            if (!duplicate) kept += c
        }
        return kept
    }
}
