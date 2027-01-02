package com.lu4p.fokuslauncher.rss

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

private val Context.rssFeedDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "rss_feed_preferences")

@Singleton
class RssPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val FEEDS_JSON = stringPreferencesKey("rss_feeds_json")
        val SHOW_SUMMARIES = booleanPreferencesKey("rss_show_summaries")
        val SHOW_IMAGES = booleanPreferencesKey("rss_show_images")
        val HIDE_READ = booleanPreferencesKey("rss_hide_read")
        val OPEN_IN_READER_PREVIEW = booleanPreferencesKey("rss_open_in_reader_preview")
        val READ_ARTICLE_IDS = stringSetPreferencesKey("rss_read_article_ids")
        val BOOKMARKS_JSON = stringPreferencesKey("rss_bookmarks_json")
        val LAST_REFRESH_MILLIS = longPreferencesKey("rss_last_refresh_millis")
    }

    val settingsFlow: Flow<RssSettings> =
        context.rssFeedDataStore.data.map { prefs ->
            RssSettings(
                feeds = decodeFeeds(prefs[Keys.FEEDS_JSON]),
                showSummaries = prefs[Keys.SHOW_SUMMARIES] ?: true,
                showImages = prefs[Keys.SHOW_IMAGES] ?: true,
                hideReadArticles = prefs[Keys.HIDE_READ] ?: false,
                openInReaderPreview = prefs[Keys.OPEN_IN_READER_PREVIEW] ?: true,
                readArticleIds = prefs[Keys.READ_ARTICLE_IDS] ?: emptySet(),
                bookmarkedArticles = decodeArticles(prefs[Keys.BOOKMARKS_JSON]),
                lastRefreshMillis = prefs[Keys.LAST_REFRESH_MILLIS] ?: 0L,
            )
        }

    suspend fun saveFeeds(feeds: List<RssFeedSource>) {
        context.rssFeedDataStore.edit { prefs ->
            prefs[Keys.FEEDS_JSON] = encodeFeeds(feeds)
        }
    }

    suspend fun setShowSummaries(enabled: Boolean) {
        context.rssFeedDataStore.edit { it[Keys.SHOW_SUMMARIES] = enabled }
    }

    suspend fun setShowImages(enabled: Boolean) {
        context.rssFeedDataStore.edit { it[Keys.SHOW_IMAGES] = enabled }
    }

    suspend fun setHideReadArticles(enabled: Boolean) {
        context.rssFeedDataStore.edit { it[Keys.HIDE_READ] = enabled }
    }

    suspend fun setOpenInReaderPreview(enabled: Boolean) {
        context.rssFeedDataStore.edit { it[Keys.OPEN_IN_READER_PREVIEW] = enabled }
    }

    suspend fun markArticleRead(articleId: String) {
        markArticlesRead(listOf(articleId))
    }

    suspend fun markArticlesRead(articleIds: Collection<String>) {
        if (articleIds.isEmpty()) return
        context.rssFeedDataStore.edit { prefs ->
            val current = prefs[Keys.READ_ARTICLE_IDS].orEmpty().toMutableList()
            var changed = false
            for (id in articleIds) {
                if (id !in current) {
                    current.add(id)
                    changed = true
                }
            }
            if (changed) {
                val trimmed = if (current.size > MAX_READ_IDS) current.takeLast(MAX_READ_IDS) else current
                prefs[Keys.READ_ARTICLE_IDS] = trimmed.toSet()
            }
        }
    }

    suspend fun clearReadHistory() {
        context.rssFeedDataStore.edit { it[Keys.READ_ARTICLE_IDS] = emptySet() }
    }

    suspend fun toggleBookmark(article: RssArticle) {
        context.rssFeedDataStore.edit { prefs ->
            val current = decodeArticles(prefs[Keys.BOOKMARKS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == article.id }
            if (idx >= 0) {
                current.removeAt(idx)
            } else {
                current.add(0, article)
                if (current.size > MAX_BOOKMARKS) {
                    current.subList(MAX_BOOKMARKS, current.size).clear()
                }
            }
            prefs[Keys.BOOKMARKS_JSON] = encodeArticles(current)
        }
    }

    suspend fun setLastRefreshMillis(millis: Long) {
        context.rssFeedDataStore.edit { it[Keys.LAST_REFRESH_MILLIS] = millis }
    }

    companion object {
        private const val MAX_READ_IDS = 500
        private const val MAX_BOOKMARKS = 200

        fun encodeFeeds(feeds: List<RssFeedSource>): String {
            val arr = JSONArray()
            feeds.forEach { feed ->
                arr.put(
                    JSONObject()
                        .put("id", feed.id)
                        .put("title", feed.title)
                        .put("url", feed.url)
                        .put("enabled", feed.enabled)
                )
            }
            return arr.toString()
        }

        fun decodeFeeds(raw: String?): List<RssFeedSource> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("url").trim()
                        if (url.isBlank()) continue
                        add(
                            RssFeedSource(
                                id = obj.optString("id").ifBlank { RssParser.sha256Short(url) },
                                title = obj.optString("title").ifBlank { url },
                                url = url,
                                enabled = obj.optBoolean("enabled", true),
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeArticles(articles: List<RssArticle>): String {
            val arr = JSONArray()
            articles.forEach { a ->
                arr.put(
                    JSONObject()
                        .put("id", a.id)
                        .put("sourceId", a.sourceId)
                        .put("sourceTitle", a.sourceTitle)
                        .put("title", a.title)
                        .put("summary", a.summary)
                        .put("link", a.link)
                        .put("publishedAtMillis", a.publishedAtMillis)
                        .put("author", a.author)
                        .put("imageUrl", a.imageUrl)
                )
            }
            return arr.toString()
        }

        fun decodeArticles(raw: String?): List<RssArticle> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val title = obj.optString("title")
                        if (id.isBlank() || title.isBlank()) continue
                        add(
                            RssArticle(
                                id = id,
                                sourceId = obj.optString("sourceId"),
                                sourceTitle = obj.optString("sourceTitle"),
                                title = title,
                                summary = obj.optString("summary"),
                                link = obj.optString("link"),
                                publishedAtMillis = obj.optLong("publishedAtMillis", 0L),
                                author = obj.optString("author"),
                                imageUrl = obj.optString("imageUrl"),
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
