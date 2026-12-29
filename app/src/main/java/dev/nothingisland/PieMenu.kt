package dev.nothingisland

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sqrt
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** Ein Stück im Kreismenü. */
internal class PieItem(val key: String, val name: String, val icon: Bitmap?, val tint: Boolean, val sub: List<PieItem> = emptyList())

internal object Pie {
    const val MAX_SLOTS = 8

    /** Regler außen: 0 aus, 1 Medienlautstärke, 2 Klingelton, 3 Helligkeit. */
    val sliderNames = listOf("AUS", "MEDIEN", "KLINGELTON", "HELLIGKEIT")

    fun isFolder(key: String) = key.startsWith("fld:")
    private fun folderHead(key: String) = key.removePrefix("fld:").substringBefore('~')
    fun folderName(key: String) = folderHead(key).substringBefore('|')
    fun folderIcon(key: String) = folderHead(key).substringAfter('|', "").ifBlank { "grid" }
    fun folderKeys(key: String): List<String> = key.removePrefix("fld:").split('~').drop(1).filter { it.isNotBlank() }
    fun folderKey(name: String, keys: List<String>, icon: String = "grid") =
        "fld:" + name.filter { it !in ",~:|" } + (if (icon != "grid") "|$icon" else "") + keys.joinToString("") { "~$it" }
    fun name(key: String): String = if (isFolder(key)) folderName(key).ifBlank { "Ordner" } else (QuickActions.tile(key)?.name ?: key)

    fun items(csv: String): List<PieItem> = csv.split(',').filter { it.isNotBlank() && !it.startsWith("slider:") }.take(MAX_SLOTS).mapNotNull { key ->
        if (isFolder(key)) {
            val subs = items(folderKeys(key).filter { !isFolder(it) }.joinToString(","))
            return@mapNotNull PieItem(key, name(key), QuickActions.icon(folderIcon(key)).asAndroidBitmap(), true, subs)
        }
        val t = QuickActions.tile(key) ?: return@mapNotNull null
        if (key.startsWith("app:")) {
            val bmp = QuickActions.appIcon(key.removePrefix("app:"))?.asAndroidBitmap()
            PieItem(key, t.name, bmp ?: QuickActions.icon("app").asAndroidBitmap(), bmp == null)
        } else PieItem(key, t.name, QuickActions.icon(t.icon).asAndroidBitmap(), true)
    }

    /** alt: stumm (Medien, Klingelton) bzw. automatische Helligkeit. */
    fun sliderIcon(kind: Int, alt: Boolean = false): Bitmap? {
        val n = when (kind) {
            1 -> if (alt) "speaker_off" else "speaker"
            2 -> if (alt) "bell_off" else "bell"
            3 -> if (alt) "sun_auto" else "sun"
            else -> return null
        }
        return QuickActions.icon(n).asAndroidBitmap()
    }

    fun sliderAlt(ctx: Context, kind: Int): Boolean = runCatching {
        when (kind) {
            3 -> Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            1, 2 -> (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isStreamMute(streamOf(kind))
            else -> false
        }
    }.getOrDefault(false)

    fun canBrightness(ctx: Context) = Settings.System.canWrite(ctx)

    private fun streamOf(kind: Int) = if (kind == 1) AudioManager.STREAM_MUSIC else AudioManager.STREAM_RING

    /** Was passiert, wenn man auf dem Symbol eines Reglers loslässt. */
    fun toggleLabel(ctx: Context, kind: Int): String = runCatching {
        when (kind) {
            3 -> {
                val auto = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                if (auto) "Auto-Helligkeit ausschalten" else "Auto-Helligkeit einschalten"
            }
            1, 2 -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                if (am.isStreamMute(streamOf(kind))) "Stumm aufheben" else "Stummschalten"
            }
            else -> ""
        }
    }.getOrDefault("")

    /** Auto-Helligkeit an/aus, oder Medien/Klingelton stumm bzw. wieder laut. */
    fun toggleSlider(ctx: Context, kind: Int) {
        runCatching {
            when (kind) {
                3 -> {
                    val auto = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    Settings.System.putInt(
                        ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                        if (auto) Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL else Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                    )
                }
                1, 2 -> {
                    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.adjustStreamVolume(streamOf(kind), AudioManager.ADJUST_TOGGLE_MUTE, 0)
                }
            }
        }
    }

