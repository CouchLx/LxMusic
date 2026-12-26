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
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
    /** 凹槽块/分组块：放在 surface 卡片或面板里的中性底块（两套皮都保持中性层级） */
    val surfaceMuted: Color,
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
    /** 图标：默认中性，只有选中/主操作才用 accent */
    val icon: Color,
    /** 次级图标：未选中、辅助操作 */
    val iconMuted: Color,
    /** 语义状态色：成功（仅用于状态点/状态字，不做大面积底色） */
    val success: Color,
    /** 语义状态色：警告 */
    val warning: Color,
    /** 语义状态色：信息 / 校准中 */
    val info: Color,
    /** 语义状态色：错误 */
    val error: Color,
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
    surfaceMuted = scheme.surfaceVariant,
    textPrimary = scheme.onSurface.copy(alpha = 0.94f),
    textSecondary = scheme.onSurfaceVariant.copy(alpha = 0.78f),
    textTertiary = scheme.onSurfaceVariant.copy(alpha = 0.56f),
    accent = scheme.primary,
    onAccent = scheme.onPrimary,
    accentSoft = scheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f),
    icon = scheme.onSurface,
    iconMuted = scheme.onSurfaceVariant,
    success = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D),
    warning = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
    info = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
    error = scheme.error,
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
    /**
     * 整体圆角系数：主题包只写一个数就能让全站“更圆/更方”。
     * 1.0 = 设计默认（20/16/12/8）；结果夹在 0–44dp，避免极端值把形状变成胶囊或方角。
     */
    val cornerScale: Float = 1f,
) {
    private fun radius(base: Float): Shape =
        RoundedCornerShape((base * cornerScale).coerceIn(0f, 44f).dp)

    private fun corner(base: Float): CornerBasedShape =
        RoundedCornerShape((base * cornerScale).coerceIn(0f, 44f).dp)

    /** 任意基准圆角 × 当前 cornerScale（1.0 = 原值）。给临时/离群值用，优先用下面的档位。 */
    fun rounded(base: Dp): Shape =
        RoundedCornerShape((base.value * cornerScale).coerceIn(0f, 44f).dp)

    /** 大容器：hero 卡、sheet 顶盖、2×2 磁贴 */
    val container: Shape get() = radius(20f)
    /** 卡片：需要浮起的块 */
    val card: Shape get() = radius(16f)
    /** 元素：封面、图标底、输入框 */
    val item: Shape get() = radius(12f)
    /** 小元素：徽标、进度条 */
    val small: Shape get() = radius(8f)
    /** 极小元素：圆点标记、细条 */
    val xs: Shape get() = radius(4f)
    /** 整片浮层 / 底部 sheet 顶盖 / 主按钮 */
    val xxl: Shape get() = radius(24f)
    /** 胶囊：chip、按钮、底栏 */
    val pill: Shape get() = RoundedCornerShape(percent = 50)

    /**
     * 现代化主题专用的 M3 形状映射。
     * 原生主题不调用它（保持 Material3 默认形状），这样两套皮肤的卡片/弹窗/
     * 输入框圆角语言立刻不同：现代更圆润统一，原生保持 M3 原始值。
     */
    fun toMaterialShapes(): Shapes = Shapes(
        extraSmall = corner(10f),
        small = corner(14f),
        medium = corner(16f),
        large = corner(20f),
        extraLarge = corner(24f),
    )
}

/**
 * 外壳（导航/播放条/顶栏）的度量。
 *
 * 这些值以前散落在三个文件里写死（64 / 26 / 42 / 22 / 40 / 36 / 48），
 * 现在集中成一张表：主题包要改"底栏多高、图标多大"，只改这里。
 */
object LxChrome {
    /** 底部导航条 / 悬浮播放条高度 */
    val barHeight: Dp = 64.dp
    /** 底栏图标 */
    val barIcon: Dp = 26.dp
    /** 底栏单项最小宽度 */
    val itemMinWidth: Dp = 76.dp
    /** 顶栏胶囊高度（也用于圆形按钮） */
    val capsuleHeight: Dp = 42.dp
    /** 顶栏图标 */
    val capsuleIcon: Dp = 22.dp
    /** 顶栏底部渐隐高度 */
    val fadeHeight: Dp = 46.dp
    /** 播放胶囊封面 */
    val playerCover: Dp = 40.dp
    /** 播放胶囊的播放键 */
    val playerButton: Dp = 36.dp
    /** 播放胶囊的进度环 */
    val progressRing: Dp = 48.dp
    /** 进度环线宽 */
    val ringStroke: Dp = 2.dp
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

/**
 * 兜底色板：没有 LxTheme 包裹时也不崩，退化成中性灰。
 * （设计系统不该因为漏包一层就让整个页面挂掉。）
 */
private val lxFallbackColors = LxColors(
    canvas = Color(0xFFF7F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEDEDF1),
    surfaceMuted = Color(0xFFEDEDF1),
    textPrimary = Color(0xFF1B1B1F),
    textSecondary = Color(0xFF4A4A52),
    textTertiary = Color(0xFF7A7A85),
    accent = Color(0xFF4B67B4),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x1F4B67B4),
    icon = Color(0xFF1F1F24),
    iconMuted = Color(0xFF5A5A63),
    success = Color(0xFF15803D),
    warning = Color(0xFFB45309),
    info = Color(0xFF1D4ED8),
    error = Color(0xFFBA1A1A),
    hairline = Color(0x22000000),
    coverScrim = Color(0x8C000000),
    isDark = false,
)

val LocalLxColors: ProvidableCompositionLocal<LxColors> =
    staticCompositionLocalOf { lxFallbackColors }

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
    /**
     * 是否用 Lx 的 6 档字阶替换 MaterialTheme.typography。
     * 现代化主题打开；原生主题传 false，保持原样（避免动到原生主题下的排版）。
     */
    overrideTypography: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = lxColors(colorScheme, darkTheme)
    val baseTypography = MaterialTheme.typography
    CompositionLocalProvider(
        LocalLxColors provides colors,
        LocalLxType provides type,
        LocalLxShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = if (overrideTypography) type.toMaterialTypography() else baseTypography,
            content = content,
        )
    }
}

private fun Color.luminance(): Float {
    fun channel(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()

    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}
// ---------------------------------------------------------------------------
// 组件形态（主题包可覆盖的"结构性"选项）
// ---------------------------------------------------------------------------

/** 播放页/封面形状。Default = 跟随用户自己的开关 */
enum class LxCoverStyle { Default, Rounded, Circle, Vinyl }

/** 歌曲行里的推荐标签样式。Default = 现有样式（小圆角色块） */
enum class LxTagStyle { Default, Text, Pill, Badge }

@Immutable
data class LxComponents(
    val coverStyle: LxCoverStyle = LxCoverStyle.Default,
    val tagStyle: LxTagStyle = LxTagStyle.Default,
)

/**
 * 由主题包下发到整棵树的组件形态。
 * 组件自己决定"默认"是什么意思：Default 时保持用户设置，不强行覆盖。
 */
val LocalLxComponents: ProvidableCompositionLocal<LxComponents> =
    staticCompositionLocalOf { LxComponents() }