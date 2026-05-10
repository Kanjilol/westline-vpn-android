package io.nekohasekai.sfa.compose.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CoreSettingsUiState(
    val disableDeprecatedWarnings: Boolean = false,
)

class CoreSettingsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(loadCoreSettingsUiState())
    val uiState: StateFlow<CoreSettingsUiState> = _uiState.asStateFlow()

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = loadCoreSettingsUiState()
        }
    }

    fun setDisableDeprecatedWarnings(enabled: Boolean) {
        _uiState.update {
            it.copy(disableDeprecatedWarnings = enabled)
        }
        viewModelScope.launch(Dispatchers.IO) {
            Settings.disableDeprecatedWarnings = enabled
        }
    }
}

internal fun resolveCoreSettingsUiState(
    disableDeprecatedWarnings: Boolean,
): CoreSettingsUiState =
    CoreSettingsUiState(
        disableDeprecatedWarnings = disableDeprecatedWarnings,
    )

private fun loadCoreSettingsUiState(): CoreSettingsUiState =
    resolveCoreSettingsUiState(
        disableDeprecatedWarnings = Settings.disableDeprecatedWarnings,
    )
