package com.qiblio.app.ui.home

import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import android.app.AlarmManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qiblio.app.R
import com.qiblio.app.domain.hijri.IslamicDay
import com.qiblio.app.notifications.NotificationHelper
import com.qiblio.app.ui.common.Formatters
import com.qiblio.app.ui.common.labelRes
import com.qiblio.app.ui.components.BannerTone
import com.qiblio.app.ui.components.Constrained
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.QiblioCard
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.theme.LocalQiblioColors

/** "Yaklaşan Mübarek Günler": the next special days and nights, placed directly above the ayah of the day. */
@Composable
fun UpcomingDaysCard(days: List<IslamicDay>, onOpen: () -> Unit, officialHijri: Boolean = false) {
    val context = LocalContext.current
    QiblioCard(onClick = onOpen) {
        SectionTitle(stringResource(R.string.home_upcoming_days), art = R.drawable.ic3d_special_days)
        days.forEachIndexed { i, day ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Column(Modifier.padding(top = if (i == 0) 8.dp else 0.dp)) {
                Text(stringResource(day.type.labelRes()), style = MaterialTheme.typography.titleSmall)
                Text(
                    Formatters.fullDate(context, day.date) + if (day.isNight) " • " + stringResource(R.string.night_of) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // How the dates are calculated (regional announcements may differ by a day).
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(
            stringResource(if (officialHijri) R.string.upcoming_method_official else R.string.upcoming_method_calc),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Shown when prayer alerts are switched on but Android will not deliver them on time: notification
 * permission missing, (Android 12+) the exact alarm permission denied, or the last scheduling attempt
 * failed (recorded by the alarm scheduler). Re-checked on every resume.
 */
@Composable
fun AlertHealthBanner(onFix: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    var atRisk by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(lifecycle) {
        fun check() {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
            atRisk = !NotificationHelper.canPost(context) || !exact
            failed = com.qiblio.app.notifications.AlarmDeliveryLog(context).lastSchedule()?.mode ==
                com.qiblio.app.notifications.ScheduleMode.FAILED
        }
        check()
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) check() }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    if (atRisk || failed) {
        Constrained(Modifier.padding(horizontal = 16.dp)) {
            InfoBanner(
                stringResource(if (failed && !atRisk) R.string.home_alerts_failed else R.string.home_alerts_at_risk),
                tone = BannerTone.WARNING,
                icon = Icons.Rounded.NotificationsOff,
                actionLabel = stringResource(R.string.action_fix),
                onAction = onFix,
            )
        }
    }
}

/**
 * The device clock moved to another offset than the saved GPS location (travel): prayer times keep
 * using the saved place until the user updates it. No background location is used for this check.
 */
@Composable
fun ZoneChangeBanner(onOpenLocation: () -> Unit, viewModel: com.qiblio.app.ui.settings.TimeZoneViewModel = androidx.hilt.navigation.compose.hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val loc = state.location ?: return
    val device = state.deviceDiffers ?: return
    if (!state.locationIsGps) return
    Constrained(Modifier.padding(horizontal = 16.dp)) {
        InfoBanner(
            stringResource(R.string.tz_home_changed, device.offsetLabel, loc.name, loc.offsetLabel),
            tone = BannerTone.WARNING,
            actionLabel = stringResource(R.string.tz_update_location),
            onAction = onOpenLocation,
        )
    }
}

/** Entry to the Mevlüt (Premium) screen. */
@Composable
fun MevlidHomeCard(onOpen: () -> Unit) {
    val brand = LocalQiblioColors.current
    QiblioCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
            Image(painterResource(R.drawable.ic3d_mevlid), contentDescription = null, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.mevlid_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.mevlid_home_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.Lock, stringResource(R.string.premium_title), tint = brand.gold)
        }
    }
}
