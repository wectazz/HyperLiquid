package com.hyperliquid.module

import org.junit.Assert.*
import org.junit.Test

class ReleaseVersionTest {
    @Test fun leadingZerosDoNotChangeBetaOrder() {
        fun upgrade(from: String, to: String) =
            newest("1.0.1-beta$from", "v1.0.1-beta$to", pre = true)
        assertNull(upgrade("1", "01"))
        assertNull(upgrade("01", "1"))
        assertEquals("v1.0.1-beta02", upgrade("1", "02"))
        assertEquals("v1.0.1-beta2", upgrade("01", "2"))
        assertNull(upgrade("02", "1"))
        assertNull(newest("1.0.1-beta1", "v1.0.1-beta02"))
    }

    private fun newest(current: String, vararg tags: String, pre: Boolean = false) =
        ReleaseVersion.newest(current, tags.map { GithubRelease(it, false) }, pre)

    @Test fun comparesNumericComponents() {
        for (next in listOf("1.0.1", "1.1.0", "2.0.0")) assertEquals(next, newest("1.0.0", next))
        assertEquals("v1.10", newest("1", "1.9", "v1.10", "1.2.99"))
        assertNull(newest("1.0.0", "v1", "1.0", "1.0.0+build.2", "nightly", "0.99.99"))
    }

    @Test fun comparesBetaNumbersAndPromotesStable() {
        assertEquals("v1.0.1-beta11", newest("1.0.1-beta9", "1.0.1-beta10", "v1.0.1-beta11", pre = true))
        assertNull(newest("1.0.1-beta11", "1.0.1-beta2", "1.0.1-beta10", pre = true))
        assertEquals("v1.1.0-beta10", newest("1.1.0-beta2", "v1.1.0-beta10", "1.1.0-beta.9", pre = true))
        assertNull(newest("1.1.0-beta10", "1.1.0-beta.10", "1.1.0-beta9", pre = true))
        assertEquals("1.0", newest("1.0.0-beta12", "1.0"))
        assertNull(newest("1.0", "1.0.0-beta99", pre = true))
    }

    @Test fun filtersBothTagSuffixAndGithubFlag() {
        val releases = listOf(GithubRelease("3", false, draft = true), GithubRelease("2", true),
            GithubRelease("1.2.3-beta11", false), GithubRelease("v1.0.1", false))
        assertEquals("v1.0.1", ReleaseVersion.newest("1", releases, false))
        assertEquals("2", ReleaseVersion.newest("1", releases, true))
        assertEquals("1.2.3-beta11", ReleaseVersion.newest("1", releases.drop(2), true))
        assertNull(ReleaseVersion.newest("2", emptyList(), true))
    }
}
