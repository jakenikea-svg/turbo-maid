package dev.turbomaid.core.junk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

/** One cleanable finding: a file or whole directory matched by a [JunkRule]. */
data class JunkItem(
    val ruleId: String,
    val ruleName: String,
    val path: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
)

/**
 * Finds junk on the live filesystem.
 *
 * Matching is deliberately conservative: anything under a segment named
 * [JunkRules.PROTECTED_SEGMENT] is skipped entirely, and deletion revalidates
 * every item against the live filesystem to avoid TOCTOU races.
 */
class JunkScanner {

    suspend fun scan(roots: List<File>): List<JunkItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<JunkItem>()
        for (root in roots) {
            scanChildren(root, root, items)
        }
        items.sortedByDescending { it.sizeBytes }
    }

    private fun scanChildren(root: File, dir: File, out: MutableList<JunkItem>) {
        if (Files.isSymbolicLink(dir.toPath())) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (Files.isSymbolicLink(child.toPath())) continue
            if (isProtected(child, root)) continue
            if (!child.isDirectory) continue
            val rule = matchRule(child, listOf(root))
            if (rule != null) {
                out += JunkItem(
                    ruleId = rule.id,
                    ruleName = rule.displayName,
                    path = child.absolutePath,
                    sizeBytes = subtreeSize(child),
                    isDirectory = true,
                )
            } else {
                scanChildren(root, child, out)
            }
        }
    }

    /** Which rule (if any) marks [file] as junk, judged relative to [roots]? */
    fun matchRule(file: File, roots: List<File>): JunkRule? {
        if (!file.isDirectory) return null
        for (root in roots) {
            val segments = relativeSegments(file, root) ?: continue
            if (segments.contains(JunkRules.PROTECTED_SEGMENT)) return null
            if (segments.isEmpty()) continue
            for (rule in JunkRules.all) {
                if (rule.relativePaths.any { pathMatches(segments, it) }) return rule
            }
        }
        return null
    }

    /** Re-checks an old finding against the live filesystem before deleting it. */
    fun revalidate(item: JunkItem, roots: List<File>): Boolean {
        val file = File(item.path)
        if (!file.exists()) return false
        return matchRule(file, roots)?.id == item.ruleId
    }

    /** Deletes all still-valid items; returns bytes actually freed. */
    suspend fun delete(items: List<JunkItem>, roots: List<File>): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        for (item in items) {
            val file = File(item.path)
            if (!revalidate(item, roots)) continue
            val size = if (file.isDirectory) subtreeSize(file) else file.length()
            val deleted = runCatching { deleteTreeWithoutFollowingLinks(file.toPath()) }.getOrDefault(false)
            if (deleted) freed += size
        }
        freed
    }

    private fun isProtected(file: File, root: File): Boolean {
        val segments = relativeSegments(file, root) ?: return false
        return segments.contains(JunkRules.PROTECTED_SEGMENT)
    }

    private fun relativeSegments(file: File, root: File): List<String>? {
        val rootPath = root.toPath().toAbsolutePath().normalize()
        val filePath = file.toPath().toAbsolutePath().normalize()
        if (Files.isSymbolicLink(rootPath) || !filePath.startsWith(rootPath)) return null

        val relative = rootPath.relativize(filePath)
        var current = rootPath
        for (segment in relative) {
            current = current.resolve(segment)
            if (Files.isSymbolicLink(current)) return null
        }
        return relative.map { it.toString() }
    }

    private fun pathMatches(segments: List<String>, relativePath: String): Boolean {
        val pattern = relativePath.split('/')
        if (pattern.size == 1) return segments.contains(pattern.first())
        if (pattern.size > segments.size) return false
        for (start in 0..segments.size - pattern.size) {
            var matched = true
            for (i in pattern.indices) {
                if (segments[start + i] != pattern[i]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }

    private fun subtreeSize(dir: File): Long {
        var total = 0L
        val stack = ArrayDeque<File>()
        if (Files.isSymbolicLink(dir.toPath())) return 0L
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (Files.isSymbolicLink(current.toPath())) continue
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (Files.isSymbolicLink(child.toPath())) continue
                if (Files.isDirectory(child.toPath(), LinkOption.NOFOLLOW_LINKS)) stack.add(child)
                else total += child.length()
            }
        }
        return total
    }

    /** Removes links themselves without ever traversing their targets. */
    private fun deleteTreeWithoutFollowingLinks(path: Path): Boolean {
        if (Files.isSymbolicLink(path)) return Files.deleteIfExists(path)
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            Files.newDirectoryStream(path).use { children ->
                for (child in children) {
                    if (!deleteTreeWithoutFollowingLinks(child)) return false
                }
            }
        }
        return Files.deleteIfExists(path)
    }
}
