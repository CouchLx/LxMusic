package com.example.lxmusic.appicon

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.lxmusic.MainActivity
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/** 请求添加图片快捷方式的结果。 */
enum class PinRequest {
    /** 已请求系统弹出确认窗口（用户确认后收到 pinned 广播）。 */
    ASKED,

    /** 当前桌面不支持固定快捷方式。 */
    UNSUPPORTED,

    /** 请求没有成功。 */
    FAILED,
}

/**
 * 图片快捷方式：用自己的图片在桌面放一个打开应用的入口（ShortcutManager.requestPinShortcut）。
 *
 * Android 不允许应用把自己的桌面图标换成任意图片（桌面图标只能是 APK 里固定的资源，
 * 那部分由 [LauncherIconManager] 的预设 alias 负责）；固定桌面快捷方式是系统允许的替代方案。
 * 实现移植自 dsh-go 的 PictureShortcutPlugin.kt。
 */
object PictureShortcutManager {

    const val ACTION_PINNED = "com.example.lxmusic.action.PICTURE_SHORTCUT_PINNED"
    private const val REQUEST = 0x5049

    /** 432 px 的 PNG 远小于这个大小；接近这个值的不可能是我们的图片。 */
    const val MAX_PNG_BYTES = 2 * 1024 * 1024

    /** 解码长边上限（缩放裁剪需要留有余量）。 */
    const val DECODE_MAX_SIDE = 1600

    /** 快捷方式图标的边长：108dp 自适应图层在 xxxhdpi 下的像素。 */
    const val OUTPUT_SIZE = 432

    private const val PREFIX = "picture:"

    /** 每张图片各占一个快捷方式（再固定一张不会替换上一张）。 */
    private fun shortcutId(now: Long) = "$PREFIX$now"

    /** 桌面名称清理：折叠空白、裁掉过长部分；空则用应用名。 */
    fun cleanLabel(raw: String?, defaultLabel: String): String {
        val clean = raw.orEmpty().replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return defaultLabel
        val count = clean.codePointCount(0, clean.length)
        if (count <= 24) return clean
        return clean.substring(0, clean.offsetByCodePoints(0, 24))
    }

    /** 当前桌面是否支持固定快捷方式。 */
    fun canPin(context: Context): Boolean =
        context.getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true

    /** 请求把 [png] 作为桌面快捷方式固定，标签为 [label]。可在任意线程调用。 */
    fun pin(context: Context, label: String, png: ByteArray): PinRequest {
        if (png.isEmpty() || png.size > MAX_PNG_BYTES) return PinRequest.FAILED
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return PinRequest.UNSUPPORTED
        val manager = context.getSystemService(ShortcutManager::class.java)
            ?: return PinRequest.UNSUPPORTED
        if (!manager.isRequestPinShortcutSupported) return PinRequest.UNSUPPORTED
        return try {
            val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size) ?: return PinRequest.FAILED
            val openApp = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val info = ShortcutInfo.Builder(context, shortcutId(System.currentTimeMillis()))
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(Icon.createWithAdaptiveBitmap(bitmap))
                .setIntent(openApp)
                .build()
            val callback = PendingIntent.getBroadcast(
                context,
                REQUEST,
                Intent(ACTION_PINNED).setPackage(context.packageName),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            if (manager.requestPinShortcut(info, callback.intentSender)) PinRequest.ASKED else PinRequest.FAILED
        } catch (_: Exception) {
            PinRequest.FAILED
        }
    }

    /** 没有弹窗时，跳到系统应用详情页（部分厂商的「桌面快捷方式」权限在这里）。 */
    fun openShortcutSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    /**
     * 读取一张图片并缩到 [DECODE_MAX_SIDE] 以内；返回 null 表示无法识别。
     * 可在任意线程调用。
     */
    fun decodeScaled(context: Context, uri: Uri): Bitmap? {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longSide = max(bounds.outWidth, bounds.outHeight)
            if (longSide <= 0) return null
            var sample = 1
            while (longSide / (sample * 2) >= DECODE_MAX_SIDE) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 取图片外圈**不透明像素**的平均色作为裁剪区外的填充色。
     * 透明像素占比过高（如抠图素材）时退回白色，避免取到发黑的脏色。
     */
    fun edgeFillColor(source: Bitmap): Int {
        return try {
            val side = 32
            val small = Bitmap.createScaledBitmap(source, side, side, true)
            var r = 0L; var g = 0L; var b = 0L; var n = 0L
            var total = 0L
            fun add(x: Int, y: Int) {
                val p = small.getPixel(x, y)
                total++
                val a = (p ushr 24) and 0xFF
                if (a < 128) return
                r += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
                n++
            }
            for (x in 0 until side) { add(x, 0); add(x, side - 1) }
            for (y in 1 until side - 1) { add(0, y); add(side - 1, y) }
            if (small !== source) small.recycle()
            if (total == 0L || n == 0L || n * 10 < total * 6) {
                0xFFFFFFFF.toInt()
            } else {
                android.graphics.Color.rgb(
                    (r / n).toInt(),
                    (g / n).toInt(),
                    (b / n).toInt(),
                )
            }
        } catch (_: Exception) {
            0xFFFFFFFF.toInt()
        }
    }

    /**
     * 生成快捷方式图标：108dp 自适应图层（[OUTPUT_SIZE] 见方）。
     * [crop] 是裁剪井里看到的区域（[source] 像素坐标），它会被放进中间 72/108（桌面可见部分）；
     * 四周再外扩裁剪区的 1/4，让系统遮罩和视差有内容，超出图片的部分用 [fill] 填充。
     */
    fun buildShortcutBitmap(source: Bitmap, crop: RectF, fill: Int, out: Int = OUTPUT_SIZE): ByteArray {
        val side = out.toFloat()
        val pad = crop.width() / 4f
        val src = RectF(crop.left - pad, crop.top - pad, crop.right + pad, crop.bottom + pad)
        if (src.width() <= 0f || src.height() <= 0f) return ByteArray(0)
        val result = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(fill)
        val left = max(0f, src.left)
        val top = max(0f, src.top)
        val right = min(source.width.toFloat(), src.right)
        val bottom = min(source.height.toFloat(), src.bottom)
        if (right > left && bottom > top) {
            val dst = RectF(
                (left - src.left) / src.width() * side,
                (top - src.top) / src.height() * side,
                (right - src.left) / src.width() * side,
                (bottom - src.top) / src.height() * side,
            )
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(
                source,
                android.graphics.Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt()),
                dst,
                paint
            )
        }
        val stream = ByteArrayOutputStream()
        result.compress(Bitmap.CompressFormat.PNG, 100, stream)
        result.recycle()
        return stream.toByteArray()
    }
}
