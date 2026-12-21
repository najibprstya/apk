package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class NewsRefreshResult(
    val headlines: List<NewsHeadline>,
    val updatedFromNetwork: Boolean,
)

object NewsRepository {
    private const val PREF_NEWS = "museng_news"
    private const val KEY_CACHE = "cached_headlines_v5"
    private const val KEY_UPDATED_AT = "updated_at"
    const val AUTO_REFRESH_INTERVAL_MS = 10L * 60L * 1000L // Auto-refresh every 10 minutes
    const val REFRESH_INTERVAL_24H_MS = 24L * 60L * 60L * 1000L

    private val feeds = listOf(
        "GOOGLE ID" to "https://news.google.com/rss?hl=id&gl=ID&ceid=ID:id",
        "ANTARA" to "https://www.antaranews.com/rss/terkini.xml",
        "DETIK" to "https://news.detik.com/rss",
        "REPUBLIKA" to "https://www.republika.co.id/rss",
        "SUARA" to "https://www.suara.com/rss",
        "CNN ID" to "https://www.cnnindonesia.com/nasional/rss",
        "CNN TEK" to "https://www.cnnindonesia.com/teknologi/rss",
        "CNBC ID" to "https://www.cnbcindonesia.com/news/rss",
        "TEMPO" to "https://rss.tempo.co/nasional",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun lastUpdatedAtMs(context: Context): Long =
        context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE)
            .getLong(KEY_UPDATED_AT, 0L)

    fun isCacheStale(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastUpdatedAtMs(context)
        return last <= 0L || (nowMs - last) >= AUTO_REFRESH_INTERVAL_MS
    }

