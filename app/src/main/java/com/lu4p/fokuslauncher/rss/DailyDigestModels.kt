package com.lu4p.fokuslauncher.rss

data class DigestCategory(
    val id: String,
    val name: String,
    val emoji: String = "📰",
    val count: Int = 3,
    val enabled: Boolean = true,
    val feeds: List<RssFeedSource> = emptyList(),
)

data class DigestItem(
    val id: String,
    val categoryId: String,
    val categoryName: String,
    val title: String,
    val source: String,
    val link: String,
    val publishedAtMillis: Long,
    val summary: String,
    val imageUrl: String = "",
) {
    fun toRssArticle(): RssArticle = RssArticle(
        id = id,
        sourceId = categoryId,
        sourceTitle = source,
        title = title,
        summary = summary,
        link = link,
        publishedAtMillis = publishedAtMillis,
        imageUrl = imageUrl,
    )
}

data class DigestSection(
    val category: DigestCategory,
    val items: List<DigestItem>,
)

data class DailyDigestData(
    val dateKey: String = "",
    val generatedAtMillis: Long = 0L,
    val categoriesSignature: String = "",
    val sections: List<DigestSection> = emptyList(),
) {
    val totalCount: Int get() = sections.sumOf { it.items.size }
}

object DailyDigestPresets {
    /** Default categories matching daily-news-digest/config.json (3 Global + 3 India). */
    val defaults: List<DigestCategory> = listOf(
        DigestCategory(
            id = "global",
            name = "Global News",
            emoji = "🌍",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_bbc", "BBC News", "https://feeds.bbci.co.uk/news/world/rss.xml"),
                RssFeedSource("digest_aj", "Al Jazeera", "https://www.aljazeera.com/xml/rss/all.xml"),
                RssFeedSource("digest_guardian", "The Guardian", "https://www.theguardian.com/world/rss"),
                RssFeedSource("digest_npr", "NPR World", "https://feeds.npr.org/1004/rss.xml"),
            ),
        ),
        DigestCategory(
            id = "india",
            name = "India News",
            emoji = "🇮🇳",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_ht", "Hindustan Times", "https://www.hindustantimes.com/feeds/rss/india-news/rssfeed.xml"),
                RssFeedSource("digest_mint", "LiveMint", "https://www.livemint.com/rss/news"),
                RssFeedSource("digest_hindu", "The Hindu", "https://www.thehindu.com/news/national/feeder/default.rss"),
            ),
        ),
    )

    /** Extra ready-to-add categories for quick customization in Settings. */
    val extraPresets: List<DigestCategory> = listOf(
        DigestCategory(
            id = "tech",
            name = "Tech & AI",
            emoji = "💻",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_ars", "Ars Technica", "https://feeds.arstechnica.com/arstechnica/index"),
                RssFeedSource("digest_mit", "MIT Tech Review", "https://www.technologyreview.com/feed/"),
                RssFeedSource("digest_verge", "The Verge", "https://www.theverge.com/rss/index.xml"),
            ),
        ),
        DigestCategory(
            id = "science",
            name = "Science",
            emoji = "🔬",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_sciencedaily", "ScienceDaily", "https://www.sciencedaily.com/rss/all.xml"),
                RssFeedSource("digest_quanta", "Quanta Magazine", "https://www.quantamagazine.org/feed/"),
                RssFeedSource("digest_bbc_sci", "BBC Science", "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml"),
            ),
        ),
        DigestCategory(
            id = "business",
            name = "Business",
            emoji = "📈",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_bbc_biz", "BBC Business", "https://feeds.bbci.co.uk/news/business/rss.xml"),
                RssFeedSource("digest_mint_biz", "LiveMint", "https://www.livemint.com/rss/companies"),
                RssFeedSource("digest_guardian_biz", "The Guardian Business", "https://www.theguardian.com/uk/business/rss"),
            ),
        ),
        DigestCategory(
            id = "sports",
            name = "Sports",
            emoji = "🏆",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_bbc_sport", "BBC Sport", "https://feeds.bbci.co.uk/sport/rss.xml"),
                RssFeedSource("digest_espn", "ESPN", "https://www.espn.com/espn/rss/news"),
            ),
        ),
        DigestCategory(
            id = "health",
            name = "Health",
            emoji = "🩺",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_bbc_health", "BBC Health", "https://feeds.bbci.co.uk/news/health/rss.xml"),
                RssFeedSource("digest_medx", "Medical Xpress", "https://medicalxpress.com/rss-feed/"),
            ),
        ),
        DigestCategory(
            id = "culture",
            name = "Culture",
            emoji = "🎬",
            count = 3,
            enabled = true,
            feeds = listOf(
                RssFeedSource("digest_guardian_culture", "The Guardian Culture", "https://www.theguardian.com/culture/rss"),
                RssFeedSource("digest_variety", "Variety", "https://variety.com/feed/"),
            ),
        ),
    )
}
