package com.widgetstudio.app.widget.paint

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.widgetstudio.app.data.Units
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.widget.render.ClockRenderers
import com.widgetstudio.app.widget.render.RenderCtx
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Hava durumu widget'larının bitmap çizimleri. Her şablon ayrı bir bilgi düzenidir. */
object WeatherPainters {
    val layouts = setOf(
        "w_htc", "w_large", "w_minimal", "w_glass", "w_hourly", "w_daily_list", "w_5day", "w_7day", "w_dashboard",
        "w_sun", "w_uv", "w_humidity", "w_wind", "w_rain", "w_aqi", "w_feels", "w_graph", "w_pill", "w_icon", "w_poster",
        "w_split", "w_ticker", "w_htc_strip",
    )

    private val tr = Locale("tr")
    private fun dayName(date: String, short: Boolean = true): String = runCatching {
        val d = SimpleDateFormat("yyyy-MM-dd", tr).parse(date)!!
        SimpleDateFormat(if (short) "EEE" else "EEEE", tr).format(d)
    }.getOrDefault(date)
    private fun hm(iso: String) = iso.substringAfter('T').take(5)
    private fun hour(iso: String) = iso.substringAfter('T').take(2)

    fun draw(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        val u = ctx.u
        Gfx.surface(c, w, h, ctx.style, u)
        val wx = ctx.weather
        val fg = ctx.textColor
        val fg2 = ctx.text2Color
        val acc = ctx.accent
        val font = ctx.style.font
        val iconStyle = ClockRenderers.iconStyle(ctx)
        if (wx == null) {
            val tp = Gfx.text(13 * u, fg2, font)
            Gfx.drawCentered(c, "Hava verisi bekleniyor", w / 2, h / 2 - 8 * u, tp)
            Gfx.drawCentered(c, "Uygulamadan şehir seçin · dokunarak yenileyin", w / 2, h / 2 + 10 * u, Gfx.text(10 * u, Gfx.alpha(fg2, 0.7f), font))
            return
        }
        val unit = ctx.unit
        val pad = 14 * u
        val stale = ClockRenderers.stale(ctx)
        val today = wx.daily.firstOrNull()
        fun hiLo() = today?.let { "${Units.temp(it.max, unit)} / ${Units.temp(it.min, unit)}" } ?: ""
        fun footer(text: String = "${wx.city}$stale") = Gfx.drawFit(c, text, pad, h - pad * 0.7f, w - pad * 2, Gfx.text(10 * u, Gfx.alpha(fg2, 0.9f), font))

        when (ctx.design.layout) {
            "w_htc" -> {
                // HTC Sense hava kartı: büyük parlak ikon, şehir solda, sıcaklık sağda
                val ic = min(h * 0.75f, w * 0.38f)
                Gfx.weatherIcon(c, wx.code, wx.isDay, w * 0.5f, h * 0.45f, ic, "htc")
                Gfx.drawFit(c, wx.city, pad, h * 0.32f, w * 0.32f, Gfx.text(min(16 * u, h * 0.14f), fg, "sans"))
                c.drawText(SimpleDateFormat("EEE, d MMM", tr).format(java.util.Date()), pad, h * 0.32f + 16 * u, Gfx.text(11 * u, fg2, font))
                c.drawText(WeatherCodes.describe(wx.code), pad, h - pad, Gfx.text(11 * u, fg2, font))
                val tp = Gfx.text(min(h * 0.38f, w * 0.17f), fg, "light", Paint.Align.RIGHT)
                c.drawText(Units.temp(wx.temp, unit), w - pad, h * 0.55f, tp)
                c.drawText(hiLo(), w - pad, h * 0.55f + 16 * u, Gfx.text(11 * u, fg2, font, Paint.Align.RIGHT))
                if (stale.isNotEmpty()) c.drawText(stale.trim(' ', '·'), w - pad, h - pad, Gfx.text(9 * u, acc, font, Paint.Align.RIGHT))
            }
            "w_large" -> {
                val tp = Gfx.text(min(h * 0.62f, w * 0.34f), fg, "thin")
                c.drawText(Units.temp(wx.temp, unit), pad, h * 0.66f, tp)
                val ic = min(h * 0.5f, w * 0.3f)
                Gfx.weatherIcon(c, wx.code, wx.isDay, w - pad - ic / 2, h * 0.38f, ic, iconStyle, fg)
                c.drawText(WeatherCodes.describe(wx.code), w - pad, h * 0.38f + ic * 0.62f, Gfx.text(12 * u, fg2, font, Paint.Align.RIGHT))
                footer("${wx.city} · ${hiLo()}$stale")
            }
            "w_minimal" -> {
                val size = min(h * 0.3f, w * 0.12f)
                val tp = Gfx.text(size, fg, font)
                val text = "${Units.temp(wx.temp, unit)}  ${WeatherCodes.describe(wx.code)}"
                Gfx.weatherIcon(c, wx.code, wx.isDay, pad + size * 0.6f, h / 2 - size * 0.1f, size * 1.4f, "line", fg)
                Gfx.drawFit(c, text, pad + size * 1.5f, h / 2 + size * 0.2f, w - pad * 2 - size * 1.5f, tp)
                Gfx.drawFit(c, "${wx.city}$stale", pad + size * 1.5f, h / 2 + size * 0.2f + 14 * u, w - pad * 2, Gfx.text(10 * u, fg2, font))
            }
            "w_glass" -> {
                val ic = min(h * 0.55f, w * 0.3f)
                Gfx.weatherIcon(c, wx.code, wx.isDay, pad + ic / 2, h * 0.4f, ic, "htc")
                c.drawText(Units.temp(wx.temp, unit), pad + ic + 8 * u, h * 0.48f, Gfx.text(min(h * 0.33f, w * 0.15f), fg, "light"))
                c.drawText(WeatherCodes.describe(wx.code), pad + ic + 10 * u, h * 0.48f + 16 * u, Gfx.text(11 * u, fg2, font))
                // alt cam şerit: saatlik 4 nokta
                val strip = RectF(pad * 0.6f, h * 0.68f, w - pad * 0.6f, h - pad * 0.6f)
                c.drawRoundRect(strip, 12 * u, 12 * u, Gfx.fill(Color.argb(40, 255, 255, 255)))
                val n = 4
                for (i in 0 until n) {
                    val hp = wx.hourly.getOrNull(i * 3 + 1) ?: continue
                    val cx = strip.left + strip.width() * (i + 0.5f) / n
                    c.drawText("${hour(hp.time)}:00", cx - 10 * u, strip.centerY() + 4 * u, Gfx.text(9 * u, fg2, font, Paint.Align.RIGHT))
                    c.drawText(Units.temp(hp.temp, unit), cx + 6 * u, strip.centerY() + 4 * u, Gfx.text(11 * u, fg, font))
                }
            }
            "w_hourly" -> {
                val n = max(4, min(8, (w / (44 * u)).toInt()))
                c.drawText("${wx.city}  ${Units.temp(wx.temp, unit)}$stale", pad, pad + 8 * u, Gfx.text(12 * u, fg, font))
                val top = pad + 18 * u
                for (i in 0 until n) {
                    val hp = wx.hourly.getOrNull(i) ?: break
                    val cx = pad + (w - pad * 2) * (i + 0.5f) / n
                    Gfx.drawCentered(c, if (i == 0) "Şimdi" else hour(hp.time), cx, top + 8 * u, Gfx.text(10 * u, fg2, font))
                    Gfx.weatherIcon(c, hp.code, true, cx, top + (h - top) * 0.42f, min((w - pad * 2) / n * 0.8f, (h - top) * 0.4f), iconStyle, fg)
                    Gfx.drawCentered(c, Units.temp(hp.temp, unit), cx, h - pad - 4 * u, Gfx.text(12 * u, fg, font))
                }
            }
            "w_daily_list" -> {
                val rows = max(2, min(7, ((h - pad * 2) / (22 * u)).toInt()))
                val rh = (h - pad * 2) / rows
                val minT = wx.daily.take(rows).minOfOrNull { it.min } ?: 0.0
                val maxT = wx.daily.take(rows).maxOfOrNull { it.max } ?: 1.0
                for (i in 0 until rows) {
                    val d = wx.daily.getOrNull(i) ?: break
                    val y = pad + rh * (i + 0.5f)
                    c.drawText(if (i == 0) "Bugün" else dayName(d.date), pad, y + 4 * u, Gfx.text(12 * u, fg, font))
                    Gfx.weatherIcon(c, d.code, true, w * 0.36f, y, rh * 0.85f, iconStyle, fg)
                    val bar = RectF(w * 0.52f, y - 2 * u, w - pad - 34 * u, y + 2 * u)
                    c.drawRoundRect(bar, 2 * u, 2 * u, Gfx.fill(Gfx.alpha(fg2, 0.25f)))
                    val span = (maxT - minT).coerceAtLeast(1.0)
                    val l = bar.left + bar.width() * ((d.min - minT) / span).toFloat()
                    val r = bar.left + bar.width() * ((d.max - minT) / span).toFloat()
                    c.drawRoundRect(RectF(l, bar.top, max(r, l + 4 * u), bar.bottom), 2 * u, 2 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(l, 0f, r, 0f, Color.rgb(90, 170, 255), Color.rgb(255, 170, 60), Shader.TileMode.CLAMP)
                    })
                    c.drawText(Units.temp(d.min, unit), bar.left - 6 * u, y + 4 * u, Gfx.text(10 * u, fg2, font, Paint.Align.RIGHT))
                    c.drawText(Units.temp(d.max, unit), w - pad, y + 4 * u, Gfx.text(11 * u, fg, font, Paint.Align.RIGHT))
                }
            }
            "w_5day", "w_7day" -> {
                val n = if (ctx.design.layout == "w_5day") 5 else 7
                val cols = min(n, max(3, (w / (40 * u)).toInt()))
                val colW = (w - pad * 2) / cols
                val showHeader = h > 120 * u
                val top = if (showHeader) pad + 30 * u else pad
                if (showHeader) {
                    c.drawText(Units.temp(wx.temp, unit), pad, pad + 22 * u, Gfx.text(26 * u, fg, "light"))
                    c.drawText("${wx.city} · ${WeatherCodes.describe(wx.code)}$stale", pad + 56 * u, pad + 18 * u, Gfx.text(11 * u, fg2, font))
                }
                for (i in 0 until cols) {
                    val d = wx.daily.getOrNull(i) ?: break
                    val cx = pad + colW * (i + 0.5f)
                    val area = h - top - pad
                    if (i > 0) c.drawLine(pad + colW * i, top + 6 * u, pad + colW * i, h - pad - 4 * u, Gfx.stroke(Gfx.alpha(fg2, 0.15f), u * 0.6f))
                    Gfx.drawCentered(c, if (i == 0) "Bugün" else dayName(d.date), cx, top + 8 * u, Gfx.text(10 * u, if (i == 0) acc else fg2, font))
                    Gfx.weatherIcon(c, d.code, true, cx, top + area * 0.45f, min(colW * 0.75f, area * 0.42f), iconStyle, fg)
                    Gfx.drawCentered(c, Units.temp(d.max, unit), cx, top + area * 0.78f, Gfx.text(12 * u, fg, font))
                    Gfx.drawCentered(c, Units.temp(d.min, unit), cx, top + area * 0.78f + 14 * u, Gfx.text(10 * u, fg2, font))
                }
            }
            "w_dashboard" -> {
                c.drawText(Units.temp(wx.temp, unit), pad, pad + 30 * u, Gfx.text(34 * u, fg, "light"))
                c.drawText("${wx.city}$stale", pad, pad + 46 * u, Gfx.text(11 * u, fg2, font))
                Gfx.weatherIcon(c, wx.code, wx.isDay, w - pad - 26 * u, pad + 24 * u, 52 * u, iconStyle, fg)
                val items = listOf(
                    "Hissedilen" to Units.temp(wx.feels, unit), "Nem" to "%${wx.humidity}",
                    "Rüzgâr" to "${Math.round(wx.windSpeed)} km/s", "UV" to String.format(tr, "%.1f", wx.uv),
                    "Basınç" to "${Math.round(wx.pressure)} hPa", "Yağış" to "%${today?.precipProb ?: 0}",
                )
                val cols = 3
                val rowsAvail = ((h - pad * 2 - 56 * u) / (32 * u)).toInt().coerceIn(1, 2)
                val cellW = (w - pad * 2) / cols
                for (i in 0 until min(items.size, cols * rowsAvail)) {
                    val x = pad + cellW * (i % cols)
                    val y = pad + 60 * u + (i / cols) * 32 * u
                    c.drawRoundRect(RectF(x + 2 * u, y, x + cellW - 2 * u, y + 28 * u), 8 * u, 8 * u, Gfx.fill(Gfx.alpha(fg, 0.07f)))
                    c.drawText(items[i].first, x + 8 * u, y + 11 * u, Gfx.text(8.5f * u, fg2, font))
                    c.drawText(items[i].second, x + 8 * u, y + 24 * u, Gfx.text(12 * u, fg, font))
                }
            }
            "w_sun" -> {
                val d = today ?: return
                val arc = RectF(pad * 2, h * 0.28f, w - pad * 2, h * 0.28f + (w - pad * 4))
                c.drawArc(arc, 180f, 180f, false, Paint(Gfx.stroke(Gfx.alpha(fg2, 0.4f), 1.5f * u)).apply {
                    pathEffect = android.graphics.DashPathEffect(floatArrayOf(4 * u, 4 * u), 0f)
                })
                val now = java.util.Calendar.getInstance()
                fun mins(iso: String) = runCatching { hm(iso).split(":").let { it[0].toInt() * 60 + it[1].toInt() } }.getOrDefault(0)
                val rise = mins(d.sunrise); val set = mins(d.sunset)
                val cur = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
                val t = ((cur - rise).toFloat() / (set - rise).coerceAtLeast(1)).coerceIn(0f, 1f)
                val ang = Math.toRadians(180.0 + 180.0 * t)
                val sx = arc.centerX() + (arc.width() / 2 * cos(ang)).toFloat()
                val sy = arc.centerY() + (arc.height() / 2 * sin(ang)).toFloat()
                c.drawLine(pad, arc.centerY(), w - pad, arc.centerY(), Gfx.stroke(Gfx.alpha(fg2, 0.4f), u))
                if (cur in rise..set) Gfx.weatherIcon(c, 0, true, sx, sy, 34 * u, "htc") else Gfx.weatherIcon(c, 0, false, w / 2, h * 0.42f, 30 * u, "htc")
                c.drawText("↑ ${hm(d.sunrise)}", pad, h - pad, Gfx.text(13 * u, fg, font))
                c.drawText("${hm(d.sunset)} ↓", w - pad, h - pad, Gfx.text(13 * u, fg, font, Paint.Align.RIGHT))
                val dl = set - rise
                Gfx.drawCentered(c, "Gün uzunluğu ${dl / 60} sa ${dl % 60} dk", w / 2, pad + 4 * u, Gfx.text(10 * u, fg2, font))
            }
            "w_uv", "w_humidity", "w_aqi", "w_feels" -> {
                val (label, value, pct, desc, cols) = when (ctx.design.layout) {
                    "w_uv" -> Gauge("UV İndeksi", String.format(tr, "%.1f", wx.uv), (wx.uv / 11.0).toFloat(), uvDesc(wx.uv), intArrayOf(Color.rgb(60, 200, 90), Color.rgb(250, 210, 40), Color.rgb(240, 90, 40), Color.rgb(170, 60, 200)))
                    "w_humidity" -> Gauge("Nem", "%${wx.humidity}", wx.humidity / 100f, if (wx.humidity > 70) "Nemli" else if (wx.humidity < 30) "Kuru" else "Konforlu", intArrayOf(Color.rgb(90, 200, 255), Color.rgb(40, 110, 255)))
                    "w_aqi" -> Gauge("Hava Kalitesi", wx.aqi?.toString() ?: "—", ((wx.aqi ?: 0) / 100f), aqiDesc(wx.aqi), intArrayOf(Color.rgb(60, 200, 120), Color.rgb(250, 210, 40), Color.rgb(240, 80, 60)))
                    else -> Gauge("Hissedilen", Units.temp(wx.feels, unit), ((wx.feels + 10) / 50.0).toFloat(), "Gerçek ${Units.temp(wx.temp, unit)}", intArrayOf(Color.rgb(90, 170, 255), Color.rgb(255, 200, 60), Color.rgb(255, 90, 60)))
                }
                val r = min(w, h) * 0.34f
                val cx = w / 2; val cy = h * 0.52f
                Gfx.ring(c, cx, cy, r, 9 * u, pct, Gfx.alpha(fg2, 0.18f), cols.first(), cols.last(), start = 135f, sweepMax = 270f)
                Gfx.drawCentered(c, value, cx, cy, Gfx.text(r * 0.55f, fg, "light"))
                Gfx.drawCentered(c, desc, cx, cy + r * 0.55f, Gfx.text(10 * u, fg2, font))
                Gfx.drawCentered(c, label, cx, pad + 2 * u, Gfx.text(10 * u, fg2, font))
                if (ctx.design.layout == "w_aqi" && wx.pm25 != null) Gfx.drawCentered(c, "PM2.5 ${String.format(tr, "%.1f", wx.pm25)}", cx, h - pad * 0.6f, Gfx.text(9 * u, fg2, font))
            }
            "w_wind" -> {
                val r = min(w, h) * 0.36f
                val cx = w / 2; val cy = h * 0.52f
                c.drawCircle(cx, cy, r, Gfx.stroke(Gfx.alpha(fg2, 0.3f), 1.5f * u))
                listOf("K" to 0.0, "D" to 90.0, "G" to 180.0, "B" to 270.0).forEach { (l, a) ->
                    Gfx.drawCentered(c, l, cx + (r * 0.8f * sin(Math.toRadians(a))).toFloat(), cy - (r * 0.8f * cos(Math.toRadians(a))).toFloat(), Gfx.text(9 * u, fg2, font))
                }
                c.save(); c.rotate(wx.windDir.toFloat() + 180f, cx, cy)
                val arrow = Path().apply { moveTo(cx, cy - r * 0.95f); lineTo(cx + 6 * u, cy - r * 0.6f); lineTo(cx - 6 * u, cy - r * 0.6f); close() }
                c.drawPath(arrow, Gfx.fill(acc)); c.drawLine(cx, cy - r * 0.6f, cx, cy + r * 0.6f, Gfx.stroke(acc, 2 * u))
                c.restore()
                Gfx.drawCentered(c, "${Math.round(wx.windSpeed)}", cx, cy - 4 * u, Gfx.text(r * 0.4f, fg, "light"))
                Gfx.drawCentered(c, "km/s", cx, cy + r * 0.28f, Gfx.text(9 * u, fg2, font))
                Gfx.drawCentered(c, "Rüzgâr · ${wx.city}", cx, pad + 2 * u, Gfx.text(10 * u, fg2, font))
            }
            "w_rain" -> {
                c.drawText("Yağış olasılığı", pad, pad + 8 * u, Gfx.text(11 * u, fg2, font))
                val maxP = wx.hourly.take(12).maxOfOrNull { it.precipProb } ?: 0
                c.drawText("%$maxP", w - pad, pad + 10 * u, Gfx.text(14 * u, fg, font, Paint.Align.RIGHT))
                val n = 12
                val top = pad + 22 * u; val bottom = h - pad - 12 * u
                val bw = (w - pad * 2) / n
                for (i in 0 until n) {
                    val hp = wx.hourly.getOrNull(i) ?: break
                    val bh = (bottom - top) * hp.precipProb / 100f
                    c.drawRoundRect(RectF(pad + bw * i + bw * 0.2f, bottom - max(bh, 2 * u), pad + bw * (i + 0.8f), bottom), 3 * u, 3 * u, Gfx.fill(Gfx.mix(Color.rgb(120, 180, 255), Color.rgb(40, 100, 255), hp.precipProb / 100f)))
                    if (i % 3 == 0) Gfx.drawCentered(c, hour(hp.time), pad + bw * (i + 0.5f), h - pad, Gfx.text(9 * u, fg2, font))
                }
            }
            "w_graph" -> {
                val pts = wx.hourly.take(24)
                if (pts.size < 2) return
                val top = pad + 24 * u; val bottom = h - pad - 14 * u
                val minT = pts.minOf { it.temp }; val maxT = pts.maxOf { it.temp }
                val span = (maxT - minT).coerceAtLeast(1.0)
                fun x(i: Int) = pad + (w - pad * 2) * i / (pts.size - 1)
                fun y(t: Double) = bottom - ((t - minT) / span * (bottom - top)).toFloat()
                val line = Path(); val area = Path()
                pts.forEachIndexed { i, p -> if (i == 0) { line.moveTo(x(i), y(p.temp)); area.moveTo(x(i), bottom); area.lineTo(x(i), y(p.temp)) } else { line.lineTo(x(i), y(p.temp)); area.lineTo(x(i), y(p.temp)) } }
                area.lineTo(x(pts.size - 1), bottom); area.close()
                c.drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, top, 0f, bottom, Gfx.alpha(acc, 0.45f), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
                c.drawPath(line, Gfx.stroke(acc, 2.2f * u))
                c.drawText("${wx.city}  ${Units.temp(wx.temp, unit)}", pad, pad + 10 * u, Gfx.text(13 * u, fg, font))
                c.drawText("24 saat: ${Units.temp(minT, unit)} – ${Units.temp(maxT, unit)}$stale", w - pad, pad + 10 * u, Gfx.text(10 * u, fg2, font, Paint.Align.RIGHT))
                for (i in pts.indices step 6) Gfx.drawCentered(c, hour(pts[i].time), x(i), h - pad * 0.6f, Gfx.text(9 * u, fg2, font))
            }
            "w_pill" -> {
                val ic = min(h * 0.7f, w * 0.4f)
                if (w > h * 1.4f) {
                    Gfx.weatherIcon(c, wx.code, wx.isDay, pad * 0.5f + ic / 2, h / 2, ic, iconStyle, fg)
                    c.drawText(Units.temp(wx.temp, unit), pad * 0.5f + ic + 4 * u, h / 2 + h * 0.14f, Gfx.text(h * 0.4f, fg, font))
                } else {
                    Gfx.weatherIcon(c, wx.code, wx.isDay, w / 2, h * 0.38f, min(w, h) * 0.5f, iconStyle, fg)
                    Gfx.drawCentered(c, Units.temp(wx.temp, unit), w / 2, h * 0.78f, Gfx.text(min(w, h) * 0.22f, fg, font))
                }
            }
            "w_icon" -> {
                Gfx.weatherIcon(c, wx.code, wx.isDay, w / 2, h * 0.44f, min(w, h) * 0.72f, "htc")
                Gfx.drawCentered(c, "${Units.temp(wx.temp, unit)} · ${wx.city}", w / 2, h - pad * 0.8f, Gfx.text(min(12 * u, h * 0.1f), fg, font))
            }
            "w_poster" -> {
                // Büyük tipografik afiş: durum metni dev, sıcaklık vurgu renginde
                val cond = WeatherCodes.describe(wx.code).uppercase(tr)
                val tp = Gfx.text(min(w * 0.13f, h * 0.24f), fg, "black")
                Gfx.drawFit(c, cond, pad, h * 0.42f, w - pad * 2, tp)
                c.drawText(Units.temp(wx.temp, unit), pad, h * 0.42f + min(w * 0.13f, h * 0.24f) * 1.05f, Gfx.text(min(w * 0.13f, h * 0.24f), acc, "black"))
                c.drawText(wx.city.uppercase(tr) + stale, pad, h - pad * 0.8f, Gfx.text(10 * u, fg2, "condensed"))
                c.drawText(hiLo(), w - pad, h - pad * 0.8f, Gfx.text(10 * u, fg2, "condensed", Paint.Align.RIGHT))
            }
            "w_split" -> {
                // Sol: bugün, sağ: yarın – ince ayraçla
                val half = w / 2
                c.drawLine(half, pad, half, h - pad, Gfx.stroke(Gfx.alpha(fg2, 0.3f), u))
                listOf(0, 1).forEach { i ->
                    val d = wx.daily.getOrNull(i) ?: return@forEach
                    val x0 = if (i == 0) 0f else half
                    Gfx.drawCentered(c, if (i == 0) "Bugün" else "Yarın", x0 + half / 2, pad + 4 * u, Gfx.text(11 * u, if (i == 0) acc else fg2, font))
                    Gfx.weatherIcon(c, if (i == 0) wx.code else d.code, if (i == 0) wx.isDay else true, x0 + half / 2, h * 0.45f, min(half * 0.55f, h * 0.38f), iconStyle, fg)
                    Gfx.drawCentered(c, if (i == 0) Units.temp(wx.temp, unit) else Units.temp(d.max, unit), x0 + half / 2, h * 0.74f, Gfx.text(min(22 * u, h * 0.16f), fg, "light"))
                    Gfx.drawCentered(c, "${Units.temp(d.max, unit)} / ${Units.temp(d.min, unit)}", x0 + half / 2, h - pad * 0.7f, Gfx.text(10 * u, fg2, font))
                }
            }
            "w_htc_strip" -> {
                // HTC Sense 5 günlük tahmin şeridi
                val glass = android.graphics.RectF(0f, 0f, w, h * 0.42f)
                c.drawRoundRect(glass, 12 * u, 12 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 0f, glass.bottom, Color.argb(90, 255, 255, 255), Color.argb(20, 255, 255, 255), Shader.TileMode.CLAMP)
                })
                val n = 5
                val cw = w / n
                wx.daily.take(n).forEachIndexed { i, d ->
                    val cx = cw * (i + 0.5f)
                    HtcIcons.draw(c, d.code, if (i == 0) wx.isDay else true, cx, h * 0.3f, min(cw * 0.85f, h * 0.55f))
                    val tp = Gfx.text(min(10.5f * u, h * 0.13f), Color.WHITE, font, Paint.Align.CENTER).apply { setShadowLayer(2 * u, 0f, u, Color.argb(160, 0, 0, 0)) }
                    c.drawText("${Units.temp(d.max, unit)} / ${Units.temp(d.min, unit)}", cx, h * 0.73f, tp)
                    val name = if (i == 0) (if (wx.isDay) "Bugün" else "Bu gece") else dayName(d.date)
                    c.drawText(name, cx, h * 0.9f, Gfx.text(min(11 * u, h * 0.14f), Color.WHITE, "bold", Paint.Align.CENTER).apply { setShadowLayer(2 * u, 0f, u, Color.argb(160, 0, 0, 0)) })
                }
            }
            "w_ticker" -> {
                val ic = h * 0.7f
                Gfx.weatherIcon(c, wx.code, wx.isDay, pad + ic / 2 - 4 * u, h / 2, ic, iconStyle, fg)
                val txt = "${wx.city} ${Units.temp(wx.temp, unit)} · ${WeatherCodes.describe(wx.code)} · ${hiLo()} · Nem %${wx.humidity} · Rüzgâr ${Math.round(wx.windSpeed)} km/s$stale"
                Gfx.drawFit(c, txt, pad + ic, h / 2 + 5 * u, w - pad * 2 - ic, Gfx.text(min(13 * u, h * 0.32f), fg, font))
            }
        }
    }

    private data class Gauge(val label: String, val value: String, val pct: Float, val desc: String, val colors: IntArray)

    private fun uvDesc(uv: Double) = when { uv < 3 -> "Düşük"; uv < 6 -> "Orta"; uv < 8 -> "Yüksek"; uv < 11 -> "Çok yüksek"; else -> "Aşırı" }
    private fun aqiDesc(a: Int?) = when { a == null -> "Veri yok"; a <= 20 -> "Çok iyi"; a <= 40 -> "İyi"; a <= 60 -> "Orta"; a <= 80 -> "Kötü"; else -> "Çok kötü" }

}