    fun isCacheStale24h(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        isCacheStale(context, nowMs)

    fun loadCached(context: Context): List<NewsHeadline> {
        val sp = context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_CACHE, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        val now = System.currentTimeMillis()
        return raw.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size >= 2 && parts[1].isNotBlank()) {
                    val pubMs = parts.getOrNull(3)?.toLongOrNull() ?: 0L
                    NewsHeadline(
                        source = parts[0],
                        title = parts[1],
                        link = parts.getOrNull(2).orEmpty(),
                        publishedAtMs = pubMs,
                        publishedLabel = formatRelative(pubMs, now),
                    )
                } else null
            }
            .toList()
    }

    suspend fun refreshWithStatus(context: Context): NewsRefreshResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cutoff24h = now - REFRESH_INTERVAL_24H_MS

        val perFeedLists = coroutineScope {
            feeds.map { (defaultSource, url) ->
                async {
                    runCatching {
                        val request = Request.Builder()
                            .url(url)
                            .header(
                                "User-Agent",
                                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
                            )
                            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                            .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8")
                            .build()
                        client.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                val xml = response.body?.string().orEmpty()
                                parseFeed(xml, defaultSource, limit = 10, nowMs = now)
                            } else emptyList()
                        }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll()
        }

        val prioritizedLists = perFeedLists.map { list ->
            val fresh = list
                .filter { it.publishedAtMs == 0L || it.publishedAtMs >= cutoff24h }
                .sortedByDescending { it.publishedAtMs }
            fresh.ifEmpty { list.sortedByDescending { it.publishedAtMs } }
        }

        val interleaved = mutableListOf<NewsHeadline>()
        val seenTitles = mutableSetOf<String>()
        val maxLen = prioritizedLists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in prioritizedLists) {
                val item = list.getOrNull(i) ?: continue
                val key = item.title.lowercase().replace(Regex("[^a-z0-9]"), "").take(44)
                if (key.length >= 8 && seenTitles.add(key)) {
                    interleaved += item
                }
            }
        }

        val finalItems = interleaved
            .sortedByDescending { it.publishedAtMs }
            .take(28)

        if (finalItems.isNotEmpty()) {
            val serialized = finalItems.joinToString("\n") {
                "${it.source.replace("\t", " ")}\t${it.title.replace("\t", " ").replace("\n", " ")}\t${it.link.replace("\t", "")}\t${it.publishedAtMs}"
            }
            context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE).edit {
                putString(KEY_CACHE, serialized)
                putLong(KEY_UPDATED_AT, now)
            }
            NewsRefreshResult(headlines = finalItems, updatedFromNetwork = true)
        } else {
            NewsRefreshResult(headlines = loadCached(context), updatedFromNetwork = false)
        }
    }

    suspend fun refreshFromRss(context: Context): List<NewsHeadline> =
        refreshWithStatus(context).headlines

    private fun parseFeed(xml: String, defaultSource: String, limit: Int, nowMs: Long): List<NewsHeadline> {
        if (xml.isBlank()) return emptyList()
        val items = mutableListOf<NewsHeadline>()
        runCatching {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var insideItem = false
            var currentTag = ""
            var title = ""
            var link = ""
            var pubDateRaw = ""
            var itemSource = ""

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && items.size < limit) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name?.lowercase().orEmpty()
                        if (name == "item" || name == "entry") {
                            insideItem = true
                            title = ""
                            link = ""
                            pubDateRaw = ""
                            itemSource = ""
                        } else if (insideItem) {
                            currentTag = name
                            if (name == "link" && link.isBlank()) {
                                parser.getAttributeValue(null, "href")?.takeIf { it.isNotBlank() }?.let {
                                    link = it
                                }
                            }
                        }
                    }
                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                        if (insideItem) {
                            val txt = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> title += txt
                                "link" -> if (txt.isNotBlank()) link += txt
                                "pubdate", "dc:date", "published", "updated" -> pubDateRaw += txt
                                "source" -> itemSource += txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name?.lowercase().orEmpty()
                        if ((name == "item" || name == "entry") && insideItem) {
                            var cleanTitle = decodeBasicEntities(title)
                                .replace(Regex("<[^>]*>"), "")
                                .replace(Regex("\\s+"), " ")
                                .trim()
                            var sourceLabel = itemSource.trim().uppercase()
                            if (defaultSource == "GOOGLE ID" && cleanTitle.contains(" - ")) {
                                val splitIdx = cleanTitle.lastIndexOf(" - ")
                                val tail = cleanTitle.substring(splitIdx + 3).trim()
                                if (tail.length in 2..28) {
                                    if (sourceLabel.isBlank()) sourceLabel = tail.uppercase()
                                    cleanTitle = cleanTitle.substring(0, splitIdx).trim()
                                }
                            }
                            if (sourceLabel.isBlank()) sourceLabel = defaultSource
                            if (cleanTitle.isNotEmpty()) {
                                val pubMs = parsePubDateMs(pubDateRaw.trim())
                                items += NewsHeadline(
                                    title = cleanTitle,
                                    source = sourceLabel.take(18),
                                    link = link.trim(),
                                    publishedAtMs = pubMs,
                                    publishedLabel = formatRelative(pubMs, nowMs),
                                )
                            }
                            insideItem = false
                        }
                        if (name == currentTag) currentTag = ""
                    }
                }
                event = parser.next()
            }
        }
        return items
    }

    private fun parsePubDateMs(raw: String): Long {
        if (raw.isBlank()) return 0L
        val normalized = raw.trim().replace(Regex("\\s+"), " ")
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
        )
        for (pattern in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                }
                fmt.parse(normalized)?.time?.let { return it }
            }
        }
        return 0L
    }

    private fun formatRelative(pubMs: Long, nowMs: Long): String {
        if (pubMs <= 0L) return "Terbaru"
        val diffMin = ((nowMs - pubMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 5L -> "Baru saja"
            diffMin < 60L -> "$diffMin mnt lalu"
            diffMin < 24L * 60L -> "${diffMin / 60L} jam lalu"
            else -> "${(diffMin / (24L * 60L)).coerceAtLeast(1L)} hr lalu"
        }
    }

    private fun decodeBasicEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&rsquo;", "'")
        .replace("&lsquo;", "'")
        .replace("&rdquo;", "\"")
        .replace("&ldquo;", "\"")
        .replace("&ndash;", "-")
        .replace("&mdash;", "-")
}
