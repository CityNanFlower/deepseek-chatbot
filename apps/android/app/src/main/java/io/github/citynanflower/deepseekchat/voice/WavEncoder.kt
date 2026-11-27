package io.github.citynanflower.deepseekchat.voice

/**
 * 语音模块共用的 WAV 编码：单声道、16-bit PCM、16kHz（对齐 Web voice/wav.ts）。
 * ASR 接受 8k–48k 单/双声道，这里统一 16k 单声道。
 */
object WavEncoder {
    const val SAMPLE_RATE = 16_000
    /** ASR 单次录音时长上限（秒） */
    const val MAX_SECONDS = 120

    /**
     * 把累计的 16-bit 样本编码为 WAV；samples 为空时返回 null（与 Web 一致）。
     * samples 数量超过上限时按上限截断。
     */
    fun encode(chunks: List<ShortArray>, length: Int): ByteArray? {
        val samples = minOf(length, MAX_SECONDS * SAMPLE_RATE)
        if (samples <= 0) return null
        val buffer = ByteArray(44 + samples * 2)
        writeString(buffer, 0, "RIFF")
        putUint32(buffer, 4, 36 + samples * 2)
        writeString(buffer, 8, "WAVE")
        writeString(buffer, 12, "fmt ")
        putUint32(buffer, 16, 16)
        putUint16(buffer, 20, 1) // PCM
        putUint16(buffer, 22, 1) // 单声道
        putUint32(buffer, 24, SAMPLE_RATE)
        putUint32(buffer, 28, SAMPLE_RATE * 2)
        putUint16(buffer, 32, 2)
        putUint16(buffer, 34, 16)
        writeString(buffer, 36, "data")
        putUint32(buffer, 40, samples * 2)
        var offset = 44
        var written = 0
        for (chunk in chunks) {
            var index = 0
            while (index < chunk.size && written < samples) {
                val value = chunk[index].toInt()
                buffer[offset] = (value and 0xFF).toByte()
                buffer[offset + 1] = ((value shr 8) and 0xFF).toByte()
                offset += 2
                written++
                index++
            }
        }
        return buffer
    }

    private fun writeString(target: ByteArray, offset: Int, text: String) {
        for (index in text.indices) {
            target[offset + index] = text[index].code.toByte()
        }
    }

    private fun putUint32(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value shr 8) and 0xFF).toByte()
        target[offset + 2] = ((value shr 16) and 0xFF).toByte()
        target[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun putUint16(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}
