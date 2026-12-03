package sams.security.catalogue

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import sams.security.core.AppSettings
import sams.security.core.Brand

/** Loads the real catalogue/ directory: schema-shaped, deny-list clean, bundles resolve (ADR 0010, 0014). */
class RepoCatalogueTest {
    private val dir = File(System.getProperty("catalogueDir") ?: "../../catalogue")
    private fun texts(sub: String) = File(dir, sub).listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.map { it.readText() }

    private val catalogue = Catalogue.parse(texts("controls"), texts("bundles"), texts("lists"))

    @Test fun catalogueIsValid() = assertEquals(emptyList(), catalogue.validate())

    @Test fun everyBrandIsValid() {
        val brands = texts("brands").map { Catalogue.json.decodeFromString(Brand.serializer(), it) }
        assertTrue(brands.any { it.id == "default" }, "default brand missing")
        brands.forEach { b ->
            b.settings?.let { assertEquals(emptyList(), AppSettings.violations(it), "${b.id}: settings block") }
            assertTrue(b.defaultBundle in catalogue.bundles.map { it.id }, "${b.id}: unknown bundle ${b.defaultBundle}")
            b.hiddenControls.forEach { assertTrue(catalogue[it] != null, "${b.id}: unknown control $it") }
            val categories = catalogue.files.map { it.category }
            b.hiddenCategories.forEach { assertTrue(it in categories, "${b.id}: unknown category $it") }
            assertTrue(b.defaultBundle !in brandHiddenBundleConflicts(b), "${b.id}: default bundle only touches hidden controls")
            b.accent?.let { a -> listOf(a.light, a.dark).forEach { assertTrue(HEX.matches(it), "${b.id}: accent $it is not #RRGGBB") } }
        }
        assertEquals(brands.size, brands.map { it.applicationIdSuffix }.toSet().size, "brands share an applicationIdSuffix")
    }

    /** Bundles whose every control the brand hides would be empty in that brand. */
    private fun brandHiddenBundleConflicts(b: Brand) = catalogue.bundles.filter { bundle ->
        bundle.controls.all { id -> id in b.hiddenControls || catalogue[id]?.category in b.hiddenCategories }
    }.map { it.id }

    private val HEX = Regex("^#[0-9A-Fa-f]{6}$")

    /** M2: every W control (a settings key at tier write_secure_settings) can be written and undone. */
    @Test fun everyWriteControlIsWritable() {
        val w = catalogue.controls.filter { it.tier == sams.security.core.Tier.WRITE_SECURE_SETTINGS && it.mechanism is sams.security.core.Mechanism.Setting && it.hardened != null }
        assertTrue(w.isNotEmpty())
        val reasons = w.associate { it.id to sams.security.core.SettingCommands.unwritableReason(it) }
        // Only "several acceptable values" may stop a W control; those are left to Settings (ADR 0007 update).
        assertEquals(emptyMap(), reasons.filterValues { it != null && it != sams.security.core.SettingCommands.AMBIGUOUS })
        assertEquals(setOf("dns.private-dns-mode", "dev.http-proxy-off"), reasons.filterValues { it != null }.keys)
    }

    /** A pickable option must itself be hardened, or picking it would write a weaker value. */
    @Test fun optionsAreAllHardened() {
        val bad = catalogue.controls.flatMap { c -> c.options.filter { c.hardened == null || !sams.security.core.Evaluator.matches(c.hardened!!, it) }.map { "${c.id}=$it" } }
        assertEquals(emptyList(), bad)
    }

    @Test fun everyControlIsExplained() {
        val missing = catalogue.controls.filter { it.details.isNullOrBlank() || it.pros.isEmpty() || it.cons.isEmpty() }.map { it.id }
        assertEquals(emptyList(), missing, "controls without details/pros/cons")
    }

    /** Report-only controls change nothing, so they can't carry a high risk of breaking anything. */
    @Test fun reportOnlyControlsAreLowRisk() {
        val bad = catalogue.controls.filter { it.tier == sams.security.core.Tier.NONE && it.hardened == null }
            .filter { it.risk != sams.security.core.Risk.LOW }.map { it.id }
        assertEquals(emptyList(), bad)
    }

    /** Controls ADR 0015 names by behaviour. Add an id here when a promised control lands (M7 adds more). */
    @Test fun adr0015NamedControlsExist() {
        val named = listOf(
            "android.advanced-protection", "install.device-admins", "perm.background-data", "perm.clipboard-read",
            "perm.hibernation", "sensor.camera-kill", "sensor.mic-kill", "radio.2g-off", "radio.nfc-off",
        )
        assertEquals(emptyList(), named.filter { catalogue[it] == null })
    }

    /** Auto-revoke protects when allowed; without an explicit `allow` the app would write `ignore` (turning it off). */
    @Test fun hibernationHardensToAllow() = assertEquals("allow", catalogue["perm.hibernation"]?.hardened)

