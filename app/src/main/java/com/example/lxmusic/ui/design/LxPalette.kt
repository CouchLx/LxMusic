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
 * 现代化主题配色引擎 —— 「三原色」模型。
 *
 * 页面里虽然有几十个 M3 语义槽位，但用户真正能感知的只有三类颜色：
 *
 *   1. 背景  canvas / surface / surfaceContainer*
 *            **固定中性色表**，不再跟种子色染色：浅色是 #F6F6F7 画布 + 纯白 #FFFFFF 卡片，
 *            深色是 #0E0F10 画布 + #17181A 卡片。选项块、按钮底也拿得到纯白
 *            （surfaceContainerHigh = #FFFFFF），这是"白灰大厂风"的地基。
 *
 *   2. 按键  primary / primaryContainer / accentSoft
 *            只由种子色的「色相 + 受控彩度」推导，整站唯一彩色。
 *            彩度上限压到 0.16：既保留封面提取色的辨识度，又不会变成霓虹色；
 *            明度固定，换色不破坏对比度与层级。
 *
 *   3. 图标/文字  onSurface / onSurfaceVariant / outline*
 *            固定中性灰阶。secondary / tertiary 也**不再偏移色相**（旧实现把 tertiary
 *            推到 h+42°，导致不同页面的标签、底板各自冒出一个新颜色）。
 *
 * 所以 Modern 皮肤下整屏 = 中性白灰 + 一个强调色；不会再出现"这页蓝、那页紫、
 * 那块橙"的花哨感。原生主题继续走 materialkolor 的 M3 tonal 推导，互不影响。
 */
object LxPalette {

    // ---------- 背景（固定中性，不随种子染色） ----------
    private val LightCanvas = Color(0xFFF6F6F7)
    private val LightSurface = Color(0xFFFFFFFF)
    private val LightSurfaceVariant = Color(0xFFF1F1F3)
    private val LightSurfaceHighest = Color(0xFFF1F1F3)
    private val LightSurfaceDim = Color(0xFFE9E9EB)

    private val DarkCanvas = Color(0xFF0E0F10)
    private val DarkSurface = Color(0xFF17181A)
    private val DarkSurfaceVariant = Color(0xFF232428)
    private val DarkSurfaceBright = Color(0xFF2A2B2E)
    private val DarkSurfaceLowest = Color(0xFF0B0C0D)
    private val DarkSurfaceContainer = Color(0xFF1B1C1E)
    private val DarkSurfaceHigh = Color(0xFF202123)
    private val DarkSurfaceHighest = Color(0xFF26272A)

    // ---------- 图标 / 文字（固定中性灰阶） ----------
    private val LightOnSurface = Color(0xFF17181A)
    private val LightOnSurfaceVariant = Color(0xFF6B6E76)
    private val LightOutline = Color(0xFFD7D8DD)
    private val LightOutlineVariant = Color(0xFFE8E8EC)

    private val DarkOnSurface = Color(0xFFF2F2F3)
    private val DarkOnSurfaceVariant = Color(0xFFA6A9B0)
    private val DarkOutline = Color(0xFF3A3C41)
    private val DarkOutlineVariant = Color(0xFF2A2C30)

    // ---------- 次选中/中性容器（旧实现是第二个色相，这里强制中性） ----------
    private val LightNeutralContainer = Color(0xFFF0F0F2)
    private val LightNeutralOnContainer = Color(0xFF2B2C2F)
    private val LightNeutralSecondary = Color(0xFF5F636B)
    private val LightNeutralTertiary = Color(0xFF6B6E76)

    private val DarkNeutralContainer = Color(0xFF25262A)
    private val DarkNeutralOnContainer = Color(0xFFE3E4E7)
    private val DarkNeutralSecondary = Color(0xFFA6A9B0)
    private val DarkNeutralTertiary = Color(0xFFA6A9B0)

    /** 种子色 → (色相, 彩度)。彩度会夹到可用区间，避免过饱和刺眼。 */
    fun specOf(seedHex: String): Pair<Float, Float> {
        val (_, c, h) = Oklch.fromHex(seedHex)
        return h to c.coerceIn(0f, MAX_ACCENT_CHROMA)
    }

    private const val MAX_ACCENT_CHROMA = 0.16f

    fun scheme(seedHex: String, dark: Boolean): ColorScheme {
        val (lightness, chroma, hue) = Oklch.fromHex(seedHex)
        return scheme(hue, chroma, dark, lightness)
    }

