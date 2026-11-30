package com.qiblio.app.data.remote

import com.qiblio.app.data.remote.dto.AlQuranResponse
import com.qiblio.app.data.remote.dto.GeocodingResponse
import com.qiblio.app.data.remote.dto.HadithEditionDto
import com.qiblio.app.data.remote.dto.QuranEditionDto
import com.qiblio.app.data.remote.dto.SurahEditionDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** AlQuran.cloud – Quran text (Tanzil), translations and verse-by-verse audio URLs. No API key. */
interface AlQuranApi {
    @GET("v1/quran/{edition}")
    suspend fun quran(@Path("edition") edition: String): AlQuranResponse<QuranEditionDto>

    @GET("v1/surah/{surah}/{edition}")
    suspend fun surah(
        @Path("surah") surah: Int,
        @Path("edition") edition: String,
    ): AlQuranResponse<SurahEditionDto>

    companion object {
        const val BASE_URL = "https://api.alquran.cloud/"
        const val ARABIC_EDITION = "quran-uthmani"
    }
}

/** Open Hadith API served through jsDelivr. No API key. */
interface HadithApi {
    @GET("editions/{edition}.min.json")
    suspend fun edition(@Path("edition") edition: String): HadithEditionDto

    @GET("editions/{edition}.json")
    suspend fun editionPretty(@Path("edition") edition: String): HadithEditionDto

    @GET("editions/{edition}/sections/{section}.min.json")
    suspend fun section(@Path("edition") edition: String, @Path("section") section: Int): HadithEditionDto

    @GET("editions/{edition}/sections/{section}.json")
    suspend fun sectionPretty(@Path("edition") edition: String, @Path("section") section: Int): HadithEditionDto

    @GET("editions/{edition}/{number}.min.json")
    suspend fun single(@Path("edition") edition: String, @Path("number") number: Int): HadithEditionDto

    @GET("editions/{edition}/{number}.json")
    suspend fun singlePretty(@Path("edition") edition: String, @Path("number") number: Int): HadithEditionDto

    companion object {
        const val BASE_URL = "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/"
    }
}

/** Open-Meteo geocoding – city search with IANA time zones. No API key (non-commercial use). */
interface GeocodingApi {
    @GET("v1/search")
    suspend fun search(
        @Query("name") name: String,
        @Query("count") count: Int = 15,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json",
    ): GeocodingResponse

    companion object {
        const val BASE_URL = "https://geocoding-api.open-meteo.com/"
    }
}
