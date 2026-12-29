package dev.nothingisland

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Lesezeit je Schritt: wächst mit der Textlänge. */
private fun stepMs(s: TutorialStep) = (5500 + 55 * s.body.length).coerceIn(8500, 13000)

private class TutorialStep(
    val title: String,
    val body: String,
    /** Einstellungsseite statt Vorführung (läuft nicht von selbst weiter). */
    val settings: (@Composable () -> Unit)? = null,
    val demo: @Composable (Float) -> Unit = {},
)

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun eio(p: Float) = p * p * (3f - 2f * p)
private fun mix(a: Float, b: Float, p: Float) = a + (b - a) * p
private fun pulse(t: Float, a: Float, b: Float, c: Float) = minOf(seg(t, a, b), 1f - seg(t, b, c))
/** 0 → 1 mit Überschwingen (federt wie die echte Pille). */
private fun springy(p: Float): Float = if (p <= 0f) 0f else if (p >= 1f) 1f else 1f - exp(-7f * p) * cos(15f * p)
private fun visible(t: Float, a: Float, b: Float) = minOf(seg(t, a, a + 0.05f), 1f - seg(t, b - 0.05f, b))

@Composable
private fun MockPill(w: Float, h: Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val shape = RoundedCornerShape(minOf(h / 2f, 28f).coerceAtLeast(2f).dp)
    Box(
        modifier.size(w.coerceAtLeast(4f).dp, h.coerceAtLeast(4f).dp).clip(shape).background(Color.Black).border(1.dp, Color(0xFF34343A), shape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun Bar(w: Float, h: Float, c: Color) {
    Box(Modifier.size(w.dp, h.dp).clip(RoundedCornerShape(50)).background(c))
}

/** Ruhezustand der kleinen Pille: drei Punkte. */
@Composable
private fun Dots(alpha: Float) {
    if (alpha <= 0.01f) return
    Row(Modifier.graphicsLayer { this.alpha = alpha }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { Box(Modifier.size(5.dp).clip(CircleShape).background(if (it == 1) Fg else Color(0xFF6A6A72))) }
    }
}

@Composable
private fun CardLines() {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(NothingRed))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Bar(96f, 7f, Color(0xFFF2F2F2))
            Bar(132f, 6f, Color(0xFF6A6A70))
        }
    }
}

@Composable
private fun Phone(t: Float, caption: String = "", content: @Composable BoxScope.() -> Unit) {
    val a = seg(t, 0f, 0.06f) * (1f - seg(t, 0.94f, 1f))
    val shape = RoundedCornerShape(36.dp)
    Box(Modifier.size(260.dp, 330.dp).clip(shape).background(Color(0xFF0C0C0F)).border(1.5.dp, Color(0xFF2B2B31), shape)) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = a }, content = content)
        if (caption.isNotEmpty()) Text(
            caption.lowercase().replaceFirstChar { it.uppercase() }, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)
                .clip(RoundedCornerShape(50)).background(Color(0xFF1E1E23)).padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

/** Fingerpunkt: x/y in dp im Handy-Rahmen, down 0..1 = gedrückt. */
@Composable
private fun BoxScope.Finger(x: Float, y: Float, down: Float, alpha: Float) {
    if (alpha <= 0.01f) return
    Box(
        Modifier.offset((x - 17f).dp, (y - 17f).dp).size(34.dp)
            .graphicsLayer {
                val s = 1f - 0.2f * down
                scaleX = s; scaleY = s
                this.alpha = alpha * (0.55f + 0.35f * down)
            }
            .background(Color.White.copy(alpha = 0.3f), CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.75f), CircleShape),
    )
}

@Composable
private fun BoxScope.TopPill(w: Float, h: Float, y: Float = 16f, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    MockPill(w, h, Modifier.align(Alignment.TopCenter).offset(y = y.dp).then(modifier), content)
}

// ------------------------------------------------------------------ Demos

