package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DenyListTest {
    /** Real `dumpsys sensor_privacy` output from an Android 16 emulator with the mic switch on. */
    private val sensorDump = """
        SENSOR PRIVACY MANAGER STATE (dumpsys sensor_privacy)
        {
          storage_implementation=com.android.server.sensorprivacy.SensorPrivacyStateControllerImpl
          users={
            user_id=0
            sensors={
              sensor=1
              toggles={
                toggle_type=1
                state_type=1
                last_change=3072446
              }
            }
          }
        }
    """.trimIndent()

    @Test fun sensorStateReadsTheDump() {
        assertEquals("blocked", ShellCommands.sensorState(sensorDump, "microphone"))
        assertEquals("allowed", ShellCommands.sensorState(sensorDump, "camera"))
        assertEquals("allowed", ShellCommands.sensorState(sensorDump.replace("state_type=1", "state_type=2"), "microphone"))
        assertEquals("allowed", ShellCommands.sensorState("SENSOR PRIVACY MANAGER STATE (dumpsys sensor_privacy)\n{\n}", "microphone"))
        assertEquals(null, ShellCommands.sensorState("Can't find service: sensor_privacy", "microphone"))
        assertEquals(null, ShellCommands.sensorState(sensorDump, "speaker"))
    }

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
        // Only services the app parses; account or notification dumps would leak personal data.
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("dumpsys", listOf("account"))))
        assertEquals(null, ShellAllowlist.violation(Mechanism.Shell("dumpsys", listOf("sensor_privacy"))))
        assertFailsWith<DeniedException> { DenyList.check(ctl(Mechanism.Shell("pm.disable-user", listOf("com.android.vending")))) }
    }

    @Test fun shellArgvIsTemplatePlusArgs() {
        assertEquals(
            listOf("pm", "disable-user", "--user", "0", "com.facebook.appmanager"),
            ShellAllowlist.argv(Mechanism.Shell("pm.disable-user", listOf("com.facebook.appmanager"))),
        )
    }

    @Test fun appopsWriteForDeniedPackageIsRefused() {
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("appops.set", listOf("com.google.android.gms", "CAMERA", "ignore"))))
        assertNull(ShellAllowlist.violation(Mechanism.Shell("appops.get", listOf("com.google.android.gms", "CAMERA"))))
        assertNotNull(ShellAllowlist.violation(Mechanism.Shell("pm.disable-user", listOf("moe.shizuku.privileged.api"))))
    }

    @Test fun parseAcceptsOnlyAllowlistedArgv() {
        val argv = listOf("cmd", "appops", "set", "com.example.app", "CAMERA", "ignore")
        assertEquals(Mechanism.Shell("appops.set", listOf("com.example.app", "CAMERA", "ignore")), ShellAllowlist.parse(argv))
        listOf(
            listOf("sh", "-c", "reboot"),
            listOf("pm", "uninstall", "com.example.app"),
            listOf("pm", "disable-user", "--user", "0", "com.android.systemui"),
            listOf("cmd", "appops", "set", "com.example.app", "CAMERA", "ignore", "extra"),
            listOf("cmd", "appops", "set", "com.example.app;reboot", "CAMERA", "ignore"),
            listOf("pm", "grant", "com.evil.app", "android.permission.BIND_ACCESSIBILITY_SERVICE"),
        ).forEach { bad -> assertFailsWith<DeniedException>(bad.toString()) { ShellAllowlist.parse(bad) } }
    }

    @Test fun shellTargetsRejectBadAppNames() {
        val c = ctl(Mechanism.AppOp("CAMERA"))
        assertFailsWith<IllegalArgumentException> { ShellCommands.target(c, "not a package") }
        assertFailsWith<DeniedException> { ShellCommands.target(c, "com.android.systemui") }
        assertEquals(ShellTarget(ShellKind.APPOP, "com.example.app", "CAMERA"), ShellCommands.target(c, " com.example.app "))
    }

    @Test fun shellStateParsing() {
        val op = ShellTarget(ShellKind.APPOP, "com.x.y", "CAMERA")
        assertEquals("ignore", ShellCommands.parseState(op, "Uid mode: CAMERA: allow\nCAMERA: ignore; time=+1d", 1))
        assertEquals("default", ShellCommands.parseState(op, "No operations.", 1))
        val perm = ShellTarget(ShellKind.PERMISSION, "com.x.y", "android.permission.CAMERA")
        assertEquals("granted", ShellCommands.parseState(perm, "    android.permission.CAMERA: granted=true, flags=[]", 1))
        assertNull(ShellCommands.parseState(perm, "no such line", 1))
        val net = ShellTarget(ShellKind.NETPOLICY, "com.x.y")
        assertEquals("restricted", ShellCommands.parseState(net, "Restrict background blacklisted UIDs: 10001 10123", 10123))
        assertEquals("allowed", ShellCommands.parseState(net, "Restrict background blacklisted UIDs: 101234", 10123))
        assertEquals(10123, ShellCommands.uid("package:com.x.yz uid:1\npackage:com.x.y uid:10123\n", "com.x.y"))
    }

    @Test fun fallbackIsCheckedToo() {
        val c = ctl(Mechanism.Intent("android.settings.SETTINGS")).copy(fallback = Mechanism.Package("com.android.settings"))
        assertNotNull(DenyList.violation(c))
    }
}
