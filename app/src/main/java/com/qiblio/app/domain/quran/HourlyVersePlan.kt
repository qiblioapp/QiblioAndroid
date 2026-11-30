package com.qiblio.app.domain.quran

import java.util.Random

/**
 * Which verse of a pool belongs to a local hour. Each cycle of `poolSize` hours uses its own shuffled
 * order, so no verse comes back before every verse in the pool has been shown once, and the last verse
 * of one cycle is never the first of the next. The plan is deterministic: the home screen, the widget
 * and the lock-screen notification show the same verse in the same hour, and the history of the past
 * hours can be listed without storing anything.
 */
object HourlyVersePlan {
    private const val SEED = 0x51B1_1D0L

    fun indexFor(hourIndex: Long, poolSize: Int): Int {
        require(poolSize > 0) { "empty pool" }
        if (poolSize == 1) return 0
        val cycle = Math.floorDiv(hourIndex, poolSize.toLong())
        val position = Math.floorMod(hourIndex, poolSize.toLong()).toInt()
        return orderOf(cycle, poolSize)[position]
    }

    internal fun orderOf(cycle: Long, poolSize: Int): IntArray {
        val order = shuffled(cycle, poolSize)
        if (poolSize >= 3) {
            // the previous cycle's last element is never touched by its own boundary fix (positions 0 and 1)
            val previousLast = shuffled(cycle - 1, poolSize).last()
            if (order[0] == previousLast) {
                order[0] = order[1].also { order[1] = order[0] }
            }
        }
        return order
    }

    private fun shuffled(cycle: Long, poolSize: Int): IntArray {
        val order = IntArray(poolSize) { it }
        val random = Random(SEED xor (cycle * -0x61c8864680b583ebL))
        for (i in poolSize - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            order[i] = order[j].also { order[j] = order[i] }
        }
        return order
    }
}
