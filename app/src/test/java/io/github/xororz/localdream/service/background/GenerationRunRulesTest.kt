package io.github.xororz.localdream.service.background

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationRunRulesTest {
    @Test
    fun classifyFailurePrioritizesCompletedThenCancelledThenError() {
        assertEquals(
            GenerationFailureAction.IGNORE_POST_COMPLETION,
            GenerationRunRules.classifyFailure(completed = true, cancelRequested = false),
        )
        assertEquals(
            GenerationFailureAction.IGNORE_POST_COMPLETION,
            GenerationRunRules.classifyFailure(completed = true, cancelRequested = true),
        )
        assertEquals(
            GenerationFailureAction.RESET_TO_IDLE,
            GenerationRunRules.classifyFailure(completed = false, cancelRequested = true),
        )
        assertEquals(
            GenerationFailureAction.REPORT_ERROR,
            GenerationRunRules.classifyFailure(completed = false, cancelRequested = false),
        )
    }

    @Test
    fun errorMessageKeepsNonEmptyMessageAndFallsBackOnlyOnNull() {
        assertEquals("fallback", GenerationRunRules.errorMessage(null, "fallback"))
        assertEquals("socket closed", GenerationRunRules.errorMessage("socket closed", "fallback"))
        assertEquals("", GenerationRunRules.errorMessage("", "fallback"))
    }

    @Test
    fun notificationPercentTruncatesLikeLegacyCast() {
        assertEquals(0, GenerationRunRules.notificationPercent(0f))
        assertEquals(50, GenerationRunRules.notificationPercent(0.5f))
        assertEquals(99, GenerationRunRules.notificationPercent(0.999f))
        assertEquals(100, GenerationRunRules.notificationPercent(1f))
        assertEquals(200, GenerationRunRules.notificationPercent(2f))
        assertEquals(-50, GenerationRunRules.notificationPercent(-0.5f))
    }

    @Test
    fun progressThrottleMatchesLegacyFiveHundredMillisecondWindow() {
        var now = 0L
        val throttle = ProgressNotificationThrottle(clock = { now })
        assertFalse(throttle.allow())
        now = 499L
        assertFalse(throttle.allow())
        now = 500L
        assertTrue(throttle.allow())
        now = 750L
        assertFalse(throttle.allow())
        now = 999L
        assertFalse(throttle.allow())
        now = 1000L
        assertTrue(throttle.allow())
        now = 1600L
        assertTrue(throttle.allow())
    }

    @Test
    fun progressThrottleSupportsCustomIntervalAndSeparateInstances() {
        var now = 10_000L
        val slow = ProgressNotificationThrottle(minIntervalMs = 1_000L, clock = { now })
        assertTrue(slow.allow())
        now = 10_500L
        assertFalse(slow.allow())
        now = 11_000L
        assertTrue(slow.allow())

        val other = ProgressNotificationThrottle(clock = { now })
        assertTrue(other.allow())
    }
}
