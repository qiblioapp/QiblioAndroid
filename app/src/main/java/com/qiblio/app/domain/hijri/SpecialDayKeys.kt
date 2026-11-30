package com.qiblio.app.domain.hijri

/**
 * Maps the "key" field of a "special day" item written in the admin panel
 * (e.g. "kadir", "regaip") to the special day the app calculates. Turkish keys are used by
 * the panel's starter content; common English spellings are accepted too.
 */
object SpecialDayKeys {
    private val aliases: Map<String, IslamicDayType> = buildMap {
        fun add(type: IslamicDayType, vararg keys: String) = keys.forEach { put(it, type) }
        add(IslamicDayType.RAGHAIB, "regaip", "raghaib", "ragaib")
        add(IslamicDayType.ISRA_MIRAJ, "mirac", "miraj", "isra_miraj", "isra_mirac")
        add(IslamicDayType.BARAAH, "berat", "baraah", "barat", "laylat_al_baraah")
        add(IslamicDayType.RAMADAN_START, "ramazan", "ramadan", "ramadan_start", "ramazan_baslangici")
        add(IslamicDayType.QADR, "kadir", "qadr", "laylat_al_qadr")
        add(IslamicDayType.EID_AL_FITR, "ramazan_bayrami", "eid_al_fitr", "fitr")
        add(IslamicDayType.ARAFAH, "arefe", "arafah", "arafa")
        add(IslamicDayType.EID_AL_ADHA, "kurban_bayrami", "eid_al_adha", "adha")
        add(IslamicDayType.HIJRI_NEW_YEAR, "hicri_yilbasi", "hijri_new_year", "muharram")
        add(IslamicDayType.ASHURA, "asure", "ashura")
        add(IslamicDayType.MAWLID, "mevlid", "mawlid", "mevlid_kandili")
    }

    fun typeOf(key: String?): IslamicDayType? {
        val normalized = key?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
        return aliases[normalized]
    }
}
