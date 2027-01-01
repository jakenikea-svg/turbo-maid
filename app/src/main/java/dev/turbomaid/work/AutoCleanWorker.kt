package dev.turbomaid.work

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.StatFs
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.automation.ThresholdEvaluator
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.platform.hasAllFilesAccess
import dev.turbomaid.platform.primaryRootPath
import dev.turbomaid.platform.storageRoots
import kotlinx.coroutines.flow.first

/**
 * Background auto-clean: checks free space against the user threshold, and if
 * storage is low (and the minimum interval elapsed) runs the junk scan+delete,
 * records files removed through secure directory handles, and posts a notification.
 * Unsupported providers or changed paths fail closed without path-based fallback.
 */
class AutoCleanWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TurboMaidApp).container
        val prefs = container.autoPrefsStore.prefs.first()
        if (!prefs.enabled) return Result.success()
        if (!hasAllFilesAccess(applicationContext)) return Result.success()

        val roots = storageRoots(applicationContext)
        val statPath = primaryRootPath() ?: return Result.success()
        val stat = runCatching { StatFs(statPath) }.getOrElse { return Result.success() }
        val now = System.currentTimeMillis()
        val shouldRun = ThresholdEvaluator.shouldTrigger(
            totalBytes = stat.totalBytes,
            freeBytes = stat.availableBytes,
            thresholdPercent = prefs.thresholdPercent,
            lastRunAtMs = prefs.lastRunAtMs,
            nowMs = now,
        )
        if (!shouldRun) return Result.success()

        val items = container.junkScanner.scan(roots)
        val freed = container.junkScanner.delete(items, roots)
        if (freed > 0L) {
            container.statsStore.recordClean(freed)
            notifyFreed(freed)
        }
        container.autoPrefsStore.markRan(now)
        return Result.success()
    }

    private fun notifyFreed(bytes: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = Notification.Builder(applicationContext, TurboMaidApp.CHANNEL_AUTO_CLEAN)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("TurboMaid auto clean")
            .setContentText("Freed ${SizeFormatter.format(bytes)} of junk")
            .build()
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
            as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val NOTIFICATION_ID = 1001
    }
}
