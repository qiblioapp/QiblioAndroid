package com.qiblio.app.ui.common

import com.qiblio.app.audio.AudioPlayerController
import com.qiblio.app.data.catalog.ReciterCatalog
import com.qiblio.app.data.repository.AudioRepository
import com.qiblio.app.data.repository.AyahAudio
import com.qiblio.app.data.repository.QuranRepository
import com.qiblio.app.domain.model.AppSettings
import com.qiblio.app.domain.model.QuranRef
import javax.inject.Inject
import javax.inject.Singleton

/** Shared "play these ayahs" logic used by the home screen, reader and supplications. */
@Singleton
class AudioActions @Inject constructor(
    private val audio: AudioRepository,
    private val quran: QuranRepository,
    private val player: AudioPlayerController,
) {
    /** Plays [ref] (or the whole surah from [ref].fromAyah when [continueSurah] is true). */
    suspend fun play(ref: QuranRef, settings: AppSettings, continueSurah: Boolean = false): Result<Unit> = runCatching {
        val reciter = ReciterCatalog.byId(settings.quran.reciterId)
        val items: List<AyahAudio> = audio.playlist(
            reciter = reciter.id,
            surah = ref.surah,
            fromAyah = ref.fromAyah,
            toAyah = if (continueSurah) null else ref.toAyah,
        )
        if (items.isEmpty()) error("No audio")
        val surah = quran.surah(ref.surah)
        val name = surahDisplayName(ref.surah, surah?.nameLatin, surah?.nameArabic, settings.language)
        player.play(
            items = items,
            startIndex = 0,
            titleOf = { a -> "$name ${a.surah}:${a.ayah}" },
            artist = reciter.name,
            speed = settings.quran.playbackSpeed,
        )
    }

    /** Plays several references one after another (e.g. Al-Ikhlas, Al-Falaq, An-Nas). */
    suspend fun playAll(refs: List<QuranRef>, settings: AppSettings): Result<Unit> = runCatching {
        val reciter = ReciterCatalog.byId(settings.quran.reciterId)
        val items = refs.flatMap { audio.playlist(reciter.id, it.surah, it.fromAyah, it.toAyah) }
        if (items.isEmpty()) error("No audio")
        val names = refs.map { it.surah }.distinct().associateWith { n ->
            val s = quran.surah(n)
            surahDisplayName(n, s?.nameLatin, s?.nameArabic, settings.language)
        }
        player.play(items, 0, { a -> "${names[a.surah].orEmpty()} ${a.surah}:${a.ayah}" }, reciter.name, settings.quran.playbackSpeed)
    }
}
