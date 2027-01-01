package dev.nothingisland

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Musik-Test wie in echt: eine eigene, stumme Media-Session mit ein paar Titeln. Die Island bekommt denselben
 * Controller wie von einer Musik-App, also funktionieren Play/Pause, Vor/Zurück, Spulen, Cover und Farben.
 * Die Session wird nicht "aktiv" gesetzt, damit Kopfhörertasten weiter an die echte Musik-App gehen.
 */
object DemoPlayer {
    private const val KEY = "demo-music"

    private class Track(val title: String, val artist: String, val durationMs: Long, val top: Int, val bottom: Int)

    private val tracks = listOf(
        Track("Lofi Beats", "Nothing Radio", 154_000L, 0xFFFF7A59.toInt(), 0xFF7A2048.toInt()),
        Track("Glasshouse", "Dot Matrix", 201_000L, 0xFF4FD1C5.toInt(), 0xFF1E3A8A.toInt()),
        Track("Night Shift", "Red Signal", 178_000L, 0xFFA78BFA.toInt(), 0xFF1F1147.toInt()),
    )

    private val handler = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var controller: MediaController? = null
    private var index = 0
    private var playing = false
    private var basePos = 0L
    private var baseStamp = 0L
    private var art: ImageBitmap? = null
    private var startedAt = 0L
    private var pausedAt = 0L

    /** Läuft der Test gerade? */
    fun active() = session != null

    /** Test beenden und aus der Island nehmen. */
    fun stop() {
        release()
        IslandBus.removeOngoing(KEY)
    }

    /** Antippen startet den Test, nochmal Antippen beendet ihn. */
    fun toggle(ctx: Context) { if (active()) stop() else start(ctx) }

    private fun position(): Long =
        (basePos + if (playing) SystemClock.elapsedRealtime() - baseStamp else 0L).coerceIn(0L, tracks[index].durationMs)

    fun start(ctx: Context) {
        if (session == null) {
            val s = MediaSession(ctx.applicationContext, "nothingisland-demo")
            s.setCallback(object : MediaSession.Callback() {
                override fun onPlay() = setPlaying(true)
                override fun onPause() = setPlaying(false)
                override fun onSkipToNext() = load(index + 1)
                override fun onSkipToPrevious() {
                    if (position() > 3000L) seek(0L) else load(index - 1)
                }
                override fun onSeekTo(pos: Long) = seek(pos)
            }, handler)
            session = s
            controller = MediaController(ctx.applicationContext, s.sessionToken)
        }
        playing = true
        startedAt = SystemClock.elapsedRealtime()
        pausedAt = 0L
        load(index)
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 500L)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (session == null) return
            // In der Island weggewischt: Test beenden, damit er nicht von allein wiederkommt.
            if (IslandBus.ongoing.value.none { it.key == KEY }) { release(); return }
            val now = SystemClock.elapsedRealtime()
            // Der Test ist nur zum Ansehen: nach 15 s Pause oder 2 Minuten Laufzeit endet er von selbst.
            if (!playing && pausedAt > 0L && now - pausedAt > 15_000L) { stop(); return }
            if (now - startedAt > 120_000L) { stop(); return }
            if (playing && position() >= tracks[index].durationMs) load(index + 1)
            handler.postDelayed(this, 500L)
        }
    }

    private fun release() {
        handler.removeCallbacks(tick)
        session?.release()
        session = null
        controller = null
        playing = false
        basePos = 0L
    }

    private fun load(i: Int) {
        val s = session ?: return
        index = Math.floorMod(i, tracks.size)
        val t = tracks[index]
        val bmp = cover(t)
        art = bmp.asImageBitmap()
        s.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, t.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, t.durationMs)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
                .build(),
        )
        basePos = 0L
        baseStamp = SystemClock.elapsedRealtime()
        publish()
    }

    private fun setPlaying(value: Boolean) {
        basePos = position()
        baseStamp = SystemClock.elapsedRealtime()
        playing = value
        pausedAt = if (value) 0L else SystemClock.elapsedRealtime()
        publish()
    }

    private fun seek(pos: Long) {
        basePos = pos.coerceIn(0L, tracks[index].durationMs)
        baseStamp = SystemClock.elapsedRealtime()
        publish()
    }

    private fun publish() {
        val s = session ?: return
        val t = tracks[index]
        val pos = position()
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, pos, 1f, SystemClock.elapsedRealtime())
                .build(),
        )
        IslandBus.upsertOngoing(
            IslandEvent(
                key = KEY,
                kind = Kind.MEDIA,
                app = "Musik",
                title = t.title,
                text = t.artist,
                media = controller,
                playing = playing,
                positionMs = pos,
                positionStamp = SystemClock.elapsedRealtime(),
                durationMs = t.durationMs,
                art = art,
                chronoBase = if (playing) System.currentTimeMillis() - pos else null,
                rightText = if (playing) null else "%d:%02d".format(pos / 60000, pos / 1000 % 60),
            ),
        )
    }

    /** Eigenes Cover: Farbverlauf mit Ringen und Punktraster. */
    private fun cover(t: Track): Bitmap {
        val n = 320
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, n.toFloat(), n.toFloat(), t.top, t.bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, n.toFloat(), n.toFloat(), p)
        p.shader = null
        p.color = 0x33FFFFFF
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        for (r in 1..3) c.drawCircle(n * 0.72f, n * 0.3f, r * 48f, p)
        p.style = Paint.Style.FILL
        p.color = 0x99FFFFFF.toInt()
        for (x in 0..5) for (y in 0..2) c.drawCircle(36f + x * 24f, n - 92f + y * 24f, 5f, p)
        return bmp
    }
}
