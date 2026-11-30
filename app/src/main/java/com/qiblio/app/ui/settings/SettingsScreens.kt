package com.qiblio.app.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.BuildConfig
import com.qiblio.app.R
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.qiblio.app.domain.i18n.UiReview
import com.qiblio.app.domain.i18n.LanguageRegistry
import com.qiblio.app.data.catalog.ReciterCatalog
import com.qiblio.app.data.repository.DownloadState
import com.qiblio.app.data.repository.FontStatus
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.NotificationPrefs
import com.qiblio.app.domain.model.ReciterKind
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.model.SoundMode
import com.qiblio.app.domain.model.TranslationCatalog
import com.qiblio.app.domain.prayer.AsrMethod
import com.qiblio.app.domain.prayer.CalculationMethod
import com.qiblio.app.domain.prayer.HighLatitudeRule
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SettingRow
import com.qiblio.app.ui.components.SwitchRow
import com.qiblio.app.ui.theme.LocalQiblioColors

// ----------------------------------------------------------------- Language

@Composable
fun LanguageScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val region by viewModel.region.collectAsStateWithLifecycle()
    val current = state.settings?.language
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.settings_language), onBack = onBack)
        LanguageList(
            current = current,
            onSelect = viewModel::setLanguage,
            modifier = Modifier.padding(16.dp),
            currentRegion = region,
            onSelectRegion = viewModel::setLanguageRegion,
        )
    }
}

