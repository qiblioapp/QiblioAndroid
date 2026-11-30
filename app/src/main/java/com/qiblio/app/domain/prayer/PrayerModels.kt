package com.qiblio.app.domain.prayer

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** The six daily times shown in the app (Sunrise is not a prayer but is part of the schedule). */
enum class Prayer {
    FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA;

    val isObligatoryPrayer: Boolean get() = this != SUNRISE
}

/** Shadow factor used for the Asr time. */
enum class AsrMethod(val shadowFactor: Int) {
    STANDARD(1),
    HANAFI(2),
}

/** How Fajr / Isha are bounded at high latitudes where twilight may never end. */
enum class HighLatitudeRule {
    NONE,
    MIDDLE_OF_NIGHT,
    SEVENTH_OF_NIGHT,
    ANGLE_BASED,
}

/** Minute offsets per time. Used both for method "temkin" values and user fine tuning. */
data class PrayerAdjustments(
    val fajr: Int = 0,
    val sunrise: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0,
) {
    operator fun get(prayer: Prayer): Int = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.SUNRISE -> sunrise
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }

    operator fun plus(other: PrayerAdjustments) = PrayerAdjustments(
        fajr = fajr + other.fajr,
        sunrise = sunrise + other.sunrise,
        dhuhr = dhuhr + other.dhuhr,
        asr = asr + other.asr,
        maghrib = maghrib + other.maghrib,
        isha = isha + other.isha,
    )

    fun with(prayer: Prayer, minutes: Int): PrayerAdjustments = when (prayer) {
        Prayer.FAJR -> copy(fajr = minutes)
        Prayer.SUNRISE -> copy(sunrise = minutes)
        Prayer.DHUHR -> copy(dhuhr = minutes)
        Prayer.ASR -> copy(asr = minutes)
        Prayer.MAGHRIB -> copy(maghrib = minutes)
        Prayer.ISHA -> copy(isha = minutes)
    }
}

/**
 * Calculation conventions. Angles are degrees below the horizon.
 * When [ishaIntervalMinutes] > 0, Isha is Maghrib + that interval instead of an angle.
 * [adjustments] are the official precautionary minutes (temkin) of the authority, if any.
 * [roundingBiasSeconds] is added to the exact astronomical time (in seconds) before it is
 * rounded to a whole minute. It only exists to reproduce how an authority rounds its own
 * published tables; it is not a temkin and is never shown to the user as one.
 * When [dailySolarPosition] is true the sun's declination and equation of time are taken once,
 * at 00:00 UTC of the date, instead of at the moment of each prayer.
 */
enum class CalculationMethod(
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaIntervalMinutes: Int = 0,
    val ramadanIshaIntervalMinutes: Int = 0,
    val maghribAngle: Double = 0.0,
    val adjustments: PrayerAdjustments = PrayerAdjustments(),
    val roundingBiasSeconds: PrayerAdjustments = PrayerAdjustments(),
    val dailySolarPosition: Boolean = false,
) {
    /**
     * Diyanet İşleri Başkanlığı (Türkiye): 18° / 17° with temkin minutes.
     *
     * Compared with 54 rows of Diyanet's published tables (see PrayerReferenceTest), computing
     * the sun's position at the moment of each prayer left Maghrib one minute early in 40 rows
     * and Isha in 36. Diyanet's tables are reproduced almost exactly when the declination and the
     * equation of time are taken once per day at 00:00 UTC ([dailySolarPosition]): 95 % of all
     * times then match to the minute and the rest are borderline rounding cases. The small
     * [roundingBiasSeconds] make those borderline cases fall on the late side for the prayers,
     * where being early would be the dangerous direction.
     */
    DIYANET(
        18.0,
        17.0,
        adjustments = PrayerAdjustments(sunrise = -7, dhuhr = 5, asr = 4, maghrib = 7),
        roundingBiasSeconds = PrayerAdjustments(fajr = 3, dhuhr = 6, asr = 6, maghrib = 6, isha = 6),
        dailySolarPosition = true,
    ),
    MUSLIM_WORLD_LEAGUE(18.0, 17.0),
    UMM_AL_QURA(18.5, 0.0, ishaIntervalMinutes = 90, ramadanIshaIntervalMinutes = 120),
    EGYPTIAN(19.5, 17.5),
    KARACHI(18.0, 18.0),
    ISNA(15.0, 15.0),
    DUBAI(18.2, 18.2, adjustments = PrayerAdjustments(sunrise = -3, dhuhr = 3, asr = 3, maghrib = 3)),
    QATAR(18.0, 0.0, ishaIntervalMinutes = 90),
    KUWAIT(18.0, 17.5),
    SINGAPORE(20.0, 18.0, adjustments = PrayerAdjustments(dhuhr = 1)),
    JAKIM(20.0, 18.0),
    KEMENAG(20.0, 18.0),
    TEHRAN(17.7, 14.0, maghribAngle = 4.5),
    JAFARI(16.0, 14.0, maghribAngle = 4.0),
    FRANCE_UOIF(12.0, 12.0),
    RUSSIA(16.0, 15.0);

    val usesIshaInterval: Boolean get() = ishaIntervalMinutes > 0

    companion object {
        /** Sensible default per ISO country code; the user can always override it. */
        fun defaultForCountry(countryCode: String?): CalculationMethod = when (countryCode?.uppercase()) {
            "TR" -> DIYANET
            "SA" -> UMM_AL_QURA
            "EG" -> EGYPTIAN
            "PK", "IN", "BD", "AF" -> KARACHI
            "US", "CA" -> ISNA
            "AE" -> DUBAI
            "QA" -> QATAR
            "KW" -> KUWAIT
            "SG" -> SINGAPORE
            "MY", "BN" -> JAKIM
            "ID" -> KEMENAG
            "IR" -> TEHRAN
            "RU" -> RUSSIA
            else -> MUSLIM_WORLD_LEAGUE
        }

        fun fromName(name: String?): CalculationMethod? = entries.firstOrNull { it.name == name }
    }
}

data class PrayerParams(
    val method: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
    val asrMethod: AsrMethod = AsrMethod.STANDARD,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.ANGLE_BASED,
    val userAdjustments: PrayerAdjustments = PrayerAdjustments(),
    val elevationMeters: Double = 0.0,
)

/** All times for one local date, expressed in the location's time zone (DST aware). */
data class PrayerTimes(
    val date: LocalDate,
    val zone: ZoneId,
    val fajr: ZonedDateTime,
    val sunrise: ZonedDateTime,
    val dhuhr: ZonedDateTime,
    val asr: ZonedDateTime,
    val maghrib: ZonedDateTime,
    val isha: ZonedDateTime,
) {
    operator fun get(prayer: Prayer): ZonedDateTime = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.SUNRISE -> sunrise
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }

    val entries: List<Pair<Prayer, ZonedDateTime>>
        get() = Prayer.entries.map { it to get(it) }
}

/** A time slot used for "current / next" logic and countdowns. */
data class PrayerMoment(val prayer: Prayer, val time: ZonedDateTime)
