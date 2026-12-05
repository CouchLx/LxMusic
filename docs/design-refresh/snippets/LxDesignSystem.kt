package com.example.lxmusic.ui.design

/*
 * Lxmusic 设计系统 —— Token 层（可直接拷进项目，不改动现有代码即可编译）
 *
 * 设计原则（与 Material3 默认值的差别）：
 *  1. 颜色只有一个来源：封面色 / 种子色 → 三档语义（accent / accentSoft / onAccent），
 *     其余全部是中性表面。禁止在页面里再画渐变装饰色。
 *  2. 字号只有 6 档，且大字号一律负字距（中文默认字距在 28sp 以上会显得松散）。
 *  3. 圆角只有 3 档：容器 20 / 卡片 16 / 元素 12，另加 chip 全圆。
 *  4. 间距只有 7 档，页面左右边距固定 20dp，分区之间 28dp。
 *  5. 动效只有 3 个时长 + 1 条弹簧，全项目不许出现第 4 个数值。
 *
 * 用法：
 *   LxTheme(colorScheme = MaterialTheme.colorScheme, darkTheme = isDark) { ... }
 *   然后 LxTheme.colors.textSecondary / LxTheme.type.title / LxTheme.shapes.item
 */

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// 颜色：语义化，只从 ColorScheme 派生，不新增硬编码色值
// ---------------------------------------------------------------------------

@Immutable
data class LxColors(
    /** 页面底色 */
    val canvas: Color,
    /** 一级表面：卡片、浮层、输入框底 */
    val surface: Color,
    /** 二级表面：卡片里的列表块、选中态、sheet 拖拽区 */
    val surfaceElevated: Color,
    /** 主文本：标题、歌名。弱化到 87% 而不是纯黑，避免生硬 */
    val textPrimary: Color,
    /** 次文本：歌手、副标题 */
    val textSecondary: Color,
    /** 三级文本：时间戳、数量、辅助说明。不要再低，否则对比度不达标 */
    val textTertiary: Color,
    /** 强调色：来自当前封面 / 种子色 */
    val accent: Color,
    /** 强调色之上的文字/图标色 */
    val onAccent: Color,
    /** 强调色的淡底：选中态 chip、进度条底、高亮区块 */
    val accentSoft: Color,
    /** 发丝线：分隔、描边。比 M3 的 outlineVariant 更淡 */
    val hairline: Color,
    /** 封面底部的渐变遮罩，用于压住封面上的白字 */
    val coverScrim: Color,
    val isDark: Boolean,
)

/**
 * 由 M3 的 ColorScheme 派生整套语义色。
 * 因为现有 Theme.kt 已经按封面做动态取色，这里只做"分配角色"，不再生成颜色，
 * 从而保证：整屏只有一个彩色，其余全是中性灰。
 */
fun lxColors(
    scheme: ColorScheme,
    isDark: Boolean,
): LxColors = LxColors(
    canvas = scheme.background,
    surface = scheme.surfaceContainerLow,
    surfaceElevated = scheme.surfaceContainerHigh,
    textPrimary = scheme.onSurface.copy(alpha = 0.94f),
    textSecondary = scheme.onSurfaceVariant.copy(alpha = 0.78f),
    textTertiary = scheme.onSurfaceVariant.copy(alpha = 0.56f),
    accent = scheme.primary,
    onAccent = scheme.onPrimary,
    accentSoft = scheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f),
    hairline = scheme.outlineVariant.copy(alpha = if (isDark) 0.22f else 0.30f),
    coverScrim = Color.Black.copy(alpha = 0.55f),
    isDark = isDark,
)

// ---------------------------------------------------------------------------
// 字号：6 档，够用且强制收敛
// ---------------------------------------------------------------------------

@Immutable
data class LxType(
    /** 页面大标题、播放页歌名：34 / 1.12 / 700 / -0.8 */
    val display: TextStyle,
    /** 分区级标题、详情页标题：22 / 1.25 / 650 / -0.3 */
    val title: TextStyle,
    /** 列表主行、卡片标题：17 / 1.32 / 600 / -0.1 */
    val headline: TextStyle,
    /** 正文、说明文字：15 / 1.48 / 400 / 0 */
    val body: TextStyle,
    /** 元信息：歌手、数量、时间：12.5 / 1.30 / 500 / +0.1 */
    val meta: TextStyle,
    /** 标签、按钮文字：11.5 / 1.20 / 600 / +0.5 */
    val label: TextStyle,
)

private fun cnStyle(
    size: Float,
    line: Float,
    weight: Int,
    tracking: Float,
): TextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    letterSpacing = tracking.sp,
)

