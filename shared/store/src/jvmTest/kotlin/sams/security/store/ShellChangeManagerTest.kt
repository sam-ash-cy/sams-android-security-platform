package sams.security.store

import sams.security.core.Confidence
import sams.security.core.Control
import sams.security.core.Mechanism
import sams.security.core.Risk
import sams.security.core.ShellAllowlist
import sams.security.core.ShellOutput
import sams.security.core.ShellRunner
import sams.security.core.ShellState
import sams.security.core.Tier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ShellChangeManagerTest {
    /** Fake phone that answers the allowlisted commands the way `pm`, `cmd appops` and `cmd netpolicy` do. */
    private class FakePhone : ShellRunner {
        val installed = mutableMapOf("com.example.app" to 10123, "com.samsung.android.rubin.app" to 10050)
        val disabled = mutableSetOf<String>()
        val appops = mutableMapOf<String, String>()
        val granted = mutableSetOf("com.example.app|android.permission.CAMERA")
        val restricted = mutableSetOf<Int>()
        var ignoreWrites = false
        val runs = mutableListOf<List<String>>()
        /** Sensor id to state_type (1 on, 2 off), as `dumpsys sensor_privacy` prints them on Android 16. */
        val sensors = mutableMapOf<Int, Int>()

        fun sensorDump(): String = buildString {
            append("SENSOR PRIVACY MANAGER STATE (dumpsys sensor_privacy)\n{\n  storage_implementation=x\n")
            if (sensors.isNotEmpty()) {
                append("  users={\n    user_id=0\n    sensors={\n")
                sensors.forEach { (id, st) ->
                    append("      sensor=$id\n      toggles={\n        toggle_type=1\n        state_type=$st\n        last_change=1\n      }\n")
                }
                append("    }\n  }\n")
            }
            append("}\n")
        }

        override fun run(argv: List<String>): ShellOutput {
            val m = ShellAllowlist.parse(argv) // the real executor re-checks too
            runs += argv
            val a = m.args
            fun ok(out: String = "") = ShellOutput(0, out, "")
            if (ShellAllowlist.isWrite(m) && ignoreWrites) return ok()
            return when (m.verb) {
                "pm.list-packages" -> ok(installed[a[0]]?.let { "package:${a[0]} uid:$it\n" } ?: "")
                "pm.list-disabled" -> ok(if (a[0] in disabled) "package:${a[0]}\n" else "")
                "pm.disable-user" -> { disabled += a[0]; ok("Package ${a[0]} new state: disabled-user") }
                "pm.enable" -> { disabled -= a[0]; ok("Package ${a[0]} new state: enabled") }
                "appops.get" -> ok(appops["${a[0]}|${a[1]}"]?.let { "${a[1]}: $it; time=+1d" } ?: "No operations.")
                "appops.set" -> { appops["${a[0]}|${a[1]}"] = a[2]; ok() }
                "package.dump" -> ok(
                    "Packages:\n  User 0: ceDataInode=1\n    runtime permissions:\n" +
                        "      android.permission.CAMERA: granted=${"${a[0]}|android.permission.CAMERA" in granted}, flags=[ USER_SET ]\n",
                )
                "pm.revoke" -> { granted -= "${a[0]}|${a[1]}"; ok() }
                "pm.grant" -> { granted += "${a[0]}|${a[1]}"; ok() }
                "netpolicy.restrict-bg.list" -> ok("Restrict background blacklisted UIDs: ${restricted.joinToString(" ")}")
                "netpolicy.restrict-bg.add" -> { restricted += a[0].toInt(); ok() }
                "netpolicy.restrict-bg.remove" -> { restricted -= a[0].toInt(); ok() }
                "dumpsys" -> ok(sensorDump())
                "sensor_privacy.camera" -> { sensors[2] = 1; ok() }
                "sensor_privacy.microphone" -> { sensors[1] = 1; ok() }
                "sensor_privacy.camera.disable" -> { sensors[2] = 2; ok() }
                "sensor_privacy.microphone.disable" -> { sensors[1] = 2; ok() }
                else -> ShellOutput(1, "", "unsupported")
            }
        }
    }

    private fun control(id: String, m: Mechanism) = Control(
        id = id, title = "T", summary = "S", category = "x", mechanism = m,
        tier = Tier.SHIZUKU, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private val phone = FakePhone()
    private val store = InMemorySnapshotStore()
    private val shell = ShellChangeManager(store, phone, "fp", { 1L })
    private val changes = ChangeManager(store, NoSettings, "fp", shell) { 1L }

    private object NoSettings : sams.security.core.SettingsAccess {
        override fun read(namespace: sams.security.core.Namespace, key: String): String? = null
        override fun run(argv: List<String>) = error("unused")
    }

    @Test
    fun `kill switches turn on, read back and undo`() {
        val cam = control("sensor.camera-kill", Mechanism.Shell("sensor_privacy.camera", emptyList()))
        val mic = control("sensor.mic-kill", Mechanism.Shell("sensor_privacy.microphone", emptyList()))
        phone.sensors[1] = 2 // mic toggled off before, camera never touched
        assertEquals(ChangeResult.Verified("blocked"), changes.apply(cam, null))
        assertEquals(ChangeResult.Verified("blocked"), changes.apply(mic, null))
        assertEquals(mapOf(1 to 1, 2 to 1), phone.sensors.toMap())
        assertEquals("allowed", changes.pending().getValue("sensor.camera-kill").before)
        changes.revertAll().values.forEach { assertEquals(ChangeResult.Verified("allowed"), it) }
        assertEquals(mapOf(1 to 2, 2 to 2), phone.sensors.toMap())
        assertTrue(changes.pending().isEmpty())
    }

    @Test
    fun `kill switch the system ignores is reported rejected`() {
        phone.ignoreWrites = true
        val cam = control("sensor.camera-kill", Mechanism.Shell("sensor_privacy.camera", emptyList()))
        assertIs<ChangeResult.Rejected>(changes.apply(cam, null))
        assertTrue(changes.pending().isEmpty())
    }

    @Test
    fun `debloat disables then undo enables`() {
        val c = control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app"))
        assertEquals(ChangeResult.Verified("disabled"), changes.apply(c, null))
        assertTrue("com.samsung.android.rubin.app" in phone.disabled)
        assertEquals("enabled", changes.pending().getValue("pkg.rubin").before)
        assertEquals(ChangeResult.Verified("enabled"), changes.revert("pkg.rubin"))
        assertTrue(phone.disabled.isEmpty())
        assertTrue(changes.pending().isEmpty())
    }

    @Test
    fun `per-app appop is keyed by app and restores default`() {
        val c = control("perm.overlay", Mechanism.AppOp("SYSTEM_ALERT_WINDOW"))
        assertEquals(ChangeResult.Verified("ignore"), changes.apply(c, "com.example.app"))
        val s = changes.pending().getValue("perm.overlay@com.example.app")
        assertEquals("default", s.before)
        assertEquals("appop", s.namespace)
        assertEquals("com.example.app|SYSTEM_ALERT_WINDOW", s.key)
        assertEquals(ChangeResult.Verified("default"), changes.revert("perm.overlay@com.example.app"))
        assertEquals("default", phone.appops["com.example.app|SYSTEM_ALERT_WINDOW"])
    }

    @Test
    fun `hibernation keeps auto-revoke allowed, never ignore`() {
        // AUTO_REVOKE_PERMISSIONS_IF_UNUSED is protective when allowed; `ignore` would turn it off.
        val c = control("perm.hibernation", Mechanism.AppOp("AUTO_REVOKE_PERMISSIONS_IF_UNUSED")).copy(hardened = "allow")
        phone.appops["com.example.app|AUTO_REVOKE_PERMISSIONS_IF_UNUSED"] = "ignore"
        assertEquals(ChangeResult.Verified("allow"), changes.apply(c, "com.example.app"))
        assertEquals("allow", phone.appops["com.example.app|AUTO_REVOKE_PERMISSIONS_IF_UNUSED"])
        assertEquals(ChangeResult.Verified("ignore"), changes.revert("perm.hibernation@com.example.app"))
    }

    @Test
    fun `permission revoke and regrant`() {
        val c = control("perm.camera", Mechanism.Permission("android.permission.CAMERA"))
        assertEquals(ChangeResult.Verified("revoked"), changes.apply(c, "com.example.app"))
        assertEquals(ChangeResult.Verified("granted"), changes.revert("perm.camera@com.example.app"))
    }

    @Test
    fun `background data uses the app uid`() {
        val c = control("perm.background-data", Mechanism.NetPolicy())
        assertEquals(ChangeResult.Verified("restricted"), changes.apply(c, "com.example.app"))
        assertEquals(setOf(10123), phone.restricted)
        assertEquals(ChangeResult.Verified("allowed"), changes.revert("perm.background-data@com.example.app"))
        assertTrue(phone.restricted.isEmpty())
    }

    @Test
    fun `undo all reverts shell changes`() {
        changes.apply(control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app")), null)
        changes.apply(control("perm.camera", Mechanism.Permission("android.permission.CAMERA")), "com.example.app")
        val results = changes.revertAll()
        assertTrue(results.values.all { it is ChangeResult.Verified }, results.toString())
        assertTrue(phone.disabled.isEmpty())
    }

    @Test
    fun `denied package is never touched`() {
        val c = control("perm.camera", Mechanism.Permission("android.permission.CAMERA"))
        assertIs<ChangeResult.Failed>(changes.apply(c, "com.google.android.gms"))
        assertIs<ChangeResult.Failed>(changes.apply(control("pkg.x", Mechanism.Package("moe.shizuku.privileged.api")), null))
        assertTrue(phone.runs.isEmpty())
    }

    @Test
    fun `bad app name and missing app fail before writing`() {
        val c = control("perm.overlay", Mechanism.AppOp("SYSTEM_ALERT_WINDOW"))
        assertIs<ChangeResult.Failed>(changes.apply(c, "com.example.app; reboot"))
        assertIs<ChangeResult.Failed>(changes.apply(c, null))
        assertIs<ChangeResult.Failed>(changes.apply(c, "com.not.installed"))
        assertTrue(store.history().isEmpty())
    }

    @Test
    fun `appop for an app that doesn't ask for the permission says why`() {
        phone.ignoreWrites = true // Android keeps such an op at default
        val r = changes.apply(control("perm.overlay", Mechanism.AppOp("SYSTEM_ALERT_WINDOW")), "com.example.app")
        assertTrue(r is ChangeResult.Failed && "doesn't ask" in r.reason, r.toString())
        assertTrue(changes.pending().isEmpty())
    }

    @Test
    fun `system that ignores the write is reported as rejected`() {
        phone.ignoreWrites = true
        val r = changes.apply(control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app")), null)
        assertIs<ChangeResult.Rejected>(r)
        assertTrue(changes.pending().isEmpty())
    }

    @Test
    fun `runner failure leaves nothing pending`() {
        val broken = ChangeManager(store, NoSettings, "fp", ShellChangeManager(store, { error("no binder") }, "fp", { 1L })) { 1L }
        val r = broken.apply(control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app")), null)
        assertEquals(ChangeResult.Failed("Shizuku isn't available"), r)
        assertTrue(store.history().isEmpty())
    }

    @Test
    fun `audit read reports package state without writing`() {
        val rubin = control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app"))
        assertEquals(ShellState.Current("enabled"), shell.state(rubin))
        assertEquals(ShellState.NotInstalled, shell.state(control("pkg.gone", Mechanism.Package("com.example.gone"))))
        assertTrue(phone.runs.none { ShellAllowlist.isWrite(ShellAllowlist.parse(it)) })
    }

    @Test
    fun `audit read leaves per-app controls unchecked and reports Shizuku down`() {
        assertEquals(ShellState.NotChecked, shell.state(control("perm.camera", Mechanism.Permission("android.permission.CAMERA"))))
        val down = ShellChangeManager(store, { error("no binder") }, "fp", { 1L })
        assertEquals(ShellState.NotChecked, down.state(control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app"))))
    }

    @Test
    fun `drift check covers Shizuku changes`() {
        val log = InMemoryEventLog()
        val m = ChangeManager(store, NoSettings, "fp", shell, log) { 1L }
        m.apply(control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app")), null)
        assertEquals(0, m.checkDrift())
        phone.disabled.clear() // the user turned the app back on outside this app
        assertEquals(1, m.checkDrift())
        assertEquals(1, log.entries().count { it.title == ChangeManager.DRIFT_TITLE && it.controlId == "pkg.rubin" })
    }

    @Test
    fun `drift check skips Shizuku changes while Shizuku is down`() {
        changes.apply(control("pkg.rubin", Mechanism.Package("com.samsung.android.rubin.app")), null)
        val down = ChangeManager(store, NoSettings, "fp", ShellChangeManager(store, { error("no binder") }, "fp", { 1L })) { 1L }
        phone.disabled.clear()
        assertEquals(0, down.checkDrift())
    }
}
