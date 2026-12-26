package dev.turbomaid.platform

import android.os.Environment
import android.os.StatFs

/** Snapshot of the primary shared-storage volume capacity. */
data class StorageStats(
    val totalBytes: Long,
    val freeBytes: Long,
)

/**
 * Reads total and free bytes of the primary shared storage volume in one go.
 * Returns zeroed stats instead of throwing when the volume is unavailable,
 * so callers can render a neutral state rather than crash.
 */
fun storageStats(): StorageStats {
    val root = Environment.getExternalStorageDirectory()
    return runCatching {
        val stat = StatFs(root.absolutePath)
        StorageStats(totalBytes = stat.totalBytes, freeBytes = stat.availableBytes)
    }.getOrDefault(StorageStats(totalBytes = 0L, freeBytes = 0L))
}
