package com.widgetstudio.app.widget.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.DateFormat
import androidx.core.graphics.drawable.toBitmap
import com.widgetstudio.app.WidgetStudioApp
import com.widgetstudio.app.catalog.DesignStyle
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.data.AppSettings
import com.widgetstudio.app.data.CurrencySnapshot
import com.widgetstudio.app.data.NoteEntity
import com.widgetstudio.app.data.NowPlaying
import com.widgetstudio.app.data.RssSnapshot
import com.widgetstudio.app.data.SpecialDayEntity
import com.widgetstudio.app.data.WeatherRepository
import com.widgetstudio.app.data.WeatherSnapshot
import com.widgetstudio.app.studio.StudioDesign
import com.widgetstudio.app.widget.paint.Gfx
import java.io.File
import kotlin.math.min

/**
 * Bir widget'ı çizmek için gereken her şey. Aynı nesne hem ana ekran widget'ı
 * hem de uygulama içi önizleme için kullanılır – önizleme, ana ekrana giden
 * RemoteViews'in ta kendisidir.
 */
class RenderCtx(
    val context: Context,
    val design: WidgetDesign,
    val options: WidgetOptions,
    val wDp: Int,
    val hDp: Int,
    val appWidgetId: Int,
    val preview: Boolean,
    val settings: AppSettings,
    val weather: WeatherSnapshot?,
    val weatherIsSample: Boolean,
    val note: NoteEntity?,
    val studio: StudioDesign?,
    val specialDays: List<SpecialDayEntity>,
    val currency: CurrencySnapshot?,
    val rss: RssSnapshot?,
    val nowPlaying: NowPlaying?,
) {
    /** Bitmap yoğunluğu: RemoteViews bellek sınırını aşmamak için en fazla 2.5x. */
    val u: Float = min(context.resources.displayMetrics.density, 2.5f)
    val wPx: Int get() = (wDp * u).toInt().coerceAtLeast(40)
    val hPx: Int get() = (hDp * u).toInt().coerceAtLeast(40)

    val style: DesignStyle = design.style.let { s ->
        s.copy(
            accent = options.accent ?: s.accent,
            text = options.textColor ?: s.text,
            opacity = options.bgOpacity ?: s.opacity,
            font = options.font ?: s.font,
        )
    }
    val accent get() = Gfx.color(style.accent)
    val textColor get() = Gfx.color(style.text)
    val text2Color get() = Gfx.color(style.text2, android.graphics.Color.LTGRAY)
    val use24: Boolean get() = options.use24h ?: settings.use24h ?: DateFormat.is24HourFormat(context)
    val unit: String get() = options.tempUnit ?: settings.tempUnit
    val small: Boolean get() = wDp < 130 || hDp < 70
    val tiny: Boolean get() = wDp < 90 && hDp < 90

    fun photo(index: Int = options.photoIndex): Bitmap? {
        val list = options.photos
        if (list.isEmpty()) return null
        val path = list[((index % list.size) + list.size) % list.size]
        return decodeScaled(File(path), (wPx).coerceAtMost(900))
    }

    /** Uygulama kısayolu için uygulama simgesi. */
    val shortcutIcon: Bitmap? by lazy {
        if (options.shortcutType != "app" || options.shortcutValue.isBlank()) null
        else runCatching { context.packageManager.getApplicationIcon(options.shortcutValue).toBitmap(144, 144) }.getOrNull()
    }

    fun photos(max: Int): List<Bitmap> = options.photos.take(max).mapNotNull { decodeScaled(File(it), (wPx / 2).coerceAtLeast(200)) }

    companion object {
        fun decodeScaled(f: File, target: Int): Bitmap? = runCatching {
            if (!f.exists()) return null
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            var sample = 1
            while (o.outWidth / (sample * 2) >= target && o.outHeight / (sample * 2) >= target) sample *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()

        /** Tasarım türüne göre gereken verileri yükleyip bağlamı oluşturur. */
        suspend fun create(
            context: Context, design: WidgetDesign, options: WidgetOptions, wDp: Int, hDp: Int,
            appWidgetId: Int, preview: Boolean, studioOverride: StudioDesign? = null,
        ): RenderCtx {
            val app = WidgetStudioApp.get(context)
            val settings = app.settings.get()
            val dao = app.db.dao()
            val studio = studioOverride ?: if (design.kind == WidgetKind.STUDIO) options.studioId?.let { dao.studio(it) }?.let { StudioDesign.decode(it.json) } else null
            val needsWeather = design.kind in setOf(WidgetKind.WEATHER, WidgetKind.FLIP, WidgetKind.DIGITAL, WidgetKind.ANALOG, WidgetKind.STUDIO, WidgetKind.CALENDAR)
            var weather = if (needsWeather) app.weather.cached() else null
            var sample = false
            // İlk eklemede önbellek boşsa hemen indir (çevrimdışıysa sessizce geçer)
            if (weather == null && needsWeather && !preview) weather = app.weather.refresh().getOrNull()
            if (weather == null && preview && needsWeather) { weather = WeatherRepository.sample(); sample = true }
            val note = if (design.kind == WidgetKind.NOTE) (options.noteId?.let { dao.note(it) } ?: if (preview) dao.notes().firstOrNull() else null) else null
            val special = if (design.kind == WidgetKind.CALENDAR || design.kind == WidgetKind.TOOL) dao.specialDays() else emptyList()
            val currency = if (design.layout == "t_currency") (app.feeds.cachedCurrency(options.currencyBase) ?: app.feeds.currency(options.currencyBase)) else null
            val rss = if (design.layout == "t_rss" && options.rssUrl.isNotBlank()) (app.feeds.cachedRss(options.rssUrl) ?: app.feeds.rss(options.rssUrl)) else null
            val np = if (design.kind == WidgetKind.MUSIC) com.widgetstudio.app.data.MediaHub.nowPlaying(context) else null
            return RenderCtx(context, design, options, wDp, hDp, appWidgetId, preview, settings, weather, sample, note, studio, special, currency, rss, np)
        }
    }
}
