package dev.turbomaid.core.analyze

/**
 * Squarified treemap layout (Bruls, Huizing & van Wijk).
 *
 * Input values are normalized onto the container area. Rows are grown greedily
 * along the shorter edge; a row is committed once adding another rectangle
 * would worsen the worst aspect ratio in that row.
 */
object Squarifier {

    data class Rect(
        val label: String,
        val value: Double,
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double,
    ) {
        val aspectRatio: Double
            get() = maxOf(width, height) / maxOf(1e-9, minOf(width, height))
    }

    fun squarify(
        items: List<Pair<String, Double>>,
        containerWidth: Double = 1.0,
        containerHeight: Double = 1.0,
    ): List<Rect> {
        if (items.isEmpty()) return emptyList()
        val total = items.sumOf { it.second }
        if (total <= 0.0) return emptyList()
        val scale = containerWidth * containerHeight / total
        val areas = items
            .sortedByDescending { it.second }
            .map { it.first to it.second * scale }

        val out = mutableListOf<Rect>()
        var index = 0
        var x = 0.0
        var y = 0.0
        var w = containerWidth
        var h = containerHeight

        while (index < areas.size) {
            val side = maxOf(w, h)
            val row = mutableListOf<Pair<String, Double>>()
            var rowArea = 0.0
            var bestWorst = Double.MAX_VALUE

            while (index < areas.size) {
                val candidate = areas[index]
                val newArea = rowArea + candidate.second
                val thickness = newArea / side
                if (thickness <= 0.0) break
                val lengths = row.map { it.second / thickness } + listOf(candidate.second / thickness)
                val worst = worstRatio(lengths, thickness)
                if (row.isNotEmpty() && worst > bestWorst) break
                bestWorst = worst
                rowArea = newArea
                row.add(candidate)
                index++
            }
            if (row.isEmpty()) break

            val thickness = rowArea / side
            var offset = 0.0
            val horizontal = h <= w
            for ((label, area) in row) {
                val length = area / thickness
                val rect = if (horizontal) {
                    Rect(label, area / scale, x + offset, y, length, thickness)
                } else {
                    Rect(label, area / scale, x, y + offset, thickness, length)
                }
                out.add(rect)
                offset += length
            }
            if (horizontal) {
                y += thickness
                h -= thickness
            } else {
                x += thickness
                w -= thickness
            }
        }
        return out
    }

    private fun worstRatio(lengths: List<Double>, thickness: Double): Double =
        lengths.maxOf { len ->
            if (len <= 0.0 || thickness <= 0.0) Double.MAX_VALUE
            else maxOf(len / thickness, thickness / len)
        }
}
