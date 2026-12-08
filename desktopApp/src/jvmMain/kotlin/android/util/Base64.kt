package android.util

/**
 * JVM stand-in for Android's `android.util.Base64`.
 *
 * CloudStream extensions are compiled against the Android SDK, so a plugin that
 * touches this class fails to initialize on desktop with
 * `NoClassDefFoundError: android/util/Base64` (observed live for
 * MovieBoxProvider v55). The flags mirror Android's public constants and are
 * mapped onto java.util.Base64; decoding is deliberately tolerant so data from
 * either alphabet (standard or URL-safe, padded or not) round-trips.
 */
object Base64 {
    const val DEFAULT: Int = 0
    const val NO_PADDING: Int = 1
    const val NO_WRAP: Int = 2
    const val CRLF: Int = 4
    const val URL_SAFE: Int = 8
    const val NO_CLOSE: Int = 16

    private fun encoder(flags: Int): java.util.Base64.Encoder {
        val base = if (flags and URL_SAFE != 0) {
            java.util.Base64.getUrlEncoder()
        } else {
            java.util.Base64.getEncoder()
        }
        return if (flags and NO_PADDING != 0) base.withoutPadding() else base
    }

    /** Android returns a fresh array; java.util.Base64 never wraps, so NO_WRAP/CRLF need no work. */
    @JvmStatic
    fun encode(input: ByteArray, flags: Int): ByteArray = encoder(flags).encode(input)

    @JvmStatic
    fun encode(input: ByteArray, offset: Int, len: Int, flags: Int): ByteArray =
        encoder(flags).encode(input.copyOfRange(offset, offset + len))

    @JvmStatic
    fun encodeToString(input: ByteArray, flags: Int): String = encoder(flags).encodeToString(input)

    @JvmStatic
    fun encodeToString(input: ByteArray, offset: Int, len: Int, flags: Int): String =
        encoder(flags).encodeToString(input.copyOfRange(offset, offset + len))

    @JvmStatic
    fun decode(str: String, flags: Int): ByteArray = decode(str.toByteArray(), flags)

    @JvmStatic
    fun decode(input: ByteArray, flags: Int): ByteArray = decode(input, 0, input.size, flags)

    @JvmStatic
    fun decode(input: ByteArray, offset: Int, len: Int, flags: Int): ByteArray {
        val clean = String(input, offset, len, Charsets.ISO_8859_1)
            .filterNot { it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        val normalized = clean.replace('-', '+').replace('_', '/')
        val padded = when (normalized.length % 4) {
            2 -> "$normalized=="
            3 -> "$normalized="
            else -> normalized
        }
        return runCatching { java.util.Base64.getDecoder().decode(padded) }
            .recoverCatching { java.util.Base64.getMimeDecoder().decode(normalized) }
            .getOrElse { throw IllegalArgumentException("Bad base64 input") }
    }
}
