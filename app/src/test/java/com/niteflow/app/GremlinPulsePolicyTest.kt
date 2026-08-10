package com.niteflow.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GremlinPulsePolicyTest {
    private val now = Instant.parse("2026-08-08T12:00:00Z")

    @Test
    fun livePulseRemainsLiveAtFreshnessBoundary() {
        val result = gremlinPulseFreshness("live", "2026-08-08T11:45:00Z", offline = false, now = now)

        assertFalse(result.downgradeLive)
        assertFalse(result.expired)
    }

    @Test
    fun cachedLivePulseIsDowngraded() {
        val result = gremlinPulseFreshness("live", "2026-08-08T11:59:00Z", offline = true, now = now)

        assertTrue(result.downgradeLive)
        assertFalse(result.expired)
    }

    @Test
    fun oldOrInvalidPulseExpires() {
        assertTrue(gremlinPulseFreshness("estimated", "2026-08-08T05:59:00Z", offline = false, now = now).expired)
        assertTrue(gremlinPulseFreshness("live", "invalid", offline = false, now = now).expired)
    }
}
