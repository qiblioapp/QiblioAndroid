package com.qiblio.app.data.catalog

import com.qiblio.app.domain.model.QuranRef

/**
 * One supplication for every day of Ramadan, shown in the imsakiye.
 *
 * Only one narration is specifically an iftar supplication with an acceptable chain:
 * "Zehebe'z-zamau..." (Abu Dawud 2357, graded hasan) — it is day 1 and is also shown on every day
 * as the iftar dua. The other days rotate verified supplications of the catalogue (Quranic duas and
 * authenticated hadith); the app labels them honestly as general supplications, not iftar-specific
 * narrations. Weak or unsourced "iftar duas" are deliberately not included.
 */
object IftarDuaRotation {
    const val IFTAR_SUNNAH_ID = "s_iftar"

    data class Day(val day: Int, val duaId: String) {
        val quran: QuranRef? get() = DuaCatalog.byId(duaId)?.quran?.firstOrNull()
        val isIftarSpecific: Boolean get() = duaId == IFTAR_SUNNAH_ID
    }

    private val order = listOf(
        IFTAR_SUNNAH_ID, "q_2_201", "q_2_286", "q_3_8", "q_3_16", "q_3_147", "q_3_193", "q_7_23", "q_14_40", "q_17_24",
        "q_20_114", "q_21_87", "q_23_118", "q_25_74", "q_28_24", "q_46_15", "q_59_10", "q_66_8", "q_2_127", "q_2_250",
        "s_sayyid_istighfar", "q_3_53", "q_7_126", "q_10_85", "q_12_101", "q_18_10", "s_laylat_al_qadr", "q_20_25", "q_23_97", "q_25_65",
    )

    val days: List<Day> = order.mapIndexed { i, id -> Day(i + 1, id) }

    fun forDay(dayOfRamadan: Int): Day = days[((dayOfRamadan - 1).coerceAtLeast(0)) % days.size]
}
