package com.lu4p.fokuslauncher.rss

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.security.MessageDigest
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

data class ParsedRssFeed(
    val feedTitle: String,
    val articles: List<RssArticle>,
    val isFeedDocument: Boolean = true,
)

object RssParser {

    private val htmlTagRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")
    private val numericEntityRegex = Regex("&#(x?[0-9a-fA-F]+);")
    private val linkTagRegex = Regex("<link\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
    private val attrHrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val attrRelRegex = Regex("""rel\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val attrTypeRegex = Regex("""type\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    private val rfcDateFormatters: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("EEE, d MMM yyyy HH:mm:ss z")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("EEE, d MMM yyyy HH:mm z")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy HH:mm:ss Z")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .toFormatter(Locale.ENGLISH),
    )

    fun parse(
        xml: String,
        sourceId: String,
        fallbackTitle: String,
    ): ParsedRssFeed {
        val cleanedXml = xml.trimStart('\uFEFF', ' ', '\t', '\n', '\r')
        if (cleanedXml.isBlank()) {
            return ParsedRssFeed(feedTitle = fallbackTitle, articles = emptyList(), isFeedDocument = false)
        }

        val doc = parseXmlDocument(cleanedXml)
        val root = doc.documentElement
        val rootTag = root.tagName.lowercase(Locale.ROOT)
        val isFeedDoc = rootTag == "rss" || rootTag == "feed" || rootTag == "rdf:rdf" || rootTag == "rdf"
        if (!isFeedDoc) {
            return ParsedRssFeed(feedTitle = fallbackTitle, articles = emptyList(), isFeedDocument = false)
        }

        val channelElement =
            if (rootTag == "rss") {
                root.childElements("channel").firstOrNull() ?: root
            } else {
                root
            }

        val feedTitle = stripHtml(channelElement.firstChildText("title")).ifBlank { fallbackTitle }

        val entryElements =
            if (rootTag == "feed") {
                channelElement.childElements("entry")
            } else {
                val items = channelElement.childElements("item")
                if (items.isNotEmpty()) items else root.childElements("item")
            }

        val articles = entryElements.mapNotNull { entry ->
            val rawTitle = entry.firstChildText("title")
            val cleanTitle = stripHtml(rawTitle).ifBlank { "(Untitled)" }
            val link = extractEntryLink(entry)
            val summaryRaw =
                entry.firstChildText("content:encoded", "encoded", "content", "description", "summary")
            val cleanSummary = stripHtml(summaryRaw)
            val dateRaw = entry.firstChildText("pubDate", "published", "updated", "dc:date", "date")
            val publishedMs = parseDateMillis(dateRaw)
            val guid = entry.firstChildText("guid", "id")
            val author = extractEntryAuthor(entry)
            val stableSeed = guid.ifBlank { link.ifBlank { "$cleanTitle|$publishedMs" } }
            val articleId = sha256Short("$sourceId|$stableSeed")
            if (cleanTitle.isNotBlank() && (link.isNotBlank() || cleanSummary.isNotBlank())) {
                RssArticle(
                    id = articleId,
                    sourceId = sourceId,
                    sourceTitle = feedTitle,
                    title = cleanTitle,
                    summary = cleanSummary,
                    link = link,
                    publishedAtMillis = publishedMs,
                    author = stripHtml(author),
                )
            } else {
                null
            }
        }

        return ParsedRssFeed(
            feedTitle = feedTitle,
            articles = articles.distinctBy { it.id },
            isFeedDocument = true,
        )
    }

    fun discoverFeedUrlsFromHtml(html: String, baseUrl: String): List<String> {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull()
        val found = mutableListOf<String>()
        for (match in linkTagRegex.findAll(html)) {
            val attrs = match.groupValues[1]
            val rel = attrRelRegex.find(attrs)?.groupValues?.getOrNull(1).orEmpty()
            val type = attrTypeRegex.find(attrs)?.groupValues?.getOrNull(1).orEmpty().lowercase(Locale.ROOT)
            val href = attrHrefRegex.find(attrs)?.groupValues?.getOrNull(1).orEmpty().trim()
            if (href.isBlank()) continue
            val isAlternate = rel.split(whitespaceRegex).any { it.equals("alternate", ignoreCase = true) }
            val isFeedType =
                type.contains("rss") || type.contains("atom") || type == "application/xml" || type == "text/xml"
            if (isAlternate && isFeedType) {
                val resolved =
                    if (baseUri != null) {
                        runCatching { baseUri.resolve(href).toString() }.getOrDefault(href)
                    } else {
                        href
                    }
                if (resolved.startsWith("http://") || resolved.startsWith("https://")) {
                    found += resolved
                }
            }
        }
        return found.distinct()
    }

    fun parseOpml(xml: String): List<RssFeedSource> {
        val cleanedXml = xml.trimStart('\uFEFF', ' ', '\t', '\n', '\r')
        if (cleanedXml.isBlank()) return emptyList()
        val doc = parseXmlDocument(cleanedXml)
        val outlines = doc.getElementsByTagName("outline")
        val sources = mutableListOf<RssFeedSource>()
        for (i in 0 until outlines.length) {
            val el = outlines.item(i) as? Element ?: continue
            val xmlUrl =
                el.getAttribute("xmlUrl").ifBlank { el.getAttribute("xmlurl") }.trim()
            if (xmlUrl.isBlank()) continue
            val rawTitle =
                el.getAttribute("title").ifBlank { el.getAttribute("text") }.ifBlank { xmlUrl }
            sources += RssFeedSource(
                id = sha256Short(xmlUrl),
                title = stripHtml(rawTitle).ifBlank { xmlUrl },
                url = xmlUrl,
                enabled = true,
            )
        }
        return sources.distinctBy { it.url }
    }

    fun exportOpml(feeds: List<RssFeedSource>): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<opml version="2.0">""")
        appendLine("""  <head><title>Mindful Launcher RSS Feeds</title></head>""")
        appendLine("""  <body>""")
        feeds.forEach { feed ->
            val titleEsc = escapeXmlAttr(feed.title)
            val urlEsc = escapeXmlAttr(feed.url)
            appendLine("""    <outline type="rss" text="$titleEsc" title="$titleEsc" xmlUrl="$urlEsc" />""")
        }
        appendLine("""  </body>""")
        appendLine("""</opml>""")
    }

    fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        val withoutTags = raw.replace(htmlTagRegex, " ")
        val decoded = decodeHtmlEntities(withoutTags)
        return decoded.replace(whitespaceRegex, " ").trim()
    }

    fun parseDateMillis(raw: String): Long {
        val text = raw.trim()
        if (text.isBlank()) return 0L

        runCatching { return Instant.parse(text).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(text).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(text).toInstant().toEpochMilli() }

        for (formatter in rfcDateFormatters) {
            runCatching {
                return ZonedDateTime.parse(text, formatter).toInstant().toEpochMilli()
            }
            runCatching {
                return OffsetDateTime.parse(text, formatter).toInstant().toEpochMilli()
            }
        }
        return 0L
    }

    fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun parseXmlDocument(xml: String) =
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { isExpandEntityReferences = false }
        }.newDocumentBuilder().parse(InputSource(StringReader(xml)))

    private fun Element.childElements(vararg names: String): List<Element> {
        val wanted = names.map { it.lowercase(Locale.ROOT) }.toSet()
        val list = mutableListOf<Element>()
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE && node is Element) {
                if (wanted.isEmpty() || node.tagName.lowercase(Locale.ROOT) in wanted) {
                    list += node
                }
            }
        }
        return list
    }

    private fun Element.firstChildText(vararg tagNames: String): String {
        for (wanted in tagNames) {
            val match = childElements(wanted).firstOrNull()
            val text = match?.textContent?.trim().orEmpty()
            if (text.isNotBlank()) return text
        }
        return ""
    }

    private fun extractEntryLink(entry: Element): String {
        val links = entry.childElements("link")
        var fallback = ""
        for (link in links) {
            val href = link.getAttribute("href").trim()
            val rel = link.getAttribute("rel").trim()
            val text = link.textContent?.trim().orEmpty()
            val candidate = href.ifBlank { text }
            if (candidate.isBlank()) continue
            if (rel.equals("alternate", ignoreCase = true) || (href.isBlank() && text.isNotBlank())) {
                return candidate
            }
            if (fallback.isBlank()) {
                fallback = candidate
            }
        }
        return fallback
    }

    private fun extractEntryAuthor(entry: Element): String {
        val authorEl = entry.childElements("author", "dc:creator", "creator").firstOrNull() ?: return ""
        val nestedName = authorEl.firstChildText("name")
        return nestedName.ifBlank { authorEl.textContent?.trim().orEmpty() }
    }

    private fun decodeHtmlEntities(input: String): String {
        val named = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&rsquo;", "'")
            .replace("&lsquo;", "'")
            .replace("&rdquo;", "\"")
            .replace("&ldquo;", "\"")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        return numericEntityRegex.replace(named) { match ->
            val codeStr = match.groupValues[1]
            val codePoint =
                if (codeStr.startsWith("x", ignoreCase = true)) {
                    codeStr.substring(1).toIntOrNull(16)
                } else {
                    codeStr.toIntOrNull(10)
                }
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
    }

    private fun escapeXmlAttr(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
}
