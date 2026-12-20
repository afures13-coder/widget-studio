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

/**
 * HTC Sense "Flip Clock" kartlarının yeniden yorumu.
 * Her kart iki katmandan oluşur:
 *  - arka plan (kart gövdesi, üst/alt yarı tonları, yaprak yığını, parlama)
 *  - menteşe katmanı (rakamın ÜZERİNDEN geçen ayırma çizgisi + yan menteşe pimleri)
 * Rakamlar arada gerçek bir TextClock'tur; böylece ana ekranda saat sistem tarafından,
 * pil harcamadan, dakikasında güncellenir.
 */
object FlipCards {
    data class CardStyle(
        val top: Int, val bottom: Int, val digit: Int, val split: Int,
        val edge: Int?, val gloss: Int, val hinge: Int, val stack: Int,
        val glow: Int? = null, val shadow: Boolean = true, val radiusDp: Float = 7f, val hinges: Boolean = true,
    )

    fun style(name: String, accent: Int): CardStyle = when (name) {
        "black" -> CardStyle(Color.rgb(24, 24, 26), Color.rgb(8, 8, 9), Color.WHITE, Color.BLACK, Color.rgb(48, 48, 52), Color.argb(26, 255, 255, 255), Color.rgb(70, 72, 78), Color.rgb(16, 16, 18))
        "white" -> CardStyle(Color.rgb(250, 250, 250), Color.rgb(222, 224, 228), Color.rgb(28, 30, 34), Color.rgb(150, 152, 158), Color.rgb(200, 202, 208), Color.argb(90, 255, 255, 255), Color.rgb(170, 172, 178), Color.rgb(196, 198, 204))
        "transparent" -> CardStyle(Color.argb(110, 30, 32, 36), Color.argb(140, 10, 10, 12), Color.WHITE, Color.argb(160, 0, 0, 0), Color.argb(60, 255, 255, 255), Color.argb(20, 255, 255, 255), Color.argb(140, 120, 120, 125), Color.argb(80, 0, 0, 0), shadow = false)
        "minimal" -> CardStyle(Color.rgb(30, 31, 35), Color.rgb(30, 31, 35), Color.WHITE, Color.argb(200, 0, 0, 0), null, Color.TRANSPARENT, Color.TRANSPARENT, Color.TRANSPARENT, shadow = false, radiusDp = 12f, hinges = false)
        "3d" -> CardStyle(Color.rgb(70, 72, 78), Color.rgb(18, 19, 22), Color.WHITE, Color.BLACK, Color.rgb(100, 102, 110), Color.argb(70, 255, 255, 255), Color.rgb(170, 172, 180), Color.rgb(10, 10, 12), radiusDp = 8f)
        "retro" -> CardStyle(Color.rgb(64, 44, 30), Color.rgb(40, 26, 17), Color.rgb(255, 224, 170), Color.rgb(20, 12, 8), Color.rgb(96, 70, 48), Color.argb(34, 255, 220, 170), Color.rgb(196, 160, 100), Color.rgb(30, 20, 12), radiusDp = 5f)
        "neon" -> CardStyle(Color.rgb(8, 8, 14), Color.rgb(4, 4, 8), Gfx.lighten(accent, 0.35f), Color.BLACK, accent, Color.argb(16, 255, 255, 255), accent, Color.rgb(4, 4, 8), glow = accent)
        "midnight" -> CardStyle(Color.rgb(24, 34, 64), Color.rgb(10, 16, 36), Color.rgb(220, 230, 255), Color.rgb(4, 6, 16), Color.rgb(44, 60, 104), Color.argb(40, 160, 190, 255), Color.rgb(110, 130, 190), Color.rgb(6, 10, 24))
        "silver" -> CardStyle(Color.rgb(214, 218, 224), Color.rgb(150, 156, 166), Color.rgb(24, 26, 30), Color.rgb(90, 94, 102), Color.rgb(240, 242, 246), Color.argb(120, 255, 255, 255), Color.rgb(110, 114, 122), Color.rgb(120, 124, 132))
        "premium" -> CardStyle(Color.rgb(36, 36, 40), Color.rgb(14, 14, 16), Color.rgb(255, 236, 200), Color.BLACK, Color.rgb(160, 130, 70), Color.argb(40, 255, 240, 210), Color.rgb(200, 170, 100), Color.rgb(12, 12, 14))
        else -> CardStyle( // classic: HTC Sense 2/3 dönemi koyu antrasit kartlar
            Color.rgb(58, 60, 64), Color.rgb(30, 31, 34), Color.WHITE, Color.rgb(6, 6, 8), Color.rgb(76, 78, 84),
            Color.argb(46, 255, 255, 255), Color.rgb(140, 142, 148), Color.rgb(20, 20, 22))
    }

