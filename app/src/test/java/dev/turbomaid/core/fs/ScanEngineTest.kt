package dev.turbomaid.core.fs

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import dev.turbomaid.mkdir
import dev.turbomaid.touch

class ScanEngineTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val engine = ScanEngine()

    @Test
    fun `walk finds nested files with their sizes`() = runBlocking {
        val root = tmp.newFolder("base")
        root.apply {
            mkdir("a") { touch("f.txt", 10) }
            mkdir("a/b") { touch("g.bin", 5) }
        }
        val metas = engine.walk(listOf(root))
        val files = metas.filter { !it.isDirectory }
        assertEquals(2, files.size)
        assertEquals(10L, files.first { it.name == "f.txt" }.sizeBytes)
        assertEquals(5L, files.first { it.name == "g.bin" }.sizeBytes)
    }

    @Test
    fun `filter excludes unwanted files`() = runBlocking {
        val root = tmp.newFolder("base2")
        root.touch("noise.log", 100)
        root.touch("keep.txt", 7)
        val metas = engine.walk(listOf(root), filter = { it.extension != "log" })
        assertEquals(listOf("keep.txt"), metas.filter { !it.isDirectory }.map { it.name })
    }

    @Test
    fun `empty roots return empty result`() = runBlocking {
        assertTrue(engine.walk(emptyList()).isEmpty())
    }

    @Test
    fun `file metas carry parent path and directory flags`() = runBlocking {
        val root = tmp.newFolder("base3")
        root.mkdir("sub") { touch("leaf.txt", 3) }
        val metas = engine.walk(listOf(root))
        val dirMeta = metas.first { it.name == "sub" }
        val fileMeta = metas.first { it.name == "leaf.txt" }
        assertTrue(dirMeta.isDirectory)
        assertEquals(root.absolutePath, dirMeta.parentPath)
        assertTrue(!fileMeta.isDirectory)
        assertEquals(dirMeta.path, fileMeta.parentPath)
    }

    @Test
    fun `deep trees are walked completely`() = runBlocking {
        val root = tmp.newFolder("base4")
        root.apply {
            mkdir("l1") {
                touch("one", 1)
                mkdir("l2") {
                    touch("two", 2)
                    mkdir("l3") {
                        touch("three", 3)
                        mkdir("l4") { touch("four", 4) }
                    }
                }
            }
        }
        val metas = engine.walk(listOf(root))
        val fileNames = metas.filter { !it.isDirectory }.map { it.name }.toSet()
        assertEquals(setOf("one", "two", "three", "four"), fileNames)
    }
}
