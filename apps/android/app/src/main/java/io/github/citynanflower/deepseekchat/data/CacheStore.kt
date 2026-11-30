package io.github.citynanflower.deepseekchat.data

import android.content.Context
import coil3.SingletonImageLoader
import io.github.citynanflower.deepseekchat.App
import io.github.citynanflower.deepseekchat.voice.TtsCache
import java.io.File

enum class CacheCategory {
    Tts,
    Updates,
    Images,
    ShareAndExcerpt,
    Camera,
    ImportTemp,
    Other,
}

data class CacheSnapshot(
    val categories: Map<CacheCategory, Long>,
    val sessionsBytes: Long,
    val attachmentBytes: Long,
) {
    val cacheTotal: Long get() = categories.values.sum()

    fun sizeOf(category: CacheCategory): Long = categories[category] ?: 0L
}

/**
 * 缓存统计与清理。只操作 cacheDir；filesDir 里的会话与附件原件永远不在这里清理。
 */
class CacheStore(context: Context) {
    private val appContext = context.applicationContext
    private val cacheDir = appContext.cacheDir
    private val tts = TtsCache(appContext)
    private val updatesDir = File(cacheDir, "updates")
    private val sharedDir = File(cacheDir, "shared")
    private val excerptDir = File(cacheDir, "excerpt")
    private val cameraDir = File(cacheDir, "camera")
    private val importTemp = File(cacheDir, "import_tmp.zip")
    private val imageDirs = listOf(
        File(cacheDir, App.IMAGE_CACHE_DIR),
        // Coil 3 默认目录（旧版本可能留下）
        File(cacheDir, "coil3_disk_cache"),
    )

    fun snapshot(): CacheSnapshot {
        val categories = linkedMapOf(
            CacheCategory.Tts to tts.sizeBytes(),
            CacheCategory.Updates to sizeOf(updatesDir),
            CacheCategory.Images to imageCacheSize(),
            CacheCategory.ShareAndExcerpt to sizeOf(sharedDir) + sizeOf(excerptDir),
            CacheCategory.Camera to sizeOf(cameraDir),
            CacheCategory.ImportTemp to if (importTemp.isFile) importTemp.length() else 0L,
            CacheCategory.Other to otherCacheSize(),
        )
        return CacheSnapshot(
            categories = categories,
            sessionsBytes = sizeOf(File(appContext.filesDir, "sessions")),
            attachmentBytes = sizeOf(File(appContext.filesDir, "attachments")) +
                sizeOf(File(appContext.filesDir, "images")),
        )
    }

    fun clear(categories: Set<CacheCategory>): Long {
        var freed = 0L
        categories.forEach { category ->
            freed += when (category) {
                CacheCategory.Tts -> tts.clear()
                CacheCategory.Updates -> deleteContents(updatesDir)
                CacheCategory.Images -> clearImageCache()
                CacheCategory.ShareAndExcerpt -> deleteContents(sharedDir) + deleteContents(excerptDir)
                CacheCategory.Camera -> deleteContents(cameraDir)
                CacheCategory.ImportTemp -> {
                    val size = if (importTemp.isFile) importTemp.length() else 0L
                    importTemp.delete()
                    size
                }

                CacheCategory.Other -> clearOther()
            }
        }
        return freed
    }

    private fun imageCacheSize(): Long {
        val coilSize = runCatching {
            SingletonImageLoader.get(appContext).diskCache?.size ?: 0L
        }.getOrDefault(0L)
        val dirSize = imageDirs.sumOf { sizeOf(it) }
        return maxOf(coilSize, dirSize)
    }

    private fun clearImageCache(): Long {
        val before = imageCacheSize()
        runCatching { SingletonImageLoader.get(appContext).diskCache?.clear() }
        // 旧默认目录 / clear 后的残留
        imageDirs.forEach { deleteContents(it) }
        return before
    }

    private fun otherCacheSize(): Long = otherEntries().sumOf { sizeOf(it) }

    private fun clearOther(): Long {
        var freed = 0L
        otherEntries().forEach { entry ->
            freed += sizeOf(entry)
            entry.deleteRecursively()
        }
        return freed
    }

    private fun otherEntries(): List<File> {
        val known = setOf(
            "tts",
            "updates",
            "shared",
            "excerpt",
            "camera",
            "import_tmp.zip",
            App.IMAGE_CACHE_DIR,
            "coil3_disk_cache",
        )
        return cacheDir.listFiles()?.filterNot { it.name in known }.orEmpty()
    }

    private fun deleteContents(dir: File): Long {
        var freed = 0L
        dir.listFiles()?.forEach { entry ->
            freed += sizeOf(entry)
            entry.deleteRecursively()
        }
        return freed
    }

    private fun sizeOf(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
    }
}