@Composable
private fun DemoTap(t: Float) = Phone(t, "1× TIPPEN") {
    val open = if (t < 0.72f) springy(seg(t, 0.22f, 0.52f)) else 1f - eio(seg(t, 0.72f, 0.9f))
    TopPill(mix(112f, 232f, open), mix(26f, 92f, open)) {
        Box(Modifier.graphicsLayer { alpha = seg(open, 0.45f, 0.9f) }) { CardLines() }
        Dots(1f - seg(open, 0f, 0.35f))
    }
    val fa = maxOf(visible(t, 0.06f, 0.34f), visible(t, 0.6f, 0.86f))
    Finger(130f, 29f, maxOf(pulse(t, 0.14f, 0.2f, 0.27f), pulse(t, 0.68f, 0.72f, 0.78f)), fa)
}

@Composable
private fun DemoPullDown(t: Float) = Phone(t, "NACH UNTEN ZIEHEN") {
    val open = springy(seg(t, 0.04f, 0.28f))
    val r = eio(seg(t, 0.42f, 0.6f))
    val fly = eio(seg(t, 0.62f, 0.8f))
    val pull = r * 60f
    TopPill(
        mix(112f, 232f, open), mix(26f, 84f, open),
        modifier = Modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 0f)
            translationY = (pull * 0.5f * (1f - fly) - 90f * fly) * density
            val s = 1f - 0.45f * fly
            scaleX = (1f - 0.05f * r * (1f - fly)) * s
            scaleY = (1f + 0.1f * r * (1f - fly)) * s
            alpha = 1f - seg(t, 0.7f, 0.82f)
        },
    ) { Dots(1f - seg(open, 0f, 0.35f)); Box(Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) }) { CardLines() } }
    Finger(130f, 50f + pull, if (t in 0.4f..0.62f) 1f else 0f, visible(t, 0.34f, 0.66f))
    Text(
        "✓ GELESEN", color = Fg, fontFamily = FontFamily.Monospace, fontSize = 13.sp,
        modifier = Modifier.align(Alignment.TopCenter).offset(y = 28.dp).graphicsLayer { alpha = pulse(t, 0.76f, 0.84f, 0.94f) },
    )
}

@Composable
private fun DemoSwipe(t: Float) = Phone(t, "ZUR SEITE WISCHEN") {
    val open = springy(seg(t, 0.04f, 0.28f))
    val drag = eio(seg(t, 0.4f, 0.58f))
    val fly = eio(seg(t, 0.6f, 0.74f))
    val tx = drag * 90f + fly * 190f
    TopPill(
        mix(112f, 232f, open), mix(26f, 84f, open),
        modifier = Modifier.graphicsLayer {
            translationX = tx * density
            rotationZ = tx / 232f * 9f
            alpha = 1f - seg(t, 0.62f, 0.76f)
        },
    ) { Dots(1f - seg(open, 0f, 0.35f)); Box(Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) }) { CardLines() } }
    Finger(130f + drag * 90f, 56f, if (t in 0.38f..0.6f) 1f else 0f, visible(t, 0.32f, 0.64f))
}

@Composable
private fun DemoStack(t: Float) = Phone(t, "OBERSTE WEGWISCHEN") {
    val open = springy(seg(t, 0.04f, 0.26f))
    val drag = eio(seg(t, 0.3f, 0.46f))
    val fly = eio(seg(t, 0.48f, 0.62f))
    val promo = springy(seg(t, 0.5f, 0.82f))
    val w = mix(112f, 232f, open)
    val h = mix(26f, 78f, open)
    // Karte 3 und 2 hinten, Karte 1 vorn
    TopPill(
        w, h, 16f,
        Modifier.graphicsLayer { translationY = mix(18f, 9f, promo) * density; val s = mix(0.9f, 0.95f, promo); scaleX = s; scaleY = s },
    ) { Box(Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) }) { CardLines() } }
    TopPill(
        w, h, 16f,
        Modifier.graphicsLayer { translationY = mix(9f, 0f, promo) * density; val s = mix(0.95f, 1f, promo); scaleX = s; scaleY = s },
    ) { Box(Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) }) { CardLines() } }
    val tx = drag * 80f + fly * 190f
    TopPill(
        w, h, 16f,
        Modifier.graphicsLayer {
            translationX = tx * density
            rotationZ = tx / 232f * 9f
            alpha = 1f - seg(t, 0.52f, 0.64f)
        },
    ) { Box(Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) }) { CardLines() } }
    Finger(130f + drag * 80f, 56f, if (t in 0.28f..0.48f) 1f else 0f, visible(t, 0.22f, 0.52f))
}

