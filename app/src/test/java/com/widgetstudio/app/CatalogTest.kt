package com.widgetstudio.app

import com.widgetstudio.app.catalog.Category
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.catalog.WidgetPack
import com.widgetstudio.app.catalog.WidgetSizes
import com.widgetstudio.app.data.TurkishHolidays
import com.widgetstudio.app.data.Units
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.data.WeatherRepository
import com.widgetstudio.app.studio.StudioDesign
import com.widgetstudio.app.studio.StudioElement
import com.widgetstudio.app.widget.paint.ToolPainters
import com.widgetstudio.app.widget.render.Layouts
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar

class CatalogTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val packs: List<WidgetPack> by lazy {
        val dir = listOf(File("src/main/assets/packs"), File("app/src/main/assets/packs")).first { it.exists() }
        dir.listFiles { f -> f.extension == "json" }!!.sorted().map { json.decodeFromString(WidgetPack.serializer(), it.readText()) }
    }
    private val designs get() = packs.flatMap { it.designs }

    @Test fun allPacksParse() = assertTrue("en az 9 paket bekleniyor", packs.size >= 9)

    @Test fun designIdsAreUnique() {
        val ids = designs.map { it.id }
        assertEquals("Tekrarlanan tasarım ID: ${ids.groupBy { it }.filter { it.value.size > 1 }.keys}", ids.size, ids.toSet().size)
    }

    @Test fun everyDesignUsesASupportedLayout() {
        val bad = designs.filterNot { Layouts.isSupported(it.kind, it.layout) }.map { "${it.id}:${it.layout}" }
        assertTrue("Desteklenmeyen şablonlar: $bad", bad.isEmpty())
    }

    @Test fun everyLayoutIsUsedAtLeastOnce() {
        val used = designs.map { it.kind to it.layout }.toSet()
        val unused = Layouts.byKind.flatMap { (k, ls) -> ls.map { k to it } }.filterNot { it in used }.filterNot { it.second in setOf("flip_only", "flip_row") && it in used }
        assertTrue("Kullanılmayan şablonlar: $unused", unused.isEmpty())
    }

    @Test fun sizesAreValid() {
        designs.forEach { d ->
            assertTrue("${d.id} boyut yok", d.sizes.isNotEmpty())
            d.sizes.forEach { s -> assertTrue("${d.id} geçersiz boyut $s", s in WidgetSizes.all) }
        }
    }

    @Test fun collectionTargetsAreMet() {
        val count = designs.groupingBy { it.kind }.eachCount()
        assertTrue(designs.count { it.categoryEnum == Category.HTC && it.kind == WidgetKind.FLIP } >= 15)
        assertTrue("saat >= 40", (count[WidgetKind.FLIP] ?: 0) + (count[WidgetKind.DIGITAL] ?: 0) + (count[WidgetKind.ANALOG] ?: 0) >= 40)
        assertTrue("hava >= 20", (count[WidgetKind.WEATHER] ?: 0) >= 20)
    }

    @Test fun htcFlipNamesPresent() {
        val names = designs.map { it.name }.toSet()
        listOf("HTC Classic Flip", "HTC Classic Flip Weather", "HTC Black Flip", "HTC White Flip", "HTC Transparent Flip", "HTC Minimal Flip", "HTC 3D Flip",
            "HTC Retro Flip", "HTC Neon Flip", "HTC Premium Weather Clock", "HTC Large Flip", "HTC Compact Flip", "HTC Sense Inspired Edition",
            "HTC Midnight Edition", "HTC Silver Edition").forEach { assertTrue("$it eksik", it in names) }
    }

    @Test fun widgetSizeDp() {
        val (w, h) = WidgetSizes.dp("4x2")
        assertTrue(w in 250..330 && h in 110..170)
        assertTrue(WidgetSizes.dp("1x1").first >= 50)
    }

    @Test fun units() {
        assertEquals("21°", Units.temp(21.4, "C"))
        assertEquals("70°", Units.temp(21.1, "F"))
        assertEquals("Açık", WeatherCodes.describe(0))
        assertEquals(WeatherCodes.Icon.STORM, WeatherCodes.icon(95))
    }

    @Test fun parseOpenMeteo() {
        val raw = """{"current":{"temperature_2m":12.3,"apparent_temperature":10.1,"relative_humidity_2m":70,"precipitation":0.2,"weather_code":61,"wind_speed_10m":12.0,"wind_direction_10m":200,"is_day":0,"uv_index":0.0,"surface_pressure":1012.0},
            "hourly":{"time":["2026-01-01T10:00","2026-01-01T11:00"],"temperature_2m":[12.0,13.0],"weather_code":[61,3],"precipitation_probability":[80,40]},
            "daily":{"time":["2026-01-01"],"weather_code":[61],"temperature_2m_max":[14.0],"temperature_2m_min":[8.0],"sunrise":["2026-01-01T07:30"],"sunset":["2026-01-01T17:00"],"precipitation_probability_max":[85],"uv_index_max":[1.5]}}"""
        val s = WeatherRepository.parseForecast(json.parseToJsonElement(raw).jsonObject, "Test", 1.0, 2.0, 5L)
        assertEquals(12.3, s.temp, 0.001)
        assertEquals(false, s.isDay)
        assertEquals(2, s.hourly.size)
        assertEquals(85, s.daily.first().precipProb)
    }

    @Test fun holidaysUpcoming() {
        val c = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 28) }
        val next = TurkishHolidays.upcoming(c, 1).first()
        assertEquals(1, next.first)
        assertEquals("Cumhuriyet Bayramı", next.second.name)
    }

    @Test fun daysBetween() {
        val a = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1, 23, 0) }.timeInMillis
        val b = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 11, 1, 0) }.timeInMillis
        assertEquals(10L, ToolPainters.daysBetween(a, b))
    }

    @Test fun studioRoundTrip() {
        val d = StudioDesign("X", elements = listOf(StudioElement(type = "clock", size = 40f), StudioElement(type = "text", text = "Merhaba")))
        val back = StudioDesign.decode(d.encode())
        assertEquals(d.name, back.name)
        assertEquals(2, back.elements.size)
        assertEquals("Merhaba", back.elements[1].text)
    }

    @Test fun optionsIndependentPerInstanceSerialization() {
        val a = WidgetOptions(use24h = true, accent = "#FF0000", counter = 3)
        val enc = Json.encodeToString(WidgetOptions.serializer(), a)
        assertEquals(a, Json.decodeFromString(WidgetOptions.serializer(), enc))
    }

    /** Ana ekran widget'ları yalnızca RemoteViews'in izin verdiği görünümleri kullanabilir (ör. düz View yasak). */
    @Test fun remoteViewsLayoutsUseOnlyAllowedViews() {
        val allowed = setOf("FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout", "AnalogClock", "Button", "Chronometer", "ImageButton",
            "ImageView", "ProgressBar", "TextView", "ViewFlipper", "ListView", "GridView", "StackView", "AdapterViewFlipper", "TextClock")
        val dir = listOf(File("src/main/res/layout"), File("app/src/main/res/layout")).first { it.exists() }
        val bad = dir.listFiles { f -> f.name.startsWith("w_") || f.name.startsWith("part_") }!!.flatMap { f ->
            Regex("<([A-Za-z.]+)[\\s>/]").findAll(f.readText()).map { it.groupValues[1] }.filter { it != "xml" && it !in allowed }.map { "${f.name}: $it" }.toList()
        }
        assertTrue("RemoteViews'te izin verilmeyen görünümler: $bad", bad.isEmpty())
    }

    @Test fun rssDirectoryIsValid() {
        val f = listOf(File("src/main/assets/rss_feeds.json"), File("app/src/main/assets/rss_feeds.json")).first { it.exists() }
        val d = json.decodeFromString(com.widgetstudio.app.data.FeedDirectory.serializer(), f.readText())
        assertTrue(d.feeds.size >= 30)
        assertTrue(d.feeds.all { it.url.startsWith("https://") })
        assertEquals(d.feeds.size, d.feeds.map { it.id }.toSet().size)
    }
}
