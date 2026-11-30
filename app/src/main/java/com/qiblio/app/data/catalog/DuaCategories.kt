package com.qiblio.app.data.catalog

/**
 * Topic categories ("Konulara Göre Dualar") mapped onto the verified catalogue: every entry has
 * Arabic text (Quranic duas from the Tanzil database), transliteration, meaning, source and grade.
 * The first twelve keys are the required topics; "prophets" and "daily_life" are kept from v2.
 */
object DuaCategories {
    val map: Map<String, List<String>> = linkedMapOf(
        "morning" to listOf("s_protection_morning_evening", "s_sayyid_istighfar", "s_waking", "s_three_quls"),
        "evening" to listOf("s_protection_morning_evening", "s_three_quls", "s_last_two_baqarah", "s_sayyid_istighfar"),
        "meals" to listOf("s_before_eating", "s_after_eating", "s_iftar"),
        "travel" to listOf("q_43_13", "s_travel_return", "q_23_29", "q_17_80"),
        "illness" to listOf("s_healing_visit", "s_healing_seven", "q_21_83", "d_istirja"),
        "protection" to listOf("q_23_97", "d_ayat_al_kursi", "s_three_quls", "d_hasbunallah", "d_hasbiyallah"),
        "peace_patience" to listOf("q_2_250", "s_worry", "s_distress", "q_21_87", "q_20_25", "q_3_8"),
        "parents" to listOf("q_17_24", "q_14_40", "q_71_28", "q_46_15"),
        "family" to listOf("q_25_74", "q_14_40", "q_3_38", "q_37_100", "q_46_15"),
        "abundance" to listOf("q_2_201", "q_28_24", "q_5_114", "q_23_29"),
        "sleep" to listOf("s_sleep", "s_last_two_baqarah", "s_three_quls", "d_ayat_al_kursi"),
        "after_prayer" to listOf("s_after_prayer_salam", "d_tasbihat", "s_after_prayer_help", "d_ayat_al_kursi", "d_tahlil", "d_istighfar"),
        "prophets" to listOf("q_7_23", "q_11_47", "q_71_28", "q_2_127", "q_2_128", "q_14_40", "q_26_83", "q_60_4", "q_37_100",
            "q_12_101", "q_20_25", "q_28_16", "q_28_24", "q_21_83", "q_21_87", "q_21_89", "q_3_38", "q_27_19"),
        "daily_life" to listOf("s_mosque_enter", "s_mosque_leave", "s_after_adhan", "d_hawqala", "d_two_words",
            "d_subhanallahi_wa_bihamdihi", "q_17_24", "q_20_114", "q_25_74", "q_2_201"),
    )
}
