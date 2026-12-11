package dev.nothingisland

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlin.math.hypot

/** Pegel der gerade abgespielten Musik (Bass), aus dem Audio-Ausgang des Geräts. Nur während die Anzeige ihn braucht. */
object AudioLevel {
    /** 0..1, geglättet. Wird nur in Zeichen-Lambdas gelesen, löst also keinen Neuaufbau aus. */
    var level by mutableFloatStateOf(0f)
        private set

    private var vis: Visualizer? = null
    private var smooth = 0f

    @Synchronized
    fun start(ctx: Context) {
        if (vis != null) return
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        runCatching {
            val v = Visualizer(0)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vis: Visualizer?, waveform: ByteArray?, rate: Int) {}
                override fun onFftDataCapture(vis: Visualizer?, fft: ByteArray?, rate: Int) {
                    if (fft == null) return
                    // fft: [Re0, ReN/2, Re1, Im1, Re2, Im2, ...]; Bass = die ersten Bins (ca. 40-250 Hz)
                    var sum = 0f
                    val bins = 6
                    for (k in 1..bins) {
                        val i = 2 * k
                        if (i + 1 >= fft.size) break
                        sum += hypot(fft[i].toFloat(), fft[i + 1].toFloat())
                    }
                    val raw = (sum / bins / 70f).coerceIn(0f, 1f)
                    // schneller Anstieg, langsamer Abfall
                    smooth = if (raw > smooth) smooth + (raw - smooth) * 0.7f else smooth + (raw - smooth) * 0.18f
                    level = smooth
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true)
            v.enabled = true
            vis = v
        }.onFailure { vis = null }
    }

    @Synchronized
    fun stop() {
        runCatching { vis?.enabled = false }
        runCatching { vis?.release() }
        vis = null
        smooth = 0f
        level = 0f
    }
}
