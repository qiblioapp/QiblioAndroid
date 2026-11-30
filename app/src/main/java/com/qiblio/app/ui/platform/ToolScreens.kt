package com.qiblio.app.ui.platform

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.qiblio.app.BuildConfig
import com.qiblio.app.R
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.platform.CmsDao
import com.qiblio.app.data.platform.CmsItemEntity
import com.qiblio.app.data.platform.Mosque
import com.qiblio.app.data.platform.MosqueRepository
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.text.style.TextOverflow
import com.qiblio.app.ui.common.Formatters
import androidx.compose.material.icons.rounded.Place
import com.qiblio.app.domain.places.MosqueError
import com.qiblio.app.data.platform.MosqueSearchException
import com.qiblio.app.data.platform.PlatformRepository
import com.qiblio.app.data.platform.ZakatConfigDto
import com.qiblio.app.data.repository.GpsResult
import com.qiblio.app.data.repository.LocationRepository
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.data.repository.SearchHit
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.platform.NisabBasis
import com.qiblio.app.domain.platform.ZakatCalculator
import com.qiblio.app.domain.platform.ZakatInput
import com.qiblio.app.domain.quran.QuranMeta
import com.qiblio.app.domain.quran.VerseRef
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.navigation.Routes
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.math.BigDecimal
import java.text.NumberFormat
import javax.inject.Inject
import com.qiblio.app.data.platform.Features
import com.qiblio.app.data.platform.featureOn

// ============================================================================ mosque map
/** Why the device location could not be used; each case has its own explanation and alternative. */
enum class LocationProblem { PERMISSION, DISABLED, TIMEOUT }

data class MosqueUi(
    val center: SavedLocation? = null,
    val radiusKm: Int = 3,
    val mosques: List<Mosque> = emptyList(),
    val loading: Boolean = false,
    val loadedOnce: Boolean = false,
    val error: MosqueError? = null,
    /** Set when earlier real results are shown because no server answered (time they were fetched). */
    val staleSince: Long? = null,
    val locationProblem: LocationProblem? = null,
    val cityResults: List<SavedLocation> = emptyList(),
    val locating: Boolean = false,
    val focusId: Long? = null,
    val savedLocation: SavedLocation? = null,
)

@HiltViewModel
class MosqueViewModel @Inject constructor(
    private val repo: MosqueRepository,
    private val location: LocationRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MosqueUi())
    val state: StateFlow<MosqueUi> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = settings.current().location
            _state.update { it.copy(savedLocation = saved) }
            saved?.let { setCenter(it) }
        }
    }

    fun setCenter(loc: SavedLocation) {
        _state.update { it.copy(center = loc, cityResults = emptyList(), focusId = null, locationProblem = null) }
        load()
    }

    fun setRadius(km: Int) {
        if (km == _state.value.radiusKm) return
        _state.update { it.copy(radiusKm = km) }
        load()
    }

    /** Only one search at a time: a new centre or radius cancels the running one (and its HTTP call). */
    fun load() {
        val c = _state.value.center ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, staleSince = null) }
            val result = repo.nearby(c.latitude, c.longitude, _state.value.radiusKm * 1000, settings.current().language.tag)
            val search = result.getOrNull()
            val error = when {
                search != null -> search.staleReason
                else -> (result.exceptionOrNull() as? MosqueSearchException)?.reason ?: MosqueError.SERVER
            }
            _state.update {
                it.copy(
                    loading = false,
                    loadedOnce = true,
                    mosques = search?.mosques.orEmpty(),
                    error = error,
                    staleSince = search?.takeIf { s -> s.stale }?.fetchedAtMs,
                )
            }
        }
    }

    fun useGps() = viewModelScope.launch {
        _state.update { it.copy(locating = true, locationProblem = null) }
        val result = location.locateWithGps(settings.current().language)
        _state.update { it.copy(locating = false) }
        when (result) {
            is GpsResult.Success -> setCenter(result.location)
            GpsResult.PermissionMissing -> permissionDenied()
            GpsResult.LocationDisabled -> _state.update { it.copy(locationProblem = LocationProblem.DISABLED) }
            GpsResult.Timeout -> _state.update { it.copy(locationProblem = LocationProblem.TIMEOUT) }
        }
    }

    fun permissionDenied() = _state.update { it.copy(locationProblem = LocationProblem.PERMISSION) }

    fun useSavedLocation() {
        _state.value.savedLocation?.let { setCenter(it) }
    }

    fun focus(m: Mosque) = _state.update { it.copy(focusId = m.id) }

    private var searchJob: Job? = null
    fun searchCity(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) return
        searchJob = viewModelScope.launch {
            delay(400)
            val (list, _) = location.search(query, settings.current().language)
            _state.update { it.copy(cityResults = list.take(6)) }
        }
    }

    fun hasPermission() = location.hasPermission()
}

