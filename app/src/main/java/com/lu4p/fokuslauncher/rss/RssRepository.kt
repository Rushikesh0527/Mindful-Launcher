package com.lu4p.fokuslauncher.rss

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class RssRefreshOutcome(
    val articles: List<RssArticle>,
    val failedFeedTitles: List<String>,
)

@Singleton
class RssRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: RssPreferences,
) {
    private val refreshMutex = Mutex()
    private val cacheFile: File
        get() = File(context.cacheDir, CACHE_FILE_NAME)

    private val _articles = MutableStateFlow<List<RssArticle>>(emptyList())
    val articles: StateFlow<List<RssArticle>> = _articles.asStateFlow()

    val settingsFlow: Flow<RssSettings> = preferences.settingsFlow

    suspend fun loadCachedArticles() {
        withContext(Dispatchers.IO) {
            if (_articles.value.isNotEmpty()) return@withContext
            val file = cacheFile
            if (!file.isFile) return@withContext
            val decoded = runCatching { RssPreferences.decodeArticles(file.readText()) }.getOrDefault(emptyList())
            if (decoded.isNotEmpty()) {
                _articles.value = sortArticles(decoded)
            }
        }
    }

    suspend fun refreshAllFeeds(force: Boolean = false): RssRefreshOutcome = refreshMutex.withLock {
        val settings = preferences.settingsFlow.first()
        val enabledFeeds = settings.feeds.filter { it.enabled }
        if (enabledFeeds.isEmpty()) {
            _articles.value = emptyList()
            saveArticlesToCache(emptyList())
            return RssRefreshOutcome(emptyList(), emptyList())
        }

        val now = System.currentTimeMillis()
        if (!force &&
            _articles.value.isNotEmpty() &&
            now - settings.lastRefreshMillis < STALE_THRESHOLD_MS
        ) {
            return RssRefreshOutcome(_articles.value, emptyList())
        }

        val results = withContext(Dispatchers.IO) {
            coroutineScope {
                enabledFeeds.map { feed ->
                    async {
                        feed to runCatching { fetchAndParseFeed(feed) }
                    }
                }.awaitAll()
            }
        }

        val previousBySource = _articles.value.groupBy { it.sourceId }
        val merged = mutableListOf<RssArticle>()
        val failedTitles = mutableListOf<String>()
        var feedsUpdated = false
        val updatedFeeds = settings.feeds.toMutableList()

        for ((feed, result) in results) {
            result.fold(
                onSuccess = { parsed ->
                    val capped = parsed.articles.take(MAX_ARTICLES_PER_FEED)
                    merged += capped
                    if (parsed.feedTitle.isNotBlank() && feed.title == feed.url) {
                        val idx = updatedFeeds.indexOfFirst { it.id == feed.id }
                        if (idx >= 0) {
                            updatedFeeds[idx] = updatedFeeds[idx].copy(title = parsed.feedTitle)
                            feedsUpdated = true
                        }
                    }
                },
                onFailure = {
                    failedTitles += feed.title
                    merged += previousBySource[feed.id].orEmpty()
                },
            )
        }

        if (feedsUpdated) {
            preferences.saveFeeds(updatedFeeds)
        }

        val sorted = sortArticles(merged)
        _articles.value = sorted
        saveArticlesToCache(sorted)
        if (failedTitles.size < enabledFeeds.size) {
            preferences.setLastRefreshMillis(now)
        }
        RssRefreshOutcome(sorted, failedTitles)
    }

    suspend fun addFeedByUrl(rawUrl: String, customTitle: String? = null): Result<RssFeedSource> {
        val normalized = normalizeUrl(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Enter a valid http or https URL"))

        return withContext(Dispatchers.IO) {
            runCatching {
                val (resolvedUrl, body) = fetchUrlWithDiscovery(normalized)
                val id = RssParser.sha256Short(resolvedUrl)
                val parsed = RssParser.parse(
                    xml = body,
                    sourceId = id,
                    fallbackTitle = URI(resolvedUrl).host.orEmpty().ifBlank { resolvedUrl },
                    baseUrl = resolvedUrl,
                )
                if (!parsed.isFeedDocument) {
                    throw IllegalStateException("No RSS or Atom feed found at this URL")
                }

                val current = preferences.settingsFlow.first().feeds
                val existing = current.firstOrNull { it.url.equals(resolvedUrl, ignoreCase = true) }
                if (existing != null) {
                    throw IllegalStateException("Already subscribed to ${existing.title}")
                }

                val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: parsed.feedTitle
                val source = RssFeedSource(id = id, title = title, url = resolvedUrl, enabled = true)
                preferences.saveFeeds(current + source)

                val normalizedArticles = parsed.articles.take(MAX_ARTICLES_PER_FEED).map {
                    it.copy(sourceTitle = title)
                }
                val combined = sortArticles(
                    _articles.value.filterNot { it.sourceId == id } + normalizedArticles
                )
                _articles.value = combined
                saveArticlesToCache(combined)
                preferences.setLastRefreshMillis(System.currentTimeMillis())
                source
            }
        }
    }

    suspend fun addPresetFeed(preset: RssPresetFeed): Result<RssFeedSource> =
        addFeedByUrl(preset.url, customTitle = preset.title)

    suspend fun toggleFeedEnabled(feedId: String, enabled: Boolean) {
        val current = preferences.settingsFlow.first().feeds
        val updated = current.map { if (it.id == feedId) it.copy(enabled = enabled) else it }
        preferences.saveFeeds(updated)
        if (!enabled) {
            val filtered = _articles.value.filterNot { it.sourceId == feedId }
            _articles.value = filtered
            saveArticlesToCache(filtered)
        } else {
            refreshAllFeeds(force = true)
        }
    }

    suspend fun renameFeed(feedId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isBlank()) return
        val current = preferences.settingsFlow.first().feeds
        preferences.saveFeeds(current.map { if (it.id == feedId) it.copy(title = trimmed) else it })
        val updatedArticles = _articles.value.map {
            if (it.sourceId == feedId) it.copy(sourceTitle = trimmed) else it
        }
        _articles.value = updatedArticles
        saveArticlesToCache(updatedArticles)
    }

    suspend fun removeFeed(feedId: String) {
        val current = preferences.settingsFlow.first().feeds
        preferences.saveFeeds(current.filterNot { it.id == feedId })
        val filtered = _articles.value.filterNot { it.sourceId == feedId }
        _articles.value = filtered
        saveArticlesToCache(filtered)
    }

    suspend fun importOpml(xmlContent: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val imported = RssParser.parseOpml(xmlContent)
            if (imported.isEmpty()) {
                throw IllegalStateException("No feeds found in OPML file")
            }
            val current = preferences.settingsFlow.first().feeds
            val existingUrls = current.map { it.url.lowercase() }.toSet()
            val toAdd = imported.filterNot { it.url.lowercase() in existingUrls }
            if (toAdd.isNotEmpty()) {
                preferences.saveFeeds(current + toAdd)
            }
            toAdd.size
        }.also { result ->
            if ((result.getOrNull() ?: 0) > 0) {
                refreshAllFeeds(force = true)
            }
        }
    }

    suspend fun exportOpml(): String {
        val feeds = preferences.settingsFlow.first().feeds
        return RssParser.exportOpml(feeds)
    }

    suspend fun markArticleRead(articleId: String) = preferences.markArticleRead(articleId)

    suspend fun markArticlesRead(articleIds: Collection<String>) = preferences.markArticlesRead(articleIds)

    suspend fun clearReadHistory() = preferences.clearReadHistory()

    suspend fun toggleBookmark(article: RssArticle) = preferences.toggleBookmark(article)

    suspend fun setShowSummaries(enabled: Boolean) = preferences.setShowSummaries(enabled)

    suspend fun setShowImages(enabled: Boolean) = preferences.setShowImages(enabled)

    suspend fun setHideReadArticles(enabled: Boolean) = preferences.setHideReadArticles(enabled)

    suspend fun setOpenInReaderPreview(enabled: Boolean) = preferences.setOpenInReaderPreview(enabled)

    suspend fun clearCache() {
        withContext(Dispatchers.IO) {
            _articles.value = emptyList()
            runCatching { cacheFile.delete() }
            RssImageLoader.clearDiskCache(context)
            preferences.setLastRefreshMillis(0L)
        }
    }

    private fun fetchAndParseFeed(feed: RssFeedSource): ParsedRssFeed {
        val body = httpGet(feed.url)
        return RssParser.parse(
            body,
            sourceId = feed.id,
            fallbackTitle = feed.title,
            baseUrl = feed.url,
        )
    }

    private fun fetchUrlWithDiscovery(url: String): Pair<String, String> {
        val firstBody = httpGet(url)
        val trimmed = firstBody.trimStart()
        val looksLikeHtml =
            trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true)
        if (!looksLikeHtml) {
            return url to firstBody
        }
        val discovered = RssParser.discoverFeedUrlsFromHtml(firstBody, url).firstOrNull()
            ?: throw IllegalStateException("Website does not advertise an RSS or Atom feed")
        val feedBody = httpGet(discovered)
        return discovered to feedBody
    }

    private fun httpGet(rawUrl: String): String {
        var currentUrl = rawUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty(
                    "Accept",
                    "application/rss+xml, application/atom+xml, application/xml, text/xml, text/html;q=0.8",
                )
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isBlank()) {
                        throw IllegalStateException("Redirect missing Location header")
                    }
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    return@repeat
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private suspend fun saveArticlesToCache(articles: List<RssArticle>) {
        withContext(Dispatchers.IO) {
            runCatching {
                cacheFile.writeText(RssPreferences.encodeArticles(articles))
            }
        }
    }

    private fun sortArticles(articles: List<RssArticle>): List<RssArticle> =
        articles
            .distinctBy { it.id }
            .sortedByDescending { it.publishedAtMillis }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme =
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank()) return null
        return uri.toString()
    }

    companion object {
        private const val CACHE_FILE_NAME = "rss_articles_cache.json"
        private const val CONNECT_TIMEOUT_MS = 8000
        private const val READ_TIMEOUT_MS = 10000
        private const val MAX_REDIRECTS = 4
        private const val MAX_ARTICLES_PER_FEED = 40
        private const val STALE_THRESHOLD_MS = 15 * 60 * 1000L
        private const val USER_AGENT = "MindfulLauncher/1.0 (+RSS)"
    }
}
