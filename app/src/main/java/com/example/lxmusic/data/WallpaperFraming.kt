package com.example.lxmusic.data

import kotlin.math.ceil
import kotlin.math.max

/**
 * 壁纸取景（缩放 + 位置）的统一计算：主界面壁纸层与「调整位置」编辑器共用同一套公式和边界，
 * 对齐 dsh-go 的 CustomWallpaper.windowIn：
 *
 * - 底图（cover）尺寸 = 图片按 cover 铺满屏幕后的尺寸，向上取整到整数像素，
 *   避免 requiredSize 取整后比计算值小一点点而在边缘露出背景；
 * - zoom ∈ [1, 5]，1x 刚好铺满屏幕；
 * - 屏幕显示底图的窗口 [left, left + screenW/zoom] × [top, top + screenH/zoom]，
 *   left ∈ [0, maxOffset(coverW, screenW, zoom)]，maxOffset = coverW - screenW/zoom；
 * - 归一化位置 alignX/alignY ∈ [-1, 1] ↔ left/top 像素来回转换。
 *
 * 所有取值都会夹取到边界内，保证窗口永远不超出底图（不会在边缘露出空白）。
 */
object WallpaperFraming {
    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 5f

    /** 铺满屏幕的底图尺寸（整数像素，向上取整）。图片尺寸无效时退回屏幕尺寸。 */
    fun coverSize(screenW: Float, screenH: Float, naturalW: Int, naturalH: Int): Pair<Float, Float> {
        if (screenW <= 0f || screenH <= 0f) return 0f to 0f
        val iw = if (naturalW > 0) naturalW.toFloat() else screenW
        val ih = if (naturalH > 0) naturalH.toFloat() else screenH
        val s0 = max(screenW / iw, screenH / ih)
        return ceil(iw * s0) to ceil(ih * s0)
    }

    /** 该缩放下允许的最大窗口偏移（底图像素）：窗口右/下边缘最多正好贴住底图边缘。 */
    fun maxOffset(cover: Float, screen: Float, zoom: Float): Float {
        val z = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (cover <= 0f || screen <= 0f) return 0f
        return (cover - screen / z).coerceAtLeast(0f)
    }

    /** 把 left/top 严格夹取到边界内（任何来源的值都先过这里）。 */
    fun clampLeftTop(
        coverW: Float,
        coverH: Float,
        screenW: Float,
        screenH: Float,
        zoom: Float,
        left: Float,
        top: Float,
    ): Pair<Float, Float> {
        val z = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val maxL = maxOffset(coverW, screenW, z)
        val maxT = maxOffset(coverH, screenH, z)
        return left.coerceIn(0f, maxL) to top.coerceIn(0f, maxT)
    }

    /** align(-1..1) → left 像素（已夹取）。 */
    fun leftFromAlign(cover: Float, screen: Float, zoom: Float, align: Float): Float {
        val maxOffset = maxOffset(cover, screen, zoom)
        return (maxOffset / 2f * (1f + align.coerceIn(-1f, 1f))).coerceIn(0f, maxOffset)
    }

    /** left 像素 → align(-1..1)（无余量时返回 0）。 */
    fun alignFromLeft(cover: Float, screen: Float, zoom: Float, left: Float): Float {
        val maxOffset = maxOffset(cover, screen, zoom)
        if (maxOffset < 0.5f) return 0f
        return (left.coerceIn(0f, maxOffset) / maxOffset * 2f - 1f).coerceIn(-1f, 1f)
    }
}
