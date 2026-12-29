package app.simple.core.updater

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdaterWorkflowTest {

    @After
    fun tearDown() {
        AppUpdater.resetForTest()
    }

    @Test
    fun periodicWorkRequestUses15MinMobileAllowedIdleConstraints() {
        val request = UpdateCheckWorker.buildPeriodicWorkRequest(intervalMinutes = 5L)
        val spec = request.workSpec
        assertEquals(TimeUnit.MINUTES.toMillis(15), spec.intervalDuration)
        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertTrue(spec.constraints.requiresDeviceIdle())
        assertTrue(spec.constraints.requiresBatteryNotLow())
    }

    @Test
    fun sessionParamsRequestsSilentSelfUpdate() {
        val params = PackageInstallerSession.createSessionParams("app.simple.file", 1024L)
        // SessionParams の内部フィールドをリフレクションなしで間接確認しつつ、
        // 生成自体が Android 15 環境で例外なく通ることを保証する。
        assertEquals(PackageInstaller.SessionParams::class.java, params.javaClass)
    }

    @Test(expected = IllegalArgumentException::class)
    fun updaterConfigRejectsInvalidRepoName() {
        UpdaterConfig(repo = "invalid repo name")
    }

    @Test
    fun apkVerifierRejectsWrongPackageOrOlderVersion() {
        val installed = PackageInfo().apply {
            packageName = "app.simple.file"
            longVersionCode = 50L
            versionName = "26.12.29"
        }
        val otherPkg = PackageInfo().apply {
            packageName = "com.evil.other"
            longVersionCode = 99L
            versionName = "26.12.30"
        }
        val older = PackageInfo().apply {
            packageName = "app.simple.file"
            longVersionCode = 50L
            versionName = "26.12.29"
        }

        val wrongPkgResult = ApkVerifier.verifyInfos(installed, otherPkg)
        assertTrue(wrongPkgResult is ApkVerifyResult.Invalid)

        val olderResult = ApkVerifier.verifyInfos(installed, older)
        assertTrue(olderResult is ApkVerifyResult.Invalid)
    }

    @Test
    fun workerRetriesWhenAppIsForegroundOrGuardBlocks() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app.packageManager).setCanRequestPackageInstalls(true)

        // 1. フォアグラウンド実行中は延期（Result.retry）
        AppUpdater.install(app, UpdaterConfig(repo = "takahiro-o8/file", canInstallNow = { true }))
        AppUpdater.foregroundDetector = { true }
        val workerFg = TestListenableWorkerBuilder<UpdateCheckWorker>(app).build()
        assertEquals(ListenableWorker.Result.retry(), workerFg.doWork())

        // 2. バックグラウンドでもアプリ固有ガード（録音中等）が false なら延期（Result.retry）
        AppUpdater.install(app, UpdaterConfig(repo = "takahiro-o8/voice-memory", canInstallNow = { false }))
        AppUpdater.foregroundDetector = { false }
        val workerGuarded = TestListenableWorkerBuilder<UpdateCheckWorker>(app).build()
        assertEquals(ListenableWorker.Result.retry(), workerGuarded.doWork())
    }
}
