package dev.turbomaid.core.analyze

import dev.turbomaid.core.fs.FileMeta
import java.util.Locale

/** Broad content buckets used for coloring and grouping the analyzer view. */
enum class Category(val label: String) {
    IMAGES("Images"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APPS("Apps"),
    OTHER("Other"),
}

/** Classifies files by extension into [Category] buckets. */
object CategoryClassifier {

    private val MAP: Map<String, Category> = buildMap {
        putAll(
            listOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg")
                .associateWith { Category.IMAGES },
        )
        putAll(
            listOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v")
                .associateWith { Category.VIDEO },
        )
        putAll(
            listOf("mp3", "wav", "ogg", "flac", "m4a", "aac", "opus")
                .associateWith { Category.AUDIO },
        )
        putAll(
            listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "epub", "rtf")
                .associateWith { Category.DOCUMENTS },
        )
        putAll(
            listOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")
                .associateWith { Category.ARCHIVES },
        )
        putAll(
            listOf("apk", "apks", "xapk")
                .associateWith { Category.APPS },
        )
    }

    fun classify(fileName: String): Category {
        val dot = fileName.lastIndexOf('.')
        if (dot < 0 || dot == fileName.length - 1) return Category.OTHER
        val ext = fileName.substring(dot + 1).lowercase(Locale.US)
        return MAP[ext] ?: Category.OTHER
    }

    /** Total bytes per category across the given file metadata snapshot. */
    fun summarize(metas: List<FileMeta>): Map<Category, Long> {
        val totals = HashMap<Category, Long>()
        for (meta in metas) {
            if (meta.isDirectory) continue
            totals.merge(classify(meta.name), meta.sizeBytes, Long::plus)
        }
        return totals
    }
}
