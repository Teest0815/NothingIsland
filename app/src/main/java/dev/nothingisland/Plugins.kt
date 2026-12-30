package dev.nothingisland

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dalvik.system.DexClassLoader
import dev.nothingisland.pluginapi.HostApi
import dev.nothingisland.pluginapi.PluginEntry
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Ein Plugin ist Zusatzcode (eine APK, die nie installiert wird), den die App in ihren eigenen Prozess lädt. */
class PluginInfo(
    val id: String, val name: String, val description: String,
    val pkg: String, val asset: String, val entryClass: String,
    /** vom Nutzer aus einer eigenen APK hinzugefügt (nicht von uns signiert) */
    val custom: Boolean = false,
)

val PLUGINS: List<PluginInfo> = listOf(
    PluginInfo(
        "essential", "Essential-Taste",
        "Belegt die Essential-Taste des Nothing Phone neu: Tippen, Doppeltippen und Halten starten Funktionen der Island " +
            "(Schnellpanel, Taschenlampe, Notiz, Rechner …), Systemfunktionen oder beliebige Apps. Braucht die Barrierefreiheit von Nothing Island.",
        "dev.nothingisland.plugin.essential", "Plugin-Essential.apk", "dev.nothingisland.plugin.essential.Entry",
    ),
)

/** Plugin-Klassen zuerst laden, außer System und gemeinsame Schnittstelle: Die gehören der App. */
class PluginClassLoader(apk: String, optDir: String, parent: ClassLoader) : DexClassLoader(apk, optDir, null, parent) {
    private val shared = arrayOf("java.", "javax.", "android.", "dalvik.", "libcore.", "sun.", "dev.nothingisland.pluginapi.")

    override fun loadClass(name: String, resolve: Boolean): Class<*> {
        if (shared.any { name.startsWith(it) }) return super.loadClass(name, resolve)
        synchronized(this) {
            findLoadedClass(name)?.let { return it }
            try { return findClass(name) } catch (_: ClassNotFoundException) { }
            return super.loadClass(name, resolve)
        }
    }
}

private class Loaded(val entry: PluginEntry, val version: Int)

object PluginManager {
    /** Zählt hoch, wenn Plugins installiert oder entfernt werden, damit Listen sich aktualisieren. */
    var rev by mutableIntStateOf(0)
    var restartNeeded by mutableStateOf(false)
    var closeAction: (() -> Unit)? = null
    val customList = mutableStateListOf<PluginInfo>()

    private val loaded = HashMap<String, Loaded>()
    private val failed = HashSet<String>()

    const val META_ENTRY = "nothingisland.plugin.entry"
    const val META_NAME = "nothingisland.plugin.name"
    const val META_DESC = "nothingisland.plugin.description"
    private const val SEP = "\u0001"

    private fun dir(ctx: Context) = File(ctx.filesDir, "plugins").apply { mkdirs() }
    fun fileOf(ctx: Context, id: String) = File(dir(ctx), "$id.apk")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("plugins", Context.MODE_PRIVATE)

    /** Plugins laufen nur im Entwicklermodus. */
    fun enabled() = IslandBus.settings.value.devMode

    fun all(): List<PluginInfo> = PLUGINS + customList
    fun info(id: String) = all().firstOrNull { it.id == id }

    fun loadCustom(ctx: Context) {
        customList.clear()
        for (line in prefs(ctx).getStringSet("custom", emptySet()).orEmpty().sorted()) {
            val f = line.split(SEP)
            if (f.size < 4) continue
            if (!File(ctx.filesDir, "plugins/${f[0]}.apk").exists()) continue
            customList.add(PluginInfo(f[0], f[1], f[2], f[0], "", f[3], custom = true))
        }
    }

    private fun saveCustom(ctx: Context) {
        prefs(ctx).edit().putStringSet("custom", customList.map { listOf(it.id, it.name, it.description, it.entryClass).joinToString(SEP) }.toSet()).apply()
    }

    /** Lädt alle installierten Plugins (z. B. beim Start des Dienstes), damit sie Tasten bekommen. */
    fun loadAll(ctx: Context) {
        if (!enabled()) return
        loadCustom(ctx)
        for (p in all()) if (fileOf(ctx, p.id).exists()) entry(ctx, p.id)
    }

    /** Eine Taste an die geladenen Plugins weitergeben. true = ein Plugin hat sie verbraucht. */
    fun dispatchKey(ev: KeyEvent): Boolean {
        if (!enabled()) return false
        var consumed = false
        for (l in loaded.values.toList()) {
            val r = runCatching { l.entry.onKey(ev.keyCode, ev.scanCode, ev.action, ev.repeatCount, ev.eventTime) }.getOrDefault(false)
            consumed = consumed || r
        }
        return consumed
    }

