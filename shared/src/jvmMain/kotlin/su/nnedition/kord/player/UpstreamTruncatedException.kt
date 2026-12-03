package su.nnedition.kord.player

import java.io.IOException

/** The upstream body ended before its declared Content-Length. */
internal class UpstreamTruncatedException(
    val bytesCopied: Long,
    val expectedBytes: Long,
) : IOException("Upstream ended after $bytesCopied of $expectedBytes bytes")
