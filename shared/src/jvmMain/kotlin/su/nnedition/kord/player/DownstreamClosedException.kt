package su.nnedition.kord.player

import java.io.IOException

/** Marks a local player closing its request, which is distinct from an upstream stream failure. */
internal class DownstreamClosedException(val bytesCopied: Long, cause: IOException) : IOException(cause)
