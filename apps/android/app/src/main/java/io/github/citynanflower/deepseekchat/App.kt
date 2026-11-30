package io.github.citynanflower.deepseekchat

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory

/**
 * 显式配置 Coil 磁盘缓存目录与上限，便于「存储与缓存」页准确统计/清理。
 * 默认缓存目录由库内部决定且不可枚举，这里固定为 cacheDir/image_cache。
 */
class App : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve(IMAGE_CACHE_DIR))
                    .maxSizeBytes(IMAGE_CACHE_MAX_BYTES)
                    .build()
            }
            .build()

    companion object {
        const val IMAGE_CACHE_DIR = "image_cache"
        const val IMAGE_CACHE_MAX_BYTES = 128L * 1024 * 1024
    }
}
