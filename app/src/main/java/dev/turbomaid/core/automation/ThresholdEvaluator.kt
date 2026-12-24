package dev.turbomaid.core.automation

/**
 * Evaluates the auto-clean trigger: storage must be low AND the configured
 * minimum interval since the previous run must have elapsed.
 */
object ThresholdEvaluator {

    const val MIN_INTERVAL_MS: Long = 15L * 60_000L // WorkManager floor is 15 minutes

    fun freePercent(freeBytes: Long, totalBytes: Long): Int {
        if (totalBytes <= 0) return 0
        return ((freeBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
    }

    fun shouldTrigger(
        freePercent: Int,
        thresholdPercent: Int,
        lastRunAt: Long?,
        now: Long,
        minIntervalMs: Long = MIN_INTERVAL_MS,
    ): Boolean {
        val storageLow = freePercent <= thresholdPercent
        val intervalElapsed = lastRunAt == null || now - lastRunAt >= minIntervalMs
        return storageLow && intervalElapsed
    }
}
