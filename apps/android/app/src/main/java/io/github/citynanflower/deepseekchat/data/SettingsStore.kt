package io.github.citynanflower.deepseekchat.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET
import io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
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
 * API Key 使用 Android Keystore AES-256-GCM 加密后存入 SharedPreferences；
 * 解密失败（换机/清除 Keystore）返回 null，让用户重新输入，绝不回退明文。
 * allowBackup=false，Key 不进入系统备份。
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("deepseek-settings", Context.MODE_PRIVATE)

    // -----------------------------------------------------------------------
    // API Key
    // -----------------------------------------------------------------------

    fun apiKey(): String? {
        val stored = prefs.getString(KEY_API_KEY, null) ?: return null
        return decrypt(stored)
    }

    fun setApiKey(value: String?) {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) {
            prefs.edit().remove(KEY_API_KEY).apply()
            return
        }
        prefs.edit().putString(KEY_API_KEY, encrypt(text)).apply()
    }

    fun hasApiKey(): Boolean = !apiKey().isNullOrBlank()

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

    var fontSizeScale: Float
        get() = prefs.getFloat(KEY_FONT_SCALE, STANDARD_FONT_SCALE)
        set(value) = prefs.edit().putFloat(KEY_FONT_SCALE, value).apply()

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
        get() = prefs.getBoolean(KEY_THINKING_COLLAPSE, false)
        set(value) = prefs.edit().putBoolean(KEY_THINKING_COLLAPSE, value).apply()

    var defaultMode: String
        get() = prefs.getString(KEY_DEFAULT_MODE, ModeId.Chat.wire) ?: ModeId.Chat.wire
        set(value) = prefs.edit().putString(KEY_DEFAULT_MODE, value).apply()

    var createModelTier: String
        get() = prefs.getString(KEY_CREATE_TIER, CreateTier.Flash.wire) ?: CreateTier.Flash.wire
        set(value) = prefs.edit().putString(KEY_CREATE_TIER, value).apply()

    var showModeSelector: Boolean
        get() = prefs.getBoolean(KEY_SHOW_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_MODE, value).apply()

    var haptics: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var contextBudget: String
        get() = prefs.getString(KEY_CONTEXT_BUDGET, ContextBudgetId.Daily.wire)
            ?: ContextBudgetId.Daily.wire
        set(value) = prefs.edit().putString(KEY_CONTEXT_BUDGET, value).apply()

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
        /** 与 Web 一致的 7 档字号；标准档 0.9。 */
        val FONT_SCALES = listOf(0.7f, 0.8f, 0.9f, 1f, 1.1f, 1.2f, 1.3f)
        const val STANDARD_FONT_SCALE = 0.9f

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "deepseek_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_API_KEY = "api_key_enc"
        private const val KEY_THINKING = "thinking"
        private const val KEY_SEARCH = "search"
        private const val KEY_THEME = "theme"
        private const val KEY_LOCALE = "locale"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_FONT_FOLLOW = "font_follow_system"
        private const val KEY_TTS_VOICE = "tts_voice"
        private const val KEY_AUTO_READ = "auto_read_aloud"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_AVATAR = "avatar_path"
        private const val KEY_THINKING_COLLAPSE = "thinking_auto_collapse"
        private const val KEY_DEFAULT_MODE = "default_mode"
        private const val KEY_CREATE_TIER = "create_model_tier"
        private const val KEY_SHOW_MODE = "show_mode_selector"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_CONTEXT_BUDGET = "context_budget"
        private const val KEY_CONTEXT_ENABLED = "context_manager_enabled"
        private const val KEY_AUTO_MEMORY = "auto_memory"
        private const val KEY_LOCATION = "location"
        private const val KEY_LAST_WELCOME_MODE = "last_welcome_mode"
        private const val KEY_PRESETS = "presets"
    }
}
