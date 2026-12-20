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
import android.graphics.SweepGradient
import com.widgetstudio.app.widget.render.RenderCtx
import kotlin.math.cos
import kotlin.math.sin

/** Analog kadran ve ibre çizimleri. Her varyant ayrı bir kadran tasarımıdır. */
object Dials {
    private fun pt(cx: Float, cy: Float, r: Float, deg: Double) =
        (cx + r * sin(Math.toRadians(deg)).toFloat()) to (cy - r * cos(Math.toRadians(deg)).toFloat())

    fun dial(variant: String, px: Int, ctx: RenderCtx): Bitmap {
        val b = Gfx.bitmap(px, px)
        val c = Canvas(b)
        val cx = px / 2f
        val cy = px / 2f
        val r = px / 2f * 0.96f
        val s = px / 200f
        val acc = ctx.accent
        val fg = ctx.textColor
        val face = Gfx.color(ctx.style.bg)
        val face2 = Gfx.color(ctx.style.bg2 ?: ctx.style.bg)

        fun ticks(n: Int, outer: Float, len: Float, width: Float, color: Int, skipEvery: Int = 0) {
            val p = Gfx.stroke(color, width)
            for (i in 0 until n) {
                if (skipEvery > 0 && i % skipEvery == 0) continue
                val a = i * 360.0 / n
                val (x1, y1) = pt(cx, cy, outer, a)
                val (x2, y2) = pt(cx, cy, outer - len, a)
                c.drawLine(x1, y1, x2, y2, p)
            }
        }
        fun numbers(labels: List<String>, radius: Float, size: Float, color: Int, font: String) {
            val tp = Gfx.text(size, color, font)
            labels.forEachIndexed { i, l -> val (x, y) = pt(cx, cy, radius, (i + 1) * 30.0); Gfx.drawCentered(c, l, x, y, tp) }
        }
        fun faceFill(col1: Int, col2: Int) = c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy * 0.8f, r * 1.2f, col1, col2, Shader.TileMode.CLAMP)
        })

        when (variant) {
            "minimal" -> {
                faceFill(face, face2)
                ticks(12, r * 0.92f, r * 0.08f, 3 * s, Gfx.alpha(fg, 0.8f))
            }
            "roman" -> {
                faceFill(Gfx.lighten(face, 0.05f), face2)
                c.drawCircle(cx, cy, r * 0.97f, Gfx.stroke(acc, 2.5f * s))
                c.drawCircle(cx, cy, r * 0.70f, Gfx.stroke(Gfx.alpha(acc, 0.4f), 1f * s))
                ticks(60, r * 0.93f, r * 0.04f, 1f * s, Gfx.alpha(fg, 0.6f))
                numbers(listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"), r * 0.80f, 17 * s, fg, "serif")
            }
            "luxury" -> {
                c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = SweepGradient(cx, cy, intArrayOf(Color.rgb(212, 175, 95), Color.rgb(120, 90, 40), Color.rgb(240, 210, 140), Color.rgb(120, 90, 40), Color.rgb(212, 175, 95)), null)
                })
                c.drawCircle(cx, cy, r * 0.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(cx, cy * 0.85f, r, Gfx.lighten(face, 0.12f), face2, Shader.TileMode.CLAMP)
                })
                // güneş ışını dokusu
                val sun = Gfx.stroke(Color.argb(14, 255, 255, 255), 1f * s)
                for (i in 0 until 120) { val (x, y) = pt(cx, cy, r * 0.88f, i * 3.0); c.drawLine(cx, cy, x, y, sun) }
                val gold = Color.rgb(226, 190, 110)
                for (i in 0 until 12) {
                    val a = i * 30.0
                    val (x1, y1) = pt(cx, cy, r * 0.84f, a); val (x2, y2) = pt(cx, cy, r * (if (i % 3 == 0) 0.66f else 0.72f), a)
                    c.drawLine(x1, y1, x2, y2, Gfx.stroke(gold, (if (i % 3 == 0) 6f else 3.5f) * s))
                }
                Gfx.drawCentered(c, "WIDGET STUDIO", cx, cy - r * 0.38f, Gfx.text(8 * s, gold, "serif"))
                c.drawRoundRect(RectF(cx + r * 0.38f, cy - 9 * s, cx + r * 0.62f, cy + 9 * s), 2 * s, 2 * s, Gfx.fill(Color.rgb(240, 236, 226)))
                Gfx.drawCentered(c, java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH).toString(), cx + r * 0.5f, cy, Gfx.text(11 * s, Color.BLACK, "bold"))
            }
            "railway" -> {
                c.drawCircle(cx, cy, r, Gfx.fill(Color.WHITE))
                c.drawCircle(cx, cy, r, Gfx.stroke(Color.rgb(40, 40, 40), 4 * s))
                for (i in 0 until 60) {
                    val major = i % 5 == 0
                    val a = i * 6.0
                    val (x1, y1) = pt(cx, cy, r * 0.92f, a); val (x2, y2) = pt(cx, cy, r * (if (major) 0.70f else 0.85f), a)
                    c.drawLine(x1, y1, x2, y2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; strokeWidth = (if (major) 8f else 2.5f) * s })
                }
            }
            "neon" -> {
                c.drawCircle(cx, cy, r, Gfx.fill(face))
                c.drawCircle(cx, cy, r * 0.86f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 8 * s; color = acc; maskFilter = BlurMaskFilter(10 * s, BlurMaskFilter.Blur.NORMAL) })
                c.drawCircle(cx, cy, r * 0.86f, Gfx.stroke(Gfx.lighten(acc, 0.5f), 2.5f * s))
                for (i in 0 until 12) {
                    val (x, y) = pt(cx, cy, r * 0.72f, i * 30.0)
                    c.drawCircle(x, y, (if (i % 3 == 0) 5f else 2.8f) * s, Gfx.fill(Gfx.lighten(acc, 0.4f)))
                }
            }
            "skeleton" -> {
                c.drawCircle(cx, cy, r, Gfx.fill(Gfx.alpha(face, 0.92f)))
                // görünür dişliler (mekanik)
                fun gear(gx: Float, gy: Float, gr: Float, teeth: Int, col: Int) {
                    val path = Path()
                    for (i in 0 until teeth * 2) {
                        val a = i * Math.PI / teeth
                        val rr = if (i % 2 == 0) gr else gr * 0.84f
                        val x = gx + (rr * cos(a)).toFloat(); val y = gy + (rr * sin(a)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(gx - gr, gy - gr, gx + gr, gy + gr, Gfx.lighten(col, 0.3f), Gfx.darken(col, 0.3f), Shader.TileMode.CLAMP) })
                    c.drawCircle(gx, gy, gr * 0.5f, Gfx.fill(Gfx.alpha(face, 0.9f)))
                    c.drawCircle(gx, gy, gr * 0.12f, Gfx.fill(Color.rgb(200, 40, 60)))
                }
                val brass = Color.rgb(190, 150, 80)
                gear(cx - r * 0.3f, cy + r * 0.25f, r * 0.28f, 18, brass)
                gear(cx + r * 0.32f, cy + r * 0.3f, r * 0.2f, 14, Color.rgb(170, 175, 185))
                gear(cx + r * 0.1f, cy - r * 0.35f, r * 0.24f, 16, brass)
                c.drawCircle(cx, cy, r * 0.97f, Gfx.stroke(Color.rgb(170, 175, 185), 5 * s))
                ticks(12, r * 0.94f, r * 0.1f, 3.5f * s, Color.rgb(230, 232, 236))
            }
            "dots" -> {
                faceFill(face, face2)
                for (i in 0 until 60) {
                    val (x, y) = pt(cx, cy, r * 0.88f, i * 6.0)
                    c.drawCircle(x, y, (if (i % 5 == 0) 4.5f else 1.6f) * s, Gfx.fill(if (i % 15 == 0) acc else Gfx.alpha(fg, 0.75f)))
                }
            }
            "bauhaus" -> {
                c.drawCircle(cx, cy, r, Gfx.fill(Color.rgb(242, 236, 222)))
                val tp = Gfx.text(18 * s, Color.rgb(30, 30, 30), "bold")
                listOf(12, 3, 6, 9).forEach { n -> val (x, y) = pt(cx, cy, r * 0.75f, n * 30.0); Gfx.drawCentered(c, "$n", x, y, tp) }
                listOf(1, 2, 4, 5, 7, 8, 10, 11).forEach { n -> val (x, y) = pt(cx, cy, r * 0.78f, n * 30.0); c.drawCircle(x, y, 3 * s, Gfx.fill(Color.rgb(30, 30, 30))) }
                c.drawArc(RectF(cx - r * 0.3f, cy + r * 0.25f, cx + r * 0.3f, cy + r * 0.85f), 180f, 180f, true, Gfx.fill(Color.rgb(222, 60, 40)))
            }
            "glass" -> {
                c.drawCircle(cx, cy, r, Gfx.fill(Color.argb(90, 30, 34, 44)))
                c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, px.toFloat(), px.toFloat(), Color.argb(70, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
                })
                c.drawCircle(cx, cy, r * 0.985f, Gfx.stroke(Color.argb(110, 255, 255, 255), 1.5f * s))
                ticks(12, r * 0.9f, r * 0.12f, 4 * s, Color.argb(220, 255, 255, 255))
            }
            "sport" -> {
                c.drawCircle(cx, cy, r, Gfx.fill(Color.rgb(16, 16, 18)))
                c.drawCircle(cx, cy, r * 0.97f, Gfx.stroke(acc, 6 * s))
                ticks(60, r * 0.88f, r * 0.05f, 1.5f * s, Color.argb(160, 255, 255, 255))
                numbers((1..12).map { (it * 5).toString().padStart(2, '0') }, r * 0.74f, 11 * s, Color.argb(220, 255, 255, 255), "condensed")
                for (i in 0 until 12) { val (x, y) = pt(cx, cy, r * 0.58f, i * 30.0); c.drawCircle(x, y, 2.4f * s, Gfx.fill(acc)) }
                Gfx.drawCentered(c, "CHRONO", cx, cy + r * 0.32f, Gfx.text(9 * s, Gfx.alpha(fg, 0.6f), "condensed"))
            }
            "htc" -> {
                // HTC Sense saat kadranı esintisi: koyu parlak kadran, gümüş çerçeve
                c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 0f, px.toFloat(), Color.rgb(210, 214, 220), Color.rgb(110, 114, 122), Shader.TileMode.CLAMP) })
                c.drawCircle(cx, cy, r * 0.92f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx, cy * 0.7f, r, Color.rgb(64, 66, 72), Color.rgb(14, 14, 16), Shader.TileMode.CLAMP) })
                ticks(60, r * 0.88f, r * 0.04f, 1.2f * s, Color.argb(150, 255, 255, 255))
                numbers((1..12).map { it.toString() }, r * 0.72f, 15 * s, Color.WHITE, "condensed")
                c.drawArc(RectF(cx - r * 0.9f, cy - r * 0.9f, cx + r * 0.9f, cy + r * 0.9f), 200f, 140f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = r * 0.35f; color = Color.argb(24, 255, 255, 255)
                })
            }
            else -> { // classic
                faceFill(Gfx.lighten(face, 0.06f), face2)
                c.drawCircle(cx, cy, r * 0.98f, Gfx.stroke(Gfx.alpha(fg, 0.25f), 2 * s))
                ticks(60, r * 0.92f, r * 0.05f, 1.2f * s, Gfx.alpha(fg, 0.5f), skipEvery = 5)
                ticks(12, r * 0.92f, r * 0.1f, 3.5f * s, fg)
                numbers((1..12).map { it.toString() }, r * 0.72f, 16 * s, fg, ctx.style.font)
            }
        }
        // API 29-30'da ibreler sistemden gelir; merkez pimi kadranda çizilir.
        c.drawCircle(cx, cy, 5 * s, Gfx.fill(acc))
        return b
    }

    /** İbre bitmap'i: kare, merkezden 12 yönüne doğru (AnalogClock döndürür). */
    fun hand(variant: String, kind: String, px: Int, ctx: RenderCtx): Bitmap {
        val b = Gfx.bitmap(px, px)
        val c = Canvas(b)
        val cx = px / 2f
        val cy = px / 2f
        val s = px / 100f
        val fg = ctx.textColor
        val acc = ctx.accent
        val len = when (kind) { "hour" -> 24f; "minute" -> 37f; else -> 40f } * s
        val width = when (kind) { "hour" -> 3.2f; "minute" -> 2.2f; else -> 0.8f } * s
        val col = when {
            kind == "second" -> if (variant == "railway") Color.rgb(210, 30, 30) else acc
            variant == "railway" || variant == "bauhaus" -> Color.rgb(25, 25, 25)
            variant == "luxury" -> Color.rgb(232, 200, 130)
            variant == "neon" -> Gfx.lighten(acc, 0.5f)
            else -> fg
        }
        // gölge
        if (variant != "neon") {
            val sh = Path().apply { addRoundRect(RectF(cx - width / 2 + s * 0.8f, cy - len + s * 0.8f, cx + width / 2 + s * 0.8f, cy + 6 * s + s * 0.8f), width, width, Path.Direction.CW) }
            c.drawPath(sh, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0); maskFilter = BlurMaskFilter(s, BlurMaskFilter.Blur.NORMAL) })
        }
        when {
            variant == "railway" && kind == "second" -> {
                c.drawRect(cx - width / 2, cy - len * 0.72f, cx + width / 2, cy + 10 * s, Gfx.fill(col))
                c.drawCircle(cx, cy - len * 0.72f, 4.2f * s, Gfx.fill(col))
            }
            variant == "luxury" || variant == "roman" -> {
                val p = Path().apply { moveTo(cx, cy - len); lineTo(cx + width, cy - len * 0.25f); lineTo(cx, cy + 4 * s); lineTo(cx - width, cy - len * 0.25f); close() }
                c.drawPath(p, Gfx.fill(col))
            }
            variant == "neon" -> {
                c.drawLine(cx, cy, cx, cy - len, Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = width * 2.2f; color = acc; strokeCap = Paint.Cap.ROUND; maskFilter = BlurMaskFilter(3 * s, BlurMaskFilter.Blur.NORMAL) })
                c.drawLine(cx, cy, cx, cy - len, Gfx.stroke(col, width))
            }
            else -> c.drawRoundRect(RectF(cx - width / 2, cy - len, cx + width / 2, cy + (if (kind == "second") 8f else 4f) * s), width / 2, width / 2, Gfx.fill(col))
        }
        if (kind == "minute" || kind == "second") c.drawCircle(cx, cy, (if (kind == "second") 1.8f else 3f) * s, Gfx.fill(if (kind == "second") col else acc))
        return b
    }
}
