package com.qiblio.app.ui.qibla

import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.ExploreOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qiblio.app.R
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.domain.model.SavedLocation
import com.qiblio.app.domain.qibla.QiblaCalculator
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.EmptyState
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SmallCaption
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.QiblioTopBar
import com.qiblio.app.ui.theme.LocalQiblioColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class QiblaUiState(val loaded: Boolean = false, val location: SavedLocation? = null, val bearing: Double = 0.0, val distanceKm: Double = 0.0)

@HiltViewModel
class QiblaViewModel @Inject constructor(settingsRepository: SettingsRepository) : ViewModel() {
    val state: StateFlow<QiblaUiState> = settingsRepository.settings.map { s ->
        val loc = s.location
        if (loc == null) {
            QiblaUiState(loaded = true)
        } else {
            QiblaUiState(true, loc, QiblaCalculator.bearing(loc.latitude, loc.longitude), QiblaCalculator.distanceKm(loc.latitude, loc.longitude))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QiblaUiState())
}

@Composable
fun QiblaScreen(onOpenLocation: () -> Unit, viewModel: QiblaViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val sensor = remember { CompassSensor(context.applicationContext) }
    var heading by remember { mutableFloatStateOf(0f) }
    var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    var unstable by remember { mutableStateOf(false) }
    var interference by remember { mutableStateOf(false) }
    var hasReading by remember { mutableStateOf(false) }
    val location = state.location

    DisposableEffect(lifecycleOwner, location) {
        sensor.listener = { r ->
            heading = r.heading
            accuracy = r.accuracy
            unstable = r.unstable
            interference = r.interference
            hasReading = true
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (location != null && sensor.isAvailable) {
                    sensor.start(location.latitude, location.longitude, view.display?.rotation ?: 0)
                }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                sensor.stop()
            }
        }
        // addObserver() replays ON_RESUME when the screen is already resumed, which starts the sensor.
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensor.stop()
            sensor.listener = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        QiblioTopBar(title = stringResource(R.string.qibla_title), subtitle = location?.name)
        if (state.loaded && location == null) {
            EmptyState(
                title = stringResource(R.string.location_needed_title),
                message = stringResource(R.string.qibla_location_needed),
                icon = Icons.Rounded.LocationOn,
                actionLabel = stringResource(R.string.action_choose_location),
                onAction = onOpenLocation,
            )
        } else if (state.loaded) {
            QiblaContent(
                state = state,
                sensorAvailable = sensor.isAvailable,
                heading = heading,
                accuracy = accuracy,
                unstable = unstable,
                interference = interference,
                declination = sensor.declinationDegrees,
                hasReading = hasReading,
                onAligned = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
            )
        }
    }
}

@Composable
private fun QiblaContent(
    state: QiblaUiState,
    sensorAvailable: Boolean,
    heading: Float,
    accuracy: Int,
    unstable: Boolean,
    interference: Boolean,
    declination: Float,
    hasReading: Boolean,
    onAligned: () -> Unit,
) {
    val delta = QiblaCalculator.signedDelta(heading.toDouble(), state.bearing)
    // An unsteady or disturbed compass must not announce "facing the Qibla".
    val reliable = !unstable && !interference
    val aligned = sensorAvailable && hasReading && reliable && abs(delta) <= ALIGN_TOLERANCE
    LaunchedEffect(aligned) { if (aligned) onAligned() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val status = when {
            !sensorAvailable -> stringResource(R.string.qibla_no_sensor, formatDegrees(state.bearing))
            !hasReading -> stringResource(R.string.qibla_waiting_sensor)
            aligned -> stringResource(R.string.qibla_aligned)
            delta > 0 -> stringResource(R.string.qibla_turn_right, formatDegrees(abs(delta)))
            else -> stringResource(R.string.qibla_turn_left, formatDegrees(abs(delta)))
        }
        Text(
            status,
            style = MaterialTheme.typography.titleMedium,
            color = if (aligned) LocalQiblioColors.current.gold else MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.widthIn(max = 380.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            CompassDial(
                heading = if (sensorAvailable) heading else 0f,
                qiblaBearing = state.bearing.toFloat(),
                aligned = aligned,
            )
        }
        if (sensorAvailable && (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW)) {
            InfoBanner(stringResource(R.string.qibla_calibrate), tone = BannerTone.WARNING, icon = Icons.Rounded.Warning)
        }
        if (sensorAvailable && hasReading && interference) {
            InfoBanner(stringResource(R.string.qibla_interference), tone = BannerTone.WARNING, icon = Icons.Rounded.Warning)
        } else if (sensorAvailable && hasReading && unstable) {
            InfoBanner(stringResource(R.string.qibla_unstable), tone = BannerTone.WARNING, icon = Icons.Rounded.Warning)
        }
        if (!sensorAvailable) {
            InfoBanner(stringResource(R.string.qibla_no_sensor_help), tone = BannerTone.WARNING, icon = Icons.Rounded.ExploreOff)
        }
        Constrained {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoTile(stringResource(R.string.qibla_angle), formatDegrees(state.bearing), Modifier.weight(1f))
                InfoTile(stringResource(R.string.qibla_distance), stringResource(R.string.km_value, String.format(Locale.getDefault(), "%,.0f", state.distanceKm)), Modifier.weight(1f))
                InfoTile(stringResource(R.string.qibla_heading), if (sensorAvailable && hasReading) formatDegrees(heading.toDouble()) else "—", Modifier.weight(1f))
            }
        }
        if (sensorAvailable) {
            SmallCaption(stringResource(R.string.qibla_declination_note, String.format(Locale.getDefault(), "%+.1f°", declination)))
        }
        InfoBanner(stringResource(R.string.qibla_tip), icon = Icons.Rounded.Explore)
    }
}

