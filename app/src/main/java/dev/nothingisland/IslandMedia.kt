package dev.nothingisland

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

internal fun mediaTime(ms: Long): String {
    val t = ms.coerceAtLeast(0) / 1000
    return if (t >= 3600) String.format(java.util.Locale.ROOT, "%d:%02d:%02d", t / 3600, (t % 3600) / 60, t % 60)
    else String.format(java.util.Locale.ROOT, "%d:%02d", t / 60, t % 60)
}

internal enum class TransportIcon { PLAY, PAUSE, PREV, NEXT }

@Composable
internal fun TransportButton(kind: TransportIcon, sc: Float, big: Boolean, onClick: () -> Unit) {
    val d = (if (big) 52f else 40f) * sc
    val nudge = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    // Play/Pause: Symbol dreht und poppt beim Wechsel. Vor/Zurück: Symbol schnippt in Richtung.
    var firstKind by remember { mutableStateOf(true) }
    LaunchedEffect(kind) {
        if (firstKind) { firstKind = false; return@LaunchedEffect }
        if (kind == TransportIcon.PLAY || kind == TransportIcon.PAUSE) {
            pop.snapTo(0f)
            pop.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 500f))
        }
    }
    Box(
        modifier = Modifier
            .size(d.dp)
            .bounceClick({
                if (kind == TransportIcon.NEXT || kind == TransportIcon.PREV) scope.launch {
                    nudge.snapTo(if (kind == TransportIcon.NEXT) 1f else -1f)
                    nudge.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 380f))
                }
                onClick()
            })
            .clip(CircleShape)
            .background(if (big) Fg else ButtonBg),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (big) Bg else Fg
        Canvas(
            Modifier.size((d * 0.42f).dp).graphicsLayer {
                translationX = nudge.value * d * 0.22f * density
                if (kind == TransportIcon.PLAY || kind == TransportIcon.PAUSE) {
                    val p = pop.value
                    scaleX = 0.8f + 0.2f * p; scaleY = 0.8f + 0.2f * p
                }
            },
        ) {
            val w = size.width
            val h = size.height
            when (kind) {
                TransportIcon.PLAY -> drawPath(
                    Path().apply { moveTo(w * 0.15f, 0f); lineTo(w, h / 2f); lineTo(w * 0.15f, h); close() }, tint,
                )
                TransportIcon.PAUSE -> {
                    drawRect(tint, Offset(w * 0.1f, 0f), androidx.compose.ui.geometry.Size(w * 0.30f, h))
                    drawRect(tint, Offset(w * 0.6f, 0f), androidx.compose.ui.geometry.Size(w * 0.30f, h))
                }
                TransportIcon.NEXT -> {
                    drawPath(Path().apply { moveTo(0f, 0f); lineTo(w * 0.78f, h / 2f); lineTo(0f, h); close() }, tint)
                    drawRect(tint, Offset(w * 0.82f, 0f), androidx.compose.ui.geometry.Size(w * 0.18f, h))
                }
                TransportIcon.PREV -> {
                    drawPath(Path().apply { moveTo(w, 0f); lineTo(w * 0.22f, h / 2f); lineTo(w, h); close() }, tint)
                    drawRect(tint, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w * 0.18f, h))
                }
            }
        }
    }
}

@Composable
internal fun SeekButton(label: String, sc: Float, onClick: () -> Unit) {
    val nudge = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dir = if (label.startsWith("-") || label.startsWith("«")) -1f else 1f
    Box(
        modifier = Modifier
            .size((38f * sc).dp)
            .bounceClick({
                scope.launch {
                    nudge.snapTo(dir)
                    nudge.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 380f))
                }
                onClick()
            })
            .clip(CircleShape)
            .background(ButtonBg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = Fg, fontFamily = Mono, fontSize = (11f * sc).sp,
            modifier = Modifier.graphicsLayer { translationX = nudge.value * 7.dp.toPx() },
        )
    }
}

