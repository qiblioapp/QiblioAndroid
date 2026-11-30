package com.qiblio.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.qiblio.app.data.catalog.ReciterCatalog
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.NotificationPrefs
import com.qiblio.app.domain.model.QuranPrefs
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.model.SoundMode
import com.qiblio.app.domain.model.TasbihState
import com.qiblio.app.domain.model.ThemeMode
import com.qiblio.app.domain.prayer.AsrMethod
import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.HighLatitudeRule
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.prayer.PrayerAdjustments
import com.qiblio.app.domain.prayer.PrayerParams
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "qiblio_settings")

/**
 * All user settings, persisted with Jetpack DataStore (survives restarts and reboots).
 * No personal data leaves the device; the location is stored only locally.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val store = context.settingsStore

    private object K {
        val LANGUAGE = stringPreferencesKey("language")
        val LANGUAGE_CHOSEN = booleanPreferencesKey("language_chosen")
        val THEME = stringPreferencesKey("theme")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")

        val LOC_NAME = stringPreferencesKey("loc_name")
        val LOC_REGION = stringPreferencesKey("loc_region")
        val LOC_COUNTRY = stringPreferencesKey("loc_country")
        val LOC_LAT = doublePreferencesKey("loc_lat")
        val LOC_LNG = doublePreferencesKey("loc_lng")
        val LOC_ZONE = stringPreferencesKey("loc_zone")
        val LOC_GPS = booleanPreferencesKey("loc_gps")

        val METHOD = stringPreferencesKey("method")
        val METHOD_MANUAL = booleanPreferencesKey("method_manual")
        val ASR = stringPreferencesKey("asr")
        val HIGH_LAT = stringPreferencesKey("high_lat")
        val ADJ_FAJR = intPreferencesKey("adj_fajr")
        val ADJ_SUNRISE = intPreferencesKey("adj_sunrise")
        val ADJ_DHUHR = intPreferencesKey("adj_dhuhr")
        val ADJ_ASR = intPreferencesKey("adj_asr")
        val ADJ_MAGHRIB = intPreferencesKey("adj_maghrib")
        val ADJ_ISHA = intPreferencesKey("adj_isha")
        val HIJRI_OFFSET = intPreferencesKey("hijri_offset")

        val NOTIF_ENABLED = stringSetPreferencesKey("notif_enabled")
        val NOTIF_SOUND = stringPreferencesKey("notif_sound")
        val NOTIF_CUSTOM_URI = stringPreferencesKey("notif_custom_uri")
        val NOTIF_PRE = intPreferencesKey("notif_pre_minutes")
        val NOTIF_FRIDAY = booleanPreferencesKey("notif_friday")
        val NOTIF_SAHUR = booleanPreferencesKey("notif_sahur")
        val NOTIF_IFTAR = booleanPreferencesKey("notif_iftar")
        val NOTIF_SPECIAL = booleanPreferencesKey("notif_special_days")
        val WORLD_CITIES = stringPreferencesKey("world_cities")
        val REGION = stringPreferencesKey("region")
        val NOTIF_COUNTDOWN = booleanPreferencesKey("notif_countdown")
        val NOTIF_HOURLY_VERSE = booleanPreferencesKey("notif_hourly_verse")

        val Q_TRANSLATION = stringPreferencesKey("q_translation")
        val Q_SECONDARY = stringPreferencesKey("q_secondary")
        val Q_SHOW_TRANSLIT = booleanPreferencesKey("q_show_translit")
        val Q_SHOW_TRANSLATION = booleanPreferencesKey("q_show_translation")
        val Q_ARABIC_SCALE = floatPreferencesKey("q_arabic_scale")
        val Q_TRANSLATION_SCALE = floatPreferencesKey("q_translation_scale")
        val Q_NIGHT = booleanPreferencesKey("q_night")
        val Q_RECITER = stringPreferencesKey("q_reciter")
        val Q_SPEED = floatPreferencesKey("q_speed")
        val Q_FONT = booleanPreferencesKey("q_quran_font")

        val T_PRESET = stringPreferencesKey("t_preset")
        val T_COUNT = intPreferencesKey("t_count")
        val T_TARGET = intPreferencesKey("t_target")
        val T_ROUNDS = intPreferencesKey("t_rounds")
        val T_TOTAL = longPreferencesKey("t_total")
        val T_VIBRATE = booleanPreferencesKey("t_vibrate")
    }

    private val safeData: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val settings: Flow<AppSettings> = safeData.map { it.toSettings() }.distinctUntilChanged()

    val tasbih: Flow<TasbihState> = safeData.map { it.toTasbih() }.distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    /** Cities of the world-clock list (CityCatalog ids, in the user's order). Default: Makkah. */
    val worldCities: Flow<List<String>> = safeData.map { p ->
        p[K.WORLD_CITIES]?.split('|')?.filter { it.isNotBlank() } ?: listOf("sa_makkah")
    }.distinctUntilChanged()

    suspend fun setWorldCities(ids: List<String>) = store.edit { it[K.WORLD_CITIES] = ids.distinct().joinToString("|") }

    /** Optional region for date, time and number formats (BCP-47 region, e.g. "SA" for ar-SA); null = language default. */
    val region: Flow<String?> = safeData.map { it[K.REGION]?.takeIf { r -> r.isNotBlank() } }.distinctUntilChanged()

    suspend fun setRegion(region: String?) = store.edit { if (region.isNullOrBlank()) it.remove(K.REGION) else it[K.REGION] = region }

    private fun Preferences.toSettings(): AppSettings {
        val language = this[K.LANGUAGE]?.let { AppLanguage.fromTag(it) }
            ?: AppLanguage.fromTag(Locale.getDefault().language)
            ?: AppLanguage.DEFAULT

        val lat = this[K.LOC_LAT]
        val lng = this[K.LOC_LNG]
        val location = if (lat != null && lng != null) {
            SavedLocation(
                name = this[K.LOC_NAME].orEmpty(),
                countryCode = this[K.LOC_COUNTRY],
                latitude = lat,
                longitude = lng,
                zoneId = this[K.LOC_ZONE] ?: java.time.ZoneId.systemDefault().id,
                isGps = this[K.LOC_GPS] ?: false,
                region = this[K.LOC_REGION],
            )
        } else {
            null
        }

        val method = CalculationMethod.fromName(this[K.METHOD])
            ?: CalculationMethod.defaultForCountry(location?.countryCode)
        val params = PrayerParams(
            method = method,
            asrMethod = AsrMethod.entries.firstOrNull { it.name == this[K.ASR] } ?: AsrMethod.STANDARD,
            highLatitudeRule = HighLatitudeRule.entries.firstOrNull { it.name == this[K.HIGH_LAT] }
                ?: HighLatitudeRule.ANGLE_BASED,
            userAdjustments = PrayerAdjustments(
                fajr = this[K.ADJ_FAJR] ?: 0,
                sunrise = this[K.ADJ_SUNRISE] ?: 0,
                dhuhr = this[K.ADJ_DHUHR] ?: 0,
                asr = this[K.ADJ_ASR] ?: 0,
                maghrib = this[K.ADJ_MAGHRIB] ?: 0,
                isha = this[K.ADJ_ISHA] ?: 0,
            ),
        )

        val enabled = this[K.NOTIF_ENABLED]
            ?.mapNotNull { name -> Prayer.entries.firstOrNull { it.name == name } }
            ?.toSet()
            ?: NotificationPrefs.DEFAULT_ENABLED

        val notifications = NotificationPrefs(
            enabled = enabled,
            soundMode = SoundMode.entries.firstOrNull { it.name == this[K.NOTIF_SOUND] } ?: SoundMode.DEFAULT,
            customSoundUri = this[K.NOTIF_CUSTOM_URI],
            preReminderMinutes = this[K.NOTIF_PRE] ?: 0,
            friday = this[K.NOTIF_FRIDAY] ?: true,
            sahur = this[K.NOTIF_SAHUR] ?: false,
            iftar = this[K.NOTIF_IFTAR] ?: false,
            specialDays = this[K.NOTIF_SPECIAL] ?: true,
            countdown = this[K.NOTIF_COUNTDOWN] ?: false,
            hourlyVerse = this[K.NOTIF_HOURLY_VERSE] ?: false,
        )

        val quran = QuranPrefs(
            translationEdition = this[K.Q_TRANSLATION] ?: language.quranTranslation ?: "en.sahih",
            secondaryEdition = this[K.Q_SECONDARY]?.takeIf { it.isNotBlank() },
            transliterationEdition = language.transliteration,
            showTransliteration = this[K.Q_SHOW_TRANSLIT] ?: (language.transliteration != null),
            showTranslation = this[K.Q_SHOW_TRANSLATION] ?: true,
            arabicScale = this[K.Q_ARABIC_SCALE] ?: 1f,
            translationScale = this[K.Q_TRANSLATION_SCALE] ?: 1f,
            nightMode = this[K.Q_NIGHT] ?: false,
            reciterId = this[K.Q_RECITER] ?: ReciterCatalog.DEFAULT_ID,
            playbackSpeed = this[K.Q_SPEED] ?: 1f,
            useQuranFont = this[K.Q_FONT] ?: false,
        )

        return AppSettings(
            language = language,
            languageChosen = this[K.LANGUAGE_CHOSEN] ?: false,
            themeMode = ThemeMode.entries.firstOrNull { it.name == this[K.THEME] } ?: ThemeMode.SYSTEM,
            onboardingDone = this[K.ONBOARDING] ?: false,
            location = location,
            prayerParams = params,
            methodChosenManually = this[K.METHOD_MANUAL] ?: false,
            hijriOffset = this[K.HIJRI_OFFSET] ?: 0,
            notifications = notifications,
            quran = quran,
        )
    }

    private fun Preferences.toTasbih() = TasbihState(
        presetId = this[K.T_PRESET] ?: "p_subhanallah",
        count = this[K.T_COUNT] ?: 0,
        target = this[K.T_TARGET] ?: 33,
        rounds = this[K.T_ROUNDS] ?: 0,
        total = this[K.T_TOTAL] ?: 0L,
        vibrate = this[K.T_VIBRATE] ?: true,
    )

    // ---- General ----

    suspend fun setLanguage(language: AppLanguage) {
        store.edit {
            it[K.LANGUAGE] = language.tag
            it[K.LANGUAGE_CHOSEN] = true
            // Translation follows the language unless the user picked one explicitly afterwards.
            it.remove(K.Q_TRANSLATION)
        }
    }

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[K.THEME] = mode.name }

    suspend fun setOnboardingDone() = store.edit { it[K.ONBOARDING] = true }

    // ---- Location & prayer ----

    /** Changes only the time zone of the saved location (e.g. when the device zone was wrong for a GPS fix). */
    suspend fun setLocationZone(zoneId: String) = store.edit { it[K.LOC_ZONE] = zoneId }

    suspend fun setLocation(location: SavedLocation) {
        store.edit {
            it[K.LOC_NAME] = location.name
            if (location.region != null) it[K.LOC_REGION] = location.region else it.remove(K.LOC_REGION)
            if (location.countryCode != null) it[K.LOC_COUNTRY] = location.countryCode else it.remove(K.LOC_COUNTRY)
            it[K.LOC_LAT] = location.latitude
            it[K.LOC_LNG] = location.longitude
            it[K.LOC_ZONE] = location.zoneId
            it[K.LOC_GPS] = location.isGps
            if (it[K.METHOD_MANUAL] != true) {
                it[K.METHOD] = CalculationMethod.defaultForCountry(location.countryCode).name
            }
        }
    }

    suspend fun setMethod(method: CalculationMethod) = store.edit {
        it[K.METHOD] = method.name
        it[K.METHOD_MANUAL] = true
    }

    suspend fun setAsrMethod(method: AsrMethod) = store.edit { it[K.ASR] = method.name }

    suspend fun setHighLatitudeRule(rule: HighLatitudeRule) = store.edit { it[K.HIGH_LAT] = rule.name }

    suspend fun setAdjustment(prayer: Prayer, minutes: Int) {
        val key = when (prayer) {
            Prayer.FAJR -> K.ADJ_FAJR
            Prayer.SUNRISE -> K.ADJ_SUNRISE
            Prayer.DHUHR -> K.ADJ_DHUHR
            Prayer.ASR -> K.ADJ_ASR
            Prayer.MAGHRIB -> K.ADJ_MAGHRIB
            Prayer.ISHA -> K.ADJ_ISHA
        }
        store.edit { it[key] = minutes.coerceIn(-30, 30) }
    }

    suspend fun setHijriOffset(offset: Int) = store.edit { it[K.HIJRI_OFFSET] = offset.coerceIn(-2, 2) }

    // ---- Notifications ----

    suspend fun setPrayerNotification(prayer: Prayer, enabled: Boolean) {
        store.edit { prefs ->
            val current = prefs[K.NOTIF_ENABLED] ?: NotificationPrefs.DEFAULT_ENABLED.map { it.name }.toSet()
            prefs[K.NOTIF_ENABLED] = if (enabled) current + prayer.name else current - prayer.name
        }
    }

    suspend fun setSoundMode(mode: SoundMode, customUri: String? = null) = store.edit {
        it[K.NOTIF_SOUND] = mode.name
        if (customUri != null) it[K.NOTIF_CUSTOM_URI] = customUri
    }

    suspend fun setPreReminder(minutes: Int) = store.edit { it[K.NOTIF_PRE] = minutes.coerceIn(0, 60) }

    suspend fun setFridayReminder(enabled: Boolean) = store.edit { it[K.NOTIF_FRIDAY] = enabled }

    suspend fun setSahurReminder(enabled: Boolean) = store.edit { it[K.NOTIF_SAHUR] = enabled }

    suspend fun setIftarReminder(enabled: Boolean) = store.edit { it[K.NOTIF_IFTAR] = enabled }

    suspend fun setSpecialDayReminders(enabled: Boolean) = store.edit { it[K.NOTIF_SPECIAL] = enabled }

    suspend fun setCountdownNotification(enabled: Boolean) = store.edit { it[K.NOTIF_COUNTDOWN] = enabled }

    suspend fun setHourlyVerseNotification(enabled: Boolean) = store.edit { it[K.NOTIF_HOURLY_VERSE] = enabled }

    // ---- Quran ----

    suspend fun setTranslationEdition(identifier: String) = store.edit { it[K.Q_TRANSLATION] = identifier }

    suspend fun setSecondaryEdition(identifier: String?) = store.edit {
        if (identifier == null) it.remove(K.Q_SECONDARY) else it[K.Q_SECONDARY] = identifier
    }

    suspend fun setShowTransliteration(show: Boolean) = store.edit { it[K.Q_SHOW_TRANSLIT] = show }

    suspend fun setShowTranslation(show: Boolean) = store.edit { it[K.Q_SHOW_TRANSLATION] = show }

    suspend fun setArabicScale(scale: Float) = store.edit { it[K.Q_ARABIC_SCALE] = scale.coerceIn(0.7f, 2.0f) }

    suspend fun setTranslationScale(scale: Float) = store.edit { it[K.Q_TRANSLATION_SCALE] = scale.coerceIn(0.7f, 1.8f) }

    suspend fun setNightMode(enabled: Boolean) = store.edit { it[K.Q_NIGHT] = enabled }

    suspend fun setReciter(id: String) = store.edit { it[K.Q_RECITER] = id }

    suspend fun setPlaybackSpeed(speed: Float) = store.edit { it[K.Q_SPEED] = speed.coerceIn(0.5f, 2.0f) }

    suspend fun setUseQuranFont(enabled: Boolean) = store.edit { it[K.Q_FONT] = enabled }

    // ---- Tasbih ----

    suspend fun saveTasbih(state: TasbihState) = store.edit {
        it[K.T_PRESET] = state.presetId
        it[K.T_COUNT] = state.count
        it[K.T_TARGET] = state.target
        it[K.T_ROUNDS] = state.rounds
        it[K.T_TOTAL] = state.total
        it[K.T_VIBRATE] = state.vibrate
    }
}
