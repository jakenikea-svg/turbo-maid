package dev.turbomaid.core.analyze

import dev.turbomaid.core.fs.FileMeta

/**
 * Extension based file categorization for the analyzer overview.
 */
enum class Category(val label: String) {
    IMAGES("Images"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APPS("Apps"),
    OTHER("Other"),
}

object CategoryClassifier {

    private val byExtension: Map<String, Category> = buildMap {
        val groups = mapOf(
            Category.IMAGES to setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "tiff"),
            Category.VIDEO to setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "ts"),
            Category.AUDIO to setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus", "amr"),
            Category.DOCUMENTS to setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "epub", "rtf"),
            Category.ARCHIVES to setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso"),
            Category.APPS to setOf("apk", "apks", "xapk"),
        )
        for ((category, extensions) in groups) {
            for (ext in extensions) put(ext, category)
        }
    }

    fun classify(fileName: String): Category {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty() || ext.length == fileName.length) return Category.OTHER
        return byExtension[ext] ?: Category.OTHER
    }

    fun categoryOf(meta: FileMeta): Category =
        if (meta.isDirectory) Category.OTHER else classify(meta.name)

    fun summarize(metas: List<FileMeta>): Map<Category, Long> =
        metas.filter { !it.isDirectory }
            .groupBy { categoryOf(it) }
            .mapValues { (_, group) -> group.sumOf { it.sizeBytes } }
}
