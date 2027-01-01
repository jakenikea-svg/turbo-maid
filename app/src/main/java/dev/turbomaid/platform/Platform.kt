package dev.turbomaid.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import java.io.File

/** Snapshot of the primary shared-storage volume capacity. */
data class StorageStats(
    val totalBytes: Long,
    val freeBytes: Long,
)

/** Returns the primary shared-storage root path if it exists, or null otherwise. */
fun primaryRootPath(): String? =
    Environment.getExternalStorageDirectory().takeIf { it.exists() }?.absolutePath

/** Shared storage roots TurboMaid is allowed to scan (primary external storage). */
fun storageRoots(context: Context): List<File> {
    val root = Environment.getExternalStorageDirectory()
    return listOfNotNull(root.takeIf { it.exists() })
}

/** Unified check for the storage access level TurboMaid needs, across Android 8→14+. */
fun hasAllFilesAccess(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Environment.isExternalStorageManager()
    else -> ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED
}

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
