package com.qiblio.app.domain.places

import java.io.InterruptedIOException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import kotlin.math.max

/** Why a mosque search did not return fresh results (each case has its own message in the app). */
enum class MosqueError { OFFLINE, TIMEOUT, SERVER }

/**
 * Timing and fallback rules of the nearby-mosque search. The public Overpass servers sometimes accept
 * a connection and then stall; with the app's download client (90 s read / 180 s call timeout) and
 * three mirrors tried in turn this looked like endless loading. These limits keep the worst case
 * under [TOTAL_DEADLINE_MS], after which the user gets a clear message and a retry button.
 */
object MosqueFetchPolicy {
    const val CONNECT_TIMEOUT_S = 8L
    const val READ_TIMEOUT_S = 20L
    const val CALL_TIMEOUT_S = 25L

    /** Server-side limit sent in the Overpass query, a little below the client read timeout. */
    const val SERVER_TIMEOUT_S = 18

    /** Whole search across all mirrors. */
    const val TOTAL_DEADLINE_MS = 45_000L

    /** Polite gap between two searches; the app waits instead of failing. */
    const val MIN_INTERVAL_MS = 5_000L

    /** Results younger than this are reused without a request. */
    const val FRESH_MS = 30 * 60_000L

    /** When every server fails, real results up to this old are shown, with their date. */
    const val STALE_MAX_MS = 7 * 24 * 3_600_000L

    fun waitBeforeRequest(nowMs: Long, lastRequestAtMs: Long): Long =
        if (lastRequestAtMs <= 0L) 0L else max(0L, MIN_INTERVAL_MS - (nowMs - lastRequestAtMs))

    fun isFresh(fetchedAtMs: Long, nowMs: Long): Boolean = nowMs - fetchedAtMs in 0 until FRESH_MS

    fun isUsableStale(fetchedAtMs: Long, nowMs: Long): Boolean = nowMs - fetchedAtMs in 0 until STALE_MAX_MS

    /** Same area (about 100 m) and radius share a cache entry. */
    fun cacheKey(latitude: Double, longitude: Double, radiusMeters: Int): String =
        String.format(Locale.ROOT, "%.3f_%.3f_%d", latitude, longitude, radiusMeters)

    /**
     * Maps a failure to a message. [networkAvailable] comes from the system connectivity state; DNS
     * failures also mean "offline" in practice.
     */
    fun classify(error: Throwable?, networkAvailable: Boolean): MosqueError = when {
        !networkAvailable -> MosqueError.OFFLINE
        error is UnknownHostException || error is NoRouteToHostException -> MosqueError.OFFLINE
        error is SocketTimeoutException -> MosqueError.TIMEOUT
        error is InterruptedIOException && error.message?.contains("timeout", ignoreCase = true) == true -> MosqueError.TIMEOUT
        error is DeadlineExceeded -> MosqueError.TIMEOUT
        else -> MosqueError.SERVER
    }

    /** Raised when the whole search ran past [TOTAL_DEADLINE_MS]. */
    class DeadlineExceeded : RuntimeException("deadline")
}
