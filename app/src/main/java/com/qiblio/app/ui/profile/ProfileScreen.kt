package com.qiblio.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.domain.model.ThemeMode
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.GradientHeader
import com.qiblio.app.ui.components.QiblioLogo
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.components.SettingRow
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.navigation.Routes
import com.qiblio.app.ui.platform.PlatformRoutes
import com.qiblio.app.ui.settings.SettingsGroup
import com.qiblio.app.ui.settings.SettingsViewModel
import com.qiblio.app.ui.theme.LocalQiblioColors
import com.qiblio.app.data.platform.Features
import com.qiblio.app.data.platform.featureOn
import com.qiblio.app.ui.platform.rememberPlatformConfig

@Composable
fun ProfileScreen(onNavigate: (String) -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val platformConfig = rememberPlatformConfig()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val brand = LocalQiblioColors.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            GradientHeader {
                QiblioLogo()
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.profile_welcome), style = MaterialTheme.typography.bodyMedium, color = brand.onHeaderMuted)
                Spacer(Modifier.height(4.dp))
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                SettingsGroup(stringResource(R.string.profile_worship)) {
                    SettingRow(stringResource(R.string.tracker_title), art = R.drawable.ic3d_tracker, onClick = { onNavigate(Routes.TRACKER) })
                    SettingRow(stringResource(R.string.favorites_title), subtitle = stringResource(R.string.favorites_subtitle), art = R.drawable.ic3d_favorites, onClick = { onNavigate(Routes.FAVORITES) })
                    SettingRow(stringResource(R.string.tesbih_title), art = R.drawable.ic3d_tesbih, onClick = { onNavigate(Routes.tesbih()) })
                    SettingRow(stringResource(R.string.esma_title), art = R.drawable.ic3d_esma, onClick = { onNavigate(Routes.ESMA) })
                    SettingRow(stringResource(R.string.hijri_calendar_title), art = R.drawable.ic3d_hijri, onClick = { onNavigate(Routes.HIJRI) })
                    SettingRow(stringResource(R.string.ramadan_title), art = R.drawable.ic3d_ramadan, onClick = { onNavigate(Routes.RAMADAN) })
                }
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                SettingsGroup(stringResource(R.string.profile_tracking)) {
                    SettingRow(stringResource(R.string.kaza_title), art = R.drawable.ic3d_qada, onClick = { onNavigate(PlatformRoutes.KAZA) })
                    SettingRow(stringResource(R.string.hatim_title), art = R.drawable.ic3d_khatm, onClick = { onNavigate(PlatformRoutes.HATIM) })
                    SettingRow(stringResource(R.string.goals_title), art = R.drawable.ic3d_goals, onClick = { onNavigate(PlatformRoutes.GOALS) })
                    SettingRow(stringResource(R.string.stats_title), art = R.drawable.ic3d_stats, onClick = { onNavigate(PlatformRoutes.WORSHIP_STATS) })
                }
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                SettingsGroup(stringResource(R.string.profile_discover)) {
                    SettingRow(stringResource(R.string.search_title), icon = Icons.Rounded.Search, onClick = { onNavigate(PlatformRoutes.SEARCH) })
                    if (platformConfig.featureOn(Features.MOSQUE_MAP)) {
                        SettingRow(stringResource(R.string.mosque_title), art = R.drawable.ic3d_mosques, onClick = { onNavigate(PlatformRoutes.MOSQUES) })
                    }
                    SettingRow(stringResource(R.string.duacat_title), art = R.drawable.ic3d_duas, onClick = { onNavigate(PlatformRoutes.DUA_CATEGORIES) })
                    if (platformConfig.featureOn(Features.QUIZ)) {
                        SettingRow(stringResource(R.string.quiz_title), art = R.drawable.ic3d_quiz, onClick = { onNavigate(PlatformRoutes.QUIZ) })
                    }
                    SettingRow(stringResource(R.string.zakat_title), art = R.drawable.ic3d_zakat, onClick = { onNavigate(PlatformRoutes.ZAKAT) })
                    if (platformConfig.featureOn(Features.ANNOUNCEMENTS)) {
                        SettingRow(stringResource(R.string.announcements_title), art = R.drawable.ic3d_announcements, onClick = { onNavigate(PlatformRoutes.ANNOUNCEMENTS) })
                    }
                }
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                SettingsGroup(stringResource(R.string.profile_account)) {
                    SettingRow(stringResource(R.string.account_title), subtitle = stringResource(R.string.account_subtitle), icon = Icons.Rounded.AccountCircle, onClick = { onNavigate(PlatformRoutes.ACCOUNT) })
                    SettingRow(stringResource(R.string.premium_title), art = R.drawable.ic3d_premium, onClick = { onNavigate(PlatformRoutes.PREMIUM) })
                    SettingRow(stringResource(R.string.feedback_title), icon = Icons.Rounded.Feedback, onClick = { onNavigate(PlatformRoutes.FEEDBACK) })
                }
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                SettingsGroup(stringResource(R.string.settings_title)) {
                    SettingRow(stringResource(R.string.adhan_title), art = R.drawable.ic3d_adhan, onClick = { onNavigate(PlatformRoutes.ADHAN) })
                    SettingRow(stringResource(R.string.display_title), icon = Icons.Rounded.TextFields, onClick = { onNavigate(PlatformRoutes.DISPLAY) })
                    SettingRow(stringResource(R.string.settings_language), subtitle = settings?.language?.nativeName, art = R.drawable.ic3d_language, onClick = { onNavigate(Routes.SETTINGS_LANGUAGE) })
                    SettingRow(
                        stringResource(R.string.settings_location),
                        subtitle = settings?.location?.name ?: stringResource(R.string.location_not_set),
                        icon = Icons.Rounded.LocationOn,
                        onClick = { onNavigate(Routes.SETTINGS_LOCATION) },
                    )
                    SettingRow(stringResource(R.string.settings_prayer), subtitle = settings?.prayerParams?.method?.let { stringResource(it.labelRes()) }, art = R.drawable.ic3d_prayer_times, onClick = { onNavigate(Routes.SETTINGS_PRAYER) })
                    SettingRow(stringResource(R.string.settings_notifications), art = R.drawable.ic3d_notifications, onClick = { onNavigate(Routes.SETTINGS_NOTIFICATIONS) })
                    SettingRow(stringResource(R.string.settings_downloads), icon = Icons.Rounded.CloudDownload, onClick = { onNavigate(Routes.SETTINGS_DOWNLOADS) })
                    SettingRow(stringResource(R.string.settings_theme), icon = Icons.Rounded.DarkMode)
                    val modes = ThemeMode.entries.toList()
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        SegmentedTabs(
                            options = modes.map { stringResource(it.labelRes()) },
                            selected = modes.indexOf(settings?.themeMode ?: ThemeMode.SYSTEM),
                            onSelect = { viewModel.setTheme(modes[it]) },
                        )
                    }
                    SmallCaption(
                        stringResource(R.string.theme_qiblio_note),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                SettingsGroup(stringResource(R.string.about_title)) {
                    SettingRow(stringResource(R.string.about_sources), icon = Icons.Rounded.Info, onClick = { onNavigate(Routes.ABOUT) })
                    SettingRow(stringResource(R.string.privacy_title), icon = Icons.Rounded.PrivacyTip, onClick = { onNavigate(Routes.PRIVACY) })
                    SettingRow(stringResource(R.string.contributors_title), subtitle = stringResource(R.string.contributors_subtitle), icon = Icons.Rounded.Groups, onClick = { onNavigate(PlatformRoutes.CONTRIBUTORS) })
                }
            }
        }
    }
}
