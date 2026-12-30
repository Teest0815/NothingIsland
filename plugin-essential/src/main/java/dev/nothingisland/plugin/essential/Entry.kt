package dev.nothingisland.plugin.essential

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import dev.nothingisland.pluginapi.HostApi
import dev.nothingisland.pluginapi.PluginEntry

/**
 * Essential-Taste neu belegen. Die App reicht Tastenereignisse über den Barrierefreiheits-Dienst an dieses Plugin weiter.
 * Die Taste wird einmal angelernt (welcher Tastencode kommt an), danach lösen Tippen, Doppeltippen und Halten Funktionen aus.
 */
class Entry : PluginEntry {
    private lateinit var host: HostApi
    private val main = Handler(Looper.getMainLooper())

    private var ui: Context? = null
    private var container: LinearLayout? = null

    // Anlernen
    private var learning = false
    private var learnEnd: Runnable? = null
    private var ignoreUp = false

    // Tastenzustand
    private var longFired = false
    private var secondTap = false
    private var longRun: Runnable? = null
    private var singleRun: Runnable? = null

    private val prefs get() = host.prefs()

    override fun attach(app: Context, host: HostApi) { this.host = host }

    // ------------------------------------------------------------------ Taste

    private fun learnedCode() = prefs.getInt("keyCode", -1)
    private fun learnedScan() = prefs.getInt("scanCode", -1)
    private fun enabled() = prefs.getBoolean("enabled", true) && learnedCode() >= 0

    override fun onKey(keyCode: Int, scanCode: Int, action: Int, repeat: Int, eventTime: Long): Boolean {
        if (learning) {
            if (keyCode in BLOCKED || (keyCode == KeyEvent.KEYCODE_UNKNOWN && scanCode == 0)) return false
            if (action == KeyEvent.ACTION_DOWN && repeat == 0) {
                prefs.edit().putInt("keyCode", keyCode).putInt("scanCode", scanCode).putBoolean("enabled", true).apply()
                stopLearning()
                ignoreUp = true
                host.vibrate(30)
                host.toast("Taste erkannt")
                main.post { render() }
            }
            return true
        }
        if (!enabled()) return false
        if (keyCode != learnedCode()) return false
        val sc = learnedScan()
        if (sc > 0 && scanCode != sc) return false

        if (ignoreUp) { if (action == KeyEvent.ACTION_UP) ignoreUp = false; return true }
        if (action == KeyEvent.ACTION_DOWN) {
            if (repeat == 0) onDown()
            return true
        }
        if (action == KeyEvent.ACTION_UP) onUp()
        return true
    }

    private fun onDown() {
        longFired = false
        secondTap = singleRun != null
        longRun?.let { main.removeCallbacks(it) }
        val r = Runnable {
            longFired = true
            singleRun?.let { main.removeCallbacks(it) }
            singleRun = null
            fire("long")
        }
        longRun = r
        main.postDelayed(r, LONG_MS)
    }

    private fun onUp() {
        longRun?.let { main.removeCallbacks(it) }
        longRun = null
        if (longFired) { longFired = false; return }
        if (secondTap) {
            singleRun?.let { main.removeCallbacks(it) }
            singleRun = null
            secondTap = false
            fire("double")
            return
        }
        if (prefs.getString("act_double", "").isNullOrEmpty()) { fire("single"); return }
        val r = Runnable { singleRun = null; fire("single") }
        singleRun = r
        main.postDelayed(r, DOUBLE_MS)
    }

    private fun fire(gesture: String) {
        val key = prefs.getString("act_$gesture", "").orEmpty()
        if (key.isEmpty()) return
        host.vibrate(14)
        host.runAction(key)
    }

    private fun startLearning() {
        learning = true
        learnEnd?.let { main.removeCallbacks(it) }
        val r = Runnable { stopLearning(); render() }
        learnEnd = r
        main.postDelayed(r, 15_000)
        render()
    }

    private fun stopLearning() {
        learning = false
        learnEnd?.let { main.removeCallbacks(it) }
        learnEnd = null
    }

    // ------------------------------------------------------------------ Oberfläche

    private val c get() = host.colors()

    /** Nothing-Design der App (Punktraster, helle Rahmen, Mono-Schrift). Eine ältere App ohne diese Funktion zeigt das moderne Design. */
    private val nothing: Boolean get() = try { host.design() == 1 } catch (_: Throwable) { false }

