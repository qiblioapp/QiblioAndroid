package com.qiblio.app.ui.platform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.local.db.WorshipDao
import com.qiblio.app.data.platform.GoalEntity
import com.qiblio.app.data.platform.GoalLogEntity
import com.qiblio.app.data.platform.GoalType
import com.qiblio.app.data.platform.HatimProgress
import com.qiblio.app.data.platform.KazaItem
import com.qiblio.app.data.platform.PersonalRepository
import com.qiblio.app.data.platform.PremiumGate
import com.qiblio.app.data.platform.TasbihLogEntity
import com.qiblio.app.domain.model.WorshipItem
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@Composable
fun prayerLabel(key: String): String = when (key) {
    "FAJR" -> stringResource(R.string.prayer_fajr)
    "DHUHR" -> stringResource(R.string.prayer_dhuhr)
    "ASR" -> stringResource(R.string.prayer_asr)
    "MAGHRIB" -> stringResource(R.string.prayer_maghrib)
    "ISHA" -> stringResource(R.string.prayer_isha)
    else -> stringResource(R.string.prayer_witr)
}

// ============================================================================ kaza (missed prayers)
data class KazaUi(val items: List<KazaItem> = emptyList(), val daily: List<Pair<LocalDate, Int>> = emptyList()) {
    val owed get() = items.sumOf { it.owed }
    val done get() = items.sumOf { it.done }
}

@HiltViewModel
class KazaViewModel @Inject constructor(private val repo: PersonalRepository) : ViewModel() {
    val state: StateFlow<KazaUi> = combine(repo.kaza, repo.kazaLogSince(30)) { items, logs ->
        val today = LocalDate.now()
        val byDay = logs.filter { it.delta > 0 }.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.delta } }
        KazaUi(items, (29 downTo 0).map { today.minusDays(it.toLong()) }.map { it to (byDay[it.toString()] ?: 0) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KazaUi())

    fun setOwed(prayer: String, owed: Int) = viewModelScope.launch { repo.setKazaOwed(prayer, owed) }
    fun mark(prayer: String, delta: Int) = viewModelScope.launch { repo.markKaza(prayer, delta) }
    fun setAllFromDays(days: Int) = viewModelScope.launch {
        state.value.items.forEach { repo.setKazaOwed(it.prayer, it.done + days) }
    }
}

@Composable
fun KazaScreen(onBack: () -> Unit, viewModel: KazaViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<KazaItem?>(null) }
    var fromDays by remember { mutableStateOf(false) }
    PlatformScaffold(stringResource(R.string.kaza_title), onBack) {
        item { InfoBanner(stringResource(R.string.kaza_intro)) }
        item {
            WideCard {
                Text(stringResource(R.string.kaza_total, state.done, state.owed), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { if (state.owed > 0) state.done / state.owed.toFloat() else 0f }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { fromDays = true }) { Text(stringResource(R.string.kaza_from_days)) }
            }
        }
        items(state.items, key = { it.prayer }) { item ->
            WideCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(prayerLabel(item.prayer), style = MaterialTheme.typography.titleMedium)
                        SmallCaption(stringResource(R.string.kaza_item_status, item.remaining, item.done, item.owed))
                    }
                    TextButton(onClick = { editing = item }) { Text(stringResource(R.string.kaza_set_debt)) }
                }
                LinearProgressIndicator(progress = { if (item.owed > 0) item.done / item.owed.toFloat() else 0f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { viewModel.mark(item.prayer, 1) }, enabled = item.remaining > 0) { Text(stringResource(R.string.kaza_mark_done)) }
                    OutlinedButton(onClick = { viewModel.mark(item.prayer, -1) }, enabled = item.done > 0) { Text(stringResource(R.string.kaza_undo)) }
                }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.kaza_chart_title))
                BarChart(state.daily.map { it.second.toFloat() }, listOf(stringResource(R.string.days_ago, 30), stringResource(R.string.today)))
            }
        }
        item { SmallCaption(stringResource(R.string.kaza_madhhab_note)) }
        item { SmallCaption(stringResource(R.string.tracker_private_note)) }
    }
    editing?.let { item ->
        NumberDialog(stringResource(R.string.kaza_set_debt_for, prayerLabel(item.prayer)), item.owed, onDismiss = { editing = null }) {
            viewModel.setOwed(item.prayer, it); editing = null
        }
    }
    if (fromDays) {
        NumberDialog(stringResource(R.string.kaza_from_days_question), 0, onDismiss = { fromDays = false }) {
            viewModel.setAllFromDays(it); fromDays = false
        }
    }
}

