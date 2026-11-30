package com.qiblio.app.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.qiblio.app.R
import com.qiblio.app.domain.time.HeaderPeriod

/**
 * §16 header images, one per [HeaderPeriod]: the same scene under seven light moods (tools/header/render_header.py).
 * All are 2000×1200 WebP in res/drawable-nodpi with the same crop, so they line up when they cross-fade. nodpi keeps
 * Android from scaling them up on dense screens (one decoded image is about 9 MB; at most two exist during a fade).
 */
object HeaderArtwork {
    val images: Map<HeaderPeriod, Int> = mapOf(
        HeaderPeriod.IMSAK to R.drawable.header_imsak,
        HeaderPeriod.SABAH to R.drawable.header_sabah,
        HeaderPeriod.GUNES to R.drawable.header_gunes,
        HeaderPeriod.OGLE to R.drawable.header_ogle,
        HeaderPeriod.IKINDI to R.drawable.header_ikindi,
        HeaderPeriod.AKSAM to R.drawable.header_aksam,
        HeaderPeriod.YATSI to R.drawable.header_yatsi,
    )

    fun has(period: HeaderPeriod?): Boolean = period != null && images.containsKey(period)

    /**
     * Even dimming over the whole picture, so white and gold header text stays readable across the full width
     * (measured: white text at least 4.8:1 for 98 % of the next-prayer card together with its darker panel).
     */
    fun scrim(period: HeaderPeriod): Float = when (period) {
        HeaderPeriod.GUNES, HeaderPeriod.OGLE, HeaderPeriod.IKINDI -> 0.22f
        HeaderPeriod.SABAH, HeaderPeriod.AKSAM -> 0.12f
        HeaderPeriod.IMSAK, HeaderPeriod.YATSI -> 0f
    }
}

/** Cross-fades between the period images; draws nothing when no image is available for the period. */
@Composable
fun PrayerHeaderBackdrop(period: HeaderPeriod?, modifier: Modifier = Modifier) {
    if (period == null || !HeaderArtwork.has(period)) return
    Box(modifier) {
        Crossfade(targetState = period, animationSpec = tween(900), label = "header") { p ->
            val res = HeaderArtwork.images[p] ?: return@Crossfade
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(res),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.CenterEnd,   // keeps the mosque (right half) in view on narrow screens
                    modifier = Modifier.fillMaxSize(),
                )
                val dim = HeaderArtwork.scrim(p)
                if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
            }
        }
        // keeps white header text readable on every image
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0x99000000), Color(0x33000000), Color.Transparent))))
    }
}
