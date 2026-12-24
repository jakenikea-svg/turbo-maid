package dev.turbomaid.core.analyze

import kotlin.math.max
import kotlin.math.min

/** Axis-aligned rectangle used for treemap tiles. */
data class Rect(val x: Float, val y: Float, val width: Float, val height: Float) {
    /** Longest side / shortest side; large values mean visually bad tiles. */
    val aspectRatio: Float
        get() {
            val short = min(width, height)
            val long = max(width, height)
            return if (short <= 0f) Float.MAX_VALUE else long / short
        }
}

data class TreemapTile<T>(val data: T, val weight: Long, val rect: Rect)

/**
 * Squarified treemap (Bruls et al.): rows of tiles are grown greedily along the
 * shorter edge and committed only while the worst aspect ratio keeps improving.
 */
object Squarifier {

    fun <T> squarify(items: List<Pair<T, Long>>, width: Float, height: Float): List<TreemapTile<T>> {
        if (items.isEmpty() || width <= 0f || height <= 0f) return emptyList()
        val total = items.sumOf { it.second }
        if (total <= 0L) return items.map { TreemapTile(it.first, it.second, Rect(0f, 0f, 0f, 0f)) }

        val area = width.toDouble() * height
        val scaled = items
            .sortedByDescending { it.second }
            .map { (data, size) -> Candidate(data, size, size / total.toDouble() * area) }
        val result = mutableListOf<TreemapTile<T>>()
        // Zero-weight entries would collapse the remaining edge to nothing; park
        // them as degenerate tiles so every input item shows up in the output.
        val (positive, zeroWeight) = scaled.partition { it.area > 0.0 }
        layout(positive, 0f, 0f, width, height, result)
        zeroWeight.forEach { result.add(TreemapTile(it.data, it.weight, Rect(0f, 0f, 0f, 0f))) }
        return result
    }

    private data class Candidate<T>(val data: T, val weight: Long, val area: Double)

    private fun <T> layout(candidates: List<Candidate<T>>, x: Float, y: Float, w: Float, h: Float, out: MutableList<TreemapTile<T>>) {
        if (candidates.isEmpty() || w <= 0f || h <= 0f) return
        if (candidates.size == 1) {
            val only = candidates.first()
            out.add(TreemapTile(only.data, only.weight, Rect(x, y, w, h)))
            return
        }

        val rowAlongHeight = h < w // row grows along the shorter side; h<w -> vertical row, depth on x
        val rowSide = min(w, h)
        val row = mutableListOf<Candidate<T>>()
        var remaining = candidates
        var bestWorst = Float.MAX_VALUE

        while (remaining.isNotEmpty()) {
            val next = remaining.first()
            val trial = row + next
            val trialWorst = worstRatio(trial, rowSide, rowAlongHeight, w, h)
            if (row.isEmpty() || trialWorst <= bestWorst) {
                row.clear()
                row.addAll(trial)
                bestWorst = trialWorst
                remaining = remaining.drop(1)
            } else {
                break
            }
        }

        val rowArea = row.sumOf { it.area }
        val rowThickness = (rowArea / rowSide).toFloat().coerceAtLeast(0f)

        var offset = if (rowAlongHeight) y else x
        for (candidate in row) {
            val length = (candidate.area / rowThickness).toFloat().takeIf { rowThickness > 0f } ?: 0f
            val rect = if (rowAlongHeight) {
                Rect(x, offset, rowThickness, length)
            } else {
                Rect(offset, y, length, rowThickness)
            }
            out.add(TreemapTile(candidate.data, candidate.weight, rect))
            offset += length
        }

        val restX = if (rowAlongHeight) x + rowThickness else x
        val restY = if (rowAlongHeight) y else y + rowThickness
        val restW = if (rowAlongHeight) w - rowThickness else w
        val restH = if (rowAlongHeight) h else h - rowThickness
        layout(remaining, restX, restY, restW, restH, out)
    }

    private fun <T> worstRatio(
        row: List<Candidate<T>>,
        side: Float,
        rowAlongHeight: Boolean,
        w: Float,
        h: Float,
    ): Float {
        if (side <= 0f) return Float.MAX_VALUE
        val rowArea = row.sumOf { it.area }
        val thickness = rowArea / side
        if (thickness <= 0.0) return Float.MAX_VALUE
        val worst = row.maxOf { candidate ->
            val length = candidate.area / thickness
            if (length <= 0.0) {
                Float.MAX_VALUE
            } else {
                max(length / thickness, thickness / length).toFloat()
            }
        }
        // Guard against rows thicker than the available edge.
        val available = if (rowAlongHeight) w else h
        return if (thickness > available) Float.MAX_VALUE else worst
    }
}
