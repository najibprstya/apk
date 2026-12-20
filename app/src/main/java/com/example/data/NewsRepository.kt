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

object NewsRepository {
    private const val PREF_NEWS = "museng_news"
    private const val KEY_CACHE = "cached_headlines_v4"
    private const val KEY_UPDATED_AT = "updated_at"
    const val REFRESH_INTERVAL_24H_MS = 24L * 60L * 60L * 1000L

    private val feeds = listOf(
        "ANTARA" to "https://www.antaranews.com/rss/terkini.xml",
        "CNN ID" to "https://www.cnnindonesia.com/nasional/rss",
        "CNN TREN" to "https://www.cnnindonesia.com/hiburan/rss",
        "CNN TEK" to "https://www.cnnindonesia.com/teknologi/rss",
        "TEMPO" to "https://rss.tempo.co/nasional",
        "CNBC ID" to "https://www.cnbcindonesia.com/news/rss",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    fun lastUpdatedAtMs(context: Context): Long =
        context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE)
            .getLong(KEY_UPDATED_AT, 0L)

    fun isCacheStale24h(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastUpdatedAtMs(context)
        return last <= 0L || (nowMs - last) >= REFRESH_INTERVAL_24H_MS
    }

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
                        publishedLabel = formatRelative24h(pubMs, now),
                    )
                } else null
            }
            .toList()
    }

    suspend fun refreshFromRss(context: Context): List<NewsHeadline> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cutoff24h = now - REFRESH_INTERVAL_24H_MS

        val perFeedLists = coroutineScope {
            feeds.map { (source, url) ->
                async {
                    runCatching {
                        val request = Request.Builder()
                            .url(url)
                            .header("User-Agent", "MusengOffice/25.0")
                            .build()
                        client.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                val xml = response.body?.string().orEmpty()
                                parseRss(xml, source, limit = 8, nowMs = now)
                            } else emptyList()
                        }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll()
        }

        // Prioritize headlines published within the last 24 hours; keep undated/latest as backup
        val prioritizedLists = perFeedLists.map { list ->
            val fresh24h = list.filter { it.publishedAtMs == 0L || it.publishedAtMs >= cutoff24h }
            fresh24h.ifEmpty { list }
        }

        // Round-robin interleave so headlines mix trending news, entertainment, tech & national!
        val interleaved = mutableListOf<NewsHeadline>()
        val seenTitles = mutableSetOf<String>()
        val maxLen = prioritizedLists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in prioritizedLists) {
                val item = list.getOrNull(i) ?: continue
                val key = item.title.lowercase().take(48)
                if (seenTitles.add(key)) {
                    interleaved += item
                }
            }
        }

        val finalItems = interleaved.take(24)
        if (finalItems.isNotEmpty()) {
            val serialized = finalItems.joinToString("\n") {
                "${it.source.replace("\t", " ")}\t${it.title.replace("\t", " ").replace("\n", " ")}\t${it.link.replace("\t", "")}\t${it.publishedAtMs}"
            }
            context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE).edit {
                putString(KEY_CACHE, serialized)
                putLong(KEY_UPDATED_AT, now)
            }
            finalItems
        } else {
            loadCached(context)
        }
    }

    private fun parseRss(xml: String, source: String, limit: Int, nowMs: Long): List<NewsHeadline> {
        if (xml.isBlank()) return emptyList()
        val items = mutableListOf<NewsHeadline>()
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

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && items.size < limit) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name?.lowercase().orEmpty()
                    if (name == "item") {
                        insideItem = true
                        title = ""
                        link = ""
                        pubDateRaw = ""
                    } else if (insideItem) {
                        currentTag = name
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        when (currentTag) {
                            "title" -> title += parser.text.orEmpty()
                            "link" -> link += parser.text.orEmpty()
                            "pubdate", "dc:date", "published" -> pubDateRaw += parser.text.orEmpty()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name?.lowercase().orEmpty()
                    if (name == "item" && insideItem) {
                        val cleanTitle = decodeBasicEntities(title)
                            .replace(Regex("<[^>]*>"), "")
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (cleanTitle.isNotEmpty()) {
                            val pubMs = parsePubDateMs(pubDateRaw.trim())
                            items += NewsHeadline(
                                title = cleanTitle,
                                source = source,
                                link = link.trim(),
                                publishedAtMs = pubMs,
                                publishedLabel = formatRelative24h(pubMs, nowMs),
                            )
                        }
                        insideItem = false
                    }
                    if (name == currentTag) currentTag = ""
                }
            }
            event = parser.next()
        }
        return items
    }

    private fun parsePubDateMs(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
        )
        for (pattern in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                }
                fmt.parse(raw)?.time?.let { return it }
            }
        }
        return 0L
    }

    private fun formatRelative24h(pubMs: Long, nowMs: Long): String {
        if (pubMs <= 0L) return "Update 24 jam"
        val diffMin = ((nowMs - pubMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 10L -> "Baru saja"
            diffMin < 60L -> "$diffMin mnt lalu"
            diffMin < 24L * 60L -> "${diffMin / 60L} jam lalu"
            else -> "24 jam terakhir"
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
