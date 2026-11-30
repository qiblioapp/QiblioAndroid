package com.qiblio.app.ui.onboarding

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qiblio.app.R
import com.qiblio.app.ui.components.IslamicPattern
import com.qiblio.app.ui.components.QiblioLogo
import com.qiblio.app.ui.settings.LanguageList
import com.qiblio.app.ui.settings.LocationPicker
import com.qiblio.app.ui.settings.LocationViewModel
import com.qiblio.app.ui.settings.SettingsViewModel
import com.qiblio.app.ui.theme.LocalQiblioColors

/** First-run flow: language → location (with explanation) → notifications. Every step can be skipped. */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    locationViewModel: LocationViewModel = hiltViewModel(),
) {
    val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()
    val region by settingsViewModel.region.collectAsStateWithLifecycle()
    val locationState by locationViewModel.state.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val brand = LocalQiblioColors.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onFinished() }

    LaunchedEffect(locationState.saved) {
        if (locationState.saved && step == 1) {
            locationViewModel.consumeSaved()
            step = 2
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(brand.heroBrush),
        ) {
            IslamicPattern(Modifier.matchParentSize())
            Column(Modifier.statusBarsPadding().padding(24.dp)) {
                QiblioLogo()
                Spacer(Modifier.height(18.dp))
                Text(
                    when (step) {
                        0 -> stringResource(R.string.onboarding_welcome_title)
                        1 -> stringResource(R.string.onboarding_location_title)
                        else -> stringResource(R.string.onboarding_notifications_title)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when (step) {
                        0 -> stringResource(R.string.onboarding_welcome_text)
                        1 -> stringResource(R.string.onboarding_location_text)
                        else -> stringResource(R.string.onboarding_notifications_text)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = brand.onHeaderMuted,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        Box(
                            Modifier
                                .size(width = if (i == step) 26.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (i == step) brand.gold else Color.White.copy(alpha = 0.35f)),
                        )
                    }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            AnimatedContent(targetState = step, label = "onboarding") { current ->
                when (current) {
                    0 -> LanguageList(
                        current = settingsState.settings?.language,
                        onSelect = settingsViewModel::setLanguage,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        currentRegion = region,
                        onSelectRegion = settingsViewModel::setLanguageRegion,
                    )
                    1 -> LocationPicker(viewModel = locationViewModel, modifier = Modifier.padding(horizontal = 16.dp))
                    else -> Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(painterResource(R.drawable.ic3d_notifications), contentDescription = null, modifier = Modifier.size(64.dp))
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            stringResource(R.string.onboarding_notifications_detail),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { if (step < 2) step++ else onFinished() }) {
                Text(stringResource(R.string.action_skip))
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    when (step) {
                        0, 1 -> step++
                        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onFinished()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(
                    when (step) {
                        2 -> stringResource(R.string.action_allow_and_start)
                        else -> stringResource(R.string.action_continue)
                    },
                )
            }
        }
    }
}
