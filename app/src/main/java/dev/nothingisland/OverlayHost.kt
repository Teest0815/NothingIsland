package dev.nothingisland

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Lifecycle-Owner, damit Compose außerhalb einer Activity (im Service-Overlay) laufen kann. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun start() {
        controller.performAttach()
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}

/**
 * Hostet die Island als Fenster. [windowType] ist entweder TYPE_APPLICATION_OVERLAY
 * (Benachrichtigungs-Dienst) oder TYPE_ACCESSIBILITY_OVERLAY (Barrierefreiheits-Dienst,
 * liegt über der Statusleiste).
 */
class OverlayHost(
    private val context: Context,
    private val windowType: Int,
    private val scope: CoroutineScope,
) {
    private var windowManager: WindowManager? = null
    private var overlay: ComposeView? = null
    private var bigAtLock = false
    private var compositionDisposed = false
    private var params: WindowManager.LayoutParams? = null
    private var owner: OverlayOwner? = null
    private var layoutJob: Job? = null
    private var touchView: View? = null
    private var grabView: View? = null
    private var grabParams: WindowManager.LayoutParams? = null
    private var grabJob: Job? = null
    private var replyView: ComposeView? = null
    private var replyRot = -1
    private var replyScrim: View? = null
    private var replyJob: Job? = null
    private var lockReceiver: BroadcastReceiver? = null
    private var displayListener: android.hardware.display.DisplayManager.DisplayListener? = null
    private var touchParams: WindowManager.LayoutParams? = null
    private var touchView2: View? = null
    private var touchParams2: WindowManager.LayoutParams? = null
    private var lastAx = Int.MIN_VALUE
    private var lastAy = Int.MIN_VALUE

    // ---- Vollbild-Erkennung: 1-Pixel-Fenster ohne LAYOUT_IN_SCREEN. Es sitzt unter der Statusleiste (y > 0),
    // und rutscht auf y = 0, sobald die Statusleiste ausgeblendet ist. Wurde nie y > 0 gemessen, wird nie ausgeblendet.
    private var probe: View? = null
    private var probeMax = 0
    private var probeLast = false
    private val probeHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var probeJob: Job? = null
    private var probeRunning = false
    private val probeTick = object : Runnable {
        override fun run() {
            sampleProbe()
            probeHandler.postDelayed(this, if (IslandBus.lowPower.value) 1500L else 700L)
        }
    }

    /** Die Messschleife läuft nur, wenn "Bei Vollbild ausblenden" an und der Bildschirm an ist. */
    private fun updateProbeLoop() {
        val want = probe != null && IslandBus.settings.value.hideFullscreen && IslandBus.screenOn.value
        if (want && !probeRunning) {
            probeRunning = true
            probeHandler.postDelayed(probeTick, 300L)
        } else if (!want && probeRunning) {
            probeRunning = false
            probeHandler.removeCallbacks(probeTick)
            if (!IslandBus.settings.value.hideFullscreen) {
                probeLast = false
                IslandBus.setFullscreen(false)
            }
        }
    }

    private fun sampleProbe() {
        if (!IslandBus.settings.value.hideFullscreen) {
            probeLast = false
            IslandBus.setFullscreen(false)
            return
        }
        val v = probe ?: return
        if (!v.isAttachedToWindow) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        if (pm?.isInteractive == false) return
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        val y = loc[1]
        if (y > probeMax) probeMax = y
        val fs = probeMax > 0 && y < probeMax / 2
        // Erst nach zwei gleichen Messungen umschalten (kein Flackern bei Übergängen).
        if (fs == probeLast) IslandBus.setFullscreen(fs)
        probeLast = fs
    }

    fun show(): Boolean {
        if (overlay != null) return true
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val lifecycleOwner = OverlayOwner().also { it.start() }

        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent { IslandHost() }
        }

        val d0 = context.resources.displayMetrics.density
        val (w0, h0, sp0) = IslandBus.windowSize.value
        val lp = WindowManager.LayoutParams(
            (w0 * d0).toInt().coerceAtLeast(1),
            (h0 * d0).toInt().coerceAtLeast(1),
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                // Erlaubt Positionen bis ganz oben, auch im Bereich der Kamera-Aussparung.
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            // Links verankert: Beim Größenwechsel bewegt sich nur die rechte Kante, nichts springt seitlich.
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            val s = IslandBus.settings.value
            val d = context.resources.displayMetrics.density
            x = (sp0 * d0).toInt()
            y = (s.windowTop * d).toInt()
        }

        val added = runCatching { wm.addView(view, lp) }.isSuccess
        if (!added) {
            lifecycleOwner.stop()
            return false
        }
        windowManager = wm
        overlay = view
        params = lp
        owner = lifecycleOwner

        // Unsichtbares Touch-Fenster genau über der Pille: reicht Touches an die Compose-UI weiter.
        val tv = View(context)
        tv.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                // Solange das Antwort-/Notiz-Fenster offen ist, entscheidet dieses selbst: Tipps in sein Fenster
                // und auf die Tastatur sind für das Touch-Fenster der Pille sonst "außerhalb" und würden alles schließen.
                if (IslandBus.replyTarget.value == null) IslandBus.collapse()
                false
            } else {
                val a = params
                val b = touchParams
                if (a != null && b != null) {
                    val copy = MotionEvent.obtain(ev)
                    copy.offsetLocation((b.x - a.x).toFloat(), (b.y - a.y).toFloat())
                    overlay?.dispatchTouchEvent(copy)
                    copy.recycle()
                }
                true
            }
        }
        val tp = WindowManager.LayoutParams(
            1, 1, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { wm.addView(tv, tp) }.isSuccess) {
            touchView = tv
            touchParams = tp
            updateLockState()
        }
        // Zweites Touch-Fenster für die Meldung oben in der Mitte (Querformat), gleiche Weiterleitung.
        val tv2 = View(context)
        tv2.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                false
            } else {
                val a = params
                val b = touchParams2
                if (a != null && b != null) {
                    val copy = MotionEvent.obtain(ev)
                    copy.offsetLocation((b.x - a.x).toFloat(), (b.y - a.y).toFloat())
                    overlay?.dispatchTouchEvent(copy)
                    copy.recycle()
                }
                true
            }
        }
        val tp2 = WindowManager.LayoutParams(
            1, 1, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { wm.addView(tv2, tp2) }.isSuccess) {
            touchView2 = tv2
            touchParams2 = tp2
        }
        // Zieh-Zone unter der kleinen Pille: ein Wisch, der hier beginnt, liegt unter dem Streifen, den das System für die
        // Schnelleinstellungen nimmt, und wirkt wie Ziehen an der Pille.
        val gv = View(context)
        var gStart = 0f
        var gStartX = 0f
        var gTime = 0L
        var gMode = 0 // 0 offen, 1 Ziehen nach unten (Island), 2 Wisch wird nach dem Loslassen an die App darunter wiederholt
        var gMoves = 0
        // Langes Drücken ohne Bewegung: sofort an die App weitergeben (statt erst beim Loslassen); Ziehen danach folgt live.
        val holdRun = Runnable {
            if (gMode == 0 && a11y() != null && !liveBroken && !fwd) {
                IslandBus.zlog("Halten: sofort weitergeben")
                gMode = 2
                IslandBus.endPull(true)
                startForward()
            }
        }
        gv.setOnTouchListener { _, ev ->
            val slop = 8f * context.resources.displayMetrics.density
            // Verlauf in Bildschirmkoordinaten merken (Fensterkoordinaten springen, wenn das Fenster verkleinert wird).
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) gSamples.clear()
            if (gSamples.size < 160) gSamples.add(floatArrayOf(ev.eventTime.toFloat(), ev.rawX, ev.rawY))
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    gStart = ev.rawY; gStartX = ev.rawX; gTime = ev.eventTime; gMode = 0
                    gMoves = 0
                    gHandler.removeCallbacks(holdRun)
                    gHandler.postDelayed(holdRun, 450L)
                    IslandBus.zlog("DOWN x=${ev.rawX.toInt()} y=${ev.rawY.toInt()}")
                    IslandBus.setPull(0f)
                }
                MotionEvent.ACTION_MOVE -> {
                    gMoves++
                    val dx = ev.rawX - gStartX
                    val dy = ev.rawY - gStart
                    // Erst beim ersten deutlichen Weg entscheiden: nach unten = Island, seitwärts oder nach oben = App.
                    val ax = kotlin.math.abs(dx)
                    val ay = kotlin.math.abs(dy)
                    if (gMode == 0 && (ax > slop || ay > slop)) {
                        // Langsame Wische zittern anfangs: Nach unten nur bei klar senkrechtem Weg, sonst erst bei mehr Weg entscheiden.
                        val far = maxOf(ax, ay) > slop * 2.5f
                        val down = dy > 0f && dy > ax * 2f
                        val other = dy < 0f || ax > ay * 2f || (far && ax >= dy)
                        val veryFar = maxOf(ax, ay) > slop * 5f
                        if (down && far) gMode = 1
                        else if (other && (far || dy < 0f || ax > ay * 2f)) gMode = 2
                        else if (veryFar) gMode = if (dy > ax) 1 else 2
                        if (gMode != 0) gHandler.removeCallbacks(holdRun)
                        if (gMode != 0) IslandBus.zlog((if (gMode == 1) "Entscheidung: Ziehen nach unten" else "Entscheidung: weitergeben") + " dx=${dx.toInt()} dy=${dy.toInt()}")
                        if (gMode == 2) { IslandBus.endPull(true); startForward() }
                    }
                    if (gMode == 1) IslandBus.setPull(dy.coerceAtLeast(0f))
                    else if (gMode == 2) fwdMove(ev.rawX, ev.rawY)
                }
                MotionEvent.ACTION_UP -> {
                    gHandler.removeCallbacks(holdRun)
                    IslandBus.zlog("UP modus=$gMode moves=$gMoves dauer=${ev.eventTime - gTime}ms")
                    when (gMode) {
                        1 -> IslandBus.endPull(false)
                        2 -> { armLiftSafety(); if (fwdLive) fwdEnd(ev.rawX, ev.rawY) else replaySwipe() }
                        else -> {
                            // Tippen oder Halten: Island nimmt nichts, die App darunter bekommt es.
                            IslandBus.endPull(true)
                            passTap(gStartX, gStart, if (ev.eventTime - gTime < 350L) 30L else (ev.eventTime - gTime).coerceAtMost(1500L))
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    gHandler.removeCallbacks(holdRun)
                    IslandBus.zlog("CANCEL (vom System) modus=$gMode moves=$gMoves dauer=${ev.eventTime - gTime}ms")
                    if (gMode == 2) { armLiftSafety(); onForwardCancel(ev.rawX, ev.rawY) } else IslandBus.endPull(true)
                }
            }
            true
        }
        val gp = WindowManager.LayoutParams(
            1, 1, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { wm.addView(gv, gp) }.isSuccess) {
            grabView = gv
            grabParams = gp
        }
        val pv = View(context)
        val pp = WindowManager.LayoutParams(
            1, 1, windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { wm.addView(pv, pp) }.isSuccess) {
            probe = pv
        }
        // Auf dem Sperrbildschirm ist die Island nicht antippbar.
        val rc = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                when (i?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        // Sofort und synchron unsichtbar machen: Compose zeichnet bei ausgeschaltetem Bildschirm keine
                        // Bilder mehr, die große Ansicht wäre sonst beim Aufwecken noch kurz zu sehen.
                        bigAtLock = IslandBus.quick.value || IslandBus.calc.value || IslandBus.note.value || IslandBus.qr.value ||
                            IslandBus.expanded.value || IslandBus.current.value != null || IslandBus.replyTarget.value != null
                        // Fenster ganz entfernen: Bei ausgeschaltetem Bildschirm entstehen keine neuen Bilder, das letzte
                        // Bild (mit der großen Bubble) bliebe sonst beim Aufwecken kurz stehen.
                        // Nur wenn etwas Großes offen war; bei der kleinen Pille allein bleibt das Fenster, kein Neuaufbau.
                        if (bigAtLock) overlay?.let { ov -> runCatching { windowManager?.removeViewImmediate(ov) }; compositionDisposed = true }
                        removeReply()
                        IslandBus.setScreenOn(false)
                        IslandBus.collapse()
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        IslandBus.setScreenOn(true)
                        IslandBus.lastWakeAt = System.currentTimeMillis()
                        // Nur nach etwas Großem hereinfedern; ist nur die kleine Pille da, bleibt sie ruhig stehen.
                        if (bigAtLock) IslandBus.bumpWake()
                        val ov = overlay
                        if (ov != null && compositionDisposed) {
                            compositionDisposed = false
                            // Neues Fenster, frisch aufgebaut: startet schon zugeklappt als kleine Pille.
                            params?.let { p -> runCatching { windowManager?.addView(ov, p) } }
                        }
                        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                        if (km?.isKeyguardLocked == true) IslandBus.closePanels()
                    }
                }
                updateProbeLoop()
                updateLockState()
            }
        }
        (context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.let { IslandBus.setScreenOn(it.isInteractive) }
        runCatching {
            val f = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            context.registerReceiver(rc, f)
            lockReceiver = rc
        }
        replyJob = scope.launch {
            IslandBus.replyTarget.collect { ev -> if (ev != null) showReply() else closeReplyAnimated() }
        }
        // Dreht sich das Gerät bei offenem Antwortfenster, wird es für die neue Lage neu aufgebaut.
        scope.launch {
            IslandBus.rotation.collect { r ->
                if (replyView != null && r != replyRot) {
                    removeReply()
                    if (IslandBus.replyTarget.value != null) showReply()
                }
            }
        }
        probeJob = scope.launch {
            IslandBus.settings.map { it.hideFullscreen }.distinctUntilChanged().collect { updateProbeLoop() }
        }
        // Drehung beobachten: im Querformat hängt die Island an der Kamera-Seite.
        val dmgr = context.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager
        fun readRotation() = runCatching {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
        }.getOrDefault(0)
        IslandBus.setRotation(readRotation())
        val dl = object : android.hardware.display.DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) {}
            override fun onDisplayRemoved(id: Int) {}
            override fun onDisplayChanged(id: Int) { IslandBus.setRotation(readRotation()) }
        }
        dmgr.registerDisplayListener(dl, android.os.Handler(android.os.Looper.getMainLooper()))
        displayListener = dl
        tapHandler.removeCallbacks(grabWatch)
        tapHandler.postDelayed(grabWatch, 1000L)
        grabJob = scope.launch {
            combine(IslandBus.grabRect, IslandBus.settings, IslandBus.rotation) { r, _, _ -> r }
                .collect { applyGrab(it) }
        }
        layoutJob = scope.launch {
            combine(IslandBus.settings, IslandBus.windowSize, IslandBus.touchRect, IslandBus.rotation, IslandBus.touchRect2) { st, size, r, rot, r2 -> arrayOf(st, size, r, rot, r2) }
                .collect { a ->
                    @Suppress("UNCHECKED_CAST")
                    applyLayout(a[0] as IslandSettings, a[1] as Triple<Float, Float, Float>, a[2] as FloatArray, a[3] as Int, a[4] as FloatArray)
                }
        }
        if (pieHost == null) pieHost = PieHost(context, windowType, scope).also { it.start() }
        return true
    }

    private var pieHost: PieHost? = null

    fun remove() {
        pieHost?.stop()
        pieHost = null
        probeJob?.cancel()
        probeJob = null
        probeRunning = false
        probeHandler.removeCallbacks(probeTick)
        probe?.let { v -> runCatching { windowManager?.removeView(v) } }
        probe = null
        IslandBus.setFullscreen(false)
        QuickActions.applyHeadsUp(context, false)
        replyJob?.cancel()
        replyJob = null
        removeReply()
        layoutJob?.cancel()
        layoutJob = null
        grabJob?.cancel()
        grabJob = null
        tapHandler.removeCallbacksAndMessages(null)
        grabView?.let { v -> runCatching { windowManager?.removeView(v) } }
        grabView = null
        grabParams = null
        displayListener?.let { l -> runCatching { (context.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).unregisterDisplayListener(l) } }
        displayListener = null
        lockReceiver?.let { r -> runCatching { context.unregisterReceiver(r) } }
        lockReceiver = null
        touchView?.let { v -> runCatching { windowManager?.removeView(v) } }
        touchView = null
        touchParams = null
        touchView2?.let { v -> runCatching { windowManager?.removeView(v) } }
        touchView2 = null
        touchParams2 = null
        overlay?.let { v -> runCatching { windowManager?.removeView(v) } }
        owner?.stop()
        overlay = null
        params = null
        owner = null
        windowManager = null
    }

    /** Eigenes, fokussierbares Fenster für die Texteingabe (die Island selbst nimmt nie den Fokus). */
    private fun showReply() {
        val wm = windowManager ?: return
        val lo = owner ?: return
        if (replyView != null) removeReply() // Rest eines alten Fensters: neu aufbauen statt hängen zu bleiben
        val dm = context.resources.displayMetrics
        val d = dm.density
        val s = IslandBus.settings.value
        val rotNow = IslandBus.rotation.value
        replyRot = rotNow
        val isNote0 = IslandBus.replyTarget.value?.noteSink != null
        val landAny = rotNow == 1 || rotNow == 3
        // Meldungen oben in der Mitte (Einstellung): Antwortfenster wie im Hochformat, Notizen bleiben senkrecht.
        val landTop = landAny && s.landTopAlert && !isNote0
        val landR = landAny && !landTop
        val bigW = minOf((if (landR) s.landBigW else s.expandedWidth).toFloat(), realScreenPx(context).first / d - 8f)
        val view = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(lo)
            setViewTreeSavedStateRegistryOwner(lo)
            setViewTreeViewModelStoreOwner(lo)
            setOnTouchListener { v, ev ->
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE && IslandBus.replyTarget.value?.noteSink != null) {
                    // Notiz: Ab Android 12 liefert Android für "außerhalb" keine Koordinaten mehr, Tippen auf die
                    // Tastatur ist dann nicht von Tippen daneben zu unterscheiden. Darum zählt es nur bei versteckter Tastatur.
                    val imeVisible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        v.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime()) == true
                    if (!imeVisible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) IslandBus.closeNoteAnimated()
                } else if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    // Tippen auf die Tastatur zählt nicht als "außerhalb": sonst schließt sich die Island beim Schreiben.
                    val h = dm.heightPixels
                    val imeH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        v.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.ime())?.bottom ?: 0
                    } else 0
                    val keyboardTop = if (imeH > 0) h - imeH else (h * 0.55f).toInt()
                    if (ev.rawY < keyboardTop) IslandBus.collapse()
                }
                false
            }
            setContent { ReplyBar() }
        }
        var imeReposition: ((Int) -> Unit)? = null
        if (IslandBus.replyTarget.value?.noteSink != null) {
            // Unsichtbare Fläche hinter dem Notiz-Fenster (nur über der Tastatur): Tippen darauf schließt die Notiz.
            val sv = View(context)
            sv.setOnTouchListener { _, ev ->
                if (ev.actionMasked == MotionEvent.ACTION_DOWN) IslandBus.closeNoteAnimated()
                true
            }
            val slp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                (dm.heightPixels * 0.5f).toInt(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.START }
            if (runCatching { wm.addView(sv, slp) }.isSuccess) {
                replyScrim = sv
                view.setOnApplyWindowInsetsListener { v, insets ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
                        imeReposition?.invoke(ime)
                        val hh = if (ime > 0) dm.heightPixels - ime else dm.heightPixels
                        if (slp.height != hh) {
                            slp.height = hh
                            replyScrim?.let { runCatching { wm.updateViewLayout(it, slp) } }
                        }
                    }
                    v.onApplyWindowInsets(insets)
                }
            }
        }
        // Feste Fenstergröße (Endhöhe): Das Aufklappen passiert nur im Inneren, das Fenster wird nie umgebaut.
        val sc = s.scale * s.expandedScale
        val fsc = s.scale * minOf(s.expandedScale, s.expandedFrameMax)
        val isNote = IslandBus.replyTarget.value?.noteSink != null
        val realPxR = realScreenPx(context)
        val shortDpR = realPxR.second / d
        val longDpR = realPxR.first / d
        val frameH = if (landR) landReplyH(s, isNote, shortDpR) else (if (isNote) 250f * fsc else 84f * fsc + 62f * sc)
        val lp = WindowManager.LayoutParams(
            ((bigW + 24f) * d).toInt(),
            ((frameH + 24f) * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (landTop) {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = 0
            } else if (landR) {
                // Querformat: senkrechter Rahmen am Kamera-Rand, mittig zur Kamera (wie die Island selbst).
                gravity = Gravity.TOP or Gravity.START
                x = (((if (rotNow == 1) 8f else longDpR - 8f - bigW) - 12f) * d).toInt()
            } else if (s.expandDir != 0 && s.bigFromCamera) {
                gravity = Gravity.TOP or Gravity.START
                val swd = context.resources.displayMetrics.widthPixels / d
                x = ((s.bubbleLeftDp(swd, bigW) - 12f) * d).toInt()
            } else {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = if (s.expandDir == 0) (s.offsetX * d).toInt() else 0
            }
            y = if (landTop) {
                ((8f - 12f) * d).toInt()
            } else if (landR) {
                val cy = shortDpR / 2f + s.landShiftFor(rotNow)
                (((cy - frameH / 2f).coerceIn(6f, maxOf(6f, shortDpR - frameH - 6f)) - 12f) * d).toInt()
            } else ((s.expandedTop - 12) * d).toInt()
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        if (landR) {
            // Querformat: Tastatur ist hoch. Der Rahmen rutscht so weit nach oben, dass Eingabefeld und Knopf frei bleiben.
            val y0 = lp.y
            // Die Tastatur-Höhe, die Android meldet, gilt nur für den Teil, der das Fenster überdeckt. Rutscht das Fenster
            // nach oben, sinkt sie auf 0 und das Fenster würde zurückspringen (Pendeln zwischen beiden Lagen).
            // Darum wird aus der ersten Meldung die feste Oberkante der Tastatur gemerkt und nur noch darauf reagiert.
            val imeHandler = android.os.Handler(android.os.Looper.getMainLooper())
            var imePending: Runnable? = null
            var kbTop = -1
            var polling = false
            var animDown: android.animation.ValueAnimator? = null
            // Android meldet nichts mehr, wenn die Tastatur verschwindet (das Fenster überlappt sie nicht mehr).
            // Darum wird die Sichtbarkeit der Tastatur kurz abgefragt, bis das Fenster wieder nach unten gleitet.
            lateinit var hidePoll: Runnable
            var hiddenCount = 0
            hidePoll = Runnable {
                if (replyView !== view || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) { polling = false; return@Runnable }
                val visible = view.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime()) ?: true
                hiddenCount = if (visible) 0 else hiddenCount + 1
                if (hiddenCount >= 2 && lp.y != y0) {
                    polling = false
                    kbTop = -1
                    animDown?.cancel()
                    animDown = android.animation.ValueAnimator.ofInt(lp.y, y0).apply {
                        duration = 260
                        interpolator = android.view.animation.DecelerateInterpolator(1.6f)
                        addUpdateListener {
                            if (replyView !== view) { cancel(); return@addUpdateListener }
                            lp.y = it.animatedValue as Int
                            runCatching { wm.updateViewLayout(view, lp) }
                        }
                        start()
                    }
                } else imeHandler.postDelayed(hidePoll, 120L)
            }
            imeReposition = { ime ->
                if (ime > 0) {
                    kbTop = lp.y + lp.height - ime
                    imePending?.let { imeHandler.removeCallbacks(it) }
                    val r = Runnable {
                        val newY = minOf(y0, kbTop - lp.height - (4f * d).toInt())
                        if (lp.y != newY && replyView === view) {
                            animDown?.cancel()
                            lp.y = newY
                            runCatching { wm.updateViewLayout(view, lp) }
                            hiddenCount = 0
                            if (!polling) { polling = true; imeHandler.postDelayed(hidePoll, 400L) }
                        }
                    }
                    imePending = r
                    imeHandler.postDelayed(r, 90L)
                }
            }
            if (!isNote && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.setOnApplyWindowInsetsListener { v, insets ->
                    imeReposition?.invoke(insets.getInsets(android.view.WindowInsets.Type.ime()).bottom)
                    v.onApplyWindowInsets(insets)
                }
            }
        }
        if (runCatching { wm.addView(view, lp) }.isSuccess) {
            replyView = view
            // Erst wenn das Fenster steht, tritt die Pille zurück: so gibt es keinen Aussetzer.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (replyView === view) IslandBus.setReplyShown(true)
            }, 120)
        } else {
            // Fenster ließ sich nicht öffnen (meist fehlt "Über anderen Apps anzeigen"): Zustand zurücksetzen, sonst bleibt die Island hängen.
            removeReply()
            IslandBus.endReply()
            runCatching {
                if (!android.provider.Settings.canDrawOverlays(context)) {
                    android.widget.Toast.makeText(context, "Für Notiz und Antworten fehlt „Über anderen Apps anzeigen“.", android.widget.Toast.LENGTH_LONG).show()
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
    }

    /** Fenster erst nach der Ausblend-Animation entfernen. */
    private fun closeReplyAnimated() {
        if (replyView == null) return
        IslandBus.setReplyClosing(true)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (IslandBus.replyTarget.value == null) {
                removeReply()
                IslandBus.setReplyClosing(false)
            }
        }, 230)
    }

    private fun removeReply() {
        replyView?.let { v -> runCatching { windowManager?.removeView(v) } }
        replyView = null
        replyScrim?.let { v -> runCatching { windowManager?.removeView(v) } }
        replyScrim = null
        IslandBus.setReplyShown(false)
    }

    private fun updateLockState() {
        val tp = touchParams ?: return
        val tv = touchView ?: return
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val locked = km?.isKeyguardLocked == true && !IslandBus.settings.value.lockTouch
        val has = tp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0
        if (locked == has) return
        tp.flags = if (locked) tp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else tp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager?.updateViewLayout(tv, tp) }
    }

    private val gHandler = android.os.Handler(android.os.Looper.getMainLooper())
    /** Eigener Handler für Tipp-Weitergabe und Wächter: endForward() darf deren Aufgaben nicht löschen (sonst bliebe die Zone berührungslos). */
    private val tapHandler = android.os.Handler(android.os.Looper.getMainLooper())
    @Volatile private var tapUntil = 0L
    private val grabWatch = object : Runnable {
        override fun run() {
            // Selbstheilung: Zone regelmäßig auf den Sollzustand setzen, außer während Weitergabe oder Tipp.
            if (!fwd && android.os.SystemClock.uptimeMillis() >= tapUntil) applyGrab(IslandBus.grabRect.value)
            tapHandler.postDelayed(this, 1000L)
        }
    }
    private val gSamples = ArrayList<FloatArray>()
    private var fwd = false

    private fun a11y() = context as? android.accessibilityservice.AccessibilityService

    /** Zonen-Fenster auf 1x1 verkleinern (der laufende Wisch bleibt bei ihm), damit die Wiederholung die App darunter erreicht. */
    private fun shrinkGrab() {
        val gp = grabParams ?: return
        val gv = grabView ?: return
        gp.x = 0; gp.y = 0; gp.width = 1; gp.height = 1
        runCatching { windowManager?.updateViewLayout(gv, gp) }
    }

    /**
     * Wisch zur Seite oder nach oben: Das Fenster wird schon während des Wischens klein (damit es später nicht im Weg
     * ist). Eine Geste des Dienstes während des Wischens bricht den echten Finger ab, darum wird der Wisch erst nach
     * dem Loslassen schnell in der App wiederholt (replaySwipe).
     */
    private var fwdLive = false
    private var liveBroken = false
    private var fwdReady = false
    private var fwdFinished = false
    private var fwdInFlight = false
    private var fwdSentFinal = false
    private var fwdStroke: android.accessibilityservice.GestureDescription.StrokeDescription? = null
    private var fwdLastX = 0f
    private var fwdLastY = 0f
    private var fwdPendX = 0f
    private var fwdPendY = 0f
    private var fwdLastTime = 0L
    private var fwdFirstTime = 0L
    private var fwdChunk = 0

    private fun startForward() {
        if (a11y() == null) return
        fwd = true
        fwdLive = !liveBroken && gSamples.isNotEmpty()
        shrinkGrab()
        if (fwdLive) {
            val s0 = gSamples[0]
            val sl = gSamples.last()
            fwdReady = false; fwdFinished = false; fwdInFlight = false; fwdSentFinal = false; fwdStroke = null; fwdChunk = 0
            fwdLastX = s0[1]; fwdLastY = s0[2]; fwdPendX = sl[1]; fwdPendY = sl[2]
            fwdLastTime = android.os.SystemClock.uptimeMillis()
            // Erst starten, wenn Android das kleine Fenster wirklich übernommen hat: Trifft der eingespielte Finger noch das
            // Zonen-Fenster, bricht Android den echten Finger ab (zwei Finger im selben Fenster).
            gHandler.postDelayed({
                if (fwd && fwdLive && !fwdReady) {
                    fwdReady = true
                    IslandBus.zlog("Live: bereit")
                    pumpForward()
                }
            }, 90L)
        } else {
            IslandBus.zlog("Wiederholung statt Live (Live brach den Finger ab)")
        }
        gHandler.postDelayed(fwdSafety, 6000L)
    }

    /** Sicherung: Die Zone darf nie dauerhaft klein oder berührungslos bleiben (z. B. wenn Android eine Rückmeldung nicht liefert). */
    private val fwdSafety = Runnable {
        if (fwd) { IslandBus.zlog("Sicherung: Zone wird wiederhergestellt"); endForward() }
    }

    /** Finger ist oben: Die eingespielte Geste dauert höchstens ~0,3 s, danach muss die Zone wieder da sein. */
    private fun armLiftSafety() {
        gHandler.removeCallbacks(fwdSafety)
        gHandler.postDelayed(fwdSafety, 700L)
    }

    private fun fwdMove(x: Float, y: Float) {
        if (!fwd || !fwdLive) return
        fwdPendX = x; fwdPendY = y
        pumpForward()
    }

    private fun releaseVelocity(): FloatArray {
        val s = gSamples
        if (s.size < 2) return floatArrayOf(0f, 0f)
        val last = s.last()
        var best = -1
        for (i in s.size - 2 downTo 0) { if (last[0] - s[i][0] <= 90f) best = i else break }
        if (best < 0) return floatArrayOf(0f, 0f)
        val dt = last[0] - s[best][0]
        if (dt < 8f) return floatArrayOf(0f, 0f)
        return floatArrayOf((last[1] - s[best][1]) / dt * 1000f, (last[2] - s[best][2]) / dt * 1000f)
    }

    private fun fwdEnd(x: Float, y: Float) {
        if (!fwd || !fwdLive) { endForward(); return }
        val v = releaseVelocity()
        fwdPendX = x; fwdPendY = y
        fwdFinished = true
        fwdVx = v[0]; fwdVy = v[1]
        pumpForward()
    }

    private var fwdVx = 0f
    private var fwdVy = 0f

    /** Der echte Finger wurde vom System abgebrochen. Kam das direkt nach dem Einspielen, gilt Live auf diesem Gerät als gestört. */
    private fun onForwardCancel(x: Float, y: Float) {
        if (fwd && fwdLive) {
            if (fwdChunk > 0 && android.os.SystemClock.uptimeMillis() - fwdFirstTime < 200L) {
                liveBroken = true
                IslandBus.zlog("Live bricht den Finger ab: ab jetzt Wiederholung nach dem Loslassen")
            }
            fwdEnd(x, y)
        } else replaySwipe()
    }

    private fun pumpForward() {
        val svc = a11y() ?: return
        if (!fwd || !fwdLive || !fwdReady || fwdInFlight) return
        val now = android.os.SystemClock.uptimeMillis()
        var dur = (now - fwdLastTime).coerceIn(16L, 120L)
        val more = !fwdFinished
        // Letzter Schritt: dem Wisch den Schwung des Fingers mitgeben, damit die App wie bei einem echten Wisch weiterrollt.
        val speed = kotlin.math.hypot(fwdVx, fwdVy)
        val flick = !more && speed > 400f
        if (flick) dur = dur.coerceIn(30L, 60L)
        val endX = if (flick) fwdPendX + fwdVx * 0.03f else fwdPendX
        val endY = if (flick) fwdPendY + fwdVy * 0.03f else fwdPendY
        val path = android.graphics.Path().apply {
            moveTo(fwdLastX, fwdLastY)
            if (endX != fwdLastX || endY != fwdLastY) lineTo(endX, endY)
        }
        val prev = fwdStroke
        val stroke = runCatching {
            if (prev == null) android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, dur, more)
            else prev.continueStroke(path, 0L, dur, more)
        }.getOrNull()
        if (stroke == null) { IslandBus.zlog("Strich konnte nicht fortgesetzt werden"); endForward(); return }
        fwdStroke = stroke
        fwdLastX = endX; fwdLastY = endY; fwdLastTime = now
        if (!more) fwdSentFinal = true
        fwdInFlight = true
        fwdChunk++
        if (fwdChunk == 1) fwdFirstTime = now
        val cn = fwdChunk
        if (cn <= 3 || !more) IslandBus.zlog("Schritt $cn dauer=${dur}ms weiter=$more${if (flick) " mit Schwung" else ""}")
        val ok = runCatching {
            svc.dispatchGesture(
                android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(),
                object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(g: android.accessibilityservice.GestureDescription?) { gHandler.post { fwdDone() } }
                    override fun onCancelled(g: android.accessibilityservice.GestureDescription?) { gHandler.post { IslandBus.zlog("Schritt $cn ABGEBROCHEN"); fwdDone() } }
                }, null,
            )
        }.getOrDefault(false)
        if (!ok) { IslandBus.zlog("Schritt $cn: dispatchGesture abgelehnt"); fwdInFlight = false; endForward() }
    }

    private fun fwdDone() {
        fwdInFlight = false
        if (!fwd) return
        // Erst beenden, wenn der abschließende Strich (ohne Fortsetzung) wirklich gesendet und fertig ist.
        if (fwdFinished && fwdSentFinal) endForward() else pumpForward()
    }

    private fun replaySwipe() {
        val svc = a11y()
        val s = gSamples
        if (svc == null || !fwd || s.size < 2) { endForward(); return }
        val path = android.graphics.Path()
        path.moveTo(s[0][1], s[0][2])
        var px = s[0][1]
        var py = s[0][2]
        for (i in 1 until s.size) {
            val x = s[i][1]
            val y = s[i][2]
            if (kotlin.math.hypot(x - px, y - py) >= 2f) { path.lineTo(x, y); px = x; py = y }
        }
        // Echte Dauer des Wischs, aber höchstens 0,28 s, damit die Verzögerung nach dem Loslassen klein bleibt.
        val real = (s.last()[0] - s[0][0]).toLong()
        val dur = real.coerceIn(60L, 280L)
        IslandBus.zlog("Wiederholung: ${s.size} Punkte, Weg ${(px - s[0][1]).toInt()}/${(py - s[0][2]).toInt()}, ${dur}ms")
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, dur))
            .build()
        val ok = runCatching {
            svc.dispatchGesture(gesture, object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {
                override fun onCompleted(g: android.accessibilityservice.GestureDescription?) { gHandler.post { IslandBus.zlog("Wiederholung fertig"); endForward() } }
                override fun onCancelled(g: android.accessibilityservice.GestureDescription?) { gHandler.post { IslandBus.zlog("Wiederholung ABGEBROCHEN"); endForward() } }
            }, null)
        }.getOrDefault(false)
        if (!ok) { IslandBus.zlog("Wiederholung abgelehnt"); endForward() }
    }

    private fun endForward() {
        if (fwd) IslandBus.zlog("Ende der Weitergabe nach $fwdChunk Schritten")
        fwd = false; fwdLive = false; fwdReady = false; fwdFinished = false; fwdInFlight = false; fwdSentFinal = false; fwdStroke = null
        gHandler.removeCallbacksAndMessages(null)
        IslandBus.endPull(true)
        applyGrab(IslandBus.grabRect.value)
    }

    /** Kurzer Tipp in der Zieh-Zone: Fenster kurz berührungslos, dann tippt der Dienst an derselben Stelle. */
    private fun passTap(x: Float, y: Float, dur: Long = 30L) {
        val svc = a11y() ?: return
        val gp = grabParams ?: return
        val gv = grabView ?: return
        val restore = Runnable { tapUntil = 0L; applyGrab(IslandBus.grabRect.value) }
        tapUntil = android.os.SystemClock.uptimeMillis() + 450L + dur
        gp.flags = gp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { windowManager?.updateViewLayout(gv, gp) }
        // Rückfall steht von Anfang an fest und hängt an keinem anderen Ablauf.
        tapHandler.postDelayed(restore, 450L + dur)
        tapHandler.postDelayed({
            val path = android.graphics.Path().apply { moveTo(x, y) }
            val gesture = android.accessibilityservice.GestureDescription.Builder()
                .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0L, dur))
                .build()
            val ok = runCatching {
                svc.dispatchGesture(gesture, object : android.accessibilityservice.AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(g: android.accessibilityservice.GestureDescription?) { tapHandler.post(restore) }
                    override fun onCancelled(g: android.accessibilityservice.GestureDescription?) { tapHandler.post(restore) }
                }, null)
            }.getOrDefault(false)
            if (!ok) tapHandler.post(restore)
        }, 25L)
    }

    private fun applyGrab(r: FloatArray) {
        if (fwd) return // während der Weitergabe bleibt das Zonen-Fenster klein
        val gp = grabParams ?: return
        val gv = grabView ?: return
        val p = params ?: return
        val d = context.resources.displayMetrics.density
        val active = r[2] > 1f && r[3] > 1f && !(IslandBus.rotation.value == 1 || IslandBus.rotation.value == 3)
        gp.x = p.x + (r[0] * d).toInt()
        gp.y = p.y + (r[1] * d).toInt()
        gp.width = (r[2] * d).toInt().coerceAtLeast(1)
        gp.height = (r[3] * d).toInt().coerceAtLeast(1)
        val locked = (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true && !IslandBus.settings.value.lockTouch
        gp.flags = if (!active || locked) gp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else gp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager?.updateViewLayout(gv, gp) }
    }

    private fun applyLayout(s: IslandSettings, size: Triple<Float, Float, Float>, r: FloatArray, rot: Int, r2: FloatArray) {
        val p = params ?: return
        val v = overlay ?: return
        val d = context.resources.displayMetrics.density
        val dm = context.resources.displayMetrics
        val land = rot == 1 || rot == 3
        val nw: Int
        val nh: Int
        if (!land) {
            p.x = (size.third * d).toInt()
            p.y = (s.windowTop * d).toInt()
            nw = (size.first * d).toInt().coerceAtLeast(1)
            nh = (size.second * d).toInt().coerceAtLeast(1)
        } else {
            // Querformat: festes Fenster über dem ganzen Bildschirm (kein Umbauen, kein Hin- und Herspringen).
            p.x = 0
            p.y = 0
            val realPx = realScreenPx(context)
            nw = realPx.first
            nh = realPx.second
        }
        val changed = p.width != nw || p.height != nh || p.x != lastAx || p.y != lastAy
        p.width = nw
        p.height = nh
        if (changed) {
            lastAx = p.x
            lastAy = p.y
            runCatching { windowManager?.updateViewLayout(v, p) }
        }
        updateLockState()
        val tp = touchParams
        val tv = touchView
        if (tp != null && tv != null) {
            tp.x = p.x + (r[0] * d).toInt()
            tp.y = p.y + (r[1] * d).toInt()
            tp.width = (r[2] * d).toInt().coerceAtLeast(1)
            tp.height = (r[3] * d).toInt().coerceAtLeast(1)
            runCatching { windowManager?.updateViewLayout(tv, tp) }
        }
        val tp2 = touchParams2
        val tv2 = touchView2
        if (tp2 != null && tv2 != null) {
            // Zweiter Bereich nur im Querformat (Meldung oben in der Mitte); sonst 1x1 und berührungslos.
            val active = r2[2] > 1f
            tp2.x = p.x + (r2[0] * d).toInt()
            tp2.y = p.y + (r2[1] * d).toInt()
            tp2.width = (r2[2] * d).toInt().coerceAtLeast(1)
            tp2.height = (r2[3] * d).toInt().coerceAtLeast(1)
            val locked = (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true && !s.lockTouch
            tp2.flags = if (!active || locked) tp2.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            else tp2.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            runCatching { windowManager?.updateViewLayout(tv2, tp2) }
        }
        applyGrab(IslandBus.grabRect.value)
    }
}
