package com.qiblio.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qiblio.app.ui.calendar.HijriCalendarScreen
import com.qiblio.app.ui.calendar.RamadanScreen
import com.qiblio.app.ui.duas.DuaDetailScreen
import com.qiblio.app.ui.duas.DuasScreen
import com.qiblio.app.ui.duas.HadithDetailScreen
import com.qiblio.app.ui.esma.EsmaScreen
import com.qiblio.app.ui.favorites.FavoritesScreen
import com.qiblio.app.ui.home.HomeScreen
import com.qiblio.app.ui.navigation.Routes
import com.qiblio.app.ui.navigation.TopLevelDestination
import com.qiblio.app.ui.onboarding.OnboardingScreen
import com.qiblio.app.ui.prayer.PrayerTimesScreen
import com.qiblio.app.ui.profile.ProfileScreen
import com.qiblio.app.ui.qibla.QiblaScreen
import com.qiblio.app.ui.quran.QuranScreen
import com.qiblio.app.ui.quran.QuranSearchScreen
import com.qiblio.app.ui.quran.ReaderScreen
import com.qiblio.app.ui.settings.AboutScreen
import com.qiblio.app.ui.settings.DownloadsScreen
import com.qiblio.app.ui.settings.LanguageScreen
import com.qiblio.app.ui.settings.LocationScreen
import com.qiblio.app.ui.settings.NotificationSettingsScreen
import com.qiblio.app.ui.settings.PrayerSettingsScreen
import com.qiblio.app.ui.settings.PrivacyPolicyScreen
import com.qiblio.app.ui.settings.QuranSettingsScreen
import com.qiblio.app.ui.tesbih.TesbihScreen
import com.qiblio.app.ui.theme.QiblioTheme
import com.qiblio.app.ui.tracker.TrackerScreen
import com.qiblio.app.ui.platform.PlatformRootViewModel
import com.qiblio.app.ui.platform.PlatformRoutes
import com.qiblio.app.ui.platform.platformGraph

@Composable
fun QiblioRoot(viewModel: MainViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val typeface = state.quranTypeface
    val arabicFont = remember(typeface) { typeface?.let { FontFamily(it) } ?: FontFamily.Serif }

    val platformViewModel: PlatformRootViewModel = hiltViewModel()
    val fontScale by platformViewModel.fontScale.collectAsStateWithLifecycle()

    QiblioTheme(themeMode = settings?.themeMode ?: com.qiblio.app.domain.model.ThemeMode.SYSTEM, arabicFontFamily = arabicFont, fontScale = fontScale) {
        when {
            settings == null -> Box(Modifier.fillMaxSize())
            !settings.onboardingDone -> OnboardingScreen(onFinished = viewModel::completeOnboarding)
            else -> MainScaffold()
        }
    }
}

