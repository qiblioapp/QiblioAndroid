package com.qiblio.app

import com.qiblio.app.domain.places.MosqueError
import com.qiblio.app.domain.places.MosqueFetchPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class MosqueFetchPolicyTest {

    @Test
    fun worstCaseIsBoundedAndClientWaitsLongerThanServer() {
        // the Overpass server gives up before the client does, so a busy server answers with an error
        assertTrue(MosqueFetchPolicy.SERVER_TIMEOUT_S < MosqueFetchPolicy.READ_TIMEOUT_S)
        assertTrue(MosqueFetchPolicy.READ_TIMEOUT_S <= MosqueFetchPolicy.CALL_TIMEOUT_S)
        // the whole search (all mirrors) ends within a minute
        assertTrue(MosqueFetchPolicy.TOTAL_DEADLINE_MS <= 60_000L)
    }

    @Test
    fun secondSearchWaitsInsteadOfFailing() {
        assertEquals(0L, MosqueFetchPolicy.waitBeforeRequest(10_000L, 0L))
        assertEquals(3_000L, MosqueFetchPolicy.waitBeforeRequest(12_000L, 10_000L))
        assertEquals(0L, MosqueFetchPolicy.waitBeforeRequest(20_000L, 10_000L))
    }

    @Test
    fun freshAndStaleWindows() {
        val now = 100L * 24 * 3_600_000L
        assertTrue(MosqueFetchPolicy.isFresh(now - 60_000L, now))
        assertFalse(MosqueFetchPolicy.isFresh(now - 31 * 60_000L, now))
        assertTrue(MosqueFetchPolicy.isUsableStale(now - 6 * 24 * 3_600_000L, now))
        assertFalse(MosqueFetchPolicy.isUsableStale(now - 8 * 24 * 3_600_000L, now))
        assertFalse(MosqueFetchPolicy.isUsableStale(now + 60_000L, now)) // clock moved back: do not trust
    }

    @Test
    fun errorsAreClassifiedForClearMessages() {
        assertEquals(MosqueError.OFFLINE, MosqueFetchPolicy.classify(IOException("x"), networkAvailable = false))
        assertEquals(MosqueError.OFFLINE, MosqueFetchPolicy.classify(UnknownHostException("overpass-api.de"), true))
        assertEquals(MosqueError.TIMEOUT, MosqueFetchPolicy.classify(SocketTimeoutException("timeout"), true))
        assertEquals(MosqueError.TIMEOUT, MosqueFetchPolicy.classify(InterruptedIOException("timeout"), true))
        assertEquals(MosqueError.TIMEOUT, MosqueFetchPolicy.classify(MosqueFetchPolicy.DeadlineExceeded(), true))
        assertEquals(MosqueError.SERVER, MosqueFetchPolicy.classify(ConnectException("refused"), true))
        assertEquals(MosqueError.SERVER, MosqueFetchPolicy.classify(IllegalStateException("http_429"), true))
    }

    @Test
    fun cacheKeyGroupsNearbyPoints() {
        assertEquals(MosqueFetchPolicy.cacheKey(41.00821, 28.97841, 3000), MosqueFetchPolicy.cacheKey(41.00824, 28.97839, 3000))
        assertTrue(MosqueFetchPolicy.cacheKey(41.0082, 28.9784, 3000) != MosqueFetchPolicy.cacheKey(41.0082, 28.9784, 5000))
    }
}
