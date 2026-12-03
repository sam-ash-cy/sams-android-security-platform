package hardening.core

import kotlinx.serialization.Serializable

/**
 * A brand's optional `settings` block (ADR 0018): defaults for the app's own settings, settings the user
 * can't change, and rows the page doesn't show. Brands may raise security defaults, never lower them.
 */
@Serializable
data class BrandSettings(
    val defaults: Map<String, String> = emptyMap(),
    val locked: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
)

/**
 * The app's own settings (ADR 0018). Values are strings so the stored form, the brand file and a later
 * export share one format. Key names are stable: they are stored on the phone and appear in brand files.
 */
object AppSettings {
    const val HIDE_IN_RECENTS = "hide_in_recents"
    const val BLOCK_SCREENSHOTS = "block_screenshots"
    const val BLOCK_OVERLAYS = "block_overlays"
    const val SHOW_EXPERIMENTAL = "show_experimental"
    const val AUTO_RESTORE_POINT = "auto_restore_point"
    const val THEME = "theme"
    const val LOCK_APP = "lock_app"
    const val LOCK_AFTER = "lock_after"
    const val ASK_BEFORE_CHANGES = "ask_before_changes"
    const val CONFIRM_BEFORE_APPLYING = "confirm_before_applying"

    /** [LOCK_AFTER] values, in minutes. "0" locks as soon as the app leaves the screen. */
    val LOCK_AFTER_MINUTES = listOf("0", "1", "5", "15")

    /** [secure] is the hardened value for security settings; a brand can't make one weaker than the app's default. */
    data class Key(val default: String, val values: Set<String>, val secure: String? = null)

    private val BOOL = setOf("true", "false")

    val keys: Map<String, Key> = mapOf(
        HIDE_IN_RECENTS to Key("true", BOOL, secure = "true"),
        BLOCK_SCREENSHOTS to Key("false", BOOL, secure = "true"),
        BLOCK_OVERLAYS to Key("true", BOOL, secure = "true"),
        SHOW_EXPERIMENTAL to Key("false", BOOL),
        AUTO_RESTORE_POINT to Key("true", BOOL, secure = "true"),
        THEME to Key("system", setOf("system", "light", "dark")),
        // Off by default: a lock is recommended, never forced (ADR 0018). A brand may turn it on and lock it.
        LOCK_APP to Key("false", BOOL, secure = "true"),
        LOCK_AFTER to Key("1", LOCK_AFTER_MINUTES.toSet()),
        ASK_BEFORE_CHANGES to Key("true", BOOL, secure = "true"),
        CONFIRM_BEFORE_APPLYING to Key("true", BOOL, secure = "true"),
    )

    /** Rows that are not settings; a brand may hide [CLEAR_LOG] but never the [alwaysShown] ones. */
    const val ROW_VERSION = "version"
    const val ROW_NO_TELEMETRY = "no_telemetry"
    const val ROW_RESET = "reset"
    const val ROW_ACCESS = "access"
    const val CLEAR_LOG = "clear_log"
    val alwaysShown = setOf(ROW_VERSION, ROW_NO_TELEMETRY, ROW_RESET, ROW_ACCESS)

    /** Problems with a brand's block; the app ignores a block that has any, and CI rejects it. */
    fun violations(s: BrandSettings): List<String> = buildList {
        s.defaults.forEach { (k, v) ->
            val key = keys[k]
            when {
                key == null -> add("unknown setting $k")
                v !in key.values -> add("$k can't be $v")
                key.secure != null && key.default == key.secure && v != key.secure -> add("$k: a brand can't lower a security default")
            }
        }
        s.locked.filter { it !in keys }.forEach { add("unknown locked setting $it") }
        s.hidden.filter { it !in keys && it != CLEAR_LOG && it !in alwaysShown }.forEach { add("unknown hidden row $it") }
        s.hidden.filter { it in alwaysShown }.forEach { add("row $it can't be hidden") }
        // Locked or hidden, the user can't turn it on, so a security setting must then be on.
        (s.locked + s.hidden).toSet().forEach { k ->
            val key = keys[k] ?: return@forEach
            if (key.secure != null && (s.defaults[k] ?: key.default) != key.secure) add("$k can't be locked or hidden while off")
        }
    }

    /** The value in effect: a locked brand value, else the user's choice, else the brand's default, else the app's. */
    fun effective(name: String, stored: String?, brand: BrandSettings?): String {
        val key = keys.getValue(name)
        val brandValue = brand?.defaults?.get(name)
        if (brand != null && name in brand.locked) return brandValue ?: key.default
        return stored?.takeIf { it in key.values } ?: brandValue ?: key.default
    }
}
