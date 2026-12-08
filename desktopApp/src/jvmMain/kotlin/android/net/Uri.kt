package android.net

/**
 * JVM stand-in for Android's `android.net.Uri`.
 *
 * The previous stub only implemented `parse()` and returned an empty object, so
 * any extension that read a component crashed at runtime with
 * `NoSuchMethodError: android.net.Uri.getPath()` (observed live for
 * MovieBoxProvider v55, whose search and main page both call it). This wraps
 * java.net.URI, keeps the original string intact, and never throws from
 * `parse()` the way Android does not.
 */
open class Uri internal constructor(private val raw: String) {

    private val parsed: java.net.URI? = runCatching { java.net.URI(raw) }.getOrNull()

    companion object {
        @JvmStatic
        fun parse(uriString: String): Uri = Uri(uriString)

        @JvmStatic
        fun fromFile(path: String): Uri = parse("file://${path.replace('\\', '/')}")

        @JvmStatic
        fun withAppendedPath(baseUri: Uri, pathSegment: String): Uri =
            parse(baseUri.raw.trimEnd('/') + "/" + pathSegment)

        @JvmStatic
        fun encode(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

        @JvmStatic
        fun decode(s: String): String = java.net.URLDecoder.decode(s, "UTF-8")
    }

    fun getScheme(): String? = parsed?.scheme

    fun getHost(): String? = parsed?.host

    fun getAuthority(): String? = parsed?.authority

    fun getPort(): Int = parsed?.port ?: -1

    fun getPath(): String? {
        parsed?.path?.takeIf { it.isNotEmpty() }?.let { return it }
        // Malformed-but-common inputs (spaces, unescaped brackets): strip the
        // query/fragment so callers still get a usable path.
        return raw.substringBefore('?').substringBefore('#').takeIf { it.isNotEmpty() }
    }

    fun getQuery(): String? = parsed?.query ?: raw.substringAfter('?', "").substringBefore('#').takeIf { it.isNotEmpty() }

    fun getFragment(): String? = parsed?.fragment

    fun isAbsolute(): Boolean = parsed?.isAbsolute == true

    fun isHierarchical(): Boolean = parsed?.isOpaque != true

    fun getLastPathSegment(): String? = getPath()?.trimEnd('/')?.substringAfterLast('/', "")

    fun getPathSegments(): List<String> =
        getPath()?.split('/')?.filter { it.isNotEmpty() } ?: emptyList()

    fun getQueryParameterNames(): Set<String> {
        val query = getQuery() ?: return emptySet()
        return query.split('&').mapNotNull { it.substringBefore('=').takeIf(String::isNotEmpty) }
            .map { runCatching { decode(it) }.getOrDefault(it) }
            .toSet()
    }

    fun getQueryParameters(key: String): List<String> {
        val query = getQuery() ?: return emptyList()
        return query.split('&').mapNotNull { pair ->
            val name = pair.substringBefore('=')
            if (runCatching { decode(name) }.getOrDefault(name) != key) return@mapNotNull null
            val value = pair.substringAfter('=', "")
            runCatching { decode(value) }.getOrDefault(value)
        }
    }

    fun getQueryParameter(key: String): String? = getQueryParameters(key).firstOrNull()

    override fun toString(): String = raw

    override fun equals(other: Any?): Boolean = other is Uri && other.raw == raw

    override fun hashCode(): Int = raw.hashCode()
}