@Composable
fun NumberDialog(title: String, initial: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (initial > 0) initial.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { NumberInput(text, { text = it }, stringResource(R.string.label_number)) },
        confirmButton = { TextButton(onClick = { onSave(text.toIntOrNull() ?: 0) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ============================================================================ hatim
data class HatimUi(val hatims: List<HatimProgress> = emptyList(), val multiLocked: Boolean = false)

@HiltViewModel
class HatimViewModel @Inject constructor(private val repo: PersonalRepository, gate: PremiumGate) : ViewModel() {
    val state: StateFlow<HatimUi> = combine(repo.hatims, gate.status) { list, status ->
        HatimUi(list, status.isLocked(PremiumGate.MULTI_HATIM))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HatimUi())

    fun start(title: String, daily: Int, days: Int?) = viewModelScope.launch {
        repo.startHatim(title, daily, days?.takeIf { it > 0 }?.let { LocalDate.now().plusDays(it.toLong()) })
    }

    fun readUntil(id: Long, page: Int) = viewModelScope.launch { repo.readUntil(id, page) }
    fun delete(id: Long) = viewModelScope.launch { repo.deleteHatim(id) }
}

@Composable
fun HatimScreen(onBack: () -> Unit, onOpenReader: (Int, Int) -> Unit, onOpenPremium: () -> Unit, viewModel: HatimViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<HatimProgress?>(null) }
    var deleting by remember { mutableStateOf<HatimProgress?>(null) }
    val active = state.hatims.count { it.hatim.completedDate == null }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    PlatformScaffold(stringResource(R.string.hatim_title), onBack) {
        item { InfoBanner(stringResource(R.string.hatim_intro)) }
        item {
            if (state.multiLocked && active >= 1) {
                InfoBanner(stringResource(R.string.premium_feature_locked), tone = BannerTone.WARNING, icon = Icons.Rounded.Lock,
                    actionLabel = stringResource(R.string.premium_title), onAction = onOpenPremium)
            } else {
                FilledTonalButton(onClick = { showNew = true }) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.hatim_new)) }
            }
        }
        if (state.hatims.isEmpty()) item { EmptyState(stringResource(R.string.hatim_empty_title), stringResource(R.string.hatim_empty_text), Icons.Rounded.Add) }
        items(state.hatims, key = { it.hatim.id }) { p ->
            WideCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.hatim.title, style = MaterialTheme.typography.titleMedium)
                        SmallCaption(if (p.hatim.completedDate != null) stringResource(R.string.hatim_completed_on, p.hatim.completedDate)
                        else stringResource(R.string.hatim_progress, "${(p.percent * 100).toInt()}%", p.hatim.currentPage, p.juz))
                    }
                    IconButton(onClick = { deleting = p }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                }
                LinearProgressIndicator(progress = { p.percent }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                if (p.hatim.completedDate == null) {
                    SmallCaption(stringResource(R.string.hatim_today, p.pagesToday, p.hatim.dailyPages))
                    p.estimatedFinish(LocalDate.now())?.let { SmallCaption(stringResource(R.string.hatim_estimate, it.format(dateFormat))) }
                    p.hatim.targetDate?.let { SmallCaption(stringResource(R.string.hatim_target, LocalDate.parse(it).format(dateFormat))) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        FilledTonalButton(onClick = { reading = p }) { Text(stringResource(R.string.hatim_record)) }
                        OutlinedButton(onClick = { viewModel.readUntil(p.hatim.id, p.hatim.currentPage + p.hatim.dailyPages.coerceAtLeast(1) - 1) }) {
                            Text(stringResource(R.string.hatim_add_daily, p.hatim.dailyPages.coerceAtLeast(1)))
                        }
                    }
                }
            }
        }
        item { SmallCaption(stringResource(R.string.hatim_pages_note)) }
    }
    if (showNew) NewHatimDialog(onDismiss = { showNew = false }) { title, daily, days -> viewModel.start(title, daily, days); showNew = false }
    reading?.let { p ->
        NumberDialog(stringResource(R.string.hatim_last_page_question), p.hatim.currentPage, onDismiss = { reading = null }) {
            viewModel.readUntil(p.hatim.id, it); reading = null
        }
    }
    deleting?.let { p ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.hatim_delete_question)) },
            text = { Text(p.hatim.title) },
            confirmButton = { TextButton(onClick = { viewModel.delete(p.hatim.id); deleting = null }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } })
    }
}

@Composable
private fun NewHatimDialog(onDismiss: () -> Unit, onSave: (String, Int, Int?) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var daily by rememberSaveable { mutableStateOf("20") }
    var days by rememberSaveable { mutableStateOf("30") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.hatim_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it.take(60) }, label = { Text(stringResource(R.string.hatim_name)) }, singleLine = true)
                NumberInput(daily, { daily = it }, stringResource(R.string.hatim_daily_pages))
                NumberInput(days, { days = it }, stringResource(R.string.hatim_target_days))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, daily.toIntOrNull() ?: 0, days.toIntOrNull()) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ============================================================================ daily goals
