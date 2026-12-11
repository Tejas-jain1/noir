package com.tejasjain.noir

import com.tejasjain.noir.network.update.GitHubReleaseApi
import com.tejasjain.noir.network.update.UpdateVersionComparator
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateUnitTest {

    private fun createMockClient(engine: MockEngine): HttpClient {
        return HttpClient(engine) {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                    }
                )
            }
        }
    }

    @Test
    fun `version comparator handles semver prerelease and debug suffixes`() {
        assertEquals("1.0.0-alpha01", UpdateVersionComparator.normalizeVersion("v1.0.0-alpha01-debug"))
        assertEquals("1.2.3", UpdateVersionComparator.normalizeVersion("V1.2.3-release"))
        assertEquals("1.0.1", UpdateVersionComparator.normalizeVersion("v1.0.1+2"))

        assertTrue(UpdateVersionComparator.isNewerVersion("v1.0.1", "1.0.0-debug"))
        assertTrue(UpdateVersionComparator.isNewerVersion("1.10.0", "1.2.0"))
        assertTrue(UpdateVersionComparator.isNewerVersion("1.0.0-alpha02", "1.0.0-alpha01-debug"))
        assertTrue(UpdateVersionComparator.isNewerVersion("1.0.0-beta01", "1.0.0-alpha09"))
        assertTrue(UpdateVersionComparator.isNewerVersion("1.0.0", "1.0.0-rc01"))

        assertFalse(UpdateVersionComparator.isNewerVersion("1.0.0-alpha01", "1.0.0-alpha01-debug"))
        assertFalse(UpdateVersionComparator.isNewerVersion("0.9.9", "1.0.0-alpha01"))
    }

    @Test
    fun `version comparator prioritizes versionCode and extracts metadata from tags and notes`() {
        // Explicit versionCode wins over versionName
        assertTrue(
            UpdateVersionComparator.isUpdateAvailable(
                releaseVersionName = "1.0.0-alpha01",
                releaseVersionCode = 2L,
                installedVersionName = "1.0.0-alpha01",
                installedVersionCode = 1L
            )
        )
        assertFalse(
            UpdateVersionComparator.isUpdateAvailable(
                releaseVersionName = "2.0.0",
                releaseVersionCode = 1L,
                installedVersionName = "1.0.0-alpha01",
                installedVersionCode = 1L
            )
        )
        // Fallback to SemVer when versionCode is absent
        assertTrue(
            UpdateVersionComparator.isUpdateAvailable(
                releaseVersionName = "1.0.1",
                releaseVersionCode = null,
                installedVersionName = "1.0.0-alpha01",
                installedVersionCode = 1L
            )
        )
        assertFalse(
            UpdateVersionComparator.isUpdateAvailable(
                releaseVersionName = "1.0.0-alpha01",
                releaseVersionCode = null,
                installedVersionName = "1.0.0-alpha01",
                installedVersionCode = 1L
            )
        )

        assertEquals(5L, UpdateVersionComparator.extractVersionCode("v1.0.2+5", null, null))
        assertEquals(12L, UpdateVersionComparator.extractVersionCode("v1.2.0", "NOIR", "versionCode: 12\n- Fixes"))
        assertEquals(7L, UpdateVersionComparator.extractVersionCode("v1.2.0", "NOIR", "Build number = 7"))
        assertNull(UpdateVersionComparator.extractVersionCode("v1.2.0", "NOIR", "Regular release notes"))

        val sampleSha = "a".repeat(64)
        assertEquals(
            sampleSha,
            UpdateVersionComparator.extractSha256FromText("Checksums:\nSHA-256: $sampleSha")
        )
    }

    @Test
    fun `fetchLatestRelease parses latest release prefers matching ABI and extracts sha256`() = runTest {
        val mockEngine = MockEngine { request ->
            assertEquals("/repos/Tejas-jain1/noir/releases/latest", request.url.encodedPath)
            respond(
                content = """
                    {
                      "tag_name": "v1.1.0+4",
                      "name": "NOIR v1.1.0",
                      "body": "- Added in-app updater\n- Fixed queue sync",
                      "draft": false,
                      "prerelease": false,
                      "html_url": "https://github.com/Tejas-jain1/noir/releases/tag/v1.1.0",
                      "assets": [
                        {
                          "name": "noir-armeabi-v7a-release.apk",
                          "size": 12000000,
                          "browser_download_url": "https://github.com/Tejas-jain1/noir/releases/download/v1.1.0/noir-armeabi-v7a-release.apk",
                          "digest": "sha256:11111111"
                        },
                        {
                          "name": "noir-arm64-v8a-release.apk",
                          "size": 15000000,
                          "browser_download_url": "https://github.com/Tejas-jain1/noir/releases/download/v1.1.0/noir-arm64-v8a-release.apk",
                          "digest": "sha256:abcdef123456"
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val api = GitHubReleaseApi(createMockClient(mockEngine))
        val release = api.fetchLatestRelease(
            owner = "Tejas-jain1",
            repo = "noir",
            supportedAbis = arrayOf("arm64-v8a", "armeabi-v7a")
        )

        assertNotNull(release)
        release!!
        assertEquals("1.1.0", release.versionName)
        assertEquals(4L, release.versionCode)
        assertEquals("v1.1.0+4", release.tagName)
        assertEquals("noir-arm64-v8a-release.apk", release.apkName)
        assertEquals("abcdef123456", release.expectedSha256)
        assertEquals(15000000L, release.apkSizeBytes)
        assertTrue(release.releaseNotes.contains("Added in-app updater"))
    }

    @Test
    fun `fetchLatestRelease resolves versionCode from output-metadata json and sha256 sidecar asset`() = runTest {
        val sidecarSha = "0123456789abcdef".repeat(4)
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/repos/Tejas-jain1/noir/releases/latest" -> respond(
                    content = """
                        {
                          "tag_name": "v1.0.2",
                          "name": "NOIR v1.0.2",
                          "body": "Stability improvements",
                          "draft": false,
                          "prerelease": false,
                          "assets": [
                            {
                              "name": "app-release.apk",
                              "size": 18000000,
                              "browser_download_url": "https://github.com/Tejas-jain1/noir/releases/download/v1.0.2/app-release.apk"
                            },
                            {
                              "name": "output-metadata.json",
                              "size": 512,
                              "browser_download_url": "https://github.com/Tejas-jain1/noir/releases/download/v1.0.2/output-metadata.json"
                            },
                            {
                              "name": "app-release.apk.sha256",
                              "size": 90,
                              "browser_download_url": "https://github.com/Tejas-jain1/noir/releases/download/v1.0.2/app-release.apk.sha256"
                            }
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/Tejas-jain1/noir/releases/download/v1.0.2/output-metadata.json" -> respond(
                    content = """{"version":3,"elements":[{"versionCode":9,"versionName":"1.0.2"}]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/Tejas-jain1/noir/releases/download/v1.0.2/app-release.apk.sha256" -> respond(
                    content = "$sidecarSha  app-release.apk",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Plain.toString())
                )
                else -> error("Unexpected request: ${request.url}")
            }
        }

        val api = GitHubReleaseApi(createMockClient(mockEngine))
        val release = api.fetchLatestRelease(owner = "Tejas-jain1", repo = "noir")
        assertNotNull(release)
        release!!
        assertEquals("1.0.2", release.versionName)
        assertEquals(9L, release.versionCode)
        assertEquals(sidecarSha, release.expectedSha256)
    }

    @Test
    fun `fetchLatestRelease falls back to releases list on 404 and returns null when empty`() = runTest {
        val preReleaseEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/repos/Tejas-jain1/noir/releases/latest" -> respond(
                    content = """{"message":"Not Found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/repos/Tejas-jain1/noir/releases" -> respond(
                    content = """
                        [
                          {
                            "tag_name": "v1.0.0-alpha02",
                            "name": "NOIR Alpha 2",
                            "body": "Pre-release notes",
                            "draft": false,
                            "prerelease": true,
                            "assets": [
                              {
                                "name": "noir-universal-release.apk",
                                "size": 14000000,
                                "browser_download_url": "https://github.com/Tejas-jain1/noir/releases/download/v1.0.0-alpha02/noir-universal-release.apk"
                              }
                            ]
                          }
                        ]
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> error("Unexpected request: ${request.url}")
            }
        }

        val api = GitHubReleaseApi(createMockClient(preReleaseEngine))
        val preRelease = api.fetchLatestRelease(owner = "Tejas-jain1", repo = "noir")
        assertNotNull(preRelease)
        assertEquals("1.0.0-alpha02", preRelease!!.versionName)

        val emptyEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/repos/Tejas-jain1/noir/releases/latest" -> respond(
                    content = """{"message":"Not Found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                "/repos/Tejas-jain1/noir/releases" -> respond(
                    content = "[]",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> error("Unexpected request: ${request.url}")
            }
        }

        val emptyApi = GitHubReleaseApi(createMockClient(emptyEngine))
        assertNull(emptyApi.fetchLatestRelease(owner = "Tejas-jain1", repo = "noir"))
    }

    @Test
    fun `downloadApk enforces https streams bytes reports progress and verifies sha256`() = runTest {
        val fakeApkPayload = ("PK\u0003\u0004" + "NOIR_APK_PAYLOAD".repeat(1024)).toByteArray()
        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(fakeApkPayload)
            .joinToString("") { "%02x".format(it) }

        val engine = MockEngine {
            respond(
                content = fakeApkPayload,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentLength, fakeApkPayload.size.toString())
            )
        }
        val api = GitHubReleaseApi(createMockClient(engine))
        val tempDir = File(System.getProperty("java.io.tmpdir"), "noir-update-test-${System.nanoTime()}")
        val outFile = File(tempDir, "noir-test.apk")

        try {
            // Insecure http:// URL must be rejected
            var rejectedHttp = false
            try {
                api.downloadApk(
                    url = "http://github.com/Tejas-jain1/noir/releases/download/v1.0.1/app.apk",
                    destinationFile = outFile
                ) { _, _ -> }
            } catch (_: IllegalArgumentException) {
                rejectedHttp = true
            }
            assertTrue(rejectedHttp)

            // Valid HTTPS + matching SHA-256 succeeds and streams progress
            var lastDownloaded = 0L
            val downloadResult = api.downloadApk(
                url = "https://github.com/Tejas-jain1/noir/releases/download/v1.0.1/app.apk",
                destinationFile = outFile,
                expectedSizeBytes = fakeApkPayload.size.toLong(),
                expectedSha256 = expectedSha
            ) { downloaded, _ ->
                lastDownloaded = downloaded
            }
            assertTrue(downloadResult.file.exists())
            assertTrue(downloadResult.sha256Verified)
            assertEquals(expectedSha, downloadResult.sha256Hex)
            assertEquals(fakeApkPayload.size.toLong(), lastDownloaded)
            assertEquals(fakeApkPayload.size.toLong(), downloadResult.file.length())

            // Mismatched SHA-256 must fail and clean up partial file
            var checksumFailed = false
            val badOut = File(tempDir, "noir-bad.apk")
            try {
                api.downloadApk(
                    url = "https://github.com/Tejas-jain1/noir/releases/download/v1.0.1/app.apk",
                    destinationFile = badOut,
                    expectedSizeBytes = fakeApkPayload.size.toLong(),
                    expectedSha256 = "0000000000000000000000000000000000000000000000000000000000000000"
                ) { _, _ -> }
            } catch (_: IllegalStateException) {
                checksumFailed = true
            }
            assertTrue(checksumFailed)
            assertFalse(badOut.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
