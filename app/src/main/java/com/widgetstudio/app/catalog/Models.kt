package com.widgetstudio.app.catalog

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Bir widget'ın hangi AppWidgetProvider tarafından barındırıldığını belirler. */
@Serializable
enum class WidgetKind(val providerKey: String, val title: String) {
    @SerialName("FLIP") FLIP("flip", "HTC Flip Saat"),
    @SerialName("DIGITAL") DIGITAL("digital", "Dijital Saat"),
    @SerialName("ANALOG") ANALOG("analog", "Analog Saat"),
    @SerialName("WEATHER") WEATHER("weather", "Hava Durumu"),
    @SerialName("CALENDAR") CALENDAR("calendar", "Takvim"),
    @SerialName("SYSTEM") SYSTEM("system", "Pil ve Sistem"),
    @SerialName("MUSIC") MUSIC("music", "Müzik"),
    @SerialName("PHOTO") PHOTO("photo", "Fotoğraf"),
    @SerialName("NOTE") NOTE("note", "Notlar"),
    @SerialName("TOOL") TOOL("tool", "Araçlar"),
    @SerialName("STUDIO") STUDIO("studio", "Stüdyo");

    companion object {
        fun fromProviderKey(key: String): WidgetKind? = entries.firstOrNull { it.providerKey == key }
    }
}

/** Kullanıcıya gösterilen kategori. */
enum class Category(val key: String, val title: String) {
    HTC("htc", "HTC Classics"),
    CLOCK("clock", "Saatler"),
    WEATHER("weather", "Hava Durumu"),
    CALENDAR("calendar", "Takvim ve Zaman"),
    SYSTEM("system", "Pil ve Sistem"),
    MUSIC("music", "Müzik ve Medya"),
    PHOTO("photo", "Fotoğraf"),
    NOTES("notes", "Notlar"),
    PRODUCTIVITY("productivity", "Üretkenlik"),
    COUNTER("counter", "Sayaçlar"),
    SHORTCUT("shortcut", "Kısayollar"),
    OTHER("other", "Diğer");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

/** Görsel stil parametreleri – renderer'lar bunları yorumlar. */
@Serializable
data class DesignStyle(
    val bg: String = "#101114",
    val bg2: String? = null,
    val surface: String = "solid",
    val accent: String = "#4D8DFF",
    val text: String = "#FFFFFF",
    val text2: String = "#A0A4AD",
    val font: String = "sans",
    val radius: Float = 26f,
    val border: String? = null,
    val opacity: Float = 1f,
    val card: String = "classic",
    val variant: String = "",
)

@Serializable
data class WidgetDesign(
    val id: String,
    val name: String,
    val description: String = "",
    val kind: WidgetKind,
    val category: String,
    /** Render şablonu: widget/render/Layouts.kt içindeki kayıtlı şablonlardan biri. */
    val layout: String,
    val collections: List<String> = emptyList(),
    val sizes: List<String> = listOf("4x2"),
    val style: DesignStyle = DesignStyle(),
    val features: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val popularity: Int = 0,
    val isNew: Boolean = false,
    /** Bu tasarımın ana ekranda gerçekten neyi güncellediğine dair dürüst not. */
    val liveNote: String = "",
) {
    @Transient var packId: String = ""
    val categoryEnum: Category get() = Category.of(category)
    val defaultSize: String get() = sizes.firstOrNull() ?: "4x2"
}

@Serializable
data class WidgetPack(
    val id: String,
    val name: String,
    val description: String,
    val version: Int = 1,
    val minEngine: Int = 1,
    val author: String = "Widget Studio",
    val accent: String = "#4D8DFF",
    /** true: uygulama ilk açılışta otomatik etkinleştirir. */
    val autoInstall: Boolean = true,
    val designs: List<WidgetDesign>,
)

/** Kullanıcının her widget örneği için bağımsız ayarları. */
@Serializable
data class WidgetOptions(
    val use24h: Boolean? = null,
    val showSeconds: Boolean = false,
    val tempUnit: String? = null,
    val accent: String? = null,
    val textColor: String? = null,
    val bgOpacity: Float? = null,
    val font: String? = null,
    val showDate: Boolean = true,
    val showWeather: Boolean = true,
    val showAlarm: Boolean = true,
    val timeZone: String? = null,
    val zones: List<String> = emptyList(),
    val photos: List<String> = emptyList(),
    val photoIndex: Int = 0,
    val noteId: Long? = null,
    val targetDate: Long? = null,
    val targetLabel: String = "",
    val shortcutType: String = "",
    val shortcutValue: String = "",
    val shortcutLabel: String = "",
    val rssUrl: String = "",
    val qrText: String = "",
    val counter: Int = 0,
    val goal: Int = 8,
    val goalDay: Long = 0,
    val pomodoroMinutes: Int = 25,
    val pomodoroEnd: Long = 0,
    val studioId: Long? = null,
    val currencyBase: String = "USD",
    val currencyTargets: List<String> = listOf("TRY", "EUR", "GBP"),
)

/** Widget boyutu (hücre) – launcher hücrelerine yaklaşık dp karşılıkları. */
object WidgetSizes {
    val all = listOf("1x1", "2x1", "2x2", "3x2", "4x1", "4x2", "4x3", "4x4")
    /** Android widget tasarım kılavuzundaki yaklaşık hücre boyutları (dp). */
    fun dp(size: String): Pair<Int, Int> {
        val (c, r) = size.split("x").map { it.toInt() }
        return (c * 73 - 16 + (c - 1) * 8).coerceAtLeast(57) to (r * 74 - 16 + (r - 1) * 8).coerceAtLeast(50)
    }
}
