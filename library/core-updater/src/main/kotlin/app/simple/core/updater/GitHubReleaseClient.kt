package app.simple.core.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

internal sealed interface ReleaseFetchResult {
    data class Success(val release: GitHubRelease, val etag: String?) : ReleaseFetchResult
    data object NotModified : ReleaseFetchResult
    data object Unauthorized : ReleaseFetchResult
    data object NotFound : ReleaseFetchResult
    data class HttpError(val code: Int) : ReleaseFetchResult
    data class NetworkError(val message: String) : ReleaseFetchResult
}

internal class GitHubReleaseClient(
    private val apiBaseUrl: String = "https://api.github.com",
    apiClient: OkHttpClient? = null,
    downloadClient: OkHttpClient? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val apiHttp: OkHttpClient = apiClient ?: OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // Private リポジトリの資産ダウンロード時は 302 リダイレクト先（objects.githubusercontent.com 等）へ
    // Authorization ヘッダーを送らないよう、リダイレクトを手動処理する。
    private val noRedirectHttp: OkHttpClient = apiHttp.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val binaryHttp: OkHttpClient = downloadClient ?: OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun fetchLatestRelease(
        repo: String,
        pat: String?,
        etag: String? = null,
    ): ReleaseFetchResult = withContext(Dispatchers.IO) {
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$repo/releases/latest"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", USER_AGENT)
        if (!pat.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $pat")
        }
        if (!etag.isNullOrBlank()) {
            reqBuilder.header("If-None-Match", etag)
        }

        try {
            apiHttp.newCall(reqBuilder.build()).execute().use { response ->
                when (response.code) {
                    304 -> ReleaseFetchResult.NotModified
                    200 -> {
                        val body = response.body.string()
                        val release = json.decodeFromString<GitHubRelease>(body)
                        ReleaseFetchResult.Success(release, response.header("ETag"))
                    }
                    401, 403 -> ReleaseFetchResult.Unauthorized
                    404 -> ReleaseFetchResult.NotFound
                    else -> ReleaseFetchResult.HttpError(response.code)
                }
            }
        } catch (e: IOException) {
            ReleaseFetchResult.NetworkError(e.message ?: "通信エラー")
        } catch (e: Exception) {
            ReleaseFetchResult.NetworkError(e.message ?: "応答の解析に失敗しました")
        }
    }

    /**
     * Private / Public 両対応の APK ダウンロード。
     * GitHub Assets API (`assets[].url`) に `Accept: application/octet-stream` でアクセスし、
     * 302 リダイレクトが返ったら `Authorization` なしで実体 URL から保存する。
     */
    suspend fun downloadAsset(
        asset: ReleaseAsset,
        pat: String?,
        destFile: File,
        onProgress: (Float?) -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        val partFile = File(destFile.parentFile, "${destFile.name}.part")
        try {
            destFile.parentFile?.mkdirs()
            if (partFile.exists()) partFile.delete()

            val entryUrl = asset.url.ifBlank { asset.browserDownloadUrl }
            val initialBuilder = Request.Builder()
                .url(entryUrl)
                .header("Accept", "application/octet-stream")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", USER_AGENT)
            if (!pat.isNullOrBlank()) {
                initialBuilder.header("Authorization", "Bearer $pat")
            }

            noRedirectHttp.newCall(initialBuilder.build()).execute().use { initial ->
                when (initial.code) {
                    in 300..308 -> {
                        val location = initial.header("Location")
                            ?: throw IOException("ダウンロード先 URL を取得できませんでした")
                        val binaryReq = Request.Builder()
                            .url(location)
                            .header("User-Agent", USER_AGENT)
                            .build()
                        binaryHttp.newCall(binaryReq).execute().use { finalRes ->
                            if (!finalRes.isSuccessful) {
                                throw IOException("APK のダウンロードに失敗しました (HTTP ${finalRes.code})")
                            }
                            writeResponseToFile(finalRes, partFile, asset.size, onProgress)
                        }
                    }
                    200 -> {
                        writeResponseToFile(initial, partFile, asset.size, onProgress)
                    }
                    401, 403 -> throw IOException("GitHub トークンの権限または有効期限を確認してください (HTTP ${initial.code})")
                    else -> throw IOException("APK の取得に失敗しました (HTTP ${initial.code})")
                }
            }

            if (destFile.exists()) destFile.delete()
            if (!partFile.renameTo(destFile)) {
                throw IOException("ダウンロード済み APK の配置に失敗しました")
            }
            Result.success(destFile)
        } catch (e: Exception) {
            partFile.delete()
            Result.failure(e)
        }
    }

    private fun writeResponseToFile(
        response: okhttp3.Response,
        target: File,
        fallbackSize: Long,
        onProgress: (Float?) -> Unit,
    ) {
        val body = response.body
        val total = body.contentLength().takeIf { it > 0L } ?: fallbackSize.takeIf { it > 0L }
        var downloaded = 0L
        var lastReportedPercent = -1

        body.byteStream().use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (total != null && total > 0L) {
                        val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        val percent = (fraction * 100).toInt()
                        if (percent != lastReportedPercent) {
                            lastReportedPercent = percent
                            onProgress(fraction)
                        }
                    } else if (lastReportedPercent < 0) {
                        lastReportedPercent = 0
                        onProgress(null)
                    }
                }
                output.flush()
            }
        }
        if (downloaded <= 0L) {
            throw IOException("空の APK ファイルが返されました")
        }
        onProgress(1f)
    }

    companion object {
        private const val USER_AGENT = "app-simple-updater"
    }
}