data class GoalsUi(val goals: List<GoalEntity> = emptyList(), val today: Map<Long, Int> = emptyMap(), val week: List<Int> = emptyList())

@HiltViewModel
class GoalsViewModel @Inject constructor(private val repo: PersonalRepository) : ViewModel() {
    val state: StateFlow<GoalsUi> = combine(repo.goals, repo.goalLogsSince(7)) { goals, logs ->
        val today = LocalDate.now()
        fun done(day: LocalDate, list: List<GoalLogEntity>) =
            goals.count { g -> (list.firstOrNull { it.goalId == g.id && it.date == day.toString() }?.value ?: 0) >= g.dailyTarget }
        GoalsUi(goals, logs.filter { it.date == today.toString() }.associate { it.goalId to it.value },
            (6 downTo 0).map { done(today.minusDays(it.toLong()), logs) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsUi())

    fun add(type: GoalType, title: String, target: Int) = viewModelScope.launch { repo.addGoal(type, title, target) }
    fun set(goal: GoalEntity, value: Int) = viewModelScope.launch { repo.setGoalProgress(goal.id, value) }
    fun archive(goal: GoalEntity) = viewModelScope.launch { repo.archiveGoal(goal.id) }
}

@Composable
fun goalTypeLabel(type: String): String = when (type) {
    GoalType.QURAN_PAGES.name -> stringResource(R.string.goal_quran)
    GoalType.DHIKR.name -> stringResource(R.string.goal_dhikr)
    GoalType.DUA.name -> stringResource(R.string.goal_dua)
    GoalType.SALAWAT.name -> stringResource(R.string.goal_salawat)
    GoalType.NAFILE.name -> stringResource(R.string.goal_nafile)
    else -> stringResource(R.string.goal_custom)
}

@Composable
fun GoalsScreen(onBack: () -> Unit, viewModel: GoalsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GoalEntity?>(null) }
    PlatformScaffold(stringResource(R.string.goals_title), onBack) {
        item { FilledTonalButton(onClick = { adding = true }) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.goals_add)) } }
        if (state.goals.isEmpty()) item { EmptyState(stringResource(R.string.goals_empty_title), stringResource(R.string.goals_empty_text), Icons.Rounded.Add) }
        items(state.goals, key = { it.id }) { g ->
            val value = state.today[g.id] ?: 0
            WideCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.title.ifBlank { goalTypeLabel(g.type) }, style = MaterialTheme.typography.titleMedium)
                        SmallCaption(goalTypeLabel(g.type) + " · " + stringResource(R.string.goal_today_progress, value, g.dailyTarget))
                    }
                    IconButton(onClick = { viewModel.archive(g) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                }
                LinearProgressIndicator(progress = { (value / g.dailyTarget.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { viewModel.set(g, value + 1) }) { Text("+1") }
                    OutlinedButton(onClick = { viewModel.set(g, value + 10) }) { Text("+10") }
                    TextButton(onClick = { editing = g }) { Text(stringResource(R.string.goal_set_value)) }
                }
            }
        }
        if (state.goals.isNotEmpty()) item {
            WideCard {
                SectionTitle(stringResource(R.string.goals_week_chart))
                BarChart(state.week.map { it.toFloat() }, listOf(stringResource(R.string.days_ago, 7), stringResource(R.string.today)))
            }
        }
    }
    if (adding) AddGoalDialog(onDismiss = { adding = false }) { type, title, target -> viewModel.add(type, title, target); adding = false }
    editing?.let { g -> NumberDialog(g.title.ifBlank { goalTypeLabel(g.type) }, state.today[g.id] ?: 0, onDismiss = { editing = null }) { viewModel.set(g, it); editing = null } }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AddGoalDialog(onDismiss: () -> Unit, onSave: (GoalType, String, Int) -> Unit) {
    var type by rememberSaveable { mutableStateOf(GoalType.QURAN_PAGES) }
    var title by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("5") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.goals_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoalType.entries.forEach { t -> FilterChip(selected = t == type, onClick = { type = t }, label = { Text(goalTypeLabel(t.name)) }) }
                }
                OutlinedTextField(title, { title = it.take(60) }, label = { Text(stringResource(R.string.goal_name_optional)) }, singleLine = true)
                NumberInput(target, { target = it }, stringResource(R.string.goal_daily_target))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(type, title, target.toIntOrNull() ?: 1) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ============================================================================ statistics (prayers + tesbih)
