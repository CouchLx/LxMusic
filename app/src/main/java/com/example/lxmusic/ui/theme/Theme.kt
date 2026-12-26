package com.example.lxmusic.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.materialkolor.PaletteStyle
import com.example.lxmusic.ui.design.lxColors
import com.example.lxmusic.ui.design.toMaterialTypography
import com.example.lxmusic.ui.design.LocalLxType
import com.example.lxmusic.ui.design.LocalLxShapes
import com.example.lxmusic.ui.design.LocalLxColors
import com.example.lxmusic.ui.design.LxShapes
import com.example.lxmusic.ui.design.LocalLxComponents
import com.example.lxmusic.ui.design.LxComponents
import com.example.lxmusic.ui.design.LxDefaultType
import com.example.lxmusic.ui.design.LxPalette
import com.materialkolor.rememberDynamicColorScheme
import androidx.core.graphics.toColorInt
import java.util.Locale

/**
 * 默认种子色（Neri 风格）：蓝色
 */
internal const val DEFAULT_SEED_COLOR_HEX = "0061A4"

/**
 * 可用的取色风格（对齐 Neri 的 ThemeDefaults.PALETTE_STYLES）
 */
internal val PALETTE_STYLES = listOf(
    "TonalSpot",
    "Neutral",
    "Vibrant",
    "Expressive",
    "Rainbow",
    "FruitSalad",
    "Monochrome",
    "Fidelity",
    "Content"
)

/**
 * 解析种子色 hex：去 # 前缀、转大写，仅接受合法 6 位 hex，否则回退默认
 */
internal fun sanitizeSeedColorHex(value: String?): String {
    val normalized = value?.trim()?.removePrefix("#")?.uppercase(Locale.ROOT)
    return normalized?.takeIf { it.length == 6 && it.all { c -> c.isDigit() || c in 'A'..'F' } }
        ?: DEFAULT_SEED_COLOR_HEX
}

