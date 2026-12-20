package com.widgetstudio.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.widgetstudio.app.widget.paint.FlipCards
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * Uygulama içi mekanik flip animasyonu (HTC Sense tarzı).
 * Değer değişince üst yaprak eski değerle aşağı katlanır (0° → -90°), ardından alt yaprak
 * yeni değerle yerine oturur (90° → 0°). Ana ekran widget'ı ise pil tüketmemek için
 * TextClock ile dakikasında, animasyonsuz güncellenir.
 */
@Composable
fun FlipCard(value: String, card: String, accent: Int, width: Dp, height: Dp) {
    val st = remember(card, accent) { FlipCards.style(card, accent) }
    val top = Color(st.top); val bottom = Color(st.bottom); val digit = Color(st.digit)
    var shown by remember { mutableStateOf(value) }
    var previous by remember { mutableStateOf(value) }
    val rot = remember { Animatable(0f) }
    LaunchedEffect(value) {
        if (value == shown) return@LaunchedEffect
        previous = shown
        shown = value
        rot.snapTo(0f)
        rot.animateTo(-90f, tween(220, easing = FastOutLinearInEasing))
        rot.snapTo(90f)
        rot.animateTo(0f, tween(260, easing = LinearOutSlowInEasing))
        previous = value
    }
    val firstPhase = rot.value <= 0f && previous != shown
    val shape = RoundedCornerShape(8.dp)

    @Composable
    fun half(text: String, isTop: Boolean, modifier: Modifier = Modifier) {
        Box(
            modifier
                .width(width).height(height / 2).clipToBounds()
                .background(Brush.verticalGradient(if (isTop) listOf(lighten(top), top) else listOf(bottom, darken(bottom)))),
        ) {
            Box(
                Modifier.width(width).wrapContentHeight(if (isTop) Alignment.Top else Alignment.Bottom, unbounded = true).height(height),
                contentAlignment = Alignment.Center,
            ) {
                Text(text, color = digit, fontSize = (height.value * 0.62f).sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif)
            }
        }
    }

    Box(Modifier.width(width).height(height).clip(shape)) {
        Column {
            half(shown, true)                                   // üst: yeni değer
            half(if (firstPhase) previous else shown, false)    // alt: animasyonun ilk yarısında eski değer
        }
        // Dönen yaprak
        if (previous != shown || rot.value != 0f) {
            if (firstPhase) half(previous, true, Modifier.graphicsLayer {
                rotationX = rot.value; transformOrigin = TransformOrigin(0.5f, 1f); cameraDistance = 12 * density
            })
            else Box(Modifier.height(height)) {
                half(shown, false, Modifier.align(Alignment.BottomCenter).graphicsLayer {
                    rotationX = rot.value; transformOrigin = TransformOrigin(0.5f, 0f); cameraDistance = 12 * density
                })
            }
        }
        // Menteşe çizgisi
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(2.dp).background(Color(st.split)))
    }
}

private fun lighten(c: Color) = Color(c.red + (1 - c.red) * 0.06f, c.green + (1 - c.green) * 0.06f, c.blue + (1 - c.blue) * 0.06f, c.alpha)
private fun darken(c: Color) = Color(c.red * 0.85f, c.green * 0.85f, c.blue * 0.85f, c.alpha)

/** Canlı saat; demo=true iken rakamlar hızlı döner (animasyonu görmek için). */
@Composable
fun FlipClockAnimated(card: String, accent: Int, use24: Boolean, demo: Boolean, cardWidth: Dp = 110.dp) {
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    var demoValue by remember { mutableStateOf(0) }
    LaunchedEffect(demo) {
        while (true) {
            if (demo) { delay(1400); demoValue++ } else { delay(1000); now = Calendar.getInstance() }
        }
    }
    val h = if (demo) (10 + demoValue / 6) % 24 else now.get(Calendar.HOUR_OF_DAY)
    val m = if (demo) (demoValue * 7) % 60 else now.get(Calendar.MINUTE)
    val hour = if (use24) h else (if (h % 12 == 0) 12 else h % 12)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FlipCard("%02d".format(hour), card, accent, cardWidth, cardWidth * 1.05f)
        FlipCard("%02d".format(m), card, accent, cardWidth, cardWidth * 1.05f)
    }
}

@Composable
fun Dot(color: Color) = Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
