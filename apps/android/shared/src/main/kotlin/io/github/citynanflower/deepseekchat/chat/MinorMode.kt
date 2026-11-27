package io.github.citynanflower.deepseekchat.chat

import java.time.LocalTime

/** 未成年人模式时段锁：每日 20:00 – 次日 6:00（对齐官方时段口径）。 */
const val MINOR_CURFEW_START_HOUR = 20
const val MINOR_CURFEW_END_HOUR = 6

fun isMinorCurfew(time: LocalTime = LocalTime.now()): Boolean =
    time.hour >= MINOR_CURFEW_START_HOUR || time.hour < MINOR_CURFEW_END_HOUR

/** 当前是否处于「未成年人模式 + 时段锁」生效状态。 */
fun minorCurfewActive(minorMode: Boolean, time: LocalTime = LocalTime.now()): Boolean =
    minorMode && isMinorCurfew(time)