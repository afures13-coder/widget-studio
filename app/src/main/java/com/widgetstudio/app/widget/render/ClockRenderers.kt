package com.widgetstudio.app.widget.render

import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import com.widgetstudio.app.R
import com.widgetstudio.app.data.DeviceData
import com.widgetstudio.app.data.Units
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.widget.Intents
import com.widgetstudio.app.widget.paint.Dials
import com.widgetstudio.app.widget.paint.FlipCards
import com.widgetstudio.app.widget.paint.Gfx
import java.util.TimeZone
import kotlin.math.min

object ClockRenderers {

    // ---------------------------------------------------------------- HTC FLIP
    fun flip(ctx: RenderCtx): RemoteViews {
        if (ctx.design.layout.startsWith("htc_sense")) return HtcSense.render(ctx)
        val p = Parts(ctx)
        // Duyarlı (responsive) seçim: alan küçüldükçe daha kompakt şablona geç.
        val requested = ctx.design.layout
        val layout = when {
            requested == "flip_row" || ctx.hDp < 95 -> "flip_row"
            requested == "flip_weather" && (ctx.hDp < 150 || ctx.wDp < 200) -> "flip_only"
            else -> requested
        }
        val res = when (layout) { "flip_row" -> R.layout.w_flip_row; "flip_only" -> R.layout.w_flip_only; else -> R.layout.w_flip_weather }
        val rv = RemoteViews(ctx.context.packageName, res)
        val u = ctx.u
        val cs = FlipCards.style(ctx.style.card, ctx.accent)
        val digit = ctx.options.textColor?.let { Gfx.color(it) } ?: cs.digit

        rv.setImageViewBitmap(R.id.w_bg, p.surface())

        // Kart ölçülerini layout ağırlıklarıyla aynı oranlardan hesapla.
        val pad = if (layout == "flip_row") 8f else 10f
        val innerW = ctx.wDp - pad * 2
        val innerH = ctx.hDp - pad * 2
        val (cardW, cardH) = when (layout) {
            "flip_row" -> ((innerW * 1.3f / 2.5f) - 5f) / 2f to innerH
            "flip_only" -> (innerW - 8f) / 2f to innerH * 0.80f
            else -> (innerW - 8f) / 2f to innerH * 0.60f
        }
        val cwPx = (cardW * u).toInt().coerceAtLeast(20)
        val chPx = (cardH * u).toInt().coerceAtLeast(20)
        val bg = FlipCards.background(cwPx, chPx, cs, u)
        val hinge = FlipCards.hinge(cwPx, chPx, cs, u)
        val digitSize = min(cardH * 0.80f, cardW * 0.62f)
        for ((bgId, clockId, hingeId) in listOf(Triple(R.id.fh_bg, R.id.fh_clock, R.id.fh_hinge), Triple(R.id.fm_bg, R.id.fm_clock, R.id.fm_hinge))) {
            rv.setImageViewBitmap(bgId, bg)
            rv.setImageViewBitmap(hingeId, hinge)
            rv.setTextColor(clockId, digit)
            rv.setTextViewTextSize(clockId, TypedValue.COMPLEX_UNIT_DIP, digitSize)
        }
        val hf = if (ctx.use24) "HH" else "hh"
        rv.setCharSequence(R.id.fh_clock, "setFormat12Hour", hf); rv.setCharSequence(R.id.fh_clock, "setFormat24Hour", hf)
        rv.setCharSequence(R.id.fm_clock, "setFormat12Hour", "mm"); rv.setCharSequence(R.id.fm_clock, "setFormat24Hour", "mm")
        ctx.options.timeZone?.let { tz -> listOf(R.id.fh_clock, R.id.fm_clock, R.id.fw_date).forEach { rv.setString(it, "setTimeZone", tz) } }

        val t1 = ctx.textColor
        val t2 = ctx.text2Color
        rv.setTextColor(R.id.fw_date, t2)
        if (layout == "flip_only") {
            rv.setTextViewTextSize(R.id.fw_date, TypedValue.COMPLEX_UNIT_DIP, (innerH * 0.11f).coerceIn(10f, 18f))
        }

        // Hava durumu bölümü
        val w = ctx.weather
        if (layout != "flip_only") {
            rv.setTextColor(R.id.fw_temp, t1)
            rv.setTextColor(R.id.fw_city, if (layout == "flip_row") t2 else t1)
            val iconPx = ((if (layout == "flip_row") innerH else innerH * 0.40f) * u).toInt().coerceIn(24, 400)
            if (w != null && ctx.options.showWeather) {
                rv.setTextViewText(R.id.fw_temp, Units.temp(w.temp, ctx.unit))
                rv.setTextViewText(R.id.fw_city, w.city + stale(ctx))
                rv.setImageViewBitmap(R.id.fw_icon, Gfx.weatherIconBitmap(w.code, w.isDay, iconPx, iconStyle(ctx)))
                if (layout == "flip_weather") {
                    val d = w.daily.firstOrNull()
                    rv.setTextViewText(R.id.fw_hilo, d?.let { "${Units.temp(it.max, ctx.unit)} / ${Units.temp(it.min, ctx.unit)}" } ?: "")
                    rv.setTextViewText(R.id.fw_cond, WeatherCodes.describe(w.code))
                }
            } else {
                rv.setTextViewText(R.id.fw_temp, "--°")
                rv.setTextViewText(R.id.fw_city, if (ctx.options.showWeather) "Hava verisi bekleniyor" else "")
                if (layout == "flip_weather") { rv.setTextViewText(R.id.fw_hilo, ""); rv.setTextViewText(R.id.fw_cond, "") }
            }
            if (layout == "flip_weather") {
                rv.setTextColor(R.id.fw_hilo, t2); rv.setTextColor(R.id.fw_cond, t2); rv.setTextColor(R.id.fw_alarm, t2)
                val tempSize = (innerH * 0.40f * 0.55f).coerceIn(16f, 40f)
                rv.setTextViewTextSize(R.id.fw_temp, TypedValue.COMPLEX_UNIT_DIP, tempSize)
                rv.setTextViewTextSize(R.id.fw_city, TypedValue.COMPLEX_UNIT_DIP, (tempSize * 0.48f).coerceIn(11f, 18f))
                val alarm = if (ctx.options.showAlarm) DeviceData.nextAlarm(ctx.context, ctx.use24) else null
                rv.setTextViewText(R.id.fw_alarm, alarm?.let { "⏰ $it" } ?: "")
            }
            rv.setOnClickPendingIntent(R.id.fw_icon, Intents.openWeather(ctx.context, ctx.appWidgetId))
        }
        rv.setOnClickPendingIntent(R.id.flip_pair, Intents.alarms(ctx.context, ctx.appWidgetId))
        rv.setOnClickPendingIntent(R.id.w_root, Intents.openApp(ctx.context, ctx.appWidgetId, ctx.design.id))
        return rv
    }