data class StatsUi(
    val month: YearMonth = YearMonth.now(),
    val prayersPerDay: List<Int> = emptyList(),
    val perPrayer: Map<String, Int> = emptyMap(),
    val monthLocked: Boolean = false,
    val tasbihWeek: List<Int> = emptyList(),
    val tasbihToday: Int = 0,
    val tasbihByLabel: List<Pair<String, Int>> = emptyList(),
    val history: List<TasbihLogEntity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WorshipStatsViewModel @Inject constructor(
    private val worshipDao: WorshipDao,
    repo: PersonalRepository,
    gate: PremiumGate,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val prayers = listOf(WorshipItem.FAJR, WorshipItem.DHUHR, WorshipItem.ASR, WorshipItem.MAGHRIB, WorshipItem.ISHA).map { it.name }

    private val monthData = month.flatMapLatest { m ->
        worshipDao.observeRange(m.atDay(1).toString(), m.atEndOfMonth().toString()).map { m to it }
    }

    val state: StateFlow<StatsUi> = combine(monthData, repo.tasbihSince(30), gate.status) { (m, logs), tasbih, status ->
        val done = logs.filter { it.value > 0 && it.item in prayers }
        val today = LocalDate.now()
        StatsUi(
            month = m,
            prayersPerDay = (1..m.lengthOfMonth()).map { d -> done.count { it.date == m.atDay(d).toString() } },
            perPrayer = prayers.associateWith { p -> done.count { it.item == p } },
            monthLocked = m != YearMonth.now() && status.isLocked(PremiumGate.ADVANCED_STATS),
            tasbihWeek = (6 downTo 0).map { back -> tasbih.filter { it.date == today.minusDays(back.toLong()).toString() }.sumOf { it.count } },
            tasbihToday = tasbih.filter { it.date == today.toString() }.sumOf { it.count },
            tasbihByLabel = tasbih.groupBy { it.label }.map { (k, v) -> k to v.sumOf { it.count } }.sortedByDescending { it.second },
            history = tasbih.take(60),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUi())

    fun shiftMonth(delta: Long) {
        val next = month.value.plusMonths(delta)
        if (!next.isAfter(YearMonth.now())) month.value = next
    }
}

@Composable
fun WorshipStatsScreen(onBack: () -> Unit, onOpenTesbih: () -> Unit, viewModel: WorshipStatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val monthFormat = remember { DateTimeFormatter.ofPattern("LLLL yyyy") }
    PlatformScaffold(stringResource(R.string.stats_title), onBack) {
        item {
            WideCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.shiftMonth(-1) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_previous)) }
                    Text(state.month.format(monthFormat), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewModel.shiftMonth(1) }, enabled = state.month != YearMonth.now()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.action_next))
                    }
                }
                if (state.monthLocked) {
                    InfoBanner(stringResource(R.string.premium_feature_locked), tone = BannerTone.WARNING, icon = Icons.Rounded.Lock)
                } else {
                    val total = state.prayersPerDay.sum()
                    val possible = state.prayersPerDay.size * 5
                    Text(stringResource(R.string.stats_prayers_month, total, possible), style = MaterialTheme.typography.bodyLarge)
                    BarChart(state.prayersPerDay.map { it.toFloat() }, listOf("1", state.prayersPerDay.size.toString()), highlightLast = false)
                    Spacer(Modifier.height(8.dp))
                    state.perPrayer.forEach { (p, count) ->
                        Row { Text(prayerLabel(p), Modifier.weight(1f)); Text("$count / ${state.prayersPerDay.size}") }
                    }
                }
                SmallCaption(stringResource(R.string.stats_prayers_source))
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.tesbih_stats_title))
                Text(stringResource(R.string.tesbih_today_total, state.tasbihToday), style = MaterialTheme.typography.bodyLarge)
                BarChart(state.tasbihWeek.map { it.toFloat() }, listOf(stringResource(R.string.days_ago, 7), stringResource(R.string.today)))
                Spacer(Modifier.height(8.dp))
                state.tasbihByLabel.take(8).forEach { (label, count) -> Row { Text(label, Modifier.weight(1f)); Text(count.toString()) } }
                TextButton(onClick = onOpenTesbih) { Text(stringResource(R.string.tesbih_title)) }
            }
        }
        item { SectionTitle(stringResource(R.string.tesbih_history)) }
        if (state.history.isEmpty()) item { SmallCaption(stringResource(R.string.tesbih_history_empty)) }
        items(state.history, key = { it.date + it.presetId }) { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(row.date, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(96.dp))
                Text(row.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(row.count.toString(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        item { SmallCaption(stringResource(R.string.tracker_private_note)) }
    }
}
