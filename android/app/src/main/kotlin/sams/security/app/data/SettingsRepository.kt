package sams.security.app.data

import android.content.SharedPreferences
import sams.security.core.AppSettings
import sams.security.core.BrandSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app's own settings (ADR 0018) over app-internal SharedPreferences; no new dependency.
 * [brand] is the brand's `settings` block, already checked: a block with violations is passed as null.
 */
class SettingsRepository(private val prefs: SharedPreferences, val brand: BrandSettings?) {
    private val state = MutableStateFlow(read())

    /** Effective value of every setting, by key. */
    val values: StateFlow<Map<String, String>> = state.asStateFlow()

    fun get(name: String): String = state.value.getValue(name)
    fun isOn(name: String): Boolean = get(name) == "true"
    fun locked(name: String): Boolean = brand?.locked?.contains(name) == true
    fun hidden(row: String): Boolean = brand?.hidden?.contains(row) == true

    /** Ignored for a locked setting or a value the key doesn't allow. */
    fun set(name: String, value: String) {
        val key = AppSettings.keys[name] ?: return
        if (locked(name) || value !in key.values) return
        prefs.edit().putString(name, value).apply()
        state.value = read()
    }

    /** Back to the brand's and the app's defaults. Changes made to the phone are not undone. */
    fun reset() {
        prefs.edit().apply { AppSettings.keys.keys.forEach { remove(it) } }.apply()
        state.value = read()
    }

    private fun read(): Map<String, String> =
        AppSettings.keys.keys.associateWith { AppSettings.effective(it, prefs.getString(it, null), brand) }
}
