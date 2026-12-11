package com.lu4p.fokuslauncher.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lu4p.fokuslauncher.search.AiProviderType
import com.lu4p.fokuslauncher.search.GlobalSearchPreferences
import com.lu4p.fokuslauncher.search.GlobalSearchSettings
import com.lu4p.fokuslauncher.search.WebSearchEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GlobalSearchSettingsViewModel @Inject constructor(
    private val preferences: GlobalSearchPreferences,
) : ViewModel() {

    val uiState: StateFlow<GlobalSearchSettings> =
        preferences.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GlobalSearchSettings(),
        )

    fun setContactsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setContactsEnabled(enabled) }
    }

    fun setFilesEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setFilesEnabled(enabled) }
    }

    fun setWebsitesEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setWebsitesEnabled(enabled) }
    }

    fun setToolsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setToolsEnabled(enabled) }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAiEnabled(enabled) }
    }

    fun setSettingsSearchEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setSettingsSearchEnabled(enabled) }
    }

    fun setShowAtAGlance(enabled: Boolean) {
        viewModelScope.launch { preferences.setShowAtAGlance(enabled) }
    }

    fun setWebSearchEngine(engine: WebSearchEngine) {
        viewModelScope.launch { preferences.setWebSearchEngine(engine) }
    }

    fun setAiProvider(provider: AiProviderType) {
        viewModelScope.launch { preferences.setAiProvider(provider) }
    }

    fun setAiApiKey(apiKey: String) {
        viewModelScope.launch { preferences.setAiApiKey(apiKey) }
    }

    fun setAiModel(model: String) {
        viewModelScope.launch { preferences.setAiModel(model) }
    }

    fun setAiBaseUrl(baseUrl: String) {
        viewModelScope.launch { preferences.setAiBaseUrl(baseUrl) }
    }
}
