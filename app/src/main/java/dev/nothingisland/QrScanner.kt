package dev.nothingisland

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Size
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/** Einstieg für die Aktion "QR-Scanner" (Schnellpanel, Doppeltippen, Nach unten ziehen). */
object QrScanner {
    fun start(ctx: Context) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            IslandBus.setQr(true)
            return
        }
        startActivity(ctx)
    }

    /** Vollbild-Scanner: nötig für die Kamera-Berechtigung und als Ausweich, falls die Kamera in der Island nicht startet. */
    fun startActivity(ctx: Context) {
        runCatching {
            ctx.startActivity(
                Intent(ctx, QrScannerActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
    }
}

/** Ein gelesener Code, aufbereitet für die Ergebnis-Karte. */
private class Scan(
    val raw: String,
    val label: String,
    val headline: String,
    val sub: String?,
    val primary: String?,
    val onPrimary: ((Context) -> Unit)?,
)

private fun openUri(ctx: Context, uri: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun wifiFields(raw: String): Map<String, String> {
    val out = HashMap<String, String>()
    val body = raw.removePrefix("WIFI:").removePrefix("wifi:")
    val cur = StringBuilder()
    val parts = ArrayList<String>()
    var i = 0
    while (i < body.length) {
        val c = body[i]
        if (c == '\\' && i + 1 < body.length) { cur.append(body[i + 1]); i += 2; continue }
        if (c == ';') { parts.add(cur.toString()); cur.setLength(0) } else cur.append(c)
        i++
    }
    if (cur.isNotEmpty()) parts.add(cur.toString())
    for (p in parts) {
        val k = p.indexOf(':')
        if (k > 0) out[p.substring(0, k).uppercase()] = p.substring(k + 1)
    }
    return out
}

private fun parseScan(raw: String, format: BarcodeFormat): Scan {
    val t = raw.trim()
    val low = t.lowercase()
    if (format != BarcodeFormat.QR_CODE && format != BarcodeFormat.DATA_MATRIX && format != BarcodeFormat.AZTEC && format != BarcodeFormat.PDF_417) {
        return Scan(raw, "BARCODE", t, format.name.replace('_', '-'), "SUCHEN") { c ->
            openUri(c, "https://www.google.com/search?q=" + Uri.encode(t))
        }
    }
    return when {
        low.startsWith("http://") || low.startsWith("https://") || low.startsWith("www.") -> {
            val url = if (low.startsWith("www.")) "https://$t" else t
            val u = Uri.parse(url)
            val host = (u.host ?: url).removePrefix("www.")
            val rest = url.substringAfter(u.host ?: "", "").ifEmpty { null }?.take(120)
            Scan(raw, "WEBSEITE", host, rest, "ÖFFNEN") { c -> openUri(c, url) }
        }
        low.startsWith("wifi:") -> {
            val f = wifiFields(t)
            val ssid = f["S"].orEmpty()
            val pass = f["P"].orEmpty()
            val type = f["T"].orEmpty().uppercase()
            Scan(
                raw, "WLAN", ssid.ifEmpty { "Unbekanntes Netz" },
                if (type == "NOPASS" || pass.isEmpty()) "Offenes Netz" else "Passwort: $pass",
                "HINZUFÜGEN",
            ) { c ->
                if (pass.isNotEmpty()) {
                    val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("WLAN-Passwort", pass))
                }
                var done = false
                if (Build.VERSION.SDK_INT >= 30 && ssid.isNotEmpty()) {
                    done = runCatching {
                        val b = WifiNetworkSuggestion.Builder().setSsid(ssid)
                        if (pass.isNotEmpty()) {
                            if (type == "SAE") b.setWpa3Passphrase(pass) else b.setWpa2Passphrase(pass)
                        }
                        val i = Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                            .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(b.build()))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        c.startActivity(i)
                    }.isSuccess
                }
                if (!done) runCatching {
                    c.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        low.startsWith("mailto:") -> Scan(raw, "E-MAIL", t.substringAfter(':').substringBefore('?'), null, "SCHREIBEN") { c -> openUri(c, t) }
        low.startsWith("tel:") -> Scan(raw, "TELEFON", t.substringAfter(':'), null, "ANRUFEN") { c -> openUri(c, t) }
        low.startsWith("sms:") || low.startsWith("smsto:") -> Scan(raw, "SMS", t.substringAfter(':').substringBefore(':').substringBefore('?'), t.substringAfter(':', "").substringAfter(':', "").ifEmpty { null }, "SCHREIBEN") { c -> openUri(c, t) }
        low.startsWith("geo:") -> Scan(raw, "STANDORT", t.substringAfter(':').substringBefore('?'), null, "KARTE ÖFFNEN") { c -> openUri(c, t) }
        low.startsWith("begin:vcard") -> {
            fun field(k: String) = Regex("(?im)^$k[^:\\n]*:(.+)$").find(t)?.groupValues?.get(1)?.trim()
            val name = field("FN") ?: field("N")?.replace(';', ' ')?.trim() ?: "Kontakt"
            val tel = field("TEL")
            val mail = field("EMAIL")
            Scan(raw, "KONTAKT", name, listOfNotNull(tel, mail).joinToString("\n").ifEmpty { null }, "SPEICHERN") { c ->
                runCatching {
                    c.startActivity(
                        Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
                            .putExtra(ContactsContract.Intents.Insert.NAME, name)
                            .apply {
                                if (tel != null) putExtra(ContactsContract.Intents.Insert.PHONE, tel)
                                if (mail != null) putExtra(ContactsContract.Intents.Insert.EMAIL, mail)
                            }
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
        else -> {
            val lines = t.lines()
            Scan(raw, "TEXT", lines.first().take(80), lines.drop(1).joinToString("\n").ifEmpty { null }?.take(200), null, null)
        }
    }
}

/** Liest Kamerabilder mit ZXing. Läuft auf einem eigenen Thread, jeweils nur das neueste Bild. */
private class CodeAnalyzer(private val onFound: (String, BarcodeFormat) -> Unit) : ImageAnalysis.Analyzer {
    @Volatile var active = true
    private var flip = 0
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
                    BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.DATA_MATRIX,
                    BarcodeFormat.AZTEC, BarcodeFormat.PDF_417,
                ),
                DecodeHintType.TRY_HARDER to true,
            ),
        )
    }

    private fun decode(data: ByteArray, w: Int, h: Int, invert: Boolean): com.google.zxing.Result? {
        val src = PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false)
        return try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(if (invert) src.invert() else src)))
        } catch (e: NotFoundException) {
            null
        } catch (e: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    override fun analyze(image: ImageProxy) {
        try {
            if (!active) return
            val w = image.width
            val h = image.height
            val plane = image.planes[0]
            val buf = plane.buffer
            val rs = plane.rowStride
            val data = ByteArray(w * h)
            for (row in 0 until h) {
                buf.position(row * rs)
                buf.get(data, row * w, w)
            }
            flip++
            // Abwechselnd: normal, invertiert, um 90° gedreht (für liegende Strichcodes im Hochformat).
            val res = when (flip % 3) {
                1 -> decode(data, w, h, false)
                2 -> decode(data, w, h, true)
                else -> {
                    val r = ByteArray(w * h)
                    for (y in 0 until h) for (x in 0 until w) r[x * h + (h - 1 - y)] = data[y * w + x]
                    decode(r, h, w, false)
                }
            }
            if (res != null && active) {
                active = false
                onFound(res.text, res.barcodeFormat)
            }
        } catch (_: Throwable) {
        } finally {
            image.close()
        }
    }
}

class QrScannerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { ScannerScreen(onClose = { finish() }) }
    }
}

