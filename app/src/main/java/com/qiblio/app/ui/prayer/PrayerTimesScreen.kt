package com.qiblio.app.ui.prayer

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.prayer.PrayerTimes
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.home.prayerArt
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import com.qiblio.app.ui.common.tickerFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import javax.inject.Inject

data class PrayerTimesUiState(
    val settings: AppSettings? = null,
    val date: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val times: PrayerTimes? = null,
    val hijri: HijriDate? = null,
    val month: YearMonth = YearMonth.now(),
    val monthTimes: List<Pair<LocalDate, PrayerTimes?>> = emptyList(),
    val monthHijri: Map<LocalDate, HijriDate> = emptyMap(),
    val monthSpecial: Map<LocalDate, com.qiblio.app.domain.hijri.IslamicDay> = emptyMap(),
    val now: ZonedDateTime? = null,
)

@HiltViewModel
class PrayerTimesViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val prayerRepository: PrayerRepository,
) : ViewModel() {
    private val selectedDate = MutableStateFlow<LocalDate?>(null)
    private val selectedMonth = MutableStateFlow<YearMonth?>(null)

    // The minute ticker keeps "today", the highlighted prayer and the month table current while
    // the screen stays open across a prayer time or midnight.
    val state: StateFlow<PrayerTimesUiState> = combine(
        settingsRepository.settings,
        selectedDate,
        selectedMonth,
        tickerFlow(30_000),
    ) { s, d, m, _ ->
        val today = prayerRepository.today(s)
        val date = d ?: today
        val month = m ?: YearMonth.from(today)
        PrayerTimesUiState(
            settings = s,
            date = date,
            today = today,
            times = prayerRepository.timesFor(date, s),
            hijri = prayerRepository.hijri(date, s),
            month = month,
            monthTimes = prayerRepository.monthTimes(month, s),
            monthHijri = (1..month.lengthOfMonth()).mapNotNull { d ->
                val day = month.atDay(d)
                prayerRepository.hijri(day, s)?.let { day to it }
            }.toMap(),
            monthSpecial = prayerRepository.specialDaysBetween(month.atDay(1), month.lengthOfMonth(), s).associateBy { it.date },
            now = ZonedDateTime.now(prayerRepository.zoneOf(s.location)),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PrayerTimesUiState())

    fun shiftDay(days: Long) = selectedDate.update { (it ?: state.value.today).plusDays(days) }
    fun shiftMonth(months: Long) = selectedMonth.update { (it ?: state.value.month).plusMonths(months) }

    fun toggleNotification(prayer: Prayer) {
        val enabled = prayer in (state.value.settings?.notifications?.enabled ?: emptySet())
        viewModelScope.launch { settingsRepository.setPrayerNotification(prayer, !enabled) }
    }
}

@Composable
fun PrayerTimesScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenLocation: () -> Unit,
    viewModel: PrayerTimesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val settings = state.settings
    val brand = LocalQiblioColors.current

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(
            title = stringResource(R.string.prayer_times_title),
            subtitle = settings?.location?.let { loc ->
                val offset = runCatching { com.qiblio.app.domain.time.ZoneDisplay.offsetLabel(java.time.ZoneId.of(loc.zoneId), java.time.Instant.now()) }.getOrNull()
                listOfNotNull(loc.name, offset).joinToString(" · ")
            },
            onBack = onBack,
            actions = {
                IconButton(onClick = onOpenNotifications) { Icon(Icons.Rounded.Notifications, contentDescription = stringResource(R.string.settings_notifications), tint = brand.onHeader) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.settings_prayer), tint = brand.onHeader) }
            },
        )
        if (settings != null && settings.location == null) {
            EmptyState(
                title = stringResource(R.string.location_needed_title),
                message = stringResource(R.string.home_set_location),
                icon = Icons.Rounded.LocationOn,
                actionLabel = stringResource(R.string.action_choose_location),
                onAction = onOpenLocation,
            )
        } else if (settings != null) {
            Constrained(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                SegmentedTabs(
                    options = listOf(stringResource(R.string.tab_daily), stringResource(R.string.tab_monthly)),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
            if (tab == 0) DailyTimes(state, viewModel, onOpenSettings) else MonthlyCalendarView(state, viewModel)
        }
    }
}

@Composable
private fun DailyTimes(state: PrayerTimesUiState, viewModel: PrayerTimesViewModel, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val settings = state.settings ?: return
    val brand = LocalQiblioColors.current
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.shiftDay(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_previous)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Formatters.fullDate(context, state.date), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        state.hijri?.let { Text(Formatters.hijri(context, it), style = MaterialTheme.typography.bodySmall, color = brand.gold) }
                    }
                    IconButton(onClick = { viewModel.shiftDay(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next)) }
                }
            }
        }
        val times = state.times
        if (times == null) {
            item {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    InfoBanner(stringResource(R.string.prayer_unavailable_high_latitude), tone = BannerTone.WARNING)
                }
            }
        } else {
            items(Prayer.entries.toList()) { prayer ->
                val time = times[prayer]
                val isPast = state.now != null && state.date == state.today && time.isBefore(state.now)
                val enabled = prayer in settings.notifications.enabled
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    QiblioCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painterResource(prayerArt(prayer)),
                                contentDescription = null,
                                alpha = if (isPast) 0.5f else 1f,
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(stringResource(prayer.labelRes()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                Formatters.time(context, time),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(onClick = { viewModel.toggleNotification(prayer) }) {
                                Icon(
                                    if (enabled) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                                    contentDescription = stringResource(R.string.toggle_notification),
                                    tint = if (enabled) brand.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                QiblioCard(onClick = onOpenSettings) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.calculation_method), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(settings.prayerParams.method.labelRes()), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(settings.prayerParams.asrMethod.labelRes()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.prayer_accuracy_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** The month as the classic table (kept as an alternative view of the calendar). */
@Composable
internal fun MonthlyTable(state: PrayerTimesUiState, viewModel: PrayerTimesViewModel) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    Column(Modifier.fillMaxSize()) {
        Constrained(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.shiftMonth(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_previous)) }
                Text(
                    java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", Formatters.currentLocale(context)).format(state.month),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { viewModel.shiftMonth(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next)) }
            }
        }
        val scroll = rememberScrollState()
        Column(Modifier.horizontalScroll(scroll).padding(horizontal = 12.dp)) {
            Row(Modifier.padding(vertical = 8.dp)) {
                HeaderCell(stringResource(R.string.date), 70)
                Prayer.entries.forEach { HeaderCell(stringResource(it.labelRes()), 62) }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(state.monthTimes, key = { it.first.toString() }) { (date, times) ->
                    val isToday = date == state.today
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isToday) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .padding(vertical = 8.dp),
                    ) {
                        Column(Modifier.width(70.dp)) {
                            Text(Formatters.dayMonth(context, date), style = MaterialTheme.typography.labelLarge, color = if (isToday) brand.gold else MaterialTheme.colorScheme.onSurface)
                            Text(Formatters.weekdayShort(context, date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Prayer.entries.forEach { prayer ->
                            Text(
                                times?.let { Formatters.time(context, it[prayer]) } ?: "—",
                                modifier = Modifier.width(62.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Int) {
    Text(
        text,
        modifier = Modifier.width(width.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}
