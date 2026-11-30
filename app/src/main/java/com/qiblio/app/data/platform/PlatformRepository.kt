package com.qiblio.app.data.platform

import android.content.Context
import android.os.Build
import androidx.room.withTransaction
import com.qiblio.app.BuildConfig
import com.qiblio.app.R
import com.qiblio.app.core.LocaleHelper
import com.qiblio.app.data.local.SettingsRepository
import com.qiblio.app.data.local.db.WorshipDao
import com.qiblio.app.data.local.db.WorshipLogEntity
import com.qiblio.app.domain.hijri.HijriMonthStart
import com.qiblio.app.domain.model.WorshipItem
import com.qiblio.app.domain.prayer.PrayerRule
import com.qiblio.app.notifications.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

class PlatformException(val code: String) : Exception(code)

/** Parsed server rules needed synchronously by the prayer/Hijri calculations (also from alarm receivers). */
@Singleton
class RemoteRules @Inject constructor(private val prefs: PlatformPrefs) {
    @Volatile private var hijri: List<HijriMonthStart>? = null
    @Volatile private var prayer: List<PrayerRule>? = null

    fun hijriCorrections(): List<HijriMonthStart> = hijri ?: load().let { hijri.orEmpty() }
    fun prayerRules(): List<PrayerRule> = prayer ?: load().let { prayer.orEmpty() }

    fun observe(scope: CoroutineScope) = scope.launch {
        prefs.state.map { it.configJson }.distinctUntilChanged().collect { update(it) }
    }

    private fun load() {
        update(runBlocking { prefs.current().configJson })
    }

    private fun update(json: String?) {
        val config = json?.let { runCatching { PlatformClient.platformJson.decodeFromString(ConfigDto.serializer(), it) }.getOrNull() }
        hijri = config?.hijriCorrections.orEmpty().mapNotNull { c ->
            runCatching { HijriMonthStart(c.region, c.year, c.month, LocalDate.parse(c.start), c.source) }.getOrNull()
        }
        prayer = config?.prayerRules.orEmpty().map { PrayerRule(it.country, it.city, it.method, it.asr, it.offsets, it.note) }
    }
}

