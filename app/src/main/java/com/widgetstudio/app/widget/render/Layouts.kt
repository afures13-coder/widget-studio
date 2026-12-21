package com.widgetstudio.app.widget.render

import android.widget.RemoteViews
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.widget.paint.CalendarPainters
import com.widgetstudio.app.widget.paint.MusicPainters
import com.widgetstudio.app.widget.paint.PhotoPainters
import com.widgetstudio.app.widget.paint.SystemPainters
import com.widgetstudio.app.widget.paint.ToolPainters
import com.widgetstudio.app.widget.paint.WeatherPainters

/**
 * Motorun bildiği şablonlar. Paketler (JSON) yalnızca bu şablonlara + stil parametrelerine
 * başvurur; böylece yeni bir tasarım eklemek için kod değiştirmek gerekmez. Yeni bir şablon
 * eklendiğinde ENGINE_VERSION artırılır ve eski sürümler o paketi "desteklenmiyor" olarak gösterir.
 */
object Layouts {
    val byKind: Map<WidgetKind, Set<String>> = mapOf(
        WidgetKind.FLIP to setOf("flip_weather", "flip_only", "flip_row", "htc_sense", "htc_sense_compact"),
        WidgetKind.DIGITAL to setOf("digital_center", "digital_left", "digital_stacked", "digital_terminal", "digital_seconds", "digital_pill",
            "digital_dual", "world_clock", "digital_bigdate", "digital_info", "digital_line", "digital_luxury", "digital_vertical", "digital_glow"),
        WidgetKind.ANALOG to setOf("analog", "analog_side"),
        WidgetKind.WEATHER to WeatherPainters.layouts,
        WidgetKind.CALENDAR to CalendarPainters.layouts + "c_live",
        WidgetKind.SYSTEM to SystemPainters.layouts,
        WidgetKind.MUSIC to MusicPainters.layouts,
        WidgetKind.PHOTO to PhotoPainters.layouts + PhotoPainters.liveLayouts,
        WidgetKind.NOTE to ToolPainters.noteLayouts,
        WidgetKind.TOOL to ToolPainters.toolLayouts + ToolPainters.specialLayouts,
        WidgetKind.STUDIO to setOf("studio"),
    )

    fun isSupported(kind: WidgetKind, layout: String) = byKind[kind]?.contains(layout) == true

    fun build(ctx: RenderCtx): RemoteViews = when (ctx.design.kind) {
        WidgetKind.FLIP -> ClockRenderers.flip(ctx)
        WidgetKind.DIGITAL -> ClockRenderers.digital(ctx)
        WidgetKind.ANALOG -> ClockRenderers.analog(ctx)
        WidgetKind.WEATHER -> OtherRenderers.weather(ctx)
        WidgetKind.CALENDAR -> OtherRenderers.calendar(ctx)
        WidgetKind.SYSTEM -> OtherRenderers.system(ctx)
        WidgetKind.MUSIC -> OtherRenderers.music(ctx)
        WidgetKind.PHOTO -> OtherRenderers.photo(ctx)
        WidgetKind.NOTE -> OtherRenderers.note(ctx)
        WidgetKind.TOOL -> OtherRenderers.tool(ctx)
        WidgetKind.STUDIO -> OtherRenderers.studio(ctx)
    }
}
