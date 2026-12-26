package dev.turbomaid.core.analyze

import dev.turbomaid.core.fs.FileMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryClassifierTest {

    @Test
    fun `image extensions map to images`() {
        assertEquals(Category.IMAGES, CategoryClassifier.classify("photo.jpg"))
        assertEquals(Category.IMAGES, CategoryClassifier.classify("CAPTURE.PNG"))
    }

    @Test
    fun `video extensions map to video`() {
        assertEquals(Category.VIDEO, CategoryClassifier.classify("movie.mp4"))
        assertEquals(Category.VIDEO, CategoryClassifier.classify("clip.mkv"))
    }

    @Test
    fun `audio extensions map to audio`() {
        assertEquals(Category.AUDIO, CategoryClassifier.classify("song.mp3"))
        assertEquals(Category.AUDIO, CategoryClassifier.classify("voice.opus"))
    }

    @Test
    fun `document extensions map to documents`() {
        assertEquals(Category.DOCUMENTS, CategoryClassifier.classify("report.pdf"))
        assertEquals(Category.DOCUMENTS, CategoryClassifier.classify("notes.txt"))
    }

    @Test
    fun `archive extensions map to archives`() {
        assertEquals(Category.ARCHIVES, CategoryClassifier.classify("backup.zip"))
        assertEquals(Category.ARCHIVES, CategoryClassifier.classify("bundle.gz"))
    }

    @Test
    fun `app packages map to apps`() {
        assertEquals(Category.APPS, CategoryClassifier.classify("installer.apk"))
        assertEquals(Category.APPS, CategoryClassifier.classify("split.xapk"))
    }

    @Test
    fun `unknown and extensionless files fall back to other and summarize sums bytes`() {
        assertEquals(Category.OTHER, CategoryClassifier.classify("mystery.xyz"))
        assertEquals(Category.OTHER, CategoryClassifier.classify("noext"))
        val summary = CategoryClassifier.summarize(
            listOf(
                meta("pic.jpg", 100),
                meta("doc.pdf", 50),
                meta("doc2.docx", 25),
                meta("folder", 0, isDirectory = true),
            ),
        )
        assertEquals(2, summary.size)
        assertEquals(100L, summary[Category.IMAGES])
        assertEquals(75L, summary[Category.DOCUMENTS])
    }

    private fun meta(name: String, size: Long, isDirectory: Boolean = false) = FileMeta(
        path = "/tmp/$name",
        name = name,
        sizeBytes = size,
        lastModified = 0L,
        isDirectory = isDirectory,
        parentPath = "/tmp",
    )
}