private fun openDirections(context: Context, m: Mosque, fallbackName: String) {
    val label = Uri.encode(m.name ?: fallbackName)
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${m.latitude},${m.longitude}?q=${m.latitude},${m.longitude}($label)"))
    try {
        context.startActivity(geo)
    } catch (e: ActivityNotFoundException) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.openstreetmap.org/directions?to=${m.latitude}%2C${m.longitude}")))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MosqueScreen(onBack: () -> Unit, viewModel: MosqueViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var askPermission by remember { mutableStateOf(false) }
    val unnamed = stringResource(R.string.mosque_unnamed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) viewModel.useGps() else viewModel.permissionDenied()
    }
    Column(Modifier.fillMaxSize()) {
        // No toolbar menu: map and distance-sorted list are shown together.
        QiblioTopBar(stringResource(R.string.mosque_title), subtitle = state.center?.name, onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it; viewModel.searchCity(it) }, Modifier.weight(1f), singleLine = true,
                    label = { Text(stringResource(R.string.search_city)) }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
                FilledTonalButton(
                    onClick = { if (viewModel.hasPermission()) viewModel.useGps() else askPermission = true },
                    enabled = !state.locating,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    if (state.locating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.MyLocation, stringResource(R.string.mosque_use_location))
                }
            }
            state.cityResults.forEach { city ->
                TextButton(onClick = { query = ""; viewModel.setCenter(city) }) { Text(city.name) }
            }
            if (askPermission) {
                InfoBanner(stringResource(R.string.mosque_location_why), actionLabel = stringResource(R.string.action_allow), onAction = {
                    askPermission = false
                    launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                })
            }
            when (state.locationProblem) {
                LocationProblem.PERMISSION -> InfoBanner(
                    stringResource(R.string.mosque_permission_denied), tone = BannerTone.WARNING,
                    actionLabel = state.savedLocation?.let { stringResource(R.string.mosque_use_saved, it.name) },
                    onAction = state.savedLocation?.let { { viewModel.useSavedLocation() } },
                )
                LocationProblem.DISABLED -> InfoBanner(
                    stringResource(R.string.location_disabled), tone = BannerTone.WARNING,
                    actionLabel = stringResource(R.string.action_open_settings),
                    onAction = { runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } },
                )
                LocationProblem.TIMEOUT -> InfoBanner(stringResource(R.string.location_timeout), tone = BannerTone.WARNING)
                null -> Unit
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(1, 3, 5, 10).forEachIndexed { i, km ->
                    SegmentedButton(selected = state.radiusKm == km, onClick = { viewModel.setRadius(km) }, shape = SegmentedButtonDefaults.itemShape(i, 4)) { Text("$km km") }
                }
            }
            MosqueStatus(state, onRetry = viewModel::load)
        }
        if (state.center != null) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val availableHeight = maxHeight
                if (maxWidth >= 600.dp) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OsmMap(state, unnamed, Modifier.weight(1f).fillMaxHeight().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp))) { openDirections(context, it, unnamed) }
                        MosqueList(state, unnamed, Modifier.weight(1f).fillMaxHeight(), onFocus = viewModel::focus) { openDirections(context, it, unnamed) }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        val mapHeight = (availableHeight * 0.45f).coerceIn(180.dp, 320.dp)
                        OsmMap(state, unnamed, Modifier.fillMaxWidth().height(mapHeight).padding(horizontal = 12.dp).clip(RoundedCornerShape(18.dp))) { openDirections(context, it, unnamed) }
                        MosqueList(state, unnamed, Modifier.weight(1f), onFocus = viewModel::focus) { openDirections(context, it, unnamed) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MosqueStatus(state: MosqueUi, onRetry: () -> Unit) {
    val context = LocalContext.current
    when {
        state.center == null -> InfoBanner(stringResource(R.string.mosque_need_location))
        state.loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            SmallCaption(stringResource(R.string.mosque_searching))
        }
        state.staleSince != null -> InfoBanner(
            stringResource(R.string.mosque_stale, Formatters.dateTime(context, state.staleSince)),
            tone = BannerTone.WARNING, actionLabel = stringResource(R.string.action_retry), onAction = onRetry,
        )
        state.error != null -> InfoBanner(
            stringResource(when (state.error) {
                MosqueError.OFFLINE -> R.string.mosque_offline
                MosqueError.TIMEOUT -> R.string.mosque_timeout
                MosqueError.SERVER -> R.string.mosque_error
            }),
            tone = BannerTone.WARNING, actionLabel = stringResource(R.string.action_retry), onAction = onRetry,
        )
        state.loadedOnce && state.mosques.isEmpty() -> SmallCaption(stringResource(R.string.mosque_none))
        state.loadedOnce -> SmallCaption(stringResource(R.string.mosque_found, state.mosques.size, state.center.name))
    }
}

