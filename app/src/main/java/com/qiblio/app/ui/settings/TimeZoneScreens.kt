package com.qiblio.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.catalog.CityCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.domain.model.City
import com.qiblio.app.domain.time.ZoneDisplay
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.tickerFlow
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import javax.inject.Inject

/** Local time facts of one place, evaluated "now" from the IANA rules. */
data class ZoneInfoUi(
    val name: String,
    val zoneId: String,
    val now: ZonedDateTime,
    val offsetLabel: String,
    val dst: Boolean,
    val nextTransition: ZonedDateTime?,
    /** Difference to the saved location ("+2"); null for the location itself. */
    val difference: String? = null,
    val cityId: String? = null,
)

data class TimeZoneUi(
    val location: ZoneInfoUi? = null,
    /** Device clock, when it is currently in a different offset from the saved location. */
    val deviceDiffers: ZoneInfoUi? = null,
    /** A nearby catalogue city in another offset than a GPS fix got from the device (border, wrong device zone). */
    val nearbySuggestion: ZoneInfoUi? = null,
    val locationIsGps: Boolean = false,
    val world: List<ZoneInfoUi> = emptyList(),
)

@HiltViewModel
class TimeZoneViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {

    val state: StateFlow<TimeZoneUi> = combine(settings.settings, settings.worldCities, tickerFlow(30_000)) { s, cities, nowMs ->
        val now = Instant.ofEpochMilli(nowMs)
        val loc = s.location ?: return@combine TimeZoneUi(world = cities.mapNotNull { id -> CityCatalog.cities.firstOrNull { it.id == id } }
            .map { info(it.name, ZoneId.of(it.zoneId), now, null, it.id) })
        val zone = runCatching { ZoneId.of(loc.zoneId) }.getOrDefault(ZoneId.systemDefault())
        val device = ZoneId.systemDefault()
        val nearby = if (loc.isGps) CityCatalog.nearest(loc.latitude, loc.longitude, 60.0) else null
        TimeZoneUi(
            location = info(loc.name, zone, now, null),
            deviceDiffers = if (ZoneDisplay.differsFromDevice(zone, device, now)) info(device.id, device, now, zone) else null,
            nearbySuggestion = nearby?.takeIf { ZoneDisplay.differsFromDevice(ZoneId.of(it.zoneId), zone, now) }
                ?.let { info(it.name, ZoneId.of(it.zoneId), now, zone, it.id) },
            locationIsGps = loc.isGps,
            world = cities.mapNotNull { id -> CityCatalog.cities.firstOrNull { it.id == id } }
                .map { info(it.name, ZoneId.of(it.zoneId), now, zone, it.id) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimeZoneUi())

    private fun info(name: String, zone: ZoneId, now: Instant, base: ZoneId?, cityId: String? = null) = ZoneInfoUi(
        name = name,
        zoneId = zone.id,
        now = ZonedDateTime.ofInstant(now, zone),
        offsetLabel = ZoneDisplay.offsetLabel(zone, now),
        dst = ZoneDisplay.isDaylightSaving(zone, now),
        nextTransition = ZoneDisplay.nextTransition(zone, now),
        difference = base?.let { ZoneDisplay.differenceLabel(it, zone, now) },
        cityId = cityId,
    )

    fun useZone(zoneId: String) = viewModelScope.launch { settings.setLocationZone(zoneId) }

    fun addCity(city: City) = viewModelScope.launch { settings.setWorldCities(settings.worldCities.first() + city.id) }

    fun removeCity(id: String) = viewModelScope.launch { settings.setWorldCities(settings.worldCities.first() - id) }
}

/** Card at the top of the location screen: local date and time of the location, GMT/UTC offset, DST. */
@Composable
fun TimeZoneCard(onOpenWorldClock: () -> Unit, viewModel: TimeZoneViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    val loc = state.location ?: return
    QiblioCard {
        SectionTitle(stringResource(R.string.tz_title), icon = Icons.Rounded.Schedule)
        Text(Formatters.time(context, loc.now), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold))
        Text(Formatters.fullDate(context, loc.now.toLocalDate()), style = MaterialTheme.typography.bodyMedium)
        Text(loc.offsetLabel + " · " + loc.zoneId, style = MaterialTheme.typography.labelLarge, color = brand.gold)
        Text(
            if (loc.dst) stringResource(R.string.tz_dst_on) else stringResource(R.string.tz_dst_off),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        loc.nextTransition?.let {
            Text(stringResource(R.string.tz_next_change, Formatters.mediumDate(context, it.toLocalDate()), ZoneDisplay.offsetLabel(it.offset)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.nearbySuggestion?.let { city ->
            Spacer(Modifier.padding(top = 6.dp))
            InfoBanner(
                stringResource(R.string.tz_nearby_differs, city.name, city.offsetLabel, loc.offsetLabel),
                tone = BannerTone.WARNING,
                actionLabel = stringResource(R.string.tz_use_zone_of, city.name),
                onAction = { viewModel.useZone(city.zoneId) },
            )
        }
        state.deviceDiffers?.let { device ->
            Spacer(Modifier.padding(top = 6.dp))
            InfoBanner(
                if (state.locationIsGps) stringResource(R.string.tz_device_changed, device.offsetLabel, loc.offsetLabel)
                else stringResource(R.string.tz_device_differs, device.offsetLabel, loc.name, loc.offsetLabel),
            )
        }
        TextButton(onClick = onOpenWorldClock) {
            Icon(Icons.Rounded.Public, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.tz_world_clocks))
        }
    }
}

/** Several time zones at once (Makkah by default); any catalogue city can be added. */
@Composable
fun WorldClockScreen(onBack: () -> Unit, viewModel: TimeZoneViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    var adding by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.tz_world_clocks), onBack = onBack, actions = {
            IconButton(onClick = { adding = true }) { Icon(Icons.Rounded.Add, stringResource(R.string.tz_add_city), tint = brand.onHeader) }
        })
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.location?.let { loc -> item(key = "loc") { Constrained { ZoneRow(loc, isLocation = true, onRemove = null) } } }
            items(state.world, key = { it.cityId ?: it.zoneId }) { z ->
                Constrained { ZoneRow(z, isLocation = false, onRemove = { z.cityId?.let(viewModel::removeCity) }) }
            }
            item { Text(stringResource(R.string.tz_source_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (adding) {
        CityPickerDialog(
            exclude = state.world.mapNotNull { it.cityId }.toSet(),
            onPick = { viewModel.addCity(it); adding = false },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun ZoneRow(z: ZoneInfoUi, isLocation: Boolean, onRemove: (() -> Unit)?) {
    val context = LocalContext.current
    val brand = LocalQiblioColors.current
    QiblioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(z.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(z.offsetLabel + if (z.dst) " · " + stringResource(R.string.tz_dst_short) else "",
                    style = MaterialTheme.typography.labelMedium, color = brand.gold)
                Text(
                    if (isLocation) stringResource(R.string.tz_your_location)
                    else z.difference?.let { stringResource(R.string.tz_difference, it) } ?: z.zoneId,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formatters.time(context, z.now), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(Formatters.dayMonth(context, z.now.toLocalDate()) + " " + Formatters.weekdayShort(context, z.now.toLocalDate()),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.tz_remove_city)) }
            }
        }
    }
}

@Composable
private fun CityPickerDialog(exclude: Set<String>, onPick: (City) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val locale = Locale.forLanguageTag("tr")
    val results = CityCatalog.cities
        .filter { it.id !in exclude }
        .filter { query.isBlank() || it.name.lowercase(locale).contains(query.trim().lowercase(locale)) || it.zoneId.lowercase().contains(query.trim().lowercase()) }
        .take(40)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        title = { Text(stringResource(R.string.tz_add_city)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.search_city)) })
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(results, key = { it.id }) { city ->
                        val now = Instant.now()
                        TextButton(onClick = { onPick(city) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(city.name + " · " + ZoneDisplay.offsetLabel(ZoneId.of(city.zoneId), now), modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
    )
}
