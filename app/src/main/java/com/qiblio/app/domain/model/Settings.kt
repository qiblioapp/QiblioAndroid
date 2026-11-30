package com.qiblio.app.domain.model

import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.prayer.PrayerParams

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Notification sound for prayer alerts. Each mode maps to its own notification channel. */
/** Prayer alert sound. [QIBLIO] is the app's own 4-second chime (res/raw/qiblio_chime). */
enum class SoundMode { DEFAULT, ALARM, VIBRATE, SILENT, CUSTOM, QIBLIO }

data class SavedLocation(
    val name: String,
    val countryCode: String?,
    val latitude: Double,
    val longitude: Double,
    val zoneId: String,
    val isGps: Boolean,
    val region: String? = null,
)

data class NotificationPrefs(
    val enabled: Set<Prayer> = DEFAULT_ENABLED,
    val soundMode: SoundMode = SoundMode.DEFAULT,
    val customSoundUri: String? = null,
    val preReminderMinutes: Int = 0,
    val friday: Boolean = true,
    val sahur: Boolean = false,
    val iftar: Boolean = false,
    /** Kandil nights, Eids and other special days. */
    val specialDays: Boolean = true,
    /** Ongoing notification with a live countdown to the next prayer time (opt-in). */
    val countdown: Boolean = false,
    /** Silent hourly verse notification, also visible on the lock screen (opt-in). */
    val hourlyVerse: Boolean = false,
) {
    companion object {
        val DEFAULT_ENABLED: Set<Prayer> = setOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        val PRE_REMINDER_OPTIONS: List<Int> = listOf(0, 5, 10, 15, 20, 30, 45)
    }
}

data class QuranPrefs(
    val translationEdition: String,
    val secondaryEdition: String?,
    val transliterationEdition: String?,
    val showTransliteration: Boolean = true,
    val showTranslation: Boolean = true,
    val arabicScale: Float = 1f,
    val translationScale: Float = 1f,
    val nightMode: Boolean = false,
    val reciterId: String,
    val playbackSpeed: Float = 1f,
    val useQuranFont: Boolean = false,
)

data class AppSettings(
    val language: AppLanguage,
    val languageChosen: Boolean,
    val themeMode: ThemeMode,
    val onboardingDone: Boolean,
    val location: SavedLocation?,
    val prayerParams: PrayerParams,
    val methodChosenManually: Boolean,
    val hijriOffset: Int,
    val notifications: NotificationPrefs,
    val quran: QuranPrefs,
)

data class TasbihState(
    val presetId: String = "p_subhanallah",
    val count: Int = 0,
    val target: Int = 33,
    val rounds: Int = 0,
    val total: Long = 0,
    val vibrate: Boolean = true,
)

/** Items of the personal worship tracker. */
enum class WorshipItem { FAJR, DHUHR, ASR, MAGHRIB, ISHA, QURAN, FASTING, DHIKR, CHARITY }