@Composable
private fun ScannerScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) ScannerContent(onClose, ctx as androidx.lifecycle.LifecycleOwner) else PermissionScreen(asked, onClose) {
            if (asked) {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            } else launcher.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
private fun PermissionScreen(asked: Boolean, onClose: () -> Unit, onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("QR-SCANNER", color = NothingRed, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 3.sp)
        Spacer(14)
        Text("Kamera-Zugriff nötig", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(10)
        Text(
            "Der Scanner liest Codes direkt auf deinem Handy. Es wird nichts aufgenommen oder gesendet.",
            color = TextGray, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        Spacer(24)
        QrButton(if (asked) "EINSTELLUNGEN ÖFFNEN" else "ERLAUBEN", true, onGrant)
        Spacer(10)
        QrButton("SCHLIESSEN", false, onClose)
    }
}

@Composable
private fun Spacer(h: Int) = androidx.compose.foundation.layout.Spacer(Modifier.height(h.dp))

@Composable
private fun QrButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.94f else 1f, spring(0.6f, 600f), label = "qb")
    Box(
        modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .height(46.dp)
            .clip(RoundedCornerShape(50))
            .background(if (primary) NothingRed else Color.White.copy(alpha = 0.12f))
            .clickable(src, null, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (primary) OnAccent else Color.White, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp, maxLines = 1)
    }
}

