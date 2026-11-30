package com.qiblio.app.domain.model

/** Hadith collections used by the app, with the identifiers of the open Hadith API (fawazahmed0). */
enum class HadithCollection(val apiKey: String) {
    BUKHARI("bukhari"),
    MUSLIM("muslim"),
    ABU_DAWUD("abudawud"),
    TIRMIDHI("tirmidhi"),
    NAWAWI("nawawi"),
}

/** Authenticity grade as reported by the source / graders. */
enum class HadithGrade { SAHIH, HASAN }

/** Exact, verifiable reference of a narration. */
data class HadithSource(
    val collection: HadithCollection,
    val number: Int,
    val grade: HadithGrade,
    /** Who graded it (empty for Sahih al-Bukhari, whose narrations are accepted as sahih). */
    val graders: String = "",
)

data class QuranRef(val surah: Int, val fromAyah: Int, val toAyah: Int = fromAyah)

enum class DuaGroup { QURAN, SUNNAH, DHIKR }

/** When a supplication is usually read; labels are localised in strings.xml. */
enum class DuaOccasion {
    ANY, AFTER_PRAYER, MORNING_EVENING, SLEEP, WAKING, EATING, AFTER_EATING,
    MOSQUE_ENTER, MOSQUE_LEAVE, DISTRESS, FORGIVENESS, ADHAN, RAMADAN, NIGHT, PROTECTION,
}

/**
 * A supplication / remembrance.
 *
 * - When [quran] is not null the Arabic text, transliteration and meaning are read from the
 *   downloaded Quran database (Tanzil text), never from source code.
 * - Otherwise [arabic] comes from an authenticated hadith given in [hadith]; [meanings] holds
 *   reviewed meanings per language code. Missing languages are shown with an explicit notice.
 */
data class Dua(
    val id: String,
    val group: DuaGroup,
    val occasion: DuaOccasion = DuaOccasion.ANY,
    val quran: List<QuranRef> = emptyList(),
    val arabic: String? = null,
    val transliterationTr: String? = null,
    val transliterationEn: String? = null,
    val meanings: Map<String, String> = emptyMap(),
    val hadith: HadithSource? = null,
    val repeatCount: Int? = null,
) {
    val isQuranic: Boolean get() = quran.isNotEmpty() && arabic == null
}

data class EsmaName(
    val number: Int,
    val arabic: String,
    val transliterationTr: String,
    val transliterationEn: String,
    val meaningTr: String,
    val meaningEn: String,
)

enum class ReciterKind { RECITATION, TRANSLATION }

data class Reciter(
    val id: String,
    val name: String,
    val arabicName: String?,
    val kind: ReciterKind,
    val languageTag: String,
)

/** A preset for the digital tasbih. */
data class DhikrPreset(
    val id: String,
    val arabic: String,
    val transliterationTr: String,
    val transliterationEn: String,
    val target: Int,
    val sourceDuaId: String?,
)

data class City(
    val id: String,
    val name: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
)
