package io.github.citynanflower.deepseekchat.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET
import io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.context.BUDGET_FOLLOW
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.local.localJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 本机设置 + API Key（对齐 Web `services/settings.ts`）。
 *
 * API Key 使用 Android Keystore AES-256-GCM 加密后存入**独立** SharedPreferences（deepseek-secret），
 * 并从系统云备份/换机迁移中排除；解密失败（换机/清除 Keystore）返回 null，让用户重新输入，绝不回退明文。
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("deepseek-settings", Context.MODE_PRIVATE)
    private val secretPrefs = context.getSharedPreferences("deepseek-secret", Context.MODE_PRIVATE)

    init {
        // 迁移旧版本：Key 曾与设置同文件（会随系统备份）。复制到独立文件后从旧文件删除。
        prefs.getString(KEY_API_KEY, null)?.let {
            secretPrefs.edit().putString(KEY_API_KEY, it).apply()
            prefs.edit().remove(KEY_API_KEY).apply()
        }
    }

    // -----------------------------------------------------------------------
    // API Key
    // -----------------------------------------------------------------------

    fun apiKey(): String? {
        val stored = secretPrefs.getString(KEY_API_KEY, null) ?: return null
        return decrypt(stored)
    }

    fun setApiKey(value: String?) {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) {
            secretPrefs.edit().remove(KEY_API_KEY).apply()
            prefs.edit().remove(KEY_API_KEY).apply()
            return
        }
        secretPrefs.edit().putString(KEY_API_KEY, encrypt(text)).apply()
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    fun hasApiKey(): Boolean = !apiKey().isNullOrBlank()

    var onboarded: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDED, value).apply()

    // 余额缓存：退出重进先显示上次结果，刷新再联网（用户要求不丢余额）
    var balanceCache: String?
        get() = prefs.getString(KEY_BALANCE_CACHE, null)
        set(value) = prefs.edit().putString(KEY_BALANCE_CACHE, value).apply()

    // -----------------------------------------------------------------------
    // 对话开关
    // -----------------------------------------------------------------------

    var thinking: Boolean
        get() = prefs.getBoolean(KEY_THINKING, false)
        set(value) = prefs.edit().putBoolean(KEY_THINKING, value).apply()

    var search: Boolean
        get() = prefs.getBoolean(KEY_SEARCH, false)
        set(value) = prefs.edit().putBoolean(KEY_SEARCH, value).apply()

    // -----------------------------------------------------------------------
    // 外观 / 语言
    // -----------------------------------------------------------------------

    var theme: String
        get() = prefs.getString(KEY_THEME, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var locale: String
        get() = prefs.getString(KEY_LOCALE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_LOCALE, value).apply()

    /** 手动字号档位（官方 -2..4，标准=0）；跟随系统时此值冻结为上次手动档 */
    var fontSizeLevel: Int
        get() = prefs.getInt(KEY_FONT_LEVEL, STANDARD_FONT_LEVEL)
        set(value) = prefs.edit().putInt(KEY_FONT_LEVEL, value.coerceIn(-2, 4)).apply()

    var fontSizeFollowSystem: Boolean
        get() = prefs.getBoolean(KEY_FONT_FOLLOW, true)
        set(value) = prefs.edit().putBoolean(KEY_FONT_FOLLOW, value).apply()

    // -----------------------------------------------------------------------
    // 语音
    // -----------------------------------------------------------------------

    var ttsVoice: String
        get() = prefs.getString(KEY_TTS_VOICE, "stella") ?: "stella"
        set(value) = prefs.edit().putString(KEY_TTS_VOICE, value).apply()

    var autoReadAloud: Boolean
        get() = prefs.getBoolean(KEY_AUTO_READ, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_READ, value).apply()

    // -----------------------------------------------------------------------
    // 检查更新
    // -----------------------------------------------------------------------

    /** 上次检查时间（毫秒），用于 24 小时节流；自动与手动共用 */
    var lastUpdateCheckAt: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_AT, value).apply()

    /** 用户「跳过此版本」的 tag（无 v 前缀）；null 表示未跳过 */
    var skippedUpdateTag: String?
        get() = prefs.getString(KEY_SKIPPED_UPDATE_TAG, null)
        set(value) = prefs.edit().putString(KEY_SKIPPED_UPDATE_TAG, value).apply()

    // -----------------------------------------------------------------------
    // 账号资料（仅本机）
    // -----------------------------------------------------------------------

    var userName: String
        get() = prefs.getString(KEY_USER_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_NAME, value).apply()

    /** 头像文件路径（应用私有目录）；null 表示无头像。 */
    var avatarPath: String?
        get() = prefs.getString(KEY_AVATAR, null)
        set(value) = prefs.edit().putString(KEY_AVATAR, value).apply()

    // -----------------------------------------------------------------------
    // 行为偏好
    // -----------------------------------------------------------------------

    var thinkingAutoCollapse: Boolean
        get() = prefs.getBoolean(KEY_THINKING_COLLAPSE, true)
        set(value) = prefs.edit().putBoolean(KEY_THINKING_COLLAPSE, value).apply()

    /** 未成年人模式：按出生年月验证后开启/关闭（仅本机保存） */
    var minorMode: Boolean
        get() = prefs.getBoolean(KEY_MINOR_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_MINOR_MODE, value).apply()

    /** 已验证的出生年/月（0 / 0 = 尚未设置），用于官方「修改」态回显 */
    var birthYear: Int
        get() = prefs.getInt(KEY_BIRTH_YEAR, 0)
        set(value) = prefs.edit().putInt(KEY_BIRTH_YEAR, value).apply()

    var birthMonth: Int
        get() = prefs.getInt(KEY_BIRTH_MONTH, 0)
        set(value) = prefs.edit().putInt(KEY_BIRTH_MONTH, value).apply()

    var defaultMode: String
        get() = prefs.getString(KEY_DEFAULT_MODE, ModeId.Chat.wire) ?: ModeId.Chat.wire
        set(value) = prefs.edit().putString(KEY_DEFAULT_MODE, value).apply()

    var createModelTier: String
        get() = prefs.getString(KEY_CREATE_TIER, CreateTier.Flash.wire) ?: CreateTier.Flash.wire
        set(value) = prefs.edit().putString(KEY_CREATE_TIER, value).apply()

    /** 创作模式全局采样温度（0.85–1.00）：个性化里统一调整，不再占用输入区工具条 */
    var createTemperature: Double
        get() = prefs.getFloat(KEY_CREATE_TEMPERATURE, 1.0f).toDouble().coerceIn(0.85, 1.0)
        set(value) = prefs.edit().putFloat(KEY_CREATE_TEMPERATURE, value.toFloat().coerceIn(0.85f, 1.0f)).apply()

    var showModeSelector: Boolean
        get() = prefs.getBoolean(KEY_SHOW_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_MODE, value).apply()

    var haptics: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var contextBudget: String
        // 默认「跟随模式」：极速 64K、专家/创作 128K；用户可覆盖成固定档位（§25.3）
        get() = prefs.getString(KEY_CONTEXT_BUDGET, BUDGET_FOLLOW) ?: BUDGET_FOLLOW
        set(value) = prefs.edit().putString(KEY_CONTEXT_BUDGET, value).apply()

    var contextBudgetCustomK: Int
        get() = prefs.getInt(KEY_CONTEXT_BUDGET_CUSTOM_K, 128).coerceIn(16, 512)
        set(value) = prefs.edit().putInt(KEY_CONTEXT_BUDGET_CUSTOM_K, value.coerceIn(16, 512)).apply()

    var contextManagerEnabled: Boolean
        get() = prefs.getBoolean(KEY_CONTEXT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_CONTEXT_ENABLED, value).apply()

    var autoMemory: Boolean
        get() = prefs.getBoolean(KEY_AUTO_MEMORY, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_MEMORY, value).apply()

    /** 位置只用于智能搜索的地域提示；null 表示未设置。 */
    var location: String?
        get() = prefs.getString(KEY_LOCATION, null)
        set(value) = prefs.edit().putString(KEY_LOCATION, value).apply()

    var lastWelcomeMode: String
        get() = prefs.getString(KEY_LAST_WELCOME_MODE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_WELCOME_MODE, value).apply()

    // -----------------------------------------------------------------------
    // 回答反馈（喜欢 / 不喜欢）
    // -----------------------------------------------------------------------

    /**
     * 消息反馈只保存在本机（key = 消息 id）：`like` / `dislike`，
     * 可附带不喜欢原因与补充说明。本客户端没有官方反馈通道，不上传任何内容。
     */
    fun messageFeedback(messageId: String): String? =
        prefs.getString("feedback:$messageId", null)

    fun setMessageFeedback(messageId: String, value: String?, note: String? = null) {
        val editor = prefs.edit()
        if (value == null) {
            editor.remove("feedback:$messageId").remove("feedback-note:$messageId")
        } else {
            editor.putString("feedback:$messageId", value)
            if (note.isNullOrBlank()) editor.remove("feedback-note:$messageId")
            else editor.putString("feedback-note:$messageId", note)
        }
        editor.apply()
    }

    fun feedbackNote(messageId: String): String? =
        prefs.getString("feedback-note:$messageId", null)

    /** 不喜欢的改进项按会话积累，后续请求的 system 末尾注入（真正影响回答）。 */
    fun addFeedbackHint(sessionId: String, hint: String) {
        if (sessionId.isBlank() || hint.isBlank()) return
        val key = "feedback-hints:$sessionId"
        val current = prefs.getString(key, "").orEmpty()
        val list = current.split('\u0001').filter { it.isNotBlank() }.toMutableList()
        if (list.none { it == hint }) list.add(hint)
        prefs.edit().putString(key, list.joinToString("\u0001")).apply()
    }

    fun feedbackHints(sessionId: String): List<String> =
        prefs.getString("feedback-hints:$sessionId", "").orEmpty()
            .split('\u0001').filter { it.isNotBlank() }

    fun clearFeedbackHints(sessionId: String) {
        prefs.edit().remove("feedback-hints:$sessionId").apply()
    }


    // -----------------------------------------------------------------------
    // 分享记录（我分享过的对话）
    // -----------------------------------------------------------------------

    fun sharedRecords(): List<SharedRecord> {
        val raw = prefs.getString("shared_records", null) ?: return emptyList()
        return runCatching {
            localJson.decodeFromString(ListSerializer(SharedRecord.serializer()), raw)
        }.getOrDefault(emptyList()).sortedByDescending { it.sharedAt }
    }

    /** 同一会话只保留最近一次分享记录；最多 100 条。 */
    fun recordShare(record: SharedRecord) {
        val next = (listOf(record) + sharedRecords().filterNot { it.sessionId == record.sessionId })
            .take(100)
        prefs.edit()
            .putString(
                "shared_records",
                localJson.encodeToString(ListSerializer(SharedRecord.serializer()), next),
            )
            .apply()
    }

    fun deleteSharedRecord(sessionId: String) {
        val next = sharedRecords().filterNot { it.sessionId == sessionId }
        prefs.edit()
            .putString(
                "shared_records",
                localJson.encodeToString(ListSerializer(SharedRecord.serializer()), next),
            )
            .apply()
    }

    // -----------------------------------------------------------------------
    // 创作预设
    // -----------------------------------------------------------------------

    fun presets(): List<LocalPreset> {
        val raw = prefs.getString(KEY_PRESETS, null)
        if (raw.isNullOrBlank()) return listOf(BUILTIN_PRESET)
        val parsed = runCatching {
            localJson.decodeFromString(ListSerializer(LocalPreset.serializer()), raw)
        }.getOrNull().orEmpty()
        return if (parsed.any { it.id == BUILTIN_PRESET_ID }) parsed
        else listOf(BUILTIN_PRESET) + parsed
    }

    fun savePreset(preset: LocalPreset) {
        val current = presets().toMutableList()
        val index = current.indexOfFirst { it.id == preset.id }
        if (index >= 0) current[index] = preset else current.add(preset)
        writePresets(current)
    }

    fun deletePreset(id: String) {
        if (id == BUILTIN_PRESET_ID) return
        writePresets(presets().filterNot { it.id == id })
    }

    private fun writePresets(presets: List<LocalPreset>) {
        prefs.edit()
            .putString(KEY_PRESETS, localJson.encodeToString(ListSerializer(LocalPreset.serializer()), presets))
            .apply()
    }

    // -----------------------------------------------------------------------
    // Keystore
    // -----------------------------------------------------------------------

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String? {
        return runCatching {
            val parts = stored.split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrElse {
            // 密钥失效（例如用户清除数据/换机）：移除坏数据，让用户重新填写。
            prefs.edit().remove(KEY_API_KEY).apply()
            null
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        /**
         * 官方 7 档（FontSizeManager/cu4）：level -2..4，标准=0（滑杆第 3 刻度）。
         * 官方真实机制 = densityDpi 查表 + fontScale 覆盖：每档一个密度索引偏移，
         * level 3/4 密度封顶(+1)、只提 fontScale(1.2/1.35) → 图标长到 level 2 就停、文字继续大。
         * 这里换算成「相对标准档」的比例：标准档恒 1.0（保住已校准像素），其余档相对行为与官方一致。
         */
        val FONT_LEVELS = listOf(-2, -1, 0, 1, 2, 3, 4)
        const val STANDARD_FONT_LEVEL = 0

        private val DENSITY_TABLE = intArrayOf(
            120, 140, 160, 180, 200, 213, 220, 240, 260, 280, 300,
            320, 340, 360, 400, 420, 440, 480, 520, 560, 600, 640,
        )

        private fun levelOffset(level: Int): Int = when (level) {
            -2 -> -3
            -1 -> -2
            0 -> -1
            1 -> 0
            else -> 1 // level 2/3/4 密度偏移封顶 +1
        }

        // 官方 du4.c 档位 fontScale（标准档 = 1.01，非 1.0）
        private fun levelFontScale(level: Int): Float = when (level) {
            -2 -> 0.8f
            -1 -> 0.9f
            0 -> 1.01f
            1 -> 1.1f
            2 -> 1.2f
            3 -> 1.2f
            else -> 1.35f
        }

        /** 官方 bu4：dpi 向下取整查表并 clamp[3,21]；max(xdpi,ydpi)>460 时索引 +1。 */
        private fun densityAt(deviceDpi: Int, offset: Int, highDensity: Boolean = false): Int {
            var base = DENSITY_TABLE.indexOfLast { it <= deviceDpi }
            if (base < 0) base = 0
            base = base.coerceIn(3, DENSITY_TABLE.lastIndex)
            val idx = base + offset + if (highDensity) 1 else 0
            return if (idx > DENSITY_TABLE.lastIndex) offset * 40 + DENSITY_TABLE.last()
            else DENSITY_TABLE[idx.coerceIn(0, DENSITY_TABLE.lastIndex)]
        }

        /** 系统 fontScale → 档位（官方 bu4 阈值：0.8/0.9/1.01/1.1/1.2/1.4/1.6） */
        fun systemFontLevel(system: Float): Int = when {
            system <= 0.8f -> -2
            system <= 0.9f -> -1
            system <= 1.01f -> 0
            system <= 1.1f -> 1
            system <= 1.2f -> 2
            system <= 1.4f -> 3
            else -> 4
        }

        /** 文字比例 = 官方覆写密度/设备密度 × 档位 fontScale（绝对值，标准档不再归一为 1）。
         *  官方 cu4/bu4 会覆写 density 与 fontScale：420dpi 设备标准档实际按 400dpi×1.01 渲染。 */
        fun textScale(level: Int, deviceDpi: Int, highDensity: Boolean = false): Float {
            return densityAt(deviceDpi, levelOffset(level), highDensity) * levelFontScale(level) / deviceDpi
        }

        /** 图标/dp 比例 = 官方覆写密度/设备密度（绝对值；level 2+ 密度偏移封顶 +1） */
        fun iconScale(level: Int, deviceDpi: Int, highDensity: Boolean = false): Float {
            return densityAt(deviceDpi, levelOffset(level), highDensity).toFloat() / deviceDpi
        }

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "deepseek_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_API_KEY = "api_key_enc"
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_BALANCE_CACHE = "balance_cache"
        private const val KEY_THINKING = "thinking"
        private const val KEY_SEARCH = "search"
        private const val KEY_THEME = "theme"
        private const val KEY_LOCALE = "locale"
        private const val KEY_FONT_LEVEL = "font_level"
        private const val KEY_FONT_FOLLOW = "font_follow_system"
        private const val KEY_TTS_VOICE = "tts_voice"
        private const val KEY_AUTO_READ = "auto_read_aloud"
        private const val KEY_LAST_UPDATE_CHECK_AT = "last_update_check_at"
        private const val KEY_SKIPPED_UPDATE_TAG = "skipped_update_tag"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_AVATAR = "avatar_path"
        private const val KEY_THINKING_COLLAPSE = "thinking_auto_collapse"
        private const val KEY_MINOR_MODE = "minor-mode"
        private const val KEY_BIRTH_YEAR = "birth-year"
        private const val KEY_BIRTH_MONTH = "birth-month"
        private const val KEY_DEFAULT_MODE = "default_mode"
        private const val KEY_CREATE_TIER = "create_model_tier"
        private const val KEY_CREATE_TEMPERATURE = "create_temperature"
        private const val KEY_SHOW_MODE = "show_mode_selector"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_CONTEXT_BUDGET_CUSTOM_K = "context_budget_custom_k"

private const val KEY_CONTEXT_BUDGET = "context_budget"
        private const val KEY_CONTEXT_ENABLED = "context_manager_enabled"
        private const val KEY_AUTO_MEMORY = "auto_memory"
        private const val KEY_LOCATION = "location"
        private const val KEY_LAST_WELCOME_MODE = "last_welcome_mode"
        private const val KEY_PRESETS = "presets"
    }
}
