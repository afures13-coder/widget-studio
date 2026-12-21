package com.widgetstudio.app.widget.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import com.widgetstudio.app.R
import com.widgetstudio.app.data.DeviceData
import com.widgetstudio.app.data.MediaHub
import com.widgetstudio.app.data.Units
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.studio.StudioDesign
import com.widgetstudio.app.widget.Intents
import com.widgetstudio.app.widget.paint.CalendarPainters
import com.widgetstudio.app.widget.paint.Gfx
import com.widgetstudio.app.widget.paint.MusicPainters
import com.widgetstudio.app.widget.paint.PhotoPainters
import com.widgetstudio.app.widget.paint.SystemPainters
import com.widgetstudio.app.widget.paint.ToolPainters
import com.widgetstudio.app.widget.paint.WeatherPainters

object OtherRenderers {

    private fun bitmapOf(ctx: RenderCtx, draw: (Canvas, Float, Float) -> Unit): Bitmap {
        val b = Gfx.bitmap(ctx.wPx, ctx.hPx)
        draw(Canvas(b), ctx.wPx.toFloat(), ctx.hPx.toFloat())
        return b
    }

    private fun image(ctx: RenderCtx, bmp: Bitmap, click: android.app.PendingIntent?): RemoteViews =
        RemoteViews(ctx.context.packageName, R.layout.w_image).apply {
            setImageViewBitmap(R.id.w_img, bmp)
            if (click != null) setOnClickPendingIntent(R.id.w_root, click)
        }

    fun weather(ctx: RenderCtx) = image(ctx, bitmapOf(ctx) { c, w, h -> WeatherPainters.draw(c, w, h, ctx) }, Intents.openWeather(ctx.context, ctx.appWidgetId))

    fun calendar(ctx: RenderCtx): RemoteViews {
        if (ctx.design.layout == "c_live") return calendarLive(ctx)
        val click = when (ctx.design.layout) {
            "c_special", "c_holidays" -> Intents.openRoute(ctx.context, ctx.appWidgetId, "specialdays")
            "c_agenda", "c_events", "c_timeline" -> if (DeviceData.hasCalendarPermission(ctx.context)) Intents.calendar(ctx.context, ctx.appWidgetId) else Intents.openRoute(ctx.context, ctx.appWidgetId, "settings")
            else -> Intents.calendar(ctx.context, ctx.appWidgetId)
        }
        return image(ctx, bitmapOf(ctx) { c, w, h -> CalendarPainters.draw(c, w, h, ctx) }, click)
    }

    /** Gün değişiminde de sistem tarafından güncellenen canlı tarih (TextClock). */
    private fun calendarLive(ctx: RenderCtx): RemoteViews {
        val p = Parts(ctx)
        val base = minOf(ctx.wDp * 0.3f, ctx.hDp * 0.5f)
        val kids = listOf(
            p.clock("EEEE", base * 0.22f, ctx.accent),
            p.clock("d", base * 1.1f, font = "thin"),
            p.clock("MMMM yyyy", base * 0.2f, ctx.text2Color),
        )
        return p.root(p.surface(), kids, click = Intents.calendar(ctx.context, ctx.appWidgetId))
    }

    fun system(ctx: RenderCtx): RemoteViews {
        val click = when (ctx.design.layout) {
            "s_wifi" -> Intents.settingsPanel(ctx.context, ctx.appWidgetId, "wifi")
            "s_bluetooth" -> Intents.settingsPanel(ctx.context, ctx.appWidgetId, "bluetooth")
            "s_network" -> Intents.settingsPanel(ctx.context, ctx.appWidgetId, "network")
            "s_storage", "s_free" -> Intents.settingsPanel(ctx.context, ctx.appWidgetId, "storage")
            else -> Intents.action(ctx.context, ctx.appWidgetId, Intents.A_REFRESH)
        }
        return image(ctx, bitmapOf(ctx) { c, w, h -> SystemPainters.draw(c, w, h, ctx) }, click)
    }

