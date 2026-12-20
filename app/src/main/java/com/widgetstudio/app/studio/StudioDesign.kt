package com.widgetstudio.app.studio

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Tasarım Stüdyosu: kullanıcının sıfırdan oluşturduğu widget tasarımı. */
@Serializable
data class StudioBackground(
    val type: String = "gradient",        // solid | gradient | photo | glass | none
    val color1: String = "#17191E",
    val color2: String = "#3B2A6B",
    val photo: String? = null,
    val opacity: Float = 1f,
    val radius: Float = 26f,
    val borderColor: String? = null,
    val borderWidth: Float = 0f,
    val shadow: Boolean = false,
)

@Serializable
data class StudioElement(
    val id: Long = System.nanoTime(),
    val type: String,                     // clock | date | weather | battery | alarm | text | icon | photo | spacer
    val text: String = "",
    val color: String = "#FFFFFF",
    val font: String = "sans",
    val size: Float = 16f,
    val align: String = "center",          // start | center | end
    val format: String = "",
    val spacing: Float = 4f,
)

@Serializable
data class StudioDesign(
    val name: String = "Yeni tasarım",
    val background: StudioBackground = StudioBackground(),
    val elements: List<StudioElement> = emptyList(),
    val padding: Float = 14f,
    val verticalAlign: String = "center",  // top | center | bottom
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decode(s: String): StudioDesign = runCatching { json.decodeFromString(serializer(), s) }.getOrDefault(StudioDesign())

        val elementTypes = listOf(
            "clock" to "Saat", "date" to "Tarih", "weather" to "Hava durumu", "battery" to "Pil",
            "alarm" to "Sonraki alarm", "text" to "Metin", "icon" to "İkon", "photo" to "Fotoğraf", "spacer" to "Boşluk",
        )

        fun template(kind: String): StudioDesign = when (kind) {
            "clock" -> StudioDesign("Saat ve tarih", StudioBackground("gradient", "#0B1020", "#1F3A8A"), listOf(
                StudioElement(type = "clock", size = 44f, font = "thin"),
                StudioElement(type = "date", size = 14f, color = "#A0A4AD", format = "EEEE, d MMMM"),
                StudioElement(type = "weather", size = 13f, color = "#4D8DFF"),
            ))
            "minimal" -> StudioDesign("Minimal", StudioBackground("none"), listOf(
                StudioElement(type = "clock", size = 52f, font = "light", align = "start"),
                StudioElement(type = "date", size = 13f, align = "start", color = "#C9CCD3", format = "EEE d MMM"),
            ), verticalAlign = "center")
            "dashboard" -> StudioDesign("Kontrol paneli", StudioBackground("glass"), listOf(
                StudioElement(type = "clock", size = 36f),
                StudioElement(type = "date", size = 12f, color = "#A0A4AD", format = "d MMMM EEEE"),
                StudioElement(type = "weather", size = 13f, color = "#2DE1C2"),
                StudioElement(type = "battery", size = 12f, color = "#FFC24D"),
                StudioElement(type = "alarm", size = 12f, color = "#A0A4AD"),
            ))
            else -> StudioDesign("Boş tasarım", StudioBackground(), listOf(StudioElement(type = "text", text = "Merhaba", size = 22f)))
        }
    }
}
