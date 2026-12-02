package hardening.catalogue

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import hardening.core.Brand

/** Loads the real catalogue/ directory: schema-shaped, deny-list clean, bundles resolve (ADR 0010, 0014). */
class RepoCatalogueTest {
    private val dir = File(System.getProperty("catalogueDir") ?: "../../catalogue")
    private fun texts(sub: String) = File(dir, sub).listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.map { it.readText() }

    private val catalogue = Catalogue.parse(texts("controls"), texts("bundles"))

    @Test fun catalogueIsValid() = assertEquals(emptyList(), catalogue.validate())

    @Test fun everyBrandIsValid() {
        val brands = texts("brands").map { Catalogue.json.decodeFromString(Brand.serializer(), it) }
        assertTrue(brands.any { it.id == "default" }, "default brand missing")
        brands.forEach { b ->
            assertTrue(b.defaultBundle in catalogue.bundles.map { it.id }, "${b.id}: unknown bundle ${b.defaultBundle}")
            b.hiddenControls.forEach { assertTrue(catalogue[it] != null, "${b.id}: unknown control $it") }
        }
    }

    /** M2: every W control (a settings key at tier write_secure_settings) can be written and undone. */
    @Test fun everyWriteControlIsWritable() {
        val w = catalogue.controls.filter { it.tier == hardening.core.Tier.WRITE_SECURE_SETTINGS && it.mechanism is hardening.core.Mechanism.Setting && it.hardened != null }
        assertTrue(w.isNotEmpty())
        val reasons = w.associate { it.id to hardening.core.SettingCommands.unwritableReason(it) }
        // Only "several acceptable values" may stop a W control; those are left to Settings (ADR 0007 update).
        assertEquals(emptyMap(), reasons.filterValues { it != null && it != hardening.core.SettingCommands.AMBIGUOUS })
        assertEquals(setOf("dns.private-dns-mode", "dev.http-proxy-off"), reasons.filterValues { it != null }.keys)
    }

    @Test fun catalogueCoversV1Categories() {
        assertTrue(catalogue.controls.size >= 110, "expected the ADR 0015 v1 catalogue, got ${catalogue.controls.size}")
        assertEquals(10, catalogue.files.size)
    }

    @Test fun badInfoSourceIsRejected() {
        val bad = """{"category":"x","title":"X","controls":[{"id":"x.y","title":"T","summary":"S","category":"x",
            "mechanism":{"type":"info","source":"shell:rm"},"tier":"none","risk":"low","confidence":"verified"}]}"""
        assertTrue(Catalogue(listOf(Catalogue.json.decodeFromString(hardening.core.ControlFile.serializer(), bad)), emptyList())
            .validate().any { "unknown info source" in it })
    }

    @Test fun filteringRespectsExperimentalFlag() {
        val all = catalogue.visible("android", 36, "samsung", showExperimental = true)
        val safe = catalogue.visible("android", 36, "samsung")
        assertTrue(safe.size <= all.size)
    }
}
