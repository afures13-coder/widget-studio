package com.widgetstudio.app.widget.render

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.TypedValue
import android.widget.RemoteViews
import com.widgetstudio.app.R
import com.widgetstudio.app.data.Units
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.data.WeatherSnapshot
import com.widgetstudio.app.widget.Intents
import com.widgetstudio.app.widget.paint.Gfx
import com.widgetstudio.app.widget.paint.HtcIcons
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.min

/**
 * HTC Sense "Weather Clock" (kilit ekranı/ana ekran klasiği) yeniden yorumu:
 * - Arkada yarı saydam koyu "ray" üzerinde iki büyük parlak flip kartı
 * - Rakamlar gerçek TextClock (sistem her dakika günceller, pil harcamaz)
 * - Kartların altını örten yarı saydam bilgi paneli: şehir, durum, tarih, büyük sıcaklık
 * - Ortada kartların üzerine taşan büyük hava ikonu
 * - Altta cam şerit üzerinde 5 günlük tahmin
 * Tüm ölçüler 100 birim genişlikli bir tasarım ızgarasında tanımlıdır ve widget boyutuna ölçeklenir.
 */
object HtcSense {
    private const val FULL_H = 84f
    private const val COMPACT_H = 55f

    private class Geo(val wDp: Float, val hDp: Float, compact: Boolean) {
        val unitsH = if (compact) COMPACT_H else FULL_H
        val unit = min(wDp / 100f, hDp / unitsH)
        val x0 = (wDp - 100f * unit) / 2f
        val y0 = (hDp - unitsH * unit) / 2f
        fun x(v: Float) = x0 + v * unit
        fun y(v: Float) = y0 + v * unit
        fun r(l: Float, t: Float, rr: Float, b: Float) = RectF(x(l), y(t), x(rr), y(b))
    }

    private data class CardColors(val top: Int, val top2: Int, val bot: Int, val bot2: Int, val border: Int, val digit: Int, val split: Int, val leaf: Int)

    private fun cardColors(card: String) = when (card) {
        "black" -> CardColors(Color.rgb(64, 66, 70), Color.rgb(36, 37, 40), Color.rgb(26, 27, 29), Color.rgb(44, 45, 48), Color.rgb(20, 20, 22), Color.WHITE, Color.rgb(8, 8, 10), Color.rgb(30, 30, 32))
        "silver" -> CardColors(Color.rgb(236, 238, 242), Color.rgb(200, 204, 212), Color.rgb(186, 190, 198), Color.rgb(220, 223, 228), Color.rgb(120, 124, 132), Color.rgb(26, 28, 32), Color.rgb(110, 114, 122), Color.rgb(150, 154, 160))
        else -> CardColors(Color.WHITE, Color.rgb(238, 238, 238), Color.rgb(222, 222, 222), Color.rgb(246, 246, 246), Color.rgb(150, 150, 150), Color.rgb(22, 22, 22), Color.rgb(120, 120, 120), Color.rgb(196, 196, 196))
    }

