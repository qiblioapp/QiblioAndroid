package com.qiblio.app.data.platform

import android.content.Context
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.qiblio.app.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import javax.inject.Inject
import javax.inject.Singleton

/** Holds the server API when a server address was configured at build time (qiblio.serverUrl). */
@Singleton
class PlatformClient @Inject constructor(client: OkHttpClient) {
    val baseUrl: String = BuildConfig.QIBLIO_SERVER_URL.trimEnd('/')
    val isConfigured: Boolean = baseUrl.startsWith("https://") || (BuildConfig.DEBUG && baseUrl.startsWith("http://"))

    val api: PlatformApi? = if (!isConfigured) null else Retrofit.Builder()
        .baseUrl("$baseUrl/")
        .client(client)
        .addConverterFactory(platformJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(PlatformApi::class.java)

    fun absolute(url: String): String = if (url.startsWith("/")) baseUrl + url else url

    companion object {
        @OptIn(ExperimentalSerializationApi::class)
        val platformJson: Json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
            encodeDefaults = true
            namingStrategy = JsonNamingStrategy.SnakeCase
        }

        /** Server error message (Turkish/English text from the API) or null. */
        fun errorCode(t: Throwable): String? = (t as? HttpException)?.response()?.errorBody()?.string()?.let { body ->
            runCatching { platformJson.decodeFromString(ErrorDto.serializer(), body).error }.getOrNull()
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object PlatformModule {
    @Provides
    @Singleton
    fun providePlatformDatabase(@ApplicationContext context: Context): PlatformDatabase =
        Room.databaseBuilder(context, PlatformDatabase::class.java, PlatformDatabase.NAME).build()

    @Provides fun tasbihDao(db: PlatformDatabase): TasbihDao = db.tasbihDao()
    @Provides fun kazaDao(db: PlatformDatabase): KazaDao = db.kazaDao()
    @Provides fun hatimDao(db: PlatformDatabase): HatimDao = db.hatimDao()
    @Provides fun goalDao(db: PlatformDatabase): GoalDao = db.goalDao()
    @Provides fun cmsDao(db: PlatformDatabase): CmsDao = db.cmsDao()
}
