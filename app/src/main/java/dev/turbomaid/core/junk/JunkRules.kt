package dev.turbomaid.core.junk

/**
 * Declarative junk rules. A rule matches when one of its [relativePaths] appears
 * as a path segment somewhere below the storage root.
 */
data class JunkRule(
    val id: String,
    val displayName: String,
    val relativePaths: List<String>,
    val description: String,
)

object JunkRules {

    /** Anything under a segment literally named "Android" is never touched. */
    const val PROTECTED_SEGMENT = "Android"

    val all: List<JunkRule> = listOf(
        JunkRule(
            id = "caches",
            displayName = "Caches",
            relativePaths = listOf("cache", "Cache", "thumbnails"),
            description = "App and gallery cache directories that are safe to rebuild",
        ),
        JunkRule(
            id = "thumbnails",
            displayName = "Thumbnails",
            relativePaths = listOf("DCIM/.thumbnails", "Pictures/.thumbnails"),
            description = "Cached image previews regenerated on demand",
        ),
        JunkRule(
            id = "temp",
            displayName = "Temp files",
            relativePaths = listOf("tmp", "temp"),
            description = "Temporary files left behind by interrupted downloads and tools",
        ),
        JunkRule(
            id = "logs",
            displayName = "Logs",
            relativePaths = listOf("log", "logs"),
            description = "Old diagnostic logs from apps and previous sessions",
        ),
        JunkRule(
            id = "trashed",
            displayName = "Trashed files",
            relativePaths = listOf(".Trash", ".Trash-1000", "lost+found"),
            description = "Files already marked for deletion by file managers",
        ),
    )

    fun byId(id: String): JunkRule? = all.firstOrNull { it.id == id }
}
