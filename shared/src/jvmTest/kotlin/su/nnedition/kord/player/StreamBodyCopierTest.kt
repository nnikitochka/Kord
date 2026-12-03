package su.nnedition.kord.player

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class StreamBodyCopierTest {
    @Test
    fun `reports upstream EOF before declared content length`() {
        val output = java.io.ByteArrayOutputStream()
        val error = assertFailsWith<UpstreamTruncatedException> {
            StreamBodyCopier.copy(ByteArrayInputStream(byteArrayOf(1, 2, 3)), output, 4)
        }
        assertEquals(3L, error.bytesCopied)
        assertEquals(4L, error.expectedBytes)
        assertEquals(3, output.size())
    }

    @Test
    fun `reports output write failure as downstream close`() {
        val output = object : OutputStream() {
            override fun write(value: Int) { throw IOException("closed") }
            override fun write(bytes: ByteArray, offset: Int, length: Int) { throw IOException("closed") }
        }
        assertFailsWith<DownstreamClosedException> {
            StreamBodyCopier.copy(ByteArrayInputStream(byteArrayOf(1)), output, 1)
        }
    }
}
