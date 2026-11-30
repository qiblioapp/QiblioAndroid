package com.qiblio.app.ui

import android.graphics.Typeface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.FontRepository
import com.qiblio.app.data.repository.FontStatus
import com.qiblio.app.data.repository.HadithRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.notifications.NotificationHelper
import com.qiblio.app.notifications.PrayerAlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.app.Application
import javax.inject.Inject

data class MainUiState(
    val settings: AppSettings? = null,
    val quranTypeface: Typeface? = null,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val app: Application,
    private val settingsRepository: SettingsRepository,
    private val quranRepository: QuranRepository,
    private val hadithRepository: HadithRepository,
    private val fontRepository: FontRepository,
    private val scheduler: PrayerAlarmScheduler,
) : ViewModel() {

    val state: StateFlow<MainUiState> = combine(settingsRepository.settings, fontRepository.status) { settings, fontStatus ->
        val typeface = if (settings.quran.useQuranFont && fontStatus == FontStatus.INSTALLED) fontRepository.typeface() else null
        MainUiState(settings = settings, quranTypeface = typeface)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState())

    init {
        viewModelScope.launch {
            // If the user changed the app language from Android's per-app language settings, adopt it.
            val settings = settingsRepository.current()
            val region = settingsRepository.region.first()
            val applied = LocaleHelper.appliedLanguage()
            if (applied != null && applied != settings.language) {
                settingsRepository.setLanguage(applied)
                settingsRepository.setRegion(LocaleHelper.appliedRegion(applied))
            } else if (settings.languageChosen) {
                LocaleHelper.apply(settings.language, region)
            }
            quranRepository.ensureDownloaded()
            hadithRepository.ensureDailyPool(settings.language)
        }
        viewModelScope.launch {
            // Region changes (date / number formats) are applied together with the language.
            settingsRepository.region.distinctUntilChanged().drop(1).collect { region ->
                val s = settingsRepository.current()
                if (s.languageChosen) LocaleHelper.apply(s.language, region)
            }
        }
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.language to it.languageChosen }
                .distinctUntilChanged()
                .drop(1)
                .collect { (language, chosen) ->
                    if (chosen) LocaleHelper.apply(language, settingsRepository.region.first())
                    val s = settingsRepository.current()
                    NotificationHelper.ensureChannels(app, language, s.notifications)
                    quranRepository.ensureDownloaded()
                    hadithRepository.ensureDailyPool(language)
                }
        }
        viewModelScope.launch {
            // Any change that affects alerts reschedules the next alarm.
            settingsRepository.settings
                .map { Triple(it.location, it.prayerParams, it.notifications) to it.hijriOffset }
                .distinctUntilChanged()
                .collect {
                    val s = settingsRepository.current()
                    NotificationHelper.ensureChannels(app, s.language, s.notifications)
                    scheduler.reschedule()
                }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingDone()
            quranRepository.ensureDownloaded()
        }
    }
}