@Composable
fun LxMusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    albumSeedColorHex: String? = null,
    seedColorHex: String = DEFAULT_SEED_COLOR_HEX,
    paletteStyle: String = "TonalSpot",
    /**
     * 现代化主题：用 OKLCH 自行推导整套配色（一个色相 = 一整套），
     * 不走 materialkolor 的 tonalSpot，避免"选黑却发紫 / 只改一个主色"。
     */
    modernPalette: Boolean = false,
    /** 主题包的圆角系数：1.0 = 设计默认 */
    cornerScale: Float = 1f,
    /** 主题包下发的组件形态（封面形状 / 标签样式） */
    components: LxComponents = LxComponents(),
    colorAnimation: Boolean = true,
    uiDensityScale: Float = 1f,
    content: @Composable () -> Unit
) {
    // 动态取色 = 根据当前歌曲专辑封面取色；无封面/提取失败时回退到用户种子色。
    // 不再使用系统壁纸（Monet）取色。
    val effectiveSeedHex = if (dynamicColor) {
        albumSeedColorHex?.takeIf { it.isNotBlank() } ?: seedColorHex
    } else {
        seedColorHex
    }

    val seed = Color(("#${sanitizeSeedColorHex(effectiveSeedHex)}").toColorInt())
    val baseScheme = if (modernPalette) {
        // 现代化主题：一个色相 + 一个彩度 → 整套配色（背景 / 表面 / 主色 / 容器 / 描边）
        // 明度是固定表，所以换颜色不会改变对比度与层级。
        LxPalette.scheme(sanitizeSeedColorHex(effectiveSeedHex), darkTheme)
    } else {
        val generated = rememberDynamicColorScheme(
            seedColor = seed,
            isDark = darkTheme,
            style = resolvePaletteStyle(paletteStyle)
        )
        // 背景/表面淡色 tint：柔和淡色（浅色 5% / 深色 3.5%），让"背景淡淡变色"可见但不抢内容
        generated.copy(
            background = tintWith(generated.background, seed, if (darkTheme) 0.035f else 0.05f),
            surface = tintWith(generated.surface, seed, if (darkTheme) 0.03f else 0.04f)
        )
    }

    // 颜色只有一个来源：现代化走 LxPalette 三原色，原生走 materialkolor。
    // 卡片材质（玻璃 / 纸面 / 纯平）在全局层面二次适配 surface 系列，
    // 让发现、歌单、搜索、本地等所有使用 colorScheme.surfaceContainer* 的页面也跟随材质。
    val cardMaterial = com.example.lxmusic.ui.effect.LiquidGlassTokens.cardMaterial
    val materialScheme = adaptSchemeToCardMaterial(baseScheme, cardMaterial, darkTheme, modernPalette)

    // 全色系颜色过渡动画（对齐 Neri 的 animateColorScheme，切换主题/种子色时平滑过渡）
    val colorScheme = if (colorAnimation) animateColorScheme(materialScheme) else materialScheme

    // ===== 统一缩放体系：屏幕宽度自适应 + 用户 UI 缩放 + 系统字体阻尼 =====
    // 自适应（宽度比例适配）：以 400dp（小米14 实测 1200px/480dpi）为基准，
    // 开方阻尼双向缩放，基准机系数严格 = 1.0（视觉零变化）；窄屏收缩、宽屏微放大（封顶 1.06）。
    // 统一收进 LocalDensity：全局所有 dp 自动等比缩放，页面/组件代码不再手动乘系数。
    val baseDensity = LocalDensity.current
    val autoScale = ScreenAdapter.getAutoScale()
    val scaledDensity = remember(baseDensity, uiDensityScale, autoScale) {
        val userScale = uiDensityScale.coerceIn(
            ScreenAdapter.MIN_UI_SCALE,
            ScreenAdapter.MAX_UI_SCALE
        )
        // 布局：屏幕自适应 × 用户 UI 缩放
        val layoutScale = autoScale * userScale
        // 文字：
        // - 系统 fontScale 阻尼 60%（系统大字体只吸收 60% 幅度，防止撑爆版式）
        // - 自适应跟随 70% 阻尼（小屏文字相对略大一点，保持可读性）
        // - 用户 UI 缩放 1:1 跟随（文字与布局同步，避免"容器缩了字没缩"）
        val dampedSystemFontScale = (1f + (baseDensity.fontScale - 1f) * 0.6f)
            .coerceIn(0.85f, 1.2f)
        val textAutoScale = 1f + (autoScale - 1f) * 0.7f
        val fontScale = (dampedSystemFontScale * textAutoScale * userScale)
            .coerceIn(0.7f, 1.3f)
        Density(
            density = baseDensity.density * layoutScale,
            fontScale = fontScale
        )
    }

    val lxShapes = LxShapes(cornerScale)
    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        // 兼容保留：自适应已统一收进上面的 Density，调用点禁止再手动乘系数（双重缩放）
        LocalScaleFactor provides 1f
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            // 现代化主题才替换成 Lx 的 6 档字阶与圆润形状；原生主题保持 Material3 原样。
            typography = if (modernPalette) LxDefaultType.toMaterialTypography() else Typography,
            // 原生传 M3 默认 Shapes（4/8/12/16/28），现代化走 Lx 形状（10/14/16/20/24）。
            shapes = if (modernPalette) lxShapes.toMaterialShapes() else Shapes(),
        ) {
            // 把 Lx 的设计令牌接到整棵树：这样任何页面都能用 LxTheme.colors / type / shapes，
            // 而不是只有设置页那一个子树的组件能读。
            // 默认关闭 Material 灰色水波：可点元素改用按压缩放反馈（见 LxPressFeedback.kt），
            // 设置页选项列表由 LxDefaultRippleProvider 单独恢复原生水波。
            CompositionLocalProvider(
                LocalLxColors provides lxColors(colorScheme, darkTheme),
                LocalLxType provides LxDefaultType,
                LocalLxShapes provides lxShapes,
                LocalLxComponents provides components,
                androidx.compose.foundation.LocalIndication provides com.example.lxmusic.ui.design.LxNoIndication,
                androidx.compose.material3.LocalRippleConfiguration provides androidx.compose.material3.RippleConfiguration(
                    color = Color.Transparent,
                    rippleAlpha = androidx.compose.material.ripple.RippleAlpha(0f, 0f, 0f, 0f),
                ),
                // 全局关闭 Android 12+ 系统级 overscroll 拉伸形变（EdgeEffect stretch）：
                // 列表/滚动容器滑到顶或底继续拖动时不再把整页内容视觉拉长回弹。
                androidx.compose.foundation.LocalOverscrollFactory provides null,
                content = content,
            )
        }
    }
}

/**
 * 卡片材质 → 全站表面色适配。
 *
 *  · 纸面：现代化用暖白（#FCFBF8 / 深色 #1A1917），原生在 M3 主题色上混入暖纸色
 *  · 玻璃：surfaceContainer 系列带半透明，叠在背景/壁纸上能透出下层
 *  · 纯平：保持纯白中性表面，无额外染色
 */
