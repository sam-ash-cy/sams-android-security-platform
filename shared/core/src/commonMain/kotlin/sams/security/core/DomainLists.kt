package sams.security.core

import kotlinx.serialization.Serializable

/** A Private DNS hostname the user may type into Settings. The app never writes it (a typo breaks all DNS). */
@Serializable
data class PrivateDnsProvider(val name: String, val hostname: String, val note: String)

/**
 * A bundled domain list (`catalogue/lists/<id>.json`) for a DNS or firewall app such as RethinkDNS.
 * It ships inside the APK and is only exported as text; the app has no network access (ADR 0010).
 */
@Serializable
data class DomainListFile(
    val id: String,
    val title: String,
    val summary: String,
    /** Exact hosts, or `*.example.com` for every subdomain. */
    val block: List<String>,
    /** Hosts that must stay reachable (for example OTA updates). No [block] entry may cover them. */
    val allow: List<String> = emptyList(),
    /** Subscription lists to turn on by name in the DNS app, e.g. "HaGeZi Pro". */
    val providerLists: List<String> = emptyList(),
    val privateDns: List<PrivateDnsProvider> = emptyList(),
    val sources: List<String> = emptyList(),
)

object DomainRules {
    private const val LABEL = "[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?"
    private val HOST = Regex("^($LABEL\\.)+[a-z]{2,63}$")
    private val PATTERN = Regex("^(\\*\\.)?($LABEL\\.)+[a-z]{2,63}$")
    private val ID = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

    fun isHostname(s: String): Boolean = s.length <= 253 && HOST.matches(s)
    fun isPattern(s: String): Boolean = s.length <= 255 && PATTERN.matches(s)

    /** True when [pattern] matches [host]; `*.a.b` matches `a.b` and every subdomain of it. */
    fun covers(pattern: String, host: String): Boolean {
        val base = pattern.removePrefix("*.")
        val h = host.removePrefix("*.")
        return if (pattern.startsWith("*.")) h == base || h.endsWith(".$base") else h == base && !host.startsWith("*.")
    }

    fun validate(l: DomainListFile): List<String> = buildList {
        if (!ID.matches(l.id)) add("bad list id ${l.id}")
        if (l.title.isBlank() || l.summary.isBlank()) add("list ${l.id} missing title or summary")
        if (l.block.isEmpty()) add("list ${l.id} blocks nothing")
        (l.block + l.allow).filterNot(::isPattern).forEach { add("list ${l.id}: bad domain '$it'") }
        (l.block.groupBy { it } + l.allow.groupBy { it }).filter { it.value.size > 1 }.keys.forEach { add("list ${l.id}: duplicate $it") }
        l.allow.forEach { a -> l.block.filter { covers(it, a) || covers(a, it) }.forEach { add("list ${l.id}: $it blocks allowed $a") } }
        l.privateDns.filterNot { isHostname(it.hostname) }.forEach { add("list ${l.id}: bad Private DNS host '${it.hostname}'") }
        l.providerLists.filter { it.isBlank() || it.length > 80 || it.any { c -> c < ' ' } }.forEach { add("list ${l.id}: bad provider list name") }
    }

    /** Plain text, one domain per line, which RethinkDNS and most DNS apps accept as custom rules. */
    fun exportBlock(l: DomainListFile): String = buildString {
        appendLine("# ${l.title}: block (${l.block.size} domains)")
        l.block.forEach { appendLine(it) }
    }

    fun exportAllow(l: DomainListFile): String = buildString {
        appendLine("# ${l.title}: always allow")
        l.allow.forEach { appendLine(it) }
    }
}
