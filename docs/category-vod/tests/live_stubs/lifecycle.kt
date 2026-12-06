package androidx.lifecycle
import kotlinx.coroutines.CoroutineScope
open class ViewModel
open class AndroidViewModel(application: android.app.Application): ViewModel()
object TestScopes { lateinit var scope: CoroutineScope }
val ViewModel.viewModelScope: CoroutineScope get() = TestScopes.scope