private fun adaptSchemeToCardMaterial(
    scheme: ColorScheme,
    material: com.example.lxmusic.ui.design.PackMaterial,
    dark: Boolean,
    modern: Boolean,
): ColorScheme {
    val paper = if (dark) Color(0xFF1A1917) else Color(0xFFFCFBF8)
    val paperAlt = if (dark) Color(0xFF22211E) else Color(0xFFF4F1EA)
    return when (material) {
        com.example.lxmusic.ui.design.PackMaterial.Paper -> if (modern) {
            scheme.copy(
                surface = paper,
                surfaceContainerLowest = paper,
                surfaceContainerLow = paper,
                surfaceContainer = paper,
                surfaceContainerHigh = paper,
                surfaceContainerHighest = paperAlt,
                surfaceVariant = paperAlt,
            )
        } else {
            scheme.copy(
                surface = tintWith(scheme.surface, paper, 0.35f),
                surfaceContainerLow = tintWith(scheme.surfaceContainerLow, paper, 0.45f),
                surfaceContainer = tintWith(scheme.surfaceContainer, paper, 0.50f),
                surfaceContainerHigh = tintWith(scheme.surfaceContainerHigh, paper, 0.55f),
                surfaceContainerHighest = tintWith(scheme.surfaceContainerHighest, paperAlt, 0.45f),
                surfaceVariant = tintWith(scheme.surfaceVariant, paperAlt, 0.35f),
            )
        }

        com.example.lxmusic.ui.design.PackMaterial.Glass -> if (modern) {
            // 现代化玻璃材质下，colorScheme 的表面一律保持不透明中性底：
            // 之前把 surfaceContainer* 设成 0.80~0.95 半透明，导致全应用里所有走 M3 表面色的
            // 卡片 / 下拉菜单 / 弹窗都变成半透明白块（底下的内容透上来、看起来发白）。
            // 真正的玻璃质感只由 LxGlassCard（设置/我的/工坊卡片）和悬浮外壳（底栏/播放条/顶栏）
            // 各自按需要画，不再污染全局 surface。
            scheme
        } else {
            scheme.copy(
                surface = scheme.surface.copy(alpha = if (dark) 0.94f else 0.95f),
                surfaceContainerLow = scheme.surfaceContainerLow.copy(alpha = if (dark) 0.90f else 0.92f),
                surfaceContainer = scheme.surfaceContainer.copy(alpha = if (dark) 0.87f else 0.90f),
                surfaceContainerHigh = scheme.surfaceContainerHigh.copy(alpha = if (dark) 0.84f else 0.87f),
                surfaceContainerHighest = scheme.surfaceContainerHighest.copy(alpha = if (dark) 0.80f else 0.83f),
                surfaceVariant = scheme.surfaceVariant.copy(alpha = if (dark) 0.80f else 0.84f),
            )
        }

        com.example.lxmusic.ui.design.PackMaterial.Flat -> scheme
    }
}

/**
 * 将 [base] 向 [tint] 方向混合 [ratio]，用于背景/表面跟随主题色
 */
private fun tintWith(base: Color, tint: Color, ratio: Float): Color {
    if (ratio <= 0f) return base
    return Color(
        red = base.red + (tint.red - base.red) * ratio,
        green = base.green + (tint.green - base.green) * ratio,
        blue = base.blue + (tint.blue - base.blue) * ratio,
        alpha = base.alpha
    )
}

/**
 * 字符串 → material-kolor PaletteStyle（对齐 Neri 的 normalizePaletteStyle）
 */
internal fun resolvePaletteStyle(style: String): PaletteStyle = when (style) {
    "Neutral" -> PaletteStyle.Neutral
    "Vibrant" -> PaletteStyle.Vibrant
    "Expressive" -> PaletteStyle.Expressive
    "Rainbow" -> PaletteStyle.Rainbow
    "FruitSalad" -> PaletteStyle.FruitSalad
    "Monochrome" -> PaletteStyle.Monochrome
    "Fidelity" -> PaletteStyle.Fidelity
    "Content" -> PaletteStyle.Content
    else -> PaletteStyle.TonalSpot
}

