package app.simple.core.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun parseVersionOrdersCalVerAndLegacyCorrectly() {
        val legacy = ReleaseVersion.parseVersion("v3.10.2")!!
        val cal1 = ReleaseVersion.parseVersion("v26.12.29")!!
        val cal2 = ReleaseVersion.parseVersion("26.12.29b")!!
        val cal3 = ReleaseVersion.parseVersion("v26.12.30")!!

        assertTrue(legacy < cal1)
        assertTrue(cal1 < cal2)
        assertTrue(cal2 < cal3)
    }

    @Test
    fun parseVersionRejectsInvalidCalendarDates() {
        assertNull(ReleaseVersion.parseVersion("v26.02.30"))
        assertNull(ReleaseVersion.parseVersion("v26.13.01"))
        assertNull(ReleaseVersion.parseVersion("not-a-version"))

        // yy < 20 の 3 整数は旧 x.y.z 形式（世代 0）として解釈され、日付版（世代 1）より小さい
        val oldThreePart = ReleaseVersion.parseVersion("v19.12.31")!!
        val calVer = ReleaseVersion.parseVersion("v26.12.29")!!
        assertEquals(0, oldThreePart.generation)
        assertTrue(oldThreePart < calVer)
    }

    @Test
    fun selectUpdateCandidatePrefersVerifiedApkVersionCode() {
        val release = GitHubRelease(
            tagName = "v26.12.29b",
            body = "## 変更内容\n- 修正\n\nVerified-APK: package=app.simple.file; versionCode=42; versionName=26.12.29b",
            assets = listOf(
                ReleaseAsset(
                    id = 1,
                    name = "File-26.12.29b.apk",
                    url = "https://api.github.com/repos/takahiro-o8/file/releases/assets/1",
                    contentType = "application/vnd.android.package-archive",
                ),
            ),
        )

        val newer = ReleaseVersion.selectUpdateCandidate("app.simple.file", 41L, "26.12.29", release)
        assertNotNull(newer)
        assertEquals(42L, newer!!.versionCode)
        assertEquals("26.12.29b", newer.versionName)

        // 同一または古い versionCode は更新対象にしない
        assertNull(ReleaseVersion.selectUpdateCandidate("app.simple.file", 42L, "26.12.29b", release))
        assertNull(ReleaseVersion.selectUpdateCandidate("app.simple.file", 43L, "26.12.30", release))
    }

    @Test
    fun selectUpdateCandidateRejectsDifferentPackageName() {
        val release = GitHubRelease(
            tagName = "v26.12.29",
            body = "Verified-APK: package=com.other.app; versionCode=999; versionName=26.12.29",
            assets = listOf(ReleaseAsset(id = 1, name = "Other.apk", url = "https://api.github.com/a/1")),
        )
        assertNull(ReleaseVersion.selectUpdateCandidate("app.simple.file", 10L, "26.12.28", release))
    }

    @Test
    fun selectUpdateCandidateFallsBackToTagComparisonWhenNoVerifiedLine() {
        val release = GitHubRelease(
            tagName = "v26.12.30",
            body = "リリースノートのみ",
            assets = listOf(
                ReleaseAsset(id = 1, name = "notes.txt", url = "https://api.github.com/a/1"),
                ReleaseAsset(id = 2, name = "App-26.12.30.apk", url = "https://api.github.com/a/2"),
            ),
        )

        val candidate = ReleaseVersion.selectUpdateCandidate("app.simple.file", 10L, "26.12.29b", release)
        assertNotNull(candidate)
        assertNull(candidate!!.versionCode)
        assertEquals("26.12.30", candidate.versionName)
        assertEquals(2L, candidate.asset.id)

        assertNull(ReleaseVersion.selectUpdateCandidate("app.simple.file", 10L, "26.12.30", release))
    }

    @Test
    fun selectUpdateCandidateIgnoresDraftAndPrerelease() {
        val asset = listOf(ReleaseAsset(id = 1, name = "App.apk", url = "https://api.github.com/a/1"))
        val draft = GitHubRelease(tagName = "v26.12.31", draft = true, assets = asset)
        val pre = GitHubRelease(tagName = "v26.12.31", prerelease = true, assets = asset)

        assertNull(ReleaseVersion.selectUpdateCandidate("app.simple.file", 1L, "26.12.29", draft))
        assertNull(ReleaseVersion.selectUpdateCandidate("app.simple.file", 1L, "26.12.29", pre))
    }
}
