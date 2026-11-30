package com.qiblio.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.CmsDao
import com.qiblio.app.data.repository.PrayerRepository
import com.qiblio.app.data.repository.RamadanDay
import com.qiblio.app.domain.hijri.HijriDate
import com.qiblio.app.domain.hijri.IslamicDay
import com.qiblio.app.domain.hijri.IslamicDayType
import com.qiblio.app.domain.hijri.SpecialDayKeys
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.prayer.FastDay
import com.qiblio.app.domain.prayer.PrayerSchedule
import com.qiblio.app.domain.prayer.RamadanCountdown
import com.qiblio.app.domain.prayer.RamadanCountdowns
import com.qiblio.app.domain.prayer.RamadanPhase
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.common.tickerFlow
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.platform.resolveGroups
import com.qiblio.app.ui.platform.str
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class CalendarDay(val date: LocalDate, val hijri: HijriDate?, val special: IslamicDay?)

data class HijriCalendarState(
    val month: YearMonth = YearMonth.now(),
    val today: LocalDate = LocalDate.now(),
    val days: List<CalendarDay?> = emptyList(),
    val upcoming: List<IslamicDay> = emptyList(),
    val offset: Int = 0,
    val todayHijri: HijriDate? = null,
    /** True when official (e.g. Diyanet) month starts are applied for the user's region. */
    val official: Boolean = false,
)

