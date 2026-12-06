@file:Suppress("UNUSED_PARAMETER")
package android.util
object Log { fun d(tag: String, message: String) = 0; fun w(tag: String, message: String) = 0 }
object Base64 { const val DEFAULT = 0; fun decode(input: String, flags: Int): ByteArray = java.util.Base64.getDecoder().decode(input) }
