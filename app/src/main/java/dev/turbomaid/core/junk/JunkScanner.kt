package dev.turbomaid.core.junk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.DirectoryStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SecureDirectoryStream
import java.nio.file.attribute.BasicFileAttributeView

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
 * [JunkRules.PROTECTED_SEGMENT] is skipped entirely, and symlinks are not
 * traversed during scanning. Cleanup uses SecureDirectoryStream operations
 * relative to open directory handles; if the filesystem does not provide that
 * API, cleanup fails closed and leaves the item in place.
 */
class JunkScanner(
    private val openDirectoryStream: (Path) -> DirectoryStream<Path> = { Files.newDirectoryStream(it) },
) {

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

    /** Which rule (if any) marks [file], judged relative to [roots]? */
    fun matchRule(file: File, roots: List<File>): JunkRule? {
        if (!file.isDirectory) return null
        for (root in roots) {
            val segments = relativeSegments(file, root) ?: continue
            ruleForSegments(segments)?.let { return it }
        }
        return null
    }

    /** Advisory path check for callers; [delete] repeats validation via open handles. */
    fun revalidate(item: JunkItem, roots: List<File>): Boolean {
        val file = File(item.path)
        if (!file.exists()) return false
        return matchRule(file, roots)?.id == item.ruleId
    }

    /**
     * Deletes only findings that still match a junk rule beneath a supplied
     * root. Each path component is opened relative to a SecureDirectoryStream
     * with NOFOLLOW_LINKS, and descendants are removed relative to those open
     * handles. Unsupported providers and any ambiguous filesystem error fail
     * closed. The returned byte count is for regular files successfully
     * unlinked; it can be partial if a later entry changes or becomes
     * inaccessible during cleanup.
     */
    suspend fun delete(items: List<JunkItem>, roots: List<File>): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        for (item in items) {
            val removed = deleteOne(item, roots)
            freed = saturatedAdd(freed, removed)
        }
        freed
    }

    private fun deleteOne(item: JunkItem, roots: List<File>): Long {
        if (!item.isDirectory) return 0L
        val targetPath = runCatching { File(item.path).toPath().toAbsolutePath().normalize() }
            .getOrNull() ?: return 0L

        // Prefer the narrowest matching root if callers supply overlapping roots.
        val candidate = roots.asSequence()
            .mapNotNull { root ->
                val rootPath = runCatching { root.toPath().toAbsolutePath().normalize() }.getOrNull()
                    ?: return@mapNotNull null
                if (!targetPath.startsWith(rootPath)) return@mapNotNull null
                val relative = rootPath.relativize(targetPath)
                val names = relative.map { it.toString() }
                if (names.isEmpty() || names.any { it.isEmpty() || it == "." || it == ".." }) {
                    return@mapNotNull null
                }
                if (ruleForSegments(names)?.id != item.ruleId) return@mapNotNull null
                Triple(rootPath, names, rootPath.nameCount)
            }
            .maxByOrNull { it.third }
            ?: return 0L

        val progress = DeleteProgress()
        runCatching {
            deleteFromSecureRoot(candidate.first, candidate.second, progress)
        }
        return progress.bytesFreed
    }

    private fun deleteFromSecureRoot(root: Path, names: List<String>, progress: DeleteProgress): Boolean {
        val secureRoot = openSecureRoot(root) ?: return false
        try {
            var parent = secureRoot
            val openedParents = mutableListOf<SecureDirectoryStream<Path>>()
            try {
                for (segment in names.dropLast(1)) {
                    val child = parent.newDirectoryStream(root.fileSystem.getPath(segment), LinkOption.NOFOLLOW_LINKS)
                    openedParents += child
                    parent = child
                }

                val targetName = root.fileSystem.getPath(names.last())
                val target = parent.newDirectoryStream(targetName, LinkOption.NOFOLLOW_LINKS)
                val emptied = target.use { deleteDirectoryContents(it, progress) }
                if (!emptied) return false

                // This is relative to the already-open parent and never follows a link.
                parent.deleteDirectory(targetName)
                return true
            } finally {
                openedParents.asReversed().forEach { directory -> runCatching { directory.close() } }
            }
        } finally {
            runCatching { secureRoot.close() }
        }
    }

    /** Open an absolute root one component at a time without following symlinks. */
    private fun openSecureRoot(root: Path): SecureDirectoryStream<Path>? {
        val filesystemRoot = root.root ?: return null
        val initial = openDirectoryStream(filesystemRoot)
        val secureInitial = initial as? SecureDirectoryStream<Path>
        if (secureInitial == null) {
            initial.close()
            return null
        }
        var current: SecureDirectoryStream<Path> = secureInitial
        try {
            for (segment in root) {
                val next = current.newDirectoryStream(segment, LinkOption.NOFOLLOW_LINKS)
                try {
                    current.close()
                } catch (error: Exception) {
                    runCatching { next.close() }
                    throw error
                }
                current = next
            }
            return current
        } catch (error: Exception) {
            runCatching { current.close() }
            throw error
        }
    }

    private fun deleteDirectoryContents(
        directory: SecureDirectoryStream<Path>,
        progress: DeleteProgress,
    ): Boolean {
        for (entry in directory) {
            val name = entry.fileName ?: return false
            if (name.isAbsolute || name.nameCount != 1 || name.toString() == "." || name.toString() == "..") {
                return false
            }
            val attributes = directory
                .getFileAttributeView(name, BasicFileAttributeView::class.java, LinkOption.NOFOLLOW_LINKS)
                ?.readAttributes() ?: return false

            if (attributes.isDirectory && !attributes.isSymbolicLink) {
                val child = try {
                    directory.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)
                } catch (_: Exception) {
                    return false
                }
                val emptied = child.use { deleteDirectoryContents(it, progress) }
                if (!emptied) return false
                try {
                    directory.deleteDirectory(name)
                } catch (_: Exception) {
                    return false
                }
            } else {
                try {
                    // unlinkat-style operation on the open parent removes a link itself,
                    // never its referent, even if the entry changes after attributes are read.
                    directory.deleteFile(name)
                } catch (_: Exception) {
                    return false
                }
                if (attributes.isRegularFile) {
                    progress.bytesFreed = saturatedAdd(progress.bytesFreed, attributes.size())
                }
            }
        }
        return true
    }

    private fun ruleForSegments(segments: List<String>): JunkRule? {
        if (segments.isEmpty() || segments.contains(JunkRules.PROTECTED_SEGMENT)) return null
        return JunkRules.all.firstOrNull { rule ->
            rule.relativePaths.any { pathMatches(segments, it) }
        }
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

    private fun saturatedAdd(left: Long, right: Long): Long =
        if (right > Long.MAX_VALUE - left) Long.MAX_VALUE else left + right

    private data class DeleteProgress(var bytesFreed: Long = 0L)
}
