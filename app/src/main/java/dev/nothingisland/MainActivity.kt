@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package dev.nothingisland

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.core.Spring
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.key
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.atan2
import kotlin.math.hypot
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.abs
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.math.roundToInt

private val CardBorder = Color(0xFF303030)
private val Surface = Color(0xFF131313)

/** Fläche mit Tiefe: oben heller, unten dunkler, dazu ein feiner Lichtkante-Rand (oben stärker). */
private fun Modifier.raised(shape: androidx.compose.ui.graphics.Shape): Modifier = if (AppDesign.nothing) this
    .clip(shape)
    .background(Color(0xFF070707))
    .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.28f))), shape)
else this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(Color(0xFF1D1D1D), Color(0xFF101010))))
    // Lichtkante oben: ein weicher Schimmer gibt der dunklen Fläche Tiefe
    .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.075f), 0.4f to Color.Transparent))
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.03f))), shape)

/** Zweites App-Design im Nothing-Stil: Punktraster, helle Rahmen, Mono-Schrift, Umriss-Knöpfe. Wird oben in SettingsScreen gesetzt. */
private object AppDesign { var nothing = false }

private fun cardShape(base: Int) = RoundedCornerShape((if (AppDesign.nothing) base + 10 else base).dp)

/** Alles-Groß-Texte (Schlüssel der Einstellungen) als normale Überschrift: „NACH UNTEN ZIEHEN“ → „Nach unten ziehen“. */
private fun nice(s: String): String {
    if (s.count { it.isLetter() } < 3 || s != s.uppercase(Locale.GERMAN)) return s
    val sb = StringBuilder(); var up = true; var prev = ' '
    for (c in s.lowercase(Locale.GERMAN)) {
        sb.append(if (up && c.isLetter()) c.uppercaseChar() else c)
        up = c == '-' || c == '(' || (c == ' ' && prev == ',')
        prev = c
    }
    return sb.toString()
}
private val Muted = Color(0xFFB4B4B4)
/** Akzentfarbe als Schrift auf dem dunklen App-Hintergrund (bei dunklem Akzent aufgehellt). */
private val AppAccent: Color get() = IslandTheme.accentOn(Color.Black)

/** Auftrag der Suche: Tab wechseln, Karten aufklappen, Zeile hervorheben. */
private class NavReq(val id: Int, val path: List<String>, val label: String?)

private object SettingsNav {
    var req by mutableStateOf<NavReq?>(null)
    private var counter = 0
    fun go(e: SettingEntry) { req = NavReq(++counter, e.path, if (e.isFold) null else e.label) }
}

private val LocalFoldName = compositionLocalOf { "" }
/** Zeigt von den Aufklapp-Karten nur die genannten (null = alle). So teilt sich FUNKTION in Bereiche auf. */
private val LocalFoldFilter = compositionLocalOf<Set<String>?> { null }

/** Bereich der Island-Startseite. kind: 0 Layout, 1 Funktionskarten (gefiltert), 2 Design, 3 Apps. */
private class Sec(val name: String, val sub: String, val kind: Int, val folds: Set<String>?)

private val SECS = listOf(
    Sec("LAYOUT", "Größe & Form", 0, null),
    Sec("VERHALTEN", "Meldungen & Licht", 1, setOf("ANZEIGE", "MELDUNGEN", "STATUS-ANZEIGEN", "ANIMATIONEN", "LEUCHTEN")),
    Sec("MEDIEN", "Musik & Training", 1, setOf("MUSIK", "TRAINING (STRAVA, POLAR, WAHOO, KOMOOT)")),
    Sec("GESTEN", "Ziehen & Tippen", 1, setOf("NACH UNTEN ZIEHEN", "DOPPELT TIPPEN", "APP STUMMSCHALTEN", "SCHNELLZUGRIFF")),
    Sec("VERBINDUNGEN", "Drucker, Smart Home", 1, setOf("VERBINDUNGEN")),
    Sec("DESIGN", "Farben & Look", 2, null),
    Sec("APPS", "Regeln pro App", 3, null),
)

/** Bereich, in dem ein Sucheintrag liegt. */
private fun secFor(e: SettingEntry): Int = when (e.tab) {
    1 -> 0
    3 -> 5
    4 -> 6
    else -> SECS.indexOfFirst { s -> s.folds != null && e.path.firstOrNull()?.let { p -> p in s.folds } == true }.let { if (it < 0) 1 else it }
}

private fun searchKey(s: String): String = s.lowercase(Locale.GERMAN)
    .replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")

private fun searchExtra(e: SettingEntry): String = when {
    e.label.contains("Leuchten") || e.label.contains("Glow") -> "glow licht schein"
    e.label.contains("Vibrier") || e.label == "HAPTIK" -> "vibration haptik"
    e.label.contains("Zwischenablage") -> "kopiert clipboard"
    else -> ""
}

private fun searchSettings(q: String): List<SettingEntry> {
    val words = searchKey(q).split(' ', '-', '/').filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    val scored = SETTING_INDEX.mapNotNull { e ->
        val label = searchKey(e.label)
        val hay = label + " " + searchKey(e.path.joinToString(" ")) + " " + searchKey(SETTINGS_TABS[e.tab]) + " " + searchKey(searchExtra(e))
        if (!words.all { hay.contains(it) }) return@mapNotNull null
        var sc = 0
        if (words.all { label.contains(it) }) sc += 4
        if (label.startsWith(words[0])) sc += 3
        if (e.isFold) sc += 1
        e to sc
    }
    return scored.sortedByDescending { it.second }.map { it.first }.take(40)
}

private val PIE_TABS = listOf("KACHELN", "AUSSEHEN", "GRIFF")
private val PIE_SECS = listOf(
    Sec("KACHELN", "Funktionen, Ordner, Anordnung", 1, null),
    Sec("AUSSEHEN", "Regler, Farbe, Design", 1, null),
    Sec("GRIFF", "Griff und Verhalten", 1, null),
)

private val PIE_PRESETS: List<Pair<String, (IslandSettings) -> IslandSettings>> by lazy {
    listOf(
        "STANDARD" to PIE_PRESET_STANDARD,
        "NOTHING" to PIE_PRESET_NOTHING,
        "ECKIG" to { x: IslandSettings -> x.copy(pieStyle = 0, pieCorner = 3, pieGap = 12, pieSliderW = 22, pieGrow = 50) },
        "KAPSEL" to { x: IslandSettings -> x.copy(pieStyle = 0, pieCorner = 30, pieGap = 40, pieRing = 70, pieSliderW = 22, pieGrow = 80) },
        "GLAS" to { x: IslandSettings -> x.copy(pieStyle = 0, pieTileAlpha = 55, pieScrim = 40, pieOutline = 1) },
        "KONTRAST" to { x: IslandSettings -> x.copy(pieStyle = 0, pieScrim = 130, pieOutline = 1, pieTileColor = android.graphics.Color.rgb(10, 10, 10), pieHiColor = android.graphics.Color.WHITE, pieIconColor = android.graphics.Color.WHITE, pieSliderColor = android.graphics.Color.WHITE) },
    )
}

private val PIE_PRESET_STANDARD: (IslandSettings) -> IslandSettings = { x ->
    x.copy(pieStyle = 0, pieCorner = 14, pieGap = 20, pieRing = 82, pieSliderW = 28, pieSlGap = 6, pieSlGapHov = 16, pieGrow = 60, pieTileAlpha = 97, pieScrim = 100, pieOutline = 0, pieTileColor = 0, pieHiColor = 0, pieIconColor = 0, pieSliderColor = 0)
}
private val PIE_PRESET_NOTHING: (IslandSettings) -> IslandSettings = { x ->
    x.copy(pieStyle = 1, pieCorner = 10, pieGap = 24, pieRing = 78, pieSliderW = 26, pieGrow = 50, pieTileAlpha = 100, pieScrim = 120, pieOutline = 1, pieTileColor = 0, pieHiColor = 0, pieIconColor = 0, pieSliderColor = 0)
}

private val TABS = listOf("LAYOUT", "FUNKTION", "DESIGN", "APPS")
/** Reihenfolge der Seiten im Einstellungs-Index: 0 = Zahnrad-Seite, 1–4 = Island-Reiter. */
private val SETTINGS_TABS = listOf("EINSTELLUNGEN", "LAYOUT", "FUNKTION", "DESIGN", "APPS")

private val STATUS_TYPES = listOf(
    "torch" to "Taschenlampe",
    "ringer" to "Stumm / Vibration",
    "dnd" to "Nicht stören",
    "hotspot" to "Hotspot",
    "airplane" to "Flugmodus",
    "bluetooth" to "Neues Bluetooth-Gerät kurz anzeigen",
    "charging" to "Laden kurz anzeigen (beim Anstecken)",
    "lowbattery" to "Akku-Warnung (bei 20 % und 10 %)",
    "mic" to "Mikrofon wird verwendet",
    "camera" to "Kamera wird verwendet",
    "powersave" to "Energiesparmodus",
    "location" to "Standort an",
    "alarm" to "Wecker kurz vor dem Klingeln (10 Min.)",
    "calendar" to "Nächster Termin (10 Min. vorher)",
)

class MainActivity : ComponentActivity() {

    // Wird in onResume erhöht, damit der Permission-Status nach Rückkehr aus den Settings neu gelesen wird.
    private var refresh by mutableIntStateOf(0)

