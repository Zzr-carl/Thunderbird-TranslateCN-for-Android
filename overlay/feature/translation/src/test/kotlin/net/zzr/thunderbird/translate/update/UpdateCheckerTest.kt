package net.zzr.thunderbird.translate.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun compareVersionsOrdersNumerically() {
        assertTrue(UpdateChecker.compareVersions("28.3", "28.2") > 0)
        assertTrue(UpdateChecker.compareVersions("28.10", "28.9") > 0)
        assertTrue(UpdateChecker.compareVersions("v28.2", "28.2") == 0)
        assertTrue(UpdateChecker.compareVersions("28.2", "28.10") < 0)
        assertTrue(UpdateChecker.compareVersions("29.0", "28.99") > 0)
    }

    @Test
    fun parseReleaseExtractsTagAndApkUrl() {
        val json = """
            {"tag_name":"v28.3","assets":[
              {"name":"thunderbird-translate-v28.3.apk",
               "browser_download_url":"https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases/download/v28.3/thunderbird-translate-v28.3.apk"}
            ]}
        """.trimIndent()
        val release = UpdateChecker.parseRelease(json)
        assertEquals("28.3", release?.version)
        assertTrue(release?.apkUrl?.endsWith(".apk") == true)
    }

    @Test
    fun parseReleaseReturnsNullWithoutApk() {
        assertNull(UpdateChecker.parseRelease("""{"tag_name":"v28.3","assets":[]}"""))
    }

    @Test
    fun parseReleaseLocationExtractsTagAndBuildsApkUrl() {
        val release = UpdateChecker.parseReleaseLocation(
            "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases/tag/v28.4",
        )
        assertEquals("28.4", release?.version)
        assertEquals(
            "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android" +
                "/releases/download/v28.4/thunderbird-translate-v28.4.apk",
            release?.apkUrl,
        )
    }

    @Test
    fun parseReleaseLocationHandlesQueryAndTrailingParts() {
        val release = UpdateChecker.parseReleaseLocation(
            "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases/tag/v28.10?foo=bar",
        )
        assertEquals("28.10", release?.version)
        assertTrue(release?.apkUrl?.endsWith("/v28.10/thunderbird-translate-v28.10.apk") == true)
    }

    @Test
    fun parseReleaseLocationReturnsNullForMissingOrUnrelatedLocation() {
        assertNull(UpdateChecker.parseReleaseLocation(null))
        assertNull(UpdateChecker.parseReleaseLocation(""))
        assertNull(
            UpdateChecker.parseReleaseLocation(
                "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases",
            ),
        )
    }

    @Test
    fun apkUrlForVersionFollowsAssetNaming() {
        assertEquals(
            "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android" +
                "/releases/download/v28.4/thunderbird-translate-v28.4.apk",
            UpdateChecker.apkUrlForVersion("28.4"),
        )
        assertEquals(
            UpdateChecker.apkUrlForVersion("28.4"),
            UpdateChecker.apkUrlForVersion("v28.4"),
        )
    }

    @Test
    fun describeErrorKeepsHttpStatusAndNamesExceptions() {
        assertEquals("HTTP 403", UpdateChecker.describeError(IllegalStateException("HTTP 403")))
        assertEquals(
            "UnknownHostException: api.github.com",
            UpdateChecker.describeError(java.net.UnknownHostException("api.github.com")),
        )
        assertEquals(
            "SocketTimeoutException",
            UpdateChecker.describeError(java.net.SocketTimeoutException()),
        )
    }
}