    fun blend(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt().coerceIn(0, 255)
        return Color.argb(ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }

    private var palKey = Int.MIN_VALUE
    private var palVal: IntArray = IntArray(0)

    val NOTHING_RED = Color.rgb(215, 25, 33)

    /** Punkte entlang eines Bogens (logische Winkel, sx spiegelt). Gleicher Anfang ergibt gleiche Punkte. */
    fun dotArc(c: Canvas, ax: Float, ay: Float, sx: Float, rad: Float, a0: Float, a1: Float, dotR: Float, spacing: Float, p: Paint) {
        val stepDeg = Math.toDegrees((spacing / rad).toDouble()).toFloat()
        val dirS = if (a1 >= a0) 1f else -1f
        var th = a0
        while (dirS * (a1 - th) >= -0.01f) {
            val r = Math.toRadians(th.toDouble())
            c.drawCircle(ax + sx * rad * cos(r).toFloat(), ay + rad * sin(r).toFloat(), dotR, p)
            th += dirS * stepDeg
        }
    }

    fun readable(bg: Int): Int {
        val lum = (0.299f * Color.red(bg) + 0.587f * Color.green(bg) + 0.114f * Color.blue(bg)) / 255f
        return if (lum > 0.55f) Color.rgb(18, 30, 22) else Color.rgb(244, 248, 244)
    }

    /** Farben: [hell, Kachel, Spur, Symbol auf hell, Symbol auf dunkel, Regler-Füllung]. */
    fun palette(ctx: Context): IntArray {
        val s = runCatching { IslandBus.settings.value }.getOrNull()
        val key = java.util.Objects.hash(s?.pieColor ?: 0, s?.pieStyle ?: 0, s?.pieTileColor ?: 0, s?.pieHiColor ?: 0, s?.pieIconColor ?: 0, s?.pieSliderColor ?: 0, android.os.Build.VERSION.SDK_INT)
        if (key == palKey && palVal.isNotEmpty()) return palVal
        val res = paletteFor(ctx, s)
        palKey = key; palVal = res
        return res
    }

    fun paletteFor(ctx: Context, s: IslandSettings?): IntArray {
        val custom = s?.pieColor ?: 0
        val res = IntArray(6)
        if (s?.pieStyle == 1) {
            res[0] = Color.rgb(242, 242, 242); res[1] = Color.rgb(15, 15, 15); res[2] = Color.rgb(38, 38, 38); res[3] = Color.BLACK; res[4] = Color.WHITE
        } else if (custom != 0) {
            val hsv = FloatArray(3)
            Color.colorToHSV(custom, hsv)
            val h = hsv[0]; val sat = hsv[1]
            fun hv(sa: Float, v: Float) = Color.HSVToColor(floatArrayOf(h, sa.coerceIn(0f, 1f), v))
            res[0] = hv(sat * 0.5f, 0.86f); res[1] = hv(sat * 0.85f, 0.17f); res[2] = hv(sat * 0.9f, 0.12f); res[3] = hv(sat * 1.6f + 0.1f, 0.2f); res[4] = hv(sat * 0.25f, 0.95f)
        } else if (android.os.Build.VERSION.SDK_INT >= 31) {
            val l = ctx.getColor(android.R.color.system_accent1_200)
            val a8 = ctx.getColor(android.R.color.system_accent1_800)
            val a9 = ctx.getColor(android.R.color.system_accent1_900)
            val black = Color.rgb(8, 10, 9)
            res[0] = l; res[1] = blend(a8, black, 0.6f); res[2] = blend(a9, black, 0.45f); res[3] = blend(a9, black, 0.2f); res[4] = ctx.getColor(android.R.color.system_accent1_100)
        } else {
            res[0] = Color.rgb(168, 213, 169); res[1] = Color.rgb(28, 43, 33); res[2] = Color.rgb(22, 34, 26); res[3] = Color.rgb(20, 52, 30); res[4] = Color.rgb(214, 238, 216)
        }
        if (s != null) {
            if (s.pieTileColor != 0) { res[1] = s.pieTileColor or (0xFF shl 24); res[2] = blend(res[1], Color.BLACK, 0.4f) }
            if (s.pieHiColor != 0) { res[0] = s.pieHiColor or (0xFF shl 24); res[3] = readable(res[0]) }
            if (s.pieIconColor != 0) res[4] = s.pieIconColor or (0xFF shl 24)
        }
        res[5] = if (s != null && s.pieSliderColor != 0) (s.pieSliderColor or (0xFF shl 24)) else res[0]
        return res
    }

    /** Ringstück mit stark abgerundeten Ecken (th0 < th1, logische Winkel; sx = -1 spiegelt für den rechten Rand). */
    fun sectorPath(path: Path, ax: Float, ay: Float, sx: Float, ri: Float, ro: Float, th0: Float, th1: Float, rIn: Float) {
        val R = rIn.coerceAtMost((ro - ri) / 2f - 1f).coerceAtLeast(1f)
        val dO = Math.toDegrees(asin((R / (ro - R)).toDouble())).toFloat()
        val dI = Math.toDegrees(asin((R / (ri + R)).toDouble())).toFloat()
        val lo = sqrt(((ro - R) * (ro - R) - R * R).toDouble()).toFloat()
        val li = sqrt(((ri + R) * (ri + R) - R * R).toDouble()).toFloat()
        fun px(r: Float, th: Float) = ax + sx * r * cos(Math.toRadians(th.toDouble())).toFloat()
        fun py(r: Float, th: Float) = ay + r * sin(Math.toRadians(th.toDouble())).toFloat()
        fun arc(r: Float, a: Float, b: Float, first: Boolean) {
            val steps = (abs(b - a) / 1.2f).toInt().coerceAtLeast(2)
            for (j in 0..steps) {
                val th = a + (b - a) * j / steps
                if (first && j == 0) path.moveTo(px(r, th), py(r, th)) else path.lineTo(px(r, th), py(r, th))
            }
        }
        fun fillet(cx: Float, cy: Float, x1: Float, y1: Float, x2: Float, y2: Float) {
            val a1 = atan2((y1 - cy).toDouble(), (x1 - cx).toDouble())
            val a2 = atan2((y2 - cy).toDouble(), (x2 - cx).toDouble())
            var da = a2 - a1
            while (da > Math.PI) da -= 2 * Math.PI
            while (da < -Math.PI) da += 2 * Math.PI
            val rad = hypot((x1 - cx).toDouble(), (y1 - cy).toDouble())
            for (j in 1..8) {
                val aa = a1 + da * j / 8.0
                path.lineTo(cx + (rad * cos(aa)).toFloat(), cy + (rad * sin(aa)).toFloat())
            }
        }
        path.reset()
        arc(ro, th0 + dO, th1 - dO, true)
        fillet(px(ro - R, th1 - dO), py(ro - R, th1 - dO), px(ro, th1 - dO), py(ro, th1 - dO), px(lo, th1), py(lo, th1))
        path.lineTo(px(li, th1), py(li, th1))
        fillet(px(ri + R, th1 - dI), py(ri + R, th1 - dI), px(li, th1), py(li, th1), px(ri, th1 - dI), py(ri, th1 - dI))
        arc(ri, th1 - dI, th0 + dI, false)
        fillet(px(ri + R, th0 + dI), py(ri + R, th0 + dI), px(ri, th0 + dI), py(ri, th0 + dI), px(li, th0), py(li, th0))
        path.lineTo(px(lo, th0), py(lo, th0))
        fillet(px(ro - R, th0 + dO), py(ro - R, th0 + dO), px(lo, th0), py(lo, th0), px(ro, th0 + dO), py(ro, th0 + dO))
        path.close()
    }

    fun readSlider(ctx: Context, kind: Int): Float = runCatching {
        when (kind) {
            1, 2 -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val st = if (kind == 1) AudioManager.STREAM_MUSIC else AudioManager.STREAM_RING
                am.getStreamVolume(st).toFloat() / am.getStreamMaxVolume(st).coerceAtLeast(1)
            }
            3 -> Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
            else -> 0f
        }
    }.getOrDefault(0f)

    fun writeSlider(ctx: Context, kind: Int, f: Float) {
        runCatching {
            when (kind) {
                1, 2 -> {
                    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val st = if (kind == 1) AudioManager.STREAM_MUSIC else AudioManager.STREAM_RING
                    am.setStreamVolume(st, (f * am.getStreamMaxVolume(st)).roundToInt(), 0)
                }
                3 -> {
                    Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (f * 255f).roundToInt().coerceIn(1, 255))
                }
            }
        }
    }
}

private class Spr(var x: Float = 0f, var v: Float = 0f, var t: Float = 0f) {
    fun step(dt: Float, k: Float, c: Float) {
        val a = -k * (x - t) - c * v
        v += a * dt
        x += v * dt
    }
    fun settled() = abs(x - t) < 0.003f && abs(v) < 0.02f
}

/**
 * Das Kreismenü: abgerundete Kacheln in einem Halbring vom Rand, außen zwei Regler als Bögen.
 * Die Ansicht fängt selbst keine Berührungen ab (die kommen vom Griff), sie zeichnet nur.
 */