@Composable
private fun QrButton(label: String, primary: Boolean, onClick: () -> Unit) = QrButton(label, primary, Modifier, onClick)

@Composable
private fun RoundIcon(onClick: () -> Unit, active: Boolean = false, size: androidx.compose.ui.unit.Dp = 46.dp, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.88f else 1f, spring(0.6f, 600f), label = "ri")
    Box(
        Modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .size(size)
            .clip(CircleShape)
            .background(if (active) Color.White else Color.Black.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(src, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
internal fun ScannerContent(
    onClose: () -> Unit,
    owner: androidx.lifecycle.LifecycleOwner,
    compact: Boolean = false,
    cornerDp: androidx.compose.ui.unit.Dp = 0.dp,
    onFail: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    var scan by remember { mutableStateOf<Scan?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    var zoomR by remember { mutableStateOf(1f) }
    val exec = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember {
        CodeAnalyzer { text, fmt ->
            view.post {
                scan = parseScan(text, fmt)
                view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { analyzer.active = false; exec.shutdown() } }

    val previewView = remember {
        PreviewView(ctx).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    LaunchedEffect(Unit) {
        val f = ProcessCameraProvider.getInstance(ctx)
        f.addListener({
            runCatching {
                val provider = f.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(exec, analyzer)
                provider.unbindAll()
                camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }.onFailure { onFail?.invoke() }
        }, ContextCompat.getMainExecutor(ctx))
    }
    // In der Island: Zeigt die Kamera nach 3,5 s kein Bild (Android sperrt sie im Hintergrund), weicht der Scanner auf Vollbild aus.
    LaunchedEffect(camera) {
        if (camera == null || onFail == null) return@LaunchedEffect
        delay(3500)
        if (previewView.previewStreamState.value != PreviewView.StreamState.STREAMING) onFail()
    }
    LaunchedEffect(torch, camera) { runCatching { camera?.cameraControl?.enableTorch(torch) } }
    // Aktuellen Zoom (auch von Fingern) mitlesen, damit der Knopf ihn anzeigt.
    DisposableEffect(camera) {
        val cam = camera
        val obs = androidx.lifecycle.Observer<androidx.camera.core.ZoomState> { zoomR = it.zoomRatio }
        if (cam != null) runCatching { cam.cameraInfo.zoomState.observe(owner, obs) }
        onDispose { if (cam != null) runCatching { cam.cameraInfo.zoomState.removeObserver(obs) } }
    }

    val lock by animateFloatAsState(if (scan != null) 1f else 0f, spring(0.55f, 260f), label = "lock")
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
    val sweep by rememberInfiniteTransition(label = "sw").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "swp",
    )

    Box(Modifier.fillMaxSize().then(if (compact) Modifier.clip(RoundedCornerShape(cornerDp)) else Modifier)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize().pointerInput(camera) {
                detectTransformGestures { _, _, z, _ ->
                    val cam = camera ?: return@detectTransformGestures
                    val st = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                    runCatching { cam.cameraControl.setZoomRatio((st.zoomRatio * z).coerceIn(st.minZoomRatio, st.maxZoomRatio)) }
                }
            },
        )

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val frameDp = if (compact) minOf(maxWidth * 0.58f, 200.dp) else minOf(maxWidth * 0.72f, 300.dp)
            val cy = maxHeight * (if (compact) 0.47f else 0.42f)
            Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
                val fr = frameDp.toPx()
                val shrink = 14.dp.toPx() * lock
                val grow = (1f - intro.value) * 40.dp.toPx()
                // In der Island scannt das ganze Feld: Rahmen und Suchlinie nutzen die komplette Fläche.
                val side = (if (compact) minOf(size.width, size.height) - 4.dp.toPx() else fr) - shrink + grow
                val left = (size.width - side) / 2f
                val top = if (compact) (size.height - side) / 2f else cy.toPx() - side / 2f
                // In der Island folgen die Ecken der Rundung der Island (mit 8 dp Abstand zum Rand).
                val r = if (compact) maxOf(cornerDp.toPx() - 2.dp.toPx(), 10.dp.toPx()) else 26.dp.toPx()
                if (compact) {
                    // Kein dunkler Rand: das Kamerabild bleibt überall hell, nur beim Treffer dunkelt es leicht ab.
                    drawRect(Color.Black.copy(alpha = 0.32f * lock * intro.value))
                } else {
                    drawRect(Color.Black.copy(alpha = (0.55f + 0.2f * lock) * intro.value))
                    drawRoundRect(Color.Transparent, Offset(left, top), GSize(side, side), CornerRadius(r), blendMode = BlendMode.Clear)
                }

                // Ecken
                val col = lerp(Color.White, NothingRed, lock)
                val len = if (compact) maxOf(26.dp.toPx(), r + 14.dp.toPx()) else 34.dp.toPx()
                val sw = 4.dp.toPx()
                val a = intro.value.coerceIn(0f, 1f)
                fun corner(x: Float, y: Float, sx: Float, sy: Float) {
                    // Ein Winkel mit runder Ecke: senkrechtes Stück, Viertelkreis, waagerechtes Stück (für alle vier Ecken gleich).
                    val k = 0.5523f
                    val p = Path()
                    p.moveTo(x, y + sy * len)
                    p.lineTo(x, y + sy * r)
                    p.cubicTo(x, y + sy * r * (1f - k), x + sx * r * (1f - k), y, x + sx * r, y)
                    p.lineTo(x + sx * len, y)
                    drawPath(p, col.copy(alpha = a), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                corner(left, top, 1f, 1f)
                corner(left + side, top, -1f, 1f)
                corner(left + side, top + side, -1f, -1f)
                corner(left, top + side, 1f, -1f)

                // Suchlinie mit Leuchtspur, nur solange nichts gefunden ist
                val la = (1f - lock) * intro.value
                if (la > 0.01f) {
                    val clip = Path().apply { addRoundRect(RoundRect(left, top, left + side, top + side, CornerRadius(r))) }
                    clipPath(clip) {
                        val pad = 18.dp.toPx()
                        val y = top + pad + sweep * (side - 2 * pad)
                        val gh = 70.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, NothingRed.copy(alpha = 0.28f * la), Color.Transparent),
                                startY = y - gh, endY = y + gh,
                            ),
                            topLeft = Offset(left, y - gh), size = GSize(side, gh * 2),
                        )
                        drawLine(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, NothingRed.copy(alpha = la), Color.White.copy(alpha = la), NothingRed.copy(alpha = la), Color.Transparent),
                                startX = left, endX = left + side,
                            ),
                            Offset(left + 8.dp.toPx(), y), Offset(left + side - 8.dp.toPx(), y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round,
                        )
                    }
                }
            }
            if (!compact || scan == null) Text(
                if (scan == null) (if (compact) "CODE IRGENDWO IM FELD HALTEN" else "CODE IM RAHMEN AUSRICHTEN") else "CODE ERKANNT",
                color = Color.White.copy(alpha = 0.85f * intro.value),
                fontFamily = Mono, fontSize = 11.sp, letterSpacing = 2.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = if (compact) maxHeight - 40.dp else cy + frameDp / 2 + 22.dp),
            )
        }

        // Obere Leiste
        Row(
            Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.statusBarsPadding()).padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(onClose, size = if (compact) 38.dp else 46.dp) {
                Canvas(Modifier.size(16.dp)) {
                    val s = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = s.width, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = s.width, cap = StrokeCap.Round)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val zoomed = zoomR > 1.05f
                RoundIcon(
                    { runCatching { camera?.cameraControl?.setZoomRatio(if (zoomed) 1f else 2f) } },
                    zoomed, if (compact) 38.dp else 46.dp,
                ) {
                    val z = (kotlin.math.round(zoomR * 10f) / 10f)
                    val label = (if (z % 1f == 0f) z.toInt().toString() else z.toString()) + "×"
                    Text(label, color = if (zoomed) Color.Black else Color.White, fontFamily = Mono, fontSize = if (label.length > 3) 10.sp else 12.sp, maxLines = 1)
                }
                RoundIcon({ torch = !torch }, torch, if (compact) 38.dp else 46.dp) {
                    Image(
                        QuickActions.icon("torch"), null, Modifier.size(22.dp),
                        colorFilter = ColorFilter.tint(if (torch) Color.Black else Color.White),
                    )
                }
            }
        }

        // Ergebnis-Karte
        Box(Modifier.fillMaxSize().then(if (compact) Modifier.padding(10.dp) else Modifier.navigationBarsPadding().padding(16.dp)), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(
                visible = scan != null,
                enter = slideInVertically(spring(0.7f, 380f)) { it + 80 } + fadeIn(tween(160)),
                exit = slideOutVertically(tween(220)) { it + 80 } + fadeOut(tween(160)),
            ) {
                scan?.let { s -> ResultCard(s, compact, onAgain = { scan = null; analyzer.active = true }) }
            }
        }
    }
}

