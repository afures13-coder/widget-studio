package com.widgetstudio.app.widget.paint

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.widgetstudio.app.data.Quotes
import com.widgetstudio.app.widget.render.RenderCtx
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/** Notlar, sayaçlar, üretkenlik, kısayollar ve diğer araç widget'ları. */
object ToolPainters {
    val noteLayouts = setOf("n_sticky", "n_quick", "n_shopping", "n_todo")
    val toolLayouts = setOf("t_countdown", "t_countup", "t_special", "t_event", "t_counter", "t_goal", "t_progress", "t_quote",
        "t_quote_day", "t_qr", "t_shortcut", "t_currency", "t_rss", "t_segment_counter", "t_panel")
    /** Ayrı RemoteViews düzeni kullanan araçlar. */
    val specialLayouts = setOf("t_pomodoro")

    private val tr = Locale("tr")

    private fun multiline(c: Canvas, text: String, x: Float, y: Float, width: Float, maxH: Float, p: android.text.TextPaint) {
        val sl = StaticLayout.Builder.obtain(text, 0, text.length, p, width.toInt().coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.1f)
            .setMaxLines((maxH / (p.textSize * 1.25f)).toInt().coerceAtLeast(1)).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        c.save(); c.translate(x, y); sl.draw(c); c.restore()
    }

    // ---------------- Notlar ----------------
    fun drawNote(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        val u = ctx.u
        val pad = 14 * u
        val note = ctx.note
        val lay = ctx.design.layout
        val paper = note?.color?.let { Gfx.color(it) } ?: Gfx.color(if (lay == "n_sticky") "#FFE28A" else ctx.style.bg)
        when (lay) {
            "n_sticky" -> {
                // yapışkan not: kıvrık köşe + bant
                c.drawRect(2 * u, 5 * u, w, h, Gfx.fill(Color.argb(60, 0, 0, 0)))
                val fold = 22 * u
                c.drawPath(Path().apply { moveTo(0f, 0f); lineTo(w - 2 * u, 0f); lineTo(w - 2 * u, h - 3 * u - fold); lineTo(w - 2 * u - fold, h - 3 * u); lineTo(0f, h - 3 * u); close() }, Gfx.fill(paper))
                c.drawPath(Path().apply { moveTo(w - 2 * u, h - 3 * u - fold); lineTo(w - 2 * u - fold, h - 3 * u - fold); lineTo(w - 2 * u - fold, h - 3 * u); close() }, Gfx.fill(Gfx.darken(paper, 0.15f)))
                c.save(); c.rotate(-4f, w / 2, 0f)
                c.drawRect(w / 2 - 24 * u, -4 * u, w / 2 + 24 * u, 10 * u, Gfx.fill(Color.argb(120, 255, 255, 255)))
                c.restore()
            }
            else -> Gfx.surface(c, w, h, ctx.style.copy(bg = if (lay == "n_quick") ctx.style.bg else ctx.style.bg), u)
        }
        val ink = if (lay == "n_sticky") Color.rgb(60, 50, 20) else ctx.textColor
        val ink2 = if (lay == "n_sticky") Color.rgb(110, 95, 50) else ctx.text2Color
        val font = if (lay == "n_sticky") "serif" else ctx.style.font
        if (note == null) {
            c.drawText(when (lay) { "n_shopping" -> "Alışveriş listesi"; "n_todo" -> "Yapılacaklar"; else -> "Not" }, pad, pad + 12 * u, Gfx.text(14 * u, ink, font))
            Gfx.drawFit(c, "Not seçmek veya yazmak için dokun", pad, pad + 32 * u, w - pad * 2, Gfx.text(11 * u, ink2, font))
            return
        }
        c.drawText(note.title.ifBlank { "Not" }, pad, pad + 12 * u, Gfx.text(14 * u, ink, if (font == "serif") "serif" else "sans"))
        val lines = note.body.lines().filter { it.isNotBlank() }
        when (lay) {
            "n_shopping", "n_todo" -> {
                val done = lines.count { it.startsWith("[x]", true) }
                if (lay == "n_todo" && lines.isNotEmpty()) {
                    c.drawText("$done/${lines.size}", w - pad, pad + 12 * u, Gfx.text(11 * u, ctx.accent, font, Paint.Align.RIGHT))
                    Gfx.bar(c, RectF(pad, pad + 18 * u, w - pad, pad + 21 * u), done / lines.size.toFloat(), Gfx.alpha(ink2, 0.2f), ctx.accent, 1.5f * u)
                }
                var y = pad + 38 * u
                for (l in lines) {
                    if (y > h - pad * 0.6f) { c.drawText("…", pad, y, Gfx.text(12 * u, ink2, font)); break }
                    val checked = l.startsWith("[x]", true)
                    val text = l.removePrefix("[x]").removePrefix("[X]").removePrefix("[ ]").trim()
                    val box = RectF(pad, y - 10 * u, pad + 11 * u, y + 1 * u)
                    if (lay == "n_shopping") c.drawCircle(box.centerX(), box.centerY(), 5.5f * u, if (checked) Gfx.fill(ctx.accent) else Gfx.stroke(ink2, 1.3f * u))
                    else c.drawRoundRect(box, 3 * u, 3 * u, if (checked) Gfx.fill(ctx.accent) else Gfx.stroke(ink2, 1.3f * u))
                    if (checked) c.drawPath(Path().apply { moveTo(box.left + 2.5f * u, box.centerY()); lineTo(box.left + 4.8f * u, box.bottom - 2.5f * u); lineTo(box.right - 2.2f * u, box.top + 2.5f * u) }, Gfx.stroke(Color.WHITE, 1.5f * u))
                    val tp = Gfx.text(12 * u, if (checked) Gfx.alpha(ink2, 0.7f) else ink, font).apply { isStrikeThruText = checked }
                    Gfx.drawFit(c, text, pad + 18 * u, y, w - pad * 2 - 18 * u, tp)
                    y += 18 * u
                }
            }
            else -> multiline(c, note.body, pad, pad + 22 * u, w - pad * 2, h - pad * 2 - 22 * u, Gfx.text(12.5f * u, ink, font))
        }
    }