    @Suppress("DEPRECATION")
    private fun signers(pi: android.content.pm.PackageInfo) = pi.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()

    /** Eigene APK aus dem Speicher hinzufügen. null = geklappt, sonst der Grund. */
    @Suppress("DEPRECATION")
    fun installCustom(ctx: Context, src: File): String? {
        val pm = ctx.packageManager
        val pi = pm.getPackageArchiveInfo(src.path, PackageManager.GET_META_DATA) ?: return "Das ist keine gültige APK-Datei."
        val pkg = pi.packageName
        if (pkg == ctx.packageName || PLUGINS.any { it.pkg == pkg }) return "Dieser Paketname ist reserviert."
        val ai = pi.applicationInfo ?: return "Die APK enthält keine Anwendungsdaten."
        val entry = ai.metaData?.getString(META_ENTRY) ?: return "In der APK fehlt der Eintrag $META_ENTRY im Manifest."
        ai.sourceDir = src.path; ai.publicSourceDir = src.path
        val name = ai.metaData?.getString(META_NAME) ?: runCatching { ai.loadLabel(pm).toString() }.getOrNull() ?: pkg
        val desc = ai.metaData?.getString(META_DESC) ?: "Eigenes Plugin ($pkg)"
        val target = fileOf(ctx, pkg)
        if (target.exists()) { target.setWritable(true); target.delete() }
        src.copyTo(target, overwrite = true)
        target.setReadOnly()
        customList.removeAll { it.id == pkg }
        customList.add(PluginInfo(pkg, name, desc, pkg, "", entry, custom = true))
        saveCustom(ctx)
        if (isLoaded(pkg)) restartNeeded = true else failed.remove(pkg)
        rev++
        return null
    }

