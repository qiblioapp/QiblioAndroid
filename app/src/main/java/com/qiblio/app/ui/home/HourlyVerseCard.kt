package com.qiblio.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.catalog.HourlyVerses
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.repository.AyahView
import com.qiblio.app.data.repository.MarkType
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.model.TranslationCatalog
import com.qiblio.app.domain.widget.WidgetSchedule
import com.qiblio.app.ui.common.surahDisplayName
import com.qiblio.app.ui.common.tickerFlow
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.TimeZone
import javax.inject.Inject

data class HourlyVerseUi(
    val hour: Long,
    val ref: QuranRef,
    val ayahs: List<AyahView>,
    val reference: String,
    val translator: String?,
    val favorite: Boolean,
)

data class HourlyHistoryItem(val hour: Long, val reference: String, val meaning: String)

/**
 * "Saat Başı Ayet": the verse of the current local hour ([HourlyVerses]; the same verse as the widget
 * and the lock-screen notification). History is derived from the same deterministic plan, so nothing
 * is stored; favourites use the Quran favourites of the reader.
 */
@HiltViewModel
class HourlyVerseViewModel @Inject constructor(
    private val quran: QuranRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val hour = tickerFlow(30_000).map { now -> WidgetSchedule.localHourIndex(now, TimeZone.getDefault().getOffset(now)) }
        .distinctUntilChanged()

    val state: StateFlow<HourlyVerseUi?> = combine(
        hour, settings.settings, quran.surahs, quran.observeMarked(MarkType.FAVORITE),
    ) { h, s, surahs, favorites ->
        val ref = HourlyVerses.refFor(h)
        val ayahs = runCatching { quran.ayahsFor(ref, s.quran.copy(showTranslation = true)) }.getOrDefault(emptyList())
        if (ayahs.isEmpty()) return@combine null
        val name = surahs.firstOrNull { it.number == ref.surah }?.let { surahDisplayName(it, s.language) } ?: "${ref.surah}"
        HourlyVerseUi(
            hour = h,
            ref = ref,
            ayahs = ayahs,
            reference = referenceOf(ref, name),
            translator = TranslationCatalog.editions.firstOrNull { it.identifier == s.quran.translationEdition }?.translator,
            favorite = ayahs.all { it.global in favorites },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _history = MutableStateFlow<List<HourlyHistoryItem>>(emptyList())
    val history: StateFlow<List<HourlyHistoryItem>> = _history.asStateFlow()

    fun toggleFavorite() {
        val current = state.value ?: return
        viewModelScope.launch { current.ayahs.forEach { quran.setMark(it, MarkType.FAVORITE, !current.favorite) } }
    }

    /** The verses of the last 24 hours (newest first). */
    fun loadHistory() {
        val current = state.value ?: return
        viewModelScope.launch {
            val s = settings.current()
            val surahs = quran.surahs.first()
            _history.value = HourlyVerses.history(current.hour, 24).mapNotNull { (h, ref) ->
                val ayahs = runCatching { quran.ayahsFor(ref, s.quran.copy(showTranslation = true)) }.getOrDefault(emptyList())
                if (ayahs.isEmpty()) return@mapNotNull null
                val name = surahs.firstOrNull { it.number == ref.surah }?.let { surahDisplayName(it, s.language) } ?: "${ref.surah}"
                HourlyHistoryItem(h, referenceOf(ref, name), ayahs.mapNotNull { it.translation }.joinToString(" "))
            }
        }
    }

    private fun referenceOf(ref: QuranRef, name: String): String {
        val range = if (ref.toAyah > ref.fromAyah) "${ref.fromAyah}-${ref.toAyah}" else "${ref.fromAyah}"
        return "$name ${ref.surah}:$range"
    }
}

@Composable
fun HourlyVerseCard(onOpen: (Int, Int) -> Unit, viewModel: HourlyVerseViewModel = hiltViewModel()) {
    val verse by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    var showHistory by remember { mutableStateOf(false) }
    val brand = LocalQiblioColors.current
    val v = verse ?: return // nothing until the Quran text is on the device; no text is invented
    QiblioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.hourly_verse_title), icon = Icons.Rounded.Schedule, modifier = Modifier.weight(1f))
            IconButton(onClick = viewModel::toggleFavorite, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(
                    if (v.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(if (v.favorite) R.string.hourly_verse_unfavorite else R.string.hourly_verse_favorite),
                    tint = if (v.favorite) brand.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { viewModel.loadHistory(); showHistory = true }) {
                Icon(Icons.Rounded.History, contentDescription = stringResource(R.string.hourly_verse_history))
            }
        }
        Spacer(Modifier.height(10.dp))
        ArabicText(v.ayahs.joinToString(" ") { it.arabic + " " + ayahEndMark(it.number) })
        val meaning = v.ayahs.mapNotNull { it.translation }.joinToString(" ")
        if (meaning.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(meaning, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = brand.goldSoft)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(v.reference, style = MaterialTheme.typography.labelLarge, color = brand.gold)
                v.translator?.let {
                    Text(stringResource(R.string.hourly_verse_translator, it), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            TextButton(onClick = { onOpen(v.ref.surah, v.ref.fromAyah) }) { Text(stringResource(R.string.action_read)) }
        }
    }
    if (showHistory) {
        val zone = ZoneId.systemDefault()
        val clock = remember { DateTimeFormatter.ofPattern("HH:00") }
        AlertDialog(
            onDismissRequest = { showHistory = false },
            confirmButton = { TextButton(onClick = { showHistory = false }) { Text(stringResource(R.string.action_close)) } },
            title = { Text(stringResource(R.string.hourly_verse_history)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(history, key = { it.hour }) { item ->
                        // the hour index counts local hours; convert back to the wall-clock hour for display
                        val local = Instant.ofEpochMilli(item.hour * WidgetSchedule.HOUR_MS - TimeZone.getDefault().getOffset(item.hour * WidgetSchedule.HOUR_MS))
                            .atZone(zone)
                        Column {
                            Text(clock.format(local) + " · " + item.reference, style = MaterialTheme.typography.labelLarge, color = brand.gold)
                            if (item.meaning.isNotBlank()) {
                                Text(item.meaning, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
        )
    }
}
