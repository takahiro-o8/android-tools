package app.simple.core.updater

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import java.io.File
import java.security.MessageDigest

internal data class VerifiedArchive(
    val versionCode: Long,
    val versionName: String,
)

internal sealed interface ApkVerifyResult {
    data class Valid(val archive: VerifiedArchive) : ApkVerifyResult
    data class Invalid(val reason: String) : ApkVerifyResult
}

/**
 * ダウンロード済み APK を PackageInstaller へ渡す前に、アプリID・versionCode・署名証明書の一致を検証する。
 */
internal object ApkVerifier {
    fun verify(context: Context, apkFile: File): ApkVerifyResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return ApkVerifyResult.Invalid("APK ファイルが見つからないか空です")
        }
        val pm = context.packageManager
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())

        val installed = runCatching {
            pm.getPackageInfo(context.packageName, flags)
        }.getOrNull() ?: return ApkVerifyResult.Invalid("現在のアプリ情報を取得できませんでした")

        val archive = runCatching {
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }.getOrNull() ?: return ApkVerifyResult.Invalid("ダウンロードした APK を解析できませんでした")

        return verifyInfos(installed, archive)
    }

    internal fun verifyInfos(installed: PackageInfo, archive: PackageInfo): ApkVerifyResult {
        if (archive.packageName != installed.packageName) {
            return ApkVerifyResult.Invalid("別アプリの APK のため中止しました (${archive.packageName})")
        }
        if (archive.longVersionCode <= installed.longVersionCode) {
            return ApkVerifyResult.Invalid("ダウンロードした APK は現在より新しい版ではありません")
        }

        val installedSigners = signerDigests(installed.signingInfo)
        val archiveSigners = signerDigests(archive.signingInfo)
        if (installedSigners.isEmpty() || archiveSigners.isEmpty()) {
            return ApkVerifyResult.Invalid("APK の署名証明書を読み取れませんでした")
        }
        if (installedSigners != archiveSigners) {
            return ApkVerifyResult.Invalid("署名証明書が現在のアプリと一致しないため中止しました")
        }

        return ApkVerifyResult.Valid(
            VerifiedArchive(
                versionCode = archive.longVersionCode,
                versionName = archive.versionName.orEmpty(),
            ),
        )
    }

    internal fun signerDigests(signingInfo: SigningInfo?): Set<String> {
        if (signingInfo == null) return emptySet()
        val signatures = signingInfo.apkContentsSigners
            ?: signingInfo.signingCertificateHistory
            ?: return emptySet()
        return signatures.map { sha256Hex(it.toByteArray()) }.toSet()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
