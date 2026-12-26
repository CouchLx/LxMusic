package com.example.lxmusic.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** 壁纸媒体类型。 */
enum class WallpaperKind { IMAGE, GIF, VIDEO }

/**
 * 壁纸媒体存储与度量：
 * 应用中的壁纸统一拷贝到应用私有目录 `filesDir/wallpaper_applied/current_<ts>.<ext>`：
 * 每次应用都会生成新的文件名，这样换壁纸（尤其是同类型视频之间切换）时渲染层、
 * 播放器、图片缓存都会真正重新加载，不会继续显示上一张/上一个视频。
 * 保留原扩展名以区分动图/视频；另提供视频首帧提取供预览使用。
 */
object WallpaperStore {

    private val VIDEO_EXTS = setOf("mp4", "webm", "mkv", "m4v", "3gp", "mov")
    private val GIF_EXTS = setOf("gif")
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")

    fun extensionOf(path: String): String =
        path.substringAfterLast('.', "").substringBefore('?').lowercase()

    fun kindOf(path: String?): WallpaperKind {
        val ext = extensionOf(path.orEmpty())
        return when {
            ext in VIDEO_EXTS -> WallpaperKind.VIDEO
            ext in GIF_EXTS -> WallpaperKind.GIF
            else -> WallpaperKind.IMAGE
        }
    }

    fun isVideo(path: String?): Boolean = kindOf(path) == WallpaperKind.VIDEO

    /** 相册里允许保存的媒体扩展名。 */
    fun isSupportedAlbumFile(file: File): Boolean {
        if (!file.isFile) return false
        val ext = extensionOf(file.name)
        return ext in IMAGE_EXTS || ext in GIF_EXTS || ext in VIDEO_EXTS
    }

    /** 旧版本遗留的已应用壁纸文件（filesDir/bg_image.jpg、filesDir/bg_media.*）。 */
    private fun clearLegacyAppliedFiles(context: Context, keep: File? = null) {
        val dir = context.filesDir
        val legacy = File(dir, "bg_image.jpg")
        if (legacy != keep && legacy.exists()) legacy.delete()
        dir.listFiles { f -> f.isFile && (f.name.startsWith("bg_media.") || f.name.startsWith("bg_media_")) }
            ?.forEach { f -> if (f != keep) f.delete() }
    }

    /** 存放「当前应用的壁纸」的专用目录（备份规则里整体排除）。 */
    private fun appliedDir(context: Context): File =
        File(context.filesDir, "wallpaper_applied").apply { mkdirs() }

    /** 清理其他已应用壁纸（保留 [keep]），并清掉旧版遗留文件。 */
    private fun clearAppliedFiles(context: Context, keep: File? = null) {
        clearLegacyAppliedFiles(context, keep)
        appliedDir(context).listFiles()?.forEach { f ->
            if (f.isFile && f != keep) f.delete()
        }
    }

