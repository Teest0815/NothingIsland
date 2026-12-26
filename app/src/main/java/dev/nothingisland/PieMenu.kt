package dev.nothingisland

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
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
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ein Stück im Kreismenü. [slider]: 0 keiner, 1 Medienlautstärke, 2 Klingelton-Lautstärke. */
internal class PieItem(val key: String, val name: String, val icon: Bitmap?, val tint: Boolean, val slider: Int)

internal object Pie {
    const val MAX_SLOTS = 8

    val sliderKeys = listOf("slider:media", "slider:ring")

    fun name(key: String): String = when (key) {
        "slider:media" -> "Lautstärke (Schieberegler)"
        "slider:ring" -> "Klingelton (Schieberegler)"
        else -> QuickActions.tile(key)?.name ?: key
    }

    fun items(csv: String): List<PieItem> = csv.split(',').filter { it.isNotBlank() }.take(MAX_SLOTS).mapNotNull { key ->
        when (key) {
            "slider:media" -> PieItem(key, "Lautstärke", QuickActions.icon("speaker").asAndroidBitmap(), true, 1)
            "slider:ring" -> PieItem(key, "Klingelton", QuickActions.icon("bell").asAndroidBitmap(), true, 2)
            else -> {
                val t = QuickActions.tile(key) ?: return@mapNotNull null
                if (key.startsWith("app:")) {
                    val bmp = QuickActions.appIcon(key.removePrefix("app:"))?.asAndroidBitmap()
                    PieItem(key, t.name, bmp ?: QuickActions.icon("app").asAndroidBitmap(), bmp == null, 0)
                } else PieItem(key, t.name, QuickActions.icon(t.icon).asAndroidBitmap(), true, 0)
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
 * Das Kreismenü: ein Halbring, der vom Rand aufgeht. Der Finger gleitet auf ein Stück, loslassen löst es aus.
 * Die Ansicht fängt selbst keine Berührungen ab (die kommen vom Griff), sie zeichnet nur.
 */
internal class PieView(
    ctx: Context,
    private val items: List<PieItem>,
    private val fromRight: Boolean,
    private val ax: Float,
    ay0: Float,
    scalePct: Int,
    private val haptic: Boolean,
    private val onPick: (String) -> Unit,
    private val onClosed: () -> Unit,
) : View(ctx) {

    private val d = ctx.resources.displayMetrics.density
    private val sc = scalePct / 100f
    private val r0 = 46f * d * sc
    private val rr = 132f * d * sc
    private val sx = if (fromRight) -1f else 1f
    private val n = items.size.coerceAtLeast(1)
    private val step = 180f / n
    private val ay: Float
    private val startY: Float = ay0

    private val open = Spr(0f, 0f, 1f)
    private val hov = Array(n) { Spr() }
    private val vals = FloatArray(n)
    private var sel = -1
    private var armed = false
    private var startX = ax
    private var fx = ax
    private var fy = ay0
    private var closing = false
    private var closedSent = false
    private var running = false
    private var last = 0L
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val ctxRef = ctx

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textSize = 12f * d; textAlign = Paint.Align.CENTER; letterSpacing = 0.08f
    }
    private val path = Path()
    private val rectO = RectF()
    private val rectI = RectF()

    init {
        val h = ctx.resources.displayMetrics.heightPixels.toFloat()
        val m = rr + 24f * d
        ay = if (h > 2 * m) ay0.coerceIn(m, h - m) else h / 2f
        items.forEachIndexed { i, it ->
            if (it.slider > 0) {
                val st = if (it.slider == 1) AudioManager.STREAM_MUSIC else AudioManager.STREAM_RING
                vals[i] = runCatching { am.getStreamVolume(st).toFloat() / am.getStreamMaxVolume(st).coerceAtLeast(1) }.getOrDefault(0f)
            }
        }
    }

    /** Nach dem Einfügen ins Fenster starten (Aufklapp-Animation). */
    fun begin() = kick()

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
            open.step(dt, 380f, 24f)
            hov.forEach { it.step(dt, 520f, 30f) }
            invalidate()
            val done = open.settled() && hov.all { it.settled() }
            if (closing && open.x < 0.02f && !closedSent) { closedSent = true; running = false; onClosed(); return }
            if (done) running = false else postOnAnimation(this)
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
        val phi = Math.toDegrees(atan2(dy.toDouble(), (sx * dx).toDouble())).toFloat()
        val ns = if (!armed || dist < r0 * 0.6f || abs(phi) > 100f) -1
        else ((phi.coerceIn(-89.9f, 89.9f) + 90f) / step).toInt().coerceIn(0, n - 1)
        if (ns != sel) {
            sel = ns
            hov.forEachIndexed { i, s -> s.t = if (i == sel) 1f else 0f }
            if (sel >= 0 && haptic) QuickActions.haptic(ctxRef, 1)
        }
        if (sel >= 0 && items[sel].slider > 0) {
            val f = ((dist - r0) / (rr * 1.1f - r0)).coerceIn(0f, 1f)
            if (abs(f - vals[sel]) > 0.001f) {
                vals[sel] = f
                val st = if (items[sel].slider == 1) AudioManager.STREAM_MUSIC else AudioManager.STREAM_RING
                runCatching { am.setStreamVolume(st, (f * am.getStreamMaxVolume(st)).roundToInt(), 0) }
            }
        }
        kick()
    }

    fun finish(commit: Boolean) {
        if (closing) return
        val pick = if (commit && sel >= 0 && items[sel].slider == 0) items[sel].key else null
        closing = true
        open.t = 0f
        hov.forEach { it.t = 0f }
        sel = -1
        kick()
        if (pick != null) onPick(pick)
    }

    override fun onDraw(c: Canvas) {
        val o = open.x
        val oa = o.coerceIn(0f, 1f)
        if (oa <= 0.003f) return
        // Abdunkeln
        fill.style = Paint.Style.FILL
        fill.color = Color.argb((0.46f * oa * 255).toInt(), 0, 0, 0)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val half = step / 2f - 1.4f
        val ro = rr * o
        val ri = r0 * (0.55f + 0.45f * o)
        // Punktebogen außen (Nothing-Stil)
        dot.color = Color.argb((0.34f * oa * 255).toInt(), 255, 255, 255)
        var a = -90f
        while (a <= 90f) {
            val rad = Math.toRadians(a.toDouble())
            val px = ax + sx * (ro + 16f * d * sc) * cos(rad).toFloat()
            val py = ay + (ro + 16f * d * sc) * sin(rad).toFloat()
            c.drawCircle(px, py, 1.5f * d, dot)
            a += 6f
        }
        for (i in 0 until n) {
            val h = hov[i].x.coerceIn(0f, 1.2f)
            val mid = -90f + (i + 0.5f) * step
            val a1 = mid - half
            val a2 = mid + half
            val outer = ro + h * 10f * d * sc
            val inner = ri - h * 2f * d
            val item = items[i]
            val start = if (fromRight) 180f - a2 else a1
            val sweep = a2 - a1
            path.reset()
            rectO.set(ax - outer, ay - outer, ax + outer, ay + outer)
            rectI.set(ax - inner, ay - inner, ax + inner, ay + inner)
            path.arcTo(rectO, start, sweep)
            path.arcTo(rectI, start + sweep, -sweep)
            path.close()
            fill.style = Paint.Style.FILL
            val hv = h.coerceIn(0f, 1f)
            val base = Color.argb((0.86f * oa * 255).toInt(), 18, 18, 18)
            fill.color = if (item.slider == 0) blend(base, Color.argb((oa * 255).toInt(), 255, 255, 255), hv) else base
            c.drawPath(path, fill)
            if (item.slider > 0) {
                // Lautstärke als gefüllter Teil des Stücks, von innen nach außen
                val fo = inner + (outer - inner) * vals[i].coerceIn(0f, 1f)
                if (fo > inner + 1f) {
                    val rf = RectF(ax - fo, ay - fo, ax + fo, ay + fo)
                    path.reset()
                    path.arcTo(rf, start, sweep)
                    path.arcTo(rectI, start + sweep, -sweep)
                    path.close()
                    fill.color = Color.argb(((0.55f + 0.4f * hv) * oa * 255).toInt(), 215, 25, 33)
                    c.drawPath(path, fill)
                }
            }
            line.color = Color.argb(((0.16f + 0.3f * hv) * oa * 255).toInt(), 255, 255, 255)
            path.reset()
            path.arcTo(rectO, start, sweep)
            path.arcTo(rectI, start + sweep, -sweep)
            path.close()
            c.drawPath(path, line)
            // Symbol
            val rm = (inner + outer) / 2f
            val rad = Math.toRadians(mid.toDouble())
            val cx = ax + sx * rm * cos(rad).toFloat()
            val cy = ay + rm * sin(rad).toFloat()
            item.icon?.let { bmp ->
                val sz = 26f * d * sc * (0.9f + 0.18f * hv)
                val dark = item.slider == 0 && item.tint && hv > 0.5f
                icon.colorFilter = if (item.tint) PorterDuffColorFilter(if (dark) Color.BLACK else Color.WHITE, PorterDuff.Mode.SRC_IN) else null
                icon.alpha = (oa * 255).toInt()
                c.drawBitmap(bmp, null, RectF(cx - sz / 2, cy - sz / 2, cx + sz / 2, cy + sz / 2), icon)
            }
        }
        // Beschriftung des gewählten Stücks
        val s = sel
        if (s >= 0 && !closing) {
            val it = items[s]
            val label = (if (it.slider > 0) it.name + " " + (vals[s] * 100).roundToInt() + "%" else it.name).uppercase()
            val mid = -90f + (s + 0.5f) * step
            val rad = Math.toRadians(mid.toDouble())
            val rl = ro + 40f * d * sc
            var lx = ax + sx * rl * cos(rad).toFloat()
            val ly = ay + rl * sin(rad).toFloat()
            val tw = text.measureText(label)
            val pad = 10f * d
            lx = lx.coerceIn(tw / 2 + pad + 8f * d, width - tw / 2 - pad - 8f * d)
            val r = RectF(lx - tw / 2 - pad, ly - 13f * d, lx + tw / 2 + pad, ly + 13f * d)
            fill.color = Color.WHITE
            c.drawRoundRect(r, 13f * d, 13f * d, fill)
            text.color = Color.BLACK
            c.drawText(label, lx, ly + 4.2f * d, text)
        }
        // Finger
        if (armed && !closing) {
            fill.color = Color.argb((0.3f * oa * 255).toInt(), 255, 255, 255)
            c.drawCircle(fx, fy, 9f * d, fill)
        }
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt().coerceIn(0, 255)
        return Color.argb(ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
}

/** Der schmale Griff am Rand: Berührung öffnet das Kreismenü. */
private class HandleView(ctx: Context, private val right: Boolean) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    var visibleBar = true
        set(v) { field = v; invalidate() }
    var pressedNow = false
        set(v) { field = v; invalidate() }

    override fun onDraw(c: Canvas) {
        if (!visibleBar) return
        val bw = 4f * d
        val inset = 5f * d
        val x1 = if (right) width - inset - bw else inset
        p.color = Color.argb(if (pressedNow) 230 else 120, 255, 255, 255)
        c.drawRoundRect(RectF(x1, 6f * d, x1 + bw, height - 6f * d), bw / 2, bw / 2, p)
    }
}

/** Verwaltet Griffe und Menü-Fenster des Kreismenüs. */
internal class PieHost(private val ctx: Context, private val windowType: Int, private val scope: CoroutineScope) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var leftV: HandleView? = null
    private var rightV: HandleView? = null
    private var job: Job? = null
    private var pie: PieView? = null
    private var pieParams: WindowManager.LayoutParams? = null
    private var lastS: IslandSettings? = null
    private var lastRot = 0

    private val watch = object : Runnable {
        override fun run() {
            lastS?.let { apply(it, lastRot) }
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
        closePie(false)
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
                v.pressedNow = true
                openPie(right, ev.rawY)
            }
            MotionEvent.ACTION_MOVE -> pie?.update(ev.rawX, ev.rawY)
            MotionEvent.ACTION_UP -> { v.pressedNow = false; closePie(true) }
            MotionEvent.ACTION_CANCEL -> { v.pressedNow = false; closePie(false) }
        }
        return true
    }

    private fun openPie(right: Boolean, y: Float) {
        closePie(false)
        val s = lastS ?: return
        val items = Pie.items(if (right) s.pieRight else s.pieLeft)
        if (items.isEmpty()) return
        val dm = metrics()
        val v = PieView(
            ctx, items, right, if (right) dm.widthPixels.toFloat() else 0f, y, s.pieScale, s.pieHaptic,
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
            pie = v; pieParams = lp
            v.begin()
            if (s.pieHaptic) QuickActions.haptic(ctx, 1)
        }
    }

    private fun closePie(commit: Boolean) {
        val p = pie ?: return
        p.finish(commit)
        // Sicherung: Fenster nach der Animation auf jeden Fall entfernen
        main.postDelayed({ if (pie === p) removePie() }, 900L)
    }

    private fun removePie() {
        pie?.let { runCatching { wm.removeView(it) } }
        pie = null
        pieParams = null
    }
}