/** Aufgeklappte Musik: Cover, Titel, Fortschritt mit Zeiten (zum Spulen antippen) und Steuerung. */
@Composable
internal fun MediaExpanded(
    e: IslandEvent,
    count: Int,
    index: Int,
    sc: Float,
    onCycle: () -> Unit,
    onAction: () -> Unit,
    showSeek: Boolean,
    eq: Boolean,
    modifier: Modifier,
    tall: Boolean = false,
) {
    val mc = e.media ?: return
    // Titelwechsel: Cover blendet über, Text gleitet seitlich aus und ein (nur bei neuem Titel).
    var track by remember { mutableStateOf(Triple(e.title, e.text, e.art)) }
    if (track.first != e.title || (track.third == null && e.art != null)) track = Triple(e.title, e.text, e.art)
    val seekPulse = remember { Animatable(0f) }
    val seekScope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    // Anzeigeposition merken: Beim Pausieren/Weiterspielen liefern manche Player eine leicht abweichende Position.
    // Dann behalten wir die gerade angezeigte Stelle, damit der Balken nicht springt.
    val shownPos = remember { longArrayOf(-1L) }
    val lastPlaying = remember { booleanArrayOf(e.playing) }
    var base by remember(e.positionMs, e.positionStamp) {
        val transition = lastPlaying[0] != e.playing
        lastPlaying[0] = e.playing
        val fresh = e.positionMs to e.positionStamp
        val keep = transition && shownPos[0] >= 0 && e.positionMs >= 0 &&
            kotlin.math.abs(shownPos[0] - (e.positionMs + if (e.playing) (SystemClock.elapsedRealtime() - e.positionStamp) else 0L)) < 3000L
        mutableStateOf(if (keep) shownPos[0] to SystemClock.elapsedRealtime() else fresh)
    }
    val screenOnM by IslandBus.screenOn.collectAsState()
    val lowM by IslandBus.lowPower.collectAsState()
    LaunchedEffect(e.playing, screenOnM) {
        now = SystemClock.elapsedRealtime()
        while (e.playing && screenOnM) {
            delay(if (lowM) 1000L else if (Lyrics.enabled) 250L else 500L)
            now = SystemClock.elapsedRealtime()
        }
    }
    val dur = e.durationMs
    val raw = if (base.first < 0) 0L else base.first + (if (e.playing) (now - base.second) else 0L)
    val pos = if (dur > 0) raw.coerceIn(0L, dur) else raw.coerceAtLeast(0L)
    shownPos[0] = pos
    // Liedtext: erst abrufen, wenn die Taste an ist (sendet Titel/Interpret an lrclib.net).
    val lyricsOn = Lyrics.enabled
    val lyricsState by produceState<LyricsState>(LyricsState.Loading, e.title, e.text, lyricsOn) {
        if (!lyricsOn) return@produceState
        value = LyricsState.Loading
        val md = mc.metadata
        val title = md?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE) ?: e.title
        val artist = md?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: e.text
        val album = md?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val secs = ((md?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L).takeIf { it > 0 } ?: e.durationMs).toInt() / 1000
        value = Lyrics.fetch(artist, title, album, secs)
    }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val frac = dragFrac ?: if (dur > 0) pos.toFloat() / dur else 0f
    // Fortschritt gleitet zwischen den Updates (alle 0,25–1 s) linear weiter, statt zu springen.
    val tickMs = if (lowM) 1000 else if (Lyrics.enabled) 250 else 500
    val lastFrac = remember { floatArrayOf(frac) }
    val fracSpec: androidx.compose.animation.core.AnimationSpec<Float> =
        if (dragFrac != null || !e.playing || kotlin.math.abs(frac - lastFrac[0]) > 0.02f) tween(160, easing = FastOutSlowInEasing)
        else tween(tickMs + 40, easing = LinearEasing)
    val fracShown by animateFloatAsState(frac, fracSpec, label = "seekFrac")
    SideEffect { lastFrac[0] = frac }

    // Leuchten unten: Farbe vom Cover (oder Akzent), wechselt beim Songwechsel weich und atmet langsam.
    val glowMode = IslandBus.settings.collectAsState().value.mediaGlow
    val coverCol by produceState<Color?>(null, track.third) {
        value = track.third?.let { withContext(Dispatchers.Default) { coverColor(it) } }
    }
    val accent = NothingRed
    val glowTarget = if (glowMode == 0) (coverCol ?: accent) else accent
    // Erst anzeigen, wenn die Cover-Farbe feststeht (sonst erst Akzentfarbe, dann Umblenden). Beim Öffnen fährt die Welle weich ein.
    val glowReady = glowMode != 0 || track.third == null || coverCol != null
    val glowColorA = remember { androidx.compose.animation.Animatable(glowTarget) }
    val glowSeen = remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(glowTarget, glowReady) {
        if (!glowReady) return@LaunchedEffect
        if (!glowSeen.value) { glowSeen.value = true; glowColorA.snapTo(glowTarget) }
        else glowColorA.animateTo(glowTarget, tween(900, easing = FastOutSlowInEasing))
    }
    val glowColor = glowColorA.value
    val intro = remember { Animatable(0f) }
    LaunchedEffect(glowReady) {
        if (glowReady) { kotlinx.coroutines.delay(40); intro.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
    }
    val glowOn by animateFloatAsState(if (glowMode == 2) 0f else if (e.playing) 1f else 0.55f, tween(600), label = "mglowA")
    val glowSync = IslandBus.settings.collectAsState().value.mediaGlowSync
    val glowAnim = e.playing && screenOnM && (!lowM || IslandBus.settings.collectAsState().value.lpWave) && glowMode != 2
    val glowCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.DisposableEffect(glowSync && glowAnim) {
        if (glowSync && glowAnim) AudioLevel.start(glowCtx)
        onDispose { AudioLevel.stop() }
    }
    // Wellenphase: läuft nur bei Musik und bremst beim Pausieren weich ab, startet beim Weiterspielen weich (kein Sprung).
    val waveSpeed = remember { Animatable(0f) }
    val wavePhase = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(glowAnim) {
        launch { waveSpeed.animateTo(if (glowAnim) 1f else 0f, tween(900, easing = FastOutSlowInEasing)) }
        var last = 0L
        while (glowAnim || waveSpeed.value > 0.01f) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) wavePhase.floatValue += (now - last) / 1e9f * (2f * Math.PI.toFloat() / 6.5f) * waveSpeed.value
                last = now
            }
        }
    }
    Column(
        modifier = modifier
            .drawBehind {
                val iv = intro.value
                if (glowOn <= 0.01f || iv <= 0.01f) return@drawBehind
                val ph = wavePhase.floatValue
                val sp = waveSpeed.value
                // Stärke: mit der Musik (Pegel) oder ruhig atmend
                val lvl = if (glowSync && glowAnim) AudioLevel.level else 0f
                val power = if (glowSync && glowAnim) 0.5f + 0.75f * lvl else 0.82f + 0.18f * kotlin.math.sin(ph) * sp
                val c = glowColor
                val w = size.width
                val h = size.height
                val a = glowOn * power * iv
                // Band über die ganze Breite bis in die Ecken (kein dunkler Rand), nur im unteren Fünftel
                drawRect(
                    Brush.verticalGradient(0.78f to Color.Transparent, 1f to c.copy(alpha = (0.5f * a).coerceAtMost(1f))),
                )
                // Wellen: vier Schichten, in der Mitte höher als an den Rändern; weiche Verläufe, damit die Schichten ineinander übergehen
                val amp = h * (0.12f + 0.08f * lvl) * (0.15f + 0.85f * sp) * (0.25f + 0.75f * iv)
                val c2c = androidx.compose.ui.graphics.lerp(c, Color.White, 0.08f)
                val flat = 0.55f + 0.45f * sp
                val twoPi = 2f * Math.PI.toFloat()
                fun wave(base: Float, ampl: Float, cycles: Float, phase: Float, col: Color, alpha: Float) {
                    val n = 40
                    val ys = FloatArray(n + 1)
                    var top = h
                    for (i in 0..n) {
                        val u = i.toFloat() / n
                        val s = kotlin.math.sin(Math.PI.toFloat() * u)
                        val bell = s * s
                        val y = h - base * flat * (0.55f + 1.4f * bell) - ampl * (0.5f + 1.2f * bell) * kotlin.math.sin(twoPi * cycles * u + phase)
                        ys[i] = y
                        if (y < top) top = y
                    }
                    val path = androidx.compose.ui.graphics.Path()
                    path.moveTo(0f, h)
                    for (i in 0..n) path.lineTo(w * i / n, ys[i])
                    path.lineTo(w, h)
                    path.close()
                    val col0 = col.copy(alpha = 0f)
                    drawPath(
                        path,
                        Brush.verticalGradient(
                            0f to col0,
                            0.3f to col.copy(alpha = (0.1f * alpha * a).coerceAtMost(1f)),
                            0.65f to col.copy(alpha = (0.45f * alpha * a).coerceAtMost(1f)),
                            1f to col.copy(alpha = (alpha * a).coerceAtMost(1f)),
                            startY = top - 8f,
                            endY = h,
                        ),
                    )
                }
                wave(h * 0.22f, amp * 1.0f, 1f, ph + 2f, c, 0.42f)
                wave(h * 0.17f, amp * 0.85f, 2f, -ph * 2f + 1f, c2c, 0.36f)
                wave(h * 0.12f, amp * 0.7f, 1f, ph, c, 0.38f)
                wave(h * 0.07f, amp * 0.5f, 3f, -ph * 3f, c2c, 0.3f)
            }
            .padding(horizontal = (18f * sc).dp, vertical = (12f * sc).dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        FlexRow(tall) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size((50f * sc).dp).clip(RoundedCornerShape((12f * sc).dp)).background(ButtonBg),
            ) {
                AnimatedContent(
                    targetState = track.third,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(320)) + scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 1.15f),
                            initialContentExit = fadeOut(tween(320)),
                            sizeTransform = SizeTransform(clip = false) { _, _ -> snap<IntSize>() },
                        )
                    },
                    label = "art",
                ) { art ->
                    if (art != null) {
                        Image(
                            bitmap = art,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        DotRing(Modifier.fillMaxSize())
                        e.icon?.let {
                            Image(
                                bitmap = it, contentDescription = null,
                                colorFilter = ColorFilter.tint(Fg),
                                modifier = Modifier.size((20f * sc).dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width((12f * sc).dp))
            Box(modifier = Modifier.grow().clipToBounds()) {
                // Wechsel zwischen Titel und Liedtext: gefedert ein- und ausblenden.
                AnimatedContent(
                    targetState = lyricsOn,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(220, delayMillis = 60)) +
                                scaleIn(spring<Float>(dampingRatio = 0.6f, stiffness = 500f), initialScale = 0.85f) +
                                slideInVertically(spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.65f, stiffness = 500f)) { it / 2 },
                            initialContentExit = fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 0.9f),
                            sizeTransform = SizeTransform(clip = false) { _, _ -> snap<IntSize>() },
                        )
                    },
                    label = "lyricsSwitch",
                ) { showLyrics -> if (showLyrics) LyricsView(lyricsState, pos, sc) else AnimatedContent(
                    targetState = track.first to track.second,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(260, delayMillis = 60)),
                            initialContentExit = slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 3 } + fadeOut(tween(160)),
                            sizeTransform = SizeTransform(clip = false) { _, _ -> snap<IntSize>() },
                        )
                    },
                    label = "track",
                ) { (title, text) ->
                    Column(Modifier.fillMaxWidth()) {
                        AppLabel(e.app, sc)
                        Text(
                            text = title, color = Fg, fontSize = (14f * sc).sp,
                            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (text.isNotBlank()) {
                            Text(
                                text = text, color = TextGray, fontSize = (12f * sc).sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } }
            }
            if (eq) Equalizer(e.playing, sc)
            Text(
                text = "TEXT",
                color = if (lyricsOn) OnAccent else AccentText,
                fontFamily = Mono,
                fontSize = (10f * sc).sp,
                modifier = Modifier
                    .bounceClick(onClick = { Lyrics.enabled = !Lyrics.enabled; onAction() })
                    .clip(RoundedCornerShape(50))
                    .background(if (lyricsOn) NothingRed else ButtonBg)
                    .padding(horizontal = (8f * sc).dp, vertical = (5f * sc).dp),
            )
            if (count > 1) {
                Text(
                    text = "${index + 1}/$count",
                    color = AccentText,
                    fontFamily = Mono,
                    fontSize = (11f * sc).sp,
                    modifier = Modifier
                        .bounceClick(onCycle)
                        .clip(RoundedCornerShape(50))
                        .padding(horizontal = (8f * sc).dp, vertical = (6f * sc).dp),
                )
            }
        }

        MediaGroup(tall, sc) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(mediaTime(pos), color = TextGray, fontFamily = Mono, fontSize = (10f * sc).sp)
            Spacer(Modifier.width((8f * sc).dp))
            Box(
                Modifier
                    .weight(1f)
                    .height((22f * sc).dp)
                    .pointerInput(mc, dur) {
                        if (dur <= 0) return@pointerInput
                        // Ziehen am Strich spult, ohne die große Bubble zu schließen.
                        detectHorizontalDragGestures(
                            onDragStart = { o ->
                                dragFrac = (o.x / size.width).coerceIn(0f, 1f)
                                onAction()
                            },
                            onDragEnd = {
                                dragFrac?.let { f ->
                                    val target = f * dur
                                    runCatching { mc.transportControls.seekTo(target.toLong()) }
                                    base = target.toLong() to SystemClock.elapsedRealtime()
                                    now = SystemClock.elapsedRealtime()
                                }
                                dragFrac = null
                            },
                            onDragCancel = { dragFrac = null },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                dragFrac = (change.position.x / size.width).coerceIn(0f, 1f)
                                onAction()
                            },
                        )
                    }
                    .pointerInput(mc, dur) {
                        if (dur <= 0) return@pointerInput
                        detectTapGestures { o ->
                            val target = (o.x / size.width).coerceIn(0f, 1f) * dur
                            runCatching { mc.transportControls.seekTo(target.toLong()) }
                            base = target.toLong() to SystemClock.elapsedRealtime()
                            now = SystemClock.elapsedRealtime()
                            seekScope.launch {
                                seekPulse.snapTo(1f)
                                seekPulse.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 300f))
                            }
                            onAction()
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                val barH = ((3f + 4f * seekPulse.value) * sc).dp
                val thumbH by animateDpAsState(((if (dragFrac != null) 18f else 13f) * sc).dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "thumb")
                WavyBar(
                    fraction = if (dragFrac != null) frac else fracShown,
                    modifier = Modifier.fillMaxSize(),
                    stroke = barH, amp = (2f * sc).dp, wavelength = (30f * sc).dp,
                    color = NothingRed, track = DotGray, wavy = e.playing,
                    thumbHeight = thumbH, thumbWidth = (3f * sc).dp, thumbColor = Fg,
                )
            }
            Spacer(Modifier.width((8f * sc).dp))
            Text(
                if (dur > 0) mediaTime(dur) else "--:--",
                color = TextGray, fontFamily = Mono, fontSize = (10f * sc).sp,
            )
        }

        // Spulen-Tasten (Podcast & Co.): aus den Aktionen der Benachrichtigung erkannt ("15 Sekunden ...").
        val secRe = remember { Regex("(\\d{1,3})\\s*(sek|sec|s\\b)", RegexOption.IGNORE_CASE) }
        val backWords = remember { listOf("zurück", "zurueck", "back", "rewind", "rück", "replay", "rev") }
        val seekActs = if (showSeek) e.actions.filter { secRe.containsMatchIn(it.title) } else emptyList()
        val backAct = seekActs.firstOrNull { a -> backWords.any { it in a.title.lowercase() } }
        val fwdAct = seekActs.firstOrNull { it !== backAct }
        val fallback = showSeek && seekActs.isEmpty() && e.canSkipSeconds
        // Ohne erkennbare Sekundenzahl (z. B. ArchiveTune) kein erfundener Wert, nur Pfeile.
        val backLabel = backAct?.let { secRe.find(it.title)?.groupValues?.get(1) }?.let { "-$it" } ?: "«"
        val fwdLabel = fwdAct?.let { secRe.find(it.title)?.groupValues?.get(1) }?.let { "+$it" } ?: "»"
        val showBack = backAct != null || fallback
        val showFwd = fwdAct != null || fallback
        val backBtn: @Composable () -> Unit = {
            if (showBack) SeekButton(backLabel, sc) {
                if (backAct != null) backAct.intent?.let { runCatching { it.send() } }
                else runCatching { mc.transportControls.rewind() }
                onAction()
            }
        }
        val prevBtn: @Composable () -> Unit = {
            TransportButton(TransportIcon.PREV, sc, false) {
                runCatching { mc.transportControls.skipToPrevious() }; onAction()
            }
        }
        val playBtn: @Composable () -> Unit = {
            TransportButton(if (e.playing) TransportIcon.PAUSE else TransportIcon.PLAY, sc, true) {
                runCatching { if (e.playing) mc.transportControls.pause() else mc.transportControls.play() }
                onAction()
            }
        }
        val nextBtn: @Composable () -> Unit = {
            TransportButton(TransportIcon.NEXT, sc, false) {
                runCatching { mc.transportControls.skipToNext() }; onAction()
            }
        }
        val fwdBtn: @Composable () -> Unit = {
            if (showFwd) SeekButton(fwdLabel, sc) {
                if (fwdAct != null) fwdAct.intent?.let { runCatching { it.send() } }
                else runCatching { mc.transportControls.fastForward() }
                onAction()
            }
        }
        if (tall) {
            // Schmaler, hoher Rahmen (Querformat): Hauptreihe aus Zurück, Pause, Weiter; Spulen-Tasten als gleichmäßige zweite Reihe darunter.
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy((10f * sc).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((10f * sc).dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) { prevBtn(); playBtn(); nextBtn() }
                if (showBack || showFwd) Row(
                    horizontalArrangement = Arrangement.spacedBy((14f * sc).dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) { backBtn(); fwdBtn() }
            }
        } else WrapRow(false, (14f * sc).dp) { backBtn(); prevBtn(); playBtn(); nextBtn(); fwdBtn() }
        } // MediaGroup
    }
}

