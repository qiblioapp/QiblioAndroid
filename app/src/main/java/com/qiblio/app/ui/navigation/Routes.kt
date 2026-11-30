package com.qiblio.app.ui.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.ui.graphics.vector.ImageVector
import com.qiblio.app.R

object Routes {
    const val HOME = "home"
    const val QURAN = "quran"
    const val QIBLA = "qibla"
    const val DUAS = "duas"
    const val PROFILE = "profile"

    const val READER = "reader/{surah}?ayah={ayah}"
    fun reader(surah: Int, ayah: Int = 0) = "reader/$surah?ayah=$ayah"

    const val QURAN_SEARCH = "quran_search"
    const val PRAYER_TIMES = "prayer_times"

    const val TESBIH = "tesbih?preset={preset}"
    fun tesbih(preset: String? = null) = if (preset == null) "tesbih" else "tesbih?preset=${Uri.encode(preset)}"

    const val ESMA = "esma"
    const val HIJRI = "hijri"
    const val RAMADAN = "ramadan"
    const val TRACKER = "tracker"
    const val FAVORITES = "favorites"

    const val DUA_DETAIL = "dua/{id}"
    fun dua(id: String) = "dua/${Uri.encode(id)}"

    const val HADITH = "hadith/{collection}/{number}"
    fun hadith(collection: String, number: Int) = "hadith/$collection/$number"

    const val SETTINGS_LANGUAGE = "settings/language"
    const val SETTINGS_LOCATION = "settings/location"
    const val WORLD_CLOCK = "settings/world_clock"
    const val SETTINGS_PRAYER = "settings/prayer"
    const val SETTINGS_NOTIFICATIONS = "settings/notifications"
    const val SETTINGS_QURAN = "settings/quran"
    const val SETTINGS_DOWNLOADS = "settings/downloads"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
}

enum class TopLevelDestination(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    HOME(Routes.HOME, R.string.nav_home, Icons.Rounded.Home),
    QURAN(Routes.QURAN, R.string.nav_quran, Icons.AutoMirrored.Rounded.MenuBook),
    QIBLA(Routes.QIBLA, R.string.nav_qibla, Icons.Rounded.Explore),
    DUAS(Routes.DUAS, R.string.nav_duas, Icons.Rounded.VolunteerActivism),
    EDUCATION(com.qiblio.app.ui.platform.PlatformRoutes.EDUCATION, R.string.nav_education, Icons.Rounded.School),
    PROFILE(Routes.PROFILE, R.string.nav_profile, Icons.Rounded.Person),
}
