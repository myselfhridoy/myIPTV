package android.content
open class Context {
    val applicationContext: Context get() = this
    fun getSharedPreferences(name: String, mode: Int): SharedPreferences = SharedPreferences()
    companion object { const val MODE_PRIVATE = 0 }
}
class SharedPreferences {
    fun getBoolean(key: String, defValue: Boolean) = defValue
    fun getString(key: String, defValue: String?): String? = defValue
    fun getStringSet(key: String, defValue: Set<String>?): Set<String>? = defValue
    fun edit() = Editor()
}
class Editor {
    fun putString(key: String, value: String?) = this
    fun putBoolean(key: String, value: Boolean) = this
    fun putStringSet(key: String, value: Set<String>?) = this
    fun remove(key: String) = this
    fun apply() {}
}
