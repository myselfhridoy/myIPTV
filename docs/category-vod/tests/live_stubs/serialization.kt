package kotlinx.serialization
@Target(AnnotationTarget.CLASS)
annotation class Serializable
inline fun <reified T> kotlinx.serialization.json.Json.encodeToString(value: T): String = "{}"
