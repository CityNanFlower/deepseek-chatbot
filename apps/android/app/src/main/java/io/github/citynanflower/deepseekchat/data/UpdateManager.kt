package io.github.citynanflower.deepseekchat.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.citynanflower.deepseekchat.BuildConfig
import io.github.citynanflower.deepseekchat.ui.i18n.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class UpdatePhase {
    Idle,
    Checking,
    Available,
    Downloading,
    Verifying,
    PermissionRequired,
    ReadyToInstall,
    Error,
}

data class UpdateState(
    val phase: UpdatePhase = UpdatePhase.Idle,
    val release: GitHubRelease? = null,
    val version: String = "",
    val manual: Boolean = false,
    val progress: Float? = null,
    val error: String? = null,
) {
    val visible: Boolean get() = phase != UpdatePhase.Idle

    val busy: Boolean
        get() = phase == UpdatePhase.Checking || phase == UpdatePhase.Downloading || phase == UpdatePhase.Verifying
}

/**
 * 应用内更新：检查（含 API 代理回退）、下载（含下载代理回退）、完整性/签名校验、系统安装器。
 *
 * 安全边界：任何来源下载的 APK 都必须通过 sha256（若 Release 提供）、包名、签名证书与
 * versionCode 校验；代理失败不会绕过校验。debug 包不提供应用内安装。
 */
