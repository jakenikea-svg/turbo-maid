package dev.turbomaid.core.fs

import java.util.Locale

/**
 * Human-readable byte formatting. Negative input is invalid for our use cases,
 * so we render "?" instead of throwing or showing a nonsense amount.
 */
object SizeFormatter {

    private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

    fun format(bytes: Long): String {
        if (bytes < 0) return "?"
        if (bytes < 1024) return "$bytes B"
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < UNITS.size - 1) {
            value /= 1024.0
            unitIndex++
        }
        return if (value >= 10.0) {
            String.format(Locale.US, "%.0f %s", value, UNITS[unitIndex])
        } else {
            String.format(Locale.US, "%.1f %s", value, UNITS[unitIndex])
        }
    }

    fun formatRate(bytesPerSecond: Long): String {
        if (bytesPerSecond < 0) return "?"
        return "${format(bytesPerSecond)}/s"
    }
}
