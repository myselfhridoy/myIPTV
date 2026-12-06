@file:Suppress("UNUSED_PARAMETER")
package android.net
class Uri private constructor(private val value: String) {
    fun getQueryParameter(key: String): String? = null
    companion object {
        var parses: Int = 0
        fun parse(value: String): Uri { parses++; return Uri(value) }
    }
}
