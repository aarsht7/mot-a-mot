package com.aarsht7.motamot

import com.aarsht7.motamot.data.parseAppRelease
import com.aarsht7.motamot.data.releaseEndpoint
import org.junit.Assert.*
import org.junit.Test

class AppReleaseTest {
    private val source = "a".repeat(40)
    private fun release(tag: String = "dev-latest", name: String = "mot-a-mot-dev.apk",
                        prerelease: Boolean = true, draft: Boolean = false) =
        """{"tag_name":"$tag","draft":$draft,"prerelease":$prerelease,"assets":[{"name":"$name"}],"body":"Source commit: $source"}"""

    @Test fun developmentChecksOnlyTheCurrentDevelopmentApk() {
        assertTrue(releaseEndpoint(true).endsWith("/releases/tags/dev-latest"))
        val result = requireNotNull(parseAppRelease(release(), true))
        assertEquals("https://github.com/aarsht7/mot-a-mot/releases/tag/dev-latest", result.url)
        assertEquals(source, result.sourceCommit)
        assertNull(parseAppRelease(release(name = "mot-a-mot-dev-build-1.apk"), true))
        assertNull(parseAppRelease(release(tag = "v0.7.1", name = "mot-a-mot.apk", prerelease = false), true))
    }

    @Test fun userChecksOnlyStableUserReleases() {
        assertTrue(releaseEndpoint(false).endsWith("/releases/latest"))
        val result = requireNotNull(parseAppRelease(release("v0.7.1", "mot-a-mot.apk", false), false))
        assertEquals("0.7.1", result.version)
        assertEquals("https://github.com/aarsht7/mot-a-mot/releases/tag/v0.7.1", result.url)
        assertNull(parseAppRelease(release(), false))
        assertNull(parseAppRelease(release("v0.7.1", "mot-a-mot-dev.apk", false), false))
        assertNull(parseAppRelease(release("v0.7.1", "mot-a-mot.apk", true), false))
    }

    @Test fun draftsAndMissingApksAreNotOffered() {
        assertNull(parseAppRelease(release(draft = true), true))
        assertNull(parseAppRelease(release("v1.0.0", "mot-a-mot.apk", prerelease = false, draft = true), false))
        assertNull(parseAppRelease(release(name = "SHA256SUMS"), true))
        assertNull(parseAppRelease("""{"tag_name":"dev-latest","assets":[]}""", true))
    }
}
