package dev.turbomaid.core.fs

import org.junit.Assert.assertEquals
import org.junit.Test

class SizeFormatterTest {

    @Test
    fun `bytes under one KB stay plain`() {
        assertEquals("512 B", SizeFormatter.format(512L))
    }

    @Test
    fun `zero bytes format as zero`() {
        assertEquals("0 B", SizeFormatter.format(0L))
    }

    @Test
    fun `exactly 1024 bytes becomes one KB`() {
        assertEquals("1.0 KB", SizeFormatter.format(1024L))
    }

    @Test
    fun `kilobytes keep one decimal`() {
        assertEquals("1.5 KB", SizeFormatter.format(1536L))
    }

    @Test
    fun `megabytes keep one decimal`() {
        assertEquals("2.0 MB", SizeFormatter.format(2097152L))
    }

    @Test
    fun `gigabytes keep one decimal`() {
        assertEquals("1.0 GB", SizeFormatter.format(1073741824L))
    }

    @Test
    fun `values at ten or more units drop the decimal`() {
        assertEquals("10 MB", SizeFormatter.format(10485760L))
    }

    @Test
    fun `negative input is unknown and rates carry the suffix`() {
        assertEquals("?", SizeFormatter.format(-1L))
        assertEquals("2.0 KB/s", SizeFormatter.formatRate(2048L))
        assertEquals("?", SizeFormatter.formatRate(-5L))
    }
}
