package com.qiblio.app.domain.daily

import java.time.LocalDate

/**
 * Deterministic "item of the day" selection.
 *
 * The index is an affine permutation of the epoch day: index = (a * day + b) mod n with
 * gcd(a, n) = 1, so the same date always gives the same item (also after restarting the app)
 * and no item repeats until the whole pool has been shown.
 */
object DailySelector {

    fun indexFor(date: LocalDate, poolSize: Int, salt: Int = 0): Int {
        require(poolSize > 0) { "poolSize must be positive" }
        if (poolSize == 1) return 0
        val a = coprimeMultiplier(poolSize)
        val b = Math.floorMod(salt.toLong() * 7919L + 104729L, poolSize.toLong())
        val day = date.toEpochDay()
        return Math.floorMod(a * day + b, poolSize.toLong()).toInt()
    }

    fun <T> pick(date: LocalDate, pool: List<T>, salt: Int = 0): T? =
        if (pool.isEmpty()) null else pool[indexFor(date, pool.size, salt)]

    private fun coprimeMultiplier(n: Int): Long {
        val candidates = longArrayOf(37, 41, 43, 47, 53, 59, 61, 67, 71, 73, 79, 83, 89, 97, 101, 103, 107, 109, 113)
        for (c in candidates) if (gcd(c, n.toLong()) == 1L && c % n != 1L) return c
        var c = 2L
        while (gcd(c, n.toLong()) != 1L) c++
        return c
    }

    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
}
