package com.lu4p.fokuslauncher.ui.rss

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lu4p.fokuslauncher.rss.RssArticle
import com.lu4p.fokuslauncher.rss.RssFeedSource
import com.lu4p.fokuslauncher.rss.RssPresetFeed
import com.lu4p.fokuslauncher.rss.RssRepository
import com.lu4p.fokuslauncher.rss.RssSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

const val RSS_FILTER_BOOKMARKS = "__bookmarks__"

data class RssFeedUiState(
    val settings: RssSettings = RssSettings(),
    val articles: List<RssArticle> = emptyList(),
    val selectedFilterId: String? = null,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val isAddingFeed: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val previewArticle: RssArticle? = null,
) {
    val unreadCount: Int
        get() = articles.count { it.id !in settings.readArticleIds }

    val visibleArticles: List<RssArticle>
        get() {
            val base =
                if (selectedFilterId == RSS_FILTER_BOOKMARKS) {
                    settings.bookmarkedArticles
                } else {
                    articles.filter { article ->
                        (selectedFilterId == null || article.sourceId == selectedFilterId) &&
                            (!settings.hideReadArticles || article.id !in settings.readArticleIds)
                    }
                }
            val q = searchQuery.trim()
            if (q.isEmpty()) return base
            return base.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.summary.contains(q, ignoreCase = true) ||
                    it.sourceTitle.contains(q, ignoreCase = true)
            }
        }
}

private data class RssLocalControls(
    val selectedFilterId: String? = null,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val isAddingFeed: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val previewArticle: RssArticle? = null,
)

@HiltViewModel
class RssFeedViewModel @Inject constructor(
    private val repository: RssRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(RssLocalControls())

    val uiState: StateFlow<RssFeedUiState> =
        combine(repository.settingsFlow, repository.articles, controls) { settings, articles, ctrl ->
            RssFeedUiState(
                settings = settings,
                articles = articles,
                selectedFilterId = ctrl.selectedFilterId,
                searchQuery = ctrl.searchQuery,
                isRefreshing = ctrl.isRefreshing,
                isAddingFeed = ctrl.isAddingFeed,
                errorMessage = ctrl.errorMessage,
                statusMessage = ctrl.statusMessage,
                previewArticle = ctrl.previewArticle,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = RssFeedUiState(),
        )

    init {
        viewModelScope.launch {
            repository.loadCachedArticles()
        }
    }

    fun onOpened() {
        viewModelScope.launch {
            repository.loadCachedArticles()
            refreshInternal(force = false)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            refreshInternal(force = true)
        }
    }

    private suspend fun refreshInternal(force: Boolean) {
        if (controls.value.isRefreshing) return
        controls.update { it.copy(isRefreshing = true, errorMessage = null) }
        val outcome = repository.refreshAllFeeds(force = force)
        val err =
            if (outcome.failedFeedTitles.isNotEmpty() && force) {
                "Could not reach: ${outcome.failedFeedTitles.joinToString()}"
            } else {
                null
            }
        controls.update { it.copy(isRefreshing = false, errorMessage = err) }
    }

    fun selectFilter(filterId: String?) {
        controls.update { it.copy(selectedFilterId = filterId) }
    }

    fun setSearchQuery(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun onArticleTapped(article: RssArticle, openInBrowser: (String) -> Unit) {
        viewModelScope.launch {
            repository.markArticleRead(article.id)
        }
        if (uiState.value.settings.openInReaderPreview) {
            controls.update { it.copy(previewArticle = article) }
        } else if (article.link.isNotBlank()) {
            openInBrowser(article.link)
        }
    }

    fun dismissPreview() {
        controls.update { it.copy(previewArticle = null) }
    }

    fun toggleBookmark(article: RssArticle) {
        viewModelScope.launch {
            repository.toggleBookmark(article)
        }
    }

    fun addFeed(rawUrl: String, customTitle: String? = null) {
        if (controls.value.isAddingFeed) return
        viewModelScope.launch {
            controls.update { it.copy(isAddingFeed = true, errorMessage = null, statusMessage = null) }
            val result = repository.addFeedByUrl(rawUrl, customTitle)
            result.fold(
                onSuccess = { feed ->
                    controls.update {
                        it.copy(
                            isAddingFeed = false,
                            statusMessage = "Added ${feed.title}",
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isAddingFeed = false,
                            errorMessage = err.message ?: "Could not add feed",
                        )
                    }
                },
            )
        }
    }

    fun addPreset(preset: RssPresetFeed) {
        if (controls.value.isAddingFeed) return
        viewModelScope.launch {
            controls.update { it.copy(isAddingFeed = true, errorMessage = null, statusMessage = null) }
            val result = repository.addPresetFeed(preset)
            result.fold(
                onSuccess = { feed ->
                    controls.update {
                        it.copy(isAddingFeed = false, statusMessage = "Added ${feed.title}")
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isAddingFeed = false,
                            errorMessage = err.message ?: "Could not add ${preset.title}",
                        )
                    }
                },
            )
        }
    }

    fun toggleFeedEnabled(feed: RssFeedSource, enabled: Boolean) {
        viewModelScope.launch { repository.toggleFeedEnabled(feed.id, enabled) }
    }

    fun renameFeed(feed: RssFeedSource, newTitle: String) {
        viewModelScope.launch { repository.renameFeed(feed.id, newTitle) }
    }

    fun removeFeed(feed: RssFeedSource) {
        viewModelScope.launch {
            if (controls.value.selectedFilterId == feed.id) {
                controls.update { it.copy(selectedFilterId = null) }
            }
            repository.removeFeed(feed.id)
        }
    }

    fun importOpml(xml: String) {
        viewModelScope.launch {
            controls.update { it.copy(isRefreshing = true, errorMessage = null, statusMessage = null) }
            val result = repository.importOpml(xml)
            result.fold(
                onSuccess = { addedCount ->
                    controls.update {
                        it.copy(
                            isRefreshing = false,
                            statusMessage = if (addedCount == 0) "All OPML feeds already subscribed" else "Imported $addedCount feeds",
                        )
                    }
                },
                onFailure = { err ->
                    controls.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = err.message ?: "Could not import OPML",
                        )
                    }
                },
            )
        }
    }

    suspend fun exportOpml(): String = repository.exportOpml()

    fun setShowSummaries(enabled: Boolean) {
        viewModelScope.launch { repository.setShowSummaries(enabled) }
    }

    fun setShowImages(enabled: Boolean) {
        viewModelScope.launch { repository.setShowImages(enabled) }
    }

    fun markAllVisibleRead() {
        val unreadIds = uiState.value.visibleArticles
            .filter { it.id !in uiState.value.settings.readArticleIds }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markArticlesRead(unreadIds)
            controls.update { it.copy(statusMessage = "Marked ${unreadIds.size} as read") }
        }
    }

    fun setHideReadArticles(enabled: Boolean) {
        viewModelScope.launch { repository.setHideReadArticles(enabled) }
    }

    fun setOpenInReaderPreview(enabled: Boolean) {
        viewModelScope.launch { repository.setOpenInReaderPreview(enabled) }
    }

    fun clearReadHistory() {
        viewModelScope.launch {
            repository.clearReadHistory()
            controls.update { it.copy(statusMessage = "Cleared read history") }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            controls.update { it.copy(statusMessage = "Cleared cached articles") }
        }
    }

    fun clearMessages() {
        controls.update { it.copy(errorMessage = null, statusMessage = null) }
    }
}
