package dev.turbomaid.core.analyze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SquarifierTest {

    @Test
    fun `uniform items produce near-square tiles`() {
        val items = List(4) { it to 100L }
        val tiles = Squarifier.squarify(items, 100f, 100f)
        assertEquals(4, tiles.size)
        tiles.forEach { tile ->
            assertTrue(
                "aspect ${tile.rect.aspectRatio} exceeds 1.1",
                tile.rect.aspectRatio <= 1.1f,
            )
        }
    }

    @Test
    fun `single item fills the whole bounds`() {
        val tiles = Squarifier.squarify(listOf("only" to 42L), 200f, 80f)
        assertEquals(1, tiles.size)
        val rect = tiles.first().rect
        assertEquals(0f, rect.x)
        assertEquals(0f, rect.y)
        assertEquals(200f, rect.width)
        assertEquals(80f, rect.height)
    }

    @Test
    fun `empty input yields empty output`() {
        assertTrue(Squarifier.squarify(listOf<Pair<String, Long>>(), 100f, 100f).isEmpty())
    }

    @Test
    fun `zero-weight items get degenerate rects`() {
        val tiles = Squarifier.squarify(listOf("big" to 100L, "tiny" to 0L), 100f, 100f)
        val tiny = tiles.first { it.data == "tiny" }
        assertTrue(tiny.rect.aspectRatio == Float.MAX_VALUE || tiny.rect.width <= 0f || tiny.rect.height <= 0f)
    }

    @Test
    fun `tile areas add up to the bounds area`() {
        val items = listOf(9L, 5L, 3L, 2L, 1L).mapIndexed { index, size -> "item$index" to size }
        val width = 320f
        val height = 240f
        val tiles = Squarifier.squarify(items, width, height)
        val totalArea = tiles.sumOf { (it.rect.width * it.rect.height).toDouble() }
        assertEquals((width * height).toDouble(), totalArea, 0.5)
    }

    @Test
    fun `non-positive bounds return empty`() {
        assertTrue(Squarifier.squarify(listOf("a" to 1L), 0f, 100f).isEmpty())
        assertTrue(Squarifier.squarify(listOf("a" to 1L), 100f, -1f).isEmpty())
    }
}
