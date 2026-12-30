package dev.nothingisland.pluginapi

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Resources
import android.os.Bundle
import android.view.View

/*
 * Die einzige Schnittstelle zwischen App und Plugin. Sie nutzt nur Android- und Java-Typen, weil das Plugin
 * seine eigene Kotlin-Bibliothek mitbringt (es wird mit einem eigenen ClassLoader geladen).
 */

/** Was die App einem Plugin anbietet. */
interface HostApi {
    /** Ressourcen (Texte, Bilder) aus der Plugin-APK. */
    fun pluginResources(): Resources

    /** Farben der App als ARGB: Hintergrund, Text, Fläche, Text auf Fläche, gedämpfter Text, Akzent, Text auf Akzent, Rahmen. */
    fun colors(): IntArray

    /** Design der App: 0 Modern, 1 Nothing (Punktraster, helle Rahmen, Mono-Schrift). */
    fun design(): Int

    /** Systemleisten in px: [oben, unten]. */
    fun insets(): IntArray

    /** Plugin-Bildschirm verlassen. */
    fun close()

    fun toast(message: String)

    /** Eigener, privater Speicher des Plugins. */
    fun prefs(): SharedPreferences

    /** Funktionen, die die App ausführen kann (Schlüssel und Namen, gleich lang): Schnellpanel, Taschenlampe, Notiz, Rechner ... */
    fun actionKeys(): Array<String>
    fun actionNames(): Array<String>

    /** Startbare Apps (Schlüssel "app:Paketname" und Namen, gleich lang). */
    fun appKeys(): Array<String>
    fun appNames(): Array<String>

    /** Führt eine Funktion aus (Schlüssel aus [actionKeys] oder [appKeys]). */
    fun runAction(key: String)

    /** Name zu einem Schlüssel oder null. */
    fun actionName(key: String): String?

    /** Kurz vibrieren. */
    fun vibrate(ms: Long)

    /** Ist der Barrierefreiheits-Dienst der App an? Nur dann kommen Tasten an. */
    fun keysAvailable(): Boolean
}

/** Wird vom Plugin umgesetzt; die App erzeugt es per Reflection. */
interface PluginEntry {
    fun attach(app: Context, host: HostApi)

    /** Bildschirm des Plugins. */
    fun createView(context: Context): View
    fun disposeView(view: View)

    /** Zurück-Taste: true, wenn das Plugin sie selbst behandelt hat. */
    fun onBack(): Boolean

    /**
     * Eine Hardware-Taste kam an (action: 0 = runter, 1 = hoch). true = die Taste ist verbraucht und geht nicht ans System.
     * Läuft auf dem Hauptthread und muss schnell zurückkehren.
     */
    fun onKey(keyCode: Int, scanCode: Int, action: Int, repeat: Int, eventTime: Long): Boolean

    /** Anfrage der App. */
    fun onRequest(extras: Bundle)
}
