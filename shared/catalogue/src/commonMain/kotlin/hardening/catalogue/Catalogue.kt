package hardening.catalogue

import kotlinx.serialization.json.Json
import hardening.core.Brand
import hardening.core.Bundle
import hardening.core.Confidence
import hardening.core.Control
import hardening.core.ControlFile
import hardening.core.DenyList
import hardening.core.Evaluator
import hardening.core.Mechanism

/** Parsed, validated catalogue. Callers supply file contents, so this stays platform-free. */
class Catalogue(val files: List<ControlFile>, val bundles: List<Bundle>) {
    val controls: List<Control> = files.flatMap { it.controls }
    private val byId = controls.associateBy { it.id }

    operator fun get(id: String): Control? = byId[id]

    fun visible(
        platform: String,
        sdk: Int,
        oem: String,
        brand: Brand? = null,
        showExperimental: Boolean = false,
    ): List<Control> = controls.filter { c ->
        platform in c.platforms &&
            sdk >= c.minOs && sdk <= (c.maxOs ?: Int.MAX_VALUE) &&
            ("any" in c.oem || oem.lowercase() in c.oem) &&
            (showExperimental || c.confidence != Confidence.UNVERIFIED) &&
            (brand == null || (c.category !in brand.hiddenCategories && c.id !in brand.hiddenControls))
    }

    companion object {
        val json = Json { ignoreUnknownKeys = false; classDiscriminator = "type" }
        private val ID = Regex("^[a-z0-9]+([.-][a-z0-9]+)*$")

        fun parse(controlFiles: List<String>, bundleFiles: List<String>): Catalogue {
            val cat = Catalogue(
                controlFiles.map { json.decodeFromString(ControlFile.serializer(), it) },
                bundleFiles.map { json.decodeFromString(Bundle.serializer(), it) },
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
        bundles.forEach { b -> b.controls.filter { it !in byId }.forEach { add("bundle ${b.id} references unknown $it") } }
    }
}
