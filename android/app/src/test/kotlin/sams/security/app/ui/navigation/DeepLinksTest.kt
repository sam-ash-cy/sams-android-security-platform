package sams.security.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class DeepLinksTest {
    private val controls = mapOf("adb-enabled" to "debug-install")

    private fun resolve(scheme: String?, host: String?, vararg segments: String) = DeepLinks.resolve(
        scheme, host, segments.toList(),
        categoryOfControl = { controls[it] },
        hasCategory = { it in controls.values },
    )

    @Test fun controlLinkBuildsParentStack() = assertEquals(
        listOf(Route.Overview, Route.CategoryList("debug-install"), Route.ControlDetail("adb-enabled")),
        resolve(DeepLinks.SCHEME, "control", "adb-enabled"),
    )

    @Test fun categoryLink() = assertEquals(
        listOf(Route.Overview, Route.CategoryList("debug-install")),
        resolve(DeepLinks.SCHEME, "category", "debug-install"),
    )

    @Test fun utilityPages() {
        assertEquals(listOf(Route.Overview, Route.Setup), resolve(DeepLinks.SCHEME, "setup"))
        assertEquals(listOf(Route.Overview, Route.History), resolve(DeepLinks.SCHEME, "history"))
        assertEquals(listOf(Route.Overview, Route.About), resolve(DeepLinks.SCHEME, "about"))
    }

    @Test fun rejectedInputLandsOnOverview() {
        val home = listOf<Route>(Route.Overview)
        assertEquals(home, resolve(DeepLinks.SCHEME, "control", "not-in-catalogue"))
        assertEquals(home, resolve(DeepLinks.SCHEME, "control", "../etc"))
        assertEquals(home, resolve(DeepLinks.SCHEME, "control", "Adb-Enabled"))
        assertEquals(home, resolve(DeepLinks.SCHEME, "control", "a".repeat(101)))
        assertEquals(home, resolve(DeepLinks.SCHEME, "control", "adb-enabled", "extra"))
        assertEquals(home, resolve(DeepLinks.SCHEME, "category", "nope"))
        assertEquals(home, resolve(DeepLinks.SCHEME, "setup", "x"))
        assertEquals(home, resolve("https", "control", "adb-enabled"))
        assertEquals(home, resolve(null, null))
        assertEquals(home, resolve(DeepLinks.SCHEME, "unknown-page"))
    }
}