    fun photo(ctx: RenderCtx): RemoteViews {
        val hasPhotos = ctx.options.photos.isNotEmpty()
        val click = when {
            !hasPhotos -> Intents.configure(ctx.context, ctx.appWidgetId)
            ctx.design.layout == "p_slideshow" || ctx.design.layout == "p_memory" -> Intents.action(ctx.context, ctx.appWidgetId, Intents.A_PHOTO_NEXT)
            else -> Intents.configure(ctx.context, ctx.appWidgetId)
        }
        if (ctx.design.layout in PhotoPainters.liveLayouts) {
            val p = Parts(ctx)
            val base = minOf(ctx.wDp * 0.24f, ctx.hDp * 0.4f)
            val kids = if (ctx.design.layout == "p_clock") listOf(
                p.clock(p.timeFormat(), base, android.graphics.Color.WHITE, ctx.style.font),
                p.clock("EEEE, d MMMM", base * 0.22f, android.graphics.Color.argb(220, 255, 255, 255)),
            ) else listOf(
                p.row(
                    p.clock("d", base * 1.1f, android.graphics.Color.WHITE, "thin"),
                    p.col(p.clock("EEEE", base * 0.24f, android.graphics.Color.WHITE), p.clock("MMMM yyyy", base * 0.2f, android.graphics.Color.argb(210, 255, 255, 255)), gravity = Gravity.START)
                        .also { it.setViewPadding(R.id.p_box, p.px(8f), 0, 0, 0) },
                    gravity = Gravity.START or Gravity.BOTTOM,
                ),
            )
            return p.root(PhotoPainters.liveBackground(ctx), kids, Gravity.START or Gravity.BOTTOM, 14f, click = click)
        }
        return image(ctx, bitmapOf(ctx) { c, w, h -> PhotoPainters.draw(c, w, h, ctx) }, click)
    }

    fun note(ctx: RenderCtx): RemoteViews {
        val click = ctx.note?.let { Intents.openRoute(ctx.context, ctx.appWidgetId, "note/${it.id}") } ?: Intents.configure(ctx.context, ctx.appWidgetId)
        return image(ctx, bitmapOf(ctx) { c, w, h -> ToolPainters.drawNote(c, w, h, ctx) }, click)
    }