@Composable
private fun DemoMusic(t: Float) = Phone(t, "LINKS / RECHTS ZIEHEN") {
    val r = eio(seg(t, 0.3f, 0.5f))
    val q = seg(t, 0.52f, 0.92f)
    val stretch = if (t < 0.52f) r else exp(-5f * q) * cos(16f * q)
    val next = t >= 0.52f
    TopPill(
        220f, 44f,
        modifier = Modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0f, 0.5f)
            scaleX = 1f + 0.08f * stretch
            scaleY = 1f - 0.05f * stretch
            translationX = 0.04f * 220f * stretch * density
        },
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(if (next) Color(0xFF3B82F6) else NothingRed))
            Spacer(Modifier.width(10.dp))
            Text(if (next) "Nächster Song" else "Dein Song", color = Fg, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(100.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(16.dp)) {
                repeat(3) { i ->
                    Box(Modifier.size(3.dp, (5f + 10f * abs(sin(t * 28f + i * 1.7f))).dp).clip(RoundedCornerShape(50)).background(Fg))
                }
            }
        }
    }
    Finger(95f + r * 90f, 38f, if (t in 0.28f..0.52f) 1f else 0f, visible(t, 0.22f, 0.56f))
}

@Composable
private fun DemoPanel(t: Float, hold: Boolean) = Phone(t, if (hold) "GEDRÜCKT HALTEN" else "1× TIPPEN (PILLE LEER)") {
    val o0 = if (hold) 0.42f else 0.26f
    val open = if (t < 0.88f) springy(seg(t, o0, o0 + 0.28f)) else 1f - eio(seg(t, 0.88f, 0.97f))
    val squeeze = if (hold) 1f - 0.06f * pulse(t, 0.12f, 0.2f, 0.42f) else 1f
    TopPill(
        mix(112f, 232f, open), mix(26f, 150f, open),
        modifier = Modifier.graphicsLayer { scaleX = squeeze; scaleY = squeeze },
    ) {
        Dots(1f - seg(open, 0f, 0.35f))
        Column(
            Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.9f) },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(2) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(3) { col ->
                        val i = row * 3 + col
                        val p = springy(seg(t, o0 + 0.13f + 0.035f * i, o0 + 0.32f + 0.035f * i))
                        Box(
                            Modifier.size(38.dp)
                                .graphicsLayer { scaleX = p; scaleY = p }
                                .clip(CircleShape)
                                .background(if (i == 0) NothingRed else Color(0xFF1C1C21))
                                .border(1.dp, Color(0xFF3A3A40), CircleShape),
                        )
                    }
                }
            }
        }
    }
    val ring = seg(t, 0.12f, 0.42f)
    if (hold && t in 0.1f..0.46f) Canvas(Modifier.offset((130f - 30f).dp, (29f - 30f).dp).size(60.dp)) {
        drawArc(
            Color.White.copy(alpha = 0.85f), -90f, 360f * ring, false,
            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()), size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
            style = Stroke(3.5.dp.toPx()),
        )
    }
    if (hold) Finger(130f, 29f, if (t in 0.1f..0.44f) 1f else 0f, visible(t, 0.06f, 0.48f))
    else Finger(130f, 29f, pulse(t, 0.14f, 0.2f, 0.27f), visible(t, 0.08f, 0.34f))
}