    private fun writeToApplied(context: Context, ext: String, writer: (File) -> Unit): String? {
        return try {
            val safeExt = ext.ifBlank { "jpg" }.lowercase().filter { it.isLetterOrDigit() }
            // 唯一文件名：每次应用都不同 → 渲染层、ExoPlayer、Coil 缓存全部会重新加载
            val dest = File(appliedDir(context), "current_${System.currentTimeMillis()}.$safeExt")
            writer(dest)
            if (dest.exists() && dest.length() > 0) {
                clearAppliedFiles(context, keep = dest)
                dest.absolutePath
            } else {
                dest.delete()
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 从系统选择器拿到的 content:// 拷贝成当前应用的壁纸，返回本地路径。 */
    fun importUriToApplied(context: Context, uri: Uri): String? {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        val ext = extensionForMime(mime)
        return writeToApplied(context, ext) { dest ->
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun extensionForMime(mime: String): String = when {
        mime.startsWith("video/") -> mime.substringAfter('/').substringBefore(';').ifBlank { "mp4" }
        mime == "image/gif" -> "gif"
        mime.startsWith("image/") -> mime.substringAfter('/').substringBefore(';').ifBlank { "jpg" }
        else -> "jpg"
    }

    /** 从相册里的本地文件应用为当前壁纸（保留扩展名）。 */
    fun copyFileToApplied(context: Context, sourcePath: String): String? {
        val src = File(sourcePath)
        if (!src.exists()) return null
        return writeToApplied(context, extensionOf(src.name)) { dest ->
            src.inputStream().use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    /**
     * 图片（或视频首帧）的像素尺寸，仅用来计算铺满屏幕的宽高比；
     * 图片直接读文件头，视频用首帧尺寸（与视频同比例）。失败返回 null。
     */
    fun stillSize(path: String?): Pair<Int, Int>? {
        if (path.isNullOrBlank()) return null
        return try {
            if (isVideo(path)) {
                val poster = videoPoster(path, maxSide = 720) ?: return null
                poster.width to poster.height
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    options.outWidth to options.outHeight
                } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    // ---- 视频首帧（供缩略图 / 调整位置预览）----

    private val posterCache = LruCache<String, Bitmap>(8)

    /**
     * 取视频首帧（缩到长边 [maxSide] 以内）；失败返回 null。
     * 结果按（路径 + 修改时间 + 目标尺寸）缓存在内存里。
     */
    fun videoPoster(path: String?, maxSide: Int = 720): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        val key = "${file.absolutePath}#${file.lastModified()}#$maxSide"
        posterCache.get(key)?.let { return it }
        return try {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: return null
                val long = max(frame.width, frame.height)
                val scaled = if (long > maxSide) {
                    val scale = maxSide.toFloat() / long
                    val w = max(1, (frame.width * scale).toInt())
                    val h = max(1, (frame.height * scale).toInt())
                    Bitmap.createScaledBitmap(frame, w, h, true).also {
                        if (it !== frame) frame.recycle()
                    }
                } else frame
                posterCache.put(key, scaled)
                scaled
            } finally {
                runCatching { retriever.release() }
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** 删除当前应用的壁纸文件（新版目录 + 旧版遗留）。 */
    fun clearApplied(context: Context) {
        clearAppliedFiles(context)
        runCatching { appliedDir(context).delete() }
    }

    /**
     * 逐行亮度极值（供「自动保证文字清晰」逐带遮罩用）：返回长度为 rows*2 的数组，
     * 前半是每行最暗像素亮度，后半是每行最亮像素亮度。视频 / 解码失败返回 null。
     */
    fun rowLuminanceExtremes(path: String?, rows: Int = 12): FloatArray? {
        if (path == null || isVideo(path)) return null
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            val longSide = max(options.outWidth, options.outHeight)
            if (longSide <= 0) return null
            var sample = 1
            while (longSide / (sample * 2) >= 160) sample *= 2
            val bmp = BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return null
            val w = min(bmp.width, 24)
            val h = min(bmp.height, 64)
            val small = if (bmp.width > 24 || bmp.height > 64) {
                android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true).also {
                    if (it !== bmp) bmp.recycle()
                }
            } else bmp
            val mins = FloatArray(rows) { 1f }
            val maxes = FloatArray(rows) { 0f }
            var any = false
            for (y in 0 until small.height) {
                val row = (y * rows / small.height).coerceIn(0, rows - 1)
                for (x in 0 until small.width) {
                    val p = small.getPixel(x, y)
                    val a = ((p ushr 24) and 0xFF) / 255f
                    if (a < 0.1f) continue
                    val r = ((p shr 16) and 0xFF) / 255f
                    val g = ((p shr 8) and 0xFF) / 255f
                    val b = (p and 0xFF) / 255f
                    val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
                    if (l < mins[row]) mins[row] = l
                    if (l > maxes[row]) maxes[row] = l
                    any = true
                }
            }
            small.recycle()
            if (!any) null else FloatArray(rows * 2) { i -> if (i < rows) mins[i] else maxes[i - rows] }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 逐行平均亮度（供「自动保证文字清晰」逐带遮罩用）：每行返回一个 0..1 的亮度均值。
     * 视频 / 解码失败返回 null。
     */
    fun rowLuminanceAverages(path: String?, rows: Int = 12): FloatArray? {
        if (path == null || isVideo(path)) return null
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            val longSide = max(options.outWidth, options.outHeight)
            if (longSide <= 0) return null
            var sample = 1
            while (longSide / (sample * 2) >= 160) sample *= 2
            val bmp = BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return null
            val w = min(bmp.width, 24)
            val h = min(bmp.height, 64)
            val small = if (bmp.width > 24 || bmp.height > 64) {
                android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true).also {
                    if (it !== bmp) bmp.recycle()
                }
            } else bmp
            val sums = FloatArray(rows)
            val counts = IntArray(rows)
            for (y in 0 until small.height) {
                val row = (y * rows / small.height).coerceIn(0, rows - 1)
                for (x in 0 until small.width) {
                    val p = small.getPixel(x, y)
                    val a = ((p ushr 24) and 0xFF) / 255f
                    if (a < 0.1f) continue
                    val r = ((p shr 16) and 0xFF) / 255f
                    val g = ((p shr 8) and 0xFF) / 255f
                    val b = (p and 0xFF) / 255f
                    sums[row] += 0.2126f * r + 0.7152f * g + 0.0722f * b
                    counts[row]++
                }
            }
            small.recycle()
            var any = false
            FloatArray(rows) { i ->
                if (counts[i] > 0) { any = true; sums[i] / counts[i] } else 0.5f
            }.takeIf { any }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 分析图片/动图首帧的平均亮度（0..1，0 全黑，1 全白）。
     * 视频壁纸返回 0.5（无法轻量解码首帧时按中性处理）。
     */
    fun luminanceOf(path: String?): Float {
        if (path == null) return 0.5f
        if (isVideo(path)) return 0.5f
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            val longSide = max(options.outWidth, options.outHeight)
            if (longSide <= 0) return 0.5f
            var sample = 1
            while (longSide / (sample * 2) >= 96) sample *= 2
            val bmp = BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return 0.5f
            val w = min(bmp.width, 64)
            val h = min(bmp.height, 64)
            val small = if (bmp.width > 64 || bmp.height > 64) {
                android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true).also {
                    if (it !== bmp) bmp.recycle()
                }
            } else bmp
            var sum = 0.0
            var count = 0
            for (y in 0 until small.height) {
                for (x in 0 until small.width) {
                    val p = small.getPixel(x, y)
                    val a = ((p ushr 24) and 0xFF) / 255f
                    if (a < 0.1f) continue
                    val r = ((p shr 16) and 0xFF) / 255f
                    val g = ((p shr 8) and 0xFF) / 255f
                    val b = (p and 0xFF) / 255f
                    sum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                    count++
                }
            }
            small.recycle()
            if (count == 0) 0.5f else (sum / count).toFloat().coerceIn(0f, 1f)
        } catch (_: Exception) {
            0.5f
        }
    }
}