/**
 * §15/§22: searchable list of the app languages with their native names, the name in the current UI
 * language, a flag, and — for the selected language — its regional variants (date / time / number
 * formats). Languages whose interface texts have not been reviewed by a native speaker say so.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LanguageList(
    current: AppLanguage?,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    currentRegion: String? = null,
    onSelectRegion: ((AppLanguage, String?) -> Unit)? = null,
) {
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val uiLocale = Formatters.currentLocale(LocalContext.current)
    val localName: (AppLanguage) -> String = { lang ->
        java.util.Locale.forLanguageTag(lang.tag).getDisplayLanguage(uiLocale).replaceFirstChar { it.titlecase(uiLocale) }
    }
    val results = remember(query, uiLocale) { LanguageRegistry.search(query) { e -> listOf(localName(e.language)) } }
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            InfoBanner(stringResource(R.string.language_note), icon = Icons.Rounded.Translate)
            Spacer(Modifier.height(6.dp))
        }
        item(key = "search") {
            Constrained {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (query.isEmpty()) null else {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.language_search_clear)) } }
                    },
                    placeholder = { Text(stringResource(R.string.language_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        if (results.isEmpty()) item(key = "empty") {
            Constrained { SmallCaption(stringResource(R.string.language_search_empty)) }
        }
        items(results, key = { it.language.tag }) { entry ->
            val language = entry.language
            val selected = language == current
            Constrained {
                QiblioCard(onClick = { onSelect(language) }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val flagRegion = if (selected && currentRegion != null) currentRegion else entry.regions.first()
                        Text(LanguageRegistry.flag(flagRegion), fontSize = 24.sp, modifier = Modifier.clearAndSetSemantics { })
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(language.nativeName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val inUi = localName(language)
                            if (!inUi.equals(language.nativeName, ignoreCase = true)) {
                                Text(inUi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.language_selected), tint = MaterialTheme.colorScheme.primary)
                    }
                    if (entry.uiReview == UiReview.NOT_REVIEWED) {
                        Spacer(Modifier.height(4.dp))
                        SmallCaption(stringResource(R.string.language_review_pending))
                    }
                    if (selected && onSelectRegion != null && entry.regions.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.language_region_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            androidx.compose.material3.FilterChip(
                                selected = currentRegion == null,
                                onClick = { onSelectRegion(language, null) },
                                label = { Text(stringResource(R.string.language_region_default)) },
                            )
                            val own = java.util.Locale.forLanguageTag(language.tag)
                            entry.regions.forEach { region ->
                                val name = java.util.Locale("", region).getDisplayCountry(own).ifBlank { region }
                                androidx.compose.material3.FilterChip(
                                    selected = currentRegion == region,
                                    onClick = { onSelectRegion(language, region) },
                                    label = { Text(LanguageRegistry.flag(region) + " " + name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        SmallCaption(stringResource(R.string.language_region_note, Formatters.mediumDate(LocalContext.current, java.time.LocalDate.now())))
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------- Location

@Composable
fun LocationScreen(onBack: () -> Unit, onDone: () -> Unit, onOpenWorldClock: () -> Unit = {}, viewModel: LocationViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) {
        if (state.saved) {
            viewModel.consumeSaved()
            onDone()
        }
    }
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.settings_location), subtitle = state.current?.name, onBack = onBack)
        LocationPicker(viewModel = viewModel, modifier = Modifier.padding(horizontal = 16.dp), header = { TimeZoneCard(onOpenWorldClock = onOpenWorldClock) })
    }
}

/** GPS button with an explanation of why location is used, plus online / offline city search. */
@Composable
/** [header]: optional first item (the location screen shows the time-zone card there; onboarding does not). */
fun LocationPicker(viewModel: LocationViewModel, modifier: Modifier = Modifier, header: (@Composable () -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) viewModel.useGps() else viewModel.onPermissionDenied()
    }
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        if (header != null) item(key = "header") { header() }
        item {
            QiblioCard {
                Text(stringResource(R.string.location_why_title), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.location_why_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (viewModel.hasPermission()) {
                            viewModel.useGps()
                        } else {
                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                    },
                    enabled = state.gps != GpsStatus.LOCATING,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.gps == GpsStatus.LOCATING) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.use_my_location))
                }
                when (state.gps) {
                    GpsStatus.PERMISSION -> InfoBanner(
                        stringResource(R.string.location_permission_denied),
                        tone = BannerTone.WARNING,
                        modifier = Modifier.padding(top = 8.dp),
                        actionLabel = stringResource(R.string.open_settings),
                        onAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    )
                    GpsStatus.DISABLED -> InfoBanner(
                        stringResource(R.string.location_disabled),
                        tone = BannerTone.WARNING,
                        modifier = Modifier.padding(top = 8.dp),
                        actionLabel = stringResource(R.string.open_settings),
                        onAction = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                    )
                    GpsStatus.TIMEOUT -> InfoBanner(stringResource(R.string.location_timeout), tone = BannerTone.WARNING, modifier = Modifier.padding(top = 8.dp))
                    else -> Unit
                }
            }
        }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_city)) },
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
            if (!state.online) {
                InfoBanner(stringResource(R.string.city_search_offline), tone = BannerTone.WARNING, modifier = Modifier.padding(top = 8.dp))
            }
            if (state.searching) {
                CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), strokeWidth = 2.dp)
            }
        }
        itemsIndexed(state.results, key = { index, it -> "$index-${it.name}-${it.latitude}-${it.longitude}" }) { _, location ->
            CityRow(location, selected = state.current?.let { it.latitude == location.latitude && it.longitude == location.longitude } == true) {
                viewModel.select(location)
            }
        }
        item {
            Text(
                stringResource(R.string.geocoding_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}

@Composable
private fun CityRow(location: SavedLocation, selected: Boolean, onClick: () -> Unit) {
    QiblioCard(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocationCity, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(location.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOfNotNull(location.region, location.zoneId).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

// ----------------------------------------------------------------- Prayer calculation

@Composable
fun PrayerSettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings ?: return
    var dialog by remember { mutableStateOf<String?>(null) }
    val params = settings.prayerParams

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.settings_prayer), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsGroup(stringResource(R.string.calculation)) {
                SettingRow(stringResource(R.string.calculation_method), subtitle = stringResource(params.method.labelRes()), icon = Icons.Rounded.Public, onClick = { dialog = "method" })
                SettingRow(stringResource(R.string.asr_method), subtitle = stringResource(params.asrMethod.labelRes()), icon = Icons.Rounded.Schedule, onClick = { dialog = "asr" })
                SettingRow(stringResource(R.string.high_latitude_rule), subtitle = stringResource(params.highLatitudeRule.labelRes()), icon = Icons.Rounded.NightsStay, onClick = { dialog = "highlat" })
            }
            if (params.method == CalculationMethod.DIYANET) {
                InfoBanner(stringResource(R.string.diyanet_note))
            }
            SettingsGroup(stringResource(R.string.minute_adjustments)) {
                Prayer.entries.forEach { prayer ->
                    val value = params.userAdjustments[prayer]
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(prayer.labelRes()), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { viewModel.setAdjustment(prayer, value - 1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("−") }
                        Text(
                            stringResource(R.string.minutes_short, value),
                            modifier = Modifier.width(64.dp),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        OutlinedButton(onClick = { viewModel.setAdjustment(prayer, value + 1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("+") }
                    }
                }
            }
            SettingsGroup(stringResource(R.string.hijri_adjustment)) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.hijri_adjustment_value, settings.hijriOffset), style = MaterialTheme.typography.bodyLarge)
                    Slider(
                        value = settings.hijriOffset.toFloat(),
                        onValueChange = { viewModel.setHijriOffset(it.toInt()) },
                        valueRange = -2f..2f,
                        steps = 3,
                    )
                    Text(stringResource(R.string.hijri_adjustment_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            InfoBanner(stringResource(R.string.prayer_accuracy_note))
        }
    }

    when (dialog) {
        "method" -> OptionDialog(
            title = stringResource(R.string.calculation_method),
            options = CalculationMethod.entries.toList(),
            selected = params.method,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setMethod,
            onDismiss = { dialog = null },
        )
        "asr" -> OptionDialog(
            title = stringResource(R.string.asr_method),
            options = AsrMethod.entries.toList(),
            selected = params.asrMethod,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setAsr,
            onDismiss = { dialog = null },
        )
        "highlat" -> OptionDialog(
            title = stringResource(R.string.high_latitude_rule),
            options = HighLatitudeRule.entries.toList(),
            selected = params.highLatitudeRule,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::setHighLatitude,
            onDismiss = { dialog = null },
        )
    }
}

// ----------------------------------------------------------------- Notifications

/** Honest status of the last scheduling attempt: exact, approximate, nothing to schedule or failed. */
@Composable
private fun ScheduleStatus(record: com.qiblio.app.notifications.ScheduleRecord, onRetry: () -> Unit) {
    val fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    val next = record.nextAlertMillis?.let { fmt.format(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())) }
    when (record.mode) {
        com.qiblio.app.notifications.ScheduleMode.FAILED -> InfoBanner(
            stringResource(R.string.schedule_failed, record.error ?: "?"),
            tone = BannerTone.WARNING, icon = Icons.Rounded.Warning,
            actionLabel = stringResource(R.string.action_retry), onAction = onRetry,
        )
        com.qiblio.app.notifications.ScheduleMode.APPROXIMATE -> SmallCaption(stringResource(R.string.schedule_approximate, next ?: "—"))
        com.qiblio.app.notifications.ScheduleMode.EXACT -> SmallCaption(stringResource(R.string.schedule_exact, next ?: "—"))
        com.qiblio.app.notifications.ScheduleMode.NOTHING -> SmallCaption(
            stringResource(if (record.error == "no_location") R.string.schedule_nothing_location else R.string.schedule_nothing),
        )
    }
}

@Composable
fun NotificationSettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = state.settings ?: return
    val prefs = settings.notifications
    var dialog by remember { mutableStateOf<String?>(null) }
    OnResume { viewModel.refresh() }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            if (uri != null) viewModel.setSoundMode(SoundMode.CUSTOM, uri.toString())
        }
    }

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.settings_notifications), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!state.permissions.canNotify) {
                InfoBanner(
                    stringResource(R.string.notification_permission_missing),
                    tone = BannerTone.WARNING,
                    icon = Icons.Rounded.Warning,
                    actionLabel = stringResource(R.string.action_allow),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
            }
            if (!state.permissions.canScheduleExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                InfoBanner(
                    stringResource(R.string.exact_alarm_missing),
                    tone = BannerTone.WARNING,
                    icon = Icons.Rounded.Alarm,
                    actionLabel = stringResource(R.string.action_allow),
                    onAction = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )
            }
            if (!state.permissions.ignoresBatteryOptimizations) {
                InfoBanner(
                    stringResource(R.string.battery_optimization_note),
                    icon = Icons.Rounded.Alarm,
                    actionLabel = stringResource(R.string.action_open_settings),
                    onAction = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                )
            }
            state.permissions.lastDelivery?.let { (scheduled, delivered) ->
                val lateMinutes = ((delivered - scheduled) / 60_000L).coerceAtLeast(0L)
                val zone = java.time.ZoneId.systemDefault()
                val fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                val planned = fmt.format(java.time.Instant.ofEpochMilli(scheduled).atZone(zone))
                SmallCaption(
                    if (lateMinutes < 1) stringResource(R.string.notif_last_on_time, planned)
                    else stringResource(R.string.notif_last_late, planned, lateMinutes.toInt()),
                )
            }
            state.permissions.lastSchedule?.let { record -> ScheduleStatus(record, onRetry = viewModel::refresh) }
            SmallCaption(stringResource(R.string.notif_delay_disclaimer))
            SettingsGroup(stringResource(R.string.prayer_alerts)) {
                Prayer.entries.forEach { prayer ->
                    SwitchRow(
                        title = stringResource(prayer.labelRes()),
                        checked = prayer in prefs.enabled,
                        onCheckedChange = { viewModel.setPrayerNotification(prayer, it) },
                    )
                }
            }
            SettingsGroup(stringResource(R.string.alert_options)) {
                SettingRow(stringResource(R.string.notification_sound), subtitle = stringResource(prefs.soundMode.labelRes()), icon = Icons.Rounded.Notifications, onClick = { dialog = "sound" })
                SettingRow(
                    stringResource(R.string.pre_reminder),
                    subtitle = if (prefs.preReminderMinutes == 0) stringResource(R.string.off) else stringResource(R.string.minutes_before, prefs.preReminderMinutes),
                    icon = Icons.Rounded.Schedule,
                    onClick = { dialog = "pre" },
                )
                SwitchRow(stringResource(R.string.friday_reminder), prefs.friday, { viewModel.setFriday(it) }, subtitle = stringResource(R.string.friday_reminder_desc), icon = Icons.Rounded.CalendarMonth)
                SwitchRow(stringResource(R.string.sahur_reminder), prefs.sahur, { viewModel.setSahur(it) }, subtitle = stringResource(R.string.sahur_reminder_desc), icon = Icons.Rounded.NightsStay)
                SwitchRow(stringResource(R.string.iftar_reminder), prefs.iftar, { viewModel.setIftar(it) }, subtitle = stringResource(R.string.iftar_reminder_desc), icon = Icons.Rounded.NightsStay)
                if (prefs.soundMode == SoundMode.QIBLIO) {
                    SettingRow(stringResource(R.string.sound_qiblio_preview), subtitle = stringResource(R.string.sound_qiblio_desc), icon = Icons.Rounded.MusicNote, onClick = viewModel::previewQiblioSound)
                }
            }
            SettingsGroup(stringResource(R.string.other_notifications)) {
                SwitchRow(stringResource(R.string.special_day_reminders), prefs.specialDays, { viewModel.setSpecialDays(it) }, subtitle = stringResource(R.string.special_day_reminders_desc), icon = Icons.Rounded.Celebration)
                SwitchRow(stringResource(R.string.countdown_setting), prefs.countdown, { viewModel.setCountdown(it) }, subtitle = stringResource(R.string.countdown_setting_desc), icon = Icons.Rounded.Schedule)
                SwitchRow(stringResource(R.string.hourly_verse_setting), prefs.hourlyVerse, { viewModel.setHourlyVerse(it) }, subtitle = stringResource(R.string.hourly_verse_setting_desc), icon = Icons.AutoMirrored.Rounded.MenuBook)
            }
            InfoBanner(stringResource(R.string.notification_sound_note))
            InfoBanner(stringResource(R.string.battery_note))
        }
    }

    when (dialog) {
        "sound" -> OptionDialog(
            title = stringResource(R.string.notification_sound),
            options = SoundMode.entries.toList(),
            selected = prefs.soundMode,
            label = { stringResource(it.labelRes()) },
            onSelect = { mode ->
                if (mode == SoundMode.CUSTOM) {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, context.getString(R.string.notification_sound))
                    prefs.customSoundUri?.let { intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
                    soundPicker.launch(intent)
                } else {
                    viewModel.setSoundMode(mode)
                }
            },
            onDismiss = { dialog = null },
        )
        "pre" -> OptionDialog(
            title = stringResource(R.string.pre_reminder),
            options = NotificationPrefs.PRE_REMINDER_OPTIONS,
            selected = prefs.preReminderMinutes,
            label = { if (it == 0) stringResource(R.string.off) else stringResource(R.string.minutes_before, it) },
            onSelect = viewModel::setPreReminder,
            onDismiss = { dialog = null },
        )
    }
}

