package app.simple.core.updater

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.DateTimeException
import java.time.LocalDate

@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<ReleaseAsset> = emptyList(),
)

@Serializable
internal data class ReleaseAsset(
    val id: Long = 0L,
    val name: String = "",
    val url: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("content_type") val contentType: String = "",
    val size: Long = 0L,
)

internal data class VerifiedApkMeta(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
)

internal data class UpdateCandidate(
    val versionCode: Long?,
    val versionName: String,
    val tagName: String,
    val asset: ReleaseAsset,
)

/**
 * `scripts/release_versions.py` と同一規則の比較可能な版数表現。
 * - 世代 1: 日付ベース `yy.mm.dd[b-z]`（rev = 1..26）
 * - 世代 0: 旧形式 `x.y.z(.bN)`
 */
internal data class ComparableVersion(
    val generation: Int,
    val major: Int,
    val minor: Int,
    val patch: Int,
    val rev: Int,
) : Comparable<ComparableVersion> {
    override fun compareTo(other: ComparableVersion): Int = compareValuesBy(
        this,
        other,
        ComparableVersion::generation,
        ComparableVersion::major,
        ComparableVersion::minor,
        ComparableVersion::patch,
        ComparableVersion::rev,
    )
}

internal object ReleaseVersion {
    private val CALVER_RE = Regex("^([0-9]{2})\\.([0-9]{2})\\.([0-9]{2})([b-z])?$")
    private val LEGACY_RE = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(?:\\.b[0-9]+)?$")
    private val VERIFIED_APK_RE = Regex(
        "(?m)^Verified-APK:\\s*package=([A-Za-z0-9_.]+);\\s*versionCode=([0-9]+);\\s*versionName=([^\\r\\n;]*)$",
    )

    fun parseVersion(raw: String): ComparableVersion? {
        val normalized = raw.trim().removePrefix("v").removePrefix("V")
        if (normalized.isEmpty()) return null

        CALVER_RE.matchEntire(normalized)?.let { match ->
            val yy = match.groupValues[1].toInt()
            val mm = match.groupValues[2].toInt()
            val dd = match.groupValues[3].toInt()
            if (yy >= 20) {
                try {
                    LocalDate.of(2000 + yy, mm, dd)
                } catch (_: DateTimeException) {
                    return null
                }
                val suffix = match.groupValues[4]
                val rev = if (suffix.isEmpty()) 1 else (suffix[0] - 'a' + 1)
                return ComparableVersion(generation = 1, major = yy, minor = mm, patch = dd, rev = rev)
            }
        }

        LEGACY_RE.matchEntire(normalized)?.let { match ->
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            return ComparableVersion(generation = 0, major = major, minor = minor, patch = patch, rev = 0)
        }

        return null
    }

    fun parseVerifiedApk(body: String?): VerifiedApkMeta? {
        if (body.isNullOrBlank()) return null
        val match = VERIFIED_APK_RE.find(body) ?: return null
        val pkg = match.groupValues[1].trim()
        val code = match.groupValues[2].toLongOrNull() ?: return null
        val name = match.groupValues[3].trim()
        if (pkg.isEmpty() || name.isEmpty()) return null
        return VerifiedApkMeta(packageName = pkg, versionCode = code, versionName = name)
    }

    fun selectApkAsset(assets: List<ReleaseAsset>): ReleaseAsset? {
        val apkAssets = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && (it.url.isNotBlank() || it.browserDownloadUrl.isNotBlank())
        }
        if (apkAssets.isEmpty()) return null
        return apkAssets.firstOrNull {
            it.contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
        } ?: apkAssets.first()
    }

    fun selectUpdateCandidate(
        currentPackage: String,
        currentVersionCode: Long,
        currentVersionName: String,
        release: GitHubRelease,
    ): UpdateCandidate? {
        if (release.draft || release.prerelease) return null
        val asset = selectApkAsset(release.assets) ?: return null

        val verified = parseVerifiedApk(release.body)
        if (verified != null) {
            if (verified.packageName != currentPackage) return null
            if (verified.versionCode <= currentVersionCode) return null
            return UpdateCandidate(
                versionCode = verified.versionCode,
                versionName = verified.versionName,
                tagName = release.tagName,
                asset = asset,
            )
        }

        val remoteVersion = parseVersion(release.tagName) ?: return null
        val localVersion = parseVersion(currentVersionName) ?: return null
        if (remoteVersion <= localVersion) return null

        return UpdateCandidate(
            versionCode = null,
            versionName = release.tagName.trim().removePrefix("v").removePrefix("V"),
            tagName = release.tagName,
            asset = asset,
        )
    }
}
