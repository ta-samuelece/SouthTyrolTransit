package org.southtyrol.transit.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatesTest {
    @Test fun versionsCompareNumerically() {
        assertTrue(Versions.isNewer("v0.10.0", "0.9.3"))
        assertTrue(Versions.isNewer("1.0", "0.99.99"))
        assertTrue(Versions.isNewer("0.1.1", "0.1.0"))
        assertFalse(Versions.isNewer("v0.1.0", "0.1.0"))
        assertFalse(Versions.isNewer("0.1", "0.1.0"))
        assertFalse(Versions.isNewer("0.0.9", "0.1.0"))
    }

    @Test fun preReleaseRanksBelowRelease() {
        assertTrue(Versions.isNewer("1.0.0", "1.0.0-beta.2"))
        assertFalse(Versions.isNewer("1.0.0-rc.1", "1.0.0"))
        assertTrue(Versions.isNewer("1.0.0-rc.1", "0.9.0"))
    }

    private fun release(tag: String, assets: String, draft: Boolean = false, prerelease: Boolean = false) = """
        {"tag_name":"$tag","name":"Release","body":"- Faster map\n- Fixes","html_url":"https://github.com/o/r/releases/tag/$tag",
         "draft":$draft,"prerelease":$prerelease,"assets":[$assets],"author":{"login":"x"}}
    """.trimIndent()

    private fun asset(name: String) = """{"name":"$name","browser_download_url":"https://github.com/o/r/releases/download/x/$name","size":123,"content_type":"application/vnd.android.package-archive"}"""

    @Test fun picksReleaseApkOverDebug() {
        val (r, hasApk) = ReleaseParser.parse(release("v0.2.0", asset("SouthTyrolTransit-0.2.0-debug.apk") + "," + asset("SouthTyrolTransit-0.2.0-release.apk") + "," + asset("notes.txt")))
        assertTrue(hasApk)
        assertEquals("0.2.0", r!!.version)
        assertTrue(r.apkUrl.endsWith("-release.apk"))
        assertEquals(123, r.apkSize)
        assertEquals("- Faster map\n- Fixes", r.notes)
    }

    @Test fun releaseWithoutApkIsReported() {
        val (r, hasApk) = ReleaseParser.parse(release("v0.2.0", asset("source.zip")))
        assertNull(r)
        assertFalse(hasApk)
    }

    @Test fun draftsAndPreReleasesAreIgnored() {
        assertNull(ReleaseParser.parse(release("v0.3.0", asset("a.apk"), draft = true)).first)
        assertNull(ReleaseParser.parse(release("v0.3.0", asset("a.apk"), prerelease = true)).first)
    }

    @Test fun readsThePublishDateAndTheWhatsNewFile() {
        val body = """{"tag_name":"v0.2.0","published_at":"2026-11-01T19:44:57Z","assets":[${asset("a-release.apk")},${asset("whats-new.json")}]}"""
        val r = ReleaseParser.parse(body).first!!
        assertEquals(java.time.Instant.parse("2026-11-01T19:44:57Z"), r.published)
        assertTrue(r.whatsNewUrl!!.endsWith("/whats-new.json"))
        assertTrue(r.apkUrl.endsWith("a-release.apk"))
    }

    @Test fun releasesWithoutThoseStillParse() {
        val r = ReleaseParser.parse(release("v0.2.0", asset("a-release.apk"))).first!!
        assertNull(r.published)
        assertNull(r.whatsNewUrl)
    }

    private val offered = AppRelease("0.2.0", "", "", "", 0)

    @Test fun laterClosesTheSheetExceptDuringADownload() {
        assertTrue(shouldPrompt(UpdateState.Available(offered), dismissed = false, skippedVersion = ""))
        assertFalse(shouldPrompt(UpdateState.Available(offered), dismissed = true, skippedVersion = ""))
        assertTrue(shouldPrompt(UpdateState.Downloading(offered, 0, 0), dismissed = true, skippedVersion = ""))
        val file = java.io.File("x.apk")
        assertTrue(shouldPrompt(UpdateState.Ready(offered, file), dismissed = false, skippedVersion = ""))
        assertFalse(shouldPrompt(UpdateState.Ready(offered, file), dismissed = true, skippedVersion = ""))
        assertTrue(shouldPrompt(UpdateState.Failed(UpdateError.DOWNLOAD, offered), dismissed = false, skippedVersion = ""))
        assertFalse(shouldPrompt(UpdateState.Failed(UpdateError.DOWNLOAD, offered), dismissed = true, skippedVersion = ""))
    }

    @Test fun aSkippedVersionAndAFailedCheckDoNotOpenTheSheet() {
        assertFalse(shouldPrompt(UpdateState.Available(offered), dismissed = false, skippedVersion = "0.2.0"))
        assertFalse(shouldPrompt(UpdateState.Failed(UpdateError.NETWORK, null), dismissed = false, skippedVersion = ""))
        assertFalse(shouldPrompt(UpdateState.Idle, dismissed = false, skippedVersion = ""))
    }

    @Test fun previewSuffixesCompareNumerically() {
        assertTrue(Versions.isNewer("0.2.0-preview.10", "0.2.0-preview.9"))
        assertTrue(Versions.isNewer("0.2.0", "0.2.0-preview.10"))
        assertTrue(Versions.isNewer("0.2.0-preview.1", "0.1.3"))
        assertFalse(Versions.isNewer("0.1.3", "0.2.0-preview.1"))
    }

    private fun list(vararg releases: String) = "[" + releases.joinToString(",") + "]"

    @Test fun previewChannelTakesTheNewestOfAnyKind() {
        val body = list(
            release("v0.2.0-preview.2", asset("SouthTyrolTransit-0.2.0-preview.2.apk"), prerelease = true),
            release("v0.1.4", asset("SouthTyrolTransit-0.1.4-release.apk")),
            release("v0.3.0-preview.1", asset("x.apk"), draft = true, prerelease = true),
        )
        val (preview, _) = ReleaseParser.parseList(body, allowPreview = true)
        assertEquals("0.2.0-preview.2", preview!!.version)
        assertTrue(preview.preview)
        assertTrue(preview.apkUrl.endsWith("0.2.0-preview.2.apk"))
        val (stable, _) = ReleaseParser.parseList(body, allowPreview = false)
        assertEquals("0.1.4", stable!!.version)
        assertFalse(stable.preview)
    }

    @Test fun stableReleaseNewerThanPreviewWinsOnPreviewChannel() {
        val body = list(
            release("v0.2.0", asset("SouthTyrolTransit-0.2.0-release.apk")),
            release("v0.2.0-preview.3", asset("SouthTyrolTransit-0.2.0-preview.3.apk"), prerelease = true),
        )
        assertEquals("0.2.0", ReleaseParser.parseList(body, allowPreview = true).first!!.version)
    }

    @Test fun installedUpdateDownloadsAreStale() {
        assertTrue(isStaleUpdateFile("SouthTyrolTransit-0.1.7.apk", "0.1.7"))
        assertTrue(isStaleUpdateFile("SouthTyrolTransit-0.1.7-preview.4.apk", "0.1.7"))
        assertTrue(isStaleUpdateFile("SouthTyrolTransit-0.1.6.apk", "0.1.7-preview.4"))
        assertTrue(isStaleUpdateFile("leftover.tmp", "0.1.7"))
        assertFalse(isStaleUpdateFile("SouthTyrolTransit-0.1.8.apk", "0.1.7"))
        assertFalse(isStaleUpdateFile("SouthTyrolTransit-0.1.7.apk", "0.1.7-preview.4"))
    }

    @Test fun releasePageUrlRequiresHttpsScheme() {
        val httpsBody = """{"tag_name":"v0.2.0","html_url":" https://github.com/o/r/releases/tag/v0.2.0 ","assets":[${asset("a-release.apk")}]}"""
        assertEquals("https://github.com/o/r/releases/tag/v0.2.0", ReleaseParser.parse(httpsBody).first!!.pageUrl)

        for (badUrl in listOf("http://github.com/o/r", "javascript:alert(1)", "intent://scan/#Intent;end")) {
            val badBody = """{"tag_name":"v0.2.0","html_url":"$badUrl","assets":[${asset("a-release.apk")}]}"""
            assertEquals("", ReleaseParser.parse(badBody).first!!.pageUrl)
        }
    }
}
