package org.mupl.app.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** User settings kept in SharedPreferences ("settings"). Language lives in [AppLocales]. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "") }.getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC, true))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    /** true: save downloaded files as they are; false (default): remux to audio only. */
    private val _keepOriginal = MutableStateFlow(prefs.getBoolean(KEY_KEEP_ORIGINAL, false))
    val keepOriginal: StateFlow<Boolean> = _keepOriginal.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setDynamicColor(on: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC, on).apply()
        _dynamicColor.value = on
    }

    fun setKeepOriginal(on: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_ORIGINAL, on).apply()
        _keepOriginal.value = on
    }

    companion object {
        const val PREFS = "settings"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_KEEP_ORIGINAL = "keep_original"
    }
}
