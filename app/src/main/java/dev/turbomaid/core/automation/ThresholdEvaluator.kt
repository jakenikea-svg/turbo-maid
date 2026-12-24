package dev.turbomaid.core.automation

/**
 * Decides when the background auto-clean job should actually run.
 * Both conditions must hold: storage is low AND enough time passed since the
 * last run (WorkManager's periodic floor is 15 minutes).
 */
object ThresholdEvaluator {

    const val MIN_INTERVAL_MS: Long = 15L * 60L * 1000L

    fun shouldTrigger(
        totalBytes: Long,
        freeBytes: Long,
        thresholdPercent: Int,
        lastRunAtMs: Long,
        nowMs: Long,
        minIntervalMs: Long = MIN_INTERVAL_MS,
    ): Boolean {
        if (totalBytes <= 0L) return false
        val elapsed = nowMs - lastRunAtMs
        if (elapsed < minIntervalMs) return false
        val freePercent = (freeBytes * 100.0 / totalBytes).toInt()
        return freePercent < thresholdPercent
    }
}