class UpdateManager(
    context: Context,
    private val settings: SettingsStore,
    private val notify: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var activeCall: okhttp3.Call? = null
    private var partFile: File? = null
    private var deferredTag: String? = null

    fun autoCheck() {
        if (BuildConfig.DEBUG) return
        if (System.currentTimeMillis() - settings.lastUpdateCheckAt < AUTO_CHECK_INTERVAL_MS) return
        check(manual = false)
    }

    fun check(manual: Boolean) {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return
        if (!manual && BuildConfig.DEBUG) return
        _state.value = UpdateState(phase = UpdatePhase.Checking, manual = manual)
        if (manual) notify(tr("正在检查更新…"))
        checkJob = scope.launch {
            settings.lastUpdateCheckAt = System.currentTimeMillis()
            val result = UpdateChecker.check(
                repo = BuildConfig.GITHUB_REPO,
                currentVersion = BuildConfig.VERSION_NAME,
                apiBases = apiBases(),
            )
            currentCoroutineContext().ensureActive()
            when (result) {
                is UpdateResult.Available -> {
                    val tag = result.version
                    val skipped = tag == settings.skippedUpdateTag || tag == deferredTag
                    if (!manual && skipped) {
                        _state.value = UpdateState()
                        return@launch
                    }
                    _state.value = UpdateState(
                        phase = UpdatePhase.Available,
                        release = result.release,
                        version = tag,
                        manual = manual,
                    )
                }

                UpdateResult.UpToDate -> {
                    _state.value = UpdateState()
                    if (manual) notify(tr("当前已是最新版本"))
                }

                is UpdateResult.Failed -> {
                    _state.value = UpdateState()
                    if (manual) notify(tr("检查更新失败：%s").format(describe(result)))
                }
            }
        }
    }

    /** 回到前台：从「安装未知应用」设置返回后自动续跑；从系统安装器返回后收起弹窗。 */
    fun onForeground() {
        when (_state.value.phase) {
            UpdatePhase.PermissionRequired -> {
                if (canInstallPackages()) {
                    _state.value = _state.value.copy(phase = UpdatePhase.Available)
                    downloadAndInstall()
                }
            }

            UpdatePhase.ReadyToInstall -> _state.value = UpdateState()
            else -> autoCheck()
        }
    }

    fun dismiss() {
        val tag = _state.value.version
        if (tag.isNotBlank()) deferredTag = tag
        checkJob?.cancel()
        cancelDownload()
        _state.value = UpdateState()
    }

    fun skipCurrentVersion() {
        val tag = _state.value.version
        if (tag.isNotBlank()) {
            settings.skippedUpdateTag = tag
            deferredTag = tag
        }
        cancelDownload()
        _state.value = UpdateState()
        notify(tr("已跳过该版本"))
    }

    /** 清理缓存前调用：停止下载并收起进行中的弹窗，避免清理后状态悬空。 */
    fun cancelForCacheClear() {
        cancelDownload()
        if (_state.value.phase == UpdatePhase.Downloading || _state.value.phase == UpdatePhase.Verifying) {
            _state.value = UpdateState()
        }
    }

    fun downloadAndInstall() {
        val current = _state.value
        val release = current.release ?: return
        if (BuildConfig.DEBUG) {
            notify(tr("调试包不支持应用内安装"))
            return
        }
        if (!canInstallPackages()) {
            _state.value = current.copy(phase = UpdatePhase.PermissionRequired)
            openInstallPermissionSettings()
            return
        }
        if (downloadJob?.isActive == true) return
        _state.value = current.copy(phase = UpdatePhase.Downloading, progress = 0f, error = null)
        downloadJob = scope.launch { download(release, current.version) }
    }

    fun retry() {
        if (_state.value.release != null) downloadAndInstall() else check(manual = true)
    }

    /** 下载失败/校验失败时的浏览器兜底。 */
    fun browserUrl(): String {
        val release = _state.value.release
        return release?.assets
            ?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank() }
            ?.downloadUrl
            ?: release?.htmlUrl?.takeIf { it.isNotBlank() }
            ?: "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest"
    }

    fun close() {
        cancelDownload()
        checkJob?.cancel()
        scope.cancel()
    }

    private suspend fun download(release: GitHubRelease, version: String) {
        val apk = release.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
        } ?: run {
            fail(tr("安装包不存在"))
            return
        }
        val shaAsset = release.assets.firstOrNull {
            it.name.endsWith(".sha256", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        // 只保留本次更新文件，避免旧包长期占用
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "$version.apk.part")
        partFile = part
        val target = File(dir, "$version.apk")
        try {
            val expected = shaAsset?.let { fetchSmallText(it.downloadUrl)?.let(::parseSha256) }
            if (!downloadTo(apk.downloadUrl, part)) {
                part.delete()
                if (currentCoroutineContext().isActive) fail(tr("下载失败，请稍后重试"))
                return
            }
            _state.value = _state.value.copy(phase = UpdatePhase.Verifying, progress = null)
            val digest = sha256(part)
            if (expected != null && !expected.equals(digest, ignoreCase = true)) {
                part.delete()
                fail(tr("安装包校验失败，请重试"))
                return
            }
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            partFile = null
            val problem = verifyApk(target)
            if (problem != null) {
                target.delete()
                fail(problem)
                return
            }
            install(target)
        } catch (error: CancellationException) {
            part.delete()
            throw error
        } catch (error: Throwable) {
            part.delete()
            if (currentCoroutineContext().isActive) {
                fail(tr("下载失败：%s").format(error.message.orEmpty()))
            }
        }
    }

    private suspend fun downloadTo(url: String, target: File): Boolean {
        val sources = buildList {
            add(url)
            proxies().forEach { add(it.trimEnd('/') + "/" + url) }
        }
        for (source in sources) {
            if (!currentCoroutineContext().isActive) return false
            val ok = withContext(Dispatchers.IO) { fetchToFile(source, target) }
            if (ok) return true
            target.delete()
        }
        return false
    }

    private suspend fun fetchToFile(source: String, target: File): Boolean {
        val call = http.newCall(
            Request.Builder()
                .url(source)
                .header("User-Agent", USER_AGENT)
                .build(),
        )
        activeCall = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                if (body.contentType()?.toString()?.contains("text/html", ignoreCase = true) == true) {
                    return false
                }
                val total = body.contentLength()
                target.parentFile?.mkdirs()
                FileOutputStream(target).use { out ->
                    var written = 0L
                    var lastTick = 0L
                    val buffer = ByteArray(64 * 1024)
                    body.byteStream().use { input ->
                        while (true) {
                            if (!currentCoroutineContext().isActive) return false
                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read > 0) {
                                out.write(buffer, 0, read)
                                written += read
                                val now = System.currentTimeMillis()
                                if (now - lastTick >= 120) {
                                    lastTick = now
                                    _state.value = _state.value.copy(
                                        progress = if (total > 0) {
                                            (written.toFloat() / total).coerceIn(0f, 1f)
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            // 防止代理返回 HTML 错误页被当成 APK
            val magic = ByteArray(2)
            target.inputStream().use { it.read(magic) }
            if (magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte()) {
                target.delete()
                return false
            }
            _state.value = _state.value.copy(progress = 1f)
            return true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            return false
        } finally {
            activeCall = null
        }
    }

    private suspend fun fetchSmallText(url: String): String? {
        val sources = buildList {
            add(url)
            proxies().forEach { add(it.trimEnd('/') + "/" + url) }
        }
        for (source in sources) {
            if (!currentCoroutineContext().isActive) return null
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val call = http.newCall(
                        Request.Builder().url(source).header("User-Agent", USER_AGENT).build(),
                    )
                    activeCall = call
                    try {
                        call.execute().use { response ->
                            if (!response.isSuccessful) return@use null
                            val body = response.body ?: return@use null
                            val buffer = ByteArray(8192)
                            val read = body.byteStream().use { it.read(buffer) }
                            if (read <= 0) null else String(buffer, 0, read, Charsets.UTF_8)
                        }
                    } finally {
                        activeCall = null
                    }
                }.getOrNull()
            }
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun verifyApk(file: File): String? {
        val pm = appContext.packageManager
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return tr("安装包无法解析")
        if (archive.packageName != appContext.packageName) {
            return tr("安装包与当前应用不匹配")
        }
        if (versionCodeOf(archive) <= versionCodeOf(pm.getPackageInfo(appContext.packageName, flags))) {
            return tr("安装包版本过旧")
        }
        val archiveSigners = signerDigests(archive)
        val installedSigners = signerDigests(pm.getPackageInfo(appContext.packageName, flags))
        if (archiveSigners.isEmpty() || installedSigners.isEmpty() || archiveSigners.intersect(installedSigners).isEmpty()) {
            return tr("安装包签名与应用不一致")
        }
        return null
    }

    private fun install(file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            _state.value = _state.value.copy(phase = UpdatePhase.ReadyToInstall, progress = null)
        }.onFailure {
            fail(tr("无法启动安装器：%s").format(it.message.orEmpty()))
        }
    }

    private fun canInstallPackages(): Boolean =
        appContext.packageManager.canRequestPackageInstalls()

    private fun openInstallPermissionSettings() {
        runCatching {
            appContext.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            fail(tr("无法打开安装权限设置"))
        }
    }

    private fun cancelDownload() {
        activeCall?.cancel()
        activeCall = null
        downloadJob?.cancel()
        downloadJob = null
        partFile?.delete()
        partFile = null
    }

    private fun fail(message: String) {
        _state.value = _state.value.copy(phase = UpdatePhase.Error, error = message, progress = null)
    }

    private fun describe(result: UpdateResult.Failed): String = when (result.reason) {
        FailureReason.NotConfigured -> tr("仓库未配置")
        FailureReason.Network -> tr("网络错误")
        FailureReason.Http -> result.detail.ifBlank { tr("网络错误") }
    }

    private fun apiBases(): List<String> =
        BuildConfig.UPDATE_API_BASES.split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("https://api.github.com") }

    private fun proxies(): List<String> =
        BuildConfig.UPDATE_DOWNLOAD_PROXIES.split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }

    companion object {
        private const val AUTO_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val USER_AGENT = "ChatBot-for-DeepSeek"

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(256 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        private fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        private fun parseSha256(text: String): String? =
            Regex("(?i)\\b[0-9a-f]{64}\\b").find(text)?.value?.lowercase()

        @Suppress("DEPRECATION")
        private fun versionCodeOf(info: PackageInfo): Long =
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

        private fun signerDigests(info: PackageInfo): Set<String> {
            val signatures = if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION") info.signatures
            } ?: return emptySet()
            return signatures.map { sha256(it.toByteArray()) }.toSet()
        }
    }
}
