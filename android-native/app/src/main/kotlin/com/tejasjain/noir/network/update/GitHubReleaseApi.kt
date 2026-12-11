package com.tejasjain.noir.network.update

import android.os.Build
import com.tejasjain.noir.BuildConfig
import com.tejasjain.noir.domain.model.AppReleaseInfo
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class DownloadedApkResult(
    val file: File,
    val sha256Hex: String,
    val sha256Verified: Boolean
)

@Serializable
private data class AgpOutputMetadataDto(
    val elements: List<AgpOutputElementDto> = emptyList()
)

@Serializable
private data class AgpOutputElementDto(
    val versionCode: Long? = null,
    val versionName: String? = null
)

@Serializable
private data class ReleaseMetadataJsonDto(
    @SerialName("versionCode") val versionCode: Long? = null,
    @SerialName("version_code") val versionCodeSnake: Long? = null,
    @SerialName("versionName") val versionName: String? = null,
    @SerialName("sha256") val sha256: String? = null
)

@Singleton
class GitHubReleaseApi @Inject constructor(
    private val httpClient: HttpClient
) {
    private val metadataJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Fetches the latest non-draft GitHub release that contains a valid HTTPS .apk asset.
     * Falls back to `/releases?per_page=10` when `/releases/latest` returns 404 (e.g. pre-releases
     * only) and returns `null` cleanly if the repository has no published releases yet.
     */
    suspend fun fetchLatestRelease(
        owner: String = BuildConfig.GITHUB_OWNER,
        repo: String = BuildConfig.GITHUB_REPO,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS ?: emptyArray()
    ): AppReleaseInfo? {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        require(cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty()) {
            "GitHub repository owner and name must be configured."
        }

        val latestUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
        val latestResponse = httpClient.get(latestUrl) {
            applyGitHubHeaders()
        }

        when {
            latestResponse.status.isSuccess() -> {
                val dto = latestResponse.body<GitHubReleaseDto>()
                if (!dto.draft) {
                    buildReleaseInfoWithMetadata(dto, supportedAbis)?.let { return it }
                }
            }
            latestResponse.status == HttpStatusCode.NotFound -> {
                // Fall through to /releases list so pre-releases (e.g. alpha/beta tags) are discovered
            }
            latestResponse.status == HttpStatusCode.Forbidden ||
                latestResponse.status == HttpStatusCode.TooManyRequests -> {
                throw IllegalStateException("GitHub API rate limit reached. Please try again later.")
            }
            else -> {
                throw IllegalStateException("GitHub returned HTTP ${latestResponse.status.value}.")
            }
        }

        val listUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases?per_page=10"
        val listResponse = httpClient.get(listUrl) {
            applyGitHubHeaders()
        }
        if (listResponse.status == HttpStatusCode.NotFound) {
            return null
        }
        if (!listResponse.status.isSuccess()) {
            throw IllegalStateException("GitHub returned HTTP ${listResponse.status.value}.")
        }

        val releases = listResponse.body<List<GitHubReleaseDto>>()
        val candidates = releases
            .filter { !it.draft }
            .sortedWith { a, b ->
                val aCode = UpdateVersionComparator.extractVersionCode(a.tagName, a.name, a.body)
                val bCode = UpdateVersionComparator.extractVersionCode(b.tagName, b.name, b.body)
                if (aCode != null && bCode != null && aCode != bCode) {
                    bCode.compareTo(aCode)
                } else {
                    UpdateVersionComparator.compareVersions(b.tagName, a.tagName)
                }
            }
        for (dto in candidates) {
            buildReleaseInfoWithMetadata(dto, supportedAbis)?.let { return it }
        }
        return null
    }

    /**
     * Downloads an APK securely over HTTPS to [destinationFile], streams progress, computes SHA-256,
     * and verifies against [expectedSha256] when provided.
     */
    suspend fun downloadApk(
        url: String,
        destinationFile: File,
        expectedSizeBytes: Long = 0L,
        expectedSha256: String? = null,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): DownloadedApkResult = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        require(trimmedUrl.startsWith("https://", ignoreCase = true)) {
            "Insecure update URL rejected. Updates must use HTTPS."
        }

        destinationFile.parentFile?.mkdirs()
        val partFile = File(destinationFile.parentFile, "${destinationFile.name}.part")
        if (partFile.exists()) partFile.delete()

        var actualSha256 = ""
        val normalizedExpectedSha = expectedSha256
            ?.removePrefix("sha256:")
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }

        try {
            httpClient.prepareGet(trimmedUrl) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Accept, "application/octet-stream")
            }.execute { response ->
                if (!response.status.isSuccess()) {
                    throw IllegalStateException("APK download failed (HTTP ${response.status.value}).")
                }

                val totalBytes = response.contentLength()?.takeIf { it > 0L } ?: expectedSizeBytes
                val channel = response.bodyAsChannel()
                val digest = MessageDigest.getInstance("SHA-256")

                val buffer = ByteArray(16 * 1024)
                var downloaded = 0L
                var lastReportedAt = 0L

                FileOutputStream(partFile).use { output ->
                    while (true) {
                        val read = channel.readAvailable(buffer, 0, buffer.size)
                        if (read == -1) break
                        if (read > 0) {
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportedAt >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportedAt = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                    }
                    output.flush()
                }

                onProgress(downloaded, totalBytes)
                if (downloaded <= 0L) {
                    throw IllegalStateException("Downloaded APK file is empty.")
                }

                actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (normalizedExpectedSha != null && actualSha256 != normalizedExpectedSha) {
                    throw IllegalStateException(
                        "Downloaded APK SHA-256 checksum verification failed."
                    )
                }
            }

            if (destinationFile.exists()) destinationFile.delete()
            if (!partFile.renameTo(destinationFile)) {
                partFile.copyTo(destinationFile, overwrite = true)
                partFile.delete()
            }

            DownloadedApkResult(
                file = destinationFile,
                sha256Hex = actualSha256,
                sha256Verified = normalizedExpectedSha != null
            )
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (t: Throwable) {
            partFile.delete()
            throw t
        }
    }

    private suspend fun buildReleaseInfoWithMetadata(
        dto: GitHubReleaseDto,
        supportedAbis: Array<String>
    ): AppReleaseInfo? {
        val baseInfo = toReleaseInfo(dto, supportedAbis) ?: return null

        var resolvedVersionCode = baseInfo.versionCode
        var resolvedSha256 = baseInfo.expectedSha256

        // Optional AGP output-metadata.json / version.json asset to read exact versionCode
        if (resolvedVersionCode == null || resolvedSha256 == null) {
            val metadataAsset = dto.assets.firstOrNull { asset ->
                val lower = asset.name.lowercase()
                (lower == "output-metadata.json" || lower == "version.json" || lower == "release-metadata.json") &&
                    asset.browserDownloadUrl.trim().startsWith("https://", ignoreCase = true)
            }
            if (metadataAsset != null) {
                runCatching {
                    val text = httpClient.get(metadataAsset.browserDownloadUrl.trim()) {
                        header(HttpHeaders.UserAgent, USER_AGENT)
                    }.takeIf { it.status.isSuccess() }?.bodyAsText()
                    if (!text.isNullOrBlank()) {
                        val agpMeta = runCatching {
                            metadataJson.decodeFromString<AgpOutputMetadataDto>(text)
                        }.getOrNull()
                        val agpCode = agpMeta?.elements?.firstOrNull()?.versionCode
                        if (resolvedVersionCode == null && agpCode != null && agpCode > 0L) {
                            resolvedVersionCode = agpCode
                        }

                        val customMeta = runCatching {
                            metadataJson.decodeFromString<ReleaseMetadataJsonDto>(text)
                        }.getOrNull()
                        val customCode = customMeta?.versionCode ?: customMeta?.versionCodeSnake
                        if (resolvedVersionCode == null && customCode != null && customCode > 0L) {
                            resolvedVersionCode = customCode
                        }
                        val metaSha = customMeta?.sha256
                            ?.removePrefix("sha256:")
                            ?.trim()
                            ?.lowercase()
                            ?.takeIf { it.length == 64 }
                        if (resolvedSha256 == null && metaSha != null) {
                            resolvedSha256 = metaSha
                        }
                    }
                }
            }
        }

        // Optional .sha256 checksum asset if GitHub asset digest and release body did not supply one
        if (resolvedSha256 == null) {
            val shaAsset = dto.assets.firstOrNull { asset ->
                val lower = asset.name.lowercase()
                (lower == "${baseInfo.apkName.lowercase()}.sha256" || lower.endsWith(".sha256")) &&
                    asset.browserDownloadUrl.trim().startsWith("https://", ignoreCase = true)
            }
            if (shaAsset != null) {
                runCatching {
                    val text = httpClient.get(shaAsset.browserDownloadUrl.trim()) {
                        header(HttpHeaders.UserAgent, USER_AGENT)
                    }.takeIf { it.status.isSuccess() }?.bodyAsText()
                    val parsed = Regex("""\b([a-fA-F0-9]{64})\b""")
                        .find(text.orEmpty())
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.lowercase()
                    if (parsed != null) {
                        resolvedSha256 = parsed
                    }
                }
            }
        }

        return baseInfo.copy(
            versionCode = resolvedVersionCode,
            expectedSha256 = resolvedSha256
        )
    }

    fun toReleaseInfo(
        dto: GitHubReleaseDto,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS ?: emptyArray()
    ): AppReleaseInfo? {
        val rawTag = dto.tagName.trim()
        val versionName = UpdateVersionComparator.normalizeVersion(rawTag)
        if (versionName.isBlank()) return null

        val apkAsset = selectApkAsset(dto.assets, supportedAbis) ?: return null
        val sha256FromDigest = apkAsset.digest
            ?.trim()
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
        val sha256FromBody = UpdateVersionComparator.extractSha256FromText(dto.body)
        val versionCode = UpdateVersionComparator.extractVersionCode(
            tagName = rawTag,
            releaseName = dto.name,
            body = dto.body
        )

        return AppReleaseInfo(
            versionName = versionName,
            versionCode = versionCode,
            tagName = rawTag,
            title = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: "NOIR $rawTag",
            releaseNotes = dto.body?.trim().orEmpty().ifBlank {
                "Includes stability improvements, bug fixes, and performance enhancements."
            },
            apkName = apkAsset.name,
            apkDownloadUrl = apkAsset.browserDownloadUrl.trim(),
            apkSizeBytes = apkAsset.size,
            expectedSha256 = sha256FromDigest ?: sha256FromBody,
            htmlUrl = dto.htmlUrl?.trim().orEmpty(),
            publishedAt = dto.publishedAt
        )
    }

    fun selectApkAsset(
        assets: List<GitHubAssetDto>,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS ?: emptyArray()
    ): GitHubAssetDto? {
        val httpsApks = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.trim().startsWith("https://", ignoreCase = true)
        }
        if (httpsApks.isEmpty()) return null
        if (httpsApks.size == 1) return httpsApks.first()

        // 1. Prefer universal release APK
        httpsApks.firstOrNull { asset ->
            val lower = asset.name.lowercase()
            lower.contains("universal") && !lower.contains("debug")
        }?.let { return it }

        // 2. Prefer matching device ABI (in priority order)
        for (abi in supportedAbis) {
            val lowerAbi = abi.lowercase()
            httpsApks.firstOrNull { asset ->
                val lower = asset.name.lowercase()
                lower.contains(lowerAbi) && !lower.contains("debug")
            }?.let { return it }
        }

        // 3. Fallback to any non-debug APK, then any APK
        return httpsApks.firstOrNull { !it.name.contains("debug", ignoreCase = true) }
            ?: httpsApks.first()
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyGitHubHeaders() {
        header(HttpHeaders.Accept, "application/vnd.github+json")
        header(HttpHeaders.UserAgent, USER_AGENT)
        header("X-GitHub-Api-Version", "2022-11-28")
    }

    companion object {
        private val USER_AGENT = "NOIR-Android/${BuildConfig.VERSION_NAME}"
    }
}