    fun scheme(
        hue: Float,
        rawChroma: Float,
        dark: Boolean,
        seedLightness: Float = 0.52f,
    ): ColorScheme {
        // 彩度上限 0.16：足够辨认色相（蓝/绿/红）并跟上专辑封面的鲜明度，又不会变成荧光色。
        // 低彩度种子（接近灰）不再强行补色，保持中性。
        val chroma = rawChroma.coerceIn(0f, MAX_ACCENT_CHROMA)
        val h = hue

        // 主色明度跟随种子的明度（同样夹在可读区间内）：
        // 明亮种子（如封面的明黄 / 亮橙）在浅色下要拉高明度，否则 OKLCH 的 L=0.5
        // 会把黄橙色压成棕色 / 土色；深色种子则保持沉稳。
        val primaryLightness = if (dark) {
            (0.75f + (seedLightness - 0.52f) * 0.25f).coerceIn(0.68f, 0.86f)
        } else {
            (0.34f + seedLightness * 0.34f).coerceIn(0.44f, 0.64f)
        }
        val primaryColor = Oklch.toColor(primaryLightness, chroma, h)
        // 按实际对比度选前景色，保证按钮文字始终可读
        val onPrimaryColor = if (Oklch.contrastRatio(primaryColor, Color.White) >= 4.5f) {
            Color.White
        } else {
            Color(0xFF111111)
        }

        val softContainer = Oklch.toColor(
            if (dark) 0.28f else 0.955f,
            chroma * (if (dark) 0.22f else 0.10f),
            h,
        )
        val onSoftContainer = Oklch.toColor(
            if (dark) 0.90f else 0.36f,
            chroma * (if (dark) 0.24f else 0.75f),
            h,
        )

        return if (!dark) {
            ColorScheme(
                primary = primaryColor,
                onPrimary = onPrimaryColor,
                primaryContainer = softContainer,
                onPrimaryContainer = onSoftContainer,
                inversePrimary = Oklch.toColor(0.78f, chroma, h),
                secondary = LightNeutralSecondary,
                onSecondary = Color.White,
                secondaryContainer = LightNeutralContainer,
                onSecondaryContainer = LightNeutralOnContainer,
                tertiary = LightNeutralTertiary,
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFF3F3F5),
                onTertiaryContainer = LightNeutralOnContainer,
                background = LightCanvas,
                onBackground = LightOnSurface,
                surface = LightSurface,
                onSurface = LightOnSurface,
                surfaceVariant = LightSurfaceVariant,
                onSurfaceVariant = LightOnSurfaceVariant,
                surfaceTint = Color.Transparent,
                inverseSurface = Color(0xFF2A2B2E),
                inverseOnSurface = Color(0xFFF4F4F5),
                error = Color(0xFFD93A3A),
                onError = Color.White,
                errorContainer = Color(0xFFFDECEC),
                onErrorContainer = Color(0xFF8A1F1F),
                outline = LightOutline,
                outlineVariant = LightOutlineVariant,
                scrim = Color(0xFF000000),
                surfaceBright = LightSurface,
                surfaceDim = LightSurfaceDim,
                surfaceContainerLowest = LightSurface,
                surfaceContainerLow = LightSurface,
                surfaceContainer = LightSurface,
                // 关键：选项块 / 设置行常用 surfaceContainerHigh，现代化主题下就是纯白
                surfaceContainerHigh = LightSurface,
                surfaceContainerHighest = LightSurfaceHighest,
                primaryFixed = softContainer,
                primaryFixedDim = Oklch.toColor(0.86f, chroma * 0.45f, h),
                onPrimaryFixed = onSoftContainer,
                onPrimaryFixedVariant = Oklch.toColor(0.42f, chroma * 0.70f, h),
                secondaryFixed = Color(0xFFE9E9EB),
                secondaryFixedDim = Color(0xFFDCDCE0),
                onSecondaryFixed = LightNeutralOnContainer,
                onSecondaryFixedVariant = Color(0xFF4A4C52),
                tertiaryFixed = Color(0xFFEDEDEF),
                tertiaryFixedDim = Color(0xFFDFDFE2),
                onTertiaryFixed = LightNeutralOnContainer,
                onTertiaryFixedVariant = Color(0xFF4A4C52),
            )
        } else {
            ColorScheme(
                primary = primaryColor,
                onPrimary = onPrimaryColor,
                primaryContainer = softContainer,
                onPrimaryContainer = onSoftContainer,
                inversePrimary = Oklch.toColor(0.50f, chroma, h),
                secondary = DarkNeutralSecondary,
                onSecondary = Color(0xFF1A1B1D),
                secondaryContainer = DarkNeutralContainer,
                onSecondaryContainer = DarkNeutralOnContainer,
                tertiary = DarkNeutralTertiary,
                onTertiary = Color(0xFF1A1B1D),
                tertiaryContainer = Color(0xFF2A2B2F),
                onTertiaryContainer = DarkNeutralOnContainer,
                background = DarkCanvas,
                onBackground = DarkOnSurface,
                surface = DarkSurface,
                onSurface = DarkOnSurface,
                surfaceVariant = DarkSurfaceVariant,
                onSurfaceVariant = DarkOnSurfaceVariant,
                surfaceTint = Color.Transparent,
                inverseSurface = Color(0xFFF2F2F3),
                inverseOnSurface = Color(0xFF1A1B1D),
                error = Color(0xFFFF6B6B),
                onError = Color(0xFF2A0E0E),
                errorContainer = Color(0xFF3A1A1A),
                onErrorContainer = Color(0xFFFFD9D9),
                outline = DarkOutline,
                outlineVariant = DarkOutlineVariant,
                scrim = Color(0xFF000000),
                surfaceBright = DarkSurfaceBright,
                surfaceDim = DarkCanvas,
                surfaceContainerLowest = DarkSurfaceLowest,
                surfaceContainerLow = DarkSurface,
                surfaceContainer = DarkSurfaceContainer,
                surfaceContainerHigh = DarkSurfaceHigh,
                surfaceContainerHighest = DarkSurfaceHighest,
                primaryFixed = Oklch.toColor(0.90f, chroma * 0.30f, h),
                primaryFixedDim = Oklch.toColor(0.79f, chroma * 0.60f, h),
                onPrimaryFixed = Oklch.toColor(0.25f, chroma * 0.60f, h),
                onPrimaryFixedVariant = Oklch.toColor(0.38f, chroma * 0.70f, h),
                secondaryFixed = Color(0xFFE3E4E7),
                secondaryFixedDim = Color(0xFFC9CBD0),
                onSecondaryFixed = Color(0xFF1A1B1D),
                onSecondaryFixedVariant = Color(0xFF3A3C41),
                tertiaryFixed = Color(0xFFE3E4E7),
                tertiaryFixedDim = Color(0xFFC9CBD0),
                onTertiaryFixed = Color(0xFF1A1B1D),
                onTertiaryFixedVariant = Color(0xFF3A3C41),
            )
        }
    }
}
