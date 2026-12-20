package com.widgetstudio.app.data

import android.content.Context
import android.util.Xml
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.xmlpull.v1.XmlPullParser
import java.io.File

@Serializable
data class CurrencySnapshot(val base: String, val date: String, val rates: Map<String, Double>, val fetchedAt: Long)

@Serializable
data class RssSnapshot(val url: String, val feedTitle: String, val titles: List<String>, val fetchedAt: Long)

/**
 * Döviz: Avrupa Merkez Bankası (ECB) günlük referans kurları (Frankfurter API).
 * Gerçek zamanlı değildir; widget'ta kurun tarihi her zaman gösterilir.
 */
class FeedRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private fun file(name: String) = File(context.cacheDir, "feed_$name.json")

    fun cachedCurrency(base: String): CurrencySnapshot? =
        runCatching { json.decodeFromString(CurrencySnapshot.serializer(), file("cur_$base").readText()) }.getOrNull()

    suspend fun currency(base: String, maxAgeMin: Int = 180): CurrencySnapshot? {
        val c = cachedCurrency(base)
        if (c != null && System.currentTimeMillis() - c.fetchedAt < maxAgeMin * 60_000L) return c
        return runCatching {
            val o = json.parseToJsonElement(Http.get("https://api.frankfurter.app/latest?from=$base")).jsonObject
            val rates = o["rates"]!!.jsonObject.mapValues { it.value.jsonPrimitive.double }
            CurrencySnapshot(base, o["date"]!!.jsonPrimitive.content, rates, System.currentTimeMillis())
                .also { file("cur_$base").writeText(json.encodeToString(CurrencySnapshot.serializer(), it)) }
        }.getOrElse { c }
    }

    fun cachedRss(url: String): RssSnapshot? =
        runCatching { json.decodeFromString(RssSnapshot.serializer(), file("rss_${url.hashCode()}").readText()) }.getOrNull()

    suspend fun rss(url: String, maxAgeMin: Int = 60): RssSnapshot? {
        if (!url.startsWith("https://")) return null
        val c = cachedRss(url)
        if (c != null && System.currentTimeMillis() - c.fetchedAt < maxAgeMin * 60_000L) return c
        return runCatching {
            val (title, items) = parseRss(Http.get(url))
            RssSnapshot(url, title, items.take(8), System.currentTimeMillis())
                .also { file("rss_${url.hashCode()}").writeText(json.encodeToString(RssSnapshot.serializer(), it)) }
        }.getOrElse { c }
    }

    companion object {
        /** RSS 2.0 ve Atom başlıklarını ayrıştırır. */
        fun parseRss(xml: String): Pair<String, List<String>> {
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(xml.reader())
            var feedTitle = ""
            val titles = mutableListOf<String>()
            var inItem = false
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    when (p.name) {
                        "item", "entry" -> inItem = true
                        "title" -> {
                            val t = p.nextText().trim()
                            if (inItem) titles += t else if (feedTitle.isEmpty()) feedTitle = t
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG && (p.name == "item" || p.name == "entry")) inItem = false
                ev = p.next()
            }
            return feedTitle to titles
        }
    }
}