    fun iconStyle(ctx: RenderCtx) = when (ctx.style.surface) { "neon", "cyber", "matrix", "led", "terminal" -> "neon"; else -> if (ctx.style.variant.contains("line")) "line" else "htc" }

    /** Veri eskiyse (ör. internet yok) bunu açıkça belirt. */
    fun stale(ctx: RenderCtx): String {
        val w = ctx.weather ?: return ""
        if (ctx.weatherIsSample) return " · örnek"
        val ageMin = (System.currentTimeMillis() - w.fetchedAt) / 60000
        return when {
            ageMin > 24 * 60 -> " · ${ageMin / 1440} g önce"
            ageMin > 180 -> " · ${ageMin / 60} sa önce"
            else -> ""
        }
    }

    private fun weatherLine(ctx: RenderCtx): String? {
        val w = ctx.weather ?: return null
        if (!ctx.options.showWeather) return null
        return "${w.city}  ${Units.temp(w.temp, ctx.unit)}  ${WeatherCodes.describe(w.code)}${stale(ctx)}"
    }

    private fun alarmLine(ctx: RenderCtx): String? =
        if (ctx.options.showAlarm) DeviceData.nextAlarm(ctx.context, ctx.use24)?.let { "⏰ $it" } else null

    // ---------------------------------------------------------------- DİJİTAL
    fun digital(ctx: RenderCtx): RemoteViews {
        val p = Parts(ctx)
        val s = ctx.style
        val tz = ctx.options.timeZone
        val base = min(ctx.wDp * 0.24f, ctx.hDp * 0.42f).coerceAtLeast(18f)
        val t2 = ctx.text2Color
        val acc = ctx.accent
        val dateFmt = if (ctx.small) "EEE d MMM" else "EEEE, d MMMM"
        val click = Intents.alarms(ctx.context, ctx.appWidgetId)
        val kids = mutableListOf<RemoteViews>()
        var gravity = Gravity.CENTER
        var bg = p.surface()
        var pad = 12f

        when (ctx.design.layout) {
            "digital_center" -> {
                kids += p.clock(p.timeFormat(), base * 1.15f, tz = tz)
                if (ctx.options.showDate && ctx.hDp > 60) kids += p.clock(dateFmt, base * 0.26f, t2, tz = tz, padTop = 2f)
                if (ctx.hDp > 100) listOfNotNull(weatherLine(ctx), alarmLine(ctx)).joinToString("   ").takeIf { it.isNotBlank() }?.let { kids += p.text(it, base * 0.2f, acc, padTop = 4f) }
            }
            "digital_left" -> {
                val left = mutableListOf(p.clock(p.timeFormat(), base * 1.05f, tz = tz))
                if (ctx.options.showDate) left += p.clock(dateFmt, base * 0.24f, t2, tz = tz, padTop = 2f)
                val right = mutableListOf<RemoteViews>()
                ctx.weather?.takeIf { ctx.options.showWeather }?.let { w ->
                    val px = (base * 0.9f * ctx.u).toInt()
                    right += p.image(Gfx.weatherIconBitmap(w.code, w.isDay, px, iconStyle(ctx)))
                    right += p.text(Units.temp(w.temp, ctx.unit), base * 0.42f, font = "light")
                    right += p.text(w.city + stale(ctx), base * 0.18f, t2)
                }
                kids += p.split(left, right)
                pad = 16f
            }
            "digital_stacked" -> {
                val hf = if (ctx.use24) "HH" else "hh"
                kids += p.clock(hf, base * 1.3f, tz = tz)
                kids += p.clock("mm", base * 1.3f, acc, tz = tz)
                if (ctx.options.showDate && ctx.hDp > 120) kids += p.clock("EEEE d MMMM", base * 0.2f, t2, tz = tz, padTop = 4f)
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                pad = 16f
            }
            "digital_terminal" -> {
                val size = (base * 0.22f).coerceIn(9f, 16f)
                kids += p.text("user@android:~$ date", size, t2, "mono", padTop = 10f)
                kids += p.clock(if (ctx.use24) "EEE d MMM HH:mm:ss" else "EEE d MMM h:mm:ss a", size * 1.25f, acc, "mono", tz = tz, padTop = 2f)
                kids += p.text("user@android:~$ weather", size, t2, "mono", padTop = 4f)
                kids += p.text(ctx.weather?.let { "${it.city}: ${Units.tempFull(it.temp, ctx.unit)} ${WeatherCodes.describe(it.code)}${stale(ctx)}" } ?: "veri yok", size, ctx.textColor, "mono", padTop = 2f)
                if (ctx.hDp > 120) {
                    val b = DeviceData.battery(ctx.context)
                    kids += p.text("user@android:~$ battery → ${b.level}%${if (b.charging) " ⚡" else ""}", size, t2, "mono", padTop = 4f)
                }
                kids += p.text("█", size, acc, "mono", padTop = 2f)
                gravity = Gravity.START or Gravity.TOP
            }
            "digital_seconds" -> {
                kids += p.row(
                    p.clock(if (ctx.use24) "HH:mm" else "h:mm", base * 1.05f, tz = tz),
                    p.clock("ss", base * 0.42f, acc, tz = tz, padStart = 4f),
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                )
                if (ctx.options.showDate) kids += p.clock(dateFmt, base * 0.24f, t2, tz = tz, padTop = 2f)
            }
            "digital_pill" -> {
                val sz = (ctx.hDp * 0.42f).coerceIn(14f, 40f)
                kids += p.row(
                    p.clock(p.timeFormat(false), sz, tz = tz),
                    p.text("•", sz * 0.5f, acc, padStart = 8f, padEnd = 8f),
                    p.clock("EEE d", sz * 0.55f, t2, tz = tz),
                )
                pad = 6f
            }
            "digital_dual" -> {
                val zone2 = ctx.options.zones.firstOrNull() ?: "Europe/London"
                fun side(label: String, zone: String?) = listOf(
                    p.text(label, base * 0.2f, t2),
                    p.clock(p.timeFormat(false), base * 0.8f, tz = zone),
                    p.clock("EEE d MMM", base * 0.18f, acc, tz = zone),
                )
                kids += p.split(side(cityName(tz ?: TimeZone.getDefault().id), tz), side(cityName(zone2), zone2))
                pad = 16f
            }
            "world_clock" -> {
                val zones = (listOfNotNull(tz ?: TimeZone.getDefault().id) + ctx.options.zones.ifEmpty { listOf("Europe/London", "America/New_York", "Asia/Tokyo") }).distinct()
                val rows = (ctx.hDp / 36).coerceIn(1, 5)
                val sz = ((ctx.hDp - 16f) / rows * 0.5f).coerceIn(11f, 26f)
                zones.take(rows).forEachIndexed { i, z ->
                    kids += p.split(
                        listOf(p.text(cityName(z), sz * 0.75f, if (i == 0) acc else ctx.textColor)),
                        listOf(p.clock(if (ctx.use24) "HH:mm" else "h:mm a", sz, tz = z)),
                        padTop = if (i == 0) 0f else 4f,
                    )
                }
                pad = 14f
            }
            "digital_bigdate" -> {
                kids += p.row(
                    p.clock("d", base * 1.6f, acc, "thin", tz = tz),
                    p.col(
                        p.clock("EEEE", base * 0.3f, tz = tz),
                        p.clock("MMMM yyyy", base * 0.22f, t2, tz = tz),
                        p.clock(p.timeFormat(false), base * 0.5f, tz = tz, padTop = 2f),
                        gravity = Gravity.START,
                    ).also { it.setViewPadding(R.id.p_box, p.px(12f), 0, 0, 0) },
                )
            }
            "digital_info" -> {
                kids += p.clock(p.timeFormat(), base * 1.0f, tz = tz)
                if (ctx.options.showDate) kids += p.clock(dateFmt, base * 0.22f, t2, tz = tz)
                val b = DeviceData.battery(ctx.context)
                val chips = mutableListOf("🔋 ${b.level}%${if (b.charging) "⚡" else ""}")
                ctx.weather?.let { chips += "${Units.temp(it.temp, ctx.unit)} ${WeatherCodes.describe(it.code)}" }
                DeviceData.nextAlarm(ctx.context, ctx.use24)?.let { chips += "⏰ $it" }
                if (ctx.hDp > 90) kids += p.text(chips.joinToString("   "), base * 0.2f, acc, padTop = 6f)
            }
            "digital_line" -> {
                kids += p.clock(p.timeFormat(), base * 1.1f, font = "thin", tz = tz)
                val line = Gfx.bitmap((ctx.wPx * 0.5f).toInt(), (2 * ctx.u).toInt().coerceAtLeast(2))
                Canvas(line).drawColor(acc)
                kids += p.image(line, padTop = 4f)
                if (ctx.options.showDate) kids += p.clock("EEEE  ·  d MMMM", base * 0.2f, t2, tz = tz, padTop = 6f)
            }
            "digital_luxury" -> {
                kids += p.text("— ${cityName(tz ?: TimeZone.getDefault().id).uppercase()} —", base * 0.16f, acc, "serif")
                kids += p.clock(p.timeFormat(), base * 1.0f, font = "serif", tz = tz, padTop = 2f)
                if (!ctx.use24) kids += p.clock("a", base * 0.2f, acc, "serif", tz = tz)
                if (ctx.options.showDate) kids += p.clock("EEEE, d MMMM yyyy", base * 0.18f, t2, "serif", tz = tz, padTop = 4f)
                bg = p.surface { c, w, h ->
                    val g = Gfx.stroke(Gfx.alpha(acc, 0.6f), ctx.u * 0.8f)
                    c.drawRoundRect(android.graphics.RectF(ctx.u * 6, ctx.u * 6, w - ctx.u * 6, h - ctx.u * 6), ctx.style.radius * ctx.u * 0.7f, ctx.style.radius * ctx.u * 0.7f, g)
                }
            }
            "digital_vertical" -> {
                val hf = if (ctx.use24) "HH" else "hh"
                val sz = min(ctx.wDp * 0.42f, ctx.hDp * 0.3f)
                kids += p.clock(hf, sz, font = s.font, tz = tz)
                kids += p.text("• •", sz * 0.18f, acc)
                kids += p.clock("mm", sz, font = s.font, tz = tz)
                if (ctx.hDp > 170) kids += p.clock("EEE d", sz * 0.22f, t2, tz = tz, padTop = 4f)
            }
            "digital_glow" -> {
                // ışıma: metnin arkasına bulanık vurgu katmanı çizilir
                bg = p.surface { c, w, h ->
                    c.drawRoundRect(android.graphics.RectF(w * 0.12f, h * 0.22f, w * 0.88f, h * 0.7f), h * 0.3f, h * 0.3f,
                        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = Gfx.alpha(acc, 0.35f); maskFilter = android.graphics.BlurMaskFilter(h * 0.18f, android.graphics.BlurMaskFilter.Blur.NORMAL)
                        })
                }
                kids += p.clock(p.timeFormat(), base * 1.15f, Gfx.lighten(acc, 0.55f), tz = tz)
                if (ctx.options.showDate) kids += p.clock(dateFmt.uppercase(), base * 0.2f, acc, tz = tz, padTop = 4f)
            }
            else -> kids += p.clock(p.timeFormat(), base, tz = tz)
        }
        return p.root(bg, kids, gravity, pad, click = click)
    }

    fun cityName(zone: String): String = zone.substringAfterLast('/').replace('_', ' ').let {
        mapOf("Istanbul" to "İstanbul", "London" to "Londra", "New York" to "New York", "Tokyo" to "Tokyo", "Paris" to "Paris",
            "Berlin" to "Berlin", "Moscow" to "Moskova", "Dubai" to "Dubai", "Los Angeles" to "Los Angeles", "Sydney" to "Sidney",
            "Shanghai" to "Şanghay", "Athens" to "Atina", "Rome" to "Roma", "Amsterdam" to "Amsterdam", "Baku" to "Bakü")[it] ?: it
    }

    // ---------------------------------------------------------------- ANALOG
    fun analog(ctx: RenderCtx): RemoteViews {
        val p = Parts(ctx)
        val pkg = ctx.context.packageName
        val side = ctx.design.layout == "analog_side" && ctx.wDp > ctx.hDp * 1.4f
        val dialRv = RemoteViews(pkg, if (side) R.layout.part_analog_h else R.layout.part_analog)
        val dialDp = if (side) min(ctx.hDp - 16, (ctx.wDp / 2) - 12) else min(ctx.wDp - 16, ctx.hDp - (if (ctx.hDp > ctx.wDp * 1.15f && ctx.options.showDate) 40 else 16))
        val px = (dialDp * ctx.u).toInt().coerceIn(60, 640)
        val variant = ctx.style.variant.ifBlank { "classic" }
        dialRv.setImageViewBitmap(R.id.p_dial, Dials.dial(variant, px, ctx))
        if (ctx.options.timeZone != null) dialRv.setString(R.id.p_analog, "setTimeZone", ctx.options.timeZone)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+: tasarıma özel akrep/yelkovan/saniye. Bitmap yoğunluğu, ibrelerin
            // XML'deki 400dp'lik şeffaf kadranla aynı ölçekte çizilmesini sağlar.
            val handPx = 360
            fun icon(kind: String) = Icon.createWithBitmap(Dials.hand(variant, kind, handPx, ctx).also { it.density = (handPx * 160 / 400) })
            dialRv.setIcon(R.id.p_analog, "setHourHand", icon("hour"))
            dialRv.setIcon(R.id.p_analog, "setMinuteHand", icon("minute"))
            if (ctx.options.showSeconds) dialRv.setIcon(R.id.p_analog, "setSecondHand", icon("second"))
        }
        val kids = mutableListOf<RemoteViews>()
        if (side) {
            val right = p.box(false, Gravity.START or Gravity.CENTER_VERTICAL, listOfNotNull(
                p.clock("EEEE", 16f, tz = ctx.options.timeZone),
                p.clock("d MMMM", 13f, ctx.text2Color, tz = ctx.options.timeZone),
                ctx.weather?.takeIf { ctx.options.showWeather }?.let { p.text("${Units.temp(it.temp, ctx.unit)}  ${WeatherCodes.describe(it.code)}", 12f, ctx.accent, padTop = 6f) },
                alarmLine(ctx)?.let { p.text(it, 11f, ctx.text2Color, padTop = 2f) },
            ), weighted = true)
            right.setViewPadding(R.id.p_box, p.px(10f), 0, 0, 0)
            val row = RemoteViews(pkg, R.layout.part_split_h)
            row.addView(R.id.p_box, dialRv)
            row.addView(R.id.p_box, right)
            kids += row
        } else {
            kids += dialRv
            if (ctx.options.showDate && ctx.hDp > ctx.wDp * 1.15f) kids += p.clock("EEE d MMM", 13f, ctx.text2Color, tz = ctx.options.timeZone, padTop = 4f)
        }
        val bg = if (ctx.style.surface == "none") null else p.surface()
        return p.root(bg, kids, Gravity.CENTER, 8f, click = Intents.alarms(ctx.context, ctx.appWidgetId))
    }
}
