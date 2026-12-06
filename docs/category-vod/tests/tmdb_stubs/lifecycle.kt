package androidx.lifecycle
import kotlinx.coroutines.CoroutineScope
open class ViewModel
object TestScopes { lateinit var scope: CoroutineScope }
val ViewModel.viewModelScope: CoroutineScope get() = TestScopes.scope
