package com.qiblio.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.data.repository.DailyAyah
import com.qiblio.app.data.repository.DuaView
import com.qiblio.app.data.repository.HadithRepository
import com.qiblio.app.data.repository.HadithView
import com.qiblio.app.data.repository.QuranSyncState
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.HadithCollection
import com.qiblio.app.domain.model.QuranRef
import com.qiblio.app.domain.prayer.Prayer
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.ui.calendar.RamadanCountdownCard
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.copyText
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.common.shareText
import com.qiblio.app.ui.common.surahDisplayName
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.AutoSizeText
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.GradientHeader
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.MiniPlayer
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioLogo
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.theme.LocalQiblioColors
import android.widget.Toast
import com.qiblio.app.ui.platform.rememberPlatformConfig

@Composable
fun HomeScreen(
    onOpenReader: (Int, Int) -> Unit,
    onOpenQibla: () -> Unit,
    onOpenTesbih: () -> Unit,
    onOpenPrayerTimes: () -> Unit,
    onOpenEsma: () -> Unit,
    onOpenHijri: () -> Unit,
    onOpenRamadan: () -> Unit,
    onOpenTracker: () -> Unit,
    onOpenDua: (String) -> Unit,
    onOpenHadith: (String, Int) -> Unit,
    onOpenLocation: () -> Unit,
    onOpenQuran: () -> Unit,
    onOpenMevlid: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings = state.settings ?: return
    val language = settings.language
    val platformConfig = rememberPlatformConfig()

    LaunchedEffect(state.message) {
        if (state.message != null) {
            Toast.makeText(context, R.string.error_audio, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (player.hasMedia) 96.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                HomeHeader(state = state, onOpenLocation = onOpenLocation, onOpenPrayerTimes = onOpenPrayerTimes)
            }
            platformConfig?.maintenance?.takeIf { it.active }?.let { maintenance ->
                item(key = "maintenance") {
                    Constrained(Modifier.padding(horizontal = 16.dp)) {
                        InfoBanner(maintenance.message.ifBlank { stringResource(R.string.maintenance_default) }, tone = BannerTone.WARNING)
                    }
                }
            }
            item(key = "times") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    if (settings.location == null) {
                        InfoBanner(
                            text = stringResource(R.string.home_set_location),
                            icon = Icons.Rounded.LocationOn,
                            actionLabel = stringResource(R.string.action_choose),
                            onAction = onOpenLocation,
                        )
                    } else if (state.prayerUnavailable) {
                        InfoBanner(text = stringResource(R.string.prayer_unavailable_high_latitude), tone = BannerTone.WARNING)
                    } else {
                        state.prayer?.let { TodayTimesCard(it, onOpenPrayerTimes) }
                    }
                }
            }
            if (settings.location != null && settings.notifications.enabled.isNotEmpty()) {
                item(key = "alerts") {
                    AlertHealthBanner(onFix = onOpenNotificationSettings)
                }
            }
            state.ramadan?.let { ramadan ->
                item(key = "ramadan") {
                    Constrained(Modifier.padding(horizontal = 16.dp)) {
                        RamadanCountdownCard(ramadan, onClick = onOpenRamadan)
                    }
                }
            }
            item(key = "zone") { ZoneChangeBanner(onOpenLocation = onOpenLocation) }
            item(key = "actions") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    QuickActions(
                        onOpenQibla = onOpenQibla,
                        onOpenTesbih = onOpenTesbih,
                        onOpenPrayerTimes = onOpenPrayerTimes,
                        onOpenEsma = onOpenEsma,
                        onOpenHijri = onOpenHijri,
                        onOpenRamadan = onOpenRamadan,
                        onOpenTracker = onOpenTracker,
                        onOpenQuran = onOpenQuran,
                    )
                }
            }
            item(key = "continue") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    ContinueReadingCard(
                        surah = state.lastRead?.surahNumber,
                        ayah = state.lastRead?.ayahNumber,
                        names = state.surahNames,
                        onOpen = { s, a -> onOpenReader(s, a) },
                        onStart = { onOpenReader(1, 0) },
                    )
                }
            }
            if (!state.quranReady) {
                item(key = "sync") {
                    Constrained(Modifier.padding(horizontal = 16.dp)) {
                        SyncCard(state.sync, onRetry = viewModel::retrySync)
                    }
                }
            }
            // Order: Mevlid-i Şerif directly above "Yaklaşan Mübarek Günler", which is directly above "Günün Ayeti".
            item(key = "mevlid") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    MevlidHomeCard(onOpen = onOpenMevlid)
                }
            }
            if (state.upcomingDays.isNotEmpty()) {
                item(key = "special") {
                    Constrained(Modifier.padding(horizontal = 16.dp)) {
                        UpcomingDaysCard(state.upcomingDays, onOpen = onOpenHijri, officialHijri = state.officialHijri)
                    }
                }
            }
            item(key = "ayah") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    DailyAyahCard(
                        ayah = state.daily?.ayah,
                        quranReady = state.quranReady,
                        names = state.surahNames,
                        onPlay = viewModel::play,
                        onOpen = { ref -> onOpenReader(ref.surah, ref.fromAyah) },
                    )
                }
            }
            item(key = "hourly") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    HourlyVerseCard(onOpen = onOpenReader)
                }
            }
            item(key = "dua") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    DailyDuaCard(
                        dua = state.daily?.dua,
                        quranReady = state.quranReady,
                        names = state.surahNames,
                        onPlay = { refs -> viewModel.playAll(refs) },
                        onOpen = onOpenDua,
                    )
                }
            }
            item(key = "hadith") {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    DailyHadithCard(
                        hadith = state.daily?.hadith,
                        onOpen = { h -> onOpenHadith(h.collection.apiKey, h.number) },
                    )
                }
            }
            item(key = "quotes") {
                QuotesSection(quranReady = state.quranReady, onOpenReader = onOpenReader)
            }
        }
        MiniPlayer(
            state = player,
            onPlayPause = viewModel::togglePlayPause,
            onNext = viewModel::nextTrack,
            onPrevious = viewModel::previousTrack,
            onStop = viewModel::stopPlayback,
            onSpeed = viewModel::cycleSpeed,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun HomeHeader(state: HomeUiState, onOpenLocation: () -> Unit, onOpenPrayerTimes: () -> Unit) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val settings = state.settings ?: return
    // §16: header image for the active prayer period; it changes with the period (the home state ticks every second)
    // and cross-fades. Without prayer times (no location yet) the gradient header stays.
    val period = state.prayer?.let { com.qiblio.app.domain.time.HeaderPeriods.at(java.time.ZonedDateTime.now(it.times.zone), it.times) }
    val art = HeaderArtwork.has(period)
    GradientHeader(
        backdrop = { PrayerHeaderBackdrop(period, Modifier.matchParentSize()) },
        showPattern = !art,
    ) {
        Constrained {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QiblioLogo(Modifier.weight(1f))
                    Surface(
                        shape = CircleShape,
                        // over a header picture the chip and the card are dark glass, so the text keeps its contrast
                        color = if (art) Color.Black.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenLocation),
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = brand.gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                settings.location?.name ?: stringResource(R.string.location_not_set),
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                state.today?.let {
                    Text(Formatters.fullDate(context, it), color = brand.onHeaderMuted, style = MaterialTheme.typography.bodyMedium)
                }
                state.hijri?.let {
                    Text(Formatters.hijri(context, it), color = brand.gold, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(18.dp))
                val prayer = state.prayer
                if (prayer != null) {
                    val animated by animateFloatAsState(targetValue = prayer.progress, label = "progress")
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (art) Color.Black.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.10f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenPrayerTimes),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(stringResource(R.string.next_prayer), color = brand.onHeaderMuted, style = MaterialTheme.typography.labelMedium)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    stringResource(prayer.next.prayer.labelRes()),
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(Formatters.time(context, prayer.next.time), color = brand.gold, style = MaterialTheme.typography.headlineMedium)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                prayer.countdown,
                                color = Color.White,
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Light, letterSpacing = 2.sp),
                            )
                            Text(stringResource(R.string.time_remaining), color = brand.onHeaderMuted, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { animated },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = brand.gold,
                                trackColor = Color.White.copy(alpha = 0.15f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun TodayTimesCard(block: PrayerBlock, onOpen: () -> Unit) {
    val context = LocalContext.current
    QiblioCard(onClick = onOpen, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Prayer.entries.forEach { prayer ->
                val isCurrent = block.current.prayer == prayer && block.current.time.toLocalDate() == block.times.date
                val isNext = block.next.prayer == prayer && block.next.time.toLocalDate() == block.times.date
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painterResource(prayerArt(prayer)),
                        contentDescription = null,
                        modifier = Modifier.size(if (isNext) 30.dp else 26.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    AutoSizeText(
                        stringResource(prayer.labelRes()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        minScale = 0.75f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // 12-hour times ("12:34 PM") and large font sizes shrink instead of being clipped.
                    AutoSizeText(
                        Formatters.time(context, block.times[prayer]),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (isNext || isCurrent) FontWeight.Bold else FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        minScale = 0.7f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** §17: 3D icon of each prayer time (dawn, sunrise, noon sun, declining sun, sunset, crescent and stars). */
fun prayerArt(prayer: Prayer): Int = when (prayer) {
    Prayer.FAJR -> R.drawable.ic3d_time_imsak
    Prayer.SUNRISE -> R.drawable.ic3d_time_gunes
    Prayer.DHUHR -> R.drawable.ic3d_time_ogle
    Prayer.ASR -> R.drawable.ic3d_time_ikindi
    Prayer.MAGHRIB -> R.drawable.ic3d_time_aksam
    Prayer.ISHA -> R.drawable.ic3d_time_yatsi
}

fun prayerIcon(prayer: Prayer): ImageVector = when (prayer) {
    Prayer.FAJR -> Icons.Rounded.NightsStay
    Prayer.SUNRISE -> Icons.Rounded.WbSunny
    Prayer.DHUHR -> Icons.Rounded.WbSunny
    Prayer.ASR -> Icons.Rounded.Schedule
    Prayer.MAGHRIB -> Icons.Rounded.NightsStay
    Prayer.ISHA -> Icons.Rounded.Star
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActions(
    onOpenQibla: () -> Unit,
    onOpenTesbih: () -> Unit,
    onOpenPrayerTimes: () -> Unit,
    onOpenEsma: () -> Unit,
    onOpenHijri: () -> Unit,
    onOpenRamadan: () -> Unit,
    onOpenTracker: () -> Unit,
    onOpenQuran: () -> Unit,
) {
    // §17: 3D feature icons (res/drawable-*dpi/ic3d_*.webp)
    val items = listOf(
        Triple(R.string.nav_qibla, R.drawable.ic3d_qibla, onOpenQibla),
        Triple(R.string.quick_tesbih, R.drawable.ic3d_tesbih, onOpenTesbih),
        Triple(R.string.quick_quran, R.drawable.ic3d_quran, onOpenQuran),
        Triple(R.string.quick_prayer_times, R.drawable.ic3d_prayer_times, onOpenPrayerTimes),
        Triple(R.string.quick_esma, R.drawable.ic3d_esma, onOpenEsma),
        Triple(R.string.quick_calendar, R.drawable.ic3d_hijri, onOpenHijri),
        Triple(R.string.quick_ramadan, R.drawable.ic3d_ramadan, onOpenRamadan),
        Triple(R.string.quick_tracker, R.drawable.ic3d_tracker, onOpenTracker),
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 4,
    ) {
        items.forEach { (label, art, action) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxRowHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, LocalQiblioColors.current.cardBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = action)
                    .padding(vertical = 14.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(painterResource(art), contentDescription = null, modifier = Modifier.size(46.dp))
                Spacer(Modifier.height(6.dp))
                // §24: shrink slightly, then two lines broken between words — never letter by letter.
                AutoSizeText(
                    stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    fallbackMaxLines = 2,
                    minScale = 0.82f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(surah: Int?, ayah: Int?, names: Map<Int, String>, onOpen: (Int, Int) -> Unit, onStart: () -> Unit) {
    val brand = LocalQiblioColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable {
            if (surah != null && ayah != null) onOpen(surah, ayah) else onStart()
        },
    ) {
        Box(Modifier.background(brand.headerBrush)) {
            com.qiblio.app.ui.components.IslamicPattern(Modifier.matchParentSize(), cell = 36.dp)
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = brand.gold)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.continue_quran), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    val subtitle = if (surah != null && ayah != null) {
                        stringResource(R.string.continue_quran_position, names[surah] ?: surah.toString(), ayah)
                    } else {
                        stringResource(R.string.continue_quran_start)
                    }
                    Text(subtitle, color = brand.onHeaderMuted, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun SyncCard(sync: QuranSyncState, onRetry: () -> Unit) {
    QiblioCard {
        SectionTitle(stringResource(R.string.quran_download_title), icon = Icons.AutoMirrored.Rounded.MenuBook)
        Spacer(Modifier.height(10.dp))
        when (sync) {
            is QuranSyncState.Running -> {
                Text(stringResource(R.string.quran_download_progress, sync.step, sync.totalSteps), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (sync.step - 1).coerceAtLeast(0).toFloat() / sync.totalSteps },
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                )
            }
            is QuranSyncState.Failed -> {
                Text(stringResource(R.string.quran_download_failed), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            }
            else -> Text(stringResource(R.string.quran_download_waiting), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.quran_source_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CardHeader(title: String, icon: ImageVector, badge: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(title, icon = icon, modifier = Modifier.weight(1f))
        if (badge != null) {
            AssistChip(
                onClick = {},
                label = { Text(badge, style = MaterialTheme.typography.labelSmall) },
                colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun ActionRow(onPlay: (() -> Unit)?, onShare: () -> Unit, onCopy: () -> Unit, onOpen: (() -> Unit)?, openLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onPlay != null) {
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_listen))
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.action_copy)) }
        IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share)) }
        if (onOpen != null) {
            TextButton(onClick = onOpen) { Text(openLabel) }
        }
    }
}

@Composable
private fun DailyAyahCard(ayah: DailyAyah?, quranReady: Boolean, names: Map<Int, String>, onPlay: (QuranRef) -> Unit, onOpen: (QuranRef) -> Unit) {
    val context = LocalContext.current
    QiblioCard {
        val badge = ayah?.let { referenceLabel(it.ref, names) }
        CardHeader(stringResource(R.string.daily_ayah), Icons.AutoMirrored.Rounded.MenuBook, badge)
        Spacer(Modifier.height(12.dp))
        if (ayah == null) {
            Text(
                stringResource(if (quranReady) R.string.loading else R.string.daily_waiting_quran),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@QiblioCard
        }
        ArabicText(ayah.ayahs.joinToString(" ") { it.arabic + " " + ayahEndMark(it.number) })
        val translit = ayah.ayahs.mapNotNull { it.transliteration }.joinToString(" ")
        if (translit.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(translit, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val translation = ayah.ayahs.mapNotNull { it.translation }.joinToString(" ")
        if (translation.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(translation, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val share = buildString {
            append(ayah.ayahs.joinToString(" ") { it.arabic })
            if (translation.isNotBlank()) append("\n\n").append(translation)
            append("\n(").append(referenceLabel(ayah.ref, names)).append(")")
        }
        ActionRow(
            onPlay = { onPlay(ayah.ref) },
            onShare = { shareText(context, share) },
            onCopy = { copyText(context, share) },
            onOpen = { onOpen(ayah.ref) },
            openLabel = stringResource(R.string.action_read),
        )
    }
}

@Composable
private fun DailyDuaCard(dua: DuaView?, quranReady: Boolean, names: Map<Int, String>, onPlay: (List<QuranRef>) -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    QiblioCard {
        val ref = dua?.dua?.quran?.firstOrNull()
        CardHeader(stringResource(R.string.daily_dua), Icons.Rounded.VolunteerActivism, ref?.let { referenceLabel(it, names) })
        Spacer(Modifier.height(12.dp))
        if (dua == null || !dua.textAvailable) {
            Text(
                stringResource(if (quranReady) R.string.loading else R.string.daily_waiting_quran),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@QiblioCard
        }
        val arabic = dua.arabic ?: dua.ayahs.joinToString(" ") { it.arabic + " " + ayahEndMark(it.number) }
        ArabicText(arabic)
        dua.transliteration?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        dua.meaning?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.source_quran, ref?.let { referenceLabel(it, names) }.orEmpty()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        val share = arabic + (dua.meaning?.let { "\n\n$it" } ?: "") + (ref?.let { "\n(" + referenceLabel(it, names) + ")" } ?: "")
        ActionRow(
            onPlay = if (dua.dua.quran.isNotEmpty()) ({ onPlay(dua.dua.quran) }) else null,
            onShare = { shareText(context, share) },
            onCopy = { copyText(context, share) },
            onOpen = { onOpen(dua.dua.id) },
            openLabel = stringResource(R.string.action_details),
        )
    }
}

@Composable
private fun DailyHadithCard(hadith: HadithView?, onOpen: (HadithView) -> Unit) {
    val context = LocalContext.current
    QiblioCard {
        CardHeader(stringResource(R.string.daily_hadith), Icons.Rounded.FormatQuote, hadith?.let { hadithReference(it) })
        Spacer(Modifier.height(12.dp))
        if (hadith == null) {
            Text(stringResource(R.string.daily_hadith_loading), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@QiblioCard
        }
        hadith.arabic?.let {
            ArabicText(it, scale = 0.78f, modifier = Modifier.clickable { onOpen(hadith) })
            Spacer(Modifier.height(10.dp))
        }
        if (hadith.translationIsFallback) {
            InfoBanner(stringResource(R.string.translation_fallback_notice), tone = BannerTone.WARNING)
            Spacer(Modifier.height(8.dp))
        }
        hadith.translation?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 8, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        HadithSourceLines(hadith)
        HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        val share = listOfNotNull(hadith.arabic, hadith.translation, "(" + hadithReference(hadith) + ")").joinToString("\n\n")
        ActionRow(
            onPlay = null,
            onShare = { shareText(context, share) },
            onCopy = { copyText(context, share) },
            onOpen = { onOpen(hadith) },
            openLabel = stringResource(R.string.action_read_all),
        )
    }
}

@Composable
fun HadithSourceLines(hadith: HadithView) {
    Text(hadithReference(hadith), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    val gradeText = when {
        hadith.grades.isNotEmpty() -> hadith.grades.joinToString(" • ") { "${it.grader}: ${it.grade}" }
        hadith.collection == HadithCollection.BUKHARI -> stringResource(R.string.grade_bukhari_note)
        else -> stringResource(R.string.grade_not_stated)
    }
    Text(stringResource(R.string.hadith_grade_label, gradeText), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun hadithReference(hadith: HadithView): String {
    val collection = stringResource(hadith.collection.labelRes())
    val book = if (hadith.collection == HadithCollection.BUKHARI && hadith.section == HadithRepository.BUKHARI_ADAB_SECTION) {
        " · " + stringResource(R.string.bukhari_adab_book)
    } else {
        ""
    }
    return collection + book + " · " + stringResource(R.string.hadith_number, hadith.number)
}

/** e.g. "Bakara 2:255" – the name comes from the downloaded surah list (or Turkish spelling). */
@Composable
fun referenceLabel(ref: QuranRef, names: Map<Int, String>): String {
    val name = names[ref.surah] ?: stringResource(R.string.surah_number_label, ref.surah)
    val ayahs = if (ref.toAyah > ref.fromAyah) "${ref.fromAyah}-${ref.toAyah}" else ref.fromAyah.toString()
    return "$name ${ref.surah}:$ayahs"
}

/** Arabic end-of-ayah sign followed by the ayah number in Arabic-Indic digits. */
fun ayahEndMark(number: Int): String = "\u06DD" + number.toString().map { '\u0660' + (it - '0') }.joinToString("")
