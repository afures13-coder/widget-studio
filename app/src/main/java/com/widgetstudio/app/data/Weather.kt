package com.widgetstudio.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.URLEncoder

@Serializable
data class HourPoint(val time: String, val temp: Double, val code: Int, val precipProb: Int)

@Serializable
data class DayPoint(
    val date: String, val code: Int, val max: Double, val min: Double,
    val sunrise: String, val sunset: String, val precipProb: Int, val uvMax: Double,
)

@Serializable
data class WeatherSnapshot(
    val city: String,
    val lat: Double,
    val lon: Double,
    val fetchedAt: Long,
    val temp: Double,
    val feels: Double,
    val humidity: Int,
    val precipitation: Double,
    val windSpeed: Double,
    val windDir: Int,
    val code: Int,
    val isDay: Boolean,
    val uv: Double,
    val pressure: Double,
    val hourly: List<HourPoint>,
    val daily: List<DayPoint>,
    val aqi: Int? = null,
    val pm25: Double? = null,
)

@Serializable
data class GeoResult(val name: String, val admin: String, val country: String, val lat: Double, val lon: Double)

object WeatherCodes {
    /** WMO hava kodu → Türkçe açıklama */
    fun describe(code: Int): String = when (code) {
        0 -> "Açık"
        1 -> "Çoğunlukla açık"
        2 -> "Parçalı bulutlu"
        3 -> "Kapalı"
        45, 48 -> "Sisli"
        51, 53, 55 -> "Çisenti"
        56, 57 -> "Dondurucu çisenti"
        61 -> "Hafif yağmur"
        63 -> "Yağmurlu"
        65 -> "Kuvvetli yağmur"
        66, 67 -> "Dondurucu yağmur"
        71 -> "Hafif kar"
        73 -> "Karlı"
        75 -> "Yoğun kar"
        77 -> "Kar taneleri"
        80, 81 -> "Sağanak"
        82 -> "Kuvvetli sağanak"
        85, 86 -> "Kar sağanağı"
        95 -> "Gök gürültülü"
        96, 99 -> "Dolu ve fırtına"
        else -> "Bilinmiyor"
    }

    enum class Icon { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

    fun icon(code: Int): Icon = when (code) {
        0, 1 -> Icon.CLEAR
        2 -> Icon.PARTLY
        3 -> Icon.CLOUDY
        45, 48 -> Icon.FOG
        51, 53, 55, 56, 57 -> Icon.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> Icon.RAIN
        71, 73, 75, 77, 85, 86 -> Icon.SNOW
        95, 96, 99 -> Icon.STORM
        else -> Icon.CLOUDY
    }
}

object Units {
    fun temp(c: Double, unit: String): String =
        if (unit == "F") "${Math.round(c * 9 / 5 + 32)}°" else "${Math.round(c)}°"
    fun tempFull(c: Double, unit: String): String = temp(c, unit) + unit
}

class WeatherRepository(private val context: Context, private val settings: SettingsRepository) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val cacheFile get() = File(context.filesDir, "weather_cache.json")

    @Volatile private var memory: WeatherSnapshot? = null

    fun cached(): WeatherSnapshot? {
        memory?.let { return it }
        return runCatching { json.decodeFromString(WeatherSnapshot.serializer(), cacheFile.readText()) }
            .getOrNull()?.also { memory = it }
    }

    fun isStale(s: WeatherSnapshot?, maxAgeMin: Int): Boolean =
        s == null || System.currentTimeMillis() - s.fetchedAt > maxAgeMin * 60_000L

