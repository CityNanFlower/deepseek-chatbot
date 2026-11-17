package io.github.citynanflower.deepseekchat.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 本机设置 + API Key。
 *
 * API Key 使用 Android Keystore AES-256-GCM 加密后存入 SharedPreferences；
 * 解密失败（换机/清除 Keystore）返回 null，让用户重新输入，绝不回退明文。
 * 注意：allowBackup=false，Key 不进入系统备份。
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("deepseek-settings", Context.MODE_PRIVATE)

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

    var thinking: Boolean
        get() = prefs.getBoolean(KEY_THINKING, true)
        set(value) = prefs.edit().putBoolean(KEY_THINKING, value).apply()

    var search: Boolean
        get() = prefs.getBoolean(KEY_SEARCH, false)
        set(value) = prefs.edit().putBoolean(KEY_SEARCH, value).apply()

    var theme: String
        get() = prefs.getString(KEY_THEME, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var lastMode: String
        get() = prefs.getString(KEY_MODE, "chat") ?: "chat"
        set(value) = prefs.edit().putString(KEY_MODE, value).apply()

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

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "deepseek_api_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_API_KEY = "api_key_enc"
        const val KEY_THINKING = "thinking"
        const val KEY_SEARCH = "search"
        const val KEY_THEME = "theme"
        const val KEY_MODE = "mode"
    }
}