// ----------------------------------------------------------------- Quran

@Composable
fun QuranSettingsScreen(onBack: () -> Unit, onOpenDownloads: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings ?: return
    val prefs = settings.quran
    var dialog by remember { mutableStateOf<String?>(null) }
    val downloaded = state.editions.map { it.identifier }.toSet()

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.settings_quran), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsGroup(stringResource(R.string.translations)) {
                SettingRow(
                    stringResource(R.string.primary_translation),
                    subtitle = TranslationCatalog.find(prefs.translationEdition)?.translator ?: prefs.translationEdition,
                    icon = Icons.Rounded.Translate,
                    onClick = { dialog = "primary" },
                )
                SettingRow(
                    stringResource(R.string.secondary_translation),
                    subtitle = prefs.secondaryEdition?.let { TranslationCatalog.find(it)?.translator ?: it } ?: stringResource(R.string.none),
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    onClick = { dialog = "secondary" },
                )
                SwitchRow(stringResource(R.string.show_translation), prefs.showTranslation, { viewModel.setShowTranslation(it) })
                SwitchRow(stringResource(R.string.show_transliteration), prefs.showTransliteration, { viewModel.setShowTransliteration(it) })
            }
            SettingsGroup(stringResource(R.string.reading)) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.arabic_font_size), style = MaterialTheme.typography.bodyLarge)
                    Slider(value = prefs.arabicScale, onValueChange = { viewModel.setArabicScale(it) }, valueRange = 0.7f..2.0f, steps = 12)
                }
                SwitchRow(stringResource(R.string.night_reading_mode), prefs.nightMode, { viewModel.setNightMode(it) }, icon = Icons.Rounded.NightsStay)
                FontRow(state.fontStatus, prefs.useQuranFont, viewModel)
            }
            SettingsGroup(stringResource(R.string.audio)) {
                SettingRow(stringResource(R.string.reciter), subtitle = ReciterCatalog.byId(prefs.reciterId).name, icon = Icons.Rounded.Headphones, onClick = { dialog = "reciter" })
                SettingRow(stringResource(R.string.playback_speed), subtitle = "${prefs.playbackSpeed}x", icon = Icons.Rounded.Speed, onClick = { dialog = "speed" })
                SettingRow(stringResource(R.string.settings_downloads), subtitle = stringResource(R.string.downloads_subtitle), icon = Icons.Rounded.CloudDownload, onClick = onOpenDownloads)
            }
            InfoBanner(stringResource(R.string.quran_text_attribution))
            InfoBanner(stringResource(R.string.audio_copyright_note))
        }
    }

    val displayLocale = Formatters.currentLocale(LocalContext.current)
    val languageName: (String) -> String = { tag ->
        AppLanguage.fromTag(tag)?.nativeName
            ?: java.util.Locale.forLanguageTag(tag).getDisplayLanguage(displayLocale).ifBlank { tag }
    }
    when (dialog) {
        "primary" -> OptionDialog(
            title = stringResource(R.string.primary_translation),
            options = TranslationCatalog.editions.map { it.identifier },
            selected = prefs.translationEdition,
            label = { id -> TranslationCatalog.find(id)?.translator ?: id },
            subtitle = { id ->
                val lang = TranslationCatalog.find(id)?.languageTag.orEmpty()
                languageName(lang) + if (id in downloaded) " • " + stringResource(R.string.downloaded) else ""
            },
            onSelect = viewModel::setTranslation,
            onDismiss = { dialog = null },
        )
        "secondary" -> OptionDialog(
            title = stringResource(R.string.secondary_translation),
            options = listOf("") + TranslationCatalog.editions.map { it.identifier },
            selected = prefs.secondaryEdition ?: "",
            label = { id -> if (id.isEmpty()) stringResource(R.string.none) else TranslationCatalog.find(id)?.translator ?: id },
            subtitle = { id -> if (id.isEmpty()) null else languageName(TranslationCatalog.find(id)?.languageTag.orEmpty()) },
            onSelect = { id -> viewModel.setSecondary(id.ifEmpty { null }) },
            onDismiss = { dialog = null },
        )
        "reciter" -> OptionDialog(
            title = stringResource(R.string.reciter),
            options = ReciterCatalog.reciters,
            selected = ReciterCatalog.byId(prefs.reciterId),
            label = { it.name },
            subtitle = { r -> if (r.kind == ReciterKind.TRANSLATION) stringResource(R.string.translation_audio) else r.arabicName },
            onSelect = { viewModel.setReciter(it.id) },
            onDismiss = { dialog = null },
        )
        "speed" -> OptionDialog(
            title = stringResource(R.string.playback_speed),
            options = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f),
            selected = prefs.playbackSpeed,
            label = { "${it}x" },
            onSelect = viewModel::setSpeed,
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun FontRow(status: FontStatus, enabled: Boolean, viewModel: SettingsViewModel) {
    when (status) {
        FontStatus.INSTALLED -> {
            SwitchRow(
                stringResource(R.string.quran_font_amiri),
                enabled,
                { viewModel.setUseFont(it) },
                subtitle = stringResource(R.string.quran_font_license),
                icon = Icons.Rounded.TextFields,
            )
            SettingRow(stringResource(R.string.remove_font), icon = Icons.Rounded.Delete, onClick = { viewModel.removeFont() })
        }
        FontStatus.DOWNLOADING -> SettingRow(
            stringResource(R.string.quran_font_amiri),
            subtitle = stringResource(R.string.downloading),
            icon = Icons.Rounded.TextFields,
            trailing = { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) },
        )
        else -> SettingRow(
            stringResource(R.string.quran_font_amiri),
            subtitle = if (status == FontStatus.FAILED) stringResource(R.string.download_failed) else stringResource(R.string.quran_font_download),
            icon = Icons.Rounded.TextFields,
            onClick = { viewModel.downloadFont() },
        )
    }
}