    /** Gerekirse ağdan yeniler; hata olursa önbellekteki son veriyi döndürür. */
    suspend fun refresh(force: Boolean = false): Result<WeatherSnapshot> {
        val s = settings.get()
        val current = cached()
        var name = s.cityName
        var lat = s.lat
        var lon = s.lon
        if (s.useLocation) lastKnownLocation()?.let { (la, lo) ->
            lat = la; lon = lo
            name = runCatching { reverseName(la, lo) }.getOrNull() ?: "Konumum"
        }
        val sameLocation = current != null && Math.abs(current.lat - lat) < 0.05 && Math.abs(current.lon - lon) < 0.05
        if (!force && sameLocation && !isStale(current, s.weatherIntervalMin)) return Result.success(current!!)
        return runCatching { fetch(name, lat, lon) }
            .onSuccess { snap ->
                memory = snap
                cacheFile.writeText(json.encodeToString(WeatherSnapshot.serializer(), snap))
            }
            .recoverCatching { e -> current ?: throw e }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnownLocation(): Pair<Double, Double>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val loc = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time } ?: return null
        return loc.latitude to loc.longitude
    }

    private suspend fun reverseName(lat: Double, lon: Double): String? {
        // Open-Meteo ters geokodlama sunmaz; en yakın yer adını Nominatim yerine cihazın Geocoder'ı ile buluruz.
        return runCatching {
            @Suppress("DEPRECATION")
            android.location.Geocoder(context, java.util.Locale("tr")).getFromLocation(lat, lon, 1)
                ?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        }.getOrNull()
    }

    suspend fun fetch(city: String, lat: Double, lon: Double): WeatherSnapshot {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,weather_code,wind_speed_10m,wind_direction_10m,is_day,uv_index,surface_pressure" +
            "&hourly=temperature_2m,weather_code,precipitation_probability" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,uv_index_max" +
            "&timezone=auto&forecast_days=7&forecast_hours=24"
        val root = json.parseToJsonElement(Http.get(url)).jsonObject
        val snap = parseForecast(root, city, lat, lon, System.currentTimeMillis())
        val aq = runCatching {
            val a = json.parseToJsonElement(
                Http.get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=european_aqi,pm2_5")
            ).jsonObject["current"]!!.jsonObject
            a["european_aqi"]?.jsonPrimitive?.intOrNull to a["pm2_5"]?.jsonPrimitive?.doubleOrNull
        }.getOrNull()
        return snap.copy(aqi = aq?.first, pm25 = aq?.second)
    }

    suspend fun searchCity(query: String): List<GeoResult> {
        val q = URLEncoder.encode(query, "UTF-8")
        val root = json.parseToJsonElement(Http.get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=10&language=tr&format=json")).jsonObject
        val arr = root["results"]?.jsonArray ?: return emptyList()
        return arr.map { e ->
            val o = e.jsonObject
            GeoResult(
                name = o["name"]!!.jsonPrimitive.content,
                admin = o["admin1"]?.jsonPrimitive?.content ?: "",
                country = o["country"]?.jsonPrimitive?.content ?: "",
                lat = o["latitude"]!!.jsonPrimitive.double,
                lon = o["longitude"]!!.jsonPrimitive.double,
            )
        }
    }

    companion object {
        fun parseForecast(root: JsonObject, city: String, lat: Double, lon: Double, now: Long): WeatherSnapshot {
            val c = root["current"]!!.jsonObject
            fun d(o: JsonObject, k: String) = o[k]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val h = root["hourly"]!!.jsonObject
            val ht = h["time"]!!.jsonArray
            val hourly = ht.indices.map { i ->
                HourPoint(
                    time = ht[i].jsonPrimitive.content,
                    temp = h["temperature_2m"]!!.jsonArray[i].jsonPrimitive.doubleOrNull ?: 0.0,
                    code = h["weather_code"]!!.jsonArray[i].jsonPrimitive.intOrNull ?: 0,
                    precipProb = h["precipitation_probability"]?.jsonArray?.get(i)?.jsonPrimitive?.intOrNull ?: 0,
                )
            }
            val dl = root["daily"]!!.jsonObject
            val dt = dl["time"]!!.jsonArray
            val daily = dt.indices.map { i ->
                DayPoint(
                    date = dt[i].jsonPrimitive.content,
                    code = dl["weather_code"]!!.jsonArray[i].jsonPrimitive.intOrNull ?: 0,
                    max = dl["temperature_2m_max"]!!.jsonArray[i].jsonPrimitive.doubleOrNull ?: 0.0,
                    min = dl["temperature_2m_min"]!!.jsonArray[i].jsonPrimitive.doubleOrNull ?: 0.0,
                    sunrise = dl["sunrise"]?.jsonArray?.get(i)?.jsonPrimitive?.content ?: "",
                    sunset = dl["sunset"]?.jsonArray?.get(i)?.jsonPrimitive?.content ?: "",
                    precipProb = dl["precipitation_probability_max"]?.jsonArray?.get(i)?.jsonPrimitive?.intOrNull ?: 0,
                    uvMax = dl["uv_index_max"]?.jsonArray?.get(i)?.jsonPrimitive?.doubleOrNull ?: 0.0,
                )
            }
            return WeatherSnapshot(
                city = city, lat = lat, lon = lon, fetchedAt = now,
                temp = d(c, "temperature_2m"), feels = d(c, "apparent_temperature"),
                humidity = c["relative_humidity_2m"]?.jsonPrimitive?.intOrNull ?: 0,
                precipitation = d(c, "precipitation"), windSpeed = d(c, "wind_speed_10m"),
                windDir = c["wind_direction_10m"]?.jsonPrimitive?.intOrNull ?: 0,
                code = c["weather_code"]?.jsonPrimitive?.int ?: 0,
                isDay = (c["is_day"]?.jsonPrimitive?.intOrNull ?: 1) == 1,
                uv = d(c, "uv_index"), pressure = d(c, "surface_pressure"),
                hourly = hourly, daily = daily,
            )
        }

        /** Önizlemelerde gerçek veri yoksa kullanılan örnek veri (UI'da "örnek veri" olarak etiketlenir). */
        fun sample(): WeatherSnapshot {
            val hours = (0 until 24).map { HourPoint("2026-01-01T%02d:00".format((9 + it) % 24), 14.0 + 5 * Math.sin(it / 4.0), listOf(0, 1, 2, 3, 61, 2)[it % 6], (it * 7) % 80) }
            val days = (0 until 7).map { DayPoint("2026-01-0${it + 1}", listOf(0, 2, 61, 3, 1, 71, 95)[it], 18.0 - it, 9.0 - it / 2.0, "2026-01-0${it + 1}T07:12", "2026-01-0${it + 1}T17:41", it * 12, 3.5) }
            return WeatherSnapshot("İstanbul", 41.0, 29.0, 0L, 17.0, 15.0, 64, 0.0, 14.0, 220, 2, true, 3.0, 1014.0, hours, days, 32, 8.0)
        }
    }
}
