package app.lifeback

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.lifeback.data.Report
import app.lifeback.data.UsageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UiState {
    /** [showHelp]: the user went to Settings and came back without access, so show the step-by-step help. */
    data class NeedsAccess(val showHelp: Boolean) : UiState
    data object Loading : UiState
    data object Empty : UiState
    data class Ready(val report: Report) : UiState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val repo = UsageRepository(app)

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var askedForAccess = false

    fun requestAccess() {
        askedForAccess = true
        repo.openUsageAccessSettings()
    }

    /** Called on every resume, so the report appears as soon as the user comes back from Settings. */
    fun refresh(force: Boolean = false) {
        if (!repo.hasUsageAccess()) {
            _state.value = UiState.NeedsAccess(showHelp = askedForAccess)
            return
        }
        if (!force && _state.value is UiState.Ready) return
        _state.value = UiState.Loading
        viewModelScope.launch {
            val report = runCatching { repo.loadReport() }.getOrNull()
            _state.value = if (report == null || report.totalMs <= 0) UiState.Empty else UiState.Ready(report)
        }
    }
}
