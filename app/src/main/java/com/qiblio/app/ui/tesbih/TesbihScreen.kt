package com.qiblio.app.ui.tesbih

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.qiblio.app.data.platform.PersonalRepository
import com.qiblio.app.data.platform.PlatformPrefs
import com.qiblio.app.R
import com.qiblio.app.data.catalog.DuaCatalog
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.domain.model.AppLanguage
import com.qiblio.app.domain.model.DhikrPreset
import com.qiblio.app.domain.model.TasbihState
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.ArabicText
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.components.SegmentedTabs
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class TesbihViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val settingsRepository: SettingsRepository,
    private val personal: PersonalRepository,
    private val platformPrefs: PlatformPrefs,
    @com.qiblio.app.di.ApplicationScope private val appScope: kotlinx.coroutines.CoroutineScope,
) : ViewModel() {
    /** Built-in presets plus the user's own dhikr ("c_<id>"). */
    val presets: StateFlow<List<DhikrPreset>> = personal.customDhikr.map { custom ->
        DuaCatalog.tasbihPresets.dropLast(1) + custom.map {
            DhikrPreset("c_${it.id}", it.arabic.orEmpty(), it.text, it.text, it.target, null)
        } + DuaCatalog.tasbihPresets.last()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DuaCatalog.tasbihPresets)

    val sound: StateFlow<Boolean> = platformPrefs.state.map { it.tesbihSound }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val pending = MutableStateFlow(0)

    fun toggleSound() = viewModelScope.launch { platformPrefs.setTesbihSound(!sound.value) }

    fun addCustom(text: String, arabic: String, target: Int) = viewModelScope.launch {
        if (text.isNotBlank()) personal.addCustomDhikr(text, arabic, target)
    }

    private suspend fun flushPending() {
        val delta = pending.value
        if (delta <= 0) return
        pending.value = 0
        val preset = presets.value.firstOrNull { it.id == _state.value.presetId }
        val label = preset?.let { if (it.transliterationTr.isNotBlank()) it.transliterationTr else it.id } ?: _state.value.presetId
        personal.recordDhikr(_state.value.presetId, label, delta)
    }

    override fun onCleared() {
        val delta = pending.value
        if (delta > 0) {
            val id = _state.value.presetId
            val preset = presets.value.firstOrNull { it.id == id }
            appScope.launch { personal.recordDhikr(id, preset?.transliterationTr?.ifBlank { id } ?: id, delta) }
        }
        super.onCleared()
    }
    private val _state = MutableStateFlow(TasbihState())
    val state: StateFlow<TasbihState> = _state.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    val language: StateFlow<AppLanguage> = settingsRepository.settings.map { it.language }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.DEFAULT)

    init {
        val requested = savedStateHandle.get<String>("preset")
        viewModelScope.launch {
            var saved = settingsRepository.tasbih.first()
            if (requested != null && requested != saved.presetId) {
                val preset = DuaCatalog.tasbihPresets.firstOrNull { it.id == requested }
                if (preset != null) saved = saved.copy(presetId = preset.id, count = 0, rounds = 0, target = preset.target)
            }
            _state.value = saved
            _loaded.value = true
            launch { pending.debounce(1_500).collect { flushPending() } }
            _state.drop(1).debounce(400).collect { settingsRepository.saveTasbih(it) }
        }
    }

    /** Returns true when a round was completed with this tap. */
    fun increment(): Boolean {
        var completed = false
        _state.update { s ->
            val next = s.count + 1
            if (s.target > 0 && next >= s.target) {
                completed = true
                s.copy(count = 0, rounds = s.rounds + 1, total = s.total + 1)
            } else {
                s.copy(count = next, total = s.total + 1)
            }
        }
        pending.value += 1
        return completed
    }

    fun reset() = _state.update { it.copy(count = 0, rounds = 0) }

    /** Saves the counter at once (called when the screen goes to the background), so no count is lost. */
    fun flush() {
        val snapshot = _state.value
        viewModelScope.launch { settingsRepository.saveTasbih(snapshot) }
    }

    /** Selects the preset before or after the current one (arrow buttons); wraps around at the ends. */
    fun step(offset: Int) {
        val list = presets.value
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.id == _state.value.presetId }.coerceAtLeast(0)
        selectPreset(list[Math.floorMod(index + offset, list.size)])
    }

    fun setTarget(target: Int) = _state.update { it.copy(target = target, count = 0, rounds = 0) }

    fun selectPreset(preset: DhikrPreset) {
        viewModelScope.launch { flushPending() }
        selectPresetNow(preset)
    }

    private fun selectPresetNow(preset: DhikrPreset) = _state.update {
        it.copy(presetId = preset.id, count = 0, rounds = 0, target = if (preset.target > 0) preset.target else it.target)
    }

    fun toggleVibrate() = _state.update { it.copy(vibrate = !it.vibrate) }
}

private val TARGETS = listOf(33, 99, 100, 0)

