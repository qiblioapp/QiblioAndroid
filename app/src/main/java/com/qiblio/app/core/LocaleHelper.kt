package com.qiblio.app.core

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.qiblio.app.domain.i18n.LanguageRegistry
import com.qiblio.app.domain.model.AppLanguage
import java.util.Locale

/**
 * Per-app language handling. UI strings come from res/values-xx/strings.xml (one central file per
 * language). Switching applies immediately (activities are recreated) without reinstalling.
 */
object LocaleHelper {

    /**
     * Applies the language and, optionally, a regional variant ("fr-MA", "en-GB"). The region changes only
     * date, time and number formats; texts come from the language's strings file.
     */
    fun apply(language: AppLanguage, region: String? = null) {
        val current = AppCompatDelegate.getApplicationLocales()
        val wanted = LocaleListCompat.forLanguageTags(LanguageRegistry.tag(language, region))
        if (current.toLanguageTags() != wanted.toLanguageTags()) {
            AppCompatDelegate.setApplicationLocales(wanted)
        }
    }

    /** Region of the locale applied by AppCompat / the system per-app language setting, if the registry knows it. */
    fun appliedRegion(language: AppLanguage): String? {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return null
        return LanguageRegistry.regionOf(language, locales[0]?.toLanguageTag())
    }

    /** Language currently applied by AppCompat / the system per-app language setting, if any. */
    fun appliedLanguage(): AppLanguage? {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return null
        return AppLanguage.fromTag(locales[0]?.toLanguageTag())
    }

    fun locale(language: AppLanguage): Locale = Locale.forLanguageTag(language.tag)

    /** Context whose resources use [language]; used for notifications built outside an Activity. */
    fun localizedContext(context: Context, language: AppLanguage): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale(language))
        config.setLayoutDirection(locale(language))
        return context.createConfigurationContext(config)
    }
}
