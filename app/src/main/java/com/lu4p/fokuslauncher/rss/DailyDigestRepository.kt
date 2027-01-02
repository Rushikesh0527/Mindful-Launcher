package com.lu4p.fokuslauncher.rss

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dailyDigestDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "daily_digest_preferences")

@Singleton
class DailyDigestRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val CATEGORIES_JSON = stringPreferencesKey("digest_categories_json")
    }

    private val mutex = Mutex()
    private val cacheFile: File
        get() = File(context.cacheDir, CACHE_FILE_NAME)

    val categoriesFlow: Flow<List<DigestCategory>> =
        context.dailyDigestDataStore.data.map { prefs ->
            val raw = prefs[Keys.CATEGORIES_JSON]
            if (raw.isNullOrBlank()) DailyDigestPresets.defaults
            else decodeCategories(raw).ifEmpty { DailyDigestPresets.defaults }
        }

    private val _digest = MutableStateFlow(DailyDigestData())
    val digest: StateFlow<DailyDigestData> = _digest.asStateFlow()

    suspend fun loadCachedDigest() {
        withContext(Dispatchers.IO) {
            if (_digest.value.sections.isNotEmpty()) return@withContext
            val file = cacheFile
            if (!file.isFile) return@withContext
            val decoded = runCatching { decodeDigest(file.readText()) }.getOrNull()
            if (decoded != null && decoded.sections.isNotEmpty()) {
                _digest.value = decoded
            }
        }
    }

    suspend fun refreshDigest(force: Boolean = false): Result<DailyDigestData> = mutex.withLock {
        val categories = categoriesFlow.first().filter { it.enabled && it.feeds.isNotEmpty() }
        if (categories.isEmpty()) {
            val empty = DailyDigestData(dateKey = LocalDate.now().toString(), generatedAtMillis = System.currentTimeMillis())
            _digest.value = empty
            return Result.success(empty)
        }

        val todayKey = LocalDate.now().toString()
        val sig = categoriesSignature(categories)
        val current = _digest.value
        if (!force &&
            current.dateKey == todayKey &&
            current.categoriesSignature == sig &&
            current.sections.isNotEmpty()
        ) {
            return Result.success(current)
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val nowMs = System.currentTimeMillis()
                val seen = mutableListOf<SeenEntry>()
                var anyFeedSucceeded = false
                val sections = mutableListOf<DigestSection>()

                for (category in categories) {
                    val sourceResults = coroutineScope {
                        category.feeds.map { feed ->
                            async {
                                feed to runCatching {
                                    val xml = httpGet(feed.url)
                                    RssParser.parse(xml, sourceId = feed.id, fallbackTitle = feed.title, baseUrl = feed.url)
                                        .articles
                                        .filterNot { shouldSkipCandidate(it.title, it.link) }
                                }
                            }
                        }.awaitAll()
                    }

                    val sourceQueues: List<Pair<String, List<RssArticle>>> =
                        sourceResults.mapNotNull { (feed, res) ->
                            res.getOrNull()?.let { articles ->
                                anyFeedSucceeded = true
                                feed.title to articles
                            }
                        }

                    val picked = mutableListOf<DigestItem>()
                    // 1st pass: 24h lookback
                    pickRoundRobin(category, sourceQueues, nowMs, LOOKBACK_24H_MS, seen, picked)
                    // 2nd pass: 48h fallback
                    if (picked.size < category.count) {
                        pickRoundRobin(category, sourceQueues, nowMs, LOOKBACK_48H_MS, seen, picked)
                    }
                    // 3rd pass: any remaining age so category is never unexpectedly blank
                    if (picked.size < category.count) {
                        pickRoundRobin(category, sourceQueues, nowMs, Long.MAX_VALUE / 2, seen, picked)
                    }

                    sections += DigestSection(category = category, items = picked)
                }

                if (!anyFeedSucceeded) {
                    throw IllegalStateException("Could not reach any news feeds. Check your connection.")
                }

                val data = DailyDigestData(
                    dateKey = todayKey,
                    generatedAtMillis = nowMs,
                    categoriesSignature = sig,
                    sections = sections,
                )
                _digest.value = data
                runCatching { cacheFile.writeText(encodeDigest(data)) }
                data
            }
        }
    }

    private fun pickRoundRobin(
        category: DigestCategory,
        sourceQueues: List<Pair<String, List<RssArticle>>>,
        nowMs: Long,
        lookbackMs: Long,
        seen: MutableList<SeenEntry>,
        picked: MutableList<DigestItem>,
    ) {
        val cutoffMs = nowMs - lookbackMs
        val maxMs = nowMs + FUTURE_SKEW_MS
        val queues = sourceQueues.map { (_, articles) ->
            articles
                .filter { it.publishedAtMillis == 0L || it.publishedAtMillis in cutoffMs..maxMs }
                .sortedByDescending { it.publishedAtMillis }
                .toMutableList()
        }
        val attempts = IntArray(queues.size)

        while (picked.size < category.count) {
            var progressed = false
            for (i in queues.indices) {
                if (picked.size >= category.count) break
                val q = queues[i]
                while (q.isNotEmpty() && attempts[i] < MAX_ATTEMPTS_PER_SOURCE) {
                    val cand = q.removeAt(0)
                    if (isDuplicate(cand.title, cand.link, seen)) continue
                    attempts[i]++
                    val summary = buildRichSummary(cand)
                    if (summary.isBlank()) continue
                    picked += DigestItem(
                        id = cand.id,
                        categoryId = category.id,
                        categoryName = category.name,
                        title = cand.title,
                        source = cand.sourceTitle,
                        link = cand.link,
                        publishedAtMillis = cand.publishedAtMillis,
                        summary = summary,
                        imageUrl = cand.imageUrl,
                    )
                    seen += SeenEntry(cand.title, cand.link)
                    progressed = true
                    break
                }
            }
            if (!progressed) break
        }
    }

    private fun buildRichSummary(article: RssArticle): String {
        val descSummary = assembleSummary(listOf(article.summary), minWords = MIN_SUMMARY_WORDS)
        if (descSummary != null) return descSummary

        // Fetch article HTML for richer 50-110 word paragraph summary
        val htmlSummary = runCatching {
            val html = httpGet(article.link, accept = "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8", timeoutMs = ARTICLE_TIMEOUT_MS)
            val paragraphs = extractCleanParagraphs(html)
            assembleSummary(paragraphs, minWords = MIN_SUMMARY_WORDS)
                ?: assembleSummary(listOf(article.summary) + paragraphs, minWords = 25)
        }.getOrNull()

        return htmlSummary?.takeIf { it.isNotBlank() }
            ?: cleanInlineNoise(article.summary).takeIf { it.isNotBlank() }
            ?: ""
    }

    private fun extractCleanParagraphs(html: String): List<String> {
        // Strip script/style/header/footer/nav blocks first to keep parsing super fast and clean.
        val stripped = html
            .replace(SKIP_BLOCKS_REGEX, " ")
        return PARAGRAPH_REGEX.findAll(stripped)
            .map { RssParser.stripHtml(it.groupValues[1]) }
            .filter { !isBoilerplate(it) }
            .take(12)
            .toList()
    }

    private fun assembleSummary(blocks: List<String>, minWords: Int): String? {
        val chosen = mutableListOf<String>()
        val seenNorms = mutableListOf<String>()
        var totalWords = 0

        for (block in blocks) {
            val cleaned = cleanInlineNoise(block)
            if (cleaned.isBlank()) continue
            val low = cleaned.lowercase(Locale.ROOT)
            if (wordCount(cleaned) < 10 || BOILERPLATE_PREFIXES.any { low.startsWith(it) }) continue
            if (BOILERPLATE_SUBSTRINGS.any { low.contains(it) }) continue

            for (sentence in splitSentences(cleaned)) {
                val sw = wordCount(sentence)
                if (sw < 5) continue
                val sl = sentence.lowercase(Locale.ROOT)
                if (BOILERPLATE_SUBSTRINGS.any { sl.contains(it) }) continue
                val norm = normalizeTitle(sentence)
                if (norm.isBlank() || seenNorms.any { it == norm || tokenJaccard(it, norm) >= 0.80 }) continue
                if (totalWords >= minWords && totalWords + sw > TARGET_MAX_WORDS) {
                    return chosen.joinToString(" ")
                }
                chosen += sentence
                seenNorms += norm
                totalWords += sw
                if (totalWords >= TARGET_MIN_WORDS) {
                    return chosen.joinToString(" ")
                }
            }
        }
        return if (totalWords >= minWords) chosen.joinToString(" ") else null
    }

    // ── Category CRUD for Settings ───────────────────────────────────────

    suspend fun toggleCategoryEnabled(categoryId: String, enabled: Boolean) {
        updateCategories { list ->
            list.map { if (it.id == categoryId) it.copy(enabled = enabled) else it }
        }
    }

    suspend fun setCategoryCount(categoryId: String, count: Int) {
        val clamped = count.coerceIn(1, 10)
        updateCategories { list ->
            list.map { if (it.id == categoryId) it.copy(count = clamped) else it }
        }
    }

    suspend fun addPresetCategory(preset: DigestCategory) {
        updateCategories { list ->
            if (list.any { it.id == preset.id }) list else list + preset
        }
    }

    suspend fun addCustomCategory(
        name: String,
        emoji: String,
        count: Int,
        rawFeedUrls: List<String>,
    ): Result<DigestCategory> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = name.trim()
            if (cleanName.isBlank()) throw IllegalArgumentException("Enter a category name")
            val resolvedFeeds = mutableListOf<RssFeedSource>()
            for (rawUrl in rawFeedUrls) {
                val normalized = normalizeUrl(rawUrl) ?: continue
                val discovered = discoverOrUseFeed(normalized)
                if (discovered != null && resolvedFeeds.none { it.url.equals(discovered.url, ignoreCase = true) }) {
                    resolvedFeeds += discovered
                }
            }
            if (resolvedFeeds.isEmpty()) {
                throw IllegalArgumentException("Add at least one valid RSS or website URL")
            }
            val category = DigestCategory(
                id = "custom_${RssParser.sha256Short(cleanName + System.currentTimeMillis())}",
                name = cleanName,
                emoji = emoji.trim().ifBlank { "📰" },
                count = count.coerceIn(1, 10),
                enabled = true,
                feeds = resolvedFeeds,
            )
            updateCategories { it + category }
            category
        }
    }

    suspend fun addFeedToCategory(categoryId: String, rawUrl: String, customName: String? = null): Result<RssFeedSource> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = normalizeUrl(rawUrl)
                    ?: throw IllegalArgumentException("Enter a valid http or https URL")
                val feed = discoverOrUseFeed(normalized, customName)
                    ?: throw IllegalStateException("No RSS or Atom feed found at this URL")
                updateCategories { list ->
                    list.map { cat ->
                        if (cat.id != categoryId) cat
                        else if (cat.feeds.any { it.url.equals(feed.url, ignoreCase = true) }) cat
                        else cat.copy(feeds = cat.feeds + feed)
                    }
                }
                feed
            }
        }

    suspend fun removeFeedFromCategory(categoryId: String, feedId: String) {
        updateCategories { list ->
            list.map { cat ->
                if (cat.id != categoryId) cat
                else cat.copy(feeds = cat.feeds.filterNot { it.id == feedId })
            }
        }
    }

    suspend fun removeCategory(categoryId: String) {
        updateCategories { list -> list.filterNot { it.id == categoryId } }
    }

    suspend fun resetToDefaults() {
        context.dailyDigestDataStore.edit { prefs ->
            prefs[Keys.CATEGORIES_JSON] = encodeCategories(DailyDigestPresets.defaults)
        }
        invalidateDigestCache()
    }

    private suspend fun updateCategories(transform: (List<DigestCategory>) -> List<DigestCategory>) {
        context.dailyDigestDataStore.edit { prefs ->
            val current = prefs[Keys.CATEGORIES_JSON]?.takeIf { it.isNotBlank() }
                ?.let { decodeCategories(it) }
                ?.ifEmpty { DailyDigestPresets.defaults }
                ?: DailyDigestPresets.defaults
            val next = transform(current)
            prefs[Keys.CATEGORIES_JSON] = encodeCategories(next)
        }
    }

    private suspend fun invalidateDigestCache() {
        withContext(Dispatchers.IO) {
            _digest.value = DailyDigestData()
            runCatching { cacheFile.delete() }
        }
    }

    private fun discoverOrUseFeed(url: String, customName: String? = null): RssFeedSource? {
        val body = httpGet(url)
        val trimmed = body.trimStart()
        val looksLikeHtml = trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true)
        val resolvedUrl: String
        val feedXml: String
        if (looksLikeHtml) {
            val found = RssParser.discoverFeedUrlsFromHtml(body, url).firstOrNull() ?: return null
            resolvedUrl = found
            feedXml = httpGet(found)
        } else {
            resolvedUrl = url
            feedXml = body
        }
        val id = "digest_${RssParser.sha256Short(resolvedUrl)}"
        val parsed = RssParser.parse(
            xml = feedXml,
            sourceId = id,
            fallbackTitle = URI(resolvedUrl).host.orEmpty().removePrefix("www.").ifBlank { resolvedUrl },
            baseUrl = resolvedUrl,
        )
        if (!parsed.isFeedDocument) return null
        val name = customName?.trim()?.takeIf { it.isNotBlank() } ?: parsed.feedTitle
        return RssFeedSource(id = id, title = name, url = resolvedUrl, enabled = true)
    }

    private fun httpGet(
        rawUrl: String,
        accept: String = "application/rss+xml, application/atom+xml, application/xml, text/xml, text/html;q=0.8",
        timeoutMs: Int = CONNECT_TIMEOUT_MS,
    ): String {
        var currentUrl = rawUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", accept)
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isBlank()) throw IllegalStateException("Redirect missing Location")
                    currentUrl = URI(currentUrl).resolve(location).toString()
                    return@repeat
                }
                if (code !in 200..299) throw IllegalStateException("HTTP $code")
                return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "https://$trimmed"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank()) return null
        return uri.toString()
    }

    private fun shouldSkipCandidate(title: String, link: String): Boolean {
        val lowTitle = title.lowercase(Locale.ROOT)
        val lowLink = link.lowercase(Locale.ROOT)
        if (SKIP_TITLE_PREFIXES.any { lowTitle.startsWith(it) }) return true
        if (SKIP_URL_SEGMENTS.any { lowLink.contains(it) }) return true
        if ("live updates" in lowTitle || "live:" in lowTitle) return true
        return false
    }

    private fun isDuplicate(title: String, link: String, seen: List<SeenEntry>): Boolean {
        val norm = normalizeTitle(title)
        return seen.any { ex ->
            ex.link == link ||
                (norm.isNotBlank() && norm == normalizeTitle(ex.title)) ||
                tokenJaccard(norm, normalizeTitle(ex.title)) >= JACCARD_DUPLICATE_THRESHOLD
        }
    }

    private fun normalizeTitle(text: String): String =
        text.lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, " ").trim().replace(WS_REGEX, " ")

    private fun tokenJaccard(a: String, b: String): Double {
        val ta = a.split(' ').filter { it.isNotBlank() && it !in STOPWORDS }.toSet()
        val tb = b.split(' ').filter { it.isNotBlank() && it !in STOPWORDS }.toSet()
        if (ta.size < 3 || tb.size < 3) return 0.0
        val union = (ta + tb).size
        return if (union == 0) 0.0 else ta.intersect(tb).size.toDouble() / union.toDouble()
    }

    private fun isBoilerplate(p: String): Boolean {
        val low = p.lowercase(Locale.ROOT).trim()
        return wordCount(p) < 10 ||
            BOILERPLATE_SUBSTRINGS.any { low.contains(it) } ||
            BOILERPLATE_PREFIXES.any { low.startsWith(it) }
    }

    private fun cleanInlineNoise(text: String): String =
        text.replace(PHOTO_CREDIT_REGEX, " ")
            .replace(CONTINUE_READING_REGEX, " ")
            .replace(WS_REGEX, " ")
            .trim()

    private fun splitSentences(text: String): List<String> =
        SENTENCE_SPLIT_REGEX.split(text).map { it.trim() }.filter { it.isNotBlank() }

    private fun wordCount(text: String): Int =
        text.split(WS_REGEX).count { it.isNotBlank() }

    private fun categoriesSignature(categories: List<DigestCategory>): String =
        categories.joinToString("|") { c ->
            "${c.id}:${c.count}:${c.feeds.joinToString(",") { it.url }}"
        }

    private data class SeenEntry(val title: String, val link: String)

    companion object {
        private const val CACHE_FILE_NAME = "daily_digest_cache.json"
        private const val CONNECT_TIMEOUT_MS = 8000
        private const val ARTICLE_TIMEOUT_MS = 6000
        private const val READ_TIMEOUT_MS = 9000
        private const val MAX_REDIRECTS = 4
        private const val MAX_ATTEMPTS_PER_SOURCE = 6
        private const val LOOKBACK_24H_MS = 24L * 60 * 60 * 1000
        private const val LOOKBACK_48H_MS = 48L * 60 * 60 * 1000
        private const val FUTURE_SKEW_MS = 15L * 60 * 1000
        private const val MIN_SUMMARY_WORDS = 50
        private const val TARGET_MIN_WORDS = 60
        private const val TARGET_MAX_WORDS = 110
        private const val JACCARD_DUPLICATE_THRESHOLD = 0.58
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

        private val WS_REGEX = Regex("\\s+")
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]+")
        private val SENTENCE_SPLIT_REGEX = Regex("""(?<=[.!?])\s+(?=[A-Z0-9"'“‘(])""")
        private val SKIP_BLOCKS_REGEX = Regex(
            "<(?:script|style|nav|header|footer|aside|noscript|form|figcaption|svg)\\b[^>]*>[\\s\\S]*?</(?:script|style|nav|header|footer|aside|noscript|form|figcaption|svg)>",
            RegexOption.IGNORE_CASE,
        )
        private val PARAGRAPH_REGEX = Regex("<p\\b[^>]*>([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
        private val PHOTO_CREDIT_REGEX = Regex("""\|?\s*Photo Credit:\s*[^.!?]+""", RegexOption.IGNORE_CASE)
        private val CONTINUE_READING_REGEX = Regex("""\s+Continue reading\.{0,3}\s*$""", RegexOption.IGNORE_CASE)

        private val STOPWORDS = setOf(
            "a", "an", "and", "are", "as", "at", "be", "by", "for", "from",
            "how", "in", "into", "is", "it", "its", "new", "of", "on", "or",
            "over", "that", "the", "this", "to", "was", "were", "what", "why",
            "with", "after", "about", "says", "said",
        )
        private val SKIP_URL_SEGMENTS = listOf(
            "/video/", "/videos/", "/audio/", "/podcast/", "/podcasts/",
            "/gallery/", "/photos/", "/live/", "/live-blog/", "/liveblog/",
        )
        private val SKIP_TITLE_PREFIXES = listOf("watch:", "listen:", "live:", "in pictures:", "photos:")
        private val BOILERPLATE_SUBSTRINGS = listOf(
            "account subscription benefits", "unlock these with subscription",
            "sign up for", "subscribe to", "all rights reserved", "privacy policy",
            "terms of service", "use of cookies", "we use cookies", "download the app",
            "follow us on", "click here to", "also read:", "read also:", "read more:",
            "advertisement", "copyright ©", "get the latest", "breaking news alerts",
            "join our whatsapp", "join our telegram", "share this article",
            "scroll down for", "follow our live", "check out our", "register for free",
            "create a free account", "already a subscriber", "for more updates",
            "continue reading", "recommended for you", "catch up on the latest",
            "photo credit:", "| photo credit",
        )
        private val BOILERPLATE_PREFIXES = listOf(
            "published -", "updated -", "reported by", "editing by", "written by",
            "read more", "also read", "disclaimer:", "note:", "live updates:",
            "photo:", "image:", "credit:",
        )

        fun encodeCategories(categories: List<DigestCategory>): String {
            val arr = JSONArray()
            categories.forEach { c ->
                arr.put(
                    JSONObject()
                        .put("id", c.id)
                        .put("name", c.name)
                        .put("emoji", c.emoji)
                        .put("count", c.count)
                        .put("enabled", c.enabled)
                        .put("feeds", RssPreferences.encodeFeeds(c.feeds)),
                )
            }
            return arr.toString()
        }

        fun decodeCategories(raw: String): List<DigestCategory> = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        DigestCategory(
                            id = id,
                            name = name,
                            emoji = obj.optString("emoji").ifBlank { "📰" },
                            count = obj.optInt("count", 3).coerceIn(1, 10),
                            enabled = obj.optBoolean("enabled", true),
                            feeds = RssPreferences.decodeFeeds(obj.optString("feeds")),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())

        fun encodeDigest(data: DailyDigestData): String {
            val sectionsArr = JSONArray()
            data.sections.forEach { sec ->
                val itemsArr = JSONArray()
                sec.items.forEach { item ->
                    itemsArr.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("categoryId", item.categoryId)
                            .put("categoryName", item.categoryName)
                            .put("title", item.title)
                            .put("source", item.source)
                            .put("link", item.link)
                            .put("publishedAtMillis", item.publishedAtMillis)
                            .put("summary", item.summary)
                            .put("imageUrl", item.imageUrl),
                    )
                }
                sectionsArr.put(
                    JSONObject()
                        .put("category", JSONObject(encodeCategories(listOf(sec.category)).removeSurrounding("[", "]")))
                        .put("items", itemsArr),
                )
            }
            return JSONObject()
                .put("dateKey", data.dateKey)
                .put("generatedAtMillis", data.generatedAtMillis)
                .put("categoriesSignature", data.categoriesSignature)
                .put("sections", sectionsArr)
                .toString()
        }

        fun decodeDigest(raw: String): DailyDigestData? = runCatching {
            val root = JSONObject(raw)
            val sectionsArr = root.optJSONArray("sections") ?: return@runCatching null
            val sections = buildList {
                for (i in 0 until sectionsArr.length()) {
                    val sObj = sectionsArr.optJSONObject(i) ?: continue
                    val catObj = sObj.optJSONObject("category") ?: continue
                    val cat = decodeCategories("[$catObj]").firstOrNull() ?: continue
                    val itemsArr = sObj.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val it = itemsArr.optJSONObject(j) ?: continue
                            add(
                                DigestItem(
                                    id = it.optString("id"),
                                    categoryId = it.optString("categoryId"),
                                    categoryName = it.optString("categoryName"),
                                    title = it.optString("title"),
                                    source = it.optString("source"),
                                    link = it.optString("link"),
                                    publishedAtMillis = it.optLong("publishedAtMillis", 0L),
                                    summary = it.optString("summary"),
                                    imageUrl = it.optString("imageUrl"),
                                ),
                            )
                        }
                    }
                    add(DigestSection(category = cat, items = items))
                }
            }
            DailyDigestData(
                dateKey = root.optString("dateKey"),
                generatedAtMillis = root.optLong("generatedAtMillis", 0L),
                categoriesSignature = root.optString("categoriesSignature"),
                sections = sections,
            )
        }.getOrNull()
    }
}
