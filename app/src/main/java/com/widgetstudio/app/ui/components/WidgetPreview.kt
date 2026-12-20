package com.widgetstudio.app.ui.components

import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.catalog.WidgetSizes
import com.widgetstudio.app.widget.render.Layouts
import com.widgetstudio.app.widget.render.RenderCtx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Önizleme RemoteViews önbelleği (aynı tasarım/ayar/boyut için tekrar çizmeyi önler). */
object PreviewCache {
    private val map = object : LinkedHashMap<String, RemoteViews>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RemoteViews>?) = size > 40
    }
    var generation = 0
        private set
    fun get(k: String) = synchronized(map) { map[k] }
    fun put(k: String, v: RemoteViews) = synchronized(map) { map[k] = v }
    fun clear() = synchronized(map) { map.clear(); generation++ }
}

/**
 * Gerçek ana ekran görünümü: ana ekrana gönderilen RemoteViews'in aynısı uygulama içinde
 * şişirilerek (apply) gösterilir. Böylece önizleme ile widget birebir aynıdır.
 * Önizleme, widget'ın gerçek dp boyutunda çizilip ekrana sığacak şekilde ölçeklenir.
 */
@Composable
fun WidgetPreview(
    design: WidgetDesign,
    options: WidgetOptions = WidgetOptions(),
    size: String = design.defaultSize,
    modifier: Modifier = Modifier,
    maxHeightDp: Int = 260,
    wallpaper: Boolean = true,
    refreshKey: Any? = null,
    studio: com.widgetstudio.app.studio.StudioDesign? = null,
) {
    val context = LocalContext.current
    val (wDp, hDp) = WidgetSizes.dp(size)
    var rv by remember(design.id, options, size, refreshKey, studio, PreviewCache.generation) { mutableStateOf<RemoteViews?>(null) }
    LaunchedEffect(design.id, options, size, refreshKey, studio, PreviewCache.generation) {
        val key = "${design.id}|${options.hashCode()}|$size|${refreshKey.hashCode()}|${studio.hashCode()}"
        rv = PreviewCache.get(key) ?: withContext(Dispatchers.Default) {
            runCatching {
                val ctx = RenderCtx.create(context, design, options, wDp, hDp, 0, preview = true, studioOverride = studio)
                Layouts.build(ctx)
            }.getOrNull()
        }?.also { PreviewCache.put(key, it) }
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .then(if (wallpaper) Modifier.background(Brush.linearGradient(listOf(Color(0xFF1B2240), Color(0xFF0D0F14), Color(0xFF2A1640)))) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val availW = maxWidth.value - 24f
        val scale = minOf(1f, availW / wDp, (maxHeightDp - 24f) / hDp)
        Box(Modifier.height((hDp * scale + 24).dp), contentAlignment = Alignment.Center) {
            val views = rv
            if (views == null) CircularProgressIndicator(Modifier.requiredSize(24.dp), strokeWidth = 2.dp)
            else AndroidView(
                factory = { FrameLayout(it) },
                update = { frame ->
                    frame.removeAllViews()
                    runCatching { frame.addView(views.apply(frame.context, frame)) }
                },
                modifier = Modifier
                    .requiredSize(wDp.dp, hDp.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale },
            )
        }
    }
}
