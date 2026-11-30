package com.qiblio.app.di

import android.content.Context
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.qiblio.app.BuildConfig
import com.qiblio.app.data.local.db.AudioDao
import com.qiblio.app.data.local.db.DailyDao
import com.qiblio.app.data.local.db.HadithDao
import com.qiblio.app.data.local.db.QiblioDatabase
import com.qiblio.app.data.local.db.QuranDao
import com.qiblio.app.data.local.db.UserDataDao
import com.qiblio.app.data.local.db.WorshipDao
import com.qiblio.app.data.remote.AlQuranApi
import com.qiblio.app.data.remote.GeocodingApi
import com.qiblio.app.data.remote.HadithApi
import com.qiblio.app.domain.hijri.FallbackHijriEngine
import com.qiblio.app.domain.hijri.HijriEngine
import com.qiblio.app.domain.hijri.JavaTimeHijriEngine
import com.qiblio.app.domain.hijri.TabularHijriEngine
import com.qiblio.app.domain.prayer.PrayerTimeCalculator
import com.qiblio.app.core.IcuHijriEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** Coroutine scope that lives as long as the app process (downloads, sync). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun providePrayerTimeCalculator(): PrayerTimeCalculator = PrayerTimeCalculator()

    @Provides
    @Singleton
    fun provideHijriEngine(): HijriEngine = FallbackHijriEngine(
        listOf(JavaTimeHijriEngine(), IcuHijriEngine(), TabularHijriEngine()),
    )
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * qiblio.db holds user data (worship log, bookmarks, favourites, reading history) next to the
     * re-downloadable Quran text, so it must never be recreated silently. There is deliberately no
     * destructive fallback: every future schema version needs an explicit Migration (a missing one
     * fails loudly in testing instead of wiping users' records). The schema is still at version 1.
     */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): QiblioDatabase =
        Room.databaseBuilder(context, QiblioDatabase::class.java, QiblioDatabase.NAME)
            .build()

    @Provides
    fun provideQuranDao(db: QiblioDatabase): QuranDao = db.quranDao()

    @Provides
    fun provideUserDataDao(db: QiblioDatabase): UserDataDao = db.userDataDao()

    @Provides
    fun provideHadithDao(db: QiblioDatabase): HadithDao = db.hadithDao()

    @Provides
    fun provideDailyDao(db: QiblioDatabase): DailyDao = db.dailyDao()

    @Provides
    fun provideAudioDao(db: QiblioDatabase): AudioDao = db.audioDao()

    @Provides
    fun provideWorshipDao(db: QiblioDatabase): WorshipDao = db.worshipDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "Qiblio-Android/${BuildConfig.VERSION_NAME}")
                    .build()
                chain.proceed(request)
            }
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        }
        return builder.build()
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideAlQuranApi(client: OkHttpClient, json: Json): AlQuranApi =
        retrofit(AlQuranApi.BASE_URL, client, json).create(AlQuranApi::class.java)

    @Provides
    @Singleton
    fun provideHadithApi(client: OkHttpClient, json: Json): HadithApi =
        retrofit(HadithApi.BASE_URL, client, json).create(HadithApi::class.java)

    @Provides
    @Singleton
    fun provideGeocodingApi(client: OkHttpClient, json: Json): GeocodingApi =
        retrofit(GeocodingApi.BASE_URL, client, json).create(GeocodingApi::class.java)
}