@Composable
private fun ResultCard(s: Scan, compact: Boolean, onAgain: () -> Unit) {
    val ctx = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 22.dp else 30.dp))
            .background(Color(0xFF0B0B0B))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(if (compact) 22.dp else 30.dp))
            .padding(if (compact) 14.dp else 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(NothingRed))
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            Text(s.label, color = NothingRed, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 2.sp)
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            Text(
                "NOCHMAL", color = TextGray, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAgain).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        Spacer(10)
        Text(s.headline, color = Color.White, fontSize = if (compact) 18.sp else 22.sp, fontWeight = FontWeight.SemiBold, maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis)
        if (s.sub != null) {
            Spacer(4)
            Text(s.sub, color = TextGray, fontSize = 13.sp, maxLines = if (compact) 2 else 4, overflow = TextOverflow.Ellipsis)
        }
        Spacer(if (compact) 12 else 18)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.primary != null && s.onPrimary != null) QrButton(s.primary, true, Modifier.weight(1.4f)) { s.onPrimary.invoke(ctx) }
            QrButton(if (copied) "KOPIERT" else "KOPIEREN", s.primary == null, Modifier.weight(1f)) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("QR-Code", s.raw))
                copied = true
            }
            if (!compact) QrButton("TEILEN", false, Modifier.weight(1f)) {
                runCatching {
                    ctx.startActivity(
                        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, s.raw), null)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
    }
}


private class PanelOwner : androidx.lifecycle.LifecycleOwner {
    val reg = androidx.lifecycle.LifecycleRegistry(this)
    override val lifecycle: androidx.lifecycle.Lifecycle get() = reg
}

/** QR-Scanner in der großen Island (Viereck). Kamera und Erkennung wie im Vollbild; bei Problemen öffnet sich der Vollbild-Scanner. */
@Composable
internal fun QrPanel(modifier: Modifier, cornerDp: androidx.compose.ui.unit.Dp, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val owner = remember { PanelOwner() }
    DisposableEffect(owner) {
        owner.reg.currentState = androidx.lifecycle.Lifecycle.State.RESUMED
        onDispose { owner.reg.currentState = androidx.lifecycle.Lifecycle.State.DESTROYED }
    }
    Box(modifier.clip(RoundedCornerShape(cornerDp)).background(Color.Black)) {
        ScannerContent(
            onClose = onClose, owner = owner, compact = true, cornerDp = cornerDp,
            onFail = { onClose(); QrScanner.startActivity(ctx) },
        )
    }
}
