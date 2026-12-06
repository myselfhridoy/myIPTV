package android.content
import android.net.Uri
import java.io.InputStream
open class Context { val contentResolver = ContentResolver() }
class ContentResolver { fun openInputStream(uri: Uri): InputStream? = null }
