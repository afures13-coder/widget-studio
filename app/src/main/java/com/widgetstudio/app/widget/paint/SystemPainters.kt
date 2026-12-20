package com.widgetstudio.app.widget.paint

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.widgetstudio.app.data.DeviceData
import com.widgetstudio.app.widget.render.RenderCtx
import java.util.Locale
import kotlin.math.min

/**
 * Pil ve sistem widget'ları. Yalnızca Android'in izinsiz (veya normal izinle) sunduğu
 * bilgiler kullanılır; root veya özel izin gerekmez.
 */
object SystemPainters {
    val layouts = setOf("s_ring", "s_bar", "s_big", "s_temp", "s_charging", "s_cell", "s_segments", "s_pixel", "s_ram",
        "s_storage", "s_free", "s_device", "s_wifi", "s_bluetooth", "s_network", "s_dashboard", "s_usage", "s_dual_ring")

    private val tr = Locale("tr")

    private fun levelColor(level: Int, acc: Int) = when {
        level <= 15 -> Color.rgb(255, 69, 58)
        level <= 30 -> Color.rgb(255, 176, 32)
        else -> acc
    }

    fun draw(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        val u = ctx.u
        Gfx.surface(c, w, h, ctx.style, u)
        val fg = ctx.textColor
        val fg2 = ctx.text2Color
        val acc = ctx.accent
        val font = ctx.style.font
        val pad = 12 * u
        val b = DeviceData.battery(ctx.context)
        val lvl = b.level.coerceAtLeast(0)
        val lc = levelColor(lvl, acc)
        val track = Gfx.alpha(fg2, 0.18f)
        val m = min(w, h)

        fun label(s: String, y: Float) = Gfx.drawCentered(c, s, w / 2, y, Gfx.text(min(10 * u, m * 0.1f), fg2, font))

        when (ctx.design.layout) {
            "s_ring" -> {
                val r = m * 0.38f
                Gfx.ring(c, w / 2, h / 2, r, m * 0.07f, lvl / 100f, track, lc)
                Gfx.drawCentered(c, "%$lvl", w / 2, h / 2 - (if (b.charging) 4 * u else 0f), Gfx.text(r * 0.5f, fg, font))
                if (b.charging) Gfx.bolt(c, w / 2, h / 2 + r * 0.45f, r * 0.35f, lc)
            }
            "s_dual_ring" -> {
                val st = DeviceData.storage(); val mem = DeviceData.memory(ctx.context)
                val r = m * 0.4f
                Gfx.ring(c, w / 2, h / 2, r, m * 0.05f, lvl / 100f, track, lc)
                Gfx.ring(c, w / 2, h / 2, r * 0.78f, m * 0.05f, mem.usedPct / 100f, track, Color.rgb(139, 92, 246))
                Gfx.ring(c, w / 2, h / 2, r * 0.56f, m * 0.05f, st.usedPct / 100f, track, Color.rgb(45, 225, 194))
                Gfx.drawCentered(c, "%$lvl", w / 2, h / 2, Gfx.text(r * 0.3f, fg, font))
            }
            "s_bar" -> {
                c.drawText("Pil", pad, pad + 10 * u, Gfx.text(11 * u, fg2, font))
                c.drawText("%$lvl", w - pad, pad + 12 * u, Gfx.text(16 * u, fg, font, Paint.Align.RIGHT))
                Gfx.bar(c, RectF(pad, h / 2 - 5 * u, w - pad, h / 2 + 5 * u), lvl / 100f, track, lc, 5 * u)
                c.drawText(if (b.charging) "Şarj oluyor · ${b.plug}" else "Pilde", pad, h - pad, Gfx.text(10 * u, fg2, font))
                c.drawText(String.format(tr, "%.1f°C", b.tempC), w - pad, h - pad, Gfx.text(10 * u, fg2, font, Paint.Align.RIGHT))
            }
            "s_big" -> {
                Gfx.drawCentered(c, "$lvl", w / 2, h * 0.46f, Gfx.text(m * 0.5f, lc, "thin"))
                label(if (b.charging) "ŞARJ OLUYOR" else "PİL %", h * 0.82f)
            }
            "s_temp" -> {
                val t = b.tempC
                val tc = when { t >= 42 -> Color.rgb(255, 69, 58); t >= 36 -> Color.rgb(255, 176, 32); else -> Color.rgb(90, 200, 255) }
                // termometre
                val tx = w * 0.28f
                val tube = RectF(tx - 6 * u, h * 0.15f, tx + 6 * u, h * 0.7f)
                c.drawRoundRect(tube, 6 * u, 6 * u, Gfx.fill(track))
                val f = ((t - 15) / 35).toFloat().coerceIn(0.05f, 1f)
                c.drawRoundRect(RectF(tube.left + 2 * u, tube.bottom - tube.height() * f, tube.right - 2 * u, tube.bottom), 4 * u, 4 * u, Gfx.fill(tc))
                c.drawCircle(tx, h * 0.76f, 12 * u, Gfx.fill(tc))
                c.drawText(String.format(tr, "%.1f°", t), w * 0.45f, h * 0.52f, Gfx.text(m * 0.26f, fg, "light"))
                c.drawText("Pil sıcaklığı · ${b.health}", w * 0.45f, h * 0.52f + 16 * u, Gfx.text(9.5f * u, fg2, font))
            }
            "s_charging" -> {
                val r = m * 0.36f
                for (i in 3 downTo 1) c.drawCircle(w / 2, h / 2, r * (1 + i * 0.12f), Gfx.fill(Gfx.alpha(lc, if (b.charging) 0.08f * (4 - i) else 0.03f)))
                c.drawCircle(w / 2, h / 2, r, Gfx.fill(Gfx.alpha(lc, 0.25f)))
                if (b.charging) Gfx.bolt(c, w / 2, h / 2 - r * 0.15f, r * 0.7f, Color.WHITE)
                Gfx.drawCentered(c, "%$lvl", w / 2, h / 2 + r * (if (b.charging) 0.55f else 0f), Gfx.text(r * (if (b.charging) 0.32f else 0.55f), fg, font))
                label(if (b.charging) "Şarj · ${b.plug}" else "Şarj cihazı takılı değil", h - pad * 0.5f)
            }
            "s_cell" -> {
                // dikey pil hücresi
                val bw = min(w * 0.36f, h * 0.36f)
                val r = RectF(w / 2 - bw / 2, h * 0.14f, w / 2 + bw / 2, h * 0.84f)
                c.drawRoundRect(RectF(r.centerX() - bw * 0.2f, r.top - 5 * u, r.centerX() + bw * 0.2f, r.top + 2 * u), 2 * u, 2 * u, Gfx.fill(fg2))
                c.drawRoundRect(r, 8 * u, 8 * u, Gfx.stroke(fg2, 2.5f * u))
                val inner = RectF(r.left + 4 * u, r.top + 4 * u, r.right - 4 * u, r.bottom - 4 * u)
                c.drawRoundRect(RectF(inner.left, inner.bottom - inner.height() * lvl / 100f, inner.right, inner.bottom), 5 * u, 5 * u, Gfx.fill(lc))
                if (b.charging) Gfx.bolt(c, r.centerX(), r.centerY(), bw * 0.7f, Color.WHITE, Color.argb(120, 0, 0, 0))
                label("%$lvl", h - pad * 0.4f)
            }
            "s_segments" -> {
                val n = 10
                val on = (lvl + 5) / 10
                val gw = (w - pad * 2) / n
                val top = h * 0.3f; val bottom = h * 0.72f
                for (i in 0 until n) {
                    val r = RectF(pad + gw * i + 2 * u, top, pad + gw * (i + 1) - 2 * u, bottom)
                    if (i < on) {
                        c.drawRoundRect(r, 2 * u, 2 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lc; maskFilter = android.graphics.BlurMaskFilter(3 * u, android.graphics.BlurMaskFilter.Blur.NORMAL) })
                        c.drawRoundRect(r, 2 * u, 2 * u, Gfx.fill(Gfx.lighten(lc, 0.2f)))
                    } else c.drawRoundRect(r, 2 * u, 2 * u, Gfx.fill(Gfx.alpha(lc, 0.12f)))
                }
                c.drawText("BATTERY", pad, top - 6 * u, Gfx.text(9 * u, Gfx.alpha(lc, 0.8f), "mono"))
                c.drawText("${lvl.toString().padStart(3, '0')}%", w - pad, top - 6 * u, Gfx.text(11 * u, lc, "mono", Paint.Align.RIGHT))
                if (b.charging) c.drawText("CHARGING >>>", pad, h - pad * 0.7f, Gfx.text(9 * u, lc, "mono"))
            }
            "s_pixel" -> {
                // 8-bit piksel pil
                val px = (min(w / 22, h / 12))
                val ox = (w - px * 20) / 2; val oy = (h - px * 9) / 2
                fun cell(x: Int, y: Int, col: Int) = c.drawRect(ox + x * px, oy + y * px, ox + (x + 1) * px - u * 0.5f, oy + (y + 1) * px - u * 0.5f, Gfx.fill(col))
                for (x in 0 until 18) { cell(x, 0, fg); cell(x, 8, fg) }
                for (y in 0 until 9) { cell(0, y, fg); cell(17, y, fg) }
                for (y in 3..5) { cell(18, y, fg); cell(19, y, fg) }
                val bars = (lvl * 16 + 50) / 100
                for (x in 0 until bars) for (y in 2..6) cell(x + 1, y, lc)
                Gfx.drawCentered(c, "$lvl%", w / 2, oy + px * 11, Gfx.text(px * 1.6f, fg, "mono"))
            }
            "s_ram" -> {
                val mem = DeviceData.memory(ctx.context)
                val r = m * 0.36f
                Gfx.ring(c, w / 2, h / 2 - 4 * u, r, m * 0.06f, mem.usedPct / 100f, track, Color.rgb(139, 92, 246), acc)
                Gfx.drawCentered(c, "%${mem.usedPct}", w / 2, h / 2 - 4 * u, Gfx.text(r * 0.45f, fg, font))
                label("RAM · ${String.format(tr, "%.1f", mem.availMb / 1024.0)} GB boş", h - pad * 0.5f)
            }
            "s_storage" -> {
                val st = DeviceData.storage()
                c.drawText("Depolama", pad, pad + 10 * u, Gfx.text(12 * u, fg, font))
                c.drawText("%${st.usedPct} dolu", w - pad, pad + 10 * u, Gfx.text(11 * u, acc, font, Paint.Align.RIGHT))
                Gfx.bar(c, RectF(pad, h / 2 - 7 * u, w - pad, h / 2 + 7 * u), st.usedPct / 100f, track, acc, 7 * u)
                c.drawText(String.format(tr, "%.1f GB kullanıldı", st.totalGb - st.freeGb), pad, h - pad, Gfx.text(10 * u, fg2, font))
                c.drawText(String.format(tr, "%.0f GB toplam", st.totalGb), w - pad, h - pad, Gfx.text(10 * u, fg2, font, Paint.Align.RIGHT))
            }
            "s_free" -> {
                val st = DeviceData.storage()
                Gfx.drawCentered(c, String.format(tr, "%.1f", st.freeGb), w / 2, h * 0.45f, Gfx.text(m * 0.32f, fg, "light"))
                label("GB boş alan", h * 0.72f)
                Gfx.bar(c, RectF(pad * 1.5f, h * 0.82f, w - pad * 1.5f, h * 0.82f + 4 * u), 1f - st.usedPct / 100f, track, acc, 2 * u)
            }
            "s_device" -> {
                c.drawText(DeviceData.deviceName(), pad, pad + 12 * u, Gfx.text(14 * u, fg, font))
                val st = DeviceData.storage(); val mem = DeviceData.memory(ctx.context)
                val lines = listOf(DeviceData.androidVersion(), "RAM: ${String.format(tr, "%.1f", mem.totalMb / 1024.0)} GB", "Depolama: ${String.format(tr, "%.0f", st.totalGb)} GB",
                    "Açık kalma: ${DeviceData.uptimeText()}", "Pil sağlığı: ${b.health}")
                var y = pad + 30 * u
                lines.forEach { if (y < h - pad * 0.3f) { Gfx.drawFit(c, it, pad, y, w - pad * 2, Gfx.text(10.5f * u, fg2, font)); y += 15 * u } }
            }
            "s_wifi", "s_bluetooth", "s_network" -> {
                val net = DeviceData.network(ctx.context)
                val (on, title, sub) = when (ctx.design.layout) {
                    "s_wifi" -> Triple(net.wifi, "Wi-Fi", if (net.wifi) (if (net.validated) "Bağlı · İnternet var" else "Bağlı · İnternet yok") else "Bağlı değil")
                    "s_bluetooth" -> DeviceData.bluetoothOn(ctx.context).let { Triple(it == true, "Bluetooth", when (it) { true -> "Açık"; false -> "Kapalı"; null -> "Bilinmiyor" }) }
                    else -> Triple(net.connected, "Ağ", when { net.wifi -> "Wi-Fi"; net.cellular -> "Mobil veri"; net.connected -> "Bağlı"; else -> "Çevrimdışı" } + if (net.connected && !net.validated) " · erişim yok" else "")
                }
                val col = if (on) acc else Gfx.alpha(fg2, 0.6f)
                val cx = w / 2; val cy = h * 0.42f; val s = m * 0.28f
                when (ctx.design.layout) {
                    "s_wifi" -> for (i in 0 until 3) c.drawArc(RectF(cx - s * (i + 1) / 3, cy - s * (i + 1) / 3 + s * 0.3f, cx + s * (i + 1) / 3, cy + s * (i + 1) / 3 + s * 0.3f), 225f, 90f, false, Gfx.stroke(col, s * 0.12f))
                    "s_bluetooth" -> c.drawPath(Path().apply {
                        moveTo(cx - s * 0.35f, cy - s * 0.3f); lineTo(cx + s * 0.35f, cy + s * 0.3f); lineTo(cx, cy + s * 0.6f); lineTo(cx, cy - s * 0.6f); lineTo(cx + s * 0.35f, cy - s * 0.3f); lineTo(cx - s * 0.35f, cy + s * 0.3f)
                    }, Gfx.stroke(col, s * 0.1f))
                    else -> for (i in 0 until 4) c.drawRoundRect(RectF(cx - s * 0.5f + i * s * 0.27f, cy + s * 0.5f - s * (0.25f * (i + 1)), cx - s * 0.5f + i * s * 0.27f + s * 0.18f, cy + s * 0.5f), 2 * u, 2 * u, Gfx.fill(if (net.connected) col else Gfx.alpha(fg2, 0.3f)))
                }
                Gfx.drawCentered(c, title, w / 2, h * 0.74f, Gfx.text(min(12 * u, m * 0.12f), fg, font))
                Gfx.drawCentered(c, sub, w / 2, h * 0.88f, Gfx.text(min(9.5f * u, m * 0.09f), fg2, font))
            }
            "s_dashboard", "s_usage" -> {
                val st = DeviceData.storage(); val mem = DeviceData.memory(ctx.context); val net = DeviceData.network(ctx.context)
                val items = listOf(
                    Triple("Pil", "%$lvl", lvl / 100f), Triple("RAM", "%${mem.usedPct}", mem.usedPct / 100f),
                    Triple("Depolama", "%${st.usedPct}", st.usedPct / 100f),
                )
                if (ctx.design.layout == "s_dashboard") {
                    val cw = w / 3
                    items.forEachIndexed { i, (n, v, p) ->
                        val cx = cw * (i + 0.5f); val r = min(cw, h) * 0.3f
                        Gfx.ring(c, cx, h * 0.45f, r, r * 0.22f, p, track, listOf(lc, Color.rgb(139, 92, 246), Color.rgb(45, 225, 194))[i])
                        Gfx.drawCentered(c, v, cx, h * 0.45f, Gfx.text(r * 0.48f, fg, font))
                        Gfx.drawCentered(c, n, cx, h * 0.45f + r + 12 * u, Gfx.text(9.5f * u, fg2, font))
                    }
                } else {
                    var y = pad + 8 * u
                    c.drawText("Cihaz kullanımı", pad, y, Gfx.text(12 * u, fg, font)); y += 12 * u
                    val rowH = (h - y - pad) / 4
                    (items + Triple("Ağ", if (net.connected) (if (net.wifi) "Wi-Fi" else "Mobil") else "Yok", if (net.connected) 1f else 0f)).forEachIndexed { i, (n, v, p) ->
                        val yy = y + rowH * i + rowH * 0.5f
                        c.drawText(n, pad, yy + 4 * u, Gfx.text(10 * u, fg2, font))
                        Gfx.bar(c, RectF(pad + 64 * u, yy - 3 * u, w - pad - 44 * u, yy + 3 * u), p, track, acc, 3 * u)
                        c.drawText(v, w - pad, yy + 4 * u, Gfx.text(10 * u, fg, font, Paint.Align.RIGHT))
                    }
                }
            }
        }
    }
}
