package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DomainRulesTest {
    @Test fun wildcardCoversBaseAndSubdomains() {
        assertTrue(DomainRules.covers("*.samsungdm.com", "fota-apis.samsungdm.com"))
        assertTrue(DomainRules.covers("*.ospserver.net", "ospserver.net"))
        assertFalse(DomainRules.covers("*.dm.com", "samsungdm.com"))
        assertFalse(DomainRules.covers("a.b.com", "x.a.b.com"))
        assertTrue(DomainRules.covers("a.b.com", "a.b.com"))
    }

    @Test fun patternsRejectInjection() {
        listOf("a.com\nb.com", "a.com evil", "../x", "*.*.com", "-a.com", "a..com", "A.COM", "").forEach {
            assertFalse(DomainRules.isPattern(it), it)
        }
        assertTrue(DomainRules.isPattern("*.di.atlas.samsung.com"))
        assertFalse(DomainRules.isHostname("*.quad9.net"))
    }

    @Test fun exportIsOneDomainPerLine() {
        val l = DomainListFile("l", "L", "S", block = listOf("a.com", "*.b.com"), allow = listOf("c.com"))
        assertEquals(listOf("# L: block (2 domains)", "a.com", "*.b.com"), DomainRules.exportBlock(l).trim().lines())
        assertEquals(listOf("# L: always allow", "c.com"), DomainRules.exportAllow(l).trim().lines())
        assertEquals(emptyList(), DomainRules.validate(l))
    }
}