    private val btPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    private var tutorialOpen by mutableStateOf(false)
    private var photoFor = ""
    private val photoPick = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val id = photoFor
        if (uri != null && id.isNotEmpty()) Thread {
            if (PrinterPhotos.save(this, id, uri)) runOnUiThread {
                edit { s ->
                    if (id == "bambu" && s.bambuCut == 0) s.copy(bambuCut = 35)
                    else if (id == "creality" && s.crealityCut == 0) s.copy(crealityCut = 35) else s
                }
            }
        }.start()
    }
    private val calPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    private val backupSave = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        val ok = runCatching {
            contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(SettingsBackup.export(this)) } != null
        }.getOrDefault(false)
        android.widget.Toast.makeText(this, if (ok) "Backup gespeichert" else "Backup fehlgeschlagen", android.widget.Toast.LENGTH_LONG).show()
    }
    private val backupLoad = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        val n = if (text == null) -1 else SettingsBackup.import(this, text)
        android.widget.Toast.makeText(
            this,
            if (n >= 0) "$n Einstellungen wiederhergestellt" else "Keine gültige Backup-Datei",
            android.widget.Toast.LENGTH_LONG,
        ).show()
        refresh++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandBus.loadPrefs(this)
        // Für Notiz-Erinnerungen (Android 13+): Benachrichtigungen erlauben.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        setContent {
            val ds by IslandBus.settings.collectAsState()
            androidx.compose.material3.ProvideTextStyle(
                androidx.compose.ui.text.TextStyle(fontFamily = if (ds.appDesign == 1) FontFamily.Monospace else FontFamily.Default),
            ) { SettingsScreen(refreshKey = refresh) }
        }
    }

    override fun onResume() {
        super.onResume()
        // Solange die Einstellungen offen sind, zeigt die Island sich immer (Live-Vorschau).
        IslandBus.setPreview(true)
        A11yGuard.ensureEnabled(this)
        KeepAliveService.start(this)
        IslandListenerService.rebind(this)
        IslandListenerService.instance?.ensureOverlay()
        refresh++
    }

    override fun onPause() {
        IslandBus.setPreview(false)
        super.onPause()
    }

    @Composable
    private fun SettingsScreen(refreshKey: Int) {
        @Suppress("UNUSED_VARIABLE") val key = refreshKey
        val s by IslandBus.settings.collectAsState()
        IslandTheme.apply(s)
        LaunchedEffect(Unit) {
            val sp = getSharedPreferences("island_prefs", MODE_PRIVATE)
            if (!sp.getBoolean("tutorialSeen", false)) tutorialOpen = true
        }
        if (tutorialOpen) TutorialDialog {
            tutorialOpen = false
            getSharedPreferences("island_prefs", MODE_PRIVATE).edit().putBoolean("tutorialSeen", true).apply()
        }
        // Beim Start der App automatisch nach Updates suchen
        LaunchedEffect(Unit) {
            if (IslandBus.settings.value.updateCheck && !UpdateState.busy && UpdateState.result == null) {
                UpdateState.busy = true
                val r = withContext(kotlinx.coroutines.Dispatchers.IO) { UpdateCheck.fetch(this@MainActivity) }
                UpdateState.result = r
                UpdateState.busy = false
                getSharedPreferences("island_prefs", MODE_PRIVATE).edit().putLong("lastUpdateCheck", System.currentTimeMillis()).apply()
            }
        }
        // Tab und Scrollposition liegen außerhalb des key-Blocks, damit ein Theme-Wechsel sie nicht zurücksetzt.
        var sec by rememberSaveable { mutableIntStateOf(-1) } // -1 = Startseite mit Kacheln, sonst Bereich in SECS
        var query by rememberSaveable { mutableStateOf("") }
        var searchOpen by rememberSaveable { mutableStateOf(false) }
        var page by rememberSaveable { mutableIntStateOf(0) } // 0 Island, 1 Kreismenü
        var ptab by rememberSaveable { mutableIntStateOf(-1) } // -1 = Startseite des Kreismenüs
        var openPlugin by rememberSaveable { mutableStateOf<String?>(null) }
        val scroll = rememberScrollState()
        val hscroll = rememberScrollState()
        val pscroll = rememberScrollState()
        val focus = LocalFocusManager.current
        BackHandler(enabled = page == 0 && sec >= 0 && query.isBlank()) { sec = -1 }
        BackHandler(enabled = page == 3 && openPlugin == null) { page = 0 }
        BackHandler(enabled = page == 1 && ptab >= 0) { ptab = -1 }
        LaunchedEffect(s.devMode) {
            if (!s.devMode && page == 3) { page = 0; openPlugin = null }
            if (s.devMode) withContext(kotlinx.coroutines.Dispatchers.IO) { PluginManager.loadAll(this@MainActivity) }
        }
        // Der Suchauftrag gilt nur kurz (Karten aufklappen, hinscrollen, aufleuchten), danach verschwindet er.
        val navReq = SettingsNav.req
        LaunchedEffect(navReq?.id) {
            if (navReq != null) { delay(4000); if (SettingsNav.req?.id == navReq.id) SettingsNav.req = null }
        }
        AppDesign.nothing = s.appDesign == 1
        // Inhalt läuft unter Kopfzeile und Leiste durch und wird oben wie unten ausgeblendet.
        var headerPx by remember { mutableIntStateOf(0) }
        val topInset = with(LocalDensity.current) { headerPx.toDp() }
        val bottomInset = 84.dp
        androidx.compose.runtime.key(IslandTheme.signature, s.appDesign) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).then(
                    if (AppDesign.nothing) Modifier.drawBehind {
                        val step = 22.dp.toPx()
                        val r = 1.2.dp.toPx()
                        var y = step / 2f
                        while (y < size.height) {
                            var x = step / 2f
                            while (x < size.width) { drawCircle(Color.White.copy(alpha = 0.11f), r, Offset(x, y)); x += step }
                            y += step
                        }
                    } else Modifier,
                ),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            ) {
              Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerPx = it.height }
                    .drawWithContent {
                        // wie unten: oben undurchsichtig, zum Inhalt hin ganz durchsichtig
                        drawRect(Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.85f), 0.8f to Color.Black.copy(alpha = 0.4f), 1f to Color.Transparent))
                        drawContent()
                    },
              ) {
                Spacer(Modifier.statusBarsPadding()) // Höhe der Statusleiste
                Spacer(Modifier.height(10.dp)) // die Island sitzt in der Statusleiste, der Titel beginnt direkt darunter
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedVisibility(
                            visible = (page == 0 && sec >= 0) || (page == 1 && ptab >= 0) || (page == 3 && openPlugin != null),
                            enter = fadeIn(tween(200)) + expandHorizontally(spring(dampingRatio = 0.8f, stiffness = 420f)),
                            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180)),
                        ) {
                            Row {
                                HeaderIconButton(active = false, onClick = { if (page == 3) openPlugin = null else if (page == 1) ptab = -1 else sec = -1 }) { c -> BackGlyph(c) }
                                Spacer(Modifier.width(12.dp))
                            }
                        }
                        AnimatedContent(
                            targetState = when { page == 0 && sec >= 0 -> 10 + sec; page == 1 && ptab >= 0 -> 20 + ptab; page == 3 && openPlugin != null -> 100; else -> page },
                            modifier = Modifier.weight(1f),
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                ContentTransform(
                                    targetContentEnter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) { it / 2 * dir } + fadeIn(tween(220, delayMillis = 60)),
                                    initialContentExit = slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -it / 2 * dir } + fadeOut(tween(120)),
                                )
                            },
                            label = "title",
                        ) { p ->
                            Text(
                                when { p == 100 -> PluginManager.info(openPlugin ?: "")?.name ?: "Plugin"; p == 3 -> "Plugins"; p in 20..29 -> nice(PIE_TABS[p - 20]); p >= 10 -> nice(SECS[p - 10].name); p == 0 -> "Nothing Island"; p == 1 -> "Kreismenü"; else -> "Einstellungen" },
                                color = Color.White,
                                fontFamily = DotoFont,
                                fontSize = 28.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    if (page == 0) HeaderIconButton(active = searchOpen, onClick = {
                        if (searchOpen) { query = ""; focus.clearFocus() }
                        searchOpen = !searchOpen
                    }) { c -> SearchGlyph(c) }
                    if (page == 0 || page == 1) HeaderIconButton(active = if (page == 0) s.islandOn else s.pieOn, accentFill = true, onClick = {
                        if (page == 0) edit { it.copy(islandOn = !s.islandOn) } else edit { it.copy(pieOn = !s.pieOn) }
                    }) { c -> PowerGlyph(c) }
                }
                AnimatedVisibility(
                    visible = searchOpen && page == 0,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        SearchField(query, onChange = { query = it }, onClose = { query = ""; searchOpen = false; focus.clearFocus() })
                    }
                }
                Spacer(Modifier.height(14.dp))
              }
                LaunchedEffect(sec) { scroll.scrollTo(0) }
                LaunchedEffect(ptab) { pscroll.scrollTo(0) }
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .zIndex(-1f)
                        .layout { m, c ->
                            val ex = headerPx
                            val hh = c.maxHeight
                            val full = hh + ex + bottomInset.roundToPx()
                            val pl = m.measure(androidx.compose.ui.unit.Constraints(c.minWidth, c.maxWidth, full, full))
                            layout(pl.width, hh) { pl.place(0, -ex) }
                        }
                        ,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        ContentTransform(
                            targetContentEnter = slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = 360f)) { it / 3 * dir } +
                                fadeIn(tween(260, delayMillis = 70)) + scaleIn(spring(stiffness = 400f), initialScale = 0.96f),
                            initialContentExit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 5 * dir } +
                                fadeOut(tween(140)) + scaleOut(tween(220), targetScale = 0.97f),
                        )
                    },
                    label = "page",
                ) { pg ->
                if (pg == 2) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(topInset))
                        StartTab()
                        Spacer(Modifier.height(48.dp + bottomInset))
                    }
                } else if (pg == 1) {
                    Column(Modifier.fillMaxSize().verticalScroll(pscroll).padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(topInset))
                        AnimatedContent(
                            targetState = ptab,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                ContentTransform(
                                    targetContentEnter = slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 6 * dir } +
                                        fadeIn(tween(220, delayMillis = 60)),
                                    initialContentExit = slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) { -it / 8 * dir } +
                                        fadeOut(tween(110)),
                                )
                            },
                            label = "ptab",
                        ) { pt -> Column(Modifier.fillMaxWidth()) { if (pt < 0) PieHome(s) { ptab = it } else PieTab(s, pt) } }
                        Spacer(Modifier.height(48.dp + bottomInset))
                    }
                } else if (pg == 3) {
                    val op = openPlugin
                    if (op != null) Box(Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset)) { PluginViewHost(op) { openPlugin = null } }
                    else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(topInset))
                        PluginsPage { openPlugin = it }
                        Spacer(Modifier.height(48.dp + bottomInset))
                    }
                } else if (query.isNotBlank()) {
                    Box(Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset)) {
                    SearchResults(query) { e ->
                        focus.clearFocus()
                        if (e.tab == 0) page = 2 else { page = 0; sec = secFor(e) }
                        query = ""
                        SettingsNav.go(e)
                    }
                    }
                } else
                // Island-Seite: Startseite mit Kacheln; ein Tipp öffnet den Bereich, der aus der Kachel heraus aufgeht.
                AnimatedContent(
                    targetState = sec,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val opening = initialState < 0 && targetState >= 0
                        val closing = initialState >= 0 && targetState < 0
                        if (opening) ContentTransform(
                            targetContentEnter = fadeIn(tween(240, delayMillis = 60)) +
                                scaleIn(spring(dampingRatio = 0.85f, stiffness = 380f), initialScale = 0.92f) +
                                slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 14 },
                            initialContentExit = fadeOut(tween(140)) + scaleOut(tween(200), targetScale = 1.04f),
                        ) else if (closing) ContentTransform(
                            targetContentEnter = fadeIn(tween(240, delayMillis = 60)) +
                                scaleIn(spring(dampingRatio = 0.85f, stiffness = 380f), initialScale = 1.04f),
                            initialContentExit = fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 0.92f),
                        ) else ContentTransform(fadeIn(tween(200, delayMillis = 60)), fadeOut(tween(120)))
                    },
                    label = "sec",
                ) { t ->
                    if (t < 0) {
                        Column(Modifier.fillMaxSize().verticalScroll(hscroll).padding(horizontal = 24.dp)) {
                            Spacer(Modifier.height(topInset))
                            HomeTab(s) { sec = it }
                            Spacer(Modifier.height(48.dp + bottomInset))
                        }
                    } else if (SECS[t].kind == 3) {
                        Box(Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset)) { AppRulesTab(s) }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scroll)
                                .padding(horizontal = 24.dp),
                        ) {
                            Spacer(Modifier.height(topInset))
                            when (SECS[t].kind) {
                                0 -> LayoutTab(s)
                                1 -> CompositionLocalProvider(LocalFoldFilter provides SECS[t].folds) { FunctionTab(s) }
                                else -> DesignTab(s)
                            }
                            Spacer(Modifier.height(48.dp + bottomInset))
                        }
                    }
                }
                }
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(160.dp).background(
                    Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Black.copy(alpha = 0.85f), 0.8f to Color.Black, 1f to Color.Black),
                ),
            )
            NothingNavBar(
                selected = when (page) { 0 -> 0; 1 -> 1; 3 -> 2; else -> -1 },
                gearSelected = page == 2,
                gearBadge = UpdateState.result is UpdateCheck.Result.Newer,
                onGear = { focus.clearFocus(); page = 2; openPlugin = null },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                items = listOf(
                    NavItem("Island") { c -> IslandGlyph(c) },
                    NavItem("Kreismenü") { c -> PieGlyph(c) },
                    *(if (s.devMode) arrayOf(NavItem("Plugins") { c -> PluginGlyph(c) }) else emptyArray<NavItem>()),
                ),
            ) { i -> focus.clearFocus(); if (i == 0 && page == 0) sec = -1; if (i == 1 && page == 1) ptab = -1; if (i == 2) { page = 3; openPlugin = null } else page = i }
            }
        }
    }

    private fun edit(t: (IslandSettings) -> IslandSettings) = IslandBus.updateSettings(this, t)

    /** Seite „Kreismenü": drei Reiter (Kacheln, Aussehen, Griff). */
    @Composable
    private fun PieTab(s: IslandSettings, pt: Int) {
        val acc by IslandBus.accessibilityOverlay.collectAsState()
        val canWrite = remember(refresh) { Pie.canBrightness(this@MainActivity) }
        var ringSide by rememberSaveable { mutableIntStateOf(0) }
        when (pt) {
            0 -> {
        if (!acc) {
            Reveal(2) {
                Card {
                    Text(
                        "Zurück, Home, Übersicht, Benachrichtigungen, Screenshot und Sperren braucht den Barrierefreiheits-Dienst von Nothing Island. Ohne ihn gehen nur Taschenlampe, Medien, Lautstärke, Apps und die anderen Funktionen.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                    )
                    PillButton("DIENST EINSCHALTEN", filled = true, modifier = Modifier.fillMaxWidth()) {
                        startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
                Reveal(0) {
                    Text(
                        "Halte eine Kachel gedrückt und zieh sie an eine andere Stelle. Neue Funktionen ziehst du von unten auf den Ring.",
                        color = Muted, fontSize = 13.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Reveal(1) { SegmentedControl(listOf("RECHTER RAND", "LINKER RAND"), ringSide) { i -> ringSide = i } }
                Spacer(Modifier.height(10.dp))
                Reveal(2) {
                    Card {
                        if (ringSide == 0) PieBoard(s.pieRight, true) { v -> edit { it.copy(pieRight = v) } }
                        else PieBoard(s.pieLeft, false) { v -> edit { it.copy(pieLeft = v) } }
                    }
                }
                Spacer(Modifier.height(10.dp))
        Reveal(3) {
            FoldCard("REGLER AUSSEN", true) {
                SettingLabel("Oberer Bogen")
                SegmentedControl(Pie.sliderNames, s.pieTop) { i -> edit { it.copy(pieTop = i) } }
                Spacer(Modifier.height(10.dp))
                SettingLabel("Unterer Bogen")
                SegmentedControl(Pie.sliderNames, s.pieBottom) { i -> edit { it.copy(pieBottom = i) } }
                if ((s.pieTop == 3 || s.pieBottom == 3) && !canWrite) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Die Helligkeit zu ändern braucht eine Freigabe von Android (Systemeinstellungen ändern). Ohne sie bleibt dieser Bogen aus.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp),
                    )
                    PillButton("FREIGABE ERTEILEN", filled = true, modifier = Modifier.fillMaxWidth()) {
                        startActivity(
                            Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:$packageName"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
            }
            1 -> {
                Reveal(0) { PiePreview(s) }
                Spacer(Modifier.height(14.dp))
                Reveal(1) { SettingLabel("Stil") }
                Reveal(1) { PieStyleCards(s) }
                Spacer(Modifier.height(14.dp))
        Reveal(2) {
            FoldCard("FARBE", true) {
                SettingLabel("Akzentfarbe")
                val swatches = listOf(
                    android.graphics.Color.HSVToColor(floatArrayOf(138f, 0.42f, 0.86f)),
                    android.graphics.Color.HSVToColor(floatArrayOf(212f, 0.42f, 0.86f)),
                    android.graphics.Color.HSVToColor(floatArrayOf(268f, 0.42f, 0.86f)),
                    android.graphics.Color.HSVToColor(floatArrayOf(332f, 0.42f, 0.86f)),
                    android.graphics.Color.HSVToColor(floatArrayOf(22f, 0.5f, 0.9f)),
                    android.graphics.Color.HSVToColor(floatArrayOf(48f, 0.5f, 0.9f)),
                    android.graphics.Color.HSVToColor(floatArrayOf(0f, 0f, 0.9f)),
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val sysSel = s.pieColor == 0
                    Box(
                        Modifier.size(38.dp).clip(CircleShape)
                            .background(Brush.sweepGradient(listOf(Color(0xFFA8D5A9), Color(0xFF8FB8E8), Color(0xFFC3A6E8), Color(0xFFE8A6C8), Color(0xFFE8B98F), Color(0xFFA8D5A9))))
                            .border(if (sysSel) 2.dp else 1.dp, if (sysSel) Color.White else CardBorder, CircleShape)
                            .clickable { edit { it.copy(pieColor = 0) } },
                    )
                    swatches.forEach { col ->
                        val sel = s.pieColor == col
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(Color(col))
                                .border(if (sel) 2.dp else 1.dp, if (sel) Color.White else CardBorder, CircleShape)
                                .clickable { edit { it.copy(pieColor = col) } },
                        )
                    }
                }
                Text(
                    if (s.pieColor == 0) "Folgt den Farben deines Hintergrundbilds (Material You)." else "Eigene Farbe. Mit dem Regler stellst du den Farbton fein ein.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp),
                )
                if (s.pieColor != 0) {
                    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(s.pieColor, it) }
                    SettingSlider("Farbton", "${hsv[0].roundToInt()}°", hsv[0], 0f..359f) { v ->
                        val sat = if (hsv[1] < 0.05f) 0.42f else hsv[1]
                        val vv = if (hsv[2] < 0.5f) 0.86f else hsv[2]
                        edit { it.copy(pieColor = android.graphics.Color.HSVToColor(floatArrayOf(v.coerceIn(0f, 359f), sat, vv))) }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
                Spacer(Modifier.height(10.dp))
                Reveal(3) {
                    FoldCard("FEINEINSTELLUNG", false) {
                FoldCard("FARBEN IM DETAIL", false) {
                    ColorPick("Kacheln", s.pieTileColor, "Automatisch aus der Akzentfarbe") { c -> edit { it.copy(pieTileColor = c) } }
                    Spacer(Modifier.height(8.dp))
                    ColorPick("Hervorhebung", s.pieHiColor, "Automatisch aus der Akzentfarbe") { c -> edit { it.copy(pieHiColor = c) } }
                    Spacer(Modifier.height(8.dp))
                    ColorPick("Symbole", s.pieIconColor, "Automatisch") { c -> edit { it.copy(pieIconColor = c) } }
                    Spacer(Modifier.height(8.dp))
                    ColorPick("Regler", s.pieSliderColor, "Wie die Hervorhebung") { c -> edit { it.copy(pieSliderColor = c) } }
                    Spacer(Modifier.height(6.dp))
                }
                FoldCard("DESIGN", false) {
                    SettingSlider("Rand um die Kacheln", if (s.pieOutline == 0) "aus" else "${s.pieOutline} dp", s.pieOutline.toFloat(), 0f..4f) { v -> edit { it.copy(pieOutline = v.roundToInt()) } }
                    SettingSlider("Rundung der Kacheln", "${s.pieCorner} dp", s.pieCorner.toFloat(), 0f..30f) { v -> edit { it.copy(pieCorner = v.roundToInt()) } }
                    SettingSlider("Abstand der Kacheln", "%.1f°".format(s.pieGap / 10f), s.pieGap.toFloat(), 0f..60f) { v -> edit { it.copy(pieGap = (v / 2f).roundToInt() * 2) } }
                    SettingSlider("Dicke des Rings", "${s.pieRing} dp", s.pieRing.toFloat(), 50f..100f) { v -> edit { it.copy(pieRing = v.roundToInt()) } }
                    SettingSlider("Dicke der Regler", "${s.pieSliderW} dp", s.pieSliderW.toFloat(), 16f..40f) { v -> edit { it.copy(pieSliderW = v.roundToInt()) } }
                    SettingSlider("Abstand Kacheln zu Reglern", "${s.pieSlGap} dp", s.pieSlGap.toFloat(), 0f..40f) { v -> edit { it.copy(pieSlGap = v.roundToInt()) } }
                    SettingSlider("Abstand beim Wählen einer Kachel", "${s.pieSlGapHov} dp", s.pieSlGapHov.toFloat(), 0f..60f) { v -> edit { it.copy(pieSlGapHov = v.roundToInt()) } }
                    SettingSlider("Größe der Symbole", "${s.pieIconSize} dp", s.pieIconSize.toFloat(), 16f..36f) { v -> edit { it.copy(pieIconSize = v.roundToInt()) } }
                    SettingSlider("Wachsen der Kachel", "${s.pieGrow} %", s.pieGrow.toFloat(), 0f..120f) { v -> edit { it.copy(pieGrow = (v / 5f).roundToInt() * 5) } }
                    SettingSlider("Deckkraft der Kacheln", "${s.pieTileAlpha} %", s.pieTileAlpha.toFloat(), 40f..100f) { v -> edit { it.copy(pieTileAlpha = v.roundToInt()) } }
                    SettingSlider("Abdunkeln dahinter", "${s.pieScrim} %", s.pieScrim.toFloat(), 0f..130f) { v -> edit { it.copy(pieScrim = (v / 5f).roundToInt() * 5) } }
                    ToggleRow("Uhr in der Mitte", s.pieClock) { c -> edit { it.copy(pieClock = c) } }
                    ToggleRow("Beschriftung oben", s.pieLabel) { c -> edit { it.copy(pieLabel = c) } }
                    Spacer(Modifier.height(6.dp))
                    PillButton("STANDARD WIEDERHERSTELLEN", filled = false, modifier = Modifier.fillMaxWidth()) {
                        edit { PIE_PRESET_STANDARD(it) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                    }
                }
            }
            else -> {
        Reveal(0) {
            FoldCard("GRIFF", true) {
                SettingLabel("Seite")
                SegmentedControl(listOf("LINKS", "RECHTS", "BEIDE"), s.pieSide) { i -> edit { it.copy(pieSide = i) } }
                Spacer(Modifier.height(8.dp))
                SettingSlider("Höhe am Rand", "${s.pieY} %", s.pieY.toFloat(), 10f..90f) { v -> edit { it.copy(pieY = v.roundToInt()) } }
                SettingSlider("Länge des Griffs", "${s.pieSize} dp", s.pieSize.toFloat(), 60f..320f) { v -> edit { it.copy(pieSize = (v / 10f).roundToInt() * 10) } }
                SettingSlider("Größe des Menüs", "${s.pieScale} %", s.pieScale.toFloat(), 70f..140f) { v -> edit { it.copy(pieScale = (v / 5f).roundToInt() * 5) } }
                ToggleRow("Griff als dünnen Strich zeigen", s.pieHandle) { c -> edit { it.copy(pieHandle = c) } }
            }
        }
                Spacer(Modifier.height(10.dp))
        Reveal(1) {
            FoldCard("VERHALTEN", false) {
                ToggleRow("Vibration beim Auswählen", s.pieHaptic) { c -> edit { it.copy(pieHaptic = c) } }
                ToggleRow("Im Querformat ausblenden", s.pieHideLand) { c -> edit { it.copy(pieHideLand = c) } }
                ToggleRow("Auf dem Sperrbildschirm ausblenden", s.pieHideLock) { c -> edit { it.copy(pieHideLock = c) } }
            }
        }
            }
        }
    }

    /** Ring zum Anfassen: Kacheln halten und verschieben, Funktionen von unten auf den Ring ziehen. */
    @Composable
    private fun PieBoard(csv: String, fromRight: Boolean, onChange: (String) -> Unit) {
        val ctx = this@MainActivity
        val d = LocalDensity.current.density
        val haptic = LocalHapticFeedback.current
        val st by IslandBus.settings.collectAsState()
        val pal = remember(st.pieStyle, st.pieColor, st.pieTileColor, st.pieHiColor, st.pieIconColor, st.pieSliderColor) { Pie.palette(ctx) }
        val rootSlots = csv.split(',').filter { it.isNotBlank() && !it.startsWith("slider:") && (Pie.isFolder(it) || QuickActions.tile(it) != null) }
        var openF by remember { mutableIntStateOf(-1) }
        val inFolder = openF in rootSlots.indices && Pie.isFolder(rootSlots[openF])
        val slots: List<String> = if (inFolder) Pie.folderKeys(rootSlots[openF]).filter { !Pie.isFolder(it) } else rootSlots
        fun set(l: List<String>) {
            if (inFolder) {
                val fk = rootSlots[openF]
                val nk = Pie.folderKey(Pie.folderName(fk), l, Pie.folderIcon(fk))
                onChange(rootSlots.toMutableList().also { it[openF] = nk }.joinToString(","))
            } else onChange(l.joinToString(","))
        }
        val itemMap = remember(csv, openF) { slots.associateWith { Pie.items(it).firstOrNull() } }
        val rootItems = remember(csv) { rootSlots.associateWith { Pie.items(it).firstOrNull() } }
        val palKeys = remember { listOf("fld:Ordner") + QuickActions.tiles.map { it.key } }
        val palIcons = remember {
            palKeys.map { k ->
                val ic = if (Pie.isFolder(k)) "folder" else (QuickActions.tile(k)?.icon ?: "grid")
                QuickActions.icon(ic).asAndroidBitmap()
            }
        }
        var selected by remember { mutableIntStateOf(-1) }
        var palSel by remember { mutableIntStateOf(-1) }
        var dropF by remember { mutableIntStateOf(-1) }
        val modeA = remember { Anim() }
        var dragKey by remember { mutableStateOf<String?>(null) }
        var dragFrom by remember { mutableIntStateOf(-1) }
        var dragPos by remember { mutableStateOf(Offset.Zero) }
        var insIdx by remember { mutableIntStateOf(-1) }
        val scope = rememberCoroutineScope()
        var pressPal by remember { mutableIntStateOf(-1) }
        val popA = remember { Anim() }
        var popId by remember { mutableStateOf<String?>(null) }
        val liftA = remember { Anim() }
        val flyA = remember { Anim() }
        val moveA = remember { Anim() }
        val partA = remember { Anim() }
        val flyDur = remember { floatArrayOf(260f) }
        val flyMode = remember { intArrayOf(0) }
        val sigHold = remember { arrayOf("") }
        var epoch by remember { mutableIntStateOf(0) }
        var tick by remember { mutableStateOf(0L) }
        var parts by remember { mutableStateOf<List<FloatArray>>(emptyList()) }
        var partAt by remember { mutableStateOf(Offset.Zero) }
        var dragOrigin by remember { mutableStateOf(Offset.Zero) }
        var flyKey by remember { mutableStateOf<String?>(null) }
        var flyFrom by remember { mutableStateOf(Offset.Zero) }
        var flyTo by remember { mutableStateOf<Offset?>(null) }
        val lastMids = remember { HashMap<String, Float>() }
        val prevMids = remember { HashMap<String, Float>() }
        val selIdx = if (selected in slots.indices) selected else -1
        val pFill = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
        val pLine = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE } }
        val pIcon = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG) }
        val pText = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.MONOSPACE } }
        val apath = remember { android.graphics.Path() }
        val maxSlots = Pie.MAX_SLOTS

        Column(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wPx = constraints.maxWidth.toFloat()
                val hasFolder = rootSlots.any { Pie.isFolder(it) } || (dragKey?.let { Pie.isFolder(it) } == true)
                val ringH = (if (hasFolder) 392f else 292f) * d
                val cell = 50f * d
                val cg = 8f * d
                val cols = ((wPx + cg) / (cell + cg)).toInt().coerceAtLeast(3)
                val rows = (palKeys.size + cols - 1) / cols
                val palTop = ringH + 46f * d
                val totalH = palTop + rows * (cell + cg)
                val cx = if (fromRight) wPx else 0f
                val cy = ringH / 2f
                val rad = 138f * d
                val r1 = rad * 0.4f
                val sx = if (fromRight) -1f else 1f
                val padL = (wPx - (cols * (cell + cg) - cg)) / 2f
                // Ordner offen: der Hauptring schrumpft nach innen, der Ordner bildet den nächsten Ring außen
                val sub = inFolder
                val rootN = rootSlots.size.coerceAtLeast(1)
                val rMainIn = r1
                val eIn = if (sub) rad + 8f * d else r1
                val eOut = if (sub) rad + 46f * d else rad
                val fMidDeg = if (sub) -90f + (openF + 0.5f) * 180f / rootN else 0f
                fun stepOf(n: Int): Float = if (sub) minOf(24f, 170f / n.coerceAtLeast(1)) else 180f / n.coerceAtLeast(1)
                fun startOf(n: Int): Float = if (!sub) -90f else (fMidDeg - stepOf(n) * n / 2f).coerceIn(-88f, 88f - stepOf(n) * n)

                fun palHit(p: Offset): Int {
                    if (p.y < palTop || p.x < padL) return -1
                    val col = ((p.x - padL) / (cell + cg)).toInt()
                    val row = ((p.y - palTop) / (cell + cg)).toInt()
                    if (col !in 0 until cols) return -1
                    val idx = row * cols + col
                    return if (idx in palKeys.indices) idx else -1
                }
                fun slotHit(p: Offset, n: Int): Int {
                    if (n == 0 || p.y > ringH + 6f * d) return -1
                    val lx = (p.x - cx) * sx
                    val ly = p.y - cy
                    val dist = hypot(lx, ly)
                    if (lx <= 0f || dist < (if (sub) eIn else r1 * 0.8f) || dist > eOut + 14f * d) return -1
                    val phi = Math.toDegrees(atan2(ly, lx).toDouble()).toFloat()
                    val idx = Math.floor(((phi - startOf(n)) / stepOf(n)).toDouble()).toInt()
                    return if (sub) (if (idx in 0 until n) idx else -1) else idx.coerceIn(0, n - 1)
                }
                fun insertAt(p: Offset, restSize: Int): Int {
                    val dk0 = dragKey
                    if (inFolder && dk0 != null && Pie.isFolder(dk0)) return -1
                    val lx = (p.x - cx) * sx
                    val ly = p.y - cy
                    if (p.y > ringH + 6f * d || lx <= -10f * d || hypot(lx, ly) > eOut + 60f * d) return -1
                    if (sub && hypot(lx, ly) < eIn - 12f * d) return -1
                    val phi = Math.toDegrees(atan2(ly, lx.coerceAtLeast(0.01f)).toDouble()).toFloat()
                    val nn = restSize + 1
                    return Math.floor(((phi.coerceIn(-90f, 90f) - startOf(nn)) / stepOf(nn)).toDouble()).toInt().coerceIn(0, restSize)
                }
                fun palItem(i: Int): String = palKeys[i]
                fun resetDrag() { dragKey = null; dragFrom = -1; insIdx = -1; dropF = -1 }
                fun updateDrag(p: Offset) {
                    val restList = if (dragFrom >= 0) slots.filterIndexed { i, _ -> i != dragFrom } else slots
                    val dk0 = dragKey
                    var df = -1
                    if (!inFolder && dk0 != null && !Pie.isFolder(dk0) && restList.isNotEmpty()) {
                        val lx = (p.x - cx) * sx
                        val ly = p.y - cy
                        val dist = hypot(lx, ly)
                        if (lx > 0f && p.y <= ringH + 6f * d && dist >= r1 && dist <= rad + 8f * d) {
                            val phi = Math.toDegrees(atan2(ly, lx).toDouble()).toFloat()
                            val i = (((phi + 90f) / 180f) * restList.size).toInt().coerceIn(0, restList.size - 1)
                            if (Pie.isFolder(restList[i]) && Pie.folderKeys(restList[i]).size < maxSlots) df = i
                        }
                    }
                    if (df != dropF) { dropF = df; if (df >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    insIdx = if (df >= 0) -1 else insertAt(p, restList.size)
                }

                val rest = if (dragFrom in slots.indices) slots.filterIndexed { i, _ -> i != dragFrom } else slots
                val canInsert = dragKey != null && insIdx >= 0 && (dragFrom >= 0 || slots.size < maxSlots)
                val display: List<String?> = if (canInsert) rest.toMutableList<String?>().also { it.add(insIdx.coerceIn(0, rest.size), null) } else rest
                val sig = display.joinToString("|") { it ?: "∅" }
                if (sigHold[0] != sig) { prevMids.clear(); prevMids.putAll(lastMids); sigHold[0] = sig; moveA.go() }
                LaunchedEffect(sig) { runTicker { tick = it } }
                LaunchedEffect(epoch) { runTicker { tick = it } }
                LaunchedEffect(insIdx) {
                    if (insIdx >= 0 && dragKey != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }

                Box(Modifier.fillMaxWidth().animateContentSize(spring(0.9f, 320f))) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height((totalH / d).dp)
                        .pointerInput(csv, wPx, fromRight, inFolder, openF) {
                            detectTapGestures(onPress = { off ->
                                pressPal = if (off.y > ringH + 6f * d) palHit(off) else -1
                                tryAwaitRelease()
                                pressPal = -1
                            }) { off ->
                                if (inFolder && ((off.y < 30f * d && (if (fromRight) off.x < wPx * 0.55f else off.x > wPx * 0.45f)) || (off.y <= ringH && hypot(off.x - cx, off.y - cy) < rMainIn * 0.85f))) {
                                    openF = -1; selected = -1; palSel = -1; modeA.go(); epoch++
                                } else if (inFolder && off.y <= ringH && (off.x - cx) * sx > 0f && hypot(off.x - cx, off.y - cy) < eIn - 2f * d) {
                                    val phi = Math.toDegrees(atan2(off.y - cy, (off.x - cx) * sx).toDouble()).toFloat()
                                    val mi = (((phi + 90f) / 180f) * rootN).toInt().coerceIn(0, rootN - 1)
                                    openF = if (mi != openF && Pie.isFolder(rootSlots[mi])) mi else -1
                                    selected = -1; palSel = -1; modeA.go(); epoch++
                                } else if (off.y <= ringH + 6f * d) {
                                    val i = slotHit(off, slots.size)
                                    if (!inFolder && i >= 0 && Pie.isFolder(slots[i])) {
                                        openF = i; selected = -1; palSel = -1; modeA.go(); epoch++
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else selected = if (i == selIdx) -1 else i
                                    palSel = -1
                                } else {
                                    val p = palHit(off)
                                    palSel = if (p == palSel) -1 else p
                                    selected = -1
                                }
                            }
                        }
                        .pointerInput(csv, wPx, fromRight, inFolder, openF) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { off ->
                                    val fromRing = off.y <= ringH + 6f * d
                                    if (fromRing) {
                                        val i = slotHit(off, slots.size)
                                        if (i >= 0) { dragKey = slots[i]; dragFrom = i }
                                    } else {
                                        val p = palHit(off)
                                        if (p >= 0) { dragKey = palItem(p); dragFrom = -1; dragOrigin = Offset(padL + (p % cols) * (cell + cg) + cell / 2f, palTop + (p / cols) * (cell + cg) + cell / 2f) }
                                    }
                                    if (dragKey != null) {
                                        selected = -1; palSel = -1
                                        dragPos = off
                                        updateDrag(off)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        liftA.go(); epoch++
                                    }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    if (dragKey != null) {
                                        dragPos += amount
                                        updateDrag(dragPos)
                                    }
                                },
                                onDragEnd = {
                                    val key = dragKey
                                    if (key != null) {
                                        val restList = if (dragFrom >= 0) slots.filterIndexed { i, _ -> i != dragFrom } else slots
                                        if (dropF in restList.indices) {
                                            val fk = restList[dropF]
                                            val nk = Pie.folderKey(Pie.folderName(fk), Pie.folderKeys(fk) + key, Pie.folderIcon(fk))
                                            val newRoot = restList.toMutableList().also { it[dropF] = nk }
                                            popId = "$nk#${newRoot.take(dropF).count { it == nk }}"
                                            val rA = Math.toRadians((-90f + (dropF + 0.5f) * 180f / newRoot.size).toDouble())
                                            val rm2 = (rad + r1) / 2f
                                            flyKey = key
                                            flyFrom = Offset(dragPos.x, dragPos.y - 46f * d)
                                            flyTo = Offset(cx + sx * rm2 * Math.cos(rA).toFloat(), cy + rm2 * Math.sin(rA).toFloat())
                                            flyMode[0] = 0; flyDur[0] = 260f; flyA.go(); popA.go(); epoch++
                                            set(newRoot)
                                            selected = -1
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else if (insIdx >= 0 && (dragFrom >= 0 || slots.size < maxSlots)) {
                                            val l = restList.toMutableList()
                                            val at = insIdx.coerceIn(0, l.size)
                                            l.add(at, key)
                                            popId = "$key#${l.take(at).count { it == key }}"
                                            val n2 = l.size
                                            val rA = Math.toRadians((startOf(n2) + (at + 0.5f) * stepOf(n2)).toDouble())
                                            val rm2 = (eOut + eIn) / 2f
                                            flyKey = key
                                            flyFrom = Offset(dragPos.x, dragPos.y - 46f * d)
                                            flyTo = Offset(cx + sx * rm2 * Math.cos(rA).toFloat(), cy + rm2 * Math.sin(rA).toFloat())
                                            flyMode[0] = 0; flyDur[0] = 260f; flyA.go(); popA.go(); epoch++
                                            set(l)
                                            selected = -1
                                            if (!inFolder && Pie.isFolder(key)) { openF = at; modeA.go() }
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else if (dragFrom >= 0) {
                                            flyKey = key
                                            flyFrom = Offset(dragPos.x, dragPos.y - 46f * d)
                                            flyTo = null
                                            flyMode[0] = 1; flyDur[0] = 170f; flyA.go()
                                            parts = makeParticles(); partAt = flyFrom; partA.go(); epoch++
                                            set(restList)
                                            selected = -1
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else {
                                            flyKey = key
                                            flyFrom = Offset(dragPos.x, dragPos.y - 46f * d)
                                            flyTo = dragOrigin
                                            flyMode[0] = 2; flyDur[0] = 340f; flyA.go(); epoch++
                                        }
                                    }
                                    resetDrag()
                                },
                                onDragCancel = { resetDrag() },
                            )
                        },
                ) {
                    drawIntoCanvas { cv ->
                        if (tick < 0L) return@drawIntoCanvas
                        val c = cv.nativeCanvas
                        val n = display.size.coerceAtLeast(1)
                        val gap = 1.6f
                        val half = (stepOf(n) / 2f - gap).coerceAtLeast(2f)
                        val cornerR = (st.pieCorner.coerceIn(2, 20) * 0.8f) * d
                        // dezenter Halbkreis als Hintergrund
                        pFill.style = android.graphics.Paint.Style.FILL
                        pFill.color = android.graphics.Color.argb(16, 255, 255, 255)
                        c.drawCircle(cx, cy, eOut + 8f * d, pFill)
                        if (sub) {
                            // der normale Ring bleibt unverändert stehen, der Ordner öffnet sich als neuer Ring daneben
                            rootSlots.forEachIndexed { i, rk ->
                                val mm = -90f + (i + 0.5f) * 180f / rootN
                                val hh = (90f / rootN - 1.6f).coerceAtLeast(2f)
                                Pie.sectorPath(apath, cx, cy, sx, r1, rad, mm - hh, mm + hh, cornerR)
                                pFill.style = android.graphics.Paint.Style.FILL
                                pFill.color = if (i == openF) pal[0] else pal[1]
                                c.drawPath(apath, pFill)
                                pLine.strokeWidth = 1f * d
                                pLine.color = android.graphics.Color.argb(if (i == openF) 0 else 60, 255, 255, 255)
                                c.drawPath(apath, pLine)
                                val ic = rootItems[rk]?.icon
                                if (ic != null) {
                                    val rm = (rad + r1) / 2f
                                    val rr2 = Math.toRadians(mm.toDouble())
                                    val ix = cx + sx * rm * Math.cos(rr2).toFloat()
                                    val iy = cy + rm * Math.sin(rr2).toFloat()
                                    val z = 24f * d
                                    pIcon.colorFilter = if (rootItems[rk]?.tint != false) android.graphics.PorterDuffColorFilter(if (i == openF) pal[3] else pal[4], android.graphics.PorterDuff.Mode.SRC_IN) else null
                                    c.drawBitmap(ic, null, android.graphics.RectF(ix - z / 2, iy - z / 2, ix + z / 2, iy + z / 2), pIcon)
                                }
                            }
                        }
                        val counts = HashMap<String, Int>()
                        val newLast = HashMap<String, Float>()
                        display.forEachIndexed { j, key ->
                            val base = key ?: "∅"
                            val occ = counts.getOrDefault(base, 0)
                            counts[base] = occ + 1
                            val id = "$base#$occ"
                            val curMid = startOf(n) + (j + 0.5f) * stepOf(n)
                            val pm = prevMids[id] ?: curMid
                            val mid = pm + (curMid - pm) * springEase(moveA.t(520f))
                            newLast[id] = mid
                            val popS = (if (id == popId) 0.35f + 0.65f * springEase(popA.t(460f)) else 1f) * (if (sub) 0.55f + 0.45f * springEase(modeA.t(460f)) else 1f)
                            val rmid = (eOut + eIn) / 2f
                            val pvx = cx + sx * rmid * Math.cos(Math.toRadians(mid.toDouble())).toFloat()
                            val pvy = cy + rmid * Math.sin(Math.toRadians(mid.toDouble())).toFloat()
                            c.save()
                            if (popS != 1f) c.scale(popS, popS, pvx, pvy)
                            Pie.sectorPath(apath, cx, cy, sx, eIn, eOut, mid - half, mid + half, cornerR)
                            if (key == null) {
                                pLine.strokeWidth = 1.6f * d
                                pLine.color = android.graphics.Color.argb(170, 255, 255, 255)
                                pLine.pathEffect = android.graphics.DashPathEffect(floatArrayOf(7f * d, 5f * d), 0f)
                                c.drawPath(apath, pLine)
                                pLine.pathEffect = null
                            } else {
                                val isSel = (dragKey == null && j == selIdx) || (dragKey != null && j == dropF)
                                pFill.color = if (isSel) pal[0] else pal[1]
                                c.drawPath(apath, pFill)
                                pLine.strokeWidth = 1f * d
                                pLine.color = android.graphics.Color.argb(if (isSel) 0 else 60, 255, 255, 255)
                                c.drawPath(apath, pLine)
                                val ic = itemMap[key]?.icon
                                if (ic != null) {
                                    val rm = (eOut + eIn) / 2f
                                    val rr2 = Math.toRadians(mid.toDouble())
                                    val ix = cx + sx * rm * Math.cos(rr2).toFloat()
                                    val iy = cy + rm * Math.sin(rr2).toFloat()
                                    val z = 24f * d
                                    pIcon.colorFilter = if (itemMap[key]?.tint == true) android.graphics.PorterDuffColorFilter(if (isSel) pal[3] else pal[4], android.graphics.PorterDuff.Mode.SRC_IN) else null
                                    c.drawBitmap(ic, null, android.graphics.RectF(ix - z / 2, iy - z / 2, ix + z / 2, iy + z / 2), pIcon)
                                }
                            }
                            c.restore()
                        }
                        lastMids.clear(); lastMids.putAll(newLast)
                        // Mitte: Zähler
                        pFill.color = android.graphics.Color.argb(150, 0, 0, 0)
                        val rC = if (sub) rMainIn else r1
                        c.drawCircle(cx, cy, rC * 0.78f, pFill)
                        pText.textAlign = android.graphics.Paint.Align.CENTER
                        pText.textSize = 13f * d
                        pText.color = android.graphics.Color.WHITE
                        if (inFolder) {
                            pText.textSize = 24f * d
                            c.drawText("‹", cx + sx * rC * 0.38f, cy + 8f * d, pText)
                        } else c.drawText("${slots.size}/$maxSlots", cx + sx * rC * 0.38f, cy + 4f * d, pText)
                        // Kopfzeile
                        val dk = dragKey
                        val head = when {
                            dk != null && dropF >= 0 -> "IN DEN ORDNER LEGEN"
                            dk != null && dragFrom >= 0 && insIdx < 0 -> "LOSLASSEN ENTFERNT DIE KACHEL"
                            dk != null && dragFrom < 0 && slots.size >= maxSlots -> "DER RING IST VOLL"
                            dk != null -> Pie.name(dk).uppercase()
                            selIdx >= 0 -> Pie.name(slots[selIdx]).uppercase()
                            inFolder -> "‹  " + Pie.folderName(rootSlots[openF]).ifBlank { "Ordner" }.uppercase()
                            slots.isEmpty() -> "NOCH LEER"
                            else -> "KACHELN HALTEN UND ZIEHEN"
                        }
                        pText.textAlign = if (fromRight) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT
                        pText.textSize = 11f * d
                        pText.color = if (dk != null && dropF < 0 && dragFrom >= 0 && insIdx < 0) android.graphics.Color.rgb(255, 110, 110) else android.graphics.Color.argb(230, 255, 255, 255)
                        c.drawText(head, if (fromRight) 4f * d else wPx - 4f * d, 18f * d, pText)
                        // Palette
                        pText.textAlign = android.graphics.Paint.Align.LEFT
                        pText.textSize = 10f * d
                        pText.color = android.graphics.Color.argb(150, 255, 255, 255)
                        c.drawText("FUNKTIONEN  ·  AUF DEN RING ZIEHEN", padL, ringH + 22f * d, pText)
                        palKeys.forEachIndexed { i, _ ->
                            val col = i % cols
                            val row = i / cols
                            val l = padL + col * (cell + cg)
                            val tp = palTop + row * (cell + cg)
                            val isPal = i == palSel
                            pFill.color = if (isPal) pal[0] else pal[1]
                            c.drawRoundRect(android.graphics.RectF(l, tp, l + cell, tp + cell), 14f * d, 14f * d, pFill)
                            pLine.strokeWidth = 1f * d
                            pLine.color = android.graphics.Color.argb(if (isPal) 0 else 55, 255, 255, 255)
                            c.drawRoundRect(android.graphics.RectF(l, tp, l + cell, tp + cell), 14f * d, 14f * d, pLine)
                            val z = 26f * d
                            pIcon.colorFilter = android.graphics.PorterDuffColorFilter(if (isPal) pal[3] else pal[4], android.graphics.PorterDuff.Mode.SRC_IN)
                            c.drawBitmap(palIcons[i], null, android.graphics.RectF(l + (cell - z) / 2, tp + (cell - z) / 2, l + (cell + z) / 2, tp + (cell + z) / 2), pIcon)
                        }
                        // Name der gedrückten oder gewählten Funktion
                        val hp = if (dk != null) -1 else if (pressPal >= 0) pressPal else palSel
                        if (hp in palKeys.indices) {
                            val nm = Pie.name(palKeys[hp]).uppercase()
                            pText.textSize = 11f * d
                            pText.textAlign = android.graphics.Paint.Align.CENTER
                            val tw = pText.measureText(nm) + 24f * d
                            val hc = hp % cols
                            val hr = hp / cols
                            val mx = padL + hc * (cell + cg) + cell / 2f
                            val tl = (mx - tw / 2f).coerceIn(4f * d, wPx - tw - 4f * d)
                            val tt = palTop + hr * (cell + cg) - 32f * d
                            pFill.style = android.graphics.Paint.Style.FILL
                            pFill.color = android.graphics.Color.WHITE
                            c.drawRoundRect(android.graphics.RectF(tl, tt, tl + tw, tt + 25f * d), 12.5f * d, 12.5f * d, pFill)
                            pText.color = android.graphics.Color.BLACK
                            c.drawText(nm, tl + tw / 2f, tt + 17f * d, pText)
                        }
                        // Gezogene Kachel
                        fun ghost(gk: String, gx: Float, gy: Float, scl: Float, al: Float) {
                            pFill.style = android.graphics.Paint.Style.FILL
                            pFill.color = android.graphics.Color.argb((70 * al).toInt(), 0, 0, 0)
                            c.drawCircle(gx, gy + 5f * d * scl, 31f * d * scl, pFill)
                            pFill.color = androidx.core.graphics.ColorUtils.setAlphaComponent(pal[0], (255 * al).toInt().coerceIn(0, 255))
                            c.drawCircle(gx, gy, 28f * d * scl, pFill)
                            val gi = if (Pie.isFolder(gk)) QuickActions.icon("folder").asAndroidBitmap() else itemMap[gk]?.icon ?: palKeys.indexOf(gk).let { if (it >= 0) palIcons[it] else null }
                            if (gi != null) {
                                val z = 28f * d * scl
                                val tint = Pie.isFolder(gk) || (itemMap[gk]?.tint ?: true)
                                pIcon.colorFilter = if (tint) android.graphics.PorterDuffColorFilter(pal[3], android.graphics.PorterDuff.Mode.SRC_IN) else null
                                pIcon.alpha = (255 * al).toInt().coerceIn(0, 255)
                                c.drawBitmap(gi, null, android.graphics.RectF(gx - z / 2, gy - z / 2, gx + z / 2, gy + z / 2), pIcon)
                                pIcon.alpha = 255
                            }
                        }
                        if (dk != null) ghost(dk, dragPos.x, dragPos.y - 46f * d, 0.7f + 0.3f * springEase(liftA.t(320f)), 1f)
                        val fk = flyKey
                        val ft = flyA.t(flyDur[0])
                        if (fk != null && ft < 1f) {
                            val f = easeOut(ft)
                            val to = flyTo
                            when {
                                flyMode[0] == 0 && to != null -> ghost(fk, flyFrom.x + (to.x - flyFrom.x) * f, flyFrom.y + (to.y - flyFrom.y) * f, 1f - 0.45f * f, 1f - f * f)
                                flyMode[0] == 2 && to != null -> ghost(fk, flyFrom.x + (to.x - flyFrom.x) * f, flyFrom.y + (to.y - flyFrom.y) * f, 1f - 0.3f * f, 1f - f * f * f)
                                else -> ghost(fk, flyFrom.x, flyFrom.y, 1f - f, 1f - f)
                            }
                        }
                        drawParticles(c, pFill, parts, partAt.x, partAt.y, partA.t(520f), d, pal[0])
                    }
                }
                }
            }
            // Auswahl, Ordner-Inhalt und weitere Quellen
            val selKey = slots.getOrNull(selIdx)
            if (selKey != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Pie.name(selKey), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    MiniButton("✕  ENTFERNEN", true) { set(slots.filterIndexed { j, _ -> j != selIdx }); selected = -1 }
                }
                if (Pie.isFolder(selKey)) PieFolderEditor(selKey) { nk -> set(slots.toMutableList().also { l -> l[selIdx] = nk }) }
            }
            if (palSel in palKeys.indices) {
                val pk = palKeys[palSel]
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Pie.name(pk), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    MiniButton("＋  HINZUFÜGEN", slots.size < maxSlots) {
                        set(slots + pk)
                        selected = if (Pie.isFolder(pk)) slots.size else -1
                        palSel = -1
                    }
                }
            }
            if (inFolder) PieFolderEditor(rootSlots[openF]) { nk -> onChange(rootSlots.toMutableList().also { it[openF] = nk }.joinToString(",")) }
            if (!inFolder && slots.size < maxSlots) {
                AppTilePicker(emptyList()) { set(slots + it) }
                HaDevicePicker(emptyList()) { set(slots + it) }
            }
        }
    }

    /** Kleine Karten pro Stil: Mini-Menü mit den echten Werten der Vorlage. */
    @Composable
    private fun PieStyleCards(s: IslandSettings) {
        val ctx = this@MainActivity
        val scr = rememberScrollState()
        val total = PIE_PRESETS.size
        val pos = if (scr.maxValue > 0) (scr.value.toFloat() / scr.maxValue * (total - 1)).roundToInt() else 0
        Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(scr).padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PIE_PRESETS.forEach { (name, fn) ->
                val ps = remember(s) { fn(s) }
                val active = ps == s
                val pal = remember(ps) { Pie.paletteFor(ctx, ps) }
                Column(
                    Modifier
                        .width(116.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0C0C0C))
                        .border(if (active) 2.dp else 1.dp, if (active) Color.White else CardBorder, RoundedCornerShape(20.dp))
                        .clickable { edit { fn(it) } }
                        .padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(86.dp)) {
                        drawIntoCanvas { cv ->
                            val c = cv.nativeCanvas
                            val dd = density
                            val cx = size.width
                            val cy = size.height / 2f
                            val rad = size.height * 0.40f
                            val k = rad / (142f * dd)
                            val r1 = (rad - ps.pieRing.coerceIn(40, 110) * dd * k).coerceAtLeast(rad * 0.28f)
                            val gp = ps.pieGap / 10f
                            val cr = ps.pieCorner * dd * k
                            val sw = ps.pieSliderW * dd * k
                            val sr0 = rad + 5f * dd * k * 3f
                            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                            val path = android.graphics.Path()
                            // Verlauf dahinter
                            val g = android.graphics.RadialGradient(
                                cx, cy, rad * 2.1f,
                                intArrayOf(android.graphics.Color.argb((150 * ps.pieScrim / 100f).toInt().coerceIn(0, 255), 255, 255, 255).let { android.graphics.Color.argb(26, 255, 255, 255) }, 0),
                                floatArrayOf(0f, 1f), android.graphics.Shader.TileMode.CLAMP,
                            )
                            p.shader = g
                            c.drawRect(0f, 0f, size.width, size.height, p)
                            p.shader = null
                            // Regler
                            fun arc(a0: Float, a1: Float, col: Int) {
                                val m = sr0 + sw / 2f
                                p.style = android.graphics.Paint.Style.STROKE
                                p.strokeCap = android.graphics.Paint.Cap.ROUND
                                p.strokeWidth = sw
                                p.color = col
                                c.drawArc(android.graphics.RectF(cx - m, cy - m, cx + m, cy + m), 180f - a1, a1 - a0, false, p)
                            }
                            if (ps.pieStyle == 1) {
                                val dp2 = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                                for (rw in 0 until 2) {
                                    val rr3 = sr0 + sw * (0.25f + 0.5f * rw)
                                    dp2.color = android.graphics.Color.argb(70, 255, 255, 255)
                                    Pie.dotArc(c, cx, cy, -1f, rr3, -80f, -6f, 0.9f * dd, 3.4f * dd, dp2)
                                    Pie.dotArc(c, cx, cy, -1f, rr3, 80f, 6f, 0.9f * dd, 3.4f * dd, dp2)
                                    dp2.color = android.graphics.Color.WHITE
                                    Pie.dotArc(c, cx, cy, -1f, rr3, -6f, -40f, 0.9f * dd, 3.4f * dd, dp2)
                                    Pie.dotArc(c, cx, cy, -1f, rr3, 80f, 46f, 0.9f * dd, 3.4f * dd, dp2)
                                }
                            } else {
                                arc(-80f, -6f, pal[2]); arc(-42f, -6f, pal[5])
                                arc(6f, 80f, pal[2]); arc(46f, 80f, pal[5])
                            }
                            // Kacheln
                            val n = 5
                            val hi = 2
                            val tot = n + ps.pieGrow / 100f
                            var acc = 0f
                            for (i in 0 until n) {
                                val w = 1f + (if (i == hi) ps.pieGrow / 100f else 0f)
                                val a0 = -90f + 180f * acc / tot
                                acc += w
                                val a1 = -90f + 180f * acc / tot
                                Pie.sectorPath(path, cx, cy, -1f, r1, rad, a0 + gp, a1 - gp, cr)
                                p.style = android.graphics.Paint.Style.FILL
                                p.color = if (i == hi) pal[0] else androidx.core.graphics.ColorUtils.setAlphaComponent(pal[1], (ps.pieTileAlpha * 2.55f).toInt().coerceIn(0, 255))
                                c.drawPath(path, p)
                                val ol = if (ps.pieStyle == 1) maxOf(1, ps.pieOutline) else ps.pieOutline
                                if (ol > 0 && i != hi) {
                                    p.style = android.graphics.Paint.Style.STROKE
                                    p.strokeWidth = ol * dd * 0.7f
                                    p.color = android.graphics.Color.argb(90, 255, 255, 255)
                                    c.drawPath(path, p)
                                }
                            }
                        }
                    }
                    Text(name, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 1.sp)
                }
            }
        }
        if (scr.canScrollForward) Canvas(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(16.dp, 30.dp)) {
            val w = size.width; val h = size.height
            drawLine(Color.White, Offset(w * 0.2f, h * 0.18f), Offset(w * 0.8f, h * 0.5f), 5f, StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.8f, h * 0.5f), Offset(w * 0.2f, h * 0.82f), 5f, StrokeCap.Round)
        }
        if (scr.canScrollBackward) Canvas(Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(16.dp, 30.dp)) {
            val w = size.width; val h = size.height
            drawLine(Color.White, Offset(w * 0.8f, h * 0.18f), Offset(w * 0.2f, h * 0.5f), 5f, StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.82f), 5f, StrokeCap.Round)
        }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            repeat(total) { i ->
                val on = i == pos
                Box(
                    Modifier.padding(horizontal = 3.dp).size(if (on) 7.dp else 5.dp).clip(CircleShape)
                        .background(if (on) Color.White else Color(0xFF444444)),
                )
            }
        }
        }
    }

    /** Farbwahl: Automatik, feste Farben oder Farbton, Sättigung und Helligkeit. */
    @Composable
    private fun ColorPick(label: String, value: Int, autoName: String, onChange: (Int) -> Unit) {
        SettingLabel(label)
        fun hsvC(h: Float, sa: Float, v: Float) = android.graphics.Color.HSVToColor(floatArrayOf(h, sa, v))
        val swatches = listOf(
            hsvC(0f, 0f, 1f), hsvC(0f, 0f, 0.6f), hsvC(0f, 0f, 0.08f),
            hsvC(0f, 0.7f, 0.92f), hsvC(25f, 0.75f, 0.95f), hsvC(48f, 0.7f, 0.95f), hsvC(138f, 0.6f, 0.8f),
            hsvC(190f, 0.6f, 0.9f), hsvC(212f, 0.6f, 0.92f), hsvC(268f, 0.5f, 0.92f), hsvC(332f, 0.55f, 0.95f),
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF161616))
                    .border(if (value == 0) 2.dp else 1.dp, if (value == 0) Color.White else CardBorder, CircleShape)
                    .clickable { onChange(0) },
                contentAlignment = Alignment.Center,
            ) { Text("A", color = Muted, fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
            swatches.forEach { col ->
                val sel = value == col
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color(col))
                        .border(if (sel) 2.dp else 1.dp, if (sel) Color.White else CardBorder, CircleShape)
                        .clickable { onChange(col) },
                )
            }
        }
        if (value == 0) {
            Text(autoName, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
        } else {
            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(value, it) }
            SettingSlider("Farbton", "${hsv[0].roundToInt()}°", hsv[0], 0f..359f) { v -> onChange(hsvC(v.coerceIn(0f, 359f), hsv[1], hsv[2])) }
            SettingSlider("Sättigung", "${(hsv[1] * 100).roundToInt()} %", hsv[1] * 100f, 0f..100f) { v -> onChange(hsvC(hsv[0], v / 100f, hsv[2])) }
            SettingSlider("Helligkeit", "${(hsv[2] * 100).roundToInt()} %", hsv[2] * 100f, 3f..100f) { v -> onChange(hsvC(hsv[0], hsv[1], v / 100f)) }
        }
    }

    /** Inhalt eines Ordners: Name und bis zu 8 Kacheln (Funktionen, Apps, Geräte). */
    @Composable
    private fun PieFolderEditor(key: String, onChange: (String) -> Unit) {
        val name = Pie.folderName(key)
        val keys = Pie.folderKeys(key)
        val icon = Pie.folderIcon(key)
        var adding by remember { mutableStateOf(false) }
        fun upd(n: String, l: List<String>, ic: String = icon) = onChange(Pie.folderKey(n, l, ic))
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, top = 4.dp, bottom = 10.dp)) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, CardBorder, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                if (name.isEmpty()) Text("Name des Ordners", color = Muted, fontSize = 14.sp)
                BasicTextField(
                    value = name,
                    onValueChange = { upd(it, keys) },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppAccent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            SettingLabel("Symbol")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("grid", "folder", "star", "music", "bulb", "gear", "plug", "scene", "camera", "note", "wifi", "bell", "printer", "sun").forEach { ic ->
                    val on = ic == icon
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (on) Color.White else Color.Transparent)
                            .border(1.dp, if (on) Color.White else CardBorder, RoundedCornerShape(14.dp))
                            .clickable { upd(name, keys, ic) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(QuickActions.icon(ic), null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(if (on) Color.Black else Color.White))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (keys.isEmpty()) Text("Der Ordner ist leer. Füge Kacheln hinzu. Im Menü öffnest du ihn, indem du auf seiner Kachel weiter nach außen wischst.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            ReorderList(keys, { f, to -> upd(name, keys.toMutableList().also { l -> l.add(to, l.removeAt(f)) }) }) { i, k, h ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    DragHandle(h)
                    Text(Pie.name(k), color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    MiniButton("✕", true) { upd(name, keys.filterIndexed { j, _ -> j != i }) }
                }
            }
            if (keys.size < Pie.MAX_SLOTS) {
                Spacer(Modifier.height(6.dp))
                PillButton(if (adding) "FERTIG" else "ZUM ORDNER HINZUFÜGEN", filled = false, modifier = Modifier.fillMaxWidth()) { adding = !adding }
                if (adding) {
                    fun add(k: String) { upd(name, keys + k) }
                    Spacer(Modifier.height(6.dp))
                    AppTilePicker(emptyList()) { add(it) }
                    HaDevicePicker(emptyList()) { add(it) }
                    SettingLabel("Funktionen")
                    QuickActions.tiles.forEach { tl ->
                        Text("+  " + tl.name, color = AppAccent, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().clickable { add(tl.key) }.padding(vertical = 8.dp))
                    }
                }
            }
        }
    }

    @Composable
    private fun SearchField(value: String, onChange: (String) -> Unit, onClose: () -> Unit) {
        val shape = RoundedCornerShape(50)
        val fr = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(120); runCatching { fr.requestFocus() } }
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, CardBorder, shape)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text("Einstellungen suchen", color = Muted, fontSize = 14.sp)
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(fr),
                )
            }
            Text("✕", color = Muted, fontSize = 15.sp, modifier = Modifier.clickable(onClick = onClose).padding(start = 12.dp))
        }
    }

    @Composable
    private fun SearchResults(query: String, onPick: (SettingEntry) -> Unit) {
        val results = remember(query) { searchSettings(query) }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            if (results.isEmpty()) {
                Text("Nichts gefunden.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
            }
            results.forEach { e ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPick(e) }
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                ) {
                    Text(e.label, color = Color.White, fontSize = 14.sp)
                    val crumb = (listOf(SETTINGS_TABS[e.tab]) + e.path.filter { it != e.label }).joinToString("  ›  ")
                    Text(crumb, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
            Spacer(Modifier.height(48.dp))
        }
    }

    // ---------------------------------------------------------------- START

    @Composable
    private fun StartTab() {
        val ctx = this@MainActivity
        val overlayOk = Settings.canDrawOverlays(ctx)
        val a11yOk = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().split(':').any { it.startsWith("$packageName/") }
        val batteryOk = (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        val listenerOk = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(packageName)
        val btOk = Build.VERSION.SDK_INT < 31 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

        val ver = remember {
            runCatching {
                val pi = packageManager.getPackageInfo(packageName, 0)
                "Version ${pi.versionName} · Build ${pi.longVersionCode}"
            }.getOrDefault("Version unbekannt")
        }

        // Update-Hinweis: die Suche läuft beim Start der App (siehe SettingsScreen), hier auch auf Knopfdruck.
        val sv by IslandBus.settings.collectAsState()
        val upd = UpdateState.result
        val updBusy = UpdateState.busy
        val scope = rememberCoroutineScope()
        fun runCheck() {
            if (UpdateState.busy) return
            UpdateState.busy = true
            scope.launch {
                val r = withContext(kotlinx.coroutines.Dispatchers.IO) { UpdateCheck.fetch(ctx) }
                UpdateState.result = r
                UpdateState.busy = false
                getSharedPreferences("island_prefs", MODE_PRIVATE).edit().putLong("lastUpdateCheck", System.currentTimeMillis()).apply()
            }
        }
        val found = upd as? UpdateCheck.Result.Newer
        if (found != null) {
            Column(
                Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(24.dp))
                    .background(Surface).padding(20.dp),
            ) {
                Text("Update verfügbar", color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text(found.info.name, color = Color.White, fontSize = 15.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("HERUNTERLADEN", filled = true, modifier = Modifier.fillMaxWidth()) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(found.info.apkUrl))) }
                }
            }
        }

        GroupLabel("APP", first = true)
        ListGroup {
            ListRow(0, "Version", ver, divider = false)
            ListRow(
                1, "Updates",
                when {
                    updBusy -> "Suche läuft …"
                    found != null -> "Neue Version verfügbar"
                    upd is UpdateCheck.Result.UpToDate -> "Du hast die neueste Version"
                    upd is UpdateCheck.Result.Failed -> "Suche fehlgeschlagen (kein Internet?)"
                    else -> "Noch nicht geprüft"
                },
                onClick = { runCheck() },
            ) { Text(if (updBusy) "…" else "Prüfen", color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            ListRow(1, "Beim Start nach Updates suchen", hlLabel = "Beim Start nach Updates suchen") {
                NothingSwitch(sv.updateCheck) { c -> IslandBus.updateSettings(ctx) { it.copy(updateCheck = c) } }
            }
            ListRow(2, "Tutorial ansehen", onClick = { tutorialOpen = true }) { ListChevron() }
        }

        GroupLabel("AUSSEHEN")
        ListGroup {
            Column(Modifier.fillMaxWidth().then(rowHighlight("Design der App").modifier).padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text("Design der App", color = Color.White, fontSize = 15.sp)
                Text(
                    "Modern: ruhige Flächen mit Tiefe. Nothing: Punktraster, helle Rahmen, Mono-Schrift und Umriss-Knöpfe.",
                    color = Muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
                SegmentedControl(listOf("MODERN", "NOTHING"), sv.appDesign) { v -> edit { it.copy(appDesign = v) } }
            }
        }

        GroupLabel("EINRICHTUNG")
        ListGroup {
            if (!overlayOk) {
                ListRow(4, "Über anderen Apps anzeigen", "Fehlt: Notiz und Antworten können nicht öffnen", divider = false, onClick = {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { SetupMark(false) }
            }
            ListRow(12, "Im Hintergrund aktiv halten", "Stille Benachrichtigung hält die App am Leben", divider = !overlayOk,
                hlLabel = "Im Hintergrund aktiv halten (stille Benachrichtigung)") {
                NothingSwitch(sv.keepAlive) { c ->
                    edit { it.copy(keepAlive = c) }
                    if (c) KeepAliveService.start(ctx) else KeepAliveService.stop(ctx)
                }
            }
            ListRow(3, "Zugriff auf Benachrichtigungen", onClick = {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }) { SetupMark(listenerOk) }
            ListRow(4, "Über der Statusleiste anzeigen", "Barrierefreiheit", onClick = {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }) { SetupMark(a11yOk) }
            ListRow(5, "Akku-Optimierung aus", "Damit die App im Hintergrund aktiv bleibt", onClick = {
                runCatching {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                }.onFailure {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }) { SetupMark(batteryOk) }
            if (Build.VERSION.SDK_INT >= 31) {
                ListRow(6, "Bluetooth-Namen lesen", "Für die Kopfhörer-Anzeige", onClick = {
                    btPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
                }) { SetupMark(btOk) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Die Barrierefreiheit legt die Island über die Symbole oben und hält die App zuverlässig im Hintergrund am Leben. Die App liest dabei keine Bildschirminhalte. Falls Android die Option ausgraut: Einstellungen > Apps > Nothing Island > ⋮ > „Eingeschränkte Einstellungen zulassen“.",
            color = Muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (A11yGuard.isWanted(ctx) && !a11yOk) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Android hat die Barrierefreiheit für Nothing Island ausgeschaltet (das passiert, wenn die App beendet wird). Schalte sie oben wieder ein. Damit die App das künftig selbst macht, einmalig am PC: adb shell pm grant dev.nothingisland android.permission.WRITE_SECURE_SETTINGS",
                color = AppAccent,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        GroupLabel("VERHALTEN")
        ListGroup {
            ListFold("SPARMODUS", 7, "Sparmodus", when (sv.powerSaver) { 0 -> "AUS"; 1 -> "AUTO"; else -> "IMMER" }, first = true) {
                Text(
                    "Spart Akku: keine Dauer-Animationen (Equalizer, Puls), Zustände werden seltener geprüft. Bei ausgeschaltetem Bildschirm pausiert die Prüfung immer.",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "AUS", 1 to "AUTOMATISCH", 2 to "IMMER").forEach { (k, n) ->
                        Chip(n, sv.powerSaver == k) { edit { it.copy(powerSaver = k) } }
                    }
                }
                Text(
                    "Automatisch: aktiv, wenn der Energiesparmodus des Handys an ist oder der Akku unter 20 % liegt.",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                if (sv.powerSaver != 0) {
                    Text(
                        "Weiterlaufen lassen, auch wenn der Sparmodus aktiv ist (braucht etwas mehr Akku):",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    ToggleRow("Musik-Welle unten in der großen Bubble", sv.lpWave) { c -> edit { it.copy(lpWave = c) } }
                    ToggleRow("Equalizer-Balken bei Musik", sv.lpEq) { c -> edit { it.copy(lpEq = c) } }
                    ToggleRow("Leuchten um die Pille", sv.lpGlow) { c -> edit { it.copy(lpGlow = c) } }
                    ToggleRow("Pulsierender LIVE-Punkt", sv.lpPulse) { c -> edit { it.copy(lpPulse = c) } }
                    ToggleRow("Wellige Fortschrittsbalken (sonst gerade Linie)", sv.lpBar) { c -> edit { it.copy(lpBar = c) } }
                }
        
            }
            ListFold("HAPTIK", 8, "Haptik", if (sv.haptics) "AN" else "AUS") {
                ToggleRow("Kurz vibrieren beim Aufklappen", sv.haptics) { c ->
                    edit { it.copy(haptics = c) }
                    if (c) QuickActions.hapticPlay(ctx, sv.hapticStyle, sv.hapticMs, sv.hapticAmp)
                }
                Text("Art der Vibration", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "FEIN", 1 to "SANFT", 2 to "KLICK", 3 to "DOPPELT", 4 to "FREI").forEach { (k, n) ->
                        Chip(n, sv.hapticStyle == k) {
                            edit { it.copy(hapticStyle = k) }
                            QuickActions.hapticPlay(ctx, k, sv.hapticMs, sv.hapticAmp)
                        }
                    }
                }
                SettingSlider("Stärke", "${(sv.hapticAmp * 100f / 255f).roundToInt()} %", sv.hapticAmp.toFloat(), 10f..255f) { v ->
                    edit { it.copy(hapticAmp = v.roundToInt()) }
                }
                if (sv.hapticStyle == 4) {
                    SettingSlider("Dauer", "${sv.hapticMs} ms", sv.hapticMs.toFloat(), 5f..120f) { v ->
                        edit { it.copy(hapticMs = v.roundToInt()) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                PillButton("AUSPROBIEREN", filled = false, modifier = Modifier.fillMaxWidth()) {
                    QuickActions.hapticPlay(ctx, sv.hapticStyle, sv.hapticMs, sv.hapticAmp)
                }
                Spacer(Modifier.height(8.dp))
        
            }
        }

        GroupLabel("WERKZEUGE")
        ListGroup {
            ListFold("TESTEN", 9, "Testen", "", first = true) {
                Text("Zeigt Beispiele in der Island.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("MELDUNG", filled = true, modifier = Modifier.weight(1f)) {
                        postTestMessage("Nothing Island", "Test-Benachrichtigung", "So sieht deine Island aus.", 0)
                    }
                    PillButton("STAPEL", filled = false, modifier = Modifier.weight(1f)) {
                        // Mehrere Meldungen kurz hintereinander: zum Testen von Stapel, Durchwischen und Zusammenfassen.
                        val tests = listOf(
                            Triple("Nachrichten", "Lena", "Hast du kurz Zeit?"),
                            Triple("Kalender", "Termin in 10 Min", "Team-Meeting"),
                            Triple("Mail", "Rechnung Oktober", "Anbei die Rechnung als PDF."),
                            Triple("Nachrichten", "Max", "Bin gleich da"),
                        )
                        val h = android.os.Handler(android.os.Looper.getMainLooper())
                        tests.forEachIndexed { i, t -> h.postDelayed({ postTestMessage(t.first, t.second, t.third, i + 1) }, i * 900L) }
                    }
                    PillButton("PANEL", filled = false, modifier = Modifier.weight(1f)) { IslandBus.setQuick(true) }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("TIMER", filled = false, modifier = Modifier.weight(1f)) {
                        val left = 5 * 60_000L
                        IslandBus.upsertOngoing(demoTimer(System.currentTimeMillis() + left, left))
                    }
                    PillButton("MUSIK", filled = false, modifier = Modifier.weight(1f)) { DemoPlayer.start(this@MainActivity) }
                    PillButton("NAVI", filled = false, modifier = Modifier.weight(1f)) { IslandBus.upsertOngoing(demoNav()) }
                }
                Spacer(Modifier.height(10.dp))
                PillButton("ALLES LEEREN", filled = false, modifier = Modifier.fillMaxWidth()) {
                    IslandBus.removeOngoing("demo-timer")
                    IslandBus.removeOngoing("demo-music")
                    IslandBus.removeOngoing("demo-nav")
                    IslandBus.removeOngoing("demo-workout")
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Tipp: Tippe auf die kleine Pille, um sie aufzuklappen. Tippen auf die Ruhe-Pille oder langes Drücken auf die kleine Pille öffnet den Schnellzugriff. Mehrere Meldungen liegen wie Karten übereinander: Wischen entfernt die oberste, die nächste rückt nach.",
                    color = Muted,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
        
            }
            ListRow(10, "Einstellungen sichern", "Layout, Schalter, Kacheln, App-Regeln (ohne Home-Assistant-Zugang)", onClick = {
                backupSave.launch("nothingisland-backup.json")
            }) { ListChevron() }
            ListRow(11, "Wiederherstellen", "Aus einer Sicherungsdatei laden", onClick = {
                backupLoad.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
            }) { ListChevron() }
        }

        GroupLabel("ENTWICKLER")
        ListGroup {
            ListRow(9, "Entwicklermodus", "Schaltet Plugins (Plugin-Store) und Protokolle (Absturz, Diagnose) frei", divider = false, hlLabel = "Entwicklermodus") {
                NothingSwitch(sv.devMode) { c -> edit { it.copy(devMode = c) } }
            }
        }

        var crash by remember { mutableStateOf(CrashLog.read(ctx)) }
        crash?.takeIf { sv.devMode }?.let { text ->
            SectionLabel("LETZTER ABSTURZ")
            Card {
                Text(
                    text.take(1500),
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("KOPIEREN", filled = true, modifier = Modifier.weight(1f)) {
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Absturz", text))
                }
                PillButton("LÖSCHEN", filled = false, modifier = Modifier.weight(1f)) {
                    CrashLog.clear(ctx)
                    crash = null
                }
            }
        }

        var dump by remember { mutableStateOf(getSharedPreferences("island_prefs", MODE_PRIVATE).getString("workoutDump", null)) }
        dump?.takeIf { sv.devMode }?.let { text ->
            SectionLabel("LETZTE TRAININGS-BENACHRICHTIGUNG")
            Card {
                Text(
                    text.take(1200),
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("KOPIEREN", filled = true, modifier = Modifier.weight(1f)) {
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Training", text))
                }
                PillButton("LÖSCHEN", filled = false, modifier = Modifier.weight(1f)) {
                    getSharedPreferences("island_prefs", MODE_PRIVATE).edit().remove("workoutDump").apply()
                    dump = null
                }
            }
        }

        var clipDump by remember { mutableStateOf(getSharedPreferences("island_prefs", MODE_PRIVATE).getString("clipDump", null)) }
        clipDump?.takeIf { sv.devMode }?.let { text ->
            SectionLabel("LETZTE ZWISCHENABLAGE")
            Card {
                Text(text, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
            Spacer(Modifier.height(10.dp))
            PillButton("LÖSCHEN", filled = false, modifier = Modifier.fillMaxWidth()) {
                getSharedPreferences("island_prefs", MODE_PRIVATE).edit().remove("clipDump").apply()
                clipDump = null
            }
        }

    }

    /** Test-Meldung mit Antwort und "Als gelesen markieren". [n] unterscheidet die Meldungen voneinander. */
    private fun postTestMessage(app: String, title: String, text: String, n: Int) {
        // Test-Apps haben einen eigenen Paketnamen, damit sich das Stummschalten ausprobieren lässt.
        val pkg = "test.$app"
        val left = IslandBus.muteRemainingMs(pkg)
        if (left > 0L) {
            android.widget.Toast.makeText(this, "$app ist stumm (noch ${(left + 59_999L) / 60_000L} Min)", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val replyPi = android.app.PendingIntent.getBroadcast(
            this, 31, Intent(this, TestReceiver::class.java).setAction(TestReceiver.ACTION_REPLY),
            android.app.PendingIntent.FLAG_MUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val readPi = android.app.PendingIntent.getBroadcast(
            this, 32, Intent(this, TestReceiver::class.java).setAction(TestReceiver.ACTION_READ),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        IslandBus.post(
            IslandEvent(
                key = "test-$n", pkg = pkg, app = app, title = title, text = text,
                reply = IslandReply(replyPi, android.app.RemoteInput.Builder(TestReceiver.KEY_REPLY).setLabel("Antworten").build()),
                markRead = readPi,
            ),
        )
    }

    // ---------------------------------------------------------------- LAYOUT

    @Composable
    private fun LayoutTab(s: IslandSettings) {
        val widthCap = (resources.configuration.screenWidthDp - 8).coerceAtLeast(220)
        FoldCard("KLEINE PILLE", true) {
            // Aufgehen: Pfeile zeigen die Richtung, der Punkt ist die feste Kante (Kamera).
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0, 1, 2).forEach { v ->
                    DirButton(v, s.expandDir == v, Modifier.weight(1f)) { edit { it.copy(expandDir = v) } }
                }
            }
            if (s.expandDir != 0) ToggleRow("Große Bubbles auch aus der Kamera-Kante ziehen (statt mittig)", s.bigFromCamera) { c -> edit { it.copy(bigFromCamera = c) } }
            SettingSlider("Horizontal", "${s.offsetX} dp", s.offsetX.toFloat(), -150f..150f) { v -> edit { it.copy(offsetX = v.roundToInt()) } }
            SettingSlider("Abstand von oben", "${s.offsetY} dp", s.offsetY.toFloat(), 0f..300f) { v -> edit { it.copy(offsetY = v.roundToInt()) } }
            SettingSlider("Größe", "${(s.scale * 100).roundToInt()} %", s.scale, 0.7f..1.5f) { v -> edit { it.copy(scale = (v * 20f).roundToInt() / 20f) } }
            SettingSlider("Breite der kleinen Pille", "${(s.widthFactor * 100).roundToInt()} %", s.widthFactor, 0.8f..1.8f) { v -> edit { it.copy(widthFactor = (v * 20f).roundToInt() / 20f) } }
            SettingSlider("Maximale Breite (kleine Pille)", "${s.maxWidth} dp", s.maxWidth.toFloat(), 140f..480f) { v -> edit { it.copy(maxWidth = v.roundToInt()) } }
            SettingSlider("Kamera-Lücke (Mitte bleibt frei)", "${s.cameraGap} dp", s.cameraGap.toFloat(), 0f..100f) { v -> edit { it.copy(cameraGap = v.roundToInt()) } }
            SettingSlider("Abrundung der kleinen Pille", "${(s.smallRoundness * 100).roundToInt()} %", s.smallRoundness, 0.2f..1f) { v -> edit { it.copy(smallRoundness = (v * 20f).roundToInt() / 20f) } }
            SettingSlider("Abstand Symbol → Text (links)", "${s.iconTextGap} dp", s.iconTextGap.toFloat(), 0f..24f) { v -> edit { it.copy(iconTextGap = v.roundToInt()) } }
        }

        FoldCard("QUERFORMAT", false) {
            Text("Kamera links oder rechts: Die kleine Pille steht senkrecht am Rand, große Bubbles hängen daneben.", color = TextGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            ToggleRow("Meldungen oben in der Mitte (statt senkrecht am Rand; zeigt sie auch bei \"Im Querformat ausblenden\")", s.landTopAlert) { c -> edit { it.copy(landTopAlert = c) } }
            Text("Kamera links (Pille am linken Rand)", color = TextGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            SettingSlider("Position entlang der Kante (+ = nach unten)", "${s.landShift} dp", s.landShift.toFloat(), -200f..200f) { v -> edit { it.copy(landShift = v.roundToInt()) } }
            SettingSlider("Abstand zum Rand (kleine Pille)", "${s.landEdge} dp", s.landEdge.toFloat(), 0f..60f) { v -> edit { it.copy(landEdge = v.roundToInt()) } }
            Text("Kamera rechts (Pille am rechten Rand)", color = TextGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            SettingSlider("Position entlang der Kante (+ = nach unten)", "${s.landShift3} dp", s.landShift3.toFloat(), -200f..200f) { v -> edit { it.copy(landShift3 = v.roundToInt()) } }
            SettingSlider("Abstand zum Rand (kleine Pille)", "${s.landEdge3} dp", s.landEdge3.toFloat(), 0f..60f) { v -> edit { it.copy(landEdge3 = v.roundToInt()) } }
            SettingSlider("Breite der senkrechten Bubbles", "${s.landBigW} dp", s.landBigW.toFloat(), 120f..320f) { v ->
                edit { it.copy(landBigW = v.roundToInt()) }
                IslandBus.post(previewAlert())
            }
            SettingSlider("Höhe der großen Bubbles", "${(s.landBigH * 100).roundToInt()} %", s.landBigH, 0.6f..1.8f) { v ->
                edit { it.copy(landBigH = (v * 20f).roundToInt() / 20f) }
                IslandBus.post(previewAlert())
            }
            SettingSlider("Größe der großen Bubbles", "${(s.landBigScale * 100).roundToInt()} %", s.landBigScale, 0.6f..1.5f) { v ->
                edit { it.copy(landBigScale = (v * 20f).roundToInt() / 20f) }
                IslandBus.post(previewAlert())
            }
        }

        FoldCard("AUFGEKLAPPTE PILLE", false) {
            SettingSlider("Größe", "${(s.expandedScale * 100).roundToInt()} %", s.expandedScale, 0.7f..2f) { v ->
                edit { it.copy(expandedScale = (v * 20f).roundToInt() / 20f) }
                IslandBus.post(previewAlert())
            }
            SettingSlider("Rahmen wächst bis", "${(s.expandedFrameMax * 100).roundToInt()} %", s.expandedFrameMax, 0.7f..2f) { v ->
                edit { it.copy(expandedFrameMax = (v * 20f).roundToInt() / 20f) }
                IslandBus.post(previewAlert())
            }
            SettingSlider("Breite", "${minOf(s.expandedWidth, widthCap)} dp", s.expandedWidth.toFloat(), 200f..widthCap.toFloat()) { v ->
                edit { it.copy(expandedWidth = v.roundToInt()) }
                IslandBus.post(previewAlert())
            }
            SettingSlider("Abrundung der Ecken", "${s.expandedCorner} dp", s.expandedCorner.toFloat(), 0f..60f) { v ->
                edit { it.copy(expandedCorner = v.roundToInt()) }
                IslandBus.post(previewAlert())
            }
            SettingSlider("Höhe auf dem Bildschirm (von oben)", "${s.expandedTop} dp", s.expandedTop.toFloat(), 0f..500f) { v ->
                edit { it.copy(expandedOffsetY = v.roundToInt()) }
                IslandBus.post(previewAlert())
            }
            PillButton("HÖHE WIE KLEINE PILLE", filled = false, modifier = Modifier.fillMaxWidth()) {
                edit { it.copy(expandedOffsetY = -1) }
                IslandBus.post(previewAlert())
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Gilt für neue Meldungen, die aufgeklappte Aktivität und das Schnellzugriff-Panel. Ist „Größe“ höher als „Rahmen wächst bis“, wächst der Rahmen nicht weiter, nur Text und Symbole. Breiter als $widthCap dp (Bildschirmbreite) geht nicht. Die „Maximale Breite“ gilt hier nicht. Beim Verschieben siehst du eine Vorschau.",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        PillButton("ALLES ZURÜCKSETZEN", filled = false, modifier = Modifier.fillMaxWidth()) { edit { IslandSettings() } }
    }

    // ---------------------------------------------------------------- FUNKTION

    @Composable
    private fun FunctionTab(s: IslandSettings) {
        val ctx = this@MainActivity
        FoldCard("ANZEIGE", true) {
            ToggleRow("Ruhe-Pille anzeigen", s.idleVisible) { c -> edit { it.copy(idleVisible = c) } }
            ToggleRow("Musik, Timer & Co. dauerhaft anzeigen", s.showOngoing) { c -> edit { it.copy(showOngoing = c) } }
            ToggleRow("Auf dem Sperrbildschirm antippbar", s.lockTouch) { c -> edit { it.copy(lockTouch = c) } }
            ToggleRow("Bei Vollbild ausblenden (Video, Spiele)", s.hideFullscreen) { c -> edit { it.copy(hideFullscreen = c) } }
            ToggleRow("Im Querformat ausblenden (aus: Island bleibt an der Kamera-Seite)", s.hideLandscape) { c -> edit { it.copy(hideLandscape = c) } }
            SettingSlider("Neue Meldung sichtbar für", "${s.alertSeconds} s", s.alertSeconds.toFloat(), 2f..15f) { v -> edit { it.copy(alertSeconds = v.roundToInt()) } }
        }

        FoldCard("MELDUNGEN", false) {
            ToggleRow("Meldungen stapeln (Wischen entfernt die oberste Karte)", s.multiNotif) { c -> edit { it.copy(multiNotif = c) } }
            ToggleRow("Meldungen derselben App zu einer Karte zusammenfassen (statt stapeln)", s.groupNotif) { c -> edit { it.copy(groupNotif = c) } }
            ToggleRow("Nachrichten einer Person zu einer Karte zusammenfassen (mit Zähler)", s.groupBySender) { c -> edit { it.copy(groupBySender = c) } }
            ToggleRow("Bestätigungscodes erkennen (Tippen kopiert)", s.otpCodes) { c -> edit { it.copy(otpCodes = c) } }
            ToggleRow("Drehender Punktkreis um das Symbol", s.dotRing) { c -> edit { it.copy(dotRing = c) } }
            ToggleRow("Bilder und Sticker anzeigen (z. B. WhatsApp)", s.showPictures) { c -> edit { it.copy(showPictures = c) } }
            Text("Symbol in der kleinen Pille: Meldungen", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "APP-SYMBOL", 1 to "PROFIL-/GRUPPENBILD").forEach { (k, n) ->
                    Chip(n, s.pillIconNotif == k) { edit { it.copy(pillIconNotif = k) } }
                }
            }
            Text("Symbol in der kleinen Pille: Musik", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "APP-SYMBOL", 1 to "MUSIKNOTE", 2 to "COVER").forEach { (k, n) ->
                    Chip(n, s.pillIconMedia == k) { edit { it.copy(pillIconMedia = k) } }
                }
            }
            SettingSlider("Stapel: Kompaktheit", "${(s.stackCompact * 100).roundToInt()} %", s.stackCompact, 0f..1f) { v ->
                edit { it.copy(stackCompact = (v * 20f).roundToInt() / 20f) }
            }
            SettingSlider("Stapel: Deckkraft der Karten dahinter", "${(s.stackAlpha * 100).roundToInt()} %", s.stackAlpha, 0.15f..1f) { v ->
                edit { it.copy(stackAlpha = (v * 20f).roundToInt() / 20f) }
            }
            ToggleRow("Meldung nach unten ziehen: als gelesen markieren", s.swipeDownRead) { c -> edit { it.copy(swipeDownRead = c) } }
            ToggleRow("Kopierten Text kurz anzeigen (Zwischenablage)", s.clipboard) { c -> edit { it.copy(clipboard = c) } }
            PillButton("ZWISCHENABLAGE TESTEN", filled = false, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                QuickActions.onClipboard(this@MainActivity)
                refresh++
            }
            Text(
                "Kopiere einen Text und tippe hier. Die Pille zeigt ihn dann kurz. Klappt das, liegt es nur an der Benachrichtigung im Hintergrund.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp),
            )
            ToggleRow("System-Pop-ups anderer Apps ausblenden", s.suppressPopups) { c ->
                edit { it.copy(suppressPopups = c) }
                QuickActions.applyHeadsUp(ctx, c)
            }
            if (s.suppressPopups && !QuickActions.hasSecurePermission(ctx)) {
                Text(
                    "Freigabe fehlt. Einmalig am PC: adb shell pm grant dev.nothingisland android.permission.WRITE_SECURE_SETTINGS",
                    color = AppAccent,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            } else {
                Text(
                    "Schaltet die Schwebe-Benachrichtigungen des Systems aus, solange die Island läuft. Die Meldungen bleiben in der Statusleiste. Braucht die gleiche einmalige adb-Freigabe wie die Barrierefreiheit. Auf manchen Oberflächen (z. B. HyperOS) muss man „Schwebende Benachrichtigungen“ zusätzlich je App ausschalten.",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }

        FoldCard("ANIMATIONEN", false) {
            ToggleRow("Zahlen rollen (Timer, Stoppuhr, Anruf)", s.rollDigits) { c -> edit { it.copy(rollDigits = c) } }
            ToggleRow("Große Bubble wird klein: erst kleiner, dann breiter (Squash)", s.squashEntry) { c -> edit { it.copy(squashEntry = c) } }
            ToggleRow("Ladeanzeige animieren (Balken & Prozent)", s.chargeAnim) { c -> edit { it.copy(chargeAnim = c) } }
        }

        FoldCard("LEUCHTEN", false, s.glow) {
            ToggleRow("Leuchten um die Island", s.glow) { c -> edit { it.copy(glow = c) } }
            SettingSlider("Stärke", "${(s.glowStrength * 100).roundToInt()} %", s.glowStrength, 0.1f..1f) { v ->
                edit { it.copy(glowStrength = (v * 20f).roundToInt() / 20f) }
            }
            SettingSlider("Reichweite", "${s.glowSize} dp", s.glowSize.toFloat(), 6f..24f) { v ->
                edit { it.copy(glowSize = v.roundToInt()) }
            }
            ToggleRow("Neue Meldung (Farbe der App, blitzt auf)", s.glowNotif) { c -> edit { it.copy(glowNotif = c) } }
            ToggleRow("Musik (Farbe des Covers, atmet langsam)", s.glowMedia) { c -> edit { it.copy(glowMedia = c) } }
            ToggleRow("Anruf (grün, pulsiert beim Klingeln)", s.glowCall) { c -> edit { it.copy(glowCall = c) } }
            ToggleRow("Laden (grün, flammt beim Anstecken auf)", s.glowCharge) { c -> edit { it.copy(glowCharge = c) } }
            ToggleRow("Kamera oder Mikrofon in Benutzung", s.glowPrivacy) { c -> edit { it.copy(glowPrivacy = c) } }
            ToggleRow("Akku schwach oder kritisch (rot)", s.glowBattery) { c -> edit { it.copy(glowBattery = c) } }
            Text(
                "Im Energiesparmodus ist das Leuchten aus.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
            )
        }

        FoldCard("MUSIK", false) {
            ToggleRow("Equalizer-Balken bei laufender Musik", s.equalizer) { c -> edit { it.copy(equalizer = c) } }
            Text("Leuchten unten in der großen Musik-Bubble", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "COVER-FARBE", 1 to "AKZENTFARBE", 2 to "AUS").forEach { (k, n) ->
                    Chip(n, s.mediaGlow == k) { edit { it.copy(mediaGlow = k) } }
                }
            }
            ToggleRow("Leuchten reagiert auf die Musik (braucht Mikrofon-Berechtigung, geht nicht auf jedem Gerät)", s.mediaGlowSync) { c ->
                if (c && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) micPermission.launch(Manifest.permission.RECORD_AUDIO)
                edit { it.copy(mediaGlowSync = c) }
            }
            ToggleRow("Podcast: Vor-/Zurückspulen-Tasten", s.mediaSeek) { c -> edit { it.copy(mediaSeek = c) } }
            ToggleRow("Wischen links/rechts: Song zurück/vor", s.swipeSkip) { c -> edit { it.copy(swipeSkip = c) } }
            Text("Pausierte Musik ausblenden nach", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "NIE", 1 to "1 MIN", 2 to "2 MIN", 5 to "5 MIN", 10 to "10 MIN", 30 to "30 MIN").forEach { (k, n) ->
                    Chip(n, s.musicHideMin == k) { edit { it.copy(musicHideMin = k) } }
                }
            }
        }

        FoldCard("TRAINING (STRAVA, POLAR, WAHOO, KOMOOT)", false) {
            Text(
                "Während einer Aufzeichnung zeigt die kleine Pille links die Zeit und rechts diesen Wert. Er wird aus der Benachrichtigung der App gelesen, die Anzeige hängt also davon ab, was die App dort mitteilt. Fehlt der Wert, zeigt die Pille den ersten vorhandenen.",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "bpm" to "PULS", "dist" to "DISTANZ", "pace" to "TEMPO", "speed" to "GESCHW.",
                    "power" to "LEISTUNG", "cad" to "KADENZ", "kcal" to "KALORIEN",
                ).forEach { (k, n) -> Chip(n, s.workoutMetric == k) { edit { it.copy(workoutMetric = k) } } }
            }
            PillButton("TRAINING TESTEN", filled = false, modifier = Modifier.fillMaxWidth()) {
                IslandBus.upsertOngoing(demoWorkout())
            }
            Spacer(Modifier.height(8.dp))
        }

        FoldCard("NACH UNTEN ZIEHEN", false, s.swipeUpAction.isNotEmpty() || s.swipeDownPause) {
            SwipeUpSettings(s)
        }

        FoldCard("DOPPELT TIPPEN", false, s.doubleTapAction.isNotEmpty()) {
            DoubleTapSettings(s)
        }

        FoldCard("APP STUMMSCHALTEN", false, s.muteOnSwipeUp) {
            ToggleRow("Meldung nach oben wischen schaltet die App stumm", s.muteOnSwipeUp) { c -> edit { it.copy(muteOnSwipeUp = c) } }
            Text("Dauer", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 15, 30, 60).forEach { m ->
                    Chip(if (m == 60) "1 STD" else "$m MIN", s.muteMinutes == m) { edit { it.copy(muteMinutes = m) } }
                }
            }
            Text(
                "Die App erscheint so lange nicht in der Island. Die Android-Benachrichtigung bleibt wie sie ist, Anrufe und laufende Aktivitäten (Musik, Timer) sind nicht betroffen.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp),
            )
            PillButton("ALLE STUMMSCHALTUNGEN AUFHEBEN", filled = false, modifier = Modifier.fillMaxWidth()) { IslandBus.clearMutes() }
            Spacer(Modifier.height(8.dp))
        }

        FoldCard("STATUS-ANZEIGEN", false, s.statusPills) {
            ToggleRow("Status in der Pille anzeigen", s.statusPills) { c -> edit { it.copy(statusPills = c) } }
            Text(
                "Die Pille zeigt es, solange es aktiv ist. Wähle, was angezeigt wird:",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            STATUS_TYPES.forEach { (key, name) ->
                Box(Modifier.padding(start = 12.dp)) {
                    ToggleRow(name, key !in s.statusOff.split(',')) { c ->
                        edit {
                            val off = it.statusOff.split(',').filter { k -> k.isNotBlank() && k != key }.toMutableList()
                            if (!c) off.add(key)
                            it.copy(statusOff = off.joinToString(","))
                        }
                    }
                }
            }
            if (s.statusEnabled("calendar") &&
                ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                Text(
                    "Kalender-Zugriff erlauben (nötig für „Nächster Termin“)",
                    color = AppAccent,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { calPermission.launch(Manifest.permission.READ_CALENDAR) }
                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                )
            }
        }


        FoldCard("SCHNELLZUGRIFF", false, s.quickPanel) {
            ToggleRow("Schnellzugriff-Panel aktivieren", s.quickPanel) { c ->
                edit { it.copy(quickPanel = c) }
                if (!c) IslandBus.setQuick(false)
            }
            Text(
                "Öffnet sich durch Tippen auf die Ruhe-Pille oder langes Drücken auf die kleine Pille. Bis zu 12 Kacheln, vier pro Reihe.",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            TileEditor(s)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("PANEL ÖFFNEN", filled = true, modifier = Modifier.weight(1f)) { IslandBus.setQuick(true) }
                PillButton("STANDARD", filled = false, modifier = Modifier.weight(1f)) {
                    edit { it.copy(quickTiles = IslandSettings().quickTiles) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        ConnectionsCard(s)
    }

    @Composable
    private fun ConnectionsCard(s: IslandSettings) {
        FoldCard("VERBINDUNGEN", false) {
            FoldCard("SMART HOME (HOME ASSISTANT)", false) { HomeAssistantSettings() }

            FoldCard("3D-DRUCKER", false) { PrinterSettings(s) }

            FoldCard("SONGERKENNUNG", false) {
                val micOk = refresh >= 0 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                Text(
                    "Hört ca. 8 Sekunden über das Mikrofon zu und zeigt das Ergebnis in der Bubble. Die Aufnahme wird an audd.io gesendet. " +
                        "Dafür brauchst du einen eigenen Zugangsschlüssel (Token) von audd.io. Ohne Token wird Shazam bzw. Google geöffnet.",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, CardBorder, RoundedCornerShape(50))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    if (s.auddToken.isEmpty()) Text("AudD-Token", color = Muted, fontSize = 14.sp)
                    BasicTextField(
                        value = s.auddToken,
                        onValueChange = { v -> edit { it.copy(auddToken = v.trim()) } },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(AppAccent),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                PillButton(if (micOk) "MIKROFON ERLAUBT" else "MIKROFON ERLAUBEN", filled = !micOk, modifier = Modifier.fillMaxWidth()) {
                    if (!micOk) micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    /** Funktion für Nach unten ziehen auf der kleinen Pille (Ruhe-Pille und laufende Aktivität). */
    @Composable
    private fun SwipeUpSettings(s: IslandSettings) {
        val cur = s.swipeUpAction
        val curName = when {
            cur.isEmpty() -> "Aus"
            cur == "panel" -> "Schnellzugriff-Panel öffnen"
            else -> QuickActions.tile(cur)?.name ?: cur
        }
        Text(
            "Ziehe die kleine Pille nach unten, um eine Funktion auszulösen (Taschenlampe, Taschenrechner, eine App, ein Smart-Home-Gerät …).",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp),
        )
        Text("Aktuell: $curName", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
        ToggleRow("Bei Musik pausiert/startet Nach-unten-Ziehen die Wiedergabe (statt der Funktion unten)", s.swipeDownPause) { c -> edit { it.copy(swipeDownPause = c) } }
        Text(
            "Öffnet sich beim Ziehen an der Pille stattdessen die Schnelleinstellungen von Android (z. B. Nothing Phone 3 mit Android 16), schalte die Zieh-Zone ein: Ein Wisch nach unten, der knapp unter der Pille beginnt, zählt dann wie Ziehen an der Pille. Tippen, Halten und Wischen zur Seite oder nach oben im Streifen folgen live der App darunter (das braucht den Barrierefreiheits-Dienst; nach dem Update ihn einmal aus- und wieder einschalten). Nur Wischen nach unten gehört der Island.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
        )
        val zlog by IslandBus.zoneLog.collectAsState()
        if (s.pullZone > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("DIAGNOSE (letzte Wische in der Zone)", color = Muted, fontSize = 11.sp, fontFamily = Mono)
                Text("LEEREN", color = AppAccent, fontSize = 11.sp, fontFamily = Mono, modifier = Modifier.clickable { IslandBus.clearZlog() }.padding(6.dp))
            }
            Text(
                if (zlog.isEmpty()) "Noch nichts aufgezeichnet." else zlog.joinToString("\n"),
                color = Muted, fontSize = 10.sp, fontFamily = Mono, modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        SettingSlider("Zieh-Zone unter der Pille", if (s.pullZone == 0) "AUS" else "${s.pullZone} dp", s.pullZone.toFloat(), 0f..60f) { v -> edit { it.copy(pullZone = (v / 2f).roundToInt() * 2) } }
        fun set(k: String) = edit { it.copy(swipeUpAction = k) }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("AUS", cur.isEmpty()) { set("") }
            Chip("PANEL", cur == "panel") { set("panel") }
        }
        AppTilePicker(emptyList()) { set(it) }
        HaDevicePicker(emptyList()) { set(it) }
        Spacer(Modifier.height(6.dp))
        Text("Funktion wählen", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        QuickActions.tiles.forEach { t ->
            Text(
                (if (cur == t.key) "●  " else "+  ") + t.name,
                color = if (cur == t.key) Color.White else AppAccent,
                fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().clickable { set(t.key) }.padding(vertical = 8.dp),
            )
        }
    }

    /** Funktion für Doppeltippen auf die kleine Pille. */
    @Composable
    private fun DoubleTapSettings(s: IslandSettings) {
        val cur = s.doubleTapAction
        val curName = when {
            cur.isEmpty() -> "Aus"
            cur == "panel" -> "Schnellzugriff-Panel öffnen"
            else -> QuickActions.tile(cur)?.name ?: cur
        }
        Text(
            "Zweimal schnell auf die kleine Pille tippen löst eine Funktion aus. Einfaches Tippen wartet dann einen kurzen Moment, ob ein zweites folgt (nur auf der kleinen Pille).",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp),
        )
        Text("Aktuell: $curName", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
        SettingSlider("Tempo: Zeit für das zweite Tippen (kleiner = schneller tippen)", "${s.doubleTapMs} ms", s.doubleTapMs.toFloat().coerceIn(60f, 600f), 60f..600f) { v -> edit { it.copy(doubleTapMs = (v / 10f).roundToInt() * 10) } }
        fun set(k: String) = edit { it.copy(doubleTapAction = k) }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("AUS", cur.isEmpty()) { set("") }
            Chip("PANEL", cur == "panel") { set("panel") }
        }
        AppTilePicker(emptyList()) { set(it) }
        HaDevicePicker(emptyList()) { set(it) }
        Spacer(Modifier.height(6.dp))
        Text("Funktion wählen", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        QuickActions.tiles.forEach { t ->
            Text(
                (if (cur == t.key) "●  " else "+  ") + t.name,
                color = if (cur == t.key) Color.White else AppAccent,
                fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().clickable { set(t.key) }.padding(vertical = 8.dp),
            )
        }
    }

    @Composable
    private fun TileEditor(s: IslandSettings) {
        val sel = s.quickTiles.split(',').filter { QuickActions.tile(it) != null }
        fun set(list: List<String>) = edit { it.copy(quickTiles = list.joinToString(",")) }
        QuickBoard(sel) { set(it) }
        if (sel.size < 24) AppTilePicker(sel) { set(sel + it) }
        if (sel.size < 24) HaDevicePicker(sel) { set(sel + it) }
    }

    /** Schnellmenü der Island als Vorschau: Funktionen hineinziehen, Kacheln halten und verschieben. */
    @Composable
    private fun QuickBoard(sel: List<String>, onChange: (List<String>) -> Unit) {
        val d = LocalDensity.current.density
        val haptic = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()
        val bgC = ButtonBg.toArgb()
        val redC = NothingRed.toArgb()
        val fgC = Fg.toArgb()
        val grayC = TextGray.toArgb()
        val maxN = 24
        val palKeys = remember(sel) { QuickActions.tiles.map { it.key }.filter { it !in sel } }
        val icoCache = remember { HashMap<String, Pair<android.graphics.Bitmap, Boolean>>() }
        fun iconFor(k: String): Pair<android.graphics.Bitmap, Boolean> = icoCache.getOrPut(k) {
            val app = if (k.startsWith("app:")) QuickActions.appIcon(k.removePrefix("app:")) else null
            if (app != null) app.asAndroidBitmap() to false
            else QuickActions.icon(QuickActions.tile(k)?.icon ?: "grid").asAndroidBitmap() to true
        }
        fun nameOf(k: String) = QuickActions.tile(k)?.name ?: k
        var selected by remember { mutableIntStateOf(-1) }
        var palSel by remember { mutableIntStateOf(-1) }
        var pressPal by remember { mutableIntStateOf(-1) }
        var dragKey by remember { mutableStateOf<String?>(null) }
        var dragFrom by remember { mutableIntStateOf(-1) }
        var dragPos by remember { mutableStateOf(Offset.Zero) }
        var insIdx by remember { mutableIntStateOf(-1) }
        val popA = remember { Anim() }
        var popId by remember { mutableStateOf<String?>(null) }
        val liftA = remember { Anim() }
        val flyA = remember { Anim() }
        val moveA = remember { Anim() }
        val partA = remember { Anim() }
        val flyDur = remember { floatArrayOf(260f) }
        val flyMode = remember { intArrayOf(0) }
        val sigHold = remember { arrayOf("") }
        var epoch by remember { mutableIntStateOf(0) }
        var tick by remember { mutableStateOf(0L) }
        var parts by remember { mutableStateOf<List<FloatArray>>(emptyList()) }
        var partAt by remember { mutableStateOf(Offset.Zero) }
        var dragOrigin by remember { mutableStateOf(Offset.Zero) }
        var flyKey by remember { mutableStateOf<String?>(null) }
        var flyFrom by remember { mutableStateOf(Offset.Zero) }
        var flyTo by remember { mutableStateOf<Offset?>(null) }
        val lastR = remember { HashMap<String, android.graphics.RectF>() }
        val prevR = remember { HashMap<String, android.graphics.RectF>() }
        val selIdx = if (selected in sel.indices) selected else -1
        val pFill = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
        val pLine = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE } }
        val pIcon = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG) }
        val pText = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = android.graphics.Typeface.MONOSPACE } }
        val rf = remember { android.graphics.RectF() }

        Column(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wPx = constraints.maxWidth.toFloat()
                val rest = if (dragFrom in sel.indices) sel.filterIndexed { i, _ -> i != dragFrom } else sel
                val canInsert = dragKey != null && insIdx >= 0 && (dragFrom >= 0 || sel.size < maxN)
                val display: List<String?> = if (canInsert) rest.toMutableList<String?>().also { it.add(insIdx.coerceIn(0, rest.size), null) } else rest
                val phHal = dragKey?.startsWith("hal:") == true
                val lay = quickLayout(display, wPx, d, phHal)
                val boardH = maxOf(lay.total, quickLayout(sel.map<String, String?> { it } + listOf<String?>(null), wPx, d, phHal).total)
                val cell = 50f * d
                val cg = 8f * d
                val cols = ((wPx + cg) / (cell + cg)).toInt().coerceAtLeast(3)
                val rows = ((palKeys.size + cols - 1) / cols).coerceAtLeast(1)
                val palTop = boardH + 54f * d
                val totalH = palTop + rows * (cell + cg)
                val padL = (wPx - (cols * (cell + cg) - cg)) / 2f

                fun palHit(p: Offset): Int {
                    if (p.y < palTop || p.x < padL) return -1
                    val col = ((p.x - padL) / (cell + cg)).toInt()
                    val row = ((p.y - palTop) / (cell + cg)).toInt()
                    if (col !in 0 until cols) return -1
                    val idx = row * cols + col
                    return if (idx in palKeys.indices) idx else -1
                }
                fun tileHit(p: Offset, list: List<String>): Int {
                    val l = quickLayout(list, wPx, d)
                    return l.rects.indexOfFirst { it.contains(p.x, p.y) }
                }
                fun insertAt(p: Offset, restList: List<String>): Int {
                    if (p.y > boardH + 6f * d || p.y < 0f) return -1
                    if (restList.isEmpty()) return 0
                    val l = quickLayout(restList, wPx, d)
                    var best = 0
                    var bd = Float.MAX_VALUE
                    l.rects.forEachIndexed { i, r ->
                        val dd = hypot(p.x - r.centerX(), p.y - r.centerY())
                        if (dd < bd) { bd = dd; best = i }
                    }
                    val r = l.rects[best]
                    return if (p.y > r.bottom || (p.x > r.centerX() && p.y >= r.top)) best + 1 else best
                }
                fun resetDrag() { dragKey = null; dragFrom = -1; insIdx = -1 }

                val sig = display.joinToString("|") { it ?: "∅" }
                if (sigHold[0] != sig) {
                    prevR.clear()
                    lastR.forEach { (k, v) -> prevR[k] = android.graphics.RectF(v) }
                    sigHold[0] = sig; moveA.go()
                }
                LaunchedEffect(sig) { runTicker { tick = it } }
                LaunchedEffect(epoch) { runTicker { tick = it } }
                LaunchedEffect(insIdx) {
                    if (insIdx >= 0 && dragKey != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }

                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height((totalH / d).dp)
                        .pointerInput(sel, wPx) {
                            detectTapGestures(onPress = { off ->
                                pressPal = if (off.y > boardH + 6f * d) palHit(off) else -1
                                tryAwaitRelease()
                                pressPal = -1
                            }) { off ->
                                if (off.y <= boardH + 6f * d) {
                                    val i = tileHit(off, sel)
                                    selected = if (i == selIdx) -1 else i
                                    palSel = -1
                                } else {
                                    val pp = palHit(off)
                                    palSel = if (pp == palSel) -1 else pp
                                    selected = -1
                                }
                            }
                        }
                        .pointerInput(sel, wPx) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { off ->
                                    if (off.y <= boardH + 6f * d) {
                                        val i = tileHit(off, sel)
                                        if (i >= 0) { dragKey = sel[i]; dragFrom = i }
                                    } else {
                                        val pp = palHit(off)
                                        if (pp >= 0) { dragKey = palKeys[pp]; dragFrom = -1; dragOrigin = Offset(padL + (pp % cols) * (cell + cg) + cell / 2f, palTop + (pp / cols) * (cell + cg) + cell / 2f) }
                                    }
                                    if (dragKey != null) {
                                        selected = -1; palSel = -1
                                        dragPos = off
                                        val restList = if (dragFrom >= 0) sel.filterIndexed { i, _ -> i != dragFrom } else sel
                                        insIdx = insertAt(off, restList)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        liftA.go(); epoch++
                                    }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    if (dragKey != null) {
                                        dragPos += amount
                                        val restList = if (dragFrom >= 0) sel.filterIndexed { i, _ -> i != dragFrom } else sel
                                        insIdx = insertAt(dragPos, restList)
                                    }
                                },
                                onDragEnd = {
                                    val key = dragKey
                                    if (key != null) {
                                        val restList = if (dragFrom >= 0) sel.filterIndexed { i, _ -> i != dragFrom } else sel
                                        val gp = Offset(dragPos.x, dragPos.y - 40f * d)
                                        if (insIdx >= 0 && (dragFrom >= 0 || sel.size < maxN)) {
                                            val l = restList.toMutableList()
                                            val at = insIdx.coerceIn(0, l.size)
                                            l.add(at, key)
                                            popId = "$key#${l.take(at).count { it == key }}"
                                            val tr = quickLayout(l, wPx, d).rects[at]
                                            flyKey = key; flyFrom = gp; flyTo = Offset(tr.centerX(), tr.centerY())
                                            flyMode[0] = 0; flyDur[0] = 260f; flyA.go(); popA.go(); epoch++
                                            onChange(l)
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else if (dragFrom >= 0) {
                                            flyKey = key; flyFrom = gp; flyTo = null
                                            flyMode[0] = 1; flyDur[0] = 170f; flyA.go()
                                            parts = makeParticles(); partAt = gp; partA.go(); epoch++
                                            onChange(restList)
                                            selected = -1
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else {
                                            flyKey = key; flyFrom = gp; flyTo = dragOrigin
                                            flyMode[0] = 2; flyDur[0] = 340f; flyA.go(); epoch++
                                        }
                                    }
                                    resetDrag()
                                },
                                onDragCancel = { resetDrag() },
                            )
                        },
                ) {
                    drawIntoCanvas { cv ->
                        if (tick < 0L) return@drawIntoCanvas
                        val c = cv.nativeCanvas
                        // Seiten wie im echten Schnellmenü
                        lay.cards.forEachIndexed { pi, card ->
                            pFill.style = android.graphics.Paint.Style.FILL
                            pFill.color = android.graphics.Color.rgb(6, 6, 6)
                            c.drawRoundRect(card, 22f * d, 22f * d, pFill)
                            pLine.strokeWidth = 1f * d
                            pLine.color = android.graphics.Color.rgb(42, 42, 42)
                            c.drawRoundRect(card, 22f * d, 22f * d, pLine)
                            pText.textAlign = android.graphics.Paint.Align.LEFT
                            pText.textSize = 9f * d
                            pText.color = android.graphics.Color.argb(150, 255, 255, 255)
                            c.drawText(if (lay.cards.size > 1) "SEITE ${pi + 1}" else "SCHNELLMENÜ", 14f * d, card.top + 15f * d, pText)
                        }
                        if (sel.isEmpty() && dragKey == null) {
                            pText.textAlign = android.graphics.Paint.Align.CENTER
                            pText.textSize = 11f * d
                            pText.color = android.graphics.Color.argb(140, 255, 255, 255)
                            c.drawText("Funktionen von unten hierher ziehen", wPx / 2f, lay.cards[0].top + 20f * d + 30f * d, pText)
                        }
                        val counts = HashMap<String, Int>()
                        val newLast = HashMap<String, android.graphics.RectF>()
                        display.forEachIndexed { j, key ->
                            val base = key ?: "∅"
                            val occ = counts.getOrDefault(base, 0)
                            counts[base] = occ + 1
                            val id = "$base#$occ"
                            val cur = lay.rects[j]
                            val pr = prevR[id] ?: cur
                            val f = springEase(moveA.t(520f))
                            rf.set(pr.left + (cur.left - pr.left) * f, pr.top + (cur.top - pr.top) * f, pr.right + (cur.right - pr.right) * f, pr.bottom + (cur.bottom - pr.bottom) * f)
                            newLast[id] = android.graphics.RectF(rf)
                            val popS = if (id == popId) 0.35f + 0.65f * springEase(popA.t(460f)) else 1f
                            c.save()
                            if (popS != 1f) c.scale(popS, popS, rf.centerX(), rf.centerY())
                            if (key == null) {
                                pLine.strokeWidth = 1.6f * d
                                pLine.color = android.graphics.Color.argb(170, 255, 255, 255)
                                pLine.pathEffect = android.graphics.DashPathEffect(floatArrayOf(7f * d, 5f * d), 0f)
                                c.drawRoundRect(rf, 14f * d, 14f * d, pLine)
                                pLine.pathEffect = null
                            } else {
                                val isSel = dragKey == null && j == selIdx
                                pFill.color = if (isSel) fgC else bgC
                                c.drawRoundRect(rf, 14f * d, 14f * d, pFill)
                                if (key.startsWith("hal:")) {
                                    // Regler: Spur mit gefülltem Anteil, Symbol links, Name daneben
                                    pFill.color = if (isSel) android.graphics.Color.argb(70, 0, 0, 0) else fgC
                                    c.drawRoundRect(android.graphics.RectF(rf.left, rf.top, rf.left + rf.width() * 0.58f, rf.bottom), 14f * d, 14f * d, pFill)
                                    val (hb, ht) = iconFor(key)
                                    val hz = 22f * d
                                    val hx = rf.left + 24f * d
                                    pIcon.colorFilter = if (ht) android.graphics.PorterDuffColorFilter(android.graphics.Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN) else null
                                    c.drawBitmap(hb, null, android.graphics.RectF(hx - hz / 2, rf.centerY() - hz / 2, hx + hz / 2, rf.centerY() + hz / 2), pIcon)
                                    pText.textAlign = android.graphics.Paint.Align.LEFT
                                    pText.textSize = 10f * d
                                    pText.color = android.graphics.Color.BLACK
                                    var hn = nameOf(key)
                                    while (hn.length > 2 && pText.measureText(hn) > rf.width() * 0.58f - 48f * d) hn = hn.dropLast(2) + "…"
                                    c.drawText(hn, hx + 18f * d, rf.centerY() + 4f * d, pText)
                                    c.restore()
                                    return@forEachIndexed
                                }
                                val (bmp, tint) = iconFor(key)
                                val z = (if (tint) 20f else 26f) * d
                                val cxm = rf.centerX()
                                val cym = rf.centerY() - 5f * d
                                pIcon.colorFilter = if (tint) android.graphics.PorterDuffColorFilter(if (isSel) android.graphics.Color.BLACK else fgC, android.graphics.PorterDuff.Mode.SRC_IN) else null
                                c.drawBitmap(bmp, null, android.graphics.RectF(cxm - z / 2, cym - z / 2, cxm + z / 2, cym + z / 2), pIcon)
                                pText.textAlign = android.graphics.Paint.Align.CENTER
                                pText.textSize = 8f * d
                                pText.color = if (isSel) android.graphics.Color.BLACK else grayC
                                var nm = nameOf(key)
                                while (nm.length > 2 && pText.measureText(nm) > rf.width() - 8f * d) nm = nm.dropLast(2) + "…"
                                c.drawText(nm, rf.centerX(), rf.bottom - 7f * d, pText)
                            }
                            c.restore()
                        }
                        lastR.clear(); lastR.putAll(newLast)
                        // Kopfzeile
                        val dk = dragKey
                        val head = when {
                            dk != null && dragFrom >= 0 && insIdx < 0 -> "LOSLASSEN ENTFERNT DIE KACHEL"
                            dk != null && dragFrom < 0 && sel.size >= maxN -> "DAS MENÜ IST VOLL"
                            dk != null -> nameOf(dk).uppercase()
                            selIdx >= 0 -> nameOf(sel[selIdx]).uppercase()
                            sel.isEmpty() -> "NOCH LEER"
                            else -> "KACHELN HALTEN UND ZIEHEN  ·  ${sel.size}/$maxN"
                        }
                        pText.textAlign = android.graphics.Paint.Align.LEFT
                        pText.textSize = 11f * d
                        pText.color = if (dk != null && dragFrom >= 0 && insIdx < 0) android.graphics.Color.rgb(255, 110, 110) else android.graphics.Color.argb(230, 255, 255, 255)
                        c.drawText(head, 4f * d, boardH + 24f * d, pText)
                        // Palette
                        pText.textSize = 10f * d
                        pText.color = android.graphics.Color.argb(150, 255, 255, 255)
                        c.drawText(if (palKeys.isEmpty()) "ALLE FUNKTIONEN SIND IM MENÜ" else "FUNKTIONEN  ·  AUF DAS MENÜ ZIEHEN", padL, boardH + 44f * d, pText)
                        palKeys.forEachIndexed { i, k ->
                            val col = i % cols
                            val row = i / cols
                            val l = padL + col * (cell + cg)
                            val tp = palTop + row * (cell + cg)
                            val isPal = i == palSel
                            pFill.color = if (isPal) fgC else bgC
                            c.drawRoundRect(android.graphics.RectF(l, tp, l + cell, tp + cell), 14f * d, 14f * d, pFill)
                            val (bmp, tint) = iconFor(k)
                            val z = (if (tint) 24f else 30f) * d
                            pIcon.colorFilter = if (tint) android.graphics.PorterDuffColorFilter(if (isPal) android.graphics.Color.BLACK else fgC, android.graphics.PorterDuff.Mode.SRC_IN) else null
                            c.drawBitmap(bmp, null, android.graphics.RectF(l + (cell - z) / 2, tp + (cell - z) / 2, l + (cell + z) / 2, tp + (cell + z) / 2), pIcon)
                        }
                        // Name der gedrückten oder gewählten Funktion
                        val hp = if (dk != null) -1 else if (pressPal >= 0) pressPal else palSel
                        if (hp in palKeys.indices) {
                            val nm = nameOf(palKeys[hp]).uppercase()
                            pText.textSize = 11f * d
                            pText.textAlign = android.graphics.Paint.Align.CENTER
                            val tw = pText.measureText(nm) + 24f * d
                            val mx = padL + (hp % cols) * (cell + cg) + cell / 2f
                            val tl = (mx - tw / 2f).coerceIn(4f * d, wPx - tw - 4f * d)
                            val tt = palTop + (hp / cols) * (cell + cg) - 32f * d
                            pFill.color = android.graphics.Color.WHITE
                            c.drawRoundRect(android.graphics.RectF(tl, tt, tl + tw, tt + 25f * d), 12.5f * d, 12.5f * d, pFill)
                            pText.color = android.graphics.Color.BLACK
                            c.drawText(nm, tl + tw / 2f, tt + 17f * d, pText)
                        }
                        // Gezogene Kachel
                        fun ghost(gk: String, gx: Float, gy: Float, scl: Float, al: Float) {
                            pFill.style = android.graphics.Paint.Style.FILL
                            if (gk.startsWith("hal:")) {
                                val gw = (wPx - 20f * d) * scl
                                val gh = 42f * d * scl
                                pFill.color = android.graphics.Color.argb((70 * al).toInt(), 0, 0, 0)
                                c.drawRoundRect(android.graphics.RectF(gx - gw / 2, gy - gh / 2 + 5f * d, gx + gw / 2, gy + gh / 2 + 5f * d), 14f * d * scl, 14f * d * scl, pFill)
                                pFill.color = androidx.core.graphics.ColorUtils.setAlphaComponent(bgC, (255 * al).toInt().coerceIn(0, 255))
                                c.drawRoundRect(android.graphics.RectF(gx - gw / 2, gy - gh / 2, gx + gw / 2, gy + gh / 2), 14f * d * scl, 14f * d * scl, pFill)
                                pFill.color = androidx.core.graphics.ColorUtils.setAlphaComponent(fgC, (255 * al).toInt().coerceIn(0, 255))
                                c.drawRoundRect(android.graphics.RectF(gx - gw / 2, gy - gh / 2, gx - gw / 2 + gw * 0.58f, gy + gh / 2), 14f * d * scl, 14f * d * scl, pFill)
                                val (hb, ht) = iconFor(gk)
                                val hz = 22f * d * scl
                                val hx = gx - gw / 2 + 24f * d * scl
                                pIcon.colorFilter = if (ht) android.graphics.PorterDuffColorFilter(android.graphics.Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN) else null
                                pIcon.alpha = (255 * al).toInt().coerceIn(0, 255)
                                c.drawBitmap(hb, null, android.graphics.RectF(hx - hz / 2, gy - hz / 2, hx + hz / 2, gy + hz / 2), pIcon)
                                pIcon.alpha = 255
                                return
                            }
                            pFill.color = android.graphics.Color.argb((70 * al).toInt(), 0, 0, 0)
                            c.drawCircle(gx, gy + 5f * d * scl, 31f * d * scl, pFill)
                            pFill.color = androidx.core.graphics.ColorUtils.setAlphaComponent(fgC, (255 * al).toInt().coerceIn(0, 255))
                            c.drawCircle(gx, gy, 28f * d * scl, pFill)
                            val (bmp, tint) = iconFor(gk)
                            val z = 28f * d * scl
                            pIcon.colorFilter = if (tint) android.graphics.PorterDuffColorFilter(android.graphics.Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN) else null
                            pIcon.alpha = (255 * al).toInt().coerceIn(0, 255)
                            c.drawBitmap(bmp, null, android.graphics.RectF(gx - z / 2, gy - z / 2, gx + z / 2, gy + z / 2), pIcon)
                            pIcon.alpha = 255
                        }
                        if (dk != null) ghost(dk, dragPos.x, dragPos.y - 40f * d, 0.7f + 0.3f * springEase(liftA.t(320f)), 1f)
                        val fk = flyKey
                        val ft = flyA.t(flyDur[0])
                        if (fk != null && ft < 1f) {
                            val f = easeOut(ft)
                            val to = flyTo
                            when {
                                flyMode[0] == 0 && to != null -> ghost(fk, flyFrom.x + (to.x - flyFrom.x) * f, flyFrom.y + (to.y - flyFrom.y) * f, 1f - 0.45f * f, 1f - f * f)
                                flyMode[0] == 2 && to != null -> ghost(fk, flyFrom.x + (to.x - flyFrom.x) * f, flyFrom.y + (to.y - flyFrom.y) * f, 1f - 0.3f * f, 1f - f * f * f)
                                else -> ghost(fk, flyFrom.x, flyFrom.y, 1f - f, 1f - f)
                            }
                        }
                        drawParticles(c, pFill, parts, partAt.x, partAt.y, partA.t(520f), d, fgC)
                    }
                }
            }
            val selKey = sel.getOrNull(selIdx)
            if (selKey != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(nameOf(selKey), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    MiniButton("✕  ENTFERNEN", true) { onChange(sel.filterIndexed { j, _ -> j != selIdx }); selected = -1 }
                }
            }
            if (palSel in palKeys.indices) {
                val pk = palKeys[palSel]
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(nameOf(pk), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    MiniButton("＋  HINZUFÜGEN", sel.size < maxN) { onChange(sel + pk); palSel = -1 }
                }
            }
        }
    }

    @Composable
    private fun PrinterField(value: String, hint: String, secret: Boolean = false, onChange: (String) -> Unit) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(50))
                .border(1.dp, CardBorder, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            if (value.isEmpty()) Text(hint, color = Muted, fontSize = 14.sp)
            BasicTextField(
                value = value,
                onValueChange = { onChange(it.trim()) },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(AppAccent),
                visualTransformation = if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    /** Eigenes Foto des Druckers wählen, entfernen und den Hintergrund transparent machen. */
    @Composable
    private fun PrinterPhotoRow(id: String, cut: Int, onCut: (Int) -> Unit) {
        val ver by PrinterPhotos.version.collectAsState()
        val has = ver >= 0 && PrinterPhotos.has(this, id)
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(if (has) "FOTO ÄNDERN" else "FOTO WÄHLEN", filled = false, modifier = Modifier.weight(1f)) {
                photoFor = id
                photoPick.launch("image/*")
            }
            if (has) PillButton("ENTFERNEN", filled = false, modifier = Modifier.weight(1f)) {
                PrinterPhotos.remove(this@MainActivity, id)
            }
        }
        if (has) SettingSlider(
            "Hintergrund entfernen", if (cut == 0) "AUS" else "$cut",
            cut.toFloat(), 0f..100f,
        ) { v -> onCut(v.roundToInt()) }
    }

    @Composable
    private fun PrinterSettings(s: IslandSettings) {
        val info by PrinterMonitor.info.collectAsState()
        Text(
            "Zeigt den Druckstatus in der Pille: Fortschritt, Restzeit, Temperaturen. Der Drucker muss im selben WLAN sein.",
            color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp),
        )
        Text("BAMBU LAB (LAN-MODUS)", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
        PrinterField(s.bambuIp, "IP-Adresse des Druckers") { v -> edit { it.copy(bambuIp = v) } }
        PrinterField(s.bambuSerial, "Seriennummer") { v -> edit { it.copy(bambuSerial = v) } }
        PrinterField(s.bambuCode, "Zugangscode (Access Code)", true) { v -> edit { it.copy(bambuCode = v) } }
        info["bambu"]?.takeIf { it.isNotEmpty() }?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        PrinterPhotoRow("bambu", s.bambuCut) { v -> edit { it.copy(bambuCut = v) } }
        Text("CREALITY (K1 / K2 / HI)", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
        PrinterField(s.crealityIp, "IP-Adresse des Druckers") { v -> edit { it.copy(crealityIp = v) } }
        info["creality"]?.takeIf { it.isNotEmpty() }?.let { Text(it, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        PrinterPhotoRow("creality", s.crealityCut) { v -> edit { it.copy(crealityCut = v) } }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("TEST STARTEN", filled = true, modifier = Modifier.weight(1f)) { PrinterMonitor.demo(this@MainActivity) }
            PillButton("TEST BEENDEN", filled = false, modifier = Modifier.weight(1f)) { PrinterMonitor.stopDemo() }
        }
        Text(
            "Spielt einen kurzen Testdruck ab (Bett und Düse heizen, Druck läuft, fertig). So siehst du Foto und Anzeige, ohne zu drucken.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
        )
    }

    /** Verbindung zu Home Assistant: Adresse, Langzeit-Zugriffstoken, Test. */
    @Composable
    private fun HomeAssistantSettings() {
        var url by remember { mutableStateOf(HomeAssistant.url) }
        var token by remember { mutableStateOf(HomeAssistant.token) }
        var status by remember { mutableStateOf<String?>(null) }
        Text(
            "Zeigt Lampen, Schalter, Szenen u. a. als Kacheln im Schnellzugriff. Tippe auf SERVER SUCHEN (oder trage die Adresse ein, z. B. http://homeassistant.local:8123) und dann auf ANMELDEN. Die Zugangsdaten bleiben nur auf diesem Handy.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp),
        )
        @Composable
        fun field(value: String, hint: String, secret: Boolean, onChange: (String) -> Unit) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, CardBorder, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                if (value.isEmpty()) Text(hint, color = Muted, fontSize = 14.sp)
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppAccent),
                    visualTransformation = if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        var loggedIn by remember { mutableStateOf(HomeAssistant.loggedIn) }
        field(url, "Adresse (http://…:8123)", false) { url = it; HomeAssistant.save(this@MainActivity, url, token) }
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("SERVER SUCHEN", filled = false, modifier = Modifier.weight(1f)) {
                status = "Suche im WLAN …"
                HomeAssistant.discover(this@MainActivity) { found ->
                    runOnUiThread {
                        if (found != null) {
                            url = found
                            HomeAssistant.save(this@MainActivity, url, token)
                            status = "Gefunden: $found"
                        } else {
                            status = "Fehler: nichts gefunden. Adresse von Hand eintragen."
                        }
                    }
                }
            }
            PillButton(if (loggedIn) "ABMELDEN" else "ANMELDEN", filled = !loggedIn, modifier = Modifier.weight(1f)) {
                if (loggedIn) {
                    HomeAssistant.logout(this@MainActivity)
                    loggedIn = false
                    status = "Abgemeldet"
                } else {
                    HomeAssistant.save(this@MainActivity, url, token)
                    status = "Browser öffnet sich: bei Home Assistant anmelden …"
                    HomeAssistant.login(this@MainActivity) { err ->
                        runOnUiThread {
                            loggedIn = HomeAssistant.loggedIn
                            status = err?.let { "Fehler: $it" } ?: "Angemeldet"
                            if (err == null) HomeAssistant.refresh()
                        }
                    }
                }
            }
        }
        if (loggedIn) {
            Text("Angemeldet über Home Assistant. Ein Token von Hand brauchst du nicht.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        } else {
            Text("Oder Langzeit-Token von Hand:", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            field(token, "Langzeit-Zugriffstoken", true) { token = it; HomeAssistant.save(this@MainActivity, url, token) }
        }
        PillButton("VERBINDUNG TESTEN", filled = false, modifier = Modifier.fillMaxWidth()) {
            status = "Teste …"
            HomeAssistant.save(this@MainActivity, url, token)
            HomeAssistant.refresh { err ->
                runOnUiThread {
                    status = err?.let { "Fehler: $it" } ?: "Verbunden: ${HomeAssistant.states.value.size} Geräte gefunden"
                }
            }
        }
        status?.let { Text(it, color = if (it.startsWith("Fehler")) AppAccent else Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(4.dp))
    }

    /** Smart-Home-Gerät als Kachel oder (bei Lampen) als Helligkeits-Regler hinzufügen. */
    @Composable
    private fun HaDevicePicker(selected: List<String>, onPick: (String) -> Unit) {
        if (!HomeAssistant.configured) return
        var open by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }
        val states by HomeAssistant.states.collectAsState()
        Spacer(Modifier.height(4.dp))
        Text(
            if (open) "Smart-Home-Gerät  ▴" else "+  Smart-Home-Gerät  ▾",
            color = AppAccent,
            fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().clickable {
                open = !open
                if (open) HomeAssistant.refresh()
            }.padding(vertical = 8.dp),
        )
        if (!open) return
        if (states.isEmpty()) Text("Keine Geräte geladen. Teste oben die Verbindung.", color = Muted, fontSize = 12.sp)
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .border(1.dp, CardBorder, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            if (query.isEmpty()) Text("Gerät suchen …", color = Muted, fontSize = 14.sp)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(AppAccent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val list = states.values
            .filter { query.isBlank() || it.name.contains(query, true) || it.id.contains(query, true) }
            .sortedWith(compareBy({ it.domain }, { it.name.lowercase() }))
            .take(if (query.isBlank()) 15 else 40)
        list.forEach { st ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(st.name, color = Color.White, fontSize = 14.sp, maxLines = 1)
                    Text(st.id, color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                }
                if (st.domain == "light") {
                    Text(
                        "REGLER", color = AppAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.clickable { if ("hal:${st.id}" !in selected) onPick("hal:${st.id}"); open = false }.padding(10.dp),
                    )
                }
                Text(
                    "KACHEL", color = AppAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable { if ("ha:${st.id}" !in selected) onPick("ha:${st.id}"); open = false }.padding(10.dp),
                )
            }
        }
        if (query.isBlank() && states.size > 15) Text("Tippe zum Suchen, um alle Geräte zu sehen.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
    }

    /** Eigene Kachel: eine beliebige App aus der Liste als Schnellstart-Kachel hinzufügen. */
    @Composable
    private fun AppTilePicker(selected: List<String>, onPick: (String) -> Unit) {
        var open by remember { mutableStateOf(false) }
        var query by remember { mutableStateOf("") }
        Spacer(Modifier.height(10.dp))
        Text(
            if (open) "Eigene App-Kachel  ▴" else "+  Eigene App-Kachel  ▾",
            color = AppAccent,
            fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 8.dp),
        )
        if (!open) return
        val apps = remember {
            val pm = packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .border(1.dp, CardBorder, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            if (query.isEmpty()) Text("App suchen …", color = Muted, fontSize = 14.sp)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(AppAccent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val shown = apps.filter { ("app:" + it.second) !in selected && (query.isBlank() || it.first.contains(query, true)) }.take(if (query.isBlank()) 12 else 30)
        shown.forEach { (label, pkg) ->
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onPick("app:$pkg")
                        open = false
                        query = ""
                    }
                    .padding(vertical = 8.dp),
            )
        }
        if (query.isBlank()) Text("Tippe zum Suchen, um alle Apps zu sehen.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
    }

    // ---------------------------------------------------------------- DESIGN

    @Composable
    private fun DesignTab(s: IslandSettings) {
        SectionLabel("FARBSCHEMA")
        val presets = IslandTheme.presets
        (presets.map { it.first to it } + ("custom" to Triple("custom", "EIGEN", Color.Gray))).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (id, p) ->
                    val selected = s.theme == id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                edit { it.copy(theme = id) }
                                IslandBus.post(previewAlert())
                            }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val swatch = if (id == "custom") {
                            Modifier.background(
                                Brush.sweepGradient(
                                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
                                ),
                            )
                        } else Modifier.background(p.third)
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .then(swatch)
                                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else CardBorder, CircleShape),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            p.second,
                            color = if (selected) Color.White else Muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        if (s.theme == "custom") {
            Card {
                AccentPicker(s.themeHue, s.themeSat, s.themeVal) { h, sa, v ->
                    edit { it.copy(themeHue = h, themeSat = sa, themeVal = v) }
                }
                Text("Hintergrund", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    listOf("SCHWARZ", "GRAPHIT", "WEISS").forEachIndexed { i, n ->
                        Chip(n, s.themeBg == i) { edit { it.copy(themeBg = i) } }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        SectionLabel("SCHRIFT")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("MONO", "SANS", "SERIF").forEachIndexed { i, n ->
                Chip(n, s.themeFont == i) { edit { it.copy(themeFont = i) } }
            }
        }

        Spacer(Modifier.height(20.dp))
        PillButton("VORSCHAU ZEIGEN", filled = true, modifier = Modifier.fillMaxWidth()) { IslandBus.post(previewAlert()) }
        Spacer(Modifier.height(10.dp))
        Text(
            "Das Farbschema gilt für die Island, das Schnellzugriff-Panel und das Antwort-Fenster. Die Vorschau siehst du oben in der Island.",
            color = Muted,
            fontSize = 12.sp,
        )
    }

    // ---------------------------------------------------------------- APPS

    @Composable
    private fun AppRulesTab(s: IslandSettings) {
        val ctx = this@MainActivity
        val apps = remember {
            val pm = packageManager
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(i, 0)
                .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
                .filter { it.second != packageName }
                .distinctBy { it.second }
        }
        var query by remember { mutableStateOf("") }
        val shown = remember(query, s.appRules, apps) {
            apps.filter { query.isBlank() || it.first.contains(query, ignoreCase = true) }
                .sortedWith(compareBy({ s.ruleFor(it.second).isEmpty() }, { it.first.lowercase() }))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Text(
                "Tippe auf die Regel einer App, um sie zu wechseln:\nSTANDARD · LEISE (nur kleine Pille, kein Aufklappen) · STUMM (nie anzeigen) · LIVE (laufende Meldung als Live-Aktivität, z. B. Lieferdienst)",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, CardBorder, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                if (query.isEmpty()) Text("App suchen …", color = Muted, fontSize = 14.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(AppAccent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.second }) { (label, pkg) ->
                    val rule = s.ruleFor(pkg)
                    val next = when (rule) { "" -> "QUIET"; "QUIET" -> "MUTE"; "MUTE" -> "LIVE"; else -> "" }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = Color.White, fontSize = 14.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Chip(
                            when (rule) { "QUIET" -> "LEISE"; "MUTE" -> "STUMM"; "LIVE" -> "LIVE"; else -> "STANDARD" },
                            rule.isNotEmpty(),
                        ) { edit { it.withRule(pkg, next) } }
                    }
                }
                item { Spacer(Modifier.height(48.dp)) }
            }
        }
    }

    @Composable
    private fun StepRow(index: String, title: String, done: Boolean, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick(onClick)
                .raised(cardShape(24))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(index, color = AppAccent, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            val fill by animateColorAsState(if (done) AppAccent else Color.Transparent, tween(300), label = "dot")
            val pop by animateFloatAsState(if (done) 1f else 0.85f, spring(dampingRatio = 0.35f, stiffness = 400f), label = "pop")
            Box(
                Modifier
                    .size(24.dp)
                    .graphicsLayer { scaleX = pop; scaleY = pop }
                    .clip(CircleShape)
                    .background(fill)
                    .border(1.dp, if (done) AppAccent else Color(0xFF3A3A3A), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Canvas(Modifier.size(12.dp)) {
                    val w = size.minDimension
                    drawLine(IslandTheme.onAccent, Offset(w * 0.1f, w * 0.55f), Offset(w * 0.4f, w * 0.85f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                    drawLine(IslandTheme.onAccent, Offset(w * 0.4f, w * 0.85f), Offset(w * 0.95f, w * 0.18f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                }
            }
        }
    }
}


/** Richtung des Aufgehens: gleich breite Felder, Inhalt mittig. Der Punkt ist die feste Kante (Kamera), Pfeile zeigen das Wachsen. */
@Composable
private fun DirButton(dir: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val bg by animateColorAsState(if (selected) NothingRed else Color.Transparent, tween(220), label = "dirbg")
    val line by animateColorAsState(if (selected) NothingRed else CardBorder, tween(220), label = "dirline")
    val fg by animateColorAsState(if (selected) IslandTheme.onAccent else Muted, tween(220), label = "dirfg")
    Box(
        modifier = modifier
            .height(46.dp)
            .bounceClick(onClick)
            .clip(shape)
            .background(bg)
            .border(1.dp, line, shape),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dir != 2) Text("←", color = fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
            if (dir != 1) Text("→", color = fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val nt = AppDesign.nothing
    val bg by animateColorAsState(if (selected) (if (nt) Color(0xFFE8E8E8) else NothingRed) else Color.Transparent, tween(220), label = "chipbg")
    val line by animateColorAsState(if (selected) (if (nt) Color(0xFFE8E8E8) else NothingRed) else (if (nt) Color.White.copy(alpha = 0.7f) else CardBorder), tween(220), label = "chipline")
    val fg by animateColorAsState(if (selected) (if (nt) Color.Black else IslandTheme.onAccent) else (if (nt) Color.White else Muted), tween(220), label = "chipfg")
    Box(
        modifier = Modifier
            .bounceClick(onClick)
            .clip(shape)
            .background(bg)
            .border(if (nt) 1.5.dp else 1.dp, line, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (nt) text.uppercase(Locale.GERMAN) else text,
            color = fg,
            fontFamily = if (nt) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Medium,
            letterSpacing = if (nt) 0.5.sp else 0.sp,
            fontSize = if (nt) 12.sp else 13.sp,
            maxLines = 1,
        )
    }
}

/** Zeitgesteuerte Animation ohne Zustandsrennen: Start wird beim Auslösen sofort gesetzt, das Zeichnen liest die Zeit. */
private class Anim {
    var start = 0L
    fun go() { start = System.nanoTime() }
    fun t(ms: Float): Float = if (start == 0L) 1f else ((System.nanoTime() - start) / 1_000_000f / ms).coerceIn(0f, 1f)
}

private fun springEase(t: Float): Float = if (t >= 1f) 1f else 1f - kotlin.math.exp(-7f * t) * kotlin.math.cos(9f * t)
private fun easeOut(t: Float): Float { val u = 1f - t; return 1f - u * u * u }

private suspend fun runTicker(set: (Long) -> Unit) {
    val end = System.nanoTime() + 1_000_000_000L
    while (System.nanoTime() < end) androidx.compose.runtime.withFrameNanos { set(it) }
}

private fun makeParticles(): List<FloatArray> {
    val r = java.util.Random()
    return List(16) {
        val a = r.nextFloat() * 6.2832f
        val sp = 14f + r.nextFloat() * 40f
        floatArrayOf(kotlin.math.cos(a) * sp, kotlin.math.sin(a) * sp - 8f, 1.1f + r.nextFloat() * 1.9f)
    }
}

private fun drawParticles(c: android.graphics.Canvas, p: android.graphics.Paint, parts: List<FloatArray>, ox: Float, oy: Float, t: Float, d: Float, color: Int) {
    if (t >= 1f || parts.isEmpty()) return
    val al = 1f - t
    p.style = android.graphics.Paint.Style.FILL
    for (q in parts) {
        val x = ox + q[0] * d * t
        val y = oy + q[1] * d * t + 34f * d * t * t
        p.color = androidx.core.graphics.ColorUtils.setAlphaComponent(color, (255 * al * al).toInt().coerceIn(0, 255))
        c.drawCircle(x, y, q[2] * d * (1f - 0.6f * t), p)
    }
}

/** Seiten und Kachel-Positionen des Schnellmenüs: je Seite zwei Reihen mit vier Kacheln, Regler füllen eine Reihe. */
private class QLay(val rects: List<android.graphics.RectF>, val cards: List<android.graphics.RectF>, val total: Float)

private fun quickLayout(keys: List<String?>, w: Float, d: Float, phHal: Boolean = false): QLay {
    fun isHal(k: String?) = if (k == null) phHal else k.startsWith("hal:")
    val pad = 10f * d
    val cellH = 46f * d
    val gx = 8f * d
    val gy = 8f * d
    val cardGap = 14f * d
    val head = 20f * d
    val inner = w - 2f * pad
    val cellW = (inner - 3f * gx) / 4f
    val rows = ArrayList<List<Int>>()
    var cur = ArrayList<Int>()
    keys.forEachIndexed { i, k ->
        if (isHal(k)) {
            if (cur.isNotEmpty()) { rows += cur; cur = ArrayList() }
            rows += listOf(i)
        } else {
            cur += i
            if (cur.size == 4) { rows += cur; cur = ArrayList() }
        }
    }
    if (cur.isNotEmpty()) rows += cur
    val pages = rows.chunked(2).ifEmpty { listOf(emptyList()) }
    val rects = MutableList(keys.size) { android.graphics.RectF() }
    val cards = ArrayList<android.graphics.RectF>()
    var y = 0f
    for (pg in pages) {
        val nRows = pg.size.coerceAtLeast(1)
        val ch = head + nRows * cellH + (nRows - 1) * gy + pad
        cards.add(android.graphics.RectF(0f, y, w, y + ch))
        pg.forEachIndexed { r, row ->
            val ty = y + head + r * (cellH + gy)
            if (row.size == 1 && isHal(keys[row[0]])) {
                rects[row[0]].set(pad, ty, w - pad, ty + cellH)
            } else {
                row.forEachIndexed { c, idx ->
                    val l = pad + c * (cellW + gx)
                    rects[idx].set(l, ty, l + cellW, ty + cellH)
                }
            }
        }
        y += ch + cardGap
    }
    return QLay(rects, cards, y - cardGap)
}

/** Liste mit Ziehgriff: am "≡" halten und ziehen, die Zeile tauscht live den Platz. */
@Composable
private fun <T> ReorderList(items: List<T>, onMove: (Int, Int) -> Unit, row: @Composable (Int, T, Modifier) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val keys = remember(items) {
        val c = HashMap<String, Int>()
        items.map { val b = it.toString(); val o = c.getOrDefault(b, 0); c[b] = o + 1; "$b#$o" }
    }
    val heights = remember { HashMap<String, Int>() }
    var drag by remember { mutableIntStateOf(-1) }
    var dy by remember { mutableFloatStateOf(0f) }
    val keysNow by rememberUpdatedState(keys)
    val move by rememberUpdatedState(onMove)
    Column(Modifier.fillMaxWidth()) {
        items.forEachIndexed { i, item ->
            val myKey = keys[i]
            key(myKey) {
                val active = i == drag
                val handle = Modifier.pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            drag = keysNow.indexOf(myKey); dy = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dy += amount.y
                            val cur = drag
                            if (cur >= 0) {
                                if (dy > 0f) {
                                    val h = keysNow.getOrNull(cur + 1)?.let { heights[it] } ?: 0
                                    if (h > 0 && dy > h / 2f) {
                                        move(cur, cur + 1); dy -= h; drag = cur + 1
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                } else if (dy < 0f) {
                                    val h = keysNow.getOrNull(cur - 1)?.let { heights[it] } ?: 0
                                    if (h > 0 && -dy > h / 2f) {
                                        move(cur, cur - 1); dy += h; drag = cur - 1
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        },
                        onDragEnd = { drag = -1; dy = 0f },
                        onDragCancel = { drag = -1; dy = 0f },
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { heights[myKey] = it.height }
                        .zIndex(if (active) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (active) dy else 0f
                            val z = if (active) 1.03f else 1f
                            scaleX = z; scaleY = z
                            shadowElevation = if (active) 18f else 0f
                            shape = RoundedCornerShape(14.dp); clip = false
                        }
                        .background(if (active) Color(0xFF1C1C1C) else Color.Transparent, RoundedCornerShape(14.dp)),
                ) { row(i, item, handle) }
            }
        }
    }
}

@Composable
private fun DragHandle(modifier: Modifier) {
    Text("≡", color = Muted, fontSize = 22.sp, modifier = modifier.padding(horizontal = 10.dp, vertical = 4.dp))
}

@Composable
private fun MiniButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (enabled) Color.White else Color(0xFF444444),
        fontSize = 15.sp,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

// ------------------------------------------------------------------ UI-Bausteine

/** Aufklappbarer Bereich: Titel und Inhalt liegen immer in einem Rahmen, der beim Öffnen weich größer wird. */
@Composable
private fun FoldCard(text: String, defaultOpen: Boolean, enabled: Boolean = true, content: @Composable () -> Unit) {
    val foldFilter = LocalFoldFilter.current
    if (foldFilter != null && text !in foldFilter) return
    if (foldFilter != null && foldFilter.size == 1) {
        // Bereich mit nur einer Karte: Inhalt direkt zeigen, ohne extra Aufklapp-Karte.
        Spacer(Modifier.height(6.dp))
        CompositionLocalProvider(LocalFoldName provides text, LocalFoldFilter provides null) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
        return
    }
    var open by rememberSaveable(text) { mutableStateOf(defaultOpen) }
    val bring = remember { BringIntoViewRequester() }
    val nav = SettingsNav.req
    LaunchedEffect(nav?.id) {
        if (nav != null && text in nav.path) {
            open = true
            if (nav.path.lastOrNull() == text && nav.label == null) { delay(380); runCatching { bring.bringIntoView() } }
        }
    }
    val rot by animateFloatAsState(if (open) 90f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "chev")
    val shape = cardShape(24)
    Spacer(Modifier.height(10.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .raised(shape)
            .bringIntoViewRequester(bring)
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick({ open = !open })
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                nice(text),
                color = if (enabled) Color.White else Color(0xFF8E8E8E),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text("›", color = Muted, fontSize = 20.sp, modifier = Modifier.graphicsLayer { rotationZ = rot })
        }
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(220, delayMillis = 40)),
            exit = fadeOut(tween(120)),
        ) {
            CompositionLocalProvider(LocalFoldName provides text, LocalFoldFilter provides null) {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 10.dp)) { content() }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(30.dp))
    Text(nice(text), color = Color(0xFFA8A8A8), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .raised(cardShape(24))
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) { content() }
}

/** Runder Knopf in der Titelzeile. [active] färbt ihn ein; [accentFill] füllt ihn mit der Akzentfarbe (Hauptschalter). */
@Composable
private fun HeaderIconButton(active: Boolean, accentFill: Boolean = false, onClick: () -> Unit, glyph: @Composable (Color) -> Unit) {
    val fill by animateColorAsState(
        if (active && accentFill) AppAccent else if (active) AppAccent.copy(alpha = 0.16f) else Color.Transparent,
        tween(260), label = "hbFill",
    )
    val line by animateColorAsState(
        if (active && accentFill) AppAccent else if (active) AppAccent else if (AppDesign.nothing) Color.White.copy(alpha = 0.8f) else CardBorder,
        tween(260), label = "hbLine",
    )
    val ink by animateColorAsState(
        if (active && accentFill) IslandTheme.onAccent else if (active) AppAccent else Muted,
        tween(260), label = "hbInk",
    )
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, line, CircleShape)
            .bounceClick(onClick),
        contentAlignment = Alignment.Center,
    ) { glyph(ink) }
}

@Composable
private fun SearchGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.minDimension
        val sw = w * 0.1f
        val r = w * 0.32f
        val c = Offset(w * 0.42f, w * 0.42f)
        drawCircle(color, r, c, style = Stroke(sw))
        val d = r * 0.7071f
        drawLine(color, Offset(c.x + d, c.y + d), Offset(w * 0.9f, w * 0.9f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun PowerGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.minDimension
        val sw = w * 0.1f
        val inset = sw / 2f + w * 0.1f
        // Offener Ring (oben unterbrochen) und senkrechter Strich.
        drawArc(color, startAngle = -60f, sweepAngle = 300f, useCenter = false,
            topLeft = Offset(inset, inset + w * 0.04f), size = Size(w - 2 * inset, w - 2 * inset - w * 0.04f),
            style = Stroke(sw, cap = StrokeCap.Round))
        drawLine(color, Offset(w / 2f, w * 0.06f), Offset(w / 2f, w * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun IslandGlyph(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val sw = w * 0.09f
        drawRoundRect(color, Offset(w * 0.06f, w * 0.3f), Size(w * 0.88f, w * 0.4f), androidx.compose.ui.geometry.CornerRadius(w * 0.2f), style = Stroke(sw))
        drawCircle(color, w * 0.065f, Offset(w * 0.5f, w * 0.5f))
    }
}

@Composable
private fun PieGlyph(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val sw = w * 0.1f
        val r = w * 0.62f
        val c = Offset(w * 0.1f, w * 0.5f)
        for (a in listOf(-66f, -22f, 22f)) {
            drawArc(color, a, 44f - 12f, false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(sw, cap = StrokeCap.Round))
        }
        drawCircle(color, w * 0.07f, c)
    }
}

@Composable
private fun GearGlyph(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val c = center
        val r = size.minDimension / 2f
        val path = androidx.compose.ui.graphics.Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            val teeth = 8
            for (i in 0 until teeth) {
                val a = Math.toRadians(i * 360.0 / teeth)
                fun pt(rad: Float, da: Double) = Offset(c.x + rad * Math.cos(a + Math.toRadians(da)).toFloat(), c.y + rad * Math.sin(a + Math.toRadians(da)).toFloat())
                val p0 = pt(r * 0.76f, -15.0)
                val p1 = pt(r, -9.5)
                val p2 = pt(r, 9.5)
                val p3 = pt(r * 0.76f, 15.0)
                if (i == 0) moveTo(p0.x, p0.y) else lineTo(p0.x, p0.y)
                lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y)
            }
            close()
            addOval(androidx.compose.ui.geometry.Rect(c, r * 0.36f))
        }
        drawPath(path, color)
    }
}

private class RowHl(val modifier: Modifier)

/** Zeile, die die Suche gefunden hat: scrollt ins Bild und leuchtet kurz auf. */
@Composable
private fun rowHighlight(label: String): RowHl {
    val nav = SettingsNav.req
    val fold = LocalFoldName.current
    val hit = nav != null && nav.label == label && (nav.path.lastOrNull() ?: "") == fold
    val bring = remember { BringIntoViewRequester() }
    var flash by remember { mutableStateOf(false) }
    LaunchedEffect(nav?.id, hit) {
        if (hit) {
            delay(520); runCatching { bring.bringIntoView() }
            flash = true; delay(1500); flash = false
        }
    }
    val bg by animateColorAsState(if (flash) AppAccent.copy(alpha = 0.22f) else Color.Transparent, tween(300), label = "hl")
    return RowHl(Modifier.bringIntoViewRequester(bring).clip(RoundedCornerShape(10.dp)).background(bg))
}

@Composable
private fun SettingSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val hl = rowHighlight(label)
    val nt = AppDesign.nothing
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    val animFrac by animateFloatAsState(frac, spring(dampingRatio = 0.9f, stiffness = 900f), label = "slf")
    var widthPx by remember { mutableStateOf(1f) }
    var grab by remember { mutableStateOf(false) }
    val grabS by animateFloatAsState(if (grab) 1.25f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "slg")
    fun upd(x: Float) { onChange(range.start + (x / widthPx).coerceIn(0f, 1f) * (range.endInclusive - range.start)) }
    Column(Modifier.fillMaxWidth().then(hl.modifier).padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = AppAccent, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        }
        Box(
            Modifier
                .fillMaxWidth().height(34.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(range) { detectTapGestures(onTap = { upd(it.x) }) }
                .pointerInput(range) {
                    detectHorizontalDragGestures(
                        onDragStart = { grab = true; upd(it.x) },
                        onDragEnd = { grab = false },
                        onDragCancel = { grab = false },
                        onHorizontalDrag = { ch, _ -> ch.consume(); upd(ch.position.x) },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(if (nt) 6.dp else 14.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF2E2E2E)))
            Box(Modifier.fillMaxWidth(animFrac.coerceAtLeast(0.001f)).height(if (nt) 6.dp else 14.dp).clip(RoundedCornerShape(7.dp)).background(if (nt) Color.White else AppAccent))
            Box(
                Modifier
                    .offset { val tw = (if (nt) 22.dp else 4.dp).toPx(); IntOffset((animFrac * (widthPx - tw)).toInt(), 0) }
                    .graphicsLayer { scaleY = grabS }
                    .width(if (nt) 22.dp else 4.dp).height(if (nt) 22.dp else 26.dp).clip(if (nt) CircleShape else RoundedCornerShape(2.dp)).background(Color.White),
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val hl = rowHighlight(label)
    Row(
        modifier = Modifier.fillMaxWidth().then(hl.modifier).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 12.dp))
        NothingSwitch(checked, onChange)
    }
}

/** Schalter im Look des Kreismenüs: runde Spur, Knopf federt hinüber. */
@Composable
private fun NothingSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 520f), label = "swx")
    val track by animateColorAsState(if (AppDesign.nothing) (if (checked) Color.White else Color.Black) else if (checked) NothingRed else Color(0xFF2E2E2E), tween(200), label = "swt")
    val knob by animateColorAsState(if (AppDesign.nothing) (if (checked) Color.Black else Color.White) else if (checked) IslandTheme.onAccent else Color(0xFFB8B8B8), tween(200), label = "swk")
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        Modifier
            .width(52.dp).height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(track)
            .border(if (AppDesign.nothing) 1.5.dp else 1.dp, if (AppDesign.nothing) Color.White.copy(alpha = 0.85f) else if (checked) NothingRed else CardBorder, RoundedCornerShape(15.dp))
            .clickable(interactionSource = src, indication = null) { onChange(!checked) },
    ) {
        Box(
            Modifier
                .offset { IntOffset((4.dp + 22.dp * x).roundToPx(), 4.dp.roundToPx()) }
                .size(22.dp).clip(CircleShape).background(knob),
        )
    }
}

@Composable
private fun PillButton(text: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val nt = AppDesign.nothing
    Box(
        modifier = modifier
            .bounceClick(onClick)
            .clip(shape)
            .then(
                if (nt) (if (filled) Modifier.background(Color(0xFFE8E8E8)) else Modifier.border(1.5.dp, Color.White.copy(alpha = 0.9f), shape))
                else if (filled) Modifier.background(NothingRed) else Modifier.border(1.dp, CardBorder, shape),
            )
            .padding(vertical = 14.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (nt) text.uppercase(Locale.GERMAN) else nice(text),
            color = if (nt) (if (filled) Color.Black else Color.White) else if (filled) IslandTheme.onAccent else Color.White,
            fontFamily = if (nt) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Medium,
            letterSpacing = if (nt) 1.sp else 0.sp,
            fontSize = if (nt) 12.sp else 13.sp,
            maxLines = 1,
        )
    }
}

// ------------------------------------------------------------------ Demo-Daten für den Test

private fun clock(ms: Long): String {
    val t = ms.coerceAtLeast(0) / 1000
    return String.format(Locale.ROOT, "%02d:%02d", t / 60, t % 60)
}

/** Testet Chronometer, Pause/Weiter und Stopp. Pausiert wird über [base] = null. */
private fun demoTimer(base: Long?, leftMs: Long): IslandEvent {
    val running = base != null
    return IslandEvent(
        key = "demo-timer",
        kind = Kind.TIMER,
        app = "Timer",
        title = "Nudeln",
        text = if (running) "" else "Pausiert · ${clock(leftMs)}",
        chronoBase = base,
        countDown = true,
        actions = listOf(
            IslandAction(if (running) "Pause" else "Weiter", onClick = {
                if (base != null) {
                    IslandBus.upsertOngoing(demoTimer(null, base - System.currentTimeMillis()))
                } else {
                    IslandBus.upsertOngoing(demoTimer(System.currentTimeMillis() + leftMs, leftMs))
                }
            }),
            IslandAction("Stopp", onClick = { IslandBus.removeOngoing("demo-timer") }),
        ),
    )
}

/** Nur zur Ansicht: Training wie von Strava oder Polar. */
private fun demoWorkout(): IslandEvent = IslandEvent(
    key = "demo-workout",
    kind = Kind.WORKOUT,
    app = "Training",
    title = "Lauf",
    text = "",
    chronoBase = System.currentTimeMillis() - (12 * 60 + 34) * 1000L,
    metrics = linkedMapOf("bpm" to "142 bpm", "dist" to "3.2 km", "pace" to "5:30 /km", "kcal" to "210 kcal"),
    actions = listOf(IslandAction("Beenden", onClick = { IslandBus.removeOngoing("demo-workout") })),
)

/** Nur zur Ansicht: Navigation wie von einer Karten-App. */
private fun demoNav(): IslandEvent = IslandEvent(
    key = "demo-nav",
    kind = Kind.NAVIGATION,
    app = "Karten",
    title = "In 250 m",
    text = "Rechts abbiegen auf Hauptstraße",
    actions = listOf(IslandAction("Beenden", onClick = { IslandBus.removeOngoing("demo-nav") })),
)

private fun previewAlert(): IslandEvent = IslandEvent(
    key = "preview",
    app = "Nothing Island",
    title = "Vorschau",
    text = "So groß ist die aufgeklappte Pille.",
)


private val ACCENT_SWATCHES = listOf(
    Triple(355f, 0.85f, 0.90f), Triple(18f, 0.85f, 1f), Triple(42f, 0.90f, 1f), Triple(65f, 0.80f, 0.95f),
    Triple(140f, 0.75f, 0.85f), Triple(165f, 0.80f, 0.90f), Triple(195f, 0.80f, 0.95f), Triple(215f, 0.80f, 1f),
    Triple(265f, 0.60f, 1f), Triple(320f, 0.65f, 1f), Triple(0f, 0f, 0.95f), Triple(0f, 0f, 0.55f),
)

/** Farbwähler: Vorschau mit Hex-Wert, fertige Farben und drei Verläufe für Farbton, Sättigung, Helligkeit. */
@Composable
private fun AccentPicker(hue: Float, sat: Float, value: Float, onChange: (Float, Float, Float) -> Unit) {
    val color = Color.hsv(hue.coerceIn(0f, 359f), sat.coerceIn(0f, 1f), value.coerceIn(0.15f, 1f))
    val hex = String.format("#%06X", color.toArgb() and 0xFFFFFF)
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(color).border(1.dp, CardBorder, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Akzentfarbe", color = Color.White, fontSize = 14.sp)
            Text(hex, color = Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ACCENT_SWATCHES.forEach { (h, sa, v) ->
            val c = Color.hsv(h, sa, v)
            val sel = kotlin.math.abs(h - hue) < 3f && kotlin.math.abs(sa - sat) < 0.04f && kotlin.math.abs(v - value) < 0.04f
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(c)
                    .border(if (sel) 2.dp else 1.dp, if (sel) Color.White else CardBorder, CircleShape)
                    .clickable { onChange(h, sa, v) },
            )
        }
    }
    val hueBrush = Brush.horizontalGradient((0..6).map { Color.hsv((it * 60f).coerceAtMost(359f), sat, value) })
    GradientBar("Farbton", hueBrush, hue / 359f, color) { onChange(it * 359f, sat, value) }
    GradientBar("Sättigung", Brush.horizontalGradient(listOf(Color.hsv(hue, 0f, value), Color.hsv(hue, 1f, value))), sat, color) { onChange(hue, it, value) }
    GradientBar("Helligkeit", Brush.horizontalGradient(listOf(Color.hsv(hue, sat, 0.15f), Color.hsv(hue, sat, 1f))), (value - 0.15f) / 0.85f, color) {
        onChange(hue, sat, 0.15f + it * 0.85f)
    }
}

@Composable
private fun GradientBar(label: String, brush: Brush, fraction: Float, thumb: Color, onFraction: (Float) -> Unit) {
    var w by remember { mutableIntStateOf(1) }
    Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .onSizeChanged { w = it.width.coerceAtLeast(1) }
            .clip(RoundedCornerShape(50))
            .background(brush)
            .border(1.dp, CardBorder, RoundedCornerShape(50))
            .pointerInput(Unit) { detectTapGestures { onFraction((it.x / w).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onFraction((it.x / w).coerceIn(0f, 1f)) },
                ) { change, _ ->
                    change.consume()
                    onFraction((change.position.x / w).coerceIn(0f, 1f))
                }
            }
            .drawBehind {
                val r = size.height / 2f - 2.dp.toPx()
                val x = (fraction.coerceIn(0f, 1f) * (size.width - 2 * r - 4.dp.toPx())) + r + 2.dp.toPx()
                drawCircle(Color.White, r + 2.dp.toPx(), Offset(x, size.height / 2f))
                drawCircle(thumb, r - 1.dp.toPx(), Offset(x, size.height / 2f))
            },
    )
    Spacer(Modifier.height(6.dp))
}


/** Ergebnis der Update-Suche, geteilt zwischen App-Start und Einstellungs-Seite. */
private object UpdateState {
    var result by mutableStateOf<UpdateCheck.Result?>(null)
    var busy by mutableStateOf(false)
}

class NavItem(val label: String, val glyph: @Composable (Color) -> Unit)

/**
 * Untere Leiste im Nothing-Stil (wie in der Trainings-App): eine schwebende, runde Pille mit Rahmen. Die gewählte Seite
 * ist ausgefüllt (hell auf dunkel) und zeigt ihren Namen in Monospace, die anderen nur das Symbol.
 */
@Composable
private fun NothingNavBar(selected: Int, gearSelected: Boolean, gearBadge: Boolean, onGear: () -> Unit, items: List<NavItem>, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f)
                .clip(CircleShape)
                .background(if (AppDesign.nothing) Color.Black else Color(0xFF101010))
                .border(if (AppDesign.nothing) 1.5.dp else 1.dp, if (AppDesign.nothing) Color.White.copy(alpha = 0.85f) else CardBorder, CircleShape)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                val sel = i == selected
                val bg by animateColorAsState(if (sel) Color.White else Color.Transparent, tween(250), label = "navBg")
                val fg by animateColorAsState(if (sel) Color.Black else Muted, tween(250), label = "navFg")
                val weight by animateFloatAsState(if (sel) 2.4f else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "navWeight")
                Row(
                    Modifier.weight(weight)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelect(i) }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.glyph(fg)
                    AnimatedVisibility(visible = sel) {
                        Text(
                            if (AppDesign.nothing) item.label.uppercase(Locale.GERMAN) else item.label,
                            color = fg,
                            fontFamily = if (AppDesign.nothing) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (AppDesign.nothing) 11.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
        val gbg by animateColorAsState(if (gearSelected) Color.White else if (AppDesign.nothing) Color.Black else Color(0xFF101010), tween(250), label = "gearBg")
        val gfg by animateColorAsState(if (gearSelected) Color.Black else Muted, tween(250), label = "gearFg")
        Box(Modifier.size(60.dp)) {
            Box(
                Modifier.fillMaxSize()
                    .clip(CircleShape)
                    .background(gbg)
                    .border(if (AppDesign.nothing) 1.5.dp else 1.dp, if (AppDesign.nothing) Color.White.copy(alpha = 0.85f) else CardBorder, CircleShape)
                    .clickable { onGear() },
                contentAlignment = Alignment.Center,
            ) { GearGlyph(gfg) }
            if (gearBadge) Box(
                Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(12.dp)
                    .clip(CircleShape).background(Color(0xFFD71921)).border(2.dp, Color.Black, CircleShape),
            )
        }
    }
}


/** Einblenden mit Verzögerung nach Position: Inhalt gleitet von unten herein. */
@Composable
private fun Reveal(index: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(70L + 55L * index); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 260f), label = "reveal")
    Box(Modifier.graphicsLayer { alpha = a.coerceIn(0f, 1f); translationY = (1f - a) * 36.dp.toPx() }) { content() }
}

@Composable
private fun GroupLabel(text: String, first: Boolean = false) {
    Spacer(Modifier.height(if (first) 8.dp else 28.dp))
    Text(nice(text), color = Color(0xFFA8A8A8), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
}

/** Gruppe aus Listenzeilen in einer gemeinsamen abgerundeten Fläche. */
@Composable
private fun ListGroup(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().raised(cardShape(24))) { content() }
}

@Composable
private fun ListChevron() { Text("›", color = Muted, fontSize = 22.sp) }

@Composable
private fun CheckMark(size: androidx.compose.ui.unit.Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val w = this.size.minDimension
        drawLine(color, Offset(w * 0.1f, w * 0.55f), Offset(w * 0.4f, w * 0.85f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.4f, w * 0.85f), Offset(w * 0.95f, w * 0.18f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
    }
}

/** Rechts in einer Setup-Zeile: Haken, wenn erledigt, sonst „EINRICHTEN ›“. */
@Composable
private fun SetupMark(done: Boolean) {
    if (done) {
        CheckMark(16.dp, Color(0xFFD8D8D8))
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Einrichten", color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            ListChevron()
        }
    }
}

@Composable
private fun ListRow(
    glyph: Int,
    title: String,
    subtitle: String? = null,
    divider: Boolean = true,
    hlLabel: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val hl = rowHighlight(hlLabel ?: title)
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    Column(Modifier.fillMaxWidth().then(hl.modifier)) {
        if (divider) Box(Modifier.padding(start = 58.dp).fillMaxWidth().height(1.dp).background(Color(0xFF2E2E2E)))
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (down) Color(0xFF101010) else Color.Transparent)
                .then(if (onClick != null) Modifier.clickable(interactionSource = src, indication = null, onClick = onClick) else Modifier)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { RowGlyph(glyph, Color(0xFFC8C8C8)) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp)
                if (subtitle != null) Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

/** Zeile, die sich zu weiteren Einstellungen aufklappt (auch von der Suche geöffnet). */
@Composable
private fun ListFold(key: String, glyph: Int, title: String, value: String, first: Boolean = false, content: @Composable () -> Unit) {
    var open by rememberSaveable(key) { mutableStateOf(false) }
    val bring = remember { BringIntoViewRequester() }
    val nav = SettingsNav.req
    LaunchedEffect(nav?.id) {
        if (nav != null && key in nav.path) {
            open = true
            if (nav.path.lastOrNull() == key && nav.label == null) { delay(380); runCatching { bring.bringIntoView() } }
        }
    }
    val rot by animateFloatAsState(if (open) 90f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "lfChev")
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(bring).animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f))) {
        ListRow(glyph, title, divider = !first, onClick = { open = !open }) {
            if (value.isNotEmpty()) {
                Text(nice(value), color = Muted, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
            }
            Text("›", color = Muted, fontSize = 22.sp, modifier = Modifier.graphicsLayer { rotationZ = rot })
        }
        AnimatedVisibility(visible = open, enter = fadeIn(tween(220, delayMillis = 40)), exit = fadeOut(tween(120))) {
            CompositionLocalProvider(LocalFoldName provides key) {
                Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp)) { content() }
            }
        }
    }
}

/** Kleine Symbole für die Listenzeilen. */
@Composable
private fun RowGlyph(kind: Int, color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.minDimension
        val sw = w * 0.1f
        val st = Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        fun pathOf(vararg p: Float, close: Boolean = false) = androidx.compose.ui.graphics.Path().apply {
            moveTo(p[0] * w, p[1] * w)
            var i = 2
            while (i < p.size) { lineTo(p[i] * w, p[i + 1] * w); i += 2 }
            if (close) close()
        }
        when (kind) {
            0 -> { // Info
                drawCircle(color, w * 0.42f, center, style = st)
                drawCircle(color, w * 0.06f, Offset(w * 0.5f, w * 0.3f))
                drawLine(color, Offset(w * 0.5f, w * 0.45f), Offset(w * 0.5f, w * 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            1 -> { // Aktualisieren
                drawArc(color, 30f, 280f, false, Offset(w * 0.14f, w * 0.14f), Size(w * 0.72f, w * 0.72f), style = st)
                drawPath(pathOf(0.62f, 0.02f, 0.88f, 0.16f, 0.66f, 0.3f), color, style = st)
            }
            2 -> drawPath(pathOf(0.3f, 0.14f, 0.84f, 0.5f, 0.3f, 0.86f, close = true), color, style = st) // Play
            3 -> { // Benachrichtigung
                drawCircle(color, w * 0.34f, Offset(w * 0.46f, w * 0.54f), style = st)
                drawCircle(color, w * 0.13f, Offset(w * 0.82f, w * 0.2f))
            }
            4 -> { // Auge
                drawOval(color, Offset(w * 0.06f, w * 0.26f), Size(w * 0.88f, w * 0.48f), style = st)
                drawCircle(color, w * 0.11f, center)
            }
            5 -> { // Akku
                drawRoundRect(color, Offset(w * 0.08f, w * 0.28f), Size(w * 0.78f, w * 0.44f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f), style = st)
                drawLine(color, Offset(w * 0.94f, w * 0.42f), Offset(w * 0.94f, w * 0.58f), strokeWidth = sw, cap = StrokeCap.Round)
                drawRoundRect(color, Offset(w * 0.18f, w * 0.38f), Size(w * 0.34f, w * 0.24f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
            }
            6 -> drawPath(pathOf(0.28f, 0.3f, 0.72f, 0.7f, 0.5f, 0.92f, 0.5f, 0.08f, 0.72f, 0.3f, 0.28f, 0.7f), color, style = st) // Bluetooth
            7 -> drawPath(pathOf(0.58f, 0.04f, 0.22f, 0.56f, 0.48f, 0.56f, 0.4f, 0.96f, 0.78f, 0.4f, 0.52f, 0.4f, close = true), color, style = st) // Blitz
            8 -> { // Vibration
                drawRoundRect(color, Offset(w * 0.3f, w * 0.1f), Size(w * 0.4f, w * 0.8f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f), style = st)
                drawLine(color, Offset(w * 0.12f, w * 0.34f), Offset(w * 0.12f, w * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.88f, w * 0.34f), Offset(w * 0.88f, w * 0.66f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            9 -> { // Kolben
                drawPath(pathOf(0.38f, 0.1f, 0.38f, 0.42f, 0.14f, 0.86f, 0.86f, 0.86f, 0.62f, 0.42f, 0.62f, 0.1f), color, style = st)
                drawLine(color, Offset(w * 0.3f, w * 0.1f), Offset(w * 0.7f, w * 0.1f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            10, 11 -> { // Sichern / Wiederherstellen
                val up = kind == 11
                val y0 = if (up) 0.62f else 0.1f
                val y1 = if (up) 0.1f else 0.62f
                drawLine(color, Offset(w * 0.5f, w * y0), Offset(w * 0.5f, w * y1), strokeWidth = sw, cap = StrokeCap.Round)
                val tip = if (up) 0.1f else 0.62f
                val back = if (up) 0.34f else 0.38f
                drawLine(color, Offset(w * 0.3f, w * back), Offset(w * 0.5f, w * tip), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.7f, w * back), Offset(w * 0.5f, w * tip), strokeWidth = sw, cap = StrokeCap.Round)
                drawPath(pathOf(0.12f, 0.68f, 0.12f, 0.9f, 0.88f, 0.9f, 0.88f, 0.68f), color, style = st)
            }
            else -> { // Ein/Aus
                drawArc(color, -60f, 300f, false, Offset(w * 0.14f, w * 0.18f), Size(w * 0.72f, w * 0.72f), style = st)
                drawLine(color, Offset(w * 0.5f, w * 0.06f), Offset(w * 0.5f, w * 0.46f), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun PluginGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.minDimension
        val sw = w * 0.1f
        drawRoundRect(color, Offset(w * 0.14f, w * 0.3f), Size(w * 0.72f, w * 0.56f), androidx.compose.ui.geometry.CornerRadius(w * 0.14f), style = Stroke(sw, cap = StrokeCap.Round))
        drawCircle(color, w * 0.13f, Offset(w * 0.5f, w * 0.2f))
        drawLine(color, Offset(w * 0.5f, w * 0.2f), Offset(w * 0.5f, w * 0.34f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

/** Zeigt die Oberfläche eines geladenen Plugins in der App. */
@Composable
private fun PluginViewHost(id: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val entry = remember(id) { PluginManager.entry(ctx, id) }
    DisposableEffect(id) {
        PluginManager.closeAction = onClose
        onDispose { PluginManager.closeAction = null }
    }
    if (entry == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("Das Plugin konnte nicht geladen werden.", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text("Installiere es im Plugin-Store neu.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
            PillButton("ZURÜCK", filled = false, modifier = Modifier.fillMaxWidth()) { onClose() }
        }
        return
    }
    BackHandler { if (!entry.onBack()) onClose() }
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { c -> entry.createView(c) },
        onRelease = { v -> runCatching { entry.disposeView(v) } },
        modifier = Modifier.fillMaxSize(),
    )
}

/** Plugin-Store: lädt die Plugins aus dem Release und bindet sie in die App ein (keine zweite App). */
@Composable
private fun PluginsPage(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<PluginManager.Release?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    var pendingApk by remember { mutableStateOf<java.io.File?>(null) }
    val rev = PluginManager.rev
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) scope.launch {
            val f = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val out = java.io.File(ctx.cacheDir, "custom-plugin.apk")
                    ctx.contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                    out
                }.getOrNull()
            }
            if (f == null) android.widget.Toast.makeText(ctx, "Datei konnte nicht gelesen werden.", android.widget.Toast.LENGTH_SHORT).show() else pendingApk = f
        }
    }
    pendingApk?.let { apk ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { apk.delete(); pendingApk = null },
            title = { Text("Eigenes Plugin hinzufügen?") },
            text = {
                Text("Ein Plugin läuft innerhalb dieser App und darf alles, was die App darf (Barrierefreiheit, Internet, Dateien). Füge nur Plugins aus Quellen hinzu, denen du vertraust.")
            },
            confirmButton = {
                androidx.compose.material3.TextButton({
                    pendingApk = null
                    scope.launch {
                        val err = withContext(kotlinx.coroutines.Dispatchers.IO) { PluginManager.installCustom(ctx, apk).also { apk.delete() } }
                        android.widget.Toast.makeText(ctx, err ?: "Plugin hinzugefügt", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Hinzufügen") }
            },
            dismissButton = { androidx.compose.material3.TextButton({ apk.delete(); pendingApk = null }) { Text("Abbrechen") } },
        )
    }
    fun load() {
        scope.launch {
            loading = true; error = null
            runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) { PluginManager.fetchRelease() } }
                .onSuccess { release = it }
                .onFailure { error = "Der Store konnte nicht geladen werden (keine Verbindung?)." }
            loading = false
        }
    }
    LaunchedEffect(Unit) { PluginManager.loadCustom(ctx); load() }
    fun install(p: PluginInfo) {
        val a = release?.assets?.get(p.asset) ?: return
        scope.launch {
            busy = p.id; progress = 0f
            val ok = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val f = PluginManager.download(ctx, a.first, p.asset, a.second) { progress = it }
                    try { PluginManager.install(ctx, p.id, f) } finally { f.delete() }
                }.getOrDefault(false)
            }
            busy = null
            if (!ok) android.widget.Toast.makeText(ctx, "Installation fehlgeschlagen.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Plugins sind Zusatzfunktionen. Sie werden hier geladen und direkt in Nothing Island eingebunden, es wird keine zweite App installiert.",
            color = Muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        if (loading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp), color = AppAccent, trackColor = CardBorder)
        error?.let { Text(it, color = AppAccent, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) }
        if (PluginManager.restartNeeded) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).raised(cardShape(24)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Neustart nötig, damit die Änderung wirkt.", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                PillButton("NEU STARTEN", filled = true) { PluginManager.restart(ctx) }
            }
        }
        PluginManager.all().forEach { p ->
            val ver = remember(rev, release) { PluginManager.versionOf(ctx, p.id) }
            val isInstalled = remember(rev) { PluginManager.installed(ctx, p.id) }
            val avail = release?.assets?.get(p.asset)
            val latest = release?.build
            val update = ver != null && latest != null && latest > 0 && ver < latest && avail != null
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().raised(cardShape(26)).padding(18.dp)) {
                Text(p.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(
                    when {
                        p.custom -> "Eigenes Plugin · installiert"
                        !isInstalled -> "Nicht installiert"
                        update -> "Installiert · Update verfügbar"
                        else -> "Installiert · aktuell"
                    },
                    color = if (update) AppAccent else Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp),
                )
                Text(p.description, color = Color(0xFFD0D0D0), fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp))
                if (avail != null) Text("%.1f MB".format(avail.second / 1_000_000f), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                if (busy == p.id) androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), color = AppAccent, trackColor = CardBorder,
                )
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isInstalled) {
                        if (avail != null && busy == null) PillButton("INSTALLIEREN", filled = true, modifier = Modifier.weight(1f)) { install(p) }
                    } else {
                        if (update && busy == null) PillButton("AKTUALISIEREN", filled = true, modifier = Modifier.weight(1f)) { install(p) }
                        PillButton("ÖFFNEN", filled = !update, modifier = Modifier.weight(1f)) { onOpen(p.id) }
                        PillButton("ENTFERNEN", filled = false, modifier = Modifier.weight(1f)) { PluginManager.remove(ctx, p.id) }
                    }
                }
                if (avail == null && !loading && error == null && !isInstalled && !p.custom) {
                    Text("In der neuesten Version ist dieses Plugin nicht enthalten.", color = AppAccent, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PillButton("EIGENES PLUGIN HINZUFÜGEN (APK) …", filled = false, modifier = Modifier.fillMaxWidth()) {
            picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
        }
        Text("Plugins brauchen die gleiche Signatur wie die App. Eigene Plugins werden vor dem Hinzufügen mit einer Warnung bestätigt.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
    }
}

@Composable
private fun BackGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.minDimension
        val sw = w * 0.11f
        drawLine(color, Offset(w * 0.62f, w * 0.2f), Offset(w * 0.32f, w * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, w * 0.5f), Offset(w * 0.62f, w * 0.8f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

/** Kleines Symbol je Bereich der Startseite (aus einfachen Formen gezeichnet). */
@Composable
private fun SecGlyph(index: Int, color: Color, dp: Int = 22) {
    Canvas(Modifier.size(dp.dp)) {
        val w = size.minDimension
        val sw = w * 0.095f
        val st = Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val cr = androidx.compose.ui.geometry.CornerRadius(w * 0.16f)
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(w * x1, w * y1), Offset(w * x2, w * y2), strokeWidth = sw, cap = StrokeCap.Round)
        when (index) {
            0 -> { // Layout: Fläche in Felder geteilt
                drawRoundRect(color, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.8f), cr, style = st)
                ln(0.1f, 0.38f, 0.9f, 0.38f)
                ln(0.42f, 0.38f, 0.42f, 0.9f)
            }
            1 -> { // Verhalten: Glocke
                val bell = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.2f, w * 0.72f); lineTo(w * 0.8f, w * 0.72f)
                    cubicTo(w * 0.7f, w * 0.62f, w * 0.7f, w * 0.46f, w * 0.68f, w * 0.4f)
                    cubicTo(w * 0.64f, w * 0.22f, w * 0.36f, w * 0.22f, w * 0.32f, w * 0.4f)
                    cubicTo(w * 0.3f, w * 0.46f, w * 0.3f, w * 0.62f, w * 0.2f, w * 0.72f); close()
                }
                drawPath(bell, color, style = st)
                ln(0.5f, 0.12f, 0.5f, 0.2f)
                drawArc(color, 20f, 140f, false, Offset(w * 0.4f, w * 0.7f), Size(w * 0.2f, w * 0.2f), style = st)
            }
            2 -> { // Medien: Note
                drawCircle(color, w * 0.14f, Offset(w * 0.3f, w * 0.74f), style = st)
                drawCircle(color, w * 0.14f, Offset(w * 0.74f, w * 0.64f), style = st)
                ln(0.44f, 0.74f, 0.44f, 0.22f)
                ln(0.88f, 0.64f, 0.88f, 0.12f)
                ln(0.44f, 0.22f, 0.88f, 0.12f)
            }
            3 -> { // Gesten: Tipp mit Wellen
                drawCircle(color, w * 0.09f, Offset(w * 0.38f, w * 0.62f))
                drawArc(color, 200f, 290f, false, Offset(w * 0.38f - w * 0.24f, w * 0.62f - w * 0.24f), Size(w * 0.48f, w * 0.48f), style = st)
                drawArc(color, 215f, 260f, false, Offset(w * 0.38f - w * 0.38f, w * 0.62f - w * 0.38f), Size(w * 0.76f, w * 0.76f), style = st)
            }
            4 -> { // Verbindungen: drei Knoten
                ln(0.5f, 0.24f, 0.24f, 0.74f)
                ln(0.5f, 0.24f, 0.76f, 0.74f)
                ln(0.24f, 0.74f, 0.76f, 0.74f)
                drawCircle(Color.Black, w * 0.15f, Offset(w * 0.5f, w * 0.22f)); drawCircle(color, w * 0.15f, Offset(w * 0.5f, w * 0.22f), style = st)
                drawCircle(Color.Black, w * 0.15f, Offset(w * 0.22f, w * 0.76f)); drawCircle(color, w * 0.15f, Offset(w * 0.22f, w * 0.76f), style = st)
                drawCircle(Color.Black, w * 0.15f, Offset(w * 0.78f, w * 0.76f)); drawCircle(color, w * 0.15f, Offset(w * 0.78f, w * 0.76f), style = st)
            }
            5 -> { // Design: Farbpalette
                drawCircle(color, w * 0.4f, Offset(w * 0.5f, w * 0.5f), style = st)
                drawCircle(color, w * 0.07f, Offset(w * 0.34f, w * 0.4f))
                drawCircle(color, w * 0.07f, Offset(w * 0.52f, w * 0.3f))
                drawCircle(color, w * 0.07f, Offset(w * 0.68f, w * 0.44f))
                drawCircle(color, w * 0.07f, Offset(w * 0.36f, w * 0.62f))
            }
            30 -> { // Timer: Uhr
                drawCircle(color, w * 0.38f, Offset(w * 0.5f, w * 0.56f), style = st)
                ln(0.5f, 0.56f, 0.5f, 0.34f)
                ln(0.4f, 0.08f, 0.6f, 0.08f)
            }
            20 -> { // Kacheln: Ring aus drei Segmenten
                for (k in 0..2) drawArc(color, -90f + k * 120f + 14f, 92f, false, Offset(w * 0.12f, w * 0.12f), Size(w * 0.76f, w * 0.76f), style = st)
                drawCircle(color, w * 0.08f, Offset(w * 0.5f, w * 0.5f))
            }
            21 -> { // Aussehen: Tropfen mit Glanz
                val dr = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.5f, w * 0.08f); cubicTo(w * 0.9f, w * 0.5f, w * 0.82f, w * 0.92f, w * 0.5f, w * 0.92f)
                    cubicTo(w * 0.18f, w * 0.92f, w * 0.1f, w * 0.5f, w * 0.5f, w * 0.08f); close()
                }
                drawPath(dr, color, style = st)
                drawArc(color, 100f, 70f, false, Offset(w * 0.3f, w * 0.5f), Size(w * 0.3f, w * 0.3f), style = st)
            }
            22 -> { // Griff: Halbring am Rand mit Fingerpunkt
                ln(0.88f, 0.1f, 0.88f, 0.9f)
                drawArc(color, 90f, 180f, false, Offset(w * 0.44f, w * 0.06f), Size(w * 0.88f, w * 0.88f), style = st)
                drawCircle(color, w * 0.09f, Offset(w * 0.44f, w * 0.5f))
            }
            else -> { // Apps: Raster mit einem runden Feld
                val c = w * 0.1f
                for (ix in 0..1) for (iy in 0..1) {
                    val o = Offset(w * (0.12f + 0.42f * ix), w * (0.12f + 0.42f * iy))
                    if (ix == 1 && iy == 1) drawCircle(color, w * 0.17f, Offset(o.x + w * 0.17f, o.y + w * 0.17f), style = st)
                    else drawRoundRect(color, o, Size(w * 0.34f, w * 0.34f), androidx.compose.ui.geometry.CornerRadius(c), style = st)
                }
            }
        }
    }
}

@Composable
private fun HomeTile(index: Int, sec: Sec, modifier: Modifier, wide: Boolean = false, onClick: () -> Unit) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (down) 0.95f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "tileSc")
    val shape = cardShape(26)
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .raised(shape)
            .then(if (down) Modifier.border(1.dp, AppAccent.copy(alpha = 0.7f), shape) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
      if (wide) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(sec.name, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, maxLines = 1)
            Text(sec.sub, color = Muted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .then(
                    if (AppDesign.nothing) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    else Modifier.background(Color(0xFF0E0E0E))
                        .background(Brush.verticalGradient(listOf(AppAccent.copy(alpha = 0.26f), AppAccent.copy(alpha = 0.04f))))
                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.03f))), CircleShape),
                ),
            contentAlignment = Alignment.Center,
        ) { SecGlyph(index, Color.White) }
      } else {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .then(
                    if (AppDesign.nothing) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    else Modifier.background(Color(0xFF0E0E0E))
                        .background(Brush.verticalGradient(listOf(AppAccent.copy(alpha = 0.26f), AppAccent.copy(alpha = 0.04f))))
                        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.03f))), CircleShape),
                ),
            contentAlignment = Alignment.Center,
        ) { SecGlyph(index, Color.White) }
        Spacer(Modifier.height(18.dp))
        Column {
            Text(sec.name, color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, maxLines = 1)
            Text(sec.sub, color = Muted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
      }
    }
}

@Composable
private fun HomeHero(s: IslandSettings) {
    val shape = cardShape(28)
    val ctx = LocalContext.current
    var alertShot by remember { mutableIntStateOf(0) }
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "heroDot").animateFloat(
        0.35f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(tween(1100), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "heroPulse",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (AppDesign.nothing) Modifier.background(Color(0xFF070707))
                    .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.28f))), shape)
                else Modifier.background(Brush.verticalGradient(listOf(AppAccent.copy(alpha = 0.16f), Color(0xFF0C0C0C))))
                    .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.06f), 0.4f to Color.Transparent))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.03f))), shape),
            )
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MiniIsland(s, pulse, alertShot)
        Spacer(Modifier.height(12.dp))
        Text(
            if (s.islandOn) "ISLAND AKTIV" else "ISLAND AUS",
            color = if (s.islandOn) AppAccent else Muted,
            fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 3.sp,
        )
        Text("Teste live auf deiner echten Island", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroButton(1, "Meldung") { alertShot++; IslandBus.post(previewAlert()) }
            HeroButton(2, "Musik") { DemoPlayer.start(ctx) }
            HeroButton(30, "Timer") {
                val left = 5 * 60_000L
                IslandBus.upsertOngoing(demoTimer(System.currentTimeMillis() + left, left))
            }
        }
    }
}

/** Kleiner Testknopf mit Symbol in der Statuskarte. */
@Composable
private fun HeroButton(glyph: Int, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.bounceClick(onClick).clip(shape)
            .border(1.dp, Color.White.copy(alpha = if (AppDesign.nothing) 0.45f else 0.14f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SecGlyph(glyph, Muted, 14)
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

/** Mini-Island in der Statuskarte: spielt nach, was die Testknöpfe auf der echten Island auslösen. */
@Composable
private fun MiniIsland(s: IslandSettings, pulse: Float, alertShot: Int) {
    val ongoing by IslandBus.ongoing.collectAsState()
    val music = ongoing.firstOrNull { it.key == "demo-music" }
    val timer = ongoing.firstOrNull { it.key == "demo-timer" }
    var showAlert by remember { mutableStateOf(false) }
    LaunchedEffect(alertShot) {
        if (alertShot > 0) { showAlert = true; delay(3000); showAlert = false }
    }
    val mode = when { showAlert -> 1; music != null -> 2; timer != null -> 3; else -> 0 }
    val w by androidx.compose.animation.core.animateDpAsState(
        when (mode) { 1 -> 230.dp; 2, 3 -> 186.dp; else -> 150.dp }, spring(dampingRatio = 0.6f, stiffness = 380f), label = "miniW",
    )
    val h by androidx.compose.animation.core.animateDpAsState(
        if (mode == 1) 56.dp else 36.dp, spring(dampingRatio = 0.6f, stiffness = 380f), label = "miniH",
    )
    val shape = RoundedCornerShape(50)
    // Feste Höhe, damit die Karte beim Aufklappen nicht springt.
    Box(Modifier.fillMaxWidth().height(58.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.width(w).height(h).clip(shape).background(Color.Black)
                .border(1.dp, AppAccent.copy(alpha = if (s.islandOn) 0.55f else 0.15f), shape),
        ) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = { ContentTransform(fadeIn(tween(220, delayMillis = 80)) + scaleIn(tween(220, delayMillis = 80), initialScale = 0.8f), fadeOut(tween(90))) },
                label = "mini",
            ) { m ->
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    when (m) {
                        1 -> {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF222222)), contentAlignment = Alignment.Center) { SecGlyph(1, Color.White, 16) }
                            Column(Modifier.padding(start = 10.dp)) {
                                Text("Vorschau", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text("Neue Meldung", color = Muted, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                        2 -> {
                            val cover = music?.art
                            if (cover != null) androidx.compose.foundation.Image(cover, null, Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)))
                            Spacer(Modifier.weight(1f))
                            MiniBars(music?.playing == true)
                        }
                        3 -> {
                            SecGlyph(30, Color.White, 16)
                            Spacer(Modifier.weight(1f))
                            var now by remember { mutableStateOf(System.currentTimeMillis()) }
                            LaunchedEffect(Unit) { while (true) { delay(250); now = System.currentTimeMillis() } }
                            val base = timer?.chronoBase
                            Text(
                                if (base != null) clock((base - now).coerceAtLeast(0L)) else "Pause",
                                color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                            )
                        }
                        else -> {
                            Spacer(Modifier.weight(1f))
                            Box(Modifier.size(9.dp).clip(CircleShape).background(AppAccent.copy(alpha = if (s.islandOn) pulse else 0.2f)))
                        }
                    }
                }
            }
        }
    }
}

/** Kleiner Equalizer: bewegt sich nur, solange die Musik läuft. */
@Composable
private fun MiniBars(playing: Boolean) {
    var t0 by remember { mutableStateOf(0f) }
    LaunchedEffect(playing) { while (playing) { androidx.compose.runtime.withFrameMillis { t0 = (it % 100_000L) / 1000f } } }
    val color = AppAccent
    Canvas(Modifier.size(20.dp, 16.dp)) {
        val bw = size.width / 7f
        for (i in 0..3) {
            val f = if (playing) 0.3f + 0.7f * kotlin.math.abs(kotlin.math.sin(t0 * (4.1f + i * 1.3f) + i)) else 0.25f
            val bh = size.height * f
            drawRoundRect(color, Offset(i * bw * 2f, (size.height - bh) / 2f), Size(bw, bh), androidx.compose.ui.geometry.CornerRadius(bw / 2f))
        }
    }
}

@Composable
private fun PieHome(s: IslandSettings, onOpen: (Int) -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        Reveal(0) {
            val shape = cardShape(28)
            Column(
                Modifier.fillMaxWidth().clip(shape)
                    .then(
                        if (AppDesign.nothing) Modifier.background(Color(0xFF070707))
                            .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.28f))), shape)
                        else Modifier.background(Brush.verticalGradient(listOf(AppAccent.copy(alpha = 0.16f), Color(0xFF0C0C0C))))
                            .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.06f), 0.4f to Color.Transparent))
                            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.03f))), shape),
                    )
                    ,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth()) {
                    PiePreview(s, framed = false)
                    Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.5f).padding(start = 22.dp)) {
                        Text(
                            if (s.pieOn) "KREISMENÜ\nAKTIV" else "KREISMENÜ\nAUS",
                            color = if (s.pieOn) AppAccent else Muted,
                            fontFamily = FontFamily.Monospace, fontSize = 13.sp, letterSpacing = 3.sp, lineHeight = 20.sp,
                        )
                        Text("Vom Rand ziehen, um es zu öffnen", color = Muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        PIE_SECS.chunked(1).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { c, sec ->
                    val i = r
                    Box(Modifier.weight(1f)) { Reveal(i + 1) { HomeTile(20 + i, sec, Modifier.fillMaxWidth(), wide = true) { onOpen(i) } } }
                }
            }
        }
    }
}

