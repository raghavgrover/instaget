package com.instaget.downloader.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * In-app language selection, built on AppCompat's per-app locales: the system setting on
 * Android 13+, and AppCompat's own stored copy (autoStoreLocales in the manifest) below that.
 *
 * Add a language by adding its tag to [SUPPORTED], res/xml/locales_config.xml, a values-xx
 * folder, and a pill in activity_language.xml.
 */
object LocaleManager {

    /** BCP-47 tags, in the order shown on the language screen. */
    val SUPPORTED = listOf("en", "hi", "id", "pt")

    private const val PREFS = "language_prefs"
    private const val KEY_CHOSEN = "language_chosen"
    private const val KEY_TAG = "language_tag"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True once the user has been through the language screen on this install. */
    fun isLanguageChosen(context: Context) = prefs(context).getBoolean(KEY_CHOSEN, false)

    fun markLanguageChosen(context: Context) {
        prefs(context).edit().putBoolean(KEY_CHOSEN, true).apply()
    }

    /** The supported language the UI is currently shown in ("en" when the device uses another). */
    fun currentLanguage(context: Context): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val locale = if (!appLocales.isEmpty) appLocales[0] else context.resources.configuration.locales[0]
        return normalize(locale?.language)
    }

    /** Switches the app language; visible activities are recreated by AppCompat / the system. */
    fun setLanguage(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_TAG, tag).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    /**
     * A context whose resources follow the chosen language. Activities already do; this is for
     * the application context (toasts, notifications, workers), which below Android 13 still
     * follows the device language.
     */
    fun localized(context: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
        val tag = prefs(context).getString(KEY_TAG, null) ?: return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(config)
    }

    // Java reports Indonesian as the legacy code "in" on older Android versions.
    private fun normalize(language: String?): String = when (language) {
        "in", "id" -> "id"
        in SUPPORTED -> language!!
        else -> "en"
    }
}