// ----------------------------------------------------------------- Downloads

@Composable
fun DownloadsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    OnResume { viewModel.refresh() }
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.settings_downloads), onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SettingsGroup(stringResource(R.string.quran_texts)) {
                    if (state.editions.isEmpty()) {
                        SettingRow(stringResource(R.string.quran_download_title), subtitle = stringResource(R.string.quran_download_waiting), onClick = viewModel::retryQuranDownload)
                    }
                    state.editions.forEach { edition ->
                        SettingRow(
                            title = edition.englishName.ifBlank { edition.identifier },
                            subtitle = edition.name + " • " + edition.identifier,
                            trailing = {
                                if (edition.identifier != com.qiblio.app.data.remote.AlQuranApi.ARABIC_EDITION && edition.identifier !in QuranRepository.CORE_TRANSLATIONS) {
                                    IconButton(onClick = { viewModel.deleteEdition(edition.identifier) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                                    }
                                }
                            },
                        )
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.audio_storage_used, Formatter.formatShortFileSize(context, state.usedBytes)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            val running = state.downloadStates.filterValues { it is DownloadState.Running }
            items(running.keys.toList(), key = { "run-$it" }) { key ->
                val s = running[key] as DownloadState.Running
                val reciter = key.substringBefore('#')
                val surah = key.substringAfter('#').toIntOrNull() ?: 0
                QiblioCard {
                    Text("${state.surahNames[surah] ?: surah} • ${ReciterCatalog.byId(reciter).name}", style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.download_progress, s.done, s.total), style = MaterialTheme.typography.bodySmall)
                    androidx.compose.material3.TextButton(onClick = { viewModel.cancelAudio(reciter, surah) }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
            if (state.downloads.isEmpty() && running.isEmpty()) {
                item { InfoBanner(stringResource(R.string.no_audio_downloads)) }
            }
            items(state.downloads, key = { "${it.reciter}#${it.surahNumber}" }) { d ->
                QiblioCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${state.surahNames[d.surahNumber] ?: d.surahNumber}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                ReciterCatalog.byId(d.reciter).name + " • " + Formatter.formatShortFileSize(context, d.bytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.deleteAudio(d.reciter, d.surahNumber) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                }
            }
            item { InfoBanner(stringResource(R.string.downloads_help)) }
        }
    }
}

// ----------------------------------------------------------------- About & privacy

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenPrivacy: () -> Unit) {
    val brand = LocalQiblioColors.current
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.about_title), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QiblioCard {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.labelLarge, color = brand.gold)
                Text(stringResource(R.string.version_label, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SourceItem(R.string.src_quran_title, R.string.src_quran_text)
            SourceItem(R.string.src_translations_title, R.string.src_translations_text, url = "https://tanzil.net/trans/")
            SourceItem(R.string.src_audio_title, R.string.src_audio_text)
            SourceItem(R.string.src_hadith_title, R.string.src_hadith_text)
            SourceItem(R.string.src_prayer_title, R.string.src_prayer_text)
            SourceItem(R.string.src_geocoding_title, R.string.src_geocoding_text)
            SourceItem(R.string.src_font_title, R.string.src_font_text)
            SourceItem(R.string.src_platform_title, R.string.src_platform_text, url = "https://www.openstreetmap.org/copyright")
            SettingRow(stringResource(R.string.privacy_title), icon = Icons.Rounded.PrivacyTip, onClick = onOpenPrivacy)
        }
    }
}