/** Im hohen, schmalen Rahmen (Querformat) gehören Zeitleiste und Tasten zusammen nach unten; sonst unverändert. */
@Composable
private fun MediaGroup(tall: Boolean, sc: Float, content: @Composable () -> Unit) {
    if (tall) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((10f * sc).dp)) { content() }
    else content()
}

/** Aktuelle Textzeile (groß) und die nächste (klein), passend zur Abspielposition. */
@Composable
private fun LyricsView(state: LyricsState, posMs: Long, sc: Float) {
    @Composable
    fun hint(s: String) = Text(s, color = TextGray, fontSize = (12f * sc).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    when (state) {
        LyricsState.Loading -> hint("Liedtext wird geladen …")
        LyricsState.None -> hint("Kein Liedtext gefunden")
        LyricsState.Error -> hint("Liedtext nicht erreichbar (Internet?)")
        is LyricsState.Found -> if (state.lines.isEmpty()) {
            // Nur ungetakteter Text vorhanden: erste Zeilen zeigen.
            Column(Modifier.fillMaxWidth()) {
                Text("Ohne Zeitmarken", color = AccentText, fontFamily = Mono, fontSize = (10f * sc).sp)
                state.plain.filter { it.isNotBlank() }.take(2).forEach {
                    Text(it, color = Fg, fontSize = (12f * sc).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            val look = posMs + 250 // etwas vorausschauen, damit die Zeile zum Gesang passt
            var idx = -1
            for (i in state.lines.indices) { if (state.lines[i].first <= look) idx = i else break }
            Column(Modifier.fillMaxWidth()) {
                // Aktuelle Zeile: wächst aus der Position der kleinen "nächsten" Zeile hoch, mit nur leichtem Nachfedern.
                AnimatedContent(
                    targetState = idx,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = slideInVertically(spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.6f, stiffness = 440f)) { it / 2 } +
                                scaleIn(spring<Float>(dampingRatio = 0.6f, stiffness = 440f), initialScale = 0.88f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)) +
                                fadeIn(tween(180)),
                            initialContentExit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(140)),
                            sizeTransform = SizeTransform(clip = false) { _, _ -> snap<IntSize>() },
                        )
                    },
                    label = "lyricNow",
                ) { i ->
                    Text(
                        state.lines.getOrNull(i)?.second.orEmpty().ifBlank { "♪" },
                        color = Fg, fontSize = (14f * sc).sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                // Nächste Zeile: eigene, ruhige Animation (weich einblenden, kein Federn), damit sie sich vom Wechsel oben abhebt.
                AnimatedContent(
                    targetState = idx + 1,
                    transitionSpec = {
                        ContentTransform(
                            // Kleiner, weicher Bounce: federt nach dem kurzen Warten leicht nach.
                            targetContentEnter = fadeIn(tween(220, delayMillis = 140)) +
                                slideInVertically(spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.7f, stiffness = 380f)) { it / 2 },
                            initialContentExit = fadeOut(tween(110)),
                            sizeTransform = SizeTransform(clip = false) { _, _ -> snap<IntSize>() },
                        )
                    },
                    label = "lyricNext",
                ) { n ->
                    val next = state.lines.getOrNull(n)?.second.orEmpty()
                    Text(
                        if (next.isBlank()) " " else next,
                        color = TextGray, fontSize = (12f * sc).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Auffälligste Farbe eines Covers: Mittel der satten, hellen Bildpunkte, kräftig nachgezogen. */
private fun coverColor(bmp: androidx.compose.ui.graphics.ImageBitmap): Color? = runCatching {
    val src = bmp.asAndroidBitmap()
    val small = android.graphics.Bitmap.createScaledBitmap(src.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 24, 24, true)
    val px = IntArray(24 * 24)
    small.getPixels(px, 0, 24, 0, 0, 24, 24)
    val hsv = FloatArray(3)
    var x = 0.0
    var y = 0.0
    var sat = 0.0
    var val_ = 0.0
    var wsum = 0.0
    var satPlain = 0.0
    var valPlain = 0.0
    for (c in px) {
        android.graphics.Color.colorToHSV(c, hsv)
        satPlain += hsv[1]
        valPlain += hsv[2]
        val w = hsv[1].toDouble() * hsv[2].toDouble() + 0.02
        // Farbton als Kreis mitteln, damit Rot (0°/360°) nicht zu Grün wird
        val a = Math.toRadians(hsv[0].toDouble())
        x += kotlin.math.cos(a) * w
        y += kotlin.math.sin(a) * w
        sat += hsv[1] * w
        val_ += hsv[2] * w
        wsum += w
    }
    if (wsum <= 0.0) return@runCatching null
    // Schwarz-weiße Cover: neutrales Grau statt eines erzwungenen Farbtons
    val sMean = (satPlain / px.size).toFloat()
    val vMean = (valPlain / px.size).toFloat()
    if (sMean < 0.14f) {
        val g = (0.6f + 0.35f * vMean).coerceIn(0.65f, 0.95f)
        return@runCatching Color(g, g, g)
    }
    var hue = Math.toDegrees(kotlin.math.atan2(y, x)).toFloat()
    if (hue < 0f) hue += 360f
    val sLo = (((sMean - 0.14f) / 0.16f).coerceIn(0f, 1f)) * 0.45f
    val s = ((sat / wsum).toFloat() * 1.25f).coerceIn(sLo, 1f)
    val v = ((val_ / wsum).toFloat() * 1.2f).coerceIn(0.8f, 1f)
    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, s, v)))
}.getOrNull()