@Composable
private fun DemoDoubleTap(t: Float) = Phone(t, "2× SCHNELL TIPPEN") {
    val flash = maxOf(pulse(t, 0.14f, 0.18f, 0.24f), pulse(t, 0.28f, 0.32f, 0.38f))
    val open = if (t < 0.85f) springy(seg(t, 0.42f, 0.62f)) else 1f - eio(seg(t, 0.85f, 0.95f))
    TopPill(mix(112f, 190f, open), mix(26f, 34f, open)) {
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.22f * flash)))
        Dots(1f - seg(open, 0f, 0.35f))
        Text(
            "Taschenlampe an", color = Fg, fontSize = 12.sp, maxLines = 1,
            modifier = Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) },
        )
    }
    Finger(130f, 29f, maxOf(pulse(t, 0.14f, 0.18f, 0.24f), pulse(t, 0.28f, 0.32f, 0.38f)), visible(t, 0.08f, 0.42f))
}

@Composable
private fun DemoPrinter(t: Float) = Phone(t, "ERSCHEINT VON SELBST") {
    val open = springy(seg(t, 0.06f, 0.3f))
    val prog = seg(t, 0.45f, 0.9f)
    TopPill(mix(112f, 236f, open), mix(26f, 96f, open)) {
        Dots(1f - seg(open, 0f, 0.35f))
        Row(Modifier.graphicsLayer { alpha = seg(open, 0.5f, 0.95f) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(46.dp)) {
                val k = size.width / 100f
                val st = Stroke(5f * k)
                drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(12f * k, 8f * k), Size(76f * k, 80f * k), androidx.compose.ui.geometry.CornerRadius(8f * k), style = st)
                drawLine(Color.White, Offset(24f * k, 76f * k), Offset(76f * k, 76f * k), 5f * k)
                val bh = 42f * k * prog
                if (bh > 0.5f) drawRoundRect(Color(0xFFD71921), Offset(38f * k, 73f * k - bh), Size(24f * k, bh), androidx.compose.ui.geometry.CornerRadius(2f * k))
                val gy = (66f * k - bh - 4f * k).coerceAtLeast(20f * k)
                drawLine(Color.White, Offset(12f * k, gy), Offset(88f * k, gy), 4f * k)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.width(150.dp)) {
                Text("3D-DRUCKER", color = Color(0xFF8A8A90), fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = 1.sp)
                Text(
                    if (t < 0.45f) "Bett heizt auf  ${(25 + 35 * seg(t, 0.3f, 0.45f)).toInt()}°" else "Druckt  ${(100 * prog).toInt()}%",
                    color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF2A2A2F))) {
                    Box(Modifier.fillMaxWidth(prog).height(2.dp).background(NothingRed))
                }
            }
        }
    }
}