    fun tool(ctx: RenderCtx): RemoteViews {
        val pkg = ctx.context.packageName
        val bmp by lazy { bitmapOf(ctx) { c, w, h -> ToolPainters.drawTool(c, w, h, ctx) } }
        return when (ctx.design.layout) {
            "t_pomodoro" -> pomodoro(ctx)
            "t_counter", "t_segment_counter" -> RemoteViews(pkg, R.layout.w_tap2).apply {
                setImageViewBitmap(R.id.w_img, bmp)
                setOnClickPendingIntent(R.id.w_zone_a, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_COUNTER_DEC))
                setOnClickPendingIntent(R.id.w_zone_b, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_COUNTER_INC))
            }
            "t_panel" -> RemoteViews(pkg, R.layout.w_tap4).apply {
                setImageViewBitmap(R.id.w_img, bmp)
                setOnClickPendingIntent(R.id.w_zone_1, Intents.shortcut(ctx.context, ctx.appWidgetId * 10 + 1, "timer", ""))
                setOnClickPendingIntent(R.id.w_zone_2, Intents.shortcut(ctx.context, ctx.appWidgetId * 10 + 2, "stopwatch", ""))
                setOnClickPendingIntent(R.id.w_zone_3, Intents.shortcut(ctx.context, ctx.appWidgetId * 10 + 3, "alarm", ""))
                setOnClickPendingIntent(R.id.w_zone_4, Intents.calendar(ctx.context, ctx.appWidgetId))
            }
            "t_goal" -> image(ctx, bmp, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_GOAL_INC))
            "t_shortcut" -> image(ctx, bmp, if (ctx.options.shortcutType.isBlank()) Intents.configure(ctx.context, ctx.appWidgetId)
                else Intents.shortcut(ctx.context, ctx.appWidgetId, ctx.options.shortcutType, ctx.options.shortcutValue))
            "t_rss" -> if (ctx.preview || ctx.options.rssUrl.isBlank()) image(ctx, bmp, Intents.configure(ctx.context, ctx.appWidgetId)) else rssList(ctx)
            "t_quote", "t_progress", "t_currency", "t_quote_day" -> image(ctx, bmp,
                if (ctx.design.layout == "t_rss" && ctx.options.rssUrl.isBlank()) Intents.configure(ctx.context, ctx.appWidgetId) else Intents.action(ctx.context, ctx.appWidgetId, Intents.A_REFRESH))
            else -> image(ctx, bmp, Intents.configure(ctx.context, ctx.appWidgetId))
        }
    }

    /** Kaydırılabilir, her başlığı tıklanabilir RSS listesi (RemoteViewsService koleksiyonu). */
    private fun rssList(ctx: RenderCtx): RemoteViews {
        val c = ctx.context
        val id = ctx.appWidgetId
        val rv = RemoteViews(c.packageName, R.layout.w_rss)
        rv.setImageViewBitmap(R.id.w_bg, Parts(ctx).surface())
        rv.setTextViewText(R.id.rss_title, ctx.rss?.feedTitle?.ifBlank { null } ?: "Haber başlıkları")
        rv.setTextColor(R.id.rss_title, ctx.accent)
        rv.setTextColor(R.id.rss_empty, ctx.text2Color)
        val svc = android.content.Intent(c, com.widgetstudio.app.widget.RssWidgetService::class.java)
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        svc.data = android.net.Uri.parse(svc.toUri(android.content.Intent.URI_INTENT_SCHEME))
        @Suppress("DEPRECATION") rv.setRemoteAdapter(R.id.rss_list, svc)
        rv.setEmptyView(R.id.rss_list, R.id.rss_empty)
        val tmpl = android.app.PendingIntent.getActivity(c, id * 53 + 1, android.content.Intent(c, com.widgetstudio.app.widget.OpenLinkActivity::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE)
        rv.setPendingIntentTemplate(R.id.rss_list, tmpl)
        rv.setOnClickPendingIntent(R.id.rss_refresh, Intents.action(c, id, Intents.A_REFRESH))
        rv.setOnClickPendingIntent(R.id.rss_empty, Intents.configure(c, id))
        rv.setOnClickPendingIntent(R.id.rss_title, Intents.openRoute(c, id, "rss"))
        return rv
    }

    /** Pomodoro: kalan süre Chronometer geri sayımı ile canlı akar (Android 7+), pil dostu. */
    private fun pomodoro(ctx: RenderCtx): RemoteViews {
        val rv = RemoteViews(ctx.context.packageName, R.layout.w_pomodoro)
        rv.setImageViewBitmap(R.id.w_bg, bitmapOf(ctx) { c, w, h -> ToolPainters.pomodoroBg(c, w, h, ctx) })
        val end = ctx.options.pomodoroEnd
        val running = end > System.currentTimeMillis()
        val size = minOf(ctx.wDp * 0.2f, ctx.hDp * 0.28f).coerceIn(18f, 48f)
        rv.setTextViewTextSize(R.id.pm_chrono, TypedValue.COMPLEX_UNIT_DIP, size)
        rv.setTextViewTextSize(R.id.pm_static, TypedValue.COMPLEX_UNIT_DIP, size)
        rv.setTextColor(R.id.pm_chrono, ctx.textColor)
        rv.setTextColor(R.id.pm_static, ctx.textColor)
        rv.setTextColor(R.id.pm_label, ctx.text2Color)
        if (running) {
            val base = SystemClock.elapsedRealtime() + (end - System.currentTimeMillis())
            rv.setChronometer(R.id.pm_chrono, base, null, true)
            rv.setChronometerCountDown(R.id.pm_chrono, true)
            rv.setViewVisibility(R.id.pm_chrono, android.view.View.VISIBLE)
            rv.setViewVisibility(R.id.pm_static, android.view.View.GONE)
            rv.setTextViewText(R.id.pm_label, "Odaklan · ${ctx.options.pomodoroMinutes} dk")
            rv.setTextViewText(R.id.pm_start, "Durdur")
        } else {
            rv.setViewVisibility(R.id.pm_chrono, android.view.View.GONE)
            rv.setViewVisibility(R.id.pm_static, android.view.View.VISIBLE)
            rv.setTextViewText(R.id.pm_static, "%02d:00".format(ctx.options.pomodoroMinutes))
            rv.setTextViewText(R.id.pm_label, if (end != 0L) "Süre doldu ✓" else "Pomodoro")
            rv.setTextViewText(R.id.pm_start, "Başlat")
        }
        rv.setOnClickPendingIntent(R.id.pm_start, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_POMO_TOGGLE))
        rv.setOnClickPendingIntent(R.id.pm_reset, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_POMO_RESET))
        return rv
    }

    fun music(ctx: RenderCtx): RemoteViews {
        val access = MediaHub.hasAccess(ctx.context)
        val np = ctx.nowPlaying
        val row = ctx.design.layout in MusicPainters.rowLayouts || ctx.hDp < 100
        val rv = RemoteViews(ctx.context.packageName, if (row) R.layout.w_music_row else R.layout.w_music)
        rv.setImageViewBitmap(R.id.w_bg, MusicPainters.background(ctx.wPx, ctx.hPx, ctx, np))
        val infoW = if (row) (ctx.wPx * 0.58f).toInt() else ctx.wPx
        val infoH = if (row) ctx.hPx else (ctx.hPx * 0.66f).toInt()
        rv.setImageViewBitmap(R.id.m_info, MusicPainters.info(infoW, infoH, ctx, np, access))
        val bpx = ((if (row) ctx.hDp * 0.7f else ctx.hDp * 0.3f) * ctx.u).toInt().coerceIn(32, 220)
        val playing = np?.playing == true
        rv.setImageViewBitmap(R.id.m_prev, MusicPainters.button("prev", bpx, ctx, playing))
        rv.setImageViewBitmap(R.id.m_play, MusicPainters.button("play", bpx, ctx, playing))
        rv.setImageViewBitmap(R.id.m_next, MusicPainters.button("next", bpx, ctx, playing))
        rv.setOnClickPendingIntent(R.id.m_prev, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_MUSIC_PREV))
        rv.setOnClickPendingIntent(R.id.m_play, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_MUSIC_PLAY))
        rv.setOnClickPendingIntent(R.id.m_next, Intents.action(ctx.context, ctx.appWidgetId, Intents.A_MUSIC_NEXT))
        val infoClick = when {
            !access -> Intents.notificationAccess(ctx.context, ctx.appWidgetId)
            else -> MediaHub.controller(ctx.context)?.sessionActivity ?: Intents.openApp(ctx.context, ctx.appWidgetId, ctx.design.id)
        }
        rv.setOnClickPendingIntent(R.id.m_info, infoClick)
        return rv
    }

    // ---------------------------------------------------------------- STÜDYO
    fun studio(ctx: RenderCtx): RemoteViews {
        val p = Parts(ctx)
        val d = ctx.studio ?: StudioDesign(elements = listOf(com.widgetstudio.app.studio.StudioElement(type = "text", text = "Stüdyo tasarımı bulunamadı", size = 13f)))
        val bg = studioBackground(ctx, d)
        val kids = d.elements.mapNotNull { e -> studioElement(ctx, p, e) }
        val v = when (d.verticalAlign) { "top" -> Gravity.TOP; "bottom" -> Gravity.BOTTOM; else -> Gravity.CENTER_VERTICAL }
        return p.root(bg, kids, v or Gravity.CENTER_HORIZONTAL, d.padding, click = Intents.openRoute(ctx.context, ctx.appWidgetId, "studio/${ctx.options.studioId ?: 0}"))
    }

    fun studioBackground(ctx: RenderCtx, d: StudioDesign): Bitmap {
        val b = Gfx.bitmap(ctx.wPx, ctx.hPx)
        val c = Canvas(b)
        val w = ctx.wPx.toFloat(); val h = ctx.hPx.toFloat()
        val u = ctx.u
        val bgs = d.background
        val r = bgs.radius * u
        val inset = if (bgs.shadow) 4 * u else 0f
        val rect = RectF(0f, 0f, w - inset, h - inset)
        if (bgs.shadow) c.drawRoundRect(RectF(inset, inset * 1.5f, w, h), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 0, 0, 0); maskFilter = android.graphics.BlurMaskFilter(4 * u, android.graphics.BlurMaskFilter.Blur.NORMAL)
        })
        val a = bgs.opacity
        when (bgs.type) {
            "solid" -> c.drawRoundRect(rect, r, r, Gfx.fill(Gfx.alpha(Gfx.color(bgs.color1), a)))
            "gradient" -> c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(0f, 0f, rect.right, rect.bottom, Gfx.alpha(Gfx.color(bgs.color1), a), Gfx.alpha(Gfx.color(bgs.color2), a), android.graphics.Shader.TileMode.CLAMP)
            })
            "glass" -> Gfx.surface(c, rect.right, rect.bottom, com.widgetstudio.app.catalog.DesignStyle(surface = "glass", radius = bgs.radius, opacity = a), u)
            "photo" -> {
                val ph = bgs.photo?.let { RenderCtx.decodeScaled(java.io.File(it), ctx.wPx) }
                if (ph != null) {
                    Gfx.drawCover(c, ph, rect, r)
                    c.drawRoundRect(rect, r, r, Gfx.fill(android.graphics.Color.argb(((1f - a) * 255).toInt().coerceIn(0, 200), 0, 0, 0)))
                } else c.drawRoundRect(rect, r, r, Gfx.fill(Gfx.color(bgs.color1)))
            }
            else -> Unit
        }
        if (bgs.borderColor != null && bgs.borderWidth > 0) {
            val bw = bgs.borderWidth * u
            c.drawRoundRect(RectF(bw / 2, bw / 2, rect.right - bw / 2, rect.bottom - bw / 2), r, r, Gfx.stroke(Gfx.color(bgs.borderColor), bw))
        }
        return b
    }

    private fun studioElement(ctx: RenderCtx, p: Parts, e: com.widgetstudio.app.studio.StudioElement): RemoteViews? {
        val col = Gfx.color(e.color)
        val g = p.gravityOf(e.align)
        val inner: RemoteViews = when (e.type) {
            "clock" -> p.clock(e.format.ifBlank { p.timeFormat(false) }, e.size, col, e.font)
            "date" -> p.clock(e.format.ifBlank { "EEEE, d MMMM" }, e.size, col, e.font)
            "weather" -> p.text(ctx.weather?.let { "${it.city}  ${Units.temp(it.temp, ctx.unit)}  ${WeatherCodes.describe(it.code)}${ClockRenderers.stale(ctx)}" } ?: "Hava verisi yok", e.size, col, e.font)
            "battery" -> DeviceData.battery(ctx.context).let { b -> p.text("🔋 %${b.level}${if (b.charging) " ⚡ şarj oluyor" else ""}", e.size, col, e.font) }
            "alarm" -> p.text(DeviceData.nextAlarm(ctx.context, ctx.use24)?.let { "⏰ $it" } ?: "⏰ Alarm yok", e.size, col, e.font)
            "text" -> p.text(e.text.ifBlank { " " }, e.size, col, e.font, maxLines = 3)
            "icon" -> p.text(e.text.ifBlank { "★" }, e.size, col, "sans")
            "photo" -> {
                val bmp = RenderCtx.decodeScaled(java.io.File(e.text), (e.size * 4 * ctx.u).toInt()) ?: return p.text("🖼", e.size, col)
                val hpx = (e.size * 3 * ctx.u).toInt().coerceAtLeast(24)
                val wpx = (hpx * bmp.width / bmp.height.toFloat()).toInt().coerceAtMost(ctx.wPx)
                p.image(Gfx.roundedBitmap(bmp, wpx, hpx, 12 * ctx.u))
            }
            "spacer" -> p.text(" ", e.size, col)
            else -> return null
        }
        return p.box(true, g, listOf(inner), padTop = e.spacing)
    }
}
