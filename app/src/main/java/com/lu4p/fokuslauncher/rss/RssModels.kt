package com.lu4p.fokuslauncher.rss

data class RssFeedSource(
    val id: String,
    val title: String,
    val url: String,
    val enabled: Boolean = true,
)

data class RssArticle(
    val id: String,
    val sourceId: String,
    val sourceTitle: String,
    val title: String,
    val summary: String,
    val link: String,
    val publishedAtMillis: Long,
    val author: String = "",
    val imageUrl: String = "",
)

data class RssSettings(
    val feeds: List<RssFeedSource> = emptyList(),
    val showSummaries: Boolean = true,
    val showImages: Boolean = true,
    val hideReadArticles: Boolean = false,
    val openInReaderPreview: Boolean = true,
    val readArticleIds: Set<String> = emptySet(),
    val bookmarkedArticles: List<RssArticle> = emptyList(),
    val lastRefreshMillis: Long = 0L,
)

data class RssPresetFeed(
    val title: String,
    val url: String,
    val description: String,
)

object RssPresetFeeds {
    val suggested: List<RssPresetFeed> = listOf(
        RssPresetFeed(
            title = "Hacker News",
            url = "https://hnrss.org/frontpage",
            description = "Top tech & startup discussions",
        ),
        RssPresetFeed(
            title = "Ars Technica",
            url = "https://feeds.arstechnica.com/arstechnica/index",
            description = "Technology, science & policy news",
        ),
        RssPresetFeed(
            title = "BBC World",
            url = "https://feeds.bbci.co.uk/news/world/rss.xml",
            description = "Global news headlines",
        ),
        RssPresetFeed(
            title = "Android Developers",
            url = "https://android-developers.googleblog.com/feeds/posts/default",
            description = "Official Android engineering updates",
        ),
        RssPresetFeed(
            title = "MIT Tech Review",
            url = "https://www.technologyreview.com/feed/",
            description = "Emerging tech & research",
        ),
        RssPresetFeed(
            title = "Lobsters",
            url = "https://lobste.rs/rss",
            description = "Computing & software engineering links",
        ),
    )
}
