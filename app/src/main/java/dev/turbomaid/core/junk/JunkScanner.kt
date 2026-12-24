package dev.turbomaid.core.junk

import dev.turbomaid.core.fs.FileMeta
import java.io.File

/**
 * A deletable junk candidate.
 */
data class JunkItem(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val ruleName: String,
    val isDirectory: Boolean,
)

/**
 * Scans already-walked file metadata for junk matches.
 *
 * Safety rules:
 *  - anything under an "Android" path segment is never reported;
 *  - deletions are re-validated against the live filesystem right before
 *    the actual delete call ([revalidate]).
 */
class JunkScanner(private val rules: List<JunkRule> = JunkRules.all) {

    fun scan(metas: List<FileMeta>): List<JunkItem> =
        metas.filter { !JunkRules.isProtected(it.path) }
            .mapNotNull { meta -> matchRule(meta)?.let { rule -> meta.toJunkItem(rule) } }
            .sortedByDescending { it.sizeBytes }

    fun matchRule(meta: FileMeta): JunkRule? {
        if (JunkRules.isProtected(meta.path)) return null
        return if (meta.isDirectory) {
            JunkRules.ruleForDirectory(meta.name)
        } else {
            JunkRules.ruleForFile(meta.name)
        }
    }

    /**
     * Re-checks a candidate right before deletion: the entry must still
     * exist, still be junk per the rules, and still not be protected.
     */
    fun revalidate(item: JunkItem): Boolean {
        if (JunkRules.isProtected(item.path)) return false
        val file = File(item.path)
        if (!file.exists()) return false
        val meta = FileMeta(
            path = item.path,
            name = file.name,
            sizeBytes = if (file.isDirectory) 0L else file.length(),
            lastModified = file.lastModified(),
            isDirectory = file.isDirectory,
        )
        return matchRule(meta) != null
    }

    private fun FileMeta.toJunkItem(rule: JunkRule) = JunkItem(
        path = path,
        name = name,
        sizeBytes = sizeBytes,
        ruleName = rule.name,
        isDirectory = isDirectory,
    )
}
