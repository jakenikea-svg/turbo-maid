package dev.turbomaid.core.junk

import dev.turbomaid.mkdir
import dev.turbomaid.touch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class JunkScannerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val scanner = JunkScanner()

    @Test
    fun `cache directory is flagged by the caches rule`() = runBlocking {
        val root = tmp.newFolder("root")
        root.mkdir("SomeGame/cache") { touch("blob.bin", 100) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        assertEquals("caches", items.first().ruleId)
        assertTrue(items.first().isDirectory)
        assertEquals(100L, items.first().sizeBytes)
    }

    @Test
    fun `flagged directories are listed once and not recursed into`() = runBlocking {
        val root = tmp.newFolder("root2")
        root.mkdir("app/cache") {
            touch("a.bin", 10)
            mkdir("nested") { touch("b.bin", 5) }
        }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        assertEquals(15L, items.first().sizeBytes)
    }

    @Test
    fun `anything under the Android segment is protected`() = runBlocking {
        val root = tmp.newFolder("root3")
        root.mkdir("Android/data/com.example/cache") { touch("x.bin", 50) }
        val items = scanner.scan(listOf(root))
        assertTrue(items.isEmpty())
    }

    @Test
    fun `thumbnails rule matches gallery dot folders`() = runBlocking {
        val root = tmp.newFolder("root4")
        root.mkdir("DCIM/.thumbnails") { touch("t.jpg", 30) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        assertEquals("thumbnails", items.first().ruleId)
    }

    @Test
    fun `normal files are not junk`() = runBlocking {
        val root = tmp.newFolder("root5")
        root.touch("notes.txt", 10)
        root.touch("photo.jpg", 2048)
        val items = scanner.scan(listOf(root))
        assertTrue(items.isEmpty())
    }

    @Test
    fun `temp files rule matches tmp folders`() = runBlocking {
        val root = tmp.newFolder("root6")
        root.mkdir("tmp") { touch("download.part", 8) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        assertEquals("temp", items.first().ruleId)
    }

    @Test
    fun `matching requires exact segment names`() = runBlocking {
        val root = tmp.newFolder("root7")
        root.mkdir("caches2") { touch("f.bin", 5) }
        root.mkdir("intervaled") { touch("f.bin", 5) }
        val items = scanner.scan(listOf(root))
        assertTrue(items.isEmpty())
    }

    @Test
    fun `revalidate accepts findings that still exist`() = runBlocking {
        val root = tmp.newFolder("root8")
        root.mkdir("app/cache") { touch("blob", 10) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        assertTrue(scanner.revalidate(items.first(), listOf(root)))
    }

    @Test
    fun `revalidate rejects findings whose file vanished`() = runBlocking {
        val root = tmp.newFolder("root9")
        val cache = root.mkdir("app/cache") { touch("blob", 10) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        cache.deleteRecursively()
        assertFalse(scanner.revalidate(items.first(), listOf(root)))
    }

    @Test
    fun `delete removes matched junk through secure directory handles`() = runBlocking {
        val root = tmp.newFolder("root10")
        val cache = root.mkdir("app/cache") { touch("blob", 120) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)

        val secureStreamAvailable = Files.newDirectoryStream(root.toPath()).use {
            it is java.nio.file.SecureDirectoryStream<*>
        }
        org.junit.Assume.assumeTrue("host provider has no SecureDirectoryStream", secureStreamAvailable)

        val freed = scanner.delete(items, listOf(root))
        assertEquals(120L, freed)
        assertFalse(cache.exists())
    }

    @Test
    fun `delete fails closed when provider lacks secure directory streams`() = runBlocking {
        val root = tmp.newFolder("root10-fallback")
        val cache = root.mkdir("app/cache") { touch("blob", 120) }
        val items = scanner.scan(listOf(root))
        val noSecureStreamScanner = JunkScanner { path ->
            val delegate = Files.newDirectoryStream(path)
            object : java.nio.file.DirectoryStream<java.nio.file.Path> {
                override fun iterator() = delegate.iterator()
                override fun close() = delegate.close()
            }
        }

        val freed = noSecureStreamScanner.delete(items, listOf(root))
        assertEquals(0L, freed)
        assertTrue(cache.resolve("blob").exists())
    }

    @Test
    fun `delete rejects findings outside supplied roots`() = runBlocking {
        val root = tmp.newFolder("root10-confine")
        val outside = tmp.newFolder("outside10")
        val cache = outside.mkdir("cache") { touch("keep", 40) }
        val forged = JunkItem("caches", "Caches", cache.absolutePath, 40L, true)

        assertEquals(0L, scanner.delete(listOf(forged), listOf(root)))
        assertTrue(cache.resolve("keep").exists())
    }

    @Test
    fun `delete refuses storage root replaced by symlink after scan`() = runBlocking {
        val root = tmp.newFolder("root-root-race")
        val cache = root.mkdir("app/cache") { touch("keep", 50) }
        val outside = tmp.newFolder("outside-root-race")
        val outsideCache = outside.mkdir("app/cache") { touch("keep", 70) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)

        val movedRoot = root.parentFile.resolve("moved-root-race")
        assertTrue(root.renameTo(movedRoot))
        Files.createSymbolicLink(root.toPath(), outside.toPath())

        val freed = scanner.delete(items, listOf(root))
        assertEquals(0L, freed)
        assertTrue(outsideCache.resolve("keep").exists())
        assertTrue(movedRoot.resolve("app/cache/keep").exists())
    }

    @Test
    fun `delete refuses ancestor replaced by symlink after scan`() = runBlocking {
        val root = tmp.newFolder("root-race")
        val originalApp = root.mkdir("app/cache") { touch("keep", 50) }.parentFile
        val outside = tmp.newFolder("outside-race")
        val outsideCache = outside.mkdir("cache") { touch("keep", 70) }
        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)

        val appPath = root.resolve("app")
        val movedApp = root.resolve("moved-app")
        assertTrue(appPath.renameTo(movedApp))
        Files.createSymbolicLink(appPath.toPath(), outside.toPath())

        val freed = scanner.delete(items, listOf(root))
        assertEquals(0L, freed)
        assertTrue(Files.isSymbolicLink(appPath.toPath()))
        assertTrue(outsideCache.resolve("keep").exists())
        assertTrue(originalApp.resolve("cache/keep").exists())
    }

    @Test
    fun `regular files named like junk folders are not matched`() = runBlocking {
        val root = tmp.newFolder("root11")
        root.touch("cache", 50)
        root.touch("log", 50)
        root.touch("temp", 50)
        val items = scanner.scan(listOf(root))
        assertTrue(items.isEmpty())
    }

    @Test
    fun `scanner ignores symlinks and cleanup never follows them`() = runBlocking {
        val root = tmp.newFolder("root12")
        val cache = root.mkdir("app/cache") { touch("blob", 10) }
        val outside = tmp.newFolder("outside")
        val marker = outside.touch("keep", 20)
        val alias = root.resolve("cache-link")
        Files.createSymbolicLink(alias.toPath(), cache.toPath())
        Files.createSymbolicLink(cache.resolve("outside-link").toPath(), outside.toPath())

        val items = scanner.scan(listOf(root))
        assertEquals(1, items.size)
        assertEquals(cache.absolutePath, items.single().path)
        assertEquals(10L, items.single().sizeBytes)

        val secureStreamAvailable = Files.newDirectoryStream(root.toPath()).use {
            it is java.nio.file.SecureDirectoryStream<*>
        }
        org.junit.Assume.assumeTrue("host provider has no SecureDirectoryStream", secureStreamAvailable)

        val freed = scanner.delete(items, listOf(root))
        assertEquals(10L, freed)
        assertTrue(marker.exists())
        assertTrue(Files.isSymbolicLink(alias.toPath()))
        assertFalse(cache.exists())
    }
}
