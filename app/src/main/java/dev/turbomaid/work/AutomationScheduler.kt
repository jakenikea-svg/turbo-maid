package dev.turbomaid.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Enqueues / cancels the periodic auto-clean job. The WorkManager floor for
 * periodic work is 15 minutes, which matches [dev.turbomaid.core.automation.ThresholdEvaluator.MIN_INTERVAL_MS].
 */
object AutomationScheduler {

    const val WORK_NAME = "turbomaid_auto_clean"
    const val INTERVAL_MINUTES = 15L

    fun schedule(context: Context, intervalMinutes: Long = INTERVAL_MINUTES) {
        val request = PeriodicWorkRequestBuilder<AutoCleanWorker>(intervalMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
