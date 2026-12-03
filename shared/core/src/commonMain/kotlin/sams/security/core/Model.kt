package sams.security.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Privilege tier needed to change a control (ADR 0006). */
@Serializable
enum class Tier {
    @SerialName("none") NONE,
    @SerialName("write_secure_settings") WRITE_SECURE_SETTINGS,
    @SerialName("shizuku") SHIZUKU,
    @SerialName("settings_ui") SETTINGS_UI,
}

@Serializable
enum class Risk { @SerialName("low") LOW, @SerialName("medium") MEDIUM, @SerialName("high") HIGH }

@Serializable
enum class Confidence {
    @SerialName("verified") VERIFIED,
    @SerialName("partial") PARTIAL,
    @SerialName("unverified") UNVERIFIED,
}

@Serializable
enum class Namespace { @SerialName("global") GLOBAL, @SerialName("secure") SECURE, @SerialName("system") SYSTEM }

/** How a control is read and written (ADR 0005). Catalogue data never carries a raw command. */
@Serializable
sealed interface Mechanism {
    @Serializable @SerialName("setting")
    data class Setting(val namespace: Namespace, val key: String) : Mechanism

    /** [verb] names an entry of the compiled-in allowlist; [args] are validated by regex. */
    @Serializable @SerialName("shell")
    data class Shell(val verb: String, val args: List<String> = emptyList(), val readVerb: String? = null) : Mechanism

    @Serializable @SerialName("appop")
    data class AppOp(val op: String, val pkg: String? = null) : Mechanism

    @Serializable @SerialName("permission")
    data class Permission(val permission: String, val pkg: String? = null) : Mechanism

    @Serializable @SerialName("package")
    data class Package(val pkg: String) : Mechanism

    @Serializable @SerialName("netpolicy")
    data class NetPolicy(val pkg: String? = null) : Mechanism

    @Serializable @SerialName("intent")
    data class Intent(val action: String? = null, val component: String? = null) : Mechanism

    @Serializable @SerialName("info")
    data class Info(val source: String? = null) : Mechanism

    @Serializable @SerialName("domain-list")
    data class DomainList(val list: String) : Mechanism
}

@Serializable
data class Control(
    val id: String,
    val title: String,
    val summary: String,
    val category: String,
    /** Hardware the control needs, as an Android feature name (e.g. "android.hardware.nfc"); without it there's nothing to change. */
    val requires: String? = null,
    val platforms: List<String> = listOf("android"),
    val oem: List<String> = listOf("any"),
    val minOs: Int = 30,
    val maxOs: Int? = null,
    val mechanism: Mechanism,
    val hardened: String? = null,
    /** Value the platform uses when the key is unset, so an unset key can still be scored. */
    val default: String? = null,
    /** Readable names for raw values, e.g. {"0": "Off", "1": "On"}; 0/1 booleans get On/Off without it. */
    val labels: Map<String, String> = emptyMap(),
    /** Unit of a numeric value; "ms" values are shown as durations ("60 seconds"). */
    val unit: String? = null,
    /** Values the user may pick instead of the default hardened value; each must satisfy `hardened`. */
    val options: List<String> = emptyList(),
    val tier: Tier,
    val risk: Risk,
    val breaks: String? = null,
    /** Plain-language explanation: what it is and what the hardened setting changes (ADR 0005). */
    val details: String? = null,
    /** What you gain by hardening it. */
    val pros: List<String> = emptyList(),
    /** What you give up or what may stop working. */
    val cons: List<String> = emptyList(),
    val revert: String = "snapshot",
    val confidence: Confidence,
    val fallback: Mechanism? = null,
    val sources: List<String> = emptyList(),
)

@Serializable
data class ControlFile(val category: String, val title: String, val controls: List<Control>)

@Serializable
data class Bundle(val id: String, val title: String, val summary: String, val controls: List<String>)

@Serializable
data class Brand(
    val id: String,
    val appName: String,
    /** Shorter name under the home-screen icon; null uses [appName]. */
    val launcherName: String? = null,
    val applicationIdSuffix: String = "",
    val hiddenCategories: List<String> = emptyList(),
    val hiddenControls: List<String> = emptyList(),
    val defaultBundle: String = "recommended",
    /** Optional single accent for state, as "#RRGGBB" per theme (ADR 0008, 0009); null keeps the app monochrome. */
    val accent: Accent? = null,
    /** Defaults, locks and hidden rows for the app's own Settings page (ADR 0018). */
    val settings: BrandSettings? = null,
)

@Serializable
data class Accent(val light: String, val dark: String)