@Composable
private fun DemoDone(t: Float) = Phone(t) {
    val open = springy(seg(t, 0.15f, 0.45f)) * (1f - eio(seg(t, 0.8f, 0.92f)))
    TopPill(mix(112f, 170f, open), mix(26f, 40f, open)) {
        Text("✓", color = NothingRed, fontSize = (14f + 8f * open).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DemoApp(t: Float) = Phone(t, "Island · Kreismenü · Einstellungen") {
    Box(Modifier.offset(20.dp, 28.dp)) { Bar(96f, 9f, Color(0xFFF2F2F2)) }
    val pos = listOf(20f to 58f, 134f to 58f, 20f to 142f, 134f to 142f)
    pos.forEachIndexed { i, (x, y) ->
        val a = pulse(t, 0.10f + 0.11f * i, 0.17f + 0.11f * i, 0.30f + 0.11f * i)
        Box(Modifier.offset(x.dp, y.dp).size(106.dp, 76.dp).clip(RoundedCornerShape(18.dp)).background(lerp(Color(0xFF16161A), Color(0xFF30303A), a)))
    }
    Box(Modifier.offset(20.dp, 250.dp).size(170.dp, 36.dp).clip(CircleShape).background(Color(0xFF16161A)))
    val slide = eio(seg(t, 0.55f, 0.72f))
    Box(Modifier.offset((24f + 80f * slide).dp, 254.dp).size(82.dp, 28.dp).clip(CircleShape).background(Color.White))
    val g = pulse(t, 0.8f, 0.86f, 0.97f)
    Box(Modifier.offset(198.dp, 250.dp).size(36.dp).clip(CircleShape).background(lerp(Color(0xFF16161A), Color.White, g)))
}

@Composable
private fun DemoPie(t: Float) = Phone(t, "Vom Rand ziehen") {
    val cx = 252f
    val cy = 180f
    val open = seg(t, 0.12f, 0.5f)
    Box(Modifier.offset((cx - 4f).dp, (cy - 24f).dp).size(4.dp, 48.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF6A6A72)))
    for (i in 0 until 5) {
        val ang = (115.0 + i * 32.5) * (PI / 180.0)
        val s = springy(seg(open, i * 0.12f, i * 0.12f + 0.5f))
        val x = cx + (84.0 * cos(ang)).toFloat()
        val y = cy + (84.0 * sin(ang)).toFloat()
        val hot = if (i == 2) pulse(t, 0.55f, 0.62f, 0.9f) else 0f
        Box(
            Modifier.offset((x - 18f).dp, (y - 18f).dp).size(36.dp)
                .graphicsLayer { scaleX = s; scaleY = s }
                .clip(RoundedCornerShape(11.dp))
                .background(lerp(Color(0xFF1E1E24), Color.White, hot)),
        )
    }
    val mv = eio(seg(t, 0.35f, 0.62f))
    Finger(mix(cx, cx - 84f, mv), cy, seg(t, 0.05f, 0.12f) * (1f - seg(t, 0.85f, 0.92f)), visible(t, 0.04f, 0.96f))
}

// ------------------------------------------------------------------ Gerüst

private val STEPS = listOf(
    TutorialStep("Willkommen", "Die App hat drei Bereiche: Island, Kreismenü und Einstellungen. Unten wechselst du, das Zahnrad öffnet die Einstellungen. Auf der Island-Seite öffnest du eine Kachel mit einem Tipp.") { DemoApp(it) },
    TutorialStep("Tippen", "Tippe auf die kleine Pille, um sie aufzuklappen. Noch einmal tippen schließt sie wieder.") { DemoTap(it) },
    TutorialStep("Meldungen", "Zieh eine Meldung nach unten: Sie fliegt zur Kamera und ist als gelesen markiert.") { DemoPullDown(it) },
    TutorialStep("Wegwischen", "Wisch eine große Meldung zur Seite, dann verschwindet sie.") { DemoSwipe(it) },
    TutorialStep("Stapel", "Mehrere Meldungen liegen übereinander. Wisch die oberste weg, die nächste rückt mit Schwung nach.") { DemoStack(it) },
    TutorialStep("Musik", "Zieh die Pille nach links oder rechts, um den Song zu wechseln. In der großen Ansicht zeigt die Taste „Text“ den Songtext.") { DemoMusic(it) },
    TutorialStep("Kreismenü", "Zieh vom Bildschirmrand, um das Kreismenü zu öffnen. Lass auf einer Kachel los, um sie auszulösen. Ordner öffnen sich, wenn du weiter nach außen ziehst. Die Regler am Rand stellen Lautstärke und Helligkeit ein.") { DemoPie(it) },
    TutorialStep("Schnellpanel", "Zeigt die kleine Pille gerade nichts an (nur Punkte), öffnet schon ein einfaches Tippen das Schnellpanel mit Taschenlampe, Song erkennen und mehr.", demo = { DemoPanel(it, false) }),
    TutorialStep("Schnellpanel halten", "Zeigt die Pille etwas an, zum Beispiel Musik oder eine Meldung, halte sie gedrückt. Dann geht das Schnellpanel auf.", demo = { DemoPanel(it, true) }),
    TutorialStep("Doppeltippen", "Tippe zweimal schnell auf die Pille, um eine Aktion auszulösen. Welche, stellst du unter Gesten ein.") { DemoDoubleTap(it) },
    TutorialStep("Verbindungen", "Zeig deinen 3D-Druck, Smart-Home-Geräte und erkannte Songs. Einrichten kannst du das unter Verbindungen.") { DemoPrinter(it) },
    TutorialStep("Bereit", "Das war's. Du findest dieses Tutorial jederzeit unter Einstellungen → App.", demo = { DemoDone(it) }),
)

@Composable
private fun StepContent(step: TutorialStep) {
    val inf = rememberInfiniteTransition(label = "tut")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(5600, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        if (step.settings != null) {
            Spacer(Modifier.height(4.dp))
        } else step.demo(t)
        Spacer(Modifier.height(if (step.settings != null) 6.dp else 26.dp))
        Text(step.title, color = Fg, fontFamily = DotoFont, fontSize = 30.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            step.body, color = Color(0xFF9A9AA2), fontSize = 16.sp, lineHeight = 24.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 36.dp),
        )
        step.settings?.let { Spacer(Modifier.height(14.dp)); it() }
    }
}

/** Tutorial im Stil von Stories: Fortschrittsbalken oben, Tippen = weiter, links tippen = zurück, Halten = Pause. */
@Composable
fun TutorialDialog(onClose: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var dir by remember { mutableIntStateOf(1) }
    var paused by remember { mutableStateOf(false) }
    var snapped by remember { mutableIntStateOf(-1) }
    val prog = remember { Animatable(0f) }
    val last = STEPS.lastIndex
    fun go(to: Int) {
        if (to < 0) return
        if (to > last) { onClose(); return }
        dir = if (to > step) 1 else -1
        step = to
    }
    LaunchedEffect(step, paused) {
        if (snapped != step) { prog.snapTo(0f); snapped = step }
        if (STEPS[step].settings != null) { prog.snapTo(1f); return@LaunchedEffect }
        if (!paused) {
            val rest = ((1f - prog.value) * stepMs(STEPS[step])).toInt().coerceAtLeast(1)
            prog.animateTo(1f, tween(rest, easing = LinearEasing))
            if (step < last) go(step + 1)
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF050506))) {
            Box(
                Modifier.fillMaxSize().pointerInput(step) {
                    detectTapGestures(
                        onPress = { paused = true; tryAwaitRelease(); paused = false },
                        onTap = { o -> if (o.x < size.width * 0.3f) go(step - 1) else go(step + 1) },
                    )
                },
            )
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    STEPS.indices.forEach { i ->
                        Box(
                            Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(Color(0xFF2A2A30))
                                .drawBehind {
                                    val f = if (i < step) 1f else if (i == step) prog.value else 0f
                                    drawRect(Color.White, size = Size(size.width * f, size.height))
                                },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.End) {
                    Text(
                        "✕", color = Color(0xFFA0A0A8), fontSize = 20.sp,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(380)) + slideInHorizontally(tween(460, easing = FastOutSlowInEasing)) { it / 6 * dir },
                                initialContentExit = fadeOut(tween(200)) + slideOutHorizontally(tween(460, easing = FastOutSlowInEasing)) { -it / 6 * dir },
                            )
                        },
                        label = "tutStep",
                    ) { s -> StepContent(STEPS[s]) }
                }
                Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
                    if (step == last || STEPS[step].settings != null) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(Color.White).clickable { if (step == last) onClose() else go(step + 1) }
                                .padding(horizontal = 40.dp, vertical = 15.dp),
                        ) { Text(if (step == last) "Los geht's" else "Weiter", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
                    } else Text(
                        "Tippen: weiter  ·  links tippen: zurück  ·  halten: Pause",
                        color = Color(0xFF5E5E66), fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
