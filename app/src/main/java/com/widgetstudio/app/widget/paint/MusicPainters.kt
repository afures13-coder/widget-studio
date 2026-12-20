package com.widgetstudio.app.widget.paint

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.widgetstudio.app.data.NowPlaying
import com.widgetstudio.app.widget.render.RenderCtx
import kotlin.math.min

/** Müzik widget'ları: bilgi alanı + arka plan + kontrol düğmeleri (her tasarımda farklı stil). */
object MusicPainters {
    val layouts = setOf("m_minimal", "m_retro", "m_premium", "m_album", "m_control", "m_dark", "m_glass", "m_neon", "m_compact", "m_vinyl", "m_wave", "m_card")
    val rowLayouts = setOf("m_control", "m_compact")

    fun background(w: Int, h: Int, ctx: RenderCtx, np: NowPlaying?): Bitmap {
        val b = Gfx.bitmap(w, h)
        val c = Canvas(b)
        val u = ctx.u
        val rad = ctx.style.radius * u
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        when (ctx.design.layout) {
            "m_premium", "m_album" -> {
                val art = np?.art
                if (art != null) {
                    // bulanık kapak arka planı (küçült-büyüt ile ucuz bulanıklık)
                    val small = Bitmap.createScaledBitmap(art, 12, 12, true)
                    Gfx.drawCover(c, small, rect, rad)
                    c.drawRoundRect(rect, rad, rad, Gfx.fill(Color.argb(if (ctx.design.layout == "m_album") 60 else 120, 0, 0, 0)))
                } else Gfx.surface(c, w.toFloat(), h.toFloat(), ctx.style, u)
                if (ctx.design.layout == "m_album" && art != null) {
                    Gfx.drawCover(c, art, rect, rad)
                    c.drawRoundRect(rect, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(0f, h * 0.35f, 0f, h.toFloat(), Color.TRANSPARENT, Color.argb(220, 0, 0, 0), Shader.TileMode.CLAMP)
                    })
                }
            }
            "m_retro" -> {
                Gfx.surface(c, w.toFloat(), h.toFloat(), ctx.style, u)
                // kaset gövdesi
                val body = RectF(w * 0.05f, h * 0.06f, w * 0.95f, h * 0.64f)
                c.drawRoundRect(body, 8 * u, 8 * u, Gfx.fill(Color.rgb(40, 38, 36)))
                c.drawRoundRect(RectF(body.left + 10 * u, body.top + 6 * u, body.right - 10 * u, body.top + body.height() * 0.45f), 4 * u, 4 * u, Gfx.fill(Color.rgb(238, 220, 180)))
                c.drawRect(body.left + 10 * u, body.top + body.height() * 0.32f, body.right - 10 * u, body.top + body.height() * 0.36f, Gfx.fill(Color.rgb(230, 90, 60)))
                val win = RectF(body.centerX() - body.width() * 0.25f, body.top + body.height() * 0.55f, body.centerX() + body.width() * 0.25f, body.bottom - 6 * u)
                c.drawRoundRect(win, win.height() / 2, win.height() / 2, Gfx.fill(Color.rgb(20, 20, 20)))
                for (x in listOf(win.left + win.height() / 2, win.right - win.height() / 2)) {
                    c.drawCircle(x, win.centerY(), win.height() * 0.38f, Gfx.fill(Color.rgb(230, 230, 230)))
                    c.drawCircle(x, win.centerY(), win.height() * 0.18f, Gfx.fill(Color.rgb(20, 20, 20)))
                }
            }
            "m_neon" -> {
                Gfx.surface(c, w.toFloat(), h.toFloat(), ctx.style.copy(surface = "neon"), u)
            }
            "m_vinyl" -> {
                Gfx.surface(c, w.toFloat(), h.toFloat(), ctx.style, u)
            }
            else -> Gfx.surface(c, w.toFloat(), h.toFloat(), ctx.style, u)
        }
        return b
    }

    fun info(w: Int, h: Int, ctx: RenderCtx, np: NowPlaying?, access: Boolean): Bitmap {
        val b = Gfx.bitmap(w, h)
        val c = Canvas(b)
        val u = ctx.u
        val fg = ctx.textColor
        val fg2 = ctx.text2Color
        val acc = ctx.accent
        val font = ctx.style.font
        val pad = 12 * u
        val wf = w.toFloat(); val hf = h.toFloat()
        val title = when {
            !access -> "Müzik erişimi kapalı"
            np == null -> "Şu an çalan yok"
            else -> np.title
        }
        val sub = when {
            !access -> "Dokun › Bildirim erişimini aç"
            np == null -> "Bir müzik uygulamasında çalmaya başlayın"
            else -> listOf(np.artist, np.appLabel).filter { it.isNotBlank() }.joinToString(" · ")
        }
        fun art(r: RectF, radius: Float) {
            val a = np?.art
            if (a != null) Gfx.drawCover(c, a, r, radius)
            else {
                c.drawRoundRect(r, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(r.left, r.top, r.right, r.bottom, acc, Gfx.darken(acc, 0.6f), Shader.TileMode.CLAMP) })
                Gfx.drawCentered(c, "♪", r.centerX(), r.centerY(), Gfx.text(r.height() * 0.5f, Color.WHITE, "sans"))
            }
        }
        fun progress(y: Float, x0: Float = pad, x1: Float = wf - pad) {
            if (np == null || np.duration <= 0) return
            Gfx.bar(c, RectF(x0, y, x1, y + 3 * u), (np.position.toFloat() / np.duration), Gfx.alpha(fg2, 0.25f), acc, 1.5f * u)
        }
        val tSize = min(15 * u, hf * 0.2f)
        when (ctx.design.layout) {
            "m_album" -> {
                Gfx.drawFit(c, title, pad, hf - pad - 16 * u, wf - pad * 2, Gfx.text(tSize, Color.WHITE, font))
                Gfx.drawFit(c, sub, pad, hf - pad, wf - pad * 2, Gfx.text(11 * u, Color.argb(200, 255, 255, 255), font))
            }
            "m_retro" -> {
                val body = RectF(wf * 0.05f, hf * 0.06f / 0.66f, wf * 0.95f, hf)
                Gfx.drawFit(c, title, body.left + 16 * u, hf * 0.22f, body.width() - 32 * u, Gfx.text(min(13 * u, hf * 0.14f), Color.rgb(40, 30, 20), "mono"))
                Gfx.drawFit(c, sub, body.left + 16 * u, hf * 0.36f, body.width() - 32 * u, Gfx.text(min(9 * u, hf * 0.1f), Color.rgb(90, 70, 50), "mono"))
            }
            "m_vinyl" -> {
                val d = min(hf - pad, wf * 0.45f)
                val cx = pad + d / 2; val cy = hf / 2 + 2 * u
                c.drawCircle(cx, cy, d / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx, cy, d / 2, Color.rgb(30, 30, 30), Color.rgb(8, 8, 8), Shader.TileMode.CLAMP) })
                for (i in 1..6) c.drawCircle(cx, cy, d / 2 * (0.45f + i * 0.08f), Gfx.stroke(Color.argb(30, 255, 255, 255), 0.6f * u))
                val labelR = d * 0.2f
                val a = np?.art
                if (a != null) { c.save(); c.clipPath(Path().apply { addCircle(cx, cy, labelR, Path.Direction.CW) }); Gfx.drawCover(c, a, RectF(cx - labelR, cy - labelR, cx + labelR, cy + labelR)); c.restore() }
                else c.drawCircle(cx, cy, labelR, Gfx.fill(acc))
                c.drawCircle(cx, cy, 2.5f * u, Gfx.fill(Color.BLACK))
                val tx = pad + d + 12 * u
                Gfx.drawFit(c, title, tx, hf * 0.45f, wf - tx - pad, Gfx.text(tSize, fg, font))
                Gfx.drawFit(c, sub, tx, hf * 0.45f + 16 * u, wf - tx - pad, Gfx.text(10.5f * u, fg2, font))
                if (np?.playing == true) c.drawText("▶ çalıyor", tx, hf * 0.45f + 32 * u, Gfx.text(9.5f * u, acc, font))
            }
            "m_wave" -> {
                Gfx.drawFit(c, title, pad, pad + tSize, wf - pad * 2, Gfx.text(tSize, fg, font))
                Gfx.drawFit(c, sub, pad, pad + tSize + 15 * u, wf - pad * 2, Gfx.text(10.5f * u, fg2, font))
                val n = 28
                val bw = (wf - pad * 2) / n
                val rnd = java.util.Random((np?.title ?: "x").hashCode().toLong())
                val base = hf - 6 * u
                for (i in 0 until n) {
                    val bh = (hf * 0.35f) * (0.2f + rnd.nextFloat() * 0.8f) * (if (np?.playing == true) 1f else 0.25f)
                    c.drawRoundRect(RectF(pad + bw * i + bw * 0.2f, base - bh, pad + bw * (i + 0.8f), base), bw * 0.3f, bw * 0.3f, Gfx.fill(Gfx.mix(acc, Color.rgb(255, 90, 160), i / n.toFloat())))
                }
            }
            "m_control", "m_compact" -> {
                val a = hf - 12 * u
                art(RectF(8 * u, 6 * u, 8 * u + a, 6 * u + a), if (ctx.design.layout == "m_compact") a / 2 else 8 * u)
                val tx = 8 * u + a + 10 * u
                Gfx.drawFit(c, title, tx, hf / 2 - 1 * u, wf - tx - 4 * u, Gfx.text(min(13 * u, hf * 0.28f), fg, font))
                Gfx.drawFit(c, sub, tx, hf / 2 + 13 * u, wf - tx - 4 * u, Gfx.text(min(10 * u, hf * 0.2f), fg2, font))
            }
            "m_card", "m_premium", "m_glass", "m_dark", "m_neon" -> {
                val a = hf - pad * 1.5f
                val hasArt = ctx.design.layout != "m_dark"
                if (hasArt) art(RectF(pad, pad, pad + a, pad + a), if (ctx.design.layout == "m_neon") a / 2 else 10 * u)
                val tx = if (hasArt) pad * 2 + a else pad
                val tcol = if (ctx.design.layout == "m_premium") Color.WHITE else fg
                Gfx.drawFit(c, title, tx, pad + a * 0.42f, wf - tx - pad, Gfx.text(tSize, tcol, font))
                Gfx.drawFit(c, sub, tx, pad + a * 0.42f + 16 * u, wf - tx - pad, Gfx.text(11 * u, fg2, font))
                progress(pad + a - 3 * u, tx, wf - pad)
            }
            else -> { // m_minimal
                Gfx.drawFit(c, title, pad, hf * 0.55f, wf - pad * 2, Gfx.text(tSize * 1.1f, fg, font))
                Gfx.drawFit(c, sub, pad, hf * 0.55f + 16 * u, wf - pad * 2, Gfx.text(11 * u, fg2, font))
                progress(hf - 6 * u)
            }
        }
        return b
    }

    /** Kontrol düğmesi ikonları – tasarıma göre stil. */
    fun button(kind: String, px: Int, ctx: RenderCtx, playing: Boolean): Bitmap {
        val b = Gfx.bitmap(px, px)
        val c = Canvas(b)
        val s = px / 100f
        val cx = px / 2f; val cy = px / 2f
        val lay = ctx.design.layout
        val acc = ctx.accent
        val fg = when (lay) { "m_album", "m_premium" -> Color.WHITE; "m_retro" -> Color.rgb(238, 220, 180); else -> ctx.textColor }
        val main = kind == "play"
        if (main) when (lay) {
            "m_neon" -> {
                c.drawCircle(cx, cy, 30 * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5 * s; color = acc; maskFilter = BlurMaskFilter(6 * s, BlurMaskFilter.Blur.NORMAL) })
                c.drawCircle(cx, cy, 30 * s, Gfx.stroke(Gfx.lighten(acc, 0.5f), 2 * s))
            }
            "m_retro" -> c.drawRoundRect(RectF(cx - 30 * s, cy - 22 * s, cx + 30 * s, cy + 22 * s), 6 * s, 6 * s, Gfx.fill(Color.rgb(70, 66, 60)))
            "m_minimal", "m_dark" -> Unit
            else -> c.drawCircle(cx, cy, 30 * s, Gfx.fill(if (lay == "m_glass" || lay == "m_album" || lay == "m_premium") Color.argb(70, 255, 255, 255) else acc))
        }
        val col = if (main && lay !in setOf("m_minimal", "m_dark", "m_neon", "m_retro") && !(lay == "m_glass" || lay == "m_album" || lay == "m_premium")) Color.WHITE else fg
        val p = Gfx.fill(col)
        val sz = if (main) 14f * s else 13f * s
        when (kind) {
            "play" -> if (playing) {
                c.drawRoundRect(RectF(cx - sz * 0.8f, cy - sz, cx - sz * 0.25f, cy + sz), 2 * s, 2 * s, p)
                c.drawRoundRect(RectF(cx + sz * 0.25f, cy - sz, cx + sz * 0.8f, cy + sz), 2 * s, 2 * s, p)
            } else c.drawPath(Path().apply { moveTo(cx - sz * 0.6f, cy - sz); lineTo(cx + sz, cy); lineTo(cx - sz * 0.6f, cy + sz); close() }, p)
            "next" -> {
                c.drawPath(Path().apply { moveTo(cx - sz, cy - sz * 0.8f); lineTo(cx + sz * 0.4f, cy); lineTo(cx - sz, cy + sz * 0.8f); close() }, p)
                c.drawRect(cx + sz * 0.45f, cy - sz * 0.8f, cx + sz * 0.75f, cy + sz * 0.8f, p)
            }
            "prev" -> {
                c.drawPath(Path().apply { moveTo(cx + sz, cy - sz * 0.8f); lineTo(cx - sz * 0.4f, cy); lineTo(cx + sz, cy + sz * 0.8f); close() }, p)
                c.drawRect(cx - sz * 0.75f, cy - sz * 0.8f, cx - sz * 0.45f, cy + sz * 0.8f, p)
            }
        }
        return b
    }
}
