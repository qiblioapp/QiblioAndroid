package com.qiblio.app.data.platform

import com.qiblio.app.domain.prayer.Prayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/** The five obligatory prayers (plus vitr) that can be tracked as missed (kaza). */
val KAZA_PRAYERS: List<String> = listOf(Prayer.FAJR.name, Prayer.DHUHR.name, Prayer.ASR.name, Prayer.MAGHRIB.name, Prayer.ISHA.name, "WITR")

enum class GoalType { QURAN_PAGES, DHIKR, DUA, SALAWAT, NAFILE, CUSTOM }

data class KazaItem(val prayer: String, val owed: Int, val done: Int) {
    val remaining: Int get() = (owed - done).coerceAtLeast(0)
}

data class HatimProgress(val hatim: HatimEntity, val pagesToday: Int) {
    val percent: Float get() = ((hatim.currentPage - 1).coerceAtLeast(0) / TOTAL_PAGES.toFloat()).coerceIn(0f, 1f)
    val juz: Int get() = ((hatim.currentPage - 1) / 20 + 1).coerceIn(1, 30)
    val remainingPages: Int get() = (TOTAL_PAGES - hatim.currentPage + 1).coerceAtLeast(0)

    /** Estimated completion date from the daily goal (null when completed or no goal). */
    fun estimatedFinish(today: LocalDate): LocalDate? {
        if (hatim.completedDate != null || hatim.dailyPages <= 0) return null
        return today.plusDays(ceil(remainingPages / hatim.dailyPages.toDouble()).toLong())
    }

    companion object {
        /** Pages of the standard 604-page Medina mushaf. */
        const val TOTAL_PAGES = 604
    }
}

@Singleton
class PersonalRepository @Inject constructor(
    private val tasbihDao: TasbihDao,
    private val kazaDao: KazaDao,
    private val hatimDao: HatimDao,
    private val goalDao: GoalDao,
) {
    private fun today() = LocalDate.now().toString()

    // ------------------------------------------------------------------ tesbih
    suspend fun recordDhikr(presetId: String, label: String, delta: Int) {
        if (delta > 0) tasbihDao.add(today(), presetId, label, delta)
    }

    fun tasbihSince(days: Long): Flow<List<TasbihLogEntity>> = tasbihDao.observeSince(LocalDate.now().minusDays(days - 1).toString())

    val customDhikr: Flow<List<CustomDhikrEntity>> = tasbihDao.observeCustom()

    suspend fun addCustomDhikr(text: String, arabic: String?, target: Int) {
        tasbihDao.upsertCustom(CustomDhikrEntity(text = text.trim().take(120), arabic = arabic?.trim()?.ifEmpty { null }?.take(200),
            target = target.coerceIn(0, 100_000), createdAt = System.currentTimeMillis()))
    }

    suspend fun deleteCustomDhikr(id: Long) = tasbihDao.deleteCustom(id)

    // ------------------------------------------------------------------ kaza
    val kaza: Flow<List<KazaItem>> = kazaDao.observe().map { rows ->
        val byPrayer = rows.associateBy { it.prayer }
        KAZA_PRAYERS.map { p -> byPrayer[p]?.let { KazaItem(p, it.owed, it.done) } ?: KazaItem(p, 0, 0) }
    }

    fun kazaLogSince(days: Long): Flow<List<KazaLogEntity>> = kazaDao.observeLogSince(LocalDate.now().minusDays(days - 1).toString())

    suspend fun setKazaOwed(prayer: String, owed: Int) {
        val current = kazaDao.all().firstOrNull { it.prayer == prayer }
        kazaDao.upsert(KazaEntity(prayer, owed.coerceIn(0, 200_000), current?.done ?: 0, System.currentTimeMillis()))
    }

    /** Marks one (or undoes one, with delta = -1) made-up prayer. */
    suspend fun markKaza(prayer: String, delta: Int) {
        val current = kazaDao.all().firstOrNull { it.prayer == prayer } ?: KazaEntity(prayer, 0, 0, 0)
        val done = (current.done + delta).coerceIn(0, maxOf(current.owed, 0))
        if (done == current.done) return
        kazaDao.upsert(current.copy(done = done, updatedAt = System.currentTimeMillis()))
        kazaDao.log(KazaLogEntity(date = today(), prayer = prayer, delta = done - current.done))
    }

    // ------------------------------------------------------------------ hatim
    val hatims: Flow<List<HatimProgress>> = combine(hatimDao.observe(), hatimDao.observeLogSince(today())) { list, logs ->
        list.map { h -> HatimProgress(h, logs.filter { it.hatimId == h.id }.sumOf { it.pages }) }
    }

    suspend fun startHatim(title: String, dailyPages: Int, targetDate: LocalDate?) {
        hatimDao.upsert(HatimEntity(title = title.trim().ifEmpty { "Hatim" }.take(60), startDate = today(),
            targetDate = targetDate?.toString(), dailyPages = dailyPages.coerceIn(0, 604), currentPage = 1, completedDate = null))
    }

    /** Records reading up to [page] (the next page to read becomes page + 1). */
    suspend fun readUntil(hatimId: Long, page: Int) {
        val h = hatimDao.byId(hatimId) ?: return
        val target = page.coerceIn(1, HatimProgress.TOTAL_PAGES) + 1
        val pages = target - h.currentPage
        if (pages <= 0) return
        val completed = target > HatimProgress.TOTAL_PAGES
        hatimDao.upsert(h.copy(currentPage = target.coerceAtMost(HatimProgress.TOTAL_PAGES + 1),
            completedDate = if (completed) today() else h.completedDate))
        hatimDao.log(HatimLogEntity(hatimId = hatimId, date = today(), pages = pages))
    }

    suspend fun deleteHatim(id: Long) = hatimDao.delete(id)

    // ------------------------------------------------------------------ daily goals
    val goals: Flow<List<GoalEntity>> = goalDao.observeActive()

    fun goalLogsSince(days: Long): Flow<List<GoalLogEntity>> = goalDao.observeLogSince(LocalDate.now().minusDays(days - 1).toString())

    suspend fun addGoal(type: GoalType, title: String, dailyTarget: Int) {
        goalDao.upsert(GoalEntity(type = type.name, title = title.trim().take(60), dailyTarget = dailyTarget.coerceIn(1, 100_000),
            active = true, createdAt = System.currentTimeMillis()))
    }

    suspend fun setGoalProgress(goalId: Long, value: Int) = goalDao.upsertLog(GoalLogEntity(goalId, today(), value.coerceIn(0, 1_000_000)))

    suspend fun archiveGoal(id: Long) = goalDao.archive(id)
}
