package sams.security.core

/**
 * Hard deny list (ADR 0010). Enforced in code; overrides catalogue and brand.
 * Every executor must call [DenyList.check] before a write.
 */
object DenyList {
    /** Packages, or package prefixes ending in '.', that must never be disabled or have permissions revoked. */
    val packages: Set<String> = setOf(
        // Lock and Knox
        "com.samsung.android.kgclient", "com.samsung.android.knox.", "com.samsung.knox.",
        "com.samsung.android.ucs.agent.boot", "com.samsung.android.rampart",
        // Security and recovery
        "com.samsung.android.sm.devicesecurity", "com.samsung.android.fmm",
        // Updates
        "com.wssyncmldm", "com.sec.android.soagent", "com.google.android.configupdater",
        // System and setup
        "com.android.systemui", "com.android.settings", "com.google.android.setupwizard",
        "com.sec.android.app.SecSetupWizard", "com.samsung.android.app.setupwizard", "android",
        // Google and accounts
        "com.android.vending", "com.google.android.gms", "com.google.android.gsf",
        "com.osp.app.signin",
        // Telephony and IMS
        "com.android.phone", "com.android.providers.telephony", "com.sec.imsservice", "com.sec.ims",
        "com.samsung.android.ims",
        // Connectivity and input
        "com.samsung.android.softap.resources", "com.samsung.android.nsflp2",
        "com.samsung.android.honeyboard",
        // Crash-loop when disabled
        "com.sec.android.diagmonagent", "com.samsung.android.scpm",
        // Shizuku itself: disabling it would drop the app's own access mid-change.
        "moe.shizuku.privileged.api",
    )

    /** Settings keys, or prefixes ending in '*', that must never be written. */
    val settingKeys: Set<String> = setOf(
        "device_provisioned", "user_setup_complete", "secure_frp_mode", "hidden_api_policy*",
        "package_verifier_enable", "verifier_verify_adb_installs", "package_verifier_user_consent",
        "upload_apk_enable", "wifi_on", "bluetooth_on", "airplane_mode_on",
        "adb_enabled", "enabled_accessibility_services", "enabled_notification_listeners",
    )

    /** App-ops and permissions whose grant would bypass restricted-settings protection. */
    val forbiddenGrants: Set<String> = setOf(
        "BIND_ACCESSIBILITY_SERVICE", "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "BIND_NOTIFICATION_LISTENER_SERVICE", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
    )

    fun isPackageDenied(pkg: String): Boolean =
        packages.any { if (it.endsWith(".")) pkg.startsWith(it) else pkg == it }

    fun isKeyDenied(key: String): Boolean =
        settingKeys.any { if (it.endsWith("*")) key.startsWith(it.dropLast(1)) else key == it }

    /** Returns a reason when [control] touches the deny list, or null when it is allowed. */
    fun violation(control: Control): String? = violation(control.mechanism)
        ?: control.fallback?.let { violation(it) }

    fun violation(m: Mechanism): String? = when (m) {
        is Mechanism.Setting -> if (isKeyDenied(m.key)) "setting key ${m.key} is denied" else null
        is Mechanism.Package -> if (isPackageDenied(m.pkg)) "package ${m.pkg} is denied" else null
        is Mechanism.Permission -> when {
            m.permission in forbiddenGrants -> "permission ${m.permission} is denied"
            m.pkg != null && isPackageDenied(m.pkg) -> "package ${m.pkg} is denied"
            else -> null
        }
        is Mechanism.AppOp -> if (m.pkg != null && isPackageDenied(m.pkg)) "package ${m.pkg} is denied" else null
        is Mechanism.NetPolicy -> if (m.pkg != null && isPackageDenied(m.pkg)) "package ${m.pkg} is denied" else null
        is Mechanism.Shell -> ShellAllowlist.violation(m)
        is Mechanism.Intent, is Mechanism.Info, is Mechanism.DomainList -> null
    }

    fun check(control: Control) {
        violation(control)?.let { throw DeniedException("${control.id}: $it") }
    }
}

class DeniedException(message: String) : SecurityException(message)
