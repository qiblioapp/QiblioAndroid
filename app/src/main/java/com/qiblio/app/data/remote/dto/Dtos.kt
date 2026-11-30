package com.qiblio.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------- AlQuran.cloud (https://alquran.cloud/api) ----------

@Serializable
data class AlQuranResponse<T>(
    val code: Int = 0,
    val status: String = "",
    val data: T,
)

@Serializable
data class EditionDto(
    val identifier: String = "",
    val language: String = "",
    val name: String = "",
    val englishName: String = "",
    val format: String = "",
    val type: String = "",
    val direction: String? = null,
)

@Serializable
data class AyahDto(
    val number: Int,
    val text: String = "",
    val numberInSurah: Int,
    val juz: Int = 0,
    val page: Int = 0,
    val audio: String? = null,
    val audioSecondary: List<String>? = null,
)

@Serializable
data class SurahDto(
    val number: Int,
    val name: String = "",
    val englishName: String = "",
    val englishNameTranslation: String = "",
    val revelationType: String = "",
    val numberOfAyahs: Int = 0,
    val ayahs: List<AyahDto> = emptyList(),
)

@Serializable
data class QuranEditionDto(
    val surahs: List<SurahDto> = emptyList(),
    val edition: EditionDto? = null,
)

@Serializable
data class SurahEditionDto(
    val number: Int,
    val name: String = "",
    val englishName: String = "",
    val ayahs: List<AyahDto> = emptyList(),
    val edition: EditionDto? = null,
)

// ---------- Open Hadith API (https://github.com/fawazahmed0/hadith-api, Unlicense) ----------

@Serializable
data class HadithEditionDto(
    val metadata: HadithMetadataDto? = null,
    val hadiths: List<HadithDto> = emptyList(),
)

@Serializable
data class HadithMetadataDto(
    val name: String? = null,
)

@Serializable
data class HadithDto(
    val hadithnumber: Double,
    val arabicnumber: Double? = null,
    val text: String = "",
    val grades: List<GradeDto> = emptyList(),
    val reference: ReferenceDto? = null,
)

@Serializable
data class GradeDto(
    val name: String = "",
    val grade: String = "",
)

@Serializable
data class ReferenceDto(
    val book: Double? = null,
    val hadith: Double? = null,
)

// ---------- Open-Meteo Geocoding (https://open-meteo.com/en/docs/geocoding-api) ----------

@Serializable
data class GeocodingResponse(
    val results: List<GeoResultDto>? = null,
)

@Serializable
data class GeoResultDto(
    val id: Long = 0,
    val name: String = "",
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    @SerialName("country_code") val countryCode: String? = null,
    val admin1: String? = null,
    val timezone: String? = null,
    val population: Long? = null,
)
