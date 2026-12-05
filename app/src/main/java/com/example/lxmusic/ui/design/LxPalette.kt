package com.example.lxmusic.ui.design

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * OKLCH 色彩引擎。
 *
 * 为什么不用 M3 的 ColorScheme.fromSeed：tonalSpot 会把任何种子推成一组高彩度色阶，
 * 选纯黑会得到灰蓝、选低饱和会得到脏色，而且"换一个颜色"之后对比度跟着乱。
 * 这里跟 dsh-Go 用同一套做法：**固定明度、只改色相与彩度**，超色域时只降彩度。
 */
object Oklch {

    fun toColor(l: Float, c: Float, hDeg: Float, alpha: Float = 1f): Color {
        val h = Math.toRadians(hDeg.toDouble())
        var chroma = c.coerceAtLeast(0f)
        val lc = l.coerceIn(0f, 1f)
        var rgb = toLinearRgb(lc, chroma, h)
        if (!inGamut(rgb)) {
            var lo = 0f
            var hi = chroma
            repeat(18) {
                val mid = (lo + hi) / 2f
                if (inGamut(toLinearRgb(lc, mid, h))) lo = mid else hi = mid
            }
            chroma = lo
            rgb = toLinearRgb(lc, chroma, h)
        }
        return Color(
            red = toSrgb(rgb.first.coerceIn(0f, 1f)),
            green = toSrgb(rgb.second.coerceIn(0f, 1f)),
            blue = toSrgb(rgb.third.coerceIn(0f, 1f)),
            alpha = alpha,
        )
    }

    /** @return (L, C, hue) */
    fun fromColor(color: Color): Triple<Float, Float, Float> {
        val r = toLinear(color.red)
        val g = toLinear(color.green)
        val b = toLinear(color.blue)

        val l = 0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b
        val m = 0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b
        val s = 0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b

        val l_ = cbrt(l)
        val m_ = cbrt(m)
        val s_ = cbrt(s)

        val bigL = 0.2104542553f * l_ + 0.7936177850f * m_ - 0.0040720468f * s_
        val a = 1.9779984951f * l_ - 2.4285922050f * m_ + 0.4505937099f * s_
        val bb = 0.0259040371f * l_ + 0.7827717662f * m_ - 0.8086757660f * s_

        val chroma = sqrt(a * a + bb * bb)
        var hue = Math.toDegrees(atan2(bb, a).toDouble()).toFloat()
        if (hue < 0f) hue += 360f
        return Triple(bigL, chroma, hue)
    }

    fun fromHex(hex: String): Triple<Float, Float, Float> {
        val clean = hex.removePrefix("#")
        val value = clean.toLongOrNull(16) ?: 0x0061A4L
        val color = when (clean.length) {
            6 -> Color(0xFF000000 or value)
            8 -> Color(value)
            else -> Color(0xFF0061A4)
        }
        return fromColor(color)
    }

    fun toHex(l: Float, c: Float, h: Float): String =
        String.format("#%06X", 0xFFFFFF and toColor(l, c, h).toArgb())

    /** 对比度（WCAG 2.x），给守卫与测试用 */
    fun contrastRatio(a: Color, b: Color): Float {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun relativeLuminance(c: Color): Float =
        0.2126f * toLinear(c.red) + 0.7152f * toLinear(c.green) + 0.0722f * toLinear(c.blue)

    private fun toLinearRgb(l: Float, c: Float, hRad: Double): Triple<Float, Float, Float> {
        val a = c * cos(hRad).toFloat()
        val b = c * sin(hRad).toFloat()

        val l_ = l + 0.3963377774f * a + 0.2158037573f * b
        val m_ = l - 0.1055613458f * a - 0.0638541728f * b
        val s_ = l - 0.0894841775f * a - 1.2914855480f * b

        val l3 = l_ * l_ * l_
        val m3 = m_ * m_ * m_
        val s3 = s_ * s_ * s_

        return Triple(
            4.0767416621f * l3 - 3.3077115913f * m3 + 0.2309699292f * s3,
            -1.2684380046f * l3 + 2.6097574011f * m3 - 0.3413193965f * s3,
            -0.0041960863f * l3 - 0.7034186147f * m3 + 1.7076147010f * s3,
        )
    }

    private fun inGamut(rgb: Triple<Float, Float, Float>): Boolean =
        rgb.first in 0f..1f && rgb.second in 0f..1f && rgb.third in 0f..1f

    private fun toLinear(c: Float): Float =
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun toSrgb(c: Float): Float =
        if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1f / 2.4f) - 0.055f

    private fun cbrt(x: Float): Float = if (x < 0f) -((-x).pow(1f / 3f)) else x.pow(1f / 3f)
}

