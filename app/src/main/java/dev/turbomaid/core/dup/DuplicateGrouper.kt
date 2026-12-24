package dev.turbomaid.core.dup

import dev.turbomaid.core.fs.FileMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Groups candidate duplicate files.
 *
 * Stage 1 (free, instant): files with identical size are grouped by size.
 * Stage 2 (cheap): each size group's files are content-hashed (MD5) and
 * regrouped by hash, producing verified duplicate groups.
 */
class DuplicateGrouper(
    val minSizeBytes: Long = 1L,
) {

    fun groupBySize(files: List<FileMeta>): List<List<FileMeta>> =
        files.asSequence()
            .filter { !it.isDirectory && it.sizeBytes >= minSizeBytes }
            .groupBy { it.sizeBytes }
            .filterValues { it.size > 1 }
            .values
            .sortedByDescending { group -> group.first().sizeBytes }
            .toList()

    suspend fun groupByContent(
        files: List<FileMeta>,
        hasher: Md5ContentHasher,
    ): List<List<FileMeta>> = coroutineScope {
        val verified = mutableListOf<List<FileMeta>>()
        for (sizeGroup in groupBySize(files)) {
            val byHash = mutableMapOf<String, MutableList<FileMeta>>()
            val semaphore = Semaphore(4)
            val hashes = sizeGroup.map { meta ->
                launch {
                    semaphore.acquire()
                    try {
                        val file = File(meta.path)
                        val hash = if (file.exists()) hasher.hash(file) else null
                        if (hash != null) synchronized(byHash) {
                            byHash.getOrPut(hash) { mutableListOf() }.add(meta)
                        }
                    } finally {
                        semaphore.release()
                    }
                }
            }
            hashes.forEach { it.join() }
            verified.addAll(byHash.values.filter { it.size > 1 })
        }
        verified
    }

    /**
     * The file that should be preserved in a duplicate group.
     */
    fun pickKeep(group: List<FileMeta>, keepNewest: Boolean = true): FileMeta {
        require(group.isNotEmpty()) { "group must not be empty" }
        return if (keepNewest) {
            group.maxByOrNull { it.lastModified }!!
        } else {
            group.minByOrNull { it.lastModified }!!
        }
    }
}

/**
 * Streaming MD5 content hasher (8 KiB chunks, off the main thread).
 */
class Md5ContentHasher(
    private val dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun hash(file: File): String = withContext(dispatcher) {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }
}
