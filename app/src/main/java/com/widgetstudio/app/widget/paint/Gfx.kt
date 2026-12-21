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
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import com.widgetstudio.app.catalog.DesignStyle
import com.widgetstudio.app.data.WeatherCodes
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Tüm widget çizimleri için ortak yardımcılar. Ölçüler piksel; `u` = 1dp karşılığı. */
object Gfx {
    fun color(hex: String?, fallback: Int = Color.WHITE): Int =
        runCatching { if (hex.isNullOrBlank()) fallback else Color.parseColor(hex) }.getOrDefault(fallback)

    fun alpha(c: Int, a: Float): Int = Color.argb((Color.alpha(c) * a).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
    fun withAlpha(c: Int, a: Int): Int = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
    fun mix(a: Int, b: Int, t: Float): Int = Color.argb(
        (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t).toInt(),
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
    fun lighten(c: Int, t: Float) = mix(c, Color.WHITE, t)
    fun darken(c: Int, t: Float) = mix(c, Color.BLACK, t)

    fun typeface(font: String): Typeface = when (font) {
        "light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        "thin" -> Typeface.create("sans-serif-thin", Typeface.NORMAL)
        "condensed" -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
        "black" -> Typeface.create("sans-serif-black", Typeface.NORMAL)
        "mono" -> Typeface.MONOSPACE
        "serif" -> Typeface.SERIF
        "bold" -> Typeface.create("sans-serif", Typeface.BOLD)
        else -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun bitmap(w: Int, h: Int): Bitmap = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)

    fun text(size: Float, color: Int, font: String = "sans", align: Paint.Align = Paint.Align.LEFT): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = typeface(font); textAlign = align }

    fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    /** Metni verilen genişliğe sığdırır (gerekirse kısaltır). */
    fun drawFit(c: Canvas, s: String, x: Float, y: Float, maxW: Float, p: TextPaint) {
        val t = TextUtils.ellipsize(s, p, maxW, TextUtils.TruncateAt.END).toString()
        c.drawText(t, x, y, p)
    }

    /** Metni yatay ortalanmış, dikeyde ortası verilen noktada çizer. */
    fun drawCentered(c: Canvas, s: String, cx: Float, cy: Float, p: TextPaint) {
        val a = p.textAlign
        p.textAlign = Paint.Align.CENTER
        val fm = p.fontMetrics
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2, p)
        p.textAlign = a
    }

