package com.dailydigest.edge.sources

import com.dailydigest.edge.data.RssSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Fetches and parses RSS 2.0 and Atom feeds on-device using the platform
 * [XmlPullParser] — no third-party feed library. Handles the common element names
 * for both formats and normalises everything into [FeedItem].
 */
class RssFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {

    /** Fetch a single source, keeping only items within [windowHours], capped at [limit]. */
    suspend fun fetch(source: RssSource, windowHours: Int, limit: Int): List<FeedItem> =
        withContext(Dispatchers.IO) {
            val xml = download(source.url)
            val cutoff = System.currentTimeMillis() - windowHours * 3600_000L
            parse(xml, source)
                .filter { it.publishedMillis == null || it.publishedMillis >= cutoff }
                .take(limit)
        }

    private fun download(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DailyDigestEdge/1.0 (+on-device)")
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string() ?: error("empty body")
        }
    }

    private fun parse(xml: String, source: RssSource): List<FeedItem> {
        val items = mutableListOf<FeedItem>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(xml.reader())

        var inItem = false
        var title = StringBuilder()
        var summary = StringBuilder()
        var link = StringBuilder()
        var date = StringBuilder()
        var current: StringBuilder? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "item", "entry" -> {
                            inItem = true
                            title = StringBuilder(); summary = StringBuilder()
                            link = StringBuilder(); date = StringBuilder()
                        }
                        "title" -> if (inItem) current = title
                        "description", "summary", "content" -> if (inItem) current = summary
                        "pubdate", "published", "updated", "dc:date" -> if (inItem) current = date
                        "link" -> if (inItem) {
                            // Atom links carry the URL in an href attribute.
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) link.append(href) else current = link
                        }
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT ->
                    current?.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name.lowercase()) {
                        "item", "entry" -> {
                            if (inItem && title.isNotBlank()) {
                                items += FeedItem(
                                    title = clean(title.toString()),
                                    summary = clean(summary.toString()).take(400),
                                    link = link.toString().trim(),
                                    source = source.name,
                                    category = source.category,
                                    publishedMillis = parseDate(date.toString().trim()),
                                )
                            }
                            inItem = false
                        }
                    }
                    current = null
                }
            }
            event = parser.next()
        }
        return items
    }

    /** Strip HTML tags and collapse whitespace from a feed summary/title. */
    private fun clean(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&#39;", "'").replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun parseDate(raw: String): Long? {
        if (raw.isBlank()) return null
        for (fmt in DATE_FORMATS) {
            try {
                return SimpleDateFormat(fmt, Locale.US).parse(raw)?.time
            } catch (_: Exception) { /* try next */ }
        }
        return null
    }

    companion object {
        private val DATE_FORMATS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",   // RFC 822 (RSS)
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX",       // ISO 8601 (Atom)
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        )
    }
}