private const val ThemeColorTransitionDurationMs = 420

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animateThemeColor(target.primary, "theme-primary"),
        onPrimary = animateThemeColor(target.onPrimary, "theme-on-primary"),
        primaryContainer = animateThemeColor(target.primaryContainer, "theme-primary-container"),
        onPrimaryContainer = animateThemeColor(target.onPrimaryContainer, "theme-on-primary-container"),
        inversePrimary = animateThemeColor(target.inversePrimary, "theme-inverse-primary"),
        secondary = animateThemeColor(target.secondary, "theme-secondary"),
        onSecondary = animateThemeColor(target.onSecondary, "theme-on-secondary"),
        secondaryContainer = animateThemeColor(target.secondaryContainer, "theme-secondary-container"),
        onSecondaryContainer = animateThemeColor(target.onSecondaryContainer, "theme-on-secondary-container"),
        tertiary = animateThemeColor(target.tertiary, "theme-tertiary"),
        onTertiary = animateThemeColor(target.onTertiary, "theme-on-tertiary"),
        tertiaryContainer = animateThemeColor(target.tertiaryContainer, "theme-tertiary-container"),
        onTertiaryContainer = animateThemeColor(target.onTertiaryContainer, "theme-on-tertiary-container"),
        background = animateThemeColor(target.background, "theme-background"),
        onBackground = animateThemeColor(target.onBackground, "theme-on-background"),
        surface = animateThemeColor(target.surface, "theme-surface"),
        onSurface = animateThemeColor(target.onSurface, "theme-on-surface"),
        surfaceVariant = animateThemeColor(target.surfaceVariant, "theme-surface-variant"),
        onSurfaceVariant = animateThemeColor(target.onSurfaceVariant, "theme-on-surface-variant"),
        surfaceTint = animateThemeColor(target.surfaceTint, "theme-surface-tint"),
        inverseSurface = animateThemeColor(target.inverseSurface, "theme-inverse-surface"),
        inverseOnSurface = animateThemeColor(target.inverseOnSurface, "theme-inverse-on-surface"),
        error = animateThemeColor(target.error, "theme-error"),
        onError = animateThemeColor(target.onError, "theme-on-error"),
        errorContainer = animateThemeColor(target.errorContainer, "theme-error-container"),
        onErrorContainer = animateThemeColor(target.onErrorContainer, "theme-on-error-container"),
        outline = animateThemeColor(target.outline, "theme-outline"),
        outlineVariant = animateThemeColor(target.outlineVariant, "theme-outline-variant"),
        scrim = animateThemeColor(target.scrim, "theme-scrim"),
        surfaceBright = animateThemeColor(target.surfaceBright, "theme-surface-bright"),
        surfaceDim = animateThemeColor(target.surfaceDim, "theme-surface-dim"),
        surfaceContainer = animateThemeColor(target.surfaceContainer, "theme-surface-container"),
        surfaceContainerHigh = animateThemeColor(target.surfaceContainerHigh, "theme-surface-container-high"),
        surfaceContainerHighest = animateThemeColor(target.surfaceContainerHighest, "theme-surface-container-highest"),
        surfaceContainerLow = animateThemeColor(target.surfaceContainerLow, "theme-surface-container-low"),
        surfaceContainerLowest = animateThemeColor(target.surfaceContainerLowest, "theme-surface-container-lowest"),
        primaryFixed = animateThemeColor(target.primaryFixed, "theme-primary-fixed"),
        primaryFixedDim = animateThemeColor(target.primaryFixedDim, "theme-primary-fixed-dim"),
        onPrimaryFixed = animateThemeColor(target.onPrimaryFixed, "theme-on-primary-fixed"),
        onPrimaryFixedVariant = animateThemeColor(target.onPrimaryFixedVariant, "theme-on-primary-fixed-variant"),
        secondaryFixed = animateThemeColor(target.secondaryFixed, "theme-secondary-fixed"),
        secondaryFixedDim = animateThemeColor(target.secondaryFixedDim, "theme-secondary-fixed-dim"),
        onSecondaryFixed = animateThemeColor(target.onSecondaryFixed, "theme-on-secondary-fixed"),
        onSecondaryFixedVariant = animateThemeColor(target.onSecondaryFixedVariant, "theme-on-secondary-fixed-variant"),
        tertiaryFixed = animateThemeColor(target.tertiaryFixed, "theme-tertiary-fixed"),
        tertiaryFixedDim = animateThemeColor(target.tertiaryFixedDim, "theme-tertiary-fixed-dim"),
        onTertiaryFixed = animateThemeColor(target.onTertiaryFixed, "theme-on-tertiary-fixed"),
        onTertiaryFixedVariant = animateThemeColor(target.onTertiaryFixedVariant, "theme-on-tertiary-fixed-variant")
    )
}

@Composable
private fun animateThemeColor(target: Color, label: String): Color {
    if (target == Color.Unspecified) return target
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(
            durationMillis = ThemeColorTransitionDurationMs,
            easing = FastOutSlowInEasing
        ),
        label = label
    )
    return color
}
