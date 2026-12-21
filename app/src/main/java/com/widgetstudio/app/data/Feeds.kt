package com.widgetstudio.app.data

import android.content.Context
import android.util.Xml
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.net.URI

@Serializable
data class CurrencySnapshot(val base: String, val date: String, val rates: Map<String, Double>, val fetchedAt: Long)

@Serializable
data class RssItem(val title: String, val link: String = "", val source: String = "")

@Serializable
data class RssSnapshot(val url: String, val feedTitle: String, val items: List<RssItem> = emptyList(), val fetchedAt: Long) {
    val titles: List<String> get() = items.map { it.title }
}

/** RSS rehberindeki (veya kullanıcının eklediği) bir kaynak. */
@Serializable
data class FeedSource(val id: String, val name: String, val category: String, val url: String, val lang: String = "tr")

@Serializable
data class FeedDirectory(val version: Int = 1, val feeds: List<FeedSource>)

private val Context.rssStore by preferencesDataStore("rss_sources")

/**
 * Döviz: Avrupa Merkez Bankası (ECB) günlük referans kurları (Frankfurter API) – gerçek zamanlı değildir.
 * RSS: hazır kaynak rehberi + kullanıcının listesi + site adresinden otomatik akış bulma.
 */
class FeedRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun file(name: String) = File(context.cacheDir, "feed_$name.json")
    private val listKey = stringPreferencesKey("my_list")

    // ---------------- Döviz ----------------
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

    // ---------------- RSS rehberi ve kullanıcı listesi ----------------
    val directory: List<FeedSource> by lazy {
        runCatching {
            json.decodeFromString(FeedDirectory.serializer(), context.assets.open("rss_feeds.json").bufferedReader().use { it.readText() }).feeds
        }.getOrDefault(emptyList())
    }

    val myList: Flow<List<FeedSource>> = context.rssStore.data.map { p ->
        p[listKey]?.let { runCatching { json.decodeFromString(ListSerializer(FeedSource.serializer()), it) }.getOrNull() } ?: emptyList()
    }

    suspend fun myListNow(): List<FeedSource> = myList.first()

    suspend fun setMyList(list: List<FeedSource>) {
        context.rssStore.edit { it[listKey] = json.encodeToString(ListSerializer(FeedSource.serializer()), list.distinctBy { s -> s.url }) }
    }

    suspend fun add(s: FeedSource) = setMyList(myListNow() + s)
    suspend fun remove(url: String) = setMyList(myListNow().filterNot { it.url == url })

    // ---------------- RSS indirme ----------------
    private fun cacheName(key: String) = "rss_${key.hashCode()}"

    fun cachedRss(key: String): RssSnapshot? =
        runCatching { json.decodeFromString(RssSnapshot.serializer(), file(cacheName(key)).readText()) }.getOrNull()

    suspend fun rss(url: String, maxAgeMin: Int = 60, sourceName: String = ""): RssSnapshot? {
        if (url == LIST_ALL) return combined(maxAgeMin)
        if (!url.startsWith("https://")) return null
        val c = cachedRss(url)
        if (c != null && System.currentTimeMillis() - c.fetchedAt < maxAgeMin * 60_000L) return c
        return runCatching {
            val (title, items) = parseRss(Http.get(url))
            val src = sourceName.ifBlank { title }
            RssSnapshot(url, title, items.take(25).map { it.copy(source = src) }, System.currentTimeMillis())
                .also { file(cacheName(url)).writeText(json.encodeToString(RssSnapshot.serializer(), it)) }
        }.getOrElse { c }
    }

    /** Kullanıcının listesindeki tüm kaynaklardan başlıkları sırayla harmanlar. */
    suspend fun combined(maxAgeMin: Int = 60): RssSnapshot? {
        val list = myListNow().take(12)
        if (list.isEmpty()) return null
        val snaps = list.mapNotNull { s -> rss(s.url, maxAgeMin, s.name) }
        val merged = mutableListOf<RssItem>()
        var i = 0
        while (merged.size < 40 && snaps.any { it.items.size > i }) {
            snaps.forEach { s -> s.items.getOrNull(i)?.let { merged += it } }
            i++
        }
        return RssSnapshot(LIST_ALL, "Listem · ${list.size} kaynak", merged, System.currentTimeMillis())
            .also { file(cacheName(LIST_ALL)).writeText(json.encodeToString(RssSnapshot.serializer(), it)) }
    }

    /** Bir web sitesinin sayfasından RSS/Atom akış adreslerini bulur (<link rel="alternate">, sonra yaygın yollar). */
    suspend fun discover(site: String): List<String> {
        val base = (if (site.startsWith("http")) site else "https://$site").replace("http://", "https://").trimEnd('/')
        val found = linkedSetOf<String>()
        runCatching {
            val html = Http.get(base)
            // Doğrudan bir akışsa
            if (html.trimStart().let { it.startsWith("<?xml") || it.startsWith("<rss") || it.startsWith("<feed") }) found += base
            Regex("<link[^>]+>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }
                .filter { it.contains("application/rss+xml", true) || it.contains("application/atom+xml", true) }
                .mapNotNull { Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
                .forEach { href -> found += URI(base + "/").resolve(href.replace("&amp;", "&")).toString().replace("http://", "https://") }
        }
        if (found.isEmpty()) for (p in listOf("/feed", "/rss", "/rss.xml", "/feed.xml", "/atom.xml", "/index.xml")) {
            val u = base + p
            if (runCatching { parseRss(Http.get(u)).second.isNotEmpty() }.getOrDefault(false)) { found += u; break }
        }
        return found.toList()
    }

    companion object {
        const val LIST_ALL = "list:all"

        /** RSS 2.0, RDF ve Atom: başlık + bağlantı. */
        fun parseRss(xml: String): Pair<String, List<RssItem>> {
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(xml.reader())
            var feedTitle = ""
            val items = mutableListOf<RssItem>()
            var inItem = false
            var title = ""
            var link = ""
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    when (p.name.substringAfter(':')) {
                        "item", "entry" -> { inItem = true; title = ""; link = "" }
                        "title" -> { val t = p.nextText().trim(); if (inItem) title = t else if (feedTitle.isEmpty()) feedTitle = t }
                        "link" -> if (inItem) {
                            val href = p.getAttributeValue(null, "href")
                            val rel = p.getAttributeValue(null, "rel")
                            if (href != null) { if (rel == null || rel == "alternate") link = href } else link = runCatching { p.nextText().trim() }.getOrDefault("")
                        }
                    }
                } else if (ev == XmlPullParser.END_TAG && (p.name.substringAfter(':') == "item" || p.name.substringAfter(':') == "entry")) {
                    if (title.isNotBlank()) items += RssItem(title.replace(Regex("\\s+"), " "), link)
                    inItem = false
                }
                ev = p.next()
            }
            return feedTitle to items
        }
    }
}
