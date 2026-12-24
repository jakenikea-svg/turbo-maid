package dev.turbomaid.core.fs

/**
 * Human-readable file size formatting, shared by every screen.
 */
object SizeFormatter {

    private val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

    fun format(bytes: Long, decimals: Int = 1): String {
        if (bytes < 0) return "?"
        if (bytes < 1024) return "$bytes B"
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        val rounded = if (unitIndex == 0) {
            "$bytes B"
        } else {
            val factor = powerOf10(decimals)
            val scaled = kotlin.math.round(value * factor) / factor
            val text = if (scaled == scaled.toLong().toDouble()) {
                scaled.toLong().toString()
            } else {
                scaled.toString()
            }
            "$text ${units[unitIndex]}"
        }
        return rounded
    }

    fun formatRate(bytesPerSecond: Long): String = "${format(bytesPerSecond)}/s"

    private fun powerOf10(n: Int): Double {
        var f = 1.0
        repeat(n) { f *= 10.0 }
        return f
    }
}
