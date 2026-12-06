package android.net
import java.net.URI
import java.net.URLDecoder
class Uri private constructor(private val value: String) {
    private val uri = URI(value)
    val scheme: String? get() = uri.scheme
    val authority: String? get() = uri.rawAuthority
    val path: String? get() = uri.path
    val encodedQuery: String? get() = uri.rawQuery
    val query: String? get() = uri.query
    fun getQueryParameter(name: String): String? {
        val query = try { URI(value).rawQuery } catch (_: Exception) { null } ?: return null
        return query.split('&').mapNotNull {
            val i = it.indexOf('=')
            if (i < 0) null else URLDecoder.decode(it.substring(0, i), "UTF-8") to URLDecoder.decode(it.substring(i + 1), "UTF-8")
        }.firstOrNull { it.first == name }?.second
    }
    companion object { fun parse(s: String) = Uri(s) }
}
