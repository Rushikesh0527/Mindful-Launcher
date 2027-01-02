package com.lu4p.fokuslauncher.ui.rss

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lu4p.fokuslauncher.rss.DailyDigestData
import com.lu4p.fokuslauncher.rss.DailyDigestRepository
import com.lu4p.fokuslauncher.rss.DigestCategory
import com.lu4p.fokuslauncher.rss.DigestItem
import com.lu4p.fokuslauncher.rss.RssRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DailyDigestUiState(
    val categories: List<DigestCategory> = emptyList(),
    val digest: DailyDigestData = DailyDigestData(),
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

private data class DigestControls(
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class DailyDigestViewModel @Inject constructor(
    private val digestRepository: DailyDigestRepository,
    private val rssRepository: RssRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(DigestControls())

    val uiState: StateFlow<DailyDigestUiState> =
        combine(
            digestRepository.categoriesFlow,
            digestRepository.digest,
            controls,
        ) { categories, digest, ctrl ->
            DailyDigestUiState(
                categories = categories,
                digest = digest,
                isLoading = ctrl.isLoading,
                isMutating = ctrl.isMutating,
                errorMessage = ctrl.errorMessage,
                statusMessage = ctrl.statusMessage,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DailyDigestUiState(),
        )

    init {
        viewModelScope.launch {
            digestRepository.loadCachedDigest()
        }
    }

    fun onOpened() {
        viewModelScope.launch {
            digestRepository.loadCachedDigest()
            refreshInternal(force = false)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            refreshInternal(force = true)
        }
    }

    private suspend fun refreshInternal(force: Boolean) {
        if (controls.value.isLoading) return
        controls.update { it.copy(isLoading = true, errorMessage = null) }
        val result = digestRepository.refreshDigest(force = force)
        result.fold(
            onSuccess = {
                controls.update { it.copy(isLoading = false) }
            },
            onFailure = { err ->
                controls.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Could not load Daily Digest",
                    )
                }
            },
        )
    }

    fun toggleBookmark(item: DigestItem) {
        viewModelScope.launch {
            rssRepository.toggleBookmark(item.toRssArticle())
        }
    }

    fun toggleCategory(categoryId: String, enabled: Boolean) {
        viewModelScope.launch {
            digestRepository.toggleCategoryEnabled(categoryId, enabled)
        }
    }

    fun setCategoryCount(categoryId: String, count: Int) {
        viewModelScope.launch {
            digestRepository.setCategoryCount(categoryId, count)
        }
    }

    fun addPresetCategory(preset: DigestCategory) {
        viewModelScope.launch {
            digestRepository.addPresetCategory(preset)
            controls.update { it.copy(statusMessage = "Added ${preset.name}") }
        }
    }

    fun addCustomCategory(
        name: String,
        emoji: String,
        count: Int,
        feedUrls: List<String>,
    ) {
        if (controls.value.isMutating) return
        viewModelScope.launch {
            controls.update { it.copy(isMutating = true, errorMessage = null, statusMessage = null) }
            val result = digestRepository.addCustomCategory(name, emoji, count, feedUrls)
            result.fold(
                onSuccess = { cat ->
                    controls.update {
                        it.copy(isMutating = false, statusMessage = "Created ${cat.name}")
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = err.message ?: "Could not create category",
                        )
                    }
                },
            )
        }
    }

    fun addFeedToCategory(categoryId: String, url: String) {
        if (controls.value.isMutating) return
        viewModelScope.launch {
            controls.update { it.copy(isMutating = true, errorMessage = null, statusMessage = null) }
            val result = digestRepository.addFeedToCategory(categoryId, url)
            result.fold(
                onSuccess = { feed ->
                    controls.update {
                        it.copy(isMutating = false, statusMessage = "Added ${feed.title}")
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = err.message ?: "Could not add feed",
                        )
                    }
                },
            )
        }
    }

    fun removeFeedFromCategory(categoryId: String, feedId: String) {
        viewModelScope.launch {
            digestRepository.removeFeedFromCategory(categoryId, feedId)
        }
    }

    fun removeCategory(categoryId: String) {
        viewModelScope.launch {
            digestRepository.removeCategory(categoryId)
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            digestRepository.resetToDefaults()
            controls.update { it.copy(statusMessage = "Reset to Global + India (3 each)") }
        }
    }

    fun clearMessages() {
        controls.update { it.copy(errorMessage = null, statusMessage = null) }
    }
}
