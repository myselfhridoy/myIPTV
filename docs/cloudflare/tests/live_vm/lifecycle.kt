package androidx.lifecycle
import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
open class AndroidViewModel(val application: Application) {
    internal val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
}
val AndroidViewModel.viewModelScope: CoroutineScope get() = testScope
