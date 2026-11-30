package com.qiblio.app.data.catalog

import com.qiblio.app.domain.model.Reciter
import com.qiblio.app.domain.model.ReciterKind

/**
 * Verse-by-verse audio editions served by the Islamic Network CDN (cdn.islamic.network,
 * ayah files originally from EveryAyah). Exact file URLs are always taken from the API response.
 * Recitations remain the copyright of their reciters.
 */
object ReciterCatalog {
    val reciters: List<Reciter> = listOf(
        Reciter("ar.alafasy", "Mishary Rashid Alafasy", "مشاري راشد العفاسي", ReciterKind.RECITATION, "ar"),
        Reciter("ar.abdulbasitmurattal", "Abdul Basit Abdus-Samad (Murattal)", "عبد الباسط عبد الصمد", ReciterKind.RECITATION, "ar"),
        Reciter("ar.husary", "Mahmoud Khalil Al-Husary", "محمود خليل الحصري", ReciterKind.RECITATION, "ar"),
        Reciter("ar.husarymujawwad", "Mahmoud Khalil Al-Husary (Mujawwad)", "محمود خليل الحصري (مجود)", ReciterKind.RECITATION, "ar"),
        Reciter("ar.minshawi", "Mohamed Siddiq Al-Minshawi", "محمد صديق المنشاوي", ReciterKind.RECITATION, "ar"),
        Reciter("ar.mahermuaiqly", "Maher Al-Muaiqly", "ماهر المعيقلي", ReciterKind.RECITATION, "ar"),
        Reciter("ar.abdurrahmaansudais", "Abdurrahman As-Sudais", "عبد الرحمن السديس", ReciterKind.RECITATION, "ar"),
        Reciter("ar.saoodshuraym", "Saud Ash-Shuraim", "سعود الشريم", ReciterKind.RECITATION, "ar"),
        Reciter("ar.hudhaify", "Ali Al-Hudhaifi", "علي الحذيفي", ReciterKind.RECITATION, "ar"),
        Reciter("ar.muhammadayyoub", "Muhammad Ayyub", "محمد أيوب", ReciterKind.RECITATION, "ar"),
        Reciter("ar.muhammadjibreel", "Muhammad Jibreel", "محمد جبريل", ReciterKind.RECITATION, "ar"),
        Reciter("ar.shaatree", "Abu Bakr Ash-Shatri", "أبو بكر الشاطري", ReciterKind.RECITATION, "ar"),
        Reciter("ar.ahmedajamy", "Ahmed ibn Ali Al-Ajamy", "أحمد بن علي العجمي", ReciterKind.RECITATION, "ar"),
        Reciter("ar.hanirifai", "Hani Ar-Rifai", "هاني الرفاعي", ReciterKind.RECITATION, "ar"),
        Reciter("ar.abdullahbasfar", "Abdullah Basfar", "عبد الله بصفر", ReciterKind.RECITATION, "ar"),
        Reciter("tr.vakfi-audio", "Türkçe meal (Diyanet Vakfı)", null, ReciterKind.TRANSLATION, "tr"),
        Reciter("en.walk", "English translation (Ibrahim Walk)", null, ReciterKind.TRANSLATION, "en"),
        Reciter("ur.khan", "Urdu translation (Shamshad Ali Khan)", null, ReciterKind.TRANSLATION, "ur"),
        Reciter("fr.leclerc", "Traduction française (Youssouf Leclerc)", null, ReciterKind.TRANSLATION, "fr"),
        Reciter("ru.kuliev-audio", "Русский перевод (Эльмир Кулиев)", null, ReciterKind.TRANSLATION, "ru"),
        Reciter("fa.hedayatfarfooladvand", "ترجمه فارسی (فولادوند)", null, ReciterKind.TRANSLATION, "fa"),
    )

    const val DEFAULT_ID = "ar.alafasy"

    fun byId(id: String?): Reciter = reciters.firstOrNull { it.id == id } ?: reciters.first()
}
