package io.github.citynanflower.deepseekchat.update

/**
 * Release body 里的双语更新日志约定：
 *
 * ```
 * <!-- lang:zh -->
 * ## 新增功能
 * - ...
 * <!-- /lang:zh -->
 * <!-- lang:en -->
 * ## New features
 * - ...
 * <!-- /lang:en -->
 * ```
 *
 * 按当前界面语言取对应段落；缺失时回退另一语言；没有标记时返回原文（兼容旧 Release）。
 */
fun localizedReleaseNotes(body: String, language: String): String {
    val lang = if (language.startsWith("en", ignoreCase = true)) "en" else "zh"
    val primary = extractSection(body, lang)
    if (!primary.isNullOrBlank()) return primary.trim()
    val fallback = extractSection(body, if (lang == "en") "zh" else "en")
    if (!fallback.isNullOrBlank()) return fallback.trim()
    return body.trim()
}

private fun extractSection(body: String, lang: String): String? {
    val start = "<!-- lang:$lang -->"
    val end = "<!-- /lang:$lang -->"
    val from = body.indexOf(start, ignoreCase = true)
    if (from < 0) return null
    val to = body.indexOf(end, from + start.length, ignoreCase = true)
    if (to < 0) return null
    return body.substring(from + start.length, to)
}
