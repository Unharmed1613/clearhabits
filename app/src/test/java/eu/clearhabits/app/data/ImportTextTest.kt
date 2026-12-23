package eu.clearhabits.app.data

import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportTextTest {
    /** [start], then blanks up to [size] bytes; counts what is taken from it. */
    private class Source(private val start: ByteArray, private val size: Int) : InputStream() {
        var taken = 0
        override fun read(): Int = when {
            taken >= size -> -1
            taken < start.size -> start[taken++].toInt() and 0xFF
            else -> ' '.code.also { taken++ }
        }
    }

    private fun source(start: String, size: Int) = Source(start.toByteArray(), size)

    @Test
    fun aFileUpToTheLimitIsReadAndALargerOneIsNot() {
        assertEquals(MAX_IMPORT_BYTES, source("{}", MAX_IMPORT_BYTES).textOfObject()?.length)
        assertNull(source("{}", MAX_IMPORT_BYTES + 1).textOfObject())
    }

    @Test
    fun aPhotoIsToldByItsFirstBytes() {
        val photo = Source(byteArrayOf(-1, -40, -1, -32), MAX_IMPORT_BYTES)
        assertNull(photo.textOfObject())
        assertTrue("${photo.taken}", photo.taken <= 64 * 1024)
    }

    @Test
    fun aByteOrderMarkAndBlanksMayComeFirst() {
        assertEquals("\uFEFF\n {}", source("\uFEFF\n {}", 7).textOfObject())
    }
}