@Composable
fun TesbihScreen(onBack: () -> Unit, onOpenStats: () -> Unit = {}, viewModel: TesbihViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val sound by viewModel.sound.collectAsStateWithLifecycle()
    val audioManager = LocalContext.current.getSystemService(android.media.AudioManager::class.java)
    var showAdd by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val brand = LocalQiblioColors.current
    val preset = presets.firstOrNull { it.id == state.presetId } ?: presets.first()
    val source = preset.sourceDuaId?.let { DuaCatalog.byId(it) }
    val interaction = remember { MutableInteractionSource() }
    val progress by animateFloatAsState(
        targetValue = if (state.target > 0) state.count.toFloat() / state.target else 0f,
        animationSpec = spring(),
        label = "tesbih",
    )
    val pulse by animateFloatAsState(targetValue = if (state.count % 2 == 0) 1f else 0.985f, animationSpec = spring(), label = "pulse")
    val rowState = rememberLazyListState()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) viewModel.flush()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Keep the active dhikr visible when it changes (arrows, deep link or restore).
    LaunchedEffect(preset.id, presets.size) {
        val index = presets.indexOfFirst { it.id == preset.id }
        if (index >= 0) rowState.animateScrollToItem(index)
    }

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(
            title = stringResource(R.string.tesbih_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = onOpenStats) {
                    Icon(Icons.Rounded.BarChart, contentDescription = stringResource(R.string.tesbih_stats_title), tint = brand.onHeader)
                }
                IconButton(onClick = { viewModel.toggleSound() }) {
                    Icon(if (sound) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = stringResource(R.string.tesbih_sound), tint = if (sound) brand.gold else brand.onHeaderMuted)
                }
                IconButton(onClick = viewModel::toggleVibrate) {
                    Icon(Icons.Rounded.Vibration, contentDescription = stringResource(R.string.vibration), tint = if (state.vibrate) brand.gold else brand.onHeaderMuted)
                }
                IconButton(onClick = viewModel::reset) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = stringResource(R.string.action_reset), tint = brand.onHeader)
                }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            IconButton(onClick = { viewModel.step(-1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.tesbih_previous), tint = MaterialTheme.colorScheme.primary)
            }
            LazyRow(
                state = rowState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(presets, key = { it.id }) { p ->
                    val label = when {
                        p.id.startsWith("c_") -> p.transliterationTr
                        p.arabic.isBlank() -> stringResource(R.string.tesbih_free)
                        language == AppLanguage.TURKISH -> p.transliterationTr
                        language.isRtl -> p.arabic
                        else -> p.transliterationEn
                    }
                    FilterChip(
                        selected = p.id == preset.id,
                        onClick = { viewModel.selectPreset(p) },
                        label = { Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) },
                        leadingIcon = if (p.id == preset.id) ({ Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }) else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
                item(key = "add_custom") {
                    FilterChip(selected = false, onClick = { showAdd = true }, label = { Text("+ " + stringResource(R.string.tesbih_custom_add), maxLines = 1) })
                }
            }
            IconButton(onClick = { viewModel.step(1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.tesbih_next), tint = MaterialTheme.colorScheme.primary)
            }
            }
            if (showAdd) {
                CustomDhikrDialog(onDismiss = { showAdd = false }, onSave = { text, arabic, target ->
                    viewModel.addCustom(text, arabic, target)
                    showAdd = false
                })
            }
            if (preset.id.startsWith("c_") && preset.arabic.isBlank()) {
                Constrained(Modifier.padding(horizontal = 16.dp)) {
                    QiblioCard {
                        Text(preset.transliterationTr, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                if (preset.arabic.isNotBlank()) {
                    QiblioCard {
                        ArabicText(preset.arabic, scale = 1.15f, textAlign = TextAlign.Center)
                        Text(
                            if (language == AppLanguage.TURKISH || preset.id.startsWith("c_")) preset.transliterationTr else preset.transliterationEn,
                            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        source?.hadith?.let {
                            Text(
                                stringResource(R.string.source_hadith_short, stringResource(it.collection.labelRes()), it.number),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth(0.8f)
                    .aspectRatio(1f)
                    .scale(pulse)
                    .clip(CircleShape)
                    .clickable(interactionSource = interaction, indication = null) {
                        val completed = viewModel.increment()
                        if (sound) audioManager?.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, 0.6f)
                        if (state.vibrate) {
                            haptics.performHapticFeedback(if (completed) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val primary = MaterialTheme.colorScheme.primary
                val track = MaterialTheme.colorScheme.surfaceContainerHigh
                val gold = brand.gold
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 16.dp.toPx()
                    drawCircle(brush = brand.heroBrush, radius = size.minDimension / 2f - stroke)
                    drawArc(
                        color = track,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(gold, primary, gold)),
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        state.count.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 64.sp, fontWeight = FontWeight.Light),
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                    Text(
                        if (state.target > 0) stringResource(R.string.tesbih_of_target, state.target) else stringResource(R.string.tesbih_unlimited),
                        style = MaterialTheme.typography.labelLarge,
                        color = brand.goldSoft,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.tesbih_tap), style = MaterialTheme.typography.labelSmall, color = brand.onHeaderMuted)
                }
            }
            Spacer(Modifier.height(20.dp))
            Constrained(Modifier.padding(horizontal = 16.dp)) {
                Column {
                    SegmentedTabs(
                        options = TARGETS.map { if (it == 0) "∞" else it.toString() },
                        selected = TARGETS.indexOf(state.target).coerceAtLeast(0),
                        onSelect = { viewModel.setTarget(TARGETS[it]) },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(stringResource(R.string.tesbih_rounds), state.rounds.toString(), Modifier.weight(1f))
                        StatTile(stringResource(R.string.tesbih_total), state.total.toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    QiblioCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun CustomDhikrDialog(onDismiss: () -> Unit, onSave: (String, String, Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var arabic by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("33") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tesbih_custom_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(text, { text = it.take(120) }, label = { Text(stringResource(R.string.tesbih_custom_text)) }, singleLine = true)
                androidx.compose.material3.OutlinedTextField(arabic, { arabic = it.take(200) }, label = { Text(stringResource(R.string.tesbih_custom_arabic)) })
                androidx.compose.material3.OutlinedTextField(target, { target = it.filter(Char::isDigit).take(6) }, label = { Text(stringResource(R.string.tesbih_custom_target)) }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(enabled = text.isNotBlank(), onClick = { onSave(text, arabic, target.toIntOrNull() ?: 0) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
