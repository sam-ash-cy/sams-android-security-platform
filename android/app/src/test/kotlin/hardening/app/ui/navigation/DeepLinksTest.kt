package hardening.app.ui.navigation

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
        resolve("hardening", "control", "adb-enabled"),
    )

    @Test fun categoryLink() = assertEquals(
        listOf(Route.Overview, Route.CategoryList("debug-install")),
        resolve("hardening", "category", "debug-install"),
    )

    @Test fun utilityPages() {
        assertEquals(listOf(Route.Overview, Route.Setup), resolve("hardening", "setup"))
        assertEquals(listOf(Route.Overview, Route.History), resolve("hardening", "history"))
        assertEquals(listOf(Route.Overview, Route.About), resolve("hardening", "about"))
    }

    @Test fun rejectedInputLandsOnOverview() {
        val home = listOf<Route>(Route.Overview)
        assertEquals(home, resolve("hardening", "control", "not-in-catalogue"))
        assertEquals(home, resolve("hardening", "control", "../etc"))
        assertEquals(home, resolve("hardening", "control", "Adb-Enabled"))
        assertEquals(home, resolve("hardening", "control", "a".repeat(101)))
        assertEquals(home, resolve("hardening", "control", "adb-enabled", "extra"))
        assertEquals(home, resolve("hardening", "category", "nope"))
        assertEquals(home, resolve("hardening", "setup", "x"))
        assertEquals(home, resolve("https", "control", "adb-enabled"))
        assertEquals(home, resolve(null, null))
        assertEquals(home, resolve("hardening", "unknown-page"))
    }
}
