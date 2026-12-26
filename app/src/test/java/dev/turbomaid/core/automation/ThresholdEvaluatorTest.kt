package dev.turbomaid.core.automation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThresholdEvaluatorTest {

    @Test
    fun `low storage with elapsed interval triggers`() {
        val now = 2 * ThresholdEvaluator.MIN_INTERVAL_MS
        assertTrue(
            ThresholdEvaluator.shouldTrigger(
                totalBytes = 1000, freeBytes = 100, thresholdPercent = 20,
                lastRunAtMs = 0, nowMs = now,
            ),
        )
    }

    @Test
    fun `plenty of free space never triggers`() {
        val now = 2 * ThresholdEvaluator.MIN_INTERVAL_MS
        assertFalse(
            ThresholdEvaluator.shouldTrigger(
                totalBytes = 1000, freeBytes = 500, thresholdPercent = 20,
                lastRunAtMs = 0, nowMs = now,
            ),
        )
    }

    @Test
    fun `interval that has not elapsed blocks the trigger`() {
        val halfway = ThresholdEvaluator.MIN_INTERVAL_MS / 2
        assertFalse(
            ThresholdEvaluator.shouldTrigger(
                totalBytes = 1000, freeBytes = 100, thresholdPercent = 20,
                lastRunAtMs = 0, nowMs = halfway,
            ),
        )
    }

    @Test
    fun `exact minimum interval counts as elapsed`() {
        val now = ThresholdEvaluator.MIN_INTERVAL_MS
        assertTrue(
            ThresholdEvaluator.shouldTrigger(
                totalBytes = 1000, freeBytes = 100, thresholdPercent = 20,
                lastRunAtMs = 0, nowMs = now,
            ),
        )
    }

    @Test
    fun `free percent equal to threshold does not trigger`() {
        val now = 2 * ThresholdEvaluator.MIN_INTERVAL_MS
        assertFalse(
            ThresholdEvaluator.shouldTrigger(
                totalBytes = 1000, freeBytes = 200, thresholdPercent = 20,
                lastRunAtMs = 0, nowMs = now,
            ),
        )
    }

    @Test
    fun `invalid total size never triggers`() {
        assertFalse(
            ThresholdEvaluator.shouldTrigger(
                totalBytes = 0, freeBytes = 0, thresholdPercent = 20,
                lastRunAtMs = 0, nowMs = 2 * ThresholdEvaluator.MIN_INTERVAL_MS,
            ),
        )
    }

    @Test
    fun `custom interval overrides the default`() {
        val result = ThresholdEvaluator.shouldTrigger(
            totalBytes = 1000, freeBytes = 100, thresholdPercent = 20,
            lastRunAtMs = 5000, nowMs = 6000, minIntervalMs = 1000,
        )
        assertTrue(result)
    }
}