@Composable
private fun MosqueList(state: MosqueUi, unnamed: String, modifier: Modifier, onFocus: (Mosque) -> Unit, onDirections: (Mosque) -> Unit) {
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(state.mosques, key = { it.id }) { m ->
            WideCard(onClick = { onFocus(m) }) {
                Text(m.name ?: unnamed, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                SmallCaption(listOfNotNull(distanceText(m.distanceKm), m.address).joinToString(" · "))
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDirections(m) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Directions, null); Spacer(Modifier.size(6.dp)); Text(stringResource(R.string.mosque_directions))
                    }
                    TextButton(onClick = { onFocus(m) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Place, null); Spacer(Modifier.size(6.dp)); Text(stringResource(R.string.mosque_show_on_map))
                    }
                }
            }
        }
        item { SmallCaption(stringResource(R.string.mosque_osm_note)) }
    }
}

@Composable
private fun distanceText(km: Double): String =
    if (km < 1) stringResource(R.string.distance_m, (km * 1000).toInt()) else stringResource(R.string.distance_km, "%.1f".format(km))

@Composable
private fun OsmMap(state: MosqueUi, unnamed: String, modifier: Modifier, onDirections: (Mosque) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember {
        Configuration.getInstance().apply {
            load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            userAgentValue = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}"
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(XYTileSource("Qiblio", 1, 19, 256, ".png", arrayOf(BuildConfig.MAP_TILE_URL), "© OpenStreetMap contributors"))
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            controller.setZoom(14.0)
            overlays.add(CopyrightOverlay(context))
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) mapView.onResume() else if (event == Lifecycle.Event.ON_PAUSE) mapView.onPause()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }
    // Move the map only when the search centre or the focused mosque changes (not on every update).
    LaunchedEffect(state.center?.latitude, state.center?.longitude, state.focusId) {
        val focus = state.mosques.firstOrNull { it.id == state.focusId }
        if (focus != null) {
            mapView.controller.setZoom(17.0)
            mapView.controller.animateTo(GeoPoint(focus.latitude, focus.longitude))
        } else {
            state.center?.let { mapView.controller.setCenter(GeoPoint(it.latitude, it.longitude)) }
        }
    }
    val directions = stringResource(R.string.mosque_directions)
    AndroidView(factory = { mapView }, modifier = modifier) { map ->
        map.overlays.removeAll { it is Marker }
        state.center?.let { c ->
            map.overlays.add(Marker(map).apply {
                position = GeoPoint(c.latitude, c.longitude)
                title = c.name
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            })
        }
        state.mosques.forEach { m ->
            val marker = Marker(map).apply {
                position = GeoPoint(m.latitude, m.longitude)
                title = m.name ?: unnamed
                snippet = listOfNotNull(m.address, "%.1f km".format(m.distanceKm)).joinToString(" · ")
                subDescription = directions
                setOnMarkerClickListener { marker, _ ->
                    if (marker.isInfoWindowShown) { marker.closeInfoWindow(); onDirections(m) } else marker.showInfoWindow()
                    true
                }
            }
            map.overlays.add(marker)
            if (m.id == state.focusId) marker.showInfoWindow()
        }
        map.invalidate()
    }
}