private const val ALIGN_TOLERANCE = 3.0

private fun formatDegrees(value: Double) = String.format(Locale.ROOT, "%.0f°", value)

@Composable
private fun InfoTile(label: String, value: String, modifier: Modifier = Modifier) {
    QiblioCard(modifier = modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** Animated compass: the dial turns with the device; the Kaaba marker sits at the qibla bearing. */
@Composable
private fun CompassDial(heading: Float, qiblaBearing: Float, aligned: Boolean) {
    val brand = LocalQiblioColors.current
    val textMeasurer = rememberTextMeasurer()
    // Unwrap the angle so the dial never spins the long way round between 359° and 0°.
    val unwrapped = remember { floatArrayOf(-heading) }
    val target = -heading
    var diff = (target - unwrapped[0]) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    unwrapped[0] += diff
    val rotation by animateFloatAsState(targetValue = unwrapped[0], animationSpec = tween(220), label = "dial")

    val north = stringResource(R.string.compass_n)
    val east = stringResource(R.string.compass_e)
    val south = stringResource(R.string.compass_s)
    val west = stringResource(R.string.compass_w)
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val gold = brand.gold

    Canvas(Modifier.fillMaxSize().padding(8.dp)) {
        val radius = min(size.width, size.height) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Glow when aligned.
        drawCircle(
            brush = Brush.radialGradient(
                listOf(if (aligned) gold.copy(alpha = 0.35f) else primary.copy(alpha = 0.10f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        drawCircle(color = surface, radius = radius * 0.92f, center = center)
        drawCircle(color = if (aligned) gold else primary.copy(alpha = 0.35f), radius = radius * 0.92f, center = center, style = Stroke(width = 3.dp.toPx()))

        rotate(degrees = rotation, pivot = center) {
            // Ticks
            for (deg in 0 until 360 step 5) {
                val major = deg % 30 == 0
                val outer = radius * 0.88f
                val inner = radius * if (major) 0.78f else 0.83f
                val a = Math.toRadians(deg.toDouble() - 90.0)
                drawLine(
                    color = if (major) onSurface.copy(alpha = 0.7f) else muted.copy(alpha = 0.4f),
                    start = Offset(center.x + (inner * cos(a)).toFloat(), center.y + (inner * sin(a)).toFloat()),
                    end = Offset(center.x + (outer * cos(a)).toFloat(), center.y + (outer * sin(a)).toFloat()),
                    strokeWidth = if (major) 2.5f else 1.5f,
                    cap = StrokeCap.Round,
                )
            }
            // Cardinal letters
            listOf(0 to north, 90 to east, 180 to south, 270 to west).forEach { (deg, label) ->
                val a = Math.toRadians(deg.toDouble() - 90.0)
                val r = radius * 0.66f
                val layout = textMeasurer.measure(
                    label,
                    TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (deg == 0) Color(0xFFD64545) else onSurface),
                )
                val pos = Offset(
                    center.x + (r * cos(a)).toFloat() - layout.size.width / 2f,
                    center.y + (r * sin(a)).toFloat() - layout.size.height / 2f,
                )
                rotate(degrees = -rotation, pivot = Offset(pos.x + layout.size.width / 2f, pos.y + layout.size.height / 2f)) {
                    drawText(layout, topLeft = pos)
                }
            }
            // Qibla line and Kaaba marker
            val qa = Math.toRadians(qiblaBearing.toDouble() - 90.0)
            val lineEnd = Offset(center.x + (radius * 0.70f * cos(qa)).toFloat(), center.y + (radius * 0.70f * sin(qa)).toFloat())
            drawLine(color = gold, start = center, end = lineEnd, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            val markerCenter = Offset(center.x + (radius * 0.80f * cos(qa)).toFloat(), center.y + (radius * 0.80f * sin(qa)).toFloat())
            val k = radius * 0.075f
            rotate(degrees = qiblaBearing, pivot = markerCenter) {
                drawRect(color = Color(0xFF111111), topLeft = Offset(markerCenter.x - k, markerCenter.y - k), size = Size(k * 2, k * 2))
                drawRect(color = gold, topLeft = Offset(markerCenter.x - k, markerCenter.y - k * 0.45f), size = Size(k * 2, k * 0.28f))
            }
        }

        // Fixed pointer at the top (device direction).
        val pointer = Path().apply {
            moveTo(center.x, center.y - radius * 0.98f)
            lineTo(center.x - radius * 0.06f, center.y - radius * 0.84f)
            lineTo(center.x + radius * 0.06f, center.y - radius * 0.84f)
            close()
        }
        drawPath(pointer, color = if (aligned) gold else primary)
        drawCircle(color = primary, radius = radius * 0.05f, center = center)
        drawCircle(color = surface, radius = radius * 0.025f, center = center)
    }
}