    fun glow(c: Canvas, draw: (Paint) -> Unit, color: Int, radius: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; maskFilter = BlurMaskFilter(radius.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL) }
        draw(p)
    }

    fun chamfer(r: RectF, cut: Float) = Path().apply {
        moveTo(r.left + cut, r.top); lineTo(r.right, r.top); lineTo(r.right, r.bottom - cut)
        lineTo(r.right - cut, r.bottom); lineTo(r.left, r.bottom); lineTo(r.left, r.top + cut); close()
    }

    /**
     * Widget yüzeyi (arka plan). Yüzey türleri gerçek görsel yapı farkları üretir,
     * yalnızca renk değişimi değildir.
     */
    fun surface(c: Canvas, w: Float, h: Float, s: DesignStyle, u: Float, opacity: Float = s.opacity, accentOverride: Int? = null) {
        val r = RectF(0f, 0f, w, h)
        val rad = s.radius * u
        val bg = alpha(color(s.bg), opacity)
        val bg2 = alpha(color(s.bg2 ?: s.bg), opacity)
        val acc = accentOverride ?: color(s.accent)
        when (s.surface) {
            "none" -> Unit
            "gradient" -> c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, w, h, bg, bg2, Shader.TileMode.CLAMP)
            })
            "vgradient" -> c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h, bg, bg2, Shader.TileMode.CLAMP)
            })
            "glass" -> {
                c.drawRoundRect(r, rad, rad, fill(alpha(Color.argb(255, 30, 34, 44), 0.55f * opacity)))
                c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, w * 0.6f, h, Color.argb((60 * opacity).toInt(), 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
                })
                c.drawRoundRect(RectF(u * 0.75f, u * 0.75f, w - u * 0.75f, h - u * 0.75f), rad, rad, stroke(Color.argb(70, 255, 255, 255), u * 1.2f))
            }
            "outline" -> c.drawRoundRect(RectF(u, u, w - u, h - u), rad, rad, stroke(alpha(acc, 0.9f), u * 1.5f))
            "neon" -> {
                c.drawRoundRect(r, rad, rad, fill(bg))
                val inset = RectF(u * 5, u * 5, w - u * 5, h - u * 5)
                glow(c, { p -> p.style = Paint.Style.STROKE; p.strokeWidth = u * 4; c.drawRoundRect(inset, rad * 0.8f, rad * 0.8f, p) }, alpha(acc, 0.9f), u * 7)
                c.drawRoundRect(inset, rad * 0.8f, rad * 0.8f, stroke(lighten(acc, 0.5f), u * 1.4f))
            }
            "led" -> {
                c.drawRoundRect(r, rad, rad, fill(bg))
                val dot = fill(alpha(acc, 0.07f))
                val step = u * 5
                var y = step
                while (y < h) { var x = step; while (x < w) { c.drawCircle(x, y, u * 0.9f, dot); x += step }; y += step }
            }
            "matrix" -> {
                c.drawRoundRect(r, rad, rad, fill(bg))
                val p = text(u * 9, alpha(acc, 0.16f), "mono")
                val rnd = java.util.Random(s.variant.hashCode().toLong() + 7)
                val chars = "01ｱｲｳｴｵｶｷｸｹｺ0123456789"
                var x = u * 4
                while (x < w) {
                    var y = rnd.nextFloat() * h * 0.5f
                    while (y < h) { c.drawText(chars[rnd.nextInt(chars.length)].toString(), x, y, p); y += u * 10 }
                    x += u * 11
                }
                c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 0f, h, Color.TRANSPARENT, alpha(Color.BLACK, 0.6f), Shader.TileMode.CLAMP)
                })
            }
            "cyber" -> {
                val path = chamfer(r, u * 16)
                c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, w, h, bg, bg2, Shader.TileMode.CLAMP) })
                c.drawPath(chamfer(RectF(u, u, w - u, h - u), u * 15), stroke(alpha(acc, 0.85f), u * 1.5f))
                val acc2 = color(s.border ?: "#FF2E88")
                c.drawRect(u * 18, h - u * 4, w * 0.45f, h - u * 2, fill(acc2))
                c.drawRect(w - u * 40, u * 3, w - u * 6, u * 5, fill(acc))
                val small = text(u * 7, alpha(acc, 0.7f), "mono")
                c.drawText("SYS//WS-01", w - u * 60, h - u * 6, small)
            }
            "paper" -> {
                c.drawRoundRect(RectF(u * 2, u * 4, w - u, h), rad, rad, fill(Color.argb(70, 0, 0, 0)))
                c.drawRoundRect(RectF(0f, 0f, w - u * 2, h - u * 3), rad, rad, fill(bg))
                val line = fill(alpha(Color.BLACK, 0.05f))
                var y = u * 18; while (y < h - u * 6) { c.drawRect(u * 8, y, w - u * 10, y + u * 0.6f, line); y += u * 14 }
            }
            "metal" -> {
                c.drawRoundRect(r, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(bg, lighten(bg, 0.25f), bg2, darken(bg2, 0.2f)), floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
                })
                val rnd = java.util.Random(11)
                val hp = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until (h / u).toInt()) {
                    hp.color = if (rnd.nextBoolean()) Color.argb(14, 255, 255, 255) else Color.argb(14, 0, 0, 0)
                    c.drawRect(rad * 0.3f, i * u, w - rad * 0.3f, i * u + u * 0.5f, hp)
                }
                c.drawRoundRect(RectF(u, u, w - u, h - u), rad, rad, stroke(Color.argb(90, 255, 255, 255), u))
            }
            "bevel3d" -> {
                c.drawRoundRect(RectF(u * 3, u * 6, w, h), rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(150, 0, 0, 0); maskFilter = BlurMaskFilter(u * 4, BlurMaskFilter.Blur.NORMAL)
                })
                val face = RectF(0f, 0f, w - u * 3, h - u * 6)
                c.drawRoundRect(face, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 0f, face.bottom, lighten(bg, 0.18f), darken(bg2, 0.25f), Shader.TileMode.CLAMP)
                })
                c.drawRoundRect(RectF(u * 2, u * 2, face.right - u * 2, face.bottom * 0.5f), rad * 0.8f, rad * 0.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, 0f, face.bottom * 0.5f, Color.argb(55, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
                })
            }
            "aurora" -> {
                c.drawRoundRect(r, rad, rad, fill(bg))
                c.save()
                c.clipPath(Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) })
                c.drawCircle(w * 0.2f, h * 0.2f, min(w, h) * 0.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(w * 0.2f, h * 0.2f, min(w, h) * 0.9f, alpha(acc, 0.55f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
                c.drawCircle(w * 0.9f, h * 0.95f, min(w, h), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(w * 0.9f, h * 0.95f, min(w, h), alpha(color(s.bg2 ?: "#8B5CF6"), 0.6f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                })
                c.restore()
            }
            "terminal" -> {
                c.drawRoundRect(r, rad, rad, fill(bg))
                c.drawRoundRect(RectF(0f, 0f, w, u * 16), rad, rad, fill(lighten(bg, 0.08f)))
                c.drawRect(0f, u * 8, w, u * 16, fill(lighten(bg, 0.08f)))
                listOf("#FF5F56", "#FFBD2E", "#27C93F").forEachIndexed { i, col -> c.drawCircle(u * (10 + i * 10), u * 8, u * 3, fill(color(col))) }
            }
            else -> c.drawRoundRect(r, rad, rad, fill(bg)) // solid
        }
        if (s.border != null && s.surface !in setOf("cyber", "outline", "neon")) {
            c.drawRoundRect(RectF(u * 0.6f, u * 0.6f, w - u * 0.6f, h - u * 0.6f), rad, rad, stroke(alpha(color(s.border), opacity), u))
        }
    }

    // ---------------- Hava durumu ikonları ----------------

    /**
     * Hava ikonu. style: "htc" (parlak, hacimli, HTC Sense esintili), "flat", "line" (çizgisel), "neon".
     */
    fun weatherIcon(c: Canvas, code: Int, isDay: Boolean, cx: Float, cy: Float, size: Float, style: String = "htc", tint: Int = Color.WHITE) {
        if (style == "htc") { HtcIcons.draw(c, code, isDay, cx, cy, size * 0.95f); return }
        val icon = WeatherCodes.icon(code)
        val s = size / 100f
        val sunCol = if (style == "line" || style == "neon") tint else Color.rgb(255, 196, 58)
        val cloudCol = if (style == "line" || style == "neon") tint else Color.rgb(236, 238, 242)
        val drop = if (style == "line" || style == "neon") tint else Color.rgb(90, 170, 255)

        fun moonPath(x: Float, y: Float, r: Float) = Path().apply {
            addCircle(x, y, r * 0.75f, Path.Direction.CW)
            op(Path().apply { addCircle(x + r * 0.38f, y - r * 0.28f, r * 0.62f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        }
        fun moon(x: Float, y: Float, r: Float) {
            val path = moonPath(x, y, r)
            if (style == "line" || style == "neon") c.drawPath(path, stroke(tint, 5 * s))
            else c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(x - r, y - r, x + r, y + r, Color.rgb(250, 246, 220), Color.rgb(190, 196, 220), Shader.TileMode.CLAMP)
            })
        }

        fun sun(x: Float, y: Float, r: Float) {
            if (!isDay) { moon(x, y, r); return }
            if (style == "line" || style == "neon") {
                val p = stroke(sunCol, 5 * s)
                c.drawCircle(x, y, r * 0.62f, p)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    c.drawLine(x + cos(a).toFloat() * r * 0.85f, y + sin(a).toFloat() * r * 0.85f, x + cos(a).toFloat() * r * 1.15f, y + sin(a).toFloat() * r * 1.15f, p)
                }
                return
            }
            if (style == "htc") c.drawCircle(x, y, r * 1.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(x, y, r * 1.25f, Color.argb(120, 255, 200, 60), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            c.drawCircle(x, y, r * 0.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = if (style == "htc") RadialGradient(x - r * 0.25f, y - r * 0.3f, r, Color.rgb(255, 236, 140), Color.rgb(255, 150, 20), Shader.TileMode.CLAMP) else null
                color = sunCol
            })
        }

        fun cloud(x: Float, y: Float, w: Float, col: Int, dark: Boolean = false) {
            val h = w * 0.55f
            val path = Path().apply {
                addRoundRect(RectF(x - w / 2, y - h * 0.05f, x + w / 2, y + h * 0.5f), h * 0.3f, h * 0.3f, Path.Direction.CW)
                addCircle(x - w * 0.18f, y, w * 0.22f, Path.Direction.CW)
                addCircle(x + w * 0.1f, y - h * 0.2f, w * 0.3f, Path.Direction.CW)
            }
            when (style) {
                "line", "neon" -> {
                    val outline = Path(path)
                    outline.op(path, Path.Op.UNION)
                    c.drawPath(outline, stroke(col, 5 * s))
                }
                "htc" -> {
                    c.drawPath(Path(path).apply { offset(0f, 4 * s) }, fill(Color.argb(60, 0, 0, 0)))
                    val top = if (dark) Color.rgb(150, 156, 168) else Color.WHITE
                    val bot = if (dark) Color.rgb(90, 96, 108) else Color.rgb(190, 198, 212)
                    c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, y - h * 0.5f, 0f, y + h * 0.5f, top, bot, Shader.TileMode.CLAMP) })
                }
                else -> c.drawPath(path, fill(if (dark) darken(col, 0.35f) else col))
            }
        }

        fun drops(x: Float, y: Float, n: Int, snow: Boolean) {
            for (i in 0 until n) {
                val dx = x + (i - (n - 1) / 2f) * 16 * s
                val dy = y + (i % 2) * 8 * s
                if (snow) {
                    val p = stroke(if (style == "line" || style == "neon") tint else Color.WHITE, 3.5f * s)
                    for (k in 0 until 3) {
                        val a = Math.toRadians(k * 60.0)
                        c.drawLine(dx - cos(a).toFloat() * 6 * s, dy - sin(a).toFloat() * 6 * s, dx + cos(a).toFloat() * 6 * s, dy + sin(a).toFloat() * 6 * s, p)
                    }
                } else c.drawLine(dx, dy, dx - 4 * s, dy + 12 * s, stroke(drop, 5 * s))
            }
        }

        when (icon) {
            WeatherCodes.Icon.CLEAR -> sun(cx, cy, 34 * s)
            WeatherCodes.Icon.PARTLY -> { sun(cx - 14 * s, cy - 14 * s, 26 * s); cloud(cx + 8 * s, cy + 8 * s, 66 * s, cloudCol) }
            WeatherCodes.Icon.CLOUDY -> { cloud(cx - 12 * s, cy - 10 * s, 52 * s, cloudCol, dark = true); cloud(cx + 6 * s, cy + 6 * s, 70 * s, cloudCol) }
            WeatherCodes.Icon.FOG -> {
                cloud(cx, cy - 10 * s, 64 * s, cloudCol, dark = true)
                val p = stroke(if (style == "line" || style == "neon") tint else Color.rgb(200, 205, 215), 5 * s)
                for (i in 0 until 3) c.drawLine(cx - 30 * s + i * 6 * s, cy + (18 + i * 10) * s, cx + 30 * s - i * 4 * s, cy + (18 + i * 10) * s, p)
            }
            WeatherCodes.Icon.DRIZZLE -> { cloud(cx, cy - 12 * s, 68 * s, cloudCol); drops(cx, cy + 20 * s, 2, false) }
            WeatherCodes.Icon.RAIN -> { cloud(cx, cy - 12 * s, 70 * s, cloudCol, dark = true); drops(cx, cy + 20 * s, 3, false) }
            WeatherCodes.Icon.SNOW -> { cloud(cx, cy - 12 * s, 68 * s, cloudCol); drops(cx, cy + 22 * s, 3, true) }
            WeatherCodes.Icon.STORM -> {
                cloud(cx, cy - 14 * s, 72 * s, cloudCol, dark = true)
                val bolt = Path().apply {
                    moveTo(cx + 2 * s, cy + 2 * s); lineTo(cx - 12 * s, cy + 24 * s); lineTo(cx - 1 * s, cy + 24 * s)
                    lineTo(cx - 8 * s, cy + 42 * s); lineTo(cx + 14 * s, cy + 16 * s); lineTo(cx + 3 * s, cy + 16 * s); close()
                }
                if (style == "line" || style == "neon") c.drawPath(bolt, stroke(tint, 4 * s)) else c.drawPath(bolt, fill(Color.rgb(255, 210, 60)))
            }
        }
    }

    fun weatherIconBitmap(code: Int, isDay: Boolean, px: Int, style: String = "htc", tint: Int = Color.WHITE): Bitmap {
        val b = bitmap(px, px)
        weatherIcon(Canvas(b), code, isDay, px / 2f, px / 2f, px * 0.92f, style, tint)
        return b
    }

    // ---------------- Göstergeler ----------------

    fun ring(c: Canvas, cx: Float, cy: Float, r: Float, width: Float, pct: Float, track: Int, col: Int, col2: Int? = null, start: Float = -90f, sweepMax: Float = 360f) {
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(oval, start, sweepMax, false, stroke(track, width))
        val p = stroke(col, width)
        if (col2 != null) p.shader = android.graphics.SweepGradient(cx, cy, intArrayOf(col, col2, col), null).also {
            val m = android.graphics.Matrix(); m.setRotate(start, cx, cy); it.setLocalMatrix(m)
        }
        c.drawArc(oval, start, sweepMax * pct.coerceIn(0f, 1f), false, p)
    }

    fun bar(c: Canvas, r: RectF, pct: Float, track: Int, col: Int, radius: Float) {
        c.drawRoundRect(r, radius, radius, fill(track))
        val f = RectF(r.left, r.top, r.left + r.width() * pct.coerceIn(0f, 1f), r.bottom)
        if (f.width() > 0) c.drawRoundRect(f, radius, radius, fill(col))
    }

    /** Pil gövdesi (yatay). */
    fun batteryShape(c: Canvas, r: RectF, pct: Float, body: Int, fillCol: Int, u: Float, charging: Boolean) {
        val cap = RectF(r.right, r.centerY() - r.height() * 0.2f, r.right + u * 3, r.centerY() + r.height() * 0.2f)
        c.drawRoundRect(cap, u, u, fill(body))
        c.drawRoundRect(r, u * 4, u * 4, stroke(body, u * 2))
        val inner = RectF(r.left + u * 3, r.top + u * 3, r.left + u * 3 + (r.width() - u * 6) * pct.coerceIn(0f, 1f), r.bottom - u * 3)
        if (inner.width() > 0) c.drawRoundRect(inner, u * 2, u * 2, fill(fillCol))
        if (charging) bolt(c, r.centerX(), r.centerY(), r.height() * 0.7f, Color.WHITE, Color.argb(160, 0, 0, 0))
    }

    fun bolt(c: Canvas, cx: Float, cy: Float, h: Float, col: Int, outline: Int? = null) {
        val s = h / 40f
        val p = Path().apply {
            moveTo(cx + 3 * s, cy - 20 * s); lineTo(cx - 9 * s, cy + 3 * s); lineTo(cx - 1 * s, cy + 3 * s)
            lineTo(cx - 4 * s, cy + 20 * s); lineTo(cx + 9 * s, cy - 4 * s); lineTo(cx + 1 * s, cy - 4 * s); close()
        }
        if (outline != null) c.drawPath(p, stroke(outline, 3 * s))
        c.drawPath(p, fill(col))
    }

    fun roundedBitmap(src: Bitmap, w: Int, h: Int, radius: Float): Bitmap {
        val out = bitmap(w, h)
        val c = Canvas(out)
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val sw = src.width * scale
        val sh = src.height * scale
        val dst = RectF((w - sw) / 2, (h - sh) / 2, (w + sw) / 2, (h + sh) / 2)
        c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, Path.Direction.CW) })
        c.drawBitmap(src, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** Görseli hedef dikdörtgene "center crop" olarak çizer. */
    fun drawCover(c: Canvas, src: Bitmap, dst: RectF, radius: Float = 0f) {
        c.save()
        if (radius > 0) c.clipPath(Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) }) else c.clipRect(dst)
        val scale = maxOf(dst.width() / src.width, dst.height() / src.height)
        val sw = src.width * scale
        val sh = src.height * scale
        c.drawBitmap(src, null, RectF(dst.centerX() - sw / 2, dst.centerY() - sh / 2, dst.centerX() + sw / 2, dst.centerY() + sh / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        c.restore()
    }
}
