package com.qiblio.app.data.platform

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Qıblio server API v1 (server/ folder). JSON uses snake_case; see PlatformModule for the naming strategy. */
interface PlatformApi {
    @GET("api/v1/config") suspend fun config(): ConfigDto
    @GET("api/v1/content") suspend fun content(@Query("since") since: Long): ContentResponseDto
    @GET("api/v1/announcements") suspend fun announcements(@Query("lang") lang: String): AnnouncementsDto
    @POST("api/v1/auth/register") suspend fun register(@Body body: AuthRequest): AuthResponse
    @POST("api/v1/auth/login") suspend fun login(@Body body: AuthRequest): AuthResponse
    @POST("api/v1/auth/logout") suspend fun logout(@Header("Authorization") auth: String): OkDto
    @POST("api/v1/auth/delete") suspend fun deleteAccount(@Header("Authorization") auth: String, @Body body: PasswordRequest): OkDto
    @GET("api/v1/me") suspend fun me(@Header("Authorization") auth: String): MeDto
    @GET("api/v1/sync") suspend fun syncGet(@Header("Authorization") auth: String): SyncGetDto
    @PUT("api/v1/sync") suspend fun syncPut(@Header("Authorization") auth: String, @Body body: SyncPutDto): SyncPutResponse
    @POST("api/v1/purchases/verify") suspend fun verify(@Header("Authorization") auth: String, @Body body: VerifyRequest): VerifyResponse
    @POST("api/v1/feedback") suspend fun feedback(@Body body: FeedbackRequest): OkDto
    @POST("api/v1/stats/daily") suspend fun dailyStats(@Body body: DailyStatsRequest): OkDto
    @GET("api/v1/quran/words/{key}") suspend fun words(@Path("key") key: String, @Query("lang") lang: String): WordsDto
    @GET("api/v1/mevlid") suspend fun mevlid(@Header("Authorization") auth: String?): MevlidListDto
    @GET("api/v1/mevlid/{id}/stream") suspend fun mevlidStream(@Path("id") id: Int, @Header("Authorization") auth: String?): MevlidStreamDto
}

@Serializable data class OkDto(val ok: Boolean = true)
@Serializable data class ErrorDto(val error: String = "", val message: String = "")
@Serializable data class MaintenanceDto(val active: Boolean = false, val message: String = "")
@Serializable data class ProductDto(val id: String, val period: String = "P1M")
@Serializable data class PremiumConfigDto(
    val enabled: Boolean = false,
    val products: List<ProductDto> = emptyList(),
    val features: List<String> = emptyList(),
    val verificationAvailable: Boolean = false,
)
@Serializable data class ZakatConfigDto(
    val nisabGoldGrams: Double = 80.18,
    val nisabSilverGrams: Double = 561.0,
    val basis: String = "gold",
    val source: String = "",
)
@Serializable data class FitreDto(val year: Int, val amount: Double, val currency: String = "TRY", val source: String = "", val note: String = "")
@Serializable data class HijriCorrectionDto(val region: String, val year: Int, val month: Int, val start: String, val source: String = "")
@Serializable data class PrayerRuleDto(
    val country: String,
    val city: String = "",
    val method: String? = null,
    val asr: String? = null,
    val offsets: Map<String, Int> = emptyMap(),
    val note: String? = null,
)
@Serializable data class LanguageDto(val code: String, val name: String = "", val nativeName: String = "", val rtl: Int = 0)
@Serializable data class AdhanDto(
    val id: Int,
    val title: String,
    val reciter: String? = null,
    val license: String,
    val attribution: String,
    val sourceUrl: String,
    val durationSec: Int? = null,
    val sha256: String? = null,
    val size: Long? = null,
    val url: String? = null,
)
@Serializable data class ConfigDto(
    val serverTime: Long = 0,
    val maintenance: MaintenanceDto = MaintenanceDto(),
    val features: Map<String, Boolean> = emptyMap(),
    val premium: PremiumConfigDto = PremiumConfigDto(),
    val wordMeaningsAvailable: Boolean = false,
    val zakat: ZakatConfigDto = ZakatConfigDto(),
    val fitre: FitreDto? = null,
    val hijriCorrections: List<HijriCorrectionDto> = emptyList(),
    val prayerRules: List<PrayerRuleDto> = emptyList(),
    val languages: List<LanguageDto> = emptyList(),
    val adhans: List<AdhanDto> = emptyList(),
    val contentVersion: Long = 0,
)
/** Remote on/off switches set in the admin panel (Ayarlar → Özellikler). A missing key means "on". */
object Features {
    const val MOSQUE_MAP = "mosque_map"
    const val WORD_MEANINGS = "word_meanings"
    const val EDUCATION = "education"
    const val QUIZ = "quiz"
    const val ACCOUNT_SYNC = "account_sync"
    const val ANNOUNCEMENTS = "announcements"
}

