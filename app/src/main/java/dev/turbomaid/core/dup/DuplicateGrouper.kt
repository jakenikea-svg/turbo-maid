package dev.turbomaid.core.dup

import dev.turbomaid.core.fs.FileMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/** Streams a file through MD5 using 8 KiB chunks, so huge files never load in memory. */
class Md5ContentHasher {

    fun hash(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** One group of byte-identical files (2+ entries). */
data class DuplicateGroup(val hash: String, val files: List<FileMeta>)

/**
 * Two-phase duplicate finder:
 * 1. size pre-filter — files with unique sizes can never be duplicates;
 * 2. MD5 content hashing of the remaining candidates (bounded concurrency).
 */
class DuplicateGrouper(
    private val hasher: Md5ContentHasher = Md5ContentHasher(),
    private val minSizeBytes: Long = 1L,
    private val concurrency: Int = 4,
) {

    suspend fun group(files: List<FileMeta>): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val bySize = files
            .filter { !it.isDirectory && it.sizeBytes >= minSizeBytes }
            .groupBy { it.sizeBytes }
        val candidates = bySize.values.filter { it.size > 1 }.flatten()
        if (candidates.isEmpty()) return@withContext emptyList()

        val gate = Semaphore(concurrency.coerceIn(1, 8))
        val hashed = coroutineScope {
            candidates.map { meta ->
                async {
                    gate.withPermit {
                        runCatching { meta to hasher.hash(File(meta.path)) }.getOrNull()
                    }
                }
            }.awaitAll().filterNotNull()
        }

        hashed
            .groupBy { it.second }
            .filter { it.value.size > 1 }
            .map { (hash, entries) ->
                DuplicateGroup(hash, entries.map { it.first }.sortedByDescending { it.lastModified })
            }
    }

    /** Chooses which duplicate survives deletion; newest by default, oldest otherwise. */
    fun pickKeep(group: DuplicateGroup, keepNewest: Boolean = true): FileMeta =
        if (keepNewest) {
            group.files.maxByOrNull { it.lastModified } ?: group.files.first()
        } else {
            group.files.minByOrNull { it.lastModified } ?: group.files.first()
        }
}
