package io.github.citynanflower.deepseekchat.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(
    val status: Int,
    message: String,
) : IOException(message)

data class UploadedFile(
    val id: String,
    val sizeBytes: Long,
    val filename: String,
    val mimeType: String,
)

data class BalanceInfo(
    val currency: String,
    val totalBalance: String,
    val grantedBalance: String,
    val toppedUpBalance: String,
)

data class AccountBalance(
    val available: Boolean,
    val balances: List<BalanceInfo>,
)

/**
 * DeepSeek 官方 API 客户端（Android 端直连）。
 *
 * - 聊天走 Anthropic 兼容 Messages 流（SSE），与官方 App/网页同协议；
 * - 语音走 /v1/tools/asr 与 /v1/tools/tts；
 * - 不做任何代理中转，API Key 只在本机使用。
 */
class DeepSeekClient(
    private val baseUrl: String = DEFAULT_ORIGIN,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // SSE 长连接
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // 附件上传单独放宽到官方 120s 上传窗口：100MB 文档在慢网下 60s 会被写超时打断
    private val uploadHttp = http.newBuilder()
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /**
     * 时区解析：按出口 IP 取所在时区（ipapi.co，纯文本返回）；失败/离线回落设备时区。
     * 只发一次 HTTPS 请求，不含任何用户内容；结果进程内缓存。
     * 用途：latest_reminder 的日期/星期不能跟随系统时区（设备语言 en-US 不等于在美国）。
     */
    @Volatile
    private var timeZoneCache: java.time.ZoneId? = null

    fun timeZone(): java.time.ZoneId = timeZoneCache ?: java.time.ZoneId.systemDefault()

    suspend fun refreshTimeZone(): java.time.ZoneId = withContext(Dispatchers.IO) {
        timeZoneCache?.let { return@withContext it }
        val probe = http.newBuilder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .build()
        fun fetchText(url: String): String? = runCatching {
            val request = Request.Builder().url(url).header("Accept", "*/*").build()
            probe.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()

        // 1) ipapi.co：纯文本 IANA 时区
        val fromIpapi = runCatching {
            fetchText("https://ipapi.co/timezone/")?.trim()?.let { java.time.ZoneId.of(it) }
        }.getOrNull()
        // 2) worldtimeapi：JSON 里的 timezone 字段
        val fromWorldTime = if (fromIpapi != null) null else runCatching {
            val raw = fetchText("https://worldtimeapi.org/api/ip") ?: return@runCatching null
            val zone = raw.substringAfter("\"timezone\"", "")
                .substringAfter(':', "")
                .trim()
                .trim('"')
                .substringBefore('"')
                .takeIf { it.isNotBlank() }
            zone?.let { java.time.ZoneId.of(it) }
        }.getOrNull()
        // 3) Cloudflare trace：只给国家码；中国 → 北京时间（其余回落设备时区）
        val fromCountry = if (fromIpapi != null || fromWorldTime != null) null else runCatching {
            val trace = fetchText("https://www.cloudflare.com/cdn-cgi/trace") ?: return@runCatching null
            val loc = trace.lineSequence().firstOrNull { it.startsWith("loc=") }?.removePrefix("loc=")?.trim()
            if (loc == "CN") java.time.ZoneId.of("Asia/Shanghai") else null
        }.getOrNull()

        val resolved = fromIpapi
            ?: fromWorldTime
            ?: fromCountry
            ?: java.time.ZoneId.systemDefault()
        timeZoneCache = resolved
        resolved
    }

    /** GET /models：只校验 Key，不产生费用。 */
    suspend fun verifyKey(apiKey: String): Unit = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/models")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(response.code, readErrorMessage(response.body?.string().orEmpty()))
            }
        }
    }

    /**
     * POST /anthropic/v1/messages，逐事件产出 SSE。
     * 收集器取消时同步取消底层 Call；message_stop 后正常结束。
     */
    fun streamMessage(
        apiKey: String,
        body: JsonObject,
        hasFiles: Boolean = false,
    ): Flow<StreamEvent> = callbackFlow {
        val request = Request.Builder()
            .url("$baseUrl/anthropic/v1/messages")
            .header("x-api-key", apiKey)
            .apply {
                if (hasFiles) header("anthropic-beta", FILES_BETA)
            }
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(JSON))
            .build()
        val call = http.newCall(request)
        val worker = Thread {
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw ApiException(
                            response.code,
                            readErrorMessage(response.body?.string().orEmpty()),
                        )
                    }
                    val contentType = response.header("Content-Type").orEmpty()
                    if (!contentType.contains("text/event-stream")) {
                        throw ApiException(
                            response.code,
                            "服务端未返回事件流（$contentType）",
                        )
                    }
                    val source = response.body?.source()
                        ?: throw ApiException(response.code, "响应体为空")
                    val data = StringBuilder()
                    while (true) {
                        val line = source.readUtf8Line() ?: break
                        if (line.isEmpty()) {
                            if (data.isNotEmpty()) {
                                val event = parseEvent(data.toString())
                                data.setLength(0)
                                if (event != null) {
                                    trySend(event)
                                    if (event.type == "message_stop") break
                                }
                            }
                            continue
                        }
                        if (line.startsWith("data:")) {
                            if (data.isNotEmpty()) data.append('\n')
                            data.append(line.removePrefix("data:").trimStart())
                        }
                    }
                }
                close()
            } catch (error: Throwable) {
                if (!call.isCanceled()) close(error)
            }
        }
        worker.isDaemon = true
        worker.name = "deepseek-sse"
        worker.start()
        awaitClose { call.cancel() }
    }

    /** POST /anthropic/v1/files：上传附件，返回 file_id。 */
    suspend fun uploadFile(
        apiKey: String,
        filename: String,
        mimeType: String,
        bytes: ByteArray,
        purpose: String? = null,
    ): UploadedFile = withContext(Dispatchers.IO) {
        val form = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .apply { purpose?.let { addFormDataPart("purpose", it) } }
            .addFormDataPart(
                "file",
                filename,
                bytes.toRequestBody(mimeType.toMediaType()),
            )
            .build()
        val request = Request.Builder()
            .url("$baseUrl/anthropic/v1/files")
            .header("x-api-key", apiKey)
            .header("anthropic-beta", FILES_BETA)
            .post(form)
            .build()
        uploadHttp.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, readErrorMessage(raw))
            val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw ApiException(response.code, "文件上传响应格式无效")
            UploadedFile(
                id = root.stringOrNull("id") ?: throw ApiException(response.code, "文件上传未返回 id"),
                sizeBytes = root["size_bytes"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: bytes.size.toLong(),
                filename = root.stringOrNull("filename") ?: filename,
                mimeType = root.stringOrNull("mime_type") ?: mimeType,
            )
        }
    }

    /** DELETE /anthropic/v1/files/{id}；失败静默，不影响本地会话。 */
    suspend fun deleteFile(apiKey: String, fileId: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/anthropic/v1/files/${java.net.URLEncoder.encode(fileId, "UTF-8")}")
            .header("x-api-key", apiKey)
            .header("anthropic-beta", FILES_BETA)
            .delete()
            .build()
        runCatching { http.newCall(request).execute().use { } }
    }

    /** GET /user/balance：查询余额与账号可用性。 */
    suspend fun fetchBalance(apiKey: String): AccountBalance = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/user/balance")
            .header("Authorization", "Bearer $apiKey")
            .get()
            .build()
        uploadHttp.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, readErrorMessage(raw))
            val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw ApiException(response.code, "余额响应格式无效")
            AccountBalance(
                available = root["is_available"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                balances = (root["balance_infos"] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { item ->
                    val obj = item as? JsonObject ?: return@mapNotNull null
                    BalanceInfo(
                        currency = obj.stringOrNull("currency") ?: "",
                        totalBalance = obj.stringOrNull("total_balance") ?: "0",
                        grantedBalance = obj.stringOrNull("granted_balance") ?: "0",
                        toppedUpBalance = obj.stringOrNull("topped_up_balance") ?: "0",
                    )
                },
            )
        }
    }

    /** POST /v1/tools/asr：WAV/OGG，单声道 16-bit，≤120s、≤8MiB。 */
    suspend fun transcribe(apiKey: String, audio: ByteArray): String = withContext(Dispatchers.IO) {
        val form = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "recording.wav",
                audio.toRequestBody("audio/wav".toMediaType()),
            )
            .build()
        val request = Request.Builder()
            .url("$baseUrl/v1/tools/asr")
            .header("Authorization", "Bearer $apiKey")
            .post(form)
            .build()
        uploadHttp.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw ApiException(response.code, readErrorMessage(raw))
            val text = runCatching {
                Json.parseToJsonElement(raw).jsonObject["text"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            text ?: throw ApiException(response.code, "ASR 响应格式无效")
        }
    }

    /** POST /v1/tools/tts：返回裸 PCM（24kHz / 单声道 / 16-bit LE）。 */
    suspend fun synthesize(
        apiKey: String,
        text: String,
        voiceId: String,
    ): ByteArray = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("text", text)
            put("voice_id", voiceId)
            put("format", "pcm")
            put("filter_markdown", true)
        }
        val request = Request.Builder()
            .url("$baseUrl/v1/tools/tts")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON))
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(
                    response.code,
                    readErrorMessage(response.body?.string().orEmpty()),
                )
            }
            response.body?.bytes() ?: throw ApiException(response.code, "TTS 响应体为空")
        }
    }

    /**
     * POST /v1/tools/tts：流式读取裸 PCM（边收边播，首帧到达即出声）。
     * 阻塞式 read/close，请在 IO 线程调用；close() 立即断开（用于打断）。
     */
    fun synthesizeStream(apiKey: String, text: String, voiceId: String): TtsStream {
        val payload = buildJsonObject {
            put("text", text)
            put("voice_id", voiceId)
            put("format", "pcm")
            put("filter_markdown", true)
        }
        val request = Request.Builder()
            .url("$baseUrl/v1/tools/tts")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON))
            .build()
        val call = http.newCall(request)
        val response = call.execute()
        if (!response.isSuccessful) {
            val raw = response.body?.string().orEmpty()
            response.close()
            throw ApiException(response.code, readErrorMessage(raw))
        }
        val source = response.body?.source() ?: run {
            response.close()
            throw ApiException(response.code, "TTS 响应体为空")
        }
        return TtsStream(call, source, response)
    }

    private fun parseEvent(raw: String): StreamEvent? {
        val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
        val error = (root["error"] as? JsonObject)
            ?.stringOrNull("message")
        if (!error.isNullOrBlank()) throw ApiException(0, error)
        val type = root.stringOrNull("type") ?: return null
        return StreamEvent(type, root, System.currentTimeMillis())
    }

    private fun readErrorMessage(raw: String): String {
        val parsed = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
        val message = (parsed?.get("error") as? JsonObject)?.stringOrNull("message")
        return message?.takeIf { it.isNotBlank() } ?: raw.ifBlank { "请求失败" }
    }

    companion object {
        const val DEFAULT_ORIGIN = "https://api.deepseek.com"
        private const val FILES_BETA = "files-api-2025-04-14"
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

/** 流式 TTS 响应：阻塞式逐块读取裸 PCM；close() 断开连接并释放资源。 */
class TtsStream(
    private val call: okhttp3.Call,
    private val source: okio.BufferedSource,
    private val response: okhttp3.Response,
) {
    /** 读取下一块到 buffer；返回读取字节数，流结束返回 -1。 */
    fun read(buffer: ByteArray): Int = source.read(buffer, 0, buffer.size).toInt()

    fun close() {
        runCatching { source.close() }
        runCatching { call.cancel() }
        response.close()
    }
}