@HiltViewModel
class HijriCalendarViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val prayerRepository: PrayerRepository,
    cms: CmsDao,
) : ViewModel() {
    private val month = MutableStateFlow<YearMonth?>(null)

    val state: StateFlow<HijriCalendarState> = combine(settingsRepository.settings, month) { s, m -> build(s, m) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HijriCalendarState())

    /** Published panel texts about special days ("Dini günler"), keyed by the day they describe. */
    val dayArticles: StateFlow<Map<IslamicDayType, Int>> = combine(cms.observeType("special_day"), settingsRepository.settings) { items, s ->
        resolveGroups(items, s.language.tag).mapNotNull { item ->
            val key = runCatching { Json.parseToJsonElement(item.dataJson).jsonObject.str("key") }.getOrNull()
            SpecialDayKeys.typeOf(key)?.let { it to item.id }
        }.toMap()
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private fun build(settings: AppSettings, selected: YearMonth?): HijriCalendarState {
        val today = prayerRepository.today(settings)
        val ym = selected ?: YearMonth.from(today)
        val first = ym.atDay(1)
        val specials = prayerRepository.specialDaysBetween(first.minusDays(1), ym.lengthOfMonth() + 2, settings).associateBy { it.date }
        // Monday-first grid with leading blanks.
        val leading = (first.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
        val cells = MutableList<CalendarDay?>(leading) { null }
        for (d in 1..ym.lengthOfMonth()) {
            val date = ym.atDay(d)
            cells += CalendarDay(date, prayerRepository.hijri(date, settings), specials[date])
        }
        return HijriCalendarState(
            month = ym,
            today = today,
            days = cells,
            upcoming = prayerRepository.upcomingSpecialDays(settings, limit = 14),
            offset = settings.hijriOffset,
            todayHijri = prayerRepository.hijri(today, settings),
            official = prayerRepository.usesOfficialCalendar(settings),
        )
    }

    fun shift(months: Long) = month.update { (it ?: state.value.month).plusMonths(months) }
}

@Composable
fun HijriCalendarScreen(onBack: () -> Unit, onOpenArticle: (Int) -> Unit = {}, viewModel: HijriCalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dayArticles by viewModel.dayArticles.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val locale = Formatters.currentLocale(context)

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(
            title = stringResource(R.string.hijri_calendar_title),
            subtitle = state.todayHijri?.let { Formatters.hijri(context, it) },
            onBack = onBack,
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Constrained {
                    QiblioCard(contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.shift(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_previous)) }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(state.month),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                val firstH = state.days.firstNotNullOfOrNull { it?.hijri }
                                val lastH = state.days.lastOrNull()?.hijri
                                if (firstH != null && lastH != null) {
                                    val text = if (firstH.month == lastH.month) {
                                        "${Formatters.hijriMonth(context, firstH.month)} ${firstH.year}"
                                    } else {
                                        "${Formatters.hijriMonth(context, firstH.month)} – ${Formatters.hijriMonth(context, lastH.month)} ${lastH.year}"
                                    }
                                    Text(text, style = MaterialTheme.typography.bodySmall, color = brand.gold)
                                }
                            }
                            IconButton(onClick = { viewModel.shift(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next)) }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                            for (i in 0 until 7) {
                                Text(
                                    monday.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        state.days.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth()) {
                                for (i in 0 until 7) {
                                    val day = week.getOrNull(i)
                                    Box(Modifier.weight(1f).aspectRatio(0.82f).padding(2.dp)) {
                                        if (day != null) DayCell(day, isToday = day.date == state.today)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Constrained {
                    InfoBanner(
                        if (state.official) stringResource(R.string.hijri_calendar_note_official, state.offset)
                        else stringResource(R.string.hijri_calendar_note, state.offset),
                    )
                }
            }
            item {
                Constrained { SectionTitle(stringResource(R.string.special_days), icon = Icons.Rounded.Celebration) }
            }
            if (state.upcoming.isEmpty()) {
                item { EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.no_special_days), Icons.Rounded.Celebration) }
            }
            items(state.upcoming, key = { it.type.name + it.date }) { day ->
                val articleId = dayArticles[day.type]
                Constrained {
                    QiblioCard(contentPadding = PaddingValues(14.dp), onClick = articleId?.let { id -> { onOpenArticle(id) } }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(if (day.isNight) Icons.Rounded.NightsStay else Icons.Rounded.Celebration, contentDescription = null, tint = brand.gold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(day.type.labelRes()), style = MaterialTheme.typography.titleSmall)
                                Text(Formatters.fullDate(context, day.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    Formatters.hijri(context, day.hijri) + if (day.isNight) " • " + stringResource(R.string.night_of) else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = brand.gold,
                                )
                            }
                            val days = java.time.temporal.ChronoUnit.DAYS.between(state.today, day.date)
                            Text(
                                if (days == 0L) stringResource(R.string.today) else stringResource(R.string.in_days, days.toInt()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (articleId != null) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.day_open_details),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: CalendarDay, isToday: Boolean) {
    val brand = LocalQiblioColors.current
    val special = day.special != null
    Column(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isToday -> MaterialTheme.colorScheme.primary
                    special -> brand.gold.copy(alpha = 0.18f)
                    else -> Color.Transparent
                },
            )
            .then(if (special && !isToday) Modifier.border(1.dp, brand.gold, RoundedCornerShape(12.dp)) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            day.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
        day.hijri?.let {
            Text(
                it.day.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isToday) brand.goldSoft else brand.gold,
            )
        }
    }
}

// ----------------------------------------------------------------- Ramadan

data class RamadanState(
    val settings: AppSettings? = null,
    val hijriYear: Int = 0,
    val days: List<RamadanDay> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val fastDays: List<FastDay> = emptyList(),
    /** Maghrib on the day before the first fast: the first sahur night starts then. */
    val eveMaghrib: ZonedDateTime? = null,
    val zone: ZoneId? = null,
)

/** A computed sahur/iftar countdown plus its HH:MM:SS text. */
data class RamadanCountdownUi(val countdown: RamadanCountdown, val text: String)

/** Supplication of the day in the imsakiye (see [com.qiblio.app.data.catalog.IftarDuaRotation]). */
data class DailyIftarDua(val dayOfRamadan: Int, val view: com.qiblio.app.data.repository.DuaView, val iftarSpecific: Boolean)

@HiltViewModel
class RamadanViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val prayerRepository: PrayerRepository,
    private val duaRepository: com.qiblio.app.data.repository.DuaRepository,
) : ViewModel() {
    /** Today's day of Ramadan picks the dua; before Ramadan starts the first day's dua is shown. */
    val dailyDua: StateFlow<DailyIftarDua?> = settingsRepository.settings.map { s ->
        val (_, days) = prayerRepository.ramadan(s)
        val today = prayerRepository.today(s)
        val dayNumber = days.firstOrNull { it.date == today }?.dayOfRamadan ?: 1
        val day = com.qiblio.app.data.catalog.IftarDuaRotation.forDay(dayNumber)
        com.qiblio.app.data.catalog.DuaCatalog.byId(day.duaId)?.let { dua ->
            runCatching { duaRepository.resolve(dua, s) }.getOrNull()?.let { DailyIftarDua(dayNumber, it, day.isIftarSpecific) }
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val state: StateFlow<RamadanState> = settingsRepository.settings.map { s ->
        val (year, days) = prayerRepository.ramadan(s)
        val fast = days.mapNotNull { d -> d.times?.let { FastDay(d.dayOfRamadan, d.date, it.fajr, it.maghrib) } }
        val eve = days.firstOrNull()?.let { prayerRepository.timesFor(it.date.minusDays(1), s)?.maghrib }
        RamadanState(
            settings = s, hijriYear = year, days = days, today = prayerRepository.today(s),
            fastDays = fast, eveMaghrib = eve, zone = prayerRepository.zoneOf(s.location),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RamadanState())

    /** Live sahur / iftar countdown, updated every second. */
    val countdown: StateFlow<RamadanCountdownUi?> = combine(state, tickerFlow()) { st, millis ->
        val zone = st.zone
        if (zone == null || st.settings?.location == null) {
            null
        } else {
            val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
            RamadanCountdowns.compute(now, st.fastDays, st.eveMaghrib)
                ?.let { RamadanCountdownUi(it, PrayerSchedule.formatCountdown(it.remaining(now))) }
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Big sahur / iftar countdown used on the Ramadan screen and, during Ramadan, on the home screen. */
@Composable
fun RamadanCountdownCard(ui: RamadanCountdownUi, onClick: (() -> Unit)? = null) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val c = ui.countdown
    QiblioCard(onClick = onClick, containerColor = MaterialTheme.colorScheme.primaryContainer) {
        when (c.phase) {
            RamadanPhase.BEFORE -> Text(
                stringResource(R.string.ramadan_countdown_before, (c.daysUntil ?: 0L).toInt()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            RamadanPhase.ENDED -> Text(
                stringResource(R.string.ramadan_countdown_ended),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            RamadanPhase.UNTIL_SAHUR_END, RamadanPhase.UNTIL_IFTAR -> {
                val sahur = c.phase == RamadanPhase.UNTIL_SAHUR_END
                Text(
                    stringResource(if (sahur) R.string.ramadan_countdown_sahur else R.string.ramadan_countdown_iftar),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    ui.text,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = brand.gold,
                )
                c.target?.let { target ->
                    Text(
                        stringResource(
                            if (sahur) R.string.ramadan_countdown_at_sahur else R.string.ramadan_countdown_at_iftar,
                            c.dayOfRamadan ?: 0,
                            Formatters.time(context, target),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
fun RamadanScreen(onBack: () -> Unit, onOpenLocation: () -> Unit, viewModel: RamadanViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val countdown by viewModel.countdown.collectAsStateWithLifecycle()
    val settings = state.settings
    val iftarDua = DuaCatalog.byId("s_iftar")

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(
            title = stringResource(R.string.ramadan_title),
            subtitle = if (state.hijriYear > 0) stringResource(R.string.ramadan_year, state.hijriYear) else null,
            onBack = onBack,
        )
        if (settings != null && settings.location == null) {
            EmptyState(
                title = stringResource(R.string.location_needed_title),
                message = stringResource(R.string.home_set_location),
                icon = Icons.Rounded.LocationOn,
                actionLabel = stringResource(R.string.action_choose_location),
                onAction = onOpenLocation,
            )
        } else {
            val dailyDua by viewModel.dailyDua.collectAsStateWithLifecycle()
            RamadanList(state, countdown, iftarDua, dailyDua)
        }
    }
}

@Composable
private fun RamadanList(state: RamadanState, countdown: RamadanCountdownUi?, iftarDua: com.qiblio.app.domain.model.Dua?, dailyDua: DailyIftarDua?) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val settings = state.settings
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Constrained {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    countdown?.let { RamadanCountdownCard(it) }
                    InfoBanner(stringResource(R.string.ramadan_note))
                    if (iftarDua?.arabic != null) {
                        QiblioCard {
                            Text(stringResource(R.string.iftar_dua), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            ArabicText(iftarDua.arabic, scale = 0.9f)
                            val meaning = settings?.language?.tag?.let { iftarDua.meanings[it] } ?: iftarDua.meanings["en"]
                            meaning?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            iftarDua.hadith?.let {
                                Text(
                                    stringResource(R.string.source_hadith_short, stringResource(it.collection.labelRes()), it.number),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    dailyDua?.takeIf { !it.iftarSpecific }?.let { DailyIftarDuaCard(it) }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp, end = 8.dp)) {
                        Text(stringResource(R.string.day), Modifier.weight(0.7f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.date), Modifier.weight(1.3f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.sahur_ends), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        Text(stringResource(R.string.iftar), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        items(state.days, key = { it.date.toString() }) { day ->
            val isToday = day.date == state.today
            Constrained {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isToday) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(day.dayOfRamadan.toString(), Modifier.weight(0.7f), style = MaterialTheme.typography.titleSmall, color = if (isToday) brand.gold else MaterialTheme.colorScheme.onSurface)
                    Column(Modifier.weight(1.3f)) {
                        Text(Formatters.dayMonth(context, day.date), style = MaterialTheme.typography.bodyMedium)
                        Text(Formatters.weekdayShort(context, day.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(day.times?.let { Formatters.time(context, it.fajr) } ?: "—", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                    Text(day.times?.let { Formatters.time(context, it.maghrib) } ?: "—", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (state.days.isEmpty()) {
            item { EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.ramadan_unavailable), Icons.Rounded.NightsStay) }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** The rotating supplication of the day, with Arabic, transliteration, meaning, source and reliability. */
@Composable
private fun DailyIftarDuaCard(daily: DailyIftarDua) {
    val view = daily.view
    QiblioCard {
        Text(stringResource(R.string.ramadan_daily_dua_title, daily.dayOfRamadan), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        val arabic = view.arabic ?: view.ayahs.joinToString(" ") { it.arabic }.ifBlank { null }
        if (arabic != null) ArabicText(arabic, scale = 0.9f) else Text(stringResource(R.string.daily_waiting_quran), style = MaterialTheme.typography.bodySmall)
        val transliteration = view.transliteration ?: view.ayahs.mapNotNull { it.transliteration }.joinToString(" ").ifBlank { null }
        transliteration?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        val meaning = view.meaning ?: view.ayahs.mapNotNull { it.translation }.joinToString(" ").ifBlank { null }
        meaning?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        val source = view.dua.hadith?.let { h ->
            stringResource(R.string.source_hadith_short, stringResource(h.collection.labelRes()), h.number) + " · " +
                stringResource(h.grade.labelRes())
        } ?: view.dua.quran.firstOrNull()?.let { r ->
            stringResource(R.string.ramadan_dua_quran_source, com.qiblio.app.domain.quran.QuranMeta.turkishNames.getOrElse(r.surah - 1) { "" }, r.surah, if (r.toAyah > r.fromAyah) "${r.fromAyah}-${r.toAyah}" else "${r.fromAyah}")
        }
        source?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        // The note says "this is not a narration specific to iftar": never under the iftar narration itself.
        if (!daily.iftarSpecific) {
            Text(stringResource(R.string.ramadan_daily_dua_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

