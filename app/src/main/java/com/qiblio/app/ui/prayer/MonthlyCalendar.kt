package com.qiblio.app.ui.prayer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qiblio.app.R
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.home.prayerIcon
import com.qiblio.app.ui.theme.LocalQiblioColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/**
 * Monthly prayer times as a calendar: day cells with the Hijri day, today ringed in gold, past days
 * muted, special days marked; tapping a day shows its six times with colour codes. Months slide in
 * the direction of travel. On wide screens (tablets, landscape) the calendar and the selected day
 * stand side by side. The times are the same calculated values as the daily view; the classic table
 * stays available as the second view.
 */
@Composable
fun MonthlyCalendarView(state: PrayerTimesUiState, viewModel: PrayerTimesViewModel) {
    var view by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Constrained(Modifier.padding(horizontal = 16.dp)) {
            SegmentedTabs(
                options = listOf(stringResource(R.string.month_view_calendar), stringResource(R.string.month_view_table)),
                selected = view,
                onSelect = { view = it },
            )
        }
        if (view == 1) MonthlyTable(state, viewModel) else CalendarContent(state, viewModel)
    }
}

@Composable
private fun CalendarContent(state: PrayerTimesUiState, viewModel: PrayerTimesViewModel) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    // remember the selected day per month; default: today in the current month, else the 1st
    var selected by rememberSaveable(state.month.toString()) {
        mutableStateOf(if (state.today.year == state.month.year && state.today.month == state.month.month) state.today.toString() else state.month.atDay(1).toString())
    }
    var direction by remember { mutableIntStateOf(1) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val calendar: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                MonthHeader(state, onPrevious = { direction = -1; viewModel.shiftMonth(-1) }, onNext = { direction = 1; viewModel.shiftMonth(1) })
                AnimatedContent(
                    targetState = state.month,
                    transitionSpec = {
                        (slideInHorizontally(tween(260)) { w -> direction * w / 3 } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(200)) { w -> -direction * w / 3 } + fadeOut(tween(200))) using SizeTransform(clip = false)
                    },
                    label = "month",
                ) { _ ->
                    MonthGrid(state, LocalDate.parse(selected)) { selected = it.toString() }
                }
                Legend()
            }
        }
        val detail: @Composable (Modifier) -> Unit = { modifier ->
            DayDetail(state, LocalDate.parse(selected), modifier)
        }
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                calendar(Modifier.weight(1.15f).verticalScroll(rememberScrollState()))
                detail(Modifier.weight(1f).verticalScroll(rememberScrollState()))
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
                calendar(Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                detail(Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MonthHeader(state: PrayerTimesUiState, onPrevious: () -> Unit, onNext: () -> Unit) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val locale = Formatters.currentLocale(context)
    val hijriMonths = state.monthHijri.values.map { it.month to it.year }.distinct()
    val hijriRange = hijriMonths.joinToString(" – ") { (m, y) -> Formatters.hijriMonth(context, m) + " " + y }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_previous)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(state.month).replaceFirstChar { it.titlecase(locale) },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
            if (hijriRange.isNotBlank()) {
                Text(hijriRange, style = MaterialTheme.typography.labelMedium, color = brand.gold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next)) }
    }
}

@Composable
private fun MonthGrid(state: PrayerTimesUiState, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val locale = Formatters.currentLocale(context)
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val days = (0 until 7).map { firstDay.plus(it.toLong()) }
    val first = state.month.atDay(1)
    val leading = Math.floorMod(first.dayOfWeek.value - firstDay.value, 7)
    val cells = List(leading) { null } + (1..state.month.lengthOfMonth()).map { state.month.atDay(it) }
    val rows = cells.chunked(7)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(
                    d.getDisplayName(TextStyle.SHORT, locale),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (d == DayOfWeek.FRIDAY) brand.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        rows.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { i ->
                    val date = week.getOrNull(i)
                    Box(Modifier.weight(1f).padding(2.dp)) {
                        if (date != null) DayCell(state, date, date == selected) { onSelect(date) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(state: PrayerTimesUiState, date: LocalDate, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val isToday = date == state.today
    val isPast = date.isBefore(state.today)
    val special = state.monthSpecial[date]
    val hijri = state.monthHijri[date]
    val background = when {
        selected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer
        isPast -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val textColor = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val description = Formatters.fullDate(context, date) + (special?.let { ", " + stringResource(it.type.labelRes()) } ?: "")
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .then(if (isToday) Modifier.border(2.dp, brand.gold, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (isToday || selected) FontWeight.Bold else FontWeight.Medium),
            color = textColor,
            maxLines = 1,
        )
        hijri?.let {
            Text(it.day.toString(), style = MaterialTheme.typography.labelSmall, color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else brand.gold, maxLines = 1)
        }
        Box(Modifier.height(6.dp).padding(top = 2.dp), contentAlignment = Alignment.Center) {
            if (special != null) Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.onPrimary else brand.gold))
        }
    }
}

@Composable
private fun Legend() {
    val brand = LocalQiblioColors.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).border(2.dp, brand.gold, RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.today), style = MaterialTheme.typography.labelSmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(brand.gold))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.month_legend_special), style = MaterialTheme.typography.labelSmall)
        }
        Text(stringResource(R.string.month_legend_hijri), style = MaterialTheme.typography.labelSmall, color = brand.gold)
    }
}

/** Fixed colour per time of day, used as a marker next to the name (text stays in the theme colour). */
@Composable
fun prayerColor(prayer: Prayer): Color {
    val brand = LocalQiblioColors.current
    return when (prayer) {
        Prayer.FAJR -> Color(0xFF5C6BC0)
        Prayer.SUNRISE -> Color(0xFFF2A93B)
        Prayer.DHUHR -> brand.gold
        Prayer.ASR -> Color(0xFFB87333)
        Prayer.MAGHRIB -> Color(0xFFC0485F)
        Prayer.ISHA -> Color(0xFF3949AB)
    }
}

@Composable
private fun DayDetail(state: PrayerTimesUiState, date: LocalDate, modifier: Modifier) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val times = state.monthTimes.firstOrNull { it.first == date }?.second
    QiblioCard(modifier = modifier) {
        Text(Formatters.fullDate(context, date), style = MaterialTheme.typography.titleMedium, maxLines = 2)
        state.monthHijri[date]?.let { Text(Formatters.hijri(context, it), style = MaterialTheme.typography.bodySmall, color = brand.gold) }
        state.monthSpecial[date]?.let {
            Text(stringResource(it.type.labelRes()) + if (it.isNight) " · " + stringResource(R.string.night_of) else "",
                style = MaterialTheme.typography.labelLarge, color = brand.gold)
        }
        Spacer(Modifier.height(8.dp))
        if (times == null) {
            Text(stringResource(R.string.prayer_unavailable_high_latitude), style = MaterialTheme.typography.bodySmall)
        } else {
            Prayer.entries.forEach { prayer ->
                val isNext = state.now != null && date == state.today &&
                    Prayer.entries.firstOrNull { times[it].isAfter(state.now) } == prayer
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isNext) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(width = 4.dp, height = 22.dp).clip(RoundedCornerShape(2.dp)).background(prayerColor(prayer)))
                    Spacer(Modifier.width(10.dp))
                    Icon(prayerIcon(prayer), contentDescription = null, tint = prayerColor(prayer), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(prayer.labelRes()), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(Formatters.time(context, times[prayer]), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}
