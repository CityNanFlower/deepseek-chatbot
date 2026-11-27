package io.github.citynanflower.deepseekchat.voice

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 实时频谱分析（对齐 Web chatInput/Spectrum.tsx）：
 * - 16kHz 单声道 PCM → FFT → [FREQ_LOW, FREQ_HIGH] 按对数切成 n 段；
 * - dB 映射到 0–1（DB_FLOOR/DB_CEIL），人声高频能量按倍频程补偿（TILT）；
 * - 相邻频段加权平均填平谐波空隙；起几乎即时（0.8）、落稍缓（0.35）。
 */
class SpectrumAnalyzer(private val barCount: Int) {

    private val fftSize = 1024
    private val window = FloatArray(fftSize)
    private val re = FloatArray(fftSize)
    private val im = FloatArray(fftSize)
    private val hann = FloatArray(fftSize).also { buf ->
        for (i in buf.indices) {
            buf[i] = 0.5f * (1f - cos(2.0 * PI * i / (fftSize - 1)).toFloat())
        }
    }
    private val binWidth = WavEncoder.SAMPLE_RATE.toDouble() / fftSize
    private val binCount = fftSize / 2

    /** 每段的 bin 区间及中心（对齐 Web buildRanges） */
    private data class Range(val from: Int, val to: Int, val center: Double)

    private val ranges: List<Range>
    private val tilts: FloatArray
    private val levels = FloatArray(barCount)
    private var windowFill = 0

    init {
        val ratio = FREQ_HIGH.toDouble() / FREQ_LOW
        val list = ArrayList<Range>(barCount)
        for (index in 0 until barCount) {
            val low = FREQ_LOW * ratio.pow(index.toDouble() / barCount)
            val high = FREQ_LOW * ratio.pow((index + 1).toDouble() / barCount)
            val from = min(binCount - 1, floor(low / binWidth).toInt())
            val to = min(binCount, max(from + 1, ceil(high / binWidth).toInt()))
            list.add(Range(from, to, sqrt(low * high) / binWidth))
        }
        ranges = list
        tilts = FloatArray(barCount) { index ->
            (TILT_DB_PER_OCTAVE * log2(FREQ_HIGH / FREQ_LOW.toDouble()) * (index.toDouble() / barCount)).toFloat()
        }
    }

    /** 追加一段 16-bit PCM 样本（保留最近的 fftSize 窗口） */
    fun push(samples: ShortArray, from: Int = 0, to: Int = samples.size) {
        for (i in from until to) {
            val value = samples[i].toFloat() / 32768f
            if (windowFill < fftSize) {
                window[windowFill++] = value
            } else {
                // 窗口已满：整体左移一半，保留频谱连续性
                System.arraycopy(window, fftSize / 2, window, 0, fftSize / 2)
                windowFill = fftSize / 2
                window[windowFill++] = value
            }
        }
    }

    /**
     * 计算当前柱高（0–1），同时推进平滑状态；返回数组与柱数一致。
     * analyser 缺席（还没录到声音）时柱子按自然衰减回落。
     */
    fun currentLevels(): FloatArray {
        val target = FloatArray(barCount)
        if (windowFill > 0) {
            val magnitudes = computeMagnitudes()
            for (index in 0 until barCount) {
                val range = ranges[index]
                var peak = Float.NEGATIVE_INFINITY
                if (range.to - range.from <= 1) {
                    // 频段窄于一个 bin：在相邻 bin 之间线性插值
                    val base = min(magnitudes.size - 2, floor(range.center).toInt())
                    val weight = (range.center - base).toFloat()
                    peak = magnitudes[base] * (1f - weight) + magnitudes[base + 1] * weight
                } else {
                    for (bin in range.from until range.to) {
                        if (magnitudes[bin] > peak) peak = magnitudes[bin]
                    }
                }
                val db = peak + tilts[index]
                target[index] = ((db - DB_FLOOR) / (DB_CEIL - DB_FLOOR)).coerceIn(0f, 1f)
            }
        }
        for (index in 0 until barCount) {
            val prev = target[max(0, index - 1)]
            val next = target[min(barCount - 1, index + 1)]
            val merged = (prev + target[index] * 2 + next) / 4f
            val current = levels[index]
            levels[index] = current + (merged - current) * (if (merged > current) 0.8f else 0.35f)
        }
        return levels
    }

    /** Hann 窗 + radix-2 FFT → 归一化幅度谱（dB） */
    private fun computeMagnitudes(): FloatArray {
        val fill = windowFill
        for (i in 0 until fftSize) {
            re[i] = if (i < fill) window[i] * hann[i] else 0f
            im[i] = 0f
        }
        fft(re, im)
        val out = FloatArray(binCount)
        for (i in 0 until binCount) {
            val magnitude = sqrt(re[i] * re[i] + im[i] * im[i]) / fftSize
            out[i] = if (magnitude > 0) (20 * log10(magnitude)).toFloat() else -200f
        }
        return out
    }

    // 旋转表用属性初始化器直接构建（init 块赋值会被后续属性初始化器覆盖回空数组）
    private val cosTable: FloatArray = FloatArray(fftSize / 2) { i ->
        cos(2.0 * PI * i / fftSize).toFloat()
    }
    private val sinTable: FloatArray = FloatArray(fftSize / 2) { i ->
        sin(2.0 * PI * i / fftSize).toFloat()
    }

    private fun fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        // 位反转
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                var t = real[i]; real[i] = real[j]; real[j] = t
                t = imag[i]; imag[i] = imag[j]; imag[j] = t
            }
        }
        var size = 2
        while (size <= n) {
            val half = size / 2
            var i = 0
            while (i < n) {
                var k = 0
                for (offset in 0 until half) {
                    val twiddle = k * fftSize / size
                    val c = cosTable[twiddle]
                    val s = -sinTable[twiddle]
                    val evenIndex = i + offset
                    val oddIndex = evenIndex + half
                    val tre = real[oddIndex] * c - imag[oddIndex] * s
                    val tim = real[oddIndex] * s + imag[oddIndex] * c
                    real[oddIndex] = real[evenIndex] - tre
                    imag[oddIndex] = imag[evenIndex] - tim
                    real[evenIndex] += tre
                    imag[evenIndex] += tim
                    k++
                }
                i += size
            }
            size = size shl 1
        }
    }

    companion object {
        /** 人声频段，按对数分布到各柱 */
        const val FREQ_LOW = 100
        const val FREQ_HIGH = 4000
        /** 低于底噪不起跳，避免环境噪声让柱子常亮 */
        const val DB_FLOOR = -80f
        const val DB_CEIL = -25f
        /** 人声高频能量自然衰减，按倍频程补偿 */
        const val TILT_DB_PER_OCTAVE = 4

        private fun log2(value: Double): Double = ln(value) / ln(2.0)
    }
}