    /** Kart gövdesi bitmap'i. */
    fun background(w: Int, h: Int, s: CardStyle, u: Float): Bitmap {
        val b = Gfx.bitmap(w, h)
        val c = Canvas(b)
        val r = s.radiusDp * u
        val stackH = if (s.shadow) u * 3 else 0f
        val card = RectF(u * 1.5f, u * 1f, w - u * 1.5f, h - stackH - u)
        // yaprak yığını (alttaki kartların kenarları)
        if (s.shadow) {
            c.drawRoundRect(RectF(card.left + u * 2, card.top + u * 4, card.right - u * 2, h.toFloat() - u * 0.5f), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 0, 0, 0); maskFilter = BlurMaskFilter(u * 2.5f, BlurMaskFilter.Blur.NORMAL)
            })
            for (i in 2 downTo 1) {
                c.drawRoundRect(RectF(card.left + u * i, card.top + u * i, card.right - u * i, card.bottom + u * i * 1.2f), r, r, Gfx.fill(Gfx.darken(s.stack, 0.1f * i)))
            }
        }
        val mid = card.centerY()
        // üst yarı
        c.save(); c.clipRect(card.left, card.top, card.right, mid)
        c.drawRoundRect(card, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, card.top, 0f, mid, Gfx.lighten(s.top, 0.06f), s.top, Shader.TileMode.CLAMP)
        })
        c.restore()
        // alt yarı
        c.save(); c.clipRect(card.left, mid, card.right, card.bottom)
        c.drawRoundRect(card, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, mid, 0f, card.bottom, s.bottom, Gfx.darken(s.bottom, 0.15f), Shader.TileMode.CLAMP)
        })
        c.restore()
        // üst yarıda parlama
        if (Color.alpha(s.gloss) > 0) {
            c.save(); c.clipRect(card.left, card.top, card.right, mid)
            c.drawRoundRect(RectF(card.left, card.top, card.right, mid + r), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, card.top, 0f, mid, s.gloss, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
            c.restore()
        }
        s.edge?.let { c.drawRoundRect(card, r, r, Gfx.stroke(it, u * (if (s.glow != null) 1.4f else 0.8f))) }
        s.glow?.let { g ->
            c.drawRoundRect(card, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = u * 3; color = Gfx.withAlpha(g, 150); maskFilter = BlurMaskFilter(u * 5, BlurMaskFilter.Blur.NORMAL)
            })
        }
        return b
    }

    /** Rakamın üstüne gelen ayırma çizgisi + menteşeler. */
    fun hinge(w: Int, h: Int, s: CardStyle, u: Float): Bitmap {
        val b = Gfx.bitmap(w, h)
        val c = Canvas(b)
        val stackH = if (s.shadow) u * 3 else 0f
        val card = RectF(u * 1.5f, u * 1f, w - u * 1.5f, h - stackH - u)
        val mid = card.centerY()
        c.drawRect(card.left, mid - u * 0.9f, card.right, mid + u * 0.9f, Gfx.fill(s.split))
        c.drawRect(card.left, mid + u * 0.9f, card.right, mid + u * 1.6f, Gfx.fill(Color.argb(40, 255, 255, 255)))
        if (s.hinges) {
            val hw = u * 3.2f
            val hh = u * 7f
            for (x in listOf(card.left - u * 0.5f, card.right - hw + u * 0.5f)) {
                val hr = RectF(x, mid - hh / 2, x + hw, mid + hh / 2)
                c.drawRoundRect(hr, u, u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, hr.top, 0f, hr.bottom, Gfx.lighten(s.hinge, 0.4f), Gfx.darken(s.hinge, 0.4f), Shader.TileMode.CLAMP)
                })
            }
        }
        return b
    }
}
