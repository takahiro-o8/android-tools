package app.simple.core.updater

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class GitHubReleaseClientTest {
    private lateinit var apiServer: MockWebServer
    private lateinit var cdnServer: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        apiServer = MockWebServer().apply { start() }
        cdnServer = MockWebServer().apply { start() }
        tempDir = Files.createTempDirectory("updater-client-test").toFile()
    }

    @After
    fun tearDown() {
        apiServer.close()
        cdnServer.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun fetchLatestReleaseSendsAuthAndEtagAndHandles304() = runTest {
        apiServer.enqueue(
            MockResponse.Builder()
                .code(200)
                .addHeader("ETag", "\"etag-v1\"")
                .body(
                    """
                    {
                      "tag_name": "v26.12.29",
                      "body": "Verified-APK: package=app.simple.file; versionCode=50; versionName=26.12.29",
                      "assets": [
                        {
                          "id": 101,
                          "name": "File-26.12.29.apk",
                          "url": "https://api.github.com/repos/takahiro-o8/file/releases/assets/101",
                          "content_type": "application/vnd.android.package-archive",
                          "size": 1234
                        }
                      ]
                    }
                    """.trimIndent(),
                )
                .build(),
        )
        apiServer.enqueue(MockResponse.Builder().code(304).build())

        val client = GitHubReleaseClient(apiBaseUrl = apiServer.url("/").toString())
        val first = client.fetchLatestRelease(repo = "takahiro-o8/file", pat = "test-pat", etag = null)
        assertTrue(first is ReleaseFetchResult.Success)
        first as ReleaseFetchResult.Success
        assertEquals("v26.12.29", first.release.tagName)
        assertEquals("\"etag-v1\"", first.etag)

        val req1 = apiServer.takeRequest()
        assertEquals("/repos/takahiro-o8/file/releases/latest", req1.target)
        assertEquals("Bearer test-pat", req1.headers["Authorization"])
        assertNull(req1.headers["If-None-Match"])

        val second = client.fetchLatestRelease(repo = "takahiro-o8/file", pat = "test-pat", etag = "\"etag-v1\"")
        assertEquals(ReleaseFetchResult.NotModified, second)

        val req2 = apiServer.takeRequest()
        assertEquals("\"etag-v1\"", req2.headers["If-None-Match"])
    }

    @Test
    fun downloadAssetStripsAuthorizationHeaderAcrossRedirect() = runTest {
        val fakeApk = ByteArray(4096) { (it % 251).toByte() }
        val cdnUrl = cdnServer.url("/signed/File-26.12.29.apk").toString()

        apiServer.enqueue(
            MockResponse.Builder()
                .code(302)
                .addHeader("Location", cdnUrl)
                .build(),
        )
        cdnServer.enqueue(
            MockResponse.Builder()
                .code(200)
                .addHeader("Content-Length", fakeApk.size.toString())
                .body(okio.Buffer().write(fakeApk))
                .build(),
        )

        val asset = ReleaseAsset(
            id = 101,
            name = "File-26.12.29.apk",
            url = apiServer.url("/repos/takahiro-o8/file/releases/assets/101").toString(),
            size = fakeApk.size.toLong(),
        )
        val dest = File(tempDir, "downloaded.apk")
        val progressValues = mutableListOf<Float?>()

        val client = GitHubReleaseClient(apiBaseUrl = apiServer.url("/").toString())
        val result = client.downloadAsset(asset = asset, pat = "private-pat", destFile = dest) {
            progressValues += it
        }

        assertTrue(result.isSuccess)
        assertArrayEquals(fakeApk, dest.readBytes())
        assertEquals(1f, progressValues.last())

        val apiReq = apiServer.takeRequest()
        assertEquals("Bearer private-pat", apiReq.headers["Authorization"])
        assertEquals("application/octet-stream", apiReq.headers["Accept"])

        // リダイレクト先（S3 / objects.githubusercontent.com 相当）へは Authorization を送らない
        val cdnReq = cdnServer.takeRequest()
        assertNull(cdnReq.headers["Authorization"])
    }

    @Test
    fun fetchLatestReleaseMapsUnauthorizedAndNotFound() = runTest {
        apiServer.enqueue(MockResponse.Builder().code(401).build())
        apiServer.enqueue(MockResponse.Builder().code(404).build())

        val client = GitHubReleaseClient(apiBaseUrl = apiServer.url("/").toString())
        assertEquals(
            ReleaseFetchResult.Unauthorized,
            client.fetchLatestRelease(repo = "takahiro-o8/file", pat = "bad-pat"),
        )
        assertEquals(
            ReleaseFetchResult.NotFound,
            client.fetchLatestRelease(repo = "takahiro-o8/file", pat = "good-pat"),
        )
    }
}
