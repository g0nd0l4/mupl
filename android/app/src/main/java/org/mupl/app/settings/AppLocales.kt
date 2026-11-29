package org.mupl.app.settings

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import org.mupl.app.BuildConfig
import java.util.Locale

/**
 * In-app language choice without AppCompat.
 * - Android 13+: the system's per-app language (LocaleManager); the system stores it and recreates the activity.
 * - Older: the tag is stored in SharedPreferences and applied by wrapping the base context
 *   of the Application and the Activity ([wrap]).
 */
object AppLocales {
    /** BCP 47 tags generated at build time from the values-* folders. */
    val supported: List<String> = BuildConfig.SUPPORTED_LOCALES.toList()

    private const val KEY = "app_locale"

    /** The chosen tag, or null to follow the system language. */
    fun current(context: Context): String? =
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales
                .takeUnless { it.isEmpty }?.get(0)?.toLanguageTag()
        } else {
            prefs(context).getString(KEY, null)
        }

    fun set(activity: Activity, tag: String?) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(activity).edit().apply { if (tag == null) remove(KEY) else putString(KEY, tag) }.commit()
            activity.recreate()
        }
    }

    /** Applies the stored language on Android 12 and older; returns [base] unchanged otherwise. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = prefs(base).getString(KEY, null) ?: return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(tag))
        return base.createConfigurationContext(config)
    }

    /** Name of the language written in that language, e.g. "English", "한국어". */
    fun displayName(tag: String): String {
        val locale = Locale.forLanguageTag(tag)
        return locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(SettingsStore.PREFS, Context.MODE_PRIVATE)

}