@Composable
private fun MainScaffold() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDestination = backStack?.destination
    val topLevelRoutes = TopLevelDestination.entries.map { it.route }
    val showBottomBar = currentDestination?.route in topLevelRoutes
    // Six tabs: on narrow phones the labels get a slightly smaller size so nothing overflows.
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val compactNav = configuration.screenWidthDp < 380
    // §14: tablets, unfolded foldables and large windows (≥ 600 dp wide and tall enough for six items)
    // use a navigation rail at the side; phones (also in landscape) keep the bottom bar.
    val useRail = configuration.screenWidthDp >= 600 && configuration.screenHeightDp >= 480
    val ornaments = com.qiblio.app.ui.theme.LocalQiblioOrnaments.current
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar && !useRail) Column {
                if (ornaments) com.qiblio.app.ui.components.GoldOrnamentDivider()
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateTopLevel(destination.route) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = {
                                Text(
                                    stringResource(destination.label),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                    style = if (compactNav) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp)
                                    else MaterialTheme.typography.labelSmall,
                                )
                            },
                            alwaysShowLabel = true,
                            colors = itemColors,
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (useRail) {
            androidx.compose.foundation.layout.Row(Modifier.padding(padding).fillMaxSize()) {
                if (showBottomBar) {
                    androidx.compose.material3.NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                            androidx.compose.material3.NavigationRailItem(
                                selected = selected,
                                onClick = { navController.navigateTopLevel(destination.route) },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = {
                                    Text(
                                        stringResource(destination.label),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                alwaysShowLabel = true,
                                colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    }
                    androidx.compose.material3.VerticalDivider(
                        color = if (ornaments) com.qiblio.app.ui.theme.LocalQiblioColors.current.gold.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                QiblioNavHost(
                    navController,
                    Modifier.weight(1f).then(if (showBottomBar) Modifier.navigationBarsPadding() else Modifier),
                )
            }
        } else {
            QiblioNavHost(navController, Modifier.padding(padding))
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun QiblioNavHost(navController: NavHostController, modifier: Modifier) {
    val back: () -> Unit = { navController.popBackStack() }
    NavHost(navController = navController, startDestination = Routes.HOME, modifier = modifier) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenReader = { surah, ayah -> navController.navigate(Routes.reader(surah, ayah)) },
                onOpenQibla = { navController.navigateTopLevel(Routes.QIBLA) },
                onOpenTesbih = { navController.navigate(Routes.tesbih()) },
                onOpenPrayerTimes = { navController.navigate(Routes.PRAYER_TIMES) },
                onOpenEsma = { navController.navigate(Routes.ESMA) },
                onOpenHijri = { navController.navigate(Routes.HIJRI) },
                onOpenRamadan = { navController.navigate(Routes.RAMADAN) },
                onOpenTracker = { navController.navigate(Routes.TRACKER) },
                onOpenDua = { id -> navController.navigate(Routes.dua(id)) },
                onOpenHadith = { collection, number -> navController.navigate(Routes.hadith(collection, number)) },
                onOpenLocation = { navController.navigate(Routes.SETTINGS_LOCATION) },
                onOpenQuran = { navController.navigateTopLevel(Routes.QURAN) },
                onOpenMevlid = { navController.navigate(com.qiblio.app.ui.platform.PlatformRoutes.MEVLID) },
                onOpenNotificationSettings = { navController.navigate(Routes.SETTINGS_NOTIFICATIONS) },
            )
        }
        composable(Routes.QURAN) {
            QuranScreen(
                onOpenSurah = { surah, ayah -> navController.navigate(Routes.reader(surah, ayah)) },
                onOpenSearch = { navController.navigate(Routes.QURAN_SEARCH) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS_QURAN) },
            )
        }
        composable(
            route = Routes.READER,
            arguments = listOf(
                navArgument("surah") { type = NavType.IntType },
                navArgument("ayah") {
                    type = NavType.IntType
                    defaultValue = 0
                },
            ),
        ) {
            ReaderScreen(
                onBack = back,
                onOpenSettings = { navController.navigate(Routes.SETTINGS_QURAN) },
                onStudyAyah = { surah, ayah -> navController.navigate(PlatformRoutes.ayahStudy(surah, ayah)) },
            )
        }
        composable(Routes.QURAN_SEARCH) {
            QuranSearchScreen(onBack = back, onOpenAyah = { surah, ayah -> navController.navigate(Routes.reader(surah, ayah)) })
        }
        composable(Routes.QIBLA) {
            QiblaScreen(onOpenLocation = { navController.navigate(Routes.SETTINGS_LOCATION) })
        }
        composable(Routes.DUAS) {
            DuasScreen(
                onOpenDua = { id -> navController.navigate(Routes.dua(id)) },
                onOpenTesbih = { preset -> navController.navigate(Routes.tesbih(preset)) },
            )
        }
        composable(
            route = Routes.DUA_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) {
            DuaDetailScreen(
                onBack = back,
                onOpenHadith = { collection, number -> navController.navigate(Routes.hadith(collection, number)) },
                onOpenTesbih = { preset -> navController.navigate(Routes.tesbih(preset)) },
            )
        }
        composable(
            route = Routes.HADITH,
            arguments = listOf(
                navArgument("collection") { type = NavType.StringType },
                navArgument("number") { type = NavType.IntType },
            ),
        ) {
            HadithDetailScreen(onBack = back)
        }
        composable(Routes.PROFILE) {
            ProfileScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable(Routes.PRAYER_TIMES) {
            PrayerTimesScreen(
                onBack = back,
                onOpenSettings = { navController.navigate(Routes.SETTINGS_PRAYER) },
                onOpenNotifications = { navController.navigate(Routes.SETTINGS_NOTIFICATIONS) },
                onOpenLocation = { navController.navigate(Routes.SETTINGS_LOCATION) },
            )
        }
        composable(
            route = Routes.TESBIH,
            arguments = listOf(
                navArgument("preset") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            TesbihScreen(onBack = back, onOpenStats = { navController.navigate(PlatformRoutes.WORSHIP_STATS) })
        }
        composable(Routes.ESMA) { EsmaScreen(onBack = back) }
        composable(Routes.HIJRI) { HijriCalendarScreen(onBack = back, onOpenArticle = { navController.navigate(PlatformRoutes.article(it)) }) }
        composable(Routes.RAMADAN) { RamadanScreen(onBack = back, onOpenLocation = { navController.navigate(Routes.SETTINGS_LOCATION) }) }
        composable(Routes.TRACKER) { TrackerScreen(onBack = back) }
        composable(Routes.FAVORITES) {
            FavoritesScreen(
                onBack = back,
                onOpenAyah = { surah, ayah -> navController.navigate(Routes.reader(surah, ayah)) },
                onOpenDua = { id -> navController.navigate(Routes.dua(id)) },
            )
        }
        composable(Routes.SETTINGS_LANGUAGE) { LanguageScreen(onBack = back) }
        composable(Routes.SETTINGS_LOCATION) { LocationScreen(onBack = back, onDone = back, onOpenWorldClock = { navController.navigate(Routes.WORLD_CLOCK) }) }
        composable(Routes.WORLD_CLOCK) { com.qiblio.app.ui.settings.WorldClockScreen(onBack = back) }
        composable(Routes.SETTINGS_PRAYER) { PrayerSettingsScreen(onBack = back) }
        composable(Routes.SETTINGS_NOTIFICATIONS) { NotificationSettingsScreen(onBack = back) }
        composable(Routes.SETTINGS_QURAN) { QuranSettingsScreen(onBack = back, onOpenDownloads = { navController.navigate(Routes.SETTINGS_DOWNLOADS) }) }
        composable(Routes.SETTINGS_DOWNLOADS) { DownloadsScreen(onBack = back) }
        composable(Routes.ABOUT) { AboutScreen(onBack = back, onOpenPrivacy = { navController.navigate(Routes.PRIVACY) }) }
        composable(Routes.PRIVACY) { PrivacyPolicyScreen(onBack = back) }
        platformGraph(
            nav = navController,
            openReader = { surah, ayah -> navController.navigate(Routes.reader(surah, ayah)) },
            openDua = { id -> navController.navigate(Routes.dua(id)) },
            openTesbih = { navController.navigate(Routes.tesbih()) },
        )
    }
}