    /** Version einer gültigen Plugin-APK, sonst null (fehlt, falscher Paketname oder nicht mit dem Schlüssel der App signiert). */
    @Suppress("DEPRECATION")
    fun verify(ctx: Context, f: File, p: PluginInfo): Int? = runCatching {
        val pm = ctx.packageManager
        val pi = pm.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNING_CERTIFICATES) ?: return null
        if (pi.packageName != p.pkg) return null
        if (p.custom) return pi.longVersionCode.toInt()
        val own = pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val a = signers(pi); val b = signers(own)
        if (a.isEmpty() || a != b) return null
        pi.longVersionCode.toInt()
    }.getOrNull()

    fun versionOf(ctx: Context, id: String): Int? {
        val p = info(id) ?: return null
        val f = fileOf(ctx, id)
        if (!f.exists()) return null
        loaded[id]?.let { if (it.version > 0) return it.version }
        return verify(ctx, f, p)
    }

    fun installed(ctx: Context, id: String) = fileOf(ctx, id).exists()
    fun isLoaded(id: String) = loaded.containsKey(id)

    fun entry(ctx: Context, id: String): PluginEntry? {
        if (!enabled()) return null
        loaded[id]?.let { return it.entry }
        if (id in failed) return null
        val p = info(id) ?: return null
        val f = fileOf(ctx, id)
        val v = verify(ctx, f, p)
        if (v == null) { failed.add(id); return null }
        return runCatching {
            val app = ctx.applicationContext
            val res = app.packageManager.getPackageArchiveInfo(f.path, 0)!!.applicationInfo!!.also {
                it.sourceDir = f.path; it.publicSourceDir = f.path
            }.let { app.packageManager.getResourcesForApplication(it) }
            res.updateConfiguration(app.resources.configuration, app.resources.displayMetrics)
            val opt = File(app.codeCacheDir, "plugin-$id").apply { mkdirs() }
            val cl = PluginClassLoader(f.path, opt.path, PluginManager::class.java.classLoader!!)
            val e = cl.loadClass(p.entryClass).getDeclaredConstructor().newInstance() as PluginEntry
            e.attach(app, HostImpl(app, id, res))
            loaded[id] = Loaded(e, v)
            e
        }.onFailure { failed.add(id) }.getOrNull()
    }

    fun install(ctx: Context, id: String, downloaded: File): Boolean {
        val p = info(id) ?: return false
        if (verify(ctx, downloaded, p) == null) return false
        val target = fileOf(ctx, id)
        if (target.exists()) { target.setWritable(true); target.delete() }
        downloaded.copyTo(target, overwrite = true)
        target.setReadOnly() // Android 14+ lädt keinen beschreibbaren Code
        if (isLoaded(id)) restartNeeded = true else { failed.remove(id); entry(ctx, id) }
        rev++
        return true
    }

    fun remove(ctx: Context, id: String) {
        val f = fileOf(ctx, id)
        f.setWritable(true); f.delete()
        File(ctx.codeCacheDir, "plugin-$id").deleteRecursively()
        if (isLoaded(id)) restartNeeded = true
        failed.remove(id)
        if (customList.removeAll { it.id == id }) saveCustom(ctx)
        rev++
    }

    fun restart(ctx: Context) {
        val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (i != null) {
            val pi = android.app.PendingIntent.getActivity(ctx, 0, i, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_CANCEL_CURRENT)
            ctx.getSystemService(android.app.AlarmManager::class.java).set(android.app.AlarmManager.RTC, System.currentTimeMillis() + 300, pi)
        }
        Runtime.getRuntime().exit(0)
    }

    // ---------------------------------------------------------------- Store (GitHub-Release "latest")

    class Release(val build: Int, val assets: Map<String, Pair<String, Long>>)

    /** Blockiert (Netzwerk): nur im Hintergrund aufrufen. */
    fun fetchRelease(): Release {
        val c = URL("https://api.github.com/repos/Teest0815/NothingIsland/releases/latest").openConnection() as HttpURLConnection
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.connectTimeout = 8000; c.readTimeout = 10000
        if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
        val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val build = Regex("""v\d+\.(\d+)""").find(j.optString("name"))?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val arr = j.getJSONArray("assets")
        val map = HashMap<String, Pair<String, Long>>()
        for (i in 0 until arr.length()) {
            val a = arr.getJSONObject(i)
            map[a.getString("name")] = a.getString("browser_download_url") to a.optLong("size")
        }
        return Release(build, map)
    }

    fun download(ctx: Context, url: String, name: String, size: Long, onProgress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "plugin-dl").apply { mkdirs() }
        val out = File(dir, name)
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000
        val total = (if (c.contentLengthLong > 0) c.contentLengthLong else size).coerceAtLeast(1)
        c.inputStream.use { inp ->
            out.outputStream().use { o ->
                val buf = ByteArray(65536); var done = 0L
                while (true) {
                    val r = inp.read(buf); if (r < 0) break
                    o.write(buf, 0, r); done += r
                    onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        return out
    }
}

/** Was die App einem Plugin anbietet. */
private class HostImpl(private val app: Context, private val id: String, private val res: Resources) : HostApi {
    private val ui = Handler(Looper.getMainLooper())
    private val apps: List<Pair<String, String>> by lazy {
        val pm = app.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(i, 0)
            .map { "app:${it.activityInfo.packageName}" to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    override fun pluginResources(): Resources = res

    override fun design(): Int = IslandBus.settings.value.appDesign

    override fun colors(): IntArray = if (design() == 1) intArrayOf(
        0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF070707.toInt(), 0xFFFFFFFF.toInt(), 0xFFB4B4B4.toInt(),
        0xFFE8E8E8.toInt(), 0xFF000000.toInt(), 0xD9FFFFFF.toInt(),
    ) else intArrayOf(
        0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A1A1A.toInt(), 0xFFFFFFFF.toInt(), 0xFFB4B4B4.toInt(),
        IslandTheme.accentOn(Color.Black).toArgb(), IslandTheme.onAccent.toArgb(), 0xFF303030.toInt(),
    )

    override fun insets(): IntArray = intArrayOf(0, 0)
    override fun close() { PluginManager.closeAction?.invoke() }
    override fun toast(message: String) { ui.post { android.widget.Toast.makeText(app, message, android.widget.Toast.LENGTH_SHORT).show() } }
    override fun prefs(): SharedPreferences = app.getSharedPreferences("plugin_$id", Context.MODE_PRIVATE)

    override fun actionKeys(): Array<String> = (listOf("panel") + QuickActions.tiles.map { it.key }).toTypedArray()
    override fun actionNames(): Array<String> = (listOf("Schnellpanel öffnen") + QuickActions.tiles.map { it.name }).toTypedArray()
    override fun appKeys(): Array<String> = apps.map { it.first }.toTypedArray()
    override fun appNames(): Array<String> = apps.map { it.second }.toTypedArray()

    override fun runAction(key: String) { ui.post { runCatching { QuickActions.runAction(app, key) } } }

    override fun actionName(key: String): String? = when {
        key == "panel" -> "Schnellpanel öffnen"
        key.startsWith("app:") -> apps.firstOrNull { it.first == key }?.second
        else -> QuickActions.tile(key)?.name
    }

    @Suppress("DEPRECATION")
    override fun vibrate(ms: Long) {
        runCatching {
            val v = app.getSystemService(Vibrator::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) else v.vibrate(ms)
        }
    }

    override fun keysAvailable(): Boolean = IslandBus.a11yService != null
}
