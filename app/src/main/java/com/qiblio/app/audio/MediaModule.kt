package com.qiblio.app.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MediaModule {

    /** Streaming cache: recently played recitations are kept (up to 200 MB) and replay offline. */
    @OptIn(UnstableApi::class)
    @Provides
    @Singleton
    fun provideAudioCache(@ApplicationContext context: Context): SimpleCache =
        SimpleCache(
            File(context.cacheDir, "audio_stream_cache"),
            LeastRecentlyUsedCacheEvictor(200L * 1024L * 1024L),
            StandaloneDatabaseProvider(context),
        )
}
