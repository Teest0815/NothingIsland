package dev.nothingisland

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ein Stück im Kreismenü. */
internal class PieItem(val key: String, val name: String, val icon: Bitmap?, val tint: Boolean)

internal object Pie {
    const val MAX_SLOTS = 8

    /** Regler außen: 0 aus, 1 Medienlautstärke, 2 Klingelton, 3 Helligkeit. */
    val sliderNames = listOf("AUS", "MEDIEN", "KLINGELTON", "HELLIGKEIT")

    fun name(key: String): String = QuickActions.tile(key)?.name ?: key

    fun items(csv: String): List<PieItem> = csv.split(',').filter { it.isNotBlank() && !it.startsWith("slider:") }.take(MAX_SLOTS).mapNotNull { key ->
        val t = QuickActions.tile(key) ?: return@mapNotNull null
        if (key.startsWith("app:")) {
            val bmp = QuickActions.appIcon(key.removePrefix("app:"))?.asAndroidBitmap()
            PieItem(key, t.name, bmp ?: QuickActions.icon("app").asAndroidBitmap(), bmp == null)
        } else PieItem(key, t.name, QuickActions.icon(t.icon).asAndroidBitmap(), true)
    }

    fun sliderIcon(kind: Int): Bitmap? = when (kind) {
        1 -> QuickActions.icon("speaker")
        2 -> QuickActions.icon("bell")
        3 -> QuickActions.icon("sun")
        else -> null
    }?.asAndroidBitmap()

    fun canBrightness(ctx: Context) = Settings.System.canWrite(ctx)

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
    private val r0 = 46f * d * sc
    private val r1 = 56f * d * sc
    private val rr = 132f * d * sc
    private val sw = 30f * d * sc
    private val sr0 = rr + 12f * d * sc
    private val sx = if (fromRight) -1f else 1f
    private val n = items.size.coerceAtLeast(1)
    private val step = 180f / n
    private val ay: Float
    private val startY = ay0

