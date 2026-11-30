package io.github.citynanflower.deepseekchat.data

import io.github.citynanflower.deepseekchat.update.isNewerVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAsset> = emptyList(),
)

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data class Available(val release: GitHubRelease, val version: String) : UpdateResult
    data class Failed(val reason: FailureReason, val detail: String = "") : UpdateResult
}

enum class FailureReason {
    /** BuildConfig.GITHUB_REPO 为空 */
    NotConfigured,
    /** HTTP 非 2xx（404 = 仓库/Release 尚未建立） */
    Http,
    /** 网络/解析异常 */
    Network,
}

/**
 * 检查更新：GitHub Releases API（只读、无鉴权）。
 * 只取 latest（正式版）；预发布版本不会自动提示。网络失败不打扰用户，只提示。
 */
object UpdateChecker {
    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * @param apiBases API 基址，按顺序尝试。默认直连 GitHub；可传国内代理前缀
     *   （如 `https://gh-proxy.com/https://api.github.com`）作为回退。
     */
    suspend fun check(
        repo: String,
        currentVersion: String,
        apiBases: List<String> = DEFAULT_API_BASES,
    ): UpdateResult = withContext(Dispatchers.IO) {
        if (repo.isBlank()) return@withContext UpdateResult.Failed(FailureReason.NotConfigured)
        var lastFailure: UpdateResult.Failed = UpdateResult.Failed(FailureReason.Network, "no source")
        for (rawBase in apiBases.map { it.trim().trimEnd('/') }.filter { it.isNotBlank() }) {
            val request = Request.Builder()
                .url("$rawBase/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ChatBot-for-DeepSeek")
                .build()
            val result = runCatching {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@use UpdateResult.Failed(FailureReason.Http, "HTTP ${response.code}")
                    }
                    val raw = response.body?.string().orEmpty()
                    val release = json.decodeFromString<GitHubRelease>(raw)
                    val latest = release.tagName.removePrefix("v").ifBlank { release.name }
                    if (isNewerVersion(latest, currentVersion)) {
                        UpdateResult.Available(release, latest)
                    } else {
                        UpdateResult.UpToDate
                    }
                }
            }.getOrElse { error ->
                UpdateResult.Failed(FailureReason.Network, error.message.orEmpty())
            }
            if (result !is UpdateResult.Failed) return@withContext result
            lastFailure = result
        }
        lastFailure
    }

    /** 直连优先；代理不可用时仍能退回直连结果。 */
    private val DEFAULT_API_BASES = listOf("https://api.github.com")
}
