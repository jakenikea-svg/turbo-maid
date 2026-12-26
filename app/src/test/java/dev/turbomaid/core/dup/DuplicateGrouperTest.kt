package dev.turbomaid.core.dup

import dev.turbomaid.core.fs.FileMeta
import dev.turbomaid.mkdir
import dev.turbomaid.touch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DuplicateGrouperTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val grouper = DuplicateGrouper()

    private fun metaOf(file: File): FileMeta = FileMeta(
        path = file.absolutePath,
        name = file.name,
        sizeBytes = file.length(),
        lastModified = file.lastModified(),
        isDirectory = file.isDirectory,
        parentPath = file.parent,
    )

    @Test
    fun `md5 hasher matches the reference vector`() {
        val file = tmp.root.touch("abc.bin", content = "abc")
        assertEquals("900150983cd24fb0d6963f7d28e17f72", Md5ContentHasher().hash(file))
    }

    @Test
    fun `identical contents group together`() = runBlocking {
        val root = tmp.newFolder("root")
        val a = root.touch("a.txt", content = "hello world")
        val b = root.touch("b.txt", content = "hello world")
        val groups = grouper.group(listOf(metaOf(a), metaOf(b)))
        assertEquals(1, groups.size)
        assertEquals(2, groups.first().files.size)
    }

    @Test
    fun `same size different content is not grouped`() = runBlocking {
        val root = tmp.newFolder("root2")
        val a = root.touch("a.txt", content = "aaaa")
        val b = root.touch("b.txt", content = "bbbb")
        val groups = grouper.group(listOf(metaOf(a), metaOf(b)))
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `unique sizes are skipped before hashing`() = runBlocking {
        val root = tmp.newFolder("root3")
        val a = root.touch("small.txt", content = "x")
        val b = root.touch("big.txt", content = "xxxxxxxxxx")
        val groups = grouper.group(listOf(metaOf(a), metaOf(b)))
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `zero-byte files are excluded by the default minimum`() = runBlocking {
        val root = tmp.newFolder("root4")
        val a = root.touch("empty1")
        val b = root.touch("empty2")
        val groups = grouper.group(listOf(metaOf(a), metaOf(b)))
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `min size zero re-includes empty duplicates`() = runBlocking {
        val root = tmp.newFolder("root5")
        val a = root.touch("empty1")
        val b = root.touch("empty2")
        val zero = DuplicateGrouper(minSizeBytes = 0L)
        val groups = zero.group(listOf(metaOf(a), metaOf(b)))
        assertEquals(1, groups.size)
    }

    @Test
    fun `directories never participate in grouping`() = runBlocking {
        val dir = tmp.newFolder("root6").let { File(it, "sub").apply { mkdirs() } }
        val meta = metaOf(dir)
        assertTrue(grouper.group(listOf(meta)).isEmpty())
    }

    @Test
    fun `three copies form one group ordered newest first`() = runBlocking {
        val root = tmp.newFolder("root7")
        val old = root.touch("old.txt", content = "same")
        val mid = root.touch("mid.txt", content = "same")
        val new = root.touch("new.txt", content = "same")
        old.setLastModified(1000000L)
        mid.setLastModified(2000000L)
        new.setLastModified(3000000L)
        val groups = grouper.group(listOf(metaOf(old), metaOf(mid), metaOf(new)))
        assertEquals(1, groups.size)
        val files = groups.first().files
        assertEquals(listOf(new.name, mid.name, old.name), files.map { it.name })
        assertEquals(new, grouper.pickKeep(groups.first()).let { File(it.path) })
    }

    @Test
    fun `pick keep can preserve the oldest instead`() = runBlocking {
        val root = tmp.newFolder("root8")
        val old = root.touch("old.txt", content = "same")
        val new = root.touch("new.txt", content = "same")
        old.setLastModified(1000000L)
        new.setLastModified(2000000L)
        val groups = grouper.group(listOf(metaOf(old), metaOf(new)))
        val group = groups.first()
        val kept = grouper.pickKeep(group, keepNewest = false)
        assertEquals(old.absolutePath, kept.path)
    }
}