    private val open = Spr(0f, 0f, 1f)
    private val os = Array(n) { Spr() }
    private val sl = Spr()
    private val hov = Array(n) { Spr() }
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
    private val topIcon = Pie.sliderIcon(topKind)
    private val botIcon = Pie.sliderIcon(bottomKind)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { pathEffect = CornerPathEffect(15f * d * sc) }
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
                for (i in 0 until n) if (el >= i * 24L) os[i].t = 1f
                if (el >= 110L) sl.t = 1f
            }
            open.step(dt, 380f, 24f)
            os.forEach { it.step(dt, 430f, 22f) }
            sl.step(dt, 300f, 22f)
            hov.forEach { it.step(dt, 520f, 30f) }
            lab.step(dt, 520f, 28f)
            invalidate()
            if (closing && open.x < 0.02f && os.all { it.x < 0.03f } && !closedSent) { closedSent = true; running = false; onClosed(); return }
            val done = open.settled() && os.all { it.settled() } && sl.settled() && hov.all { it.settled() } && lab.settled()
            if (done) running = false else postOnAnimation(this)
        }
    }

    private fun phiOf(dx: Float, dy: Float) = Math.toDegrees(atan2(dy.toDouble(), (sx * dx).toDouble())).toFloat()

    /** Position des Fingers (Bildschirmkoordinaten). */
    fun update(x: Float, y: Float) {
        if (closing) return
        fx = x; fy = y
        if (!armed && hypot(x - startX, y - startY) > 14f * d) armed = true
        val dx = x - ax
        val dy = y - ay
        val dist = hypot(dx, dy)
        val phi = phiOf(dx, dy)
        var ns = -1
        var nSlider = 0
        if (armed && dist >= r0 * 0.7f) {
            if (dist > rr + 6f * d * sc && (topOk || botOk)) {
                if (phi < -6f && topOk) nSlider = 1
                else if (phi > 6f && botOk) nSlider = 2
            } else if (abs(phi) <= 100f) {
                ns = ((phi.coerceIn(-89.9f, 89.9f) + 90f) / step).toInt().coerceIn(0, n - 1)
            }
        }
        if (ns != sel || nSlider != slActive) {
            val changed = ns != sel || nSlider != slActive
            sel = ns
            slActive = nSlider
            hov.forEachIndexed { i, s -> s.t = if (i == sel) 1f else 0f }
            if (sel >= 0) { labelText = items[sel].name; lab.t = 1f }
            else if (slActive == 0) lab.t = 0f
            if (changed && (sel >= 0 || slActive > 0) && haptic) QuickActions.haptic(ctx, 1)
        }
        if (slActive > 0) {
            val kind = if (slActive == 1) topKind else bottomKind
            val v = if (slActive == 1) ((phi.coerceIn(-84f, -8f) + 84f) / 76f) else ((84f - phi.coerceIn(8f, 84f)) / 76f)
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
        val pick = if (commit && sel >= 0) items[sel].key else null
        closing = true
        open.t = 0f
        sl.t = 0f
        os.forEach { it.t = 0f }
        hov.forEach { it.t = 0f }
        lab.t = 0f
        sel = -1; slActive = 0
        kick()
        if (pick != null) onPick(pick)
    }

    private fun arcDraw(c: Canvas, rect: RectF, pa: Float, pb: Float, p: Paint) {
        val start = if (fromRight) 180f - pb else pa
        c.drawArc(rect, start, pb - pa, false, p)
    }

    override fun onDraw(c: Canvas) {
        val o = open.x
        val oa = o.coerceIn(0f, 1f)
        if (oa <= 0.003f) return
        fill.style = Paint.Style.FILL
        fill.color = Color.argb((0.5f * oa * 255).toInt(), 0, 0, 0)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)

        // Mittelscheibe mit Uhrzeit
        c.save()
        c.scale(0.6f + 0.4f * o, 0.6f + 0.4f * o, ax, ay)
        fill.color = Color.argb((0.94f * oa * 255).toInt(), 20, 20, 20)
        c.drawCircle(ax, ay, r0, fill)
        stroke.color = Color.argb((0.18f * oa * 255).toInt(), 255, 255, 255)
        stroke.strokeWidth = 1f * d
        c.drawCircle(ax, ay, r0, stroke)
        big.textSize = 17f * d * sc
        big.color = Color.argb((oa * 255).toInt(), 255, 255, 255)
        small.textSize = 10f * d * sc
        small.color = Color.argb((0.65f * oa * 255).toInt(), 255, 255, 255)
        val tx = ax + sx * r0 * 0.42f
        c.drawText(timeText, tx, ay + 2f * d, big)
        c.drawText(dateText, tx, ay + 16f * d * sc, small)
        c.restore()

        // Kacheln
        val gap = 1.6f
        val order = (0 until n).sortedBy { if (it == hov.indices.maxByOrNull { k -> hov[k].x }) 1 else 0 }
        for (i in order) {
            val s = os[i].x.coerceAtLeast(0f)
            if (s <= 0.004f) continue
            val h = hov[i].x.coerceIn(0f, 1.2f)
            val mid = -90f + (i + 0.5f) * step
            val a1 = mid - step / 2f + gap
            val a2 = mid + step / 2f - gap
            val start = if (fromRight) 180f - a2 else a1
            val sweep = a2 - a1
            val grow = 1f + 0.07f * h
            c.save()
            c.scale(s * grow, s * grow, ax, ay)
            path.reset()
            rectO.set(ax - rr, ay - rr, ax + rr, ay + rr)
            rectI.set(ax - r1, ay - r1, ax + r1, ay + r1)
            path.arcTo(rectO, start, sweep)
            path.arcTo(rectI, start + sweep, -sweep)
            path.close()
            val hv = h.coerceIn(0f, 1f)
            val alpha = s.coerceIn(0f, 1f)
            tile.style = Paint.Style.FILL
            tile.color = mix(Color.argb((0.92f * alpha * 255).toInt(), 28, 28, 28), Color.argb((alpha * 255).toInt(), 240, 240, 240), hv)
            c.drawPath(path, tile)
            val rad = Math.toRadians(mid.toDouble())
            val rm = (rr + r1) / 2f
            val cx = ax + sx * rm * cos(rad).toFloat()
            val cy = ay + rm * sin(rad).toFloat()
            items[i].icon?.let { bmp ->
                val z = 26f * d * sc
                val dark = items[i].tint && hv > 0.5f
                icon.colorFilter = if (items[i].tint) PorterDuffColorFilter(if (dark) Color.BLACK else Color.WHITE, PorterDuff.Mode.SRC_IN) else null
                icon.alpha = (alpha * 255).toInt()
                c.drawBitmap(bmp, null, RectF(cx - z / 2, cy - z / 2, cx + z / 2, cy + z / 2), icon)
            }
            c.restore()
        }

        // Regler außen
        val sa = sl.x.coerceIn(0f, 1f)
        if (sa > 0.004f) {
            c.save()
            c.scale(0.85f + 0.15f * sl.x, 0.85f + 0.15f * sl.x, ax, ay)
            if (topOk) slider(c, true, valTop, topIcon, sa)
            if (botOk) slider(c, false, valBot, botIcon, sa)
            c.restore()
        }

        // Beschriftung ganz oben
        val la = lab.x.coerceIn(0f, 1f)
        if (la > 0.01f && labelText.isNotEmpty()) {
            big.textSize = 14f * d
            val tw = big.measureText(labelText)
            val ph = 40f * d
            val pw = tw + 40f * d
            val cx = width / 2f
            val cy = 82f * d + (1f - la) * -10f * d
            val k = 0.85f + 0.15f * lab.x
            c.save()
            c.scale(k, k, cx, cy)
            fill.color = Color.argb((la * 255).toInt(), 244, 244, 240)
            c.drawRoundRect(RectF(cx - pw / 2, cy - ph / 2, cx + pw / 2, cy + ph / 2), ph / 2, ph / 2, fill)
            big.color = Color.argb((la * 255).toInt(), 12, 12, 12)
            c.drawText(labelText, cx, cy + 5f * d, big)
            c.restore()
        }
        // Finger
        if (armed && !closing) {
            fill.color = Color.argb((0.28f * oa * 255).toInt(), 255, 255, 255)
            c.drawCircle(fx, fy, 9f * d, fill)
        }
    }

    /** Ein Regler als Bogen außen: Spur dunkel, Füllung hell, Symbol sitzt am Griff. */
    private fun slider(c: Canvas, top: Boolean, v: Float, ic: Bitmap?, a: Float) {
        val mid = sr0 + sw / 2f
        rectA.set(ax - mid, ay - mid, ax + mid, ay + mid)
        val pa = if (top) -84f else 8f
        val pb = if (top) -8f else 84f
        val active = (if (top) slActive == 1 else slActive == 2)
        stroke.strokeWidth = sw
        stroke.color = Color.argb((0.88f * a * 255).toInt(), 24, 24, 24)
        arcDraw(c, rectA, pa, pb, stroke)
        val kp = if (top) -84f + 76f * v else 84f - 76f * v
        // Füllung vom Randende bis zum Griff
        val fa = if (top) -84f else kp
        val fb = if (top) kp else 84f
        if (fb - fa > 0.5f) {
            stroke.color = Color.argb((a * (if (active) 255 else 225)).toInt(), 238, 238, 234)
            arcDraw(c, rectA, fa, fb, stroke)
        }
        val rad = Math.toRadians(kp.toDouble())
        val kx = ax + sx * mid * cos(rad).toFloat()
        val ky = ay + mid * sin(rad).toFloat()
        // Griff-Strich quer zum Bogen
        stroke.strokeWidth = 3f * d
        stroke.color = Color.argb((a * 255).toInt(), 255, 255, 255)
        val ix = ax + sx * (sr0 - 3f * d) * cos(rad).toFloat()
        val iy = ay + (sr0 - 3f * d) * sin(rad).toFloat()
        val ox = ax + sx * (sr0 + sw + 3f * d) * cos(rad).toFloat()
        val oy = ay + (sr0 + sw + 3f * d) * sin(rad).toFloat()
        c.drawLine(ix, iy, ox, oy, stroke)
        ic?.let { bmp ->
            val z = 18f * d * sc
            val onLight = v > 0.1f
            icon.colorFilter = PorterDuffColorFilter(if (onLight) Color.rgb(20, 20, 20) else Color.WHITE, PorterDuff.Mode.SRC_IN)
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
        p.color = Color.argb(((1f - prog.coerceIn(0f, 1f)) * 130).toInt(), 255, 255, 255)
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
