package com.lu4p.fokuslauncher.rss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RssParserTest {

    @Test
    fun parseRss2FeedExtractsTitleArticlesAndStripsHtml() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <rss version="2.0">
              <channel>
                <title>Minimalist Blog</title>
                <item>
                  <title>Focus &amp; Simplicity</title>
                  <link>https://example.com/posts/1</link>
                  <guid>post-1</guid>
                  <pubDate>Mon, 07 Dec 2026 10:15:00 +0000</pubDate>
                  <description><![CDATA[<p>Read <b>less</b>, think &mdash; more.</p>]]></description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = RssParser.parse(xml, sourceId = "src1", fallbackTitle = "Fallback")
        assertTrue(parsed.isFeedDocument)
        assertEquals("Minimalist Blog", parsed.feedTitle)
        assertEquals(1, parsed.articles.size)
        val article = parsed.articles.first()
        assertEquals("Focus & Simplicity", article.title)
        assertEquals("https://example.com/posts/1", article.link)
        assertEquals("Read less , think — more.", article.summary)
        assertTrue(article.publishedAtMillis > 0L)
    }

    @Test
    fun parseAtomFeedExtractsAlternateLinkAndAuthor() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Engineering Notes</title>
              <entry>
                <title>Kotlin Coroutines</title>
                <link rel="self" href="https://example.com/atom.xml" />
                <link rel="alternate" href="https://example.com/coroutines" />
                <id>tag:example.com,2026:1</id>
                <updated>2026-12-08T08:30:00Z</updated>
                <summary>Structured concurrency guide.</summary>
                <author><name>Jane Doe</name></author>
              </entry>
            </feed>
        """.trimIndent()

        val parsed = RssParser.parse(xml, sourceId = "src2", fallbackTitle = "Fallback")
        assertTrue(parsed.isFeedDocument)
        assertEquals("Engineering Notes", parsed.feedTitle)
        assertEquals(1, parsed.articles.size)
        val article = parsed.articles.first()
        assertEquals("Kotlin Coroutines", article.title)
        assertEquals("https://example.com/coroutines", article.link)
        assertEquals("Jane Doe", article.author)
        assertEquals("Structured concurrency guide.", article.summary)
        assertTrue(article.publishedAtMillis > 0L)
    }

    @Test
    fun nonFeedXmlMarksIsFeedDocumentFalse() {
        val xml = """<html><body><p>Hello</p></body></html>"""
        val parsed = RssParser.parse(xml, sourceId = "src3", fallbackTitle = "Example")
        assertFalse(parsed.isFeedDocument)
        assertTrue(parsed.articles.isEmpty())
    }

    @Test
    fun discoverFeedUrlsFromHtmlResolvesRelativeLinks() {
        val html = """
            <html>
              <head>
                <link rel="stylesheet" href="/style.css" />
                <link rel="alternate" type="application/rss+xml" title="Blog RSS" href="/feed.xml" />
                <link rel="alternate" type="application/atom+xml" href="https://cdn.example.com/atom.xml" />
              </head>
            </html>
        """.trimIndent()

        val urls = RssParser.discoverFeedUrlsFromHtml(html, "https://example.com/blog")
        assertEquals(
            listOf("https://example.com/feed.xml", "https://cdn.example.com/atom.xml"),
            urls,
        )
    }

    @Test
    fun opmlRoundTripPreservesFeedSubscriptions() {
        val feeds = listOf(
            RssFeedSource(id = "1", title = "News & Tech", url = "https://example.com/rss.xml"),
            RssFeedSource(id = "2", title = "Design", url = "https://design.example.com/atom"),
        )
        val opml = RssParser.exportOpml(feeds)
        val parsed = RssParser.parseOpml(opml)
        assertEquals(2, parsed.size)
        assertEquals("News & Tech", parsed[0].title)
        assertEquals("https://example.com/rss.xml", parsed[0].url)
        assertEquals("Design", parsed[1].title)
        assertEquals("https://design.example.com/atom", parsed[1].url)
    }
}
