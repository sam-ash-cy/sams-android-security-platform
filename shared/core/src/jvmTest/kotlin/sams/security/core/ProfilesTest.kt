package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProfilesTest {
    private fun setting(id: String, key: String, options: List<String> = emptyList(), tier: Tier = Tier.WRITE_SECURE_SETTINGS) = Control(
        id = id, title = "T", summary = "S", category = "x", mechanism = Mechanism.Setting(Namespace.GLOBAL, key),
        hardened = if (options.isEmpty()) "0" else "<=${options.last()}", default = "1", options = options,
        tier = tier, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private val adb = setting("adb.off", "wifi_scan_always_enabled")
    private val timeout = setting("lock.timeout", "screen_off_timeout", options = listOf("30000", "60000"))
    private val manual = setting("dev.options", "development_settings_enabled", tier = Tier.SETTINGS_UI)
    private val denied = Control(
        id = "pkg.shizuku", title = "T", summary = "S", category = "x", mechanism = Mechanism.Package("moe.shizuku.privileged.api"),
        tier = Tier.SHIZUKU, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )
    private val available = listOf(adb, timeout, manual, denied).associateBy { it.id }
    private val defaults = { k: String -> AppSettings.keys.getValue(k).default }

    private fun import(text: String, current: (String) -> String = defaults, locked: (String) -> Boolean = { false }) =
        Profiles.import(text, available, current, locked)

    @Test fun exportCarriesOnlyHardenedControlsTheAppCanWrite() {
        val p = Profiles.export(available.values.toList(), passing = setOf("adb.off", "lock.timeout", "dev.options", "pkg.shizuku"),
            current = { if (it == "lock.timeout") "60000" else "0" }, settings = defaults, appVersion = "1.0")
        assertEquals(listOf(ProfileControl("adb.off"), ProfileControl("lock.timeout", "60000")), p.controls)
        assertEquals(Profiles.importableSettings.toSet(), p.settings.keys)
        assertTrue(AppSettings.LOCK_APP !in p.settings)
    }

    @Test fun roundTripBecomesABundleWithChoices() {
        val text = Profiles.encode(Profile(controls = listOf(ProfileControl("adb.off"), ProfileControl("lock.timeout", "30000"))))
        val ok = import(text) as Profiles.Result.Ok
        assertEquals(listOf("adb.off", "lock.timeout"), ok.profile.bundle.controls)
        assertEquals(mapOf("lock.timeout" to "30000"), ok.profile.choices)
        assertEquals(emptyList(), ok.profile.rejected)
    }

    @Test fun badFilesAreRefusedWhole() {
        assertTrue(import("not json") is Profiles.Result.Invalid)
        assertTrue(import("""{"format":"other"}""") is Profiles.Result.Invalid)
        assertTrue(import("""{"format":"hardening-profile","version":2}""") is Profiles.Result.Invalid)
        // Strict parsing: an unknown field means it isn't a file this version wrote.
        assertTrue(import("""{"format":"hardening-profile","extra":1}""") is Profiles.Result.Invalid)
        assertTrue(import("x".repeat(Profiles.MAX_BYTES + 1)) is Profiles.Result.Invalid)
        val manySettings = (1..Profiles.MAX_SETTINGS + 1).joinToString(",") { "\"k$it\":\"x\"" }
        assertTrue(import("""{"format":"hardening-profile","settings":{$manySettings}}""") is Profiles.Result.Invalid)
    }

    @Test fun entriesTheAppCantSafelyApplyAreLeftOut() {
        val text = Profiles.encode(Profile(controls = listOf(
            ProfileControl("unknown.id"), ProfileControl("dev.options"), ProfileControl("pkg.shizuku"),
            ProfileControl("lock.timeout", "999999"), ProfileControl("<script>"), ProfileControl("adb.off", "1"),
        )))
        val ok = import(text) as Profiles.Result.Ok
        assertEquals(emptyList(), ok.profile.bundle.controls)
        assertEquals(6, ok.profile.rejected.size)
        // A crafted id is never echoed back.
        assertTrue(ok.profile.rejected.none { "<script>" in it })
    }

    @Test fun settingsCanOnlyGetStronger() {
        val text = Profiles.encode(Profile(settings = mapOf(
            AppSettings.BLOCK_SCREENSHOTS to "true", // off by default: turning it on is allowed
            AppSettings.HIDE_IN_RECENTS to "false", // on now: a profile can't turn it off
            AppSettings.THEME to "dark",
            AppSettings.LOCK_APP to "true", // needs a prompt on the phone
            AppSettings.CHECK_EVERY to "1", // not an allowed value
        )))
        val ok = import(text) as Profiles.Result.Ok
        assertEquals(mapOf(AppSettings.BLOCK_SCREENSHOTS to "true", AppSettings.THEME to "dark"), ok.profile.settings)
        assertEquals(3, ok.profile.rejected.size)
    }

    @Test fun brandLockedSettingsAreKept() {
        val text = Profiles.encode(Profile(settings = mapOf(AppSettings.THEME to "dark")))
        val ok = import(text, locked = { it == AppSettings.THEME }) as Profiles.Result.Ok
        assertEquals(emptyMap(), ok.profile.settings)
        assertEquals(listOf("theme: set by your organisation"), ok.profile.rejected)
    }
}
