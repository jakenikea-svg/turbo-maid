package dev.turbomaid.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.turbomaid.core.automation.ThresholdEvaluator
import java.util.concurrent.TimeUnit

/** Enqueues or cancels the periodic auto-clean WorkManager job. */
class AutomationScheduler(private val context: Context) {

    fun schedule() {
        val request = PeriodicWorkRequestBuilder<AutoCleanWorker>(
            ThresholdEvaluator.MIN_INTERVAL_MS,
            TimeUnit.MILLISECONDS,
        ).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    companion object {
        const val WORK_NAME = "turbomaid_auto_clean"
    }
}
