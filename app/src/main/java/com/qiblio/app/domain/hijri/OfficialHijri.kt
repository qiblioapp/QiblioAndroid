package com.qiblio.app.domain.hijri

import java.time.LocalDate

/** An officially announced first day of a Hijri month (e.g. by Diyanet for Türkiye). */
data class HijriMonthStart(val region: String, val year: Int, val month: Int, val start: LocalDate, val source: String)

/**
 * Applies official month starts on top of a calculated calendar (Umm al-Qura).
 * For dates inside an overridden month the day number is counted from the official start;
 * month boundaries that are not overridden come from the base engine.
 */
class OverrideHijriEngine(private val base: HijriEngine, starts: Collection<HijriMonthStart>) : HijriEngine {
    private val table: Map<Pair<Int, Int>, LocalDate> = starts.associate { (it.year to it.month) to it.start }

    override fun toHijri(date: LocalDate): HijriDate {
        if (table.isEmpty()) return base.toHijri(date)
        val b = base.toHijri(date)
        val current = b.year to b.month
        val candidates = listOf(next(current), current, previous(current))
        for (month in candidates) {
            val start = startOf(month, date) ?: continue
            if (date.isBefore(start)) continue
            val nextStart = startOf(next(month), date)
            if (nextStart == null || date.isBefore(nextStart)) {
                val day = (date.toEpochDay() - start.toEpochDay()).toInt() + 1
                if (day in 1..30) return HijriDate(month.first, month.second, day)
            }
        }
        return b
    }

    private fun startOf(month: Pair<Int, Int>, near: LocalDate): LocalDate? = table[month] ?: baseStart(month, near)

    /** First day of [month] according to the base engine, searched around [near]. */
    private fun baseStart(month: Pair<Int, Int>, near: LocalDate): LocalDate? {
        for (offset in -62L..62L) {
            val d = near.plusDays(offset)
            val h = base.toHijri(d)
            if (h.year == month.first && h.month == month.second) return d.minusDays((h.day - 1).toLong())
        }
        return null
    }

    private fun next(m: Pair<Int, Int>) = if (m.second == 12) (m.first + 1) to 1 else m.first to (m.second + 1)
    private fun previous(m: Pair<Int, Int>) = if (m.second == 1) (m.first - 1) to 12 else m.first to (m.second - 1)
}

/** Built-in Diyanet İşleri Başkanlığı month starts (Türkiye). Server corrections are merged on top. */
object OfficialHijriCalendars {
    private const val DIYANET_2026 = "Diyanet İşleri Başkanlığı 2026 dini günler takvimi"
    private const val DIYANET_2027 = "Diyanet İşleri Başkanlığı 2027 dini günler takvimi"

    val builtIn: List<HijriMonthStart> = listOf(
        HijriMonthStart("TR", 1447, 9, LocalDate.of(2026, 2, 19), DIYANET_2026),
        HijriMonthStart("TR", 1447, 10, LocalDate.of(2026, 3, 20), DIYANET_2026),
        HijriMonthStart("TR", 1448, 7, LocalDate.of(2026, 12, 10), DIYANET_2026),
        HijriMonthStart("TR", 1448, 8, LocalDate.of(2027, 1, 9), DIYANET_2027),
        HijriMonthStart("TR", 1448, 9, LocalDate.of(2027, 2, 8), DIYANET_2027),
        HijriMonthStart("TR", 1448, 10, LocalDate.of(2027, 3, 9), DIYANET_2027),
        HijriMonthStart("TR", 1448, 12, LocalDate.of(2027, 5, 7), DIYANET_2027),
        HijriMonthStart("TR", 1449, 1, LocalDate.of(2027, 6, 6), DIYANET_2027),
    )

    /** Corrections for a region: server entries replace built-in ones for the same month; GLOBAL applies everywhere. */
    fun forRegion(region: String?, server: List<HijriMonthStart>): List<HijriMonthStart> {
        val code = region?.uppercase()
        val merged = LinkedHashMap<Triple<String, Int, Int>, HijriMonthStart>()
        (builtIn + server).forEach { merged[Triple(it.region.uppercase(), it.year, it.month)] = it }
        val global = merged.values.filter { it.region.equals("GLOBAL", ignoreCase = true) }
        val local = merged.values.filter { code != null && it.region.equals(code, ignoreCase = true) }
        val byMonth = LinkedHashMap<Pair<Int, Int>, HijriMonthStart>()
        global.forEach { byMonth[it.year to it.month] = it }
        local.forEach { byMonth[it.year to it.month] = it }
        return byMonth.values.toList()
    }
}
