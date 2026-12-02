package hardening.app.ui.navigation

/**
 * Turns `hardening://control/<id>`, `hardening://category/<id>`, `hardening://setup` and friends
 * into a back stack. Links are untrusted input: ids are checked for shape and against the
 * catalogue, and anything unknown lands on Overview. The stack includes the parents so back
 * behaves as if the user had tapped their way there.
 */
object DeepLinks {
    const val SCHEME = "hardening"
    private val ID = Regex("^[a-z0-9]+([.-][a-z0-9]+)*$")
    private const val MAX_ID = 100

    fun resolve(
        scheme: String?,
        host: String?,
        segments: List<String>,
        categoryOfControl: (String) -> String?,
        hasCategory: (String) -> Boolean,
    ): List<Route> {
        val home = listOf<Route>(Route.Overview)
        if (scheme != SCHEME) return home
        val id = segments.singleOrNull()?.takeIf { it.length <= MAX_ID && ID.matches(it) }
        return when (host) {
            "control" -> id?.let { c -> categoryOfControl(c)?.let { home + Route.CategoryList(it) + Route.ControlDetail(c) } } ?: home
            "category" -> id?.takeIf(hasCategory)?.let { home + Route.CategoryList(it) } ?: home
            "setup" -> if (segments.isEmpty()) home + Route.Setup else home
            "history" -> if (segments.isEmpty()) home + Route.History else home
            "about" -> if (segments.isEmpty()) home + Route.About else home
            else -> home
        }
    }
}