    fun render(ctx: RenderCtx): RemoteViews {
        val compact = ctx.design.layout == "htc_sense_compact" || ctx.hDp < ctx.wDp * 0.66f
        val g = Geo(ctx.wDp.toFloat(), ctx.hDp.toFloat(), compact)
        val u = ctx.u
        val col = cardColors(ctx.style.card)
        val panelAlpha = ((ctx.options.bgOpacity ?: ctx.style.opacity) * 255).toInt().coerceIn(0, 255)
        val wx = ctx.weather
        val unit = ctx.unit

        // ---------- arka plan ----------
        val bg = Gfx.bitmap(ctx.wPx, ctx.hPx)
        val c = Canvas(bg)
        fun R(l: Float, t: Float, r: Float, b: Float) = RectF(g.x(l) * u, g.y(t) * u, g.x(r) * u, g.y(b) * u)
        val U = g.unit * u // 1 tasarım birimi (bitmap pikseli)

        // ray (kartların arkasındaki yarı saydam çubuk)
        val rail = R(2f, 9f, 98f, 31f)
        c.drawRoundRect(rail, 6 * U, 6 * U, Gfx.fill(Color.argb(panelAlpha * 120 / 255, 40, 44, 52)))
        c.drawRoundRect(rail, 6 * U, 6 * U, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, rail.top, 0f, rail.centerY(), Color.argb(panelAlpha * 70 / 255, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawRoundRect(rail, 6 * U, 6 * U, Gfx.stroke(Color.argb(panelAlpha * 60 / 255, 255, 255, 255), 0.35f * U))

        // bilgi paneli
        val panel = R(2f, 26f, 98f, 53f)
        c.drawRoundRect(panel, 4.5f * U, 4.5f * U, Gfx.fill(Color.argb(panelAlpha * 150 / 255, 30, 34, 42)))
        c.drawRoundRect(panel, 4.5f * U, 4.5f * U, Gfx.stroke(Color.argb(panelAlpha * 50 / 255, 255, 255, 255), 0.3f * U))

        // kartlar
        val cards = listOf(R(9f, 1f, 46f, 41f), R(54f, 1f, 91f, 41f))
        for (card in cards) drawCard(c, card, col, U)

        fun shadowText(p: android.text.TextPaint): android.text.TextPaint { p.setShadowLayer(1.2f * U, 0f, 0.4f * U, Color.argb(160, 0, 0, 0)); return p }
        if (wx != null) {
            val city = wx.city + ClockRenderers.stale(ctx)
            Gfx.drawFit(c, city, g.x(6f) * u, g.y(43f) * u, 40 * U, shadowText(Gfx.text(5.6f * U, Color.WHITE, "bold")))
            Gfx.drawFit(c, WeatherCodes.describe(wx.code), g.x(6f) * u, g.y(49f) * u, 38 * U, shadowText(Gfx.text(4.2f * U, Color.rgb(205, 208, 214), "sans")))
            c.drawText(Units.temp(wx.temp, unit) + " " + unit, g.x(94f) * u, g.y(50.5f) * u, shadowText(Gfx.text(8.4f * U, Color.WHITE, "bold").apply { textAlign = Paint.Align.RIGHT }))
        } else {
            Gfx.drawFit(c, "Hava verisi bekleniyor", g.x(6f) * u, g.y(44f) * u, 44 * U, Gfx.text(4.5f * U, Color.WHITE, "sans"))
            c.drawText("--°", g.x(94f) * u, g.y(50.5f) * u, Gfx.text(8.4f * U, Color.WHITE, "bold").apply { textAlign = Paint.Align.RIGHT })
        }

        if (!compact) drawForecast(c, g, U, u, wx, ctx, panelAlpha)

        // ---------- üst katman: menteşe çizgileri + büyük ikon ----------
        val ov = Gfx.bitmap(ctx.wPx, ctx.hPx)
        val oc = Canvas(ov)
        for (card in cards) {
            val mid = card.centerY()
            oc.drawRect(card.left, mid - 0.32f * U, card.right, mid + 0.32f * U, Gfx.fill(col.split))
            oc.drawRect(card.left, mid + 0.32f * U, card.right, mid + 0.6f * U, Gfx.fill(Color.argb(90, 255, 255, 255)))
        }
        if (wx != null) HtcIcons.draw(oc, wx.code, wx.isDay, g.x(50f) * u, g.y(40.5f) * u, 31 * U)

        // ---------- RemoteViews ----------
        val rv = RemoteViews(ctx.context.packageName, R.layout.w_htc_sense)
        rv.setImageViewBitmap(R.id.w_bg, bg)
        rv.setImageViewBitmap(R.id.w_overlay, ov)
        val d = ctx.context.resources.displayMetrics.density
        fun px(dp: Float) = (dp * d).toInt()
        val digit = ctx.options.textColor?.let { Gfx.color(it) } ?: col.digit
        val digitDp = 31f * g.unit
        val hf = if (ctx.use24) "HH" else "hh"
        // Kart alanı: kapsayıcının dolgusu kartların dış sınırını, ara boşluğun dolgusu iki kart arasını belirler.
        rv.setViewPadding(R.id.hs_cards, px(g.x(9f)), px(g.y(1f)), px(g.wDp - g.x(91f)), px(g.hDp - g.y(41f)))
        rv.setViewPadding(R.id.hs_gap, px(8f * g.unit), 0, 0, 0)
        listOf(R.id.hs_hour, R.id.hs_min).forEachIndexed { i, id ->
            rv.setTextColor(id, digit)
            rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, digitDp)
            val f = if (i == 0) hf else "mm"
            rv.setCharSequence(id, "setFormat12Hour", f); rv.setCharSequence(id, "setFormat24Hour", f)
            ctx.options.timeZone?.let { rv.setString(id, "setTimeZone", it) }
        }
        rv.setTextViewTextSize(R.id.hs_date, TypedValue.COMPLEX_UNIT_DIP, 4.2f * g.unit)
        rv.setViewPadding(R.id.hs_date, 0, px(g.y(34.6f)), px(g.wDp - g.x(94f)), 0)
        ctx.options.timeZone?.let { rv.setString(R.id.hs_date, "setTimeZone", it) }
        rv.setOnClickPendingIntent(R.id.hs_zone_clock, Intents.alarms(ctx.context, ctx.appWidgetId))
        rv.setOnClickPendingIntent(R.id.hs_zone_weather, Intents.openWeather(ctx.context, ctx.appWidgetId))
        return rv
    }

    private fun drawCard(c: Canvas, r: RectF, col: CardColors, U: Float) {
        val rad = 3f * U
        // yaprak yığını + gölge
        c.drawRoundRect(RectF(r.left + 0.6f * U, r.top + 1.2f * U, r.right - 0.6f * U, r.bottom + 1.6f * U), rad, rad,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 0, 0, 0); maskFilter = BlurMaskFilter(1.6f * U, BlurMaskFilter.Blur.NORMAL) })
        for (i in 2 downTo 1) c.drawRoundRect(RectF(r.left + 0.3f * U * i, r.top, r.right - 0.3f * U * i, r.bottom + 0.55f * U * i), rad, rad, Gfx.fill(Gfx.darken(col.leaf, 0.08f * i)))
        val mid = r.centerY()
        c.save(); c.clipRect(r.left, r.top, r.right, mid)
        c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, r.top, 0f, mid, col.top, col.top2, Shader.TileMode.CLAMP) })
        c.restore()
        c.save(); c.clipRect(r.left, mid, r.right, r.bottom)
        c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, mid, 0f, r.bottom, col.bot, col.bot2, Shader.TileMode.CLAMP) })
        c.restore()
        // üst parlaklık ve kenar
        c.drawRoundRect(RectF(r.left + 0.5f * U, r.top + 0.5f * U, r.right - 0.5f * U, r.top + r.height() * 0.18f), rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, r.top, 0f, r.top + r.height() * 0.18f, Color.argb(120, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawRoundRect(r, rad, rad, Gfx.stroke(col.border, 0.3f * U))
    }

    private val tr = Locale("tr")

    private fun drawForecast(c: Canvas, g: Geo, U: Float, u: Float, wx: WeatherSnapshot?, ctx: RenderCtx, panelAlpha: Int) {
        fun R(l: Float, t: Float, r: Float, b: Float) = RectF(g.x(l) * u, g.y(t) * u, g.x(r) * u, g.y(b) * u)
        val strip = R(2f, 58f, 98f, 82f)
        c.drawRoundRect(strip, 4.5f * U, 4.5f * U, Gfx.fill(Color.argb(panelAlpha * 110 / 255, 30, 34, 42)))
        val glass = R(2f, 58f, 98f, 67f)
        c.drawRoundRect(glass, 4.5f * U, 4.5f * U, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, glass.top, 0f, glass.bottom, Color.argb(panelAlpha * 90 / 255, 255, 255, 255), Color.argb(panelAlpha * 20 / 255, 255, 255, 255), Shader.TileMode.CLAMP)
        })
        c.drawRoundRect(strip, 4.5f * U, 4.5f * U, Gfx.stroke(Color.argb(panelAlpha * 50 / 255, 255, 255, 255), 0.3f * U))
        if (wx == null) return
        val days = wx.daily.take(5)
        val colW = 92f / 5f
        val text = { size: Float, color: Int -> Gfx.text(size * U, color, "sans", Paint.Align.CENTER).apply { setShadowLayer(1f * U, 0f, 0.3f * U, Color.argb(160, 0, 0, 0)) } }
        days.forEachIndexed { i, d ->
            val cx = g.x(4f + colW * (i + 0.5f)) * u
            val isDay = if (i == 0) wx.isDay else true
            HtcIcons.draw(c, d.code, isDay, cx, g.y(62f) * u, 14 * U)
            c.drawText("${Units.temp(d.max, ctx.unit)} / ${Units.temp(d.min, ctx.unit)}", cx, g.y(74f) * u, text(3.7f, Color.WHITE))
            val name = when {
                i == 0 && !wx.isDay -> "Bu gece"
                i == 0 -> "Bugün"
                else -> runCatching { SimpleDateFormat("EEE", tr).format(SimpleDateFormat("yyyy-MM-dd", tr).parse(d.date)!!) }.getOrDefault("")
            }
            c.drawText(name, cx, g.y(79.8f) * u, text(4.1f, Color.WHITE).apply { typeface = Gfx.typeface("bold") })
        }
    }
}
