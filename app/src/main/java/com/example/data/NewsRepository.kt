package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.TimeUnit

object NewsRepository {
    private const val PREF_NEWS = "museng_news"
    private const val KEY_CACHE = "cached_headlines_v2"
    private const val KEY_UPDATED_AT = "updated_at"

    private val feeds = listOf(
        "ANTARA" to "https://www.antaranews.com/rss/terkini.xml",
        "CNN ID" to "https://www.cnnindonesia.com/nasional/rss",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    fun loadCached(context: Context): List<NewsHeadline> {
        val raw = context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE)
            .getString(KEY_CACHE, "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size >= 2 && parts[1].isNotBlank()) {
                    NewsHeadline(
                        source = parts[0],
                        title = parts[1],
                        link = parts.getOrNull(2).orEmpty(),
                    )
                } else null
            }
            .toList()
    }

    suspend fun refreshFromRss(context: Context): List<NewsHeadline> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<NewsHeadline>()
        for ((source, url) in feeds) {
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MusengOffice/24.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val xml = response.body?.string().orEmpty()
                        collected += parseRss(xml, source, limit = 6)
                    }
                }
            }
        }
        if (collected.isNotEmpty()) {
            val serialized = collected.take(12).joinToString("\n") {
                "${it.source.replace("\t", " ")}\t${it.title.replace("\t", " ").replace("\n", " ")}\t${it.link.replace("\t", "")}"
            }
            context.getSharedPreferences(PREF_NEWS, Context.MODE_PRIVATE).edit {
                putString(KEY_CACHE, serialized)
                putLong(KEY_UPDATED_AT, System.currentTimeMillis())
            }
            collected.take(12)
        } else {
            loadCached(context)
        }
    }

    private fun parseRss(xml: String, source: String, limit: Int): List<NewsHeadline> {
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

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && items.size < limit) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name?.lowercase().orEmpty()
                    if (name == "item") {
                        insideItem = true
                        title = ""
                        link = ""
                    } else if (insideItem) {
                        currentTag = name
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        when (currentTag) {
                            "title" -> title += parser.text.orEmpty()
                            "link" -> link += parser.text.orEmpty()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name?.lowercase().orEmpty()
                    if (name == "item" && insideItem) {
                        val cleanTitle = title.trim().replace(Regex("\\s+"), " ")
                        if (cleanTitle.isNotEmpty()) {
                            items += NewsHeadline(cleanTitle, source, link.trim())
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
}
