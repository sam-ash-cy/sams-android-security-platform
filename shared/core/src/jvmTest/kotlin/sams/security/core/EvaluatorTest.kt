package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluatorTest {
    private class Fake(val settings: Map<String, String> = emptyMap(), val facts: Map<String, String> = emptyMap()) : StateSource {
        override fun setting(namespace: Namespace, key: String) = settings["${namespace.name.lowercase()}:$key"]
        override fun fact(name: String) = facts[name]
    }

    private fun control(m: Mechanism, hardened: String? = "0", default: String? = null) = Control(
        id = "t.c", title = "T", summary = "S", category = "x", mechanism = m, hardened = hardened, default = default,
        tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private val adbWifi = Mechanism.Setting(Namespace.GLOBAL, "adb_wifi_enabled")

    @Test fun passWhenValueMatches() =
        assertEquals(Status.PASS, Evaluator.evaluate(control(adbWifi), Fake(mapOf("global:adb_wifi_enabled" to "0"))).status)

    @Test fun failWhenValueDiffers() =
        assertEquals(Status.FAIL, Evaluator.evaluate(control(adbWifi), Fake(mapOf("global:adb_wifi_enabled" to "1"))).status)

    @Test fun domainListSaysToExportNotToPickAnApp() {
        val f = Evaluator.evaluate(control(Mechanism.DomainList("l"), hardened = null), Fake())
        assertEquals(Status.MANUAL, f.status)
        assertFalse("package name" in f.reason)
    }

    @Test fun unsetWithoutDefaultIsNotUnknown() {
        assertEquals(Status.FAIL, Evaluator.evaluate(control(adbWifi), Fake()).status)
        assertEquals(Status.PASS, Evaluator.evaluate(control(adbWifi, hardened = ""), Fake()).status)
        assertEquals(Status.INFO, Evaluator.evaluate(control(adbWifi, hardened = null), Fake()).status)
    }

    @Test fun defaultScoresUnsetKey() =
        assertEquals(Status.FAIL, Evaluator.evaluate(control(adbWifi, default = "1"), Fake()).status)

    @Test fun securityExceptionIsUnknown() {
        val throwing = object : StateSource {
            override fun setting(namespace: Namespace, key: String): String? = throw SecurityException("hidden")
            override fun fact(name: String): String? = null
        }
        assertEquals(Status.UNKNOWN, Evaluator.evaluate(control(adbWifi), throwing).status)
    }

    @Test fun auditOnlyIsInfo() {
        val f = Evaluator.evaluate(control(adbWifi, hardened = null), Fake(mapOf("global:adb_wifi_enabled" to "1")))
        assertEquals(Status.INFO, f.status); assertEquals("1", f.value)
    }

    @Test fun infoSettingSourceReadsKey() {
        val c = control(Mechanism.Info("setting:global:adb_enabled"))
        assertEquals(Status.FAIL, Evaluator.evaluate(c, Fake(mapOf("global:adb_enabled" to "1"))).status)
    }

    @Test fun infoFactSource() {
        val c = control(Mechanism.Info("build:security_patch_age_days"), hardened = "<=90")
        assertEquals(Status.PASS, Evaluator.evaluate(c, Fake(facts = mapOf("build:security_patch_age_days" to "30"))).status)
    }

    @Test fun missingHardwareIsNotAvailable() {
        val nfc = control(Mechanism.Intent("android.settings.NFC_SETTINGS")).copy(requires = "android.hardware.nfc")
        fun source(has: Boolean?) = object : StateSource {
            override fun setting(namespace: Namespace, key: String): String? = null
            override fun fact(name: String): String? = null
            override fun hasFeature(name: String) = has
        }
        assertEquals(Evaluator.NO_HARDWARE, Evaluator.evaluate(nfc, source(false)).reason)
        assertEquals(Status.INFO, Evaluator.evaluate(nfc, source(false)).status)
        // Present, or the platform can't tell: evaluated as usual.
        assertEquals(Status.MANUAL, Evaluator.evaluate(nfc, source(true)).status)
        assertEquals(Status.MANUAL, Evaluator.evaluate(nfc, source(null)).status)
    }

    @Test fun intentAndPerAppAreManual() {
        assertEquals(Status.MANUAL, Evaluator.evaluate(control(Mechanism.Intent("android.settings.SECURITY_SETTINGS")), Fake()).status)
        assertEquals(Status.MANUAL, Evaluator.evaluate(control(Mechanism.AppOp("GET_USAGE_STATS")), Fake()).status)
    }

    @Test fun securityExceptionIgnoresDefault() {
        val throwing = object : StateSource {
            override fun setting(namespace: Namespace, key: String): String? = throw SecurityException("hidden")
            override fun fact(name: String): String? = null
        }
        assertEquals(Status.UNKNOWN, Evaluator.evaluate(control(adbWifi, default = "0"), throwing).status)
    }

    @Test fun matchGrammar() {
        assertTrue(Evaluator.matches("<=5000", "5000")); assertFalse(Evaluator.matches("<=5000", "5001"))
        assertTrue(Evaluator.matches(">=1", "3")); assertFalse(Evaluator.matches("<=5", "abc"))
        assertTrue(Evaluator.matches("off|opportunistic", "off")); assertTrue(Evaluator.matches("|:0", ""))
        assertFalse(Evaluator.matches("|:0", "proxy:8080"))
    }

    @Test fun scoreCountsOnlyPassAndFail() {
        val s = Evaluator.score(listOf(
            Evaluator.evaluate(control(adbWifi), Fake(mapOf("global:adb_wifi_enabled" to "0"))),
            Evaluator.evaluate(control(adbWifi), Fake(mapOf("global:adb_wifi_enabled" to "1"))),
            Evaluator.evaluate(control(Mechanism.Info("build:security_patch_age_days")), Fake()),
        ))
        assertEquals(50, s.percent); assertEquals(1, s.unknown)
        assertNull(Evaluator.score(emptyList()).percent)
    }

    private fun shellSource(state: ShellState) = object : StateSource {
        override fun setting(namespace: Namespace, key: String): String? = null
        override fun fact(name: String): String? = null
        override fun shellState(c: Control) = state
    }

    private val rubin = control(Mechanism.Package("com.samsung.android.rubin.app"), hardened = null)

    @Test fun packageScoredFromShizukuRead() {
        assertEquals(Status.PASS, Evaluator.evaluate(rubin, shellSource(ShellState.Current("disabled"))).status)
        assertEquals(Status.FAIL, Evaluator.evaluate(rubin, shellSource(ShellState.Current("enabled"))).status)
        assertEquals(Status.PASS, Evaluator.evaluate(rubin, shellSource(ShellState.NotInstalled)).status)
        assertEquals(Status.UNKNOWN, Evaluator.evaluate(rubin, shellSource(ShellState.Unreadable("x"))).status)
    }

    @Test fun shizukuDownIsNotCheckedNotScored() {
        val f = Evaluator.evaluate(rubin, Fake())
        assertEquals(Status.MANUAL, f.status)
        assertEquals(Evaluator.SHIZUKU_DOWN, f.reason)
    }

    @Test fun killSwitchIsReportedNotScored() {
        val cam = control(Mechanism.Shell("sensor_privacy.camera", emptyList()), hardened = null)
        val f = Evaluator.evaluate(cam, shellSource(ShellState.Current("allowed")))
        assertEquals(Status.INFO, f.status); assertEquals("allowed", f.value)
    }

    @Test fun perAppControlNeverAsksTheShell() {
        val c = control(Mechanism.Permission("android.permission.CAMERA"), hardened = null)
        val f = Evaluator.evaluate(c, shellSource(ShellState.Current("granted")))
        assertEquals(Status.MANUAL, f.status); assertTrue("package name" in f.reason)
    }
}
