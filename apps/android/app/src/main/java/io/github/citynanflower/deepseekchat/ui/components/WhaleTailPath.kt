package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.ui.graphics.Path
import kotlin.math.sin

/**
 * 鲸尾轮廓的逐帧变形（思路同 dsh-status-rotator：容器固定，动的是尾巴轮廓本身）。
 *
 * 原图标 `ic_whale_tail` 是 64×64 viewport 的一条 M + 36×C 路径。
 * 动效 = 尾瓣绕「与尾根的交界点」左右摇晃（真正的角度摆动，不是整体平移/拽尾巴）：
 * - 旋转中心 (JOINT_X, JOINT) 位于尾茎上端；
 * - y >= JOINT 的控制点（尾茎/根部）保持原位 → 尾根不抬起、不左右甩；
 * - 尾瓣（y < JOINT）随角度刚性旋转，天然形成「越靠尖端摆幅越大」的钟摆效果。
 */
internal object WhaleTailPath {
    private const val VIEWPORT = 64f
    /** 尾瓣与尾茎交界（原图标尾茎约从 y=33 开始向下） */
    private const val JOINT = 33.5f
    /** 尾鳍最高点 */
    private const val TOP = 16f

    private const val DATA =
        "M19.85,16.15 C20.00,16.25 20.27,16.22 20.74,16.74 C21.21,17.26 21.51,18.32 22.67,19.26 " +
            "C23.83,20.20 26.42,21.46 27.70,22.37 C28.99,23.28 29.68,23.88 30.37,24.74 " +
            "C31.06,25.60 31.56,26.64 31.85,27.56 C32.15,28.47 31.75,30.10 32.15,30.22 " +
            "C32.54,30.35 33.31,28.79 34.22,28.30 C35.14,27.80 36.62,27.41 37.63,27.26 " +
            "C38.64,27.11 39.04,27.21 40.30,27.41 C41.56,27.60 43.65,28.37 45.19,28.44 " +
            "C46.72,28.52 48.72,27.83 49.48,27.85 C50.25,27.88 49.80,28.25 49.78,28.59 " +
            "C49.75,28.94 49.65,29.31 49.33,29.93 C49.01,30.54 48.35,31.65 47.85,32.30 " +
            "C47.36,32.94 46.96,33.31 46.37,33.78 C45.78,34.25 45.28,34.69 44.30,35.11 " +
            "C43.31,35.53 42.00,36.10 40.44,36.30 C38.89,36.49 36.10,36.22 34.96,36.30 " +
            "C33.83,36.37 34.02,36.49 33.63,36.74 C33.23,36.99 32.84,37.41 32.59,37.78 " +
            "C32.35,38.15 32.22,38.37 32.15,38.96 C32.07,39.56 32.00,40.47 32.15,41.33 " +
            "C32.30,42.20 34.02,44.07 33.04,44.15 C32.05,44.22 27.14,42.81 26.22,41.78 " +
            "C25.31,40.74 27.28,38.96 27.56,37.93 C27.83,36.89 27.90,36.20 27.85,35.56 " +
            "C27.80,34.91 27.51,34.47 27.26,34.07 C27.01,33.68 27.04,33.68 26.37,33.19 " +
            "C25.70,32.69 24.12,31.80 23.26,31.11 C22.40,30.42 21.83,29.88 21.19,29.04 " +
            "C20.54,28.20 19.85,27.14 19.41,26.07 C18.96,25.01 18.67,23.65 18.52,22.67 " +
            "C18.37,21.68 18.44,20.94 18.52,20.15 C18.59,19.36 18.74,18.59 18.96,17.93 " +
            "C19.19,17.26 19.70,16.44 19.85,16.15 C20.00,15.85 19.70,16.05 19.85,16.15 Z"

    private class Seg(val isMove: Boolean, val nums: FloatArray)

    private val segments: List<Seg> = run {
        val out = ArrayList<Seg>()
        val token = Regex("([MCZ])([^MCZ]*)")
        token.findAll(DATA).forEach { m ->
            val cmd = m.groupValues[1]
            val nums = m.groupValues[2]
                .split(',', ' ', '\n')
                .filter { it.isNotBlank() }
                .mapNotNull { it.toFloatOrNull() }
            when (cmd) {
                "M" -> if (nums.size >= 2) out.add(Seg(true, nums.take(2).toFloatArray()))
                "C" -> {
                    var i = 0
                    while (i + 5 < nums.size) {
                        out.add(Seg(false, nums.subList(i, i + 6).toFloatArray()))
                        i += 6
                    }
                }
            }
        }
        out
    }

    /** 旋转中心 x（尾茎中心线附近） */
    private const val JOINT_X = 32f

    /**
     * 重建一帧尾鳍路径；phase 为 0..2π 的摆动相位，maxAngleDeg 为尾瓣最大摆角（度）。
     * 尾瓣绕交界点旋转，根部点保持原位。
     */
    fun build(phase: Float, maxAngleDeg: Float): Path {
        val path = Path()
        val angle = Math.toRadians((maxAngleDeg * sin(phase)).toDouble())
        val cosA = kotlin.math.cos(angle).toFloat()
        val sinA = kotlin.math.sin(angle).toFloat()
        fun rotX(x: Float, y: Float): Float =
            if (y >= JOINT) x else (x - JOINT_X) * cosA - (y - JOINT) * sinA + JOINT_X
        fun rotY(x: Float, y: Float): Float =
            if (y >= JOINT) y else (x - JOINT_X) * sinA + (y - JOINT) * cosA + JOINT

        for (seg in segments) {
            val n = seg.nums
            if (seg.isMove) {
                path.moveTo(rotX(n[0], n[1]), rotY(n[0], n[1]))
            } else {
                path.cubicTo(
                    rotX(n[0], n[1]), rotY(n[0], n[1]),
                    rotX(n[2], n[3]), rotY(n[2], n[3]),
                    rotX(n[4], n[5]), rotY(n[4], n[5]),
                )
            }
        }
        path.close()
        return path
    }

    /** 供 Canvas 使用：viewport 尺寸 */
    const val SIZE: Float = VIEWPORT
}