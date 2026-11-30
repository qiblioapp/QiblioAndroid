package com.qiblio.app.domain.prayer

import com.qiblio.app.domain.model.AppSettings

/** A prayer-time rule published from the admin panel (country default method, city minute offsets). */
data class PrayerRule(
    val country: String,
    val city: String,
    val method: String?,
    val asr: String?,
    val offsets: Map<String, Int>,
    val note: String?,
)

object PrayerRules {
    /**
     * Returns the parameters to use. A country rule changes the method only when the user has not chosen one
     * manually; a city rule adds its minute offsets to the user's own adjustments (clamped to ±30).
     */
    fun effectiveParams(settings: AppSettings, rules: List<PrayerRule>): PrayerParams {
        val location = settings.location ?: return settings.prayerParams
        val country = location.countryCode?.uppercase() ?: return settings.prayerParams
        val countryRule = rules.firstOrNull { it.country.equals(country, true) && it.city.isBlank() }
        val cityRule = rules.firstOrNull {
            it.country.equals(country, true) && it.city.isNotBlank() && it.city.equals(location.name.substringBefore(",").trim(), true)
        }
        var params = settings.prayerParams
        if (!settings.methodChosenManually) {
            val method = (cityRule?.method ?: countryRule?.method)?.let { CalculationMethod.fromName(it) }
            if (method != null) params = params.copy(method = method)
            val asr = (cityRule?.asr ?: countryRule?.asr)?.let { name -> AsrMethod.entries.firstOrNull { it.name == name } }
            if (asr != null) params = params.copy(asrMethod = asr)
        }
        val offsets = cityRule?.offsets.orEmpty()
        if (offsets.isNotEmpty()) {
            val u = params.userAdjustments
            fun add(base: Int, key: String) = (base + (offsets[key] ?: 0)).coerceIn(-60, 60)
            params = params.copy(
                userAdjustments = PrayerAdjustments(
                    fajr = add(u.fajr, "fajr"), sunrise = add(u.sunrise, "sunrise"), dhuhr = add(u.dhuhr, "dhuhr"),
                    asr = add(u.asr, "asr"), maghrib = add(u.maghrib, "maghrib"), isha = add(u.isha, "isha"),
                ),
            )
        }
        return params
    }
}
