package com.widgetstudio.app.widget.paint

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.widgetstudio.app.data.DeviceData
import com.widgetstudio.app.data.TurkishHolidays
import com.widgetstudio.app.widget.render.RenderCtx
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

/** Takvim widget çizimleri. Türkçe tarih biçimi, Pazartesi ile başlayan hafta. */
object CalendarPainters {
    val layouts = setOf("c_month", "c_month_mini", "c_week", "c_agenda", "c_bigdate", "c_minimal", "c_tearoff", "c_events",
        "c_holidays", "c_special", "c_year_progress", "c_timeline", "c_split")

    private val tr = Locale("tr")
    private fun fmt(p: String, d: Date = Date()) = SimpleDateFormat(p, tr).format(d)

    fun draw(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        val u = ctx.u
        Gfx.surface(c, w, h, ctx.style, u)
        val fg = ctx.textColor
        val fg2 = ctx.text2Color
        val acc = ctx.accent
        val font = ctx.style.font
        val pad = 12 * u
        val now = Calendar.getInstance()
        val today = now.get(Calendar.DAY_OF_MONTH)

        fun monthGrid(area: RectF, compact: Boolean) {
            val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
            val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Pazartesi=0
            val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val rows = (offset + days + 6) / 7
            val cw = area.width() / 7
            val headerH = if (compact) 12 * u else 16 * u
            val rh = (area.height() - headerH) / rows
            val ts = min(rh * 0.5f, cw * 0.45f)
            listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz").forEachIndexed { i, d ->
                Gfx.drawCentered(c, if (compact) d.take(1) else d, area.left + cw * (i + 0.5f), area.top + headerH / 2, Gfx.text(min(9 * u, ts * 0.8f), if (i >= 5) acc else fg2, font))
            }
            val eventsDays = DeviceData.events(ctx.context, 31, 60).map { Calendar.getInstance().apply { timeInMillis = it.begin } }
                .filter { it.get(Calendar.MONTH) == now.get(Calendar.MONTH) }.map { it.get(Calendar.DAY_OF_MONTH) }.toSet()
            for (d in 1..days) {
                val idx = offset + d - 1
                val cx = area.left + cw * (idx % 7 + 0.5f)
                val cy = area.top + headerH + rh * (idx / 7 + 0.5f)
                val day = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, d) }
                val holiday = TurkishHolidays.isHoliday(day)
                if (d == today) c.drawCircle(cx, cy, min(rh, cw) * 0.44f, Gfx.fill(acc))
                Gfx.drawCentered(c, "$d", cx, cy, Gfx.text(ts, when { d == today -> Color.WHITE; holiday -> Color.rgb(255, 90, 90); idx % 7 >= 5 -> Gfx.alpha(fg, 0.75f); else -> fg }, font))
                if (d in eventsDays && d != today) c.drawCircle(cx, cy + ts * 0.75f, 1.6f * u, Gfx.fill(acc))
            }
        }

        when (ctx.design.layout) {
            "c_month" -> {
                c.drawText(fmt("MMMM yyyy").replaceFirstChar { it.uppercase() }, pad, pad + 10 * u, Gfx.text(14 * u, fg, font))
                c.drawText(fmt("EEEE"), w - pad, pad + 10 * u, Gfx.text(11 * u, acc, font, Paint.Align.RIGHT))
                monthGrid(RectF(pad * 0.6f, pad + 18 * u, w - pad * 0.6f, h - pad * 0.6f), false)
            }
            "c_month_mini" -> {
                Gfx.drawCentered(c, fmt("MMMM").uppercase(tr), w / 2, pad * 0.9f, Gfx.text(10 * u, acc, "condensed"))
                monthGrid(RectF(pad * 0.4f, pad * 1.6f, w - pad * 0.4f, h - pad * 0.4f), true)
            }
            "c_week" -> {
                val start = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -((get(Calendar.DAY_OF_WEEK) + 5) % 7)) }
                val cw = (w - pad * 2) / 7
                c.drawText("${fmt("MMMM")} · ${now.get(Calendar.WEEK_OF_YEAR)}. hafta", pad, pad + 8 * u, Gfx.text(11 * u, fg2, font))
                val top = pad + 16 * u
                for (i in 0 until 7) {
                    val d = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                    val isToday = d.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
                    val r = RectF(pad + cw * i + 2 * u, top, pad + cw * (i + 1) - 2 * u, h - pad)
                    c.drawRoundRect(r, 10 * u, 10 * u, Gfx.fill(if (isToday) acc else Gfx.alpha(fg, 0.06f)))
                    Gfx.drawCentered(c, fmt("EEE", d.time), r.centerX(), r.top + r.height() * 0.3f, Gfx.text(min(10 * u, cw * 0.3f), if (isToday) Color.WHITE else fg2, font))
                    Gfx.drawCentered(c, "${d.get(Calendar.DAY_OF_MONTH)}", r.centerX(), r.top + r.height() * 0.66f, Gfx.text(min(17 * u, cw * 0.45f), if (isToday) Color.WHITE else if (TurkishHolidays.isHoliday(d)) Color.rgb(255, 90, 90) else fg, font))
                }
            }
            "c_agenda", "c_events", "c_timeline" -> {
                val events = DeviceData.events(ctx.context, 7, 10)
                c.drawText(fmt("d MMMM, EEEE"), pad, pad + 10 * u, Gfx.text(13 * u, fg, font))
                var y = pad + 26 * u
                if (!DeviceData.hasCalendarPermission(ctx.context)) {
                    Gfx.drawFit(c, "Takvim izni verilmedi.", pad, y + 6 * u, w - pad * 2, Gfx.text(11 * u, fg2, font))
                    Gfx.drawFit(c, "Uygulama › Ayarlar › Takvim izni", pad, y + 22 * u, w - pad * 2, Gfx.text(10 * u, acc, font))
                    return
                }
                if (events.isEmpty()) { Gfx.drawFit(c, "Önümüzdeki 7 günde etkinlik yok", pad, y + 6 * u, w - pad * 2, Gfx.text(11 * u, fg2, font)); return }
                val rowH = if (ctx.design.layout == "c_events") 34 * u else 24 * u
                for (e in events) {
                    if (y + rowH > h - pad * 0.5f) break
                    val col = if (e.color != 0) e.color or 0xFF000000.toInt() else acc
                    val time = if (e.allDay) "Tüm gün" else fmt(if (ctx.use24) "HH:mm" else "h:mm a", Date(e.begin))
                    val dayLabel = fmt("EEE", Date(e.begin))
                    when (ctx.design.layout) {
                        "c_events" -> {
                            val r = RectF(pad, y, w - pad, y + rowH - 4 * u)
                            c.drawRoundRect(r, 8 * u, 8 * u, Gfx.fill(Gfx.alpha(col, 0.22f)))
                            c.drawRoundRect(RectF(r.left, r.top, r.left + 4 * u, r.bottom), 2 * u, 2 * u, Gfx.fill(col))
                            Gfx.drawFit(c, e.title, r.left + 10 * u, r.top + 13 * u, r.width() - 20 * u, Gfx.text(11.5f * u, fg, font))
                            c.drawText("$dayLabel · $time", r.left + 10 * u, r.top + 26 * u, Gfx.text(9.5f * u, fg2, font))
                        }
                        "c_timeline" -> {
                            c.drawCircle(pad + 4 * u, y + 6 * u, 3.5f * u, Gfx.fill(col))
                            c.drawLine(pad + 4 * u, y + 10 * u, pad + 4 * u, y + rowH, Gfx.stroke(Gfx.alpha(fg2, 0.3f), u))
                            c.drawText(time, pad + 14 * u, y + 10 * u, Gfx.text(10 * u, acc, font))
                            Gfx.drawFit(c, e.title, pad + 66 * u, y + 10 * u, w - pad * 2 - 66 * u, Gfx.text(11.5f * u, fg, font))
                        }
                        else -> {
                            c.drawRect(pad, y, pad + 3 * u, y + rowH - 6 * u, Gfx.fill(col))
                            Gfx.drawFit(c, e.title, pad + 10 * u, y + 11 * u, w - pad * 2 - 70 * u, Gfx.text(11.5f * u, fg, font))
                            c.drawText("$dayLabel $time", w - pad, y + 11 * u, Gfx.text(9.5f * u, fg2, font, Paint.Align.RIGHT))
                        }
                    }
                    y += rowH
                }
            }
            "c_bigdate" -> {
                val big = min(h * 0.62f, w * 0.42f)
                c.drawText("$today", pad, h * 0.5f + big * 0.36f, Gfx.text(big, acc, "black"))
                val x = pad + Gfx.text(big, acc, "black").measureText("$today") + 10 * u
                c.drawText(fmt("EEEE"), x, h * 0.42f, Gfx.text(min(18 * u, h * 0.16f), fg, font))
                c.drawText(fmt("MMMM yyyy"), x, h * 0.42f + 18 * u, Gfx.text(12 * u, fg2, font))
                TurkishHolidays.fixed.firstOrNull { it.month == now.get(Calendar.MONTH) + 1 && it.day == today }?.let {
                    Gfx.drawFit(c, it.name, x, h * 0.42f + 34 * u, w - x - pad, Gfx.text(10 * u, Color.rgb(255, 110, 110), font))
                }
            }
            "c_minimal" -> {
                Gfx.drawCentered(c, fmt("EEEE").uppercase(tr), w / 2, h * 0.32f, Gfx.text(min(11 * u, h * 0.1f), acc, "condensed"))
                Gfx.drawCentered(c, fmt("d MMMM"), w / 2, h * 0.58f, Gfx.text(min(w * 0.12f, h * 0.24f), fg, "light"))
                Gfx.drawCentered(c, fmt("yyyy"), w / 2, h * 0.8f, Gfx.text(10 * u, fg2, font))
            }
            "c_tearoff" -> {
                // Yaprak takvim: kırmızı üst bant, spiral delikler, dev gün
                val band = h * 0.26f
                c.drawRoundRect(RectF(0f, 0f, w, band + 10 * u), ctx.style.radius * u, ctx.style.radius * u, Gfx.fill(Color.rgb(214, 48, 49)))
                c.drawRect(0f, band, w, band + 10 * u, Gfx.fill(Color.rgb(214, 48, 49)))
                c.drawRect(0f, band + 10 * u, w, h - ctx.style.radius * u, Gfx.fill(Color.rgb(250, 248, 242)))
                c.drawRoundRect(RectF(0f, band + 10 * u, w, h), ctx.style.radius * u, ctx.style.radius * u, Gfx.fill(Color.rgb(250, 248, 242)))
                for (i in 1..6) c.drawCircle(w * i / 7f, band * 0.35f, 3 * u, Gfx.fill(Color.rgb(120, 20, 20)))
                Gfx.drawCentered(c, fmt("MMMM yyyy").uppercase(tr), w / 2, band * 0.72f, Gfx.text(min(12 * u, band * 0.35f), Color.WHITE, "condensed"))
                Gfx.drawCentered(c, "$today", w / 2, band + (h - band) * 0.48f, Gfx.text(min((h - band) * 0.6f, w * 0.45f), Color.rgb(30, 30, 30), "black"))
                Gfx.drawCentered(c, fmt("EEEE"), w / 2, h - (h - band) * 0.12f, Gfx.text(min(12 * u, h * 0.09f), Color.rgb(180, 40, 40), font))
            }
            "c_holidays" -> {
                c.drawText("Resmî Tatiller", pad, pad + 10 * u, Gfx.text(13 * u, fg, font))
                var y = pad + 30 * u
                TurkishHolidays.upcoming(now, 4).forEach { (days, hd) ->
                    if (y > h - pad) return@forEach
                    c.drawText(if (days == 0) "Bugün" else "$days gün", w - pad, y, Gfx.text(11 * u, acc, font, Paint.Align.RIGHT))
                    Gfx.drawFit(c, "${hd.day} ${monthName(hd.month)} · ${hd.name}", pad, y, w - pad * 2 - 50 * u, Gfx.text(11 * u, fg, font))
                    y += 19 * u
                }
                Gfx.drawFit(c, "Dini bayramlar her yıl değiştiği için listelenmez", pad, h - pad * 0.5f, w - pad * 2, Gfx.text(8 * u, Gfx.alpha(fg2, 0.7f), font))
            }
            "c_special" -> {
                c.drawText("Özel Günler", pad, pad + 10 * u, Gfx.text(13 * u, fg, font))
                val list = ctx.specialDays.map { d ->
                    val t = (now.clone() as Calendar).apply { set(Calendar.MONTH, d.month - 1); set(Calendar.DAY_OF_MONTH, d.day); set(Calendar.HOUR_OF_DAY, 0) }
                    val n0 = (now.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 0) }
                    if (t.before(n0)) t.add(Calendar.YEAR, 1)
                    ((t.timeInMillis - n0.timeInMillis + 3_600_000) / 86_400_000L).toInt() to d
                }.sortedBy { it.first }
                if (list.isEmpty()) {
                    Gfx.drawFit(c, "Henüz özel gün eklenmedi", pad, pad + 32 * u, w - pad * 2, Gfx.text(11 * u, fg2, font))
                    Gfx.drawFit(c, "Uygulama › Takvim › Özel günler", pad, pad + 48 * u, w - pad * 2, Gfx.text(10 * u, acc, font))
                    return
                }
                var y = pad + 30 * u
                list.take(5).forEach { (days, d) ->
                    if (y > h - pad * 0.5f) return@forEach
                    val icon = when (d.type) { "birthday" -> "🎂"; "anniversary" -> "💍"; else -> "⭐" }
                    val age = d.year?.let { " (${now.get(Calendar.YEAR) + (if (days > 0 && d.month - 1 < now.get(Calendar.MONTH)) 1 else 0) - it})" } ?: ""
                    Gfx.drawFit(c, "$icon ${d.title}$age", pad, y, w - pad * 2 - 54 * u, Gfx.text(11.5f * u, fg, font))
                    c.drawText(if (days == 0) "Bugün!" else "$days gün", w - pad, y, Gfx.text(11 * u, acc, font, Paint.Align.RIGHT))
                    y += 19 * u
                }
            }
            "c_year_progress" -> {
                val doy = now.get(Calendar.DAY_OF_YEAR)
                val total = now.getActualMaximum(Calendar.DAY_OF_YEAR)
                val pct = doy.toFloat() / total
                c.drawText("${now.get(Calendar.YEAR)}", pad, pad + 14 * u, Gfx.text(16 * u, fg, font))
                c.drawText("%${(pct * 100).toInt()}", w - pad, pad + 14 * u, Gfx.text(16 * u, acc, font, Paint.Align.RIGHT))
                // 12 ay çubukları
                val top = pad + 24 * u
                val bw = (w - pad * 2) / 12
                for (m in 0 until 12) {
                    val r = RectF(pad + bw * m + 2 * u, top, pad + bw * (m + 1) - 2 * u, h - pad - 12 * u)
                    val done = when { m < now.get(Calendar.MONTH) -> 1f; m == now.get(Calendar.MONTH) -> today.toFloat() / now.getActualMaximum(Calendar.DAY_OF_MONTH); else -> 0f }
                    c.drawRoundRect(r, 3 * u, 3 * u, Gfx.fill(Gfx.alpha(fg, 0.08f)))
                    if (done > 0) c.drawRoundRect(RectF(r.left, r.bottom - r.height() * done, r.right, r.bottom), 3 * u, 3 * u, Gfx.fill(if (done < 1f) acc else Gfx.alpha(acc, 0.55f)))
                    Gfx.drawCentered(c, monthName(m + 1).take(1), r.centerX(), h - pad * 0.6f, Gfx.text(8 * u, fg2, font))
                }
                Gfx.drawCentered(c, "${total - doy} gün kaldı", w / 2, pad + 9 * u, Gfx.text(10 * u, fg2, font))
            }
            "c_split" -> {
                // Sol yarı: büyük tarih; sağ yarı: mini ay
                val half = w * 0.4f
                Gfx.drawCentered(c, fmt("EEEE"), half / 2, h * 0.28f, Gfx.text(min(12 * u, half * 0.14f), acc, font))
                Gfx.drawCentered(c, "$today", half / 2, h * 0.56f, Gfx.text(min(h * 0.4f, half * 0.55f), fg, "light"))
                Gfx.drawCentered(c, fmt("MMMM"), half / 2, h * 0.82f, Gfx.text(11 * u, fg2, font))
                c.drawLine(half, pad, half, h - pad, Gfx.stroke(Gfx.alpha(fg2, 0.25f), u))
                monthGrid(RectF(half + 4 * u, pad * 0.6f, w - pad * 0.5f, h - pad * 0.5f), true)
            }
        }
    }

    fun monthName(m: Int) = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")[m - 1]

}
