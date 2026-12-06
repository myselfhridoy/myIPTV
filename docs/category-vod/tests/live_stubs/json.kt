package kotlinx.serialization.json
class Json(builder: Builder.() -> Unit) {
    class Builder { var ignoreUnknownKeys=false; var isLenient=false; var encodeDefaults=false }
    init { Builder().builder() }
    inline fun <reified T> decodeFromString(text: String): T = error("stub")
}
