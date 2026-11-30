package com.qiblio.app.ui.common

import androidx.annotation.StringRes
import com.qiblio.app.R
import com.qiblio.app.data.repository.Surah
import com.qiblio.app.domain.hijri.IslamicDayType
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.DuaOccasion
import com.qiblio.app.domain.model.HadithCollection
import com.qiblio.app.domain.model.HadithGrade
import com.qiblio.app.domain.model.SoundMode
import com.qiblio.app.domain.model.ThemeMode
import com.qiblio.app.domain.model.WorshipItem
import com.qiblio.app.domain.prayer.AsrMethod
import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.HighLatitudeRule
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.quran.QuranMeta

@StringRes
fun Prayer.labelRes(): Int = when (this) {
    Prayer.FAJR -> R.string.prayer_fajr
    Prayer.SUNRISE -> R.string.prayer_sunrise
    Prayer.DHUHR -> R.string.prayer_dhuhr
    Prayer.ASR -> R.string.prayer_asr
    Prayer.MAGHRIB -> R.string.prayer_maghrib
    Prayer.ISHA -> R.string.prayer_isha
}

@StringRes
fun CalculationMethod.labelRes(): Int = when (this) {
    CalculationMethod.DIYANET -> R.string.method_diyanet
    CalculationMethod.MUSLIM_WORLD_LEAGUE -> R.string.method_mwl
    CalculationMethod.UMM_AL_QURA -> R.string.method_umm_al_qura
    CalculationMethod.EGYPTIAN -> R.string.method_egyptian
    CalculationMethod.KARACHI -> R.string.method_karachi
    CalculationMethod.ISNA -> R.string.method_isna
    CalculationMethod.DUBAI -> R.string.method_dubai
    CalculationMethod.QATAR -> R.string.method_qatar
    CalculationMethod.KUWAIT -> R.string.method_kuwait
    CalculationMethod.SINGAPORE -> R.string.method_singapore
    CalculationMethod.JAKIM -> R.string.method_jakim
    CalculationMethod.KEMENAG -> R.string.method_kemenag
    CalculationMethod.TEHRAN -> R.string.method_tehran
    CalculationMethod.JAFARI -> R.string.method_jafari
    CalculationMethod.FRANCE_UOIF -> R.string.method_france
    CalculationMethod.RUSSIA -> R.string.method_russia
}

@StringRes
fun AsrMethod.labelRes(): Int = when (this) {
    AsrMethod.STANDARD -> R.string.asr_standard
    AsrMethod.HANAFI -> R.string.asr_hanafi
}

@StringRes
fun HighLatitudeRule.labelRes(): Int = when (this) {
    HighLatitudeRule.NONE -> R.string.highlat_none
    HighLatitudeRule.MIDDLE_OF_NIGHT -> R.string.highlat_middle
    HighLatitudeRule.SEVENTH_OF_NIGHT -> R.string.highlat_seventh
    HighLatitudeRule.ANGLE_BASED -> R.string.highlat_angle
}

@StringRes
fun IslamicDayType.labelRes(): Int = when (this) {
    IslamicDayType.HIJRI_NEW_YEAR -> R.string.day_hijri_new_year
    IslamicDayType.ASHURA -> R.string.day_ashura
    IslamicDayType.MAWLID -> R.string.day_mawlid
    IslamicDayType.RAGHAIB -> R.string.day_raghaib
    IslamicDayType.ISRA_MIRAJ -> R.string.day_isra_miraj
    IslamicDayType.BARAAH -> R.string.day_baraah
    IslamicDayType.RAMADAN_START -> R.string.day_ramadan_start
    IslamicDayType.QADR -> R.string.day_qadr
    IslamicDayType.EID_AL_FITR -> R.string.day_eid_fitr
    IslamicDayType.ARAFAH -> R.string.day_arafah
    IslamicDayType.EID_AL_ADHA -> R.string.day_eid_adha
}

@StringRes
fun DuaOccasion.labelRes(): Int = when (this) {
    DuaOccasion.ANY -> R.string.occasion_any
    DuaOccasion.AFTER_PRAYER -> R.string.occasion_after_prayer
    DuaOccasion.MORNING_EVENING -> R.string.occasion_morning_evening
    DuaOccasion.SLEEP -> R.string.occasion_sleep
    DuaOccasion.WAKING -> R.string.occasion_waking
    DuaOccasion.EATING -> R.string.occasion_eating
    DuaOccasion.AFTER_EATING -> R.string.occasion_after_eating
    DuaOccasion.MOSQUE_ENTER -> R.string.occasion_mosque_enter
    DuaOccasion.MOSQUE_LEAVE -> R.string.occasion_mosque_leave
    DuaOccasion.DISTRESS -> R.string.occasion_distress
    DuaOccasion.FORGIVENESS -> R.string.occasion_forgiveness
    DuaOccasion.ADHAN -> R.string.occasion_adhan
    DuaOccasion.RAMADAN -> R.string.occasion_ramadan
    DuaOccasion.NIGHT -> R.string.occasion_night
    DuaOccasion.PROTECTION -> R.string.occasion_protection
}

@StringRes
fun HadithCollection.labelRes(): Int = when (this) {
    HadithCollection.BUKHARI -> R.string.collection_bukhari
    HadithCollection.MUSLIM -> R.string.collection_muslim
    HadithCollection.ABU_DAWUD -> R.string.collection_abu_dawud
    HadithCollection.TIRMIDHI -> R.string.collection_tirmidhi
    HadithCollection.NAWAWI -> R.string.collection_nawawi
}

@StringRes
fun HadithGrade.labelRes(): Int = when (this) {
    HadithGrade.SAHIH -> R.string.grade_sahih
    HadithGrade.HASAN -> R.string.grade_hasan
}

@StringRes
fun SoundMode.labelRes(): Int = when (this) {
    SoundMode.DEFAULT -> R.string.sound_default
    SoundMode.ALARM -> R.string.sound_alarm
    SoundMode.VIBRATE -> R.string.sound_vibrate
    SoundMode.SILENT -> R.string.sound_silent
    SoundMode.CUSTOM -> R.string.sound_custom
    SoundMode.QIBLIO -> R.string.sound_qiblio
}

@StringRes
fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@StringRes
fun WorshipItem.labelRes(): Int = when (this) {
    WorshipItem.FAJR -> R.string.prayer_fajr
    WorshipItem.DHUHR -> R.string.prayer_dhuhr
    WorshipItem.ASR -> R.string.prayer_asr
    WorshipItem.MAGHRIB -> R.string.prayer_maghrib
    WorshipItem.ISHA -> R.string.prayer_isha
    WorshipItem.QURAN -> R.string.worship_quran
    WorshipItem.FASTING -> R.string.worship_fasting
    WorshipItem.DHIKR -> R.string.worship_dhikr
    WorshipItem.CHARITY -> R.string.worship_charity
}

/** Surah name in the user's language: Turkish spelling, Arabic script, or the source transliteration. */
fun surahDisplayName(surah: Surah, language: AppLanguage): String = surahDisplayName(surah.number, surah.nameLatin, surah.nameArabic, language)

fun surahDisplayName(number: Int, latin: String?, arabic: String?, language: AppLanguage): String = when {
    language == AppLanguage.TURKISH -> QuranMeta.turkishNames[number - 1]
    language.isRtl && !arabic.isNullOrBlank() -> arabic
    !latin.isNullOrBlank() -> latin
    else -> number.toString()
}
