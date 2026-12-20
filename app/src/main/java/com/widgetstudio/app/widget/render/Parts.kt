package com.widgetstudio.app.widget.render

import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import com.widgetstudio.app.R
import com.widgetstudio.app.widget.paint.Gfx

/** RemoteViews kompozisyon yardımcıları (TextClock/TextView/ImageView parçaları). */
class Parts(val ctx: RenderCtx) {
    private val pkg = ctx.context.packageName
    private val u get() = ctx.u

    private fun textLayout(font: String) = when (font) {
        "light" -> R.layout.part_text_light
        "thin" -> R.layout.part_text_thin
        "condensed" -> R.layout.part_text_condensed
        "black" -> R.layout.part_text_black
        "mono" -> R.layout.part_text_mono
        "serif" -> R.layout.part_text_serif
        else -> R.layout.part_text_sans
    }

    private fun clockLayout(font: String) = when (font) {
        "light" -> R.layout.part_clock_light
        "thin" -> R.layout.part_clock_thin
        "condensed" -> R.layout.part_clock_condensed
        "black" -> R.layout.part_clock_black
        "mono" -> R.layout.part_clock_mono
        "serif" -> R.layout.part_clock_serif
        else -> R.layout.part_clock_sans
    }

    fun px(dp: Float) = (dp * ctx.context.resources.displayMetrics.density).toInt()

    fun text(
        s: CharSequence, sizeDp: Float, color: Int = ctx.textColor, font: String = ctx.style.font,
        padTop: Float = 0f, padBottom: Float = 0f, padStart: Float = 0f, padEnd: Float = 0f, maxLines: Int = 1,
    ): RemoteViews = RemoteViews(pkg, textLayout(font)).apply {
        setTextViewText(R.id.p_text, s)
        setTextColor(R.id.p_text, color)
        setTextViewTextSize(R.id.p_text, TypedValue.COMPLEX_UNIT_DIP, sizeDp)
        setInt(R.id.p_text, "setMaxLines", maxLines)
        setViewPadding(R.id.p_text, px(padStart), px(padTop), px(padEnd), px(padBottom))
    }

    /** Sistem tarafından güncellenen gerçek saat (pil dostu). */
    fun clock(
        format: String, sizeDp: Float, color: Int = ctx.textColor, font: String = ctx.style.font,
        tz: String? = null, padTop: Float = 0f, padBottom: Float = 0f, padStart: Float = 0f, padEnd: Float = 0f,
    ): RemoteViews = RemoteViews(pkg, clockLayout(font)).apply {
        setCharSequence(R.id.p_clock, "setFormat12Hour", format)
        setCharSequence(R.id.p_clock, "setFormat24Hour", format)
        if (!tz.isNullOrBlank()) setString(R.id.p_clock, "setTimeZone", tz)
        setTextColor(R.id.p_clock, color)
        setTextViewTextSize(R.id.p_clock, TypedValue.COMPLEX_UNIT_DIP, sizeDp)
        setViewPadding(R.id.p_clock, px(padStart), px(padTop), px(padEnd), px(padBottom))
    }

    fun timeFormat(seconds: Boolean = ctx.options.showSeconds): String =
        if (ctx.use24) (if (seconds) "HH:mm:ss" else "HH:mm") else (if (seconds) "h:mm:ss" else "h:mm")

    fun image(b: Bitmap, padTop: Float = 0f, padEnd: Float = 0f, padStart: Float = 0f): RemoteViews = RemoteViews(pkg, R.layout.part_image).apply {
        setImageViewBitmap(R.id.p_img, b)
        setViewPadding(R.id.p_img, px(padStart), px(padTop), px(padEnd), 0)
    }

    fun box(horizontal: Boolean, gravity: Int, kids: List<RemoteViews>, padTop: Float = 0f, padBottom: Float = 0f, weighted: Boolean = false): RemoteViews {
        val layout = when {
            weighted -> R.layout.part_col_w
            horizontal -> R.layout.part_row
            else -> R.layout.part_col
        }
        return RemoteViews(pkg, layout).apply {
            setInt(R.id.p_box, "setGravity", gravity)
            setViewPadding(R.id.p_box, 0, px(padTop), 0, px(padBottom))
            kids.forEach { addView(R.id.p_box, it) }
        }
    }

    fun row(vararg kids: RemoteViews, gravity: Int = Gravity.CENTER, padTop: Float = 0f) = box(true, gravity, kids.toList(), padTop)
    fun col(vararg kids: RemoteViews, gravity: Int = Gravity.CENTER, padTop: Float = 0f) = box(false, gravity, kids.toList(), padTop)

    fun split(left: List<RemoteViews>, right: List<RemoteViews>, padTop: Float = 0f): RemoteViews = RemoteViews(pkg, R.layout.part_split).apply {
        left.forEach { addView(R.id.p_left, it) }
        right.forEach { addView(R.id.p_right, it) }
        setViewPadding(R.id.p_left, 0, px(padTop), 0, 0)
        setViewPadding(R.id.p_right, 0, px(padTop), 0, 0)
    }

    /** Kök: arka plan bitmap + içerik + isteğe bağlı üst katman. */
    fun root(bg: Bitmap?, kids: List<RemoteViews>, gravity: Int = Gravity.CENTER, padDp: Float = 12f, overlay: Bitmap? = null, click: PendingIntent? = null): RemoteViews =
        RemoteViews(pkg, R.layout.w_root).apply {
            if (bg != null) setImageViewBitmap(R.id.w_bg, bg)
            if (overlay != null) setImageViewBitmap(R.id.w_overlay, overlay)
            setInt(R.id.w_content, "setGravity", gravity)
            val p = px(padDp)
            setViewPadding(R.id.w_content, p, p, p, p)
            kids.forEach { addView(R.id.w_content, it) }
            if (click != null) setOnClickPendingIntent(R.id.w_root, click)
        }

    /** Tasarım stiline göre yüzey bitmap'i. */
    fun surface(extra: ((Canvas, Float, Float) -> Unit)? = null): Bitmap {
        val b = Gfx.bitmap(ctx.wPx, ctx.hPx)
        val c = Canvas(b)
        Gfx.surface(c, ctx.wPx.toFloat(), ctx.hPx.toFloat(), ctx.style, u)
        extra?.invoke(c, ctx.wPx.toFloat(), ctx.hPx.toFloat())
        return b
    }

    fun gravityOf(name: String) = when (name) {
        "start" -> Gravity.START or Gravity.CENTER_VERTICAL
        "end" -> Gravity.END or Gravity.CENTER_VERTICAL
        else -> Gravity.CENTER
    }
}
