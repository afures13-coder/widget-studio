package com.widgetstudio.app.widget.paint

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.widgetstudio.app.data.WeatherCodes
import kotlin.math.cos
import kotlin.math.sin

/**
 * HTC Sense hava durumu ikonlarının fotogerçekçi yeniden yorumu:
 * parlak hacimli güneş, kraterli ay, yumuşak 3B bulutlar, kar taneleri, yağmur damlaları, şimşek.
 * Tamamen kodla çizilir (telifli görsel kullanılmaz).
 */
object HtcIcons {
    private fun soft(c: Int, blur: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; maskFilter = BlurMaskFilter(blur.coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL) }

    fun sun(c: Canvas, cx: Float, cy: Float, r: Float) {
        // dış ışıma
        c.drawCircle(cx, cy, r * 1.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r * 1.55f, intArrayOf(Color.argb(170, 255, 214, 90), Color.argb(70, 255, 190, 60), Color.TRANSPARENT), floatArrayOf(0.45f, 0.7f, 1f), Shader.TileMode.CLAMP)
        })
        // ışın çizgileri (çok hafif)
        val ray = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 230, 150); strokeWidth = r * 0.05f; strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0 + 15)
            c.drawLine(cx + cos(a).toFloat() * r * 1.05f, cy + sin(a).toFloat() * r * 1.05f, cx + cos(a).toFloat() * r * 1.45f, cy + sin(a).toFloat() * r * 1.45f, ray)
        }
        // gövde
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.45f, intArrayOf(Color.rgb(255, 250, 200), Color.rgb(255, 214, 60), Color.rgb(250, 160, 10), Color.rgb(225, 120, 0)), floatArrayOf(0f, 0.4f, 0.8f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * 0.04f; color = Color.argb(120, 255, 245, 200) })
        // parlak yansıma
        c.drawOval(RectF(cx - r * 0.62f, cy - r * 0.78f, cx + r * 0.25f, cy - r * 0.2f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, cy - r * 0.78f, 0f, cy - r * 0.2f, Color.argb(170, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        })
    }

    fun moon(c: Canvas, cx: Float, cy: Float, r: Float) {
        c.drawCircle(cx, cy, r * 1.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r * 1.25f, Color.argb(90, 220, 225, 240), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        })
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx - r * 0.35f, cy - r * 0.35f, r * 1.6f, intArrayOf(Color.rgb(236, 236, 230), Color.rgb(170, 170, 168), Color.rgb(70, 70, 74)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        // krater ve "deniz" lekeleri
        val rnd = java.util.Random(42)
        c.save()
        c.clipPath(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })
        for (i in 0 until 9) {
            val a = rnd.nextFloat() * 6.28f; val d = rnd.nextFloat() * r * 0.8f
            val x = cx + cos(a) * d; val y = cy + sin(a) * d
            val cr = r * (0.08f + rnd.nextFloat() * 0.2f)
            c.drawCircle(x, y, cr, soft(Color.argb(70, 60, 60, 66), cr * 0.35f))
            c.drawCircle(x - cr * 0.15f, y - cr * 0.15f, cr * 0.75f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = cr * 0.12f; color = Color.argb(50, 255, 255, 255) })
        }
        // gölge tarafı
        c.drawCircle(cx + r * 0.55f, cy + r * 0.45f, r * 1.05f, soft(Color.argb(80, 10, 10, 20), r * 0.3f))
        c.restore()
    }

    private fun cloudPath(cx: Float, cy: Float, w: Float): Path {
        val h = w * 0.5f
        return Path().apply {
            addRoundRect(RectF(cx - w * 0.48f, cy - h * 0.05f, cx + w * 0.48f, cy + h * 0.45f), h * 0.28f, h * 0.28f, Path.Direction.CW)
            addCircle(cx - w * 0.26f, cy + h * 0.02f, w * 0.2f, Path.Direction.CW)
            addCircle(cx - w * 0.02f, cy - h * 0.22f, w * 0.27f, Path.Direction.CW)
            addCircle(cx + w * 0.24f, cy - h * 0.02f, w * 0.21f, Path.Direction.CW)
        }
    }

    /** Hacimli bulut: gölge + degrade + üst parlaklıklar. */
    fun cloud(c: Canvas, cx: Float, cy: Float, w: Float, dark: Boolean = false, alpha: Int = 255) {
        val p = cloudPath(cx, cy, w)
        c.save(); c.translate(w * 0.02f, w * 0.06f)
        c.drawPath(p, soft(Color.argb((70 * alpha / 255), 0, 0, 0), w * 0.05f))
        c.restore()
        val top = if (dark) Color.rgb(176, 182, 194) else Color.WHITE
        val mid = if (dark) Color.rgb(128, 134, 148) else Color.rgb(232, 236, 242)
        val bot = if (dark) Color.rgb(86, 92, 106) else Color.rgb(178, 188, 204)
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, cy - w * 0.4f, 0f, cy + w * 0.25f, intArrayOf(Gfx.withAlpha(top, alpha), Gfx.withAlpha(mid, alpha), Gfx.withAlpha(bot, alpha)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        })
        // tepe parlaklıkları
        c.save(); c.clipPath(p)
        for ((dx, dy, rr) in listOf(Triple(-0.26f, -0.04f, 0.15f), Triple(-0.02f, -0.26f, 0.2f), Triple(0.24f, -0.06f, 0.15f))) {
            val x = cx + w * dx; val y = cy + w * dy
            c.drawCircle(x, y, w * rr, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(x - w * 0.04f, y - w * 0.05f, w * rr, Color.argb((if (dark) 70 else 150) * alpha / 255, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        }
        c.drawRect(cx - w, cy + w * 0.12f, cx + w, cy + w, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, cy + w * 0.12f, 0f, cy + w * 0.25f, Color.TRANSPARENT, Color.argb(60 * alpha / 255, 40, 50, 70), Shader.TileMode.CLAMP)
        })
        c.restore()
    }

    fun flake(c: Canvas, x: Float, y: Float, r: Float) {
        c.drawCircle(x, y, r * 1.2f, soft(Color.argb(90, 255, 255, 255), r * 0.6f))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = r * 0.16f; strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 6) {
            val a = Math.toRadians(i * 60.0)
            val ex = x + cos(a).toFloat() * r; val ey = y + sin(a).toFloat() * r
            c.drawLine(x, y, ex, ey, p)
            for (s in listOf(-1, 1)) {
                val b = a + s * Math.toRadians(45.0)
                val mx = x + cos(a).toFloat() * r * 0.55f; val my = y + sin(a).toFloat() * r * 0.55f
                c.drawLine(mx, my, mx + cos(b).toFloat() * r * 0.3f, my + sin(b).toFloat() * r * 0.3f, p)
            }
        }
    }

    fun drop(c: Canvas, x: Float, y: Float, h: Float) {
        val p = Path().apply {
            moveTo(x, y - h * 0.5f)
            cubicTo(x + h * 0.32f, y, x + h * 0.3f, y + h * 0.45f, x, y + h * 0.45f)
            cubicTo(x - h * 0.3f, y + h * 0.45f, x - h * 0.32f, y, x, y - h * 0.5f)
        }
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x - h * 0.3f, y - h * 0.3f, x + h * 0.3f, y + h * 0.4f, Color.rgb(170, 215, 255), Color.rgb(30, 110, 230), Shader.TileMode.CLAMP)
        })
        c.drawCircle(x - h * 0.09f, y + h * 0.1f, h * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255) })
    }

    fun bolt(c: Canvas, x: Float, y: Float, h: Float) {
        val s = h / 40f
        val p = Path().apply {
            moveTo(x + 4 * s, y - 20 * s); lineTo(x - 9 * s, y + 3 * s); lineTo(x - 1 * s, y + 3 * s)
            lineTo(x - 5 * s, y + 20 * s); lineTo(x + 10 * s, y - 5 * s); lineTo(x + 2 * s, y - 5 * s); close()
        }
        c.drawPath(p, soft(Color.argb(200, 255, 220, 60), 4 * s))
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, y - 20 * s, 0f, y + 20 * s, Color.rgb(255, 250, 190), Color.rgb(255, 190, 20), Shader.TileMode.CLAMP) })
    }

    /** Hava koduna göre tam ikon. size ≈ ikonun genişliği. */
    fun draw(c: Canvas, code: Int, isDay: Boolean, cx: Float, cy: Float, size: Float) {
        val s = size
        when (WeatherCodes.icon(code)) {
            WeatherCodes.Icon.CLEAR -> if (isDay) sun(c, cx, cy, s * 0.32f) else moon(c, cx, cy, s * 0.34f)
            WeatherCodes.Icon.PARTLY -> {
                if (isDay) sun(c, cx - s * 0.12f, cy - s * 0.1f, s * 0.26f) else moon(c, cx - s * 0.1f, cy - s * 0.1f, s * 0.3f)
                cloud(c, cx + s * 0.1f, cy + s * 0.12f, s * 0.68f)
            }
            WeatherCodes.Icon.CLOUDY -> {
                cloud(c, cx - s * 0.14f, cy - s * 0.08f, s * 0.56f, dark = true)
                cloud(c, cx + s * 0.08f, cy + s * 0.1f, s * 0.72f)
            }
            WeatherCodes.Icon.FOG -> {
                cloud(c, cx, cy - s * 0.08f, s * 0.7f, alpha = 200)
                for (i in 0 until 3) c.drawRoundRect(RectF(cx - s * 0.4f + i * s * 0.05f, cy + s * (0.16f + i * 0.1f), cx + s * 0.4f - i * s * 0.04f, cy + s * (0.2f + i * 0.1f)), s * 0.02f, s * 0.02f, soft(Color.argb(200, 230, 232, 238), s * 0.012f))
            }
            WeatherCodes.Icon.DRIZZLE, WeatherCodes.Icon.RAIN -> {
                val heavy = WeatherCodes.icon(code) == WeatherCodes.Icon.RAIN
                for (i in 0 until (if (heavy) 4 else 2)) drop(c, cx - s * 0.2f + i * s * (if (heavy) 0.13f else 0.3f), cy + s * (0.28f + (i % 2) * 0.08f), s * 0.14f)
                cloud(c, cx, cy - s * 0.06f, s * 0.78f, dark = heavy)
            }
            WeatherCodes.Icon.SNOW -> {
                cloud(c, cx, cy - s * 0.08f, s * 0.78f)
                flake(c, cx - s * 0.2f, cy + s * 0.26f, s * 0.07f)
                flake(c, cx + s * 0.02f, cy + s * 0.34f, s * 0.1f)
                flake(c, cx + s * 0.24f, cy + s * 0.24f, s * 0.065f)
                flake(c, cx - s * 0.05f, cy + s * 0.16f, s * 0.05f)
            }
            WeatherCodes.Icon.STORM -> {
                bolt(c, cx + s * 0.02f, cy + s * 0.28f, s * 0.38f)
                cloud(c, cx, cy - s * 0.08f, s * 0.8f, dark = true)
            }
        }
    }
}