@Singleton
class PlatformRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: PlatformClient,
    private val prefs: PlatformPrefs,
    private val tokens: SecureTokenStore,
    private val db: PlatformDatabase,
    private val cms: CmsDao,
    private val tasbihDao: TasbihDao,
    private val kazaDao: KazaDao,
    private val hatimDao: HatimDao,
    private val goalDao: GoalDao,
    private val worshipDao: WorshipDao,
    private val settings: SettingsRepository,
) {
    private val json = PlatformClient.platformJson
    private val syncMutex = Mutex()

    val isConfigured: Boolean get() = client.isConfigured

    val config: Flow<ConfigDto?> = prefs.state.map { it.configJson }.distinctUntilChanged().map { raw -> decodeConfig(raw) }

    private fun decodeConfig(raw: String?): ConfigDto? =
        raw?.let { runCatching { json.decodeFromString(ConfigDto.serializer(), it) }.getOrNull() }

    /** The last configuration downloaded from the server (null before the first successful download). */
    suspend fun currentConfig(): ConfigDto? = decodeConfig(prefs.current().configJson)

    val entitlement: Flow<EntitlementDto?> = prefs.state.map { it.entitlementJson }.distinctUntilChanged().map { raw ->
        raw?.let { runCatching { json.decodeFromString(EntitlementDto.serializer(), it) }.getOrNull() }
    }

    private fun api(): PlatformApi = client.api ?: throw PlatformException("server_not_configured")

    private suspend fun auth(): String = "Bearer " + (tokens.load() ?: throw PlatformException("not_logged_in"))

    private suspend fun <T> call(block: suspend () -> T): Result<T> = runCatching { block() }.recoverCatching { e ->
        if (e is PlatformException) throw e
        throw PlatformException(PlatformClient.errorCode(e) ?: if (e is java.io.IOException) "network" else "unknown")
    }

    // ------------------------------------------------------------------ periodic refresh
    @Volatile private var announcementsCheckedAt = 0L
    @Volatile private var entitlementCheckedAt = 0L

    /**
     * Called at app start and whenever the app comes to the foreground. Each part is throttled so that
     * opening the app often does not cause repeated downloads: settings, content and announcements at
     * most once an hour, the subscription state at most every six hours.
     */
    suspend fun refreshAll(force: Boolean = false) {
        if (!isConfigured) return
        val state = prefs.current()
        val now = System.currentTimeMillis()
        if (force || now - state.configFetchedAt > ONE_HOUR) refreshConfig()
        if (force || now - state.contentFetchedAt > ONE_HOUR) syncContent()
        if (currentConfig().featureOn(Features.ANNOUNCEMENTS) && (force || now - announcementsCheckedAt > ONE_HOUR)) {
            if (refreshAnnouncements().isSuccess) announcementsCheckedAt = now
        }
        if (tokens.load() != null && (force || now - entitlementCheckedAt > SIX_HOURS)) {
            if (refreshEntitlement().isSuccess) entitlementCheckedAt = now
        }
        reportDailyStatsIfDue()
    }

    suspend fun refreshConfig(): Result<ConfigDto> = call {
        val config = api().config()
        prefs.saveConfig(json.encodeToString(ConfigDto.serializer(), config), System.currentTimeMillis())
        config
    }

    suspend fun syncContent(): Result<Int> = call {
        var since = prefs.current().contentSince
        var total = 0
        repeat(10) {
            val page = api().content(since)
            cms.upsert(page.items.map { it.toEntity() })
            if (page.removed.isNotEmpty()) cms.delete(page.removed)
            total += page.items.size
            since = maxOf(since, page.nextSince)
            if (page.complete) {
                prefs.saveContentSince(since, System.currentTimeMillis())
                return@call total
            }
        }
        prefs.saveContentSince(since, System.currentTimeMillis())
        total
    }

    private fun CmsItemDto.toEntity() = CmsItemEntity(
        id = id, type = type, lang = lang, groupKey = group, title = title, category = category,
        dataJson = data.toString(), sourcesJson = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(SourceDto.serializer()), sources),
        machineTranslation = machineTranslation, version = version, publishedAt = publishedAt ?: 0L,
    )

    suspend fun refreshAnnouncements(): Result<Unit> = call {
        val language = settings.current().language
        val items = api().announcements(language.tag.substringBefore('-')).items
        val existing = cms.observeAnnouncements().first().associateBy { it.id }
        cms.upsertAnnouncements(items.map {
            AnnouncementEntity(it.id, it.lang, it.title, it.body, it.link, it.startsAt, it.endsAt, it.notify == 1,
                seen = existing[it.id]?.seen ?: false)
        })
        if (items.isEmpty()) cms.clearAnnouncements() else cms.pruneAnnouncements(items.map { it.id })
        val due = cms.unseenNotifiable()
        if (due.isNotEmpty()) {
            val l = LocaleHelper.localizedContext(context, language)
            NotificationHelper.ensureChannels(context, language, settings.current().notifications)
            due.forEach {
                NotificationHelper.show(context, NotificationHelper.CHANNEL_REMINDERS, ANNOUNCEMENT_BASE + it.id % 1000,
                    l.getString(R.string.announcement_notification_title, it.title), it.body, highPriority = false)
            }
            cms.markSeen(due.map { it.id })
        }
    }

    suspend fun markAnnouncementsSeen(ids: List<Int>) = cms.markSeen(ids)

    // ------------------------------------------------------------------ account
    suspend fun register(email: String, password: String): Result<Unit> = call {
        val r = api().register(AuthRequest(email.trim(), password, device = deviceLabel()))
        tokens.save(r.token)
        prefs.setAccount(r.user.email)
    }

    suspend fun login(email: String, password: String): Result<Unit> = call {
        val r = api().login(AuthRequest(email.trim(), password, device = deviceLabel()))
        tokens.save(r.token)
        prefs.setAccount(r.user.email)
        refreshEntitlement()
    }

    suspend fun logout(): Result<Unit> = call {
        runCatching { api().logout(auth()) }
        tokens.save(null)
        prefs.setAccount(null)
    }

    suspend fun deleteAccount(password: String): Result<Unit> = call {
        api().deleteAccount(auth(), PasswordRequest(password))
        tokens.save(null)
        prefs.setAccount(null)
    }

    suspend fun me(): Result<MeDto> = call { api().me(auth()) }

    suspend fun refreshEntitlement(): Result<EntitlementDto> = call {
        val me = api().me(auth())
        prefs.saveEntitlement(json.encodeToString(EntitlementDto.serializer(), me.entitlement))
        me.entitlement
    }

    suspend fun verifyPurchase(productId: String, purchaseToken: String): Result<EntitlementDto> = call {
        val r = api().verify(auth(), VerifyRequest(productId, purchaseToken))
        prefs.saveEntitlement(json.encodeToString(EntitlementDto.serializer(), r.entitlement))
        r.entitlement
    }

    private fun deviceLabel() = "${Build.MANUFACTURER} ${Build.MODEL}".take(80)

    // ------------------------------------------------------------------ backup & sync
    suspend fun exportBackup(): BackupData {
        val hatimLogs = hatimDao.allLogs().groupBy { it.hatimId }
        val goalLogs = goalDao.allLogs().groupBy { it.goalId }
        return BackupData(
            createdAt = System.currentTimeMillis(),
            tasbih = tasbihDao.all().map { TasbihRow(it.date, it.presetId, it.label, it.count) },
            customDhikr = tasbihDao.allCustom().map { CustomDhikrRow(it.text, it.arabic, it.target) },
            kaza = kazaDao.all().map { KazaRow(it.prayer, it.owed, it.done, it.updatedAt) },
            kazaLog = kazaDao.allLogs().map { KazaLogRow(it.date, it.prayer, it.delta) },
            hatims = hatimDao.all().map { h ->
                HatimRow(h.title, h.startDate, h.targetDate, h.dailyPages, h.currentPage, h.completedDate,
                    hatimLogs[h.id].orEmpty().map { HatimLogRow(it.date, it.pages) })
            },
            goals = goalDao.all().map { g ->
                GoalRow(g.type, g.title, g.dailyTarget, g.active, g.createdAt, goalLogs[g.id].orEmpty().map { GoalLogRow(it.date, it.value) })
            },
            worship = worshipDao.observeRange("0000-01-01", "9999-12-31").first().map { WorshipRow(it.date, it.item, it.value) },
        )
    }

    fun encodeBackup(data: BackupData): String = json.encodeToString(BackupData.serializer(), data)

    fun decodeBackup(text: String): BackupData? = runCatching { json.decodeFromString(BackupData.serializer(), text) }
        .getOrNull()?.takeIf { it.format == BackupData.FORMAT }

    /** Merges [incoming] into the local records (never deletes local data). */
    suspend fun importBackup(incoming: BackupData) {
        val merged = BackupMerger.merge(exportBackup(), incoming)
        db.withTransaction {
            tasbihDao.clearLogs(); tasbihDao.clearCustom(); kazaDao.clear(); kazaDao.clearLogs()
            hatimDao.clearLogs(); hatimDao.clear(); goalDao.clearLogs(); goalDao.clear()
            tasbihDao.upsertLogs(merged.tasbih.map { TasbihLogEntity(it.date, it.presetId, it.label, it.count) })
            merged.customDhikr.forEach { tasbihDao.upsertCustom(CustomDhikrEntity(text = it.text, arabic = it.arabic, target = it.target, createdAt = System.currentTimeMillis())) }
            kazaDao.upsertAll(merged.kaza.map { KazaEntity(it.prayer, it.owed, it.done, it.updatedAt) })
            merged.kazaLog.forEach { kazaDao.log(KazaLogEntity(date = it.date, prayer = it.prayer, delta = it.delta)) }
            merged.hatims.forEach { h ->
                val id = hatimDao.upsert(HatimEntity(title = h.title, startDate = h.startDate, targetDate = h.targetDate,
                    dailyPages = h.dailyPages, currentPage = h.currentPage, completedDate = h.completedDate))
                h.logs.forEach { hatimDao.log(HatimLogEntity(hatimId = id, date = it.date, pages = it.pages)) }
            }
            merged.goals.forEach { g ->
                val id = goalDao.upsert(GoalEntity(type = g.type, title = g.title, dailyTarget = g.dailyTarget, active = g.active, createdAt = g.createdAt))
                g.logs.forEach { goalDao.upsertLog(GoalLogEntity(id, it.date, it.value)) }
            }
        }
        merged.worship.forEach { worshipDao.upsert(WorshipLogEntity(it.date, it.item, it.value)) }
    }

    /** Download → merge → upload. Returns the new server version. */
    suspend fun syncNow(): Result<Int> = call { syncMutex.withLock { syncOnce(auth(), 0) } }

    private suspend fun syncOnce(authHeader: String, attempt: Int): Int {
        val remote = api().syncGet(authHeader)
        remote.payload?.let { p -> decodeBackup(p.toString())?.let { importBackup(it) } }
        val payload = json.parseToJsonElement(encodeBackup(exportBackup())).jsonObject
        return try {
            val ok = api().syncPut(authHeader, SyncPutDto(remote.version, payload))
            prefs.setSynced(ok.version, System.currentTimeMillis())
            ok.version
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 409 && attempt < 2) syncOnce(authHeader, attempt + 1) else throw e
        }
    }

    // ------------------------------------------------------------------ feedback, anonymous statistics, word meanings
    suspend fun sendFeedback(kind: String, message: String, contact: String?): Result<Unit> = call {
        val language = settings.current().language
        api().feedback(FeedbackRequest(kind, message.trim(), contact?.trim()?.ifEmpty { null }, BuildConfig.VERSION_NAME,
            language.tag, "Android ${Build.VERSION.SDK_INT}"))
        Unit
    }

    /** Sends yesterday's totals (counts only, no identity) once per day, only after the user opted in. */
    suspend fun reportDailyStatsIfDue() {
        val state = prefs.current()
        if (!state.statsOptIn || !isConfigured) return
        val day = LocalDate.now().minusDays(1).toString()
        if (state.lastStatsDay == day) return
        val prayers = worshipDao.observeRange(day, day).first()
            .count { it.value > 0 && it.item in PRAYER_ITEMS }
        val dhikr = tasbihDao.observeSince(day).first().filter { it.date == day }.sumOf { it.count }
        val request = DailyStatsRequest(day, prayers.coerceAtMost(5), dhikr.coerceAtMost(100_000),
            hatimDao.pagesOn(day).coerceIn(0, 604), goalDao.completedOn(day).coerceAtMost(50), kazaDao.doneOn(day).coerceAtMost(50))
        if (call { api().dailyStats(request) }.isSuccess) prefs.setLastStatsDay(day)
    }

    /** Mevlid sections; the account token is sent when signed in so the server can check the subscription. */
    suspend fun mevlid(): Result<MevlidListDto> = call {
        api().mevlid(tokens.load()?.let { "Bearer $it" })
    }

    /** Absolute, signed (time-limited) audio address of a Mevlid section. */
    suspend fun mevlidStreamUrl(id: Int): Result<String> = call {
        val stream = api().mevlidStream(id, tokens.load()?.let { "Bearer $it" })
        if (stream.url.startsWith("https://") || stream.url.startsWith("http://")) stream.url else client.baseUrl + stream.url
    }

    suspend fun words(surah: Int, ayah: Int, lang: String): Result<WordsDto> = call {
        val key = "$surah:$ayah:$lang"
        val cached = cms.words(key)
        if (cached != null && System.currentTimeMillis() - cached.fetchedAt < 30L * 86_400_000L) {
            return@call json.decodeFromString(WordsDto.serializer(), cached.json)
        }
        val fresh = api().words("$surah:$ayah", lang)
        cms.saveWords(WordCacheEntity(key, json.encodeToString(WordsDto.serializer(), fresh), System.currentTimeMillis()))
        fresh
    }

    fun parseData(item: CmsItemEntity): JsonObject = runCatching { json.parseToJsonElement(item.dataJson).jsonObject }
        .getOrDefault(JsonObject(emptyMap()))

    fun parseSources(item: CmsItemEntity): List<SourceDto> = runCatching {
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SourceDto.serializer()), item.sourcesJson)
    }.getOrDefault(emptyList())

    private companion object {
        const val ONE_HOUR = 3600_000L
        const val SIX_HOURS = 6L * ONE_HOUR
        const val ANNOUNCEMENT_BASE = 7000
        val PRAYER_ITEMS = setOf(WorshipItem.FAJR.name, WorshipItem.DHUHR.name, WorshipItem.ASR.name,
            WorshipItem.MAGHRIB.name, WorshipItem.ISHA.name)
    }
}
