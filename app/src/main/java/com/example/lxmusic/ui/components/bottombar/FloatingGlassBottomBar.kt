package com.example.lxmusic.ui.components.bottombar


import com.example.lxmusic.ui.design.LxChrome
import com.example.lxmusic.ui.design.LxTheme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.example.lxmusic.ui.effect.LiquidGlassTokens
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

private val LocalFloatingBottomBarTabScale = staticCompositionLocalOf { { 1f } }
private val FloatingBottomBarItemMinWidth = 76.dp
private val FloatingBottomBarHorizontalPadding = 4.dp
private val FloatingBottomBarVerticalPadding = 4.dp

@Composable
fun RowScope.FloatingGlassBottomBarItem(
    onClick: () -> Unit,
    selected: Boolean = false,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalFloatingBottomBarTabScale.current
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = FloatingBottomBarItemMinWidth)
            .clip(CircleShape)
            .clearAndSetSemantics {
                this.selected = selected
                contentDescription = label
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
fun FloatingGlassBottomBar(
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    backdrop: Backdrop?,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    isBlurEnabled: Boolean = true,
    navBarOpacity: Float = 1f,
    // 纯色主题（无壁纸）：用不透明表面色 + 柔和阴影，避免在纯色背景上叠玻璃变成灰块
    solidSurface: Boolean = false,
    // 纸面/纯平材质：开启后沿用同款滑动/形变动画，但只画一层主题色指示器（无折射/高光/阴影）
    indicatorEnabled: Boolean = false,
    // 纸面/纯平指示器是否保留点击/长按放大形变（false = 只滑动，不放大不变形）
    indicatorPressScale: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val glassBackdrop = backdrop?.takeIf { isBlurEnabled }
    val glassActive = glassBackdrop != null
    val coloredIndicator = indicatorEnabled && !glassActive
    if (!glassActive && !coloredIndicator) {
        FloatingGlassBottomBarFallback(
            modifier = modifier,
            navBarOpacity = navBarOpacity,
            solidSurface = solidSurface,
            content = content
        )
        return
    }

    val isInLightTheme = !isSystemInDarkTheme()
    val accentColor = MaterialTheme.colorScheme.primary
    // 表面洗色统一走 LiquidGlassTokens（0.4 档）。
    // 原来的 0.18 太透：vibrancy + lens 的效果被背景直接穿透，玻璃看起来就是一块半透明色块。
    val containerColor = LiquidGlassTokens.surfaceColor(
        base = MaterialTheme.colorScheme.surfaceContainer,
        isDark = !isInLightTheme,
        opacity = navBarOpacity
    )

    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(density) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                with(density) {
                    FloatingBottomBarHorizontalPadding.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }
    }

    class DampedDragAnimationHolder {
        var instance: DampedDragAnimation? = null
    }

    val holder = remember { DampedDragAnimationHolder() }
    val dampedDragAnimation = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { offset ->
                val anim = holder.instance ?: return@DampedDragAnimation true
                if (tabWidthPx == 0f) return@DampedDragAnimation false

                val currentValue = anim.value
                val indicatorX = currentValue * tabWidthPx
                val padding = with(density) { FloatingBottomBarHorizontalPadding.toPx() }
                val globalTouchX = if (isLtr) {
                    padding + indicatorX + offset.x
                } else {
                    totalWidthPx - padding - tabWidthPx - indicatorX + offset.x
                }
                globalTouchX in 0f..totalWidthPx
            },
            onDragStarted = {},
            onDragStopped = {
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                animateToValue(targetIndex.toFloat())
                onSelected(targetIndex)
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                if (tabWidthPx > 0) {
                    updateValue(
                        (targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            }
        ).also { holder.instance = it }
    }

    LaunchedEffect(selectedIndex) {
        if (abs(dampedDragAnimation.targetValue - selectedIndex.toFloat()) > 0.01f) {
            dampedDragAnimation.animateToValue(selectedIndex.toFloat())
        }
    }

    val interactiveHighlight = remember(animationScope, tabWidthPx) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                Offset(
                    if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset
                    else size.width - (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset,
                    size.height / 2f
                )
            }
        )
    }

    Box(
        modifier = modifier.width(IntrinsicSize.Min),
        contentAlignment = Alignment.CenterStart
    ) {
        // 第一层：外壳与中性色内容
        if (glassActive) {
        val activeBackdrop = glassBackdrop!!
        Row(
            Modifier
                .clearAndSetSemantics {}
                .onGloballyPositioned { coords ->
                    totalWidthPx = coords.size.width.toFloat()
                    val contentWidthPx = totalWidthPx - with(density) { FloatingBottomBarHorizontalPadding.toPx() * 2f }
                    tabWidthPx = contentWidthPx / tabsCount
                }
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = activeBackdrop,
                    shape = { CircleShape },
                    effects = {
                        if (isBlurEnabled) {
                            vibrancy()
                            blur(LiquidGlassTokens.SurfaceBlur.toPx())
                            // 不要色散：米白/暖色壁纸下彩边会显得脏，改成纯折射 + 白色边光
                            lens(
                                LiquidGlassTokens.ShellLensHeight.toPx(),
                                LiquidGlassTokens.ShellLensAmount.toPx()
                            )
                        }
                    },
                    highlight = {
                        Highlight.Default.copy(
                            width = LiquidGlassTokens.HighlightWidth,
                            alpha = if (isBlurEnabled) LiquidGlassTokens.highlightAlpha(!isInLightTheme) else 0f
                        )
                    },
                    shadow = {
                        Shadow.Default.copy(
                            color = LiquidGlassTokens.shadowColor(!isInLightTheme)
                        )
                    },
                    // 内侧暗边：玻璃的“厚度”，缺了整块就像贴纸
                    innerShadow = {
                        InnerShadow(
                            radius = LiquidGlassTokens.InnerShadowRadius,
                            alpha = if (isBlurEnabled) LiquidGlassTokens.innerShadowAlpha(!isInLightTheme) else 0f,
                            color = Color.Black
                        )
                    },
                    layerBlock = {
                        if (isBlurEnabled) {
                            val progress = dampedDragAnimation.pressProgress
                            val scale = lerp(1f, 1f + 16.dp.toPx() / size.width, progress)
                            scaleX = scale
                            scaleY = scale
                        }
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(if (isBlurEnabled) interactiveHighlight.modifier else Modifier)
                .height(LxChrome.barHeight)
                .padding(horizontal = FloatingBottomBarHorizontalPadding, vertical = FloatingBottomBarVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
        } else {
            // 纸面 / 纯平：保留原回退路径的外壳观感，但接入同一套滑动 / 形变动画
            FloatingGlassBottomBarSurface(
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        totalWidthPx = coords.size.width.toFloat()
                        val contentWidthPx = totalWidthPx - with(density) { FloatingBottomBarHorizontalPadding.toPx() * 2f }
                        tabWidthPx = contentWidthPx / tabsCount
                    }
                    .graphicsLayer { translationX = panelOffset },
                navBarOpacity = navBarOpacity,
                solidSurface = solidSurface,
                content = content
            )
        }

        if (glassActive) {
        val activeBackdrop = glassBackdrop!!
        // 第二层：着色采样层（alpha 0f，绘制全套效果并应用主题色 ColorFilter）
        CompositionLocalProvider(
            LocalFloatingBottomBarTabScale provides {
                if (isBlurEnabled) lerp(1f, 1.2f, dampedDragAnimation.pressProgress) else 1f
            }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .semantics { hideFromAccessibility() }
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = activeBackdrop,
                        shape = { CircleShape },
                        effects = {
                            if (isBlurEnabled) {
                                val progress = dampedDragAnimation.pressProgress
                                vibrancy()
                                blur(LiquidGlassTokens.SurfaceBlur.toPx())
                                lens(
                                    LiquidGlassTokens.ShellLensHeight.toPx() * progress,
                                    LiquidGlassTokens.ShellLensAmount.toPx() * progress
                                )
                            }
                        },
                        highlight = {
                            Highlight.Default.copy(alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(if (isBlurEnabled) interactiveHighlight.modifier else Modifier)
                    .height(56.dp)
                    .padding(horizontal = FloatingBottomBarHorizontalPadding)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
        }

        // 第三层：移动指示器
        if (tabWidthPx > 0f) {
            if (glassActive) {
            val activeBackdrop = glassBackdrop!!
            Box(
                Modifier
                    .padding(horizontal = FloatingBottomBarHorizontalPadding)
                    .graphicsLayer {
                        val contentWidth = totalWidthPx - with(density) { FloatingBottomBarHorizontalPadding.toPx() * 2f }
                        val singleTabWidth = contentWidth / tabsCount
                        val progressOffset = dampedDragAnimation.value * singleTabWidth

                        translationX = if (isLtr) {
                            progressOffset + panelOffset
                        } else {
                            -progressOffset + panelOffset
                        }
                    }
                    .then(if (isBlurEnabled) interactiveHighlight.gestureModifier else Modifier)
                    .then(dampedDragAnimation.modifier)
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(activeBackdrop, tabsBackdrop),
                        shape = { CircleShape },
                        effects = {
                            if (isBlurEnabled) {
                                val progress = dampedDragAnimation.pressProgress
                                // 官方 Demo 的指示器是「色散」而不是第 3 个位置参数 depthEffect：
                                // 少了那圈彩边，按压时只有鼓起、没有液体感。
                                lens(
                                    LiquidGlassTokens.IndicatorLensHeight.toPx() * progress,
                                    LiquidGlassTokens.IndicatorLensAmount.toPx() * progress,
                                    chromaticAberration = true
                                )
                            }
                        },
                        highlight = {
                            Highlight.Default.copy(alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f)
                        },
                        shadow = { Shadow(alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f) },
                        innerShadow = {
                            InnerShadow(
                                radius = 8.dp * dampedDragAnimation.pressProgress,
                                alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f
                            )
                        },
                        layerBlock = {
                            if (isBlurEnabled) {
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            }
                        },
                        onDrawSurface = {
                            val progress = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f
                            drawRect(
                                color = if (isInLightTheme) Color.Black.copy(0.1f) else Color.White.copy(0.1f),
                                alpha = 1f - progress
                            )
                            drawRect(Color.Black.copy(alpha = 0.03f * progress))
                        }
                    )
                    .height(56.dp)
                    .width(
                        with(density) {
                            ((totalWidthPx - FloatingBottomBarHorizontalPadding.toPx() * 2f) / tabsCount).toDp()
                        }
                    )
            )
            } else {
                // 纸面 / 纯平指示器：沿用玻璃指示器同款的滑动 / 按压 / 拖动速度拉伸动效，
                // 只去掉模糊、折射、高光、阴影，保留一层主题色胶囊
                Box(
                    Modifier
                        .padding(horizontal = FloatingBottomBarHorizontalPadding)
                        .graphicsLayer {
                            val contentWidth = totalWidthPx - with(density) { FloatingBottomBarHorizontalPadding.toPx() * 2f }
                            val singleTabWidth = contentWidth / tabsCount
                            val progressOffset = dampedDragAnimation.value * singleTabWidth

                            translationX = if (isLtr) {
                                progressOffset + panelOffset
                            } else {
                                -progressOffset + panelOffset
                            }
                            // 按压/长按时的整体放大（可用「指示器点击放大」关闭）
                            var sx = 1f
                            var sy = 1f
                            if (indicatorPressScale) {
                                sx = dampedDragAnimation.scaleX
                                sy = dampedDragAnimation.scaleY
                            }
                            // 拖动时的速度拉伸 / 侧压：与玻璃指示器同一套公式
                            val jellyVelocity = dampedDragAnimation.velocity / 10f
                            sx /= 1f - (jellyVelocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            sy *= 1f - (jellyVelocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                            scaleX = sx
                            scaleY = sy
                        }
                        .then(dampedDragAnimation.modifier)
                        .height(56.dp)
                        .width(
                            with(density) {
                                ((totalWidthPx - FloatingBottomBarHorizontalPadding.toPx() * 2f) / tabsCount).toDp()
                            }
                        )
                        .background(
                            color = accentColor.copy(alpha = if (isInLightTheme) 0.15f else 0.26f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun FloatingGlassBottomBarSurface(
    modifier: Modifier = Modifier,
    navBarOpacity: Float = 1f,
    solidSurface: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // 纯色主题跟随参考图：浅色用接近纯白的 surface，深色用深一档容器色；
    // 壁纸模式仍沿用原来的 surfaceContainer 半透明底
    val baseColor = if (solidSurface) {
        if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val baseAlpha = if (solidSurface) navBarOpacity else 0.94f * navBarOpacity
    // 关键：毛玻璃关闭后没有模糊可看，「透不透 / 有没有边和影」必须继续由材质参数承担，
    // 否则三档材质在这个回退路径上长得一模一样（用户就是在这里分不清纸面和纯平的）。
    val alpha = (baseAlpha * LiquidGlassTokens.SurfaceOpacity).coerceIn(0.05f, 1f)
    val barColor = baseColor.copy(alpha = alpha)
    val borderScale = LiquidGlassTokens.BorderScale
    val shadowScale = LiquidGlassTokens.ShadowScale
    val shadowModifier = if (solidSurface && shadowScale > 0f) {
        Modifier.shadow(
            elevation = 10.dp * shadowScale,
            shape = CircleShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.12f * shadowScale),
            spotColor = Color.Black.copy(alpha = 0.16f * shadowScale)
        )
    } else {
        Modifier
    }
    val borderModifier = if (borderScale > 0f) {
        Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f * borderScale),
            shape = CircleShape
        )
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .then(shadowModifier)
            .clip(CircleShape)
            .background(barColor)
            .then(borderModifier)
            .height(LxChrome.barHeight)
            .padding(
                horizontal = FloatingBottomBarHorizontalPadding,
                vertical = FloatingBottomBarVerticalPadding
            ),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun FloatingGlassBottomBarFallback(
    modifier: Modifier = Modifier,
    navBarOpacity: Float = 1f,
    solidSurface: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    Box(
        modifier = modifier.width(IntrinsicSize.Min),
        contentAlignment = Alignment.CenterStart
    ) {
        FloatingGlassBottomBarSurface(
            navBarOpacity = navBarOpacity,
            solidSurface = solidSurface,
            content = content
        )
    }
}

@Composable
fun FloatingGlassBottomBarIcon(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    // 图标视觉尺寸：图形自带留白（Material Symbols 约占视口 67%），24dp 会显得比文字小一圈
    size: Dp = LxChrome.barIcon
) {
    Icon(
        imageVector = if (selected) selectedIcon else unselectedIcon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(size)
    )
}

@Composable
fun FloatingGlassBottomBarLabel(
    label: String,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = label,
        // 字号/行高来自设计系统的 label 档（11.5sp），字重保持 Medium，避免底栏文字过重
        style = LxTheme.type.label.copy(fontWeight = FontWeight.Medium),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible
    )
}