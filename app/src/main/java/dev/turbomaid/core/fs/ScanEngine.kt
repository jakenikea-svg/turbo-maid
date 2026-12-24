package dev.turbomaid.core.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/**
 * One scanned filesystem entry.
 */
data class FileMeta(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
) {
    val parentPath: String
        get() = path.substringBeforeLast('/', missingDelimiterValue = "")
}

/**
 * Parallel filesystem walker.
 *
 * A work-queue of directories is drained by N worker coroutines. The [pending]
 * counter tracks every entry that is queued or currently being processed, so a
 * worker only exits when the queue is empty AND nothing is in flight. That
 * prevents the classic premature-exit bug where one worker finishes while
 * another is still expanding a directory.
 */
class ScanEngine(
    private val dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    private val threads: Int = defaultThreadCount(),
) {

    suspend fun walk(
        roots: List<File>,
        filter: (File) -> Boolean = { true },
    ): List<FileMeta> = coroutineScope {
        val queue = ConcurrentLinkedQueue<File>()
        val results = ConcurrentLinkedQueue<FileMeta>()
        val pending = AtomicInteger(0)

        for (root in roots) {
            if (filter(root) && root.exists()) {
                pending.incrementAndGet()
                queue.add(root)
            }
        }

        val workers = (1..maxOf(1, threads)).map {
            launch(dispatcher) {
                while (true) {
                    val current = queue.poll()
                    if (current == null) {
                        if (pending.get() == 0) break
                        yield()
                        continue
                    }
                    process(current, filter, queue, results, pending)
                    yield()
                }
            }
        }
        workers.forEach { it.join() }
        results.toList()
    }

    private fun process(
        current: File,
        filter: (File) -> Boolean,
        queue: ConcurrentLinkedQueue<File>,
        results: ConcurrentLinkedQueue<FileMeta>,
        pending: AtomicInteger,
    ) {
        try {
            val children = if (current.isDirectory) current.listFiles() else null
            results.add(
                FileMeta(
                    path = current.absolutePath,
                    name = current.name.ifEmpty { current.absolutePath },
                    sizeBytes = if (current.isDirectory) 0L else try { current.length() } catch (_: Exception) { 0L },
                    lastModified = try { current.lastModified() } catch (_: Exception) { 0L },
                    isDirectory = current.isDirectory,
                ),
            )
            if (children != null) {
                for (child in children) {
                    if (filter(child)) {
                        pending.incrementAndGet()
                        queue.add(child)
                    }
                }
            }
        } catch (_: IOException) {
            // unreadable entry: record nothing extra, still count it as done
        } finally {
            pending.decrementAndGet()
        }
    }

    companion object {
        fun defaultThreadCount(): Int =
            Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
    }
}
