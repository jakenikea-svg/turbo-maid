package dev.turbomaid.work

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.turbomaid.R
import dev.turbomaid.TurboMaidApp
import dev.turbomaid.core.automation.ThresholdEvaluator
import dev.turbomaid.core.fs.ScanEngine
import dev.turbomaid.core.fs.SizeFormatter
import dev.turbomaid.core.junk.JunkScanner
import java.io.File

/**
 * Periodic worker: checks free-space threshold, and when storage is low,
 * cleans public-storage junk and posts a notification with the result.
 */
class AutoCleanWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TurboMaidApp).container

        if (!container.autoPrefsStore.enabledNow()) return Result.success()

        val root = Environment.getExternalStorageDirectory()
        if (!root.exists()) return Result.success()

        val stat = StatFs(root.absolutePath)
        val totalBytes = stat.totalBytes
        val freeBytes = stat.availableBytes
        val freePercent = ThresholdEvaluator.freePercent(freeBytes, totalBytes)

        val triggered = ThresholdEvaluator.shouldTrigger(
            freePercent = freePercent,
            thresholdPercent = container.autoPrefsStore.thresholdNow(),
            lastRunAt = container.autoPrefsStore.lastRunAtNow().takeIf { it > 0 },
            now = System.currentTimeMillis(),
        )
        if (!triggered) return Result.success()

        val freed = runJunkClean(root)

        container.autoPrefsStore.setLastRunAt(System.currentTimeMillis())
        container.statsStore.recordClean(freed)
        if (freed > 0) notifyFreed(freed)
        return Result.success()
    }

    private suspend fun runJunkClean(root: File): Long {
        val container = (applicationContext as TurboMaidApp).container
        val filter: (File) -> Boolean = { f ->
            f.absolutePath.split('/').none { it.equals("Android", ignoreCase = true) }
        }
        val metas = ScanEngine().walk(listOf(root), filter)
        val items = JunkScanner().scan(metas)
        var freed = 0L
        for (item in items) {
            val scanner = JunkScanner()
            if (!scanner.revalidate(item)) continue
            val file = File(item.path)
            val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
            if (ok) freed += item.sizeBytes
        }
        return freed
    }

    private fun notifyFreed(bytes: Long) {
        val granted = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!granted) return

        val notification = NotificationCompat.Builder(applicationContext, TurboMaidApp.CHANNEL_AUTO_CLEAN)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("TurboMaid auto-clean")
            .setContentText("Freed ${SizeFormatter.format(bytes)} of junk storage")
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val NOTIFICATION_ID = 1001
    }
}
