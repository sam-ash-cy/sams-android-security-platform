package sams.security.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One control in a profile. [value] is set only for a control with `options`, and is one of them. */
@Serializable
data class ProfileControl(val id: String, val value: String? = null)

/**
 * A profile file (ADR 0010 Update M6): the controls this phone has hardened and the app's own settings.
 * The field names are a contract: files outlive app versions, so fields are only ever added.
 */
@Serializable
data class Profile(
    val format: String = Profiles.FORMAT,
    val version: Int = Profiles.VERSION,
    val appVersion: String = "",
    val controls: List<ProfileControl> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
)

/** A checked import. Nothing in it has touched the phone yet. */
data class ImportedProfile(
    /** Controls to preview as a bundle, in file order. */
    val bundle: Bundle,
    /** The option each control should be set to, when the file picked one. */
    val choices: Map<String, String>,
    /** App settings to change, already checked against the brand and never weaker than now. */
    val settings: Map<String, String>,
    /** One line per entry that was left out, for the user. */
    val rejected: List<String>,
)

/**
 * Export and import of profiles. An import is untrusted input from another app's storage, so it is size-capped,
 * strictly parsed, and can only ask for hardened values: a profile can never make the phone or the app less safe.
 */
object Profiles {
    const val FORMAT = "hardening-profile"
    const val VERSION = 1
    const val MAX_BYTES = 256 * 1024
    const val MAX_CONTROLS = 1000
    const val MAX_SETTINGS = 50
    const val BUNDLE_ID = "imported-profile"

    private val ID = Regex("^[a-z0-9]+([.-][a-z0-9]+)*$")
    private val json = Json { ignoreUnknownKeys = false; prettyPrint = true; encodeDefaults = true }

    /**
     * App settings a profile carries. The lock settings, background check and notifications are left out: each
     * needs a prompt or permission on the phone, and a longer lock delay would weaken the lock.
     */
    val importableSettings: List<String> = listOf(
        AppSettings.HIDE_IN_RECENTS, AppSettings.BLOCK_SCREENSHOTS, AppSettings.BLOCK_OVERLAYS,
        AppSettings.SHOW_EXPERIMENTAL, AppSettings.SHOW_ADVANCED, AppSettings.AUTO_RESTORE_POINT,
        AppSettings.THEME, AppSettings.ASK_BEFORE_CHANGES, AppSettings.CONFIRM_BEFORE_APPLYING,
        AppSettings.CHECK_EVERY,
    )

    /** Whether the app itself can write [c], so a profile entry for it means something on import. */
    fun canCarry(c: Control): Boolean = when (c.mechanism) {
        is Mechanism.Setting -> c.tier == Tier.WRITE_SECURE_SETTINGS && SettingCommands.unwritableReason(c) == null
        else -> ShellCommands.handles(c) && !ShellCommands.needsApp(c) && DenyList.violation(c) == null
    }

    /**
     * The profile for this phone: every carried control that is hardened now ([passing]), with its current
     * value when the control offers options, plus the importable app settings.
     */
    fun export(
        controls: List<Control>,
        passing: Set<String>,
        current: (String) -> String?,
        settings: (String) -> String,
        appVersion: String,
    ): Profile = Profile(
        appVersion = appVersion,
        controls = controls.filter { it.id in passing && canCarry(it) }.map { c ->
            ProfileControl(c.id, current(c.id)?.takeIf { c.options.isNotEmpty() && it in c.options })
        },
        settings = importableSettings.associateWith(settings),
    )

    fun encode(p: Profile): String = json.encodeToString(Profile.serializer(), p)

    sealed interface Result {
        data class Ok(val profile: ImportedProfile) : Result
        data class Invalid(val reason: String) : Result
    }

    /**
     * Checks [text] against the [available] controls and the app's settings. [currentSetting] is the value in
     * effect now and [locked] says whether the brand fixes a setting. Rejected entries never echo file text
     * that isn't a valid id, so a crafted file can't put arbitrary text on screen or in the log.
     */
    fun import(
        text: String,
        available: Map<String, Control>,
        currentSetting: (String) -> String,
        locked: (String) -> Boolean,
    ): Result {
        if (text.encodeToByteArray().size > MAX_BYTES) return Result.Invalid("The file is too large to be a profile")
        val p = try {
            json.decodeFromString(Profile.serializer(), text)
        } catch (_: Exception) {
            return Result.Invalid("This isn't a profile file")
        }
        if (p.format != FORMAT) return Result.Invalid("This isn't a profile file")
        if (p.version > VERSION) return Result.Invalid("This profile was made by a newer version of the app")
        if (p.controls.size > MAX_CONTROLS) return Result.Invalid("The profile lists too many controls")
        if (p.settings.size > MAX_SETTINGS) return Result.Invalid("The profile lists too many settings")
        val rejected = mutableListOf<String>()
        val ids = mutableListOf<String>()
        val choices = mutableMapOf<String, String>()
        p.controls.forEach { e ->
            val c = available[e.id]
            when {
                !ID.matches(e.id) || e.id.length > 100 -> rejected += "A control id isn't valid"
                e.id in ids -> Unit
                c == null -> rejected += "${e.id}: not on this phone"
                !canCarry(c) -> rejected += "${e.id}: the app can't change it"
                e.value != null && e.value !in c.options -> rejected += "${e.id}: that value isn't one of its choices"
                else -> { ids += e.id; e.value?.let { choices[e.id] = it } }
            }
        }
        val settings = mutableMapOf<String, String>()
        p.settings.forEach { (k, v) ->
            val key = AppSettings.keys[k]
            when {
                k !in importableSettings || key == null -> rejected += if (ID_KEY.matches(k)) "$k: set it in Settings" else "A setting name isn't valid"
                v !in key.values -> rejected += "$k: that value isn't allowed"
                locked(k) -> rejected += "$k: set by your organisation"
                // A profile may turn a protection on, never off.
                key.secure != null && v != key.secure && currentSetting(k) == key.secure -> rejected += "$k: a profile can't turn this off"
                v != currentSetting(k) -> settings[k] = v
            }
        }
        val bundle = Bundle(BUNDLE_ID, "Imported profile", "Controls hardened in the profile you imported.", ids)
        return Result.Ok(ImportedProfile(bundle, choices, settings, rejected))
    }

    private val ID_KEY = Regex("^[a-z_]{1,40}$")
}