    /** Punktraster als Hintergrund. */
    private inner class DotGrid : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 255, 255, 255) }
        override fun draw(canvas: Canvas) {
            canvas.drawColor(c[0])
            val step = dp(22).toFloat(); val r = dp(1) * 1.2f
            var y = step / 2
            while (y < bounds.height()) { var x = step / 2; while (x < bounds.width()) { canvas.drawCircle(x, y, r, paint); x += step }; y += step }
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION") override fun getOpacity() = PixelFormat.OPAQUE
    }
    private fun dp(v: Int): Int = ((ui?.resources?.displayMetrics?.density ?: 3f) * v).toInt()

    private fun round(fill: Int, radius: Int, stroke: Int = 0): GradientDrawable = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(if (nothing) radius + 10 else radius).toFloat()
        if (stroke != 0) setStroke(if (nothing) dp(1) * 3 / 2 else dp(1), stroke)
    }

    private fun text(ctx: Context, s: String, size: Float, color: Int, bold: Boolean = false) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color)
        if (nothing) { typeface = Typeface.MONOSPACE; if (size >= 20f) text = s.uppercase() }
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun card(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = round(c[2], 24, c[7])
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
    }

    private fun button(ctx: Context, label: String, filled: Boolean, onClick: () -> Unit) = TextView(ctx).apply {
        text = if (nothing) label.uppercase() else label; textSize = if (nothing) 13f else 14f; gravity = Gravity.CENTER
        if (nothing) { typeface = Typeface.MONOSPACE; letterSpacing = 0.06f }
        setTextColor(if (filled) c[6] else c[1])
        background = if (filled) round(c[5], 40) else round(Color.TRANSPARENT, 40, c[7])
        setPadding(dp(18), dp(13), dp(18), dp(13))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
    }

    override fun createView(context: Context): View {
        ui = context
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(40))
        }
        container = box
        render()
        return ScrollView(context).apply {
            if (nothing) background = DotGrid() else setBackgroundColor(c[0])
            isFillViewport = true
            addView(box)
        }
    }

    private fun render() {
        val ctx = ui ?: return
        val box = container ?: return
        box.removeAllViews()
        box.addView(text(ctx, "Essential-Taste", 26f, c[1], true))
        box.addView(text(ctx, "Belege die Taste neu: Tippen, Doppeltippen und Halten starten, was du willst.", 14f, c[4]).apply { setPadding(0, dp(6), 0, 0) })

        if (!host.keysAvailable()) {
            box.addView(card(ctx).apply {
                addView(text(ctx, "Barrierefreiheit ist aus", 15f, c[5], true))
                addView(text(ctx, "Tasten kommen nur an, wenn der Barrierefreiheits-Dienst von Nothing Island an ist. Schalte ihn in den Android-Einstellungen unter Barrierefreiheit ein (in der App unter Einstellungen → Einrichtung). Falls er schon an ist: einmal aus- und wieder einschalten.", 13f, c[4]).apply { setPadding(0, dp(6), 0, 0) })
            })
        }

        box.addView(card(ctx).apply {
            addView(text(ctx, "Taste", 13f, c[4]))
            val known = learnedCode() >= 0
            addView(text(ctx, when {
                learning -> "Drücke jetzt die Essential-Taste …"
                known -> "Taste erkannt (Code ${learnedCode()}, Scan ${learnedScan()})"
                else -> "Noch nicht angelernt"
            }, 16f, c[1], true).apply { setPadding(0, dp(4), 0, 0) })
            addView(button(ctx, if (learning) "Abbrechen" else if (known) "Neu anlernen" else "Taste anlernen", !known && !learning) {
                if (learning) { stopLearning(); render() } else startLearning()
            })
            if (known) addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(14), 0, 0)
                addView(text(ctx, "Taste übernehmen", 15f, c[1]).apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                addView(Switch(ctx).apply {
                    isChecked = prefs.getBoolean("enabled", true)
                    setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("enabled", on).apply() }
                })
            })
        })

        box.addView(card(ctx).apply {
            addView(text(ctx, "Belegung", 13f, c[4]))
            listOf("single" to "Einmal drücken", "double" to "Zweimal drücken", "long" to "Gedrückt halten").forEachIndexed { i, (g, label) ->
                val cur = prefs.getString("act_$g", "").orEmpty()
                val name = if (cur.isEmpty()) "Nichts" else (host.actionName(cur) ?: cur)
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(if (i == 0) 8 else 14), 0, dp(2))
                    isClickable = true
                    setOnClickListener { choose(g, label) }
                    addView(text(ctx, label, 15f, c[1]).apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                    addView(text(ctx, name, 14f, if (cur.isEmpty()) c[4] else c[5]))
                    addView(text(ctx, "  ›", 18f, c[4]))
                })
            }
        })
        box.addView(text(ctx, "Gesten ohne Belegung tun nichts, solange die Taste übernommen wird. Mit „Taste übernehmen“ aus bekommst du das Standardverhalten von Nothing OS zurück.", 12f, c[4]).apply { setPadding(dp(4), dp(14), dp(4), 0) })
    }

    private fun dialog(ctx: Context) = AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)

    private fun choose(gesture: String, title: String) {
        val ctx = ui ?: return
        val keys = host.actionKeys()
        val names = host.actionNames()
        val items = arrayOf("Nichts") + names + arrayOf("App starten …")
        dialog(ctx).setTitle(title).setItems(items) { _, i ->
            when {
                i == 0 -> save(gesture, "")
                i == items.lastIndex -> chooseApp(gesture, title)
                else -> save(gesture, keys[i - 1])
            }
        }.show()
    }

    private fun chooseApp(gesture: String, title: String) {
        val ctx = ui ?: return
        val keys = host.appKeys()
        val names = host.appNames()
        dialog(ctx).setTitle("$title: App").setItems(names) { _, i -> save(gesture, keys[i]) }.show()
    }

    private fun save(gesture: String, key: String) {
        prefs.edit().putString("act_$gesture", key).apply()
        render()
    }

    override fun disposeView(view: View) {
        stopLearning()
        container = null
        ui = null
    }

    override fun onBack(): Boolean = false
    override fun onRequest(extras: Bundle) {}

    private companion object {
        const val LONG_MS = 500L
        const val DOUBLE_MS = 300L
        val BLOCKED = setOf(
            KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_APP_SWITCH,
        )
    }
}