val LxDefaultType = LxType(
    display = cnStyle(size = 34f, line = 1.12f, weight = 700, tracking = -0.8f),
    title = cnStyle(size = 22f, line = 1.25f, weight = 650, tracking = -0.3f),
    headline = cnStyle(size = 17f, line = 1.32f, weight = 600, tracking = -0.1f),
    body = cnStyle(size = 15f, line = 1.48f, weight = 400, tracking = 0f),
    meta = cnStyle(size = 12.5f, line = 1.30f, weight = 500, tracking = 0.1f),
    label = cnStyle(size = 11.5f, line = 1.20f, weight = 600, tracking = 0.5f),
)

/**
 * 把 LxType 映射回 M3 的 Typography，这样旧代码里的 MaterialTheme.typography.xxx
 * 也会自动变成新字阶，改造可以逐页进行而不需要一次性替换。
 */
fun LxType.toMaterialTypography(): Typography = Typography(
    displaySmall = display,
    headlineMedium = title,
    headlineSmall = title,
    titleLarge = title,
    titleMedium = headline,
    titleSmall = headline,
    bodyLarge = body,
    bodyMedium = body,
    bodySmall = meta,
    labelLarge = label,
    labelMedium = label,
    labelSmall = label,
)

// ---------------------------------------------------------------------------
// 形状：3 档 + 全圆
// ---------------------------------------------------------------------------

@Immutable
data class LxShapes(
    /** 大容器：hero 卡、sheet 顶盖、2×2 磁贴 */
    val container: Shape = RoundedCornerShape(20.dp),
    /** 卡片：需要浮起的块 */
    val card: Shape = RoundedCornerShape(16.dp),
    /** 元素：封面、图标底、输入框 */
    val item: Shape = RoundedCornerShape(12.dp),
    /** 小元素：徽标、进度条 */
    val small: Shape = RoundedCornerShape(8.dp),
    /** 胶囊：chip、按钮、底栏 */
    val pill: Shape = RoundedCornerShape(percent = 50),
)

// ---------------------------------------------------------------------------
// 间距：7 档
// ---------------------------------------------------------------------------

object LxSpace {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 20.dp
    val xl: Dp = 28.dp
    val xxl: Dp = 36.dp

    /** 页面左右边距，全项目唯一值 */
    val pageH: Dp = 20.dp

    /** 分区之间的垂直间距 */
    val section: Dp = 28.dp

    /** 列表行高 */
    val row: Dp = 64.dp
}

// ---------------------------------------------------------------------------
// 动效：3 个时长 + 1 条弹簧
// ---------------------------------------------------------------------------

object LxMotion {
    /** 按压、选中态、图标切换 */
    const val fast: Int = 140

    /** 常规进出、内容替换、sheet 拖动跟随 */
    const val standard: Int = 220

    /** 页面转场、共享元素、封面放大 */
    const val emphasized: Int = 420

    /** 进入用 ease-out，离开用 ease-in */
    val enter: Easing = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)
    val exit: Easing = CubicBezierEasing(0.30f, 0.00f, 0.80f, 0.15f)

    /** 位移/缩放类动画统一用它，替代 tween */
    fun <T> settle(): androidx.compose.animation.core.SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** 底栏指示器、chip 选中这类"跟手"的位移 */
    fun <T> snappy(): androidx.compose.animation.core.SpringSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessMedium,
    )
}

// ---------------------------------------------------------------------------
// 入口
// ---------------------------------------------------------------------------

object LxTheme {
    val colors: LxColors
        @Composable get() = LocalLxColors.current
    val type: LxType
        @Composable get() = LocalLxType.current
    val shapes: LxShapes
        @Composable get() = LocalLxShapes.current
}

val LocalLxColors: ProvidableCompositionLocal<LxColors> =
    staticCompositionLocalOf { error("LxTheme 未包裹：请在页面外层调用 LxTheme { }") }

val LocalLxType: ProvidableCompositionLocal<LxType> =
    staticCompositionLocalOf { LxDefaultType }

val LocalLxShapes: ProvidableCompositionLocal<LxShapes> =
    staticCompositionLocalOf { LxShapes() }

/**
 * 用法（在现有 LxMusicTheme 内层再包一层，不需要动 Theme.kt）：
 *
 *   LxMusicTheme(...) {
 *       LxTheme(colorScheme = MaterialTheme.colorScheme) {
 *           // 页面
 *       }
 *   }
 *
 * 这样 MaterialTheme.colorScheme 保持原样（旧页面不受影响），
 * 新组件统一读 LxTheme.colors / LxTheme.type。
 */
@Composable
fun LxTheme(
    colorScheme: ColorScheme,
    darkTheme: Boolean = colorScheme.background.luminance() < 0.5f,
    type: LxType = LxDefaultType,
    shapes: LxShapes = LxShapes(),
    content: @Composable () -> Unit,
) {
    val colors = lxColors(colorScheme, darkTheme)
    CompositionLocalProvider(
        LocalLxColors provides colors,
        LocalLxType provides type,
        LocalLxShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = type.toMaterialTypography(),
            content = content,
        )
    }
}

private fun Color.luminance(): Float {
    fun channel(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()

    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}
