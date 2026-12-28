package dev.turbomaid.core.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/** Lightweight snapshot of one file (or directory) found during a scan. */
data class FileMeta(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val parentPath: String,
)

/**
 * Multi-threaded filesystem walker.
 *
 * Uses a shared work queue plus an atomic [pending] counter so workers never
 * exit while a sibling worker might still expand a directory into more work.
 */
class ScanEngine(private val parallelism: Int = 4) {

    private val workers: Int = parallelism.coerceIn(2, 8)

    suspend fun walk(
        roots: List<File>,
        filter: (File) -> Boolean = { true },
    ): List<FileMeta> = coroutineScope {
        if (roots.isEmpty()) return@coroutineScope emptyList()

        val queue = ConcurrentLinkedQueue<File>()
        val pending = AtomicInteger(0)
        roots.forEach { root ->
            if (root.exists()) {
                queue.add(root)
                pending.incrementAndGet()
            }
        }
        val metas = Collections.synchronizedList(mutableListOf<FileMeta>())
        val dispatcher = Dispatchers.IO.limitedParallelism(workers)

        val jobs = List(workers) {
            launch(dispatcher) {
                while (true) {
                    val current = queue.poll()
                    if (current == null) {
                        if (pending.get() == 0) return@launch
                        delay(1)
                        continue
                    }
                    if (current.isFile) {
                        if (filter(current)) metas.add(current.toMeta())
                    } else if (current.isDirectory) {
                        val children = current.listFiles().orEmpty()
                        for (child in children) {
                            if (child.isDirectory) {
                                if (Files.isSymbolicLink(child.toPath())) continue
                                // Directory metas are emitted too: the analyzer treemap
                                // needs folder tiles, not just leaves.
                                metas.add(child.toMeta())
                                queue.add(child)
                                pending.incrementAndGet()
                            } else if (filter(child)) {
                                metas.add(child.toMeta())
                            }
                        }
                    }
                    if (pending.decrementAndGet() == 0) return@launch
                }
            }
        }
        jobs.joinAll()
        metas.toList()
    }

    private fun File.toMeta(): FileMeta = FileMeta(
        path = absolutePath,
        name = name,
        sizeBytes = if (isFile) length() else 0L,
        lastModified = lastModified(),
        isDirectory = isDirectory,
        parentPath = parent ?: "",
    )
}
