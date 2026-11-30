package io.github.citynanflower.deepseekchat.voice

import android.content.Context
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * 朗读音频缓存：24kHz / 16-bit 单声道 PCM + 44 字节 WAV 头。
 *
 * - key = sha256(voice + filter_markdown + text + 采样格式)，换音色/文本自动 miss；
 * - 首次播放写 `.part`，完整收到 EOF 后才补头并原子改名，半包不会成为缓存；
 * - LRU 上限默认 128 MiB，按 mtime 淘汰；损坏文件读取时删除并回源；
 * - 只在 cacheDir，不进备份、不上传。
 */
class TtsCache(context: Context) {
    private val dir = File(context.cacheDir, "tts").apply { mkdirs() }

    @Synchronized
    fun key(text: String, voice: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(voice.toByteArray(Charsets.UTF_8))
        digest.update(0.toByte())
        digest.update("pcm24k16le".toByteArray(Charsets.UTF_8))
        digest.update(0.toByte())
        digest.update(text.toByteArray(Charsets.UTF_8))
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Synchronized
    fun readyFile(key: String): File? {
        val file = File(dir, "$key.wav")
        if (!file.isFile) return null
        if (!isValidWav(file)) {
            file.delete()
            return null
        }
        // 触碰 mtime，作为 LRU 的「最近使用」依据
        file.setLastModified(System.currentTimeMillis())
        return file
    }

    fun tempFile(key: String): File = File(dir, "$key-${System.nanoTime()}.part")

    /**
     * 完整收流后调用：补 WAV 头、原子改名为正式缓存，并触发 LRU 淘汰。
     * 补头失败时删除临时文件，返回 null（不影响本次播放）。
     */
    @Synchronized
    fun finalize(key: String, part: File): File? {
        if (!part.isFile || part.length() <= WAV_HEADER_SIZE) {
            part.delete()
            return null
        }
        return runCatching {
            val dataSize = part.length() - WAV_HEADER_SIZE
            RandomAccessFile(part, "rw").use { raf ->
                raf.seek(0)
                raf.write(wavHeader(dataSize.toInt()))
            }
            val target = File(dir, "$key.wav")
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            trimLocked()
            target
        }.getOrElse {
            part.delete()
            null
        }
    }

    /** 清理上次进程被杀留下的半包（只在启动时调用）。 */
    @Synchronized
    fun sweepTemp() {
        val cutoff = System.currentTimeMillis() - TEMP_MAX_AGE_MS
        dir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".part") && file.lastModified() < cutoff) file.delete()
        }
        trimLocked()
    }

    @Synchronized
    fun sizeBytes(): Long = dir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    @Synchronized
    fun clear(): Long {
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile) {
                freed += file.length()
                file.delete()
            }
        }
        return freed
    }

    @Synchronized
    private fun trimLocked() {
        val files = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".wav") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        var total = files.sumOf { it.length() }
        for (file in files.asReversed()) {
            if (total <= MAX_BYTES) break
            total -= file.length()
            file.delete()
        }
    }

    private fun isValidWav(file: File): Boolean {
        if (file.length() <= WAV_HEADER_SIZE) return false
        val header = ByteArray(WAV_HEADER_SIZE)
        val read = runCatching {
            file.inputStream().use { it.read(header) }
        }.getOrDefault(0)
        if (read != WAV_HEADER_SIZE) return false
        val riff = String(header, 0, 4, Charsets.US_ASCII)
        val wave = String(header, 8, 4, Charsets.US_ASCII)
        val dataTag = String(header, 36, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE" || dataTag != "data") return false
        val declared = littleEndianInt(header, 40).toLong() and 0xFFFFFFFFL
        return declared == file.length() - WAV_HEADER_SIZE
    }

    private fun wavHeader(dataSize: Int): ByteArray {
        val header = ByteArray(WAV_HEADER_SIZE)
        fun ascii(offset: Int, value: String) {
            value.toByteArray(Charsets.US_ASCII).copyInto(header, offset)
        }
        fun int(offset: Int, value: Int) {
            header[offset] = (value and 0xFF).toByte()
            header[offset + 1] = ((value shr 8) and 0xFF).toByte()
            header[offset + 2] = ((value shr 16) and 0xFF).toByte()
            header[offset + 3] = ((value shr 24) and 0xFF).toByte()
        }
        fun short(offset: Int, value: Int) {
            header[offset] = (value and 0xFF).toByte()
            header[offset + 1] = ((value shr 8) and 0xFF).toByte()
        }
        ascii(0, "RIFF")
        int(4, 36 + dataSize)
        ascii(8, "WAVE")
        ascii(12, "fmt ")
        int(16, 16)
        short(20, 1)                 // PCM
        short(22, 1)                 // mono
        int(24, SAMPLE_RATE)
        int(28, SAMPLE_RATE * 2)     // byte rate
        short(32, 2)                 // block align
        short(34, 16)                // bits per sample
        ascii(36, "data")
        int(40, dataSize)
        return header
    }

    private fun littleEndianInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    companion object {
        const val SAMPLE_RATE = 24_000
        const val WAV_HEADER_SIZE = 44
        private const val MAX_BYTES = 128L * 1024 * 1024
        private const val TEMP_MAX_AGE_MS = 24L * 60 * 60 * 1000
    }
}
