package com.qiblio.app.domain.model

/**
 * Languages of the user interface. Adding a language = add an entry here, a values-xx/strings.xml
 * with every key, and an entry in res/xml/locales_config.xml (see README).
 *
 * Content editions per language come from verifiable sources:
 * - [quranTranslation]: AlQuran.cloud edition identifier (translator credited in the app)
 * - [transliteration]: AlQuran.cloud transliteration edition
 * - [hadithLanguage]: language prefix of the open Hadith API editions (null = not available)
 */
enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val isRtl: Boolean,
    val quranTranslation: String?,
    val transliteration: String?,
    val hadithLanguage: String?,
) {
    TURKISH("tr", "Türkçe", false, "tr.diyanet", "tr.transliteration", "tur"),
    ENGLISH("en", "English", false, "en.sahih", "en.transliteration", "eng"),
    ARABIC("ar", "العربية", true, "ar.muyassar", null, "ara"),
    GERMAN("de", "Deutsch", false, "de.bubenheim", "en.transliteration", null),
    FRENCH("fr", "Français", false, "fr.hamidullah", "en.transliteration", "fra"),
    SPANISH("es", "Español", false, "es.cortes", "en.transliteration", null),
    RUSSIAN("ru", "Русский", false, "ru.kuliev", "ru.transliteration", "rus"),
    URDU("ur", "اردو", true, "ur.jalandhry", "en.transliteration", "urd"),
    INDONESIAN("id", "Bahasa Indonesia", false, "id.indonesian", "en.transliteration", "ind"),
    MALAY("ms", "Bahasa Melayu", false, "ms.basmeih", "en.transliteration", null),
    PERSIAN("fa", "فارسی", true, "fa.fooladvand", "en.transliteration", null),
    BENGALI("bn", "বাংলা", false, "bn.bengali", "en.transliteration", "ben");

    companion object {
        val DEFAULT = ENGLISH

        /** Accepts BCP-47 tags and legacy Android codes ("in" for Indonesian). */
        fun fromTag(tag: String?): AppLanguage? {
            if (tag.isNullOrBlank()) return null
            val language = tag.substringBefore('-').substringBefore('_').lowercase()
            val normalized = if (language == "in") "id" else language
            return entries.firstOrNull { it.tag == normalized }
        }
    }
}

/** Quran translation editions offered in settings (identifier -> translator, language tag). */
data class TranslationEdition(val identifier: String, val translator: String, val languageTag: String)

object TranslationCatalog {
    val editions: List<TranslationEdition> = listOf(
        TranslationEdition("tr.diyanet", "Diyanet İşleri", "tr"),
        TranslationEdition("tr.vakfi", "Diyanet Vakfı", "tr"),
        TranslationEdition("tr.yazir", "Elmalılı Hamdi Yazır", "tr"),
        TranslationEdition("tr.ates", "Süleyman Ateş", "tr"),
        TranslationEdition("tr.golpinarli", "Abdülbaki Gölpınarlı", "tr"),
        TranslationEdition("tr.yildirim", "Suat Yıldırım", "tr"),
        TranslationEdition("en.sahih", "Saheeh International", "en"),
        TranslationEdition("en.pickthall", "Mohammed Marmaduke William Pickthall", "en"),
        TranslationEdition("en.yusufali", "Abdullah Yusuf Ali", "en"),
        TranslationEdition("en.asad", "Muhammad Asad", "en"),
        TranslationEdition("ar.muyassar", "التفسير الميسر", "ar"),
        TranslationEdition("de.bubenheim", "Bubenheim & Elyas", "de"),
        TranslationEdition("de.aburida", "Abu Rida Muhammad ibn Ahmad ibn Rassoul", "de"),
        TranslationEdition("fr.hamidullah", "Muhammad Hamidullah", "fr"),
        TranslationEdition("es.cortes", "Julio Cortes", "es"),
        TranslationEdition("es.garcia", "Muhammad Isa García", "es"),
        TranslationEdition("ru.kuliev", "Эльмир Кулиев", "ru"),
        TranslationEdition("ru.osmanov", "Магомед-Нури Османов", "ru"),
        TranslationEdition("ur.jalandhry", "Fateh Muhammad Jalandhry", "ur"),
        TranslationEdition("ur.junagarhi", "Muhammad Junagarhi", "ur"),
        TranslationEdition("id.indonesian", "Kementerian Agama Republik Indonesia", "id"),
        TranslationEdition("ms.basmeih", "Abdullah Muhammad Basmeih", "ms"),
        TranslationEdition("fa.fooladvand", "Mohammad Mahdi Fooladvand", "fa"),
        TranslationEdition("fa.makarem", "Naser Makarem Shirazi", "fa"),
        TranslationEdition("bn.bengali", "Muhiuddin Khan", "bn"),
    )

    val transliterations: List<TranslationEdition> = listOf(
        TranslationEdition("tr.transliteration", "Çeviriyazı (Muhammet Abay)", "tr"),
        TranslationEdition("en.transliteration", "Transliteration", "en"),
        TranslationEdition("ru.transliteration", "Транслитерация", "ru"),
    )

    fun find(identifier: String?): TranslationEdition? =
        (editions + transliterations).firstOrNull { it.identifier == identifier }
}