fun ConfigDto?.featureOn(key: String): Boolean = this?.features?.get(key) ?: true

@Serializable data class SourceDto(val title: String, val url: String = "", val note: String = "")
@Serializable data class CmsItemDto(
    val id: Int,
    val type: String,
    val lang: String,
    val group: String,
    val title: String,
    val category: String? = null,
    val data: JsonObject = JsonObject(emptyMap()),
    val sources: List<SourceDto> = emptyList(),
    val machineTranslation: Boolean = false,
    val version: Int = 1,
    val publishedAt: Long? = null,
)
@Serializable data class ContentResponseDto(
    val items: List<CmsItemDto> = emptyList(),
    val removed: List<Int> = emptyList(),
    val nextSince: Long = 0,
    val complete: Boolean = true,
)
@Serializable data class AnnouncementDto(
    val id: Int,
    val lang: String,
    val title: String,
    val body: String,
    val link: String? = null,
    val startsAt: Long? = null,
    val endsAt: Long? = null,
    val notify: Int = 0,
)
@Serializable data class AnnouncementsDto(val items: List<AnnouncementDto> = emptyList())
@Serializable data class AuthRequest(val email: String, val password: String, val displayName: String? = null, val device: String? = null)
@Serializable data class UserDto(val id: Int, val email: String)
@Serializable data class AuthResponse(val user: UserDto, val token: String, val expiresAt: Long = 0)
@Serializable data class PasswordRequest(val password: String)
@Serializable data class EntitlementDto(
    val premium: Boolean = false,
    val source: String? = null,
    val productId: String? = null,
    val expiresAt: Long? = null,
    val autoRenewing: Boolean = false,
    val state: String? = null,
    val isTest: Boolean = false,
)
@Serializable data class PurchaseHistoryDto(
    val productId: String,
    val state: String,
    val isTest: Int = 0,
    val expiresAt: Long? = null,
    val autoRenewing: Int? = null,
    val createdAt: Long = 0,
)
@Serializable data class MeDto(
    val id: Int,
    val email: String,
    val displayName: String? = null,
    val createdAt: Long = 0,
    val lastSyncAt: Long? = null,
    val entitlement: EntitlementDto = EntitlementDto(),
    val purchases: List<PurchaseHistoryDto> = emptyList(),
)
@Serializable data class SyncGetDto(val version: Int = 0, val payload: JsonObject? = null, val updatedAt: Long? = null)
@Serializable data class SyncPutDto(val baseVersion: Int, val payload: JsonObject)
@Serializable data class SyncPutResponse(val version: Int)
@Serializable data class VerifyRequest(val productId: String, val purchaseToken: String)
@Serializable data class VerifyResponse(val entitlement: EntitlementDto)
@Serializable data class FeedbackRequest(
    val kind: String,
    val message: String,
    val contact: String? = null,
    val appVersion: String,
    val lang: String,
    val device: String? = null,
)
@Serializable data class DailyStatsRequest(val day: String, val prayers: Int, val dhikr: Int, val quranPages: Int, val goals: Int, val kaza: Int)
@Serializable data class WordDto(
    val position: Int? = null,
    val arabic: String? = null,
    val meaning: String? = null,
    val meaningLanguage: String? = null,
    val transliteration: String? = null,
)
@Serializable data class WordsDto(val verseKey: String, val requestedLanguage: String = "", val words: List<WordDto> = emptyList(), val source: String = "")

/** Mevlid-i Şerif sections. Locked sections carry only metadata; text and audio need a verified subscription. */
@Serializable data class MevlidSectionDto(
    val id: Int,
    val title: String,
    val premium: Boolean = true,
    val locked: Boolean = true,
    val text: String? = null,
    val textSource: String? = null,
    val performer: String? = null,
    val rightsHolder: String = "",
    val license: String = "",
    val attribution: String = "",
    val sourceUrl: String = "",
    val hasAudio: Boolean = false,
    val durationSec: Int? = null,
    /** Why a section is locked, decided by the server: "premium", "group" or "unavailable" (could not be checked). */
    val lockReason: String? = null,
)

@Serializable data class MevlidListDto(
    val sections: List<MevlidSectionDto> = emptyList(),
    val premiumActive: Boolean = false,
    val entitled: Boolean = false,
    /** Access mode set in the panel: "section", "free", "premium" or "groups" (informational; the server enforces it). */
    val accessMode: String = "section",
)

/** Short-lived signed audio link (relative to the server address). */
@Serializable data class MevlidStreamDto(val url: String, val expiresAt: Long = 0)