    /** Tier `shizuku` must mean the app changes it with Shizuku, so Settings-only mechanisms can't claim it. */
    @Test fun shizukuTierMatchesMechanism() {
        val bad = catalogue.controls.filter { it.tier == sams.security.core.Tier.SHIZUKU }
            .filter { it.mechanism is sams.security.core.Mechanism.Intent || it.mechanism is sams.security.core.Mechanism.Info }
            .map { it.id }
        assertEquals(emptyList(), bad)
    }

    @Test fun catalogueCoversV1Categories() {
        assertTrue(catalogue.controls.size >= 110, "expected the ADR 0015 v1 catalogue, got ${catalogue.controls.size}")
        assertEquals(10, catalogue.files.size)
    }

    @Test fun badInfoSourceIsRejected() {
        val bad = """{"category":"x","title":"X","controls":[{"id":"x.y","title":"T","summary":"S","category":"x",
            "mechanism":{"type":"info","source":"shell:rm"},"tier":"none","risk":"low","confidence":"verified"}]}"""
        assertTrue(Catalogue(listOf(Catalogue.json.decodeFromString(sams.security.core.ControlFile.serializer(), bad)), emptyList())
            .validate().any { "unknown info source" in it })
    }

    @Test fun filteringRespectsExperimentalFlag() {
        val all = catalogue.visible("android", 36, "samsung", showExperimental = true)
        val safe = catalogue.visible("android", 36, "samsung")
        assertTrue(safe.size <= all.size)
    }

    /** M7: Caution packages are listed only with "Show advanced controls" on, and no bundle may include one. */
    @Test fun cautionPackagesNeedShowAdvanced() {
        val caution = catalogue.controls.filter(Catalogue::isAdvanced).map { it.id }.toSet()
        assertTrue(caution.isNotEmpty())
        assertTrue(caution.all { it.startsWith("pkg.caution.") }, "only Caution packages should be advanced: $caution")
        assertTrue(catalogue.visible("android", 36, "samsung").none { it.id in caution })
        assertEquals(caution, catalogue.visible("android", 36, "samsung", showAdvanced = true).map { it.id }.filter { it in caution }.toSet())
        val bad = sams.security.core.Bundle("x", "X", "S", listOf("pkg.caution.dqagent"))
        assertTrue(Catalogue(catalogue.files, listOf(bad)).validate().any { "includes advanced pkg.caution.dqagent" in it })
    }

    /** M7: the cheap keys from the platform coverage report exist, Android 16-only ones are hidden until checked. */
    @Test fun platformCoverageKeysExist() {
        listOf("privacy.clipboard-access-notice", "dev.gpu-debug-app-unset", "dev.global-proxy-host-unset", "radio.wifi-direct-name",
            "radio.airplane-toggleable", "radio.captive-portal-https-default", "radio.captive-portal-http-default", "radio.captive-portal-https",
            "lock.otp-redaction-wifi", "adb.disconnect-on-revoke", "samsung.theft.failed-auth-lock", "samsung.theft.security-delay",
        ).forEach { assertTrue(catalogue[it] != null, "missing $it") }
        // Keys that aren't @Readable and whose namespace isn't confirmed stay experimental and Android 16+.
        listOf("lock.otp-redaction-wifi", "adb.disconnect-on-revoke").forEach {
            assertEquals(sams.security.core.Confidence.UNVERIFIED, catalogue[it]!!.confidence)
            assertEquals(36, catalogue[it]!!.minOs)
        }
    }

    /** M5: the ADR 0015 bundles exist, and every list a control names ships with the APK. */
    @Test fun bundlesAndListsShip() {
        assertEquals(setOf("recommended", "maximum", "privacy", "debloat-safe", "radios-off"), catalogue.bundles.map { it.id }.toSet())
        assertTrue(catalogue.lists.isNotEmpty())
        // Recommended is meant to be safe for anyone: nothing it changes is high-risk (audit-only checks may be).
        val rec = catalogue.controlsOf(catalogue.bundle("recommended")!!)
        assertEquals(emptyList(), rec.filter { it.risk == sams.security.core.Risk.HIGH && it.mechanism !is sams.security.core.Mechanism.Info }.map { it.id })
        // Maximum is a superset of Recommended.
        assertTrue(catalogue.bundle("maximum")!!.controls.containsAll(catalogue.bundle("recommended")!!.controls))
    }

    @Test fun badBundlesAndListsAreRejected() {
        val bundle = sams.security.core.Bundle("x", "X", "S", listOf("adb.wireless.off", "adb.wireless.off", "radio.null-cipher-off", "nope"))
        val list = sams.security.core.DomainListFile("l", "L", "S", block = listOf("*.samsungdm.com", "bad domain"), allow = listOf("fota-apis.samsungdm.com"))
        val errors = Catalogue(catalogue.files, listOf(bundle), listOf(list)).validate()
        listOf("lists adb.wireless.off twice", "includes unverified radio.null-cipher-off", "references unknown nope",
            "*.samsungdm.com blocks allowed fota-apis.samsungdm.com", "bad domain 'bad domain'", "unknown list samsung-native-pro-tif",
        ).forEach { want -> assertTrue(errors.any { want in it }, "missing '$want' in $errors") }
    }}
