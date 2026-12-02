package hardening.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DenyListTest {
    private fun ctl(m: Mechanism) = Control(
        id = "t.x", title = "t", summary = "s", category = "c", mechanism = m,
        tier = Tier.SHIZUKU, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    @Test fun deniedPackagesAndPrefixes() {
        assertNotNull(DenyList.violation(Mechanism.Package("com.samsung.android.fmm")))
        assertNotNull(DenyList.violation(Mechanism.Package("com.samsung.android.knox.containercore")))
        assertNotNull(DenyList.violation(Mechanism.Permission("android.permission.CAMERA", "com.google.android.gms")))
        assertNull(DenyList.violation(Mechanism.Package("com.facebook.appmanager")))
    }

    @Test fun deniedKeys() {
        listOf("device_provisioned", "hidden_api_policy_p_apps", "wifi_on", "adb_enabled").forEach {
            assertNotNull(DenyList.violation(Mechanism.Setting(Namespace.GLOBAL, it)), it)
        }
        assertNull(DenyList.violation(Mechanism.Setting(Namespace.GLOBAL, "adb_wifi_enabled")))
    }

    @Test fun neverGrantAccessibilityOrListener() {
        assertNotNull(DenyList.violation(Mechanism.Permission("android.permission.BIND_ACCESSIBILITY_SERVICE")))
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("pm.grant", listOf("com.evil.app", "android.permission.BIND_ACCESSIBILITY_SERVICE"))))
    }

    @Test fun shellRejectsUnknownVerbsAndInjection() {
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("pm.uninstall", listOf("com.x.y"))))
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("settings.put", listOf("global", "k", "1; reboot"))))
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("settings.put", listOf("global", "wifi_on", "0"))))
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("pm.disable-user", listOf("com.android.systemui"))))
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("dumpsys", listOf("a b"))))
        assertFailsWith<DeniedException> { DenyList.check(ctl(Mechanism.Shell("pm.disable-user", listOf("com.android.vending")))) }
    }

    @Test fun shellArgvIsTemplatePlusArgs() {
        assertEquals(
            listOf("pm", "disable-user", "--user", "0", "com.facebook.appmanager"),
            ShellAllowlist.argv(Mechanism.Shell("pm.disable-user", listOf("com.facebook.appmanager"))),
        )
    }

    @Test fun fallbackIsCheckedToo() {
        val c = ctl(Mechanism.Intent("android.settings.SETTINGS")).copy(fallback = Mechanism.Package("com.android.settings"))
        assertNotNull(DenyList.violation(c))
    }
}
