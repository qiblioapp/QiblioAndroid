package com.qiblio.app.data.platform

import kotlinx.serialization.Serializable

/** Portable copy of the user's personal records, used for file backups and account synchronisation. */
@Serializable
data class BackupData(
    val format: String = FORMAT,
    val version: Int = 1,
    val createdAt: Long = 0,
    val tasbih: List<TasbihRow> = emptyList(),
    val customDhikr: List<CustomDhikrRow> = emptyList(),
    val kaza: List<KazaRow> = emptyList(),
    val kazaLog: List<KazaLogRow> = emptyList(),
    val hatims: List<HatimRow> = emptyList(),
    val goals: List<GoalRow> = emptyList(),
    val worship: List<WorshipRow> = emptyList(),
) {
    companion object {
        const val FORMAT = "qiblio-backup"
    }
}

@Serializable data class TasbihRow(val date: String, val presetId: String, val label: String, val count: Int)
@Serializable data class CustomDhikrRow(val text: String, val arabic: String? = null, val target: Int)
@Serializable data class KazaRow(val prayer: String, val owed: Int, val done: Int, val updatedAt: Long)
@Serializable data class KazaLogRow(val date: String, val prayer: String, val delta: Int)
@Serializable data class HatimLogRow(val date: String, val pages: Int)
@Serializable data class HatimRow(
    val title: String,
    val startDate: String,
    val targetDate: String? = null,
    val dailyPages: Int,
    val currentPage: Int,
    val completedDate: String? = null,
    val logs: List<HatimLogRow> = emptyList(),
)
@Serializable data class GoalLogRow(val date: String, val value: Int)
@Serializable data class GoalRow(
    val type: String,
    val title: String,
    val dailyTarget: Int,
    val active: Boolean,
    val createdAt: Long,
    val logs: List<GoalLogRow> = emptyList(),
)
@Serializable data class WorshipRow(val date: String, val item: String, val value: Int)

/** Merges two backups without losing records: counters take the maximum, histories are united. */
object BackupMerger {
    fun merge(a: BackupData, b: BackupData): BackupData = BackupData(
        createdAt = maxOf(a.createdAt, b.createdAt),
        tasbih = (a.tasbih + b.tasbih).groupBy { it.date to it.presetId }.map { (_, rows) -> rows.maxBy { it.count } },
        customDhikr = (a.customDhikr + b.customDhikr).distinctBy { it.text.trim().lowercase() },
        kaza = (a.kaza + b.kaza).groupBy { it.prayer }.map { (_, rows) -> rows.maxBy { it.updatedAt } },
        kazaLog = (a.kazaLog + b.kazaLog).distinct(),
        hatims = (a.hatims + b.hatims).groupBy { it.title to it.startDate }.map { (_, rows) ->
            val best = rows.maxBy { it.currentPage }
            best.copy(
                completedDate = rows.firstNotNullOfOrNull { it.completedDate },
                logs = rows.flatMap { it.logs }.distinct().sortedBy { it.date },
            )
        },
        goals = (a.goals + b.goals).groupBy { it.type to it.title }.map { (_, rows) ->
            val latest = rows.maxBy { it.createdAt }
            latest.copy(
                active = rows.any { it.active },
                logs = rows.flatMap { it.logs }.groupBy { it.date }.map { (_, l) -> l.maxBy { it.value } }.sortedBy { it.date },
            )
        },
        worship = (a.worship + b.worship).groupBy { it.date to it.item }.map { (_, rows) -> rows.maxBy { it.value } },
    )
}
