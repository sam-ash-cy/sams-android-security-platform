package sams.security.catalogue

import kotlinx.serialization.json.Json
import sams.security.core.Brand
import sams.security.core.Bundle
import sams.security.core.Confidence
import sams.security.core.Control
import sams.security.core.ControlFile
import sams.security.core.DenyList
import sams.security.core.DomainListFile
import sams.security.core.DomainRules
import sams.security.core.Evaluator
import sams.security.core.Mechanism
import sams.security.core.Risk

/** Parsed, validated catalogue. Callers supply file contents, so this stays platform-free. */
class Catalogue(val files: List<ControlFile>, val bundles: List<Bundle>, val lists: List<DomainListFile> = emptyList()) {
    val controls: List<Control> = files.flatMap { it.controls }
    private val byId = controls.associateBy { it.id }

    operator fun get(id: String): Control? = byId[id]
    fun bundle(id: String): Bundle? = bundles.firstOrNull { it.id == id }
    fun list(id: String): DomainListFile? = lists.firstOrNull { it.id == id }

    /** A bundle's controls in its order; unknown ids are rejected by [validate]. */
    fun controlsOf(b: Bundle): List<Control> = b.controls.mapNotNull { byId[it] }

    fun visible(
        platform: String,
        sdk: Int,
        oem: String,
        brand: Brand? = null,
        showExperimental: Boolean = false,
        showAdvanced: Boolean = false,
    ): List<Control> = controls.filter { c ->
        platform in c.platforms &&
            sdk >= c.minOs && sdk <= (c.maxOs ?: Int.MAX_VALUE) &&
            ("any" in c.oem || oem.lowercase() in c.oem) &&
            (showExperimental || c.confidence != Confidence.UNVERIFIED) &&
            (showAdvanced || !isAdvanced(c)) &&
            (brand == null || (c.category !in brand.hiddenCategories && c.id !in brand.hiddenControls))
    }

    companion object {
        /**
         * A "Caution" package (ADR 0015 §10): disabling it has documented crashes or feature loss, so it shows
         * only with "Show advanced controls" on and no bundle may include it.
         */
        fun isAdvanced(c: Control): Boolean = c.mechanism is Mechanism.Package && c.risk == Risk.HIGH

        val json = Json { ignoreUnknownKeys = false; classDiscriminator = "type" }
        private val ID = Regex("^[a-z0-9]+([.-][a-z0-9]+)*$")

        fun parse(controlFiles: List<String>, bundleFiles: List<String>, listFiles: List<String> = emptyList()): Catalogue {
            val cat = Catalogue(
                controlFiles.map { json.decodeFromString(ControlFile.serializer(), it) },
                bundleFiles.map { json.decodeFromString(Bundle.serializer(), it) },
                listFiles.map { json.decodeFromString(DomainListFile.serializer(), it) },
            )
            val errors = cat.validate()
            require(errors.isEmpty()) { "Invalid catalogue:\n" + errors.joinToString("\n") }
            return cat
        }
    }

    /** Structural rules the JSON schema can't express, plus the deny list (ADR 0010). */
    fun validate(): List<String> = buildList {
        controls.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { add("duplicate id $it") }
        files.forEach { f -> f.controls.filter { it.category != f.category }.forEach { add("${it.id} category != file ${f.category}") } }
        controls.forEach { c ->
            if (!ID.matches(c.id)) add("bad id ${c.id}")
            if (c.title.isBlank() || c.summary.isBlank()) add("${c.id} missing title or summary")
            DenyList.violation(c)?.let { add("${c.id}: $it") }
            (c.mechanism as? Mechanism.Info)?.source?.let { if (!Evaluator.isKnownInfoSource(it)) add("${c.id}: unknown info source $it") }
        }
        bundles.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { add("duplicate bundle $it") }
        bundles.forEach { b ->
            if (!ID.matches(b.id)) add("bad bundle id ${b.id}")
            if (b.title.isBlank() || b.summary.isBlank()) add("bundle ${b.id} missing title or summary")
            if (b.controls.isEmpty()) add("bundle ${b.id} is empty")
            b.controls.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { add("bundle ${b.id} lists $it twice") }
            b.controls.filter { it !in byId }.forEach { add("bundle ${b.id} references unknown $it") }
            // A one-tap preset only carries controls someone has checked on a device.
            b.controls.mapNotNull { byId[it] }.filter { it.confidence == Confidence.UNVERIFIED }.forEach { add("bundle ${b.id} includes unverified ${it.id}") }
            b.controls.mapNotNull { byId[it] }.filter(::isAdvanced).forEach { add("bundle ${b.id} includes advanced ${it.id}") }
        }
        lists.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { add("duplicate list $it") }
        lists.forEach { addAll(DomainRules.validate(it)) }
        controls.forEach { c -> (c.mechanism as? Mechanism.DomainList)?.let { m -> if (list(m.list) == null) add("${c.id}: unknown list ${m.list}") } }
    }
}