@Composable
private fun SourceItem(title: Int, text: Int, url: String? = null) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    QiblioCard {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        if (url != null) {
            androidx.compose.material3.TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) {
                Text(url.removePrefix("https://").removeSuffix("/"))
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.privacy_title), onBack = onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Section title + text. The text describes the data flows the app really has (see docs/GIZLILIK_VERI_AKISI.md).
            listOf(
                R.string.privacy_h_intro to R.string.privacy_intro,
                R.string.privacy_h_controller to R.string.privacy_controller,
                R.string.privacy_h_location to R.string.privacy_location,
                R.string.privacy_h_device to R.string.privacy_data,
                R.string.privacy_h_account to R.string.privacy_account,
                R.string.privacy_h_purchases to R.string.privacy_purchases,
                R.string.privacy_h_feedback to R.string.privacy_feedback,
                R.string.privacy_h_notifications to R.string.privacy_notifications,
                R.string.privacy_h_network to R.string.privacy_network,
                R.string.privacy_h_server to R.string.privacy_platform,
                R.string.privacy_h_permissions to R.string.privacy_permissions,
                R.string.privacy_h_security to R.string.privacy_security,
                R.string.privacy_h_retention to R.string.privacy_retention,
                R.string.privacy_h_rights to R.string.privacy_rights,
                R.string.privacy_h_children to R.string.privacy_children,
                R.string.privacy_h_contact to R.string.privacy_contact,
            ).forEach { (title, body) ->
                QiblioCard {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(stringResource(R.string.privacy_updated), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
        }
    }
}