// ============================================================================ zakat & fitre
@HiltViewModel
class ZakatViewModel @Inject constructor(platform: PlatformRepository) : ViewModel() {
    val config: StateFlow<Pair<ZakatConfigDto, com.qiblio.app.data.platform.FitreDto?>> = platform.config.map { (it?.zakat ?: ZakatConfigDto()) to it?.fitre }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ZakatConfigDto() to null)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ZakatScreen(onBack: () -> Unit, viewModel: ZakatViewModel = hiltViewModel()) {
    val (zakat, fitre) = viewModel.config.collectAsStateWithLifecycle().value
    val fields = listOf(R.string.zakat_cash, R.string.zakat_gold_grams, R.string.zakat_silver_grams, R.string.zakat_trade, R.string.zakat_receivables, R.string.zakat_debts, R.string.zakat_gold_price, R.string.zakat_silver_price)
    val values = remember { mutableStateOf(List(fields.size) { "" }) }
    var basis by rememberSaveable { mutableStateOf(if (zakat.basis == "silver") NisabBasis.SILVER else NisabBasis.GOLD) }
    var people by rememberSaveable { mutableStateOf("1") }
    var manualFitre by rememberSaveable { mutableStateOf("") }
    val money = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2; minimumFractionDigits = 2 } }
    fun v(i: Int): BigDecimal? = ZakatCalculator.parseAmount(values.value[i])
    val parsed = (0 until fields.size).map { v(it) }
    val result = if (parsed.any { it == null }) null else ZakatCalculator.calculate(
        ZakatInput(parsed[0]!!, parsed[1]!!, parsed[2]!!, parsed[3]!!, parsed[4]!!, parsed[5]!!, parsed[6]!!, parsed[7]!!),
        basis, zakat.nisabGoldGrams, zakat.nisabSilverGrams,
    )
    PlatformScaffold(stringResource(R.string.zakat_title), onBack) {
        item { InfoBanner(stringResource(R.string.zakat_intro, zakat.nisabGoldGrams.toString(), zakat.nisabSilverGrams.toString())) }
        item {
            WideCard {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = basis == NisabBasis.GOLD, onClick = { basis = NisabBasis.GOLD }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.zakat_basis_gold)) }
                    SegmentedButton(selected = basis == NisabBasis.SILVER, onClick = { basis = NisabBasis.SILVER }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.zakat_basis_silver)) }
                }
                Spacer(Modifier.height(8.dp))
                fields.forEachIndexed { i, label ->
                    NumberInput(values.value[i], { new -> values.value = values.value.toMutableList().also { it[i] = new } }, stringResource(label), decimal = true)
                }
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.zakat_result))
                when {
                    result == null -> SmallCaption(stringResource(R.string.zakat_enter_price))
                    else -> {
                        Text(stringResource(R.string.zakat_net, money.format(result.netWealth)), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.zakat_nisab_value, money.format(result.nisab)), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (result.obligatory) stringResource(R.string.zakat_due, money.format(result.zakat)) else stringResource(R.string.zakat_not_due),
                            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                SmallCaption(stringResource(R.string.zakat_notes))
                SmallCaption(stringResource(R.string.source) + ": " + zakat.source.ifBlank { "Diyanet İşleri Başkanlığı" })
            }
        }
        item {
            WideCard {
                SectionTitle(stringResource(R.string.fitre_title))
                NumberInput(people, { people = it }, stringResource(R.string.fitre_people))
                val count = people.toIntOrNull() ?: 0
                if (fitre != null) {
                    Text(stringResource(R.string.fitre_official, fitre.year, money.format(fitre.amount), fitre.currency), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.fitre_total, money.format(ZakatCalculator.fitre(BigDecimal(fitre.amount), count)), fitre.currency), style = MaterialTheme.typography.titleMedium)
                    SmallCaption(stringResource(R.string.source) + ": " + fitre.source)
                    if (fitre.note.isNotBlank()) SmallCaption(fitre.note)
                } else {
                    InfoBanner(stringResource(R.string.fitre_not_set))
                    NumberInput(manualFitre, { manualFitre = it }, stringResource(R.string.fitre_amount_manual), decimal = true)
                    ZakatCalculator.parseAmount(manualFitre)?.takeIf { it > BigDecimal.ZERO }?.let {
                        Text(stringResource(R.string.fitre_total, money.format(ZakatCalculator.fitre(it, count)), ""), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

// ============================================================================ global search
data class SearchUi(
    val query: String = "",
    val verse: VerseRef? = null,
    val surahs: List<Pair<Int, String>> = emptyList(),
    val ayahs: List<SearchHit> = emptyList(),
    val duas: List<Pair<String, String>> = emptyList(),
    val content: List<CmsItemEntity> = emptyList(),
    val features: List<Pair<String, Int>> = emptyList(),
    val searching: Boolean = false,
)

@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
    private val quran: QuranRepository,
    private val settings: SettingsRepository,
    private val cms: CmsDao,
    private val platform: PlatformRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUi())
    val state: StateFlow<SearchUi> = _state.asStateFlow()
    private var job: Job? = null

    private val features: List<Pair<String, Int>> = listOf(
        Routes.PRAYER_TIMES to R.string.prayer_times_title, Routes.QIBLA to R.string.nav_qibla, Routes.QURAN to R.string.quran_title,
        Routes.HIJRI to R.string.hijri_calendar_title, Routes.RAMADAN to R.string.ramadan_title, Routes.ESMA to R.string.esma_title,
        Routes.tesbih() to R.string.tesbih_title, Routes.TRACKER to R.string.tracker_title, PlatformRoutes.KAZA to R.string.kaza_title,
        PlatformRoutes.HATIM to R.string.hatim_title, PlatformRoutes.GOALS to R.string.goals_title, PlatformRoutes.MOSQUES to R.string.mosque_title,
        PlatformRoutes.EDUCATION to R.string.edu_title, PlatformRoutes.QUIZ to R.string.quiz_title, PlatformRoutes.ZAKAT to R.string.zakat_title,
        PlatformRoutes.DUA_CATEGORIES to R.string.duacat_title, PlatformRoutes.ADHAN to R.string.adhan_title,
        PlatformRoutes.ACCOUNT to R.string.account_title, PlatformRoutes.FEEDBACK to R.string.feedback_title,
    )

    fun search(query: String, labels: (Int) -> String) {
        _state.update { it.copy(query = query) }
        job?.cancel()
        val q = query.trim()
        if (q.length < 2 && VerseRef.parse(q) == null) {
            _state.update { SearchUi(query = query) }
            return
        }
        job = viewModelScope.launch {
            delay(300)
            _state.update { it.copy(searching = true) }
            val s = settings.current()
            val lower = q.lowercase()
            val verse = VerseRef.parse(q)
            val surahs = runCatching { quran.allSurahs() }.getOrDefault(emptyList()).filter {
                it.nameLatin.lowercase().contains(lower) || QuranMeta.turkishNames.getOrElse(it.number - 1) { "" }.lowercase().contains(lower)
            }.map { it.number to "${it.number}. ${it.nameLatin}" }.take(10)
            val ayahs = if (q.length >= 3 && verse == null) runCatching { quran.search(q, s.quran, limit = 20) }.getOrDefault(emptyList()) else emptyList()
            val duas = DuaCatalog.all.filter { d ->
                listOfNotNull(d.transliterationTr, d.transliterationEn, d.meanings[s.language.tag], d.meanings["en"]).any { it.lowercase().contains(lower) }
            }.map { d -> d.id to (d.meanings[s.language.tag] ?: d.meanings["en"] ?: d.transliterationEn ?: d.id).take(90) }.take(15)
            val content = runCatching { cms.search("%$q%") }.getOrDefault(emptyList())
            val config = platform.currentConfig()
            val switchedOff = buildSet {
                if (!config.featureOn(Features.MOSQUE_MAP)) add(PlatformRoutes.MOSQUES)
                if (!config.featureOn(Features.EDUCATION)) add(PlatformRoutes.EDUCATION)
                if (!config.featureOn(Features.QUIZ)) add(PlatformRoutes.QUIZ)
            }
            val feats = features.filter { it.first !in switchedOff && labels(it.second).lowercase().contains(lower) }
            _state.update { it.copy(verse = verse, surahs = surahs, ayahs = ayahs, duas = duas, content = content, features = feats, searching = false) }
        }
    }
}

@Composable
fun GlobalSearchScreen(
    onBack: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onOpenDua: (String) -> Unit,
    onOpenArticle: (Int) -> Unit,
    onOpenRoute: (String) -> Unit,
    viewModel: GlobalSearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    PlatformScaffold(stringResource(R.string.search_title), onBack) {
        item {
            OutlinedTextField(state.query, { viewModel.search(it) { id -> context.getString(id) } }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.search_hint)) }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
        }
        state.verse?.let { v ->
            item { FilledTonalButton(onClick = { onOpenAyah(v.surah, v.ayah ?: 1) }) { Text(stringResource(R.string.search_open_verse, v.surah, v.ayah ?: 1)) } }
        }
        if (state.features.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.search_features)) }
            items(state.features, key = { "f" + it.first }) { (route, label) -> WideCard(onClick = { onOpenRoute(route) }) { Text(stringResource(label)) } }
        }
        if (state.surahs.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.search_surah)) }
            items(state.surahs, key = { "s${it.first}" }) { (n, label) -> WideCard(onClick = { onOpenAyah(n, 1) }) { Text(label) } }
        }
        if (state.ayahs.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.search_ayah)) }
            items(state.ayahs, key = { "a${it.ayah.global}" }) { hit ->
                WideCard(onClick = { onOpenAyah(hit.ayah.surah, hit.ayah.number) }) {
                    Text("${hit.ayah.surah}:${hit.ayah.number}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text((hit.ayah.translation ?: hit.ayah.arabic).take(160), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (state.duas.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.nav_duas)) }
            items(state.duas, key = { "d" + it.first }) { (id, label) -> WideCard(onClick = { onOpenDua(id) }) { Text(label) } }
        }
        if (state.content.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.edu_title)) }
            items(state.content, key = { "c${it.id}" }) { item -> WideCard(onClick = { onOpenArticle(item.id) }) { Text(item.title) } }
        }
        if (state.searching) item { SmallCaption(stringResource(R.string.loading)) }
    }
}
