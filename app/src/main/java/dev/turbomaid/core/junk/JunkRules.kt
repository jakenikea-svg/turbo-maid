package dev.turbomaid.core.junk

/**
 * Declarative junk rules. Every rule matches directory names and/or file
 * extensions that are safe to delete on shared storage.
 */
data class JunkRule(
    val name: String,
    val description: String,
    val directoryNames: Set<String> = emptySet(),
    val fileExtensions: Set<String> = emptySet(),
)

object JunkRules {

    /** Path segment that marks app-private storage; never touched by TurboMaid. */
    const val PROTECTED_SEGMENT = "Android"

    val all: List<JunkRule> = listOf(
        JunkRule(
            name = "Caches",
            description = "App and web caches on shared storage",
            directoryNames = setOf("cache", ".cache", "cachedata", "codetmp"),
        ),
        JunkRule(
            name = "Thumbnails",
            description = "Generated image thumbnails",
            directoryNames = setOf(".thumbnails", "thumbnails"),
        ),
        JunkRule(
            name = "Temp files",
            description = "Temporary files and folders",
            directoryNames = setOf("tmp", "temp", ".tmp"),
            fileExtensions = setOf("tmp"),
        ),
        JunkRule(
            name = "Logs",
            description = "Old log files",
            fileExtensions = setOf("log"),
        ),
        JunkRule(
            name = "Trashed files",
            description = "Recycle-bin folders",
            directoryNames = setOf(".trash", "trash", "recycle", ".recyclebin"),
        ),
    )

    fun isProtected(path: String): Boolean =
        path.split('/').any { it.equals(PROTECTED_SEGMENT, ignoreCase = true) }

    fun ruleForDirectory(name: String): JunkRule? {
        val lower = name.lowercase()
        return all.firstOrNull { lower in it.directoryNames.map { d -> d.lowercase() } }
    }

    fun ruleForFile(name: String): JunkRule? {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return null
        return all.firstOrNull { ext in it.fileExtensions }
    }
}
