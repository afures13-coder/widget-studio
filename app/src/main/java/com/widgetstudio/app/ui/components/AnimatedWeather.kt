package com.widgetstudio.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.widget.paint.HtcIcons
import kotlin.random.Random

/**
 * HTC Sense hava uygulaması esintili, uygulama içi animasyonlu hava sahnesi.
 * (Ana ekran widget'larında sürekli animasyon yoktur; bu yalnızca uygulama içindedir.)
 */
@Composable
fun AnimatedWeather(code: Int, isDay: Boolean, modifier: Modifier = Modifier, height: Dp = 260.dp, content: @Composable BoxScope.() -> Unit = {}) {
    val icon = WeatherCodes.icon(code)
    val t = rememberInfiniteTransition(label = "weather")
    val fall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "fall")
    val slowFall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "snow")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "drift")
    val pulse by t.animateFloat(0.85f, 1.1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "pulse")
    val flash by t.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "flash")
    val seeds = remember { List(90) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }

    val sky = when {
        !isDay -> listOf(Color(0xFF050A1E), Color(0xFF14203F), Color(0xFF26304D))
        icon == WeatherCodes.Icon.CLEAR || icon == WeatherCodes.Icon.PARTLY -> listOf(Color(0xFF1E6FD9), Color(0xFF4FA0F0), Color(0xFF9CCBF5))
        icon == WeatherCodes.Icon.STORM -> listOf(Color(0xFF1B1E26), Color(0xFF333845), Color(0xFF4A505F))
        else -> listOf(Color(0xFF4F5D73), Color(0xFF7A8698), Color(0xFFA7B0BE))
    }
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(24.dp))) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            drawRect(Brush.verticalGradient(sky))
            val w = size.width; val h = size.height
            if (!isDay) seeds.take(50).forEach { (x, y, s) ->
                drawCircle(Color.White.copy(alpha = 0.3f + 0.6f * ((s + pulse) % 1f)), radius = 0.8f + s * 1.6f, center = Offset(x * w, y * h * 0.6f))
            }
            val iconSize = minOf(w, h) * 0.55f
            nativeDraw { c ->
                when (icon) {
                    WeatherCodes.Icon.CLEAR -> if (isDay) HtcIcons.sun(c, w * 0.72f, h * 0.34f, iconSize * 0.3f * pulse) else HtcIcons.moon(c, w * 0.72f, h * 0.32f, iconSize * 0.3f)
                    WeatherCodes.Icon.PARTLY -> if (isDay) HtcIcons.sun(c, w * 0.72f, h * 0.3f, iconSize * 0.26f * pulse) else HtcIcons.moon(c, w * 0.72f, h * 0.3f, iconSize * 0.26f)
                    else -> Unit
                }
                val clouds = when (icon) { WeatherCodes.Icon.CLEAR -> 1; WeatherCodes.Icon.PARTLY -> 3; else -> 5 }
                for (i in 0 until clouds) {
                    val (sx, sy, ss) = seeds[i]
                    val x = ((sx + drift * (0.5f + ss)) % 1.3f) * w * 1.1f - w * 0.2f
                    HtcIcons.cloud(c, x, h * (0.15f + sy * 0.35f), w * (0.35f + ss * 0.3f), dark = icon == WeatherCodes.Icon.STORM || icon == WeatherCodes.Icon.RAIN, alpha = 230)
                }
            }
            when (icon) {
                WeatherCodes.Icon.RAIN, WeatherCodes.Icon.DRIZZLE, WeatherCodes.Icon.STORM -> seeds.forEach { (x, y, s) ->
                    val yy = ((y + fall * (0.8f + s)) % 1f) * h
                    val xx = x * w - yy * 0.12f
                    drawLine(Color(0xAACFE3FF), Offset(xx, yy), Offset(xx - 4f, yy + 18f + s * 14f), strokeWidth = 1.6f + s, cap = StrokeCap.Round)
                }
                WeatherCodes.Icon.SNOW -> seeds.forEach { (x, y, s) ->
                    val yy = ((y + slowFall * (0.6f + s * 0.6f)) % 1f) * h
                    val xx = x * w + kotlin.math.sin((yy / h + s) * 12f) * 10f
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.5f + s * 3.2f, center = Offset(xx, yy))
                }
                WeatherCodes.Icon.FOG -> for (i in 0 until 4) drawRect(Color.White.copy(alpha = 0.12f), topLeft = Offset(-w * 0.2f + drift * w * 0.4f * (i % 2 * 2 - 1), h * (0.45f + i * 0.12f)), size = androidx.compose.ui.geometry.Size(w * 1.4f, h * 0.07f))
                else -> Unit
            }
            if (icon == WeatherCodes.Icon.STORM && flash > 0.92f) drawRect(Color.White.copy(alpha = (1f - flash) * 6f))
        }
        content()
    }
}

private inline fun DrawScope.nativeDraw(block: (android.graphics.Canvas) -> Unit) {
    drawContext.canvas.nativeCanvas.let(block)
}