@Composable
private fun HomeTab(s: IslandSettings, onOpen: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Reveal(0) { HomeHero(s) }
        Spacer(Modifier.height(18.dp))
        SECS.chunked(2).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { c, sec ->
                    val i = r * 2 + c
                    // Steht eine Kachel allein in der Reihe (Apps), wird sie eine flache Zeile.
                    Box(Modifier.weight(1f)) { Reveal(i + 1) { HomeTile(i, sec, Modifier.fillMaxWidth(), wide = row.size == 1) { onOpen(i) } } }
                }
            }
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
}

/** Auswahl aus wenigen Möglichkeiten als eine durchgehende Pille; die gewählte gleitet farbig mit. */
@Composable
private fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(50)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).border(1.dp, CardBorder, shape).padding(3.dp)) {
        val segW = maxWidth / options.size
        val x by animateDpAsState(segW * selected, spring(dampingRatio = 0.8f, stiffness = 500f), label = "segX")
        Box(Modifier.offset(x = x).width(segW).height(34.dp).clip(shape).background(Color.White))
        Row {
            options.forEachIndexed { i, name ->
                val fg by animateColorAsState(if (i == selected) Color.Black else Muted, tween(200), label = "segFg")
                Box(Modifier.weight(1f).height(34.dp).clip(shape).clickable { onSelect(i) }, contentAlignment = Alignment.Center) {
                    Text(name, color = fg, fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 0.5.sp, maxLines = 1)
                }
            }
        }
    }
}