/**
 * 一套配色 = 一个色相 + 一个彩度，其余角色全部由这两个值推导。
 *
 * 明度是写死的常量表（浅色 / 深色各一套），所以：
 *   · 换颜色只换"色相"，对比度、层级、明暗关系完全不变；
 *   · 彩度低到 0 附近自动退化成中性灰（石墨），不会出现"选黑却发紫"；
 *   · primary / container / on* / 背景 / 表面 / 描边 是同一套推导，不是各写各的。
 */
object LxPalette {

    /** 种子色 → (色相, 彩度)。彩度会夹到可用区间，避免过饱和刺眼。 */
    fun specOf(seedHex: String): Pair<Float, Float> {
        val (_, c, h) = Oklch.fromHex(seedHex)
        return h to c.coerceIn(0f, 0.14f)
    }

    fun scheme(seedHex: String, dark: Boolean): ColorScheme {
        val (hue, chroma) = specOf(seedHex)
        return scheme(hue, chroma, dark)
    }

    fun scheme(hue: Float, rawChroma: Float, dark: Boolean): ColorScheme {
        // 彩度太低时色相没有意义，直接当中性色处理（石墨/纯黑走这条）
        val chroma = rawChroma.coerceIn(0f, 0.14f)
        val h = if (chroma < 0.012f) hue else hue
        val neutralChroma = if (chroma < 0.012f) 0.004f else (0.004f + chroma * 0.10f)
        val h2 = (h + 42f) % 360f
        val h3 = (h + 200f) % 360f

        fun c(scale: Float) = (chroma * scale)

        return if (!dark) {
            ColorScheme(
                primary = Oklch.toColor(0.53f, chroma, h),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Oklch.toColor(0.92f, c(0.30f), h),
                onPrimaryContainer = Oklch.toColor(0.32f, c(0.80f), h),
                inversePrimary = Oklch.toColor(0.78f, c(0.75f), h),
                secondary = Oklch.toColor(0.56f, c(0.58f), h),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Oklch.toColor(0.93f, c(0.20f), h),
                onSecondaryContainer = Oklch.toColor(0.34f, c(0.55f), h),
                tertiary = Oklch.toColor(0.52f, c(0.75f), h2),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Oklch.toColor(0.93f, c(0.24f), h2),
                onTertiaryContainer = Oklch.toColor(0.33f, c(0.60f), h2),
                background = Oklch.toColor(0.972f, neutralChroma, h),
                onBackground = Oklch.toColor(0.22f, neutralChroma * 2.2f, h),
                surface = Oklch.toColor(0.988f, neutralChroma * 0.8f, h),
                onSurface = Oklch.toColor(0.22f, neutralChroma * 2.2f, h),
                surfaceVariant = Oklch.toColor(0.925f, neutralChroma * 2.6f, h),
                onSurfaceVariant = Oklch.toColor(0.47f, neutralChroma * 3.0f, h),
                surfaceTint = Oklch.toColor(0.53f, chroma, h),
                inverseSurface = Oklch.toColor(0.28f, neutralChroma * 2.0f, h),
                inverseOnSurface = Oklch.toColor(0.95f, neutralChroma, h),
                error = Oklch.toColor(0.55f, 0.16f, 27f),
                onError = Color(0xFFFFFFFF),
                errorContainer = Oklch.toColor(0.93f, 0.05f, 27f),
                onErrorContainer = Oklch.toColor(0.36f, 0.12f, 27f),
                outline = Oklch.toColor(0.62f, neutralChroma * 3.0f, h),
                outlineVariant = Oklch.toColor(0.86f, neutralChroma * 2.2f, h),
                scrim = Color(0xFF000000),
                surfaceBright = Oklch.toColor(0.995f, neutralChroma * 0.6f, h),
                surfaceDim = Oklch.toColor(0.905f, neutralChroma * 1.6f, h),
                surfaceContainerLowest = Oklch.toColor(1f, neutralChroma * 0.4f, h),
                surfaceContainerLow = Oklch.toColor(0.962f, neutralChroma * 1.0f, h),
                surfaceContainer = Oklch.toColor(0.945f, neutralChroma * 1.3f, h),
                surfaceContainerHigh = Oklch.toColor(0.925f, neutralChroma * 1.6f, h),
                surfaceContainerHighest = Oklch.toColor(0.90f, neutralChroma * 1.9f, h),
                primaryFixed = Oklch.toColor(0.92f, c(0.30f), h),
                primaryFixedDim = Oklch.toColor(0.83f, c(0.45f), h),
                onPrimaryFixed = Oklch.toColor(0.25f, c(0.6f), h),
                onPrimaryFixedVariant = Oklch.toColor(0.38f, c(0.7f), h),
                secondaryFixed = Oklch.toColor(0.93f, c(0.20f), h),
                secondaryFixedDim = Oklch.toColor(0.84f, c(0.30f), h),
                onSecondaryFixed = Oklch.toColor(0.26f, c(0.4f), h),
                onSecondaryFixedVariant = Oklch.toColor(0.40f, c(0.45f), h),
                tertiaryFixed = Oklch.toColor(0.93f, c(0.24f), h2),
                tertiaryFixedDim = Oklch.toColor(0.84f, c(0.34f), h2),
                onTertiaryFixed = Oklch.toColor(0.26f, c(0.45f), h2),
                onTertiaryFixedVariant = Oklch.toColor(0.40f, c(0.50f), h2),
            )
        } else {
            ColorScheme(
                primary = Oklch.toColor(0.79f, c(0.72f), h),
                onPrimary = Oklch.toColor(0.26f, c(0.55f), h),
                primaryContainer = Oklch.toColor(0.35f, c(0.55f), h),
                onPrimaryContainer = Oklch.toColor(0.90f, c(0.22f), h),
                inversePrimary = Oklch.toColor(0.53f, chroma, h),
                secondary = Oklch.toColor(0.77f, c(0.40f), h),
                onSecondary = Oklch.toColor(0.28f, c(0.35f), h),
                secondaryContainer = Oklch.toColor(0.33f, c(0.32f), h),
                onSecondaryContainer = Oklch.toColor(0.88f, c(0.16f), h),
                tertiary = Oklch.toColor(0.78f, c(0.45f), h2),
                onTertiary = Oklch.toColor(0.27f, c(0.40f), h2),
                tertiaryContainer = Oklch.toColor(0.34f, c(0.35f), h2),
                onTertiaryContainer = Oklch.toColor(0.89f, c(0.18f), h2),
                background = Oklch.toColor(0.165f, neutralChroma * 2.0f, h),
                onBackground = Oklch.toColor(0.92f, neutralChroma * 1.4f, h),
                surface = Oklch.toColor(0.185f, neutralChroma * 1.8f, h),
                onSurface = Oklch.toColor(0.92f, neutralChroma * 1.4f, h),
                surfaceVariant = Oklch.toColor(0.30f, neutralChroma * 2.8f, h),
                onSurfaceVariant = Oklch.toColor(0.78f, neutralChroma * 2.2f, h),
                surfaceTint = Oklch.toColor(0.79f, c(0.72f), h),
                inverseSurface = Oklch.toColor(0.92f, neutralChroma * 1.2f, h),
                inverseOnSurface = Oklch.toColor(0.22f, neutralChroma * 2.2f, h),
                error = Oklch.toColor(0.72f, 0.14f, 27f),
                onError = Oklch.toColor(0.26f, 0.10f, 27f),
                errorContainer = Oklch.toColor(0.36f, 0.13f, 27f),
                onErrorContainer = Oklch.toColor(0.90f, 0.06f, 27f),
                outline = Oklch.toColor(0.58f, neutralChroma * 3.0f, h),
                outlineVariant = Oklch.toColor(0.32f, neutralChroma * 2.6f, h),
                scrim = Color(0xFF000000),
                surfaceBright = Oklch.toColor(0.28f, neutralChroma * 2.0f, h),
                surfaceDim = Oklch.toColor(0.155f, neutralChroma * 1.8f, h),
                surfaceContainerLowest = Oklch.toColor(0.13f, neutralChroma * 1.6f, h),
                surfaceContainerLow = Oklch.toColor(0.195f, neutralChroma * 1.9f, h),
                surfaceContainer = Oklch.toColor(0.215f, neutralChroma * 2.0f, h),
                surfaceContainerHigh = Oklch.toColor(0.245f, neutralChroma * 2.2f, h),
                surfaceContainerHighest = Oklch.toColor(0.275f, neutralChroma * 2.4f, h),
                primaryFixed = Oklch.toColor(0.90f, c(0.22f), h),
                primaryFixedDim = Oklch.toColor(0.79f, c(0.72f), h),
                onPrimaryFixed = Oklch.toColor(0.25f, c(0.6f), h),
                onPrimaryFixedVariant = Oklch.toColor(0.38f, c(0.7f), h),
                secondaryFixed = Oklch.toColor(0.88f, c(0.16f), h),
                secondaryFixedDim = Oklch.toColor(0.77f, c(0.40f), h),
                onSecondaryFixed = Oklch.toColor(0.27f, c(0.4f), h),
                onSecondaryFixedVariant = Oklch.toColor(0.40f, c(0.4f), h),
                tertiaryFixed = Oklch.toColor(0.89f, c(0.18f), h2),
                tertiaryFixedDim = Oklch.toColor(0.78f, c(0.45f), h2),
                onTertiaryFixed = Oklch.toColor(0.27f, c(0.4f), h2),
                onTertiaryFixedVariant = Oklch.toColor(0.40f, c(0.45f), h2),
            )
        }
    }
}