    // ---------------- Araçlar ----------------
    fun daysBetween(from: Long, to: Long): Long {
        fun midnight(t: Long) = Calendar.getInstance().apply { timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        return Math.round((midnight(to) - midnight(from)) / 86_400_000.0)
    }

    fun sevenSeg(c: Canvas, digit: Char, x: Float, y: Float, w: Float, h: Float, on: Int, off: Int) {
        val segs = mapOf('0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd", '4' to "fgbc", '5' to "afgcd", '6' to "afgedc", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg", '-' to "g")[digit] ?: ""
        val t = w * 0.16f
        val rects = mapOf(
            'a' to RectF(x + t, y, x + w - t, y + t), 'g' to RectF(x + t, y + h / 2 - t / 2, x + w - t, y + h / 2 + t / 2), 'd' to RectF(x + t, y + h - t, x + w - t, y + h),
            'f' to RectF(x, y + t, x + t, y + h / 2 - t / 2), 'b' to RectF(x + w - t, y + t, x + w, y + h / 2 - t / 2),
            'e' to RectF(x, y + h / 2 + t / 2, x + t, y + h - t), 'c' to RectF(x + w - t, y + h / 2 + t / 2, x + w, y + h - t),
        )
        rects.forEach { (k, r) -> c.drawRoundRect(r, t / 2, t / 2, Gfx.fill(if (k in segs) on else off)) }
    }

    fun drawTool(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        val u = ctx.u
        Gfx.surface(c, w, h, ctx.style, u)
        val fg = ctx.textColor
        val fg2 = ctx.text2Color
        val acc = ctx.accent
        val font = ctx.style.font
        val pad = 12 * u
        val m = min(w, h)
        val o = ctx.options
        val now = System.currentTimeMillis()
        when (ctx.design.layout) {
            "t_countdown", "t_countup", "t_event" -> {
                val target = o.targetDate
                if (target == null) {
                    Gfx.drawCentered(c, "Tarih seçmek için dokun", w / 2, h / 2, Gfx.text(min(11 * u, w * 0.08f), fg2, font)); return
                }
                val days = if (ctx.design.layout == "t_countup") daysBetween(target, now) else daysBetween(now, target)
                val label = o.targetLabel.ifBlank { if (ctx.design.layout == "t_countup") "Başlangıçtan beri" else "Kalan" }
                val past = days < 0
                Gfx.drawCentered(c, label, w / 2, h * 0.2f, Gfx.text(min(11 * u, h * 0.1f), fg2, font))
                Gfx.drawCentered(c, "${abs(days)}", w / 2, h * 0.52f, Gfx.text(min(h * 0.42f, w * 0.3f), if (ctx.design.layout == "t_event") acc else fg, if (ctx.design.layout == "t_event") "black" else "light"))
                Gfx.drawCentered(c, if (past) "gün geçti" else "gün", w / 2, h * 0.76f, Gfx.text(min(11 * u, h * 0.1f), acc, font))
                if (h > 110 * u) Gfx.drawCentered(c, SimpleDateFormat("d MMMM yyyy", tr).format(Date(target)), w / 2, h - pad * 0.7f, Gfx.text(9.5f * u, fg2, font))
            }
            "t_special" -> {
                val list = ctx.specialDays.map { d ->
                    val t = Calendar.getInstance().apply { set(Calendar.MONTH, d.month - 1); set(Calendar.DAY_OF_MONTH, d.day) }
                    var dd = daysBetween(now, t.timeInMillis)
                    if (dd < 0) { t.add(Calendar.YEAR, 1); dd = daysBetween(now, t.timeInMillis) }
                    dd to d
                }.minByOrNull { it.first }
                if (list == null) { Gfx.drawCentered(c, "Özel gün ekleyin (Takvim)", w / 2, h / 2, Gfx.text(11 * u, fg2, font)); return }
                val r = m * 0.34f
                Gfx.ring(c, w / 2, h * 0.46f, r, m * 0.05f, 1f - list.first / 365f, Gfx.alpha(fg2, 0.18f), acc, Color.rgb(255, 90, 160))
                Gfx.drawCentered(c, if (list.first == 0L) "🎉" else "${list.first}", w / 2, h * 0.46f, Gfx.text(r * 0.6f, fg, font))
                Gfx.drawFit(c, list.second.title, pad, h - pad * 0.6f, w - pad * 2, Gfx.text(min(11 * u, m * 0.1f), fg2, font).apply { textAlign = Paint.Align.LEFT })
            }
            "t_counter", "t_segment_counter" -> {
                val label = o.targetLabel.ifBlank { "Sayaç" }
                if (ctx.design.layout == "t_segment_counter") {
                    val s = o.counter.coerceIn(-999, 9999).toString().padStart(4, ' ')
                    val dw = (w - pad * 2) / 4 * 0.78f
                    val dh = min(h * 0.55f, dw * 1.8f)
                    s.forEachIndexed { i, ch -> sevenSeg(c, ch, pad + (w - pad * 2) / 4 * i + dw * 0.14f, (h - dh) / 2, dw, dh, acc, Gfx.alpha(acc, 0.08f)) }
                    c.drawText(label.uppercase(tr), pad, pad, Gfx.text(9 * u, Gfx.alpha(acc, 0.8f), "mono"))
                } else {
                    Gfx.drawCentered(c, "${o.counter}", w / 2, h * 0.48f, Gfx.text(min(h * 0.45f, w * 0.32f), fg, font))
                    Gfx.drawCentered(c, label, w / 2, h * 0.82f, Gfx.text(min(10 * u, h * 0.1f), fg2, font))
                }
                c.drawText("−", pad * 0.8f, h / 2 + 6 * u, Gfx.text(18 * u, Gfx.alpha(fg2, 0.6f), "light"))
                c.drawText("+", w - pad * 0.8f, h / 2 + 6 * u, Gfx.text(18 * u, Gfx.alpha(fg2, 0.6f), "light", Paint.Align.RIGHT))
            }
            "t_goal" -> {
                val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) + Calendar.getInstance().get(Calendar.YEAR) * 1000L
                val count = if (o.goalDay == today) o.counter else 0
                val r = m * 0.34f
                Gfx.ring(c, w / 2, h * 0.45f, r, m * 0.08f, count / o.goal.coerceAtLeast(1).toFloat(), Gfx.alpha(fg2, 0.18f), acc, Color.rgb(45, 225, 194))
                Gfx.drawCentered(c, "$count/${o.goal}", w / 2, h * 0.45f, Gfx.text(r * 0.42f, fg, font))
                Gfx.drawCentered(c, o.targetLabel.ifBlank { "Günlük hedef" } + if (count >= o.goal) " ✓" else "", w / 2, h - pad * 0.6f, Gfx.text(min(10 * u, m * 0.09f), fg2, font))
            }
            "t_progress" -> {
                val cal = Calendar.getInstance()
                val dayPct = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f
                val weekPct = (((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) + dayPct) / 7f
                val monthPct = (cal.get(Calendar.DAY_OF_MONTH) - 1 + dayPct) / cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val yearPct = (cal.get(Calendar.DAY_OF_YEAR) - 1 + dayPct) / cal.getActualMaximum(Calendar.DAY_OF_YEAR)
                val rows = listOf("Gün" to dayPct, "Hafta" to weekPct, "Ay" to monthPct, "Yıl" to yearPct)
                val rh = (h - pad * 2) / rows.size
                rows.forEachIndexed { i, (n, p) ->
                    val y = pad + rh * (i + 0.5f)
                    c.drawText(n, pad, y + 4 * u, Gfx.text(10.5f * u, fg2, font))
                    Gfx.bar(c, RectF(pad + 44 * u, y - 3 * u, w - pad - 36 * u, y + 3 * u), p, Gfx.alpha(fg2, 0.18f), acc, 3 * u)
                    c.drawText("%${(p * 100).toInt()}", w - pad, y + 4 * u, Gfx.text(10.5f * u, fg, font, Paint.Align.RIGHT))
                }
            }
            "t_quote", "t_quote_day" -> {
                val (q, src) = if (ctx.design.layout == "t_quote_day") Quotes.ofDay(System.currentTimeMillis() / 86_400_000L) else Quotes.random(now)
                c.drawText("“", pad, pad + 26 * u, Gfx.text(40 * u, Gfx.alpha(acc, 0.7f), "serif"))
                multiline(c, q, pad + 6 * u, pad + 22 * u, w - pad * 2 - 6 * u, h - pad * 2 - 34 * u, Gfx.text(min(15 * u, h * 0.12f), fg, if (font == "sans") "serif" else font))
                c.drawText("— $src", w - pad, h - pad * 0.8f, Gfx.text(10 * u, fg2, font, Paint.Align.RIGHT))
            }
            "t_qr" -> {
                val text = o.qrText
                if (text.isBlank()) { Gfx.drawCentered(c, "QR içeriği için dokun", w / 2, h / 2, Gfx.text(11 * u, fg2, font)); return }
                val size = (m - pad * 2).toInt()
                val matrix = runCatching { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1)) }.getOrNull() ?: return
                val n = matrix.width
                val cell = size.toFloat() / n
                val ox = (w - size) / 2; val oy = (h - size) / 2
                c.drawRoundRect(RectF(ox - 4 * u, oy - 4 * u, ox + size + 4 * u, oy + size + 4 * u), 8 * u, 8 * u, Gfx.fill(Color.WHITE))
                val dot = Gfx.fill(Color.BLACK)
                for (y in 0 until n) for (x in 0 until n) if (matrix[x, y]) c.drawRect(ox + x * cell, oy + y * cell, ox + (x + 1) * cell + 0.5f, oy + (y + 1) * cell + 0.5f, dot)
            }
            "t_shortcut" -> {
                val (glyph, def) = when (o.shortcutType) {
                    "call" -> "☎" to "Ara"; "sms" -> "✉" to "Mesaj"; "web" -> "🌐" to "Web"; "map" -> "📍" to "Harita"
                    "timer" -> "⏲" to "Zamanlayıcı"; "stopwatch" -> "⏱" to "Kronometre"; "alarm" -> "⏰" to "Alarmlar"; "app" -> "▦" to "Uygulama"
                    else -> "＋" to "Kısayol seç"
                }
                val r = m * 0.3f
                c.drawCircle(w / 2, h * 0.42f, r, Gfx.fill(acc))
                ctx.shortcutIcon?.let { ic -> Gfx.drawCover(c, ic, RectF(w / 2 - r * 0.8f, h * 0.42f - r * 0.8f, w / 2 + r * 0.8f, h * 0.42f + r * 0.8f), r * 0.3f) }
                    ?: Gfx.drawCentered(c, glyph, w / 2, h * 0.42f, Gfx.text(r, Color.WHITE, "sans"))
                Gfx.drawCentered(c, o.shortcutLabel.ifBlank { def }, w / 2, h * 0.42f + r + 12 * u, Gfx.text(min(11 * u, m * 0.11f), fg, font))
            }
            "t_panel" -> {
                // 4'lü hızlı panel: zamanlayıcı, kronometre, alarmlar, takvim
                val items = listOf("⏲" to "Zamanlayıcı", "⏱" to "Kronometre", "⏰" to "Alarm", "📅" to "Takvim")
                val cw = w / 4
                items.forEachIndexed { i, (g, n) ->
                    val cx = cw * (i + 0.5f)
                    c.drawCircle(cx, h * 0.42f, min(cw, h) * 0.26f, Gfx.fill(Gfx.alpha(acc, 0.2f)))
                    Gfx.drawCentered(c, g, cx, h * 0.42f, Gfx.text(min(cw, h) * 0.24f, fg, "sans"))
                    Gfx.drawCentered(c, n, cx, h * 0.82f, Gfx.text(min(9.5f * u, cw * 0.14f), fg2, font))
                }
            }
            "t_currency" -> {
                val cur = ctx.currency
                c.drawText("Döviz · ${o.currencyBase}", pad, pad + 10 * u, Gfx.text(12 * u, fg, font))
                if (cur == null) { Gfx.drawFit(c, "Kur verisi bekleniyor (internet gerekli)", pad, pad + 32 * u, w - pad * 2, Gfx.text(10.5f * u, fg2, font)); return }
                var y = pad + 32 * u
                o.currencyTargets.forEach { t ->
                    val v = cur.rates[t] ?: return@forEach
                    if (y > h - pad - 10 * u) return@forEach
                    c.drawText("1 ${cur.base} → $t", pad, y, Gfx.text(11 * u, fg2, font))
                    c.drawText(String.format(tr, "%.4f", v), w - pad, y, Gfx.text(13 * u, fg, font, Paint.Align.RIGHT))
                    y += 18 * u
                }
                Gfx.drawFit(c, "ECB referans kuru · ${cur.date} · gerçek zamanlı değil", pad, h - pad * 0.6f, w - pad * 2, Gfx.text(8.5f * u, acc, font))
            }
            "t_rss" -> {
                val rss = ctx.rss
                c.drawText(rss?.feedTitle?.ifBlank { null } ?: "Haber başlıkları", pad, pad + 10 * u, Gfx.text(12 * u, acc, font))
                if (o.rssUrl.isBlank()) { Gfx.drawFit(c, "RSS adresi eklemek için dokun", pad, pad + 32 * u, w - pad * 2, Gfx.text(11 * u, fg2, font)); return }
                if (rss == null) { Gfx.drawFit(c, "Akış yükleniyor / erişilemedi", pad, pad + 32 * u, w - pad * 2, Gfx.text(11 * u, fg2, font)); return }
                var y = pad + 30 * u
                rss.titles.forEach { t ->
                    if (y > h - pad * 0.5f) return@forEach
                    c.drawCircle(pad + 2 * u, y - 4 * u, 2 * u, Gfx.fill(acc))
                    Gfx.drawFit(c, t, pad + 10 * u, y, w - pad * 2 - 10 * u, Gfx.text(11 * u, fg, font))
                    y += 17 * u
                }
                val age = (now - rss.fetchedAt) / 60000
                c.drawText(if (age < 60) "$age dk önce" else "${age / 60} sa önce", w - pad, pad + 10 * u, Gfx.text(9 * u, fg2, font, Paint.Align.RIGHT))
            }
        }
    }

    /** Pomodoro arka planı (ilerleme halkası widget'ta değil, kalan süre Chronometer ile canlı gösterilir). */
    fun pomodoroBg(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        Gfx.surface(c, w, h, ctx.style, ctx.u)
        val r = min(w, h) * 0.46f
        c.drawCircle(w / 2, h / 2, r, Gfx.stroke(Gfx.alpha(ctx.accent, 0.25f), 3 * ctx.u))
        c.drawArc(RectF(w / 2 - r, h / 2 - r, w / 2 + r, h / 2 + r), -90f, 90f, false, Gfx.stroke(ctx.accent, 3 * ctx.u))
    }
}
