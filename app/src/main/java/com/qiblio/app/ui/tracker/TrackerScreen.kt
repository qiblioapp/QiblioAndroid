package com.qiblio.app.ui.tracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.data.repository.WorshipRepository
import com.qiblio.app.domain.model.WorshipItem
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class TrackerState(
    val today: LocalDate = LocalDate.now(),
    val selected: LocalDate = LocalDate.now(),
    val log: Map<LocalDate, Set<WorshipItem>> = emptyMap(),
) {
    val week: List<LocalDate> get() = (6 downTo 0).map { today.minusDays(it.toLong()) }
    fun done(date: LocalDate) = log[date].orEmpty()
    val streak: Int
        get() {
            var count = 0
            val prayers = setOf(WorshipItem.FAJR, WorshipItem.DHUHR, WorshipItem.ASR, WorshipItem.MAGHRIB, WorshipItem.ISHA)
            // A day that is still in progress does not break the streak.
            var d = if (done(today).containsAll(prayers)) today else today.minusDays(1)
            while (done(d).containsAll(prayers)) {
                count++
                d = d.minusDays(1)
            }
            return count
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TrackerViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    prayerRepository: PrayerRepository,
    private val worshipRepository: WorshipRepository,
) : ViewModel() {
    private val selected = MutableStateFlow<LocalDate?>(null)
    private val today = settingsRepository.settings.map { prayerRepository.today(it) }

    val state: StateFlow<TrackerState> = today.flatMapLatest { t ->
        combine(worshipRepository.observe(t.minusDays(60), t), selected) { log, sel ->
            TrackerState(today = t, selected = sel ?: t, log = log)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackerState())

    fun select(date: LocalDate) = selected.update { date }

    fun shift(days: Long) {
        val next = state.value.selected.plusDays(days)
        if (!next.isAfter(state.value.today)) selected.update { next }
    }

    fun toggle(item: WorshipItem) {
        val date = state.value.selected
        val done = item in state.value.done(date)
        viewModelScope.launch { worshipRepository.set(date, item, !done) }
    }
}

@Composable
fun TrackerScreen(onBack: () -> Unit, viewModel: TrackerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val doneToday = state.done(state.selected)
    var period by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.tracker_title), subtitle = stringResource(R.string.tracker_streak, state.streak), onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Constrained {
                    com.qiblio.app.ui.components.SegmentedTabs(
                        options = listOf(stringResource(R.string.tracker_tab_week), stringResource(R.string.tracker_tab_month)),
                        selected = period,
                        onSelect = { period = it },
                    )
                }
            }
            if (period == 1) {
                monthContent(state, onSelect = { viewModel.select(it); period = 0 })
            } else item {
                Constrained {
                    QiblioCard {
                        SectionTitle(stringResource(R.string.tracker_week), icon = Icons.Rounded.BarChart)
                        Spacer(Modifier.height(12.dp))
                        val primary = MaterialTheme.colorScheme.primary
                        val track = MaterialTheme.colorScheme.surfaceContainerHigh
                        val gold = brand.gold
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            state.week.forEach { date ->
                                val ratio = state.done(date).size / WorshipItem.entries.size.toFloat()
                                Column(
                                    Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { viewModel.select(date) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Canvas(Modifier.size(width = 18.dp, height = 90.dp)) {
                                        drawRoundRect(color = track, cornerRadius = CornerRadius(9.dp.toPx()))
                                        val h = size.height * ratio
                                        drawRoundRect(
                                            color = if (date == state.selected) gold else primary,
                                            topLeft = Offset(0f, size.height - h),
                                            size = Size(size.width, h),
                                            cornerRadius = CornerRadius(9.dp.toPx()),
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        Formatters.weekdayShort(context, date),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (date == state.selected) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (period == 0) item {
                Constrained {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.shift(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_previous)) }
                        Text(
                            Formatters.fullDate(context, state.selected),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                        )
                        IconButton(onClick = { viewModel.shift(1) }, enabled = state.selected.isBefore(state.today)) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next))
                        }
                    }
                }
            }
            if (period == 0) items(WorshipItem.entries.toList(), key = { it.name }) { item ->
                val done = item in doneToday
                Constrained {
                    QiblioCard(onClick = { viewModel.toggle(item) }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(stringResource(item.labelRes()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (done) Text(stringResource(R.string.done), style = MaterialTheme.typography.labelMedium, color = brand.gold)
                        }
                    }
                }
            }
            item {
                Constrained {
                    Text(
                        stringResource(R.string.tracker_private_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

/** "Son 1 Ay": daily records, weekly and daily statistics, completion rates and progress (real records only). */
private fun androidx.compose.foundation.lazy.LazyListScope.monthContent(state: TrackerState, onSelect: (LocalDate) -> Unit) {
    val stats = com.qiblio.app.domain.worship.TrackerStats.period(state.log, state.today, 30)
    item {
        Constrained {
            QiblioCard {
                SectionTitle(stringResource(R.string.tracker_month_summary), icon = Icons.Rounded.BarChart)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.tracker_month_completion, stats.completionPercent, stats.totalDone, stats.possible), style = MaterialTheme.typography.titleMedium, color = LocalQiblioColors.current.gold)
                Text(stringResource(R.string.tracker_month_days, stats.activeDays, stats.fullPrayerDays, stats.bestStreak), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.tracker_month_average, String.format(java.util.Locale.getDefault(), "%.1f", stats.averagePerDay)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                val context = LocalContext.current
                com.qiblio.app.ui.platform.BarChart(
                    values = stats.perDay.map { it.toFloat() },
                    labels = listOf(Formatters.dayMonth(context, stats.days.first()), Formatters.dayMonth(context, stats.days.last())),
                )
            }
        }
    }
    item {
        Constrained {
            QiblioCard {
                SectionTitle(stringResource(R.string.tracker_month_weeks))
                Spacer(Modifier.height(6.dp))
                val context = LocalContext.current
                stats.weeks.forEach { w ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Formatters.dayMonth(context, w.from) + " – " + Formatters.dayMonth(context, w.to), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.tracker_percent, w.percent), style = MaterialTheme.typography.labelLarge)
                    }
                    androidx.compose.material3.LinearProgressIndicator(progress = { w.percent / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    item {
        Constrained {
            QiblioCard {
                SectionTitle(stringResource(R.string.tracker_month_items))
                Spacer(Modifier.height(6.dp))
                WorshipItem.entries.forEach { item ->
                    val count = stats.perItem[item] ?: 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(item.labelRes()), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.tracker_item_days, count, stats.days.size, stats.itemPercent(item)), style = MaterialTheme.typography.labelMedium)
                    }
                    androidx.compose.material3.LinearProgressIndicator(progress = { stats.itemPercent(item) / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    item {
        Constrained { SectionTitle(stringResource(R.string.tracker_month_daily)) }
    }
    items(stats.days.reversed(), key = { "day_$it" }) { date ->
        val done = state.done(date)
        val context = LocalContext.current
        Constrained {
            QiblioCard(onClick = { onSelect(date) }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Formatters.dayMonth(context, date) + " · " + Formatters.weekdayShort(context, date), style = MaterialTheme.typography.titleSmall)
                        if (done.isNotEmpty()) {
                            Text(WorshipItem.entries.filter { it in done }.map { stringResource(it.labelRes()) }.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(stringResource(R.string.tracker_no_record), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text("${done.size}/${WorshipItem.entries.size}", style = MaterialTheme.typography.labelLarge, color = if (date == state.selected) LocalQiblioColors.current.gold else MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

