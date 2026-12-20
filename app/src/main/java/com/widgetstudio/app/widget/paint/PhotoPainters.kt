package com.widgetstudio.app.widget.paint

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.widgetstudio.app.widget.render.RenderCtx
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * Fotoğraf widget'ları. Fotoğraflar Android Photo Picker ile seçilir, uygulamanın özel
 * klasörüne kopyalanır; hiçbir sunucuya yüklenmez.
 */
object PhotoPainters {
    val layouts = setOf("p_frame", "p_polaroid", "p_slideshow", "p_memory", "p_minimal", "p_glass", "p_collage", "p_favorite", "p_film", "p_circle", "p_stack")
    /** TextClock katmanlı (canlı saat/tarih) fotoğraf şablonları. */
    val liveLayouts = setOf("p_clock", "p_calendar")

    fun draw(c: Canvas, w: Float, h: Float, ctx: RenderCtx) {
        val u = ctx.u
        val pad = 10 * u
        val rad = ctx.style.radius * u
        val font = ctx.style.font
        val photo = ctx.photo()
        val full = RectF(0f, 0f, w, h)
        val lay = ctx.design.layout

        if (photo == null && lay != "p_collage") {
            Gfx.surface(c, w, h, ctx.style, u)
            c.drawRoundRect(RectF(pad, pad, w - pad, h - pad), rad * 0.7f, rad * 0.7f, Paint(Gfx.stroke(Gfx.alpha(ctx.text2Color, 0.5f), 1.5f * u)).apply {
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(6 * u, 5 * u), 0f)
            })
            Gfx.drawCentered(c, "＋", w / 2, h / 2 - 10 * u, Gfx.text(26 * u, ctx.accent, "light"))
            Gfx.drawCentered(c, "Fotoğraf seçmek için dokun", w / 2, h / 2 + 16 * u, Gfx.text(min(11 * u, w * 0.07f), ctx.text2Color, font))
            return
        }
        when (lay) {
            "p_frame" -> {
                Gfx.surface(c, w, h, ctx.style, u)
                Gfx.drawCover(c, photo!!, RectF(pad, pad, w - pad, h - pad), rad * 0.6f)
            }
            "p_minimal", "p_slideshow" -> {
                Gfx.drawCover(c, photo!!, full, rad)
                if (lay == "p_slideshow" && ctx.options.photos.size > 1) {
                    val n = ctx.options.photos.size.coerceAtMost(8)
                    val cur = ctx.options.photoIndex % ctx.options.photos.size
                    val total = n * 10 * u
                    for (i in 0 until n) c.drawCircle(w / 2 - total / 2 + i * 10 * u + 5 * u, h - 10 * u, 2.6f * u, Gfx.fill(if (i == cur % n) Color.WHITE else Color.argb(110, 255, 255, 255)))
                }
            }
            "p_polaroid" -> {
                c.drawRoundRect(RectF(3 * u, 5 * u, w - u, h), 4 * u, 4 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 0, 0); maskFilter = BlurMaskFilter(4 * u, BlurMaskFilter.Blur.NORMAL) })
                val card = RectF(0f, 0f, w - 3 * u, h - 5 * u)
                c.drawRoundRect(card, 4 * u, 4 * u, Gfx.fill(Color.rgb(250, 249, 245)))
                val bottom = card.height() * 0.2f
                Gfx.drawCover(c, photo!!, RectF(pad, pad, card.right - pad, card.bottom - bottom))
                Gfx.drawCentered(c, ctx.options.targetLabel.ifBlank { SimpleDateFormat("d MMMM yyyy", Locale("tr")).format(Date()) }, card.centerX(), card.bottom - bottom / 2, Gfx.text(min(12 * u, bottom * 0.45f), Color.rgb(60, 60, 70), "serif"))
            }
            "p_memory", "p_glass", "p_favorite" -> {
                Gfx.drawCover(c, photo!!, full, rad)
                val barH = min(40 * u, h * 0.3f)
                val bar = RectF(pad * 0.8f, h - barH - pad * 0.8f, w - pad * 0.8f, h - pad * 0.8f)
                when (lay) {
                    "p_glass" -> {
                        c.drawRoundRect(bar, 12 * u, 12 * u, Gfx.fill(Color.argb(110, 20, 22, 28)))
                        c.drawRoundRect(bar, 12 * u, 12 * u, Gfx.stroke(Color.argb(70, 255, 255, 255), u))
                    }
                    else -> c.drawRoundRect(full, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(0f, h * 0.5f, 0f, h, Color.TRANSPARENT, Color.argb(190, 0, 0, 0), Shader.TileMode.CLAMP)
                    })
                }
                val label = when (lay) {
                    "p_memory" -> "Günün anısı"
                    "p_favorite" -> "♥ ${ctx.options.targetLabel.ifBlank { "Favorim" }}"
                    else -> ctx.options.targetLabel.ifBlank { "Anılar" }
                }
                c.drawText(label, bar.left + 10 * u, bar.centerY() - 1 * u, Gfx.text(min(13 * u, barH * 0.35f), if (lay == "p_favorite") Color.rgb(255, 120, 150) else Color.WHITE, font))
                c.drawText(SimpleDateFormat("d MMMM, EEEE", Locale("tr")).format(Date()), bar.left + 10 * u, bar.centerY() + 12 * u, Gfx.text(min(10 * u, barH * 0.26f), Color.argb(210, 255, 255, 255), font))
            }
            "p_collage" -> {
                Gfx.surface(c, w, h, ctx.style, u)
                val list = ctx.photos(4)
                if (list.isEmpty()) { Gfx.drawCentered(c, "2–4 fotoğraf seçmek için dokun", w / 2, h / 2, Gfx.text(11 * u, ctx.text2Color, font)); return }
                val g = 4 * u
                val cells: List<RectF> = when (list.size) {
                    1 -> listOf(RectF(g, g, w - g, h - g))
                    2 -> listOf(RectF(g, g, w / 2 - g / 2, h - g), RectF(w / 2 + g / 2, g, w - g, h - g))
                    3 -> listOf(RectF(g, g, w * 0.6f - g / 2, h - g), RectF(w * 0.6f + g / 2, g, w - g, h / 2 - g / 2), RectF(w * 0.6f + g / 2, h / 2 + g / 2, w - g, h - g))
                    else -> listOf(RectF(g, g, w / 2 - g / 2, h / 2 - g / 2), RectF(w / 2 + g / 2, g, w - g, h / 2 - g / 2), RectF(g, h / 2 + g / 2, w / 2 - g / 2, h - g), RectF(w / 2 + g / 2, h / 2 + g / 2, w - g, h - g))
                }
                list.zip(cells).forEach { (b, r) -> Gfx.drawCover(c, b, r, rad * 0.5f) }
            }
            "p_film" -> {
                c.drawRoundRect(full, rad * 0.4f, rad * 0.4f, Gfx.fill(Color.rgb(18, 18, 18)))
                val hole = Gfx.fill(Color.rgb(235, 235, 235))
                val hs = 6 * u
                var x = 6 * u
                while (x < w - hs) { c.drawRoundRect(RectF(x, 3 * u, x + hs, 3 * u + hs * 0.8f), u, u, hole); c.drawRoundRect(RectF(x, h - 3 * u - hs * 0.8f, x + hs, h - 3 * u), u, u, hole); x += hs * 2 }
                val frames = ctx.photos(3).ifEmpty { listOf(photo!!) }
                val fw = (w - 8 * u) / frames.size
                frames.forEachIndexed { i, b -> Gfx.drawCover(c, b, RectF(4 * u + fw * i + 2 * u, hs + 6 * u, 4 * u + fw * (i + 1) - 2 * u, h - hs - 6 * u)) }
            }
            "p_circle" -> {
                val r = min(w, h) / 2 - 4 * u
                c.drawCircle(w / 2, h / 2, r + 3 * u, Gfx.fill(ctx.accent))
                c.save(); c.clipPath(Path().apply { addCircle(w / 2, h / 2, r, Path.Direction.CW) })
                Gfx.drawCover(c, photo!!, RectF(w / 2 - r, h / 2 - r, w / 2 + r, h / 2 + r)); c.restore()
            }
            "p_stack" -> {
                val list = ctx.photos(3).ifEmpty { listOf(photo!!) }
                val card = RectF(w * 0.14f, h * 0.12f, w * 0.86f, h * 0.88f)
                listOf(-8f, 6f, 0f).take(list.size).forEachIndexed { i, ang ->
                    c.save(); c.rotate(ang, w / 2, h / 2)
                    c.drawRect(card.left - 4 * u, card.top - 4 * u, card.right + 4 * u, card.bottom + 4 * u, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 0, 0, 0); maskFilter = BlurMaskFilter(4 * u, BlurMaskFilter.Blur.NORMAL) })
                    c.drawRect(card.left - 4 * u, card.top - 4 * u, card.right + 4 * u, card.bottom + 4 * u, Gfx.fill(Color.WHITE))
                    Gfx.drawCover(c, list[list.size - 1 - i.coerceAtMost(list.size - 1)], card)
                    c.restore()
                }
            }
        }
    }

    /** Canlı saatli/tarihli fotoğraf şablonlarının arka planı (karartma degradesi dahil). */
    fun liveBackground(ctx: RenderCtx): Bitmap {
        val b = Gfx.bitmap(ctx.wPx, ctx.hPx)
        val c = Canvas(b)
        val w = ctx.wPx.toFloat(); val h = ctx.hPx.toFloat()
        val photo = ctx.photo()
        val rad = ctx.style.radius * ctx.u
        if (photo != null) Gfx.drawCover(c, photo, RectF(0f, 0f, w, h), rad) else Gfx.surface(c, w, h, ctx.style, ctx.u)
        c.drawRoundRect(RectF(0f, 0f, w, h), rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h, Color.argb(30, 0, 0, 0), Color.argb(170, 0, 0, 0), Shader.TileMode.CLAMP)
        })
        return b
    }
}
