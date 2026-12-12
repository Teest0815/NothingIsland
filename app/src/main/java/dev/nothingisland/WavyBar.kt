package dev.nothingisland

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fortschrittsbalken mit leichter Welle (wie bei Material You, aber dezenter).
 * Der gefüllte Teil schwingt und läuft zum Ende hin gerade aus; der Rest ist eine gerade Linie.
 * [wavy] = false (z. B. Pause) glättet die Welle weich. Im Sparmodus steht die Welle still.
 * Die Höhe des Modifiers muss mindestens [stroke] + 2 · [amp] betragen.
 */
@Composable
internal fun WavyBar(
    fraction: Float,
    modifier: Modifier,
    stroke: Dp,
    amp: Dp,
    wavelength: Dp,
    color: Color,
    track: Color,
    wavy: Boolean = true,
    fillAlpha: Float = 1f,
    thumbHeight: Dp = Dp.Unspecified,
    thumbWidth: Dp = Dp.Unspecified,
    thumbColor: Color = Color.White,
) {
    val lp by IslandBus.lowPower.collectAsState()
    val keepInLp = IslandBus.settings.collectAsState().value.lpBar
    // Im Sparmodus ist der Balken eine gerade Linie, außer die Welle ist dort ausdrücklich erlaubt.
    val allow = wavy && (!lp || keepInLp)
    val ampK by animateFloatAsState(if (allow) 1f else 0f, tween(500), label = "wbAmp")
    val moving = allow
    val t = rememberInfiniteTransition(label = "wb")
    val ph by t.animateFloat(
        0f, (2.0 * Math.PI).toFloat(),
        infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "wbPh",
    )
    Canvas(modifier) {
        val w = size.width
        val cy = size.height / 2f
        val sw = stroke.toPx()
        val hasThumb = thumbHeight != Dp.Unspecified
        val gap = if (hasThumb) 4.dp.toPx() else 0f
        val xEnd = (fraction.coerceIn(0f, 1f) * w)
        val a = amp.toPx() * ampK
        val len = wavelength.toPx()
        val round = StrokeCap.Round
        // Rest der Strecke: gerade Linie
        if (hasThumb) {
            val tw = thumbWidth.toPx()
            drawLine(thumbColor, Offset(xEnd, cy - thumbHeight.toPx() / 2f), Offset(xEnd, cy + thumbHeight.toPx() / 2f), strokeWidth = tw, cap = round)
        }
        val trackStart = (xEnd + gap).coerceAtLeast(sw / 2f)
        if (trackStart < w - sw / 2f) {
            drawLine(track, Offset(trackStart, cy), Offset(w - sw / 2f, cy), strokeWidth = sw, cap = round)
        }
        if (xEnd <= 0.5f) return@Canvas
        val taper = (len * 0.5f).coerceAtLeast(1f)
        val phase = if (moving) ph else 0f
        val path = Path()
        var x = sw / 2f
        val endX = (xEnd - gap).coerceAtLeast(sw / 2f)
        var first = true
        while (true) {
            val k = ((endX - x) / taper).coerceIn(0f, 1f)
            val s = k * k * (3f - 2f * k)
            val y = cy + a * s * kotlin.math.sin(2f * Math.PI.toFloat() * x / len - phase)
            if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            if (x >= endX) break
            x = (x + 3f).coerceAtMost(endX)
        }
        drawPath(path, color, alpha = fillAlpha, style = Stroke(width = sw, cap = round, join = StrokeJoin.Round))
    }
}
