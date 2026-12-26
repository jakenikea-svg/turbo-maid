package dev.turbomaid

import java.io.File
import java.io.RandomAccessFile

/**
 * Test-only filesystem helpers. Top-level extension functions so test classes
 * can import them directly: `import dev.turbomaid.touch`.
 */

/** Creates a file of [size] bytes (sparse zero-fill) or with exact text [content]. */
fun File.touch(name: String, size: Long = 0L, content: String? = null): File {
    val file = File(this, name)
    file.parentFile?.mkdirs()
    if (content != null) {
        file.writeText(content)
    } else {
        RandomAccessFile(file, "rw").use { it.setLength(size) }
    }
    return file
}

/** Creates a directory, runs [block] inside it, returns the directory. */
fun File.mkdir(name: String, block: File.() -> Unit = {}): File {
    val dir = File(this, name)
    dir.mkdirs()
    dir.block()
    return dir
}
