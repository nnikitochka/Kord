package su.nnedition.kord.player

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Copies an upstream body while distinguishing an upstream short read from a client disconnect. */
internal object StreamBodyCopier {
    fun copy(input: InputStream, output: OutputStream, expectedBytes: Long): Long {
        val buffer = ByteArray(64 * 1024)
        var copied = 0L
        while (expectedBytes < 0 || copied < expectedBytes) {
            val requested = if (expectedBytes < 0) buffer.size else minOf(buffer.size.toLong(), expectedBytes - copied).toInt()
            val read = try {
                input.read(buffer, 0, requested)
            } catch (error: IOException) {
                throw error
            }
            if (read < 0) break
            try {
                output.write(buffer, 0, read)
            } catch (error: IOException) {
                throw DownstreamClosedException(copied, error)
            }
            copied += read
        }
        if (expectedBytes >= 0 && copied < expectedBytes) {
            throw UpstreamTruncatedException(copied, expectedBytes)
        }
        return copied
    }
}