/** Lebendige Vorschau des Kreismenüs: die Hervorhebung wandert durch die Kacheln. */
@Composable
private fun PiePreview(s: IslandSettings, framed: Boolean = true) {
    val fromRight = s.pieSide != 0
    val items = remember(s.pieRight, s.pieLeft, s.pieSide) { Pie.items(if (fromRight) s.pieRight else s.pieLeft) }
    val n = items.size.coerceAtLeast(1)
    var hi by remember { mutableIntStateOf(0) }
    LaunchedEffect(n) { while (true) { delay(1300); hi = (hi + 1) % n } }
    val idx by animateFloatAsState(hi.toFloat(), spring(dampingRatio = 0.72f, stiffness = 170f), label = "previewIdx")
    val pctx = androidx.compose.ui.platform.LocalContext.current
    val pal = remember(pctx, s.pieStyle, s.pieColor, s.pieTileColor, s.pieHiColor, s.pieIconColor, s.pieSliderColor) { Pie.palette(pctx) }
    val shape = RoundedCornerShape(24.dp)
    Box(if (framed) Modifier.fillMaxWidth().height(210.dp).clip(shape).border(1.dp, CardBorder, shape).background(Color(0xFF0C0C0C)) else Modifier.fillMaxWidth().height(210.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val sx = if (fromRight) -1f else 1f
            val ax = if (fromRight) size.width else 0f
            val ay = size.height / 2f
            val rr = 92f * d
            val r1 = (rr - s.pieRing * 0.65f * d).coerceAtLeast(24f * d)
            val sw = s.pieSliderW * 0.7f * d
            val pgap = s.pieGap / 10f
            val sr0 = rr + (s.pieSlGap * 0.65f + 3f) * d
            val step = 180f / n
            val fp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            val tilePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            val path = android.graphics.Path()
            drawIntoCanvas { cv ->
                val c = cv.nativeCanvas
                // abdunkelnder Verlauf hinter dem Menü
                val grad = android.graphics.RadialGradient(
                    ax, ay, (sr0 + sw) * 1.8f,
                    intArrayOf(android.graphics.Color.argb(118, 0, 0, 0), android.graphics.Color.argb(84, 0, 0, 0), android.graphics.Color.argb(36, 0, 0, 0), 0),
                    floatArrayOf(0f, 0.2f, 0.56f, 1f), android.graphics.Shader.TileMode.CLAMP,
                )
                val gp = android.graphics.Paint().apply { shader = grad }
                c.drawRect(0f, 0f, size.width, size.height, gp)
                // Regler: Spur dunkel, Füllung hell, Symbol am Anfang
                fun arc(pa: Float, pb: Float, color: Int) {
                    val mid = sr0 + sw / 2f
                    val rect = android.graphics.RectF(ax - mid, ay - mid, ax + mid, ay + mid)
                    fp.style = android.graphics.Paint.Style.STROKE; fp.strokeCap = android.graphics.Paint.Cap.ROUND; fp.strokeWidth = sw; fp.color = color
                    c.drawArc(rect, if (fromRight) 180f - pb else pa, pb - pa, false, fp)
                }
                fun dotted(pa: Float, pb: Float, fa: Float, fb: Float) {
                    val dp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                    for (rw in 0 until 3) {
                        val rad = sr0 + sw * (0.17f + 0.33f * rw)
                        dp.color = android.graphics.Color.argb(60, 255, 255, 255)
                        Pie.dotArc(c, ax, ay, sx, rad, pa, pb, 1.4f * d, 5.2f * d, dp)
                        dp.color = android.graphics.Color.WHITE
                        Pie.dotArc(c, ax, ay, sx, rad, fa, fb, 1.4f * d, 5.2f * d, dp)
                    }
                }
                if (s.pieStyle == 1) {
                    if (s.pieTop in 1..3) dotted(-84f, -6f, -6f, -46f)
                    if (s.pieBottom in 1..3) dotted(84f, 6f, 84f, 46f)
                } else {
                    if (s.pieTop in 1..3) { arc(-84f, -6f, pal[2]); arc(-46f, -6f, pal[5]) }
                    if (s.pieBottom in 1..3) { arc(6f, 84f, pal[2]); arc(46f, 84f, pal[5]) }
                }
                for (i in 0 until n) {
                    val mid = -90f + (i + 0.5f) * step
                    val h = (1f - abs(i - idx)).coerceIn(0f, 1f)
                    Pie.sectorPath(path, ax, ay, sx, r1, rr, mid - step / 2f + pgap, mid + step / 2f - pgap, s.pieCorner * 0.78f * d)
                    tilePaint.style = android.graphics.Paint.Style.FILL
                    tilePaint.color = androidx.core.graphics.ColorUtils.setAlphaComponent(pal[1], (s.pieTileAlpha * 2.55f).toInt().coerceIn(0, 255))
                    c.drawPath(path, tilePaint)
                    if (s.pieStyle == 1) {
                        tilePaint.style = android.graphics.Paint.Style.STROKE
                        tilePaint.strokeWidth = 1f * d
                        tilePaint.color = android.graphics.Color.argb(90, 255, 255, 255)
                        c.drawPath(path, tilePaint)
                        tilePaint.style = android.graphics.Paint.Style.FILL
                    }
                    if (h > 0.02f) {
                        val half = step / 2f - pgap + step / 2f * 0.17f * h
                        Pie.sectorPath(path, ax, ay, sx, r1, rr + 5f * d * h, mid - half, mid + half, s.pieCorner * 0.78f * d)
                        tilePaint.color = androidx.core.graphics.ColorUtils.setAlphaComponent(pal[0], (h * 255).toInt())
                        c.drawPath(path, tilePaint)
                    }
                    val rad = Math.toRadians(mid.toDouble())
                    val rm = (rr + r1) / 2f + 2f * d * h
                    val cx = ax + sx * rm * kotlin.math.cos(rad).toFloat()
                    val cy = ay + rm * kotlin.math.sin(rad).toFloat()
                    items.getOrNull(i)?.icon?.let { bmp ->
                        val z = 20f * d * (1f + 0.12f * h)
                        val ip = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                        if (items[i].tint) ip.colorFilter = android.graphics.PorterDuffColorFilter(Pie.blend(pal[4], pal[3], h), android.graphics.PorterDuff.Mode.SRC_IN)
                        c.drawBitmap(bmp, null, android.graphics.RectF(cx - z / 2, cy - z / 2, cx + z / 2, cy + z / 2), ip)
                    }
                }
                fp.style = android.graphics.Paint.Style.FILL
                fp.color = Pie.blend(pal[1], android.graphics.Color.BLACK, 0.25f)
                c.drawCircle(ax, ay, 36f * d, fp)
            }
        }
        Text(
            items.getOrNull(idx.roundToInt().coerceIn(0, n - 1))?.name?.uppercase() ?: "",
            color = Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 1.sp,
            modifier = Modifier.align(if (fromRight) Alignment.TopStart else Alignment.TopEnd).padding(16.dp),
        )
    }
}