internal class PieView(
    private val ctx: Context,
    private val items: List<PieItem>,
    private val fromRight: Boolean,
    private val ax: Float,
    ay0: Float,
    scalePct: Int,
    private val haptic: Boolean,
    private val topKind: Int,
    private val bottomKind: Int,
    private val onPick: (String) -> Unit,
    private val onClosed: () -> Unit,
) : View(ctx) {

    private val d = ctx.resources.displayMetrics.density
    private val sc = scalePct / 100f
    private val st = IslandBus.settings.value
    private val rr = 142f * d * sc
    private val r1 = rr - st.pieRing.coerceIn(40, 110) * d * sc
    private val r0 = minOf(56f * d * sc, r1 - 4f * d * sc)
    private val sw = st.pieSliderW.coerceIn(12, 44) * d * sc
    private val cr = st.pieCorner.coerceIn(0, 32) * d * sc
    private val grow = st.pieGrow / 100f
    private val nothing = st.pieStyle == 1
    private val bnd = RectF()
    private val tAlpha = st.pieTileAlpha.coerceIn(20, 100) / 100f
    private val sr0min = rr + st.pieSlGap.coerceIn(0, 40) * d * sc
    private val sr0 = maxOf(sr0min, rr + st.pieSlGapHov.coerceIn(0, 60) * d * sc)
    private val slStart = 90f - Math.toDegrees(asin(((sw / 2f + 3f * d * sc) / (sr0min + sw / 2f)).toDouble())).toFloat()
    private val minOffDeg = Math.toDegrees(((sw * 0.5f + 10f * d * sc) / (sr0 + sw / 2f)).toDouble()).toFloat()
    private var iconHot = 0 // Finger liegt auf dem Symbol eines Reglers: 1 oben, 2 unten
    private val sg = Spr()
    private val sx = if (fromRight) -1f else 1f
    private val n = items.size.coerceAtLeast(1)
    private val step = 180f / n
    private val ay: Float
    private val startY = ay0

    private val open = Spr(0f, 0f, 1f)
    private val os = Array(n) { Spr() }
    private val sl = Spr()
    private val hi = Spr()
    private val hiA = Spr()
    private val pal = Pie.palette(ctx)
    private val hov = Array(n) { Spr() }
    private val ta0 = FloatArray(n)
    private val ta1 = FloatArray(n)
    private val fo = Spr()
    private val subOs = Array(Pie.MAX_SLOTS) { Spr() }
    private val subHov = Array(Pie.MAX_SLOTS) { Spr() }
    private var folderIdx = -1
    private var fIdx = -1
    private var fMid = 0f
    private var foT0 = 0L
    private var subSel = -1
    private var dwellIdx = -1
    private var dwellT = 0L
    private val lab = Spr()
    private var t0 = 0L
    private var sel = -1
    private var armed = false
    private val startX = ax
    private var fx = ax
    private var fy = ay0
    private var closing = false
    private var closedSent = false
    private var running = false
    private var last = 0L
    private var labelText = ""
    private var slActive = 0 // 0 keiner, 1 oben, 2 unten
    private val vTop: Float
    private val vBot: Float
    private var valTop: Float
    private var valBot: Float
    private val timeText = SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date())
    private val dateText = SimpleDateFormat("EE., d.", Locale.GERMAN).format(Date())
    private val topOk = topKind in 1..3 && (topKind != 3 || Pie.canBrightness(ctx))
    private val botOk = bottomKind in 1..3 && (bottomKind != 3 || Pie.canBrightness(ctx))
    private val topAlt = Pie.sliderAlt(ctx, topKind)
    private val botAlt = Pie.sliderAlt(ctx, bottomKind)
    private val hotT = Spr()
    private val hotB = Spr()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tile = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blob = Paint(Paint.ANTI_ALIAS_FLAG)
    private val scrimM = Matrix()
    private val scrimShader = RadialGradient(
        0f, 0f, (sr0 + sw) * 2.0f,
        intArrayOf(
            Color.argb((118 * st.pieScrim / 100f).toInt().coerceIn(0, 255), 0, 0, 0),
            Color.argb((84 * st.pieScrim / 100f).toInt().coerceIn(0, 255), 0, 0, 0),
            Color.argb((36 * st.pieScrim / 100f).toInt().coerceIn(0, 255), 0, 0, 0),
            Color.argb(0, 0, 0, 0),
        ),
        floatArrayOf(0f, 0.2f, 0.56f, 1f), Shader.TileMode.CLAMP,
    )
    private val scrimPaint = Paint().apply { shader = scrimShader }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textAlign = Paint.Align.CENTER }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val rectO = RectF()
    private val rectI = RectF()
    private val rectA = RectF()

    init {
        val h = ctx.resources.displayMetrics.heightPixels.toFloat()
        val m = sr0 + sw + 20f * d
        ay = if (h > 2 * m) ay0.coerceIn(m, h - m) else h / 2f
        valTop = if (topOk) Pie.readSlider(ctx, topKind) else 0f
        valBot = if (botOk) Pie.readSlider(ctx, bottomKind) else 0f
        vTop = valTop; vBot = valBot
    }

    /** Nach dem Einfügen ins Fenster starten. */
    fun begin() { t0 = SystemClock.uptimeMillis(); kick() }

    private fun kick() {
        if (running) return
        running = true
        last = SystemClock.uptimeMillis()
        postOnAnimation(tick)
    }

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            val dt = ((now - last) / 1000f).coerceIn(0.001f, 0.034f)
            last = now
            val el = now - t0
            if (!closing) {
                for (i in 0 until n) if (el >= 10L + (abs(-90f + (i + 0.5f) * step) / 90f * 90f).toLong()) os[i].t = 1f
                if (el >= 70L) sl.t = 1f
                if (dwellIdx >= 0 && folderIdx < 0 && sel == dwellIdx && now - dwellT >= 380L) {
                    val di = dwellIdx
                    dwellIdx = -1
                    openFolder(di)
                }
                if (folderIdx >= 0) {
                    val fe = now - foT0
                    val m = items[folderIdx].sub.size
                    for (k in 0 until m) if (fe >= 60L + k * 22L) subOs[k].t = 1f
                }
            }
            fo.step(dt, 340f, 26f)
            sg.step(dt, 380f, 30f)
            hotT.step(dt, 720f, 36f)
            hotB.step(dt, 720f, 36f)
            subOs.forEach { it.step(dt, 420f, 24f) }
            subHov.forEach { it.step(dt, 760f, 42f) }
            open.step(dt, 380f, 24f)
            os.forEach { it.step(dt, 430f, 22f) }
            sl.step(dt, 300f, 22f)
            hov.forEach { it.step(dt, 760f, 42f) }
            hi.step(dt, 330f, 24f)
            hiA.step(dt, 420f, 30f)
            lab.step(dt, 520f, 28f)
            invalidate()
            if (closing && open.x < 0.02f && os.all { it.x < 0.03f } && !closedSent) { closedSent = true; running = false; onClosed(); return }
            val done = open.settled() && os.all { it.settled() } && sl.settled() && hov.all { it.settled() } && lab.settled() && hi.settled() && hiA.settled() && fo.settled() && sg.settled() && hotT.settled() && hotB.settled() && subOs.all { it.settled() } && subHov.all { it.settled() } && dwellIdx < 0
            if (done) running = false else postOnAnimation(this)
        }
    }

    private fun phiOf(dx: Float, dy: Float) = Math.toDegrees(atan2(dy.toDouble(), (sx * dx).toDouble())).toFloat()

    /** Punktraster auf der hellen Kachel (Nothing-Stil); nutzt den zuletzt gebauten Pfad. */
    private fun dotTexture(c: Canvas, a: Float) {
        if (a <= 0.02f) return
        path.computeBounds(bnd, true)
        c.save()
        c.clipPath(path)
        val sp = 6f * d * sc
        val rd = 0.95f * d * sc
        fill.style = Paint.Style.FILL
        fill.color = Color.argb((0.3f * a * 255).toInt(), 0, 0, 0)
        var y = bnd.top + sp / 2f
        var row = 0
        while (y < bnd.bottom) {
            var x = bnd.left + (if (row % 2 == 0) sp / 2f else sp)
            while (x < bnd.right) { c.drawCircle(x, y, rd, fill); x += sp }
            y += sp * 0.9f
            row++
        }
        c.restore()
    }

    private fun layout() {
        var tot = 0f
        for (i in 0 until n) tot += 1f + grow * hov[i].x.coerceIn(0f, 1.15f)
        var acc = 0f
        for (i in 0 until n) {
            val w = 1f + grow * hov[i].x.coerceIn(0f, 1.15f)
            ta0[i] = -90f + 180f * acc / tot
            acc += w
            ta1[i] = -90f + 180f * acc / tot
        }
    }

    private fun subStep(m: Int) = minOf(20f, 170f / m.coerceAtLeast(1))
    private fun subAng(k: Int, m: Int): Float {
        val st = subStep(m)
        var first = fMid - st * (m - 1) / 2f
        val last = first + st * (m - 1)
        if (first < -82f) first += (-82f - first)
        else if (last > 82f) first -= (last - 82f)
        return first + st * k
    }

    private var openPhi = 0f

    private fun openFolder(i: Int) {
        if (items[i].sub.isEmpty()) return
        layout()
        folderIdx = i; fIdx = i
        fMid = (ta0[i] + ta1[i]) / 2f
        foT0 = SystemClock.uptimeMillis()
        subSel = -1
        subOs.forEach { it.t = 0f; it.x = 0f; it.v = 0f }
        subHov.forEach { it.t = 0f }
        fo.t = 1f
        sl.t = 0f
        hov.forEachIndexed { k, s -> s.t = if (k == i) 1f else 0f }
        labelText = items[i].name + " ›"; lab.t = 1f
        if (haptic) QuickActions.haptic(ctx, 1)
        kick()
    }

    private fun closeFolder() {
        folderIdx = -1
        fo.t = 0f
        sl.t = 1f
        subOs.forEach { it.t = 0f }
        subHov.forEach { it.t = 0f }
        subSel = -1
        dwellIdx = -1
        kick()
    }

    private fun updateFolder(dist: Float, phi: Float) {
        val fi = folderIdx
        val sub = items[fi].sub
        val m = sub.size
        if (dist < r1 + 0.2f * (rr - r1)) {
            labelText = items[fi].name + " ›"
            closeFolder()
            return
        }
        var best = -1
        var bd = 999f
        for (k in 0 until m) {
            val dd = abs(phi - subAng(k, m))
            if (dd < bd) { bd = dd; best = k }
        }
        val out = dist > r1 + 0.5f * (rr - r1)
        val ns = if (out && (abs(phi - openPhi) > 2.5f || dist > rr || subSel >= 0)) best else -1
        if (ns != subSel) {
            subSel = ns
            subHov.forEachIndexed { k, s -> s.t = if (k == ns) 1f else 0f }
            if (ns >= 0) {
                labelText = sub[ns].name; lab.t = 1f
                if (haptic) QuickActions.haptic(ctx, 1)
            } else { labelText = items[fi].name + " ›" }
        }
    }

    /** Position des Fingers (Bildschirmkoordinaten). */
    fun update(x: Float, y: Float) {
        if (closing) return
        fx = x; fy = y
        if (!armed && hypot(x - startX, y - startY) > 14f * d) armed = true
        val dx = x - ax
        val dy = y - ay
        val dist = hypot(dx, dy)
        val phi = phiOf(dx, dy)
        if (folderIdx >= 0) { updateFolder(dist, phi); kick(); return }
        layout()
        if (armed && sel in 0 until n && items[sel].sub.isNotEmpty() && dist > r1 + 0.5f * (rr - r1) && phi >= ta0[sel] - 5f && phi <= ta1[sel] + 5f) {
            openPhi = phi
            openFolder(sel)
            updateFolder(dist, phi)
            kick()
            return
        }
        var ns = -1
        var nSlider = 0
        if (armed && dist >= r0 * 0.7f) {
            if (dist > rr + 6f * d * sc && (topOk || botOk)) {
                if (phi < -2f && topOk) nSlider = 1
                else if (phi > 2f && botOk) nSlider = 2
            } else if (abs(phi) <= 100f) {
                val pc = phi.coerceIn(-89.9f, 89.9f)
                ns = (0 until n).firstOrNull { pc >= ta0[it] && pc < ta1[it] } ?: ((pc + 90f) / step).toInt().coerceIn(0, n - 1)
            }
        }
        if (ns != sel || nSlider != slActive) {
            val changed = ns != sel || nSlider != slActive
            sel = ns
            slActive = nSlider
            hov.forEachIndexed { i, s -> s.t = if (i == sel) 1f else 0f }
            sg.t = if (sel >= 0) 1f else 0f
            dwellIdx = -1
            dwellT = SystemClock.uptimeMillis()
            if (sel >= 0) { labelText = items[sel].name + (if (items[sel].sub.isNotEmpty()) " ›" else ""); lab.t = 1f }
            else if (slActive == 0) lab.t = 0f
            if (slActive == 0) { iconHot = 0; hotT.t = 0f; hotB.t = 0f }
            if (changed && (sel >= 0 || slActive > 0) && haptic) QuickActions.haptic(ctx, 1)
        }
        if (slActive > 0) {
            val kind = if (slActive == 1) topKind else bottomKind
            val tp = slActive == 1
            val mid0 = sr0min + (sr0 - sr0min) * sg.x.coerceIn(0f, 1f) + sw / 2f
            val za = Math.toRadians((if (tp) -6.0 else slStart.toDouble()))
            val icx = ax + sx * mid0 * cos(za).toFloat()
            val icy = ay + mid0 * sin(za).toFloat()
            val onIcon = (kind == 1 || kind == 2 || kind == 3) && hypot(x - icx, y - icy) < 24f * d * sc
            if (onIcon) {
                if (iconHot != slActive) { iconHot = slActive; if (haptic) QuickActions.haptic(ctx, 1) }
                hotT.t = if (iconHot == 1) 1f else 0f
                hotB.t = if (iconHot == 2) 1f else 0f
                labelText = Pie.toggleLabel(ctx, kind)
                lab.t = 1f
                kick()
                return
            }
            iconHot = 0
            hotT.t = 0f; hotB.t = 0f
            val full = if (slActive == 1) topFull - 6f else slStart - 6f
            val ang = if (slActive == 1) (-6f - phi.coerceIn(-topFull, -6f)) else (slStart - phi.coerceIn(6f, slStart))
            val v = ((ang - minOffDeg) / (full - minOffDeg)).coerceIn(0f, 1f)
            val f = v.coerceIn(0f, 1f)
            val cur = if (slActive == 1) valTop else valBot
            if (abs(f - cur) > 0.004f) {
                if (slActive == 1) valTop = f else valBot = f
                Pie.writeSlider(ctx, kind, f)
            }
            labelText = (Pie.sliderNames[kind.coerceIn(0, 3)].lowercase().replaceFirstChar { it.uppercase() }) + " " + (f * 100).roundToInt() + " %"
            lab.t = 1f
        }
        kick()
    }

    fun finish(commit: Boolean) {
        if (closing) return
        val hot = iconHot
        val hotKind = if (hot == 1) topKind else bottomKind
        iconHot = 0
        hotT.t = 0f; hotB.t = 0f
        if (commit && hot > 0 && slActive == hot) Pie.toggleSlider(ctx, hotKind)
        val pick = when {
            !commit -> null
            folderIdx >= 0 -> if (subSel >= 0) items[folderIdx].sub[subSel].key else null
            sel >= 0 && items[sel].sub.isEmpty() && !Pie.isFolder(items[sel].key) -> items[sel].key
            else -> null
        }
        folderIdx = -1
        fo.t = 0f
        subOs.forEach { it.t = 0f }
        subHov.forEach { it.t = 0f }
        dwellIdx = -1
        closing = true
        open.t = 0f
        sl.t = 0f
        os.forEach { it.t = 0f }
        hov.forEach { it.t = 0f }
        hiA.t = 0f
        lab.t = 0f
        sel = -1; slActive = 0
        kick()
        if (pick != null) onPick(pick)
    }

    private fun sector(ri: Float, ro: Float, th0: Float, th1: Float, rIn: Float) = Pie.sectorPath(path, ax, ay, sx, ri, ro, th0, th1, rIn)

    private fun arcDraw(c: Canvas, rect: RectF, pa: Float, pb: Float, p: Paint) {
        val start = if (fromRight) 180f - pb else pa
        c.drawArc(rect, start, pb - pa, false, p)
    }

    override fun onDraw(c: Canvas) {
        val o = open.x
        val oa = o.coerceIn(0f, 1f)
        if (oa <= 0.003f) return
        val light = pal[0]; val tileC = pal[1]; val onLight = pal[3]; val onDark = pal[4]
        val k = 0.55f + 0.45f * o
        scrimM.setTranslate(ax, ay)
        scrimShader.setLocalMatrix(scrimM)
        scrimPaint.alpha = (oa * 255).toInt()
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        c.save()
        c.scale(k, k, ax, ay)
        val fm = fo.x.coerceIn(0f, 1f)

        // Mittelscheibe mit Uhrzeit
        fill.style = Paint.Style.FILL
        fill.color = Pie.blend(tileC, Color.BLACK, 0.25f).let { Color.argb((0.95f * oa * (1f - 0.7f * fm) * 255).toInt(), Color.red(it), Color.green(it), Color.blue(it)) }
        c.drawCircle(ax, ay, r0, fill)
        if (nothing) {
            stroke.strokeCap = Paint.Cap.BUTT
            stroke.strokeWidth = 1f * d
            stroke.color = Color.argb((0.3f * oa * (1f - fm) * 255).toInt(), 255, 255, 255)
            c.drawCircle(ax, ay, r0, stroke)
        }
        if (st.pieClock) {
            big.textSize = 14f * d * sc
            big.color = Color.argb((oa * (1f - fm) * 255).toInt(), 255, 255, 255)
            val tw = big.measureText(timeText)
            val tx = ax + sx * (tw / 2f + 11f * d * sc)
            c.drawText(timeText, tx, ay + 5f * d * sc, big)
            if (nothing) {
                fill.style = Paint.Style.FILL
                fill.color = Color.argb((oa * (1f - fm) * 255).toInt(), Color.red(Pie.NOTHING_RED), Color.green(Pie.NOTHING_RED), Color.blue(Pie.NOTHING_RED))
                c.drawCircle(tx, ay - 9f * d * sc, 2.6f * d * sc, fill)
            }
        }

        layout()
        val gap = st.pieGap / 10f
        // Ordner: Unterkacheln kommen hinter der Ordner-Kachel hervor
        if (fm > 0.01f && fIdx in items.indices) {
            val sub = items[fIdx].sub
            val m = sub.size
            val r2 = rr + 40f * d * sc
            val rFold = (rr + r1) / 2f
            val stp = subStep(m)
            val gs = grow * 0.6f
            val spanTot = stp * m
            val spanStart = subAng(0, m) - stp / 2f
            var wsum = 0f
            for (kx in 0 until m) wsum += 1f + gs * subHov[kx].x.coerceIn(0f, 1f)
            var accW = 0f
            for (kx in 0 until m) {
                val h = subHov[kx].x.coerceIn(0f, 1f)
                val wk = 1f + gs * h
                val center = spanStart + spanTot * (accW + wk / 2f) / wsum
                val halfSpan = spanTot * wk / wsum / 2f
                accW += wk
                val so = subOs[kx].x.coerceIn(0f, 1.2f)
                if (so <= 0.01f) continue
                val ang = fMid + (center - fMid) * so
                val rc = rFold + (r2 - rFold) * so
                val sf = 0.55f + 0.45f * so.coerceAtMost(1.05f)
                val gapSub = gap * rFold / rc
                val half = (halfSpan * sf - gapSub).coerceAtLeast(1f)
                val hh = 27f * d * sc * sf
                val aa = fm * oa * minOf(1f, so * 2.5f)
                sector(rc - hh, rc + hh + 6f * d * sc * h, ang - half, ang + half, cr + 1f * d * sc)
                tile.style = Paint.Style.FILL
                tile.color = Color.argb((tAlpha * aa * 255).toInt(), Color.red(tileC), Color.green(tileC), Color.blue(tileC))
                c.drawPath(path, tile)
                if (h > 0.01f) {
                    blob.style = Paint.Style.FILL
                    blob.color = Color.argb((h * aa * 255).toInt(), Color.red(light), Color.green(light), Color.blue(light))
                    c.drawPath(path, blob)
                }
                val rad = Math.toRadians(ang.toDouble())
                val rm = rc + 3f * d * sc * h
                val cx = ax + sx * rm * cos(rad).toFloat()
                val cy = ay + rm * sin(rad).toFloat()
                sub[kx].icon?.let { bmp ->
                    val z = 30f * d * sc * (1f + 0.16f * h) * sf.coerceAtMost(1f)
                    icon.colorFilter = if (sub[kx].tint) PorterDuffColorFilter(Pie.blend(onDark, onLight, h), PorterDuff.Mode.SRC_IN) else null
                    icon.alpha = (aa * 255).toInt()
                    c.drawBitmap(bmp, null, RectF(cx - z / 2, cy - z / 2, cx + z / 2, cy + z / 2), icon)
                }
            }
        }
        // dunkle Kacheln: die anderen rücken zusammen, wenn eine wächst
        for (i in 0 until n) {
            val s = os[i].x.coerceAtLeast(0f)
            if (s <= 0.004f) continue
            val am = if (i == fIdx) 1f else 1f - fm
            if (am <= 0.01f) continue
            c.save()
            // Auffächern: die Kachel wächst aus dem Griff und dreht dabei aus der Mitte an ihren Platz
            c.rotate(-sx * ((ta0[i] + ta1[i]) / 2f) * 0.5f * (1f - s).coerceAtLeast(0f), ax, ay)
            c.scale(s, s, ax, ay)
            sector(r1, rr, ta0[i] + gap, ta1[i] - gap, cr)
            tile.style = Paint.Style.FILL
            tile.color = Color.argb((tAlpha * s.coerceIn(0f, 1f) * oa * am * 255).toInt(), Color.red(tileC), Color.green(tileC), Color.blue(tileC))
            c.drawPath(path, tile)
            val ol = if (nothing) maxOf(1, st.pieOutline) else st.pieOutline
            if (ol > 0) {
                tile.style = Paint.Style.STROKE
                tile.strokeWidth = ol * d
                tile.color = Color.argb((0.5f * s.coerceIn(0f, 1f) * oa * am * 255).toInt(), Color.red(light), Color.green(light), Color.blue(light))
                c.drawPath(path, tile)
                tile.style = Paint.Style.FILL
            }
            c.restore()
        }
        // helle Kachel blendet ein, ragt ein wenig nach außen
        for (i in 0 until n) {
            val h = hov[i].x.coerceIn(0f, 1f)
            val s = os[i].x.coerceAtLeast(0f)
            val am = if (i == fIdx) 1f else 1f - fm
            if (h <= 0.01f || s <= 0.004f || am <= 0.01f) continue
            c.save()
            // gleiche Auffächer-Bewegung wie die dunkle Kachel darunter
            c.rotate(-sx * ((ta0[i] + ta1[i]) / 2f) * 0.5f * (1f - s).coerceAtLeast(0f), ax, ay)
            c.scale(s, s, ax, ay)
            sector(r1, rr + 7f * d * sc * h, ta0[i] + gap, ta1[i] - gap, cr)
            blob.style = Paint.Style.FILL
            blob.color = Color.argb((h * s.coerceIn(0f, 1f) * oa * am * 255).toInt(), Color.red(light), Color.green(light), Color.blue(light))
            c.drawPath(path, blob)
            c.restore()
        }
        // Symbole
        for (i in 0 until n) {
            val sRaw = os[i].x.coerceAtLeast(0f)
            val am = if (i == fIdx) 1f else 1f - fm
            if (sRaw <= 0.02f || am <= 0.01f) continue
            val ph = ((sRaw - 0.35f) / 0.5f).coerceIn(0f, 1f)
            val mid = (ta0[i] + ta1[i]) / 2f * (1f - 0.5f * (1f - sRaw).coerceAtLeast(0f))
            val cover = hov[i].x.coerceIn(0f, 1f)
            val rad = Math.toRadians(mid.toDouble())
            val rm = ((rr + r1) / 2f + 4f * d * sc * cover) * sRaw
            val cx = ax + sx * rm * cos(rad).toFloat()
            val cy = ay + rm * sin(rad).toFloat()
            items[i].icon?.let { bmp ->
                val z = st.pieIconSize.coerceIn(12, 40) * d * sc * (0.5f + 0.5f * ph) * (1f + 0.16f * cover)
                icon.colorFilter = if (items[i].tint) PorterDuffColorFilter(Pie.blend(onDark, onLight, cover), PorterDuff.Mode.SRC_IN) else null
                icon.alpha = (ph * oa * am * 255).toInt()
                c.drawBitmap(bmp, null, RectF(cx - z / 2, cy - z / 2, cx + z / 2, cy + z / 2), icon)
            }
        }
        // Regler außen
        val sa = sl.x.coerceIn(0f, 1f)
        if (sa > 0.004f) {
            c.save()
            c.scale(0.88f + 0.12f * sl.x, 0.88f + 0.12f * sl.x, ax, ay)
            if (topOk) slider(c, true, valTop, Pie.sliderIcon(topKind, topAlt || (topKind in 1..2 && valTop <= 0.004f)), sa * oa * (1f - fm))
            if (botOk) slider(c, false, valBot, Pie.sliderIcon(bottomKind, botAlt || (bottomKind in 1..2 && valBot <= 0.004f)), sa * oa * (1f - fm))
            c.restore()
        }
        c.restore()

        // Beschriftung über dem Ring
        val la = lab.x.coerceIn(0f, 1f)
        if (la > 0.01f && labelText.isNotEmpty() && st.pieLabel) {
            big.textSize = 14f * d
            val lt = if (nothing) labelText.uppercase() else labelText
            val tw = big.measureText(lt)
            val ph = 40f * d
            val pw = tw + 40f * d
            val cx = (ax + sx * rr * 0.55f).coerceIn(pw / 2 + 12f * d, width - pw / 2 - 12f * d)
            val baseY = (ay - (sr0 + sw) - 34f * d * sc).coerceAtLeast(76f * d)
            val cy = baseY + (1f - la) * 10f * d
            val kk = 0.88f + 0.12f * lab.x
            c.save()
            c.scale(kk, kk, cx, cy)
            fill.color = Color.argb((la * 255).toInt(), 244, 244, 240)
            c.drawRoundRect(RectF(cx - pw / 2, cy - ph / 2, cx + pw / 2, cy + ph / 2), ph / 2, ph / 2, fill)
            big.color = Color.argb((la * 255).toInt(), 12, 12, 12)
            c.drawText(lt, cx, cy + 5f * d, big)
            if (nothing) {
                fill.style = Paint.Style.FILL
                fill.color = Color.argb((la * 255).toInt(), Color.red(Pie.NOTHING_RED), Color.green(Pie.NOTHING_RED), Color.blue(Pie.NOTHING_RED))
                c.drawCircle(cx - pw / 2 + 15f * d, cy, 3.2f * d, fill)
            }
            c.restore()
        }
        // Finger als weicher grauer Punkt
        if (armed && !closing) {
            fill.color = Color.argb((0.62f * oa * 255).toInt(), 200, 200, 200)
            c.drawCircle(fx, fy, 8f * d, fill)
        }
    }

    // Regler: Symbol sitzt am Randende. Unten zählt 0 am Rand bis 100 in der Mitte, oben 0 in der Mitte bis 100 am Rand.
    private val topFull = slStart

    /** Ein Regler als Bogen außen: Spur dunkel, Füllung hell vom Nullpunkt bis zum Griff. */
    private fun dotSlider(c: Canvas, top: Boolean, v: Float, ic: Bitmap?, a: Float) {
        val s0 = sr0min + (sr0 - sr0min) * sg.x.coerceIn(0f, 1f)
        val mid = s0 + sw / 2f
        val edgeA = if (top) -slStart else slStart
        val midEnd = if (top) -6f else 6f
        val zeroA = if (top) -6f else slStart
        val fullA = if (top) -topFull else 6f
        val dir = if (fullA > zeroA) 1f else -1f
        val span = abs(fullA - zeroA)
        val room = Math.toDegrees(((sw * 0.95f) / mid).toDouble()).toFloat()
        val inner0 = zeroA + dir * room
        val kp = zeroA + dir * (minOffDeg + (span - minOffDeg) * v)
        val endFill = kp - dir * Math.toDegrees((7f * d * sc / mid).toDouble()).toFloat()
        val dotR = 1.9f * d * sc
        val spacing = 7.5f * d * sc
        fill.style = Paint.Style.FILL
        for (r in 0 until 3) {
            val rad = s0 + sw * (0.17f + 0.33f * r)
            fill.color = Color.argb((0.24f * a * 255).toInt(), 255, 255, 255)
            Pie.dotArc(c, ax, ay, sx, rad, inner0, fullA, dotR, spacing, fill)
            if (v > 0.004f) {
                fill.color = Color.argb((a * 255).toInt(), 255, 255, 255)
                Pie.dotArc(c, ax, ay, sx, rad, inner0, endFill, dotR, spacing, fill)
            }
        }
        val red = Pie.NOTHING_RED
        val kr = Math.toRadians(kp.toDouble())
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = 3f * d
        stroke.color = Color.argb((a * 255).toInt(), Color.red(red), Color.green(red), Color.blue(red))
        c.drawLine(
            ax + sx * (s0 - 4f * d) * cos(kr).toFloat(), ay + (s0 - 4f * d) * sin(kr).toFloat(),
            ax + sx * (s0 + sw + 4f * d) * cos(kr).toFloat(), ay + (s0 + sw + 4f * d) * sin(kr).toFloat(), stroke,
        )
        val ia = Math.toRadians(zeroA.toDouble())
        ic?.let { bmp ->
            val hv = (if (top) hotT else hotB).x.coerceIn(0f, 1f)
            val z = 17f * d * sc * (1f + 0.35f * hv)
            val kx = ax + sx * mid * cos(ia).toFloat()
            val ky = ay + mid * sin(ia).toFloat()
            if (hv > 0.01f) {
                fill.style = Paint.Style.FILL
                fill.color = Color.argb((hv * a * 255).toInt(), 255, 255, 255)
                c.drawCircle(kx, ky, (sw / 2f + 3f * d * sc) * hv, fill)
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 2f * d
                stroke.color = Color.argb((hv * a * 255).toInt(), Color.red(Pie.NOTHING_RED), Color.green(Pie.NOTHING_RED), Color.blue(Pie.NOTHING_RED))
                c.drawCircle(kx, ky, (sw / 2f + 6f * d * sc) * hv, stroke)
            }
            icon.colorFilter = PorterDuffColorFilter(Pie.blend(Color.WHITE, Color.BLACK, hv), PorterDuff.Mode.SRC_IN)
            icon.alpha = (a * 255).toInt()
            c.drawBitmap(bmp, null, RectF(kx - z / 2, ky - z / 2, kx + z / 2, ky + z / 2), icon)
        }
    }

    private fun slider(c: Canvas, top: Boolean, v: Float, ic: Bitmap?, a: Float) {
        if (nothing) { dotSlider(c, top, v, ic, a); return }
        val s0 = sr0min + (sr0 - sr0min) * sg.x.coerceIn(0f, 1f)
        val mid = s0 + sw / 2f
        rectA.set(ax - mid, ay - mid, ax + mid, ay + mid)
        val edgeA = if (top) -slStart else slStart
        val midEnd = if (top) -6f else 6f
        val zeroA = if (top) -6f else slStart
        val fullA = if (top) -topFull else 6f
        val dir = if (fullA > zeroA) 1f else -1f
        val span = abs(fullA - zeroA)
        stroke.strokeWidth = sw
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = Color.argb((0.97f * a * 255).toInt(), Color.red(pal[2]), Color.green(pal[2]), Color.blue(pal[2]))
        arcDraw(c, rectA, minOf(edgeA, midEnd), maxOf(edgeA, midEnd), stroke)
        val sc5 = pal[5]
        val lightC = Color.argb((a * 255).toInt(), Color.red(sc5), Color.green(sc5), Color.blue(sc5))
        val kp = zeroA + dir * (minOffDeg + (span - minOffDeg) * v)
        val gapDeg = Math.toDegrees((7f * d * sc / mid).toDouble()).toFloat()
        val endFill = kp - dir * gapDeg
        if (v > 0.004f) {
            stroke.color = lightC
            stroke.strokeCap = Paint.Cap.BUTT
            arcDraw(c, rectA, minOf(zeroA, endFill), maxOf(zeroA, endFill), stroke)
            // am Nullpunkt rund, wie die Spur
            val sr = Math.toRadians(zeroA.toDouble())
            fill.style = Paint.Style.FILL
            fill.color = lightC
            c.drawCircle(ax + sx * mid * cos(sr).toFloat(), ay + mid * sin(sr).toFloat(), sw / 2f, fill)
        }
        if (v < 0.92f) {
            val da = Math.toRadians(fullA.toDouble())
            fill.style = Paint.Style.FILL
            fill.color = Color.argb((0.85f * a * 255).toInt(), Color.red(sc5), Color.green(sc5), Color.blue(sc5))
            c.drawCircle(ax + sx * mid * cos(da).toFloat(), ay + mid * sin(da).toFloat(), 2.6f * d * sc, fill)
        }
        // Strich am Griff: wandert mit dem Finger
        val kr = Math.toRadians(kp.toDouble())
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = 3.4f * d
        stroke.color = lightC
        c.drawLine(
            ax + sx * (s0 - 5f * d) * cos(kr).toFloat(), ay + (s0 - 5f * d) * sin(kr).toFloat(),
            ax + sx * (s0 + sw + 5f * d) * cos(kr).toFloat(), ay + (s0 + sw + 5f * d) * sin(kr).toFloat(), stroke,
        )
        // Symbol genau am Nullpunkt des Reglers (unten am Rand, oben in der Mitte)
        val ia = Math.toRadians(zeroA.toDouble())
        val kx = ax + sx * mid * cos(ia).toFloat()
        val ky = ay + mid * sin(ia).toFloat()
        ic?.let { bmp ->
            val hv = (if (top) hotT else hotB).x.coerceIn(0f, 1f)
            val z = 17f * d * sc * (1f + 0.35f * hv)
            if (hv > 0.01f) {
                fill.style = Paint.Style.FILL
                fill.color = Color.argb((hv * a * 255).toInt(), Color.red(pal[0]), Color.green(pal[0]), Color.blue(pal[0]))
                c.drawCircle(kx, ky, (sw / 2f + 3f * d * sc) * hv, fill)
                stroke.strokeCap = Paint.Cap.ROUND
                stroke.strokeWidth = 2f * d
                stroke.color = Color.argb((hv * a * 255).toInt(), Color.red(pal[0]), Color.green(pal[0]), Color.blue(pal[0]))
                c.drawCircle(kx, ky, (sw / 2f + 6.5f * d * sc) * hv, stroke)
            }
            icon.colorFilter = PorterDuffColorFilter(Pie.blend(if (v > 0.004f) Pie.readable(sc5) else pal[4], pal[3], hv), PorterDuff.Mode.SRC_IN)
            icon.alpha = (a * 255).toInt()
            c.drawBitmap(bmp, null, RectF(kx - z / 2, ky - z / 2, kx + z / 2, ky + z / 2), icon)
        }
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt().coerceIn(0, 255)
        return Color.argb(ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
}

/** Der schmale Griff am Rand: Berührung öffnet das Kreismenü. Beim Öffnen schrumpft der Strich weich weg. */
private class HandleView(ctx: Context, private val right: Boolean) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var prog = 0f // 0 sichtbar, 1 weg
    private var anim: ValueAnimator? = null
    var visibleBar = true
        set(v) { field = v; invalidate() }

    /** true: Strich verschwindet, false: er kommt zurück. */
    fun setOpen(open: Boolean) {
        anim?.cancel()
        val to = if (open) 1f else 0f
        anim = ValueAnimator.ofFloat(prog, to).apply {
            duration = if (open) 220L else 380L
            interpolator = if (open) android.view.animation.AccelerateDecelerateInterpolator() else OvershootInterpolator(1.6f)
            startDelay = if (open) 0L else 120L
            addUpdateListener { prog = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(c: Canvas) {
        if (!visibleBar) return
        val bw = 4f * d * (1f - 0.7f * prog.coerceIn(0f, 1f))
        val inset = 5f * d
        val shift = (if (right) 1f else -1f) * prog * 10f * d
        val x1 = (if (right) width - inset - bw else inset) + shift
        val len = (height - 12f * d) * (1f - 0.65f * prog.coerceIn(0f, 1f))
        val top = (height - len) / 2f
        val lc = Pie.palette(context)[0]
        p.color = Color.argb(((1f - prog.coerceIn(0f, 1f)) * 235).toInt(), Color.red(lc), Color.green(lc), Color.blue(lc))
        c.drawRoundRect(RectF(x1, top, x1 + bw, top + len), bw / 2, bw / 2, p)
    }
}

/** Verwaltet Griffe und Menü-Fenster des Kreismenüs. */
internal class PieHost(private val ctx: Context, private val windowType: Int, private val scope: CoroutineScope) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var leftV: HandleView? = null
    private var rightV: HandleView? = null
    private var activeHandle: HandleView? = null
    private var job: Job? = null
    private var pie: PieView? = null
    private var lastS: IslandSettings? = null
    private var lastRot = 0

    private val watch = object : Runnable {
        override fun run() {
            if (pie == null) lastS?.let { apply(it, lastRot) }
            main.postDelayed(this, 1500L)
        }
    }

    fun start() {
        job = scope.launch {
            combine(IslandBus.settings, IslandBus.rotation) { s, r -> s to r }.collect { (s, r) -> apply(s, r) }
        }
        main.postDelayed(watch, 1500L)
    }

    fun stop() {
        job?.cancel(); job = null
        main.removeCallbacksAndMessages(null)
        removePie()
        leftV?.let { runCatching { wm.removeView(it) } }; leftV = null
        rightV?.let { runCatching { wm.removeView(it) } }; rightV = null
    }

    @Suppress("DEPRECATION")
    private fun metrics(): DisplayMetrics = DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }

    private fun apply(s: IslandSettings, rot: Int) {
        lastS = s; lastRot = rot
        val land = rot == 1 || rot == 3
        val locked = (ctx.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true
        val hide = !s.pieOn || (s.pieHideLand && land) || (s.pieHideLock && locked)
        val wantL = !hide && (s.pieSide == 0 || s.pieSide == 2)
        val wantR = !hide && (s.pieSide == 1 || s.pieSide == 2)
        leftV = place(leftV, false, wantL, s)
        rightV = place(rightV, true, wantR, s)
    }

    private fun place(cur: HandleView?, right: Boolean, want: Boolean, s: IslandSettings): HandleView? {
        if (!want) {
            cur?.let { runCatching { wm.removeView(it) } }
            return null
        }
        val dm = metrics()
        val d = dm.density
        val w = (26f * d).toInt()
        val h = (s.pieSize * d).toInt().coerceAtLeast((40f * d).toInt())
        val y = ((dm.heightPixels * s.pieY / 100f) - h / 2f).toInt().coerceIn(0, (dm.heightPixels - h).coerceAtLeast(0))
        val x = if (right) dm.widthPixels - w else 0
        val v = cur ?: HandleView(ctx, right).also { hv ->
            hv.setOnTouchListener { _, ev -> touch(hv, right, ev) }
            hv.addOnLayoutChangeListener { view, l, t, r, b, _, _, _, _ ->
                view.systemGestureExclusionRects = listOf(Rect(0, 0, r - l, b - t))
            }
        }
        v.visibleBar = s.pieHandle
        val lp = (v.layoutParams as? WindowManager.LayoutParams) ?: WindowManager.LayoutParams(
            w, h, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        lp.width = w; lp.height = h; lp.x = x; lp.y = y
        if (cur == null) runCatching { wm.addView(v, lp) } else runCatching { wm.updateViewLayout(v, lp) }
        return v
    }

    private fun touch(v: HandleView, right: Boolean, ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activeHandle = v
                v.setOpen(true)
                openPie(right, ev.rawY)
            }
            MotionEvent.ACTION_MOVE -> pie?.update(ev.rawX, ev.rawY)
            MotionEvent.ACTION_UP -> closePie(true)
            MotionEvent.ACTION_CANCEL -> closePie(false)
        }
        return true
    }

    private fun openPie(right: Boolean, y: Float) {
        removePie()
        val s = lastS ?: return
        val items = Pie.items(if (right) s.pieRight else s.pieLeft)
        if (items.isEmpty()) { activeHandle?.setOpen(false); return }
        val dm = metrics()
        val v = PieView(
            ctx, items, right, if (right) dm.widthPixels.toFloat() else 0f, y, s.pieScale, s.pieHaptic, s.pieTop, s.pieBottom,
            onPick = { key -> QuickActions.runAction(ctx, key) },
            onClosed = { removePie() },
        )
        val lp = WindowManager.LayoutParams(
            dm.widthPixels, dm.heightPixels, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; this.x = 0; this.y = 0 }
        if (runCatching { wm.addView(v, lp) }.isSuccess) {
            pie = v
            v.begin()
            if (s.pieHaptic) QuickActions.haptic(ctx, 1)
        } else activeHandle?.setOpen(false)
    }

    private fun closePie(commit: Boolean) {
        val p = pie ?: return
        p.finish(commit)
        activeHandle?.setOpen(false)
        // Sicherung: Fenster nach der Animation auf jeden Fall entfernen
        main.postDelayed({ if (pie === p) removePie() }, 900L)
    }

    private fun removePie() {
        pie?.let { runCatching { wm.removeView(it) } }
        pie = null
    }
}
