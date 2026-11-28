package io.github.citynanflower.deepseekchat.update

/**
 * 语义化版本比较（用于检查更新）。
 *
 * 支持 `v` 前缀、`major.minor.patch`、预发布后缀（`-alpha.1` / `-rc.1`）。
 * 预发布规则按 SemVer：数字段逐段比较；正式版 > 预发布；数字标识 < 字母标识。
 * 无法解析的版本视为“不更新”（返回 false），避免误弹更新框。
 */
data class ParsedVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val pre: String,
)

fun parseVersion(raw: String): ParsedVersion? {
    val cleaned = raw.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('+')
    if (cleaned.isBlank()) return null
    val core = cleaned.substringBefore('-')
    val pre = cleaned.substringAfter('-', "")
    val parts = core.split('.')
    if (parts.isEmpty() || parts.size > 3) return null
    val nums = parts.map { it.toIntOrNull() ?: return null }
    return ParsedVersion(
        major = nums.getOrElse(0) { 0 },
        minor = nums.getOrElse(1) { 0 },
        patch = nums.getOrElse(2) { 0 },
        pre = pre,
    )
}

/** candidate 是否比 current 新。任一无法解析时返回 false。 */
fun isNewerVersion(candidate: String, current: String): Boolean {
    val a = parseVersion(candidate) ?: return false
    val b = parseVersion(current) ?: return false
    return compareParsed(a, b) > 0
}

fun compareParsed(a: ParsedVersion, b: ParsedVersion): Int {
    if (a.major != b.major) return a.major.compareTo(b.major)
    if (a.minor != b.minor) return a.minor.compareTo(b.minor)
    if (a.patch != b.patch) return a.patch.compareTo(b.patch)
    return comparePre(a.pre, b.pre)
}

private fun comparePre(a: String, b: String): Int {
    if (a.isEmpty() && b.isEmpty()) return 0
    if (a.isEmpty()) return 1   // 正式版 > 预发布
    if (b.isEmpty()) return -1
    val left = a.split('.')
    val right = b.split('.')
    for (i in 0 until maxOf(left.size, right.size)) {
        val x = left.getOrNull(i) ?: return -1
        val y = right.getOrNull(i) ?: return 1
        val xn = x.toIntOrNull()
        val yn = y.toIntOrNull()
        val cmp = when {
            xn != null && yn != null -> xn.compareTo(yn)
            xn != null -> -1      // 数字标识 < 字母标识
            yn != null -> 1
            else -> x.compareTo(y)
        }
        if (cmp != 0) return cmp
    }
    return 0
}
